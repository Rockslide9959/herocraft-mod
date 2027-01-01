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

	/** Out as the Hulk, the change over, at {@code rage}, no rampage clock, at his full 100 health. */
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
		p.setHealth(100.0f);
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
			p.setHealth(100.0f);
			near(helper, hit(p, 100.0f), 100.0f * (1.0f - shrug), "100 damage at " + rage + " rage");
		}
		Hulk.setRage(p, low);
		p.setHealth(10.0f);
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
		row(helper, 25.0f, 49.0f, 0.575f, 7.5f, 1.25f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowAngry(GameTestHelper helper) {
		row(helper, 50.0f, 74.0f, 0.65f, 10.0f, 1.5f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowEnraged(GameTestHelper helper) {
		row(helper, 75.0f, 99.0f, 0.725f, 12.5f, 2.0f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rowFull(GameTestHelper helper) {
		row(helper, 100.0f, 100.0f, 0.80f, 15.0f, 2.5f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hundredIsTheMost(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 95.0f);
		near(helper, Hulk.rageLimit(p), 100.0f, "his limit");
		Hulk.onHurt(p, 100.0f);
		near(helper, Hulk.rage(p), 100.0f, "never past 100");
		near(helper, p.getMaxHealth(), 100.0f, "his health");
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.18.12 (user): the growing limit

	@GameTest(template = EMPTY_STRUCTURE)
	public void theLimitStartsAtTenAndGrowsWithTheDamageHeTakes(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		near(helper, Hulk.rageLimit(p), 10.0f, "his first limit");
		Hulk.addRage(p, 15.0f);
		near(helper, Hulk.rage(p), 10.0f, "a move can't take him past it");
		Hulk.onDealt(p, 500.0f);
		near(helper, Hulk.rage(p), 10.0f, "nor can the damage he deals");
		hit(p, 60.0f);
		near(helper, Hulk.rageLimit(p), 10.0f, "60 damage is not enough");
		near(helper, Hulk.state(p).moves.limitProgress, 60.0f, "the full hit counts, before his shrug");
		p.setHealth(100.0f);
		hit(p, 60.0f);
		near(helper, Hulk.rageLimit(p), 20.0f, "120 damage: one step");
		near(helper, Hulk.state(p).moves.limitProgress, 20.0f, "the rest is kept");
		near(helper, Hulk.rage(p), 20.0f, "and the same hit's rage may use the new limit");
		for (int i = 0; i < 20; i++) {
			p.setHealth(100.0f);
			hit(p, 100.0f);
		}
		near(helper, Hulk.rageLimit(p), 100.0f, "100 is the top");
		near(helper, Hulk.state(p).moves.limitProgress, 0.0f, "nothing left to fill");
		Hulk.revert(p, false);
		Hulk.transform(p, false);
		near(helper, Hulk.rageLimit(p), 10.0f, "the next change starts again");
		near(helper, Hulk.rage(p), 0.0f, "with no rage");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyWhatHurtHimCountsTowardsTheLimit(GameTestHelper helper) {
		ServerPlayer p = hulk(helper, 0.0f);
		hit(p, 40.0f);
		// still inside the moment of protection: only what goes past the last hit lands
		p.hurt(p.damageSources().magic(), 40.0f);
		near(helper, Hulk.state(p).moves.limitProgress, 40.0f, "a hit he didn't feel");
		p.hurt(p.damageSources().magic(), 50.0f);
		near(helper, Hulk.state(p).moves.limitProgress, 50.0f, "only the 10 past the last one");
		for (var source : new net.minecraft.world.damagesource.DamageSource[] { p.damageSources().fall(), p.damageSources().inFire(),
				p.damageSources().inWall(), p.damageSources().cactus(), p.damageSources().lava(), p.damageSources().drown(),
				p.damageSources().explosion(p, p) }) {
			p.setHealth(100.0f);
			p.invulnerableTime = 0;
			p.hurt(source, 90.0f);
			near(helper, Hulk.state(p).moves.limitProgress, 50.0f, source.getMsgId() + " doesn't count");
			near(helper, Hulk.rageLimit(p), 10.0f, source.getMsgId() + " doesn't count");
		}
		p.setHealth(20.0f);
		hit(p, 100_000.0f);
		helper.assertTrue(Hulk.state(p).down(), "floored");
		near(helper, Hulk.rageLimit(p), 10.0f, "a giant hit counts only for the health he had");
		near(helper, Hulk.state(p).moves.limitProgress, 90.0f, "20 health was a 40 hit");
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
			near(helper, p.getHealth(), 50.0f, "half his health");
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
		near(helper, Hulk.regenPerSecond(Hulk.state(p)), 7.5f, "level 1: half the regeneration");
		near(helper, Hulk.shrug(Hulk.state(p)), 0.80f, "level 1 leaves his shrug");
		Hulk.setRage(p, 50.0f);
		Hulk.onHurt(p, 20.0f);
		near(helper, Hulk.rage(p), 60.0f, "level 1 leaves his rage");
		suppress(p, 2);
		Hulk.onHurt(p, 20.0f);
		Hulk.onDealt(p, 100.0f);
		near(helper, Hulk.rage(p), 60.0f, "level 2: no rage from damage");
		near(helper, Hulk.regenPerSecond(Hulk.state(p)), 5.0f, "level 2 keeps level 1");
		suppress(p, 3);
		p.setHealth(100.0f);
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
			p.setHealth(100.0f);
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
		s.rage = 30.0f;
		s.moves.rageLimit = 40.0f;
		s.moves.limitProgress = 65.0f;
		s.rules.downAt = 5L;
		s.rules.downUntil = 105L;
		s.rules.reviveReadyAt = 1305L;
		s.rules.gammaLevel = 3;
		s.rules.gammaDose = 40.0f;
		s.rules.gammaFadeAt = 200L;
		var json = HulkState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, s).getOrThrow();
		HulkState back = HulkState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		helper.assertTrue(back.rage == 30.0f && back.moves.rageLimit == 40.0f && back.moves.limitProgress == 65.0f && back.down() && back.rules.downUntil == 105L && back.rules.reviveReadyAt == 1305L
				&& back.rules.gammaLevel == 3 && back.rules.gammaDose == 40.0f && back.rules.gammaFadeAt == 200L, "round-trips");
		helper.succeed();
	}
}
