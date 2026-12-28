package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.GateScene.k;
import static com.projecthero.mod.client.incursion.GateScene.keys;
import static com.projecthero.mod.client.incursion.GateScene.on;
import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.n1;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.client.incursion.ScenePose.v;
import static com.projecthero.mod.incursion.latveria.LatveriaScenes.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Latveria's scenes as the user approved them in the previews 2 (An Earth in the sky), 3 (First step into Latveria), 4 (Doom comes
 * himself), 5 (Thrown out) and 14 (Doom falls), in the previews' own numbers and seconds. Scenes 3, 4 and 14 are set on the hill before the
 * castle: their {@code focus} is the castle drawing's corner. Scenes 2 and 5 are set wherever the player is: x to their right, z behind them.
 */
public final class LatveriaFx implements CinematicFx {
	private static final Vec3 UP = new Vec3(0, 1, 0), SOUTH = new Vec3(0, 0, 1), EAST = new Vec3(1, 0, 0);
	/** Where he comes down; where he is thrown; the first player's place. */
	private static final Vec3 D0 = new Vec3(204.5, 70, 304.2), D1 = new Vec3(203.9, 70, 297.2);
	private static final float[] SNOW = { .62f, .67f, .68f }, EARTH = { .3f, .25f, .17f }, CLOUD = { .7f, .74f, .78f }, FLAKE = { .8f, .84f, .88f };
	private static final float DOOM_AWAY = 4.5f;
	private static final double TX = 120.5;
	private static final ResourceLocation CONTAINER = ResourceLocation.withDefaultNamespace("hud/heart/container"), HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");

	private final Hex hex = new Hex();
	private SceneFigure doom;
	private int owner = -1;
	private PlayerModel<LivingEntity> slim, wide;

	private static float at(Playing s, float tick) {
		return s.script instanceof Cut c ? c.at(tick) : 0;
	}

	/** Black (or cloud) before the picture. */
	private static boolean waits(Playing s, float tick) {
		return s.script instanceof Cut c && tick < c.lead;
	}

	private static boolean hill(Playing s) {
		return s.script == FIRST || s.script == COMES || s.script == FALLS;
	}

	private static boolean hall(Playing s) {
		return s.script == THRONE || s.script == THRONE_SHORT;
	}

	/** A place of the preview in the world. */
	private static Vec3 w(Playing s, double x, double y, double z) {
		if (hill(s)) {
			return new Vec3(s.focus.x + x - 80, s.focus.y + y, s.focus.z + z - 60);
		}
		if (hall(s)) {
			return s.focus.add(x, y, z);
		}
		return s.anchor.add(turn(s, x, y, z));
	}

	private static Vec3 w(Playing s, Vec3 p) {
		return w(s, p.x, p.y, p.z);
	}

	/** x to the player's right, z behind them. */
	private static Vec3 turn(Playing s, double x, double y, double z) {
		Vec3 f = Vec3.directionFromRotation(0, s.yaw);
		return new Vec3(-f.z * x - f.x * z, y, f.x * x - f.z * z);
	}

	private static int cut(float t, float... c) {
		int n = 0;
		while (n < c.length - 1 && t >= c[n + 1] - 1e-4f) {
			n++;
		}
		return n;
	}

	private static Vec3 shake(float t, float[]... hits) {
		double x = 0, y = 0, z = 0;
		for (float[] h : hits) {
			float u = (t - h[0]) / h[2];
			if (u >= 0 && u < 1) {
				float a = h[1] * .28f * (1 - u) * (1 - u);
				x += a * n1(t * 23, 1);
				y += a * n1(t * 25, 2);
				z += a * n1(t * 21, 3);
			}
		}
		return new Vec3(x, y, z);
	}

	// ================================================================ the camera

	private static double[] cam(Playing s, double[] v, Vec3 q) {
		Vec3 eye = w(s, v[1], v[2], v[3]).add(q), to = w(s, v[4], v[5], v[6]).add(q.scale(.6)).subtract(eye);
		return aim(eye, to, v[7]);
	}

	/** Looks only a step ahead, so that hills between here and there never pull the camera forward. */
	private static double[] aim(Vec3 eye, Vec3 to, double fov) {
		Vec3 at = eye.add(to.normalize().scale(.4));
		return new double[] { eye.x, eye.y, eye.z, at.x, at.y, at.z, fov };
	}

