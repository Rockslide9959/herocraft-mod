package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCatch;
import com.projecthero.mod.ironman.entity.SentryPlates;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11, the mid-air catch: C while falling brings the parked suit down on you in time or says it can't; the four pieces are always
 * in exactly one place; the boots fire above the ground; whatever ends the fall early leaves an ordinary call; Defense catches a deadly fall.
 */
public class IronManMidAirCatchGameTests implements FabricGameTest {
	private static int worn(ServerPlayer p) {
		int n = 0;
		for (var slot : IronManSentryEntity.SLOTS) {
			n += p.getItemBySlot(slot).isEmpty() ? 0 : 1;
		}
		return n;
	}

	/** Put {@code p} in the open air {@code up} blocks over their suit, already dropping. */
	private static void dropFrom(ServerPlayer p, double up) {
		p.moveTo(p.getX(), p.getY() + up, p.getZ(), 0f, 0f);
		p.setOnGround(false);
		p.setDeltaMovement(0, -0.6, 0);
		p.fallDistance = 4f;
	}

	/** A mock player has no client to fall for them. */
	private static void fall(ServerPlayer p) {
		if (p.onGround() || IronManFlight.isFlying(p)) {
			return;
		}
		Vec3 v = p.getDeltaMovement();
		double y = p.getY() + v.y;
		double floor = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(p.position(), p.position().add(0, v.y - 0.01, 0),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation().y;
		p.fallDistance += (float) -v.y;
		if (y <= floor) {
			p.setPos(p.getX(), floor, p.getZ());
			p.setOnGround(true);
			return;
		}
		p.setPos(p.getX(), y, p.getZ());
		p.setOnGround(false);
		p.setDeltaMovement(0, (v.y - 0.08) * 0.98, 0);
	}

	private static void rise(IronManSentryEntity s, double up) {
		s.moveTo(s.getX(), s.getY() + up, s.getZ(), 0f, 0f); // out of the test cage's barriers
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aFallingOwnerIsCaughtAndFliesOn(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		p.getAbilities().invulnerable = false;
		IronManSentryEntity s = park(h, p);
		rise(s, 30);
		double ground = p.getY();
		dropFrom(p, 90);
		h.assertTrue(SentryCatch.falling(p) && EraThreeCall.catchable(p), "there is time for it");
		IronManSuitCall.unarmouredC(p);
		h.assertTrue("catching".equals(EraThreeCall.takeLastSaid(p)), "and it says so");
		boolean[] saw = new boolean[3];
		h.onEachTick(() -> {
			if (p.isRemoved() || saw[2]) {
				return;
			}
			boolean on = IronManArmor.wearingFullSuit(p, EraThree.SENTINEL);
			h.assertTrue(on ? s.isRemoved() : worn(p) == 0 && s.pieceCount() == 4 && !s.isRemoved(), "the suit is whole, in one place");
			saw[0] |= s.stepKind() == IronManSentryEntity.STEP_DIVE;
			saw[1] |= s.stepKind() == IronManSentryEntity.STEP_CATCH && IronManSentryEntity.steppingIn(p) && s.distanceTo(p) < 4;
			fall(p);
			SentryCatch.tickBurn(p);
			if (IronManFlight.isFlying(p)) {
				saw[2] = true;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(saw[2], "its boots fired");
			h.assertTrue(saw[0] && saw[1], "it dived, then closed round them");
			h.assertTrue(!p.onGround() && p.getY() > ground && !SentryCatch.burning(p), "above the ground, flying");
			h.assertTrue(!IronManSentryEntity.steppingIn(p) && p.fallDistance == 0f, "nothing left over");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void withNoTimeItSaysSoAndPromisesNothing(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(h.getLevel(), s.blockPosition()); // (shut in the cage it couldn't set off at all)
		BlockPos ledge = s.blockPosition().above(25);
		h.getLevel().setBlockAndUpdate(ledge, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		dropFrom(p, 30); // over the cage, a ledge close below
		h.assertTrue(SentryCatch.falling(p) && !EraThreeCall.catchable(p), "too low for it");
		IronManSuitCall.unarmouredC(p);
		h.assertTrue("too_late".equals(EraThreeCall.takeLastSaid(p)), "said so");
		h.runAfterDelay(3, () -> {
			h.assertTrue(!s.catching() && s.calledIn() && s.pieceCount() == 4 && worn(p) == 0, "it sets off the usual way");
			h.getLevel().setBlockAndUpdate(ledge, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aFallThatEndsEarlyIsAnOrdinaryCall(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		rise(s, 30);
		dropFrom(p, 90);
		IronManSuitCall.unarmouredC(p);
		h.runAfterDelay(5, () -> {
			h.assertTrue(s.stepKind() == IronManSentryEntity.STEP_DIVE, "on its way down");
			p.setOnGround(true); // a ledge
			p.setDeltaMovement(Vec3.ZERO);
			p.fallDistance = 0f;
		});
		h.runAfterDelay(8, () -> {
			h.assertTrue(!s.catching() && s.calledIn() && s.phase() == IronManSentryEntity.PHASE_ARRIVE, "called in as usual");
			h.assertTrue(s.pieceCount() == 4 && worn(p) == 0 && !IronManSentryEntity.steppingIn(p), "nothing changed hands");
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void anOwnerGoneMidCatchLeavesTheSuitWhole(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		rise(s, 30);
		dropFrom(p, 90);
		IronManSuitCall.unarmouredC(p);
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				fall(p);
				if (s.stepKind() == IronManSentryEntity.STEP_CATCH) {
					leave(h, p);
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(p.isRemoved() && !s.catching(), "they left in the middle of it");
			h.assertTrue(!s.isRemoved() && s.pieceCount() == 4 && !IronManSentryEntity.steppingIn(p), "the suit has all of itself");
			s.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void aSuitInDefenseCatchesADeadlyFall(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		p.getAbilities().invulnerable = false;
		IronManSentryEntity s = park(h, p);
		rise(s, 40);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		dropFrom(p, 85);
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				fall(p);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_vii") && s.isRemoved(), "on them before the ground");
			h.assertTrue(!p.onGround(), "in the air");
			leave(h, p);
		});
	}

	/** A long drop, the suit standing on something: it is not pushed into the ground by its owner's fall, and dives once, all the way. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aSuitOnTheGroundCatchesALongFall(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		p.getAbilities().invulnerable = false;
		IronManSentryEntity s = park(h, p);
		rise(s, 30);
		var under = net.minecraft.core.BlockPos.containing(s.getX(), s.getY() - 0.5, s.getZ());
		s.setPos(s.getX(), under.getY() + 1.0, s.getZ());
		p.serverLevel().setBlockAndUpdate(under, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		dropFrom(p, 185);
		h.assertTrue(!SentryCatch.rushed(p, s.distanceTo(p)), "time for an unhurried one");
		IronManSuitCall.unarmouredC(p);
		h.assertTrue("catching".equals(EraThreeCall.takeLastSaid(p)), "and it says so");
		boolean[] on = new boolean[2];
		h.onEachTick(() -> {
			if (p.isRemoved() || on[0]) {
				return;
			}
			on[0] = IronManArmor.wearingFullSuit(p, EraThree.SENTINEL);
			on[1] |= s.catching(); // (called this tick, it sets out on its next)
			h.assertTrue(on[0] || !on[1] || s.catching(), "once diving it never gives the catch up");
			fall(p);
		});
		h.succeedWhen(() -> {
			h.assertTrue(on[0] && on[1] && !p.onGround(), "caught in the air");
			p.serverLevel().removeBlock(under, false);
			leave(h, p);
		});
	}

	/** Every plate, the faceplate too, is seen to close before the suit is worn: over several ticks, and home two ticks early. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPlateIsShutBeforeTheSuitIsWorn(GameTestHelper h) {
		for (boolean rush : new boolean[] { false, true }) {
			int ticks = SentryCatch.closeTicks(rush) - SentryCatch.DRAW_IN_TICKS - 2;
			for (int i = 0; i < SentryPlates.COUNT; i++) {
				float v = 1f;
				int moving = 0, clock = 0;
				for (int t = 0; t < ticks; t++) {
					float was = v;
					for (int pass = 0; pass < SentryCatch.plateSpeed(rush); pass++) {
						v = SentryPlates.at(i, 1f, false, clock++, false, 0f, true);
					}
					moving += v < was ? 1 : 0;
				}
				h.assertTrue(v <= 1.0e-4f, "plate " + i + " still open at " + v + " when the suit goes on (rushed " + rush + ")");
				h.assertTrue(i != SentryPlates.FACE || moving >= 3, "the faceplate snaps shut in " + moving + " ticks (rushed " + rush + ")");
			}
		}
		h.succeed();
	}
}
