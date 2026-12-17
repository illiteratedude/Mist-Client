#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D GlowSampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform BloomConfig {
    float Strength;
};

void main() {
    vec4 scene = texture(SceneSampler, texCoord);
    vec3 glow = texture(GlowSampler, texCoord).rgb;
    fragColor = vec4(scene.rgb + Strength * glow * (1.0 - scene.rgb * 0.68), scene.a);
}
