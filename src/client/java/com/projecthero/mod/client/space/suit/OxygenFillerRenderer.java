package com.projecthero.mod.client.space.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.filler.OxygenFillerBlock;
import com.projecthero.mod.space.filler.OxygenFillerBlockEntity;
import com.projecthero.mod.space.item.OxygenTankItem;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: the Oxygen Filler's moving parts: the tanks standing in it, a lamp over each (amber filling, green full), the fan and the
 * pump rod on top, the store's needle and its sight glass. The mesh is in block pixels from the block's top centre, y down, front -z.
 */
public class OxygenFillerRenderer implements BlockEntityRenderer<OxygenFillerBlockEntity> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/oxygen_filler.png");
	private static final int GREEN = 0xFF6BF27C, AMBER = 0xFFFFB84A, OFF = 0xFF3A4046;
	/** Where the needle, the fan and the pump rod turn and slide (pixels), and the tanks' spacing. Same numbers as filler.js. */
	private static final float DIAL_X = -4.5f, DIAL_Y = 3.5f, FAN_X = -2.5f, FAN_Z = 4f, TANK_X = -5.1f, TANK_STEP = 3.4f;
	private static SpaceGearMesh mesh;

	public OxygenFillerRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public void render(OxygenFillerBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (mesh == null) {
			mesh = new SpaceGearMesh("oxygen_filler");
		}
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		float spin = Mth.lerp(partial, be.spinO, be.spin), needle = Mth.lerp(partial, be.needleO, be.needle);
		pose.pushPose();
		pose.translate(0.5f, 1f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(180f - be.getBlockState().getValue(OxygenFillerBlock.FACING).toYRot()));
		pose.scale(-1f, -1f, 1f);
		float sight = -1f; // the tank being filled, or the store once all are full
		for (int i = 0; i < OxygenFillerBlockEntity.TANKS; i++) {
			ItemStack tank = be.getItem(i);
			pose.pushPose();
			pose.translate((TANK_X + i * TANK_STEP) / 16f, 0f, 0f);
			if (!tank.isEmpty()) {
				mesh.render("tank/solid", pose, out, light);
			}
			if (sight < 0f && !tank.isEmpty() && OxygenTankItem.charge(tank) < OxygenTankItem.CAPACITY) {
				sight = OxygenTankItem.charge(tank) / (float) OxygenTankItem.CAPACITY;
			}
			int lamp = tank.isEmpty() ? OFF : OxygenTankItem.charge(tank) >= OxygenTankItem.CAPACITY ? GREEN : AMBER;
			mesh.render("lamp/solid", pose, out, tank.isEmpty() ? light : LightTexture.FULL_BRIGHT, lamp);
			pose.popPose();
		}
		pose.pushPose();
		pose.translate(FAN_X / 16f, 0f, FAN_Z / 16f);
		pose.mulPose(Axis.YP.rotation(spin));
		mesh.render("fan/solid", pose, out, light);
		pose.popPose();
		pose.pushPose();
		pose.translate(0f, Mth.sin(spin * 0.6f) * 0.8f / 16f, 0f);
		mesh.render("rod/solid", pose, out, light);
		pose.popPose();
		pose.pushPose();
		pose.translate(DIAL_X / 16f, DIAL_Y / 16f, 0f);
		pose.mulPose(Axis.ZP.rotationDegrees(-120f + 240f * Math.min(1f, needle + be.speed * 0.15f) + (be.speed > 0.1f ? Mth.sin(spin * 5f) * 2f : 0f)));
		mesh.render("needle/solid", pose, out, LightTexture.FULL_BRIGHT);
		pose.popPose();
		if (sight < 0f) {
			sight = needle;
		}
		if (sight > 0.005f) {
			// the sight glass fills from the left
			pose.pushPose();
			pose.translate(-0.5f / 16f, 0f, 0f);
			pose.scale(sight, 1f, 1f);
			mesh.render("sight/solid", pose, out, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
		pose.popPose();
	}
}
