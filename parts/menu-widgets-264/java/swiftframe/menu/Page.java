package swiftframe.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class Page extends Screen {
	Page(Component title) {
		super(title);
	}

	abstract void paint(Paint g);

	void show(Screen screen) {
		this.minecraft.gui.setScreen(screen);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		this.paint(new Paint(g));
	}
}
