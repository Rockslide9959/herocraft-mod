package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.p04.SuperSpeedTimeSlow;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianAbilities;
import com.projecthero.mod.kryptonian.KryptonianAbilityManager;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.KryptonianFlight;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11, the Superman revamp: tap or hold on R and V (never both), the combo, the air moves, what he does to someone he holds and
 * how it ends, and Super Speed's one-slow rule. Keys go in through {@link KryptonianAbilityManager#handle}, as in the game; mock
 * players do not move themselves, so the lunges are checked by what they hit and spend, not by distance.
 */
public class KryptonianMovesV01811GameTests implements FabricGameTest {
	private static final AbilitySlot R = AbilitySlot.SLOT_1, G = AbilitySlot.SLOT_2, X = AbilitySlot.SLOT_3, V = AbilitySlot.SLOT_5, C = AbilitySlot.SLOT_6;

	private static ServerPlayer hero(GameTestHelper helper) {
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setOnGround(true);
		Kryptonian.grant(p);
		Kryptonian.setSolarGainForTests(p, 0f);
		helper.onEachTick(() -> {
			p.tickCount++;
			Kryptonian.tick(p);
		});
		return p;
	}

	private static LivingEntity golem(GameTestHelper helper, ServerPlayer p, double ahead) {
		return mob(helper, p, EntityType.IRON_GOLEM, ahead);
	}

