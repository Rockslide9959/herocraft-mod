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
 * Guidebook, the creative tab and JEI.
 */
public class ReleaseGateGameTests implements FabricGameTest {
	private static final List<String> SHIPPED = List.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedPowersAreGrantableWithoutThePreviewFile(GameTestHelper helper) {
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.isEmpty(), "nothing is held back: " + ReleaseGate.HELD_HERO_KEYS);
		helper.assertTrue(ReleaseGate.HELD_GUIDE_KEYS.isEmpty(), "no Guidebook chapter is held back: " + ReleaseGate.HELD_GUIDE_KEYS);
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
