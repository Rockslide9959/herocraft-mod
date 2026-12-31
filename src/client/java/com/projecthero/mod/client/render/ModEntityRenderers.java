package com.projecthero.mod.client.render;

import com.projecthero.mod.entity.ModEntityTypes;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class ModEntityRenderers {
	private ModEntityRenderers() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(ModEntityTypes.MJOLNIR, MjolnirEntityRenderer::new);
		// v0.14.19: the thrown, tumbling Stormbreaker
		EntityRendererRegistry.register(ModEntityTypes.STORMBREAKER, StormbreakerEntityRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.maxsteel.entity.MaxSteelEntityTypes.STEEL,
				com.projecthero.mod.client.maxsteel.SteelRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_FORM,
				com.projecthero.mod.client.titanshifter.TitanFormRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_CORPSE,
				com.projecthero.mod.client.titanshifter.TitanCorpseRenderer::new);
		// v0.16.7 (user): the Beast Titan's boulders and debris
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_ROCK,
				com.projecthero.mod.client.titanshifter.TitanRockRenderer::new);
		// v0.16.7 (user, Titan fixes): severed limbs, and the Crystal Wall's columns
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_LIMB_CHUNK,
				com.projecthero.mod.client.titanshifter.TitanLimbChunkRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_CRYSTAL_WALL,
				com.projecthero.mod.client.titanshifter.TitanCrystalWallRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.hulk.entity.HulkEntities.BOULDER,
				com.projecthero.mod.client.hulk.HulkBoulderRenderer::new);
		// v0.16.4: the Gamma origin -- the Hulk in the mind's mirror, and the body left kneeling in the world
		EntityRendererRegistry.register(com.projecthero.mod.hulk.entity.HulkEntities.MIRROR_HULK,
				com.projecthero.mod.client.hulk.MirrorHulkRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.hulk.entity.HulkEntities.MIND_BODY,
				com.projecthero.mod.client.hulk.HulkMindBodyRenderer::new);
		// v0.15.3: the Gladiator Hulk's thrown axe and hammer
		EntityRendererRegistry.register(com.projecthero.mod.hulk.gladiator.GladiatorEntities.THROWN_AXE,
				ctx -> new com.projecthero.mod.client.hulk.GladiatorWeaponRenderer<>(ctx,
						() -> com.projecthero.mod.hulk.gladiator.GladiatorItems.AXE, 45.0f));
		EntityRendererRegistry.register(com.projecthero.mod.hulk.gladiator.GladiatorEntities.THROWN_HAMMER,
				ctx -> new com.projecthero.mod.client.hulk.GladiatorWeaponRenderer<>(ctx,
						() -> com.projecthero.mod.hulk.gladiator.GladiatorItems.HAMMER, 30.0f));
		EntityRendererRegistry.register(com.projecthero.mod.titanshifter.entity.TitanShifterEntities.TITAN_LIGHTNING,
				com.projecthero.mod.client.titanshifter.TitanLightningRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.maxsteel.entity.MaxSteelEntityTypes.TURBO_BOLT,
				TurboBoltRenderer::new);
		// v0.14.2: the Turbo Cannon discharge beam
		EntityRendererRegistry.register(com.projecthero.mod.maxsteel.entity.MaxSteelEntityTypes.TURBO_CANNON_BEAM,
				TurboCannonBeamRenderer::new);
		// v0.14.3: every Green Lantern hard-light model that is not made of blocks
		EntityRendererRegistry.register(com.projecthero.mod.greenlantern.entity.GreenLanternEntityTypes.HARD_LIGHT_CONSTRUCT,
				com.projecthero.mod.client.greenlantern.HardLightConstructRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.IMPACT_WEB,
				com.projecthero.mod.client.spider.ImpactWebRenderer::new);
		// v0.16.1: tightropes / web walls / woven webs, and blocks thrown by Grab & Hurl
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.WEB_STRUCTURE,
				com.projecthero.mod.client.spider.WebStructureRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.THROWN_BLOCK,
				com.projecthero.mod.client.spider.ThrownBlockRenderer::new);
		// v0.16.2: the Trip Mine flies as a web glob too
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.TRIP_MINE_SHOT, ctx ->
				new com.projecthero.mod.client.spider.WebShotRenderer(ctx));
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.WEB_SHOT,
				com.projecthero.mod.client.spider.WebShotRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.WEB_BOMB,
				com.projecthero.mod.client.spider.WebBombRenderer::new);
		// v0.16.1: the Web Cocoon ball -- the Web Shot glob model
		EntityRendererRegistry.register(com.projecthero.mod.spider.entity.SpiderEntityTypes.WEB_COCOON,
				com.projecthero.mod.client.spider.WebShotRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.SYMBIOTE,
				com.projecthero.mod.client.symbiote.SymbioteEntityRenderer::new);
		// v0.13.19: the Symbiote Spike projectile and the living tendril
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.SPIKE,
				com.projecthero.mod.client.symbiote.SymbioteSpikeRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.TENDRIL,
				com.projecthero.mod.client.symbiote.SymbioteTendrilRenderer::new);
		// v0.18.11: the mind trial -- the body left kneeling, the dark copy, the tendrils (drawn by TrialScene)
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.TRIAL_BODY,
				com.projecthero.mod.client.symbiote.trial.TrialBodyRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.SHADOW_SELF,
				com.projecthero.mod.client.symbiote.trial.ShadowSelfRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.GRIP,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.behemoth.entity.BehemothEntityTypes.ABYSSAL_BEHEMOTH,
				com.projecthero.mod.client.behemoth.BehemothRenderer::new);
		// Renders as a spinning, full-bright, over-scaled fire charge -- exactly how vanilla itself renders
		// a Ghast's own fireball (ThrownItemRenderer(ctx, 3.0f, true)), just bigger.
		EntityRendererRegistry.register(com.projecthero.mod.behemoth.entity.BehemothEntityTypes.BEHEMOTH_FIREBALL,
				ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 4.5f, true));
		EntityRendererRegistry.register(com.projecthero.mod.oathbreaker.entity.OathbreakerEntityTypes.OATHBREAKER,
				com.projecthero.mod.client.oathbreaker.OathbreakerRenderer::new);
		// v0.13.18 Darkseid Raid
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.DARKSEID,
				com.projecthero.mod.client.darkseid.DarkseidRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.PARADEMON,
				com.projecthero.mod.client.darkseid.ParademonRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.MOTHER_BOX,
				com.projecthero.mod.client.darkseid.MotherBoxRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.BOOM_TUBE,
				com.projecthero.mod.client.darkseid.BoomTubeRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.BOOM_TUBE_PORTAL,
				com.projecthero.mod.client.darkseid.BoomTubePortalRenderer::new); // v0.17.1
		EntityRendererRegistry.register(com.projecthero.mod.stormbreaker.BifrostEntities.BEAM,
				com.projecthero.mod.client.thor.BifrostBeamRenderer::new); // v0.17.1
		EntityRendererRegistry.register(com.projecthero.mod.stormbreaker.BifrostEntities.MARK,
				com.projecthero.mod.client.thor.BifrostMarkRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.OMEGA_BEAM,
				com.projecthero.mod.client.darkseid.EnergyTrailRenderer::new);
		EntityRendererRegistry.register(com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.PARADEMON_BOLT,
				com.projecthero.mod.client.darkseid.EnergyTrailRenderer::new);
		// Moon Knight Phase 3: the Crescent Dart (R)
		EntityRendererRegistry.register(com.projecthero.mod.moonknight.entity.MoonKnightEntities.CRESCENT_DART,
				com.projecthero.mod.client.moonknight.CrescentDartRenderer::new);
	}
}
