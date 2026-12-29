#version 330

#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

out vec4 vColor;
out vec2 vUv;
flat out vec2 vSize;
flat out float vRadius;
flat out float vThickness;
flat out int vPrimitive;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vUv = UV0;
    vSize = vec2(UV1);

    int packed = UV2.y;
    vPrimitive = packed >> 14;
    vThickness = float(packed & 16383) / 16.0;
    vRadius = float(UV2.x) / 16.0;
}
