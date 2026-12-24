package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.learning.OmenNotes;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.network.OmenPacket;
import com.foglurker.util.Ver;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The quieter hauntings (2.3.0). None of them can hurt you.
 * <ul>
 *   <li>FAKE_SAVE: very rarely, at night, the screen goes black with "Saving world..."; when it comes back, it is
 *       standing a little way in front of you, upright, and gone the moment you look straight at it</li>
 *   <li>JOURNAL: "Where You Have Been", a book by UNKNOWN that writes itself: a note about where you went, every few
 *       minutes you are on the move, as if it was watching (and when you slept, died, and what it took)</li>
 *   <li>TAKE / GIVE_BACK: one thing quietly goes missing from a chest at your home; later it turns up out in the fog
 *       (a torch stands lit on the ground, anything else lies there waiting)</li>
 *   <li>WINDOW_FACE: at night, at home: when you look at one of your windows, its face is in it, for a split second</li>
 * </ul>
 */
public final class Omens {
    /** The journal's name and who it is "by". */
    public static final String JOURNAL_TITLE = "Where You Have Been";
    public static final String JOURNAL_AUTHOR = "UNKNOWN";
    /** At most one note about where they are every 4 minutes. */
    public static final long NOTE_GAP_TICKS = 20L * 60 * 4;
    /** Moved this far (blocks, along x plus along z) since the last note: worth a new one. */
    public static final int NOTE_DISTANCE = 96;
    /** The fake save screen at most once every two days. */
    public static final long FAKE_SAVE_GAP_TICKS = 24000L * 2;
    /** It takes something at most once every half day, and gives it back no sooner than 5 minutes later. */
    public static final long TAKE_GAP_TICKS = 12000L;
    public static final long GIVE_BACK_AFTER_TICKS = 6000L;
    /** A lost journal comes back after three days without it. */
    public static final long JOURNAL_AGAIN_TICKS = 24000L * 3;
    /** How long the faces wait in the windows for them to look (ticks). */
    public static final int WINDOW_WAIT_TICKS = 1200;

    /** Who has died or gone to sleep (a note is written once for each, not every second of it). */
    private static final Set<UUID> DEAD = new HashSet<>();
    private static final Set<UUID> ASLEEP = new HashSet<>();
    static {
        com.foglurker.world.ServerStateReset.register("Omens", Omens::reset);
    }


    private Omens() {
    }

    public static void reset() {
        DEAD.clear();
        ASLEEP.clear();
    }

    // =================================================================== every second

