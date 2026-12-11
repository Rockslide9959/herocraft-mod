package com.projecthero.mod.gametest;

import com.projecthero.mod.ultron.UltronCombat;
import com.projecthero.mod.ultron.UltronConfig;
import com.projecthero.mod.ultron.UltronEntityTypes;
import com.projecthero.mod.ultron.contagion.entity.ContagionEntityTypes;
import com.projecthero.mod.ultron.contagion.entity.UltronOmegaEntity;
import com.projecthero.mod.ultron.entity.UltronDroneEntity;
import com.projecthero.mod.ultron.entity.UltronHeavyEntity;
import com.projecthero.mod.ultron.entity.UltronLaserBoltEntity;
import com.projecthero.mod.ultron.entity.UltronPrimeEntity;
import com.projecthero.mod.ultron.entity.UltronSentryEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 Ultron rework: the Drone's and Sniper Frame's shots are laser-bolt projectiles aimed like a skeleton's arrows
 * (so they can miss), the Drone has 15 health and is slower, old config files pick that up (config v3), and the new
 * player-model sizes match their hit-boxes (Heavy 2.5, Prime and Sentry 3, Omega 4).
 */
public class UltronReworkV0185GameTests implements FabricGameTest {

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void droneShotIsAProjectileBoltThatCanMiss(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (Difficulty d : Difficulty.values()) {
			helper.assertTrue(UltronLaserBoltEntity.inaccuracy(d) > 0f, "a skeleton's spread is never 0, got " + UltronLaserBoltEntity.inaccuracy(d) + " on " + d);
		}
		helper.assertTrue(UltronLaserBoltEntity.inaccuracy(Difficulty.HARD) == 2f && UltronLaserBoltEntity.inaccuracy(Difficulty.NORMAL) == 6f,
				"14 - difficulty x 4");
		Cow cow = helper.spawn(EntityType.COW, new BlockPos(6, 2, 6));
		cow.setNoAi(true);
		UltronDroneEntity drone = helper.spawn(UltronEntityTypes.DRONE, new BlockPos(1, 3, 1));
		drone.setTarget(cow);
		drone.fireNow();
		helper.succeedWhen(() -> {
			var bolts = level.getEntitiesOfClass(UltronLaserBoltEntity.class, drone.getBoundingBox().inflate(16));
			helper.assertTrue(!bolts.isEmpty(), "the drone looses a bolt");
			UltronLaserBoltEntity bolt = bolts.get(0);
			helper.assertTrue(bolt instanceof Projectile, "a projectile entity");
			helper.assertTrue(bolt.getOwner() == drone, "owned by the drone");
			helper.assertTrue(!bolt.big() && Math.abs(bolt.damage() - 5f) < 1.0e-4, "a small 5-damage bolt, got " + bolt.damage());
			helper.assertTrue(bolt.getDeltaMovement().length() > 0.5, "it travels");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void droneBoltHitsForFiveAndIgnoresRobots(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(Difficulty.HARD, true);
		Cow cow = helper.spawn(EntityType.COW, new BlockPos(5, 2, 3));
		cow.setNoAi(true);
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
		cow.setHealth(40f);
		UltronDroneEntity drone = helper.spawn(UltronEntityTypes.DRONE, new BlockPos(2, 2, 3));
		drone.setNoAi(true);
		UltronHeavyEntity heavy = UltronEntityTypes.HEAVY.create(level);
		helper.assertFalse(UltronCombat.canTarget(heavy), "bolts fly through other Ultron robots");
		Vec3 from = drone.position().add(0, 1.0, 0);
		UltronLaserBoltEntity.shootLikeSkeleton(level, drone, from, cow, UltronConfig.drone().boltDamage, UltronConfig.drone().boltSpeed, false);
		float expected = (float) (5.0 * UltronConfig.damage().globalMultiplier);
		helper.succeedWhen(() -> {
			float lost = 40f - cow.getHealth();
			helper.assertTrue(lost > 0f, "the bolt reaches the cow");
			helper.assertTrue(Math.abs(lost - expected) < 0.05f, "5 damage x the Ultron multiplier = " + expected + ", lost " + lost);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sniperBoltIsBigFastAndOnTheArrowArc(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Cow cow = helper.spawn(EntityType.COW, new BlockPos(6, 2, 6));
		cow.setNoAi(true);
		UltronDroneEntity shooter = helper.spawn(UltronEntityTypes.DRONE, new BlockPos(1, 2, 1));
		shooter.setNoAi(true);
		UltronLaserBoltEntity bolt = UltronLaserBoltEntity.shootLikeSkeleton(level, shooter, shooter.position().add(0, 1, 0), cow,
				UltronConfig.sniper().shotDamage, UltronConfig.sniper().boltSpeed, true);
		helper.assertTrue(bolt.big(), "the Sniper's bolt is the big one");
		helper.assertTrue(Math.abs(bolt.getDeltaMovement().length() - 3.2) < 0.2, "speed 3.2, got " + bolt.getDeltaMovement().length());
		// gravity scales with speed squared so the faster bolt keeps the arrow's arc: 0.05 x (3.2 / 1.6)^2 = 0.2
		helper.assertTrue(Math.abs(bolt.gravity() - 0.2) < 1.0e-3, "fall 0.2 a tick, got " + bolt.gravity());
		helper.assertTrue(Math.abs(bolt.damage() - 16f) < 1.0e-4, "16 damage");
		bolt.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void droneIsFifteenHealthAndSlower(GameTestHelper helper) {
		UltronDroneEntity drone = UltronEntityTypes.DRONE.create(helper.getLevel());
		helper.assertTrue(drone.getMaxHealth() == 15f, "drone 15 health, got " + drone.getMaxHealth());
		UltronConfig.Drone cfg = new UltronConfig().drone;
		helper.assertTrue(cfg.health == 15.0, "default 15");
		helper.assertTrue(cfg.chaseSpeed < 0.4 && cfg.chaseSpeed == 0.2, "flies at 0.2 (was 0.4)");
		helper.assertTrue(cfg.keepDistance == 12.0, "keeps 12 blocks off (was 7)");
		helper.assertTrue(cfg.followRange == 24.0, "picks targets inside 24 (was 40)");
		helper.assertTrue(cfg.boltChargeTicks == 20 && cfg.boltSpeed == 1.6, "a skeleton's 20-tick draw and 1.6 arrow speed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldConfigFileGetsTheReworkNumbers(GameTestHelper helper) {
		helper.assertTrue(UltronConfig.SPEC.currentVersion() == 3, "Ultron config v3, got " + UltronConfig.SPEC.currentVersion());
		// a v0.18.4 file (v2): the old 40-health drone, a 4.5 slam, and a server-customised drone armour
		UltronConfig old = UltronConfig.SPEC.fromJson("{\"configVersion\":2,\"drone\":{\"health\":40.0,\"armor\":7.0,\"boltDamage\":5.0},"
				+ "\"sentry\":{\"slamRadius\":4.5,\"health\":2600.0},\"rewards\":{\"plateBase\":5}}");
		helper.assertTrue(old.configVersion != null && old.configVersion == 3, "stamped v3");
		helper.assertTrue(old.drone.health == 15.0, "the old 40-health drone becomes 15, got " + old.drone.health);
		helper.assertTrue(old.drone.chaseSpeed == 0.2 && old.drone.keepDistance == 12.0 && old.drone.followRange == 24.0, "the new drone keys arrive");
		helper.assertTrue(old.sniper.boltSpeed == 3.2, "the sniper bolt speed arrives");
		helper.assertTrue(old.sentry.slamRadius == 3.0, "the smaller Sentry's slam, got " + old.sentry.slamRadius);
		helper.assertTrue(old.drone.armor == 7.0, "a key this step doesn't name is kept, got " + old.drone.armor);
		helper.assertTrue(old.rewards.plateBase == 5, "untouched sections are kept");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void newBodiesHaveTheirSizes(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		UltronSentryEntity sentry = UltronEntityTypes.SENTRY.create(level);
		UltronHeavyEntity heavy = UltronEntityTypes.HEAVY.create(level);
		UltronPrimeEntity prime = UltronEntityTypes.PRIME.create(level);
		UltronDroneEntity drone = UltronEntityTypes.DRONE.create(level);
		UltronOmegaEntity omega = ContagionEntityTypes.ULTRON_OMEGA.create(level);
		helper.assertTrue(Math.abs(sentry.getBbHeight() - 3.0f) < 0.05f, "Sentry 3 blocks, got " + sentry.getBbHeight());
		helper.assertTrue(Math.abs(heavy.getBbHeight() - 2.5f) < 0.05f, "Heavy 2.5 blocks, got " + heavy.getBbHeight());
		helper.assertTrue(heavy.getBbWidth() > 1.0f, "the Heavy is bulky, width " + heavy.getBbWidth());
		helper.assertTrue(Math.abs(prime.getBbHeight() - 3.0f) < 0.05f, "Prime 3 blocks, got " + prime.getBbHeight());
		helper.assertTrue(Math.abs(omega.getBbHeight() - 4.0f) < 0.05f, "Omega 4 blocks, got " + omega.getBbHeight());
		helper.assertTrue(drone.getBbHeight() < 1.6f, "the Drone is small, got " + drone.getBbHeight());
		helper.assertTrue(UltronEntityTypes.FIST_ROCKET.getDimensions().width() <= 0.6f, "the smaller Sentry's Fist Rocket is a small hit-box");
		helper.succeed();
	}
}
