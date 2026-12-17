package com.foglurker.client;

import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.network.OmenPacket;
import com.foglurker.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Hallucinations, drawn on this game only (the server only says what and where: see brain/Visions). Nothing here is
 * in the world: the figures and animals are client-side copies nobody else has, the building is drawn block by block
 * without placing anything, the footsteps and the second shadow are only sound and paint. Off with the
 * hallucinations setting; nothing starts while the warning is open.
 */
public final class Hallucinations {
    private Hallucinations() {
    }

    /** A UUID no player has: a copy "of" it wears the shadow skin (see MimicDummyPlayer). */
    public static final UUID SHADOW_ID = new UUID(0x466f674c75726b65L, 0x72536861646f7721L);

    /** A figure or animal standing about on this game only. */
    private static final class Figure {
        final Entity e;
        final byte kind;
        int left;
        int lookedAt;
        boolean seen;
        int unseen;

        Figure(Entity e, byte kind, int left) {
            this.e = e;
            this.kind = kind;
            this.left = left;
        }
    }

    private static final List<Figure> FIGURES = new ArrayList<>();
    private static int nextId = -1_700_000;

    /** The level they were shown in: on any change of level (a portal, another world) all of them go. */
    private static ClientLevel shownIn;

    // footsteps
    private static int stepsLeft;
    private static double nextStepAt = -1;

    // the building
    private record Part(int x, int y, int z, BlockState state) {
    }

    private static List<Part> building = List.of();
    private static BlockPos buildingAt;
    private static ClientLevel buildingLevel;
    private static int buildingLeft;
    private static boolean buildingSeen;
    private static int buildingUnseen;

    // the second shadow
    private static int shadowLeft;
    private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
    private static final ResourceLocation SHADOW_TEX = new ResourceLocation("textures/misc/shadow.png");

    public static boolean handles(byte kind) {
        return kind >= OmenPacket.SHADOW && kind <= OmenPacket.FRIEND;
    }

