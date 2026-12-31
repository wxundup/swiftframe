package swiftframe.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** A slider that is drawn by the screen. */
abstract class Slide extends AbstractSliderButton {
	Slide(int x, int y, int width, int height, Component label, double value) {
		super(x, y, width, height, label, value);
	}

	abstract void paint(Paint g);

	abstract void dragged(double mouseX);

	void to(double value) {
		this.value = Math.clamp(value, 0, 1);
		this.applyValue();
		this.updateMessage();
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
		this.paint(new Paint(g));
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		this.dragged(mouseX);
	}

	@Override
	protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
		this.dragged(mouseX);
	}
}
