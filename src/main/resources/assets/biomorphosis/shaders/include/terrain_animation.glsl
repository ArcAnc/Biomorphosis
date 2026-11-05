#ifndef BIOMORPHOSIS_TERRAIN_ANIMATION
#define BIOMORPHOSIS_TERRAIN_ANIMATION

const uint VARIANT_COUNT = 4u;
const uint FRAME_COUNT = 4u;
const float FRAME_DURATION = 1.0;
const float VARIANT_TRANSITION_DURATION = 2.0;
const float FRAME_TRANSITIONS_DURATION = float(FRAME_COUNT - 1u) * FRAME_DURATION;
const float CYCLE_DURATION = FRAME_TRANSITIONS_DURATION + VARIANT_TRANSITION_DURATION;
const uint CYCLES_PER_DAY = uint(1200.0 / CYCLE_DURATION);

uint animationHash(uint value) {
    value = (value ^ (value >> 16u)) * 0x7feb352du;
    value = (value ^ (value >> 15u)) * 0x846ca68bu;
    return value ^ (value >> 16u);
}

uint variantForCycle(uint seed, uint cycle) {
    uint firstVariant = animationHash(seed) % VARIANT_COUNT;
    return (firstVariant + cycle % VARIANT_COUNT) % VARIANT_COUNT;
}

float framePositionInCycle(float cycleTime) {
    if (cycleTime < FRAME_TRANSITIONS_DURATION) {
        return cycleTime / FRAME_DURATION;
    }
    return float(FRAME_COUNT - 1u)
        + (cycleTime - FRAME_TRANSITIONS_DURATION) / VARIANT_TRANSITION_DURATION;
}

vec2 animationCellUv(vec2 localUv, vec4 bounds, uint variant, uint frame, vec2 atlasSize) {
    vec2 cellSize = (bounds.zw - bounds.xy) / vec2(float(VARIANT_COUNT), float(FRAME_COUNT));
    vec2 start = bounds.xy + vec2(float(variant), float(frame)) * cellSize;
    vec2 inset = min(0.5 / atlasSize, cellSize * 0.5);
    return mix(start + inset, start + cellSize - inset, clamp(localUv, 0.0, 1.0));
}

#endif
