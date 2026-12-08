package com.foglurker.brain;

import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.ScarePacket;
import com.foglurker.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The stray, the big one and the kick (Deathwish rarities): the one that follows you like a lost dog, the big one behind it, and the kick that sends the old one flying. Part of {@link LurkerBrain} (moved out of it as it was): it uses the brain's own state through {@link #brain}.
 */
final class LurkerKickScene {
    private final LurkerBrain brain;

    LurkerKickScene(LurkerBrain brain) {
        this.brain = brain;
    }

    /** The other creature in the scene: the stray's or the old one's big one, or the big one's old one. */
    @Nullable
    FogLurkerEntity partner;

    /** This night meeting ends with the big one kicking it away. */
    boolean kickScene;

    /** The ground has started rumbling (the big one was sent for). */
    private boolean rumbled;

    /** The old one was kicked: it flies, lands and is gone. */
    boolean kicked;

    private int kickedAt;

    /** The stray: when it was fed (or gave up waiting), or -1. */
    private int fedAt = -1;

    private int timesFed;

    private boolean hungryHinted;

    boolean strayRunsOff;

    private int strayFleeAt = -1;

    private int farTicks;

    /** Tests and /foglurker force meet-kick: this night meeting ends with the kick (if it attacks at all). */
    void forceKickScene(boolean on) {
        this.kickScene = on && brain.enc.mode() == LurkerBrain.Mode.NIGHT_MEETING && brain.enc.willAttack();
        brain.mob.setForm(kickScene ? FogLurkerEntity.FORM_OLD : FogLurkerEntity.FORM_BIG);
    }

    boolean isKickScene() {
        return kickScene;
    }

    boolean wasKicked() {
        return kicked;
    }

    int timesFed() {
        return timesFed;
    }

    @Nullable
    FogLurkerEntity partner() {
        return partner;
    }

