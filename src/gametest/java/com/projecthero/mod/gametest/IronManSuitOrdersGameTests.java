package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SuitEmergency;
import com.projecthero.mod.ironman.entity.SuitSwap;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.ironman.ui.IronManSuitCompare;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;
import com.projecthero.mod.network.SuitOrderPayload;
import com.projecthero.mod.network.SuitStatusPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user), round two of the suit calls: changing suits, the rescue, and what the menu knows and orders. */
public class IronManSuitOrdersGameTests implements FabricGameTest {
	private static List<IronManSentryEntity> theirs(ServerPlayer p) {
		return List.copyOf(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> !s.isRemoved() && s.isOwner(p)));
	}

	private static int pieces(ServerPlayer p) {
		int n = theirs(p).stream().mapToInt(IronManSentryEntity::pieceCount).sum();
		for (var slot : IronManSentryEntity.SLOTS) {
			n += p.getItemBySlot(slot).isEmpty() ? 0 : 1;
		}
		return n;
	}

	private static void end(GameTestHelper h, ServerPlayer p) {
		theirs(p).forEach(IronManSentryEntity::discard);
		leave(h, p);
	}

	private static void change(GameTestHelper h, boolean flying) {
		ServerPlayer p = suited(h, "mark_vii");
		IronManSentryEntity s = park(h, p);
		s.moveTo(s.getX(), s.getY(), h.absoluteVec(new Vec3(3.5, 2, 6.5)).z, 0f, 0f);
		wear(p, EraThree.SENTINEL);
		if (flying) {
			p.moveTo(p.getX(), p.getY() + 1.5, p.getZ() + 2, 0f, 0f);
			p.setOnGround(false);
			IronManFlight.setFlying(p, true);
		}
		double gravity = p.getAttributeValue(Attributes.GRAVITY);
		h.assertTrue(EraThreeCall.swaps(p).equals(List.of("mark_vii")), "the parked one can come: " + EraThreeCall.swaps(p));
		EraThreeCall.swap(p, "mark_vii");
		h.assertTrue(s.calledIn() && s.swapping(), "on its way");
		boolean[] hung = { false };
		h.onEachTick(() -> {
			if (p.isRemoved()) {
				return;
			}
			h.assertTrue(pieces(p) == 8, "two suits, eight pieces: " + pieces(p));
			if (SuitSwap.holding(p)) {
				hung[0] = true;
				h.assertTrue(p.getAttributeValue(Attributes.GRAVITY) == 0 && IronManSentryEntity.steppingIn(p), "held where they are, and nothing hurts them");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_vii"), "changed");
			h.assertTrue(hung[0] && !SuitSwap.holding(p) && p.getAttributeValue(Attributes.GRAVITY) == gravity, "and let go again");
			h.assertTrue(theirs(p).size() == 1 && theirs(p).get(0).suitId().equals(EraThree.SENTINEL) && theirs(p).get(0).pieceCount() == 4, "the old one is a sentry");
			h.assertTrue(theirs(p).get(0).phase() == IronManSentryEntity.PHASE_IDLE, "which waits here, with no platform to go to");
			h.assertTrue(IronManFlight.isFlying(p) == flying, "flying as before");
			end(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void changingSuitsOnTheGround(GameTestHelper h) {
		change(h, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void changingSuitsInTheAir(GameTestHelper h) {
		change(h, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void nearlyDeadASuitComesInBetweenAndClosesRoundThem(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.moveTo(s.getX(), s.getY(), h.absoluteVec(new Vec3(3.5, 2, 6.5)).z, 0f, 0f);
		Mob foe = EraThreeTestKit.mob(h, h.absoluteVec(new Vec3(5.5, 2, 1.5)));
		p.setHealth(SuitEmergency.HEALTH);
		SuitEmergency.tickPlayer(p);
		h.assertFalse(s.calledIn(), "three hearts: not yet");
		p.setLastHurtByMob(foe);
		p.setHealth(SuitEmergency.HEALTH - 1f);
		SuitEmergency.tickPlayer(p);
		h.assertTrue(s.calledIn(), "less: it comes by itself");
		h.assertTrue(SuitOrders.of(p).emergencyAt() > h.getLevel().getGameTime() + SuitEmergency.COOLDOWN_TICKS - 5, "not again for three minutes");
		int[] between = { 0 };
		boolean[] on = { false };
		h.onEachTick(() -> {
			between[0] = Math.max(between[0], s.shieldedFor());
			if (!on[0] && !p.isRemoved() && IronManArmor.wearingFullSuit(p, EraThree.SENTINEL)) {
				on[0] = true;
				h.assertTrue(p.getArmorValue() >= 15, "it counts from the first tick on, not from their next one: " + p.getArmorValue());
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL), "it is on");
			h.assertTrue(between[0] > 0, "it stood between them first");
			h.assertFalse(IronManSentryEntity.steppingIn(p), "and nothing is left on them");
			foe.discard();
			end(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theRescueCanBeSwitchedOffPerSuitAndWaits(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		p.setHealth(2f);
		SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.EMERGENCY, EraThree.SENTINEL, 0, ""));
		h.assertFalse(SuitOrders.of(p).emergency(EraThree.SENTINEL), "switched off");
		h.assertTrue(SuitOrders.of(p).emergency("mark_vii"), "for that one only");
		SuitEmergency.tickPlayer(p);
		h.assertFalse(s.calledIn(), "it stays");
		SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.EMERGENCY, EraThree.SENTINEL, 1, ""));
		SuitOrders.change(p, o -> o.emergencyAt(h.getLevel().getGameTime() + 100));
		SuitEmergency.tickPlayer(p);
		h.assertFalse(s.calledIn(), "nor so soon after the last time");
		SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.EMERGENCY, "no_such_suit", 0, ""));
		h.assertTrue(SuitOrders.of(p).noEmergency().isEmpty(), "a suit there isn't is not written down");
		end(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMenuKnowsWhatEverySuitDoes(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		IronManSentryEntity s = park(h, p);
		wear(p, EraThree.SENTINEL);
		s.hold(List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 16)));
		List<SuitStatusPayload.Row> rows = SuitStatus.rows(p);
		h.assertTrue(rows.size() == 2, "two suits: " + rows);
		for (SuitStatusPayload.Row r : rows) {
			boolean worn = r.suitId().equals(EraThree.SENTINEL);
			h.assertTrue(r.state() == (worn ? SuitStatus.State.WORN : SuitStatus.State.PARKED).ordinal(), r.toString());
			h.assertTrue(r.charge() > 90 && r.integrity() == 100 && r.where().isEmpty(), r.toString());
			h.assertTrue(r.cargo().size() == (worn ? 0 : 1) && (worn || r.cargo().get(0).count() == 16), "what it carries: " + r);
		}
		s.setIntegrity(0f);
		h.assertTrue(SuitStatus.state(s) == SuitStatus.State.BROKEN, "broken shows first");
		end(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thePanelFitsTheSmallestScreen(GameTestHelper h) {
		Rect panel = IronManSuitCompare.panel(320, 240), under = IronManSuitCompare.underTabs(panel);
		h.assertTrue(panel.x() >= 0 && panel.right() <= 320 && under.bottom() == panel.bottom(), "inside: " + panel);
		h.assertTrue(IronManSuitCompare.tab(panel, 2, 3).right() == panel.right(), "three tabs across");
		h.assertTrue(under.h() >= 4 * 10 + 6 * (IronManSuitCompare.ORDER_H + 2), "four lines and six orders fit: " + under);
		Rect card = IronManSuitCompare.card(0, 320, 0), corner = IronManSuitCompare.chooser(card);
		h.assertTrue(corner.right() < card.right() && corner.y() > card.y(), "the corner is in the card");
		h.succeed();
	}
}
