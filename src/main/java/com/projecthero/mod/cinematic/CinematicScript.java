package com.projecthero.mod.cinematic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: a scripted cutscene's shared half (client-safe, no server classes): its id, its length, its camera keyframes and where
 * the player's body is at each moment. The server ({@link Cinematics}) holds the player on {@link #body}; the client flies the camera
 * along {@link #camera} and draws the scene's own effects ({@code CinematicClient}, by id). Register each one once with
 * {@link #register}.
 *
 * <p>Times are ticks from the start. The letterbox bars slide in over the first {@link #BARS} ticks and out over the last ones.
 */
public abstract class CinematicScript {
	public static final int BARS = 16;
	private static final Map<String, CinematicScript> ALL = new ConcurrentHashMap<>();

	public final String id;
	public final int length;
	private final List<CameraKey> keys = new ArrayList<>();

	protected CinematicScript(String id, int length) {
		this.id = id;
		this.length = length;
	}

	public static <T extends CinematicScript> T register(T script) {
		ALL.put(script.id, script);
		return script;
	}

	public static CinematicScript byId(String id) {
		return id == null ? null : ALL.get(id);
	}

	/** Adds keyframes (any order). */
	protected final void keys(CameraKey... add) {
		keys.addAll(List.of(add));
		keys.sort(Comparator.comparingInt(CameraKey::tick));
	}

	public final List<CameraKey> keys() {
		return keys;
	}

	/**
	 * The player's body at {@code t}, as an offset from the scene's anchor (the ground under them when it began). {@code extra} is the
	 * free number the scene was started with (the Blue awakening: how high the player was).
	 */
	public abstract Vec3 body(float t, float extra);

	/** {@link #body} for a scene facing {@code yaw} (degrees, Minecraft's): override when the path depends on which way they face. */
	public Vec3 body(float t, float extra, float yaw) {
		return body(t, extra);
	}

	/** v0.18.11: may the people in it skip it (all of them together)? */
	public boolean skippable() {
		return false;
	}

	/** Where the camera looks around at {@code t} (default: the body). Offsets from the anchor, like {@link #body}. */
	public Vec3 focus(float t, float extra, float yaw) {
		return body(t, extra, yaw);
	}

	/** The camera at {@code t}: eased between the keyframes around it, or jumped at a cut. */
	public final CameraKey camera(float t) {
		if (keys.isEmpty()) {
			return CameraKey.wide(0, 0f);
		}
		CameraKey prev = keys.get(0);
		if (t <= prev.tick()) {
			return prev;
		}
		for (int i = 1; i < keys.size(); i++) {
			CameraKey next = keys.get(i);
			if (t < next.tick()) {
				if (next.jump()) {
					return prev;
				}
				double k = (t - prev.tick()) / (double) Math.max(1, next.tick() - prev.tick());
				return CameraKey.lerp(prev, next, smooth(k));
			}
			prev = next;
		}
		return prev;
	}

	/** 0..1: how far the letterbox bars are in. */
	public final float bars(float t) {
		return (float) Math.min(smooth(t / BARS), smooth((length - t) / BARS));
	}

	public static double smooth(double k) {
		k = Math.max(0.0, Math.min(1.0, k));
		return k * k * (3.0 - 2.0 * k);
	}

	/** 0..1 across {@code a..b}, eased. */
	public static float ramp(float t, float a, float b) {
		return (float) smooth((t - a) / (b - a));
	}

	/** 1 inside {@code a..b}, easing in over {@code fade} ticks before and out over {@code fade} after. */
	public static float window(float t, float a, float b, float fade) {
		return Math.min(ramp(t, a - fade, a), 1f - ramp(t, b, b + fade));
	}
}
