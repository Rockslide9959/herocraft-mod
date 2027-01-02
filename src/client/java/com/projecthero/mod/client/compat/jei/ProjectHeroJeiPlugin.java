package com.projecthero.mod.client.compat.jei;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.FabricatorRecipes;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.1 (user: "Gilded plating recipe doesnt show up on jei ... make sure all the crafting recipe materials do show up"):
 * JEI only knows vanilla recipe types, and every Stark Fabricator recipe (the Iron Man components -- Gilded Plating, the
 * plates, circuits, reactors, blueprints -- and the suit pieces) lives in code ({@link FabricatorRecipes}), so none of
 * them showed. This registers them as their own "Stark Fabricator" recipe category, with the Fabricator as the catalyst.
 * Loaded through the {@code jei_mod_plugin} entrypoint, so only when JEI is installed (the API is compile-only).
 */
public final class ProjectHeroJeiPlugin implements IModPlugin {
	public static final RecipeType<FabricationRecipe> FABRICATOR = RecipeType.create(ProjectHeroMod.MOD_ID, "stark_fabricator",
			FabricationRecipe.class);
	/** v0.18.11: what an Iron Man piece costs in raw materials (the Workbench makes the parts itself). */
	public static final RecipeType<StarkRawCategory.Raw> FABRICATOR_RAW = RecipeType.create(ProjectHeroMod.MOD_ID, "stark_workbench_raw",
			StarkRawCategory.Raw.class);

	@Override
	public ResourceLocation getPluginUid() {
		return ProjectHeroMod.id("jei_plugin");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		registration.addRecipeCategories(new StarkRawCategory(registration.getJeiHelpers().getGuiHelper()), new StarkFabricatorCategory(registration.getJeiHelpers().getGuiHelper()));
	}

