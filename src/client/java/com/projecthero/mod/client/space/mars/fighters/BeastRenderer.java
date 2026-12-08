package com.projecthero.mod.client.space.mars.fighters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.fighters.GiantFighter;
import com.projecthero.mod.space.mars.fighters.KharakEntity;
import com.projecthero.mod.space.mars.fighters.TrialBeast;
import com.projecthero.mod.space.mars.fighters.WarChariotEntity;

import java.util.Set;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** v0.18.2 Mars: the fighters (and the chariot) with a GeckoLib body of {@code units} model units to a block. */
class BeastRenderer<T extends Entity & software.bernie.geckolib.animatable.GeoEntity> extends GeoEntityRenderer<T> {
	private final float size;

	static class Model<T extends GeoAnimatable> extends GeoModel<T> {
		private final ResourceLocation geo, texture, animation;

		Model(String name) {
			geo = ProjectHeroMod.id("geo/" + name + ".geo.json");
			texture = ProjectHeroMod.id("textures/entity/" + name + ".png");
			animation = ProjectHeroMod.id("animations/" + name + ".animation.json");
		}

		@Override
		public ResourceLocation getModelResource(T e) {
			return geo;
		}

		@Override
		public ResourceLocation getTextureResource(T e) {
			return texture;
		}

		@Override
		public ResourceLocation getAnimationResource(T e) {
			return animation;
		}

		@Override
		public void setCustomAnimations(T e, long id, AnimationState<T> state) {
			super.setCustomAnimations(e, id, state);
			if (e instanceof KharakEntity k) {
				Set<String> gone = k.hiddenBones();
				for (String n : KharakEntity.LOSABLE) {
					getBone(n).ifPresent(b -> b.setHidden(gone.contains(n)));
				}
			}
		}
	}

	BeastRenderer(EntityRendererProvider.Context ctx, String name, float units, float shadow) {
		this(ctx, new Model<>(name), units, shadow);
	}

	BeastRenderer(EntityRendererProvider.Context ctx, Model<T> model, float units, float shadow) {
		super(ctx, model);
		size = 16 / units;
		shadowRadius = shadow;
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	@Override
	public void preRender(PoseStack pose, T e, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean again, float partial, int light, int overlay, int colour) {
		super.preRender(pose, e, model, buffers, buffer, again, partial, light, overlay, colour);
		if (!again) {
			pose.scale(size, size, size);
		}
	}

	/** The giants' deaths are animated. */
	@Override
	protected float getDeathMaxRotation(T e) {
		return e instanceof GiantFighter ? 0 : super.getDeathMaxRotation(e);
	}

	/** Rolls and leans like the rover, its wheels turning. */
	static final class Chariot extends BeastRenderer<WarChariotEntity> {
		Chariot(EntityRendererProvider.Context ctx) {
			super(ctx, new Model<>("war_chariot") {
				@Override
				public ResourceLocation getAnimationResource(WarChariotEntity e) {
					return ProjectHeroMod.id("animations/dust_hound.animation.json"); // it plays none
				}

				private void turn(String bone, float x, float y) {
					GeoBone b = getAnimationProcessor().getBone(bone);
					if (b != null) {
						b.setRotX(x);
						b.setRotY(y);
					}
				}

				@Override
				public void setCustomAnimations(WarChariotEntity e, long id, AnimationState<WarChariotEntity> s) {
					float pt = s.getPartialTick(), spin = -e.wheel(pt) * 0.6f;
					turn("wheel_r", spin, 0);
					turn("wheel_l", spin, 0);
					turn("roller", spin * 2, 0);
					turn("fork", 0, -e.turned(pt) * 0.45f);
					turn("flag", 0, 0.12f * Mth.sin((e.tickCount + pt) * 0.4f));
				}
			}, 12, 1.5f);
		}

		@Override
		protected void applyRotations(WarChariotEntity e, PoseStack pose, float age, float yaw, float pt, float scale) {
			pose.translate(0, e.bodyY(pt) - Mth.lerp(pt, e.yOld, e.getY()), 0);
			pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
			pose.mulPose(Axis.XP.rotationDegrees(e.pitch(pt)));
			pose.mulPose(Axis.ZP.rotationDegrees(e.roll(pt)));
		}
	}

	static <B extends TrialBeast> EntityRendererProvider<B> of(String name, float units, float shadow) {
		return ctx -> new BeastRenderer<>(ctx, name, units, shadow);
	}
}
