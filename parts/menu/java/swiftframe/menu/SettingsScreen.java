package swiftframe.menu;

import swiftframe.Opt;
import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Motion;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** SwiftFrame's settings, opened from Mod Menu. The preview's frame and colors are those of the mod's icon. */
public final class SettingsScreen extends Page {
	private static final int TEXT = 0xFFF5EFDC, QUIET = 0xFFB4AF9F, OFF = 0xFF7C786C, ON = 0xFF7DB852, KNOB = 0xFFF5EFDC;
	private static final int WOOD = 0xFFA87848, WOOD_DARK = 0xFF6B4A2B, EDGE = 0xFF3A2718;
	private static final int ROW = 16, FRAME = 4;
	private static final int[] RATES = {30, 60, 120};

	/** Kept while the game runs, so that going back and forth does not reset it. */
	private static int base = 30;

	private final Screen parent;
	private int left, right, top, lane, columns, hint;

	public SettingsScreen(Screen parent) {
		super(Component.literal("SwiftFrame"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int width = Math.min(this.width - 24, Opt.available().isEmpty() ? 300 : 460);
		this.left = (this.width - width) / 2;
		this.right = this.left + width;
		// Everything but the preview has a fixed height, and the preview takes what is left.
		int fixed = 24 + 13 + FRAME * 2 + 8 + 13 + ROW * 5 + 6 + 20 + 26;
		this.lane = Math.clamp((this.height - fixed) / 2, 16, 52);
		int spare = Math.max(0, this.height - fixed - this.lane * 2);
		this.top = 8 + spare / 3;
		int rows = this.top + 16 + 13 + FRAME * 2 + this.lane * 2 + 8;
		this.columns = rows;
		int gap = 20, half = Opt.available().isEmpty() ? width : (width - gap) / 2, second = this.left + half + gap, y = rows + 13;

		int x = this.right;
		for (int i = RATES.length - 1; i >= 0; i--) {
			int w = this.font.width(RATES[i] + " FPS") + 6;
			x -= w;
			this.addRenderableWidget(new Rate(x, this.top + 14, w, RATES[i]));
		}

		this.addRenderableWidget(new Toggle(this.left, y, half, "Motion blur", () -> Motion.blur, v -> Motion.blur = v,
			"Blurs fast movement like a recording blended from many frames. It adds no delay.", () -> true));
		this.addRenderableWidget(new Strength(this.left, y + ROW, half));
		this.addRenderableWidget(new Toggle(this.left, y + ROW * 2, half, "Held item too", () -> Motion.hand, v -> Motion.hand = v,
			"Also blurs sword swings and other movements of what you hold.", () -> Motion.blur));
		this.addRenderableWidget(new Toggle(this.left, y + ROW * 3, half, "Blend real frames", () -> Motion.blend, v -> Motion.blend = v,
			"Averages the frames your screen has no time for. Most exact, but one refresh later. Needs twice as many FPS as your screen has Hz.", () -> Motion.blur));
		this.addRenderableWidget(new Toggle(this.left, y + ROW * 4, half, "Extra frames", () -> Motion.extra, v -> Motion.extra = v,
			"When your FPS are below your screen's Hz, turns the last picture to where your mouse points now. Aiming feels faster. Walking and mobs keep their FPS.", () -> ExtraFrames.status() == null));

		int i = 0;
		for (Opt o : Opt.available()) {
			this.addRenderableWidget(new Toggle(second, y + ROW * i++, half, o.title, () -> o.on, v -> {
				o.on = v;
				Opt.save();
			}, o.about, () -> true));
		}

		this.hint = y + ROW * 5 + 6;
		int bottom = Math.min(this.hint + 24, this.height - 22);
		this.addRenderableWidget(Button.builder(Component.literal("Reset"), b -> this.reset()).bounds(this.right - 146, bottom, 70, 18).build());
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(this.right - 70, bottom, 70, 18).build());
	}

	private void reset() {
		Motion.blur = Motion.extra = Motion.blend = false;
		Motion.hand = true;
		Motion.strength = 100;
		Opt.available().forEach(o -> o.on = true);
		Opt.save();
		this.rebuildWidgets();
	}

	@Override
	public void onClose() {
		this.show(this.parent);
	}

	@Override
	public void removed() {
		Motion.save();
	}

	private String state() {
		int fps = this.minecraft.getFps();
		return this.minecraft.level == null ? "Your screen: " + Motion.refresh + " Hz" : String.format("%,d FPS on a %d Hz screen", fps, Motion.refresh);
	}

	/** What is under the pointer explains itself, otherwise what the keyboard is on. */
	private String explanation() {
		AbstractWidget found = null;
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && w instanceof Explained && (w.isHovered() || found == null && w.isFocused())) {
				found = w;
			}
		}
		if (found == null) {
			return "";
		}
		if (!found.active) {
			return ExtraFrames.status() != null && ((Explained) found).about().startsWith("When your FPS") ? ExtraFrames.status() + "." : "Turn on motion blur first.";
		}
		return ((Explained) found).about();
	}

	@Override
	void paint(Paint g) {
		Font f = this.font;
		g.text(f, this.title, this.left, this.top, TEXT);
		String state = this.state();
		g.text(f, state, this.right - f.width(state), this.top, QUIET);

		int y = this.top + 16;
		g.text(f, "Above: plain. Below: your settings.", this.left, y, QUIET);
		y += 11;
		int inner = this.lane * 2 + 1;
		frame(g, this.left, y, this.right, y + inner + FRAME * 2);
		Preview.draw(g, this.left + FRAME, y + FRAME, this.right - this.left - FRAME * 2, this.lane, base);
		g.fill(this.left + FRAME, y + FRAME + this.lane, this.right - FRAME, y + FRAME + this.lane + 1, EDGE);

		int half = (this.right - this.left - 20) / 2;
		g.text(f, "Smoothness", this.left, this.columns, TEXT);
		if (!Opt.available().isEmpty()) {
			g.text(f, "FPS", this.left + half + 20, this.columns, TEXT);
		}
		g.wrap(f, Component.literal(this.explanation()), this.left, this.hint, this.right - this.left, QUIET);
	}

	/** The wooden frame from the icon. */
	private static void frame(Paint g, int x0, int y0, int x1, int y1) {
		g.fill(x0, y0, x1, y1, EDGE);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, WOOD_DARK);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, WOOD);
		g.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, WOOD);
		g.fill(x0 + FRAME - 1, y0 + FRAME - 1, x1 - FRAME + 1, y1 - FRAME + 1, EDGE);
	}

	private interface Explained {
		String about();
	}

	private static void row(Paint g, AbstractWidget w) {
		if (w.active && w.isHovered()) {
			g.fill(w.getX() - 3, w.getY(), w.getRight() + 3, w.getBottom(), 0x20F5EFDC);
		}
		if (w.isFocused()) {
			g.outline(w.getX() - 3, w.getY(), w.getWidth() + 6, w.getHeight(), 0xB0F5EFDC);
		}
	}

	private final class Toggle extends Press implements Explained {
		private final String label, about;
		private final BooleanSupplier value, usable;
		private final Consumer<Boolean> set;

		Toggle(int x, int y, int width, String label, BooleanSupplier value, Consumer<Boolean> set, String about, BooleanSupplier usable) {
			super(x, y, width, ROW, Component.empty());
			this.label = label;
			this.about = about;
			this.value = value;
			this.set = set;
			this.usable = usable;
			this.active = usable.getAsBoolean();
			this.name();
		}

		private void name() {
			this.setMessage(Component.literal(this.label + ": " + (this.value.getAsBoolean() ? "on" : "off")));
		}

		@Override
		public String about() {
			return this.about;
		}

		@Override
		void pressed() {
			this.set.accept(!this.value.getAsBoolean());
			this.name();
		}

		@Override
		void paint(Paint g) {
			this.active = this.usable.getAsBoolean();
			row(g, this);
			boolean on = this.value.getAsBoolean();
			int y = this.getY() + 4, track = this.getRight() - 20;
			Font f = SettingsScreen.this.font;
			g.text(f, this.label, this.getX(), y, this.active ? TEXT : OFF);
			String word = on ? "On" : "Off";
			g.text(f, word, track - 5 - f.width(word), y, on && this.active ? TEXT : OFF);
			g.fill(track, y - 1, track + 20, y + 9, EDGE);
			g.fill(track + 1, y, track + 19, y + 8, on ? this.active ? ON : 0xFF4E6B3A : 0xFF4A463E);
			int knob = on ? track + 11 : track + 1;
			g.fill(knob, y, knob + 8, y + 8, this.active ? KNOB : OFF);
		}
	}

	private final class Strength extends Slide implements Explained {
		Strength(int x, int y, int width) {
			super(x, y, width, ROW, Component.empty(), (Motion.strength - Motion.MIN_STRENGTH) / (double) (Motion.MAX_STRENGTH - Motion.MIN_STRENGTH));
			this.active = Motion.blur;
			this.updateMessage();
		}

		@Override
		public String about() {
			return "100% is as long as in a 60 FPS montage recorded at 120. It follows your FPS and your screen by itself.";
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.literal("Blur length: " + Motion.strength + "%"));
		}

		@Override
		protected void applyValue() {
			Motion.strength = (int) Math.round((Motion.MIN_STRENGTH + this.value * (Motion.MAX_STRENGTH - Motion.MIN_STRENGTH)) / 5) * 5;
		}

		@Override
		void paint(Paint g) {
			this.active = Motion.blur;
			row(g, this);
			Font f = SettingsScreen.this.font;
			int y = this.getY() + 4;
			g.text(f, "Blur length", this.getX(), y, this.active ? TEXT : OFF);
			String number = Motion.strength + "%";
			int from = this.getX() + f.width("Blur length") + 12, to = this.getRight() - f.width("200%") - 6;
			g.text(f, number, this.getRight() - f.width(number), y, this.active ? TEXT : OFF);
			int knob = from + (int) Math.round(this.value * (to - from - 4));
			g.fill(from, y + 3, to, y + 5, 0xFF4A463E);
			g.fill(from, y + 3, knob, y + 5, this.active ? ON : 0xFF4E6B3A);
			g.fill(knob, y - 1, knob + 4, y + 9, this.active ? KNOB : OFF);
		}

		/** The track is shorter than the row, so the pointer has to be measured against the track. */
		private double at(double mouseX) {
			Font f = SettingsScreen.this.font;
			int from = this.getX() + f.width("Blur length") + 12, to = this.getRight() - f.width("200%") - 6;
			return (mouseX - from - 2) / (to - from - 4);
		}

		@Override
		void dragged(double mouseX) {
			this.to(this.at(mouseX));
		}
	}

	/** Picks the frame rate of the preview. */
	private final class Rate extends Press {
		private final int rate;

		Rate(int x, int y, int width, int rate) {
			super(x, y, width, 11, Component.literal("Preview at " + rate + " FPS"));
			this.rate = rate;
		}

		@Override
		void pressed() {
			base = this.rate;
		}

		@Override
		void paint(Paint g) {
			boolean on = base == this.rate;
			g.text(SettingsScreen.this.font, this.rate + " FPS", this.getX() + 6, this.getY() + 2, on || this.isHovered() || this.isFocused() ? TEXT : OFF);
			if (on) {
				g.fill(this.getX() + 6, this.getY() + 11, this.getRight(), this.getY() + 12, ON);
			}
		}
	}
}
