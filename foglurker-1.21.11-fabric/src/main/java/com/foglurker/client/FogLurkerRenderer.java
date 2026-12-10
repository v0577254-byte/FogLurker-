package com.foglurker.client;

import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Draws the creature as whatever it is pretending to be by handing a synced puppet entity to the
 * real vanilla renderer, so a disguised cow is pixel-for-pixel a cow and a stolen friend has their
 * real skin and name tag. While it transforms, it flickers between the disguise and its true form.
 */
public class FogLurkerRenderer extends EntityRenderer<FogLurkerEntity, FogLurkerRenderer.State> {
    private final CrawlerRenderer crawler;
    private final BigLurkerRenderer big;

    /** Everything needed to draw one frame: its true form, and the puppet's own state when it wears a disguise. */
    public static class State extends EntityRenderState {
        @Nullable CrawlerRenderState crawler;
        @Nullable EntityRenderState disguise;
        boolean transforming;
        /** Its real shape is the big one. */
        boolean big;
        float jitterX;
        float jitterZ;
        float flop;
        /** The big one's GeckoLib body has its own digging animation: then it only sinks. */
        boolean animatedDig;
        float bodyYaw;
        float age;
        /** A copied player's offset (lower when crouching), kept through the flicker so the body doesn't jump. */
        Vec3 offset = Vec3.ZERO;
    }

    public FogLurkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.crawler = new CrawlerRenderer(ctx);
        this.big = new BigLurkerRenderer(ctx);
        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FogLurkerEntity lurker, State state, float partialTick) {
        this.shadowRadius = lurker.isBig() && lurker.getDisguise() == com.foglurker.entity.Disguise.CRAWLER && !lurker.isLying() && !lurker.isFlopped()
                ? (lurker.isStanding() ? 1.6F : 1.0F) // the big one throws a big shadow
                : Math.max(0.3F, lurker.getBbWidth() * 0.7F);
        super.extractRenderState(lurker, state, partialTick);
        state.transforming = lurker.isTransforming();
        Disguise disguise = lurker.getDisguise();
        boolean showTrue = disguise == Disguise.CRAWLER;
        if (state.transforming) {
            int t = lurker.tickCount;
            showTrue = ((t * 7 + (t >> 2)) % 5) < 2;
            float j = 0.06F;
            state.jitterX = (lurker.getRandom().nextFloat() - 0.5F) * j;
            state.jitterZ = (lurker.getRandom().nextFloat() - 0.5F) * j;
        } else {
            state.jitterX = 0F;
            state.jitterZ = 0F;
        }
        state.flop = lurker.flopProgress(partialTick);
        state.animatedDig = lurker.isBig() && disguise == Disguise.CRAWLER && !state.transforming && big.animatesDig();
        state.bodyYaw = net.minecraft.util.Mth.rotLerp(partialTick, lurker.yBodyRotO, lurker.yBodyRot);
        state.age = lurker.tickCount + partialTick;
        state.disguise = null;
        if (!showTrue) {
            LivingEntity dummy = DisguiseCache.get(lurker);
            if (dummy != null) {
                EntityRenderState puppet = this.entityRenderDispatcher.extractEntity(dummy, partialTick);
                // Named dogs show their name tag when you look at them, like the real one.
                if (disguise == Disguise.DOG && lurker.hasCustomName() && lurker.getCustomName() != null
                        && this.entityRenderDispatcher.crosshairPickEntity == lurker) {
                    puppet.nameTag = lurker.getCustomName();
                    puppet.nameTagAttachment = lurker.getAttachments().getNullable(
                            net.minecraft.world.entity.EntityAttachment.NAME_TAG, 0, lurker.getYRot(partialTick));
                } // (a copied player keeps their real name tag, drawn by the player renderer itself)
                if (UnderBed.is(lurker)) {
                    puppet.nameTag = null; // the copy under your bed has no name over its head
                }
                state.disguise = puppet;
            } else {
                showTrue = true;
            }
        }
        // While it transforms it flickers between the stolen shape and the pale thing underneath.
        state.big = lurker.isBig();
        state.crawler = !showTrue ? null : state.big ? big.createRenderState(lurker, partialTick) : crawler.createRenderState(lurker, partialTick);
        state.offset = Vec3.ZERO;
        if (disguise == Disguise.PLAYER) {
            EntityRenderState copy = state.disguise;
            if (copy == null) {
                LivingEntity dummy = DisguiseCache.get(lurker);
                copy = dummy == null ? null : this.entityRenderDispatcher.extractEntity(dummy, partialTick);
            }
            if (copy instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState) {
                state.offset = offsetOf(copy);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Vec3 offsetOf(EntityRenderState copy) {
        EntityRenderer<?, EntityRenderState> renderer =
                (EntityRenderer<?, EntityRenderState>) this.entityRenderDispatcher.getRenderer(copy);
        return renderer.getRenderOffset(copy);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        if (state.transforming) {
            pose.translate(state.jitterX, 0, state.jitterZ);
        }
        if (state.flop > 0F) {
            // It digs itself into the ground: nose down into the earth, scrabbling, sinking out of sight (the
            // ground hides it as it goes under; the blocks themselves are never touched).
            float bend = state.animatedDig ? 0F : net.minecraft.util.Mth.clamp(state.flop / 0.2F, 0F, 1F);
            float sink = net.minecraft.util.Mth.clamp((state.flop - 0.15F) / 0.85F, 0F, 1F);
            sink = sink * sink * (3 - 2 * sink);
            float scrabble = net.minecraft.util.Mth.sin(state.age * 2.4F) * 0.05F * (1F - sink) * (state.animatedDig ? 0F : 1F);
            pose.translate(0, -sink * 2.1F, 0); // (deep enough for all of it: its hitbox is already flat by now)
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-state.bodyYaw));
            pose.translate(scrabble, 0, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(bend * 32F)); // head down, back end up
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(state.bodyYaw));
        }
        if (state.disguise != null) {
            EntityRenderer<?, EntityRenderState> renderer =
                    (EntityRenderer<?, EntityRenderState>) this.entityRenderDispatcher.getRenderer(state.disguise);
            renderer.submit(state.disguise, pose, collector, camera);
        }
        if (state.crawler != null) {
            if (state.big) {
                big.submit(state.crawler, pose, collector, camera);
            } else {
                crawler.submit(state.crawler, pose, collector, camera);
            }
        }
        pose.popPose();
    }

    @Override
    public Vec3 getRenderOffset(State state) {
        return state.offset; // (a crouching copy of a player sits a little lower, like the real one)
    }

    @Override
    protected boolean shouldShowName(FogLurkerEntity entity, double distanceSq) {
        return false;
    }
}
