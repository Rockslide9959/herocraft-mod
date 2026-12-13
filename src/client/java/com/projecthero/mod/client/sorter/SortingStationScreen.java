package com.projecthero.mod.client.sorter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.client.gui.VanillaBars;
import com.projecthero.mod.ironman.sorter.SorterIndex;
import com.projecthero.mod.ironman.sorter.SorterNet;
import com.projecthero.mod.ironman.sorter.SortingStationBlockEntity;
import com.projecthero.mod.ironman.sorter.SortingStationLayout;
import com.projecthero.mod.ironman.sorter.SortingStationMenu;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.14.16: the Stark Sorting Station screen. A procedural flat panel in the Fabricator's style (no background
 * texture) with Stark red/gold trim: the 6x9 store, a status band with the job's progress bar and the
 * <b>Sort</b> and (v0.14.20) <b>Tidy</b> buttons, then the player inventory. v0.14.21 adds a supply column on the
 * right: three sign slots, three chest slots (ghost icons while empty) and what the room still needs ("Add 3
 * signs"), wrapped to the column. Slot geometry matches {@link SortingStationMenu}.
 *
 * <p>v0.14.29: the panel was 262 px tall and clipped at GUI scale 3 on a 720p window. The status band (status, progress
 * bar, Sort and Tidy side by side) moved to the foot of the right column, so the panel is now 272 x 222 and fits a
 * 320 x 240 scaled screen. Every coordinate comes from {@link SortingStationLayout} (checked by
 * {@code SortingStationLayoutGameTests}).
 *
 * <p>v0.18.7: the <b>Search</b> tab (title row) swaps the store for a search view: a search box, the 1 / 16 / Stack
 * amount toggles and a 9 x 5 grid of every item in the chests in range (scroll with the wheel), each with its total.
 * Hover for which chests hold it; click to have the Sorter Bot fetch the chosen amount into the station, Shift-click
 * to fetch every one. {@code @mod} and {@code #tag} words filter by mod and item tag. The supply column's needs area
 * shows the fetch queue meanwhile. The index comes from the server ({@link SorterSearchClient}); the client never
 * reads a chest.
 */
public class SortingStationScreen extends AbstractContainerScreen<SortingStationMenu> {
	private static final int BG = 0xFF181C24;
	private static final int PANEL = 0xFF20242E;
	private static final int GOLD = 0xFFD9A43A;
	private static final int RED = 0xFF9E2026;
	private static final int CELL_BG = 0xFF12151C;
	private static final int CELL_BORDER = 0xFF3C4658;
	private static final int ARC = 0xFF5FD8FF;
	private static final int TEXT = 0xFFB8C0E0;

	private static final int HINT_WIDTH = 180;
	/** v0.18.7: how often (ticks) the open Search view asks the server for a fresh index. */
	private static final int REFRESH_TICKS = 100;
	// v0.14.29: everything below is SortingStationLayout -- the band now lives in the right column
	private static final int MAIN_W = SortingStationLayout.MAIN_W;
	private static final int NEEDS_X = SortingStationLayout.SIDE_X;
	private static final int NEEDS_Y = SortingStationLayout.NEEDS_Y;
	private static final int NEEDS_W = SortingStationLayout.SIDE_TEXT_W;
	private static final int NEEDS_BOTTOM = SortingStationLayout.NEEDS_BOTTOM;
	private static final String K = "screen.projecthero.stark_sorting_station.";
	private static final String[] AMOUNT_KEYS = { K + "amount_one", K + "amount_sixteen", K + "amount_stack" };

	// ---- v0.18.7 search view ----
	private boolean searchMode;
	private EditBox search;
	private String query = "";
	/** 0 = fetch 1, 1 = 16, 2 = a stack (a plain click); Shift-click always fetches everything. */
	private int amountMode = 2;
	private int scrollRow;
	private List<SorterIndex.Entry> filtered = List.of();
	private int filteredVersion = -1;
	private String filteredQuery = null;
	private int ticks;

	public SortingStationScreen(SortingStationMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = SortingStationLayout.W;
		this.imageHeight = SortingStationLayout.H;
		this.titleLabelX = SortingStationLayout.TITLE_X;
		this.titleLabelY = SortingStationLayout.TITLE_Y;
		this.inventoryLabelX = SortingStationLayout.STORE_X;
		this.inventoryLabelY = SortingStationLayout.INV_LABEL_Y;
	}

	private static final ItemStack GHOST_SIGN = new ItemStack(Items.OAK_SIGN);
	private static final ItemStack GHOST_CHEST = new ItemStack(Items.CHEST);

	@Override
	protected void init() {
		super.init();
		Rect box = SortingStationLayout.searchBox();
		search = new EditBox(font, leftPos + box.x(), topPos + box.y(), box.w(), box.h(), Component.translatable(K + "search"));
		search.setMaxLength(50);
		search.setBordered(true);
		search.setHint(Component.translatable(K + "search_hint").withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(query);
		search.setResponder(s -> {
			query = s;
			scrollRow = 0;
		});
		search.visible = searchMode;
		addRenderableWidget(search);
		requestIndex(); // fresh index each time the screen opens
	}

	private void requestIndex() {
		if (ClientPlayNetworking.canSend(SorterNet.RequestPayload.TYPE)) {
			ClientPlayNetworking.send(new SorterNet.RequestPayload(menu.pos()));
		}
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		ticks++;
		if (searchMode && ticks % REFRESH_TICKS == 0) {
			requestIndex(); // chests change under us (players, hoppers, the bot's own sorting)
		}
	}

	@Override
	public void removed() {
		super.removed();
		SorterSearchClient.clear();
	}

	private void setSearchMode(boolean on) {
		searchMode = on;
		menu.setStoreHidden(on);
		search.visible = on;
		search.setFocused(on);
		setFocused(on ? search : null);
		if (on) {
			requestIndex();
		}
	}

	private void click() {
		if (minecraft != null) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
		}
	}

	// ------------------------------------------------------------------ filtering (v0.18.7)

	/** Case-insensitive match on the display name; {@code @word} = mod id / name, {@code #word} = any item tag. */
	static boolean matches(SorterIndex.Entry e, String q) {
		if (q.isEmpty()) {
			return true;
		}
		ItemStack s = e.proto();
		String name = null;
		for (String word : q.split(" +")) {
			if (word.isEmpty()) {
				continue;
			}
			if (word.startsWith("@")) {
				String w = word.substring(1);
				String ns = BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace();
				String modName = FabricLoader.getInstance().getModContainer(ns)
						.map(m -> m.getMetadata().getName().toLowerCase(Locale.ROOT)).orElse(ns);
				if (!ns.contains(w) && !modName.contains(w)) {
					return false;
				}
			} else if (word.startsWith("#")) {
				String w = word.substring(1);
				if (!w.isEmpty() && s.getTags().noneMatch(t -> t.location().toString().contains(w))) {
					return false;
				}
			} else {
				if (name == null) {
					name = s.getHoverName().getString().toLowerCase(Locale.ROOT);
				}
				if (!name.contains(word)) {
					return false;
				}
			}
		}
		return true;
	}

	private List<SorterIndex.Entry> results() {
		int v = SorterSearchClient.version();
		if (v != filteredVersion || !query.equals(filteredQuery)) {
			String q = query.trim().toLowerCase(Locale.ROOT);
			List<SorterIndex.Entry> out = new ArrayList<>();
			for (SorterIndex.Entry e : SorterSearchClient.entries(menu.pos())) {
				if (matches(e, q)) {
					out.add(e);
				}
			}
			filtered = out;
			filteredVersion = v;
			filteredQuery = query;
		}
		return filtered;
	}

	private int maxScroll() {
		int rows = (results().size() + SortingStationLayout.RESULT_COLS - 1) / SortingStationLayout.RESULT_COLS;
		return Math.max(0, rows - SortingStationLayout.RESULT_ROWS);
	}

	/** The result under the mouse, or null. */
	private SorterIndex.Entry resultAt(double mx, double my) {
		if (!searchMode) {
			return null;
		}
		List<SorterIndex.Entry> list = results();
		int per = SortingStationLayout.RESULT_COLS * SortingStationLayout.RESULT_ROWS;
		for (int i = 0; i < per; i++) {
			int idx = scrollRow * SortingStationLayout.RESULT_COLS + i;
			if (idx >= list.size()) {
				break;
			}
			int[] xy = SortingStationLayout.resultCell(i);
			double x = mx - leftPos - xy[0];
			double y = my - topPos - xy[1];
			if (x >= -1 && x < 17 && y >= -1 && y < 17) {
				return list.get(idx);
			}
		}
		return null;
	}

	/** 230 -> "230", 1234 -> "1.2k", 45000 -> "45k", 2.3M -> "2.3M": always fits a slot. */
	static String compact(int n) {
		if (n < 1000) {
			return Integer.toString(n);
		}
		if (n < 10_000) {
			return String.format(Locale.ROOT, "%.1fk", n / 1000.0);
		}
		if (n < 1_000_000) {
			return (n / 1000) + "k";
		}
		return String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0);
	}

	private int amountFor(int mode, SorterIndex.Entry e) {
		return switch (mode) {
			case 0 -> 1;
			case 1 -> 16;
			default -> e.proto().getMaxStackSize();
		};
	}

	// ------------------------------------------------------------------ drawing helpers

	/** A faded item in an empty supply slot, so it is obvious what goes there. */
	private void ghost(GuiGraphics g, int slotIndex, int x, int y, ItemStack icon) {
		if (menu.getSlot(slotIndex).hasItem()) {
			return;
		}
		g.renderFakeItem(icon, x, y);
		g.pose().pushPose();
		g.pose().translate(0, 0, 300);
		g.fill(x, y, x + 16, y + 16, 0xB012151C);
		g.pose().popPose();
	}

	/** v0.14.21: the "what the room still needs" lines for the supply column. */
	private List<Component> needsLines() {
		List<Component> out = new ArrayList<>();
		if (menu.signsShort() > 0) {
			out.add(Component.translatable(K + "add_signs", menu.signsShort()).withStyle(ChatFormatting.GOLD));
		}
		if (menu.chestsShort() > 0) {
			out.add(Component.translatable(K + "add_chests", menu.chestsShort()).withStyle(ChatFormatting.GOLD));
		}
		if (menu.noSignFace() > 0) {
			out.add(Component.translatable(K + "no_sign_face", menu.noSignFace()).withStyle(ChatFormatting.GRAY));
		}
		if (out.isEmpty()) {
			out.add(Component.translatable(K + "supply_ok").withStyle(ChatFormatting.GREEN));
		}
		return out;
	}

	/** v0.18.7: the fetch queue (and the last fetch's result) for the supply column while searching. */
	private List<Component> queueLines() {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable(K + "queue").withStyle(ChatFormatting.GOLD));
		List<SorterIndex.QueueLine> queue = SorterSearchClient.queue(menu.pos());
		if (queue.isEmpty()) {
			out.add(Component.translatable(K + "queue_empty").withStyle(ChatFormatting.GRAY));
		}
		for (int i = 0; i < queue.size(); i++) {
			SorterIndex.QueueLine q = queue.get(i);
			out.add(Component.translatable(K + "queue_line", q.proto().getHoverName(), q.fetched(), q.amount())
					.withStyle(i == 0 ? ChatFormatting.AQUA : ChatFormatting.WHITE));
		}
		Component note = SorterSearchClient.note(menu.pos());
		if (!note.getString().isEmpty()) {
			out.add(note);
		}
		return out;
	}

	private boolean overNeeds(double mx, double my) {
		return SortingStationLayout.needs().contains(mx - leftPos, my - topPos);
	}

	private void cell(GuiGraphics g, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, CELL_BORDER);
		g.fill(x, y, x + 16, y + 16, CELL_BG);
	}

	private boolean overButton(double mx, double my, Rect btn) {
		return btn.contains(mx - leftPos, my - topPos);
	}

	/** One of the two band buttons; {@code active} = this button's job is the one running. */
	private void button(GuiGraphics g, Rect btn, String labelKey, boolean active, int mouseX, int mouseY) {
		boolean busy = menu.running();
		boolean hover = !busy && overButton(mouseX, mouseY, btn);
		int bxx = leftPos + btn.x();
		int byy = topPos + btn.y();
		g.fill(bxx - 1, byy - 1, bxx + btn.w() + 1, byy + btn.h() + 1, busy ? CELL_BORDER : GOLD);
		g.fill(bxx, byy, bxx + btn.w(), byy + btn.h(), busy ? 0xFF2B3242 : (hover ? 0xFFB8282F : RED));
		Component label = Component.translatable(busy && active ? K + "busy" : labelKey);
		g.drawString(font, label, bxx + (btn.w() - font.width(label)) / 2, byy + (btn.h() - 8) / 2 + 1,
				busy ? 0xFF8A93A8 : 0xFFFFE9B0, true);
	}

	/** v0.18.7: a small flat toggle / tab ({@code on} = selected). */
	private void smallButton(GuiGraphics g, Rect btn, Component label, boolean on, int mouseX, int mouseY) {
		boolean hover = overButton(mouseX, mouseY, btn);
		int bx = leftPos + btn.x();
		int by = topPos + btn.y();
		g.fill(bx, by, bx + btn.w(), by + btn.h(), on ? GOLD : CELL_BORDER);
		g.fill(bx + 1, by + 1, bx + btn.w() - 1, by + btn.h() - 1, on ? RED : (hover ? 0xFF2F3850 : PANEL));
		g.drawString(font, label, bx + (btn.w() - font.width(label)) / 2, by + (btn.h() - 8) / 2 + 1,
				on ? 0xFFFFE9B0 : TEXT, on);
	}

	// ------------------------------------------------------------------ render

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = leftPos;
		int y = topPos;
		g.fill(x, y, x + imageWidth, y + imageHeight, BG);
		// red/gold Stark trim, and the divider between the two columns
		g.fill(x, y, x + imageWidth, y + 2, RED);
		g.fill(x, y + 2, x + imageWidth, y + 3, GOLD);
		g.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, RED);
		g.fill(x + MAIN_W, y + 3, x + MAIN_W + 1, y + imageHeight - 2, CELL_BORDER);

		// v0.14.21: supply slots, with a faded sign / chest while empty
		for (int i = 0; i < SortingStationBlockEntity.SUPPLY_SLOTS; i++) {
			int[] xy = SortingStationLayout.supplySlot(i);
			cell(g, x + xy[0], y + xy[1]);
			ghost(g, SortingStationMenu.SUPPLY_START + i, x + xy[0], y + xy[1], i < 3 ? GHOST_SIGN : GHOST_CHEST);
		}
		if (searchMode) {
			renderSearch(g, mouseX, mouseY);
		} else {
			for (int i = 0; i < SortingStationBlockEntity.SIZE; i++) {
				int[] xy = SortingStationLayout.storeSlot(i);
				cell(g, x + xy[0], y + xy[1]);
			}
		}
		for (int i = 0; i < 36; i++) {
			int[] xy = SortingStationLayout.playerSlot(i);
			cell(g, x + xy[0], y + xy[1]);
		}
		// v0.18.7: the Search / Store tab
		smallButton(g, SortingStationLayout.searchTab(), Component.translatable(searchMode ? K + "tab_store" : K + "tab_search"),
				searchMode, mouseX, mouseY);

		// status band (v0.14.29: the foot of the right column)
		Rect band = SortingStationLayout.band();
		int bx0 = x + band.x();
		int by0 = y + band.y();
		g.fill(bx0, by0, bx0 + band.w(), by0 + band.h(), PANEL);
		g.fill(bx0, by0, bx0 + band.w(), by0 + 1, GOLD);
		g.fill(bx0, by0 + band.h() - 1, bx0 + band.w(), by0 + band.h(), CELL_BORDER);

		Rect bar = SortingStationLayout.bar();
		int bx = x + bar.x();
		int by = y + bar.y();
		float f;
		if (menu.fetching()) {
			List<SorterIndex.QueueLine> q = SorterSearchClient.queue(menu.pos());
			f = q.isEmpty() || q.get(0).amount() <= 0 ? 0f : q.get(0).fetched() / (float) q.get(0).amount();
		} else {
			int total = menu.total();
			f = total > 0 ? menu.done() / (float) total : 0f;
		}
		VanillaBars.bar(g, bx, by, bar.w(), f, menu.running() ? ARC : 0xFF66E0A0);

		// the Sort and Tidy buttons, side by side
		button(g, SortingStationLayout.sortButton(), K + "sort", !menu.tidyMode() && !menu.fetching(), mouseX, mouseY);
		button(g, SortingStationLayout.tidyButton(), K + "tidy", menu.tidyMode() && !menu.fetching(), mouseX, mouseY);
	}

	/** v0.18.7: the search view over the store -- amount toggles, the results grid, the scrollbar. */
	private void renderSearch(GuiGraphics g, int mouseX, int mouseY) {
		int x = leftPos;
		int y = topPos;
		for (int i = 0; i < AMOUNT_KEYS.length; i++) {
			smallButton(g, SortingStationLayout.amountButton(i), Component.translatable(AMOUNT_KEYS[i]), amountMode == i, mouseX, mouseY);
		}
		List<SorterIndex.Entry> list = results();
		scrollRow = Mth.clamp(scrollRow, 0, maxScroll());
		int per = SortingStationLayout.RESULT_COLS * SortingStationLayout.RESULT_ROWS;
		SorterIndex.Entry hovered = resultAt(mouseX, mouseY);
		for (int i = 0; i < per; i++) {
			int[] xy = SortingStationLayout.resultCell(i);
			int cx = x + xy[0];
			int cy = y + xy[1];
			cell(g, cx, cy);
			int idx = scrollRow * SortingStationLayout.RESULT_COLS + i;
			if (idx >= list.size()) {
				continue;
			}
			SorterIndex.Entry e = list.get(idx);
			if (e == hovered) {
				g.fill(cx, cy, cx + 16, cy + 16, 0xFF2F3850);
			}
			g.renderItem(e.proto(), cx, cy);
			if (e.inChests() > 0) {
				g.renderItemDecorations(font, e.proto(), cx, cy, compact(e.inChests()));
			} else {
				// only in the station: dimmed, nothing to fetch
				g.pose().pushPose();
				g.pose().translate(0, 0, 300);
				g.fill(cx, cy, cx + 16, cy + 16, 0x9012151C);
				g.pose().popPose();
			}
		}
		// scrollbar
		Rect sb = SortingStationLayout.scrollbar();
		int max = maxScroll();
		if (max > 0) {
			g.fill(x + sb.x(), y + sb.y(), x + sb.x() + sb.w(), y + sb.y() + sb.h(), CELL_BORDER);
			int thumb = Math.max(8, sb.h() * SortingStationLayout.RESULT_ROWS / (SortingStationLayout.RESULT_ROWS + max));
			int ty = y + sb.y() + (sb.h() - thumb) * scrollRow / max;
			g.fill(x + sb.x(), ty, x + sb.x() + sb.w(), ty + thumb, GOLD);
		}
		// an empty grid says why
		if (list.isEmpty()) {
			Component why = !SorterSearchClient.has(menu.pos()) ? Component.translatable(K + "search_loading")
					: SorterSearchClient.entries(menu.pos()).isEmpty() ? Component.translatable(K + "search_nothing")
					: Component.translatable(K + "search_no_match");
			Rect r = SortingStationLayout.results();
			List<FormattedCharSequence> lines = font.split(why, r.w() - 12);
			int ty = y + r.y() + (r.h() - lines.size() * 10) / 2;
			g.pose().pushPose();
			g.pose().translate(0, 0, 200);
			for (FormattedCharSequence line : lines) {
				g.drawString(font, line, x + r.x() + (r.w() - font.width(line)) / 2, ty, 0xFF8A93A8, false);
				ty += 10;
			}
			g.pose().popPose();
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(font, title, titleLabelX, titleLabelY, GOLD, false);
		g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF7FA8D8, false);

		Component status;
		boolean tidy = menu.tidyMode();
		if (menu.fetching()) {
			// v0.18.7: "Fetching Iron Ingot x16..."
			List<SorterIndex.QueueLine> q = SorterSearchClient.queue(menu.pos());
			status = q.isEmpty() ? Component.translatable(K + "fetching_any")
					: Component.translatable(K + "fetching", q.get(0).proto().getHoverName(), q.get(0).amount());
		} else if (menu.running()) {
			status = Component.translatable(tidy ? K + "tidying" : K + "sorting", menu.done(), menu.total());
		} else if (menu.total() > 0) {
			status = Component.translatable(tidy ? K + "tidied" : K + "finished", menu.done(), menu.total());
		} else {
			status = Component.translatable(K + "idle");
		}
		// v0.14.21: the supply column -- headings, then what the room still needs, wrapped to the column
		g.drawString(font, Component.translatable(K + "supplies"), NEEDS_X, SortingStationLayout.TITLE_Y, GOLD, false);
		g.drawString(font, Component.translatable(K + "signs"), SortingStationMenu.SUPPLY_X, SortingStationMenu.SIGN_Y - 10, 0xFF7FA8D8, false);
		g.drawString(font, Component.translatable(K + "chests"), SortingStationMenu.SUPPLY_X, SortingStationMenu.CHEST_Y - 10, 0xFF7FA8D8, false);
		int ny = NEEDS_Y;
		// v0.18.7: while searching, the same area shows the fetch queue
		for (Component need : searchMode ? queueLines() : needsLines()) {
			for (FormattedCharSequence line : font.split(need, NEEDS_W)) {
				if (ny + 9 > NEEDS_BOTTOM) {
					break;
				}
				g.drawString(font, line, NEEDS_X, ny, 0xFFFFFFFF, false);
				ny += 10;
			}
			ny += 2;
		}

		// stays inside the band: wrap to the column, at most STATUS_LINES lines above the bar
		var lines = font.split(status, SortingStationLayout.SIDE_TEXT_W);
		for (int i = 0; i < Math.min(SortingStationLayout.STATUS_LINES, lines.size()); i++) {
			FormattedCharSequence line = lines.get(i);
			g.drawString(font, line, SortingStationLayout.SIDE_X, SortingStationLayout.STATUS_Y + i * 10,
					menu.running() ? ARC : TEXT, false);
		}
	}

	/** v0.18.7: the hover card for a search result -- totals, the chests holding it, what a click does. */
	private List<FormattedCharSequence> resultTooltip(SorterIndex.Entry e) {
		List<Component> parts = new ArrayList<>();
		parts.add(e.proto().getHoverName().copy().withStyle(e.proto().getRarity().color()));
		parts.add(Component.translatable(K + "in_chests", e.inChests()).withStyle(ChatFormatting.AQUA));
		for (SorterIndex.Spot s : e.spots()) {
			if (s.kind() == SorterIndex.KIND_STATION) {
				parts.add(Component.translatable(K + "in_station", s.count()).withStyle(ChatFormatting.GREEN));
				continue;
			}
			Component where = !s.name().isEmpty() ? Component.literal(s.name())
					: Component.translatable(switch (s.kind()) {
						case SorterIndex.KIND_DOUBLE -> K + "kind_double";
						case SorterIndex.KIND_BARREL -> K + "kind_barrel";
						default -> K + "kind_chest";
					});
			parts.add(Component.translatable(K + "spot", where, s.pos().getX(), s.pos().getY(), s.pos().getZ(), s.count())
					.withStyle(ChatFormatting.GRAY));
		}
		if (e.moreSpots() > 0) {
			parts.add(Component.translatable(K + "more_spots", e.moreSpots()).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (e.inChests() > 0) {
			int amount = Math.min(amountFor(amountMode, e), e.inChests());
			parts.add(Component.translatable(K + "click_fetch", amount).withStyle(ChatFormatting.YELLOW));
			parts.add(Component.translatable(K + "shift_fetch", e.inChests()).withStyle(ChatFormatting.YELLOW));
		} else {
			parts.add(Component.translatable(K + "only_in_station").withStyle(ChatFormatting.DARK_GRAY));
		}
		List<FormattedCharSequence> out = new ArrayList<>();
		for (Component c : parts) {
			out.addAll(font.split(c, HINT_WIDTH));
		}
		return out;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		String hint = null;
		if (!menu.running() && overButton(mouseX, mouseY, SortingStationLayout.sortButton())) {
			hint = K + "sort_hint";
		} else if (!menu.running() && overButton(mouseX, mouseY, SortingStationLayout.tidyButton())) {
			hint = K + "tidy_hint";
		} else if (overButton(mouseX, mouseY, SortingStationLayout.searchTab())) {
			hint = searchMode ? K + "tab_store_hint" : K + "tab_search_hint";
		} else if (searchMode) {
			for (int i = 0; i < AMOUNT_KEYS.length; i++) {
				if (overButton(mouseX, mouseY, SortingStationLayout.amountButton(i))) {
					hint = K + "amount_hint";
				}
			}
			if (hint == null && overButton(mouseX, mouseY, SortingStationLayout.searchBox()) && query.isEmpty()) {
				hint = K + "search_box_hint";
			}
			SorterIndex.Entry e = hint == null ? resultAt(mouseX, mouseY) : null;
			if (e != null) {
				g.renderTooltip(font, resultTooltip(e), mouseX, mouseY);
				return;
			}
		}
		if (hint == null && overNeeds(mouseX, mouseY) && !searchMode) {
			List<FormattedCharSequence> lines = new ArrayList<>();
			lines.addAll(font.split(Component.translatable(K + "needs_detail", menu.signsNeeded(), menu.chestsNeeded()), HINT_WIDTH));
			lines.addAll(font.split(Component.translatable(K + "supply_hint"), HINT_WIDTH));
			g.renderTooltip(font, lines, mouseX, mouseY);
			return;
		}
		if (hint == null && hoveredSlot instanceof SortingStationMenu.SupplySlot supply && !supply.hasItem()) {
			hint = supply.isSignSlot() ? K + "sign_slot" : K + "chest_slot";
		}
		if (hint != null) {
			g.renderTooltip(font, font.split(Component.translatable(hint), HINT_WIDTH), mouseX, mouseY);
		} else {
			renderTooltip(g, mouseX, mouseY);
		}
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0 && overButton(mx, my, SortingStationLayout.searchTab())) {
			setSearchMode(!searchMode);
			click();
			return true;
		}
		if (searchMode && button == 0) {
			for (int i = 0; i < AMOUNT_KEYS.length; i++) {
				if (overButton(mx, my, SortingStationLayout.amountButton(i))) {
					amountMode = i;
					click();
					return true;
				}
			}
			SorterIndex.Entry e = resultAt(mx, my);
			if (e != null) {
				if (e.inChests() > 0 && ClientPlayNetworking.canSend(SorterNet.FetchPayload.TYPE)) {
					int mode = hasShiftDown() ? SortingStationBlockEntity.FETCH_ALL : switch (amountMode) {
						case 0 -> SortingStationBlockEntity.FETCH_ONE;
						case 1 -> SortingStationBlockEntity.FETCH_SIXTEEN;
						default -> SortingStationBlockEntity.FETCH_STACK;
					};
					ClientPlayNetworking.send(new SorterNet.FetchPayload(menu.pos(), e.proto(), mode));
					click();
				}
				return true;
			}
			if (SortingStationLayout.results().contains(mx - leftPos, my - topPos)) {
				return true; // an empty cell: not a click "outside" the panel
			}
		}
		int id = overButton(mx, my, SortingStationLayout.sortButton()) ? SortingStationMenu.BUTTON_SORT
				: overButton(mx, my, SortingStationLayout.tidyButton()) ? SortingStationMenu.BUTTON_TIDY : -1;
		if (button == 0 && id >= 0 && !menu.running() && minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
			click();
			return true;
		}
		if (searchMode && !overButton(mx, my, SortingStationLayout.searchBox())) {
			search.setFocused(false); // clicking anywhere else gives the keys back to the inventory
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (searchMode && SortingStationLayout.results().contains(mx - leftPos, my - topPos)) {
			scrollRow = Mth.clamp(scrollRow - (int) Math.signum(scrollY), 0, maxScroll());
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (searchMode && search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
			search.keyPressed(key, scanCode, modifiers);
			return true; // typing "e" must not close the screen
		}
		return super.keyPressed(key, scanCode, modifiers);
	}
}
