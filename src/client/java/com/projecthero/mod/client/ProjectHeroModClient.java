package com.projecthero.mod.client;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.gui.AbilityHud;
import com.projecthero.mod.client.gui.PowerWheelScreen;
import com.projecthero.mod.client.gui.ThorHud;
import com.projecthero.mod.client.render.ModEntityRenderers;
import com.projecthero.mod.client.sound.ThorFlightSoundInstance;
import com.projecthero.mod.item.MjolnirTooltip;
import com.projecthero.mod.network.AbilityInputPayload;
import com.projecthero.mod.network.ThorActionPayload;
import com.projecthero.mod.power.ThorPowers;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public class ProjectHeroModClient implements ClientModInitializer {
	private static final int DOUBLE_JUMP_WINDOW_TICKS = 7;

	/** Per-slot key-down edge state, for sending RELEASE on key-up (needed by HOLD/channel abilities). */
	private static final boolean[] slotWasDown = new boolean[6];

	private static boolean wasFlying = false;
	private static boolean wasViltrumiteFlying = false;
	private static boolean wasKryptonianFlying = false; // v0.17.7 the Kryptonian flight wind loop
	private static boolean jumpWasDown = false;
	private static int ticksSinceJumpPress = Integer.MAX_VALUE;
	private static boolean powerSelectWasDown = false;
	private static boolean powerInfoWasDown = false;
	private static boolean squadMenuWasDown = false;
	private static boolean flightModeWasDown = false;

	/** Green Lantern construct wheel: C (ability slot 6) held this many ticks so far, not shifted. */
	private static int glConstructHeldTicks = 0;
	private static boolean glWheelOpenedThisHold = false;
	/**
	 * v0.17.1 (user: "fix it so that i need to let go of C for another C input to be valid"): set when the hold opens the
	 * Construct Menu; C does nothing -- no new hold, no tap (so no C construct), no press sent -- until the physical key is up.
	 */
	private static boolean glAwaitCRelease = false;
	/** v0.14.3: Shift+N went down as a Green Lantern -- the release must tell the server to stop taking the ring off. */
	private static boolean glRingRemoveHeld = false;

	/** Ability-1 (R) tap vs hold while a firearm is held: tap = reload, hold = open the Arsenal wheel. */
	private static int firearmAbilityOneHeld = -1;
	private static boolean firearmAbilityOneSentPress = false;
	private static final int FIREARM_RELOAD_TAP_TICKS = 8;

	/** Super Strength charged punch: attack key held this many ticks (not while aimed at a block). v0.14.5: 1 s. */
	public static final int CHARGED_PUNCH_HOLD_TICKS = com.projecthero.mod.hero.power.p01.SuperStrengthHandlers.CHARGED_HOLD_TICKS;
	private static int chargedPunchHold = 0;
	private static boolean chargedPunchWasCharging = false;

	/** Super Strength Power Leap: X held this many ticks = maximum charge. Mirrors the server. */
	public static final int LEAP_MAX_CHARGE_TICKS = 50;
	private static int leapChargeHold = 0;
	private static boolean leapWasCharging = false;

	/** 0..1 progress toward the charged punch being ready, for the ability HUD. */
	public static float chargedPunchProgress() {
		return Math.min(1.0f, chargedPunchHold / (float) CHARGED_PUNCH_HOLD_TICKS);
	}

	/** true once the charged punch has been held long enough to throw on release. */
	public static boolean chargedPunchReady() {
		return chargedPunchHold >= CHARGED_PUNCH_HOLD_TICKS;
	}

	/** 0..1 Power Leap charge, for the ability HUD (0 when X is not held). */
	public static float leapChargeProgress() {
		return Math.min(1.0f, leapChargeHold / (float) LEAP_MAX_CHARGE_TICKS);
	}

	@Override
	public void onInitializeClient() {
		ModKeyBindings.initialize();
		com.projecthero.mod.client.sound.SoundLayers.initialize(); // v0.18.2: events that play two or three vanilla sounds together
		// v0.15.16: Punisher gun animation caches are per-world (entity ids)
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			com.projecthero.mod.client.punisher.GunAnim.clear();
			com.projecthero.mod.client.punisher.PunisherGunPose.clear();
		});
		ModEntityRenderers.initialize();
		com.projecthero.mod.client.thor.WeaponComboPose.init(); // v0.14.20: Mjolnir / Stormbreaker combo swings
		// v0.13.22: mutation move animations + per-batch client registration (poses, overlays, renderers)
		com.projecthero.mod.client.mutation.MutationPoseLibrary.init();
		com.projecthero.mod.client.mutation.RevampClientA.init();
		com.projecthero.mod.client.mutation.RevampClientB.init();
		com.projecthero.mod.client.mutation.RevampClientC.init();
		com.projecthero.mod.client.mutation.RevampClientD.init();
		com.projecthero.mod.client.mutation.RevampClientE.init();
		// v0.16.6: the Power Ring item's Lantern emblem glows full-bright
		com.projecthero.mod.client.render.RingItemModels.init();
		// v0.14.5 power reworks
		com.projecthero.mod.client.mutation.v0145.LaserVisionClientV0145.init();
		com.projecthero.mod.client.mutation.v0145.SuperStrengthClientV0145.init();
		com.projecthero.mod.client.mutation.v0145.SuperRegenerationClientV0145.init();
		com.projecthero.mod.client.mutation.v0145.SuperSpeedClientV0145.init();

		MjolnirTooltip.expandKeyHeld = Screen::hasShiftDown;
		com.projecthero.mod.hero.guide.HeroPackGuideItem.clientOpener =
				com.projecthero.mod.client.gui.HeroPackGuideScreen::open; // v0.17.5: never throws (Guidebook crash fixes)

		HudRenderCallback.EVENT.register(ThorHud::render);
		HudRenderCallback.EVENT.register(AbilityHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.LaserReticleHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.IronManHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.SpiderHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.MaxSteelHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.FirearmHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.ScopeOverlay::render);
		// v0.16.1: the Green Lantern Sniper Rifle scope -- before the HUDs so they draw over its surround
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.GreenLanternScopeOverlay::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.PunisherHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.WolverineSurgeOverlay::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.WolverineHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.TitanShifterHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.AllMightHud::render);
		com.projecthero.mod.client.allmight.AllMightClient.initialize(); // v0.16.6: Output glow layer + the Pass On / Lend screen
		// v0.13.19: Moon Knight (Phase 1 -- lunar power, Vengeance, alter, resurrection, the six keys)
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.moonknight.MoonKnightWrapHud::render); // v0.18.11 under his HUD
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.MoonKnightHud::render);
		// Moon Knight Phases 5 + 6: radial alter picker, Scholar's Sight outlines, Moonbeam / Eye of Khonshu / resurrection FX
		com.projecthero.mod.client.moonknight.MoonKnightAltersKhonshuClient.initialize();
		// v0.14.4: the Grapple Kick's lock-on preview (ring over the target + HUD name)
		com.projecthero.mod.client.moonknight.MoonKnightKickPreviewClient.initialize();
		// Moon Knight Phase 3-4: grappling line render, Cape Glide client movement, Truncheon staff model predicate
		com.projecthero.mod.client.moonknight.MoonKnightCombatClient.initialize();
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.HulkHud::render);
		// v0.14.8: Super Soldier -- mono HUD + the thrown shield renderer
		com.projecthero.mod.client.supersoldier.SuperSoldierClient.initialize();
		// v0.14.8: the Kryptonian -- HUD, heat-vision beams, the meteor renderer
		com.projecthero.mod.client.kryptonian.KryptonianClient.initialize();
		// v0.15.13: Nova -- the uniform layer, HUD, beam / shield / well, Worldmind, the Centurion
		com.projecthero.mod.client.nova.NovaClient.initialize();
		// v0.16.5: Ghost Rider -- the skin layer + flaming skull, HUD, chain, Judgement Mark outlines, Hell Cycle, contract screen
		com.projecthero.mod.client.ghostrider.GhostRiderClient.initialize();
		// v0.17.2: Stands -- the Stand in the world (Stand users only), HUD, menu, the time stop
		com.projecthero.mod.client.stand.StandClient.initialize();
		com.projecthero.mod.client.miraculous.MiraculousClient.initialize();
		com.projecthero.mod.client.dinocharge.RangerClient.initialize(); // v0.18.7: Dino Charge, its own power
		// v0.16.7: the Quirks
		com.projecthero.mod.client.quirk.QuirkClient.initialize();
		// v0.16.5: Cyborg -- the plates layer, HUD, cannon beam / Defense Matrix, Scan outlines
		com.projecthero.mod.client.cyborg.CyborgClient.initialize();
		// v0.17.1: the Falcon -- the suit and Wing Pack layer, Redwing, the HUD, the wingsuit flight, the goggles
		com.projecthero.mod.client.falcon.FalconClient.initialize();
		// v0.18.11: Ant-Man -- the suit layer, the ants, the HUD, the afterimages, the suit's H / N keys
		com.projecthero.mod.client.antman.AntManClient.initialize();
		// v0.17.1: the shared superhero landing -- the synced pose, the first-person dip / fist, the Surfer's board
		com.projecthero.mod.client.flight.HeroLandingClient.initialize();
		// v0.17.1: the Silver Surfer -- the skin / board layer, HUD, beam / barrier / streak, statues, Cosmic Awareness
		com.projecthero.mod.client.silversurfer.SilverSurferClient.initialize();
		// v0.17.1: the Speed Force Speedster -- the HUD, the skate run, the trail, the gold lightning
		com.projecthero.mod.client.speedforce.SpeedForceClient.initialize();
		com.projecthero.mod.client.omnitrix.OmnitrixClient.initialize(); // v0.17.1: the Omnitrix
		// v0.16.5: Blue Beetle -- armour layer (wings, blade, shield), HUD, beam / bubble, drones, bonding flash
		com.projecthero.mod.client.bluebeetle.BlueBeetleClient.initialize();
		com.projecthero.mod.client.blackpanther.BlackPantherClient.initialize(); // v0.17.3
		com.projecthero.mod.client.loot.LootClient.initialize(); // v0.17.5: rarity line, Locator needle/HUD (before TooltipWrap below)
		com.projecthero.mod.client.gear.GearClient.initialize(); // v0.17.5: grapple line, gadget entities, Celestial armour glow
		com.projecthero.mod.client.alarm.AlarmClient.initialize(); // v0.17.7: alarm HUD eye, guard marks, sniper lasers, camera / laser renderers
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.ArmourLockPayload.TYPE, (payload, context) -> com.projecthero.mod.armor.TransformArmourLock.setClientLocked(payload.locked())); // v0.18.2: armour locked while transformed
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> com.projecthero.mod.armor.TransformArmourLock.setClientLocked(false));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.PowerlessArmourPayload.TYPE, (payload, context) -> com.projecthero.mod.armor.PowerlessArmour.setClientPowered(payload.powered())); // v0.18.8: powerless-only armour
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> com.projecthero.mod.armor.PowerlessArmour.setClientPowered(false));
		com.projecthero.mod.client.hideout.HideoutClient.initialize(); // v0.17.5: hideout mini-boss renderers, Cortex Shard reveal
		com.projecthero.mod.client.prison.PrisonClient.initialize(); // v0.18.7: Supervillain Prison renderers
		com.projecthero.mod.client.vaultdungeon.VaultDungeonClient.initialize(); // v0.17.5: The Vault's guards + Warden Kross (taser line)
		com.projecthero.mod.client.subpen.SubPenClient.initialize(); // v0.18.7: the Sunken Submarine Pen's crew + Commander Varga
		com.projecthero.mod.client.skyfortress.SkyFortressClient.initialize(); // v0.17.7: Sky Fortress crew, Admiral Kestrel, missiles, shield layer
		com.projecthero.mod.client.temple.TempleClient.initialize(); // v0.17.7: the Ancient Temple (temple mobs, Ankhatep, block layers)
		com.projecthero.mod.client.coraltemple.CoralTempleClient.initialize(); // v0.18.7: Coral Temple cultists, guardians, the Tide Priestess, block layers
		com.projecthero.mod.client.kree.KreeClient.initialize(); // v0.18.7: the Kree Warship (soldiers, Kal-Vorr, shield layer)
		com.projecthero.mod.client.abyssalrig.AbyssalRigClient.initialize(); // v0.18.7: the Abyssal Research Rig (divers, specimens, Doctor Benthos, torpedoes)
		com.projecthero.mod.client.leviathan.LeviathanClient.initialize(); // v0.18.7: Leviathan's Graveyard (cultists, the Bone Leviathan, spears)
		com.projecthero.mod.client.ghostgalleon.GhostGalleonClient.initialize(); // v0.18.7: Ghost Galleon pirates + captain, gate/cannon layers
		com.projecthero.mod.client.atlantis.AtlantisClient.initialize(); // v0.18.7: the Sunken Atlantean City (soldiers, Charybdis, block layers)
		com.projecthero.mod.client.hellgate.HellGateClient.initialize(); // v0.18.7: Mephisto's Hell Gate (demons, the damned, Mephisto, block layers)
		com.projecthero.mod.client.undead.UndeadClient.initialize(); // v0.17.3
		com.projecthero.mod.client.undead.UndeadKitFx.initialize(); // v0.17.3 Undead kit: the meteor / vortex / rib effects packet
		com.projecthero.mod.client.saiyan.SaiyanClient.initialize(); // HUD, the H forms, flight
		com.projecthero.mod.client.cinematic.CinematicClient.initialize(); // v0.18.5: the shared cinematic camera system
		com.projecthero.mod.client.saiyan.scene.ApeSceneFx.initialize(); // v0.18.5: the Power Ball cutscene
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.saiyan.ape.PowerBallEntity.TYPE,
				com.projecthero.mod.client.saiyan.scene.PowerBallRenderer::new); // v0.18.5: the thrown Power Ball, which can be shot down
		com.projecthero.mod.client.saiyan.ape.ApeControlClient.initialize(); // v0.18.5: the Great Ape's fight for control
		com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.initialize(); // v0.18.5: the God ritual and Blue awakening cutscenes
		com.projecthero.mod.client.saiyan.trial.VegetaTrialFx.initialize(); // v0.18.7: Vegeta, his Saiyan Blood trial cutscenes
		com.projecthero.mod.client.viltrumite.ViltrumGearClient.initialize(); // v0.18.11: Viltrumite armour and trophies
		com.projecthero.mod.client.viltrumite.ViltrumClient.initialize(); // v0.18.7: the Viltrumite invasion
		com.projecthero.mod.client.spin.SpinClient.initialize(); // v0.17.3: the Spin -- HUD, Golden Rectangle, balls, effects
		com.projecthero.mod.client.starfire.StarfireClient.initialize(); // v0.17.3: Starfire -- HUD gauge, glow overlays, eye beams, bolts, fx
		com.projecthero.mod.client.titans.TitansTogetherHud.initialize(); // v0.17.3: the Titans Together badge
		com.projecthero.mod.client.raven.RavenClient.initialize(); // v0.17.3: Raven -- HUD, aura, cloak, soul-self, debris, effects
		com.projecthero.mod.client.beastboy.BeastBoyClient.initialize(); // v0.17.3: Beast Boy -- HUD, wheel, tint, senses
		com.projecthero.mod.client.shazam.ShazamClient.initialize(); // v0.17.3: Shazam -- suit, cape, HUD, Wisdom, the Wizard
		com.projecthero.mod.client.doctorfate.DoctorFateClient.initialize(); // v0.17.3: Doctor Fate -- HUD, suit, Avatar, bargains, possession
		com.projecthero.mod.client.sentry.SentryClient.initialize(); // v0.17.5: Sentry & the Void -- suit, HUD, beam, takeover view, Shame Rooms
		com.projecthero.mod.client.vision.VisionClient.initialize(); // v0.17.3: Vision -- suit, hologram, cape, HUD, beams
		com.projecthero.mod.client.mutant.MutantAwakeningClient.initialize(); // v0.18.2: the X-Gene awakening scene
		com.projecthero.mod.client.gambit.GambitClient.initialize(); // v0.18.2: Gambit -- suit, cards, staff, HUD
		com.projecthero.mod.client.rogue.RogueClient.initialize(); // v0.18.2: Rogue -- HUD, poses
		com.projecthero.mod.client.adamwarlock.AdamWarlockClient.initialize(); // v0.18.2: Adam Warlock -- suit, cape, cocoon, HUD, beam
		com.projecthero.mod.client.asta.AstaClient.initialize(); // v0.18.7: Asta -- HUD, H wheel, tower mobs, the Devil, Devil Union, horns/wings/grimoire
		com.projecthero.mod.client.shangchi.ShangClient.initialize(); // v0.18.11: Shang-Chi -- the rings, the jacket, HUD, Ring Wheel, movement
		com.projecthero.mod.client.viltrumitepower.VpClient.initialize(); // v0.18.11: the Viltrumite power
		com.projecthero.mod.client.arthur.ArthurClient.initialize(); // v0.18.2: Arthur Pendragon -- suit, cape, HUD, beams, Invisible Air
		com.projecthero.mod.client.luffy.LuffyClient.initialize(); // v0.18.7: Luffy -- HUD, the Gear wheel, the rubber limbs, the Gear tint
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(com.projecthero.mod.crime.WatchPosts.WATCH_POST,
				net.minecraft.client.renderer.RenderType.cutout()); // v0.18.2: Village Watch Post (lantern glass)
		com.projecthero.mod.client.worthy.WorthyClient.initialize(); // v0.17.7: Thor x Super Soldier -- the lend click, the thrown lent weapon
		com.projecthero.mod.client.saiyan.kit.SpiritBombFx.initialize(); // v0.17.3: the Spirit Bomb's look and sound
		com.projecthero.mod.client.saiyan.kit.SaiyanKitClient.initialize(); // v0.17.3 Saiyan revamp: the move kit's effects and poses
		com.projecthero.mod.client.saiyan.ape.ApeClient.initialize(); // v0.18.2: the Great Ape's Mouth Blast
		com.projecthero.mod.client.beamclash.BeamClashClient.initialize(); // v0.17.3
		com.projecthero.mod.client.wardrobe.WardrobeClient.initialize(); // v0.16.5: Mannequin + Wardrobe
		com.projecthero.mod.client.thor.BifrostTravelClient.initialize(); // v0.17.7: Bifrost Travel cinematic -- axe arcs, rider screen flashes
		com.projecthero.mod.client.thoracquire.ThorAcquireClient.initialize(); // v0.17.7: crater clouds, lift cutscene, Valor bar, Star Forge, the Destroyer
		com.projecthero.mod.client.shazam.journey.JourneyClient.initialize(); // v0.17.7: Shazam journey -- illusion, train, cutscenes, prompt
		com.projecthero.mod.client.blackpanther.plane.AncestralPlaneClient.initialize(); // v0.17.7: Black Panther Ancestral Plane -- sky, ancestors, shades, cutscenes, HUD
		com.projecthero.mod.client.targetdummy.TargetDummyClient.initialize(); // v0.17.5 (user): Target Dummy numbers + readout
		com.projecthero.mod.client.backpack.BackpackClient.initialize(); // v0.17.5 (user): backpack screen, worn layer, icons, Open Backpack key
		com.projecthero.mod.client.powerarmour.PowerArmourClient.initialize(); // v0.17.5 (user): Power Armour -- voxel suit, frame, HUD, editor
		com.projecthero.mod.client.flash.FlashClient.initialize(); // v0.14.11
		com.projecthero.mod.client.speed.SpeedsterGroundStick.initialize(); // v0.17.1
		com.projecthero.mod.client.fpbody.FirstPersonBodySequences.initialize(); // v0.15.15: watch every suit-up in first person
		com.projecthero.mod.client.horde.HordeClient.initialize(); // v0.14.12
		com.projecthero.mod.client.syndicate.SyndicateRenderer.initialize(); // v0.14.25: Syndicate Bust crooks + the Kingpin
		com.projecthero.mod.client.syndicate.KingpinCaneClient.initialize(); // v0.14.31: 3D Kingpin's Cane, flat GUI icon, cane strikes
		com.projecthero.mod.client.carnage.CarnageRenderer.initialize(); // v0.14.25: Carnage, his brood, his meteor
		com.projecthero.mod.client.sentinel.SentinelRenderers.initialize(); // v0.15.1: Sentinel Drones, Sentinels, Master Mold, their beams
		com.projecthero.mod.client.ultron.UltronClient.initialize(); // v0.15.12: Ultron's robots, pylons, beams, the Ultron Core
		com.projecthero.mod.client.frostgiant.FrostGiantClient.initialize(); // v0.16.1: Frost Giants, braziers, the rift, the blizzard
		com.projecthero.mod.client.ultron.contagion.ContagionClient.initialize(); // v0.16.1: the Ultron Contagion
		com.projecthero.mod.client.galactus.GalactusClient.initialize(); // v0.16.1: Galactus: The Devourer
		com.projecthero.mod.client.galactus.GalactusCinematicClient.initialize(); // v0.17.2 Galactus raid v2: cutscenes
		com.projecthero.mod.client.doomsday.DoomsdayClient.initialize(); // v0.17.2: Doomsday
		com.projecthero.mod.client.incursion.IncursionClient.initialize(); // v0.18.11: The Incursion
		com.projecthero.mod.client.doctordoom.DoctorDoomClient.initialize(); // v0.18.7: Doctor Doom
		com.projecthero.mod.client.doomarmour.DoomArmourClient.initialize(); // v0.18.11: Doom's Armour
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.SymbioteHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.GreenLanternHud::render);
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.gui.SquadLocatorBarHud::render);
		com.projecthero.mod.client.squad.SquadKnockdownClient.initialize(); // v0.17.5: squad knockdowns (revive bar, outline, input lock)

		net.minecraft.client.gui.screens.MenuScreens.register(
				com.projecthero.mod.allmight.item.AllMightItems.LOCKER_MENU,
				com.projecthero.mod.client.gui.AllMightLockerScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(
				com.projecthero.mod.ironman.IronManBlocks.STARK_FABRICATOR_MENU,
				com.projecthero.mod.client.gui.StarkWorkbenchScreen::new); // v0.16.7 (user): the Stark Workbench screen
		net.minecraft.client.gui.screens.MenuScreens.register(
				com.projecthero.mod.ironman.IronManBlocks.SUIT_PLATFORM_MENU,
				com.projecthero.mod.client.gui.IronManSuitPlatformScreen::new);
		com.projecthero.mod.client.ironman.StarkGearClient.initialize(); // v0.15.1: Stark Gear screen + glasses layer
		com.projecthero.mod.client.hulk.GladiatorGearClient.initialize(); // v0.15.3: Gladiator Gear screen + N tap
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(
				com.projecthero.mod.ironman.IronManBlocks.SUIT_PLATFORM_BE,
				com.projecthero.mod.client.render.IronManSuitPlatformRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register( // v0.15.4: the Stark Gantry
				com.projecthero.mod.ironman.IronManBlocks.GANTRY_FLOOR_BE,
				com.projecthero.mod.client.render.StarkGantryRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.StarkGantryMenuPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(
						new com.projecthero.mod.client.gui.StarkGantryScreen(payload))));
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register( // v0.16.7 (user): the Stark Workbench holograms
				com.projecthero.mod.ironman.IronManBlocks.STARK_FABRICATOR_BE,
				ctx -> new com.projecthero.mod.client.render.StarkWorkbenchRenderer());
		// Moon Knight Phase 7: the Altar of Khonshu's scarab renderer + the ritual's white fade (receiver + overlay).
		com.projecthero.mod.client.moonknight.KhonshuTempleClient.register();
		com.projecthero.mod.client.render.IronManEntityRenderers.initialize();
		com.projecthero.mod.client.ironman.IronManDroneClient.initialize(); // v0.14.29 agent E: Remote Pilot
		com.projecthero.mod.client.ironman.IronManSentryClient.initialize(); // v0.15.9: Sentry Mode
		com.projecthero.mod.client.ironman.WolfArmorClient.initialize(); // v0.18.11: a suit on a dog
		com.projecthero.mod.client.sorter.StarkSorterClient.initialize(); // v0.14.16: Sorting Station screen + Sorter Bot renderer
		com.projecthero.mod.client.city.CityClient.initialize(); // v0.16.2 City part B: the Safe Deposit screen
		com.projecthero.mod.client.render.RaidEntityRenderers.initialize();
		com.projecthero.mod.client.render.TitanEntityRenderers.initialize();
		com.projecthero.mod.client.render.PunisherEntityRenderers.initialize();
		com.projecthero.mod.client.punisher.PunisherIntelClient.initialize(); // v0.15.18: Target Designation / Threat Assessment glow
		com.projecthero.mod.client.render.SuperheroFirstPersonArm.initialize();
		// v0.14.21 round two: Mark V blade extension clock + the worn Repulsor Boots model
		com.projecthero.mod.client.ironman.IronManBladeClient.initialize();
		com.projecthero.mod.client.ironman.IronManAssemblyClient.initialize(); // v0.14.21: self-assembly snap FX + faceplate lift
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer playerRenderer) {
				helper.register(new com.projecthero.mod.client.ironman.RepulsorBootsLayer(playerRenderer));
			}
		});
		IronManBeamClient.register();
		com.projecthero.mod.client.gui.HudFlyIn.initialize(); // v0.18.11 (user): the HUD flies in when a suit-up ends
		com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.initialize(); // v0.18.11: Mk X to XV fold the whole helmet away on H
		com.projecthero.mod.client.ironman.nano.NanoView.initialize(); // v0.18.11 (user): the Mk XII's nanotech suit-up
		com.projecthero.mod.client.ironman.nanite.NaniteFormLayer.initialize(); // v0.18.11 Era IV: formed weapons, the chest unit
		com.projecthero.mod.client.ironman.SendSuitMarker.initialize();
		com.projecthero.mod.client.waypoint.WaypointHud.initialize();
		com.projecthero.mod.client.gui.SpawnWaypointScreen.initialize();
		com.projecthero.mod.client.gui.CityMapPage.initialize(); // v0.18.11 (user): waypoints, soft waypoints and the radar
		com.projecthero.mod.client.ironman.IronManHClient.initialize(); // v0.18.11 (user): Tony Stark's H key and its fill bar
		com.projecthero.mod.client.ironman.SuitShade.initialize(); // v0.18.11 (user): a cloaked standing Mk XII hides who is behind it
		com.projecthero.mod.client.ironman.IronManMk5CPicker.initialize(); // v0.17.7 (user): Mk V / Mk VI hold-H choices
		com.projecthero.mod.client.ironman.IronManPulseBoltClient.initialize(); // v0.17.7 Mk VII round (user): the drawn Pulse Bolts
		com.projecthero.mod.client.ironman.IronManMk5CloakClient.initialize(); // v0.17.7 (user): Mk V cloak / decloak shimmer
		com.projecthero.mod.client.ironman.IronManOilRenderer.initialize(); // v0.17.7 round 3: Mk III oil puddles on the ground
		com.projecthero.mod.client.ironman.IronManTargetScanner.initialize(); // v0.14.26: Iron Man target scanner + Mark III lock
		com.projecthero.mod.client.ironman.IronManAbilityPose.initialize(); // v0.14.26: Iron Man attack animations
		com.projecthero.mod.client.ironman.IronManAbilityVisuals.initialize(); // v0.14.26: Iron Man ability models
		com.projecthero.mod.client.ironman.sneakc.EraThreeSneakVisuals.initialize(); // v0.18.11: the Sentry Age Sneak+C moves
		com.projecthero.mod.client.ironman.EraTwoSneakCFx.initialize(); // v0.18.11 (user): the Mk VI-IX Sneak+C attacks
		com.projecthero.mod.client.ironman.IronManMk9Client.initialize(); // v0.16.7 Era II: Mk IX lava swimming + lava visor
		com.projecthero.mod.client.ironman.IronManThrusterParticleClient.register(); // v0.16.7 (user): thrust / air-jet puffs
		com.projecthero.mod.client.ironman.JarvisClient.initialize(); // v0.14.29 agent F: JARVIS voice box + /jarvis
		com.projecthero.mod.client.ironman.IronManBattleDamage.initialize(); // v0.14.29 agent F: suit sparks / smoke
		VersionCheckClient.initialize(); // v0.14.22: client/server Project Hero version handshake
		com.projecthero.mod.client.spider.SpiderWebLineRenderer.initialize();
		com.projecthero.mod.client.spider.SpiderWrapRenderer.initialize(); // v0.16.1: the Web Shot cocoon
		com.projecthero.mod.client.dampener.DampenerClient.initialize(); // v0.18.11: Power Dampener and Power Cuffs
		com.projecthero.mod.client.spider.SpiderStruggleClient.initialize(); // v0.16.4: struggle out of a cocoon (alternate A / D)
		com.projecthero.mod.client.spider.SpiderTetheredClient.initialize(); // v0.18.7: webbed mid-flight by a Spider-Man: 20% slower + tugged
		com.projecthero.mod.client.spider.FirstPersonWebAnchor.initialize(); // v0.16.1: first-person web lines leave the drawn wrist
		// v0.16.1: the ledge perch (and its pose editor) was removed -- tidy away the pose files the editor wrote
		for (String f : new String[] {"projecthero_perch_pose.json", "projecthero_perch_pose_export.txt"}) {
			try {
				java.nio.file.Files.deleteIfExists(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve(f));
			} catch (Exception ignored) {
			}
		}
		com.projecthero.mod.client.spider.SpiderSenseFx.initialize(); // v0.16.1: tingle lines, projectile paths, hidden-threat shimmer
		com.projecthero.mod.client.spider.SpiderReflexClient.initialize(); // v0.16.2: Inverted Takedown + perfect dodge
		HudRenderCallback.EVENT.register(com.projecthero.mod.client.spider.SpiderMaskAnim::hud); // v0.16.2: the mask passing over the eyes
		com.projecthero.mod.client.thor.ThorLightningArcRenderer.initialize();
		com.projecthero.mod.client.thor.ThorFxRenderer.initialize(); // v0.14.4: shockwave rings, the Wrath charge, suit-up bolts
		com.projecthero.mod.client.thor.ThorKitFxRenderer.initialize(); // v0.17.7: the Cosmic revamp's moves, beams, ultimates
		com.projecthero.mod.client.thor.ThorCapeClient.initialize(); // v0.14.16: Thor's Armour's crimson cape
		com.projecthero.mod.client.firearm.BulletHoleRenderer.initialize();
		com.projecthero.mod.client.firearm.GunTracers.initialize(); // v0.15.16: tracers + impact flashes
		com.projecthero.mod.client.ParticleBatchClient.initialize(); // v0.16.7 perf: batched rings / lines / borders
		com.projecthero.mod.client.greenlantern.GreenLanternClient.initialize();
		com.projecthero.mod.client.grave.TrophyHeadClient.initialize(); // v0.14.4 trophy heads: cutout, power tint, glow
		com.projecthero.mod.client.mutation.MutationSerumClient.initialize(); // v0.16.7 serum vial / reagent flask icons, per-power tint
		// v0.17.2 Husk Horde Egg: the husk spawn egg's colours
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack, tintIndex) -> net.minecraft.util.FastColor.ARGB32
				.opaque(tintIndex == 0 ? 0x797061 : 0xE6CC94), com.projecthero.mod.item.ModItems.HUSK_HORDE_EGG);
		com.projecthero.mod.client.grave.NecroticBladeClient.initialize(); // v0.14.21: 3D blade glow, flat GUI icon, soul wisps
		com.projecthero.mod.client.firearm.GunMeshModels.initialize(); // v0.14.5 Punisher sniper drawn from the user's polygon mesh
		com.projecthero.mod.client.ArmourLockTooltip.initialize(); // v0.18.2: "no armour while transformed" on the items that give a transformation (before TooltipWrap, so it wraps)
		com.projecthero.mod.client.gui.TooltipWrap.initialize(); // v0.14.7: word-wrap every over-wide item tooltip line

		// GeckoLib armour: give every SuperheroArmorItem (Thor + the five Iron Man marks) a client-only
		// GeoRenderProvider so GeckoLib renders them with the shared crimson_vanguard model instead of
		// the vanilla armour model. See docs/ARMOR_MODELS.md.
		com.projecthero.mod.armor.SuperheroArmorItem.rendererFactory =
				consumer -> consumer.accept(new com.projecthero.mod.client.render.SuperheroArmorRenderProvider());

		// Iron Man call-armour picker (spec "changes 9"): server sends the list, we open the screen.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.IronManSuitListPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(
						new com.projecthero.mod.client.gui.IronManSuitCallScreen())));

		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SuitStatusPayload.TYPE, (payload, context) ->
				context.client().execute(() -> com.projecthero.mod.client.gui.IronManSuitCallScreen.status(context.client(), payload.rows(), payload.party()))); // v0.18.11 (user)

		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SuitMatesPayload.TYPE, (payload, context) ->
				context.client().execute(() -> com.projecthero.mod.client.gui.IronManSuitCallScreen.mates(context.client(), payload))); // v0.18.12 (user)

		// Teleportation Portal picker (v0.10.13): the 5-second Z charge finished.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.PortalPickerPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(
						new com.projecthero.mod.client.gui.PortalPickerScreen(payload.x(), payload.y(), payload.z()))));

		// Stormbreaker's Bifrost screen (v0.14.20): open on Sneak + right-click, refresh after a save / clear / failure.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.BifrostScreenPayload.TYPE,
				(payload, context) -> context.client().execute(() -> com.projecthero.mod.client.gui.BifrostScreen.receive(payload)));

		com.projecthero.mod.client.ironman.IronManArmouryClient.init(); // v0.17.7 (user): the unified kit's Energy Shield bubble
		com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView.initialize(); // v0.18.11: the Hulkbuster V2 suit-up
		com.projecthero.mod.client.ironman.ExtremisSceneFx.initialize(); // v0.18.11: the Extremis injection
		com.projecthero.mod.client.ironman.extremis.UndersheathView.initialize(); // v0.18.11: its inner suit
		com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.initialize(); // v0.18.11: the Hulkbuster I suit-up and take-off
		com.projecthero.mod.client.ironman.IronManTargetingClient.initialize(); // v0.18.12: whom the suits go for
		// Mark 7 weapon wheel ("changes 16"): server tells us to open it (empty ability string).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.IronManWeaponWheelPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					// v0.17.7 (user) the unified kit: "armoury:<suit>" opens that suit's wheel (what V uses)
					String armoury = com.projecthero.mod.ironman.ability.era1.IronManArmoury.wheelSuit(payload.ability());
					if (armoury != null) {
						context.client().setScreen(com.projecthero.mod.client.gui.IronManWeaponWheelScreen.armoury(armoury));
						return;
					}
					// v0.17.7 (user): "space:mark_vii" opens the Mk VIII Space wheel (its seven Z weapons)
					if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.isWheelPayload(payload.ability())) {
						context.client().setScreen(com.projecthero.mod.client.gui.IronManWeaponWheelScreen.space());
						return;
					}
					// v0.15.4: "mk6:mark_6" / "mk6:mark_vii" open the Mark 6 / Mark 7 arsenal wheel
					String modern = com.projecthero.mod.ironman.ability.IronManMark6.wheelSuit(payload.ability());
					context.client().setScreen(modern != null
							? com.projecthero.mod.client.gui.IronManWeaponWheelScreen.modern(modern)
							: new com.projecthero.mod.client.gui.IronManWeaponWheelScreen( // v0.14.27: "mk3" opens the Mark III wheel
									com.projecthero.mod.ironman.ability.IronManMark3.wheelSuit(payload.ability()))); // v0.14.29: "mk3:mark_4" the Mark 4's
				}));

		// Blank Blueprint picker ("changes 21"): server sends the mark list, we open the screen.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.IronManBlueprintPickerPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(
						new com.projecthero.mod.client.gui.BlankBlueprintScreen(payload.entries()))));

		// v0.14.2: the Turbo Cannon arm cannon (the old tinted-elytra wings are gone -- Turbo Flight's form has its own)
		com.projecthero.mod.client.maxsteel.MaxSteelArmCannon.initialize();
		com.projecthero.mod.client.maxsteel.MaxSteelLockOnRenderer.initialize();
		com.projecthero.mod.client.render.MaxSteelFirstPersonArm.initialize();
		com.projecthero.mod.client.wolverine.WolverineClawFx.initialize(); // v0.16.1: claw slash trails + strike sparks
		net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
				com.projecthero.mod.client.spider.ImpactWebModel.LAYER,
				com.projecthero.mod.client.spider.ImpactWebModel::createLayer);
		net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
				com.projecthero.mod.client.spider.WebShotRenderer.LAYER,
				com.projecthero.mod.client.spider.WebShotRenderer::createLayer);
		net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
				com.projecthero.mod.client.spider.WebBombRenderer.LAYER,
				com.projecthero.mod.client.spider.WebBombRenderer::createLayer);

		// Arc Reactor on the player's chest (Tony Stark power, no Iron Man chestplate) + Max Steel's
		// Turbo Blast charge orb / Turbo Cannon arm cannon (v0.14.2).
		// v0.14.4: white Symbiote eyes on infested / Symbiote Pet wolves, cats and cows
		com.projecthero.mod.client.symbiote.SymbioteSkin.registerLayers();
		com.projecthero.mod.client.symbiote.trial.TrialClient.initialize(); // v0.18.11: the Symbiote's mind trial
		com.projecthero.mod.client.symbiote.SymbioteSuitClient.initialize(); // v0.17.5: coloured suit icons + texture cache resets
		com.projecthero.mod.client.space.SpaceClient.initialize(); // v0.17.7: space travel -- skies, seamless hand-off, oxygen / nav HUD
		com.projecthero.mod.client.space.mob.SpaceMobsClient.initialize(); // v0.17.7 space phase 3: space mobs + the Ares Colossus
		com.projecthero.mod.client.space.rocket.RocketClient.initialize(); // v0.18.2: the rocket
		com.projecthero.mod.client.space.eclipsetoad.EclipseToadClient.initialize(); // v0.18.2: the Eclipse Toad
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
				(entityType, entityRenderer, registrationHelper, context) -> {
					if (entityRenderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer playerRenderer) {
						registrationHelper.register(new com.projecthero.mod.client.render.ArcReactorLayer(
								playerRenderer, context.getItemRenderer()));
						registrationHelper.register(new com.projecthero.mod.client.maxsteel.MaxSteelGearLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.render.PowerRingLayer(
								playerRenderer, context.getItemRenderer()));
						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineClawsLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineFleshLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineLegFleshLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.wolverine.WolverineSkinLayer(playerRenderer)); // v0.18.2 wounds + metal
						registrationHelper.register(new com.projecthero.mod.client.spider.SpiderSuitLayer(playerRenderer)); // v0.16.1 skin-tight suit
						registrationHelper.register(new com.projecthero.mod.client.spider.SpiderHandTrackerLayer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.symbiote.SymbioteBladeRenderer.Layer(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.symbiote.SymbioteWingsRenderer.Layer(playerRenderer)); // v0.17.5
						registrationHelper.register(new com.projecthero.mod.client.symbiote.suitup.SuitUpLayer(playerRenderer)); // v0.18.12
						registrationHelper.register(new com.projecthero.mod.client.moonknight.MoonKnightWrap(playerRenderer));
						registrationHelper.register(new com.projecthero.mod.client.moonknight.MoonKnightCapeLayer(playerRenderer));
						// v0.13.22: mutation overlays (stone skin, frost armour, glowing eyes, ...)
						registrationHelper.register(new com.projecthero.mod.client.mutation.MutationOverlayLayer(playerRenderer));
					}
				});

		// Zombie Raid: the dark-purple sky tint while a raid is happening around the player. The raid
		// bar itself is a vanilla boss bar and needs no packet.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.RaidSkyPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.gui.RaidSkyTint.accept(payload)));

		// Max Steel: Steel's directional threat warning.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.MaxSteelWarningPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.gui.MaxSteelHud.flashWarning(payload.yawToThreat())));

		// Spider-Sense: the pre-emptive directional danger warning.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderSenseWarningPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.gui.SpiderHud.flashWarning(
								payload.kind(), payload.yaw(), payload.vertical())));

		// Spider-Sense: the per-viewer red threat glow (v0.9.3). Replaces the client's whole threat set.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderSenseGlowPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					long now = context.client().level != null ? context.client().level.getGameTime() : 0L;
					com.projecthero.mod.client.spider.SpiderSenseGlowClient.accept(payload.ids(), now);
				}));

		// Titan Shifter: footfall / impact tremors near any Titan (cosmetic, applied by TitanCameraMixin).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.TitanShakePayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.titanshifter.TitanShakeClient.accept(payload.intensity(), payload.ticks())));

		// A brief camera zoom-in cue for a world event building up (currently: the Oathbreaker's summon).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.WorldEventZoomPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.oathbreaker.WorldEventZoomClient.accept(payload.amount(), payload.ticks())));

		// Titan Roar: everything within 50 blocks is outlined blue for the roaring shifter only (v0.12.43).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.TitanRoarSensePayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					long now = context.client().level != null ? context.client().level.getGameTime() : 0L;
					com.projecthero.mod.client.titanshifter.TitanRoarSenseClient.accept(payload.ids(), payload.ticks(), now);
				}));

		// v0.16.7 (user, Titan revamp): a Titan Serum was drunk -- pick (or re-forge into) a Titan.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.TitanPickerPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(
						new com.projecthero.mod.client.titanshifter.TitanPickerScreen(payload.current()))));

		com.projecthero.mod.client.gui.GrantChooserScreen.initialize(); // v0.18.7: the grant chooser (power grant titan_shifter)
		com.projecthero.mod.client.wolverine.WolverineTrackClient.initialize(); // v0.18.2: Scent Track
		com.projecthero.mod.client.wolverine.chamber.ChamberClient.initialize(); // v0.18.2: the Adamantium Chamber

		// Wolverine senses: the per-viewer orange hunter glow + the N-key sniff highlight.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.WolverineSensePayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					long now = context.client().level != null ? context.client().level.getGameTime() : 0L;
					com.projecthero.mod.client.wolverine.WolverineSenseClient.accept(payload.hunters(), payload.sniffed(),
							payload.sniffTicks(), now);
				}));

		// v0.13.4: Adamantium Execution's lock-on target -- glows red for this viewer only.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.WolverineExecutionTargetPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.wolverine.WolverineExecutionTargetClient.accept(payload.targetId())));

		// Green Lantern Ring Scan: the per-viewer hostile/passive glow (v0.11.10). Replaces the client's
		// whole scan set, same pattern as Spider-Sense above.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.GreenLanternRingScanPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					long now = context.client().level != null ? context.client().level.getGameTime() : 0L;
					com.projecthero.mod.client.greenlantern.GreenLanternRingScanClient.accept(
							payload.hostileIds(), payload.passiveIds(), now);
				}));

		// Will Trial "Are you afraid?" prompt (v0.11.11): a vanilla yes/no confirmation. v0.11.14: the
		// screen carries only the question -- answer NO (not afraid) to earn the ring, YES (afraid) cancels
		// the trial so someone else can attempt it. The answer goes straight back to the server, which
		// re-checks it against the player's own active trial -- this screen is just the UI, nothing here
		// is trusted.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.GreenLanternTrialPromptPayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(
						afraid -> {
							ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternTrialAnswerPayload(afraid));
							context.client().setScreen(null);
						},
						net.minecraft.network.chat.Component.translatable("message.projecthero.green_lantern.trial_afraid.title"),
						net.minecraft.network.chat.Component.empty()))));

		// Shift + Web Zip: the server tells the client to arm its adhesion grab intent so the zip lands
		// the player flush against the wall and the climb engine sticks with no double-tap (v0.6.21).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderClimbGrabPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					net.minecraft.client.player.LocalPlayer p = context.client().player;
					if (p != null) {
						var local = p.getAttachedOrCreate(com.projecthero.mod.attachment.ModAttachments.SPIDER_CLIMB_LOCAL);
						local.setGrabIntent(true);
						local.protectIntent(com.projecthero.mod.spider.SpiderClimb.ZIP_INTENT_GRACE); // v0.16.2: survives lift-off
					}
				}));

		// v0.12.20: fading web strands (Web Zip, Combat Mode moves) from a player's hand to a target.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderWebStrandPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.spider.SpiderStrands.accept(payload)));

		// v0.16.1: which cobwebs are his / his squad's Spider-Man's (walk through them like the server allows)
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderCobwebSyncPayload.TYPE,
				(payload, context) -> context.client().execute(() -> com.projecthero.mod.client.spider.SpiderCobwebsClient.accept(payload)));
		com.projecthero.mod.spider.SpiderCobwebs.clientExempt = (entity, pos) -> entity == net.minecraft.client.Minecraft.getInstance().player
				&& com.projecthero.mod.client.spider.SpiderCobwebsClient.contains(pos.asLong());
		// v0.16.1: the web alarm -- a stranger touched one of his webs (sound + a HUD arrow at the spot).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SpiderWebAlarmPayload.TYPE,
				(payload, context) -> context.client().execute(() -> com.projecthero.mod.client.gui.SpiderHud.webAlarm(
						new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z()))));
		// v0.16.1: a web structure is solid for its owner and his squad -- the client asks its own squad roster
		com.projecthero.mod.spider.web.WebStructures.clientMayUse = (entity, owner) -> {
			for (com.projecthero.mod.network.SquadInfoPayload.Member m : com.projecthero.mod.client.squad.SquadClient.get().members()) {
				if (m.id().equals(owner)) {
					return com.projecthero.mod.client.squad.SquadClient.get().members().stream().anyMatch(x -> x.id().equals(entity.getUUID()));
				}
			}
			return false;
		};

		// v0.13.4: crackling lightning arc segments (Lightning Beam, Chain Lightning).
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.ThorLightningArcPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.thor.ThorLightningArcClient.accept(payload)));

		// Firearms: server-accepted shot -> recoil kick; headshot -> HUD flash.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.FirearmShotPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> com.projecthero.mod.client.firearm.FirearmClient.applyKick(payload.verticalKick())));
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.FirearmHeadshotPayload.TYPE,
				(payload, context) -> context.client().execute(
						com.projecthero.mod.client.gui.FirearmHud::flashHeadshot));
		// Firearms: a shot hit a block -> drop a fading bullet-hole decal there.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.BulletHolePayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.projecthero.mod.client.firearm.BulletHoleRenderer.add(
								payload.x(), payload.y(), payload.z(), payload.face())));
		// Punisher: server asked us to open the Arsenal wheel.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.PunisherArsenalOpenPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().screen == null) {
						context.client().setScreen(new com.projecthero.mod.client.gui.ArsenalWheelScreen());
					}
				}));

		// The squad roster, pushed a few times a second while the player is in a squad.
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.network.SquadInfoPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.projecthero.mod.client.squad.SquadClient.accept(payload)));

		ClientTickEvents.END_CLIENT_TICK.register(client ->
				com.projecthero.mod.client.firearm.FirearmClient.clientTick(client));
		com.projecthero.mod.client.punisher.PunisherLockOnClient.register(); // v0.15.18: Shift+V lock-on camera
		ClientTickEvents.END_CLIENT_TICK.register(ProjectHeroModClient::handleKeyBinds);
		// v0.17.5: the Symbiote Wings fly the local player (before it moves this tick)
		ClientTickEvents.START_CLIENT_TICK.register(com.projecthero.mod.client.symbiote.SymbioteWingsClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(MagneticSenseClient::clientTick);
		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.ironman.GantryClient::tick); // v0.15.4 (was v0.15.3 PlatformFacingLock)
		ClientTickEvents.END_CLIENT_TICK.register(SonicMotionClient::clientTick);
		ClientTickEvents.END_CLIENT_TICK.register(IronManFlightFxClient::clientTick);
		IronManFlightFxClient.init(); // v0.14.21: thruster glows / jets / shock rings
		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.hulk.HulkClient::tick);
		com.projecthero.mod.client.hulk.GammaOriginClient.init(); // v0.16.4: the Gamma origin flash, energy and mind
		com.projecthero.mod.client.hulk.HulkMovesClient.init(); // v0.16.4: Super Leap without drag + the leap bar
		com.projecthero.mod.client.hulk.HulkRampageClient.init(); // v0.16.4: the rampage view, the ring minigame, the warning
		com.projecthero.mod.client.hulk.HulkMindScreen.init(); // v0.16.4: the death rampage's mind hall (after HulkRampageClient)
		com.projecthero.mod.client.hulk.HulkMindAmbience.init(); // v0.16.4: the mind's eerie drone, cave sounds, heartbeat
		com.projecthero.mod.client.hulk.HulkMorphFx.init(); // v0.16.4: the Banner -> Hulk morph's shreds, flash, glow, skins
		ClientTickEvents.END_CLIENT_TICK.register(MaxSteelFlightFxClient::clientTick);
		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.spider.SpiderInputClient::clientTick);
		com.projecthero.mod.client.spider.SpiderSuitV2Client.initialize(); // v0.16.2: Suit v2 -- Trip Mine renderer, Web Wings
		// v0.16.1: right-click swinging, Weave Mode clicks, cutting webs, tightrope balance, stuck in a stranger's web
		ClientTickEvents.START_CLIENT_TICK.register(com.projecthero.mod.client.spider.SpiderTraversalClient::startTick);
		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.spider.SpiderTraversalClient::endTick);
		com.projecthero.mod.client.spider.SpiderFreerunClient.init(); // v0.16.2: Wall Run + swing tricks (+ combo HUD)		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.symbiote.SymbioteFxClient::clientTick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> com.projecthero.mod.client.titanshifter.TitanShakeClient.tick());
		// v0.16.7 (user): Titan footsteps, in step with the walk / run / crawl clips (played here, on every client)
		ClientTickEvents.END_CLIENT_TICK.register(com.projecthero.mod.client.titanshifter.TitanFootstepsClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> com.projecthero.mod.client.oathbreaker.WorldEventZoomClient.tick());
		com.projecthero.mod.client.eyebeam.EyeBeamFx.init(); // v0.17.5: every eye beam drawn in one pass -- registered LAST so it runs after the renderers that hand beams in
	}

	private static void handleKeyBinds(Minecraft client) {
		FlightPoseHelper.clientTick(client.level);
		com.projecthero.mod.client.flight.PhysicsFlight.clientTick(client); // v0.16.2: share the Physics Flight roll

		if (client.player == null) {
			// Leaving a world must not leave a stale raid-sky tint on the next one.
			com.projecthero.mod.client.gui.RaidSkyTint.reset();
			com.projecthero.mod.client.firearm.BulletHoleRenderer.clear();
			java.util.Arrays.fill(slotWasDown, false);
			wasFlying = false;
			jumpWasDown = false;
			ticksSinceJumpPress = Integer.MAX_VALUE;
			powerSelectWasDown = false;
			powerInfoWasDown = false;
			maxSteelTransformWasDown = false;
			titanSprintWasDown = false;
			squadMenuWasDown = false;
			glConstructHeldTicks = 0;
			glWheelOpenedThisHold = false;
			glAwaitCRelease = false;
			// Leaving a world must not carry the last server's squad roster into the next one.
			com.projecthero.mod.client.squad.SquadClient.clear();
			return;
		}

		// v0.15.9: no sprint flying on Repulsor Boots -- drop a sprint carried into the take-off (new sprints are refused
		// by mixin.LivingEntityRepulsorFlightMixin), so there is no sprint speed modifier or FOV kick
		if (com.projecthero.mod.ironman.RepulsorBoots.blocksSprint(client.player) && client.player.isSprinting()) {
			client.player.setSprinting(false);
		}
		handleGreenLanternConstructWheelHold(client);
		com.projecthero.mod.client.symbiote.SymbioteKitClient.tickWheelHold(client); // v0.17.5 moveset v3: hold V = the Form wheel
		com.projecthero.mod.client.maxsteel.MaxSteelKitClient.tickWheelHold(client); // v0.17.7 Max Steel revamp: hold V = the Turbo Mode wheel
		com.projecthero.mod.client.shangchi.ShangWheelClient.tickWheelHold(client); // v0.18.11 Shang-Chi: hold V = the Ring Wheel
		com.projecthero.mod.client.cyborg.CyborgKitClient.tickWheelHold(client); // v0.17.7 Cyborg revamp: Shift + hold V = the Tool Wheel
		handleTitanSprint(client);

		boolean flyingNow = client.player.getAttachedOrElse(ModAttachments.FLYING, false);
		if (flyingNow && !wasFlying) {
			client.getSoundManager().play(new ThorFlightSoundInstance(client.player));
		}
		wasFlying = flyingNow;
		// v0.17.7 (user: Kryptonian flight sounds "linger for a bit even after the flight ends"): the wind is a loop that follows you
		// and stops the moment the flight does, instead of a long one-shot elytra sample that played on after landing
		boolean kryptonianFlyingNow = com.projecthero.mod.kryptonian.Kryptonian.isFlying(client.player);
		if (kryptonianFlyingNow && !wasKryptonianFlying) {
			client.getSoundManager().play(new ThorFlightSoundInstance(client.player, com.projecthero.mod.kryptonian.Kryptonian::isFlying, 0.3f, 1.6f));
		}
		wasKryptonianFlying = kryptonianFlyingNow;
		boolean viltrumiteFlyingNow = com.projecthero.mod.viltrumitepower.ViltrumitePower.isFlying(client.player); // v0.18.11
		if (viltrumiteFlyingNow && !wasViltrumiteFlying) {
			client.getSoundManager().play(new ThorFlightSoundInstance(client.player, com.projecthero.mod.viltrumitepower.ViltrumitePower::isFlying, 0.3f, 1.6f));
		}
		wasViltrumiteFlying = viltrumiteFlyingNow;

		if (client.screen != null) {
			// A menu opened while a slot key was held -- release any that are "down" so a channelled
			// ability (Thor's beam, a flamethrower) doesn't stay stuck on server-side.
			// v0.18.5 (user): holding the Spirit Bomb and opening the Saiyan form wheel must not let go of it (the release threw it). The key
			// stays "down" here, so closing the wheel with it still held changes nothing and letting go of it meanwhile throws it on close.
			boolean keepBomb = client.screen instanceof com.projecthero.mod.client.saiyan.SaiyanFormWheelScreen
					&& com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.busy(client.player);
			for (int i = 0; i < 6; i++) {
				if (slotWasDown[i] && keepBomb) {
					continue;
				}
				if (slotWasDown[i]) {
					slotWasDown[i] = false;
					// v0.11.2: slot 6 (C) opening the construct wheel is the one case where this cleanup
					// must NOT forward a release -- the press was already sent moments earlier, and
					// forwarding this release too would report a several-tick "hold" to the server that
					// (being under GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS, since the wheel opens
					// the instant the client-side counter reaches that same threshold, one tick before the
					// server would ever see it) reads as a short tap and deploys the selected construct
					// out from under the player the moment the wheel opens. Leaving the server's
					// ABILITY6_PRESSED entry un-removed is harmless: the next real press simply overwrites
					// it (see GreenLanternAbilityManager#handleAbilitySix).
					if (i == 5 && glWheelOpenedThisHold) {
						continue;
					}
					// v0.17.5 moveset v3: the same for V opening the Symbiote Form wheel (the server lets the press lapse)
					if (i == 4 && (com.projecthero.mod.client.symbiote.SymbioteKitClient.wheelOpenedThisHold()
							|| com.projecthero.mod.client.maxsteel.MaxSteelKitClient.wheelOpenedThisHold()
							|| com.projecthero.mod.client.shangchi.ShangWheelClient.wheelOpenedThisHold()
							|| com.projecthero.mod.client.cyborg.CyborgKitClient.wheelOpenedThisHold())) {
						continue;
					}
					ClientPlayNetworking.send(new AbilityInputPayload(i + 1, false));
				}
			}
			// v0.17.1: and a Green Lantern H binding
			if (glHKey != null) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternMenuPayload(
						com.projecthero.mod.network.GreenLanternMenuPayload.KEY_H, glHKey, "", false));
				glHKey = null;
			}
			// v0.13.22: same for a mutation's H / N utility channel
			if (utility7Held) {
				utility7Held = false;
				ClientPlayNetworking.send(new AbilityInputPayload(7, false));
			}
			if (utility8Held) {
				utility8Held = false;
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
			jumpWasDown = false;
			return;
		}

		// v0.17.5: Power Armour -- in a suit (or stepping in / out) H, N, the jump gestures and the Primary's own key handlers are
		// swallowed; the six ability keys below go to the armour kit (AbilityRouter)
		boolean inArmour = com.projecthero.mod.client.powerarmour.PowerArmourClient.swallowHeroKeys(client);
		// v0.17.5: the Falcon gear (a Secondary power) on the same terms, except the double-tap jump stays -- it is his take-off
		// v0.17.5: the Symbiote stacked on a Primary with its suit on -- the suit owns the keys: H / Shift+H take it off, N and the
		// Primary's own key handlers (and its double-tap jump) wait until it is off; the six ability keys go to the Symbiote kit
		boolean inSymbiote = !inArmour && com.projecthero.mod.symbiote.Symbiote.ownsKeysOverPrimary(client.player);
		if (inSymbiote) {
			handleSymbioteSuitH(client);
			handleSymbioteDoubleJump(client, client.player); // v0.17.5: the Symbiote Wings (the Primary's own gesture waits)
		}
		boolean inFalcon = !inArmour && !inSymbiote && (com.projecthero.mod.client.falcon.FalconClient.swallowHeroKeys(client)
				|| com.projecthero.mod.client.antman.AntManClient.swallowHeroKeys(client)); // v0.18.11: the Ant-Man suit, on the same terms
		if (!inArmour && !inSymbiote) {
			handleDoubleJump(client, client.player);
			if (!inFalcon) {
				handlePowerSelect(client);
			}
		}
		handlePowerInfo(client);
		handleSquadMenu(client);
		handleFlightMode(client);
		if (!inArmour && !inFalcon && !inSymbiote) {
			handleMaxSteelTransform(client);
			handleWolverineOffHand(client);
			handleChargedPunch(client);
		}

		boolean holdingFirearm = com.projecthero.mod.client.ironman.IronManSentryClient.lent(client.player) == null // v0.18.11: R is that suit's then
				&& !inArmour && !inFalcon && !inSymbiote && client.player.getMainHandItem().getItem()
				instanceof com.projecthero.mod.firearm.item.FirearmItem;

		for (int i = 0; i < 6; i++) {
			KeyMapping key = ModKeyBindings.ABILITY_SLOTS[i];
			int slot = i + 1;

			// Ability 1 (R) while holding a firearm: a quick tap reloads; a longer hold falls through
			// to the ability system (Arsenal wheel for a Punisher, nothing for anyone else).
			if (i == 0 && holdingFirearm) {
				handleFirearmAbilityOne(key);
				continue;
			}
			// v0.17.1: the C that opened the Construct Menu, still held -- its key repeat re-pressed C once the menu closed,
			// which used the C construct (user: "the C construct gets used")
			// v0.17.5 moveset v3: the V that opened the Symbiote Form wheel, still held after it closed -- ignored until let go
			if (i == 4 && (com.projecthero.mod.client.symbiote.SymbioteKitClient.swallowV()
					|| com.projecthero.mod.client.maxsteel.MaxSteelKitClient.swallowV()
					|| com.projecthero.mod.client.shangchi.ShangWheelClient.swallowV()
					|| com.projecthero.mod.client.cyborg.CyborgKitClient.swallowV())) {
				while (key.consumeClick()) {
					// swallowed
				}
				slotWasDown[i] = false;
				continue;
			}
			if (i == 5 && glAwaitCRelease) {
				while (key.consumeClick()) {
					// swallowed
				}
				slotWasDown[i] = false;
				continue;
			}

			// v0.18.11 round 10: with the Ant-Man suit on, C is read there (a tap Ant Command, held the ant wheel, Shift+C Call Ants)
			if (i == 5 && com.projecthero.mod.client.antman.AntManClient.handleC(client, key)) {
				slotWasDown[i] = false;
				continue;
			}
			// PRESS edge: consumeClick() also catches a sub-tick tap that isDown() would miss.
			boolean pressedThisTick = false;
			while (key.consumeClick()) {
				// v0.16.4: a key that is already held only "clicks" again through the OS key repeat -- that is not a new press
				// (it restarted the Punisher's 5 s Warzone call every repeat, so it never went in, and re-cooked grenades)
				if (slotWasDown[i] || pressedThisTick) {
					continue;
				}
				ClientPlayNetworking.send(new AbilityInputPayload(slot, true, client.options.keyShift.isDown(), moveBits(client)));
				pressedThisTick = true;
			}

			boolean down = key.isDown();
			if (down && !slotWasDown[i] && !pressedThisTick) {
				ClientPlayNetworking.send(new AbilityInputPayload(slot, true, client.options.keyShift.isDown(), moveBits(client)));
			}
			// v0.16.4: a tap that went down and up between two ticks sends its release too (it used to leave the server holding)
			if (!down && (slotWasDown[i] || pressedThisTick)) {
				ClientPlayNetworking.send(new AbilityInputPayload(slot, false));
			}
			slotWasDown[i] = down;
		}
	}

	/** v0.17.1: the WASD keys held right now, sent with each ability press (directional dashes). */
	private static int moveBits(Minecraft client) {
		return com.projecthero.mod.hero.PressInput.bits(client.options.keyUp.isDown(), client.options.keyDown.isDown(),
				client.options.keyLeft.isDown(), client.options.keyRight.isDown());
	}

	/**
	 * Ability-1 (R) while a firearm is held. A tap under {@link #FIREARM_RELOAD_TAP_TICKS} sends a
	 * reload request; holding past that threshold sends the ordinary ability-1 press (so a Punisher
	 * still opens the Arsenal wheel by holding R). Keeps {@code slotWasDown[0]} consistent so the
	 * generic loop is not confused the tick a non-firearm item comes back into hand.
	 */
	private static void handleFirearmAbilityOne(KeyMapping key) {
		while (key.consumeClick()) {
			// count a sub-tick tap as a press
			if (firearmAbilityOneHeld < 0) {
				firearmAbilityOneHeld = 0;
			}
		}
		boolean down = key.isDown();

		if (down && !slotWasDown[0]) {
			firearmAbilityOneHeld = 0;
			firearmAbilityOneSentPress = false;
		} else if (down) {
			firearmAbilityOneHeld++;
			if (firearmAbilityOneHeld >= FIREARM_RELOAD_TAP_TICKS && !firearmAbilityOneSentPress) {
				ClientPlayNetworking.send(new AbilityInputPayload(1, true));
				firearmAbilityOneSentPress = true;
			}
		} else if (slotWasDown[0]) {
			if (firearmAbilityOneSentPress) {
				ClientPlayNetworking.send(new AbilityInputPayload(1, false));
			} else if (firearmAbilityOneHeld >= 0 && firearmAbilityOneHeld < FIREARM_RELOAD_TAP_TICKS) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.FirearmActionPayload(
						com.projecthero.mod.network.FirearmActionPayload.Action.RELOAD));
			}
			firearmAbilityOneHeld = -1;
			firearmAbilityOneSentPress = false;
		}
		slotWasDown[0] = down;
	}

	/**
	 * v0.11.2: holding ability slot 6 (C) for {@code GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS}
	 * opens the construct wheel. Deliberately does NOT touch {@link #slotWasDown} or send any
	 * {@link AbilityInputPayload} itself -- the generic per-slot loop below keeps forwarding C's
	 * press/release exactly as it does for every other slot (so a quick tap still deploys, and Shift+C
	 * still dismisses via the existing server-side path), and opening a {@link Screen} makes the
	 * existing "screen opened while a slot key was held" cleanup (this same method's caller) release
	 * slot 6 on the client's own next tick, same as it would for any other ability key.
	 */
	/** v0.17.1: ignore C until its key is physically released (the Construct Menu calls this when it closes on a held C). */
	public static void awaitGreenLanternCRelease() {
		glAwaitCRelease = true;
	}

	private static void handleGreenLanternConstructWheelHold(Minecraft client) {
		if (glAwaitCRelease && !com.projecthero.mod.client.gui.GreenLanternConstructMenuScreen.cPhysicallyDown()) {
			glAwaitCRelease = false;
		}
		boolean eligible = client.screen == null && !glAwaitCRelease && !Screen.hasShiftDown()
				&& ModKeyBindings.ABILITY_6.isDown() && greenLanternHasWheelContext(client.player);
		// v0.17.1 (user): in the mech too -- a tap of C fires the Missile Pods (on release, server side), a hold opens the
		// Construct Menu in its mech mode (keys locked, hold left click to summon; combo constructs become mech combos)
		if (!eligible) {
			glConstructHeldTicks = 0;
			glWheelOpenedThisHold = false;
			return;
		}
		glConstructHeldTicks++;
		if (!glWheelOpenedThisHold
				&& glConstructHeldTicks >= com.projecthero.mod.greenlantern.GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS) {
			glWheelOpenedThisHold = true;
			glAwaitCRelease = true;
			client.setScreen(new com.projecthero.mod.client.gui.GreenLanternConstructMenuScreen()); // v0.17.1: the Construct Menu
		}
	}

	/** v0.15.18: mirrors the server's {@code PunisherAbilityManager.hasContext} -- the Punisher, no mutation selected. */
	private static boolean punisherOwnsN(LocalPlayer player) {
		if (!com.projecthero.mod.punisher.Punisher.hasPower(player)) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState experimental =
				player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return experimental == null || experimental.activePower.isEmpty();
	}

	/** Mirrors the server's {@code GreenLanternAbilityManager.hasContext}: bonded, no mutation active. */
	private static boolean greenLanternHasWheelContext(LocalPlayer player) {
		if (player == null) {
			return false;
		}
		com.projecthero.mod.greenlantern.data.GreenLanternState state =
				player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_STATE, null);
		if (state == null || !state.hasPower) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState experimental =
				player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return experimental == null || experimental.activePower.isEmpty();
	}

	/** v0.13.22: whether H / N are currently held down on behalf of a mutation's utility slot (7 / 8). */
	private static boolean utility7Held;
	private static boolean utility8Held;

	/** Left or right Alt held -- Alt+H / Alt+N always reach the mutation's utility slots, whatever else owns H / N. */
	private static boolean altDown(Minecraft client) {
		long w = client.getWindow().getWindow();
		return org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT) == org.lwjgl.glfw.GLFW.GLFW_PRESS
				|| org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}

	/**
	 * Whether the player's selected mutation defines utility slot {@code slot} (7 = H, 8 = N) and Mjolnir is not in
	 * hand. v0.14.7: checked per key -- Super Speed has N (Speed Carry) but no H, so its plain H stays the power wheel.
	 */
	private static boolean mutationHasUtility(Minecraft client, int slot) {
		LocalPlayer p = client.player;
		if (p == null || client.screen != null || ThorPowers.wieldsThorWeapon(p)) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (st == null || st.activePower.isEmpty()) {
			return false;
		}
		com.projecthero.mod.hero.Power power = com.projecthero.mod.hero.Powers.byKey(st.activePower);
		return power != null && power.hasSlot(com.projecthero.mod.hero.AbilitySlot.byNumber(slot));
	}

	/**
	 * v0.14.12: the power wheel only switches between experimental powers (mutations). It opens only for a player who
	 * owns one that can be switched to -- never for a Hero-Tier power, and never for Super Speed, which stands alone.
	 */
	public static boolean powerWheelAvailable(Minecraft client) {
		LocalPlayer p = client.player;
		com.projecthero.mod.hero.data.ExperimentalState st = p == null ? null : p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (st == null) {
			return false;
		}
		for (String key : st.ownedPowers) {
			com.projecthero.mod.hero.Power power = com.projecthero.mod.hero.Powers.byKey(key);
			if (power != null && power.enabled() && !com.projecthero.mod.hero.HeroTiers.SOLO_MUTATION.equals(key)) {
				return true;
			}
		}
		return false;
	}

	/** v0.14.5: whether a mutation is selected at all (and Mjolnir is not in hand) -- Sneak+N combos need no N slot. */
	private static boolean mutationSelected(Minecraft client) {
		LocalPlayer p = client.player;
		if (p == null || client.screen != null || ThorPowers.wieldsThorWeapon(p)) {
			return false;
		}
		com.projecthero.mod.hero.data.ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st != null && !st.activePower.isEmpty() && com.projecthero.mod.hero.Powers.byKey(st.activePower) != null;
	}

	/**
	 * Sends a utility-slot press / release. Returns true if this tick's H or N edge was consumed by the mutation
	 * (Alt held, or the key being released after a mutation press), so the Hero-Tier chain must not see it.
	 */
	private static boolean handleUtilityEdge(Minecraft client, boolean down, boolean wasDown, int slot) {
		boolean held = slot == 7 ? utility7Held : utility8Held;
		if (held && (!down || client.screen != null)) {
			ClientPlayNetworking.send(new AbilityInputPayload(slot, false));
			if (slot == 7) {
				utility7Held = false;
			} else {
				utility8Held = false;
			}
			return true;
		}
		if (down && !wasDown && altDown(client) && mutationHasUtility(client, slot)) {
			pressUtility(slot);
			return true;
		}
		return held;
	}

	private static void pressUtility(int slot) {
		ClientPlayNetworking.send(new AbilityInputPayload(slot, true));
		if (slot == 7) {
			utility7Held = true;
		} else {
			utility8Held = true;
		}
	}

	/** v0.17.1: the Green Lantern H binding whose press was sent ("H" / "SH"), so its release can follow; null = none. */
	private static String glHKey;

	/** v0.17.1: does the Lantern have something on H (or Shift+H)? */
	private static boolean greenLanternHBound(LocalPlayer player, boolean shift) {
		com.projecthero.mod.greenlantern.data.GreenLanternState s =
				player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_STATE, null);
		return com.projecthero.mod.greenlantern.bind.GreenLanternBinding.resolve(s, shift ? "SH" : "H") != null;
	}

	/** v0.17.5: ticks H has been held toward the power wheel (Symbiote stacked on a mutation with an H utility); -1 = not waiting. */
	private static int symbioteHoldTicks = -1;

	/** v0.17.5: the Symbiote suit is on over a Primary -- H (or Shift+H) takes it off; N waits. */
	private static void handleSymbioteSuitH(Minecraft client) {
		boolean down = ModKeyBindings.POWER_SELECT.isDown();
		if (down && !powerSelectWasDown && client.screen == null) {
			ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
					com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_SYMBIOTE));
		}
		powerSelectWasDown = down;
		symbioteHoldTicks = -1;
		while (ModKeyBindings.MAX_STEEL_TRANSFORM.consumeClick()) {
			// N belongs to the Primary; it waits until the suit is off
		}
	}

	/**
	 * v0.17.5: does the player's Primary power do something on plain H right now? (Then Shift+H is the Symbiote suit.) Mirrors the
	 * branches of {@link #handlePowerSelect} ahead of the power wheel.
	 */
	private static boolean primaryOwnsPlainH(Minecraft client) {
		LocalPlayer p = client.player;
		if (p == null) {
			return false;
		}
		return com.projecthero.mod.client.ironman.GantryClient.wantsH(p)
				|| com.projecthero.mod.client.omnitrix.AlienWheelScreen.wants(p)
				|| com.projecthero.mod.titanshifter.TitanShifter.isShifter(p)
				|| com.projecthero.mod.allmight.AllMight.hasPower(p)
				|| com.projecthero.mod.hulk.Hulk.hasPower(p)
				|| com.projecthero.mod.moonknight.MoonKnight.hasPower(p)
				|| com.projecthero.mod.client.nova.NovaClient.ownsH(p)
				|| com.projecthero.mod.client.sentry.SentryClient.ownsH(p)
				|| com.projecthero.mod.client.vision.VisionClient.ownsH(p) // v0.18.11
				|| com.projecthero.mod.client.doctorfate.DoctorFateClient.ownsH(p)
				|| com.projecthero.mod.client.miraculous.MiraculousClient.ownsH(p)
				|| com.projecthero.mod.client.stand.StandClient.ownsH(p)
				|| com.projecthero.mod.client.ghostrider.GhostRiderClient.ownsH(p)
				|| com.projecthero.mod.client.cyborg.CyborgClient.ownsH(p)
				|| com.projecthero.mod.client.arthur.ArthurClient.ownsH(p) // v0.18.5
				|| com.projecthero.mod.client.shangchi.ShangWheelClient.ownsH(p) // v0.18.11: the Ten Rings
				|| com.projecthero.mod.client.luffy.LuffyClient.ownsH(p) // v0.18.7
				|| com.projecthero.mod.client.asta.AstaClient.ownsH(p) // v0.18.7
				|| com.projecthero.mod.client.saiyan.SaiyanClient.ownsH(p)
				|| com.projecthero.mod.client.bluebeetle.BlueBeetleClient.ownsH(p)
				|| com.projecthero.mod.client.flash.FlashClient.ownsH(p)
				|| com.projecthero.mod.client.blackpanther.BlackPantherClient.ownsH(p) // v0.17.7: the necklace
				|| wearingAnyIronMan(p)
				|| com.projecthero.mod.client.ironman.IronManHClient.ownsH(p) // v0.18.11: a suit to call
				|| com.projecthero.mod.maxsteel.MaxSteel.hasPower(p)
				|| com.projecthero.mod.wolverine.Wolverine.hasPower(p)
				|| p.getAttachedOrElse(ModAttachments.BOUND_HAMMER_ID, null) != null
				|| (greenLanternHasWheelContext(p) && greenLanternHBound(p, false))
				|| mutationHasUtility(client, 7);
	}

	/** The power selector, when there is something to select. */
	public static void openPowerWheel(Minecraft client) {
		if (powerWheelAvailable(client)) {
			client.setScreen(new PowerWheelScreen());
		}
	}

	/** What a plain H does when nothing else wants it: the mutation's Utility 1, else the power selector. False when neither is there. */
	public static boolean powerSelectorTap(Minecraft client) {
		if (mutationHasUtility(client, 7)) {
			pressUtility(7);
			return true;
		}
		boolean wheel = powerWheelAvailable(client);
		openPowerWheel(client);
		return wheel;
	}

	private static void handlePowerSelect(Minecraft client) {
		boolean down = ModKeyBindings.POWER_SELECT.isDown();
		if (!down && glHKey != null) {
			// v0.17.1: a Green Lantern H binding lets go (a held Shield / Beam / Gatling on H)
			if (client.getConnection() != null) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternMenuPayload(
						com.projecthero.mod.network.GreenLanternMenuPayload.KEY_H, glHKey, "", false));
			}
			glHKey = null;
		}
		if (handleUtilityEdge(client, down, powerSelectWasDown, 7)) {
			powerSelectWasDown = down;
			return;
		}
		// v0.18.11 (user): Tony Stark's H -- helmet, stepping out, taking the suit off, calling one (who gets H when: IronManHKey)
		if (down && !powerSelectWasDown && symbioteHoldTicks < 0 && com.projecthero.mod.client.ironman.IronManHClient.press(client)) {
			powerSelectWasDown = down;
			return;
		}
		// v0.17.5: H held with the Symbiote stacked on a mutation that uses plain H -- a tap is the mutation's Utility 1 (on release),
		// holding SymbioteKeys.WHEEL_HOLD_TICKS opens the power wheel (it used to be on Shift+H, which is the Symbiote suit now)
		if (symbioteHoldTicks >= 0) {
			if (client.screen != null) {
				symbioteHoldTicks = -1;
			} else if (down) {
				if (++symbioteHoldTicks >= com.projecthero.mod.symbiote.SymbioteKeys.WHEEL_HOLD_TICKS) {
					symbioteHoldTicks = -1;
					client.setScreen(new PowerWheelScreen());
				}
			} else {
				symbioteHoldTicks = -1;
				pressUtility(7); // released next tick by handleUtilityEdge
			}
			powerSelectWasDown = down;
			return;
		}
		if (down && com.projecthero.mod.client.symbiote.trial.TrialClient.viewTaken()) {
			powerSelectWasDown = true; // v0.18.11: in the Symbiote's trial H does nothing
			return;
		}
		if (down && !powerSelectWasDown && client.player != null && client.level != null
				&& client.level.dimension() != com.projecthero.mod.hulk.HulkMind.DIMENSION
				&& com.projecthero.mod.symbiote.Symbiote.stacked(client.player)) {
			// v0.17.5 (user: "if H does something for the primary power already while having symbiote then make it shift+H to transform
			// into symbiote"): the Symbiote stacked on a Primary -- see SymbioteKeys for the whole table
			com.projecthero.mod.symbiote.SymbioteKeys.HAction action = com.projecthero.mod.symbiote.SymbioteKeys.route(true,
					com.projecthero.mod.symbiote.Symbiote.isActive(client.player), primaryOwnsPlainH(client), Screen.hasShiftDown(),
					powerWheelAvailable(client), mutationHasUtility(client, 7));
			switch (action) {
				case SYMBIOTE -> {
					ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
							com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_SYMBIOTE));
					powerSelectWasDown = down;
					return;
				}
				case WHEEL -> {
					client.setScreen(new PowerWheelScreen());
					powerSelectWasDown = down;
					return;
				}
				case TAP_OR_HOLD -> {
					symbioteHoldTicks = 0;
					powerSelectWasDown = down;
					return;
				}
				default -> {
					// PRIMARY: the ordinary chain below (the Symbiote branch in it is skipped for a stacked host)
				}
			}
		}
		if (down && !powerSelectWasDown) {
			// "changes 19": H while wearing any Iron Man armour opens / closes the helmet faceplate.
			// v0.6.16: H while transformed as Max Steel does the same for its helmet. Otherwise H opens
			// the experimental power wheel as before.
			if (client.player != null && client.level != null && client.level.dimension() == com.projecthero.mod.hulk.HulkMind.DIMENSION) {
				// v0.16.4 (user): H in the Gamma origin's mind room -- the Hulk in the mirror comes through it (was a right-click)
				ClientPlayNetworking.send(new com.projecthero.mod.network.HulkActionPayload(
						com.projecthero.mod.network.HulkActionPayload.Action.MIND_MIRROR));
			} else if (com.projecthero.mod.client.omnitrix.AlienWheelScreen.wants(client.player)) {
				// v0.17.2: H held under Master Control -- the alien wheel (letting go closes it, a click on an alien picks it)
				client.setScreen(new com.projecthero.mod.client.omnitrix.AlienWheelScreen());
			} else if (client.player != null && !Screen.hasShiftDown()
					&& com.projecthero.mod.client.ironman.GantryClient.wantsH(client.player)) {
				// v0.15.4: H as Tony Stark standing on a Stark Gantry Floor -- the gantry's suit menu (or "Remove armour").
				// Shift+H still falls through (an Iron Man wearer's faceplate toggle).
				com.projecthero.mod.client.ironman.GantryClient.pressH();
			} else if (client.player != null && com.projecthero.mod.titanshifter.TitanShifter.isShifter(client.player)
					&& (com.projecthero.mod.titanshifter.TitanShifter.phase(client.player).insideForm() || !Screen.hasShiftDown())) {
				// v0.12.32: H is Titan Shift -- transform / detransform (the J key is gone). Inside the Titan it always
				// reverts; outside, Shift+H still falls through to the power wheel / Thor armour below.
				ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(
						com.projecthero.mod.network.TitanShiftPayload.Action.TOGGLE_SHIFT));
			} else if (client.player != null && com.projecthero.mod.allmight.AllMight.hasPower(client.player) && !Screen.hasShiftDown()) {
				// v0.12.33: H as All Might transforms / changes back (Shift+H still opens the power wheel).
				ClientPlayNetworking.send(new com.projecthero.mod.network.AllMightActionPayload(
						com.projecthero.mod.network.AllMightActionPayload.Action.TOGGLE_FORM));
			} else if (client.player != null && com.projecthero.mod.hulk.Hulk.hasPower(client.player) && !Screen.hasShiftDown()) {
				// v0.13.11: H with the Gamma power lets the Hulk out (Shift+H still opens the power wheel). v0.16.4: HOLD H for the
				// change (HulkClient sends the release); H as the Hulk changes back (after the 3-minute lock).
				ClientPlayNetworking.send(new com.projecthero.mod.network.HulkActionPayload(
						com.projecthero.mod.network.HulkActionPayload.Action.TRANSFORM));
				com.projecthero.mod.client.hulk.HulkClient.pressedH();
			} else if (client.player != null && com.projecthero.mod.moonknight.MoonKnight.hasPower(client.player) && !Screen.hasShiftDown()) {
				// v0.13.19: H as Moon Knight -- the suit on / off (Shift+H still opens the power wheel).
				ClientPlayNetworking.send(new com.projecthero.mod.network.MoonKnightActionPayload(
						com.projecthero.mod.network.MoonKnightActionPayload.Action.TOGGLE_SUIT, 0));
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.nova.NovaClient.ownsH(client.player)) {
				// v0.15.13: H as Nova -- the Nova Corps uniform on / off (Shift+H still opens the power wheel).
				com.projecthero.mod.client.nova.NovaClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.sentry.SentryClient.ownsH(client.player)) {
				// v0.18.11: H as the Sentry -- tap: the suit of light, hold a second: Let It Out, or back to the Sentry when merged
				// (Shift+H still opens the power wheel).
				com.projecthero.mod.client.sentry.SentryClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.vision.VisionClient.ownsH(client.player)) {
				// v0.18.11: H as Vision -- the Human Hologram on / off (Shift+H still opens the power wheel).
				com.projecthero.mod.client.vision.VisionClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.doctorfate.DoctorFateClient.ownsH(client.player)) {
				// v0.17.3 (user: "like the Nova ability"): H as Doctor Fate -- the Helmet of Fate on / off (Shift+H still opens the power wheel).
				com.projecthero.mod.client.doctorfate.DoctorFateClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.miraculous.MiraculousClient.ownsH(client.player)) {
				// v0.16.6: H as a Miraculous holder -- transform / detransform (Shift+H still opens the power wheel).
				com.projecthero.mod.client.miraculous.MiraculousClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.stand.StandClient.ownsH(client.player)) {
				// v0.17.2: H as a Stand user -- the Stand out / away (Shift+H still opens the power wheel).
				com.projecthero.mod.client.stand.StandClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.ghostrider.GhostRiderClient.ownsH(client.player)) {
				// v0.16.5: H as Ghost Rider -- the Spirit of Vengeance out / back (Shift+H still opens the power wheel).
				com.projecthero.mod.client.ghostrider.GhostRiderClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.cyborg.CyborgClient.ownsH(client.player)) {
				// v0.16.5: H as Cyborg -- combat / civilian form (Shift+H still opens the power wheel).
				com.projecthero.mod.client.cyborg.CyborgClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.arthur.ArthurClient.ownsH(client.player)) {
				// v0.18.5: H as Arthur Pendragon -- into the form / out of it (Shift+H still opens the power wheel).
				com.projecthero.mod.client.arthur.ArthurClient.pressH();
			} else if (client.player != null && com.projecthero.mod.client.shangchi.ShangWheelClient.ownsH(client.player)) {
				// v0.18.11 (user): H as Shang-Chi -- the Ten Rings on / off, Shift + hold: into a heap where he looks (Shift+H tapped still
				// opens the power wheel).
				com.projecthero.mod.client.shangchi.ShangWheelClient.pressH();
			} else if (client.player != null && com.projecthero.mod.client.luffy.LuffyClient.ownsH(client.player)) {
				// v0.18.7: H as Luffy -- tap: the next Gear, hold: the Gear wheel, Shift: back to Base (in Base, the power wheel).
				com.projecthero.mod.client.luffy.LuffyClient.pressH();
			} else if (client.player != null && com.projecthero.mod.client.asta.AstaClient.ownsH(client.player)) {
				// v0.18.7: H as Asta -- tap: the next form, hold: the form wheel (Shift+H still opens the power wheel).
				com.projecthero.mod.client.asta.AstaClient.pressH();
			} else if (client.player != null && com.projecthero.mod.client.saiyan.SaiyanClient.ownsH(client.player)) {
				// v0.18.2: H as a Saiyan -- tap: the next form, hold: the form wheel, Shift: back to Base (in Base, the power wheel).
				com.projecthero.mod.client.saiyan.SaiyanClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.bluebeetle.BlueBeetleClient.ownsH(client.player)) {
				// v0.16.5: H as Blue Beetle -- the armour on / off (Shift+H still opens the power wheel).
				com.projecthero.mod.client.bluebeetle.BlueBeetleClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.flash.FlashClient.ownsH(client.player)) {
				// v0.14.11: H as a speedster with the Flash Suit -- the suit into the ring / out of it (Shift+H still opens the wheel).
				com.projecthero.mod.client.flash.FlashClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.blackpanther.BlackPantherClient.ownsH(client.player)) {
				// v0.17.7 (user: "equips it and presses H to make it transform into the full suit"): H as the Black Panther with the
				// necklace -- the suit out of it / back in, the Flash Ring's pattern (Shift+H still opens the wheel; no necklace, H
				// falls through to the power selector).
				com.projecthero.mod.client.blackpanther.BlackPantherClient.pressH();
			} else if (client.player != null && wearingAnyIronMan(client.player)
					// v0.17.7 (user): the Mk IV Hydro's faceplate is sealed -- H keeps its power-selector job there instead
					&& !com.projecthero.mod.ironman.IronManFaceplate.sealed(client.player)) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
						com.projecthero.mod.network.IronManActionPayload.Action.TOGGLE_FACEPLATE));
			} else if (client.player != null && com.projecthero.mod.maxsteel.MaxSteel.hasPower(client.player)
					&& (!Screen.hasShiftDown() || com.projecthero.mod.maxsteel.MaxSteel.isTransformed(client.player))) {
				// v0.14.2: plain H is THE Max Steel key -- Go Turbo / power down (N no longer does it). Shift+H while
				// suited opens / seals the helmet; Shift+H unsuited still falls through to the power wheel.
				ClientPlayNetworking.send(new com.projecthero.mod.network.MaxSteelActionPayload(
						Screen.hasShiftDown()
								? com.projecthero.mod.network.MaxSteelActionPayload.Action.TOGGLE_HELMET
								: com.projecthero.mod.network.MaxSteelActionPayload.Action.TRANSFORM_TOGGLE));
			} else if (client.player != null
					&& com.projecthero.mod.symbiote.Symbiote.canToggle(client.player)
					&& !com.projecthero.mod.symbiote.Symbiote.stacked(client.player)) { // v0.17.5: a stacked host is routed above
				// v0.9.10: a Spider-Man who has bonded with the Symbiote -- plain H engages / retracts the
				// black suit. Shift+H still toggles the costume mask when a hood is worn, so nothing about
				// the old H behaviour is lost.
				if (Screen.hasShiftDown()
						&& com.projecthero.mod.spider.SpiderMask.wearingHood(client.player)) {
					ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
							com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_MASK));
				} else {
					ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
							com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_SYMBIOTE));
				}
			} else if (client.player != null && com.projecthero.mod.spider.SpiderMask.wearingHood(client.player)) {
				// v0.6.20: H while wearing the Spider-Man costume pulls the mask off / on.
				ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
						com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_MASK));
			} else if (client.player != null && com.projecthero.mod.wolverine.Wolverine.hasPower(client.player)
					&& !Screen.hasShiftDown()) {
				// v0.12.1: H as Wolverine deploys / retracts the claws (Shift+H still opens the power wheel).
				ClientPlayNetworking.send(new com.projecthero.mod.network.WolverineActionPayload(
						com.projecthero.mod.network.WolverineActionPayload.Action.TOGGLE_CLAWS));
			} else if (client.player != null
					&& client.player.getAttachedOrElse(ModAttachments.BOUND_HAMMER_ID, null) != null
					&& (!Screen.hasShiftDown() || com.projecthero.mod.titanshifter.TitanShifter.isShifter(client.player)
							|| com.projecthero.mod.wolverine.Wolverine.hasPower(client.player)
							|| com.projecthero.mod.allmight.AllMight.hasPower(client.player)
							|| com.projecthero.mod.hulk.Hulk.hasPower(client.player)
							|| com.projecthero.mod.moonknight.MoonKnight.hasPower(client.player)
							|| com.projecthero.mod.ghostrider.GhostRider.hasPower(client.player)
							|| com.projecthero.mod.stand.Stands.hasPower(client.player)
							|| com.projecthero.mod.miraculous.Miraculous.hasPower(client.player)
							|| com.projecthero.mod.dinocharge.Rangers.hasPower(client.player)
							|| com.projecthero.mod.cyborg.Cyborg.hasPower(client.player)
							|| com.projecthero.mod.bluebeetle.BlueBeetle.hasPower(client.player)
							|| com.projecthero.mod.vision.Vision.hasPower(client.player)
							|| com.projecthero.mod.sentry.Sentry.hasPower(client.player))) {
				// v0.12.32: H as a Thor bound to Mjolnir -- lightning strikes down and Thor's Armour forms (H again
				// dismisses it). Shift+H still opens the power wheel, unless another power already owns plain H,
				// in which case Shift+H is the armour.
				ClientPlayNetworking.send(new com.projecthero.mod.network.ThorActionPayload(
						com.projecthero.mod.network.ThorActionPayload.Action.TOGGLE_ARMOUR));
			} else if (client.player != null && greenLanternHasWheelContext(client.player)
					&& greenLanternHBound(client.player, Screen.hasShiftDown())) {
				// v0.17.1: H / Shift+H as Green Lantern fire their Construct Menu bindings (default H = Suit Up / Down, as in
				// v0.15.15). Shift+H with nothing bound falls through to the power wheel.
				glHKey = Screen.hasShiftDown() ? "SH" : "H";
				ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternMenuPayload(
						com.projecthero.mod.network.GreenLanternMenuPayload.KEY_H, glHKey, "", true));
			} else if (!Screen.hasShiftDown() && mutationHasUtility(client, 7)) {
				// v0.13.22: a mutation with H / N abilities -- plain H is its Utility 1; Shift+H opens the power wheel.
				pressUtility(7);
			} else if (powerWheelAvailable(client)) {
				client.setScreen(new PowerWheelScreen());
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.ironman.TonyStark.hasPower(client.player)) {
				com.projecthero.mod.client.ironman.IronManHClient.explain(); // v0.18.11: no suit to call and no selector -- say so
			}
			// v0.17.3 (user): when H has nothing to do it does nothing -- no "No power wheel" message for any power
		}
		if (!down && powerSelectWasDown && client.player != null && com.projecthero.mod.titanshifter.TitanShifter.isShifter(client.player)
				&& !com.projecthero.mod.titanshifter.TitanShifter.phase(client.player).insideForm()) {
			// v0.12.39: letting go of H ends an emergency-shift hold that has not finished (the server ignores it otherwise)
			ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(
					com.projecthero.mod.network.TitanShiftPayload.Action.EMERGENCY_RELEASE));
		}
		powerSelectWasDown = down;
	}

	/**
	 * Super Strength client gestures that vanilla never reports on its own:
	 * <ul>
	 *   <li><b>Charged Punch</b> -- hold the attack key 1 s (charge does not build while the
	 *       crosshair is on a minable block, so ordinary mining never winds it up), then release to
	 *       throw it ({@code PERFORM_CHARGED_PUNCH}).</li>
	 *   <li><b>Power Leap charge bar</b> -- how long X has been held, so the HUD can show the tier.</li>
	 * </ul>
	 * The server re-validates power, cooldown and timing.
	 */
	private static void handleChargedPunch(Minecraft client) {
		LocalPlayer p = client.player;
		com.projecthero.mod.hero.data.ExperimentalState st = p == null ? null
				: p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		boolean strengthKit = st != null && st.ownedPowers.contains("power_01_super_strength")
				&& "power_01_super_strength".equals(st.activePower);
		boolean holdingFirearm = p != null && p.getMainHandItem().getItem()
				instanceof com.projecthero.mod.firearm.item.FirearmItem;
		boolean usable = strengthKit && !holdingFirearm && client.screen == null;

		// ---- charged punch ----
		// The wind-up cannot even begin while the punch's own cooldown is running (the server tracks
		// it as the synced `charged_cd` resource, ticks not seconds).
		boolean punchOnCd = st != null
				&& st.resources.getOrDefault("power_01_super_strength/charged_cd", 0.0f) > 0.5f;
		boolean attackDown = usable && !punchOnCd && client.options.keyAttack.isDown();
		boolean lookingAtBlock = client.hitResult != null
				&& client.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
		if (attackDown && !lookingAtBlock) {
			chargedPunchHold++;
			chargedPunchWasCharging = true;
		} else if (attackDown) {
			// holding, but aimed at a block -- freeze the charge, do not build it and do not throw
		} else {
			// Only a genuine key release throws the punch (not opening a screen mid-charge).
			if (chargedPunchWasCharging && chargedPunchHold >= CHARGED_PUNCH_HOLD_TICKS
					&& !client.options.keyAttack.isDown()) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.StrengthActionPayload(
						com.projecthero.mod.network.StrengthActionPayload.Action.PERFORM_CHARGED_PUNCH, 0));
			}
			chargedPunchHold = 0;
			chargedPunchWasCharging = false;
		}

		// ---- Power Leap: the client owns the timing. Charge while X is held, launch on release with
		// the exact tick count so the distance is deterministic. ----
		boolean leapOnCd = false;
		if (st != null && client.level != null) {
			Long ready = st.abilityReadyAt.get("power_01_super_strength/power_leap");
			leapOnCd = ready != null && ready > client.level.getGameTime();
		}
		boolean leapDown = usable && !leapOnCd && ModKeyBindings.ABILITY_3.isDown();
		if (leapDown) {
			leapChargeHold = Math.min(LEAP_MAX_CHARGE_TICKS + 10, leapChargeHold + 1);
			leapWasCharging = true;
		} else {
			if (leapWasCharging && leapChargeHold >= 1 && strengthKit && !holdingFirearm && client.screen == null) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.StrengthActionPayload(
						com.projecthero.mod.network.StrengthActionPayload.Action.PERFORM_POWER_LEAP, leapChargeHold));
			}
			leapChargeHold = 0;
			leapWasCharging = false;
		}
	}

	private static boolean maxSteelTransformWasDown = false;
	/** v0.16.7: ticks Shift+N has been held by a Miraculous holder (5 s takes the Miraculous off). */
	private static int miraculousTakeOffHold;

	/** v0.13.9: true while this client has told the server its claw guard is up (see {@link #handleWolverineOffHand}). */
	public static boolean wolverineGuardSent;

	/**
	 * Wolverine, claws out, empty hands: HOLDING right click raises the claw guard (v0.13.9 -- it used to be an
	 * off-hand strike; left click now picks a random hand instead, see {@code WolverineAttackMixin}). Sends the
	 * press/release edges; the server re-validates and syncs the flag everyone poses from.
	 */
	private static void handleWolverineOffHand(Minecraft client) {
		boolean want = client.player != null && client.screen == null && client.options.keyUse.isDown()
				&& com.projecthero.mod.wolverine.WolverineBlock.canBlock(client.player);
		if (want != wolverineGuardSent) {
			wolverineGuardSent = want;
			if (client.getConnection() == null) {
				return; // left the world with the guard up: nothing to tell (it isn't persisted)
			}
			ClientPlayNetworking.send(new com.projecthero.mod.network.WolverineActionPayload(want
					? com.projecthero.mod.network.WolverineActionPayload.Action.BLOCK_START
					: com.projecthero.mod.network.WolverineActionPayload.Action.BLOCK_STOP));
		}
	}

	private static boolean titanSprintWasDown;
	/** v0.15.21: Shift + N went down as Nova (the helmet is being taken off) -- the release is sent once. */
	private static boolean novaHelmetRemoveHeld;

	/** v0.12.34: a rider never reports sprinting, so the Titan is told whether Sprint is held (a run starts after 3 s of it while walking). */
	private static void handleTitanSprint(Minecraft client) {
		boolean now = client.player != null && client.screen == null && client.options.keySprint.isDown()
				&& com.projecthero.mod.titanshifter.TitanShifter.inTitan(client.player);
		if (now != titanSprintWasDown) {
			titanSprintWasDown = now;
			ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(now
					? com.projecthero.mod.network.TitanShiftPayload.Action.SPRINT_ON
					: com.projecthero.mod.network.TitanShiftPayload.Action.SPRINT_OFF));
		}
	}

	private static boolean extremisNHeld;

	private static void handleMaxSteelTransform(Minecraft client) {
		boolean down = ModKeyBindings.MAX_STEEL_TRANSFORM.isDown();
		com.projecthero.mod.client.wolverine.WolverineNKey.tick(down); // v0.18.2: Wolverine's tap / hold
		// v0.17.1 (user: "make the detransform keybind N"): an Omnitrix alien's N (and Shift+N) turns back -- the watch locks
		// every other power out, so it takes N before anything else (the server times the power-down)
		// v0.17.1 (user: "activating master control doesnt seem to work"): the human wearer's N goes too (it was only sent for an
		// alien, so the watch never heard Shift+N held with the dial up), press AND release (Master Control times the hold)
		if (client.player != null && com.projecthero.mod.omnitrix.Omnitrix.hasPower(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, true));
			} else if (!down && maxSteelTransformWasDown) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.17.2: a Stand user's N strikes the chosen pose (press and release go to the server); Shift+N opens the Stand Menu
		if (client.player != null && com.projecthero.mod.stand.Stands.hasPower(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				if (Screen.hasShiftDown()) {
					com.projecthero.mod.client.stand.StandClient.openMenu();
				} else {
					ClientPlayNetworking.send(new AbilityInputPayload(8, true));
				}
			} else if (!down && maxSteelTransformWasDown) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.18.11 (user): N with the Extremis virus: tap the inner suit, hold (or in a suit) the Armour menu (the server times it); Shift+N stays the Stark Gear
		if (extremisNHeld && !down) {
			extremisNHeld = false;
			if (client.getConnection() != null) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
		}
		if (down && !maxSteelTransformWasDown && client.player != null && client.screen == null && !Screen.hasShiftDown() && !mutationSelected(client)
				&& com.projecthero.mod.ironman.extremis.Extremis.has(client.player)) {
			extremisNHeld = true;
			ClientPlayNetworking.send(new AbilityInputPayload(8, true));
			maxSteelTransformWasDown = true;
			return;
		}
		// v0.17.3 (tester): Black Panther's Shift+N takes the mask off / on (the server reads Shift); v0.17.7: the claws are always out
		if (client.player != null && com.projecthero.mod.blackpanther.BlackPanther.hasPower(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, true));
			} else if (!down && maxSteelTransformWasDown) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.17.5 (user): a Super Soldier in the Captain America Battle Suit top -- N stores the shield in the suit's slot / takes it out
		if (client.player != null && com.projecthero.mod.supersoldier.CapShieldSlot.hasSlot(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, true));
			} else if (!down && maxSteelTransformWasDown) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, false));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.17.1 (user): Shift+N toggles Ground-Stick for a speedster (before N's own utility move can take it)
		if (client.player != null && Screen.hasShiftDown()
				&& com.projecthero.mod.client.speed.SpeedsterGroundStick.isSpeedster(client.player)) {
			if (down && !maxSteelTransformWasDown) {
				if (com.projecthero.mod.speedforce.SpeedForceSpeedster.hasPower(client.player)) {
					// v0.17.1 (user): the Speed Force Speedster's Shift+N is a menu -- Ground-Stick and the lightning colour
					com.projecthero.mod.client.speedforce.SpeedForceMenuScreen.open();
				} else {
					com.projecthero.mod.client.speed.SpeedsterGroundStick.toggle(client.player);
				}
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.17.1 (user): N is the Speed Force Speedster's Rescue Run (press and release go to the server)
		if (client.player != null && com.projecthero.mod.speedforce.SpeedForceSpeedster.hasPower(client.player) && !mutationSelected(client)) {
			if (down != maxSteelTransformWasDown && (client.screen == null || !down)) {
				ClientPlayNetworking.send(new AbilityInputPayload(8, down));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.18.7 (user: "the player can just toggle the Arthur armour by pressing N"): Arthur Pendragon's N, the uniform on / off
		if (client.player != null && com.projecthero.mod.client.arthur.ArthurClient.ownsN(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				com.projecthero.mod.client.arthur.ArthurClient.pressN();
			}
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.18.11 (user: "change the colour of your rings in an N menu for the power"): Shang-Chi's N
		if (client.player != null && com.projecthero.mod.client.shangchi.RingColourScreen.ownsN(client.player) && !mutationSelected(client)) {
			if (down && !maxSteelTransformWasDown && client.screen == null) {
				client.setScreen(new com.projecthero.mod.client.shangchi.RingColourScreen());
			}
			maxSteelTransformWasDown = down;
			return;
		}
		if (handleUtilityEdge(client, down, maxSteelTransformWasDown, 8)) {
			maxSteelTransformWasDown = down;
			return;
		}
		// v0.16.7 (user): a Miraculous holder holding Shift+N for 5 s takes the Miraculous off (a countdown on the action bar)
		if (down && client.player != null && Screen.hasShiftDown()
				&& (com.projecthero.mod.miraculous.Miraculous.hasPower(client.player) || com.projecthero.mod.dinocharge.Rangers.hasPower(client.player))
				&& !mutationSelected(client)) {
			miraculousTakeOffHold++;
			int need = com.projecthero.mod.miraculous.MiraculousConfig.TAKE_OFF_HOLD_TICKS;
			// v0.16.7 (user): a filling bar above the hotbar, not a countdown (MiraculousHud draws it)
			com.projecthero.mod.client.miraculous.MiraculousHud.takeOffProgress = miraculousTakeOffHold < need
					? miraculousTakeOffHold / (float) need : 0f;
			if (miraculousTakeOffHold == need) {
				ClientPlayNetworking.send(new com.projecthero.mod.miraculous.network.MiraculousActionPayload(
						com.projecthero.mod.miraculous.network.MiraculousActionPayload.Action.TAKE_OFF));
			}
			maxSteelTransformWasDown = down;
			return;
		}
		miraculousTakeOffHold = 0;
		com.projecthero.mod.client.miraculous.MiraculousHud.takeOffProgress = 0f;
		boolean humanShifter = client.player != null && com.projecthero.mod.titanshifter.TitanShifter.isShifter(client.player)
				&& com.projecthero.mod.titanshifter.TitanShifter.phase(client.player) == com.projecthero.mod.titanshifter.TitanPhase.HUMAN;
		if (down && !maxSteelTransformWasDown && humanShifter && Screen.hasShiftDown()) {
			// v0.12.43: Shift+N as a base-form Titan Shifter toggles the passive regeneration (always available, even if another power owns plain N).
			ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(
					com.projecthero.mod.network.TitanShiftPayload.Action.TOGGLE_REGEN));
		} else if (down && !maxSteelTransformWasDown && client.player != null
				&& com.projecthero.mod.titanshifter.TitanShifter.inTitan(client.player)) {
			// v0.12.34: N inside the Titan grabs the mob you look at / bites it; Shift+N sets it down gently.
			ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(Screen.hasShiftDown()
					? com.projecthero.mod.network.TitanShiftPayload.Action.LET_DOWN
					: com.projecthero.mod.network.TitanShiftPayload.Action.GRAB_BITE));
		} else if (down && !maxSteelTransformWasDown && client.player != null && !Screen.hasShiftDown()
				&& com.projecthero.mod.miraculous.Miraculous.hasPower(client.player) && !mutationSelected(client)) {
			// v0.16.6 (user): a Miraculous holder -- N tucks the Kwami away / calls it back out (transforming needs it out)
			ClientPlayNetworking.send(new com.projecthero.mod.miraculous.network.MiraculousActionPayload(
					com.projecthero.mod.miraculous.network.MiraculousActionPayload.Action.TOGGLE_KWAMI_HIDDEN));
		} else if (down && !maxSteelTransformWasDown && client.player != null && !Screen.hasShiftDown()
				&& com.projecthero.mod.quirk.darkshadow.DarkShadow.is(client.player) && !mutationSelected(client)) {
			// v0.16.7 (user): Dark Shadow -- N hides it in your body / calls it back out (the server checks berserk / cooldown)
			ClientPlayNetworking.send(com.projecthero.mod.quirk.darkshadow.DarkShadowHidePayload.INSTANCE);
		} else if (down && !maxSteelTransformWasDown && client.player != null && !Screen.hasShiftDown()
				&& com.projecthero.mod.spider.SpiderMan.hasPower(client.player) && !mutationSelected(client)) {
			// v0.16.1: Spider-Man -- plain N switches the automatic wall crawl on / off (Shift+N still falls through to
			// Nova's helmet / the Stark Gear screen below; a selected mutation keeps its own Utility 2)
			ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
					com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_WALL_CRAWL));
		} else if (down && !maxSteelTransformWasDown && client.player != null && Screen.hasShiftDown()
				&& com.projecthero.mod.spider.SpiderMan.hasPower(client.player) && !mutationSelected(client)) {
			// v0.16.1: Spider-Man -- Shift+N mutes / unmutes his notification sounds (only ever for a Spider-Man; the Nova
			// helmet and the Stark Gear screen below belong to other primary powers, which never share a player with him)
			ClientPlayNetworking.send(new com.projecthero.mod.network.SpiderActionPayload(
					com.projecthero.mod.network.SpiderActionPayload.Action.TOGGLE_SOUNDS));
		} else if (down && !maxSteelTransformWasDown && client.player != null
				&& com.projecthero.mod.allmight.AllMight.isFullPower(client.player)) {
			// v0.12.36: All Might -- N (Power Form) opens the costume locker.
			ClientPlayNetworking.send(new com.projecthero.mod.network.AllMightActionPayload(
					com.projecthero.mod.network.AllMightActionPayload.Action.OPEN_LOCKER));
		} else if (down && !maxSteelTransformWasDown && client.player != null
				&& com.projecthero.mod.wolverine.Wolverine.hasPower(client.player)) {
			// v0.18.2 (user): Wolverine -- tap N sniffs, hold N focuses, Shift+N tracks a scent
			com.projecthero.mod.client.wolverine.WolverineNKey.pressed();
		} else if (down && !maxSteelTransformWasDown && client.screen == null && !Screen.hasShiftDown()
				&& com.projecthero.mod.client.saiyan.SaiyanClient.ownsN(client.player) && !mutationSelected(client)) {
			// v0.18.2 (user): a Saiyan -- N shows or hides the Saiyan hair; v0.18.3 (user): N opens the Saiyan Look menu (hair, tail round the waist)
			com.projecthero.mod.client.saiyan.SaiyanClient.pressN();
		} else if (down && !maxSteelTransformWasDown && client.player != null && client.screen == null && !Screen.hasShiftDown()
				&& (com.projecthero.mod.shazam.ShazamSize.ownsN(client.player) || com.projecthero.mod.shazam.ShazamHood.ownsN(client.player))
				&& !(com.projecthero.mod.symbiote.Symbiote.isNormalHost(client.player) && com.projecthero.mod.symbiote.Symbiote.isActive(client.player))) {
			// v0.18.2 (user): Shazam's champion in his base form -- N switches between regular and child size; transformed, the hood
			pressUtility(8);
		} else if (down && !maxSteelTransformWasDown && client.player != null
				&& com.projecthero.mod.symbiote.Symbiote.isNormalHost(client.player)) {
			// v0.11.16: Utility 2 (N) as a Symbiote host toggles Predator Vision (the glow outline).
			boolean on = com.projecthero.mod.client.symbiote.SymbioteFxClient.togglePredatorVision();
			client.player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
					on ? "projecthero.symbiote.predator_vision.on" : "projecthero.symbiote.predator_vision.off"), true);
		} else if (down && !maxSteelTransformWasDown && client.player != null && greenLanternHasWheelContext(client.player)) {
			// v0.15.15: Green Lantern -- N dismisses every construct; Shift+N opens the suit screen (suit styles + Remove Ring,
			// which replaced Shift + hold N).
			// v0.17.1: in the Hard-Light Mech, N (with or without Shift) leaves it -- the server turns this into the exit
			if (Screen.hasShiftDown() && !com.projecthero.mod.greenlantern.mech.HardLightMechEntity.isPilot(client.player)) {
				if (client.screen == null) {
					client.setScreen(new com.projecthero.mod.client.gui.GreenLanternSuitScreen());
				}
			} else {
				ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternActionPayload(
						com.projecthero.mod.network.GreenLanternActionPayload.Action.CLEAR_CONSTRUCTS));
			}
		} else if (down && !maxSteelTransformWasDown && Screen.hasShiftDown() && client.player != null
				&& com.projecthero.mod.nova.Nova.hasPower(client.player)) {
			// v0.15.21: Nova -- hold Shift + N for 5 s to take the Nova Corps Helmet off (the server times it)
			novaHelmetRemoveHeld = true;
			ClientPlayNetworking.send(new com.projecthero.mod.nova.network.NovaActionPayload(
					com.projecthero.mod.nova.network.NovaActionPayload.Action.HELMET_REMOVE_START));
		} else if (down && !maxSteelTransformWasDown && client.player != null && client.screen == null
				&& com.projecthero.mod.hulk.Hulk.isHulk(client.player)) {
			// v0.16.4 (user): N as the Hulk -- the roar; low-level mobs nearby flee (the server checks the cooldown)
			ClientPlayNetworking.send(new com.projecthero.mod.network.HulkActionPayload(
					com.projecthero.mod.network.HulkActionPayload.Action.ROAR));
		} else if (down && !maxSteelTransformWasDown && com.projecthero.mod.client.hulk.GladiatorGearClient.ownsN(client)) {
			// v0.15.3: a TAP of N as Banner opens the Gladiator Gear screen (sent on release; a 2 s hold stays the calm-down).
			com.projecthero.mod.client.hulk.GladiatorGearClient.pressed();
		} else if (down && !maxSteelTransformWasDown && Screen.hasShiftDown() && client.player != null
				&& com.projecthero.mod.ironman.TonyStark.hasPower(client.player) && client.screen == null) {
			// v0.15.1: Shift+N as Tony Stark opens the Stark Gear screen (the Stark Glasses slot).
			com.projecthero.mod.client.ironman.StarkGearClient.requestOpen();
		} else if (down && !maxSteelTransformWasDown && humanShifter) {
			// v0.12.43: plain N as a base-form Titan Shifter (no other power claiming N) toggles the passive regeneration.
			ClientPlayNetworking.send(new com.projecthero.mod.network.TitanShiftPayload(
					com.projecthero.mod.network.TitanShiftPayload.Action.TOGGLE_REGEN));
		} else if (down && !maxSteelTransformWasDown && client.player != null && client.screen == null
				&& com.projecthero.mod.hammer.ThorWeaponSelection.ownsSelector(client.player)) {
			// v0.15.3: Thor -- N opens the weapon screen (Mjolnir / Stormbreaker Active or Inactive for R).
			client.setScreen(new com.projecthero.mod.client.gui.ThorWeaponScreen());
		} else if (down && !maxSteelTransformWasDown && client.player != null && client.screen == null
				&& punisherOwnsN(client.player)) {
			// v0.15.18: Punisher -- N opens the Tactical Satchel (it was R; R is Target Designation now).
			ClientPlayNetworking.send(new com.projecthero.mod.network.PunisherActionPayload(
					com.projecthero.mod.network.PunisherActionPayload.Action.OPEN_SATCHEL));
		} else if (down && !maxSteelTransformWasDown && (mutationHasUtility(client, 8)
				|| (Screen.hasShiftDown() && mutationSelected(client)))) {
			// v0.13.22: nothing else owns N -- it is the selected mutation's Utility 2.
			// v0.14.5: a six-key mutation (no H / N, e.g. Super Strength) still sends Sneak+N so power combos fire.
			pressUtility(8);
		} else if (down && !maxSteelTransformWasDown && !Screen.hasShiftDown() && client.player != null && client.screen == null && !mutationSelected(client)
				&& com.projecthero.mod.ironman.TonyStark.hasPower(client.player)) {
			// v0.18.11 (user: "N is all your other suits"): the Armour menu, in a suit or not (with the Extremis virus: above)
			ClientPlayNetworking.send(new com.projecthero.mod.network.SuitOrderPayload(com.projecthero.mod.network.SuitOrderPayload.OPEN, "", 0, ""));
		} else if (down && !maxSteelTransformWasDown && Screen.hasShiftDown()
				&& com.projecthero.mod.client.ironman.StarkGearClient.ownsSneakN(client)) {
			// v0.15.1: nothing else owns Shift+N and the glasses are still on (power lost) -- the screen to take them off.
			com.projecthero.mod.client.ironman.StarkGearClient.requestOpen();
		}
		if (!down && novaHelmetRemoveHeld) {
			novaHelmetRemoveHeld = false;
			if (client.getConnection() != null) {
				ClientPlayNetworking.send(new com.projecthero.mod.nova.network.NovaActionPayload(
						com.projecthero.mod.nova.network.NovaActionPayload.Action.HELMET_REMOVE_STOP));
			}
		}
		if (!down && glRingRemoveHeld) {
			glRingRemoveHeld = false;
			ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternActionPayload(
					com.projecthero.mod.network.GreenLanternActionPayload.Action.RING_REMOVE_STOP));
		}
		maxSteelTransformWasDown = down;
	}

	private static boolean wearingAnyIronMan(net.minecraft.world.entity.player.Player player) {
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			if (player.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
				return true;
			}
		}
		return false;
	}

	/** P: the squad screen. Opens for everyone -- it explains how to start a squad if you have none. */
	private static void handleSquadMenu(Minecraft client) {
		boolean down = ModKeyBindings.SQUAD_MENU.isDown();
		if (down && !squadMenuWasDown && client.screen == null) {
			client.setScreen(new com.projecthero.mod.client.gui.SquadScreen());
		}
		squadMenuWasDown = down;
	}

	/** v0.16.2: , opens the Flight Mode menu (Regular / Physics flight). Opens for everyone, flying or not. v0.18.8: now the comma menu, with Armour and Title tabs. */
	private static void handleFlightMode(Minecraft client) {
		boolean down = ModKeyBindings.FLIGHT_MODE.isDown();
		if (down && !flightModeWasDown && client.screen == null) {
			client.setScreen(new com.projecthero.mod.client.gui.CommaMenuScreen());
		}
		flightModeWasDown = down;
	}

	private static void handlePowerInfo(Minecraft client) {
		boolean down = ModKeyBindings.POWER_INFO.isDown();
		if (down && !powerInfoWasDown) {
			// v0.14.26: wearing Iron Man armour, I shows the suit's spec sheet instead
			if (client.player != null && com.projecthero.mod.client.gui.IronManSuitInfoScreen.wornSuit(client.player) != null) {
				client.setScreen(new com.projecthero.mod.client.gui.IronManSuitInfoScreen());
			} else {
				client.setScreen(com.projecthero.mod.client.gui.PowerInfoScreen.create()); // v0.17.2: the Omnitrix gets the vanilla-styled menu
			}
		}
		powerInfoWasDown = down;
	}

	/**
	 * Thor flight -- unchanged: double-tap the vanilla jump key while holding Mjolnir. See the long
	 * note this method carried before the universal-input refactor; nothing about it changed.
	 */
	/**
	 * v0.17.5: while the Symbiote suit owns the keys over a Primary, the double-tap jump only means the Symbiote Wings (the Primary's
	 * flights wait until the suit is off, as its other keys do).
	 */
	private static void handleSymbioteDoubleJump(Minecraft client, LocalPlayer player) {
		if (ticksSinceJumpPress != Integer.MAX_VALUE) {
			ticksSinceJumpPress++;
		}
		boolean jumpDown = client.options.keyJump.isDown();
		boolean pressed = jumpDown && !jumpWasDown;
		jumpWasDown = jumpDown;
		if (!pressed) {
			return;
		}
		boolean doubleTap = ticksSinceJumpPress <= DOUBLE_JUMP_WINDOW_TICKS;
		ticksSinceJumpPress = 0;
		if (doubleTap && petMountFlies(player)) {
			return;
		}
		if (doubleTap && com.projecthero.mod.client.symbiote.SymbioteWingsClient.wantsWings(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.symbiote.SymbioteWingsClient.requestWings();
		}
	}

	/** v0.18.11: riding a mount in an Iron Man suit, the double tap is the mount's, whatever the rider can do themselves (the server checks). */
	private static boolean petMountFlies(LocalPlayer player) {
		if (!com.projecthero.mod.client.ironman.PetFlightClient.mounted(player)) {
			return false;
		}
		ticksSinceJumpPress = Integer.MAX_VALUE;
		ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
				com.projecthero.mod.network.IronManActionPayload.Action.TOGGLE_FLIGHT));
		return true;
	}

	private static void handleDoubleJump(Minecraft client, LocalPlayer player) {
		if (ticksSinceJumpPress != Integer.MAX_VALUE) {
			ticksSinceJumpPress++;
		}

		boolean jumpDown = client.options.keyJump.isDown();
		boolean pressed = jumpDown && !jumpWasDown;
		jumpWasDown = jumpDown;
		if (com.projecthero.mod.client.ironman.extremis.AirJump.tick(player, pressed)) { // v0.18.11: Space again in the air, in the Extremis inner suit
			ticksSinceJumpPress = Integer.MAX_VALUE;
			return;
		}

		if (!pressed) {
			return;
		}

		boolean doubleTap = ticksSinceJumpPress <= DOUBLE_JUMP_WINDOW_TICKS;
		ticksSinceJumpPress = 0;

		if (!doubleTap) {
			return;
		}

		if (petMountFlies(player)) {
			return;
		}
		// v0.18.11: in a squad mate's Iron Man suit the double tap is that suit's, whatever power they have (the server checks)
		if (com.projecthero.mod.ironman.entity.LentFlight.suitId(player) != null) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			if (!player.onGround()) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
						com.projecthero.mod.network.IronManActionPayload.Action.TOGGLE_FLIGHT));
			}
			return;
		}

		// v0.17.5: the Falcon gear is a Secondary power that owns the moveset while worn -- its take-off comes before any Primary's
		if (com.projecthero.mod.falcon.Falcon.ownsKeys(player)) {
			if (com.projecthero.mod.client.falcon.FalconFlightClient.wantsTakeOff(player)) {
				ticksSinceJumpPress = Integer.MAX_VALUE;
				com.projecthero.mod.client.falcon.FalconFlightClient.takeOff();
			}
			return;
		}

		// v0.17.5 (user): the Symbiote Wings -- a Normal host with the suit on double-taps Space in the air (server re-validates). The
		// suit is on, so this host's own flights (if any) are the Primary's, and those wait while the suit owns the keys anyway.
		if (com.projecthero.mod.client.symbiote.SymbioteWingsClient.wantsWings(player)
				&& com.projecthero.mod.symbiote.Symbiote.hasSymbiote(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.symbiote.SymbioteWingsClient.requestWings();
			return;
		}

		// Thor: double-tap jump while airborne + holding Mjolnir. v0.18.5: or with no weapon in hand (the limited storm flight,
		// ThorStormFlight; the server decides whether the 10 s wait refuses it), and always to land a Thor flight.
		if (!player.onGround() && (ThorPowers.wieldsThorWeapon(player) || ThorPowers.isFlying(player)
				|| com.projecthero.mod.power.ThorStormFlight.eligible(player))) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new ThorActionPayload(ThorActionPayload.Action.TOGGLE_FLIGHT));
			return;
		}

		// v0.17.7 Thor x Super Soldier: a Super Soldier with a lent Mjolnir / Stormbreaker -- double-tap Space in the air takes off / lands
		if (com.projecthero.mod.client.worthy.WorthyClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.worthy.WorthyClient.toggleFlight();
			return;
		}

		// v0.17.5 rework: the Sentry -- double-tap Space takes off / lands, Sentry and merged with the Void alike (server re-validates)
		if (com.projecthero.mod.client.sentry.SentryClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.sentry.SentryClient.toggleFlight();
			return;
		}

		// v0.18.11: the Viltrumite power, the same (the server checks)
		if (!player.onGround() && com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(com.projecthero.mod.viltrumitepower.network.VpFlightPayload.INSTANCE);
			return;
		}

		// v0.14.8: the Kryptonian -- double-tap jump in the air takes off / drops out of flight (server re-validates).
		if (!player.onGround() && com.projecthero.mod.kryptonian.Kryptonian.hasPower(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.kryptonian.network.KryptonianActionPayload(
					com.projecthero.mod.kryptonian.network.KryptonianActionPayload.Action.TOGGLE_FLIGHT));
			return;
		}

		// v0.17.3: Shazam -- double-tap Space in the air while transformed takes off / drops out of flight (server re-validates).
		// Ahead of the other heroes: a Shazam Family member's own power steps aside while the borrowed lightning is on.
		if (com.projecthero.mod.client.shazam.ShazamClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.shazam.ShazamClient.toggleFlight();
			return;
		}

		// v0.17.3 (user): the Saiyan -- double-tap jump in the air takes off / drops out of flight (server re-validates).
		if (com.projecthero.mod.client.saiyan.SaiyanClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.saiyan.SaiyanClient.toggleFlight();
			return;
		}

		// v0.17.3: Starfire -- double-tap Space in the air takes off / lands (server re-validates).
		if (com.projecthero.mod.client.starfire.StarfireClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.starfire.StarfireClient.toggleFlight();
			return;
		}
		// v0.17.3: Raven -- double-tap Space in the air takes off / lands (calm levitation; the server re-validates)
		if (com.projecthero.mod.client.raven.RavenClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.raven.RavenClient.toggleFlight();
			return;
		}

		// v0.18.11: Doom's Armour -- double-tap Space in the air, in either mode
		if (com.projecthero.mod.client.doomarmour.DoomArmourClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.doomarmour.DoomArmourClient.toggleFlight();
			return;
		}
		// v0.17.3: Doctor Fate -- double-tap Space in the air with the helmet on (server re-validates)
		if (com.projecthero.mod.client.doctorfate.DoctorFateClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.doctorfate.DoctorFateClient.toggleFlight();
			return;
		}
		// v0.17.3: Vision -- double-tap Space in the air takes off / lands (server re-validates)
		if (com.projecthero.mod.client.vision.VisionClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.vision.VisionClient.toggleFlight();
			return;
		}
		// v0.18.2: Rogue, once she is Awakened
		if (com.projecthero.mod.client.rogue.RogueClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.rogue.RogueClient.toggleFlight();
			return;
		}
		// v0.18.2: Adam Warlock -- double-tap Space in the air takes off / lands (server re-validates)
		if (com.projecthero.mod.client.adamwarlock.AdamWarlockClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.adamwarlock.AdamWarlockClient.toggleFlight();
			return;
		}

		// v0.17.3 (user): Undead -- double-tap jump in the air blows off his hands and feet and flies on the blood jets / lands
		// (server re-validates). Dropping out works from anywhere (the jets keep him off the ground anyway).
		if (com.projecthero.mod.undead.Undead.hasPower(player)
				&& (!player.onGround() || com.projecthero.mod.undead.UndeadFlight.isFlying(player))) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.network.UndeadFlightPayload());
			return;
		}

		// v0.17.1: the Silver Surfer -- double-tap jump in the air calls the board up under his feet / drops it (server re-validates).
		if (!player.onGround() && com.projecthero.mod.silversurfer.SilverSurfer.hasPower(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.silversurfer.network.SilverSurferActionPayload(
					com.projecthero.mod.silversurfer.network.SilverSurferActionPayload.Action.TOGGLE_SURF));
			return;
		}

		// v0.16.5 (user): Cyborg -- double-tap jump in the air builds the jetpack and takes off / lands (server re-validates).
		if (!player.onGround() && com.projecthero.mod.cyborg.Cyborg.hasPower(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.cyborg.network.CyborgActionPayload(
					com.projecthero.mod.cyborg.network.CyborgActionPayload.Action.TOGGLE_FLIGHT));
			return;
		}

		// (v0.17.1's Falcon take-off moved to the top in v0.17.5: the gear is a Secondary power that goes before every Primary)

		// v0.16.5 (user): Blue Beetle -- double-tap jump in the air while suited takes off / drops out of flight (server re-validates).
		if (com.projecthero.mod.client.bluebeetle.BlueBeetleClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.bluebeetle.BlueBeetleClient.toggleFlight();
			return;
		}

		// v0.15.13: Nova -- double-tap jump in the air while suited takes off / drops out of flight (server re-validates).
		if (com.projecthero.mod.client.nova.NovaClient.wantsFlightToggle(player)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			com.projecthero.mod.client.nova.NovaClient.toggleFlight();
			return;
		}

		// "changes 22": bare Repulsor boots. Anyone can wear one -- no Tony Stark power, no suit -- so
		// this is checked before the power gate below. Airborne double-tap toggles the boots' flight,
		// exactly like the suit's; the boots land themselves on ground contact.
		if (!player.onGround() && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)
				.is(com.projecthero.mod.ironman.item.IronManItems.REPULSOR)) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
					com.projecthero.mod.network.IronManActionPayload.Action.TOGGLE_FLIGHT));
			return;
		}

		// Iron Man: same gesture. Airborne + wearing a suit -> repulsor flight; grounded + not wearing
		// but has developed a suit -> summon it. Server re-validates power / suit / energy.
		com.projecthero.mod.ironman.data.TonyStarkState stark =
				player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, null);
		// Guards the Iron Man gesture rather than early-returning -- an early return here used to skip
		// every check below it (including Green Lantern's, further down), so any player without Tony
		// Stark power could never double-tap-jump into Ring Flight at all.
		if (stark != null && stark.hasPower) {
			boolean wearingIronMan = isWearingIronMan(player);
			if (!player.onGround() && wearingIronMan) {
				ticksSinceJumpPress = Integer.MAX_VALUE;
				ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
						com.projecthero.mod.network.IronManActionPayload.Action.TOGGLE_FLIGHT));
				return; // v0.14.21: handled -- don't fall through to the Green Lantern ring-flight check below
			} else if (player.onGround() && player.isShiftKeyDown() && !wearingIronMan
					&& stark.builtSuits.stream().anyMatch(id -> id.indexOf('/') < 0)) {
				// "changes 22": the ground summon gesture now needs SNEAK + double-tap jump.
				//
				// The airborne half of this method is safe because ordinary movement never puts two jump
				// presses in the air inside the 7-tick window. The grounded half was not: two hops in a
				// third of a second is just... running. Any Tony Stark player who bunny-hopped, or who got
				// knocked back and mashed jump to get moving again, silently called their armour in -- which
				// is exactly the "an armour gets called to me when I get hit" report. Worse, a rapid string
				// of jumps re-fires it, because a double-tap that does nothing still leaves the timer at 0
				// and so makes the NEXT tap a double-tap too.
				//
				// Sneaking is never part of a jump you did not mean, so gating on it removes the accident
				// without removing the gesture. `C` remains the ordinary way to call the armour.
				ticksSinceJumpPress = Integer.MAX_VALUE;
				ClientPlayNetworking.send(new com.projecthero.mod.network.IronManActionPayload(
						com.projecthero.mod.network.IronManActionPayload.Action.SUMMON_SUIT));
				return;
			}
		}

		// Green Lantern (v0.11.5): Ring Flight moved off the X ability slot to this same double-tap-jump
		// gesture (X now fires Ring Grapple instead) -- airborne only, toggles on or off either way.
		// Server re-validates power/context/energy in GreenLanternAbilityManager#toggleFlight.
		com.projecthero.mod.greenlantern.data.GreenLanternState lantern =
				player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.GREEN_LANTERN_STATE, null);
		if (lantern != null && lantern.hasPower && !player.onGround()) {
			ticksSinceJumpPress = Integer.MAX_VALUE;
			ClientPlayNetworking.send(new com.projecthero.mod.network.GreenLanternActionPayload(
					com.projecthero.mod.network.GreenLanternActionPayload.Action.TOGGLE_FLIGHT));
		}
	}

	private static boolean isWearingIronMan(LocalPlayer player) {
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			if (player.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
				return true;
			}
		}
		return false;
	}
}
