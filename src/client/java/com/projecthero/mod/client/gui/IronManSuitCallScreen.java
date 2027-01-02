package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.ironman.suit.SuitSummon;
import com.projecthero.mod.ironman.ui.IronManSuitCompare;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.network.SuitOrderPayload;
import com.projecthero.mod.network.SuitStatusPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.Util;

/**
 * The Armour menu (N; v0.14.21 "call armour" picker): a scrollable grid with a card for every suit of yours, wherever it is. Each shows a slowly
 * turning 3D preview of that mark, its name, CHARGE and INTEGRITY Slab bars with the exact values, what it is doing and how far away, and in its
 * bottom line whether it can be called, or in a few words why not, with a Send home button. The one you wear comes first, then those that can
 * come. What the cards say and may do is the server's ({@code SuitStatus}, {@code SuitSummon}).
 *
 * <p>v0.14.29 (agent D): a compare panel to the right of the grid sets the hovered / focused card side by side with
 * the worn suit, else a right-click-pinned card, else the last active suit (layout + numbers:
 * {@link IronManSuitCompare}).
 *
 * <p>Mouse: click a card to call it, right-click sends it home, Shift + right-click (or a right-click on one that can't go) pins it as the
 * comparison, wheel scrolls. Keyboard: arrows move, Enter / Space calls, Esc closes. Layout numbers: {@link IronManUiLayout} (gametested to fit
 * 320 x 240).
 */
public final class IronManSuitCallScreen extends Screen {
	private record Card(SuitStatusPayload.Row live) {
		String suitId() {
			return live.suitId();
		}

		/** v0.18.12 (user): it can't come and the card is only darker, with no word of why. */
		boolean unsaid() {
			return SuitSummon.unsaid(live.why());
		}

		/** Can it be sent to somebody, or is there a reason to give? */
		boolean mute() {
			return SuitSummon.unsaid(live.send());
		}

		boolean living() {
			return com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(suitId());
		}

		/** A click brings it. */
		boolean available() {
			return live.why().isEmpty();
		}

		boolean worn() {
			return live.state() == SuitStatus.State.WORN.ordinal();
		}

		/** v0.18.12: a squad mate or pet has it, or is about to. */
		boolean lent() {
			return live.state() == SuitStatus.State.LENT.ordinal();
		}

		/** Is there anything to send home (it may still be refused)? */
		boolean out() {
			return !SuitSummon.NOTHING.equals(live.home());
		}

		boolean canGoHome() {
			return live.home().isEmpty();
		}

		float energyFrac() {
			return frac(live.charge());
		}

		float integrityFrac() {
			return frac(live.integrity());
		}
	}

	/** v0.18.11 (user): something to click that is drawn, not a widget (it moves with the list). */
	private record Hit(Rect at, Component hint, Runnable run) {
	}

	/** v0.18.11 (user): what every suit is doing, as the server last said. Names and numbers only. */
	private static List<SuitStatusPayload.Row> live = List.of();
	/** How many of their suits still fight at the House Party that is on; -1 = none is. */
	private static int partySize = -1;
	private static final int LIVE_EVERY = 10;

	private final List<Hit> hits = new ArrayList<>();
	/** The suit whose orders are open in the panel, or null: the panel then compares whatever is under the mouse. */
	private String chosen;
	private int ticks;

	/** v0.18.12 (user): who the suit in the panel could be sent to, as the server last said; null = not heard yet. */
	private com.projecthero.mod.network.SuitMatesPayload mates;
	/** The panel shows that list instead of the orders. */
	private boolean sending;

	/** The server's answer to {@link SuitOrderPayload#MATES}. */
	public static void mates(net.minecraft.client.Minecraft mc, com.projecthero.mod.network.SuitMatesPayload p) {
		if (mc.screen instanceof IronManSuitCallScreen open && p.suitId().equals(open.chosen)) {
			open.mates = p;
		}
	}

	/** The server's answer to {@link SuitOrderPayload#WATCH}. */
	public static void status(net.minecraft.client.Minecraft mc, List<SuitStatusPayload.Row> rows, int fighting) {
		live = List.copyOf(rows);
		partySize = fighting;
		if (mc.screen instanceof IronManSuitCallScreen open) {
			open.fill();
		}
	}

	private void order(int action, String suitId, int number) {
		ClientPlayNetworking.send(new SuitOrderPayload(action, suitId, number, ""));
	}

	@Override
	public void tick() {
		if (ticks++ % LIVE_EVERY == 0) {
			order(SuitOrderPayload.WATCH, "", 0);
			if (sending && chosen != null) {
				order(SuitOrderPayload.MATES, chosen, 0);
			}
		}
	}

	private final List<Card> cards = new ArrayList<>();
	private int scroll;
	private int focused = -1;
	private int hovered = -1;
	/** v0.14.29: the right-click-pinned comparison card (index into {@link #cards}), -1 = none. */
	private int pinned = -1;
	private final long openedAt = Util.getMillis();

	public IronManSuitCallScreen() {
		super(Component.translatable("screen.projecthero.suit_call.title"));
	}

