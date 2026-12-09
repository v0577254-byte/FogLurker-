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
public class CrawlerRenderer extends LivingEntityRenderer<FogLurkerEntity, GeoBodyModel<CrawlerModel>> {
    public static final ResourceLocation TEXTURE = FogLurkerMod.id("textures/entity/crawler.png");
    public static final ResourceLocation EYES_TEXTURE = FogLurkerMod.id("textures/entity/crawler_eyes.png");
    /** The same crawler beaten up: bruises, cuts and dried blood (the stray you can feed). */
    public static final ResourceLocation BRUISED_TEXTURE = FogLurkerMod.id("textures/entity/crawler_bruised.png");
    private static final RenderType EYES = RenderType.eyes(EYES_TEXTURE);

    public CrawlerRenderer(EntityRendererProvider.Context ctx) {
        // Drawn from the GeckoLib model (geo/fog_lurker.geo.json), posed by CrawlerModel's animation code.
        super(ctx, body(ctx.bakeLayer(CrawlerModel.LAYER)), 0.75F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    private static GeoBodyModel<CrawlerModel> body(net.minecraft.client.model.geom.ModelPart root) {
        return new GeoBodyModel<>(new CrawlerModel(root), root, "fog_lurker");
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
            // Up a wall it tips back 90 degrees; past that it rolls over onto the ceiling (or under a branch) face first,
            // so upside down it still looks and walks forward.
            if (cling <= 90F) {
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(cling));
            } else {
                float k = (cling - 90F) / 90F;
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90F * (1F - k))); // (the roll comes after the tip back,
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180F * k));      //  so the head stays in line mid-roll)
            }
            pose.translate(0, -pivot, 0);
        }
        // Kicked by the big one: head over heels through the air.
        float tumble = entity.tumbleAngle(partialTick);
        if (tumble != 0F) {
            float pivot = entity.getBbHeight() * 0.5F;
            pose.translate(0, pivot, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-tumble));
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
