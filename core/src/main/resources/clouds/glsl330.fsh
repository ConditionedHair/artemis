#version 330

#define PASSED in
#define UNIFORMS(block, values) layout(std140) uniform block { vec4 values; };
#define SAMPLE texture
#define OUTPUT fragColor
#define PLACE_IN_WORLD(scale, offset)

out vec4 fragColor;

