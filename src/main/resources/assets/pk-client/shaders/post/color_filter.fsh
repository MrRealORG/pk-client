#version 150

// PK Client colour filter: 3x3 colour matrix, then saturation, contrast and brightness.
uniform sampler2D InSampler;

uniform float M0;
uniform float M1;
uniform float M2;
uniform float M3;
uniform float M4;
uniform float M5;
uniform float M6;
uniform float M7;
uniform float M8;
uniform float Saturation;
uniform float Contrast;
uniform float Brightness;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    c = vec3(dot(c, vec3(M0, M1, M2)), dot(c, vec3(M3, M4, M5)), dot(c, vec3(M6, M7, M8)));
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(luma), c, Saturation);
    c = (c - 0.5) * Contrast + 0.5;
    c = c * Brightness;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
