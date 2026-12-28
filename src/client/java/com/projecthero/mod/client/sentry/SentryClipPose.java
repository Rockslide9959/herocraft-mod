package com.projecthero.mod.client.sentry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.client.shangchi.ShangPose;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryAnim;
import com.projecthero.mod.sentry.SentryStrikes;
import com.projecthero.mod.sentry.data.SentryState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Sentry, moveset 3 on the player model, for every viewer: {@link SentryClips} blended in and out over whatever he was doing, the turn of
 * Golden Cyclone, and the one in his hands kept there.
 */
public final class SentryClipPose {
	private static final class Body {
		int anim;
		long animAt = Long.MIN_VALUE;
		double start, blendFrom = -100, last = -100;
		float weight;
		final float[] pose = new float[SentryClips.SIZE], was = new float[SentryClips.SIZE];
	}

	private static final Map<UUID, Body> BODIES = new HashMap<>();
	private static long ticks;

	private SentryClipPose() {
	}

	static void clear() {
		BODIES.clear();
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** This moment's pose, once a frame. */
	static float[] pose(Player p) {
		Body b = BODIES.computeIfAbsent(p.getUUID(), k -> new Body());
		double now = ticks + (double) partial();
		if (b.last == now) {
			return b.pose;
		}
		SentryState s = Sentry.peek(p);
		float dt = (float) Mth.clamp(now - b.last, 0, 3);
		b.last = now;
		if (s != null && (s.anim != b.anim || s.animAt != b.animAt)) {
			System.arraycopy(b.pose, 0, b.was, 0, SentryClips.SIZE);
			b.blendFrom = b.weight > 0.05f ? now : -100;
			b.start = now - Mth.clamp(p.level().getGameTime() - s.animAt, 0, 2);
			b.anim = s.anim;
			b.animAt = s.animAt;
		}
		float t = (float) (now - b.start);
		boolean on = b.anim != SentryAnim.NONE && s != null && s.hasPower && !s.inTakeover() && t <= SentryAnim.length(b.anim)
				&& SentryClips.sample(b.anim, t, now, b.pose);
		b.weight = Mth.clamp(b.weight + (on ? 0.7f : -0.2f) * dt, 0, 1);
		float k = (float) Mth.clamp((now - b.blendFrom) / 1.5, 0, 1);
		if (on && k < 1) {
			for (int i = 0; i < SentryClips.SPIN; i++) {
				b.pose[i] = Mth.lerp(k, b.was[i], b.pose[i]);
			}
		}
		return b.pose;
	}

	/** 0 his own body .. 1 the clip. */
	static float weight(Player p) {
		Body b = BODIES.get(p.getUUID());
		float w = b == null ? 0 : b.weight;
		return w * w * (3 - 2 * w);
	}

	public static void apply(Player p, HumanoidModel<?> m, float limbSwingAmount) {
		if (!Sentry.hasPower(p) || !JointedLimbs.inRender()) {
			return;
		}
		float[] v = pose(p);
		float w = weight(p);
		if (w <= 0.001f) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			JointedLimbs.setJoint(i, null); // straight arms and legs
		}
		boolean feet = v[SentryClips.FEET] > 0.5f || lunging(p) || !p.onGround();
		ShangPose.key(m, v, w, feet ? w : w * (1 - Mth.clamp(limbSwingAmount * 2.2f, 0, 1)), p.onGround());
	}

	private static boolean lunging(Player p) {
		Body b = BODIES.get(p.getUUID());
		return b != null && b.weight > 0 && switch (b.anim) {
			case SentryAnim.CHASE, SentryAnim.REACH, SentryAnim.DRAG, SentryAnim.COMET -> true;
			default -> false;
		};
	}

