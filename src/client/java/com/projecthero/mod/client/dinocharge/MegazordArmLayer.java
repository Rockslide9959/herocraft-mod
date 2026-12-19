package com.projecthero.mod.client.dinocharge;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.MegazordFormation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.8 (user: "all 5 Zords never combine at once"): draws the formation's two arm Zords on the T-Rex Megazord body. Each arm is
 * its own GeckoLib model ({@code geo/dinocharge/megazord_arm_<zord>_<side>}, built in the body's model space by the arm sessions)
 * with its own animations (weapon / hand forms, guard, charge, drill spin). It is drawn through the body renderer's
 * {@link GeoRenderer#reRender} inside a copy of the body's {@code root > body > torso} chain, so it leans and twists with the torso; the
 * body's own swing (walk, the arm combo, the Final Strike) is added on the module's shoulder and elbow. Until a module's files exist the
 * body's plain fallback arm shows instead. The shoulder pads lift when either arm goes up past ~35 degrees so the arm never
 * pushes into them.
 */
public final class MegazordArmLayer extends GeoRenderLayer<MegazordEntity> {
	private static final float DEG = Mth.DEG_TO_RAD;
	/** The body clips' idle arm pose (gen_dino_zords_v0187.js megaClips IDLE), in GeckoLib radians: x and y negated. */
	private static final float[][] IDLE_UP = { { 8 * DEG, 0, -6 * DEG }, { 14 * DEG, 0, 4 * DEG } };
	private static final float[] IDLE_ELBOW = { 40 * DEG, 30 * DEG };
	private static final String[] SIDE = { "left", "right" };

	private final ArmModel armModel = new ArmModel();
	/** Client resources only (no worlds or entities): which arm modules exist, and the composite models built from them. */
	private static final Map<String, Boolean> PRESENT = new HashMap<>();
	private static final Map<String, Composite> COMPOSITES = new HashMap<>();

	public MegazordArmLayer(GeoRenderer<MegazordEntity> renderer) {
		super(renderer);
	}

	static String moduleId(Kind k, boolean left) {
		return "megazord_arm_" + MegazordFormation.armName(k) + "_" + (left ? "left" : "right");
	}

	static ResourceLocation geo(String id) {
		return ProjectHeroMod.id("geo/dinocharge/" + id + ".geo.json");
	}

	static ResourceLocation anim(String id) {
		return ProjectHeroMod.id("animations/dinocharge/" + id + ".animation.json");
	}

	static ResourceLocation tex(Kind k) {
		return ProjectHeroMod.id("textures/entity/dinocharge/megazord_arm_" + MegazordFormation.armName(k) + ".png");
	}

	static ResourceLocation glow(Kind k) {
		return ProjectHeroMod.id("textures/entity/dinocharge/megazord_arm_" + MegazordFormation.armName(k) + "_glowmask.png");
	}

	/** True if this side's module is fully there (geo, animations and texture). */
	static boolean present(Kind k, boolean left) {
		String id = moduleId(k, left);
		return PRESENT.computeIfAbsent(id, i -> GeckoLibCache.getBakedModels().get(geo(i)) != null
				&& GeckoLibCache.getBakedAnimations().get(anim(i)) != null
				&& Minecraft.getInstance().getResourceManager().getResource(tex(k)).isPresent());
	}

	static boolean hasGlow(Kind k) {
		return PRESENT.computeIfAbsent("glow_" + k.name(), i -> Minecraft.getInstance().getResourceManager().getResource(glow(k)).isPresent());
	}

	// ---------------------------------------------------------------- per-entity animation state

	/** One arm module's animatable: its own controllers, driven by the Megazord's state. */
	static final class Arm implements GeoAnimatable {
		final MegazordEntity mz;
		final Kind kind;
		final boolean left;
		final String id;
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		/** Bookkeeping for the body swing added on top of the module's own keys (GeckoLib leaves unkeyed bones as last set). */
		final float[] setRoot = new float[3], addRoot = new float[3];
		float setElbow, addElbow;
		/** How far this arm is raised forward (radians, last frame), for the shoulder pads. */
		float raise;
		/** v0.18.8 arm forms: the form last seen, and the fold / unfold clip playing since it changed (null when none). */
		boolean lastHand;
		@Nullable RawAnimation transform;

		Arm(MegazordEntity mz, Kind kind, boolean left) {
			this.mz = mz;
			this.kind = kind;
			this.left = left;
			this.id = moduleId(kind, left);
			setRoot[0] = Float.NaN;
			setElbow = Float.NaN;
			lastHand = mz.armHand(left);
		}

		private String a(String clip) {
			return "animation." + id + "." + clip;
		}

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 4, this::main));
			if (kind == Kind.TRICERA) {
				controllers.add(new AnimationController<>(this, "drill", 2, s -> !mz.armHand(left) && bodyAttacking()
						? s.setAndContinue(RawAnimation.begin().thenLoop(a("drill_spin"))) : PlayState.STOP));
			}
		}

		private PlayState main(AnimationState<Arm> s) {
			int st = mz.state();
			if (st == MegazordEntity.STATE_FORMING) {
				// the Zord folds into an arm (body form clip, ~3.5 s), then the weapon comes out
				return s.setAndContinue(mz.stateAge() < 70 ? RawAnimation.begin().thenLoop(a("idle.hand"))
						: RawAnimation.begin().thenPlay(a("to_weapon")).thenLoop(a("idle.weapon")));
			}
			if (st == MegazordEntity.STATE_SPLITTING || st == MegazordEntity.STATE_DESTROYED) {
				return s.setAndContinue(mz.armHand(left) ? RawAnimation.begin().thenLoop(a("idle.hand"))
						: RawAnimation.begin().thenPlay(a("to_hand")).thenLoop(a("idle.hand")));
			}
			// v0.18.8 arm forms: the arm's Ranger switched it -- fold / unfold once, then that form's idle
			boolean hand = mz.armHand(left);
			if (hand != lastHand) {
				lastHand = hand;
				transform = RawAnimation.begin().thenPlay(a(hand ? "to_hand" : "to_weapon")).thenLoop(a(hand ? "idle.hand" : "idle.weapon"));
			}
			if (!hand && kind == Kind.STEGO && mz.hasFlag(MegazordEntity.FLAG_GUARD)) {
				transform = null;
				return s.setAndContinue(RawAnimation.begin().thenLoop(a("guard")));
			}
			if (!hand && kind == Kind.PARA && mz.hasFlag(MegazordEntity.FLAG_FINAL)) {
				transform = null;
				return s.setAndContinue(RawAnimation.begin().thenLoop(a("charge")));
			}
			if (transform != null) {
				return s.setAndContinue(transform);
			}
			return s.setAndContinue(RawAnimation.begin().thenLoop(a(hand ? "idle.hand" : "idle.weapon")));
		}

		private boolean bodyAttacking() {
			if (mz.hasFlag(MegazordEntity.FLAG_FINAL)) {
				return true;
			}
			AnimationController<?> c = mz.getAnimatableInstanceCache().getManagerForId(mz.getId()).getAnimationControllers().get("action");
			return c != null && c.getCurrentAnimation() != null && c.getAnimationState() != AnimationController.State.STOPPED
					&& c.getCurrentAnimation().animation().name().endsWith("sword_combo");
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return cache;
		}

		@Override
		public double getTick(Object object) {
			return mz.tickCount;
		}
	}

	/** The arms this Megazord shows now (rebuilt when its formation changes). */
	private static Arm[] arms(MegazordEntity mz) {
		MegazordFormation f = mz.formation();
		Arm[] a = mz.clientArms instanceof Arm[] cur && cur[0].kind == f.left && cur[1].kind == f.right ? cur : null;
		if (a == null) {
			a = new Arm[] { new Arm(mz, f.left, true), new Arm(mz, f.right, false) };
			mz.clientArms = a;
		}
		return a;
	}

	static final class ArmModel extends GeoModel<Arm> {
		@Override
		public ResourceLocation getModelResource(Arm a) {
			return geo(a.id);
		}

		@Override
		public ResourceLocation getTextureResource(Arm a) {
			return tex(a.kind);
		}

		@Override
		public ResourceLocation getAnimationResource(Arm a) {
			return anim(a.id);
		}
	}

	/** A module's bones hung under copies of the body's root > body > torso (no cubes of their own). */
	private record Composite(BakedGeoModel source, BakedGeoModel model, GeoBone root, GeoBone body, GeoBone torso) {
	}

	private static @Nullable Composite composite(BakedGeoModel bodyModel, BakedGeoModel armBaked, String id) {
		Composite c = COMPOSITES.get(id);
		if (c != null && c.source() == armBaked) {
			return c;
		}
		GeoBone br = bodyModel.getBone("root").orElse(null), bb = bodyModel.getBone("body").orElse(null), bt = bodyModel.getBone("torso").orElse(null);
		if (br == null || bb == null || bt == null) {
			return null;
		}
		GeoBone r = copyOf(null, br), b = copyOf(r, bb), t = copyOf(b, bt);
		r.getChildBones().add(b);
		b.getChildBones().add(t);
		t.getChildBones().addAll(armBaked.topLevelBones());
		c = new Composite(armBaked, new BakedGeoModel(List.of(r), armBaked.properties()), r, b, t);
		COMPOSITES.put(id, c);
		return c;
	}

	private static GeoBone copyOf(@Nullable GeoBone parent, GeoBone src) {
		GeoBone g = new GeoBone(parent, src.getName(), false, null, false, false);
		g.updatePivot(src.getPivotX(), src.getPivotY(), src.getPivotZ());
		g.updateRotation(src.getInitialSnapshot().getRotX(), src.getInitialSnapshot().getRotY(), src.getInitialSnapshot().getRotZ());
		g.saveInitialSnapshot();
		return g;
	}

	private static void sync(GeoBone to, GeoBone from) {
		to.setRotX(from.getRotX());
		to.setRotY(from.getRotY());
		to.setRotZ(from.getRotZ());
		to.setPosX(from.getPosX());
		to.setPosY(from.getPosY());
		to.setPosZ(from.getPosZ());
		to.setScaleX(from.getScaleX());
		to.setScaleY(from.getScaleY());
		to.setScaleZ(from.getScaleZ());
	}

	// ---------------------------------------------------------------- rendering

	@Override
	public void preRender(PoseStack poseStack, MegazordEntity mz, BakedGeoModel body, @Nullable RenderType renderType, MultiBufferSource bufferSource,
			@Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
		Arm[] arms = arms(mz);
		for (int i = 0; i < 2; i++) {
			boolean on = present(arms[i].kind, i == 0);
			body.getBone("arm_" + SIDE[i]).ifPresent(b -> b.setHidden(on));
			// the shoulder pad lifts when the arm (the body's swing or the module's own clip) goes up
			float bodyRaise = body.getBone("arm_" + SIDE[i]).map(b -> b.getRotX() - b.getInitialSnapshot().getRotX()).orElse(0f) - IDLE_UP[i][0];
			float raise = Math.max(bodyRaise, on ? arms[i].raise : 0f);
			float k = Mth.clamp((raise - 0.6f) / 0.8f, 0f, 1f);
			body.getBone("pauldron_" + SIDE[i]).ifPresent(p -> {
				p.setPosY(k * 10f);
				p.setRotX(k * 0.18f);
			});
		}
	}

	@Override
	public void render(PoseStack poseStack, MegazordEntity mz, BakedGeoModel body, @Nullable RenderType renderType, MultiBufferSource bufferSource,
			@Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
		if (buffer == null) {
			return; // the body was not drawn (invisible)
		}
		Arm[] arms = arms(mz);
		for (int i = 0; i < 2; i++) {
			Arm arm = arms[i];
			if (!present(arm.kind, i == 0)) {
				continue;
			}
			BakedGeoModel armBaked = armModel.getBakedModel(geo(arm.id));
			AnimationState<Arm> state = new AnimationState<>(arm, 0, 0, partialTick, false);
			state.setData(DataTickets.TICK, mz.tickCount + (double) partialTick); // smooth: a non-entity animatable gets no partial tick otherwise
			armModel.handleAnimations(arm, mz.getId() * 2L + i, state, partialTick);
			follow(arm, body, armBaked, i);
			Composite c = composite(body, armBaked, arm.id);
			if (c == null) {
				continue;
			}
			body.getBone("root").ifPresent(b -> sync(c.root(), b));
			body.getBone("body").ifPresent(b -> sync(c.body(), b));
			body.getBone("torso").ifPresent(b -> sync(c.torso(), b));
			int colour = getRenderer().getRenderColor(mz, partialTick, packedLight).argbInt();
			RenderType rt = RenderType.entityCutoutNoCull(tex(arm.kind));
			getRenderer().reRender(c.model(), poseStack, bufferSource, mz, rt, bufferSource.getBuffer(rt), partialTick, packedLight, packedOverlay, colour);
			if (hasGlow(arm.kind)) {
				RenderType g = AutoGlowingTexture.getRenderType(tex(arm.kind));
				getRenderer().reRender(c.model(), poseStack, bufferSource, mz, g, bufferSource.getBuffer(g), partialTick, LightTexture.FULL_BRIGHT,
						packedOverlay, colour);
			}
		}
	}

	/** Adds the body's arm swing (its arm bones minus the idle pose) on the module's shoulder and elbow, and copies the arm's scale. */
	private static void follow(Arm arm, BakedGeoModel body, BakedGeoModel armBaked, int i) {
		GeoBone up = body.getBone("arm_" + SIDE[i]).orElse(null), lo = body.getBone("arm_" + SIDE[i] + "_lower").orElse(null);
		GeoBone root = armBaked.getBone("arm_root").orElse(null), elbow = armBaked.getBone("arm_lower").orElse(null);
		if (up == null || root == null) {
			return;
		}
		float[] d = { up.getRotX() - up.getInitialSnapshot().getRotX() - IDLE_UP[i][0], up.getRotY() - up.getInitialSnapshot().getRotY() - IDLE_UP[i][1],
				up.getRotZ() - up.getInitialSnapshot().getRotZ() - IDLE_UP[i][2] };
		float[] cur = { root.getRotX(), root.getRotY(), root.getRotZ() };
		for (int a = 0; a < 3; a++) {
			// if the module's clip did not key it this frame it still holds what we set: take last frame's addition back off first
			float base = !Float.isNaN(arm.setRoot[0]) && cur[a] == arm.setRoot[a] ? cur[a] - arm.addRoot[a] : cur[a];
			arm.addRoot[a] = d[a];
			arm.setRoot[a] = base + d[a];
		}
		root.setRotX(arm.setRoot[0]);
		root.setRotY(arm.setRoot[1]);
		root.setRotZ(arm.setRoot[2]);
		float sc = up.getInitialSnapshot().getScaleX() == 0 ? 1f : up.getScaleX() / up.getInitialSnapshot().getScaleX();
		root.setScaleX(sc);
		root.setScaleY(sc);
		root.setScaleZ(sc);
		if (lo != null && elbow != null) {
			float de = lo.getRotX() - lo.getInitialSnapshot().getRotX() - IDLE_ELBOW[i];
			float ce = elbow.getRotX();
			float base = !Float.isNaN(arm.setElbow) && ce == arm.setElbow ? ce - arm.addElbow : ce;
			arm.addElbow = de;
			arm.setElbow = base + de;
			elbow.setRotX(arm.setElbow);
		}
		float own = root.getRotX() - root.getInitialSnapshot().getRotX();
		GeoBone upper = armBaked.getBone("arm_upper").orElse(null);
		if (upper != null) {
			own += upper.getRotX() - upper.getInitialSnapshot().getRotX();
		}
		arm.raise = own;
	}
}
