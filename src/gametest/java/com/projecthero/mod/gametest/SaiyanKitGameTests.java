package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.hero.revamp.d.MirrorImageEntity;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Saiyan moves at Power 0% and 100%, that none costs Ki, their cooldowns, and what each form changes. The kit ticks itself at the
 * end of every server tick; mock players don't move, so dashes are checked by what they hit.
 */
public class SaiyanKitGameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	/** Presses {@code id} in {@code form} at a target 2 blocks ahead; after {@code ticks} the damage must be {@code want}. */
	private static void deals(GameTestHelper helper, SaiyanForm form, String id, int ticks, double want) {
		ServerPlayer p = saiyan(helper, form);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.press(p, id, true);
		helper.runAfterDelay(ticks, () -> {
			near(helper, taken(z), want, EPS, id + " in " + form);
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- left click

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void comboIsFourPunchesThenAFinisher(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 100f);
		Zombie z = target(helper, 0, 2);
		for (int i = 0; i < 5; i++) {
			int k = i;
			helper.runAfterDelay(1 + i * (SaiyanKitConfig.COMBO_STEP_TICKS + 1), () -> {
				float before = taken(z);
				float ki = Saiyan.ki(p);
				SaiyanKit.attack(p);
				SaiyanKit.attack(p); // too fast: ignored
				near(helper, taken(z) - before, k < 4 ? 7 : 11, EPS, "hit " + (k + 1));
				near(helper, Saiyan.ki(p) - ki, k < 4 ? 2 : 4, EPS, "Battle Hunger on hit " + (k + 1));
				if (k == 4) {
					helper.assertTrue(z.getDeltaMovement().z > 1.0, "the finisher knocks back: " + z.getDeltaMovement());
					helper.assertTrue(SaiyanKit.comboStep(p) == 0, "the combo starts over");
					helper.succeed();
				}
			});
		}
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fullPowerDoublesAPunch(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.attack(p);
		near(helper, taken(z), 14, EPS, "Mastered Ultra Instinct punch");
		helper.succeed();
	}

	// ---------------------------------------------------------------- R

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void rushDeals20InBase(GameTestHelper helper) {
		deals(helper, SaiyanForm.BASE, SaiyanKit.RUSH, 25, 20);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraRushDeals40(GameTestHelper helper) {
		deals(helper, SaiyanForm.MASTERED_UI, SaiyanKit.RUSH, 30, 40);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void dragonFistPiercesALine(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ3);
		Zombie z = target(helper, 0, 2);
		Zombie behind = target(helper, 0, 5);
		Zombie aside = target(helper, 3.5, 5);
		SaiyanKit.press(p, SaiyanKit.RUSH, true);
		helper.runAfterDelay(30, () -> {
			near(helper, taken(z), 32, EPS, "the one held takes the whole Rush");
			near(helper, taken(behind), 32 * SaiyanKitConfig.RUSH_FINISH_SHARE, EPS, "the one behind takes the dragon");
			near(helper, taken(aside), 0, EPS, "the one aside nothing");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenShortensTheRush(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_1);
		SaiyanKit.press(p, SaiyanKit.RUSH, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.RUSH), SaiyanKitConfig.RUSH_COOLDOWN * 0.7, 1, "30% shorter");
		SaiyanKit.resetCooldowns(p);
		com.projecthero.mod.saiyan.SaiyanForms.set(p, SaiyanForm.SSB_KAIOKEN);
		SaiyanKit.press(p, SaiyanKit.KIAI, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.KIAI), SaiyanKitConfig.KIAI_COOLDOWN * 0.6, 1, "Blue Kaioken: 40% off everything");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void meteorStrikeDeals18(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 2);
		float ki = Saiyan.ki(p);
		SaiyanKit.press(p, SaiyanKit.METEOR, true);
		near(helper, ki - Saiyan.ki(p), 0, EPS, "no Ki (the bar is full)");
		helper.runAfterDelay(50, () -> {
			near(helper, taken(z), 18, EPS, "two blows");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noTargetCostsNothingAndMovesWorkWithoutKi(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		for (String id : new String[] { SaiyanKit.METEOR, SaiyanKit.BLINK }) {
			SaiyanKit.press(p, id, true);
			helper.assertTrue(Saiyan.ki(p) == 200f && SaiyanKit.cooldownRemaining(p, id) == 0, "nobody there: " + id + " is free");
		}
		for (String id : new String[] { SaiyanKit.KI_BLAST, SaiyanKit.BEAM, SaiyanKit.KIAI, SaiyanKit.BREAKER, SaiyanKit.FLARE, SaiyanKit.AFTERIMAGE, SaiyanKit.SPIRIT_BOMB }) {
			Saiyan.setKi(p, 0f);
			SaiyanKit.press(p, id, true);
			helper.assertTrue(Saiyan.ki(p) == 0f && (SaiyanKit.running(p) != null || SaiyanKit.busy(p) || SaiyanKit.cooldownRemaining(p, id) > 0), id + " works at 0 Ki");
			SaiyanKit.cancel(p);
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- G

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void volleyIsSixHomingBlasts(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		Zombie z = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKit.KI_BLAST, true);
		helper.assertTrue(!SaiyanKit.busy(p), "free to move");
		helper.runAfterDelay(60, () -> {
			near(helper, taken(z), 6 * 8, EPS, "six blasts of 8");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void blueVolleyPiercesAndComesBackSooner(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB);
		Zombie z = target(helper, 0, 3);
		Zombie behind = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKit.KI_BLAST, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.KI_BLAST), SaiyanKitConfig.BLAST_COOLDOWN * 0.85, 1, "Blue: 15% off");
		helper.runAfterDelay(60, () -> {
			near(helper, taken(z), 6 * 7.2, EPS, "six blasts at 80%");
			helper.assertTrue(taken(behind) >= 7.1f, "they go on through: " + taken(behind));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fullKamehamehaIs30Damage(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4.5);
		float[] low = { 200f };
		helper.onEachTick(() -> low[0] = Math.min(low[0], Saiyan.ki(p)));
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		near(helper, Saiyan.ki(p), 200, EPS, "no Ki to start");
		helper.assertTrue(SaiyanKit.busy(p), "busy while charging");
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + 10, () -> {
			helper.assertTrue(taken(z) == 0f && SaiyanKit.charge(p) >= 0.999f, "fully charged, nothing hit yet: " + SaiyanKit.charge(p));
			helper.assertTrue(low[0] == 200f, "none for the charge: " + low[0]);
			SaiyanKit.press(p, SaiyanKit.BEAM, false);
		});
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + SaiyanKitConfig.BEAM_FIRE_TICKS + 18, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null, "it ends");
			near(helper, taken(z), 30, EPS, "damage");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) > SaiyanKitConfig.BEAM_COOLDOWN - 15, "18 s cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void kamehamehaJoinsABeamClash(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4.5);
		boolean[] done = { false };
		helper.onEachTick(() -> {
			BeamClash.report(z, z.getEyePosition(), p.getEyePosition().subtract(z.getEyePosition()), 32, 1f, 0x00FF00);
			if (!done[0] && BeamClash.inClash(p)) {
				done[0] = true;
				helper.succeed();
			}
		});
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CHARGE + 1, () -> SaiyanKit.press(p, SaiyanKit.BEAM, false));
	}

	// ---------------------------------------------------------------- X

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void instantTransmissionLandsBehind(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4);
		SaiyanKit.press(p, SaiyanKit.BLINK, true);
		near(helper, Saiyan.ki(p), 200, EPS, "no Ki");
		helper.runAfterDelay(SaiyanKitConfig.BLINK_WINDUP + 3, () -> {
			Vec3 d = p.position().subtract(z.position());
			helper.assertTrue(d.z > 0.8 && d.z < 2.0 && Math.abs(d.x) < 0.3, "behind it: " + d);
			helper.assertTrue(p.getLookAngle().z < -0.8, "facing its back: " + p.getLookAngle());
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void afterimageLeavesADecoy(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		p.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 6.5)));
		Vec3 from = p.position();
		SaiyanKit.press(p, SaiyanKit.AFTERIMAGE, true);
		helper.assertTrue(from.z - p.getZ() > 3.5, "5 blocks back: " + (from.z - p.getZ()));
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(MirrorImageEntity.class, new net.minecraft.world.phys.AABB(from, from).inflate(1.0)).isEmpty(), "a decoy stays");
		helper.succeed();
	}

	// ---------------------------------------------------------------- C

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kiaiBurstHurtsThrowsAndWipesProjectiles(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 3);
		Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
		arrow.setOwner(z);
		arrow.setNoGravity(true);
		arrow.setPos(p.position().add(2, 1, 0));
		helper.getLevel().addFreshEntity(arrow);
		SaiyanKit.press(p, SaiyanKit.KIAI, true);
		helper.runAfterDelay(SaiyanKitConfig.KIAI_WINDUP + 2, () -> {
			near(helper, taken(z), 10, EPS, "damage");
			helper.assertTrue(arrow.isRemoved(), "the arrow is gone");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void earthBreakerHitsAllAround(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie front = target(helper, 0, 5);
		Zombie side = target(helper, 3, 1);
		p.setOnGround(true);
		SaiyanKit.press(p, SaiyanKit.BREAKER, true);
		helper.onEachTick(() -> p.setOnGround(true));
		helper.runAfterDelay(SaiyanKitConfig.BREAKER_RISE + 6, () -> {
			near(helper, taken(front), 16, EPS, "in front");
			near(helper, taken(side), 16, EPS, "beside");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- Shift+Z and the perks

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void solarFlareBlindsButNotBosses(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 3);
		Zombie boss = target(helper, 2, 3);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
		SaiyanKit.press(p, SaiyanKit.FLARE, true);
		helper.assertTrue(z.hasEffect(MobEffects.BLINDNESS) && z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && SaiyanKit.flared(z), "blinded and held");
		helper.assertTrue(!boss.hasEffect(MobEffects.BLINDNESS) && !SaiyanKit.flared(boss), "a boss resists");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superSaiyan2ChainsToThree(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ2);
		Zombie z = target(helper, 0, 2);
		Zombie[] near = { target(helper, 2, 3), target(helper, -2, 3), target(helper, 0, 4), target(helper, 2.5, 4.5) };
		SaiyanKit.attack(p);
		int chained = 0;
		for (Zombie n : near) {
			if (taken(n) > 0f) {
				chained++;
				near(helper, taken(n), taken(z) * 0.4, EPS, "40% of the punch");
			}
		}
		helper.assertTrue(chained == 3, "three of the four, was " + chained);
		float t = taken(z);
		helper.assertTrue(Math.abs(t - 7 * 1.45f) < EPS || Math.abs(t - 14f) < EPS, "a plain punch or a crit: " + t);
		helper.succeed();
	}
}
