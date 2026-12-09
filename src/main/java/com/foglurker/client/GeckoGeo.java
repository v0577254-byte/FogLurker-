package com.foglurker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.util.ArrayList;
import java.util.List;

/**
 * The only class that uses GeckoLib (4.8 here): reads its baked models into plain {@link GeoBody.Raw} data. Its
 * GeckoLib types are only resolved when a method runs, and nothing calls them unless GeckoLib is installed.
 */
final class GeckoGeo {
    static final boolean INSTALLED = isInstalled();

    private GeckoGeo() {
    }

    private static boolean isInstalled() {
        try {
            return ModList.get() != null && ModList.get().isLoaded("geckolib");
        } catch (Throwable t) {
            return false;
        }
    }

    /** GeckoLib's baked model, or null when it has none by that name. */
    static Object baked(ResourceLocation id) {
        return GeckoLibCache.getBakedModels().get(id);
    }

    static GeoBody.Raw[] read(Object baked) {
        List<GeoBone> top = ((BakedGeoModel) baked).topLevelBones();
        GeoBody.Raw[] out = new GeoBody.Raw[top.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = read(top.get(i));
        }
        return out;
    }

    private static GeoBody.Raw read(GeoBone bone) {
        List<Float> corners = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        PoseStack box = new PoseStack();
        for (GeoCube cube : bone.getCubes()) {
            box.pushPose();
            if (cube.rotation().lengthSqr() > 0) { // (a box turned on its own: its rotation is put into its corners)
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
        List<GeoBone> kids = bone.getChildBones();
        GeoBody.Raw[] children = new GeoBody.Raw[kids.size()];
        for (int i = 0; i < children.length; i++) {
            children[i] = read(kids.get(i));
        }
        return new GeoBody.Raw(bone.getName(), bone.getPivotX(), bone.getPivotY(), bone.getPivotZ(), bone.getRotX(), bone.getRotY(),
                bone.getRotZ(), floats(corners), floats(normals), children);
    }

    private static float[] floats(List<Float> list) {
        float[] out = new float[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }
}
