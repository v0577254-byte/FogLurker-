package com.foglurker.client;

import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Things that are only in your head: a Fog Lurker that exists on your client alone, placed at the
 * edge of your screen. The moment you turn to look straight at it, it is gone, without a sound.
 */
public final class Apparitions {
    private static final List<FogLurkerEntity> ACTIVE = new ArrayList<>();
    private static int nextId = -1_600_000;

    private Apparitions() {
    }

    public static int count() {
        return ACTIVE.size();
    }

    /** Where the first one stands, or null (used by the dev showcase). */
    public static Vec3 firstPos() {
        return ACTIVE.isEmpty() ? null : ACTIVE.get(0).position();
    }

    public static void clear() {
        ACTIVE.forEach(Apparitions::remove); // (taken out of the world too, not just forgotten)
        ACTIVE.clear();
        if (frozen != null) {
            remove(frozen);
            frozen = null;
        }
    }

    // =================================================================== the frozen figure (winter omen)

    /** A figure standing still in the falling snow, far off; gone when they come near or after its time. */
    private static FogLurkerEntity frozen;
    private static int frozenLeft;
    /** Gone when they come this close. */
    public static final double FROZEN_VANISH = 14;

    public static boolean frozenShowing() {
        return frozen != null;
    }

    /** @return true if it was placed (one at a time; the server picked a spot they can see). */
    public static boolean spawnFrozen(BlockPos at, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || frozen != null || !level.hasChunkAt(at)) {
            return false;
        }
        FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
        if (e == null) {
            return false;
        }
        int id = nextId--;
        e.setId(id);
        double x = at.getX() + 0.5;
        double z = at.getZ() + 0.5;
        float face = (float) (Mth.atan2(player.getZ() - z, player.getX() - x) * Mth.RAD_TO_DEG) - 90F;
        e.moveTo(x, at.getY(), z, face, 0F);
        e.setYHeadRot(face);
        e.setYBodyRot(face);
        e.yBodyRotO = face;
        e.yHeadRotO = face;
        e.setSilent(true);
        e.setUpright(true);
        e.snapUpright(); // (already risen: it does not move at all)
        e.clientFrozenAt = level.getGameTime();
        level.putNonPlayerEntity(id, e);
        frozen = e;
        frozenLeft = Math.max(20, Math.min(1200, ticks));
        return true;
    }

    private static void tickFrozen(LocalPlayer player, ClientLevel level) {
        if (frozen == null) {
            return;
        }
        if (--frozenLeft <= 0 || frozen.isRemoved() || frozen.level() != level
                || player.distanceToSqr(frozen) < FROZEN_VANISH * FROZEN_VANISH) {
            remove(frozen);
            frozen = null;
        }
    }

    private static void remove(FogLurkerEntity e) {
        if (e.level() instanceof ClientLevel level) {
            level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        }
    }

    /** @return true if a place for it was found */
    public static boolean spawn() {
        if (!Accessibility.hallucinations()) {
            return false; // hallucinations off on this client (or the warning is open)
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || ACTIVE.size() >= 2) {
            return false;
        }
        // It goes at 80-90% of the angle to the screen's edge (nearer the middle of the screen at a wide view).
        double halfH = halfWidthAngle(mc);
        // Prefer a spot you could actually see (behind a hill it never gets the "look and it is gone" moment),
        // but if the woods or hills hide every spot, any good spot beats showing nothing.
        double[] fallback = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            double side = (attempt % 2 == 0 ? 1 : -1) * halfH * (0.8 + player.getRandom().nextDouble() * 0.1);
            double yaw = Math.toRadians(player.getYRot()) + side;
            double dist = 9 + player.getRandom().nextDouble() * 9;
            double x = player.getX() - Math.sin(yaw) * dist;
            double z = player.getZ() + Math.cos(yaw) * dist;
            BlockPos ground = standable(level, BlockPos.containing(x, player.getY(), z));
            if (ground == null) {
                continue;
            }
            Vec3 chest = new Vec3(x, ground.getY() + 0.9, z);
            if (level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), chest,
                    net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player))
                    .getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                if (fallback == null) {
                    fallback = new double[]{x, ground.getY(), z};
                }
                continue;
            }
            return place(level, player, x, ground.getY(), z);
        }
        return fallback != null && place(level, player, fallback[0], fallback[1], fallback[2]);
    }

    private static boolean place(ClientLevel level, LocalPlayer player, double x, double y, double z) {
        FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
        if (e == null) {
            return false;
        }
        int id = nextId--;
        e.setId(id);
        float face = (float) (Mth.atan2(player.getZ() - z, player.getX() - x) * Mth.RAD_TO_DEG) - 90F;
        e.moveTo(x, y, z, face, 0F);
        e.setYHeadRot(face);
        e.setYBodyRot(face);
        e.yBodyRotO = face;
        e.yHeadRotO = face;
        e.setSilent(true);
        level.putNonPlayerEntity(id, e);
        ACTIVE.add(e);
        return true;
    }

    /** Half the horizontal field of view, in radians. */
    private static double halfWidthAngle(Minecraft mc) {
        double vfov = Math.toRadians(mc.options.fov().get());
        double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        return Math.atan(Math.tan(vfov / 2) * aspect);
    }

    private static BlockPos standable(ClientLevel level, BlockPos near) {
        for (int dy = 4; dy >= -5; dy--) {
            BlockPos p = near.above(dy);
            if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    && level.getFluidState(p).isEmpty()) {
                return p;
            }
        }
        return null;
    }

    public static void tick(Minecraft mc) {
        if (ACTIVE.isEmpty() && frozen == null) {
            return;
        }
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            clear();
            return;
        }
        tickFrozen(player, level);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1F);
        double lookCone = Math.cos(Math.min(Math.toRadians(20), 0.5 * halfWidthAngle(mc)));
        for (Iterator<FogLurkerEntity> it = ACTIVE.iterator(); it.hasNext(); ) {
            FogLurkerEntity e = it.next();
            Vec3 to = new Vec3(e.getX(), e.getY(0.5), e.getZ()).subtract(eye);
            double len = to.length();
            // "Looked at" = within ~20 degrees of the crosshair, but never wider than half the screen's half-width,
            // so at a narrow field of view it is not "looked at" the moment it appears at the edge.
            boolean lookedAt = len > 1e-3 && look.dot(to.scale(1 / len)) > lookCone;
            if (lookedAt || len < 5 || e.tickCount > 240 || e.isRemoved() || e.level() != level) {
                remove(e);
                it.remove();
            }
        }
    }
}
