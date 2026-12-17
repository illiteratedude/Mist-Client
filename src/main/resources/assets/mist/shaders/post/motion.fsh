#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
layout(std140) uniform MotionConfig {
    float Persistence;
};

void main() {
    vec4 scene = texture(InSampler, texCoord);
    vec4 previous = texture(HistorySampler, texCoord);
    float delta = length(scene.rgb - previous.rgb);
    float blend = Persistence * previous.a * (1.0 - smoothstep(0.65, 1.4, delta));
    fragColor = vec4(mix(scene.rgb, previous.rgb, blend), 1.0);
}
