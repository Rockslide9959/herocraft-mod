package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitSignature;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;

/**
 * v0.18.2 the forms' signature moves (user-approved, docs/SAIYAN_MOVESET_PROPOSAL.md); v0.18.5: Z is each form's ultimate and
 * Shift+Z its strong move. Which moves each form puts there, and each move's damage at its form's Power % (lo + (hi - lo) x Power).
 */
public class SaiyanSignatureGameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	private static double at(float[] range, float power) {
		return range[0] + (range[1] - range[0]) * power;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyFormPutsItsOwnMovesOnZ(GameTestHelper helper) {
		Object[][] want = { { SaiyanForm.BASE, SaiyanKit.SPIRIT_BOMB, SaiyanKitSignature.POWER_POLE },
				{ SaiyanForm.KAIOKEN_2, SaiyanKitSignature.KAIOKEN_RAISE, SaiyanKitSignature.KAIOKEN_KAME }, // v0.18.5 Kaioken rework
				{ SaiyanForm.SSJ, SaiyanKitSignature.SUPER_KAME, SaiyanKitSignature.METEOR_SMASH },
				{ SaiyanForm.SSJ_FULL, SaiyanKitSignature.SUPER_KAME, SaiyanKitSignature.METEOR_SMASH },
				{ SaiyanForm.SSJ2, SaiyanKitSignature.LIGHTNING_KAME, SaiyanKitSignature.LIGHTNING },
				{ SaiyanForm.SSJ3, SaiyanKitSignature.DRAGON_FIST, SaiyanKitSignature.METEOR_COMBO },
				{ SaiyanForm.SSJ4, SaiyanKitSignature.TEN_X, SaiyanKitSignature.DRAGON_EXPLOSION },
				{ SaiyanForm.SSG, SaiyanKitSignature.GOD_KAME, SaiyanKitSignature.GOD_PULSE },
				{ SaiyanForm.SSB, SaiyanKitSignature.BLUE_SURGE, SaiyanKitSignature.METEOR_CRASH },
				{ SaiyanForm.SSB_KAIOKEN, SaiyanKitSignature.KAIOKEN_X20, SaiyanKitSignature.BLUE_RUSH },
				{ SaiyanForm.UI_SIGN, SaiyanKitSignature.SILVER_KAME, SaiyanKitSignature.BLITZ },
				{ SaiyanForm.MASTERED_UI, SaiyanKitSignature.SILVER_DRAGON, SaiyanKitSignature.BLITZ_MASTERED } };
		for (Object[] w : want) {
			String[] ids = SaiyanAbilityManager.idsOf((SaiyanForm) w[0], AbilitySlot.SLOT_4);
			helper.assertTrue(w[1].equals(ids[0]), "Z in " + w[0] + ": " + ids[0]);
			helper.assertTrue(w[2].equals(ids[1]), "Shift+Z in " + w[0] + ": " + ids[1]);
			helper.assertTrue(SaiyanKit.KI_BLAST.equals(SaiyanAbilityManager.idsOf((SaiyanForm) w[0], AbilitySlot.SLOT_2)[0]), "G stays the volley");
			helper.assertTrue(SaiyanKit.FLARE.equals(SaiyanAbilityManager.idsOf((SaiyanForm) w[0], AbilitySlot.SLOT_5)[1]), "Shift+V is the Solar Flare");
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
		// v0.18.5 Kaioken rework: a Z tap raises Kaioken a step and fires the streak at the new step's Power
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_1);
		Zombie a = target(helper, 0, 2), b = target(helper, 0, 4), aside = target(helper, 3, 3);
		SaiyanKit.press(p, SaiyanKitSignature.KAIOKEN_RAISE, true);
		SaiyanKit.press(p, SaiyanKitSignature.KAIOKEN_RAISE, false);
		helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_2, "up to x3: " + com.projecthero.mod.saiyan.Saiyan.form(p));
		helper.runAfterDelay(10, () -> {
			double want = at(SaiyanKitSignature.KAIOKEN_ATTACK_DMG, SaiyanForm.KAIOKEN_2.power);
			near(helper, taken(a), want, EPS, "the first");
			near(helper, taken(b), want, EPS, "the second");
			near(helper, taken(aside), 0, EPS, "not the one aside");
			int cd = SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.KAIOKEN_RAISE);
			helper.assertTrue(cd > 0 && cd <= SaiyanKitSignature.KAIOKEN_RAISE_CD, "a 1 s cooldown: " + cd);
			helper.succeed();
		});
	}

	/** v0.18.5 Kaioken rework: holding Z steps down one, with no attack. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void holdingZStepsKaiokenDown(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_3);
		Zombie a = target(helper, 0, 2);
		SaiyanKit.press(p, SaiyanKitSignature.KAIOKEN_RAISE, true);
		helper.onEachTick(() -> SaiyanKit.tick(p));
		helper.runAfterDelay(com.projecthero.mod.saiyan.SaiyanConfig.KAIOKEN_HOLD + 4, () -> {
			helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_2, "down to x3: " + com.projecthero.mod.saiyan.Saiyan.form(p));
			SaiyanKit.press(p, SaiyanKitSignature.KAIOKEN_RAISE, false);
			helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_2, "letting go after a hold doesn't raise it again");
		});
		helper.runAfterDelay(com.projecthero.mod.saiyan.SaiyanConfig.KAIOKEN_HOLD + 10, () -> {
			near(helper, taken(a), 0, EPS, "no attack on the way down");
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

	/** v0.18.7 (user): the 10x Kamehameha is no longer instant: it charges and times like every other beam. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void tenXKamehamehaChargesLikeTheRest(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ4);
		Zombie z = target(helper, 0, 3);
		SaiyanKit.press(p, SaiyanKitSignature.TEN_X, true);
		helper.runAfterDelay(3, () -> SaiyanKit.press(p, SaiyanKitSignature.TEN_X, false));
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST - 6, () -> {
			helper.assertTrue(SaiyanKit.firingTicks(p) == 0 && SaiyanKitSignature.TEN_X.equals(SaiyanKit.running(p)), "charging, not instant");
			near(helper, taken(z), 0, EPS, "nothing yet");
		});
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST + SaiyanKitConfig.BEAM_FIRE_MIN + 12, () -> {
			near(helper, taken(z), at(SaiyanKitSignature.TEN_X_BEAM.damage(), SaiyanForm.SSJ4.power), 0.2, "a tap: its whole damage over 4 s");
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

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
	public void superKamehamehaChargesThenFires(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ);
		Zombie z = target(helper, 0, 3);
		SaiyanKitSignature.Beam b = SaiyanKitSignature.SUPER_KAME_BEAM;
		SaiyanKit.press(p, SaiyanKitSignature.SUPER_KAME, true);
		helper.runAfterDelay(10, () -> SaiyanKit.press(p, SaiyanKitSignature.SUPER_KAME, false)); // v0.18.7: let go early, it charges on
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST - 3, () -> {
			helper.assertTrue(SaiyanKit.firingTicks(p) == 0 && SaiyanKitSignature.SUPER_KAME.equals(SaiyanKit.running(p)), "still charging");
			near(helper, taken(z), 0, EPS, "nothing while charging");
		});
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST + 3, () -> helper.assertTrue(SaiyanKit.charge(p) >= 1f, "full by 1.5 s"));
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST + SaiyanKitConfig.BEAM_FIRE_MIN + 12, () -> {
			near(helper, taken(z), at(b.damage(), SaiyanForm.SSJ.power), 0.2, "the whole Super Kamehameha");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.SUPER_KAME) > 0, "its own cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenKamehamehaCostsAHeartALevel(GameTestHelper helper) {
		helper.assertTrue(SaiyanKitSignature.KAIOKEN_KAME_BEAM.hp() == 2f, "1 heart a Kaioken level");
		helper.assertTrue(SaiyanKitSignature.KAIOKEN_X20_BEAM.damage()[1] > SaiyanKitSignature.GOD_KAME_BEAM.damage()[1]
				&& SaiyanKitSignature.KAIOKEN_X20_BEAM.damage()[1] > SaiyanKitSignature.BLUE_SURGE_BEAM.damage()[1], "Kaioken x20 is the strongest");
		helper.assertTrue(!SaiyanKitSignature.GOD_KAME_BEAM.walls(), "the God Kamehameha passes through blocks");
		for (SaiyanForm f : SaiyanForm.values()) { // v0.18.7: every form beam is at full glow by the 1.5 s minimum
			SaiyanKitSignature.Beam fb = SaiyanKitSignature.formBeam(f);
			helper.assertTrue(fb == null || fb.charge() > 0 && fb.charge() <= SaiyanKitConfig.BEAM_MIN_CAST, "a tap is a full charge: " + f);
		}
		helper.succeed();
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
}
