package com.projecthero.mod.gametest;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import com.mojang.serialization.JsonOps;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternMask;
import com.projecthero.mod.greenlantern.GreenLanternShade;
import com.projecthero.mod.greenlantern.GreenLanternSuit;
import com.projecthero.mod.greenlantern.GreenLanternSuitArmor;
import com.projecthero.mod.greenlantern.GreenLanternSuitClock;
import com.projecthero.mod.greenlantern.GreenLanternSuitStyle;
import com.projecthero.mod.greenlantern.construct.ConstructType;
import com.projecthero.mod.greenlantern.construct.GreenLanternConstructs;
import com.projecthero.mod.greenlantern.data.GreenLanternState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11: the Customize tab's look (suit, mask and greens as separate, saved choices), the ring-first suit-up clock, and the guard
 * that no attack construct can be added without a cooldown.
 */
public class GreenLanternLookV01811GameTests implements FabricGameTest {
	@SuppressWarnings("removal")
	private static ServerPlayer lantern(GameTestHelper helper, boolean suited) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		GreenLantern.bond(p);
		GreenLanternState s = GreenLantern.state(p).copy();
		s.suited = suited;
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE * 0.5f;
		GreenLantern.save(p, s);
		if (suited) {
			GreenLanternSuitArmor.equip(p);
		}
		return p;
	}

	private static GreenLanternState reload(GreenLanternState s) {
		return GreenLanternState.CODEC.parse(JsonOps.INSTANCE, GreenLanternState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow();
	}

	// ---------------------------------------------------------------- the guard

	/** Constructs that hurt nobody (or, the cage, that the user asked to have none). Everything else must have a cooldown. */
	private static final Set<ConstructType> NO_ATTACK = EnumSet.of(ConstructType.CONTAINMENT_CAGE, ConstructType.PLATFORM, ConstructType.BRIDGE,
			ConstructType.STAIR_RAMP, ConstructType.MINING_DRILL, ConstructType.LANTERN_LIGHT, ConstructType.ATMOSPHERE_BUBBLE,
			ConstructType.CARRY_PLATFORM, ConstructType.HARD_LIGHT_TOOLS, ConstructType.LAUNCH_PAD, ConstructType.MIRROR_SHIELD,
			ConstructType.GRAPPLING_CLAW, ConstructType.HARD_LIGHT_CHEST, ConstructType.SCAFFOLD_TOWER, ConstructType.TUNNELLER,
			// their weapons have their own: every mech move, the drone's timed zap
			ConstructType.HARD_LIGHT_MECH, ConstructType.HARD_LIGHT_DRONE);

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyConstructThatHurtsHasACooldown(GameTestHelper helper) {
		for (ConstructType t : ConstructType.values()) {
			helper.assertTrue(NO_ATTACK.contains(t) || GreenLanternConstructs.fullCooldown(t) > 0,
					t + " has no cooldown: give it one, or list it here if it can't hurt anyone");
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- the look

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyChoiceIsSavedByItself(GameTestHelper helper) {
		ServerPlayer p = lantern(helper, false);
		GreenLanternLook l = GreenLantern.state(p).look();
		GreenLanternLook[] steps = { l = l.withSuit(GreenLanternSuitStyle.STEWART.ordinal()), l = l.withMask(GreenLanternMask.values().length - 1, true),
				l = l.withMaskHeight(1), l = l.withShade(3), l = l.withMaskShade(5) };
		for (GreenLanternLook step : steps) {
			helper.assertTrue(GreenLanternSuit.applyLook(p, step), "changes: " + step);
			helper.assertTrue(GreenLantern.state(p).look().equals(step), "kept exactly: " + GreenLantern.state(p).look());
			helper.assertTrue(reload(GreenLantern.state(p)).look().equals(step), "and after a reload: " + step);
			helper.assertFalse(GreenLanternSuit.applyLook(p, step), "the same again changes nothing");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aMaskTurnedOffIsRemembered(GameTestHelper helper) {
		ServerPlayer p = lantern(helper, false);
		GreenLanternLook on = GreenLanternLook.own(GreenLanternSuitStyle.CLASSIC.ordinal()).withMask(2, true);
		GreenLanternSuit.applyLook(p, on);
		GreenLanternSuit.applyLook(p, on.withMask(on.mask(), false));
		GreenLanternLook off = reload(GreenLantern.state(p)).look();
		helper.assertTrue(!off.maskOn() && off.mask() == 2, "off, but still that mask: " + off);
		GreenLanternSuit.selectStyle(p, GreenLanternSuitStyle.CORPS.ordinal());
		GreenLanternLook other = GreenLantern.state(p).look();
		helper.assertTrue(other.suit() == GreenLanternSuitStyle.CORPS.ordinal() && !other.maskOn() && other.mask() == 2,
				"another suit leaves the mask as it is: " + other);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOlderSaveLooksJustAsItDid(GameTestHelper helper) {
		for (GreenLanternSuitStyle style : GreenLanternSuitStyle.values()) {
			GreenLanternState s = new GreenLanternState();
			s.suitStyle = style.ordinal();
			var json = GreenLanternState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow().getAsJsonObject();
			helper.assertFalse(json.has("look"), "nothing extra is saved for a suit nobody customised");
			GreenLanternLook l = GreenLanternState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().look();
			helper.assertTrue(l.isOwn() && l.suit() == style.ordinal(), style + " is drawn from its own file");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void badNumbersBecomeRealChoices(GameTestHelper helper) {
		ServerPlayer p = lantern(helper, false);
		for (int bad : new int[] { -1, -999, 99, Integer.MAX_VALUE, Integer.MIN_VALUE }) {
			GreenLanternSuit.applyLook(p, new GreenLanternLook(bad, bad, true, bad, bad, bad));
			GreenLanternLook l = GreenLantern.state(p).look();
			helper.assertTrue(l.equals(l.sane()) && l.suit() >= 0 && l.suit() < GreenLanternSuitStyle.values().length && l.mask() >= 0
					&& l.mask() < GreenLanternMask.values().length && Math.abs(l.maskHeight()) <= 1 && l.shade() >= 0
					&& l.shade() < GreenLanternShade.values().length, bad + " became " + l);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyCombinationIsItsOwnPicture(GameTestHelper helper) {
		Set<Integer> keys = new HashSet<>();
		int n = 0;
		for (int suit = 0; suit < GreenLanternSuitStyle.values().length; suit++) {
			for (int shade = 0; shade < GreenLanternShade.values().length; shade++) {
				keys.add(new GreenLanternLook(suit, 0, false, 0, shade, GreenLanternLook.SAME_AS_SUIT).drawKey());
				n++;
				for (int mask = 0; mask < GreenLanternMask.values().length; mask++) {
					for (int up = -1; up <= 1; up++) {
						keys.add(new GreenLanternLook(suit, mask, true, up, shade, GreenLanternLook.SAME_AS_SUIT).drawKey());
						n++;
					}
				}
			}
		}
		helper.assertTrue(keys.size() == n, n + " looks, " + keys.size() + " keys");
		GreenLanternLook a = GreenLanternLook.own(1).withMask(0, false), b = a.withMask(3, false);
		helper.assertTrue(a.drawKey() == b.drawKey(), "a mask that is off changes nothing that is drawn");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void applyReformsASuitThatIsOnAndOnlyThen(GameTestHelper helper) {
		ServerPlayer p = lantern(helper, false);
		GreenLanternSuit.applyLook(p, GreenLanternLook.own(1).withShade(2));
		helper.assertTrue(GreenLantern.state(p).suitAnimDir == GreenLanternState.SUIT_IDLE, "not wearing it: nothing plays");
		ServerPlayer q = lantern(helper, true);
		float charge = GreenLantern.state(q).ringCharge;
		GreenLanternLook before = GreenLantern.state(q).look();
		GreenLanternSuit.applyLook(q, before.withShade(4));
		GreenLanternState s = GreenLantern.state(q);
		helper.assertTrue(s.suitAnimDir == GreenLanternState.SUIT_SUITING_UP && s.suited && before.equals(s.lookBefore), "it pours over the old look");
		helper.assertTrue(s.ringCharge == charge, "for free");
		GreenLanternState done = s.copy();
		done.suitAnimStartTick = q.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(q, done);
		GreenLanternSuit.tick(q);
		s = GreenLantern.state(q);
		helper.assertTrue(s.suited && s.suitAnimDir == GreenLanternState.SUIT_IDLE && s.lookBefore == null && s.look().shade() == 4, "and settles");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the suit-up

	@GameTest(template = EMPTY_STRUCTURE)
	public void theRingGlowsBeforeTheSuitForms(GameTestHelper helper) {
		helper.assertTrue(GreenLanternSuitClock.ring(GreenLanternSuitClock.GLOW) < 0.1f, "dark while the fist comes up");
		float last = 0f;
		for (int t = GreenLanternSuitClock.GLOW; t < GreenLanternSuitClock.CHARGE; t++) {
			float g = GreenLanternSuitClock.ring(t);
			helper.assertTrue(g >= last, "brighter every tick, " + t);
			last = g;
		}
		helper.assertTrue(last > 0.8f, "bright before anything pours, " + last);
		helper.assertTrue(GreenLanternSuitClock.CHARGE < GreenLanternSuitClock.BODY_DONE && GreenLanternSuitClock.MASK < GreenLanternSuitClock.EYES
				&& GreenLanternSuitClock.EYES < GreenLanternSuitClock.PULSE && GreenLanternSuitClock.PULSE_END < GreenLanternSuitClock.LENGTH,
				"ring, body, mask, eyes, pulse, arm down");
		helper.assertTrue(GreenLanternSuitClock.ring(GreenLanternSuitClock.LENGTH) == 0f, "and the ring is quiet again");
		helper.succeed();
	}
}
