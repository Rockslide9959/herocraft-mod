package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.data.TonyStarkState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) the unified Iron Man kit, client side: the Energy Shield bubble round every player who has it up (the shared
 * {@code ForceBubbleRenderer}, arc-reactor cyan, cracking and reddening as its durability runs down; fainter for the wearer in first
 * person).
 */
public final class IronManArmouryClient {
	private IronManArmouryClient() {
	}

	public static void init() {
		WorldRenderEvents.AFTER_ENTITIES.register(IronManArmouryClient::render);
	}

	private static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		PoseStack pose = context.matrixStack();
		MultiBufferSource buffers = context.consumers();
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		for (Player player : mc.level.players()) {
			String suit = com.projecthero.mod.ironman.suit.SuitParts.suitId(player);
			ArmourySpec.Spec spec = ArmourySpec.of(suit);
			if (spec == null || spec.shieldMax() <= 0f) {
				continue;
			}
			TonyStarkState state = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
			if (!IronManArmoury.shieldUpSynced(state, suit)) {
				continue;
			}
			float integrity = IronManArmoury.shieldSynced(state, suit) / spec.shieldMax();
			boolean self = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
			com.projecthero.mod.client.shield.ForceBubbleRenderer.draw(pose, buffers, context.camera().getPosition(),
					player.getPosition(partial).add(0, player.getBbHeight() * 0.5, 0), IronManArmoury.shieldStyle(suit),
					player.tickCount + partial, 1f, self, integrity);
		}
	}
}
