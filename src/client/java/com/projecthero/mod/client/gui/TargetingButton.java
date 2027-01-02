package com.projecthero.mod.client.gui;

import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.client.ironman.IronManTargetingClient;
import com.projecthero.mod.ironman.IronManTargetFilter;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.12 (user: "change your targetting in the N menu"): says what the suits go for, and a click takes the next preset. Used by the Armour
 * menu and the Stark Gear screen, always with a small button beside or under it that opens the whole {@link IronManTargetingScreen}. It
 * only shows and sets {@link IronManTargetFilter}'s one saved choice. No helmet is needed here: it is a setting.
 */
final class TargetingButton extends AbstractButton {
	private static final Component TITLE = Component.translatable("screen.projecthero.targeting");
	/** One line ("Targeting: Hostile"), or the word with the preset under it on up to two lines. */
	private final boolean oneLine;
	private Component shown;

	private TargetingButton(Rect r, boolean oneLine) {
		super(r.x(), r.y(), r.w(), r.h(), TITLE);
		this.oneLine = oneLine;
		refresh();
	}

	/** In {@code r}, one line high, with the "..." button at its right end. */
	static AbstractButton[] line(Screen from, Rect r, Consumer<AbstractButton> add) {
		int more = IronManUiLayout.TARGETING_MORE_W;
		return both(new TargetingButton(new Rect(r.x(), r.y(), r.w() - more - 1, r.h()), true),
				more(from, new Rect(r.right() - more, r.y(), more, r.h()), Component.literal("...")), add);
	}

	/** In {@code r} as a small block, with the "All choices" button in {@code all}. */
	static AbstractButton[] block(Screen from, Rect r, Rect all, Consumer<AbstractButton> add) {
		return both(new TargetingButton(r, false), more(from, all, Component.translatable("screen.projecthero.targeting.all")), add);
	}

	private static AbstractButton[] both(AbstractButton next, AbstractButton more, Consumer<AbstractButton> add) {
		add.accept(next);
		add.accept(more);
		return new AbstractButton[] { next, more };
	}

	private static AbstractButton more(Screen from, Rect r, Component label) {
		IronManGui.StarkButton b = new IronManGui.StarkButton(r.x(), r.y(), r.w(), r.h(), label,
				() -> Minecraft.getInstance().setScreen(new IronManTargetingScreen(from)));
		b.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.targeting.all.tip")));
		return b;
	}

	private void refresh() {
		Component now = IronManTargetingClient.name();
		if (!now.equals(shown)) {
			shown = now;
			setMessage(IronManTargetingClient.line());
			setTooltip(Tooltip.create(Component.empty().append(IronManTargetingClient.line()).append("\n")
					.append(Component.translatable(IronManTargetFilter.preset(IronManTargetingClient.now()).key() + ".desc")).append("\n\n")
					.append(Component.translatable("screen.projecthero.targeting.next.tip"))));
		}
	}

	@Override
	public void onPress() {
		IronManTargetingClient.flick(1);
		refresh();
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
		refresh(); // (the server, or the full page, may have changed it)
		Font font = Minecraft.getInstance().font;
		boolean hot = isHoveredOrFocused();
		int x = getX(), y = getY();
		g.fill(x, y, x + width, y + height, hot ? 0xF0183044 : 0xE0101A26);
		g.renderOutline(x, y, width, height, hot ? IronManGui.CYAN : IronManGui.PANEL_BORDER);
		if (oneLine) {
			// where the whole line has no room, the preset alone says it best
			Component text = font.width(getMessage()) <= width - 4 ? getMessage() : shown;
			String s = IronManGui.fit(font, text, width - 4);
			g.drawString(font, s, x + (width - font.width(s)) / 2, y + (height - 8) / 2, hot ? 0xFFFFFFFF : IronManGui.CYAN, false);
			return;
		}
		g.drawString(font, IronManGui.fit(font, TITLE, width - 6), x + 4, y + 4, IronManGui.GOLD, false);
		List<FormattedCharSequence> lines = font.split(shown, width - 6);
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			g.drawString(font, lines.get(i), x + 4, y + 15 + i * 9, hot ? 0xFFFFFFFF : IronManGui.CYAN, false);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
