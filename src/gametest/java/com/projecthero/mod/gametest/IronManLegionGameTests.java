package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;


import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Era III: the Mk XIV Legion Command -- who joins, the three orders, the brief attack, the party, the swap, the link, the parked commander. */
public class IronManLegionGameTests implements FabricGameTest {
	private static final String SUIT = EraThree.LEGION;

	/** One of {@code p}'s suits standing in Stay at {@code at}; {@code p} ends up where they were. */
	private static IronManSentryEntity post(GameTestHelper h, ServerPlayer p, String suit, Vec3 at) {
		Vec3 was = p.position();
		wear(p, suit);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.REGULAR);
		s.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.teleportTo(was.x, was.y, was.z);
		return s;
	}

	private static void done(GameTestHelper h, ServerPlayer p, IronManSentryEntity... suits) {
		for (IronManSentryEntity s : suits) {
			s.discard();
		}
		leave(h, p);
	}

	private static void look(ServerPlayer p, float yaw, float pitch) {
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
		p.setXRot(pitch);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "legion")
	public void regroupTakesTheNearestThreeOfHisOwn(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_2"), other = suited(h, "mark_2");
		Vec3 o = p.position();
		IronManSentryEntity six = post(h, p, "mark_2", o.add(2, 0, 1)), nine = post(h, p, "mark_9", o.add(-2, 0, 1)),
				eleven = post(h, p, EraThree.SENTINEL, o.add(2, 0, 3)), far = post(h, p, EraThree.WRAITH, o.add(-2, 0, 5)),
				legion = post(h, p, SUIT, o.add(-1, 0, 2)), old = post(h, p, "mark_v", o.add(1, 0, 1)), theirs = post(h, other, "mark_6", o.add(1, 0, 2));
		wear(p, SUIT);
		look(p, 0f, -80f);
		h.runAfterDelay(5, () -> {
			h.assertTrue(EraThreeCommon.cKeyForTests(p, 2), "ordered");
			h.assertTrue(six.command() != null && nine.command() != null && eleven.command() != null, "the nearest three");
			h.assertTrue(far.command() == null && legion.command() == null && old.command() == null && theirs.command() == null,
					"not the fourth, a second Legion, a Mk V or another player's suit");
			float e = IronManEnergy.energy(p, SUIT);
			p.tickCount = 20;
			EraThreeLegion.tickForTests(p);
			h.assertTrue(near(e - IronManEnergy.energy(p, SUIT), 6), "2 energy a suit: " + (e - IronManEnergy.energy(p, SUIT)));
			h.assertTrue(EraThreeCommon.lit(com.projecthero.mod.ironman.TonyStark.state(p), SUIT, 6) == 3L, "x3 on the C key");
			com.projecthero.mod.ironman.TonyStark.state(p).abilityReadyAt.clear();
			h.assertTrue(EraThreeCommon.cKeyForTests(p, 2) && six.command() == null && nine.command() == null && eleven.command() == null, "again: stand down");
			done(h, p, six, nine, eleven, far, legion, old, theirs);
			leave(h, other);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "legion")
	public void sentToHoldThenOnGuardThere(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_2");
		Vec3 o = p.position(), home = o.add(2, 0, 0);
		IronManSentryEntity s = post(h, p, "mark_2", home);
		Vec3[] there = { null };
		wear(p, SUIT);
		look(p, 0f, 20f); // the ground about 4.5 blocks ahead
		h.runAfterDelay(5, () -> h.assertTrue(EraThreeCommon.cKeyForTests(p, 2) && s.command() != null && s.command().kind() == EraThreeLegion.Kind.HOLD, "sent"));
		h.runAfterDelay(80, () -> {
			h.assertTrue(s.position().distanceTo(s.command().at()) < 1.3 && s.position().distanceTo(home) > 2.5, "there: " + s.position().subtract(o));
			there[0] = s.position();
			s.setCommand(null);
			h.assertTrue(!s.returning(), "not back to its old spot");
		});
		h.runAfterDelay(170, () -> {
			h.assertTrue(s.duty() == null && !s.isNoGravity() && s.position().distanceTo(there[0]) < 2.5, "on guard there: " + s.position().subtract(there[0]) + ", " + s.duty());
			done(h, p, s);
			h.succeed();
		});
	}

	/** A villager in the crosshair: the suits go for the enemy behind it, and with no enemy there they only move up. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "legion")
	public void neverSentAtAVillager(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Vec3 o = p.position();
		IronManSentryEntity s = post(h, p, EraThree.WRAITH, o.add(-2, 0, 0));
		wear(p, SUIT);
		Mob v = net.minecraft.world.entity.EntityType.VILLAGER.create(h.getLevel());
		v.moveTo(o.x, o.y, o.z + 2.5);
		v.setNoAi(true);
		h.getLevel().addFreshEntity(v);
		Mob m = mob(h, o.add(0.5, 0, 4.5));
		look(p, 0f, 5f);
		h.runAfterDelay(5, () -> {
			h.assertTrue(EraThreeCommon.cKeyForTests(p, 2) && s.command() != null && m.getUUID().equals(s.command().target()), "the enemy behind it: " + s.command());
			m.discard();
			com.projecthero.mod.ironman.TonyStark.state(p).abilityReadyAt.clear();
			EraThreeCommon.cKeyForTests(p, 2);
			h.assertTrue(s.command() == null || s.command().kind() != EraThreeLegion.Kind.ATTACK, "nobody to attack: " + s.command());
			h.assertTrue(v.getHealth() == v.getMaxHealth(), "unhurt");
			v.discard();
			done(h, p, s);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120, batch = "legion")
	public void blowSendsTheSuitsInWithTheLink(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Vec3 o = p.position();
		IronManSentryEntity s = post(h, p, EraThree.WRAITH, o.add(-2, 0, 0)); // a Wraith in Stay never shoots first
		wear(p, SUIT);
		Mob m = mob(h, o.add(0, 0, 4));
		look(p, 0f, 0f);
		h.runAfterDelay(5, () -> {
			tap(p, AbilitySlot.SLOT_2, false);
			h.assertTrue(near(lost(m), 28) && s.command() != null && s.command().kind() == EraThreeLegion.Kind.ATTACK, "28 and an order: " + lost(m));
		});
		h.runAfterDelay(20, () -> h.assertTrue(near(lost(m), 28 + 15 * 1.25), "its shot does 25% more: " + lost(m)));
		h.runAfterDelay(60, () -> {
			m.discard();
			h.runAfterDelay(3, () -> {
				h.assertTrue(s.command() == null, "target gone: back to its own mode");
				done(h, p, s);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "legion")
	public void housePartyAddsEachSuit(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Vec3 o = p.position();
		IronManSentryEntity a = post(h, p, EraThree.WRAITH, o.add(-2, 0, 0)), b = post(h, p, EraThree.WRAITH, o.add(2, 0, 0));
		wear(p, SUIT);
		Mob m = mob(h, o.add(0, 0, 5));
		look(p, 0f, 0f);
		h.runAfterDelay(5, () -> tap(p, AbilitySlot.SLOT_2, true));
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), 60), "30 + 15 + 15: " + lost(m));
			h.assertTrue(p.getHealth() == p.getMaxHealth() && a.command() == null, "he is unhurt, and it is one volley, not an order");
			done(h, p, a, b);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "legion")
	public void dashHitsOnceAndPlacesAreTraded(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_2");
		Vec3 o = p.position(), at = o.add(2, 0, 4);
		IronManSentryEntity s = post(h, p, "mark_2", at);
		wear(p, SUIT);
		h.runAfterDelay(5, () -> {
			tap(p, AbilitySlot.SLOT_3, true);
			h.assertTrue(p.position().distanceTo(at) < 0.6 && s.position().distanceTo(o) < 0.6, "swapped");
			s.discard();
			p.teleportTo(o.x, o.y, o.z);
			Mob m = mob(h, o.add(0, 0, 3));
			look(p, 0f, 0f);
			tap(p, AbilitySlot.SLOT_3, false);
			h.runAfterDelay(10, () -> {
				h.assertTrue(near(lost(m), 20), "20 once: " + lost(m));
				done(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160, batch = "legion")
	public void parkedItLeadsTheOthersAndTheyGoHome(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Vec3 o = p.position();
		IronManSentryEntity w = post(h, p, EraThree.WRAITH, o.add(-2, 0, 0)), legion = post(h, p, SUIT, o.add(2, 0, 0));
		Mob m = mob(h, o.add(0, 0, 5));
		h.runAfterDelay(60, () -> {
			h.assertTrue(w.command() != null && w.command().by().equals(legion.getUUID()) && w.shotsFired() > 0, "the Wraith fights on its word");
			m.discard();
		});
		h.runAfterDelay(120, () -> {
			h.assertTrue(w.command() == null && !w.returning() && w.duty() == null && w.position().distanceTo(o) < 7, "and stands guard there: " + w.position().subtract(o));
			done(h, p, w, legion);
			h.succeed();
		});
	}
}
