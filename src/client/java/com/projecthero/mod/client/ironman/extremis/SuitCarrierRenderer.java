package com.projecthero.mod.client.ironman.extremis;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManSuitReveal;
import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterCarried;
import com.projecthero.mod.client.ironman.nano.NanoCarried;
import com.projecthero.mod.ironman.extremis.SuitCarrierEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/** v0.18.11 Extremis: draws a {@link SuitCarrierEntity}: the suit flowing into its unit and out again and the unit in flight, or the Hulkbuster's pieces. */
public final class SuitCarrierRenderer extends EntityRenderer<SuitCarrierEntity> {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** When each piece goes and is gone, 0 = the suit is whole, 1 = it is all in the unit: from the far ends towards the chest. */
	private static final float[][] GOES = { { 0f, 0.4f }, { 0.5f, 1f }, { 0.25f, 0.7f }, { 0f, 0.45f } };
	private static ArmorStand stand;

	public SuitCarrierRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public boolean shouldRender(SuitCarrierEntity e, Frustum frustum, double x, double y, double z) {
		return e.big() || super.shouldRender(e, frustum, x, y, z); // (its pieces are all over the sky)
	}

	@Override
	public void render(SuitCarrierEntity e, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if (e.big()) {
			HulkbusterCarried.draw(e, partial, pose, buffers, light);
			return;
		}
		int phase = e.phase();
		boolean stands = phase != SuitCarrierEntity.FLY && phase != SuitCarrierEntity.WAIT;
		float whole = e.suit(e.level().getGameTime() + partial);
		float yaw = stands ? e.facing() : Mth.rotLerp(partial, e.yRotO, e.getYRot());
		pose.pushPose();
		if (phase == SuitCarrierEntity.WAIT) {
			pose.translate(0, Math.sin((e.tickCount + partial) * 0.08) * 0.06, 0);
		}
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		if (stands && whole > 0f) {
			suit(e, whole, partial, pose, buffers, light);
		}
		if (whole < 1f) {
			float day = Mth.clamp(e.level().getMaxLocalRawBrightness(BlockPos.containing(e.position())) / 15f, 0.25f, 1f);
			NanoCarried.unit(e.suitId(), pose, buffers.getBuffer(RenderType.debugQuads()), day, Mth.clamp((whole - 0.5f) * 2f, 0f, 1f));
		}
		pose.popPose();
	}

	/** {@code pose} at the unit's place on the chest, turned the suit's way. */
	private static void suit(SuitCarrierEntity e, float whole, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if (stand == null || stand.level() != e.level()) {
			stand = new ArmorStand(e.level(), 0, 0, 0);
			stand.setInvisible(true); // only the armour shows
			stand.setNoBasePlate(true);
			stand.setShowArms(true);
			stand.setNoGravity(true);
		}
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		pose.pushPose();
		pose.translate(0, -SuitCarrierEntity.UNIT_UP, -SuitCarrierEntity.UNIT_AHEAD);
		try {
			for (int i = 0; i < 4; i++) {
				float build = 1f - Mth.clamp((1f - whole - GOES[i][0]) / (GOES[i][1] - GOES[i][0]), 0f, 1f);
				if (build <= 0f) {
					continue;
				}
				for (int k = 0; k < 4; k++) {
					stand.setItemSlot(SLOTS[k], k == i ? e.piece(i) : ItemStack.EMPTY);
				}
				IronManSuitReveal.standBuild = build < 1f ? build : -1f;
				dispatcher.render(stand, 0.0, 0.0, 0.0, 0f, partial, pose, buffers, light);
			}
		} finally {
			IronManSuitReveal.standBuild = -1f;
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
	}

	/** A world was left. */
	public static void clear() {
		stand = null;
	}

	@Override
	public ResourceLocation getTextureLocation(SuitCarrierEntity e) {
		return ProjectHeroMod.id("textures/item/repulsor.png");
	}
}
