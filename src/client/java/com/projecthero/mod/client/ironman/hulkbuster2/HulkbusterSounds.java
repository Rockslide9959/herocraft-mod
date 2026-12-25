package com.projecthero.mod.client.ironman.hulkbuster2;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Hulkbuster V2: what each of the suit-up's sound slots plays (the mod's own Iron Man sounds), at the piece that makes it. */
final class HulkbusterSounds {
	private HulkbusterSounds() {
	}

	/** One slot: the sound going on, the one coming off, volume and pitch. */
	private record Voice(SoundEvent on, SoundEvent off, float volume, float pitch) {
	}

	private static Voice voice(String slot) {
		return switch (slot) {
			case "pod_arrive" -> new Voice(IronManSounds.THRUSTER, IronManSounds.FLIGHT_BURST, 1.1f, 0.7f);
			case "pod_leave" -> new Voice(IronManSounds.FLIGHT_BURST, IronManSounds.THRUSTER, 0.9f, 0.7f);
			case "boot_slam" -> new Voice(IronManSounds.POD_LAND, IronManSounds.RELEASE, 1.1f, 0.85f);
			case "frame_rise", "cradle_out" -> new Voice(IronManSounds.CASE_UNFOLD, IronManSounds.CASE_UNFOLD, 0.9f, 0.7f);
			case "leg_lock" -> new Voice(IronManSounds.CLAMP, IronManSounds.RELEASE, 0.8f, 0.8f);
			case "belt_lock", "belly_close" -> new Voice(IronManSounds.CLAMP, IronManSounds.RELEASE, 0.9f, 0.7f);
			case "back_dock", "arm_dock" -> new Voice(IronManSounds.CLAP_CLANG, IronManSounds.RELEASE, 1.0f, 0.6f);
			case "clamp" -> new Voice(IronManSounds.CLAMP, IronManSounds.RELEASE, 0.8f, 1.0f);
			case "lift", "plate_ripple" -> new Voice(IronManSounds.SERVO, IronManSounds.SERVO, 1.0f, 0.6f);
			case "seat_lock", "arm_lock" -> new Voice(IronManSounds.CLAMP, IronManSounds.RELEASE, 1.0f, 0.6f);
			case "chest_close" -> new Voice(IronManSounds.CLAP_CLANG, IronManSounds.RELEASE, 0.9f, 0.75f);
			case "reactor_twist", "arm_twist" -> new Voice(IronManSounds.SERVO, IronManSounds.SERVO, 0.9f, 0.8f);
			case "shoulder_drop" -> new Voice(IronManSounds.CLAP_CLANG, IronManSounds.RELEASE, 1.0f, 0.55f);
			case "collar", "helmet_part" -> new Voice(IronManSounds.CLAMP, IronManSounds.RELEASE, 0.7f, 1.15f);
			case "faceplate" -> new Voice(IronManSounds.FACEPLATE_SEAL, IronManSounds.FACEPLATE_OPEN, 1.1f, 0.8f);
			case "power_up" -> new Voice(IronManSounds.POWER_UP, IronManSounds.HUD_OFF, 1.1f, 0.75f);
			case "fist" -> new Voice(IronManSounds.SERVO, null, 0.9f, 0.7f);
			case "step" -> new Voice(IronManSounds.MK1_CLUNK, null, 0.9f, 0.6f);
			case "stamp" -> new Voice(IronManSounds.POD_LAND, null, 1.4f, 0.65f);
			default -> null;
		};
	}

	/** True when that slot has something to play. */
	static boolean has(String slot) {
		return voice(slot) != null;
	}

	static void play(AbstractClientPlayer p, HulkbusterBuildView.Watch w, HulkbusterClip.Cue cue, boolean up) {
		Voice v = voice(cue.slot());
		SoundEvent s = v == null ? null : up ? v.on() : v.off();
		if (s == null) {
			return;
		}
		HulkbusterClip c = HulkbusterClip.get();
		float[] j = c.joint(w.near(cue.at()), cue.bone());
		Vec3 at = j == null || j[1] > 80f ? new Vec3(0, 2, 0) : HulkbusterBuildView.fromFeet(j, w.build.yaw()); // what is still up in the sky is heard from above
		if (j != null && j[1] > 80f) {
			at = at.add(0, 6, 0);
		}
		HulkbusterBuild b = w.build;
		float pitch = v.pitch() * (b.rush() != 0L ? 1.12f : 1f) * (0.97f + p.getRandom().nextFloat() * 0.06f);
		p.clientLevel.playLocalSound(p.getX() + at.x, p.getY() + at.y, p.getZ() + at.z, s, SoundSource.PLAYERS, v.volume() * cue.volume() * (up ? 1f : 0.75f), pitch, false);
		if (up && !b.air() && "boot_slam".equals(cue.slot()) || up && "stamp".equals(cue.slot())) {
			p.clientLevel.playLocalSound(p.getX() + at.x, p.getY() + at.y, p.getZ() + at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 0.5f, false);
		}
	}
}
