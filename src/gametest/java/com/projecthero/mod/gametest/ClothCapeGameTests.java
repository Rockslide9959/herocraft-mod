package com.projecthero.mod.gametest;

import com.projecthero.mod.cloth.ClothBody;
import com.projecthero.mod.cloth.ClothFabric;
import com.projecthero.mod.cloth.ClothSim;
import com.projecthero.mod.cloth.ClothSolid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** v0.18.11: the cape cloth ({@code cloth/ClothSim}) stays whole whatever its wearer goes through. Plain numbers, no world needed. */
public class ClothCapeGameTests implements FabricGameTest {
	private static final int[][] GRIDS = { { 11, 14 }, { 7, 9 }, { 5, 7 } };
	/** Longest any link may get against its rest length, in the middle of the worst of it and once calm again. */
	private static final float WILD = 2f, CALM = 1.12f;

	/** Where he is and how he is turned, one frame at a time. */
	private static final class Wearer {
		final ClothBody body = new ClothBody().standing();
		final float[] rot = new float[9];
		final ClothSim sim;
		double x = 100.5, y = 70, z = -3000.5;
		float size = 1f;

		Wearer(int[] grid) {
			sim = new ClothSim(grid[0], grid[1], ClothFabric.MEDIUM, 3f);
		}

		void frame(float yaw, float lean, float dt) {
			// model -> world: turned over (model y is down), leaned, then turned round
			float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cl = (float) Math.cos(lean), sl = (float) Math.sin(lean);
			float[][] turn = { { cy, 0, sy }, { 0, 1, 0 }, { -sy, 0, cy } }, tip = { { 1, 0, 0 }, { 0, cl, -sl }, { 0, sl, cl } };
			float[] flip = { -1, -1, 1 };
			for (int i = 0; i < 3; i++) {
				for (int j = 0; j < 3; j++) {
					float s = 0;
					for (int k = 0; k < 3; k++) {
						s += turn[i][k] * tip[k][j];
					}
					rot[i * 3 + j] = s * flip[j];
				}
			}
			sim.frame(body, rot, x, y, z, size, dt);
		}
	}

	private static void whole(Wearer w, float limit, String when) {
		if (!w.sim.finite()) {
			throw new IllegalStateException("cape cloth not finite: " + when);
		}
		for (int k = 0; k < w.sim.n; k++) {
			float a = w.sim.mx[k], b = w.sim.my[k], c = w.sim.mz[k], d = w.sim.mnx[k] + w.sim.mny[k] + w.sim.mnz[k];
			if (!(Math.abs(a) < 4f && Math.abs(b) < 4f && Math.abs(c) < 4f) || Float.isNaN(d)) {
				throw new IllegalStateException("cape point off the wearer (" + a + ", " + b + ", " + c + "): " + when);
			}
		}
		float s = w.sim.stretch();
		if (!(s <= limit)) {
			throw new IllegalStateException("cape stretched to " + s + ": " + when);
		}
	}

