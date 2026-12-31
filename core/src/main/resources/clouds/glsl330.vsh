#version 330

#define PASSED out
#define UNIFORMS(block, values) layout(std140) uniform block { vec4 values; };
#define PUFF_CENTRE Position
#define PUFF_CORNER Color
#define SCREEN_POINT (vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)) * 2.0 - 1.0)

