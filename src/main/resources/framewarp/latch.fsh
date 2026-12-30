#version 330
#extension GL_ARB_separate_shader_objects : require

// Reads the mouse angle once, as late as possible. Every warped pixel then uses this one value, so the CPU can keep
// writing without tearing the image. Touching Scene makes this pass wait until the world is finished.
layout(std140) uniform Warp {
    vec4 View;
    vec4 Turn;
};
uniform sampler2D Scene;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 latched;

void main() {
    latched = vec4(Turn.xy, texture(Scene, vec2(0.5)).r, 1.0);
}