	private static <T extends Mob> T mob(GameTestHelper helper, ServerPlayer p, EntityType<T> type, double ahead) {
		T m = type.create(helper.getLevel());
		m.moveTo(p.getX(), p.getY(), p.getZ() + ahead, 180.0f, 0.0f);
		m.setNoAi(true);
		helper.getLevel().addFreshEntity(m);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, m.position().add(0, m.getBbHeight() * 0.5, 0));
		return m;
	}

	private static void tap(ServerPlayer p, AbilitySlot slot) {
		KryptonianAbilityManager.handle(p, slot, true);
		KryptonianAbilityManager.handle(p, slot, false);
	}

	private static float spent(ServerPlayer p) {
		return KryptonianConfig.SOLAR_MAX - Kryptonian.solar(p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void fourTapsAreOneComboPaidOnce(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		float before = golem.getHealth();
		tap(p, R);
		float first = before - golem.getHealth();
		helper.assertTrue(first > 0f && first <= KryptonianConfig.COMBO_DAMAGE[0] * KryptonianConfig.SUN_POWER + 0.5f, "one tap, one blow: " + first);
		helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.PUNCH) == 0, "the combo goes on: no cooldown yet");
		tap(p, R); // too soon: remembered, not lost
		helper.assertTrue(before - golem.getHealth() == first, "the second waits its turn");
		helper.runAfterDelay(KryptonianConfig.COMBO_GAP + 2, () -> {
			helper.assertTrue(before - golem.getHealth() > first, "and lands on time");
			tap(p, R);
		});
		helper.runAfterDelay(2 * KryptonianConfig.COMBO_GAP + 6, () -> {
			tap(p, R);
			helper.assertTrue(golem.getDeltaMovement().y > 0.5, "the uppercut lifts it, " + golem.getDeltaMovement().y);
			helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.PUNCH) > 0, "then the cooldown");
			helper.assertTrue(Math.abs(spent(p) - KryptonianConfig.PUNCH_COST) < 0.01f, "paid once, spent " + spent(p));
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aHeldPunchNeverThrowsAComboBlow(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		float before = golem.getHealth();
		KryptonianAbilityManager.handle(p, R, true);
		helper.runAfterDelay(KryptonianConfig.CHARGE_FULL_TICKS + 2, () -> {
			helper.assertTrue(golem.getHealth() == before, "nothing while it winds up");
			KryptonianAbilityManager.handle(p, R, false);
			float hit = before - golem.getHealth();
			helper.assertTrue(hit > KryptonianConfig.CHARGED_MIN_DAMAGE, "fully charged, " + hit);
			helper.assertTrue(Math.abs(spent(p) - KryptonianConfig.CHARGED_COST) < 0.01f, "the charged punch alone is paid for, " + spent(p));
			helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.CHARGED_PUNCH) > 0
					&& Kryptonian.cooldownRemaining(p, KryptonianAbilities.PUNCH) == 0, "its own cooldown, not the combo's");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void inFlightRAndCAreTheAirMoves(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		p.setOnGround(false);
		KryptonianFlight.start(p);
		tap(p, C);
		helper.assertTrue(spent(p) == 0f && Kryptonian.cooldownRemaining(p, KryptonianAbilities.AIR_PASSES) == 0, "nobody near: nothing spent");
		LivingEntity golem = golem(helper, p, 2.2);
		float before = golem.getHealth();
		tap(p, R);
		helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.FLYING_PUNCH), "R lunges");
		tap(p, C);
		helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.AIR_PASSES), "no second move mid-lunge");
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(golem.getHealth() < before - 15f, "it lands, " + before + " -> " + golem.getHealth());
			golem.setDeltaMovement(Vec3.ZERO);
			float now = golem.getHealth();
			tap(p, C);
			helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.AIR_PASSES), "C passes through");
			helper.runAfterDelay(6, () -> {
				helper.assertTrue(golem.getHealth() < now, "and hits");
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aBeatingHasATimeLimitAndEndsTheHoldCleanly(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		KryptonianAbilities.pickUp(p);
		helper.assertTrue(KryptonianAbilities.holding(p) && Kryptonian.state(p).heldId == golem.getId(), "held");
		float before = golem.getHealth();
		KryptonianAbilityManager.handle(p, R, true);
		helper.runAfterDelay(15, () -> {
			KryptonianAbilityManager.handle(p, R, false);
			helper.assertTrue(golem.getHealth() <= before - 2 * KryptonianConfig.PUMMEL_DAMAGE + 0.5f, "blows while R is held, " + golem.getHealth());
			float now = golem.getHealth();
			tap(p, G);
			helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.FACE_BLAST) && Kryptonian.heatVisionActive(p), "G burns its face");
			helper.runAfterDelay(KryptonianConfig.FACE_BLAST_TICKS + 3, () -> {
				helper.assertTrue(golem.getHealth() < now, "it burns");
				helper.assertFalse(Kryptonian.heatVisionActive(p), "the beam goes out by itself");
			});
		});
		helper.runAfterDelay(KryptonianConfig.GRAB_FIGHT_TICKS + 6, () -> {
			helper.assertFalse(KryptonianAbilities.holding(p), "it slips free");
			helper.assertTrue(Kryptonian.state(p).heldId == -1 && !golem.isNoGravity(), "nothing left behind");
			helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.SUPER_GRAB) > 0, "and he cannot grab again at once");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theSkySlamLandsAndLetsGo(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		KryptonianAbilities.pickUp(p);
		float before = golem.getHealth();
		tap(p, X);
		helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.CARRY_SLAM), "up with it");
		tap(p, V);
		helper.assertTrue(KryptonianAbilities.holding(p), "V does not hurl it mid-slam");
		helper.startSequence().thenWaitUntil(() -> helper.assertFalse(KryptonianAbilities.holding(p), "slammed"))
				.thenExecute(() -> {
					helper.assertTrue(golem.getHealth() < before - 20f, "it hurts, " + before + " -> " + golem.getHealth());
					helper.assertFalse(golem.isNoGravity(), "gravity back");
				}).thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aTeleportOrLosingHisPowersLetsGo(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity sheep = mob(helper, p, EntityType.SHEEP, 2.0);
		KryptonianAbilities.pickUp(p);
		helper.assertTrue(KryptonianAbilities.holding(p), "held");
		Vec3 home = p.position();
		helper.runAfterDelay(3, () -> p.moveTo(home.x, home.y + 60, home.z));
		helper.runAfterDelay(5, () -> {
			helper.assertFalse(KryptonianAbilities.holding(p), "teleported away: let go");
			helper.assertTrue(!sheep.isNoGravity() && sheep.position().distanceTo(home) < 10.0, "it stays behind");
			p.moveTo(home.x, home.y, home.z);
			var n = Kryptonian.state(p).copy();
			n.abilityReadyAt.clear();
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.KRYPTONIAN_STATE, n);
			sheep.moveTo(home.x, home.y, home.z + 2.0);
			p.lookAt(EntityAnchorArgument.Anchor.EYES, sheep.position().add(0, sheep.getBbHeight() * 0.5, 0));
		});
		helper.runAfterDelay(7, () -> {
			KryptonianAbilities.pickUp(p);
			helper.assertTrue(KryptonianAbilities.holding(p), "held again");
			Kryptonian.clearTransient(p); // death, logout and a dimension change all come through here
			helper.assertTrue(!KryptonianAbilities.holding(p) && !sheep.isNoGravity(), "let go");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "kryptonianSuperSpeed", timeoutTicks = 200)
	public void holdingVSlowsTheWorldAndItAlwaysEnds(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		SuperSpeedTimeSlow.testRadius = 3.0;
		KryptonianAbilityManager.handle(p, V, true);
		helper.runAfterDelay(KryptonianConfig.SUPER_SPEED_HOLD_TICKS + 2, () -> {
			KryptonianAbilityManager.handle(p, V, false);
			helper.assertTrue(SuperSpeedTimeSlow.isCasting(p), "held: the world slows");
			helper.assertFalse(Kryptonian.xrayActive(p), "and the hold never flicks X-Ray Vision");
			helper.assertTrue(Math.abs(spent(p) - KryptonianConfig.SUPER_SPEED_COST) < 0.01f, "paid, " + spent(p));
			ServerPlayer other = helper.makeMockServerPlayerInLevel();
			helper.assertTrue(SuperSpeedTimeSlow.takenFor(other), "one slow per dimension");
			Kryptonian.clearTransient(p); // he dies or logs out
			helper.assertFalse(SuperSpeedTimeSlow.anyActive(), "the world is back to normal at once");
			helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.SUPER_SPEED) > 0, "the cooldown stands");
			SuperSpeedTimeSlow.testRadius = 0.0;
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void anEmptyBarStopsEveryNewMove(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		Kryptonian.setSolar(p, 0.1f);
		float before = golem.getHealth();
		tap(p, R);
		KryptonianAbilityManager.handle(p, R, true);
		KryptonianAbilities.pickUp(p); // free
		helper.runAfterDelay(12, () -> {
			KryptonianAbilityManager.handle(p, R, false);
			tap(p, G);
			tap(p, X);
			helper.assertTrue(golem.getHealth() == before, "no blow, blast or slam without Solar Energy");
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.CARRY_SLAM) || Kryptonian.heatVisionActive(p), "nothing starts");
			KryptonianAbilities.setDown(p);
			KryptonianAbilityManager.handle(p, V, true);
			helper.runAfterDelay(12, () -> {
				helper.assertFalse(SuperSpeedTimeSlow.isCasting(p), "nor Super Speed");
				KryptonianAbilityManager.handle(p, V, false);
				helper.succeed();
			});
		});
	}
}
