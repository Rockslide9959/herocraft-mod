package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.p09.FrostStacks;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianAbilities;
import com.projecthero.mod.kryptonian.KryptonianAbilityManager;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.data.KryptonianState;
import com.projecthero.mod.kryptonian.entity.KryptonianChunkEntity;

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

/** v0.18.11, the second half of the Superman revamp: gust or breath, the ice, the heat sweep, the chunk of ground, sun power, the Moonshot. */
public class KryptonianFeatsV01811GameTests implements FabricGameTest {
	private static final AbilitySlot R = AbilitySlot.SLOT_1, G = AbilitySlot.SLOT_2, X = AbilitySlot.SLOT_3, Z = AbilitySlot.SLOT_4, V = AbilitySlot.SLOT_5;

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
	public void aTapOfZIsAGustAndAHoldIsTheBreath(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity zombie = mob(helper, p, EntityType.ZOMBIE, 3.0);
		tap(p, Z);
		helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth() && zombie.getDeltaMovement().z > 0.3, "the gust throws it back, " + zombie.getDeltaMovement());
		helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.FREEZE_BREATH), "a tap never opens the breath");
		helper.assertTrue(Math.abs(spent(p) - KryptonianConfig.GUST_COST) < 0.01f, "paid once, " + spent(p));
		KryptonianAbilityManager.handle(p, Z, true);
		helper.runAfterDelay(KryptonianConfig.BREATH_TAP_TICKS + 3, () -> {
			helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.FREEZE_BREATH), "held: the breath");
			KryptonianAbilityManager.handle(p, Z, false);
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.FREEZE_BREATH), "let go: over");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aPunchShattersTheIceOncePerFreeze(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 2.2);
		FrostStacks.freezeNow(p, golem);
		helper.assertTrue(FrostStacks.frozen(golem), "frozen");
		float before = golem.getHealth();
		tap(p, R);
		float first = before - golem.getHealth();
		helper.assertTrue(first > KryptonianConfig.COMBO_DAMAGE[0] * KryptonianConfig.SUN_POWER + 5f, "the ice adds its own damage, " + first);
		helper.assertFalse(FrostStacks.frozen(golem), "and is gone");
		helper.runAfterDelay(KryptonianConfig.COMBO_GAP + 2, () -> {
			float now = golem.getHealth();
			tap(p, R);
			helper.assertTrue(now - golem.getHealth() <= KryptonianConfig.COMBO_DAMAGE[1] * KryptonianConfig.SUN_POWER + 0.5f, "only once");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void rDuringHeatVisionSweepsInsteadOfPunching(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		LivingEntity golem = golem(helper, p, 4.0);
		KryptonianAbilityManager.handle(p, G, true);
		helper.assertTrue(Kryptonian.heatVisionActive(p), "beams on");
		tap(p, R);
		helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.HEAT_SWEEP), "sweeping");
		helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.PUNCH) == 0, "no punch");
		float before = golem.getHealth();
		helper.runAfterDelay(KryptonianConfig.SWEEP_TICKS + 3, () -> {
			helper.assertTrue(golem.getHealth() < before, "it was in the way");
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.HEAT_SWEEP), "over");
			helper.assertTrue(Kryptonian.heatVisionActive(p), "Heat Vision carries on");
			KryptonianAbilityManager.handle(p, G, false);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theChunkLeavesHisHandsOnce(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		BlockPos chest = helper.absolutePos(new BlockPos(3, 1, 3));
		helper.getLevel().setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		p.setXRot(-60f); // at the sky: the ground under him
		KryptonianAbilities.pickUp(p);
		int id = Kryptonian.state(p).heldId;
		helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.GROUND_CHUNK), "nobody to grab: the ground");
		helper.assertTrue(Kryptonian.state(p).heldChunk && helper.getLevel().getEntity(id) instanceof KryptonianChunkEntity, "a real chunk, seen by everyone");
		helper.assertTrue(helper.getLevel().getBlockState(chest).is(Blocks.CHEST), "containers are never dug up");
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(KryptonianAbilities.running(p, KryptonianAbilities.GROUND_CHUNK), "he keeps hold of it");
			tap(p, V);
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.GROUND_CHUNK) || Kryptonian.state(p).heldChunk, "thrown");
			helper.assertFalse(Kryptonian.xrayActive(p), "V throws, it never flicks X-Ray");
			helper.assertTrue(Kryptonian.cooldownRemaining(p, KryptonianAbilities.GROUND_CHUNK) > 0, "then the cooldown");
			helper.getLevel().getEntity(id).discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aLostChunkIsNeverLeftInHisHands(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		p.setXRot(-60f);
		KryptonianAbilities.pickUp(p);
		int id = Kryptonian.state(p).heldId;
		helper.assertTrue(id >= 0, "holding it");
		Kryptonian.clearTransient(p); // death, logout and a dimension change all come through here
		helper.assertFalse(Kryptonian.state(p).heldChunk || Kryptonian.state(p).heldId >= 0, "hands empty");
		helper.runAfterDelay(6, () -> {
			helper.assertTrue(helper.getLevel().getEntity(id) == null, "and it fell apart");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sunPowerNeedsMoreThanThreeQuarters(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		helper.assertTrue(Kryptonian.sunPowered(p), "a full bar");
		Kryptonian.setSolar(p, KryptonianConfig.SUN_POWER_SOLAR);
		helper.assertFalse(Kryptonian.sunPowered(p), "exactly 75 is not above 75");
		helper.assertFalse(Kryptonian.highSun(p), "no fast refill on the ground");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void lettingGoOfAMoonshotCostsNothing(GameTestHelper helper) {
		ServerPlayer p = hero(helper);
		p.setShiftKeyDown(true);
		KryptonianAbilityManager.handle(p, X, true);
		helper.runAfterDelay(KryptonianConfig.MOON_HOLD_TICKS + 8, () -> {
			KryptonianAbilityManager.handle(p, X, false);
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.MOONSHOT), "let go early: no launch");
			helper.assertFalse(KryptonianAbilities.running(p, KryptonianAbilities.SKY_LAUNCH), "and no Sky Launch either");
			helper.assertTrue(spent(p) < 0.01f, "nothing spent, " + spent(p));
			helper.assertTrue(Kryptonian.state(p).chargeKind == KryptonianState.CHARGE_NONE, "no charge left behind");
			p.setShiftKeyDown(false);
			helper.succeed();
		});
	}
}
