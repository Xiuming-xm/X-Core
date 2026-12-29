#version 330

in vec4 vColor;
in vec2 vUv;
flat in vec2 vSize;
flat in float vRadius;
flat in float vThickness;
flat in int vPrimitive;

out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 hs, float r) {
    vec2 q = abs(p) - (hs - vec2(r));
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    vec2 hs = vSize * 0.5;
    vec2 p = (vUv - 0.5) * vSize;

    float d;
    if (vPrimitive == 1) {

        d = length(p) - vRadius;
    } else {

        d = sdRoundBox(p, hs, min(vRadius, min(hs.x, hs.y)));
    }

    float aa = max(fwidth(d), 0.0015);
    float outer = 1.0 - smoothstep(-aa, aa, d);
    float alpha = outer;

    if (vThickness > 0.0) {
        float inner = 1.0 - smoothstep(-aa, aa, d + vThickness);
        alpha = outer - inner;
    }

    if (alpha <= 0.002) {
        discard;
    }

    fragColor = vec4(vColor.rgb, vColor.a * alpha);
}
