package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.ScenePose.v;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: how Doom sits on his throne (exactly the approved picture: leaning far back, a loose fist at his chin, one leg stretched out) and gets up. */
final class ThronePose {
	/** The throne's own origin in the castle's coordinates, and how high its foot board is. */
	static final Vec3 ORIGIN = new Vec3(120.5, 72.4, 88.7);
	private static final float FOOT = .42f;
	private static final ScenePose SITS = ScenePose.REST.arms(v(.9, -.3, 1), v(-.8, -1, .42)).legs(v(.62, -.2, .75), v(-.6, -.02, .8)).body(0, -.44, 0).head(-.24, .24, .03),
			LEANS = ScenePose.REST.arms(v(.62, -.72, -.1), v(-.62, -.72, -.1)).legs(v(.4, -.62, .66), v(-.4, -.62, .66)).body(0, .55, 0).head(.3, 0, 0),
			STANDS = ScenePose.REST.arms(v(.62, -.8, .25), v(-.62, -.8, .25)).legs(v(.22, -1, .06), v(-.22, -1, .06)).head(-.1, 0, 0);
	/** Forearm and lower leg, right then left, of each. */
	private static final float[][][] MORE = { { v(-.1, 1, .3), v(.42, -.5, .9), v(.36, -.62, .78), v(-.12, -1, .1) }, { v(.12, -.9, .45), v(-.12, -.9, .45), v(.05, -.9, -.42), v(-.05, -.9, -.42) },
			{ v(.55, -.7, .6), v(-.55, -.7, .6), v(.12, -1, -.05), v(-.12, -1, -.05) } };

	private ThronePose() {
	}

	/** Poses {@code f} on the throne at {@code o}; {@code r} 0 sitting to 1 standing. Returns where his feet are. */
	static Vec3 place(SceneFigure f, Vec3 o, float r) {
		float u = ease(Hex.clamp(r / .5f)), w = ease(Hex.clamp((r - .5f) / .5f));
		int a = r < .5f ? 0 : 1;
		float k = r < .5f ? u : w;
		f.elbows(Hex.mix(MORE[a][0], MORE[a + 1][0], k), Hex.mix(MORE[a][1], MORE[a + 1][1], k));
		f.shins(Hex.mix(MORE[a][2], MORE[a + 1][2], k), Hex.mix(MORE[a][3], MORE[a + 1][3], k), 1);
		f.seat(r < .35f ? o : null);
		return o.add(0, FOOT, Mth.lerp(u, .44, Mth.lerp(w, .42, .72)));
	}

	static ScenePose pose(float r, float headUp, float headLeft, float headTilt, float breath) {
		ScenePose sits = SITS.body(0, SITS.bend() + breath, 0).head(SITS.head()[0] + headUp, SITS.head()[1] + headLeft, SITS.head()[2] + headTilt);
		return r < .5f ? ScenePose.mix(sits, LEANS, ease(Hex.clamp(r / .5f))) : ScenePose.mix(LEANS, STANDS, ease(Hex.clamp((r - .5f) / .5f)));
	}

	private static float ease(float u) {
		return u * u * (3 - 2 * u);
	}
}
