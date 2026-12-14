package com.projecthero.mod.client.dinocharge;

import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.data.RangerState;
import com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen;
import com.projecthero.mod.dinocharge.trial.ResonancePayloads;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: the Dino Charge client side -- the five Rangers' suits ({@link RangerLayer}), their poses, the Zord Strike and
 * Vivix renderers, the floating Energem over an altar, and the Resonance minigame screen. v0.18.7: its own power (no longer a
 * Miraculous client kit): the morph pose and light, the HUD ({@link RangerHud}), the rideable Zords and the Megazord.
 */
public final class RangerClient {
	private RangerClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new RangerLayer(playerRenderer));
			}
		});
		EntityRendererRegistry.register(DinoChargeEntities.ZORD_STRIKE, ZordStrikeRenderer::new);
		EntityRendererRegistry.register(DinoChargeEntities.VIVIX, VivixRenderer::new);
		BlockEntityRenderers.register(DinoTempleWorldgen.ALTAR_BE, EnergemAltarRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(ResonancePayloads.Open.TYPE, (payload, context) -> context.client().execute(() -> ResonanceScreen.open(payload)));
		HudRenderCallback.EVENT.register(RangerHud::render);
		ClientTickEvents.END_CLIENT_TICK.register(RangerClient::fxTick);
		ZordClient.initialize();
	}

	/** From HumanoidModelMixin (setupAnim TAIL): the morph pose, then the moves. */
	public static void applyPose(Player player, HumanoidModel<?> model) {
		RangerState s = Rangers.peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		if (s.transformed && s.animId == RangerState.ANIM_TRANSFORM) {
			com.projecthero.mod.client.miraculous.MiraculousPose.applyAt(player, model, s.formChangeAt);
		}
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
		ZordClient.riderPose(player, model);
	}

	/** While the suit shows, worn armour and the second skin layer are hidden. */
	public static boolean hidesSkinOverlay(Player player) {
		return Rangers.hasPower(player) && RangerRender.cover(player, 0f) > 0f;
	}

	/** The morph light (the Miraculous swirl in the Energem colour) and the power-down burst. */
	private static void fxTick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused()) {
			return;
		}
		long now = mc.level.getGameTime();
		for (Player p : mc.level.players()) {
			if (p.distanceToSqr(mc.player) > 64 * 64 || p.isInvisible()) {
				continue;
			}
			RangerState s = Rangers.peek(p);
			var e = Rangers.energem(p);
			if (s == null || e == null || s.formChangeAt <= 0L) {
				continue;
			}
			long age = now - s.formChangeAt;
			if (s.transformed && s.animId == RangerState.ANIM_TRANSFORM && age >= 0 && age <= Rangers.MORPH_TICKS) {
				com.projecthero.mod.client.miraculous.MiraculousFx.swirl(mc.level, p, e.glow(), age, Rangers.MORPH_TICKS, Rangers.FLASH_TICK);
			} else if (!s.transformed && s.animId == RangerState.ANIM_DETRANSFORM && age >= 0 && age <= 2) {
				com.projecthero.mod.client.miraculous.MiraculousFx.burst(mc.level, p, e.glow(), age == 0 ? 40 : 12, true);
			}
		}
	}
}
