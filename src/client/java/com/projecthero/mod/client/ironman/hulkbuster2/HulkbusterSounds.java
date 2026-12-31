package com.projecthero.mod.client.ironman.hulkbuster2;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: what each of the suit-up's sound slots plays, at the piece that makes it: the Hulkbuster's own sounds from
 * the user's film reel ({@link IronManSuitUpSounds}). Coming off, the same slots play in reverse with the sounds of letting go.
 */
final class HulkbusterSounds {
	private HulkbusterSounds() {
	}

	/** One slot: the sound going on, the one coming off, volume, pitch, and how long (clip ticks) before the slot it must start. */
	private record Voice(SoundEvent on, SoundEvent off, float volume, float pitch, float lead) {
		Voice(SoundEvent on, SoundEvent off, float volume, float pitch) {
			this(on, off, volume, pitch, 0f);
		}
	}

	private static Voice voice(String slot) {
		return switch (slot) {
			case "pod_arrive" -> new Voice(IronManSuitUpSounds.HB_FLY, IronManSuitUpSounds.HB_FLY, 1f, 1f);
			case "pod_leave" -> new Voice(IronManSuitUpSounds.HB_FLY, IronManSuitUpSounds.HB_FLY, 0.9f, 0.85f);
			case "boot_slam" -> new Voice(IronManSuitUpSounds.HB_SLAM, IronManSuitUpSounds.HB_FLY, 1f, 1.1f);
			case "frame_rise" -> new Voice(IronManSuitUpSounds.HB_SERVO, IronManSuitUpSounds.HB_SERVO, 1f, 1.25f);
			case "leg_lock" -> new Voice(IronManSuitUpSounds.LOCK_HEAVY, IronManSuitUpSounds.UNLOCK, 1f, 0.95f);
			case "belt_lock", "seat_lock" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 1f, 0.95f);
			case "back_dock" -> new Voice(IronManSuitUpSounds.HB_SLAM, IronManSuitUpSounds.HB_RATCHET, 1f, 0.95f);
			case "cradle_out" -> new Voice(IronManSuitUpSounds.HB_SERVO, IronManSuitUpSounds.HB_SERVO, 0.9f, 1.35f);
			case "clamp" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 0.9f, 1.15f);
			case "lift" -> new Voice(IronManSuitUpSounds.HB_SERVO, IronManSuitUpSounds.HB_SERVO, 1f, 0.95f);
			case "belly_close" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 1f, 1.05f);
			case "chest_close" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 1.1f, 0.85f);
			case "reactor_twist" -> new Voice(IronManSuitUpSounds.HB_RATCHET, IronManSuitUpSounds.HB_RATCHET, 1f, 1f);
			case "arm_dock" -> new Voice(IronManSuitUpSounds.HB_ARM_IN, IronManSuitUpSounds.UNLOCK, 1.1f, 1f, 9f); // it seats 0.4 s in, its three bolts follow
			case "arm_twist" -> new Voice(null, IronManSuitUpSounds.HB_RATCHET, 1f, 1f); // in the arm's own sound
			case "arm_lock" -> new Voice(IronManSuitUpSounds.LOCK_HEAVY, IronManSuitUpSounds.UNLOCK, 0.7f, 0.9f);
			case "shoulder_drop" -> new Voice(IronManSuitUpSounds.HB_LOCK, IronManSuitUpSounds.UNLOCK, 1.1f, 0.8f);
			case "plate_ripple" -> new Voice(IronManSuitUpSounds.RATCHET, IronManSuitUpSounds.RATCHET, 1.1f, 0.85f);
			case "collar" -> new Voice(IronManSuitUpSounds.HB_RATCHET, IronManSuitUpSounds.HB_RATCHET, 0.9f, 1.1f);
			case "helmet_part" -> new Voice(IronManSuitUpSounds.LOCK_HEAVY, IronManSuitUpSounds.UNLOCK, 0.9f, 1.1f);
			case "faceplate" -> new Voice(IronManSuitUpSounds.FACEPLATE_SHUT, IronManSuitUpSounds.FACEPLATE_OPEN, 1.1f, 0.9f);
			case "power_up" -> new Voice(IronManSuitUpSounds.HB_CHARGE, IronManSounds.HUD_OFF, 1.1f, 1f);
			case "fist" -> new Voice(IronManSuitUpSounds.ARM_SERVO, null, 1f, 0.8f);
			case "step" -> new Voice(IronManSuitUpSounds.HB_STEP, null, 1f, 1f);
			case "stamp" -> new Voice(IronManSuitUpSounds.HB_SLAM, null, 1.4f, 0.85f);
			default -> null;
		};
	}

	/** The clip time a slot's sound starts at. */
	static float start(HulkbusterClip.Cue cue, boolean up) {
		Voice v = voice(cue.slot());
		return v == null || !up ? cue.at() : cue.at() - v.lead();
	}

	static void play(AbstractClientPlayer p, HulkbusterBuildView.Watch w, HulkbusterClip.Cue cue, boolean up) {
		play(p.clientLevel, p.position(), w, cue, up);
	}

	static void play(net.minecraft.client.multiplayer.ClientLevel level, Vec3 feet, HulkbusterBuildView.Watch w, HulkbusterClip.Cue cue, boolean up) {
		Voice v = voice(cue.slot());
		SoundEvent s = v == null ? null : up ? v.on() : v.off();
		if (s == null) {
			return;
		}
		HulkbusterClip c = HulkbusterClip.get();
		float[] j = c.joint(w.near(cue.at()), cue.bone());
		boolean sky = j == null || j[1] > 80f; // what is still far up is heard from above, not from out of earshot
		Vec3 at = sky ? new Vec3(0, 8, 0) : HulkbusterBuildView.fromFeet(j, w.build.yaw());
		float pitch = v.pitch() * (w.build.rush() != 0L ? 1.12f : 1f) * (0.97f + level.random.nextFloat() * 0.06f);
		sound(level, feet, at, s, v.volume() * cue.volume() * (up ? 1f : 0.75f), pitch);
		if (up && "helmet_part".equals(cue.slot()) && c.cues.stream().noneMatch(o -> o.slot().equals(cue.slot()) && o.at() < cue.at())) {
			sound(level, feet, at, IronManSuitUpSounds.HB_HELMET, 0.9f, pitch); // the whole helmet; its last clunk is the faceplate's
		} else if (up && "power_up".equals(cue.slot())) {
			sound(level, feet, at, IronManSuitUpSounds.REACTOR_HUM, 0.7f, 0.8f);
		} else if (up && "stamp".equals(cue.slot())) {
			sound(level, feet, at, IronManSounds.POD_LAND, 0.9f, 0.6f);
		}
	}

	/** One slot on its own, at a place in the world (a part being changed). */
	static void play(AbstractClientPlayer p, String slot, Vec3 at, boolean on) {
		Voice v = voice(slot);
		SoundEvent s = v == null ? null : on ? v.on() : v.off();
		if (s != null) {
			sound(p.clientLevel, p.position(), at.subtract(p.position()), s, v.volume(), v.pitch());
		}
	}

	private static void sound(net.minecraft.client.multiplayer.ClientLevel level, Vec3 feet, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playLocalSound(feet.x + at.x, feet.y + at.y, feet.z + at.z, s, SoundSource.PLAYERS, volume, pitch, false);
	}
}
