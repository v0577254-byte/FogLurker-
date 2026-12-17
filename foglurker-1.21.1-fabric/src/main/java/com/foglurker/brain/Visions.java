package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hallucinations and false multiplayer events: two kinds of haunting (see Hauntings) that only ever exist on one
 * player's screen or in one player's chat. Nothing here places a block, makes an entity, hurts anyone, writes to the
 * server log or sends anything outside the game.
 *
 * <p><b>Hallucinations</b> (the server picks the place and the kind; the player's game draws it, see
 * client/Hallucinations, and draws nothing if that player turned hallucinations off): a shadow standing still in a
 * dark place; an animal that is gone when you look back; footsteps that follow yours and stop when you stop; a
 * building far off that is not there; a second shadow trailing yours; its true form for a moment.</p>
 *
 * <p><b>False multiplayer</b> (needs impersonateInChat and falseMultiplayer): two friends who are not online "join",
 * say a few short made-up lines to each other and "leave"; a friend "joins" and "leaves" without a word; or a friend
 * who is away stands far off and is gone when you come near. Only players who have played here in the last 30 days
 * and have not opted out of chat learning (which keeps their name and look out of fake chat), and only ever shown to
 * the one player being haunted.</p>
 */
public final class Visions {
    private Visions() {
    }

    /** At most one hallucination per player in this many ticks (3 minutes). */
    static final long HALLUCINATION_GAP = 3L * 60 * 20;
    private static final Map<UUID, Long> LAST_VISION = new HashMap<>();
    private static final Map<UUID, Long> LAST_FALSE_PLAYERS = new HashMap<>();
    static {
        com.foglurker.world.ServerStateReset.register("Visions", Visions::reset);
    }

    /** Game tests: when set, every vision sent is added here too (and anyone counts as having the mod). */
    @Nullable
    public static volatile List<OmenPacket> sentForTests;

