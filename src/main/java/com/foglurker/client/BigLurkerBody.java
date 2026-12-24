package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * The big one's body. When GeckoLib works and its files are there: the GeckoLib model (geo/big_lurker.geo.json, made
 * in Blender) moved by {@link BigLurkerRig} and its animations. Otherwise: the built-in model, {@link BigLurkerModel},
 * with its own animation code, exactly as it was before GeckoLib.
 */
public class BigLurkerBody extends EntityModel<FogLurkerEntity> {
    private final BigLurkerModel builtIn;
    private final BigLurkerRig rig = new BigLurkerRig();
    private final GeoBody geo;
    private final BigLurkerRig.In in = new BigLurkerRig.In();
    private boolean detail = true;

    public BigLurkerBody(ModelPart builtInRoot) {
        this.builtIn = new BigLurkerModel(builtInRoot);
        this.geo = new GeoBody(FogLurkerMod.id("geo/big_lurker.geo.json"), rig.root);
    }

    /** True when the GeckoLib body (and its animations) can be used: the renderer picks textures and size by this. */
    public boolean usingGeo() {
        return geo.ready() && rig.load(geo.generation());
    }

    /** How much it is stretched as it rises to full height ({@code stand} 0 to 1). */
    public float stretch(float stand) {
        return usingGeo() ? rig.stretch(stand) : 1F + stand * 2.0F;
    }

    /** Its upright climb is in the animation file: on a wall the renderer keeps it upright instead of tipping it back. */
    public boolean climbsUpright() {
        return usingGeo() && rig.hasAnim("climb_up");
    }

    /** Far away its fingers and toes are left out. */
    public void setDetail(boolean detail) {
        this.detail = detail;
    }

    @Override
    public void prepareMobModel(FogLurkerEntity entity, float limbSwing, float limbSwingAmount, float partialTick) {
        copyState();
        builtIn.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
    }

    @Override
    public void setupAnim(FogLurkerEntity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        copyState();
        boolean frozen = e.clientFrozenAt >= 0; // (a frozen figure: no breathing, no sway, nothing moves)
        if (!usingGeo()) {
            builtIn.setupAnim(e, frozen ? 0F : limbSwing, frozen ? 0F : limbSwingAmount, frozen ? 0F : ageInTicks, netHeadYaw, headPitch);
            return;
        }
        float partial = frozen ? 0F : ageInTicks - e.tickCount;
        in.age = frozen ? 0F : ageInTicks;
        in.time = frozen ? e.clientFrozenAt : e.level().getGameTime() + partial;
        in.seed = e.getId();
        in.x = Mth.lerp(partial, e.xo, e.getX());
        in.z = Mth.lerp(partial, e.zo, e.getZ());
        in.bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        in.headYaw = netHeadYaw;
        in.headPitch = headPitch;
        in.attack = this.attackTime;
        in.hurt = e.hurtTime > 0 ? Mth.clamp(1F - (e.hurtTime - partial) / Math.max(1, e.hurtDuration), 0F, 1F) : -1F;
        in.death = e.deathTime > 0 ? Math.min(1F, (e.deathTime + partial) / 20F) : -1F;
        in.stand = e.standProgress(partial);
        in.upright = e.uprightProgress(partial);
        in.kick = e.kickProgress(partial);
        in.dig = e.isFlopped() ? e.flopProgress(partial) : -1F;
        in.scream = e.screamProgress(partial);
        in.lowCeiling = lowCeiling(e);
        in.leapCrouch = e.leapCrouchProgress(partial);
        in.leapAir = e.leapAirSeconds(partial);
        in.leapLand = e.leapLandProgress(partial);
        in.knock = e.knockProgress(partial);
        in.act = e.getAct();
        in.frozen = frozen;
        in.enraged = e.isEnraged();
        in.headSpin = e.headSpinProgress(partial);
        in.inWater = e.isInWater();
        in.onGround = e.onGround();
        in.y = Mth.lerp(partial, e.yo, e.getY());
        in.cling = e.clingAngle(partial);
        in.dancing = e.isDancing();
        in.danceTime = in.dancing ? e.danceTime(partial) : 0F;
        in.aggressive = e.isAggressive();
        in.hanging = e.isHanging();
        in.lying = e.isLying();
        in.detail = detail;
        if (!(e.rigState instanceof BigLurkerRig.Smooth)) {
            e.rigState = new BigLurkerRig.Smooth();
        }
        rig.animate(in, (BigLurkerRig.Smooth) e.rigState);
    }

    /** Something solid just over its back (two blocks up): it flattens itself and crawls under. */
    static boolean lowCeiling(FogLurkerEntity e) {
        if (e.isHanging() || e.isStanding() || e.isUpright() || e.clingAngle(1F) > 5F) {
            return false; // (under a branch, risen, or on a wall or ceiling: not crawling under anything)
        }
        net.minecraft.core.BlockPos above = net.minecraft.core.BlockPos.containing(e.getX(), e.getY() + 2.05, e.getZ());
        return !e.level().getBlockState(above).getCollisionShape(e.level(), above).isEmpty();
    }

    private void copyState() {
        builtIn.attackTime = this.attackTime;
        builtIn.riding = this.riding;
        builtIn.young = this.young;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        if (usingGeo()) {
            geo.render(stack, buffer, light, overlay, r, g, b, a, GeoBody.Pass.ALL, detail);
        } else {
            builtIn.renderToBuffer(stack, buffer, light, overlay, r, g, b, a);
        }
    }

    /** The glowing eyes: only the head of the GeckoLib body (the eyes texture is clear everywhere else). */
    public void renderEyes(PoseStack stack, VertexConsumer buffer, int light, int overlay) {
        renderEyes(stack, buffer, light, overlay, 1F, 1F, 1F);
    }

    /** The eyes, tinted (red while it is enraged). */
    public void renderEyes(PoseStack stack, VertexConsumer buffer, int light, int overlay, float r, float g, float b) {
        if (usingGeo()) {
            geo.render(stack, buffer, light, overlay, r, g, b, 1F, GeoBody.Pass.EYES, detail);
        } else {
            builtIn.renderToBuffer(stack, buffer, light, overlay, r, g, b, 1F);
        }
    }
}
