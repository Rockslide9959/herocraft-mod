package com.projecthero.mod.client.space.rocket;

import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.space.rocket.RocketMath.Phase;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the crew's view. Climbing in switches to third person, which in a flight is the launch film (pad, engine, the climb, the cruise,
 * the landing); F5 cycles on to a free look round the rocket and to the cockpit window. Getting out puts your own view back.
 */
public final class RocketCamera {
	private static CameraType before;
	/** The way we faced on climbing in: from the window, that is straight ahead. */
	private static float ahead;
	/** The ground camera's spot, chosen once per launch or landing, and the rocket foot it was chosen for. */
	private static Vec3 tripod, tripodFor;

	private RocketCamera() {
	}

	static void clear() {
		before = null;
		tripod = null;
		tripodFor = null;
	}

	public static RocketEntity mine() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getVehicle() instanceof RocketEntity r ? r : null;
	}

	/** The launch film (or the cockpit) has the screen: no hotbar, hearts or nav markers. */
	public static boolean scene() {
		RocketEntity r = mine();
		return r != null ? r.phase() != Phase.PARKED : RocketClient.crossing();
	}

	static boolean outside() {
		return Minecraft.getInstance().options.getCameraType() != CameraType.FIRST_PERSON;
	}

	/** Every client tick: switch to the outside view on climbing in, and back on getting out (not while changing dimension in flight). */
	static void tick(boolean flightPause) {
		Minecraft mc = Minecraft.getInstance();
		RocketEntity r = mine();
		if (r != null && before == null) {
			before = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ahead = r.getYRot() + 150; // from outside, its face
			mc.player.setYRot(ahead);
			mc.player.yRotO = ahead;
			mc.player.setXRot(4);
		} else if (r == null && before != null && !flightPause) {
			mc.options.setCameraType(before);
			clear();
		}
	}

	/** {x, y, z, yaw, pitch}, or null for the normal camera. */
	public static double[] camera(Player player, float pt) {
		RocketEntity r = mine();
		if (r == null) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		CameraType type = mc.options.getCameraType();
		Vec3 at = r.getPosition(pt);
		double t = r.phaseTick() + pt;
		if (type == CameraType.FIRST_PERSON) {
			double turn = Mth.clamp(Mth.wrapDegrees(player.getViewYRot(pt) - ahead), -80, 80);
			if (r.phase() == Phase.CRUISE) { // the window looks where the nose points
				Vec3 h = r.heading();
				double dp = player.getViewXRot(pt);
				return shake(r, new double[] { at.x + h.x * 4, at.y + 6.5 + h.y * 4, at.z + h.z * 4, yaw(h) + turn - 14, // clear of the window's middle strut
						pitch(h) + Mth.clamp(dp, -40, 40) }, pt, 0.3);
			}
			return shake(r, new double[] { at.x, at.y + 9.5, at.z, r.getYRot() + turn, player.getViewXRot(pt) }, pt, 0.5);
		}
		if (type == CameraType.THIRD_PERSON_FRONT || r.phase() == Phase.PARKED) {
			return look(player.level(), at.add(0, r.phase() == Phase.PARKED ? 6 : 6.5, 0), player.getViewVector(pt), 17);
		}
		double front = Math.toRadians(r.getYRot());
		return switch (r.phase()) {
			case COUNTDOWN -> t < 70 ? orbit(player.level(), at, front + 0.75 - t * 0.004, 12.5, 1.6, 7.4)
					: t < RocketMath.IGNITION - 8 ? orbit(player.level(), at, front - 0.35 + t * 0.0012, 7.5, 8.2, 8.6)
							: t < RocketMath.COUNTDOWN - 22 ? shake(r, orbit(player.level(), at, front + 0.55, 10.5, 2.2, 2.6), pt, 1) : shake(r, ground(r, at), pt, 0.7);
			case ASCENT -> {
				double up = at.y - r.ground().y;
				if (up < 85) {
					yield shake(r, ground(r, at), pt, Math.max(0, 1 - up / 85));
				}
				double k = Mth.clamp((t - 60) / (RocketMath.ascentTicks(r.from()) - 60.0), 0, 1), a = front + 0.5 + k * 1.1;
				// first from above, the ground falling away; then level, black sky behind
				yield shake(r, aim(at.add(-Math.sin(a) * (9 + 7 * k), Mth.lerp(k, 21, 5), Math.cos(a) * (9 + 7 * k)), at.add(0, Mth.lerp(k, 5, 6.5), 0)), pt, 0.35);
			}
			case CRUISE -> {
				Vec3 h = r.heading(), side = h.cross(Math.abs(h.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(h);
				double k = Mth.clamp(t / RocketMath.CRUISE, 0, 1), a = Mth.lerp(k * k * (3 - 2 * k), 1.25, 0.28), d = Mth.lerp(k, 17, 20);
				Vec3 mid = at.add(0, 6.5, 0), eye = mid.subtract(h.scale(Math.cos(a) * d)).add(side.scale(Math.sin(a) * d)).add(up.scale(3 + 2 * k));
				yield aim(eye, mid.add(h.scale(2 + 22 * k)).add(up.scale(2 * k)));
			}
			case DESCENT -> {
				if (t < RocketMath.DESCENT - 78) {
					double k = t / (RocketMath.DESCENT - 78), a = front - 0.9 + k * 0.5;
					yield shake(r, aim(at.add(-Math.sin(a) * 12, 20 - 4 * k, Math.cos(a) * 12), at.add(0, 4, 0)), pt, 0.25);
				}
				yield shake(r, ground(r, at), pt, Mth.clamp((t - RocketMath.DESCENT + 60) / 60, 0, 1) * 0.6);
			}
			default -> null;
		};
	}

	private static double[] orbit(Level level, Vec3 at, double angle, double d, double height, double lookAt) {
		Vec3 eye = at.add(-Math.sin(angle) * d, height, Math.cos(angle) * d), focus = at.add(0, lookAt, 0);
		return aim(clear(level, new Vec3(at.x, eye.y, at.z), eye), focus);
	}

	/** The tripod on the ground that watches it go, and watches it come down. */
	private static double[] ground(RocketEntity r, Vec3 at) {
		Vec3 foot = r.ground();
		if (tripod == null || !foot.equals(tripodFor)) {
			tripodFor = foot;
			double best = -1;
			for (int i = 0; i < 12; i++) {
				double a = Math.toRadians(r.getYRot()) + 0.6 + (i % 2 == 0 ? i : -i) * 0.26;
				double x = foot.x - Math.sin(a) * 23, z = foot.z + Math.cos(a) * 23;
				double y = Math.max(foot.y - 4, r.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z))) + 2.6;
				Vec3 eye = clear(r.level(), foot.add(0, 6, 0), new Vec3(x, y, z));
				double score = eye.distanceTo(foot) - Math.max(0, y - foot.y - 5) * 1.5 - i * 0.2;
				if (score > best) {
					best = score;
					tripod = eye;
				}
			}
		}
		return aim(tripod, at.add(0, 6.2, 0));
	}

	/** As far from {@code from} toward {@code to} as nothing is in the way. */
	private static Vec3 clear(Level level, Vec3 from, Vec3 to) {
		var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		Vec3 d = to.subtract(from);
		double l = hit.getLocation().distanceTo(from);
		return l >= d.length() - 0.01 ? to : from.add(d.normalize().scale(Math.max(2.5, l - 0.6)));
	}

	private static double[] look(Level level, Vec3 focus, Vec3 view, double d) {
		Vec3 eye = clear(level, focus, focus.subtract(view.scale(d)));
		return aim(eye, eye.add(view));
	}

	private static double[] aim(Vec3 eye, Vec3 at) {
		Vec3 d = at.subtract(eye);
		return new double[] { eye.x, eye.y, eye.z, yaw(d), pitch(d) };
	}

	private static double yaw(Vec3 d) {
		return Math.toDegrees(Math.atan2(-d.x, d.z));
	}

	private static double pitch(Vec3 d) {
		return -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
	}

	private static double[] shake(RocketEntity r, double[] c, float pt, double amount) {
		double s = amount * r.thrust(pt) * Minecraft.getInstance().options.screenEffectScale().get(), a = r.tickCount + pt;
		c[3] += s * (0.55 * Math.sin(a * 2.9) + 0.4 * Math.sin(a * 4.7 + 1));
		c[4] += s * (0.5 * Math.sin(a * 3.3 + 2) + 0.35 * Math.sin(a * 5.3));
		return c;
	}
}
