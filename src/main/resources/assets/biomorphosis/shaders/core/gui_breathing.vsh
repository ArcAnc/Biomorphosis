#version 150
#moj_import <biomorphosis:gui_deformations.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 ElementSize;
uniform vec4 DeformationDomain;
uniform vec4 UvRect;
uniform vec4 EffectCounts;
uniform vec4 Breathing[4];
out vec2 texCoord;
out vec4 vertexColor;

void main() {
    vec2 local = Position.xy * ElementSize;
    vec2 p = local + DeformationDomain.xy;
    vec2 displacement = vec2(0.0);
    for (int i = 0; i < int(EffectCounts.x); i++)
        displacement += guiBreathing(p, DeformationDomain.zw, Breathing[i].x, Breathing[i].y, Breathing[i].z);
    gl_Position = ProjMat * ModelViewMat * vec4(local + displacement, Position.z, 1.0);
    texCoord = mix(UvRect.xy, UvRect.zw, UV0);
    vertexColor = Color;
}
