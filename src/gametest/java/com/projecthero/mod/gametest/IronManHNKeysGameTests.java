package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisCall;
import com.projecthero.mod.ironman.extremis.Undersheath;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.ironman.suit.SuitSummon;
import com.projecthero.mod.network.SuitOrderPayload;
import com.projecthero.mod.network.SuitStatusPayload.Row;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** v0.18.11 (user): "H is the suit on your body, N is all your other suits" -- the table cell by cell, with and without Extremis, and the Armour menu. */
public class IronManHNKeysGameTests implements FabricGameTest {
	private static final int HOLD = IronManHKey.HOLD_TICKS;
	private static final String XVI = EraFour.EXTREMIS;

	private static void holdH(ServerPlayer p, boolean sneak, int ticks) {
		long now = p.level().getGameTime();
		IronManHKey.press(p, sneak);
		IronManHKey.tick(p, now + HOLD);
		IronManHKey.tick(p, now + ticks);
		IronManHKey.release(p, false, now + ticks + 1);
	}

	/** Tapped as each client sends it: the virus has the key itself, without it the client asks for the menu. */
	private static void tapN(ServerPlayer p) {
		if (Extremis.has(p)) {
			n(p, true);
			n(p, false);
		} else {
			SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.OPEN, "", 0, ""));
		}
	}

	private static void n(ServerPlayer p, boolean pressed) {
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_8.number(), pressed);
	}

	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer p, int x, int z) {
		BlockPos at = new BlockPos(x, 2, z);
		h.setBlock(at, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(at);
		be.bindTo(p.getUUID());
		return be;
	}

	private static void end(GameTestHelper h, ServerPlayer p, IronManSentryEntity... suits) {
		for (IronManSentryEntity s : suits) {
			s.discard();
		}
		leave(h, p);
	}

	// ------------------------------------------------------------------ no suit on

	@GameTest(template = EMPTY_STRUCTURE)
	public void noSuitTapHBringsTheSuitParkedLast(GameTestHelper h) {
		for (boolean virus : new boolean[] { false, true }) {
			ServerPlayer p = suited(h, EraThree.SENTINEL);
			if (virus) {
				Extremis.give(p);
			}
			IronManSentryEntity s = park(h, p);
			tapH(p, false);
			h.assertTrue(s.calledIn(), "it comes, virus " + virus);
			end(h, p, s);
		}
		h.succeed();
	}

	/** Both stand there: H is the usual one's with the inner suit in, the Mk XVI's with it out. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void withTheInnerSuitOutHBringsTheMkSixteenFirst(GameTestHelper h) {
		ServerPlayer p = suited(h, XVI);
		Extremis.give(p);
		IronManSentryEntity best = park(h, p);
		BlockPos at = h.absolutePos(new BlockPos(6, 2, 6));
		best.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		h.runAfterDelay(25, () -> {
			wear(p, EraThree.SENTINEL);
			IronManSentryEntity last = park(h, p);
			h.assertFalse(ExtremisCall.ownsH(p), "the inner suit is in: the usual order");
			tapN(p);
			h.assertTrue(Undersheath.out(p) && ExtremisCall.ownsH(p), "out: the armour first");
			tapH(p, false);
			var call = com.projecthero.mod.ironman.suit.MicroRepeaterCall.state(p); // (it comes in its parts)
			h.assertTrue(call != null && call.suitId().equals(XVI) && !last.calledIn(), "the Mk XVI comes, not the one parked last");
			end(h, p, best, last);
			h.succeed();
		});
	}

	/** The client opens the power selector; the server must call nothing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noSuitHoldHCallsNothing(GameTestHelper h) {
		for (boolean virus : new boolean[] { false, true }) {
			ServerPlayer p = suited(h, EraThree.SENTINEL);
			if (virus) {
				Extremis.give(p);
			}
			IronManSentryEntity s = park(h, p);
			SuitMenuOrders.takeOpened(p);
			holdH(p, false, HOLD + 5);
			h.assertFalse(s.calledIn() || IronManArmor.wearingAnyIronMan(p), "nothing comes, virus " + virus);
			h.assertTrue(SuitMenuOrders.takeOpened(p) == 0, "and no menu, virus " + virus);
			end(h, p, s);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void noSuitTapN(GameTestHelper h) {
		ServerPlayer p = tony(h);
		tapN(p);
		h.assertTrue(SuitMenuOrders.takeOpened(p) == 1 && !Undersheath.out(p), "without the virus: the menu, also with no suit to show");
		Extremis.give(p);
		tapN(p);
		h.assertTrue(SuitMenuOrders.takeOpened(p) == 0 && Undersheath.out(p), "with it: the inner suit");
		tapN(p);
		h.assertTrue(SuitMenuOrders.takeOpened(p) == 0 && !Undersheath.out(p), "and back in");
		end(h, p);
		h.succeed();
	}

	/** Really held: the menu, and no longer the Mk XVI. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void noSuitHoldNWithTheVirusOpensTheMenu(GameTestHelper h) {
		ServerPlayer p = suited(h, XVI);
		Extremis.give(p);
		IronManSentryEntity s = park(h, p);
		n(p, true);
		h.succeedWhen(() -> {
			h.assertTrue(SuitMenuOrders.takeOpened(p) == 1, "the menu");
			n(p, false);
			h.assertTrue(!Undersheath.out(p) && !s.calledIn(), "no inner suit and no call");
			end(h, p, s);
		});
	}

	// ------------------------------------------------------------------ in a suit

	@GameTest(template = EMPTY_STRUCTURE)
	public void inASuitTapHIsTheHelmetAndNTheMenu(GameTestHelper h) {
		for (boolean virus : new boolean[] { false, true }) {
			for (String suit : new String[] { "mark_1", "mark_4", "mark_6", EraThree.SENTINEL, XVI }) {
				ServerPlayer p = suited(h, suit);
				if (virus) {
					Extremis.give(p);
				}
				String what = suit + ", virus " + virus;
				tapH(p, false);
				h.assertTrue(IronManFaceplate.isOpen(p) != "mark_4".equals(suit), "the helmet: " + what);
				h.assertTrue(SuitMenuOrders.takeOpened(p) == 0, "H is not the menu: " + what);
				tapN(p);
				h.assertTrue(SuitMenuOrders.takeOpened(p) == 1, "N is, once: " + what);
				h.assertTrue(IronManArmor.wearingFullSuit(p, suit) && !Undersheath.out(p), "still in it: " + what);
				end(h, p);
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void inTheMkSixteenHoldHStillStepsOut(GameTestHelper h) {
		ServerPlayer p = suited(h, XVI);
		Extremis.give(p);
		IronManHKey.press(p, false);
		h.succeedWhen(() -> {
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "out of it");
			h.assertTrue(SuitMenuOrders.takeOpened(p) == 0, "no menu");
			IronManHKey.release(p, true);
			end(h, p, h.getLevel().getEntities(com.projecthero.mod.ironman.entity.IronManEntityTypes.SENTRY, p.getBoundingBox().inflate(20), s -> p.getUUID().equals(s.ownerId()))
					.toArray(IronManSentryEntity[]::new));
		});
	}

	/** With nobody near, Shift + H neither calls a suit nor takes the worn one off. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftHIsAboutOthersOnly(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		holdH(p, true, IronManHKey.SEND_TICKS);
		h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "worn: it stays on");
		IronManSentryEntity s = park(h, p);
		tapH(p, true);
		h.assertFalse(s.calledIn(), "a tap brings nothing to him");
		h.assertTrue(SuitMenuOrders.takeOpened(p) == 0, "and is not the menu");
		end(h, p, s);
		h.succeed();
	}

	// ------------------------------------------------------------------ the menu

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMenuSaysWhereEverySuitIsAndWhyItCantCome(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		IronManSentryEntity s = park(h, p);
		wear(p, EraThree.SENTINEL);
		p.getInventory().add(new ItemStack(IronManItems.armor("mark_6", TYPES[0])));
		com.projecthero.mod.ironman.TonyStark.state(p).builtSuits.add("mark_1");
		Row worn = SuitStatus.row(p, EraThree.SENTINEL), out = SuitStatus.row(p, "mark_vii"), part = SuitStatus.row(p, "mark_6"), lost = SuitStatus.row(p, "mark_1");
		h.assertTrue("worn".equals(worn.why()) && "no_platform".equals(worn.home()), "worn, with nowhere to go: " + worn);
		h.assertTrue(out.why().isEmpty() && "no_platform".equals(out.home()), "changes into the parked one: " + out);
		h.assertTrue(part.state() == SuitStatus.State.IN_PACK.ordinal() && "take_off".equals(part.why()), "in his pack: " + part);
		h.assertTrue(lost.state() == SuitStatus.State.UNKNOWN.ordinal() && "unknown".equals(lost.why()) && SuitSummon.NOTHING.equals(lost.home()), "built, but gone: " + lost);
		platform(h, p, 6, 6);
		h.assertTrue(SuitStatus.row(p, EraThree.SENTINEL).home().isEmpty() && SuitStatus.row(p, "mark_vii").home().isEmpty(), "a free platform: both can go");
		s.setIntegrity(0f);
		h.assertTrue("wrecked".equals(SuitStatus.row(p, "mark_vii").why()), "broken");
		h.assertFalse(SuitMenuOrders.one(p, "mark_vii", true) || s.calledIn(), "and a click on it calls nothing");
		end(h, p, s);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aClickOnACardCallsThatSuit(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		IronManSentryEntity s = park(h, p);
		h.assertTrue(SuitMenuOrders.one(p, "mark_vii", true) && s.calledIn(), "it comes");
		end(h, p, s);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sendHomeNeedsAFreePlatform(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		h.assertFalse(SuitMenuOrders.one(p, EraThree.SENTINEL, false), "none yet");
		h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE, "it stands there");
		platform(h, p, 6, 6);
		h.assertTrue(SuitMenuOrders.one(p, EraThree.SENTINEL, false), "now there is one");
		h.assertTrue(SuitStatus.state(s) == SuitStatus.State.GOING_HOME, "off it goes: " + SuitStatus.state(s));
		end(h, p, s);
		h.succeed();
	}

	/** One platform for two suits: one goes, the other is named, and the worn one stays on. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void sendAllHomeCountsTheOnesWithoutAPlatform(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		Extremis.give(p);
		IronManSentryEntity a = park(h, p);
		BlockPos at = h.absolutePos(new BlockPos(6, 2, 2));
		a.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		h.runAfterDelay(25, () -> {
			wear(p, EraThree.SENTINEL);
			IronManSentryEntity b = park(h, p);
			wear(p, XVI);
			platform(h, p, 6, 6);
			SuitSummon.Sent sent = SuitMenuOrders.sendAllHome(p);
			h.assertTrue(sent.went() == 1 && sent.noPlatform().size() == 1 && sent.other().isEmpty(), "one went, one has no platform: " + sent);
			h.assertTrue(IronManArmor.wearingFullSuit(p, XVI), "the worn one stays on");
			end(h, p, a, b);
			h.succeed();
		});
	}

	/** Sent home from its own card, the worn suit flies off without him. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theWornSuitGoesHomeFromItsCard(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		platform(h, p, 6, 6);
		IronManEnergy.setEnergy(p, EraThree.SENTINEL, IronManEnergy.capacity(EraThree.SENTINEL));
		h.assertTrue(SuitMenuOrders.one(p, EraThree.SENTINEL, false), "sent");
		h.succeedWhen(() -> {
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "off him");
			end(h, p, h.getLevel().getEntities(com.projecthero.mod.ironman.entity.IronManEntityTypes.SENTRY, p.getBoundingBox().inflate(20), s -> p.getUUID().equals(s.ownerId()))
					.toArray(IronManSentryEntity[]::new));
		});
	}
}
