package com.projecthero.mod.client.adamwarlock;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;
import com.projecthero.mod.adamwarlock.network.AdamWarlockActionPayload;
import com.projecthero.mod.client.render.FlowingCapeLayer;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * v0.18.2 Adam Warlock: the client side, called once from {@code ProjectHeroModClient}: the suit layer, the cocoon, the cape, the HUD,
 * the portal / blast effects ({@link AdamWarlockFx}, v0.18.7),
 * the Soul Gem Beam, the double-tap-Space flight request (sent from {@code ProjectHeroModClient.handleDoubleJump}) and Cosmic
 * Awareness' outlines (asked by {@code EntityGlowMixin}, the viewer's own view only). The suited first-person arm is
 * {@code AdamWarlockFirstPersonArmMixin}.
 */
public final class AdamWarlockClient {
	private AdamWarlockClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new AdamWarlockGoldTintLayer(playerRenderer)); // his own head, tinted gold, under the suit
				helper.register(new AdamWarlockSuitLayer(playerRenderer));
				helper.register(new AdamWarlockCocoonLayer(playerRenderer));
			}
		});
		FlowingCapeLayer.register(AdamWarlockCapeLayer::new);
		HudRenderCallback.EVENT.register(AdamWarlockHud::render);
		WorldRenderEvents.AFTER_ENTITIES.register(AdamWarlockBeamRenderer::render);
		AdamWarlockFx.initialize(); // v0.18.7: the portals, the Quantum Blast bolt and its impact
		WorldRenderEvents.AFTER_ENTITIES.register(AdamWarlockFx::render);
	}

	/** Double-tap Space in the air as Adam Warlock: take off / land (the server re-checks). */
	public static boolean wantsFlightToggle(LocalPlayer player) {
		return player != null && AdamWarlock.hasPower(player) && !AdamWarlock.cocooned(player)
				&& (!player.onGround() || AdamWarlock.isFlying(player));
	}

	public static void toggleFlight() {
		ClientPlayNetworking.send(new AdamWarlockActionPayload(AdamWarlockActionPayload.TOGGLE_FLIGHT));
	}

	/** Cosmic Awareness: while it runs, every living thing within 48 of the viewer is outlined for the viewer alone. */
	public static boolean awarenessOutlines(LocalPlayer viewer, Entity e) {
		if (!(e instanceof LivingEntity) || e instanceof ArmorStand || !e.isAlive() || !AdamWarlock.aware(viewer)) {
			return false;
		}
		return e.distanceToSqr(viewer) <= AdamWarlockConfig.AWARE_RADIUS * AdamWarlockConfig.AWARE_RADIUS;
	}
}
