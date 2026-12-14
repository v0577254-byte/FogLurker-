package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import com.foglurker.util.Ver;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The midnight event (Christmas update): now and then, at Minecraft midnight, a few omens come together for each
 * player who is awake. The candles near them go out (drawn on their screen only), then two others follow, a few
 * seconds apart (bells, knocking, a whisper, its face in a window, footprints, a frozen figure, a sound).
 *
 * <p>Rolled once per night by the overworld's clock, never by the real one. The night it was rolled for is saved, and
 * two events are always at least half a day of game time apart, so {@code /time set}, reloads and restarts never
 * bring a second one. A night slept through never reaches midnight, so it has none.</p>
 */
public final class MidnightEvent {
    /** The window around midnight (18000) in a day's time: about 45 seconds. */
    public static final long FROM = 17800;
    public static final long TO = 18700;
    /** Game time between two events at least, whatever the day's clock does. */
    public static final long MIN_GAP = 12000;
    /** The candles go out for this long. */
    public static final int CANDLE_TICKS = 240;
    /** The two omens that follow, this many ticks after the candles. */
    public static final int[] AFTER = {80, 360};
    /** The omens that go together at midnight (each still checks it fits, and falls through to the next if not). */
    static final Hauntings.Kind[] OMENS = {Hauntings.Kind.BELL, Hauntings.Kind.KNOCK, Hauntings.Kind.WHISPER,
            Hauntings.Kind.WINDOW_FACE, Hauntings.Kind.FOOTPRINTS, Hauntings.Kind.FROZEN, Hauntings.Kind.SOUND};

    public static List<Hauntings.Kind> omens() {
        return List.of(OMENS);
    }

    /** For the game tests: what each player got from the last event. */
    private static final Map<UUID, List<Hauntings.Kind>> GOT = new ConcurrentHashMap<>();

    static {
        com.foglurker.world.ServerStateReset.register("MidnightEvent", GOT::clear);
    }

    private MidnightEvent() {
    }

    public static boolean atMidnight(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= FROM && t < TO;
    }

    /** Called once a second. */
    public static void tick(MinecraftServer server, FogLurkerSavedData data) {
        if (!FogLurkerConfig.COMMON.midnightEvent.get() || LurkerDirector.naturalSpawnsPaused) {
            return; // (switched off, or nothing comes on its own: the game tests pause it)
        }
        ServerLevel ow = server.overworld();
        RandomSource r = ow.getRandom();
        if (due(ow.getDayTime(), ow.getGameTime(), data) && r.nextInt(100) < FogLurkerConfig.COMMON.midnightChance.get()) {
            start(server, data, r);
        }
    }

    /**
     * Whether this is a new midnight to roll for; if so it is marked rolled at once (saved), whatever the roll gives.
     */
    public static boolean due(long dayTime, long gameTime, FogLurkerSavedData data) {
        if (!atMidnight(dayTime)) {
            return false;
        }
        long night = Math.floorDiv(dayTime, 24000L);
        if (night == data.midnightNight()) {
            return false; // (this night was rolled for already)
        }
        long last = data.midnightAt();
        if (last >= 0 && gameTime >= last && gameTime - last < MIN_GAP) {
            return false; // (the clock was moved: it is not really another night yet)
        }
        data.setMidnight(night, gameTime);
        return true;
    }

    /** The event: for everyone it could come to. @return how many players it came to */
    public static int start(MinecraftServer server, FogLurkerSavedData data, RandomSource r) {
        long now = server.overworld().getGameTime();
        if (server.overworld().getDifficulty() == Difficulty.PEACEFUL || !FogLurkerConfig.COMMON.hauntings.get()
                || !data.naturalSpawning() || data.inGrace() || data.restingAt(now)) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (eligible(p)) {
                come(server, p, data, r);
                n++;
            }
        }
        return n;
    }

    /** Awake, playing, not being hunted, not left alone, in the overworld (when that is set). */
    public static boolean eligible(ServerPlayer p) {
        return !Ver.fake(p) && p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isSleeping()
                && (!FogLurkerConfig.COMMON.overworldOnly.get() || p.level().dimension() == Level.OVERWORLD)
                && !com.foglurker.world.AfkTracker.isAfk(p) && !LurkerDirector.isHunted(p.getUUID())
                && LurkerDirector.leftAloneTicks(p) <= 0;
    }

    private static void come(MinecraftServer server, ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        UUID id = p.getUUID();
        List<Hauntings.Kind> got = Collections.synchronizedList(new ArrayList<>());
        GOT.put(id, got);
        ModNetwork.send(p, OmenPacket.candles(CANDLE_TICKS)); // (each player's own screen: the real candles never change)
        List<Hauntings.Kind> left = new ArrayList<>(List.of(OMENS));
        Collections.shuffle(left, new java.util.Random(r.nextLong()));
        for (int delay : AFTER) {
            Hauntings.later(server, delay, () -> {
                ServerPlayer now = server.getPlayerList().getPlayer(id);
                if (now == null || !eligible(now)) {
                    return; // (gone, asleep or hunted by now: nothing more for them)
                }
                while (!left.isEmpty()) {
                    Hauntings.Kind k = left.remove(0);
                    if (Hauntings.run(k, now, data, now.getRandom())) {
                        got.add(k);
                        data.profile(id).noteScare(k.name());
                        data.setDirty();
                        return;
                    }
                }
            });
        }
    }

    /** For the game tests: the omens the last event brought this player (empty: none). */
    public static List<Hauntings.Kind> gotForTests(UUID player) {
        List<Hauntings.Kind> got = GOT.get(player);
        return got == null ? List.of() : List.copyOf(got);
    }
}
