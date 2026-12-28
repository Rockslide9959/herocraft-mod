package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.BentPose.v;
import static com.projecthero.mod.client.incursion.GateScene.gait;
import static com.projecthero.mod.client.incursion.GateScene.k;
import static com.projecthero.mod.client.incursion.GateScene.keys;
import static com.projecthero.mod.client.incursion.GateScene.on;
import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.n1;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.incursion.machines.MachineScenes.ALARM;
import static com.projecthero.mod.incursion.machines.MachineScenes.FALL;
import static com.projecthero.mod.incursion.machines.MachineScenes.GETS_UP;
import static com.projecthero.mod.incursion.machines.MachineScenes.LINK_HOME;
import static com.projecthero.mod.incursion.machines.MachineScenes.LINK_THERE;
import static com.projecthero.mod.incursion.machines.MachineScenes.SAVED;
import static com.projecthero.mod.incursion.machines.MachineScenes.SENSES_DOOM;
import static com.projecthero.mod.incursion.machines.MachineScenes.SENSES_WITCHES;

import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.client.doctordoom.DoombotRenderer;
import com.projecthero.mod.incursion.latveria.LatveriaLab;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.machines.MachineEntity;
import com.projecthero.mod.incursion.machines.MachineScenes;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.SuperiorEntity;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the scenes round the two machines as the user approved them (previews 8 to 12 and "He gets back up"), in the previews' numbers and seconds,
 * from the machine's foot: x to the right, z towards the players. Everybody sees the half that happens on their own Earth, see {@link #clock}.
 */
