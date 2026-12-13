package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.edit;
import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.player;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanApeBridge;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanDamage;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Saiyan forms, the core: the body, Ki, the forms' prices, unlocks and perks, Zenkai, the tail, old saves and the key
 * routing. {@link Saiyan#tick} runs once a game tick whoever calls it, so timed checks measure one tick's step.
 */
public class SaiyanGameTests implements FabricGameTest {
	private static final double EPS = 0.01;

	/** The Ki that comes or goes in one tick, two ticks from now. */
	private static void kiStep(GameTestHelper helper, ServerPlayer p, int at, float want, String what, Runnable then) {
		float[] ki = { 0f };
		helper.runAfterDelay(at, () -> {
			Saiyan.tick(p);
			ki[0] = Saiyan.ki(p);
		});
		helper.runAfterDelay(at + 1, () -> {
			Saiyan.tick(p);
			near(helper, Saiyan.ki(p) - ki[0], want, 0.005, what);
			then.run();
		});
	}

	// ---------------------------------------------------------------- the power and the body

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bloodGrantsThePowerAsTheOnePrimary(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		com.projecthero.mod.kryptonian.Kryptonian.grant(p);
		// v0.18.7: drinking now goes through Vegeta's trial first; drink() is the grant at the end of a won trial
		helper.assertTrue(com.projecthero.mod.saiyan.item.SaiyanBloodItem.drink(p), "the grant after the trial");
		helper.assertTrue(Saiyan.hasPower(p), "drinking Saiyan Blood makes a Saiyan");
		helper.assertTrue(p.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "the bottle comes back");
		helper.assertTrue(!com.projecthero.mod.kryptonian.Kryptonian.hasPower(p), "it replaced the Kryptonian (one Primary)");
		helper.assertTrue(HeroTiers.holdsHero(p, Saiyan.KEY), "HeroTiers knows the key");
		helper.assertTrue(Saiyan.ki(p) == 100f && Saiyan.form(p) == SaiyanForm.BASE && Saiyan.hasTail(p), "100 Ki (v0.18.5: the bar halved), Base, a tail");
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		Saiyan.revoke(p);
		helper.assertTrue(!Saiyan.hasPower(p) && SaiyanForms.has(p, SaiyanForms.SSJ), "revoked; what was earned is kept");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theSaiyanBody(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ServerPlayer human = player(helper);
		double speed = p.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
		Saiyan.grant(p);
		near(helper, p.getMaxHealth(), 40, EPS, "max health");
		near(helper, p.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * 1.3, 0.001, "speed");
		SaiyanForms.set(p, SaiyanForm.KAIOKEN_3);
		near(helper, p.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * 1.6, 0.001, "Kaioken III speed");
		SaiyanForms.set(p, SaiyanForm.SSJ);
		near(helper, p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.5, EPS, "Super Saiyan knockback resistance");
		SaiyanForms.set(p, SaiyanForm.SSJ4);
		near(helper, p.getAttributeValue(Attributes.ARMOR), 8, EPS, "Super Saiyan 4 armour");
		SaiyanForms.set(p, SaiyanForm.BASE);
		near(helper, p.getAttributeValue(Attributes.ARMOR), 0, EPS, "and gone after");
		float before = p.getHealth();
		p.causeFallDamage(20f, 1f, p.damageSources().fall());
		near(helper, p.getHealth(), before, EPS, "no harm from a 20-block fall");
		p.invulnerableTime = 0;
		p.causeFallDamage(120f, 1f, p.damageSources().fall());
		near(helper, p.getHealth(), before, EPS, "v0.18.3: no harm from any fall, 120 blocks included");
		SaiyanForms.set(p, SaiyanForm.SSJ);
		p.invulnerableTime = 0;
		p.causeFallDamage(60f, 1f, p.damageSources().fall());
		near(helper, p.getHealth(), before, EPS, "nor in a form");
		SaiyanForms.set(p, SaiyanForm.BASE);
		float s0 = p.getFoodData().getExhaustionLevel();
		float h0 = human.getFoodData().getExhaustionLevel();
		p.causeFoodExhaustion(1f);
		human.causeFoodExhaustion(1f);
		near(helper, (p.getFoodData().getExhaustionLevel() - s0) / (human.getFoodData().getExhaustionLevel() - h0), 1.25, EPS, "hunger 25% faster");
		Saiyan.revoke(p);
		near(helper, p.getMaxHealth(), 20, EPS, "all gone when revoked");
		helper.succeed();
	}

	// ---------------------------------------------------------------- Ki

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kiComesBackInBaseAndDrainsInAForm(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 50f); // v0.18.5: every Ki rate halved with the bar
		kiStep(helper, p, 1, 0.1f, "Base: +2 a second", () -> {
			SaiyanForms.set(p, SaiyanForm.SSJ2);
		});
		kiStep(helper, p, 4, -0.0375f, "Super Saiyan 2: -0.75 a second", () -> SaiyanForms.set(p, SaiyanForm.SSJ_FULL));
		kiStep(helper, p, 7, 0.09375f, "Full Power: +2 -0.125 a second", helper::succeed);
	}

	/** v0.18.5 (user: "i want the ki bar to be 100 instead of 200 and it can then be raised to 200 via zenkai boosts"). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theKiBarIs100AndZenkaiTakesItTo200(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(Saiyan.kiMax(p) == 100f, "100 with no Zenkai: " + Saiyan.kiMax(p));
		Saiyan.setZenkai(p, SaiyanConfig.ZENKAI_MAX);
		helper.assertTrue(Saiyan.kiMax(p) == 200f, "200 with the full +100: " + Saiyan.kiMax(p));
		Saiyan.setZenkai(p, 500);
		helper.assertTrue(Saiyan.kiMax(p) == 200f, "never past 200");
		helper.assertTrue(SaiyanConfig.ZENKAI_STEP == 5 && SaiyanConfig.ZENKAI_MAX == 100, "Zenkai itself unchanged: +5 a time, up to +100");
		helper.succeed();
	}

	/** Every form's entry and drain are half what they were (the old 200-bar numbers below), so a full bar lasts exactly as long. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void halfTheDrainOnHalfTheBarLastsAsLong(GameTestHelper helper) {
		java.util.Map<SaiyanForm, float[]> old = new java.util.EnumMap<>(SaiyanForm.class); // entry, drain on the 200 bar
		old.put(SaiyanForm.KAIOKEN_1, new float[] { 6f, 2f }); // (x3 / x4 now enter at x2's price: the Kaioken rework, see kaiokenStepsDrainAndBurn)
		old.put(SaiyanForm.SSJ, new float[] { 12f, 1f });
		old.put(SaiyanForm.SSJ_FULL, new float[] { 6f, 0.25f });
		old.put(SaiyanForm.SSJ2, new float[] { 18f, 1.5f });
		old.put(SaiyanForm.SSJ3, new float[] { 30f, 2.25f });
		old.put(SaiyanForm.SSJ4, new float[] { 30f, 2.5f });
		old.put(SaiyanForm.SSG, new float[] { 24f, 2.5f });
		old.put(SaiyanForm.SSB, new float[] { 9f, 3f });
		old.put(SaiyanForm.SSB_KAIOKEN, new float[] { 9f, 4f });
		old.put(SaiyanForm.UI_SIGN, new float[] { 9f, 4f });
		old.put(SaiyanForm.MASTERED_UI, new float[] { 9f, 4.5f });
		for (var e : old.entrySet()) {
			SaiyanForm f = e.getKey();
			near(helper, f.entryKi, 0, EPS, f + " entry (v0.18.5, user: transforming is free)");
			near(helper, f.drain, e.getValue()[1] / 2f, EPS, f + " drain");
			near(helper, SaiyanConfig.KI_MAX / f.drain, 200f / e.getValue()[1], 0.01, f + ": seconds from a full bar to empty");
		}
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ2);
		Saiyan.setKi(p, 50f);
		kiStep(helper, p, 1, -0.75f / 20f, "Super Saiyan 2 really drains 0.75 a second", helper::succeed);
	}

	/** An old save's Zenkai bonus is kept as it is (not halved): +100 is straight to the new 200 maximum. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anOldSavesZenkaiIsKept(GameTestHelper helper) {
		JsonObject old = new JsonObject();
		old.addProperty("has_power", true);
		old.addProperty("ki", 300f);
		JsonObject progress = new JsonObject();
		progress.addProperty(Saiyan.ZENKAI, 100L);
		old.add("progress", progress);
		SaiyanState s = SaiyanState.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
		helper.assertTrue(s.get(Saiyan.ZENKAI) == 100L, "the bonus loads as +100");
		ServerPlayer p = player(helper);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.SAIYAN_STATE, s);
		helper.assertTrue(Saiyan.kiMax(p) == 200f, "a 200 bar: " + Saiyan.kiMax(p));
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.ki(p) <= 200f, "an old 300 Ki is cut to the new top: " + Saiyan.ki(p));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void chargingIsFlatAndHoldsEverythingElse(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 50f);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		helper.assertTrue(Saiyan.charging(p) && Saiyan.kiRegen(p) == 0f, "V held: charging");
		helper.assertTrue(Saiyan.chargeRate(p) == 6.25f, "50 Ki in 8 s (v0.18.5: half of the 100 bar), was " + Saiyan.chargeRate(p));
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_6, true);
		helper.assertTrue(SaiyanKit.running(p) == null, "no moves meanwhile");
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
		helper.assertTrue(!Saiyan.charging(p), "let go: it stops");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void battleHungerPaysLessOftenInAForm(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 50f);
		Saiyan.battleHunger(p, false);
		Saiyan.battleHunger(p, true);
		near(helper, Saiyan.ki(p), 53, EPS, "+1 and +2 in Base (v0.18.5: halved)");
		SaiyanForms.set(p, SaiyanForm.SSJ);
		Saiyan.battleHunger(p, false);
		Saiyan.battleHunger(p, true);
		near(helper, Saiyan.ki(p), 54, EPS, "once every 2 s in a form");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noKiLeavesBaseAndExhausted(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB); // v0.18.2: not Ultra Instinct, whose run-dry lockout SaiyanUltraInstinctGameTests covers
		Saiyan.setKi(p, 0.01f);
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "back to Base, was " + Saiyan.form(p));
			helper.assertTrue(SaiyanForms.exhaustedTicks(p) > SaiyanConfig.EXHAUSTED - 5, "15 s: " + SaiyanForms.exhaustedTicks(p));
			helper.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && p.hasEffect(MobEffects.WEAKNESS), "slow and weak");
			helper.assertTrue(Saiyan.kiRegen(p) == 1f, "half the regen");
			Saiyan.setKi(p, 100f);
			helper.assertTrue(!SaiyanForms.pressNext(p), "can't transform");
			SaiyanForms.clearExhaustion(p);
			helper.assertTrue(!SaiyanForms.enter(p, SaiyanForm.KAIOKEN_1) && SaiyanForms.lockoutTicks(p) > 0, "v0.18.3: past the 15 s, the 30 s lockout still refuses");
			Saiyan.state(p).progress.put(SaiyanForms.LOCKOUT, p.level().getGameTime());
			helper.assertTrue(SaiyanForms.enter(p, SaiyanForm.KAIOKEN_1), "until it is over");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the forms

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hClimbsKaiokenFromTheStart(GameTestHelper helper) {
		// v0.18.5 Kaioken rework: one Kaioken form, always entered at x2 for 3 Ki; Z (not H) moves between the steps
		ServerPlayer p = saiyan(helper);
		near(helper, SaiyanForms.cost(p, SaiyanForm.KAIOKEN_3), 0, EPS, "Kaioken is free to enter (v0.18.5)");
		helper.assertTrue(!SaiyanForms.enter(p, SaiyanForm.SSJ) && !SaiyanForms.enter(p, SaiyanForm.SSG), "the rest is locked");
		helper.assertTrue(SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.KAIOKEN_1, "H: Kaioken x2, was " + Saiyan.form(p));
		near(helper, Saiyan.ki(p), 100, EPS, "no Ki spent");
		helper.assertTrue(!SaiyanForms.pressNext(p), "H goes no higher: Z raises the step");
		helper.assertTrue(!SaiyanForms.enter(p, SaiyanForm.KAIOKEN_3), "nor does the wheel");
		helper.assertTrue(SaiyanForms.wheel(p).stream().filter(f -> f.line == SaiyanForm.Line.KAIOKEN).toList().equals(java.util.List.of(SaiyanForm.KAIOKEN_1)),
				"one Kaioken on the wheel: " + SaiyanForms.wheel(p));
		helper.assertTrue(SaiyanForms.powerDown(p) && Saiyan.form(p) == SaiyanForm.BASE, "Shift+H: Base");
		helper.assertTrue(SaiyanForms.enter(p, SaiyanForm.KAIOKEN_3) && Saiyan.form(p) == SaiyanForm.KAIOKEN_1, "an old x4 pick lands on x2");
		helper.succeed();
	}

	/** v0.18.5 Kaioken rework: each step's Power, speed, drain and burn (the user's table). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenStepsDrainAndBurn(GameTestHelper helper) {
		float[][] want = { { 2, .15f, 1, .5f }, { 3, .25f, 2, 1 }, { 4, .35f, 3, 1.5f }, { 10, .45f, 5, 2.5f }, { 20, .55f, 8, 4 } };
		for (int i = 0; i < want.length; i++) {
			SaiyanForm f = SaiyanForm.KAIOKEN_STEPS[i];
			helper.assertTrue(f.kaiokenTimes() == (int) want[i][0], f + " is x" + f.kaiokenTimes());
			near(helper, f.power, want[i][1], EPS, f + " power");
			near(helper, f.drain, want[i][2], EPS, f + " Ki a second");
			near(helper, f.burn, want[i][3], EPS, f + " health a second");
			near(helper, SaiyanConfig.KAIOKEN_SPEED[i], 0.1 * (i + 1), EPS, f + " speed");
			near(helper, f.entryKi, 0, EPS, f + " entry");
		}
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_20);
		Saiyan.setKi(p, 50f);
		kiStep(helper, p, 1, -8f / 20f, "x20 really drains 8 a second", helper::succeed);
	}

	/** v0.18.5 Kaioken rework: x10 waits for time at x4, x20 for time at x10 (v0.18.7: 3 minutes each, were 10). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenX10WaitsForThreeMinutesInX4(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_3);
		edit(p, s -> { // the test kit unlocks everything: take x10 and x20 back
			s.progress.remove(SaiyanForms.K10);
			s.progress.remove(SaiyanForms.K20);
		});
		helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_10) && !SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_20), "locked at first");
		helper.assertTrue(!com.projecthero.mod.saiyan.kit.SaiyanKaioken.raise(p) && Saiyan.form(p) == SaiyanForm.KAIOKEN_3, "Z at x4 says why and stays");
		edit(p, s -> s.progress.put(SaiyanForms.T_K4, (long) SaiyanConfig.KAIOKEN_X10_TICKS - 10));
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_10), "not early");
		});
		helper.runAfterDelay(20, () -> {
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_10), "3 minutes at x4 opens x10");
			helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_20), "x20 still waits");
			helper.assertTrue(com.projecthero.mod.saiyan.kit.SaiyanKaioken.raise(p) && Saiyan.form(p) == SaiyanForm.KAIOKEN_10, "Z climbs to x10");
			edit(p, s -> s.progress.put(SaiyanForms.T_K10, (long) SaiyanConfig.KAIOKEN_X20_TICKS - 10));
		});
		helper.runAfterDelay(40, () -> {
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_20), "3 minutes at x10 opens x20");
			helper.succeed();
		});
	}

	/** Ticks a clock gained: exactly 0, or one a game tick (the mark may fall either side of a tick's own count). */
	private static boolean ok(long got, long want) {
		return want == 0L ? got == 0L : got >= want && got <= want + 1L;
	}

	/**
	 * v0.18.7 (user: "kaioken x4 for 3 minutes ... kaioken x10 for 3 minutes"): each tick in x4 adds one tick to x10's clock and none to
	 * x20's; each tick in x10 the other way round; x2, x3, Base and other forms add to neither. Step sizes, not totals. Players who
	 * already have x10 / x20 keep them, and the requirement reads "m:ss / 3:00 in Kaioken x4".
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void onlyTimeInTheExactKaiokenStepCounts(GameTestHelper helper) {
		helper.assertTrue(SaiyanConfig.KAIOKEN_X10_TICKS == 3L * 60L * 20L && SaiyanConfig.KAIOKEN_X20_TICKS == 3L * 60L * 20L, "3 minutes each");
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_3);
		edit(p, s -> {
			s.progress.remove(SaiyanForms.K10);
			s.progress.remove(SaiyanForms.K20);
			s.progress.put(SaiyanForms.T_K4, 84L * 20L);
			s.progress.remove(SaiyanForms.T_K10);
		});
		helper.assertTrue(SaiyanForms.requirement(p, SaiyanForm.KAIOKEN_10).getString().equals("1:24 / 3:00 in Kaioken x4"),
				"the progress line: " + SaiyanForms.requirement(p, SaiyanForm.KAIOKEN_10).getString());
		// each phase: set the form, then 10 game ticks (ticked by hand too; Saiyan.tick counts once a game tick), then the clocks' steps
		Object[][] phases = { { SaiyanForm.KAIOKEN_3, 10L, 0L }, { SaiyanForm.KAIOKEN_1, 0L, 0L }, { SaiyanForm.KAIOKEN_2, 0L, 0L },
				{ SaiyanForm.BASE, 0L, 0L }, { SaiyanForm.SSJ, 0L, 0L }, { SaiyanForm.KAIOKEN_10, 0L, 10L } };
		long[] mark = new long[2];
		int step = 14;
		for (int i = 0; i < phases.length; i++) {
			SaiyanForm f = (SaiyanForm) phases[i][0];
			long want4 = (Long) phases[i][1], want10 = (Long) phases[i][2];
			int t0 = 2 + i * step;
			helper.runAfterDelay(t0, () -> {
				if (f == SaiyanForm.KAIOKEN_10) {
					edit(p, s -> s.progress.put(SaiyanForms.K10, 1L));
				}
				SaiyanForms.set(p, f);
				Saiyan.setKi(p, Saiyan.kiMax(p));
			});
			helper.runAfterDelay(t0 + 1, () -> {
				mark[0] = SaiyanForms.clockOf(p, SaiyanForms.T_K4);
				mark[1] = SaiyanForms.clockOf(p, SaiyanForms.T_K10);
			});
			for (int k = 2; k <= 11; k++) {
				helper.runAfterDelay(t0 + k, () -> Saiyan.tick(p));
			}
			helper.runAfterDelay(t0 + 11, () -> {
				long d4 = SaiyanForms.clockOf(p, SaiyanForms.T_K4) - mark[0], d10 = SaiyanForms.clockOf(p, SaiyanForms.T_K10) - mark[1];
				helper.assertTrue(Saiyan.form(p) == f, "still " + f + ": " + Saiyan.form(p));
				// one per game tick: 10, or 11 when the mark fell before that tick's own count
				helper.assertTrue(ok(d4, want4) && ok(d10, want10), "10 ticks in " + f + ": x10's clock +" + d4 + " (want " + want4 + "), x20's +" + d10 + " (want " + want10 + ")");
			});
		}
		helper.runAfterDelay(2 + phases.length * step, () -> {
			helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_20), "x20 not yet");
			// unlocked under the old rule: kept, whatever the clocks say
			edit(p, s -> {
				s.progress.put(SaiyanForms.K20, 1L);
				s.progress.put(SaiyanForms.T_K10, 0L);
			});
		});
		helper.runAfterDelay(4 + phases.length * step, () -> {
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_10) && SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_20), "already unlocked: kept");
			helper.succeed();
		});
	}

	/** v0.18.5 Kaioken rework: a save from inside Kaioken III loads at x4 (the old keys stay). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anOldKaioken3SaveLoadsAtX4(GameTestHelper helper) {
		JsonObject old = new JsonObject();
		old.addProperty("has_power", true);
		old.addProperty("ki", 80f);
		old.addProperty("form", "kaioken_3");
		JsonObject progress = new JsonObject();
		progress.addProperty(SaiyanForms.K3, 1L);
		old.add("progress", progress);
		SaiyanState s = SaiyanState.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
		helper.assertTrue(s.form == SaiyanForm.KAIOKEN_3 && s.form.kaiokenTimes() == 4, "kaioken_3 is x4: " + s.form);
		JsonObject two = old.deepCopy();
		two.addProperty("form", "kaioken_2");
		helper.assertTrue(SaiyanState.CODEC.parse(JsonOps.INSTANCE, two).getOrThrow().form.kaiokenTimes() == 3, "kaioken_2 is x3");
		ServerPlayer p = player(helper);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.SAIYAN_STATE, s);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.KAIOKEN_3, "in Kaioken x4");
		helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.KAIOKEN_10), "the old K3 key opens nothing new");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyFormEntersFreeAndLeavesKiAsItIs(GameTestHelper helper) {
		// v0.18.5 (user: "Drain only, moves free too"): every form, skips included, is free; Ki only drains while a form lasts
		ServerPlayer p = saiyan(helper);
		for (boolean mastered : new boolean[] { false, true }) {
			SaiyanForms.unlockAll(p, true);
			if (!mastered) {
				edit(p, s -> {
					s.progress.remove(SaiyanForms.FULL);
					s.progress.remove(SaiyanForms.K3);
				});
			}
			SaiyanForm first = mastered ? SaiyanForm.SSJ_FULL : SaiyanForm.SSJ;
			SaiyanForm[][] lines = { { SaiyanForm.KAIOKEN_1 }, { first, SaiyanForm.SSJ2, SaiyanForm.SSJ3 },
					{ SaiyanForm.SSJ4 }, { SaiyanForm.SSG, SaiyanForm.SSB, SaiyanForm.SSB_KAIOKEN } };
			for (SaiyanForm[] line : lines) {
				for (SaiyanForm f : line) {
					SaiyanForms.set(p, SaiyanForm.BASE);
					helper.assertTrue(SaiyanForms.cost(p, f) == 0f, f + " costs " + SaiyanForms.cost(p, f) + " from Base");
					Saiyan.setKi(p, 40f);
					helper.assertTrue(SaiyanForms.enter(p, f) && Saiyan.form(p) == f, "enters " + f + ", is " + Saiyan.form(p));
					near(helper, Saiyan.ki(p), 40, EPS, f + " leaves Ki as it is");
				}
			}
		}
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.UI_SIGN) != null && SaiyanForms.refusal(p, SaiyanForm.MASTERED_UI) != null,
				"Ultra Instinct can't be skipped to");
		SaiyanForms.set(p, SaiyanForm.BASE);
		Saiyan.setKi(p, 0.5f);
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.SSJ) != null && !SaiyanForms.enter(p, SaiyanForm.SSJ), "an empty bar can't take a draining form");
		Saiyan.setKi(p, 40f);
		SaiyanForms.enter(p, SaiyanForm.SSJ2);
		kiStep(helper, p, 1, -0.75f / 20f, "and the form still drains", helper::succeed);
	}

	/**
	 * The user's numbers: about 33 s of Mastered Ultra Instinct from a full bar after the normal climb. v0.18.5: the bar is 100 and every
	 * price and drain halved, so a bar with no Zenkai lasts as long as before; Zenkai still adds its full +100 (a 200 bar), now worth more.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void masteredUltraInstinctLastsAsAgreed(GameTestHelper helper) {
		int[][] want = { { 0, 43, 46 }, { 100, 87, 90 } }; // v0.18.5: Mastered fills the bar: 100 / 200 Ki at 2.25 a second
		for (int[] w : want) {
			ServerPlayer p = saiyan(helper);
			SaiyanForms.unlockAll(p, true);
			Saiyan.setZenkai(p, w[0]);
			Saiyan.setKi(p, Saiyan.kiMax(p));
			helper.assertTrue(Saiyan.kiMax(p) == 100f + w[0], "Zenkai raises the bar: " + Saiyan.kiMax(p));
			helper.assertTrue(SaiyanForms.pick(p, SaiyanForm.SSG) && SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.SSB, "God, then Blue");
			helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSB_KAIOKEN, "healthy: H goes to Blue Kaioken");
			p.setHealth(10f);
			helper.assertTrue(SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.UI_SIGN, "at 38% health or less: -Sign-");
			helper.assertTrue(SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.MASTERED_UI, "then Mastered (still low)");
			float secs = Saiyan.ki(p) / Saiyan.kiDrain(p);
			helper.assertTrue(secs >= w[1] && secs <= w[2], (100 + w[0]) + " Ki: " + secs + " s");
			SaiyanForms.powerDown(p);
			p.setHealth(40f); // healthy again, or H would go for -Sign-
			helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSG, "H remembers the line picked on the wheel");
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void transformingShieldsOnceInTenSeconds(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 2);
		float hp = p.getHealth();
		helper.assertTrue(SaiyanForms.pressNext(p), "Kaioken");
		helper.assertTrue(z.getDeltaMovement().z > 0.2, "the shockwave pushes back: " + z.getDeltaMovement());
		hit(p, z, 5f);
		near(helper, p.getHealth(), hp, EPS, "no harm in the first second");
		helper.runAfterDelay(SaiyanConfig.ENTRY_INVULNERABLE + 2, () -> {
			SaiyanForms.pressNext(p);
			float h = p.getHealth();
			hit(p, z, 5f);
			helper.assertTrue(p.getHealth() < h, "not again so soon");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
	public void kaiokenBurnsHealthButNeverTheLastHeart(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_3);
		p.setHealth(4f);
		float[] last = { 4f };
		int[] burns = { 0 };
		helper.onEachTick(() -> {
			Saiyan.tick(p);
			float step = last[0] - p.getHealth();
			if (step > 0.001f) {
				burns[0]++;
				helper.assertTrue(step <= 0.751f, "1.5 HP a second in half-second steps: " + step);
			}
			helper.assertTrue(step >= -0.001f, "no healing meanwhile");
			last[0] = p.getHealth();
			helper.assertTrue(last[0] >= 2f, "never under 1 heart: " + last[0]);
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(burns[0] >= 3 && last[0] == 2f, "down to 1 heart: " + last[0] + " in " + burns[0] + " steps");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void blueKaiokenIsAsToughAsBlueAndCannotHeal(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB_KAIOKEN);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 50f);
		near(helper, 40f - p.getHealth(), 10, EPS, "80% less damage");
		float h = p.getHealth();
		p.heal(5f);
		near(helper, p.getHealth(), h, EPS, "no healing");
		SaiyanForms.set(p, SaiyanForm.SSB);
		p.heal(5f);
		near(helper, p.getHealth(), h + 5, EPS, "Blue heals again");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the unlocks

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void losingAPetAwakensSuperSaiyan(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 5f);
		Saiyan.markBossFight(p); // v0.18.5: only in a boss fight
		Wolf early = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(4.5, 2, 4.5));
		early.tame(p);
		early.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(!SaiyanForms.has(p, SaiyanForms.SSJ), "v0.18.5: not before 15 minutes as a Saiyan");
		edit(p, s -> s.progress.put(SaiyanForms.T_SAIYAN, SaiyanConfig.SSJ_SAIYAN_TICKS));
		Wolf stray = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(4.5, 2, 4.5));
		stray.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(!SaiyanForms.has(p, SaiyanForms.SSJ), "a stray means nothing");
		Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(4.5, 2, 4.5));
		pet.tame(p);
		pet.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(SaiyanForms.has(p, SaiyanForms.SSJ) && Saiyan.form(p) == SaiyanForm.SSJ, "a pet's death awakens it at once");
		near(helper, Saiyan.ki(p), SaiyanConfig.AWAKEN_KI, EPS, "with Ki to use it");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theWitherUnlocksSuperSaiyan2(GameTestHelper helper) {
		ServerPlayer base = saiyan(helper);
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ_FULL);
		edit(p, s -> {
			s.progress.remove(SaiyanForms.SSJ2);
			s.progress.put(SaiyanForms.T_SSJ, SaiyanConfig.SSJ2_TICKS); // v0.18.5: 15 min in Super Saiyan first
		});
		WitherBoss w = EntityType.WITHER.create(helper.getLevel());
		w.setNoAi(true);
		w.setPos(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		helper.getLevel().addFreshEntity(w);
		w.setHealth(1f);
		w.hurt(p.damageSources().playerAttack(p), 50f);
		boolean dead = w.isDeadOrDying();
		w.discard();
		helper.assertTrue(dead, "the Wither is down");
		helper.assertTrue(SaiyanForms.has(p, SaiyanForms.SSJ2), "its killer in Super Saiyan has Super Saiyan 2");
		helper.assertTrue(!SaiyanForms.has(base, SaiyanForms.SSJ2), "a bystander in Base doesn't");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void timeInAFormUnlocksTheNext(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		edit(p, s -> {
			s.progress.put(SaiyanForms.SSJ, 1L);
			s.progress.put(SaiyanForms.T_SSJ, SaiyanConfig.FULL_POWER_TICKS + 5);
			s.progress.put(SaiyanForms.T_SSJ2, SaiyanConfig.SSJ3_TICKS - 1);
			s.progress.put(SaiyanForms.T_SSG, SaiyanConfig.SSB_TICKS - 1);
			s.progress.put(SaiyanForms.T_SSB, SaiyanConfig.SSB_KAIOKEN_TICKS - 1);
			s.form = SaiyanForm.SSJ;
		});
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.SSJ && !SaiyanForms.has(p, SaiyanForms.FULL), "v0.18.5: time alone no longer gives Full Power");
			edit(p, s -> s.progress.put(SaiyanForms.KILLS, SaiyanConfig.FULL_KILLS - 1L));
			Zombie z = target(helper, 0, 2);
			z.hurt(p.damageSources().playerAttack(p), Float.MAX_VALUE);
			helper.assertTrue(SaiyanForms.has(p, SaiyanForms.FULL) && Saiyan.form(p) == SaiyanForm.SSJ_FULL, "the 100th kill in Super Saiyan: Full Power replaces it");
			SaiyanForms.set(p, SaiyanForm.SSJ2);
		});
		helper.runAfterDelay(4, () -> {
			Saiyan.tick(p);
			helper.assertTrue(!SaiyanForms.has(p, SaiyanForms.SSJ3), "30 min of Super Saiyan 2 alone: not yet (it needs the minute's charge)");
			edit(p, s -> {
				s.charging = true;
				s.chargeSince = p.level().getGameTime() - SaiyanConfig.SSJ3_CHARGE;
			});
		});
		helper.runAfterDelay(5, () -> { // Saiyan.tick runs once a game tick
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.has(p, SaiyanForms.SSJ3), "...then a minute's charge in it: 3");
			Saiyan.setCharging(p, false);
			SaiyanForms.set(p, SaiyanForm.SSG);
		});
		helper.runAfterDelay(6, () -> {
			Saiyan.tick(p);
			helper.assertTrue(!SaiyanForms.has(p, SaiyanForms.SSB), "time in God alone never unlocks Blue (the awakening does)");
			SaiyanForms.unlock(p, SaiyanForms.SSB, null);
			SaiyanForms.set(p, SaiyanForm.SSB);
		});
		helper.runAfterDelay(8, () -> {
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.unlocked(p, SaiyanForm.SSB_KAIOKEN), "15 min in Blue: Blue Kaioken");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFlickerTouchesTheNextFormThenDropsToBase(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ);
		edit(p, s -> {
			s.progress.remove(SaiyanForms.SSJ2);
			s.progress.remove(SaiyanForms.SSJ3);
		});
		SaiyanForms.set(p, SaiyanForm.SSJ);
		helper.assertTrue(SaiyanForms.flickerTarget(p) == SaiyanForm.SSJ2, "Super Saiyan can flicker into 2 while 2 is locked");
		Saiyan.setKi(p, Saiyan.kiMax(p));
		edit(p, s -> {
			s.charging = true;
			s.chargeSince = p.level().getGameTime() - 1;
		});
		helper.runAfterDelay(2, () -> {
			for (int i = 0; i <= SaiyanConfig.FLICKER_CHARGE + 2 && !SaiyanForms.flickering(p); i++) {
				Saiyan.setKi(p, Saiyan.kiMax(p));
				SaiyanForms.flickerStep(p, 1);
			}
			helper.assertTrue(SaiyanForms.flickering(p) && Saiyan.form(p) == SaiyanForm.SSJ2, "20 s at full Ki: a flicker of Super Saiyan 2");
			helper.assertTrue(!SaiyanForms.has(p, SaiyanForms.SSJ2), "a flicker unlocks nothing");
			long t2 = SaiyanForms.clockOf(p, SaiyanForms.T_SSJ2);
			Saiyan.tick(p);
			helper.assertTrue(SaiyanForms.clockOf(p, SaiyanForms.T_SSJ2) == t2, "flicker time counts toward no clock");
			SaiyanForms.flickerStep(p, SaiyanConfig.FLICKER_TICKS + 1);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && !SaiyanForms.flickering(p), "after 20 s: all the way back to Base");
			helper.assertTrue(SaiyanForms.flickerCooldown(p) > 0, "then a minute before the next");
			SaiyanForms.unlock(p, SaiyanForms.SSJ2, null);
			SaiyanForms.set(p, SaiyanForm.SSJ);
			helper.assertTrue(SaiyanForms.flickerTarget(p) == null, "once 2 is unlocked its flicker is gone");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theUnlockCommandKeysCoverEveryLockableForm(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		for (SaiyanForm f : new SaiyanForm[] { SaiyanForm.SSJ, SaiyanForm.SSJ_FULL, SaiyanForm.SSJ2, SaiyanForm.SSJ3, SaiyanForm.SSG, SaiyanForm.SSB,
				SaiyanForm.SSB_KAIOKEN, SaiyanForm.UI_SIGN, SaiyanForm.MASTERED_UI }) {
			helper.assertTrue(SaiyanForms.keyOf(f) != null, f.key + " can be unlocked by command");
		}
		SaiyanForms.unlock(p, SaiyanForms.SSJ2, null);
		helper.assertTrue(SaiyanForms.lock(p, SaiyanForm.SSJ2) && !SaiyanForms.has(p, SaiyanForms.SSJ2), "lock takes it away again");
		helper.assertTrue(!SaiyanForms.lock(p, SaiyanForm.SSJ2), "nothing to lock twice");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void zenkaiRaisesMaxKiAfterSurviving(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 2);
		p.setHealth(5f);
		hit(p, z, 2f);
		helper.assertTrue(p.isAlive() && p.getHealth() < 4f, "under 10% health: " + p.getHealth());
		helper.onEachTick(() -> Saiyan.tick(p));
		helper.runAfterDelay(20, () -> helper.assertTrue(Saiyan.kiMax(p) == 100f, "not during the fight"));
		helper.runAfterDelay(SaiyanConfig.COMBAT_OVER + 10, () -> {
			helper.assertTrue(Saiyan.kiMax(p) == 105f, "+5 max Ki once it is over: " + Saiyan.kiMax(p));
			helper.assertTrue(Saiyan.state(p).get(Saiyan.ZENKAI_AT) > helper.getLevel().getGameTime() + SaiyanConfig.ZENKAI_COOLDOWN - 100, "10 min cooldown");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the tail, God's hidden Ki, saves, keys

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superSaiyan4NeedsTheTail(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.BASE);
		helper.assertTrue(SaiyanForms.pick(p, SaiyanForm.SSJ4), "with a tail");
		SaiyanDamage.loseTail(p);
		helper.assertTrue(!Saiyan.hasTail(p) && Saiyan.form(p) == SaiyanForm.BASE, "losing it ends the form");
		helper.assertTrue(!SaiyanForms.pick(p, SaiyanForm.SSJ4), "and it can't come back without one");
		edit(p, s -> s.progress.put(SaiyanMoon.TAIL, helper.getLevel().getGameTime()));
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.hasTail(p), "grown back");
			helper.assertTrue(SaiyanApeBridge.enabled() || !SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "no Great Ape while it is switched off");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void godHidesFromFarMobs(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSG);
		Zombie z = target(helper, 0, 3);
		helper.assertTrue(!Saiyan.hiddenFrom(p, z), "seen up close");
		p.setPos(z.position().add(0, 18, 0));
		z.setTarget(p);
		helper.assertTrue(Saiyan.hiddenFrom(p, z) && z.getTarget() == null, "not from 18 blocks");
		SaiyanForms.set(p, SaiyanForm.SSB);
		helper.assertTrue(!Saiyan.hiddenFrom(p, z), "only as a God");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oldSavesLoadAndNewOnesRoundTrip(GameTestHelper helper) {
		JsonObject old = new JsonObject();
		old.addProperty("has_power", true);
		old.addProperty("ki", 80f);
		old.addProperty("rage", 40f);
		JsonObject ready = new JsonObject();
		ready.addProperty("ui_unlocked", 1);
		old.add("ability_ready_at", ready);
		SaiyanState s = SaiyanState.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
		helper.assertTrue(s.hasPower && s.ki == 80f && s.form == SaiyanForm.BASE && s.has(SaiyanForms.UI), "an old Ultra Instinct unlock is kept");
		s.form = SaiyanForm.SSJ3;
		s.progress.put(Saiyan.ZENKAI, 35L);
		SaiyanState back = SaiyanState.CODEC.parse(JsonOps.INSTANCE, SaiyanState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow();
		helper.assertTrue(back.form == SaiyanForm.SSJ3 && back.get(Saiyan.ZENKAI) == 35L && back.has(SaiyanForms.UI), "round trip");
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.UI, null);
		helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.UI_SIGN), "it counts once Blue is there");
		SaiyanForms.unlock(p, SaiyanForms.SSB, null);
		helper.assertTrue(SaiyanForms.unlocked(p, SaiyanForm.UI_SIGN), "and now it does");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void deathEndsTheFormAndKeepsTheRest(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ3);
		Saiyan.setZenkai(p, 20);
		Saiyan.setKi(p, 3f);
		Saiyan.clearTransient(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.SSJ3, "a new dimension keeps the form");
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && Saiyan.ki(p) == 120f && SaiyanForms.has(p, SaiyanForms.SSJ3), "Base, full Ki, unlocks kept");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void keysRouteToTheMoves(GameTestHelper helper) {
		String[][] want = { { SaiyanKit.RUSH, SaiyanKit.DRAGON_THROW }, { SaiyanKit.KI_BLAST, SaiyanKit.EXPLOSION }, { SaiyanKit.BLINK, SaiyanKit.AFTERIMAGE },
				{ com.projecthero.mod.saiyan.kit.SaiyanKitSignature.POWER_POLE, com.projecthero.mod.saiyan.kit.SaiyanKitSupers.AFTERIMAGE_STRIKE }, /* v0.18.7: hold Z = Spirit Bomb */ { SaiyanAbilityManager.CHARGE, SaiyanKit.FLARE },
				{ SaiyanKit.KIAI, SaiyanKit.BREAKER } };
		AbilitySlot[] slots = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_3, AbilitySlot.SLOT_4, AbilitySlot.SLOT_5, AbilitySlot.SLOT_6 };
		for (int i = 0; i < slots.length; i++) {
			helper.assertTrue(java.util.Arrays.equals(want[i], SaiyanAbilityManager.idsOf(slots[i])), "the moves of " + slots[i]);
		}
		ServerPlayer p = saiyan(helper);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_6, true);
		helper.assertTrue(SaiyanKit.KIAI.equals(SaiyanKit.running(p)), "C: Kiai Burst");
		SaiyanKit.resetCooldowns(p);
		p.setShiftKeyDown(true);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.EXPLOSION) > 0, "Shift+G: Ki Explosion (v0.18.3; hold G is the Kamehameha)");
		SaiyanKit.resetCooldowns(p);
		p.setShiftKeyDown(false);
		for (AbilitySlot s : new AbilitySlot[] { AbilitySlot.SLOT_7, AbilitySlot.SLOT_8 }) {
			SaiyanAbilityManager.handle(p, s, true);
			helper.assertTrue(SaiyanKit.running(p) == null && Saiyan.form(p) == SaiyanForm.BASE, s + " is never a move");
		}
		helper.succeed();
	}
}
