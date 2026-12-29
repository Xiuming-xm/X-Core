#version 150

uniform sampler2D Sampler0;
uniform vec2 Dir;

in vec2 vUv;
out vec4 fragColor;

void main() {
    vec4 sum = texture(Sampler0, vUv) * 0.227027;
    sum += texture(Sampler0, vUv + Dir * 1.3846) * 0.316216;
    sum += texture(Sampler0, vUv - Dir * 1.3846) * 0.316216;
    sum += texture(Sampler0, vUv + Dir * 3.2308) * 0.070270;
    sum += texture(Sampler0, vUv - Dir * 3.2308) * 0.070270;
    fragColor = sum;
}
