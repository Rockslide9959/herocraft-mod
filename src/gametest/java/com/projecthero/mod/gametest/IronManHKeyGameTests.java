package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.SLOTS;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.List;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** v0.18.11 (user): Tony Stark's H key -- tap, hold, Sneak + hold and with no suit on, row by row ({@link IronManHKey}'s table). */
public class IronManHKeyGameTests implements FabricGameTest {
	private static final int HOLD = IronManHKey.HOLD_TICKS;

	private static List<IronManSentryEntity> sentries(GameTestHelper h, ServerPlayer p) {
		return h.getLevel().getEntities(IronManEntityTypes.SENTRY, p.getBoundingBox().inflate(20), s -> p.getUUID().equals(s.ownerId()));
	}

	private static long carried(ServerPlayer p) {
		return p.getInventory().items.stream().filter(s -> s.getItem() instanceof IronManArmorItem).count();
	}

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (var slot : SLOTS) {
			n += p.getItemBySlot(slot).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static void sneakHold(ServerPlayer p) {
		long now = p.level().getGameTime();
		IronManHKey.press(p, true);
		IronManHKey.tick(p, now + HOLD);
		IronManHKey.release(p, false, now + HOLD + 3);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aTapIsTheHelmetOnEverySuit(GameTestHelper h) {
		for (String suit : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", EraThree.SENTINEL }) {
			ServerPlayer p = suited(h, suit);
			tapH(p, false);
			h.assertTrue(IronManFaceplate.isOpen(p) && worn(p) == 4, suit + ": open, still in it");
			tapH(p, true);
			h.assertTrue(!IronManFaceplate.isOpen(p) && worn(p) == 4, suit + ": shut again, sneaking or not");
			leave(h, p);
		}
		ServerPlayer p = suited(h, "mark_4");
		tapH(p, false);
		h.assertFalse(IronManFaceplate.isOpen(p), "the Mk IV's dome stays sealed");
		leave(h, p);
		h.succeed();
	}

	/** The edges: one tick short of the hold is still a tap, at the hold it is none, a cancelled press is nothing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theReleaseEdges(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		long now = p.level().getGameTime();
		IronManHKey.press(p, false);
		h.assertFalse(IronManFaceplate.isOpen(p), "nothing on the press itself");
		IronManHKey.release(p, false, now + HOLD - 1);
		h.assertTrue(IronManFaceplate.isOpen(p), "one tick short: a tap");
		IronManHKey.press(p, false);
		IronManHKey.release(p, false, now + HOLD);
		h.assertTrue(IronManFaceplate.isOpen(p), "at the hold: no tap");
		IronManHKey.press(p, false);
		IronManHKey.release(p, true, now);
		h.assertTrue(IronManFaceplate.isOpen(p), "a screen opened: nothing");
		IronManHKey.release(p, false, now);
		h.assertTrue(IronManFaceplate.isOpen(p), "a release without a press: nothing");
		leave(h, p);
		h.succeed();
	}

	/** Really held for half a second: out of the suit, and letting go afterwards calls nothing back. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void holdingHStepsOutIntoSentryMode(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManEnergy.setEnergy(p, EraThree.SENTINEL, 0f); // a dead reactor lets go too
		IronManHKey.press(p, false);
		h.succeedWhen(() -> {
			h.assertTrue(worn(p) == 0 && sentries(h, p).size() == 1, "stepped out, one sentry");
			h.assertTrue(sentries(h, p).get(0).pieceCount() == 4, "with the four pieces");
			IronManHKey.release(p, false);
			h.assertFalse(sentries(h, p).get(0).calledIn(), "letting go calls nothing");
			sentries(h, p).forEach(IronManSentryEntity::discard);
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void eachSuitHasItsOwnHold(GameTestHelper h) {
		h.assertTrue(IronManHKey.holdTicks("mark_6", false) == 10 && IronManHKey.holdTicks(EraThree.HULKBUSTER, false) == 10, "Sentry Mode: half a second");
		h.assertTrue(IronManHKey.holdTicks(HulkbusterParts.SUIT_ID, false) == SentryShiftC.HB_CLIMB_HOLD_TICKS, "the Hulkbuster I's climb out");
		h.assertTrue(IronManHKey.holdTicks("mark_1", false) == 60 && IronManHKey.holdTicks("mark_4", true) == 60, "the eject: 3 s, sneaking or not");
		h.assertTrue(IronManHKey.picks("mark_v", false) && IronManHKey.picks("mark_v", true) && IronManHKey.picks("mark_2", false)
				&& !IronManHKey.picks("mark_2", true) && !IronManHKey.picks("mark_6", false), "the two choices");
		h.assertTrue(IronManHKey.picks("mark_12", false) && !IronManHKey.picks("mark_12", true), "the Mk XII's: Sentry Mode or Cloak");
		for (String suit : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v" }) {
			h.assertFalse(IronManHKey.storesOnSneak(suit), suit + ": only a Gantry takes it off");
		}
		ServerPlayer p = suited(h, "mark_1");
		IronManHKey.press(p, true);
		h.assertTrue(EraOneEject.holding(p), "Mk I: the eject is running");
		IronManHKey.release(p, false, p.level().getGameTime() + 40);
		h.assertTrue(!EraOneEject.holding(p) && worn(p) == 4 && !IronManFaceplate.isOpen(p), "let go at 2 s: nothing");
		wear(p, "mark_v");
		IronManHKey.press(p, false);
		h.assertFalse(EraOneEject.holding(p) || EraOneMk7Moves.holdingShiftC(p), "Mk V: the choice is the client's");
		IronManHKey.release(p, true);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void holdingHEjectsAWreckedMkOne(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_1");
		IronManEnergy.setEnergy(p, "mark_1", 0f);
		IronManHKey.press(p, false);
		h.runAfterDelay(40, () -> h.assertTrue(worn(p) == 4, "still in it after 2 s"));
		h.succeedWhen(() -> {
			h.assertTrue(worn(p) == 0, "out");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sneakAndHoldPutsTheSuitInTheInventory(GameTestHelper h) {
		for (String suit : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9", EraThree.SENTINEL }) {
			ServerPlayer p = suited(h, suit);
			IronManEnergy.setIntegrity(p, suit, 321f);
			IronManEnergy.setEnergy(p, suit, 0f); // works on a dead reactor
			sneakHold(p);
			h.assertTrue(worn(p) == 0 && carried(p) == 4, suit + ": four pieces carried (" + worn(p) + " / " + carried(p) + ")");
			h.assertTrue(sentries(h, p).isEmpty(), suit + ": no sentry");
			tapH(p, false);
			h.assertTrue(IronManArmor.wearingFullSuit(p, suit) && carried(p) == 0, suit + ": a tap puts it back on");
			h.assertTrue(near(IronManEnergy.integrity(p, suit), 321), suit + ": integrity kept: " + IronManEnergy.integrity(p, suit));
			h.assertTrue(IronManEnergy.energy(p, suit) < 5f, suit + ": and the charge: " + IronManEnergy.energy(p, suit));
			leave(h, p);
		}
		h.succeed();
	}

	/** Three free slots for four pieces: refused, and nothing lost. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullInventoryNeverLosesAPiece(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_6");
		for (int i = 3; i < p.getInventory().items.size(); i++) {
			p.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
		}
		sneakHold(p);
		h.assertTrue(worn(p) == 4 && carried(p) == 0, "stays on");
		p.getInventory().items.set(3, ItemStack.EMPTY);
		sneakHold(p);
		h.assertTrue(worn(p) == 0 && carried(p) == 4, "one more slot and it comes off");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void logOutOrDeathEndsAHold(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		long now = p.level().getGameTime();
		IronManHKey.press(p, true);
		h.assertTrue(IronManHKey.holding(p), "held");
		IronManHKey.forget(p);
		IronManHKey.tick(p, now + HOLD + 5);
		h.assertTrue(!IronManHKey.holding(p) && worn(p) == 4, "forgotten: it stays on");
		IronManHKey.press(p, false);
		h.assertTrue(EraOneMk7Moves.holdingShiftC(p), "stepping out");
		// logs out in the middle (taking a mock player off the list doesn't fire the event a real log-out does)
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(p.connection, h.getLevel().getServer());
		leave(h, p);
		h.assertFalse(IronManHKey.holding(p), "a log-out ends it");
		h.assertTrue(worn(p) == 4 && sentries(h, p).isEmpty(), "in the suit they logged out in");
		h.succeed();
	}

	/** What decides, for the client, whether plain H is Iron Man's or the power selector's. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void withNothingToCallHStaysThePowerSelector(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(IronManSuitCall.hasSomethingForH(p), "nothing at all");
		p.getInventory().add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_1", EraThreeTestKit.TYPES[0])));
		h.assertFalse(IronManSuitCall.hasSomethingForH(p), "an Era I piece can't be put on with a key");
		p.getInventory().add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_6", EraThreeTestKit.TYPES[0])));
		h.assertTrue(IronManSuitCall.hasSomethingForH(p), "a Mk VII helmet can");
		p.getInventory().clearContent();
		wear(p, EraThree.SENTINEL);
		h.assertFalse(IronManSuitCall.hasSomethingForH(p), "in a suit there is nothing to call");
		IronManSentryEntity s = park(h, p);
		h.assertTrue(IronManSuitCall.hasSomethingForH(p), "parked");
		s.discard();
		leave(h, p);
		h.succeed();
	}

	/** A Mk VII and a Mk XI out: the one parked last comes, whichever era it is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitParkedLastComes(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity old = park(h, p);
		BlockPos at = h.absolutePos(new BlockPos(6, 2, 6));
		old.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		h.runAfterDelay(25, () -> {
			wear(p, "mark_6");
			IronManSentryEntity last = park(h, p);
			h.assertTrue(IronManSuitCall.hOptions(p).size() == 2, "both listed");
			tapH(p, false);
			h.assertFalse(old.calledIn(), "the Mk XI stays");
			h.assertTrue(last.calledIn() || last.stepKind() != 0 || last.isOpen() || IronManArmor.wearingAnyIronMan(p) || last.mode() == IronManSentryEntity.FOLLOW,
					"the Mk VII answers");
			old.discard();
			last.discard();
			leave(h, p);
			h.succeed();
		});
	}

	/** C with no suit on points to H, and Shift + C in a suit with no move of its own does nothing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void cNeitherCallsNorTakesOff(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		EraThreeTestKit.tap(p, com.projecthero.mod.hero.AbilitySlot.SLOT_6, true);
		p.setShiftKeyDown(true);
		AbilityRouter.handleInput(p, 6, true);
		h.assertFalse(EraOneMk7Moves.holdingShiftC(p), "Shift+C holds toward nothing");
		AbilityRouter.handleInput(p, 6, false);
		p.setShiftKeyDown(false);
		h.assertTrue(worn(p) == 4, "still in it");
		IronManSentryEntity s = park(h, p);
		EraThreeTestKit.tap(p, com.projecthero.mod.hero.AbilitySlot.SLOT_6, false);
		h.assertFalse(s.calledIn(), "C calls nothing");
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
