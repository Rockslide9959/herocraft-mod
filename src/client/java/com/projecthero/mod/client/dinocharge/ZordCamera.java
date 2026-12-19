package com.projecthero.mod.client.dinocharge;

import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8 (user: "fix the megazord camera"): the giant-mech chase camera.
 *
 * <p>The cause: every seat of the Megazord is inside its model (the pilot at 14 blocks up in the chest, the others in the
 * shoulders and head), and the camera started at the rider's eyes. In first person the screen was the inside of the chest
 * crests and the head box (fully grey when the eyes were inside a part), and vanilla's F5 camera, 4 blocks back from the
 * eyes, was still inside the 19.5-block mech.
 *
 * <p>Now: while aboard, the view is switched to third person (restored when you get off; F5 still flips between behind and
 * in front). The camera hangs off a pivot at the Megazord's shoulders, {@link #MZ_DISTANCE} blocks back along the look
 * direction, a little up and over the right shoulder, so the whole mech and what it is fighting are in frame. It pulls in on
 * terrain like vanilla's (eight-corner block ray), eases back out instead of popping, and if a wall pulls it in so close
 * that it would sit inside the mech's back, the Megazord is not drawn for you ({@link #hideMech}) rather than filling the
 * screen with its insides. Every rider gets the same camera (pilot and passengers alike), from the mech's own position.
 *
 * <p>Single Zords had the same problem at their own scale (in first person the T-Rex's head box filled the middle of the
 * screen; vanilla's F5 sat in its back), so riding one gets the same switch and the same chase camera, scaled to the Zord.
 */
public final class ZordCamera {
	private ZordCamera() {
	}

	/** Megazord: how far back, how high the pivot (blocks above its feet), how far up and right of the pivot. */
	public static final float MZ_DISTANCE = 20.0f;
	static final float MZ_PIVOT = 14.0f;
	static final float MZ_RISE = 2.5f;
	static final float MZ_SIDE = 3.0f;
	/** Closer than this (a wall right behind you), the camera would be inside the mech: it is hidden instead. */
	static final float MZ_HIDE_BELOW = 6.5f;
	/** The pitch used to place the camera (not to aim it): looking up never sinks it into the mech's legs or the ground. */
	static final float MIN_PLACE_PITCH = -20f, MAX_PLACE_PITCH = 40f;

	private static CameraType savedCamera;
	private static float smoothed = -1f;
	private static long lastFrame;
	private static boolean hide;

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(ZordCamera::tick);
	}

	/** Into third person while aboard the Megazord or a Zord; back to what you had when you get off. */
	private static void tick(Minecraft mc) {
		boolean aboard = mc.player != null && mc.getCameraEntity() == mc.player
				&& (mc.player.getVehicle() instanceof MegazordEntity || mc.player.getVehicle() instanceof ZordEntity);
		if (aboard) {
			if (savedCamera == null) {
				savedCamera = mc.options.getCameraType();
			}
			if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		} else {
			if (savedCamera != null) {
				mc.options.setCameraType(savedCamera);
				savedCamera = null;
			}
			hide = false;
			smoothed = -1f;
		}
	}

	/** True when the local camera is so close to this Megazord (a wall behind it) that drawing it would fill the screen. */
	public static boolean hideMech(MegazordEntity mz) {
		Minecraft mc = Minecraft.getInstance();
		return hide && mc.player != null && mc.player.getVehicle() == mz;
	}

	/**
	 * The chase camera's position for a rider of a Megazord or (in F5) a Zord, or null to leave the camera alone. Rotation stays
	 * the vanilla one (the rider's look; reversed in the front view), so the view turns with the mouse exactly as usual.
	 */
	public static Vec3 position(BlockGetter level, Entity entity, boolean detached, boolean front, float yRot, float xRot, float partial) {
		if (entity == null || !detached) {
			hide = false;
			return null;
		}
		Entity v = entity.getVehicle();
		float dist, pivotH, rise, side;
		boolean mech = v instanceof MegazordEntity;
		if (mech) {
			dist = MZ_DISTANCE;
			pivotH = MZ_PIVOT;
			rise = MZ_RISE;
			side = front ? 0f : MZ_SIDE;
		} else if (v instanceof ZordEntity z) {
			float h = z.getBbHeight();
			dist = Math.max(7f, h * 1.7f);
			pivotH = h * 0.9f;
			rise = 1.0f;
			side = 0f;
		} else {
			hide = false;
			return null;
		}
		Vec3 pivot = v.getPosition(partial).add(0, pivotH, 0);
		float yaw = yRot * Mth.DEG_TO_RAD;
		float pitch = Mth.clamp(xRot, MIN_PLACE_PITCH, MAX_PLACE_PITCH) * Mth.DEG_TO_RAD;
		// the camera's forward, as Camera does it (yaw 0 looks south, +z)
		Vec3 fwd = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
		Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		// up and over the shoulder first (clipped, so a low ceiling or a wall to the side doesn't push it through)
		Vec3 shoulder = pivot.add(0, rise, 0).add(right.scale(side));
		shoulder = clip(level, entity, pivot, shoulder);
		// then back along the look
		float want = maxZoom(level, entity, shoulder, fwd, dist);
		long now = System.nanoTime();
		float dt = lastFrame == 0 ? 0f : Math.min(0.25f, (now - lastFrame) / 1.0e9f);
		lastFrame = now;
		if (smoothed < 0f || want < smoothed) {
			smoothed = want; // pull in at once (never through a block)
		} else {
			smoothed = Math.min(want, smoothed + (want - smoothed) * Math.min(1f, dt * 4f)); // ease back out
		}
		hide = mech && smoothed < MZ_HIDE_BELOW;
		return shoulder.subtract(fwd.scale(smoothed));
	}

	/** From a to b, stopping 0.3 short of the first block in the way. */
	private static Vec3 clip(BlockGetter level, Entity entity, Vec3 a, Vec3 b) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		if (len < 1.0e-4) {
			return b;
		}
		float f = maxZoom(level, entity, a, d.scale(-1.0 / len), (float) len);
		return a.add(d.scale(f / len));
	}

	/** Vanilla's Camera.getMaxZoom: eight corner rays from {@code from} backwards along {@code fwd}, against blocks only. */
	private static float maxZoom(BlockGetter level, Entity entity, Vec3 from, Vec3 fwd, float dist) {
		float best = dist;
		for (int i = 0; i < 8; i++) {
			float ox = ((i & 1) * 2 - 1) * 0.1f;
			float oy = ((i >> 1 & 1) * 2 - 1) * 0.1f;
			float oz = ((i >> 2 & 1) * 2 - 1) * 0.1f;
			Vec3 a = from.add(ox, oy, oz);
			Vec3 b = a.subtract(fwd.scale(best));
			HitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
			if (hit.getType() != HitResult.Type.MISS) {
				float d = (float) hit.getLocation().distanceTo(a);
				if (d < best) {
					best = d;
				}
			}
		}
		return Math.max(0f, best - 0.3f);
	}
}
