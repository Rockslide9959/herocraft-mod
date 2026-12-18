package com.projecthero.mod.client.gambit;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.wolverine.WolverineClawPose;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.data.GambitState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Gambit's moves on the player model (every viewer) and the first-person arms, as key-framed clips in ticks; the hits land on
 * the server at the same ticks ({@link GambitConfig}). Directions are in model space: -x his right, +y down, -z ahead. He is drawn
 * right-handed. The staff runs along the right arm's local Z ({@code rAxis} is where its striking end points); in a staff clip the left
 * hand finds the staff by itself. A plain {@code axis} on a card clip is which way the back of the hand turns.
 */
public final class GambitPose {
	private static final int SMOOTH = 0, SNAP = 1;
	/** Where the left hand holds the staff, model pixels behind the right hand. */
	private static final float LEFT_GRIP = -7.0f;
	private static final float NO = Float.NaN;

	private record Key(float t, int ease, float yaw, float pitch, Vector3f rDir, Vector3f rAxis, Vector3f lDir, float rLeg, float lLeg, float head) {
	}

	/** {@code aim}: the arms tip with where he looks. {@code staff}: the left hand goes to the staff where {@code lDir} is null. */
	private record Clip(float length, float in, boolean aim, Key... keys) {
	}

	/** A first-person key: per arm x, y, z (view units) and x, y, z turns in degrees about the hand, right-arm convention. Null: lowered out of view. */
	private record FKey(float t, int ease, float[] right, float[] left) {
	}

	private record FClip(float length, FKey... keys) {
	}

	private GambitPose() {
	}

