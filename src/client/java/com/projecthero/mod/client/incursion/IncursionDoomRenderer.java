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
	private static final float SIZE = 1.2f, GOD_SIZE = 1.45f;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final ResourceLocation UNMASKED = com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/doom_unmasked.png"), CRACKED = com.projecthero.mod.ProjectHeroMod.id("textures/entity/incursion/doom_unmasked_glow.png");
	private final Hex hex = new Hex();
	/** Him on his throne. */
	private SceneFigure seated;
	private int seatedId = -1, seatedTick;

	public IncursionDoomRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.6f);
		addLayer(new CapeLayer<>(this, e -> e.godhood() > 0 ? BattleworldFx.GOD_CAPE : GateScene.DOOM_CAPE));
		addLayer(new net.minecraft.client.renderer.entity.layers.EyesLayer<IncursionDoomEntity, Model>(this) {
			@Override
			public RenderType renderType() {
				return RenderType.eyes(CRACKED);
			}

			@Override
			public void render(PoseStack stack, MultiBufferSource buffers, int light, IncursionDoomEntity e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
				if (e.stage() == 4 && e.godhood() == 0) {
					super.render(stack, buffers, light, e, swing, amount, partial, age, headYaw, headPitch);
				}
			}
		});
	}

	@Override
	public ResourceLocation getTextureLocation(IncursionDoomEntity e) {
		return e.godhood() > 0 ? BattleworldFx.GOD_SKIN : e.stage() == 4 ? UNMASKED : GateScene.DOOM;
	}

	@Override
	protected void scale(IncursionDoomEntity e, PoseStack stack, float partial) {
		float s = SIZE * .9375f * (e.godhood() > 0 ? GOD_SIZE : 1);
		stack.scale(s, s, s);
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

	private static final ScenePose THRUST_R = ScenePose.REST.arms(v(.08, .1, 1), v(-.45, -.5, .5)).legs(v(.14, -1, .3), v(-.12, -1, -.35)).body(.3, .05, 0).head(0, .25, 0), THRUST_L = ScenePose.REST.arms(v(.45, -.5, .5), v(-.08, .1, 1)).legs(v(.12, -1, -.35), v(-.14, -1, .3)).body(-.3, .05, 0).head(0, -.25, 0),
			SPRING = ScenePose.REST.arms(v(.5, -.7, -.6), v(-.5, -.7, -.6)).legs(v(.2, -.8, .6), v(-.2, -.8, -.1)).body(0, .55, 0).head(.35, 0, 0),
			ALOFT = ScenePose.REST.arms(v(.25, 1, .1), v(-.25, 1, .1)).legs(v(.2, -.7, -.6), v(-.2, -.8, -.4)).body(0, -.2, 0).head(-.4, 0, 0),
			SLAM = ScenePose.REST.arms(v(.2, -.9, .7), v(-.2, -.9, .7)).legs(v(.3, -.5, .8), v(-.3, -.6, -.7)).body(0, .8, 0).head(-.3, 0, 0),
			BOTH = ScenePose.REST.arms(v(-.12, .02, 1), v(.12, .02, 1)).legs(v(.14, -1, .3), v(-.12, -1, -.35)).body(0, .08, 0).head(-.02, 0, 0), GATHER = BOTH.arms(v(.55, -.5, .1), v(-.55, -.5, .1)).body(0, -.08, 0),
			WARD = ScenePose.REST.arms(v(-.25, .15, 1), v(-.4, -.9, .1)).legs(v(.14, -1, .3), v(-.12, -1, -.3)).body(-.15, .08, 0).head(0, .1, 0),
			CLENCH = ScenePose.REST.arms(v(.3, .75, .8), v(-.4, -.9, .1)).legs(v(.14, -1, .1), v(-.12, -1, -.2)).body(-.05, -.05, 0).head(.02, 0, 0), CRUSH = CLENCH.arms(v(.1, .1, 1), v(-.4, -.9, .1)).body(.1, .12, 0),
			CALLS = ScenePose.REST.arms(v(.12, 1, .15), v(-.45, -.9, .2)).legs(v(.14, -1, .1), v(-.14, -1, -.1)).body(0, -.12, 0).head(.35, 0, 0);

	private static final ScenePose REWRITES = ScenePose.REST.arms(v(.95, .1, .45), v(-.95, .1, .45)).legs(v(.12, -1, .1), v(-.12, -1, -.1)).body(0, .12, 0).head(-.25, 0, 0),
			STOMPS = ScenePose.REST.arms(v(.5, -.8, .7), v(-.5, -.8, .7)).legs(v(.18, -1, .1), v(-.18, -1, -.1)).body(0, .2, 0).head(-.2, 0, 0),
			HOLDS_SUN = ScenePose.REST.arms(v(.45, 1, .1), v(-.45, 1, .1)).legs(v(.14, -1, .1), v(-.14, -1, -.2)).body(0, -.2, 0).head(.5, 0, 0);

	private static ScenePose resting(IncursionDoomEntity e, float age) {
		return switch (e.actionBefore) {
			case FISTS -> e.leftBefore ? HIT_L : HIT_R;
			case PULSE -> GROUND;
			case CATCH, THROW -> CATCHING;
			case SMASH -> SLAM;
			case BEAM -> BOTH;
			case SHIELD -> WARD;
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
			case HEXES -> {
				int i = Mth.floor((t - HEX_FIRST) / HEX_EVERY);
				float u = clamp((t - HEX_FIRST - i * HEX_EVERY) / HEX_EVERY);
				yield t < HEX_FIRST ? ScenePose.mix(IDLE_POSE, GATHER, out(clamp(t / 12))) : i >= 5 ? ScenePose.mix(THRUST_R, SLUMP, smooth(HEX_FIRST + 5 * HEX_EVERY, HEXES_END, t))
						: ScenePose.mix(i == 0 ? GATHER : i % 2 == 0 ? THRUST_L : THRUST_R, i % 2 == 0 ? THRUST_R : THRUST_L, out(clamp(u * 2)));
			}
			case SMASH -> GateScene.steps(t, "sosos", new float[] { 0, LEAP_AT - 5, LEAP_AT, LEAP_AT + 6, LAND_AT - 4, LAND_AT }, new ScenePose[] { IDLE_POSE, SPRING, SPRING, ALOFT, ALOFT, SLAM });
			case BEAM -> t < BEAM_AT ? GateScene.steps(t, "sso", new float[] { 0, 10, BEAM_AT - 6, BEAM_AT }, new ScenePose[] { IDLE_POSE, GATHER, GATHER, BOTH }) : BOTH.body(.03 * Mth.sin(age * 1.9f), .08 + .02 * Mth.sin(age * 2.7f), 0);
			case SHIELD -> ScenePose.mix(IDLE_POSE, WARD, out(clamp(t / SHIELD_AT)));
			case CELLAR -> GateScene.steps(t, "sso", new float[] { 0, 12, CELLAR_AT - 4, CELLAR_AT }, new ScenePose[] { IDLE_POSE, CLENCH, CLENCH, CRUSH });
			case SENTINEL -> GateScene.steps(t, "sss", new float[] { 0, 10, CALL_AT + 8, CALL_END }, new ScenePose[] { IDLE_POSE, CALLS, CALLS, IDLE_POSE });
			case OPEN -> {
				ScenePose from = resting(e, age), low = e.actionBefore == PULSE ? GROUND : SLUMP;
				ScenePose p = ScenePose.mix(from, low, smooth(0, 6, t));
				yield p.body(p.twist(), p.bend() + .05f * Mth.sin(age * .35f), p.side());
			}
			case REWRITE -> GateScene.steps(t, "ssos", new float[] { 0, 14, REWRITE_AT - 6, REWRITE_AT, REWRITE_END }, new ScenePose[] { IDLE_POSE, HOLDS_SUN, HOLDS_SUN, REWRITES, IDLE_POSE });
			case ERASE -> GateScene.steps(t, "ssos", new float[] { 0, 10, ERASE_AT - 4, ERASE_AT, ERASE_END }, new ScenePose[] { IDLE_POSE, CLENCH, CLENCH, CRUSH, IDLE_POSE });
			case KNEEL -> {
				float u = (t - BEAT_1 + BEATS) / BEATS, f = u - Mth.floor(u); // his hands fall on every beat
				yield t > BEAT_1 + 2 * BEATS + 4 ? ScenePose.mix(STOMPS, IDLE_POSE, smooth(BEAT_1 + 2 * BEATS + 4, KNEEL_END, t)) : ScenePose.mix(ScenePose.mix(STOMPS, RAISED.arms(v(.35, 1, .15), v(-.35, 1, .15)), smooth(.2f, .75f, f)), STOMPS, smooth(.88f, 1, f));
			}
			case SUN -> GateScene.steps(t, "ssos", new float[] { 0, 14, SUN_AT - 6, SUN_AT, SUN_END }, new ScenePose[] { IDLE_POSE, HOLDS_SUN, HOLDS_SUN, STOMPS, IDLE_POSE });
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
		double g = e.godhood() > 0 ? GOD_SIZE : 1, y = ((sy + up) * cs - go * sn) * g + (g - 1) * .8, z = (sy + up) * sn + go * cs, x = side * .36 + d[0] / l * .72, kneel = Math.min(1, Math.max(-p.rl()[1], -p.ll()[1]));
		return e.getPosition(partial).add(r.scale(x * g)).add(f.scale(z * g)).add(0, .8 * kneel + y, 0);
	}

	/** Never a black shape: in his dark hall he would be only eyes and hands. */
	@Override
	protected int getBlockLightLevel(IncursionDoomEntity e, net.minecraft.core.BlockPos pos) {
		return Math.max(11, super.getBlockLightLevel(e, pos));
	}

	// ================================================================ his magic

	@Override
	public void render(IncursionDoomEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Camera cam = entityRenderDispatcher.camera;
		if (e.action() == SIT) {
			sits(e, partial, stack, buffers, cam);
			return;
		}
		super.render(e, yaw, partial, stack, buffers, light);
		float t = since(e, partial), secs = (e.tickCount + partial) / 20f;
		Vec3 at = e.getPosition(partial);
		Hex h = hex;
		h.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		ScenePose p = poseOf(e, partial);
		Vec3 right = hand(e, p, 1, partial), left = hand(e, p, -1, partial);
		float r = .22f, l = .22f, big = .12f;
		int a = e.action();
		boolean lf = e.variant();
		Hex.Ink ink = a == HEXES ? Hex.SCARLET : a == SMASH ? Hex.VIOLET : a == BEAM ? Hex.GOLD : a == SHIELD ? Hex.BLUE : Hex.GREEN;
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
			case HEXES -> {
				r = l = smooth(0, 10, t) * (1 - smooth(HEXES_END - 8, HEXES_END, t));
				big = .24f;
			}
			case SMASH -> {
				r = l = smooth(0, 8, t);
				big = .34f;
				float u = t - LAND_AT;
				if (u > 0) {
					h.shock(at.add(0, .15, 0), UP, .05f + (float) SMASH_RADIUS * 1.3f * out(clamp(u / 8)), .7f, Hex.VIOLET.mid(), 1 - clamp(u / 9));
					h.dust(at, u / 20, 5, 40, 1.4f, .4f, new float[] { .3f, .28f, .34f });
				}
			}
			case BEAM -> {
				r = l = 1;
				big = .2f;
				beam(h, e, t, partial);
			}
			case SHIELD -> {
				float k = smooth(2, SHIELD_AT, t) * (1 - smooth(SHIELD_END - 2, SHIELD_END + 2, t));
				r = k;
				Vec3 f = Vec3.directionFromRotation(0, Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)), side = new Vec3(-f.z, 0, f.x), c = at.add(0, 1.25, 0).add(f.scale(1.15));
				float q = 1.35f * k, beat = .75f + .25f * Mth.sin(secs * 7);
				h.shock(c, f, q, .09f, Hex.BLUE.hot(), k);
				h.shock(c, f, q * .66f, .05f, Hex.BLUE.mid(), k * beat);
				for (int i = 0; i < 6; i++) { // a wheel of signs, as the sorcerers draw them
					double an = i * Math.PI / 3 + secs * .8, b = an + Math.PI * 2 / 3;
					Vec3 u = c.add(side.scale(Math.cos(an) * q)).add(0, Math.sin(an) * q, 0), w = c.add(side.scale(Math.cos(b) * q)).add(0, Math.sin(b) * q, 0);
					h.ribbon(new Vec3[] { u, w }, 2, z -> .035f, Hex.BLUE.mid(), 1, z -> k);
				}
				h.paint(c.add(side.scale(q)), c.add(0, q, 0), c.add(side.scale(-q)), c.add(0, -q, 0), new float[] { .05f, .16f, .5f }, .35f * k, .35f * k, .35f * k, .35f * k);
			}
			case CELLAR -> {
				r = smooth(0, 10, t);
				big = .26f;
				h.drawIn(right, 1.4f, Math.round(30 * inOut(t, 0, 8, CELLAR_AT, CELLAR_AT + 4)), 1, Hex.GREEN);
			}
			case SENTINEL -> {
				r = inOut(t, 0, 8, CALL_END - 8, CALL_END);
				big = .2f;
			}
			case REWRITE, ERASE -> {
				r = l = smooth(0, 10, t);
				big = .26f;
				h.drawIn(at.add(0, 3, 0), 2.4f, Math.round(40 * inOut(t, 0, 8, REWRITE_AT - 8, REWRITE_AT)), 1, Hex.GOLD);
				float u = t - (a == REWRITE ? REWRITE_AT : ERASE_AT);
				if (u > 0) {
					h.shock(at.add(0, .15, 0), UP, .05f + 26 * out(clamp(u / 14)), 1, Hex.GOLD.mid(), 1 - clamp(u / 14));
				}
			}
			case KNEEL -> {
				r = l = 1;
				big = .24f;
				float u = t - BEAT_1 + BEATS, f = u % BEATS / BEATS; // a ring closes on him: jump when it is there
				if (u > 0 && u < 3 * BEATS) {
					h.shock(at.add(0, .2, 0), UP, .6f + 26 * (1 - f), .35f, Hex.GOLD.hot(), .3f + .7f * f);
				}
				float w = t - BEAT_1 - BEATS * Mth.floor((t - BEAT_1) / BEATS);
				if (t > BEAT_1 && t < BEAT_1 + 2 * BEATS + 12) {
					h.shock(at.add(0, .15, 0), UP, .05f + 30 * out(clamp(w / 11)), 1.1f, Hex.GOLD.mid(), 1 - clamp(w / 11));
				}
			}
			case SUN -> {
				r = l = 1;
				big = .24f;
				Vec3 s = com.projecthero.mod.incursion.battleworld.GodThrone.sun();
				float k = smooth(4, SUN_AT - 10, t), u = t - SUN_AT, q = .4f + 3.4f * k * (.96f + .04f * Mth.sin(secs * 13));
				if (u < 0) {
					h.glow(s, q * 5, Hex.GOLD.mid(), .5f, k);
					h.glow(s, q * 2.6f, Hex.GOLD.hot(), 1, 1);
					h.glow(s, q * 1.5f, new float[] { 1.5f, 1.45f, 1.2f }, 1.5f, 1);
					h.drawIn(s, 7, Math.round(60 * k), 1, Hex.GOLD);
					for (int i = 0; i < 3; i++) {
						double z = secs * (.7 + i * .3) + i * 2;
						h.shock(s, new Vec3(Math.cos(z), .8, Math.sin(z)).normalize(), q * (1.5f + .25f * i), .12f, Hex.GOLD.hot(), .8f * k);
					}
					h.bolt(right, s, .05f, .5f, Hex.GOLD, k, 1, 9);
					h.bolt(left, s, .05f, .5f, Hex.GOLD, k, 2, 9);
				} else {
					h.glow(s, 30 * (1 - .5f * clamp(u / 14)), Hex.GOLD.hot(), 1.4f, 1 - clamp(u / 14));
					h.shock(s, UP, .05f + 44 * out(clamp(u / 14)), 3, Hex.GOLD.hot(), 1 - clamp(u / 14));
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
					r = l = e.stage() == 4 ? .8f : .45f;
				}
			}
		}
		if (e.godhood() > 0) {
			ink = Hex.GOLD;
			r = Math.max(r, .6f);
			l = Math.max(l, .6f);
			h.glow(at.add(0, 1.9, 0).subtract(Vec3.directionFromRotation(0, e.yBodyRot).scale(.9)), 3.2f, Hex.GOLD.mid(), e.godhood() == 2 ? .12f : .4f, 1);
			if (e.godhood() == 2) { // the light has left him: now he can be hurt
				h.shards(at, secs);
			}
		}
		h.flame(right, big, r, .45f, 34, 4, 14, 1, ink);
		h.flame(left, a == FISTS && l > .3f || a >= CLOUD && a <= SOULS || a == STAGE || a == HEXES || a == SMASH || a == BEAM ? big : .12f, l, .4f, 28, 3, 10, 2, ink);
		cracks(h, e, at, partial);
		eyes(h, e, p, at, partial, a == OPEN ? .35f : 1);
		h.flush(stack, buffers);
	}

	private void sits(IncursionDoomEntity e, float partial, PoseStack stack, MultiBufferSource buffers, Camera cam) {
		Vec3 at = e.getPosition(partial), throne = at.add(0, 0, -.44);
		if (seated == null || seatedId != e.getId()) {
			seated = new SceneFigure((net.minecraft.client.multiplayer.ClientLevel) e.level(), GateScene.DOOM, GateScene.DOOM_CAPE, false, SIZE, at);
			seatedId = e.getId();
		}
		if (seatedTick != e.tickCount) {
			seatedTick = e.tickCount;
			seated.tick(at, 0);
		}
		float t = (e.tickCount + partial) / 20;
		Vec3 feet = ThronePose.place(seated, throne, 0);
		stack.pushPose();
		stack.translate(-at.x, -at.y, -at.z);
		seated.render(stack, buffers, Vec3.ZERO, feet, 0, ThronePose.pose(0, .02f * Mth.sin(t * .7f), .06f * Mth.sin(t * .31f), 0, .012f * Mth.sin(t * 1.5f)), .1f, .05f, 8, partial);
		stack.popPose();
		hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t);
		seated.eyes(hex, .6f, Hex.GREEN);
		hex.flush(stack, buffers);
	}

	private static void eyes(Hex h, IncursionDoomEntity e, ScenePose p, Vec3 at, float partial, float k) {
		float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), r = new Vec3(-f.z, 0, f.x);
		if (Math.abs(p.bend()) > .3f) {
			return; // his face is down
		}
		double low = .8 * Math.min(1, Math.max(-p.rl()[1], -p.ll()[1])) - .8;
		double big = e.godhood() > 0 ? GOD_SIZE : 1;
		for (int s = -1; s <= 1; s += 2) {
			Vec3 q = at.add(0, (2.0 + low - p.bend() * .1) * big, 0).add(f.scale((.34 + p.bend() * .95) * big)).add(r.scale(s * .105 * big));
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
						h.sign(b, g, .13f, Hex.GREEN, sign);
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

	/** Gold: a thin line first, then the beam. */
	private static void beam(Hex h, IncursionDoomEntity e, float t, float partial) {
		Vec3 at = e.getPosition(partial), way = Vec3.directionFromRotation(e.getViewXRot(partial), Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)), from = at.add(0, 1.45, 0).add(Vec3.directionFromRotation(0, Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)).scale(.9));
		Vec3 to = e.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(way.scale(BEAM_RANGE)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, e)).getLocation();
		float on = smooth(BEAM_AT - 1, BEAM_AT + 2, t) * (1 - smooth(BEAM_END - 4, BEAM_END, t)), line = .8f * smooth(4, 12, t) * (1 - on);
		h.drawIn(from, 1.5f, Math.round(34 * inOut(t, 0, 8, BEAM_AT - 4, BEAM_AT)), 1, Hex.GOLD);
		h.glow(from, .4f + .5f * smooth(0, BEAM_AT, t), Hex.GOLD.mid(), .8f, smooth(0, 10, t) * (t < BEAM_END ? 1 : 0));
		h.ribbon(new Vec3[] { from, to }, 2, u -> .03f, Hex.GOLD.mid(), .8f, u -> line);
		if (on > 0 && !com.projecthero.mod.client.beamclash.BeamClashClient.hides(e)) {
			float w = on * (.34f + .05f * Mth.sin(t * 2.3f));
			Vec3[] p = new Vec3[9];
			for (int i = 0; i < 9; i++) {
				p[i] = from.lerp(to, i / 8.0);
			}
			h.ribbon(p, 9, u -> w * 2, Hex.GOLD.mid(), .7f, u -> on);
			h.ribbon(p, 9, u -> w, Hex.GOLD.hot(), 1.4f, u -> on);
			h.ribbon(p, 9, u -> w * .45f, new float[] { 1.4f, 1.35f, 1.1f }, 1.4f, u -> on);
			h.glow(to, 1.1f * on, Hex.GOLD.mid(), 1, on);
			h.sparks(to, t * .05f % .4f, 14, 5, .4f, Hex.GOLD, (int) (t / 8));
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
		private final java.util.function.Function<T, ResourceLocation> texture;

		public CapeLayer(RenderLayerParent<T, M> parent, ResourceLocation texture) {
			this(parent, e -> texture);
		}

		CapeLayer(RenderLayerParent<T, M> parent, java.util.function.Function<T, ResourceLocation> texture) {
			super(parent);
			this.texture = texture;
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, T e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			if (!e.isInvisible()) {
				CapeCloth c = cloths.computeIfAbsent(e, x -> new CapeCloth());
				c.look.reset().billow = .15f;
				c.render(e, getParentModel(), stack, buffers.getBuffer(RenderType.entityCutoutNoCull(texture.apply(e))), light, partial, CapeFabrics.DOCTOR_DOOM);
			}
		}
	}
}
