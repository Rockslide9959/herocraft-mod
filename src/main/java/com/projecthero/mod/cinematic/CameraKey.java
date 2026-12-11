package com.projecthero.mod.cinematic;

/**
 * v0.18.5: one camera keyframe of a {@link CinematicScript}, placed around the scene's <b>focus</b> (the player, or a point the
 * script names). The camera sits {@code dist} blocks away along {@code yaw} degrees from the scene's facing (0 = in front of the
 * player, looking back at them; 90 = their left side), {@code height} blocks above the focus, and looks at a point
 * {@code look} blocks above the focus. Between two keys the camera eases (smoothstep); a key made with {@link #cut} jumps straight to it.
 *
 * <p>The common shots are the static helpers: {@link #wide}, {@link #low} (low angle, looking up), {@link #close}, and a pull back is
 * a close key followed by a wide one. {@code shake} is how hard the view trembles (0 = still, 1 = hard), {@code fov} a change to the
 * player's field of view in degrees (0 = theirs).
 */
public record CameraKey(int tick, double dist, double height, float yaw, double look, float shake, float fov, boolean jump) {
	public static CameraKey at(int tick, double dist, double height, float yaw, double look) {
		return new CameraKey(tick, dist, height, yaw, look, 0f, 0f, false);
	}

	/** Wide: far out, a little above. */
	public static CameraKey wide(int tick, float yaw) {
		return at(tick, 14.0, 4.0, yaw, 1.2);
	}

	/** Low angle, looking up at the focus (and the sky above it). */
	public static CameraKey low(int tick, float yaw) {
		return at(tick, 6.0, -0.6, yaw, 3.5);
	}

	/** Close up on the face. */
	public static CameraKey close(int tick, float yaw) {
		return at(tick, 2.4, 1.6, yaw, 1.55);
	}

	public CameraKey cut() {
		return new CameraKey(tick, dist, height, yaw, look, shake, fov, true);
	}

	public CameraKey shake(float amount) {
		return new CameraKey(tick, dist, height, yaw, look, amount, fov, jump);
	}

	public CameraKey fov(float degrees) {
		return new CameraKey(tick, dist, height, yaw, look, shake, degrees, jump);
	}

	/** The camera between {@code a} and {@code b} ({@code k} 0..1, already eased). */
	static CameraKey lerp(CameraKey a, CameraKey b, double k) {
		float dy = b.yaw - a.yaw;
		return new CameraKey(a.tick, a.dist + (b.dist - a.dist) * k, a.height + (b.height - a.height) * k, (float) (a.yaw + dy * k),
				a.look + (b.look - a.look) * k, (float) (a.shake + (b.shake - a.shake) * k), (float) (a.fov + (b.fov - a.fov) * k), false);
	}
}
