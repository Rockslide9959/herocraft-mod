package com.projecthero.mod.viltrumite;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Viltrumite flight. They never flee (they fight on at low health), cruise slowly and ramp up to a faster
 * chase when the target is far, and their telegraphed Dash Strike bursts at the target then cools down. The target is a no-AI,
 * invulnerable husk (it can be aimed at and punched, never dies, never moves). Assertions are on step sizes and ratios.
 */
public class ViltrumiteFlightGameTests implements FabricGameTest {

	private static ViltrumiteEntity viltrumite(GameTestHelper helper, Vec3 rel, boolean ai) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(rel), 0f, 0f);
		v.setNoAi(!ai);
		v.setPersistenceRequired(); // other tests' mock players may be far away: never despawn mid-test
		helper.getLevel().addFreshEntity(v);
		return v;
	}

	private static Husk dummy(GameTestHelper helper, Vec3 rel) {
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.moveTo(helper.absoluteVec(rel), 0f, 0f);
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.setPersistenceRequired();
		helper.getLevel().addFreshEntity(h);
		return h;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void lowHealthRegularFightsOnAndNeverFlees(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(2.5, 2, 4.5), true);
		Husk h = dummy(helper, new Vec3(5.5, 2, 4.5));
		v.setTarget(h);
		boolean[] attacked = { false };
		double[] worst = { 0 };
		for (int i = 1; i <= 120; i++) {
			helper.runAfterDelay(i, () -> {
				v.setHealth(v.getMaxHealth() * 0.1f); // held at 10%: the old brain fled below 25%
				if (v.getTarget() != h) {
					v.setTarget(h);
				}
				if (v.busyForTest()) {
					attacked[0] = true;
				}
				worst[0] = Math.max(worst[0], v.distanceTo(h));
			});
		}
		helper.runAfterDelay(121, () -> {
			helper.assertTrue(attacked[0], "at 10% health it still starts attacks");
			helper.assertTrue(worst[0] < 8, "and never backs off (furthest it got: " + worst[0] + ")");
			v.discard();
			h.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chaseIsFasterThanCruiseWhenFar(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(2.5, 2, 2.5), false);
		double base = ViltrumKind.REGULAR.speed;
		helper.assertTrue(Math.abs(v.cruiseSpeed() / base - ViltrumiteEntity.CRUISE) < 1e-6, "cruise is its share of the kind's speed");
		helper.assertTrue(Math.abs(v.flySpeed() - v.cruiseSpeed()) < 1e-6, "it starts at cruise");
		double prev = v.flySpeed();
		for (int i = 0; i < 40; i++) {
			double s = v.updateChase(30);
			helper.assertTrue(s >= prev - 1e-9, "a far target only ramps it up");
			helper.assertTrue(s - prev <= (v.chaseSpeed() - v.cruiseSpeed()) * 0.061, "one ramp step is at most 6% of the gap");
			prev = s;
		}
		helper.assertTrue(Math.abs(v.flySpeed() - v.chaseSpeed()) < 1e-6, "far away it reaches full chase");
		helper.assertTrue(v.chaseSpeed() / v.cruiseSpeed() > 1.8, "chase is well above cruise: " + v.chaseSpeed() / v.cruiseSpeed());
		helper.assertTrue(Math.abs(v.cruiseSpeed() * 20 - 5) < 0.1 && Math.abs(v.chaseSpeed() * 20 - 9) < 0.2, "a soldier: 5 blocks a second, 9 in a chase");
		for (int i = 0; i < 20; i++) {
			v.updateChase(3);
		}
		helper.assertTrue(Math.abs(v.flySpeed() - v.cruiseSpeed()) < 1e-6, "close again, it slows back to cruise");
		// a target pulling away (gap growing, though under 12) also ramps it
		v.updateChase(7);
		double before = v.flySpeed();
		v.updateChase(7.5);
		v.updateChase(8.0);
		helper.assertTrue(v.flySpeed() > before, "a growing gap ramps it up too");
		v.discard();

		ViltrumiteBossEntity thula = ViltrumiteMod.boss(ViltrumKind.THULA).create(helper.getLevel());
		ViltrumiteBossEntity kregg = ViltrumiteMod.boss(ViltrumKind.KREGG).create(helper.getLevel());
		ViltrumiteEntity reg = ViltrumiteMod.VILTRUMITE.create(helper.getLevel());
		helper.assertTrue(thula.cruiseSpeed() > reg.cruiseSpeed() && reg.cruiseSpeed() > kregg.cruiseSpeed(),
				"Thula cruises fastest, Kregg slowest");
		helper.assertTrue(Math.abs(thula.cruiseSpeed() / ViltrumKind.THULA.speed - ViltrumiteEntity.CRUISE) < 1e-6
				&& Math.abs(kregg.chaseSpeed() / ViltrumKind.KREGG.speed - ViltrumiteEntity.CHASE) < 1e-6, "every kind scales the same");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void dashStrikeBurstsAtTheTargetThenCoolsDown(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(1.5, 2, 1.5), true);
		LivingEntity h = dummy(helper, new Vec3(6.5, 2, 6.5));
		v.setTarget(h);
		double start = v.distanceTo(h);
		v.dashStrikeForTest();
		helper.assertTrue(v.actForTest().equals("DASH_WIND"), "the wind-up comes first");
		helper.assertTrue(v.dashStrikeCooldown() == ViltrumiteEntity.DASH_STRIKE_CD, "and starts the cooldown");
		double[] last = { start }, biggestStep = { 0 }, windMove = { 0 };
		for (int i = 1; i <= 20; i++) {
			final int tick = i;
			helper.runAfterDelay(i, () -> {
				double d = v.distanceTo(h);
				if (tick < ViltrumiteEntity.DASH_WIND_TICKS) {
					windMove[0] = Math.max(windMove[0], Math.abs(last[0] - d));
				}
				biggestStep[0] = Math.max(biggestStep[0], last[0] - d);
				last[0] = d;
			});
		}
		helper.runAfterDelay(21, () -> {
			helper.assertTrue(windMove[0] < 0.5, "it holds still during the tell (moved " + windMove[0] + " a tick)");
			helper.assertTrue(biggestStep[0] > 1.2, "the burst closes over 1.2 blocks in one tick (got " + biggestStep[0] + ")");
			helper.assertTrue(last[0] < start - 2.0, "it ends up nearer the target: " + start + " -> " + last[0]);
			helper.assertTrue(!v.actForTest().startsWith("DASH"), "the dash is over");
			int cd = v.dashStrikeCooldown();
			helper.assertTrue(cd > 0 && cd < ViltrumiteEntity.DASH_STRIKE_CD, "it is cooling down (" + cd + ")");
			v.discard();
			h.discard();
			helper.succeed();
		});
	}

	/**
	 * v0.18.8: Thula's Braid Lash: it names its target for the client and the blade lands once, for about her punch, from 3.5 blocks. Her AI
	 * is off and the test steps the move itself (a neighbour's mock player would otherwise draw her threat mid-lash).
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void thulaBraidLashHitsFromAFewBlocks(GameTestHelper helper) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ViltrumiteBossEntity thula = ViltrumiteMod.boss(ViltrumKind.THULA).create(helper.getLevel());
		thula.moveTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)), 0f, 0f);
		thula.setNoAi(true);
		thula.setNoGravity(true);
		thula.setPersistenceRequired();
		helper.getLevel().addFreshEntity(thula);
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.moveTo(helper.absoluteVec(new Vec3(4.0, 2, 4.0)), 0f, 0f);
		h.setNoAi(true);
		h.setPersistenceRequired();
		h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		h.setHealth(1000);
		helper.getLevel().addFreshEntity(h);
		thula.setTarget(h);
		thula.startSpecial(ViltrumiteBossEntity.S_LASH);
		boolean[] named = { false };
		int[] hits = { 0 };
		float[] last = { h.getHealth() }, worst = { 0 };
		for (int i = 1; i <= ViltrumiteBossEntity.LASH_END + 4; i++) {
			helper.runAfterDelay(i, () -> {
				if (thula.busyForTest()) {
					thula.actT++;
					thula.tickSpecial(h);
				}
				named[0] |= thula.lashTarget() == h.getId();
				float now = h.getHealth();
				if (now < last[0] - 0.01f) {
					hits[0]++;
					worst[0] = Math.max(worst[0], last[0] - now);
				}
				last[0] = now;
			});
		}
		helper.runAfterDelay(ViltrumiteBossEntity.LASH_END + 5, () -> {
			helper.assertTrue(named[0], "the lash names its target for the client");
			helper.assertTrue(hits[0] == 1, "the blade lands once (hits: " + hits[0] + ")");
			float punch = thula.punch();
			helper.assertTrue(worst[0] > punch * 0.5f && worst[0] < punch * 1.5f, "about her punch: " + worst[0] + " vs " + punch);
			helper.assertTrue(thula.lashTarget() == -1, "and the target is cleared after");
			thula.discard();
			h.discard();
			helper.succeed();
		});
	}
}
