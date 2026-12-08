package com.projecthero.mod.client.space.village;

import com.projecthero.mod.client.gui.VanillaBars;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.moonfolk.MoonfolkNet;
import com.projecthero.mod.space.moonfolk.MoonfolkQuest;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** v0.18.2: talking to the Elder: what they say, how far you are, and the buttons that fit. Doesn't pause the game. */
public class ElderScreen extends Screen {
	private static final int W = 262, H = 190, PAD = 12;
	private static final int BACK = 0xF0141830, EDGE = 0xFFD59B4B, EDGE_DARK = 0xFF323B78, TEXT = 0xFFE9E1CC, FAINT = 0xFF98A0C4, TEAL = 0xFF8CE9EC, GREEN = 0xFF7FD98A,
			YELLOW = 0xFFFFD86B;

	private MoonfolkNet.Info info;
	private final int elder;

	public ElderScreen(MoonfolkNet.Info info) {
		super(Component.translatable("screen.projecthero.elder.title"));
		this.info = info;
		this.elder = info.elder();
	}

	void refresh(MoonfolkNet.Info i) {
		info = i;
		rebuildWidgets();
	}

	private boolean horn() {
		return info.is(MoonfolkNet.Info.HORN);
	}

	private boolean beaten() {
		return info.is(MoonfolkNet.Info.BEATEN);
	}

	private boolean quest() {
		return !horn() && !beaten() && info.trust() >= MoonfolkQuest.TRUST_NEEDED;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	@Override
	protected void init() {
		int x = left() + PAD, y = top() + H - PAD - 18;
		if (quest()) {
			button(x, y, 90, "hand_over", MoonfolkNet.Action.HAND_OVER).active = (info.have() & ~info.given()) != 0;
		}
		if (horn()) {
			button(x, y, 98, "compass", MoonfolkNet.Action.MAP);
			if (info.is(MoonfolkNet.Info.LOST_HORN)) {
				button(x + 101, y, 84, "new_horn", MoonfolkNet.Action.HORN);
			}
		}
		addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.elder.close"), b -> onClose()).bounds(left() + W - PAD - 50, y, 50, 18).build());
	}

	private Button button(int x, int y, int w, String key, int action) {
		return addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.elder." + key),
				b -> ClientPlayNetworking.send(new MoonfolkNet.Action(elder, action))).bounds(x, y, w, 18).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		super.renderBackground(g, mx, my, pt);
		int x = left(), y = top();
		g.fill(x - 2, y - 2, x + W + 2, y + H + 2, EDGE_DARK);
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
		g.fill(x, y, x + W, y + H, BACK);
		// a woven band under the title
		for (int i = 0; i < W - 8; i += 6) {
			g.fill(x + 4 + i, y + 22, x + 7 + i, y + 24, EDGE);
			g.fill(x + 7 + i, y + 23, x + 10 + i, y + 25, EDGE_DARK);
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int x = left() + PAD, y = top() + 9, w = W - 2 * PAD;
		g.drawString(font, title, x, y, TEAL, false);
		y += 22;
		String say = beaten() ? "beaten" : horn() ? "horn" : quest() ? "quest" : "stranger";
		for (FormattedCharSequence s : font.split(Component.translatable("screen.projecthero.elder." + say), w)) {
			g.drawString(font, s, x, y, TEXT, false);
			y += 10;
		}
		y += 6;
		if (quest()) {
			for (int i = 0; i < MoonfolkQuest.ITEMS.size(); i++) {
				boolean given = (info.given() >> i & 1) != 0, have = (info.have() >> i & 1) != 0;
				String id = MoonfolkQuest.ITEMS.get(i);
				g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ProjectHeroMod.id(id))), x, y - 2);
				g.drawString(font, MoonVillageClient.item(i), x + 20, y - 1, given ? GREEN : TEXT, false);
				Component note = given ? Component.translatable("screen.projecthero.elder.given") : have ? Component.translatable("screen.projecthero.elder.have")
						: Component.translatable("screen.projecthero.elder.hint." + id);
				g.drawString(font, font.split(note, w - 20).get(0), x + 20, y + 8, given ? GREEN : have ? YELLOW : FAINT, false);
				y += 20;
			}
		} else if (say.equals("stranger")) {
			g.drawString(font, Component.translatable("screen.projecthero.elder.trust", info.trust(), MoonfolkQuest.TRUST_NEEDED), x, y, TEAL, false);
			VanillaBars.bar(g, x, y + 14, MoonfolkQuest.TRUST_NEEDED * 14, info.trust() / (float) MoonfolkQuest.TRUST_NEEDED, TEAL);
			VanillaBars.steps(g, x, y + 14, MoonfolkQuest.TRUST_NEEDED * 14, MoonfolkQuest.TRUST_NEEDED);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
