package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.ironman.ui.IronManSuitCompare;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;
import com.projecthero.mod.network.IronManCallSuitPayload;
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
	private record Card(String suitId, int source, float energyFrac, float integrityFrac, int distance, boolean available, int cost, String from, int way,
			SuitStatusPayload.Row live) {
		/** Out there on its own in this dimension, whatever it is doing: it can be sent home (also with another suit on). */
		boolean canGoHome() {
			return source == IronManSuitListPayload.SOURCE_SENTRY || live != null && live.where().isEmpty() && switch (SuitStatus.State.of(live.state())) {
				case PARKED, FOLLOWING, DEFENDING, FIGHTING, GOING, GUARDING, PATROLLING, WAITING, POWERED_DOWN -> true;
				default -> false;
			};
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

	/** The server's answer to {@link SuitOrderPayload#WATCH}. */
	public static void status(net.minecraft.client.Minecraft mc, List<SuitStatusPayload.Row> rows, int fighting) {
		live = List.copyOf(rows);
		partySize = fighting;
		if (mc.screen instanceof IronManSuitCallScreen open) {
			open.fill();
		}
	}

	private static SuitStatusPayload.Row live(String suitId) {
		for (SuitStatusPayload.Row r : live) {
			if (r.suitId().equals(suitId)) {
				return r;
			}
		}
		return null;
	}

	private void order(int action, String suitId, int number) {
		ClientPlayNetworking.send(new SuitOrderPayload(action, suitId, number, ""));
	}

	@Override
	public void tick() {
		if (ticks++ % LIVE_EVERY == 0) {
			order(SuitOrderPayload.WATCH, "", 0);
		}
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
		fill();
		int bw = Math.min(100, (width - 4 * IronManUiLayout.GRID_MARGIN) / 3);
		addRenderableWidget(new IronManGui.StarkButton(width / 2 - bw / 2, height - 22, bw, 16,
				Component.translatable("screen.projecthero.suit_call.close"), this::onClose));
		warnings = addRenderableWidget(new IronManGui.StarkButton(IronManUiLayout.GRID_MARGIN, height - 22, bw, 16, Component.empty(),
				() -> order(SuitOrderPayload.WARNINGS, "", orders().quiet() ? 1 : 0)));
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

	private IronManGui.StarkButton party, routeAdd;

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

	/** The cards, from the list this opened with and what the suits are doing now. Whoever has the focus or the panel keeps it. */
	private void fill() {
		String had = focused >= 0 && focused < cards.size() ? cards.get(focused).suitId : null, pin = pinned >= 0 && pinned < cards.size() ? cards.get(pinned).suitId : null;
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
			if (o.source() == IronManSuitListPayload.SOURCE_STORED) { // v0.18.11 (user): out of a chest
				callable = o.integrityFrac() > 0f && o.energyFrac() >= storedCost(o.suitId(), o.distance()) - 1.0e-4f;
			}
			SuitStatusPayload.Row now = live(o.suitId());
			if (now != null && o.source() != IronManSuitListPayload.SOURCE_INVENTORY && now.source() != o.source()) {
				callable = false; // it has gone somewhere since
			}
			cards.add(new Card(o.suitId(), o.source(), now == null || now.charge() < 0 ? o.energyFrac() : frac(now.charge()),
					now == null || now.integrity() < 0 ? o.integrityFrac() : frac(now.integrity()), now == null || now.distance() < 0 ? o.distance() : now.distance(),
					callable, o.cost(), o.from(), o.way(), now));
			listed.add(o.suitId());
		}
		for (SuitStatusPayload.Row now : live) { // v0.18.11 (user): and every other suit of theirs, wherever it is
			if (listed.add(now.suitId())) {
				cards.add(new Card(now.suitId(), now.source() == IronManSuitListPayload.SOURCE_SWAP ? now.source() : -1, frac(now.charge()), frac(now.integrity()),
						Math.max(0, now.distance()), now.source() == IronManSuitListPayload.SOURCE_SWAP, 0, "", 0, now));
			}
		}
		// built suits the server could not reach: shown, greyed, unpickable -- v0.17.7 (user): not in the Micro-Repeaters picker, which
		// lists only what can be called
		TonyStarkState state = state();
		boolean eraThreeList = !repeatersOn() && options.stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_SENTRY
				|| o.source() == IronManSuitListPayload.SOURCE_ABROAD || o.source() == IronManSuitListPayload.SOURCE_STORED); // v0.18.11: the hold-C list
		if (state != null && !repeatersOn() && !eraThreeList) {
			for (String id : state.builtSuits) {
				IronManSuit suit = IronManSuits.byId(id);
				if (suit == null || listed.contains(id)) {
					continue;
				}
				cards.add(new Card(id, -1, storedEnergy(state, id), storedIntegrity(state, id), 0, false, 0, "", 0, null));
			}
		}
		cards.sort((a, b) -> {
			if (a.available != b.available) {
				return a.available ? -1 : 1;
			}
			return Integer.compare(mark(a.suitId), mark(b.suitId));
		});
		focused = index(had);
		pinned = index(pin);
		if (chosen != null && index(chosen) < 0) {
			chosen = null;
		}
		if (focused < 0 || focused >= cards.size() || !cards.get(focused).available) {
			focused = cards.isEmpty() || !cards.get(0).available ? -1 : 0;
		}
		scroll = Math.max(0, Math.min(scroll, IronManSuitCompare.maxScroll(cards.size(), width, height)));
	}

	private int index(String suitId) {
		for (int i = 0; i < cards.size(); i++) {
			if (cards.get(i).suitId.equals(suitId)) {
				return i;
			}
		}
		return -1;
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

	/** v0.18.11 (user): the same for one out of a chest: in parts with the Micro-Repeaters, else whole. */
	private float storedCost(String suitId, int distance) {
		return repeatersOn() && com.projecthero.mod.ironman.suit.MicroRepeaterCall.callable(suitId) ? repeaterCost(suitId, distance)
				: com.projecthero.mod.ironman.suit.EraThree.callCost(distance);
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
		warnings.setMessage(Component.translatable("screen.projecthero.suit_call.warnings", onOff(!orders().quiet())));
		if (party != null) {
			party.setMessage(partyLabel());
		}
		hits.clear();
		nameBox.visible = nameAdd.visible = routeAdd.visible = false; // (over the panel, which is drawn after the widgets)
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
		// v0.15.1: with platform suits locked for want of the Stark Glasses, the hint line says so instead
		boolean locked = anyLockedPlatformCard();
		Card over = hovered >= 0 && hovered < cards.size() ? cards.get(hovered) : null;
		Hit on = hitAt(mouseX, mouseY);
		String hint = on != null ? IronManGui.fit(font, on.hint.getString(), width - 12)
				: over != null && over.live != null && over.live.partyWorn() && over.live.integrity() < 100 ? IronManGui.fit(font, partyWorn().getString(), width - 12)
				: over != null && !over.available && over.canGoHome() ? IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.hint_home").getString(), width - 12)
				: wornSuitId() != null ? IronManGui.fit(font, Component.translatable(sentryHint() ? "screen.projecthero.suit_call.hint_swap_sentry" : "screen.projecthero.suit_call.hint_swap").getString(), width - 12)
				: over != null && over.source == IronManSuitListPayload.SOURCE_ABROAD // v0.18.11 (user): what it takes, before the click
				? IronManGui.fit(font, Component.translatable("screen.projecthero.suit_call.abroad_way_" + over.way,
						com.projecthero.mod.server.ServerRulesText.dim(net.minecraft.resources.ResourceLocation.parse(over.from)), over.cost).getString(), width - 12)
				: IronManGui.fit(font, Component.translatable(sentryHint() ? "screen.projecthero.suit_call.hint_sentry" // v0.18.11
				: !locked ? "screen.projecthero.suit_call.hint"
				: repeatersOn() ? "screen.projecthero.suit_call.repeaters_mk6_only_hint" // v0.17.7
				: "screen.projecthero.suit_call.hint"), width - 12); // v0.15.7: no gear -- no nagging
		int col = locked && repeatersOn() && !sentryHint() || over != null && over.source == IronManSuitListPayload.SOURCE_ABROAD ? IronManGui.GOLD : IronManGui.TEXT;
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

	/** v0.18.11: what the clicks do on the card under the mouse; over none, on the list as a whole. */
	private boolean sentryHint() {
		if (hovered >= 0 && hovered < cards.size()) {
			return cards.get(hovered).canGoHome();
		}
		return cards.stream().anyMatch(Card::canGoHome);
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
		boolean open = c.suitId.equals(chosen), hot = r.contains(mouseX, mouseY);
		int col = open ? IronManGui.GOLD : hot ? IronManGui.CYAN : IronManGui.TEXT_DIM;
		for (int i = 0; i < 3; i++) {
			g.fill(r.x() + 2, r.y() + 2 + i * 3, r.right() - 2, r.y() + 3 + i * 3, col);
		}
		if (r.y() >= viewTop() && r.bottom() <= viewBottom()) {
			hits.add(new Hit(r, Component.translatable("screen.projecthero.suit_call.orders_hint"), () -> chosen = open ? null : c.suitId));
		}
	}

	private static Component partyWorn() {
		return Component.translatable("screen.projecthero.suit_platform.party_worn", IronManEnergy.LONG_REPAIR_SECONDS / 60);
	}

	/** What a suit is doing, short enough for its card. */
	private static Component doing(SuitStatusPayload.Row r) {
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
		IronManSuit suit = IronManSuits.byId(c.suitId);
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
		if (!com.projecthero.mod.ironman.entity.SentrySend.kind(c.suitId)) {
			drawWrapped(g, Component.translatable(suit.hulkbuster() ? "screen.projecthero.suit_call.orders_hulkbuster" : "screen.projecthero.suit_call.orders_old"),
					x, y, w, bottom, IronManGui.TEXT_MUTED);
			return;
		}
		rows(g, tab == Tab.ORDERS ? orderRows(c) : jobRows(c), x, y, w, naming() ? nameBox.getY() - 3 : bottom, mouseX, mouseY);
	}

	private enum Tab { ORDERS, JOBS, COMPARE }

	/** One line of the panel. {@code run} null = a heading; {@code cross}: what the x at its end does, or null. */
	private record Line(String label, String right, int rightCol, int col, Component hint, Runnable run, Runnable cross, List<net.minecraft.world.item.ItemStack> icons) {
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
	}

	/** Is there a name to type in the panel right now? */
	private boolean naming() {
		return chosen != null && tab == Tab.JOBS && com.projecthero.mod.ironman.entity.SentrySend.kind(chosen);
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

	/** What it does by itself, and what it is the favourite for. */
	private List<Line> orderRows(Card c) {
		List<Line> out = new ArrayList<>();
		SuitOrders o = orders();
		boolean comes = o.emergency(c.suitId), charges = o.goHomeLow().contains(c.suitId);
		out.add(toggle("emergency", comes, () -> order(SuitOrderPayload.EMERGENCY, c.suitId, comes ? 0 : 1)));
		out.add(toggle("charge", charges, () -> order(SuitOrderPayload.GO_HOME_LOW, c.suitId, charges ? 0 : 1)));
		out.add(heading("favourite"));
		for (int i = 0; i < SuitOrders.FAVOURITES.size(); i++) {
			String what = SuitOrders.FAVOURITES.get(i);
			boolean on = c.suitId.equals(o.favourites().get(what));
			int number = i;
			out.add(toggle("favourite." + what, on, () -> order(SuitOrderPayload.FAVOURITE, on ? "" : c.suitId, number)));
		}
		return out;
	}

	private List<Line> jobRows(Card c) {
		List<Line> out = new ArrayList<>();
		if (c.canGoHome()) {
			out.add(new Line(order("home").getString(), "", 0, IronManGui.CYAN, order("home.hint"), () -> {
				ClientPlayNetworking.send(new IronManCallSuitPayload(c.suitId, IronManSuitListPayload.SOURCE_SEND_HOME));
				onClose();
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
							ClientPlayNetworking.send(new SuitOrderPayload(SuitOrderPayload.PLACE_GO, c.suitId, 0, at.name()));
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
							text(SuitOrderPayload.ROUTE_GO, c.suitId, r.name());
							onClose();
						}
					}, () -> text(SuitOrderPayload.ROUTE_DROP, "", r.name())));
		}
		out.add(heading("cargo"));
		List<net.minecraft.world.item.ItemStack> in = c.live == null ? List.of() : c.live.cargo().stream()
				.map(x -> new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(x.item()), x.count())).toList();
		out.add(new Line(order("hold").getString(), in.size() + "/" + com.projecthero.mod.ironman.suit.SuitHold.SLOTS, IronManGui.TEXT_DIM, IronManGui.CYAN, order("hold.hint"),
				() -> order(SuitOrderPayload.HOLD, c.suitId, 0), null));
		if (!in.isEmpty()) {
			out.add(new Line("", "", 0, 0, order("hold.hint"), () -> order(SuitOrderPayload.HOLD, c.suitId, 0), null, in));
		}
		List<net.minecraft.resources.ResourceLocation> wanted = orders().wanted().getOrDefault(c.suitId, List.of());
		for (net.minecraft.resources.ResourceLocation id : wanted) {
			out.add(new Line(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id).getDescription().getString(), "", 0, IronManGui.TEXT, order("wanted.hint"),
					() -> { }, () -> text(SuitOrderPayload.UNWANT, c.suitId, id.toString()),
					List.of(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id)))));
		}
		if (wanted.size() < SuitOrders.MAX_WANTED) {
			net.minecraft.world.item.ItemStack held = minecraft.player.getMainHandItem();
			out.add(new Line(order("want").getString(), "", 0, held.isEmpty() ? IronManGui.TEXT_MUTED : IronManGui.TEXT,
					held.isEmpty() ? order("want.empty") : order("want.hint", held.getHoverName()), () -> order(SuitOrderPayload.WANT, c.suitId, 0), null));
		}
		if (!wanted.isEmpty()) {
			out.add(new Line(order("fetch").getString(), "", 0, IronManGui.CYAN, order("fetch.hint"), () -> {
				order(SuitOrderPayload.FETCH, c.suitId, 0);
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
			g.drawString(font, IronManGui.fit(font, Component.translatable(stat == IronManSuitCompare.Stat.INTEGRITY && com.projecthero.mod.ironman.suit.EraFour.nano(a.id())
					&& (b == null || com.projecthero.mod.ironman.suit.EraFour.nano(b.id())) ? "screen.projecthero.ironman_comic.nanites" : stat.key).getString(), IronManSuitCompare.LABEL_W - 2),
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
		g.drawString(font, IronManGui.fit(font, name.copy().withStyle(s -> s.withBold(true)).getString(), iw - 12),
				ix, y + 4, c.available ? (hot ? 0xFFFFFFFF : IronManGui.TEXT) : IronManGui.TEXT_MUTED, false);

		float cap = suit == null ? 0f : suit.energyCapacity();
		float maxI = IronManEnergy.maxIntegrity(c.suitId);
		int labelCol = c.available ? IronManGui.TEXT_DIM : IronManGui.TEXT_MUTED;
		// v0.16.7 (user): every suit has a reactor (Era I / Era II) -- the top row is its REACTOR charge (v0.17.7: the old
		// absorb-share row for reactor-less suits is gone with the absorb share)
		if (suit != null) {
			// v0.17.7 (user): a Micro-Repeaters card shows what the trip costs (orange) beside the charge it comes out of
			String cost = c.source == IronManSuitListPayload.SOURCE_ABROAD ? "-" + c.cost + "%"
					: c.source == IronManSuitListPayload.SOURCE_STORED ? "-" + Math.round(storedCost(c.suitId, c.distance) * 100f) + "%" : repeatersOn() && repeaterCall(c.source) && c.energyFrac >= 0f
					? "-" + Math.round(repeaterCost(c.suitId, c.distance) * 100f) + "%"
					: !repeatersOn() && c.source == IronManSuitListPayload.SOURCE_SENTRY && c.energyFrac >= 0f // v0.18.11 Era III
							? "-" + Math.round(com.projecthero.mod.ironman.suit.EraThree.callCost(c.distance) * 100f) + "%" : null;
			row(g, ix, y + 15, iw, Component.translatable("screen.projecthero.suit_platform.energy_short").getString(),
					c.energyFrac, cap, c.energyFrac < IronManEnergy.LOW_POWER ? IronManGui.ORANGE : IronManGui.CYAN, labelCol, c.available, cost);
		}
		row(g, ix, y + 37, iw, Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(c.suitId) ? "screen.projecthero.suit_call.nanites" : "screen.projecthero.suit_call.integrity").getString(), c.integrityFrac, maxI,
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
		if (c.live != null && c.source != IronManSuitListPayload.SOURCE_ABROAD && !(c.available && repeatersOn() && repeaterCall(c.source))) { // v0.18.11 (user): what it is doing
			where = (c.live.eta() >= 0 ? Component.translatable("screen.projecthero.suit_call.status_eta", doing(c.live), c.live.eta())
					: c.live.distance() > 0 ? Component.translatable("screen.projecthero.suit_call.status_far", doing(c.live), c.live.distance()) : doing(c.live)).getString();
		}
		int whereCol = c.live != null && SuitStatus.State.of(c.live.state()) == SuitStatus.State.BROKEN ? IronManGui.RED : !c.available ? IronManGui.TEXT_MUTED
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
			if (c.canGoHome() && !hasShiftDown()) { // v0.18.11 (user): home to its platform, also one too low to come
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
