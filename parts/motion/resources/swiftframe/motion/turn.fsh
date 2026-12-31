#version 330
// Shows the last world picture as seen from the newest view direction, with the hand and the HUD where they were.

uniform sampler2D World;
uniform sampler2D Scene;
uniform sampler2D HudOnBlack;
uniform sampler2D HudOnWhite;
uniform mat3 Turn;       // from the screen of the new direction to the screen of the drawn one
uniform mat3 TurnNext;   // the same, half a blur later
uniform vec2 Size;
uniform bool Plain;      // no turning, just the finished picture
uniform bool Blurred;

LINK in vec2 uv;
LINK out vec4 color;

vec2 look(mat3 m) {
	vec3 p = m * vec3(uv * 2.0 - 1.0, 1.0);
	return p.xy / p.z * 0.5 + 0.5;
}

void main() {
	vec4 scene = texture(Scene, uv);
	if (Plain) {
		color = vec4(scene.rgb, 1.0);
		return;
	}
	vec3 world = scene.rgb;
	if (scene.a < 0.5) {
		vec2 at = look(Turn);
		world = texture(World, at).rgb;
		if (Blurred) {
			vec2 way = look(TurnNext) - at;
			float reach = length(way * Size);
			if (reach > 0.75) {
				int count = clamp(int(reach * 2.0 / 3.0), 4, 48);
				float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
				vec3 sum = vec3(0.0);
				float total = 0.0;
				for (int i = 0; i < count; i++) {
					float t = (float(i) + noise) / float(count) * 2.0 - 1.0, weight = 0.5 + 0.5 * cos(3.14159265 * t);
					sum += weight * texture(World, at + way * t).rgb;
					total += weight;
				}
				world = sum / total;
			}
		}
	}
	// Whatever a HUD layer does to the picture is "world * a + b", so drawing it on black and on white gives both.
	vec3 b = texture(HudOnBlack, uv).rgb;
	color = vec4(world * (texture(HudOnWhite, uv).rgb - b) + b, 1.0);
}
