package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.guide.HeroPackGuide;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.mutant.Mutants;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.18.2 held Rogue, Gambit, Adam Warlock, Arthur Pendragon and the Dino Charge Rangers back behind {@link ReleaseGate}; v0.18.3
 * (user: include them for testing) made all five public. With the gate off -- a normal install, no preview file -- every one of
 * them is reachable: grants, the X-Gene pool, the Guidebook, the creative tab / JEI and their recipes. The gametest server has the
 * gate on (dev environment), so each check flips it off and back within one synchronous block (no other test runs in between).
 */
public class ReleaseGateGameTests implements FabricGameTest {
	private static final List<String> NOW_PUBLIC = List.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void formerlyHeldPowersAreReachableWithoutThePreview(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.isEmpty(), "nothing is held back in v0.18.3: " + ReleaseGate.HELD_HERO_KEYS);
		helper.assertTrue(ReleaseGate.HELD_GUIDE_KEYS.isEmpty(), "no Guidebook chapter is held back: " + ReleaseGate.HELD_GUIDE_KEYS);
		ReleaseGate.forceForTests(false);
		try {
			for (String key : NOW_PUBLIC) {
				helper.assertFalse(ReleaseGate.hidesHero(key), key + " is not hidden without the preview file");
			}
			List<String> pool = Mutants.candidates(p).stream().map(Mutants.Mutant::key).toList();
			helper.assertTrue(pool.contains("rogue") && pool.contains("gambit"), "the X-Gene pool has Rogue and Gambit: " + pool);
			helper.assertTrue(ReleaseGate.hiddenItems().isEmpty(), "JEI hides none of their items");
			helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id("rogue_suit_boots")).isPresent(),
					"Rogue's suit recipe is loaded");
			helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id("sovereign_birthing_pod")).isPresent(),
					"the Birthing Pod recipe is loaded");
			helper.assertTrue(Arthur.grant(p), "Arthur can be granted without the preview file");
			Arthur.revoke(p);
			for (Kwami k : Kwami.values()) {
				if (k.ranger()) {
					helper.assertTrue(Miraculous.grant(p, k), k + ": the Energem grants without the preview file");
					Miraculous.revoke(p);
					break;
				}
			}
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void formerlyHeldChaptersStayInTheGuidebook(GameTestHelper helper) {
		int[] chapters = { HeroPackGuide.rogueChapterIndex(), HeroPackGuide.gambitChapterIndex(), HeroPackGuide.adamWarlockChapterIndex(),
				HeroPackGuide.arthurChapterIndex(), HeroPackGuide.dinoChargeChapterIndex() };
		int onTotal = HeroPackGuide.balancedCount()[1];
		ReleaseGate.forceForTests(false);
		try {
			for (int ch : chapters) {
				String title = HeroPackGuide.chapters().get(ch).title().getString();
				helper.assertFalse(HeroPackGuide.hidden(ch), title + " shows without the preview file");
				boolean linked = false;
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						linked |= !e.isHeading() && e.chapterIndex() == ch;
					}
				}
				helper.assertTrue(linked, title + " is linked from a category page");
				helper.assertTrue(HeroPackGuide.search(title).stream().anyMatch(h -> h.chapter() == ch), "searching \"" + title + "\" finds it");
			}
			helper.assertTrue(HeroPackGuide.balancedCount()[1] == onTotal, "the Rebalance list keeps all five");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gatedItemListIsComplete(GameTestHelper helper) {
		List<ItemStack> items = ReleaseGate.gatedItems();
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.EXCALIBUR)), "Excalibur is a gate-able item");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.SWORD_IN_STONE_ITEM)), "the Sword in the Stone is gate-able");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.adamwarlock.AdamWarlockPod.POD)), "the Birthing Pod is gate-able");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.dinocharge.DinoChargeItems.RED_ENERGEM)), "the Energems are gate-able");
		helper.assertTrue(items.stream().noneMatch(s -> s.is(com.projecthero.mod.mutant.XGene.DORMANT)), "the X-Gene is never gated (Wolverine)");
		helper.succeed();
	}
}
