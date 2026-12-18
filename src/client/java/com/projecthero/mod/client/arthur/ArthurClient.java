package com.projecthero.mod.client.arthur;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.arthur.network.ArthurActionPayload;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Arthur Pendragon: the client side, called once from {@code ProjectHeroModClient}: the HUD (mana Meter, the 13 Seals), the
 * beams (Excalibur, Rhongomyniad) and Excalibur's Invisible Air look (the item property {@code projecthero:invisible_air}, 1 while its
 * holder has the wind up: the model swaps to the shimmering wind blade). Every move goes through the ability slots.
 *
 * <p>v0.18.5: the Arthur Pendragon form -- plain H transforms him and back ({@link #pressH}; Shift+H still opens the power wheel):
 * his skin and the transform ({@link ArthurFormRender}, the skin swap and the first-person arm are {@code ArthurFirstPersonArmMixin})
 * and the long navy waist cloth ({@link ArthurWaistClothLayer}). They replace the v0.18.2 painted suit and cape.
 */
public final class ArthurClient {
	private ArthurClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new ArthurFormRender(playerRenderer));
				helper.register(new ArthurWaistClothLayer(playerRenderer));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ArthurWaistClothLayer.clearAll());
		HudRenderCallback.EVENT.register(ArthurHud::render);
		StoneTrialClient.initialize(); // v0.18.7: the Trial of the Stone
		WorldRenderEvents.AFTER_ENTITIES.register(ArthurBeamRenderer::render);
		BlockRenderLayerMap.INSTANCE.putBlock(ArthurItems.SWORD_IN_STONE, RenderType.cutout());
		ExcaliburRender.initialize(); // v0.18.5: the 3D sword, its GUI icon and the 5% wind blade
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(ArthurItems.LADY_HAND, LadyHandRenderer::new); // v0.18.7
		ItemProperties.register(ArthurItems.EXCALIBUR, ProjectHeroMod.id("invisible_air"),
				(stack, level, entity, seed) -> entity instanceof Player p && Arthur.invisibleAir(p) ? 1f : 0f);
	}

	/** v0.18.5: plain H belongs to him (into the form / out of it). */
	public static boolean ownsH(LocalPlayer player) {
		return Arthur.hasPower(player);
	}

	public static void pressH() {
		ClientPlayNetworking.send(new ArthurActionPayload(ArthurActionPayload.Action.TOGGLE_FORM));
	}

	/** v0.18.7 (user: "toggle the Arthur armour by pressing N"): plain N belongs to him too (the uniform on / off). */
	public static boolean ownsN(LocalPlayer player) {
		return Arthur.hasPower(player);
	}

	public static void pressN() {
		ClientPlayNetworking.send(new ArthurActionPayload(ArthurActionPayload.Action.TOGGLE_UNIFORM));
	}
}
