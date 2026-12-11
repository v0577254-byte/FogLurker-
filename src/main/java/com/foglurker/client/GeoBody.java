package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Draws a GeckoLib model (made in Blender: tools/geckolib), posed by the parts of a Java skeleton of the same bone names:
 * each frame every GeckoLib bone is moved by as much as its part moved from its rest pose. A bone without a part simply
 * stays where Blender put it.
 *
 * <p>This class never touches GeckoLib itself ({@link GeckoGeo} does, only when GeckoLib is installed and works), so it
 * loads without GeckoLib. {@link #ready()} says whether there is a GeckoLib model to draw; when there is not (GeckoLib
 * missing or broken, the model file missing or removed by a resource pack), the callers draw the built-in model instead.
 *
 * <p>Axes: the renderer has already turned the pose into the Java model's space (y down, scale -1, -1, 1); GeckoLib's
 * bones live in that space turned back (y up, x the other way), so a part's x and y rotation and its x and y offset change
 * sign on the way (see tools/geckolib/check_geo.py).
 */
public final class GeoBody {
    private static final Set<String> LIMBS = Set.of("right_arm", "left_arm", "right_leg", "left_leg");
    private static boolean broken;
    /** Scratch vectors for {@link #render} (render thread only), so drawing allocates nothing per bone. */
    private static final Vector3f POS = new Vector3f();
    private static final Vector3f NORMAL = new Vector3f();

    /** What is drawn: everything, or only the bones that have eyes on them (the glowing eyes layer). */
    public enum Pass { ALL, EYES }

    private final ResourceLocation geo;
    private final ModelPart root;
    private Object linkedTo;
    private Node[] nodes;
    private int generation;
    private boolean warned;

    /** One bone as GeckoLib baked it: pivot, rest rotation, quads (x y z u v per corner) and one normal per quad. */
    public record Raw(String name, float px, float py, float pz, float rx, float ry, float rz, float[] corners, float[] normals,
                      Raw[] children) {
    }

    private record Node(Raw raw, ModelPart part, PartPose initial, boolean eyes, boolean fine, Node[] children) {
    }

    public GeoBody(ResourceLocation geo, ModelPart root) {
        this.geo = geo;
        this.root = root;
    }

    /** Goes up by one each time the GeckoLib model is (re)loaded. */
    public int generation() {
        return generation;
    }

    /** True when the GeckoLib model can be drawn this frame. */
    public boolean ready() {
        if (broken || !GeckoGeo.INSTALLED) {
            return false;
        }
        try {
            Object baked = GeckoGeo.baked(geo);
            if (baked == null) {
                if (!warned) {
                    warned = true;
                    FogLurkerMod.LOGGER.warn("Fog Lurker: the GeckoLib model {} is missing; drawing the built-in model instead", geo);
                }
                return false;
            }
            if (baked != linkedTo) { // (first use, or the resources were reloaded)
                Raw[] top = GeckoGeo.read(baked);
                Node[] linked = new Node[top.length];
                for (int i = 0; i < top.length; i++) {
                    linked[i] = link(top[i], child(root, top[i].name()), LIMBS.contains(top[i].name()) ? top[i].name() : "");
                }
                nodes = linked;
                linkedTo = baked;
                generation++;
            }
            return true;
        } catch (Throwable t) { // (GeckoLib missing a class or method we use, or any other failure: never again this run)
            broken = true;
            FogLurkerMod.LOGGER.warn("Fog Lurker: GeckoLib could not be used ({}); drawing the built-in models instead", t.toString());
            return false;
        }
    }

    private static Node link(Raw raw, ModelPart part, String limb) {
        Node[] kids = new Node[raw.children().length];
        for (int i = 0; i < kids.length; i++) {
            Raw c = raw.children()[i];
            kids[i] = link(c, part == null ? null : child(part, javaName(c.name(), limb)), limb);
        }
        String n = raw.name();
        return new Node(raw, part, part == null ? null : part.getInitialPose(), n.equals("head"),
                n.contains("finger") || n.contains("toe"), kids);
    }

    /** right_arm_forearm -> forearm, right_arm_finger0_tip -> tip (the old crawler's names inside a limb). */
    static String javaName(String geoName, String limb) {
        String n = !limb.isEmpty() && geoName.startsWith(limb + "_") ? geoName.substring(limb.length() + 1) : geoName;
        return n.endsWith("_tip") ? "tip" : n;
    }

    private static ModelPart child(ModelPart parent, String name) {
        try {
            return parent.getChild(name);
        } catch (NoSuchElementException none) {
            return null; // (a bone made in Blender that the Java skeleton does not have: it is drawn, not animated)
        }
    }

    /**
     * Draws the posed body ({@link #ready()} first). {@code detail} false leaves out fingers and toes (far away, where
     * they are a pixel or two: the creature keeps its shape and costs much less to draw).
     */
    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a,
                       Pass pass, boolean detail) {
        stack.pushPose();
        stack.translate(0, 1.5, 0); // from the Java model's space to GeckoLib's (y up, ground at 0, x the other way)
        stack.scale(-1, -1, 1);
        for (Node n : nodes) {
            render(stack, buffer, n, light, overlay, r, g, b, a, pass, detail);
        }
        stack.popPose();
    }

    private static void render(PoseStack stack, VertexConsumer buffer, Node n, int light, int overlay, float r, float g, float b,
                               float a, Pass pass, boolean detail) {
        ModelPart p = n.part();
        if (p != null && !p.visible || !detail && n.fine()) {
            return; // (hidden with everything on it, like a ModelPart)
        }
        Raw raw = n.raw();
        float rx = raw.rx();
        float ry = raw.ry();
        float rz = raw.rz();
        stack.pushPose();
        if (p != null) { // moved as far as its part moved from rest (see the class comment for the signs)
            PartPose i = n.initial();
            rx -= p.xRot - i.xRot;
            ry -= p.yRot - i.yRot;
            rz += p.zRot - i.zRot;
            stack.translate(-(p.x - i.x) / 16F, -(p.y - i.y) / 16F, (p.z - i.z) / 16F);
        }
        // As GeckoLib does it (RenderUtils.prepMatrixForBone): to the pivot, turned Z Y X, scaled, back.
        stack.translate(raw.px() / 16F, raw.py() / 16F, raw.pz() / 16F);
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
        stack.translate(-raw.px() / 16F, -raw.py() / 16F, -raw.pz() / 16F);
        if ((p == null || !p.skipDraw) && (pass == Pass.ALL || n.eyes())) {
            Matrix4f pose = stack.last().pose();
            Matrix3f normal = stack.last().normal();
            float[] c = raw.corners();
            float[] ns = raw.normals();
            Vector3f pos = POS;
            Vector3f nn = NORMAL;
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
            render(stack, buffer, child, light, overlay, r, g, b, a, pass, detail);
        }
        stack.popPose();
    }
}
