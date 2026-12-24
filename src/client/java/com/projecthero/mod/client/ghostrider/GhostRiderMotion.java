package com.projecthero.mod.client.ghostrider;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: where Ghost Rider's chain points at each moment of a move. The pose turns the arm by it, the renderer bends the chain by it
 * (each link a little later than the one before), so hand and chain always agree. Angles in radians; yaw right-positive from his facing.
 */
final class GhostRiderMotion {
	private GhostRiderMotion() {
	}

	static GhostRiderState state(Player p) {
		GhostRiderState s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
		return s == null || !s.hasPower || p.level() == null ? null : s;
	}

	/** Ticks since the running animation began. */
	static float age(Player p, GhostRiderState s, float partial) {
		return p.level().getGameTime() - s.animStart + partial;
	}

	static int length(int animId) {
		return switch (animId) {
			case GhostRiderState.ANIM_TRANSFORM -> GhostRiderConfig.TRANSFORM_TICKS;
			case GhostRiderState.ANIM_REVERT -> GhostRiderConfig.REVERT_TICKS;
			case GhostRiderState.ANIM_LASH_1, GhostRiderState.ANIM_LASH_2, GhostRiderState.ANIM_LASH_3 -> 11;
			case GhostRiderState.ANIM_RIDE_LASH_RIGHT, GhostRiderState.ANIM_RIDE_LASH_LEFT -> 11;
			case GhostRiderState.ANIM_DRIFT -> GhostRiderConfig.DRIFT_TICKS + 2;
			case GhostRiderState.ANIM_LASH_4 -> 17;
			case GhostRiderState.ANIM_SHOTGUN -> 18;
			case GhostRiderState.ANIM_BREATH_END -> 6;
			case GhostRiderState.ANIM_HOOK -> 9;
			case GhostRiderState.ANIM_HOOK_SLAM -> 12;
			case GhostRiderState.ANIM_HOOK_THROW, GhostRiderState.ANIM_HOOK_ZIP, GhostRiderState.ANIM_CYCLONE_BURST -> 12;
			case GhostRiderState.ANIM_DEFLECT -> 8;
			case GhostRiderState.ANIM_CYCLE_JUMP -> 20;
			case GhostRiderState.ANIM_MARK -> 18;
			case GhostRiderState.ANIM_JUDGEMENT -> 30;
			case GhostRiderState.ANIM_RUSH -> 14;
			case GhostRiderState.ANIM_FIRE_WALK -> 10;
			case GhostRiderState.ANIM_POSSESS -> 16;
			case GhostRiderState.ANIM_SUMMON -> 14;
			default -> 0;
		};
	}

	static boolean lash(int animId) {
		return animId >= GhostRiderState.ANIM_LASH_1 && animId <= GhostRiderState.ANIM_LASH_4 || rideLash(animId);
	}

	/** From the saddle: to the right or the left whichever hand holds the chain. */
	static boolean rideLash(int animId) {
		return animId == GhostRiderState.ANIM_RIDE_LASH_RIGHT || animId == GhostRiderState.ANIM_RIDE_LASH_LEFT;
	}

	static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** The sideways lashes' yaw: 1 sweeps from his chain hand's side across him, 2 comes back. */
	static float lashYaw(int animId, float age) {
		float k = smooth(age / 5f);
		return switch (animId) {
			case GhostRiderState.ANIM_LASH_1 -> Mth.lerp(k, 1.75f, -1.35f);
			case GhostRiderState.ANIM_LASH_2 -> Mth.lerp(k, -1.6f, 1.45f);
			case GhostRiderState.ANIM_RIDE_LASH_RIGHT -> Mth.lerp(k, 0.15f, 2.35f);
			case GhostRiderState.ANIM_RIDE_LASH_LEFT -> Mth.lerp(k, -0.15f, -2.35f);
			default -> 0f;
		};
	}

	/** The overhead slam's pitch above the horizon: from behind his back, over his head, down onto the ground. */
	static float slamPitch(float age) {
		return Mth.lerp(smooth((age - 1f) / 5f), 2.5f, -0.35f);
	}

	/** How far out the chain is, 0..1: thrown out fast, reeled in at the end. */
	static float reach(int animId, float age) {
		float len = length(animId);
		return smooth(age / 2f) * (1f - smooth((age - (len - 4.5f)) / 4f));
	}

	static float spin(Player p, float partial) {
		return (p.level().getGameTime() % 100000L + partial) * 0.75f;
	}
}
