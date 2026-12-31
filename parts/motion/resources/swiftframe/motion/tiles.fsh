#version 330
// The fastest movement inside each tile (SPREAD 0), then inside the tile and its neighbours (SPREAD 1).

uniform sampler2D Speed;

layout(std140) uniform Tiles {
	vec4 Size;   // tile size in pixels
};

LINK out vec4 result;

vec2 unpack(vec4 p) {
	return (vec2(p.x * 65280.0 + p.y * 255.0, p.z * 65280.0 + p.w * 255.0) / 65535.0 - 0.5) * 1024.0;
}

void main() {
	ivec2 at = ivec2(gl_FragCoord.xy), last = textureSize(Speed, 0) - 1;
	float best = -1.0;
#if SPREAD == 1
	for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
		vec4 p = texelFetch(Speed, clamp(at + ivec2(x, y), ivec2(0), last), 0);
#else
	int size = int(Size.x);
	for (int y = 0; y < size; y += 3) for (int x = 0; x < size; x += 3) {
		vec4 p = texelFetch(Speed, min(at * size + ivec2(x, y), last), 0);
#endif
		vec2 v = unpack(p);
		if (dot(v, v) > best) {
			best = dot(v, v);
			result = p;
		}
	}
}
