package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.item.CrucifixItem;
import com.foglurker.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Divine Intervention: a Crucifix held in either hand stops the Fog Lurker's killing blow, once, and something answers.
 *
 * <p>The ground rumbles, the clouds gather and part, two enormous hands come down through them, and one closes round
 * the creature and lifts it. Then one of two things happens (chosen when it starts, server-side; see
 * {@link FogLurkerConfig.Common#crucifixBanishChance}): it is carried into the clouds and gone for good, or it tears
 * free, lands about 50 blocks away and comes back enraged (see LurkerBrain, "enraged").
 *
 * <p>Everything runs on the server, one step per creature tick; the client only draws what it is sent. The hands and
 * clouds are ordinary block display entities (smooth quartz and wool, scaled up), moved with the displays' own
 * interpolation, tagged so a leftover one (after a crash or a restart mid-scene) is removed as soon as it loads again,
 * and removed by {@link #cleanup} on every way out. Where there is no open sky above it (a cave, a roof, the Nether) a
 * plain column of light takes their place. No chunk is ever kept loaded for it.
 */
public final class DivineIntervention {
    public enum Outcome { BANISHED, ESCAPED }

    /** The exact line shown when it is carried away. */
    public static final String SLAIN = "FogLurker was slain by \"UNKNO??\" with CRUCIFIX";
    /** Every hand and cloud carries this tag (see {@link #isOrphan}). */
    public static final String TAG = "foglurker_intervention";

    // The scene's timeline, in ticks (the sound, event/divine_intervention, cracks at 4 s: when the clouds part).
    static final int PART_AT = 80;
    static final int DESCEND_AT = 120;
    static final int GRAB_AT = 170;
    static final int LIFT_AT = 185;
    static final int BREAK_AT = 225;
    static final int END_AT = 265;
    /** Escaping: it twists free of the hand and drops for this long, then lands far away (see {@link #escape}). */
    public static final int BREAK_TICKS = 20;
    /** Banished: its last ticks in the hand, gone limp. */
    static final int LIMP_TICKS = 30;
    /** Without open sky: the light pulls at it for this long, then the outcome. */
    static final int FALLBACK_END = 120;
    /** How often the displays get a new pose (they glide there by themselves meanwhile). */
    private static final int STEP = 4;

    private static final float CLOUD_Y = 30F;
    private static final float HAND_START_Y = 46F;
    private static final float HAND_SEEN_Y = 24F;
    private static final float HAND_SCALE = 2.6F;

    /** Display entities that belong to a scene still running (anything else with the tag is a leftover). */
    private static final Set<UUID> LIVE = ConcurrentHashMap.newKeySet();

    static {
        com.foglurker.world.ServerStateReset.register("DivineIntervention", LIVE::clear);
    }

    private final LurkerBrain brain;
    private final FogLurkerEntity mob;
    final UUID savedId;
    final Outcome outcome;
    /** Open sky above it: the full scene. Otherwise the plain column of light. */
    final boolean sky;
    private final Vec3 base;
    private final List<Display.BlockDisplay> clouds = new ArrayList<>();
    private final List<Display.BlockDisplay> left = new ArrayList<>();
    private final List<Display.BlockDisplay> right = new ArrayList<>();
    int age;
    private boolean done;

    DivineIntervention(LurkerBrain brain, ServerPlayer saved, Outcome outcome) {
        this(brain, saved, outcome, false);
    }

    /** {@code forceSky}: the game tests run deep underground, where only the fallback would ever be seen. */
    DivineIntervention(LurkerBrain brain, ServerPlayer saved, Outcome outcome, boolean forceSky) {
        this.brain = brain;
        this.mob = brain.mob;
        this.savedId = saved.getUUID();
        this.outcome = outcome;
        this.base = mob.position();
        ServerLevel level = brain.level();
        this.sky = forceSky || !level.dimensionType().hasCeiling() && level.dimensionType().hasSkyLight()
                && level.canSeeSky(BlockPos.containing(base).above(3));
        level.playSound(null, base.x, base.y, base.z, ModSounds.DIVINE_INTERVENTION.get(), SoundSource.AMBIENT, 4.0F, 1.0F);
        FalseSalvation.cancelNear(level, base, 128); // the real thing: no false one plays out over it
        if (sky) {
            spawnScene(level);
        }
    }

    // =================================================================== the killing blow

    /**
     * Called for every hit a player takes, before it lands (and before a Totem of Undying is looked at). @return true
     * if a Crucifix stopped it: the hit then does nothing at all, exactly one crucifix is used up, and the scene starts.
     */
    public static boolean tryIntervene(ServerPlayer victim, DamageSource source, float finalDamage) {
        if (!(source.getEntity() instanceof FogLurkerEntity lurker) || lurker.level().isClientSide) {
            return false;
        }
        LurkerBrain brain = lurker.brain();
        if (brain == null || !brain.canIntervene() || victim.isCreative() || victim.isSpectator()
                || finalDamage < victim.getHealth()) {
            return false; // not its killing blow (or a creature in a scene of its own: the macarena, the tower...)
        }
        InteractionHand hand = CrucifixItem.heldIn(victim);
        if (hand == null) {
            return false;
        }
        ItemStack held = victim.getItemInHand(hand);
        held.shrink(1); // (one, even from a stack made by commands)
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.TOTEM_USE,
                SoundSource.PLAYERS, 0.6F, 0.6F);
        brain.startIntervention(victim, chooseOutcome(FogLurkerConfig.COMMON.crucifixBanishChance.get(), lurker.getRandom()));
        return true;
    }

    /** The outcome, from the configured chance and one roll (deterministic for a given roll). */
    public static Outcome chooseOutcome(double banishChance, double roll) {
        return roll < banishChance ? Outcome.BANISHED : Outcome.ESCAPED;
    }

    static Outcome chooseOutcome(double banishChance, RandomSource random) {
        return chooseOutcome(banishChance, random.nextDouble());
    }

    // =================================================================== the scene

    /** One step; called by the creature's brain instead of everything else while the scene runs. */
    void tick() {
        if (done) {
            return;
        }
        ServerLevel level = brain.level();
        ServerPlayer saved = level.getServer().getPlayerList().getPlayer(savedId);
        age++;
        mob.getNavigation().stop();
        int breakAt = sky ? BREAK_AT : FALLBACK_END;
        boolean breaking = outcome == Outcome.ESCAPED && age >= breakAt;
        if (!breaking) {
            mob.setDeltaMovement(Vec3.ZERO); // (breaking free it drops: gravity has it again)
        }
        int grabAt = sky ? GRAB_AT : 40;
        int limpFrom = (sky ? END_AT : FALLBACK_END) - LIMP_TICKS;
        mob.setAct(age < grabAt ? FogLurkerEntity.ACT_SKY_DREAD
                : breaking ? FogLurkerEntity.ACT_BREAK_FREE
                : outcome == Outcome.BANISHED && age >= limpFrom ? FogLurkerEntity.ACT_HELD_LIMP
                : FogLurkerEntity.ACT_HELD);
        if (breaking && age == breakAt) {
            mob.setNoGravity(false);
            mob.fallDistance = 0;
        }
        if (!sky) {
            fallbackTick(level, saved);
            return;
        }
        if (age < PART_AT) {
            rumble(level);
        }
        if (age % STEP == 0) {
            pose();
        }
        if (age == PART_AT) {
            level.playSound(null, base.x, base.y + CLOUD_Y, base.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 3.0F, 0.6F);
        }
        if (age >= PART_AT && age < LIFT_AT && age % 3 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + CLOUD_Y - 2, base.z, 6, 2.5, 4, 2.5, 0.01);
        }
        if (age >= LIFT_AT && !(outcome == Outcome.ESCAPED && age >= BREAK_AT)) {
            float y = handY(age);
            mob.setNoGravity(true);
            mob.setPos(base.x, base.y + Math.max(0F, y - 6.5F), base.z); // (held in the closed hand as it rises)
            mob.fallDistance = 0;
        }
        if (outcome == Outcome.ESCAPED && age >= BREAK_AT + BREAK_TICKS) {
            escape(level, saved);
        } else if (outcome == Outcome.BANISHED && age >= END_AT) {
            banish(level, saved);
        }
    }

    private void fallbackTick(ServerLevel level, @Nullable ServerPlayer saved) {
        // A column of light round it, and it is pulled up a little against whatever is overhead.
        if (age % 2 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + 1.5, base.z, 8, 0.6, 1.5, 0.6, 0.02);
        }
        boolean breaking = outcome == Outcome.ESCAPED && age >= FALLBACK_END;
        if (age < 40) {
            rumble(level);
        } else if (!breaking && level.noCollision(mob, mob.getBoundingBox().move(0, 0.03, 0))) {
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + 0.03, mob.getZ());
        }
        if (outcome == Outcome.BANISHED && age >= FALLBACK_END) {
            banish(level, saved);
        } else if (outcome == Outcome.ESCAPED && age >= FALLBACK_END + BREAK_TICKS) {
            escape(level, saved);
        }
    }

    private void rumble(ServerLevel level) {
        if (age % 4 != 0) {
            return;
        }
        BlockPos under = BlockPos.containing(base).below();
        BlockState ground = level.getBlockState(under);
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), base.x, base.y + 0.1, base.z,
                    14, 3.0, 0.1, 3.0, 0.15);
        }
        if (age % 20 == 0) {
            level.playSound(null, base.x, base.y, base.z, SoundEvents.ANCIENT_DEBRIS_BREAK, SoundSource.AMBIENT, 1.5F, 0.4F);
        }
    }

    /** Carried into the clouds: gone for good. */
    private void banish(ServerLevel level, @Nullable ServerPlayer saved) {
        Vec3 at = mob.position();
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 60, 1.5, 2, 1.5, 0.08);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 40, 2, 1, 2, 0.02);
        Component line = Component.literal(SLAIN);
        for (ServerPlayer p : level.players()) {
            if (p.getUUID().equals(savedId) || p.distanceToSqr(base) < 64 * 64) {
                p.sendSystemMessage(line);
            }
        }
        cleanup();
        brain.banished(saved);
    }

    /** It tears free of the hand and lands about 50 blocks away, enraged. */
    private void escape(ServerLevel level, @Nullable ServerPlayer saved) {
        Vec3 at = mob.position();
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 3, 1, 1, 1, 0);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 30, 2, 2, 2, 0.05);
        mob.scream(3.0F, 0.5F);
        cleanup();
        brain.brokeFree(saved, landingSpot(level, saved));
    }

    /**
     * Where it lands when it breaks free: about 50 blocks from the player it was about to kill, on safe loaded ground;
     * closer if nothing fits; straight below where it was as the last resort.
     */
    Vec3 landingSpot(ServerLevel level, @Nullable ServerPlayer saved) {
        if (saved != null && saved.level() == level) {
            Vec3 spot = SpotFinder.findSpawn(level, saved, 45, 55, null, false, false, mob.getRandom());
            if (spot == null) {
                spot = SpotFinder.findSpawn(level, saved, 25, 45, null, false, false, mob.getRandom());
            }
            if (spot != null) {
                return spot;
            }
        }
        BlockPos g = SpotFinder.ground(level, BlockPos.containing(base).getX(), BlockPos.containing(base).getZ(),
                BlockPos.containing(base).getY(), false);
        return g != null ? Vec3.atBottomCenterOf(g) : base;
    }

    // =================================================================== the hands and the clouds

    private void spawnScene(ServerLevel level) {
        clouds.addAll(spawnClouds(level, base));
        for (List<Display.BlockDisplay> hand : List.of(left, right)) {
            for (int i = 0; i < HAND_PARTS.length; i++) {
                Display.BlockDisplay d = spawn(level, Blocks.SMOOTH_QUARTZ.defaultBlockState());
                if (d != null) {
                    hand.add(d);
                }
            }
        }
        pose();
    }

    @Nullable
    private Display.BlockDisplay spawn(ServerLevel level, BlockState state) {
        return spawnDisplay(level, base, state);
    }

    /**
     * One glowing block display at {@code base}, tagged and counted as live (so it can never outlive its scene: see
     * {@link #isOrphan}). Shared with {@link FalseSalvation}.
     */
    @Nullable
    static Display.BlockDisplay spawnDisplay(ServerLevel level, Vec3 base, BlockState state) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
        if (d == null) {
            return null;
        }
        d.moveTo(base.x, base.y, base.z, 0F, 0F);
        CompoundTag tag = d.saveWithoutId(new CompoundTag());
        tag.put("block_state", NbtUtils.writeBlockState(state));
        CompoundTag light = new CompoundTag();
        light.putInt("block", 15);
        light.putInt("sky", 15);
        tag.put("brightness", light);
        tag.putFloat("view_range", 4F);
        d.load(tag);
        d.addTag(TAG);
        LIVE.add(d.getUUID());
        level.addFreshEntity(d);
        return d;
    }

    /** One part of a hand: offset (from the wrist, fingers pointing down) and size, before {@link #HAND_SCALE}. */
    private record Part(float x, float y, float z, float sx, float sy, float sz) {
    }

    private static final Part[] HAND_PARTS = {
            new Part(-1.5F, 0F, -0.5F, 3.0F, 3.4F, 1.0F),     // palm
            new Part(-1.45F, -2.3F, -0.4F, 0.6F, 2.3F, 0.8F), // fingers
            new Part(-0.7F, -2.6F, -0.4F, 0.6F, 2.6F, 0.8F),
            new Part(0.05F, -2.5F, -0.4F, 0.6F, 2.5F, 0.8F),
            new Part(0.8F, -2.0F, -0.4F, 0.6F, 2.0F, 0.8F),
            new Part(1.5F, 0.4F, -0.4F, 1.6F, 0.7F, 0.8F),    // thumb
    };

    /** Height of the reaching hand's wrist above the base at this point in the scene. */
    static float handY(int t) {
        if (t < PART_AT) {
            return HAND_START_Y;
        }
        if (t < DESCEND_AT) {
            return lerp(HAND_START_Y, HAND_SEEN_Y, (t - PART_AT) / (float) (DESCEND_AT - PART_AT));
        }
        if (t < GRAB_AT) {
            return lerp(HAND_SEEN_Y, 6.5F, (t - DESCEND_AT) / (float) (GRAB_AT - DESCEND_AT));
        }
        if (t < LIFT_AT) {
            return 6.5F;
        }
        return lerp(6.5F, HAND_START_Y, Math.min(1F, (t - LIFT_AT) / (float) (END_AT - LIFT_AT)));
    }

    private static float lerp(float a, float b, float k) {
        return a + (b - a) * Math.max(0F, Math.min(1F, k));
    }

    /** Sends every display its pose for {@link #STEP} ticks from now (they glide there). */
    private void pose() {
        int t = Math.min(age + STEP, END_AT);
        // Clouds: a closed ring overhead that opens when the hands come through.
        poseClouds(clouds, t < PART_AT ? 0F : Math.min(1F, (t - PART_AT) / 30F));
        // The left hand only comes down through the clouds and waits there; the right one reaches down for it.
        poseHand(left, -9F, t < DESCEND_AT ? handY(t) : HAND_SEEN_Y + 2F, 0F);
        poseHand(right, 0F, handY(t), 0F);
    }

    /** The ring of clouds overhead, from closed ({@code open} 0) to wide open (1). Shared with {@link FalseSalvation}. */
    static void poseClouds(List<Display.BlockDisplay> clouds, float open) {
        for (int i = 0; i < clouds.size(); i++) {
            double a = Math.PI * 2 * i / clouds.size();
            float rad = 5F + 9F * open + (i % 2) * 2F;
            float sx = 7F, sy = 1.6F + (i % 3) * 0.4F, sz = 7F;
            setPose(clouds.get(i), (float) Math.cos(a) * rad - sx / 2, CLOUD_Y + (i % 2), (float) Math.sin(a) * rad - sz / 2,
                    sx, sy, sz);
        }
    }

    /** The clouds of a ring, made at {@code base} (closed). Shared with {@link FalseSalvation}. */
    static List<Display.BlockDisplay> spawnClouds(ServerLevel level, Vec3 base) {
        List<Display.BlockDisplay> out = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            BlockState wool = (i % 3 == 0 ? Blocks.LIGHT_GRAY_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
            Display.BlockDisplay d = spawnDisplay(level, base, wool);
            if (d != null) {
                out.add(d);
            }
        }
        return out;
    }

    /** Removes these displays for good (and forgets them). Shared with {@link FalseSalvation}. */
    static void discardAll(List<Display.BlockDisplay> displays) {
        for (Display.BlockDisplay d : displays) {
            LIVE.remove(d.getUUID());
            if (!d.isRemoved()) {
                d.discard();
            }
        }
        displays.clear();
    }

    private void poseHand(List<Display.BlockDisplay> hand, float wx, float wy, float wz) {
        for (int i = 0; i < hand.size() && i < HAND_PARTS.length; i++) {
            Part p = HAND_PARTS[i];
            setPose(hand.get(i), wx + p.x * HAND_SCALE, wy + p.y * HAND_SCALE, wz + p.z * HAND_SCALE,
                    p.sx * HAND_SCALE, p.sy * HAND_SCALE, p.sz * HAND_SCALE);
        }
    }

    private static void setPose(Display.BlockDisplay d, float x, float y, float z, float sx, float sy, float sz) {
        if (d.isRemoved()) {
            return;
        }
        CompoundTag tag = d.saveWithoutId(new CompoundTag());
        CompoundTag tf = new CompoundTag();
        tf.put("translation", floats(x, y, z));
        tf.put("left_rotation", floats(0, 0, 0, 1));
        tf.put("scale", floats(sx, sy, sz));
        tf.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", tf);
        tag.putInt("interpolation_duration", STEP);
        tag.putInt("start_interpolation", 0);
        d.load(tag);
    }

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) {
            l.add(FloatTag.valueOf(f));
        }
        return l;
    }

    // =================================================================== the way out

    /** Removes every hand and cloud of this scene. Safe to call more than once, from any way out. */
    void cleanup() {
        done = true;
        mob.setNoGravity(false);
        mob.setAct(FogLurkerEntity.ACT_NONE);
        for (List<Display.BlockDisplay> list : List.of(clouds, left, right)) {
            discardAll(list);
        }
    }

    boolean isDone() {
        return done;
    }

    /** A hand or cloud left over from a scene that is no longer running (a crash, a restart, an unloaded chunk). */
    public static boolean isOrphan(Entity e) {
        return e instanceof Display.BlockDisplay && e.getTags().contains(TAG) && !LIVE.contains(e.getUUID());
    }

    /** For the game tests: the displays of scenes still running. */
    public static int liveParts() {
        return LIVE.size();
    }
}
