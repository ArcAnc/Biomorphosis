#version 150

#moj_import <fog.glsl>
#moj_import <biomorphosis:terrain_animation.glsl>

#define DEBUG_BLOCK_SEED 0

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
flat in uint animationSeed;

out vec4 fragColor;

void main() {
#if DEBUG_BLOCK_SEED
    uint hash = animationHash(animationSeed);
    fragColor = vec4(vec3(float(hash & 255u), float((hash >> 8u) & 255u),
                          float((hash >> 16u) & 255u)) / 255.0, 1.0);
#else
    vec4 a = texture(Sampler0, texCoordA);
    vec4 b = texture(Sampler0, texCoordB);
    vec4 color = mix(a, b, frameBlend) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
#endif
}