	@Override
	public double[] view(Playing s, float tick) {
		float t = at(s, tick);
		if (s.script == SKY) {
			return skyView(s, t);
		}
		if (s.script == THROW || s.script == LAND) {
			Eye e = eye(s, t);
			return aim(e.at, e.look, e.fov);
		}
		if (hall(s)) {
			float[] from = { 0, 3.6f, 5.2f, 7.2f, 9.9f, 11.3f };
			int n = cut(t, from);
			float c = t - from[n];
			return cam(s, switch (n) {
				// over their heads: he and his throne stay in sight whoever stands there, one or eight, the Hulk too
				case 0 -> keys(c, "s", k(0, TX + 3.4, 75.4, 120, TX + .3, 73.8, 88, 46), k(3.6, TX + 2.9, 74.6, 112.5, TX + .4, 73.1, 88, 42));
				case 1 -> keys(c, "s", k(0, TX - 2.4, 71.5, 100.6, TX + .2, 71.6, 109, 50), k(1.6, TX - 1.9, 71.6, 99.8, TX + .2, 71.6, 107, 46));
				case 2 -> keys(c, "s", k(0, TX + .8, 71.2, 101.4, TX, 73.6, 88.7, 44), k(2, TX - .9, 73.1, 94.9, TX, 73.85, 88.7, 40));
				case 3 -> keys(c, "s", k(0, TX + 1.75, 73.12, 93.05, TX - .12, 73.7, 88.85, 36), k(2.7, TX + 1.6, 73.14, 92.65, TX - .12, 73.7, 88.85, 36));
				case 4 -> keys(c, "s", k(0, TX - 1.3, 73.85, 91.05, TX - .26, 74.06, 89, 36), k(1.4, TX - 1.15, 73.9, 90.8, TX - .22, 74.1, 89, 33));
				default -> keys(c, "s", k(0, TX - .9, 73.15, 93.3, TX, 73.9, 89, 42), k(1, TX - 1, 72.9, 93.7, TX, 74.2, 89.3, 44), k(2.7, TX - 1.1, 72.7, 94.3, TX, 74.5, 89.3, 46));
			}, shake(t, new float[] { RISE + 1, .3f, .8f }));
		}
		if (s.script == FIRST) {
			int n = cut(t, 0, 3, 5.4f);
			float c = t - new float[] { 0, 3, 5.4f }[n];
			return cam(s, switch (n) {
				case 0 -> keys(c, "s", k(0, 46, 70, 368, 132, 102, 108, 62), k(3, 96, 82, 308, 150, 108, 108, 56));
				case 1 -> keys(c, "s", k(0, 207.4, 70.7, 321.5, 203.4, 74, 300, 54), k(2.4, 206.4, 71.3, 318.4, 202, 88, 268, 58));
				default -> keys(c, "s", k(0, 201, 78, 220, 204.5, 88, 168, 58), k(2.6, 203, 88, 208, 204.5, 97, 168, 46));
			}, shake(t, new float[] { 6.6f, .35f, 1.2f }));
		}
		if (s.script == COMES) {
			int n = cut(t, 0, 1.7f, 3.2f, 5.4f, 8);
			float c = t - new float[] { 0, 1.7f, 3.2f, 5.4f, 8 }[n];
			return cam(s, switch (n) {
				case 0 -> keys(c, "s", k(0, 206.6, 70.5, 306.4, 204.4, 70.75, 311.5, 50), k(1.7, 205.9, 70.6, 306.2, 204.4, 71.4, 311.5, 46));
				case 1 -> keys(c, "s", k(0, 207.8, 71, 317.5, 204, 76, 300, 62), k(.7, 207.6, 71.05, 317.2, 204.2, 74.4, 302, 60), k(1.5, 207.4, 71.1, 316.9, 204.4, 72, 304, 58));
				case 2 -> keys(c, "s", k(0, 203.2, 70.35, 308.6, 204.5, 71, 304, 50), k(2.2, 203.5, 70.75, 307.9, 204.5, 71.75, 304.2, 44));
				case 3 -> keys(c, "s", k(0, 205.5, 71.95, 307.1, 204.45, 71.95, 304.2, 36), k(2.6, 205.15, 71.95, 306.5, 204.45, 71.95, 304.2, 36));
				default -> keys(c, "s", k(0, 206.3, 72.2, 300.9, 203.8, 71, 311, 56), k(2, 206, 71.8, 301.6, 203.9, 71.1, 309, 52));
			}, shake(t, new float[] { STRIKE, .9f, 1.1f }, new float[] { 8.5f, .25f, .6f }));
		}
		int n = cut(t, 0, 1.9f, 4.4f, 7, 9.3f);
		float c = t - new float[] { 0, 1.9f, 4.4f, 7, 9.3f }[n];
		return cam(s, switch (n) {
			case 0 -> keys(c, "s", k(0, 210.2, 70.8, 306.5, 204.4, 71.3, 305, 56), k(BLOW, 210, 70.9, 305.6, 204.4, 71.3, 304.6, 54), k(1.5, 209.9, 70.95, 305, 204.2, 71, 299.2, 51), k(1.9, 209.8, 71, 304.6, 204.1, 71, 298.4, 50));
			case 1 -> keys(c, "s", k(0, 205.3, 70.5, 300.9, 203.9, 71.2, 297.3, 52), k(.6, 205.2, 70.5, 300.8, 203.9, 70.9, 297.3, 50), k(2.5, 204.9, 70.6, 300.3, 203.9, 70.95, 297.3, 44));
			case 2 -> keys(c, "s", k(0, 202.7, 71.6, 302.6, 204, 71, 297.2, 44), k(2.6, 202.9, 71.4, 301.7, 204, 71, 297.2, 38));
			case 3 -> keys(c, "s", k(0, 201.2, 71.7, 301.4, 203.9, 70.9, 297.2, 50), k(1.1, 201, 72.1, 301.9, 203.9, 70.7, 297.2, 53), k(2.3, 200.8, 72.6, 302.4, 204.3, 71.6, 296.4, 56));
			default -> keys(c, "s", k(0, 206.6, 71.5, 318.6, 203.6, 74.5, 300, 52), k(2.7, 206.9, 73.2, 321.5, 203.2, 78.5, 290, 58));
		}, shake(t, new float[] { BLOW, 1, .7f }, new float[] { KNEELS, .35f, .4f }, new float[] { OUT, .3f, .5f }));
	}

	private static double[] skyView(Playing s, float t) {
		int n = cut(t, 0, 3.6f, 5.7f);
		float c = t - new float[] { 0, 3.6f, 5.7f }[n];
		if (n == 1) { // the Earth itself
			Vec3 eye = clip(s, w(s, -1.6, 2.4 + c * .15, 4)), up = IncursionClient.earthAt(), side = up.cross(UP).normalize();
			return aim(eye, up.add(side.scale(.1)).add(0, -.12 + .03 * c, 0), Mth.lerp(c / 2.1f, 46, 41));
		}
		double[] v = n == 0 ? keys(c, "sss", k(0, 2, .9, 5.9, -.1, 1.7, -1.6, 50), k(1, 1.8, .93, 5.7, -.1, 1.8, -1.6, 53), k(2.9, 1.4, .98, 5.2, -1.5, 8.4, -6.6, 59), k(3.6, 1.3, 1, 5.1, -1.6, 8.7, -6.6, 60))
				: keys(c, "s", k(0, 1, 1.25, -4.3, 0, 1.75, .4, 44), k(2.3, .5, 1.35, -3.6, 0, 1.7, .4, 44));
		Vec3 eye = clip(s, w(s, v[1], v[2], v[3]).add(shake(t, new float[] { 1.15f, .12f, 2 })));
		return aim(eye, w(s, v[4], v[5], v[6]).subtract(eye), v[7]);
	}

	/** In front of a wall between the player and {@code eye}. */
	private static Vec3 clip(Playing s, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return eye;
		}
		Vec3 head = s.anchor.add(0, 1.6, 0);
		HitResult h = mc.level.clip(new ClipContext(head, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
		double d = head.distanceTo(eye);
		return h.getType() == HitResult.Type.MISS ? eye : head.lerp(eye, Math.max(.6, h.getLocation().distanceTo(head) - .3) / d);
	}

	/** Through the player's own eyes. */
	private record Eye(Vec3 at, Vec3 look, float roll, float fov) {
	}

	private static float val(float t, String ease, double[]... k) {
		return (float) keys(t, ease, k)[1];
	}

	private static Eye eye(Playing s, float t) {
		Vec3 at;
		float yaw, pitch, roll, fov;
		if (s.script == THROW) {
			float u = Math.max(0, t - THROWN), f = 1 - (float) Math.exp(-u * 1.15f);
			at = w(s, 6 * f, 1.62 + 170 * f * f + 3 * Math.min(u, 1), 84 * f);
			yaw = .22f * smooth(1.7f, 3, t) * Mth.sin(u * 2);
			pitch = val(t, "s", k(0, .02), k(.6, .06), k(THROWN, -.02), k(1.7, -.12), k(2.4, -.42), k(3.05, -.72));
			roll = val(t, "ssi", k(THROWN, 0), k(1.7, .2), k(2.4, -.22), k(3.05, .7));
			fov = val(t, "sos", k(0, 66), k(THROWN, 62), k(1.4, 88), k(3, 80));
		} else if (t < LANDED) {
			float l = LANDED - CLOUDS, u = t - CLOUDS, f = clamp(u / l);
			at = w(s, Mth.lerp(f, -11.5, 0), .4 + 92 * Math.pow(1 - f, 1.25), 7 * (1 - Math.pow(f, .9)));
			yaw = val(u, "ls", k(0, -1.24), k(l * .5, .26), k(l, .1));
			pitch = val(u, "s", k(0, -1.25), k(l * .35, -1.2), k(l * .7, -1.1), k(l, -.65));
			roll = val(u, "lss", k(0, -1.5), k(l * .5, 2.6), k(l * .8, .5), k(l, .5));
			fov = 86;
		} else {
			float g = t - LANDED;
			at = w(s, 0, val(g, "s", k(0, .38), k(.3, .3), k(1.25, .62)), 0);
			yaw = .1f;
			pitch = val(g, "s", k(0, -.62), k(.5, -.05), k(1.25, .06));
			roll = val(g, "s", k(0, .5), k(.45, .16), k(1.25, .04));
			fov = 74;
		}
		Vec3 q = shake(t, new float[] { .55f, .25f, .6f }, new float[] { THROWN, 1.2f, .9f }, new float[] { LANDED, 1.6f, .7f });
		return new Eye(at.add(q), turn(s, -Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch)), roll, fov);
	}

