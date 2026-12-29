#version 150

uniform sampler2D WallDepth;
uniform float Pulse;
uniform int DepthSample;

in vec4 vColor;

out vec4 fragColor;

void main() {
    if (DepthSample != 0) {
        float wall = texelFetch(WallDepth, ivec2(gl_FragCoord.xy), 0).r;

        if (gl_FragCoord.z > wall + 0.00002) {
            discard;
        }
    }

    fragColor = vec4(vColor.rgb, min(1.0, vColor.a * Pulse));
}
