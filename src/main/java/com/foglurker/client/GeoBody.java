package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.entity.FogLurkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * The creature's body as a GeckoLib model (assets/foglurker/geo/*.geo.json, made in Blender: tools/geckolib), moved
 * by the same animation code as before.
 *
 * <p>The old model ({@code pose}) is never drawn: its parts are only posed by its setupAnim (crawl, stand, hang, kick,
 * dance...), and each frame the GeckoLib bone of the same name is moved by as much as its part moved from its rest
 * pose. A bone added in Blender that the old model does not have simply stays where Blender put it. If the GeckoLib
 * file is missing (another mod broke it, a resource pack removed it), the old model is drawn instead.
 *
 * <p>GeckoLib's baked model is only read (copied into {@link Node}s when it is loaded), never changed, so the drawing
 * below is the same in every build whatever GeckoLib version it has.
 *
 * <p>Axes: the renderer has already turned the pose into the Java model's space (y down, scale -1, -1, 1); GeckoLib's
 * bones live in that space turned back (y up, x the other way), so a part's x and y rotation and its y offset change
 * sign on the way (see tools/geckolib/export_geo.py).
 */
public class GeoBody<M extends EntityModel<FogLurkerEntity>> extends EntityModel<FogLurkerEntity> {
    private static final Set<String> LIMBS = Set.of("right_arm", "left_arm", "right_leg", "left_leg");

    private final M pose;
    private final ModelPart root;
    private final ResourceLocation geo;
    private BakedGeoModel linkedTo;
    private Node[] nodes;
    private boolean warned;

    /**
     * One bone, copied out of GeckoLib: its pivot and rest rotation, its boxes as quads (x y z u v per corner, box
     * rotations already applied), the normal of each quad, and the old model's part that moves it (or null).
     */
    private record Node(ModelPart part, PartPose initial, float px, float py, float pz, float rx, float ry, float rz,
                        float[] corners, float[] normals, Node[] children) {
    }

    public GeoBody(M pose, ModelPart root, String geoName) {
        this.pose = pose;
        this.root = root;
        this.geo = FogLurkerMod.id("geo/" + geoName + ".geo.json");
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
        BakedGeoModel baked = GeckoLibCache.getBakedModels().get(geo);
        if (baked == null) {
            if (!warned) {
                warned = true;
                FogLurkerMod.LOGGER.warn("Fog Lurker: the GeckoLib model {} is missing; drawing the built-in model instead", geo);
            }
            pose.renderToBuffer(stack, buffer, light, overlay, r, g, b, a);
            return;
        }
        if (baked != linkedTo) { // (first use, or the resources were reloaded)
            List<Node> top = new ArrayList<>();
            for (GeoBone bone : baked.topLevelBones()) {
                top.add(node(bone, child(root, bone.getName()), LIMBS.contains(bone.getName()) ? bone.getName() : ""));
            }
            nodes = top.toArray(new Node[0]);
            linkedTo = baked;
        }
        stack.pushPose();
        stack.translate(0, 1.5, 0); // from the Java model's space to GeckoLib's (y up, ground at 0, x the other way)
        stack.scale(-1, -1, 1);
        for (Node n : nodes) {
            render(stack, buffer, n, light, overlay, r, g, b, a);
        }
        stack.popPose();
    }

    // ------------------------------------------------------------------ reading GeckoLib (the only version-specific part)