	@Override
	public float roll(Playing s, float tick) {
		return s.script == THROW || s.script == LAND ? eye(s, at(s, tick)).roll : 0;
	}

	/** Own eyes: no own body in front of them, and the Doom of the scene stands where the real one is. */
	@Override
	public boolean hides(Playing s, Entity e, float tick) {
		if (hall(s)) {
			return e instanceof IncursionDoomEntity;
		}
		return (s.script == THROW || s.script == LAND) && (e.getId() == s.owner || s.mine() && e instanceof IncursionDoomEntity && e.position().distanceTo(s.anchor) < 24);
	}

	// ================================================================ light

	/** How much of the storm is over the hill. */
	private static float storm(Playing s, float t) {
		return s.script == FIRST ? smooth(5.6f, 6.8f, t) : s.script == COMES ? .25f + .75f * smooth(.9f, 2.2f, t) : s.script == FALLS ? 1 - smooth(5.2f, 10.5f, t) : s.script == THROW ? 1 - .55f * smooth(1.6f, 3, t) : 0;
	}

	private static float flash(Playing s, float t) {
		return s.script == COMES && t > STRIKE && t < STRIKE + .6f ? (1 - (t - STRIKE) / .6f) * (hash(Mth.floor(t * 24), 3, 1) > .25f ? 1 : .4f) : 0;
	}

	@Override
	public float[] sky(Playing s, float tick) {
		float t = at(s, tick);
		if (hall(s)) {
			return null;
		}
		if (s.script == SKY) {
			return new float[] { .075f, .09f, .15f, .88f * inOut(t, 0, .4f, 7.4f, 8) };
		}
		float k = storm(s, t), f = flash(s, t);
		return s.script == LAND ? null : new float[] { Mth.lerp(k, .42f, .07f) + .1f * f, Mth.lerp(k, .47f, .105f) + .3f * f, Mth.lerp(k, .52f, .092f) + .15f * f, s.script == FALLS ? .95f * k : .9f };
	}

	@Override
	public float dim(Playing s, float tick) {
		float t = at(s, tick);
		return s.script == SKY ? .3f : hall(s) ? .35f : clamp(.42f * storm(s, t) - .4f * flash(s, t));
	}

	// ================================================================ the people

	private static final ScenePose STAND = ScenePose.REST.arms(v(.14, -1, .06), v(-.14, -1, .06)).legs(v(.09, -1, .03), v(-.09, -1, -.04)),
			GUARD = ScenePose.REST.arms(v(.2, -.45, .75), v(-.1, -.3, .85)).legs(v(.16, -1, -.3), v(-.12, -1, .3)).body(-.25, .08, 0),
			SHIELD = ScenePose.REST.arms(v(-.35, .25, .9), v(.2, .1, .9)).legs(v(.14, -1, -.45), v(-.12, -1, .35)).body(0, .12, 0).head(-.15, 0, 0),
			PUNCH = ScenePose.REST.arms(v(.05, -.02, 1), v(-.45, -.6, -.4)).legs(v(.16, -1, -.5), v(-.12, -.9, .5)).body(.5, .2, 0);

	static ScenePose gait(float ph, float legs, float arms) {
		double a = Math.sin(ph) * legs, q = Math.sin(ph) * arms;
		return ScenePose.REST.legs(v(.05, -Math.cos(a), Math.sin(a)), v(-.05, -Math.cos(a), -Math.sin(a))).arms(v(.14, -Math.cos(q), -Math.sin(q)), v(-.14, -Math.cos(q), Math.sin(q)));
	}

	@Override
	public void pose(PlayerModel<?> m, Playing s, float tick) {
		float t = at(s, tick);
		int i = (int) s.extra;
		ScenePose p = STAND;
		if (s.script == SKY) {
			float up = smooth(1 + i * .2f, 2 + i * .2f, t);
			p = STAND.arms(v(.14, -1, .06 + .02 * Mth.sin(t * 1.7f + i)), v(-.14, -1, .06)).head(Mth.lerp(up, i == 1 ? -.25f : .05f, .6f), Mth.lerp(up, .3f - .35f * (i % 3), .1f), 0);
			if (i == 0) {
				p = ScenePose.mix(p, p.arms(v(.2, .25, 1), v(-.14, -1, .06)), smooth(5.9f, 6.5f, t));
			}
		} else if (s.script == FIRST) {
			float c = Math.max(0, t - 3);
			p = ScenePose.mix(gait(c * 7 + i, .45f, .35f), STAND.head(.22, i % 3 == 1 ? -.1 : i % 3 == 2 ? .12 : 0, 0), smooth(1.2f, 1.7f, c));
		} else if (hall(s)) {
			p = ScenePose.mix(gait(t * 6.2f + i * 1.7f, .5f, .35f).head(.16, i % 3 == 0 ? 0 : i % 3 == 1 ? -.25 * Mth.sin(t * 1.3f + i) : .25 * Mth.sin(t * 1.3f + i), 0), (i == 0 ? STAND : GUARD).head(.24, 0, 0), smooth(4.6f, 5.1f, t));
		} else if (s.script == COMES) {
			float br = Mth.sin(t * 4.2f + i * 1.3f), low = 1 - smooth(1.3f + i * .12f, 1.9f + i * .12f, t), hit = t > STRIKE ? (float) Math.exp(-(t - STRIKE) * 2.2f) : 0;
			ScenePose tired = ScenePose.REST.arms(v(.25, -.85, .45), v(-.2, -.8, .5)).legs(v(.18, -1, -.28), v(-.16, -1, .32)).body(0, .34 + .04 * br, 0).head(.05 + .04 * br, 0, 0);
			p = ScenePose.mix(ScenePose.mix(GUARD, tired, low), SHIELD, clamp(hit * 1.6f));
			if (t > 1.7f && t < 3.2f) {
				p = p.head(.42 * (1 - smooth(STRIKE - .2f, STRIKE, t)), 0, 0);
			}
			p = ScenePose.mix(p, gait(t * 13 + i, .8f, .8f).body(0, .3, 0).head(.2, 0, 0), smooth(8.45f + i * .1f, 8.9f + i * .1f, t));
		} else if (s.script == FALLS) {
			if (t < BLOW) {
				p = ScenePose.mix(gait(t * 13 + i * 2, 1, .95f).body(0, .3, 0).head(.2, 0, 0), PUNCH, smooth(BLOW - .13f, BLOW, t));
			} else {
				p = t > 9.3f ? STAND.head(.3 * smooth(9.8f + i * .2f, 10.5f + i * .2f, t), i % 3 == 1 ? -.15 : i % 3 == 2 ? .2 : 0, 0) : ScenePose.mix(PUNCH, GUARD, smooth(1.25f, 1.8f, t));
			}
		}
		p.apply(m, false);
	}

