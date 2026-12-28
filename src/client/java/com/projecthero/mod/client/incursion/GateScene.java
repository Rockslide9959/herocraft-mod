package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.n1;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.seg;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.client.incursion.ScenePose.v;
import static com.projecthero.mod.incursion.GateTimes.*;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.incursion.GateTimes;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Incursion's opening scene, as the user approved it in the preview "1. The Gate". Everything is placed in the preview's
 * own numbers: x to the right of the machine, y up, z backwards (its beam goes to -z), in blocks from the machine's foot; {@link Set}
 * turns that into the world. Times are seconds of the preview, see {@link GateTimes}.
 */
public final class GateScene implements CinematicFx {
	public static final ResourceLocation DOOM = ProjectHeroMod.id("textures/entity/incursion/doom.png"), DOOM_CAPE = ProjectHeroMod.id("textures/entity/incursion/doom_cape.png");
	/** When each camera begins. */
	private static final float[] CUT = { 0, 2.7f, 5.2f, 8.0f, 10.6f, 14.9f, 17.2f, 20.0f, 24.0f, 27.6f, 30.8f, 34.4f, 37.9f, 40.4f, 44.3f };
	private static final Vec3 NOZZLE = new Vec3(0, .94, -.7), YELLOW = new Vec3(0, 2.75, -9), GREEN_GATE = new Vec3(.4, 2.35, -10), DOOM_STOP = new Vec3(0, 0, -4.9);
	private static final float[] FOG = { .085f, .125f, .105f }, FOG_FAR = { .05f, .08f, .066f }, DUST = { .42f, .38f, .3f };
	private static final Vec3 BACK = new Vec3(0, 0, 1);

	private final Hex hex = new Hex();
	private SceneFigure doom, witch;
	private int owner = -1;

	/** Where the scene stands in the world. */
	private record Set(Vec3 foot, Direction facing) {
		static Set of(Playing s) {
			return new Set(s.focus, Direction.fromYRot(s.extra));
		}

		/** A place. */
		Vec3 at(Vec3 p) {
			return foot.add(dir(p));
		}

		Vec3 at(double x, double y, double z) {
			return at(new Vec3(x, y, z));
		}

		/** A direction. */
		Vec3 dir(Vec3 p) {
			Direction r = facing.getClockWise();
			return new Vec3(r.getStepX() * p.x - facing.getStepX() * p.z, p.y, r.getStepZ() * p.x - facing.getStepZ() * p.z);
		}

		/** The yaw of somebody who looks towards the preview's {@code (x, z)}. */
		float yaw(double x, double z) {
			Vec3 d = dir(new Vec3(x, 0, z));
			return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		}

		/** A place in the world in the preview's numbers. */
		Vec3 back(Vec3 w) {
			Vec3 d = w.subtract(foot);
			Direction r = facing.getClockWise();
			return new Vec3(d.x * r.getStepX() + d.z * r.getStepZ(), d.y, -(d.x * facing.getStepX() + d.z * facing.getStepZ()));
		}
	}

	private static float at(Playing s, float t) {
		return s.script instanceof Reel r ? r.at(t) : END;
	}

	// ================================================================ numbers that change

