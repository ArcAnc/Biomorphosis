#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float Saturation;
uniform float Brightness;
uniform float PreserveText;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord) * vertexColor * ColorModulator;
    if (color.a < 0.001) discard;
    float luminance = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    float chroma = max(max(color.r, color.g), color.b) - min(min(color.r, color.g), color.b);
    // Keep white item counts bright while the frame and coloured items recede.
    float text = PreserveText * smoothstep(0.72, 0.95, luminance) * (1.0 - smoothstep(0.02, 0.1, chroma));
    fragColor = vec4(mix(vec3(luminance), color.rgb, Saturation) * mix(Brightness, 1.0, text), color.a);
}
