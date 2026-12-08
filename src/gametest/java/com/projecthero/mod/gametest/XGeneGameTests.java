package com.projecthero.mod.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.mutant.XGene;
import com.projecthero.mod.mutant.XGeneRecipe;
import com.projecthero.mod.sentinel.SentinelTargets;
import com.projecthero.mod.wolverine.Wolverine;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;

/** v0.18.2: the X-Gene -- its recipe, both ways of drinking it, and the Mutant pool. */
public class XGeneGameTests implements FabricGameTest {
	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theDormantXGeneTakesOneOfEachIngredient(GameTestHelper h) {
		ItemStack regen = PotionContents.createItemStack(Items.POTION, Potions.LONG_REGENERATION);
		ItemStack strength = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
		ItemStack eye = new ItemStack(Items.FERMENTED_SPIDER_EYE), apple = new ItemStack(Items.GOLDEN_APPLE), bottle = new ItemStack(Items.GLASS_BOTTLE);
		h.assertTrue(XGeneRecipe.matchesItems(List.of(bottle, eye, strength, regen, ItemStack.EMPTY, apple)), "any order, long potion");
		h.assertFalse(XGeneRecipe.matchesItems(List.of(bottle, eye, strength, strength, apple)), "two Strength potions");
		h.assertFalse(XGeneRecipe.matchesItems(List.of(bottle, eye, strength, regen)), "no apple");
		h.assertFalse(XGeneRecipe.matchesItems(List.of(bottle, eye, strength, regen, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE))), "enchanted apple");
		h.assertTrue(h.getLevel().getRecipeManager().byKey(com.projecthero.mod.ProjectHeroMod.id("bone_claw_serum")).isEmpty(), "no Bone Claw Serum recipe");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anAwakenedXGeneAlwaysEndsInAMutant(GameTestHelper h) {
		ServerPlayer p = player(h);
		h.assertTrue(XGene.drink(p, true, 0.99f) == XGene.Outcome.AWAKENING, "it always works");
		h.assertTrue(XGene.drink(p, true, 0f) == XGene.Outcome.REFUSED, "one at a time");
		p.hurt(p.damageSources().generic(), 5f);
		h.assertTrue(p.getHealth() == p.getMaxHealth(), "untouchable while it wakes up");
		MutantAwakening.Scene s = p.getAttached(MutantAwakening.SCENE);
		p.setAttached(MutantAwakening.SCENE, new MutantAwakening.Scene(s.key(), s.start() - MutantAwakening.BURST_AT, false));
		MutantAwakening.tick(p);
		h.assertTrue(Mutants.isMutant(p), "a Mutant now");
		h.assertTrue(SentinelTargets.classify(p) == SentinelTargets.Threat.MUTANT, "and the Sentinels know it");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aDormantXGeneCanFailAndTheSicknessNeverKills(GameTestHelper h) {
		ServerPlayer p = player(h);
		h.assertTrue(XGene.drink(p, false, 0.6f) == XGene.Outcome.SICK, "half the time it fails");
		p.setHealth(3f);
		for (int i = 0; i < XGene.SICK_TICKS + 5; i++) {
			XGene.tickSick(p);
		}
		h.assertTrue(p.isAlive() && p.getHealth() >= XGene.SICK_FLOOR, "the last heart stays, health " + p.getHealth());
		h.assertFalse(p.hasAttached(XGene.SICK), "and it passes");
		h.assertFalse(Mutants.isMutant(p), "no power");
		h.assertTrue(XGene.drink(p, false, 0.4f) == XGene.Outcome.AWAKENING, "the other half it works");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aMutantNeverDrawsTheOneTheyAlreadyAre(GameTestHelper h) {
		ServerPlayer p = player(h);
		Set<String> drawn = new HashSet<>();
		for (int i = 0; i < 400; i++) {
			drawn.add(Mutants.roll(p, p.getRandom()).key());
		}
		h.assertTrue(drawn.size() == Mutants.all().size(), "everyone in the pool comes up: " + drawn);
		Wolverine.grant(p, true);
		h.assertTrue(Mutants.candidates(p).stream().noneMatch(m -> m.key().equals("wolverine")), "adamantium counts as Wolverine");
		h.assertTrue(Mutants.candidates(p).size() == Mutants.all().size() - 1, "everyone else is still there");
		h.succeed();
	}
}
