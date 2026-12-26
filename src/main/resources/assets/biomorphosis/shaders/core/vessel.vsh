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

float falloff(float delta, float width)
{
	float t = delta / width;
	float value = max(0.0, 1.0 - t * t);
	return value * value;
}

void main()
{
	float distanceAlong = UV0.x;
	uint vessel = VesselSlot * 5u;
	vec4 origin = FrameData[vessel];
	vec4 tint = FrameData[vessel + 1u];
	vec4 flow = FrameData[vessel + 2u];
	vec4 amplitude = FrameData[vessel + 3u];
	vec4 shape = FrameData[vessel + 4u];
	float taperDistance = clamp(origin.w * 0.5, 0.000001, 0.14);
	float taper = smoothstep(0.0, taperDistance, min(distanceAlong, origin.w - distanceAlong));
	float resting = amplitude.x * sin(flow.w - distanceAlong * 1.4);
	float expansion = 0.0;
	float contraction = 0.0;
	float relaxation = 0.0;
	float coverage = 0.0;
	float emission = 0.0;
	float totalWeight = 0.0;
	vec3 mixedColor = vec3(0.0);
	for (uint index = 0u; index < uint(flow.z); index++)
	{
		uint row = uint(flow.y) + 2u * index;
		vec4 pulse = FrameData[row];
		vec4 pigment = FrameData[row + 1u];
		float offset = distanceAlong - pulse.x;
		float local = falloff(offset, shape.x) * pulse.z;
		float weight = local * abs(pulse.w);
		if (pulse.w < 0.0)
			emission = max(emission, local);
		coverage = max(coverage, local);
		totalWeight += weight;
		mixedColor += weight * pigment.rgb;
		// The server derives pulse strength from the transported volume.
		expansion = max(expansion, local * pulse.y);
		float delta = offset * pigment.w;
		float moving = abs(pigment.w) * pulse.y * pulse.z;
		contraction = max(contraction, moving * falloff(delta + shape.z, shape.y));
		relaxation = max(relaxation, moving * falloff(delta - shape.w, shape.y));
	}

	vec3 color = tint.rgb;
	if (totalWeight > 0.0)
		color = toSrgb(mix(toLinear(color), mixedColor / totalWeight, coverage * taper));
	float wall = resting + amplitude.w * relaxation - amplitude.z * contraction;
	float deformation = amplitude.y * expansion + wall * (1.0 - coverage);
	float radius = flow.x * clamp(1.0 + taper * deformation, 0.35, 1.78);

	vec3 position = origin.xyz + Position + radius * Normal;
	gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
	vertexDistance = fog_distance(position, FogShape);
	vertexColor = mix(color, Appearance.rgb, tint.a) * mix(UV0.y, 1.0, emission * taper);
	vesselOpacity = Appearance.a;
}
