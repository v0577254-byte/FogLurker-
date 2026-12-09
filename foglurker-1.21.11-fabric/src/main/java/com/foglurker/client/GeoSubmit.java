package com.foglurker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;
import java.util.function.Function;

/**
 * Passed to LivingEntityRenderer.submit instead of the real collector: everything goes straight through, except the
 * old model of the creature (its body, and its eyes layer), which is drawn as the GeckoLib body instead. Minecraft
 * draws models later than they are submitted, so the body is posed then, from the same render state, the way the
 * game poses a model (setupAnim) before drawing it.
 *
 * <p>A glowing creature (spectral arrow) keeps the old model, which has the same shape: GeckoLib geometry cannot be
 * drawn into the outline buffer.
 */
final class GeoSubmit {
    private GeoSubmit() {
    }

    /** Draws the GeckoLib body for one submitted model: posed from {@code state}, the eyes only if {@code eyes}. */
    interface Drawer {
        void draw(Object state, PoseStack.Pose at, VertexConsumer buffer, int light, int overlay, int color, boolean eyes);
    }

    /**
     * Wraps the collector so that {@code model} is drawn by {@code drawer} (when {@code active}); a submit in
     * {@code eyesType} is the eyes layer.
     */
    static SubmitNodeCollector wrap(SubmitNodeCollector real, Model<?> model, boolean active, RenderType eyesType, Drawer drawer) {
        return active ? new Full(real, model, eyesType, drawer) : real;
    }

    private static class Ordered implements OrderedSubmitNodeCollector {
        private final OrderedSubmitNodeCollector real;
        final Model<?> model;
        final RenderType eyesType;
        final Drawer drawer;

        Ordered(OrderedSubmitNodeCollector real, Model<?> model, RenderType eyesType, Drawer drawer) {
            this.real = real;
            this.model = model;
            this.eyesType = eyesType;
            this.drawer = drawer;
        }

        @Override
        public <S> void submitModel(Model<? super S> m, S state, PoseStack pose, RenderType type, int light, int overlay, int color,
                                    TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.CrumblingOverlay crumbling) {
            if (m != model || outline != 0 || crumbling != null || sprite != null) {
                real.submitModel(m, state, pose, type, light, overlay, color, sprite, outline, crumbling);
                return;
            }
            boolean eyes = type == eyesType;
            real.submitCustomGeometry(pose, type, (at, buffer) -> drawer.draw(state, at, buffer, light, overlay, color, eyes));
        }

        @Override
        public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {
            real.submitShadow(pose, radius, pieces);
        }

        @Override
        public void submitNameTag(PoseStack pose, Vec3 at, int y, Component name, boolean seeThrough, int light, double distance,
                                  CameraRenderState camera) {
            real.submitNameTag(pose, at, y, name, seeThrough, light, distance, camera);
        }

        @Override
        public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light,
                               int color, int background, int outline) {
            real.submitText(pose, x, y, text, shadow, mode, light, color, background, outline);
        }

        @Override
        public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {
            real.submitFlame(pose, state, rotation);
        }

        @Override
        public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {
            real.submitLeash(pose, leash);
        }

        @Override
        public void submitModelPart(ModelPart part, PoseStack pose, RenderType type, int light, int overlay, TextureAtlasSprite sprite,
                                    boolean a, boolean b, int color, ModelFeatureRenderer.CrumblingOverlay crumbling, int outline) {
            real.submitModelPart(part, pose, type, light, overlay, sprite, a, b, color, crumbling, outline);
        }

        @Override
        public void submitBlock(PoseStack pose, BlockState state, int light, int overlay, int outline) {
            real.submitBlock(pose, state, light, overlay, outline);
        }

        @Override
        public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state) {
            real.submitMovingBlock(pose, state);
        }

        @Override
        public void submitBlockModel(PoseStack pose, RenderType type, BlockStateModel blockModel, float r, float g, float b, int light, int overlay,
                                     int outline) {
            real.submitBlockModel(pose, type, blockModel, r, g, b, light, overlay, outline);
        }

        @Override
        public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads,
                               RenderType type, ItemStackRenderState.FoilType foil) {
            real.submitItem(pose, context, light, overlay, outline, tints, quads, type, foil);
        }

        @Override
        public void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
            real.submitCustomGeometry(pose, type, geometry);
        }

        @Override
        public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer group) {
            real.submitParticleGroup(group);
        }

        // (Fabric's own additions, passed on too)
        @Override
        public void submitBlock(PoseStack pose, BlockState state, int light, int overlay, int outline, BlockAndTintGetter level, BlockPos pos) {
            real.submitBlock(pose, state, light, overlay, outline, level, pos);
        }

        @Override
        public void submitBlockStateModel(PoseStack pose, Function<ChunkSectionLayer, RenderType> types, BlockStateModel blockModel, float r,
                                          float g, float b, int light, int overlay, int outline, BlockAndTintGetter level, BlockPos pos,
                                          BlockState state) {
            real.submitBlockStateModel(pose, types, blockModel, r, g, b, light, overlay, outline, level, pos, state);
        }
    }

    private static final class Full extends Ordered implements SubmitNodeCollector {
        private final SubmitNodeCollector real;

        Full(SubmitNodeCollector real, Model<?> model, RenderType eyesType, Drawer drawer) {
            super(real, model, eyesType, drawer);
            this.real = real;
        }

        @Override
        public OrderedSubmitNodeCollector order(int order) {
            return new Ordered(real.order(order), model, eyesType, drawer); // (the eyes layer draws through this)
        }
    }
}
