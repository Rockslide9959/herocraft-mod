package com.projecthero.mod.client.space.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mob.DustLurkerEntity;
import com.projecthero.mod.space.mob.HollowEntity;
import com.projecthero.mod.space.mob.SpaceHostile;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Moon update: the Lost Astronaut, Dust Lurker and Hollow on {@link MoonMobModel}, with the space mobs' full-bright glow layer.
 * The Hollow is drawn tall; a Dust Lurker is drawn {@linkplain DustLurkerEntity#sink sunk} into the ground with a powder mound round it.
 */
public class MoonMobRenderer extends MobRenderer<SpaceHostile, MoonMobModel> {
	private static final float TALL = 1.22f;

	private final ResourceLocation skin;
	private final BlockRenderDispatcher blocks;

	public MoonMobRenderer(EntityRendererProvider.Context ctx, String name) {
		super(ctx, new MoonMobModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		this.skin = ProjectHeroMod.id("textures/entity/space/" + name + ".png");
		this.blocks = ctx.getBlockRenderDispatcher();
		addLayer(new SpaceMobRenderer.GlowLayer<>(this, ProjectHeroMod.id("textures/entity/space/" + name + "_glow.png")));
	}

	@Override
	public void render(SpaceHostile e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		if (!(e instanceof DustLurkerEntity lurker)) {
			super.render(e, yaw, partialTick, pose, buffers, light);
			return;
		}
		float sink = Mth.lerp(partialTick, lurker.oldSink, lurker.sink);
		shadowRadius = sink > 0.3f ? 0f : 0.5f;
		pose.pushPose();
		pose.translate(0, -sink, 0);
		super.render(e, yaw, partialTick, pose, buffers, light);
		pose.popPose();
		float k = Mth.clamp(sink / 0.7f, 0f, 1f);
		if (k > 0.01f) {
			pose.pushPose();
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, lurker.yBodyRotO, lurker.yBodyRot)));
			float breath = 1f + 0.04f * Mth.sin((e.tickCount + partialTick) * 0.12f);
			mound(pose, buffers, light, 1.3f * k, 0.11f * k * breath, 12f);
			mound(pose, buffers, light, 0.95f * k, 0.21f * k * breath, 40f);
			pose.popPose();
		}
	}

	/** A flat slab of powder, {@code size} across and {@code height} tall, turned {@code turn} degrees. */
	private void mound(PoseStack pose, MultiBufferSource buffers, int light, float size, float height, float turn) {
		pose.pushPose();
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(turn));
		pose.scale(size, height, size);
		pose.translate(-0.5, 0, -0.5);
		blocks.renderSingleBlock(SpaceBlocks.MOON_POWDER.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	@Override
	protected void scale(SpaceHostile e, PoseStack pose, float partialTick) {
		float s = 0.9375f * (e instanceof HollowEntity ? TALL : 1f);
		pose.scale(e instanceof HollowEntity ? s * 0.92f : s, s, e instanceof HollowEntity ? s * 0.92f : s); // tall and gaunt
	}

	@Override
	public ResourceLocation getTextureLocation(SpaceHostile e) {
		return skin;
	}
}
