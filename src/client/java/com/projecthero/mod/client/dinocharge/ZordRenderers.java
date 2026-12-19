package com.projecthero.mod.client.dinocharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.omnitrix.alien.jetray.RecalFx;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the rideable Zords and the Megazord through GeckoLib (rigs by {@code scratchpad/gen_dino_zords_v0187.js}, 16 px = 1
 * block, glowmask = the Energem-coloured lights). The Para's sonic beam and the Megazord's roar beam are drawn here too, and hide
 * while their rider is in a beam clash ({@link BeamClashClient#hides}).
 */
public final class ZordRenderers {
	private ZordRenderers() {
	}

	private static ResourceLocation geo(String id) {
		return ProjectHeroMod.id("geo/dinocharge/" + id + ".geo.json");
	}

	private static ResourceLocation tex(String id) {
		return ProjectHeroMod.id("textures/entity/dinocharge/" + id + ".png");
	}

	private static ResourceLocation anim(String id) {
		return ProjectHeroMod.id("animations/dinocharge/" + id + ".animation.json");
	}

	static int rgb(Energem e) {
		int c = e.glow() & 0xFFFFFF;
		return c;
	}

	// ---------------------------------------------------------------- Zords

	public static final class ZordModel extends GeoModel<ZordEntity> {
		@Override
		public ResourceLocation getModelResource(ZordEntity z) {
			return geo(ZordEntity.modelId(z.kind()));
		}

		@Override
		public ResourceLocation getTextureResource(ZordEntity z) {
			return tex(ZordEntity.modelId(z.kind()));
		}

		@Override
		public ResourceLocation getAnimationResource(ZordEntity z) {
			return anim(ZordEntity.modelId(z.kind()));
		}
	}

	public static final class ZordRenderer extends GeoEntityRenderer<ZordEntity> {
		public ZordRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new ZordModel());
			this.shadowRadius = 2.2f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		public boolean shouldRender(ZordEntity e, Frustum f, double x, double y, double z) {
			return true;
		}

		@Override
		protected float getDeathMaxRotation(ZordEntity animatable) {
			return 0f;
		}

		@Override
		public void render(ZordEntity z, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			super.render(z, yaw, partial, pose, buffers, light);
			// the Para's Sonic Screech
			if (z.kind() == Kind.PARA && z.beamUntil() >= z.level().getGameTime()) {
				Entity rider = z.getFirstPassenger();
				if (rider != null && !BeamClashClient.hides(rider)) {
					Vec3 m = z.mouth().subtract(z.position());
					Vec3 dir = rider.getViewVector(partial);
					float flicker = 0.8f + 0.2f * Mth.sin((z.tickCount + partial) * 1.7f);
					RecalFx.beam(pose, buffers, m, m.add(dir.scale(24)), 1.1f, 0xFFFFFF, 0xB8C4E0, flicker);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the Megazord

	public static final class MegazordModel extends GeoModel<MegazordEntity> {
		@Override
		public ResourceLocation getModelResource(MegazordEntity m) {
			return geo("dino_megazord");
		}

		@Override
		public ResourceLocation getTextureResource(MegazordEntity m) {
			return tex("dino_megazord");
		}

		@Override
		public ResourceLocation getAnimationResource(MegazordEntity m) {
			return anim("dino_megazord");
		}
	}

	public static final class MegazordRenderer extends GeoEntityRenderer<MegazordEntity> {
		public MegazordRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new MegazordModel());
			this.shadowRadius = 4.0f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
			addRenderLayer(new MegazordArmLayer(this)); // v0.18.8: the formation's two arm Zords
		}

		@Override
		public boolean shouldRender(MegazordEntity e, Frustum f, double x, double y, double z) {
			return !ZordCamera.hideMech(e); // v0.18.8: not while a wall has pulled your camera into it
		}

		@Override
		protected float getDeathMaxRotation(MegazordEntity animatable) {
			return 0f;
		}

		@Override
		public void render(MegazordEntity mz, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			if (!ZordCamera.hideMech(mz)) { // v0.18.8: vanilla draws your own vehicle whatever shouldRender says (the beams still show)
				super.render(mz, yaw, partial, pose, buffers, light);
			}
			if (mz.hasFlag(MegazordEntity.FLAG_BEAM)) {
				Entity pilot = mz.getControllingPassenger();
				if (pilot == null || !BeamClashClient.hides(pilot)) {
					Vec3 o = mz.beamOrigin().subtract(mz.position());
					Vec3 dir = pilot != null ? pilot.getViewVector(partial) : mz.beamDir();
					float flicker = 0.85f + 0.15f * Mth.sin((mz.tickCount + partial) * 2.1f);
					RecalFx.beam(pose, buffers, o, o.add(dir.scale(40)), 2.4f, 0xFFF2C0, 0xFF3A20, flicker);
				}
			}
			if (mz.hasFlag(MegazordEntity.FLAG_FINAL)) {
				// the sword's Energem glow
				Vec3 tip = mz.swordTip().subtract(mz.position());
				Vec3 hilt = mz.local(-3.6, 9, 1).subtract(mz.position()); // v0.18.7 review: the right hand
				float k = 0.6f + 0.4f * Mth.sin((mz.tickCount + partial) * 0.8f);
				RecalFx.beam(pose, buffers, hilt, tip, 1.6f, 0xFFFFFF, 0xFFD040, k);
			}
		}
	}

	/** True while the local player is in the Megazord (the camera pulls back). */
	public static boolean inMegazord() {
		var p = Minecraft.getInstance().player;
		return p != null && p.getVehicle() instanceof MegazordEntity;
	}
}