	/** The body along the line of a lunge, upright for a blow. */
	public static float adjustLean(Player p, float lean, float partial) {
		Body b = BODIES.get(p.getUUID());
		if (b == null || b.weight <= 0 || !Sentry.hasPower(p)) {
			return lean;
		}
		float to = switch (b.anim) {
			case SentryAnim.COMET, SentryAnim.CHASE -> {
				Vec3 d = p.position().subtract(p.xo, p.yo, p.zo);
				float dive = d.lengthSqr() < 0.1 ? 0 : (float) Math.toDegrees(Math.atan2(-d.y, d.horizontalDistance()));
				yield b.anim == SentryAnim.COMET ? 82 + Mth.clamp(dive, -80, 80) : 50 + Mth.clamp(dive, -50, 60);
			}
			case SentryAnim.REACH -> 30;
			case SentryAnim.DRAG -> 12;
			default -> 0;
		};
		return Mth.lerp(weight(p), lean, to);
	}

	/** Golden Cyclone: how far round he is, in degrees (the same way the one he holds goes). */
	public static float spin(Player p, float partial) {
		SentryState s = Sentry.peek(p);
		return s == null || !s.hasPower || s.anim != SentryAnim.CYCLONE ? 0 : SentryAnim.spin(p.level().getGameTime() - s.animAt + partial);
	}

	/** A hand of his in the world, seen from the camera. {@code side}: 1 the right, -1 the left. */
	static Vec3 hand(Player p, int side, float partial, Vec3 cam) {
		Minecraft mc = Minecraft.getInstance();
		if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
			Vec3 look = p.getViewVector(partial), right = Vec3.directionFromRotation(0, p.getViewYRot(partial) + 90);
			return look.scale(0.8).add(right.scale(0.42 * side)).add(0, -0.3, 0);
		}
		float[] v = pose(p);
		int i = side > 0 ? SentryClips.RH : SentryClips.LH;
		double left = v[i] / 16.0, up = (24 - v[i + 1]) / 16.0, fwd = -v[i + 2] / 16.0;
		double lean = Math.toRadians(adjustLean(p, 0, partial));
		double f = fwd * Math.cos(lean) + up * Math.sin(lean), u = up * Math.cos(lean) - fwd * Math.sin(lean);
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) + spin(p, partial);
		return p.getPosition(partial).add(Vec3.directionFromRotation(0, yaw).scale(f * 0.94)).add(Vec3.directionFromRotation(0, yaw - 90).scale(left * 0.94))
				.add(0, u * 0.94, 0).subtract(cam);
	}

	/** Every client tick: the clock, and whoever he holds stays in his hands (the server's word comes a few ticks late). */
	static void tick(Minecraft mc) {
		ticks++;
		ClientLevel level = mc.level;
		if (level == null) {
			return;
		}
		BODIES.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (Player p : level.players()) {
			SentryState s = Sentry.peek(p);
			if (s != null && s.hasPower && !s.inTakeover() && s.anim != SentryAnim.NONE && level.getGameTime() - s.animAt <= SentryAnim.length(s.anim)) {
				p.setYBodyRot(p.getYHeadRot()); // his blows go where he looks
			}
			if (s == null || !s.hasPower || s.heldId < 0 || !p.isAlive() || !(level.getEntity(s.heldId) instanceof LivingEntity e) || e == mc.player || e.distanceTo(p) > 64) {
				continue;
			}
			float age = level.getGameTime() - s.animAt;
			Vec3 at = SentryStrikes.holdSpot(p, e, s.anim, age), before = SentryStrikes.holdSpot(p, e, s.anim, age - 1).subtract(p.position()).add(p.xo, p.yo, p.zo);
			if (p == mc.player && mc.options.getCameraType().isFirstPerson() && s.anim == SentryAnim.DRAG) {
				Vec3 on = Vec3.directionFromRotation(0, p.getYRot()).scale(0.6); // his own view stays open
				at = at.add(on);
				before = before.add(on);
			}
			if (age < 3) { // into his hands, not there at once
				Vec3 was = e.position();
				at = was.lerp(at, (age + 1) / 4.0);
				before = was;
			}
			e.setPos(at);
			e.xo = e.xOld = before.x;
			e.yo = e.yOld = before.y;
			e.zo = e.zOld = before.z;
			float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.x), p.getZ() - at.z));
			e.lerpTo(at.x, at.y, at.z, yaw, 0, 1);
		}
	}
}
