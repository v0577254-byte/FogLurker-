package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.learning.OmenNotes;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.network.OmenPacket;
import com.foglurker.registry.ModBlocks;
import com.foglurker.util.Ver;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Signs and paranoia (Christmas update, features 11–15), run as hauntings (see {@link Hauntings}). Each one can be
 * switched off on its own and has its own wait per player, saved with the player (so a restart does not reset it).
 * <ul>
 *   <li>{@link #present}: a Corrupted Present is left out in the open behind them, away from any build.</li>
 *   <li>{@link #prophecy}: a Book of Prophecies by ??? turns up where the haunted books do. What it foretells is more
 *       likely to happen for a while, never certain.</li>
 *   <li>{@link #tree}: a decorated tree stands far off in the dark or the snow, drawn on their game only, and is gone
 *       when they come near.</li>
 *   <li>{@link #falseDeath}: a death message that is not one: in its own style, marked as an omen, about someone who
 *       does not exist, shown to that player alone.</li>
 *   <li>{@link #disturb}: their things in one of their own chests at home are moved round inside that chest (nothing
 *       taken, added or changed), or the lid lifts on its own while they are near (the visual-only setting).</li>
 * </ul>
 */
public final class SignsOmens {
    public enum Omen {
        PRESENT, PROPHECY, TREE, FALSE_DEATH, DISTURB
    }

    private SignsOmens() {
    }

    /** Game tests: they run in sealed rooms underground; this lets "open to the sky" hold there. */
    public static volatile boolean openSkyForTests;

    private static boolean sky(ServerLevel level, BlockPos pos) {
        return openSkyForTests || level.canSeeSky(pos);
    }

    // =================================================================== waits (saved with the player)

    static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    static long cooldownTicks(Omen omen) {
        var c = FogLurkerConfig.COMMON;
        int minutes = switch (omen) {
            case PRESENT -> c.presentCooldownMinutes.get();
            case PROPHECY -> c.prophecyCooldownMinutes.get();
            case TREE -> c.christmasTreeCooldownMinutes.get();
            case FALSE_DEATH -> c.falseDeathCooldownMinutes.get();
            case DISTURB -> c.disturbCooldownMinutes.get();
        };
        return minutes * 1200L;
    }

    static boolean enabled(Omen omen) {
        var c = FogLurkerConfig.COMMON;
        return switch (omen) {
            case PRESENT -> c.corruptedPresents.get() && c.presentWeight.get() > 0;
            case PROPHECY -> c.prophecies.get();
            case TREE -> c.christmasTree.get();
            case FALSE_DEATH -> c.falseDeathMessages.get();
            case DISTURB -> disturbMode() != DisturbMode.OFF;
        };
    }

    public static boolean ready(OmenNotes o, Omen omen, long now) {
        Long at = o.signsAt.get(omen.name());
        return at == null || now - at >= cooldownTicks(omen) || now < at; // (a clock that went back: not stuck)
    }

    static void used(ServerPlayer p, FogLurkerSavedData data, Omen omen) {
        data.profile(p.getUUID()).omens.signsAt.put(omen.name(), now(p));
        data.setDirty();
    }

    private static boolean can(ServerPlayer p, FogLurkerSavedData data, Omen omen) {
        return enabled(omen) && ready(data.profile(p.getUUID()).omens, omen, now(p)) && p.level().dimension() == Level.OVERWORLD;
    }

    // =================================================================== 11. corrupted presents

    /** A present is left 8 to 20 blocks away... */
    static final double PRESENT_MIN = 8;
    static final double PRESENT_MAX = 20;
    /** ...never this close to anyone's home or to any chest, furnace, sign or other block entity (someone's build). */
    static final int PRESENT_HOME_CLEAR = 32;
    static final int PRESENT_BUILD_CLEAR = 6;
    /** Unopened, it is gone again after three in-game days (when its chunk is loaded). */
    public static final long PRESENT_LIFE = 24000L * 3;

    public static boolean present(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!can(p, data, Omen.PRESENT)) {
            return false;
        }
        ServerLevel level = p.serverLevel();
        if (!openSkyForTests && SpotFinder.placeOf(level, p, null) != SpotFinder.Place.SURFACE) {
            return false; // out in the open only
        }
        OmenNotes o = data.profile(p.getUUID()).omens;
        prunePresents(p.server, o, now(p));
        if (o.presents.size() >= OmenNotes.MAX_PRESENTS) {
            return false; // they have not found the last ones yet
        }
        BlockPos spot = presentSpot(p, data, r);
        if (spot == null) {
            return false;
        }
        if (!level.setBlock(spot, ModBlocks.CORRUPTED_PRESENT.get().defaultBlockState(), 3)) {
            return false;
        }
        o.presents.add(new OmenNotes.Present(Ver.dim(level), spot.asLong(), now(p)));
        o.note(Omens.day(level) + "i left you\nsomething,\nnear " + Omens.near(spot) + ".\n\ni wrapped it\nmyself.");
        // A faint jingle behind them, only for them.
        Hauntings.play(p, level, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, Vec3.atCenterOf(spot), 0.6F, 0.5F);
        used(p, data, Omen.PRESENT);
        return true;
    }

    /**
     * Somewhere a present can lie: behind them (they turn round and it is there), on natural ground (dirt, grass,
     * sand, snow, stone, gravel) open to the sky, in air (never replacing a block), loaded, dry, where they may build
     * (spawn protection and the world border), and well away from homes and anything that looks like a build.
     */
    @Nullable
    public static BlockPos presentSpot(ServerPlayer p, @Nullable FogLurkerSavedData data, RandomSource r) {
        ServerLevel level = p.serverLevel();
        Vec3 look = Hauntings.flatLook(p);
        double back = Math.atan2(-look.z, -look.x);
        for (int attempt = 0; attempt < 12; attempt++) {
            double a = back + (r.nextDouble() - 0.5) * Math.toRadians(120);
            double d = PRESENT_MIN + r.nextDouble() * (PRESENT_MAX - PRESENT_MIN);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            BlockPos at = SpotFinder.ground(level, x, z, p.getBlockY(), true);
            if (at != null && presentFits(level, p, data, at)) {
                return at;
            }
        }
        return null;
    }

    public static boolean presentFits(ServerLevel level, ServerPlayer p, @Nullable FogLurkerSavedData data, BlockPos at) {
        if (!level.isLoaded(at) || !level.getBlockState(at).isAir() || !sky(level, at) || !level.mayInteract(p, at)) {
            return false;
        }
        BlockState ground = level.getBlockState(at.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.GRAVEL)
                || ground.is(BlockTags.BASE_STONE_OVERWORLD)) || !ground.isFaceSturdy(level, at.below(), Direction.UP)) {
            return false; // natural ground only: never on planks, a floor or a roof
        }
        if (data != null) {
            String dim = Ver.dim(level);
            for (PlayerBehaviorProfile prof : data.profiles().values()) {
                if (prof.isNearHome(dim, at, PRESENT_HOME_CLEAR)) {
                    return false;
                }
            }
        }
        return !nearBlockEntity(level, at, PRESENT_BUILD_CLEAR);
    }

    /** A block entity (a chest, a furnace, a sign, a bed...) within {@code range}: someone builds here. Loaded chunks only. */
    static boolean nearBlockEntity(ServerLevel level, BlockPos at, int range) {
        for (int cx = (at.getX() - range) >> 4; cx <= (at.getX() + range) >> 4; cx++) {
            for (int cz = (at.getZ() - range) >> 4; cz <= (at.getZ() + range) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    return true; // unknown: as if built on
                }
                for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                    if (pos.closerThan(at, range)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Forgets presents that were opened or broken, and takes away (quietly) ones left unopened too long. */
    public static void prunePresents(net.minecraft.server.MinecraftServer server, OmenNotes o, long now) {
        for (Iterator<OmenNotes.Present> it = o.presents.iterator(); it.hasNext(); ) {
            OmenNotes.Present pr = it.next();
            ServerLevel level = null;
            for (ServerLevel l : server.getAllLevels()) {
                if (Ver.dim(l).equals(pr.dim())) {
                    level = l;
                }
            }
            BlockPos pos = BlockPos.of(pr.pos());
            if (level == null) {
                it.remove();
                continue;
            }
            if (!level.isLoaded(pos)) {
                if (now - pr.placedAt() > PRESENT_LIFE * 2) {
                    it.remove(); // long forgotten where nobody goes: stop counting it (it stays, a present for someone)
                }
                continue;
            }
            if (!level.getBlockState(pos).is(ModBlocks.CORRUPTED_PRESENT.get())) {
                it.remove(); // opened or broken
            } else if (now - pr.placedAt() > PRESENT_LIFE) {
                level.removeBlock(pos, false); // nobody came for it: it is just gone (nothing drops)
                it.remove();
            }
        }
    }

    /** The notes that sometimes come in a present. */
    public static final String[] PRESENT_NOTES = {
            "for you\n\nfrom the one\nbehind you",
            "merry christmas\n\nmerry christmas\n\nmerry christmas",
            "i wrapped it\nmyself\n\ndo you\nlike it",
            "there was\nsomething else\nin here\n\nit got out",
            "you opened it\n\nso now\ni know\nyou are near",
            "open the next\none slowly"};

    /**
     * Unwraps a present: the block is removed first (so it opens once, whoever clicks and however fast), then what was
     * inside drops (its loot table) and sometimes a note.
     */
    public static boolean unwrap(ServerLevel level, BlockPos pos, ServerPlayer p) {
        return unwrap(level, pos, p, level.getRandom().nextInt(2) == 0);
    }

    public static boolean unwrap(ServerLevel level, BlockPos pos, ServerPlayer p, boolean note) {
        if (!level.getBlockState(pos).is(ModBlocks.CORRUPTED_PRESENT.get())) {
            return false;
        }
        if (!level.destroyBlock(pos, true, p)) {
            return false; // (someone else got there first)
        }
        if (note) {
            RandomSource r = level.getRandom();
            ItemStack paper = Ver.writtenBook("A Note", "???", List.of(PRESENT_NOTES[r.nextInt(PRESENT_NOTES.length)]));
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, paper);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
        level.playSound(null, pos, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 0.8F, 0.7F);
        return true;
    }

    // =================================================================== 12. the book of prophecies

    public static final String PROPHECY_TITLE = "Book of Prophecies";
    public static final String PROPHECY_AUTHOR = "???";
    /** A prophecy makes its omen this much more likely (as a haunting weight) until it comes true or runs out. */
    public static final int PROPHECY_BOOST = 3;
    /** ...for at most this long (two in-game days). */
    public static final long PROPHECY_LIFE = 24000L * 2;

    /**
     * What it foretells, by haunting kind. Each page fits a book page (at most 19 characters a line, 14 lines), says
     * "will" but never "for certain", and names nothing real: no player, no place, no date.
     */
    public static final java.util.Map<Hauntings.Kind, String[]> FORETOLD = new java.util.EnumMap<>(Hauntings.Kind.class);

    static {
        FORETOLD.put(Hauntings.Kind.BELL, new String[]{
                "a bell that\nno one rings\nwill ring\nfor you\n\ncount to three",
                "when the cracked\nbell speaks\n\ndo not go\nto the church"});
        FORETOLD.put(Hauntings.Kind.FALSE_SALVATION, new String[]{
                "the clouds\nwill open\n\nand nothing\nwill come down",
                "look up\nwhen the sky\ntears open\n\nit is not\nfor you"});
        FORETOLD.put(Hauntings.Kind.FOOTPRINTS, new String[]{
                "there will be\nsteps in\nthe snow\n\nthey will stop\nwhere you\nstand"});
        FORETOLD.put(Hauntings.Kind.FROZEN, new String[]{
                "in the falling\nsnow someone\nwill stand\nvery still\n\ndo not wave"});
        FORETOLD.put(Hauntings.Kind.PRESENT, new String[]{
                "something will\nbe left for you\nout in\nthe cold\n\nwrapped\nwith care"});
        FORETOLD.put(Hauntings.Kind.TREE, new String[]{
                "a tree will\nbe dressed\nfar away\n\nit will not\nbe there\nwhen you\narrive"});
        FORETOLD.put(Hauntings.Kind.KNOCK, new String[]{
                "someone\nwill knock\n\nno one\nwill be there"});
        FORETOLD.put(Hauntings.Kind.FALSE_DEATH, new String[]{
                "you will read\nthat someone\ndied\n\nit will not\nbe true\n\nnot yet"});
        FORETOLD.put(Hauntings.Kind.DISTURB, new String[]{
                "your things\nwill not be\nwhere you\nleft them\n\nnothing will\nbe missing"});
    }

    public static final String PROPHECY_COVER = "the book of\nprophecies\n\n\nsome of this\nhas already\nhappened\n\nsome of it\nmay not";
    public static final String[] PROPHECY_LAST = {
            "??? sees\nfurther\nthan i do\n\nthe one above\nthe clouds\nanswers once",
            "none of this\nis certain\n\nall of it\nis close",
            "when it\nhappens\n\nremember\nwho told you"};

    /** Whether the haunting a prophecy speaks of is switched on (a prophecy never foretells what cannot come). */
    public static boolean canComeTrue(Hauntings.Kind k) {
        var c = FogLurkerConfig.COMMON;
        return switch (k) {
            case BELL, FALSE_SALVATION, FOOTPRINTS, FROZEN -> WinterOmens.enabled(WinterOmens.Omen.valueOf(
                    k == Hauntings.Kind.BELL ? "BELL" : k.name()));
            case PRESENT -> enabled(Omen.PRESENT);
            case TREE -> enabled(Omen.TREE);
            case FALSE_DEATH -> enabled(Omen.FALSE_DEATH);
            case DISTURB -> enabled(Omen.DISTURB);
            case KNOCK -> c.hauntings.get();
            default -> false;
        };
    }

    /** The book: the cover, two or three things foretold, and a last page. At most five pages. */
    public static ItemStack prophecyBook(List<Hauntings.Kind> foretold, RandomSource r) {
        List<String> pages = new ArrayList<>();
        pages.add(PROPHECY_COVER);
        for (Hauntings.Kind k : foretold) {
            String[] options = FORETOLD.get(k);
            pages.add(options[r.nextInt(options.length)]);
        }
        pages.add(PROPHECY_LAST[r.nextInt(PROPHECY_LAST.length)]);
        ItemStack book = Ver.writtenBook(PROPHECY_TITLE, PROPHECY_AUTHOR, pages);
        book.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.literal(PROPHECY_TITLE).withStyle(s -> s.withColor(ChatFormatting.DARK_PURPLE).withItalic(false)));
        return book;
    }

    /** What a new book foretells: two or three kinds that are switched on, picked at random. */
    public static List<Hauntings.Kind> pickForetold(RandomSource r) {
        List<Hauntings.Kind> can = new ArrayList<>();
        for (Hauntings.Kind k : FORETOLD.keySet()) {
            if (canComeTrue(k)) {
                can.add(k);
            }
        }
        java.util.Collections.shuffle(can, new java.util.Random(r.nextLong()));
        return can.subList(0, Math.min(can.size(), 2 + r.nextInt(2)));
    }

    public static boolean prophecy(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!can(p, data, Omen.PROPHECY) || !FogLurkerConfig.COMMON.sabotage.get()) {
            return false;
        }
        List<Hauntings.Kind> foretold = pickForetold(r);
        if (foretold.isEmpty()) {
            return false;
        }
        if (!Hauntings.leaveBook(p, data, r, prophecyBook(foretold, r))) {
            return false; // nowhere for it (or a book came too lately): the haunted books' own limit applies
        }
        OmenNotes o = data.profile(p.getUUID()).omens;
        long now = now(p);
        o.prophecies.entrySet().removeIf(e -> e.getValue() <= now);
        for (Hauntings.Kind k : foretold) {
            if (o.prophecies.size() < OmenNotes.MAX_PROPHECIES || o.prophecies.containsKey(k.name())) {
                o.prophecies.put(k.name(), now + PROPHECY_LIFE);
            }
        }
        used(p, data, Omen.PROPHECY);
        return true;
    }

    /** A haunting weight's multiplier: {@link #PROPHECY_BOOST} while a prophecy of theirs foretells this kind. */
    public static int boost(Hauntings.Kind k, @Nullable PlayerBehaviorProfile prof, long now) {
        if (prof == null) {
            return 1;
        }
        Long until = prof.omens.prophecies.get(k.name());
        return until != null && until > now ? PROPHECY_BOOST : 1;
    }

    /** A haunting just happened: if it was foretold, the journal says so, and that prophecy is used up. */
    public static void cameTrue(ServerPlayer p, FogLurkerSavedData data, Hauntings.Kind k) {
        PlayerBehaviorProfile prof = data.profileOrNull(p.getUUID());
        if (prof == null) {
            return;
        }
        Long until = prof.omens.prophecies.remove(k.name());
        if (until != null && until > now(p)) {
            prof.omens.note(Omens.day(p.level()) + "it was written.\n\nyou should\nhave read\nfurther.");
            data.setDirty();
            com.foglurker.world.ModAdvancements.award(p, com.foglurker.world.ModAdvancements.HE_WAS_WATCHING);
        }
    }

    // =================================================================== 13. the christmas tree

    static final double TREE_MIN = 30;
    static final double TREE_MAX = 46;
    /** Gone after this long (a minute), if they never come near. */
    public static final int TREE_TICKS = 1200;

    public static boolean tree(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        return tree(p, data, r, Ver.night(p.level()) || WinterOmens.snowingOn(p));
    }

    /** {@code darkOrSnowing}: it is night, or snow falls on them (the game tests pass it). */
    public static boolean tree(ServerPlayer p, FogLurkerSavedData data, RandomSource r, boolean darkOrSnowing) {
        if (!darkOrSnowing || !can(p, data, Omen.TREE) || !(WinterOmens.everyoneHasModForTests || Ver.hasMod(p))) {
            return false; // (in the dark or the falling snow only)
        }
        BlockPos spot = treeSpot(p, r);
        if (spot == null) {
            return false;
        }
        Ver.send(p, OmenPacket.tree(TREE_TICKS, spot.asLong()));
        used(p, data, Omen.TREE);
        return true;
    }

    /**
     * A clearing {@link #TREE_MIN}–{@link #TREE_MAX} blocks off, to one side of where they look, open to the sky, with
     * room for a tree 5 wide and 8 tall, that they can see from where they stand. Null if there is none.
     */
    @Nullable
    public static BlockPos treeSpot(ServerPlayer p, RandomSource r) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 look = Hauntings.flatLook(p);
        double yaw = Math.atan2(look.z, look.x);
        for (int attempt = 0; attempt < 12; attempt++) {
            double side = Math.toRadians(10 + r.nextDouble() * 35) * (r.nextBoolean() ? 1 : -1);
            double d = TREE_MIN + r.nextDouble() * (TREE_MAX - TREE_MIN);
            int x = (int) Math.floor(p.getX() + Math.cos(yaw + side) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(yaw + side) * d);
            BlockPos ground = SpotFinder.ground(level, x, z, p.getBlockY(), true);
            if (ground == null || !sky(level, ground)) {
                continue;
            }
            AABB room = new AABB(ground.getX() - 2, ground.getY(), ground.getZ() - 2, ground.getX() + 3, ground.getY() + 8, ground.getZ() + 3);
            if (!level.noCollision(room)) {
                continue;
            }
            Vec3 middle = Vec3.atBottomCenterOf(ground).add(0, 3, 0);
            if (level.clip(new ClipContext(eye, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
                continue;
            }
            return ground;
        }
        return null;
    }

    // =================================================================== 14. false death messages

    /** Nobody real: the faces it wears, as it would name them. */
    public static final String[] ALIASES = {"The Shepherd", "The Wandering Trader", "A Lost Traveller", "The Stranger",
            "The Little One", "The Hunter", "The Woodcutter", "The One Who Waved"};
    static final String[] DEATH_LINES = {
            "%s walked into the fog and did not come back",
            "%s was found by something wearing their face",
            "%s answered the knock",
            "%s opened the present",
            "%s followed the bells",
            "%s looked up when the sky opened",
            "%s heard their own voice in the trees"};
    /** What the message says when you hover over it: it is not real. */
    public static final String FALSE_DEATH_HOVER = "A Fog Lurker omen. Nobody died.";
    /** The mark at its start, so it never reads as a real death message. */
    public static final String FALSE_DEATH_MARK = "~ ";

    /**
     * The message: a dark purple "~", then the line in grey italics (real death messages are plain white), about
     * someone who does not exist, with a hover text that says it is an omen.
     */
    public static Component falseDeathMessage(RandomSource r) {
        String line = String.format(Locale.ROOT, DEATH_LINES[r.nextInt(DEATH_LINES.length)], ALIASES[r.nextInt(ALIASES.length)]);
        HoverEvent hover = new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(FALSE_DEATH_HOVER).withStyle(ChatFormatting.GRAY));
        return Component.literal(FALSE_DEATH_MARK).withStyle(s -> s.withColor(ChatFormatting.DARK_PURPLE).withHoverEvent(hover))
                .append(Component.literal(line).withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(true).withHoverEvent(hover)));
    }

    /** Only to this player: never broadcast, never logged, no death counted anywhere. */
    public static boolean falseDeath(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!can(p, data, Omen.FALSE_DEATH)) {
            return false;
        }
        p.sendSystemMessage(falseDeathMessage(r));
        used(p, data, Omen.FALSE_DEATH);
        return true;
    }

    // =================================================================== 15. disturbed belongings

    public enum DisturbMode {
        /** Their things are moved round inside one of their chests (nothing taken, added or changed). */
        REARRANGE,
        /** Only the lid lifts on its own while they are near: nothing inside is touched. */
        VISUAL,
        OFF
    }

    /** For the game tests: the mode to use instead of the setting (null: the setting). */
    public static DisturbMode modeForTests;

    public static DisturbMode disturbMode() {
        if (modeForTests != null) {
            return modeForTests; // (tests: changing the config file mid-run races with Forge re-reading it)
        }
        String s = FogLurkerConfig.COMMON.disturbedBelongings.get().trim().toLowerCase(Locale.ROOT);
        return switch (s) {
            case "visual", "visual_only", "visual-only" -> DisturbMode.VISUAL;
            case "off", "false", "none" -> DisturbMode.OFF;
            default -> DisturbMode.REARRANGE;
        };
    }

    /** How they are moved round. */
    public enum Arrangement {
        /** Every slot's stack goes to the mirror slot: the last row first, right to left. */
        REVERSE,
        /** A few stacks swap places. */
        SWAP,
        /** Everything is pulled into two eyes and a mouth (a 27-slot chest with few stacks). */
        FACE
    }

    /** The slots of the face in a 27-slot chest (3 rows of 9): eyes, then the mouth, then the rest of the mouth. */
    static final int[] FACE = {2, 6, 19, 20, 21, 22, 23, 18, 24, 11, 15};

    /** Nobody may be this close to a chest while it is gone through. */
    static final double DISTURB_ALONE = 12;
    /** The visual-only version: they are this close (and no closer than 3). */
    static final double LID_MAX = 14;

    public static boolean disturb(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!can(p, data, Omen.DISTURB)) {
            return false;
        }
        DisturbMode mode = disturbMode();
        List<BlockPos> chests = disturbable(p, data, mode == DisturbMode.REARRANGE);
        if (chests.isEmpty()) {
            return false;
        }
        BlockPos pos = chests.get(r.nextInt(chests.size()));
        ServerLevel level = p.serverLevel();
        if (mode == DisturbMode.VISUAL) {
            if (!lid(p, level, pos)) {
                return false;
            }
        } else {
            Container c = (Container) level.getBlockEntity(pos);
            Arrangement how = Arrangement.values()[r.nextInt(Arrangement.values().length)];
            if (!rearrange(c, how, r) && !rearrange(c, Arrangement.SWAP, r)) {
                return false; // nothing to move (one stack, or all the same)
            }
            if (r.nextInt(3) == 0) {
                leaveClue(c);
            }
            if (r.nextBoolean()) {
                data.profile(p.getUUID()).omens.note(Omens.day(level) + "i went through\nyour things\nnear "
                        + Omens.near(pos) + ".\n\nnothing is\nmissing.\n\ncheck.");
            }
        }
        used(p, data, Omen.DISTURB);
        return true;
    }

    /**
     * Their own chests and barrels at home: ones they opened themselves and nobody else has, plain vanilla ones (never
     * an ender chest, a shulker box or another mod's storage), not locked, not a loot chest nobody opened, not open
     * now, with no hopper next to it, where they may build. {@code alone}: nobody within {@link #DISTURB_ALONE};
     * otherwise (the lid) they are 3 to {@link #LID_MAX} blocks from it.
     */
    public static List<BlockPos> disturbable(ServerPlayer p, FogLurkerSavedData data, boolean alone) {
        ServerLevel level = p.serverLevel();
        PlayerBehaviorProfile prof = data.profileOrNull(p.getUUID());
        List<BlockPos> found = new ArrayList<>();
        if (prof == null || !prof.homeKnown || !prof.homeDim.equals(Ver.dim(level))) {
            return found;
        }
        BlockPos home = prof.home();
        for (long key : prof.openedContainers) {
            BlockPos pos = BlockPos.of(key);
            if (!pos.closerThan(home, 16) || !level.isLoaded(pos) || Hauntings.openedByOthers(data, p, pos)
                    || !level.mayInteract(p, pos)) {
                continue;
            }
            if (alone ? anyoneNear(level, pos, DISTURB_ALONE)
                    : !pos.closerThan(p.blockPosition(), LID_MAX) || pos.closerThan(p.blockPosition(), 3)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || !(be instanceof Container) || !plainStorage(be) || isOpen(level, pos, be) || hopperNext(level, pos)) {
                continue;
            }
            var tag = be.saveWithoutMetadata(level.registryAccess());
            if (tag.contains("LootTable") || tag.contains("Lock")
                    || be instanceof net.minecraft.world.RandomizableContainer rc && rc.getLootTable() != null) {
                continue;
            }
            found.add(pos.immutable());
        }
        return found;
    }

    /** A vanilla chest, trapped chest or barrel: nothing that merely looks like one. */
    static boolean plainStorage(BlockEntity be) {
        BlockEntityType<?> t = be.getType();
        return t == BlockEntityType.CHEST || t == BlockEntityType.TRAPPED_CHEST || t == BlockEntityType.BARREL;
    }

    static boolean isOpen(ServerLevel level, BlockPos pos, BlockEntity be) {
        if (be instanceof ChestBlockEntity) {
            return ChestBlockEntity.getOpenCount(level, pos) > 0;
        }
        BlockState s = level.getBlockState(pos);
        return s.hasProperty(BarrelBlock.OPEN) && s.getValue(BarrelBlock.OPEN);
    }

    /** A hopper on any side: something else is moving things in or out. */
    static boolean hopperNext(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(pos.relative(d)) instanceof HopperBlockEntity) {
                return true;
            }
        }
        return !level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.MinecartHopper.class, new AABB(pos).inflate(1.5)).isEmpty();
    }

    static boolean anyoneNear(ServerLevel level, BlockPos pos, double range) {
        for (ServerPlayer other : level.players()) {
            if (other.blockPosition().closerThan(pos, range)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Moves the stacks round inside this one container, in one go: every stack goes to exactly one slot (the same
     * object, so its count and every tag stay exactly as they were). Nothing is copied, split, merged or dropped.
     *
     * @return whether anything moved
     */
    public static boolean rearrange(Container c, Arrangement how, RandomSource r) {
        int n = c.getContainerSize();
        ItemStack[] old = new ItemStack[n];
        int stacks = 0;
        for (int i = 0; i < n; i++) {
            old[i] = c.getItem(i);
            if (!old[i].isEmpty()) {
                stacks++;
            }
        }
        if (stacks < 2) {
            return false;
        }
        int[] from = permutation(old, how, r);
        if (from == null) {
            return false;
        }
        boolean moved = false;
        for (int i = 0; i < n; i++) {
            if (from[i] != i && !ItemStack.matches(old[from[i]], old[i])) {
                moved = true;
            }
        }
        if (!moved) {
            return false;
        }
        for (int i = 0; i < n; i++) {
            c.setItem(i, old[from[i]]);
        }
        c.setChanged();
        return true;
    }

    /** {@code from[i]}: the slot whose stack goes to slot i (a permutation), or null if this arrangement does not fit. */
    @Nullable
    static int[] permutation(ItemStack[] old, Arrangement how, RandomSource r) {
        int n = old.length;
        int[] from = new int[n];
        for (int i = 0; i < n; i++) {
            from[i] = i;
        }
        switch (how) {
            case REVERSE -> {
                for (int i = 0; i < n; i++) {
                    from[i] = n - 1 - i;
                }
            }
            case SWAP -> {
                List<Integer> full = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    if (!old[i].isEmpty()) {
                        full.add(i);
                    }
                }
                int swaps = 3 + r.nextInt(4);
                for (int s = 0; s < swaps; s++) {
                    int a = full.get(r.nextInt(full.size()));
                    int b = r.nextInt(n);
                    int t = from[a];
                    from[a] = from[b];
                    from[b] = t;
                }
            }
            case FACE -> {
                List<Integer> full = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    if (!old[i].isEmpty()) {
                        full.add(i);
                    }
                }
                if (n != 27 || full.size() > FACE.length) {
                    return null;
                }
                boolean[] taken = new boolean[n];
                int[] to = new int[n]; // where each slot's stack goes
                java.util.Arrays.fill(to, -1);
                for (int k = 0; k < full.size(); k++) {
                    to[full.get(k)] = FACE[k];
                    taken[FACE[k]] = true;
                }
                int free = 0; // the empty slots fill the rest, in order
                for (int i = 0; i < n; i++) {
                    if (to[i] < 0) {
                        while (taken[free]) {
                            free++;
                        }
                        to[i] = free;
                        taken[free] = true;
                    }
                }
                for (int i = 0; i < n; i++) {
                    from[to[i]] = i;
                }
            }
        }
        return from;
    }

    /** A small note in a free slot, if there is one: "it was me". */
    static void leaveClue(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (c.getItem(i).isEmpty()) {
                c.setItem(i, Ver.writtenBook("A Note", "???", List.of("i tidied up\n\nyou are\nwelcome")));
                c.setChanged();
                return;
            }
        }
    }

    /** The visual-only version: the lid lifts and falls again by itself while they watch. Nothing inside is touched. */
    static boolean lid(ServerPlayer p, ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity) {
            level.blockEvent(pos, s.getBlock(), 1, 1); // the lid opens (what a chest's own opening sends)
            Hauntings.play(p, level, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.5F, 0.8F);
            Hauntings.later(p.server, 30, () -> {
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity && ChestBlockEntity.getOpenCount(level, pos) == 0) {
                    level.blockEvent(pos, level.getBlockState(pos).getBlock(), 1, 0);
                    Hauntings.play(p, level, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.5F, 0.8F);
                }
            });
            return true;
        }
        if (s.hasProperty(BarrelBlock.OPEN)) {
            level.setBlock(pos, s.setValue(BarrelBlock.OPEN, true), 3);
            Hauntings.play(p, level, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.5F, 0.8F);
            Hauntings.later(p.server, 30, () -> {
                // (Closed again the way a barrel closes itself: only if nobody has it open by then.)
                if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel) {
                    barrel.recheckOpen();
                    Hauntings.play(p, level, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.5F, 0.8F);
                }
            });
            return true;
        }
        return false;
    }
}
