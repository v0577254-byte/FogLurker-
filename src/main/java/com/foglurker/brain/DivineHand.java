package com.foglurker.brain;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * One of the hands that come down through the clouds (see {@link DivineIntervention}): a jointed rig of block displays.
 * A sleeve of light with a gold cuff, the palm and the ball of the thumb, four fingers of three joints each with a
 * knuckle and a nail, and a thumb of three joints. Every bone turns about its own joint, so the fingers really curl
 * round what they hold.
 *
 * <p>Hand space, before {@link DivineIntervention}'s scale: the wrist at the origin, the fingers pointing down (-y), the
 * palm facing +z, the thumb on the +x side. A finger curls towards the palm. Bone names match the animation kit's.
 */
public final class DivineHand {
    /** One box of the hand. {@code parent}: the bone it hangs from (-1: the wrist). {@code joint}: where it turns, in its
     * parent's space. {@code min}/{@code size}: the box, from its own joint. */
    public record Bone(String name, int parent, Vector3f joint, Vector3f min, Vector3f size, BlockState block) {
    }

    /** A pose: how far each bone is turned (degrees about x, y, z, applied z then y then x), and the wrist's own turn. */
    public static final class Pose {
        public final float[][] rot;

        Pose(int bones) {
            rot = new float[bones][3];
        }
    }

    public static final List<Bone> BONES = new ArrayList<>();
    static final int FINGERS = 4;
    /** Index of each finger's first joint (then its middle and tip follow), and the thumb's. */
    static final int[] FINGER_BASE = new int[FINGERS];
    static int thumbBase;

    private static final BlockState SKIN = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState NAIL = Blocks.CALCITE.defaultBlockState();
    private static final BlockState SLEEVE = Blocks.WHITE_WOOL.defaultBlockState();
    private static final BlockState CUFF = Blocks.GOLD_BLOCK.defaultBlockState();

    static {
        add("sleeve", -1, v(0, 0, 0), v(-1.45F, 0.35F, -0.65F), v(2.9F, 5.0F, 1.3F), SLEEVE);
        add("cuff", -1, v(0, 0, 0), v(-1.6F, -0.05F, -0.75F), v(3.2F, 0.5F, 1.5F), CUFF);
        add("palm", -1, v(0, 0, 0), v(-1.5F, -3.2F, -0.5F), v(3.0F, 3.25F, 1.0F), SKIN);
        add("palm_pad", 2, v(0, 0, 0), v(0.45F, -2.4F, 0.2F), v(1.0F, 1.8F, 0.45F), SKIN); // the ball of the thumb
        // Fingers: pinky (-x) to index (+x), the middle one lowest and longest.
        float[] xs = {-1.12F, -0.38F, 0.36F, 1.08F};
        float[] ws = {0.52F, 0.62F, 0.66F, 0.62F};
        float[] knuckleY = {-2.95F, -3.15F, -3.25F, -3.15F};
        float[][] lens = {{0.8F, 0.6F, 0.5F}, {1.05F, 0.8F, 0.6F}, {1.1F, 0.85F, 0.65F}, {1.0F, 0.75F, 0.6F}};
        String[] names = {"pinky", "ring", "middle", "index"};
        for (int f = 0; f < FINGERS; f++) {
            float w = ws[f];
            float d = 0.8F * w / 0.62F;
            FINGER_BASE[f] = BONES.size();
            int parent = 2; // the palm
            Vector3f joint = v(xs[f], knuckleY[f], 0);
            for (int s = 0; s < 3; s++) {
                float len = lens[f][s];
                float taper = 1F - 0.08F * s;
                add(names[f] + "_" + (s + 1), parent, joint, v(-w * taper / 2, -len, -d * taper / 2), v(w * taper, len, d * taper), SKIN);
                parent = BONES.size() - 1;
                joint = v(0, -len, 0);
            }
        }
        thumbBase = BONES.size();
        add("thumb_1", 2, v(1.35F, -0.9F, 0.25F), v(-0.38F, -1.0F, -0.38F), v(0.76F, 1.0F, 0.76F), SKIN);
        add("thumb_2", thumbBase, v(0, -1.0F, 0), v(-0.34F, -0.8F, -0.34F), v(0.68F, 0.8F, 0.68F), SKIN);
        add("thumb_3", thumbBase + 1, v(0, -0.8F, 0), v(-0.3F, -0.62F, -0.3F), v(0.6F, 0.62F, 0.6F), SKIN);
        // Knuckles on the back of the hand, and nails on the back of every tip (the back is -z).
        for (int f = 0; f < FINGERS; f++) {
            int first = FINGER_BASE[f];
            Bone b = BONES.get(first);
            float w = b.size().x();
            float back = b.min().z();
            add(names[f] + "_knuckle", first, v(0, 0, 0), v(-w * 0.4F, -0.28F, back - 0.1F), v(w * 0.8F, 0.4F, 0.14F), SKIN);
            Bone tip = BONES.get(first + 2);
            add(names[f] + "_nail", first + 2, v(0, 0, 0), v(-tip.size().x() * 0.36F, -tip.size().y() * 0.92F, tip.min().z() - 0.06F),
                    v(tip.size().x() * 0.72F, tip.size().y() * 0.55F, 0.08F), NAIL);
        }
        Bone tTip = BONES.get(thumbBase + 2);
        add("thumb_nail", thumbBase + 2, v(0, 0, 0), v(-tTip.size().x() * 0.36F, -tTip.size().y() * 0.92F, tTip.min().z() - 0.06F),
                v(tTip.size().x() * 0.72F, tTip.size().y() * 0.55F, 0.08F), NAIL);
    }

