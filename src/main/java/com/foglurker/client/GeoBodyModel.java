package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * The old crawler's body: its GeckoLib model (geo/fog_lurker.geo.json, the same shape) when GeckoLib works, posed by
 * {@code pose}'s animation code; otherwise {@code pose} itself, the built-in model, exactly as before.
 */
public class GeoBodyModel<M extends EntityModel<FogLurkerEntity>> extends EntityModel<FogLurkerEntity> {
    private final M pose;
    private final GeoBody geo;

    public GeoBodyModel(M pose, ModelPart root, String geoName) {
        this.pose = pose;
        this.geo = new GeoBody(FogLurkerMod.id("geo/" + geoName + ".geo.json"), root);
    }

    public M pose() {
        return pose;
    }

    @Override
    public void prepareMobModel(FogLurkerEntity entity, float limbSwing, float limbSwingAmount, float partialTick) {
        copyState();
        pose.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
    }

    @Override
    public void setupAnim(FogLurkerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        copyState();
        pose.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
    }

    private void copyState() {
        pose.attackTime = this.attackTime;
        pose.riding = this.riding;
        pose.young = this.young;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        if (geo.ready()) {
            geo.render(stack, buffer, light, overlay, r, g, b, a, GeoBody.Pass.ALL, true);
        } else {
            pose.renderToBuffer(stack, buffer, light, overlay, r, g, b, a);
        }
    }
}
