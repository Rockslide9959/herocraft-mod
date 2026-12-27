package com.projecthero.mod.ironman;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "each part of the armour have a health bar"): which parts of a Hulkbuster a hit lands on. The suit is six boxes that turn
 * with its body, and a hit is a line through them:
 * <ul>
 *   <li>a projectile or a thrown thing: its flight path;</li>
 *   <li>a player: where they are looking;</li>
 *   <li>a mob close by: a level blow from its side, at its own height; from further off (a beam, a blast it aims) a line to the suit;</li>
 *   <li>an explosion or anything else that is only a place: spread over the parts that face it;</li>
 *   <li>no direction: falling, hot ground = the legs; fire and lava = mostly the legs; being buried or something falling on it = the head;
 *   poison, magic, drowning and so on = everywhere.</li>
 * </ul>
 */
public final class HulkbusterAim {
	/** The boxes in body heights: half width, half depth, bottom, top and the middle's offset to the suit's own right. */
	private static final double[][] BOX = {
			{ 0.11, 0.13, 0.80, 1.00, 0.0 }, // head
			{ 0.19, 0.17, 0.42, 0.82, 0.0 }, // chest
			{ 0.12, 0.15, 0.28, 0.80, -0.31 }, // left arm
			{ 0.12, 0.15, 0.28, 0.80, 0.31 }, // right arm
			{ 0.11, 0.14, 0.00, 0.42, -0.12 }, // left leg
			{ 0.11, 0.14, 0.00, 0.42, 0.12 }, // right leg
	};
	/** A mob further off than this isn't swinging at it. */
	private static final double ARM_REACH = 5.0;

	private HulkbusterAim() {
	}

	/** The suit's height round {@code p}. */
	public static double height(Player p) {
		return Math.max(p.getBbHeight(), HulkbusterParts.SUIT_HEIGHT);
	}

	/** Everywhere, by what is left ({@link HulkbusterHealth#strike}). */
	public static float[] everywhere() {
		return new float[HulkbusterHealth.COUNT];
	}

	private static float[] only(int part) {
		float[] w = everywhere();
		w[part] = 1f;
		return w;
	}

