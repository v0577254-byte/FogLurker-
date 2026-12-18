package com.foglurker.entity;

import com.foglurker.brain.Encounter;
import com.foglurker.brain.LurkerBrain;
import com.foglurker.brain.LurkerDirector;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.registry.ModDamageTypes;
import com.foglurker.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Fog Lurker. All of its "thinking" lives in {@link LurkerBrain}; this class holds the synced
 * look (which disguise, whose skin, collar colour...) and the vanilla plumbing.
 */
public class FogLurkerEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> DATA_DISGUISE =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_MIMIC_UUID =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> DATA_MIMIC_NAME =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.STRING);
    /** Skin layer bits (hat, jacket, sleeves...) in the low byte, main arm in bit 8. */
    private static final EntityDataAccessor<Integer> DATA_SKIN =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.INT);
    /** Sheep wool colour or dog collar colour. */
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_FLAGS =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);

    /** What its real shape clings to (for the client to turn it): 0 nothing, 1 a wall, 2 a ceiling. */
    private static final EntityDataAccessor<Byte> DATA_CLING =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);
    /** What it is doing that its body shows (for its animations): nothing, mauling, fleeing, peeking round a tree. */
    private static final EntityDataAccessor<Byte> DATA_ACT =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);
    public static final byte ACT_NONE = 0;
    public static final byte ACT_MAUL = 1;
    public static final byte ACT_FLEE = 2;
    public static final byte ACT_PEEK_LEFT = 3;
    public static final byte ACT_PEEK_RIGHT = 4;
    /** Creeping backwards before a leap up, like a cat sizing up a jump. */
    public static final byte ACT_LEAP_BACK = 5;
    /** Crouched to leap, its hindquarters up and shimmying, like a cat about to pounce. */
    public static final byte ACT_LEAP_WIGGLE = 6;
    /** Crouched in the open, staring into your eyes. */
    public static final byte ACT_STARE = 7;
    /** Crouched over an animal it has killed, feeding. */
    public static final byte ACT_FEED = 8;
    /** The Crucifix's scene: cowering under the opening sky, before the hand reaches it. */
    public static final byte ACT_SKY_DREAD = 9;
    /** ...thrashing in the hand that holds it. */
    public static final byte ACT_HELD = 10;
    /** ...gone limp, carried up into the clouds. */
    public static final byte ACT_HELD_LIMP = 11;
    /** ...tearing itself free of the hand, and falling. */
    public static final byte ACT_BREAK_FREE = 12;
    /** Enraged, glaring at you through the head start before it charges. */
    public static final byte ACT_GLARE = 13;
    public static final byte CLING_NONE = 0;
    public static final byte CLING_WALL = 1;
    public static final byte CLING_CEILING = 2;
    /** Hanging upside down from the underside of a tree's leaves or branch, waiting for someone to walk beneath. */
    public static final byte CLING_HANG = 3;
    /** Which side the wall it climbs is on (a horizontal direction's 2D value), or -1: the client turns it to face the wall. */
    private static final EntityDataAccessor<Byte> DATA_WALL =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);
    /** Entity events: the big one kicks (its leg swings), and the one it kicked goes tumbling through the air. */
    public static final byte EVENT_KICK = 113;
    public static final byte EVENT_TUMBLE = 114;
    public static final byte EVENT_SCREAM = 115;
    public static final byte EVENT_LEAP = 116;
    public static final byte EVENT_LAND = 117;
    public static final byte EVENT_KNOCK = 118;
    /** Its head turns a full turn round on its neck (while it stares at you). */
    public static final byte EVENT_HEAD_SPIN = 119;
    public static final int HEAD_SPIN_TICKS = 40;
    /** How long its high swipe takes (the one that knocks you off your tower). */
    public static final int KNOCK_TICKS = 14;
    /** How long it crouches before it springs (it never leaps without warning), and how long it takes a landing. */
    public static final int LEAP_WINDUP = 8;
    public static final int LAND_TICKS = 10;
    /** Before a leap up onto something: it creeps back this far, over this long, then shimmies its hindquarters. */
    public static final double LEAP_BACK_DISTANCE = 1.5;
    public static final int LEAP_BACK_TICKS = 24;
    public static final int LEAP_WIGGLE_TICKS = 24;
    /**
     * How high it can leap, in blocks (the top of its arc above where it springs from): onto anything up to fifteen
     * blocks above it.
     */
    public static final double LEAP_HEIGHT = 15.6;
    /** How far across it can leap, in blocks (from where it springs to where it lands). */
    public static final double LEAP_ACROSS = 15.0;
    /** How long it rears up and gapes when it screams (the big one's "scream" animation). */
    public static final int SCREAM_TICKS = 30;
    /** How long the kick takes, and the tick of it the foot hits. */
    public static final int KICK_TICKS = 16;
    public static final int KICK_HIT = 5;
    /** Risen up on its hind legs at its normal size (about three blocks tall), staring: the upright sighting. */
    private static final EntityDataAccessor<Boolean> DATA_UPRIGHT =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Broke free of the crucifix's hand: its eyes burn red (the client draws them so). */
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    public static final float UPRIGHT_HEIGHT = 3.2F;

    /**
     * A disguise giving itself away for a moment (see brain/MimicTells), drawn on each player's game: {@link #TELL_FLICKER}
     * shows its real shape for a few frames, {@link #TELL_SHADOW} its own long shadow under the stolen one.
     */
    private static final EntityDataAccessor<Byte> DATA_TELL =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);
    public static final byte TELL_NONE = 0;
    public static final byte TELL_FLICKER = 1;
    public static final byte TELL_SHADOW = 2;

    public byte getTell() {
        return this.entityData.get(DATA_TELL);
    }

    public void setTell(byte tell) {
        this.entityData.set(DATA_TELL, tell);
    }

    /** Server: degrees its head is turned past its body for a tell (0: none). Not saved. */
    public float headTwist;

    /** Which body its real shape has: the old pale crawler (its attacking form), that crawler beaten up, or the big one. */
    private static final EntityDataAccessor<Byte> DATA_FORM =
            SynchedEntityData.defineId(FogLurkerEntity.class, EntityDataSerializers.BYTE);
    /** The pale crawler that comes to attack. */
    public static final byte FORM_OLD = 0;
    /** The same crawler, bruised and cut up, a stray you can feed (a Deathwish rarity). */
    public static final byte FORM_BRUISED = 1;
    /** The big one: longer, scarred, bloody, it stands up taller than the trees and hangs under them. */
    public static final byte FORM_BIG = 2;

    public static final int FLAG_TRANSFORMING = 1;
    public static final int FLAG_SITTING = 2;
    public static final int FLAG_ANGRY = 4;
    public static final int FLAG_DANCING = 8;
    public static final int FLAG_FLOPPED = 16;
    /** Lying down in cover with its legs tucked under it (a watcher hiding in grass and bushes). */
    public static final int FLAG_LYING = 32;
    /** A sheep copy with its head down, eating grass (shown on the client like a real sheep). */
    public static final int FLAG_GRAZING = 64;
    /** Its real shape, risen up on its hind legs and stretched taller than the trees (a watcher in the open). */
    public static final int FLAG_STANDING = 128;
    /** How tall it is standing up (blocks): taller than any oak. */
    public static final float STANDING_HEIGHT = 9.5F;
    /** How far it hangs down under a branch (blocks): its hitbox runs from the wood down to its head. */
    public static final float HANGING_HEIGHT = 2.6F;
    /** Spotted in its real shape, it digs itself into the ground: this long (it never breaks a block doing it). */
    public static final int FLOP_TICKS = 40;

    /** Replaced by the client setup so the entity can drive its client-side disguise model. */
    public static Consumer<FogLurkerEntity> clientTicker = e -> {
    };

    @Nullable
    private LurkerBrain brain;
    // sinking into the ground when spotted
    private int flopLeft;
    private int clientFlopStart = -1;

    // /foglurker-macarena
    private int danceTick;
    private int danceTicksLeft;
    private int clientDanceStart;
    private boolean clientWasDancing;

    /** Tick of the last hit; hits are spaced by the mode's cooldown so it can never spam attacks. */
    private int lastAttackTick = -100_000;

    public FogLurkerEntity(EntityType<? extends FogLurkerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setCanPickUpLoot(false);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0F);
        }
        if (this.getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
        }
        applyMovementRules(Disguise.CRAWLER);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D) // Medium; each encounter sets its own mode's health
                // 0.32 makes a "walk" order move exactly as fast as a walking player.
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 96.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7D)
                .add(Attributes.ARMOR, 4.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_DISGUISE, Disguise.CRAWLER.ordinal());
        this.entityData.define(DATA_MIMIC_UUID, Optional.empty());
        this.entityData.define(DATA_MIMIC_NAME, "");
        this.entityData.define(DATA_SKIN, 0x7F | (1 << 8));
        this.entityData.define(DATA_VARIANT, 0);
        this.entityData.define(DATA_FLAGS, (byte) 0);
        this.entityData.define(DATA_CLING, CLING_NONE);
        this.entityData.define(DATA_ACT, ACT_NONE);
        this.entityData.define(DATA_WALL, (byte) -1);
        this.entityData.define(DATA_UPRIGHT, false);
        this.entityData.define(DATA_ENRAGED, false);
        this.entityData.define(DATA_TELL, TELL_NONE);
        this.entityData.define(DATA_FORM, FORM_BIG); // its real shape is the big one (the old crawler only turns up in two rare scenes)
    }

    @Override
    protected void registerGoals() {
        // Every form can stay afloat except the attacking form: water is its weakness.
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return !isAttackForm() && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    // ------------------------------------------------------------------ encounter

    /** Called by the director right before the entity is added to the world. */
    public void begin(Encounter encounter) {
        this.brain = new LurkerBrain(this, encounter);
        // 50 / 75 / 100 / 125 / 175 full hearts, by mode.
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(encounter.difficulty().lurkerHearts() * 2.0D);
        }
        this.setHealth(this.getMaxHealth());
        this.brain.start();
    }

    @Nullable
    public LurkerBrain brain() {
        return brain;
    }

    public LurkerDifficulty difficulty() {
        return brain != null ? brain.difficulty() : LurkerDifficulty.MEDIUM;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isDancing()) {
            tickDance();
            return;
        }
        if (isFlopped()) {
            this.getNavigation().stop();
            return;
        }
        // ({NoAI:1b} never gets here: Minecraft skips this step for it. It is a harmless statue, e.g. for map makers;
        // a hunting creature frozen like that leaves, see tick.)
        if (brain == null) {
            // Summoned by hand (/summon): plan an encounter against the nearest player.
            if (this.level() instanceof ServerLevel && this.tickCount > 1 && !LurkerDirector.adopt(this)) {
                this.discard();
            }
            return;
        }
        brain.tick();
        com.foglurker.brain.VillagersHide.tick(this); // villagers sense it and run inside
    }

    /** Like a spider: in its attacking form it climbs any wall it runs into, including the tower you built. */
    private boolean climbing;
    /** Climbing up a column of poured water (a bucket spill is not a body of water: it goes straight up it). */
    private boolean climbingSpill;
    /** Walking through a poured bucket: not slowed or pushed by it. */
    private boolean inSpillTravel;
    private int lastSpillJumpTick = -100;

    /**
     * The attacking form plans its path knowing water: a real body of water stays off-limits, but a single poured
     * bucket is just ground to walk through (it is not fooled by a puddle).
     */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxVisitedNodes) {
                this.nodeEvaluator = new net.minecraft.world.level.pathfinder.WalkNodeEvaluator() {
                    @Override
                    public BlockPathTypes getBlockPathType(net.minecraft.world.level.BlockGetter getter, int x, int y, int z) {
                        BlockPathTypes type = super.getBlockPathType(getter, x, y, z);
                        if (!FogLurkerEntity.this.isAttackForm()) {
                            return type;
                        }
                        if (type == BlockPathTypes.WATER) {
                            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                            if (com.foglurker.brain.SpotFinder.isWaterBodyBlock(getter, pos)) {
                                return type;
                            }
                            // A spill: what is under it decides.
                            if (!getter.getBlockState(pos).getCollisionShape(getter, pos).isEmpty()) {
                                return BlockPathTypes.BLOCKED;
                            }
                            net.minecraft.core.BlockPos below = pos.below();
                            net.minecraft.world.level.material.FluidState belowFluid = getter.getFluidState(below);
                            if (com.foglurker.brain.SpotFinder.isWaterBodyBlock(getter, below)) {
                                return BlockPathTypes.WATER;
                            }
                            if (!belowFluid.isEmpty() && !belowFluid.is(net.minecraft.tags.FluidTags.WATER)) {
                                return BlockPathTypes.LAVA;
                            }
                            BlockState belowState = getter.getBlockState(below);
                            if (belowState.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) || belowState.is(net.minecraft.tags.BlockTags.CAMPFIRES)) {
                                return BlockPathTypes.DAMAGE_FIRE;
                            }
                            if (belowState.is(net.minecraft.world.level.block.Blocks.CACTUS) || belowState.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)) {
                                return BlockPathTypes.DAMAGE_OTHER;
                            }
                            if (belowState.getCollisionShape(getter, below).isEmpty()) {
                                return BlockPathTypes.OPEN;
                            }
                            return com.foglurker.brain.SpotFinder.hasAdjacentWaterBody(getter, pos) ? BlockPathTypes.WATER_BORDER : BlockPathTypes.WALKABLE;
                        }
                        if (type == BlockPathTypes.WATER_BORDER
                                && !com.foglurker.brain.SpotFinder.hasAdjacentWaterBody(getter, new net.minecraft.core.BlockPos(x, y, z))) {
                            return BlockPathTypes.WALKABLE; // only a spill beside it
                        }
                        return type;
                    }
                };
                this.nodeEvaluator.setCanPassDoors(true);
                return new net.minecraft.world.level.pathfinder.PathFinder(this.nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    @Nullable
    private net.minecraft.world.phys.AABB waterBodyBox;
    private int waterBodyTick = -1;
    private boolean waterBody;

    /**
     * {@link com.foglurker.brain.SpotFinder#isInWaterBody} where it is now, worked out once: Minecraft asks for every
     * block of water it touches, each tick (its box is a new one whenever it moves or changes size).
     */
    private boolean inWaterBody() {
        net.minecraft.world.phys.AABB box = this.getBoundingBox();
        if (this.waterBodyTick != this.tickCount || this.waterBodyBox != box) {
            this.waterBodyTick = this.tickCount;
            this.waterBodyBox = box;
            this.waterBody = com.foglurker.brain.SpotFinder.isInWaterBody(this);
        }
        return this.waterBody;
    }

    @Override
    public boolean isAffectedByFluids() {
        return !this.inSpillTravel && super.isAffectedByFluids();
    }

    @Override
    public void jumpInFluid(net.minecraftforge.fluids.FluidType type) {
        if (type == net.minecraftforge.common.ForgeMod.WATER_TYPE.get() && isAttackForm() && this.onGround()
                && !inWaterBody()) {
            // In a spill it hops over the lip of the water like any step, but no faster than twice a second.
            if (this.tickCount - this.lastSpillJumpTick >= 10) {
                this.lastSpillJumpTick = this.tickCount;
                this.jumpFromGround();
            }
            return;
        }
        super.jumpInFluid(type);
    }

    @Override
    public boolean isPushedByFluid(net.minecraftforge.fluids.FluidType type) {
        return !(type == net.minecraftforge.common.ForgeMod.WATER_TYPE.get() && isAttackForm()
                && !inWaterBody()) && super.isPushedByFluid(type);
    }

    private void updateClimbingState() {
        if (hanging) {
            this.climbing = false;
            this.climbingSpill = false;
            this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); // perfectly still under the branch
            if (this.entityData.get(DATA_CLING) != CLING_HANG) {
                this.entityData.set(DATA_CLING, CLING_HANG);
            }
            return;
        }
        boolean inWaterBody = isAttackForm() && this.isInWater() && inWaterBody();
        net.minecraft.core.BlockPos pos = this.blockPosition();
        boolean inVerticalSpill = this.level().getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER)
                || !this.onGround() && this.level().getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                && this.level().getFluidState(pos.below()).is(net.minecraft.tags.FluidTags.WATER);
        this.climbingSpill = isAttackForm() && !isFlopped() && !inWaterBody && this.isInWater()
                && this.brain != null && this.brain.wantsClimbSpill() && inVerticalSpill;
        this.climbing = isAttackForm() && !isFlopped() && !inWaterBody && (this.horizontalCollision || this.climbingSpill);
        // Off the ground on a wall it turns to face up it; head against the ceiling, it hangs upside down.
        byte cling = !this.climbing || this.onGround() || this.climbingSpill ? CLING_NONE
                : this.verticalCollision && this.getDeltaMovement().y >= -0.01 ? CLING_CEILING
                : this.horizontalCollision ? CLING_WALL : CLING_NONE;
        if (this.entityData.get(DATA_CLING) != cling) {
            this.entityData.set(DATA_CLING, cling);
        }
        // Back on the ground a moment (not just stepping off the wall): it forgets which wall it was on.
        groundedTicks = cling == CLING_NONE && this.onGround() ? groundedTicks + 1 : 0;
        if (groundedTicks > 10 && this.entityData.get(DATA_WALL) >= 0) {
            this.entityData.set(DATA_WALL, (byte) -1);
        }
        if (cling == CLING_WALL) {
            byte wall = wallSide();
            if (this.entityData.get(DATA_WALL) != wall) {
                this.entityData.set(DATA_WALL, wall);
            }
        }
    }

    private int groundedTicks;

    /** Which side of it the wall it climbs is on (the one it faces most, if it touches two), as a 2D direction value. */
    private byte wallSide() {
        net.minecraft.core.Direction best = null;
        float bestTurn = 999F;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            net.minecraft.world.phys.AABB box = this.getBoundingBox().move(d.getStepX() * 0.1, 0.0, d.getStepZ() * 0.1).deflate(0.0, 0.05, 0.0);
            if (!this.level().noCollision(this, box)) {
                float turn = Math.abs(net.minecraft.util.Mth.wrapDegrees(d.toYRot() - this.getYRot()));
                if (turn < bestTurn) {
                    bestTurn = turn;
                    best = d;
                }
            }
        }
        return best == null ? this.entityData.get(DATA_WALL) : (byte) best.get2DDataValue();
    }

    /**
     * Client: on a wall, and on over the top onto a ceiling, its body faces the wall whatever its head looks at.
     * (Going straight up it hardly moves sideways, so Minecraft turns its body after its head - toward you, behind
     * it - and turning onto the wall would then tip it over backwards, its back to the wall.)
     */
    private void faceTheWall() {
        byte wall = this.entityData.get(DATA_WALL);
        if (wall < 0 || this.entityData.get(DATA_CLING) == CLING_HANG || clientClingAngle < 1F) {
            return;
        }
        float target = net.minecraft.core.Direction.from2DDataValue(wall).toYRot();
        this.yBodyRot = net.minecraft.util.Mth.approachDegrees(this.yBodyRot, target, 30F);
    }

    private int clientKickStart = -1000;
    private int clientTumbleStart = -1000;
    private int clientScreamStart = -1000;
    private int clientLeapStart = -1000;
    private int clientLandStart = -1000;
    private int clientKnockStart = -1000;
    private int clientHeadSpinStart = -1000;

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_KICK) {
            clientKickStart = this.tickCount;
        } else if (id == EVENT_SCREAM) {
            clientScreamStart = this.tickCount;
        } else if (id == EVENT_LEAP) {
            clientLeapStart = this.tickCount;
        } else if (id == EVENT_LAND) {
            clientLandStart = this.tickCount;
        } else if (id == EVENT_KNOCK) {
            clientKnockStart = this.tickCount;
        } else if (id == EVENT_HEAD_SPIN) {
            clientHeadSpinStart = this.tickCount;
        } else if (id == EVENT_TUMBLE) {
            clientTumbleStart = this.tickCount;
            clientTumbleLand = -1;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Server: it kicks (everyone close by sees its leg swing). */
    public void startKick() {
        this.level().broadcastEntityEvent(this, EVENT_KICK);
    }

    /** Server: what its body shows it doing (one of the ACT_ values). */
    public void setAct(byte act) {
        if (this.entityData.get(DATA_ACT) != act) {
            this.entityData.set(DATA_ACT, act);
        }
    }

    public byte getAct() {
        return this.entityData.get(DATA_ACT);
    }

    /** Server: it screams: the sound, and everyone close by sees it rear up and gape. */
    public void scream(float volume, float pitch) {
        this.playSound(ModSounds.SCREAM.get(), volume, pitch);
        this.level().broadcastEntityEvent(this, EVENT_SCREAM);
    }

    /** Client: 0 to 1 through a scream, or -1 when it is not screaming. */
    public float screamProgress(float partialTick) {
        float t = (this.tickCount - clientScreamStart + partialTick) / SCREAM_TICKS;
        return t >= 0F && t < 1F ? t : -1F;
    }

    /** Server: it kills an animal to feed on (one bite, its own attack). */
    public void killPrey(net.minecraft.world.entity.LivingEntity prey) {
        prey.hurt(this.damageSources().mobAttack(this), 1000F);
        this.playSound(ModSounds.BONE_CRACK.get(), 1.2F, 0.8F);
    }

    /** Server: its head turns a full turn round on its neck, slowly, the bones clicking. */
    public void spinHead() {
        this.level().broadcastEntityEvent(this, EVENT_HEAD_SPIN);
        this.playSound(ModSounds.BONE_CRACK.get(), 0.9F, 0.55F);
    }

    /** Client: 0 to 1 through turning its head right round, or -1. */
    public float headSpinProgress(float partialTick) {
        float t = (this.tickCount - clientHeadSpinStart + partialTick) / HEAD_SPIN_TICKS;
        return t >= 0F && t < 1F ? t : -1F;
    }

    // ------------------------------------------------------------------ leaping

    private int leapWindup;
    /** Ticks left creeping back before a leap, and shimmying in the crouch before it springs. */
    private int leapBack;
    private int leapWiggle;
    private int leapAir;
    private boolean leaping;
    /** This leap goes at a wall (a pillar) to grab it and climb on, not to land on the ground. */
    private boolean leapGrab;
    @Nullable
    private Vec3 leapTo;
    /** A leap up the side of a pillar ({@link #leapOnto}): the middle of the pillar, which it pushes into to grab on. */
    @Nullable
    private Vec3 leapGrabInto;

    /** Why the last {@link #leapAt} did not leap (for the tests), or null. */
    @Nullable
    public String lastLeapRefusal;

    /** In its true form, on the ground, doing nothing else: it could leap now. */
    public boolean canLeap() {
        return getDisguise() == Disguise.CRAWLER && !isLeaping() && standsOnSomething() && !this.isInWater() && !this.isPassenger()
                && !isStanding() && !isUpright() && !isHanging() && !isLying() && !isFlopped() && !isDancing() && !isTransforming();
    }

    /** On the ground (asked of the blocks too: a mob without AI never updates its on-ground flag). */
    private boolean standsOnSomething() {
        return this.onGround() || !this.level().noCollision(this, this.getBoundingBox().move(0, -0.05, 0));
    }

    /** Crouching to spring, or in the air. */
    public boolean isLeaping() {
        return leapBack > 0 || leapWiggle > 0 || leapWindup > 0 || leaping;
    }

    /**
     * Server: it leaps to {@code to}, up to {@link #LEAP_HEIGHT} blocks above it (a ledge, the top of your pillar, the roof
     * you are on) or across to it, in one high arc. Like a cat: up onto something, it creeps back a little first (when
     * there is room), then it crouches with its hindquarters shimmying ({@link #LEAP_WIGGLE_TICKS}), then it coils and
     * springs ({@link #LEAP_WINDUP} ticks): you see it coming.
     * False, and nothing happens, when it cannot leap now or something is in the way of the arc.
     */
    public boolean leapAt(Vec3 to) {
        return leapAt(to, false);
    }

    /**
     * Server: as {@link #leapAt(Vec3)}, or with {@code grab} at the side of a pillar: it springs up beside it, onto it,
     * and climbs on from there (the gap you broke out of your tower is no use: it leaps it).
     */
    public boolean leapAt(Vec3 to, boolean grab) {
        lastLeapRefusal = null;
        if (!canLeap()) {
            lastLeapRefusal = "cannot leap now (disguise " + getDisguise() + ", leaping " + isLeaping() + ", on ground "
                    + standsOnSomething() + ", in water " + isInWater() + ", transforming " + isTransforming() + ")";
            return false;
        }
        if (grab) {
            double up = to.y - this.getY();
            Vec3 side = new Vec3(to.x - this.getX(), 0, to.z - this.getZ());
            if (up < 0.5 || up > LEAP_HEIGHT || side.length() > 4) {
                return false;
            }
            net.minecraft.world.phys.AABB start = this.getBoundingBox();
            // Room to hop up off where it stands, and room in the air where it reaches the pillar.
            if (!this.level().noCollision(this, start.expandTowards(0, 1.0, 0))
                    || !this.level().noCollision(this, start.move(side.x, up, side.z).deflate(0.1))) {
                return false;
            }
            leapGrab = true;
            leapGrabInto = null;
            leapTo = to;
            leapWindup = LEAP_WINDUP;
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            this.level().broadcastEntityEvent(this, EVENT_LEAP);
            this.playSound(ModSounds.BONE_CRACK.get(), 1.2F, 0.7F);
            return true;
        }
        leapGrab = false;
        leapGrabInto = null;
        double rise = to.y - this.getY();
        Vec3 flat = new Vec3(to.x - this.getX(), 0, to.z - this.getZ());
        if (rise > LEAP_HEIGHT - 0.5 || rise < -6 || flat.length() > LEAP_ACROSS) {
            lastLeapRefusal = "too far: up " + rise + ", across " + flat.length();
            return false;
        }
        if (!arcClear(this.getBoundingBox(), rise, flat)) {
            lastLeapRefusal = "something in the way of the arc";
            return false;
        }
        leapTo = to;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        // Up onto something, it creeps back a step first, if there is ground behind it and the leap is clear from there.
        leapBack = 0;
        if (rise >= 1.8 && flat.length() > 0.5) {
            Vec3 back = flat.normalize().scale(-LEAP_BACK_DISTANCE);
            net.minecraft.world.phys.AABB behind = this.getBoundingBox().move(back.x, 0, back.z);
            if (this.level().noCollision(this, behind) && !this.level().noCollision(this, behind.move(0, -0.3, 0))
                    && flat.length() + LEAP_BACK_DISTANCE <= LEAP_ACROSS && arcClear(behind, rise, flat.subtract(back))) {
                leapBack = LEAP_BACK_TICKS;
            }
        }
        leapWiggle = leapBack > 0 ? 0 : LEAP_WIGGLE_TICKS;
        this.setAct(leapBack > 0 ? ACT_LEAP_BACK : ACT_LEAP_WIGGLE);
        return true;
    }

    /**
     * Server: up the side of a pillar (your tower, or the part of it left above a gap you broke out of it). It springs
     * straight up beside the pillar to {@code face} (a spot against one side of it, at the height it grabs it), across
     * onto that side at the top, and in toward {@code into} (the middle of the pillar) to cling to it; it climbs on
     * from there. Up to {@link #LEAP_HEIGHT} blocks. It needs room straight above it, and across to the spot at the top.
     * False, and nothing happens, when it cannot leap now or there is no room.
     */
    public boolean leapOnto(Vec3 face, Vec3 into) {
        lastLeapRefusal = null;
        if (!canLeap()) {
            lastLeapRefusal = "cannot leap now (disguise " + getDisguise() + ", leaping " + isLeaping() + ", on ground "
                    + standsOnSomething() + ", in water " + isInWater() + ", transforming " + isTransforming() + ")";
            return false;
        }
        double up = face.y - this.getY();
        Vec3 across = new Vec3(face.x - this.getX(), 0, face.z - this.getZ());
        if (up < 0.5 || up > LEAP_HEIGHT || across.length() > 3) {
            lastLeapRefusal = "too far up the pillar: up " + up + ", across " + across.length();
            return false;
        }
        net.minecraft.world.phys.AABB start = this.getBoundingBox();
        if (!this.level().noCollision(this, start.expandTowards(0, up + GRAB_OVERSHOOT + 0.1, 0))
                || !this.level().noCollision(this, start.move(0, up, 0).expandTowards(0, GRAB_OVERSHOOT + 0.1, 0)
                        .expandTowards(across.x, 0, across.z))) {
            lastLeapRefusal = "no room to spring up beside the pillar";
            return false;
        }
        leapGrab = true;
        leapGrabInto = into;
        leapTo = face;
        leapWindup = LEAP_WINDUP;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.level().broadcastEntityEvent(this, EVENT_LEAP);
        this.playSound(ModSounds.BONE_CRACK.get(), 1.2F, 0.7F);
        return true;
    }

    /** How far past the spot it grabs a pillar at the top of its leap goes (then it comes across onto the side). */
    private static final double GRAB_OVERSHOOT = 0.5;

    /** Room for the whole arc from {@code box}: straight up to the top, across at the top, and down onto the spot. */
    private boolean arcClear(net.minecraft.world.phys.AABB box, double rise, Vec3 flat) {
        double apex = Math.max(rise + 1.2, Math.min(LEAP_HEIGHT, 2.5 + flat.length() * 0.3));
        net.minecraft.world.phys.AABB top = box.move(0, apex, 0);
        return this.level().noCollision(this, box.expandTowards(0, apex, 0))
                && this.level().noCollision(this, top.expandTowards(flat.x, 0, flat.z))
                && this.level().noCollision(this, box.move(flat.x, rise + 0.05, flat.z).expandTowards(0, apex - rise, 0));
    }

    /** Server: the crouch and the spring, after the creeping back and the shimmy. */
    private void coil() {
        leapWindup = LEAP_WINDUP;
        this.setAct(ACT_NONE);
        this.level().broadcastEntityEvent(this, EVENT_LEAP);
        this.playSound(ModSounds.BONE_CRACK.get(), 1.2F, 0.7F);
    }

    /** Server, each tick: the crouch, the spring, the flight and the landing. */
    private void tickLeap() {
        if (leapBack > 0 || leapWiggle > 0) {
            Vec3 to = leapTo;
            if (to == null || !this.isAlive() || isFlopped() || this.isInWater()) {
                leapBack = 0;
                leapWiggle = 0;
                this.setAct(ACT_NONE);
                return;
            }
            float yaw = (float) (net.minecraft.util.Mth.atan2(to.z - this.getZ(), to.x - this.getX()) * (180F / Math.PI)) - 90F;
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (leapBack > 0) {
                // Creeping backwards, its eyes on where it will land.
                Vec3 away = new Vec3(this.getX() - to.x, 0, this.getZ() - to.z);
                if (away.lengthSqr() > 1e-4) {
                    Vec3 step = away.normalize().scale(LEAP_BACK_DISTANCE / LEAP_BACK_TICKS);
                    this.move(net.minecraft.world.entity.MoverType.SELF, step);
                }
                if (--leapBack == 0 || this.horizontalCollision) {
                    leapBack = 0;
                    leapWiggle = LEAP_WIGGLE_TICKS;
                    this.setAct(ACT_LEAP_WIGGLE);
                }
                return;
            }
            if (--leapWiggle == 0) {
                coil();
            }
            return;
        }
        if (leapWindup > 0) {
            Vec3 to = leapTo;
            if (to == null || !this.isAlive() || isFlopped()) {
                leapWindup = 0;
                return;
            }
            float yaw = (float) (net.minecraft.util.Mth.atan2(to.z - this.getZ(), to.x - this.getX()) * (180F / Math.PI)) - 90F;
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (--leapWindup == 0) {
                spring(to);
            }
            return;
        }
        if (!leaping) {
            return;
        }
        leapAir++;
        steer();
        if (this.isNoAi()) {
            // (a statue, e.g. in a test: nothing moves it, so the flight is played here the way any mob falls)
            Vec3 v = this.getDeltaMovement();
            this.move(net.minecraft.world.entity.MoverType.SELF, v);
            this.setDeltaMovement(v.x * 0.91, (v.y - 0.08) * 0.98, v.z * 0.91);
        }
        boolean grabbed = leapGrab && leapAir > 1 && this.horizontalCollision;
        if (grabbed || (this.onGround() && leapAir > 2) || this.isInWater() || leapAir > 100 || !this.isAlive()) {
            leaping = false;
            leapGrab = false;
            leapGrabInto = null;
            this.level().broadcastEntityEvent(this, EVENT_LAND);
            this.playSound(ModSounds.STEP_SPRINT.get(), 2.0F, 0.6F);
            this.playSound(ModSounds.BONE_CRACK.get(), 1.0F, 0.9F);
        }
    }

    /** Off the ground: straight at the spot, high enough to clear what is in the way and come down on it. */
    private void spring(Vec3 to) {
        double rise = to.y - this.getY();
        Vec3 flat = new Vec3(to.x - this.getX(), 0, to.z - this.getZ());
        double apex = leapGrab ? rise + (leapGrabInto != null ? GRAB_OVERSHOOT : 1.0)
                : Math.max(rise + 1.2, Math.min(LEAP_HEIGHT, 2.5 + flat.length() * 0.3));
        // The speed up that reaches the top of the arc, and the ticks until it is back down at the spot's height
        // (a mob in the air: each tick it moves, loses 0.08 of its speed up and 2% of it, and 9% of its speed across).
        double lo = 0.3;
        double hi = 2.4; // (enough for a leap of LEAP_HEIGHT and more)
        for (int i = 0; i < 24; i++) {
            double mid = (lo + hi) / 2;
            if (peak(mid) < apex) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        leaping = true;
        leapAir = 0;
        this.setDeltaMovement(0, hi, 0);
        steer();
        this.hasImpulse = true;
        this.playSound(ModSounds.ALERT.get(), 1.5F, 0.6F);
    }

    /**
     * Its speed across for the next tick of the flight: barely any until it is up past the edge it leaps onto (so it
     * does not slam into the side of it), then just enough to come down on the spot.
     */
    private void steer() {
        Vec3 to = leapTo;
        if (to == null) {
            return;
        }
        Vec3 v = this.getDeltaMovement();
        double dx = to.x - this.getX();
        double dz = to.z - this.getZ();
        double left = Math.sqrt(dx * dx + dz * dz);
        double speed;
        if (leapGrab && leapGrabInto != null) {
            if (v.y > 0 && this.getY() < to.y - 0.2) {
                speed = 0; // straight up beside the pillar first
            } else if (left > 0.05) {
                speed = Math.min(left, 0.45); // across onto its side, at the top
            } else {
                // Against it: in toward the middle of the pillar, to cling to it (then it climbs on up).
                double ix = leapGrabInto.x - this.getX();
                double iz = leapGrabInto.z - this.getZ();
                double in = Math.sqrt(ix * ix + iz * iz);
                if (in > 1e-3) {
                    this.setDeltaMovement(ix / in * 0.3, v.y, iz / in * 0.3);
                }
                return;
            }
        } else if (leapGrab) {
            speed = Math.min(left, 0.45); // (straight over to the pillar: it climbs from there)
        } else if (v.y > 0 && this.getY() < to.y + 0.6) {
            // Rising: in toward the edge as fast as the air allows but never into it, like a cat going up close to
            // the face and over the top (from where it crept back to, it has some way to go).
            speed = Math.min(left, 0.4);
            if (left > 1e-3 && !this.level().noCollision(this,
                    this.getBoundingBox().move(dx / left * speed, Math.max(0, v.y), dz / left * speed))) {
                speed = 0;
            }
        } else {
            int ticks = 0;
            double y = this.getY() - to.y;
            double vy = v.y;
            while (ticks < 100 && (vy > 0 || y > 0)) {
                y += vy;
                vy = (vy - 0.08) * 0.98;
                ticks++;
            }
            speed = Math.min(1.2, left / Math.max(1, ticks));
        }
        if (left < 1e-3) {
            this.setDeltaMovement(0, v.y, 0);
        } else {
            this.setDeltaMovement(dx / left * speed, v.y, dz / left * speed);
        }
    }

    /** How high a mob goes that leaves the ground at {@code vy} blocks a tick. */
    private static double peak(double vy) {
        double y = 0;
        while (vy > 0) {
            y += vy;
            vy = (vy - 0.08) * 0.98;
        }
        return y;
    }

    /** Server: its high swipe (everyone close by sees it). */
    public void startKnock() {
        this.swing(InteractionHand.MAIN_HAND);
        this.level().broadcastEntityEvent(this, EVENT_KNOCK);
    }

    /** Client: 0 to 1 through its high swipe, or -1. */
    public float knockProgress(float partialTick) {
        float t = (this.tickCount - clientKnockStart + partialTick) / KNOCK_TICKS;
        return t >= 0F && t < 1F ? t : -1F;
    }

    /** Client: 0 to 1 through its crouch before a leap, or -1. */
    public float leapCrouchProgress(float partialTick) {
        float t = (this.tickCount - clientLeapStart + partialTick) / LEAP_WINDUP;
        return t >= 0F && t < 1F ? t : -1F;
    }

    /** Client: seconds in the air since it sprang, or -1 when it is not mid-leap. */
    public float leapAirSeconds(float partialTick) {
        if (clientLandStart > clientLeapStart) {
            return -1F;
        }
        float t = this.tickCount - clientLeapStart - LEAP_WINDUP + partialTick;
        return t >= 0F && t < 110F ? t / 20F : -1F;
    }

    /** Client: 0 to 1 through taking the landing, or -1. */
    public float leapLandProgress(float partialTick) {
        if (clientLandStart < clientLeapStart) {
            return -1F;
        }
        float t = (this.tickCount - clientLandStart + partialTick) / LAND_TICKS;
        return t >= 0F && t < 1F ? t : -1F;
    }

    /** Server: kicked, it goes tumbling head over heels through the air until it lands. */
    public void startTumble() {
        this.level().broadcastEntityEvent(this, EVENT_TUMBLE);
    }

    /** Client: 0 to 1 through the kick, or -1 when it is not kicking. */
    public float kickProgress(float partialTick) {
        float t = (this.tickCount - clientKickStart + partialTick) / KICK_TICKS;
        return t >= 0F && t < 1F ? t : -1F;
    }

    /** Client: how far over it has turned (degrees), tumbling through the air after the kick; 0 once it has landed. */
    public float tumbleAngle(float partialTick) {
        float t = this.tickCount - clientTumbleStart + partialTick;
        if (t < 0F || clientTumbleStart == -1000) {
            return 0F; // (never kicked: it must not tumble, however long ago "never" looks)
        }
        if (clientTumbleLand < 0) {
            return t * 32F;
        }
        // Landed: it rolls the rest of the way over (or back) onto its feet in a few ticks, no snap.
        float at = ((clientTumbleLand - clientTumbleStart) * 32F) % 360F;
        float k = net.minecraft.util.Mth.clamp((this.tickCount - clientTumbleLand + partialTick) / 6F, 0F, 1F);
        return k >= 1F ? 0F : net.minecraft.util.Mth.lerp(k, at, at > 180F ? 360F : 0F);
    }

    private int clientTumbleLand = -1;

    /** Client: how far it is turned onto the wall (90) or ceiling (180), eased, for the renderer. */
    public float clingAngle(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, clientClingAnglePrev, clientClingAngle);
    }

    private float clientClingAngle;
    private float clientClingAnglePrev;

    private void tickClingAngle() {
        byte cling = this.entityData.get(DATA_CLING);
        float target = cling == CLING_CEILING || cling == CLING_HANG ? 180F : cling == CLING_WALL ? 90F : 0F;
        clientClingAnglePrev = clientClingAngle;
        clientClingAngle += net.minecraft.util.Mth.clamp(target - clientClingAngle, -22F, 22F); // a quick turn, not a snap
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && headTwist != 0F) {
            this.setYHeadRot(this.yBodyRot + headTwist); // a tell: its head turned further than a person's can (MimicTells)
        }
        if (this.level().isClientSide) {
            boolean dancing = isDancing();
            if (dancing && !clientWasDancing) {
                clientDanceStart = this.tickCount;
            }
            clientWasDancing = dancing;
            if (isFlopped() && clientFlopStart < 0) {
                clientFlopStart = this.tickCount;
            }
            if (dancing) {
                this.yBodyRot = this.getYHeadRot(); // turn the whole body on the hop
            }
            tickClingAngle();
            faceTheWall();
            if (clientTumbleLand < 0 && this.tickCount - clientTumbleStart > 4 && this.tickCount - clientTumbleStart < 200
                    && (this.onGround() || this.tickCount - clientTumbleStart >= 60)) {
                clientTumbleLand = this.tickCount; // (down: from here it eases upright)
            }
            clientStandPrev = clientStand;
            clientStand += net.minecraft.util.Mth.clamp((isStanding() ? 1F : 0F) - clientStand, -0.08F, 0.05F); // rises slowly, drops fast
            clientUprightPrev = clientUpright;
            clientUpright += net.minecraft.util.Mth.clamp((isUpright() ? 1F : 0F) - clientUpright, -0.1F, 0.1F);
            clientTicker.accept(this);
        } else {
            if (this.isNoAi() && brain != null && !brain.isEnded()) {
                brain.dismiss(); // a hunting creature frozen with /data: it leaves instead of holding a hunt forever
            }
            tickLeap();
            // (its climbing state is worked out in travel, once a tick, right before it moves)
            if (isAttackForm() && this.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat) {
                this.stopRiding(); // seated in a boat while disguised, then it showed what it is: it climbs out
            }
            if ((this.tickCount + this.getId()) % 10 == 0) {
                noteWhoSeesItsRealShape();
            }
            if (flopLeft > 0) {
                if (this.level() instanceof ServerLevel level) {
                    digEffects(level, FLOP_TICKS - flopLeft);
                }
                if (--flopLeft == 0) {
                    this.discard(); // gone into the ground (which is just as it was: not a block was touched)
                }
            }
        }
    }

    @Override
    public boolean onClimbable() {
        return this.climbing || super.onClimbable();
    }

    /** How much faster than a spider it goes up a wall (vanilla climbing is about 0.12 blocks a tick). */
    public static final double CLIMB_BOOST = 1.65;

    @Override
    public void travel(net.minecraft.world.phys.Vec3 input) {
        if (!this.level().isClientSide) {
            updateClimbingState();
        }
        // Through a poured bucket it walks as on dry ground (not slowed, not floated).
        this.inSpillTravel = isAttackForm() && !this.isInLava() && this.isInWater() && !inWaterBody();
        try {
            super.travel(input);
        } finally {
            this.inSpillTravel = false;
        }
        // Minecraft resets a climber's speed to its own fixed value every tick: scale that up while it is on a wall.
        if (this.climbing && this.horizontalCollision) {
            net.minecraft.world.phys.Vec3 v = getDeltaMovement();
            if (v.y > 0) {
                setDeltaMovement(v.x, v.y * CLIMB_BOOST, v.z);
            }
        } else if (this.climbingSpill && !this.horizontalCollision) {
            net.minecraft.world.phys.Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, Math.max(v.y, 0.22), v.z); // up the column of water
        }
    }

    public boolean isClimbing() {
        return this.climbing;
    }

    // ------------------------------------------------------------------ lying in cover / flopping flat

    public boolean isLying() {
        return hasFlag(FLAG_LYING);
    }

    public void setLying(boolean lying) {
        if (lying != isLying()) {
            setFlag(FLAG_LYING, lying);
            refreshDimensions();
        }
    }

    // ------------------------------------------------------------------ standing up / hanging from a tree

    public byte getForm() {
        return this.entityData.get(DATA_FORM);
    }

    public void setForm(byte form) {
        this.entityData.set(DATA_FORM, form);
    }

    public boolean isBig() {
        return getForm() == FORM_BIG;
    }

    public boolean isUpright() {
        return this.entityData.get(DATA_UPRIGHT);
    }

    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    public void setEnraged(boolean on) {
        this.entityData.set(DATA_ENRAGED, on);
    }

    /** Rises up on its hind legs at its normal size, or drops back onto all fours. The caller checks there is room. */
    public void setUpright(boolean upright) {
        if (upright != isUpright()) {
            this.entityData.set(DATA_UPRIGHT, upright);
            refreshDimensions();
        }
    }

    /** Room over it to stand upright at its normal size. */
    public boolean roomToStandUpright() {
        return this.level().noCollision(this, net.minecraft.world.phys.AABB.ofSize(this.position().add(0, UPRIGHT_HEIGHT / 2, 0),
                0.9, UPRIGHT_HEIGHT, 0.9));
    }

    private float clientUpright;
    private float clientUprightPrev;
    /** Client only: a frozen figure (winter omen) holds still from this game time on; -1 for a living one. */
    public long clientFrozenAt = -1;

    /** Client: 0 on all fours, 1 risen up at its normal size. */
    public float uprightProgress(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, clientUprightPrev, clientUpright);
    }

    /** Client: already fully risen (a figure there for a moment only, like the face in the window). */
    public void snapUpright() {
        clientUpright = 1F;
        clientUprightPrev = 1F;
    }

    public boolean isStanding() {
        return hasFlag(FLAG_STANDING);
    }

    /** Rises up (taller than the trees) or drops back onto all fours. The caller checks there is room. */
    public void setStanding(boolean standing) {
        if (standing != isStanding()) {
            setFlag(FLAG_STANDING, standing);
            refreshDimensions();
        }
    }

    /** Would it fit standing up where it is (nothing in the way of a 9.5 block tall body)? */
    public boolean roomToStand() {
        return this.level().noCollision(this, net.minecraft.world.phys.AABB.ofSize(this.position().add(0, STANDING_HEIGHT / 2, 0),
                0.9, STANDING_HEIGHT, 0.9));
    }

    private boolean hanging;

    /** Client too: hanging upside down under a branch (drawn with its limbs gripping the wood and its neck hanging down). */
    public boolean isHanging() {
        return this.entityData.get(DATA_CLING) == CLING_HANG;
    }

    /** Server: grips the underside of the block above it and hangs there, perfectly still; false lets it drop. */
    public void setHanging(boolean on) {
        if (on == hanging) {
            return;
        }
        hanging = on;
        this.setNoGravity(on);
        refreshDimensions();
        if (!on && this.entityData.get(DATA_CLING) == CLING_HANG) {
            this.entityData.set(DATA_CLING, CLING_NONE);
        }
    }

    private float clientStand;
    private float clientStandPrev;

    /** Client: 0 on all fours, 1 fully risen (the renderer stretches it to its full height as it rises). */
    public float standProgress(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, clientStandPrev, clientStand);
    }

    public boolean isFlopped() {
        return hasFlag(FLAG_FLOPPED);
    }

    /**
     * Digging itself into the ground: earth from the block it stands on sprays up, with that block's digging sound.
     * Only the look and the sound of it: the block itself is never broken or changed.
     */
    private void digEffects(ServerLevel level, int age) {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.2, getZ());
        BlockState ground = level.getBlockState(below);
        if (ground.isAir() || !ground.getFluidState().isEmpty() || ground.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE) {
            ground = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        }
        net.minecraft.world.phys.Vec3 front = Vec3.directionFromRotation(0F, this.yBodyRot).scale(0.5);
        if (age % 2 == 0) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground),
                    getX() + front.x, getY() + 0.15, getZ() + front.z, 6, 0.3, 0.05, 0.3, 0.12);
        }
        if (age % 4 == 0) {
            var sound = ground.getSoundType();
            level.playSound(null, getX(), getY(), getZ(), sound.getHitSound(), net.minecraft.sounds.SoundSource.HOSTILE,
                    (sound.getVolume() + 1F) * 0.5F, sound.getPitch() * (0.75F + this.random.nextFloat() * 0.2F));
        }
    }

    /** Spotted: it digs itself into the ground (two seconds of scrabbling, sinking out of sight), and is gone. */
    public void beginFlop() {
        setFlag(FLAG_FLOPPED, true);
        setInvulnerable(true);
        this.getNavigation().stop();
        this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        flopLeft = FLOP_TICKS;
    }

    /** Client: 0 = it has just started digging, 1 = it is fully under the ground. */
    public float flopProgress(float partialTick) {
        if (!isFlopped() || clientFlopStart < 0) {
            return 0F;
        }
        return net.minecraft.util.Mth.clamp((this.tickCount + partialTick - clientFlopStart) / FLOP_TICKS, 0F, 1F);
    }

    // ------------------------------------------------------------------ the macarena

    public boolean isDancing() {
        return hasFlag(FLAG_DANCING);
    }

    /** Client: ticks (with partial) since the dance started, for the animation. */
    public float danceTime(float partialTick) {
        return this.tickCount + partialTick - clientDanceStart;
    }

    /** Harmless, invulnerable, dances {@code loops} times through, then vanishes. Never hunts. */
    public void startMacarena(int loops) {
        setDisguise(Disguise.CRAWLER); // the pale one stands up on its hind legs to dance
        setDisguiseName(null);
        clearEquipment();
        setFlag(FLAG_DANCING, true);
        setInvulnerable(true);
        danceTick = 0;
        danceTicksLeft = Math.max(1, loops) * MacarenaDance.CYCLE_TICKS;
    }

    private void tickDance() {
        this.getNavigation().stop();
        MacarenaDance.beat(this, danceTick);
        // Count 16: hop and turn a quarter to the left.
        if (danceTick % MacarenaDance.TICKS_PER_COUNT == 0 && MacarenaDance.count(danceTick) == 15) {
            float yaw = this.getYRot() - 90.0F;
            this.setYRot(yaw);
            this.setYHeadRot(yaw);
            this.setYBodyRot(yaw);
            if (this.onGround()) {
                this.getJumpControl().jump();
            }
        } else {
            this.setYHeadRot(this.getYRot());
            this.setYBodyRot(this.getYRot());
        }
        danceTick++;
        if (--danceTicksLeft <= 0 && this.level() instanceof ServerLevel level) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(),
                    30, 0.3, 0.6, 0.3, 0.02);
            this.playSound(ModSounds.VANISH.get(), 1.0F, 1.2F);
            this.discard();
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (!this.level().isClientSide) {
            if ((!this.isRemoved() || !this.getRemovalReason().shouldDestroy()) && brain != null && !brain.isEnded()) {
                // Not removed, only unloaded (it is never saved, so vanilla keeps it in memory): it must not wake up
                // again later, hunting, where the director can no longer see it.
                brain.onUnloaded();
            }
            LurkerDirector.onRemoved(this);
        }
    }

    // ------------------------------------------------------------------ synced look

    public Disguise getDisguise() {
        return Disguise.byId(this.entityData.get(DATA_DISGUISE));
    }

    public void setDisguise(Disguise disguise) {
        this.entityData.set(DATA_DISGUISE, disguise.ordinal());
        // A sitting dog or a grazing sheep that changes shape does not carry the pose into the new one.
        if (disguise != Disguise.DOG) {
            setFlag(FLAG_SITTING, false);
        }
        if (disguise != Disguise.SHEEP) {
            setFlag(FLAG_GRAZING, false);
        }
        if (disguise != Disguise.PLAYER) {
            setCrouching(false);
            this.setSwimming(false);
        }
        applyMovementRules(disguise);
        if (disguise.isAttackForm()) {
            // Its real shape has no name: otherwise a death message would say a friend (or a dog) killed you.
            this.setCustomName(null);
        }
        this.refreshDimensions();
    }

    /**
     * Anyone looking straight at it while it is itself (its pale shape, not a disguise) has now seen it: from then on
     * a faint picture of it shows whenever they sleep.
     */
    private void noteWhoSeesItsRealShape() {
        if (getDisguise() != Disguise.CRAWLER || this.isInvisible() || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        for (net.minecraft.server.level.ServerPlayer p : level.players()) {
            if (p.isSpectator() || p instanceof net.minecraftforge.common.util.FakePlayer || p.distanceToSqr(this) > 64 * 64) {
                continue;
            }
            Vec3 to = new Vec3(getX(), getY(0.5), getZ()).subtract(p.getEyePosition());
            double len = to.length();
            if (len > 1e-3 && p.getViewVector(1F).dot(to.scale(1 / len)) > 0.85 && p.hasLineOfSight(this)) {
                com.foglurker.world.SleepParalysis.sawRealShape(p);
            }
        }
    }

    /**
     * In its true form it will not be seated in a boat: a boat put down in its way seats any mob narrower than itself
     * (an enderman, a zombie...), and would hold it there. Disguised, it does what the mob it copies would do.
     */
    @Override
    protected boolean canRide(net.minecraft.world.entity.Entity vehicle) {
        return !(isAttackForm() && vehicle instanceof net.minecraft.world.entity.vehicle.Boat) && super.canRide(vehicle);
    }

    public boolean isAttackForm() {
        return getDisguise().isAttackForm();
    }

    /**
     * Human forms happily swim across water like a player would; animals avoid it like animals do;
     * the attacking form will not set foot in it.
     */
    private void applyMovementRules(Disguise d) {
        boolean attackForm = d.isAttackForm();
        if (this.getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanFloat(!attackForm);
        }
        this.setPathfindingMalus(BlockPathTypes.WATER, attackForm ? -1.0F : d.isPassive() ? 8.0F : 0.0F);
        this.setPathfindingMalus(BlockPathTypes.WATER_BORDER, attackForm ? 16.0F : d.isPassive() ? 8.0F : 0.0F);
    }

    // ------------------------------------------------------------------ swimming (human forms)

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            driveSwimming();
        }
    }

    /** In a player's shape it sprint-swims exactly like a player: flat in the water and fast. */
    private void driveSwimming() {
        if (this.isNoAi()) {
            return;
        }
        boolean canSprintSwim = getDisguise() == Disguise.PLAYER;
        boolean wantSwim = canSprintSwim && this.isInWater() && this.getNavigation().isInProgress();
        if (wantSwim) {
            if (!this.isSwimming()) {
                this.setSwimming(true);
                this.setSprinting(true);
            }
            if (this.getPose() != Pose.SWIMMING) {
                this.setPose(Pose.SWIMMING); // every tick: copying your crouch must not stand it up mid-swim
            }
            Path path = this.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                Vec3 next = path.getNextEntityPos(this);
                Vec3 dir = new Vec3(next.x - this.getX(), 0, next.z - this.getZ());
                if (dir.lengthSqr() > 1.0E-4) {
                    dir = dir.normalize();
                    // Sprint-swim push; with water drag this tops out near a player's ~5.6 blocks/s.
                    this.setDeltaMovement(this.getDeltaMovement().add(dir.x * 0.03, 0, dir.z * 0.03));
                }
            }
        } else if (this.isSwimming()) {
            this.setSwimming(false);
            this.setSprinting(false);
        }
        if (!wantSwim && this.getPose() == Pose.SWIMMING
                && this.level().noCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(this.position()))) {
            this.setPose(Pose.STANDING); // tried every tick, so leaving water under a low ceiling cannot leave it flat
        }
    }

    @Nullable
    public UUID getMimicUuid() {
        return this.entityData.get(DATA_MIMIC_UUID).orElse(null);
    }

    public String getMimicName() {
        return this.entityData.get(DATA_MIMIC_NAME);
    }

    public void setMimic(@Nullable UUID id, String name) {
        this.entityData.set(DATA_MIMIC_UUID, Optional.ofNullable(id));
        this.entityData.set(DATA_MIMIC_NAME, name == null ? "" : name);
    }

    public int getSkinParts() {
        return this.entityData.get(DATA_SKIN) & 0xFF;
    }

    public HumanoidArm getMimicMainArm() {
        return (this.entityData.get(DATA_SKIN) >> 8 & 1) == 1 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, variant);
    }

    public boolean hasFlag(int flag) {
        return (this.entityData.get(DATA_FLAGS) & flag) != 0;
    }

    public void setFlag(int flag, boolean on) {
        byte b = this.entityData.get(DATA_FLAGS);
        this.entityData.set(DATA_FLAGS, (byte) (on ? b | flag : b & ~flag));
    }

    public boolean isTransforming() {
        return hasFlag(FLAG_TRANSFORMING);
    }

    public void setCrouching(boolean crouch) {
        this.setShiftKeyDown(crouch);
        this.setPose(crouch ? Pose.CROUCHING : Pose.STANDING);
    }

    /** Copies a real player's skin layers, main arm, armour and held items. */
    public void copyLookOf(ServerPlayer player) {
        int parts = 0;
        for (PlayerModelPart part : PlayerModelPart.values()) {
            if (player.isModelPartShown(part)) {
                parts |= part.getMask();
            }
        }
        int arm = player.getMainArm() == HumanoidArm.RIGHT ? 1 : 0;
        this.entityData.set(DATA_SKIN, parts | (arm << 8));
        this.setLeftHanded(arm == 0);
        copyEquipmentOf(player);
    }

    public void copyEquipmentOf(LivingEntity source) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack theirs = source.getItemBySlot(slot);
            if (!ItemStack.matches(theirs, this.getItemBySlot(slot))) {
                this.setItemSlot(slot, theirs.copy());
            }
        }
    }

    public void clearEquipment() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_DISGUISE.equals(key) || DATA_FLAGS.equals(key) || DATA_CLING.equals(key) || DATA_UPRIGHT.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        Disguise d = getDisguise();
        if (d == Disguise.PLAYER && pose == Pose.CROUCHING) {
            return EntityDimensions.scalable(0.6F, 1.5F);
        }
        if (isFlopped()) {
            return EntityDimensions.scalable(d.dimensions().width, 0.2F); // a pancake has no tall invisible box
        }
        if (d == Disguise.CRAWLER && (hanging || isHanging())) {
            return EntityDimensions.scalable(0.9F, HANGING_HEIGHT); // from the branch down to its dangling head
        }
        if (d == Disguise.CRAWLER && isStanding()) {
            return EntityDimensions.scalable(0.9F, STANDING_HEIGHT);
        }
        if (d == Disguise.CRAWLER && isUpright()) {
            return EntityDimensions.scalable(0.9F, UPRIGHT_HEIGHT);
        }
        if (d == Disguise.CRAWLER && isLying()) {
            return EntityDimensions.scalable(0.9F, 0.6F); // flat in the grass: no hitbox poking out
        }
        if (d == Disguise.PLAYER && pose == Pose.SWIMMING) {
            return EntityDimensions.scalable(0.6F, 0.6F);
        }
        return d.dimensions();
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        if (getDisguise() == Disguise.PLAYER) {
            return pose == Pose.CROUCHING ? 1.27F : pose == Pose.SWIMMING ? 0.4F : 1.62F;
        }
        if (isFlopped()) {
            return 0.15F; // sunk into the ground
        }
        if (getDisguise() == Disguise.CRAWLER) {
            return isStanding() ? STANDING_HEIGHT - 0.6F : isUpright() ? UPRIGHT_HEIGHT - 0.35F : isLying() ? 0.5F : 0.95F; // the head hangs low and forward
        }
        return dims.height * 0.85F;
    }

    // ------------------------------------------------------------------ combat

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.SWEET_BERRY_BUSH)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.FREEZE)) {
            // (Cactus and powder snow too: a cactus moat must not be a free way to rest it for the whole server.)
            return false;
        }
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // /kill and the void: it simply melts back into the fog (no drops, no rest).
            if (brain != null) {
                brain.dismiss(true); // not an escape: no "you got away"
            } else {
                this.discard();
            }
            return true;
        }
        if (isFlopped() || isDancing()) {
            return false; // sinking away or dancing: untouchable, even for creative players
        }
        if (brain != null && brain.inIntervention()) {
            return false; // held by the hand from the clouds: nothing reaches it
        }
        if (brain != null && source.getEntity() instanceof Player p) {
            brain.onHurtBy(p);
        }
        // The Protector of the Fog: 10 (15 on a critical hit) straight through its armour.
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity() instanceof Player p && source.getDirectEntity() == p
                && p.getMainHandItem().getItem() instanceof com.foglurker.item.ProtectorOfTheFogItem
                && amount > 1.0F) { // (a sweep from hitting something next to it does exactly 1: that is not a Protector hit)
            return super.hurt(com.foglurker.registry.ModDamageTypes.source(p, com.foglurker.registry.ModDamageTypes.PROTECTOR),
                    amount * com.foglurker.item.ProtectorOfTheFogItem.LURKER_MULTIPLIER);
        }
        return super.hurt(source, amount);
    }

    /** True when enough time has passed since the last hit (3 s on very easy ... 1.5 s on deathwish; 50% longer while weakened). */
    public boolean canAttackNow() {
        int cooldown = difficulty().attackCooldownTicks();
        if (this.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
            cooldown = cooldown * 3 / 2;
        }
        return this.tickCount - lastAttackTick >= cooldown;
    }

    // ------------------------------------------------------------------ death

    /** The killing blow came from a player (only then does it drop anything). */
    private boolean killedByPlayer;

    /** Client only: what its animation remembers between frames (smoothed speed, blends, where it is looking). */
    public Object rigState;
    /** Client only: what its body sounds remember between ticks (the gait, when it last breathed, ...). */
    public Object soundState;

    @Override
    public void die(DamageSource source) {
        boolean serverSide = !this.level().isClientSide && !this.isRemoved() && !this.dead;
        if (serverSide) {
            killedByPlayer = source.getEntity() instanceof Player; // read by the loot drop inside super.die
        }
        super.die(source);
        // Everything else only once it really died: another mod can cancel the death, and then it must stay
        // exactly as it was (disguise, copied gear, no "killed" broadcast, no rest).
        if (serverSide && this.dead) {
            this.setDisguise(Disguise.CRAWLER); // whatever it was wearing, it dies as itself
            this.setFlag(FLAG_TRANSFORMING | FLAG_ANGRY | FLAG_SITTING | FLAG_LYING, false); // no shaking or hidden corpse
            this.clearEquipment();
            if (brain != null) {
                brain.onDeath();
                com.foglurker.brain.LurkerDirector.onKilled(this,
                        source.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null);
                if (killedByPlayer && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
                    com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(sp, this.getUUID()); // (Santa noticed)
                    if (brain.isEnraged()) { // (killing it in its rage is surviving it too)
                        com.foglurker.world.ModAdvancements.award(sp, com.foglurker.world.ModAdvancements.AGAINST_ALL_ODDS);
                    }
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHitByPlayer) {
        super.dropCustomDeathLoot(source, looting, recentlyHitByPlayer);
        if (!killedByPlayer || brain == null) {
            return; // only when a player landed the killing blow (not lava after a player's hit)
        }
        boolean night = !this.level().isDay(); // (the Nether and End have no daylight: there it counts as night)
        for (net.minecraft.world.item.ItemStack stack : LurkerLoot.roll(difficulty(), night, this.getRandom())) {
            this.spawnAtLocation(stack);
        }
    }

    @Override
    public int getExperienceReward() {
        return brain == null ? 0 : difficulty().lurkerHearts() / 2; // 25 / 37 / 50 / 62 / 87
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!canAttackNow()) {
            return false;
        }
        lastAttackTick = this.tickCount;
        LurkerDifficulty diff = difficulty();
        boolean oneShot = diff.isOneShot();
        DamageSource src = ModDamageTypes.source(this, oneShot ? ModDamageTypes.LURKER_ONESHOT : ModDamageTypes.LURKER);
        float damage;
        // Enraged, or Santa is FURIOUS with the one it hits: one blow ends you whatever you wear.
        boolean enraged = brain != null && brain.isEnraged()
                || target instanceof net.minecraft.server.level.ServerPlayer furiousWith && com.foglurker.brain.NaughtyOrNice.furious(furiousWith);
        if (enraged) {
            // Broke free of the crucifix's hand: its blow ends you whatever you wear (a raised shield still stops it,
            // and a Totem of Undying still saves you: those are not armour).
            src = ModDamageTypes.source(this, ModDamageTypes.LURKER_ONESHOT);
        }
        if (target instanceof LivingEntity && enraged) {
            damage = 1_000_000F;
        } else if (target instanceof LivingEntity living && oneShot) {
            // A whole health bar: it kills you outright unless your armour (or absorption hearts) saves you.
            damage = living.getMaxHealth();
        } else {
            damage = diff.damagePerHit();
            if (!(target instanceof Player)) {
                damage = Math.max(damage, 8.0F);
            }
        }
        if (!enraged && target instanceof net.minecraft.server.level.ServerPlayer sp) {
            damage *= (float) com.foglurker.brain.NaughtyOrNice.factor(sp, com.foglurker.brain.NaughtyOrNice.Worse.DAMAGE); // (Santa's list)
        }
        if (this.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
            damage *= 0.6F; // weakened by a scare burst: 40% less, the Deathwish bite too
        }
        if (target instanceof LivingEntity living && !enraged) {
            damage *= 1F - LurkerArmor.reduction(living); // only good armour stops it (see LurkerArmor)
        }
        // A raised shield facing it stops the bite. (Its bite skips armour, because only the mod's own armour table counts
        // against it, and in vanilla whatever skips armour skips shields too: so the shield is checked here. The
        // Deathwish bite still goes straight through.)
        if (!oneShot && target instanceof LivingEntity living && living.isDamageSourceBlocked(this.damageSources().mobAttack(this))) {
            this.swing(InteractionHand.MAIN_HAND);
            ItemStack shield = living.getUseItem();
            InteractionHand hand = living.getUsedItemHand();
            if (damage >= 3F && !shield.isEmpty()) { // (wear on the shield, as from any hit it stops)
                shield.hurtAndBreak(1 + net.minecraft.util.Mth.floor(damage), living, e -> e.broadcastBreakEvent(hand));
                if (shield.isEmpty()) {
                    living.stopUsingItem();
                    this.level().playSound(null, living.getX(), living.getY(), living.getZ(), SoundEvents.SHIELD_BREAK,
                            living.getSoundSource(), 0.8F, 0.8F + this.random.nextFloat() * 0.4F);
                }
            }
            this.level().broadcastEntityEvent(living, (byte) 29); // the shield-block sound
            this.knockback(0.5D, living.getX() - this.getX(), living.getZ() - this.getZ());
            return false;
        }
        this.swing(InteractionHand.MAIN_HAND);
        boolean hit = target.hurt(src, damage);
        if (hit) {
            this.playSound(ModSounds.ATTACK.get(), 1.0F, 0.8F + this.random.nextFloat() * 0.3F);
            if (target instanceof LivingEntity living) {
                living.knockback(0.6D, this.getX() - target.getX(), this.getZ() - target.getZ());
                if (isAttackForm()) {
                    chomp(living, diff);
                }
            }
            this.setLastHurtMob(target);
        }
        return hit;
    }

    /**
     * The bite goes into your leg: Slowness I for 10 seconds on every mode. On Hard and Deathwish it
     * also mauls the leg for those 10 seconds: no jumping, no getting into a boat, and it drags you
     * out of a boat you are sitting in on land.
     */
    private void chomp(LivingEntity victim, LurkerDifficulty diff) {
        if (!victim.isAlive() || com.foglurker.armor.FogArmor.hasFullSet(victim)) {
            return; // (a full set of Armour of the Fog shrugs off the bite's slowness and mauling)
        }
        victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
                200, 0, false, true, true), this);
        this.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.0F, 0.6F);
        boolean mauls = diff == LurkerDifficulty.HARD || diff == LurkerDifficulty.DEATHWISH;
        if (mauls) {
            victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.foglurker.registry.ModEffects.MAULED.get(),
                    200, 0, false, true, true), this);
            if (victim.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat boat && !com.foglurker.brain.SpotFinder.isHullOnWaterBody(boat)) {
                victim.stopRiding(); // on land only: a boat that is afloat is your way out
            }
        }
        if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.displayClientMessage(net.minecraft.network.chat.Component.literal(mauls
                    ? "It bit into your leg. You can't jump."
                    : "It bit into your leg.").withStyle(net.minecraft.ChatFormatting.DARK_RED), true);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide() && getForm() == FORM_BRUISED && com.foglurker.brain.LurkerBrain.isMeat(player.getItemInHand(hand))) {
            return InteractionResult.SUCCESS; // the stray takes it: the client must not also eat it or try the other hand
        }
        if (brain != null && player instanceof ServerPlayer sp) {
            return brain.onInteract(sp, hand) ? InteractionResult.sidedSuccess(this.level().isClientSide) : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    // ------------------------------------------------------------------ sounds that match the disguise

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return switch (getDisguise()) {
            case COW -> SoundEvents.COW_AMBIENT;
            case SHEEP -> SoundEvents.SHEEP_AMBIENT;
            case PIG -> SoundEvents.PIG_AMBIENT;
            case CHICKEN -> SoundEvents.CHICKEN_AMBIENT;
            case ZOMBIE -> SoundEvents.ZOMBIE_AMBIENT;
            case WOLF -> SoundEvents.WOLF_AMBIENT;
            case DOG -> hasFlag(FLAG_ANGRY) ? SoundEvents.WOLF_GROWL
                    : this.random.nextInt(3) == 0 ? SoundEvents.WOLF_WHINE : SoundEvents.WOLF_PANT;
            case CRAWLER -> ModSounds.WHISPER.get();
            case PLAYER -> null; // players do not make idle noises
            default -> getDisguise().ambientSound();
        };
    }

    @Override
    public int getAmbientSoundInterval() {
        return switch (getDisguise()) {
            case PLAYER -> Integer.MAX_VALUE;
            case CRAWLER -> 160;
            case CHICKEN -> 100;
            default -> 120;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (getDisguise()) {
            case COW -> SoundEvents.COW_HURT;
            case SHEEP -> SoundEvents.SHEEP_HURT;
            case PIG -> SoundEvents.PIG_HURT;
            case CHICKEN -> SoundEvents.CHICKEN_HURT;
            case ZOMBIE -> SoundEvents.ZOMBIE_HURT;
            case WOLF, DOG -> SoundEvents.WOLF_HURT;
            case PLAYER -> SoundEvents.PLAYER_HURT;
            case CRAWLER -> ModSounds.HURT.get();
            default -> getDisguise().hurtSound() != null ? getDisguise().hurtSound() : SoundEvents.GENERIC_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SCREAM.get();
    }

    @Override
    public float getVoicePitch() {
        float base = super.getVoicePitch();
        return switch (getDisguise()) {
            case CRAWLER -> base * 0.6F;
            case PLAYER -> base;
            case BABY_VILLAGER -> base * 1.35F; // a child's voice (a real one is higher still)
            // Animals sound almost right. Almost.
            default -> base * 0.9F;
        };
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundEvent step = switch (getDisguise()) {
            case COW -> SoundEvents.COW_STEP;
            case SHEEP -> SoundEvents.SHEEP_STEP;
            case PIG -> SoundEvents.PIG_STEP;
            case CHICKEN -> SoundEvents.CHICKEN_STEP;
            case ZOMBIE -> SoundEvents.ZOMBIE_STEP;
            case WOLF, DOG -> SoundEvents.WOLF_STEP;
            default -> getDisguise().stepSound();
        };
        if (step != null) {
            this.playSound(step, 0.15F, 1.0F);
        } else {
            super.playStepSound(pos, state);
        }
    }

    // ------------------------------------------------------------------ lifecycle plumbing

    /** It never takes fall damage, so it happily drops down ledges a mob would normally walk around. */
    @Override
    public int getMaxFallDistance() {
        return 8;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void checkDespawn() {
        // The brain decides when it leaves.
    }

    /** Never written to disk: if the world closes mid-encounter, it is simply gone. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    /** Flopped or dancing it cannot be hurt, and a blast must not send the pancake (or the dancer) flying either. */
    @Override
    public boolean ignoreExplosion() {
        return isFlopped() || isDancing() || super.ignoreExplosion();
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Disguise", getDisguise().ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Disguise")) { // /summon passes no shape: keep the pale crawler, not ordinal 0 (a player)
            setDisguise(Disguise.byId(tag.getInt("Disguise")));
        }
    }

    /** Name shown in death messages: whoever it was pretending to be. */
    public void setDisguiseName(@Nullable String name) {
        this.setCustomName(name == null || name.isEmpty() ? null : Component.literal(name));
        this.setCustomNameVisible(false);
    }
}
