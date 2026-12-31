#version 330
// Gathers along the movement with a bell-shaped weight, so most of the light stays in one sharp picture.
// After McGuire et al. 2012 and Guertin et al. 2013: a neighbour only counts where it, or this pixel, really passes over.

uniform sampler2D Scene;
uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;
uniform sampler2D Speed;
uniform sampler2D Fastest;

layout(std140) uniform Blur {
	vec4 Screen;   // width, height, tile size, far depth factor
};

LINK in vec2 uv;
LINK out vec4 color;

vec2 unpack(vec4 p) {
	return (vec2(p.x * 65280.0 + p.y * 255.0, p.z * 65280.0 + p.w * 255.0) / 65535.0 - 0.5) * 1024.0;
}

// Distance in blocks. The near plane is at 0.05 and the far plane is far away. The hand is in front of everything.
float distanceAt(ivec2 p) {
	return texelFetch(HandDepth, p, 0).r != FAR ? 0.01 : 0.05 / max(abs(FAR - texelFetch(WorldDepth, p, 0).r), 0.00005);
}

void main() {
	ivec2 here = ivec2(gl_FragCoord.xy), last = ivec2(Screen.xy) - 1;
	color = vec4(texelFetch(Scene, here, 0).rgb, 1.0);
	// The edges between tiles are dithered so that they do not show.
	float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
	vec2 shift = (vec2(noise, fract(noise * 57.0)) - 0.5) * 0.5;
	ivec2 tile = clamp(ivec2(floor(gl_FragCoord.xy / Screen.z + shift)), ivec2(0), textureSize(Fastest, 0) - 1);
	vec2 fast = unpack(texelFetch(Fastest, tile, 0));
	float reach = length(fast);
	if (reach < 0.5) {
		return;
	}
	vec2 own = unpack(texelFetch(Speed, here, 0));
	float ownLength = length(own), depth = distanceAt(here);
	bool still = ownLength < 0.5;
	int count = clamp(int(reach * 2.0 / 3.0), 6, 48);
	vec3 centre = color.rgb, sum = vec3(0.0);
	float total = 0.0;
	for (int i = 0; i < count; i++) {
		float t = (float(i) + noise) / float(count) * 2.0 - 1.0;
		float weight = 0.5 + 0.5 * cos(3.14159265 * t);
		// Every other sample follows this pixel's own movement, for things that move another way than what is around them.
		vec2 along = (i & 1) == 1 && !still ? own : fast;
		ivec2 p = clamp(ivec2(gl_FragCoord.xy + along * t), ivec2(0), last);
		vec2 other = unpack(texelFetch(Speed, p, 0));
		float away = length(along * t), there = distanceAt(p);
		float front = clamp(0.5 + (depth - there) / (0.05 * min(depth, there)) * 0.5, 0.0, 1.0);
		float passes = front * clamp(length(other) - away + 1.0, 0.0, 1.0) + (1.0 - front) * clamp(ownLength - away + 1.0, 0.0, 1.0);
		sum += weight * mix(centre, texelFetch(Scene, p, 0).rgb, passes);
		total += weight;
	}
	color.rgb = sum / total;
}
