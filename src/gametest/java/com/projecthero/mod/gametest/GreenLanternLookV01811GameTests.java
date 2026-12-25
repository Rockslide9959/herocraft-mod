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
import com.projecthero.mod.greenlantern.item.GreenLanternSuitArmor;
import com.projecthero.mod.greenlantern.GreenLanternSuitClock;
import com.projecthero.mod.greenlantern.GreenLanternSuitPath;
import com.projecthero.mod.greenlantern.GreenLanternSuitPath.Part;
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
	public void everyMaskStartsWithItsEyesOnTheEyes(GameTestHelper helper) {
		GreenLanternLook moved = GreenLanternLook.own(GreenLanternSuitStyle.CLASSIC.ordinal()).withMaskHeight(-1);
		helper.assertTrue(moved.withMask(moved.mask(), false).withMask(moved.mask(), true).maskHeight() == -1, "the same mask keeps its height");
		for (GreenLanternMask m : GreenLanternMask.values()) {
			if (m.ordinal() != moved.mask()) {
				helper.assertTrue(moved.withMask(m.ordinal(), true).maskHeight() == 0, m + " starts at its own height");
			}
			String file = "/assets/projecthero/textures/entity/green_lantern/suits/" + m.id() + ".png";
			try (java.io.InputStream in = GreenLanternLook.class.getResourceAsStream(file)) {
				java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(in);
				for (int x : new int[] { 1, 2, 5, 6 }) { // a skin's eyes: the fifth row of the face
					int argb = img.getRGB(8 + x, 12);
					float[] c = GreenLanternShade.hsl(argb);
					helper.assertTrue((argb >>> 24) < 20 || !GreenLanternShade.isGreen(c[0], c[1], c[2]),
							m + " covers the eye at " + x);
				}
			} catch (java.io.IOException e) {
				helper.fail(m + ": " + e);
			}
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
	public void theRingGlowsBeforeTheSuitSpreads(GameTestHelper helper) {
		helper.assertTrue(GreenLanternSuitClock.ring(GreenLanternSuitClock.GLOW) == 0f, "dark while the arm comes up");
		float last = 0f;
		for (int t = GreenLanternSuitClock.GLOW; t < GreenLanternSuitClock.START; t++) {
			float g = GreenLanternSuitClock.ring(t);
			helper.assertTrue(g >= last && GreenLanternSuitClock.front(t) < 0f, "brighter every tick with no suit yet, " + t);
			last = g;
		}
		helper.assertTrue(last > 0.9f, "bright before anything spreads, " + last);
		helper.assertTrue(GreenLanternSuitClock.front(GreenLanternSuitClock.LENGTH) >= GreenLanternSuitPath.LONGEST + GreenLanternSuitClock.SETTLE,
				"every pixel has settled by the end");
		helper.assertTrue(GreenLanternSuitClock.ring(GreenLanternSuitClock.LENGTH) == 0f && GreenLanternSuitClock.raise(GreenLanternSuitClock.LENGTH) == 0f,
				"the ring is quiet and the arm is down again");
		helper.succeed();
	}

	/** The parts as boxes: the lowest corner and the size, in the units of {@link GreenLanternSuitPath}. */
	private static float[] box(Part part) {
		return switch (part) {
			case RIGHT_ARM -> new float[] { -8, 12, -2, 4, 12, 4 };
			case BODY -> new float[] { -4, 12, -2, 8, 12, 4 };
			case LEFT_ARM -> new float[] { 4, 12, -2, 4, 12, 4 };
			case RIGHT_LEG -> new float[] { -4, 0, -2, 4, 12, 4 };
			case LEFT_LEG -> new float[] { 0, 0, -2, 4, 12, 4 };
			case HEAD -> new float[] { -4, 24, -4, 8, 8, 8 };
		};
	}

	/** The front must cross every joint without a break: the pixel on one side and its neighbour on the other are about as far away. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitCrossesEveryJointInOneGo(GameTestHelper helper) {
		for (float s = 0.5f; s < 4f; s++) {
			float z = s - 2f;
			for (float y = 20.5f; y < 24f; y++) {
				joint(helper, "right shoulder", Part.RIGHT_ARM, -4.5f, y, z, Part.BODY, -3.5f, y, z);
				joint(helper, "left shoulder", Part.BODY, 3.5f, y, z, Part.LEFT_ARM, 4.5f, y, z);
			}
			for (float x = 0.5f; x < 4f; x++) {
				joint(helper, "right hip", Part.BODY, -x, 12.5f, z, Part.RIGHT_LEG, -x, 11.5f, z);
				joint(helper, "left hip", Part.BODY, x, 12.5f, z, Part.LEFT_LEG, x, 11.5f, z);
				joint(helper, "neck", Part.BODY, -x, 23.5f, z, Part.HEAD, -x, 24.5f, z);
				joint(helper, "neck", Part.BODY, x, 23.5f, z, Part.HEAD, x, 24.5f, z);
			}
		}
		helper.succeed();
	}

	private static void joint(GameTestHelper helper, String name, Part a, float ax, float ay, float az, Part b, float bx, float by, float bz) {
		float da = GreenLanternSuitPath.distance(a, ax, ay, az), db = GreenLanternSuitPath.distance(b, bx, by, bz);
		helper.assertTrue(Math.abs(da - db) <= 2f, name + " at y " + ay + " z " + az + ": " + da + " px on one side, " + db + " on the other");
	}

	/** Nowhere but the ring hand may the suit appear out of nothing: every other pixel has a neighbour (maybe across a joint) nearer the ring. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitStartsOnlyAtTheRing(GameTestHelper helper) {
		for (Part part : Part.values()) {
			float[] b = box(part);
			for (float x = b[0] + 0.5f; x < b[0] + b[3]; x++) {
				for (float y = b[1] + 0.5f; y < b[1] + b[4]; y++) {
					for (float z = b[2] + 0.5f; z < b[2] + b[5]; z++) {
						float d = GreenLanternSuitPath.distance(part, x, y, z);
						helper.assertTrue(d <= GreenLanternSuitPath.LONGEST, part + " is " + d + " px away");
						if (part == Part.RIGHT_ARM && d < 2f) {
							continue; // the ring hand
						}
						helper.assertTrue(nearer(x, y, z, d), "the suit would start by itself on " + part + " at " + x + " " + y + " " + z);
					}
				}
			}
		}
		helper.succeed();
	}

	private static boolean nearer(float x, float y, float z, float d) {
		for (int i = 0; i < 27; i++) {
			float nx = x + i % 3 - 1, ny = y + i / 3 % 3 - 1, nz = z + i / 9 - 1;
			for (Part part : Part.values()) {
				float[] b = box(part);
				if (nx > b[0] && nx < b[0] + b[3] && ny > b[1] && ny < b[1] + b[4] && nz > b[2] && nz < b[2] + b[5]
						&& GreenLanternSuitPath.distance(part, nx, ny, nz) < d - 0.01f) {
					return true;
				}
			}
		}
		return false;
	}
}
