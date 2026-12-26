package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManSuitCompare;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;
import com.projecthero.mod.network.IronManCallSuitPayload;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.Util;

/**
 * The "call armour" picker (spec "changes 9"; v0.14.21 redesign): a scrollable grid of suit cards. Each card shows
 * a slowly turning 3D preview of that mark, its name, CHARGE and INTEGRITY Slab bars with the exact values, and
 * where it is (in your pack / on a platform N m away / on its way). Suits you have built that the server did not
 * list (out of reach in this dimension) are shown greyed out and cannot be picked.
 *
 * <p>v0.14.29 (agent D): a compare panel to the right of the grid sets the hovered / focused card side by side with
 * the worn suit, else a right-click-pinned card, else the last active suit (layout + numbers:
 * {@link IronManSuitCompare}).
 *
 * <p>Mouse: click a card, right-click pins it as the comparison (v0.18.11: a suit in Sentry Mode flies home to its Suit Platform instead;
 * Shift + right-click pins any), wheel scrolls. Keyboard: arrows move, Enter / Space
 * calls, Esc cancels. Picking sends the same {@link IronManCallSuitPayload} as before. Layout numbers:
 * {@link IronManUiLayout} (gametested to fit 320 x 240).
 */
public final class IronManSuitCallScreen extends Screen {
	private record Card(String suitId, int source, float energyFrac, float integrityFrac, int distance, boolean available, int cost, String from, int way) {
	}

	private final List<IronManSuitListPayload.Option> options;
	private final List<Card> cards = new ArrayList<>();
	private int scroll;
	private int focused = -1;
	private int hovered = -1;
	/** v0.14.29: the right-click-pinned comparison card (index into {@link #cards}), -1 = none. */
	private int pinned = -1;
	private final long openedAt = Util.getMillis();

	public IronManSuitCallScreen(List<IronManSuitListPayload.Option> options) {
		super(Component.translatable("screen.projecthero.suit_call.title"));
		this.options = options;
	}

