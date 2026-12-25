package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToIntFunction;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.render.workbench.WorkbenchBuildFx;
import com.projecthero.mod.client.render.workbench.WorkbenchHolo;
import com.projecthero.mod.client.render.workbench.WorkbenchHoloRenderType;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.fabricator.FabricationPlan;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.PartBook;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.item.BlueprintItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user): the Stark Workbench screen -- a front end for the Fabricator logic, laid out like the approved mockup
 * (geometry in {@link IronManUiLayout}, 320 x 236 so it fits a 320 x 240 GUI):
 * <pre>
 *   STARK WORKBENCH                                [ERA I][ERA II][ERA III][ERA IV]   (IV locked, "coming soon")
 *   suit list           | the real piece, turning        | stat bars; while it works: which part, step + job bars
 *   (owned / buildable  | (drag to spin; the same model  | "Helmet needs:"                    [View more]
 *    / locked)          |  + build as on the desk)       | the RAW materials: icon, name, have/need (scrolls)
 *                       | [helm][chest][legs][boots]     |
 *                       | [        WHOLE SUIT        ]   | [FABRICATE] / [CANCEL]  [FILL]
 *   player inventory                                     | [materials][made parts]  7 x 3 slots
 *                                                        | blueprint  ->  4 outputs
 * </pre>
 * Browsing the list and the piece toggles is local to the screen. Nothing builds until FABRICATE is pressed: it sends the
 * suit + piece to the server ({@link StarkWorkbench#fabricate}), which loads the blueprint and the materials from the
 * inventory into the machine and starts the job; with a part laid out by hand in the tray it makes that instead
 * ({@link StarkWorkbench#FABRICATE_BUTTON}); while a job runs it is CANCEL. It is greyed, with the reason under the preview and
 * in its tooltip, when it cannot run (the same rule as the server, {@link StarkWorkbench#decide}).
 *
 * <p>v0.18.11 (user: "you just need to put in the cost materials"): the list shows raw materials only ({@link FabricationPlan})
 * -- the machine makes every part from them. "have" counts what the machine + your inventory hold, i.e. what Fabricate and
 * FILL can load, and finished parts lower the need.
 */
public class StarkWorkbenchScreen extends AbstractContainerScreen<StarkFabricatorMenu> {
	private static final String[] PIECE_KEYS = { "helmet", "chestplate", "leggings", "boots" };
	private static final ArmorItem.Type[] PIECE_TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
			ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String[] ERA_NUM = { "I", "II", "III", "IV" };
	private static final String[] STAT_KEYS = { "armour", "integrity", "reactor", "flight" };
	private static final int[] STAT_COLORS = { 0xFF7FE9FF, 0xFFE05A4A, 0xFF58C8FF, 0xFFFFC24A };

	private static final int BG = 0xF2070C12;
	private static final int SECTION = 0xC00A141E;
	private static final int LINE = 0xFF1F5A70;
	private static final int MISSING = 0xFFFF6A6A;

	private int era = 1;
	private String browseSuit;
	private int browsePiece;
	private int listScroll;
	private float yaw = 200f;
	private boolean dragging;
	private long lastDragMs;
	private long lastFrameMs;
	private boolean showInfo;
	/** v0.17.3: the shared scroll logic (VanillaMenu.Scroll) for the View-more modal and the suit list: wheel, drag, click to page. */
	private final VanillaMenu.Scroll infoBar = new VanillaMenu.Scroll(12, 1).glass(7);
	private final VanillaMenu.Scroll listBar = new VanillaMenu.Scroll(IronManUiLayout.FAB_LIST_ROW_H, IronManUiLayout.FAB_LIST_ROW_H).glass(5);
	private final VanillaMenu.Scroll needBar = new VanillaMenu.Scroll(IronManUiLayout.FAB_NEED_ROW_H, IronManUiLayout.FAB_NEED_ROW_H).glass(5);
	private List<Component> pendingTip;

	public StarkWorkbenchScreen(StarkFabricatorMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = IronManUiLayout.FAB_W;
		this.imageHeight = IronManUiLayout.FAB_H;
	}

	// ------------------------------------------------------------------ state

	private TonyStarkState stark() {
		return StarkWorkbench.state(minecraft != null ? minecraft.player : null);
	}

	private String jobSuit() {
		return menu.blueprintStack().getItem() instanceof BlueprintItem bp ? bp.suitId() : null;
	}

	/** The suits the current era tab lists (plus an off-era suit that is in the blueprint slot, so it is never stranded). */
	private List<String> listed() {
		List<String> out = StarkWorkbench.eraSuits(era);
		String job = jobSuit();
		if (job != null && !out.contains(job) && IronManSuits.byId(job) != null) {
			out.add(job);
		}
		return out;
	}

	private void ensureBrowse() {
		if (browseSuit != null) {
			return;
		}
		List<String> list = listed();
		String job = jobSuit();
		TonyStarkState s = stark();
		if (job != null && list.contains(job)) {
			browseSuit = job;
			browsePiece = menu.selectedPiece() >= 1 ? menu.selectedPiece() : StarkWorkbench.firstUnbuiltPiece(s, job);
			return;
		}
		for (String id : list) {
			if (StarkWorkbench.status(s, id) == StarkWorkbench.Status.BUILDABLE) {
				browseSuit = id;
				break;
			}
		}
		if (browseSuit == null && !list.isEmpty()) {
			browseSuit = list.get(0);
		}
		browsePiece = StarkWorkbench.firstUnbuiltPiece(s, browseSuit);
	}

	// ---- v0.18.11: the shopping list for the browsed choice, worked out ten times a second

	/** One line: a raw material (or the missing blueprint), what the machine and the pack hold of it, and how many it takes. */
	private record Need(ItemStack icon, int inMachine, int inPack, int need) {
		int have() {
			return inMachine + inPack;
		}

		boolean ok() {
			return have() >= need;
		}
	}

	private PartBook book;
	private FabricationPlan plan;
	private List<FabricationRecipe> targets = List.of();
	private List<Need> needs = List.of();
	private boolean firstPieceReady;
	private int choiceTicks;
	private long workedOutAt;
	private String workedOutFor = "";

	private void workOut() {
		long now = Util.getMillis();
		StarkFabricatorBlockEntity be = menu.machine();
		String key = browseSuit + "/" + browsePiece + "/" + era;
		if (now - workedOutAt < 100 && key.equals(workedOutFor)) {
			return;
		}
		if (!key.equals(workedOutFor)) {
			needBar.jump(0);
		}
		workedOutAt = now;
		workedOutFor = key;
		needs = List.of();
		targets = List.of();
		plan = null;
		if (be == null || browseSuit == null || minecraft == null || minecraft.level == null) {
			return;
		}
		book = PartBook.of(minecraft.level);
		Inventory inv = playerInventoryOf();
		ToIntFunction<Item> supply = StarkWorkbench.supply(book, be, inv);
		targets = StarkWorkbench.targets(book, be, browseSuit, browsePiece);
		plan = FabricationPlan.of(book, targets, supply);
		choiceTicks = FabricationPlan.ticks(book, targets, supply);
		firstPieceReady = !targets.isEmpty() && FabricationPlan.of(book, targets.subList(0, 1), supply).missing(supply).isEmpty();
		List<Need> missing = new ArrayList<>();
		List<Need> there = new ArrayList<>();
		if (!hasBlueprint()) {
			missing.add(new Need(new ItemStack(IronManItems.blueprintFor(browseSuit)), 0, 0, 1));
		}
		for (Map.Entry<Item, Integer> e : plan.raw().entrySet()) {
			Need n = new Need(new ItemStack(e.getKey()), be.stock(e.getKey()), StarkWorkbench.countInInventory(inv, e.getKey()), e.getValue());
			(n.ok() ? there : missing).add(n);
		}
		there.sort(java.util.Comparator.comparingInt(n -> -n.need())); // what is missing first, then the big amounts
		missing.addAll(there);
		needs = missing;
	}

	/** The suit's blueprint in the slot or the pack, or a Blank Blueprint to stamp. */
	private boolean hasBlueprint() {
		Item wanted = IronManItems.blueprintFor(browseSuit);
		return browsingJob() || wanted == null || StarkWorkbench.countInInventory(playerInventoryOf(), wanted) > 0
				|| StarkWorkbench.countInInventory(playerInventoryOf(), IronManItems.BLANK_BLUEPRINT) > 0;
	}

	/** The job on the machine, as last synced. */
	private StarkFabricatorBlockEntity.View view() {
		StarkFabricatorBlockEntity be = menu.machine();
		return be == null ? null : be.view();
	}

	/** Is what is being browsed also what the machine is working on? */
	private boolean showingJob() {
		StarkFabricatorBlockEntity.View v = view();
		return v != null && v.running() && v.suit().equals(browseSuit) && (v.whole() ? browsePiece == StarkWorkbench.WHOLE_SUIT : browsePiece == v.piece());
	}

	/** The piece the preview shows: the browsed one; for the whole suit the one being built, or each in turn. */
	private int shownPiece() {
		if (browsePiece != StarkWorkbench.WHOLE_SUIT) {
			return browsePiece;
		}
		return showingJob() ? view().piece() : 1 + (int) (Util.getMillis() / 1800 % 4);
	}

	private boolean browsingJob() {
		return browseSuit != null && browseSuit.equals(jobSuit());
	}

	private Inventory playerInventoryOf() {
		return minecraft.player.getInventory();
	}

	private float progressFrac() {
		return menu.maxProgress() > 0 ? IronManUiLayout.clamp01(menu.progress() / (float) menu.maxProgress()) : 0f;
	}

	private static boolean in(Rect r, double mx, double my, int ox, int oy) {
		return r.contains(mx - ox, my - oy);
	}

	private Component pieceName(int piece) {
		return piece == StarkWorkbench.WHOLE_SUIT ? Component.translatable("screen.projecthero.stark_workbench.whole_suit")
				: Component.translatable("screen.projecthero.stark_fabricator.piece." + PIECE_KEYS[piece - 1]);
	}

	private Component suitName(String id) {
		IronManSuit suit = IronManSuits.byId(id);
		return suit != null ? Component.translatable(suit.nameKey()) : Component.literal(String.valueOf(id));
	}

	// ------------------------------------------------------------------ background

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		ensureBrowse();
		workOut();
		computeAction();
		int x = leftPos;
		int y = topPos;
		IronManGui.panel(g, x, y, imageWidth, imageHeight, BG, LINE, IronManGui.CYAN);
		g.fill(x + 4, y + 19, x + imageWidth - 4, y + 20, IronManGui.alpha(IronManGui.CYAN_DIM, 0.8f));
		// column sections + the machine area
		section(g, x + IronManUiLayout.FAB_LIST_X, y + IronManUiLayout.FAB_LIST_Y, IronManUiLayout.FAB_LIST_W, IronManUiLayout.FAB_LIST_H);
		section(g, x + IronManUiLayout.FAB_HOLO_X, y + IronManUiLayout.FAB_HOLO_Y, IronManUiLayout.FAB_HOLO_W, IronManUiLayout.FAB_HOLO_H);
		section(g, x + IronManUiLayout.FAB_RIGHT_X, y + IronManUiLayout.FAB_STATS_Y, IronManUiLayout.FAB_RIGHT_W, 43);
		section(g, x + IronManUiLayout.FAB_BOX_X, y + IronManUiLayout.FAB_BOX_Y, IronManUiLayout.FAB_BOX_W, IronManUiLayout.FAB_BOX_H);
		g.fill(x + 4, y + 149, x + imageWidth - 4, y + 150, IronManGui.alpha(IronManGui.CYAN_DIM, 0.5f));
		for (int i = 0; i < menu.slots.size(); i++) {
			var sl = menu.slots.get(i);
			if (!sl.isActive()) {
				continue;
			}
			IronManGui.well(g, x + sl.x - 1, y + sl.y - 1, 18, 18);
			if (i < StarkFabricatorMenu.MACHINE_SLOTS) {
				boolean gold = sl.y == IronManUiLayout.FAB_OUT_Y;
				g.renderOutline(x + sl.x - 1, y + sl.y - 1, 18, 18, gold ? IronManGui.alpha(IronManGui.GOLD, 0.6f)
						: menu.shelfShown() ? IronManGui.CYAN_DIM : LINE);
			}
		}
		renderEraTabs(g, x, y, mouseX, mouseY);
		renderList(g, x, y, mouseX, mouseY);
		renderHologram(g, x, y, partialTick);
		renderToggles(g, x, y, mouseX, mouseY);
		renderStats(g, x, y, mouseX, mouseY);
		renderRecipe(g, x, y, mouseX, mouseY);
		renderBuild(g, x, y, mouseX, mouseY);
		renderMachine(g, x, y, mouseX, mouseY);
	}

	private static void section(GuiGraphics g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, SECTION);
		g.renderOutline(x, y, w, h, LINE);
		IronManGui.brackets(g, x, y, w, h, 4, IronManGui.CYAN_DIM);
	}

	private void renderEraTabs(GuiGraphics g, int x, int y, int mx, int my) {
		for (int i = 0; i < StarkWorkbench.ERA_COUNT; i++) {
			Rect r = IronManUiLayout.fabEraTab(i);
			boolean live = i < StarkWorkbench.liveEras();
			boolean sel = era == i + 1;
			boolean hover = live && in(r, mx, my, x, y);
			g.fill(x + r.x(), y + r.y(), x + r.right(), y + r.bottom(), sel ? 0xF0123040 : hover ? 0xF0102230 : 0xD0080E14);
			g.renderOutline(x + r.x(), y + r.y(), r.w(), r.h(), sel ? IronManGui.CYAN : live ? LINE : 0xFF1A222C);
			String label = Component.translatable("screen.projecthero.stark_workbench.era", ERA_NUM[i]).getString();
			int col = sel ? IronManGui.CYAN : live ? IronManGui.TEXT : IronManGui.TEXT_MUTED;
			int lockW = live ? 0 : 7;
			String t = IronManGui.fit(font, label, r.w() - 4 - lockW);
			int tx = x + r.x() + (r.w() - font.width(t) - lockW) / 2;
			g.drawString(font, t, tx, y + r.y() + 3, col, false);
			if (!live) {
				lockIcon(g, tx + font.width(t) + 2, y + r.y() + 3, IronManGui.TEXT_MUTED);
			}
		}
		String title = IronManGui.fit(font, Component.translatable("screen.projecthero.stark_workbench.title").getString()
				.toUpperCase(Locale.ROOT), IronManUiLayout.FAB_ERA_X - 12);
		g.drawString(font, title, x + 8, y + 6, IronManGui.CYAN, false);
	}

	/** A 5 x 7 padlock. */
	private static void lockIcon(GuiGraphics g, int x, int y, int c) {
		g.fill(x + 1, y, x + 4, y + 1, c);
		g.fill(x, y + 1, x + 1, y + 3, c);
		g.fill(x + 4, y + 1, x + 5, y + 3, c);
		g.fill(x, y + 3, x + 5, y + 7, c);
		g.fill(x + 2, y + 4, x + 3, y + 6, 0xFF070C12);
	}

	/** A 7 x 6 check mark. */
	private static void checkIcon(GuiGraphics g, int x, int y, int c) {
		g.fill(x, y + 3, x + 1, y + 4, c);
		g.fill(x + 1, y + 4, x + 2, y + 5, c);
		g.fill(x + 2, y + 5, x + 3, y + 6, c);
		g.fill(x + 3, y + 4, x + 4, y + 5, c);
		g.fill(x + 4, y + 3, x + 5, y + 4, c);
		g.fill(x + 5, y + 2, x + 6, y + 3, c);
		g.fill(x + 6, y + 1, x + 7, y + 2, c);
	}

	/** A 7 x 7 hammer (buildable). */
	private static void hammerIcon(GuiGraphics g, int x, int y, int c) {
		g.fill(x, y, x + 6, y + 2, c);
		g.fill(x + 2, y + 2, x + 4, y + 7, c);
	}

	private void renderList(GuiGraphics g, int x, int y, int mx, int my) {
		String head = Component.translatable("screen.projecthero.stark_workbench.suits").getString().toUpperCase(Locale.ROOT);
		g.drawString(font, IronManGui.fit(font, head, IronManUiLayout.FAB_LIST_W - 8), x + IronManUiLayout.FAB_LIST_X + 4,
				y + IronManUiLayout.FAB_LIST_Y + 3, IronManGui.CYAN_DIM, false);
		if (era > StarkWorkbench.liveEras()) {
			return;
		}
		List<String> list = listed();
		TonyStarkState s = stark();
		int visible = (IronManUiLayout.FAB_LIST_H - 13) / IronManUiLayout.FAB_LIST_ROW_H;
		listScroll = Math.max(0, Math.min(listScroll, Math.max(0, list.size() - visible)));
		for (int row = 0; row < visible && row + listScroll < list.size(); row++) {
			String id = list.get(row + listScroll);
			Rect r = IronManUiLayout.fabListRow(row);
			boolean sel = id.equals(browseSuit);
			boolean hover = in(r, mx, my, x, y);
			StarkWorkbench.Status st = StarkWorkbench.status(s, id);
			int rx = x + r.x();
			int ry = y + r.y();
			g.fill(rx, ry, rx + r.w(), ry + r.h(), sel ? 0xE0123446 : hover ? 0xC0102434 : 0x60081018);
			if (sel) {
				g.fill(rx, ry, rx + 2, ry + r.h(), IronManGui.CYAN);
			}
			int iconCol = switch (st) {
				case OWNED -> IronManGui.GREEN;
				case BUILDABLE -> IronManGui.GOLD;
				default -> IronManGui.TEXT_MUTED;
			};
			switch (st) {
				case OWNED -> checkIcon(g, rx + 4, ry + 6, iconCol);
				case BUILDABLE -> hammerIcon(g, rx + 4, ry + 6, iconCol);
				default -> lockIcon(g, rx + 5, ry + 6, iconCol);
			}
			int textCol = st == StarkWorkbench.Status.LOCKED ? IronManGui.TEXT_MUTED : sel ? 0xFFFFFFFF : IronManGui.TEXT;
			List<FormattedCharSequence> lines = font.split(suitName(id), r.w() - 16);
			int n = Math.min(2, lines.size());
			int ty = ry + (r.h() - n * 9) / 2 + 1;
			for (int i = 0; i < n; i++) {
				FormattedCharSequence line = lines.get(i);
				if (i == 1 && lines.size() > 2) {
					line = FormattedCharSequence.forward(IronManGui.fit(font, toString(lines.get(1)) + " " + toString(lines.get(2)),
							r.w() - 16), net.minecraft.network.chat.Style.EMPTY);
				}
				g.drawString(font, line, rx + 14, ty + i * 9, textCol, false);
			}
		}
		int top = y + IronManUiLayout.FAB_LIST_ROW_Y;
		int h = visible * IronManUiLayout.FAB_LIST_ROW_H;
		int tx = x + IronManUiLayout.FAB_LIST_X + IronManUiLayout.FAB_LIST_W - 3;
		listBar.layout(x + IronManUiLayout.FAB_LIST_X, top, tx - 2, top + h, tx - 2);
		listBar.content(list.size() * IronManUiLayout.FAB_LIST_ROW_H);
		listBar.set(listScroll * IronManUiLayout.FAB_LIST_ROW_H);
		listBar.renderGlass(g, IronManGui.CYAN_DIM, mx, my);
	}

	private static String toString(FormattedCharSequence seq) {
		StringBuilder sb = new StringBuilder();
		seq.accept((idx, style, cp) -> {
			sb.appendCodePoint(cp);
			return true;
		});
		return sb.toString();
	}

	/**
	 * The preview: the REAL armour piece being browsed (v0.17.2 (user); the same model and build animation as the one on the
	 * desk, {@link WorkbenchBuildFx}) over the projector, turning slowly (drag to spin). Built = solid; not built = a cyan
	 * blueprint; the job's piece while Fabricate runs = assembling to the real progress, then the finish flourish.
	 */
	private void renderHologram(GuiGraphics g, int x, int y, float partialTick) {
		int x0 = x + IronManUiLayout.FAB_HOLO_X;
		int y0 = y + IronManUiLayout.FAB_HOLO_Y;
		int w = IronManUiLayout.FAB_HOLO_W;
		int h = IronManUiLayout.FAB_HOLO_H;
		// scan-line backdrop + a projector disc
		for (int ly = y0 + 2; ly < y0 + h - 1; ly += 3) {
			g.fill(x0 + 1, ly, x0 + w - 1, ly + 1, 0x14_37C6E8);
		}
		g.fill(x0 + w / 2 - 16, y0 + h - 8, x0 + w / 2 + 16, y0 + h - 6, IronManGui.alpha(IronManGui.CYAN_DIM, 0.8f));
		g.fill(x0 + w / 2 - 10, y0 + h - 9, x0 + w / 2 + 10, y0 + h - 8, IronManGui.CYAN);
		if (era > StarkWorkbench.liveEras()) {
			Component soon = Component.translatable("screen.projecthero.stark_workbench.coming_soon");
			List<FormattedCharSequence> lines = font.split(soon, w - 12);
			int ty = y0 + h / 2 - lines.size() * 5;
			for (FormattedCharSequence l : lines) {
				g.drawString(font, l, x0 + (w - font.width(l)) / 2, ty, IronManGui.TEXT_DIM, false);
				ty += 10;
			}
			return;
		}
		long now = Util.getMillis();
		if (!dragging && now - lastDragMs > 1500 && lastFrameMs > 0) {
			yaw += Math.min(100, now - lastFrameMs) * 0.03f; // a slow turntable (30 degrees a second)
		}
		lastFrameMs = now;
		float ticks = now / 50f;
		IronManSuit suit = IronManSuits.byId(browseSuit);
		int piece = shownPiece();
		Item armour = suit == null || piece < 1 ? null : suit.armor(PIECE_TYPES[piece - 1]);
		boolean showing = showingJob();
		StarkFabricatorBlockEntity.View v = view();
		boolean job = showing && v.building();
		Item part = v != null && v.running() && !v.building() && (showing || v.piece() == 0) ? v.product() != null ? v.product() : v.waitItem() : null;
		float flourish = flourishT(now);
		if (!browsingJob()) {
			flourish = -1f; // the finish plays on the piece that was made
		}
		float prog;
		boolean ghost;
		if (job) {
			prog = smoothProgress(partialTick);
			ghost = false;
		} else {
			boolean built = StarkWorkbench.pieceBuilt(stark(), browseSuit, piece);
			prog = built || flourish >= 0f ? 1f : 0f;
			ghost = !built && flourish < 0f;
		}

		g.flush();
		g.enableScissor(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1);
		PoseStack ps = g.pose();
		ps.pushPose();
		ps.translate(x0 + w / 2f, y0 + h - 9, 150);
		ps.scale(2.25f, -2.25f, 2.25f);
		ps.mulPose(Axis.XP.rotationDegrees(-10f));
		ps.mulPose(Axis.YP.rotationDegrees(yaw));
		VertexConsumer vc = g.bufferSource().getBuffer(WorkbenchHoloRenderType.HOLO);
		boolean busy = job || part != null;
		WorkbenchHolo.beam(vc, ps.last().pose(), 3f, 4.5f, 3f, busy ? 1.3f : 1f);
		WorkbenchHolo.ring(vc, ps.last().pose(), now / (busy ? 400f : 1200f), 15f, 19f, 0.9f);
		g.flush();
		ps.popPose();
		if (part != null) { // v0.18.11: the part being made (or, dimly, the material it waits for)
			boolean made = v.product() != null;
			float grow = made ? 0.35f + 0.65f * smoothProgress(partialTick) : 0.8f + 0.06f * (float) Math.sin(now / 250.0);
			ps.pushPose();
			ps.translate(x0 + w / 2f, y0 + h / 2f - 4, 150);
			ps.scale(2.4f * grow, 2.4f * grow, 1f);
			g.renderFakeItem(new ItemStack(part), -8, -8);
			ps.popPose();
			g.flush();
			if (made) {
				float scan = smoothProgress(partialTick);
				int sy = y0 + h / 2 + 18 - Math.round(44 * scan);
				ps.pushPose();
				ps.translate(0, 0, 320);
				g.fill(x0 + w / 2 - 24, sy, x0 + w / 2 + 24, sy + 1, IronManGui.alpha(IronManGui.CYAN, 0.7f));
				ps.popPose();
			}
		} else if (armour != null) {
			float size = 62f * WorkbenchBuildFx.displayScale(piece);
			if (flourish >= 0f) {
				size *= flourish < 0.3f ? 1f + 0.1f * (float) Math.sin(Math.PI * flourish / 0.3f) : 1f;
			}
			ps.pushPose();
			ps.translate(x0 + w / 2f, y0 + h / 2f - 4, 150);
			ps.scale(size, size, -size);
			ps.mulPose(Axis.ZP.rotationDegrees(180f));
			ps.mulPose(Axis.XP.rotationDegrees(-12f));
			ps.mulPose(Axis.YP.rotationDegrees(yaw));
			ps.translate(0, -WorkbenchBuildFx.centreY(piece), 0);
			com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
			WorkbenchBuildFx.drawPiece(ps, g.bufferSource(), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, armour, piece, prog,
					ghost, partialTick);
			g.flush();
			VertexConsumer hv = g.bufferSource().getBuffer(WorkbenchHoloRenderType.HOLO);
			if (job && prog < 1f) {
				WorkbenchBuildFx.cage(hv, ps.last().pose(), piece, prog, ticks, 1f);
			} else if (ghost) {
				WorkbenchBuildFx.cage(hv, ps.last().pose(), piece, 0.5f, ticks, 0.35f);
			}
			if (job) {
				WorkbenchBuildFx.flare(hv, ps.last().pose(), piece, prog, ticks, 1f);
			}
			if (flourish >= 0f) {
				WorkbenchBuildFx.flourish(hv, ps.last().pose(), piece, flourish, 1f);
			}
			g.flush();
			com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
			ps.popPose();
		}
		g.disableScissor();
		String hint = IronManGui.fit(font, Component.translatable(busy && !view().waiting().isEmpty() ? "screen.projecthero.stark_workbench.waiting"
				: busy ? "screen.projecthero.stark_workbench.fabricating_piece"
				: ghost ? "screen.projecthero.stark_workbench.blueprint_view" : "screen.projecthero.stark_workbench.drag"),
				(int) ((w - 6) / 0.75f));
		small(g, FormattedCharSequence.forward(hint, net.minecraft.network.chat.Style.EMPTY), x0 + 3, y0 + 3, busy ? IronManGui.GREEN : IronManGui.TEXT_MUTED);
		renderStatus(g, x0, y0, w, h);
	}

	/** What pressing Fabricate would do, or why it can't: up to three small lines along the bottom of the preview. */
	private void renderStatus(GuiGraphics g, int x0, int y0, int w, int h) {
		Component text = switch (act) {
			case CANCEL -> null; // the progress panel says it all
			case PIECE -> needs.stream().allMatch(Need::ok) ? Component.translatable("screen.projecthero.stark_workbench.ready", seconds(choiceTicks))
					: Component.translatable("screen.projecthero.stark_workbench.ready_first", pieceName(1));
			case GRID -> Component.translatable("screen.projecthero.stark_workbench.ready_part", actRecipe.result().getHoverName());
			default -> why;
		};
		boolean done = act == Act.NONE && !firstPieceReady && finishedWaiting();
		if (done) {
			text = Component.translatable("screen.projecthero.stark_workbench.finished"); // rather than "materials missing" for a second one
		}
		if (text == null) {
			return;
		}
		List<FormattedCharSequence> lines = font.split(text, (int) ((w - 6) / IronManUiLayout.FAB_SMALL));
		int n = Math.min(3, lines.size());
		int top = y0 + h - 2 - n * 7;
		g.pose().pushPose();
		g.pose().translate(0, 0, 330);
		g.fill(x0 + 1, top - 2, x0 + w - 1, y0 + h - 1, 0xD0070C12);
		g.pose().popPose();
		for (int i = 0; i < n; i++) {
			small(g, lines.get(i), x0 + 3, top + i * 7, act == Act.NONE && !done ? IronManGui.ORANGE : IronManGui.CYAN);
		}
	}

	/** Is a finished piece of the browsed suit still lying in the output slots? */
	private boolean finishedWaiting() {
		for (int slot : StarkFabricatorBlockEntity.OUTPUTS) {
			if (machine().getItem(slot).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && a.suitId().equals(browseSuit)) {
				return true;
			}
		}
		return false;
	}

	/** A line at three quarters size, above the 3D preview. */
	private void small(GuiGraphics g, FormattedCharSequence line, float x, float y, int colour) {
		g.pose().pushPose();
		g.pose().translate(x, y, 340);
		g.pose().scale(IronManUiLayout.FAB_SMALL, IronManUiLayout.FAB_SMALL, 1f);
		g.drawString(font, line, 0, 0, colour, false);
		g.pose().popPose();
	}

	// ---- the preview's job clock (client): the synced progress run on between ticks, never backwards; the finish flourish

	private float drawnProgress;
	private String runningKey = "";
	private long flourishAtMs = -1;

	private float smoothProgress(float partialTick) {
		float raw = progressFrac();
		if (menu.maxProgress() > 0 && menu.machine() != null
				&& menu.machine().advancing()) {
			raw = IronManUiLayout.clamp01((menu.progress() + partialTick) / (float) menu.maxProgress());
		}
		StarkFabricatorBlockEntity.View v = view();
		String key = v == null ? "" : v.target() + "/" + v.step() + "/" + v.building() + "/" + menu.maxProgress();
		if (!key.equals(runningKey) || raw + 0.15f < drawnProgress) {
			runningKey = key;
			drawnProgress = raw;
		}
		drawnProgress = Math.max(drawnProgress, raw);
		return drawnProgress;
	}

	private int doneSeen = -1;

	/** Watches the machine's counter of finished pieces: the preview's flourish clock 0..1, or -1. */
	private float flourishT(long now) {
		int done = menu.machine() == null ? 0 : menu.machine().completions();
		if (doneSeen >= 0 && done > doneSeen) {
			flourishAtMs = now;
		}
		doneSeen = done;
		if (flourishAtMs < 0) {
			return -1f;
		}
		float t = (now - flourishAtMs) / 1200f;
		if (t >= 1f) {
			flourishAtMs = -1;
			drawnProgress = 0f;
			return -1f;
		}
		return t;
	}

	private void renderToggles(GuiGraphics g, int x, int y, int mx, int my) {
		if (era > StarkWorkbench.liveEras() || browseSuit == null) {
			return;
		}
		IronManSuit suit = IronManSuits.byId(browseSuit);
		TonyStarkState s = stark();
		for (int i = 0; i < 4; i++) {
			Rect r = IronManUiLayout.fabTab(i);
			boolean sel = browsePiece == i + 1;
			boolean hover = in(r, mx, my, x, y);
			boolean built = StarkWorkbench.pieceBuilt(s, browseSuit, i + 1);
			int rx = x + r.x();
			int ry = y + r.y();
			g.fill(rx, ry, rx + r.w(), ry + r.h(), sel ? 0xF0183044 : hover ? 0xE0142230 : 0xD00C121A);
			g.renderOutline(rx, ry, r.w(), r.h(), sel ? IronManGui.GOLD : hover ? IronManGui.CYAN : LINE);
			if (suit != null && suit.armor(PIECE_TYPES[i]) != null) {
				g.renderFakeItem(new ItemStack(suit.armor(PIECE_TYPES[i])), rx + (r.w() - 16) / 2, ry + 2);
			}
			String label = Component.translatable(built ? "screen.projecthero.stark_workbench.built"
					: "screen.projecthero.stark_workbench.not_built").getString();
			String t = IronManGui.fit(font, label, r.w() - 2);
			g.drawString(font, t, rx + (r.w() - font.width(t)) / 2, ry + 19, built ? IronManGui.GREEN : IronManGui.TEXT_DIM, false);
		}
		Rect r = IronManUiLayout.fabWhole();
		boolean sel = browsePiece == StarkWorkbench.WHOLE_SUIT;
		boolean hover = in(r, mx, my, x, y);
		g.fill(x + r.x(), y + r.y(), x + r.right(), y + r.bottom(), sel ? 0xF0183044 : hover ? 0xE0142230 : 0xD00C121A);
		g.renderOutline(x + r.x(), y + r.y(), r.w(), r.h(), sel ? IronManGui.GOLD : hover ? IronManGui.CYAN : LINE);
		String label = IronManGui.fit(font, pieceName(StarkWorkbench.WHOLE_SUIT).getString(), r.w() - 6);
		g.drawString(font, label, x + r.x() + (r.w() - font.width(label)) / 2, y + r.y() + 2, sel ? IronManGui.GOLD : IronManGui.TEXT, false);
	}

	/** While a job is on, the stats' place: which part it makes and how far, or what it waits for; a bar for it and one for all. */
	private void renderProgress(GuiGraphics g, int x, int y, StarkFabricatorBlockEntity.View v) {
		int rx = x + IronManUiLayout.FAB_RIGHT_X + 4;
		int ry = y + IronManUiLayout.FAB_STATS_Y + 3;
		int w = IronManUiLayout.FAB_RIGHT_W - 8;
		boolean waits = !v.waiting().isEmpty();
		boolean paused = !waits && !v.advancing();
		int col = waits || paused ? IronManGui.ORANGE : IronManGui.GREEN;
		List<FormattedCharSequence> lines = font.split(paused ? Component.translatable("screen.projecthero.stark_workbench.paused") : jobLine(v),
				(int) (w / IronManUiLayout.FAB_SMALL));
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			small(g, lines.get(i), rx, ry + i * 7, col);
		}
		VanillaBars.bar(g, rx, ry + 15, w, progressFrac(), col);
		Component all = v.piece() == 0 ? Component.empty() : v.whole()
				? Component.translatable("screen.projecthero.stark_workbench.job_suit", pieceName(v.piece()), v.piece())
				: Component.translatable("screen.projecthero.stark_workbench.job_piece", pieceName(v.piece()));
		small(g, font.split(all, (int) (w / IronManUiLayout.FAB_SMALL)).stream().findFirst().orElse(FormattedCharSequence.EMPTY), rx, ry + 23, IronManGui.TEXT_DIM);
		VanillaBars.bar(g, rx, ry + 31, w, menu.jobFraction(), IronManGui.CYAN);
	}

	/** "Making Titanium-Gold Plate, 3 of 9" / "Building the Helmet" / "Waiting for 4 more Gold Ingot". */
	private Component jobLine(StarkFabricatorBlockEntity.View v) {
		if ("material".equals(v.waiting()) && v.waitItem() != null) {
			Component name = new ItemStack(v.waitItem()).getHoverName();
			return v.waitMore() > 0 ? Component.translatable("screen.projecthero.stark_workbench.wait.material_more", v.waitCount(), name, v.waitMore())
					: Component.translatable("screen.projecthero.stark_workbench.wait.material", v.waitCount(), name);
		}
		if (!v.waiting().isEmpty()) {
			return Component.translatable("screen.projecthero.stark_workbench.wait." + v.waiting());
		}
		Component name = v.product() == null ? Component.empty() : new ItemStack(v.product()).getHoverName();
		return v.building() ? Component.translatable("screen.projecthero.stark_workbench.building", v.piece() > 0 ? pieceName(v.piece()) : name)
				: Component.translatable("screen.projecthero.stark_workbench.making", name, v.step(), v.steps());
	}

	private void renderStats(GuiGraphics g, int x, int y, int mx, int my) {
		StarkFabricatorBlockEntity.View job = view();
		if (job != null && job.running()) {
			renderProgress(g, x, y, job);
			return;
		}
		IronManSuit suit = IronManSuits.byId(browseSuit);
		float[] bars = suit != null && era <= StarkWorkbench.liveEras() ? StarkWorkbench.statBars(suit) : new float[4];
		int rx = x + IronManUiLayout.FAB_RIGHT_X + 4;
		int bw = IronManUiLayout.FAB_RIGHT_W - 8 - IronManUiLayout.FAB_STAT_LABEL_W;
		for (int i = 0; i < 4; i++) {
			int ry = y + IronManUiLayout.FAB_STATS_Y + 3 + i * IronManUiLayout.FAB_STAT_ROW_H - (i > 0 ? 1 : 0);
			String label = IronManGui.fit(font, Component.translatable("screen.projecthero.stark_workbench.stat." + STAT_KEYS[i]),
					IronManUiLayout.FAB_STAT_LABEL_W - 2);
			g.drawString(font, label, rx, ry, IronManGui.TEXT_DIM, false);
			int bx = rx + IronManUiLayout.FAB_STAT_LABEL_W;
			VanillaBars.bar(g, bx, ry + 2, bw, bars[i], STAT_COLORS[i]);
			if (suit != null && mx >= bx - 1 && mx < bx + bw + 1 && my >= ry && my < ry + 9) {
				float[] raw = StarkWorkbench.rawStats(suit);
				String v = i == 3 && !suit.manualFlight()
						? Component.translatable("screen.projecthero.stark_workbench.no_flight").getString()
						: i == 3 ? String.format(Locale.ROOT, "%.0f b/s", raw[3]) : String.format(Locale.ROOT, "%.0f", raw[i]);
				pendingTip = List.of(Component.translatable("screen.projecthero.stark_workbench.stat." + STAT_KEYS[i]),
						Component.literal(v).withStyle(ChatFormatting.GRAY));
			}
		}
	}

	private void renderRecipe(GuiGraphics g, int x, int y, int mx, int my) {
		int bx = x + IronManUiLayout.FAB_BOX_X;
		int by = y + IronManUiLayout.FAB_BOX_Y;
		int tw = IronManUiLayout.FAB_BOX_W - 8;
		if (era > StarkWorkbench.liveEras() || browseSuit == null) {
			return;
		}
		Rect more = IronManUiLayout.fabMore();
		boolean moreHover = in(more, mx, my, x, y);
		g.fill(x + more.x(), y + more.y(), x + more.right(), y + more.bottom(), moreHover ? 0xF0183044 : 0xE00C121A);
		g.renderOutline(x + more.x(), y + more.y(), more.w(), more.h(), moreHover ? IronManGui.CYAN : LINE);
		String ms = IronManGui.fit(font, Component.translatable("screen.projecthero.stark_fabricator.view_more"), (int) ((more.w() - 4) / 0.75f)); // drawn at 0.75 scale
		g.pose().pushPose();
		g.pose().translate(x + more.x() + more.w() / 2f, y + more.y() + 3, 0);
		g.pose().scale(0.75f, 0.75f, 1f);
		g.drawString(font, ms, -font.width(ms) / 2, 0,
				moreHover ? 0xFFFFFFFF : IronManGui.TEXT, false);
		g.pose().popPose();

		TonyStarkState s = stark();
		StarkWorkbench.Status st = StarkWorkbench.status(s, browseSuit);
		if (st == StarkWorkbench.Status.LOCKED) {
			int ty = by + 15;
			for (FormattedCharSequence line : font.split(Component.translatable("screen.projecthero.stark_workbench.locked_hint",
					suitName(IronManItems.prerequisiteSuit(browseSuit))), tw)) {
				if (ty > by + IronManUiLayout.FAB_BOX_H - 9) {
					break;
				}
				g.drawString(font, line, bx + 4, ty, IronManGui.ORANGE, false);
				ty += 10;
			}
			return;
		}
		Component header = browsePiece == StarkWorkbench.WHOLE_SUIT
				? Component.translatable("screen.projecthero.stark_workbench.suit_needs")
				: Component.translatable("screen.projecthero.stark_fabricator.needs_short", pieceName(browsePiece));
		g.drawString(font, IronManGui.fit(font, header, tw - more.w() - 2), bx + 4, by + 2, IronManGui.GOLD, false);
		int top = y + IronManUiLayout.FAB_NEED_TOP;
		int bottom = top + IronManUiLayout.FAB_NEED_ROWS * IronManUiLayout.FAB_NEED_ROW_H;
		if (needs.isEmpty()) {
			int ty = top + 4;
			for (FormattedCharSequence line : font.split(Component.translatable("screen.projecthero.stark_workbench.all_in"), (int) (tw / IronManUiLayout.FAB_SMALL))) {
				small(g, line, bx + 4, ty, IronManGui.GREEN);
				ty += 8;
			}
			return;
		}
		int right = bx + IronManUiLayout.FAB_BOX_W - 6;
		needBar.layout(bx, top, right, bottom, right);
		needBar.content(needs.size() * IronManUiLayout.FAB_NEED_ROW_H);
		int first = needBar.offset() / IronManUiLayout.FAB_NEED_ROW_H;
		for (int row = 0; row < IronManUiLayout.FAB_NEED_ROWS && row + first < needs.size(); row++) {
			Need n = needs.get(row + first);
			Rect r = IronManUiLayout.fabNeedRow(row);
			int cx = x + r.x();
			int cy = y + r.y();
			boolean ok = n.ok();
			g.fill(cx, cy, cx + r.w(), cy + r.h(), ok ? 0x6010303A : 0x60401010);
			g.pose().pushPose();
			g.pose().translate(cx + 1, cy, 0);
			g.pose().scale(IronManUiLayout.FAB_SMALL, IronManUiLayout.FAB_SMALL, 1f);
			g.renderFakeItem(n.icon(), 0, 0);
			g.pose().popPose();
			int colour = ok ? IronManGui.GREEN : MISSING;
			String count = Math.min(n.have(), 999) + "/" + n.need();
			int cw = Math.round(font.width(count) * IronManUiLayout.FAB_SMALL);
			small(g, FormattedCharSequence.forward(count, net.minecraft.network.chat.Style.EMPTY), cx + r.w() - 2 - cw, cy + 3, colour);
			needName(g, n.icon().getHoverName(), cx + 15, cy, r.w() - 15 - Math.max(cw, 16) - 5);
			if (in(r, mx, my, x, y)) {
				boolean blueprint = n.icon().getItem() instanceof BlueprintItem;
				pendingTip = blueprint ? List.of(n.icon().getHoverName(), Component.translatable("screen.projecthero.stark_workbench.why.blueprint").withStyle(ChatFormatting.RED))
						: List.of(n.icon().getHoverName(), Component.translatable("screen.projecthero.stark_workbench.need_tip", n.need(), n.inMachine(), n.inPack())
								.withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.RED));
			}
		}
		if (needBar.max() > 0) {
			needBar.renderGlass(g, IronManGui.CYAN_DIM, mx, my);
		}
	}

	/** A material's name in {@code w} px: small on one line, or smaller on two when it is a long one. */
	private void needName(GuiGraphics g, Component name, int x, int y, int w) {
		if (font.width(name) * IronManUiLayout.FAB_SMALL <= w) {
			small(g, name.getVisualOrderText(), x, y + 3, IronManGui.TEXT);
			return;
		}
		float sc = 0.6f;
		List<FormattedCharSequence> lines = font.split(name, (int) (w / sc));
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			g.pose().pushPose();
			g.pose().translate(x, y + 1 + i * 5.5f, 340);
			g.pose().scale(sc, sc, 1f);
			g.drawString(font, lines.get(i), 0, 0, IronManGui.TEXT, false);
			g.pose().popPose();
		}
	}

	// ------------------------------------------------------------------ v0.17.2 (user): the Fabricate button

	/** What pressing the button does right now. */
	private enum Act { CANCEL, PIECE, GRID, NONE }

	private Act act = Act.NONE;
	/** Why it cannot run (the greyed button's reason), when {@link #act} is NONE. */
	private Component why;
	/** The recipe the button would run (PIECE / GRID). */
	private FabricationRecipe actRecipe;

	private net.minecraft.world.Container machine() {
		return menu.slots.get(0).container;
	}

	private int techLevel() {
		TonyStarkState s = stark();
		return s == null ? 0 : s.techLevel;
	}

	/**
	 * The client copy of the server's rule ({@link StarkWorkbench#decide} plus the loading step): Cancel while a job runs; a
	 * part laid out by hand in the tray; else the browsed piece when machine + inventory hold every material for it (for a
	 * whole suit: for its first piece) and the output has room; else greyed with the reason.
	 */
	private void computeAction() {
		actRecipe = null;
		why = null;
		if (menu.running()) {
			act = Act.CANCEL;
			return;
		}
		FabricationRecipe hand = StarkWorkbench.handPart(machine(), techLevel());
		if (hand != null && StarkWorkbench.canOutput(machine(), hand)) {
			act = Act.GRID;
			actRecipe = hand;
			return;
		}
		act = Act.NONE;
		if (era > StarkWorkbench.liveEras() || browseSuit == null || targets.isEmpty()) {
			why = Component.translatable("screen.projecthero.stark_workbench.why.nothing");
		} else if (StarkWorkbench.status(stark(), browseSuit) == StarkWorkbench.Status.LOCKED) {
			why = Component.translatable("screen.projecthero.stark_workbench.locked_hint", suitName(IronManItems.prerequisiteSuit(browseSuit)));
		} else if (!hasBlueprint()) {
			why = Component.translatable("screen.projecthero.stark_workbench.why.blueprint");
		} else if (!firstPieceReady) {
			why = Component.translatable("screen.projecthero.stark_workbench.why.missing");
		} else if (!StarkWorkbench.canOutput(machine(), targets.get(0))) {
			why = Component.translatable("screen.projecthero.stark_workbench.why.output");
		} else {
			act = Act.PIECE;
			actRecipe = targets.get(0);
		}
	}

	private static String seconds(int ticks) {
		return String.valueOf(Math.max(1, Math.round(ticks / 20f)));
	}

	private void renderBuild(GuiGraphics g, int x, int y, int mx, int my) {
		Rect b = IronManUiLayout.fabBuild();
		boolean active = act != Act.NONE;
		boolean cancel = act == Act.CANCEL;
		boolean hover = active && in(b, mx, my, x, y);
		int bx = x + b.x();
		int by = y + b.y();
		int fill = !active ? 0xC0101318 : cancel ? (hover ? 0xF05A2020 : 0xF0401818) : hover ? 0xF0204A5E : 0xF0143444;
		int edge = !active ? 0xFF262C36 : hover ? 0xFFFFFFFF : cancel ? IronManGui.ORANGE : IronManGui.CYAN;
		g.fill(bx, by, bx + b.w(), by + b.h(), fill);
		g.renderOutline(bx, by, b.w(), b.h(), edge);
		if (active && !cancel && !hover) {
			// a slow pulse on a ready button, so it reads as "press me"
			float pulse = 0.5f + 0.5f * (float) Math.sin(Util.getMillis() / 260.0);
			g.renderOutline(bx - 1, by - 1, b.w() + 2, b.h() + 2, IronManGui.alpha(IronManGui.CYAN, 0.25f + 0.35f * pulse));
		}
		String label = Component.translatable(cancel ? "screen.projecthero.stark_workbench.cancel" : "screen.projecthero.stark_workbench.fabricate")
				.getString().toUpperCase(Locale.ROOT);
		String t = IronManGui.fit(font, label, b.w() - 4);
		int tc = !active ? IronManGui.TEXT_MUTED : hover ? 0xFFFFFFFF : cancel ? IronManGui.ORANGE : IronManGui.CYAN;
		g.drawString(font, t, bx + (b.w() - font.width(t)) / 2, by + 2, tc, false);
		Rect fr = IronManUiLayout.fabFill();
		boolean canFill = canFill();
		boolean fillHover = canFill && in(fr, mx, my, x, y);
		g.fill(x + fr.x(), y + fr.y(), x + fr.right(), y + fr.bottom(), !canFill ? 0xC0101318 : fillHover ? 0xF0204A5E : 0xF0143444);
		g.renderOutline(x + fr.x(), y + fr.y(), fr.w(), fr.h(), !canFill ? 0xFF262C36 : fillHover ? 0xFFFFFFFF : IronManGui.CYAN_DIM);
		String fl = IronManGui.fit(font, Component.translatable("screen.projecthero.stark_workbench.fill").getString().toUpperCase(Locale.ROOT), fr.w() - 4);
		g.drawString(font, fl, x + fr.x() + (fr.w() - font.width(fl)) / 2, y + fr.y() + 2, !canFill ? IronManGui.TEXT_MUTED : fillHover ? 0xFFFFFFFF : IronManGui.TEXT, false);
		if (in(fr, mx, my, x, y)) {
			pendingTip = List.of(Component.translatable("screen.projecthero.stark_workbench.fill_tip"));
		}
		if (in(b, mx, my, x, y)) {
			pendingTip = switch (act) {
				case CANCEL -> List.of(Component.translatable("screen.projecthero.stark_workbench.cancel_tip"));
				case PIECE -> List.of(Component.translatable("screen.projecthero.stark_workbench.fabricate_tip", pieceName(browsePiece),
						suitName(browseSuit), seconds(choiceTicks)));
				case GRID -> List.of(Component.translatable("screen.projecthero.stark_workbench.fabricate_grid_tip",
						actRecipe.result().getHoverName(), seconds(actRecipe.timeTicks())));
				default -> List.of(why);
			};
		}
	}

	/** Is there anything in the pack that the browsed choice still needs in the machine? */
	private boolean canFill() {
		if (plan == null || browseSuit == null || StarkWorkbench.status(stark(), browseSuit) == StarkWorkbench.Status.LOCKED) {
			return false;
		}
		for (Need n : needs) {
			if (n.inPack() > 0 && n.inMachine() < n.need()) {
				return true;
			}
		}
		StarkFabricatorBlockEntity be = menu.machine();
		return be != null && plan.used().entrySet().stream().anyMatch(e -> e.getValue() > be.stock(e.getKey()) + be.pending(e.getKey()));
	}

	private void renderMachine(GuiGraphics g, int x, int y, int mx, int my) {
		int shelf = 0;
		for (int slot : StarkFabricatorBlockEntity.SHELF) {
			shelf += machine().getItem(slot).isEmpty() ? 0 : 1;
		}
		for (int i = 0; i < 2; i++) {
			Rect r = IronManUiLayout.fabPage(i);
			boolean sel = menu.shelfShown() == (i == 1);
			boolean hover = in(r, mx, my, x, y);
			g.fill(x + r.x(), y + r.y(), x + r.right(), y + r.bottom(), sel ? 0xF0123040 : hover ? 0xF0102230 : 0xD0080E14);
			g.renderOutline(x + r.x(), y + r.y(), r.w(), r.h(), sel ? IronManGui.CYAN : LINE);
			Component label = i == 0 ? Component.translatable("screen.projecthero.stark_workbench.page.materials")
					: Component.translatable("screen.projecthero.stark_workbench.page.parts", shelf);
			String t = IronManGui.fit(font, label, (int) ((r.w() - 4) / IronManUiLayout.FAB_SMALL));
			small(g, FormattedCharSequence.forward(t, net.minecraft.network.chat.Style.EMPTY), x + r.x() + (r.w() - font.width(t) * IronManUiLayout.FAB_SMALL) / 2f,
					y + r.y() + 2, sel ? IronManGui.CYAN : i == 1 && shelf > 0 ? IronManGui.GOLD : IronManGui.TEXT_DIM);
			if (hover) {
				pendingTip = List.of(Component.translatable("screen.projecthero.stark_workbench.page_tip." + (i == 0 ? "materials" : "parts")));
			}
		}
		// blueprint -> finished pieces, the arrow filling with the whole job
		int ax = x + IronManUiLayout.FAB_MACHINE_X + 20;
		int ay = y + IronManUiLayout.FAB_OUT_Y + 6;
		VanillaBars.bar(g, ax, ay, 20, menu.jobFraction(), IronManGui.CYAN);
		g.blitSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("container/villager/trade_arrow"), ax + 22, ay - 2, 10, 9);
		// empty blueprint slot ghost
		if (menu.blueprintStack().isEmpty()) {
			var sl = menu.slots.get(StarkFabricatorMenu.BLUEPRINT);
			g.renderFakeItem(new ItemStack(IronManItems.BLANK_BLUEPRINT), x + sl.x, y + sl.y);
			g.fill(x + sl.x, y + sl.y, x + sl.x + 16, y + sl.y + 16, 0xC0070C12);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		// everything is drawn in renderBg (panel-relative); no vanilla title / "Inventory" labels
	}

	// ------------------------------------------------------------------ render + tooltips + modal

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		pendingTip = null;
		super.render(g, mouseX, mouseY, partialTick);
		if (showInfo) {
			renderInfoOverlay(g);
			return;
		}
		if (pendingTip != null) {
			renderWrapped(g, pendingTip, mouseX, mouseY);
			return;
		}
		int x = leftPos;
		int y = topPos;
		for (int i = 0; i < StarkWorkbench.ERA_COUNT; i++) {
			if (in(IronManUiLayout.fabEraTab(i), mouseX, mouseY, x, y)) {
				renderWrapped(g, List.of(Component.translatable("screen.projecthero.stark_workbench.era", ERA_NUM[i]),
						Component.translatable(i < StarkWorkbench.liveEras() ? "screen.projecthero.stark_workbench.era_live." + (i + 1)
								: "screen.projecthero.stark_workbench.coming_soon").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
				return;
			}
		}
		if (era <= StarkWorkbench.liveEras()) {
			List<String> list = listed();
			for (int row = 0; row + listScroll < list.size(); row++) {
				Rect r = IronManUiLayout.fabListRow(row);
				if (r.bottom() > IronManUiLayout.FAB_LIST_Y + IronManUiLayout.FAB_LIST_H) {
					break;
				}
				if (in(r, mouseX, mouseY, x, y)) {
					String id = list.get(row + listScroll);
					StarkWorkbench.Status st = StarkWorkbench.status(stark(), id);
					Component line = switch (st) {
						case OWNED -> Component.translatable("screen.projecthero.stark_workbench.owned").withStyle(ChatFormatting.GREEN);
						case BUILDABLE -> Component.translatable("screen.projecthero.stark_workbench.buildable").withStyle(ChatFormatting.GOLD);
						default -> Component.translatable("screen.projecthero.stark_workbench.locked_hint",
								suitName(IronManItems.prerequisiteSuit(id))).withStyle(ChatFormatting.GRAY);
					};
					renderWrapped(g, List.of(suitName(id), line), mouseX, mouseY);
					return;
				}
			}
			if (browseSuit != null && in(IronManUiLayout.fabWhole(), mouseX, mouseY, x, y)) {
				renderWrapped(g, List.of(pieceName(StarkWorkbench.WHOLE_SUIT),
						Component.translatable("screen.projecthero.stark_workbench.whole_tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
				return;
			}
			for (int i = 0; i < 4 && browseSuit != null; i++) {
				if (in(IronManUiLayout.fabTab(i), mouseX, mouseY, x, y)) {
					boolean built = StarkWorkbench.pieceBuilt(stark(), browseSuit, i + 1);
					renderWrapped(g, List.of(pieceName(i + 1), Component.translatable(built ? "screen.projecthero.stark_workbench.piece_built"
							: "screen.projecthero.stark_workbench.piece_not_built").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
					return;
				}
			}
		}
		if (menu.blueprintStack().isEmpty() && in(slotRect(StarkFabricatorMenu.BLUEPRINT), mouseX, mouseY, x, y)) {
			renderWrapped(g, List.of(Component.translatable("screen.projecthero.stark_fabricator.blueprint"),
					Component.translatable("screen.projecthero.stark_workbench.blueprint_tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
			return;
		}
		if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.y == IronManUiLayout.FAB_OUT_Y && hoveredSlot.container == machine()) {
			renderWrapped(g, List.of(Component.translatable("screen.projecthero.stark_fabricator.output")), mouseX, mouseY);
			return;
		}
		this.renderTooltip(g, mouseX, mouseY);
	}

	private Rect slotRect(int i) {
		var sl = menu.slots.get(i);
		return new Rect(sl.x, sl.y, 16, 16);
	}

	/** Tooltips wrap at {@link TooltipWrap#MAX_WIDTH}. */
	private void renderWrapped(GuiGraphics g, List<Component> lines, int mx, int my) {
		List<FormattedCharSequence> out = new ArrayList<>();
		for (Component c : lines) {
			out.addAll(font.split(c, TooltipWrap.MAX_WIDTH));
		}
		g.renderTooltip(font, out, mx, my);
	}

	/** The View-more modal: drawn above everything, opaque, scrollable. */
	private void renderInfoOverlay(GuiGraphics g) {
		var pose = g.pose();
		pose.pushPose();
		pose.translate(0, 0, 400);
		g.fill(0, 0, this.width, this.height, 0xCC05080C);
		int w = Math.min(240, this.width - 20);
		int h = Math.min(200, this.height - 20);
		int rx = (this.width - w) / 2;
		int ry = (this.height - h) / 2;
		int hdr = 16;
		IronManGui.panel(g, rx, ry, w, h, 0xFF0B1018, IronManGui.PANEL_BORDER, IronManGui.CYAN);
		g.fill(rx + 1, ry + 1, rx + w - 1, ry + hdr, 0xFF111A26);
		g.fill(rx + 1, ry + hdr, rx + w - 1, ry + hdr + 1, IronManGui.alpha(IronManGui.CYAN_DIM, 0.8f));
		IronManSuit suit = IronManSuits.byId(browseSuit);
		g.drawString(font, IronManGui.fit(font, suitName(browseSuit), w - 30), rx + 6, ry + 4, IronManGui.CYAN, false);
		g.drawString(font, "x", rx + w - 10, ry + 4, IronManGui.TEXT_DIM, false);
		int top = ry + hdr + 4;
		int bot = ry + h - 4;
		int visible = bot - top;
		List<FormattedCharSequence> lines = new ArrayList<>();
		for (Component c : buildInfoLines(suit)) {
			lines.addAll(font.split(c, w - 18));
		}
		int contentH = lines.size() * 10;
		infoBar.layout(rx, top, rx + w - 7, bot, rx + w - 7);
		infoBar.content(contentH);
		g.enableScissor(rx, top, rx + w, bot);
		int yy = top - infoBar.offset();
		for (FormattedCharSequence c : lines) {
			if (yy + 10 >= top && yy <= bot) {
				g.drawString(font, c, rx + 7, yy, IronManGui.TEXT, false);
			}
			yy += 10;
		}
		g.disableScissor();
		infoBar.renderGlass(g, IronManGui.CYAN_DIM, -1, -1);
		pose.popPose();
	}

	private static Component partLine(Item item, int n) {
		return Component.literal(" " + n + "x ").withStyle(ChatFormatting.GRAY).append(new ItemStack(item).getHoverName().copy().withStyle(ChatFormatting.WHITE));
	}

	private List<Component> buildInfoLines(IronManSuit suit) {
		List<Component> out = new ArrayList<>();
		if (plan != null) {
			out.add(Component.translatable("screen.projecthero.stark_fabricator.needs_for", pieceName(browsePiece)).withStyle(ChatFormatting.GOLD));
			for (Need n : needs) {
				boolean ok = n.ok();
				out.add(Component.literal(ok ? " ✓ " : " ✗ ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)
						.append(Component.literal(n.need() + "x ").withStyle(ChatFormatting.GRAY))
						.append(n.icon().getHoverName().copy().withStyle(ChatFormatting.WHITE))
						.append(Component.literal(ok ? "" : "  (" + n.have() + ")").withStyle(ChatFormatting.DARK_GRAY)));
			}
			if (!plan.used().isEmpty()) {
				out.add(Component.translatable("screen.projecthero.stark_workbench.uses_parts").withStyle(ChatFormatting.GOLD));
				plan.used().forEach((item, n) -> out.add(partLine(item, n)));
			}
			if (!plan.steps().isEmpty()) {
				out.add(Component.translatable("screen.projecthero.stark_workbench.makes_parts").withStyle(ChatFormatting.GOLD));
				plan.steps().forEach(s -> out.add(partLine(s.item(), s.makes())));
			}
			out.add(Component.translatable("screen.projecthero.stark_fabricator.cost", seconds(choiceTicks)).withStyle(ChatFormatting.DARK_GRAY));
			out.add(Component.empty());
		}
		if (suit != null) {
			out.add(Component.translatable("screen.projecthero.stark_fabricator.suit_stats").withStyle(ChatFormatting.GOLD));
			for (com.projecthero.mod.ironman.ui.IronManComicText.Row r : com.projecthero.mod.ironman.ui.IronManComicText.stats(suit)) {
				out.add(Component.literal(" ").append(r.label().copy().withStyle(ChatFormatting.GRAY))
						.append(Component.literal("  " + r.value()).withStyle(ChatFormatting.WHITE)));
			}
			out.add(Component.translatable("screen.projecthero.ironman_comic.moves").withStyle(ChatFormatting.GOLD));
			for (Component line : com.projecthero.mod.ironman.ui.IronManComicText.moves(suit, new String[] { "R", "G", "X", "Z", "V" })) {
				out.add(Component.literal(" ").append(line.copy().withStyle(ChatFormatting.WHITE)));
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		if (showInfo) {
			infoBar.mouseScrolled(dy);
			return true;
		}
		if (new Rect(IronManUiLayout.FAB_LIST_X, IronManUiLayout.FAB_LIST_Y, IronManUiLayout.FAB_LIST_W, IronManUiLayout.FAB_LIST_H)
				.contains(mx - leftPos, my - topPos)) {
			listScroll = Math.max(0, listScroll - (int) Math.signum(dy));
			return true;
		}
		if (needBar.inView(mx, my)) {
			needBar.mouseScrolled(dy);
			return true;
		}
		return super.mouseScrolled(mx, my, dx, dy);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (showInfo) {
			if (infoBar.mouseClicked(mx, my, button)) {
				return true;
			}
			showInfo = false;
			infoBar.jump(0);
			return true;
		}
		if (listBar.mouseClicked(mx, my, button)) {
			listScroll = listBar.offset() / IronManUiLayout.FAB_LIST_ROW_H;
			return true;
		}
		if (needBar.mouseClicked(mx, my, button)) {
			return true;
		}
		int x = leftPos;
		int y = topPos;
		if (button == 0) {
			for (int i = 0; i < 2; i++) {
				if (in(IronManUiLayout.fabPage(i), mx, my, x, y)) {
					menu.showShelf(i == 1);
					click();
					return true;
				}
			}
			for (int i = 0; i < StarkWorkbench.liveEras(); i++) {
				if (in(IronManUiLayout.fabEraTab(i), mx, my, x, y)) {
					if (era != i + 1) {
						era = i + 1;
						browseSuit = null; // re-picked from the new tab's list (the job's suit, else the first buildable)
						listScroll = 0;
						click();
					}
					return true;
				}
			}
			for (int i = StarkWorkbench.liveEras(); i < StarkWorkbench.ERA_COUNT; i++) {
				if (in(IronManUiLayout.fabEraTab(i), mx, my, x, y)) {
					return true; // locked: "coming soon" (tooltip)
				}
			}
			if (era <= StarkWorkbench.liveEras()) {
				List<String> list = listed();
				for (int row = 0; row + listScroll < list.size(); row++) {
					Rect r = IronManUiLayout.fabListRow(row);
					if (r.bottom() > IronManUiLayout.FAB_LIST_Y + IronManUiLayout.FAB_LIST_H) {
						break;
					}
					if (in(r, mx, my, x, y)) {
						browseSuit = list.get(row + listScroll);
						browsePiece = browsingJob() && menu.selectedPiece() >= 1 ? menu.selectedPiece()
								: StarkWorkbench.firstUnbuiltPiece(stark(), browseSuit);
						click();
						return true;
					}
				}
				for (int i = 0; i < 4; i++) {
					if (in(IronManUiLayout.fabTab(i), mx, my, x, y)) {
						browsePiece = i + 1;
						click();
						return true;
					}
				}
				if (in(IronManUiLayout.fabWhole(), mx, my, x, y)) {
					browsePiece = StarkWorkbench.WHOLE_SUIT;
					click();
					return true;
				}
				if (in(IronManUiLayout.fabFill(), mx, my, x, y)) {
					if (canFill() && IronManItems.MARK_ORDER.contains(browseSuit)) {
						press(StarkWorkbench.fillButtonId(IronManItems.MARK_ORDER.indexOf(browseSuit), browsePiece));
					}
					return true;
				}
				if (in(IronManUiLayout.fabMore(), mx, my, x, y) && browseSuit != null) {
					showInfo = true;
					infoBar.jump(0);
					return true;
				}
				if (in(IronManUiLayout.fabBuild(), mx, my, x, y)) {
					workedOutAt = 0;
					workOut();
					computeAction();
					int id = switch (act) {
						case CANCEL -> StarkWorkbench.CANCEL_BUTTON;
						case PIECE -> IronManItems.MARK_ORDER.indexOf(browseSuit) < 0 ? -1
								: StarkWorkbench.buildButtonId(IronManItems.MARK_ORDER.indexOf(browseSuit), browsePiece);
						case GRID -> StarkWorkbench.FABRICATE_BUTTON;
						default -> -1;
					};
					press(id);
					return true;
				}
				if (in(new Rect(IronManUiLayout.FAB_HOLO_X, IronManUiLayout.FAB_HOLO_Y, IronManUiLayout.FAB_HOLO_W, IronManUiLayout.FAB_HOLO_H),
						mx, my, x, y)) {
					dragging = true;
					return true;
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	private void press(int buttonId) {
		if (buttonId >= 0 && minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
			workedOutAt = 0;
			click();
		}
	}

	private void click() {
		if (minecraft != null) {
			minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
					net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.35f));
		}
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (infoBar.mouseDragged(mx, my, button)) {
			return true;
		}
		if (listBar.mouseDragged(mx, my, button)) {
			listScroll = listBar.offset() / IronManUiLayout.FAB_LIST_ROW_H;
			return true;
		}
		if (needBar.mouseDragged(mx, my, button)) {
			return true;
		}
		if (dragging && button == 0) {
			yaw += (float) dx * 2.5f;
			lastDragMs = Util.getMillis();
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (infoBar.mouseReleased(button) | listBar.mouseReleased(button) | needBar.mouseReleased(button)) {
			return true;
		}
		if (dragging && button == 0) {
			dragging = false;
			lastDragMs = Util.getMillis();
			return true;
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (showInfo && key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
			showInfo = false;
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}
}
