#version 120

#define PASSED varying
#define UNIFORMS(block, values) uniform vec4 values;
#define SAMPLE texture2D
#define OUTPUT gl_FragColor
#define PLACE_IN_WORLD(scale, offset) gl_FragDepth = min(gl_FragCoord.z * (scale) + (offset), 0.999999)