	private TonyStarkState state() {
		return minecraft != null && minecraft.player != null
				? minecraft.player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null) : null;
	}

	@Override
	protected void init() {
		cards.clear();
		Set<String> listed = new HashSet<>();
		for (IronManSuitListPayload.Option o : options) {
			// v0.15.1: without the Stark Glasses a platform suit can't be called -- shown, greyed, unpickable
			boolean callable = o.source() != IronManSuitListPayload.SOURCE_PLATFORM || glassesOn(o.suitId());
			if (repeatersOn() && repeaterCall(o.source()) && o.energyFrac() >= 0f && o.energyFrac() < repeaterCost(o.suitId(), o.distance()) - 1.0e-4f) {
				callable = false; // v0.17.7 (user): not enough power to fly that far
			}
			if (!repeatersOn() && o.source() == IronManSuitListPayload.SOURCE_SENTRY) { // v0.18.11 Era III: the hold-C list
				callable = o.energyFrac() < 0f || o.integrityFrac() > 0f && o.energyFrac() >= com.projecthero.mod.ironman.suit.EraThree.callCost(o.distance());
			}
			if (o.source() == IronManSuitListPayload.SOURCE_ABROAD) { // v0.18.11 (user): through dimensions
				callable = o.energyFrac() < 0f || o.integrityFrac() > 0f && Math.round(o.energyFrac() * 100f) >= o.cost();
			}
			cards.add(new Card(o.suitId(), o.source(), o.energyFrac(), o.integrityFrac(), o.distance(), callable, o.cost(), o.from(), o.way()));
			listed.add(o.suitId());
		}
		// built suits the server could not reach: shown, greyed, unpickable -- v0.17.7 (user): not in the Micro-Repeaters picker, which
		// lists only what can be called
		TonyStarkState state = state();
		boolean eraThreeList = !repeatersOn() && options.stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_SENTRY
				|| o.source() == IronManSuitListPayload.SOURCE_ABROAD); // v0.18.11: the hold-C list
		if (state != null && !repeatersOn() && !eraThreeList) {
			for (String id : state.builtSuits) {
				IronManSuit suit = IronManSuits.byId(id);
				if (suit == null || listed.contains(id)) {
					continue;
				}
				cards.add(new Card(id, -1, storedEnergy(state, id), storedIntegrity(state, id), 0, false, 0, "", 0));
			}
		}
		cards.sort((a, b) -> {
			if (a.available != b.available) {
				return a.available ? -1 : 1;
			}
			return Integer.compare(mark(a.suitId), mark(b.suitId));
		});
		if (focused < 0 || focused >= cards.size() || !cards.get(focused).available) {
			focused = cards.isEmpty() || !cards.get(0).available ? -1 : 0;
		}
		if (pinned >= cards.size()) {
			pinned = -1;
		}
		scroll = Math.max(0, Math.min(scroll, IronManSuitCompare.maxScroll(cards.size(), width, height)));

		int bw = Math.min(120, width - 2 * IronManUiLayout.GRID_MARGIN);
		addRenderableWidget(new IronManGui.StarkButton(width / 2 - bw / 2, height - 22, bw, 16,
				Component.translatable("gui.cancel"), this::onClose));
	}

	/** v0.15.1: suit calling needs the Stark Glasses in the Stark Gear slot. */
	private boolean glassesOn(String suitId) {
		return minecraft != null && minecraft.player != null
				&& com.projecthero.mod.ironman.gear.StarkGear.canCall(minecraft.player, suitId); // v0.15.6: bracelets = Mark 7 only
	}

	/** v0.17.7 (user): a card the Micro-Repeaters would call in twelve parts (a racked or sentry suit, not a carried one). */
	private static boolean repeaterCall(int source) {
		return source == IronManSuitListPayload.SOURCE_PLATFORM || source == IronManSuitListPayload.SOURCE_SENTRY;
	}

	/** v0.17.7 (user): the share of {@code suitId}'s energy a Micro-Repeaters call from {@code distance} blocks takes. */
	private static float repeaterCost(String suitId, int distance) {
		return com.projecthero.mod.ironman.suit.MicroRepeaterCall.costFraction(IronManSuits.byId(suitId), distance);
	}

	/** v0.17.7 (user): wearing the Subdermal Micro-Repeaters (they call only a Mk VI or later). */
	private boolean repeatersOn() {
		return minecraft != null && minecraft.player != null
				&& com.projecthero.mod.ironman.gear.StarkGear.hasRepeaters(minecraft.player);
	}

	private boolean anyLockedPlatformCard() {
		for (Card c : cards) {
			if (!c.available && c.source == IronManSuitListPayload.SOURCE_PLATFORM) {
				return true;
			}
		}
		return false;
	}

	private static float storedEnergy(TonyStarkState state, String id) {
		IronManSuit suit = IronManSuits.byId(id);
		float cap = suit == null ? 1f : Math.max(1f, suit.energyCapacity());
		return state.suitEnergy.containsKey(id) ? state.suitEnergy.get(id) / cap : -1f;
	}

	private static float storedIntegrity(TonyStarkState state, String id) {
		float maxI = IronManEnergy.maxIntegrity(id);
		return state.suitIntegrity.containsKey(id) ? state.suitIntegrity.get(id) / maxI : -1f;
	}

	private static int mark(String suitId) {
		IronManSuit s = IronManSuits.byId(suitId);
		return s == null ? 99 : s.progressionIndex(); // v0.16.7: the progression order
	}

	private void pick(Card c) {
		if (!c.available) {
			return;
		}
		ClientPlayNetworking.send(new IronManCallSuitPayload(c.suitId, c.source));
		onClose();
	}

	/** v0.17.3: the shared scroll logic (VanillaMenu.Scroll) driving {@link #scroll}: wheel, a draggable bar, click to page. */
	private final VanillaMenu.Scroll bar = new VanillaMenu.Scroll(20, 1).glass(7);

	private void syncBar() {
		int gx = IronManSuitCompare.card(0, width, 0).x() + IronManUiLayout.gridWidth(IronManSuitCompare.columns(width)) + 2;
		gx = Math.min(gx, IronManSuitCompare.panel(width, height).x() - 3);
		int x0 = Math.min(IronManSuitCompare.card(0, width, 0).x(), gx - 3);
		bar.layout(x0, viewTop(), gx - 2, viewBottom(), gx - 2);
		bar.content(IronManSuitCompare.maxScroll(cards.size(), width, height) + (viewBottom() - viewTop()));
		bar.set(scroll);
	}

	private int viewTop() {
		return IronManUiLayout.GRID_TOP;
	}

	private int viewBottom() {
		return IronManUiLayout.GRID_TOP + IronManUiLayout.gridViewportHeight(height);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		g.drawCenteredString(this.font, this.title.copy().withStyle(s -> s.withBold(true)), this.width / 2, 8, IronManGui.CYAN);
		int lineW = width - 12;
		g.fill(width / 2 - lineW / 2, 19, width / 2 + lineW / 2, 20, IronManGui.alpha(IronManGui.CYAN_DIM, 0.6f));

		if (cards.isEmpty()) {
			Component none = Component.translatable("screen.projecthero.suit_call.none");
			int y = height / 2 - 10;
			for (var line : this.font.split(none, Math.min(300, width - 20))) {
				g.drawCenteredString(this.font, line, width / 2, y, IronManGui.TEXT_DIM);
				y += 10;
			}
			return;
		}

		hovered = -1;
		float secs = (Util.getMillis() - openedAt) / 1000f;
		g.enableScissor(0, viewTop(), width, viewBottom());
		for (int i = 0; i < cards.size(); i++) {
			Rect r = IronManSuitCompare.card(i, width, scroll);
			if (r.bottom() < viewTop() || r.y() > viewBottom()) {
				continue;
			}
			boolean hot = r.contains(mouseX, mouseY) && mouseY >= viewTop() && mouseY < viewBottom();
			if (hot) {
				hovered = i;
			}
			renderCard(g, cards.get(i), r, hot || i == focused, secs + i * 0.7f, i == pinned);
		}
		g.disableScissor();

		syncBar();
		bar.renderGlass(g, IronManGui.CYAN_DIM, mouseX, mouseY);
		renderCompare(g);
		// v0.15.1: with platform suits locked for want of the Stark Glasses, the hint line says so instead
		boolean locked = anyLockedPlatformCard();
		Card over = hovered >= 0 && hovered < cards.size() ? cards.get(hovered) : null;
		String hint = over != null && over.source == IronManSuitListPayload.SOURCE_ABROAD // v0.18.11 (user): what it takes, before the click
				? IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.abroad_way_" + over.way,
						com.projecthero.mod.server.ServerRulesText.dim(net.minecraft.resources.ResourceLocation.parse(over.from)), over.cost).getString(), width - 12)
				: IronManGui.fit(font, Component.translatable(sentryHint() ? "screen.projecthero.suit_call.hint_sentry" // v0.18.11
				: !locked ? "screen.projecthero.suit_call.hint"
				: repeatersOn() ? "screen.projecthero.suit_call.repeaters_mk6_only_hint" // v0.17.7
				: "screen.projecthero.suit_call.hint"), width - 12); // v0.15.7: no gear -- no nagging
		int half = this.font.width(hint) / 2 + 4; // v0.18.11: readable over the hearts behind it
		g.fill(width / 2 - half, height - 37, width / 2 + half, height - 25, 0xC0101418);
		g.drawCenteredString(this.font, hint, width / 2, height - 35, locked && repeatersOn() && !sentryHint()
				|| over != null && over.source == IronManSuitListPayload.SOURCE_ABROAD ? IronManGui.GOLD : IronManGui.TEXT_MUTED);
	}

	/** v0.18.11: what the clicks do on the card under the mouse; over none, on the list as a whole. */
	private boolean sentryHint() {
		if (hovered >= 0 && hovered < cards.size()) {
			return cards.get(hovered).source == IronManSuitListPayload.SOURCE_SENTRY;
		}
		return cards.stream().anyMatch(c -> c.source == IronManSuitListPayload.SOURCE_SENTRY);
	}

	// ------------------------------------------------------------------ v0.14.29 compare panel

	/** A suit to compare: id + live fractions (negative = unknown). */
	private record Side(String suitId, float energyFrac, float integrityFrac) {
	}

	private String wornSuitId() {
		if (minecraft == null || minecraft.player == null) {
			return null;
		}
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			if (minecraft.player.getItemBySlot(slot).getItem() instanceof IronManArmorItem a) {
				return a.suitId();
			}
		}
		return null;
	}

	private Side sideFor(String suitId) {
		for (Card c : cards) {
			if (c.suitId.equals(suitId)) {
				return new Side(suitId, c.energyFrac, c.integrityFrac);
			}
		}
		TonyStarkState st = state();
		return new Side(suitId, st == null ? -1f : storedEnergy(st, suitId), st == null ? -1f : storedIntegrity(st, suitId));
	}

	/** Column B: the worn suit, else the pinned card, else the last active suit -- never the same suit as column A. */
	private Side baseline(String hoveredId) {
		String worn = wornSuitId();
		if (worn != null && !worn.equals(hoveredId) && IronManSuits.byId(worn) != null) {
			return sideFor(worn);
		}
		if (pinned >= 0 && pinned < cards.size() && !cards.get(pinned).suitId.equals(hoveredId)) {
			Card c = cards.get(pinned);
			return new Side(c.suitId, c.energyFrac, c.integrityFrac);
		}
		TonyStarkState st = state();
		String last = st == null ? null : st.activeSuit;
		if (last != null && !last.isEmpty() && !last.equals(hoveredId) && IronManSuits.byId(last) != null) {
			return sideFor(last);
		}
		return null;
	}

	private void renderCompare(GuiGraphics g) {
		Rect p = IronManSuitCompare.panel(width, height);
		IronManGui.panel(g, p.x(), p.y(), p.w(), p.h(), IronManGui.PANEL_BG, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
		int idx = hovered >= 0 ? hovered : focused;
		int x = p.x() + IronManSuitCompare.PAD;
		int y = p.y() + IronManSuitCompare.PAD;
		int inner = IronManSuitCompare.innerWidth();
		int vw = IronManSuitCompare.valueWidth();
		int colA = x + IronManSuitCompare.LABEL_W;
		int colB = colA + vw;
		g.drawString(font, IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.cmp.title")
				.withStyle(s -> s.withBold(true)).getString(), inner), x, y, IronManGui.GOLD, false);
		if (idx < 0 || idx >= cards.size()) {
			drawWrapped(g, Component.translatable("screen.projecthero.suit_call.cmp.empty"), x, y + 12, inner,
					p.bottom() - IronManSuitCompare.PAD, IronManGui.TEXT_MUTED);
			return;
		}
		Card c = cards.get(idx);
		IronManSuit a = IronManSuits.byId(c.suitId);
		if (a == null) {
			return;
		}
		Side bSide = baseline(c.suitId);
		IronManSuit b = bSide == null ? null : IronManSuits.byId(bSide.suitId);

		int hy = y + IronManSuitCompare.ROW_H + 2;
		drawRight(g, IronManGui.fit(font, Component.translatable(a.nameKey()).getString(), vw - 2), colA + vw, hy, IronManGui.CYAN);
		String bName = b == null ? "--" : Component.translatable(b.nameKey()).getString();
		drawRight(g, IronManGui.fit(font, bName, vw - 2), colB + vw, hy, IronManGui.TEXT_DIM);
		g.fill(x, hy + 10, x + inner, hy + 11, IronManGui.alpha(IronManGui.CYAN_DIM, 0.5f));

		int ry = p.y() + IronManSuitCompare.PAD + IronManSuitCompare.HEADER_H;
		for (IronManSuitCompare.Stat stat : IronManSuitCompare.Stat.values()) {
			if (ry + IronManSuitCompare.ROW_H > p.bottom()) {
				break;
			}
			g.drawString(font, IronManGui.fit(font, Component.translatable(stat.key).getString(), IronManSuitCompare.LABEL_W - 2),
					x, ry, IronManGui.TEXT_DIM, false);
			float va = IronManSuitCompare.value(a, stat, c.energyFrac, c.integrityFrac);
			float vb = b == null ? -1f : IronManSuitCompare.value(b, stat, bSide.energyFrac, bSide.integrityFrac);
			int cmp = IronManSuitCompare.better(va, vb);
			int colour = cmp > 0 ? IronManGui.GREEN : cmp < 0 ? IronManGui.ORANGE : IronManGui.TEXT;
			drawRight(g, IronManGui.fit(font, IronManSuitCompare.format(stat, va), vw - 2), colA + vw, ry, colour);
			drawRight(g, IronManGui.fit(font, b == null ? "--" : IronManSuitCompare.format(stat, vb), vw - 2), colB + vw, ry,
					IronManGui.TEXT_MUTED);
			ry += IronManSuitCompare.ROW_H;
		}

		int ay = p.y() + IronManSuitCompare.abilitiesTop();
		if (ay + IronManSuitCompare.ROW_H > p.bottom()) {
			return;
		}
		g.drawString(font, IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.cmp.abilities")
				.withStyle(s -> s.withBold(true)).getString(), inner), x, ay, IronManGui.GOLD, false);
		ay += IronManSuitCompare.ROW_H + 1;
		for (String key : IronManSuitCompare.abilityKeys(a)) {
			ay = drawWrapped(g, Component.literal("- ").append(Component.translatable(key)), x, ay, inner,
					p.bottom() - IronManSuitCompare.PAD, IronManGui.TEXT);
			if (ay < 0) {
				break;
			}
		}
	}

	private void drawRight(GuiGraphics g, String s, int right, int y, int colour) {
		g.drawString(font, s, right - font.width(s), y, colour, false);
	}

	/** Word-wraps {@code text} at {@code w}; returns the next line's y, or -1 once it ran out of room (last line cut). */
	private int drawWrapped(GuiGraphics g, Component text, int x, int y, int w, int bottom, int colour) {
		List<FormattedCharSequence> lines = font.split(text, w);
		for (int i = 0; i < lines.size(); i++) {
			if (y + 9 > bottom) {
				return -1;
			}
			g.drawString(font, lines.get(i), i == 0 ? x : x + 6, y, colour, false);
			y += IronManSuitCompare.ROW_H;
		}
		return y;
	}

	private void renderCard(GuiGraphics g, Card c, Rect r, boolean hot, float secs, boolean pin) {
		IronManSuit suit = IronManSuits.byId(c.suitId);
		int x = r.x();
		int y = r.y();
		int bg = c.available ? (hot ? 0xF0102030 : IronManGui.PANEL_BG) : 0xC0080A0E;
		int border = pin ? IronManGui.GOLD : !c.available ? 0xFF22282F : hot ? IronManGui.CYAN : IronManGui.PANEL_BORDER;
		IronManGui.panel(g, x, y, r.w(), r.h(), bg, border, c.available ? (hot ? IronManGui.CYAN : IronManGui.CYAN_DIM) : 0xFF2A3038);

		// 3D preview
		int px0 = x + 3;
		int py0 = y + 3;
		int px1 = px0 + IronManUiLayout.CARD_PREVIEW_W;
		int py1 = y + r.h() - 3;
		IronManGui.well(g, px0, py0, px1 - px0, py1 - py0);
		IronManGui.suitPreview(g, px0 + 1, py0 + 1, px1 - 1, py1 - 1, IronManGui.suitPieces(c.suitId),
				IronManGui.turntable(secs, 0f));
		if (!c.available) {
			g.fill(px0 + 1, py0 + 1, px1 - 1, py1 - 1, 0x90080A0E);
		}

		int ix = x + IronManUiLayout.CARD_INFO_X;
		int iw = IronManUiLayout.CARD_INFO_W;
		Component name = suit != null ? Component.translatable(suit.nameKey()) : Component.literal(c.suitId);
		g.drawString(font, IronManGui.fit(font, name.copy().withStyle(s -> s.withBold(true)).getString(), iw),
				ix, y + 4, c.available ? (hot ? 0xFFFFFFFF : IronManGui.TEXT) : IronManGui.TEXT_MUTED, false);

		float cap = suit == null ? 0f : suit.energyCapacity();
		float maxI = IronManEnergy.maxIntegrity(c.suitId);
		int labelCol = c.available ? IronManGui.TEXT_DIM : IronManGui.TEXT_MUTED;
		// v0.16.7 (user): every suit has a reactor (Era I / Era II) -- the top row is its REACTOR charge (v0.17.7: the old
		// absorb-share row for reactor-less suits is gone with the absorb share)
		if (suit != null) {
			// v0.17.7 (user): a Micro-Repeaters card shows what the trip costs (orange) beside the charge it comes out of
			String cost = c.source == IronManSuitListPayload.SOURCE_ABROAD ? "-" + c.cost + "%" : repeatersOn() && repeaterCall(c.source) && c.energyFrac >= 0f
					? "-" + Math.round(repeaterCost(c.suitId, c.distance) * 100f) + "%"
					: !repeatersOn() && c.source == IronManSuitListPayload.SOURCE_SENTRY && c.energyFrac >= 0f // v0.18.11 Era III
							? "-" + Math.round(com.projecthero.mod.ironman.suit.EraThree.callCost(c.distance) * 100f) + "%" : null;
			row(g, ix, y + 15, iw, Component.translatable("screen.projecthero.suit_platform.energy_short").getString(),
					c.energyFrac, cap, c.energyFrac < IronManEnergy.LOW_POWER ? IronManGui.ORANGE : IronManGui.CYAN, labelCol, c.available, cost);
		}
		row(g, ix, y + 37, iw, Component.translatable("screen.projecthero.suit_call.integrity").getString(), c.integrityFrac, maxI,
				c.integrityFrac < 0.3f ? IronManGui.RED : IronManGui.GREEN, labelCol, c.available);

		String where = c.available && repeatersOn() && repeaterCall(c.source)
				// v0.17.7 (user): Micro-Repeaters -- where, how far, the ETA and the energy the call takes off the suit
				? Component.translatable("screen.projecthero.suit_call.repeater_where",
						Component.translatable(c.source == IronManSuitListPayload.SOURCE_SENTRY ? "screen.projecthero.suit_call.repeater_sentry"
								: "screen.projecthero.suit_call.repeater_rack"), c.distance,
						Math.max(1, Math.round(com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.etaTicks(
								c.source == IronManSuitListPayload.SOURCE_SENTRY, c.distance) / 20f))).getString()
				: !c.available && repeatersOn() && repeaterCall(c.source) && c.energyFrac >= 0f
						? Component.translatable("screen.projecthero.suit_call.repeater_low_power",
								Math.round(repeaterCost(c.suitId, c.distance) * 100f)).getString()
				: c.available || c.source == IronManSuitListPayload.SOURCE_ABROAD
				? Component.translatable(IronManUiLayout.locationKey(c.source), c.distance).getString()
				: c.source == IronManSuitListPayload.SOURCE_PLATFORM // v0.15.1: reachable, but no glasses
						? Component.translatable(repeatersOn() ? "screen.projecthero.suit_call.repeaters_mk6_only" // v0.17.7
								: "screen.projecthero.suit_call.needs_glasses").getString()
						: Component.translatable("screen.projecthero.suit_call.unreachable").getString();
		int whereCol = !c.available ? IronManGui.TEXT_MUTED
				: c.source == IronManSuitListPayload.SOURCE_INVENTORY ? IronManGui.GREEN
				: c.source == IronManSuitListPayload.SOURCE_SEND_BACK || c.source == IronManSuitListPayload.SOURCE_SENTRY || c.source == IronManSuitListPayload.SOURCE_ABROAD ? IronManGui.GOLD
				: IronManGui.CYAN;
		g.fill(ix, y + 61, ix + 3, y + 64, whereCol);
		g.drawString(font, IronManGui.fit(font, where, iw - 6), ix + 6, y + 59, whereCol, false);
	}

	/** Label + percentage line, then a Slab bar with the exact amount inside. A negative fraction = unknown. */
	private void row(GuiGraphics g, int x, int y, int w, String label, float frac, float max, int fill, int labelCol,
			boolean available) {
		row(g, x, y, w, label, frac, max, fill, labelCol, available, null);
	}

	/** {@code cost} non-null: a short whole-number % with the cost after it in orange ("100% -3%"), so it never meets the label. */
	private void row(GuiGraphics g, int x, int y, int w, String label, float frac, float max, int fill, int labelCol,
			boolean available, String cost) {
		g.drawString(font, label, x, y, labelCol, false);
		String pct = frac < 0 ? "--" : cost != null ? Math.round(frac * 100f) + "%" : IronManUiLayout.pct(frac);
		int right = x + w;
		if (cost != null) {
			g.drawString(font, cost, right - font.width(cost), y, IronManGui.ORANGE, false);
			right -= font.width(cost) + 3;
		}
		g.drawString(font, pct, right - font.width(pct), y, available ? IronManGui.TEXT : IronManGui.TEXT_MUTED, false);
		float f = Math.max(0f, frac);
		IronManGui.slab(g, font, x + 1, y + 10, w - 2, f, available ? fill : 0xFF3A4048,
				frac < 0 || max <= 0 ? "" : IronManUiLayout.exact(f * max, max));
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (!cards.isEmpty()) {
			syncBar();
			if (bar.mouseClicked(mx, my, button)) {
				scroll = bar.offset();
				return true;
			}
		}
		if (button == 0 && hovered >= 0 && hovered < cards.size()) {
			// v0.17.7 (user): no PILOT button any more ("remove the ability to pilot the suits")
			pick(cards.get(hovered));
			return true;
		}
		if (button == 1 && hovered >= 0 && hovered < cards.size()) {
			Card c = cards.get(hovered);
			if (c.source == IronManSuitListPayload.SOURCE_SENTRY && !hasShiftDown()) { // v0.18.11 (user): home to its platform, also one too low to come
				ClientPlayNetworking.send(new IronManCallSuitPayload(c.suitId, IronManSuitListPayload.SOURCE_SEND_HOME));
				onClose();
				return true;
			}
			pinned = pinned == hovered ? -1 : hovered; // v0.14.29: pin / unpin the comparison suit
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		if (cards.isEmpty()) {
			return true;
		}
		syncBar();
		bar.mouseScrolled(dy);
		scroll = bar.offset();
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (bar.mouseDragged(mx, my, button)) {
			scroll = bar.offset();
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		boolean was = bar.mouseReleased(button);
		return super.mouseReleased(mx, my, button) || was;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (!cards.isEmpty()) {
			int cols = IronManSuitCompare.columns(width);
			int step = switch (key) {
				case GLFW.GLFW_KEY_RIGHT -> 1;
				case GLFW.GLFW_KEY_LEFT -> -1;
				case GLFW.GLFW_KEY_DOWN -> cols;
				case GLFW.GLFW_KEY_UP -> -cols;
				default -> 0;
			};
			if (step != 0) {
				int avail = 0;
				for (Card c : cards) {
					avail += c.available ? 1 : 0;
				}
				if (avail > 0) {
					int next = focused < 0 ? 0 : Math.max(0, Math.min(avail - 1, focused + step));
					focused = next; // available cards are sorted first, so 0..avail-1 are all pickable
					scroll = IronManSuitCompare.scrollToShow(focused, width, height, scroll, cards.size());
				}
				return true;
			}
			if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE)
					&& focused >= 0 && focused < cards.size()) {
				pick(cards.get(focused));
				return true;
			}
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
