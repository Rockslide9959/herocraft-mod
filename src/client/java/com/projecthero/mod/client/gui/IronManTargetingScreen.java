package com.projecthero.mod.client.gui;

import java.util.List;

import com.projecthero.mod.client.ironman.IronManTargetingClient;
import com.projecthero.mod.ironman.IronManTargetFilter;
import com.projecthero.mod.ironman.IronManTargetFilter.Group;
import com.projecthero.mod.ironman.IronManTargetFilter.Preset;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.12 (user): the Targeting page of the suit's menu. The presets across the top, the five groups under them as switches, and one line
 * on what never changes. Every click counts at once; a switch makes it Custom. The same for all of the player's suits.
 */
public final class IronManTargetingScreen extends Screen {
	private static final int ROW = 20, GAP = 3, PAD = 10, LINE = 10;
	private final Screen parent;
	private final IronManGui.StarkButton[] presets = new IronManGui.StarkButton[Preset.values().length];
	private int x, y, w, h, noteY;
	private List<FormattedCharSequence> note = List.of();

	public IronManTargetingScreen(Screen parent) {
		super(Component.translatable("screen.projecthero.targeting"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		w = Math.min(300, width - 12);
		int in = w - 2 * PAD;
		note = font.split(Component.translatable("screen.projecthero.targeting.note"), in);
		// how many preset buttons fit beside each other with their whole words
		int widest = 0;
		for (Preset p : Preset.values()) {
			widest = Math.max(widest, font.width(Component.translatable(p.key())) + 12);
		}
		int n = presets.length, across = Math.max(1, Math.min(n, (in + GAP) / (widest + GAP)));
		int presetRows = (n + across - 1) / across;
		int top = PAD + LINE + 6;
		h = top + presetRows * (ROW + GAP) + 5 + Group.values().length * (ROW + GAP) + 4 + note.size() * LINE + PAD - 2;
		x = (width - w) / 2;
		y = Math.max(2, (height - h - 26) / 2);
		for (int i = 0; i < n; i++) {
			Preset p = Preset.values()[i];
			int row = i / across, inRow = Math.min(across, n - row * across), bw = (in - (inRow - 1) * GAP) / inRow;
			presets[i] = addRenderableWidget(new IronManGui.StarkButton(x + PAD + i % across * (bw + GAP), y + top + row * (ROW + GAP), bw, ROW,
					Component.translatable(p.key()), () -> IronManTargetingClient.set(IronManTargetFilter.choose(IronManTargetingClient.now(), p))));
			presets[i].setTooltip(Tooltip.create(Component.translatable(p.key() + ".desc")));
		}
		int gy = y + top + presetRows * (ROW + GAP) + 5;
		for (Group group : Group.values()) {
			addRenderableWidget(new Switch(x + PAD, gy, in, group));
			gy += ROW + GAP;
		}
		noteY = gy + 4;
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(width / 2 - 60, Math.min(height - 22, y + h + 4), 120, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		super.renderBackground(g, mx, my, partial);
		IronManGui.panel(g, x, y, w, h);
		g.drawCenteredString(font, title, width / 2, y + PAD, IronManGui.CYAN);
		for (int i = 0; i < note.size(); i++) {
			g.drawString(font, note.get(i), x + PAD, noteY + i * LINE, IronManGui.TEXT_DIM, false);
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		Preset now = IronManTargetFilter.preset(IronManTargetingClient.now());
		for (int i = 0; i < presets.length; i++) {
			presets[i].highlighted = Preset.values()[i] == now;
			presets[i].accent = presets[i].highlighted ? IronManGui.GOLD : IronManGui.CYAN;
		}
		super.render(g, mx, my, partial);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** One group: its name, who that is, and a switch that says On or Off. */
	private final class Switch extends AbstractButton {
		private final Group group;

		Switch(int x, int y, int w, Group group) {
			super(x, y, w, ROW, Component.translatable(group.key()));
			this.group = group;
			setTooltip(Tooltip.create(Component.translatable(group.key() + ".desc")));
		}

		@Override
		public void onPress() {
			IronManTargetingClient.set(IronManTargetFilter.toggle(IronManTargetingClient.now(), group));
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
			boolean on = (IronManTargetFilter.mask(IronManTargetingClient.now()) & group.bit) != 0, hot = isHoveredOrFocused();
			int x = getX(), y = getY();
			g.fill(x, y, x + width, y + height, hot ? 0xF0183044 : 0xE0101A26);
			g.renderOutline(x, y, width, height, hot ? IronManGui.CYAN : IronManGui.PANEL_BORDER);
			String word = Component.translatable(on ? "options.on" : "options.off").getString();
			int kx = x + width - 32, ky = y + 5; // the switch: a groove and a knob
			g.fill(kx, ky, kx + 26, ky + 10, on ? 0xFF1F6E86 : 0xFF20262F);
			g.renderOutline(kx, ky, 26, 10, on ? IronManGui.CYAN : IronManGui.TEXT_MUTED);
			g.fill(on ? kx + 14 : kx + 2, ky + 2, on ? kx + 24 : kx + 12, ky + 8, on ? 0xFFFFFFFF : IronManGui.TEXT_DIM);
			int wordX = kx - 6 - font.width(word);
			g.drawString(font, word, wordX, y + 6, on ? IronManGui.CYAN : IronManGui.TEXT_MUTED, false);
			g.drawString(font, IronManGui.fit(font, getMessage(), wordX - x - 12), x + 7, y + 6, on ? IronManGui.TEXT : IronManGui.TEXT_DIM, false);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput out) {
			defaultButtonNarrationText(out);
		}
	}
}
