package com.projecthero.mod.gametest;

import com.projecthero.mod.space.eclipsetoad.EclipseToadEntity;
import com.projecthero.mod.space.eclipsetoad.EclipseToads;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Eclipse Toad. Every toad here has no AI (it would go for the mock players of the tests next door): the tests call what
 * it does by hand.
 */
public class EclipseToadGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4, 2, 4));
		p.moveTo(at.x, at.y, at.z, 0, 0);
		return p;
	}

	private static EclipseToadEntity toad(GameTestHelper h) {
		EclipseToadEntity e = EclipseToads.raise(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4)), 0);
		e.setNoAi(true);
		e.skipWake();
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPhaseIsPlayedAndOneBlastIsOneHit(GameTestHelper h) {
		h.assertTrue(EclipseToadEntity.phaseFor(0.9f) == 1 && EclipseToadEntity.phaseFor(0.66f) == 2 && EclipseToadEntity.phaseFor(0.33f) == 3, "phases at 66% and 33%");
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		h.assertTrue(e.hurt(e.damageSources().playerAttack(p), 90000), "hit");
		float share = e.getHealth() / e.getMaxHealth();
		h.assertTrue(e.isAlive() && Math.abs(share - 0.66f) < 0.01f, "a huge hit stops at phase 2, not " + share);
		h.assertTrue(e.fighters().contains(p.getUUID()), "the attacker counts as a fighter");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theRingCanBeJumped(GameTestHelper h) {
		Vec3 c = new Vec3(0, 64, 0);
		h.assertTrue(EclipseToadEntity.waveHits(c, 12, new Vec3(12, 64, 0), 64), "on the floor it hits");
		h.assertFalse(EclipseToadEntity.waveHits(c, 12, new Vec3(12, 65.4, 0), 64), "jumped");
		h.assertFalse(EclipseToadEntity.waveHits(c, 12, new Vec3(16, 64, 0), 64), "not there yet");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void swallowedPlayersAlwaysComeOut(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		ServerLevel level = h.getLevel();
		e.stomach().swallow(level, p);
		h.assertTrue(e.stomach().holds(p) && p.hasAttached(EclipseToads.SWALLOWED), "inside, with a way back");
		BlockPos floor = p.blockPosition().below();
		h.assertTrue(level.getBlockState(floor).is(EclipseToads.FLESH), "standing on flesh, not " + level.getBlockState(floor));
		h.assertTrue(e.stomach().heart() != null, "there is a heart");
		e.sink(level);
		h.assertFalse(e.stomach().holds(p) || p.hasAttached(EclipseToads.SWALLOWED), "the fight ending lets everyone out");
		h.assertTrue(p.distanceToSqr(e) < 40 * 40, "next to the toad, not " + p.position());
		h.assertTrue(level.getBlockState(floor).isAir(), "the room is gone");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void burstingTheHeartHurtsIt(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer p = mock(h);
		e.stomach().swallow(h.getLevel(), p);
		float before = e.getHealth();
		e.stomach().heart().hurt(e.damageSources().playerAttack(p), 5000);
		h.assertTrue(before - e.getHealth() > e.getMaxHealth() * 0.09f, "it lost " + (before - e.getHealth()));
		h.assertTrue(e.act() == EclipseToadEntity.Act.SPIT, "and throws up");
		e.discard();
		h.assertFalse(p.hasAttached(EclipseToads.SWALLOWED), "removing it lets everyone out");
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void everyFighterIsPaid(GameTestHelper h) {
		EclipseToadEntity e = toad(h);
		ServerPlayer a = mock(h), b = mock(h);
		e.fighters().add(a.getUUID());
		e.fighters().add(b.getUUID());
		e.kill();
		h.assertTrue(e.act() == EclipseToadEntity.Act.DEATH, "dying");
		h.succeedWhen(() -> {
			for (ServerPlayer p : new ServerPlayer[] { a, b }) {
				h.assertTrue(p.getInventory().contains(new ItemStack(EclipseToads.TOOTH)), "a tooth each");
			}
			e.discard();
			a.discard();
			b.discard();
		});
	}
}
