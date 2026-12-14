package com.projecthero.mod.doctordoom;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the short cutscene at each of Doom's phase changes (3.5 s). Anchored at each watching player, facing Doom; the camera
 * swings round to frame him while he speaks his line (chat), then cuts back. Players take no damage during it, and Doom is
 * untouchable for the same {@link DoomTuning#TRANSITION_TICKS}.
 */
public final class DoomCinematics {
	public static final double WATCH = 64.0;

	/** {@code extra} = the distance to Doom; the body stays put, the focus sits on him. */
	public static final CinematicScript PHASE = CinematicScript.register(new CinematicScript("doom_phase", DoomTuning.TRANSITION_TICKS) {
		{
			keys(CameraKey.at(0, 7.0, 1.2, 150f, 1.6), CameraKey.at(24, 5.5, 0.6, 170f, 1.8).shake(0.1f), CameraKey.at(25, 3.6, 0.2, 200f, 2.0).cut(),
					CameraKey.at(52, 3.2, 0.3, 190f, 2.1).shake(0.2f), CameraKey.at(53, 11.0, 3.0, 140f, 1.4).cut().shake(0.35f),
					CameraKey.at(DoomTuning.TRANSITION_TICKS, 12.0, 3.4, 130f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			double a = Math.toRadians(yaw);
			return new Vec3(-Math.sin(a) * extra, 1.6, Math.cos(a) * extra);
		}
	});

	private DoomCinematics() {
	}

	public static void initialize() {
		// the static field registers the script
	}

	/** Plays the phase cutscene for everyone watching {@code doom}. */
	public static void phase(ServerLevel level, DoctorDoomEntity doom, int next) {
		for (ServerPlayer p : level.players()) {
			double d = p.distanceTo(doom);
			if (d > WATCH || p.isSpectator() || !p.isAlive()) {
				continue;
			}
			Vec3 anchor = p.position();
			Vec3 to = doom.position().subtract(anchor);
			float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x))) - 90f;
			double flat = Math.sqrt(to.x * to.x + to.z * to.z);
			Cinematics.play(p, PHASE, anchor, yaw, anchor.add(to), (float) flat, new int[] { doom.getId() }, null);
		}
	}
}
