package com.projecthero.mod.client.kryptonian;

import com.projecthero.mod.attachment.ModAttachments;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.kryptonian.SonicUppercut;
import com.projecthero.mod.kryptonian.KryptonianAbilities;
import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.client.flight.FistsForwardFlight;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * v0.14.8: the Kryptonian's poses, set on the vanilla humanoid model from {@code HumanoidModelMixin} (armour layers copy
 * it, so they follow). Driven by the synced {@link KryptonianState}, so every viewer sees the same thing.
 * <ul>
 *   <li><b>Flight</b>: hovering and cruising are the shared flight's own pose; sprint-flying puts both fists out in front of him
 *       (v0.18.11, user: "give him the same flying animations as shazam": {@link FistsForwardFlight}, one fist forward before).</li>
 *   <li><b>Moves</b>: a short keyframe per move (punch, breath, clap, slam, flare, dash, throw).</li>
 * </ul>
 * Negative {@code xRot} swings an arm forward / up.
 */
public final class KryptonianPose {
	private KryptonianPose() {
	}

	public static void apply(Player player, HumanoidModel<?> model) {
		KryptonianState s = player.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		if (s == null || !s.hasPower) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
		var fist = rightMain ? model.rightArm : model.leftArm;
		var other = rightMain ? model.leftArm : model.rightArm;
		float side = rightMain ? 1f : -1f;

		// sprint-flight: both fists out ahead (v0.18.11, Shazam's), first, so a move below blends out of it and wins while it plays
		float fly = sprintFlight(player, partial);
		if (fly > 0.001f) {
			FistsForwardFlight.pose(player, model, fly, partial);
		}
		if (s.heatVision) {
			model.head.xRot -= 0.05f; // a slight squint forward
			model.hat.copyFrom(model.head);
		}
		float breath = held(BREATH, player, partial);
		if (breath > 0.001f) {
			// v0.14.16: held Freeze Breath -- hands braced low and out, chin forward, for as long as it blows (v0.18.11: eased in and out)
			pose(model.rightArm, breath, 0.35f, 0f, 0.25f);
			pose(model.leftArm, breath, 0.35f, 0f, -0.25f);
			model.head.xRot -= 0.15f * breath;
			model.hat.copyFrom(model.head);
		}

		// v0.18.11: hands full (Shift+V): both arms out holding it by the chest; one lets go for each blow
		float carry = held(CARRY, player, partial) * (1f - fly);
		if (carry > 0.001f) {
			float up = -1.45f + (float) Math.toRadians(Mth.clamp(player.getViewXRot(partial), -50f, 40f)) * 0.8f;
			if (s.heldChunk && !s.flying) {
				up = -2.95f; // the ground he tore up, over his head
			}
			pose(model.rightArm, carry, up, -0.22f, 0f);
			pose(model.leftArm, carry, up, 0.22f, 0f);
		}
		// v0.18.11: R held -- the fist drawn back further the longer it winds up, the other arm out in front, the body coiled
		float wind = held(CHARGE, player, partial);
		if (wind > 0.001f && s.chargeKind == KryptonianState.CHARGE_PUNCH || wind > 0.001f && WOUND.contains(player.getUUID())) {
			float power = Mth.clamp((player.level().getGameTime() - s.chargeStart + partial) / KryptonianConfig.CHARGE_FULL_TICKS, 0f, 1f);
			if (s.chargeKind != KryptonianState.CHARGE_PUNCH) {
				power = 1f;
			}
			float shake = Mth.sin((player.tickCount + partial) * 2.6f) * 0.03f * power;
			twist(model, side, wind * (0.25f + 0.4f * power));
			pose(fist, wind, 0.55f + 0.5f * power + shake, -0.35f * side, 0.25f * side);
			pose(other, wind, -1.25f, 0.35f * side, 0f);
		}

		if (s.animId == KryptonianState.ANIM_NONE || player.level() == null) {
			return;
		}
		float age = (player.level().getGameTime() - s.animStart) + partial;
		int length = length(s.animId);
		if (age < 0f || age >= length) {
			return;
		}
		// ease in over the first 3 ticks, out over the last 4
		float w = Math.min(1f, age / (quick(s.animId) ? 1.2f : 3f)) * Math.min(1f, (length - age) / (quick(s.animId) ? 3f : 4f));
		switch (s.animId) {
			case KryptonianState.ANIM_PUNCH -> {
				pose(fist, w, -1.65f, 0.1f * side, 0f);
				pose(other, w, 0.5f, 0f, 0.1f * side);
			}
			case KryptonianState.ANIM_BREATH -> {
				pose(model.rightArm, w, 0.35f, 0f, 0.25f);
				pose(model.leftArm, w, 0.35f, 0f, -0.25f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, model.head.xRot - 0.15f);
				model.hat.copyFrom(model.head);
			}
			case KryptonianState.ANIM_CLAP -> {
				float closing = Math.min(1f, age / 5f);
				pose(model.rightArm, w, -1.5f, Mth.lerp(closing, -0.9f, 0.35f), 0f);
				pose(model.leftArm, w, -1.5f, Mth.lerp(closing, 0.9f, -0.35f), 0f);
			}
			case KryptonianState.ANIM_SLAM -> {
				float down = Math.min(1f, age / 6f);
				float x = Mth.lerp(down, -2.9f, -0.6f);
				pose(model.rightArm, w, x, 0f, 0.15f);
				pose(model.leftArm, w, x, 0f, -0.15f);
			}
			case KryptonianState.ANIM_FLARE -> {
				pose(model.rightArm, w, -0.2f, 0f, 1.3f);
				pose(model.leftArm, w, -0.2f, 0f, -1.3f);
				model.head.xRot = Mth.lerp(w, model.head.xRot, -0.5f);
				model.hat.copyFrom(model.head);
			}
			case KryptonianState.ANIM_DASH -> {
				pose(model.rightArm, w, 0.7f, 0f, 0.2f);
				pose(model.leftArm, w, 0.7f, 0f, -0.2f);
			}
			case KryptonianState.ANIM_THROW -> {
				float fwd = Math.min(1f, age / 4f);
				pose(fist, w, Mth.lerp(fwd, -2.9f, -1.2f), 0f, 0f);
			}
			case KryptonianState.ANIM_BARRAGE -> {
				// v0.14.16: fists pumping in turn, one jab every 3 ticks
				float phase = Mth.sin(age * (float) Math.PI / 3f);
				pose(model.rightArm, w, -1.5f + 0.5f * phase, -0.1f, 0f);
				pose(model.leftArm, w, -1.5f - 0.5f * phase, 0.1f, 0f);
			}
			case KryptonianState.ANIM_METEOR -> {
				// v0.14.16: both fists driven up over the head -- through the rise and down the dive
				pose(model.rightArm, w, -2.95f, 0f, -0.12f);
				pose(model.leftArm, w, -2.95f, 0f, 0.12f);
			}
			// ---- v0.18.11: the combo. Each blow snaps out over its first ticks with the shoulders behind it
			case KryptonianState.ANIM_JAB, KryptonianState.ANIM_CHARGED -> {
				float out = snap(age, 2.5f);
				twist(model, side, w * Mth.lerp(out, 0.35f, s.animId == KryptonianState.ANIM_CHARGED ? -0.75f : -0.5f));
				pose(fist, w, Mth.lerp(out, 0.4f, -1.6f), 0f, 0f);
				pose(other, w, Mth.lerp(out, -1.1f, 0.35f), 0f, -0.15f * side);
			}
			case KryptonianState.ANIM_CROSS -> {
				float out = snap(age, 2.5f);
				twist(model, side, w * Mth.lerp(out, -0.35f, 0.5f));
				pose(other, w, Mth.lerp(out, 0.4f, -1.6f), 0f, 0f);
				pose(fist, w, Mth.lerp(out, -1.1f, 0.35f), 0f, 0.15f * side);
			}
			case KryptonianState.ANIM_HOOK -> {
				float out = snap(age, 3f);
				twist(model, side, w * Mth.lerp(out, 0.55f, -0.7f));
				pose(fist, w, -1.5f, Mth.lerp(out, 1.1f, -0.7f) * side, 0f);
				pose(other, w, -0.7f, 0.4f * side, 0f);
			}
			case KryptonianState.ANIM_UPPERCUT -> {
				float out = snap(age, 4f);
				twist(model, side, w * Mth.lerp(out, 0.5f, -0.35f));
				pose(fist, w, Mth.lerp(out, 0.7f, -2.85f), -0.1f * side, 0f);
				pose(other, w, Mth.lerp(out, -0.8f, 0.5f), 0f, -0.2f * side);
				model.head.xRot = Mth.lerp(w * out, model.head.xRot, model.head.xRot - 0.35f);
				model.hat.copyFrom(model.head);
			}
			case KryptonianState.ANIM_FLY_PUNCH -> {
				// the body lies along the lunge (adjustLean), so "overhead" is straight ahead: one fist leads, the other trails at his side
				pose(fist, w, -(float) Math.PI + 0.1f, 0f, 0.1f * side);
				pose(other, w, 0.15f, 0f, -0.12f * side);
			}
			case KryptonianState.ANIM_PASSES -> FistsForwardFlight.pose(player, model, w, partial);
			case KryptonianState.ANIM_PUMMEL -> {
				float out = snap(age, 2.5f);
				twist(model, side, w * Mth.lerp(out, 0.45f, -0.3f));
				pose(fist, w, Mth.lerp(out, 0.35f, -1.65f), Mth.lerp(out, 0f, -0.2f) * side, 0f);
			}
			case KryptonianState.ANIM_CARRY_UP -> {
				pose(model.rightArm, w, -1.9f, -0.2f, 0f);
				pose(model.leftArm, w, -1.9f, 0.2f, 0f);
			}
			case KryptonianState.ANIM_CARRY_DOWN -> {
				float down = snap(age, 4f);
				float x = Mth.lerp(down, -2.4f, -1.0f);
				pose(model.rightArm, w, x, -0.2f, 0f);
				pose(model.leftArm, w, x, 0.2f, 0f);
			}
			// ---- v0.18.11, the second half
			case KryptonianState.ANIM_GUST -> {
				// a breath drawn in, then everything thrown forward
				float out = snap(age - 1.5f, 3f);
				pose(model.rightArm, w, Mth.lerp(out, -0.3f, 0.75f), 0f, Mth.lerp(out, 0.15f, 0.45f));
				pose(model.leftArm, w, Mth.lerp(out, -0.3f, 0.75f), 0f, -Mth.lerp(out, 0.15f, 0.45f));
				model.head.xRot += w * Mth.lerp(out, -0.45f, 0.1f);
				model.hat.copyFrom(model.head);
			}
			case KryptonianState.ANIM_SWEEP -> {
				float a = (float) Math.toRadians(com.projecthero.mod.kryptonian.KryptonianFeats.sweepAngle(age));
				model.head.yRot = Mth.clamp(model.head.yRot + a, -1.3f, 1.3f); // his head carries the beams round
				model.hat.copyFrom(model.head);
				pose(model.rightArm, w, 0.4f, 0f, 0.3f);
				pose(model.leftArm, w, 0.4f, 0f, -0.3f);
			}
			case KryptonianState.ANIM_RIP -> {
				float up = snap(age - 2f, 7f);
				float x = Mth.lerp(up, -0.55f, -2.95f);
				pose(model.rightArm, w, x, -0.22f, 0f);
				pose(model.leftArm, w, x, 0.22f, 0f);
			}
			case KryptonianState.ANIM_HEAVE -> {
				float x = Mth.lerp(snap(age, 4f), -3.05f, -0.9f);
				pose(model.rightArm, w, x, -0.15f, 0f);
				pose(model.leftArm, w, x, 0.15f, 0f);
			}
			case KryptonianState.ANIM_SONIC_UPPERCUT -> {
				// the body lies along the way he goes (adjustLean): the fist whips up from his hip to lead, the other arm is swept back,
				// one knee driven up -- an uppercut that never stops
				float up = snap(age, 4f);
				twist(model, side, w * Mth.lerp(up, 0.6f, -0.45f));
				pose(fist, w, Mth.lerp(up, 0.9f, -(float) Math.PI + 0.12f), -0.1f * side, 0.12f * side);
				pose(other, w, 0.75f, 0f, -0.35f * side);
				pose(rightMain ? model.leftLeg : model.rightLeg, w, -1.15f, 0f, 0f);
				pose(rightMain ? model.rightLeg : model.leftLeg, w, 0.25f, 0f, 0f);
			}
			default -> {
			}
		}
	}

