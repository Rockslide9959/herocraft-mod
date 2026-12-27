package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.BentPose.v;
import static com.projecthero.mod.client.incursion.GateScene.k;
import static com.projecthero.mod.client.incursion.GateScene.keys;
import static com.projecthero.mod.client.incursion.GateScene.on;
import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.hash;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.n1;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.incursion.other.OtherScenes.HELPS;
import static com.projecthero.mod.incursion.other.OtherScenes.HOLD;
import static com.projecthero.mod.incursion.other.OtherScenes.REFUSES;

import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicClient.Playing;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.client.incursion.SuperiorFigure.Lamp;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;
import com.projecthero.mod.incursion.other.OtherScenes;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Superior Spider-Man's answer as the user approved it (previews 6a and 6b), in the previews' numbers and seconds. Both begin with him
 * hanging from a sign in the rain; {@link OtherScenes#HELPS} then runs on the preview's clock 1.7 s behind, {@link OtherScenes#REFUSES} 3 s behind.
 * {@code focus} is the middle of the laboratory's deck; x to the visitors' left hand is minus, z towards them.
 */
final class SuperiorFx implements CinematicFx {
	/** The corner of the sign he holds, from the middle of the deck; the place he watches from. */
	static final Vec3 CORNER = new Vec3(-3.5, 10, -4);
	private static final Vec3 PERCH = CORNER.add(.9, -1.5, 0), UP = new Vec3(0, 1, 0);
	static final BentPose HANG = BentPose.of(v(.7, .62, -.05), v(-1, -.22, 0), v(1, .72, .12), v(-.62, -1, .3)).low(v(.84, .55, .1), v(-.4, -1, .02), v(.3, -1, .12), v(1, -.42, .1)).body(-.1, .56, .24).whole(-.06, 0, 0, 0).head(.26, .04, .08).own();
	private static final float LAND = 3;
	private static final float[] OUT = { 5.5f, 5.75f, 6, 6.25f }, HITS = { 7.35f, 7.75f, 9.55f };
	private static final float[] DUST = { .42f, .38f, .36f };

	private static final BentPose CROUCH = BentPose.of(v(.35, -.9, .55), v(-.4, -.75, .65), v(.6, -.55, .5), v(-.55, -.6, .5)).body(0, .55, 0).head(.5, 0, 0);
	private static final BentPose LANDS = BentPose.of(v(.35, -1, .45), v(-.85, -.1, -.5), v(.3, -.3, -.9), v(-.45, -.5, .75)).body(0, .62, 0).head(.35, 0, 0);
	private static final BentPose STANDS = BentPose.of(v(.3, -1, .2), v(-.3, -1, .2), v(.16, -1, .08), v(-.16, -1, -.08)).head(-.04, 0, 0);
	private static final BentPose TALKS = BentPose.of(v(-.75, -.45, .72), v(.75, -.6, .7), v(.1, -1, .04), v(-.1, -1, -.04)).head(.06, 0, .07);
	private static final BentPose SHOWS = BentPose.of(v(.36, -.95, .25), v(-.82, -.06, .5), v(.16, -1, .1), v(-.16, -1, -.1)).body(-.12, 0, 0).head(-.02, .2, 0);
	private static final BentPose BACK = BentPose.of(v(-.45, -.75, -.5), v(.45, -.75, -.5), v(.14, -1, .02), v(-.14, -1, -.02)).head(.22, 0, 0);
	private static final BentPose POINTS = BentPose.of(v(.45, -.7, .5), v(-.3, -1, .15), v(.16, -1, .08), v(-.16, -1, -.08)).head(-.04, .06, 0);
	private static final BentPose ARMED = BentPose.of(v(.75, -.6, .35), v(-.75, -.6, .35), v(.3, -1, .25), v(-.3, -1, -.2)).body(0, .22, 0).head(.12, 0, 0);
	private static final BentPose LEAPS = BentPose.of(v(.55, .15, .85), v(-.6, .25, .8), v(.35, -.5, .7), v(-.3, -.8, -.45)).body(0, .35, 0).head(.25, 0, 0);

	private static final ScenePose STAND = ScenePose.REST.legs(v(.09, -1, .03), v(-.09, -1, -.04)),
			GUARD = new ScenePose(v(.2, -.45, .75), v(-.1, -.3, .85), v(.16, -1, -.3), v(-.12, -1, .3), v(0, 0, 0), -.25f, .08f, 0),
			SHIELD = new ScenePose(v(-.35, .25, .9), v(.2, .1, .9), v(.14, -1, -.45), v(-.12, -1, .35), v(-.15, 0, 0), 0, .12f, 0),
			FLY = new ScenePose(v(.8, .1, .5), v(-.8, .2, .4), v(.2, -.6, .8), v(-.2, -.7, .6), v(.3, 0, 0), 0, -.1f, 0),
			LIE = new ScenePose(v(.8, -.6, 0), v(-.6, -.8, 0), v(.2, -1, 0), v(-.12, -1, 0), v(.2, .4, 0), 0, 0, 0);

	private final Hex hex = new Hex();
	private final SuperiorFigure fig = new SuperiorFigure();
	/** What the last picture was made of: his feet, and how far his arms were. */
	private Vec3 him = Vec3.ZERO;

	private static float at(Playing s, float tick) {
		return s.script instanceof Cut c ? c.at(tick) : 0;
	}

	private static boolean waits(Playing s, float tick) {
		return s.script instanceof Cut c && tick < c.lead;
	}

	/** -1 = the beginning, 0 = "he helps", 1 = "he refuses". */
	private static int part(Playing s, float t) {
		return t < HOLD ? -1 : s.script == HELPS || t < 5.6f ? 0 : 1;
	}

	/** The time on the preview's own clock. */
	private static float clock(Playing s, float t) {
		int p = part(s, t);
		return p < 0 ? t : p == 0 ? t - 1.7f : t - 3;
	}

	private static int shot(int part, float c) {
		float[] cuts = part == 0 ? new float[] { 0, 1.9f, 3.9f, 6.6f } : new float[] { 0, 2.6f, 5.2f, 6.7f, 8.4f };
		int n = 0;
		while (n < cuts.length - 1 && c >= cuts[n + 1] - 1e-4f) {
			n++;
		}
		return n;
	}

	private static float since(int part, float c) {
		return c - (part == 0 ? new float[] { 0, 1.9f, 3.9f, 6.6f } : new float[] { 0, 2.6f, 5.2f, 6.7f, 8.4f })[shot(part, c)];
	}

	// ================================================================ the camera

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

	/** {@code e} = where from {time, x, z, y}, {@code a} = where to, {@code f} = {time, field of view}: as the previews write it. */
	private static double[] cam(Playing s, float t, double[][] e, double[][] a, double[][] f, String fe, Vec3 q) {
		double[] p = keys(t, "s", e), l = keys(t, "s", a), v = keys(t, fe, f);
		Vec3 o = s.focus.add(q);
		return new double[] { o.x + p[1], o.y + p[3], o.z + p[2], o.x + l[1], o.y + l[3], o.z + l[2], v[1] };
	}

	private static double[][] m(double[]... k) {
		return k;
	}

	@Override
	public double[] view(Playing s, float tick) {
		float t = at(s, tick), c = clock(s, t);
		int part = part(s, t);
		if (part < 0) {
			float u = smooth(0, 3.2f, t), go = smooth(3.2f, 3.6f, t);
			Vec3 p = s.focus.add(CORNER).add(.72, -.8, .1), eye = p.add(.12, Mth.lerp(u, -1.15, -.95), Mth.lerp(u, 2.75, 2.5)), to = p.add(.06, .1 - .85 * go, 0);
			return new double[] { eye.x, eye.y, eye.z, to.x, to.y, to.z, Mth.lerp(u, 44, 39) + 9 * go };
		}
		int n = shot(part, c);
		float u = since(part, c);
		if (part == 0) {
			Vec3 q = shake(c, new float[] { LAND, .4f, .6f });
			return switch (n) {
				case 0, 1 -> cam(s, u, m(k(0, 3.2, 5.6, .5), k(2, 2.4, 4.9, .75)), m(k(0, -2.6, -4, 8.6), k(.5, -2.2, -3.4, 7.6), k(LAND - 1.9, .2, 0, 1), k(2, .1, 0, 1.35)), m(k(0, 58), k(1.1, 54), k(2, 50)), "s", q);
				case 2 -> cam(s, u, m(k(0, 1.05, 3.1, 1.5), k(2.7, .75, 2.5, 1.62)), m(k(0, -.05, 0, 1.6), k(2.7, -.05, 0, 1.66)), m(k(0, 44), k(2.7, 40)), "s", Vec3.ZERO);
				default -> cam(s, u, m(k(0, 1.5, 5.4, 1.75), k(3.4, 1.2, 4.6, 1.8)), m(k(0, .45, .4, 1.35), k(3.4, .5, .4, 1.45)), m(k(0, 50), k(3.4, 46)), "s", Vec3.ZERO);
			};
		}
		Vec3 q = shake(c, new float[] { 5.5f, .35f, .25f }, new float[] { 5.75f, .4f, .25f }, new float[] { 6, .45f, .25f }, new float[] { 6.25f, .8f, .45f }, new float[] { HITS[0], .8f, .5f }, new float[] { HITS[1], .7f, .6f }, new float[] { HITS[2], 1.4f, .4f });
		return switch (n) {
			case 0, 1 -> cam(s, u, m(k(0, -.9, 2.7, 1.62), k(2.6, -.62, 2.15, 1.66)), m(k(0, .05, 0, 1.62), k(2.6, .02, 0, 1.66)), m(k(0, 42), k(2.6, 38)), "s", Vec3.ZERO);
			case 2 -> cam(s, u, m(k(0, .5, 3.7, .35), k(1.5, .35, 4.2, .3)), m(k(0, 0, 0, 1.5), k(1.5, 0, 0, 1.75)), m(k(0, 56), k(1.5, 66)), "s", q);
			case 3 -> cam(s, u, m(k(0, 5.6, 3.4, 1.4), k(1.7, 5, 4.4, 1.2)), m(k(0, .2, 3, 1.3), k(.65, .4, 4.2, 1.2), k(1.7, .6, 5.6, 1.3)), m(k(0, 56), k(1.7, 60)), "s", q);
			default -> cam(s, u, m(k(0, .3, 9, .55), k(1.6, .3, 9, .5)), m(k(0, .1, 3, 2.4), k(1.6, .2, 5.6, 1.9)), m(k(0, 62), k(1.6, 74)), "i", q);
		};
	}

	/** How bright the lightning is now. */
	private static float flash(Playing s, float t) {
		int p = part(s, t);
		return p < 0 ? Math.max(inOut(t, .7f, .73f, .77f, .84f), .75f * inOut(t, .9f, .93f, .97f, 1.5f)) : p == 1 ? inOut(t - 3, 6.25f, 6.28f, 6.33f, 6.75f) : 0;
	}

	@Override
	public float[] sky(Playing s, float tick) {
		float f = flash(s, at(s, tick));
		return new float[] { .1f + .5f * f, .13f + .55f * f, .24f + .6f * f, .75f };
	}

	// ================================================================ who is there

	/** When the player with that number is struck, or never. */
	private static float struck(int i) {
		return i == 0 ? HITS[0] : i == 1 ? HITS[1] : 99;
	}

	@Override
	public boolean hides(Playing s, Entity e, float tick) {
		if (e instanceof SuperiorEntity) {
			return true;
		}
		if (e.getId() != s.owner) {
			return false;
		}
		float t = at(s, tick), c = clock(s, t);
		int part = part(s, t), n = part < 0 ? 0 : shot(part, c), i = (int) s.extra;
		return waits(s, tick) || part < 0 || part == 0 && (n >= 2 || n == 1 && i == 1) || part == 1 && (n < 2 || c > struck(i));
	}

	@Override
	public void pose(PlayerModel<?> m, Playing s, float tick) {
		float t = at(s, tick), c = clock(s, t);
		int part = part(s, t), i = (int) s.extra;
		ScenePose p = STAND;
		if (part == 0) {
			float up = 1 - smooth(2.5f, LAND, c), jump = smooth(LAND - .5f, LAND - .1f, c) * (1 - smooth(3.9f, 4.6f, c));
			p = ScenePose.mix(ScenePose.mix(STAND, STAND.head(.45, -.45, 0), up), GUARD, jump);
			if (c > 6.6f) {
				p = STAND.head(-.12, .1 * Mth.sin(c), 0);
			}
		} else if (part == 1) {
			p = ScenePose.mix(STAND, GUARD, smooth(3 + i * .1f, 4, c) * .5f + .5f * smooth(5.3f, 5.8f, c));
			float u = c - struck(i);
			if (u > 0) {
				p = flight(i, u).y > .05 ? ScenePose.mix(GUARD, FLY, clamp(u / .12f)) : LIE;
				p.apply(m, true);
				return;
			}
			if (i > 1) {
				p = ScenePose.mix(p, SHIELD, smooth(7.4f, 8.3f, c));
			}
		}
		p.apply(m, false);
	}

	/** How far somebody he has struck has flown after {@code u} seconds. */
	private static Vec3 flight(int i, float u) {
		double w = 1 - Math.exp(-u * 2.6);
		return new Vec3((i == 1 ? 2.6 : .7) * w, Math.max(0, 1.9 * u * 2.4 - 9 * u * u * .62), 5.2 * w);
	}

	private static Vec3 spot(int i) {
		double[] p = OtherScenes.PARTY[Math.floorMod(i, OtherScenes.PARTY.length)];
		return new Vec3(p[0], 0, p[1]);
	}

	/** The player of this scene themself, with everything they wear, somewhere else. */
	static void mate(Minecraft mc, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Playing s, Vec3 at, float yaw, float lean, float partial) {
		if (mc.level == null || !(mc.level.getEntity(s.owner) instanceof Player p)) {
			return;
		}
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		stack.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) - yaw));
		if (lean != 0) {
			float b = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
			stack.translate(0, .7 - .55 * clamp((Math.abs(lean) - .9f) / .6f), 0);
			stack.mulPose(Axis.YP.rotationDegrees(-b));
			stack.mulPose(Axis.XP.rotation(-lean));
			stack.mulPose(Axis.YP.rotationDegrees(b));
			stack.translate(0, -.7, 0);
		}
		mc.getEntityRenderDispatcher().getRenderer(p).render(p, yaw, partial, stack, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.add(0, 1, 0))));
		stack.popPose();
	}

	// ================================================================ what is solid

	@Override
	public void solid(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = at(s, tick), c = clock(s, t), partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		int part = part(s, t), i = (int) s.extra;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack stack = ctx.matrixStack();
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		if (part == 1 && c > struck(i) && shot(1, c) == 3) {
			float u = c - struck(i);
			Vec3 f = flight(i, u);
			mate(mc, stack, buffers, cam, s, s.focus.add(spot(i)).add(f), 180, f.y > .05 ? .9f : 1.5f, partial);
		} else if (part == 0 && shot(0, c) == 3 && i == 0) {
			mate(mc, stack, buffers, cam, s, s.focus.add(3, 0, 2.3), yaw(-1.6, -1), 0, partial);
		}
		if (CinematicClient.draws(s)) {
			draw(ctx, stack, buffers, cam, s, t, c, part);
		}
		buffers.endBatch();
	}

	static float yaw(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	private void draw(WorldRenderContext ctx, PoseStack stack, MultiBufferSource buffers, Vec3 cam, Playing s, float t, float c, int part) {
		BentPose p;
		Vec3 at = Vec3.ZERO;
		float yaw = 0, reach = 0;
		boolean air = false;
		float[] open = new float[4];
		Vector3f[] tips = null;
		if (part < 0) {
			float go = smooth(3.2f, 3.6f, t), tilt = smooth(1.6f, 2.75f, t);
			BentPose live = HANG.copy().head(.26 - .03 * tilt, .04, .08 - .06 + .34 * tilt);
			BentPose fall = BentPose.of(v(.6, .3, .3), v(-.8, .1, .3), v(.5, -.4, .7), v(-.4, -.6, .6)).low(v(.5, .7, .4), v(-.7, .5, .5), v(.2, -1, -.3), v(-.2, -1, -.4)).body(0, .4, 0).head(.2, 0, 0).own();
			p = BentPose.mix(live, fall, go);
			fig.solve(HANG, 0, 1, true);
			at = CORNER.subtract(SuperiorFigure.v(fig.rh)).add(.25 * go, -2.4 * go * go, .5 * go);
			air = true;
		} else if (part == 0) {
			if (c < LAND) {
				float u = clamp((c - 1.95f) / (LAND - 1.95f));
				at = new Vec3(PERCH.x * (1 - u), PERCH.y * (1 - u * u), PERCH.z * (1 - u));
				yaw = yaw(.4 * (1 - u), 1);
				p = BentPose.mix(CROUCH, BentPose.of(v(.7, .5, .2), v(-.8, .1, .3), v(.35, -.5, .6), v(-.3, -.8, -.3)).body(0, .3, 0).head(.2, 0, 0), smooth(0, .3f, u));
				air = true;
			} else {
				p = talk(BentPose.steps(c, new float[] { LAND, 3.35f, 3.95f, 4.6f, 6.3f, 6.9f, 10 }, LANDS, LANDS, STANDS, TALKS, TALKS, SHOWS, SHOWS), c);
			}
		} else {
			float v = clamp((c - 6.75f) / (HITS[0] - 6.75f));
			for (int i = 0; i < 4; i++) {
				float u = clamp((c - OUT[new int[] { 2, 3, 0, 1 }[i]]) / .34f);
				open[i] = 1 - (1 - u) * (1 - u) * (1 - u);
			}
			yaw = 180 - 180 * smooth(1.9f, 2.5f, c);
			p = talk(BentPose.steps(c, new float[] { 1.9f, 2.5f, 5.4f, 5.55f, 6.2f, 6.4f, 6.7f }, BACK, POINTS, POINTS, ARMED.copy().body(0, .42, 0).head(-.12, 0, 0), ARMED.copy().body(0, .3, 0).head(.05, 0, 0), ARMED, ARMED), c);
			if (c > 6.7f) {
				at = new Vec3(.15 * v, 1.5 * Math.sin(v * Math.PI), 3.35 * v);
				air = v < 1;
				p = c > HITS[0] ? BentPose.mix(LEAPS, ARMED, smooth(HITS[0], HITS[0] + .3f, c)) : BentPose.mix(ARMED, LEAPS, smooth(0, .3f, v));
				reach = inOut(c, HITS[0] - .2f, HITS[0], HITS[1] + .2f, HITS[1] + .5f);
				tips = new Vector3f[] { spot(0).add(-.1, 1.15, 0).subtract(at).toVector3f(), c > HITS[1] - .25f ? spot(1).add(-.2, 1.1, .1).subtract(at).toVector3f() : null, null, null };
			}
			if (c > 8.4f) {
				float w = clamp((c - 8.95f) / .62f);
				at = new Vec3(.15, .9 * Math.sin(w * 2.6), 3.35 + 4.2 * w * w);
				air = w > 0;
				p = BentPose.mix(ARMED, LEAPS, smooth(0, .25f, w));
				reach = w * w * w;
				Vec3 eye = cam.subtract(s.focus).subtract(at);
				tips = new Vector3f[] { eye.add(.35, .25, -.35).toVector3f(), eye.add(-.3, .3, -.4).toVector3f(), eye.add(.4, -.25, -.5).toVector3f(), eye.add(-.35, -.2, -.55).toVector3f() };
			}
		}
		Vec3 there = s.focus.add(at);
		him = there;
		fig.solve(p, yaw, 1, air);
		fig.lamps = lamps(ctx.camera(), s, t, c, part, at, there);
		float f = flash(s, t);
		fig.ambient(part < 0 ? .024f + .35f * f : .22f + .4f * f, part < 0 ? .03f + .42f * f : .26f + .48f * f, part < 0 ? .055f + .6f * f : .39f + .68f * f);
		stack.pushPose();
		stack.translate(there.x - cam.x, there.y - cam.y, there.z - cam.z);
		fig.to(buffers.getBuffer(RenderType.entityCutoutNoCull(SuperiorFigure.SKIN)), stack.last(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1).drawBody();
		if (part == 1) {
			fig.to(buffers.getBuffer(RenderType.entityCutoutNoCull(SuperiorFigure.ARM)), stack.last(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1).arms(fig.body, open, tips, reach, t, false);
		}
		fig.lamps = null;
		Strands n = new Strands(buffers.getBuffer(Strands.TYPE), stack.last());
		if (part == 0 && c > 1.95f && c < 2.7f) {
			n.thread(fig.rh, CORNER.subtract(at).toVector3f(), 1, .016f, .02f, LightTexture.FULL_BRIGHT);
		}
		if (part < 0 && t < 3.3f) {
			dripping(n, t);
		}
		stack.popPose();
		float map = part == 0 ? smooth(6.75f, 7.3f, c) : 0;
		if (map > 0) {
			stack.pushPose();
			Vec3 o = s.focus.add(1.75, .8, 1.2);
			stack.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);
			map(buffers.getBuffer(RenderType.debugQuads()), stack.last().pose(), map, c);
			stack.popPose();
		}
	}

	private static BentPose talk(BentPose p, float t) {
		BentPose q = p.copy();
		q.bend += Mth.sin(t * 1.5f) * .012f;
		q.hd = v(p.hd[0] + .03 * Mth.sin(t * 5.3f) * Mth.sin(t * 1.4f), p.hd[1] + .04 * Mth.sin(t * 1.9f), p.hd[2]);
		return q;
	}

	/** The previews' lamps, around his feet. */
	private Lamp[] lamps(Camera cam, Playing s, float t, float c, int part, Vec3 at, Vec3 there) {
		if (part < 0) {
			float k = .3f + .7f * smooth(.72f, .95f, t);
			Vector3f a = CORNER.add(.72, -.8, .1).subtract(at).toVector3f(), r = new Vector3f(cam.getLeftVector()).negate(), u = new Vector3f(cam.getUpVector()), f = new Vector3f(cam.getLookVector());
			return new Lamp[] { new Lamp(fig.head.transformPosition(new Vector3f(-8, -5, -6.4f)), .9f, 6.4f * k, 6.9f * k, 7.8f * k), lamp(a, r, u, f, 2.4f, -1.5f, .6f, 3.6f, 2.6f * k, 1.15f * k, .4f * k), lamp(a, r, u, f, 1.3f, 1.8f, 1.7f, 5, 2.6f * k, 3.7f * k, 6.2f * k),
					lamp(a, r, u, f, -2.2f, .2f, 1.3f, 5, 1.6f * k, 2.4f * k, 4.2f * k), lamp(fig.lk, r, u, f, .5f, -.3f, -.35f, 1.3f, 9 * k, 13 * k, 20 * k), lamp(fig.rk, r, u, f, -.2f, -.15f, -.4f, .8f, 7 * k, 10 * k, 15 * k) };
		}
		float k = part == 0 && shot(0, c) == 1 ? 1.5f : 1.25f;
		return new Lamp[] { new Lamp(new Vector3f(-2.2f, 3, 2.8f), 9, 1.3f * k, 1.36f * k, 1.55f * k), new Lamp(new Vector3f(2.6f, 1, 1.8f), 6, 1.5f * k, .7f * k, .28f * k), new Lamp(new Vector3f(.6f, 2.6f, -2.8f), 6, 1 * k, 1.5f * k, 2.6f * k),
				new Lamp(new Vector3f(0, 6, 3), 9, .7f, .8f, 1) };
	}

	private static Lamp lamp(Vector3f a, Vector3f r, Vector3f u, Vector3f f, float x, float y, float z, float far, float cr, float cg, float cb) {
		return new Lamp(new Vector3f(a).add(r.x * x + u.x * y + f.x * z, r.y * x + u.y * y + f.y * z, r.z * x + u.z * y + f.z * z), far, cr, cg, cb);
	}

	/** Rain that runs off him. */
	private void dripping(Strands n, float t) {
		Vector3f[] from = { fig.lh, fig.le, fig.lk, fig.lf, fig.rf, fig.re, fig.head.transformPosition(new Vector3f(0, 0, -4)), fig.head.transformPosition(new Vector3f(-3.5f, 0, -4)), fig.lh, fig.lk };
		for (int s = 0; s < from.length; s++) {
			for (int j = 0; j < 2; j++) {
				float u = (t * 1.35f + hash(s, j, 3)) % 1, h = u < .3f ? 0 : (u - .3f) * (u - .3f) * 3.2f, l = u < .3f ? .02f + u * .08f : .05f + h * .06f;
				Vector3f a = new Vector3f(from[s]).add((hash(s, j, 5) - .5f) * .12f, -.1f - h, (hash(s, j, 6) - .5f) * .12f);
				n.bar(a, new Vector3f(a).add(0, -l, 0), .006f, .006f, 0x7C8AA0, LightTexture.FULL_BRIGHT);
			}
		}
	}

	private static int glowing(double r, double g, double b) {
		return 0xFF000000 | (int) (255 * Math.pow(Math.min(1, r), .4545)) << 16 | (int) (255 * Math.pow(Math.min(1, g), .4545)) << 8 | (int) (255 * Math.pow(Math.min(1, b), .4545));
	}

	private static void column(VertexConsumer c, Matrix4f m, float x, float y0, float y1, float z, float w, int rgb) {
		int side = 0xFF000000 | (rgb >> 17 & 0x7F) * 3 / 2 << 16 | (rgb >> 9 & 0x7F) * 3 / 2 << 8 | (rgb >> 1 & 0x7F) * 3 / 2;
		float[][] q = { { x - w, z - w }, { x + w, z - w }, { x + w, z + w }, { x - w, z + w } };
		for (float[] p : q) {
			c.addVertex(m, p[0], y1, p[1]).setColor(rgb);
		}
		for (int i = 0; i < 4; i++) {
			float[] a = q[i], b = q[(i + 1) % 4];
			c.addVertex(m, a[0], y0, a[1]).setColor(side);
			c.addVertex(m, b[0], y0, b[1]).setColor(side);
			c.addVertex(m, b[0], y1, b[1]).setColor(side);
			c.addVertex(m, a[0], y1, a[1]).setColor(side);
		}
	}

	/** The map that shines out of his cuff: the hill, the castle, and what lies under it. */
	private static void map(VertexConsumer c, Matrix4f m, float grow, float t) {
		float k = .058f * grow, an = t * .35f, cs = Mth.cos(an), sn = Mth.sin(an);
		for (int a = -13; a <= 13; a++) {
			for (int b = -13; b <= 13; b++) {
				float r = Mth.sqrt(a * a + b * b);
				if (r > 13.4f) {
					continue;
				}
				float rg = 1 - Math.abs(Hex.noise2(a * .16 + 3, b * .16 + 8) * 2 - 1), h = Math.max(0, 9.5f - r * .62f + rg * 4 - 2 + Hex.noise2(a * .5, b * .5) * 2) * (r < 3 ? .9f : 1), top = r < 2.2f ? 10.5f : h, y = top * k * 1.15f;
				float sc = .72f + .28f * Mth.sin(y * 60 - t * 9);
				double v = (.035 + Math.pow(top / 10, 1.6) * .34 + .05 * hash(a, 1, b)) * sc;
				column(c, m, (a * cs - b * sn) * k, 0, Math.max(.004f, y), (a * sn + b * cs) * k, k * .43f, glowing(1.3 * v, .13 * v, .1 * v));
			}
		}
		for (float[] w : new float[][] { { 13, 1.1f }, { 15.5f, .6f }, { 17.5f, .3f } }) {
			column(c, m, 0, (w[0] - 2) * k, w[0] * k, 0, w[1] * k, 0xFFFFE6C4);
		}
	}

	// ================================================================ light and weather

	@Override
	public void world(WorldRenderContext ctx, Playing s, float tick) {
		if (ctx.matrixStack() == null || waits(s, tick)) {
			return;
		}
		float t = at(s, tick), c = clock(s, t);
		int part = part(s, t);
		Camera cam = ctx.camera();
		Hex h = hex;
		h.begin(cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t);
		if (s.mine()) {
			float f = flash(s, t);
			Vec3 eye = cam.getPosition(), fwd = new Vec3(cam.getLookVector()), up = h.camUp(), right = h.camRight();
			if (part < 0) { // the City's lights, out of focus
				for (int i = 0; i < 34; i++) {
					double x = (hash(i, 1, 9) * 2 - 1) * 46, y = -26 + 30 * Math.pow(hash(i, 2, 9), 1.6);
					float[] col = new float[][] { { 1.2f, .55f, .16f }, { 1.1f, .3f, .1f }, { .95f, .75f, .4f }, { .3f, .5f, .9f } }[(int) (hash(i, 3, 9) * 3.4f)];
					Vec3 p = eye.add(fwd.scale(48)).add(right.scale(x * .8)).add(up.scale(y * .8));
					h.glow(p, .75f + 1.4f * hash(i, 4, 9), col, .5f, .6f);
					h.glow(p, 2.8f + 2.4f * hash(i, 5, 9), col, .13f, 1);
				}
			}
			if (f > .02f) {
				float[] pale = { .8f, .92f, 1.2f };
				for (int q = 0; q < 2; q++) {
					int n = q == 0 ? 11 : 6, seed = part < 0 ? 1 : 4;
					double x0 = q == 0 ? 9 : 11, y0 = q == 0 ? 30 : 14;
					Vec3[] way = new Vec3[n + 1];
					for (int i = 0; i <= n; i++) {
						way[i] = eye.add(fwd.scale(46)).add(right.scale((x0 + (i == 0 ? 0 : (hash(i, seed, q == 0 ? 34 : 16) - .5) * 7) + i * (q == 0 ? .25 : 1.1)) * .8)).add(up.scale((y0 - i * 3.3) * .8));
					}
					float w = q == 0 ? .27f : .13f;
					h.ribbon(way, n + 1, u -> w, pale, 3, u -> f);
				}
				h.glow(eye.add(fwd.scale(46)).add(right.scale(9)).add(up.scale(16)), 27, new float[] { .5f, .62f, .95f }, .55f, f);
			}
		}
		if (CinematicClient.draws(s)) {
			Vec3 o = s.focus;
			if (part == 0) {
				h.dust(o, c - LAND, 3.4f, 40, 1.3f, .7f, DUST);
				float m = smooth(6.75f, 7.3f, c);
				if (m > 0) {
					Vec3 p = o.add(1.75, .8, 1.2), hand = him.add(SuperiorFigure.v(fig.lh)), lab = p.add(0, 4.6 * .058 * m, 0);
					float on = smooth(7.6f, 8, c), beat = .6f + .4f * Mth.sin(c * 7);
					h.glow(p, 1.1f * m, Hex.SCARLET.mid(), .16f, 1);
					h.glow(lab, .22f * m, Hex.GREEN.mid(), 1.5f * beat, on);
					h.shock(lab, cam.getPosition().subtract(lab).normalize(), .16f + .08f * (c * 1.2f % 1), .012f, Hex.GREEN.mid(), on * (1 - c * 1.2f % 1));
					for (int i = 0; i < 5; i++) {
						Vec3[] way = { hand, p.add((i - 2) * .16, .02, 0) };
						h.ribbon(way, 2, u -> .012f, Hex.SCARLET.mid(), .7f, u -> .5f * m);
					}
				}
			} else if (part == 1) {
				Vec3 neck = him.add(SuperiorFigure.v(fig.neck)).add(0, 0, -.22);
				for (int i = 0; i < 4; i++) {
					h.sparks(neck, c - OUT[i], 34, 7, .5f, Hex.SCARLET, i);
				}
				h.dust(o, c - 6.25f, 2.6f, 14, .45f, .7f, DUST);
				for (int i = 0; i < 2; i++) {
					if (there(s, i)) {
						Vec3 a = o.add(spot(i));
						h.sparks(a.add(0, 1.2, 0), c - HITS[i], 50, 9, .6f, Hex.GOLD, i);
						h.dust(a.add(0, 0, 1.2), c - HITS[i] - .1f, 3, 34, 1.2f, .7f, DUST);
					}
				}
			}
		}
		h.flush(ctx.matrixStack(), Minecraft.getInstance().renderBuffers().bufferSource());
	}

	/** Is somebody standing at that place? */
	private static boolean there(Playing s, int i) {
		return CinematicClient.sharing(s) > i;
	}

	// ================================================================ sounds, the screen

	@Override
	public void tick(Playing s, int tick) {
		if (!s.mine() || waits(s, tick)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float b = at(s, tick), a = b - .05f;
		Vec3 o = s.focus;
		on(a, b, .75f, mc, o.add(20, 30, -40), SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, .8f);
		on(a, b, 1.7f, mc, o.add(CORNER), SoundEvents.CHAIN_STEP, .5f, .6f);
		on(a, b, 3.25f, mc, o.add(CORNER), SoundEvents.COBWEB_PLACE, .8f, 1.4f);
		on(a, b, 3.7f, mc, o.add(CORNER), SoundEvents.ELYTRA_FLYING, .25f, 1.8f);
		on(a, b, LAND + 1.7f, mc, o, SoundEvents.PLAYER_BIG_FALL, 1.2f, .7f);
		if (s.script == HELPS) {
			on(a, b, 6.75f + 1.7f, mc, o.add(1.75, 1, 1.2), SoundEvents.BEACON_POWER_SELECT, .7f, 1.6f);
			on(a, b, 7.6f + 1.7f, mc, o.add(1.75, 1, 1.2), SoundEvents.NOTE_BLOCK_BIT.value(), .8f, 1.6f);
		} else {
			on(a, b, 6.2f, mc, o, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .6f, .8f);
			for (int i = 0; i < 4; i++) {
				on(a, b, 3 + OUT[i], mc, o, SoundEvents.PISTON_EXTEND, 1, 1.1f + .1f * i);
				on(a, b, 3 + OUT[i] + .05f, mc, o, SoundEvents.TRIDENT_THROW.value(), 1, .8f + .1f * i);
			}
			on(a, b, 9.27f, mc, o.add(10, 30, -30), SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6f, 1);
			on(a, b, 9.8f, mc, o, SoundEvents.RAVAGER_ROAR, .5f, 1.5f);
			for (int i = 0; i < 2; i++) {
				if (there(s, i)) {
					on(a, b, 3 + HITS[i], mc, o.add(spot(i)), SoundEvents.PLAYER_ATTACK_CRIT, 1.5f, .6f);
					on(a, b, 3 + HITS[i] + .02f, mc, o.add(spot(i)), SoundEvents.IRON_GOLEM_ATTACK, 1.2f, .8f);
				}
			}
			on(a, b, 11.95f, mc, o.add(0, 1, 5), SoundEvents.TRIDENT_RIPTIDE_3.value(), .9f, 1.3f);
			on(a, b, 3 + HITS[2] - .03f, mc, mc.gameRenderer.getMainCamera().getPosition(), SoundEvents.ANVIL_LAND, 1.2f, .5f);
		}
	}

	private static void fill(GuiGraphics g, float a, int rgb) {
		if (a > .004f) {
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (Math.min(1, a) * 255) << 24 | rgb);
		}
	}

	@Override
	public void hud(GuiGraphics g, Playing s, float tick) {
		float t = at(s, tick), c = clock(s, t);
		int part = part(s, t);
		boolean wait = waits(s, tick);
		if (!wait) {
			rain(g, t, part < 0 ? 1 : .8f);
		}
		fill(g, wait ? 1 : 1 - smooth(0, .45f, t), 0);
		if (part == 0 && s.script == HELPS) {
			fill(g, smooth(9.6f, 9.95f, c), 0);
			says(g, c, 4.1f, 6.5f, "subtitle.projecthero.superior.help1");
			says(g, c, 6.9f, 9.6f, "subtitle.projecthero.superior.help2");
		} else if (part == 1) {
			fill(g, smooth(HITS[2] - .03f, HITS[2], c), 0);
			says(g, c, 2.6f, 5.2f, "subtitle.projecthero.superior.refuse1");
			says(g, c, 5.4f, 6.75f, "subtitle.projecthero.superior.refuse2");
		}
	}

	/** Rain over the finished picture, slanting a little. */
	private static void rain(GuiGraphics g, float t, float a) {
		int w = g.guiWidth(), h = g.guiHeight();
		float wind = .16f;
		Matrix4f m = g.pose().last().pose();
		VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
		for (int i = 0; i < 210; i++) {
			float z = hash(i, 3, 41), l = h * (.035f + .075f * z), y = (hash(i, 2, 41) + t * (1.7f + 1.5f * z)) % 1 * (h + 2 * l) - l, x = (hash(i, 1, 41) * 1.3f - .15f) * w - wind * (y - h / 2f), wide = h / 720f * (.7f + 1.5f * z * z);
			int rgb = (int) (255 * (.1f + .3f * z * z) * a) << 24 | 0xBED2F0;
			v.addVertex(m, x, y, 0).setColor(rgb);
			v.addVertex(m, x - wind * l, y + l, 0).setColor(rgb);
			v.addVertex(m, x - wind * l + wide, y + l, 0).setColor(rgb);
			v.addVertex(m, x + wide, y, 0).setColor(rgb);
		}
		g.flush();
	}

	private static void says(GuiGraphics g, float t, float from, float to, String key) {
		int w = g.guiWidth(), a = (int) (255 * inOut(t, from, from + .15f, to - .2f, to));
		if (a < 8) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		List<FormattedCharSequence> rows = mc.font.split(Component.translatable(key), Math.min(w - 40, 320));
		int y = Math.round(g.guiHeight() * .88f) - 8 - rows.size() * 11;
		Component name = Component.translatable("entity.projecthero.superior_spider_man").withStyle(ChatFormatting.BOLD);
		g.drawString(mc.font, name, (w - mc.font.width(name)) / 2, y - 13, a << 24 | 0xFF7A6A, true);
		for (FormattedCharSequence r : rows) {
			g.drawString(mc.font, r, (w - mc.font.width(r)) / 2, y, a << 24 | 0xFFFFFF, true);
			y += 11;
		}
	}
}
