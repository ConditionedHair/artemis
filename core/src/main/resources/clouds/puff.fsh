UNIFORMS(CloudFrame, frame[10])

PASSED vec3 sight;
PASSED float fade;
PASSED float lift;
PASSED float shade;

void main() {
	if (fade < 0.01) discard;
	float toward = max(dot(normalize(sight), frame[4].xyz), 0.0);
	float halo = pow(toward, 6.0) * 0.4 + pow(toward, 48.0) * 0.6;
	vec3 color = mix(frame[6].rgb, frame[5].rgb, smoothstep(0.0, 1.0, lift)) * (0.96 + 0.08 * shade);
	color += frame[9].rgb * halo * frame[4].w;
	float opacity = frame[5].w * fade;
	OUTPUT = vec4(min(color, vec3(1.0)) * opacity, opacity);
	PLACE_IN_WORLD(frame[8].w, frame[9].w);
}
