package com.foglurker.brain;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The pillager patrol: one of them is the Fog Lurker, the others are its puppets. They walk and fight like any patrol,
 * but they are not real: when it sheds its skin (or leaves, or dies) they fall apart into fog, and killing one gives
 * nothing (no loot, no experience, no Bad Omen: there is never a captain among them).
 */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID)
public final class Puppets {
    /** Every puppet carries this tag, and one naming the creature it belongs to. */
    public static final String TAG = "foglurker_puppet";
    private static final String OWNER = "foglurker_puppet_of_";
    /** How often orphaned puppets (whose creature is gone, e.g. after a restart) are cleared away. */
    private static final int SWEEP_TICKS = 200;

    private Puppets() {
    }

    /** A patrol of 2 to 4 puppet pillagers round the creature, heading the way a patrol would. */
    public static int spawnPatrol(ServerLevel level, FogLurkerEntity lurker, ServerPlayer target, RandomSource r) {
        int wanted = 2 + r.nextInt(3);
        int made = 0;
        for (int tries = 0; tries < wanted * 6 && made < wanted; tries++) {
            double angle = r.nextDouble() * Math.PI * 2;
            double d = 2.0 + r.nextDouble() * 2.5;
            int x = (int) Math.floor(lurker.getX() + Math.cos(angle) * d);
            int z = (int) Math.floor(lurker.getZ() + Math.sin(angle) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }
            BlockPos at = ground(level, x, lurker.getBlockY(), z);
            if (at == null || !SpotFinder.isDry(level, at)) {
                continue; // (not up a cliff, down a hole, or in the water)
            }
            Pillager puppet = EntityType.PILLAGER.create(level);
            if (puppet == null) {
                return made;
            }
            puppet.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, lurker.getYRot(), 0F);
            if (!level.noCollision(puppet)) {
                continue;
            }
            puppet.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.PATROL, null, null); // (its crossbow)
            puppet.setPatrolLeader(false);
            puppet.setPatrolTarget(target.blockPosition()); // (and so it is patrolling, towards them)
            puppet.setDropChance(EquipmentSlot.MAINHAND, 0F);
            puppet.addTag(TAG);
            puppet.addTag(OWNER + lurker.getUUID());
            level.addFreshEntity(puppet);
            made++;
        }
        return made;
    }

    /** Somewhere to stand within 3 blocks up or down of {@code y} (under trees and overhangs too), or null. */
    private static BlockPos ground(ServerLevel level, int x, int y, int z) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos feet = new BlockPos(x, y + dy, z);
            if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                    && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
                return feet;
            }
        }
        return null;
    }

    public static boolean isPuppet(Entity e) {
        return e.getTags().contains(TAG);
    }

    /** It shed its skin (or left): its puppets fall apart into fog. */
    public static int dismiss(ServerLevel level, FogLurkerEntity lurker) {
        String owner = OWNER + lurker.getUUID();
        List<Entity> mine = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e.getTags().contains(owner)) {
                mine.add(e);
            }
        }
        mine.forEach(e -> fallApart(level, e));
        return mine.size();
    }

    private static void fallApart(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 18,
                0.3, e.getBbHeight() * 0.4, 0.3, 0.02);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 0.8F, 0.6F);
        e.discard();
    }

    /** Every few seconds: puppets whose creature is gone (a restart, an unloaded chunk) fall apart too. */
    public static void sweep(ServerLevel level, long tick) {
        if (tick % SWEEP_TICKS != 0) {
            return;
        }
        Set<String> alive = new HashSet<>();
        for (FogLurkerEntity l : LurkerDirector.active()) {
            if (!l.isRemoved() && l.brain() != null && !l.brain().isEnded()) {
                alive.add(OWNER + l.getUUID());
            }
        }
        List<Entity> orphans = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (isPuppet(e) && e.getTags().stream().noneMatch(alive::contains)) {
                orphans.add(e);
            }
        }
        orphans.forEach(e -> fallApart(level, e));
    }

    /** A puppet killed: no body, no loot, no experience. It just comes apart. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (isPuppet(event.getEntity()) && event.getEntity().level() instanceof ServerLevel level) {
            event.setCanceled(true);
            fallApart(level, event.getEntity());
        }
    }

    /** For the game tests: the puppets that belong to this creature. */
    public static List<UUID> of(ServerLevel level, FogLurkerEntity lurker) {
        String owner = OWNER + lurker.getUUID();
        List<UUID> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e.getTags().contains(owner)) {
                out.add(e.getUUID());
            }
        }
        return out;
    }
}
