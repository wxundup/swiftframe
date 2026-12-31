package swiftframe.motion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** The shaders in the jar. What differs between Minecraft versions is defined at the top of each. */
final class Shaders {
	/** For plain OpenGL 3.3. */
	static final String PLAIN = "#define LINK\n#define VERTEX gl_VertexID\n";
	/** For the versions that compile shaders to SPIR-V first. */
	static final String SPIRV = "#extension GL_ARB_separate_shader_objects : require\n#define LINK layout(location = 0)\n#define VERTEX gl_VertexIndex\n";

	private Shaders() {
	}

	/** The depth of an empty pixel is 1, or 0 where the game stores depth reversed. */
	static String depth(boolean reversed, boolean zeroToOne) {
		return "#define FAR " + (reversed ? "0.0" : "1.0") + "\n#define DEPTH_TO_Z(d) " + (zeroToOne ? "(d)" : "((d) * 2.0 - 1.0)") + "\n";
	}

	/** SPREAD is only used by one shader. */
	static String source(String file, int spread, String defines) {
		try (var in = Shaders.class.getResourceAsStream("/swiftframe/motion/" + file)) {
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			return text.replaceFirst("\n", "\n" + defines + "#define SPREAD " + spread + "\n");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
