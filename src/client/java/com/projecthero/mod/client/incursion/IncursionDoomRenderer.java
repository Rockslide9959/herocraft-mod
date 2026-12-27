package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.client.incursion.ScenePose.v;
import static com.projecthero.mod.incursion.entity.IncursionDoomEntity.*;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Doom in the Incursion: the user's skin, a moving cape, burning eyes and fists, and the sign and the picture of every move. */
public final class IncursionDoomRenderer extends HumanoidMobRenderer<IncursionDoomEntity, IncursionDoomRenderer.Model> {
	private static final float SIZE = 1.2f;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private final Hex hex = new Hex();

	public IncursionDoomRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.6f);
		addLayer(new CapeLayer<>(this, GateScene.DOOM_CAPE));
	}

	@Override
	public ResourceLocation getTextureLocation(IncursionDoomEntity e) {
		return GateScene.DOOM;
	}

	@Override
	protected void scale(IncursionDoomEntity e, PoseStack stack, float partial) {
		stack.scale(SIZE * .9375f, SIZE * .9375f, SIZE * .9375f);
	}

	/** His cracks and threads reach farther than he does. */
	@Override
	public boolean shouldRender(IncursionDoomEntity e, Frustum f, double x, double y, double z) {
		return e.distanceToSqr(x, y, z) < 128 * 128;
	}

	/** How long the present move has run, in ticks. */
	static float since(IncursionDoomEntity e, float partial) {
		if (e.actionKeySeen != e.actionKey()) {
			e.actionKeySeen = e.actionKey();
			e.actionSeen = e.tickCount;
			if (e.action() == PULSE) {
				e.pulseSeen = e.tickCount;
			}
			e.actionBefore = e.actionNow;
			e.actionNow = e.action();
			e.leftBefore = e.leftNow;
			e.leftNow = e.variant();
		}
		return e.tickCount - e.actionSeen + partial;
	}

	// ================================================================ how he stands

	private static final ScenePose IDLE_POSE = ScenePose.REST.arms(v(.34, -1, .2), v(-.34, -1, .16)).legs(v(.1, -1, .05), v(-.1, -1, -.05)).body(0, -.02, 0).head(-.05, 0, 0),
			BACK_R = ScenePose.REST.arms(v(.55, -.15, -.75), v(-.25, -.35, .85)).legs(v(.14, -1, -.35), v(-.12, -1, .35)).body(-.55, .05, 0).head(0, -.5, 0),
			HIT_R = ScenePose.REST.arms(v(-.1, -.02, 1), v(-.5, -.7, -.35)).legs(v(.14, -1, .45), v(-.12, -1, -.5)).body(.55, .2, 0).head(0, .45, 0),
			BACK_L = ScenePose.REST.arms(v(.25, -.35, .85), v(-.55, -.15, -.75)).legs(v(.12, -1, .35), v(-.14, -1, -.35)).body(.55, .05, 0).head(0, .5, 0),
			HIT_L = ScenePose.REST.arms(v(.5, -.7, -.35), v(.1, -.02, 1)).legs(v(.12, -1, -.5), v(-.14, -1, .45)).body(-.55, .2, 0).head(0, -.45, 0),
			CATCHING = ScenePose.REST.arms(v(.12, .25, 1), v(-.4, -1, -.1)).legs(v(.12, -1, .15), v(-.12, -1, -.15)).body(.15, -.03, 0).head(-.02, -.1, 0),
			REACH = ScenePose.REST.arms(v(.5, -.3, -.6), v(-.35, -.9, .3)).legs(v(.14, -1, -.3), v(-.12, -1, .35)).body(-.4, .1, 0).head(0, -.35, 0),
			LUNGE = ScenePose.REST.arms(v(.05, .12, 1), v(-.5, -.75, -.3)).legs(v(.14, -.9, .6), v(-.12, -1, -.55)).body(.25, .2, 0).head(-.1, .2, 0),
			CHOKE = ScenePose.REST.arms(v(.05, .32, 1), v(-.4, -1, .1)).legs(v(.14, -1, .15), v(-.12, -1, -.2)).body(.12, -.06, 0).head(.1, 0, 0),
			RAISED = ScenePose.REST.arms(v(.35, 1, .15), v(-.5, -.7, .4)).legs(v(.14, -1, .25), v(-.12, -1, -.3)).body(-.1, -.12, 0).head(.1, 0, 0),
			GROUND = ScenePose.REST.arms(v(.08, -1, .55), v(-.6, -.6, -.4)).legs(v(.16, -.15, -1), v(-.14, -.6, .85)).body(.15, .75, 0).head(-.6, 0, 0),
			CASTING = ScenePose.REST.arms(v(.75, .7, .4), v(-.75, .7, .4)).legs(v(.12, -1, .1), v(-.12, -1, -.1)).body(0, -.08, 0).head(.1, 0, 0),
			SENT = ScenePose.REST.arms(v(.4, .15, 1), v(-.4, .15, 1)).legs(v(.12, -1, .2), v(-.12, -1, -.2)).body(0, .12, 0).head(-.05, 0, 0),
			DRAW = ScenePose.REST.arms(v(.2, .1, 1), v(-.3, -.8, .4)).legs(v(.14, -1, .3), v(-.12, -1, -.35)).body(.2, .05, 0).head(-.05, -.1, 0), DRAWN = DRAW.arms(v(.5, -.4, .1), v(-.3, -.8, .4)).body(-.35, -.05, 0),
			SLUMP = ScenePose.REST.arms(v(.2, -1, .4), v(-.2, -1, .45)).legs(v(.16, -1, -.2), v(-.14, -1, .25)).body(0, .42, .03).head(-.45, 0, 0),
			SWEEP = ScenePose.REST.arms(v(.9, .2, .5), v(-.4, -.9, .1)).legs(v(.14, -1, .2), v(-.12, -1, -.25)).body(-.45, 0, 0).head(0, -.35, 0),
			SPREAD = ScenePose.REST.arms(v(.9, .25, .2), v(-.9, .25, .2)).legs(v(.16, -1, .05), v(-.16, -1, -.05)).body(0, -.15, 0).head(.25, 0, 0);

	private static ScenePose resting(IncursionDoomEntity e, float age) {
		return switch (e.actionBefore) {
			case FISTS -> e.leftBefore ? HIT_L : HIT_R;
			case PULSE -> GROUND;
			case CATCH, THROW -> CATCHING;
			default -> SLUMP;
		};
	}

	static ScenePose poseOf(IncursionDoomEntity e, float partial) {
		float t = since(e, partial), age = e.tickCount + partial;
		boolean left = e.variant();
		return switch (e.action()) {
			case FISTS -> {
				ScenePose b1 = left ? BACK_L : BACK_R, h1 = left ? HIT_L : HIT_R, b2 = left ? BACK_R : BACK_L, h2 = left ? HIT_R : HIT_L;
				yield GateScene.steps(t, "sosisosos", new float[] { 0, BLOW_1 - 5, BLOW_1 - 3, BLOW_1 + 1, BLOW_2 - 5, BLOW_2 - 3, BLOW_2 + 1, BLOW_3 - 9, BLOW_3 - 3, BLOW_3 + 1 },
						new ScenePose[] { IDLE_POSE, b1, b1, h1, b2, b2, h2, b1, b1.body(b1.twist() * 1.5, -.1, 0), h1.body(h1.twist() * 1.3, .4, 0) });
			}
			case CATCH -> ScenePose.mix(IDLE_POSE, CATCHING, inOut(t, 0, CATCH_FROM, CATCH_TO, CATCH_END));
			case THROW -> ScenePose.mix(ScenePose.mix(left ? CHOKE : CATCHING, SWEEP, out(clamp(t / 4))), IDLE_POSE, smooth(7, THROW_TIME, t));
			case GRAB -> GateScene.steps(t, "soss", new float[] { 0, GRAB_AT - 5, GRAB_AT - 1, GRAB_AT + 4, GRAB_AT + 6 }, new ScenePose[] { IDLE_POSE, REACH, LUNGE, LUNGE, SLUMP });
			case HOLD -> ScenePose.mix(LUNGE, CHOKE, out(clamp(t / 6))).body(.12 + .03 * Mth.sin(age * .9f), -.06, 0);
			case PULSE -> GateScene.steps(t, "sis", new float[] { 0, PULSE_AT - 5, PULSE_AT - 1, PULSE_END }, new ScenePose[] { IDLE_POSE, RAISED, GROUND, GROUND });
			case CLOUD, ROT, AWAY, SOULS -> GateScene.steps(t, "sosss", new float[] { 0, CAST_AT - 4, CAST_AT, CAST_END - 6, CAST_END }, new ScenePose[] { IDLE_POSE, CASTING, SENT, SENT, SLUMP });
			case PULL -> GateScene.steps(t, "sso", new float[] { 0, 10, PULL_AT, PULL_AT + 6 }, new ScenePose[] { IDLE_POSE, DRAW, DRAW, DRAWN });
			case OPEN -> {
				ScenePose from = resting(e, age), low = e.actionBefore == PULSE ? GROUND : SLUMP;
				ScenePose p = ScenePose.mix(from, low, smooth(0, 6, t));
				yield p.body(p.twist(), p.bend() + .05f * Mth.sin(age * .35f), p.side());
			}
			case STAGE -> ScenePose.mix(ScenePose.mix(SLUMP, SPREAD, out(clamp((t - 14) / 8))), IDLE_POSE, smooth(STAGE_TIME - 10, STAGE_TIME, t));
			default -> IDLE_POSE.body(0, -.02 + Mth.sin(age * .075f) * .012, 0);
		};
	}

	/** His hand in the world; {@code side} 1 = right. */
	private static Vec3 hand(IncursionDoomEntity e, ScenePose p, int side, float partial) {
		float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD - p.twist();
		Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), r = new Vec3(-f.z, 0, f.x);
		float[] d = side > 0 ? p.ra() : p.la();
		double l = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), cs = Math.cos(p.bend()), sn = Math.sin(p.bend());
		double up = d[1] / l * .72, go = d[2] / l * .72, sy = .62; // the shoulder above the hip
		double y = (sy + up) * cs - go * sn, z = (sy + up) * sn + go * cs, x = side * .36 + d[0] / l * .72, kneel = Math.min(1, Math.max(-p.rl()[1], -p.ll()[1]));
		return e.getPosition(partial).add(r.scale(x)).add(f.scale(z)).add(0, .8 * kneel + y, 0);
	}

	// ================================================================ his magic

	@Override
	public void render(IncursionDoomEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		super.render(e, yaw, partial, stack, buffers, light);
		Camera cam = entityRenderDispatcher.camera;
		float t = since(e, partial), secs = (e.tickCount + partial) / 20f;
		Vec3 at = e.getPosition(partial);
		Hex h = hex;
		h.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		ScenePose p = poseOf(e, partial);
		Vec3 right = hand(e, p, 1, partial), left = hand(e, p, -1, partial);
		float r = .22f, l = .22f, big = .12f;
		int a = e.action();
		boolean lf = e.variant();
		switch (a) {
			case FISTS -> { // the fist that comes next burns
				boolean first = t < BLOW_1 + 2, second = !first && t < BLOW_2 + 2;
				float k = first ? smooth(0, 6, t) : second ? smooth(BLOW_1 + 3, BLOW_1 + 8, t) : smooth(BLOW_2 + 3, BLOW_2 + 9, t);
				boolean isLeft = second != lf;
				big = .13f + (second || first ? .1f : .18f) * k;
				if (isLeft) {
					l = Math.max(.25f, k);
				} else {
					r = Math.max(.25f, k);
				}
				h.glow(isLeft ? left : right, (first || second ? .7f : 1.1f) * k, Hex.GREEN.mid(), .9f, k);
			}
			case CATCH -> {
				float k = inOut(t, 2, CATCH_FROM, CATCH_TO, CATCH_END);
				r = k;
				Vec3 f = Vec3.directionFromRotation(0, e.yBodyRot), c = right.add(f.scale(.25));
				h.shock(c, f, .45f + .05f * Mth.sin(secs * 9), .07f, Hex.GREEN.hot(), k * .9f);
				h.shock(c, f, .7f + .05f * Mth.sin(secs * 7 + 1), .04f, Hex.GREEN.mid(), k * .7f);
				h.glow(c, .9f, Hex.GREEN.mid(), .5f, k);
			}
			case THROW -> r = 1 - smooth(4, THROW_TIME, t);
			case GRAB -> {
				r = smooth(0, 8, t);
				big = .2f;
			}
			case HOLD -> {
				r = 1;
				if (e.level().getEntity(e.victim()) instanceof LivingEntity v) {
					h.binding(v.getPosition(partial), v.getBbHeight(), .45f, 1, 4, .8f, Hex.GREEN);
				}
			}
			case PULSE -> {
				r = 1;
				big = .15f + .15f * smooth(0, PULSE_AT - 4, t);
			}
			case CLOUD, ROT, AWAY, SOULS -> {
				r = l = inOut(t, 0, CAST_AT - 2, CAST_END - 6, CAST_END);
				big = .24f;
				h.drawIn(at.add(0, 2.6, 0), 1.8f, Math.round(40 * inOut(t, 0, 8, CAST_AT, CAST_AT + 4)), 1, Hex.GREEN);
			}
			case PULL -> {
				r = 1;
				if (e.level().getEntity(e.victim()) instanceof LivingEntity v) {
					Vec3 to = v.getPosition(partial).add(0, v.getBbHeight() * .55, 0);
					float g = t < PULL_AT ? .25f * smooth(4, PULL_AT - 4, t) : Math.min(1, .25f + (t - PULL_AT) / 3);
					for (int i = 0; i < 6; i++) {
						h.tendril(right, to.add((Hex.hash(i, 1, 4) - .5) * .5, (Hex.hash(i, 2, 4) - .5) * .8, (Hex.hash(i, 3, 4) - .5) * .5), new Hex.T().grow(g).seed(i).wob(.12f).width(.025f), Hex.GREEN);
					}
					h.binding(v.getPosition(partial), v.getBbHeight(), .5f, smooth(PULL_AT, PULL_AT + 4, t), 3, .9f, Hex.GREEN);
				}
			}
			case OPEN -> r = l = .05f;
			case STAGE -> {
				float k = smooth(16, 24, t) * (1 - smooth(STAGE_TIME - 8, STAGE_TIME, t));
				r = l = Math.max(.2f, k);
				big = .13f + .2f * k;
				h.flame(at.add(0, .1, 0), 1.1f, k, 2.4f, 70, 10, 50, 9, Hex.GREEN);
				float u = t - 22;
				h.shock(at.add(0, .15, 0), UP, .05f + 11 * out(clamp(u / 16)), .8f, Hex.GREEN.mid(), u > 0 ? 1 - clamp(u / 16) : 0);
				h.flakeBurst(at.add(0, 1, 0), u / 20, 160, 7, 2, new Vec3(.4, .8, .4), new Vec3(0, 1, 0), .07f, Hex.GREEN);
			}
			default -> {
				if (e.stage() > 1) {
					r = l = .45f;
				}
			}
		}
		h.flame(right, big, r, .45f, 34, 4, 14, 1, Hex.GREEN);
		h.flame(left, a == FISTS && l > .3f || a >= CLOUD && a <= SOULS || a == STAGE ? big : .12f, l, .4f, 28, 3, 10, 2, Hex.GREEN);
		cracks(h, e, at, partial);
		eyes(h, e, p, at, partial, a == OPEN ? .35f : 1);
		h.flush(stack, buffers);
	}

	private static void eyes(Hex h, IncursionDoomEntity e, ScenePose p, Vec3 at, float partial, float k) {
		float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), r = new Vec3(-f.z, 0, f.x);
		if (Math.abs(p.bend()) > .3f) {
			return; // his face is down
		}
		double low = .8 * Math.min(1, Math.max(-p.rl()[1], -p.ll()[1])) - .8;
		for (int s = -1; s <= 1; s += 2) {
			Vec3 q = at.add(0, 2.0 + low - p.bend() * .1, 0).add(f.scale(.34 + p.bend() * .95)).add(r.scale(s * .105));
			h.glow(q, .1f, Hex.GREEN.hot(), 1, .8f * k);
			h.glow(q, .26f, Hex.GREEN.mid(), .4f, .5f * k);
		}
	}

	/** The cracks of his Ground Pulse, over the ground as it is. */
	private static void cracks(Hex h, IncursionDoomEntity e, Vec3 at, float partial) {
		float t = e.tickCount - e.pulseSeen + partial;
		if (t > PULSE_END + 50 || t < 2) {
			return;
		}
		float sign = .7f * smooth(2, 8, t) * (1 - smooth(PULSE_AT - 1, PULSE_AT + 1, t)), front = (float) IncursionDoomEntity.cracks(t), fade = 1 - smooth(PULSE_END + 22, PULSE_END + 48, t);
		for (int i = 0; i < CRACKS; i++) {
			double a = e.angle() + i * Math.PI * 2 / CRACKS;
			Vec3 before = null;
			for (int q = 0; q <= CRACK_REACH; q += 2) {
				double d = Math.max(.6, q), s = (Hex.hash(i, q, 61) - .5) * .5;
				Vec3 g = at.add(Math.cos(a) * d - Math.sin(a) * s, 0, Math.sin(a) * d + Math.cos(a) * s);
				g = new Vec3(g.x, ground(e, g), g.z);
				if (before != null) {
					Vec3 b = before;
					if (sign > .01f) { // where they will run
						h.ribbon(new Vec3[] { b, g }, 2, u -> .07f, Hex.GREEN.mid(), .7f, u -> sign);
					}
					float k = clamp((front - (q - 2)) / 2f);
					if (t > PULSE_AT && k > 0) {
						Vec3 to = b.lerp(g, k);
						h.vein(b, to, 1, i * 31 + q, .05f * fade, .12f, UP, Hex.GREEN);
						h.ribbon(new Vec3[] { b, to }, 2, u -> .22f, Hex.GREEN.mid(), .5f, u -> fade * .7f);
						if (k < 1) {
							h.flame(to, .3f, 1, 1.1f, 16, 3, 8, i, Hex.GREEN);
						}
					}
				}
				before = g;
			}
		}
	}

	private static double ground(Entity e, Vec3 p) {
		BlockPos.MutableBlockPos q = BlockPos.containing(p.x, p.y + 1.5, p.z).mutable();
		for (int i = 0; i < 5; i++, q.move(0, -1, 0)) {
			var shape = e.level().getBlockState(q).getCollisionShape(e.level(), q);
			if (!shape.isEmpty()) {
				return q.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) + .04;
			}
		}
		return p.y + .04;
	}

	public static final class Model extends PlayerModel<IncursionDoomEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(IncursionDoomEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			float hy = head.yRot, hx = head.xRot;
			ScenePose p = poseOf(e, age - (int) age);
			if (e.action() == IDLE) {
				float k = Math.min(1, amount * 1.3f), s = Mth.sin(swing * .55f) * k * .62f, q = Mth.sin(swing * .55f) * k * .35f;
				p = p.legs(v(.07, -Mth.cos(s), Mth.sin(s)), v(-.07, -Mth.cos(s), -Mth.sin(s))).arms(v(.3, -Mth.cos(q), .12 - Mth.sin(q)), v(-.3, -Mth.cos(q), .12 + Mth.sin(q))).body(-Mth.sin(swing * .55f) * k * .07, p.bend() + .05f * k, 0);
			}
			p.apply(this, false);
			if (e.action() == IDLE) {
				head.yRot += hy;
				head.xRot += hx;
				hat.copyFrom(head);
			}
		}
	}

	/** A cloth cape for anybody who has a player's shape. */
	public static final class CapeLayer<T extends LivingEntity, M extends PlayerModel<T>> extends RenderLayer<T, M> {
		private final Map<Entity, CapeCloth> cloths = new WeakHashMap<>();
		private final ResourceLocation texture;

		public CapeLayer(RenderLayerParent<T, M> parent, ResourceLocation texture) {
			super(parent);
			this.texture = texture;
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, T e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			if (!e.isInvisible()) {
				CapeCloth c = cloths.computeIfAbsent(e, x -> new CapeCloth());
				c.look.reset().billow = .15f;
				c.render(e, getParentModel(), stack, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, partial, CapeFabrics.DOCTOR_DOOM);
			}
		}
	}
}
