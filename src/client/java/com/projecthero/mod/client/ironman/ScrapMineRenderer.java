package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.ScrapMineEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.17.7 (user): the Mk I's Scrap Mine ({@link ScrapMineEntity}) -- a heavy (iron) pressure plate with a scrap-iron charge
 * bolted on top (a little iron block, a chain stub) and a small red light that blinks once it is armed. Drawn from vanilla
 * block models, so it needs no textures of its own.
 */
public class ScrapMineRenderer extends EntityRenderer<ScrapMineEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");

	public ScrapMineRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.25f;
	}

	@Override
	public void render(ScrapMineEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		var blocks = Minecraft.getInstance().getBlockRenderer();
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		// the plate: 0.6 wide
		pose.pushPose();
		pose.scale(0.6f, 0.6f, 0.6f);
		pose.translate(-0.5, 0.0, -0.5);
		blocks.renderSingleBlock(Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		// the charge on top: a squat iron lump
		pose.pushPose();
		pose.translate(0.0, 0.04, 0.0);
		pose.scale(0.26f, 0.12f, 0.26f);
		pose.translate(-0.5, 0.0, -0.5);
		blocks.renderSingleBlock(Blocks.IRON_BLOCK.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		// the light: dark until armed, then blinking red (full bright)
		boolean on = e.armed() && (e.tickCount % 20) < 6;
		pose.pushPose();
		pose.translate(0.0, 0.16, 0.0);
		pose.scale(0.07f, 0.06f, 0.07f);
		pose.translate(-0.5, 0.0, -0.5);
		blocks.renderSingleBlock((on ? Blocks.REDSTONE_BLOCK : Blocks.BLACKSTONE).defaultBlockState(), pose, buffers,
				on ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		pose.popPose();
		super.render(e, entityYaw, partialTick, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(ScrapMineEntity e) {
		return FALLBACK;
	}
}