    private static Node node(GeoBone bone, ModelPart part, String limb) {
        List<Float> corners = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        PoseStack box = new PoseStack();
        for (GeoCube cube : bone.getCubes()) {
            box.pushPose();
            if (cube.rotation().lengthSqr() > 0) { // (a box turned on its own; the Fog Lurker's are not, but Blender may)
                box.translate(cube.pivot().x / 16F, cube.pivot().y / 16F, cube.pivot().z / 16F);
                box.mulPose(Axis.ZP.rotation((float) cube.rotation().z));
                box.mulPose(Axis.YP.rotation((float) cube.rotation().y));
                box.mulPose(Axis.XP.rotation((float) cube.rotation().x));
                box.translate(-cube.pivot().x / 16F, -cube.pivot().y / 16F, -cube.pivot().z / 16F);
            }
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue;
                }
                Vector3f n = box.last().normal().transform(new Vector3f(quad.normal()));
                normals.add(n.x());
                normals.add(n.y());
                normals.add(n.z());
                for (GeoVertex v : quad.vertices()) {
                    Vector3f p = box.last().pose().transformPosition(new Vector3f(v.position().x(), v.position().y(), v.position().z()));
                    corners.add(p.x());
                    corners.add(p.y());
                    corners.add(p.z());
                    corners.add(v.texU());
                    corners.add(v.texV());
                }
            }
            box.popPose();
        }
        List<Node> children = new ArrayList<>();
        for (GeoBone c : bone.getChildBones()) {
            children.add(node(c, part == null ? null : child(part, javaName(c.getName(), limb)), limb));
        }
        return new Node(part, part == null ? null : part.getInitialPose(), bone.getPivotX(), bone.getPivotY(), bone.getPivotZ(),
                bone.getRotX(), bone.getRotY(), bone.getRotZ(), floats(corners), floats(normals), children.toArray(new Node[0]));
    }

    // ------------------------------------------------------------------ drawing (the same in every build)

    private static float[] floats(List<Float> list) {
        float[] out = new float[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    /** right_arm_forearm -> forearm, right_arm_finger0_tip -> tip (the old model's names inside a limb). */
    static String javaName(String geoName, String limb) {
        String n = !limb.isEmpty() && geoName.startsWith(limb + "_") ? geoName.substring(limb.length() + 1) : geoName;
        return n.endsWith("_tip") ? "tip" : n;
    }

    private static ModelPart child(ModelPart parent, String name) {
        try {
            return parent.getChild(name);
        } catch (NoSuchElementException none) {
            return null; // (a bone made in Blender that the old model does not have: it is drawn, not animated)
        }
    }

    private static void render(PoseStack stack, VertexConsumer buffer, Node n, int light, int overlay, float r, float g, float b, float a) {
        ModelPart p = n.part();
        if (p != null && !p.visible) {
            return; // (hidden with everything on it, like a ModelPart)
        }
        float rx = n.rx();
        float ry = n.ry();
        float rz = n.rz();
        stack.pushPose();
        if (p != null) { // moved as far as its part moved from rest (see the class comment for the signs)
            PartPose i = n.initial();
            rx -= p.xRot - i.xRot;
            ry -= p.yRot - i.yRot;
            rz += p.zRot - i.zRot;
            stack.translate(-(p.x - i.x) / 16F, -(p.y - i.y) / 16F, (p.z - i.z) / 16F);
        }
        // As GeckoLib does it (RenderUtils.prepMatrixForBone): to the pivot, turned Z Y X, scaled, back.
        stack.translate(n.px() / 16F, n.py() / 16F, n.pz() / 16F);
        if (rz != 0F) {
            stack.mulPose(Axis.ZP.rotation(rz));
        }
        if (ry != 0F) {
            stack.mulPose(Axis.YP.rotation(ry));
        }
        if (rx != 0F) {
            stack.mulPose(Axis.XP.rotation(rx));
        }
        if (p != null) {
            stack.scale(p.xScale, p.yScale, p.zScale);
        }
        stack.translate(-n.px() / 16F, -n.py() / 16F, -n.pz() / 16F);
        if (p == null || !p.skipDraw) {
            Matrix4f pose = stack.last().pose();
            Matrix3f normal = stack.last().normal();
            float[] c = n.corners();
            float[] ns = n.normals();
            Vector3f pos = new Vector3f();
            Vector3f nn = new Vector3f();
            for (int q = 0; q < ns.length / 3; q++) {
                normal.transform(ns[q * 3], ns[q * 3 + 1], ns[q * 3 + 2], nn);
                for (int k = 0; k < 4; k++) {
                    int o = (q * 4 + k) * 5;
                    pose.transformPosition(c[o], c[o + 1], c[o + 2], pos);
                    buffer.vertex(pos.x(), pos.y(), pos.z(), r, g, b, a, c[o + 3], c[o + 4], overlay, light, nn.x(), nn.y(), nn.z());
                }
            }
        }
        for (Node child : n.children()) {
            render(stack, buffer, child, light, overlay, r, g, b, a);
        }
        stack.popPose();
    }
}
