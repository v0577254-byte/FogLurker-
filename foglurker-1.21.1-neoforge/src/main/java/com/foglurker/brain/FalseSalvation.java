package com.foglurker.brain;

import com.foglurker.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * False Salvation (Christmas update, feature 7): a rare omen on its own. The same ring of clouds as the Crucifix's
 * scene forms over a player, opens... and nothing comes down. Then it closes again and is gone.
 *
 * <p>It is only ever a haunting: it never answers a hit, never touches a Crucifix, and never fakes a save. A real
 * Divine Intervention ends any false one near it at once (see {@link DivineIntervention}). Under a roof there is no
 * sky to open: you only hear the choir swell somewhere above you and fade.</p>
 *
 * <p>The clouds are the Crucifix scene's own displays, counted as live the same way, so a crash or an unload never
 * leaves one behind. At most one per player and {@link #MAX_ACTIVE} in all; each is ticked by the server.</p>
 */
public final class FalseSalvation {
    static final int OPEN_AT = 40;
    static final int CLOSE_AT = 140;
    static final int END_AT = 190;
    /** It ends if they go further than this from where it opened. */
    static final double LEAVE_DISTANCE = 64;
    public static final int MAX_ACTIVE = 4;
    private static final int STEP = 4;

    private static final List<FalseSalvation> ACTIVE = new ArrayList<>();

    static {
        com.foglurker.world.ServerStateReset.register("FalseSalvation", ACTIVE::clear);
    }

    final UUID playerId;
    final ServerLevel level;
    final Vec3 base;
    private final List<Display.BlockDisplay> clouds;
    private int age;
    private boolean done;

    private FalseSalvation(ServerPlayer p, Vec3 base) {
        this.playerId = p.getUUID();
        this.level = p.serverLevel();
        this.base = base;
        this.clouds = DivineIntervention.spawnClouds(level, base);
        DivineIntervention.poseClouds(clouds, 0F);
    }

    /**
     * Starts it over {@code p}. {@code sky}: open sky over them (else only the sound, from above). @return false if one
     * is already running for them, too many are running, or a real intervention is going on near them.
     */
    static boolean start(ServerPlayer p, boolean sky) {
        if (ACTIVE.stream().anyMatch(f -> f.playerId.equals(p.getUUID())) || ACTIVE.size() >= MAX_ACTIVE
                || DivineIntervention.liveParts() > ACTIVE.stream().mapToInt(f -> f.clouds.size()).sum()) {
            return false; // (more live parts than ours: a real one is on screen somewhere; never two skies at once)
        }
        Vec3 at = p.position();
        playTo(p, at.add(0, 18, 0), sky ? 1.0F : 0.45F, sky ? 1.0F : 0.85F);
        if (!sky) {
            return true; // under a roof: only the choir, muffled, somewhere above
        }
        ACTIVE.add(new FalseSalvation(p, at));
        return true;
    }

    private static void playTo(ServerPlayer p, Vec3 at, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.FALSE_SALVATION.get()),
                SoundSource.AMBIENT, at.x, at.y, at.z, volume, pitch, p.getRandom().nextLong()));
    }

    /** Once a server tick (from the hauntings' tick), whether hauntings are on or not, so every one finishes. */
    static void tickAll(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        for (Iterator<FalseSalvation> it = ACTIVE.iterator(); it.hasNext(); ) {
            FalseSalvation f = it.next();
            f.tick(server);
            if (f.done) {
                it.remove();
            }
        }
    }

    private void tick(MinecraftServer server) {
        age++;
        ServerPlayer p = server.getPlayerList().getPlayer(playerId);
        boolean partGone = clouds.stream().anyMatch(Display.BlockDisplay::isRemoved); // (unloaded with its chunk)
        if (p == null || !p.isAlive() || p.level() != level || p.position().distanceToSqr(base) > LEAVE_DISTANCE * LEAVE_DISTANCE
                || partGone || age >= END_AT) {
            end();
            return;
        }
        if (age % STEP == 0) {
            int t = age + STEP;
            float open = t < OPEN_AT ? 0F : t < CLOSE_AT ? Math.min(1F, (t - OPEN_AT) / 30F)
                    : Math.max(0F, 1F - (t - CLOSE_AT) / 40F);
            DivineIntervention.poseClouds(clouds, open);
        }
        // Light gathers in the gap, high up, and never comes lower: nothing descends.
        if (age >= OPEN_AT + 10 && age < CLOSE_AT && age % 5 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + 30 - 1, base.z, 4, 2.0, 0.5, 2.0, 0.005);
        }
    }

    /** Removes its clouds. Safe to call more than once. */
    void end() {
        done = true;
        DivineIntervention.discardAll(clouds);
    }

    /** A real Divine Intervention is starting at {@code at}: any false one within {@code radius} ends at once. */
    static void cancelNear(ServerLevel level, Vec3 at, double radius) {
        for (Iterator<FalseSalvation> it = ACTIVE.iterator(); it.hasNext(); ) {
            FalseSalvation f = it.next();
            if (f.level == level && f.base.distanceToSqr(at) < radius * radius) {
                f.end();
                it.remove();
            }
        }
    }

    /** Open sky right over them (the clouds have somewhere to be). */
    static boolean skyOver(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        return !level.dimensionType().hasCeiling() && level.dimensionType().hasSkyLight()
                && level.canSeeSky(BlockPos.containing(p.getEyePosition()));
    }

    public static int active() {
        return ACTIVE.size();
    }

    /** For the game tests: starts it over {@code p} (open sky forced: the tests run underground). */
    public static boolean startForTests(ServerPlayer p, boolean sky) {
        return start(p, sky);
    }

    /** For the game tests: runs every scene this many server ticks. */
    public static void stepForTests(MinecraftServer server, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tickAll(server);
        }
    }

    /** For the game tests: how many clouds the running scenes have out. */
    public static int cloudsForTests() {
        return ACTIVE.stream().mapToInt(f -> f.clouds.size()).sum();
    }
}
