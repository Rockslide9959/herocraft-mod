package com.projecthero.mod.client.dinocharge;

import com.projecthero.mod.client.miraculous.KwamiClientKit;
import com.projecthero.mod.client.miraculous.MiraculousClient;
import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen;
import com.projecthero.mod.dinocharge.trial.ResonancePayloads;
import com.projecthero.mod.miraculous.Kwami;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: the Dino Charge client side -- the five Rangers' suits ({@link RangerLayer}), their poses, the Zord Strike and
 * Vivix renderers, the floating Energem over an altar, and the Resonance minigame screen.
 */
public final class RangerClient implements KwamiClientKit {
	private RangerClient() {
	}

	public static void initialize() {
		RangerClient kit = new RangerClient();
		for (Kwami k : Kwami.values()) {
			if (k.ranger()) {
				MiraculousClient.register(k, kit);
			}
		}
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new RangerLayer(playerRenderer));
			}
		});
		EntityRendererRegistry.register(DinoChargeEntities.ZORD_STRIKE, ZordStrikeRenderer::new);
		EntityRendererRegistry.register(DinoChargeEntities.VIVIX, VivixRenderer::new);
		BlockEntityRenderers.register(DinoTempleWorldgen.ALTAR_BE, EnergemAltarRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(ResonancePayloads.Open.TYPE, (payload, context) -> context.client().execute(() -> ResonanceScreen.open(payload)));
	}

	@Override
	public void applyPose(Player player, HumanoidModel<?> model) {
		float cover = RangerRender.cover(player, 0f);
		if (model instanceof PlayerModel<?> pm && cover > 0f) {
			// the suit covers the whole body: the wearer's second layer goes as it builds, their body once it is all on
			pm.hat.visible = false;
			pm.jacket.visible = false;
			pm.leftSleeve.visible = false;
			pm.rightSleeve.visible = false;
			pm.leftPants.visible = false;
			pm.rightPants.visible = false;
			if (cover >= 0.999f) {
				pm.head.visible = false;
				pm.body.visible = false;
				pm.leftArm.visible = false;
				pm.rightArm.visible = false;
				pm.leftLeg.visible = false;
				pm.rightLeg.visible = false;
			}
		}
		RangerPose.apply(player, model);
	}

	/** While the suit shows, worn armour and the second skin layer are hidden. */
	@Override
	public boolean hidesSkinOverlay(Player player) {
		return RangerRender.cover(player, 0f) > 0f;
	}
}
