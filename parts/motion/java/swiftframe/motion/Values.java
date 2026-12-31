package swiftframe.motion;

import java.nio.ByteBuffer;
import org.joml.Matrix4fc;

/** Fills a uniform block that holds only vec4 and mat4, which are laid out without gaps. */
public final class Values {
	private final ByteBuffer to;

	Values(ByteBuffer to) {
		this.to = to;
	}

	Values putMat4f(Matrix4fc m) {
		m.get(this.to.position(), this.to);
		this.to.position(this.to.position() + 64);
		return this;
	}

	Values putVec4(float x, float y, float z, float w) {
		this.to.putFloat(x).putFloat(y).putFloat(z).putFloat(w);
		return this;
	}
}
