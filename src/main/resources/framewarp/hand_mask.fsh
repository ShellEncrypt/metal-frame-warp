#version 330
#extension GL_ARB_separate_shader_objects : require

// The game clears depth to 0 (far) right before drawing the hand, so anything nearer is the hand.
uniform sampler2D HandDepth;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 mask;

void main() {
    mask = vec4(texture(HandDepth, uv).r > 0.0 ? 1.0 : 0.0);
}
