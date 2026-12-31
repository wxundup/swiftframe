package swiftframe.mixin.motion;

import com.mojang.blaze3d.platform.InputConstants;
import swiftframe.motion.Mouse;
import org.lwjgl.glfw.GLFWCursorPosCallbackI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(InputConstants.class)
abstract class InputConstantsMixin {
	/** Listens in on mouse positions. Every one still goes to the game unchanged. */
	@ModifyVariable(method = "setupMouseCallbacks", at = @At("HEAD"), argsOnly = true)
	private static GLFWCursorPosCallbackI swiftframe$listen(GLFWCursorPosCallbackI game) {
		return Mouse.listen(game);
	}
}