    private static boolean hasMod(ServerPlayer p) {
        return sentForTests != null || net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, OmenPacket.TYPE);
    }

    private static void out(ServerPlayer p, OmenPacket packet) {
        List<OmenPacket> l = sentForTests;
        if (l != null) {
            l.add(packet);
        }
        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, OmenPacket.TYPE)) {
            ModNetwork.send(p, packet);
        }
    }

    /** Game tests run in a sealed room underground: there, count every spot as under the open sky. */
    public static volatile boolean openSkyForTests;

    private static boolean sky(ServerLevel level, BlockPos b) {
        return openSkyForTests || level.canSeeSky(b);
    }

    public static void reset() {
        LAST_VISION.clear();
        LAST_FALSE_PLAYERS.clear();
    }

    /** A player left: their waits go (no map grows forever on a busy server). */
    public static void forget(UUID player) {
        LAST_VISION.remove(player);
        LAST_FALSE_PLAYERS.remove(player);
    }

    // =================================================================== hallucinations

    public enum Kind { SHADOW, ANIMAL, STEPS, STRUCTURE, SECOND_SHADOW, GLIMPSE }

    /** One hallucination for {@code p}: @return true if one was sent */
    public static boolean hallucinate(ServerPlayer p, RandomSource r) {
        if (!FogLurkerConfig.COMMON.hallucinations.get() || !hasMod(p)) {
            return false; // (a player without the mod sees nothing: no point using up the haunting)
        }
        long now = p.server.overworld().getGameTime();
        Long last = LAST_VISION.get(p.getUUID());
        if (last != null && now - last < HALLUCINATION_GAP && now >= last) {
            return false;
        }
        List<Kind> kinds = new ArrayList<>(List.of(Kind.values()));
        while (!kinds.isEmpty()) {
            Kind k = pickWeighted(kinds, r);
            kinds.remove(k);
            if (send(p, k, r)) {
                LAST_VISION.put(p.getUUID(), now);
                return true;
            }
        }
        return false;
    }

    private static Kind pickWeighted(List<Kind> kinds, RandomSource r) {
        int total = 0;
        for (Kind k : kinds) {
            total += weight(k);
        }
        int roll = r.nextInt(Math.max(1, total));
        for (Kind k : kinds) {
            roll -= weight(k);
            if (roll < 0) {
                return k;
            }
        }
        return kinds.get(0);
    }

    static int weight(Kind k) {
        return switch (k) {
            case SHADOW, STEPS -> 4;
            case ANIMAL -> 3;
            case STRUCTURE, SECOND_SHADOW -> 2;
            case GLIMPSE -> 1;
        };
    }

    /** Sends one kind, if it fits where they are now (also used by the game tests). */
    public static boolean send(ServerPlayer p, Kind k, RandomSource r) {
        ServerLevel level = p.serverLevel();
        switch (k) {
            case SHADOW -> {
                // Somewhere dark they can see, 14 to 26 blocks off, a little to one side.
                BlockPos at = spotInView(p, 14, 26, 35, r, b -> level.getMaxLocalRawBrightness(b) <= 6);
                if (at == null) {
                    return false;
                }
                out(p, OmenPacket.vision(OmenPacket.SHADOW, 600, at.asLong()));
            }
            case ANIMAL -> {
                if (level.dimension() != Level.OVERWORLD) {
                    return false;
                }
                BlockPos at = spotInView(p, 12, 24, 40, r, b -> sky(level, b));
                if (at == null) {
                    return false;
                }
                out(p, OmenPacket.vision(OmenPacket.ANIMAL, 1200, at.asLong(), r.nextInt(4)));
            }
            case STEPS -> out(p, OmenPacket.vision(OmenPacket.STEPS, 400 + r.nextInt(400)));
            case STRUCTURE -> {
                if (level.dimension() != Level.OVERWORLD) {
                    return false;
                }
                BlockPos at = spotInView(p, 40, 70, 30, r, b -> sky(level, b));
                if (at == null) {
                    return false;
                }
                int facing = Direction.fromYRot(p.getYRot()).getOpposite().get2DDataValue();
                out(p, OmenPacket.vision(OmenPacket.STRUCTURE, 1200, at.asLong(), r.nextInt(3), facing));
            }
            case SECOND_SHADOW -> {
                if (!sky(level, p.blockPosition().above())) {
                    return false; // (a shadow needs the sky or a bright place to be seen)
                }
                out(p, OmenPacket.vision(OmenPacket.SECOND_SHADOW, 300 + r.nextInt(200)));
            }
            case GLIMPSE -> {
                BlockPos at = spotInView(p, 18, 28, 30, r, b -> true);
                if (at == null) {
                    return false;
                }
                out(p, OmenPacket.vision(OmenPacket.GLIMPSE, 8, at.asLong()));
            }
        }
        return true;
    }

    /**
     * A place to stand within {@code maxAngle} degrees of where they look, {@code min}..{@code max} blocks off, in plain
     * sight of their eyes (nothing between), that {@code ok} accepts. Never in water. A few tries, then null.
     */
    @Nullable
    static BlockPos spotInView(ServerPlayer p, int min, int max, int maxAngle, RandomSource r,
                               java.util.function.Predicate<BlockPos> ok) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        for (int attempt = 0; attempt < 10; attempt++) {
            double yaw = Math.toRadians(p.getYRot() + (r.nextDouble() * 2 - 1) * maxAngle);
            double d = min + r.nextDouble() * (max - min);
            int x = Mth.floor(p.getX() - Math.sin(yaw) * d);
            int z = Mth.floor(p.getZ() + Math.cos(yaw) * d);
            if (!level.hasChunkAt(new BlockPos(x, p.getBlockY(), z))) {
                continue;
            }
            BlockPos stand = standable(level, new BlockPos(x, p.getBlockY(), z));
            if (stand == null || !ok.test(stand)) {
                continue;
            }
            Vec3 chest = Vec3.atBottomCenterOf(stand).add(0, 1.2, 0);
            if (level.clip(new ClipContext(eye, chest, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
                return stand;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos standable(ServerLevel level, BlockPos near) {
        for (int dy = 6; dy >= -6; dy--) {
            BlockPos b = near.above(dy);
            if (level.getBlockState(b.below()).isFaceSturdy(level, b.below(), Direction.UP)
                    && level.getBlockState(b).getCollisionShape(level, b).isEmpty()
                    && level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()
                    && level.getFluidState(b).isEmpty() && level.getFluidState(b.below()).isEmpty()) {
                return b;
            }
        }
        return null;
    }

    // =================================================================== false multiplayer

    /** Players who play here (seen in 30 days), are not online, are not {@code p}, and did not opt out. */
    static List<Map.Entry<UUID, PlayerBehaviorProfile>> absentFriends(ServerPlayer p, FogLurkerSavedData data) {
        MinecraftServer server = p.server;
        List<Map.Entry<UUID, PlayerBehaviorProfile>> out = new ArrayList<>();
        for (Map.Entry<UUID, PlayerBehaviorProfile> e : data.profiles().entrySet()) {
            String name = e.getValue().lastKnownName;
            if (!e.getKey().equals(p.getUUID()) && name != null && name.matches("[A-Za-z0-9_]{1,16}") && !e.getValue().chatLearningOff
                    && e.getValue().recentlySeen(System.currentTimeMillis()) && server.getPlayerList().getPlayer(e.getKey()) == null) {
                out.add(e);
            }
        }
        return out;
    }

    /** Short made-up exchanges between two absent friends ({a}, {b}: them; {t}: the one reading). Original lines. */
    static final String[][][] TALKS = {
            {{"a", "anyone on?"}, {"b", "yeah"}, {"a", "who's that at spawn then"}, {"b", "not me"}},
            {{"a", "{t} you there?"}, {"b", "they're afk i think"}, {"a", "no they're moving"}, {"b", "wait"}},
            {{"b", "did you build something by {t}'s place"}, {"a", "no why"}, {"b", "nvm"}},
            {{"a", "stop following me"}, {"b", "i'm not even on"}},
            {{"a", "{t} turn around"}},
            {{"b", "where'd everyone go"}, {"a", "i'm right behind you"}, {"b", "no you're not"}},
    };

    /** One false multiplayer event for {@code p}: @return true if one started */
    public static boolean falseMultiplayer(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!FogLurkerConfig.COMMON.falseMultiplayer.get() || !FogLurkerConfig.COMMON.impersonateInChat.get()) {
            return false;
        }
        long now = p.server.overworld().getGameTime();
        Long last = LAST_FALSE_PLAYERS.get(p.getUUID());
        long gap = FogLurkerConfig.COMMON.falseMultiplayerCooldownMinutes.get() * 60L * 20L;
        if (last != null && now - last < gap && now >= last) {
            return false;
        }
        List<Map.Entry<UUID, PlayerBehaviorProfile>> friends = absentFriends(p, data);
        if (friends.isEmpty()) {
            return false;
        }
        int roll = r.nextInt(10);
        boolean ok;
        if (roll < 4 && friends.size() >= 2) {
            ok = conversation(p, friends, r);
        } else if (roll < 7 && hasMod(p)) {
            ok = friendFar(p, friends.get(r.nextInt(friends.size())), r);
        } else {
            ok = silentVisit(p, friends.get(r.nextInt(friends.size())), r);
        }
        if (ok) {
            LAST_FALSE_PLAYERS.put(p.getUUID(), now);
        }
        return ok;
    }

    /** Whether a delayed fake line may still be shown to {@code p} (the same rules as the ghost friend's). */
    static boolean stillFits(ServerPlayer p, List<Map.Entry<UUID, PlayerBehaviorProfile>> names) {
        MinecraftServer server = p.server;
        if (p.hasDisconnected() || !p.isAlive() || p.isCreative() || p.isSpectator() || LurkerDirector.isResting(server)
                || !FogLurkerConfig.COMMON.impersonateInChat.get() || !FogLurkerConfig.COMMON.falseMultiplayer.get()
                || !FogLurkerConfig.COMMON.hauntings.get() || !FogLurkerSavedData.get(server).naturalSpawning()
                || LurkerDirector.leftAloneTicks(p) > 0 || LurkerDirector.isHunted(p.getUUID())
                || com.foglurker.world.AfkTracker.isAfk(p)) {
            return false;
        }
        for (Map.Entry<UUID, PlayerBehaviorProfile> e : names) {
            if (e.getValue().chatLearningOff || server.getPlayerList().getPlayer(e.getKey()) != null) {
                return false; // opted out meanwhile, or the real one is on now
            }
        }
        return true;
    }

    /** Two absent friends "join", say a few lines to each other, and "leave". */
    static boolean conversation(ServerPlayer p, List<Map.Entry<UUID, PlayerBehaviorProfile>> friends, RandomSource r) {
        MinecraftServer server = p.server;
        List<Map.Entry<UUID, PlayerBehaviorProfile>> pool = new ArrayList<>(friends);
        Map.Entry<UUID, PlayerBehaviorProfile> a = pool.remove(r.nextInt(pool.size()));
        Map.Entry<UUID, PlayerBehaviorProfile> b = pool.remove(r.nextInt(pool.size()));
        List<Map.Entry<UUID, PlayerBehaviorProfile>> both = List.of(a, b);
        String an = a.getValue().lastKnownName;
        String bn = b.getValue().lastKnownName;
        String t = p.getGameProfile().getName();
        String[][] talk = TALKS[r.nextInt(TALKS.length)];
        p.sendSystemMessage(Component.translatable("multiplayer.player.joined", an).withStyle(ChatFormatting.YELLOW));
        int at = 40 + r.nextInt(60);
        boolean[] bJoined = {false}; // (b's "left" only follows a "joined" that was shown)
        Hauntings.later(server, at, () -> {
            if (stillFits(p, both)) {
                p.sendSystemMessage(Component.translatable("multiplayer.player.joined", bn).withStyle(ChatFormatting.YELLOW));
                bJoined[0] = true;
            }
        });
        boolean[] gone = {false};
        for (String[] line : talk) {
            at += 50 + r.nextInt(70);
            String who = line[0].equals("a") ? an : bn;
            String text = line[1].replace("{t}", t).replace("{a}", an).replace("{b}", bn);
            Hauntings.later(server, at, () -> {
                if (!gone[0] && bJoined[0] && stillFits(p, both)) {
                    p.sendSystemMessage(Component.translatable("chat.type.text", who, text));
                }
            });
        }
        at += 80 + r.nextInt(80);
        // (Always sent, even if hauntings were switched off meanwhile: they close the fake "joined" lines.)
        Hauntings.laterClosing(server, at, () -> {
            gone[0] = true;
            leave(p, a);
        });
        Hauntings.laterClosing(server, at + 20 + r.nextInt(40), () -> {
            if (bJoined[0]) {
                leave(p, b);
            }
        });
        return true;
    }

    /** A friend "joins" and, a few seconds later, "leaves", without a word. */
    static boolean silentVisit(ServerPlayer p, Map.Entry<UUID, PlayerBehaviorProfile> f, RandomSource r) {
        p.sendSystemMessage(Component.translatable("multiplayer.player.joined", f.getValue().lastKnownName).withStyle(ChatFormatting.YELLOW));
        Hauntings.laterClosing(p.server, 60 + r.nextInt(100), () -> leave(p, f));
        return true;
    }

    private static void leave(ServerPlayer p, Map.Entry<UUID, PlayerBehaviorProfile> f) {
        // (Not if they opted out meanwhile: their name stays out of fake chat, even to close a "joined".)
        if (!p.hasDisconnected() && !f.getValue().chatLearningOff && p.server.getPlayerList().getPlayer(f.getKey()) == null) {
            p.sendSystemMessage(Component.translatable("multiplayer.player.left", f.getValue().lastKnownName).withStyle(ChatFormatting.YELLOW));
        }
    }

    /** A friend who is away stands far off, looking at them, and is gone when they come near (their game only). */
    static boolean friendFar(ServerPlayer p, Map.Entry<UUID, PlayerBehaviorProfile> f, RandomSource r) {
        BlockPos at = spotInView(p, 30, 45, 35, r, b -> true);
        if (at == null) {
            return false;
        }
        UUID id = f.getKey();
        long[] name = OmenPacket.packName(f.getValue().lastKnownName);
        out(p, OmenPacket.vision(OmenPacket.FRIEND, 600, at.asLong(), id.getMostSignificantBits(),
                id.getLeastSignificantBits(), name[0], name[1]));
        return true;
    }
}
