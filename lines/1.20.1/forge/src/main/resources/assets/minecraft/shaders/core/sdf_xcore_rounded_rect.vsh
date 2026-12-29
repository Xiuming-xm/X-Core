#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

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

    int bits = UV2.y;
    vPrimitive = (bits >> 13) & 3;
    vThickness = float(bits & 8191) / 16.0;
    vRadius = float(UV2.x) / 16.0;
}
