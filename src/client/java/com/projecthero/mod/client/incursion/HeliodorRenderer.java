package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.ScenePose.v;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.incursion.entity.HeliodorEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;

/** v0.18.11: Heliodor in the user's skin with a cloth cape; or whoever she pretends to be. Scarlet eyes and hands while she casts. */
public final class HeliodorRenderer extends HumanoidMobRenderer<HeliodorEntity, HeliodorRenderer.Model> {
	public static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/incursion/heliodor.png"), CAPE = ProjectHeroMod.id("textures/entity/incursion/heliodor_cape.png"),
			GLOW = ProjectHeroMod.id("textures/entity/incursion/heliodor_glow.png");
	private final Hex hex = new Hex();
	/** Never in the world: the villager four of them pretend to be. */
	private Villager villager;

	public HeliodorRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5f);
		addLayer(new Cape(this));
		addLayer(new Eyes(this));
	}

	@Override
	public ResourceLocation getTextureLocation(HeliodorEntity e) {
		return SKIN;
	}

	/** The real one casts no shadow behind a borrowed face. */
	@Override
	protected float getShadowRadius(HeliodorEntity e) {
		return e.gone() || !e.wears().isEmpty() && !e.copy() ? 0 : super.getShadowRadius(e);
	}

	@Override
	protected boolean shouldShowName(HeliodorEntity e) {
		return e.wears().isEmpty() && super.shouldShowName(e);
	}

	/** How long the present move has run, in ticks. */
	static float since(HeliodorEntity e, float partial) {
		if (e.actionKeySeen != e.actionKey()) {
			e.actionKeySeen = e.actionKey();
			e.actionSeen = e.tickCount;
		}
		return e.tickCount - e.actionSeen + partial;
	}

	/** 0..1: how much of her magic shows. */
	static float casting(HeliodorEntity e, float partial) {
		float t = since(e, partial);
		return switch (e.action()) {
			case HeliodorEntity.BOLTS -> Hex.inOut(t, 2, HeliodorEntity.BOLT_FIRST, HeliodorEntity.BOLTS_END - 8, HeliodorEntity.BOLTS_END);
			case HeliodorEntity.MIND -> Hex.inOut(t, 0, 12, HeliodorEntity.SCREAM + 8, HeliodorEntity.MIND_END);
			case HeliodorEntity.SNARE -> Hex.inOut(t, 0, 10, HeliodorEntity.SNARE_END - 10, HeliodorEntity.SNARE_END);
			case HeliodorEntity.HALL -> .7f;
			case HeliodorEntity.SLASH -> .5f;
			default -> 0;
		};
	}

	@Override
	public void render(HeliodorEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		if (e.gone()) {
			return;
		}
		if (!e.wears().isEmpty() && disguise(e, partial, stack, buffers, light)) {
			return;
		}
		super.render(e, yaw, partial, stack, buffers, light);
		float k = casting(e, partial);
		if (k > .02f) {
			hex.begin(e.getPosition(partial), entityRenderDispatcher.camera.getPosition(), entityRenderDispatcher.camera.getLeftVector(), entityRenderDispatcher.camera.getUpVector(), (e.tickCount + partial) / 20f);
			float a = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
			for (int s = -1; s <= 1; s += 2) {
				net.minecraft.world.phys.Vec3 p = e.getPosition(partial).add(-Mth.sin(a) * .55 + s * Mth.cos(a) * .42, e.action() == HeliodorEntity.MIND || e.action() == HeliodorEntity.SNARE && since(e, partial) < HeliodorEntity.SNARE_AT ? 1.95 : 1.4, Mth.cos(a) * .55 + s * Mth.sin(a) * .42);
				hex.flame(p, .15f, k, .4f, 16, 3, 8, 20 + s, Hex.SCARLET);
			}
			hex.flush(stack, buffers);
		}
	}

	private boolean disguise(HeliodorEntity e, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Minecraft mc = Minecraft.getInstance();
		LivingEntity as = null;
		if (!"villager".equals(e.wears())) {
			try {
				as = e.level().getPlayerByUUID(UUID.fromString(e.wears()));
			} catch (IllegalArgumentException x) {
				return false;
			}
		}
		if (as == null) {
			if (villager == null || villager.level() != e.level()) {
				villager = new Villager(EntityType.VILLAGER, e.level());
			}
			as = villager;
		}
		// their own renderer draws them where she stands, turned as she is, and gets everything back afterwards
		float[] was = { as.yBodyRot, as.yBodyRotO, as.yHeadRot, as.yHeadRotO, as.getXRot(), as.xRotO, as.getYRot(), as.yRotO };
		int age = as.tickCount;
		as.yBodyRot = e.yBodyRot;
		as.yBodyRotO = e.yBodyRotO;
		as.yHeadRot = e.yHeadRot;
		as.yHeadRotO = e.yHeadRotO;
		as.setXRot(e.getXRot());
		as.xRotO = e.xRotO;
		as.setYRot(e.getYRot());
		as.yRotO = e.yRotO;
		if (as == villager) {
			as.tickCount = e.tickCount;
			as.setPosRaw(e.getX(), e.getY(), e.getZ());
		}
		@SuppressWarnings("unchecked")
		EntityRenderer<LivingEntity> r = (EntityRenderer<LivingEntity>) mc.getEntityRenderDispatcher().getRenderer(as);
		r.render(as, e.getYRot(), partial, stack, buffers, light);
		as.yBodyRot = was[0];
		as.yBodyRotO = was[1];
		as.yHeadRot = was[2];
		as.yHeadRotO = was[3];
		as.setXRot(was[4]);
		as.xRotO = was[5];
		as.setYRot(was[6]);
		as.yRotO = was[7];
		as.tickCount = age;
		return true;
	}

	public static final class Model extends PlayerModel<HeliodorEntity> {
		private static final ScenePose CALM = ScenePose.REST.arms(v(-.3, -.75, .55), v(.3, -.72, .58)), CAST = ScenePose.REST.arms(v(.45, .1, 1), v(-.45, .1, 1)).body(0, .05, 0),
				WIND = ScenePose.REST.arms(v(.7, .7, -.5), v(-.3, -.8, .4)).legs(v(.1, -1, -.25), v(-.1, -1, .25)).body(-.35, -.05, 0),
				CUT = ScenePose.REST.arms(v(-.7, -.4, .8), v(-.5, -.8, -.2)).legs(v(.1, -1, .4), v(-.1, -1, -.35)).body(.4, .22, 0),
				SCREAM = ScenePose.REST.arms(v(.75, .75, .2), v(-.75, .75, .2)).body(0, -.12, 0).head(.25, 0, 0),
				PULL = ScenePose.REST.arms(v(.25, -.85, .6), v(-.25, -.85, .6)).legs(v(.14, -1, .25), v(-.14, -1, -.2)).body(0, .35, 0).head(-.25, 0, 0),
				HURT = ScenePose.REST.arms(v(.3, -.9, .5), v(-.2, -.4, .8)).legs(v(.12, -1, .3), v(-.12, -1, -.2)).body(0, .5, .1).head(-.4, 0, .15);

		public Model(ModelPart root) {
			super(root, true);
		}

		@Override
		public void setupAnim(HeliodorEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			float t = since(e, age - (int) age), hy = head.yRot, hx = head.xRot, step = Mth.sin(swing * .6662f) * Math.min(1, amount) * .8f;
			ScenePose p = switch (e.action()) {
				case HeliodorEntity.SLASH -> t < HeliodorEntity.SLASH_HIT ? ScenePose.mix(CALM, WIND, Hex.out(Hex.clamp(t / (HeliodorEntity.SLASH_HIT - 3))))
						: ScenePose.mix(ScenePose.mix(WIND, CUT, Hex.clamp((t - HeliodorEntity.SLASH_HIT + 2) / 4)), CALM, Hex.smooth(HeliodorEntity.SLASH_HIT + 5, HeliodorEntity.SLASH_END, t));
				case HeliodorEntity.BOLTS -> ScenePose.mix(CALM, CAST, Hex.inOut(t, 0, 12, HeliodorEntity.BOLTS_END - 8, HeliodorEntity.BOLTS_END));
				case HeliodorEntity.MIND -> ScenePose.mix(CALM, SCREAM, Hex.inOut(t, 0, 14, HeliodorEntity.MIND_END - 10, HeliodorEntity.MIND_END));
				case HeliodorEntity.SNARE -> t < HeliodorEntity.SNARE_AT ? ScenePose.mix(CALM, SCREAM, Hex.out(Hex.clamp(t / 14))) // the thread goes up, then she tears it down
						: ScenePose.mix(ScenePose.mix(SCREAM, PULL, Hex.out(Hex.clamp((t - HeliodorEntity.SNARE_AT) / 5))), CALM, Hex.smooth(HeliodorEntity.SNARE_END - 12, HeliodorEntity.SNARE_END, t));
				case HeliodorEntity.DAGGER -> ScenePose.mix(CUT, CALM, Hex.smooth(HeliodorEntity.STAB + 4, HeliodorEntity.DAGGER_END, t));
				case HeliodorEntity.STUN, HeliodorEntity.FLEE -> HURT;
				default -> CALM;
			};
			if (e.action() == HeliodorEntity.IDLE || e.action() == HeliodorEntity.HALL || e.action() == HeliodorEntity.FACE) {
				p = p.legs(v(.05, -Mth.cos(step), Mth.sin(step)), v(-.05, -Mth.cos(step), -Mth.sin(step))).body(0, .02 + Mth.sin(age * .07f) * .015, 0);
			}
			p.apply(this, false);
			if (e.action() != HeliodorEntity.STUN && e.action() != HeliodorEntity.FLEE) {
				head.yRot += hy;
				head.xRot += hx;
				hat.copyFrom(head);
			}
		}
	}

	private static final class Cape extends RenderLayer<HeliodorEntity, Model> {
		private final CapeCloth cloth = new CapeCloth();
		private final Map<Integer, Float> blow = new ConcurrentHashMap<>();

		Cape(RenderLayerParent<HeliodorEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, HeliodorEntity e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			if (e.isInvisible()) {
				return;
			}
			if (blow.size() > 64) {
				blow.clear();
			}
			float b = Mth.lerp(.06f, blow.getOrDefault(e.getId(), 0f), casting(e, partial) * .8f);
			blow.put(e.getId(), b);
			cloth.look.reset().billow = b;
			cloth.render(e, getParentModel(), stack, buffers.getBuffer(RenderType.entityCutoutNoCull(CAPE)), light, partial, CapeFabrics.DOCTOR_DOOM);
		}
	}

	private static final class Eyes extends RenderLayer<HeliodorEntity, Model> {
		Eyes(RenderLayerParent<HeliodorEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, HeliodorEntity e, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
			int k = Math.round(255 * casting(e, partial));
			if (k > 5) {
				getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFF000000 | k << 16 | k << 8 | k);
			}
		}
	}
}