	/** 0..1 over the first {@code ticks}, fast out of the gate and settling (a blow, not a wave). */
	private static float snap(float age, float ticks) {
		float t = Mth.clamp(age / ticks, 0f, 1f);
		return 1f - (1f - t) * (1f - t);
	}

	/** Turns the shoulders (vanilla's own swing does the same): + = the fist's side drawn back. */
	private static void twist(HumanoidModel<?> m, float side, float angle) {
		float a = angle * side;
		m.body.yRot += a;
		m.rightArm.z += Mth.sin(a) * 5f;
		m.rightArm.x += (1f - Mth.cos(a)) * 5f;
		m.leftArm.z -= Mth.sin(a) * 5f;
		m.leftArm.x -= (1f - Mth.cos(a)) * 5f;
	}

	// ================================================================== v0.18.11: the body in the air moves

	/** The shared flight lean, laid flat along the lunge while a flying punch or a fast pass carries him. */
	public static float adjustLean(Player p, float lean, float partial) {
		float w = held(LUNGE, p, partial);
		if (w <= 0f) {
			return lean;
		}
		float[] d = LUNGE_PITCH.get(p.getUUID());
		return Mth.lerp(w, lean, FlightPoseHelper.leanDegrees(FlightPoseHelper.Tier.FAST) + (d == null ? 0f : Mth.lerp(partial, d[0], d[1])));
	}

