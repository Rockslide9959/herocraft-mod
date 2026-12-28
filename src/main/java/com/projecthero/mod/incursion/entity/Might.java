package com.projecthero.mod.incursion.entity;

import java.util.Comparator;
import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user, 2026-12-28): "the witches should be as powerful as thragg and dr doom should be more powerful ... able to hurt S tiers". How much
 * harder they hit than the numbers written at their moves, how much of it armour can't stop, and how several witches share one target.
 *
 * <p>God Emperor Doom hits harder still ("needs like 4 players ... the most difficult event in the mod"). His souls and the war's commanders are not in here.
 */
public final class Might {
	/** What one blow takes off a witch, and off Doom, at most: a share of their health. Twice that while they are open. */
	public static final float WITCH_CAP = 0.05f, DOOM_CAP = 0.035f;
	/** Big moves, and what hurts several times in a row. */
	private static final float WITCH = 3.6f, WITCH_TICK = 2, DOOM = 3.3f, DOOM_TICK = 2, GOD = 4.4f, GOD_TICK = 2.4f;
	/** This share of a hit gets through whatever somebody is made of. An S tier lets a fifth of Thragg's 38 through: the same for hers, more for his. */
	private static final float WITCH_THROUGH = 0.22f, DOOM_THROUGH = 0.25f, GOD_THROUGH = 0.3f, OTHERS = 0.33f;
	/**
	 * Doom's force field, against each attacker by itself: what they do to him fills up to {@link #STORE}, which runs off at {@link #RUNS} a second.
	 * Above that only {@link #OVER} of a hit gets through. The S tiers do 45 to 110 a second, so without it two of them had him down in two minutes.
	 */
	public static final float STORE = 120, RUNS = 12, OVER = 0.08f;
	/** At most this many witches fight one target at a time, and only one of them is in a big move. */
	public static final int ATTACKERS = 2;
	private static final int TURN = 160;

	private Might() {
	}

	private static boolean witch(Entity by) {
		return by instanceof HeliodorEntity || by instanceof HaazarethEntity;
	}

	private static boolean doom(Entity by) {
		return by instanceof IncursionDoomEntity d && d.godhood() == 0;
	}

	private static boolean god(Entity by) {
		return by instanceof IncursionDoomEntity d && d.godhood() > 0;
	}

	/** What a hit written as {@code damage} does when {@code by} deals it; under 5 is what comes again and again. */
	public static float of(Entity by, float damage) {
		boolean tick = damage < 5;
		return damage * (witch(by) ? tick ? WITCH_TICK : WITCH : doom(by) ? (tick ? DOOM_TICK : DOOM) * (float) Math.max(0, com.projecthero.mod.incursion.IncursionConfig.get().doomDamage) : god(by) ? (tick ? GOD_TICK : GOD) * (float) Math.max(0, com.projecthero.mod.incursion.IncursionConfig.get().godDamage) : 1);
	}

	/** {@code had}: how full the field was {@code ticks} ago. Returns what counts of {@code amount}, and how full it is then. */
	public static float[] field(float had, long ticks, float amount, boolean open) {
		float now = Math.max(0, had - ticks * RUNS / 20 * (open ? 2 : 1)), free = Math.max(0, STORE - now), in = Math.min(amount, free);
		return new float[] { in + (amount - in) * OVER, now + in };
	}

	/** Is {@code by} one of those above? */
	static boolean strong(Entity by) {
		return witch(by) || by instanceof IncursionDoomEntity;
	}

	public static float through(Entity by) {
		return witch(by) ? WITCH_THROUGH : doom(by) ? DOOM_THROUGH : god(by) ? GOD_THROUGH : OTHERS;
	}

	// ================================================================ taking turns

	/** The witches on {@code t}, {@code me} too, always in the same order. */
	private static List<Mob> on(Mob me, LivingEntity t) {
		Level level = me.level();
		return level.getEntitiesOfClass(Mob.class, new AABB(t.position(), t.position()).inflate(48), m -> m == me || witch(m) && m.isAlive() && !m.isNoAi() && m.getTarget() == t && fights(m)).stream()
				.sorted(Comparator.comparing(Entity::getUUID)).toList();
	}

	private static boolean fights(Mob m) {
		return m instanceof HeliodorEntity h ? !h.copy() && h.action() != HeliodorEntity.FLEE : m instanceof HaazarethEntity w && !w.down() && w.action() != HaazarethEntity.RISE;
	}

	/** Is it {@code me}'s turn on {@code t}? The place that waits goes round every {@link #TURN} ticks. */
	public static boolean turn(Mob me, LivingEntity t) {
		List<Mob> all = on(me, t);
		if (all.size() <= ATTACKERS) {
			return true;
		}
		int first = (int) (me.level().getGameTime() / TURN % all.size());
		return Math.floorMod(all.indexOf(me) - first, all.size()) < ATTACKERS;
	}

	/** Nobody else is in a big move on {@code t}. */
	public static boolean mayGoBig(Mob me, LivingEntity t) {
		return on(me, t).stream().noneMatch(m -> m != me && big(m));
	}

	private static boolean big(Mob m) {
		int a = m instanceof HeliodorEntity h ? h.action() : ((HaazarethEntity) m).action();
		return m instanceof HeliodorEntity ? a >= HeliodorEntity.FACE && a <= HeliodorEntity.HALL || a == HeliodorEntity.SNARE : a > HaazarethEntity.BOLTS && a < HaazarethEntity.STUN;
	}

	/** Waiting: round {@code t}, about nine blocks off. */
	static void circle(Mob me, LivingEntity t) {
		Vec3 out = me.position().subtract(t.position()).multiply(1, 0, 1);
		double a = Math.atan2(out.z, out.x) + ((me.getId() & 1) == 0 ? 0.5 : -0.5);
		me.getNavigation().moveTo(t.getX() + Math.cos(a) * 9, t.getY(), t.getZ() + Math.sin(a) * 9, 1);
	}

	/** Free ground some {@code away} blocks from {@code t}, or null. */
	static Vec3 spot(Mob me, LivingEntity t, double away) {
		for (int i = 0; i < 12; i++) {
			double a = me.getRandom().nextDouble() * Math.PI * 2, r = away * (1 - i / 24.0);
			Vec3 at = IncursionDoomEntity.floor((net.minecraft.server.level.ServerLevel) me.level(), new Vec3(t.getX() + Math.cos(a) * r, me.getY() + 1.6, t.getZ() + Math.sin(a) * r));
			if (Math.abs(at.y - me.getY()) < 4 && me.level().noCollision(me, me.getBoundingBox().move(at.add(0, 0.05, 0).subtract(me.position())))
					&& !me.level().noCollision(me, me.getBoundingBox().move(at.add(0, -0.3, 0).subtract(me.position())))) {
				return at;
			}
		}
		return null;
	}

	/** Drags somebody who fights from the air down to {@code to}. True once they are there. */
	static boolean drag(LivingEntity t, Vec3 to) {
		Vec3 d = to.subtract(t.position());
		double l = d.length();
		if (l < 2) {
			return true;
		}
		t.stopRiding();
		t.setDeltaMovement(d.scale(Math.min(1.6, 0.45 + l * 0.08) / l));
		t.hurtMarked = true;
		t.resetFallDistance();
		return false;
	}

	/** Out of reach of the ground: high over {@code me}. */
	static boolean above(Mob me, LivingEntity t) {
		return !t.onGround() && t.getY() - me.getY() > 4.5;
	}
}