	/** Eased steps between keys {time, values...}; the way to a key: 'o' slows down, 'i' speeds up, 'b' swings over, 'l' even, 's' both. */
	static double[] keys(float t, String ease, double[]... k) {
		if (t <= k[0][0]) {
			return k[0];
		}
		for (int i = 1; i < k.length; i++) {
			if (t < k[i][0]) {
				double u = (t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]);
				u = switch (ease.charAt(Math.min(ease.length() - 1, i - 1))) {
					case 'o' -> 1 - Math.pow(1 - u, 3);
					case 'i' -> u * u * u;
					case 'b' -> 1 + 2.2 * Math.pow(u - 1, 3) + 1.2 * Math.pow(u - 1, 2);
					case 'l' -> u;
					default -> u * u * (3 - 2 * u);
				};
				double[] r = new double[k[i].length];
				for (int q = 0; q < r.length; q++) {
					r[q] = Mth.lerp(u, k[i - 1][q], k[i][q]);
				}
				return r;
			}
		}
		return k[k.length - 1];
	}

	static double[] k(double... v) {
		return v;
	}

	/** The pose at {@code t} between {@code does[i]} at {@code when[i]}; the ways between them as in {@link #keys}. */
	static ScenePose steps(float t, String ease, float[] when, ScenePose[] does) {
		if (t <= when[0]) {
			return does[0];
		}
		for (int i = 1; i < when.length; i++) {
			if (t < when[i]) {
				return ScenePose.mix(does[i - 1], does[i], (float) keys((t - when[i - 1]) / (when[i] - when[i - 1]), ease.substring(Math.min(i, ease.length()) - 1), k(0, 0), k(1, 1))[1]);
			}
		}
		return does[when.length - 1];
	}

	private static float spin(float t) {
		float u = Math.max(0, t - PRESS);
		return u < 5 ? .5f * u * u : 12.5f + 5 * (u - 5);
	}

	private static float charge(float t) {
		if (t < PRESS) {
			return 0;
		}
		if (t < BEAM) {
			float u = seg(t, PRESS, BEAM);
			return .15f + .85f * u * u * u + .06f * Mth.sin(t * 30) * seg(t, 4, 8);
		}
		return t < GREEN + 2 ? 1 : Mth.lerp(smooth(GREEN + 2, GREEN + 4, t), 1, .12f) * (hash(Mth.floor(t * 16), 1, 1) > .35f ? 1 : .75f);
	}

	private static float radius(float t) {
		return t < HOLE ? 0 : (float) keys(t, "osbsbs", k(HOLE, .05), k(HOLE + .25, .62), k(OPEN, .55), k(11.3, 1.25), k(11.9, 1.05), k(12.7, 1.95), k(13.2, 1.75), k(SETTLE, 2.62), k(SETTLE + .4, 2.5))[1];
	}

	private static float eaten(float t) {
		return t < GREEN ? 0 : (float) keys(t, "lli", k(GREEN, 0), k(20, .33), k(22.4, .5), k(BURST, 1.1))[1];
	}

	/** His own portal. */
	private static float home(float t) {
		float u = clamp((t - 46) / .7f);
		return out(clamp((t - GATE) / .9f)) * (1 - u * u * u);
	}

	private static float wind(float t) {
		return Math.max(inOut(t, BEAM, OPEN + .5f, SETTLE - .2f, SETTLE + 1), inOut(t, 21, 22.6f, 24, 26) * .7f);
	}

	/** The camera trembles after things that happen: {when, how much, how long}. */
	private static Vec3 shake(float t) {
		double x = 0, y = 0, z = 0;
		for (float[] h : new float[][] { { PRESS, .05f, .3f }, { BEAM, .5f, .7f }, { HOLE, .6f, .7f }, { SETTLE, .5f, .8f }, { BURST, .8f, 1.1f }, { HOLD, .45f, .5f }, { FIST, .15f, 1.6f }, { GATE, .35f, .8f } }) {
			float u = (t - h[0]) / h[2];
			if (u >= 0 && u < 1) {
				float a = h[1] * .28f * (1 - u) * (1 - u);
				x += a * n1(t * 23, 1);
				y += a * n1(t * 25, 2);
				z += a * n1(t * 21, 3);
			}
		}
		float r = inOut(t, OPEN, 11.2f, 13.9f, 14.4f) * .16f + inOut(t, 5.4f, 7.9f, 8.1f, 8.6f) * .05f + inOut(t, 21, 22.8f, 23, 23.6f) * .12f;
		return new Vec3(x + n1(t * 15, 31) * r, y + n1(t * 16, 32) * r, z + n1(t * 11, 33) * r);
	}

	// ================================================================ the camera

	@Override
	public double[] view(Playing s, float tick) {
		float t = at(s, tick);
		int n = 1;
		while (n < CUT.length - 1 && t >= CUT[n + 1] - 1e-4f) {
			n++;
		}
		float c = t - CUT[n];
		Set w = Set.of(s);
		// {time, eye x, y, z, look at x, y, z, field of view}
		double[] v = switch (n) {
			case 1 -> keys(c, "s", k(0, -1.8, 1.95, 1.8, .45, 1.12, 0, 44), k(2.5, -1.55, 1.7, 1.4, .1, 1.0, -.1, 44));
			case 2 -> keys(c, "i", k(0, -1.5, .45, -3.8, .85, 1.25, .1, 54), k(2.8, -.8, .55, -2.9, .6, 1.05, 0, 48));
			case 3 -> keys(c, "s", k(0, -1.2, 1.5, 1.2, -.1, .95, -1.6, 52), k(.72, -1.5, 1.7, -1.6, -.1, 2.3, -7.4, 58), k(2.6, -1.9, 1.9, -4.5, 0, 2.75, -9, 50));
			case 4 -> keys(c, "s", k(0, -1.3, 1.15, 1.6, .2, 2.5, -8.4, 52), k(4.3, -2.3, 1.75, 5.2, .1, 2.5, -8.4, 56));
			case 5 -> keys(c, "s", k(0, 1.25, 1.0, 4.8, .3, 2.3, -8.4, 46), k(2.3, 1.15, 1.15, 3.9, .25, 2.45, -8.8, 43));
			case 6 -> keys(c, "s", k(0, .4, 2.5, -3.1, -.5, 3.0, -9, 50), k(2.8, -.2, 2.95, -4.1, -1.1, 3.7, -9, 44));
			case 7 -> keys(c, "s", k(0, 4.5, 2.9, 5.4, -.2, 3.1, -7.4, 60), k(2.6, 2.5, 2.75, 3.8, -.15, 2.7, -7.8, 55), k(4, 2.4, 2.7, 3.5, -.1, 2.5, -8, 52));
			case 8 -> keys(c, "s", k(0, -.4, .55, -1.4, 0, 1.75, -8.4, 40), k(1.2, -.5, .53, -1.27, 0, 1.75, -8.4, 42), k(3.6, -.7, .5, -1.0, 0, 1.75, -5.4, 47));
			case 9 -> keys(c, "s", k(0, -1.3, 1.7, -1.8, .1, 1.72, -5, 40), k(3.2, -.95, 1.8, -2.65, .05, 1.85, -5, 40));
			case 10 -> keys(c, "s", k(0, 1.5, 2.65, -8.7, -1.2, 1.15, -1.4, 58), k(3.6, 1.3, 2.45, -8.2, -1.1, 1.25, -1.4, 54));
			case 11 -> keys(c, "s", k(0, 1.8, 1.5, 2.0, -.05, 1.15, -2, 50), k(3.5, 1.6, 1.25, 1.5, -.1, 1.0, -1.4, 50));
			case 12 -> keys(c, "s", k(0, .4, 1.72, -2.9, 0, 1.88, -4.9, 42), k(2.5, .3, 1.8, -3.35, 0, 1.9, -4.9, 42));
			case 13 -> keys(c, "s", k(0, 1.2, 1.45, -.7, -.2, 1.85, -6.6, 56), k(3.9, .7, 1.6, -2.2, .2, 2.0, -9.4, 52));
			default -> keys(c, "s", k(0, 1.2, 1.0, -2, .3, 2.0, -9.4, 52), k(4.1, .7, 1.7, -4.7, .3, 2.05, -7.5, 40));
		};
		Vec3 eye = new Vec3(v[1], v[2], v[3]), look = new Vec3(v[4], v[5], v[6]);
		if (n == 10) { // the people he holds, wherever they stand
			Vec3 mid = Vec3.ZERO;
			int in = 0;
			for (Entity p : cast(s)) {
				Vec3 q = w.back(p.position());
				if (Math.abs(q.x) < 7 && Math.abs(q.z) < 5) {
					mid = mid.add(q);
					in++;
				}
			}
			if (in > 0) {
				mid = mid.scale(1.0 / in);
				look = new Vec3(Mth.lerp(.7, look.x, mid.x), look.y + .2, Mth.lerp(.7, look.z, mid.z));
			}
		}
		Vec3 q = shake(t);
		eye = w.at(eye.add(q));
		look = w.at(look.add(q.scale(.6)));
		return new double[] { eye.x, eye.y, eye.z, look.x, look.y, look.z, v[7] };
	}

	/** Everybody in this scene. */
	private static List<Entity> cast(Playing s) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? List.of() : mc.level.players().stream().filter(p -> CinematicClient.of(p.getId()) instanceof Playing o && o.script == s.script && o.focus.equals(s.focus))
				.map(p -> (Entity) p).toList();
	}

	// ================================================================ light

	/** The weather turns while the machine loads: light shows on a dark sky, also at noon. */
	private static float storm(float t) {
		return smooth(PRESS + .4f, BEAM + .1f, t);
	}

	private static float gloom(float t) {
		return smooth(19.4f, 22.8f, t);
	}

	private static float flash(float t) {
		float f = 0;
		for (float h : new float[] { 22.95f, 31.75f, 40.9f }) {
			if (t >= h && t < h + .5f) {
				f = Math.max(f, (1 - (t - h) / .5f) * (hash(Mth.floor(t * 24), 3, 1) > .3f ? 1 : .35f));
			}
		}
		return f;
	}

	@Override
	public float[] sky(Playing s, float tick) {
		float t = at(s, tick), g = gloom(t), f = flash(t) * .4f, d = storm(t);
		return d <= 0 ? null : new float[] { Mth.lerp(g, .15f, .06f) + f * .1f, Mth.lerp(g, .16f, .105f) + f * .3f, Mth.lerp(g, .22f, .082f) + f * .15f, Mth.lerp(g, .74f, .94f) * d };
	}

	@Override
	public float dim(Playing s, float tick) {
		float t = at(s, tick);
		return clamp(Mth.lerp(gloom(t), .26f * storm(t), .44f) - .4f * flash(t));
	}

	// ================================================================ the people

	private static final ScenePose STAND = ScenePose.REST.legs(v(.09, -1, .03), v(-.09, -1, -.04)), WATCH = STAND.arms(v(.14, -1, .06), v(-.12, -1, .05)).head(-.12, 0, 0),
			TOUCH = STAND.arms(v(.14, -1, .06), v(-.75, -.35, .5)).head(-.2, .55, 0), GUARD = ScenePose.REST.arms(v(.2, -.45, .75), v(-.1, -.3, .85)).legs(v(.16, -1, -.3), v(-.12, -1, .3)).body(-.25, .08, 0),
			SHIELD = ScenePose.REST.arms(v(-.35, .25, .9), v(.2, .1, .9)).legs(v(.14, -1, -.45), v(-.12, -1, .35)).body(0, .12, 0).head(-.15, 0, 0),
			LAND = ScenePose.REST.arms(v(.5, -.7, .5), v(-.5, -.7, .5)).legs(v(.15, -1, .5), v(-.12, -1, -.45)).body(0, .5, 0).head(.3, 0, 0);

	private static ScenePose held(int i, float t) {
		return ScenePose.REST.arms(v(.16, -1, .1 + .1 * n1(t * 7 + i * 9, 1)), v(-.16, -1, .1 + .1 * n1(t * 7 + i * 9, 2)))
				.legs(v(.03, -1, -.1 + .16 * n1(t * 3 + i * 9, 3)), v(-.03, -1, .1 + .16 * n1(t * 3 + i * 9, 4)))
				.head(.22 + .08 * n1(t * 4 + i * 9, 5), .25 * n1(t * 3 + i * 9, 6), .06 * n1(t * 4 + i * 9, 7)).body(.1 * n1(t * 5 + i * 9, 8), -.05, 0);
	}

	@Override
	public void pose(PlayerModel<?> m, Playing s, float tick) {
		float t = at(s, tick);
		int i = s.owner % 7;
		if (t > GONE + 3) {
			ScenePose.mix(GUARD, STAND, .5f).apply(m, false);
			return;
		}
		ScenePose p;
		if (t < BEAM) {
			p = ScenePose.mix(WATCH, TOUCH, inOut(t, 2.9f, PRESS - .05f, PRESS + .4f, 4.8f));
		} else {
			p = ScenePose.mix(WATCH, SHIELD, smooth(BEAM, BEAM + .25f, t));
			p = ScenePose.mix(p, STAND.head(.12, 0, 0), smooth(SETTLE + .2f, SETTLE + .9f, t));
			p = ScenePose.mix(p, GUARD, smooth(18.2f, 19, t));
		}
		boolean air = false;
		if (t > HOLD) {
			float rel = clamp((t - GONE - .1f) / .32f);
			p = ScenePose.mix(p, held(i, t), out(clamp((t - HOLD) / .35f)));
			p = ScenePose.mix(p, LAND, smooth(.7f, 1, rel));
			p = ScenePose.mix(p, GUARD, smooth(GONE + .8f, GONE + 1.5f, t));
			air = rel < .7f;
		}
		p.apply(m, air);
	}

	private static ScenePose gait(float ph, float a, float arms) {
		double s = Math.sin(ph) * a, q = Math.sin(ph) * arms;
		return ScenePose.REST.legs(v(.05, -Math.cos(s), Math.sin(s)), v(-.05, -Math.cos(s), -Math.sin(s))).arms(v(.14, -Math.cos(q), -Math.sin(q)), v(-.14, -Math.cos(q), Math.sin(q)))
				.body(-Math.sin(ph) * .07, .03, Math.cos(ph) * .015).head(-.05, 0, 0);
	}

	private static final ScenePose IDLE = ScenePose.REST.arms(v(.34, -1, .2), v(-.34, -1, .16)).legs(v(.1, -1, .05), v(-.1, -1, -.05)).body(0, -.02, 0).head(-.05, 0, 0),
			RAISE = ScenePose.REST.arms(v(.8, .4, .75), v(-.4, -.85, .3)).legs(v(.12, -1, .3), v(-.12, -1, -.28)).body(.14, .03, 0).head(.05, -.08, 0),
			FIST_UP = ScenePose.REST.arms(v(.22, .3, .9), v(-.4, -.9, .2)).legs(v(.12, -1, .25), v(-.12, -1, -.25)).body(.1, 0, 0).head(-.12, .1, 0), FIST_IN = FIST_UP.arms(v(.1, -.25, .95), v(-.4, -.9, .2)),
			TALK = ScenePose.REST.arms(v(.3, -.8, .55), v(-.34, -1, .16)).legs(v(.1, -1, .08), v(-.1, -1, -.08)).head(.02, .06, 0),
			OPEN_WAY = ScenePose.REST.arms(v(.75, -.25, -.6), v(-.34, -1, .1)).legs(v(.1, -1, .05), v(-.1, -1, -.05)).body(-.2, 0, 0).head(0, .15, 0);
	private static final float[] DOOM_AT = { 27.6f, 28.2f, 28.8f, 30.3f, 30.9f, 31.25f, HOLD, 34.3f, 34.7f, FIST, 37, 37.9f, GATE - .3f, GATE, HOME, HOME + .35f };
	private static final ScenePose[] DOOM_DOES = { IDLE, IDLE, TALK, TALK, IDLE, IDLE, RAISE, RAISE, FIST_UP, FIST_IN, FIST_IN, IDLE, IDLE, OPEN_WAY, OPEN_WAY, IDLE };

	private static float strides(float t) {
		return clamp((t - STEP) / .52f / 5) * 5;
	}

	private static Vec3 doomAt(float t) {
		if (t > HOME) {
			return DOOM_STOP.lerp(new Vec3(GREEN_GATE.x, 0, GREEN_GATE.z - .8), clamp((t - HOME - .45f) / .5f / 5));
		}
		float w = strides(t);
		return new Vec3(0, 0, -8.5 + 3.6 * (w + .16 * Math.sin(2 * Math.PI * w)) / 5);
	}

	private static float doomYaw(Set w, float t) {
		return w.yaw(-.02, 1) + 180 * smooth(HOME, HOME + .75f, t);
	}

	private static ScenePose doomPose(float t) {
		ScenePose p = DOOM_DOES[DOOM_DOES.length - 1];
		float w = strides(t);
		if (t < 27.6f && w < 5) {
			p = ScenePose.mix(gait(Mth.PI * w, .5f, .22f), IDLE, smooth(4.5f, 5, w));
			if (w <= 0) {
				p = IDLE;
			}
		} else if (t <= DOOM_AT[0]) {
			p = IDLE;
		} else {
			for (int i = 1; i < DOOM_AT.length; i++) {
				if (t < DOOM_AT[i]) {
					float u = (t - DOOM_AT[i - 1]) / (DOOM_AT[i] - DOOM_AT[i - 1]);
					u = DOOM_AT[i] == HOLD || DOOM_AT[i] == GATE ? out(u) : DOOM_AT[i] == FIST ? u * u * u : u * u * (3 - 2 * u);
					p = ScenePose.mix(DOOM_DOES[i - 1], DOOM_DOES[i], u);
					break;
				}
			}
		}
		float nod = t > SPEAK && t < 40.5f ? .025f * Mth.sin(t * 5.1f) * Mth.sin(t * 1.3f) : 0;
		p = p.body(p.twist(), p.bend() + Mth.sin(t * 1.5f) * .01f, p.side()).head(p.head()[0] + nod, p.head()[1], 0);
		if (t > HOME) {
			float h = clamp((t - HOME - .45f) / .5f / 5) * 5;
			p = ScenePose.mix(p, gait(Mth.PI * h, .5f, .25f), smooth(0, .3f, h));
		}
		return p;
	}

	private static boolean doomThere(float t) {
		return t > 23.4f && t < GONE + .25f;
	}

	private static boolean witchThere(float t) {
		return t > WITCH - .05f;
	}

	private static Vec3 witchAt(float t) {
		float u = clamp((t - WITCH) / 2.1f);
		return new Vec3(.4, .02, Mth.lerp(u * u * (3 - 2 * u), -10.8, -7.1));
	}

	private static ScenePose witchPose(float t) {
		float a = smooth(46.6f, 47.5f, t), walk = clamp((t - WITCH) / 2.1f);
		ScenePose p = gait(walk * 11, .28f * (1 - smooth(.85f, 1, walk)), 0);
		return p.arms(v(Mth.lerp(a, -.3, .42), Mth.lerp(a, -.75, .1), Mth.lerp(a, .6, 1)), v(Mth.lerp(a, .3, -.42), Mth.lerp(a, -.72, .1), Mth.lerp(a, .62, 1))).body(0, Mth.sin(t * 1.4f) * .02f, 0)
				.head(-.12 * (1 - a), 0, 0);
	}

	// ================================================================ every tick: the figures' places and the sounds

	@Override
	public void tick(Playing s, int tick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !CinematicClient.draws(s)) {
			return;
		}
		float t = at(s, tick);
		Set w = Set.of(s);
		if (owner != s.owner) {
			doom = witch = null;
			owner = s.owner;
		}
		if (doomThere(t)) {
			Vec3 at = w.at(doomAt(t));
			if (doom == null) {
				doom = new SceneFigure(mc.level, DOOM, DOOM_CAPE, false, 1.2f, at);
			}
			doom.tick(at, doomYaw(w, t));
		}
		if (witchThere(t)) {
			Vec3 at = w.at(witchAt(t));
			if (witch == null) {
				witch = new SceneFigure(mc.level, HeliodorRenderer.SKIN, HeliodorRenderer.CAPE, true, 1, at);
			}
			witch.tick(at, w.yaw(.05, 1));
		}
		float before = tick <= 0 ? t - .05f : at(s, tick - 1);
		if (t - before < .2f) {
			sounds(mc, w, before, t);
		}
	}

	private static void sounds(Minecraft mc, Set w, float a, float b) {
		Vec3 m = w.at(0, 1, 0), p = w.at(YELLOW), d = w.at(doomAt(b)).add(0, 1.5, 0);
		on(a, b, PRESS, mc, m, SoundEvents.LEVER_CLICK, 1, .7f);
		on(a, b, PRESS + .1f, mc, m, SoundEvents.BEACON_ACTIVATE, 1.2f, .6f);
		on(a, b, 5.2f, mc, m, SoundEvents.CONDUIT_ACTIVATE, 1.2f, .7f);
		on(a, b, 6.2f, mc, m, SoundEvents.BEACON_AMBIENT, 1.6f, 1.2f);
		on(a, b, 7.2f, mc, m, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f, 1.4f);
		on(a, b, BEAM, mc, m, SoundEvents.WARDEN_SONIC_BOOM, 1.3f, 1.4f);
		on(a, b, BEAM + .05f, mc, m, SoundEvents.TRIDENT_THUNDER.value(), .7f, 1.6f);
		on(a, b, HOLE, mc, p, SoundEvents.END_PORTAL_SPAWN, .8f, 1.3f);
		on(a, b, 11, mc, p, SoundEvents.LIGHTNING_BOLT_IMPACT, .8f, 1.2f);
		on(a, b, 12.4f, mc, p, SoundEvents.LIGHTNING_BOLT_IMPACT, .9f, .9f);
		on(a, b, SETTLE, mc, p, SoundEvents.GENERIC_EXPLODE.value(), 1, .8f);
		on(a, b, SETTLE + .3f, mc, p, SoundEvents.PORTAL_TRIGGER, .5f, 1.1f);
		on(a, b, GREEN, mc, p, SoundEvents.SCULK_CATALYST_BLOOM, 2, .6f);
		on(a, b, GREEN + 1, mc, p, SoundEvents.WARDEN_AMBIENT, 1.2f, .6f);
		on(a, b, 20, mc, p, SoundEvents.SOUL_ESCAPE.value(), 2, .6f);
		on(a, b, 21.2f, mc, m, SoundEvents.BEACON_DEACTIVATE, 1.2f, .7f);
		on(a, b, BURST, mc, p, SoundEvents.WITHER_BREAK_BLOCK, .9f, .6f);
		on(a, b, BURST + .02f, mc, p, SoundEvents.LIGHTNING_BOLT_THUNDER, .8f, .7f);
		on(a, b, EYES, mc, d, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, .7f, .5f);
		for (int i = 0; i < 5; i++) {
			on(a, b, STEP + (i + .5f) * .52f, mc, d, SoundEvents.IRON_GOLEM_STEP, 1.1f, .6f);
			on(a, b, HOME + .7f + i * .5f, mc, d, SoundEvents.IRON_GOLEM_STEP, .8f, .6f);
		}
		on(a, b, HOLD - .1f, mc, d, SoundEvents.EVOKER_CAST_SPELL, 1.4f, .6f);
		on(a, b, HOLD + .05f, mc, d, SoundEvents.CHAIN_PLACE, 1.5f, .6f);
		on(a, b, FIST, mc, m, SoundEvents.ANVIL_LAND, .6f, .6f);
		on(a, b, FIST + .2f, mc, m, SoundEvents.FIRECHARGE_USE, 1.3f, .5f);
		on(a, b, FIST + 1, mc, m, SoundEvents.SOUL_ESCAPE.value(), 2, .7f);
		on(a, b, GATE, mc, w.at(GREEN_GATE), SoundEvents.END_PORTAL_SPAWN, .7f, .8f);
		on(a, b, GONE + .1f, mc, d, SoundEvents.CHAIN_BREAK, 1.4f, .8f);
		on(a, b, WITCH + 1.9f, mc, w.at(witchAt(b)), SoundEvents.EVOKER_PREPARE_ATTACK, 1.2f, .8f);
		on(a, b, 46.6f, mc, w.at(witchAt(b)), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4f, .7f);
	}

	static void on(float a, float b, float when, Minecraft mc, Vec3 at, SoundEvent e, float volume, float pitch) {
		if (a < when && b >= when && mc.level != null) {
			mc.level.playLocalSound(at.x, at.y, at.z, e, SoundSource.HOSTILE, volume * 1.6f, pitch, false);
		}
	}

	@Override
	public void end(Playing s) {
		if (owner == s.owner) {
			doom = witch = null;
			owner = -1;
		}
	}

	// ================================================================ what is solid

	@Override
	public void solid(WorldRenderContext ctx, Playing s, float tick) {
		if (!CinematicClient.draws(s) || ctx.matrixStack() == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = at(s, tick), partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Set w = Set.of(s);
		Vec3 cam = ctx.camera().getPosition();
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		if (t < FIST + 2.6f) {
			int light = LevelRenderer.getLightColor(ctx.world(), BlockPos.containing(w.foot.add(0, 1.2, 0)));
			GateMachine.render(ctx.matrixStack(), buffers, cam, w.foot, w.facing, charge(t), spin(t), t - FIST, light);
		}
		if (doom != null && doomThere(t)) {
			float blow = .12f + .5f * wind(t) + .3f * inOut(t, 31.3f, HOLD, 37.2f, 37.8f) + .35f * smooth(HOME, HOME + 1, t);
			doom.render(ctx.matrixStack(), buffers, cam, w.at(doomAt(t)), doomYaw(w, t), doomPose(t), .97f * (1 - smooth(23.7f, 25.4f, t)), Math.min(1, blow), 7, partial);
		}
		if (witch != null && witchThere(t)) {
			witch.render(ctx.matrixStack(), buffers, cam, w.at(witchAt(t)), w.yaw(.05, 1), witchPose(t), .9f * (1 - smooth(WITCH, WITCH + 1.2f, t)), .15f + .3f * smooth(46.6f, 47.5f, t), 7, partial);
		}
		buffers.endBatch();
	}

	// ================================================================ magic

	@Override
	public void world(WorldRenderContext ctx, Playing s, float tick) {
		if (!CinematicClient.draws(s) || ctx.matrixStack() == null) {
			return;
		}
		float t = at(s, tick);
		Set w = Set.of(s);
		Hex h = hex;
		h.begin(ctx.camera().getPosition(), ctx.camera().getLeftVector(), ctx.camera().getUpVector(), t);
		if (t > PRESS && t < BEAM + .6f) {
			charging(h, w, t);
		}
		beam(h, w, t);
		if (t > HOLE && t < BURST) {
			yellow(h, w, t);
		}
		if (t > HOLE && t < SETTLE + 2) {
			opening(h, w, t);
		}
		if (t > GREEN && t < BURST + .4f) {
			infection(h, w, t);
		}
		weather(h, w, t);
		Vec3 hand = null;
		if (doom != null && doomThere(t)) {
			hand = doom.rightHand();
			doomMagic(h, w, t, hand);
		}
		bindings(h, s, t, hand);
		if (t > FIST && t < FIST + 3) {
			float u = t - FIST, k = inOut(u, 0, .4f, 1.3f, 2.2f);
			h.flame(w.at(0, .4, 0), .42f, k * .75f, 1.3f, 60, 8, 40, 12, Hex.GREEN);
			h.flakesUp((j, a, b, c) -> w.at(a - .5, b * 1.3, c - .5), 150, 1.9f, .036f, w.dir(new Vec3(.25, 1.1, 0)), FIST + .2f, FIST + 1.8f, Hex.GREEN);
		}
		float g = home(t);
		if (g > .01f) {
			Vec3 c = w.at(GREEN_GATE), n = w.dir(BACK), r = right(w);
			h.portal(c, n, r, 2.3f * g, true, t * 1.7f, .05f + .12f * (1 - g), 0, 0);
			h.spiral(c, n, r, 2.3f * g, inOut(t, GATE, GATE + .2f, GATE + .8f, GATE + 1.3f) * .35f, t * 4, Hex.GREEN);
			h.flakesUp((j, a, b, z) -> w.at(GREEN_GATE.x + Mth.cos(a * Mth.TWO_PI) * 2.3 * g, GREEN_GATE.y + Mth.sin(a * Mth.TWO_PI) * 2.3 * g, GREEN_GATE.z + .2 + z * .3), 50, 1.8f, .055f,
					w.dir(new Vec3(.1, .8, .3)), -99, 99, Hex.GREEN);
			if (t < GATE + 1) {
				float u = clamp((t - GATE) / .7f);
				h.shock(c.add(n.scale(.1)), n, .05f + 7 * out(u), .35f, Hex.GREEN.mid(), 1 - u);
			}
		}
		if (witch != null && t > 46.6f) {
			float a = smooth(46.6f, 47.5f, t);
			h.flame(witch.rightHand(), .17f, a, .45f, 30, 4, 14, 21, Hex.SCARLET);
			h.flame(witch.leftHand(), .17f, a, .45f, 30, 4, 14, 22, Hex.SCARLET);
			witch.eyes(h, a, Hex.SCARLET);
		}
		h.flush(ctx.matrixStack(), Minecraft.getInstance().renderBuffers().bufferSource());
	}

	/** The portals' right, as seen from the machine's side. */
	private static Vec3 right(Set w) {
		return w.dir(new Vec3(1, 0, 0));
	}

	private static void charging(Hex h, Set w, float t) {
		h.sparks(w.at(.25, 1.1, 0), t - PRESS, 14, 2.5f, .5f, Hex.YELLOW, 1);
		if (t > BEAM + .1f) {
			return;
		}
		float u = seg(t, PRESS + .3f, BEAM);
		h.drawIn(w.at(0, 1, 0), 1.2f + 2.2f * u, Math.round(10 + 80 * u), u, Hex.YELLOW);
		h.glow(w.at(0, .95, -.1), .5f + 1.4f * u * u, Hex.YELLOW.mid(), .2f + .9f * u * u, 1);
		if (t > 5.4f) {
			for (int i = 0; i < 4 + 4 * u; i++) {
				int b = Mth.floor(t * 9 + i * .37f);
				float a = hash(i, b, 4) * Mth.TWO_PI, z = .5f + .9f * hash(i, b, 5);
				if (hash(i, b, 6) < u) {
					h.bolt(w.at(Mth.cos(a) * .3, 1, Mth.sin(a) * .3), w.at(Mth.cos(a) * z, hash(i, b, 7) < .5f ? .04 : 1.7 * hash(i, b, 8), Mth.sin(a) * z), .01f, .16f, Hex.YELLOW, .9f, i, 7);
				}
			}
		}
	}

	private static void beam(Hex h, Set w, float t) {
		float k = inOut(t, BEAM, BEAM + .06f, GREEN + 1.8f, GREEN + 3);
		if (k <= 0) {
			return;
		}
		Vec3 e = NOZZLE.lerp(YELLOW, clamp((t - BEAM) / .22f)), from = w.at(NOZZLE), to = w.at(e);
		float young = 1 - smooth(SETTLE, SETTLE + .8f, t), fl = .85f + .15f * Mth.sin(t * 71);
		Vec3[] p = new Vec3[21];
		for (int i = 0; i <= 20; i++) {
			float u = i / 20f, b = Mth.sin(u * 3.14f) * .07f;
			p[i] = from.lerp(to, u).add(w.dir(new Vec3(n1(u * 6 - t * 9, 3) * b, n1(u * 6 - t * 8, 5) * b, 0)));
		}
		h.ribbon(p, 21, u -> .3f + .16f * young, Hex.YELLOW.mid(), .9f, u -> k * (.45f + .5f * young) * fl);
		h.ribbon(p, 21, u -> .07f + .06f * young, Hex.YELLOW.hot(), 2.4f, u -> k * fl);
		for (int i = 0; i < Math.round(2 + 4 * young); i++) {
			h.bolt(from, to, .013f, .32f + .25f * young, Hex.YELLOW, k * (.4f + .6f * young), i + 1, 12);
		}
		h.glow(from, .5f + .5f * young, Hex.YELLOW.mid(), 1.3f, k);
	}

	private static void yellow(Hex h, Set w, float t) {
		float r = radius(t), j = 1 - smooth(13.6f, SETTLE + .2f, t);
		Vec3 c = w.at(YELLOW.add(n1(t * 13, 1) * .12 * j, n1(t * 14, 2) * .12 * j, 0)), n = w.dir(BACK);
		h.portal(c, n, right(w), r, false, t * (1.1f + j * 1.6f), Mth.lerp(smooth(13.4f, SETTLE + .3f, t), .2f + .05f * Mth.sin(t * 21), .04f), eaten(t), -.74f);
		if (t > OPEN - .3f && t < SETTLE + .4f) {
			h.spiral(c, n, right(w), r, inOut(t, OPEN - .3f, OPEN + .3f, SETTLE - .4f, SETTLE + .4f) * .9f, t * 4.2f, Hex.YELLOW);
		}
	}

	private static void opening(Hex h, Set w, float t) {
		Vec3 c = w.at(YELLOW), n = w.dir(BACK);
		h.sparks(c, t - HOLE, 90, 11, 1.1f, Hex.YELLOW, 2);
		h.sparks(c, t - SETTLE, 130, 14, 1.2f, Hex.YELLOW, 8);
		if (t > SETTLE) {
			float u = clamp((t - SETTLE) / .8f);
			h.shock(c.add(n.scale(.1)), n, .05f + 12 * out(u), .5f, Hex.YELLOW.mid(), 1 - u);
		}
		float r = radius(t) * .95f, ar = inOut(t, HOLE, HOLE + .1f, SETTLE - .4f, SETTLE), f = Math.max(0, 1 - Math.abs(t - HOLE - .05f) * 5);
		for (int i = 0; i < 8 && ar > 0; i++) {
			int b = Mth.floor(t * 11 + i * .4f);
			float a = hash(i, b, 9) * Mth.TWO_PI, z = r + .6f + 1.7f * hash(i, b, 10);
			if (hash(i, b, 11) < .62f) {
				h.bolt(w.at(YELLOW.x + Mth.cos(a) * r, YELLOW.y + Mth.sin(a) * r, YELLOW.z + .05),
						w.at(YELLOW.x + Mth.cos(a + .3f) * z, Math.max(.03, YELLOW.y + Mth.sin(a + .3f) * z), YELLOW.z + .5 * (hash(i, b, 12) - .3)), .016f, .3f, Hex.YELLOW, ar, i + 20, 8);
			}
		}
		h.glow(c, 1 + 3.4f * f, Hex.YELLOW.hot(), 2, f);
		h.dust(w.at(0, 0, YELLOW.z + .4), t - SETTLE, 6, 40, 1.3f, .3f, DUST);
		float wind = wind(t); // things that fly into it
		for (int i = 0; i < 60 && wind > .02f; i++) {
			float cc = t * .8f + hash(i, 1, 70);
			int j = Mth.floor(cc);
			float u = cc - j, a = hash(i, j, 71) * Mth.TWO_PI + u * 2.2f, q = Mth.lerp(u * u, 9, radius(t) * .8f), z = .035f * wind * (1 - u * .6f);
			Vec3 p = w.at(YELLOW.x + Mth.cos(a) * q, Math.max(.05, YELLOW.y + Mth.sin(a) * q * .5 + .8 * Mth.sin(i)), YELLOW.z + (1 - u) * 6 * hash(i, j, 72));
			Vec3 x = new Vec3(Mth.cos(t * 5 + i), Mth.sin(t * 7 + i), .3).scale(z), y = new Vec3(.2, Mth.cos(t * 6 + i), Mth.sin(t * 5 + i)).scale(z);
			h.paint(p.subtract(x).subtract(y), p.add(x).subtract(y), p.add(x).add(y), p.subtract(x).add(y), hash(i, 5, 7) < .6f ? new float[] { .09f, .2f, .04f } : DUST, 1, 1, 1, 1);
		}
	}

	/** On the yellow portal's face: {@code r} from its middle at angle {@code a}, {@code z} in front. */
	private static Vec3 face(Set w, double r, double a, double z) {
		return w.at(YELLOW.x + Math.cos(a) * r, YELLOW.y + Math.sin(a) * r, YELLOW.z + .08 + z);
	}

	private static void infection(Hex h, Set w, float t) {
		float g = t - GREEN, fade = 1 - smooth(BURST - .2f, BURST + .3f, t), r = eaten(t);
		Vec3 front = w.dir(BACK);
		for (int i = 0; i < 34; i++) {
			float st = i < 3 ? i * .55f + .25f : .8f + i * .09f, gr = clamp((g - st) / 1.3f);
			if (gr <= 0) {
				continue;
			}
			float a = -.74f + (i < 3 ? (i - 1) * .3f : (hash(i, 1, 33) - .5f) * (1.6f + g * 1.1f)), d = (hash(i, 2, 33) - .5f) * 1.4f;
			h.tendril(face(w, 2.52, a, -.1), face(w, 2.5 * (.12 + .7 * hash(i, 3, 33)), a + d, .16), new Hex.T().grow(gr).seed(i).wob(.16f).width(.012f + .008f * hash(i, 4, 33)).alpha(fade), Hex.GREEN);
			if (i < 14) {
				h.vein(face(w, 2.5, a, .12), face(w, 2.5 * (.1 + .6 * hash(i, 6, 33)), a + d, .16), gr * fade, i + 7, .012f + .009f * hash(i, 7, 33), .2f, front, Hex.GREEN);
			}
			if (i % 5 == 0) {
				h.tendril(face(w, 2.5, a, 0), face(w, 3.3 + hash(i, 5, 33), a - d * .6, .7), new Hex.T().grow(gr).seed(i + 50).wob(.2f).width(.012f).free().alpha(fade), Hex.GREEN);
			}
		}
		for (int i = 0; i < 6; i++) {
			h.flame(face(w, 2.45, -.74 + (i % 2 == 1 ? 1 : -1) * i * .5, .12), .26f, clamp(r * 3.4f - i * .28f) * fade, .8f, 22, 2, 10, i + 3, Hex.GREEN);
		}
		h.flakesUp((j, a, b, z) -> face(w, 2.5 * Math.sqrt(1 - b * clamp(r * 1.2f)), -.74 + (a - .5) * 6.283 * clamp(r * 1.7f), .1 + z * .3), Math.round(280 * clamp(r * 1.7f)), 2.2f, .07f,
				w.dir(new Vec3(.25, 1.1, .35)), -99, 99, Hex.GREEN);
		for (int i = 0; i < 5; i++) {
			h.tendril(w.at(-1 + i * .5, .3, YELLOW.z + .1), w.at(NOZZLE.add((i - 2) * .12, -.3 + .1 * i, .3)),
					new Hex.T().grow((t - 21 - i * .12f) / 1.2f).seed(i + 80).floor(w.foot.y + .05).wob(.12f).width(.014f).alpha(fade), Hex.GREEN);
		}
	}

	private static void weather(Hex h, Set w, float t) {
		if (t > BURST - .05f && t < BURST + 3.6f) {
			boolean along = w.facing.getAxis() == Direction.Axis.X;
			h.flakeBurst(w.at(YELLOW), t - BURST, 420, 9, 3.6f, along ? new Vec3(.4, 3.6, 3.6) : new Vec3(3.6, 3.6, .4), w.dir(new Vec3(0, .5, 4)), .085f, Hex.GREEN);
			float b = 1 - (t - BURST) / .7f;
			if (b > 0) {
				h.glow(w.at(YELLOW), 4 * b, Hex.GREEN.mid(), 1.2f * b, .8f);
			}
		}
		if (t > 20.4f) {
			float f = smooth(20.4f, 24, t);
			h.groundFog(w.at(0, -.1, -5.4), 17, 110, .34f * f, .7f, 1.7f, FOG);
			h.groundFog(w.at(0, 0, -23), 26, 46, .22f * f, 7, 3.6f, FOG_FAR);
		}
		if (t > 21.6f && t < 41) {
			h.murk(w.at(0, -.1, YELLOW.z - .2), 1.7f, 3.6f, 90, smooth(21.6f, 23.2f, t) * (1 - smooth(28, 33, t)) * .85f, 1.1f);
		}
		if (t > BURST && t < 41) {
			h.flakesUp((j, a, b, z) -> w.at((a - .5) * 7, b * 3, YELLOW.z + (z - .3) * 6), 60, 4, .045f, w.dir(new Vec3(.3, .5, .2)), BURST, 99, Hex.GREEN);
		}
	}

	private void doomMagic(Hex h, Set w, float t, Vec3 hand) {
		float cast = inOut(t, 31.3f, HOLD, 37.2f, 37.8f), op = inOut(t, GATE - .3f, GATE, HOME, HOME + .3f), k = smooth(25.6f, 27, t) * (1 - smooth(42.2f, 43, t));
		doom.eyes(h, smooth(EYES, EYES + .25f, t) * (.75f + .25f * Mth.sin(t * 2.3f)), Hex.GREEN);
		h.flame(hand, .15f + .1f * cast + .05f * op, k * (.6f + .4f * Math.max(cast, op)), .5f, 40, 5, 18, 1, Hex.GREEN);
		h.flame(doom.leftHand(), .12f, k * .7f, .36f, 28, 3, 10, 2, Hex.GREEN);
		if (t > FIST - .25f && t < FIST + 1.4f) {
			for (int i = 0; i < 7; i++) {
				h.tendril(hand, w.at((hash(i, 1, 44) - .5) * .8, .2 + .9 * hash(i, 2, 44), -.3 + .6 * hash(i, 3, 44)),
						new Hex.T().grow((t - FIST + .25f) / .22f).seed(i + 90).wob(.08f).width(.016f).alpha(1 - smooth(FIST + .9f, FIST + 1.4f, t)), Hex.GREEN);
			}
		}
	}

	/** The threads that hold the players. */
	private static void bindings(Hex h, Playing s, float t, Vec3 hand) {
		if (t < HOLD - .3f || t > GONE + .5f) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), gone = clamp((t - GONE - .1f) / .32f);
		for (Entity e : cast(s)) {
			Vec3 p = e.getPosition(partial);
			int i = e.getId() % 97;
			h.binding(p, e.getBbHeight() + .1f, .5f, clamp((t - HOLD) / .5f), i + 3, 1 - gone, Hex.GREEN);
			if (hand != null) {
				for (int k = 0; k < 2; k++) {
					h.tendril(hand, p.add(0, .75 + k * .5, 0), new Hex.T().grow((t - HOLD + .28f) / .28f).seed(i * 5 + k).wob(.07f).width(.013f)
							.alpha((1 - gone) * (1 - smooth(HOLD + 1.2f, HOLD + 2.6f, t))), Hex.GREEN);
				}
			}
			h.flakesUp((j, a, b, c) -> p.add((a - .5) * .9, b * 1.6, (c - .5) * .9), 10, 1.5f, .03f, new Vec3(0, .7, 0), HOLD, GONE, Hex.GREEN);
		}
	}

	// ================================================================ the screen

	@Override
	public void hud(GuiGraphics g, Playing s, float tick) {
		float t = at(s, tick);
		int w = g.guiWidth(), h = g.guiHeight();
		float white = Math.max(Math.max(0, 1 - Math.abs(t - HOLE) * 9) * .55f, Math.max(0, 1 - Math.abs(t - SETTLE) * 9) * .3f);
		if (white > .01f) {
			g.fill(0, 0, w, h, (int) (white * 255) << 24 | 0xFFF3D0);
		}
		float black = Math.max(1 - clamp(tick / 8), smooth(48, 48.35f, t));
		if (black > .01f) {
			g.fill(0, 0, w, h, (int) (black * 255) << 24);
		}
		line(g, w, h, t, 27.9f, 30.7f, 1);
		line(g, w, h, t, 32.0f, 34.4f, 2);
		line(g, w, h, t, 38.1f, 40.3f, 3);
	}

	private static void line(GuiGraphics g, int w, int h, float t, float from, float to, int n) {
		line(g, w, h, t, from, to, "subtitle.projecthero.incursion." + n);
	}

	/** What Doom says. */
	static void line(GuiGraphics g, int w, int h, float t, float from, float to, String key) {
		int a = (int) (255 * inOut(t, from, from + .15f, to - .2f, to));
		if (a < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		List<FormattedCharSequence> rows = mc.font.split(Component.translatable(key), Math.min(w - 40, 320));
		int y = Math.round(h * .88f) - 8 - rows.size() * 11;
		Component name = Component.translatable("subtitle.projecthero.incursion.name").withStyle(ChatFormatting.BOLD);
		g.drawString(mc.font, name, (w - mc.font.width(name)) / 2, y - 13, a << 24 | 0x4CE37A, true);
		for (FormattedCharSequence r : rows) {
			g.drawString(mc.font, r, (w - mc.font.width(r)) / 2, y, a << 24 | 0xFFFFFF, true);
			y += 11;
		}
	}
}
