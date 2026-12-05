package com.projecthero.mod.client.dinocharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.dinocharge.DinoChargeItems;
import com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlock;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: the Energem floating, turning and bobbing over a ready altar (gone while dark or taken). */
public class EnergemAltarRenderer implements BlockEntityRenderer<EnergemAltarBlockEntity> {
	public EnergemAltarRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public void render(EnergemAltarBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		BlockState state = be.getBlockState();
		if (!(state.getBlock() instanceof EnergemAltarBlock) || state.getValue(EnergemAltarBlock.PHASE) != EnergemAltarBlock.READY || be.getLevel() == null) {
			return;
		}
		float t = be.getLevel().getGameTime() + partial;
		ItemStack gem = new ItemStack(DinoChargeItems.energemOf(DinoTempleWorldgen.rangerOf(state)));
		pose.pushPose();
		pose.translate(0.5, 1.45 + Math.sin(t * 0.08) * 0.08, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(t * 2.5f));
		pose.scale(0.7f, 0.7f, 0.7f);
		Minecraft.getInstance().getItemRenderer().renderStatic(gem, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose,
				buffers, be.getLevel(), 0);
		pose.popPose();
	}
}