	/** v0.18.11: the Stark Workbench screen -- "+" fills it, the armour at the end of its line opens these pages, R / U work on its icons. */
	@Override
	public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
		registration.addRecipeTransferHandler(new StarkWorkbenchJei.Transfer(registration.getTransferHelper()), FABRICATOR_RAW);
	}

	@Override
	public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
		registration.addGuiContainerHandler(com.projecthero.mod.client.gui.StarkWorkbenchScreen.class, new StarkWorkbenchJei.Areas());
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		registration.addRecipes(FABRICATOR, FabricatorRecipes.all());
		registration.addRecipes(FABRICATOR_RAW, StarkRawCategory.all());
		lootInfo(registration);
		com.projecthero.mod.client.prison.PrisonJei.info(registration); // v0.18.7: Supervillain Prison items
		superSoldierSerum(registration);
		// v0.18.7 Luffy: where the Gum-Gum Fruit is found and what it does
		// v0.18.7: the Energems (Dino Charge is its own power: no timer, rideable Zords, the Megazord)
		for (com.projecthero.mod.dinocharge.Energem e : com.projecthero.mod.dinocharge.Energem.values()) {
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.dinocharge.DinoChargeItems.energemOf(e)),
					net.minecraft.network.chat.Component.translatable("jei.projecthero.energem.info"));
		}
		if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("luffy")) { // v0.18.11: no info page while Luffy is held back
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.luffy.LuffyItems.GUM_GUM_FRUIT),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.gum_gum_fruit"));
		}
		// v0.18.11: Power Dampeners and Power Cuffs
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.dampener.Dampeners.SMALL_ITEM, com.projecthero.mod.dampener.Dampeners.LARGE_ITEM }) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable("projecthero.jei.power_dampener"));
		}
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.dampener.Dampeners.CUFFS, com.projecthero.mod.dampener.Dampeners.KEY }) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable("projecthero.jei.power_cuffs"));
		}
		// v0.18.7: the Sonar Compass -- Commander Varga's drop in the Sunken Submarine Pen
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.subpen.SubPenMod.SONAR_COMPASS),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.sonar_compass"));
		// v0.18.7 Asta: where the five-leaf grimoire is and who it opens for
		if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("asta")) { // v0.18.11: no info page while Asta is held back
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.asta.AstaItems.FIVE_LEAF_GRIMOIRE),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.five_leaf_grimoire"));
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.asta.AstaItems.GRIMOIRE_ALTAR_ITEM),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.five_leaf_grimoire"));
		}
		// v0.18.7 Arthur Pendragon: the Fate unlock order (stone -> Caliburn -> fragments in a lake -> Excalibur)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.arthur.ArthurItems.SWORD_IN_STONE_ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.sword_in_the_stone"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.arthur.ArthurItems.CALIBURN),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.caliburn"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.arthur.ArthurItems.CALIBURN_FRAGMENTS),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.caliburn_fragments"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.arthur.ArthurItems.EXCALIBUR),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.excalibur"));
		// v0.18.7: the way to Viltrum
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.space.viltrum.ViltrumItems.VILTRUMITE_PLATING),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.viltrumite_plating"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.space.viltrum.ViltrumItems.COORDINATE_FRAGMENT),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.coordinate_fragment"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.space.viltrum.ViltrumItems.VILTRUM_STAR_CHART),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.viltrum_star_chart"));
		// v0.18.11: the Viltrumite gear, and where the bosses' own things come from
		java.util.List<ItemStack> viltrumGear = new java.util.ArrayList<>();
		com.projecthero.mod.viltrumite.gear.ViltrumGear.armour().forEach(i -> viltrumGear.add(new ItemStack(i)));
		com.projecthero.mod.viltrumite.gear.ViltrumGear.weapons().forEach(i -> viltrumGear.add(new ItemStack(i)));
		registration.addItemStackInfo(viltrumGear, net.minecraft.network.chat.Component.translatable("projecthero.guide.viltrum_invasion.gear.body"));
		java.util.List<ItemStack> viltrumSpoils = new java.util.ArrayList<>();
		com.projecthero.mod.viltrumite.gear.ViltrumGear.TROPHIES.values().forEach(b -> viltrumSpoils.add(new ItemStack(b)));
		for (net.minecraft.world.item.Item i : java.util.List.of(com.projecthero.mod.viltrumite.gear.ViltrumGear.REGENT_CUIRASS,
				com.projecthero.mod.viltrumite.gear.ViltrumGear.BRAID_BLADE, com.projecthero.mod.viltrumite.gear.ViltrumGear.CONQUESTS_GAUNTLET)) {
			viltrumSpoils.add(new ItemStack(i));
		}
		registration.addItemStackInfo(viltrumSpoils, net.minecraft.network.chat.Component.translatable("projecthero.jei.viltrum_spoils"));
		// v0.18.2: the Mars Rover's parts and the Sandworm's things, with their Guidebook pages
		registration.addItemStackInfo(java.util.stream.Stream.of("rover_wheel", "rover_motor", "rover_battery", "rover_canopy", "rover_beacon").map(n -> new ItemStack(
				net.minecraft.core.registries.BuiltInRegistries.ITEM.get(com.projecthero.mod.ProjectHeroMod.id(n)))).toList(),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.space.mars_rover.body"));
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.space.mars.worm.MarsWorm.THUMPER_ITEM),
				new ItemStack(com.projecthero.mod.space.mars.worm.MarsWorm.TOOTH)), net.minecraft.network.chat.Component.translatable("projecthero.guide.space.sandworm.body"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.space.mars.worm.MarsWorm.BLADE),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.space.worm_blade.body"));
		registration.addItemStackInfo(java.util.stream.Stream.of("crimsonite_helmet", "crimsonite_chestplate", "crimsonite_leggings", "crimsonite_boots", "kharak_cleaver", "kharak_spear", "kharak_maul", "kharak_shield").map(i -> new ItemStack(
				net.minecraft.core.registries.BuiltInRegistries.ITEM.get(com.projecthero.mod.ProjectHeroMod.id(i)))).toList(),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.space.gladiator_gear.body"));
		// v0.17.7: Thor acquisition -- the Star Forge, the Living Branch, the Stormbreaker Head, the Destroyer's egg
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.thoracquire.ThorAcquire.STAR_FORGE_ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.star_forge"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.thoracquire.ThorAcquire.LIVING_BRANCH),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.living_branch"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.item.ModItems.UNFORGED_STORMBREAKER),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.stormbreaker_head"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.thoracquire.ThorAcquire.DESTROYER_SPAWN_EGG),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.destroyer"));
		// v0.17.7: the Spin revamp -- how to get it, and the new key layout on the ball itself
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.spin.quest.QuestItems.ENTRY_TICKET), // v0.18.2: the Steel Ball Run
				net.minecraft.network.chat.Component.translatable("projecthero.jei.steel_ball_run_ticket"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.spin.SpinItems.ZEPPELI_STEEL_BALLS),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.zeppeli_steel_balls"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.spin.SpinItems.STEEL_BALL),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.steel_ball"));
		// v0.17.7: Shazam acquisition -- the Wizard Shazam egg (creative / admin)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.shazam.journey.ShazamJourney.WIZARD_SPAWN_EGG),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.wizard_shazam"));
		// v0.17.5: the Omnitrix Data Fragment (Hero Vault loot; reveals a Master Control digit)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.omnitrix.item.OmnitrixItems.DATA_FRAGMENT),
				net.minecraft.network.chat.Component.translatable("item.projecthero.omnitrix_data_fragment.use"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.loot_found"));
		// v0.17.5 (user): the Target Dummy
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.targetdummy.TargetDummyMod.ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.devices.target_dummy.body"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.devices.target_dummy.stats"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.devices.target_dummy.controls"));
		// v0.17.7 Cyborg revamp: the Crude Mother Box (its crafting recipe shows on its own) -- what using it does
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.cyborg.item.CyborgItems.CRUDE_MOTHER_BOX),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.crude_mother_box"));
		powerArmourInfo(registration);
		// v0.17.5 (user): backpacks -- each tier's upgrade step plus how they work
		for (net.minecraft.world.item.Item i : com.projecthero.mod.backpack.BackpackMod.all()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable("projecthero.jei.backpack"),
					net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"));
		}
		// v0.17.5: the Falcon gear is a Secondary power (a suit you wear on top of your Primary): one info page for the four pieces
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.falcon.item.FalconItems.GOGGLES),
				new ItemStack(com.projecthero.mod.falcon.item.FalconItems.WING_PACK), new ItemStack(com.projecthero.mod.falcon.item.FalconItems.LEGGINGS),
				new ItemStack(com.projecthero.mod.falcon.item.FalconItems.BOOTS)),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.falcon_gear"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.falcon.stacking.body"));
	}

	/**
	 * v0.17.7: the Unrefined Super Soldier Serum is a special recipe (the potions are told apart by a component), which JEI's crafting
	 * category skips like vanilla's special recipes -- so a display-only shapeless copy of it (every Strength / Swiftness / Regeneration
	 * potion it takes cycling in its slot, the Golden Apple, the Glass Bottle) goes into the crafting category, plus an info page on
	 * both serums. The Furnace refinement is a plain smelting recipe and shows on its own.
	 */
	private static void superSoldierSerum(IRecipeRegistration registration) {
		net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> in = net.minecraft.core.NonNullList.create();
		for (java.util.List<ItemStack> slot : com.projecthero.mod.supersoldier.recipe.SuperSoldierSerumRecipe.displayIngredients()) {
			in.add(net.minecraft.world.item.crafting.Ingredient.of(slot.stream()));
		}
		net.minecraft.world.item.crafting.ShapelessRecipe shown = new net.minecraft.world.item.crafting.ShapelessRecipe("",
				net.minecraft.world.item.crafting.CraftingBookCategory.MISC,
				new ItemStack(com.projecthero.mod.supersoldier.item.SuperSoldierItems.UNREFINED_SERUM), in);
		registration.addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, java.util.List.of(
				new net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>(
						ProjectHeroMod.id("jei/unrefined_super_soldier_serum"), shown)));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.supersoldier.item.SuperSoldierItems.UNREFINED_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.unrefined_super_soldier_serum"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.supersoldier.item.SuperSoldierItems.REFINED_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.refined_super_soldier_serum"));
	}

	/** v0.18.2: the Dormant X-Gene, a special recipe like the Super Soldier Serum above. */
	private static void xGene(IRecipeRegistration registration) {
		net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> in = net.minecraft.core.NonNullList.create();
		for (java.util.List<ItemStack> slot : com.projecthero.mod.mutant.XGeneRecipe.displayIngredients()) {
			in.add(net.minecraft.world.item.crafting.Ingredient.of(slot.stream()));
		}
		ItemStack dormant = new ItemStack(com.projecthero.mod.mutant.XGene.DORMANT);
		registration.addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, java.util.List.of(
				new net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>(ProjectHeroMod.id("jei/dormant_x_gene"),
						new net.minecraft.world.item.crafting.ShapelessRecipe("", net.minecraft.world.item.crafting.CraftingBookCategory.MISC, dormant, in))));
		registration.addItemStackInfo(dormant, net.minecraft.network.chat.Component.translatable("projecthero.jei.dormant_x_gene"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.mutant.XGene.AWAKENED),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.awakened_x_gene"));
	}

	/** v0.17.5: JEI info pages for Power Armour -- the frames, platings, board, cores, charger and every module. */
	private static void powerArmourInfo(IRecipeRegistration registration) {
		for (com.projecthero.mod.powerarmour.ArmourTier t : com.projecthero.mod.powerarmour.ArmourTier.values()) {
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.frame(t)),
					net.minecraft.network.chat.Component.translatable("item.projecthero.power_armour_frame.tier_hint." + t.id()),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.power_armour"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.power_armour_upgrade"));
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.plating(t)),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.power_armour.getting_text"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.power_armour_upgrade"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.CIRCUIT_BOARD),
				net.minecraft.network.chat.Component.translatable("item.projecthero.redstone_circuit_board.hint"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.power_armour_upgrade"));
		for (com.projecthero.mod.powerarmour.CoreType c : com.projecthero.mod.powerarmour.CoreType.values()) {
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.core(c)),
					net.minecraft.network.chat.Component.translatable("item.projecthero." + c.id() + ".desc"),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.power_armour.cores_text"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.CHARGER_ITEM),
				net.minecraft.network.chat.Component.translatable("item.projecthero.core_charger.hint"));
		for (com.projecthero.mod.powerarmour.ModuleType m : com.projecthero.mod.powerarmour.ModuleType.values()) {
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.powerarmour.PowerArmourMod.module(m)),
					net.minecraft.network.chat.Component.translatable(m.translationKey() + ".desc"),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.power_armour.modules_text"));
		}
	}

	/** v0.17.5: JEI info pages for the loot framework's items (where they come from, what they do). */
	private static void lootInfo(IRecipeRegistration registration) {
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.loot.LootItems.SALVAGED_TECH,
				com.projecthero.mod.loot.LootItems.HERO_ALLOY_SCRAP, com.projecthero.mod.loot.LootItems.HERO_ALLOY_INGOT,
				com.projecthero.mod.loot.LootItems.VIBRANIUM_SHARD, com.projecthero.mod.loot.LootItems.CELESTIAL_CORE,
				com.projecthero.mod.loot.LootItems.DEEP_PEARL,
				com.projecthero.mod.loot.LootItems.ENERGY_CELL, com.projecthero.mod.loot.LootItems.COOLDOWN_STIM,
				com.projecthero.mod.loot.LootItems.SUIT_REPAIR_KIT, com.projecthero.mod.loot.LootItems.MED_KIT }) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.loot_found"));
		}
		java.util.List<ItemStack> vaults = new java.util.ArrayList<>();
		for (int t = 1; t <= 4; t++) {
			vaults.add(com.projecthero.mod.loot.LootItems.vaultStack(t));
		}
		registration.addItemStackInfo(vaults, net.minecraft.network.chat.Component.translatable("projecthero.guide.loot.vaults.body"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.finds_where"), // v0.17.5 Tier 1 Finds
				net.minecraft.network.chat.Component.translatable("projecthero.guide.loot.deep.body")); // v0.18.7 underwater dungeons
		java.util.List<ItemStack> locators = new java.util.ArrayList<>();
		for (int t = 2; t <= 4; t++) {
			locators.add(com.projecthero.mod.loot.LocatorItem.forTier(t));
		}
		registration.addItemStackInfo(locators, net.minecraft.network.chat.Component.translatable("projecthero.guide.loot.locators.body"));
		// v0.17.5: gear tiers I-IV -- each item's own hint plus where gear comes from
		for (net.minecraft.world.item.Item i : com.projecthero.mod.gear.GearItems.all()) {
			String hint = i instanceof com.projecthero.mod.gear.GearArmorItem g ? "projecthero.gear.set." + g.set() + ".hint" : i.getDescriptionId() + ".hint";
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(hint),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.gear"));
		}
		// v0.17.5: the Symbiote host's suit pieces -- how to recolour them
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.HELMET),
				new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.CHESTPLATE),
				new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.LEGGINGS),
				new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.BOOTS)),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.symbiote_host_suit"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.symbiote_host_moves")); // v0.17.5: moveset v2
		// v0.18.11: a filled vial -- the trial in your own mind, and what losing it means
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.SYMBIOTE_VIAL_FILLED),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.symbiote_vial"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.symbiote_vial2"));
		// v0.17.7: the crafted Black Panther Necklace -- the whole suit (its recipe shows in the crafting category on its own)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.blackpanther.item.BlackPantherItems.NECKLACE),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.black_panther_necklace"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.black_panther_necklace2"));
		// v0.18.11: Doom's Armour -- the shard forges the mask, lava heats it, putting it on is the power; spare shards are ranks
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.doomarmour.item.DoomArmourItems.MASK),
				new ItemStack(com.projecthero.mod.doomarmour.item.DoomArmourItems.MASK_BURNING), new ItemStack(com.projecthero.mod.doctordoom.DoomItems.SHARD)),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.doom_armour.origin.body"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.doom_armour.ranks.body"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.viltrumite.ViltrumiteMod.VILTRUMITE_BLOOD),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.viltrumite.getting_text")); // v0.18.11
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.shangchi.item.TenRingsItem.TEN_RINGS),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.shang_chi.rings_text")); // v0.18.11
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.HEADBAND), new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.JACKET),
				new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.TROUSERS), new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.SHOES),
				new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.FILM_TOP), new ItemStack(com.projecthero.mod.shangchi.item.ShangOutfitItem.FILM_TROUSERS)),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.shang_chi.outfit_text"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.shang_chi.getting_text"));
		// v0.17.7: the soup -> Bast's Blessing -> sleep -> the Ancestral Plane's test
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.blackpanther.item.BlackPantherItems.SOUP),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.heart_shaped_herb_soup"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.heart_shaped_herb_soup2"));
		// v0.18.2: Wolverine -- bone claws first, then the chamber
		xGene(registration);
		// v0.18.7: Saiyan Blood -- its recipe page is the example layout (a ShapedRecipe underneath); the note says the ring is any order, and the trial
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.saiyan.item.SaiyanItems.SAIYAN_BLOOD),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.saiyan_blood"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.saiyan_blood.trial"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.item.WolverineItems.ADAMANTIUM_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.liquid_adamantium"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.adamantium_chamber"));
		// v0.18.7: the Ghost Galleon Wreck -- its reward, the puzzle page and its blocks
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ghostgalleon.GalleonItems.CURSED_DOUBLOON),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.galleon.doubloon"), net.minecraft.network.chat.Component.translatable("projecthero.guide.galleon.reward"));
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.ghostgalleon.GalleonItems.LOG_PAGE),
				new ItemStack(com.projecthero.mod.ghostgalleon.GalleonBlocks.CAPTAINS_LOCK_ITEM), new ItemStack(com.projecthero.mod.ghostgalleon.GalleonBlocks.BARNACLED_GATE_ITEM)),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.galleon.puzzle"));
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.ghostgalleon.GalleonBlocks.ROTTED_DECK_ITEM),
				new ItemStack(com.projecthero.mod.ghostgalleon.GalleonBlocks.LOOSE_CANNON_ITEM)), net.minecraft.network.chat.Component.translatable("projecthero.guide.galleon.traps"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ghostgalleon.GalleonBlocks.FALSE_HULL_ITEM), net.minecraft.network.chat.Component.translatable("projecthero.guide.galleon.secret"));
		// v0.17.5: the villain-hideout artifacts and the core
		for (com.projecthero.mod.hideout.HideoutFaction f : com.projecthero.mod.hideout.HideoutFaction.values()) {
			net.minecraft.world.item.Item artifact = switch (f) {
				case KINGPIN -> com.projecthero.mod.hideout.item.HideoutItems.GILDED_CANE;
				case ULTRON -> com.projecthero.mod.hideout.item.HideoutItems.CORTEX_SHARD;
				case APOKOLIPS -> com.projecthero.mod.hideout.item.HideoutItems.MOTHER_BOX_FRAGMENT;
				case SYMBIOTE -> com.projecthero.mod.hideout.item.HideoutItems.HIVE_HEART;
				case FROST -> com.projecthero.mod.hideout.item.HideoutItems.FROSTBRAND;
				case GRAVE -> com.projecthero.mod.hideout.item.HideoutItems.GRAVECALLER_BELL;
				case CARNAGE -> com.projecthero.mod.hideout.item.HideoutItems.BROOD_FANG;
				case OATH -> com.projecthero.mod.hideout.item.HideoutItems.OATH_SIGIL;
			};
			registration.addItemStackInfo(new ItemStack(artifact),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.hideouts.a." + f.getSerializedName()),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.hideouts.artifacts.body"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.hideout.block.HideoutBlocks.CORE_ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.hideouts.clearing.body"));
		// v0.17.7: the new hideout blocks (ballista, Carnage's biomass and egg walls)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.hideout.block.HideoutBlocks.BALLISTA_ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.oath_ballista"));
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.hideout.block.HideoutBlocks.CRIMSON_BIOMASS_ITEM),
				new ItemStack(com.projecthero.mod.hideout.block.HideoutBlocks.CRIMSON_EGG_ITEM)),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.crimson_biomass"));
		// v0.18.7: the Coral Temple of the Tide -- the Tide Charm and the temple blocks you can carry off
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.coraltemple.CoralTempleMod.TIDE_CHARM),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.hideouts.coral_temple.reward.body"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.coraltemple.block.CoralTempleBlocks.TIDE_SHRINE_ITEM), net.minecraft.network.chat.Component.translatable("projecthero.jei.tide_shrine"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.coraltemple.block.CoralTempleBlocks.SPIKE_CORAL_ITEM), net.minecraft.network.chat.Component.translatable("projecthero.jei.spike_coral"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.coraltemple.block.CoralTempleBlocks.URCHIN_TRAP_ITEM), net.minecraft.network.chat.Component.translatable("projecthero.jei.urchin_trap"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.coraltemple.block.CoralTempleBlocks.TIDE_WHEEL_ITEM), net.minecraft.network.chat.Component.translatable("projecthero.jei.tide_wheel"));
		// v0.17.7 Blast Door + Keycard (v0.18.7: the rest of the alarm blocks are gone from JEI with the alarm)
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.alarm.block.AlarmBlocks.BLAST_DOOR_ITEM,
				com.projecthero.mod.alarm.AlarmKeycards.KEYCARD }) {
			registration.addItemStackInfo(new ItemStack(i),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.alarm." + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath()));
		}
		// v0.17.5: The Vault (Tier 4) -- its three artifacts and its blocks
		for (net.minecraft.world.item.Item i : com.projecthero.mod.vaultdungeon.item.VaultItems.all()) {
			registration.addItemStackInfo(new ItemStack(i),
					net.minecraft.network.chat.Component.translatable("projecthero.guide.hideouts.vault.a." + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath()),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.vault_artifact"));
		}
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.vaultdungeon.block.VaultBlocks.TURRET_ITEM,
				com.projecthero.mod.vaultdungeon.block.VaultBlocks.ALARM_ITEM, com.projecthero.mod.vaultdungeon.block.VaultBlocks.CONSOLE_ITEM,
				com.projecthero.mod.vaultdungeon.block.VaultBlocks.TRACK_ITEM,
				// v0.17.7: the security field, the cell-block breaker, the Tier 2 sites' ward stone
				com.projecthero.mod.vaultdungeon.block.VaultBlocks.BARRIER_ITEM, com.projecthero.mod.vaultdungeon.block.VaultBlocks.BREAKER_ITEM }) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"));
		}
		// v0.17.7: the Sky Fortress -- the pass, the parachute, Kestrel's Thruster and its blocks
		for (net.minecraft.world.item.Item i : com.projecthero.mod.skyfortress.item.SkyFortressItems.all()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.sky_fortress"));
		}
		for (net.minecraft.world.item.Item i : com.projecthero.mod.skyfortress.block.SkyFortressBlocks.all()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.sky_fortress"));
		}
		// v0.17.7: the Ancient Temple -- its blocks, the four weights and the Bound King's Ankh
		for (net.minecraft.world.item.Item i : com.projecthero.mod.temple.block.TempleBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.temple"));
		}
		for (net.minecraft.world.item.Item i : com.projecthero.mod.temple.item.TempleItems.weights()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable("item.projecthero.temple_weight.hint",
					com.projecthero.mod.temple.block.WeightAltarBlockEntity.TARGET), net.minecraft.network.chat.Component.translatable("projecthero.jei.temple"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.temple.item.TempleItems.BOUND_KINGS_ANKH),
				net.minecraft.network.chat.Component.translatable("item.projecthero.bound_kings_ankh.hint"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.temple"));
		// v0.18.7: the Kree Warship -- its blocks, the Power Cell, the rifle and the Starforce Warhammer
		for (net.minecraft.world.item.Item i : com.projecthero.mod.kree.block.KreeBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.kree_warship"));
		}
		for (net.minecraft.world.item.Item i : com.projecthero.mod.kree.item.KreeItems.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.kree_warship"));
		}
		// v0.18.7: the Abyssal Research Rig -- its puzzle, trap and vault blocks and the Harpoon Launcher
		for (net.minecraft.world.item.Item i : com.projecthero.mod.abyssalrig.block.RigBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.abyssal_rig"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.abyssalrig.item.RigItems.ABYSSAL_HARPOON),
				net.minecraft.network.chat.Component.translatable("item.projecthero.abyssal_harpoon.hint"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.abyssal_rig"));
		// v0.18.7: Leviathan's Graveyard -- its blocks and its relic, the Leviathan's Heart
		for (net.minecraft.world.item.Item i : com.projecthero.mod.leviathan.block.LeviathanBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.leviathan_graveyard"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.leviathan.item.LeviathanItems.LEVIATHAN_HEART),
				net.minecraft.network.chat.Component.translatable("item.projecthero.leviathan_heart.hint"),
				net.minecraft.network.chat.Component.translatable("item.projecthero.leviathan_heart.use"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.leviathan_graveyard"));
		// v0.18.7: the Sunken Atlantean City -- its blocks and the Crown of the Deep
		for (net.minecraft.world.item.Item i : com.projecthero.mod.atlantis.block.AtlantisBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.atlantis"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.atlantis.item.AtlantisItems.CROWN_OF_THE_DEEP),
				net.minecraft.network.chat.Component.translatable("item.projecthero.crown_of_the_deep.hint"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.atlantis"));
		// v0.18.7: Mephisto's Hell Gate -- its blocks and its two rewards
		for (net.minecraft.world.item.Item i : com.projecthero.mod.hellgate.block.HellGateBlocks.infoItems()) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.hellgate"));
		}
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.hellgate.item.HellGateItems.CHAIN_OF_DAMNATION,
				com.projecthero.mod.hellgate.item.HellGateItems.TORN_CONTRACT }) {
			registration.addItemStackInfo(new ItemStack(i), net.minecraft.network.chat.Component.translatable(i.getDescriptionId() + ".hint"),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.hellgate"));
		}
		// v0.17.5: Sentry -- the essence (only from The Vault's O.X.E. vat), the serum made with it, and the vat itself
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.sentry.item.SentryItems.SENTRY_ESSENCE),
				net.minecraft.network.chat.Component.translatable("item.projecthero.sentry_essence.hint"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.sentry.item.SentryItems.SENTRY_SERUM),
				net.minecraft.network.chat.Component.translatable("item.projecthero.sentry_serum.hint"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.sentry.block.SentryBlocks.SERUM_VAT_ITEM),
				net.minecraft.network.chat.Component.translatable("block.projecthero.oxe_serum_vat.hint"));
		// v0.17.5: the Captain America Battle Suit (the top's shield slot: N, right-click to block, C throws from it)
		registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.COWL),
				new ItemStack(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.TOP),
				new ItemStack(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.TROUSERS),
				new ItemStack(com.projecthero.mod.supersoldier.item.CapBattleSuitItem.BOOTS)),
				net.minecraft.network.chat.Component.translatable("item.projecthero.cap_battle_suit.hint"),
				net.minecraft.network.chat.Component.translatable("projecthero.guide.super_soldier.battle_suit.body"));
		// v0.17.7 (user): the Stark attache case the Mk III Classic folds into (Shift+C) and unfolds from (right-click)
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.STARK_ATTACHE),
				net.minecraft.network.chat.Component.translatable("item.projecthero.stark_attache.jei"));
		// v0.17.7 (user): the Mk VII Silver Centurion's own moveset -- one info page for its four pieces
		java.util.List<ItemStack> centurion = new java.util.ArrayList<>();
		for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				centurion.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_6", t)));
			}
		}
		registration.addItemStackInfo(centurion, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_6"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_6.modules"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_6.sentry"));
		// v0.17.7 Mk VI round (user): the Mk VI's moveset, its Sentry Mode / Suitcase picker and its Renaissance Armor look
		java.util.List<ItemStack> mk6 = new java.util.ArrayList<>();
		for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				mk6.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_2", t)));
			}
		}
		registration.addItemStackInfo(mk6, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_2"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_2.picker"));
		// v0.17.7 (user): the Mk VIII Space armour's own moveset -- one info page for its four pieces
		java.util.List<ItemStack> space = new java.util.ArrayList<>();
		for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				space.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_vii", t)));
			}
		}
		registration.addItemStackInfo(space, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_vii"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_vii.wheel"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_vii.passives"));
		// v0.17.7 (user): the Subdermal Micro-Repeaters gear
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.MICRO_REPEATERS),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.micro_repeaters"));
		// v0.18.11 (user): the House Party Protocol gear
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.HOUSE_PARTY_PROTOCOL),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.house_party_protocol"));
		// v0.17.7 (user): the Mk IX Inferno's own moveset -- one info page for its four pieces
		java.util.List<ItemStack> inferno = new java.util.ArrayList<>();
		for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				inferno.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_9", t)));
			}
		}
		registration.addItemStackInfo(inferno, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_9"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_9.heat"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_9.passives"));
		// v0.18.11 Era III: one info page per Sentry Age suit (moves, Sentry Mode + the C call), one for the two new parts
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) {
			for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
				java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
				for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
					if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
						pieces.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor(id, t)));
					}
				}
				registration.addItemStackInfo(pieces, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_" + id),
						net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_" + id + ".sentry"),
						net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_era3.call"));
			}
			registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.HULKBUSTER_2_UPLINK),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.hulkbuster_2_uplink"));
			registration.addItemStackInfo(java.util.List.of(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.ARC_REACTOR_MK3),
					new ItemStack(com.projecthero.mod.ironman.item.IronManItems.AI_CORE)),
					net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_era3.parts"));
		}
		// v0.18.11 Era IV: one info page per suit, one for the canister
		for (String id : com.projecthero.mod.ironman.suit.EraFour.SUITS) {
			java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
			for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
				if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
					pieces.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor(id, t)));
				}
			}
			registration.addItemStackInfo(pieces, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_" + id),
					net.minecraft.network.chat.Component.translatable(
							com.projecthero.mod.ironman.suit.EraFour.nano(id) ? "projecthero.jei.ironman_era4" : "projecthero.jei.ironman_era3.call"));
		}
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.NANITE_CANISTER),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.nanite_canister"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.EXTREMIS_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.extremis_serum"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.ENDO_SYM_SUIT),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.endo_sym_suit"));
		// v0.17.7 (user-approved): the Hulkbuster's own moveset and its six parts / Veronica pods
		java.util.List<ItemStack> buster = new java.util.ArrayList<>();
		for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				buster.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_8", t)));
			}
		}
		registration.addItemStackInfo(buster, net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_8"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_8.parts"),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_mark_8.pods"));
		// v0.17.7 (user, one armour system): every suit's armour, Resistance and integrity, read off its definition
		for (com.projecthero.mod.ironman.suit.IronManSuit suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
			if (com.projecthero.mod.ironman.suit.EraThree.hidden(suit.id())) {
				continue; // v0.18.11: Era III held back
			}
			java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
			for (net.minecraft.world.item.ArmorItem.Type t : net.minecraft.world.item.ArmorItem.Type.values()) {
				if (t != net.minecraft.world.item.ArmorItem.Type.BODY && suit.armor(t) != null) {
					pieces.add(new ItemStack(suit.armor(t)));
				}
			}
			if (pieces.isEmpty()) {
				continue;
			}
			int[] at = com.projecthero.mod.ironman.ui.IronManComicText.armourTotals(suit);
			String integrity = String.valueOf(Math.round(suit.maxIntegrity()));
			registration.addItemStackInfo(pieces, suit.mirrorsDamage()
					? net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_armour",
							net.minecraft.network.chat.Component.translatable(suit.nameKey()), at[0], at[1],
							com.projecthero.mod.ironman.ui.IronManComicText.roman(suit.resistanceAmplifier() + 1),
							com.projecthero.mod.ironman.suit.SuitDefence.percent(suit.resistanceAmplifier() + 1), integrity)
					: net.minecraft.network.chat.Component.translatable("projecthero.jei.ironman_armour_shield",
							net.minecraft.network.chat.Component.translatable(suit.nameKey()), at[0], at[1], integrity));
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		registration.addRecipeCatalyst(new ItemStack(IronManBlocks.STARK_FABRICATOR_ITEM), FABRICATOR_RAW, FABRICATOR);
	}

	/** JEI's runtime once it is up (null without JEI) -- for opening a recipe page from our own screens / harnesses. */
	public static mezz.jei.api.runtime.IJeiRuntime runtime;

	@Override
	public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime jeiRuntime) {
		runtime = jeiRuntime;
		// v0.17.7: the Black Panther's legacy suit items (the four armour pieces of the first v0.17.7 build, the Panther Habit) have
		// no recipe and turn into the necklace -- they stay out of JEI's list
		java.util.List<ItemStack> legacy = new java.util.ArrayList<>();
		for (net.minecraft.world.item.Item i : com.projecthero.mod.blackpanther.item.BlackPantherItems.legacyItems()) {
			legacy.add(new ItemStack(i));
		}
		// v0.17.7 (user): the retired Iron Man portable-form items (old saves only: they turn back into their armour)
		for (net.minecraft.world.item.Item i : com.projecthero.mod.ironman.item.IronManItems.retiredFormItems()) {
			legacy.add(new ItemStack(i));
		}
		com.projecthero.mod.ironman.item.IronManItems.retiredLeviathanItems().forEach(i -> legacy.add(new ItemStack(i))); // v0.18.11
		// v0.18.7: the dead alarm blocks (old worlds only) and the retired site ward stone
		for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.alarm.block.AlarmBlocks.PANEL_ITEM,
				com.projecthero.mod.alarm.block.AlarmBlocks.LAMP_ITEM, com.projecthero.mod.alarm.block.AlarmBlocks.CAMERA_ITEM,
				com.projecthero.mod.alarm.block.AlarmBlocks.LASER_ITEM, com.projecthero.mod.alarm.block.AlarmBlocks.SPAWN_POINT_ITEM,
				com.projecthero.mod.loot.sites.SiteUpgrade.WARD_ITEM }) {
			legacy.add(new ItemStack(i));
		}
		jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, legacy);
		java.util.List<ItemStack> heldBack = new java.util.ArrayList<>(com.projecthero.mod.hero.ReleaseGate.hiddenItems());
		heldBack.addAll(com.projecthero.mod.hero.ReleaseGate.hiddenFeatureItems()); // v0.18.7: Doctor Doom, the Viltrumites
		if (!heldBack.isEmpty()) {
			// v0.18.2: the items of powers held back from this release (ReleaseGate)
			jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, heldBack);
		}
		if (!com.projecthero.mod.omnitrix.OmnitrixFeature.enabled()) {
			// v0.17.1: the Omnitrix is not public yet -- its items stay out of JEI's list
			java.util.List<ItemStack> hidden = new java.util.ArrayList<>();
			for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] { com.projecthero.mod.omnitrix.item.OmnitrixItems.OMNITRIX,
					com.projecthero.mod.omnitrix.item.OmnitrixItems.METEOR_SCANNER, com.projecthero.mod.omnitrix.item.OmnitrixItems.PLUMBER_ALLOY,
					com.projecthero.mod.omnitrix.item.OmnitrixItems.CONTAINMENT_CORE, com.projecthero.mod.omnitrix.pod.OmnitrixPodBlocks.POD_ITEM,
					com.projecthero.mod.omnitrix.item.OmnitrixItems.RECALIBRATION_CHIP, com.projecthero.mod.omnitrix.item.OmnitrixItems.RECALIBRATED_OMNITRIX,
					com.projecthero.mod.omnitrix.item.OmnitrixItems.DATA_FRAGMENT }) {
				hidden.add(new ItemStack(i));
			}
			jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, hidden);
		}
	}

	@Override
	public void onRuntimeUnavailable() {
		runtime = null;
	}
}
