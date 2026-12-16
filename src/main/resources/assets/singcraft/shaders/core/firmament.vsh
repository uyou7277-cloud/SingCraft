#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) out vec3 sightline;
layout(location = 1) flat out vec2 clockAndTheme;

void main() {
    vec2 corner = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2.0 - 1.0;
    gl_Position = vec4(corner, ColorModulator.z, 1.0);
    sightline = (ModelViewMat * vec4(corner, 0.5, 1.0)).xyz;
    clockAndTheme = ColorModulator.xy;
}
