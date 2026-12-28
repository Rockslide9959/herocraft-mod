package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.ScenePose.v;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.incursion.entity.AmethystEntity;
import com.projecthero.mod.incursion.entity.EmeraldEntity;
import com.projecthero.mod.incursion.entity.HaazarethEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Emerald and Amethyst in the user's skins, with a cloth cape, their own magic round their hands and a sign for every trick. */
public final class HaazarethRenderer<T extends HaazarethEntity> extends HumanoidMobRenderer<T, HaazarethRenderer.Model<T>> {
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private final ResourceLocation skin, cape, glow;
	private final Hex.Ink ink;
	private final Hex hex = new Hex();

	public HaazarethRenderer(EntityRendererProvider.Context ctx, String name, Hex.Ink ink) {
		super(ctx, new Model<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5f);
		skin = ProjectHeroMod.id("textures/entity/incursion/" + name + ".png");
		cape = ProjectHeroMod.id("textures/entity/incursion/" + name + "_cape.png");
		glow = ProjectHeroMod.id("textures/entity/incursion/" + name + "_glow.png");
		this.ink = ink;
		addLayer(new Cape(this));
		addLayer(new Eyes(this));
	}

	@Override
	public ResourceLocation getTextureLocation(T e) {
		return skin;
	}

	/** How long the present move has run, in ticks. */
	static float since(HaazarethEntity e, float partial) {
		if (e.actionKeySeen != e.actionKey()) {
			e.actionKeySeen = e.actionKey();
			e.actionSeen = e.tickCount;
		}
		return e.tickCount - e.actionSeen + partial;
	}

	static boolean headless(HaazarethEntity e) {
		return e instanceof AmethystEntity && e.action() == AmethystEntity.HEADLESS;
	}

	static boolean mist(HaazarethEntity e) {
		return e instanceof AmethystEntity && e.action() == AmethystEntity.MIST;
	}

	/** 0..1: how much of her magic shows. */
	static float casting(HaazarethEntity e, float partial) {
		float t = since(e, partial);
		switch (e.action()) {
			case HaazarethEntity.BOLTS -> {
				return Hex.inOut(t, 2, HaazarethEntity.BOLT_FIRST, HaazarethEntity.BOLTS_END - 8, HaazarethEntity.BOLTS_END);
			}
			case HaazarethEntity.SLASH -> {
				return .5f;
			}
			case HaazarethEntity.IDLE, HaazarethEntity.STUN, HaazarethEntity.KNEEL -> {
				return 0;
			}
			case HaazarethEntity.RISE -> {
				return 1 - Hex.smooth(20, HaazarethEntity.RISE_TIME, t);
			}
			default -> {
				return Hex.smooth(0, 10, t);
			}
		}
	}

	@Override
	protected float getShadowRadius(T e) {
		return mist(e) ? 0 : super.getShadowRadius(e);
	}

	@Override
	public void render(T e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		float t = since(e, partial), secs = (e.tickCount + partial) / 20f;
		Vec3 at = e.getPosition(partial);
		boolean mist = mist(e);
		float solid = mist ? 1 - Hex.inOut(t, 0, 8, AmethystEntity.MIST_TIME - 8, AmethystEntity.MIST_TIME) : 1;
		if (solid > .5f) {
			super.render(e, yaw, partial, stack, buffers, light);
		}
		var cam = entityRenderDispatcher.camera;
		hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		float k = casting(e, partial);
		if (mist) {
			mist(at, secs, 1 - solid);
		} else {
			if (k > .02f) {
				hands(e, at, partial, k);
			}
			if (headless(e)) {
				float a = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
				Vec3 neck = at.add(-Mth.sin(a) * .1, 1.5, Mth.cos(a) * .1);
				hex.flame(neck, .22f, 1, .9f, 34, 6, 20, 31, ink);
				hex.glow(neck, .9f, ink.mid(), .8f, 1);
			}
			if (e instanceof EmeraldEntity && e.action() == EmeraldEntity.STASIS) {
				stasis(e, at, t);
			}
			if (e.action() == HaazarethEntity.KNEEL) { // what is left of her magic runs out
				hex.flakesUp((i, a, b, z) -> at.add((a - .5) * 1.2, .1, (z - .5) * 1.2), 12, 1.6f, .05f, new Vec3(0, .7, 0), 0, 99, ink);
			}
			if (e.action() == HaazarethEntity.RISE) { // Doom's green pulls her up
				float g = Hex.inOut(t, 0, 6, 24, HaazarethEntity.RISE_TIME);
				hex.binding(at, 1.9f, .5f, g, e.getId(), .9f, Hex.GREEN);
				hex.shock(at.add(0, .08, 0), UP, 3.5f * Hex.out(Hex.clamp(t / 20)), .3f, Hex.GREEN.mid(), 1 - Hex.clamp(t / 24));
			}
		}
		hex.flush(stack, buffers);
	}

