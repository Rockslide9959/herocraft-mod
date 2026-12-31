package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.world.Container;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import static com.projecthero.mod.ironman.fabricator.FabricationRecipe.in;
import static com.projecthero.mod.ironman.fabricator.FabricationRecipe.of;

/**
 * Every Stark Fabricator recipe, in code (spec sections 10-12, 18, 19). Ordered advanced components
 * first, then blueprints, then the armour pieces. Armour pieces are blueprint-gated (the Blank Blueprint
 * progression, Mark 1 -> 2 -> III -> 4 -> V -> 6 -> VII -> 8) so a player cannot skip straight to the Mark VII;
 * completing a mark's <em>chestplate</em> advances the technology tree to that mark.
 */
public final class FabricatorRecipes {
	private static final List<FabricationRecipe> ALL = new ArrayList<>();
	private static volatile List<FabricationRecipe> view0;

	private FabricatorRecipes() {
	}

	public static List<FabricationRecipe> all() {
		// v0.14.21: built once under a lock and published read-only. The integrated server thread and the
		// client render thread (the Fabricator screen) both call this lazily; building the shared list from
		// both at once threw a ConcurrentModificationException in the screen.
		List<FabricationRecipe> view = view0;
		if (view == null) {
			synchronized (FabricatorRecipes.class) {
				if (view0 == null) {
					build();
					view0 = List.copyOf(ALL);
				}
				view = view0;
			}
		}
		return view;
	}

	/**
	 * The recipe currently satisfied by the container, honouring the blueprint slot (slot 10) tier and
	 * the operator's technology level. Returns null if none match.
	 */
	public static FabricationRecipe find(Container container, int operatorTechLevel) {
		return find(container, operatorTechLevel, 0);
	}

	/**
	 * "changes 18": as {@link #find(Container, int)}, but if the blueprint slot holds a suit blueprint
	 * and {@code selectedPiece} (1 = helmet, 2 = chestplate, 3 = leggings, 4 = boots) picks a piece,
	 * that piece's armour recipe is the only armour recipe considered. Component / blueprint recipes are
	 * still matched as a fallback, so the Fabricator can also build parts while a suit blueprint sits in
	 * the slot.
	 */
	public static FabricationRecipe find(Container container, int operatorTechLevel, int selectedPiece) {
		ItemStack blueprint = container.getItem(10);
		int blueprintTier = blueprint.getItem() instanceof com.projecthero.mod.ironman.item.BlueprintItem bp
				? bp.techLevel() : 0;
		FabricationRecipe selected = selectedArmorRecipe(container, selectedPiece);
		if (selected != null && selected.requiredTechLevel() <= operatorTechLevel
				&& selected.requiredTechLevel() <= blueprintTier && selected.matches(container)) {
			return selected;
		}
		for (FabricationRecipe recipe : all()) {
			if (recipe.requiredTechLevel() > operatorTechLevel) {
				continue;
			}
			if (recipe.requiredTechLevel() > blueprintTier) {
				continue;
			}
			// "changes 21": armour is ONLY ever produced via the selected-piece path above, which requires
			// the matching mark's blueprint in the slot. The fallback loop handles components / blueprints
			// only, so a tray of components can never accidentally fabricate an armour piece.
			if (makesSuit(recipe)) {
				continue;
			}
			if (recipe.matches(container)) {
				return recipe;
			}
		}
		return null;
	}

	/** The armour recipe for the blueprint's suit and the selected piece, or null. */
	public static FabricationRecipe selectedArmorRecipe(Container container, int selectedPiece) {
		if (selectedPiece < 1 || selectedPiece > 4) {
			return null;
		}
		if (!(container.getItem(10).getItem() instanceof com.projecthero.mod.ironman.item.BlueprintItem bp)
				|| bp.suitId() == null) {
			return null;
		}
		return suitPiece(bp.suitId(), oneJob(bp.suitId()) ? 1 : selectedPiece);
	}

