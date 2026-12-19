#version 430

#moj_import <fog.glsl>

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec3 vertexColor;
flat in float vesselOpacity;

out vec4 fragColor;

void main()
{
	fragColor = linear_fog(vec4(vertexColor, vesselOpacity), vertexDistance, FogStart, FogEnd, FogColor);
}
