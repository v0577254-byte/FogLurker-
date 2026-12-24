package com.foglurker.client;

import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.network.OmenPacket;
import com.foglurker.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * The quieter hauntings that happen only on your screen: the fake "Saving world..." screen, and its face in one of
 * your windows for a split second when you look at it. Nothing of either exists on the server.
 */
public final class ClientOmens {
    /** The windows it may look in through (block positions), and how many more ticks it waits there. */
    private static long[] windows = new long[0];
    private static int windowTicks;
    @Nullable
    private static FogLurkerEntity face;
    private static int faceTicks;
    /** How long its face stays (ticks): a split second. (The dev showcase holds it longer, to photograph it.) */
    public static int faceHoldTicks = 2;
    /** How far behind the glass it stands, and how far above the window's middle its eyes are (its head hangs forward, low). */
    public static double faceBack = 2.6;
    public static double faceDrop = -0.25;
    /** And how far to the side (its head is held a little to one side): to their right as they look out. */
    public static double faceSide = 0.35;

    private ClientOmens() {
    }

    public static void handle(byte kind, int ticks, long[] positions) {
        Minecraft mc = Minecraft.getInstance();
        if (Accessibility.calm() && kind != OmenPacket.CRUCIFIX_POP) {
            return; // the warning is open: nothing frightening starts
        }
        if (Hallucinations.handles(kind)) {
            Hallucinations.handle(kind, ticks, positions);
            return;
        }
        boolean seeing = Accessibility.hallucinations(); // (the things that are not there: off with hallucinations off)
        if (!seeing && (kind == OmenPacket.FOOTPRINTS || kind == OmenPacket.FROZEN || kind == OmenPacket.TREE)) {
            return;
        }
        if (kind == OmenPacket.FAKE_SAVE) {
            fakeSave(mc, ticks);
        } else if (kind == OmenPacket.WINDOWS && positions.length > 0) {
            windows = positions.clone();
            windowTicks = Math.max(1, Math.min(2400, ticks));
        } else if (kind == OmenPacket.FOOTPRINTS) {
            Footprints.add(positions, ticks);
        } else if (kind == OmenPacket.FROZEN && positions.length > 0) {
            Apparitions.spawnFrozen(net.minecraft.core.BlockPos.of(positions[0]), ticks);
        } else if (kind == OmenPacket.TREE && positions.length > 0) {
            TreeApparition.show(net.minecraft.core.BlockPos.of(positions[0]), ticks);
        } else if (kind == OmenPacket.CANDLES) {
            CandleOmens.force(ticks);
        } else if (kind == OmenPacket.REFLECTION) {
            WaterReflection.show(positions, ticks);
        } else if (kind == OmenPacket.DIVINE) {
            AftermathEffects.divine(ticks);
        } else if (kind == OmenPacket.FAILED) {
            AftermathEffects.failed(ticks);
        } else if (kind == OmenPacket.CRUCIFIX_POP) {
            // Minecraft's own Totem of Undying animation, with the Crucifix: it rushes up at you and spins as it is used up.
            mc.gameRenderer.displayItemActivation(new net.minecraft.world.item.ItemStack(ticks == 1
                    ? com.foglurker.registry.ModItems.ABANDONED_CRUCIFIX.get() : com.foglurker.registry.ModItems.CRUCIFIX.get()));
        }
    }

    /** True while its face is in a window (for the game's own checks). */
    public static boolean showingFace() {
        return face != null;
    }

    public static boolean is(Entity e) {
        return e != null && e == face;
    }

    // =================================================================== the fake save screen

    private static void fakeSave(Minecraft mc, int ticks) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || !player.isAlive() || player.isSleeping()) {
            return; // (only over the game itself: never over a menu, the chat or the death screen)
        }
        mc.setScreen(new SavingScreen(Math.max(20, Math.min(120, ticks))));
    }

    /** Black, with "Saving world..." in the middle, like the real one. It cannot be closed: it ends by itself. */
    public static final class SavingScreen extends Screen {
        private int left;

        SavingScreen(int ticks) {
            super(Component.translatable("foglurker.fake_save"));
            this.left = ticks;
        }

        @Override
        public void tick() {
            if (--left <= 0) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.screen == this) {
                    mc.setScreen(null);
                }
            }
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }

        @Override
        public boolean isPauseScreen() {
            return false; // the world goes on behind it (that is the point)
        }

        @Override
        public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(0, 0, this.width, this.height, 0xFF000000); // (no blur: just black)
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(0, 0, this.width, this.height, 0xFF000000);
            g.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFFFFFF);
        }
    }

    // =================================================================== the face in the window

    public static void tick(Minecraft mc) {
        if (face != null && (--faceTicks <= 0 || mc.level == null || face.level() != mc.level)) {
            clearFace();
        }
        if (windowTicks <= 0) {
            return;
        }
        if (--windowTicks <= 0 || mc.player == null || mc.level == null) {
            windows = new long[0];
            windowTicks = 0;
            return;
        }
        if (face == null && mc.screen == null && mc.options.getCameraType().isFirstPerson()
                && com.foglurker.config.FogLurkerConfig.CLIENT.jumpscareFaces.get()) {
            lookForWindow(mc);
        }
    }

    /** Are they looking straight at one of the windows (and nothing in between)? Then it is there. */
    private static void lookForWindow(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1F);
        for (long key : windows) {
            BlockPos pos = BlockPos.of(key);
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 to = center.subtract(eye);
            double d = to.length();
            if (d < 1.5 || d > 24 || to.normalize().dot(look) < 0.992) {
                continue; // (within about 7 degrees of where they look)
            }
            BlockHitResult hit = level.clip(new ClipContext(eye, center, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) {
                continue;
            }
            Vec3 away = new Vec3(to.x, 0, to.z);
            if (away.lengthSqr() < 0.04) {
                continue; // (straight up or down: not a window you look out of)
            }
            away = away.normalize();
            if (!level.getBlockState(BlockPos.containing(center.add(away))).isAir()) {
                continue; // nothing but wall on the other side from here
            }
            Vec3 right = new Vec3(-away.z, 0, away.x);
            showFace(level, center.add(away.scale(faceBack)).add(right.scale(faceSide)).add(0, faceDrop, 0), away);
            windows = new long[0];
            windowTicks = 0;
            return;
        }
    }

    /** Its real shape, upright, with its eyes at {@code eyesAt}, looking in at them; gone after two ticks. */
    private static void showFace(ClientLevel level, Vec3 eyesAt, Vec3 away) {
        FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
        if (e == null) {
            return;
        }
        e.setId(-2_000_000_001); // (next to the one under the bed)
        e.setForm(FogLurkerEntity.FORM_BIG);
        e.setUpright(true);
        e.snapUpright();
        float yaw = (float) Math.toDegrees(Math.atan2(away.x, -away.z)); // facing back the way they look: at them
        e.moveTo(eyesAt.x, eyesAt.y - e.getEyeHeight(), eyesAt.z, yaw, 0F);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        e.yBodyRotO = yaw;
        e.yHeadRotO = yaw;
        e.setNoGravity(true);
        e.setSilent(true);
        level.addEntity(e);
        face = e;
        faceTicks = faceHoldTicks;
    }

    private static void clearFace() {
        FogLurkerEntity e = face;
        face = null;
        faceTicks = 0;
        if (e != null && e.level() instanceof ClientLevel level) {
            level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        }
    }

    /** Leaving the world: nothing waits in the windows of the next one. */
    public static void clear() {
        clearFace();
        windows = new long[0];
        windowTicks = 0;
    }
}