	private void hands(T e, Vec3 at, float partial, float k) {
		float a = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		boolean high = e.action() > HaazarethEntity.BOLTS && e.action() < HaazarethEntity.STUN && (e.action() != HaazarethEntity.SNARE || since(e, partial) < HaazarethEntity.SNARE_AT);
		for (int s = -1; s <= 1; s += 2) {
			Vec3 p = at.add(-Mth.sin(a) * .5 + s * Mth.cos(a) * .45, high ? 1.8 : 1.4, Mth.cos(a) * .5 + s * Mth.sin(a) * .45);
			hex.flame(p, .15f, k, .4f, 16, 3, 8, 20 + s, ink);
		}
	}

	/** The wave: a ring of green light with crystal teeth, and before it the circle that says how far off it is. */
	private void stasis(T e, Vec3 at, float t) {
		float in = Hex.smooth(0, 10, t) * (1 - Hex.smooth(EmeraldEntity.WAVE - 2, EmeraldEntity.WAVE + 2, t));
		if (in > 0) {
			hex.drawIn(at.add(0, 1.6, 0), 2.6f, Math.round(60 * in), 1, ink);
			hex.shock(at.add(0, .1, 0), UP, 1.2f + 2.8f * (1 - t / EmeraldEntity.WAVE), .16f, ink.hot(), in);
		}
		float r = (float) EmeraldEntity.wave(t);
		if (r > 0 && r < EmeraldEntity.WAVE_REACH) {
			float fade = 1 - Hex.smooth((float) EmeraldEntity.WAVE_REACH - 5, (float) EmeraldEntity.WAVE_REACH, r);
			hex.shock(at.add(0, .1, 0), UP, r, .7f, ink.mid(), fade);
			hex.shock(at.add(0, 1.2, 0), UP, r, .3f, ink.hot(), fade * .8f);
			int n = Math.round(14 + r * 5);
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n;
				float h = (.9f + 1.4f * Hex.hash(i, 3, 5)) * fade;
				Vec3 b = at.add(Math.cos(a) * r, 0, Math.sin(a) * r), side = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(.16 + .1 * Hex.hash(i, 1, 5)), top = b.add(Math.cos(a) * .35, h, Math.sin(a) * .35);
				hex.light(b.subtract(side), b.add(side), top, top, ink.mid(), 1, .85f * fade, .85f * fade, .3f * fade, .3f * fade);
			}
		}
	}

	private void mist(Vec3 at, float secs, float k) {
		for (int i = 0; i < 44; i++) {
			float a = i * 2.399f + secs * (.8f + .6f * Hex.hash(i, 1, 9)), d = 1.2f * Mth.sqrt(Hex.hash(i, 2, 9)), y = .15f + 2 * Hex.hash(i, 3, 9);
			Vec3 p = at.add(Mth.cos(a) * d, y + .12f * Mth.sin(secs * 2 + i), Mth.sin(a) * d);
			hex.puff(p, .55f + .4f * Hex.hash(i, 4, 9), i % 3 == 0 ? new float[] { .05f, .11f, .34f } : new float[] { .02f, .035f, .1f }, .55f * k);
		}
		hex.glow(at.add(0, 1.2, 0), 1.7f, ink.mid(), .5f, k);
		hex.flakesUp((i, a, b, z) -> at.add((a - .5) * 1.8, b * 1.6, (z - .5) * 1.8), 26, 1.1f, .05f, new Vec3(0, .6, 0), 0, 99, ink);
	}

	public static final class Model<T extends HaazarethEntity> extends PlayerModel<T> {
		private static final ScenePose CALM = ScenePose.REST.arms(v(-.3, -.75, .55), v(.3, -.72, .58)), CAST = ScenePose.REST.arms(v(.45, .1, 1), v(-.45, .1, 1)).body(0, .05, 0),
				WIND = ScenePose.REST.arms(v(.7, .7, -.5), v(-.3, -.8, .4)).legs(v(.1, -1, -.25), v(-.1, -1, .25)).body(-.35, -.05, 0),
				CUT = ScenePose.REST.arms(v(-.7, -.4, .8), v(-.5, -.8, -.2)).legs(v(.1, -1, .4), v(-.1, -1, -.35)).body(.4, .22, 0),
				HIGH = ScenePose.REST.arms(v(.7, .8, .3), v(-.7, .8, .3)).body(0, -.1, 0).head(.2, 0, 0), WIDE = ScenePose.REST.arms(v(1, .15, .45), v(-1, .15, .45)).body(0, .04, 0),
				LIFT = ScenePose.REST.arms(v(.4, -.35, .9), v(-.4, -.35, .9)).body(0, .22, 0).head(-.1, 0, 0),
				PULL = ScenePose.REST.arms(v(.25, -.85, .6), v(-.25, -.85, .6)).legs(v(.14, -1, .25), v(-.14, -1, -.2)).body(0, .35, 0).head(-.25, 0, 0),
				HURT = ScenePose.REST.arms(v(.3, -.9, .5), v(-.2, -.4, .8)).legs(v(.12, -1, .3), v(-.12, -1, -.2)).body(0, .5, .1).head(-.4, 0, .15),
				DOWN = ScenePose.REST.arms(v(.2, -1, .4), v(-.2, -1, .45)).legs(v(.16, -.15, -1), v(-.14, -.15, -1)).body(0, .5, 0).head(-.5, 0, 0),
				BLIND = ScenePose.REST.arms(v(.35, .05, 1), v(-.35, .15, 1)).body(0, .25, 0);

		public Model(ModelPart root) {
			super(root, true);
		}

		@Override
		public void setupAnim(T e, float swing, float amount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			float t = since(e, age - (int) age), hy = head.yRot, hx = head.xRot, step = Mth.sin(swing * .6662f) * Math.min(1, amount) * .8f, hit = attackTime;
			int a = e.action();
			boolean walks = a == HaazarethEntity.IDLE || headless(e);
			ScenePose p = CALM;
			if (a == HaazarethEntity.SLASH) {
				p = t < HaazarethEntity.SLASH_HIT ? ScenePose.mix(CALM, WIND, Hex.out(Hex.clamp(t / (HaazarethEntity.SLASH_HIT - 3))))
						: ScenePose.mix(ScenePose.mix(WIND, CUT, Hex.clamp((t - HaazarethEntity.SLASH_HIT + 2) / 4)), CALM, Hex.smooth(HaazarethEntity.SLASH_HIT + 5, HaazarethEntity.SLASH_END, t));
			} else if (a == HaazarethEntity.BOLTS) {
				p = ScenePose.mix(CALM, CAST, Hex.inOut(t, 0, 12, HaazarethEntity.BOLTS_END - 8, HaazarethEntity.BOLTS_END));
			} else if (a == HaazarethEntity.SNARE) { // the thread goes up, then she tears it down
				p = t < HaazarethEntity.SNARE_AT ? ScenePose.mix(CALM, HIGH, Hex.out(Hex.clamp(t / 14)))
						: ScenePose.mix(ScenePose.mix(HIGH, PULL, Hex.out(Hex.clamp((t - HaazarethEntity.SNARE_AT) / 5))), CALM, Hex.smooth(HaazarethEntity.SNARE_END - 12, HaazarethEntity.SNARE_END, t));
			} else if (a == HaazarethEntity.STUN) {
				p = HURT;
			} else if (a == HaazarethEntity.KNEEL) {
				p = ScenePose.mix(HURT, DOWN, Hex.smooth(0, 10, t));
			} else if (a == HaazarethEntity.RISE) {
				p = ScenePose.mix(ScenePose.mix(DOWN, HIGH, Hex.smooth(6, 22, t)), CALM, Hex.smooth(26, HaazarethEntity.RISE_TIME, t));
			} else if (headless(e)) {
				p = ScenePose.mix(BLIND, CUT, Mth.sin(hit * Mth.PI));
			} else if (e instanceof EmeraldEntity) {
				p = switch (a) {
					case EmeraldEntity.STASIS -> t < EmeraldEntity.WAVE ? ScenePose.mix(CALM, HIGH, Hex.out(Hex.clamp(t / 16))) : ScenePose.mix(ScenePose.mix(HIGH, LIFT, Hex.out(Hex.clamp((t - EmeraldEntity.WAVE) / 4))), CALM, Hex.smooth(EmeraldEntity.STASIS_END - 14, EmeraldEntity.STASIS_END, t));
					case EmeraldEntity.CHAINS -> ScenePose.mix(CALM, t < EmeraldEntity.CHAIN_AT ? HIGH : CAST, Hex.inOut(t, 0, 10, EmeraldEntity.CHAINS_END - 6, EmeraldEntity.CHAINS_END));
					case EmeraldEntity.TURNED, EmeraldEntity.VAULT -> ScenePose.mix(CALM, WIDE, Hex.smooth(0, 10, t));
					default -> CALM;
				};
			} else if (e instanceof AmethystEntity) {
				p = switch (a) {
					case AmethystEntity.DEAD -> ScenePose.mix(ScenePose.mix(CALM, LIFT, Hex.out(Hex.clamp(t / 8))), HIGH, Hex.smooth(10, AmethystEntity.DEAD_AT + 4, t));
					case AmethystEntity.HANDS -> ScenePose.mix(CALM, LIFT, Hex.inOut(t, 0, 8, AmethystEntity.HANDS_END - 4, AmethystEntity.HANDS_END));
					default -> CALM;
				};
			}
			if (walks) {
				p = p.legs(v(.05, -Mth.cos(step), Mth.sin(step)), v(-.05, -Mth.cos(step), -Mth.sin(step))).body(p.twist(), p.bend() + .02 + Mth.sin(age * .07f) * .015, 0);
			}
			p.apply(this, false);
			if (a != HaazarethEntity.STUN && a != HaazarethEntity.KNEEL) {
				head.yRot += hy;
				head.xRot += hx;
				hat.copyFrom(head);
			}
			head.visible = hat.visible = !headless(e);
		}
	}

	private final class Cape extends RenderLayer<T, Model<T>> {
		private final Map<T, CapeCloth> cloths = new WeakHashMap<>();
		private final Map<T, Float> blow = new WeakHashMap<>();

		Cape(RenderLayerParent<T, Model<T>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, T e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			if (e.isInvisible()) {
				return;
			}
			float b = Mth.lerp(.06f, blow.getOrDefault(e, 0f), casting(e, partial) * .8f);
			blow.put(e, b);
			CapeCloth c = cloths.computeIfAbsent(e, x -> new CapeCloth());
			c.look.reset().billow = b;
			c.render(e, getParentModel(), stack, buffers.getBuffer(RenderType.entityCutoutNoCull(cape)), light, partial, CapeFabrics.DOCTOR_DOOM);
		}
	}

	private final class Eyes extends RenderLayer<T, Model<T>> {
		Eyes(RenderLayerParent<T, Model<T>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, T e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			int k = Math.round(255 * casting(e, partial));
			if (k > 5 && !headless(e)) {
				getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(glow)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFF000000 | k << 16 | k << 8 | k);
			}
		}
	}
}
