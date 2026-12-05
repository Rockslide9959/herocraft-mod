package com.projecthero.mod.client.arthur;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.client.render.FlowingCapeLayer;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Arthur Pendragon: the client side, called once from {@code ProjectHeroModClient}: the knight's suit and cape, the HUD (mana
 * Meter, the 13 Seals), the beams (Excalibur, Rhongomyniad) and Excalibur's Invisible Air look (the item property
 * {@code projecthero:invisible_air}, 1 while its holder has the wind up: the model swaps to the shimmering wind blade). Every move goes
 * through the ability slots; H stays the power selector and N does nothing for him. The suited first-person arm is
 * {@code ArthurFirstPersonArmMixin}.
 */
public final class ArthurClient {
	private ArthurClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new ArthurSuitLayer(playerRenderer));
			}
		});
		FlowingCapeLayer.register(ArthurCapeLayer::new);
		HudRenderCallback.EVENT.register(ArthurHud::render);
		WorldRenderEvents.AFTER_ENTITIES.register(ArthurBeamRenderer::render);
		BlockRenderLayerMap.INSTANCE.putBlock(ArthurItems.SWORD_IN_STONE, RenderType.cutout());
		ItemProperties.register(ArthurItems.EXCALIBUR, ProjectHeroMod.id("invisible_air"),
				(stack, level, entity, seed) -> entity instanceof Player p && Arthur.invisibleAir(p) ? 1f : 0f);
	}
}