	/** The share of {@code source} each part takes; all 0 = everywhere. {@code feet} / {@code yaw}: where the suit stands and faces. */
	public static float[] weights(Vec3 feet, float yaw, double height, DamageSource source, RandomSource rnd) {
		if (source == null) {
			return everywhere();
		}
		if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.HOT_FLOOR)) {
			return new float[] { 0, 0, 0, 0, 1, 1 };
		}
		Entity direct = source.getDirectEntity(), attacker = source.getEntity();
		Vec3 from = source.getSourcePosition();
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return facing(feet, yaw, height, from == null && direct != null ? direct.position() : from);
		}
		if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL)
				|| source.is(DamageTypes.FALLING_STALACTITE)) {
			return only(HulkbusterHealth.HEAD);
		}
		if (direct == null) {
			return source.is(DamageTypeTags.IS_FIRE) ? new float[] { 0.5f, 1f, 1f, 1f, 2f, 2f } : from == null ? everywhere() : facing(feet, yaw, height, from);
		}
		if (direct != attacker) {
			Vec3 fly = direct.getDeltaMovement(), at = direct.position().add(0, direct.getBbHeight() * 0.5, 0);
			if (fly.lengthSqr() > 0.01) {
				Vec3 dir = fly.normalize();
				return only(along(feet, yaw, height, at.subtract(dir.scale(4)), dir));
			}
			if (!(direct instanceof Projectile) && !(direct instanceof LivingEntity)) {
				return facing(feet, yaw, height, at); // a cloud, a blast, lightning
			}
			return only(along(feet, yaw, height, at, some(feet, height, rnd).subtract(at)));
		}
		if (attacker instanceof Player p) {
			return only(along(feet, yaw, height, p.getEyePosition(), p.getLookAngle()));
		}
		Vec3 eye = attacker.getEyePosition();
		if (attacker.distanceToSqr(feet) > Mth.square(ARM_REACH + attacker.getBbWidth() * 0.5)) {
			return only(along(feet, yaw, height, eye, some(feet, height, rnd).subtract(eye)));
		}
		// a blow: from its side, about as high as its own shoulders, a little high or low
		double y = attacker.getY() + attacker.getBbHeight() * 0.7 + rnd.nextGaussian() * height * 0.13;
		y = Mth.clamp(y, feet.y + height * 0.04, feet.y + height * 0.97);
		Vec3 hand = new Vec3(attacker.getX(), y, attacker.getZ());
		Vec3 flat = new Vec3(feet.x - hand.x, 0, feet.z - hand.z);
		flat = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0f, yaw + 180f) : flat.normalize();
		Vec3 aside = new Vec3(-flat.z, 0, flat.x).scale(rnd.nextGaussian() * height * 0.16);
		return only(along(feet, yaw, height, hand.subtract(flat.scale(2)).add(aside), flat));
	}

	/** A spot on the suit somebody aiming at it would hit. */
	private static Vec3 some(Vec3 feet, double height, RandomSource rnd) {
		return feet.add(rnd.nextGaussian() * height * 0.16, height * Mth.clamp(0.56 + rnd.nextGaussian() * 0.2, 0.05, 0.97), rnd.nextGaussian() * height * 0.16);
	}

	/** The first box the line goes through, else the one it passes closest to. */
	public static int along(Vec3 feet, float yaw, double height, Vec3 from, Vec3 dir) {
		Vec3 a = local(feet, yaw, height, from), d = local(Vec3.ZERO, yaw, height, dir);
		if (d.lengthSqr() < 1.0e-9) {
			return HulkbusterHealth.TORSO;
		}
		d = d.normalize();
		int hit = -1, near = HulkbusterHealth.TORSO;
		double first = Double.MAX_VALUE, closest = Double.MAX_VALUE;
		for (int i = 0; i < BOX.length; i++) {
			double[] b = BOX[i];
			double in = enter(a.x, d.x, b[4] - b[0], b[4] + b[0]), out = leave(a.x, d.x, b[4] - b[0], b[4] + b[0]);
			in = Math.max(in, Math.max(enter(a.y, d.y, b[2], b[3]), enter(a.z, d.z, -b[1], b[1])));
			out = Math.min(out, Math.min(leave(a.y, d.y, b[2], b[3]), leave(a.z, d.z, -b[1], b[1])));
			if (in <= out && out >= 0 && in < first) {
				first = in;
				hit = i;
			}
			Vec3 mid = new Vec3(b[4], (b[2] + b[3]) * 0.5, 0);
			double t = Math.max(0, mid.subtract(a).dot(d));
			Vec3 p = a.add(d.scale(t));
			double off = Mth.square(Math.max(0, Math.abs(p.x - b[4]) - b[0])) + Mth.square(Math.max(0, Math.abs(p.z) - b[1]))
					+ Mth.square(Math.max(0, Math.max(b[2] - p.y, p.y - b[3])));
			if (off < closest) {
				closest = off;
				near = i;
			}
		}
		return hit >= 0 ? hit : near;
	}

	private static double enter(double a, double d, double lo, double hi) {
		if (Math.abs(d) < 1.0e-9) {
			return a >= lo && a <= hi ? -1.0e9 : 1.0e9;
		}
		return Math.min((lo - a) / d, (hi - a) / d);
	}

	private static double leave(double a, double d, double lo, double hi) {
		if (Math.abs(d) < 1.0e-9) {
			return a >= lo && a <= hi ? 1.0e9 : -1.0e9;
		}
		return Math.max((lo - a) / d, (hi - a) / d);
	}

	/** Into the suit's own space: x to its right, z forward, in body heights. */
	private static Vec3 local(Vec3 feet, float yaw, double height, Vec3 v) {
		double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
		Vec3 o = v.subtract(feet);
		return new Vec3((-o.x * cos - o.z * sin) / height, o.y / height, (-o.x * sin + o.z * cos) / height);
	}

	/** The parts turned toward {@code from}, by their size: the near ones take the most, the far side little. */
	public static float[] facing(Vec3 feet, float yaw, double height, Vec3 from) {
		if (from == null) {
			return everywhere();
		}
		Vec3 a = local(feet, yaw, height, from), mid = new Vec3(0, 0.5, 0), dir = a.subtract(mid);
		if (dir.lengthSqr() < 1.0e-4) {
			return everywhere();
		}
		dir = dir.normalize();
		float[] w = everywhere();
		for (int i = 0; i < BOX.length; i++) {
			double[] b = BOX[i];
			Vec3 part = new Vec3(b[4], (b[2] + b[3]) * 0.5 - 0.5, 0);
			double size = b[0] * (b[3] - b[2]);
			w[i] = (float) (size * Mth.clamp(0.5 + 1.6 * part.dot(dir), 0.08, 1.4));
		}
		return w;
	}
}
