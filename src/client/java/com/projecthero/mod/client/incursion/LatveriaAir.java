package com.projecthero.mod.client.incursion;

import com.projecthero.mod.incursion.latveria.Latveria;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the air of Latveria, after the user's pictures: mist in the valley, white birds over the town and round the castle by day, and in
 * the throne hall the light that falls through the green and gold glass on the dark floor. Only pictures, and only while somebody is there.
 */
public final class LatveriaAir {
	/** The birds' flocks circle over the middles of squares this wide; how many birds. */
	private static final int SQUARE = 112, BIRDS = 7;
	private static final float[] WHITE = { .93f, .95f, .97f }, SHADE = { .66f, .71f, .77f };
	private static final float[] GREEN = { .5f, 1, .3f }, GOLD = { 1, .8f, .3f };
	/** The windows behind his throne: how far from the middle, how wide, their lowest and highest light above the floor, how far it falls. */
	private static final double[][] WINDOWS = { { -25, 2.5, 6, 30, 34 }, { -18, 2.5, 8, 36, 46 }, { -10, 2.2, 31, 42, 58 }, { 0, 3.2, 33, 44, 66 }, { 10, 2.2, 31, 42, 58 }, { 18, 2.5, 8, 36, 46 }, { 25, 2.5, 6, 30, 34 } };

	private static final Hex HEX = new Hex();
	private static float mist;
	private static BlockPos throne;
	private static long seen;

	private LatveriaAir() {
	}

	static void reset() {
		mist = 0;
		throne = null;
	}