	private static boolean lunging(Player p) {
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		return s != null && s.hasPower && (s.animId == KryptonianState.ANIM_FLY_PUNCH || s.animId == KryptonianState.ANIM_PASSES
				|| s.animId == KryptonianState.ANIM_SONIC_UPPERCUT)
				&& p.level().getGameTime() - s.animStart < length(s.animId);
	}

	/** The body turns to face the way a lunge carries him (his view stays his own), and dips or climbs with it. */
	private static void tickLunge(ClientLevel level) {
		LUNGE_PITCH.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (Player p : level.players()) {
			if (!lunging(p)) {
				float[] was = LUNGE_PITCH.get(p.getUUID());
				if (was != null) {
					was[0] = was[1]; // he comes out of it along the line he was on, not flat
					if (held(LUNGE, p, 1f) <= 0f) {
						LUNGE_PITCH.remove(p.getUUID());
					}
				}
				continue;
			}
			double dx = p.getX() - p.xo, dy = p.getY() - p.yo, dz = p.getZ() - p.zo, flat = Math.hypot(dx, dz);
			if (flat * flat + dy * dy < 0.36) { // braking at the end keeps the line he came in on
				float[] was = LUNGE_PITCH.get(p.getUUID());
				if (was != null) {
					was[0] = was[1];
				}
				continue;
			}
			float[] d = LUNGE_PITCH.computeIfAbsent(p.getUUID(), k -> new float[2]);
			d[0] = d[1];
			d[1] = Mth.clamp((float) Math.toDegrees(Math.atan2(-dy, flat)), -80f, 80f);
			if (flat > 0.3) {
				float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
				p.yBodyRot = p.yBodyRotO + Mth.clamp(Mth.wrapDegrees(yaw - p.yBodyRotO), -70f, 70f);
			}
		}
	}

