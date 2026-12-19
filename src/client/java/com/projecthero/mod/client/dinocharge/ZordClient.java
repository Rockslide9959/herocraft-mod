package com.projecthero.mod.client.dinocharge;

import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.player.Player;

/** v0.18.7: the rideable Zords' and the Megazord's client side (renderers, rider pose). */
public final class ZordClient {
	private ZordClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(DinoChargeEntities.ZORD, ZordRenderers.ZordRenderer::new);
		EntityRendererRegistry.register(DinoChargeEntities.MEGAZORD, ZordRenderers.MegazordRenderer::new);
		ZordCamera.initialize(); // v0.18.8 the chase camera
	}

	/** A Ranger riding a Zord sits upright with the hands forward on the controls; on the Megazord's shoulders they brace. */
	public static void riderPose(Player player, HumanoidModel<?> model) {
		if (player.getVehicle() instanceof ZordEntity) {
			model.rightArm.xRot = -0.95f;
			model.leftArm.xRot = -0.95f;
			model.rightArm.yRot = -0.15f;
			model.leftArm.yRot = 0.15f;
			model.rightArm.zRot = 0f;
			model.leftArm.zRot = 0f;
		} else if (player.getVehicle() instanceof MegazordEntity mz) {
			if (mz.isPilot(player)) {
				model.rightArm.xRot = -1.1f;
				model.leftArm.xRot = -1.1f;
			} else {
				model.rightArm.xRot = -0.4f;
				model.leftArm.xRot = -0.4f;
				model.rightArm.zRot = 0.35f;
				model.leftArm.zRot = -0.35f;
			}
		}
	}
}
