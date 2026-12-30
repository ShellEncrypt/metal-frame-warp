#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) out vec2 uv;

void main() {
    vec2 p = vec2(float((gl_VertexIndex << 1) & 2), float(gl_VertexIndex & 2));
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
    #else
    gl_Position = vec4(p * 2.0 - 1.0, -1.0, 1.0);
    #endif
    uv = p;
}
