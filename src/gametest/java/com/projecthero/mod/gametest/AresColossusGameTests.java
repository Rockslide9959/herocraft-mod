package com.projecthero.mod.gametest;

import com.projecthero.mod.space.ares.AresArena;
import com.projecthero.mod.space.ares.AresColossusEntity;
import com.projecthero.mod.space.ares.AresConfig;
import com.projecthero.mod.space.ares.AresStorm;
import com.projecthero.mod.space.gear.SpaceGear;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: the Ares Colossus -- its phases at the health thresholds (and the core's armour drop), the shared threat
 * table switching targets, the shockwave you can jump, the exposed core's weak point, the wake rule and its loot. GameTestServer
 * has no Mars, so it is raised in the test structure (the arena hook is the same {@link AresArena#raise}).
 */
public class AresColossusGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h, double x, double y, double z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // no spawn invulnerability: these tests hurt the player
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static AresColossusEntity colossus(GameTestHelper h) {
		AresColossusEntity e = AresArena.raise(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4)), 0f);
		h.assertTrue(e != null, "raised");
		e.setNoAi(true); // the tests drive it by hand
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresPhasesSwitchAtHealthThresholds(GameTestHelper h) {
		h.assertTrue(AresColossusEntity.phaseFor(1.0f) == 1 && AresColossusEntity.phaseFor(0.7f) == 1, "phase 1 above 66%");
		h.assertTrue(AresColossusEntity.phaseFor(0.66f) == 2 && AresColossusEntity.phaseFor(0.4f) == 2, "phase 2 from 66%");
		h.assertTrue(AresColossusEntity.phaseFor(0.33f) == 3 && AresColossusEntity.phaseFor(0.05f) == 3, "phase 3 from 33%");
		AresColossusEntity e = colossus(h);
		ServerLevel level = h.getLevel();
		h.assertTrue(e.dormant() && e.phase() == 1 && !e.coreExposed(), "it starts asleep in phase 1");
		h.assertTrue(e.getMaxHealth() == (float) AresConfig.stats().health, "health from the config");
		e.wakeNowForTest();
		e.setHealth(e.getMaxHealth() * 0.6f);
		e.updatePhaseForTest(level);
		h.assertTrue(e.phase() == 2 && !e.coreExposed(), "phase 2 at 60%, core still shut");
		h.assertTrue(e.getAttributeValue(Attributes.ARMOR) == AresConfig.stats().armor, "full armour in phase 2");
		e.setHealth(e.getMaxHealth() * 0.3f);
		e.updatePhaseForTest(level);
		h.assertTrue(e.phase() == 3 && e.coreExposed(), "phase 3 at 30%: the core is exposed");
		h.assertTrue(e.getAttributeValue(Attributes.ARMOR) == AresConfig.stats().exposedArmor, "its armour drops with the core open");
		e.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresThreatTableSwitchesTargets(GameTestHelper h) {
		AresColossusEntity e = colossus(h);
		ServerPlayer a = mock(h, 1.5, 2, 1.5);
		ServerPlayer b = mock(h, 6.5, 2, 6.5);
		e.threat().add(a, 20f);
		e.threat().applyNow();
		h.assertTrue(e.getTarget() == a, "the first attacker takes its attention");
		e.threat().add(b, 80f);
		e.threat().ageForTest(40); // past the switch lockout
		e.threat().applyNow();
		h.assertTrue(e.getTarget() == b, "whoever hurts it most takes over (threat " + e.threat().threatOf(a) + " vs " + e.threat().threatOf(b) + ")");
		e.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresShockwaveIsJumpable(GameTestHelper h) {
		Vec3 c = new Vec3(0, 64, 0);
		h.assertTrue(AresColossusEntity.shockwaveHits(c, 6.0, new Vec3(6, 64, 0), true), "the ring catches someone standing on it");
		h.assertFalse(AresColossusEntity.shockwaveHits(c, 6.0, new Vec3(6, 64, 0), false), "jump it and it passes under you");
		h.assertFalse(AresColossusEntity.shockwaveHits(c, 6.0, new Vec3(10, 64, 0), true), "not yet reached");
		h.assertFalse(AresColossusEntity.shockwaveHits(c, 6.0, new Vec3(2, 64, 0), true), "already passed");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresExposedCoreIsAWeakPoint(GameTestHelper h) {
		AresColossusEntity e = colossus(h);
		ServerLevel level = h.getLevel();
		ServerPlayer behind = mock(h, 4.5, 2, 1.5); // yaw 0 faces +Z: z below it is behind
		ServerPlayer front = mock(h, 4.5, 2, 7.5);
		front.moveTo(front.getX(), front.getY() + 4.0, front.getZ()); // up at the chest
		h.assertFalse(e.hitsCore(level.damageSources().playerAttack(behind)), "a hit from behind never reaches the core");
		h.assertTrue(e.hitsCore(level.damageSources().playerAttack(front)), "a hit from the front at chest height does");
		Arrow arrow = EntityType.ARROW.create(level);
		h.assertTrue(e.hitsCore(level.damageSources().arrow(arrow, behind)), "any projectile does");
		// and the multiplier only applies once the core is open
		e.wakeNowForTest();
		float max = e.getMaxHealth();
		e.setHealth(max * 0.9f);
		float before = e.getHealth();
		e.hurt(level.damageSources().arrow(arrow, behind), 20f);
		float shut = before - e.getHealth();
		e.setHealth(max * 0.3f);
		e.updatePhaseForTest(level);
		e.invulnerableTime = 0;
		before = e.getHealth();
		e.hurt(level.damageSources().arrow(arrow, behind), 20f);
		float open = before - e.getHealth();
		h.assertTrue(shut > 0f && open > shut * 1.5f, "the open core takes far more (" + shut + " -> " + open + ")");
		e.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresWakesWhenHitAndStormsInPhase2(GameTestHelper h) {
		AresColossusEntity e = colossus(h);
		ServerPlayer p = mock(h, 1.5, 2, 1.5);
		h.assertTrue(e.dormant(), "asleep");
		e.hurt(h.getLevel().damageSources().playerAttack(p), 4f);
		h.assertTrue(e.state() == AresColossusEntity.STATE_WAKING, "a hit wakes it");
		AresStorm.keep(h.getLevel(), e, 30);
		h.assertTrue(AresStorm.active(h.getLevel(), e.blockPosition().offset(10, 0, 0)), "its storm covers the arena");
		h.assertFalse(AresStorm.active(h.getLevel(), e.blockPosition().offset(60, 0, 0)), "and not beyond");
		AresStorm.stop(e);
		h.assertFalse(AresStorm.active(h.getLevel(), e.blockPosition()), "stopped");
		e.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresArenaMarkerOpensTheChamberAndRaisesIt(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos marker = h.absolutePos(new BlockPos(4, 2, 4));
		for (int dy = 0; dy <= 3; dy++) {
			level.setBlock(marker.offset(2, dy, 0), net.minecraft.world.level.block.Blocks.RED_STAINED_GLASS.defaultBlockState(), 3);
			level.setBlock(marker.offset(-2, dy, 0), com.projecthero.mod.space.SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState(), 3);
		}
		level.setBlock(marker.offset(0, -1, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
		AresColossusEntity e = AresArena.openChamber(level, marker);
		h.assertTrue(e != null && e.dormant() && e.home().equals(marker), "a dormant Colossus kneels on the marker, its home there");
		h.assertTrue(level.getBlockState(marker.offset(2, 1, 0)).isAir() && level.getBlockState(marker.offset(-2, 3, 0)).isAir(), "the chamber crumbles");
		h.assertFalse(level.getBlockState(marker.offset(0, -1, 0)).isAir(), "the floor below stays");
		e.discard();
		int guards = AresArena.guardCrew(level, marker.offset(0, 1, 0), null);
		var pirates = level.getEntitiesOfClass(com.projecthero.mod.space.mob.SpacePirateEntity.class, new net.minecraft.world.phys.AABB(marker).inflate(6));
		h.assertTrue(guards == AresArena.OUTPOST_GUARDS && pirates.size() >= guards, "the outpost marker launches its guard crew");
		pirates.forEach(net.minecraft.world.entity.Entity::discard);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aresDropsItsCoreAndLoot(GameTestHelper h) {
		AresColossusEntity e = colossus(h);
		ServerPlayer p = mock(h, 1.5, 2, 1.5);
		e.dropLoot(h.getLevel(), h.getLevel().damageSources().playerAttack(p));
		h.succeedWhen(() -> {
			var items = h.getLevel().getEntitiesOfClass(ItemEntity.class, e.getBoundingBox().inflate(8));
			h.assertTrue(items.stream().anyMatch(i -> i.getItem().is(SpaceGear.ARES_CRYSTAL_CORE)), "the Ares Crystal Core drops");
			h.assertTrue(items.size() >= 5, "with boss loot (" + items.size() + " stacks)");
			items.forEach(ItemEntity::discard);
			e.discard();
		});
	}
}
