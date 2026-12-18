package com.projecthero.mod.client.gambit;

import com.projecthero.mod.gambit.entity.GambitEntities;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2 Gambit: the client side, called once from {@code ProjectHeroModClient}. The poses come in through the {@code Gambit*Mixin}s. */
public final class GambitClient {
	private GambitClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer player) {
				helper.register(new GambitSuitLayer(player));
				helper.register(new GambitPropsLayer(player));
			}
		});
		EntityRendererRegistry.register(GambitEntities.CARD, GambitRenderers.Card::new);
		EntityRendererRegistry.register(GambitEntities.ITEM, GambitRenderers.Item::new);
		EntityRendererRegistry.register(GambitEntities.BLOCK, GambitRenderers.Block::new);
		HudRenderCallback.EVENT.register(GambitHud::render);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GambitSuitLayer.clearAll());
	}

	/** From {@code GambitArmMixin}: the sleeve and the props on the first-person arm. */
	public static void firstPersonArm(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
			net.minecraft.client.player.AbstractClientPlayer p, net.minecraft.client.model.geom.ModelPart arm, boolean right) {
		GambitSuitLayer.renderArm(pose, buffers, light, p, arm, right);
		GambitPropsLayer.inHand(pose, buffers, light, p, arm, right, net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
	}

	/** The Royal Flush hanging in front of the first-person view. */
	public static void firstPersonRoyal(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
			net.minecraft.client.player.AbstractClientPlayer p, float partial) {
		com.projecthero.mod.gambit.data.GambitState s = com.projecthero.mod.gambit.Gambit.peek(p);
		if (s != null && s.hasPower && s.move == com.projecthero.mod.gambit.data.GambitState.ROYAL && !GambitPose.holding(s)) {
			pose.pushPose();
			pose.translate(0f, 0.08f, 0f);
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f));
			pose.scale(-1f, 1f, 1f); // keep the Ten on his left
			GambitPropsLayer.royal(pose, buffers, GambitPose.age(p, s, partial), 1.25f, 0.8f);
			pose.popPose();
		}
	}
}