	private static final ScenePose DOOM = ScenePose.REST.arms(v(.34, -1, .2), v(-.34, -1, .16)).legs(v(.1, -1, .05), v(-.1, -1, -.05)).body(0, -.02, 0).head(-.05, 0, 0),
			DOWN = ScenePose.REST.arms(v(.4, -1, .5), v(-.7, -.2, -.6)).legs(v(.1, -.1, -1), v(-.12, -.5, .9)).body(0, .5, 0).head(-.35, 0, 0),
			ARMS = ScenePose.REST.arms(v(.85, -.55, .35), v(-.85, -.55, .35)).legs(v(.14, -1, .08), v(-.14, -1, -.1)).head(-.02, 0, 0),
			POINT = ScenePose.REST.arms(v(.05, -.12, 1), v(-.36, -1, .16)).legs(v(.12, -1, .14), v(-.12, -1, -.14)).body(.1, 0, 0).head(-.04, .05, 0),
			CAST = ScenePose.REST.arms(v(.1, .02, 1), v(-.4, -.9, .2)).legs(v(.12, -1, .25), v(-.12, -1, -.25)).body(.12, 0, 0).head(-.08, .1, 0),
			HEAVE = ScenePose.REST.arms(v(.75, .75, .3), v(-.45, -.8, .35)).legs(v(.14, -1, -.2), v(-.12, -1, .3)).body(-.15, 0, 0).head(.1, 0, 0),
			HURL = ScenePose.REST.arms(v(.7, .1, .6), v(-.7, .2, .5)).legs(v(.2, -.8, .55), v(-.2, -.8, .5)).body(0, -.2, 0).head(.3, 0, 0),
			BEAT = ScenePose.REST.arms(v(.45, -1, .35), v(-.3, -.9, .6)).legs(v(.22, -1, .12), v(-.3, -.02, 1)).body(0, .34, 0).head(-.4, 0, 0), GLARE = BEAT.body(0, .16, 0).head(.05, -.08, 0),
			VOW = BEAT.arms(v(.1, .35, .95), v(-.3, -1, .1)).body(0, .1, 0).head(.06, 0, 0);
	/** The lower legs of somebody on one knee. */
	private static final float[] SHIN_R = v(.1, -.06, -1), SHIN_L = v(-.12, -1, .02);

	private static ScenePose doomPose(Playing s, float t) {
		if (s.script == COMES) {
			ScenePose p = GateScene.steps(t, "ssssssso", new float[] { STRIKE, 3.7f, 4.8f, 5.6f, 6.4f, 7.4f, 7.9f, 8.2f, 8.55f }, new ScenePose[] { DOWN, DOWN, DOOM, DOOM, POINT, POINT, DOOM, DOOM, ARMS });
			float nod = t > 5.5f && t < 8 ? .025f * Mth.sin(t * 5.1f) * Mth.sin(t * 1.3f) : 0;
			return p.body(p.twist(), p.bend() + Mth.sin(t * 1.5f) * .01, 0).head(p.head()[0] + nod, p.head()[1], 0);
		}
		if (s.script == FALLS) {
			ScenePose p = GateScene.steps(t, "sosssssso", new float[] { 0, BLOW - .02f, BLOW + .12f, 1.6f, KNEELS, 4.3f, 4.9f, 6.2f, 6.6f }, new ScenePose[] { SHIELD, SHIELD, HURL, HURL, BEAT, BEAT, GLARE, GLARE, VOW });
			float nod = t > 4.8f && t < 7 ? .025f * Mth.sin(t * 5.2f) * Mth.sin(t * 1.3f) : 0;
			return p.body(0, p.bend() + Mth.sin(t * 4.6f) * .035, 0).head(p.head()[0] + nod, p.head()[1], 0);
		}
		return GateScene.steps(t, "sosos", new float[] { 0, .25f, .55f, THROWN - .12f, THROWN + .1f }, new ScenePose[] { DOOM, DOOM, CAST, CAST, HEAVE });
	}

	private static boolean doomThere(Playing s, float t) {
		return s.script == COMES && t > STRIKE || s.script == FALLS && t < OUT + 1.2f || s.script == THROW || hall(s);
	}

	private static float gone(float t) {
		return smooth(OUT + .15f, OUT + 1.25f, t);
	}

	private static Vec3 doomAt(Playing s, float t) {
		if (hall(s)) {
			return w(s, ThronePose.ORIGIN).add(0, .42, .44);
		}
		if (s.script == COMES) {
			return w(s, D0);
		}
		if (s.script == FALLS) {
			float u = t - BLOW, sl = u > 0 ? 1 - (float) Math.exp(-u * 3.2f) : 0;
			return w(s, Mth.lerp(sl, D0.x, D1.x), 70 + (u > 0 ? Math.max(0, 1.6 * u * 2.2 - 7 * u * u) * .5 : 0) - 2.3 * gone(t), Mth.lerp(sl, D0.z, D1.z));
		}
		Vec3 p = w(s, 0, 0, -DOOM_AWAY);
		Minecraft mc = Minecraft.getInstance();
		int y = mc.level == null ? 0 : mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
		return Math.abs(y - p.y) < 3 ? new Vec3(p.x, y, p.z) : p;
	}

	private static float doomYaw(Playing s) {
		return hill(s) || hall(s) ? 0 : s.yaw + 180;
	}

	// ================================================================ every tick

