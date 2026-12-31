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
import com.projecthero.mod.ironman.fabricator.SuitBuildTimes;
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
 * The Stark Workbench screen. v0.18.11 (user: "use the assembly line layout please"), 320 x 236 so it fits a 320 x 240 GUI
 * (geometry in {@link IronManUiLayout}):
 * <pre>
 *   Stark Workbench        [View more] [&lt;  (state) Mk VII  Silver Centurion  &gt;]   (the name opens the list of suits)
 *   what is going on now                                            about 23 s
 *   [part]-[part]-[part]-[part]-[part]-...   (scrolls, follows the job)   &gt; [armour]
 *   ================ the whole job ================
 *   [Helmet]      | the whole suit, turning   | raw materials in two columns, have / need,
 *   [Chest]       | (drag to spin): the piece | missing ones first (scrolls)
 *   [Legs]        | chosen is lit and fills   |
 *   [Boots]       | in as it is built         |
 *   [Whole suit]  |                           | [Fill] [ Fabricate / Cancel / "Need 2 more Gold" ]
 *   [Tray] [Left over ...]                      Inventory
 *   7 x 3 slots, blueprint -> 4 outputs         the player's slots
 * </pre>
 * Browsing is local to the screen. Nothing builds until the main button is pressed: it sends the suit + piece to the server
 * ({@link StarkWorkbench#fabricate}), which loads the blueprint and the materials from the inventory into the machine and
 * starts the job; with a part laid out by hand in the tray it makes that instead ({@link StarkWorkbench#FABRICATE_BUTTON});
 * while a job runs it is Cancel. When it cannot run it is greyed and says what is wrong (the same rule as the server,
 * {@link StarkWorkbench#decide}).
 *
 * <p>The list shows raw materials only ({@link FabricationPlan}): the machine makes every part from them. "have" counts what
 * the machine + the inventory hold, i.e. what Fabricate and Fill can load, and finished parts lower the need.
 */
public class StarkWorkbenchScreen extends AbstractContainerScreen<StarkFabricatorMenu> {
	private static final String[] PIECE_KEYS = { "helmet", "chestplate", "leggings", "boots" };
	private static final ArmorItem.Type[] PIECE_TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
			ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String[] ERA_NUM = { "I", "II", "III", "IV" };
	private static final String[] STAT_KEYS = { "armour", "integrity", "reactor", "flight" };
	private static final int[] STAT_COLORS = { 0xFF7FE9FF, 0xFFE05A4A, 0xFF58C8FF, 0xFFFFC24A };
	private static final String T = "screen.projecthero.stark_workbench.";

	private static final int BG = 0xF80B1018;
	private static final int SECTION = 0xE00A141E;
	private static final int LINE = 0xFF1F5A70;
	private static final int EDGE = 0xFF29445A;
	private static final int MISSING = 0xFFFF6A6A;
	private static final float SMALL = IronManUiLayout.FAB_SMALL;

	private String browseSuit;
	private int browsePiece;
	/** The era tab of the open picker. */
	private int era = 1;
	private boolean pickOpen;
	private int listScroll;
	private float yaw = 205f;
	private boolean dragging;
	private long lastDragMs;
	private long lastFrameMs;
	private boolean showInfo;
	private final VanillaMenu.Scroll infoBar = new VanillaMenu.Scroll(12, 1).glass(7);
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

	/** Every suit the picker's arrows step through, in the order they are built. */
	private static List<String> allSuits() {
		List<String> out = new ArrayList<>();
		for (int e = 1; e <= StarkWorkbench.liveEras(); e++) {
			out.addAll(StarkWorkbench.eraSuits(e));
		}
		return out;
	}

	private static int eraOf(String suit) {
		for (int e = 1; e <= StarkWorkbench.liveEras(); e++) {
			if (StarkWorkbench.eraSuits(e).contains(suit)) {
				return e;
			}
		}
		return 1;
	}

	private void browse(String suit) {
		browseSuit = suit;
		era = eraOf(suit);
		StarkFabricatorBlockEntity.View v = view();
		browsePiece = v != null && v.running() && v.suit().equals(suit) ? v.whole() ? StarkWorkbench.WHOLE_SUIT : v.piece()
				: browsingJob() && menu.selectedPiece() >= 1 ? menu.selectedPiece() : StarkWorkbench.firstUnbuiltPiece(stark(), suit);
	}

	private void ensureBrowse() {
		String wanted = menu.takeWantedSuit();
		if (wanted != null) { // JEI's "+"
			browse(wanted);
			browsePiece = menu.wantedPiece();
			return;
		}
		if (browseSuit != null) {
			return;
		}
		String job = jobSuit();
		if (job != null && IronManSuits.byId(job) != null) {
			browse(job);
			return;
		}
		List<String> all = allSuits();
		browse(all.stream().filter(id -> StarkWorkbench.status(stark(), id) == StarkWorkbench.Status.BUILDABLE).findFirst().orElse(all.get(0)));
	}

	private void step(int dir) {
		List<String> all = allSuits();
		int i = all.indexOf(browseSuit);
		browse(all.get(Math.floorMod((i < 0 ? 0 : i) + dir, all.size())));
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
	/** What the first piece of the choice still lacks. */
	private Map<Item, Integer> firstMissing = Map.of();
	private int choiceTicks;
	private long workedOutAt;
	private String workedOutFor = "";

	/** Is {@code suit} made in one go (the living Mk XVIII)? Then there is only the whole suit to pick. */
	private static boolean oneJob(String suit) {
		return com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit);
	}

	private Component jobPieceName(StarkFabricatorBlockEntity.View v) {
		return pieceName(oneJob(v.suit()) ? StarkWorkbench.WHOLE_SUIT : v.piece());
	}

	private void workOut() {
		if (oneJob(browseSuit)) {
			browsePiece = StarkWorkbench.WHOLE_SUIT;
		}
		long now = Util.getMillis();
		StarkFabricatorBlockEntity be = menu.machine();
		String key = browseSuit + "/" + browsePiece;
		if (now - workedOutAt < 100 && key.equals(workedOutFor)) {
			return;
		}
		if (!key.equals(workedOutFor)) {
			needBar.jump(0);
			lineTo = 0;
			lineAt = 0;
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
		choiceTicks = SuitBuildTimes.shownTicks(book.choice(browseSuit, browsePiece));
		firstMissing = targets.isEmpty() ? Map.of() : FabricationPlan.of(book, targets.subList(0, 1), supply).missing(supply);
		firstPieceReady = !targets.isEmpty() && firstMissing.isEmpty();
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
		layLine();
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

	// ------------------------------------------------------------------ words

	/** {@code s} in {@code w} px with its middle at {@code yMid}: at scale {@code most}, smaller when it is long, cut only below the least size. */
	private void words(GuiGraphics g, String s, float x, float yMid, int w, float most, int colour, int align) {
		float sc = Math.min(most, w / (float) Math.max(1, font.width(s)));
		if (sc < IronManUiLayout.FAB_LEAST) {
			sc = Math.min(most, IronManUiLayout.FAB_LEAST);
			s = IronManGui.fit(font, s, (int) (w / sc));
		}
		float width = font.width(s) * sc;
		g.pose().pushPose();
		g.pose().translate(align < 0 ? x : align == 0 ? x + (w - width) / 2f : x + w - width, yMid - 3.5f * sc, 340);
		g.pose().scale(sc, sc, 1f);
		g.drawString(font, s, 0, 0, colour, false);
		g.pose().popPose();
	}

	private static String suitLabel(String id) {
		String comic = "projecthero.ironman.suit." + id + ".comic";
		return Component.translatable("projecthero.ironman.suit." + id + ".name").getString()
				+ (net.minecraft.client.resources.language.I18n.exists(comic) ? "  " + Component.translatable(comic).getString() : "");
	}

	private static String path(Item item) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
	}

	/** A material's short name ("Gold") where the language has one, else its own. */
	private static Component shortName(Item item) {
		String key = T + "short." + path(item);
		return net.minecraft.client.resources.language.I18n.exists(key) ? Component.translatable(key) : new ItemStack(item).getHoverName();
	}

	private static void icon(GuiGraphics g, ItemStack stack, float x, float y, float size) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(size / 16f, size / 16f, 1f);
		g.renderFakeItem(stack, 0, 0);
		g.pose().popPose();
	}

	/** A flat button or cell. */
	private static void box(GuiGraphics g, int x, int y, Rect r, int fill, int edge) {
		g.fill(x + r.x(), y + r.y(), x + r.right(), y + r.bottom(), fill);
		g.renderOutline(x + r.x(), y + r.y(), r.w(), r.h(), edge);
	}

	// ------------------------------------------------------------------ background

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		ensureBrowse();
		workOut();
		computeAction();
		int x = leftPos;
		int y = topPos;
		IronManGui.panel(g, x, y, imageWidth, imageHeight, BG, IronManGui.CYAN_DIM, IronManGui.CYAN);
		renderHeader(g, x, y, mouseX, mouseY);
		renderLine(g, x, y, mouseX, mouseY);
		renderPieces(g, x, y, mouseX, mouseY);
		renderSuit(g, x, y, partialTick, mouseX, mouseY);
		renderNeeds(g, x, y, mouseX, mouseY);
		renderButtons(g, x, y, mouseX, mouseY);
		renderMachine(g, x, y, mouseX, mouseY);
	}

	private void renderHeader(GuiGraphics g, int x, int y, int mx, int my) {
		g.fill(x + 1, y + 1, x + imageWidth - 1, y + 16, 0xFF111A26);
		words(g, Component.translatable(T + "title").getString(), x + 6, y + 9, IronManUiLayout.FAB_TITLE_W, 1f, IronManGui.CYAN, -1);
		Rect more = IronManUiLayout.fabMore();
		boolean hot = in(more, mx, my, x, y);
		box(g, x, y, more, hot ? 0xFF183044 : 0xFF0C121A, hot ? IronManGui.CYAN : EDGE);
		words(g, Component.translatable("screen.projecthero.stark_fabricator.view_more").getString(), x + more.x() + 2, y + 9, more.w() - 4, SMALL,
				hot ? 0xFFFFFFFF : IronManGui.TEXT_DIM, 0);
		Rect pick = IronManUiLayout.fabPick();
		boolean over = in(pick, mx, my, x, y);
		box(g, x, y, pick, pickOpen ? 0xFF123040 : 0xFF0C121A, pickOpen || over ? IronManGui.CYAN : EDGE);
		for (int dir = -1; dir <= 1; dir += 2) {
			Rect a = IronManUiLayout.fabPickArrow(dir);
			boolean h = in(a, mx, my, x, y);
			if (h) {
				g.fill(x + a.x() + 1, y + a.y() + 1, x + a.right() - 1, y + a.bottom() - 1, 0xFF183044);
				pendingTip = List.of(Component.translatable(T + (dir < 0 ? "suit_before" : "suit_after")));
			}
			g.drawString(font, dir < 0 ? "<" : ">", x + a.x() + 5, y + a.y() + 3, h ? 0xFFFFFFFF : IronManGui.CYAN, false);
		}
		int nx = pick.x() + IronManUiLayout.FAB_PICK_ARROW;
		statusIcon(g, x + nx + 2, y + 6, StarkWorkbench.status(stark(), browseSuit));
		words(g, suitLabel(browseSuit), x + nx + 12, y + 9, pick.w() - 2 * IronManUiLayout.FAB_PICK_ARROW - 22, 0.9f, over ? 0xFFFFFFFF : IronManGui.TEXT, 0);
		int dx = x + pick.right() - IronManUiLayout.FAB_PICK_ARROW - 8; // the "there is a list" mark
		for (int i = 0; i < 3; i++) {
			g.fill(dx + i, y + 8 + i, dx + 5 - i, y + 9 + i, IronManGui.CYAN_DIM);
		}
		if (over && pendingTip == null) {
			pendingTip = List.of(suitName(browseSuit), statusLine(browseSuit), Component.translatable(T + "pick_tip").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static void statusIcon(GuiGraphics g, int x, int y, StarkWorkbench.Status st) {
		switch (st) {
			case OWNED -> checkIcon(g, x, y, IronManGui.GREEN);
			case BUILDABLE -> hammerIcon(g, x, y, IronManGui.GOLD);
			default -> lockIcon(g, x + 1, y, IronManGui.TEXT_MUTED);
		}
	}

	private Component statusLine(String id) {
		return switch (StarkWorkbench.status(stark(), id)) {
			case OWNED -> Component.translatable(T + "owned").withStyle(ChatFormatting.GREEN);
			case BUILDABLE -> Component.translatable(T + "buildable").withStyle(ChatFormatting.GOLD);
			default -> Component.translatable(T + "locked_hint", Component.literal(suitLabel(IronManItems.prerequisiteSuit(id)))).withStyle(ChatFormatting.GRAY);
		};
	}

	// ------------------------------------------------------------------ the assembly line

	private enum Stage { PLANNED, DONE, NOW, WAITING, LATER }

	/** One thing on the line: a part (or, for a whole suit, a finished piece between the parts). {@code count} 0 = not shown. */
	private record Chip(Item item, int count, Stage stage) {
	}

	private List<Chip> chips = List.of();
	/** The armour (or hand-made part) at the end of the line. */
	private Chip goal;
	private int current = -1;
	private double lineAt;
	private double lineTo;
	private long lineByHand;

	private Item armour(String suit, int piece) {
		IronManSuit s = IronManSuits.byId(suit);
		return s == null || piece < 1 || piece > 4 ? null : s.armor(PIECE_TYPES[piece - 1]);
	}

	/** What the line shows: the running job, else what the choice would take. */
	private void layLine() {
		List<Chip> out = new ArrayList<>();
		StarkFabricatorBlockEntity be = menu.machine();
		StarkFabricatorBlockEntity.View v = view();
		goal = null;
		current = -1;
		chips = out;
		if (be == null || book == null) {
			return;
		}
		if (v == null || !v.running()) {
			FabricationRecipe hand = StarkWorkbench.handPart(be, techLevel());
			if (hand != null) {
				goal = new Chip(hand.result().getItem(), hand.result().getCount(), Stage.PLANNED);
				return;
			}
			for (FabricationPlan.Step s : FabricationPlan.line(book, targets, StarkWorkbench.supply(book, be, playerInventoryOf()))) {
				out.add(new Chip(s.item(), s.makes(), Stage.PLANNED));
			}
		} else {
			for (int p = 1; v.whole() && p < v.piece(); p++) {
				out.add(new Chip(armour(v.suit(), p), 0, Stage.DONE));
			}
			v.made().forEach(item -> out.add(new Chip(item, 0, Stage.DONE)));
			boolean waits = !v.waiting().isEmpty();
			if (v.product() != null) {
				current = out.size();
				out.add(new Chip(v.product(), v.count(), waits ? Stage.WAITING : Stage.NOW));
			} else if (v.waitItem() != null) {
				current = out.size();
				out.add(new Chip(v.waitItem(), v.waitCount(), Stage.WAITING));
			}
			for (FabricationPlan.Step s : FabricationPlan.line(book, be.remaining(book), item -> be.stock(item) + be.pending(item))) {
				out.add(new Chip(s.item(), s.makes(), Stage.LATER));
			}
		}
		if (!out.isEmpty()) {
			goal = out.remove(out.size() - 1);
		}
	}

	private double lineMax() {
		return Math.max(0, chips.size() * IronManUiLayout.FAB_CHIP_STEP - IronManUiLayout.FAB_LINE_W);
	}

	private void scrollLine(double by) {
		lineTo = net.minecraft.util.Mth.clamp(lineTo + by, 0, lineMax());
		lineByHand = Util.getMillis();
	}

	private void renderLine(GuiGraphics g, int x, int y, int mx, int my) {
		StarkFabricatorBlockEntity.View v = view();
		boolean running = v != null && v.running();
		Rect r = IronManUiLayout.fabLine();
		box(g, x, y, r, SECTION, LINE);

		// what is going on, and how long it takes
		boolean waits = running && !v.waiting().isEmpty();
		String time = waits ? "" : running ? Component.translatable(T + "time_left", SuitBuildTimes.text(menu.ticksLeft())).getString()
				: targets.isEmpty() || done || act == Act.GRID ? "" : Component.translatable(T + "time", SuitBuildTimes.text(choiceTicks)).getString();
		int tw = (int) Math.ceil(font.width(time) * SMALL);
		if (tw > 0) {
			words(g, time, x + r.right() - 6 - tw, y + r.y() + 6, tw + 1, SMALL, IronManGui.TEXT_DIM, 1);
		}
		int colour;
		Component say;
		if (running) {
			colour = waits ? IronManGui.ORANGE : IronManGui.GOLD;
			say = jobLine(v);
			if (v.piece() > 0 && (v.whole() || !showingJob())) {
				Component which = showingJob() ? jobPieceName(v) : Component.literal(suitName(v.suit()).getString() + " " + jobPieceName(v).getString());
				say = Component.translatable(T + "job_of", which, say);
			}
		} else if (done) {
			colour = IronManGui.GREEN;
			say = Component.translatable(T + "finished");
		} else if (act == Act.GRID) {
			colour = IronManGui.CYAN;
			say = Component.translatable(T + "ready_part", actRecipe.result().getHoverName());
		} else if (StarkWorkbench.status(stark(), browseSuit) == StarkWorkbench.Status.LOCKED) {
			colour = IronManGui.ORANGE;
			say = why == null ? Component.empty() : why;
		} else if (act == Act.PIECE && !needs.stream().allMatch(Need::ok)) {
			colour = IronManGui.CYAN;
			say = Component.translatable(T + "ready_first", pieceName(1));
		} else {
			colour = IronManGui.TEXT_DIM;
			say = Component.translatable(T + (chips.isEmpty() ? "line_none" : "line"));
		}
		words(g, say.getString(), x + r.x() + 5, y + r.y() + 6, r.w() - 14 - tw, SMALL, colour, -1);

		// the parts
		long now = Util.getMillis();
		if (running && now - lineByHand > 4000) {
			int at = current >= 0 ? current : chips.size();
			lineTo = Math.max(0, Math.min(lineMax(), (at - 5) * (double) IronManUiLayout.FAB_CHIP_STEP));
		}
		lineTo = Math.min(lineTo, lineMax());
		lineAt += (lineTo - lineAt) * 0.2;
		if (Math.abs(lineTo - lineAt) < 0.5) {
			lineAt = lineTo;
		}
		int x0 = x + IronManUiLayout.FAB_LINE_X;
		int cy = y + IronManUiLayout.FAB_CHIP_Y;
		int size = IronManUiLayout.FAB_CHIP;
		g.flush();
		g.enableScissor(x0, y + r.y(), x0 + IronManUiLayout.FAB_LINE_W, y + r.bottom());
		for (int i = 0; i < chips.size(); i++) {
			int cx = x0 + (int) Math.round(i * IronManUiLayout.FAB_CHIP_STEP - lineAt);
			if (cx + size < x0 || cx > x0 + IronManUiLayout.FAB_LINE_W) {
				continue;
			}
			Chip c = chips.get(i);
			if (i > 0) {
				g.fill(cx - 3, cy + size / 2, cx, cy + size / 2 + 1, running && (c.stage() == Stage.DONE || i == current) ? IronManGui.GREEN : EDGE);
			}
			chip(g, c, cx, cy, size, now);
		}
		g.disableScissor();
		int mid = cy + size / 2;
		boolean before = lineTo > 0;
		int after = (int) Math.ceil((lineMax() - lineTo) / IronManUiLayout.FAB_CHIP_STEP);
		if (before) {
			words(g, "<", x + r.x() + 2, mid, 7, 1f, IronManGui.CYAN, 0);
		}
		words(g, ">", x0 + IronManUiLayout.FAB_LINE_W + 1, after > 0 ? mid - 3 : mid, 9, 1f, IronManGui.CYAN, 0);
		if (after > 0) {
			words(g, "+" + after, x0 + IronManUiLayout.FAB_LINE_W, mid + 5, 12, 0.6f, IronManGui.TEXT_DIM, 0);
		}
		if (goal != null) {
			Rect gr = IronManUiLayout.fabGoal();
			chip(g, goal, x + gr.x(), y + gr.y(), gr.w(), now);
		}
		VanillaBars.bar(g, x + r.x() + 2, y + IronManUiLayout.FAB_LINE_BAR_Y, r.w() - 4, running ? menu.jobFraction() : 0f, waits ? IronManGui.ORANGE : IronManGui.CYAN);
		Chip under = chipAt(mx, my);
		if (under != null) {
			pendingTip = chipTip(under);
		}
	}

	private void chip(GuiGraphics g, Chip c, int cx, int cy, int size, long now) {
		boolean isGoal = c == goal;
		int edge = switch (c.stage()) {
			case DONE -> IronManGui.GREEN;
			case NOW -> IronManGui.GOLD;
			case WAITING -> IronManGui.ORANGE;
			default -> isGoal ? IronManGui.CYAN : EDGE;
		};
		int fill = switch (c.stage()) {
			case DONE -> 0xFF0D2A22;
			case NOW -> 0xFF2A2008;
			case WAITING -> 0xFF331A08;
			default -> isGoal ? 0xFF183044 : 0xFF0C121A;
		};
		g.fill(cx, cy, cx + size, cy + size, fill);
		g.renderOutline(cx, cy, size, size, edge);
		icon(g, new ItemStack(c.item()), cx + (size - 16) / 2f, cy + (size - 16) / 2f, 16);
		g.pose().pushPose();
		g.pose().translate(0, 0, 300);
		if (c.stage() == Stage.LATER) {
			g.fill(cx + 1, cy + 1, cx + size - 1, cy + size - 1, isGoal ? 0x60101820 : 0xA00C121A);
		} else if (c.stage() == Stage.DONE) {
			checkIcon(g, cx + size - 9, cy + size - 8, IronManGui.GREEN);
		} else if (c.stage() == Stage.NOW || c.stage() == Stage.WAITING) {
			float pulse = 0.5f + 0.5f * (float) Math.sin(now / 200.0);
			g.renderOutline(cx + 1, cy + 1, size - 2, size - 2, IronManGui.alpha(edge, 0.2f + 0.5f * pulse));
			if (c.stage() == Stage.NOW) { // this one's own progress, along its foot
				g.fill(cx + 1, cy + size - 2, cx + 1 + Math.round((size - 2) * progressFrac()), cy + size - 1, IronManGui.GOLD);
			}
		}
		g.pose().popPose();
		if (c.count() > 1 || c.count() == 1 && !isGoal && c.stage() != Stage.DONE && !(c.item() instanceof ArmorItem)) {
			String n = String.valueOf(c.count());
			float tx = cx + size - 1 - font.width(n) * SMALL;
			small(g, n, tx + 0.75f, cy + size - 7 + 0.75f, 0xFF000000);
			small(g, n, tx, cy + size - 7, c.stage() == Stage.LATER ? IronManGui.TEXT_DIM : 0xFFFFFFFF);
		}
	}

	private Chip chipAt(double mx, double my) {
		double cx = mx - leftPos;
		double cy = my - topPos;
		if (IronManUiLayout.fabGoal().contains(cx, cy)) {
			return goal;
		}
		if (cy < IronManUiLayout.FAB_CHIP_Y || cy >= IronManUiLayout.FAB_CHIP_Y + IronManUiLayout.FAB_CHIP || cx < IronManUiLayout.FAB_LINE_X
				|| cx >= IronManUiLayout.FAB_LINE_X + IronManUiLayout.FAB_LINE_W) {
			return null;
		}
		double at = cx - IronManUiLayout.FAB_LINE_X + lineAt;
		int i = (int) (at / IronManUiLayout.FAB_CHIP_STEP);
		return i >= 0 && i < chips.size() && at - i * IronManUiLayout.FAB_CHIP_STEP < IronManUiLayout.FAB_CHIP ? chips.get(i) : null;
	}

	private List<Component> chipTip(Chip c) {
		List<Component> tip = new ArrayList<>();
		tip.add(new ItemStack(c.item()).getHoverName());
		if (c.stage() == Stage.WAITING) {
			tip.add(jobLine(view()).copy().withStyle(ChatFormatting.GOLD));
			return tip;
		}
		tip.add(switch (c.stage()) {
			case DONE -> Component.translatable(T + "chip.done").withStyle(ChatFormatting.GREEN);
			case NOW -> Component.translatable(T + "chip.now").withStyle(ChatFormatting.GOLD);
			default -> Component.translatable(T + "chip.makes", c.count()).withStyle(ChatFormatting.GRAY);
		});
		FabricationRecipe r = book == null ? null : book.part(c.item());
		if (r != null) {
			tip.add(Component.translatable(T + "chip.from", names(r.inputs().stream().map(FabricationRecipe.Input::item).toList())).withStyle(ChatFormatting.GRAY));
		}
		if (c == goal && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("jei")) {
			tip.add(Component.translatable(T + "goal_jei").withStyle(ChatFormatting.DARK_GRAY));
		}
		return tip;
	}

	/** "Gold Ingot, Redstone, Diamond". */
	private static Component names(List<Item> items) {
		net.minecraft.network.chat.MutableComponent out = Component.empty();
		for (int i = 0; i < items.size(); i++) {
			out.append(i == 0 ? "" : ", ").append(new ItemStack(items.get(i)).getHoverName());
		}
		return out;
	}

	/** Is the suit list or the View more page open over the screen? */
	public boolean covered() {
		return pickOpen || showInfo;
	}

	/** The armour at the end of the line (empty: none). */
	public ItemStack goalStack() {
		return goal == null ? ItemStack.EMPTY : new ItemStack(goal.item());
	}

	/** JEI: the item under the mouse on the line or in the list, and where it is on the screen (R / U work on it). */
	public Map.Entry<ItemStack, Rect> ingredientAt(double mx, double my) {
		if (pickOpen || showInfo) {
			return null;
		}
		Chip c = chipAt(mx, my);
		if (c != null) {
			return Map.entry(new ItemStack(c.item()), new Rect((int) mx - 8, topPos + IronManUiLayout.FAB_CHIP_Y, 16, IronManUiLayout.FAB_CHIP));
		}
		int i = needAt(mx, my);
		if (i >= 0) {
			Rect r = IronManUiLayout.fabNeedRow(i - firstNeed());
			return Map.entry(needs.get(i).icon(), new Rect(leftPos + r.x(), topPos + r.y(), r.w(), r.h()));
		}
		return null;
	}

	// ------------------------------------------------------------------ the pieces and the turning suit

	/** The sign on a piece's button. Without a job: MADE = built at some time. While this suit is being made only the job counts. */
	private enum Mark { NONE, MADE, WORKING, FINISHED, LATER }

	private Mark mark(int piece) {
		StarkFabricatorBlockEntity.View v = view();
		if (v != null && v.running() && v.suit().equals(browseSuit)) {
			if (piece == v.piece() || v.whole() && piece == StarkWorkbench.WHOLE_SUIT) {
				return Mark.WORKING;
			}
			return !v.whole() ? Mark.NONE : piece < v.piece() ? Mark.FINISHED : Mark.LATER;
		}
		TonyStarkState s = stark();
		return (piece == StarkWorkbench.WHOLE_SUIT ? StarkWorkbench.owned(s, browseSuit) : StarkWorkbench.pieceBuilt(s, browseSuit, piece)) ? Mark.MADE : Mark.NONE;
	}

	private Component markTip(Mark m, int piece) {
		StarkFabricatorBlockEntity.View v = view();
		boolean whole = piece == StarkWorkbench.WHOLE_SUIT;
		return switch (m) {
			case MADE -> Component.translatable(T + (whole ? "whole_built" : "piece_built")).withStyle(ChatFormatting.GREEN);
			case FINISHED -> Component.translatable(T + "piece_finished").withStyle(ChatFormatting.GREEN);
			case WORKING -> Component.translatable(T + (v.waiting().isEmpty() ? "chip.now" : "piece_waiting")).withStyle(ChatFormatting.GOLD);
			case LATER -> Component.translatable(T + "piece_later").withStyle(ChatFormatting.GRAY);
			case NONE -> whole ? null : Component.translatable(T + (StarkWorkbench.pieceBuilt(stark(), browseSuit, piece) ? "piece_built" : "piece_not_built")).withStyle(ChatFormatting.GRAY);
		};
	}

	/** A turning ring of eight dots (9 x 9); orange and standing still while the job waits. */
	private void workingIcon(GuiGraphics g, int x, int y) {
		StarkFabricatorBlockEntity.View v = view();
		boolean moving = v.waiting().isEmpty() && v.advancing();
		int colour = moving ? IronManGui.GOLD : IronManGui.ORANGE;
		int head = moving ? (int) (Util.getMillis() / 110 % 8) : -1;
		int[] dx = { 3, 6, 7, 6, 3, 1, 0, 1 };
		int[] dy = { 0, 1, 4, 6, 7, 6, 4, 1 };
		for (int i = 0; i < 8; i++) {
			int behind = Math.floorMod(head - i, 8);
			float lit = !moving ? (i % 2 == 0 ? 1f : 0.25f) : behind == 0 ? 1f : behind == 1 ? 0.75f : behind == 2 ? 0.5f : 0.2f;
			g.fill(x + dx[i], y + dy[i], x + dx[i] + 2, y + dy[i] + 2, IronManGui.alpha(colour, lit));
		}
	}

	private void renderPieces(GuiGraphics g, int x, int y, int mx, int my) {
		for (int i = oneJob(browseSuit) ? 4 : 0; i < 5; i++) {
			Rect r = IronManUiLayout.fabTab(i);
			boolean sel = browsePiece == i + 1;
			boolean hot = in(r, mx, my, x, y);
			Mark mark = mark(i + 1);
			boolean signed = mark != Mark.NONE && mark != Mark.LATER;
			box(g, x, y, r, sel ? 0xFF183044 : hot ? 0xFF142230 : 0xFF0C121A, sel ? IronManGui.CYAN : hot ? IronManGui.CYAN_DIM : EDGE);
			Item item = armour(browseSuit, i + 1);
			int tx = 5;
			if (item != null) {
				icon(g, new ItemStack(item), x + r.x() + 2, y + r.y() + 1, 14);
				tx = 19;
			}
			words(g, pieceName(i + 1).getString(), x + r.x() + tx, y + r.y() + r.h() / 2f, r.w() - tx - (signed ? 11 : 3), 1f,
					sel ? 0xFFFFFFFF : hot ? IronManGui.TEXT : IronManGui.TEXT_DIM, -1);
			if (mark == Mark.WORKING) {
				workingIcon(g, x + r.right() - 11, y + r.y() + r.h() / 2 - 4);
			} else if (signed) {
				checkIcon(g, x + r.right() - 10, y + r.y() + 4, IronManGui.GREEN);
			}
			if (hot) {
				List<Component> tip = new ArrayList<>(List.of(pieceName(i + 1)));
				Component says = markTip(mark, i + 1);
				if (says != null) {
					tip.add(says);
				}
				if (i == 4 && mark != Mark.WORKING) {
					tip.add(Component.translatable(T + (oneJob(browseSuit) ? "one_job_tip" : "whole_tip")).withStyle(ChatFormatting.GRAY));
				}
				pendingTip = tip;
			}
		}
	}

	/** How far the preview has piece {@code p} filled in: 0..1, or -1 = only a blueprint of it. */
	private float filled(int p, float partialTick) {
		StarkFabricatorBlockEntity.View v = view();
		if (showingJob()) {
			if (v.piece() == p || oneJob(browseSuit)) { // its parts are the first half of it, putting it together is the second
				return v.building() ? 0.5f + 0.5f * smoothProgress(partialTick)
						: 0.5f * Math.min(1f, (v.step() - 1 + (v.product() != null ? smoothProgress(partialTick) : 0f)) / Math.max(1, v.steps()));
			}
			if (v.whole()) {
				return p < v.piece() ? 1f : -1f;
			}
		} else if (browsePiece == p || browsePiece == StarkWorkbench.WHOLE_SUIT) {
			return 1f;
		}
		return StarkWorkbench.pieceBuilt(stark(), browseSuit, p) ? 1f : -1f;
	}

	/**
	 * The suit, turning slowly (drag to spin): the real armour models ({@link WorkbenchBuildFx}, as on the desk). The chosen
	 * piece is lit and framed; what is neither chosen nor built is a blueprint; the piece in work fills in with the job.
	 */
	private void renderSuit(GuiGraphics g, int x, int y, float partialTick, int mx, int my) {
		Rect r = IronManUiLayout.fabHolo();
		int x0 = x + r.x();
		int y0 = y + r.y();
		int w = r.w();
		int h = r.h();
		box(g, x, y, r, 0xFF08121B, LINE);
		for (int i = 8; i < w; i += 8) {
			g.fill(x0 + i, y0 + 1, x0 + i + 1, y0 + h - 1, 0x1237C6E8);
		}
		for (int i = 8; i < h; i += 8) {
			g.fill(x0 + 1, y0 + i, x0 + w - 1, y0 + i + 1, 0x1237C6E8);
		}
		long now = Util.getMillis();
		if (!dragging && now - lastDragMs > 1500 && lastFrameMs > 0) {
			yaw += Math.min(100, now - lastFrameMs) * 0.03f; // a slow turntable (30 degrees a second)
		}
		lastFrameMs = now;
		float ticks = now / 50f;
		boolean showing = showingJob();
		float flourish = flourishT(now);
		StarkFabricatorBlockEntity.View v = view();
		int busy = showing ? v.piece() : 0;
		Item last = menu.machine() == null ? null : menu.machine().doneItem();

		g.flush();
		g.enableScissor(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1);
		PoseStack ps = g.pose();
		ps.pushPose();
		ps.translate(x0 + w / 2f, y0 + h - 7, 100);
		ps.scale(1.6f, -1.6f, 1.6f);
		ps.mulPose(Axis.XP.rotationDegrees(-12f));
		ps.mulPose(Axis.YP.rotationDegrees(yaw));
		VertexConsumer vc = g.bufferSource().getBuffer(WorkbenchHoloRenderType.HOLO);
		WorkbenchHolo.ring(vc, ps.last().pose(), now / (busy > 0 ? 400f : 1200f), 15f, 19f, 0.9f);
		g.flush();
		ps.popPose();

		if (com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(browseSuit)) {
			renderHulkbuster(g, x0, y0, w, h, busy, partialTick);
		} else {
			renderPiecesOnStand(g, x0, y0, w, h, busy, last, flourish, ticks, partialTick);
		}
		g.disableScissor();
		if (in(r, mx, my, x, y) && !dragging) {
			words(g, Component.translatable(T + "drag").getString(), x0 + 3, y0 + 5, w - 6, 0.6f, IronManGui.TEXT_MUTED, -1);
		}
	}

	/** Where each piece of the Hulkbuster I starts, from its feet up (boots, legs, chest, helmet), as a part of its height. */
	private static final float[] HB_FROM = { 0.84f, 0.45f, 0.14f, 0f };
	private static final float[] HB_TO = { 1.1f, 0.84f, 0.45f, 0.14f };

	/**
	 * The Hulkbuster I has no armour model, only its own big body ({@code HulkbusterDisplay}): all of it as a dark blueprint,
	 * and over that the chosen, built or half-built pieces in full colour, each in its own band, filling from its bottom up.
	 */
	private void renderHulkbuster(GuiGraphics g, int x0, int y0, int w, int h, int busy, float partialTick) {
		int top = y0 + 3;
		int bottom = y0 + h - 5;
		float tall = (bottom - top) * 0.9f;
		float feet = (top + bottom) / 2f + tall / 2f;
		g.flush();
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(0.16f, 0.36f, 0.46f, 1f);
		com.projecthero.mod.client.ironman.HulkbusterDisplay.preview(g, x0 + 1, top, x0 + w - 1, bottom, yaw);
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, net.minecraft.client.Minecraft.ON_OSX);
		for (int p = 1; p <= 4; p++) {
			float f = filled(p, partialTick);
			if (f <= 0f) {
				continue;
			}
			int from = Math.round(feet - tall * HB_FROM[p - 1]) + (p == 4 ? 6 : 0);
			int to = Math.round(feet - tall * (HB_FROM[p - 1] + (HB_TO[p - 1] - HB_FROM[p - 1]) * f));
			if (to >= from) {
				continue;
			}
			g.enableScissor(x0 + 1, to, x0 + w - 1, from);
			com.projecthero.mod.client.ironman.HulkbusterDisplay.preview(g, x0 + 1, top, x0 + w - 1, bottom, yaw);
			g.disableScissor();
			if (p == busy) {
				g.fill(x0 + 8, to, x0 + w - 8, to + 1, 0xC05CE6FF); // the edge it is being built at
			}
		}
		g.flush();
	}

	private void renderPiecesOnStand(GuiGraphics g, int x0, int y0, int w, int h, int busy, Item last, float flourish, float ticks, float partialTick) {
		PoseStack ps = g.pose();
		float size = 35f;
		ps.pushPose();
		ps.translate(x0 + w / 2f, y0 + h / 2f - 1, 150);
		ps.scale(size, size, -size);
		ps.mulPose(Axis.ZP.rotationDegrees(180f));
		ps.mulPose(Axis.XP.rotationDegrees(-8f));
		ps.mulPose(Axis.YP.rotationDegrees(yaw));
		ps.translate(0, -1.02, 0);
		for (int p = 1; p <= 4; p++) {
			Item item = armour(browseSuit, p);
			if (item == null) {
				continue;
			}
			float f = filled(p, partialTick);
			com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
			WorkbenchBuildFx.drawPiece(ps, g.bufferSource(), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, item, p, Math.max(0f, f), f < 0f, partialTick);
			g.flush();
			VertexConsumer hv = g.bufferSource().getBuffer(WorkbenchHoloRenderType.HOLO);
			if (p == busy || busy > 0 && oneJob(browseSuit)) {
				WorkbenchBuildFx.cage(hv, ps.last().pose(), p, Math.max(0.2f, Math.min(0.7f, f)), ticks, 0.8f);
				WorkbenchBuildFx.flare(hv, ps.last().pose(), p, f, ticks, 1f);
			} else if (busy == 0 && browsePiece == p) {
				WorkbenchBuildFx.cage(hv, ps.last().pose(), p, 0.5f, ticks, 0.3f);
			}
			if (flourish >= 0f && item == last) {
				WorkbenchBuildFx.flourish(hv, ps.last().pose(), p, flourish, 1f);
			}
			g.flush();
		}
		com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
		ps.popPose();
	}

	/** Is a finished piece of the browsed suit still lying in the output slots? */
	private boolean finishedWaiting() {
		for (int slot : StarkFabricatorBlockEntity.OUTPUTS) {
			if (machine().getItem(slot).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && a.suitId().equals(browseSuit)) {
				return true;
			}
			if (oneJob(browseSuit) && machine().getItem(slot).is(IronManItems.ENDO_SYM_SUIT)) {
				return true;
			}
		}
		return false;
	}

	/** A line at three quarters size, above the item icons. */
	private void small(GuiGraphics g, String line, float x, float y, int colour) {
		g.pose().pushPose();
		g.pose().translate(x, y, 340);
		g.pose().scale(SMALL, SMALL, 1f);
		g.drawString(font, line, 0, 0, colour, false);
		g.pose().popPose();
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
		return v.building() ? Component.translatable("screen.projecthero.stark_workbench.building", v.piece() > 0 ? jobPieceName(v) : name)
				: Component.translatable("screen.projecthero.stark_workbench.making", name, v.step(), v.steps());
	}

	// ------------------------------------------------------------------ the raw materials

	private int firstNeed() {
		return needBar.offset() / IronManUiLayout.FAB_NEED_ROW_H * 2;
	}

	/** The index in {@link #needs} of the cell under the mouse, or -1. */
	private int needAt(double mx, double my) {
		for (int i = 0; i < 2 * IronManUiLayout.FAB_NEED_ROWS; i++) {
			if (IronManUiLayout.fabNeedRow(i).contains(mx - leftPos, my - topPos)) {
				return i + firstNeed() < needs.size() ? i + firstNeed() : -1;
			}
		}
		return -1;
	}

	private void renderNeeds(GuiGraphics g, int x, int y, int mx, int my) {
		Rect b = IronManUiLayout.fabBox();
		box(g, x, y, b, SECTION, EDGE);
		int top = y + IronManUiLayout.FAB_NEED_TOP;
		int bottom = top + IronManUiLayout.FAB_NEED_ROWS * IronManUiLayout.FAB_NEED_ROW_H - 1;
		if (needs.isEmpty()) {
			List<FormattedCharSequence> lines = font.split(Component.translatable(T + "all_in"), b.w() - 16);
			int ty = (top + bottom) / 2 - lines.size() * 5;
			for (FormattedCharSequence line : lines) {
				g.drawString(font, line, x + b.x() + (b.w() - font.width(line)) / 2, ty, IronManGui.GREEN, false);
				ty += 10;
			}
			return;
		}
		int right = x + b.right() - 5;
		needBar.layout(x + b.x(), top, right, bottom, right - 1);
		needBar.content((needs.size() + 1) / 2 * IronManUiLayout.FAB_NEED_ROW_H - 1);
		for (int i = 0; i < 2 * IronManUiLayout.FAB_NEED_ROWS && i + firstNeed() < needs.size(); i++) {
			Need n = needs.get(i + firstNeed());
			Rect r = IronManUiLayout.fabNeedRow(i);
			int cx = x + r.x();
			int cy = y + r.y();
			boolean ok = n.ok();
			boolean hot = in(r, mx, my, x, y);
			g.fill(cx, cy, cx + r.w(), cy + r.h(), ok || done ? 0x8010303A : 0x80501414); // just built: what another one would take, not an alarm
			if (hot) {
				g.renderOutline(cx, cy, r.w(), r.h(), ok || done ? IronManGui.CYAN_DIM : MISSING);
			}
			icon(g, n.icon(), cx + 1, cy, 12);
			String count = Math.min(n.have(), 999) + "/" + n.need();
			int cw = Math.round(font.width(count) * SMALL);
			small(g, count, cx + r.w() - 2 - cw, cy + 3, ok ? IronManGui.GREEN : done ? IronManGui.TEXT_DIM : MISSING);
			needName(g, n.icon().getItem() instanceof BlueprintItem ? Component.translatable("screen.projecthero.stark_fabricator.blueprint")
					: shortName(n.icon().getItem()), cx + 15, cy, r.w() - 15 - cw - 4);
			if (hot) {
				pendingTip = needTip(n);
			}
		}
		needBar.renderGlass(g, IronManGui.CYAN_DIM, mx, my);
	}

	/** Name; how many are where; which parts it is for; where to get it. */
	private List<Component> needTip(Need n) {
		if (n.icon().getItem() instanceof BlueprintItem) {
			return List.of(n.icon().getHoverName(), Component.translatable(T + "why.blueprint").withStyle(ChatFormatting.RED));
		}
		Item item = n.icon().getItem();
		List<Component> tip = new ArrayList<>();
		tip.add(n.icon().getHoverName());
		tip.add(Component.translatable(T + "need_tip", n.need(), n.inMachine(), n.inPack()).withStyle(n.ok() ? ChatFormatting.GREEN : ChatFormatting.RED));
		List<Item> users = new ArrayList<>();
		plan.steps().stream().filter(s -> s.recipe().inputs().stream().anyMatch(in -> in.item() == item)).forEach(s -> users.add(s.item()));
		targets.stream().filter(t -> t.inputs().stream().anyMatch(in -> in.item() == item)).forEach(t -> users.add(t.result().getItem()));
		if (!users.isEmpty()) {
			tip.add(Component.translatable(T + "for", names(users)).withStyle(ChatFormatting.GRAY));
		}
		String get = T + "get." + path(item);
		if (net.minecraft.client.resources.language.I18n.exists(get)) {
			tip.add(Component.translatable(get).withStyle(ChatFormatting.DARK_AQUA));
		}
		return tip;
	}

	/** A material's name in {@code w} px: small on one line, or smaller on two when it is a long one. */
	private void needName(GuiGraphics g, Component name, int x, int y, int w) {
		if (font.width(name) * IronManUiLayout.FAB_LEAST <= w) {
			words(g, name.getString(), x, y + 6, w, SMALL, IronManGui.TEXT, -1);
			return;
		}
		List<FormattedCharSequence> lines = font.split(name, (int) (w / 0.6f));
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			g.pose().pushPose();
			g.pose().translate(x, y + 1 + i * 5.5f, 340);
			g.pose().scale(0.6f, 0.6f, 1f);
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
	/** What the main button says. */
	private Component label = Component.empty();
	/** Is finished armour of this suit waiting in the gold slots? */
	private boolean done;
	/** The recipe the button would run (PIECE / GRID). */
	private FabricationRecipe actRecipe;

	private net.minecraft.world.Container machine() {
		return menu.slots.get(0).container;
	}

	private int techLevel() {
		TonyStarkState s = stark();
		return StarkWorkbench.techLevel(s);
	}

	/**
	 * The client copy of the server's rule ({@link StarkWorkbench#decide} plus the loading step): Cancel while a job runs; a
	 * part laid out by hand in the tray; else the browsed piece when machine + inventory hold every material for it (for a
	 * whole suit: for its first piece) and the output has room; else greyed with the reason.
	 */
	private void computeAction() {
		actRecipe = null;
		why = null;
		done = false;
		label = Component.translatable(T + "fabricate");
		if (menu.running()) {
			act = Act.CANCEL;
			label = Component.translatable(T + "cancel");
			return;
		}
		FabricationRecipe hand = StarkWorkbench.handPart(machine(), techLevel());
		if (hand != null && StarkWorkbench.canOutput(machine(), hand)) {
			act = Act.GRID;
			actRecipe = hand;
			return;
		}
		act = Act.NONE;
		done = finishedWaiting();
		if (browseSuit == null || targets.isEmpty()) {
			why = Component.translatable(T + "why.nothing");
			label = Component.translatable(T + "main.nothing");
		} else if (StarkWorkbench.status(stark(), browseSuit) == StarkWorkbench.Status.LOCKED) {
			why = Component.translatable(T + "locked_hint", Component.literal(suitLabel(IronManItems.prerequisiteSuit(browseSuit))));
			label = Component.translatable(T + "main.locked");
		} else if (!hasBlueprint()) {
			why = Component.translatable(T + "why.blueprint");
			label = Component.translatable(done ? T + "main.done" : T + "main.blueprint");
		} else if (!firstPieceReady) {
			why = Component.translatable(T + "why.missing");
			Need first = needs.stream().filter(n -> !n.ok() && firstMissing.containsKey(n.icon().getItem())).findFirst().orElse(null);
			if (done) {
				label = Component.translatable(T + "main.done");
			} else if (first != null) {
				label = Component.translatable(T + "main.need", firstMissing.get(first.icon().getItem()), shortName(first.icon().getItem()));
			}
		} else if (!StarkWorkbench.canOutput(machine(), targets.get(0))) {
			why = Component.translatable(T + "why.output");
			label = Component.translatable(T + "main.output");
		} else {
			act = Act.PIECE;
			actRecipe = targets.get(0);
		}
	}

	private void renderButtons(GuiGraphics g, int x, int y, int mx, int my) {
		Rect b = IronManUiLayout.fabBuild();
		boolean active = act != Act.NONE;
		boolean cancel = act == Act.CANCEL;
		boolean good = !active && done && why != null;
		boolean hot = active && in(b, mx, my, x, y);
		int colour = hot ? 0xFFFFFFFF : cancel ? IronManGui.ORANGE : active ? IronManGui.CYAN : good ? IronManGui.GREEN : MISSING;
		box(g, x, y, b, cancel ? hot ? 0xFF5A2020 : 0xFF401818 : active ? hot ? 0xFF204A5E : 0xFF143444 : good ? 0xFF0D2A22 : 0xFF1A1518,
				active ? colour : good ? 0xFF2F7A58 : 0xFF6A4040);
		if (active && !cancel && !hot) { // a slow pulse on a ready button, so it reads as "press me"
			float pulse = 0.5f + 0.5f * (float) Math.sin(Util.getMillis() / 260.0);
			g.renderOutline(x + b.x() + 1, y + b.y() + 1, b.w() - 2, b.h() - 2, IronManGui.alpha(IronManGui.CYAN, 0.15f + 0.35f * pulse));
		}
		words(g, label.getString(), x + b.x() + 3, y + b.y() + b.h() / 2f, b.w() - 6, 1f, colour, 0);
		Rect fr = IronManUiLayout.fabFill();
		boolean canFill = canFill();
		boolean fillHot = canFill && in(fr, mx, my, x, y);
		box(g, x, y, fr, !canFill ? 0xFF101318 : fillHot ? 0xFF204A5E : 0xFF143444, !canFill ? 0xFF262C36 : fillHot ? 0xFFFFFFFF : IronManGui.CYAN);
		words(g, Component.translatable(T + "fill").getString(), x + fr.x() + 3, y + fr.y() + fr.h() / 2f, fr.w() - 6, 1f,
				!canFill ? IronManGui.TEXT_MUTED : fillHot ? 0xFFFFFFFF : IronManGui.CYAN, 0);
		if (in(fr, mx, my, x, y)) {
			pendingTip = List.of(Component.translatable(T + "fill_tip"));
		}
		if (in(b, mx, my, x, y)) {
			pendingTip = switch (act) {
				case CANCEL -> List.of(Component.translatable(T + "cancel_tip"));
				case PIECE -> List.of(Component.translatable(T + "fabricate_tip", pieceName(browsePiece), suitName(browseSuit), SuitBuildTimes.text(choiceTicks)));
				case GRID -> List.of(Component.translatable(T + "fabricate_grid_tip", actRecipe.result().getHoverName(), SuitBuildTimes.text(actRecipe.timeTicks())));
				default -> whyTip();
			};
		}
	}

	/** The reason in full; when materials are missing, all of them. */
	private List<Component> whyTip() {
		List<Component> tip = new ArrayList<>();
		tip.add(done ? Component.translatable(T + "finished") : why);
		if (!firstPieceReady && StarkWorkbench.status(stark(), browseSuit) != StarkWorkbench.Status.LOCKED) {
			firstMissing.forEach((item, n) -> tip.add(Component.translatable(T + "main.need", n, new ItemStack(item).getHoverName()).withStyle(ChatFormatting.RED)));
		}
		return tip;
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

	// ------------------------------------------------------------------ the machine's slots and the inventory

	private void renderMachine(GuiGraphics g, int x, int y, int mx, int my) {
		long now = Util.getMillis();
		for (int i = 0; i < menu.slots.size(); i++) {
			var sl = menu.slots.get(i);
			if (!sl.isActive()) {
				continue;
			}
			IronManGui.well(g, x + sl.x - 1, y + sl.y - 1, 18, 18);
			boolean out = isOutput(i);
			int edge = out ? IronManGui.alpha(IronManGui.GOLD, sl.hasItem() ? 0.6f + 0.4f * (float) Math.sin(now / 200.0) : 0.55f)
					: i < StarkFabricatorMenu.MACHINE_SLOTS ? LINE : EDGE;
			g.renderOutline(x + sl.x - 1, y + sl.y - 1, 18, 18, edge);
		}
		words(g, Component.translatable("container.inventory").getString(), x + IronManUiLayout.FAB_INV_X - 1, y + IronManUiLayout.FAB_PAGE_Y + 5, 100, SMALL,
				IronManGui.TEXT_DIM, -1);
		// the tray, or the parts that were left over (their icons show without opening it)
		List<ItemStack> over = new ArrayList<>();
		for (int slot : StarkFabricatorBlockEntity.SHELF) {
			if (!machine().getItem(slot).isEmpty()) {
				over.add(machine().getItem(slot));
			}
		}
		for (int i = 0; i < 2; i++) {
			Rect r = IronManUiLayout.fabPage(i);
			boolean sel = menu.shelfShown() == (i == 1);
			boolean hot = in(r, mx, my, x, y);
			box(g, x, y, r, sel ? 0xFF123040 : hot ? 0xFF102230 : 0xFF080E14, sel ? IronManGui.CYAN : EDGE);
			String s = Component.translatable(T + (i == 0 ? "page.materials" : "page.parts")).getString();
			words(g, s, x + r.x() + 3, y + r.y() + 5, i == 0 ? r.w() - 6 : 38, SMALL, sel ? IronManGui.CYAN : IronManGui.TEXT_DIM, i == 0 ? 0 : -1);
			if (hot) {
				pendingTip = List.of(Component.translatable(T + "page_tip." + (i == 0 ? "materials" : "parts")));
			}
		}
		Rect r = IronManUiLayout.fabPage(1);
		if (over.isEmpty()) {
			words(g, Component.translatable(T + "page.none").getString(), x + r.x() + 42, y + r.y() + 5, r.w() - 46, SMALL, IronManGui.TEXT_MUTED, 0);
		}
		for (int i = 0; i < Math.min(over.size(), over.size() > 4 ? 3 : 4); i++) {
			icon(g, over.get(i), x + r.x() + 42 + i * 12, y + r.y() + 0.5f, 9);
		}
		if (over.size() > 4) {
			words(g, "+" + (over.size() - 3), x + r.x() + 78, y + r.y() + 5, 13, SMALL, IronManGui.TEXT_DIM, 0);
		}
		// blueprint -> finished pieces
		int ax = x + IronManUiLayout.FAB_MACHINE_X + 21;
		int ay = y + IronManUiLayout.FAB_OUT_Y + 6;
		VanillaBars.bar(g, ax, ay, 18, menu.jobFraction(), IronManGui.CYAN);
		g.blitSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("container/villager/trade_arrow"), ax + 20, ay - 2, 10, 9);
		if (menu.blueprintStack().isEmpty()) { // the empty blueprint slot's ghost
			var sl = menu.slots.get(StarkFabricatorMenu.BLUEPRINT);
			g.renderFakeItem(new ItemStack(IronManItems.BLANK_BLUEPRINT), x + sl.x, y + sl.y);
			g.pose().pushPose();
			g.pose().translate(0, 0, 300);
			g.fill(x + sl.x, y + sl.y, x + sl.x + 16, y + sl.y + 16, 0xC0070C12);
			g.pose().popPose();
		}
	}

	private static boolean isOutput(int menuSlot) {
		return menuSlot == StarkFabricatorMenu.OUTPUT || menuSlot >= 23 && menuSlot < 26;
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		// everything is drawn in renderBg (panel-relative); no vanilla title / "Inventory" labels
	}

	// ------------------------------------------------------------------ the open suit picker

	private void renderPicker(GuiGraphics g, int mx, int my) {
		int x = leftPos;
		int y = topPos;
		g.pose().pushPose();
		g.pose().translate(0, 0, 400);
		Rect m = IronManUiLayout.fabMenu();
		IronManGui.panel(g, x + m.x(), y + m.y(), m.w(), m.h(), 0xFF0B1018, IronManGui.CYAN_DIM, IronManGui.CYAN);
		for (int i = 0; i < StarkWorkbench.ERA_COUNT; i++) {
			Rect r = IronManUiLayout.fabEraTab(i);
			boolean live = i < StarkWorkbench.liveEras();
			boolean sel = era == i + 1;
			boolean hot = in(r, mx, my, x, y);
			box(g, x, y, r, sel ? 0xFF123040 : live && hot ? 0xFF102230 : 0xFF080E14, sel ? IronManGui.CYAN : live ? LINE : 0xFF1A222C);
			words(g, Component.translatable(T + "era", ERA_NUM[i]).getString(), x + r.x() + 3, y + r.y() + 7, r.w() - 6 - (live ? 0 : 7), 1f,
					sel ? IronManGui.CYAN : live ? IronManGui.TEXT : IronManGui.TEXT_MUTED, 0);
			if (!live) {
				lockIcon(g, x + r.right() - 8, y + r.y() + 3, IronManGui.TEXT_MUTED);
			}
			if (hot) {
				pendingTip = List.of(Component.translatable(T + "era", ERA_NUM[i]),
						Component.translatable(T + (live ? "era_live." + (i + 1) : "coming_soon")).withStyle(ChatFormatting.GRAY));
			}
		}
		List<String> list = StarkWorkbench.eraSuits(era);
		listScroll = Math.max(0, Math.min(listScroll, list.size() - IronManUiLayout.FAB_MENU_ROWS));
		String shown = browseSuit;
		for (int i = 0; i < IronManUiLayout.FAB_MENU_ROWS && i + listScroll < list.size(); i++) {
			String id = list.get(i + listScroll);
			Rect r = IronManUiLayout.fabListRow(i);
			boolean sel = id.equals(browseSuit);
			boolean hot = in(r, mx, my, x, y);
			StarkWorkbench.Status st = StarkWorkbench.status(stark(), id);
			g.fill(x + r.x(), y + r.y(), x + r.right(), y + r.bottom(), sel ? 0xFF123446 : hot ? 0xFF102434 : 0xFF0A131C);
			if (sel) {
				g.fill(x + r.x(), y + r.y(), x + r.x() + 2, y + r.bottom(), IronManGui.CYAN);
			}
			statusIcon(g, x + r.x() + 4, y + r.y() + 4, st);
			words(g, suitLabel(id), x + r.x() + 14, y + r.y() + r.h() / 2f, r.w() - 16, 0.9f, st == StarkWorkbench.Status.LOCKED ? IronManGui.TEXT_MUTED
					: sel || hot ? 0xFFFFFFFF : IronManGui.TEXT, -1);
			shown = hot ? id : shown;
		}
		// the suit under the mouse (else the chosen one): its bars and whether it can be built
		IronManSuit suit = IronManSuits.byId(shown);
		int sx = x + m.x() + IronManUiLayout.FAB_MENU_LIST_W + 10;
		int sw = m.w() - IronManUiLayout.FAB_MENU_LIST_W - 15;
		int sy = y + m.y() + 20;
		if (suit != null) {
			float[] bars = StarkWorkbench.statBars(suit);
			float[] raw = StarkWorkbench.rawStats(suit);
			for (int i = 0; i < 4; i++) {
				words(g, Component.translatable(T + "stat." + STAT_KEYS[i]).getString(), sx, sy + 4 + i * 12, IronManUiLayout.FAB_STAT_LABEL_W - 2, SMALL, IronManGui.TEXT_DIM, -1);
				VanillaBars.bar(g, sx + IronManUiLayout.FAB_STAT_LABEL_W - 8, sy + 2 + i * 12, sw - IronManUiLayout.FAB_STAT_LABEL_W + 8, bars[i], STAT_COLORS[i]);
				if (my >= sy + i * 12 && my < sy + 10 + i * 12 && mx >= sx && mx < sx + sw) {
					pendingTip = List.of(Component.translatable(T + "stat." + STAT_KEYS[i]), (i == 3 && !suit.manualFlight() ? Component.translatable(T + "no_flight")
							: Component.literal(String.format(Locale.ROOT, i == 3 ? "%.0f b/s" : "%.0f", raw[i]))).withStyle(ChatFormatting.GRAY));
				}
			}
			int ty = sy + 52;
			for (FormattedCharSequence line : font.split(statusLine(shown), (int) (sw / SMALL))) {
				g.pose().pushPose();
				g.pose().translate(sx, ty, 0);
				g.pose().scale(SMALL, SMALL, 1f);
				g.drawString(font, line, 0, 0, 0xFFFFFFFF, false);
				g.pose().popPose();
				ty += 8;
			}
		}
		g.pose().popPose();
	}

	// ------------------------------------------------------------------ render + tooltips + modal

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		pendingTip = null;
		boolean covered = showInfo || pickOpen && !in(IronManUiLayout.fabPick(), mouseX, mouseY, leftPos, topPos);
		super.render(g, covered ? -1000 : mouseX, covered ? -1000 : mouseY, partialTick);
		if (showInfo) {
			renderInfoOverlay(g);
			return;
		}
		if (pickOpen) {
			renderPicker(g, mouseX, mouseY);
			if (pendingTip != null) {
				g.pose().pushPose();
				g.pose().translate(0, 0, 400);
				renderWrapped(g, pendingTip, mouseX, mouseY);
				g.pose().popPose();
			}
			return;
		}
		if (pendingTip != null) {
			renderWrapped(g, pendingTip, mouseX, mouseY);
			return;
		}
		if (hoveredSlot != null && !hoveredSlot.hasItem()) {
			if (hoveredSlot.index == StarkFabricatorMenu.BLUEPRINT) {
				renderWrapped(g, List.of(Component.translatable("screen.projecthero.stark_fabricator.blueprint"),
						Component.translatable(T + "blueprint_tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
				return;
			}
			if (isOutput(hoveredSlot.index)) {
				renderWrapped(g, List.of(Component.translatable("screen.projecthero.stark_fabricator.output")), mouseX, mouseY);
				return;
			}
		}
		this.renderTooltip(g, mouseX, mouseY);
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
			out.add(Component.translatable("screen.projecthero.stark_fabricator.cost", SuitBuildTimes.text(choiceTicks)).withStyle(ChatFormatting.DARK_GRAY));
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
		if (in(IronManUiLayout.fabPick(), mx, my, leftPos, topPos)) {
			step(dy > 0 ? -1 : 1);
			return true;
		}
		if (pickOpen) {
			listScroll -= (int) Math.signum(dy);
			return true;
		}
		if (in(IronManUiLayout.fabLine(), mx, my, leftPos, topPos)) {
			scrollLine(-dy * 3 * IronManUiLayout.FAB_CHIP_STEP);
			return true;
		}
		if (needBar.over(mx, my)) {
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
		int x = leftPos;
		int y = topPos;
		if (button == 0) {
			for (int dir = -1; dir <= 1; dir += 2) {
				if (in(IronManUiLayout.fabPickArrow(dir), mx, my, x, y)) {
					step(dir);
					click();
					return true;
				}
			}
			if (in(IronManUiLayout.fabPick(), mx, my, x, y)) {
				pickOpen = !pickOpen;
				era = eraOf(browseSuit);
				listScroll = 0;
				click();
				return true;
			}
		}
		if (pickOpen) {
			if (!in(IronManUiLayout.fabMenu(), mx, my, x, y)) {
				pickOpen = false;
				return true;
			}
			for (int i = 0; i < StarkWorkbench.liveEras(); i++) {
				if (in(IronManUiLayout.fabEraTab(i), mx, my, x, y)) {
					era = i + 1;
					listScroll = 0;
					click();
				}
			}
			List<String> list = StarkWorkbench.eraSuits(era);
			for (int i = 0; i < IronManUiLayout.FAB_MENU_ROWS && i + listScroll < list.size(); i++) {
				if (in(IronManUiLayout.fabListRow(i), mx, my, x, y)) {
					browse(list.get(i + listScroll));
					pickOpen = false;
					click();
					return true;
				}
			}
			return true;
		}
		if (needBar.mouseClicked(mx, my, button)) {
			return true;
		}
		if (button == 0) {
			for (int i = 0; i < 2; i++) {
				if (in(IronManUiLayout.fabPage(i), mx, my, x, y)) {
					menu.showShelf(i == 1);
					click();
					return true;
				}
			}
			for (int i = 0; i < 5; i++) {
				if ((i == 4 || !oneJob(browseSuit)) && in(IronManUiLayout.fabTab(i), mx, my, x, y)) {
					browsePiece = i + 1;
					click();
					return true;
				}
			}
			if (in(IronManUiLayout.fabMore(), mx, my, x, y)) {
				showInfo = true;
				infoBar.jump(0);
				click();
				return true;
			}
			if (in(IronManUiLayout.fabFill(), mx, my, x, y)) {
				if (canFill() && IronManItems.MARK_ORDER.contains(browseSuit)) {
					press(StarkWorkbench.fillButtonId(IronManItems.MARK_ORDER.indexOf(browseSuit), browsePiece));
				}
				return true;
			}
			if (in(IronManUiLayout.fabBuild(), mx, my, x, y)) {
				workedOutAt = 0;
				workOut();
				computeAction();
				int suit = IronManItems.MARK_ORDER.indexOf(browseSuit);
				press(switch (act) {
					case CANCEL -> StarkWorkbench.CANCEL_BUTTON;
					case PIECE -> suit < 0 ? -1 : StarkWorkbench.buildButtonId(suit, browsePiece);
					case GRID -> StarkWorkbench.FABRICATE_BUTTON;
					default -> -1;
				});
				return true;
			}
			if (in(IronManUiLayout.fabLine(), mx, my, x, y) && chipAt(mx, my) == null) {
				double at = mx - x;
				if (at < IronManUiLayout.FAB_LINE_X || at >= IronManUiLayout.FAB_LINE_X + IronManUiLayout.FAB_LINE_W) {
					scrollLine((at < IronManUiLayout.FAB_LINE_X ? -6 : 6) * IronManUiLayout.FAB_CHIP_STEP);
				}
				return true;
			}
			if (in(IronManUiLayout.fabHolo(), mx, my, x, y)) {
				dragging = true;
				return true;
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
		if (infoBar.mouseDragged(mx, my, button) || needBar.mouseDragged(mx, my, button)) {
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
		if (infoBar.mouseReleased(button) | needBar.mouseReleased(button)) {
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
		if ((showInfo || pickOpen) && key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
			showInfo = false;
			pickOpen = false;
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}
}