	/**
	 * v0.18.11: what a Kryptonian carries is pinned to his hands on every client. The server moves it too, but a client only hears of that
	 * a few ticks late, which at flying speed left it trailing far behind him.
	 */
	private static void tickCarried(ClientLevel level) {
		for (Player p : level.players()) {
			KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
			if (s != null && s.hasPower) {
				tickScooped(level, p, s.scoop);
			}
			if (s == null || !s.hasPower || s.heldId < 0) {
				continue;
			}
			Entity e = level.getEntity(s.heldId);
			if (e == null || e == Minecraft.getInstance().player || e.distanceTo(p) > 64f) {
				continue; // (a held player's own client moves with the server's word, like any other teleport)
			}
			Vec3 at = s.heldChunk ? com.projecthero.mod.kryptonian.KryptonianFeats.chunkSpot(p) : KryptonianAbilities.holdSpot(p, e);
			Vec3 rel = CARRIED_AT.get(p.getUUID());
			Vec3 want = at.subtract(p.position());
			// eased relative to him: it swings after his look, never after his speed
			rel = rel == null ? e.position().subtract(p.position()) : rel.add(want.subtract(rel).scale(0.5));
			CARRIED_AT.put(p.getUUID(), rel);
			Vec3 pos = p.position().add(rel);
			e.setPos(pos);
			float yaw = p.getYRot() + 180f;
			e.setYRot(yaw);
			if (e instanceof LivingEntity le) {
				le.yBodyRot = yaw;
				le.setYHeadRot(yaw);
				le.walkAnimation.setSpeed(0f);
			}
		}
		CARRIED_AT.keySet().removeIf(id -> {
			Player p = level.getPlayerByUUID(id);
			KryptonianState s = p == null ? null : p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
			return s == null || s.heldId < 0;
		});
	}

