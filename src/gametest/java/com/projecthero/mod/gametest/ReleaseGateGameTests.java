package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.temple.DinoTempleStructure;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.guide.HeroPackGuide;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.rogue.Rogue;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.18.7 (user: "Unhide them for everyone" -- testers install the Drive jar with no preview file): Rogue, Gambit, Adam Warlock,
 * Arthur Pendragon and the five Dino Charge Rangers, held back by {@link ReleaseGate} in v0.18.2-v0.18.6, are reachable in every
 * install. Each check forces the gate OFF (a public install: no {@code config/projecthero-preview.txt}, not the dev environment)
 * within one synchronous block and asserts the five can still be granted, rolled by the X-Gene, crafted, found in the world, the
 * Guidebook, the creative tab and JEI. Since 2026-12-25 nothing at all is held back ({@code nothingIsHeldBack}).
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
		// 2026-12-25: nothing is held back (nothingIsHeldBack)
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.isEmpty(), "no power is held back: " + ReleaseGate.HELD_HERO_KEYS);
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
		// 2026-12-25: every gate-able power's items (Asta's and Luffy's too) are public
		List<ItemStack> items = ReleaseGate.gatedItems();
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.EXCALIBUR)), "Excalibur is one of the five's items");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.dinocharge.DinoChargeItems.RED_ENERGEM)), "so are the Energems");
		ServerLevel level = helper.getLevel();
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hiddenItems().isEmpty(), "with the gate off, JEI hides nothing");
			List<ItemStack> shown = tabContents(params);
			for (ItemStack it : items) {
				helper.assertTrue(shown.stream().anyMatch(s -> s.is(it.getItem())), it.getItem() + " is in a creative tab with the gate off");
			}
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	/**
	 * 2026-12-25 (user: "make sure nothing is held back but dont release the update yet please"): Doctor Doom, the Viltrumites,
	 * Asta and Luffy were held back (v0.18.7 / v0.18.8) and are public now. With the gate off (a public install) the features don't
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

	/** 2026-12-25: Asta and Luffy are public again; a player whose power slept while they were held has it back as it was. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void astaAndLuffyAreBack(GameTestHelper helper) {
		ServerPlayer asta = player(helper);
		com.projecthero.mod.asta.data.AstaState as = new com.projecthero.mod.asta.data.AstaState();
		as.hasPower = true;
		asta.setAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE, as);
		ServerPlayer luffy = player(helper);
		com.projecthero.mod.luffy.data.LuffyState ls = new com.projecthero.mod.luffy.data.LuffyState();
		ls.hasPower = true;
		ls.ateFruit = true;
		luffy.setAttached(com.projecthero.mod.luffy.data.LuffyAttachments.STATE, ls);
		ReleaseGate.forceForTests(false);
		try {
			helper.assertFalse(ReleaseGate.hidesHero("asta") || ReleaseGate.hidesHero("luffy"), "neither hides with the gate off");
			helper.assertTrue(com.projecthero.mod.asta.Asta.hasPower(asta) && com.projecthero.mod.luffy.Luffy.hasPower(luffy),
					"both powers are awake in a public install, as they were");
			helper.assertFalse("message.projecthero.release_gate.held".equals(com.projecthero.mod.asta.AstaGrimoire.refusal(player(helper))),
					"the grimoire isn't shut by the gate");
			helper.assertTrue(ReleaseGate.hiddenItems().isEmpty(), "JEI hides no power's items");
			helper.assertFalse(HeroPackGuide.hidden(HeroPackGuide.astaChapterIndex()) || HeroPackGuide.hidden(HeroPackGuide.luffyChapterIndex()),
					"both chapters show");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		asta.removeAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE);
		luffy.removeAttached(com.projecthero.mod.luffy.data.LuffyAttachments.STATE);
		helper.succeed();
	}

	/**
	 * 2026-12-25 (user: "make sure nothing is held back"): fails if anything is put behind the release gate again -- a held power,
	 * feature or chapter, or any data file (recipes, advancements, loot, worldgen, tags) with the {@code preview_enabled} condition.
	 * To hold something back on purpose later, change this test with it.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingIsHeldBack(GameTestHelper helper) {
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.isEmpty(), "held powers: " + ReleaseGate.HELD_HERO_KEYS);
		helper.assertTrue(ReleaseGate.HELD_FEATURES.isEmpty(), "held features: " + ReleaseGate.HELD_FEATURES);
		helper.assertTrue(ReleaseGate.HELD_GUIDE_KEYS.isEmpty(), "held chapters: " + ReleaseGate.HELD_GUIDE_KEYS);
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
