package swiftframe.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Drawing, the way this Minecraft version does it. */
record Paint(GuiGraphics g) {
	void fill(int x0, int y0, int x1, int y1, int color) {
		this.g.fill(x0, y0, x1, y1, color);
	}

	void outline(int x, int y, int width, int height, int color) {
		this.fill(x, y, x + width, y + 1, color);
		this.fill(x, y + height - 1, x + width, y + height, color);
		this.fill(x, y + 1, x + 1, y + height - 1, color);
		this.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
	}

	void text(Font font, String text, int x, int y, int color) {
		this.g.drawString(font, text, x, y, color);
	}

	void text(Font font, Component text, int x, int y, int color) {
		this.g.drawString(font, text, x, y, color);
	}

	void wrap(Font font, Component text, int x, int y, int width, int color) {
		this.g.drawWordWrap(font, text, x, y, width, color);
	}

	void enableScissor(int x0, int y0, int x1, int y1) {
		this.g.enableScissor(x0, y0, x1, y1);
	}

	void disableScissor() {
		this.g.disableScissor();
	}

	void push(float x, float y) {
		this.g.pose().pushPose();
		this.g.pose().translate(x, y, 0);
	}

	void pop() {
		this.g.pose().popPose();
	}

	/** A block texture with this opacity, 0 to 255. */
	void block(String name, int x, int y, int size, int alpha) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		this.g.setColor(1, 1, 1, alpha / 255F);
		this.g.blit(ResourceLocation.withDefaultNamespace("textures/block/" + name + ".png"), x, y, size, size, 0, 0, 16, 16, 16, 16);
		this.g.setColor(1, 1, 1, 1);
	}

	void flush() {
		this.g.flush();
	}
}
