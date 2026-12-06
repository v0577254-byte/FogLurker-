#version 330

#moj_import <minecraft:projection.glsl>

// Fog Lurker's own fog: drawn over the finished world when another mod has switched Minecraft's fog off.
// How far each pixel is comes from a copy of the depth buffer, so it is real distance fog, not a flat tint.
uniform sampler2D DepthSampler;

in vec3 ray;       // the view ray, scaled to reach the plane one block in front of the camera
in vec2 fogRange;  // where the fog starts and where nothing can be seen any more (blocks)
in vec4 fogColor;

out vec4 fragColor;

void main() {
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    float dist;
    if (depth >= 1.0) {
        // Nothing drawn here: the sky. Minecraft fogs its sky dome (16 blocks overhead) by distance too, so it stays
        // clear straight up and turns to fog toward the horizon.
        vec3 dir = normalize(ray);
        dist = dir.y > 0.001 ? 16.0 / dir.y : 1.0e6;
    } else {
        float ndcZ = depth * 2.0 - 1.0;
        float viewZ = ProjMat[3][2] / (ndcZ + ProjMat[2][2]); // how far in front of the camera (positive)
        dist = length(ray) * abs(viewZ);                       // along the ray, like Minecraft's own fog
    }
    float a = clamp((dist - fogRange.x) / max(fogRange.y - fogRange.x, 0.001), 0.0, 1.0) * fogColor.a;
    fragColor = vec4(fogColor.rgb, a);
}
