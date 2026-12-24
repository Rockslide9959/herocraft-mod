package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.entity.TidalWallEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11: the Mk XIII Leviathan's Tidal Wall: a curling wave drawn with the game's own flowing water, foam along the crest. */
public class TidalWallRenderer extends EntityRenderer<TidalWallEntity> {
	private static final int COLUMNS = 9;
	/** The wave's outline from the back foot over the crest to the curl: forward (blocks), height (share), foam 0..1. */
	private static final float[][] PROFILE = { { -1.9f, 0.0f, 0f }, { -1.1f, 0.35f, 0f }, { -0.5f, 0.72f, 0f }, { 0.1f, 0.95f, 0.3f }, { 0.7f, 1.0f, 1f },
			{ 1.15f, 0.88f, 1f }, { 1.2f, 0.74f, 0.7f }, { 0.75f, 0.6f, 0.2f }, { 0.55f, 0.35f, 0f }, { 0.8f, 0.0f, 0.5f } };

	public TidalWallRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(TidalWallEntity wall, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = wall.tickCount + partialTick;
		float rise = Mth.clamp(age / 5f, 0f, 1f);
		rise = 1f - (1f - rise) * (1f - rise);
		TextureAtlasSprite water = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
				.apply(ResourceLocation.withDefaultNamespace("block/water_flow"));
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-wall.getYRot())); // +z = forward
		PoseStack.Pose last = pose.last();
		float half = (float) TidalWallEntity.WIDTH / 2f, w = (float) TidalWallEntity.WIDTH / COLUMNS;
		for (int c = 0; c < COLUMNS; c++) {
			float x0 = -half + c * w, x1 = x0 + w;
			for (int i = 0; i + 1 < PROFILE.length; i++) {
				float v0 = i % 2 == 0 ? 0f : 0.5f, v1 = v0 + 0.5f;
				vertex(vc, last, x0, PROFILE[i], rise, age, water.getU(0f), water.getV(v0), light);
				vertex(vc, last, x1, PROFILE[i], rise, age, water.getU(0.5f), water.getV(v0), light);
				vertex(vc, last, x1, PROFILE[i + 1], rise, age, water.getU(0.5f), water.getV(v1), light);
				vertex(vc, last, x0, PROFILE[i + 1], rise, age, water.getU(0f), water.getV(v1), light);
			}
		}
		pose.popPose();
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float[] at, float rise, float age, float u, float v, int light) {
		float edge = Mth.clamp((float) (TidalWallEntity.WIDTH / 2 - Math.abs(x)) / 1.5f, 0f, 1f); // lower at both ends
		float h = (float) TidalWallEntity.HEIGHT * at[1] * rise * (0.55f + 0.45f * edge) * (1f + 0.07f * Mth.sin(age * 0.7f + x * 1.7f));
		float foam = at[2];
		vc.addVertex(pose, x, h, at[0] + 0.12f * Mth.sin(age * 0.5f + x)).setColor(Mth.lerp(foam, 0.2f, 0.92f), Mth.lerp(foam, 0.5f, 0.97f), 1f, Mth.lerp(foam, 0.86f, 0.95f))
				.setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0f, 1f, 0f);
	}

	@Override
	public ResourceLocation getTextureLocation(TidalWallEntity wall) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