	/** v0.18.11: whoever rides in front of his Sonic Uppercut, the same way: at its place by his own position on this client, never through a wall. */
	private static void tickScooped(ClientLevel level, Player p, KryptonianState.Scoop scoop) {
		for (int i = 0; i < scoop.ids().size(); i++) {
			if (!(level.getEntity(scoop.ids().get(i)) instanceof LivingEntity e) || e == Minecraft.getInstance().player || e.distanceTo(p) > 64f) {
				continue;
			}
			e.setPos(SonicUppercut.slide(e, SonicUppercut.spot(p, e, i, scoop.dir())));
			e.setDeltaMovement(Vec3.ZERO);
			e.walkAnimation.setSpeed(0f);
		}
	}

	// ================================================================== blends (every player in view)

	private static final FistsForwardFlight FLIGHT = new FistsForwardFlight(Kryptonian::isFlying);
	/** Per player {prev, now}, 0..1: how far into a held move he is. Client-only, keyed by UUID (no worlds or entities held). */
	private static final Map<UUID, float[]> BREATH = new HashMap<>(), HEAT = new HashMap<>(), CARRY = new HashMap<>(), CHARGE = new HashMap<>(),
			LUNGE = new HashMap<>(), LUNGE_PITCH = new HashMap<>();
	/** Whose charge blend is a punch (the blend outlives the key by a moment). */
	private static final java.util.Set<UUID> WOUND = new java.util.HashSet<>();
	private static final Map<UUID, Vec3> CARRIED_AT = new HashMap<>();
	private static final float HELD_TICKS = 3f;

	public static void clear() {
		FLIGHT.clear();
		BREATH.clear();
		HEAT.clear();
		CARRY.clear();
		CHARGE.clear();
		LUNGE.clear();
		LUNGE_PITCH.clear();
		WOUND.clear();
		CARRIED_AT.clear();
	}

	/** Once a client tick ({@code KryptonianClient}). */
	public static void clientTick(ClientLevel level) {
		if (level == null) {
			clear();
			return;
		}
		FLIGHT.tick(level);
		tickHeld(BREATH, level, p -> {
			KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
			return s != null && s.hasPower && s.breathing;
		});
		tickHeld(HEAT, level, Kryptonian::heatVisionActive);
		tickHeld(CARRY, level, p -> {
			KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
			return s != null && s.hasPower && s.heldId >= 0;
		});
		tickHeld(CHARGE, level, p -> {
			KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
			boolean on = s != null && s.hasPower && s.chargeKind == KryptonianState.CHARGE_PUNCH;
			if (on) {
				WOUND.add(p.getUUID());
			}
			return on;
		});
		WOUND.removeIf(id -> !CHARGE.containsKey(id));
		tickHeld(LUNGE, level, KryptonianPose::lunging);
		tickLunge(level);
		tickCarried(level);
	}

