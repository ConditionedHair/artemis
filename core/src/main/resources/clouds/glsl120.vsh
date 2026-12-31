#version 120

#define PASSED varying
#define UNIFORMS(block, values) uniform vec4 values;
#define PUFF_CENTRE gl_Vertex.xyz
#define PUFF_CORNER gl_Color
#define SCREEN_POINT gl_Vertex.xy

