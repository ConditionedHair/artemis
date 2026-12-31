UNIFORMS(CloudSurface, surface)

uniform sampler2D CloudColor;

void main() {
	vec4 cloud = SAMPLE(CloudColor, gl_FragCoord.xy * surface.xy);
	if (cloud.a == 0.0) discard;
	OUTPUT = vec4(cloud.rgb / cloud.a, cloud.a * surface.z);
}
