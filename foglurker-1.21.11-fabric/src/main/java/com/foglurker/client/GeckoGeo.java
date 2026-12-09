package com.foglurker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.GeoQuad;
import software.bernie.geckolib.cache.model.GeoVertex;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;

import java.util.ArrayList;
import java.util.List;

/**
 * The only class that uses GeckoLib (5 here): reads its baked models into plain {@link GeoBody.Raw} data. Its GeckoLib
 * types are only resolved when a method runs, and nothing calls them unless GeckoLib is installed. GeckoLib 5 keys its
 * models without folder and suffix: assets/foglurker/geckolib/models/big_lurker.geo.json is foglurker:big_lurker.
 */
final class GeckoGeo {
    static final boolean INSTALLED = isInstalled();

    private GeckoGeo() {
    }

    private static boolean isInstalled() {
        try {
            return FabricLoader.getInstance().isModLoaded("geckolib");
        } catch (Throwable t) {
            return false;
        }
    }

    /** GeckoLib's baked model, or null when it has none by that name. */
    static Object baked(Identifier id) {
        return GeckoLibResources.getBakedModels().cache().get(id);
    }

    static GeoBody.Raw[] read(Object baked) {
        GeoBone[] top = ((BakedGeoModel) baked).topLevelBones();
        GeoBody.Raw[] out = new GeoBody.Raw[top.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = read(top[i]);
        }
        return out;
    }

    private static GeoBody.Raw read(GeoBone bone) {
        List<Float> corners = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        PoseStack box = new PoseStack();
        GeoCube[] cubes = bone instanceof CuboidGeoBone cuboid ? cuboid.cubes : new GeoCube[0];
        for (GeoCube cube : cubes) {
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
                Vector3f n = box.last().normal().transform(new Vector3f(quad.normalX(), quad.normalY(), quad.normalZ()));
                normals.add(n.x());
                normals.add(n.y());
                normals.add(n.z());
                for (GeoVertex v : quad.vertices()) {
                    Vector3f p = box.last().pose().transformPosition(new Vector3f(v.posX(), v.posY(), v.posZ()));
                    corners.add(p.x());
                    corners.add(p.y());
                    corners.add(p.z());
                    corners.add(v.texU());
                    corners.add(v.texV());
                }
            }
            box.popPose();
        }
        GeoBone[] kids = bone.children();
        GeoBody.Raw[] children = new GeoBody.Raw[kids.length];
        for (int i = 0; i < children.length; i++) {
            children[i] = read(kids[i]);
        }
        return new GeoBody.Raw(bone.name(), bone.pivotX(), bone.pivotY(), bone.pivotZ(), bone.baseRotX(), bone.baseRotY(),
                bone.baseRotZ(), floats(corners), floats(normals), children);
    }

    private static float[] floats(List<Float> list) {
        float[] out = new float[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }
}
