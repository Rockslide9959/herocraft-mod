package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneGantry;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.fabricator.FabricatorRecipes;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantry;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitCrateItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * v0.16.7 (user) Iron Man ERA I -- THE GANTRY AGE, the CORE rules ({@code docs/IRONMAN_ERA1_PLAN.md}): the five suits'
 * order, names and stats; the reactor (move costs, per-second drains, the Mk III's flight drain, regen, the +50/s Gantry
 * charge, the brownout at 0 until 10%); Gantry-only suit-up / removal / repair; and the Shift+C emergency eject into a
 * Suit Crate, which only opens in a Gantry.
 */
public class IronManEraOneCoreGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String[] ERA_ONE = { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v" };
	private static final BlockPos CENTRE = new BlockPos(2, 1, 2);
	private static final BlockPos PLATFORM = new BlockPos(6, 2, 6);

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 6));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return p;
	}

	private static void wear(ServerPlayer p, String suit) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
	}

	private static void carry(ServerPlayer p, String suit) {
		for (ArmorItem.Type t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor(suit, t)));
		}
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static boolean wearingAny(ServerPlayer p) {
		return IronManArmor.wearingAnyIronMan(p);
	}

	/** v0.16.7 (user): the eject now folds the suit into a crate BLOCK; for the item paths, pack it straight into the item. */
	private static ItemStack ejectToItem(ServerPlayer p) {
		ItemStack crate = SuitCrateItem.of(EraOneEject.packSuit(p));
		p.getInventory().add(crate.copy());
		return crate;
	}

	private static ItemStack findCrate(ServerPlayer p) {
		for (ItemStack s : p.getInventory().items) {
			if (s.is(IronManItems.SUIT_CRATE)) {
				return s;
			}
		}
		return ItemStack.EMPTY;
	}

	private static String lang(String key) {
		try (var in = IronManEraOneCoreGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
			if (in == null) {
				return null;
			}
			var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
					.getAsJsonObject();
			return json.has(key) ? json.get(key).getAsString() : null;
		} catch (java.io.IOException e) {
			return null;
		}
	}

	// ------------------------------------------------------------------ order, names, stats

	@GameTest(template = EMPTY_STRUCTURE)
	public void eraOneOrderNamesAndStats(GameTestHelper h) {
		h.assertTrue(IronManItems.MARK_ORDER.equals(java.util.List.of("mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v",
				"mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20")), "the Era I order, then the later suits: " + IronManItems.MARK_ORDER);
		h.assertTrue(FabricatorRecipes.ARMOR_BUILD_ORDER.equals(java.util.List.of("mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2",
				"mark_6", "mark_vii", "mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20")), "the Fabricator build order follows it");
		h.assertTrue("mark_v".equals(IronManItems.prerequisiteSuit("mark_2")) && "mark_4".equals(IronManItems.prerequisiteSuit("mark_v"))
				&& "mark_2".equals(IronManItems.prerequisiteSuit("mark_6")), "blueprint prerequisites follow the order");
		float[] integ = { 900, 1000, 1100, 1200, 1000 }; // v0.17.7 (user, one armour system): no absorb share on any suit
		float[] cap = { 600, 800, 1200, 1200, 1000 };
		float[] regen = { 1.0f, 1.5f, 2.0f, 2.0f, 2.5f };
		float[] melee = { 6, 6, 7, 6, 6 }; // v0.17.7 (user): melee N (MeleeBonus)
		String[] names = { "Mk I Cave-Forged", "Mk II Golden Avenger", "Mk III Classic", "Mk IV Hydro", "Mk V Stealth" };
		for (int i = 0; i < ERA_ONE.length; i++) {
			IronManSuit s = IronManSuits.byId(ERA_ONE[i]);
			h.assertTrue(s.eraOne() && IronManEraOne.isEraOne(ERA_ONE[i]), ERA_ONE[i] + " is Era I");
			h.assertTrue(s.maxIntegrity() == integ[i] && s.mirrorsDamage(), ERA_ONE[i] + " integrity / takes what you take");
			h.assertTrue(s.energyCapacity() == cap[i] && s.energyRegenPerSecond() == regen[i], ERA_ONE[i] + " reactor " + s.energyCapacity());
			h.assertTrue(s.strengthBonus() == melee[i], ERA_ONE[i] + " melee +" + melee[i]);
			h.assertTrue(s.progressionIndex() == i, ERA_ONE[i] + " progression " + i);
			h.assertTrue(IronManComicKit.SLOT_C.equals(s.abilityInSlot(6)), ERA_ONE[i] + ": C is a kit key");
			IronManComicKit.Key c = IronManComicKit.kit(ERA_ONE[i]).key(6);
			h.assertTrue(c != null && c.tap() != null && c.shift() == null, ERA_ONE[i] + ": C tap move, Shift+C = the eject");
			// the short mark (.name, HUD / cards) + the comic subtitle (.comic) = the display name the armour items carry
			String name = lang(s.nameKey()) + " " + lang(s.displayKey());
			h.assertTrue(lang(s.nameKey()) == null || names[i].equals(name), ERA_ONE[i] + " is called " + names[i] + ", got " + name);
			String item = lang(s.armor(ArmorItem.Type.HELMET).getDescriptionId());
			h.assertTrue(item == null || (names[i] + " Helmet").equals(item), ERA_ONE[i] + " helmet item name, got " + item);
		}
		h.assertTrue(IronManSuits.MARK_1.scale() == 1.0f && IronManSuits.MARK_1.walkSpeedBonus() == -0.10 && !IronManSuits.MARK_1.manualFlight(),
				"Mk I: normal size, walks 10% slower, no flight");
		// v0.16.7 (user): the Hydro and the Stealth fly too
		h.assertTrue(IronManSuits.MARK_III.manualFlight() && !IronManSuits.MARK_1_V2.manualFlight() && IronManSuits.MARK_4.manualFlight()
				&& IronManSuits.MARK_V.manualFlight(), "the Mk III, Mk IV and Mk V fly; the Mk I / Mk II do not");
		h.assertTrue(IronManSuits.MARK_4.hydro() && IronManSuits.MARK_4.waterBreathing() && IronManSuits.MARK_V.stealth(), "Hydro / Stealth");
		for (String later : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8" }) { // v0.16.7: + Mk IX
			h.assertTrue(!IronManEraOne.isEraOne(later) && IronManEraOne.isEraTwo(later) && IronManSuits.byId(later).hasReactor(),
					later + " is Era II with its own reactor (v0.16.7)");
		}
		String[] later = { "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8" };
		String[] laterNames = { "Mk VI Suitcase", "Mk VII Silver Centurion", "Mk VIII Space", "Mk IX Inferno", "Hulkbuster I Bruiser" };
		for (int i = 0; i < later.length; i++) {
			String name = lang(IronManSuits.byId(later[i]).armor(ArmorItem.Type.HELMET).getDescriptionId());
			h.assertTrue(name == null || (laterNames[i] + " Helmet").equals(name), later[i] + " is renamed " + laterNames[i] + ", got " + name);
		}
		String reactor = lang("item.projecthero.arc_reactor");
		h.assertTrue(reactor == null || "Arc Reactor Mk1".equals(reactor), "the Arc Reactor Mk1, got " + reactor);
		h.succeed();
	}

	/** v0.18.7 (user): the Arc Reactor Mk1 is a mid-game craft now -- B L B / A D R / B C B -- and the old ingot grid no longer makes it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theArcReactorMk1TakesTheMidGameRecipe(GameTestHelper h) {
		net.minecraft.server.level.ServerLevel level = h.getLevel();
		var recipe = level.getRecipeManager().byKey(com.projecthero.mod.ProjectHeroMod.id("arc_reactor"));
		h.assertTrue(recipe.isPresent(), "Arc Reactor recipe");
		java.util.Set<net.minecraft.world.item.Item> in = new java.util.HashSet<>();
		for (var ing : recipe.get().value().getIngredients()) {
			for (ItemStack s : ing.getItems()) {
				in.add(s.getItem());
			}
		}
		h.assertTrue(in.equals(java.util.Set.of(Items.IRON_BLOCK, Items.LAPIS_LAZULI, Items.AMETHYST_SHARD, Items.DIAMOND,
				Items.REDSTONE_BLOCK, Items.COPPER_BLOCK)), "iron blocks, lapis, amethyst, diamond, redstone block, copper block: " + in);
		net.minecraft.world.item.Item[] grid = { Items.IRON_BLOCK, Items.LAPIS_LAZULI, Items.IRON_BLOCK,
				Items.AMETHYST_SHARD, Items.DIAMOND, Items.REDSTONE_BLOCK,
				Items.IRON_BLOCK, Items.COPPER_BLOCK, Items.IRON_BLOCK };
		ItemStack made = craft(level, grid);
		h.assertTrue(made.is(IronManItems.ARC_REACTOR) && made.getCount() == 1, "the new grid makes one Arc Reactor Mk1, got " + made);
		net.minecraft.world.item.Item[] old = { Items.IRON_INGOT, Items.COPPER_INGOT, Items.IRON_INGOT,
				Items.COPPER_INGOT, Items.REDSTONE_BLOCK, Items.COPPER_INGOT,
				Items.IRON_INGOT, Items.COPPER_INGOT, Items.IRON_INGOT };
		ItemStack oldMade = craft(level, old);
		h.assertFalse(oldMade.is(IronManItems.ARC_REACTOR), "the old iron/copper ingot grid no longer makes it, got " + oldMade);
		h.succeed();
	}

	private static ItemStack craft(net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.Item[] grid) {
		java.util.List<ItemStack> stacks = new java.util.ArrayList<>();
		for (net.minecraft.world.item.Item i : grid) {
			stacks.add(new ItemStack(i));
		}
		var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, stacks);
		return level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
				.map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
	}

	// ------------------------------------------------------------------ the reactor

	@GameTest(template = EMPTY_STRUCTURE)
	public void movesPayTheirEnergyAndTheSuitBrownsOut(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManSuit suit = IronManSuits.MARK_III;
		wear(p, "mark_iii");
		IronManComicKit.Move dive = IronManComicKit.byId("e1mk3_dive_strike");
		IronManComicKit.Move repulsor = IronManComicKit.byId("im3_repulsor"); // v0.17.7 (user) the unified kit
		float beamCost = IronManComicKit.energyCost(dive.id()), boltCost = IronManComicKit.energyCost(repulsor.id());
		float start = beamCost - 1f; // just short of a Dive Strike (v0.16.7: the costs are read from the kit, not hard-coded)
		IronManEnergy.setEnergy(p, "mark_iii", start);
		h.assertFalse(IronManEraOne.canPay(p, suit, dive), "just short of a Dive Strike can't pay it (LOW POWER)");
		h.assertTrue(boltCost < start && IronManEraOne.canPay(p, suit, repulsor), "but pays a repulsor");
		IronManEraOne.pay(p, suit, repulsor);
		float after = start - boltCost;
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_iii") - after) < 1e-3f, "paid the repulsor, got " + IronManEnergy.energy(p, "mark_iii"));
		// a held move drains its per-second cost each tick (a 1/s toggle's id -- v0.17.7 round 3: the Mk III's Hover Lock is gone)
		float perTick = IronManComicKit.energyPerSecond(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT) / 20f;
		h.assertTrue(perTick > 0f && IronManEraOne.drainTick(p, suit, com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT), "drains while there is energy");
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_iii") - (after - perTick)) < 1e-3f, "the lock's per-second cost a tick");
		// run it dry: brownout
		IronManEnergy.setEnergy(p, "mark_iii", perTick * 1.5f); // one tick's worth and a half: the second tick runs dry
		h.assertFalse(IronManEraOne.drainTick(p, suit, com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT) && IronManEraOne.drainTick(p, suit, com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT),
				"the drain stops the move once the reactor is dry");
		h.assertTrue(IronManEnergy.energy(p, "mark_iii") == 0f && IronManEnergy.brownedOut(p, "mark_iii"), "0 energy = BROWNOUT");
		h.assertFalse(IronManEraOne.canPay(p, suit, repulsor), "no moves while browned out");
		h.assertFalse(IronManEraOne.drainTick(p, suit, "im3_unibeam"), "no toggles either");
		// armour + absorb still work while browned out
		// v0.17.7 (user): the Mk III absorbs nothing any more -- its integrity takes the damage you take, browned out or not
		float before = IronManEnergy.integrity(p, "mark_iii");
		h.assertTrue(com.projecthero.mod.ironman.IronManDamage.wearHull(p, h.getLevel().damageSources().generic(), 10f) == 10f
				&& Math.abs(IronManEnergy.integrity(p, "mark_iii") - (before - 10f)) < 1e-3f, "a browned-out suit still takes the hit");
		// back online only at 10%
		IronManEnergy.setEnergy(p, "mark_iii", 100f); // 8.3% of 1200
		h.assertTrue(IronManEnergy.brownedOut(p, "mark_iii"), "still browned out below 10%");
		IronManEnergy.setEnergy(p, "mark_iii", 121f);
		h.assertFalse(IronManEnergy.brownedOut(p, "mark_iii"), "back online at 10%");
		h.assertTrue(IronManEraOne.canPay(p, suit, repulsor), "moves again");
		// a later suit never pays anything
		h.assertTrue(IronManEraOne.canPay(p, IronManSuits.MARK_6, IronManComicKit.byId("im7_repulsor")), "no energy on the Centurion");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMarkThreesFlightDrainsAndABrownoutLandsIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, "mark_iii");
		IronManEnergy.setEnergy(p, "mark_iii", 500f);
		IronManFlight.setFlying(p, true);
		p.setSprinting(false);
		IronManEnergy.flightDrainTick(p, IronManSuits.MARK_III);
		float fly = IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND / 20f, sprint = IronManEnergy.ERA_ONE_SPRINT_FLIGHT_PER_SECOND / 20f;
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_iii") - (500f - fly)) < 1e-3f, "flight drains its per-second cost a tick");
		p.setSprinting(true);
		IronManEnergy.flightDrainTick(p, IronManSuits.MARK_III);
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_iii") - (500f - fly - sprint)) < 1e-3f, "sprint flight drains double");
		IronManEnergy.setEnergy(p, "mark_iii", 0.2f);
		IronManEnergy.flightDrainTick(p, IronManSuits.MARK_III);
		h.assertFalse(IronManFlight.isFlying(p), "running dry lands it");
		h.assertTrue(IronManEnergy.brownedOut(p, "mark_iii"), "browned out");
		IronManFlight.toggle(p);
		h.assertFalse(IronManFlight.isFlying(p), "no take-off while browned out");
		// the Mk II has no sustained flight at all (v0.16.7 (user): the Mk IV / Mk V do now -- see below)
		wear(p, "mark_1_v2");
		IronManFlight.toggle(p);
		h.assertFalse(IronManFlight.isFlying(p), "the Mk II only hovers with its X move");
		p.setSprinting(false);
		leave(h, p);
		h.succeed();
	}

	/** v0.16.7 (user): the Mk IV Hydro and the Mk V Stealth take off with the double-tap and pay the Era I flight drain. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHydroAndTheStealthFlyAndPayTheEraOneDrain(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float fly = IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND / 20f, sprint = IronManEnergy.ERA_ONE_SPRINT_FLIGHT_PER_SECOND / 20f;
		for (String id : new String[] { "mark_4", "mark_v" }) {
			IronManSuit suit = IronManSuits.byId(id);
			wear(p, id);
			IronManEnergy.setEnergy(p, id, 500f);
			p.setSprinting(false);
			IronManFlight.toggle(p);
			h.assertTrue(IronManFlight.isFlying(p), id + " takes off with the double-tap");
			IronManEnergy.flightDrainTick(p, suit);
			h.assertTrue(Math.abs(IronManEnergy.energy(p, id) - (500f - fly)) < 1e-3f, id + " flight drains 2/s, got " + IronManEnergy.energy(p, id));
			p.setSprinting(true);
			IronManEnergy.flightDrainTick(p, suit);
			h.assertTrue(Math.abs(IronManEnergy.energy(p, id) - (500f - fly - sprint)) < 1e-3f, id + " sprint flight drains 4/s");
			p.setSprinting(false);
			if ("mark_4".equals(id)) {
				// v0.17.7 (user): its land penalty (25% slower walk, lower jumps -- no Slowness any more) is for walking only
				com.projecthero.mod.ironman.IronManPassives.tick(p);
				h.assertTrue(p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
						.getModifier(com.projecthero.mod.ProjectHeroMod.id("iron_man_hydro_land_walk")) == null
						&& !p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "no Hydro land penalty while flying");
			}
			IronManEnergy.setEnergy(p, id, 0.05f);
			IronManEnergy.flightDrainTick(p, suit);
			h.assertFalse(IronManFlight.isFlying(p), id + ": running dry lands it");
			IronManFlight.toggle(p);
			h.assertFalse(IronManFlight.isFlying(p), id + ": no take-off while browned out");
		}
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theReactorRegensSlowlyAndFastInAGantry(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, "mark_1");
		IronManEnergy.setEnergy(p, "mark_1", 100f);
		IronManEnergy.setIntegrity(p, "mark_1", 300f);
		IronManEnergy.rechargeStep(p, IronManSuits.MARK_1);
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_1") - 100f - com.projecthero.mod.ironman.PartDamage.factor(p, com.projecthero.mod.ironman.PartDamage.CHEST)) < 1e-3f, "Mk I regen 1/s, less with a damaged chest (v0.18.12)");
		IronManEnergy.setEnergy(p, "mark_1", 101f);
		h.assertTrue(IronManEnergy.integrity(p, "mark_1") == 300f, "no repair away from a Gantry");
		IronManGantryV0154GameTests.floor(h, CENTRE);
		IronManGantryV0154GameTests.standOn(h, p, CENTRE);
		h.assertTrue(EraOneGantry.onGantryFloor(p), "standing on the Gantry floor");
		IronManEnergy.rechargeStep(p, IronManSuits.MARK_1);
		h.assertTrue(Math.abs(IronManEnergy.energy(p, "mark_1") - 101f - 600f / 240f) < 1e-3f, "full in 4 minutes on the Gantry floor, got " + IronManEnergy.energy(p, "mark_1"));
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_1") - 300f - IronManEnergy.maxIntegrity("mark_1") / 600f) < 1e-2f, "and it repairs there, a wreck in 10 minutes (v0.18.11)");
		// stacks keep an Era I suit's energy; a dry stack loads browned out
		ItemStack chest = new ItemStack(IronManItems.armor("mark_1", ArmorItem.Type.CHESTPLATE));
		IronManEnergy.stampStack(chest, 222f, 400f);
		h.assertTrue(chest.has(ModDataComponents.SUIT_ENERGY) && IronManEnergy.stackEnergy(chest, "mark_1") == 222f, "the energy rides on the stack");
		IronManEnergy.stampStack(chest, 0f, 400f);
		IronManEnergy.loadFromStack(p, "mark_1", chest);
		h.assertTrue(IronManEnergy.energy(p, "mark_1") == 0f && IronManEnergy.brownedOut(p, "mark_1"), "a dry suit comes on browned out");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "era1_platform_no_gantry")
	public void aSuitPlatformWithoutAGantryDoesNotRepairAnEraOneSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.setBlock(PLATFORM, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(PLATFORM);
		be.bindTo(p.getUUID());
		for (ArmorItem.Type t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor("mark_iii", t));
			IronManEnergy.stampStack(s, 100f, 500f);
			h.assertTrue(be.store(s), "racked " + t.getName());
		}
		be.recheckGantry();
		h.assertFalse(be.gantryInRange(), "no Gantry here");
		be.regenTick(IronManSuits.MARK_III);
		h.assertTrue(be.suitIntegrity() == 500f, "no repair without a Gantry, got " + be.suitIntegrity());
		h.assertTrue(Math.abs(be.suitEnergy() - (100f + 2.0f / 20f)) < 1e-3f, "only the suit's own regen, got " + be.suitEnergy());
		// a complete Gantry within 20 blocks: repairs (v0.18.11: a wreck in 10 minutes) and charges in 4
		IronManGantryV0154GameTests.floor(h, CENTRE);
		be.recheckGantry();
		h.assertTrue(be.gantryInRange() && EraOneGantry.platformInRange(h.getLevel(), be.getBlockPos()), "Gantry in range");
		float e0 = be.suitEnergy();
		be.regenTick(IronManSuits.MARK_III);
		h.assertTrue(Math.abs(be.suitIntegrity() - 500f - IronManEnergy.maxIntegrity("mark_iii") / 12000f) < 1e-3f, "one tick of a ten-minute repair, got " + be.suitIntegrity());
		h.assertTrue(Math.abs(be.suitEnergy() - (e0 + 1200f / 240f / 20f)) < 1e-3f, "one tick of a four-minute charge, got " + be.suitEnergy());
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the Gantry-only rule

	@GameTest(template = EMPTY_STRUCTURE)
	public void eraOneSuitsRefuseEveryWayButTheGantry(GameTestHelper h) {
		ServerPlayer p = tony(h);
		carry(p, "mark_1");
		h.assertFalse(IronManSuitUpManager.beginSuitUp(p, "mark_1", true), "no C hand build");
		h.assertFalse(IronManSuitUpManager.beginSuitUp(p, "mark_1"), "no plain suit-up");
		h.assertFalse(IronManSuitUpManager.toggleSuit(p, "mark_1"), "no toggle");
		h.assertFalse(IronManSuitCall.commandCall(p, "mark_1"), "no command call");
		h.assertFalse(IronManSuitCall.callPiece(p, "mark_1", ArmorItem.Type.HELMET), "no single-piece call");
		IronManSuitCall.execute(p, "mark_1", IronManSuitListPayload.SOURCE_INVENTORY);
		h.assertTrue(IronManSuitCall.autoEquipInventorySuit(p), "C answers (with the Gantry message)...");
		h.assertFalse(wearingAny(p) || IronManSuitUpManager.inTransition(p), "...but nothing goes on");
		for (IronManSuitListPayload.Option o : IronManSuitCall.assemblableSuits(p)) {
			h.assertFalse(IronManEraOne.isEraOne(o.suitId()), "no call / Phoenix listing offers an Era I suit: " + o.suitId());
		}
		// worn: no C store / hand removal either
		p.getInventory().clearContent();
		wear(p, "mark_iii");
		h.assertFalse(IronManSuitUpManager.beginSuitDown(p, "mark_iii"), "no hand removal");
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_iii"), "still worn");
		// a later suit is unaffected
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		TonyStark.setActiveSuit(p, "");
		carry(p, "mark_6");
		h.assertTrue(IronManSuitUpManager.beginSuitUp(p, "mark_6", true), "the Centurion still goes on by hand");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theGantryStillSuitsUpAnEraOneSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManGantryV0154GameTests.floor(h, CENTRE);
		h.setBlock(PLATFORM, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(PLATFORM);
		be.bindTo(p.getUUID());
		for (ArmorItem.Type t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor("mark_4", t));
			IronManEnergy.stampStack(s, 700f, 1000f);
			be.store(s);
		}
		IronManGantryV0154GameTests.standOn(h, p, CENTRE);
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(PLATFORM)), "the Gantry fits an Era I suit");
		h.runAfterDelay(GantryTimeline.FULL.total() + 6, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_4"), "the Mk IV is on");
			h.assertTrue(IronManEnergy.energy(p, "mark_4") >= 700f, "with the energy it was racked with");
			leave(h, p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ eject -> crate -> gantry

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void holdingShiftCEjectsTheSuitIntoACrate(GameTestHelper h) {
		// v0.17.7 (user): every Era I suit now leaves Shift+C to something else (Mk I / II / IV stand, Mk III folds, Mk V picks), so
		// the 3 s hold is checked on the Mk I: release cancels, a full hold takes the suit off and leaves it standing
		ServerPlayer p = tony(h);
		wear(p, "mark_1");
		IronManEnergy.setIntegrity(p, "mark_1", 0f); // even a wrecked suit ejects
		IronManEnergy.setEnergy(p, "mark_1", 400f);
		p.setShiftKeyDown(true);
		IronManEraOne.ejectKey(p, IronManSuits.MARK_1, true);
		h.assertTrue(EraOneEject.holding(p), "the hold started");
		IronManEraOne.ejectKey(p, IronManSuits.MARK_1, false);
		h.assertFalse(EraOneEject.holding(p), "released = cancelled");
		IronManEraOne.ejectKey(p, IronManSuits.MARK_1, true);
		h.runAfterDelay(EraOneEject.HOLD_TICKS / 2, () -> h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1"), "still on at 1.5 s"));
		h.succeedWhen(() -> {
			h.assertFalse(wearingAny(p), "the suit came off");
			h.assertFalse(h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.crate.StandingSuitEntity.class,
					p.getBoundingBox().inflate(8)).isEmpty(), "the empty suit stands");
			p.setShiftKeyDown(false);
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theCrateOnlyOpensInAGantry(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, "mark_1_v2");
		IronManEnergy.setIntegrity(p, "mark_1_v2", 420f);
		IronManEnergy.setEnergy(p, "mark_1_v2", 300f);
		ItemStack crate = ejectToItem(p);
		h.assertTrue(!crate.isEmpty() && !wearingAny(p), "ejected");
		ItemStack carried = findCrate(p);
		SuitCrateItem.applyWeight(p);
		MobEffectInstance slow = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		h.assertTrue(slow != null && slow.getAmplifier() == 0, "the crate is heavy: Slowness I");
		// off the Gantry: it does not open
		p.setItemInHand(InteractionHand.MAIN_HAND, carried.copy());
		carried.shrink(1);
		IronManItems.SUIT_CRATE.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(p.getMainHandItem().is(IronManItems.SUIT_CRATE) && !wearingAny(p), "nothing happens away from a Gantry");
		// (the refusal far from a Gantry is aCrateWillNotRackFarFromAGantry -- its own batch, no Gantry anywhere near)
		h.setBlock(PLATFORM, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(PLATFORM);
		be.bindTo(p.getUUID());
		IronManGantryV0154GameTests.floor(h, CENTRE);
		IronManGantryV0154GameTests.standOn(h, p, CENTRE);
		h.assertTrue(StarkGantry.beginEquipFromCrate(p, InteractionHand.MAIN_HAND), "on the Gantry floor the arms take the crate");
		h.assertTrue(p.getMainHandItem().isEmpty(), "the crate is used up");
		h.runAfterDelay(GantryTimeline.FULL.total() + 6, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1_v2"), "the crated Mk II is back on");
			h.assertTrue(IronManEnergy.integrity(p, "mark_1_v2") >= 420f && IronManEnergy.energy(p, "mark_1_v2") >= 300f,
					"with its integrity and energy");
			// eject again and rack it on the platform in range of this Gantry
			ItemStack again = ejectToItem(p);
			ItemStack held = findCrate(p);
			h.assertTrue(!again.isEmpty() && !held.isEmpty(), "ejected again");
			be.recheckGantry();
			h.assertTrue(SuitCrateItem.rackOn(p, be, held), "a Suit Platform in the Gantry's range racks the crate");
			h.assertTrue(be.pieceMask() == 15 && "mark_1_v2".equals(be.storedSuitId()) && findCrate(p).isEmpty(), "all four racked, crate gone");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "era1_platform_no_gantry")
	public void aCrateWillNotRackFarFromAGantry(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, "mark_v");
		ejectToItem(p);
		ItemStack crate = findCrate(p);
		h.setBlock(PLATFORM, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(PLATFORM);
		be.bindTo(p.getUUID());
		// a Gantry floor another test left standing nearby (the layout shifts as tests are added) would count: clear any in reach
		BlockPos at = h.absolutePos(PLATFORM);
		int reach = com.projecthero.mod.ironman.gantry.StarkGantry.RANGE + com.projecthero.mod.ironman.gantry.StarkGantry.HALF + 2;
		for (BlockPos bp : BlockPos.betweenClosed(at.offset(-reach, -6, -reach), at.offset(reach, 6, reach))) {
			if (h.getLevel().getBlockEntity(bp) instanceof com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity) {
				h.getLevel().setBlock(bp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
			}
		}
		h.assertFalse(SuitCrateItem.rackOn(p, be, crate), "no Gantry in range: refused");
		h.assertTrue(be.isEmptyPlatform() && !findCrate(p).isEmpty(), "nothing moved");
		for (ItemStack s : SuitCrateItem.pieces(crate)) {
			h.assertTrue(s.getItem() instanceof IronManArmorItem a && "mark_v".equals(a.suitId()), "the crate still holds the Mk V");
		}
		leave(h, p);
		h.succeed();
	}
}
