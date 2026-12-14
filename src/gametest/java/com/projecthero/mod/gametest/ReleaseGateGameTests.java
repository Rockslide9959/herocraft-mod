package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.dinocharge.temple.DinoTempleStructure;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.guide.HeroPackGuide;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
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
 * v0.18.2 (user: "release the mod to the public please but exclude Power Rangers, Arthur Pendragon, Rogue, Gambit and adam
 * warlock"): with {@link ReleaseGate} off -- a public install, no preview file -- none of the five can be granted, rolled by a
 * serum or the X-Gene, found in the Guidebook (pages, search, Rebalance counts), the creative tab or JEI, crafted, or found in
 * the world (no Dino Charge Temple, no Sword in the Stone). v0.18.3 briefly made them public, then held them back again (user
 * changed their mind: out of the test build and the release). The gametest server has the gate on (dev environment), so each
 * check flips it off and back within one synchronous block (no other test runs in between).
 */
public class ReleaseGateGameTests implements FabricGameTest {
	private static final List<String> HELD = List.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heldBackPowersCannotBeGranted(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(ReleaseGate.enabled(), "the gate is on in the dev environment");
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.equals(Set.copyOf(HELD)), "the nine held-back hero keys: " + ReleaseGate.HELD_HERO_KEYS);
		ReleaseGate.forceForTests(false);
		try {
			for (String key : HELD) {
				helper.assertTrue(ReleaseGate.hidesHero(key), key + " is hidden");
				helper.assertFalse(PowerGrants.grantHero(p, key, false).ok(), key + ": the admin / serum grant refuses");
				helper.assertFalse(PowerGrants.missingHeroTiers(p).contains(key), key + ": no random serum rolls it");
				helper.assertFalse(PowerGrants.holdsHeroTier(p, key), key + ": nothing was granted");
			}
			helper.assertFalse(ReleaseGate.hidesHero("wolverine"), "Wolverine is not held back");
			helper.assertFalse(Rogue.grant(p), "Rogue.grant refuses");
			helper.assertFalse(Gambit.grant(p), "Gambit.grant refuses");
			helper.assertFalse(AdamWarlock.grant(p), "AdamWarlock.grant refuses (the Birthing Pod)");
			helper.assertFalse(Arthur.grant(p), "Arthur.grant refuses (the Sword in the Stone)");
			for (com.projecthero.mod.dinocharge.Energem k : com.projecthero.mod.dinocharge.Energem.values()) {
				helper.assertFalse(com.projecthero.mod.dinocharge.Rangers.grant(p, k), k + ": the Energem refuses");
			}
			List<String> pool = Mutants.candidates(p).stream().map(Mutants.Mutant::key).toList();
			helper.assertFalse(pool.contains("rogue") || pool.contains("gambit"), "the X-Gene pool skips Rogue and Gambit: " + pool);
			helper.assertTrue(pool.contains("wolverine"), "Wolverine stays in the X-Gene pool: " + pool);
			helper.assertFalse(new ReleaseGate.Condition().test(null), "their recipes and advancements don't load");
			helper.assertFalse(DinoTempleStructure.generates(), "no Dino Charge Temple generates");
			helper.assertFalse(ArthurItems.stoneGenerates(), "no Sword in the Stone generates");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		// the preview (config/projecthero-preview.txt) still has them
		helper.assertTrue(new ReleaseGate.Condition().test(null), "with the gate on, the recipes load");
		helper.assertTrue(DinoTempleStructure.generates() && ArthurItems.stoneGenerates(), "with the gate on, the worldgen is back");
		helper.assertTrue(Arthur.grant(p), "with the gate on, Arthur can be granted");
		Arthur.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heldBackRecipeFilesCarryTheLoadCondition(GameTestHelper helper) {
		// the gametest server loaded its datapacks with the gate on, so the recipes are there; the condition itself is checked above
		helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id("rogue_suit_boots")).isPresent(),
				"with the gate on, Rogue's suit recipe loads");
		for (String path : List.of("rogue_suit_boots", "rogue_suit_chestplate", "rogue_suit_helmet", "rogue_suit_leggings",
				"gambit_suit_boots", "gambit_suit_chestplate", "gambit_suit_helmet", "gambit_suit_leggings", "sovereign_birthing_pod")) {
			String file = "/data/projecthero/recipe/" + path + ".json";
			try (java.io.InputStream in = ReleaseGateGameTests.class.getResourceAsStream(file)) {
				helper.assertTrue(in != null, file + " is in the jar");
				String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
				helper.assertTrue(json.contains("projecthero:preview_enabled"), file + " carries the preview_enabled load condition");
			} catch (java.io.IOException e) {
				helper.fail(file + ": " + e);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heldBackChaptersLeaveTheGuidebook(GameTestHelper helper) {
		int[] chapters = { HeroPackGuide.rogueChapterIndex(), HeroPackGuide.gambitChapterIndex(), HeroPackGuide.adamWarlockChapterIndex(),
				HeroPackGuide.arthurChapterIndex(), HeroPackGuide.dinoChargeChapterIndex() };
		for (int ch : chapters) {
			helper.assertTrue(ReleaseGate.HELD_GUIDE_KEYS.contains(HeroPackGuide.titleKey(ch)), "chapter " + ch + " is a held-back page");
			helper.assertFalse(HeroPackGuide.hidden(ch), "with the gate on, chapter " + ch + " shows");
		}
		int onTotal = HeroPackGuide.balancedCount()[1];
		ReleaseGate.forceForTests(false);
		try {
			for (int ch : chapters) {
				String title = HeroPackGuide.chapters().get(ch).title().getString();
				helper.assertTrue(HeroPackGuide.hidden(ch), title + " is hidden");
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						helper.assertFalse(!e.isHeading() && e.chapterIndex() == ch, title + " is not linked from " + c);
					}
				}
				for (HeroPackGuide.SearchHit h : HeroPackGuide.search(title)) {
					helper.assertFalse(h.chapter() == ch, "searching \"" + title + "\" doesn't find it");
				}
			}
			helper.assertTrue(HeroPackGuide.balancedCount()[1] == onTotal - chapters.length,
					"the Rebalance list leaves out the five (" + HeroPackGuide.balancedCount()[1] + " of " + onTotal + ")");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heldBackItemsLeaveJeiAndTheCreativeTabs(GameTestHelper helper) {
		List<ItemStack> items = ReleaseGate.gatedItems();
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.EXCALIBUR)), "Excalibur is held back");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.SWORD_IN_STONE_ITEM)), "the Sword in the Stone is held back");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.adamwarlock.AdamWarlockPod.POD)), "the Birthing Pod is held back");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.dinocharge.DinoChargeItems.RED_ENERGEM)), "the Energems are held back");
		helper.assertTrue(items.stream().noneMatch(s -> s.is(com.projecthero.mod.mutant.XGene.DORMANT)), "the X-Gene stays public (Wolverine)");
		helper.assertTrue(ReleaseGate.hiddenItems().isEmpty(), "with the gate on, JEI hides nothing");
		ServerLevel level = helper.getLevel();
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hiddenItems().size() == items.size(), "with the gate off, JEI hides every held-back item");
			List<ItemStack> shown = tabContents(params);
			for (ItemStack held : items) {
				helper.assertFalse(shown.stream().anyMatch(s -> s.is(held.getItem())), held.getItem() + " is in no creative tab");
			}
			helper.assertTrue(shown.stream().anyMatch(s -> s.is(com.projecthero.mod.mutant.XGene.DORMANT)), "the X-Gene stays in the creative tab");
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params); // rebuild with the gate back on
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
