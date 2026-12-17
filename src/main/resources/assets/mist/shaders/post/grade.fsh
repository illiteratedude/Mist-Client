#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform GradeConfig {
    float Saturation;
};

void main() {
    vec4 scene = texture(InSampler, texCoord);
    float luma = dot(scene.rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 neutral = vec3(luma) * vec3(0.98, 1.00, 1.01);
    float green = smoothstep(0.018, 0.17, scene.g - max(scene.r, scene.b));
    vec3 grade = mix(neutral, scene.rgb, mix(Saturation, min(Saturation + 0.28, 1.0), green));
    grade *= mix(1.0, mix(0.72, 1.0, smoothstep(0.16, 0.76, luma)), 1.0 - Saturation);
    fragColor = vec4(grade, scene.a);
}
