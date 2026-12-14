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
import com.projecthero.mod.saiyan.kit.SaiyanKitSupers;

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

	/** v0.18.7 (user-approved): every form's three supers on Z (tap, hold, Shift) and its beam on hold G. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyFormPutsItsOwnMovesOnZ(GameTestHelper helper) {
		Object[][] want = { // form, Z tap, hold Z, Shift+Z, hold G
				{ SaiyanForm.BASE, SaiyanKitSignature.POWER_POLE, SaiyanKit.SPIRIT_BOMB, SaiyanKitSupers.AFTERIMAGE_STRIKE, SaiyanKit.BEAM },
				{ SaiyanForm.KAIOKEN_2, SaiyanKitSignature.KAIOKEN_RAISE, SaiyanKitSupers.KAIOKEN_BURST, SaiyanKitSupers.KAIOKEN_BLINK, SaiyanKitSignature.KAIOKEN_KAME },
				{ SaiyanForm.SSJ, SaiyanKitSignature.METEOR_SMASH, SaiyanKitSupers.EXPLOSIVE_WAVE, SaiyanKitSupers.IT_SMASH, SaiyanKitSignature.SUPER_KAME },
				{ SaiyanForm.SSJ_FULL, SaiyanKitSignature.METEOR_SMASH, SaiyanKitSupers.EXPLOSIVE_WAVE, SaiyanKitSupers.IT_SMASH, SaiyanKitSignature.SUPER_KAME },
				{ SaiyanForm.SSJ2, SaiyanKitSupers.THUNDER_KNEE, SaiyanKitSignature.LIGHTNING, SaiyanKitSupers.LIGHTNING_BLINK, SaiyanKitSignature.LIGHTNING_KAME },
				{ SaiyanForm.SSJ3, SaiyanKitSignature.DRAGON_FIST, SaiyanKitSupers.KI_STORM, SaiyanKitSignature.METEOR_COMBO, SaiyanKit.BEAM },
				{ SaiyanForm.SSJ4, SaiyanKitSignature.DRAGON_EXPLOSION, SaiyanKitSupers.RED_ERUPTION, SaiyanKitSupers.PRIMAL_BLITZ, SaiyanKitSignature.TEN_X },
				{ SaiyanForm.SSG, SaiyanKitSupers.DIVINE_PALM, SaiyanKitSignature.GOD_PULSE, SaiyanKitSupers.GOD_SPEED, SaiyanKitSignature.GOD_KAME },
				{ SaiyanForm.SSB, SaiyanKitSignature.METEOR_CRASH, SaiyanKitSupers.BLUE_NOVA, SaiyanKitSupers.BLUE_BARRAGE, SaiyanKitSignature.BLUE_SURGE },
				{ SaiyanForm.SSB_KAIOKEN, SaiyanKitSignature.BLUE_RUSH, SaiyanKitSupers.X20_BURST, SaiyanKitSupers.X20_FLASH, SaiyanKitSignature.KAIOKEN_X20 },
				{ SaiyanForm.UI_SIGN, SaiyanKitSupers.SILVER_PALM, SaiyanKitSupers.SILVER_SHOCKWAVE, SaiyanKitSignature.BLITZ, SaiyanKitSignature.SILVER_KAME },
				{ SaiyanForm.MASTERED_UI, SaiyanKitSupers.SILVER_IMPACT, SaiyanKitSignature.BLITZ_MASTERED, SaiyanKitSignature.SILVER_DRAGON, SaiyanKit.BEAM } };
		for (Object[] w : want) {
			SaiyanForm f = (SaiyanForm) w[0];
			String[] ids = SaiyanAbilityManager.idsOf(f, AbilitySlot.SLOT_4);
			helper.assertTrue(w[1].equals(ids[0]), "Z tap in " + f + ": " + ids[0]);
			helper.assertTrue(w[2].equals(SaiyanAbilityManager.heldOf(f, AbilitySlot.SLOT_4)), "hold Z in " + f);
			helper.assertTrue(w[3].equals(ids[1]), "Shift+Z in " + f + ": " + ids[1]);
			helper.assertTrue(w[4].equals(SaiyanKitSignature.beamFor(f)) && w[4].equals(SaiyanAbilityManager.heldOf(f, AbilitySlot.SLOT_2)), "hold G in " + f);
			helper.assertTrue(SaiyanKit.AFTERIMAGE.equals(SaiyanAbilityManager.idsOf(f, AbilitySlot.SLOT_3)[1]), "Afterimage stays on Shift+X");
			helper.assertTrue(SaiyanKitSignature.is((String) w[1]) || SaiyanKit.SPIRIT_BOMB.equals(w[1]), "a known move");
			helper.assertTrue(SaiyanKit.maxCooldown((String) w[2]) > 1 && SaiyanKit.maxCooldown((String) w[3]) > 1, "each has its cooldown: " + f);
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

	/** v0.18.7: a Z tap through the key manager still raises Kaioken a step (and fires the Kaioken Attack). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aZTapStillRaisesKaioken(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_1);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_4, true);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_4, false);
		helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_2, "up to x3: " + com.projecthero.mod.saiyan.Saiyan.form(p));
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.KAIOKEN_RAISE) > 0, "the Kaioken Attack fired");
		helper.succeed();
	}

	/** v0.18.7: holding Z in Kaioken is the Kaioken Burst, not a step down; stepping down is on the form wheel. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void holdingZInKaiokenIsTheBurstAndTheWheelStepsDown(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_3);
		helper.assertTrue(com.projecthero.mod.saiyan.SaiyanForms.wheel(p).containsAll(java.util.List.of(SaiyanForm.KAIOKEN_1, SaiyanForm.KAIOKEN_2))
				&& !com.projecthero.mod.saiyan.SaiyanForms.wheel(p).contains(SaiyanForm.KAIOKEN_3)
				&& !com.projecthero.mod.saiyan.SaiyanForms.wheel(p).contains(SaiyanForm.KAIOKEN_10), "the lower steps are on the wheel: " + com.projecthero.mod.saiyan.SaiyanForms.wheel(p));
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_4, true);
		helper.onEachTick(() -> SaiyanAbilityManager.tick(p));
		helper.runAfterDelay(SaiyanAbilityManager.Z_HOLD_TICKS + 2, () -> {
			SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_4, false);
			helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_3, "still x4: " + com.projecthero.mod.saiyan.Saiyan.form(p));
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSupers.KAIOKEN_BURST) > 0, "the Kaioken Burst fired");
			helper.assertTrue(com.projecthero.mod.saiyan.SaiyanForms.enter(p, SaiyanForm.KAIOKEN_1) && com.projecthero.mod.saiyan.Saiyan.form(p) == SaiyanForm.KAIOKEN_1,
					"the wheel's x2 steps down: " + com.projecthero.mod.saiyan.Saiyan.form(p));
			helper.assertTrue(!com.projecthero.mod.saiyan.SaiyanForms.enter(p, SaiyanForm.KAIOKEN_3), "but never up");
			helper.succeed();
		});
	}

	/** v0.18.7: the new supers land with each form's damage; teleports fail safely with no target. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void explosiveWaveHitsEveryoneRound(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ);
		Zombie a = target(helper, 0, 3), b = target(helper, 3, 0);
		SaiyanKit.press(p, SaiyanKitSupers.EXPLOSIVE_WAVE, true);
		helper.runAfterDelay(4, () -> {
			double want = at(SaiyanKitSupers.EXPLOSIVE_WAVE_DMG, SaiyanForm.SSJ.power);
			near(helper, taken(a), want, EPS, "in front");
			near(helper, taken(b), want, EPS, "aside");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void teleportSupersNeedATarget(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ);
		net.minecraft.world.phys.Vec3 at = p.position();
		SaiyanKit.press(p, SaiyanKitSupers.IT_SMASH, true);
		helper.assertTrue(p.position().distanceTo(at) < 0.01, "stays put");
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSupers.IT_SMASH) == 0, "no cooldown spent");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void godSpeedStrikeBlinksBehindAndHits(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSG);
		Zombie t = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKitSupers.GOD_SPEED, true);
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(taken(t) > 0, "it landed: " + taken(t));
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	/**
	 * v0.18.7 (user: "make the range 50 blocks"): both Dragon Fists reach a target 45 blocks away and refuse one 55 away (no cast, no
	 * cooldown). Up above the 8x8 barrier cage, looking straight up: a sideways 45-block lane crossed the neighbouring tests' builds on CI
	 * (no line of sight, so no lock-on), while the column over this test's own footprint holds nothing but air.
	 */
	private static Zombie farTarget(GameTestHelper helper, ServerPlayer p, double d) {
		p.moveTo(p.getX(), p.getY() + 30.0, p.getZ(), 0f, -90f);
		p.setYHeadRot(0f);
		return overhead(helper, p, d);
	}

	/** A target {@code d} blocks straight above the player's eyes (its feet, the near end). */
	private static Zombie overhead(GameTestHelper helper, ServerPlayer p, double d) {
		Zombie t = target(helper, 0, 0);
		t.moveTo(p.getX(), p.getEyeY() + d, p.getZ(), 180f, 0f);
		return t;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void dragonFistsReach45BlocksButNot55(GameTestHelper helper) {
		helper.assertTrue(SaiyanKitSignature.DRAGON_FIST_REACH == 50.0 && SaiyanKitSignature.DRAGON_EXPLOSION_REACH == 50.0, "both reach 50 blocks");
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ3);
		Zombie far = farTarget(helper, p, 55);
		SaiyanKit.press(p, SaiyanKitSignature.DRAGON_FIST, true);
		helper.assertTrue(SaiyanKit.running(p) == null && SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.DRAGON_FIST) == 0,
				"55 blocks: out of reach, no cast and no cooldown");
		Zombie near45 = overhead(helper, p, 45);
		SaiyanKit.press(p, SaiyanKitSignature.DRAGON_FIST, true);
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.DRAGON_FIST) > 0, "45 blocks: it fires");
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(taken(near45) > 0, "the golden dragon hits at 45 blocks: " + taken(near45));
			helper.assertTrue(taken(far) == 0f, "and nothing past 50: " + taken(far));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void dragonFistExplosionReaches45BlocksButNot55(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ4);
		Zombie far = farTarget(helper, p, 55);
		SaiyanKit.press(p, SaiyanKitSignature.DRAGON_EXPLOSION, true);
		helper.assertTrue(SaiyanKit.running(p) == null && SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.DRAGON_EXPLOSION) == 0,
				"55 blocks: out of reach, no cast and no cooldown");
		far.discard();
		Zombie near45 = overhead(helper, p, 45);
		SaiyanKit.press(p, SaiyanKitSignature.DRAGON_EXPLOSION, true);
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(taken(near45) > 0, "the red dragon hits at 45 blocks: " + taken(near45));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void supersKeepEachFormsTier(GameTestHelper helper) {
		// v0.18.7 (user: "keep it matching thor"): the top non-ultimate tier reaches Thor's 60, Ultra Instinct up to 100
		helper.assertTrue(SaiyanKitSupers.X20_BURST_DMG[1] == 60f && SaiyanKitSupers.SILVER_IMPACT_DMG[1] >= 70f && SaiyanKitSupers.SILVER_IMPACT_DMG[1] <= 100f, "the top tier reaches 60");
		helper.assertTrue(SaiyanKitSupers.EXPLOSIVE_WAVE_DMG[0] * 2f == SaiyanKitSupers.EXPLOSIVE_WAVE_DMG[1] && SaiyanKitSupers.EXPLOSIVE_WAVE_DMG[1] >= 45f, "SSJ halves at 0% and sits in Thor's band");
		helper.assertTrue(SaiyanKitSupers.DIVINE_PALM_DMG[1] > SaiyanKitSupers.EXPLOSIVE_WAVE_DMG[1] && SaiyanKitSupers.BLUE_NOVA_DMG[1] >= SaiyanKitSupers.DIVINE_PALM_DMG[1],
				"the tiers climb");
		helper.succeed();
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
