package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import java.util.List;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.GrantChoices;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanApeControl;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanPath;
import com.projecthero.mod.saiyan.SaiyanUltraEgo;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.kit.SaiyanKitSupers;
import com.projecthero.mod.saiyan.kit.VegetaKit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;

/** v0.18.7 the Vegeta path ({@code SaiyanPath}, docs/SAIYAN_VEGETA_PATH_DESIGN.md): the choice, the Prince's moves and forms. */
public class SaiyanVegetaPathGameTests implements FabricGameTest {
	/** A Saiyan on the Prince's path, in {@code form}, with every form his path allows unlocked. */
	private static ServerPlayer prince(GameTestHelper helper, SaiyanForm form) {
		ServerPlayer p = saiyan(helper);
		SaiyanPath.set(p, true);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, form);
		return p;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thePathIsChosenOnceOfferedAndSaved(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!SaiyanPath.vegeta(p) && !SaiyanPath.pending(p), "a new Saiyan is on Kakarot's path, nothing asked");
		helper.assertTrue(GrantChoices.has(Saiyan.KEY), "the Saiyan grant comes with a choice");
		helper.assertTrue(!GrantChoices.choose(p, Saiyan.KEY, "vegeta"), "no answer is taken unless the question is open");
		SaiyanPath.offer(p);
		helper.assertTrue(SaiyanPath.pending(p), "the question stays open until answered (it reopens on join)");
		helper.assertTrue(GrantChoices.choose(p, Saiyan.KEY, "prince"), "the Prince's path (by its alias)");
		helper.assertTrue(SaiyanPath.vegeta(p) && !SaiyanPath.pending(p), "the Prince's path, saved");
		helper.assertTrue(Saiyan.state(p).get(SaiyanState.HAIR_VEGETA) == 1L, "Vegeta's hair by default");
		helper.assertTrue(Saiyan.state(p).copy().get(SaiyanPath.KEY) == SaiyanPath.VEGETA, "kept in the saved state");
		helper.assertTrue(!GrantChoices.choose(p, Saiyan.KEY, "goku") && SaiyanPath.vegeta(p), "and asked only once");
		// the grant command's named option
		ServerPlayer k = saiyan(helper);
		GrantChoices.markPending(k, Saiyan.KEY);
		helper.assertTrue(GrantChoices.choose(k, Saiyan.KEY, "goku") && !SaiyanPath.vegeta(k), "Kakarot's path when named");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thePrincesKeysGiveThePrincesMoves(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.BASE);
		helper.assertTrue(SaiyanKit.GALICK.equals(SaiyanAbilityManager.heldOf(p, SaiyanForm.BASE, AbilitySlot.SLOT_2)), "hold G: the Galick Gun");
		helper.assertTrue(VegetaKit.FINAL_FLASH.equals(SaiyanAbilityManager.heldOf(p, SaiyanForm.BASE, AbilitySlot.SLOT_4)), "hold Z: the Final Flash");
		helper.assertTrue(VegetaKit.DIRTY_FIREWORKS.equals(SaiyanAbilityManager.idsOf(p, SaiyanForm.BASE, AbilitySlot.SLOT_4)[0]), "tap Z: Dirty Fireworks");
		helper.assertTrue(VegetaKit.BIG_BANG.equals(SaiyanAbilityManager.idsOf(p, SaiyanForm.SSJ3, AbilitySlot.SLOT_4)[0]), "SSJ3 tap Z: the Big Bang Attack");
		helper.assertTrue(VegetaKit.SUPER_GALICK.equals(SaiyanAbilityManager.heldOf(p, SaiyanForm.SSJ, AbilitySlot.SLOT_2)), "SSJ hold G: Super Galick Gun");
		helper.assertTrue(VegetaKit.EVOLVED_CANNON.equals(SaiyanAbilityManager.heldOf(p, SaiyanForm.SSB_EVOLVED, AbilitySlot.SLOT_2)), "Blue Evolved's beam");
		helper.assertTrue(SaiyanKitSupers.EGO_STRIKE.equals(SaiyanAbilityManager.idsOf(p, SaiyanForm.ULTRA_EGO, AbilitySlot.SLOT_4)[0]), "Ultra Ego tap Z");
		// Instant Transmission stays: hold X is the same on both paths
		helper.assertTrue(java.util.Objects.equals(SaiyanAbilityManager.heldOf(p, SaiyanForm.BASE, AbilitySlot.SLOT_3),
				SaiyanAbilityManager.heldOf(SaiyanForm.BASE, AbilitySlot.SLOT_3, false)), "X is the same as Kakarot's");
		helper.assertTrue(SaiyanKit.BEAM.equals(SaiyanAbilityManager.heldOf(SaiyanForm.BASE, AbilitySlot.SLOT_2, false)), "Kakarot keeps the Kamehameha");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void theGalickGunFiresAndHits(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.BASE);
		Zombie z = target(helper, 0, 4);
		SaiyanKit.press(p, SaiyanKit.GALICK, true);
		helper.assertTrue(SaiyanKit.busy(p), "charging");
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST + 1, () -> SaiyanKit.press(p, SaiyanKit.GALICK, false));
		helper.onEachTick(() -> {
			if (SaiyanKit.running(p) == null && taken(z) > 0f && SaiyanKit.cooldownRemaining(p, SaiyanKit.GALICK) > 0) {
				helper.succeed();
			}
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theFinalFlashNeedsItsChargeThenHitsHard(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.BASE);
		Zombie z = target(helper, 0, 4);
		SaiyanKit.press(p, VegetaKit.FINAL_FLASH, true);
		SaiyanKit.press(p, VegetaKit.FINAL_FLASH, false); // let go at once: it keeps charging to its 3 s
		helper.runAfterDelay(VegetaKit.FINAL_FLASH_CAST - 10, () -> helper.assertTrue(taken(z) == 0f && SaiyanKit.running(p) != null, "still charging at 2.5 s"));
		helper.onEachTick(() -> {
			if (SaiyanKit.running(p) == null && taken(z) > 0f) {
				helper.assertTrue(taken(z) >= 100f || z.isDeadOrDying(), "a huge beam: " + taken(z));
				helper.assertTrue(SaiyanKit.cooldownRemaining(p, VegetaKit.FINAL_FLASH) > VegetaKit.maxCooldown(VegetaKit.FINAL_FLASH) - 200, "the Spirit Bomb's 3 min cooldown");
				helper.succeed();
			}
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theBigBangAttackBurstsInASphere(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.SSJ3);
		Zombie z = target(helper, 0, 5), beside = target(helper, 1.5, 5);
		SaiyanKit.press(p, VegetaKit.BIG_BANG, true);
		SaiyanKit.press(p, VegetaKit.BIG_BANG, false);
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, VegetaKit.BIG_BANG) > 0, "fired");
		helper.onEachTick(() -> {
			if (taken(z) > 0f && taken(beside) > 0f) {
				helper.assertTrue(taken(z) >= taken(beside) - 0.01f, "the heart hurts most");
				helper.succeed();
			}
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thePrinceHasNoKaiokenOrUltraInstinct(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.BASE);
		for (SaiyanForm f : List.of(SaiyanForm.KAIOKEN_1, SaiyanForm.KAIOKEN_3, SaiyanForm.KAIOKEN_20, SaiyanForm.SSB_KAIOKEN, SaiyanForm.UI_SIGN, SaiyanForm.MASTERED_UI)) {
			helper.assertTrue(!SaiyanForms.unlocked(p, f), "no " + f + " on the Prince's path");
			helper.assertTrue(!SaiyanForms.enter(p, f), "and no way in: " + f);
		}
		List<SaiyanForm> wheel = SaiyanForms.wheel(p);
		helper.assertTrue(wheel.contains(SaiyanForm.SSB_EVOLVED) && wheel.contains(SaiyanForm.ULTRA_EGO) && wheel.contains(SaiyanForm.SSJ4), "his forms: " + wheel);
		helper.assertTrue(wheel.stream().noneMatch(SaiyanForm::kaioken), "no Kaioken on his wheel: " + wheel);
		SaiyanForms.set(p, SaiyanForm.SSJ);
		SaiyanForms.set(p, SaiyanForm.BASE);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "Base");
		// Kakarot never sees the Prince's two
		ServerPlayer k = saiyan(helper, SaiyanForm.BASE);
		helper.assertTrue(!SaiyanForms.unlocked(k, SaiyanForm.SSB_EVOLVED) && !SaiyanForms.unlocked(k, SaiyanForm.ULTRA_EGO), "not on Kakarot's path");
		helper.assertTrue(SaiyanForms.unlocked(k, SaiyanForm.KAIOKEN_1), "Kakarot keeps Kaioken");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void ultraEgoStacksOnEveryHitTakenAndFades(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.ULTRA_EGO);
		Zombie z = target(helper, 0, 2);
		float base = Saiyan.power(p);
		float hp = p.getHealth();
		helper.onEachTick(() -> SaiyanUltraEgo.tick(p));
		hit(p, z, 1f);
		helper.runAfterDelay(SaiyanUltraEgo.GAP + 1, () -> hit(p, z, 1f));
		helper.runAfterDelay(2 * SaiyanUltraEgo.GAP + 2, () -> {
			hit(p, z, 1f);
			helper.assertTrue(SaiyanUltraEgo.stacks(p) == 3, "three hits, three stacks: " + SaiyanUltraEgo.stacks(p));
			near(helper, Saiyan.power(p) - base, 3 * SaiyanUltraEgo.PER_STACK, 1.0e-4, "+5% Power a stack");
			helper.assertTrue(p.getHealth() < hp, "every hit lands: he never dodges");
			SaiyanUltraEgo.add(p, 50);
			helper.assertTrue(SaiyanUltraEgo.stacks(p) == SaiyanUltraEgo.MAX, "capped at " + SaiyanUltraEgo.MAX);
		});
		int quiet = 2 * SaiyanUltraEgo.GAP + 2 + SaiyanUltraEgo.HOLD + 2 * SaiyanUltraEgo.DECAY + 4;
		helper.runAfterDelay(quiet, () -> {
			int left = SaiyanUltraEgo.stacks(p);
			helper.assertTrue(left < SaiyanUltraEgo.MAX && left >= SaiyanUltraEgo.MAX - 4, "one fades a second after 4 s unhit: " + left);
			SaiyanForms.set(p, SaiyanForm.SSB);
			SaiyanUltraEgo.tick(p);
			helper.assertTrue(SaiyanUltraEgo.stacks(p) == 0, "gone outside the form");
			helper.succeed();
		});
	}

	/**
	 * v0.18.7 (user: "a maximum of a 50% increase", "shrug off 70% of damage without stacks and 90% of damage with max stacks"): each stack is
	 * +5% Power and +2% toughness, 10 at most; 70% bare, 80% at 5, 90% at 10. A 20 magic hit (past armour, not difficulty-scaled) lands as 6 bare
	 * and 2 at 10 stacks.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraEgoToughensAndHitsHarderWithStacks(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.ULTRA_EGO);
		helper.assertTrue(SaiyanUltraEgo.MAX == 10, "10 stacks at most");
		near(helper, SaiyanUltraEgo.tough(p), 0.70f, 1.0e-4, "70% bare");
		float hp = p.getMaxHealth();
		p.setHealth(hp);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), 20f);
		near(helper, hp - p.getHealth(), 6f, 0.01, "bare: 20 lands as 6");
		helper.assertTrue(SaiyanUltraEgo.stacks(p) == 0, "a hit from no one is no stack");
		float lastPower = Saiyan.power(p), lastTough = SaiyanUltraEgo.tough(p);
		for (int i = 1; i <= SaiyanUltraEgo.MAX; i++) {
			SaiyanUltraEgo.add(p, 1);
			near(helper, Saiyan.power(p) - lastPower, 0.05f, 1.0e-4, "+5% Power for stack " + i);
			near(helper, SaiyanUltraEgo.tough(p) - lastTough, 0.02f, 1.0e-4, "+2% toughness for stack " + i);
			lastPower = Saiyan.power(p);
			lastTough = SaiyanUltraEgo.tough(p);
			if (i == 5) {
				near(helper, lastTough, 0.80f, 1.0e-4, "80% at 5");
			}
		}
		near(helper, lastTough, 0.90f, 1.0e-4, "90% at 10");
		SaiyanUltraEgo.add(p, 5);
		near(helper, Saiyan.power(p) - lastPower, 0f, 1.0e-4, "no Power past 10");
		near(helper, SaiyanUltraEgo.tough(p), 0.90f, 1.0e-4, "still 90% past 10");
		p.setHealth(hp);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), 20f);
		near(helper, hp - p.getHealth(), 2f, 0.01, "10 stacks: 20 lands as 2");
		helper.succeed();
	}

	/**
	 * v0.18.7 (user: "give it exhaustion aswell ... make it last as long as ultra instinct"): the Exhaustion meter takes as long as Mastered
	 * UI's full Ki bar (max Ki / 2.25 a second): 889 ticks at 100 Ki, 1778 at 200; a tick short he stays, full he drops to Base, Exhausted,
	 * with the staged recovery.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraEgoExhaustionLastsAsLongAsMasteredsKi(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.ULTRA_EGO);
		for (int bonus : new int[] { 0, 100 }) {
			Saiyan.state(p).progress.put(Saiyan.ZENKAI, (long) bonus);
			float ki = Saiyan.kiMax(p);
			int mastered = Math.round(ki / SaiyanForm.MASTERED_UI.drain * 20f);
			helper.assertTrue(SaiyanUltraEgo.strainMax(p) == mastered, ki + " Ki: " + SaiyanUltraEgo.strainMax(p) + " ticks, Mastered " + mastered);
		}
		helper.assertTrue(SaiyanUltraEgo.strainMax(p) == 1778, "200 Ki: 1778 ticks");
		Saiyan.state(p).progress.put(Saiyan.ZENKAI, 0L);
		helper.assertTrue(SaiyanUltraEgo.strainMax(p) == 889, "100 Ki: 889 ticks");
		long now = p.level().getGameTime();
		Saiyan.state(p).formSince = now - 889 + 1; // a tick short
		helper.assertTrue(SaiyanUltraEgo.strain(p) == 888, "the meter is read off the form's start: " + SaiyanUltraEgo.strain(p));
		SaiyanUltraEgo.tick(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.ULTRA_EGO, "a tick short: still Ultra Ego");
		Saiyan.state(p).formSince = now - 889;
		SaiyanUltraEgo.tick(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && SaiyanForms.exhaustedTicks(p) > 0, "full: Base and Exhausted");
		helper.assertTrue(SaiyanForms.recoveryTicks(p) == com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY && SaiyanForms.recoveryTicks(p, SaiyanForm.ULTRA_EGO) > 0,
				"and the 5-minute staged recovery, Ultra Ego last");
		helper.succeed();
	}

	/** v0.18.7: Shift+H still leaves Ultra Ego early, but starts the full Exhausted state and recovery; death clears it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void shiftHOutOfUltraEgoStartsTheRecovery(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.ULTRA_EGO);
		helper.assertTrue(SaiyanForms.powerDownByHand(p) && Saiyan.form(p) == SaiyanForm.BASE, "Shift+H works in Ultra Ego");
		helper.assertTrue(SaiyanForms.exhaustedTicks(p) > com.projecthero.mod.saiyan.SaiyanConfig.EXHAUSTED - 5, "Exhausted 15 s");
		helper.assertTrue(SaiyanForms.recoveryTicks(p) == com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY && SaiyanForms.lockoutTicks(p) == 0, "the staged recovery");
		SaiyanForms.clearExhaustion(p);
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.SSB_EVOLVED) != null && SaiyanForms.recoveryTicks(p, SaiyanForm.SSB_EVOLVED) == 4 * 1200,
				"Blue Evolved in 4 minutes");
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(SaiyanForms.recoveryTicks(p) == 0, "death clears it");
		helper.succeed();
	}

	/** v0.18.7 (user: "No, clear it in Trials"): the Trials reset out of a top form starts no recovery, and one already running is cleared too. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aTrialsResetLeavesNoRecovery(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.ULTRA_EGO);
		com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "back to Base");
		helper.assertTrue(SaiyanForms.exhaustedTicks(p) == 0 && SaiyanForms.recoveryTicks(p) == 0 && SaiyanForms.lockoutTicks(p) == 0,
				"no Exhausted, recovery or lockout after the Trials reset");
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.ULTRA_EGO) == null, "Ultra Ego open for the next match");
		SaiyanForms.set(p, SaiyanForm.ULTRA_EGO);
		SaiyanForms.powerDownByHand(p); // Shift+H mid-match: the recovery runs...
		helper.assertTrue(SaiyanForms.recoveryTicks(p) > 0 && SaiyanForms.exhaustedTicks(p) > 0, "Shift+H still starts it");
		com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p); // ...until the match ends
		helper.assertTrue(SaiyanForms.exhaustedTicks(p) == 0 && SaiyanForms.recoveryTicks(p) == 0, "the next match starts fresh");
		helper.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "the Exhausted slowness is gone");
		SaiyanForms.set(p, SaiyanForm.ULTRA_EGO);
		SaiyanForms.powerDown(p); // other forced resets (the moon) keep starting it
		helper.assertTrue(SaiyanForms.recoveryTicks(p) == com.projecthero.mod.saiyan.SaiyanConfig.RECOVERY, "the moon's reset still starts the recovery");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 260)
	public void thePrincesGreatApeNeverSurges(GameTestHelper helper) {
		ServerPlayer p = prince(helper, SaiyanForm.BASE);
		helper.assertTrue(com.projecthero.mod.saiyan.SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the moon's change");
		helper.onEachTick(() -> helper.assertTrue(!SaiyanApeControl.surging(p) && !SaiyanApeControl.lost(p), "no Chain Break, no rampage"));
		helper.runAfterDelay(com.projecthero.mod.saiyan.ape.ApeConfig.GROW_TICKS + com.projecthero.mod.saiyan.SaiyanConfig.SURGE_FIRST + 40, () -> {
			helper.assertTrue(Saiyan.form(p).ape(), "still his to command");
			com.projecthero.mod.saiyan.SaiyanMoon.setTail(p, false);
			com.projecthero.mod.saiyan.ape.SaiyanApe.INSTANCE.exit(p, true);
			helper.succeed();
		});
	}

	/**
	 * v0.18.7 (user: "keep it matching thor"): at 100% Power every super outside Ultra Instinct / Ultra Ego sits in Thor's bands (strikes up to
	 * 30, areas and big hitters up to 60), the ultimate forms' 70-100; climbing forms still climbs; the per-hit caps are Thor's 60 and 100.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void saiyanDamageMatchesThorsBands(GameTestHelper helper) {
		helper.assertTrue(SaiyanKit.maxHit(SaiyanForm.SSB_KAIOKEN) == com.projecthero.mod.power.ThorKit.MAX_HIT, "Thor's 60 a hit");
		for (SaiyanForm f : List.of(SaiyanForm.UI_SIGN, SaiyanForm.MASTERED_UI, SaiyanForm.ULTRA_EGO)) {
			helper.assertTrue(SaiyanKit.maxHit(f) == 100f, "100 a hit in " + f);
		}
		float[][] strikes = { com.projecthero.mod.saiyan.kit.SaiyanKitSignature.POWER_POLE_DMG, SaiyanKitSupers.AFTERIMAGE_STRIKE_DMG, SaiyanKitSupers.IT_SMASH_DMG,
				SaiyanKitSupers.THUNDER_KNEE_DMG, SaiyanKitSupers.LIGHTNING_BLINK_DMG, com.projecthero.mod.saiyan.kit.SaiyanKitSignature.METEOR_CRASH_DMG, VegetaKit.DIRTY_FIREWORKS_DMG };
		for (float[] d : strikes) {
			helper.assertTrue(d[1] <= 30f && d[0] * 2f == d[1], "a strike: " + d[0] + "-" + d[1]);
		}
		float[][] areas = { SaiyanKitSupers.EXPLOSIVE_WAVE_DMG, SaiyanKitSupers.KI_STORM_DMG, SaiyanKitSupers.RED_ERUPTION_DMG, SaiyanKitSupers.DIVINE_PALM_DMG,
				SaiyanKitSupers.BLUE_NOVA_DMG, SaiyanKitSupers.X20_BURST_DMG };
		for (int i = 0; i < areas.length; i++) {
			helper.assertTrue(areas[i][1] >= 45f && areas[i][1] <= 60f, "an area in Thor's ultimate band: " + areas[i][1]);
			helper.assertTrue(i == 0 || areas[i][1] >= areas[i - 1][1], "higher forms hit harder: " + areas[i][1]);
		}
		float[][] ultimate = { SaiyanKitSupers.SILVER_PALM_DMG, SaiyanKitSupers.SILVER_SHOCKWAVE_DMG, SaiyanKitSupers.SILVER_IMPACT_DMG,
				com.projecthero.mod.saiyan.kit.SaiyanKitSignature.BLITZ_DMG, com.projecthero.mod.saiyan.kit.SaiyanKitSignature.BLITZ_MASTERED_DMG,
				SaiyanKitSupers.EGO_STRIKE_DMG, SaiyanKitSupers.EGO_BURST_DMG };
		for (float[] d : ultimate) {
			helper.assertTrue(d[1] >= 70f && d[1] <= 100f, "an ultimate form's super: " + d[1]);
		}
		helper.assertTrue(SaiyanKitSupers.EGO_BLITZ_HIT[1] * SaiyanKitSupers.EGO_BLITZ_HITS <= 100f, "Ego Blitz in all");
		helper.succeed();
	}
}
