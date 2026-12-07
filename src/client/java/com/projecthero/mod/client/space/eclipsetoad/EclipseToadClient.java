package com.projecthero.mod.client.space.eclipsetoad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.eclipsetoad.EclipseToadEntity;
import com.projecthero.mod.space.eclipsetoad.EclipseToads;
import com.projecthero.mod.space.eclipsetoad.ToadHeartEntity;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** v0.18.2: the Eclipse Toad's renderers (its feet and eyes are {@link EclipseToadIk}'s). */
public final class EclipseToadClient {
	private EclipseToadClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(EclipseToads.TOAD, Toad::new);
		EntityRendererRegistry.register(EclipseToads.PART, NoopRenderer::new);
		EntityRendererRegistry.register(EclipseToads.HEART, Heart::new);
	}

	private static class Model<T extends GeoAnimatable> extends GeoModel<T> {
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
	}

	private static final class Heart extends GeoEntityRenderer<ToadHeartEntity> {
		Heart(EntityRendererProvider.Context ctx) {
			super(ctx, new Model<>("toad_heart"));
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		public void preRender(PoseStack pose, ToadHeartEntity e, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean again, float partial, int light, int overlay, int colour) {
			super.preRender(pose, e, model, buffers, buffer, again, partial, light, overlay, colour);
			if (!again) {
				pose.scale(16 / 6f, 16 / 6f, 16 / 6f);
			}
		}

		@Override
		public void render(ToadHeartEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			super.render(e, yaw, partial, pose, buffers, LightTexture.pack(15, 0));
		}

		@Override
		public boolean shouldRender(ToadHeartEntity e, Frustum frustum, double x, double y, double z) {
			return e.distanceToSqr(x, y, z) < 40 * 40;
		}
	}

	private static final class Toad extends GeoEntityRenderer<EclipseToadEntity> {
		private static final ResourceLocation FLESH = ProjectHeroMod.id("textures/block/toad_flesh.png");

		Toad(EntityRendererProvider.Context ctx) {
			super(ctx, new Model<>("eclipse_toad") {
				@Override
				public void setCustomAnimations(EclipseToadEntity e, long id, AnimationState<EclipseToadEntity> s) {
					EclipseToadIk.apply(e, getAnimationProcessor(), s.getPartialTick());
				}
			});
			shadowRadius = 0; // a disc can't follow a body this wide; the burst and the leap draw their own warnings
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		public void preRender(PoseStack pose, EclipseToadEntity e, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean again, float partial, int light, int overlay,
				int colour) {
			super.preRender(pose, e, model, buffers, buffer, again, partial, light, overlay, colour);
			if (!again) {
				pose.scale(EclipseToadEntity.MODEL_SCALE, EclipseToadEntity.MODEL_SCALE, EclipseToadEntity.MODEL_SCALE);
			}
		}

		@Override
		protected float getDeathMaxRotation(EclipseToadEntity e) {
			return 0;
		}

		@Override
		public int getPackedOverlay(EclipseToadEntity e, float u, float partial) {
			return OverlayTexture.NO_OVERLAY; // 33 blocks flashing red at every hit is too much
		}

		@Override
		public boolean shouldRender(EclipseToadEntity e, Frustum frustum, double x, double y, double z) {
			return !e.hiding() && e.distanceToSqr(x, y, z) < 200 * 200;
		}

		@Override
		public void render(EclipseToadEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			if (e.hiding() || e.act() == EclipseToadEntity.Act.WAKE && e.tickCount < 8) {
				return; // still blending into the buried pose
			}
			light = LightTexture.pack(Math.max(LightTexture.block(light), 13), LightTexture.sky(light)); // the glow of the Maw's cracks: never a black shape in the dark
			super.render(e, yaw, partial, pose, buffers, light);
			EclipseToadIk.State s = EclipseToadIk.state(e);
			if (s.tongue != null) {
				tongue(e, s.tongueOld.lerp(s.tongue, partial).subtract(e.getPosition(partial)), partial, pose, buffers, light);
			}
		}

		/** A square rope of wet flesh from the back of its mouth, thickest there, with a fat pad on the end. */
		private static void tongue(EclipseToadEntity e, Vec3 tip, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			Vec3 f = e.facing(), root = f.scale(2).add(0, 5.2, 0), along = tip.subtract(root), side = along.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(along).normalize();
			VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH));
			int n = Math.max(3, (int) (along.length() / 1.5));
			Vec3 last = root;
			for (int i = 1; i <= n; i++) {
				float k = i / (float) n, wave = Mth.sin(k * Mth.PI);
				Vec3 at = root.add(along.scale(k)).add(up.scale(wave * (0.35 * Mth.sin((e.tickCount + partial) * 1.1f + k * 9) - along.length() * 0.02)));
				tube(v, pose, last, at, side, up, Mth.lerp(k - 1f / n, 1.5f, 0.6f), Mth.lerp(k, 1.5f, 0.6f), light);
				last = at;
			}
			Vec3 d = along.normalize();
			tube(v, pose, last.subtract(d.scale(0.5)), last.add(d.scale(0.7)), side, up, 1.05f, 1.15f, light);
		}

		private static void tube(VertexConsumer v, PoseStack pose, Vec3 a, Vec3 b, Vec3 side, Vec3 up, float wa, float wb, int light) {
			float len = (float) a.distanceTo(b) / 2;
			for (int q = 0; q < 4; q++) {
				Vec3 n = q == 0 ? up : q == 1 ? side : q == 2 ? up.scale(-1) : side.scale(-1), t = q % 2 == 0 ? side : up;
				quad(v, pose, n, light, a.add(n.scale(wa)).add(t.scale(wa)), a.add(n.scale(wa)).subtract(t.scale(wa)), b.add(n.scale(wb)).subtract(t.scale(wb)), b.add(n.scale(wb)).add(t.scale(wb)), len);
			}
			Vec3 n = b.subtract(a).normalize();
			quad(v, pose, n, light, b.add(side.scale(wb)).add(up.scale(wb)), b.add(side.scale(wb)).subtract(up.scale(wb)), b.subtract(side.scale(wb)).subtract(up.scale(wb)),
					b.subtract(side.scale(wb)).add(up.scale(wb)), 1);
		}

		private static void quad(VertexConsumer v, PoseStack pose, Vec3 n, int light, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float len) {
			Vec3[] p = { a, b, c, d };
			float[] us = { 0, 1, 1, 0 }, vs = { 0, 0, len, len };
			for (int i = 0; i < 4; i++) {
				v.addVertex(pose.last(), (float) p[i].x, (float) p[i].y, (float) p[i].z).setColor(255, 170, 165, 255).setUv(us[i], vs[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
			}
		}
	}
}
