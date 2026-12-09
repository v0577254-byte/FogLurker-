package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Draws the big one: scarred, bloody-handed, rising taller than the trees or hanging under them. */
public class BigLurkerRenderer extends LivingEntityRenderer<FogLurkerEntity, CrawlerRenderState, BigLurkerModel> {
    public static final Identifier TEXTURE = FogLurkerMod.id("textures/entity/big_lurker.png");
    public static final Identifier EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_eyes.png");
    private static final RenderType EYES = RenderTypes.eyes(EYES_TEXTURE);

    private final GeoBody body;

    public BigLurkerRenderer(EntityRendererProvider.Context ctx) {
        // Drawn from the GeckoLib model (geckolib/models/big_lurker.geo.json), posed by BigLurkerModel's animation code.
        super(ctx, new BigLurkerModel(ctx.bakeLayer(BigLurkerModel.LAYER)), 0.9F);
        this.shadowRadius = 0F; // (drawn inside FogLurkerRenderer, which casts the one shadow: no wasted shadow scan)
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
        this.body = new GeoBody(this.model.root(), "big_lurker");
    }

    @Override
    public void submit(CrawlerRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, GeoSubmit.wrap(collector, this.model, body), camera);
    }

    @Override
    public CrawlerRenderState createRenderState() {
        return new CrawlerRenderState();
    }

    @Override
    public void extractRenderState(FogLurkerEntity lurker, CrawlerRenderState state, float partialTick) {
        super.extractRenderState(lurker, state, partialTick);
        state.attackTime = lurker.getAttackAnim(partialTick);
        state.aggressive = lurker.isAggressive();
        state.seed = lurker.getId();
        state.dancing = lurker.isDancing();
        state.danceTime = state.dancing ? lurker.danceTime(partialTick) : 0F;
        state.lying = lurker.isLying();
        state.transforming = lurker.isTransforming();
        state.cling = lurker.clingAngle(partialTick);
        state.form = lurker.getForm();
        state.stand = lurker.standProgress(partialTick);
        state.kick = lurker.kickProgress(partialTick);
        state.upright = lurker.uprightProgress(partialTick);
        state.hanging = lurker.isHanging();
    }

    @Override
    public Identifier getTextureLocation(CrawlerRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(CrawlerRenderState state, PoseStack pose) {
        // Rising onto its hind legs it also stretches, until it stands taller than the trees (three times its size).
        float k = 1.05F * (1F + state.stand * 2.0F);
        pose.scale(k, k, k);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling or under a branch it hangs upside down (180). */
    @Override
    protected void setupRotations(CrawlerRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        if (state.cling > 0.01F) {
            float pivot = state.boundingBoxHeight * 0.5F / scale;
            pose.translate(0, pivot, 0);
            // Up a wall it tips back 90 degrees; past that it rolls over onto the ceiling (or under a branch) face first,
            // so upside down it still looks and walks forward.
            if (state.cling <= 90F) {
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(state.cling));
            } else {
                float k = (state.cling - 90F) / 90F;
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90F * (1F - k))); // (the roll comes after the tip back,
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180F * k));      //  so the head stays in line mid-roll)
            }
            pose.translate(0, -pivot, 0);
        }
    }

    @Override
    protected boolean isShaking(CrawlerRenderState state) {
        return state.transforming;
    }

    @Override
    protected boolean shouldShowName(FogLurkerEntity entity, double distanceSq) {
        return false;
    }
}
