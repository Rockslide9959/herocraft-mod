package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.IronManLendGameTests.pair;
import static com.projecthero.mod.gametest.IronManLendGameTests.untilWorn;
import static com.projecthero.mod.gametest.IronManLendGameTests.whole;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.gametest.IronManLendGameTests.Pair;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.LentFlight;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a squad mate without any power flying a suit they were sent: at its cruise speed and no faster, for as long as they like, and
 * set down gently with nothing of it left on them however it ends.
 */
public class IronManLentFlightGameTests implements FabricGameTest {
	/** Up in the air and flying. */
	private static void up(GameTestHelper h, Pair t) {
		Vec3 at = h.absoluteVec(new Vec3(4.5, 5, 4.5));
		t.friend().moveTo(at.x, at.y, at.z, 0f, 0f);
		t.friend().setOnGround(false);
		h.assertTrue(LentFlight.toggle(t.friend()) && IronManFlight.isFlying(t.friend()) && t.friend().getAbilities().flying, "the double tap takes off");
	}

	private static void down(GameTestHelper h, ServerPlayer p) {
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
	}

	private static void nothingLeft(GameTestHelper h, ServerPlayer p) {
		h.assertTrue(LentFlight.suitId(p) == null && !IronManFlight.isFlying(p) && !p.getAbilities().mayfly && !p.getAbilities().flying
				&& !TonyStark.hasPower(p), "nothing of the suit left on them");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void hoursLaterItIsStillOnThem(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			t.suit().ageForTests(6 * 72000);
			EraThreeTestKit.later(h, 5, () -> {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "six hours on, still worn");
				whole(h, t);
				t.end();
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void cruiseSpeedAndNoFaster(GameTestHelper h) {
		Pair t = pair(h, "mark_2");
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			ServerPlayer p = t.friend();
			p.setSprinting(true);
			h.assertTrue(FlightSpeeds.of(p) == null, "no sprint or boost speed at all");
			float before = t.suit().reactorCharge();
			double cruise = LentFlight.cruise(t.suit().suit()) / 20.0;
			h.assertTrue(cruise * 20 == FlightSpeeds.ironMan("mark_2").cruise, "the suit's own cruise speed");
			Vec3 from = p.position();
			int[] n = { 0 };
			Runnable[] step = new Runnable[1];
			step[0] = () -> {
				if (n[0]++ < 40 && !p.isRemoved()) { // a client that says it flies three times as fast, along the one free way: up
					p.setPos(p.getX(), p.getY() + cruise * 3, p.getZ());
				} else if (n[0] == 42) {
					double gone = p.getY() - from.y;
					h.assertTrue(gone < cruise * 1.15 * 58 && gone > cruise * 20, "held to its cruise speed (" + gone + " blocks, three times would be " + cruise * 120 + ")");
					h.assertTrue(t.suit().reactorCharge() < before, "and it costs the suit's energy");
					t.end();
					h.succeed();
					return;
				}
				EraThreeTestKit.later(h, 1, step[0]);
			};
			step[0].run();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void calledBackInTheAirItLandsThemFirst(GameTestHelper h) {
		Pair t = pair(h, EraThree.STARBOUND);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			t.friend().setShiftKeyDown(true); // sneak flies down up here, it doesn't open the suit
			EraThreeTestKit.later(h, 30, () -> {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit() && IronManFlight.isFlying(t.friend()), "sneaking in the air keeps them in");
				t.friend().setShiftKeyDown(false);
				SentryLend.use(t.owner(), t.friend());
				EraThreeTestKit.later(h, 3, () -> {
					h.assertTrue(!t.suit().isOpen() && !IronManFlight.isFlying(t.friend()) && t.friend().hasEffect(MobEffects.SLOW_FALLING), "still shut, gliding down");
					h.assertTrue(LentFlight.toggle(t.friend()) && !IronManFlight.isFlying(t.friend()), "and no taking off again");
					down(h, t.friend());
					h.succeedWhen(() -> {
						h.assertTrue(SentryLend.sentTo(t.friend()) == null, "then it lets them out");
						nothingLeft(h, t.friend());
						whole(h, t);
						t.end();
					});
				});
			});
		});
	}

	/** Sneak flies down; held on past the landing it doesn't open the suit, pressed again it does. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void sneakHeldThroughALandingDoesntOpenIt(GameTestHelper h) {
		Pair t = pair(h, "mark_2");
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			t.friend().setShiftKeyDown(true);
			EraThreeTestKit.later(h, 5, () -> {
				down(h, t.friend());
				EraThreeTestKit.later(h, 40, () -> {
					h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit() && !IronManFlight.isFlying(t.friend()), "landed, and still in it");
					t.friend().setShiftKeyDown(false);
					EraThreeTestKit.later(h, 3, () -> {
						t.friend().setShiftKeyDown(true);
						h.succeedWhen(() -> {
							h.assertTrue(SentryLend.wornBy(t.friend()) == null, "held again, it opens");
							t.friend().setShiftKeyDown(false);
							t.end();
						});
					});
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void dryItGlidesDownAndStaysOn(GameTestHelper h) {
		Pair t = pair(h, "mark_9");
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			t.suit().setEnergy(0f);
			t.suit().emptyForTests();
			EraThreeTestKit.later(h, 3, () -> {
				h.assertTrue(!IronManFlight.isFlying(t.friend()) && t.friend().hasEffect(MobEffects.SLOW_FALLING), "out of energy it glides");
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "with them in it");
				t.end();
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void anOwnerWhoLeavesDoesntDropTheFriend(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			leave(h, t.owner());
			EraThreeTestKit.later(h, 3, () -> {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit() && t.friend().hasEffect(MobEffects.SLOW_FALLING), "down gently, still in it");
				down(h, t.friend());
				h.succeedWhen(() -> {
					h.assertTrue(SentryLend.sentTo(t.friend()) == null, "then out");
					nothingLeft(h, t.friend());
					whole(h, t);
					t.end();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aFriendWhoLogsOutInTheAirComesBackWithNothing(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			leave(h, t.friend());
			h.succeedWhen(() -> {
				h.assertTrue(!t.suit().lending() && t.suit().pieceCount() == 4 && !t.suit().isRemoved(), "the suit has everything");
				// what their save would bring back: the marker, and leave to fly
				t.friend().setAttached(ModAttachments.LENT_SUIT, EraThree.SENTINEL);
				t.friend().getAbilities().mayfly = true;
				t.friend().getAbilities().flying = true;
				t.friend().setAttached(ModAttachments.IRON_MAN_FLYING, false);
				t.friend().setOnGround(false);
				SentryLend.watch(t.friend());
				nothingLeft(h, t.friend());
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aPortalLeavesTheSuitBehind(GameTestHelper h) {
		Pair t = pair(h, EraThree.WRAITH);
		Vec3 home = t.suit().position();
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			up(h, t);
			ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
			t.friend().teleportTo(nether, 0.5, 90, 0.5, 0f, 0f);
			h.succeedWhen(() -> {
				h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && !t.suit().isNoGravity() && t.suit().position().subtract(home).horizontalDistance() < 12, "the suit stands guard here: " + t.suit().position().subtract(home));
				h.assertTrue(t.suit().pieceCount() == 4 && t.suit().level() == h.getLevel(), "with everything");
				SentryLend.watch(t.friend());
				nothingLeft(h, t.friend());
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void leavingTheSquadEndsIt(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			SquadManager.get(h.getLevel().getServer()).disband(t.squad());
			h.succeedWhen(() -> {
				h.assertTrue(SentryLend.sentTo(t.friend()) == null, "out of the squad, out of the suit");
				whole(h, t);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theOwnersCFetchesIt(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		SentryLend.use(t.owner(), t.friend());
		untilWorn(h, t, () -> {
			for (var slot : EraThreeTestKit.SLOTS) {
				h.assertTrue(t.owner().getItemBySlot(slot).isEmpty(), "the owner wears nothing");
			}
			h.assertTrue(EraThreeCall.key(t.owner(), true), "C is ours");
			boolean[] called = { false };
			h.succeedWhen(() -> {
				called[0] |= t.suit().calledIn();
				h.assertTrue(called[0], "off the friend and called to its owner");
				nothingLeft(h, t.friend());
				t.end();
			});
		});
	}
}