	private static void settle(Wearer w, float yaw, String when) {
		for (int i = 0; i < 240; i++) {
			w.frame(yaw, 0f, 1f / 60);
		}
		whole(w, CALM, when + ", settled");
		// hanging behind him again, hem down
		int hem = w.sim.n - w.sim.cols / 2 - 1;
		if (w.sim.my[hem] < 0.75f || w.sim.mz[hem] < 0.05f) {
			throw new IllegalStateException("cape did not come to rest: hem at y " + w.sim.my[hem] + " z " + w.sim.mz[hem] + ", " + when);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void capeSurvivesTeleportsAndSizeChanges(GameTestHelper helper) {
		for (int[] grid : GRIDS) {
			Wearer w = new Wearer(grid);
			for (int i = 0; i < 200; i++) {
				if (i % 20 == 10) {
					w.x += i % 40 == 10 ? 20_000 : -7.5;
					w.y += i % 40 == 10 ? -200 : 40;
				}
				w.size = i < 80 ? 1f : i < 120 ? 6f : 0.1f;
				w.frame(0f, 0f, 1f / 60);
				whole(w, WILD, "teleport frame " + i);
			}
			settle(w, 0f, "teleports");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void capeSurvivesSpinsAndFlips(GameTestHelper helper) {
		for (int[] grid : GRIDS) {
			for (float rate : new float[] { 6f, 25f, 120f }) {
				Wearer w = new Wearer(grid);
				float yaw = 0f;
				for (int i = 0; i < 180; i++) {
					yaw += rate / 60f;
					w.frame(yaw, i > 90 ? (i - 90) * 0.2f : 0f, 1f / 60);
					whole(w, WILD, "spin at " + rate + " frame " + i);
				}
				settle(w, yaw, "spin at " + rate);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void capeSurvivesAnyFrameRate(GameTestHelper helper) {
		for (int[] grid : GRIDS) {
			for (float dt : new float[] { 1f / 500, 1f / 144, 1f / 30, 1f / 8, 0.5f, 5f }) {
				Wearer w = new Wearer(grid);
				double speed = 0;
				for (int i = 0; i < 120; i++) {
					speed = i % 40 < 25 ? 60 : 0; // boosts and dead stops
					w.z -= speed * dt;
					w.frame(0f, 0f, i % 30 == 29 ? 0f : dt); // now and then paused
					whole(w, WILD, "dt " + dt + " frame " + i);
				}
				settle(w, 0f, "dt " + dt);
			}
		}
		helper.succeed();
	}

	/** The faster he runs the further it lifts, and it never goes through his back. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void capeAnswersSpeed(GameTestHelper helper) {
		float before = 0f;
		for (double speed : new double[] { 0, 4.3, 9, 30 }) {
			Wearer w = new Wearer(GRIDS[0]);
			float out = 0f;
			for (int i = 0; i < 240; i++) {
				w.z -= speed / 60; // model z is behind him, so forward is -z
				w.frame(0f, 0f, 1f / 60);
				if (i >= 120) {
					out += w.sim.mz[w.sim.n - 6] / 120f;
				}
			}
			if (out < before + 0.05f) {
				throw new IllegalStateException("cape at " + speed + " blocks a second hangs " + out + " behind him, slower it was " + before);
			}
			before = out;
			for (int k = 0; k < w.sim.n; k++) {
				if (Math.abs(w.sim.mx[k]) < 0.2f && w.sim.my[k] > 0.1f && w.sim.my[k] < 0.7f && w.sim.mz[k] < 0.1f) {
					throw new IllegalStateException("cape in his back at " + speed + " blocks a second");
				}
			}
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------------------------------------ nothing goes through it

	/** How deep any point, edge or face of the drawn cape may ever be inside him or a block (blocks: about a sixth of a pixel). */
	private static final float CLIP = 0.01f;

	/** Blocks round him, as the game would hand them over: world boxes, and whoever stands near. */
	private static final class Place {
		final List<double[]> boxes = new ArrayList<>();
		double[] other;

		Place block(double x, double y, double z) {
			return box(x, y, z, x + 1, y + 1, z + 1);
		}

		Place box(double... b) {
			boxes.add(b);
			return this;
		}

		void round(Wearer w) {
			int n = 0;
			ClothSolid[] s = w.sim.room(boxes.size() + 1);
			for (double[] b : boxes) {
				double r = 1.8 * w.size;
				if (b[0] < w.x + r && b[3] > w.x - r && b[1] < w.y + r && b[4] > w.y - r && b[2] < w.z + r && b[5] > w.z - r) {
					s[n++].block((float) (b[0] - w.x) / w.size, (float) (b[1] - w.y) / w.size, (float) (b[2] - w.z) / w.size, (float) (b[3] - w.x) / w.size, (float) (b[4] - w.y) / w.size,
							(float) (b[5] - w.z) / w.size);
				}
			}
			if (other != null) {
				s[n++].turned(77, (float) (other[0] - w.x), (float) (other[1] - w.y), (float) (other[2] - w.z), (float) Math.cos(other[3]), (float) Math.sin(other[3]), 0.27f, 0.7f, 0.17f);
			}
			w.sim.aroundCount = n;
		}
	}

	/** The pose of a run at this stride, with one arm thrown forward by {@code punch} (0..1). */
	private static void stride(ClothBody b, float phase, float wide, float punch) {
		b.standing();
		float s = (float) Math.sin(phase) * wide;
		b.limb(ClothBody.RIGHT_ARM, -5, 2, 0, s - 1.6f * punch, 0.3f * punch, 0.08f);
		b.limb(ClothBody.LEFT_ARM, 5, 2, 0, -s, 0f, -0.08f);
		b.limb(ClothBody.RIGHT_LEG, -1.9f, 12, 0, -s, 0f, 0f);
		b.limb(ClothBody.LEFT_LEG, 1.9f, 12, 0, s, 0f, 0f);
		b.legRot[0] = -s;
		b.legRot[1] = s;
	}

	private static void clear(Wearer w, String when, float[] worst) {
		float[] d = w.sim.deepest(3);
		worst[0] = Math.max(worst[0], d[0]);
		worst[1] = Math.max(worst[1], d[1]);
		worst[2]++;
		worst[3] += w.sim.hiddenCount > 0 ? 1 : 0;
		if (d[0] > CLIP || d[1] > CLIP) {
			throw new IllegalStateException("cape inside him by " + d[0] + " (part " + (int) d[2] + ", row " + (int) d[4] + " col " + (int) d[5] + "), inside something else by " + d[1] + " (row " + (int) d[6] + " col " + (int) d[7] + "): " + when);
		}
	}

	/** Runs, punches, spins, jumps, leans and stops at random in the open: never inside his own body. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void capeNeverInsideHim(GameTestHelper helper) {
		float[] worst = new float[4];
		for (int g = 0; g < 2; g++) {
			for (int seed = 0; seed < 3; seed++) {
				Random random = new Random(seed * 31L + g);
				Wearer w = new Wearer(GRIDS[g]);
				float yaw = 0f, turn = 0f, lean = 0f, leanTo = 0f, phase = 0f, punch = 0f, speed = 0f, side = 0f, up = 0f, head = 0f, headTo = 0f;
				for (int i = 0; i < 500; i++) {
					if (random.nextInt(30) == 0) {
						speed = random.nextInt(4) * (random.nextInt(6) == 0 ? 14f : 3f);
						side = random.nextInt(3) == 0 ? random.nextInt(25) - 12 : 0;
						up = random.nextInt(3) == 0 ? random.nextInt(50) - 30 : 0;
						turn = random.nextInt(3) == 0 ? random.nextFloat() * 24 - 12 : 0;
						leanTo = random.nextInt(4) == 0 ? 1.4f : 0f;
						headTo = random.nextFloat() * 2.4f - 1.2f;
					}
					punch = random.nextInt(40) == 0 ? 1f : punch * 0.85f;
					head += (headTo - head) * 0.25f;
					lean += (leanTo - lean) * 0.12f;
					yaw += turn / 60f;
					phase += Math.min(0.3f, speed * 0.03f);
					stride(w.body, phase, Math.min(1.1f, speed * 0.15f), punch);
					w.body.limb(ClothBody.HEAD, 0, 0, 0, head, 0f, 0f);
					float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
					w.x += (side * cos - speed * sin) / 60;
					w.z += (-side * sin - speed * cos) / 60;
					w.y += up / 60;
					w.frame(yaw, lean, 1f / 60);
					clear(w, "grid " + g + " seed " + seed + " frame " + i, worst);
				}
			}
		}
		if (worst[3] > worst[2] * 0.04f) {
			throw new IllegalStateException("part of the cape had to be hidden in " + worst[3] + " of " + worst[2] + " frames");
		}
		helper.succeed();
	}

	/** Backed up, flown and spun into walls, corners, posts, stairs and one-block gaps, and with someone right behind him. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void capeNeverInsideBlocks(GameTestHelper helper) {
		float[] worst = new float[4];
		for (int g = 0; g < 2; g++) {
			for (int scene = 0; scene < 7; scene++) {
				Wearer w = new Wearer(GRIDS[g]);
				Place place = new Place();
				// his feet are 1.5 below the collar; the floor under them
				double x = 0.5, y = 71.5, z = 0.5;
				for (int a = -8; a <= 8; a++) {
					for (int b = -8; b <= 8; b++) {
						place.block(a, 69, b);
					}
				}
				for (int a = -8; a <= 8; a++) {
					for (int h = 70; h < 74; h++) {
						if (scene == 0 || scene == 1 || scene == 4) {
							place.block(a, h, 3); // a wall behind
						}
						if (scene == 1) {
							place.block(3, h, a); // and one at his side
						}
						if (scene == 4) {
							place.block(a, h, 1); // squeezed between two
						}
					}
				}
				if (scene == 2) {
					place.box(0.375, 70, 2.375, 0.625, 71.5, 2.625).box(0.625, 70.75, 2.4375, 3, 70.94, 2.5625);
				}
				if (scene == 3) {
					for (int a = -3; a < 4; a++) {
						place.box(a, 70, 1.5, a + 1, 70.5, 2).box(a, 70, 2, a + 1, 71, 3).box(a, 71, 2.5, a + 1, 71.5, 3);
					}
				}
				float yaw = 0f, phase = 0f;
				Random random = new Random(scene);
				double vz = 0;
				if (scene == 4) {
					z = 2.5;
				}
				for (int i = 0; i < 300; i++) {
					int t = i % 150;
					double speed = t < 40 ? 2.5 : t < 60 ? 0 : t < 100 ? -4 : 0;
					yaw += scene == 5 ? 0f : t > 60 && t < 110 ? 0.12f : 0f;
					vz = scene == 1 && i > 150 ? speed * 8 : speed;
					if (scene != 4) {
						z = Math.max(-2, Math.min(2.7, z + vz / 60)); // his own box stops 0.3 short of the wall
						x = scene == 1 ? Math.min(2.7, x + Math.abs(vz) / 60) : x + (random.nextDouble() - 0.5) * 0.02;
					} else {
						x += Math.sin(i * 0.02) * 0.06;
					}
					if (scene == 6) {
						place.other = new double[] { x, y - 0.8, z + 0.5 - 0.05 * Math.sin(i * 0.1), i * 0.05 };
					}
					phase += 0.2f;
					stride(w.body, phase, speed == 0 ? 0f : 0.7f, 0f);
					w.x = x;
					w.y = y;
					w.z = z;
					place.round(w);
					w.frame(yaw, scene == 5 ? 1.45f : 0f, 1f / 60);
					clear(w, "grid " + g + " scene " + scene + " frame " + i, worst);
				}
			}
		}
		if (worst[3] > worst[2] * 0.02f) {
			throw new IllegalStateException("part of the cape had to be hidden in " + worst[3] + " of " + worst[2] + " frames");
		}
		helper.succeed();
	}
}