	@Override
	public void tick(Playing s, int tick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !CinematicClient.draws(s) || waits(s, tick)) {
			return;
		}
		float t = at(s, tick), before = at(s, tick - 1);
		if (owner != s.owner) {
			doom = null;
			owner = s.owner;
		}
		if (doomThere(s, t)) {
			Vec3 at = doomAt(s, t);
			if (doom == null) {
				doom = new SceneFigure(mc.level, GateScene.DOOM, GateScene.DOOM_CAPE, false, 1.2f, at);
			}
			doom.tick(at, doomYaw(s));
		}
		Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
		if (hall(s)) {
			Vec3 d = w(s, ThronePose.ORIGIN);
			on(before, t, .2f, mc, eye, SoundEvents.AMBIENT_CAVE.value(), .8f, .6f);
			for (float f = .4f; f < 4.8f; f += .52f) {
				on(before, t, f, mc, eye, SoundEvents.DEEPSLATE_TILES_STEP, .5f, .8f);
			}
			on(before, t, 5.3f, mc, d, SoundEvents.WARDEN_HEARTBEAT, 1.4f, .6f);
			on(before, t, 6.4f, mc, d, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, .5f, .5f);
			on(before, t, 9.95f, mc, d, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2f, .6f);
			on(before, t, RISE, mc, d, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.4f, .5f);
			on(before, t, RISE + .9f, mc, d, SoundEvents.FIRECHARGE_USE, 1.3f, .5f);
			on(before, t, RISE + 1.05f, mc, d, SoundEvents.WITHER_SPAWN, .5f, 1.3f);
		} else if (s.script == SKY) {
			on(before, t, 1.1f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, .5f, .5f);
			on(before, t, 1.6f, mc, eye, SoundEvents.WARDEN_AMBIENT, 1, .5f);
			on(before, t, 3.65f, mc, eye, SoundEvents.PORTAL_TRIGGER, .35f, .5f);
			on(before, t, 3.8f, mc, eye, SoundEvents.BELL_BLOCK, 1.2f, .5f);
		} else if (s.script == FIRST) {
			on(before, t, .1f, mc, eye, SoundEvents.ELYTRA_FLYING, .25f, .6f);
			on(before, t, .8f, mc, eye, SoundEvents.BELL_RESONATE, 1, .6f);
			on(before, t, 5.7f, mc, eye, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1, .5f);
			on(before, t, 6.6f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, .9f, .7f);
			on(before, t, 5.8f, mc, eye, SoundEvents.WARDEN_AMBIENT, 1.4f, .5f);
		} else if (s.script == COMES) {
			Vec3 d = w(s, D0);
			on(before, t, 1.8f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, .6f, .6f);
			on(before, t, STRIKE - .1f, mc, d, SoundEvents.TRIDENT_THUNDER.value(), 1.2f, .7f);
			on(before, t, STRIKE, mc, d, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, .6f);
			on(before, t, STRIKE + .05f, mc, d, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, .6f);
			on(before, t, 4.1f, mc, d, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, .8f, .5f);
			on(before, t, 8.3f, mc, d, SoundEvents.FIRECHARGE_USE, 1.4f, .5f);
			on(before, t, 8.4f, mc, d, SoundEvents.WITHER_SPAWN, .5f, 1.4f);
			if (before < STRIKE && t >= STRIKE) {
				chunks(mc, d, 90, .45);
			}
		} else if (s.script == FALLS) {
			Vec3 d = w(s, D1);
			on(before, t, BLOW, mc, w(s, D0), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, .8f);
			on(before, t, BLOW + .02f, mc, w(s, D0), SoundEvents.ANVIL_LAND, .7f, .6f);
			on(before, t, KNEELS, mc, d, SoundEvents.IRON_GOLEM_DAMAGE, 1.2f, .6f);
			on(before, t, OUT - .2f, mc, d, SoundEvents.END_PORTAL_SPAWN, .5f, 1.1f);
			on(before, t, OUT + 1.3f, mc, d, SoundEvents.ENDERMAN_TELEPORT, 1, .5f);
			on(before, t, 9.8f, mc, eye, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, .8f, .9f);
			if (before < BLOW + .25f && t >= BLOW + .25f) {
				chunks(mc, w(s, D1.x, 70, D1.z + 2), 50, .3);
			}
		} else if (s.script == THROW) {
			on(before, t, .1f, mc, eye, SoundEvents.EVOKER_CAST_SPELL, 1.4f, .6f);
			on(before, t, .55f, mc, eye, SoundEvents.CHAIN_PLACE, 1.5f, .6f);
			on(before, t, THROWN, mc, eye, SoundEvents.WARDEN_SONIC_BOOM, 1, .8f);
			on(before, t, THROWN + .1f, mc, eye, SoundEvents.ELYTRA_FLYING, .7f, 1.3f);
		} else {
			on(before, t, CLOUDS + .1f, mc, eye, SoundEvents.ELYTRA_FLYING, .7f, 1.6f);
			on(before, t, LANDED, mc, eye, SoundEvents.GENERIC_EXPLODE.value(), .9f, .7f);
			on(before, t, LANDED, mc, eye, SoundEvents.PLAYER_BIG_FALL, 1.4f, .7f);
			if (before < LANDED && t >= LANDED) {
				chunks(mc, w(s, 0, .1, -1.2), 60, .3);
			}
		}
	}

	/** Bits of the ground there. */
	private static void chunks(Minecraft mc, Vec3 at, int n, double speed) {
		var b = mc.level.getBlockState(BlockPos.containing(at.x, at.y - .5, at.z));
		if (b.isAir()) {
			b = Blocks.SNOW_BLOCK.defaultBlockState();
		}
		for (int i = 0; i < n; i++) {
			double a = mc.level.random.nextDouble() * Math.PI * 2, r = mc.level.random.nextDouble() * 1.4;
			mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, b), true, at.x + Math.cos(a) * r, at.y + .2, at.z + Math.sin(a) * r, Math.cos(a) * speed, speed * (1 + mc.level.random.nextDouble()), Math.sin(a) * speed);
		}
	}

	@Override
	public void end(Playing s) {
		if (owner == s.owner) {
			doom = null;
			owner = -1;
		}
	}

	// ================================================================ what is solid

	@Override
	public void solid(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = at(s, tick), partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		if (doom != null && CinematicClient.draws(s) && doomThere(s, t)) {
			if (hall(s)) {
				seated(ctx, buffers, s, t, partial);
				buffers.endBatch();
				return;
			}
			float dark = s.script == COMES ? .97f * (1 - smooth(STRIKE, STRIKE + 1.4f, t)) : .1f,
					blow = s.script == COMES ? clamp(.2f + .7f * (float) Math.exp(-(t - STRIKE) * 1.4f) + .35f * smooth(8.2f, 8.6f, t)) : s.script == FALLS ? .15f + .7f * inOut(t, BLOW, BLOW + .15f, 1.4f, 2.2f) : .45f;
			float down = s.script == FALLS ? smooth(1.7f, KNEELS, t) : 0;
			doom.shins(down <= 0 ? null : SHIN_R, down <= 0 ? null : SHIN_L, down);
			doom.lean(s.script == FALLS ? -.5f * inOut(t, BLOW, BLOW + .12f, 1.6f, KNEELS) : 0);
			doom.render(ctx.matrixStack(), buffers, ctx.camera().getPosition(), doomAt(s, t), doomYaw(s), doomPose(s, t), dark, blow, 6, partial);
		}
		if (s.mine() && (s.script == THROW || s.script == LAND)) {
			ownBody(ctx, buffers, s, t);
		}
		buffers.endBatch();
	}

	private static float talks(float t, float a, float b) {
		return inOut(t, a, a + .1f, b - .2f, b) * Mth.sin(t * 5.3f) * Mth.sin(t * 1.4f);
	}

	/** Scene 13: him on his throne, then on his feet. */
	private void seated(WorldRenderContext ctx, MultiBufferSource buffers, Playing s, float t, float partial) {
		float r = clamp((t - RISE) / 1.3f), up = smooth(6, 6.9f, t), key = smooth(5.6f, 7.4f, t);
		Vec3 at = ThronePose.place(doom, w(s, ThronePose.ORIGIN), r);
		ScenePose p = ThronePose.pose(r, -.22f * (1 - up) + .03f * (talks(t, 6.6f, 9) + talks(t, 10, 11.4f)) + .1f * smooth(9.9f, 10.4f, t), -.1f * smooth(10, 10.5f, t), .05f * smooth(8.2f, 8.8f, t), .012f * Mth.sin(t * 1.5f));
		doom.render(ctx.matrixStack(), buffers, ctx.camera().getPosition(), at, 0, p, Mth.lerp(key, .6f, .1f), .05f + .4f * r, 8, partial);
	}

	private void throne(Hex h, Playing s, float t) {
		h.groundFog(w(s, TX, 70, 104), 15, 60, .14f, .4f, 1.6f, new float[] { .12f, .16f, .1f });
		if (doom == null) {
			return;
		}
		float r = clamp((t - RISE) / 1.3f), k = smooth(.6f, 1, r), u = t - RISE - 1.05f;
		doom.eyes(h, .45f + .55f * (t < 3.6f ? 1 : smooth(9.9f, 10.5f, t)), Hex.GREEN);
		if (k > 0) {
			h.flame(doom.rightHand(), .22f * k, k, k, 60, 5, 18, 1, Hex.GREEN);
			h.flame(doom.leftHand(), .22f * k, k, k, 60, 5, 18, 2, Hex.GREEN);
		}
		if (u > 0) {
			Vec3 o = w(s, ThronePose.ORIGIN).add(0, .06, 1);
			h.shock(o, UP, .05f + 15 * out(clamp(u / .9f)), .6f, Hex.GREEN.mid(), 1.1f * (1 - clamp(u / .9f)));
			h.murk(o, 3, 2.4f, 46, .5f * smooth(0, .5f, u), .8f);
		}
	}

	private static ScenePose flail(float t, int i) {
		float f = 9 + i * 1.7f;
		return ScenePose.REST.arms(v(.7, .2 + .25 * Mth.sin(t * f), .75), v(-.7, .15 + .25 * Mth.sin(t * f + 2), .75)).legs(v(.2, -.5 + .3 * Mth.sin(t * 8), .9), v(-.2, -.5 + .3 * Mth.sin(t * 8 + 2.5f), .9));
	}

	/** Their own arms and legs, in their own skin, before their own eyes. */
	private void ownBody(WorldRenderContext ctx, MultiBufferSource buffers, Playing s, float t) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		PlayerSkin skin = ((AbstractClientPlayer) p).getSkin();
		boolean thin = skin.model() == PlayerSkin.Model.SLIM;
		if (slim == null) {
			slim = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
			wide = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
			slim.young = wide.young = false;
		}
		PlayerModel<LivingEntity> m = thin ? slim : wide;
		ScenePose pose = s.script == LAND ? t >= LANDED ? ScenePose.REST.arms(v(.35, -.35, .95), v(-.4, -.4, .9)) : flail(t, 1)
				: t < .55f ? ScenePose.REST.arms(v(.35, -.5, .85), v(-.3, -.45, .9)) : ScenePose.mix(ScenePose.REST.arms(v(.3, -.35, .95), v(-.3, -.35, .95)), flail(t, 0), smooth(.55f, 1.3f, t));
		pose.apply(m, true);
		m.setAllVisible(false);
		m.rightArm.visible = m.leftArm.visible = m.rightSleeve.visible = m.leftSleeve.visible = true;
		m.rightLeg.visible = m.leftLeg.visible = m.rightPants.visible = m.leftPants.visible = s.script == THROW && t > THROWN || s.script == LAND && t < LANDED;
		Camera cam = ctx.camera();
		PoseStack q = ctx.matrixStack();
		int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(cam.getPosition()));
		q.pushPose();
		q.mulPose(cam.rotation());
		q.mulPose(Axis.ZP.rotation(-eye(s, t).roll));
		q.scale(.9375f, .9375f, .9375f);
		q.scale(-1, -1, 1);
		q.translate(0, .3f, .12f);
		m.renderToBuffer(q, buffers.getBuffer(RenderType.entityTranslucent(skin.texture())), LightTexture.pack(LightTexture.block(light), Math.max(8, LightTexture.sky(light))), OverlayTexture.NO_OVERLAY);
		q.popPose();
	}

	// ================================================================ magic and weather

	@Override
	public void world(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick)) {
			return;
		}
		float t = at(s, tick);
		Hex h = hex;
		Camera cam = ctx.camera();
		h.begin(cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t);
		if (CinematicClient.draws(s)) {
			if (hall(s)) {
				throne(h, s, t);
			} else if (s.script == FIRST) {
				first(h, s, t);
			} else if (s.script == COMES) {
				comes(h, s, t);
			} else if (s.script == FALLS) {
				falls(h, s, t);
			} else if (s.script == THROW) {
				cast(h, s, t);
			}
		}
		if (s.mine() && !hall(s)) {
			Vec3 eye = cam.getPosition(), f = new Vec3(cam.getLookVector()), up = new Vec3(cam.getUpVector()), right = new Vec3(cam.getLeftVector()).scale(-1);
			float k = storm(s, t);
			if (s.script == SKY) {
				tornClouds(h, eye, t);
			} else if (s.script == FIRST) {
				snow(h, eye, t, 200, new Vec3(1.2, -1.7, .5), 13, .55f + .2f * k);
			} else if (s.script == COMES) {
				snow(h, eye, t, 220, new Vec3(1.6 + 1.4 * k, -1.7, .6), 12, .75f);
			} else if (s.script == FALLS) {
				snow(h, eye, t, 220, new Vec3(Mth.lerp(1 - k, 2.6, .5), Mth.lerp(1 - k, -1.8, -.9), .5), 12, .75f * (.5f + .5f * k));
			} else {
				if (s.script == THROW) {
					snow(h, eye, t, 160, turn(s, 1.6, -1.7, t > THROWN ? 14 : .6), 12, .7f);
				}
				air(h, eye, f, right, up, t, s.script == THROW);
			}
		}
		h.flush(ctx.matrixStack(), Minecraft.getInstance().renderBuffers().bufferSource());
	}

	/** Snow in the air round the camera. */
	private static void snow(Hex h, Vec3 eye, float t, int n, Vec3 wind, double r, float a) {
		for (int i = 0; i < n; i++) {
			double sp = 1 + .5 * hash(i, 4, 88), w = r * 2, x = hash(i, 1, 88) * w + wind.x * t * sp + Mth.sin(t * 1.3f + i) * .3, y = hash(i, 2, 88) * w + wind.y * t * sp, z = hash(i, 3, 88) * w + wind.z * t * sp + Mth.sin(t * 1.3f + i) * .3;
			Vec3 p = new Vec3(Mth.positiveModulo(x - eye.x, w) - r, Mth.positiveModulo(y - eye.y, w) - r, Mth.positiveModulo(z - eye.z, w) - r);
			if (p.lengthSqr() > 1.5) {
				h.puff(eye.add(p), .03f + .045f * hash(i, 5, 88) * hash(i, 6, 88), FLAKE, a);
			}
		}
	}

	/** The clouds that hid it, driven apart. */
	private static void tornClouds(Hex h, Vec3 eye, float t) {
		if (t > 3.6f) {
			return;
		}
		Vec3 e = IncursionClient.earthAt(), x = e.cross(UP).normalize(), y = x.cross(e);
		float a = smooth(1.2f, 3, t);
		for (int i = 0; i < 90; i++) {
			double an = hash(i, 1, 5) * Mth.TWO_PI, o = 1 + 1.7 * a * (.5 + hash(i, 4, 5)), r = 20 * Math.sqrt(hash(i, 2, 5)) * o;
			h.puff(eye.add(e.scale(70 + 6 * hash(i, 6, 5))).add(x.scale(Math.cos(an) * r)).add(y.scale(Math.sin(an) * r * .8)), 5.4f + 3.4f * hash(i, 3, 5),
					Hex.mix(new float[] { .1f, .115f, .15f }, new float[] { .2f, .18f, .19f }, hash(i, 5, 5)), .85f * (1 - a * .92f));
		}
	}

	/** Air rushing by, and the bank of cloud between the two lands. */
	private static void air(Hex h, Vec3 eye, Vec3 f, Vec3 right, Vec3 up, float t, boolean away) {
		if (t > THROWN - .1f && t < LANDED) {
			for (int i = 0; i < 46; i++) {
				double a = hash(i, 1, 41) * Mth.TWO_PI, r = 1.6 + 2.2 * hash(i, 2, 41), z = Mth.positiveModulo(hash(i, 3, 41) + t * (away ? -1.6 : 1.6), 1) * 14 - 2;
				Vec3 c = eye.add(f.scale(z)).add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
				h.ribbon(new Vec3[] { c, c.add(f.scale(1.6)) }, 2, q -> .012f, new float[] { .35f, .42f, .42f }, .5f, q -> .45f * smooth(THROWN - .1f, THROWN + .3f, t));
			}
		}
		float cl = away ? smooth(2.35f, 2.95f, t) : 1 - smooth(3.1f, 3.55f, t);
		for (int i = 0; i < 60 && cl > 0; i++) {
			double z = Mth.positiveModulo(hash(i, 1, 51) + t * 1.1, 1) * 26 + 2, a = hash(i, 2, 51) * Mth.TWO_PI, r = z * .9 * Math.sqrt(hash(i, 3, 51));
			h.puff(eye.add(f.scale(28 - z)).add(right.scale(Math.cos(a) * r * 1.4)).add(up.scale(Math.sin(a) * r)), 5 + 4 * hash(i, 4, 51), CLOUD, .5f * cl);
		}
		h.flakesUp((i, a, b, z) -> eye.add(f.scale(1.2 + 2 * z)).add(right.scale((a - .5) * 3)).add(up.scale((b - .7) * 2)), 24, 1.2f, .025f, up.scale(away ? 5 : t < LANDED ? 6 : .8), -99, 99, Hex.GREEN);
	}

	private static void first(Hex h, Playing s, float t) {
		if (t < 5.4f) {
			return;
		}
		float k = smooth(5.6f, 6.8f, t);
		for (double x : new double[] { 196, 213 }) { // green fire on both sides of the window over his gate
			Vec3 p = w(s, x, 97, 173.5);
			float f = k * (.8f + .2f * Mth.sin(t * 23 + (float) x));
			h.glow(p, 5.5f * f, Hex.GREEN.mid(), .55f, f);
			h.glow(p, 2.2f * f, Hex.GREEN.hot(), 1, f);
			h.flame(p.add(0, .4, .3), 1.1f, .8f * k, 4, 40, 5, 26, (int) x, Hex.GREEN);
		}
		h.flakesUp((i, a, b, z) -> w(s, 204.5 + (a - .5) * 26, 84 + b * 20, 175 + z * 5), Math.round(130 * k), 3, .16f, new Vec3(.8, .9, .8), 5.4f, 99, Hex.GREEN);
		for (int i = 0; i < 3; i++) {
			if (hash(Mth.floor(t * 11), i, 3) < .3f * k) {
				h.bolt(w(s, 174 + i * 30, 190, 130), w(s, 180 + i * 24, 125, 150), .16f, 5, Hex.GREEN, 1, i, 14);
			}
		}
	}

	private void comes(Hex h, Playing s, float t) {
		float u = t - STRIKE, up = smooth(8.2f, 8.6f, t);
		Vec3 d = w(s, D0);
		h.flakesUp((i, a, b, z) -> w(s, 204 + (a - .5) * 4, 70 + b * .3, 308 + (z - .5) * 3), Math.round(60 * (1 - smooth(1, 3, t)) + 6), 2.6f, .05f, new Vec3(.5, .8, .1), -99, 99, Hex.GREEN);
		if (u > -.18f && u < .5f) {
			for (int i = 0; i < 5; i++) {
				h.bolt(d.add((i - 2) * 6, 100, -26), d.add((i - 2) * .25, .1, 0), i == 2 ? .3f : .11f, 6, Hex.GREEN, u < 0 ? .5f : 1 - u / .5f, i, 18);
			}
		}
		if (u <= 0) {
			return;
		}
		h.shock(d.add(0, .12, 0), UP, .05f + 15 * out(clamp(u / .8f)), .9f, Hex.GREEN.mid(), 1.2f * (1 - clamp(u / .8f)));
		h.shock(d.add(0, 1, 0), UP, .05f + 22 * out(clamp(u / 1.1f)), .7f, SNOW, .5f * (1 - clamp(u / 1.1f)));
		h.dust(d, u, 9, 110, 2.6f, .45f, SNOW);
		h.flakeBurst(d.add(0, .8, 0), u, 260, 9, 3, new Vec3(.4, .6, .4), new Vec3(0, 2, 0), .08f, Hex.GREEN);
		if (u < .4f) {
			h.glow(d.add(0, 1, 0), 9 * (1 - u / .4f), Hex.GREEN.hot(), 1.6f, 1);
		}
		h.murk(d.add(0, -.1, -.7), 1.8f, 3.2f, 70, (1 - smooth(3.6f, 6, t)) * .85f, 1);
		h.groundFog(w(s, 204, 70, 305), 13, 70, .24f * smooth(STRIKE, STRIKE + 1, t), .6f, 1.5f, new float[] { .13f, .18f, .16f });
		for (int i = 0; i < 9; i++) {
			double an = i * .7 + .2, r = 2.2 + hash(i, 1, 6) * 2;
			h.vein(d.add(Math.cos(an) * .4, .04, Math.sin(an) * .4), d.add(Math.cos(an) * r, .04, Math.sin(an) * r), out(clamp(u / .5f)), i, .022f, .1f, UP, Hex.GREEN);
		}
		if (doom != null) {
			doom.eyes(h, smooth(3.9f, 4.2f, t), Hex.GREEN);
			float k = Math.max(.35f * smooth(4.2f, 5, t), up);
			h.flame(doom.rightHand(), .13f + .07f * up, k, .5f + .5f * up, 60, 5, 18, 1, Hex.GREEN);
			h.flame(doom.leftHand(), .13f + .07f * up, k, .5f + .5f * up, 60, 5, 18, 2, Hex.GREEN);
		}
	}

	private void falls(Hex h, Playing s, float t) {
		float u = t - BLOW, fire = (1 - smooth(2.8f, 4.2f, t)) * (hash(Mth.floor(t * 20), 3, 1) < .35f * smooth(1.2f, 3, t) ? .25f : 1);
		Vec3 d0 = w(s, D0), d1 = w(s, D1);
		if (u > 0 && u < 2.5f) {
			h.shock(d0.add(0, 1.2, 0), SOUTH, .05f + 9 * out(clamp(u / .5f)), .5f, new float[] { .7f, .75f, .8f }, 1 - clamp(u / .5f));
			h.sparks(d0.add(0, 1.3, .3), u, 70, 11, .7f, Hex.YELLOW, 1);
			h.flakeBurst(d0.add(0, 1.2, 0), u, 180, 7, 2.4f, new Vec3(.4, .6, .4), new Vec3(0, 0, -4), .07f, Hex.GREEN);
			h.dust(d0.lerp(d1, 1 - Math.exp(-u * 3.2)), u, 4, 60, 1.7f, .4f, SNOW);
		}
		if (doom != null && doomThere(s, t) && t < OUT + .9f) {
			doom.eyes(h, t < 4.6f ? .2f + .8f * fire : 1, Hex.GREEN);
			for (int q = 0; q < 2; q++) {
				Vec3 p = q == 0 ? doom.rightHand() : doom.leftHand();
				if (fire > .02f && t < 4.2f) {
					h.flame(p, .16f, fire * .9f, .6f, 56, 4, 16, q + 1, Hex.GREEN);
				} else if (t < 6.5f) { // burnt out: only smoke
					for (int i = 0; i < 5; i++) {
						float c = (t * .7f + i / 5f) % 1;
						h.puff(p.add(.1 * c, .1 + c * .8, 0), .07f + .16f * c, new float[] { .13f, .15f, .14f }, .4f * (1 - c));
					}
				}
			}
			if (t > 6.5f) {
				h.flame(doom.rightHand(), .1f, .5f * smooth(6.5f, 6.8f, t), .4f, 40, 3, 12, 4, Hex.GREEN);
			}
		}
		float g = smooth(OUT - .35f, OUT + .1f, t) * (1 - smooth(OUT + 1.25f, OUT + 1.6f, t));
		if (g > 0) { // the way home
			Vec3 c = d1.add(0, .06, 0);
			h.portal(c, UP, EAST, SOUTH, 1.7f * g, true, t * 2, .05f, 0, 0);
			h.flakesUp((i, a, b, z) -> c.add(Math.cos(a * 6.28) * 1.6 * g, b * .2, Math.sin(a * 6.28) * 1.6 * g), 60, 1.6f, .055f, UP, OUT - .3f, 99, Hex.GREEN);
		}
		float clear = 1 - storm(s, t);
		for (int i = 0; i < 6 && clear > .15f; i++) { // the sun through the clouds
			Vec3 a = w(s, 150 + i * 20, 215, 250 + (i % 3) * 22), b = a.add(55, -150, -50);
			float al = .3f * smooth(.15f, .7f, clear) * (t > 9.3f ? 1 : .4f);
			h.ribbon(new Vec3[] { a, a.lerp(b, .5), b }, 3, q -> 9 + 4 * hash((int) a.x, 2, 2), new float[] { .16f, .14f, .09f }, 1, q -> al);
		}
	}

	/** Doom's magic takes hold of them. */
	private void cast(Hex h, Playing s, float t) {
		if (doom == null) {
			return;
		}
		doom.eyes(h, 1, Hex.GREEN);
		Vec3 hand = doom.rightHand();
		h.flame(hand, .2f, smooth(.35f, .6f, t), .7f, 80, 8, 24, 1, Hex.GREEN);
		h.flame(doom.leftHand(), .12f, .6f, .4f, 36, 3, 8, 2, Hex.GREEN);
		if (t > .5f && t < 2.6f) {
			Eye e = eye(s, t);
			Vec3 b = e.at.add(e.look.scale(.9)).add(0, -.5, 0);
			for (int i = 0; i < 9; i++) {
				h.tendril(hand, b.add(turn(s, (hash(i, 1, 4) - .5) * 1.1, (hash(i, 2, 4) - .6) * .8, 0)),
						new Hex.T().grow((t - .5f - i * .02f) / .16f).seed(i).wob(.06f).width(.012f + .02f * smooth(1.2f, 1.6f, t)).alpha(1 - smooth(1.9f, 2.6f, t)), Hex.GREEN);
			}
		}
		if (t > THROWN) {
			h.dust(s.anchor, t - THROWN, 6, 50, .9f, .4f, SNOW);
		}
	}

	// ================================================================ the screen

	@Override
	public void hud(GuiGraphics g, Playing s, float tick) {
		float t = at(s, tick);
		int w = g.guiWidth(), h = g.guiHeight();
		if (s.script == THROW || s.script == LAND) {
			boolean wait = waits(s, tick);
			float cl = s.script == THROW ? smooth(2.35f, 3.0f, t) : wait ? 1 : 1 - smooth(3.1f, 3.55f, t), white = s.script == THROW ? .75f * cl * cl * cl + .25f * smooth(2.85f, 3.0f, t) : wait ? 1 : cl * cl * cl;
			fill(g, w, h, white, 0xC4CCD4);
			float g0 = t - LANDED;
			if (s.script == LAND) {
				fill(g, w, h, Math.max(.85f * Math.max(0, 1 - Math.abs(g0) * 9), smooth(5.7f, 5.95f, t)), 0);
			}
			hearts(g, w, h, t < .7f ? 10 : t < LANDED ? 9 : 2, g0 > 0 && g0 < .6f ? 1 - g0 / .6f : 0, 1 - smooth(5.7f, 5.95f, t));
			return;
		}
		if (s.script == COMES) {
			fill(g, w, h, Math.max(0, 1 - Math.abs(t - STRIKE) * 12) * .5f, 0xD8FFE0);
		} else if (s.script == FALLS) {
			fill(g, w, h, Math.max(0, 1 - Math.abs(t - BLOW) * 14) * .3f, 0xFFFFFF);
		}
		Cut c = (Cut) s.script;
		fill(g, w, h, Math.max(1 - smooth(0, .4f, waits(s, tick) ? 0 : (tick - c.lead) / 20), smooth(c.to - .35f, c.to - .05f, t)), 0);
		if (hall(s)) {
			GateScene.line(g, w, h, t, 6.5f, 9.1f, "subtitle.projecthero.latveria.kneel");
			GateScene.line(g, w, h, t, 9.95f, 11.6f, "subtitle.projecthero.latveria.fall");
		} else if (s.script == SKY) {
			headline(g, w, h, .62f, inOut(t, 3.9f, 4.3f, 5.4f, 5.7f), Component.translatable("subtitle.projecthero.incursion.sky", IncursionClient.days()), Component.translatable("subtitle.projecthero.incursion.sky2"));
		} else if (s.script == FIRST) {
			headline(g, w, h, .2f, inOut(t, .7f, 1.1f, 2.5f, 2.9f), Component.translatable("title.projecthero.latveria"), Component.translatable("title.projecthero.latveria.sub"));
			GateScene.line(g, w, h, t, 5.7f, 7.8f, "subtitle.projecthero.latveria.first");
		} else if (s.script == COMES) {
			GateScene.line(g, w, h, t, 5.6f, 7.9f, "subtitle.projecthero.latveria.comes");
		} else {
			GateScene.line(g, w, h, t, 4.7f, 6.95f, "subtitle.projecthero.latveria.falls");
			headline(g, w, h, .2f, inOut(t, 9.8f, 10.2f, 11.3f, 11.7f), Component.translatable("subtitle.projecthero.latveria.beaten"), null);
		}
	}

	private static void fill(GuiGraphics g, int w, int h, float a, int rgb) {
		if (a > .004f) {
			g.fill(0, 0, w, h, (int) (Math.min(1, a) * 255) << 24 | rgb);
		}
	}

	static void headline(GuiGraphics g, int w, int h, float y, float a, Component big, Component small) {
		int al = (int) (255 * a);
		if (al < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int top = Math.round(h * y);
		g.fillGradient(0, top - 26, w, top + 10, 0, al * 45 / 100 << 24);
		g.fillGradient(0, top + 10, w, top + 46, al * 45 / 100 << 24, 0);
		float k = Math.min(3.4f, (w - 30f) / mc.font.width(big));
		g.pose().pushPose();
		g.pose().translate(w / 2f, top - 8, 0);
		g.pose().scale(k, k, 1);
		g.drawString(mc.font, big, -mc.font.width(big) / 2, 0, al << 24 | 0xFFFFFF, true);
		g.pose().popPose();
		if (small != null) {
			float q = Math.min(1.4f, (w - 30f) / mc.font.width(small));
			g.pose().pushPose();
			g.pose().translate(w / 2f, top + 24, 0);
			g.pose().scale(q, q, 1);
			g.drawString(mc.font, small, -mc.font.width(small) / 2, 0, al << 24 | 0xE8ECEC, true);
			g.pose().popPose();
		}
	}

	private static void hearts(GuiGraphics g, int w, int h, int n, float jolt, float a) {
		if (a < .05f) {
			return;
		}
		int x = w / 2 - 91, y = h - 39;
		g.setColor(1, 1, 1, a);
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		for (int i = 0; i < 10; i++) {
			int q = y + Math.round(n1(System.nanoTime() / 1e9 % 1000 * 23 + i * 7, i) * 4 * jolt);
			g.blitSprite(CONTAINER, x + i * 8, q, 9, 9);
			if (i < n) {
				g.blitSprite(HEART, x + i * 8, q, 9, 9);
			}
		}
		g.setColor(1, 1, 1, 1);
	}
}
