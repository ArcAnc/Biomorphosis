#version 150
#moj_import <biomorphosis:gui_deformations.glsl>
in vec3 Position;
in vec2 UV0;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 SurfaceSize;
uniform vec2 SurfaceCurve;
uniform vec2 SurfaceLogicalSize;
uniform float SurfaceRelief;
uniform vec4 EffectCounts;
uniform vec4 Breathing[4];
uniform vec4 Muscles[4];
uniform vec4 MuscleAxes[4];
uniform vec4 Ripples[8];
uniform vec4 RippleShapes[8];
out vec2 texCoord;
out vec4 vertexColor;

float surfaceSinc(float angle) {
    if (abs(angle) < 0.001) {
        float squared = angle * angle;
        return 1.0 - squared / 6.0 + squared * squared / 120.0;
    }
    return sin(angle) / angle;
}

void main() {
    vec3 local = vec3(Position.xy * SurfaceSize, Position.z);
    bool vertical = SurfaceCurve.y > 0.5;
    float coordinate = vertical ? local.y : local.x;
    float angle = coordinate / (vertical ? SurfaceSize.y : SurfaceSize.x) * SurfaceCurve.x;
    float halfSinc = surfaceSinc(angle * 0.5);
    local.z += coordinate * angle * 0.5 * halfSinc * halfSinc;
    if (vertical) local.y *= surfaceSinc(angle);
    else local.x *= surfaceSinc(angle);
    // Logical pixels keep radial effects circular on a rectangular physical surface.
    vec2 logicalSize = max(SurfaceLogicalSize, vec2(0.001));
    float logicalUnit = min(logicalSize.x, logicalSize.y);
    vec2 domain = SurfaceSize / max(min(SurfaceSize.x, SurfaceSize.y), 0.001) * logicalUnit;
    vec2 metric = domain / logicalSize;
    vec2 p = vec2(Position.x + 0.5, 0.5 - Position.y) * domain;
    float relief = 0.0;
    for (int i = 0; i < int(EffectCounts.x); i++)
        relief += dot(guiBreathing(p, domain, Breathing[i].x, Breathing[i].y, Breathing[i].z), vec2(0.6, 0.8));
    for (int i = 0; i < int(EffectCounts.y); i++) {
        vec2 centre = Muscles[i].xy * metric;
        vec2 radial = (p - centre) / max(length(p - centre), 0.001);
        relief += dot(guiMuscleContraction(p, centre, Muscles[i].z, Muscles[i].w, MuscleAxes[i].xy), radial);
    }
    for (int i = 0; i < int(EffectCounts.z); i++) {
        vec2 centre = Ripples[i].xy * metric;
        vec2 radial = (p - centre) / max(length(p - centre), 0.001);
        relief += dot(guiSurfaceRipple(p, centre, Ripples[i].z, Ripples[i].w,
                RippleShapes[i].x, RippleShapes[i].y, RippleShapes[i].z, RippleShapes[i].w), radial);
    }
    relief /= max(min(logicalSize.x, logicalSize.y), 0.001);
    relief = SurfaceRelief * relief / max(SurfaceRelief + abs(relief), 0.000001);
    vec3 normal = vertical ? vec3(0.0, -sin(angle), cos(angle)) : vec3(-sin(angle), 0.0, cos(angle));
    local += normal * relief * min(SurfaceSize.x, SurfaceSize.y);
    gl_Position = ProjMat * ModelViewMat * vec4(local, 1.0);
    texCoord = UV0;
    vertexColor = Color;
}
