#ifndef BIOMORPHOSIS_GUI_DEFORMATIONS
#define BIOMORPHOSIS_GUI_DEFORMATIONS

const float GUI_PI = 3.141592653589793;

vec2 guiBreathing(vec2 p, vec2 size, float amplitude, float phase, float spatialPhase) {
    float unit = max(min(size.x, size.y), 0.001);
    vec2 q = (p - size * 0.5) / unit;
    vec2 wave = vec2(sin(phase + q.y * spatialPhase), sin(phase + q.x * spatialPhase + 0.7));
    return wave * (0.35 + abs(q) * 0.4) * amplitude * unit;
}

vec2 guiMuscleContraction(vec2 p, vec2 centre, float strength, float radius, vec2 axes) {
    vec2 delta = p - centre;
    float weight = exp(-dot(delta, delta) / max(radius * radius, 0.001));
    return -delta * strength * weight * axes;
}

vec2 guiSurfaceRipple(vec2 p, vec2 centre, float age, float amplitude,
                      float speed, float radius, float wavelength, float decay) {
    vec2 delta = p - centre;
    float distance = length(delta);
    float band = (distance - speed * age) / max(wavelength, 0.001);
    float lifetime = (radius + wavelength * 2.0) / max(speed, 0.001);
    float envelope = exp(-band * band * 1.5) * exp(-age * decay);
    envelope *= (1.0 - exp(-age * 18.0)) * (1.0 - smoothstep(0.0, radius, distance));
    envelope *= 1.0 - smoothstep(lifetime * 0.75, lifetime, age);
    return delta / max(distance, 0.001) * sin(band * 2.0 * GUI_PI) * amplitude * envelope;
}

vec2 guiSineDisplacement(vec2 p, vec2 direction, vec2 waveVector, float amplitude, float phase) {
    return direction * sin(dot(p, waveVector) + phase) * amplitude;
}
#endif

