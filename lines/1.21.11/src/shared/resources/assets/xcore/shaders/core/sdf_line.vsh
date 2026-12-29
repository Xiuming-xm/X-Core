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
flat out vec2 vDir;
flat out float vHalfLen;
flat out float vRadius;
flat out float vThickness;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vUv = UV0;
    float angle = radians(float(UV2.y) / 100.0);
    vDir = vec2(cos(angle), sin(angle));
    vHalfLen = float(UV1.x) / 16.0;
    vThickness = float(UV1.y) / 16.0;
    vRadius = float(UV2.x) / 16.0;
}
