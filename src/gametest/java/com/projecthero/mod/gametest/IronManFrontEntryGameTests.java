package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCuts;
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
		h.assertTrue(s.recall(p), "right-clicked: it opens");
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
			h.assertTrue(s.recall(p), "right-clicked: it opens");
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
		called(h, x, z, backOpens, turn, false);
	}

	/** {@code walks}: standing still as it comes down in front of them, they walk into its open back (the approved film). */
	private static void called(GameTestHelper h, double x, double z, boolean backOpens, boolean turn, boolean walks) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		s.moveTo(mid.x + x, s.getY(), mid.z + z);
		p.moveTo(mid.x, p.getY(), mid.z, 0f, 0f);
		s.setInvisible(true); // as a parked Mk XII is
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(s.calledIn(), "H: on its way");
		boolean[] seen = { false, false, false };
		Vec3 where = p.position();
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
				h.assertTrue(walks || p.position().distanceTo(where) < 1.0e-6, "and nothing moves them");
			}
			seen[2] |= s.stepKind() == IronManSentryEntity.STEP_IN;
			if (s.stepKind() == IronManSentryEntity.STEP_FLY_ON && s.isOpen() && !seen[0]) {
				seen[0] = true;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && seen[0], "it closed round them");
			h.assertTrue(seen[2] == walks, walks ? "they walked in" : "it came to them");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitInFrontOpensItsBack(GameTestHelper h) {
		called(h, 0.5, 2.6, true, false, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitBehindOpensItsFront(GameTestHelper h) {
		called(h, 0.5, -2.6, false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aCalledSuitBesideThemOpensItsBack(GameTestHelper h) {
		called(h, 2.8, 0.0, true, false, true);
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
			if (i == SentryPlates.HELMET) {
				continue; // the doors at the back
			}
			float v = 0f;
			for (int t = 0; t <= SentryPlates.OPEN_TICKS; t++) {
				v = SentryPlates.at(i, 0f, true, t, false, 0f, false);
			}
			h.assertTrue(v > 0.99f, "plate " + i + " open by then (" + v + ")");
			for (int t = 0; t <= SentryPlates.CLOSE_TICKS + 1; t++) {
				v = SentryPlates.at(i, 1f, false, t, false, 0f, false);
				if (v > 0.02f) {
					shut[i] = 0; // (a small bounce as it shuts)
				}
				if (v <= 0.02f && shut[i] == 0) {
					shut[i] = t;
				}
			}
			h.assertTrue(v <= 1.0e-4f, "plate " + i + " shut by then (" + v + ")");
		}
		h.assertTrue(shut[SentryPlates.UPPER_ARM] < shut[SentryPlates.CHEST] && shut[SentryPlates.CHEST] < shut[SentryPlates.FACE], "arms, chest, faceplate");
		h.assertTrue(SentryPlates.at(SentryPlates.HELMET, 0f, true, 14, false, 0f, false) == 0f && SentryPlates.at(SentryPlates.FACE, 0f, true, 14, true, 0f, false) == 0f,
				"the helmet opens on one side only");
		for (int i = 1; i < SentryPlates.COUNT; i++) {
			h.assertTrue(shut[i] < shut[SentryPlates.FACE], "the faceplate last (" + i + " at " + shut[i] + ", it at " + shut[SentryPlates.FACE] + ")");
		}
		h.succeed();
	}

	/** User: "the edge of the flaps that touch the rest of the armour arent connected": every hinge is an edge of its plate and of what it hangs on, at every angle. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyFlapHangsOnByItsHinge(GameTestHelper h) {
		float px = SentryCuts.PX;
		for (float grow : new float[] { 0.25f, 0.5f, 1f }) { // slim, thick and dome suits (only a helmet has a dome)
			for (String bone : new String[] { "helmet", "chest", "right_upper_arm", "left_upper_arm", "right_thigh", "left_thigh", "right_boot", "left_boot" }) {
				if (grow > 0.6f && !bone.equals("helmet")) {
					continue;
				}
				float[] in = switch (bone) {
					case "helmet" -> new float[] { -4, 4, 24, 32, -4, 4 };
					case "chest" -> new float[] { -4, 4, 12, 24, -2, 2 };
					case "right_upper_arm" -> new float[] { -8, -4, 12, 24, -2, 2 };
					case "left_upper_arm" -> new float[] { 4, 8, 12, 24, -2, 2 };
					case "right_thigh" -> new float[] { -4, 0, 4, 12, -2, 2 };
					case "left_thigh" -> new float[] { 0, 4, 4, 12, -2, 2 };
					case "right_boot" -> new float[] { -4, 0, 0, 4, -2, 2 };
					default -> new float[] { 0, 4, 0, 4, -2, 2 };
				};
				float[] b = new float[7]; // the outermost skin; the innermost is 0.05 px round the body
				for (int i = 0; i < 6; i++) {
					b[i] = (in[i] + (i % 2 == 0 ? -grow : grow)) * px;
					in[i] = (in[i] + (i % 2 == 0 ? -0.05f : 0.05f)) * px;
				}
				b[6] = in[3];
				for (boolean back : new boolean[] { false, true }) {
					var pieces = SentryCuts.of(bone, b, back);
					for (var p : pieces) {
						if (p.hinge() == null) {
							continue;
						}
						String what = bone + " plate " + p.plate() + (back ? " back" : " front") + " +" + grow;
						var hinge = p.hinge();
						float[] line = { hinge.x(), hinge.y(), hinge.z() };
						int a = hinge.axis();
						int over = hinge.cutAxis() * 2;
						h.assertTrue(hinge.cut() > in[over] + 0.01f * px && hinge.cut() < in[over + 1] - 0.01f * px, what + ": the cut goes through every skin");
						float[] own = drawn(p.box(), b);
						h.assertTrue(own[a * 2 + 1] > own[a * 2], what + ": there is a plate");
						int outside = 0;
						for (int k = 0; k < 3; k++) {
							if (k != a) {
								h.assertTrue(at(line[k], own[k * 2]) || at(line[k], own[k * 2 + 1]), what + ": its hinge is an edge of it");
								outside += at(line[k], b[k * 2]) || at(line[k], b[k * 2 + 1]) ? 1 : 0;
							}
						}
						h.assertTrue(outside >= 1, what + ": on the outer skin");
						for (float t = 0.02f; t < 1f; t += 0.07f) { // all along it: what it hangs on is there, and it stays there
							line[a] = own[a * 2] + (own[a * 2 + 1] - own[a * 2]) * t;
							if (p.plate() == SentryPlates.SHOULDER && (back ? b[5] - line[a] : line[a] - b[4]) < px) {
								continue; // the cap reaches over the arm's opening there
							}
							boolean held = false;
							for (var o : pieces) {
								held |= o != p && (p.on() == null ? o.hinge() == null : o == p.on()) && touches(drawn(o.box(), b), line);
							}
							h.assertTrue(held, what + ": nothing to hang on at " + t);
							for (float open = 0f; open <= 1.1f; open += 0.1f) {
								var v = hinge.turn(hinge.most() * open).transformPosition(new org.joml.Vector3f(line[0], line[1], line[2]));
								h.assertTrue(v.distance(line[0], line[1], line[2]) < 1.0e-4f, what + ": off its edge at " + open);
							}
						}
					}
				}
			}
		}
		h.succeed();
	}

	private static boolean at(float a, float b) {
		return Math.abs(a - b) < 1.0e-4f;
	}

	/** The part of the box there is any suit in. */
	private static float[] drawn(SentryCuts.Box x, float[] b) {
		return new float[] { Math.max(x.x0(), b[0]), Math.min(x.x1(), b[1]), Math.max(x.y0(), b[2]), Math.min(x.y1(), b[3]), Math.max(x.z0(), b[4]),
				Math.min(x.z1(), b[5]) };
	}

	private static boolean touches(float[] box, float[] p) {
		for (int k = 0; k < 3; k++) {
			if (p[k] < box[k * 2] - 1.0e-4f || p[k] > box[k * 2 + 1] + 1.0e-4f) {
				return false;
			}
		}
		return true;
	}

	/** v0.18.11 (user, the approved film): an enemy in front of them: out of the back, and the suit is left standing between them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void anEnemyInFrontMeansOutOfTheBack(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Vec3 mid = h.absoluteVec(new Vec3(4.0, 2.0, 3.6));
		p.moveTo(mid.x, p.getY(), mid.z, 0f, 0f);
		var foe = net.minecraft.world.entity.EntityType.HUSK.create(h.getLevel());
		foe.setNoAi(true);
		foe.setPersistenceRequired();
		foe.moveTo(mid.x, p.getY(), mid.z + 2.6, 180f, 0f);
		h.getLevel().addFreshEntity(foe);
		h.runAfterDelay(2, () -> {
			IronManSentryEntity s = IronManSentryEntity.deploy(p);
			h.assertTrue(s.isOpen() && s.back(), "its back opens");
			h.runAfterDelay(IronManSentryEntity.EJECT_CLOSE_TICK + 3, () -> {
				h.assertTrue(along(s, p) < -0.8, "they are behind it (" + along(s, p) + ")");
				h.assertTrue(s.distanceTo(foe) < p.distanceTo(foe) && s.pieceCount() == 4, "and it stands between them and the enemy");
				foe.discard();
				s.discard();
				leave(h, p);
				h.succeed();
			});
		});
	}

	/** v0.18.11 (user, the approved film): on the move they are never stopped: they go on out of it and it stands guard where they left it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void onTheMoveTheyWalkOnOutOfIt(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity[] s = { null };
		int[] t = { 0 };
		h.onEachTick(() -> {
			if (p.isRemoved() || t[0] > 40) {
				return;
			}
			Vec3 by = new Vec3(0, 0, 0.12);
			p.setKnownMovement(by);
			p.setPos(p.position().add(t[0] < 34 ? by : Vec3.ZERO));
			if (++t[0] == 3) {
				s[0] = IronManSentryEntity.deploy(p);
				h.assertTrue(s[0].isOpen() && s[0].pieceCount() == 4 && worn(p) == 0, "it opens in their stride");
				h.assertTrue(!IronManSentryEntity.steppingIn(p), "and does not hold them");
			}
		});
		h.runAfterDelay(80, () -> {
			h.assertTrue(!s[0].isRemoved() && s[0].phase() == IronManSentryEntity.PHASE_IDLE && !s[0].isOpen(), "shut, on guard (" + s[0].phase() + ")");
			h.assertTrue(along(s[0], p) > 0.8, "behind them (" + along(s[0], p) + ")");
			s[0].discard();
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.18.11 (user): a nanotech suit never opens, not even one that is kept as an ordinary standing suit; every plate suit does. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nanotechHasNoPlates(GameTestHelper h) {
		for (String[] c : new String[][] { { "mark_18", "" }, { "mark_11", "plates" }, { "mark_2", "plates" } }) {
			var tag = new net.minecraft.nbt.CompoundTag();
			IronManSentryEntity s = com.projecthero.mod.ironman.entity.IronManEntityTypes.SENTRY.create(h.getLevel());
			s.saveWithoutId(tag);
			tag.putString("Suit", c[0]);
			s.load(tag);
			h.assertTrue(c[0].equals(s.suitId()), "it is a " + c[0] + ": " + s.suitId());
			h.assertTrue(s.hasPlates() == !c[1].isEmpty(), c[0] + " opens: " + s.hasPlates());
			s.discard();
		}
		h.succeed();
	}
}