	/** Which throne is being looked at: the light belongs to today's hall only. It stands at the height {@code hallframe} gives it; the first castle and Battleworld's have theirs elsewhere. */
	static void throne(BlockPos pos, long time) {
		if (pos.getY() == 173) {
			throne = pos.immutable();
			seen = time;
		}
	}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			reset();
			return;
		}
		BlockPos at = mc.gameRenderer.getMainCamera().getBlockPosition();
		boolean here = level.getBiome(at).is(Latveria.BIOME);
		mist = Mth.clamp(mist + (here ? .02f : -.02f), 0, 1);
	}

	/** 0 to 1: how much of the valley's mist is round the camera; thinner high up. */
	public static float mist(Camera camera) {
		return mist * (1 - .6f * (float) Mth.clamp((camera.getPosition().y - 150) / 80, 0, 1));
	}

	static void render(WorldRenderContext ctx) {
		ClientLevel level = ctx.world();
		boolean hall = throne != null && level.getGameTime() - seen < 5;
		if (mist <= 0 && !hall) {
			return;
		}
		float t = (level.getGameTime() % 72000 + ctx.tickCounter().getGameTimeDeltaPartialTick(false)) / 20f;
		Camera cam = ctx.camera();
		HEX.begin(cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t);
		if (hall) {
			light(HEX, new Vec3(throne.getX() + .5, throne.getY() - 2, throne.getZ()), t);
		}
		float day = level.getSkyDarken(1) * (1 - level.getRainLevel(1));
		if (mist > 0 && day > .45f) {
			birds(HEX, level, cam.getPosition(), t, day);
		}
		HEX.flush(ctx.matrixStack(), ctx.consumers());
	}

	/** Slanting sheets of light, a few behind one another so that they have a body, and a pale pool where each meets the floor. */
	private static void light(Hex h, Vec3 o, float t) {
		for (int i = 0; i < WINDOWS.length; i++) {
			double[] w = WINDOWS[i];
			float[] col = i % 2 == 0 ? GREEN : GOLD;
			float k = .8f + .2f * Mth.sin(t * .35f + i * 1.9f);
			for (int s = 0; s < 4; s++) {
				double q = s / 3.0, high = Mth.lerp(q, w[2], w[3]), far = w[4] * (.55 + .45 * q), wide = w[1] * (1.3 + .25 * s), in = w[0] * .72;
				Vec3 a = o.add(w[0] - w[1], high, -1.5), b = o.add(w[0] + w[1], high, -1.5), c = o.add(in + wide, .05, far), d = o.add(in - wide, .05, far);
				h.light(a, b, c, d, col, 1, .085f * k, .085f * k, .012f, .012f);
			}
			double in = w[0] * .72, near = w[4] * .55, far = w[4], x = w[1] * 1.7;
			Vec3 m = o.add(in, .04, (near + far) / 2);
			for (int sx = -1; sx <= 1; sx += 2) { // brightest in the middle, nothing at its edges
				for (int sz = -1; sz <= 1; sz += 2) {
					h.light(m, m.add(sx * x, 0, 0), m.add(sx * x, 0, sz * (far - near) / 2), m.add(0, 0, sz * (far - near) / 2), col, 1, .2f * k, 0, 0, 0);
				}
			}
		}
	}

	private static void birds(Hex h, ClientLevel level, Vec3 eye, float t, float day) {
		int cx = Mth.floor(eye.x / SQUARE), cz = Mth.floor(eye.z / SQUARE);
		float bright = Mth.clamp((day - .45f) / .3f, 0, 1);
		for (int gx = cx - 1; gx <= cx + 1; gx++) {
			for (int gz = cz - 1; gz <= cz + 1; gz++) {
				BlockPos c = new BlockPos(gx * SQUARE + SQUARE / 2, 100, gz * SQUARE + SQUARE / 2);
				if (Hex.hash(gx, gz, 5) < .25f || !level.isLoaded(c) || !level.getBiome(c).is(Latveria.BIOME)) {
					continue;
				}
				double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getX(), c.getZ()) + 26 + 16 * Hex.hash(gx, gz, 6);
				for (int i = 0; i < BIRDS; i++) {
					bird(h, new Vec3(c.getX(), y, c.getZ()), t, i, gx * 31 + gz, bright);
				}
			}
		}
	}

	private static void bird(Hex h, Vec3 middle, float t, int i, int flock, float a) {
		double r = 16 + 13 * Hex.hash(i, flock, 1), turn = (Hex.hash(flock, 2, 2) < .5f ? -1 : 1) * 6.5 / r, ph = i * .55 + Hex.hash(i, flock, 3) * 1.4 + t * turn;
		Vec3 at = middle.add(Math.cos(ph) * r, 3 * Math.sin(t * .4 + i * 1.7) + 5 * Hex.hash(i, flock, 4), Math.sin(ph) * r);
		Vec3 ahead = new Vec3(-Math.sin(ph), 0, Math.cos(ph)).scale(Math.signum(turn)), side = new Vec3(-ahead.z, 0, ahead.x);
		float glide = Mth.clamp(Mth.sin(t * .7f + i * 2.1f) * 3, 0, 1); // sometimes they only sail
		double beat = Mth.lerp(glide, Math.sin(t * 9 + i * 2.3) * .55, .16);
		Vec3 nose = at.add(ahead.scale(.42)), tail = at.subtract(ahead.scale(.5));
		h.paint(nose.add(side.scale(.07)), nose.subtract(side.scale(.07)), tail.subtract(side.scale(.13)), tail.add(side.scale(.13)), WHITE, a, a, a, a);
		for (int s = -1; s <= 1; s += 2) {
			Vec3 elbow = at.add(side.scale(s * .5)).add(0, .5 * beat, 0), tip = at.add(side.scale(s * 1.05)).add(0, beat * 1.35, 0).subtract(ahead.scale(.25));
			h.paint(at.add(ahead.scale(.22)), elbow.add(ahead.scale(.2)), elbow.subtract(ahead.scale(.16)), at.subtract(ahead.scale(.2)), WHITE, a, a, a, a);
			h.paint(elbow.add(ahead.scale(.2)), tip, tip, elbow.subtract(ahead.scale(.16)), SHADE, a, a, a, a);
		}
	}
}