	private static Vector3f v(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z);
	}

	private static Key k(float t, int ease, double yaw, double pitch, Vector3f rDir, Vector3f rAxis, Vector3f lDir, double rLeg, double lLeg, double head) {
		return new Key(t, ease, (float) yaw, (float) pitch, rDir, rAxis, lDir, (float) rLeg, (float) lLeg, (float) head);
	}

	// ================================================================ third-person clips

	private static final Vector3f BACK = v(0, 0, 1);

	/** A backhand flick from the left shoulder; the card leaves at 3. */
	private static final Clip THROW = new Clip(10, 1.0f, true,
			k(0, SMOOTH, -0.25, 0.0, v(0.55, 0.1, -0.75), v(0.4, -0.9, 0), v(0.3, 0.95, -0.15), 0, 0, NO),
			k(1.4f, SMOOTH, -0.5, 0.02, v(0.85, -0.15, -0.5), v(0.4, -0.9, 0), v(0.2, 0.9, 0.3), 0.25, -0.25, NO),
			k(3, SNAP, 0.3, 0.1, v(-0.15, -0.05, -1), v(-0.3, -0.95, 0), v(0.35, 0.8, 0.5), -0.3, 0.3, NO),
			k(6, SMOOTH, 0.45, 0.08, v(-0.75, 0.1, -0.65), v(-0.5, -0.85, 0), v(0.35, 0.85, 0.4), -0.25, 0.25, NO));

	/** R held: the fan opens in front of his face. */
	private static final Clip HOLD = new Clip(100000, 3.0f, true,
			k(0, SMOOTH, -0.3, 0.06, v(0.5, -0.12, -0.8), v(-0.2, -1, 0), v(0.25, 0.9, 0.35), 0.2, -0.2, NO));

	/** The fan leaves in one wide sweep at 3. */
	private static final Clip FAN = new Clip(13, 0.6f, true,
			k(0, SMOOTH, -0.55, 0.02, v(0.8, -0.15, -0.55), v(-0.2, -1, 0), v(0.25, 0.9, 0.35), 0.35, -0.3, NO),
			k(3, SNAP, 0.35, 0.16, v(-0.3, 0.0, -1), v(-0.4, -0.9, 0), v(0.75, 0.45, 0.4), -0.45, 0.45, NO),
			k(7, SMOOTH, 0.7, 0.14, v(-0.95, 0.05, -0.3), v(-0.6, -0.8, 0), v(0.8, 0.5, 0.35), -0.4, 0.4, NO));

	/** Right to left across the ribs; hits at 4. */
	private static final Clip STAFF_1 = new Clip(12, 0.8f, false,
			k(0, SMOOTH, 0.3, 0, v(-0.5, 0.5, -0.3), v(-0.7, -0.5, -0.3), null, 0, 0, NO),
			k(2, SMOOTH, 0.85, 0.02, v(-0.75, 0.15, 0.1), v(-0.75, -0.35, 0.55), null, 0.35, -0.3, NO),
			k(4, SNAP, -0.1, 0.12, v(0.05, 0.4, -0.95), v(0.1, -0.05, -1), null, -0.4, 0.4, NO),
			k(6.5f, SMOOTH, -0.8, 0.12, v(0.65, 0.45, -0.65), v(0.95, 0.1, -0.25), null, -0.35, 0.35, NO));

	/** Back the other way, high to low; hits at 4. */
	private static final Clip STAFF_2 = new Clip(12, 0.8f, false,
			k(0, SMOOTH, -0.7, 0.1, v(0.65, 0.35, -0.65), v(0.95, 0.0, -0.25), null, -0.3, 0.3, NO),
			k(2, SMOOTH, -0.9, 0.0, v(0.75, -0.25, -0.5), v(0.8, -0.55, 0.3), null, -0.2, 0.2, NO),
			k(4, SNAP, 0.15, 0.16, v(0.0, 0.35, -0.95), v(-0.1, 0.1, -1), null, 0.4, -0.4, NO),
			k(6.5f, SMOOTH, 0.85, 0.14, v(-0.65, 0.5, -0.5), v(-0.9, 0.3, -0.2), null, 0.35, -0.35, NO));

	/** Overhead, down into the ground; the blast at 7. */
	private static final Clip STAFF_3 = new Clip(20, 1.0f, false,
			k(0, SMOOTH, 0.6, 0.1, v(-0.5, 0.4, -0.5), v(-0.8, 0.1, -0.2), null, 0.2, -0.2, NO),
			k(4, SMOOTH, 0.15, -0.28, v(0.05, -0.95, -0.1), v(0.0, -0.55, 0.85), null, 0.5, -0.35, -0.3),
			k(5.2f, SMOOTH, 0.1, -0.2, v(0.05, -0.95, -0.25), v(0.0, -0.8, 0.5), null, 0.45, -0.35, -0.2),
			k(7, SNAP, 0.0, 0.55, v(0.1, 0.7, -0.75), v(0, 0.42, -0.95), null, -0.75, 0.55, 0.25),
			k(12, SMOOTH, 0.0, 0.5, v(0.1, 0.72, -0.72), v(0, 0.42, -0.95), null, -0.7, 0.5, 0.2));

	/** 52 Pickup: the deck springs from hand to hand, then he flings it open at 8. */
	private static final Clip PICKUP = new Clip(28, 1.5f, true,
			k(0, SMOOTH, 0, 0.08, v(0.3, 0.55, -0.75), v(1, 0, 0), v(-0.3, 0.55, -0.75), 0, 0, 0.35),
			k(3.5f, SMOOTH, 0, 0.0, v(-0.15, 0.1, -0.95), v(1, 0, 0), v(-0.25, 0.75, -0.6), 0, 0, 0.2),
			k(6.5f, SMOOTH, -0.2, 0.18, v(0.55, 0.6, -0.5), v(1, 0, 0), v(-0.5, 0.65, -0.5), 0.3, -0.3, 0.2),
			k(9, SNAP, 0, -0.1, v(-0.55, -0.15, -0.85), v(0, -1, 0), v(0.55, -0.15, -0.85), -0.35, 0.35, NO),
			k(21, SMOOTH, 0, -0.06, v(-0.7, -0.1, -0.75), v(0, -1, 0), v(0.7, -0.1, -0.75), -0.35, 0.35, NO));

	/** Plants the staff (0-3), goes over it in a flip ({@link #flip}), lands with it out to the side. */
	private static final Clip VAULT = new Clip(22, 0.8f, false,
			k(0, SMOOTH, 0, 0.2, v(0.1, 0.3, -0.95), v(0, 1, -0.25), null, 0.3, -0.4, NO),
			k(3, SMOOTH, 0, 0.35, v(0.15, 0.15, -1), v(0, 1, 0.1), null, 0.6, -0.5, NO),
			k(6, SMOOTH, 0, 0.1, v(0.1, 0.95, -0.35), v(0.1, 0.9, 0.5), null, -0.9, -1.2, NO),
			k(12, SMOOTH, 0, 0.45, v(-0.4, 0.7, -0.4), v(-0.95, -0.1, 0.2), v(0.7, 0.5, -0.3), -1.5, -1.7, NO),
			k(17, SMOOTH, 0.1, 0.12, v(-0.85, 0.35, 0.0), v(-0.8, 0.3, 0.5), v(0.8, 0.3, 0.1), 0.25, -0.35, NO));

	/** Charges what he holds at chest height, then throws it overarm at 10. */
	private static final Clip ITEM = new Clip(18, 2.0f, true,
			k(0, SMOOTH, 0, 0, v(0.1, 0.45, -0.9), v(0, -1, 0), v(-0.35, 0.5, -0.8), 0, 0, 0.2),
			k(4, SMOOTH, 0, 0.04, v(0.12, 0.35, -0.95), v(0, -1, 0), v(-0.4, 0.42, -0.85), 0, 0, 0.2),
			k(7.5f, SMOOTH, 0.7, -0.12, v(-0.55, -0.65, 0.55), v(0, -1, -0.5), v(0.25, 0.1, -0.95), 0.4, -0.4, NO),
			k(10, SNAP, -0.35, 0.2, v(-0.05, -0.2, -1), v(0, -1, 0), v(0.4, 0.7, 0.5), -0.45, 0.45, NO),
			k(13, SMOOTH, -0.55, 0.25, v(0.4, 0.6, -0.7), v(0, -0.7, -0.7), v(0.4, 0.75, 0.4), -0.4, 0.4, NO));

	/** Two fingers out at the block; the spark jumps at 4. */
	private static final Clip BLOCK = new Clip(16, 1.2f, true,
			k(0, SMOOTH, 0.3, 0, v(-0.2, 0.3, -0.5), v(0, -1, 0), v(0.25, 0.95, 0.1), 0, 0, NO),
			k(2, SMOOTH, 0.45, -0.04, v(-0.25, 0.25, -0.35), v(0, -1, 0), v(0.25, 0.95, 0.2), 0.15, -0.15, NO),
			k(4, SNAP, -0.25, 0.1, v(0.12, 0.0, -1), v(0, -1, 0), v(0.35, 0.85, 0.4), -0.25, 0.25, NO),
			k(11, SMOOTH, -0.25, 0.08, v(0.12, 0.02, -1), v(0, -1, 0), v(0.35, 0.85, 0.4), -0.25, 0.25, NO));

	/** He steps off the line of the hit; mirrored for the other side. */
	private static final Clip DODGE = new Clip(9, 0.8f, false,
			k(0, SMOOTH, 0.5, -0.1, v(-0.5, 0.75, 0.2), v(0, 0, -1), v(0.45, 0.8, -0.2), 0.3, -0.3, NO),
			k(3, SNAP, 1.0, -0.3, v(-0.65, 0.65, 0.35), v(0, 0, -1), v(0.6, 0.7, -0.4), 0.55, -0.35, NO),
			k(5, SMOOTH, 0.9, -0.24, v(-0.6, 0.7, 0.3), v(0, 0, -1), v(0.55, 0.75, -0.3), 0.5, -0.3, NO));

	/** The mutation bursts out: arms flung wide, head back. */
	private static final Clip AWAKEN = new Clip(40, 2.0f, false,
			k(0, SMOOTH, 0, 0.45, v(0.35, 0.75, -0.6), v(0, -1, 0), v(-0.35, 0.75, -0.6), 0, 0, 0.6),
			k(7, SMOOTH, 0, 0.6, v(0.45, 0.6, -0.65), v(0, -1, 0), v(-0.45, 0.6, -0.65), 0, 0, 0.75),
			k(10, SNAP, 0, -0.22, v(-0.9, -0.3, 0.1), v(0, 0, -1), v(0.9, -0.3, 0.1), -0.15, 0.15, -0.5),
			k(28, SMOOTH, 0, -0.14, v(-0.92, -0.12, 0.05), v(0, 0, -1), v(0.92, -0.12, 0.05), -0.12, 0.12, -0.35));

	private static final Clip ROYAL = royalClip();

	// ---- v0.18.7 the Shift moves

	/** Shift+R tap, the Piercing Card: cocked back over the shoulder, the left hand points, thrown overarm at 6. */
	private static final Clip PIERCE = new Clip(14, 1.0f, true,
			k(0, SMOOTH, 0.2, 0, v(-0.3, 0.4, -0.8), v(0, -1, 0), v(0.3, 0.8, -0.4), 0, 0, NO),
			k(4, SMOOTH, 0.7, -0.12, v(-0.55, -0.65, 0.55), v(0, -1, -0.5), v(0.25, 0.1, -0.95), 0.4, -0.4, NO),
			k(6, SNAP, -0.35, 0.2, v(-0.05, -0.2, -1), v(0, -1, 0), v(0.4, 0.7, 0.5), -0.45, 0.45, NO),
			k(9, SMOOTH, -0.55, 0.25, v(0.4, 0.6, -0.7), v(0, -0.7, -0.7), v(0.4, 0.75, 0.4), -0.4, 0.4, NO));

	private static final Clip VOLLEY = volleyClip();

	/** Shift+R held, the Card Volley: three quick flicks, backhand, forehand, backhand, one at each card. */
	private static Clip volleyClip() {
		java.util.List<Key> ks = new java.util.ArrayList<>();
		ks.add(k(0, SMOOTH, -0.3, 0.06, v(0.5, -0.12, -0.8), v(-0.2, -1, 0), v(0.25, 0.9, 0.35), 0.2, -0.2, NO));
		for (int i = 0; i < GambitConfig.VOLLEY_CARDS; i++) {
			float t = GambitConfig.CARD_RELEASE + i * GambitConfig.VOLLEY_GAP;
			int s = i % 2 == 0 ? 1 : -1;
			ks.add(k(t - 1.5f, SMOOTH, -0.45 * s, 0.02, v(0.8 * s, -0.15, -0.55), v(0, -1, 0), v(0.35, 0.8, 0.35), 0.25 * s, -0.25 * s, NO));
			ks.add(k(t, SNAP, 0.35 * s, 0.1, v(-0.2 * s, -0.05, -1), v(0, -1, 0), v(0.45, 0.75, 0.4), -0.3 * s, 0.3 * s, NO));
		}
		return new Clip(GambitConfig.CARD_RELEASE + GambitConfig.VOLLEY_GAP * GambitConfig.VOLLEY_CARDS + 4, 0.8f, true, ks.toArray(Key[]::new));
	}

	/** Shift+G, the Staff Sweep: the staff swung out flat at arm's length while he spins all the way round ({@link #flip}); lands at 6. */
	private static final Clip SWEEP = new Clip(16, 0.8f, false,
			k(0, SMOOTH, 0.6, 0.1, v(-0.5, 0.4, -0.5), v(-0.8, 0.1, -0.2), null, 0.2, -0.2, NO),
			k(2, SMOOTH, 0.45, 0.16, v(-0.9, 0.1, -0.3), v(-0.95, 0.05, 0.3), null, 0.35, -0.3, NO),
			k(6, SNAP, -0.3, 0.16, v(-0.95, 0.05, -0.15), v(-1, 0, -0.15), null, -0.35, 0.35, NO),
			k(10, SMOOTH, -0.55, 0.1, v(-0.75, 0.25, -0.45), v(-0.9, 0.1, -0.35), null, -0.3, 0.3, NO));

	/** Shift+Z, House of Cards: the deck pulled in to his chest, a crouch, then both arms flung out wide at 8 as the ring goes. */
	private static final Clip RING = new Clip(26, 1.5f, false,
			k(0, SMOOTH, 0, 0.1, v(0.3, 0.55, -0.75), v(1, 0, 0), v(-0.3, 0.55, -0.75), 0, 0, NO),
			k(5, SMOOTH, 0, 0.28, v(0.35, 0.8, -0.5), v(1, 0, 0), v(-0.35, 0.8, -0.5), 0.35, -0.35, 0.35),
			k(8, SNAP, 0, -0.15, v(-0.95, -0.15, 0.1), v(0, 0, -1), v(0.95, -0.15, 0.1), -0.15, 0.15, -0.3),
			k(18, SMOOTH, 0, -0.1, v(-0.92, -0.05, 0.05), v(0, 0, -1), v(0.92, -0.05, 0.05), -0.1, 0.1, NO));

	/** Shift+C, the Ace of Spades: the card held up high while it charges, cocked back, thrown overarm at 14 with his whole body. */
	private static final Clip ACE = new Clip(22, 1.5f, true,
			k(0, SMOOTH, 0, 0, v(0.1, 0.45, -0.9), v(0, -1, 0), v(-0.35, 0.5, -0.8), 0, 0, NO),
			k(4, SMOOTH, 0.2, -0.1, v(-0.15, -0.95, 0.1), v(0, 0, -1), v(0.3, 0.6, -0.6), 0.15, -0.15, -0.3),
			k(11, SMOOTH, 0.5, -0.15, v(-0.4, -0.7, 0.6), v(0, -0.5, -1), v(0.25, 0.1, -0.95), 0.4, -0.4, NO),
			k(14, SNAP, -0.4, 0.25, v(-0.05, -0.15, -1), v(0, -1, 0), v(0.4, 0.7, 0.5), -0.5, 0.5, NO),
			k(18, SMOOTH, -0.55, 0.28, v(0.4, 0.6, -0.7), v(0, -0.7, -0.7), v(0.4, 0.75, 0.4), -0.45, 0.45, NO));

	/** Draws the five with a sweep (4..16), then throws them one by one; the Ace with everything he has. */
	private static Clip royalClip() {
		java.util.List<Key> ks = new java.util.ArrayList<>();
		ks.add(k(0, SMOOTH, 0, 0, v(0.4, 0.5, -0.7), v(0, -1, 0), v(0.1, 0.8, -0.2), 0, 0, NO));
		ks.add(k(3, SMOOTH, -0.4, 0.04, v(0.85, -0.1, -0.55), v(0, -1, 0), v(0.2, 0.9, 0.2), 0.15, -0.15, NO));
		ks.add(k(17, SMOOTH, 0.4, 0, v(-0.75, -0.2, -0.7), v(0, -1, 0), v(0.3, 0.85, 0.3), -0.1, 0.1, NO));
		for (int i = 0; i < 4; i++) {
			float t = GambitConfig.ROYAL_THROW[i];
			int s = i % 2 == 0 ? 1 : -1; // a backhand, then a forehand
			ks.add(k(t - 3, SMOOTH, -0.45 * s, 0, v(0.8 * s, -0.15, -0.55), v(0, -1, 0), v(0.35, 0.8, 0.35), 0.2 * s, -0.2 * s, NO));
			ks.add(k(t, SNAP, 0.35 * s, 0.12, v(-0.2 * s, -0.05, -1), v(0, -1, 0), v(0.5, 0.7, 0.4), -0.3 * s, 0.3 * s, NO));
		}
		float a = GambitConfig.ROYAL_THROW[4];
		ks.add(k(a - 3, SMOOTH, 0.8, -0.3, v(-0.45, -0.85, 0.45), v(0, -0.5, -1), v(0.2, -0.1, -0.95), 0.5, -0.5, NO));
		ks.add(k(a, SNAP, -0.45, 0.35, v(0.05, -0.1, -1), v(0, -1, 0), v(0.5, 0.6, 0.6), -0.6, 0.6, NO));
		ks.add(k(a + 4, SMOOTH, -0.6, 0.38, v(0.4, 0.5, -0.75), v(0, -0.7, -0.7), v(0.5, 0.6, 0.55), -0.55, 0.55, NO));
		return new Clip(GambitConfig.ROYAL_TICKS, 2.0f, true, ks.toArray(Key[]::new));
	}

	private static Clip clip(int move) {
		return switch (move) {
			case GambitState.THROW -> THROW;
			case GambitState.FAN -> FAN;
			case GambitState.STAFF_1 -> STAFF_1;
			case GambitState.STAFF_2 -> STAFF_2;
			case GambitState.STAFF_3 -> STAFF_3;
			case GambitState.PICKUP -> PICKUP;
			case GambitState.VAULT -> VAULT;
			case GambitState.CHARGE_ITEM -> ITEM;
			case GambitState.CHARGE_BLOCK -> BLOCK;
			case GambitState.ROYAL -> ROYAL;
			case GambitState.DODGE -> DODGE;
			case GambitState.AWAKEN -> AWAKEN;
			case GambitState.PIERCE -> PIERCE;
			case GambitState.VOLLEY -> VOLLEY;
			case GambitState.SWEEP -> SWEEP;
			case GambitState.RING -> RING;
			case GambitState.ACE -> ACE;
			default -> null;
		};
	}

	// ================================================================ what is playing

	/** Ticks into {@code s.move}; the awakening inside the X-Gene's scene starts at its burst. */
	static float age(Player p, GambitState s, float partial) {
		float a = p.level().getGameTime() - s.moveStart + partial;
		return s.move == GambitState.AWAKEN && s.moveArg == 1 ? a + 8 : a;
	}

	private static GambitState state(Player p) {
		GambitState s = Gambit.peek(p);
		return s != null && s.hasPower ? s : null;
	}

	static boolean holding(GambitState s) {
		return s.holdStart > 0L;
	}

	/** A move with his arms is on (R held included): no vanilla swing, no held item. */
	public static boolean playing(Player p, float partial) {
		GambitState s = state(p);
		if (s == null) {
			return false;
		}
		Clip c = clip(s.move);
		float a = age(p, s, partial);
		return holding(s) || c != null && a >= 0 && a < c.length;
	}

	/** The held item is put away for this move (the cards and the staff need the hand). */
	public static boolean hidesItem(Player p, float partial) {
		GambitState s = state(p);
		return s != null && playing(p, partial) && (holding(s) || s.move != GambitState.CHARGE_ITEM && s.move != GambitState.CHARGE_BLOCK
				&& s.move != GambitState.DODGE && s.move != GambitState.AWAKEN);
	}

	/** How far out the staff is, 0..1: during its moves and for a few seconds after with an empty hand. */
	static float staffOut(Player p, float partial) {
		GambitState s = state(p);
		if (s == null || s.staffUntil <= 0L || holding(s)) {
			return 0f;
		}
		float left = s.staffUntil - p.level().getGameTime() - partial;
		boolean move = s.move >= GambitState.STAFF_1 && s.move <= GambitState.STAFF_3 || s.move == GambitState.VAULT || s.move == GambitState.SWEEP;
		float a = age(p, s, partial);
		if (left <= 0f || !(move && a < clip(s.move).length) && !p.getMainHandItem().isEmpty()) {
			return 0f;
		}
		boolean fresh = s.move == GambitState.STAFF_1 || s.move == GambitState.VAULT || s.move == GambitState.SWEEP;
		return Math.min(fresh ? Mth.clamp(a / 1.5f, 0f, 1f) : 1f, Mth.clamp(left / 4f, 0f, 1f));
	}

	// ================================================================ maths

	private static float ease(int type, float x) {
		x = Mth.clamp(x, 0f, 1f);
		return type == SNAP ? 1f - (1f - x) * (1f - x) * (1f - x) * (1f - x) : x * x * (3f - 2f * x);
	}

	/** The arm's turn that points it along {@code dir} with its local Z as near {@code axis} as that allows. */
	private static Quaternionf aim(Vector3f dir, Vector3f axis) {
		Vector3f y = new Vector3f(dir).normalize();
		Vector3f z = new Vector3f(axis).sub(new Vector3f(y).mul(axis.dot(y)));
		if (z.lengthSquared() < 1.0e-5f) {
			z = new Vector3f(BACK).sub(new Vector3f(y).mul(y.z));
			if (z.lengthSquared() < 1.0e-5f) {
				z = new Vector3f(0, 1, 0);
			}
		}
		z.normalize();
		return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
	}

	private static Quaternionf of(ModelPart part) {
		return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
	}

	/** Same as {@code WolverineClawPose.set}: JOML's own Euler getter doesn't round-trip. */
	private static void set(ModelPart part, Quaternionf q) {
		Matrix3f m = new Matrix3f().set(q);
		part.xRot = (float) Math.atan2(m.m12, m.m22);
		part.yRot = (float) Math.asin(Mth.clamp(-m.m02, -1f, 1f));
		part.zRot = (float) Math.atan2(m.m01, m.m00);
	}

	/** Twist and lean about the hips; the head and both shoulders go with it. */
	private static Quaternionf torso(HumanoidModel<?> m, float yaw, float pitch) {
		Quaternionf q = new Quaternionf().rotationZYX(0f, yaw, pitch);
		Vector3f o = q.transform(new Vector3f(0, 12, 0)).negate().add(0, 12, 0);
		m.body.setPos(o.x, o.y, o.z);
		m.body.setRotation(pitch, yaw, 0f);
		m.head.setPos(o.x, o.y, o.z);
		Vector3f r = q.transform(new Vector3f(-5, 2, 0)).add(o);
		Vector3f l = q.transform(new Vector3f(5, 2, 0)).add(o);
		m.rightArm.setPos(r.x, r.y, r.z);
		m.leftArm.setPos(l.x, l.y, l.z);
		return q;
	}

	// ================================================================ third person

	/** The vanilla arm swing is off while a move plays ({@code setupAnim} HEAD). */
	public static void quiet(Player p, HumanoidModel<?> m) {
		if (!WolverineClawPose.inFirstPersonHand && playing(p, partial())) {
			m.attackTime = 0f;
		}
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	public static void apply(Player p, HumanoidModel<?> m) {
		GambitState s = state(p);
		if (s == null || WolverineClawPose.inFirstPersonHand || firstPersonHand) {
			return;
		}
		// vanilla never puts these back
		m.body.x = m.head.x = m.hat.x = 0f;
		float partial = partial();
		float now = p.level().getGameTime() + partial;
		boolean hold = holding(s);
		Clip c = hold ? HOLD : clip(s.move);
		float t = hold ? now - s.holdStart : age(p, s, partial);
		if (c == null || t < 0f || t >= c.length) {
			return;
		}
		Key[] ks = c.keys;
		int i = 0;
		while (i < ks.length - 1 && t > ks[i + 1].t) {
			i++;
		}
		Key a = ks[i], b = ks[Math.min(i + 1, ks.length - 1)];
		float f = a == b || t <= a.t ? 0f : ease(b.ease, (t - a.t) / (b.t - a.t));
		float out = ks.length == 1 ? 0f : Mth.clamp((t - ks[ks.length - 1].t) / (c.length - ks[ks.length - 1].t), 0f, 1f);
		float w = ease(SMOOTH, t / c.in) * (1f - out) * (1f - out);
		boolean mirror = s.move == GambitState.DODGE && !hold && s.moveArg < 0;
		float yaw = Mth.lerp(f, a.yaw, b.yaw) * w * (mirror ? -1 : 1);
		float pitch = Mth.lerp(f, a.pitch, b.pitch) * w;
		Quaternionf r = aim(a.rDir, a.rAxis).slerp(aim(b.rDir, b.rAxis), f);
		Quaternionf l = a.lDir == null && b.lDir == null ? null
				: leftAim(a, mirror).slerp(leftAim(b, mirror), f);
		if (mirror) { // the arms trade places
			l = aim(v(-a.rDir.x, a.rDir.y, a.rDir.z), a.rAxis).slerp(aim(v(-b.rDir.x, b.rDir.y, b.rDir.z), b.rAxis), f);
			r = aim(v(-a.lDir.x, a.lDir.y, a.lDir.z), a.rAxis).slerp(aim(v(-b.lDir.x, b.lDir.y, b.lDir.z), b.rAxis), f);
		}
		if (c.aim) {
			Quaternionf look = new Quaternionf().rotationX(Mth.clamp(m.head.xRot, -1.3f, 1.3f));
			r.premul(look);
			l.premul(look);
		}
		Quaternionf r0 = of(m.rightArm), l0 = of(m.leftArm);
		boolean free = !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isVisuallySwimming();
		Quaternionf tq = free ? torso(m, yaw, pitch) : new Quaternionf();
		Quaternionf rq = new Quaternionf(tq).mul(r);
		set(m.rightArm, r0.slerp(rq, w));
		if (l != null) {
			set(m.leftArm, l0.slerp(tq.mul(l, new Quaternionf()), w));
		} else {
			// the left hand takes hold of the staff wherever it is
			Vector3f grip = of(m.rightArm).transform(new Vector3f(-1, 10, LEFT_GRIP)).add(m.rightArm.x, m.rightArm.y, m.rightArm.z);
			Vector3f dir = grip.sub(m.leftArm.x, m.leftArm.y, m.leftArm.z);
			set(m.leftArm, l0.slerp(aim(dir, of(m.rightArm).transform(new Vector3f(0, 0, 1))), w));
		}
		if (free) {
			float rl = Mth.lerp(f, a.rLeg, b.rLeg), ll = Mth.lerp(f, a.lLeg, b.lLeg);
			// he throws on the move: the legs keep running under most of it
			float lw = s.move == GambitState.VAULT && !hold ? w : w * (1f - Mth.clamp(p.walkAnimation.speed(partial) * 1.4f, 0f, 0.85f));
			m.rightLeg.xRot = Mth.lerp(lw, m.rightLeg.xRot, mirror ? ll : rl);
			m.leftLeg.xRot = Mth.lerp(lw, m.leftLeg.xRot, mirror ? rl : ll);
		}
		if (!Float.isNaN(a.head) || !Float.isNaN(b.head)) {
			float h = Mth.lerp(f, Float.isNaN(a.head) ? m.head.xRot : a.head, Float.isNaN(b.head) ? m.head.xRot : b.head);
			m.head.xRot = Mth.lerp(w, m.head.xRot, h);
		}
		m.hat.copyFrom(m.head);
	}

	private static Quaternionf leftAim(Key key, boolean mirror) {
		Vector3f d = key.lDir == null ? v(0.4, 0.6, -0.6) : key.lDir;
		return aim(d, v(-key.rAxis.x, key.rAxis.y, key.rAxis.z));
	}

	/** The vault's flip, about his middle, in the direction he goes ({@code PlayerRenderer.setupRotations}); v0.18.7 the sweep's spin. */
	public static void flip(AbstractClientPlayer p, PoseStack pose, float partial) {
		GambitState s = state(p);
		if (s != null && s.move == GambitState.SWEEP && !holding(s)) {
			float t = (age(p, s, partial) - 1f) / 8f; // a full turn to his right, the hit halfway round at 6
			if (t > 0f && t < 1f) {
				pose.mulPose(Axis.YP.rotationDegrees(ease(SMOOTH, t) * -360f));
			}
			return;
		}
		if (s == null || s.move != GambitState.VAULT) {
			return;
		}
		float t = (age(p, s, partial) - GambitConfig.VAULT_PLANT - 1f) / 11f;
		if (t <= 0f || t >= 1f) {
			return;
		}
		float turn = ease(SMOOTH, t) * -360f;
		pose.translate(0f, 0.95f, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(-s.moveArg));
		pose.mulPose(Axis.XP.rotationDegrees(turn));
		pose.mulPose(Axis.YP.rotationDegrees(s.moveArg));
		pose.translate(0f, -0.95f, 0f);
	}

	// ================================================================ first person

	/** Set while the first-person arm is drawn, so the model's own pose stays out of it. */
	public static boolean firstPersonHand;

	private static float[] f(double x, double y, double z, double rx, double ry, double rz) {
		return new float[] { (float) x, (float) y, (float) z, (float) rx, (float) ry, (float) rz };
	}

	private static final float[] REST = f(0, 0, 0, 0, 0, 0);

	private static final FClip F_THROW = new FClip(10,
			new FKey(0, SMOOTH, f(-0.25, 0.05, 0, 0, 0, 15), null),
			new FKey(1.4f, SMOOTH, f(-0.55, 0.1, 0.1, 0, 25, 40), null),
			new FKey(3, SNAP, f(-0.12, 0.2, -0.35, -15, -10, -5), null),
			new FKey(6, SMOOTH, f(0.35, 0.0, -0.1, 0, -35, -35), null));
	private static final FClip F_HOLD = new FClip(100000,
			new FKey(0, SMOOTH, f(0, 0, 0, 0, 0, 0), null),
			new FKey(4, SMOOTH, f(-0.22, 0.16, -0.05, 0, 8, 8), null));
	private static final FClip F_FAN = new FClip(13,
			new FKey(0, SMOOTH, f(-0.5, 0.12, 0.05, 0, 25, 35), null),
			new FKey(3, SNAP, f(0.0, 0.2, -0.35, -15, -15, -10), f(0.1, -0.1, 0.1, 0, 0, 0)),
			new FKey(7, SMOOTH, f(0.5, 0.0, -0.1, 0, -45, -45), f(0.2, -0.1, 0.1, 0, 0, 0)));
	private static final FClip F_STAFF_1 = new FClip(12,
			new FKey(0, SMOOTH, f(0.1, 0, 0, 0, 0, -10), f(-0.1, -0.1, 0, 0, 0, 0)),
			new FKey(2, SMOOTH, f(0.35, 0.15, 0.1, 0, -60, -25), f(-0.3, -0.05, 0, 0, 0, 20)),
			new FKey(4, SNAP, f(-0.25, 0.1, -0.3, 0, 10, 10), f(-0.25, -0.1, -0.1, 0, 0, 25)),
			new FKey(6.5f, SMOOTH, f(-0.7, 0.0, 0, 0, 70, 30), f(0, -0.2, 0.1, 0, 0, 10)));
	private static final FClip F_STAFF_2 = new FClip(12,
			new FKey(0, SMOOTH, f(-0.6, 0.05, 0, 0, 65, 25), f(0, -0.15, 0.1, 0, 0, 10)),
			new FKey(2, SMOOTH, f(-0.7, 0.3, 0.05, -20, 75, 35), f(-0.1, 0.0, 0, 0, 0, 20)),
			new FKey(4, SNAP, f(-0.15, 0.1, -0.3, 5, 0, 0), f(-0.25, -0.1, -0.1, 0, 0, 25)),
			new FKey(6.5f, SMOOTH, f(0.4, -0.1, 0, 10, -60, -30), f(-0.35, -0.2, 0, 0, 0, 25)));
	private static final FClip F_STAFF_3 = new FClip(20,
			new FKey(0, SMOOTH, f(0.2, 0, 0, 0, -20, -10), f(-0.2, -0.1, 0, 0, 0, 15)),
			new FKey(4.5f, SMOOTH, f(-0.2, 0.6, 0.15, 55, 0, 0), f(-0.2, 0.45, 0.1, 50, 0, 10)),
			new FKey(7, SNAP, f(-0.3, -0.12, -0.4, -45, 0, 5), f(-0.3, -0.15, -0.3, -40, 0, 10)),
			new FKey(12, SMOOTH, f(-0.3, -0.14, -0.38, -42, 0, 5), f(-0.3, -0.17, -0.28, -38, 0, 10)));
	private static final FClip F_PICKUP = new FClip(28,
			new FKey(0, SMOOTH, f(-0.1, -0.1, 0, 0, 0, 10), f(-0.1, -0.1, 0, 0, 0, 10)),
			new FKey(3.5f, SMOOTH, f(-0.15, 0.3, -0.05, 0, 0, 15), f(-0.2, -0.02, 0, 0, 0, 15)),
			new FKey(6.5f, SMOOTH, f(-0.35, -0.02, 0.05, 0, 0, 30), f(-0.35, -0.02, 0.05, 0, 0, 30)),
			new FKey(9, SNAP, f(0.05, 0.22, -0.35, -15, -15, -15), f(0.05, 0.22, -0.35, -15, -15, -15)),
			new FKey(21, SMOOTH, f(0.15, 0.15, -0.25, -12, -20, -20), f(0.15, 0.15, -0.25, -12, -20, -20)));
	private static final FClip F_VAULT = new FClip(22,
			new FKey(0, SMOOTH, f(-0.2, 0.1, -0.1, 0, 0, 0), f(-0.2, 0.1, -0.1, 0, 0, 0)),
			new FKey(3, SMOOTH, f(-0.3, 0.2, -0.35, -75, 0, 5), f(-0.25, 0.05, -0.3, -60, 0, 5)),
			new FKey(7, SMOOTH, f(-0.25, -0.45, 0.1, -90, 0, 10), f(-0.2, -0.5, 0.1, -60, 0, 5)),
			new FKey(16, SMOOTH, f(0.25, 0.05, 0, 0, -50, -25), f(0.1, -0.1, 0, 0, 0, -10)));
	private static final FClip F_BLOCK = new FClip(16,
			new FKey(0, SMOOTH, f(0.05, 0, 0.1, 0, 0, 0), null),
			new FKey(2, SMOOTH, f(0.1, 0.02, 0.2, 0, 0, 0), null),
			new FKey(4, SNAP, f(-0.2, 0.2, -0.4, -20, 0, 0), null),
			new FKey(11, SMOOTH, f(-0.2, 0.19, -0.38, -20, 0, 0), null));
	private static final FClip F_AWAKEN = new FClip(40,
			new FKey(0, SMOOTH, f(-0.2, 0.1, 0, 0, 0, 20), f(-0.2, 0.1, 0, 0, 0, 20)),
			new FKey(7, SMOOTH, f(-0.3, 0.12, 0.05, 0, 0, 30), f(-0.3, 0.12, 0.05, 0, 0, 30)),
			new FKey(10, SNAP, f(0.2, 0.3, -0.3, 0, -20, -30), f(0.2, 0.3, -0.3, 0, -20, -30)),
			new FKey(28, SMOOTH, f(0.22, 0.2, -0.25, 0, -20, -30), f(0.22, 0.2, -0.25, 0, -20, -30)));
	private static final FClip F_ROYAL = fRoyal();
	// v0.18.7 the Shift moves
	private static final FClip F_PIERCE = new FClip(14,
			new FKey(0, SMOOTH, f(-0.1, 0, 0, 0, 0, 10), null),
			new FKey(4, SMOOTH, f(0.15, 0.5, 0.3, 50, 0, -10), null),
			new FKey(6, SNAP, f(-0.2, 0.15, -0.5, -35, 0, 5), null),
			new FKey(10, SMOOTH, f(-0.4, -0.2, -0.3, -50, 0, 20), null));
	private static final FClip F_VOLLEY = fVolley();
	private static final FClip F_SWEEP = new FClip(16,
			new FKey(0, SMOOTH, f(0.1, 0, 0, 0, 0, -10), f(-0.1, -0.1, 0, 0, 0, 0)),
			new FKey(2, SMOOTH, f(0.45, 0.1, 0.1, 0, -70, -30), f(-0.3, -0.05, 0, 0, 0, 20)),
			new FKey(6, SNAP, f(-0.3, 0.05, -0.3, 0, 20, 15), f(-0.25, -0.1, -0.1, 0, 0, 25)),
			new FKey(10, SMOOTH, f(-0.75, 0.0, 0, 0, 75, 30), f(0, -0.2, 0.1, 0, 0, 10)));
	private static final FClip F_RING = new FClip(26,
			new FKey(0, SMOOTH, f(-0.1, -0.1, 0, 0, 0, 10), f(-0.1, -0.1, 0, 0, 0, 10)),
			new FKey(5, SMOOTH, f(-0.3, -0.05, 0.05, 0, 0, 25), f(-0.3, -0.05, 0.05, 0, 0, 25)),
			new FKey(8, SNAP, f(0.4, 0.15, -0.1, 0, -50, -40), f(0.4, 0.15, -0.1, 0, -50, -40)),
			new FKey(18, SMOOTH, f(0.42, 0.12, -0.08, 0, -50, -40), f(0.42, 0.12, -0.08, 0, -50, -40)));
	private static final FClip F_ACE = new FClip(22,
			new FKey(0, SMOOTH, f(-0.1, 0, 0, 0, 0, 10), null),
			new FKey(4, SMOOTH, f(0.1, 0.55, 0.2, 60, 0, -5), null),
			new FKey(11, SMOOTH, f(0.15, 0.5, 0.3, 50, 0, -10), null),
			new FKey(14, SNAP, f(-0.2, 0.15, -0.5, -35, 0, 5), null),
			new FKey(18, SMOOTH, f(-0.4, -0.2, -0.3, -50, 0, 20), null));

	private static FClip fVolley() {
		java.util.List<FKey> ks = new java.util.ArrayList<>();
		ks.add(new FKey(0, SMOOTH, f(-0.22, 0.16, -0.05, 0, 8, 8), null));
		for (int i = 0; i < GambitConfig.VOLLEY_CARDS; i++) {
			float t = GambitConfig.CARD_RELEASE + i * GambitConfig.VOLLEY_GAP;
			boolean back = i % 2 == 0;
			ks.add(new FKey(t - 1.5f, SMOOTH, back ? f(-0.55, 0.12, 0.05, 0, 25, 40) : f(0.35, 0.15, 0.1, 0, -30, -30), null));
			ks.add(new FKey(t, SNAP, f(-0.12, 0.2, -0.38, -15, 0, 0), null));
		}
		return new FClip(GambitConfig.CARD_RELEASE + GambitConfig.VOLLEY_GAP * GambitConfig.VOLLEY_CARDS + 4, ks.toArray(FKey[]::new));
	}

	private static FClip fRoyal() {
		java.util.List<FKey> ks = new java.util.ArrayList<>();
		ks.add(new FKey(0, SMOOTH, f(-0.1, 0, 0, 0, 0, 10), null));
		ks.add(new FKey(3, SMOOTH, f(-0.6, 0.1, -0.1, 0, 20, 30), null));
		ks.add(new FKey(17, SMOOTH, f(0.3, 0.1, -0.15, 0, -15, -20), null));
		for (int i = 0; i < 4; i++) {
			float t = GambitConfig.ROYAL_THROW[i];
			boolean back = i % 2 == 0;
			ks.add(new FKey(t - 3, SMOOTH, back ? f(-0.55, 0.12, 0.05, 0, 25, 40) : f(0.35, 0.15, 0.1, 0, -30, -30), null));
			ks.add(new FKey(t, SNAP, f(-0.12, 0.2, -0.38, -15, 0, 0), null));
		}
		float a = GambitConfig.ROYAL_THROW[4];
		ks.add(new FKey(a - 3, SMOOTH, f(0.15, 0.5, 0.3, 50, 0, -10), null));
		ks.add(new FKey(a, SNAP, f(-0.2, 0.15, -0.5, -35, 0, 5), null));
		ks.add(new FKey(a + 4, SMOOTH, f(-0.4, -0.2, -0.3, -50, 0, 20), null));
		return new FClip(GambitConfig.ROYAL_TICKS, ks.toArray(FKey[]::new));
	}

	private static FClip firstClip(GambitState s) {
		if (holding(s)) {
			return F_HOLD;
		}
		return switch (s.move) {
			case GambitState.THROW -> F_THROW;
			case GambitState.FAN -> F_FAN;
			case GambitState.STAFF_1 -> F_STAFF_1;
			case GambitState.STAFF_2 -> F_STAFF_2;
			case GambitState.STAFF_3 -> F_STAFF_3;
			case GambitState.PICKUP -> F_PICKUP;
			case GambitState.VAULT -> F_VAULT;
			case GambitState.CHARGE_BLOCK -> F_BLOCK;
			case GambitState.ROYAL -> F_ROYAL;
			case GambitState.AWAKEN -> F_AWAKEN;
			case GambitState.PIERCE -> F_PIERCE;
			case GambitState.VOLLEY -> F_VOLLEY;
			case GambitState.SWEEP -> F_SWEEP;
			case GambitState.RING -> F_RING;
			case GambitState.ACE -> F_ACE;
			default -> null; // the dodge and the item throw use the game's own hands (see itemThrow)
		};
	}

	/**
	 * His arm's place this frame, or false when the game's own hand should be drawn. {@code right}: his right hand, the one with the cards
	 * and the staff. The other hand is down (nothing drawn) in one-handed moves: {@link #shows}.
	 */
	public static boolean firstPerson(AbstractClientPlayer p, HumanoidArm arm, float partial, PoseStack pose) {
		GambitState s = state(p);
		FClip c = s == null ? null : firstClip(s);
		boolean right = arm == HumanoidArm.RIGHT;
		float t = s == null ? 0f : holding(s) ? p.level().getGameTime() - s.holdStart + partial : age(p, s, partial);
		float[] o;
		if (c == null || t < 0f || t >= c.length) {
			if (!right || staffOut(p, partial) <= 0f) {
				return false;
			}
			o = REST;
		} else {
			FKey[] ks = c.keys;
			int i = 0;
			while (i < ks.length - 1 && t > ks[i + 1].t) {
				i++;
			}
			float[] a = side(ks[i], right), b = side(ks[Math.min(i + 1, ks.length - 1)], right);
			float f = i == ks.length - 1 || t <= ks[i].t ? 0f : ease(ks[i + 1].ease, (t - ks[i].t) / (ks[i + 1].t - ks[i].t));
			float end = ks.length == 1 ? 1f : 1f - ease(SMOOTH, (t - ks[ks.length - 1].t) / (c.length - ks[ks.length - 1].t));
			float[] rest = right ? REST : DOWN;
			o = new float[6];
			for (int j = 0; j < 6; j++) {
				o[j] = Mth.lerp(end, rest[j], Mth.lerp(f, a[j], b[j]));
			}
		}
		float m = right ? 1f : -1f, px = m * 0.45f;
		pose.translate(m * o[0], o[1], o[2]);
		pose.translate(px, -0.45f, -0.7f);
		pose.mulPose(Axis.ZP.rotationDegrees(m * o[5]));
		pose.mulPose(Axis.YP.rotationDegrees(m * o[4]));
		pose.mulPose(Axis.XP.rotationDegrees(o[3]));
		pose.translate(-px, 0.45f, 0.7f);
		return true;
	}

	private static final float[] DOWN = f(0.1, -0.7, 0.1, 0, 0, 0);

	private static float[] side(FKey k, boolean right) {
		return right ? k.right : k.left == null ? DOWN : k.left;
	}

	/** Charge Object with an item, first person: the held item is brought up, cocked back and thrown (applied to the game's own item hand). */
	public static void itemThrow(AbstractClientPlayer p, float partial, PoseStack pose) {
		GambitState s = state(p);
		float t = s == null || s.move != GambitState.CHARGE_ITEM || holding(s) ? -1f : age(p, s, partial);
		if (t < 0f || t >= 16f) {
			return;
		}
		float up = ease(SMOOTH, t / 4f) * (1f - ease(SMOOTH, (t - 5f) / 2.5f));
		float back = ease(SMOOTH, (t - 5f) / 2.5f) * (1f - ease(SNAP, (t - 7.5f) / 2.5f));
		float out = ease(SNAP, (t - 7.5f) / 2.5f) * (1f - ease(SMOOTH, (t - 11f) / 5f));
		float shake = up * 0.006f * Mth.sin(t * 3.1f);
		pose.translate(-0.2f * up + 0.1f * back - 0.25f * out, 0.12f * up + 0.35f * back + 0.05f * out + shake, 0.3f * back - 0.4f * out);
		pose.mulPose(Axis.XP.rotationDegrees(20f * back - 30f * out));
	}
}
