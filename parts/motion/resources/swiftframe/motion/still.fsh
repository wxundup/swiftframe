#version 330
// Marks what must stay in place when the world is turned: the hand and overlays such as fire.

uniform sampler2D World;
uniform sampler2D Scene;
uniform sampler2D HandDepth;

LINK out vec4 color;

void main() {
	ivec2 p = ivec2(gl_FragCoord.xy);
	vec3 scene = texelFetch(Scene, p, 0).rgb, gap = abs(scene - texelFetch(World, p, 0).rgb);
	bool stays = texelFetch(HandDepth, p, 0).r != FAR || max(gap.r, max(gap.g, gap.b)) > 0.012;
	color = vec4(scene, stays ? 1.0 : 0.0);
}
