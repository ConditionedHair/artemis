#if __VERSION__ >= 330
in vec3 Position;
in vec4 Color;
#endif

UNIFORMS(CloudFrame, frame[10])
UNIFORMS(CloudPlacement, placement[2])

PASSED vec3 sight;
PASSED float fade;
PASSED float lift;
PASSED float shade;

const float WAVE_ACROSS = 0.0552233;
const float WAVE_ALONG = 0.0674952;
const float PARTED = 4.0;
const float CLOSED = 26.0;

void main() {
	vec2 place = PUFF_CENTRE.xz + placement[1].xy;
	float swell = 1.0 + frame[8].z * sin(place.x * WAVE_ACROSS + frame[7].z) * sin(place.y * WAVE_ALONG - frame[7].w);
	vec3 centre = PUFF_CENTRE + placement[0].xyz;
	float size = swell * smoothstep(PARTED, CLOSED, length(centre));
	vec3 corner = (PUFF_CORNER.xyz * 2.0 - 1.0) * frame[8].xyx * size;
	vec3 point = centre + corner;
	float thickness = frame[6].w;
	gl_Position = frame[0] * point.x + frame[1] * point.y + frame[2] * point.z + frame[3];
	sight = point;
	fade = 1.0 - smoothstep(frame[7].x, frame[7].y, length(centre.xz));
	lift = clamp((PUFF_CENTRE.y + corner.y + thickness * 0.18 + frame[8].y) / (thickness * 0.6 + frame[8].y * 2.0), 0.0, 1.0);
	shade = PUFF_CORNER.w;
}