    /** Writes the journal's notes, keeps the journal they carry up to date, and gives the guide book once. */
    public static void tick(MinecraftServer server, FogLurkerSavedData data) {
        int t = server.getTickCount();
        if (t % 20 != 0) {
            return;
        }
        long now = server.overworld().getGameTime();
        NaughtyOrNice.tickSecond(server, data); // (Santa's list: play time, and a look every 40 minutes)
        MidnightEvent.tick(server, data); // (now and then, at midnight, a few omens together)
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Ver.fake(p)) {
                continue;
            }
            PlayerBehaviorProfile prof = data.profile(p.getUUID());
            if (com.foglurker.world.GuideBook.giveOnce(p, prof)) {
                data.setDirty(); // the guide book, the first time they play here
            }
            UUID id = p.getUUID();
            int slot = Math.floorMod(t / 20 + id.hashCode(), 60); // spreads the players over the minute
            if (!p.isAlive()) {
                if (DEAD.add(id) && !p.isSpectator()) {
                    noteDeath(p, prof);
                    data.setDirty();
                }
                continue;
            }
            DEAD.remove(id);
            if (p.isSleeping()) {
                if (ASLEEP.add(id)) {
                    noteSleep(p, prof);
                    data.setDirty();
                }
            } else {
                ASLEEP.remove(id);
            }
            if (!p.isSpectator() && !p.isCreative() && slot % 6 == 0 && now - prof.omens.lastNoteAt >= NOTE_GAP_TICKS
                    && noteWhere(p, prof, now, Ver.level(p).getRandom())) {
                data.setDirty();
            }
            if (slot % 5 == 0) {
                syncJournal(p, prof.omens, now);
            }
        }
    }

    // =================================================================== the journal

    /** "day 12, night." */
    static String day(Level level) {
        long time = level.getDayTime();
        long day = Math.floorDiv(time, 24000L) + 1;
        long tod = Math.floorMod(time, 24000L);
        String when = tod < 6000 ? "morning" : tod < 12000 ? "afternoon" : tod < 13800 ? "evening" : tod < 23000 ? "night" : "dawn";
        return "day " + day + ", " + when + ".\n\n";
    }

    /** "120, -340" (to the nearest ten: it was there, it does not need to be exact). */
    static String near(BlockPos pos) {
        return Math.round(pos.getX() / 10.0) * 10 + ", " + Math.round(pos.getZ() / 10.0) * 10;
    }

    private static String pick(RandomSource r, String... options) {
        return options[r.nextInt(options.length)];
    }

    /** A note about where they are, if they moved far enough or went somewhere new since the last one. */
    public static boolean noteWhere(ServerPlayer p, PlayerBehaviorProfile prof, long now, RandomSource r) {
        ServerLevel level = Ver.level(p);
        OmenNotes o = prof.omens;
        BlockPos at = p.blockPosition();
        String dim = Ver.dim(level);
        boolean atHome = prof.isNearHome(dim, at, 24);
        String place;
        if (level.dimension() == Level.NETHER) {
            place = "NETHER";
        } else if (level.dimension() == Level.END) {
            place = "END";
        } else if (atHome) {
            place = "HOME";
        } else if (p.isInWater()) {
            place = "WATER";
        } else {
            place = SpotFinder.placeOf(level, p, null).name();
        }
        boolean moved = !o.hasLast || Math.abs(at.getX() - o.lastX) + Math.abs(at.getZ() - o.lastZ) >= NOTE_DISTANCE;
        if (!moved && place.equals(o.lastPlace)) {
            return false; // nothing new to write down
        }
        boolean changedPlace = !place.equals(o.lastPlace);
        o.lastNoteAt = now;
        o.hasLast = true;
        o.lastX = at.getX();
        o.lastZ = at.getZ();
        o.lastPlace = place;
        if (place.equals("NETHER") || place.equals("END")) {
            if (!changedPlace) {
                return true; // said once is enough: it cannot follow them there
            }
        }
        String xz = near(at);
        String text = switch (place) {
            case "HOME" -> pick(r,
                    "you were home.\ni was outside.\n\ni counted\nyour torches.",
                    "you were home.\ni watched you\nthrough the\nwindow.",
                    "you were home.\nit looked warm\nin there.",
                    "you were home.\nyou did not\nlock the door.");
            case "INDOORS" -> pick(r,
                    "you were inside,\nnear " + xz + ".\ni waited by\nthe wall.",
                    "you went inside\nnear " + xz + ".\ni listened\nat the door.");
            case "UNDERGROUND" -> pick(r,
                    "you went down\ninto the dark\nunder " + xz + ".\n\ni followed you\ndown.",
                    "you were mining\nunder " + xz + ".\ni could hear\nevery swing.",
                    "deep under\n" + xz + ".\n\nyour torches\ndo not reach\nas far as\nyou think.");
            case "WATER" -> "you were in\nthe water\nnear " + xz + ".\n\ni do not like\nthe water.\ni waited.";
            case "NETHER" -> "you went\nsomewhere hot.\ni could not\nfollow.\n\ni waited\nby the door.";
            case "END" -> "you went\nvery far away.\n\ni waited.";
            default -> {
                String biome = Ver.biome(level, at);
                String start = "you walked through\n" + (biome.isEmpty() ? "the open" : "the " + biome) + "\nnear " + xz + ".\n\n";
                boolean farFromHome = prof.homeKnown && prof.homeDim.equals(dim) && !prof.home().closerThan(at, 1000);
                if (farFromHome && r.nextInt(3) == 0) {
                    yield start + "you are a long\nway from home.";
                }
                if (Ver.night(level) && r.nextBoolean()) {
                    yield start + "it was dark.\nyou could not\nsee me.\ni could see you.";
                }
                yield start + pick(r, "i was in\nthe trees.", "you did not\nlook back.", "you stopped once.\nso did i.",
                        "i stayed\nbehind you.");
            }
        };
        o.note(day(level) + text);
        return true;
    }

    private static void noteDeath(ServerPlayer p, PlayerBehaviorProfile prof) {
        prof.omens.note(day(p.level()) + "you died\nnear " + near(p.blockPosition()) + ".\n\ni watched.\ni did not\nhelp.");
    }

    private static void noteSleep(ServerPlayer p, PlayerBehaviorProfile prof) {
        boolean atHome = prof.isNearHome(Ver.dim(p.level()), p.blockPosition(), 24);
        prof.omens.note(day(p.level()) + (atHome
                ? "you slept.\n\ni stood at the\nfoot of your bed\nuntil morning."
                : "you slept\nout here,\nnear " + near(p.blockPosition()) + ".\n\nbrave."));
    }

    /** Its pages: the cover, then every note so far. */
    public static List<String> journalPages(OmenNotes o) {
        List<String> pages = new ArrayList<>();
        pages.add("where you\nhave been\n\n\n\ni remember\nall of it\nso you do not\nhave to.");
        pages.addAll(o.notes);
        return pages;
    }

    public static ItemStack journalFor(ServerPlayer p, OmenNotes o) {
        return Ver.journal(JOURNAL_TITLE, JOURNAL_AUTHOR, p.getUUID(), o.rev, journalPages(o));
    }

    /** Every journal of theirs in their inventory or ender chest gets the newest notes. @return whether they have one */
    public static boolean syncJournal(ServerPlayer p, OmenNotes o, long now) {
        boolean found = false;
        for (Container c : List.<Container>of(p.getInventory(), p.getEnderChestInventory())) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                if (!p.getUUID().equals(Ver.journalOwner(stack))) {
                    continue;
                }
                found = true;
                if (Ver.journalRev(stack) != o.rev) {
                    Ver.writePages(stack, p.getUUID(), o.rev, journalPages(o));
                    c.setChanged();
                }
            }
        }
        if (found) {
            o.journalSeenAt = now;
        }
        return found;
    }

    /**
     * Leaves the journal for them: in a chest at their home that only they open, or on the floor behind them.
     * Once, and again only after three days without it. {@code forced} (the command) puts it in their hands.
     */
    public static boolean journal(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean forced) {
        ServerLevel level = Ver.level(p);
        PlayerBehaviorProfile prof = data.profile(p.getUUID());
        OmenNotes o = prof.omens;
        long now = level.getGameTime();
        if (forced) {
            ItemStack book = journalFor(p, o);
            if (!p.getInventory().add(book)) {
                p.drop(book, false);
            }
        } else {
            if (!FogLurkerConfig.COMMON.sabotage.get() || o.notes.size() < 3) {
                return false; // nothing much to write about yet
            }
            if (syncJournal(p, o, now)
                    || o.journalGiven && now - Math.max(o.journalGivenAt, o.journalSeenAt) < JOURNAL_AGAIN_TICKS) {
                return false; // they have it (or lost it only lately)
            }
            BlockPos home = prof.homeKnown && prof.homeDim.equals(Ver.dim(level)) ? prof.home() : null;
            BlockPos chest = home == null ? null : Hauntings.nearestContainer(level, home, 8, true, prof.openedContainers);
            if (chest != null && !Hauntings.openedByOthers(data, p, chest) && level.getBlockEntity(chest) instanceof Container c
                    && Hauntings.freeSlot(c) >= 0) {
                c.setItem(Hauntings.freeSlot(c), journalFor(p, o));
                c.setChanged();
            } else {
                BlockPos floor = Hauntings.floorBehind(level, p, r);
                if (floor == null) {
                    return false;
                }
                ItemEntity item = new ItemEntity(level, floor.getX() + 0.5, floor.getY() + 0.05, floor.getZ() + 0.5, journalFor(p, o), 0, 0, 0);
                item.setDefaultPickUpDelay();
                item.setExtendedLifetime();
                if (!level.addFreshEntity(item)) {
                    return false;
                }
                Hauntings.play(p, level, SoundEvents.BOOK_PAGE_TURN, SoundSource.AMBIENT, Vec3.atCenterOf(floor), 0.7F, 0.7F);
            }
        }
        o.journalGiven = true;
        o.journalGivenAt = now;
        o.journalSeenAt = now;
        data.setDirty();
        return true;
    }

    // =================================================================== things it takes

    /** Things it never takes, however many there are. */
    private static boolean worthTaking(ItemStack s) {
        if (s.isEmpty() || s.getMaxStackSize() <= 1 || !Ver.plain(s) || s.getRarity() != Rarity.COMMON) {
            return false; // (one-of-a-kind things, named or enchanted ones, shulker boxes, rare things: never)
        }
        String id = Ver.itemId(s);
        return !id.startsWith("foglurker:") && !id.contains("diamond") && !id.contains("emerald") && !id.contains("netherite")
                && !id.contains("ancient_debris") && !id.contains("_block") && !s.is(Items.GOLD_INGOT);
    }

    private static boolean isTorchLike(Item item) {
        return item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.LANTERN || item == Items.SOUL_LANTERN;
    }

    /** Someone is looking into it right now. */
    private static boolean open(ServerLevel level, BlockPos pos, BlockEntity be) {
        if (be instanceof ChestBlockEntity) {
            return ChestBlockEntity.getOpenCount(level, pos) > 0;
        }
        BlockState s = level.getBlockState(pos);
        return s.hasProperty(BarrelBlock.OPEN) && s.getValue(BarrelBlock.OPEN);
    }

    private static boolean anyoneNear(ServerLevel level, BlockPos pos, double range) {
        for (ServerPlayer other : level.players()) {
            if (other.blockPosition().closerThan(pos, range)) {
                return true;
            }
        }
        return false;
    }

    /**
     * One thing from a chest or barrel at their home that they opened themselves (and nobody else did), while nobody
     * is near it: a torch if there are any, else one of something common. {@code forced}: no waiting.
     */
    public static boolean take(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean forced) {
        if (!forced && !FogLurkerConfig.COMMON.sabotage.get()) {
            return false;
        }
        ServerLevel level = Ver.level(p);
        PlayerBehaviorProfile prof = data.profileOrNull(p.getUUID());
        if (prof == null || !prof.homeKnown || !prof.homeDim.equals(Ver.dim(level))) {
            return false;
        }
        OmenNotes o = prof.omens;
        long now = level.getGameTime();
        if (o.taken.size() >= OmenNotes.MAX_TAKEN || !forced && now - o.takenAt < TAKE_GAP_TICKS) {
            return false;
        }
        BlockPos home = prof.home();
        List<BlockPos> chests = new ArrayList<>();
        for (long key : prof.openedContainers) {
            BlockPos pos = BlockPos.of(key);
            if (!pos.closerThan(home, 16) || !level.isLoaded(pos) || Hauntings.openedByOthers(data, p, pos)
                    || !forced && anyoneNear(level, pos, 12)) {
                continue; // (never while anyone could see it happen)
            }
            BlockEntity be = level.getBlockEntity(pos);
            if ((be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && be instanceof Container && !open(level, pos, be)) {
                chests.add(pos);
            }
        }
        if (chests.isEmpty()) {
            return false;
        }
        BlockPos chest = chests.get(r.nextInt(chests.size()));
        Container c = (Container) level.getBlockEntity(chest);
        List<Integer> torches = new ArrayList<>();
        List<Integer> others = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (worthTaking(s)) {
                (isTorchLike(s.getItem()) ? torches : others).add(i);
            }
        }
        List<Integer> from = !torches.isEmpty() ? torches : others;
        if (from.isEmpty()) {
            return false;
        }
        int slot = from.get(r.nextInt(from.size()));
        ItemStack s = c.getItem(slot);
        String id = Ver.itemId(s);
        s.shrink(1);
        c.setItem(slot, s.isEmpty() ? ItemStack.EMPTY : s);
        c.setChanged();
        o.taken.addLast(id);
        o.takenAt = now;
        o.note(day(level) + "i took your\n" + itemName(id) + ".\n\nyou did not\nnotice.");
        data.setDirty();
        return true;
    }

    /** "oak planks" for minecraft:oak_planks. */
    private static String itemName(String id) {
        return id.substring(id.indexOf(':') + 1).replace('_', ' ');
    }

    /**
     * Gives back the oldest thing it took: out in the open, at night, far from their home, 10 to 22 blocks in front of
     * them. A torch or lantern is put down lit; anything else lies on the ground and never despawns.
     */
    public static boolean giveBack(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean forced) {
        ServerLevel level = Ver.level(p);
        PlayerBehaviorProfile prof = data.profileOrNull(p.getUUID());
        if (prof == null || prof.omens.taken.isEmpty()) {
            return false;
        }
        OmenNotes o = prof.omens;
        long now = level.getGameTime();
        if (!forced && (now - o.takenAt < GIVE_BACK_AFTER_TICKS || !Ver.night(level) || level.dimension() != Level.OVERWORLD
                || SpotFinder.placeOf(level, p, null) != SpotFinder.Place.SURFACE
                || prof.isNearHome(Ver.dim(level), p.blockPosition(), 40))) {
            return false;
        }
        String id = o.taken.peekFirst();
        Item item = Ver.item(id);
        if (item == null || item == Items.AIR) {
            o.taken.pollFirst(); // (from a mod that is gone now)
            data.setDirty();
            return false;
        }
        Vec3 look = Hauntings.flatLook(p);
        BlockPos spot = null;
        for (int i = 0; i < 10 && spot == null; i++) {
            Vec3 v = SpotFinder.findSpawn(level, p, 10, 22, look, false, false, r);
            if (v != null && SpotFinder.isDry(level, BlockPos.containing(v)) && level.getBlockState(BlockPos.containing(v)).isAir()) {
                spot = BlockPos.containing(v);
            }
        }
        if (spot == null) {
            return false;
        }
        boolean placed = false;
        if (isTorchLike(item)) {
            BlockState s = Block.byItem(item).defaultBlockState();
            if (s.canSurvive(level, spot)) {
                level.setBlockAndUpdate(spot, s);
                placed = true;
            }
        }
        if (!placed) {
            ItemEntity e = new ItemEntity(level, spot.getX() + 0.5, spot.getY() + 0.05, spot.getZ() + 0.5, new ItemStack(item), 0, 0, 0);
            e.setUnlimitedLifetime(); // it waits there for them, however long it takes
            if (!level.addFreshEntity(e)) {
                return false;
            }
        }
        o.taken.pollFirst();
        o.note(day(level) + "i gave back\nyour " + itemName(id) + ".\n\nit is out\nin the fog,\nnear " + near(spot) + ".\n\ncome and get it.");
        data.setDirty();
        return true;
    }

    // =================================================================== the fake save screen

    /** Still someone it may scare, in the same world. */
    private static boolean stillThere(ServerPlayer p, ServerLevel level) {
        return !p.hasDisconnected() && p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == level
                && !LurkerDirector.isHunted(p.getUUID()) && LurkerDirector.leftAloneTicks(p) == 0;
    }

    /**
     * Very rarely, at night, out in the open: their screen goes black with "Saving world..." for 2.5 to 4 seconds.
     * Just before it comes back, it steps out a little way in front of them, standing upright, off to one side of
     * where they look. It never attacks: it is gone the moment they look straight at it.
     */
    public static boolean fakeSave(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean forced) {
        ServerLevel level = Ver.level(p);
        if (!Ver.hasMod(p) || !forced && (!FogLurkerConfig.COMMON.jumpscares.get() || !Ver.night(level))) {
            return false;
        }
        PlayerBehaviorProfile prof = data.profile(p.getUUID());
        long now = level.getGameTime();
        if (!forced && now - prof.omens.lastFakeSaveAt < FAKE_SAVE_GAP_TICKS) {
            return false;
        }
        if (!p.onGround() || p.isInWater() || p.isInLava() || p.isFallFlying() || p.isSleeping() || p.isPassenger()
                || !stillThere(p, level) || !LurkerDirector.uprightFits(level, p)) {
            return false;
        }
        Vec3 spot = LurkerDirector.uprightSpotInFront(level, p, r);
        if (spot == null) {
            return false;
        }
        int hold = 50 + r.nextInt(31);
        Ver.send(p, OmenPacket.fakeSave(hold));
        prof.omens.lastFakeSaveAt = now;
        data.setDirty();
        Hauntings.later(Ver.server(p), hold - 6, () -> {
            if (stillThere(p, level)) {
                LurkerDirector.spawnUprightAt(p, spot);
            }
        });
        return true;
    }

    /** For the game tests: what the fake save screen would do right now, without the screen. */
    public static FogLurkerEntity fakeSaveFigureForTests(ServerPlayer p, RandomSource r) {
        Vec3 spot = LurkerDirector.uprightSpotInFront(Ver.level(p), p, r);
        return spot == null ? null : LurkerDirector.spawnUprightAt(p, spot);
    }

    // =================================================================== faces in the windows

    /** A window block with open air outside it (a side where the sky is). */
    static boolean windowToOutside(ServerLevel level, BlockPos pos) {
        if (!Hauntings.isWindow(level, pos, level.getBlockState(pos))) {
            return false;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).isAir() && level.canSeeSky(n)) {
                return true;
            }
        }
        return false;
    }

    /** The windows near them that look outside, nearest first (at most 12). */
    public static List<BlockPos> windowsNear(ServerLevel level, BlockPos at) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-12, -3, -12), at.offset(12, 5, 12))) {
            if (level.isLoaded(pos) && windowToOutside(level, pos)) {
                found.add(pos.immutable());
            }
        }
        found.sort((a, b) -> Double.compare(a.distSqr(at), b.distSqr(at)));
        return found.size() > 12 ? found.subList(0, 12) : found;
    }

    /**
     * At night, at their home, while they are inside: for the next minute, the first of their windows they look
     * straight at has its face in it, outside the glass, for a split second. Only on their screen.
     */
    public static boolean windowFace(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean forced) {
        ServerLevel level = Ver.level(p);
        if (!Ver.hasMod(p) || !forced && !Ver.night(level)) {
            return false;
        }
        PlayerBehaviorProfile prof = data.profileOrNull(p.getUUID());
        if (!forced && (prof == null || !prof.isNearHome(Ver.dim(level), p.blockPosition(), 24))) {
            return false;
        }
        if (level.canSeeSky(BlockPos.containing(p.getEyePosition()))) {
            return false; // they must be inside
        }
        List<BlockPos> windows = windowsNear(level, p.blockPosition());
        if (windows.isEmpty()) {
            return false;
        }
        Ver.send(p, OmenPacket.windows(WINDOW_WAIT_TICKS, windows.stream().mapToLong(BlockPos::asLong).toArray()));
        return true;
    }
}
