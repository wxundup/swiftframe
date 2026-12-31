package swiftframe.menu;

import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Motion;

/**
 * A small landscape that scrolls past as if the player turned. The upper half moves at a plain low frame rate, the
 * lower half gets the current settings, so their effect can be seen without leaving the menu.
 */
final class Preview {
	/** Every cell is opaque, so drawing the scene several times with falling opacity gives an exact average. */
	private static final String[] SCENE = {
		"................mm......................",
		"...........rr..mmmm..........cc.........",
		"....b.....ppww..tt...hh..k..ccccc.......",
		"gggggggggggggggggggggggggggggggggggggggg"};
	private static final int[] SKY = {0xFF16204A, 0xFF1E2C5C, 0xFF2A3D70, 0xFF2A3D70};
	private static final double SPEED = 190;

	private Preview() {
	}

	private static String texture(char c) {
		return switch (c) {
			case 'g' -> "grass_block_side";
			case 'm' -> "moss_block";
			case 't' -> "oak_log";
			case 'r' -> "bricks";
			case 'p' -> "oak_planks";
			case 'w' -> "stripped_spruce_log";
			case 'h' -> "hay_block_side";
			case 'k' -> "carved_pumpkin";
			case 'b' -> "barrel_side";
			default -> "stone";
		};
	}

	static void draw(Paint g, int x, int y, int width, int lane, int base) {
		double time = System.nanoTime() / 1e9;
		double step = Math.floor(time * base) / base;
		scene(g, x, y, width, lane, step, 0);
		boolean extra = Motion.extra && ExtraFrames.status() == null && base < Motion.refresh;
		double half = Motion.blur ? Motion.halfBlur(extra ? Motion.refresh : Math.min(base, Motion.refresh)) : 0;
		scene(g, x, y + lane + 1, width, lane, extra ? time : step, half * SPEED);
	}

	private static void scene(Paint g, int x, int y, int width, int height, double time, double half) {
		int cell = (height + SCENE.length - 1) / SCENE.length, columns = SCENE[0].length();
		int copies = half < 0.2 ? 1 : Math.clamp((int) (half * 2), 7, 15);
		double at = time * SPEED % (columns * cell);
		g.enableScissor(x, y, x + width, y + height);
		double sum = 0;
		for (int i = 0; i < copies; i++) {
			double t = (i + 0.5) / copies * 2 - 1, weight = 0.5 + 0.5 * Math.cos(Math.PI * t);
			sum += weight;
			copy(g, x, y, width, height, cell, columns, at + t * half, copies == 1 ? 255 : (int) Math.round(255 * weight / sum));
		}
		g.disableScissor();
	}

	private static void copy(Paint g, int x, int y, int width, int height, int cell, int columns, double at, int alpha) {
		int first = (int) Math.floor(at / cell);
		g.push((float) (x + first * cell - at), y + height - SCENE.length * cell);
		// The sky first and then the blocks, because older versions draw those two through different ways.
		for (boolean blocks : new boolean[] {false, true}) {
			for (int c = 0; c * cell < width + cell * 2; c++) {
				for (int row = 0; row < SCENE.length; row++) {
					char block = SCENE[row].charAt(Math.floorMod(first + c, columns));
					if (block == '.' && !blocks) {
						g.fill(c * cell, row * cell, c * cell + cell, row * cell + cell, alpha << 24 | SKY[row] & 0xFFFFFF);
					} else if (block != '.' && blocks) {
						g.block(texture(block), c * cell, row * cell, cell, alpha);
					}
				}
			}
			g.flush();
		}
		g.pop();
	}
}
