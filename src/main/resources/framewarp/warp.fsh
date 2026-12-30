#version 330
#extension GL_ARB_separate_shader_objects : require

// View: tan(half fov x), tan(half fov y), rendered pitch (radians), 1 = keep the hand still.
layout(std140) uniform Warp {
    vec4 View;
    vec4 Turn;
};
uniform sampler2D Scene;
uniform sampler2D HandMask;
uniform sampler2D Latched;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 color;

vec3 rotX(vec3 v, float a) {
    float s = sin(a), c = cos(a);
    return vec3(v.x, c * v.y - s * v.z, s * v.y + c * v.z);
}

vec3 rotY(vec3 v, float a) {
    float s = sin(a), c = cos(a);
    return vec3(c * v.x + s * v.z, v.y, c * v.z - s * v.x);
}

float hand(vec2 p) {
    vec2 px = 1.0 / vec2(textureSize(HandMask, 0));
    float m = texture(HandMask, p).r;
    m = max(m, texture(HandMask, p + vec2(px.x, 0.0)).r);
    m = max(m, texture(HandMask, p - vec2(px.x, 0.0)).r);
    m = max(m, texture(HandMask, p + vec2(0.0, px.y)).r);
    m = max(m, texture(HandMask, p - vec2(0.0, px.y)).r);
    return m;
}

void main() {
    vec2 turn = texelFetch(Latched, ivec2(0), 0).xy;
    vec4 still = texture(Scene, uv);
    if (dot(abs(turn), vec2(1.0)) < 1e-6) {
        color = still;
        return;
    }

    // Ray for this pixel in the newest view, turned back into the view the frame was drawn with.
    vec3 ray = vec3((uv * 2.0 - 1.0) * View.xy, -1.0);
    ray = rotX(rotY(rotX(ray, -(View.z + turn.y)), -turn.x), View.z);
    vec2 src = ray.z < -1e-4 ? (ray.xy / -ray.z) / View.xy * 0.5 + 0.5 : uv;
    src = clamp(src, vec2(0.0), vec2(1.0));

    float here = 0.0;
    if (View.w > 0.5) {
        here = hand(uv);
        // World hidden behind the hand has no pixels: walk back toward this pixel until the hand ends.
        if (here < 1.0) {
            for (int i = 1; i <= 12 && hand(src) > 0.0; i++) {
                src = mix(src, uv, 1.0 / float(13 - i));
            }
        }
    }
    color = mix(texture(Scene, src), still, here);
}
