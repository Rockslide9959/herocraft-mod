package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.DepthChargeEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.18.11 (user): the Mk IV's Depth Charge ({@link DepthChargeEntity}) -- a barrel on its side between three dark steel bands, a red
 * light on each end blinking faster as the fuse runs down. Drawn from vanilla block models, like the Scrap Mine.
 */
public class DepthChargeRenderer extends EntityRenderer<DepthChargeEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");

	public DepthChargeRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.35f;
	}

	@Override
	public void render(DepthChargeEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		float fuse = e.fuse(partialTick);
		pose.pushPose();
		pose.translate(0.0, 0.35, 0.0);
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, e.rollO, e.roll)));
		pose.mulPose(Axis.ZP.rotationDegrees(90f));
		// the last moment before it goes it strains against its bands
		float swell = 1f + 0.18f * (float) Math.pow(fuse, 10);
		pose.scale(swell, swell, swell);
		box(pose, buffers, Blocks.BARREL, 0f, 0.58f, 0.78f, light);
		for (int i = -1; i <= 1; i++) {
			box(pose, buffers, Blocks.NETHERITE_BLOCK, i * 0.28f, 0.64f, 0.08f, light);
		}
		int left = (int) ((1f - fuse) * 50f);
		boolean on = left % (left > 24 ? 10 : left > 10 ? 5 : 2) < (left > 24 ? 4 : left > 10 ? 2 : 1);
		for (int end = -1; end <= 1; end += 2) {
			box(pose, buffers, on ? Blocks.REDSTONE_BLOCK : Blocks.BLACKSTONE, end * 0.41f, 0.16f, 0.06f, on ? 0xF000F0 : light);
		}
		pose.popPose();
		super.render(e, entityYaw, partialTick, pose, buffers, light);
	}

	/** A block squeezed to {@code wide} x {@code tall}, centred {@code y} up the barrel's axis. */
	private static void box(PoseStack pose, MultiBufferSource buffers, Block block, float y, float wide, float tall, int light) {
		pose.pushPose();
		pose.translate(0.0, y, 0.0);
		pose.scale(wide, tall, wide);
		pose.translate(-0.5, -0.5, -0.5);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(DepthChargeEntity e) {
		return FALLBACK;
	}
}
