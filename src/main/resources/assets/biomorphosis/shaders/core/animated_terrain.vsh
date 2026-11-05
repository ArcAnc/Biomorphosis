#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>
#moj_import <biomorphosis:terrain_animation.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;
in uint BlockSeed;
in vec4 SpriteBounds;

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform float GameTime;
uniform int AnimationDay;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoordA;
out vec2 texCoordB;
flat out float frameBlend;
flat out uint animationSeed;

void main() {
    vec3 pos = Position + ChunkOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = Color * minecraft_sample_lightmap(Sampler2, UV2);

    float timeInDay = GameTime * 1200.0;
    float cycleFloat = timeInDay / CYCLE_DURATION;
    uint cycle = uint(AnimationDay) * CYCLES_PER_DAY + uint(floor(cycleFloat));
    float cycleTime = fract(cycleFloat) * CYCLE_DURATION;
    float frameFloat = framePositionInCycle(cycleTime);
    uint frameA = uint(floor(frameFloat));
    uint variantA = variantForCycle(BlockSeed, cycle);
    uint frameB = frameA + 1u;
    uint variantB = variantA;
    if (frameB == FRAME_COUNT) {
        frameB = 0u;
        variantB = variantForCycle(BlockSeed, cycle + 1u);
    }

    vec2 localUv = (UV0 - SpriteBounds.xy) / (SpriteBounds.zw - SpriteBounds.xy);
    vec2 atlasSize = vec2(textureSize(Sampler0, 0));
    texCoordA = animationCellUv(localUv, SpriteBounds, variantA, frameA, atlasSize);
    texCoordB = animationCellUv(localUv, SpriteBounds, variantB, frameB, atlasSize);
    frameBlend = fract(frameFloat);
    animationSeed = BlockSeed;
}