	public static ArmorItem.Type pieceType(int selectedPiece) {
		return switch (selectedPiece) {
			case 1 -> ArmorItem.Type.HELMET;
			case 2 -> ArmorItem.Type.CHESTPLATE;
			case 3 -> ArmorItem.Type.LEGGINGS;
			case 4 -> ArmorItem.Type.BOOTS;
			default -> null;
		};
	}

	public static FabricationRecipe byId(String id) {
		for (FabricationRecipe r : all()) {
			if (r.id().equals(id)) {
				return r;
			}
		}
		return null;
	}

	private static void add(FabricationRecipe recipe) {
		ALL.add(recipe);
	}

	private static ItemStack stack(Item item) {
		return new ItemStack(item);
	}

	private static void build() {
		// ---------------- advanced components ----------------
		// "changes 21": components carry no tech-level gate -- the Blank Blueprint progression (which mark's
		// blueprint you hold) is now the sole gate on the whole tree.
		//
		// "changes 22": component costs are eased off. The ingredient lists are unchanged -- what
		// changed is how much one run produces. A full suit needs 30 plates, 12 servo motors, 10 Stark
		// circuits and so on, and at one-per-run the components, not the suit, were the whole build.
		// Doubling the yield of the bulk parts halves their real cost while leaving every recipe's
		// shape (and the tree's shape) exactly as it was. The two capstone parts -- the Suit Computer
		// and the Advanced Arc Reactor -- stay one-per-run because only one of each goes into a piece;
		// they get slightly cheaper inputs instead.
		//
		// v0.14.21 cost pass ("make it less expensive"): every suit from Mark 2 up now costs roughly half
		// the raw materials it did (see docs/IRONMAN_REFERENCE.md "v0.14.21 recipe cost pass" for the
		// per-mark before/after table). Each recipe here is mirrored 1:1 by its crafting-table JSON in
		// data/projecthero/recipe/ -- change both together. Biggest cuts: the Advanced Arc Reactor's
		// diamond block -> 4 diamonds, the Repulsor's two redstone blocks -> one, simpler servo / thruster /
		// stabiliser / suit-computer / missile inputs, and +1 yield on the alloy and the Stark circuit.
		add(of("titanium_gold_alloy", new ItemStack(IronManItems.TITANIUM_GOLD_ALLOY, 3), 40, 0,
				in(Items.GOLD_INGOT, 3), in(Items.IRON_INGOT, 3), in(IronManItems.METAL_PLATING, 1)));
		add(of("titanium_gold_plate", new ItemStack(IronManItems.TITANIUM_GOLD_PLATE, 3), 30, 0,
				in(IronManItems.TITANIUM_GOLD_ALLOY, 2), in(IronManItems.METAL_PLATING, 1)));
		add(of("servo_motor", new ItemStack(IronManItems.SERVO_MOTOR, 2), 40, 0,
				in(IronManItems.MECHANICAL_PARTS, 1), in(IronManItems.COPPER_WIRING, 1), in(Items.REDSTONE, 1)));
		add(of("micro_thruster", new ItemStack(IronManItems.MICRO_THRUSTER, 2), 60, 0,
				in(IronManItems.SERVO_MOTOR, 1), in(IronManItems.METAL_PLATING, 1), in(Items.BLAZE_POWDER, 1)));
		add(of("stark_circuit", new ItemStack(IronManItems.STARK_CIRCUIT, 3), 40, 0,
				in(IronManItems.BASIC_CIRCUIT, 2), in(Items.GOLD_INGOT, 1), in(Items.REDSTONE, 1)));
		add(of("repulsor", new ItemStack(IronManItems.REPULSOR, 2), 80, 0,
				in(IronManItems.STARK_CIRCUIT, 1), in(Items.REDSTONE_BLOCK, 1), in(Items.DIAMOND, 1)));
		add(of("flight_stabilizer", new ItemStack(IronManItems.FLIGHT_STABILIZER, 2), 70, 0,
				in(IronManItems.SERVO_MOTOR, 1), in(IronManItems.MICRO_THRUSTER, 1), in(Items.AMETHYST_SHARD, 1)));
		add(of("targeting_module", new ItemStack(IronManItems.TARGETING_MODULE, 2), 60, 0,
				in(IronManItems.BASIC_CIRCUIT, 1), in(Items.ENDER_EYE, 1), in(IronManItems.STARK_CIRCUIT, 1)));
		add(of("suit_computer", stack(IronManItems.SUIT_COMPUTER), 80, 0,
				in(IronManItems.STARK_CIRCUIT, 1), in(IronManItems.TARGETING_MODULE, 1), in(Items.AMETHYST_SHARD, 1)));
		add(of("advanced_arc_reactor", stack(IronManItems.ADVANCED_ARC_REACTOR), 120, 0,
				in(IronManItems.TITANIUM_GOLD_PLATE, 2), in(IronManItems.STARK_CIRCUIT, 2),
				in(Items.DIAMOND, 4), in(Items.GLOWSTONE, 1)));
		add(of("missile_module", new ItemStack(IronManItems.MISSILE_MODULE, 2), 80, 0,
				in(IronManItems.STARK_CIRCUIT, 1), in(Items.GUNPOWDER, 2), in(IronManItems.SERVO_MOTOR, 1),
				in(IronManItems.METAL_PLATING, 2)));
		// v0.16.1 comic rework: the new signature parts
		add(of("gilded_plating", new ItemStack(IronManItems.GILDED_PLATING, 2), 40, 0,
				in(Items.GOLD_INGOT, 3), in(IronManItems.METAL_PLATING, 2)));
		add(of("pressure_hull", new ItemStack(IronManItems.PRESSURE_HULL, 2), 60, 0,
				in(IronManItems.METAL_PLATING, 1), in(Items.PRISMARINE_SHARD, 4), in(Items.NAUTILUS_SHELL, 1))); // cost pass: no titanium plate
		add(of("stealth_coating", new ItemStack(IronManItems.STEALTH_COATING, 2), 60, 0,
				in(Items.BLACK_DYE, 2), in(Items.ECHO_SHARD, 1), in(Items.PHANTOM_MEMBRANE, 1), in(IronManItems.METAL_PLATING, 2),
				in(Items.AMETHYST_SHARD, 1))); // cost pass: the Stealth Mark 5 must out-cost the Hydro Mark 4
		add(of("thermal_shielding", new ItemStack(IronManItems.THERMAL_SHIELDING, 2), 80, 0,
				in(IronManItems.TITANIUM_GOLD_PLATE, 1), in(Items.MAGMA_CREAM, 2), in(Items.BLUE_ICE, 1)));
		add(of("hydraulic_frame", new ItemStack(IronManItems.HYDRAULIC_FRAME, 1), 100, 0,
				in(IronManItems.SERVO_MOTOR, 2), in(Items.PISTON, 2), in(Items.IRON_BLOCK, 1)));
		// v0.18.11 Era III: the reactor in every Era III chest and the mind in every Era III helmet
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) {
			add(of("arc_reactor_mk3", stack(IronManItems.ARC_REACTOR_MK3), 160, 0,
					in(IronManItems.ADVANCED_ARC_REACTOR, 1), in(Items.NETHERITE_INGOT, 1), in(IronManItems.TITANIUM_GOLD_PLATE, 2),
					in(IronManItems.STARK_CIRCUIT, 1)));
			add(of("ai_core", stack(IronManItems.AI_CORE), 120, 0,
					in(IronManItems.SUIT_COMPUTER, 1), in(IronManItems.TARGETING_MODULE, 1), in(Items.ECHO_SHARD, 1), in(Items.AMETHYST_SHARD, 2)));
		}

