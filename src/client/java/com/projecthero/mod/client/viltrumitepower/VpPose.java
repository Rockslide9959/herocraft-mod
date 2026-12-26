package com.projecthero.mod.client.viltrumitepower;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.client.flight.FistsForwardFlight;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.client.shangchi.ShangPose;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;
import com.projecthero.mod.viltrumitepower.VpAnim;
import com.projecthero.mod.viltrumitepower.VpMoves;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 the Viltrumite power on the player model, for every viewer: {@link VpClips} blended in and out, and the carried one kept in his hands. */
public final class VpPose {
	private static final class Body {
		int anim;
		long animAt = Long.MIN_VALUE;
		double start, blendFrom = -100, last = -100;
		float weight;
		final float[] pose = new float[VpClips.SIZE], was = new float[VpClips.SIZE];
	}

	private static final Map<UUID, Body> BODIES = new HashMap<>();
	private static final FistsForwardFlight FLY = new FistsForwardFlight(ViltrumitePower::isFlying);
	private static long ticks;

	private VpPose() {
	}

	static void clear() {
		BODIES.clear();
		FLY.clear();
	}

	static double now() {
		return ticks + (double) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** This moment's pose, once a frame. */
	static float[] pose(Player p) {
		Body b = BODIES.computeIfAbsent(p.getUUID(), k -> new Body());
		double now = now();
		if (b.last == now) {
			return b.pose;
		}
		VpState s = ViltrumitePower.peek(p);
		float dt = (float) Mth.clamp(now - b.last, 0, 3);
		b.last = now;
		if (s != null && (s.anim != b.anim || s.animAt != b.animAt)) {
			System.arraycopy(b.pose, 0, b.was, 0, VpClips.SIZE);
			b.blendFrom = b.weight > 0.05f ? now : -100;
			b.start = now - Mth.clamp(p.level().getGameTime() - s.animAt, 0, 3);
			b.anim = s.anim;
			b.animAt = s.animAt;
		}
		float t = (float) (now - b.start);
		boolean on = b.anim != VpAnim.NONE && t <= VpAnim.length(b.anim) && VpClips.sample(b.anim, t, now, b.pose);
		b.weight = Mth.clamp(b.weight + (on ? 0.6f : -0.2f) * dt, 0, 1);
		float k = (float) Mth.clamp((now - b.blendFrom) / 2, 0, 1);
		if (on && k < 1) {
			for (int i = 0; i < VpClips.SPIN; i++) {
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
		if (!ViltrumitePower.hasPower(p) || !JointedLimbs.inRender()) {
			return;
		}
		float[] v = pose(p);
		float w = weight(p), partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float fly = FLY.weight(p, partial) * (1 - w);
		if (fly > 0.001f) {
			FistsForwardFlight.pose(p, m, fly, partial);
		}
		if (w <= 0.001f) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			JointedLimbs.setJoint(i, null); // straight arms and legs
		}
		boolean feet = v[VpClips.FEET] > 0.5f || lunging(p) || !p.onGround();
		ShangPose.key(m, v, w, feet ? w : w * (1 - Mth.clamp(limbSwingAmount * 2.2f, 0, 1)), p.onGround());
	}

	// ---------------------------------------------------------------- the body in the air

	private static boolean lunging(Player p) {
		Body b = BODIES.get(p.getUUID());
		return b != null && b.weight > 0 && switch (b.anim) {
			case VpAnim.DASH, VpAnim.FLYBY, VpAnim.RUSH, VpAnim.DRAG, VpAnim.DIVE, VpAnim.RISE -> true;
			default -> false;
		};
	}

	/** The shared flight lean: along the line of a lunge, upright for a blow. */
	public static float adjustLean(Player p, float lean, float partial) {
		Body b = BODIES.get(p.getUUID());
		if (b == null || b.weight <= 0 || !ViltrumitePower.hasPower(p)) {
			return lean;
		}
		float to = switch (b.anim) {
			case VpAnim.DASH, VpAnim.FLYBY -> {
				Vec3 d = p.position().subtract(p.xo, p.yo, p.zo);
				yield 62 + (d.lengthSqr() < 0.1 ? 0 : Mth.clamp((float) Math.toDegrees(Math.atan2(-d.y, d.horizontalDistance())), -60, 60));
			}
			case VpAnim.DRAG, VpAnim.RUSH -> 25;
			default -> 0;
		};
		return Mth.lerp(weight(p), lean, to);
	}

	/** Every client tick: the clock, and whoever is carried hangs in the hands (the server's word comes a few ticks late). */
	static void tick(ClientLevel level) {
		ticks++;
		FLY.tick(level);
		BODIES.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (Player p : level.players()) {
			VpState s = ViltrumitePower.peek(p);
			if (s != null && s.hasPower && s.heldId >= 0 && level.getEntity(s.heldId) instanceof LivingEntity e && e != Minecraft.getInstance().player
					&& e.distanceTo(p) < 64) {
				Vec3 at = VpMoves.holdSpot(p, e);
				if (p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
					at = at.add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.7)).add(0, -0.35, 0); // his own view stays open
				}
				Vec3 before = at.subtract(p.position()).add(p.xo, p.yo, p.zo);
				e.setPos(at);
				e.xo = e.xOld = before.x;
				e.yo = e.yOld = before.y;
				e.zo = e.zOld = before.z;
				e.lerpTo(at.x, at.y, at.z, p.getYRot() + 180, 0, 1);
			}
		}
	}

}
