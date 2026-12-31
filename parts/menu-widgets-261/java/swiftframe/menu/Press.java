package swiftframe.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A button that is drawn by the screen. */
abstract class Press extends AbstractButton {
	Press(int x, int y, int width, int height, Component label) {
		super(x, y, width, height, label);
	}

	abstract void pressed();

	abstract void paint(Paint g);

	@Override
	public void onPress(InputWithModifiers input) {
		this.pressed();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		this.paint(new Paint(g));
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		this.defaultButtonNarrationText(out);
	}
}
