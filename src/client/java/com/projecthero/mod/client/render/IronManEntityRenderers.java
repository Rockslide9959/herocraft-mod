package com.projecthero.mod.client.render;

import com.projecthero.mod.ironman.entity.IronManEntityTypes;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class IronManEntityRenderers {
	private IronManEntityRenderers() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(IronManEntityTypes.SUIT_PART, IronManSuitPartRenderer::new);
		EntityRendererRegistry.register(IronManEntityTypes.MISSILE, IronManMissileRenderer::new);
		// v0.17.7 round 2 (user): the Mk IV Underwater Missile (a torpedo, drawn like the suit missiles) + the Hydro movement / boost client
		EntityRendererRegistry.register(IronManEntityTypes.HYDRO_TORPEDO, IronManMissileRenderer::new);
		com.projecthero.mod.client.ironman.IronManMk4HydroClient.initialize();
		com.projecthero.mod.client.ironman.IronManMk7Client.initialize(); // v0.17.7 (user): Mk VII Afterburner + module right-click
		com.projecthero.mod.client.ironman.IronManMk6Client.initialize(); // v0.17.7 (user): the Mk VI Flight Boost + Overcharge look
		com.projecthero.mod.client.flight.FlightBoostClient.initialize(); // v0.18.2: the one flight boost, every flight
		com.projecthero.mod.client.ironman.IronManSpaceClient.initialize(); // v0.17.7 (user): Mk VIII Supernova aura, drone, cannon orb
		// v0.14.21: the Mark VII delivery pod + the Mark V suitcase model / layer
		EntityRendererRegistry.register(IronManEntityTypes.DELIVERY_POD,
				com.projecthero.mod.client.ironman.IronManDeliveryPodRenderer::new);
		com.projecthero.mod.client.ironman.IronManPortableClient.initialize(); // v0.16.7 (user) Era II portable forms
		// v0.16.1: the Hulkbuster Rocket Fist in flight
		EntityRendererRegistry.register(IronManEntityTypes.HULKBUSTER_DEBRIS, com.projecthero.mod.client.ironman.HulkbusterDebrisRenderer::new);
		// v0.16.7 (user) Era II: the Hulkbuster I drop crate
		EntityRendererRegistry.register(IronManEntityTypes.HULKBUSTER_CRATE, com.projecthero.mod.client.ironman.HulkbusterCrateRenderer::new);
		EntityRendererRegistry.register(IronManEntityTypes.VERONICA_CRATE, com.projecthero.mod.client.ironman.hulkbuster2.VeronicaCrateRenderer::new);
		// v0.16.7 (user) Veronica: the Hulkbuster's Replacement Pod / mid-air build pod, its plates, part damage FX
		EntityRendererRegistry.register(IronManEntityTypes.HULKBUSTER_POD, com.projecthero.mod.client.ironman.HulkbusterPodRenderer::new);
		com.projecthero.mod.client.ironman.HulkbusterVeronicaClient.initialize();
		com.projecthero.mod.client.gui.HulkbusterHealthHud.initialize(); // v0.18.11: when its suit was hit and which part broke
		com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.initialize(); // v0.18.11: the pod swapping a part of the worn suit
		// v0.15.11: the hammer / wrench / carried piece of a hand-built suit-up
		com.projecthero.mod.client.ironman.IronManManualSuitUpLayer.initialize();
		// v0.17.7 (user) Mk II: the Image Reproducer's gold holograms and the Jet Skates on the boots
		EntityRendererRegistry.register(IronManEntityTypes.HOLO_DECOY, com.projecthero.mod.client.ironman.IronManHoloDecoyRenderer::new);
		EntityRendererRegistry.register(IronManEntityTypes.SENTRY_BODY, net.minecraft.client.renderer.entity.NoopRenderer::new); // v0.18.11: never sent to a client
		com.projecthero.mod.client.ironman.IronManMk2SkatesLayer.initialize();
		com.projecthero.mod.client.ironman.IronManFlapsLayer.initialize(); // v0.18.12 (user): flaps with repulsors in flight
		com.projecthero.mod.client.ironman.ShoulderMinigunLayer.initialize(); // v0.17.7 (user): the Mk 7 Shoulder Miniguns
	}
}
