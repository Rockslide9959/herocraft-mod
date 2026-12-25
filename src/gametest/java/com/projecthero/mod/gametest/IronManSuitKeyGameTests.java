package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: C with no suit on, all of it through {@link AbilityRouter#handleInput} -- where the real key arrives. (Tests that called the
 * Iron Man side directly passed while the router never let the key through.)
 */
public class IronManSuitKeyGameTests implements FabricGameTest {
	private static final int C = 6;

	private static void c(ServerPlayer p, boolean down) {
		AbilityRouter.handleInput(p, C, down);
	}

	private static void tapC(ServerPlayer p, boolean shift) {
		p.setShiftKeyDown(shift);
		c(p, true);
		c(p, false);
		p.setShiftKeyDown(false);
	}

	/** Ghost Rider next to Tony Stark, which play itself never leaves a player with (the second Primary takes the first one's place). */
	private static void both(ServerPlayer p) {
		var stark = p.getAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE).copy();
		GhostRider.grant(p);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, stark);
	}

	private static IronManSentryEntity away(GameTestHelper h, IronManSentryEntity s, int x, int z) {
		BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
		s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return s;
	}

	/** As the user had it: Ghost Rider first, then Tony Stark, a Mk XI parked near, nothing built on record. The suit comes and goes on. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theKeyBringsAParkedSuitWithAnotherPowerHeld(GameTestHelper h) {
		ServerPlayer p = tony(h);
		TonyStark.revoke(p);
		GhostRider.grant(p);
		TonyStark.grant(p); // (takes Ghost Rider's place: one Primary power)
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity s = away(h, park(h, p), 6, 6);
		tapC(p, false);
		h.assertTrue(s.calledIn() && "coming".equals(EraThreeCall.takeLastSaid(p)), "one tap and it takes off, and says so");
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && !IronManSuitUpManager.inTransition(p), "worn");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyStartsAFarCall(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.moveTo(s.getX(), s.getY() + 40, s.getZ() + EraThree.CALL_NEAR + 12); // (up in the open: another test may be standing there)
		tapC(p, false);
		h.assertTrue(s.calledIn() && "coming".equals(EraThreeCall.takeLastSaid(p)), "a far one sets off");
		tapC(p, false);
		h.assertTrue("on_its_way".equals(EraThreeCall.takeLastSaid(p)), "pressing again says it is on its way");
		s.discard();
		leave(h, p);
		h.succeed();
	}

	/** Two parked, for every way a player can hold Tony Stark: the release must arrive even with no suit on record or another power held. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyWithTwoParkedIsATapOrAHold(GameTestHelper h) {
		for (int way = 0; way < 3; way++) {
			ServerPlayer p = suited(h, EraThree.SENTINEL);
			if (way == 1) {
				both(p);
				h.assertTrue(GhostRider.hasPower(p) && TonyStark.hasPower(p), "both powers");
			}
			IronManSentryEntity a = away(h, park(h, p), 6, 6);
			a.tickCount = 500; // parked long before the other
			wear(p, EraThree.WRAITH);
			IronManSentryEntity b = away(h, park(h, p), 1, 6);
			if (way == 2) {
				TonyStark.markBuilt(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(EraThree.WRAITH));
			}
			h.assertTrue(TonyStark.builtSuitIds(p).isEmpty() == (way != 2), way + ": the record");
			c(p, true);
			h.assertTrue(!a.calledIn() && !b.calledIn() && !EraThreeCall.holdForTests(p, EraThree.CALL_HOLD_TICKS - 1), way + ": the press waits");
			h.assertTrue(EraThreeCall.holdForTests(p, EraThree.CALL_HOLD_TICKS), way + ": a hold opens the list");
			c(p, false);
			h.assertTrue(!a.calledIn() && !b.calledIn(), way + ": and letting go of it calls nothing");
			tapC(p, false);
			h.assertTrue(b.calledIn() && !a.calledIn(), way + ": a tap calls the one parked last");
			a.discard();
			b.discard();
			leave(h, p);
		}
		h.succeed();
	}

	/** Whatever stops a call, there is a line for it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyIsNeverSilent(GameTestHelper h) {
		ServerPlayer p = tony(h);
		tapC(p, false);
		h.assertTrue("none".equals(EraThreeCall.takeLastSaid(p)), "nothing parked, nothing carried");
		tapC(p, true);
		h.assertTrue("none".equals(EraThreeCall.takeLastSaid(p)), "nor with Shift");
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.setIntegrity(0f);
		tapC(p, false);
		h.assertTrue(!s.calledIn() && "wrecked".equals(EraThreeCall.takeLastSaid(p)), "a wrecked suit");
		s.setIntegrity(500f);
		s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL) * 0.01f);
		tapC(p, false);
		h.assertTrue(!s.calledIn() && "low_charge".equals(EraThreeCall.takeLastSaid(p)), "too little charge");
		s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL));
		s.moveTo(s.getX(), s.getY(), s.getZ() + 80);
		tapC(p, true);
		h.assertTrue("no_shift".equals(EraThreeCall.takeLastSaid(p)), "Shift+C with it far off");
		s.discard();
		wear(p, EraThree.SENTINEL);
		IronManSentryEntity opening = IronManSentryEntity.deploy(p);
		tapC(p, false);
		h.assertTrue("not_ready".equals(EraThreeCall.takeLastSaid(p)) && !opening.calledIn(), "still stepping out of it");
		opening.discard();
		leave(h, p);
		h.succeed();
	}

	/** The Silver Centurion's sentry keys (v0.17.7), which the router used to swallow too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theKeyCyclesTheCenturionAndCallsItBack(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_6");
		IronManSentryEntity s = park(h, p);
		h.assertTrue(s.centurion(), "the Silver Centurion");
		int m = s.mode();
		tapC(p, false);
		h.assertTrue(s.mode() != m && !s.calledIn(), "C is its next mode, not a call (that is Era III's)");
		p.moveTo(s.getX(), s.getY(), s.getZ() - 1.5, 0f, 0f);
		tapC(p, true);
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6") && !IronManSuitUpManager.inTransition(p), "Shift+C: back in it");
			leave(h, p);
		});
	}

	/** Micro-Repeaters keep the key, and a carried suit still goes on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKeyStillPutsOnACarriedSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (var t : EraThreeTestKit.TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor("mark_6", t)));
		}
		tapC(p, false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6"), "on at once");
		leave(h, p);
		h.succeed();
	}
}
