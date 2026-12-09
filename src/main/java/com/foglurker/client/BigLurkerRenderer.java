package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Draws the big one: scarred, bloody-handed, rising taller than the trees or hanging under them. */
public class BigLurkerRenderer extends LivingEntityRenderer<FogLurkerEntity, GeoBody<BigLurkerModel>> {
    public static final ResourceLocation TEXTURE = FogLurkerMod.id("textures/entity/big_lurker.png");
    public static final ResourceLocation EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_eyes.png");
    private static final RenderType EYES = RenderType.eyes(EYES_TEXTURE);

    public BigLurkerRenderer(EntityRendererProvider.Context ctx) {
        // Drawn from the GeckoLib model (geo/big_lurker.geo.json), posed by BigLurkerModel's animation code.
        super(ctx, body(ctx.bakeLayer(BigLurkerModel.LAYER)), 0.9F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    private static GeoBody<BigLurkerModel> body(net.minecraft.client.model.geom.ModelPart root) {
        return new GeoBody<>(new BigLurkerModel(root), root, "big_lurker");
    }

    /** The shadow FogLurkerRenderer works out for it (it draws the big one through this renderer). */
    void shadow(float radius) {
        this.shadowRadius = radius;
    }

    @Override
    public ResourceLocation getTextureLocation(FogLurkerEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(FogLurkerEntity entity, PoseStack pose, float partialTick) {
        // Rising onto its hind legs it also stretches, until it stands taller than the trees (three times its size).
        float k = 1.05F * (1F + entity.standProgress(partialTick) * 2.0F);
        pose.scale(k, k, k);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling or under a branch it hangs upside down (180). */
    @Override
    protected void setupRotations(FogLurkerEntity entity, PoseStack pose, float ageInTicks, float bodyYaw, float partialTick) {
        super.setupRotations(entity, pose, ageInTicks, bodyYaw, partialTick);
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
