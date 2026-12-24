package com.foglurker.brain;

import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModDamageTypes;
import com.foglurker.registry.ModSounds;
import com.foglurker.world.KnockedOff;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * You pillared up and broke the blocks out from under you, so there is no tower for it to climb. Part of
 * {@link LurkerBrain} (it uses the brain's own state through {@link #brain}).
 *
 * <ul>
 *   <li>A gap of up to {@link #MAX_GAP_TO_LEAP} blocks: it climbs what is left below (or stands on the ground under
 *   it), leaps the gap onto the part you stand on and climbs on up toward you, however high you keep towering.</li>
 *   <li>A bigger gap, or nothing at all below you: it backs off a few blocks, then knocks you off. The big one rises
 *   to its full height and swipes you off the top; otherwise it leaps up at you. The blow does {@link #knockHearts}
 *   and the fall does nothing (it is the blow that hurts). On Deathwish it then pins you where you land and mauls
 *   you for 10 seconds.</li>
 * </ul>
 */
public final class LurkerTowerKnock {
    /** A gap this tall or less it leaps; more than that and it knocks you down instead. */
    public static final int MAX_GAP_TO_LEAP = 3;
    /** How high above its feet the big one's swipe reaches, risen to its full height. */
    static final double STAND_REACH = 11.5;
    static final int MAUL_TICKS = 20 * 10;
    /** One bite every 2 s while it mauls you, a heart each: 5 hearts over the 10 s. */
    static final int MAUL_BITE_EVERY = 40;
    static final float MAUL_BITE_DAMAGE = 2F;

    public enum Kind { NONE, GAP, CUT_OFF }

    /**
     * What is under the block you stand on: your tower all the way down ({@code NONE}), a gap you broke out of it
     * ({@code GAP}: {@code upperBottom} is the lowest block of the part you stand on), or a gap too big to leap
     * ({@code CUT_OFF}).
     */
    public record Perch(Kind kind, int gap, int upperBottom) {
    }

    private final LurkerBrain brain;
    private int nextLook;
    /** -1: nothing going on; 0 backing off; 1 rising or springing; 2 the swipe; 3 after it. */
    private int step = -1;
    private int stepAge;
    private boolean standing;
    @Nullable
    private Vec3 backTo;
    @Nullable
    private Vec3 column;
    /** Whom the knock (and the maul after it) is for: it never lands on a victim it switched to meanwhile. */
    @Nullable
    private UUID victim;
    @Nullable
    private UUID knocked;
    private int knockedAt;
    private int maulLeft;
    private boolean maulStarted;

    LurkerTowerKnock(LurkerBrain brain) {
        this.brain = brain;
    }

    /** The blow that knocks you off, in hearts: 1 / 2 / 3.5 / 4.5 / 6 from Very Easy to Deathwish. */
    public static float knockHearts(LurkerDifficulty d) {
        return switch (d) {
            case VERY_EASY -> 1F;
            case EASY -> 2F;
            case MEDIUM -> 3.5F;
            case HARD -> 4.5F;
            case DEATHWISH -> 6F;
        };
    }

    public static Perch perch(Level level, BlockPos support) {
        if (!solid(level, support)) {
            return new Perch(Kind.NONE, 0, support.getY());
        }
        int y = support.getY();
        int floor = level.getMinBuildHeight();
        while (y - 1 >= floor && solid(level, new BlockPos(support.getX(), y - 1, support.getZ()))) {
            y--;
            if (support.getY() - y > 64) {
                return new Perch(Kind.NONE, 0, y); // (standing on a cliff or a hill, not a tower)
            }
        }
        int upperBottom = y;
        int gap = 0;
        while (y - 1 >= floor && !solid(level, new BlockPos(support.getX(), y - 1, support.getZ())) && gap <= 64) {
            y--;
            gap++;
        }
        if (gap == 0) {
            return new Perch(Kind.NONE, 0, upperBottom);
        }
        return new Perch(gap <= MAX_GAP_TO_LEAP && y - 1 >= floor ? Kind.GAP : Kind.CUT_OFF, gap, upperBottom);
    }

    /** A pillar, not a wall, a ledge or the ground: nothing solid beside the block you stand on. */
    static boolean narrow(Level level, BlockPos support) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (solid(level, support.relative(d))) {
                return false;
            }
        }
        return true;
    }

    private static boolean solid(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /**
     * You got away from it mid-maul (into a ward or the water, where it cannot follow): the maul is over, its body lets
     * go of you, and it does not pick up again the moment you step back out.
     */
    void breakOffMaul() {
        if (maulLeft > 0) {
            maulLeft = 0;
            maulStarted = false;
            brain.mob.setAct(FogLurkerEntity.ACT_NONE);
        }
    }

    /** While it mauls you its ordinary bite waits (the maul is the bite). */
    boolean isMauling() {
        return maulLeft > 0 && maulStarted;
    }

    /** Each tick of the attack: true while this has the creature (then it does not walk at you or dig). */
    boolean tick(ServerPlayer t) {
        FogLurkerEntity mob = brain.mob;
        checkLanded(t);
        if (maulLeft > 0) {
            return maul(t);
        }
        if (step >= 0) {
            return knockStep(t);
        }
        if (brain.age < nextLook || !mob.isAttackForm() || mob.isLeaping() || !t.onGround() || t.isCreative() || t.isSpectator()
                || t.getY() - mob.getY() < 3 || Wards.isWarded(t)) {
            return false;
        }
        nextLook = brain.age + 10;
        double dx = t.getX() - mob.getX();
        double dz = t.getZ() - mob.getZ();
        if (dx * dx + dz * dz > 14 * 14) {
            return false;
        }
        BlockPos support = BlockPos.containing(t.getX(), t.getY() - 0.2, t.getZ());
        Perch p = perch(brain.level(), support);
        if (p.kind() == Kind.GAP) {
            // From the ground under it: it steps out beside the part you are on, springs up its side as high as it
            // can toward you, grabs on and climbs on up.
            double grabY = Math.max(p.upperBottom() + 0.2,
                    Math.min(t.getY() - 1.4, mob.getY() + FogLurkerEntity.LEAP_HEIGHT - 0.5));
            if (brain.leapUpPillar(support, grabY)) {
                nextLook = brain.age; // (it keeps at it each tick: stepping out, then the leap)
                return true;
            }
            // From the top of what is left of the tower below (no ground beside it to step out onto): up beside the
            // part you are on, onto it, and up it.
            double up = p.upperBottom() - mob.getY();
            Vec3 c = new Vec3(support.getX() + 0.5, p.upperBottom(), support.getZ() + 0.5);
            Vec3 away = new Vec3(mob.getX() - c.x, 0, mob.getZ() - c.z);
            double h = away.length();
            if (mob.onGround() && h <= 3.0 && up > 0 && up <= FogLurkerEntity.LEAP_HEIGHT - 0.5) {
                Vec3 dir = h < 0.2 ? new Vec3(1, 0, 0) : away.scale(1 / h);
                if (mob.leapAt(c.add(dir.scale(0.85)).add(0, 0.2, 0), true)) {
                    nextLook = brain.age + 40;
                    return true;
                }
            }
            return false; // (until then it climbs what is left of the tower below, as ever)
        }
        if (p.kind() == Kind.NONE && narrow(brain.level(), support)) {
            // Your tower, whole: it springs up its side as high as it can toward you, grabs on and climbs the rest.
            double grabY = Math.min(t.getY() - 1.4, mob.getY() + FogLurkerEntity.LEAP_HEIGHT - 0.5);
            if (brain.leapUpPillar(support, grabY)) {
                nextLook = brain.age;
                return true;
            }
            return false; // (it climbs it, as ever)
        }
        if (p.kind() != Kind.CUT_OFF) {
            return false;
        }
        double above = t.getY() - mob.getY();
        boolean stand = mob.isBig() && above <= STAND_REACH;
        if (!stand && above > FogLurkerEntity.LEAP_HEIGHT + 2.0) {
            return false; // out of its reach altogether: it waits below, as before
        }
        // It backs off a few blocks first, so it has room, and so you see it coming.
        column = new Vec3(support.getX() + 0.5, mob.getY(), support.getZ() + 0.5);
        Vec3 away = new Vec3(mob.getX() - column.x, 0, mob.getZ() - column.z);
        away = away.lengthSqr() < 0.04 ? new Vec3(1, 0, 0) : away.normalize();
        backTo = column.add(away.scale(stand ? 4.5 : 3.0));
        standing = stand;
        victim = t.getUUID();
        setStep(0);
        mob.playSound(ModSounds.ALERT.get(), 2.0F, 0.5F);
        return true;
    }

    private void setStep(int s) {
        step = s;
        stepAge = 0;
    }

    private boolean knockStep(ServerPlayer t) {
        FogLurkerEntity mob = brain.mob;
        stepAge++;
        brain.stare(t);
        Vec3 col = column;
        if (col == null || !t.isAlive() || stepAge > 160 || !t.getUUID().equals(victim)) {
            stop();
            return false;
        }
        switch (step) {
            case 0 -> { // backing off
                if (backTo != null && mob.position().distanceToSqr(backTo) > 1.0 && stepAge < 40) {
                    brain.goTo(backTo, 1.0);
                } else {
                    brain.halt();
                    if (standing && !mob.roomToStand()) {
                        standing = false; // (no room to rise: it leaps instead)
                    }
                    if (!standing && t.getY() - mob.getY() > FogLurkerEntity.LEAP_HEIGHT + 2.0) {
                        stop();
                        return false;
                    }
                    setStep(1);
                }
            }
            case 1 -> { // rising to its full height, or springing up beside the tower
                brain.halt();
                if (standing) {
                    if (stepAge == 1) {
                        mob.setStanding(true);
                        mob.playSound(ModSounds.STAND_CREAK.get(), 2.0F, 0.6F);
                    }
                    if (stepAge >= 24) {
                        setStep(2);
                    }
                } else {
                    Vec3 side = new Vec3(mob.getX() - col.x, 0, mob.getZ() - col.z);
                    side = side.lengthSqr() < 0.04 ? new Vec3(1, 0, 0) : side.normalize();
                    Vec3 to = new Vec3(col.x, Math.max(mob.getY() + 1.0, t.getY() - 1.5), col.z).add(side.scale(0.9));
                    if (mob.leapAt(to, true)) {
                        setStep(2);
                    } else if (stepAge > 20) {
                        stop();
                        return false;
                    }
                }
            }
            case 2 -> { // the swipe
                if (standing || mob.distanceToSqr(t) < 3.0 * 3.0) {
                    if (Wards.isWarded(t)) {
                        stop(); // (they lit a ward up there meanwhile: it cannot touch anyone standing in one)
                        return false;
                    }
                    mob.startKnock();
                    knock(t);
                    setStep(3);
                } else if (stepAge > 40) {
                    stop(); // (missed: it climbs on from where it is)
                    return false;
                }
            }
            default -> { // after it
                brain.halt();
                if (stepAge >= 20) {
                    stop();
                    nextLook = brain.age + 20 * 10;
                    if (brain.difficulty() == LurkerDifficulty.DEATHWISH && knocked != null && knocked.equals(t.getUUID())) {
                        maulLeft = MAUL_TICKS; // (it starts when you are down)
                        maulStarted = false;
                    }
                }
            }
        }
        return true;
    }

    private void stop() {
        if (standing) {
            brain.mob.setStanding(false);
        }
        standing = false;
        step = -1;
        backTo = null;
    }

    /** The blow: the hearts for the mode, off the tower and away from it, and no fall damage when you land. */
    private void knock(ServerPlayer t) {
        FogLurkerEntity mob = brain.mob;
        float damage = knockHearts(brain.difficulty()) * 2F;
        t.invulnerableTime = 0;
        t.hurt(ModDamageTypes.source(mob, ModDamageTypes.LURKER), damage);
        KnockedOff.mark(t, 20 * 15);
        Vec3 away = new Vec3(t.getX() - mob.getX(), 0, t.getZ() - mob.getZ());
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        t.setDeltaMovement(away.x * 0.9, 0.35, away.z * 0.9);
        t.hurtMarked = true; // (sends the push to the player's game)
        mob.playSound(ModSounds.ATTACK.get(), 2.0F, 0.6F);
        t.displayClientMessage(Component.literal("It knocked you off your tower.").withStyle(ChatFormatting.DARK_RED), true);
        knocked = t.getUUID();
        knockedAt = brain.age;
    }

    /** Down on the ground again: the next fall hurts as usual. */
    private void checkLanded(ServerPlayer t) {
        if (knocked != null && knocked.equals(t.getUUID()) && brain.age - knockedAt > 5 && (t.onGround() || t.isInWater())) {
            KnockedOff.clear(t);
            knocked = null;
        }
    }

    /** Deathwish: it pins you where you landed and mauls you for 10 seconds. */
    private boolean maul(ServerPlayer t) {
        FogLurkerEntity mob = brain.mob;
        if (!t.isAlive() || t.isCreative() || t.isSpectator() || !t.getUUID().equals(victim)) {
            maulLeft = 0;
            mob.setAct(FogLurkerEntity.ACT_NONE);
            return false;
        }
        if (!maulStarted) {
            if (!t.onGround() && !t.isInWater() && brain.age - knockedAt < 20 * 15) {
                brain.stare(t);
                return false; // (still falling: it goes after you as ever)
            }
            maulStarted = true;
        }
        maulLeft--;
        brain.stare(t);
        if (mob.distanceToSqr(t) > 2.6 * 2.6) {
            mob.setAct(FogLurkerEntity.ACT_NONE);
            brain.goTo(t, 1.4);
            return true;
        }
        brain.halt();
        mob.setAct(maulLeft > 0 ? FogLurkerEntity.ACT_MAUL : FogLurkerEntity.ACT_NONE); // (on top of you)
        // Pinned under it: no running, no jumping, for as long as it is on you.
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
                30, 4, false, false, true), mob);
        if (com.foglurker.registry.ModEffects.MAULED.isPresent()) {
            t.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.foglurker.registry.ModEffects.MAULED.get(),
                    30, 0, false, false, true), mob);
        }
        if (maulLeft % MAUL_BITE_EVERY == 0 && !Wards.isWarded(t)) { // (checked fresh, as for its ordinary bite)
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            t.invulnerableTime = 0;
            t.hurt(ModDamageTypes.source(mob, ModDamageTypes.LURKER), MAUL_BITE_DAMAGE);
            mob.playSound(ModSounds.ATTACK.get(), 1.5F, 0.7F + mob.getRandom().nextFloat() * 0.2F);
        }
        if (maulLeft == 0) {
            maulStarted = false;
        }
        return true;
    }
}
