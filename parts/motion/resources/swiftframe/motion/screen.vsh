#version 330

LINK out vec2 uv;

void main() {
	uv = vec2((VERTEX << 1) & 2, VERTEX & 2);
	gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
}