    private static void add(String name, int parent, Vector3f joint, Vector3f min, Vector3f size, BlockState block) {
        BONES.add(new Bone(name, parent, joint, min, size, block));
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private DivineHand() {
    }

    public static Pose newPose() {
        return new Pose(BONES.size());
    }

    // =================================================================== the gestures

    /**
     * The fingers' curl (degrees, towards the palm; negative bends them back), each finger on its own, the spread
     * between them, the thumb's curl and how far it swings across the palm.
     */
    public static Pose gesture(float[] curl, float spread, float thumbCurl, float thumbAcross) {
        Pose p = newPose();
        for (int f = 0; f < FINGERS; f++) {
            int b = FINGER_BASE[f];
            float c = curl[f];
            // The first joint takes a little less than the others, the tip a little less again: a natural curl.
            p.rot[b][0] = -c * 0.85F;
            p.rot[b + 1][0] = -c * 1.05F;
            p.rot[b + 2][0] = -c * 0.8F;
            p.rot[b][2] = (f - 1.5F) * spread / 1.5F; // fanned out from the middle
        }
        p.rot[thumbBase][2] = 35F - thumbAcross;       // out to the side, then across the palm
        p.rot[thumbBase][0] = -thumbAcross * 0.6F;
        p.rot[thumbBase + 1][0] = -thumbCurl * 0.8F;
        p.rot[thumbBase + 2][0] = -thumbCurl;
        return p;
    }

    public static Pose open(float spread) {
        return gesture(new float[]{-4, -4, -4, -4}, spread, 0, 0);
    }

    public static Pose fist() {
        return gesture(new float[]{100, 100, 100, 100}, 0, 75, 55);
    }

    /** {@code a} towards {@code b} by k (0..1), bone by bone. */
    public static Pose mix(Pose a, Pose b, float k) {
        k = Math.max(0F, Math.min(1F, k));
        Pose p = newPose();
        for (int i = 0; i < p.rot.length; i++) {
            for (int j = 0; j < 3; j++) {
                p.rot[i][j] = a.rot[i][j] + (b.rot[i][j] - a.rot[i][j]) * k;
            }
        }
        return p;
    }

    // =================================================================== into the world

    /** Where one box ends up: its corner, its turn and its size (in hand units, before the scale). */
    public record Placed(Vector3f corner, Quaternionf rot, Vector3f size) {
    }

    /**
     * Every bone's box placed in hand space, for this pose and this turn of the whole hand (degrees: pitch about x, yaw
     * about y, roll about z).
     */
    public static List<Placed> place(Pose pose, float pitch, float yaw, float roll) {
        return place(pose, pitch, yaw, roll, false);
    }

    /**
     * {@code mirror}: a left hand (the rig mirrored across x, the thumb on the other side). A reflection is no turn, so
     * each box is turned the mirrored way and moved by its own width instead of being flipped.
     */
    public static List<Placed> place(Pose pose, float pitch, float yaw, float roll, boolean mirror) {
        List<Placed> right = placeRight(pose, pitch, yaw, roll); // (the left hand: this, reflected)
        if (!mirror) {
            return right;
        }
        List<Placed> out = new ArrayList<>(right.size());
        for (Placed p : right) {
            Quaternionf q = new Quaternionf(p.rot().x(), -p.rot().y(), -p.rot().z(), p.rot().w());
            Vector3f corner = new Vector3f(-p.corner().x(), p.corner().y(), p.corner().z())
                    .sub(q.transform(new Vector3f(p.size().x(), 0, 0)));
            out.add(new Placed(corner, q, p.size()));
        }
        return out;
    }

    private static List<Placed> placeRight(Pose pose, float pitch, float yaw, float roll) {
        List<Placed> out = new ArrayList<>(BONES.size());
        Vector3f[] jointAt = new Vector3f[BONES.size()];
        Quaternionf[] turned = new Quaternionf[BONES.size()];
        Quaternionf wrist = new Quaternionf().rotateY((float) Math.toRadians(yaw)).rotateX((float) Math.toRadians(pitch))
                .rotateZ((float) Math.toRadians(roll));
        for (int i = 0; i < BONES.size(); i++) {
            Bone b = BONES.get(i);
            Quaternionf parentRot = b.parent() < 0 ? wrist : turned[b.parent()];
            Vector3f parentAt = b.parent() < 0 ? new Vector3f() : jointAt[b.parent()];
            Vector3f at = parentRot.transform(new Vector3f(b.joint())).add(parentAt);
            float[] r = pose.rot[i];
            Quaternionf q = new Quaternionf(parentRot).rotateX((float) Math.toRadians(r[0])).rotateY((float) Math.toRadians(r[1]))
                    .rotateZ((float) Math.toRadians(r[2]));
            jointAt[i] = at;
            turned[i] = q;
            Vector3f corner = q.transform(new Vector3f(b.min())).add(at);
            out.add(new Placed(corner, q, new Vector3f(b.size())));
        }
        return out;
    }
}
