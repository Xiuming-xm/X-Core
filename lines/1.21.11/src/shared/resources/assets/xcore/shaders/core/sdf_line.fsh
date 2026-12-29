#version 330

in vec4 vColor;
in vec2 vUv;
flat in vec2 vDir;
flat in float vHalfLen;
flat in float vRadius;
flat in float vThickness;

out vec4 fragColor;

void main() {
    vec2 hs = vec2(vHalfLen + vRadius, vRadius);
    vec2 local = (vUv - 0.5) * 2.0 * hs;
    float t = clamp(dot(local, vDir), -vHalfLen, vHalfLen);
    float d = length(local - vDir * t) - vRadius;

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