	private TonyStarkState state() {
		return minecraft != null && minecraft.player != null
				? minecraft.player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null) : null;
	}

	@Override
	protected void init() {
		fill();
		int bw = Math.min(100, (width - 4 * IronManUiLayout.GRID_MARGIN) / 3);
		addRenderableWidget(new IronManGui.StarkButton(width / 2 - bw / 2, height - 22, bw, 16,
				Component.translatable("screen.projecthero.suit_call.close"), this::onClose));
		warnings = addRenderableWidget(new IronManGui.StarkButton(IronManUiLayout.GRID_MARGIN, height - 22, bw, 16, Component.empty(),
				() -> order(SuitOrderPayload.WARNINGS, "", orders().quiet() ? 1 : 0)));
		Rect all = IronManUiLayout.allHome(width);
		allHome = com.projecthero.mod.ironman.extremis.Extremis.has(minecraft.player) ? addRenderableWidget(new IronManGui.StarkButton(all.x(), all.y(), all.w(), all.h(),
				Component.translatable("screen.projecthero.suit_call.all_home"), () -> order(SuitOrderPayload.SEND_ALL_HOME, "", 0))) : null; // v0.18.11 (user): only with the virus
		TargetingButton.line(this, IronManUiLayout.targeting(width), this::addRenderableWidget); // v0.18.12 (user)
		Rect p = IronManSuitCompare.panel(width, height);
		party = com.projecthero.mod.ironman.suit.HouseParty.mayHold(minecraft.player) ? addRenderableWidget(new IronManGui.StarkButton(
				width - IronManUiLayout.GRID_MARGIN - bw, height - 22, bw, 16, Component.empty(), () -> {
					order(SuitOrderPayload.PARTY, "", 0);
					onClose();
				})) : null; // v0.18.11 (user): only with the House Party Protocol on, or the Extremis virus
		int x = p.x() + IronManSuitCompare.PAD, w = IronManSuitCompare.innerWidth(), y = p.bottom() - IronManSuitCompare.PAD - 30, half = (w - 2) / 2;
		String had = nameBox == null ? "" : nameBox.getValue();
		nameBox = addRenderableWidget(new EditBox(font, x, y, w, 14, order("name")));
		nameBox.setMaxLength(SuitOrders.NAME_LENGTH);
		nameBox.setHint(order("name"));
		nameBox.setValue(had);
		nameAdd = addRenderableWidget(new IronManGui.StarkButton(x, y + 16, half, 14, order("save"), () -> nameNow(SuitOrderPayload.PLACE_SAVE)));
		routeAdd = addRenderableWidget(new IronManGui.StarkButton(x + w - half, y + 16, half, 14, order("route_add"), () -> nameNow(SuitOrderPayload.ROUTE_ADD)));
	}

	private IronManGui.StarkButton party, routeAdd, allHome;

	/** The House Party button's words: go, or how long until it can. */
	static Component partyLabel() {
		net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		if (partySize >= 0) { // it is on: how many still stand
			return Component.translatable("screen.projecthero.suit_call.party_end", partySize);
		}
		long wait = minecraft.level == null || minecraft.player == null ? 0 : SuitOrders.of(minecraft.player).partyAt() - minecraft.level.getGameTime();
		return wait <= 0 ? Component.translatable("screen.projecthero.suit_call.party") : Component.translatable("screen.projecthero.suit_call.party_wait", (wait + 1199) / 1200);
	}

	private IronManGui.StarkButton warnings;


	private SuitOrders orders() {
		return minecraft == null || minecraft.player == null ? SuitOrders.NONE : SuitOrders.of(minecraft.player);
	}

	private static float frac(int percent) {
		return percent < 0 ? -1f : percent / 100f;
	}

	/** The cards, from what the suits are doing now. Whoever has the focus or the panel keeps it. */
	private void fill() {
		String had = focused >= 0 && focused < cards.size() ? cards.get(focused).suitId() : null, pin = pinned >= 0 && pinned < cards.size() ? cards.get(pinned).suitId() : null;
		cards.clear();
		live.stream().filter(r -> IronManSuits.byId(r.suitId()) != null).map(Card::new).forEach(cards::add);
		cards.sort(java.util.Comparator.comparingInt((Card c) -> c.worn() ? 0 : c.available() ? 1 : 2).thenComparingInt(c -> mark(c.suitId())));
		focused = index(had);
		pinned = index(pin);
		if (chosen != null && index(chosen) < 0) {
			chosen = null;
		}
		for (int i = 0; focused < 0 && i < cards.size(); i++) {
			focused = cards.get(i).available() ? i : -1;
		}
		focused = focused < 0 && !cards.isEmpty() ? 0 : focused;
		scroll = Math.max(0, Math.min(scroll, IronManSuitCompare.maxScroll(cards.size(), width, height)));
	}

	private int index(String suitId) {
		for (int i = 0; i < cards.size(); i++) {
			if (cards.get(i).suitId().equals(suitId)) {
				return i;
			}
		}
		return -1;
	}

	/** Micro-Repeaters, or Extremis: such a suit comes in twelve parts, so its card says how long that takes. */
	private boolean inParts(Card c) {
		return minecraft != null && minecraft.player != null && wornSuitId() == null && com.projecthero.mod.ironman.suit.MicroRepeaterCall.may(minecraft.player, c.suitId());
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
		if (c.available()) {
			order(SuitOrderPayload.CALL, c.suitId(), 0);
			onClose();
		} else if (!c.worn()) {
			order(SuitOrderPayload.CALL, c.suitId(), 0); // (its line says why not, with the suit's name)
		}
	}

	private void sendHome(Card c) {
		order(SuitOrderPayload.SEND_HOME, c.suitId(), 0);
		if (c.worn() && c.canGoHome()) {
			onClose(); // (to see it leave)
		}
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
		warnings.setMessage(Component.translatable("screen.projecthero.suit_call.warnings", onOff(!orders().quiet())));
		if (party != null) {
			party.setMessage(partyLabel());
		}
		hits.clear();
		nameBox.visible = nameAdd.visible = routeAdd.visible = false; // (over the panel, which is drawn after the widgets)
		super.render(g, mouseX, mouseY, partialTick);
		g.drawCenteredString(this.font, this.title.copy().withStyle(s -> s.withBold(true)), IronManUiLayout.suitCallTitleX(width), 8, IronManGui.CYAN);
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
			renderCard(g, cards.get(i), r, hot || i == focused, secs + i * 0.7f, i == pinned, mouseX, mouseY);
			renderChooser(g, cards.get(i), IronManSuitCompare.chooser(r), mouseX, mouseY);
		}
		g.disableScissor();

		syncBar();
		bar.renderGlass(g, IronManGui.CYAN_DIM, mouseX, mouseY);
		if (chosen == null) {
			renderCompare(g);
		} else {
			renderChosen(g, cards.get(index(chosen)), mouseX, mouseY);
		}
		nameBox.visible = nameAdd.visible = routeAdd.visible = naming();
		if (naming()) {
			nameBox.render(g, mouseX, mouseY, partialTick);
			nameAdd.render(g, mouseX, mouseY, partialTick);
			routeAdd.render(g, mouseX, mouseY, partialTick);
		} else if (nameBox.isFocused()) {
			setFocused(null);
		}
		Card over = hovered >= 0 && hovered < cards.size() ? cards.get(hovered) : null;
		Hit on = hitAt(mouseX, mouseY);
		boolean abroad = over != null && over.live.source() == IronManSuitListPayload.SOURCE_ABROAD;
		Component line = on != null ? on.hint : over == null ? Component.translatable("screen.projecthero.suit_call.hint")
				: over.live.partyWorn() && over.live.integrity() < 100 ? partyWorn()
				: abroad ? Component.translatable("screen.projecthero.suit_call.abroad_way_" + over.live.way(), com.projecthero.mod.server.ServerRulesText.dim(net.minecraft.resources.ResourceLocation.parse(over.live.where())), Math.max(0, over.live.cost())) // v0.18.11 (user): what it takes, before the click
				: over.unsaid() ? Component.translatable("screen.projecthero.suit_call." + (over.canGoHome() ? "hint_dark_home" : "hint_dark"))
				: !over.available() && !over.worn() ? Component.translatable("screen.projecthero.suit_call.why_long." + over.live.why())
				: Component.translatable("screen.projecthero.suit_call.hint" + (over.worn() ? over.canGoHome() ? "_worn" : "_worn_stays" : wornSuitId() != null ? over.canGoHome() ? "_swap_home" : "_swap" : over.canGoHome() ? "_home" : ""));
		if (on == null && over != null && over.available() && !over.worn() && com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(over.suitId())) {
			line = Component.translatable("screen.projecthero.suit_call.no_extremis").append(" · ").append(line);
		}
		String hint = IronManGui.fit(font, line.getString(), width - 12);
		int col = abroad ? IronManGui.GOLD : IronManGui.TEXT;
		if (said != null && said != saidBefore) { // what the last click came to
			hint = IronManGui.fit(font, said.getString(), width - 12);
			col = said.getStyle().getColor() != null ? 0xFF000000 | said.getStyle().getColor().getValue() : IronManGui.TEXT;
		}
		int half = Math.max(96, this.font.width(hint) / 2 + 5); // v0.18.11: hides the hearts and the food behind it
		g.fill(width / 2 - half, height - 40, width / 2 + half, height - 25, 0xFF101A26);
		g.renderOutline(width / 2 - half, height - 40, half * 2, 15, IronManGui.PANEL_BORDER);
		g.drawCenteredString(this.font, hint, width / 2, height - 36, col);
	}

	private Component said, saidBefore;
	private boolean heard;

	/** v0.18.11: the line over the hotbar, which this screen hides with the rest of the HUD. One from before it opened is not its business. */
	public void said(Component line) {
		if (!heard) {
			heard = true;
			saidBefore = line;
		}
		said = line;
	}

	// ------------------------------------------------------------------ v0.18.11 (user): one suit's status and orders

	private static Component onOff(boolean on) {
		return Component.translatable(on ? "options.on" : "options.off");
	}

	private Hit hitAt(double x, double y) {
		for (Hit h : hits) {
			if (h.at.contains(x, y)) {
				return h;
			}
		}
		return null;
	}

	private void renderChooser(GuiGraphics g, Card c, Rect r, int mouseX, int mouseY) {
		boolean open = c.suitId().equals(chosen), hot = r.contains(mouseX, mouseY);
		int col = open ? IronManGui.GOLD : hot ? IronManGui.CYAN : IronManGui.TEXT_DIM;
		for (int i = 0; i < 3; i++) {
			g.fill(r.x() + 2, r.y() + 2 + i * 3, r.right() - 2, r.y() + 3 + i * 3, col);
		}
		if (r.y() >= viewTop() && r.bottom() <= viewBottom()) {
			hits.add(new Hit(r, Component.translatable("screen.projecthero.suit_call.orders_hint"), () -> {
				chosen = open ? null : c.suitId();
				show(tab);
			}));
		}
	}

	private static Component partyWorn() {
		return Component.translatable("screen.projecthero.suit_platform.party_worn", IronManEnergy.REPAIR_SECONDS / 60);
	}

	/** What a suit is doing, short enough for its card. */
	private static Component doing(SuitStatusPayload.Row r) {
		if (r.state() == SuitStatus.State.LENT.ordinal()) { // v0.18.12 (user): who has it
			return r.who().isEmpty() ? Component.translatable("screen.projecthero.suit_call.state.lent_back")
					: r.who().startsWith(">") ? Component.translatable("screen.projecthero.suit_call.state.lent_to", r.who().substring(1))
					: Component.translatable("screen.projecthero.suit_call.state.lent_with", r.who());
		}
		if (r.partyWorn() && r.integrity() < 100 && r.state() <= SuitStatus.State.CHARGING.ordinal()) {
			return Component.translatable("screen.projecthero.suit_call.state.party_worn");
		}
		return Component.translatable("screen.projecthero.suit_call.state." + SuitStatus.State.of(r.state()).name().toLowerCase(java.util.Locale.ROOT));
	}

	private void tab(GuiGraphics g, Rect r, String key, boolean on, Runnable run, int mouseX, int mouseY) {
		boolean hot = r.contains(mouseX, mouseY);
		g.fill(r.x(), r.y(), r.right(), r.bottom(), on ? 0xF0183044 : 0xC0101318);
		g.fill(r.x(), r.bottom() - 1, r.right(), r.bottom(), on ? IronManGui.CYAN : IronManGui.PANEL_BORDER);
		String s = IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.tab." + key).getString(), r.w() - 4);
		g.drawString(font, s, r.x() + (r.w() - font.width(s)) / 2, r.y() + 2, on || hot ? IronManGui.TEXT : IronManGui.TEXT_DIM, false);
		hits.add(new Hit(r, Component.translatable("screen.projecthero.suit_call.tab." + key + ".hint"), run));
	}

	private void renderChosen(GuiGraphics g, Card c, int mouseX, int mouseY) {
		Rect p = IronManSuitCompare.panel(width, height);
		tab(g, IronManSuitCompare.tab(p, 0, 3), "orders", tab == Tab.ORDERS, () -> show(Tab.ORDERS), mouseX, mouseY);
		tab(g, IronManSuitCompare.tab(p, 1, 3), "jobs", tab == Tab.JOBS, () -> show(Tab.JOBS), mouseX, mouseY);
		tab(g, IronManSuitCompare.tab(p, 2, 3), "compare", tab == Tab.COMPARE, () -> show(Tab.COMPARE), mouseX, mouseY);
		if (tab == Tab.COMPARE) {
			renderCompare(g, IronManSuitCompare.underTabs(p), index(chosen));
			return;
		}
		p = IronManSuitCompare.underTabs(p);
		IronManGui.panel(g, p.x(), p.y(), p.w(), p.h(), IronManGui.PANEL_BG, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
		int x = p.x() + IronManSuitCompare.PAD, y = p.y() + IronManSuitCompare.PAD, w = IronManSuitCompare.innerWidth(), bottom = p.bottom() - IronManSuitCompare.PAD;
		IronManSuit suit = IronManSuits.byId(c.suitId());
		y = drawWrapped(g, Component.translatable(suit.nameKey()).withStyle(s -> s.withBold(true)), x, y, w, bottom, IronManGui.GOLD);
		SuitStatusPayload.Row r = c.live;
		if (r != null) {
			Component line = r.eta() >= 0 ? Component.translatable("screen.projecthero.suit_call.status_eta", doing(r), r.eta())
					: r.distance() > 0 ? Component.translatable("screen.projecthero.suit_call.status_far", doing(r), r.distance()) : doing(r);
			y = drawWrapped(g, line, x, y, w, bottom, IronManGui.CYAN);
			if (y > 0 && !r.where().isEmpty()) {
				y = drawWrapped(g, com.projecthero.mod.server.ServerRulesText.dim(net.minecraft.resources.ResourceLocation.parse(r.where())), x, y, w, bottom, IronManGui.TEXT_DIM);
			}
		}
		if (y > 0 && r != null && r.partyWorn()) { // (user) why its repair takes so long
			y = drawWrapped(g, partyWorn(), x, y, w, bottom, IronManGui.GOLD);
		}
		if (y < 0) {
			return;
		}
		y += 3;
		if (sending) {
			rows(g, mateRows(c, w), x, y, w, bottom, mouseX, mouseY);
			return;
		}
		if (c.living()) { // v0.18.12 (user): it stands by itself and takes no jobs, but it goes where it is sent
			rows(g, trips(c), x, y, w, bottom, mouseX, mouseY);
			return;
		}
		if (!com.projecthero.mod.ironman.entity.SentrySend.kind(c.suitId())) {
			drawWrapped(g, Component.translatable(suit.hulkbuster() ? "screen.projecthero.suit_call.orders_hulkbuster" : "screen.projecthero.suit_call.orders_old"),
					x, y, w, bottom, IronManGui.TEXT_MUTED);
			return;
		}
		rows(g, tab == Tab.ORDERS ? orderRows(c) : jobRows(c), x, y, w, naming() ? nameBox.getY() - 3 : bottom, mouseX, mouseY);
	}

	private enum Tab { ORDERS, JOBS, COMPARE }

	/** One line of the panel. {@code run} null = a heading; {@code cross}: what the x at its end does, or null. */
	private record Line(String label, String right, int rightCol, int col, Component hint, Runnable run, Runnable cross, List<net.minecraft.world.item.ItemStack> icons, java.util.UUID face) {
		Line(String label, String right, int rightCol, int col, Component hint, Runnable run, Runnable cross, List<net.minecraft.world.item.ItemStack> icons) {
			this(label, right, rightCol, col, hint, run, cross, icons, null);
		}

		Line(String label, String right, int rightCol, int col, Component hint, Runnable run, Runnable cross) {
			this(label, right, rightCol, col, hint, run, cross, List.of());
		}

	}

	private Tab tab = Tab.ORDERS;
	private int panelScroll;
	private EditBox nameBox;
	private IronManGui.StarkButton nameAdd;

	private void show(Tab t) {
		tab = t;
		panelScroll = 0;
		sending = false;
	}

	/** Is there a name to type in the panel right now? */
	private boolean naming() {
		return chosen != null && !sending && tab == Tab.JOBS && com.projecthero.mod.ironman.entity.SentrySend.kind(chosen);
	}

	private static Component order(String key, Object... args) {
		return Component.translatable("screen.projecthero.suit_call.order." + key, args);
	}

	private Line toggle(String key, boolean on, Runnable run) {
		return new Line(order(key).getString(), onOff(on).getString(), on ? IronManGui.GREEN : IronManGui.TEXT_MUTED, IronManGui.TEXT, order(key + ".hint"), run, null);
	}

	private static Line heading(String key) {
		return new Line(order(key).getString(), "", 0, IronManGui.GOLD, null, null, null);
	}

	/** v0.18.12 (user): to somebody, back from them, or home. */
	private List<Line> trips(Card c) {
		List<Line> out = new ArrayList<>();
		if (c.lent()) {
			out.add(new Line(order("call_back").getString(), "", 0, IronManGui.CYAN, callBackHint(c), () -> order(SuitOrderPayload.CALL_BACK, c.suitId(), 0), null));
		} else {
			out.add(new Line(order("send").getString(), "", 0, c.live.send().isEmpty() ? IronManGui.CYAN : IronManGui.TEXT_MUTED, sendHint(c), () -> openSend(c), null));
		}
		if ((c.lent() || c.living()) && c.out()) { // (the others have it among their jobs)
			out.add(new Line(order("home").getString(), "", 0, c.canGoHome() ? IronManGui.CYAN : IronManGui.TEXT_MUTED, homeHint(c), () -> sendHome(c), null));
		}
		return out;
	}

	private static Component callBackHint(Card c) {
		return order(c.living() ? "call_back.living.hint" : "call_back.hint");
	}

	private Component homeHint(Card c) {
		return !c.canGoHome() ? SuitSummon.unsaid(c.live.home()) ? order("home.hint") : Component.translatable("screen.projecthero.suit_call.why_long." + c.live.home())
				: c.lent() ? order("home_off.hint")
				: c.worn() && com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(c.suitId()) && com.projecthero.mod.ironman.extremis.Extremis.has(minecraft.player) ? order("home_back.hint") : order("home.hint");
	}

	/** What it does by itself, and what it is the favourite for. */
	private List<Line> orderRows(Card c) {
		List<Line> out = new ArrayList<>();
		SuitOrders o = orders();
		boolean comes = o.emergency(c.suitId()), charges = o.goHomeLow().contains(c.suitId());
		out.add(toggle("emergency", comes, () -> order(SuitOrderPayload.EMERGENCY, c.suitId(), comes ? 0 : 1)));
		boolean squad = o.squadMayUse(c.suitId());
		out.addAll(0, trips(c)); // v0.18.12 (user)
		out.add(toggle("squad", squad, () -> order(SuitOrderPayload.SQUAD_MAY_USE, c.suitId(), squad ? 0 : 1)));
		out.add(toggle("charge", charges, () -> order(SuitOrderPayload.GO_HOME_LOW, c.suitId(), charges ? 0 : 1)));
		out.add(heading("favourite"));
		for (int i = 0; i < SuitOrders.FAVOURITES.size(); i++) {
			String what = SuitOrders.FAVOURITES.get(i);
			boolean on = c.suitId().equals(o.favourites().get(what));
			int number = i;
			out.add(toggle("favourite." + what, on, () -> order(SuitOrderPayload.FAVOURITE, on ? "" : c.suitId(), number)));
		}
		return out;
	}

	private static Component sendHint(Card c) {
		return c.live.send().isEmpty() || c.mute() ? order(c.living() ? "send.living.hint" : "send.hint") : Component.translatable("screen.projecthero.suit_call.why_long." + c.live.send());
	}

	/** v0.18.12 (user): the panel lists who could have it. */
	private void openSend(Card c) {
		if (c.mute()) {
			return; // (only darker)
		}
		chosen = c.suitId();
		show(Tab.ORDERS);
		sending = true;
		mates = null;
		order(SuitOrderPayload.MATES, chosen, 0);
	}

	/** Squad mates and pets: face, name, how far; a click sends it, and under those who can't have it, why. */
	private List<Line> mateRows(Card c, int w) {
		List<Line> out = new ArrayList<>();
		out.add(new Line(order("send.back").getString(), "", 0, IronManGui.TEXT_DIM, order("send.back.hint"), () -> show(Tab.ORDERS), null));
		if (c.mute()) {
			return out;
		}
		if (c.lent() || !c.live.send().isEmpty()) {
			wrapped(out, Component.translatable("screen.projecthero.suit_call.why_long." + (c.lent() ? "lent" : c.live.send())), w, IronManGui.ORANGE);
			return out;
		}
		out.add(heading("send.to"));
		if (mates == null || !mates.suitId().equals(c.suitId())) {
			return out; // (the answer is on its way)
		}
		for (com.projecthero.mod.network.SuitMatesPayload.Mate m : mates.mates()) {
			boolean can = m.why().isEmpty();
			out.add(new Line(m.name(), m.distance() >= 0 ? m.distance() + "m" : "", IronManGui.TEXT_DIM, can ? IronManGui.CYAN : IronManGui.TEXT_MUTED,
					can ? order("send.mate.hint", m.name()) : Component.translatable("screen.projecthero.suit_call.mate_long." + m.why()), () -> {
						text(SuitOrderPayload.SEND_TO, c.suitId(), m.id().toString());
						if (can) {
							onClose();
						}
					}, null, m.pet() ? List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE)) : List.of(), m.pet() ? null : m.id()));
			if (!can) {
				wrapped(out, Component.translatable("screen.projecthero.suit_call.mate." + m.why()), w, IronManGui.ORANGE);
			}
		}
		if (mates.mates().stream().allMatch(com.projecthero.mod.network.SuitMatesPayload.Mate::pet)) { // nobody in the squad (pets don't count)
			wrapped(out, order("send.nobody"), w, IronManGui.TEXT_DIM);
		}
		return out;
	}

	/** {@code text} as as many plain lines as it takes. */
	private void wrapped(List<Line> out, Component text, int w, int col) {
		for (var part : font.getSplitter().splitLines(text, w - 6, net.minecraft.network.chat.Style.EMPTY)) {
			out.add(new Line(part.getString(), "", 0, col, null, null, null));
		}
	}

	private List<Line> jobRows(Card c) {
		List<Line> out = new ArrayList<>();
		if (c.canGoHome() && !c.lent()) { // (somebody has it: among its orders)
			out.add(new Line(order("home").getString(), "", 0, IronManGui.CYAN, order("home.hint"), () -> {
				sendHome(c);
			}, null));
		}
		out.add(heading("places"));
		for (SuitOrders.Place at : orders().places()) {
			boolean here = minecraft.player.level().dimension() == at.pos().dimension();
			String far = here ? (int) Math.sqrt(at.pos().pos().distSqr(minecraft.player.blockPosition())) + "m" : "";
			out.add(new Line(at.name(), far, IronManGui.TEXT_DIM, here ? IronManGui.CYAN : IronManGui.TEXT_MUTED,
					here ? order("place.hint") : order("place.elsewhere", com.projecthero.mod.server.ServerRulesText.dim(at.pos().dimension())),
					() -> {
						if (here) {
							ClientPlayNetworking.send(new SuitOrderPayload(SuitOrderPayload.PLACE_GO, c.suitId(), 0, at.name()));
							onClose();
						}
					}, () -> text(SuitOrderPayload.PLACE_DROP, "", at.name())));
		}
		out.add(heading("patrols"));
		for (SuitOrders.Route r : orders().routes()) {
			boolean here = minecraft.player.level().dimension() == r.dimension(), goes = here && r.points().size() >= SuitOrders.MIN_POINTS;
			out.add(new Line(r.name(), r.points().size() + "/" + SuitOrders.MAX_POINTS, IronManGui.TEXT_DIM, goes ? IronManGui.CYAN : IronManGui.TEXT_MUTED,
					goes ? order("route.hint") : here ? order("route.few") : order("place.elsewhere", com.projecthero.mod.server.ServerRulesText.dim(r.dimension())),
					() -> {
						if (goes) {
							text(SuitOrderPayload.ROUTE_GO, c.suitId(), r.name());
							onClose();
						}
					}, () -> text(SuitOrderPayload.ROUTE_DROP, "", r.name())));
		}
		out.add(heading("cargo"));
		List<net.minecraft.world.item.ItemStack> in = c.live == null ? List.of() : c.live.cargo().stream()
				.map(x -> new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(x.item()), x.count())).toList();
		out.add(new Line(order("hold").getString(), in.size() + "/" + com.projecthero.mod.ironman.suit.SuitHold.SLOTS, IronManGui.TEXT_DIM, IronManGui.CYAN, order("hold.hint"),
				() -> order(SuitOrderPayload.HOLD, c.suitId(), 0), null));
		if (!in.isEmpty()) {
			out.add(new Line("", "", 0, 0, order("hold.hint"), () -> order(SuitOrderPayload.HOLD, c.suitId(), 0), null, in));
		}
		List<net.minecraft.resources.ResourceLocation> wanted = orders().wanted().getOrDefault(c.suitId(), List.of());
		for (net.minecraft.resources.ResourceLocation id : wanted) {
			out.add(new Line(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id).getDescription().getString(), "", 0, IronManGui.TEXT, order("wanted.hint"),
					() -> { }, () -> text(SuitOrderPayload.UNWANT, c.suitId(), id.toString()),
					List.of(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id)))));
		}
		if (wanted.size() < SuitOrders.MAX_WANTED) {
			net.minecraft.world.item.ItemStack held = minecraft.player.getMainHandItem();
			out.add(new Line(order("want").getString(), "", 0, held.isEmpty() ? IronManGui.TEXT_MUTED : IronManGui.TEXT,
					held.isEmpty() ? order("want.empty") : order("want.hint", held.getHoverName()), () -> order(SuitOrderPayload.WANT, c.suitId(), 0), null));
		}
		if (!wanted.isEmpty()) {
			out.add(new Line(order("fetch").getString(), "", 0, IronManGui.CYAN, order("fetch.hint"), () -> {
				order(SuitOrderPayload.FETCH, c.suitId(), 0);
				onClose();
			}, null));
		}
		return out;
	}

	private void text(int action, String suitId, String text) {
		ClientPlayNetworking.send(new SuitOrderPayload(action, suitId, 0, text));
	}

	/** The spot I stand on, under the typed name: a place, or the next point of a patrol (its name stays, for the points after it). */
	private void nameNow(int action) {
		String name = nameBox.getValue().strip();
		if (!name.isEmpty()) {
			text(action, "", name);
			if (action == SuitOrderPayload.PLACE_SAVE) {
				nameBox.setValue("");
			}
		}
	}

	private void rows(GuiGraphics g, List<Line> all, int x, int y, int w, int bottom, int mouseX, int mouseY) {
		int step = IronManSuitCompare.ORDER_H + 2, over = all.size() * step - 2 - (bottom - y);
		panelScroll = Math.max(0, Math.min(panelScroll, over));
		g.enableScissor(x, y, x + w, bottom);
		for (int i = 0; i < all.size(); i++) {
			Line l = all.get(i);
			Rect r = new Rect(x, y + i * step - panelScroll, w - (over > 0 ? 4 : 0), IronManSuitCompare.ORDER_H);
			if (r.bottom() <= y || r.y() >= bottom) {
				continue;
			}
			if (l.run == null) {
				g.drawString(font, IronManGui.fit(font, l.label, r.w()), r.x(), r.y() + 4, l.col, false);
				continue;
			}
			boolean in = mouseY >= y && mouseY < bottom && r.contains(mouseX, mouseY);
			box(g, r, in);
			int right = r.right() - 4;
			if (l.cross != null) {
				Rect k = new Rect(r.right() - 12, r.y(), 12, r.h());
				g.drawString(font, "x", k.x() + 3, r.y() + 3, in && k.contains(mouseX, mouseY) ? IronManGui.RED : IronManGui.TEXT_MUTED, false);
				if (in) {
					hits.add(new Hit(k, order("drop.hint"), l.cross));
				}
				right = k.x() - 1;
			}
			g.drawString(font, l.right, right - font.width(l.right), r.y() + 3, l.rightCol, false);
			int from = r.x() + 4;
			if (l.face != null) { // v0.18.12
				net.minecraft.client.multiplayer.PlayerInfo info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(l.face);
				net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, info != null ? info.getSkin() : net.minecraft.client.resources.DefaultPlayerSkin.get(l.face), from - 1, r.y() + 3, 8);
				from += 11;
			}
			for (net.minecraft.world.item.ItemStack icon : l.icons) { // (12 pixels each: nine fit the narrowest panel)
				g.pose().pushPose();
				g.pose().translate(from - 2, r.y() + 1, 0);
				g.pose().scale(0.75f, 0.75f, 1f);
				g.renderItem(icon, 0, 0);
				g.renderItemDecorations(font, icon, 0, 0);
				g.pose().popPose();
				from += 14;
			}
			g.drawString(font, IronManGui.fit(font, l.label, right - font.width(l.right) - from - 4), from, r.y() + 3, l.col, false);
			if (in) {
				hits.add(new Hit(r, l.hint, l.run));
			}
		}
		g.disableScissor();
		if (over > 0) { // more than fits: how far down this is
			int h = bottom - y, bar = Math.max(8, h * h / (h + over)), at = y + (h - bar) * panelScroll / over;
			g.fill(x + w - 2, y, x + w, bottom, 0x60101318);
			g.fill(x + w - 2, at, x + w, at + bar, IronManGui.CYAN_DIM);
		}
	}

	private static void box(GuiGraphics g, Rect r, boolean hot) {
		g.fill(r.x(), r.y(), r.right(), r.bottom(), hot ? 0xF0183044 : 0xE0101A26);
		g.renderOutline(r.x(), r.y(), r.w(), r.h(), hot ? IronManGui.CYAN : IronManGui.PANEL_BORDER);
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
			if (c.suitId().equals(suitId)) {
				return new Side(suitId, c.energyFrac(), c.integrityFrac());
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
		if (pinned >= 0 && pinned < cards.size() && !cards.get(pinned).suitId().equals(hoveredId)) {
			Card c = cards.get(pinned);
			return new Side(c.suitId(), c.energyFrac(), c.integrityFrac());
		}
		TonyStarkState st = state();
		String last = st == null ? null : st.activeSuit;
		if (last != null && !last.isEmpty() && !last.equals(hoveredId) && IronManSuits.byId(last) != null) {
			return sideFor(last);
		}
		return null;
	}

	private void renderCompare(GuiGraphics g) {
		renderCompare(g, IronManSuitCompare.panel(width, height), hovered >= 0 ? hovered : focused);
	}

	private void renderCompare(GuiGraphics g, Rect p, int idx) {
		IronManGui.panel(g, p.x(), p.y(), p.w(), p.h(), IronManGui.PANEL_BG, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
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
		IronManSuit a = IronManSuits.byId(c.suitId());
		if (a == null) {
			return;
		}
		Side bSide = baseline(c.suitId());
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
			g.drawString(font, IronManGui.fit(font, Component.translatable(stat == IronManSuitCompare.Stat.INTEGRITY && com.projecthero.mod.ironman.suit.EraFour.nano(a.id())
					&& (b == null || com.projecthero.mod.ironman.suit.EraFour.nano(b.id())) ? "screen.projecthero.ironman_comic.nanites" : stat.key).getString(), IronManSuitCompare.LABEL_W - 2),
					x, ry, IronManGui.TEXT_DIM, false);
			float va = IronManSuitCompare.value(a, stat, c.energyFrac(), c.integrityFrac());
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

	private void renderCard(GuiGraphics g, Card c, Rect r, boolean hot, float secs, boolean pin, int mouseX, int mouseY) {
		boolean lit = c.available() || c.worn();
		IronManSuit suit = IronManSuits.byId(c.suitId());
		int x = r.x();
		int y = r.y();
		int bg = lit ? (hot ? 0xF0102030 : IronManGui.PANEL_BG) : 0xC0080A0E;
		int border = pin ? IronManGui.GOLD : hot ? lit ? IronManGui.CYAN : IronManGui.CYAN_DIM : c.worn() ? IronManGui.GREEN : lit ? IronManGui.PANEL_BORDER : 0xFF22282F;
		IronManGui.panel(g, x, y, r.w(), r.h(), bg, border, c.worn() ? IronManGui.GREEN : lit ? (hot ? IronManGui.CYAN : IronManGui.CYAN_DIM) : 0xFF2A3038);

		// 3D preview
		int px0 = x + 3;
		int py0 = y + 3;
		int px1 = px0 + IronManUiLayout.CARD_PREVIEW_W;
		int py1 = y + IronManUiLayout.CARD_TOP_H - 1;
		IronManGui.well(g, px0, py0, px1 - px0, py1 - py0);
		IronManGui.suitPreview(g, px0 + 1, py0 + 1, px1 - 1, py1 - 1, IronManGui.suitPieces(c.suitId()),
				IronManGui.turntable(secs, 0f));
		if (!lit) {
			g.fill(px0 + 1, py0 + 1, px1 - 1, py1 - 1, 0x90080A0E);
		}

		{ // v0.18.12 (user): to a squad mate or pet, or back from them
			Rect b = IronManUiLayout.cardSend(r);
			boolean on = b.contains(mouseX, mouseY) && mouseY >= viewTop() && mouseY < viewBottom(), can = c.lent() || c.live.send().isEmpty();
			g.pose().pushPose();
			g.pose().translate(0, 0, 400); // (over the suit in the picture)
			box(g, b, on || sending && c.suitId().equals(chosen));
			String send = IronManGui.fit(font, Component.translatable(c.lent() ? "screen.projecthero.suit_call.call_back" : "screen.projecthero.suit_call.send").getString(), b.w() - 2);
			g.drawString(font, send, b.x() + (b.w() - font.width(send)) / 2, b.y() + 2, !can ? IronManGui.TEXT_MUTED : on ? IronManGui.CYAN : IronManGui.TEXT, false);
			g.pose().popPose();
			if (on) {
				hits.add(c.lent() ? new Hit(b, callBackHint(c), () -> order(SuitOrderPayload.CALL_BACK, c.suitId(), 0)) : new Hit(b, sendHint(c), () -> openSend(c)));
			}
		}

		int ix = x + IronManUiLayout.CARD_INFO_X;
		int iw = IronManUiLayout.CARD_INFO_W;
		Component name = suit != null ? Component.translatable(suit.nameKey()) : Component.literal(c.suitId());
		g.drawString(font, IronManGui.fit(font, name.copy().withStyle(s -> s.withBold(true)).getString(), iw - 12),
				ix, y + 4, lit ? (hot ? 0xFFFFFFFF : IronManGui.TEXT) : IronManGui.TEXT_MUTED, false);

		float cap = suit == null ? 0f : suit.energyCapacity();
		float maxI = IronManEnergy.maxIntegrity(c.suitId());
		int labelCol = lit ? IronManGui.TEXT_DIM : IronManGui.TEXT_MUTED;
		// v0.16.7 (user): every suit has a reactor (Era I / Era II) -- the top row is its REACTOR charge (v0.17.7: the old
		// absorb-share row for reactor-less suits is gone with the absorb share)
		if (suit != null) {
			// v0.17.7 (user): what the trip costs (orange) beside the charge it comes out of
			String cost = c.live.cost() > 0 && (c.available() || "low_charge".equals(c.live.why())) ? "-" + c.live.cost() + "%" : null;
			row(g, ix, y + 15, iw, Component.translatable("screen.projecthero.suit_platform.energy_short").getString(),
					c.energyFrac(), cap, c.energyFrac() < IronManEnergy.LOW_POWER ? IronManGui.ORANGE : IronManGui.CYAN, labelCol, lit, cost);
		}
		row(g, ix, y + 37, iw, Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(c.suitId()) ? "screen.projecthero.suit_call.nanites" : "screen.projecthero.suit_call.integrity").getString(), c.integrityFrac(), maxI,
				c.integrityFrac() < 0.3f ? IronManGui.RED : IronManGui.GREEN, labelCol, lit);

		SuitStatus.State st = SuitStatus.State.of(c.live.state());
		String where = where(c.live).getString();
		int whereCol = st == SuitStatus.State.BROKEN ? IronManGui.RED : c.worn() || st.onHim() ? IronManGui.GREEN : !lit ? IronManGui.TEXT_MUTED
				: st.ordinal() <= SuitStatus.State.CHARGING.ordinal() || st == SuitStatus.State.STORED ? IronManGui.CYAN : IronManGui.GOLD;
		g.fill(ix, y + 61, ix + 3, y + 64, whereCol);
		g.drawString(font, IronManGui.fit(font, where, iw - 6), ix + 6, y + 59, whereCol, false);

		// v0.18.11 (user): the bottom line: come, or why not; and home
		boolean button = c.out();
		int ly = y + IronManUiLayout.CARD_TOP_H;
		g.fill(x + 3, ly - 1, r.right() - 3, ly, 0xFF22303C);
		String words = c.worn() || c.unsaid() ? "" : !c.available() ? Component.translatable("screen.projecthero.suit_call.why." + c.live.why()).getString()
				: inParts(c) && c.live.distance() > 0 && !st.onHim() ? Component.translatable("screen.projecthero.suit_call.come_in", Math.max(1, Math.round(com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.etaTicks(
						c.suitId(), c.live.source() == IronManSuitListPayload.SOURCE_SENTRY, c.live.distance()) / 20f))).getString()
				: Component.translatable(st.onHim() ? "screen.projecthero.suit_call.come_on" : wornSuitId() != null ? "screen.projecthero.suit_call.come_swap" : "screen.projecthero.suit_call.come").getString();
		g.drawString(font, IronManGui.fit(font, words, button ? IronManUiLayout.CARD_WORDS_W : r.w() - 10), x + 5, ly + 3, c.available() ? hot ? IronManGui.TEXT : IronManGui.CYAN : IronManGui.ORANGE, false);
		if (button) {
			Rect b = IronManUiLayout.cardHome(r);
			boolean on = b.contains(mouseX, mouseY) && mouseY >= viewTop() && mouseY < viewBottom();
			box(g, b, on && c.canGoHome());
			String home = IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.home").getString(), b.w() - 4);
			g.drawString(font, home, b.x() + (b.w() - font.width(home)) / 2, b.y() + 2, !c.canGoHome() ? IronManGui.TEXT_MUTED : on ? IronManGui.CYAN : IronManGui.TEXT, false);
			if (on) {
				hits.add(new Hit(b, homeHint(c), () -> sendHome(c)));
			}
		}
	}

	/** What it is doing and how far off, for its card: "Parked, 40m". In another dimension: which. */
	private static Component where(SuitStatusPayload.Row r) {
		return !r.where().isEmpty() ? com.projecthero.mod.server.ServerRulesText.dim(net.minecraft.resources.ResourceLocation.parse(r.where()))
				: r.eta() >= 0 ? Component.translatable("screen.projecthero.suit_call.status_eta", doing(r), r.eta())
				: r.distance() > 0 ? Component.translatable("screen.projecthero.suit_call.status_far", doing(r), r.distance()) : doing(r);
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
		Hit hit = button == 0 ? hitAt(mx, my) : null;
		if (hit != null) { // v0.18.11 (user)
			hit.run.run();
			minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
			return true;
		}
		if (button == 0 && hovered >= 0 && hovered < cards.size()) {
			// v0.17.7 (user): no PILOT button any more ("remove the ability to pilot the suits")
			pick(cards.get(hovered));
			return true;
		}
		if (button == 1 && hovered >= 0 && hovered < cards.size()) {
			Card c = cards.get(hovered);
			if (c.out() && !hasShiftDown()) { // v0.18.11 (user): home to its platform, also one too low to come
				sendHome(c);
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
		if (chosen != null && tab != Tab.COMPARE && IronManSuitCompare.panel(width, height).contains(mx, my)) {
			panelScroll -= (int) Math.round(dy * (IronManSuitCompare.ORDER_H + 2));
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
		if (nameBox.isFocused() && naming() && key != GLFW.GLFW_KEY_ESCAPE) {
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
				nameNow(SuitOrderPayload.PLACE_SAVE);
				return true;
			}
			return super.keyPressed(key, scan, mods);
		}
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
				focused = Math.max(0, Math.min(cards.size() - 1, focused + step));
				scroll = IronManSuitCompare.scrollToShow(focused, width, height, scroll, cards.size());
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
