package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hulk.AntiGamma;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.hulk.HulkConfig;
import com.projecthero.mod.hulk.HulkDamage;
import com.projecthero.mod.hulk.antigamma.AntiGammaItems;
import com.projecthero.mod.hulk.data.HulkState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): the Hulk's rage table row by row, the knockdown with its cooldown, and anti-gamma, which beats him at the first one.
 * Mock players are not reliably ticked by the server, so each test drives {@link Hulk#tick} itself.
 */
public class HulkDefeatV01811GameTests implements FabricGameTest {
	private static ServerPlayer survivor(GameTestHelper helper, Vec3 rel) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(rel);
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** Out as the Hulk, the change over, at {@code rage}, no rampage clock, 200 of his 500 health. */
	private static ServerPlayer hulk(GameTestHelper helper, float rage) {
		ServerPlayer p = survivor(helper, new Vec3(3.5, 2.0, 5.5));
		BlockPos base = BlockPos.containing(p.position());
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, 0, -4), base.offset(3, 7, 2))) {
			helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
		helper.assertTrue(Hulk.grant(p), "the Gamma power is granted");
		Hulk.tryTransform(p);
		helper.assertTrue(Hulk.isHulk(p) && !Hulk.changing(p), "precondition: the Hulk, ready");
		helper.assertTrue(Hulk.rage(p) == 0.0f, "he starts with 0 rage, got " + Hulk.rage(p));
		Hulk.setRage(p, rage);
		edit(p, n -> {
			n.lastCombatAt = now(p);
			n.rules.nextRampageAt = now(p) + 20L * 60L * 10L;
		});
		p.setHealth(200.0f);
		return p;
	}

	/** Someone who may shoot at him: the test server has PvP off. */
	private static ServerPlayer foe(GameTestHelper helper) {
		helper.getLevel().getServer().setPvpAllowed(true);
		return survivor(helper, new Vec3(3.5, 2.0, 1.5));
	}

	private static void pvpOff(GameTestHelper helper) {
		helper.getLevel().getServer().setPvpAllowed(false);
	}

	private static void edit(ServerPlayer p, Consumer<HulkState> change) {
		HulkState n = Hulk.state(p).copy();
		change.accept(n);
		p.setAttached(ModAttachments.HULK_STATE, n);
	}

	private static long now(ServerPlayer p) {
		return p.level().getGameTime();
	}

	private static void suppress(ServerPlayer p, int level) {
		edit(p, n -> {
			n.rules.gammaLevel = level;
			n.rules.gammaDose = 0.0f;
			n.rules.gammaFadeAt = now(p) + HulkConfig.antiGamma().lingerTicks;
		});
	}

	private static float hit(ServerPlayer p, float amount) {
		float before = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), amount);
		return before - p.getHealth();
	}

	private static void near(GameTestHelper helper, float got, float want, String what) {
		helper.assertTrue(Math.abs(got - want) < 0.02f, what + ": wanted " + want + ", got " + got);
	}

	// ---------------------------------------------------------------- the table

	/** One row: what 100 damage does to him, what he regenerates in a second, and what his hits are multiplied by. */
	private static void row(GameTestHelper helper, float low, float high, float shrug, float regen, float damage) {
		ServerPlayer p = hulk(helper, low);
		for (float rage : new float[] { low, high }) {
			Hulk.setRage(p, rage);
			near(helper, HulkConfig.shrug(rage), shrug, "shrug at " + rage);
			near(helper, HulkConfig.regenPerSecond(rage), regen, "regeneration at " + rage);
			near(helper, Hulk.damageMultiplier(p), damage, "damage at " + rage);
			p.setHealth(200.0f);
			near(helper, hit(p, 100.0f), 100.0f * (1.0f - shrug), "100 damage at " + rage + " rage");
		}
		Hulk.setRage(p, low);
		p.setHealth(200.0f);
		// a second of regeneration, by his real tick: count the heals, each is the same share of a second
		int[] heals = { 0 };
		helper.onEachTick(() -> {
			if (heals[0] >= 4) {
				return;
			}
			Hulk.setRage(p, low);
			p.tickCount = 0; // nobody ticks a mock player; he heals on every REGEN_INTERVAL_TICKS-th tick of his own
			float before = p.getHealth();
			Hulk.tick(p);
			float got = p.getHealth() - before;
			if (got > 0.0f) {
				heals[0]++;
				near(helper, got, regen * HulkConfig.REGEN_INTERVAL_TICKS / 20.0f, "one heal at " + low + " rage");
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(heals[0] >= 4, "he keeps healing, " + heals[0]));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowCalm(GameTestHelper helper) {
		row(helper, 0.0f, 24.0f, 0.50f, 5.0f, 1.0f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowAnnoyed(GameTestHelper helper) {
		row(helper, 25.0f, 49.0f, 0.60f, 10.0f, 1.25f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowAngry(GameTestHelper helper) {
		row(helper, 50.0f, 74.0f, 0.70f, 15.0f, 1.5f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowEnraged(GameTestHelper helper) {
		row(helper, 75.0f, 99.0f, 0.80f, 20.0f, 2.0f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowFull(GameTestHelper helper) {
		row(helper, 100.0f, 100.0f, 0.90f, 25.0f, 2.5f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pastHundredOnlyHisHealingClimbs(GameTestHelper helper) {
		near(helper, HulkConfig.regenPerSecond(150.0f), 37.5f, "150 rage");
		near(helper, HulkConfig.regenPerSecond(200.0f), 50.0f, "200 rage");
		near(helper, HulkConfig.shrug(200.0f), 0.90f, "shrug stays");
		near(helper, HulkConfig.damageMultiplier(200.0f), 2.5f, "damage stays");
		ServerPlayer p = hulk(helper, 190.0f);
		Hulk.onHurt(p, 100.0f);
		near(helper, Hulk.rage(p), 200.0f, "never past 200");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the knockdown

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void withoutAntiGammaHeGetsBackUpWithHalfHisHealth(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		hit(p, 100_000.0f);
		helper.assertTrue(p.isAlive() && Hulk.state(p).down() && !Hulk.dying(p), "knocked down, not beaten");
		helper.assertTrue(Hulk.isHulk(p) && Hulk.changing(p) && Hulk.helpless(p), "still the Hulk, and he can't act");
		helper.assertTrue(hit(p, 50.0f) <= 0.0f, "nothing hurts him there");
		p.heal(50.0f);
		helper.assertTrue(p.getHealth() <= 1.0f, "and nothing heals him, got " + p.getHealth());
		long length = Hulk.state(p).rules.downUntil - Hulk.state(p).rules.downAt;
		helper.assertTrue(length == HulkConfig.defeat().downTicks && length == 100L, "for 5 seconds, got " + length);
		boolean[] up = { false };
		helper.onEachTick(() -> {
			if (up[0]) {
				return;
			}
			HulkState before = Hulk.state(p);
			Hulk.tick(p);
			if (Hulk.state(p).down()) {
				helper.assertTrue(now(p) < before.rules.downUntil, "he gets up when the time is over");
				return;
			}
			up[0] = true;
			helper.assertTrue(now(p) >= before.rules.downUntil, "not a tick early");
			near(helper, p.getHealth(), 250.0f, "half his health");
			helper.assertTrue(Hulk.isHulk(p) && !Hulk.changing(p), "the Hulk is back");
			helper.assertTrue(Hulk.state(p).rules.reviveReadyAt - now(p) == 1200L, "a 60 second cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void knockedDownAgainWithinTheCooldownHeTurnsBack(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		edit(p, n -> n.rules.reviveReadyAt = now(p) + 700L);
		hit(p, 100_000.0f);
		helper.assertTrue(p.isAlive() && Hulk.dying(p) && !Hulk.state(p).down(), "beaten without any anti-gamma: he turns back into Banner");
		ServerPlayer q = hulk(helper, 0.0f);
		edit(q, n -> n.rules.reviveReadyAt = now(q));
		hit(q, 100_000.0f);
		helper.assertTrue(Hulk.state(q).down() && !Hulk.dying(q), "with the cooldown over he is only knocked down");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void killStillKillsAKnockedDownHulk(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		hit(p, 100_000.0f);
		helper.assertTrue(Hulk.state(p).down(), "down");
		p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(p.isDeadOrDying(), "/kill gets through");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the suppression

	@GameTest(template = EMPTY_STRUCTURE)
	public void theFourLevelsAddUp(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 100.0f);
		suppress(p, 1);
		near(helper, Hulk.regenPerSecond(Hulk.state(p)), 12.5f, "level 1: half the regeneration");
		near(helper, Hulk.shrug(Hulk.state(p)), 0.90f, "level 1 leaves his shrug");
		Hulk.setRage(p, 50.0f);
		Hulk.onHurt(p, 20.0f);
		near(helper, Hulk.rage(p), 60.0f, "level 1 leaves his rage");
		suppress(p, 2);
		Hulk.onHurt(p, 20.0f);
		Hulk.onDealt(p, 100.0f);
		near(helper, Hulk.rage(p), 60.0f, "level 2: no rage from damage");
		near(helper, Hulk.regenPerSecond(Hulk.state(p)), 7.5f, "level 2 keeps level 1");
		suppress(p, 3);
		p.setHealth(400.0f);
		near(helper, hit(p, 100.0f), 75.0f, "level 3: he shrugs off only 25%");
		suppress(p, 4);
		near(helper, Hulk.regenPerSecond(Hulk.state(p)), 0.0f, "level 4: no regeneration");
		float before = p.getHealth();
		p.heal(20.0f);
		near(helper, p.getHealth(), before, "and no other healing");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hulk_anti_gamma_1")
	public void theLevelsHoldTenSecondsThenFadeOneByOne(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		ServerPlayer foe = foe(helper);
		helper.assertTrue(AntiGamma.hit(p, foe, 250.0f), "a dose lands");
		HulkState s = Hulk.state(p);
		helper.assertTrue(s.rules.gammaLevel == 2, "250 points: level 2, got " + s.rules.gammaLevel);
		near(helper, s.rules.gammaDose, 50.0f, "halfway to the next");
		helper.assertTrue(s.rules.gammaFadeAt == now(p) + 200L, "holds for 10 seconds");
		Hulk.tick(p);
		helper.assertTrue(Hulk.state(p).rules.gammaLevel == 2, "not before");
		for (int left = 1; left >= 0; left--) {
			edit(p, n -> n.rules.gammaFadeAt = now(p));
			Hulk.tick(p);
			helper.assertTrue(Hulk.state(p).rules.gammaLevel == left, "one level at a time, wanted " + left);
			helper.assertTrue(left == 0 || Hulk.state(p).rules.gammaFadeAt == now(p) + 200L, "the next 10 seconds later");
		}
		pvpOff(helper);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void atLevelFourHeIsBeaten(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		suppress(p, 4);
		hit(p, 100_000.0f);
		helper.assertTrue(p.isAlive() && Hulk.dying(p) && !Hulk.state(p).down(), "beaten: he falls and turns back");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hulk_anti_gamma_2")
	public void aDoseWhileHeIsDownCanBeatHim(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		ServerPlayer foe = foe(helper);
		hit(p, 100_000.0f);
		AntiGamma.hit(p, foe, 390.0f);
		helper.assertTrue(Hulk.state(p).down() && Hulk.state(p).rules.gammaLevel == 3, "level 3: still only down");
		AntiGamma.hit(p, foe, 10.0f);
		helper.assertTrue(Hulk.dying(p), "level 4: beaten on the spot");
		helper.assertFalse(AntiGamma.hit(p, foe, 10.0f), "nothing more to suppress");
		pvpOff(helper);
		helper.succeed();
	}

	// ---------------------------------------------------------------- the weapons

	@GameTest(template = EMPTY_STRUCTURE, batch = "hulk_anti_gamma_3")
	public void theBlasterTakesTwentyBoltsAndTheirRounds(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		ServerPlayer foe = foe(helper);
		foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AntiGammaItems.BLASTER));
		AntiGammaItems.BLASTER.use(helper.getLevel(), foe, InteractionHand.MAIN_HAND);
		helper.assertTrue(Hulk.state(p).rules.gammaFadeAt == 0L, "no rounds, no bolt");
		foe.getInventory().add(new ItemStack(AntiGammaItems.ROUNDS, 25));
		for (int i = 1; i <= 20; i++) {
			p.setHealth(400.0f);
			AntiGammaItems.BLASTER.use(helper.getLevel(), foe, InteractionHand.MAIN_HAND);
			helper.assertTrue(Hulk.state(p).rules.gammaLevel == i / 5, "bolt " + i + ": level " + i / 5 + ", got " + Hulk.state(p).rules.gammaLevel);
		}
		helper.assertTrue(foe.getInventory().countItem(AntiGammaItems.ROUNDS) == 5, "one round a bolt, left "
				+ foe.getInventory().countItem(AntiGammaItems.ROUNDS));
		helper.assertTrue(foe.getCooldowns().isOnCooldown(AntiGammaItems.BLASTER), "and it has to recover between bolts");
		pvpOff(helper);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "hulk_anti_gamma_4")
	public void aLauncherGrenadeSuppressesHim(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		ServerPlayer foe = foe(helper);
		foe.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AntiGammaItems.LAUNCHER));
		foe.getInventory().add(new ItemStack(AntiGammaItems.GRENADE, 2));
		AntiGammaItems.LAUNCHER.use(helper.getLevel(), foe, InteractionHand.MAIN_HAND);
		helper.assertTrue(foe.getInventory().countItem(AntiGammaItems.GRENADE) == 1, "one grenade used");
		helper.succeedWhen(() -> {
			helper.assertTrue(Hulk.state(p).rules.gammaDose >= 30.0f, "the burst reaches him, got "
				+ Hulk.state(p).rules.gammaDose);
			pvpOff(helper);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hulk_anti_gamma_5")
	public void antiGammaDoesNothingToAnyoneElse(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		ServerPlayer foe = foe(helper);
		helper.assertFalse(AntiGamma.hit(foe, p, 100.0f), "not a Hulk");
		helper.assertFalse(AntiGamma.hit(p, p, 100.0f), "not his own shot");
		ItemStack blaster = new ItemStack(AntiGammaItems.BLASTER);
		helper.assertTrue(HulkDamage.isForbidden(blaster), "and the Hulk can't use the weapons");
		pvpOff(helper);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theNewStateSurvivesASave(GameTestHelper helper) {
		HulkState s = new HulkState();
		s.hasPower = true;
		s.hulk = true;
		s.rage = 170.0f;
		s.rules.downAt = 5L;
		s.rules.downUntil = 105L;
		s.rules.reviveReadyAt = 1305L;
		s.rules.gammaLevel = 3;
		s.rules.gammaDose = 40.0f;
		s.rules.gammaFadeAt = 200L;
		var json = HulkState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, s).getOrThrow();
		HulkState back = HulkState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		helper.assertTrue(back.rage == 170.0f && back.down() && back.rules.downUntil == 105L && back.rules.reviveReadyAt == 1305L
				&& back.rules.gammaLevel == 3 && back.rules.gammaDose == 40.0f && back.rules.gammaFadeAt == 200L, "round-trips");
		helper.succeed();
	}
}