    /** The stray: limps up to you like a hungry dog, lies down at your feet. Feed it, and then... */
    void stray(ServerPlayer t, double dist) {
        brain.fog(t, LurkerBrain.QUIET);
        if (strayRunsOff || partner != null) {
            strayFlees(t);
            return;
        }
        brain.stare(t);
        if (fedAt < 0) {
            if (dist > 3.2) {
                brain.mob.setLying(false);
                brain.goTo(t, brain.speedFor(dist > 10 ? 2.6 : 1.5)); // limping
            } else {
                brain.halt();
                brain.mob.setLying(true);
            }
            if (brain.phaseAge % 90 == 30) {
                brain.mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 0.9F, 0.55F);
            }
            if (!hungryHinted && dist < 7) {
                hungryHinted = true;
                t.displayClientMessage(Component.literal("It looks hungry.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            }
            if (brain.phaseAge > LurkerBrain.STRAY_WAIT) {
                fedAt = brain.age; // nobody fed it: the big one comes anyway
            }
            return;
        }
        brain.halt();
        brain.mob.setLying(true);
        if (brain.age - fedAt >= LurkerBrain.STRAY_CONTENT) {
            partner = LurkerDirector.spawnBigBehind(t, brain.mob);
            if (partner == null) {
                brain.vanish(false); // nowhere for it to appear: the stray just slinks off
                return;
            }
            brain.mob.setLying(false);
            brain.mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 1.4F, 1.3F); // a frightened whimper
            brain.mob.playSound(ModSounds.HURT.get(), 1.0F, 1.4F);
        }
    }

    /** Feeding the stray: it eats out of your hand. */
    boolean feed(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!brain.isMeat(stack) || strayRunsOff || partner != null || brain.phase != LurkerBrain.Phase.LURK
                || !player.getUUID().equals(brain.enc.targetId())) {
            return false; // (only the one it came to, and not once it is running off)
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        timesFed++;
        if (fedAt < 0) {
            fedAt = brain.age;
        }
        brain.halt();
        brain.mob.setLying(true);
        brain.mob.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.7F);
        brain.mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).pantSound().value(), 0.8F, 0.6F);
        brain.level().sendParticles(ParticleTypes.HEART, brain.mob.getX(), brain.mob.getY() + 0.9, brain.mob.getZ(), 4, 0.4, 0.2, 0.4, 0.0);
        brain.level().sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, stack.isEmpty()
                        ? new ItemStack(Items.BEEF) : stack.copyWithCount(1)),
                brain.mob.getX(), brain.mob.getY() + 0.6, brain.mob.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        return true;
    }

    /** It runs off in fear (from the big one, or from you after you hit it) and is gone. */
    private void strayFlees(ServerPlayer t) {
        if (strayFleeAt < 0) {
            strayFleeAt = brain.age;
        }
        brain.mob.setLying(false);
        Vec3 from = partner != null && !partner.isRemoved() ? partner.position() : t.position();
        Vec3 away = brain.mob.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        brain.goTo(brain.mob.position().add(away.scale(20)), brain.speedFor(9.0));
        if (brain.age % 12 == 0) {
            brain.mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 1.0F, 1.5F);
        }
        if (brain.age - strayFleeAt > 80 || brain.age - strayFleeAt > 25 && !SpotFinder.canSee(t, brain.mob.getEyePosition())) {
            brain.vanish(false);
        }
    }

    /** Where you stood when it came up behind you. */
    @Nullable
    private Vec3 stillFrom;

    /** When you turned to face it or moved (-1: not yet), and when it sank down smaller (-1: not yet). */
    private int noticedAt = -1;

    private int shrankAt = -1;

    /** How far you may get from it before it comes (5 blocks, or a little more if it turned up further away). */
    private double leash = LurkerBrain.FOLLOW_LEASH;

    boolean noticed() {
        return noticedAt >= 0;
    }

    boolean shrank() {
        return shrankAt >= 0;
    }

    /**
     * The big one, right behind you, standing up and perfectly still: it only turns its head to stare. Keep still and
     * do not look for 10 seconds and it leaves you alone. Turn round to face it, or move half a block, and it has
     * noticed you: it stares a few seconds, sinks down smaller, and then runs at you if you run (or get more than 5
     * blocks away), or after 15 seconds anyway. Hitting it sets it off at once (see onHurtBy).
     */
    void follower(ServerPlayer t, double dist) {
        brain.fog(t, 0.5F);
        brain.halt();
        brain.stare(t);
        if (brain.phaseAge == 1 || stillFrom == null) {
            stillFrom = t.position();
            leash = Math.max(LurkerBrain.FOLLOW_LEASH, dist + 0.75);
            if (brain.mob.roomToStand()) {
                brain.mob.setStanding(true); // you would turn around and it would be towering over you
            }
            brain.mob.playSound(ModSounds.WHISPER.get(), 1.6F, 0.45F);
            t.displayClientMessage(Component.literal("Dont move, Dont even look. Just stay still.")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            return;
        }
        boolean canHunt = brain.enc.willAttack() && brain.canAttack(t);
        if (noticedAt < 0) {
            // (Across the ground only: jumping on the spot, stepping up or bobbing in water is not walking away.)
            boolean moved = Math.hypot(t.getX() - stillFrom.x, t.getZ() - stillFrom.z) >= LurkerBrain.STILL_MOVE;
            if (moved || facesIt(t)) {
                noticedAt = brain.age; // it saw that
                brain.mob.playSound(ModSounds.WHISPER.get(), 1.4F, 0.4F);
                ModNetwork.send(t, new ScarePacket(10));
            } else if (brain.phaseAge >= LurkerBrain.STILL_TICKS) {
                brain.vanish(false); // you kept still: it leaves you alone
            }
            return;
        }
        if (shrankAt < 0) {
            if (brain.age - noticedAt >= LurkerBrain.NOTICE_STARE) {
                shrankAt = brain.age;
                brain.mob.setStanding(false); // it sinks down, smaller, onto all fours
                brain.mob.playSound(SoundEvents.RAVAGER_STEP, 1.5F, 0.4F);
            }
            return;
        }
        // Smaller now, still, staring. Run, or get more than 5 blocks away, and it comes; or after 15 seconds anyway.
        farTicks = Math.hypot(t.getX() - brain.mob.getX(), t.getZ() - brain.mob.getZ()) > leash ? farTicks + 1 : 0;
        if (t.isSprinting() || farTicks > 10 || brain.age - shrankAt >= LurkerBrain.CHARGE_TICKS) {
            if (canHunt) {
                bigChase(t);
            } else if (brain.age - shrankAt >= LurkerBrain.CHARGE_TICKS) {
                brain.vanish(false); // (Peaceful, Creative: it cannot come for them)
            }
        }
    }

    /** Has the player turned round to face it (roughly: within about 50 degrees, looking its way)? */
    private boolean facesIt(ServerPlayer t) {
        Vec3 to = brain.mob.position().subtract(t.position()).multiply(1, 0, 1);
        Vec3 look = t.getViewVector(1F).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4) {
            return true; // right on top of it
        }
        if (look.lengthSqr() < 1e-4) {
            return false; // looking straight down at your feet (or up at the sky) is not turning round
        }
        return look.normalize().dot(to.normalize()) > 0.65;
    }

    /** Night meeting with the kick: after "RUN!" it never comes. The ground rumbles, it looks to its right, confused. */
    boolean kickWait(ServerPlayer t) {
        int since = brain.phaseAge - LurkerBrain.MEETING_RUN;
        if (since < LurkerBrain.KICK_RUMBLE) {
            return true; // standing there after its "RUN!"
        }
        if (!rumbled) {
            rumbled = true;
            t.displayClientMessage(Component.literal("The ground is rumbling").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            ModNetwork.send(t, new ScarePacket(80));
            brain.mob.playSound(SoundEvents.WARDEN_DIG, 2.0F, 0.5F);
            Vec3 right = rightOf(t);
            for (double d : new double[]{18, 14, 22, 10}) {
                Vec3 at = brain.mob.position().add(right.scale(d));
                BlockPos g = SpotFinder.ground(brain.level(), Mth.floor(at.x), Mth.floor(at.z), brain.mob.getBlockY());
                if (g != null && Math.abs(g.getY() - brain.mob.getY()) <= 6 && SpotFinder.isDry(brain.level(), g)) {
                    partner = LurkerDirector.spawnPartner(t, brain.mob, LurkerBrain.Mode.KICKER, Vec3.atBottomCenterOf(g));
                    if (partner != null) {
                        break;
                    }
                }
            }
            if (partner == null) {
                kickScene = false; // nothing could come from there: the chase goes on as usual
                return false;
            }
        }
        if (partner == null || partner.isRemoved() || partner.brain() == null || partner.brain().isEnded()) {
            kickScene = false; // the big one never made it: the chase goes on as usual (with its heartbeat)
            partner = null;
            return false;
        }
        if (partner.brain() != null && partner.brain().phase() != LurkerBrain.Phase.LURK) {
            // The big one went for them already (they hit it) or was driven off: the old one slinks away. It was
            // never really chasing, so this is no escape and no 15 minutes of peace.
            brain.meetingChase = false;
            brain.vanish(false);
            return true;
        }
        // Confused: it stops, turns its head to its right, toward the rumbling.
        brain.halt();
        brain.fogs.level = 0F; // (the big one keeps the fog and your heartbeat now: two senders would fight over it)
        Vec3 look = partner.position();
        brain.mob.getLookControl().setLookAt(look.x, brain.mob.getEyeY(), look.z, 40F, 40F);
        if (since % 12 == 0) {
            brain.mob.playSound(SoundEvents.RAVAGER_STEP, 2.0F, 0.4F);
        }
        if (since % 20 == 6) {
            brain.mob.playSound(SoundEvents.WARDEN_DIG, 1.4F, 0.5F + brain.random.nextFloat() * 0.1F);
        }
        return true;
    }

    /** To the old one's right, as it faces you. */
    private Vec3 rightOf(ServerPlayer t) {
        Vec3 f = t.position().subtract(brain.mob.position()).multiply(1, 0, 1);
        f = f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, brain.mob.getYRot()) : f.normalize();
        return new Vec3(-f.z, 0, f.x);
    }

    /** When the big one's kick started (its phase age), or -1. */
    int kickStartedAt = -1;

    /**
     * The big one comes in upright, taller than the trees (on all fours only where there is no room), stomping, and
     * kicks the old one away: its leg draws back and swings through, and the old one goes flying. Then it comes for you.
     */
    void kicker(ServerPlayer t, double dist) {
        brain.fog(t, 0.6F);
        FogLurkerEntity old = partner;
        if (kickStartedAt >= 0) {
            kickSwing(t, old);
            return;
        }
        if (old == null || old.isRemoved() || !old.isAlive() || old.brain() == null || old.brain().isEnded()) {
            // The old one is gone without being kicked (driven off by a bell or a scare burst, or killed): the big
            // one goes too. (A kicked one comes for you from kick() below.)
            brain.vanish(false);
            return;
        }
        if (!brain.mob.isStanding() && brain.mob.roomToStand()) {
            brain.mob.setStanding(true);
        } else if (brain.mob.isStanding() && !brain.mob.roomToStand()) {
            brain.mob.setStanding(false); // (ducking under the branches)
        }
        double d = Math.sqrt(brain.mob.distanceToSqr(old.getX(), brain.mob.getY(), old.getZ()));
        if (brain.phaseAge % (brain.mob.isStanding() ? 9 : 7) == 0) {
            brain.mob.playSound(SoundEvents.RAVAGER_STEP, brain.mob.isStanding() ? 3.0F : 2.0F, 0.45F);
            if (brain.mob.isStanding()) {
                for (ServerPlayer p : brain.level().players()) {
                    if (p.distanceTo(brain.mob) < 24) {
                        ModNetwork.send(p, new ScarePacket(4)); // the ground jolts under every step
                    }
                }
            }
        }
        if (d >= 4.0 && brain.phaseAge > 200 || brain.phaseAge > 300 && d >= LurkerBrain.KICK_REACH + 1.0) {
            // Stuck (a river, a cliff): no kick from across the field. The old one's chase goes on as usual.
            if (old.brain() != null) {
                old.brain().cancelKick();
            }
            brain.vanish(false);
            return;
        }
        // Close enough (and, upright, risen to its full height): it kicks.
        if (d < LurkerBrain.KICK_REACH && (!brain.mob.isStanding() || brain.phaseAge >= 22) || brain.phaseAge > 200 && d < LurkerBrain.KICK_REACH + 1.0) {
            brain.halt();
            float yaw = (float) (Mth.atan2(old.getZ() - brain.mob.getZ(), old.getX() - brain.mob.getX()) * Mth.RAD_TO_DEG) - 90F;
            brain.mob.setYRot(yaw);
            brain.mob.setYBodyRot(yaw);
            brain.mob.setYHeadRot(yaw);
            brain.mob.startKick();
            brain.mob.playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F);
            kickStartedAt = brain.phaseAge;
            return;
        }
        brain.mob.getLookControl().setLookAt(old, 30F, 30F);
        if (brain.mob.isStanding()) {
            // Upright, too tall for a path under the trees: it strides straight at it.
            brain.mob.getMoveControl().setWantedPosition(old.getX(), old.getY(), old.getZ(), brain.speedFor(9.0));
        } else {
            brain.goTo(old, brain.speedFor(11.0));
        }
    }

    /** The kick itself: the leg swings, the foot connects, and when the leg is back down it comes for you. */
    private void kickSwing(ServerPlayer t, @Nullable FogLurkerEntity old) {
        int since = brain.phaseAge - kickStartedAt;
        brain.halt();
        if (since == FogLurkerEntity.KICK_HIT && old != null && !old.isRemoved() && old.isAlive()
                && Math.sqrt(brain.mob.distanceToSqr(old.getX(), brain.mob.getY(), old.getZ())) <= LurkerBrain.KICK_REACH + 1.0) { // (its foot must reach it)
            kick(old);
        }
        if (since < FogLurkerEntity.KICK_TICKS) {
            return;
        }
        if (old != null && !old.isRemoved() && old.brain() != null && !old.brain().wasKicked()) {
            old.brain().cancelKick(); // (it was gone from under its foot: the old one's chase goes on as usual)
            brain.vanish(false);
            return;
        }
        if (brain.enc.willAttack() && brain.canAttack(t)) {
            bigChase(t);
        } else {
            brain.vanish(false);
        }
    }

    private void kick(FogLurkerEntity old) {
        Vec3 push = old.position().subtract(brain.mob.position()).multiply(1, 0, 1);
        push = push.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, brain.mob.getYRot()) : push.normalize();
        brain.mob.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.5F);
        brain.mob.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 2.0F, 0.5F);
        brain.level().sendParticles(ParticleTypes.SWEEP_ATTACK, old.getX(), old.getY() + 0.5, old.getZ(), 1, 0, 0, 0, 0);
        for (ServerPlayer p : brain.level().players()) {
            if (p.distanceTo(brain.mob) < 24) {
                ModNetwork.send(p, new ScarePacket(6)); // the thud of it
            }
        }
        if (old.brain() != null) {
            // Punted: high and far (about 12 blocks), tumbling head over heels.
            old.brain().onKicked(push.scale(1.25).add(0, 0.95, 0));
            old.startTumble();
        } else {
            old.discard();
        }
    }

    /** Kicked by the big one: it goes flying with a yelp, then digs itself into the ground and is gone. */
    void onKicked(Vec3 push) {
        if (brain.ended) {
            return;
        }
        kicked = true;
        kickedAt = brain.age;
        brain.meetingChase = false; // nobody outran it: the big one has the chase now
        brain.fogs.level = 0F; // the big one's fog and heartbeat from here on
        brain.tower.beatGap = 0;
        brain.halt();
        brain.mob.setLying(false);
        brain.mob.setDeltaMovement(push);
        brain.mob.hurtMarked = true;
        brain.mob.needsSync = true;
        brain.mob.playSound(ModSounds.HURT.get(), 2.0F, 0.8F);
        brain.level().sendParticles(ParticleTypes.CRIT, brain.mob.getX(), brain.mob.getY() + 0.6, brain.mob.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
    }

    void kickedAway(ServerPlayer t) {
        brain.halt();
        if (brain.age - kickedAt > 50 || brain.age - kickedAt > 10 && brain.mob.onGround()) {
            brain.vanish(false);
        }
    }

    /** The night meeting goes on without the kick (the big one could not get to it). */
    void cancelKick() {
        kickScene = false;
        partner = null;
    }

    /** At the meeting, after "RUN!", standing confused while the big one is on its way. */
    boolean waitingForTheKick() {
        return kickScene && partner != null && !partner.isRemoved() && brain.phase == LurkerBrain.Phase.GREET;
    }

    /** The big one comes for you: "RUN, FAST!!" (a moment to get going before it can bite). */
    void bigChase(ServerPlayer t) {
        if (LurkerDirector.leftAloneTicks(t) > 0) {
            brain.vanish(false); // they earned their peace (a scare burst, or they got away): it leaves them be
            return;
        }
        brain.mob.setStanding(false);
        brain.huntNow();
        brain.meetingChase = true; // getting away from it earns the same 15 minutes of peace as the night meeting
        brain.attackCooldown = 30;
        t.displayClientMessage(Component.literal("RUN, FAST!!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        brain.mob.playSound(ModSounds.SCREAM.get(), 2.5F, 0.45F);
        ModNetwork.send(t, new ScarePacket(50));
    }
}