final class MachineFx implements CinematicFx {
	private static final float F = 10, RED = 2.95f, HOME_ON = 2, THERE_ON = 4.3f, MEET = 7, TOUCH = 1.35f, DIES = 3.1f, OPENS = 1.9f, GO = 1.75f, FREE = 3, LANDS = 6.65f;
	private static final float SPACE_UP = 3000, SC = .3f, R0 = 62;
	private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1), GATE = new Vec3(0, 2.6, -10.1), WAY = new Vec3(3.6, 1.9, -1.4);
	private static final Vector3f SUN = new Vector3f(-.75f, .28f, .6f).normalize();
	/** Where his Earth hangs in these pictures. */
	private static final Vec3 HIS = new Vec3(-.107, .488, -.867).normalize();
	private static final float[] CLAWS = { 11.5f, 11.7f, 11.9f, 12.1f }, CLAWS2 = { 4.6f, 4.8f, 5, 5.2f }, DUST = { .43f, .41f, .39f };
	private static final Hex.Ink[] INKS = { Hex.SCARLET, Hex.GREEN, Hex.BLUE };
	private static final ResourceLocation[] SKINS = { HeliodorRenderer.SKIN, com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/emerald.png"), com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/amethyst.png") },
			CAPES = { HeliodorRenderer.CAPE, com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/emerald_cape.png"), com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/amethyst_cape.png") };

	private static final ScenePose STAND = ScenePose.REST.legs(v(.09, -1, .03), v(-.09, -1, -.04)),
			GUARD = new ScenePose(v(.2, -.45, .75), v(-.1, -.3, .85), v(.16, -1, -.3), v(-.12, -1, .3), v(0, 0, 0), -.25f, .08f, 0),
			SHIELD = new ScenePose(v(-.35, .25, .9), v(.2, .1, .9), v(.14, -1, -.45), v(-.12, -1, .35), v(-.15, 0, 0), 0, .12f, 0),
			UPWARDS = STAND.head(.45, 0, 0), PRESS = new ScenePose(v(-.1, -.25, 1), v(-.2, -.95, .3), v(.14, -1, -.3), v(-.12, -1, .35), v(.1, 0, 0), 0, .4f, 0),
			CARRY = new ScenePose(v(-.1, -.5, .6), v(.1, -.5, .6), v(.14, -1, .1), v(-.14, -1, -.12), v(-.1, 0, 0), 0, .22f, 0),
			PRONE = new ScenePose(v(.5, -.9, 1), v(-.6, -.8, .7), v(.18, -1, -.1), v(-.2, -1, .1), v(.95, .1, 0), 0, 0, 0),
			FALLEN = new ScenePose(v(.8, -.6, 0), v(-.6, -.8, 0), v(.2, -1, 0), v(-.12, -1, 0), v(0, .5, 0), 0, 0, 0),
			JOY = new ScenePose(v(.25, 1, .15), v(-.35, -.7, .5), v(.18, -1, 0), v(-.18, -1, 0), v(.3, 0, 0), 0, 0, 0),
			TIRED = new ScenePose(v(-.55, -.35, .8), v(.55, -.4, .8), v(.1, -1, 0), v(-.1, -1, 0), v(0, 0, 0), 0, .16f, 0),
			FOLDS = new ScenePose(v(-.75, -.45, .72), v(.75, -.6, .7), v(.1, -1, .04), v(-.1, -1, -.04), v(.04, 0, 0), 0, 0, 0),
			DOOM = new ScenePose(v(.34, -1, .2), v(-.34, -1, .16), v(.1, -1, .05), v(-.1, -1, -.05), v(-.05, 0, 0), 0, -.02f, 0),
			TOUCHES = new ScenePose(v(-.06, .02, 1), v(-.34, -1, .16), v(.1, -1, .16), v(-.12, -1, -.14), v(-.04, 0, 0), .1f, 0, 0),
			SWINGS = new ScenePose(v(.7, .55, -.35), v(-.4, -.7, .4), v(.12, -1, .2), v(-.12, -1, -.2), v(.02, 0, 0), -.3f, 0, 0),
			LUNGES = new ScenePose(v(.12, .1, 1), v(-.5, -.7, -.3), v(.14, -1, -.45), v(-.12, -.95, .45), v(.02, 0, 0), .35f, .14f, 0),
			FLOATS = new ScenePose(v(.55, -.8, .25), v(-.55, -.8, .25), v(.06, -1, -.06), v(-.06, -1, .02), v(.02, 0, 0), 0, 0, 0),
			CASTS = new ScenePose(v(.35, .15, .9), v(-.35, .05, .95), v(.1, -1, -.12), v(-.1, -1, .1), v(0, 0, 0), 0, .06f, 0),
			RAISES = new ScenePose(v(.75, .45, .35), v(-.75, .45, .35), v(.08, -1, -.08), v(-.08, -1, .05), v(.06, 0, 0), 0, 0, 0);
	private static final BentPose HE_STANDS = BentPose.of(v(.12, -1, .05), v(-.12, -1, .05), v(.09, -1, .03), v(-.09, -1, -.04)), HE_WORKS = BentPose.of(v(.16, -.35, 1), v(-.2, -.2, 1), v(.16, -1, .1), v(-.16, -1, -.1)),
			HE_OPENS = BentPose.of(v(.7, -.55, .4), v(-.7, -.55, .4), v(.3, -1, .2), v(-.3, -1, -.2)).body(0, .2, 0).head(.08, 0, 0),
			HE_LIES = BentPose.of(v(.5, -.55, 1.1), v(-.55, -.6, 1), v(.18, -1, -.1), v(-.2, -1, .1)).whole(1.36f, 0, 0, 0).head(-.25, .15, 0),
			HE_PUSHES = BentPose.of(v(.4, -1, .6), v(-.4, -1, .6), v(.2, -.1, -1), v(-.25, -.5, .85)).body(0, .5, 0).head(.3, 0, 0),
			HE_LEAPS = BentPose.of(v(.55, .3, .85), v(-.6, .35, .8), v(.35, -.5, .7), v(-.3, -.8, -.45)).body(0, .3, 0).head(.2, 0, 0),
			HE_BLOCKS = BentPose.of(v(.7, -.1, .7), v(-.7, -.1, .7), v(.35, -.9, .4), v(-.35, -.9, -.4)).body(0, .16, 0).head(.05, 0, 0);

	private final Hex hex = new Hex();
	private final SuperiorFigure fig = new SuperiorFigure();
	private SceneFigure doom;
	private final SceneFigure[] witches = new SceneFigure[3], bots = new SceneFigure[12];
	private int owner = -1;

	// ================================================================ when and where

	private static float at(Playing s, float tick) {
		return s.script instanceof Cut c ? c.at(tick) : 0;
	}

	private static boolean waits(Playing s, float tick) {
		return s.script instanceof Cut c && tick < c.lead;
	}

	/** The second of the preview: here a scene leaves out what the other Earth sees. */
	private static float clock(Playing s, float t) {
		return s.script == LINK_HOME ? t < 3.4f ? t : t + 2.2f : s.script == LINK_THERE ? t + 3.4f : s.script == SENSES_DOOM ? t < 6.9f ? t : t + 6.1f : s.script == SENSES_WITCHES ? t + 6.9f : s.script == GETS_UP ? t < .5f ? 1.3f + t * 1.55f : t + 1.6f : t;
	}

	private static float[] cuts(Playing s) {
		return s.script == ALARM ? new float[] { 0, 1.9f, 3.35f, 4.35f } : s.script == LINK_HOME ? new float[] { 0, 1.7f, 5.6f, 8.4f } : s.script == LINK_THERE ? new float[] { 3.4f, 5.6f }
				: s.script == SENSES_DOOM ? new float[] { 0, 2.3f, 4.7f, 13 } : s.script == SENSES_WITCHES ? new float[] { 6.9f, 9.1f, 11.2f } : s.script == FALL ? new float[] { 0, 1.9f, 3.9f, 5.5f }
				: s.script == SAVED ? new float[] { 0, 2.2f, 6.4f, 9.1f } : new float[] { 0, 2.1f, 4.1f, 5.9f };
	}

	private static int shot(Playing s, float c) {
		float[] q = cuts(s);
		int n = 0;
		while (n < q.length - 1 && c >= q[n + 1] - 1e-4f) {
			n++;
		}
		return n;
	}

	@Override
	public boolean vacuum(Playing s, float tick) {
		return space(s, clock(s, at(s, tick)));
	}

	private static boolean space(Playing s, float c) {
		int n = shot(s, c);
		return s.script == LINK_HOME && n == 2 || s.script == LINK_THERE && n == 1 || s.script == FALL && n == 2 || s.script == SAVED && n == 1;
	}

	/** Are these players on his Earth? */
	private static boolean there() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.dimension() == OtherEarth.DIMENSION;
	}

	/** Did Doom come to this Earth? */
	private static boolean doomHere() {
		return MachineClient.doomSide() == (there() ? 1 : 0);
	}

	private static Vec3 high(Playing s) {
		return new Vec3(s.focus.x, SPACE_UP, s.focus.z);
	}

	/** A place round the machine, on the ground there. */
	private static Vec3 ground(Playing s, double x, double z) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 p = s.focus.add(x, 0, z);
		if (mc.level == null || mc.player == null) {
			return p;
		}
		HitResult h = mc.level.clip(new ClipContext(p.add(0, 2.6, 0), p.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		return h.getType() == HitResult.Type.MISS ? p : h.getLocation().y > p.y + 2.5 ? p : h.getLocation();
	}

	/** Is this one of the scenes' own machines, so the real one is not drawn? */
	static boolean shows(MachineEntity e) {
		Playing s = CinematicClient.mine();
		if (s == null || !(s.fx() instanceof MachineFx)) {
			return false;
		}
		return s.script == ALARM ? e.position().distanceToSqr(s.focus.add(32, F, 26)) < 400 : e.position().distanceToSqr(s.focus) < 9;
	}

	/** Has the scene put the first machine on this one's back? */
	static boolean loads(Entity e) {
		Playing s = CinematicClient.mine();
		return s != null && s.script == ALARM && s.extra == 0 && e.getId() == s.owner && at(s, s.time(0)) >= 2.9f;
	}

	static boolean bare(Entity e) {
		Playing s = CinematicClient.mine();
		return s != null && s.script == ALARM && e.getId() == s.owner && !loads(e);
	}

	// ================================================================ the camera

	private static Vec3 shake(float t, float... h) {
		double x = 0, y = 0, z = 0;
		for (int i = 0; i < h.length; i += 3) {
			float u = (t - h[i]) / h[i + 2];
			if (u >= 0 && u < 1) {
				float a = h[i + 1] * .28f * (1 - u) * (1 - u);
				x += a * n1(t * 23, 1);
				y += a * n1(t * 25, 2);
				z += a * n1(t * 21, 3);
			}
		}
		return new Vec3(x, y, z);
	}

	/** {@code e} from {time, x, y, z}, {@code a} at, {@code f} = {time, field of view}, all from {@code o}. */
	private static double[] cam(Vec3 o, float t, double[][] e, double[][] a, double[][] f, Vec3 q, boolean clips) {
		double[] p = keys(t, "s", e), l = keys(t, "s", a);
		Vec3 eye = o.add(q).add(p[1], p[2], p[3]);
		Minecraft mc = Minecraft.getInstance();
		if (clips && mc.level != null && mc.player != null) { // never behind a wall
			Vec3 from = o.add(0, 2.2, .6);
			HitResult h = mc.level.clip(new ClipContext(from, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
			if (h.getType() != HitResult.Type.MISS) {
				double d = from.distanceTo(eye);
				eye = from.lerp(eye, Math.max(1.2, h.getLocation().distanceTo(from) - .3) / d);
			}
		}
		return new double[] { eye.x, eye.y, eye.z, o.x + q.x + l[1], o.y + q.y + l[2], o.z + q.z + l[3], keys(t, "s", f)[1] };
	}

	private static double[][] m(double[]... k) {
		return k;
	}

	private static double[] far(Playing s, float t, double[][] e, double[][] a, double[][] f, Vec3 q) {
		for (double[][] w : new double[][][] { e, a }) {
			for (double[] p : w) {
				for (int i = 1; i < 4; i++) {
					p[i] *= SC;
				}
			}
		}
		return cam(high(s), t, e, a, f, q, false);
	}

	@Override
	public double[] view(Playing s, float tick) {
		float c = clock(s, at(s, tick));
		int n = shot(s, c);
		float u = c - cuts(s)[n];
		Vec3 o = s.focus;
		if (s.script == ALARM) {
			Vec3 q = shake(c, RED, .22f, .5f, 4.6f, .15f, 1.2f);
			return switch (n) {
				case 0 -> cam(o, u, m(k(0, 33.6, F + 3.4, 47), k(1.9, 32.8, F + 2.6, 42.5)), m(k(0, 32, F + 3.4, 22), k(1.9, 32, F + 3, 22)), m(k(0, 58), k(1.9, 54)), q, false);
				case 1 -> cam(o, u, m(k(0, 31.9, F + 1.5, 30), k(1.45, 32, F + 1.5, 29.6)), m(k(0, 28.6, F + 1.75, 27.2), k(1.45, 28.4, F + 1.45, 27.9)), m(k(0, 52), k(1.45, 48)), q, false);
				case 2 -> cam(o, u, m(k(0, 39.8, F + 1.5, 33), k(1, 40.3, F + 1.65, 33.3)), m(k(0, 43, F + 1.55, 34), k(1, 42.6, F + 1.55, 34)), m(k(0, 46), k(1, 42)), q, false);
				default -> cam(o, u, m(k(0, 31.4, F + .8, 40.5), k(1.65, 31.8, F + .9, 49.5)), m(k(0, 32, F + 1.6, 30), k(1.65, 32.1, F + 1.5, 39)), m(k(0, 62), k(1.65, 66)), q, false);
			};
		}
		if (s.script == LINK_HOME || s.script == LINK_THERE) {
			Vec3 q = shake(c, HOME_ON, .55f, .8f, THERE_ON, .5f, .8f, MEET, .5f, .9f);
			if (space(s, c)) {
				return far(s, u, m(k(0, -60, 60, 300), k(2.8, 30, 26, 262)), m(k(0, -10, 0, 0), k(2.8, 0, 0, 0)), m(k(0, 52), k(2.8, 48)), q);
			}
			if (s.script == LINK_THERE) {
				return cam(o, u, m(k(0, 3, 1, 4.8), k(.8, 3, .9, 5), k(2.2, 3.4, .6, 6.6)), m(k(0, 0, 1.2, 0), k(.85, 0, 1.4, 0), k(2.2, -.2, 5.6, -3)), m(k(0, 48), k(.8, 48), k(2.2, 66)), q, true);
			}
			return n == 0 ? cam(o, u, m(k(0, 2.7, .8, 2.9), k(1.7, 2.2, 1, 2.6)), m(k(0, -.3, 1, .3), k(1.7, -.1, 1.15, .1)), m(k(0, 50), k(1.7, 44)), q, true)
					: n == 1 ? cam(o, u, m(k(0, 2, .6, 9.6), k(1.7, 2.4, .5, 10.6)), m(k(0, -.4, 3.4, 0), k(1.7, -2.6, 7.4, -10)), m(k(0, 56), k(1.7, 66)), q, true)
							: cam(o, u, m(k(0, -8, 5.5, 13), k(1.6, -7, 6.3, 14)), m(k(0, -1, 4.2, -4), k(1.6, -1.4, 5, -4)), m(k(0, 60)), q, true);
		}
		if (s.script == SENSES_DOOM) {
			Vec3 q = shake(c, OPENS, .5f, 1, 3.9f, .25f, .4f, 4.4f, .25f, .4f, 14.1f, .9f, .7f);
			return switch (n) {
				case 0 -> cam(o, u, m(k(0, 3.6, 1.2, 9.4), k(2.3, 2.6, 1.3, 7.6)), m(k(0, -1, 5.4, -4), k(1.4, -.4, 4, -5), k(2.3, 0, 2.9, -8)), m(k(0, 62), k(2.3, 54)), q, true);
				case 1 -> cam(o, u, m(k(0, -1.8, .5, -2.9), k(2.4, -1.3, .6, -3.3)), m(k(0, .1, 2.2, -9.5), k(2.4, 0, 2, -7.5)), m(k(0, 54), k(2.4, 50)), q, false);
				case 2 -> cam(o, u, m(k(0, 1, 1.55, -3.5), k(2.2, .7, 1.6, -4.2)), m(k(0, -.05, 1.72, -6.5), k(2.2, -.05, 1.74, -6.5)), m(k(0, 42), k(2.2, 36)), Vec3.ZERO, false);
				default -> cam(o, u, m(k(0, .8, .6, -1.5), k(2, .5, .7, -2.4)), m(k(0, 0, 2, -6.5), k(1.05, 0, 2.2, -6.5), k(2, 0, 1.9, -5.5)), m(k(0, 50), k(1, 54), k(2, 60)), q, false);
			};
		}
		if (s.script == SENSES_WITCHES) {
			Vec3 q = shake(c, 7.7f, .6f, 1.2f, CLAWS[0], .2f, .25f, CLAWS[1], .25f, .25f, CLAWS[2], .3f, .25f, CLAWS[3], .45f, .4f);
			return n == 0 ? cam(o, u, m(k(0, 1.7, 1.5, 8.4), k(2.2, 1, 1.4, 7.2)), m(k(0, 0, 2.4, 0), k(2.2, 0, 2, -6)), m(k(0, 58), k(2.2, 60)), q, true)
					: n == 1 ? cam(o, u, m(k(0, -3.1, .45, -1.4), k(2.1, -1.6, .5, -1)), m(k(0, .3, 2, -8), k(2.1, 0, 2, -7)), m(k(0, 60), k(2.1, 58)), Vec3.ZERO, true)
							: cam(o, u, m(k(0, -2.3, .75, -4.1), k(1.8, -2.2, .65, -3.7)), m(k(0, -1.35, 1.55, .3), k(1.8, -1.35, 1.6, .3)), m(k(0, 52), k(1.8, 48)), q, false);
		}
		if (s.script == FALL) {
			Vec3 q = shake(c, TOUCH, .3f, .6f, DIES, .8f, .7f, 4.7f, .5f, .8f);
			return switch (n) {
				case 0 -> cam(o, u, m(k(0, -3, .55, 6.4), k(1.9, -2.5, .7, 5.4)), m(k(0, .1, 2.3, 0), k(1.9, .1, 1.7, 0)), m(k(0, 60), k(1.9, 52)), q, true);
				case 1 -> cam(o, u, m(k(0, 2.6, 1.6, 1.9), k(2, 2.8, 1.35, 2.5)), m(k(0, 0, 1.25, .3), k(2, .05, 1.3, .5)), m(k(0, 50), k(2, 54)), q, true);
				case 2 -> far(s, u, m(k(0, 40, 40, 280), k(1.6, 10, 22, 250)), m(k(0, 0, 0, 0)), m(k(0, 50), k(1.6, 46)), q);
				default -> cam(o, u, m(k(0, -2.9, .4, 5.6), k(2.5, -2.6, .5, 5)), m(k(0, 1.4, 1.6, -.4), k(2.5, 2, 1.7, -.8)), m(k(0, 54), k(2.5, 50)), q, true);
			};
		}
		if (s.script == SAVED) {
			Vec3 q = shake(c, GO, .7f, .6f, FREE, .5f, 1.2f);
			return switch (n) {
				case 0 -> cam(o, u, m(k(0, -4.6, 1.2, 7.6), k(2.2, -4, .8, 7)), m(k(0, .2, 2.8, 0), k(2.2, -.3, 4.4, -2)), m(k(0, 58), k(2.2, 62)), q, true);
				case 1 -> far(s, u, m(k(0, 0, 30, 250), k(4.2, -46, 52, 372)), m(k(0, 0, 0, 0), k(4.2, 0, -2, 0)), m(k(0, 52), k(4.2, 50)), q);
				case 2 -> cam(o, u, m(k(0, 2.5, 1, 1), k(2.7, 3.2, 1.35, .3)), m(k(0, -.9, 1.7, 4.2), k(2.7, -.9, 1.9, 4.2)), m(k(0, 52), k(2.7, 48)), Vec3.ZERO, false);
				default -> there() ? cam(o, u, m(k(0, 1.6, 1.35, 2.1), k(2.9, 2, 1.6, 3.3)), m(k(0, -.1, 1.75, -1.5), k(2.9, -.5, 2.3, -1.5)), m(k(0, 44), k(2.9, 48)), Vec3.ZERO, true)
						: cam(o, u, m(k(0, 1.2, 1.2, 8), k(2.9, 1.6, 1, 8.8)), m(k(0, -.6, 5.2, -4), k(2.9, -1, 7, -4)), m(k(0, 56), k(2.9, 60)), Vec3.ZERO, true);
			};
		}
		// he gets back up
		Vec3 q = shake(c, 1.3f, .2f, .4f, 3, .4f, .5f, CLAWS2[0], .25f, .25f, CLAWS2[1], .25f, .25f, CLAWS2[2], .3f, .25f, CLAWS2[3], .5f, .4f, LANDS, .9f, .6f, 7, .4f, .5f), l = lay(s);
		return switch (n) {
			case 0 -> cam(l, u, m(k(0, 1.25, .3, 1.7), k(2.1, 1, .42, 1.55)), m(k(0, -.1, .35, .55), k(1.2, -.1, .35, .55), k(2.1, -.05, .62, .5)), m(k(0, 42), k(2.1, 40)), q, false);
			case 1 -> cam(o, u, m(k(0, -.2, 3.7, 5.4), k(2, .5, 3.5, 4.6)), m(k(0, .6, 1.5, -4)), m(k(0, 58), k(2, 52)), q, true);
			case 2 -> cam(l, u, m(k(0, 1.5, .4, -3.2), k(1.8, 1.1, .7, -3)), m(k(0, 0, .8, 0), k(1, 0, 1.6, 0), k(1.8, 0, 1.75, 0)), m(k(0, 50), k(1.8, 48)), q, false);
			default -> cam(o, u, m(k(0, 7.4, 1.5, -.2), k(2.1, 6.8, 1.4, -.6)), m(k(0, -1.2, 2.5, -1.6), k(.75, .5, 1.6, -3.5), k(2.1, .7, 1.6, -3.7)), m(k(0, 60), k(2.1, 58)), q, true);
		};
	}

	@Override
	public float[] sky(Playing s, float tick) {
		float c = clock(s, at(s, tick));
		if (space(s, c)) {
			return new float[] { .004f, .006f, .013f, 1 };
		}
		return s.script == ALARM ? new float[] { .01f, .02f, .017f, 1 } : s.script == SAVED && c > 6.4f ? new float[] { .45f, .62f, .85f, .8f } : there() ? null : new float[] { .3f, .24f, .22f, .75f };
	}

	// ================================================================ the players

	/** Somebody of the scene who is not where their player stands. */
	private record Spot(Vec3 at, float yaw, float lean) {
	}

	private static Vec3 lay(Playing s) {
		return ground(s, -4.2, 4.4);
	}

	private static float to(Vec3 a, Vec3 b) {
		return SuperiorFx.yaw(b.x - a.x, b.z - a.z);
	}

	private static double[] round(int i) {
		return MachineScenes.ROUND[Math.floorMod(i, MachineScenes.ROUND.length)];
	}

	private static Spot spot(Playing s, float c) {
		int i = (int) s.extra, n = shot(s, c);
		Vec3 o = s.focus;
		if (s.script == ALARM) {
			boolean run = n == 3;
			float w = clamp(c / 1.8f), side = (i / 2) * (i % 2 == 0 ? -1.3f : 1.3f), back = (i / 2) * 1.4f;
			if (i % 2 == 0) {
				Vec3 p = run ? new Vec3(30.6 + side, F, 35.6 - back + (c - 4.35) * 6.4) : new Vec3(Mth.lerp(w, 29.6, 28.5) + side, F, Mth.lerp(w, 38, 28.05) + back);
				return new Spot(o.add(p), run ? 0 : n == 0 ? 180 : 180 + 145 * smooth(2, 2.45f, c), 0);
			}
			Vec3 p = run ? new Vec3(33.8 + side, F, 34.2 - back + (c - 4.35) * 6.4) : new Vec3(Mth.lerp(w, 33.4, 30.2) + side, F, Mth.lerp(w, 39.5, 32.4) + back);
			return new Spot(o.add(p), run ? 0 : n == 1 ? -90 : 180, 0);
		}
		if (s.script == LINK_HOME && i == 0) {
			Vec3 p = n == 3 ? ground(s, -1.6, 3.2) : ground(s, Mth.lerp(smooth(1.35f, 1.65f, c), -.2, -1.2), Mth.lerp(smooth(1.35f, 1.65f, c), 1.45, 3));
			return new Spot(p, to(p, o), 0);
		}
		if (s.script == FALL) {
			double[] r = i == 0 ? n == 3 ? new double[] { -3.7, 1.9 } : new double[] { -1.7, 3.3 } : i == 1 ? n == 3 ? new double[] { -.6, -4.4 } : new double[] { -3.8, .6 } : i == 2 ? new double[] { 3.9, 3.6 } : new double[] { round(i)[0] * 1.3, round(i)[1] * 1.3 };
			Vec3 p = ground(s, r[0], r[1]);
			return new Spot(p, i == 0 ? to(p, o) : i * 100 + 40, i % 2 == 0 ? -1.5f : 1.5f);
		}
		if (s.script == SAVED && n == 2) {
			double[] r = i < 3 ? new double[][] { { -1.9, 2.6 }, { -1, 4.3 }, { .9, 5.4 } }[i] : new double[] { -3 + 1.4 * (i % 4), 6.4 + i / 4 };
			Vec3 p = ground(s, r[0], r[1]);
			double hop = i % 3 == 0 && c > 7.4f && c < 8.75f ? Math.max(0, Math.sin((c - 7.4) * 7)) * .35 : 0;
			return new Spot(p.add(0, hop, 0), SuperiorFx.yaw(.8, -3), 0);
		}
		if ((s.script == SENSES_WITCHES || s.script == GETS_UP) && i < 2) {
			Vec3 p = s.script == GETS_UP ? ground(s, i == 0 ? -1.7 : 2.1, (i == 0 ? -1 : -.8) + .5 * smooth(LANDS, LANDS + .6f, c)) : ground(s, i == 0 ? 2.2 : 3.4, i == 0 ? .8 : 1.8);
			return new Spot(p, 180, 0);
		}
		return null;
	}

	@Override
	public boolean hides(Playing s, Entity e, float tick) {
		if (e instanceof SuperiorEntity || e instanceof HaazarethEntity || e instanceof HeliodorEntity || e instanceof IncursionDoomEntity) {
			return true;
		}
		if (e.getId() != s.owner) {
			return false;
		}
		float c = clock(s, at(s, tick));
		int n = shot(s, c);
		return waits(s, tick) || space(s, c) || s.script == GETS_UP && n == 0 || s.script == SENSES_DOOM && (n == 2 || n == 3) || spot(s, c) != null;
	}

	@Override
	public void pose(PlayerModel<?> m, Playing s, float tick) {
		float c = clock(s, at(s, tick));
		int n = shot(s, c), i = (int) s.extra;
		ScenePose p = STAND;
		boolean lies = false;
		if (s.script == ALARM) {
			p = n == 3 ? gait(c * 12 + i * 2, 1, i == 0 ? .25f : .9f) : c < 1.8f ? gait(c * 6 + i * 1.4f, .5f, .35f) : i == 0 ? ScenePose.mix(STAND, CARRY.head(c > RED ? -.35 : -.1, c > RED && c < 3.4f ? .5 * Math.sin(c * 9) : 0, 0), smooth(2.35f, 2.9f, c)) : ScenePose.mix(STAND, GUARD, smooth(RED, RED + .25f, c));
			if (n == 3) {
				p = i == 0 ? p.arms(v(-.1, -.5, .65), v(.1, -.5, .65)).body(0, .32, 0) : p.body(0, .3, 0);
			}
		} else if (s.script == LINK_HOME) {
			p = n == 3 ? GUARD : i == 0 ? ScenePose.mix(PRESS, UPWARDS, smooth(1.35f, 1.65f, c)) : ScenePose.mix(STAND, UPWARDS, smooth(HOME_ON, HOME_ON + .4f, c));
		} else if (s.script == LINK_THERE) {
			p = ScenePose.mix(STAND, UPWARDS, smooth(THERE_ON, THERE_ON + .2f, c));
		} else if (s.script == SENSES_DOOM) {
			p = ScenePose.mix(GUARD.head(.35, 0, 0), SHIELD, smooth(1.9f, 2.2f, c) * (1 - smooth(3, 3.6f, c)));
		} else if (s.script == SENSES_WITCHES) {
			p = ScenePose.mix(STAND, GUARD, smooth(7.3f, 7.9f, c));
		} else if (s.script == FALL) {
			p = i % 2 == 0 ? PRONE : FALLEN;
			lies = true;
		} else if (s.script == SAVED) {
			p = n == 2 ? ScenePose.mix(UPWARDS, new ScenePose[] { JOY, TIRED, FOLDS }[i % 3], smooth(7.1f + i % 3 * .25f, 7.4f + i % 3 * .25f, c)) : n == 3 ? UPWARDS : GUARD.head(.1, 0, 0);
		} else if (s.script == GETS_UP) {
			p = c < LANDS ? SHIELD : GUARD;
		}
		p.apply(m, lies);
	}

	// ================================================================ who else is there

	private static float doomWalk(float c) {
		return clamp((c - 2.75f) / .52f / 4) * 4;
	}

	private static float leaves(float c) {
		return clamp((c - 6.15f) / 1.25f);
	}

	private static boolean doomShows(Playing s, float c) {
		return s.script == SENSES_DOOM && c > 2.6f || s.script == FALL && doomHere() && !space(s, c) && !(c > 5.5f && leaves(c) > .93f);
	}

	private static Vec3 doomAt(Playing s, float c) {
		if (s.script == FALL) {
			Vec3 d = new Vec3(WAY.x - .25, 0, WAY.z - 1.55).normalize().scale(c > 5.5f ? leaves(c) * 4.2 : 0);
			return ground(s, .25 + d.x, 1.55 + d.z);
		}
		return ground(s, 0, -10.5 + doomWalk(c));
	}

	private static ScenePose doomPose(Playing s, float c) {
		if (s.script == FALL) {
			return c > 5.5f ? leaves(c) > 0 ? gait(c * 6, .5f, .2f) : DOOM : GateScene.steps(c, "ssoss", new float[] { 0, .7f, TOUCH - .1f, 3.3f, 3.7f }, new ScenePose[] { DOOM, DOOM, TOUCHES, TOUCHES, DOOM });
		}
		if (c >= 13) {
			return GateScene.steps(c, "soosi", new float[] { 13, 13.6f, 13.95f, 14.12f, 15 }, new ScenePose[] { DOOM, SWINGS, SWINGS, LUNGES, LUNGES });
		}
		float w = doomWalk(c), talk = c > 4.8f && c < 6.8f ? .025f * Mth.sin(c * 5.2f) * Mth.sin(c * 1.4f) : 0;
		ScenePose p = ScenePose.mix(gait(Mth.PI * w, .5f, .22f), DOOM, smooth(3.5f, 4, w));
		return p.head(p.head()[0] + talk, 0, 0);
	}

	private static float doomYaw(Playing s, float c) {
		return s.script != FALL ? 0 : c < 5.5f ? 180 : Mth.lerp(smooth(5.6f, 6.1f, c), 30, SuperiorFx.yaw(WAY.x - .25, WAY.z - 1.55) + 360) % 360;
	}

	private static float gateOpens(int i) {
		return 7.35f + new float[] { .3f, 0, .6f }[i];
	}

	private static Vec3 witchGate(Playing s, int i) {
		return ground(s, (i - 1) * 3.5, -8 + Math.abs(i - 1) * .8).add(0, 2.25, 0);
	}

	private static boolean witchShows(Playing s, float c, int i) {
		return s.script == GETS_UP || s.script == SENSES_WITCHES && c > gateOpens(i) + .9f;
	}

	private static Vec3 witchAt(Playing s, float c, int i) {
		if (s.script == GETS_UP) {
			return ground(s, (i - 1) * 3 + .6, -6.4 + Math.abs(i - 1) * .8).add(0, .5 + .12 * Math.sin(c * 1.8 + i * 2), 0);
		}
		float k = clamp((c - gateOpens(i) - .9f) / 1.6f);
		k = k * k * (3 - 2 * k);
		return ground(s, (i - 1) * (3.5 - .5 * k), -7.9 + Math.abs(i - 1) * .8 + 2.5 * k).add(0, .12 + .07 * Math.sin(c * 1.8 + i * 2), 0);
	}

	private static float casts(Playing s, float c, int i) {
		return s.script == GETS_UP ? 1 : smooth(9.9f + i * .2f, 10.6f + i * .2f, c);
	}

	private static float botEyes(int k, float c) {
		int i = k / 2, j = k % 2;
		float w = 3.5f + hash(i, j, 5) * .5f;
		return i == 2 && j == 1 ? smooth(3.5f, 3.62f, c) * (hash((int) (c * 24), 3, 1) < .3f && c < 3.75f ? .3f : 1) : smooth(w, w + .1f, c);
	}

	private static float botWalk(int k, float c) {
		return clamp(c - 4 - hash(k / 2, k % 2, 6) * .4f);
	}

	private static Vec3 botAt(Playing s, int k, float c) {
		return s.focus.add(32 + (k % 2 == 0 ? -1 : 1) * (LatveriaLab.BAY_X - 2.6 * botWalk(k, c)), F, LatveriaLab.BAYS[k / 2]);
	}

	/** Which of his arms are out, one after the other. */
	private static float[] bursts(float c, float[] when) {
		float[] o = new float[4];
		for (int i = 0; i < 4; i++) {
			float u = 1 - clamp((c - when[new int[] { 2, 3, 0, 1 }[i]]) / .34f);
			o[i] = 1 - u * u * u;
		}
		return o;
	}

	@Override
	public void tick(Playing s, int tick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || waits(s, tick)) {
			return;
		}
		float c = clock(s, at(s, tick)), b = clock(s, at(s, tick - 1));
		if (s.mine()) {
			sounds(mc, s, b, c);
		}
		if (!CinematicClient.draws(s)) {
			return;
		}
		if (owner != s.owner) {
			clear();
			owner = s.owner;
		}
		if (doomShows(s, c)) {
			Vec3 at = doomAt(s, c);
			if (doom == null) {
				doom = new SceneFigure(mc.level, GateScene.DOOM, GateScene.DOOM_CAPE, false, 1.2f, at);
			}
			doom.tick(at, doomYaw(s, c));
		}
		for (int i = 0; i < 3; i++) {
			if (witchShows(s, c, i)) {
				Vec3 at = witchAt(s, c, i);
				if (witches[i] == null) {
					witches[i] = new SceneFigure(mc.level, SKINS[i], CAPES[i], true, 1.05f, at);
				}
				witches[i].tick(at, 0);
			}
		}
		if (s.script == ALARM) {
			for (int i = 0; i < bots.length; i++) {
				Vec3 at = botAt(s, i, c);
				if (bots[i] == null) {
					bots[i] = new SceneFigure(mc.level, DoombotRenderer.SKIN, null, false, 1, at);
				}
				bots[i].tick(at, 0);
			}
		}
	}

	private void clear() {
		doom = null;
		java.util.Arrays.fill(witches, null);
		java.util.Arrays.fill(bots, null);
	}

	@Override
	public void end(Playing s) {
		if (owner == s.owner) {
			clear();
			owner = -1;
		}
	}

	private static void sounds(Minecraft mc, Playing s, float a, float b) {
		Vec3 o = s.focus, eye = mc.gameRenderer.getMainCamera().getPosition();
		if (s.script == ALARM) {
			on(a, b, 2.4f, mc, o.add(28.5, F + 1, 27), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1, .7f);
			on(a, b, RED, mc, eye, SoundEvents.BEACON_DEACTIVATE, 1.4f, .7f);
			for (float f = RED; f < 6; f += .84f) {
				on(a, b, f, mc, eye, SoundEvents.BELL_BLOCK, 1.3f, .6f);
				on(a, b, f + .1f, mc, eye, SoundEvents.NOTE_BLOCK_BIT.value(), 1.2f, .55f);
			}
			on(a, b, 3.52f, mc, eye, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1, 1.6f);
			for (float f = 4.4f; f < 6; f += .3f) {
				on(a, b, f, mc, eye, SoundEvents.IRON_GOLEM_STEP, 1, .8f);
			}
		} else if (s.script == LINK_HOME || s.script == LINK_THERE) {
			float w = s.script == LINK_HOME ? HOME_ON : THERE_ON;
			on(a, b, w - 1, mc, o, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.2f);
			on(a, b, w, mc, o, SoundEvents.BEACON_POWER_SELECT, 1.6f, .7f);
			on(a, b, w, mc, o, SoundEvents.WARDEN_SONIC_BOOM, 1, 1.4f);
			on(a, b, MEET, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, .6f);
			on(a, b, MEET, mc, eye, SoundEvents.TOTEM_USE, .6f, .6f);
			on(a, b, 9.15f, mc, eye, SoundEvents.BELL_BLOCK, 1, 1);
		} else if (s.script == SENSES_DOOM) {
			on(a, b, 1, mc, o, SoundEvents.WARDEN_HEARTBEAT, 1.5f, .6f);
			on(a, b, OPENS, mc, o.add(GATE), SoundEvents.END_PORTAL_SPAWN, .8f, .8f);
			for (float f = 3.27f; f < 4.9f; f += .52f) {
				on(a, b, f, mc, o.add(0, 0, -7), SoundEvents.ANVIL_STEP, .7f, .5f);
			}
			on(a, b, 13.3f, mc, o.add(0, 1, -6), SoundEvents.WARDEN_SONIC_CHARGE, 1.3f, 1.2f);
			on(a, b, 14.12f, mc, eye, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, .8f);
		} else if (s.script == SENSES_WITCHES) {
			for (int i = 0; i < 3; i++) {
				on(a, b, gateOpens(i), mc, witchGate(s, i), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4f, .6f + .2f * i);
				on(a, b, 9.9f + i * .2f, mc, witchGate(s, i), SoundEvents.FIRECHARGE_USE, 1, .7f + .2f * i);
			}
			claws(a, b, mc, o, CLAWS);
		} else if (s.script == FALL) {
			on(a, b, .6f, mc, o, SoundEvents.FIRECHARGE_USE, .8f, .6f);
			on(a, b, TOUCH, mc, o, SoundEvents.WITHER_HURT, 1.2f, .5f);
			for (float f = TOUCH + .2f; f < DIES; f += .27f) {
				on(a, b, f, mc, o, SoundEvents.DEEPSLATE_BREAK, 1.2f, .5f + .5f * hash((int) (f * 10), 1, 2));
			}
			on(a, b, DIES, mc, o, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, .7f);
			on(a, b, DIES, mc, o, SoundEvents.BEACON_DEACTIVATE, 1.6f, .5f);
			on(a, b, 4.7f, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, .5f);
			on(a, b, 5.65f, mc, o.add(WAY), SoundEvents.END_PORTAL_SPAWN, .5f, 1);
		} else if (s.script == SAVED) {
			on(a, b, .75f, mc, eye, SoundEvents.NOTE_BLOCK_BELL.value(), 1.4f, 1);
			on(a, b, GO, mc, o, SoundEvents.BEACON_POWER_SELECT, 1.6f, 1);
			on(a, b, GO, mc, o, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.2f);
			on(a, b, FREE, mc, eye, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, .7f);
			on(a, b, 6.9f, mc, eye, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
			for (int i = 0; i < 4; i++) {
				on(a, b, 7.2f + i * .45f, mc, o.add(i * 6 - 9, 9, 10), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4f, .9f + .1f * i);
			}
		} else {
			on(a, b, 3, mc, o, SoundEvents.SHIELD_BLOCK, 1.2f, .6f);
			claws(a, b, mc, o, CLAWS2);
			on(a, b, 5.97f, mc, o, SoundEvents.ELYTRA_FLYING, .25f, 1.8f);
			on(a, b, LANDS, mc, o, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, .9f);
			on(a, b, LANDS + .05f, mc, o, SoundEvents.SHIELD_BLOCK, 1.4f, .7f);
			on(a, b, LANDS + .75f, mc, o, SoundEvents.TRIDENT_RETURN, 1.6f, .7f);
		}
	}

	private static void claws(float a, float b, Minecraft mc, Vec3 o, float[] when) {
		for (int i = 0; i < 4; i++) {
			on(a, b, when[i], mc, o, SoundEvents.PISTON_EXTEND, 1.2f, 1.1f + .1f * i);
			on(a, b, when[i] + .05f, mc, o, SoundEvents.TRIDENT_THROW.value(), 1.2f, .8f + .1f * i);
		}
	}

	// ================================================================ what is solid

	/** How strongly the machine of the scene glows. */
	private static float glows(Playing s, float c) {
		if (s.script == LINK_HOME) {
			return c > 8 ? 1 : smooth(.9f, HOME_ON, c);
		}
		if (s.script == LINK_THERE) {
			return smooth(3.7f, THERE_ON, c);
		}
		return s.script == FALL ? c < TOUCH ? 1 : 1 - smooth(TOUCH + .6f, DIES, c) * .7f : s.script == SAVED && c > 6.4f ? .15f : 1;
	}

	private static float spin(Playing s, float c) {
		return s.script == LINK_HOME || s.script == LINK_THERE ? c * 2 + glows(s, c) * c * 2 : c * (s.script == SAVED && c > 6.4f ? .6f : 4);
	}

	@Override
	public void solid(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick)) {
			return;
		}
		float c = clock(s, at(s, tick)), partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		if (space(s, c)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = ctx.camera().getPosition();
		PoseStack stack = ctx.matrixStack();
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		int n = shot(s, c);
		Spot p = s.script == GETS_UP && n == 0 ? null : spot(s, c);
		if (p != null) {
			SuperiorFx.mate(mc, stack, buffers, cam, s, p.at, p.yaw, p.lean, partial);
		}
		if (CinematicClient.draws(s)) {
			if (s.script == ALARM) {
				lab(s, stack, buffers, cam, c, partial);
			} else {
				machine(s, stack, buffers, cam, c);
				if (doom != null && doomShows(s, c)) {
					float after = c > DIES ? (float) Math.exp(-(c - DIES) * 2) : 0;
					doom.render(stack, buffers, cam, doomAt(s, c), doomYaw(s, c), doomPose(s, c), s.script == SENSES_DOOM ? .8f * (1 - smooth(2.8f, 3.6f, c)) : 0, s.script == FALL ? .15f + .5f * after : .15f + .35f * smooth(14, 14.3f, c), 6, partial);
				}
				for (int i = 0; i < 3; i++) {
					if (witches[i] != null && witchShows(s, c, i)) {
						float a = casts(s, c, i);
						witches[i].render(stack, buffers, cam, witchAt(s, c, i), (i - 1) * 9, ScenePose.mix(FLOATS, i == 1 && s.script != GETS_UP ? RAISES : CASTS, a), 0, .14f + .12f * a, 8, partial);
					}
				}
				him(s, stack, buffers, cam, c, n);
			}
		}
		buffers.endBatch();
	}

	private static int light(Vec3 at, int least) {
		Minecraft mc = Minecraft.getInstance();
		int l = mc.level == null ? 0 : LevelRenderer.getLightColor(mc.level, BlockPos.containing(at));
		return LightTexture.pack(Math.max(LightTexture.block(l), least), LightTexture.sky(l));
	}

	private static void put(PoseStack stack, MultiBufferSource buffers, Vec3 cam, Vec3 at, Matrix4f m, float on, float spin, int light, MachineModel.Eaten eaten) {
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		MachineModel.draw(buffers.getBuffer(Strands.TYPE), stack.last(), m, on, spin, 1, light, eaten);
		stack.popPose();
	}

	private static void machine(Playing s, PoseStack stack, MultiBufferSource buffers, Vec3 cam, float c) {
		MachineModel.Eaten eaten = null;
		if (s.script == FALL && c >= TOUCH) {
			if (c > TOUCH + 2.7f) {
				return;
			}
			float u = (c - TOUCH) / 1.75f;
			eaten = (x, y, z) -> u * 2.3f - .6f - Mth.sqrt((x - .1f) * (x - .1f) + (y - 1.25f) * (y - 1.25f) + (z - .55f) * (z - .55f)) * .42f + Hex.noise2(x * 5 + 3, y * 5 + z * 3) * .5f;
		}
		put(stack, buffers, cam, s.focus, MachineClient.stands(there() ? .4f : .3f), glows(s, c), spin(s, c), light(s.focus.add(0, 1, 0), 8), eaten);
	}

	private void lab(Playing s, PoseStack stack, MultiBufferSource buffers, Vec3 cam, float c, float partial) {
		Vec3 a = LatveriaLab.MACHINES[0], b = LatveriaLab.MACHINES[1];
		int least = 9;
		put(stack, buffers, cam, s.focus.add(b), new Matrix4f().rotateY(.3f), c > RED ? .25f : .12f, c * .6f, light(s.focus.add(b), least), null);
		float up = smooth(2.35f, 2.9f, c);
		if (up < .98f) { // onto the first one's shoulders
			Vec3 back = new Vec3(28.7, F + .45, 27.5), at = a.lerp(back, up).add(0, .5 * Math.sin(up * Math.PI), 0);
			put(stack, buffers, cam, s.focus.add(at), new Matrix4f().rotateY(-.2f + up * .5f).scale(Mth.lerp(up, 1, .72f)), .15f, c * .6f, light(s.focus.add(at), least), null);
		}
		for (int i = 0; i < bots.length; i++) {
			if (bots[i] != null) {
				float go = botWalk(i, c);
				ScenePose p = go > 0 ? gait(c * 6 + i, .5f, .25f).arms(v(.1, -.35, .9), v(-.12, -.8, .4)) : STAND.head(.35 * (1 - botEyes(i, c)), 0, 0);
				bots[i].render(stack, buffers, cam, botAt(s, i, c), i % 2 == 0 ? -90 : 90, p, 0, 0, 7, partial);
			}
		}
	}

	/** Is he with them, on their side and on his feet? */
	private static boolean present(Playing s) {
		Minecraft mc = Minecraft.getInstance();
		return s.script == GETS_UP || s.script == SAVED || mc.level != null && !mc.level.getEntitiesOfClass(SuperiorEntity.class, new net.minecraft.world.phys.AABB(s.focus, s.focus).inflate(60)).isEmpty();
	}

	private void him(Playing s, PoseStack stack, MultiBufferSource buffers, Vec3 cam, float c, int n) {
		if (!there() || !present(s)) {
			return;
		}
		BentPose p;
		Vec3 at;
		float yaw, reach = 0;
		boolean air = false;
		float[] open = new float[4];
		Vector3f[] tips = new Vector3f[4];
		if (s.script == LINK_THERE) {
			at = ground(s, -1.75, .5);
			yaw = SuperiorFx.yaw(1.6, -.5);
			p = HE_WORKS.copy().head(c > THERE_ON ? .35 : -.15, 0, 0);
		} else if (s.script == SENSES_WITCHES && n != 1) {
			at = ground(s, -1.6, .4);
			float turn = smooth(7.3f, 7.9f, c);
			yaw = n == 2 ? SuperiorFx.yaw(.2, -1) : Mth.rotLerp(turn, SuperiorFx.yaw(.8, .3), 180);
			p = n == 2 ? BentPose.mix(SuperiorRenderer.FOLDED.copy().head(.02, 0, .06 * smooth(11.5f, 12.1f, c)), HE_OPENS, smooth(12.3f, 12.7f, c)) : HE_STANDS;
			open = n == 2 ? bursts(c, CLAWS) : open;
		} else if (s.script == SAVED && n == 3) {
			at = ground(s, 0, -1.5);
			yaw = SuperiorFx.yaw(.2, 1);
			p = SuperiorRenderer.FOLDED.copy().head(.06 - Math.sin(clamp((c - 10.3f) / .9f) * Math.PI) * .32, .1, 0);
		} else if (s.script == GETS_UP) {
			Vec3 from = lay(s), to = ground(s, .1, -2.5);
			at = from;
			if (n < 2) {
				yaw = SuperiorFx.yaw(.45, 1);
				p = BentPose.mix(HE_LIES, HE_LIES.copy().head(.75, .1, 0), smooth(1.2f, 1.9f, c));
			} else if (n == 2) {
				yaw = SuperiorFx.yaw(.35, -1);
				p = BentPose.steps(c, new float[] { 4.1f, 4.5f, 5.1f, 6 }, HE_PUSHES, HE_PUSHES, HE_OPENS, HE_OPENS);
				open = bursts(c, CLAWS2);
			} else {
				float u = clamp((c - 5.95f) / (LANDS - 5.95f));
				at = from.lerp(to, u).add(0, 2.6 * Math.sin(u * Math.PI), 0);
				yaw = SuperiorFx.yaw(.6, -1);
				p = BentPose.mix(HE_LEAPS, HE_BLOCKS, smooth(LANDS - .05f, LANDS + .15f, c));
				air = u < 1;
				open = new float[] { 1, 1, 1, 1 };
				reach = smooth(LANDS - .1f, LANDS + .08f, c);
				tips = new Vector3f[] { to.add(-1, 1.9, -1).subtract(at).toVector3f(), to.add(.95, 2, -1).subtract(at).toVector3f(), to.add(-.15, 1.2, -1.35).subtract(at).toVector3f(), null };
			}
		} else {
			return;
		}
		fig.lamps = null;
		fig.solve(p, yaw, 1, air);
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		int l = light(at.add(0, 1, 0), 10);
		fig.to(buffers.getBuffer(RenderType.entityCutoutNoCull(SuperiorFigure.SKIN)), stack.last(), l, OverlayTexture.NO_OVERLAY, 1).drawBody();
		if (open[0] + open[1] + open[2] + open[3] > .002f) {
			fig.to(buffers.getBuffer(RenderType.entityCutoutNoCull(SuperiorFigure.ARM)), stack.last(), l, OverlayTexture.NO_OVERLAY, 1).arms(fig.body, open, tips, reach, c, false);
		}
		stack.popPose();
	}

	// ================================================================ light

	/** The two Earths, {@code d} from the middle; returns where their beams meet. */
	private static Vec3 earths(Vec3 cam, Vec3 o, double d, float c) {
		BattleworldFx.earths(b -> {
			for (int g = -1; g <= 1; g += 2) {
				Vector3f at = o.subtract(cam).add(g * d * SC, 0, 0).toVector3f();
				BlockEarth.of(g > 0).draw(b, at, R0 * SC, g > 0 ? -.25f : .3f, (g > 0 ? .5f : 2.1f) + c * .04f, SUN, g > 0 ? 1.1f : 1.5f, null, null, null, 0, 1);
			}
		});
		return o.add(0, .5 * SC, 6 * SC);
	}

	private static Vec3 end(Vec3 o, double d, int g) {
		return o.add(g * (d - R0 * .985) * SC, (g < 0 ? 4 : -3) * SC, 6 * SC);
	}

	private void link(Hex h, Vec3 o, double d, float grow, float k, float c) {
		Vec3 m = o.add(0, .5 * SC, 6 * SC);
		for (int g = -1; g <= 1; g += 2) {
			Vec3 p = end(o, d, g);
			MachineClient.beam(h, p, m, k, grow, 1.5f * SC, 1, c);
			if (k > 0 && grow > 0) {
				h.glow(p, 16 * SC * k, MachineClient.BLUE.mid(), .8f, .8f);
				h.glow(p, 6 * SC * k, MachineClient.BLUE.hot(), 1.2f, 1);
			}
		}
	}

	private void inSpace(Hex h, Playing s, float c, Vec3 cam) {
		Vec3 o = high(s), m;
		for (int i = 0; i < 260; i++) {
			double z = hash(i, 1, 77) * 2 - 1, a = hash(i, 2, 77) * Math.PI * 2, r = Math.sqrt(1 - z * z);
			float b = hash(i, 3, 77);
			h.glow(cam.add(Math.cos(a) * r * 160, z * 160, Math.sin(a) * r * 160), .5f + .45f * b, new float[] { .8f, .88f, 1 }, .3f + 1.2f * b * b, 1);
		}
		float[] mid = MachineClient.BLUE.mid(), hot = MachineClient.BLUE.hot();
		if (s.script == FALL) {
			double d = 113 - (c > 4.7f ? 9 * Math.pow(clamp((c - 4.7f) / .8f), 3) : 0);
			float gone = smooth(4.05f, 4.7f, c);
			m = earths(cam, o, d, c);
			for (int g = -1; g <= 1; g += 2) {
				Vec3 p = end(o, d, g), cut = p.lerp(m, gone);
				if (gone < 1) {
					MachineClient.beam(h, m, cut, 1 - gone * .4f, 1, 1.5f * SC, 1, c);
				}
				if (gone > 0 && gone < 1) {
					h.glow(cut, 9 * SC, Hex.GREEN.mid(), 1, 1);
				}
				for (int i = 0; i < 60; i++) {
					float k = hash(i, g + 1, 61), age = (gone - k) * .9f;
					if (k < gone) {
						h.flake(p.lerp(m, k).add(n1(i, 3) * 3 * age * SC, 9 * age * (hash(i, 2, 62) - .2) * SC, n1(i, 5) * 4 * age * SC), 1.1f * SC * (1 - age * .7f) * hash(i, 4, 62), i, c * 3, .4f, Hex.GREEN);
					}
				}
			}
			if (c > 4.7f) {
				float v = c - 4.7f;
				h.glow(m, 26 * SC * (float) Math.exp(-v * 5), Hex.GREEN.hot(), 1, 1);
				h.shock(m, EAST, 55 * SC * out(clamp(v / .7f)), 1.6f * SC, Hex.GREEN.mid(), 1 - clamp(v / .7f));
			}
			return;
		}
		if (s.script == SAVED) {
			float u = Math.max(0, c - FREE), e = clamp(u / 3.6f), full = 1 + 1.1f * inOut(c, 2.4f, FREE, FREE + .2f, FREE + .9f);
			double d = 112 + 58 * e * e * (3 - 2 * e);
			m = earths(cam, o, d, c);
			link(h, o, d, 1, full * (1 - smooth(4.6f, 5.6f, c)), c);
			for (int i = 0; i < 3 && u > 0; i++) {
				float w = clamp(u / (1.6f + i * .3f));
				h.shock(m, EAST, (90 - i * 24) * SC * out(w), (3 - i * .7f) * SC, i > 0 ? hot : mid, 1.2f * (1 - w));
			}
			h.glow(m, 40 * SC * full * (1 - smooth(3.4f, 5, c)), mid, 1, 1);
			h.glow(m, 14 * SC * full * (1 - smooth(3.4f, 5, c)), hot, 1.4f, 1);
			return;
		}
		double d = 118 - 5 * (1 - Math.exp(-(c - 5.6)));
		float g = smooth(5.8f, MEET, c), u = c - MEET;
		m = earths(cam, o, d, c);
		link(h, o, d, g * g * g, 1, c);
		if (u > 0) {
			h.shock(m, EAST, 60 * SC * out(clamp(u / 1.2f)), 2.4f * SC, mid, 1.4f * (1 - clamp(u / 1.2f)));
			h.shock(m, EAST, 34 * SC * out(clamp(u / 1.5f)), 1.4f * SC, hot, 1 - clamp(u / 1.5f));
			h.glow(m, (26 + 26 * (float) Math.exp(-u * 4)) * SC, mid, 1, 1);
			h.glow(m, (9 + 16 * (float) Math.exp(-u * 5)) * SC, hot, 1.6f, 1);
			h.shock(m, EAST, (15 + Mth.sin(c * 5)) * SC, .5f * SC, mid, .8f * smooth(.3f, .8f, u));
		}
	}

	/** Our sky's visitor, or how far it has already gone. */
	private static void hisEarth(Vec3 cam, float away, float c) {
		float far = Math.max(48, Minecraft.getInstance().gameRenderer.getRenderDistance()) * 1.5f;
		Vec3 at = HIS.scale(far);
		BattleworldFx.earths(b -> BlockEarth.of(true).draw(b, at.toVector3f(), far * Mth.lerp(away, .178f, .07f), .3f, 1.1f + c * .02f, null, .5f, null, null, new float[] { .2f, .17f, .16f }, .35f + .2f * away, 1));
	}

	@Override
	public void world(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick) || !CinematicClient.draws(s) && !s.mine()) {
			return;
		}
		float c = clock(s, at(s, tick));
		Camera camera = ctx.camera();
		Vec3 cam = camera.getPosition(), o = s.focus;
		Hex h = hex;
		h.begin(cam, camera.getLeftVector(), camera.getUpVector(), c);
		if (space(s, c)) {
			if (s.mine()) {
				inSpace(h, s, c, cam);
			}
		} else {
			if (s.mine() && !there() && s.script != ALARM) {
				hisEarth(cam, s.script == SAVED && c > 6.4f ? .5f + .5f * smooth(9.1f, 12, c) : 0, c);
			}
			if (CinematicClient.draws(s)) {
				if (s.script == ALARM) {
					alarm(h, s, c);
				} else {
					round(h, s, c, o, cam);
				}
			}
		}
		h.flush(ctx.matrixStack(), Minecraft.getInstance().renderBuffers().bufferSource());
	}

	private void alarm(Hex h, Playing s, float c) {
		float pulse = .55f + .45f * Mth.cos((c - RED) * 7.5f);
		MachineClient.glows(h, s.focus.add(LatveriaLab.MACHINES[1]), .25f, .7f);
		if (c > RED) {
			for (int i = 0; i < 9; i++) {
				for (int g = -1; g <= 1; g += 2) {
					h.glow(s.focus.add(32 + g * 9.4, F + 4.5, 16.5 + i * 7), 1.5f * pulse + .3f, new float[] { .9f, .05f, .03f }, pulse, 1);
				}
			}
		}
		for (int i = 0; i < bots.length; i++) {
			if (bots[i] != null) {
				bots[i].eyes(h, botEyes(i, c), Hex.SCARLET);
			}
		}
	}

	/** The Earth over this scene. */
	private static EarthBeam.Ball ball(Vec3 cam) {
		float far = Math.max(48, Minecraft.getInstance().gameRenderer.getRenderDistance()) * 1.5f;
		return new EarthBeam.Ball(cam.add((there() ? MachineClient.OURS : HIS).scale(far)), far * (there() ? IncursionClient.wide() : .178f), false);
	}

	/** Everything that shines round a machine under the open sky. */
	private void round(Hex h, Playing s, float c, Vec3 o, Vec3 cam) {
		EarthBeam.Ball ball = ball(cam);
		Vec3 top = MachineClient.top(o), sky = ball.hit(cam);
		float day = Minecraft.getInstance().level.getSkyDarken(1);
		float on = glows(s, c);
		int n = shot(s, c);
		float[] mid = MachineClient.BLUE.mid(), hot = MachineClient.BLUE.hot();
		if (s.script != FALL || c < TOUCH + 1.2f) {
			MachineClient.glows(h, o, on, 1);
		}
		if (s.script == LINK_HOME || s.script == LINK_THERE) {
			float w = s.script == LINK_HOME ? HOME_ON : THERE_ON, u = c - w;
			if (u < 0) {
				h.drawIn(o.add(0, 1.2, 0), 2.5f, 42, on, MachineClient.BLUE);
			} else {
				float g = clamp(u / .55f);
				EarthBeam.draw(h, top, o, ball, cam, 1, g, c, day);
				h.glow(top, 1.6f, mid, 1, 1);
				h.shock(o.add(0, .1, 0), UP, 11 * out(clamp(u / .7f)), .5f, mid, 1 - clamp(u / .7f));
				h.dust(o, u, 6, 40, 1.4f, .7f, DUST);
			}
			return;
		}
		if (s.script == SAVED) {
			if (c < 6.4f) {
				float full = 1 + .9f * smooth(GO, GO + .15f, c), u = clamp((c - GO) / .5f);
				EarthBeam.draw(h, top, o, ball, cam, Math.min(1.7f, full), 1, c, day);
				h.glow(top, 2 * full, mid, 1, 1);
				if (c > GO) {
					h.shock(o.add(0, .1, 0), UP, 16 * out(u), .7f, mid, 1 - u);
				}
			}
			return;
		}
		if (s.script == FALL) {
			falls(h, s, c, o, top, sky);
			return;
		}
		float flick = 1;
		if (s.script == SENSES_DOOM) {
			float sick = smooth(1, 2.2f, c), g = c >= 13 ? 1 : smooth(OPENS - .3f, OPENS + .5f, c), r = 2.5f * g;
			Vec3 gp = ground(s, 0, GATE.z).add(0, GATE.y, 0);
			flick = hash((int) (c * 24), 4, 4) < sick * .5f ? .55f : 1;
			for (int i = 0; i < 5 && sick > 0 && c < 4; i++) {
				h.tendril(top.lerp(sky, .02 + i * .012), gp.add((i - 2) * .3, .2 * i, .1), new Hex.T().grow(clamp((c - 1 - i * .1f) / .9f)).seed(i + 5).wob(.16f).width(.022f).alpha(1 - smooth(3, 4, c)), Hex.GREEN);
			}
			if (g > .02f) {
				h.portal(gp, SOUTH, EAST, r, true, c * 1.7f, .05f, 0, 0);
				h.flakesUp((i, a, b, z) -> gp.add(Math.cos(a * 6.28) * r, Math.sin(a * 6.28) * r, .2 + z * .3), 60, 1.8f, .055f, new Vec3(.1, .8, .4), 0, 99, Hex.GREEN);
				if (c > OPENS && c < 5) {
					h.shock(gp, SOUTH, 9 * out(clamp((c - OPENS) / .7f)), .4f, Hex.GREEN.mid(), 1 - clamp((c - OPENS) / .7f));
					h.flakeBurst(gp, c - OPENS, 160, 8, 2.4f, Vec3.ZERO, new Vec3(0, .3, 5), .07f, Hex.GREEN);
				}
			}
			if (doom != null && doomShows(s, c)) {
				float app = smooth(2.8f, 3.6f, c), cast = c >= 13 ? smooth(13.3f, 13.9f, c) : 0;
				doom.eyes(h, smooth(3, 3.4f, c), Hex.GREEN);
				h.flame(doom.rightHand(), .12f + .16f * cast, app * (.7f + .3f * cast), .5f + .5f * cast, 40, 5, 18, 1, Hex.GREEN);
				h.flame(doom.leftHand(), .12f, app * .5f, .5f, 30, 4, 12, 2, Hex.GREEN);
				if (c > 14.1f) { // straight at whoever looks
					float w = clamp((c - 14.1f) / .32f), e = w * w * w;
					for (int i = 0; i < 6; i++) {
						h.tendril(doom.rightHand(), doom.rightHand().lerp(cam, .94 * e).add((hash(i, 2, 9) - .5) * .8 * w, (hash(i, 3, 9) - .5) * .6 * w, 0), new Hex.T().seed(i).wob(.1f).width(.02f), Hex.GREEN);
					}
					h.glow(doom.rightHand().lerp(cam, .8 * e), .5f + 2.5f * w, Hex.GREEN.hot(), .9f, 1);
				}
			}
		}
		EarthBeam.draw(h, top, o, ball, cam, flick, 1, c, day);
		h.glow(top, 1.6f * flick, mid, 1, 1);
		if (s.script == SENSES_WITCHES) {
			for (int i = 0; i < 3; i++) {
				float g = smooth(gateOpens(i) - .1f, gateOpens(i) + .55f, c);
				if (g > .02f) {
					Vec3 p = witchGate(s, i);
					h.portal(p, SOUTH, EAST, UP, 2 * g, INKS[i], c * 1.7f + i, .05f);
					h.flakesUp((j, a, b, z) -> p.add(Math.cos(a * 6.28) * 2 * g, Math.sin(a * 6.28) * 2 * g, .2 + z * .3), 26, 1.7f, .05f, new Vec3(.1, .7, .3), 0, 99, INKS[i]);
					h.flakeBurst(p, c - gateOpens(i), 80, 6, 1.8f, Vec3.ZERO, new Vec3(0, .3, 4), .06f, INKS[i]);
				}
			}
			if (n == 2 && present(s)) {
				for (int i = 0; i < 4; i++) {
					h.sparks(ground(s, -1.6, .6).add(0, 1.4, 0), c - CLAWS[i], 26, 6, .45f, Hex.SCARLET, i);
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			if (witches[i] != null && witchShows(s, c, i)) {
				float a = casts(s, c, i);
				witches[i].eyes(h, a, INKS[i]);
				h.flame(witches[i].rightHand(), .13f, a, .55f, 30, 4, 14, 1 + i * 3, INKS[i]);
				h.flame(witches[i].leftHand(), .13f, a, .55f, 30, 4, 14, 2 + i * 3, INKS[i]);
			}
		}
		if (s.script == GETS_UP) {
			struggle(h, s, c, n);
		}
	}

	/** Three beams against the players' shields, and then against his arms. */
	private void struggle(Hex h, Playing s, float c, int n) {
		Vec3 to = ground(s, .1, -2.5), o = s.focus;
		float k = c > LANDS + .75f ? 1 - smooth(LANDS + .75f, LANDS + .95f, c) : 1;
		for (int i = 0; i < 3; i++) {
			if (k <= 0 || witches[i] == null) {
				continue;
			}
			Hex.Ink ink = INKS[i];
			Vec3 m = witches[i].rightHand().lerp(witches[i].leftHand(), .5), t = c < LANDS ? o.add(new double[] { -1.7, 0, 2.1 }[i], 1.25, new double[] { -1.9, -.5, -1.7 }[i]) : to.add(new double[] { -1, -.15, .95 }[i], new double[] { 1.9, 1.2, 2 }[i], new double[] { -1.05, -1.4, -1.05 }[i]);
			float beat = .75f + .25f * Mth.sin(c * 5 + i * 2);
			for (int j = 0; j < 4; j++) {
				h.tendril(m, t, new Hex.T().seed(j + i * 7).wob(.05f).width(.028f).alpha(k), ink);
			}
			h.ribbon(new Vec3[] { m, m.lerp(t, .5), t }, 3, u -> .3f * beat, ink.mid(), .5f, u -> k);
			h.glow(t, .8f * beat, ink.mid(), 1, k);
			h.sparks(t, (c * 1.7f + i * .3f) % .55f, 22, 6, .5f, ink, i + (int) (c * 1.7f + i * .3f));
		}
		if (n == 2) {
			for (int i = 0; i < 4; i++) {
				h.sparks(lay(s).add(0, 1.35, .2), c - CLAWS2[i], 26, 6, .45f, Hex.SCARLET, i);
			}
		}
		if (n == 3) {
			h.dust(to, c - LANDS, 3.6f, 40, 1.3f, .7f, DUST);
			float u = c - LANDS - .75f;
			if (u > 0) {
				for (int i = 0; i < 3; i++) {
					h.sparks(to.add(i - 1, 1.7, -1.2), u, 60, 11, .6f, INKS[i], i);
				}
				h.shock(to.add(0, 1.6, -1.2), SOUTH, 8 * out(clamp(u / .5f)), .4f, new float[] { 1, .8f, .8f }, 1 - clamp(u / .5f));
			}
		}
	}

	private void falls(Hex h, Playing s, float c, Vec3 o, Vec3 top, Vec3 sky) {
		Hex.Ink g = Hex.GREEN;
		boolean dead = c > DIES;
		if (!dead) {
			float wob = smooth(TOUCH + .4f, DIES, c), fl = hash((int) (c * 30), 7, 2) < wob * .6f ? .35f : 1;
			int q = (int) (c * 14);
			MachineClient.beam(h, top, sky, fl * (1 - wob * .3f), 1, .34f, 2.2f, c);
			for (int i = 0; i < 4 && wob > 0; i++) {
				h.bolt(top, top.add((hash(i, q, 1) - .5) * 5, 3 + 9 * hash(i, q, 2), (hash(i, q, 3) - .5) * 5), .05f * wob, 1, g, 1, i + q, 8);
			}
		} else if (c < DIES + 2.6f) {
			float u = c - DIES;
			h.glow(top, 7 * (float) Math.exp(-u * 5), g.hot(), 1, 1);
			h.shock(top, UP, 9 * out(clamp(u / .6f)), .4f, g.mid(), 1 - clamp(u / .6f));
			h.flakeBurst(o.add(0, .9, 0), u, 200, 5, 2.6f, Vec3.ZERO, Vec3.ZERO, .07f, g);
		}
		if (c > TOUCH && c < TOUCH + 1.1f) {
			for (int i = 0; i < 7; i++) {
				double a = i * .9 + .4;
				h.vein(o.add(.1, 1.3, .62), o.add(Math.cos(a) * .6, 1 + Math.sin(a) * .85, .62), clamp((c - TOUCH) / .5f), i, .02f, .2f, SOUTH, g);
			}
		}
		h.flakesUp((i, a, b, z) -> o.add((a - .5) * 6, b * .3, (z - .5) * 6), dead ? 60 : 16, 2.6f, .05f, new Vec3(.4, .8, .1), 0, 99, g);
		if (doom != null && doomShows(s, c)) {
			doom.eyes(h, 1, g);
			if (c < 4) {
				h.flame(doom.rightHand(), .12f + .06f * smooth(TOUCH - .3f, TOUCH, c), smooth(.5f, 1.1f, c), .5f, 36, 5, 18, 2, g);
			}
		}
		float way = doomHere() ? smooth(5.6f, 6.1f, c) * (1 - smooth(7.45f, 7.75f, c)) : 0;
		if (way > 0) {
			Vec3 p = ground(s, WAY.x, WAY.z).add(0, WAY.y, 0);
			h.portal(p, new Vec3(-.8, 0, .6), new Vec3(.6, 0, .8), 1.9f * way, true, c * 1.7f, .05f, 0, 0);
			h.flakesUp((i, a, b, z) -> p.add(Math.cos(a * 6.28) * 1.1 * way, Math.sin(a * 6.28) * 1.9 * way, Math.cos(a * 6.28) * 1.4 * way + z * .2), 40, 1.6f, .05f, new Vec3(-.2, .7, .3), 0, 99, g);
		}
	}

	// ================================================================ the screen

	private static void fill(GuiGraphics g, float a, int rgb) {
		if (a > .004f) {
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (Math.min(1, a) * 255) << 24 | rgb);
		}
	}

	private static float flash(float c, float when, float speed, float k) {
		return Math.max(0, 1 - Math.abs(c - when) * speed) * k;
	}

	@Override
	public void hud(GuiGraphics g, Playing s, float tick) {
		boolean wait = waits(s, tick);
		float t = at(s, tick), c = clock(s, t), last = ((Cut) s.script).to;
		if (wait) {
			fill(g, 1, 0);
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		if (s.script == ALARM && c > RED) {
			fill(g, .2f * (.55f + .45f * Mth.cos((c - RED) * 7.5f)), 0xC01008);
		}
		float white = s.script == LINK_HOME || s.script == LINK_THERE ? Math.max(Math.max(s.script == LINK_HOME ? flash(c, HOME_ON, 12, .35f) : 0, flash(c, THERE_ON, 12, .35f)), flash(c, MEET, 9, .4f))
				: s.script == SENSES_DOOM ? flash(c, OPENS, 12, .25f) : s.script == FALL ? flash(c, DIES, 12, .3f) : s.script == SAVED ? Math.max(Math.max(flash(c, GO, 9, .4f), flash(c, FREE, 7, .5f)), c >= 6.4f ? .7f * (1 - smooth(6.4f, 7, c)) : 0) : 0;
		fill(g, white, 0xFFFFFF);
		fill(g, Math.max(1 - smooth(0, s.script == GETS_UP ? .12f : .4f, t), smooth(last - .3f, last - .05f, t)), 0);
		if (s.script == LINK_HOME) {
			headline(g, c > 9.15f ? "29:59" : "30:00", "title.projecthero.machines.guard", inOut(c, 8.55f, 8.85f, 9.6f, 9.9f));
		} else if (s.script == LINK_THERE) {
			headline(g, "30:00", "title.projecthero.machines.guard", inOut(c, 7.3f, 7.6f, 8.3f, 8.55f));
		} else if (s.script == SENSES_DOOM) {
			GateScene.line(g, w, h, c, 4.8f, 6.75f, "subtitle.projecthero.machines.two_worlds");
		} else if (s.script == SENSES_WITCHES) {
			says(g, c, 9.3f, 11.1f, "subtitle.projecthero.machines.he_wants", "entity.projecthero.heliodor", 0xFF5A50);
			if (present(s)) {
				says(g, c, 11.3f, 12.95f, "subtitle.projecthero.machines.only_three", "entity.projecthero.superior_spider_man", 0xFF7A6A);
			}
		} else if (s.script == FALL) {
			GateScene.line(g, w, h, c, .3f, 1.9f, "subtitle.projecthero.machines.toys");
			GateScene.line(g, w, h, c, 5.55f, 7.4f, "subtitle.projecthero.machines.find_me");
		} else if (s.script == SAVED) {
			headline(g, c < .75f ? "0:02" : c < GO ? "0:01" : "0:00", null, inOut(c, .1f, .3f, 2, 2.2f));
			headline(g, Component.translatable("title.projecthero.machines.saved").getString(), null, inOut(c, 6.9f, 7.3f, 8.6f, 9));
			says(g, c, 9.3f, 11.4f, "subtitle.projecthero.machines.adequate", "entity.projecthero.superior_spider_man", 0xFF7A6A);
		} else if (s.script == GETS_UP) {
			says(g, c, 4.5f, 5.85f, "subtitle.projecthero.machines.my_roof", "entity.projecthero.superior_spider_man", 0xFF7A6A);
			says(g, c, 6.8f, 7.85f, "subtitle.projecthero.machines.help_myself", "entity.projecthero.superior_spider_man", 0xFF7A6A);
		}
	}

	private static void headline(GuiGraphics g, String text, String under, float k) {
		int a = (int) (255 * k), w = g.guiWidth(), h = g.guiHeight();
		if (a < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int y = Math.round(h * .2f);
		g.fillGradient(0, y - 14, w, y + 14, 0, a / 2 << 24);
		g.fillGradient(0, y + 14, w, y + 50, a / 2 << 24, 0);
		centred(g, mc, Component.literal(text), y, Math.min(3, (w - 20f) / mc.font.width(text)), a << 24 | 0xFFFFFF);
		if (under != null) {
			centred(g, mc, Component.translatable(under), y + 30, 1.5f, a << 24 | 0xE8ECEC);
		}
	}

	private static void centred(GuiGraphics g, Minecraft mc, Component text, int y, float size, int rgb) {
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() / 2f, y, 0);
		g.pose().scale(size, size, 1);
		g.drawString(mc.font, text, -mc.font.width(text) / 2, 0, rgb, true);
		g.pose().popPose();
	}

	private static void says(GuiGraphics g, float t, float from, float to, String key, String who, int rgb) {
		int w = g.guiWidth(), a = (int) (255 * inOut(t, from, from + .15f, to - .2f, to));
		if (a < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		List<FormattedCharSequence> rows = mc.font.split(Component.translatable(key), Math.min(w - 40, 320));
		int y = Math.round(g.guiHeight() * .88f) - 8 - rows.size() * 11;
		Component name = Component.translatable(who).withStyle(ChatFormatting.BOLD);
		g.drawString(mc.font, name, (w - mc.font.width(name)) / 2, y - 13, a << 24 | rgb, true);
		for (FormattedCharSequence r : rows) {
			g.drawString(mc.font, r, (w - mc.font.width(r)) / 2, y, a << 24 | 0xFFFFFF, true);
			y += 11;
		}
	}
}
