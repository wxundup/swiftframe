#version 330
// How far every pixel moves during half the blur, in pixels, packed into four bytes.

uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;

layout(std140) uniform Motion {
	mat4 Unproject;
	mat4 Before;
	mat4 HandUnproject;
	mat4 HandLocal[2];   // from the eye to each held item, right and left
	mat4 HandBefore[2];  // from each held item to where it was on the screen
	vec4 CameraMove;   // xyz: blocks since "before", w: from that time span to half the blur
	vec4 Screen;       // width, height, longest blur in pixels, number of moving entities
	vec4 HandOn;       // right, left
	vec4 BoxMin[24];
	vec4 BoxMax[24];
	vec4 BoxMove[24];
};

LINK in vec2 uv;
LINK out vec4 result;

vec4 pack(vec2 v) {
	vec2 n = clamp(v / 1024.0 + 0.5, 0.0, 1.0) * 65535.0;
	vec2 high = floor(n / 256.0);
	return vec4(high, floor(n - high * 256.0)).xzyw / 255.0;
}

// Item pictures are thin plates of 0.68 blocks, so a sword that swings across the middle can still be told from the other hand.
bool onPlate(vec3 p) {
	return all(lessThan(abs(p - vec3(0.07, 0.2, 0.07)), vec3(0.06, 0.55, 0.55)));
}

void main() {
	float hand = texture(HandDepth, uv).r;
	vec4 then, p;
	if (hand != FAR) {
		p = HandUnproject * vec4(uv * 2.0 - 1.0, DEPTH_TO_Z(hand), 1.0);
		vec4 eye = vec4(p.xyz / p.w, 1.0);
		int side = eye.x > 0.0 ? 0 : 1;
		if (HandOn[1 - side] > 0.0 && onPlate((HandLocal[1 - side] * eye).xyz)) {
			side = 1 - side;
		}
		if (HandOn[side] == 0.0) {
			result = pack(vec2(0.0));
			return;
		}
		then = HandBefore[side] * HandLocal[side] * eye;
	} else {
		p = Unproject * vec4(uv * 2.0 - 1.0, DEPTH_TO_Z(texture(WorldDepth, uv).r), 1.0);
		vec3 at = p.xyz / p.w, moved = CameraMove.xyz;
		for (int i = 0; i < int(Screen.w); i++) {
			if (all(greaterThan(at, BoxMin[i].xyz)) && all(lessThan(at, BoxMax[i].xyz))) {
				moved -= BoxMove[i].xyz;
				break;
			}
		}
		then = Before * vec4(at + moved, 1.0);
	}
	// 1 / p.w is the depth now. What came from beside or behind the eye has no place on the old screen, only a direction.
	vec2 v = ((uv * 2.0 - 1.0) * then.w - then.xy) / max(then.w, 0.3 / p.w) * 0.5 * Screen.xy * CameraMove.w;
	float length2 = length(v);
	result = pack(length2 > Screen.z ? v * (Screen.z / length2) : v);
}