		// ---------------- blueprints ----------------
		// "changes 21": blueprints are no longer fabricated. Every mark's blueprint is made only by
		// stamping a Blank Blueprint (BlankBlueprintItem), and a mark unlocks only once the whole
		// previous mark's suit is built -- the linear Mark 1 -> 2 -> III -> 4 -> V -> 6 -> VII -> 8 gate.
		// (Mark XLII / Mark L blueprints were already removed with those suits in "changes 17".)

		// ---------------- armour pieces ----------------
		// "changes 21": armour is gated purely by "the matching mark's blueprint is in the slot" -- which
		// the Blank Blueprint progression controls -- so the recipes carry no tech-level requirement. The
		// per-mark number below only scales fabrication time (higher mark = longer build).
		//
		// v0.14.21: each mark in the build order (III -> 4 -> V -> 6 -> VII) has a cost tier and a
		// signature component, so every suit costs a little more than the one before it.
		mark1V2Upgrade(); // v0.16.1: the gold Mark 1 V2 -- a Mark 1 upgraded piece by piece
		armorSet("mark_iii", 1, 0, IronManItems.STARK_CIRCUIT);
		armorSet("mark_4", 1, 1, IronManItems.PRESSURE_HULL); // v0.16.1: HYDRO
		armorSet("mark_v", 2, 2, IronManItems.STEALTH_COATING); // v0.16.1: STEALTH
		// v0.16.7 (user): the Mk VI Suitcase (mark_2) now comes after the Mk V Stealth in the progression, so it is built
		// like the later suits (titanium-gold plate, micro-thrusters as its signature) one cost tier up from the Stealth;
		// the Centurion / Space / Hulkbuster each move one tier up to stay above it (strictly rising costs, see
		// IronManRecipeCostV01421GameTests)
		armorSet("mark_2", 2, 3, IronManItems.MICRO_THRUSTER); // Mk VI SUITCASE
		armorSet("mark_6", 2, 4, IronManItems.FLIGHT_STABILIZER); // Mk VII SILVER CENTURION
		armorSet("mark_vii", 3, 5, IronManItems.THERMAL_SHIELDING); // Mk VIII SPACE
		// v0.16.7 (user) Era II stage 1: the Mk IX INFERNO (the Nether suit) -- the Mk VIII's plate count, magma cream as its
		// signature (one per piece, two in the chest), a netherite scrap heat sink in the chest, a blaze rod in the boot
		// thrusters. Costs a little more than the Mk VIII (~161.5 vs ~157.7 raw), less than the Hulkbuster (~165.4).
		armorSet("mark_9", 3, 5, Items.MAGMA_CREAM,
				NONE,
				new FabricationRecipe.Input[] { in(Items.NETHERITE_SCRAP, 1) },
				NONE,
				new FabricationRecipe.Input[] { in(Items.BLAZE_ROD, 1) });
		// v0.15.9: the Mark 8 -- the top cost tier (3 more plates than the Mark 7 on the chest, +1 elsewhere) and a Suit
		// Computer as its signature part
		armorSet("mark_8", 3, 7, IronManItems.HYDRAULIC_FRAME); // v0.16.7: tier 7 -- extra plates rise every other tier, so 6 tied the Mk VIII Space // v0.16.1: HULKBUSTER (v0.16.7: Hulkbuster I Bruiser)
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) {
			eraThreeSet("mark_11", 8, IronManItems.HYDRAULIC_FRAME); // v0.18.11: Mk XI SENTINEL
			eraThreeSet("mark_12", 9, IronManItems.STEALTH_COATING); // Mk XII WRAITH
			eraThreeSet("mark_14", 10, IronManItems.THERMAL_SHIELDING); // Mk XIII STARBOUND
			eraThreeSet("mark_15", 11, IronManItems.AI_CORE); // Mk XIV LEGION COMMAND: an AI Core in every piece, a Nether Star in the chest
			eraThreeSet("hulkbuster_2", 14, IronManItems.AI_CORE); // Mk XV HULKBUSTER V2
			add(of("extremis_serum", stack(IronManItems.EXTREMIS_SERUM), 400, StarkWorkbench.EXTREMIS_TECH,
					in(Items.NETHER_STAR, 1), in(Items.ENCHANTED_GOLDEN_APPLE, 1), in(com.projecthero.mod.ultron.contagion.item.ContagionItems.NANITE_SAMPLE, 6)));
			eraFourSet("mark_16", 16, 1); // v0.18.11: Mk XVI EXTREMIS
			eraFourSet("mark_17", 17, 1); // Mk XVII BLEEDING EDGE
			livingSuit(); // Mk XVIII ENDO-SYM
			eraFourSet("mark_19", 19, 2); // Mk XIX MODEL PRIME
			eraFourSet("mark_20", 22, 3); // Mk XX GODKILLER: the dearest suit there is
		}
	}

	/** v0.18.11 (user): the suits made in one job instead of four pieces, and the ids of the living Mk XVIII's two recipes. */
	private static final java.util.Set<String> ONE_JOB = java.util.Set.of("mark_18");
	public static final String LIVING_ID = "endo_sym_suit", REGROW_ID = "endo_sym_regrow";

	/** Is {@code suitId} made in one go? Its one recipe stands in for all four pieces ({@link #suitPiece}). */
	public static boolean oneJob(String suitId) {
		return suitId != null && ONE_JOB.contains(suitId);
	}

	/** Does {@code recipe} make armour (made through its blueprint only), not a part? */
	public static boolean makesSuit(FabricationRecipe recipe) {
		return recipe.result().getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem || recipe.id().equals(LIVING_ID);
	}

	/** The recipe of piece {@code piece} (1 helmet .. 4 boots) of {@code suitId}; a one-job suit has all of it at 1. Null = none. */
	public static FabricationRecipe suitPiece(String suitId, int piece) {
		ArmorItem.Type type = pieceType(piece);
		return suitId == null || type == null ? null : oneJob(suitId) ? piece == 1 ? byId(LIVING_ID) : null : byId("iron_man_" + suitId + "_" + type.getName());
	}

	/**
	 * The Mk XVIII grows from a Symbiote: a filled vial (the empty one comes back), an AI Core and Nanite Samples. Who has built
	 * one and lost it knows how to grow another for next to nothing, without the blueprint.
	 */
	private static void livingSuit() {
		Item nanites = com.projecthero.mod.ultron.contagion.item.ContagionItems.NANITE_SAMPLE;
		add(of(LIVING_ID, stack(IronManItems.ENDO_SYM_SUIT), 400, 0, in(com.projecthero.mod.symbiote.item.SymbioteHostItems.SYMBIOTE_VIAL_FILLED, 1),
				in(IronManItems.AI_CORE, 1), in(nanites, 8)));
		add(of(REGROW_ID, stack(IronManItems.ENDO_SYM_SUIT), 1200, StarkWorkbench.ENDO_SYM_TECH, in(nanites, 2), in(IronManItems.STARK_CIRCUIT, 1),
				in(Items.IRON_INGOT, 16)));
	}

	/** v0.18.11 Era IV: the Hulkbuster V2's kind of set (an AI Core a piece, a Nether Star in the chest) with Nanite Samples on top. */
	private static void eraFourSet(String suitId, int costTier, int samples) {
		int from = ALL.size();
		eraThreeSet(suitId, costTier, IronManItems.AI_CORE);
		for (int i = from; i < ALL.size(); i++) {
			FabricationRecipe r = ALL.get(i);
			List<FabricationRecipe.Input> inputs = new ArrayList<>(r.inputs());
			inputs.add(in(com.projecthero.mod.ultron.contagion.item.ContagionItems.NANITE_SAMPLE, r.id().endsWith("_chestplate") ? samples * 2 : samples));
			ALL.set(i, new FabricationRecipe(r.id(), List.copyOf(inputs), r.timeTicks(), r.result(), r.requiredTechLevel(), r.marksBuilt()));
		}
	}

	/**
	 * v0.18.11 Era III: the usual set, but the helmet's Suit Computer is an AI Core and the chest's reactor an Arc Reactor Mk3 (both
	 * are built from the part they replace).
	 */
	private static void eraThreeSet(String suitId, int costTier, Item signature) {
		int from = ALL.size();
		armorSet(suitId, 4, costTier, signature);
		for (int i = from; i < ALL.size(); i++) {
			FabricationRecipe r = ALL.get(i);
			List<FabricationRecipe.Input> inputs = new ArrayList<>();
			for (FabricationRecipe.Input input : r.inputs()) {
				inputs.add(input.item() == IronManItems.SUIT_COMPUTER ? in(IronManItems.AI_CORE, input.count())
						: input.item() == IronManItems.ADVANCED_ARC_REACTOR ? in(IronManItems.ARC_REACTOR_MK3, input.count()) : input);
			}
			if (signature == IronManItems.AI_CORE) { // one a piece, and never the same item on two lines
				inputs.removeIf(in -> in.item() == IronManItems.AI_CORE);
				inputs.add(in(IronManItems.AI_CORE, 1));
				if (r.id().endsWith("_chestplate")) {
					inputs.add(in(Items.NETHER_STAR, 1));
				}
			}
			ALL.set(i, new FabricationRecipe(r.id(), List.copyOf(inputs), r.timeTicks(), r.result(), r.requiredTechLevel(), r.marksBuilt()));
		}
	}

	/**
	 * v0.16.1: the Mark 1 V2 upgrade. Each piece is the matching Mark 1 piece (consumed) + gold ingots + Gilded Plating,
	 * with the Mark 1 V2 Blueprint in the slot (it unlocks once the whole Mark 1 is built).
	 */
	private static void mark1V2Upgrade() {
		// cost pass (user): a gold re-plate of the Mark 1, so it sits between the Mark 1 and the Mark 2 -- one Gilded Plating per
		// piece, a little gold in the chest, a micro-thruster in the boots (the V2 flies)
		int timeTier = 0;
		add(armor("mark_1_v2", ArmorItem.Type.HELMET, timeTier, 120,
				in(IronManItems.armor("mark_1", ArmorItem.Type.HELMET), 1), in(IronManItems.GILDED_PLATING, 1)));
		add(armor("mark_1_v2", ArmorItem.Type.CHESTPLATE, timeTier, 160,
				in(IronManItems.armor("mark_1", ArmorItem.Type.CHESTPLATE), 1), in(IronManItems.GILDED_PLATING, 1), in(Items.GOLD_INGOT, 1)));
		add(armor("mark_1_v2", ArmorItem.Type.LEGGINGS, timeTier, 140,
				in(IronManItems.armor("mark_1", ArmorItem.Type.LEGGINGS), 1), in(IronManItems.GILDED_PLATING, 1)));
		add(armor("mark_1_v2", ArmorItem.Type.BOOTS, timeTier, 140,
				in(IronManItems.armor("mark_1", ArmorItem.Type.BOOTS), 1), in(IronManItems.GILDED_PLATING, 1),
				in(IronManItems.MICRO_THRUSTER, 1)));
	}

	/** v0.14.21: the build order of the Fabricator-built marks, cheapest first. */
	public static final List<String> ARMOR_BUILD_ORDER = List.of("mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20"); // v0.18.11: + Era III // v0.16.7: the Era I order (+ the Era II Mk IX Inferno)

	/** "changes 18/19": true if this suit has Fabricator armour recipes (i.e. everything except the Mark 1). */
	public static boolean hasArmorRecipes(String suitId) {
		return suitPiece(suitId, 1) != null;
	}

	/**
	 * Generates the four armour recipes for a Titanium-Gold mark (III and later). The recipes are gated
	 * only by the mark's own blueprint sitting in the blueprint slot (the Blank Blueprint progression),
	 * not by a tech level; {@code timeTier} just stretches the fabrication time for the later marks.
	 *
	 * <p>v0.14.21 cost pass: roughly half the old component counts (19 plates / 6 servos for a Mark III
	 * instead of 30 / 12). {@code costTier} (0 = Mark III .. 4 = Mark VII, 5 = Mark 8) adds plates so each mark in
	 * the build order costs more than the last, and every piece carries one of the mark's
	 * {@code signature} components (two in the chestplate).
	 */
	private static void armorSet(String suitId, int timeTier, int costTier, Item signature) {
		armorSet(suitId, timeTier, costTier, signature, NONE, NONE, NONE, NONE);
	}

	private static final FabricationRecipe.Input[] NONE = {};

	/** v0.16.7 (user): {@link #armorSet(String, int, int, Item)} plus extra inputs per piece (helmet / chest / legs / boots). */
	private static void armorSet(String suitId, int timeTier, int costTier, Item signature, FabricationRecipe.Input[] helmetExtra,
			FabricationRecipe.Input[] chestExtra, FabricationRecipe.Input[] legsExtra, FabricationRecipe.Input[] bootsExtra) {
		Item plate = IronManItems.TITANIUM_GOLD_PLATE;
		int extra = (costTier + 1) / 2;

		add(armor(suitId, ArmorItem.Type.HELMET, timeTier, 160, with(helmetExtra,
				in(plate, 4 + extra), in(IronManItems.SERVO_MOTOR, 1), in(IronManItems.TARGETING_MODULE, 1),
				in(IronManItems.STARK_CIRCUIT, 1), in(IronManItems.SUIT_COMPUTER, 1), in(signature, 1))));

		add(armor(suitId, ArmorItem.Type.CHESTPLATE, timeTier, 240, with(chestExtra,
				in(plate, 6 + costTier), in(IronManItems.SERVO_MOTOR, 2), in(IronManItems.REPULSOR, 1),
				in(IronManItems.FLIGHT_STABILIZER, 1), in(IronManItems.ADVANCED_ARC_REACTOR, 1),
				in(IronManItems.STARK_CIRCUIT, 2), in(signature, 2))));

		add(armor(suitId, ArmorItem.Type.LEGGINGS, timeTier, 200, with(legsExtra,
				in(plate, 5 + extra), in(IronManItems.SERVO_MOTOR, 2), in(IronManItems.STARK_CIRCUIT, 1),
				in(IronManItems.FLIGHT_STABILIZER, 1), in(signature, 1))));

		add(armor(suitId, ArmorItem.Type.BOOTS, timeTier, 200, with(bootsExtra,
				in(plate, 4 + extra), in(IronManItems.MICRO_THRUSTER, 1), in(IronManItems.REPULSOR, 1),
				in(IronManItems.FLIGHT_STABILIZER, 1), in(IronManItems.SERVO_MOTOR, 1), in(signature, 1))));
	}

	/** {@code base} followed by {@code extra}. */
	private static FabricationRecipe.Input[] with(FabricationRecipe.Input[] extra, FabricationRecipe.Input... base) {
		FabricationRecipe.Input[] out = java.util.Arrays.copyOf(base, base.length + extra.length);
		System.arraycopy(extra, 0, out, base.length, extra.length);
		return out;
	}

	/**
	 * v0.14.21: folds repeated items into one input (a mark whose signature is also a base component,
	 * e.g. the Mark III's Stark circuit). Two separate inputs of the same item were each checked against
	 * the whole tray by {@link FabricationRecipe#matches}, so the recipe accepted fewer items than it
	 * then tried to consume -- and the checklist UI would show the item twice.
	 */
	private static List<FabricationRecipe.Input> merged(FabricationRecipe.Input... inputs) {
		List<FabricationRecipe.Input> out = new ArrayList<>();
		for (FabricationRecipe.Input input : inputs) {
			int index = -1;
			for (int i = 0; i < out.size(); i++) {
				if (out.get(i).item() == input.item()) {
					index = i;
					break;
				}
			}
			if (index < 0) {
				out.add(input);
			} else {
				out.set(index, in(input.item(), out.get(index).count() + input.count()));
			}
		}
		return List.copyOf(out);
	}

	private static FabricationRecipe armor(String suitId, ArmorItem.Type type, int timeTier, int baseTime,
			FabricationRecipe.Input... inputs) {
		ItemStack result = new ItemStack(IronManItems.armor(suitId, type));
		// v0.17.2 (user): no machine energy any more -- a piece costs its components and its build time only
		int time = Math.round(baseTime * (0.8f + 0.15f * timeTier));
		return new FabricationRecipe("iron_man_" + suitId + "_" + type.getName(),
				merged(inputs), time, result, 0, null);
	}
}
