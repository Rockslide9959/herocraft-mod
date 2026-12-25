package com.projecthero.mod.client.ironman.hulkbuster1;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Hulkbuster I: which recording each moment of the workshop pod uses. Fewer and quieter than the Hulkbuster V2's. */
final class WorkshopSounds {
	private WorkshopSounds() {
	}

	/** The sound going on, the one coming off (null = none), volume, pitch. */
	private record Voice(SoundEvent on, SoundEvent off, float volume, float pitch) {
	}

	private static Voice voice(String slot) {
		return switch (slot) {
			case "pod_in" -> new Voice(IronManSuitUpSounds.HB_FLY, IronManSuitUpSounds.HB_FLY, 0.75f, 1.1f);
			case "pod_out" -> new Voice(IronManSuitUpSounds.HB_FLY, IronManSuitUpSounds.HB_FLY, 0.6f, 0.95f);
			case "slam" -> new Voice(IronManSuitUpSounds.HB_SLAM, null, 0.8f, 1.05f);
			case "dock" -> new Voice(IronManSuitUpSounds.HB_LOCK, null, 0.6f, 0.9f);
			case "servo" -> new Voice(IronManSuitUpSounds.ARM_SERVO, IronManSuitUpSounds.ARM_SERVO, 0.7f, 0.9f);
			case "clamp" -> new Voice(IronManSuitUpSounds.LOCK, IronManSuitUpSounds.UNLOCK, 0.8f, 0.9f);
			case "lift" -> new Voice(IronManSuitUpSounds.HB_SERVO, IronManSuitUpSounds.HB_SERVO, 0.6f, 1.15f);
			case "lock" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 0.75f, 1.05f);
			case "clank" -> new Voice(IronManSuitUpSounds.LOCK_HEAVY, IronManSuitUpSounds.UNLOCK, 0.6f, 0.95f);
			case "heavy" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 0.95f, 0.85f);
			case "ratchet" -> new Voice(IronManSuitUpSounds.HB_RATCHET, IronManSuitUpSounds.HB_RATCHET, 0.65f, 1.1f);
			case "plate" -> new Voice(IronManSuitUpSounds.LOCK, IronManSuitUpSounds.UNLOCK, 0.6f, 1.1f);
			case "helmet" -> new Voice(IronManSuitUpSounds.HB_HELMET, IronManSuitUpSounds.HB_HELMET, 0.65f, 1.05f);
			case "faceplate" -> new Voice(IronManSuitUpSounds.FACEPLATE_SHUT, IronManSuitUpSounds.FACEPLATE_OPEN, 0.95f, 0.95f);
			case "power" -> new Voice(IronManSuitUpSounds.REACTOR_ON, IronManSounds.HUD_OFF, 0.85f, 0.9f);
			case "release" -> new Voice(IronManSuitUpSounds.UNLOCK, IronManSuitUpSounds.LOCK_HEAVY, 0.8f, 0.8f);
			case "jet" -> new Voice(IronManSuitUpSounds.THRUSTER, IronManSuitUpSounds.THRUSTER, 0.6f, 0.8f);
			case "step" -> new Voice(IronManSuitUpSounds.HB_STEP, IronManSuitUpSounds.HB_STEP, 0.8f, 1f);
			default -> null;
		};
	}

	static void play(WorkshopView.Watch w, WorkshopClip.Cue cue) {
		Voice v = voice(cue.slot());
		SoundEvent s = v == null ? null : w.up() ? v.on() : v.off();
		if (s == null) {
			return;
		}
		Level level = w.pod.level();
		Vec3 at = WorkshopView.world(w, cue.pos());
		float pitch = v.pitch() * (w.pod.rushed() ? 1.12f : 1f) * (0.97f + level.random.nextFloat() * 0.06f);
		level.playLocalSound(at.x, at.y, at.z, s, SoundSource.PLAYERS, v.volume() * cue.volume() * (w.up() ? 1f : 0.75f), pitch, false);
	}
}
