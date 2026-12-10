package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Draws the big one: scarred, bloody-handed, rising taller than the trees or hanging under them. */
public class BigLurkerRenderer extends LivingEntityRenderer<FogLurkerEntity, CrawlerRenderState, BigLurkerModel> {
    /** The built-in model's textures (used when GeckoLib cannot be). */
    public static final Identifier TEXTURE = FogLurkerMod.id("textures/entity/big_lurker.png");
    public static final Identifier EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_eyes.png");
    /** The GeckoLib body's textures (4 texels to a model pixel). */
    public static final Identifier GEO_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_geo.png");
    public static final Identifier GEO_EYES_TEXTURE = FogLurkerMod.id("textures/entity/big_lurker_geo_eyes.png");
    private static final RenderType EYES = RenderTypes.eyes(EYES_TEXTURE);
    private static final RenderType GEO_EYES = RenderTypes.eyes(GEO_EYES_TEXTURE);
    /** Past this many blocks its fingers and toes are not drawn (a pixel or two by then). */
    private static final double DETAIL_DISTANCE = 40.0;

    private final BigLurkerRig rig = new BigLurkerRig();
    private final GeoBody body;

    public BigLurkerRenderer(EntityRendererProvider.Context ctx) {
        // The GeckoLib body (geckolib/models/big_lurker.geo.json) moved by BigLurkerRig when GeckoLib works; else the
        // built-in BigLurkerModel with its own animation code, as before.
        super(ctx, new BigLurkerModel(ctx.bakeLayer(BigLurkerModel.LAYER)), 0.9F);
        this.shadowRadius = 0F; // (drawn inside FogLurkerRenderer, which casts the one shadow: no wasted shadow scan)
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, CrawlerRenderState state, float yRot, float xRot) {
                collector.order(1).submitModel(this.getParentModel(), state, pose, state.geo ? GEO_EYES : EYES, light,
                        OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor, null);
            }
        });
        this.body = new GeoBody(FogLurkerMod.id("big_lurker"), rig.root);
    }

    @Override
    public void submit(CrawlerRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, GeoSubmit.wrap(collector, this.model, state.geo, GEO_EYES, (st, at, buffer, light, overlay, color, eyes) -> {
            CrawlerRenderState s = (CrawlerRenderState) st;
            rig.animate(s.rigIn, (BigLurkerRig.Smooth) s.rigState);
            body.render(at, buffer, light, overlay, color, eyes ? GeoBody.Pass.EYES : GeoBody.Pass.ALL, s.rigIn.detail);
        }), camera);
    }

    /** True when its body animates digging itself in (the GeckoLib body): then it is not bent over as a whole. */
    public boolean animatesDig() {
        return body.ready() && rig.load(body.generation());
    }

    /** Something solid just over its back (two blocks up): it flattens itself and crawls under. */
    static boolean lowCeiling(FogLurkerEntity e) {
        if (e.isHanging() || e.isStanding() || e.isUpright() || e.clingAngle(1F) > 5F) {
            return false; // (under a branch, risen, or on a wall or ceiling: not crawling under anything)
        }
        net.minecraft.core.BlockPos above = net.minecraft.core.BlockPos.containing(e.getX(), e.getY() + 2.05, e.getZ());
        return !e.level().getBlockState(above).getCollisionShape(e.level(), above).isEmpty();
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
        state.geo = body.ready() && rig.load(body.generation());
        if (state.geo) {
            BigLurkerRig.In in = state.rigIn;
            in.age = state.ageInTicks;
            in.time = lurker.level().getGameTime() + partialTick;
            in.seed = lurker.getId();
            in.x = net.minecraft.util.Mth.lerp(partialTick, lurker.xo, lurker.getX());
            in.z = net.minecraft.util.Mth.lerp(partialTick, lurker.zo, lurker.getZ());
            in.bodyYaw = state.bodyRot;
            in.headYaw = state.yRot;
            in.headPitch = state.xRot;
            in.attack = state.attackTime;
            in.hurt = lurker.hurtTime > 0
                    ? net.minecraft.util.Mth.clamp(1F - (lurker.hurtTime - partialTick) / Math.max(1, lurker.hurtDuration), 0F, 1F) : -1F;
            in.death = lurker.deathTime > 0 ? Math.min(1F, (lurker.deathTime + partialTick) / 20F) : -1F;
            state.deathTime = 0F; // (its death animation falls over by itself: no stiff tipping onto its side as well)
            in.stand = state.stand;
            in.upright = state.upright;
            in.kick = state.kick;
            in.dig = lurker.isFlopped() ? lurker.flopProgress(partialTick) : -1F;
            in.scream = lurker.screamProgress(partialTick);
            in.lowCeiling = lowCeiling(lurker);
            in.leapCrouch = lurker.leapCrouchProgress(partialTick);
            in.leapAir = lurker.leapAirSeconds(partialTick);
            in.leapLand = lurker.leapLandProgress(partialTick);
            in.knock = lurker.knockProgress(partialTick);
            in.act = lurker.getAct();
            in.headSpin = lurker.headSpinProgress(partialTick);
            in.inWater = lurker.isInWater();
            in.onGround = lurker.onGround();
            in.y = net.minecraft.util.Mth.lerp(partialTick, lurker.yo, lurker.getY());
            in.cling = state.cling;
            in.dancing = state.dancing;
            in.danceTime = state.danceTime;
            in.aggressive = state.aggressive;
            in.hanging = state.hanging;
            in.lying = state.lying;
            in.detail = state.distanceToCameraSq < DETAIL_DISTANCE * DETAIL_DISTANCE;
            if (!(lurker.rigState instanceof BigLurkerRig.Smooth)) {
                lurker.rigState = new BigLurkerRig.Smooth();
            }
            state.rigState = lurker.rigState;
            state.stretch = rig.stretch(state.stand);
        } else {
            state.stretch = 1F + state.stand * 2.0F;
        }
    }

    @Override
    public Identifier getTextureLocation(CrawlerRenderState state) {
        return state.geo ? GEO_TEXTURE : TEXTURE;
    }

    @Override
    protected void scale(CrawlerRenderState state, PoseStack pose) {
        // Rising onto its hind legs it also stretches, until it stands taller than the trees (three times its size).
        float k = 1.05F * state.stretch;
        pose.scale(k, k, k);
    }

    /** On a wall it turns to face up it (90 degrees); against a ceiling or under a branch it hangs upside down (180). */
    @Override
    protected void setupRotations(CrawlerRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        float cling = state.cling;
        if (cling <= 90F && state.geo && rig.hasAnim("climb_up")) {
            cling = 0F; // (its upright climb, hand over hand, is in the animation itself)
        }
        if (cling > 0.01F) {
            float pivot = state.boundingBoxHeight * 0.5F / scale;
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
    protected boolean isShaking(CrawlerRenderState state) {
        return state.transforming;
    }

    @Override
    protected boolean shouldShowName(FogLurkerEntity entity, double distanceSq) {
        return false;
    }
}
