package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitSignature;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;

/**
 * v0.18.2 the forms' signature moves on Shift+Z (user-approved, docs/SAIYAN_MOVESET_PROPOSAL.md): which move each form puts there,
 * and each move's damage at its form's Power % (damage = lo + (hi - lo) x Power).
 */
public class SaiyanSignatureGameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	private static double at(float[] range, float power) {
		return range[0] + (range[1] - range[0]) * power;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyFormPutsItsOwnMoveOnShiftZ(GameTestHelper helper) {
		Object[][] want = { { SaiyanForm.BASE, SaiyanKit.FLARE }, { SaiyanForm.KAIOKEN_2, SaiyanKitSignature.KAIOKEN_ATTACK },
				{ SaiyanForm.SSJ, SaiyanKitSignature.METEOR_SMASH }, { SaiyanForm.SSJ_FULL, SaiyanKitSignature.METEOR_SMASH },
				{ SaiyanForm.SSJ2, SaiyanKitSignature.LIGHTNING }, { SaiyanForm.SSJ3, SaiyanKitSignature.DRAGON_FIST },
				{ SaiyanForm.SSJ4, SaiyanKitSignature.TEN_X }, { SaiyanForm.SSG, SaiyanKitSignature.GOD_PULSE },
				{ SaiyanForm.SSB, SaiyanKitSignature.FINAL_FLASH }, { SaiyanForm.SSB_KAIOKEN, SaiyanKitSignature.BLUE_RUSH },
				{ SaiyanForm.UI_SIGN, SaiyanKitSignature.COUNTER }, { SaiyanForm.MASTERED_UI, SaiyanKitSignature.COUNTER_MASTERED } };
		for (Object[] w : want) {
			String[] ids = SaiyanAbilityManager.idsOf((SaiyanForm) w[0], AbilitySlot.SLOT_4);
			helper.assertTrue(w[1].equals(ids[1]), "Shift+Z in " + w[0] + ": " + ids[1]);
			helper.assertTrue(SaiyanKit.SPIRIT_BOMB.equals(ids[0]), "Z stays the Spirit Bomb in " + w[0]);
			helper.assertTrue(SaiyanKit.KI_BLAST.equals(SaiyanAbilityManager.idsOf((SaiyanForm) w[0], AbilitySlot.SLOT_2)[0]), "G stays the volley");
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ssj3RushIsTheNormalFourHitsAgain(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ3);
		Zombie z = target(helper, 0, 2);
		Zombie behind = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKit.RUSH, true);
		helper.runAfterDelay(30, () -> {
			near(helper, taken(z), 32, EPS, "the whole Rush");
			near(helper, taken(behind), 0, EPS, "no dragon any more");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenAttackStreaksThroughTheLine(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_1);
		Zombie a = target(helper, 0, 2), b = target(helper, 0, 4), aside = target(helper, 3, 3);
		SaiyanKit.press(p, SaiyanKitSignature.KAIOKEN_ATTACK, true);
		helper.runAfterDelay(10, () -> {
			double want = at(SaiyanKitSignature.KAIOKEN_ATTACK_DMG, SaiyanForm.KAIOKEN_1.power);
			near(helper, taken(a), want, EPS, "the first");
			near(helper, taken(b), want, EPS, "the second");
			near(helper, taken(aside), 0, EPS, "not the one aside");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.KAIOKEN_ATTACK) > 0, "cooling down");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void meteorSmashHammersTheTargetAndSplashes(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ);
		Zombie t = target(helper, 0, 3), near = target(helper, 1.5, 3.5);
		SaiyanKit.press(p, SaiyanKitSignature.METEOR_SMASH, true);
		helper.runAfterDelay(15, () -> {
			double want = at(SaiyanKitSignature.METEOR_SMASH_DMG, SaiyanForm.SSJ.power);
			near(helper, taken(t), want, EPS, "the target");
			near(helper, taken(near), want / 2, EPS, "the splash");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void lightningStrikeJumpsForHalf(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ2);
		Zombie t = target(helper, 0, 3), next = target(helper, 2, 4);
		SaiyanKit.press(p, SaiyanKitSignature.LIGHTNING, true);
		helper.runAfterDelay(10, () -> {
			double want = at(SaiyanKitSignature.LIGHTNING_DMG, SaiyanForm.SSJ2.power);
			near(helper, taken(t), want, EPS, "the bolt");
			near(helper, taken(next), want / 2, EPS, "the jump");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void dragonFistPiercesALine(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ3);
		Zombie a = target(helper, 0, 3), b = target(helper, 0, 5.5), aside = target(helper, 3.5, 4);
		SaiyanKit.press(p, SaiyanKitSignature.DRAGON_FIST, true);
		helper.runAfterDelay(20, () -> {
			double want = at(SaiyanKitSignature.DRAGON_FIST_DMG, SaiyanForm.SSJ3.power);
			near(helper, taken(a), want, EPS, "the first");
			near(helper, taken(b), want, EPS, "the one behind");
			near(helper, taken(aside), 0, EPS, "not the one aside");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void tenXKamehamehaFiresAtOnceAtFullPower(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ4);
		Zombie z = target(helper, 0, 3);
		SaiyanKit.press(p, SaiyanKitSignature.TEN_X, true);
		helper.runAfterDelay(3, () -> helper.assertTrue(SaiyanKit.charge(p) >= 1f, "no charging: full at once"));
		helper.runAfterDelay(45, () -> {
			near(helper, taken(z), at(SaiyanKitSignature.TEN_X_DMG, SaiyanForm.SSJ4.power), EPS, "all three pulses at full");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.TEN_X) > 0 && SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) == 0,
					"its own cooldown, not the Kamehameha's");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void godKiPulseHurtsAndHeals(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSG);
		Zombie z = target(helper, 0, 4);
		p.setHealth(10f);
		SaiyanKit.press(p, SaiyanKitSignature.GOD_PULSE, true);
		near(helper, taken(z), at(SaiyanKitSignature.GOD_PULSE_DMG, SaiyanForm.SSG.power), EPS, "the ring");
		helper.assertTrue(p.getHealth() >= 10f + SaiyanKitSignature.GOD_PULSE_HEAL - 0.01f, "healed 4: " + p.getHealth());
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 140)
	public void finalFlashChargesThenFires(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB);
		Zombie z = target(helper, 0, 3);
		SaiyanKit.press(p, SaiyanKitSignature.FINAL_FLASH, true);
		helper.runAfterDelay(SaiyanKitSignature.FINAL_FLASH_CHARGE + 2, () -> {
			helper.assertTrue(SaiyanKit.charge(p) >= 1f, "full after 2 s");
			near(helper, taken(z), 0, EPS, "nothing while charging");
			SaiyanKit.press(p, SaiyanKitSignature.FINAL_FLASH, false);
		});
		helper.runAfterDelay(SaiyanKitSignature.FINAL_FLASH_CHARGE + 45, () -> {
			near(helper, taken(z), at(SaiyanKitSignature.FINAL_FLASH_DMG, SaiyanForm.SSB.power), EPS, "full Final Flash");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void blueKaiokenRushBlinksBetweenThem(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB_KAIOKEN);
		Zombie a = target(helper, 0, 2), b = target(helper, 2, 5);
		SaiyanKit.press(p, SaiyanKitSignature.BLUE_RUSH, true);
		helper.runAfterDelay(25, () -> {
			double one = at(SaiyanKitSignature.BLUE_RUSH_DMG, SaiyanForm.SSB_KAIOKEN.power);
			near(helper, taken(a) + taken(b), one * 3, EPS, "three strikes in all");
			helper.assertTrue(taken(a) > 0 && taken(b) > 0, "both were struck");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void autoCounterAnswersFiveBlowsThenEnds(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.press(p, SaiyanKitSignature.COUNTER, true);
		helper.assertTrue(SaiyanKitSignature.countersLeft(p) == SaiyanKitSignature.COUNTER_HITS, "5 counters ready");
		float hp = p.getHealth();
		for (int i = 0; i < SaiyanKitSignature.COUNTER_HITS; i++) {
			int k = i;
			helper.runAfterDelay(1 + i * 2, () -> {
				hit(p, z, 4f);
				near(helper, p.getHealth(), hp, EPS, "blow " + (k + 1) + " missed");
			});
		}
		helper.runAfterDelay(2 + SaiyanKitSignature.COUNTER_HITS * 2, () -> {
			near(helper, taken(z), at(SaiyanKitSignature.COUNTER_DMG, SaiyanForm.UI_SIGN.power) * SaiyanKitSignature.COUNTER_HITS, EPS, "five counters");
			helper.assertTrue(SaiyanKitSignature.countersLeft(p) == -1, "the stance is over");
			SaiyanUltraInstinct.forceRoll(1f);
			try {
				hit(p, z, 4f);
			} finally {
				SaiyanUltraInstinct.forceRoll(null);
			}
			helper.assertTrue(p.getHealth() < hp, "the next blow lands");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void masteredAutoCounterLastsLongerWithMoreCounters(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		SaiyanKit.press(p, SaiyanKitSignature.COUNTER_MASTERED, true);
		helper.assertTrue(SaiyanKitSignature.countersLeft(p) == SaiyanKitSignature.COUNTER_MASTERED_HITS, "8 counters");
		helper.runAfterDelay(SaiyanKitSignature.COUNTER_TICKS + 5, () -> helper.assertTrue(SaiyanKitSignature.countersLeft(p) > 0, "still up after 3 s"));
		helper.runAfterDelay(SaiyanKitSignature.COUNTER_MASTERED_TICKS + 3, () -> {
			helper.assertTrue(SaiyanKitSignature.countersLeft(p) == -1, "over after 4 s");
			helper.succeed();
		});
	}
}
