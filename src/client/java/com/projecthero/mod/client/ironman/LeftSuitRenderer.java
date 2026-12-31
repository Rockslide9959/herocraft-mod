package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.entity.LeftSuitEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

/** v0.18.11 (user): the case, chest unit or pieces left where their owner died ({@link LeftSuitEntity}): the item, standing on the ground, twice the usual size. */
public class LeftSuitRenderer extends EntityRenderer<LeftSuitEntity> {
	private final ItemRenderer items;

	public LeftSuitRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.items = context.getItemRenderer();
		this.shadowRadius = 0.3f;
	}

	@Override
	public void render(LeftSuitEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		pose.scale(2f, 2f, 2f);
		pose.translate(0, 0.12, 0);
		items.renderStatic(e.shown(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
		pose.popPose();
		super.render(e, yaw, partialTick, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(LeftSuitEntity e) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
