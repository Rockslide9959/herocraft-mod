package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user: "can you make it so that for iron mans sentry mode you can enter from the back and the front?"): the side they stand on opens. */
public class IronManBackEntryGameTests implements FabricGameTest {
	private static double along(IronManSentryEntity s, ServerPlayer p) {
		return p.position().subtract(s.position()).dot(Vec3.directionFromRotation(0f, s.getYRot()));
	}

	/** A parked suit in the middle of the structure, facing south (+z). */
	private static IronManSentryEntity parked(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x, s.getY(), mid.z, 0f, 0f);
		return s;
	}

	private static void stand(IronManSentryEntity s, ServerPlayer p, double x, double z) {
		p.moveTo(s.getX() + x, s.getY(), s.getZ() + z, 0f, 0f);
	}

	private static void wall(GameTestHelper h, int z) {
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
			}
		}
	}

	private static void walksInFromBehind(GameTestHelper h, String suit) {
		ServerPlayer p = suited(h, suit);
		IronManSentryEntity s = parked(h, p);
		stand(s, p, 0.3, -1.9);
		h.assertTrue(s.interact(p, InteractionHand.MAIN_HAND).consumesAction() && s.stepperId() == p.getId(), "right-click: in they go");
		h.assertTrue(s.back() && s.isOpen(), "its back opens");
		boolean[] sawIn = { false };
		h.onEachTick(() -> {
			if (s.isRemoved() || p.isRemoved()) {
				return;
			}
			if (s.stepKind() == IronManSentryEntity.STEP_IN) {
				sawIn[0] = true;
				h.assertTrue(along(s, p) < 0.1, "through the back (" + along(s, p) + ")");
				h.assertTrue(IronManSentryEntity.steppingIn(p), "unhurtable meanwhile");
			}
			h.assertTrue(s.back(), "and it is still the back that closes");
			h.assertTrue(Math.abs(Mth.wrapDegrees(s.getYRot())) < 1f, "it never turns");
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, suit) && s.isRemoved(), "it closed round them");
			h.assertTrue(sawIn[0], "walked in");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void anEraThreeSuitTakesThemInFromBehind(GameTestHelper h) {
		walksInFromBehind(h, EraThree.SENTINEL);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void soDoesTheMark8(GameTestHelper h) {
		walksInFromBehind(h, "mark_vii");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theNearerSideOpensOnEverySentrySuit(GameTestHelper h) {
		for (String suit : EraOneMk7Moves.MODE_SENTRY_SUITS) {
			ServerPlayer p = suited(h, suit);
			IronManSentryEntity s = parked(h, p);
			double[][] at = { { 0, 1.8, 0 }, { 0, -1.8, 1 }, { 1.6, 0.3, 0 }, { 1.6, -0.3, 1 }, { -1.6, 0.3, 0 }, { -1.6, -0.3, 1 }, { 1.3, 1.3, 0 },
					{ -1.3, 1.3, 0 }, { 1.3, -1.3, 1 }, { -1.3, -1.3, 1 } };
			for (double[] a : at) {
				stand(s, p, a[0], a[1]);
				h.assertTrue(s.sideFor(p) == (a[2] == 1), suit + " from " + a[0] + ", " + a[1]);
			}
			s.discard();
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aWallOnOneSideOpensTheOther(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = parked(h, p);
		wall(h, 5); // in front of it
		stand(s, p, 1.3, 0.3);
		h.assertTrue(s.sideFor(p), "no room in front: the back, though they are nearer its front");
		wall(h, 2); // and behind it
		h.assertFalse(s.sideFor(p), "neither: the front, which turns to where there is room");
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				h.setBlock(new BlockPos(x, y, 5), Blocks.AIR);
			}
		}
		stand(s, p, 1.3, -0.3);
		h.assertFalse(s.sideFor(p), "no room behind: the front");
		h.assertTrue(s.recall(p) && !s.back() && Math.abs(Mth.wrapDegrees(s.getYRot())) < 1f, "and it needn't turn");
		s.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theyStillStepOutOfTheFront(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s.isOpen() && !s.back(), "out: the front");
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
