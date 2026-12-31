package com.projecthero.mod.ironman.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the suit should fly to the player and open up in front or behind and then fly onto them tracking their movements and
 * then close on them, it shouldnt slow the player down"): a called or sent suit's last few blocks. It is placed from its wearer every
 * tick -- never the other way round: nothing here moves, turns, slows or holds anybody. It draws level with them on the side it came from
 * ({@link SentryCallSide}), opening; glides on; and is then simply where they are while it closes.
 *
 * <p>The same sum runs on the server and on every screen, each from the player it sees, so nothing trails behind a sprint. The side
 * goes round with them when they turn, not faster than {@link #TURN} a tick until it is on. The other way round ({@link #off}) it slips
 * off an owner who sends the suit they wear to somebody.
 */
public final class SentryFlyOn {
	/** Drawing level with them, opening... */
	public static final int COME_TICKS = 14;
	/** ...and on to them. */
	public static final int GLIDE_TICKS = 10;
	public static final int ON_TICKS = COME_TICKS + GLIDE_TICKS;
	/** It starts to open this long into it: from behind, already as it comes in... */
	private static final int OPEN_AT = 2;
	/** ...in front of them, once it is down. */
	private static final int FRONT_OPEN_AT = 8;
	/** Slipping off: open first, then away. */
	public static final int OFF_OPEN = 9, OFF_TICKS = 18;
	/** It starts from this near. */
	public static final double REACH = 5.5;
	/** This far in front of or behind them it is level with them. */
	public static final double BESIDE = 1.25;
	private static final float TURN = 18f;
	private static final double WIDTH = 0.6, HEIGHT = 1.9, STEP = 0.125;

	private final Vec3 from;
	private final float yawFrom;
	private final boolean front;
	private final boolean off;
	private int age;
	private float side, sideO;
	private double room, roomO;
	private double up, upO;
	private boolean blocked;
	/** Getting out on the move: it slows down by itself behind them, they go on. */
	private boolean stride;
	private Vec3 last, stands, pace = Vec3.ZERO, slide = Vec3.ZERO, slideO = Vec3.ZERO;

	private SentryFlyOn(Vec3 from, float yawFrom, float look, boolean front, boolean off) {
		this.from = from;
		this.yawFrom = yawFrom;
		this.front = front;
		this.off = off;
		side = sideO = look;
		room = roomO = BESIDE;
	}

	/** From {@code from} (seen from the wearer), standing {@code yawFrom}, onto somebody looking along {@code look}; {@code front} = from in front of them. */
	public static SentryFlyOn on(Vec3 from, float yawFrom, float look, boolean front) {
		return new SentryFlyOn(from, yawFrom, look, front, false);
	}

	/** Off somebody, forwards ({@code front}) or backwards. */
	public static SentryFlyOn off(float look, boolean front) {
		return new SentryFlyOn(Vec3.ZERO, look, look, front, true);
	}

	/** Off somebody who is walking or running: it goes one step more with them and stands still where that ends. */
	public static SentryFlyOn stride(float look, boolean front) {
		SentryFlyOn on = off(look, front);
		on.stride = true;
		return on;
	}

	public int openAt() {
		return front ? FRONT_OPEN_AT : OPEN_AT;
	}

	/** Already round them (first seen while it closes). */
	public SentryFlyOn there() {
		age = ON_TICKS + 1;
		return this;
	}

	/** One tick on; the wearer is at {@code who}, their body along {@code look}. */
	public void tick(Level level, Vec3 who, float look) {
		age++;
		if (stride) {
			coast(who, look);
			return;
		}
		sideO = side;
		side = Mth.approachDegrees(side, look, TURN);
		roomO = room;
		double now = room(level, who, side, front);
		room = Math.min(now, room + 0.1); // in at once, out again gently
		upO = up;
		double lift = lift(level, who.add(flat(1f)));
		blocked = Double.isNaN(lift);
		up = blocked ? up : Math.max(lift, up - 0.15);
	}

	/** The suit's own way after it has let go: their speed, running out, but always clear of them by the end. */
	private void coast(Vec3 who, float look) {
		slideO = slide;
		sideO = side;
		if (age <= OFF_OPEN) {
			side = Mth.approachDegrees(side, look, TURN);
			Vec3 by = last == null ? Vec3.ZERO : who.subtract(last).multiply(1, 0, 1);
			pace = by.lengthSqr() > 1.0 ? Vec3.ZERO : by;
			stands = who;
		} else {
			float k = SentryCatch.ease((age - OFF_OPEN) / (float) (OFF_TICKS - OFF_OPEN));
			stands = stands.add(pace.scale(1f - k));
			Vec3 out = Vec3.directionFromRotation(0f, side).scale(front ? 1.0 : -1.0);
			double short_ = 0.95 * k - stands.subtract(who).dot(out);
			if (short_ > 0.0) {
				stands = stands.add(out.scale(short_)); // they stopped: it backs off them itself
			}
		}
		last = who;
		slide = stands.subtract(who);
	}

	private float time(float partial) {
		return Math.max(0f, age - 1 + partial);
	}

	/** 0 = still beside them .. 1 = on them. */
	public float on(float partial) {
		float t = time(partial);
		return off ? 1f - SentryCatch.ease((t - OFF_OPEN) / (OFF_TICKS - OFF_OPEN)) : SentryCatch.ease((t - COME_TICKS) / GLIDE_TICKS);
	}

	private float level(float partial) {
		return off ? 1f : SentryCatch.ease(time(partial) / COME_TICKS);
	}

	/** Where it is, seen from the wearer (world space). */
	public Vec3 offset(float partial) {
		if (stride) {
			return slideO.lerp(slide, partial);
		}
		return flat(partial).add(0, Mth.lerp(partial, upO, up), 0);
	}

	private Vec3 flat(float partial) {
		float come = level(partial);
		Vec3 beside = Vec3.directionFromRotation(0f, Mth.rotLerp(partial, sideO, side)).scale(ahead(partial));
		double arc = Math.sin(Math.PI * come) * Math.min(0.45, from.length() * 0.15);
		return from.scale(1.0 - come).add(beside.scale(come)).add(0, arc, 0);
	}

	/** How far ahead of them (behind: below 0) once it is level with them. */
	public double ahead(float partial) {
		if (stride) {
			return offset(partial).dot(Vec3.directionFromRotation(0f, Mth.rotLerp(partial, sideO, side)));
		}
		return Mth.lerp(partial, roomO, room) * (1.0 - on(partial)) * (front ? 1.0 : -1.0);
	}

	/** How much it is lifted over something in its way. */
	public double lift(float partial) {
		return Mth.lerp(partial, upO, up);
	}

	/** The way it faces, before it is on them. */
	public float yaw(float partial) {
		return Mth.rotLerp(level(partial), yawFrom, Mth.rotLerp(partial, sideO, side));
	}

	public int age() {
		return age;
	}

	public boolean front() {
		return front;
	}

	/** On its way on to them: from here on it only goes with them. */
	public boolean gliding() {
		return !off && age > COME_TICKS;
	}

	public boolean done() {
		return age >= (off ? OFF_TICKS : ON_TICKS);
	}

	/** A wall came between them, or there is no room for it where it should be. */
	public boolean lost(Level level, Vec3 who) {
		return !gliding() && (blocked || !sees(level, who, who.add(offset(1f))));
	}

	// ------------------------------------------------------------------ room

	private static boolean sees(Level level, Vec3 who, Vec3 suit) {
		return level.clip(new ClipContext(who.add(0, 1.0, 0), suit.add(0, 1.0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	/** How far up (at most a block) it fits at {@code feet}; NaN = not at all. */
	private static double lift(Level level, Vec3 feet) {
		for (double y = 0.0; y <= 1.01; y += 0.25) {
			if (level.noCollision(AABB.ofSize(feet.add(0, y + HEIGHT / 2, 0), WIDTH, HEIGHT, WIDTH).deflate(0.03))) {
				return y;
			}
		}
		return Double.NaN;
	}

	/** How far out on that side of {@code who} there is room, up to {@link #BESIDE}. */
	static double room(Level level, Vec3 who, float look, boolean front) {
		Vec3 way = Vec3.directionFromRotation(0f, look).scale(front ? 1.0 : -1.0);
		double d = 0.0;
		while (d + STEP <= BESIDE && !Double.isNaN(lift(level, who.add(way.scale(d + STEP))))) {
			d += STEP;
		}
		return d;
	}

	/** Where to fly to: beside them on that side, as far out as there is room. */
	static Vec3 beside(Level level, Vec3 who, float look, boolean front) {
		Vec3 at = who.add(Vec3.directionFromRotation(0f, look).scale(room(level, who, look, front) * (front ? 1.0 : -1.0)));
		double up = lift(level, at);
		return Double.isNaN(up) ? who : at.add(0, up, 0);
	}

	/** Is the way from where it is to beside them free right now? */
	boolean clear(Level level, Vec3 who) {
		double out = room(level, who, side, front);
		if (from.length() > REACH || !sees(level, who, who.add(from))) {
			return false;
		}
		Vec3 beside = Vec3.directionFromRotation(0f, side).scale(out * (front ? 1.0 : -1.0));
		for (int i = 1; i <= 8; i++) {
			if (Double.isNaN(lift(level, who.add(from.lerp(beside, i / 8.0))))) {
				return false;
			}
		}
		return true;
	}
}
