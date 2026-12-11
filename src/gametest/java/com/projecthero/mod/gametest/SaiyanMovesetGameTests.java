package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.kit.SaiyanKitSignature;
import com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 the Goku-style moveset (user-approved): Blitz's corridor, the Instant Kamehameha, the Kamehameha's 6-10 s beam, the Spirit
 * Bomb's transform boost, Ultra Instinct's automatic counter and its dodges never repeating. Time checks are on step sizes.
 */
public class SaiyanMovesetGameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	private static double at(float[] range, float power) {
		return range[0] + (range[1] - range[0]) * power;
	}

	/** A stone wall across the whole test floor at relative z, 3 high. */
	private static void wall(GameTestHelper helper, int z) {
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
			}
		}
	}

	private static Vec3 rel(GameTestHelper helper, Vec3 abs) {
		return abs.subtract(helper.absoluteVec(Vec3.ZERO));
	}

	// ---------------------------------------------------------------- Blitz

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void blitzCorridorIsEightWideAndEightTall(GameTestHelper helper) {
		Vec3 from = Vec3.ZERO, to = new Vec3(0, 0, 20);
		helper.assertTrue(SaiyanKitSignature.inBlitzCorridor(from, to, box(3.6, 0, 10)), "3.6 to the side: in (half of 8, plus the body)");
		helper.assertTrue(!SaiyanKitSignature.inBlitzCorridor(from, to, box(4.6, 0, 10)), "4.6 to the side: out");
		helper.assertTrue(SaiyanKitSignature.inBlitzCorridor(from, to, box(0, 4.5, 10)), "4.5 up: in (the band is 8 tall, centred a block up)");
		helper.assertTrue(!SaiyanKitSignature.inBlitzCorridor(from, to, box(0, 5.6, 10)), "5.6 up: over it");
		helper.assertTrue(!SaiyanKitSignature.inBlitzCorridor(from, to, box(0, 0, -1.5)), "behind the start: out");
		helper.assertTrue(!SaiyanKitSignature.inBlitzCorridor(from, to, box(0, 0, 21.5)), "past the end: out");
		helper.succeed();
	}

	/** A zombie-sized body standing at {@code x, y, z}. */
	private static AABB box(double x, double y, double z) {
		return new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.95, z + 0.3);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void blitzHitsOnceInsideNotBehindAndStopsAtAWall(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Vec3 start = helper.absoluteVec(new Vec3(3.5, 2.0, 2.5));
		p.moveTo(start.x, start.y, start.z, 0f, 0f);
		Zombie ahead = target(helper, 2, 3), behind = target(helper, 0, -0.7);
		wall(helper, 7);
		SaiyanKit.press(p, SaiyanKitSignature.BLITZ, true);
		Vec3 end = rel(helper, p.position());
		helper.assertTrue(end.z > 4.0 && end.z < 6.75, "flashed ahead and stopped short of the wall: " + end);
		helper.assertTrue(taken(ahead) == 0f, "the hits land a moment later");
		double want = at(SaiyanKitSignature.BLITZ_DMG, SaiyanForm.UI_SIGN.power);
		helper.runAfterDelay(SaiyanKitSignature.BLITZ_DELAY + 2, () -> {
			near(helper, taken(ahead), want, EPS, "the one in the corridor");
			near(helper, taken(behind), 0, EPS, "not the one behind the start");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.BLITZ) > 0, "cooling down");
		});
		helper.runAfterDelay(SaiyanKitSignature.BLITZ_DELAY + 30, () -> {
			near(helper, taken(ahead), want, EPS, "hit once only");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void masteredBlitzHitsHarderAndComesBackSooner(GameTestHelper helper) {
		helper.assertTrue(SaiyanKitSignature.BLITZ_MASTERED_DMG[0] > SaiyanKitSignature.BLITZ_DMG[0]
				&& SaiyanKitSignature.BLITZ_MASTERED_DMG[1] > SaiyanKitSignature.BLITZ_DMG[1], "more damage");
		helper.assertTrue(SaiyanKitSignature.maxCooldown(SaiyanKitSignature.BLITZ_MASTERED) < SaiyanKitSignature.maxCooldown(SaiyanKitSignature.BLITZ),
				"a shorter cooldown");
		helper.assertTrue(SaiyanKitSignature.BLITZ_MASTERED.equals(SaiyanKitSignature.strongFor(SaiyanForm.MASTERED_UI))
				&& SaiyanKitSignature.BLITZ.equals(SaiyanKitSignature.strongFor(SaiyanForm.UI_SIGN)), "Shift+Z in both Ultra Instincts");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the Kamehameha

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void instantKamehamehaAppearsBesideTheTargetAndFires(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 5.5);
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		helper.runAfterDelay(12, () -> {
			helper.assertTrue(SaiyanKit.chargingBeam(p), "charging");
			helper.assertTrue(SaiyanKit.instantKame(p), "X while charging: Instant Kamehameha");
			helper.assertTrue(p.distanceTo(z) < 3.0 + z.getBbWidth() + 0.6, "right beside them: " + p.distanceTo(z));
			Vec3 look = p.getLookAngle(), to = z.position().add(0, z.getBbHeight() / 2, 0).subtract(p.getEyePosition()).normalize();
			helper.assertTrue(look.dot(to) > 0.95, "facing them");
		});
		helper.runAfterDelay(15, () -> helper.assertTrue(SaiyanKit.BEAM.equals(SaiyanKit.running(p)) && !SaiyanKit.chargingBeam(p), "fired at once"));
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(taken(z) > 0f, "and it hits: " + taken(z));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void instantKamehamehaWithNoTargetGoesAlongTheLookToAWall(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		wall(helper, 6);
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		helper.runAfterDelay(12, () -> {
			helper.assertTrue(SaiyanKit.instantKame(p), "it goes");
			Vec3 r = rel(helper, p.position());
			helper.assertTrue(r.z > 2.4 && r.z < 5.75, "along the look, stopped by the wall: " + r);
			helper.succeed();
		});
	}

	/** v0.18.5 (user): at least 6 s of beam, 10 s from a full charge, in even steps; a pulse each half second. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kamehamehaFiresSixToTenSeconds(GameTestHelper helper) {
		helper.assertTrue(SaiyanKit.kameFireTicks(0f) == 120 && SaiyanKit.kameFireTicks(1f) == 200, "6 s to 10 s");
		int a = SaiyanKit.kameFireTicks(0.25f), b = SaiyanKit.kameFireTicks(0.5f), c = SaiyanKit.kameFireTicks(0.75f);
		helper.assertTrue(b - a == 20 && c - b == 20, "even steps with the charge: " + a + " " + b + " " + c);
		helper.assertTrue(SaiyanKit.beamPulses(SaiyanKit.kameFireTicks(1f)) - SaiyanKit.beamPulses(SaiyanKit.kameFireTicks(0f)) == 8, "a pulse every half second");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void aBarelyChargedKamehamehaStillLastsSixSeconds(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		float[] c = new float[1];
		int release = SaiyanKitConfig.BEAM_MIN_CHARGE + 1;
		helper.runAfterDelay(release, () -> {
			c[0] = SaiyanKit.charge(p);
			SaiyanKit.press(p, SaiyanKit.BEAM, false);
		});
		helper.runAfterDelay(release + 110, () -> helper.assertTrue(SaiyanKit.BEAM.equals(SaiyanKit.running(p)), "still firing at 5.5 s"));
		helper.runAfterDelay(release + 125, () -> {
			int fire = SaiyanKit.kameFireTicks(c[0]);
			helper.assertTrue(fire >= 120, "at least 6 s: " + fire);
		});
		helper.runAfterDelay(release + 220, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null, "over by 11 s");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the Spirit Bomb

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void spiritBombWaitsWhenFullAndATransformationBoostsIt(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		p.setXRot(-60f); // up and away: out over the sky, nowhere near another test
		helper.onEachTick(() -> SaiyanSpiritBomb.tick(p)); // mock players aren't ticked by the server
		SaiyanSpiritBomb.press(p, true);
		float[] base = new float[1];
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 3, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE, "charging");
			SaiyanSpiritBomb.forceChargeForTest(p, 1f);
			near(helper, SaiyanSpiritBomb.boost(p), 1, 1.0e-4, "x1 in Base");
			base[0] = SaiyanSpiritBomb.damageFor(p, 1f, 1f);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 6, () -> SaiyanForms.set(p, SaiyanForm.SSJ));
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 60, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE, "full, it waits for Z (no throw on its own), through the transformation");
			near(helper, SaiyanSpiritBomb.boost(p), 1 + SaiyanForm.SSJ.power, 1.0e-4, "x1.3 in Super Saiyan");
			near(helper, SaiyanSpiritBomb.damageFor(p, 1f, 1f) / base[0], 1 + SaiyanForm.SSJ.power, 1.0e-3, "the form multiplies the bomb");
			SaiyanSpiritBomb.press(p, false);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 62, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.THROW, "let go: thrown");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- Ultra Instinct

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void autoCounterFiresWithoutAKey(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Zombie z = target(helper, 0, 2);
		float hp = p.getHealth();
		SaiyanUltraInstinct.forceRoll(0f);
		try {
			hit(p, z, 4f);
		} finally {
			SaiyanUltraInstinct.forceRoll(null);
		}
		near(helper, p.getHealth(), hp, EPS, "dodged");
		near(helper, taken(z), at(SaiyanKitSignature.COUNTER_DMG, SaiyanForm.UI_SIGN.power), EPS, "countered by itself");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void masteredCountersHarderAndMoreOften(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		Zombie z = target(helper, 0, 2);
		SaiyanUltraInstinct.forceRoll(0f);
		try {
			hit(p, z, 4f);
		} finally {
			SaiyanUltraInstinct.forceRoll(null);
		}
		near(helper, taken(z), at(SaiyanKitSignature.COUNTER_DMG, SaiyanForm.MASTERED_UI.power), EPS, "countered by itself, at 100%");
		helper.assertTrue(SaiyanKitSignature.COUNTER_MASTERED_GAP < SaiyanKitSignature.COUNTER_GAP, "more often than -Sign-");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void dodgesNeverRepeatAndAreTheNewPoses(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Zombie z = target(helper, 0, 2);
		int[] last = { -1 };
		int gap = SaiyanUltraInstinct.DODGE_GAP + 2;
		for (int i = 0; i < 8; i++) {
			int k = i;
			helper.runAfterDelay(1 + i * gap, () -> {
				SaiyanUltraInstinct.forceRoll(0f);
				try {
					hit(p, z, 1f);
				} finally {
					SaiyanUltraInstinct.forceRoll(null);
				}
				int pose = SaiyanUltraInstinct.lastDodge(p);
				helper.assertTrue(SaiyanKit.dodgeAnim(pose), "dodge " + k + " is one of the twelve: " + pose);
				helper.assertTrue(pose != last[0], "dodge " + k + " differs from the one before: " + pose);
				last[0] = pose;
			});
		}
		helper.runAfterDelay(2 + 8 * gap, helper::succeed);
	}

	// ---------------------------------------------------------------- the Silver Kamehameha bends

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void silverKamehamehaCurvesFromTheLookToTheTip(GameTestHelper helper) {
		Vec3[] pts = SaiyanKitSignature.silverPath(Vec3.ZERO, new Vec3(0, 0, 1), new Vec3(6, 0, 0), SaiyanKitSignature.SILVER_SEGMENTS);
		helper.assertTrue(pts.length == SaiyanKitSignature.SILVER_SEGMENTS + 1 && pts[0].equals(Vec3.ZERO) && pts[pts.length - 1].distanceTo(new Vec3(6, 0, 0)) < 1.0e-6,
				"from the hands to the tip");
		helper.assertTrue(pts[1].z > pts[1].x, "it leaves along the look: " + pts[1]);
		Vec3 endDir = pts[pts.length - 1].subtract(pts[pts.length - 2]);
		helper.assertTrue(endDir.x > Math.abs(endDir.z), "and comes in from the side: " + endDir);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
	public void silverKamehamehaBendsToATargetOffToTheSide(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Zombie z = target(helper, 3, 3); // 45 degrees off the look: a straight beam misses it
		SaiyanKitSignature.Beam b = SaiyanKitSignature.SILVER_KAME_BEAM;
		SaiyanKit.press(p, SaiyanKitSignature.SILVER_KAME, true);
		helper.runAfterDelay(b.charge() + 2, () -> SaiyanKit.press(p, SaiyanKitSignature.SILVER_KAME, false));
		helper.runAfterDelay(b.charge() + b.fire() + 12, () -> {
			double all = at(b.damage(), SaiyanForm.UI_SIGN.power);
			helper.assertTrue(taken(z) > all * 0.5 && taken(z) <= all + EPS, "it curved round to them: " + taken(z) + " of " + all);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
	public void silverKamehamehaFollowsASidestep(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.UI_SIGN);
		Zombie z = target(helper, 0, 4);
		SaiyanKitSignature.Beam b = SaiyanKitSignature.SILVER_KAME_BEAM;
		float[] before = new float[1];
		SaiyanKit.press(p, SaiyanKitSignature.SILVER_KAME, true);
		helper.runAfterDelay(b.charge() + 2, () -> SaiyanKit.press(p, SaiyanKitSignature.SILVER_KAME, false));
		helper.runAfterDelay(b.charge() + 16, () -> {
			helper.assertTrue(taken(z) > 0f, "hit straight ahead first");
			Vec3 side = helper.absoluteVec(new Vec3(3.5 - 3, 2.0, 1.5 + 3));
			z.teleportTo(side.x, side.y, side.z); // it sidesteps
			before[0] = taken(z);
		});
		helper.runAfterDelay(b.charge() + b.fire() + 12, () -> {
			helper.assertTrue(taken(z) > before[0], "the beam swung after it: " + before[0] + " -> " + taken(z));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyBlowHasSeveralDodgesToPickFrom(GameTestHelper helper) {
		int all = SaiyanKit.ANIM_DODGE_LAST - SaiyanKit.ANIM_DODGE_FIRST + 1;
		helper.assertTrue(all >= 10, "at least ten dodges: " + all);
		java.util.Set<Integer> used = new java.util.HashSet<>();
		for (int side = 0; side < 4; side++) {
			for (int height = 0; height < 3; height++) {
				for (boolean simple : new boolean[] { true, false }) {
					int[] pool = SaiyanUltraInstinct.dodgesFor(side, height, simple);
					helper.assertTrue(pool.length >= 2, "a choice for side " + side + ", height " + height);
					for (int d : pool) {
						used.add(d);
					}
				}
			}
		}
		helper.assertTrue(used.size() == all, "every dodge gets used: " + used.size());
		helper.succeed();
	}

	/** v0.18.5 (user): no fall damage for any Saiyan, any form (Base included), at the source; other damage still hurts; a human still falls. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void saiyansTakeNoFallDamageInAnyForm(GameTestHelper helper) {
		ServerPlayer human = SaiyanTestKit.player(helper);
		float h0 = human.getHealth();
		human.causeFallDamage(30f, 1f, human.damageSources().fall());
		helper.assertTrue(human.getHealth() < h0, "a human is hurt by a 30-block fall");
		ServerPlayer p = saiyan(helper);
		float before = p.getHealth();
		p.fallDistance = 30f;
		helper.assertTrue(!p.causeFallDamage(30f, 1f, p.damageSources().fall()), "Base: the fall never happens");
		helper.assertTrue(p.fallDistance == 0f, "and the fall distance is cleared");
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().fall(), 8f);
		near(helper, p.getHealth(), before, EPS, "Base: fall-type damage from anywhere else is cancelled too");
		for (SaiyanForm form : new SaiyanForm[] { SaiyanForm.KAIOKEN_3, SaiyanForm.SSJ, SaiyanForm.SSJ4, SaiyanForm.SSB, SaiyanForm.UI_SIGN }) {
			SaiyanForms.unlockAll(p, true);
			SaiyanForms.set(p, form);
			p.invulnerableTime = 0;
			helper.assertTrue(!p.causeFallDamage(80f, 1f, p.damageSources().fall()), form + ": no fall");
			near(helper, p.getHealth(), before, EPS, form + ": no harm from an 80-block fall");
		}
		SaiyanForms.set(p, SaiyanForm.BASE);
		helper.runAfterDelay(30, () -> { // past the moment of invulnerability after changing form
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), 4f);
			helper.assertTrue(p.getHealth() < before, "other damage still hurts a Saiyan");
			helper.succeed();
		});
	}
}
