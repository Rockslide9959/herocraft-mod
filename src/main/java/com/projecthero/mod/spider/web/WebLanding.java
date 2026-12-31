package com.projecthero.mod.spider.web;

import java.util.List;

import com.projecthero.mod.spider.SpiderManConfig;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "seems like its a bit difficult to get onto the web lines sometimes, make it a bit easier please"): catching a
 * tightrope (or a flat woven web) out of the air.
 *
 * <p>Before this the only thing that caught him was the strand's own collision: about half a block either side, checked where his
 * feet happened to be at the end of a tick, so at swing speed he went straight over or through it. Now the whole path of his next
 * tick is looked at, and a strand near it takes him: he glides onto it over {@link #GLIDE_TICKS} ticks, keeping his speed along
 * the line, and the collision that was always there does the standing.
 *
 * <p>What does <b>not</b> catch: moving away from the line, going up past it (unless Jump is held at the top of a jump just below
 * it), and racing across it nearly level. Sneak, a swing line, flying and the like are the caller's business.
 *
 * <p>Pure maths on both sides (the owning client moves him; the tests call it directly).
 */
public final class WebLanding {
	public static final int GLIDE_TICKS = 4;
	/** How far above / below the strand's top his feet may be for a catch while falling. */
	public static final double ABOVE = 0.35, BELOW = 0.6;
	/** From underneath, Jump held near the top of the jump: how far below the strand his feet may be, and how fast he may still rise. */
	public static final double JUMP_BELOW = 0.95, JUMP_RISING = 0.2;
	/** Past either end of a line the reach is only this (so walking off the end is still walking off). */
	public static final double END_REACH = 0.45;
	/** Faster than this across the line, he must also be coming down at this fraction of it -- otherwise he is only flying past. */
	public static final double CROSS_SPEED = 0.9, CROSS_FALL = 0.2;
	/** The most speed along the line he lands with (blocks / tick). */
	public static final double MAX_ALONG = 0.8;
	/** A woven web's strands are close together: a smaller reach is plenty. */
	private static final double WEAVE_REACH = 0.7;
	/** Steeper than this (rise over length) a line is climbed, not landed on. */
	private static final double MAX_SLOPE = 0.75;

	/** A strand that has him: its ends, and how far it reaches. */
	public record Catch(Vec3 a, Vec3 b) {
	}

	private WebLanding() {
	}

	/** The strand that catches {@code player} on his next tick, or null. */
	public static Catch find(Player player, boolean jumpHeld) {
		SpiderManConfig.Webs cfg = SpiderManConfig.webs();
		if (!cfg.landingAssist) {
			return null;
		}
		Vec3 feet = player.position();
		Vec3 v = player.getDeltaMovement();
		Vec3 mid = feet.add(v.scale(0.5));
		double around = v.length() * 0.5 + cfg.landingReach + 1.0;
		Catch best = null;
		double bestD = Double.MAX_VALUE;
		List<WebStructureEntity> webs = WebStructures.in(player.level());
		for (WebStructureEntity w : webs) {
			WebGeometry g = w.geometry();
			boolean rope = g.kind == WebGeometry.TIGHTROPE;
			if ((!rope && (g.kind != WebGeometry.WEAVE || Math.abs(g.normal.y) < 0.7)) || !g.bounds.inflate(around).contains(mid)
					|| !WebStructures.mayUse(player, w.owner())) {
				continue;
			}
			double reach = rope ? cfg.landingReach : Math.min(WEAVE_REACH, cfg.landingReach);
			for (int i = 0; i < g.segmentCount(); i++) {
				double d = catches(g.a(i), g.b(i), feet, v, reach, jumpHeld);
				if (d >= 0.0 && d < bestD) {
					bestD = d;
					best = new Catch(g.a(i), g.b(i));
				}
			}
		}
		return best;
	}

	/** How far sideways of the strand {@code a -> b} the feet pass where it catches them, or -1 when it does not. */
	public static double catches(Vec3 a, Vec3 b, Vec3 feet, Vec3 v, double reach, boolean jumpHeld) {
		Vec3 line = b.subtract(a);
		double flat = line.horizontalDistance();
		if (flat < 0.3 || Math.abs(line.y) > MAX_SLOPE * line.length()) {
			return -1.0;
		}
		boolean falling = v.y < 0.0;
		if (!falling && !(jumpHeld && v.y <= JUMP_RISING)) {
			return -1.0;
		}
		Vec3 along = new Vec3(line.x / flat, 0, line.z / flat);
		double across = Math.abs(v.x * -along.z + v.z * along.x);
		if (across > CROSS_SPEED && -v.y < across * CROSS_FALL) {
			return -1.0; // racing over it, not landing on it
		}
		int steps = Math.max(1, (int) Math.ceil(v.length() / 0.2));
		double best = -1.0;
		for (int k = 0; k <= steps; k++) {
			Vec3 p = feet.add(v.scale(k / (double) steps));
			double s = ((p.x - a.x) * along.x + (p.z - a.z) * along.z) / flat;
			double c = Math.max(0.0, Math.min(1.0, s));
			double ox = p.x - (a.x + line.x * c), oz = p.z - (a.z + line.z * c);
			double d = Math.sqrt(ox * ox + oz * oz);
			if (d > (s == c ? reach : Math.min(reach, END_REACH)) || (best >= 0.0 && d >= best)) {
				continue;
			}
			double dy = p.y - (a.y + line.y * c);
			boolean fromAbove = falling && dy <= ABOVE && dy >= -BELOW;
			boolean fromBelow = jumpHeld && Math.abs(v.y) <= JUMP_RISING && dy <= ABOVE && dy >= -JUMP_BELOW;
			if (!fromAbove && !fromBelow) {
				continue;
			}
			if (d > 0.5 && v.x * ox + v.z * oz > 0.04 * d) {
				continue; // stepping or jumping off it
			}
			best = d;
		}
		return best;
	}

	/** The glide is over and he is on {@code c}: only his speed along it stays, the sideways push of the glide would carry him off again. */
	public static Vec3 settle(Catch c, Vec3 v) {
		Vec3 line = c.b().subtract(c.a());
		double flat = line.horizontalDistance();
		double along = (v.x * line.x + v.z * line.z) / flat;
		return new Vec3(line.x / flat * along, Math.min(v.y, 0.0), line.z / flat * along);
	}

	/**
	 * The velocity for the next tick of the glide onto {@code c}, with {@code left} ticks to go (1 = this one puts him on it): his
	 * speed along the line stays, the sideways gap and the height close evenly. From below he comes up beside the line first.
	 */
	public static Vec3 glide(Catch c, Vec3 feet, Vec3 v, int left) {
		Vec3 line = c.b().subtract(c.a());
		double flat = line.horizontalDistance();
		Vec3 dir = new Vec3(line.x / flat, 0, line.z / flat);
		double speed = Math.max(-MAX_ALONG, Math.min(MAX_ALONG, v.x * dir.x + v.z * dir.z));
		double s = ((feet.x - c.a().x) * dir.x + (feet.z - c.a().z) * dir.z + speed) / flat;
		double t = Math.max(0.0, Math.min(1.0, s));
		Vec3 on = c.a().add(line.scale(t));
		double n = Math.max(1, left);
		double ox = on.x - feet.x - dir.x * speed, oz = on.z - feet.z - dir.z * speed;
		if (s != t) { // the end of the line: he stops on it
			ox = on.x - feet.x;
			oz = on.z - feet.z;
			speed = 0.0;
		}
		double rise = on.y + 0.03 - feet.y;
		double dy = rise > 0.0 ? rise / Math.max(1.0, n - 2.0) : rise / n; // (from below: up first, then two ticks across)
		double gap = Math.sqrt(ox * ox + oz * oz);
		if (rise < 0.0 && gap < 0.4) {
			dy = Math.max(rise, Math.min(dy, v.y)); // right over it already: he lands as fast as he falls, no floating
		}
		double close = 1.0 / n;
		if (rise > 0.05 && left > 1 && gap > 0.6) {
			close = Math.min(close, (gap - 0.6) / gap); // not into the side of the strand while his feet are still under it
		} else if (rise > 0.05 && left > 1) {
			close = 0.0;
		}
		return new Vec3(dir.x * speed + ox * close, left <= 1 && gap < 0.4 ? dy - 0.08 : dy, // (height is moved first: sinking beside it, its side would stop him)
				dir.z * speed + oz * close);
	}
}
