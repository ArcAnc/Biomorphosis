#version 430

#moj_import <fog.glsl>

in vec3 Position;
in vec2 UV0;
in vec3 Normal;
layout(location = 3) in uint VesselSlot;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
layout(std430, binding = 0) readonly buffer VesselFrame
{
	vec4 Appearance;
	vec4 FrameData[];
};

const float SWELL_WIDTH = 0.42;
const float MAX_SWELL = 0.78;
out float vertexDistance;
out vec3 vertexColor;
flat out float vesselOpacity;

vec3 toLinear(vec3 srgb)
{
	return mix(srgb / 12.92, pow((srgb + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), srgb));
}

vec3 toSrgb(vec3 linear)
{
	return mix(linear * 12.92, 1.055 * pow(linear, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), linear));
}

void main()
{
	float distanceAlong = UV0.x;
	uint vessel = VesselSlot * 3u;
	vec4 origin = FrameData[vessel];
	vec4 tint = FrameData[vessel + 1u];
	vec4 flow = FrameData[vessel + 2u];
	float length = origin.w;
	float radius = flow.x;
	uint firstPulse = uint(flow.y);
	uint count = uint(flow.z);
	vec3 color = tint.rgb;
	if (count > 0)
	{
		float pressure = 0.0;
		float coverage = 0.0;
		float totalWeight = 0.0;
		vec3 mixedColor = vec3(0.0);
		for (uint index = 0u; index < count; index++)
		{
			uint row = firstPulse + 2u * index;
			vec4 pulse = FrameData[row];
			float offset = (distanceAlong - pulse.x) / SWELL_WIDTH;
			float falloff = max(0.0, 1.0 - offset * offset);
			float local = falloff * falloff * pulse.z;
			float weight = local * pulse.w;
			pressure = max(pressure, local * pulse.y);
			coverage = max(coverage, local);
			totalWeight += weight;
			mixedColor += weight * FrameData[row + 1u].rgb;
		}
		float taperDistance = clamp(length * 0.5, 0.000001, 0.14);
		float taper = clamp(min(distanceAlong, length - distanceAlong) / taperDistance, 0.0, 1.0);
		radius *= 1.0 + MAX_SWELL * pressure * taper;
		if (totalWeight > 0.0)
			color = toSrgb(mix(toLinear(color), mixedColor / totalWeight, coverage * taper));
	}

	vec3 position = origin.xyz + Position + radius * Normal;
	gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
	vertexDistance = fog_distance(position, FogShape);
	vertexColor = mix(color, Appearance.rgb, tint.a) * UV0.y;
	vesselOpacity = Appearance.a;
}
