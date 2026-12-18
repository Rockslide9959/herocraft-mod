package com.projecthero.mod.doctordoom;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7, rebuilt v0.18.8: Doctor Doom's cutscenes -- one per moment (see {@code docs/DOCTOR_DOOM_DESIGN.md} 3.3). Each is anchored at
 * a watching player, facing Doom, with the camera framing <b>him</b>: the scene's {@code extra} packs his flat distance and his height
 * over the player ({@link #pack}). The player is held and can't be hurt (the shared cinematic system); Doom is untouchable and
 * still for the same length ({@link DoctorDoomEntity#transitionLength}). The title cards and sky tints are the client's
 * ({@code DoomSceneFx}, by script id).
 */
public final class DoomCinematics {
	public static final double WATCH = 64.0;

	/** A Doom scene: the body stays put, the focus is Doom. */
	private static class Scene extends CinematicScript {
		Scene(String id, int length, CameraKey... keys) {
			super(id, length);
			keys(keys);
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			double a = Math.toRadians(yaw);
			double flat = flat(extra), dy = rise(extra);
			return new Vec3(-Math.sin(a) * flat, 1.6 + dy, Math.cos(a) * flat);
		}
	}

	/** He steps out of the Great Rift (or into his Throne World): low angle looking up, close on the mask, wide. */
	public static final CinematicScript ARRIVE = CinematicScript.register(new Scene("doom_arrive", 80,
			CameraKey.at(0, 7.0, -0.8, 160f, 2.6).fov(-8f), CameraKey.at(28, 5.5, -0.6, 175f, 2.4).shake(0.15f),
			CameraKey.at(29, 2.6, 1.9, 185f, 2.1).cut(), CameraKey.at(55, 2.2, 1.9, 178f, 2.1).fov(-12f),
			CameraKey.at(56, 13.0, 4.5, 140f, 1.6).cut().shake(0.3f), CameraKey.at(80, 15.0, 5.0, 128f, 1.6)));

	/** Into Sorcery: a slow orbit while rune circles rise round him, ending close on the hood. */
	public static final CinematicScript PHASE2 = CinematicScript.register(new Scene("doom_phase2", DoomTuning.TRANSITION_TICKS,
			CameraKey.at(0, 8.0, 1.0, 120f, 1.6), CameraKey.at(40, 7.0, 2.0, 200f, 1.8).shake(0.05f), CameraKey.at(41, 3.0, 1.8, 175f, 2.2).cut(),
			CameraKey.at(DoomTuning.TRANSITION_TICKS, 2.6, 1.9, 185f, 2.2).fov(-10f)));

	/** Into the Multiverse: pull back wide as the rifts tear open either side and the Council of Dooms arrives. */
	public static final CinematicScript PHASE3 = CinematicScript.register(new Scene("doom_phase3", DoomTuning.TRANSITION_TICKS,
			CameraKey.at(0, 3.2, 1.6, 180f, 2.0), CameraKey.at(20, 4.0, 1.8, 185f, 2.0).shake(0.1f), CameraKey.at(21, 14.0, 5.0, 170f, 1.4).cut(),
			CameraKey.at(DoomTuning.TRANSITION_TICKS, 20.0, 7.0, 150f, 1.2).shake(0.2f).fov(10f)));

	/** Into Fury: close on the mask as it cracks (a hard shake at 1.5 s), then a cut wide. */
	public static final CinematicScript PHASE4 = CinematicScript.register(new Scene("doom_phase4", DoomTuning.TRANSITION_TICKS,
			CameraKey.at(0, 2.4, 1.9, 180f, 2.15).fov(-10f), CameraKey.at(29, 2.0, 1.9, 182f, 2.15).fov(-14f),
			CameraKey.at(30, 2.0, 1.9, 182f, 2.15).cut().shake(0.9f).fov(-14f), CameraKey.at(50, 2.2, 1.9, 178f, 2.1).shake(0.3f),
			CameraKey.at(51, 10.0, 2.5, 140f, 1.6).cut().shake(0.25f), CameraKey.at(DoomTuning.TRANSITION_TICKS, 11.0, 3.0, 130f, 1.6)));

	/** Into God Emperor: a crane up through the pillar of gold light, a white flash, then a low angle on the God Emperor. */
	public static final CinematicScript PHASE5 = CinematicScript.register(new Scene("doom_phase5", DoomTuning.ASCEND_TICKS,
			CameraKey.at(0, 9.0, 0.5, 150f, 1.6), CameraKey.at(68, 12.0, 9.0, 200f, 4.0).shake(0.25f),
			CameraKey.at(70, 12.0, 9.0, 200f, 4.0).shake(1.0f), CameraKey.at(71, 6.0, -0.8, 180f, 4.5).cut().fov(-8f),
			CameraKey.at(DoomTuning.ASCEND_TICKS, 5.0, -0.6, 175f, 4.6).fov(-14f)));

	/** The fall: the focus sinks with him from where he was to the ground over the first 30 ticks. */
	private static final class FallScene extends Scene {
		FallScene(String id, int length, CameraKey... keys) {
			super(id, length, keys);
		}

		@Override
		public Vec3 focus(float t, float extra, float yaw) {
			Vec3 f = super.focus(t, extra, yaw);
			double k = Math.min(1.0, Math.max(0.0, t / 30.0));
			return new Vec3(f.x, 1.0 + (f.y - 1.0) * (1.0 - k), f.z);
		}
	}

	/** He falls: close on him sinking, the mask's glow dying, then a slow pull back. */
	public static final CinematicScript FALL = CinematicScript.register(new FallScene("doom_fall", DoomTuning.FALL_TICKS,
			CameraKey.at(0, 4.0, 1.5, 165f, 1.8), CameraKey.at(40, 2.6, 1.2, 180f, 1.5).shake(0.1f), CameraKey.at(41, 2.6, 1.2, 180f, 1.5).shake(0.6f),
			CameraKey.at(60, 3.0, 1.0, 185f, 1.2), CameraKey.at(DoomTuning.FALL_TICKS, 10.0, 4.0, 150f, 0.8)));

	private DoomCinematics() {
	}

	public static void initialize() {
		// the static fields register the scripts
	}

	/** The scene for the change into {@code next}. */
	public static CinematicScript forPhase(int next) {
		return switch (next) {
			case 2 -> PHASE2;
			case 3 -> PHASE3;
			case 4 -> PHASE4;
			default -> PHASE5;
		};
	}

	/** Plays the phase cutscene for everyone watching {@code doom}. */
	public static void phase(ServerLevel level, DoctorDoomEntity doom, int next) {
		play(level, doom, forPhase(next));
	}

	/** Plays {@code script} for every player within {@link #WATCH} of {@code doom}, framed on him. */
	public static void play(ServerLevel level, DoctorDoomEntity doom, CinematicScript script) {
		for (ServerPlayer p : level.players()) {
			double d = p.distanceTo(doom);
			if (d > WATCH || p.isSpectator() || !p.isAlive()) {
				continue;
			}
			Vec3 anchor = p.position();
			Vec3 to = doom.position().subtract(anchor);
			float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x))) - 90f;
			double flat = Math.sqrt(to.x * to.x + to.z * to.z);
			Cinematics.play(p, script, anchor, yaw, anchor.add(to), pack(flat, to.y), new int[] { doom.getId() }, null);
		}
	}

	/** {@code extra} for a Doom scene: his flat distance (to 1/100 block) and his height over the player (whole blocks, -60..60). */
	public static float pack(double flat, double dy) {
		int k = (int) Math.round(Math.max(-60, Math.min(60, dy))) + 64;
		return (float) (k * 1000.0 + Math.min(999.0, Math.max(0.0, flat)));
	}

	public static double flat(float extra) {
		int k = (int) Math.floor(extra / 1000.0);
		return extra - k * 1000.0;
	}

	public static double rise(float extra) {
		int k = (int) Math.floor(extra / 1000.0);
		return k == 0 ? 0.0 : k - 64; // an old (unpacked) extra: level with the player
	}
}
