package swiftframe.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class Page extends Screen {
	Page(Component title) {
		super(title);
	}

	abstract void paint(Paint g);

	void show(Screen screen) {
		this.minecraft.setScreen(screen);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		this.paint(new Paint(g));
	}
}
