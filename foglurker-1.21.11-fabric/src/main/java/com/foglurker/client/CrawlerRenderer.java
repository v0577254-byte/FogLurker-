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

/** Draws the pale attacking form. Its pure white eyes glow in the dark. */
public class CrawlerRenderer extends LivingEntityRenderer<FogLurkerEntity, CrawlerRenderState, CrawlerModel> {
    public static final Identifier TEXTURE = FogLurkerMod.id("textures/entity/crawler.png");
    public static final Identifier EYES_TEXTURE = FogLurkerMod.id("textures/entity/crawler_eyes.png");
    /** The same crawler beaten up: bruises, cuts and dried blood (the stray you can feed). */
    public static final Identifier BRUISED_TEXTURE = FogLurkerMod.id("textures/entity/crawler_bruised.png");
    private static final RenderType EYES = RenderTypes.eyes(EYES_TEXTURE);

    private final GeoBody body;

    public CrawlerRenderer(EntityRendererProvider.Context ctx) {
        // Drawn from the GeckoLib model (geckolib/models/fog_lurker.geo.json), posed by CrawlerModel's animation code.
        super(ctx, new CrawlerModel(ctx.bakeLayer(CrawlerModel.LAYER)), 0.75F);
        this.shadowRadius = 0F; // (drawn inside FogLurkerRenderer, which casts the one shadow: no wasted shadow scan)
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
        this.body = new GeoBody(FogLurkerMod.id("fog_lurker"), this.model.root());
    }

    @Override
    public void submit(CrawlerRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // The GeckoLib body (geckolib/models/fog_lurker.geo.json) when GeckoLib works, posed by CrawlerModel; else CrawlerModel.
        super.submit(state, pose, GeoSubmit.wrap(collector, this.model, body.ready(), EYES, (st, at, buffer, light, overlay, color, eyes) -> {
            this.model.setupAnim((CrawlerRenderState) st);
            body.render(at, buffer, light, overlay, color, eyes ? GeoBody.Pass.EYES : GeoBody.Pass.ALL, true);
        }), camera);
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
        state.tumble = lurker.tumbleAngle(partialTick);
        CrawlerModel.Moves m = state.moves;
        m.hurt = lurker.hurtTime > 0 && lurker.deathTime <= 0 ? 1F - (lurker.hurtTime - partialTick) / 10F : -1F;
        m.death = lurker.deathTime > 0 ? Math.min(1F, (lurker.deathTime + partialTick) / 20F) : -1F;
        m.scream = lurker.screamProgress(partialTick);
        m.leapCrouch = lurker.leapCrouchProgress(partialTick);
        m.leapAir = lurker.leapAirSeconds(partialTick);
        m.leapLand = lurker.leapLandProgress(partialTick);
        m.swim = lurker.isInWater() && state.cling < 5F;
        m.falling = !lurker.onGround() && lurker.getY() - lurker.yo < -0.3 && m.leapAir < 0F && state.cling < 5F && !m.swim;
    }

    @Override
    public Identifier getTextureLocation(CrawlerRenderState state) {
        return state.form == FogLurkerEntity.FORM_BRUISED ? BRUISED_TEXTURE : TEXTURE;
    }

    @Override
    protected void scale(CrawlerRenderState state, PoseStack pose) {
        pose.scale(1.05F, 1.05F, 1.05F);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling it hangs upside down (180). */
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
        // Kicked by the big one: head over heels through the air.
        if (state.tumble != 0F) {
            float pivot = state.boundingBoxHeight * 0.5F / scale;
            pose.translate(0, pivot, 0);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-state.tumble));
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
