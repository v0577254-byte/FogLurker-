package com.foglurker.brain;

import com.foglurker.chat.MimicChat;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.learning.EntityBehaviorStats;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.network.FogPacket;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.ScarePacket;
import com.foglurker.registry.ModSounds;
import com.foglurker.voice.AudioFx;
import com.foglurker.voice.VoiceBridge;
import com.foglurker.voice.VoiceClone;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * The big one outside the lookout tower: it stares in, stands up when it is seen, and leaves. Part of {@link LurkerBrain} (moved out of it as it was): it uses the brain's own state through {@link #brain}.
 */
final class LurkerTowerScene {
    private final LurkerBrain brain;

    LurkerTowerScene(LurkerBrain brain) {
        this.brain = brain;
    }

    /** When it turned to stomp off, or -1 while it still stares. */
    int stompFrom = -1;

    private int gazedAt;

    @Nullable
    private Vec3 stompTo;

    boolean isStompingAway() {
        return stompFrom >= 0;
    }

    /** Standing up outside the tower, taller than the trees, staring in at you. Then it stomps off. */
    void towerGazer(ServerPlayer t, double dist) {
        brain.fog(t, LurkerBrain.QUIET);
        if (brain.phaseAge == 1) {
            if (brain.mob.roomToStand()) {
                brain.mob.setStanding(true);
            }
            brain.mob.playSound(SoundEvents.RAVAGER_STEP, 3.0F, 0.4F); // one heavy footfall, so you look
            brain.mob.playSound(ModSounds.WHISPER.get(), 1.5F, 0.45F);
        }
        if (stompFrom < 0) {
            brain.halt();
            brain.stare(t);
            if (brain.isLookedAtBy(t) && ++gazedAt == 1) {
                ModNetwork.send(t, new ScarePacket(10)); // your heart jumps: only you feel it
            }
            if (brain.phaseAge >= LurkerBrain.GAZE_MIN && gazedAt >= LurkerBrain.GAZE_SEEN || brain.phaseAge >= LurkerBrain.GAZE_MAX) {
                stompFrom = brain.age;
            }
            return;
        }
        if (stompTo == null) {
            Vec3 away = brain.mob.position().subtract(t.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
            stompTo = brain.mob.position().add(away.yRot((brain.random.nextFloat() - 0.5F) * 0.8F).scale(40));
        }
        // Upright, too tall for a path under the trees: it just strides straight off.
        brain.mob.getMoveControl().setWantedPosition(stompTo.x, brain.mob.getY(), stompTo.z, brain.speedFor(3.2));
        brain.mob.getLookControl().setLookAt(stompTo.x, brain.mob.getEyeY(), stompTo.z);
        int since = brain.age - stompFrom;
        Vec3 ahead = brain.mob.position().add(stompTo.subtract(brain.mob.position()).multiply(1, 0, 1).normalize().scale(1.5));
        BlockPos aheadPos = BlockPos.containing(ahead);
        if (brain.mob.isInLava() || brain.mob.isInWater() || brain.level().getFluidState(aheadPos).is(net.minecraft.tags.FluidTags.LAVA)
                || brain.level().getFluidState(aheadPos.below()).is(net.minecraft.tags.FluidTags.LAVA)) {
            brain.vanish(false); // never into lava or water: it is simply gone into the fog there
            return;
        }
        if (since % 11 == 0) {
            brain.mob.playSound(SoundEvents.RAVAGER_STEP, 3.0F, 0.4F + brain.random.nextFloat() * 0.1F);
            for (ServerPlayer p : brain.level().players()) {
                if (p.distanceTo(brain.mob) < 24) {
                    ModNetwork.send(p, new ScarePacket(4)); // the ground jolts under every step
                }
            }
        }
        if (since > LurkerBrain.STOMP_TICKS || since > 60 && !SpotFinder.canSee(t, brain.mob.getEyePosition())) {
            brain.vanish(false); // gone into the fog
        }
    }

    /**
     * Upright at its normal size, out in the open, staring at you. Looked at straight on (in first person only: the
     * client says which view it is in), or after 30 seconds, it drops onto all fours and comes for you with a scream;
     * the kind that never attacks is simply gone.
     */
    void upright(ServerPlayer t, double dist) {
        brain.fog(t, LurkerBrain.QUIET);
        brain.mob.setLying(false);
        if (!brain.mob.isUpright() && brain.mob.roomToStandUpright()) {
            brain.mob.setUpright(true);
        }
        brain.halt();
        brain.stare(t);
        if (brain.phaseAge == 1) {
            brain.mob.playSound(ModSounds.WHISPER.get(), 1.2F, 0.5F);
        }
        boolean seen = brain.phaseAge > 10 && brain.isLookedAtBy(t) && com.foglurker.world.CameraModes.firstPerson(t);
        if (seen || brain.phaseAge >= LurkerBrain.UPRIGHT_TICKS) {
            brain.mob.setUpright(false);
            if (brain.enc.willAttack() && brain.canAttack(t)) {
                brain.mob.playSound(ModSounds.SCREAM.get(), 2.0F, 0.7F);
                ModNetwork.send(t, new ScarePacket(seen ? 30 : 20));
                huntNow();
            } else {
                brain.vanish(false);
            }
            return;
        }
        if (dist > 96) {
            brain.vanish(false); // they are long gone
        }
    }

    /** Tests: link the two creatures of a scene. */
    void setPartner(@Nullable FogLurkerEntity other) {
        brain.kick.partner = other;
    }

    /** It speaks as itself, "FogLurker", to everyone close enough to hear. */
    void meetingSay(String text) {
        Component line = Component.literal("FogLurker: ").withStyle(ChatFormatting.DARK_RED)
                .append(Component.literal(text).withStyle(text.equals("RUN!")
                        ? new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.BOLD} : new ChatFormatting[]{ChatFormatting.GRAY}));
        for (ServerPlayer p : brain.level().players()) {
            if (p.distanceTo(brain.mob) < 32) {
                p.sendSystemMessage(line);
            }
        }
        brain.mob.playSound(ModSounds.WHISPER.get(), 1.2F, 0.7F);
    }

