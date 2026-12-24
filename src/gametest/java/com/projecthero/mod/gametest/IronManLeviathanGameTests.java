package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.heal;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeLeviathan;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.HydroTorpedoEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Era III: the Mk XIII Leviathan -- the claw, the wave, the rush, the hook, the sonar, the torpedoes and the water patrol. */
public class IronManLeviathanGameTests implements FabricGameTest {
	private static final String SUIT = EraThree.LEVIATHAN;

	/** The floor stays; everything over it is water. */
	private static void flood(GameTestHelper h) {
		for (int y = 2; y < 7; y++) {
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
				}
			}
		}
	}

	private static void drain(GameTestHelper h) {
		for (int y = 2; y < 7; y++) {
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void clawHitsHarderInWater(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), 26), "26 on land: " + lost(m));
		leave(h, p);
		heal(m);
		flood(h);
		ServerPlayer q = suited(h, SUIT);
		flood(h);
		tap(q, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), 32.5), "26 x1.25 in water: " + lost(m));
		leave(h, q);
		drain(h);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void tidalWallHitsOnceAndLeavesNoWater(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(1, 0, 4));
		tap(p, AbilitySlot.SLOT_2, true);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), 38), "38, once: " + lost(m));
			h.assertTrue(p.getHealth() == p.getMaxHealth(), "never its owner");
			for (BlockPos q : BlockPos.betweenClosed(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(7, 6, 7)))) {
				h.assertTrue(h.getLevel().getFluidState(q).isEmpty(), "no water left at " + q);
			}
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void surgeCarriesAndUndertowSlams(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 2));
		tap(p, AbilitySlot.SLOT_3, false);
		EraThreeLeviathan.tickForTests(p, 1);
		EraThreeLeviathan.tickForTests(p, 1);
		h.assertTrue(near(lost(m), 18), "18, once: " + lost(m));
		h.assertTrue(m.getDeltaMovement().z > 1.0, "pulled along: " + m.getDeltaMovement());
		leave(h, p);
		ServerPlayer q = suited(h, SUIT);
		heal(m);
		m.moveTo(q.getX(), q.getY(), q.getZ() + 5);
		tap(q, AbilitySlot.SLOT_3, true);
		h.assertTrue(m.getDeltaMovement().y > 0.5, "hooked off its feet: " + m.getDeltaMovement());
		h.assertTrue(lost(m) == 0f, "hurt when it lands, not before");
		h.runAfterDelay(20, () -> {
			h.assertTrue(near(lost(m), 24), "slammed for 24: " + lost(m));
			leave(h, q);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sonarStunsOnlyWhatSwims(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob dry = mob(h, p.position().add(-2, 0, 0));
		Mob wet = mob(h, p.position().add(3, 0, 5));
		BlockPos pool = wet.blockPosition();
		h.getLevel().setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
		h.runAfterDelay(3, () -> { // it reads the water on its own tick
			h.assertTrue(wet.isInWater() && !dry.isInWater(), "one in the water");
			float e = IronManEnergy.energy(p, SUIT);
			h.assertTrue(EraThreeCommon.cKeyForTests(p, 2), "C tapped");
			h.assertTrue(near(lost(wet), 8) && lost(dry) == 0f, "8 to the one in water only: " + lost(wet) + " / " + lost(dry));
			h.assertTrue(near(e - IronManEnergy.energy(p, SUIT), 18), "18 energy");
			h.assertFalse(EraThreeCommon.cKeyForTests(p, 2), "on cooldown");
			h.getLevel().setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void torpedoFanFiresFourThatHome(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		mob(h, p.position().add(1, 0, 5));
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_TORPEDOES), "on its wheel");
		h.assertFalse(IronManArmoury.selectWeapon(p, ArmourySpec.W_ROCKETS), "instead of shoulder rockets");
		tap(p, AbilitySlot.SLOT_5, false);
		var shots = h.getLevel().getEntitiesOfClass(HydroTorpedoEntity.class, p.getBoundingBox().inflate(6));
		h.assertTrue(shots.size() == 4 && shots.stream().allMatch(s -> s.directDamageForTests() == 14f), "four at 14: " + shots.size());
		shots.forEach(s -> s.discard());
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void waterMendsLightningHurtsDryLandSlows(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		var bolt = h.getLevel().damageSources().lightningBolt();
		h.assertTrue(EraThreeLeviathan.incomingFactor(p, IronManSuits.byId(SUIT), bolt) == 1.5f, "lightning +50%");
		h.assertTrue(EraThreeCommon.regenFactor(p, SUIT) == 1f, "fresh: full regen");
		EraThreeLeviathan.tickForTests(p, EraThreeLeviathan.DRY_TICKS + 5);
		h.assertTrue(EraThreeCommon.regenFactor(p, SUIT) == 0.5f, "five minutes dry: half");
		IronManEnergy.setIntegrity(p, SUIT, 1000f);
		EraThreeLeviathan.tickForTests(p, 60);
		h.assertTrue(IronManEnergy.integrity(p, SUIT) == 1000f, "no mending on land");
		flood(h);
		EraThreeLeviathan.tickForTests(p, 60);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), 1030), "10 a second in water: " + IronManEnergy.integrity(p, SUIT));
		h.assertTrue(EraThreeCommon.regenFactor(p, SUIT) == 1f, "and the reactor is back");
		h.assertTrue(p.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED) >= 1.0, "digs at full speed: " + p.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED));
		drain(h);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void parkedItPatrolsTheWaterAndDragsEnemiesUnder(GameTestHelper h) {
		flood(h);
		ServerPlayer p = suited(h, SUIT);
		flood(h);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.REGULAR);
		p.moveTo(p.getX(), p.getY() + 12, p.getZ()); // out of its way
		p.setNoGravity(true);
		Mob m = mob(h, h.absoluteVec(new Vec3(5, 4, 5)));
		m.setNoAi(false);
		m.setAirSupply(m.getMaxAirSupply());
		Vec3[] seen = { s.position() };
		double[] far = { 0 };
		for (int i = 5; i <= 100; i += 5) {
			h.runAfterDelay(i, () -> {
				far[0] += s.position().distanceTo(seen[0]);
				seen[0] = s.position();
			});
		}
		h.runAfterDelay(110, () -> {
			h.assertTrue(far[0] > 4.0, "it swims: " + far[0]);
			h.assertTrue(lost(m) >= 8f || !m.isAlive(), "and drags the husk under: " + lost(m));
			s.discard();
			drain(h);
			leave(h, p);
			h.succeed();
		});
	}
}
