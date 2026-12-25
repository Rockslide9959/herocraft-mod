package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.later;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "it cant return to the player through blocks it must find an open path"): a Sentry Mode suit sent to somebody in a stone
 * hut goes in through its door, out again the same way, and waits outside a hut without one. Checked every tick: never in a block, never a jump.
 */
public class IronManSentryTripGameTests implements FabricGameTest {
	private static final BlockPos DOOR = new BlockPos(6, 2, 5);

	/** Stone round x 4..5, z 5..6, three high, with a roof; the only way in is on the far side from the suit's straight line. */
	private static void hut(GameTestHelper h, boolean open) {
		for (int x = 3; x <= 6; x++) {
			for (int z = 4; z <= 7; z++) {
				for (int y = 2; y <= 5; y++) {
					if (y == 5 || x == 3 || x == 6 || z == 4 || z == 7) {
						h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
					}
				}
			}
		}
		if (open) {
			door(h);
		}
	}

	private static void door(GameTestHelper h) {
		h.setBlock(DOOR, Blocks.AIR);
		h.setBlock(DOOR.above(), Blocks.AIR);
	}

	/** Every tick: the suit is in open air and has not jumped, but for the last steps round a body. */
	private static void watch(GameTestHelper h, IronManLendGameTests.Pair t, Entity who) {
		Vec3[] was = { t.suit().position() };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			IronManSentryEntity s = t.suit();
			if (s.isRemoved()) {
				return;
			}
			Vec3 at = s.position();
			boolean onBody = at.distanceTo(who.position()) < 2.6 || at.distanceTo(t.owner().position()) < 2.6;
			if (!onBody) {
				h.assertTrue(h.getLevel().noCollision(s, s.getBoundingBox().deflate(0.1)), "in a block at " + h.relativeVec(at));
				h.assertTrue(at.distanceTo(was[0]) < 4.5, "jumped " + at.distanceTo(was[0]));
			}
			was[0] = at;
		});
	}

	private static Wolf dog(GameTestHelper h, IronManLendGameTests.Pair t) {
		Wolf w = EntityType.WOLF.create(h.getLevel());
		Vec3 p = h.absoluteVec(new Vec3(4.5, 2, 5.5));
		w.moveTo(p.x, p.y, p.z, 0f, 0f);
		w.setNoAi(true);
		w.setPersistenceRequired();
		w.tame(t.owner());
		h.getLevel().addFreshEntity(w);
		return w;
	}

	private static void thereAndBack(GameTestHelper h, String suit, boolean pet) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, suit);
		hut(h, true);
		Vec3 home = t.suit().position();
		Wolf w = pet ? dog(h, t) : null;
		if (pet) {
			t.friend().moveTo(t.owner().getX(), t.owner().getY(), t.owner().getZ());
		}
		watch(h, t, pet ? w : t.friend());
		boolean[] back = { false };
		h.assertTrue(pet ? SentryLend.useOnPet(t.owner(), w) : SentryLend.use(t.owner(), t.friend()), "sent");
		h.succeedWhen(() -> {
			boolean on = pet ? t.suit().stepKind() == IronManSentryEntity.STEP_PET : SentryLend.wornBy(t.friend()) == t.suit();
			if (!back[0]) {
				h.assertTrue(on, "in through the door and on");
				back[0] = true;
				tapH(t.owner(), true);
			}
			h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().position().distanceTo(home) < 0.6 && t.suit().pieceCount() == 4, "out again and home");
			if (w != null) {
				w.discard();
			}
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void roundToAFriendAndHome(GameTestHelper h) {
		thereAndBack(h, EraThree.SENTINEL, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void anOlderMarkToo(GameTestHelper h) {
		thereAndBack(h, "mark_9", false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void roundToADogAndHome(GameTestHelper h) {
		thereAndBack(h, EraThree.SENTINEL, true);
	}

	/** No door: it waits outside, says so, and goes in as soon as there is one. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void itWaitsForAWayIn(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		hut(h, false);
		watch(h, t, t.friend());
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		later(h, 420, () -> {
			h.assertTrue(SentryLend.wornBy(t.friend()) == null && t.suit().waitingOutside(), "outside, waiting");
			door(h);
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit() && !t.suit().waitingOutside(), "in, once there is a door");
				t.end();
			});
		});
	}

	/** H calls it off while it waits. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void hCallsItOff(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		hut(h, false);
		watch(h, t, t.friend());
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		later(h, 200, () -> {
			h.assertTrue(t.suit().waitingOutside(), "waiting");
			tapH(t.owner(), false);
			h.succeedWhen(() -> {
				h.assertTrue(EraThree.SENTINEL.equals(IronManArmor.wornSuitId(t.owner())), "onto its owner instead");
				t.end();
			});
		});
	}

	/** Its place was built over: it stands guard where it came off, whole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void noWayHome(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		Vec3 home = t.suit().position();
		boolean[] shut = { false };
		h.onEachTick(() -> {
			EraThreeTestKit.pump(h);
			if (!shut[0] && SentryLend.wornBy(t.friend()) == t.suit()) {
				shut[0] = true;
				BlockPos b = BlockPos.containing(home);
				h.getLevel().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
				h.getLevel().setBlockAndUpdate(b.above(), Blocks.STONE.defaultBlockState());
				tapH(t.owner(), true);
			}
		});
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		h.succeedWhen(() -> {
			h.assertTrue(shut[0] && t.suit().phase() == IronManSentryEntity.PHASE_IDLE, "given up");
			h.assertTrue(t.suit().pieceCount() == 4 && h.getLevel().noCollision(t.suit(), t.suit().getBoundingBox().deflate(0.05)), "whole, in open air " + h.relativeVec(t.suit().position()) + t.suit().noPhysics);
			t.end();
		});
	}

	/** Whoever it was for is gone while it waits outside: home, whole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theFriendIsGoneOnTheWay(GameTestHelper h) {
		h.onEachTick(() -> EraThreeTestKit.pump(h));
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		Vec3 home = t.suit().position();
		hut(h, false);
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		later(h, 80, () -> {
			h.assertTrue(t.suit().waitingOutside(), "waiting");
			EraThreeTestKit.leave(h, t.friend());
			h.succeedWhen(() -> {
				h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().position().distanceTo(home) < 0.6 && t.suit().pieceCount() == 4, "home, whole");
				t.end();
			});
		});
	}

	/** Its owner logs out on the way: the suit is still there afterwards, once, whole, in open air. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void theOwnerIsGoneOnTheWay(GameTestHelper h) {
		h.onEachTick(() -> EraThreeTestKit.pump(h));
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		hut(h, true);
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		later(h, 10, () -> {
			EraThreeTestKit.leave(h, t.owner());
			later(h, 200, () -> {
				h.assertTrue(!t.suit().isRemoved() && t.suit().pieceCount() == 4 && t.suit().phase() == IronManSentryEntity.PHASE_IDLE, "still there, whole");
				h.assertTrue(h.getLevel().noCollision(t.suit(), t.suit().getBoundingBox().deflate(0.05)), "in open air");
				t.end();
				h.succeed();
			});
		});
	}

	/** Defense doesn't dive through a roof: with stone between them it goes round, and never sets off on the straight line. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void noDiveThroughARoof(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
			}
		}
		t.suit().setMode(IronManSentryEntity.DEFENSIVE);
		watch(h, t, t.owner());
		Vec3 up = h.absoluteVec(new Vec3(3.5, 30, 3.5));
		h.onEachTick(() -> {
			if (h.getTick() < 40) {
				t.owner().moveTo(up.x, up.y - h.getTick() * 0.5, up.z, 0f, 0f);
				t.owner().setOnGround(false);
				t.owner().setDeltaMovement(0, -1.2, 0);
				t.owner().fallDistance = 30f;
				h.assertTrue(!t.suit().catching(), "no dive through stone");
			}
		});
		later(h, 60, () -> {
			t.end();
			h.succeed();
		});
	}
}
