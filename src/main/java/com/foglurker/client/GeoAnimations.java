package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads a GeckoLib (Bedrock) animation file and plays it on a skeleton: rotation keyframes in degrees and position
 * keyframes in pixels per bone, relative to its rest pose, linear or Catmull-Rom between keys, exactly as GeckoLib and
 * Blockbench read them. The files are made by tools/geckolib/big_lurker_anims.py.
 *
 * <p>The game plays them with its own controller (BigLurkerRig) rather than GeckoLib's: it blends many of them at
 * once, plays the walks by distance travelled, and still works the same on every GeckoLib version this mod supports.
 */
public final class GeoAnimations {
    /** One animation, ready to sample: per bone, key times and values (x y z per key; rotations in radians). */
    public static final class Anim {
        public final String name;
        public final float length;
        public final boolean loop;
        /** For walks: model pixels travelled in one cycle (0 for the rest). */
        public final float cycleDistance;
        final float[][] rotTimes;
        final float[][] rotValues;
        final float[][] posTimes;
        final float[][] posValues;
        final boolean[] smooth;

        Anim(String name, float length, boolean loop, float cycleDistance, int bones) {
            this.name = name;
            this.length = length;
            this.loop = loop;
            this.cycleDistance = cycleDistance;
            this.rotTimes = new float[bones][];
            this.rotValues = new float[bones][];
            this.posTimes = new float[bones][];
            this.posValues = new float[bones][];
            this.smooth = new boolean[bones];
        }

        /**
         * Adds this animation at time {@code t} (seconds), times {@code weight}, into {@code out}: six numbers per bone
         * (x y z rotation in radians, then x y z offset in model pixels, y down).
         */
        public void sample(float t, float weight, float[] out) {
            if (weight <= 0F) {
                return;
            }
            float time = loop && length > 0 ? ((t % length) + length) % length : Math.max(0F, Math.min(t, length));
            for (int b = 0; b < rotTimes.length; b++) {
                if (rotTimes[b] != null) {
                    add(rotTimes[b], rotValues[b], time, smooth[b], weight, out, b * 6);
                }
                if (posTimes[b] != null) {
                    add(posTimes[b], posValues[b], time, smooth[b], weight, out, b * 6 + 3);
                }
            }
        }

        /** Whether this animation moves the bone's rotation (an overlay leaves the bones it does not key alone). */
        public boolean keysRotation(int bone) {
            return rotTimes[bone] != null;
        }

        /** Whether this animation moves the bone's position. */
        public boolean keysPosition(int bone) {
            return posTimes[bone] != null;
        }

        private static void add(float[] times, float[] values, float t, boolean smooth, float w, float[] out, int at) {
            int n = times.length;
            if (n == 1 || t <= times[0]) {
                for (int c = 0; c < 3; c++) {
                    out[at + c] += values[c] * w;
                }
                return;
            }
            if (t >= times[n - 1]) {
                for (int c = 0; c < 3; c++) {
                    out[at + c] += values[(n - 1) * 3 + c] * w;
                }
                return;
            }
            int k = 0;
            while (k < n - 2 && times[k + 1] < t) {
                k++;
            }
            float u = (t - times[k]) / Math.max(1e-6F, times[k + 1] - times[k]);
            int k0 = Math.max(0, k - 1);
            int k3 = Math.min(n - 1, k + 2);
            for (int c = 0; c < 3; c++) {
                float p1 = values[k * 3 + c];
                float p2 = values[(k + 1) * 3 + c];
                float v;
                if (smooth) { // Catmull-Rom through the keys
                    float p0 = values[k0 * 3 + c];
                    float p3 = values[k3 * 3 + c];
                    v = 0.5F * (2 * p1 + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u + (-p0 + 3 * p1 - 3 * p2 + p3) * u * u * u);
                } else {
                    v = p1 + (p2 - p1) * u;
                }
                out[at + c] += v * w;
            }
        }
    }

    /** A loaded file: its animations by short name ("walk"), and anything else it says about the model. */
    public record Library(Map<String, Anim> anims, float standHeight) {
        public Anim get(String name) {
            return anims.get(name);
        }
    }

    private GeoAnimations() {
    }

