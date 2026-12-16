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
import java.util.Map;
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
    /** For the game tests: how long the whole scene takes (ticks). */
    public static final int END_AT_FOR_TESTS = END_AT;
    /** Escaping: it twists free of the hand and drops for this long, then lands far away (see {@link #escape}). */
    public static final int BREAK_TICKS = 20;
    /** Banished: its last ticks in the hand, gone limp. */
    static final int LIMP_TICKS = 30;
    /** Without open sky: the light pulls at it for this long, then the outcome. */
    static final int FALLBACK_END = 120;
    /** How often the displays get a new pose (they glide there by themselves meanwhile). */
    private static final int STEP = 2;

    private static final float CLOUD_Y = 30F;
    private static final float HAND_START_Y = 46F;
    private static final float HAND_SEEN_Y = 24F;
    private static final float HAND_SCALE = 2.6F;

    /** Display entities that belong to a scene still running (anything else with the tag is a leftover). */
    private static final Set<UUID> LIVE = ConcurrentHashMap.newKeySet();

    static {
        com.foglurker.world.ServerStateReset.register("DivineIntervention", () -> {
            LIVE.clear();
            DivineIntervention.SENT.clear(); // (qualified: it is declared further down)
        });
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
        ServerLevel level = brain.level();
        this.sky = forceSky || !level.dimensionType().hasCeiling() && level.dimensionType().hasSkyLight()
                && level.canSeeSky(BlockPos.containing(mob.position()).above(3));
        if (sky) {
            flungBack(level, saved, forceSky); // (the killing blow comes from right next to you: the hand would close around you too)
        }
        this.base = mob.position();
        level.playSound(null, base.x, base.y, base.z, ModSounds.DIVINE_INTERVENTION.get(), SoundSource.AMBIENT, 4.0F, 1.0F);
        FalseSalvation.cancelNear(level, base, 128); // the real thing: no false one plays out over it
        if (sky) {
            spawnScene(level);
        }
    }

    /** How far from the one it was about to kill the hand takes it: far enough that the hand never reaches the camera. */
    public static final double CLEAR_OF_HAND = 9.0;

    /**
     * The light throws it back from the one it was about to kill, to {@link #CLEAR_OF_HAND} blocks away, onto ground it
     * fits on; where nothing fits it stays where it is.
     */
    private void flungBack(ServerLevel level, ServerPlayer saved, boolean forceSky) {
        Vec3 from = saved.position();
        Vec3 away = mob.position().subtract(from).multiply(1, 0, 1);
        if (away.lengthSqr() >= CLEAR_OF_HAND * CLEAR_OF_HAND) {
            return;
        }
        if (away.lengthSqr() < 1e-4) {
            away = saved.getViewVector(1F).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) {
                away = new Vec3(0, 0, 1);
            }
        }
        away = away.normalize();
        for (double turn : new double[]{0, 0.5, -0.5, 1.0, -1.0}) { // (straight back first, then a little to either side)
            Vec3 dir = away.yRot((float) turn);
            for (double dist = CLEAR_OF_HAND; dist <= CLEAR_OF_HAND + 3; dist += 1.5) {
                Vec3 to = from.add(dir.scale(dist));
                BlockPos g = SpotFinder.ground(level, net.minecraft.util.Mth.floor(to.x), net.minecraft.util.Mth.floor(to.z),
                        net.minecraft.util.Mth.floor(mob.getY()), false);
                if (g == null || Math.abs(g.getY() - mob.getY()) > 4) {
                    continue;
                }
                Vec3 spot = Vec3.atBottomCenterOf(g);
                if (!level.noCollision(mob, mob.getBoundingBox().move(spot.subtract(mob.position())))
                        || !forceSky && !level.canSeeSky(g.above(3))) {
                    continue;
                }
                level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY() + 0.8, mob.getZ(), 20, 0.4, 0.5, 0.4, 0.15);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.5F, 0.5F);
                mob.teleportTo(spot.x, spot.y, spot.z);
                mob.setDeltaMovement(Vec3.ZERO);
                return;
            }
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
        boolean abandoned = held.is(com.foglurker.registry.ModItems.ABANDONED_CRUCIFIX.get());
        held.shrink(1); // (one, even from a stack made by commands)
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.TOTEM_USE,
                SoundSource.PLAYERS, 0.6F, 0.6F);
        // Popped like a Totem of Undying: the burst everyone sees, and the Crucifix spinning up on their own screen.
        if (victim.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, victim.getX(), victim.getY() + 1.0, victim.getZ(), 60, 0.4, 0.8, 0.4, 0.5);
        }
        com.foglurker.network.ModNetwork.send(victim, com.foglurker.network.OmenPacket.crucifixPop(abandoned));
        double chance = FogLurkerConfig.COMMON.crucifixBanishChance.get()
                * NaughtyOrNice.factor(victim, NaughtyOrNice.Worse.CRUCIFIX); // (less for someone who has been bad)
        brain.startIntervention(victim, chooseOutcome(chance, lurker.getRandom()));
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
        Aftermath.divine(saved); // (golden light and a clearer sky, on their screen only)
        com.foglurker.world.ModAdvancements.award(saved, com.foglurker.world.ModAdvancements.MIRACLE);
        brain.banished(saved);
    }

    /** It tears free of the hand and lands about 50 blocks away, enraged. */
    private void escape(ServerLevel level, @Nullable ServerPlayer saved) {
        Vec3 at = mob.position();
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 3, 1, 1, 1, 0);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 30, 2, 2, 2, 0.05);
        mob.scream(3.0F, 0.5F);
        cleanup();
        Aftermath.failed(saved); // (a darker sky for the chase, on their screen only)
        com.foglurker.world.ModAdvancements.award(saved, com.foglurker.world.ModAdvancements.ABANDONED);
        brain.brokeFree(saved, landingSpot(level, saved));
    }

    /**
     * Where it comes down when it breaks free: on the ground right below where it fell from the hand, if that is dry
     * ground it fits on (it drops in front of them, then glares, then comes). Otherwise the nearest dry ground (never
     * into water, where it would only scream and go); about 50 blocks from the player only if there is none near.
     */
    Vec3 landingSpot(ServerLevel level, @Nullable ServerPlayer saved) {
        Vec3 at = mob.position();
        int x = net.minecraft.util.Mth.floor(at.x);
        int z = net.minecraft.util.Mth.floor(at.z);
        BlockPos below = SpotFinder.ground(level, x, z, BlockPos.containing(base).getY(), true);
        if (below != null && Math.abs(below.getY() - base.y) <= 8 && fits(level, Vec3.atBottomCenterOf(below))) {
            return new Vec3(at.x, below.getY(), at.z); // (straight down: it just keeps falling)
        }
        Vec3 dry = SpotFinder.nearestDryGround(level, new Vec3(at.x, base.y, at.z), new Vec3(at.x, base.y, at.z), 12);
        if (dry != null && fits(level, dry)) {
            return dry;
        }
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

    private boolean fits(ServerLevel level, Vec3 spot) {
        return level.noCollision(mob, mob.getBoundingBox().move(spot.subtract(mob.position())));
    }

    // =================================================================== the hands and the clouds

    private void spawnScene(ServerLevel level) {
        clouds.addAll(spawnClouds(level, base));
        for (List<Display.BlockDisplay> hand : List.of(left, right)) {
            for (DivineHand.Bone bone : DivineHand.BONES) {
                Display.BlockDisplay d = spawn(level, bone.block());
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
        poseHand(left, -9F, t < DESCEND_AT ? handY(t) : HAND_SEEN_Y + 2F, 0F, leftPose(t), -12F, 28F, 0F, true);
        float[] wrist = rightWrist(t);
        poseHand(right, 0F, handY(t), 0F, rightPose(t), wrist[0], wrist[1], wrist[2], false);
    }

    // ---- the gestures (see DivineHand; the animation kit's clips replace these when they come back)

    /** A hand at rest: fingers loosely curled, each breathing a little on its own. */
    private static DivineHand.Pose relaxed(int t, float base) {
        float[] curl = new float[4];
        for (int f = 0; f < 4; f++) {
            curl[f] = base + 6F * (float) Math.sin(t * 0.12 + f * 0.9);
        }
        return DivineHand.gesture(curl, 6F, 15F, 10F);
    }

    /**
     * The reaching hand: loose as it comes down, opening wide as it reaches, a breath of a curl just before, then the
     * fingers close one after another from the little finger, the thumb last. Banished, the fist tightens now and then
     * as it carries it off; escaping, the fingers are forced open bit by bit, then fly open as it tears free.
     */
    DivineHand.Pose rightPose(int t) {
        if (t < DESCEND_AT) {
            return relaxed(t, 18F);
        }
        if (t < GRAB_AT - 12) {
            float k = (t - DESCEND_AT) / 15F;
            DivineHand.Pose open = DivineHand.open(16F);
            for (int f = 0; f < 4; f++) { // (the fingers flex a little as it reaches)
                open.rot[DivineHand.FINGER_BASE[f]][0] += 4F * (float) Math.sin(t * 0.3 + f);
            }
            return DivineHand.mix(relaxed(t, 18F), open, k);
        }
        if (t < GRAB_AT) {
            return DivineHand.mix(DivineHand.open(16F), DivineHand.gesture(new float[]{30, 30, 30, 30}, 10F, 20F, 15F),
                    (t - (GRAB_AT - 12)) / 12F);
        }
        DivineHand.Pose fist = DivineHand.fist();
        if (t < GRAB_AT + 12) {
            DivineHand.Pose from = DivineHand.gesture(new float[]{30, 30, 30, 30}, 10F, 20F, 15F);
            float[] curl = new float[4];
            for (int f = 0; f < 4; f++) {
                float k = Math.max(0F, Math.min(1F, (t - GRAB_AT - f * 1.5F) / 6F)); // little finger first
                curl[f] = 30F + 70F * k;
            }
            float kt = Math.max(0F, Math.min(1F, (t - GRAB_AT - 5) / 6F));
            DivineHand.Pose closing = DivineHand.gesture(curl, 10F * (1 - kt), 20F + 55F * kt, 15F + 40F * kt);
            return closing;
        }
        if (outcome == Outcome.ESCAPED && t >= BREAK_AT) {
            // Torn open: the fingers fly back past straight, spread wide.
            float k = (t - BREAK_AT) / 4F;
            return DivineHand.mix(fist, DivineHand.gesture(new float[]{-22, -18, -18, -22}, 24F, -10F, -5F), k);
        }
        if (outcome == Outcome.ESCAPED && t >= BREAK_AT - 30) {
            // It fights the grip: the fingers are pushed open, a little more each time, and snap shut again.
            float k = (t - (BREAK_AT - 30)) / 30F;
            float[] curl = new float[4];
            for (int f = 0; f < 4; f++) {
                curl[f] = 100F - 35F * k * (0.5F + 0.5F * (float) Math.sin(t * 1.3 + f * 1.7));
            }
            return DivineHand.gesture(curl, 4F * k, 75F - 20F * k, 55F);
        }
        float squeeze = 4F * (float) Math.sin(t * 0.25);
        return DivineHand.gesture(new float[]{100 + squeeze, 100 + squeeze, 100 + squeeze, 100 + squeeze}, 0F, 75F, 55F);
    }

    /** The reaching hand's own turn (pitch, yaw, roll): a slow sway, a shake while it fights, a jolt as it tears free. */
    float[] rightWrist(int t) {
        float pitch = t < DESCEND_AT ? 8F : t < GRAB_AT ? 8F - 14F * Math.min(1F, (t - DESCEND_AT) / 30F) : -6F;
        float roll = 3F * (float) Math.sin(t * 0.07);
        float yaw = 0F;
        if (outcome == Outcome.ESCAPED && t >= BREAK_AT - 30 && t < BREAK_AT) {
            float k = (t - (BREAK_AT - 30)) / 30F;
            roll += 7F * k * (float) Math.sin(t * 2.1);
            pitch += 5F * k * (float) Math.sin(t * 1.7);
        } else if (outcome == Outcome.ESCAPED && t >= BREAK_AT) {
            pitch -= 18F * Math.min(1F, (t - BREAK_AT) / 4F); // recoils
        } else if (outcome == Outcome.BANISHED && t >= GRAB_AT) {
            yaw = 6F * (float) Math.sin(t * 0.05); // carried off, turning slowly
        }
        return new float[]{pitch, yaw, roll};
    }

    /** The waiting hand: open, breathing; it tenses as the other closes, flinches as it breaks free, opens wide at the end. */
    DivineHand.Pose leftPose(int t) {
        if (t < GRAB_AT) {
            return relaxed(t, 12F);
        }
        if (outcome == Outcome.ESCAPED && t >= BREAK_AT) {
            float k = Math.min(1F, (t - BREAK_AT) / 6F);
            return DivineHand.mix(relaxed(t, 25F), DivineHand.gesture(new float[]{55, 55, 50, 45}, 2F, 40F, 30F), k);
        }
        if (outcome == Outcome.BANISHED && t >= END_AT - LIMP_TICKS) {
            return DivineHand.mix(relaxed(t, 25F), DivineHand.open(18F), (t - (END_AT - LIMP_TICKS)) / 15F);
        }
        return DivineHand.mix(relaxed(t, 12F), relaxed(t, 25F), (t - GRAB_AT) / 10F);
    }

    /** The ring of clouds overhead, from closed ({@code open} 0) to wide open (1). Shared with {@link FalseSalvation}. */
    static void poseClouds(List<Display.BlockDisplay> clouds, float open) {
        for (int i = 0; i < clouds.size(); i++) {
            double a = Math.PI * 2 * i / clouds.size();
            float rad = 5F + 9F * open + (i % 2) * 2F;
            float sx = 7F, sy = 1.6F + (i % 3) * 0.4F, sz = 7F;
            place(clouds.get(i), (float) Math.cos(a) * rad - sx / 2, CLOUD_Y + (i % 2), (float) Math.sin(a) * rad - sz / 2,
                    new org.joml.Quaternionf(), sx, sy, sz);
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
            SENT.remove(d);
            if (!d.isRemoved()) {
                d.discard();
            }
        }
        displays.clear();
    }

    /** Puts every bone of a hand where this pose and turn put it, with its wrist at (wx, wy, wz) from the base. */
    private void poseHand(List<Display.BlockDisplay> hand, float wx, float wy, float wz, DivineHand.Pose pose,
                          float pitch, float yaw, float roll, boolean leftHand) {
        List<DivineHand.Placed> placed = DivineHand.place(pose, pitch, yaw, roll, leftHand);
        for (int i = 0; i < hand.size() && i < placed.size(); i++) {
            DivineHand.Placed p = placed.get(i);
            place(hand.get(i), wx + p.corner().x() * HAND_SCALE, wy + p.corner().y() * HAND_SCALE, wz + p.corner().z() * HAND_SCALE,
                    p.rot(), p.size().x() * HAND_SCALE, p.size().y() * HAND_SCALE, p.size().z() * HAND_SCALE);
        }
    }

    /** The pose each part was last sent (by identity: entities do not override equals). */
    private static final Map<Display.BlockDisplay, float[]> SENT = new java.util.WeakHashMap<>();

    /**
     * Moves a part of a scene, smoothly. Nothing is sent when it has not moved: every new interpolation start makes the
     * client play its last move again from the start if the shape itself did not change (Minecraft 1.21.1 only builds
     * a new "from" state when the shape changes), so re-sending a still part every 2 ticks made it jump back and forth
     * (the clouds flickering between closed and open). The first pose is where the part starts, at once: interpolated,
     * it would fly up from the ground where it was made.
     */
    static void place(Display.BlockDisplay d, float x, float y, float z, org.joml.Quaternionf rot, float sx, float sy, float sz) {
        float[] pose = {x, y, z, rot.x(), rot.y(), rot.z(), rot.w(), sx, sy, sz};
        float[] last = SENT.get(d);
        if (last != null && samePose(last, pose)) {
            return;
        }
        SENT.put(d, pose);
        setPose(d, x, y, z, rot, sx, sy, sz, last == null ? 0 : STEP);
    }

    private static boolean samePose(float[] a, float[] b) {
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i] - b[i]) > 1e-4F) {
                return false;
            }
        }
        return true;
    }

    /** False once setting it directly has failed (the optional mixin did not apply): from then on, the NBT way. */
    private static boolean direct = true;

    private static void setPose(Display.BlockDisplay d, float x, float y, float z, org.joml.Quaternionf rot, float sx, float sy, float sz,
                                int duration) {
        if (d.isRemoved()) {
            return;
        }
        // Directly: the same transformation and interpolation the NBT below sets, without saving and reloading the
        // whole entity 33 times a second per part (feature 25: measured as the mod's largest allocation in the scene).
        if (direct && (Object) d instanceof com.foglurker.mixin.DisplayInvoker set) {
            try {
                set.foglurker$setTransformation(new com.mojang.math.Transformation(new org.joml.Vector3f(x, y, z),
                        new org.joml.Quaternionf(rot), new org.joml.Vector3f(sx, sy, sz), new org.joml.Quaternionf()));
                set.foglurker$setInterpolationDuration(duration);
                set.foglurker$setInterpolationDelay(0);
                return;
            } catch (LinkageError | RuntimeException e) {
                direct = false;
                com.foglurker.FogLurkerMod.LOGGER.warn("Fog Lurker: moving the crucifix scene's parts directly failed ({}); using NBT", e.toString());
            }
        }
        setPoseByTag(d, x, y, z, rot, sx, sy, sz, duration);
    }

    /** The NBT way (the fallback, and what the game tests compare the direct way with). */
    private static void setPoseByTag(Display.BlockDisplay d, float x, float y, float z, org.joml.Quaternionf rot, float sx, float sy, float sz,
                                     int duration) {
        CompoundTag tag = d.saveWithoutId(new CompoundTag());
        CompoundTag tf = new CompoundTag();
        tf.put("translation", floats(x, y, z));
        tf.put("left_rotation", floats(rot.x(), rot.y(), rot.z(), rot.w()));
        tf.put("scale", floats(sx, sy, sz));
        tf.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", tf);
        tag.putInt("interpolation_duration", duration);
        tag.putInt("start_interpolation", 0);
        d.load(tag);
    }

    /** For the game tests: moves a part the way the scene does (nothing sent when it has not moved). */
    public static void placeForTests(Display.BlockDisplay d, float x, float y, float z, org.joml.Quaternionf rot, float sx, float sy,
                                     float sz) {
        place(d, x, y, z, rot, sx, sy, sz);
    }

    /** For the game tests: poses a display one way or the other; returns whether the direct way is in use. */
    public static boolean poseForTests(Display.BlockDisplay d, float x, float y, float z, org.joml.Quaternionf rot, float sx, float sy,
                                       float sz, boolean byTag) {
        if (byTag) {
            setPoseByTag(d, x, y, z, rot, sx, sy, sz, STEP);
        } else {
            setPose(d, x, y, z, rot, sx, sy, sz, STEP);
        }
        return direct;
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
