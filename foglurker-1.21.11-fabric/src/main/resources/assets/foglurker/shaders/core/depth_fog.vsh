#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Fog Lurker's own fog: a quad over the whole view, on the plane one block in front of the camera. Its corners carry the
// direction of the view ray (camera-relative, world axes), so each pixel knows which way it looks.
in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec3 ray;
out vec2 fogRange;
out vec4 fogColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    ray = Position;
    fogRange = UV0;
    fogColor = Color;
}
