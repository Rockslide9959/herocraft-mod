package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.BentPose.v;
import static com.projecthero.mod.incursion.other.SuperiorEntity.*;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.incursion.other.SuperiorEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Superior Spider-Man in the world: one pose or run of poses for every move of {@link SuperiorEntity}, his arms and his webs. */
final class SuperiorRenderer extends EntityRenderer<SuperiorEntity> {
	private static final float[] RED = { 1, .2f, .12f };
	static final BentPose FOLDED = BentPose.of(v(-.75, -.45, .72), v(.75, -.6, .7), v(.14, -1, .04), v(-.14, -1, -.04)).head(.04, 0, .05);
	private static final BentPose READY = BentPose.of(v(.5, -.8, .35), v(-.5, -.75, .45), v(.42, -1, .35), v(-.4, -1, -.1)).low(v(-.1, -.1, 1), v(.15, .15, 1), v(.1, -1, -.3), v(-.15, -1, -.45)).body(-.18, .34, 0).head(.28, 0, 0);
	private static final BentPose CROUCH = BentPose.of(v(.35, -.9, .55), v(-.4, -.75, .65), v(.7, -.45, .6), v(-.65, -.45, .6)).body(0, .6, 0).head(.55, 0, 0);
	private static final BentPose LEAP = BentPose.of(v(.55, .15, .85), v(-.6, .25, .8), v(.35, -.5, .7), v(-.3, -.8, -.45)).body(0, .35, 0).head(.25, 0, 0);
	private static final BentPose BURST = BentPose.of(v(.75, -.6, .35), v(-.75, -.6, .35), v(.3, -1, .25), v(-.3, -1, -.2)).body(0, .22, 0).head(.12, 0, 0);
	private static final BentPose KNEELS = BentPose.of(v(.25, -.8, .6), v(-.3, -1, .1), v(.15, -.1, 1), v(-.12, -1, .02)).low(v(-.2, -.4, .9), v(.05, -1, .3), v(.05, -1, -.1), v(-.05, -.12, -1)).body(0, .5, 0).head(-.45, 0, 0);
	private static final BentPose CLINGS = BentPose.of(v(.8, .5, .5), v(-.75, .2, .7), v(.8, -.1, .7), v(-.85, -.35, .5)).low(v(.3, .8, .5), v(-.2, .5, .9), v(.2, -.9, .3), v(-.3, -.9, .2)).body(0, .55, 0).head(.7, 0, 0);
	private static final BentPose SWINGS = BentPose.of(v(.2, 1, .35), v(-.8, -.2, .3), v(.2, -.6, .8), v(-.2, -.8, .5)).low(v(.05, 1, .3), v(-.4, -.3, .9), v(.1, -.8, -.6), v(-.1, -.6, -.8)).whole(-.35, 0, 0, 0).head(.3, 0, 0);

	private final SuperiorFigure fig = new SuperiorFigure();
	private final Hex hex = new Hex();

	SuperiorRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = .5f;
	}

	@Override
	public ResourceLocation getTextureLocation(SuperiorEntity e) {
		return SuperiorFigure.SKIN;
	}

	private static float bell(float t, float at, float before, float after) {
		return Hex.smooth(at - before, at, t) * (1 - Hex.smooth(at, at + after, t));
	}

	private static BentPose arms(BentPose p, float[] ra, float[] fr, float[] la, float[] fl) {
		BentPose q = p.copy();
		q.ra = ra;
		q.fr = fr;
		q.la = la;
		q.fl = fl;
		return q;
	}

	private static BentPose base(SuperiorEntity e, float partial, float secs) {
		float speed = Math.min(1, e.walkAnimation.speed(partial)), phase = e.walkAnimation.position(partial) * .72f;
		boolean calm = !e.isAggressive();
		BentPose still = calm ? FOLDED.copy() : READY.copy();
		still.bend += Mth.sin(secs * 2) * .015f;
		if (e.mood() == ALLY && calm) {
			still.hd = v(.04 + .03 * Mth.sin(secs * 1.3f), .12 * Mth.sin(secs * .7f), .05);
		}
		BentPose run = BentPose.gait(phase, .95f, .8f).body(-.1 * Mth.sin(phase), .42, 0).head(.3, 0, 0);
		if (!e.onGround() && Math.abs(e.getDeltaMovement().y) > .12) {
			return LEAP;
		}
		return BentPose.mix(still, run, Hex.smooth(.08f, .45f, speed));
	}

	private static BentPose act(SuperiorEntity e, int a, float t, float secs, BentPose base) {
		boolean arms = e.stage() >= 2;
		switch (a) {
			case STRIKE -> {
				BentPose r = arms(READY, v(.12, -.05, 1), v(-.05, .02, 1), v(-.5, -.8, .2), v(.1, .3, .9)).body(.5, .3, 0), l = arms(READY, v(.5, -.8, .2), v(-.1, .3, .9), v(-.12, -.05, 1), v(.05, .05, 1)).body(-.55, .3, 0);
				BentPose kick = BentPose.of(v(.7, -.3, -.5), v(-.8, .1, .4), v(.15, .15, 1), v(-.12, -1, -.1)).low(null, null, v(.05, .2, 1), null).body(0, -.3, .1).head(-.1, 0, 0);
				return BentPose.steps(t, new float[] { 0, 5, 8, 12, 15, 20, 24, 30 }, base, l, r, r, l, READY, kick, READY);
			}
			case KICK -> {
				BentPose fly = BentPose.of(v(.5, .6, -.3), v(-.6, .4, -.2), v(.1, -.12, 1), v(-.12, -.35, .9)).low(null, null, v(.05, -.1, 1), v(-.1, -.5, .8)).whole(-.75, 0, 0, 0).head(.55, 0, 0);
				BentPose aim = arms(CROUCH, v(.15, .3, 1), v(0, .3, 1), v(-.15, .3, 1), v(0, .3, 1));
				return BentPose.steps(t, new float[] { 0, 6, 11, 14, 20, 24 }, base, aim, aim, fly, fly, CROUCH);
			}
			case UPPER -> {
				BentPose low = arms(CROUCH, v(.4, -1, -.2), v(0, -.4, .9), v(-.3, -.3, .9), null), up = arms(READY, v(.1, .95, .45), v(0, 1, .1), v(-.5, -.9, -.2), null).body(.4, -.15, 0).head(.4, 0, 0), down = arms(READY, v(.2, .8, .7), v(0, .5, 1), v(-.2, .8, .7), v(0, .5, 1));
				return BentPose.steps(t, new float[] { 0, 6, 10, 17, 21, 24, 31 }, base, low, up, up, down, arms(CROUCH, v(.2, -.8, .7), null, v(-.2, -.8, .7), null), READY);
			}
			case WHIP -> {
				BentPose out = arms(READY, v(1, -.05, .2), v(1, 0, .1), v(-.6, -.4, .5), null).body(0, .25, 0).copy();
				out.turn = -Mth.TWO_PI * Hex.smooth(9, 20, t);
				BentPose wind = arms(READY, v(-.3, -.1, 1), v(-.9, .1, .4), v(-.7, -.4, -.3), null).body(-.8, .25, 0);
				return t < 9 ? BentPose.mix(base, wind, Hex.smooth(0, 7, t)) : t < 21 ? BentPose.mix(wind, out, Math.min(1, (t - 9) / 2)) : BentPose.mix(out(out), READY, Hex.smooth(21, 25, t));
			}
			case COUNTER -> {
				BentPose wait = arms(READY, v(.25, -.5, .8), v(-.6, .6, .5), v(-.25, -.45, .8), v(.5, .7, .4)).body(0, .15, 0).head(.12, 0, .12 * Mth.sin(secs * 1.7f));
				return BentPose.mix(base, wait, Hex.smooth(0, 6, t));
			}
			case SHOTS -> {
				BentPose r = arms(READY, v(.12, .02, 1), v(0, .06, 1), v(-.5, -.8, .3), null).body(.25, .2, 0), l = arms(READY, v(.5, -.8, .3), null, v(-.12, .02, 1), v(0, .06, 1)).body(-.25, .2, 0);
				return BentPose.steps(t, new float[] { 0, 8, 12, 15, 18, 21, 26, 30 }, base, r, r, l, l, r, r, READY);
			}
			case BOMB, NET, MINES -> {
				BentPose back = arms(READY, v(.5, .5, -.7), v(.1, .9, .3), v(-.5, .5, -.7), v(-.1, .9, .3)).body(0, -.2, 0), fwd = arms(READY, v(.2, a == MINES ? -.7 : -.05, 1), v(0, a == MINES ? -.6 : .05, 1), v(-.2, a == MINES ? -.7 : -.05, 1), v(0, a == MINES ? -.6 : .05, 1)).body(0, .5, 0);
				return BentPose.steps(t, new float[] { 0, 9, 13, 19, 26 }, base, back, fwd, fwd, READY);
			}
			case YANK -> {
				BentPose shot = arms(READY, v(.1, .02, 1), v(0, .04, 1), v(-.1, -.1, 1), v(.05, 0, 1)), pull = arms(READY, v(.5, -.5, -.6), v(.1, .1, 1), v(-.4, -.6, -.5), v(-.1, .1, 1)).body(.5, -.1, 0);
				return BentPose.steps(t, new float[] { 0, 6, 12, 16, 22 }, base, shot, shot, pull, READY);
			}
			case HURL -> {
				BentPose reach = arms(READY, v(.25, -.1, 1), v(-.1, 0, 1), v(-.25, -.1, 1), v(.1, 0, 1));
				return BentPose.mix(base, reach.copy().body(0, t > HURL_AT ? -.15 : .4, 0), Hex.smooth(0, 9, t));
			}
			case BLOSSOM -> {
				BentPose ball = BentPose.of(v(.2, -.5, .9), v(-.2, -.5, .9), v(.25, .1, 1), v(-.25, .1, 1)).low(v(-.5, -.3, .8), v(.5, -.3, .8), v(.1, -1, -.3), v(-.1, -1, -.3)).body(0, .7, 0), star = BentPose.of(v(1, .5, .1), v(-1, .5, .1), v(.7, -.8, .1), v(-.7, -.8, .1)).low(v(1, .5, .1), v(-1, .5, .1), v(.7, -.8, 0), v(-.7, -.8, 0));
				star.turn = secs * 14;
				ball.turn = secs * 14;
				return BentPose.steps(t, new float[] { 0, 5, 20, BLOSSOM_AT, BLOSSOM_AT + 6, BLOSSOM_AT + 14 }, base, ball, ball, star, star, CROUCH);
			}
			case HIDE -> {
				return CLINGS;
			}
			case SWING -> {
				return SWINGS;
			}
			case DODGE -> {
				BentPose p = arms(CROUCH, v(.9, .4, .2), null, v(-.9, .4, .2), null).copy();
				float u = Hex.clamp(t / 8);
				if (e.variant()) {
					p.pitch = -Mth.TWO_PI * Hex.smooth(0, 1, u);
				} else {
					p.roll = Mth.sin(u * Mth.PI) * .9f;
					p.tw = .5f * Mth.sin(u * Mth.PI);
				}
				return BentPose.mix(base, p, Hex.smooth(0, 2, t) * (1 - Hex.smooth(6.5f, 9, t)));
			}
			case OPEN -> {
				float br = Mth.sin(secs * 7);
				return BentPose.mix(base, BentPose.of(v(.3, -.8, .6), v(-.35, -.7, .65), v(.3, -1, .3), v(-.3, -1, -.1)).low(v(.1, -.9, .5), v(-.1, -.9, .5), v(.15, -1, -.25), v(-.2, -1, -.4)).body(.08 * Mth.sin(secs * 2.1f), .72 + .05 * br, 0).head(-.1 + .06 * br, 0, .15 * Mth.sin(secs * 2.6f)), Hex.smooth(0, 5, t));
			}
			case STAGE -> {
				BentPose curl = arms(CROUCH, v(.3, -.8, .7), v(-.5, -.2, .8), v(-.3, -.8, .7), v(.5, -.2, .8)).copy().body(0, .75, 0).head(-.2, 0, 0);
				return BentPose.steps(t, new float[] { 0, 12, 19, 26, 44 }, base, curl, curl, BURST.copy().body(0, -.12, 0).head(.35, 0, 0), BURST);
			}
			case SLASH, SKEWER, GRAB, HOLD, BOTS, RISE -> {
				if (a == RISE) {
					return BentPose.mix(KNEELS, base, Hex.smooth(4, 26, t));
				}
				return BentPose.mix(base, a == SKEWER && t > 30 ? BURST.copy().body(0, .45, 0) : BURST, Hex.smooth(0, 8, t));
			}
			case GUARD -> {
				return BentPose.mix(base, arms(CROUCH, v(.25, -.2, .95), v(-.5, .6, .6), v(-.25, -.2, .95), v(.5, .6, .6)).copy().body(0, .35, 0), Hex.smooth(0, 6, t));
			}
			case JAM -> {
				return BentPose.steps(t, new float[] { 0, 9, JAM_AT, JAM_AT + 3, JAM_AT + 12 }, base, arms(READY, v(.15, 1, .2), v(0, 1, .1), v(-.6, -.6, .3), null), arms(READY, v(.15, 1, .2), v(0, 1, .1), v(-.6, -.6, .3), null), arms(CROUCH, v(.2, -.7, .8), v(0, -1, .3), v(-.7, -.4, .3), null), READY);
			}
			case KNEEL -> {
				return BentPose.mix(base, KNEELS, Hex.smooth(0, 10, t));
			}
			default -> {
				return base;
			}
		}
	}

	/** Once round and standing as before. */
	private static BentPose out(BentPose p) {
		BentPose q = p.copy();
		q.turn = 0;
		return q;
	}

	private static float opening(SuperiorEntity e, int a, float t, int i, float out) {
		if ((e.lost() & 1 << i) != 0) {
			return 0;
		}
		if (a == STAGE) { // one after the other, the low pair first
			float at = 19 + new int[] { 2, 3, 0, 1 }[i] * 3.5f;
			return 1 - (float) Math.pow(1 - Hex.clamp((t - at) / 7), 3);
		}
		return out;
	}

	@Override
	public void render(SuperiorEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Camera cam = entityRenderDispatcher.camera;
		int a = e.action();
		float t = e.tickCount + partial - e.actionSeen, secs = (e.tickCount + partial) / 20, face = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), out = Mth.lerp(partial, e.outO, e.out), seen = Mth.lerp(partial, e.seenO, e.seenNow);
		BentPose p = act(e, a, t, secs, base(e, partial, secs));
		boolean air = a == HIDE || a == SWING || a == BLOSSOM || a == DODGE || a == KICK && t > KICK_GO || !e.onGround() && a != OPEN && a != KNEEL && a != UPPER;
		fig.lamps = null;
		fig.solve(p, face, 1, air);
		Vec3 at = e.getPosition(partial);
		int bright = LightTexture.pack(Math.max(LightTexture.block(light), 9), LightTexture.sky(light)), over = LivingEntityRenderer.getOverlayCoords(e, 0);
		stack.pushPose();
		boolean clear = seen > .98f;
		fig.to(buffers.getBuffer(clear ? RenderType.entityCutoutNoCull(SuperiorFigure.SKIN) : RenderType.entityTranslucent(SuperiorFigure.SKIN)), stack.last(), bright, over, seen).drawBody();
		float[] open = new float[4];
		float most = 0;
		for (int i = 0; i < 4; i++) {
			most = Math.max(most, open[i] = opening(e, a, t, i, out));
		}
		Vec3 aim = null;
		Entity victim = e.level().getEntity(e.victim());
		if (victim != null) {
			aim = victim.getPosition(partial).add(0, victim.getBbHeight() * .55, 0).subtract(at);
		}
		if (most > .002f) {
			Vector3f[] tips = new Vector3f[4];
			float reach = tips(e, a, t, face, aim, at, tips);
			fig.to(buffers.getBuffer(clear ? RenderType.entityCutoutNoCull(SuperiorFigure.ARM) : RenderType.entityTranslucent(SuperiorFigure.ARM)), stack.last(), bright, over, seen).arms(fig.body, open, tips, reach, secs, false);
		}
		if (e.loaded()) {
			MachineModel.onBack(buffers.getBuffer(Strands.TYPE), stack.last(), fig.body, .25f, secs * .6f, bright);
		}
		webs(e, a, t, at, aim, new Strands(buffers.getBuffer(Strands.TYPE), stack.last()), bright, face);
		Hex h = hex;
		h.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		lights(h, e, a, t, at, secs, face);
		h.flush(stack, buffers);
		stack.popPose();
		super.render(e, yaw, partial, stack, buffers, light);
	}

	private static Vector3f round(float face, double degrees, double r, double y) {
		Vec3 d = Vec3.directionFromRotation(0, face + (float) degrees);
		return new Vector3f((float) (d.x * r), (float) y, (float) (d.z * r));
	}

	/** Where the points of the arms go; returns how much. */
	private static float tips(SuperiorEntity e, int a, float t, float face, Vec3 aim, Vec3 at, Vector3f[] tips) {
		switch (a) {
			case SLASH -> {
				float most = 0;
				for (int k = 0; k < 3; k++) { // each blow takes one from each side, high and low by turns
					float n = t - SLASHES[k], w = Hex.smooth(-6, -2, n) * (1 - Hex.smooth(3, 6, n));
					if (w > most) {
						most = w;
						float u = Hex.smooth(-3, 2.5f, n);
						int s = k % 2 == 0 ? 1 : -1;
						tips[k % 2 == 0 ? 0 : 1] = round(face, s * Mth.lerp(u, 110, -55), 3.4, Mth.lerp(u, 2.6, .7));
						tips[k % 2 == 0 ? 3 : 2] = round(face, -s * Mth.lerp(u, 95, -40), 3, Mth.lerp(u, 1.7, 1));
					}
				}
				return most;
			}
			case SKEWER -> {
				int n = 0;
				for (int i = 0; i < 4; i++) {
					if ((e.lost() & 1 << i) != 0) {
						continue;
					}
					float hit = SKEWERS[n++], w = t - hit;
					if (w > -12 && w < (n == 4 - Integer.bitCount(e.lost()) ? 99 : 5)) {
						Vector3f g = e.anchor().subtract(at).toVector3f(), up = round(face, i % 2 == 0 ? 25 : -25, 2.4, 3.9);
						tips[i] = w < -4 ? up : up.lerp(g, Hex.clamp((w + 4) / 4));
					}
				}
				return Hex.smooth(3, 8, t);
			}
			case GRAB, HOLD -> {
				float w = a == HOLD ? 1 : Hex.smooth(GRAB_AT - 5, GRAB_AT, t) * (1 - Hex.smooth(GRAB_AT + 4, GRAB_AT + 8, t)), back = a == HOLD ? 0 : Hex.smooth(2, GRAB_AT - 6, t) * (1 - Hex.smooth(GRAB_AT - 6, GRAB_AT - 2, t));
				Vector3f to = a == HOLD && aim != null ? aim.toVector3f() : round(face, 0, 4.4, 1.1);
				for (int i = 0; i < 4; i++) {
					Vector3f side = round(face, i % 2 == 0 ? 90 : -90, .38, i < 2 ? .35 : -.35);
					tips[i] = a == HOLD || i > 1 ? new Vector3f(to).add(side) : null;
				}
				return Math.max(w, back * .15f);
			}
			case GUARD -> {
				for (int i = 0; i < 4 && !e.variant(); i++) {
					tips[i] = round(face, i % 2 == 0 ? -28 : 28, 1.35, i < 2 ? .45 : 2.1);
				}
				return e.variant() ? 0 : Hex.smooth(0, 7, t);
			}
			case BOTS -> {
				tips[0] = round(face, 70, 1.8, 3.4);
				tips[1] = round(face, -70, 1.8, 3.4);
				return Hex.smooth(0, 10, t) * (1 - Hex.smooth(16, 24, t));
			}
			case OPEN -> {
				for (int i = 0; i < 4; i++) {
					tips[i] = round(face, (i % 2 == 0 ? 1 : -1) * (i < 2 ? 60 : 120), 1.9, .08);
				}
				return .85f * Hex.smooth(3, 12, t);
			}
			case KNEEL -> {
				return 0;
			}
			default -> {
				return 0;
			}
		}
	}

	private void webs(SuperiorEntity e, int a, float t, Vec3 at, Vec3 aim, Strands s, int light, float face) {
		Vector3f anchor = e.anchor().subtract(at).toVector3f();
		switch (a) {
			case SWING -> s.thread(fig.rh, anchor, Math.min(1, t / 3), .018f, 0, light);
			case HIDE -> s.thread(fig.rh, new Vector3f(fig.rh).add(0, 5, 0), 1, .014f, 0, light);
			case KICK -> {
				if (t > 4 && t < KICK_GO + 2) {
					s.thread(fig.rh, anchor, Hex.clamp((t - 4) / 4), .02f, .02f, light);
					s.thread(fig.lh, anchor, Hex.clamp((t - 4) / 4), .02f, .02f, light);
				}
			}
			case YANK -> {
				if (aim != null && t > 7 && t < YANK_AT + 8) {
					s.thread(fig.rh, aim.toVector3f(), Hex.clamp((t - 7) / 5), .024f, t < YANK_AT ? .05f : 0, light);
				}
			}
			case UPPER -> {
				if (aim != null && t > 16 && t < 25) {
					s.thread(fig.rh, aim.toVector3f(), Hex.clamp((t - 16) / 3), .024f, .02f, light);
				}
			}
			case WHIP -> {
				if (t > 8 && t < 23) { // from the hand outwards, with the weight behind it
					Vector3f d = new Vector3f(fig.rh.x, 0, fig.rh.z).normalize(), last = fig.rh;
					float r = (float) WHIP_REACH * Hex.smooth(8, 13, t) * (1 - Hex.smooth(20, 23, t));
					for (int i = 1; i <= 10; i++) {
						float u = i / 10f, turn = u * u * .5f;
						Vector3f p = new Vector3f(d.x * Mth.cos(turn) + d.z * Mth.sin(turn), 0, d.z * Mth.cos(turn) - d.x * Mth.sin(turn)).mul(r * u + .5f * (1 - u)).add(0, Mth.lerp(u, fig.rh.y, .5f), 0);
						s.bar(last, p, .03f, .03f, Strands.WEB, light);
						last = p;
					}
					s.bar(last, new Vector3f(last).add(0, .2f, 0), .16f, .16f, Strands.WEB, light);
				}
			}
			case GUARD -> {
				if (e.variant()) {
					float k = Hex.smooth(0, 7, t) * (1 - Hex.smooth(GUARD_TIME - 4, GUARD_TIME, t));
					s.web(round(face, 0, 1.1, 1.1), round(face, 90, 1, 0), new Vector3f(0, 1, 0), 1.7f * k, .2f, .022f, light);
				}
			}
			default -> {
			}
		}
	}

	private void lights(Hex h, SuperiorEntity e, int a, float t, Vec3 at, float secs, float face) {
		if (e.mood() == BEATEN || e.mood() == DOWNED) {
			if (Hex.hash((int) (secs * 7), 3, 9) < .25f) {
				h.sparks(at.add(SuperiorFigure.v(fig.neck)).add(0, .1, 0), secs * 7 % 1 * .4f, 10, 2.5f, .4f, Hex.GOLD, (int) (secs * 7));
			}
			return;
		}
		for (int i = 0; i < 4; i++) {
			if ((e.lost() & 1 << i) != 0 && Hex.hash(i, (int) (secs * 9), 4) < .3f) { // what is left of an arm
				h.sparks(at.add(SuperiorFigure.v(fig.points[i])), secs * 9 % 1 * .3f, 8, 2.2f, .3f, Hex.GOLD, i + (int) (secs * 9));
			}
		}
		if (a == COUNTER && t > COUNTER_FROM - 2 && t < COUNTER_TO || a == DODGE && t < 7) {
			sense(h, at.add(SuperiorFigure.v(fig.face)), secs, a == DODGE ? 1 - t / 7 : Hex.smooth(COUNTER_FROM - 2, COUNTER_FROM + 2, t));
		}
		if (a == JAM && t < JAM_AT + 4) {
			Vec3 p = at.add(SuperiorFigure.v(fig.rh));
			h.glow(p, .25f + .35f * t / JAM_AT, Hex.GOLD.hot(), 1.4f, 1);
			for (int i = 0; i < 3; i++) {
				h.bolt(p, p.add(Mth.cos(i * 2.1f + secs * 5) * .8, .5 * Mth.sin(secs * 7 + i), Mth.sin(i * 2.1f + secs * 5) * .8), .012f, .2f, Hex.GOLD, .8f, i, 6);
			}
		}
		if (a == JAM && t >= JAM_AT) {
			float u = Hex.clamp((t - JAM_AT) / 7);
			h.shock(at.add(0, .3, 0), new Vec3(0, 1, 0), (float) JAM_RADIUS * Hex.out(u) + .1f, .5f, Hex.GOLD.mid(), 1 - u);
		}
		if (a == SLASH || a == SKEWER || a == GRAB && t > GRAB_AT - 5) { // a red gleam on the points
			for (int i = 0; i < 4; i++) {
				if ((e.lost() & 1 << i) == 0) {
					h.glow(at.add(SuperiorFigure.v(fig.points[i])), .2f, RED, .9f, .8f);
				}
			}
		}
		if (a == STAGE && t > 18 && t < 40) {
			for (int k = 0; k < 4; k++) {
				h.sparks(at.add(SuperiorFigure.v(fig.neck)), (t - 19 - k * 3.5f) / 20, 34, 7, .5f, Hex.SCARLET, k);
			}
		}
	}

	/** Wavy lines round his head: the spider-sense. */
	static void sense(Hex h, Vec3 head, float secs, float a) {
		if (a < .02f) {
			return;
		}
		for (int i = 0; i < 7; i++) {
			double an = i / 6.0 * 2.6 + .27;
			Vec3 x = h.camRight().scale(Math.cos(an)).add(h.camUp().scale(Math.sin(an))), y = h.camRight().scale(-Math.sin(an)).add(h.camUp().scale(Math.cos(an)));
			Vec3[] p = new Vec3[11];
			for (int k = 0; k <= 10; k++) {
				p[k] = head.add(x.scale(.42 + k * .032)).add(y.scale(Math.sin(k * 1.25 + secs * 14) * .035));
			}
			h.ribbon(p, 11, u -> .014f, new float[] { 1, .95f, .75f }, 1.6f, u -> a);
		}
	}
}
