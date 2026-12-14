package com.projecthero.mod.gametest;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomClockEvent;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomTuning;
import com.projecthero.mod.doctordoom.DoomVariants;
import com.projecthero.mod.doctordoom.DoomWorldState;
import com.projecthero.mod.doctordoom.TempBlocks;
import com.projecthero.mod.doctordoom.ThroneArena;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;
import com.projecthero.mod.event.EventTypes;
import com.projecthero.mod.event.boss.BigBossKills;
import com.projecthero.mod.hero.PowerSuppression;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doctor Doom and the Doomsday Clock. The clock's maths is stepped by hand (step sizes, never elapsed totals); the boss is
 * spawned, hurt and posed directly; the arena and temp blocks are built small inside the test structure.
 */
public class DoctorDoomGameTests implements FabricGameTest {

	private static DoctorDoomEntity spawnDoom(GameTestHelper helper, boolean allowGod, boolean early, boolean ai) {
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
		DoctorDoomEntity d = DoomEntityTypes.DOCTOR_DOOM.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
		d.moveTo(at.x, at.y, at.z, 0f, 0f);
		d.setNoAi(!ai);
		d.configure(null, 1, allowGod, early);
		helper.getLevel().addFreshEntity(d);
		return d;
	}

	private static void smash(ServerLevel level, DoctorDoomEntity d) {
		d.invulnerableTime = 0;
		d.hurt(level.damageSources().magic(), 1.0e6f);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void doomIsRegistered(GameTestHelper helper) {
		helper.assertTrue(EventTypes.isRegistered(DoomClockEvent.TYPE_ID), "doom_clock is a registered event type");
		helper.assertTrue(EventTypes.create(DoomClockEvent.TYPE_ID, UUID.randomUUID()) instanceof DoomClockEvent, "loads back as a Doomsday Clock");
		helper.assertTrue(DoomTuning.health(1, false) == DoomTuning.HEALTH, "full health for one fighter");
		helper.assertTrue(DoomTuning.health(1, true) < DoomTuning.health(1, false), "the early Doom is weaker");
		helper.assertTrue(DoomTuning.health(3, false) > DoomTuning.health(1, false), "scales with fighters");
		helper.assertTrue(DoomTuning.HEALTH > 4000, "more health than any other boss (Galactus 4000)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void threeBigBossesScheduleTheClock(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		DoomWorldState ws = DoomWorldState.get(level.getServer());
		long oldPending = ws.pendingAt, oldCool = ws.cooldownUntilDay;
		ws.pendingAt = -1;
		ws.cooldownUntilDay = -1;
		BigBossKills.clear(level.getServer(), p.getUUID());
		boolean clockRunning = DoomClockEvent.active(level.getServer()) != null;
		BigBossKills.record(p, "titan");
		BigBossKills.record(p, "titan"); // a duplicate: not a new boss
		BigBossKills.record(p, "oathbreaker");
		helper.assertTrue(BigBossKills.distinct(level.getServer(), p.getUUID()).size() == 2, "two distinct bosses");
		helper.assertTrue(ws.pendingAt < 0, "two bosses: nothing scheduled yet");
		BigBossKills.record(p, "galactus");
		helper.assertTrue(BigBossKills.reachedDoom(level.getServer(), p.getUUID()), "three distinct bosses reach Doom");
		if (!clockRunning) {
			long now = level.getServer().overworld().getGameTime();
			helper.assertTrue(ws.pendingAt >= now + DoomTuning.START_DELAY_MIN - 1 && ws.pendingAt <= now + DoomTuning.START_DELAY_MAX + 1,
					"the clock is scheduled 1-2 days out: " + (ws.pendingAt - now));
		}
		BigBossKills.clear(level.getServer(), p.getUUID());
		ws.pendingAt = oldPending;
		ws.cooldownUntilDay = oldCool;
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anchorsSlowTheClock(GameTestHelper helper) {
		DoomClockEvent e = new DoomClockEvent(UUID.randomUUID());
		e.debugSetClock(0.9);
		double full = e.debugStep(100);
		helper.assertTrue(Math.abs(full - 100) < 1e-6, "full speed: 100 ticks off per 100: " + full);
		e.debugAnchorDown();
		double one = e.debugStep(100);
		helper.assertTrue(Math.abs(one - 75) < 1e-6, "one anchor: 75: " + one);
		e.debugAnchorDown();
		e.debugAnchorDown();
		double three = e.debugStep(100);
		helper.assertTrue(Math.abs(three - 25) < 1e-6, "three anchors: 25: " + three);
		e.debugAnchorDown();
		helper.assertTrue(Math.abs(e.debugStep(100) - 25) < 1e-6, "never below a quarter speed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void phaseThresholdsAndFloors(GameTestHelper helper) {
		helper.assertTrue(DoomTuning.phaseFor(1f) == 1 && DoomTuning.phaseFor(0.76f) == 1, "phase 1 down to 75%");
		helper.assertTrue(DoomTuning.phaseFor(0.74f) == 2, "phase 2 below 75%");
		helper.assertTrue(DoomTuning.phaseFor(0.54f) == 3, "phase 3 below 55%");
		helper.assertTrue(DoomTuning.phaseFor(0.34f) == 4, "phase 4 below 35%");
		helper.assertTrue(DoomTuning.phaseFor(0.14f) == 5, "phase 5 below 15%");
		DoctorDoomEntity d = spawnDoom(helper, true, false, false);
		smash(helper.getLevel(), d);
		float f = d.getHealth() / d.getMaxHealth();
		helper.assertTrue(d.isAlive() && Math.abs(f - 0.75f) < 0.001f, "one huge hit stops at the phase 2 line: " + f);
		d.debugSetPhase(helper.getLevel(), 3);
		smash(helper.getLevel(), d);
		f = d.getHealth() / d.getMaxHealth();
		helper.assertTrue(Math.abs(f - 0.35f) < 0.001f, "in phase 3 it stops at the phase 4 line: " + f);
		d.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void restingOnAFloorStartsTheNextPhase(GameTestHelper helper) {
		DoctorDoomEntity d = spawnDoom(helper, true, false, true);
		d.debugSetPhase(helper.getLevel(), 3);
		smash(helper.getLevel(), d);
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(d.action() == DoctorDoomEntity.TRANSITION && d.pendingPhase() == 4,
					"held on the 35% floor he changes into phase 4 (action " + d.action() + ", pending " + d.pendingPhase() + ")");
			d.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void earlyDoomNeverReachesPhaseFive(GameTestHelper helper) {
		DoctorDoomEntity d = spawnDoom(helper, false, true, true);
		d.debugSetPhase(helper.getLevel(), 4);
		smash(helper.getLevel(), d);
		float f = d.getHealth() / d.getMaxHealth();
		helper.assertTrue(Math.abs(f - 0.15f) < 0.001f, "the early Doom stops at 15%: " + f);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(d.defeated(), "at 15% the early Doom is beaten");
			helper.assertTrue(d.phase() == 4, "and never became God Emperor: phase " + d.phase());
			d.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyHitIsCapped(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.setHealth(p.getMaxHealth());
		float capped = DoomCombat.capped(p, 1000f);
		helper.assertTrue(capped <= p.getMaxHealth() * DoomTuning.HIT_CAP + 1e-3, "capped at 80% of max health: " + capped);
		DoctorDoomEntity d = spawnDoom(helper, true, false, false);
		p.invulnerableTime = 0;
		DoomCombat.hit(d, p, 1000f, false);
		helper.assertTrue(p.isAlive() && p.getHealth() >= p.getMaxHealth() * (1 - DoomTuning.HIT_CAP) - 0.01f,
				"a 1000 hit leaves a full-health player alive: " + p.getHealth());
		d.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void powerStealComesBack(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		DoctorDoomEntity d = spawnDoom(helper, true, false, true);
		d.debugSetPhase(helper.getLevel(), 4);
		d.stealPower(helper.getLevel(), p);
		helper.assertTrue(PowerSuppression.isSuppressed(p), "the stolen power is off");
		int left = PowerSuppression.remaining(p);
		helper.assertTrue(left <= DoomTuning.STEAL_TICKS && left > DoomTuning.STEAL_TICKS - 5, "for 15 seconds: " + left);
		helper.assertTrue(DoomTuning.STEAL_TICKS == 300, "15 s is 300 ticks");
		d.debugExpireSteal();
		helper.runAfterDelay(3, () -> {
			helper.assertFalse(d.stealing(), "Doom gave it back");
			helper.assertFalse(PowerSuppression.isSuppressed(p), "the power works again");
			// and if he dies holding one, it comes back too
			d.stealPower(helper.getLevel(), p);
			d.discard();
			helper.assertFalse(PowerSuppression.isSuppressed(p), "his death hands it back");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void arenaRewriteNeverBreaksPlayerBlocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(new BlockPos(4, 4, 4));
		int r = 3;
		ThroneArena.restore(level, origin, r);
		helper.assertTrue(ThroneArena.intact(level, origin, r), "the arena builds whole");
		// a player puts a block where the floor was (and one nearby off-plan)
		BlockPos floorSpot = null;
		for (BlockPos pos : ThroneArena.plan(origin, r).keySet()) {
			if (pos.getY() == origin.getY() - 1 && Math.abs(pos.getX() - origin.getX()) == 2) {
				floorSpot = pos;
				break;
			}
		}
		helper.assertTrue(floorSpot != null, "found a floor block");
		level.setBlock(floorSpot, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
		BlockPos off = origin.offset(0, 2, 0);
		level.setBlock(off, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
		ThroneArena.rewrite(level, origin, r);
		helper.assertTrue(level.getBlockState(floorSpot).is(Blocks.DIAMOND_BLOCK), "the rewrite left the player's block");
		helper.assertTrue(level.getBlockState(off).is(Blocks.GOLD_BLOCK), "and the off-plan one");
		ThroneArena.restore(level, origin, r);
		helper.assertTrue(level.getBlockState(floorSpot).is(Blocks.DIAMOND_BLOCK), "the restore left it too");
		for (var en : ThroneArena.plan(origin, r).entrySet()) {
			if (!en.getKey().equals(floorSpot)) {
				helper.assertTrue(level.getBlockState(en.getKey()) == en.getValue(), "every other arena block came back at " + en.getKey());
			}
		}
		// temp blocks: only natural ground or air is taken, and a player's change is never undone
		TempBlocks temp = new TempBlocks();
		BlockPos a = helper.absolutePos(new BlockPos(1, 2, 1)), b = helper.absolutePos(new BlockPos(2, 2, 1));
		level.setBlock(b, Blocks.CHEST.defaultBlockState(), 3);
		helper.assertTrue(temp.place(level, a, Blocks.OBSIDIAN.defaultBlockState()), "air can be built in");
		helper.assertFalse(temp.place(level, b, Blocks.OBSIDIAN.defaultBlockState()), "a chest (block entity) is never replaced");
		level.setBlock(a, Blocks.EMERALD_BLOCK.defaultBlockState(), 3); // a player swaps our block
		temp.restore(level);
		helper.assertTrue(level.getBlockState(a).is(Blocks.EMERALD_BLOCK), "a player's block is never undone by the restore");
		helper.assertTrue(level.getBlockState(b).is(Blocks.CHEST), "the chest is untouched");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void variantsAreWeakGlowingCopies(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Mob v = DoomVariants.spawn(level, "oathbreaker", helper.absoluteVec(new Vec3(4.5, 2, 4.5)), false);
		helper.assertTrue(v != null, "the Oathbreaker variant spawned");
		helper.assertTrue(DoomVariants.isVariant(v) && v.getTags().contains(DoomCombat.DOOM_SIDE) && v.getTags().contains(BigBossKills.NO_CREDIT_TAG),
				"tagged: variant, Doom's side, no credit");
		helper.assertTrue(v.isCurrentlyGlowing(), "it glows");
		DoomVariants.collapse(level, v);
		helper.assertTrue(DoomVariants.spawn(level, "not_a_boss", helper.absoluteVec(new Vec3(4.5, 2, 4.5)), false) == null, "an unknown id spawns nothing");
		helper.succeed();
	}
}