    /** Loads the first of {@code paths} that exists; null (and one warning) if none can be read. */
    public static Library load(List<ResourceLocation> paths, String[] bones) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < bones.length; i++) {
            index.put(bones[i], i);
        }
        for (ResourceLocation path : paths) {
            try {
                Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(path);
                if (res.isEmpty()) {
                    continue;
                }
                try (InputStream in = res.get().open()) {
                    return parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(), index, bones.length);
                }
            } catch (Exception e) {
                FogLurkerMod.LOGGER.warn("Fog Lurker: could not read the animations {}: {}", path, e.toString());
            }
        }
        FogLurkerMod.LOGGER.warn("Fog Lurker: no animation file found at {}", paths);
        return null;
    }

    static Library parse(JsonObject doc, Map<String, Integer> index, int bones) {
        Map<String, Anim> out = new HashMap<>();
        JsonObject anims = doc.getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> e : anims.entrySet()) {
            String full = e.getKey();
            String name = full.substring(full.lastIndexOf('.') + 1);
            JsonObject a = e.getValue().getAsJsonObject();
            boolean loop = a.has("loop") && a.get("loop").isJsonPrimitive()
                    && ("loop".equals(a.get("loop").getAsString()) || "true".equals(a.get("loop").getAsString()));
            float length = a.has("animation_length") ? a.get("animation_length").getAsFloat() : 0F;
            float cycle = a.has("foglurker:cycle_distance") ? a.get("foglurker:cycle_distance").getAsFloat() : 0F;
            Anim anim = new Anim(name, length, loop, cycle, bones);
            if (a.has("bones")) {
                for (Map.Entry<String, JsonElement> b : a.getAsJsonObject("bones").entrySet()) {
                    Integer i = index.get(b.getKey());
                    if (i == null) {
                        continue; // (a bone the skeleton does not have)
                    }
                    JsonObject channels = b.getValue().getAsJsonObject();
                    if (channels.has("rotation")) {
                        float[][] tv = keys(channels.get("rotation"), true, anim, i);
                        anim.rotTimes[i] = tv[0];
                        anim.rotValues[i] = tv[1];
                    }
                    if (channels.has("position")) {
                        float[][] tv = keys(channels.get("position"), false, anim, i);
                        anim.posTimes[i] = tv[0];
                        anim.posValues[i] = tv[1];
                    }
                }
            }
            out.put(name, anim);
        }
        float stand = doc.has("foglurker:stand_height") ? doc.get("foglurker:stand_height").getAsFloat() : 0F;
        return new Library(out, stand);
    }

    /** Keyframes: {"0.25": {"vector": [x, y, z], "lerp_mode": ...}}, or just {"0.25": [x, y, z]}, or one [x, y, z]. */
    private static float[][] keys(JsonElement channel, boolean rotation, Anim anim, int bone) {
        List<float[]> list = new ArrayList<>();
        if (channel.isJsonArray()) {
            list.add(new float[]{0F, num(channel, 0), num(channel, 1), num(channel, 2)});
        } else {
            for (Map.Entry<String, JsonElement> k : channel.getAsJsonObject().entrySet()) {
                JsonElement v = k.getValue();
                if (v.isJsonObject()) {
                    JsonObject o = v.getAsJsonObject();
                    if (o.has("lerp_mode") && "catmullrom".equals(o.get("lerp_mode").getAsString())) {
                        anim.smooth[bone] = true;
                    }
                    v = o.has("vector") ? o.get("vector") : o.has("post") ? o.get("post") : o.get("pre");
                }
                list.add(new float[]{Float.parseFloat(k.getKey()), num(v, 0), num(v, 1), num(v, 2)});
            }
        }
        list.sort((x, y) -> Float.compare(x[0], y[0]));
        float[] times = new float[list.size()];
        float[] values = new float[list.size() * 3];
        for (int i = 0; i < times.length; i++) {
            float[] k = list.get(i);
            times[i] = k[0];
            if (rotation) {
                values[i * 3] = (float) Math.toRadians(k[1]);
                values[i * 3 + 1] = (float) Math.toRadians(k[2]);
                values[i * 3 + 2] = (float) Math.toRadians(k[3]);
            } else { // (the file's y is up; the model's is down)
                values[i * 3] = k[1];
                values[i * 3 + 1] = -k[2];
                values[i * 3 + 2] = k[3];
            }
        }
        return new float[][]{times, values};
    }

    private static float num(JsonElement v, int i) {
        JsonElement e = v.isJsonArray() ? v.getAsJsonArray().get(i) : v;
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsFloat() : 0F; // (Molang text is not used here)
    }
}
