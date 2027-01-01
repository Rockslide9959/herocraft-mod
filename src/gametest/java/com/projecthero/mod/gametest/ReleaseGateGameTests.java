package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaGrimoire;
import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.asta.data.AstaAttachments;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.temple.DinoTempleStructure;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.guide.HeroPackGuide;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.LuffyItems;
import com.projecthero.mod.luffy.data.LuffyAttachments;
import com.projecthero.mod.luffy.data.LuffyState;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.rogue.Rogue;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.18.7 (user: "Unhide them for everyone" -- testers install the Drive jar with no preview file): Rogue, Gambit, Adam Warlock,
 * Arthur Pendragon and the five Dino Charge Rangers, held back by {@link ReleaseGate} in v0.18.2-v0.18.6, are reachable in every
 * install. Each check forces the gate OFF (a public install: no {@code config/projecthero-preview.txt}, not the dev environment)
 * within one synchronous block and asserts the five can still be granted, rolled by the X-Gene, crafted, found in the world, the
 * Guidebook, the creative tab and JEI. Since 2027-01-01 only Asta and Luffy are held back ({@code onlyAstaAndLuffyAreHeldBack}).
 */
public class ReleaseGateGameTests implements FabricGameTest {
	private static final List<String> SHIPPED = List.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	/** 2026-12-25 (user: "dont make ant man held back anymore please"): Ant-Man is open in a public install. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void antManIsPublic(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.assertFalse(ReleaseGate.HELD_GUIDE_KEYS.contains("projecthero.guide.ant_man"), "Ant-Man's chapter is not held back");
		helper.assertTrue(level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("projecthero", "pym_workbench")).isPresent(),
				"the Pym Workbench recipe loads");
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		ReleaseGate.forceForTests(false);
		try {
			helper.assertFalse(HeroPackGuide.hidden(HeroPackGuide.antManChapterIndex()), "the Ant-Man chapter shows with the gate off");
			helper.assertTrue(ReleaseGate.hiddenFeatureItems().stream().noneMatch(s -> s.is(com.projecthero.mod.antman.AntManItems.PYM_WORKBENCH_ITEM)),
					"JEI keeps the Pym Workbench");
			List<ItemStack> shown = tabContents(params);
			helper.assertTrue(shown.stream().anyMatch(s -> s.is(com.projecthero.mod.antman.AntManItems.PYM_WORKBENCH_ITEM)),
					"the Pym Workbench is in the creative tab with the gate off");
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedPowersAreGrantableWithoutThePreviewFile(GameTestHelper helper) {
		for (String k : SHIPPED) {
			helper.assertFalse(ReleaseGate.HELD_HERO_KEYS.contains(k), k + " is not held back: " + ReleaseGate.HELD_HERO_KEYS);
		}
		for (String k : List.of("projecthero.guide.rogue", "projecthero.guide.gambit", "projecthero.guide.adam_warlock", "projecthero.guide.arthur",
				"projecthero.guide.dino_charge")) {
			helper.assertFalse(ReleaseGate.HELD_GUIDE_KEYS.contains(k), k + " is not held back: " + ReleaseGate.HELD_GUIDE_KEYS);
		}
		ReleaseGate.forceForTests(false);
		try {
			for (String key : SHIPPED) {
				helper.assertFalse(ReleaseGate.hidesHero(key), key + " is not hidden with the gate off");
			}
			ServerPlayer r = player(helper);
			helper.assertTrue(Rogue.grant(r), "Rogue.grant works with the gate off");
			Rogue.revoke(r);
			ServerPlayer g = player(helper);
			helper.assertTrue(Gambit.grant(g), "Gambit.grant works with the gate off");
			Gambit.revoke(g);
			ServerPlayer a = player(helper);
			helper.assertTrue(AdamWarlock.grant(a), "AdamWarlock.grant works with the gate off");
			AdamWarlock.revoke(a);
			ServerPlayer k = player(helper);
			helper.assertTrue(Arthur.grant(k), "Arthur.grant works with the gate off");
			Arthur.revoke(k);
			ServerPlayer d = player(helper);
			helper.assertTrue(Rangers.grant(d, Energem.values()[0]), "an Energem grants its Ranger with the gate off");
			Rangers.revoke(d);
			List<String> pool = Mutants.candidates(player(helper)).stream().map(Mutants.Mutant::key).toList();
			helper.assertTrue(pool.contains("rogue") && pool.contains("gambit"), "the X-Gene pool has Rogue and Gambit: " + pool);
			helper.assertTrue(DinoTempleStructure.generates(), "Dino Charge Temples generate with the gate off");
			helper.assertTrue(ArthurItems.stoneGenerates(), "the Sword in the Stone generates with the gate off");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedRecipesHaveNoPreviewCondition(GameTestHelper helper) {
		for (String path : List.of("rogue_suit_boots", "rogue_suit_chestplate", "rogue_suit_helmet", "rogue_suit_leggings",
				"gambit_suit_boots", "gambit_suit_chestplate", "gambit_suit_helmet", "gambit_suit_leggings", "sovereign_birthing_pod")) {
			helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id(path)).isPresent(), path + " loads");
			String file = "/data/projecthero/recipe/" + path + ".json";
			try (java.io.InputStream in = ReleaseGateGameTests.class.getResourceAsStream(file)) {
				helper.assertTrue(in != null, file + " is in the jar");
				String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
				helper.assertFalse(json.contains("projecthero:preview_enabled"), file + " loads in every install (no preview_enabled)");
			} catch (java.io.IOException e) {
				helper.fail(file + ": " + e);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedChaptersStayInTheGuidebook(GameTestHelper helper) {
		int[] chapters = { HeroPackGuide.rogueChapterIndex(), HeroPackGuide.gambitChapterIndex(), HeroPackGuide.adamWarlockChapterIndex(),
				HeroPackGuide.arthurChapterIndex(), HeroPackGuide.dinoChargeChapterIndex() };
		ReleaseGate.forceForTests(false);
		try {
			for (int ch : chapters) {
				String title = HeroPackGuide.chapters().get(ch).title().getString();
				helper.assertFalse(HeroPackGuide.hidden(ch), title + " shows with the gate off");
				boolean linked = false;
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						linked |= !e.isHeading() && e.chapterIndex() == ch;
					}
				}
				helper.assertTrue(linked, title + " is linked from a category page");
				helper.assertTrue(HeroPackGuide.search(title).stream().anyMatch(h -> h.chapter() == ch), "searching \"" + title + "\" finds it");
			}
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedItemsStayInJeiAndTheCreativeTabs(GameTestHelper helper) {
		// every gate-able power's items are public, except Asta's and Luffy's (2027-01-01, astaAndLuffyShowNowhereInAPublicInstall)
		List<ItemStack> items = new ArrayList<>(ReleaseGate.gatedItems());
		items.removeIf(s -> s.is(AstaItems.FIVE_LEAF_GRIMOIRE) || s.is(AstaItems.GRIMOIRE_ALTAR_ITEM) || AstaItems.isSword(s) || s.is(LuffyItems.GUM_GUM_FRUIT));
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.EXCALIBUR)), "Excalibur is one of the five's items");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.dinocharge.DinoChargeItems.RED_ENERGEM)), "so are the Energems");
		ServerLevel level = helper.getLevel();
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		ReleaseGate.forceForTests(false);
		try {
			List<ItemStack> hidden = ReleaseGate.hiddenItems();
			List<ItemStack> shown = tabContents(params);
			for (ItemStack it : items) {
				helper.assertTrue(hidden.stream().noneMatch(s -> s.is(it.getItem())), it.getItem() + " stays in JEI with the gate off");
				helper.assertTrue(shown.stream().anyMatch(s -> s.is(it.getItem())), it.getItem() + " is in a creative tab with the gate off");
			}
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	/**
	 * 2026-12-25 (user: "make sure nothing is held back but dont release the update yet please"): Doctor Doom and the Viltrumites
	 * were held back (v0.18.7) and are public now. With the gate off (a public install) the features don't
	 * hide, Viltrum is in the sky, nothing leaves JEI or the creative tabs and every chapter shows.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void doomAndViltrumitesArePublic(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int[] chapters = { HeroPackGuide.doctorDoomChapterIndex(), HeroPackGuide.viltrumInvasionChapterIndex() };
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		List<ItemStack> eventItems = ReleaseGate.featureItems();
		helper.assertTrue(level.getRecipeManager().byKey(ProjectHeroMod.id("viltrum_star_chart")).isPresent(), "the Star Chart recipe loads");
		ReleaseGate.forceForTests(false);
		try {
			helper.assertFalse(ReleaseGate.hidesFeature(ReleaseGate.DOCTOR_DOOM) || ReleaseGate.hidesFeature(ReleaseGate.VILTRUMITES),
					"neither feature hides with the gate off");
			helper.assertFalse(com.projecthero.mod.doctordoom.DoctorDoom.held() || com.projecthero.mod.viltrumite.ViltrumiteMod.held(), "neither is held");
			helper.assertTrue(com.projecthero.mod.space.SpaceBodies.present().contains(com.projecthero.mod.space.SpaceBodies.VILTRUM), "Viltrum is in the sky");
			helper.assertTrue(ReleaseGate.hiddenFeatureItems().isEmpty(), "JEI hides nothing");
			List<ItemStack> shown = tabContents(params);
			for (ItemStack it : eventItems) {
				helper.assertTrue(shown.stream().anyMatch(s -> s.is(it.getItem())), it.getItem() + " is in the creative tabs");
			}
			for (int ch : chapters) {
				helper.assertFalse(HeroPackGuide.hidden(ch), "chapter " + ch + " shows");
			}
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	/**
	 * 2027-01-01 (user: "Release the update but dont include asta and luffy in the update please"): in a public install both are out of
	 * reach, and a player who already has either power has it sleeping with the save untouched, however an admin command or his own
	 * join, tick and death treat him. With the gate open again it is back as it was.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void astaAndLuffySleepInAPublicInstall(GameTestHelper helper) {
		ServerPlayer asta = player(helper);
		AstaState as = new AstaState();
		as.hasPower = true;
		as.form = AstaForm.DEVIL_UNION.ordinal();
		as.orbForm = AstaForm.BLACK_FULL.ordinal();
		as.orbAt = 1L;
		as.flying = true;
		as.kills = 77;
		asta.setAttached(AstaAttachments.STATE, as);
		asta.getInventory().setItem(3, new ItemStack(AstaItems.DEMON_SLAYER));
		ServerPlayer luffy = player(helper);
		LuffyState ls = new LuffyState();
		ls.hasPower = true;
		ls.ateFruit = true;
		ls.gear3 = true;
		ls.flying = true;
		ls.gear = LuffyGear.GEAR5.ordinal();
		luffy.setAttached(LuffyAttachments.STATE, ls);
		ServerPlayer fresh = player(helper);
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hidesHero("asta") && ReleaseGate.hidesHero("luffy"), "both are held back with the gate off");
			// asleep: no power, no form, no orb, no flight, no pose or HUD (they all ask peek)
			helper.assertTrue(Asta.peek(asta) == null && !Asta.hasPower(asta) && Asta.form(asta) == AstaForm.BASE && !Asta.orbing(asta)
					&& !Asta.isFlying(asta), "Asta sleeps: no form, no orb, no flight");
			helper.assertTrue(Luffy.peek(luffy) == null && !Luffy.hasPower(luffy) && Luffy.gear(luffy) == LuffyGear.BASE && !Luffy.flying(luffy),
					"Luffy sleeps: no Gear, no flight");
			helper.assertFalse(HeroTiers.holdsHero(asta, "asta") || HeroTiers.holdsHero(luffy, "luffy"), "neither counts as a held power");
			// a flight saved in the air doesn't stay as free flight
			for (ServerPlayer p : List.of(asta, luffy)) {
				p.getAbilities().mayfly = true;
				p.getAbilities().flying = true;
			}
			Asta.onPlayerJoin(asta);
			Luffy.onJoin(luffy);
			helper.assertFalse(asta.getAbilities().mayfly || asta.getAbilities().flying || luffy.getAbilities().mayfly || luffy.getAbilities().flying,
					"the saved flight is gone after joining");
			// his sword goes back into the grimoire
			asta.tickCount = 20;
			Asta.tick(asta);
			Luffy.tick(luffy);
			helper.assertTrue(Asta.swordCount(asta) == 0, "no anti-magic sword stays in his inventory");
			// death, an admin's remove: the save stays
			Asta.onPlayerRespawn(asta);
			Luffy.onRespawn(luffy);
			Asta.revoke(asta);
			Luffy.revoke(luffy);
			helper.assertTrue(asta.getAttachedOrElse(AstaAttachments.STATE, null) == as && as.hasPower && as.kills == 77 && as.flying
					&& as.form == AstaForm.DEVIL_UNION.ordinal(), "Asta's save is untouched");
			helper.assertTrue(luffy.getAttachedOrElse(LuffyAttachments.STATE, null) == ls && ls.hasPower && ls.gear3 && ls.flying
					&& ls.gear == LuffyGear.GEAR5.ordinal(), "Luffy's save is untouched");
			// no way in for anyone else
			helper.assertFalse(Asta.grant(fresh) || Luffy.grant(fresh), "the grants refuse");
			helper.assertFalse(PowerGrants.grantHero(fresh, "asta").ok() || PowerGrants.grantHero(fresh, "luffy").ok(), "so do the command's and the serums'");
			helper.assertTrue("message.projecthero.release_gate.held".equals(AstaGrimoire.refusal(fresh)), "the grimoire stays shut");
			LuffyItems.eat(fresh);
			helper.assertFalse(Asta.hasPower(fresh) || Luffy.hasPower(fresh) || Luffy.state(fresh).ateFruit, "the fruit does nothing");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.assertFalse(Asta.hasPower(fresh) || Luffy.hasPower(fresh), "nothing was granted behind the gate either");
		helper.assertTrue(Asta.hasPower(asta) && Asta.form(asta) == AstaForm.DEVIL_UNION && Luffy.hasPower(luffy) && Luffy.gear(luffy) == LuffyGear.GEAR5,
				"with the gate open both wake up as they were");
		asta.removeAttached(AstaAttachments.STATE);
		luffy.removeAttached(LuffyAttachments.STATE);
		helper.succeed();
	}

	/** 2027-01-01: nobody reads about Asta or Luffy in a public install: items, JEI, the Guidebook, search, Rebalance, commands. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void astaAndLuffyShowNowhereInAPublicInstall(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		List<Item> theirs = List.of(AstaItems.FIVE_LEAF_GRIMOIRE, AstaItems.GRIMOIRE_ALTAR_ITEM, AstaItems.DEMON_SLAYER, AstaItems.DEMON_DWELLER,
				AstaItems.DEMON_DESTROYER, AstaItems.DEMON_SLAYER_KATANA, LuffyItems.GUM_GUM_FRUIT);
		var commands = level.getServer().getCommands().getDispatcher();
		var source = level.getServer().createCommandSourceStack().withPermission(4);
		int[] open = HeroPackGuide.rebalanceProgress();
		ReleaseGate.forceForTests(false);
		try {
			List<ItemStack> shown = tabContents(params);
			List<ItemStack> jei = ReleaseGate.hiddenItems();
			for (Item it : theirs) {
				helper.assertTrue(shown.stream().noneMatch(s -> s.is(it)), it + " is in no creative tab");
				helper.assertTrue(jei.stream().anyMatch(s -> s.is(it)), it + " is taken out of JEI");
			}
			helper.assertTrue(jei.size() == theirs.size(), "JEI hides nothing else: " + jei);
			for (int ch : new int[] { HeroPackGuide.astaChapterIndex(), HeroPackGuide.luffyChapterIndex() }) {
				helper.assertTrue(HeroPackGuide.hidden(ch), "chapter " + ch + " is hidden");
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						helper.assertTrue(e.isHeading() || e.chapterIndex() != ch, "chapter " + ch + " is on no category page");
					}
				}
				for (String q : List.of("asta", "luffy", "gum-gum", HeroPackGuide.chapters().get(ch).title().getString())) {
					helper.assertTrue(HeroPackGuide.search(q).stream().noneMatch(h -> h.chapter() == ch), "searching \"" + q + "\" doesn't find it");
				}
			}
			// only these two chapters are hidden by the gate
			for (int ch = 0; ch < HeroPackGuide.chapters().size(); ch++) {
				helper.assertTrue(HeroPackGuide.heldBack(ch) == (ch == HeroPackGuide.astaChapterIndex() || ch == HeroPackGuide.luffyChapterIndex()),
						"only Asta's and Luffy's chapters are held back: " + ch);
			}
			int[] shut = HeroPackGuide.rebalanceProgress();
			helper.assertTrue(shut[2] == open[2] - 2, "the Rebalance list is two powers shorter: " + open[2] + " -> " + shut[2]);
			for (String name : List.of("asta", "luffy")) {
				for (String typed : List.of("projecthero power grant ", "projecthero power stack ", "projecthero power remove ",
						"projecthero uniquepowers release ")) {
					var hints = commands.getCompletionSuggestions(commands.parse(typed, source)).join().getList();
					helper.assertTrue(!hints.isEmpty() && hints.stream().noneMatch(s -> s.getText().equals(name)), "/" + typed + "doesn't suggest " + name);
				}
				// the tune tools are fixed words: a player is only sent the ones he may use
				var tune = commands.findNode(List.of("projecthero", "power", "tune"));
				helper.assertTrue(tune.getChild(name) != null && !tune.getChild(name).canUse(source) && tune.getChild("arthur").canUse(source),
						"/projecthero power tune " + name + " is sent to nobody, the others are");
				var parsed = commands.parse("projecthero power tune " + name + " cooldowns", source);
				helper.assertTrue(parsed.getReader().canRead(), "/projecthero power tune " + name + " is no command");
			}
			var places = commands.getCompletionSuggestions(commands.parse("projecthero locate ", source)).join().getList();
			helper.assertTrue(!places.isEmpty() && places.stream().noneMatch(s -> s.getText().contains("grimoire")), "/projecthero locate doesn't know the tower");
			var grants = commands.getCompletionSuggestions(commands.parse("projecthero power grant ", source)).join().getList().stream().map(s -> s.getText()).toList();
			helper.assertTrue(grants.containsAll(SHIPPED), "everyone else is still suggested: " + grants);
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	/**
	 * 2027-01-01 (user: "dont include asta and luffy in the update please"): exactly Asta and Luffy are behind the release gate. Fails
	 * if another power, feature or chapter is held, or if any data file (recipes, advancements, loot, worldgen, tags) carries the
	 * {@code preview_enabled} condition. To hold something else back (or to ship these two), change this test with it.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyAstaAndLuffyAreHeldBack(GameTestHelper helper) {
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.equals(java.util.Set.of("asta", "luffy")), "held powers: " + ReleaseGate.HELD_HERO_KEYS);
		helper.assertTrue(ReleaseGate.HELD_FEATURES.isEmpty(), "held features: " + ReleaseGate.HELD_FEATURES);
		helper.assertTrue(ReleaseGate.HELD_GUIDE_KEYS.equals(java.util.Set.of("projecthero.guide.asta", "projecthero.guide.luffy")),
				"held chapters: " + ReleaseGate.HELD_GUIDE_KEYS);
		net.minecraft.server.packs.resources.ResourceManager rm = helper.getLevel().getServer().getResourceManager();
		List<String> conditioned = new ArrayList<>();
		int seen = 0;
		for (String folder : List.of("recipe", "advancement", "loot_table", "worldgen", "tags", "structure", "damage_type", "dimension", "dimension_type")) {
			for (var e : rm.listResources(folder, id -> id.getPath().endsWith(".json")).entrySet()) {
				if (!e.getKey().getNamespace().startsWith(ProjectHeroMod.MOD_ID)) {
					continue;
				}
				seen++;
				try (java.io.InputStream in = e.getValue().open()) {
					if (new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("projecthero:preview_enabled")) {
						conditioned.add(e.getKey().toString());
					}
				} catch (java.io.IOException x) {
					conditioned.add(e.getKey() + " (unreadable: " + x + ")");
				}
			}
		}
		helper.assertTrue(seen > 100, "read the mod's data files: " + seen);
		helper.assertTrue(conditioned.isEmpty(), "files that only load for testers: " + conditioned);
		helper.succeed();
	}

	/** Builds every Project Hero creative tab and returns what it lists. */
	private static List<ItemStack> tabContents(CreativeModeTab.ItemDisplayParameters params) {
		List<ItemStack> out = new ArrayList<>();
		for (var entry : BuiltInRegistries.CREATIVE_MODE_TAB.entrySet()) {
			if (!entry.getKey().location().getNamespace().equals(ProjectHeroMod.MOD_ID)) {
				continue;
			}
			CreativeModeTab tab = entry.getValue();
			tab.buildContents(params);
			out.addAll(tab.getDisplayItems());
		}
		return out;
	}
}
