package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Draws the pale attacking form. Its pure white eyes glow in the dark. */
public class CrawlerRenderer extends LivingEntityRenderer<FogLurkerEntity, CrawlerModel> {
    public static final ResourceLocation TEXTURE = FogLurkerMod.id("textures/entity/crawler.png");
    public static final ResourceLocation EYES_TEXTURE = FogLurkerMod.id("textures/entity/crawler_eyes.png");
    /** The same crawler beaten up: bruises, cuts and dried blood (the stray you can feed). */
    public static final ResourceLocation BRUISED_TEXTURE = FogLurkerMod.id("textures/entity/crawler_bruised.png");
    private static final RenderType EYES = RenderType.eyes(EYES_TEXTURE);

    public CrawlerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CrawlerModel(ctx.bakeLayer(CrawlerModel.LAYER)), 0.75F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(FogLurkerEntity entity) {
        return entity.getForm() == FogLurkerEntity.FORM_BRUISED ? BRUISED_TEXTURE : TEXTURE;
    }

    @Override
    protected void scale(FogLurkerEntity entity, PoseStack pose, float partialTick) {
        pose.scale(1.05F, 1.05F, 1.05F);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling it hangs upside down (180). */
    @Override
    protected void setupRotations(FogLurkerEntity entity, PoseStack pose, float ageInTicks, float bodyYaw, float partialTick, float scale) {
        super.setupRotations(entity, pose, ageInTicks, bodyYaw, partialTick, scale);
        float cling = entity.clingAngle(partialTick);
        if (cling > 0.01F) {
            float pivot = entity.getBbHeight() * 0.5F;
            pose.translate(0, pivot, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(cling)); // (the model is drawn mirrored after this: + turns it up the wall)
            pose.translate(0, -pivot, 0);
        }
    }

    @Override
    protected boolean isShaking(FogLurkerEntity entity) {
        return entity.isTransforming();
    }

    @Override
    protected boolean shouldShowName(FogLurkerEntity entity) {
        return false;
    }
}
