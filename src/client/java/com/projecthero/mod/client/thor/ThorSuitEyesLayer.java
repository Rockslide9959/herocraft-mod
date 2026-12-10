package com.projecthero.mod.client.thor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.thorarmor.ThorArmor;
import com.projecthero.mod.thorarmor.ThorArmorItems;
import com.projecthero.mod.thorarmor.ThorSuit;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.3: the Infinity War suit's glowing eyes ("Thor (Infinity War, Charged)" on PlanetMinecraft has light-blue lightning eyes).
 * The suit clears Thor's own face so the wearer's face shows (like the Classic suit), so the eyes are drawn here instead: a 64x64
 * texture holding only the skin's eye texels ({@code textures/entity/thor_infinity_war_eyes.png}, built by
 * {@code scratchpad/v0183/thor_suits/make_thor_suits.js}) over the wearer's own head in the vanilla eyes render type -- full bright and
 * additive, like a spider's or an Enderman's eyes, so they glow at night and in caves. They come on with the helmet's part of the suit
 * clock (and go with it on H).
 */
public final class ThorSuitEyesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation EYES = ProjectHeroMod.id("textures/entity/thor_infinity_war_eyes.png");

	public ThorSuitEyesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new ThorSuitEyesLayer(playerRenderer));
			}
		});
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (ThorArmorItems.CHESTPLATE == null || player.isInvisible()
				|| !player.getItemBySlot(EquipmentSlot.CHEST).is(ThorArmorItems.CHESTPLATE)
				|| !ThorSuit.of(player).glowingEyes() || !getParentModel().head.visible) {
			return;
		}
		if (com.projecthero.mod.hero.power.p15.InvisibilityLightHandlers.hideArmor(player)) {
			return;
		}
		if (ThorSuitReveal.progress(player, ThorArmor.PART_HELMET,
				Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) <= 0f) {
			return;
		}
		getParentModel().head.render(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF000F0, OverlayTexture.NO_OVERLAY);
	}
}