    /** Ticks between heartbeats the meeting's victim hears (0: their game decides from the fog, as usual). */
    int beatGap;

    /**
     * Your own heartbeat at the night meeting (and its chase), heard only by you: faster and louder the closer it is.
     * It replaces the usual fog heartbeat in your game (one heartbeat, not two), so it also follows its screenEffects option.
     */
    void meetingHeartbeat(ServerPlayer t, double dist) {
        int gap = brain.heartbeatGap(dist);
        if (beatGap == 0 || Math.abs(gap - beatGap) >= 2) {
            beatGap = gap;
            brain.sendFog(t);
        }
    }

    /** Until this age it cannot bite (a Deathwish wind-up after switching to someone new). */
    int windupUntil = -1;

    /** The target got away from an attack: it remembers, and is a little more likely to attack next time. */
    void noteEscape(@Nullable ServerPlayer t) {
        if (t != null) {
            com.foglurker.world.ModAdvancements.award(t, com.foglurker.world.ModAdvancements.STILL_BREATHING);
        }
        if (t == null || brain.escaped || !FogLurkerConfig.COMMON.escapeEscalation.get()) {
            return;
        }
        brain.escaped = true;
        PlayerBehaviorProfile p = brain.savedData().profile(t.getUUID());
        p.escapes = Math.min(p.escapes + 1, 10);
        brain.savedData().setDirty();
    }

    /**
     * The world is closing (save and quit, or the server stops) during this visit. For its target that is the
     * same as logging out: a hunt counts as getting away. Runs before the final save.
     */
    void onServerStopping() {
        if ((brain.phase == LurkerBrain.Phase.ATTACK || brain.phase == LurkerBrain.Phase.TRANSFORM || brain.meetingChase) && !brain.escaped
                && FogLurkerConfig.COMMON.escapeEscalation.get()) {
            brain.escaped = true;
            PlayerBehaviorProfile gone = brain.savedData().profile(brain.targetId());
            gone.escapes = Math.min(gone.escapes + 1, 10);
            brain.savedData().setDirty();
        }
    }

    /** Skips straight to hunting in its attacking form (used by tests). */
    void huntNow() {
        brain.mob.setDisguise(Disguise.CRAWLER);
        brain.mob.clearEquipment();
        brain.mob.setAggressive(true);
        brain.setPhase(LurkerBrain.Phase.ATTACK);
    }

    /** Distance that counts for "close enough to reveal": height does not help you if you only towered up. */
    double revealDistance(ServerPlayer t, double dist) {
        double dy = t.getY() - brain.mob.getY();
        if (dy > 2) {
            return Math.sqrt(Mth.square(t.getX() - brain.mob.getX()) + Mth.square(t.getZ() - brain.mob.getZ()));
        }
        return dist;
    }

    void flee(ServerPlayer t) {
        brain.fog(t, 0.4F);
        Vec3 away = brain.mob.position().subtract(t.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        double speed = brain.mob.getDisguise().isPassive() ? brain.speedFor(4.5) : brain.speedFor(8.0 * brain.difficulty().speedMultiplier());
        brain.goTo(brain.mob.position().add(away.scale(16)), speed);
        if (brain.phaseAge > 60 || (brain.phaseAge > 15 && !SpotFinder.canSee(t, brain.mob.getEyePosition()))) {
            brain.vanish(false);
        }
    }
}
