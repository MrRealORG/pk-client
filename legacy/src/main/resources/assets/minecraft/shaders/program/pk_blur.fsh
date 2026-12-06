#version 120
// PK Client menu blur (PK's own): one direction of a separable blur. Triangle-weighted taps (smoother than a box),
// sampled two texels at a time with linear filtering, clamped half a texel inside the frame so the edges never pull
// colour from the opposite side. Output alpha is 1.

uniform sampler2D DiffuseSampler;
varying vec2 texCoord;
varying vec2 oneTexel;
uniform vec2 BlurDir;
uniform float Radius;

vec3 tap(vec2 uv) {
    vec2 lo = oneTexel * 0.5;
    return texture2D(DiffuseSampler, clamp(uv, lo, vec2(1.0) - lo)).rgb;
}

void main() {
    float r = max(Radius, 1.0);
    vec3 sum = tap(texCoord);
    float total = 1.0;
    for (float i = 1.5; i <= 64.0; i += 2.0) {
        if (i > r) break;
        float w = 1.0 - i / (r + 1.0);
        vec2 off = oneTexel * BlurDir * i;
        sum += (tap(texCoord + off) + tap(texCoord - off)) * w;
        total += 2.0 * w;
    }
    gl_FragColor = vec4(sum / total, 1.0);
}