    public static void handle(byte kind, int ticks, long[] p) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (!Accessibility.hallucinations() || player == null || level == null) {
            return;
        }
        int t = Mth.clamp(ticks, 1, 2400);
        switch (kind) {
            case OmenPacket.SHADOW -> {
                if (p.length >= 1) {
                    figure(level, player, BlockPos.of(p[0]), kind, t, SHADOW_ID, "Shadow");
                }
            }
            case OmenPacket.FRIEND -> {
                if (p.length >= 5) {
                    String name = OmenPacket.unpackName(p[3], p[4]);
                    if (!name.isEmpty()) {
                        figure(level, player, BlockPos.of(p[0]), kind, t, new UUID(p[1], p[2]), name);
                    }
                }
            }
            case OmenPacket.GLIMPSE -> {
                if (p.length >= 1) {
                    // A blink of its true form; with reducedGlitch it stays a moment longer instead of blinking.
                    figure(level, player, BlockPos.of(p[0]), kind, Accessibility.reducedGlitch() ? 40 : Math.max(4, Math.min(12, t)), null, "");
                }
            }
            case OmenPacket.ANIMAL -> {
                if (p.length >= 2) {
                    animal(level, player, BlockPos.of(p[0]), (int) p[1], t);
                }
            }
            case OmenPacket.STEPS -> {
                stepsLeft = t;
                nextStepAt = -1;
            }
            case OmenPacket.STRUCTURE -> {
                if (p.length >= 3) {
                    building = parts((int) p[1], Direction.from2DDataValue((int) p[2]));
                    buildingAt = BlockPos.of(p[0]);
                    buildingLevel = level;
                    buildingLeft = t;
                    buildingSeen = false;
                    buildingUnseen = 0;
                }
            }
            case OmenPacket.SECOND_SHADOW -> {
                shadowLeft = t;
                TRAIL.clear();
            }
            default -> {
            }
        }
    }

    private static void figure(ClientLevel level, LocalPlayer player, BlockPos at, byte kind, int ticks, UUID mimic, String name) {
        if (FIGURES.size() >= 3 || !level.hasChunkAt(at)) {
            return;
        }
        FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
        if (e == null) {
            return;
        }
        e.setId(nextId--);
        face(e, player, at);
        e.setSilent(true);
        if (mimic != null) {
            e.setDisguise(Disguise.PLAYER);
            e.setMimic(mimic, name);
        }
        level.putNonPlayerEntity(e.getId(), e);
        FIGURES.add(new Figure(e, kind, ticks));
    }

    private static void animal(ClientLevel level, LocalPlayer player, BlockPos at, int which, int ticks) {
        if (FIGURES.size() >= 3 || !level.hasChunkAt(at)) {
            return;
        }
        EntityType<?> type = switch (Math.floorMod(which, 4)) {
            case 1 -> EntityType.SHEEP;
            case 2 -> EntityType.PIG;
            case 3 -> EntityType.CHICKEN;
            default -> EntityType.COW;
        };
        Entity e = type.create(level);
        if (e == null) {
            return;
        }
        e.setId(nextId--);
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getRandom().nextFloat() * 360F, 0F);
        e.setYHeadRot(e.getYRot());
        e.setSilent(true);
        level.putNonPlayerEntity(e.getId(), e);
        FIGURES.add(new Figure(e, OmenPacket.ANIMAL, ticks));
    }

    private static void face(Entity e, LocalPlayer player, BlockPos at) {
        double x = at.getX() + 0.5;
        double z = at.getZ() + 0.5;
        float yaw = (float) (Mth.atan2(player.getZ() - z, player.getX() - x) * Mth.RAD_TO_DEG) - 90F;
        e.moveTo(x, at.getY(), z, yaw, 0F);
        e.setYHeadRot(yaw);
        if (e instanceof FogLurkerEntity l) {
            l.setYBodyRot(yaw);
            l.yBodyRotO = yaw;
            l.yHeadRotO = yaw;
        }
    }

    /** True if {@code at} is within the middle of the screen (about 30 degrees of where they look). */
    private static boolean inView(LocalPlayer player, Vec3 at) {
        Vec3 to = at.subtract(player.getEyePosition());
        double len = to.length();
        return len > 1e-3 && player.getViewVector(1F).dot(to.scale(1 / len)) > Math.cos(Math.toRadians(30));
    }

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || !Accessibility.hallucinations()) {
            clear(); // (turned off, or the warning opened: whatever was showing goes at once)
            return;
        }
        if (level != shownIn) {
            clear();
            shownIn = level;
        }
        tickFigures(player, level);
        tickSteps(player, level);
        tickBuilding(player, level);
        if (shadowLeft > 0) {
            shadowLeft--;
            TRAIL.addLast(player.position());
            while (TRAIL.size() > 30) { // a second and a half behind
                TRAIL.removeFirst();
            }
        } else if (!TRAIL.isEmpty()) {
            TRAIL.clear();
        }
    }

    private static void tickFigures(LocalPlayer player, ClientLevel level) {
        for (Iterator<Figure> it = FIGURES.iterator(); it.hasNext(); ) {
            Figure f = it.next();
            Vec3 mid = new Vec3(f.e.getX(), f.e.getY(0.5), f.e.getZ());
            boolean view = inView(player, mid);
            double dist = player.distanceTo(f.e);
            boolean gone = --f.left <= 0 || f.e.isRemoved() || f.e.level() != level || dist > 96;
            switch (f.kind) {
                // A shadow: it stares back; looked at for a second and a half, it is gone the moment they look away.
                case OmenPacket.SHADOW -> {
                    if (view) {
                        f.lookedAt++;
                    } else if (f.lookedAt >= 30) {
                        gone = true;
                    }
                    gone |= dist < 12;
                }
                // A friend far off: gone when they come near, or look away and back.
                case OmenPacket.FRIEND -> {
                    f.seen |= view;
                    f.unseen = view ? 0 : f.unseen + 1;
                    gone |= dist < 20 || f.seen && f.unseen > 20;
                }
                // An animal: once seen, gone when they look back (it was never there).
                case OmenPacket.ANIMAL -> {
                    f.seen |= view;
                    f.unseen = view ? 0 : f.unseen + 1;
                    gone |= f.seen && f.unseen > 10 || dist < 6 && !view;
                }
                default -> {
                }
            }
            if (gone) {
                remove(f.e);
                it.remove();
            }
        }
    }

    /** Footsteps a few blocks behind, in time with theirs but half a step late; they stop when they stop, end if they turn. */
    private static void tickSteps(LocalPlayer player, ClientLevel level) {
        if (stepsLeft <= 0) {
            return;
        }
        stepsLeft--;
        Vec3 look = player.getViewVector(1F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) {
            return;
        }
        flat = flat.normalize();
        Vec3 behind = player.position().subtract(flat.scale(3.2));
        if (nextStepAt < 0) {
            nextStepAt = player.walkDist + 0.8;
        }
        if (player.walkDist >= nextStepAt && player.onGround()) {
            nextStepAt = player.walkDist + 1.25 + player.getRandom().nextDouble() * 0.2;
            BlockPos under = BlockPos.containing(behind.x, player.getY() - 0.2, behind.z);
            SoundType sound = level.getBlockState(under).getSoundType();
            if (level.getBlockState(under).isAir()) {
                sound = SoundType.GRASS;
            }
            level.playLocalSound(behind.x, player.getY(), behind.z, sound.getStepSound(), SoundSource.HOSTILE,
                    sound.getVolume() * 0.3F, sound.getPitch() * 0.85F, false);
        }
        // They turned round to look behind them: nothing there, and the steps stop for good.
        Vec3 to = behind.add(0, 1, 0).subtract(player.getEyePosition());
        if (to.lengthSqr() > 1e-4 && look.dot(to.normalize()) > 0.5) {
            stepsLeft = 0;
        }
    }

    private static void tickBuilding(LocalPlayer player, ClientLevel level) {
        if (buildingAt == null) {
            return;
        }
        Vec3 mid = Vec3.atCenterOf(buildingAt.above(2));
        boolean view = inView(player, mid);
        buildingSeen |= view;
        buildingUnseen = view ? 0 : buildingUnseen + 1;
        double dist = Math.sqrt(player.distanceToSqr(mid));
        if (--buildingLeft <= 0 || level != buildingLevel || dist < 24 || buildingSeen && buildingUnseen > 10) {
            buildingAt = null;
            building = List.of();
        }
    }

    /** Three little buildings that are not there: a doorway with no house, a marker cross, a wall with an empty window. */
    private static List<Part> parts(int which, Direction facing) {
        List<Part> out = new ArrayList<>();
        BlockState stone = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
        BlockState beam = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                facing.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        switch (Math.floorMod(which, 3)) {
            case 1 -> { // a tall marker cross
                for (int y = 0; y < 4; y++) {
                    add(out, facing, 0, y, 0, log);
                }
                add(out, facing, -1, 2, 0, beam);
                add(out, facing, 1, 2, 0, beam);
            }
            case 2 -> { // a wall standing alone, a window in it
                for (int x = -2; x <= 2; x++) {
                    for (int y = 0; y < 3; y++) {
                        if (!(y == 1 && (x == 0 || x == 1))) {
                            add(out, facing, x, y, 0, plank);
                        }
                    }
                }
                add(out, facing, -2, 3, 0, plank);
                add(out, facing, -1, 3, 0, plank);
            }
            default -> { // a doorway, and no house
                for (int y = 0; y < 3; y++) {
                    add(out, facing, -1, y, 0, y == 1 ? cracked : stone);
                    add(out, facing, 1, y, 0, stone);
                }
                for (int x = -1; x <= 1; x++) {
                    add(out, facing, x, 3, 0, stone);
                }
            }
        }
        return out;
    }

    /** x across the way it faces, z along it. */
    private static void add(List<Part> out, Direction facing, int x, int y, int z, BlockState state) {
        Direction right = facing.getClockWise();
        out.add(new Part(right.getStepX() * x + facing.getStepX() * z, y, right.getStepZ() * x + facing.getStepZ() * z, state));
    }

    /** From the render stage after the weather (see DepthFog): the building and the second shadow. */
    public static void render(Camera camera, PoseStack pose) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || (buildingAt == null && TRAIL.size() < 30)) {
            return;
        }
        Vec3 cam = camera.getPosition();
        var modelView = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity(); // (the pose already carries the camera's turn, as for the phantom tree)
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        if (buildingAt != null && mc.level == buildingLevel) {
            BlockRenderDispatcher blocks = mc.getBlockRenderer();
            int light = LevelRenderer.getLightColor(mc.level, buildingAt.above(4));
            for (Part part : building) {
                pose.pushPose();
                pose.translate(buildingAt.getX() - cam.x + part.x(), buildingAt.getY() - cam.y + part.y(), buildingAt.getZ() - cam.z + part.z());
                blocks.renderSingleBlock(part.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        if (TRAIL.size() >= 30 && mc.player != null) {
            // Its shadow: where they stood a second and a half ago, a little to one side.
            Vec3 at = TRAIL.peekFirst();
            Vec3 side = mc.player.getViewVector(1F).cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1e-4 ? Vec3.ZERO : side.normalize().scale(0.9);
            double x = at.x + side.x;
            double z = at.z + side.z;
            double y = mc.player.getY() + 0.01;
            pose.pushPose();
            pose.translate(x - cam.x, y - cam.y, z - cam.z);
            var last = pose.last();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityShadow(SHADOW_TEX));
            float r = 0.45F;
            float a = Math.min(0.55F, shadowLeft / 40F);
            shadowVertex(vc, last, -r, -r, 0F, 0F, a);
            shadowVertex(vc, last, -r, r, 0F, 1F, a);
            shadowVertex(vc, last, r, r, 1F, 1F, a);
            shadowVertex(vc, last, r, -r, 1F, 0F, a);
            pose.popPose();
        }
        buffers.endBatch();
        modelView.popPose();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
    }

    private static void shadowVertex(VertexConsumer vc, PoseStack.Pose last, float x, float z, float u, float v, float a) {
        vc.vertex(last.pose(), x, 0F, z).color(1F, 1F, 1F, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0).normal(last.normal(), 0F, 1F, 0F).endVertex();
    }

    private static void remove(Entity e) {
        if (e.level() instanceof ClientLevel level) {
            level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        }
    }

    public static void clear() {
        FIGURES.forEach(f -> remove(f.e));
        FIGURES.clear();
        stepsLeft = 0;
        buildingAt = null;
        building = List.of();
        shadowLeft = 0;
        TRAIL.clear();
    }

    /** For the dev showcase and checks: how many are showing. */
    public static int showing() {
        return FIGURES.size() + (buildingAt != null ? 1 : 0) + (stepsLeft > 0 ? 1 : 0) + (shadowLeft > 0 ? 1 : 0);
    }
}
