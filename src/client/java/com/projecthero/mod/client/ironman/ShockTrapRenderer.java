package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.ShockTrapEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.18.11 (user): the Mk V's Shock Trap ({@link ShockTrapEntity}) as its owner and squad see it -- a flat black disc with four prongs and
 * a red eye that lights up once it is armed. Nobody else's game is ever told it exists.
 */
public class ShockTrapRenderer extends EntityRenderer<ShockTrapEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");

	public ShockTrapRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(ShockTrapEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		// two crossed squares read as an eight-sided disc
		box(pose, buffers, Blocks.NETHERITE_BLOCK, 0f, 0f, 0.4f, 0.05f, light);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(45f));
		box(pose, buffers, Blocks.NETHERITE_BLOCK, 0f, 0f, 0.4f, 0.048f, light);
		pose.popPose();
		for (int i = 0; i < 4; i++) {
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(i * 90f + 45f));
			box(pose, buffers, Blocks.IRON_BLOCK, 0.2f, 0f, 0.06f, 0.09f, light);
			pose.popPose();
		}
		boolean armed = e.armed();
		boolean bright = armed && (e.tickCount % 30) < 20;
		box(pose, buffers, armed ? Blocks.REDSTONE_BLOCK : Blocks.BLACKSTONE, 0f, 0.05f, 0.13f, 0.03f, bright ? 0xF000F0 : light);
		pose.popPose();
		super.render(e, entityYaw, partialTick, pose, buffers, light);
	}

	private static void box(PoseStack pose, MultiBufferSource buffers, Block block, float x, float y, float wide, float tall, int light) {
		pose.pushPose();
		pose.translate(x, y, 0.0);
		pose.scale(wide, tall, wide);
		pose.translate(-0.5, 0.0, -0.5);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(ShockTrapEntity e) {
		return FALLBACK;
	}
}
