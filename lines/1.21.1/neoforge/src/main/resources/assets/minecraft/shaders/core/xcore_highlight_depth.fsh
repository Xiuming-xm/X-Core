#version 150

uniform sampler2D WallDepth;

in vec4 vColor;

out vec4 fragColor;

void main() {
    float wall = texelFetch(WallDepth, ivec2(gl_FragCoord.xy), 0).r;

    if (gl_FragCoord.z > wall + 0.00002) {
        discard;
    }

    fragColor = vColor;
}
