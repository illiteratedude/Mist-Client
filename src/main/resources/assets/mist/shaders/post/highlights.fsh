#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 rgb = texture(InSampler, texCoord).rgb;
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    fragColor = vec4(rgb * smoothstep(0.66, 0.96, luma), 1.0);
}
