package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.BlueprintItem;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user): the Stark Workbench's rules shared by the screen (client), the block entity and the menu (server):
 * which suits each era tab lists (read from the progression {@link IronManItems#MARK_ORDER} -- never hardcoded), the
 * owned / buildable / locked state of a suit and its four pieces (from the synced {@link TonyStarkState}, so the client
 * screen and the server agree), the normalised stat bars, and the Fabricate button (v0.17.2; was Build): load the selected
 * piece's blueprint and materials from the player's inventory into the machine, then start the job
 * ({@link StarkFabricatorBlockEntity#tryStart}), which then goes on by itself, near or away. {@link #decide} is the
 * one rule for "why can Fabricate not run", shared by the greyed button (client) and the server.
 */
public final class StarkWorkbench {
	/** The four era tabs; Era I (the Gantry Age) and Era II (the portable suits + the Hulkbuster) are live in v0.16.7. */
	public static final int ERA_COUNT = 4;
	public static final int LIVE_ERAS = 4; // v0.18.11: + Era III (the Sentry Age), see liveEras()

	/** The era tabs that open on this install (Era III is held back from public ones, {@code ReleaseGate.SENTRY_AGE}). */
	public static int liveEras() {
		return com.projecthero.mod.ironman.suit.EraThree.hidden() ? LIVE_ERAS - 2 : LIVE_ERAS; // (Era IV needs Era III's last suit)
	}


	/**
	 * Menu button ids: {@code BUILD_BASE + suitIndex * 10 + piece} = Fabricate that piece (1..4, or {@link #WHOLE_SUIT}) of
	 * {@code MARK_ORDER[suitIndex]} (load its blueprint + components from the inventory, then start).
	 */
	public static final int BUILD_BASE = 1000;
	/** v0.17.2: Fabricate whatever the slots make as they are (a component by hand, or the loaded piece). */
	public static final int FABRICATE_BUTTON = 900;
	/** v0.17.2: Cancel the running job (v0.18.11: made parts stay, the materials of the one in progress go back). */
	public static final int CANCEL_BUTTON = 901;
	/** v0.18.11: {@code FILL_BASE + suitIndex * 10 + piece} = put what that piece needs from the inventory into the machine. */
	public static final int FILL_BASE = 2000;
	/** v0.18.11: the fifth choice beside the four pieces: all of them, one after another. */
	public static final int WHOLE_SUIT = 5;

	private static final String[] PIECES = { "helmet", "chestplate", "leggings", "boots" };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
			ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	public enum Status { OWNED, BUILDABLE, LOCKED }

	private StarkWorkbench() {
	}

	/** v0.18.11: what the Extremis Serum asks for: above every suit's own tech level, reached by building the whole Mk XV. */
	public static final int EXTREMIS_TECH = 6;
	/** What growing a lost Mk XVIII again asks for: having built one. */
	public static final int ENDO_SYM_TECH = 7;

	public static int techLevel(TonyStarkState s) {
		return s == null ? 0 : owned(s, com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT) ? Math.max(ENDO_SYM_TECH, s.techLevel) : owned(s, com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER) ? Math.max(EXTREMIS_TECH, s.techLevel) : s.techLevel;
	}

	public static int buildButtonId(int suitIndex, int piece) {
		return BUILD_BASE + suitIndex * 10 + piece;
	}

	public static int fillButtonId(int suitIndex, int piece) {
		return FILL_BASE + suitIndex * 10 + piece;
	}

	/**
	 * The suits an era tab lists, in progression order (era 1 = the Era I suits of {@link IronManItems#MARK_ORDER}, era 2 =
	 * the Era II ones: Mk VI Suitcase .. Hulkbuster I).
	 */
	public static List<String> eraSuits(int era) {
		List<String> out = new ArrayList<>();
		for (String id : IronManItems.visibleMarks()) {
			boolean inEra = switch (era) {
				case 1 -> IronManEraOne.isEraOne(id);
				case 2 -> IronManEraOne.isEraTwo(id);
				case 3 -> com.projecthero.mod.ironman.suit.EraThree.is(id); // v0.18.11
				case 4 -> com.projecthero.mod.ironman.suit.EraFour.is(id);
				default -> false;
			};
			if (inEra && IronManSuits.byId(id) != null) {
				out.add(id);
			}
		}
		return out;
	}

	public static ArmorItem.Type pieceType(int piece) {
		return piece >= 1 && piece <= 4 ? TYPES[piece - 1] : null;
	}

	public static TonyStarkState state(Player player) {
		return player == null ? null : player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
	}

	/** Has this player built (fabricated / crafted) piece {@code piece} (1..4) of {@code suitId}? */
	public static boolean pieceBuilt(TonyStarkState s, String suitId, int piece) {
		if (s == null || suitId == null || piece < 1 || piece > 4) {
			return false;
		}
		return s.builtSuits.contains(suitId) || s.builtSuits.contains(suitId + "/" + PIECES[piece - 1]);
	}

	/** The whole suit built (same rule as {@link TonyStark#hasFabricatedFullSuit}). */
	public static boolean owned(TonyStarkState s, String suitId) {
		if (s == null || suitId == null) {
			return false;
		}
		if (s.builtSuits.contains(suitId)) {
			return true;
		}
		for (int p = 1; p <= 4; p++) {
			if (!pieceBuilt(s, suitId, p)) {
				return false;
			}
		}
		return true;
	}

	/** Unlocked = its blueprint can be had: the previous suit in the progression is fully built (as the Blank Blueprint). */
	public static boolean unlocked(TonyStarkState s, String suitId) {
		String prereq = IronManItems.prerequisiteSuit(suitId);
		return prereq == null || owned(s, prereq);
	}

	public static Status status(TonyStarkState s, String suitId) {
		return owned(s, suitId) ? Status.OWNED : unlocked(s, suitId) ? Status.BUILDABLE : Status.LOCKED;
	}

	/** The first piece (1..4) not yet built, or 1 if all are. */
	public static int firstUnbuiltPiece(TonyStarkState s, String suitId) {
		for (int p = 1; p <= 4; p++) {
			if (!pieceBuilt(s, suitId, p)) {
				return p;
			}
		}
		return 1;
	}

	/** The Workbench's own recipe for one piece, or null (the Mk I's are crafting-table recipes: {@link PartBook#piece}). */
	public static FabricationRecipe recipe(String suitId, int piece) {
		ArmorItem.Type type = pieceType(piece);
		return suitId == null || type == null ? null : FabricatorRecipes.suitPiece(suitId, piece);
	}

	/** How many of {@code item} the player's main inventory (not the worn armour) holds. */
	public static int countInInventory(Inventory inv, Item item) {
		int n = 0;
		for (ItemStack s : inv.items) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	// ------------------------------------------------------------------ stat bars

	private static final Map<String, float[]> STATS = new HashMap<>();
	private static float[] statMax;

	/** Raw stat values: armour points (sum of the four pieces), max integrity, reactor capacity, flight speed (b/s). */
	public static float[] rawStats(IronManSuit suit) {
		float armour = 0f;
		for (ArmorItem.Type t : TYPES) {
			IronManArmorItem a = suit.armor(t);
			if (a != null) {
				armour += a.getDefense();
			}
		}
		float flight = suit.manualFlight() ? (float) Math.max(suit.flightNormalBps(), suit.flightSprintBps()) : 0f;
		if (suit.manualFlight() && flight <= 0f) {
			flight = 8f;
		}
		return new float[] { armour, suit.maxIntegrity(), suit.energyCapacity(), flight };
	}

	/**
	 * The four bars (Armour, Integrity, Reactor energy, Flight / mobility) in 0..1, normalised by the best suit of all.
	 * A suit with no sustained flight shows a short "jumps / hover" stub rather than an empty bar.
	 */
	public static synchronized float[] statBars(IronManSuit suit) {
		if (suit == null) {
			return new float[4];
		}
		if (statMax == null) {
			statMax = new float[4];
			for (IronManSuit s : IronManSuits.all()) {
				float[] r = rawStats(s);
				for (int i = 0; i < 4; i++) {
					statMax[i] = Math.max(statMax[i], r[i]);
				}
			}
		}
		return STATS.computeIfAbsent(suit.id(), id -> {
			float[] r = rawStats(suit);
			float[] out = new float[4];
			for (int i = 0; i < 4; i++) {
				out[i] = statMax[i] <= 0f ? 0f : Math.min(1f, r[i] / statMax[i]);
			}
			if (out[3] <= 0f) {
				out[3] = 0.12f;
			}
			return out;
		});
	}

	// ------------------------------------------------------------------ the Fabricate button (shared rule)

	/** Room in the output slots for one run of {@code recipe}? */
	public static boolean canOutput(Container c, FabricationRecipe recipe) {
		int[] outputs = c.getContainerSize() >= StarkFabricatorBlockEntity.SIZE ? StarkFabricatorBlockEntity.OUTPUTS
				: new int[] { StarkFabricatorBlockEntity.OUTPUT_SLOT };
		for (int slot : outputs) {
			ItemStack out = c.getItem(slot);
			if (out.isEmpty() || (out.is(recipe.result().getItem())
					&& out.getCount() + recipe.result().getCount() <= out.getMaxStackSize())) {
				return true;
			}
		}
		return false;
	}

	/** How many of {@code item} the machine {@code c} holds: its tray and its shelf. */
	public static int stock(Container c, Item item) {
		int n = 0;
		for (int slot : StarkFabricatorBlockEntity.tray(c)) {
			n += c.getItem(slot).is(item) ? c.getItem(slot).getCount() : 0;
		}
		if (c.getContainerSize() >= StarkFabricatorBlockEntity.SIZE) {
			for (int slot : StarkFabricatorBlockEntity.SHELF) {
				n += c.getItem(slot).is(item) ? c.getItem(slot).getCount() : 0;
			}
		}
		return n;
	}

	/**
	 * The part somebody laid out by hand: its ingredients are all in the tray and <em>nothing else is</em>. (v0.18.11: a tray
	 * of raw materials for a suit happens to hold the ingredients of half the parts; that is not what is being asked for.)
	 */
	public static FabricationRecipe handPart(Container c, int techLevel) {
		Set<Item> kinds = new HashSet<>();
		for (int slot : StarkFabricatorBlockEntity.tray(c)) {
			if (!c.getItem(slot).isEmpty()) {
				kinds.add(c.getItem(slot).getItem());
			}
		}
		if (kinds.isEmpty()) {
			return null;
		}
		for (FabricationRecipe r : FabricatorRecipes.all()) {
			if (!FabricatorRecipes.makesSuit(r) && r.requiredTechLevel() <= techLevel && r.inputs().size() == kinds.size()
					&& r.inputs().stream().allMatch(in -> kinds.contains(in.item())) && r.matches(c)) {
				return r;
			}
		}
		return null;
	}

	/** What Fabricate does with the machine as it is: {@code target} first ({@code part}: a part, not armour), or {@code why} not. */
	public record Decision(FabricationRecipe target, boolean part, String why) {
	}

	/**
	 * The one rule behind Fabricate, for the screen and the server: a part laid out by hand, else the selected piece of the
	 * suit whose blueprint is in the slot, when every raw material for it is there (a whole suit starts with the materials of
	 * its first piece; the rest may follow while it works). {@code why} is a {@code screen.projecthero.stark_workbench.why.*}
	 * suffix: {@code nothing}, {@code missing} or {@code output}.
	 */
	public static Decision decide(PartBook book, Container c, int techLevel, int piece, boolean pieceOnly) {
		FabricationRecipe hand = pieceOnly ? null : handPart(c, techLevel);
		String suit = c.getItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT).getItem() instanceof BlueprintItem bp ? bp.suitId() : null;
		List<FabricationRecipe> pieces = book.choice(suit, piece);
		if (hand == null && !pieces.isEmpty()) {
			FabricationRecipe first = pieces.get(0);
			ToIntFunction<Item> stock = item -> stock(c, item);
			if (FabricationPlan.of(book, List.of(first), stock).missing(stock).isEmpty()) {
				return new Decision(first, false, canOutput(c, first) ? null : "output");
			}
		}
		if (hand == null && !pieceOnly) {
			hand = FabricatorRecipes.find(c, techLevel, 0); // a part whose ingredients lie between other things
		}
		if (hand != null) {
			return new Decision(hand, true, canOutput(c, hand) ? null : "output");
		}
		return new Decision(null, false, pieces.isEmpty() ? "nothing" : "missing");
	}

	/** Why Fabricate cannot start right now on this machine (a {@code why.*} suffix; {@code running} = a job is on), or null. */
	public static String blocker(Container c, int techLevel, int piece, boolean running) {
		if (running) {
			return "running";
		}
		return c instanceof StarkFabricatorBlockEntity be && be.getLevel() != null
				? decide(PartBook.of(be.getLevel()), c, techLevel, piece, false).why() : "nothing";
	}

	// ------------------------------------------------------------------ the shopping list (screen + Fill)

	/** Plain (never enchanted, damaged or named) ones of {@code item} in the main inventory: only those are taken as parts. */
	public static int plainInInventory(Inventory inv, Item item) {
		int n = 0;
		for (ItemStack s : inv.items) {
			if (s.is(item) && s.getComponentsPatch().isEmpty()) {
				n += s.getCount();
			}
		}
		return n;
	}

	/** What there is to build with: the machine, what it is just finishing, and (parts only if plain) the player's inventory. */
	public static ToIntFunction<Item> supply(PartBook book, StarkFabricatorBlockEntity be, Inventory inv) {
		Map<Item, Integer> seen = new HashMap<>();
		return item -> seen.computeIfAbsent(item, i -> be.stock(i) + be.pending(i)
				+ (book.isPart(i) ? plainInInventory(inv, i) : countInInventory(inv, i)));
	}

	/** What a choice still has to build: the running job's rest if that is what is chosen, else all of it. */
	public static List<FabricationRecipe> targets(PartBook book, StarkFabricatorBlockEntity be, String suitId, int piece) {
		StarkFabricatorBlockEntity.View v = be.view();
		boolean same = v.running() && v.suit().equals(suitId) && (v.whole() ? piece == WHOLE_SUIT : piece == v.piece());
		return same ? be.remaining(book) : book.choice(suitId, piece);
	}

	/** The plan for a choice with everything the machine and the player have. */
	public static FabricationPlan plan(PartBook book, StarkFabricatorBlockEntity be, Inventory inv, String suitId, int piece) {
		return FabricationPlan.of(book, targets(book, be, suitId, piece), supply(book, be, inv));
	}

	/**
	 * Fill: put what the choice needs from the player's inventory into the machine -- finished parts it can use onto the shelf,
	 * raw materials into the tray, never more than needed. Returns what is still missing (raw material -> count).
	 */
	public static Map<Item, Integer> fill(ServerPlayer player, StarkFabricatorBlockEntity be, String suitId, int piece) {
		PartBook book = PartBook.of(player.level());
		Inventory inv = player.getInventory();
		FabricationPlan plan = plan(book, be, inv, suitId, piece);
		plan.used().forEach((item, n) -> move(inv, be, item, n - be.stock(item) - be.pending(item), true));
		plan.raw().forEach((item, n) -> move(inv, be, item, n - be.stock(item), false));
		be.setChanged();
		player.containerMenu.broadcastChanges();
		Map<Item, Integer> missing = new LinkedHashMap<>();
		plan.raw().forEach((item, n) -> {
			if (be.stock(item) < n) {
				missing.put(item, n - be.stock(item));
			}
		});
		return missing;
	}

	/** Moves up to {@code count} of {@code item} into the machine, plain ones first; a part only if it is plain. */
	private static void move(Inventory inv, StarkFabricatorBlockEntity be, Item item, int count, boolean part) {
		for (int pass = 0; pass < (part ? 1 : 2); pass++) {
			for (int i = 0; i < inv.items.size() && count > 0; i++) {
				ItemStack src = inv.items.get(i);
				if (!src.is(item) || (pass == 0 && !src.getComponentsPatch().isEmpty())) {
					continue;
				}
				ItemStack moving = src.split(Math.min(count, src.getCount()));
				count -= moving.getCount();
				if (part) {
					be.insert(moving, StarkFabricatorBlockEntity.SHELF);
				}
				be.insert(moving, StarkFabricatorBlockEntity.TRAY);
				if (!moving.isEmpty()) { // the tray is full: the rest stays where it was
					if (src.isEmpty()) {
						inv.items.set(i, moving);
					} else {
						src.grow(moving.getCount());
					}
					return;
				}
			}
		}
	}

	/** "3 Gold Ingot, 1 Diamond and 2 more" -- the missing materials, for the action bar. */
	private static Component list(Map<Item, Integer> missing) {
		net.minecraft.network.chat.MutableComponent out = Component.empty();
		int n = 0;
		for (Map.Entry<Item, Integer> e : missing.entrySet()) {
			if (n == 3) {
				return out.append(Component.translatable("message.projecthero.stark_workbench.and_more", missing.size() - 3));
			}
			out.append(n++ == 0 ? "" : ", ").append(e.getValue() + " ").append(new ItemStack(e.getKey()).getHoverName());
		}
		return out;
	}

	/** The screen's Fill button: {@link #fill} and a line on the action bar about what is still missing. */
	public static void fillButton(ServerPlayer player, StarkFabricatorBlockEntity be, String suitId, int piece) {
		if (!TonyStark.hasPower(player) || IronManSuits.byId(suitId) == null) {
			return;
		}
		Map<Item, Integer> missing = fill(player, be, suitId, piece);
		say(player, missing.isEmpty() ? Component.translatable("message.projecthero.stark_workbench.filled")
				: Component.translatable("message.projecthero.stark_workbench.missing", list(missing)),
				missing.isEmpty() ? ChatFormatting.GREEN : ChatFormatting.GOLD);
	}

	// ------------------------------------------------------------------ the Fabricate button (server)

	/**
	 * v0.17.2: the screen's Fabricate for a suit piece (or the whole suit): {@link #build} (load the blueprint + materials)
	 * and, when that is enough, start the job. Refused outright while a job runs (nothing is moved). Reports on the action bar.
	 */
	public static void fabricate(ServerPlayer player, StarkFabricatorBlockEntity be, String suitId, int piece) {
		if (be.running()) {
			say(player, Component.translatable("screen.projecthero.stark_workbench.why.running"), ChatFormatting.RED);
			return;
		}
		if (build(player, be, suitId, piece)) {
			start(player, be, true);
		}
	}

	/** Start the job the machine holds; reports the result on the action bar. */
	public static void start(ServerPlayer player, StarkFabricatorBlockEntity be) {
		start(player, be, false);
	}

	private static void start(ServerPlayer player, StarkFabricatorBlockEntity be, boolean pieceOnly) {
		Component why = be.tryStart(player, pieceOnly);
		if (why != null) {
			say(player, why, ChatFormatting.RED);
			return;
		}
		FabricationRecipe r = be.activeRecipe();
		say(player, Component.translatable("message.projecthero.stark_workbench.fabricating",
				r == null ? Component.literal("?") : r.result().getHoverName()), ChatFormatting.AQUA);
	}

	// ------------------------------------------------------------------ loading (server)

	/**
	 * Get ready to build piece {@code piece} of {@code suitId} (1..4, or {@link #WHOLE_SUIT}): put that suit's blueprint into
	 * the blueprint slot (from the player's inventory; a Blank Blueprint is stamped first if they have one and the suit is
	 * unlocked -- the same unlock rule as the Blank Blueprint picker), select the piece and {@link #fill} in the materials.
	 * Returns true when the machine now holds enough to start (a problem is reported on the action bar).
	 */
	public static boolean build(ServerPlayer player, StarkFabricatorBlockEntity be, String suitId, int piece) {
		if (!TonyStark.hasPower(player) || IronManSuits.byId(suitId) == null || piece < 1 || piece > WHOLE_SUIT) {
			return false;
		}
		TonyStarkState s = state(player);
		if (!unlocked(s, suitId)) {
			IronManSuit pre = IronManSuits.byId(IronManItems.prerequisiteSuit(suitId));
			say(player, Component.translatable("message.projecthero.stark_workbench.locked",
					pre != null ? Component.translatable(pre.nameKey()) : Component.literal("?")), ChatFormatting.RED);
			return false;
		}
		PartBook book = PartBook.of(player.level());
		List<FabricationRecipe> pieces = book.choice(suitId, piece);
		if (pieces.isEmpty()) {
			return false;
		}
		if (!loadBlueprint(player, be, suitId)) {
			say(player, Component.translatable("message.projecthero.stark_workbench.no_blueprint"), ChatFormatting.RED);
			return false;
		}
		be.setSelectedPiece(piece);
		Map<Item, Integer> missing = fill(player, be, suitId, piece);
		if (!FabricationPlan.of(book, List.of(pieces.get(0)), be::stock).missing(be::stock).isEmpty()) {
			say(player, Component.translatable("message.projecthero.stark_workbench.missing", list(missing)), ChatFormatting.RED);
			return false;
		}
		return true;
	}

	private static void say(ServerPlayer player, Component c, ChatFormatting colour) {
		player.displayClientMessage(c.copy().withStyle(colour), true);
	}

	/** The suit's blueprint into the slot (swapping any other blueprint back into the player's inventory). */
	private static boolean loadBlueprint(ServerPlayer player, StarkFabricatorBlockEntity be, String suitId) {
		Item wanted = IronManItems.blueprintFor(suitId);
		if (wanted == null) {
			return false;
		}
		ItemStack current = be.getItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT);
		if (current.is(wanted)) {
			return true;
		}
		Inventory inv = player.getInventory();
		int slot = find(inv, wanted);
		if (slot < 0 && find(inv, IronManItems.BLANK_BLUEPRINT) >= 0) {
			TonyStark.stampBlueprint(player, suitId); // re-validates the unlock, consumes one Blank Blueprint
			slot = find(inv, wanted);
		}
		if (slot < 0) {
			return false;
		}
		ItemStack bp = inv.items.get(slot).split(1);
		if (!current.isEmpty()) {
			ItemStack old = current.copy();
			be.setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, ItemStack.EMPTY);
			if (!inv.add(old)) {
				player.drop(old, false);
			}
		}
		be.setItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT, bp);
		return be.getItem(StarkFabricatorBlockEntity.BLUEPRINT_SLOT).getItem() instanceof BlueprintItem;
	}

	private static int find(Inventory inv, Item item) {
		for (int i = 0; i < inv.items.size(); i++) {
			if (inv.items.get(i).is(item)) {
				return i;
			}
		}
		return -1;
	}
}
