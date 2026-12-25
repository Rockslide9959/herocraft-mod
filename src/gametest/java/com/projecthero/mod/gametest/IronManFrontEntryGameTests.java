package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryPlates;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "change how the player enters and exits the suit in sentry mode ... according to whats in the video"): out of
 * the front, forwards; back in backwards, turned to the suit's facing; the plates' order; no room in front; never a piece lost.
 */
public class IronManFrontEntryGameTests implements FabricGameTest {
	private static double along(IronManSentryEntity s, ServerPlayer p) {
		return p.position().subtract(s.position()).dot(Vec3.directionFromRotation(0f, s.getYRot()));
	}

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (var slot : IronManSentryEntity.SLOTS) {
			n += p.getItemBySlot(slot).isEmpty() ? 0 : 1;
		}
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void theOwnerWalksForwardOutAndItSealsBehindThem(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s.isOpen() && worn(p) == 0 && s.pieceCount() == 4, "open, and the four pieces are the suit's");
		h.runAfterDelay(6, () -> h.assertTrue(Math.abs(along(s, p)) < 0.2, "held inside while it opens (" + along(s, p) + ")"));
		h.runAfterDelay(24, () -> h.assertTrue(along(s, p) > 0.2, "walking out of the FRONT (" + along(s, p) + ")"));
		h.runAfterDelay(IronManSentryEntity.EJECT_CLOSE_TICK + 4, () -> {
			h.assertTrue(along(s, p) > 1.0, "clear of it, in front (" + along(s, p) + ")");
			h.assertTrue(!s.isOpen() && s.sealing() && s.stepperId() == -1, "and it seals itself behind them");
		});
		h.runAfterDelay(IronManSentryEntity.EJECT_CLOSE_TICK + SentryPlates.CLOSE_TICKS + 5, () -> {
			h.assertTrue(!s.sealing() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4, "sealed, on guard");
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theOwnerTurnsRoundAndStepsBackwardsIn(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.moveTo(s.getX(), s.getY(), s.getZ() + 1.0, 0f, 0f);
		p.moveTo(s.getX() + 1.2, s.getY(), s.getZ() + 0.6, 90f, 0f); // at its side, a little in front of it
		com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.unsuitedC(p);
		h.assertTrue(s.stepKind() == IronManSentryEntity.STEP_APPROACH, "recalled: walked round to its front first");
		boolean[] sawIn = { false };
		h.onEachTick(() -> {
			if (s.isRemoved() || p.isRemoved()) {
				return;
			}
			h.assertTrue(worn(p) + s.pieceCount() == 4, "four pieces, on them or in the suit (" + worn(p) + "+" + s.pieceCount() + ")");
			if (s.stepKind() == IronManSentryEntity.STEP_IN) {
				sawIn[0] = true;
				h.assertTrue(along(s, p) > -0.1, "coming in from the front (" + along(s, p) + ")");
				h.assertTrue(IronManSentryEntity.steppingIn(p), "unhurtable meanwhile");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "it closed round them");
			h.assertTrue(sawIn[0], "backwards, out of the front spot");
			h.assertTrue(Math.abs(Mth.wrapDegrees(p.getYRot() - s.getYRot())) < 1f, "facing the suit's way");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aWallInFrontTurnsItToTheRoom(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				h.setBlock(new BlockPos(x, y, 2), Blocks.STONE); // right in front of them (looking south)
			}
		}
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(Math.abs(Mth.wrapDegrees(s.getYRot())) > 40f, "it turns to where there is room (" + s.getYRot() + ")");
		h.runAfterDelay(IronManSentryEntity.EJECT_CLOSE_TICK + 3, () -> {
			h.assertTrue(p.distanceTo(s) > 0.6 && h.getLevel().noCollision(p), "out of it, and not in the wall (" + p.distanceTo(s) + ")");
			h.assertTrue(s.pieceCount() == 4, "the suit whole");
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void boxedInOnAllSidesStillWorksBothWays(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		for (int x = 2; x <= 4; x++) {
			for (int z = 0; z <= 2; z++) {
				for (int y = 2; y < 5; y++) {
					if (x != 3 || z != 1) {
						h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
					}
				}
			}
		}
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.runAfterDelay(IronManSentryEntity.EJECT_CLOSE_TICK + SentryPlates.CLOSE_TICKS + 5, () -> {
			h.assertTrue(worn(p) == 0 && s.pieceCount() == 4 && h.getLevel().noCollision(p), "out of it where they stand");
			com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.unsuitedC(p);
			h.assertTrue(s.stepperId() == p.getId(), "and it opens for them again");
			h.succeedWhen(() -> {
				h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "back in it");
				leave(h, p);
			});
		});
	}

	/**
	 * Called with H from a suit parked {@code x}, {@code z} off the middle, its owner in the middle looking south (+z): v0.18.11 (user: "if the
	 * suit is in front of you it opens up in the bsck ... if its behind you it opens up in front"). {@code turn}: they look round once it is close.
	 */
	private static void called(GameTestHelper h, double x, double z, boolean backOpens, boolean turn) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x + x, s.getY(), mid.z + z);
		p.moveTo(mid.x, p.getY(), mid.z, 0f, 0f);
		s.setInvisible(true); // as a parked Mk XII is
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(s.calledIn(), "H: on its way");
		boolean[] seen = { false, false };
		h.onEachTick(() -> {
			if (s.isRemoved() || p.isRemoved()) {
				return;
			}
			if (s.isOpen()) {
				h.assertTrue(s.back() == backOpens, "the " + (backOpens ? "back" : "front") + " opens, and it never swaps");
				h.assertTrue(!s.isInvisible(), "no cloak while it opens and closes");
				if (turn && !seen[1]) {
					seen[1] = true;
					p.setYRot(170f);
				}
			}
			if (s.stepKind() == IronManSentryEntity.STEP_IN && !seen[0]) {
				seen[0] = true;
				h.assertTrue(s.isOpen(), "open");
				h.assertTrue(along(s, p) * (backOpens ? -1 : 1) > 0.9, "they stand on its open side (" + along(s, p) + ")");
				h.assertTrue(Math.abs(Mth.wrapDegrees(s.getYRot())) < 1f, "facing the way they looked (" + s.getYRot() + ")");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && seen[0], "it closed round them");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitInFrontOpensItsBack(GameTestHelper h) {
		called(h, 0.5, 2.6, true, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitBehindOpensItsFront(GameTestHelper h) {
		called(h, 0.5, -2.6, false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitBesideThemOpensItsBack(GameTestHelper h) {
		called(h, 2.8, 0.0, true, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void lookingRoundAtTheLastMomentChangesNothing(GameTestHelper h) {
		called(h, 0.5, 2.6, true, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aWallInFrontOfThemBringsItRoundBehind(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				h.setBlock(new BlockPos(x, y, 5), x == 7 && y > 2 ? Blocks.AIR : Blocks.STONE); // a way through at the end
			}
		}
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.5));
		s.moveTo(mid.x + 2.5, s.getY(), mid.z + 2.2);
		p.moveTo(mid.x, p.getY(), mid.z, 0f, 0f);
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(s.calledIn(), "H: on its way");
		h.onEachTick(() -> h.assertTrue(s.isRemoved() || !s.isOpen() || !s.back(), "no room in front of them: it opens at the front, behind them"));
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "it closed round them");
			leave(h, p);
		});
	}

	/** The film's order: every plate open in time; closing, the arms first, the helmet late, the faceplate last after a pause. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePlatesCloseArmsFirstFaceplateLast(GameTestHelper h) {
		int[] shut = new int[SentryPlates.COUNT];
		for (int i = 0; i < SentryPlates.COUNT; i++) {
			float v = 0f;
			for (int t = 0; t <= SentryPlates.OPEN_TICKS; t++) {
				v = SentryPlates.step(i, v, true, t);
			}
			h.assertTrue(v > 0.999f, "plate " + i + " open by then (" + v + ")");
			for (int t = 0; t <= SentryPlates.CLOSE_TICKS + 1; t++) {
				v = SentryPlates.step(i, v, false, t);
				if (v <= 0f && shut[i] == 0) {
					shut[i] = t;
				}
			}
			h.assertTrue(v <= 0f, "plate " + i + " shut by then (" + v + ")");
		}
		h.assertTrue(shut[SentryPlates.R_UPPER_ARM] < shut[SentryPlates.CHEST] && shut[SentryPlates.CHEST] < shut[SentryPlates.HELMET], "arms, chest, helmet");
		for (int i = 1; i < SentryPlates.COUNT; i++) {
			h.assertTrue(shut[i] + 2 < SentryPlates.FACE_DROP_TICK, "a pause before the faceplate (" + i + ")");
		}
		h.succeed();
	}
}
