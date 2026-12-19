#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoordA;
in vec2 texCoordB;
flat in float frameBlend;

out vec4 fragColor;

void main() {
    vec4 a = texture(Sampler0, texCoordA);
    vec4 b = texture(Sampler0, texCoordB);
    vec4 color = mix(a, b, frameBlend) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
