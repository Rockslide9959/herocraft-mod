package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the suit should fly to the player and open up in front or behind and then fly onto them tracking their movements and then
 * close on them, it shouldnt slow the player down"): from the call until it is shut, nothing but the player moves the player.
 */
public class IronManFlyOnGameTests implements FabricGameTest {
	/** Moves somebody as their own client would, and fails if anything else moved, turned, slowed or mounted them since. */
	private static final class Walker {
		private final GameTestHelper h;
		private final ServerPlayer p;
		private final double speed;
		private Vec3 at;
		private float yaw;

		Walker(GameTestHelper h, ServerPlayer p) {
			this.h = h;
			this.p = p;
			speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
			at = p.position();
			yaw = p.getYRot();
		}

		void step(Vec3 to, float look) {
			h.assertTrue(p.position().distanceTo(at) < 1.0e-6, "something moved them " + p.position().distanceTo(at));
			h.assertTrue(Math.abs(Mth.wrapDegrees(p.getYRot() - yaw)) < 1.0e-3, "something turned them");
			h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) >= speed - 1.0e-9 && p.getActiveEffects().isEmpty() && !p.isPassenger(),
					"something slowed or held them");
			p.moveTo(to.x, to.y, to.z, look, 0f);
			at = p.position();
			yaw = p.getYRot();
		}
	}

	private interface Path {
		/** {x, y, z, yaw} at tick {@code t}, from the middle of the floor. */
		double[] at(int t);
	}

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (var slot : IronManSentryEntity.SLOTS) {
			n += p.getItemBySlot(slot).isEmpty() ? 0 : 1;
		}
		return n;
	}

	/** Called from {@code z} away from the middle while its owner goes along {@code path}; {@code back} = the side that must open. */
	private static void called(GameTestHelper h, String suit, double z, boolean back, Path path) {
		ServerPlayer p = suited(h, suit);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x, mid.y, mid.z + z, 0f, 0f);
		p.moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(s.calledIn(), "H: on its way");
		Walker walk = new Walker(h, p);
		int[] t = { 0 };
		boolean[] saw = { false, false };
		h.onEachTick(() -> {
			if (p.isRemoved() || IronManArmor.wearingFullSuit(p, suit)) {
				return; // on
			}
			double[] a = path.at(t[0]++);
			walk.step(mid.add(a[0], a[1], a[2]), (float) a[3]);
			h.assertTrue(worn(p) + s.pieceCount() == 4, "four pieces, on them or in the suit");
			int kind = s.stepKind();
			h.assertTrue(kind == IronManSentryEntity.STEP_NONE || kind == IronManSentryEntity.STEP_FLY_ON || kind == IronManSentryEntity.STEP_ROUND,
					"no step that holds them (" + kind + ")");
			if (s.isOpen()) {
				h.assertTrue(s.back() == back, "the " + (back ? "back" : "front") + " opens and it keeps its side");
			}
			saw[0] |= kind == IronManSentryEntity.STEP_FLY_ON && s.isOpen();
			if (kind == IronManSentryEntity.STEP_ROUND) {
				saw[1] = true;
				h.assertTrue(s.position().distanceTo(p.position()) < 0.6, "closing right on them (" + s.position().distanceTo(p.position()) + ")");
				h.assertTrue(IronManSentryEntity.steppingIn(p), "unhurtable while it closes");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, suit), "it is on");
			h.assertTrue(saw[0] && saw[1], "open beside them, then closing round them");
			h.assertTrue(worn(p) == 4 && !IronManSentryEntity.steppingIn(p) && s.isRemoved(), "one suit, and nothing left on them");
			leave(h, p);
		});
	}

	/** On the spot, but not still: for somebody who stands quite still it lands in front with its back open, and they walk in (IronManFrontEntryGameTests). */
	private static double[] shuffle(int t) {
		return new double[] { Math.sin(t * 0.6) * 0.12, 0, 0, 0 };
	}

	/** Running round a ring. */
	private static double[] ring(int t) {
		double a = t * 0.2;
		return new double[] { Math.sin(a) * 1.3, 0, 1.3 - Math.cos(a) * 1.3 - 1.3, -Math.toDegrees(a) - 90 };
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void fromInFrontOntoSomebodyStanding(GameTestHelper h) {
		called(h, EraThree.SENTINEL, 2.6, true, IronManFlyOnGameTests::shuffle);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void fromBehindOntoSomebodySprintingToAndFro(GameTestHelper h) {
		called(h, EraThree.SENTINEL, -2.6, false, t -> new double[] { Math.sin(t * 0.28) * 1.0, 0, 0, 0 });
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void anEraTwoSuitOntoSomebodyJumping(GameTestHelper h) {
		called(h, "mark_vii", 2.6, true, t -> new double[] { 0, Math.abs(Math.sin(t * 0.26)) * 1.2, 0, 0 });
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void ontoSomebodyRunningInCircles(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x, mid.y, mid.z + 2.6, 0f, 0f);
		double[] first = ring(0);
		p.moveTo(mid.x + first[0], mid.y, mid.z + first[2], (float) first[3], 0f);
		EraThreeTestKit.tapH(p, false);
		Walker walk = new Walker(h, p);
		int[] t = { 0 };
		boolean[] side = { false, false };
		h.onEachTick(() -> {
			if (p.isRemoved() || IronManArmor.wearingFullSuit(p, EraThree.SENTINEL)) {
				return;
			}
			double[] a = ring(t[0]++);
			walk.step(mid.add(a[0], 0, a[2]), (float) a[3]);
			if (s.isOpen()) {
				h.assertTrue(!side[0] || side[1] == s.back(), "turning never makes it swap sides");
				side[0] = true;
				side[1] = s.back();
			} else {
				side[0] = false;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "it is on");
			leave(h, p);
		});
	}

	/** Lost half way (they leave its reach at once): nothing is lost or doubled, they aren't left unhurtable, and it comes after them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void aWallHalfWaySendsItRound(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.5, 2.0, 2.0));
		s.moveTo(mid.x, mid.y, mid.z + 4.0, 0f, 0f);
		p.moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		EraThreeTestKit.tapH(p, false);
		Walker walk = new Walker(h, p);
		boolean[] walled = { false, false };
		int[] n = { 0 };
		h.onEachTick(() -> {
			if (p.isRemoved() || IronManArmor.wearingFullSuit(p, EraThree.SENTINEL)) {
				return;
			}
			walk.step(mid.add(shuffle(n[0]++)[0], 0, 0), 0f);
			h.assertTrue(worn(p) + s.pieceCount() == 4, "four pieces");
			if (!walled[0] && s.stepKind() == IronManSentryEntity.STEP_FLY_ON) {
				walled[0] = true;
				for (int x = 1; x < 8; x++) {
					for (int y = 2; y < 5; y++) {
						h.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
					}
				}
			}
			walled[1] |= walled[0] && s.stepKind() == IronManSentryEntity.STEP_NONE;
		});
		h.succeedWhen(() -> {
			h.assertTrue(walled[1], "it broke off");
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && worn(p) == 4 && !IronManSentryEntity.steppingIn(p), "and came round");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void loggingOutWhileItClosesKeepsTheSuitWhole(GameTestHelper h) {
		logsOut(h, false);
	}

	/** The same half way into its open back. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void loggingOutWhileWalkingInKeepsTheSuitWhole(GameTestHelper h) {
		logsOut(h, true);
	}

	private static void logsOut(GameTestHelper h, boolean still) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x, mid.y, mid.z + 2.6, 0f, 0f);
		p.moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		EraThreeTestKit.tapH(p, false);
		int[] n = { 0 };
		h.onEachTick(() -> {
			if (p.isRemoved()) {
				return;
			}
			int kind = s.stepKind();
			if (still ? kind != IronManSentryEntity.STEP_NONE && kind != IronManSentryEntity.STEP_FLY_ON : kind == IronManSentryEntity.STEP_ROUND) {
				h.assertTrue(!still || kind != IronManSentryEntity.STEP_ROUND, "they walk in");
				leave(h, p);
			} else if (!still) {
				p.moveTo(mid.x + shuffle(n[0]++)[0], mid.y, mid.z, 0f, 0f);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(p.isRemoved(), "it was closing");
			h.assertTrue(!s.isRemoved() && s.pieceCount() == 4 && worn(p) == 0, "the suit has all four, they have none");
			h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !s.isOpen() && !IronManSentryEntity.steppingIn(p), "shut, standing");
			s.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFriendWhoGetsIntoABoatWhileItClosesIsLeftAlone(GameTestHelper h) {
		var t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		boolean[] sat = { false };
		h.onEachTick(() -> {
			if (!sat[0] && !t.friend().isRemoved() && t.suit().stepKind() == IronManSentryEntity.STEP_ROUND) {
				sat[0] = true;
				var boat = net.minecraft.world.entity.EntityType.BOAT.create(h.getLevel());
				boat.moveTo(t.friend().position());
				h.getLevel().addFreshEntity(boat);
				t.friend().startRiding(boat, true);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(sat[0] && SentryLend.sentTo(t.friend()) == null && !IronManSentryEntity.steppingIn(t.friend()), "it let go of them");
			h.assertTrue(t.friend().isPassenger() && t.suit().phase() == IronManSentryEntity.PHASE_IDLE, "still in the boat, and it is home");
			IronManLendGameTests.whole(h, new IronManLendGameTests.Pair(t.owner(), t.friend(), t.suit(), t.squad(), h));
			t.friend().getVehicle().discard();
			t.end();
		});
	}

	/** The suit they wear, sent off them while they run: it slips off, nothing holds them, and it reaches the friend whole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void sentOffARunningOwnerItHoldsNobody(GameTestHelper h) {
		var t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		t.suit().discard();
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 2.0));
		t.owner().moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		EraThreeTestKit.wear(t.owner(), EraThree.WRAITH);
		com.projecthero.mod.ironman.entity.SentrySend.send(t.owner(), t.friend());
		IronManSentryEntity s = SentryLend.sentTo(t.friend());
		h.assertTrue(s != null && worn(t.owner()) == 0 && s.pieceCount() == 4, "off them, all of it in the suit");
		Walker walk = new Walker(h, t.owner());
		int[] n = { 0 };
		h.onEachTick(() -> {
			if (!t.owner().isRemoved()) {
				walk.step(mid.add(Math.sin(n[0]++ * 0.28), 0, 0), 0f);
				h.assertTrue(s.pieceCount() == 4 && worn(t.owner()) == 0, "whole");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(SentryLend.wornBy(t.friend()) == s && !IronManSentryEntity.steppingIn(t.owner()), "round the friend");
			s.discard();
			t.end();
		});
	}

	/** The same straight on to their dog: off the running owner, then down on the dog from above. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void straightOffARunningOwnerOntoTheirDog(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 2.0)), at = h.absoluteVec(new Vec3(4.5, 2.0, 5.5));
		p.moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		var dog = net.minecraft.world.entity.EntityType.WOLF.create(h.getLevel());
		dog.moveTo(at.x, at.y, at.z, 0f, 0f);
		dog.setNoAi(true);
		dog.setPersistenceRequired();
		h.getLevel().addFreshEntity(dog);
		dog.tame(p);
		com.projecthero.mod.ironman.entity.SentrySend.send(p, dog);
		IronManSentryEntity s = SentryLend.onPet(dog);
		h.assertTrue(s != null && worn(p) == 0 && s.pieceCount() == 4, "off them, all of it in the suit");
		Walker walk = new Walker(h, p);
		int[] n = { 0, 0 };
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				EraThreeTestKit.pump(h);
				walk.step(mid.add(Math.sin(n[0]++ * 0.28), 0, 0), 0f);
				h.assertTrue(s.pieceCount() == 4 && worn(p) == 0, "whole");
				n[1] += s.stepKind() == IronManSentryEntity.STEP_PET_ABOVE ? 1 : 0;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(s.stepKind() == IronManSentryEntity.STEP_PET && s.stepperId() == dog.getId() && n[1] > 20, "on the dog, from above");
			s.discard();
			dog.discard();
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aFriendGoesOnRunningToo(GameTestHelper h) {
		var t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.5));
		t.friend().moveTo(mid.x, mid.y, mid.z, 0f, 0f);
		h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
		Walker walk = new Walker(h, t.friend());
		int[] n = { 0 };
		h.onEachTick(() -> {
			if (t.friend().isRemoved() || SentryLend.wornBy(t.friend()) != null) {
				return;
			}
			walk.step(mid.add(Math.sin(n[0] * 0.28), 0, 0), Mth.sin(n[0]++ * 0.1f) * 40f);
			IronManLendGameTests.whole(h, new IronManLendGameTests.Pair(t.owner(), t.friend(), t.suit(), t.squad(), h));
		});
		h.succeedWhen(() -> {
			h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "round them");
			t.end();
		});
	}
}
