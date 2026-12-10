package com.foglurker.client;

import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the creature as whatever it is pretending to be by handing a synced puppet entity to the
 * real vanilla renderer, so a disguised cow is pixel-for-pixel a cow and a stolen friend has their
 * real skin and name tag. While it transforms, it flickers between the disguise and its true form.
 */
public class FogLurkerRenderer extends EntityRenderer<FogLurkerEntity> {
    private final CrawlerRenderer crawler;
    private final BigLurkerRenderer big;

    public FogLurkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.crawler = new CrawlerRenderer(ctx);
        this.big = new BigLurkerRenderer(ctx);
        this.shadowRadius = 0.5F;
    }

    @Override
    public void render(FogLurkerEntity lurker, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        boolean transforming = lurker.isTransforming();
        Disguise disguise = lurker.getDisguise();
        boolean showTrue = disguise == Disguise.CRAWLER;
        if (transforming) {
            int t = lurker.tickCount;
            showTrue = ((t * 7 + (t >> 2)) % 5) < 2;
            pose.pushPose();
            float j = 0.06F;
            pose.translate((lurker.getRandom().nextFloat() - 0.5F) * j, 0, (lurker.getRandom().nextFloat() - 0.5F) * j);
        }
        this.shadowRadius = lurker.isBig() && lurker.getDisguise() == com.foglurker.entity.Disguise.CRAWLER && !lurker.isLying() && !lurker.isFlopped()
                ? (lurker.isStanding() ? 1.6F : 1.0F) // the big one throws a big shadow
                : Math.max(0.3F, lurker.getBbWidth() * 0.7F);
        big.shadow(this.shadowRadius); // (the big one is drawn through its own renderer, which draws the shadow)
        float flop = lurker.flopProgress(partialTick);
        if (flop > 0F) {
            // It digs itself into the ground: nose down into the earth, scrabbling, sinking out of sight (the
            // ground hides it as it goes under; the blocks themselves are never touched).
            pose.pushPose();
            // (the big one's GeckoLib body has its own digging animation: then it only sinks)
            boolean animated = lurker.isBig() && disguise == Disguise.CRAWLER && !transforming && big.animatesDig();
            float bend = animated ? 0F : net.minecraft.util.Mth.clamp(flop / 0.2F, 0F, 1F);
            float sink = net.minecraft.util.Mth.clamp((flop - 0.15F) / 0.85F, 0F, 1F);
            sink = sink * sink * (3 - 2 * sink);
            float scrabble = net.minecraft.util.Mth.sin((lurker.tickCount + partialTick) * 2.4F) * 0.05F * (1F - sink) * (animated ? 0F : 1F);
            float bodyYaw = net.minecraft.util.Mth.rotLerp(partialTick, lurker.yBodyRotO, lurker.yBodyRot);
            pose.translate(0, -sink * 2.1F, 0); // (deep enough for all of it: its hitbox is already flat by now)
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-bodyYaw));
            pose.translate(scrabble, 0, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(bend * 32F)); // head down, back end up
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(bodyYaw));
        }
        if (!showTrue) {
            LivingEntity dummy = DisguiseCache.get(lurker);
            if (dummy != null) {
                EntityRenderer<? super LivingEntity> renderer = this.entityRenderDispatcher.getRenderer(dummy);
                renderer.render(dummy, yaw, partialTick, pose, buffers, light);
                // Named dogs show their name tag when you look at them, like the real one.
                if (lurker.getDisguise() == Disguise.DOG && lurker.hasCustomName()
                        && this.entityRenderDispatcher.crosshairPickEntity == lurker && lurker.getCustomName() != null) {
                    this.renderNameTag(lurker, lurker.getCustomName(), pose, buffers, light);
                }
            } else {
                showTrue = true;
            }
        }
        if (showTrue) {
            // While it transforms it flickers between the stolen shape and the pale thing underneath.
            if (lurker.isBig()) {
                big.render(lurker, yaw, partialTick, pose, buffers, light);
            } else {
                crawler.render(lurker, yaw, partialTick, pose, buffers, light);
            }
        }
        if (transforming) {
            pose.popPose();
        }
        if (flop > 0F) {
            pose.popPose();
        }
    }

    @Override
    public Vec3 getRenderOffset(FogLurkerEntity lurker, float partialTick) {
        if (lurker.getDisguise() == Disguise.PLAYER) {
            LivingEntity dummy = DisguiseCache.get(lurker);
            if (dummy != null) {
                return this.entityRenderDispatcher.getRenderer(dummy).getRenderOffset(dummy, partialTick);
            }
        }
        return Vec3.ZERO;
    }

    @Override
    protected boolean shouldShowName(FogLurkerEntity entity) {
        return false;
    }

    @Override
    public ResourceLocation getTextureLocation(FogLurkerEntity entity) {
        return CrawlerRenderer.TEXTURE;
    }
}
