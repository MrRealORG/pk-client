#version 150

// PK Client blur (original): one Kawase pass. Four bilinear taps on the diagonals at (Offset * Scale + 0.5)
// pixels; a few passes with growing offsets approximate a wide Gaussian for a fraction of the cost.
// Taps are clamped half a pixel inside the image, so the screen edges never pick up colour from the
// opposite edge (Minecraft's framebuffer textures repeat by default).
uniform sampler2D InSampler;
uniform float Offset;
uniform float Scale;
uniform float Dither;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

vec3 tap(vec2 uv) {
    return texture(InSampler, clamp(uv, oneTexel * 0.5, vec2(1.0) - oneTexel * 0.5)).rgb;
}

void main() {
    vec2 d = oneTexel * (Offset * Scale + 0.5);
    vec3 c = tap(texCoord + vec2(-d.x, -d.y))
           + tap(texCoord + vec2( d.x, -d.y))
           + tap(texCoord + vec2(-d.x,  d.y))
           + tap(texCoord + vec2( d.x,  d.y));
    c *= 0.25;
    // last pass: tiny ordered noise so dark blurred gradients don't band
    float n = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    c += Dither * (n - 0.5) / 255.0;
    fragColor = vec4(c, 1.0);
}
