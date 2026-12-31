#version 330
// Averages the last real frames.

uniform sampler2D Frame0;
uniform sampler2D Frame1;
uniform sampler2D Frame2;
uniform sampler2D Frame3;
uniform sampler2D Frame4;
uniform sampler2D Frame5;
uniform sampler2D Frame6;
uniform sampler2D Frame7;

layout(std140) uniform Weights {
	vec4 First;
	vec4 Second;
};

LINK out vec4 color;

void main() {
	ivec2 p = ivec2(gl_FragCoord.xy);
	color = vec4(texelFetch(Frame0, p, 0).rgb * First.x + texelFetch(Frame1, p, 0).rgb * First.y
		+ texelFetch(Frame2, p, 0).rgb * First.z + texelFetch(Frame3, p, 0).rgb * First.w
		+ texelFetch(Frame4, p, 0).rgb * Second.x + texelFetch(Frame5, p, 0).rgb * Second.y
		+ texelFetch(Frame6, p, 0).rgb * Second.z + texelFetch(Frame7, p, 0).rgb * Second.w, 1.0);
}
