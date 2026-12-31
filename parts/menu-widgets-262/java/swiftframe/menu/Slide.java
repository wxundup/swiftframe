package swiftframe.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.input.MouseButtonEvent;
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
	public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		this.paint(new Paint(g));
		this.handleCursor(g);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean twice) {
		this.dragged(event.x());
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		this.dragged(event.x());
	}
}