	private static void tickHeld(Map<UUID, float[]> map, ClientLevel level, Predicate<Player> on) {
		map.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (Player p : level.players()) {
			boolean now = on.test(p);
			float[] v = now ? map.computeIfAbsent(p.getUUID(), k -> new float[2]) : map.get(p.getUUID());
			if (v == null) {
				continue;
			}
			v[0] = v[1];
			v[1] = Mth.clamp(v[1] + (now ? 1f : -1f) / HELD_TICKS, 0f, 1f);
			if (v[0] <= 0f && v[1] <= 0f) {
				map.remove(p.getUUID());
			}
		}
	}

	private static float held(Map<UUID, float[]> map, Player p, float partial) {
		float[] v = map.get(p.getUUID());
		if (v == null) {
			return 0f;
		}
		float t = Mth.lerp(partial, v[0], v[1]);
		return t * t * (3f - 2f * t);
	}

	/** 0..1, eased: how far into the sprint-flight pose he is. */
	public static float sprintFlight(Player p, float partial) {
		return FLIGHT.weight(p, partial);
	}

	/** 0..1, eased: how far Heat Vision has lowered his first-person hand out of view. */
	public static float heatHands(Player p, float partial) {
		return held(HEAT, p, partial);
	}

	/** 0..1: how much a move owns his hands right now (the first-person flight fists give way to it). */
	public static float moveWeight(Player p, float partial) {
		KryptonianState s = p.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		if (s == null || !s.hasPower) {
			return 0f;
		}
		float w = held(BREATH, p, partial);
		int length = length(s.animId);
		float age = p.level().getGameTime() - s.animStart + partial;
		if (age >= 0f && age < length) {
			w = Math.max(w, Math.min(1f, age / 3f) * Math.min(1f, (length - age) / 4f));
		}
		return w;
	}

	/** 0..1, eased: how far his hands are round something he carries / his fist is drawn back (first person). */
	public static float carryHands(Player p, float partial) {
		return held(CARRY, p, partial);
	}

	public static float chargeHands(Player p, float partial) {
		return held(CHARGE, p, partial);
	}

	static int length(int animId) {
		return switch (animId) {
			case KryptonianState.ANIM_JAB, KryptonianState.ANIM_CROSS -> 8;
			case KryptonianState.ANIM_HOOK -> 9;
			case KryptonianState.ANIM_UPPERCUT -> 13;
			case KryptonianState.ANIM_CHARGED -> 13;
			case KryptonianState.ANIM_FLY_PUNCH -> 20;
			case KryptonianState.ANIM_PASSES -> 110; // ends early, with the last pass
			case KryptonianState.ANIM_PUMMEL -> 6;
			case KryptonianState.ANIM_CARRY_UP -> 20;
			case KryptonianState.ANIM_CARRY_DOWN -> 64; // ends early: the landing switches to the slam pose
			case KryptonianState.ANIM_GUST -> 12;
			case KryptonianState.ANIM_SWEEP -> KryptonianConfig.SWEEP_TICKS;
			case KryptonianState.ANIM_RIP -> 12;
			case KryptonianState.ANIM_HEAVE -> 10;
			case KryptonianState.ANIM_SONIC_UPPERCUT -> KryptonianConfig.SONIC_MAX_TICKS + 10; // ends early, with the blow
			case KryptonianState.ANIM_PUNCH -> 9;
			case KryptonianState.ANIM_BREATH -> 30;
			case KryptonianState.ANIM_CLAP -> 12;
			case KryptonianState.ANIM_SLAM -> 12;
			case KryptonianState.ANIM_FLARE -> 44;
			case KryptonianState.ANIM_DASH -> 12;
			case KryptonianState.ANIM_THROW -> 9;
			case KryptonianState.ANIM_BARRAGE -> 26;
			case KryptonianState.ANIM_METEOR -> 120; // ends early: the impact switches to the slam pose
			default -> 0;
		};
	}

	/** v0.18.11: blows that must be out at once ease in within a tick or so. */
	private static boolean quick(int animId) {
		return animId >= KryptonianState.ANIM_JAB && animId <= KryptonianState.ANIM_CHARGED || animId == KryptonianState.ANIM_PUMMEL || animId == KryptonianState.ANIM_SONIC_UPPERCUT
				|| animId == KryptonianState.ANIM_GUST || animId == KryptonianState.ANIM_HEAVE;
	}

	private static void pose(net.minecraft.client.model.geom.ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
