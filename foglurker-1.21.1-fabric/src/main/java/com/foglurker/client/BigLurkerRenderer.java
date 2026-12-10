package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Draws the big one: scarred, bloody-handed, rising taller than the trees or hanging under them. */
public class BigLurkerRenderer extends LivingEntityRenderer<FogLurkerEntity, BigLurkerBody> {
    /** The built-in model's textures (used when GeckoLib cannot be). */
    public static final ResourceLocation TEXTURE = FogLurkerMod.id("textures/entity/big_lurker.png");
    public static final ResourceLocation EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_eyes.png");
    /** The GeckoLib body's textures (4 texels to a model pixel). */
    public static final ResourceLocation GEO_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_geo.png");
    public static final ResourceLocation GEO_EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_geo_eyes.png");
    private static final RenderType EYES = RenderType.eyes(EYES_TEXTURE);
    private static final RenderType GEO_EYES = RenderType.eyes(GEO_EYES_TEXTURE);
    /** Past this many blocks its fingers and toes are not drawn (a pixel or two by then). */
    private static final double DETAIL_DISTANCE = 40.0;

    public BigLurkerRenderer(EntityRendererProvider.Context ctx) {
        // The GeckoLib body (geo/big_lurker.geo.json) when GeckoLib works, else the built-in BigLurkerModel.
        super(ctx, new BigLurkerBody(ctx.bakeLayer(BigLurkerModel.LAYER)), 0.9F);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, FogLurkerEntity entity, float limbSwing,
                               float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                BigLurkerBody body = this.getParentModel();
                body.renderEyes(pose, buffers.getBuffer(body.usingGeo() ? GEO_EYES : EYES), 15728640, OverlayTexture.NO_OVERLAY);
            }
        });
    }

    @Override
    public void render(FogLurkerEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        this.model.setDetail(this.entityRenderDispatcher.distanceToSqr(entity) < DETAIL_DISTANCE * DETAIL_DISTANCE);
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    /** The shadow FogLurkerRenderer works out for it (it draws the big one through this renderer). */
    void shadow(float radius) {
        this.shadowRadius = radius;
    }

    @Override
    public ResourceLocation getTextureLocation(FogLurkerEntity entity) {
        return this.model.usingGeo() ? GEO_TEXTURE : TEXTURE;
    }

    @Override
    protected void scale(FogLurkerEntity entity, PoseStack pose, float partialTick) {
        // Rising onto its hind legs it also stretches, until it stands taller than the trees (three times its size).
        float k = 1.05F * this.model.stretch(entity.standProgress(partialTick));
        pose.scale(k, k, k);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling or under a branch it hangs upside down (180). */
    @Override
    protected void setupRotations(FogLurkerEntity entity, PoseStack pose, float ageInTicks, float bodyYaw, float partialTick, float scale) {
        int deathTime = entity.deathTime;
        if (deathTime > 0 && this.model.usingGeo()) {
            entity.deathTime = 0; // (its death animation falls over by itself: no stiff tipping onto its side as well)
        }
        try {
            super.setupRotations(entity, pose, ageInTicks, bodyYaw, partialTick, scale);
        } finally {
            entity.deathTime = deathTime;
        }
        float cling = entity.clingAngle(partialTick);
        if (cling <= 90F && this.model.climbsUpright()) {
            cling = 0F; // (its upright climb, hand over hand, is in the animation itself)
        }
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

    /** True when its body animates digging itself in (the GeckoLib body): then it is not bent over as a whole. */
    public boolean animatesDig() {
        return this.model.usingGeo();
    }
}
