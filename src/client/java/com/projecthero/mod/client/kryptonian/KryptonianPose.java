package com.projecthero.mod.client.kryptonian;

import com.projecthero.mod.attachment.ModAttachments;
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

		if (s.animId == KryptonianState.ANIM_NONE || player.level() == null) {
			return;
		}
		float age = (player.level().getGameTime() - s.animStart) + partial;
		int length = length(s.animId);
		if (age < 0f || age >= length) {
			return;
		}
		// ease in over the first 3 ticks, out over the last 4
		float w = Math.min(1f, age / 3f) * Math.min(1f, (length - age) / 4f);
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
			default -> {
			}
		}
	}

	// ================================================================== blends (every player in view)

	private static final FistsForwardFlight FLIGHT = new FistsForwardFlight(Kryptonian::isFlying);
	/** Per player {prev, now}, 0..1: how far into a held move he is. Client-only, keyed by UUID (no worlds or entities held). */
	private static final Map<UUID, float[]> BREATH = new HashMap<>(), HEAT = new HashMap<>();
	private static final float HELD_TICKS = 3f;

	public static void clear() {
		FLIGHT.clear();
		BREATH.clear();
		HEAT.clear();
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

	private static int length(int animId) {
		return switch (animId) {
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

	private static void pose(net.minecraft.client.model.geom.ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}
}
