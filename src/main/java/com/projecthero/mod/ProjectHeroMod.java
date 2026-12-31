package com.projecthero.mod;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.diagnostics.TickWatchdog;
import com.projecthero.mod.entity.ModEntityTypes;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.PowerPassives;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.hero.power.HeroDamageRules;
import com.projecthero.mod.hero.power.HeroFlight;
import com.projecthero.mod.hero.power.HeroPowerHandlers;
import com.projecthero.mod.hero.power.TempBlocks;
import com.projecthero.mod.hero.device.ModDevices;
import com.projecthero.mod.hero.item.HeroPackItems;
import com.projecthero.mod.hero.mutation.ModBrewing;
import com.projecthero.mod.hero.mutation.ModMobEffects;
import com.projecthero.mod.hero.mutation.ModSerums;
import com.projecthero.mod.hero.mutation.MutationManager;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.network.ModNetworking;
import com.projecthero.mod.power.ThorPassives;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.sound.ProjectHeroSounds;
import com.projecthero.mod.worldgen.CraterAmbience;
import com.projecthero.mod.worldgen.ModStructurePieceTypes;
import com.projecthero.mod.worldgen.ModStructureTypes;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.resources.ResourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ProjectHeroMod implements ModInitializer {
	public static final String MOD_ID = "projecthero";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		// Widen the shared MAX_HEALTH attribute ceiling before anything else touches it -- the Titan
		// needs a genuine 1500 HP pool, past vanilla's silent 1024 clamp. See TitanHealthCap's javadoc.
		com.projecthero.mod.titan.TitanHealthCap.initialize();
		HeroConfig.load();
		com.projecthero.mod.event.EventConfig.load();
		com.projecthero.mod.titan.TitanConfig.load();
		// v0.12.31: Titan Shifter balance config (read before its entity type is built -- it sets the hit-box).
		com.projecthero.mod.titanshifter.TitanShifterConfig.load();
		com.projecthero.mod.hulk.HulkConfig.load();
		com.projecthero.mod.allmight.AllMightConfig.load(); // v0.16.7: the One For All timer (20 minutes)
		com.projecthero.mod.behemoth.BehemothConfig.load();
		com.projecthero.mod.horde.HordeConfig.load(); // v0.14.20: horde boss health
		com.projecthero.mod.carnage.CarnageConfig.load(); // v0.14.25: Carnage spawn + health
		com.projecthero.mod.dampener.DampenerConfig.load(); // v0.18.11: Power Dampener and Power Cuffs
		com.projecthero.mod.crime.CrimeConfig.load(); // v0.16.2: street crime (frequency, the four kinds, rewards)
		com.projecthero.mod.city.CityConfig.load(); // v0.16.2 City part B: repair, cops, doctor, firefighter, bank, newspaper
		com.projecthero.mod.sentinel.SentinelConfig.load(); // v0.15.1: the Sentinel Purge (read before its entity types)
		com.projecthero.mod.ultron.UltronConfig.load(); // v0.15.12: the Ultron Uprising (read before its entity types)
		com.projecthero.mod.frostgiant.FrostGiantConfig.load(); // v0.16.1: the Frost Giant Assault (read before its entity types)
		com.projecthero.mod.ultron.contagion.ContagionConfig.load(); // v0.16.1: the Ultron Contagion (read before its entity types)
		com.projecthero.mod.incursion.IncursionConfig.load(); // v0.18.11: The Incursion
		com.projecthero.mod.galactus.GalactusConfig.load(); // v0.16.1: Galactus: The Devourer (read before its entity types)
		com.projecthero.mod.doomsday.DoomsdayConfig.load(); // v0.17.2: Doomsday (read before its entity types)
		// v0.13.18: the Darkseid Raid (read before its entity types -- they take attributes and hit-box scale from it).
		com.projecthero.mod.darkseid.DarkseidConfig.load();
		com.projecthero.mod.spider.SpiderManConfig.load(); // v0.16.1: the Spider-Man revamp (web structures, the 18 moves)
		ModAttachments.initialize();
		com.projecthero.mod.flight.FlightBoost.initialize(); // v0.18.2: the one flight boost (double press of the sprint key)
		ModItems.initialize();
		com.projecthero.mod.saiyan.SaiyanSounds.initialize(); // v0.17.3: the Saiyan power's synthesised sounds
		IronManItems.initialize();
		com.projecthero.mod.ironman.ability.IronManCenturionBlades.initialize(); // v0.16.7 (user): the Mk VII blades' melee sweep
		com.projecthero.mod.ironman.ability.era1.IronManEraOne.initialize(); // v0.16.7 Era I: the moves' ticks + hooks register at startup
		com.projecthero.mod.ironman.IronManThrusterParticles.register(); // v0.16.7 (user): repulsor thrust / air-jet puffs
		IronManBlocks.initialize();
		com.projecthero.mod.ironman.crate.SuitCrateBlocks.initialize(); // v0.16.7 (user) Era I: the Suit Crate block's sneak-use hook
		com.projecthero.mod.ironman.furnace.StarkFurnaces.initialize(); // v0.14.26: Stark Furnace / Smelter / Smoker
		com.projecthero.mod.ironman.sorter.StarkSorter.initialize(); // v0.14.16: Stark Sorting Station + Sorter Bot
		IronManSuits.initialize();
		IronManEntityTypes.initialize();
		com.projecthero.mod.ironman.drone.IronManDrones.initialize(); // v0.14.29 agent E: Remote Pilot
		com.projecthero.mod.ironman.extremis.Extremis.initialize(); // v0.18.11: the Extremis virus
		com.projecthero.mod.ironman.gear.StarkGear.initialize(); // v0.15.1: Stark Glasses / Stark Gear slot
		com.projecthero.mod.ironman.suit.MicroRepeaterCall.initialize(); // v0.17.7 (user): Subdermal Micro-Repeaters call safety
		com.projecthero.mod.ironman.suit.IronManManualSuitUp.initialize(); // v0.15.11: hand-built suit-up safety hooks
		com.projecthero.mod.ironman.suit.PortableDeploy.initialize(); // v0.16.7 (user) Era II: portable-form safety hooks
		com.projecthero.mod.ironman.ability.IronManSneakC.initialize(); // v0.18.11 (user): each suit's Sneak+C attack
		com.projecthero.mod.ironman.ability.era1.sneakc.EraTwoSneakC.initialize(); // v0.18.11 (user): the Mk VI-IX Sneak+C attacks
		com.projecthero.mod.ironman.ability.IronManHKey.initialize(); // v0.18.11 (user): H = helmet / step out / take off / call
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.initialize(); // v0.17.7 (user): the Sentry Mode hold
		com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC.initialize(); // v0.18.11: the Sentry Age Sneak+C moves
		com.projecthero.mod.ironman.entity.HulkbusterPodEntity.initialize(); // v0.16.7 (user): finish a mid-air build on logout
		com.projecthero.mod.ironman.HulkbusterInnerSuit.initialize(); // v0.16.7 (user): the suit worn under a Hulkbuster (death drop)
		ModEntityTypes.initialize();
		ProjectHeroSounds.initialize();
		com.projecthero.mod.spider.item.SpiderItems.initialize();
		com.projecthero.mod.maxsteel.item.MaxSteelItems.initialize();
		com.projecthero.mod.maxsteel.entity.MaxSteelEntityTypes.initialize();
		com.projecthero.mod.greenlantern.entity.GreenLanternEntityTypes.initialize(); // v0.14.3
		com.projecthero.mod.spider.entity.SpiderEntityTypes.initialize();
		com.projecthero.mod.spider.SpiderSuitV2.initialize(); // v0.16.2: Suit v2 -- Web Wings glide + Trip Mine
		com.projecthero.mod.symbiote.block.SymbioteBlocks.initialize();
		com.projecthero.mod.symbiote.entity.SymbioteEntityTypes.initialize();
		com.projecthero.mod.symbiote.item.SymbioteHostItems.initialize();
		com.projecthero.mod.symbiote.SymbioteParticles.register(); // v0.17.5 round 2: saliva drips + suit-up goo droplets
		com.projecthero.mod.titan.entity.TitanEntityTypes.initialize();
		com.projecthero.mod.firearm.GunSounds.initialize(); // v0.15.16: before the firearms reference them
		com.projecthero.mod.firearm.GunFx.initialize();
		com.projecthero.mod.firearm.item.FirearmItems.initialize();
		com.projecthero.mod.punisher.item.PunisherItems.initialize();
		com.projecthero.mod.punisher.entity.PunisherEntityTypes.initialize();
		com.projecthero.mod.greenlantern.item.GreenLanternItems.initialize();
		com.projecthero.mod.wolverine.item.WolverineItems.initialize();
		com.projecthero.mod.thorarmor.ThorArmorItems.initialize();
		com.projecthero.mod.allmight.item.AllMightItems.initialize();
		com.projecthero.mod.hulk.item.HulkItems.initialize();
		com.projecthero.mod.hulk.gladiator.GladiatorItems.initialize(); // v0.15.3: Gladiator Hulk gear
		com.projecthero.mod.hulk.gladiator.GladiatorGear.initialize(); // v0.15.3: Gladiator Gear slots / menu
		// v0.14.8: Super Soldier -- serum items, the potion-trio recipe, the thrown shield, the damage rules
		com.projecthero.mod.supersoldier.SuperSoldierSetup.initialize();
		com.projecthero.mod.moonknight.item.MoonKnightItems.initialize();
		com.projecthero.mod.moonknight.MoonKnightSuit.initialize();
		com.projecthero.mod.moonknight.MoonKnightDamage.initialize();
		com.projecthero.mod.power.WeaponCombo.initialize(); // v0.14.20: Mjolnir / Stormbreaker 3-hit melee combo
		// Moon Knight Phase 7: the Scarab of Khonshu, the Altar of Khonshu (+ block entity) and the ritual's hooks.
		com.projecthero.mod.moonknight.temple.KhonshuTemple.initialize();
		// Moon Knight Phase 3-4: the Crescent Dart entity + the Truncheon's "never lies in the world" rule
		com.projecthero.mod.moonknight.entity.MoonKnightEntities.initialize();
		// Moon Knight Phases 5 + 6: C Alters (Steven loot, Scholar's Sight payload) and V Khonshu (FX payload, resurrection shield)
		com.projecthero.mod.moonknight.ability.MoonKnightAlters.initialize();
		com.projecthero.mod.moonknight.ability.MoonKnightKhonshu.initialize();
		com.projecthero.mod.hulk.entity.HulkEntities.initialize();
		// v0.14.8: the Kryptonian -- meteor blocks / items / entity, damage rules, flight payload, lifecycle hooks, meteor event
		com.projecthero.mod.kryptonian.KryptonianMod.initialize();
		// v0.15.13: Nova -- the Nova Corps Helmet, the Centurion, damage rules, payloads, lifecycle hooks
		com.projecthero.mod.nova.NovaMod.initialize();
		// v0.16.5: Ghost Rider -- Mephisto's Contract (+ loot), the Hell Cycle, damage / guilt rules, payloads, lifecycle hooks
		com.projecthero.mod.ghostrider.GhostRiderMod.initialize();
		// v0.17.2: Stands -- the Stand Arrow (+ loot), sounds, payloads, the time stop, damage rules, lifecycle hooks
		com.projecthero.mod.stand.StandMod.initialize();
		// v0.16.6: the Miraculous Kwamis -- Tikki / Ladybug, Plagg / Cat Noir, Trixx / Rena Rouge (core + three kits)
		com.projecthero.mod.miraculous.MiraculousMod.initialize();
		com.projecthero.mod.dinocharge.DinoCharge.initialize(); // v0.18.7: Power Rangers Dino Charge, its own power (was inside MiraculousMod)
		// v0.16.7: the Quirks -- Hellflame, Overhaul, Engine, Dark Shadow, Erasure, Explosion, Zero Gravity (core + seven kits)
		com.projecthero.mod.quirk.QuirkMod.initialize();
		// v0.16.6: the spawn-in callings -- 5% the Green Lantern ring, else 5% a Miraculous, offered on a player's first spawn
		com.projecthero.mod.calling.SpawnCallings.initialize();
		// v0.16.5: Cyborg -- damage rules, payloads, lifecycle hooks (the Mother Box grants it)
		com.projecthero.mod.cyborg.CyborgMod.initialize();
		// v0.17.1: the Falcon -- the craftable gear, Redwing, damage rules, flight payload, lifecycle hooks
		com.projecthero.mod.falcon.FalconMod.initialize();
		// v0.18.11: Ant-Man -- the suits, Pym Particles, the workbench, the ants and anthills, the H / N payload, damage rules
		com.projecthero.mod.antman.AntManMod.initialize();
		// v0.17.1: the Silver Surfer -- the attachment, the thrown board, damage rules, payloads, lifecycle (the board grants it)
		com.projecthero.mod.silversurfer.SilverSurferMod.initialize();
		// v0.17.1: the Speed Force Speedster -- the attachment, the Tachyon Device, damage rules, the fx payload, lifecycle
		com.projecthero.mod.speedforce.SpeedForceMod.initialize();
		// v0.17.1: the Omnitrix (Ben 10) -- the watch, its meteor, the Containment Pod, the alien framework and the first aliens
		com.projecthero.mod.hero.ReleaseGate.initialize(); // v0.18.2: the held-back features' load condition (projecthero:preview_enabled)
		com.projecthero.mod.omnitrix.OmnitrixMod.initialize();
		// v0.16.5: Blue Beetle -- the Scarab (+ pyramid loot), drones, damage rules, payload, lifecycle hooks
		com.projecthero.mod.bluebeetle.BlueBeetleMod.initialize();
		com.projecthero.mod.blackpanther.BlackPantherMod.initialize(); // v0.17.3
		com.projecthero.mod.doomarmour.DoomArmourMod.initialize(); // v0.18.11: Doom's Armour
		com.projecthero.mod.undead.UndeadMod.initialize(); // v0.17.3
		com.projecthero.mod.cinematic.Cinematics.initialize(); // v0.18.5: the shared cinematic camera system
		com.projecthero.mod.saiyan.SaiyanMod.initialize(); // v0.17.3
		com.projecthero.mod.spin.SpinSounds.initialize(); // v0.17.3 the Spin
		com.projecthero.mod.spin.SpinItems.initialize();
		com.projecthero.mod.spin.SpinMod.initialize(); // v0.17.3: the Spin (the Spin) -- the ball, loot, damage, payload
		com.projecthero.mod.starfire.StarfireMod.initialize(); // v0.17.3: Starfire -- items, Starstone, damage, flight payload
		com.projecthero.mod.titans.TitansTogether.initialize(); // v0.17.3: Titans Together (squad bonus)
		com.projecthero.mod.raven.RavenMod.initialize(); // v0.17.3: Raven (Teen Titans) -- items, entities, loot, damage, payloads
		com.projecthero.mod.beastboy.BeastBoyMod.initialize(); // v0.17.3: Beast Boy -- serum, green ocelot, form health, payloads
		com.projecthero.mod.shazam.ShazamMod.initialize(); // v0.17.3: Shazam -- the word, the Wizard, damage, flight payload
		com.projecthero.mod.doctorfate.DoctorFateMod.initialize(); // v0.17.3: Doctor Fate -- items, Tomb of Nabu, damage, payloads
		com.projecthero.mod.vision.VisionMod.initialize(); // v0.17.3: Vision -- the Synthezoid Cradle, damage, flight payload
		com.projecthero.mod.gambit.GambitMod.initialize(); // v0.18.2: Gambit -- cards, suit, dodge, Royal Flush, the pair rule with Rogue
		com.projecthero.mod.adamwarlock.AdamWarlockMod.initialize(); // v0.18.2: Adam Warlock -- the Birthing Pod, damage + cocoon death save, flight payload
		com.projecthero.mod.asta.AstaMod.initialize(); // v0.18.7: Asta -- the Lost Grimoire Tower, the grimoire, the Devil, the swords
		com.projecthero.mod.ghostgalleon.GhostGalleonMod.initialize(); // v0.18.7: Ghost Galleon Wreck (rare Tier 3 underwater dungeon)
		com.projecthero.mod.shangchi.ShangMod.initialize(); // v0.18.11: Shang-Chi -- the Ten Rings
		com.projecthero.mod.viltrumitepower.VpMod.initialize(); // v0.18.11: the power Viltrumite Blood gives
		com.projecthero.mod.arthur.ArthurMod.initialize(); // v0.18.2: Arthur Pendragon -- Excalibur, the Sword in the Stone, damage
		com.projecthero.mod.luffy.LuffyMod.initialize(); // v0.18.7: Luffy -- the Gum-Gum Fruit, the rubber body, seven Gears
		com.projecthero.mod.rogue.RogueMod.initialize(); // v0.18.2: Rogue -- her suit, the steal list, damage, flight payload, her place in the Mutant pool
		com.projecthero.mod.mutant.MutantMod.initialize(); // v0.18.2: the Mutants -- the X-Gene and its awakening scene
		com.projecthero.mod.worthy.WorthyMod.initialize(); // v0.17.7: Thor x Super Soldier -- lending Mjolnir / Stormbreaker, the lent-weapon kits
		com.projecthero.mod.combat.HeroToughness.initialize(); // v0.18.7: S-tier 80% cut factor + one no-fall-damage rule for the free fliers
		com.projecthero.mod.combat.HeroNaturalArmour.initialize(); // v0.18.7: shared natural diamond armour (20/8) for powers that register
		com.projecthero.mod.sentry.SentryMod.initialize(); // v0.17.5: Sentry & the Void -- serum, vat, void matter, gamerule, payloads
		com.projecthero.mod.beamclash.BeamClash.initialize(); // v0.17.3
		com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.initialize(); // v0.17.3: the Spirit Bomb (Shift+Z)
		com.projecthero.mod.saiyan.kit.SaiyanKit.initialize(); // v0.17.3 Saiyan revamp: the move kit (packet + its tick)
		com.projecthero.mod.saiyan.ape.SaiyanApe.initialize(); // v0.18.2: the Great Ape
		// v0.16.5: the Mannequin (player-shaped armour stand) and the ten-suit Wardrobe
		com.projecthero.mod.wardrobe.WardrobeMod.initialize();
		// v0.14.11: the Flash Suit and the Flash Ring (H packs the suit into the ring and lets it out again)
		com.projecthero.mod.flash.FlashSuit.initialize();
		com.projecthero.mod.thorarmor.ThorArmor.initialize();
		com.projecthero.mod.titanshifter.item.TitanShifterItems.initialize();
		com.projecthero.mod.titanshifter.entity.TitanShifterEntities.initialize();
		com.projecthero.mod.behemoth.BehemothItems.initialize();
		com.projecthero.mod.behemoth.entity.BehemothEntityTypes.initialize();
		com.projecthero.mod.oathbreaker.entity.OathbreakerEntityTypes.initialize();
		com.projecthero.mod.darkseid.DarkseidSounds.initialize();
		com.projecthero.mod.darkseid.entity.DarkseidEntityTypes.initialize();
		com.projecthero.mod.darkseid.item.DarkseidItems.initialize();
		com.projecthero.mod.hero.power.p05.GeoEntityTypes.initialize();
		Powers.initialize();
		HeroPowerHandlers.registerAll();
		// v0.13.22: the mutation revamp -- each batch registers its own entities, visual flags and HUD meters
		com.projecthero.mod.hero.revamp.RevampBatchA.init();
		com.projecthero.mod.hero.revamp.RevampBatchB.init();
		com.projecthero.mod.hero.revamp.RevampBatchC.init();
		com.projecthero.mod.hero.revamp.RevampBatchD.init();
		com.projecthero.mod.hero.revamp.RevampBatchE.init();
		// v0.14.5: Laser Vision / Super Strength / Super Regeneration / Super Speed reworks
		com.projecthero.mod.hero.revamp.v0145.LaserVisionV0145.init();
		com.projecthero.mod.hero.revamp.v0145.SuperStrengthV0145.init();
		com.projecthero.mod.hero.revamp.v0145.SuperRegenerationV0145.init();
		com.projecthero.mod.hero.revamp.v0145.SuperSpeedV0145.init();
		ModDevices.initialize();
		ModMobEffects.initialize();
		ModSerums.initialize();
		HeroPackItems.initialize();
		// v0.13.18: Prismatic / Mutagenic / Heroic serums -- a random power (any / Experimental / Hero-Tier).
		com.projecthero.mod.hero.item.RandomPowerSerumItem.initialize();
		com.projecthero.mod.loot.LootMod.initialize(); // v0.17.5: loot framework -- rarity, Hero Vault, materials, supplies, Locator
		com.projecthero.mod.gear.GearMod.initialize(); // v0.17.5: gear tiers I-IV -- gadgets, Hero Alloy / Vibranium / Celestial gear
		com.projecthero.mod.targetdummy.TargetDummyMod.initialize(); // v0.17.5 (user): the Target Dummy (infinite HP, damage stats)
		com.projecthero.mod.hero.HeroNames.initialize(); // v0.18.11 (user): a super suit changes your name to that hero
		com.projecthero.mod.waypoint.WaypointMod.initialize(); // v0.18.11 (user): the comma menu's waypoints, and the markers the game shows
		com.projecthero.mod.cosmetic.CosmeticsMod.initialize(); // v0.18.8 (user): comma menu Armour look + Title picker (synced attachments)
		com.projecthero.mod.backpack.BackpackMod.initialize(); // v0.17.5 (user): backpacks -- five tiers, worn on the back, Open Backpack key
		com.projecthero.mod.powerarmour.PowerArmourMod.initialize(); // v0.17.5 (user): Power Armour, a Secondary power (frames, cores, modules)
		ModBrewing.initialize();
		// v0.14.8: disabled experimental powers (Powers.ENABLED) -- reagent recipe condition + loot filter
		com.projecthero.mod.hero.PowerEnabledCondition.initialize();
		MutationManager.initialize();
		HeroDamageRules.initialize();
		com.projecthero.mod.ironman.IronManDamage.initialize();
		// Spider-Man: the Spider Sense dodge veto and the traversal fall rules are two more
		// ALLOW_DAMAGE listeners, registered exactly like Thor's and Iron Man's.
		com.projecthero.mod.spider.SpiderSense.initialize();
		com.projecthero.mod.spider.SpiderPassives.initialize();
		com.projecthero.mod.spider.SpiderMoves.initialize(); // v0.16.1: counter stance, Pulse dodge, air combo
		com.projecthero.mod.spider.SpiderFreerun.initialize(); // v0.16.2: Wall Run + swing tricks
		com.projecthero.mod.spider.SpiderWrap.initialize(); // v0.16.1: the Web Shot cocoon on a stuck target
		com.projecthero.mod.spider.SpiderStruggle.initialize(); // v0.16.4: cocooned players struggle free (alternate A / D)
		com.projecthero.mod.spider.SpiderFlyerTether.initialize(); // v0.18.7: web a flyer and swing from it (it mashes to break free)
		com.projecthero.mod.spider.SpiderCobwebs.initialize(); // v0.16.1: his cobwebs drop nothing when broken
		com.projecthero.mod.spider.SpiderSounds.initialize();
		com.projecthero.mod.maxsteel.MaxSteelDamage.initialize();
		com.projecthero.mod.punisher.Punisher.initialize();
		com.projecthero.mod.punisher.ability.PunisherWeaponAbilities.initialize(); // v0.15.18: after Punisher -- wraps its firearm hooks
		com.projecthero.mod.punisher.PunisherDamage.initialize();
		com.projecthero.mod.greenlantern.GreenLanternDamage.initialize();
		// v0.17.1 Lantern Ranks: Willpower XP from damage and kills
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			net.minecraft.server.level.ServerPlayer lantern = com.projecthero.mod.greenlantern.GreenLanternRanks.creditFor(source);
			if (lantern != null && entity != lantern) {
				com.projecthero.mod.greenlantern.GreenLanternRanks.onDamageDealt(lantern, taken);
			}
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			net.minecraft.server.level.ServerPlayer lantern = com.projecthero.mod.greenlantern.GreenLanternRanks.creditFor(source);
			if (lantern != null && entity != lantern) {
				com.projecthero.mod.greenlantern.GreenLanternRanks.onKill(lantern, entity);
			}
		});
		com.projecthero.mod.greenlantern.bind.GreenLanternBindings.initialize();
		com.projecthero.mod.greenlantern.GreenLanternArsenal.initialize();
		com.projecthero.mod.greenlantern.mech.GreenLanternMech.initialize(); // v0.17.1: the Hard-Light Mech
		com.projecthero.mod.stormbreaker.BifrostEntities.initialize(); // v0.17.1
		com.projecthero.mod.stormbreaker.BifrostTravel.initialize(); // v0.17.7: the Bifrost Travel cinematic (raise, beam, rise, descent)
		com.projecthero.mod.wolverine.Wolverine.initialize();
		com.projecthero.mod.titanshifter.TitanShifterDamage.initialize();
		com.projecthero.mod.titanshifter.TitanBoulders.initialize(); // v0.16.7: the Beast Titan's boulders
		com.projecthero.mod.allmight.AllMightDamage.initialize();
		com.projecthero.mod.allmight.AllMightPassOn.initialize(); // v0.16.6: passing on / lending One For All
		com.projecthero.mod.hulk.HulkDamage.initialize();
		com.projecthero.mod.hulk.GammaOverload.initialize();
		com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.initialize();
		com.projecthero.mod.greenlantern.GreenLanternTrial.initialize();
		com.projecthero.mod.symbiote.SymbioteDamageRules.initialize();
		com.projecthero.mod.symbiote.SymbioteHunger.initialize(); // v0.16.2: Black Suit Spider-Man's Hunger meter
		com.projecthero.mod.spider.SpiderStealth.initialize(); // v0.16.2: Spider-Man stealth
		com.projecthero.mod.spider.SpiderTakedown.initialize(); // v0.16.2: Inverted Takedown
		com.projecthero.mod.spider.SpiderPerfectDodge.initialize(); // v0.16.2: perfect dodge + counter
		com.projecthero.mod.symbiote.SymbioteVitalsManager.initialize();
		com.projecthero.mod.symbiote.trial.SymbioteTrial.initialize(); // v0.18.11: the mind trial
		com.projecthero.mod.symbiote.SymbioteAbilityManager.registerEvents(); // v0.17.5: the suit-on 3rd-punch knockback
		com.projecthero.mod.symbiote.monster.SymbioteMonster.registerEvents(); // v0.17.5: the Monster form (Shift+Z)
		com.projecthero.mod.symbiote.SymbioteAgentVenomAbilities.initialize();
		com.projecthero.mod.symbiote.SymbioteSuitColours.initialize(); // v0.17.5: the suit colour screen's payload
		// v0.14.4: Symbiote Pets (share / recall interaction, loyalty damage veto, goal re-install on load)
		com.projecthero.mod.symbiote.SymbiotePet.initialize();
		com.projecthero.mod.combat.SonicTriggers.initialize();
		com.projecthero.mod.combat.MeleeBonus.init(); // v0.17.7 (user): melee N bare, weapon + N for every power
		ModNetworking.initialize();
		com.projecthero.mod.ironman.scan.IronManScan.initialize(); // v0.16.7 (user): the Iron Man target scanner threat assessment
		// ---- Zombie Raid / world-event framework ----
		com.projecthero.mod.grave.item.GraveItems.initialize();
		com.projecthero.mod.event.entity.RaidEntityTypes.initialize();
		com.projecthero.mod.event.boss.BossPowers.initialize();
		com.projecthero.mod.event.EventTypes.initialize();
		// v0.14.12: the Horde blocks (zombie / skeleton / spider) and their mobs and bosses
		com.projecthero.mod.horde.Hordes.initialize();
		// v0.14.25: the Syndicate Bust (Police Scanner -> warehouse hideout -> five waves -> the Kingpin)
		com.projecthero.mod.syndicate.Syndicate.initialize();
		// v0.16.2: street crime near villages (muggings, break-ins, getaways, arson) -- the Syndicate's crooks, for any player
		com.projecthero.mod.crime.Crimes.initialize();
		com.projecthero.mod.dampener.DampenerMod.initialize(); // v0.18.11: Power Dampeners and Power Cuffs
		// v0.16.2 City part B: the City's systems (repair, City Cops, Doctors, Firefighters, the bank, the Daily Bulletin)
		com.projecthero.mod.city.City.initialize();
		// v0.14.25: Carnage (crimson meteor boss, his brood, Crimson Biomass)
		com.projecthero.mod.carnage.Carnage.initialize();
		// v0.15.1: the Sentinel Purge (Sentinel Drones, Sentinels, Master Mold, the Trask Signal)
		com.projecthero.mod.sentinel.SentinelPurge.initialize();
		// v0.15.12: the Ultron Uprising (Ultron Beacon -> relay pylons -> five waves -> Ultron Prime -> the Sentry)
		com.projecthero.mod.ultron.Ultron.initialize();
		// v0.16.1: the Frost Giant Assault (Jotunheim Rune Stone -> rift + blizzard + Rune Braziers -> five waves -> King Laufey -> Ymir)
		com.projecthero.mod.frostgiant.FrostGiants.initialize();
		// v0.16.1: Galactus: The Devourer (Herald's Beacon / cosmic signal -> the Silver Surfer -> the Worldship + Element Converters -> Galactus -> the Ultimate Nullifier)
		com.projecthero.mod.galactus.Galactus.initialize();
		com.projecthero.mod.entity.BigHitboxes.initialize(); // v0.17.4: area searches find giant hit-boxes (Galactus parts)
		com.projecthero.mod.doomsday.Doomsday.initialize(); // v0.17.2: Doomsday
		com.projecthero.mod.incursion.Incursion.initialize(); // v0.18.11: The Incursion (the Multiverse Gate, Heliodor)
		com.projecthero.mod.doctordoom.DoctorDoom.initialize(); // v0.18.7: Doctor Doom + the Doomsday Clock (and the Big Boss tally)
		com.projecthero.mod.event.entity.CursedZombieSpawns.initialize();
		com.projecthero.mod.grave.GraveboundEffect.initialize();
		com.projecthero.mod.grave.GraveboundEvents.initialize();
		com.projecthero.mod.worldgen.GraveyardTracker.initialize();
		// ---- Supervillain Village Raid ----
		com.projecthero.mod.event.raid.SupervillainRaidItems.initialize();
		com.projecthero.mod.event.raid.SupervillainRaidEvents.initialize();
		// ---- Darkseid Raid (Apokolips Invasion): death / server start+stop hooks. ----
		com.projecthero.mod.darkseid.raid.DarkseidRaidEvents.initialize();
		// The one and only command root: /projecthero, which assembles every hero/event subtree from
		// each command class's build().
		com.projecthero.mod.command.ProjectHeroCommand.initialize();
		// ---- Squads: friendly-fire suppression + the roster the squad screen (P) draws. ----
		com.projecthero.mod.squad.Squads.initialize();
		// v0.17.5: squad knockdowns -- a killing blow knocks a squad member down; a squadmate holds right-click to revive
		com.projecthero.mod.squad.SquadKnockdown.initialize();

		ModStructureTypes.initialize();
		ModStructurePieceTypes.initialize();
		com.projecthero.mod.alarm.AlarmMod.initialize(); // v0.17.7: shared alarm & stealth framework
		com.projecthero.mod.armor.TransformArmourLock.initialize(); // v0.18.2: no armour while a transformation is active
		com.projecthero.mod.armor.PowerlessArmour.initialize(); // v0.18.8: the gear / space / Mars armour is for players without powers
		com.projecthero.mod.hideout.HideoutMod.initialize(); // v0.17.5: Tier 3 villain hideouts
		com.projecthero.mod.prison.PrisonMod.initialize(); // v0.18.7: the Supervillain Prison (Tier 3 dungeon)
		com.projecthero.mod.vaultdungeon.VaultDungeonMod.initialize(); // v0.17.5: Tier 4 dungeon, The Vault
		com.projecthero.mod.subpen.SubPenMod.initialize(); // v0.18.7: underwater Tier 3 dungeon, the Sunken Submarine Pen
		com.projecthero.mod.skyfortress.SkyFortressMod.initialize(); // v0.17.7: Tier 4 dungeon, the Sky Fortress
		com.projecthero.mod.temple.TempleMod.initialize(); // v0.17.7: Tier 4 dungeon, the Ancient Temple (Ankhatep)
		com.projecthero.mod.coraltemple.CoralTempleMod.initialize(); // v0.18.7: underwater Tier 3 dungeon, the Coral Temple of the Tide
		com.projecthero.mod.kree.KreeWarshipMod.initialize(); // v0.18.7: Tier 4 dungeon, the Kree Warship (End outer islands)
		com.projecthero.mod.abyssalrig.AbyssalRigMod.initialize(); // v0.18.7: underwater Tier 4 dungeon, the Abyssal Research Rig (Doctor Benthos)
		com.projecthero.mod.leviathan.LeviathanMod.initialize(); // v0.18.7: underwater Tier 4 dungeon, Leviathan's Graveyard (the Bone Leviathan)
		com.projecthero.mod.atlantis.AtlantisMod.initialize(); // v0.18.7: Tier 4 dungeon, the Sunken Atlantean City (Charybdis)
		com.projecthero.mod.hellgate.HellGateMod.initialize(); // v0.18.7: Tier 4 dungeon, Mephisto's Hell Gate (Nether)
		com.projecthero.mod.dungeon.DungeonReset.initialize(); // v0.18.7: dungeon resets -- bosses, guards, loot and puzzles come back (gamerule projectheroDungeonResetDays)
		com.projecthero.mod.space.SpaceMod.initialize(); // v0.17.7: space travel -- the Moon, Mars, the ringed giant, the belt
		com.projecthero.mod.viltrumite.ViltrumiteMod.initialize(); // v0.18.7: the Viltrumite invasion (scout, outposts, bosses, Thragg)
		com.projecthero.mod.server.ServerRules.initialize(); // v0.18.2 (user): per-dimension world borders + dimension locks
		// v0.16.2 City part A: the City structure type + City Map trade (part B's CityBlocks registers the job-site blocks)
		com.projecthero.mod.city.CityWorldgen.initialize();
		com.projecthero.mod.incursion.latveria.Latveria.initialize(); // v0.18.11: The Incursion -- after the Cities, which choose their places first
		CraterAmbience.initialize();
		com.projecthero.mod.hammer.MjolnirSeer.initialize();
		com.projecthero.mod.thoracquire.ThorAcquire.initialize(); // v0.17.7: Valor, the Trial of Asgard, the lift, the Star Forge, the Living Branch
		com.projecthero.mod.shazam.journey.ShazamJourney.initialize(); // v0.17.7: how players get Shazam -- illusions, the subway, the train, the Rock of Eternity
		// v0.14.16: retires superseded (recalled) hammer copies wherever they are next observed
		com.projecthero.mod.hammer.MjolnirGuard.initialize();
		com.projecthero.mod.hammer.FarReturn.initialize(); // v0.18.11: Thor weapons on their way home through land nobody is near
		com.projecthero.mod.maxsteel.worldgen.SteelCrashAmbience.initialize();
		com.projecthero.mod.symbiote.worldgen.SymbioteWorldgen.initialize();

		// See TickWatchdog's own javadoc: this is a permanent, near-zero-cost anomaly detector wrapped
		// around exactly the per-player call a "the world sometimes completely freezes" report pointed
		// at, not temporary debug spam -- it stays silent unless a single call genuinely takes far
		// longer than anything in this path should.
		com.projecthero.mod.hero.power.ConjuredStructures.initialize();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			TempBlocks.tick(server);
			com.projecthero.mod.hero.power.ConjuredStructures.tick(server);
			com.projecthero.mod.hero.power.p26.MagneticHandlers.tick(server);
			com.projecthero.mod.hero.power.ComboMoves.tick(server);
			com.projecthero.mod.hero.revamp.RevampBatchA.serverTick(server);
			com.projecthero.mod.hero.revamp.RevampBatchB.serverTick(server);
			com.projecthero.mod.hero.revamp.RevampBatchC.serverTick(server);
			com.projecthero.mod.hero.revamp.RevampBatchD.serverTick(server);
			com.projecthero.mod.hero.revamp.RevampBatchE.serverTick(server);
			com.projecthero.mod.hero.revamp.v0145.LaserVisionV0145.serverTick(server);
			com.projecthero.mod.hero.revamp.v0145.SuperStrengthV0145.serverTick(server);
			com.projecthero.mod.hero.revamp.v0145.SuperRegenerationV0145.serverTick(server);
			com.projecthero.mod.hero.revamp.v0145.SuperSpeedV0145.serverTick(server);
			com.projecthero.mod.ironman.data.StarkSuitReturnQueue.tick(server);
			com.projecthero.mod.event.EventManager.tick(server);
			com.projecthero.mod.event.raid.PillagerSpySpawner.tick(server);
			com.projecthero.mod.titan.TitanSpawner.tick(server);
			com.projecthero.mod.behemoth.BehemothSpawner.tick(server);
			com.projecthero.mod.carnage.CarnageSpawner.tick(server);
			com.projecthero.mod.crime.CrimeScheduler.tick(server); // v0.16.2: natural street crime near villages
			com.projecthero.mod.sentinel.SentinelSpawner.tick(server); // v0.15.1
			com.projecthero.mod.ultron.UltronSpawner.tick(server); // v0.15.12 (natural trigger, off by default)
			com.projecthero.mod.ultron.MindStoneCharm.tick(server); // v0.15.12
			com.projecthero.mod.frostgiant.FrostGiants.serverTick(server); // v0.16.1: the cold, Ymir, the natural trigger, the orphan sweep
			com.projecthero.mod.galactus.Galactus.serverTick(server); // v0.16.1: converters, zones, the terrain revert, the cosmic signal
			com.projecthero.mod.doomsday.Doomsday.serverTick(server); // v0.17.2: the natural casket impact
			com.projecthero.mod.incursion.Incursion.serverTick(server); // v0.18.11: the scene, the countdown, Heliodor
			com.projecthero.mod.doctordoom.DoctorDoom.serverTick(server); // v0.18.7: the Doomsday Clock's scheduled start
			com.projecthero.mod.oathbreaker.OathbreakerSummon.tick(server);
			com.projecthero.mod.spider.SpiderWebs.tick(server);
			com.projecthero.mod.spider.SpiderCobwebs.tick(server); // v0.16.1: his temporary real cobwebs (orphan-safe ledger)
			com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.tick(server);
			// Once/sec, for every online player (not just bonded Green Lanterns) -- a traded, gifted or
			// chest-stashed hard-light tool can end up on anyone, not only the Lantern who deployed it.
			if (server.getTickCount() % 20 == 0) {
				com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.sweepLooseToolKitPieces(server);
			}
			com.projecthero.mod.greenlantern.GreenLanternTrial.tick(server);
			// v0.17.7: a player in a dimension held by a Time Slow (not the caster) sits this tick out, like the rest of it
			for (net.minecraft.server.level.ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!com.projecthero.mod.time.LevelTimeScale.holds(player)) {
					tickPlayerSystems(player);
				}
			}
		});

		// Every static server-side scratch collection in the mod (Iron Man "armour is travelling to you"
		// countdowns, crater ambience, temp blocks, conjured constructs, magnetic projectiles, shock /
		// shadow-bind markers) is dropped when the server stops, and the two markers nothing else owns
		// are swept periodically. A single-player client reuses this JVM for the next world it opens,
		// so without this the previous world stayed reachable -- see ServerStateReset for the full
		// write-up of the "it gets laggy after a long session" report this addresses.
		com.projecthero.mod.diagnostics.ServerStateReset.initialize();
		// v0.18.2: logs if the fix for the Fabric "attachment_sync_v1" multiplayer disconnect could not apply
		com.projecthero.mod.fabricfix.AttachmentSyncFix.initialize();
		// v0.16.1: the projectheroUniquePowers gamerule + its holder table, reconcile tick and join hook
		com.projecthero.mod.hero.UniquePowers.initialize();
		// v0.17.1: the shared superhero landing (Green Lantern, Kryptonian, Thor, Nova, the Surfer, Max Steel and the rest)
		com.projecthero.mod.flight.landing.HeroLanding.initialize();
		com.projecthero.mod.flight.FlightTouchdown.initialize(); // v0.17.7: touching down ends every flight (backstop)

		// Fall/lightning immunity for the Power of Thor.
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(ThorPassives::onAllowDamage);

		// (v0.17.7 user: Protocol Phoenix removed. v0.15.11: Iron Man armour drops on death like any other armour.)
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			// v0.18.2: nothing talks its way out of the Adamantium Chamber (the Symbiote included)
			if (source.is(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ADAMANTIUM_POISONING)) {
				return true;
			}
			if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
				// Max Steel: dying while unsuited pops an emergency totem -- the suit slams on around
				// the downed pilot (v0.6.17). Costs 150 T.U.R.B.O. Energy and 20 minutes of cooldown.
				boolean off = com.projecthero.mod.dampener.PowersOff.off(sp); // v0.18.11: no power saves a dampened player
				if (!off && com.projecthero.mod.maxsteel.MaxSteelTransform.tryEmergencyRevive(sp)) {
					return false;
				}
				// v0.11.15: the Symbiote refuses to let its host die -- at the cost of half its Biomass it
				// brings them back, throws everything within 20 blocks away and grants Resistance.
				if (!off && com.projecthero.mod.symbiote.Symbiote.tryResurrect(sp)) {
					return false;
				}
				// v0.13.19: Khonshu's Resurrection -- once per moon cycle, while suited
				if (!off && com.projecthero.mod.moonknight.MoonKnightDamage.tryResurrect(sp)) {
					return false;
				}
				// A web line must not still be drawn on a corpse -- drop the anchor as the player dies
				// rather than waiting for the respawn (spec section 39).
				com.projecthero.mod.spider.SpiderMan.clearTransient(sp);
				// v0.9.14: the Symbiote is a standalone power now -- its own teardown must run for EVERY
				// player, not only via SpiderMan.clearTransient (which only ever covered the Spider-Man
				// variant). Idempotent / harmless to call twice for a bonded Spider-Man.
				com.projecthero.mod.symbiote.Symbiote.clearTransient(sp);
				// Max Steel: drop the suit on death (the power itself is kept via copyOnDeath) so no
				// flight/speed/stealth state or attribute modifier survives onto the corpse or respawn.
				com.projecthero.mod.maxsteel.MaxSteel.clearTransient(sp);
				// Punisher: drop the roll window, his Target Designation mark and a Warzone call in progress (the
				// power itself is kept via copyOnDeath).
				com.projecthero.mod.punisher.Punisher.clearTransient(sp);
				// Green Lantern: active constructs vanish, the suit deactivates, flight/shield/dome end
				// (the power and Ring Charge/Mastery are kept via copyOnDeath).
				com.projecthero.mod.greenlantern.GreenLantern.clearTransient(sp);
				// Wolverine: Rage / Dash / queued strikes end with him (power and claw state are kept).
				com.projecthero.mod.wolverine.Wolverine.clearTransient(sp);
				// Titan Shifter: step out of the Titan onto the ground before dying (the unlock is kept).
				com.projecthero.mod.titanshifter.TitanShifter.forceEnd(sp, true);
				// All Might: queued smashes end and the conjured costume never drops (the power itself is kept).
				com.projecthero.mod.allmight.AllMight.onDeath(sp);
				// Hulk: nothing transient survives death (rage + the change reset on respawn; the power is kept).
				com.projecthero.mod.hulk.Hulk.clearTransient(sp);
				com.projecthero.mod.moonknight.MoonKnight.onDeath(sp);
				com.projecthero.mod.supersoldier.SuperSoldier.clearTransient(sp);
				// Thor: the conjured armour dies with its wearer (never drops, never survives keepInventory).
				com.projecthero.mod.thorarmor.ThorArmor.onDeath(sp);
			}
			return true;
		});

		// Symbiote Host: when the rare taken-over mob dies, the Symbiote leaps clear of the corpse as a
		// free-floating entity a Spider-Man can bond with.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
				com.projecthero.mod.symbiote.SymbioteHost.onDeath(entity));
		// v0.13.19 Moon Knight: hostile kills feed Vengeance.
		ServerLivingEntityEvents.AFTER_DEATH.register(com.projecthero.mod.moonknight.MoonKnight::onEntityKilled);

		// v0.12.31: from inside a Titan, veto every interaction -- attacking, breaking / placing / using blocks, using items,
		// interacting with entities (v0.17.7: Protocol Phoenix, which used this too, is gone).
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(
				(player, world, hand, entity, hit) -> titanFrozen(player)
						? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);

		// v0.15.11: an Iron Man melee hit seals an open faceplate
		com.projecthero.mod.ironman.IronManFaceplate.register();

		// Max Steel: a melee hit marks the player "in combat" (regen rate) and, in Turbo Strength Mode
		// while sprinting, triggers Heavy Punch.
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (player instanceof net.minecraft.server.level.ServerPlayer sp && com.projecthero.mod.maxsteel.MaxSteel.isTransformed(sp)) {
				com.projecthero.mod.maxsteel.MaxSteelDamage.onDealtDamage(sp);
				com.projecthero.mod.maxsteel.MaxSteelStrength.onMeleeHit(sp, entity);
				com.projecthero.mod.maxsteel.MaxSteelStealth.onOffensiveAction(sp);
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register(
				(player, world, hand, entity, hit) -> titanFrozen(player)
						? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(
				(player, world, hand, hit) -> titanFrozen(player)
						? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> titanFrozen(player)
				? net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand))
				: net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand)));
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register(
				(world, player, pos, state, be) -> !titanFrozen(player));

		// "changes 19": while the Mark 5's gauntlet blades are extended the pilot can't place blocks.
		// Read via the synced attachment so this fires client-side too (no place-then-revert flicker).
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) ->
				player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_BLADES, false)
						&& player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem
						? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);

		// Safety nets for state that outlives (or fails to outlive) a session -- see ThorPowers'
		// "lifecycle safety nets" section for why each one is needed. The Power of Thor hooks are
		// here for a different reason: a respawned player is a *new* entity with none of the
		// transient attribute modifiers, so the passives have to be re-established rather than
		// merely preserved.
		ServerPlayerEvents.JOIN.register(ThorPowers::onPlayerJoin);
		ServerPlayerEvents.JOIN.register(ThorPassives::onPlayerJoin);
		ServerPlayerEvents.JOIN.register(player -> {
			// v0.14.5: powers removed from the mod (Super Durability) are dropped from old saves
			com.projecthero.mod.hero.ExperimentalPowers.pruneRemovedPowers(player);
			// v0.14.4: one Primary power at a time -- trim saves made under the old two-slot rule
			com.projecthero.mod.hero.HeroTiers.enforceLimit(player);
			PowerPassives.reconcileActive(player);
			com.projecthero.mod.hero.ExperimentalPowers.reconcileToggles(player);
			HeroFlight.clearStale(player);
			IronManFlight.clearStale(player);
			com.projecthero.mod.ironman.RepulsorBoots.clearStale(player);
			com.projecthero.mod.hero.guide.GuidebookHint.onJoin(player);
			TonyStark.onPlayerJoin(player);
			com.projecthero.mod.spider.SpiderMan.onPlayerJoin(player);
			com.projecthero.mod.maxsteel.MaxSteel.onPlayerJoin(player);
			com.projecthero.mod.punisher.Punisher.onPlayerJoin(player);
			com.projecthero.mod.greenlantern.GreenLantern.onPlayerJoin(player);
			com.projecthero.mod.wolverine.Wolverine.onPlayerJoin(player);
			com.projecthero.mod.titanshifter.TitanShifter.onPlayerJoin(player);
			com.projecthero.mod.hero.GrantChoices.onPlayerJoin(player); // v0.18.7: an unpicked grant choice reopens
			com.projecthero.mod.symbiote.SymbioteVitalsManager.onPlayerJoin(player);
			com.projecthero.mod.allmight.AllMight.onPlayerJoin(player);
			com.projecthero.mod.hulk.Hulk.onPlayerJoin(player);
			com.projecthero.mod.moonknight.MoonKnight.onPlayerJoin(player);
			com.projecthero.mod.supersoldier.SuperSoldier.onPlayerJoin(player);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			ThorPowers.onPlayerRespawn(newPlayer);
			ThorPassives.onPlayerRespawn(newPlayer);
			PowerPassives.reconcileActive(newPlayer);
			com.projecthero.mod.hero.ExperimentalPowers.reconcileToggles(newPlayer);
			HeroFlight.clearStale(newPlayer);
			IronManFlight.clearStale(newPlayer);
			com.projecthero.mod.ironman.RepulsorBoots.clearStale(newPlayer);
			TonyStark.onPlayerRespawn(newPlayer);
			com.projecthero.mod.spider.SpiderMan.onPlayerRespawn(newPlayer);
			com.projecthero.mod.maxsteel.MaxSteel.onPlayerRespawn(newPlayer);
			com.projecthero.mod.punisher.Punisher.onPlayerRespawn(newPlayer);
			com.projecthero.mod.greenlantern.GreenLantern.onPlayerRespawn(newPlayer);
			com.projecthero.mod.wolverine.Wolverine.onPlayerRespawn(newPlayer);
			com.projecthero.mod.titanshifter.TitanShifter.onPlayerRespawn(newPlayer);
			com.projecthero.mod.allmight.AllMight.onPlayerRespawn(newPlayer);
			com.projecthero.mod.hulk.Hulk.onPlayerRespawn(newPlayer);
			com.projecthero.mod.supersoldier.SuperSoldier.onPlayerRespawn(newPlayer);
		});

		// Spider-Man traversal cleanup (spec sections 39-41). A swing anchor is a raw coordinate, so
		// it means something completely different -- or nothing -- after a dimension change, and a
		// logged-out player must not leave an attachment, an anchor or a net behind them.
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD
				.register((player, origin, destination) -> {
					com.projecthero.mod.spider.SpiderMan.clearTransient(player);
					// A Turbo Mode / suit-up in progress means nothing in a new dimension -- drop it.
					com.projecthero.mod.maxsteel.MaxSteel.clearTransient(player);
					com.projecthero.mod.punisher.Punisher.clearTransient(player);
					com.projecthero.mod.symbiote.Symbiote.clearTransient(player);
					com.projecthero.mod.greenlantern.GreenLantern.clearTransient(player);
					com.projecthero.mod.wolverine.Wolverine.clearTransient(player);
					com.projecthero.mod.titanshifter.TitanShifter.forceEnd(player, true);
					com.projecthero.mod.allmight.AllMight.clearTransient(player);
					com.projecthero.mod.hulk.Hulk.clearTransient(player);
					com.projecthero.mod.moonknight.MoonKnight.clearTransient(player);
					com.projecthero.mod.supersoldier.SuperSoldier.clearTransient(player);
				});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			com.projecthero.mod.spider.SpiderMan.clearTransient(handler.getPlayer());
			com.projecthero.mod.ironman.IronManSuitArrows.forget(handler.getPlayer().getUUID()); // v0.15.9
			com.projecthero.mod.spider.SpiderWebs.clearFor(handler.getPlayer());
			com.projecthero.mod.maxsteel.MaxSteel.clearTransient(handler.getPlayer());
			com.projecthero.mod.firearm.FirearmManager.onCleanup(handler.getPlayer().getUUID());
			com.projecthero.mod.punisher.Punisher.clearTransient(handler.getPlayer());
			com.projecthero.mod.symbiote.Symbiote.clearTransient(handler.getPlayer());
			com.projecthero.mod.greenlantern.GreenLantern.clearTransient(handler.getPlayer());
			com.projecthero.mod.wolverine.chamber.AdamantiumChamber.onDisconnect(handler.getPlayer()); // v0.18.2: the run stays saved on him
			com.projecthero.mod.wolverine.Wolverine.clearTransient(handler.getPlayer());
			com.projecthero.mod.titanshifter.TitanShifter.clearTransient(handler.getPlayer());
			com.projecthero.mod.allmight.AllMight.clearTransient(handler.getPlayer());
			com.projecthero.mod.hulk.Hulk.clearTransient(handler.getPlayer());
			com.projecthero.mod.moonknight.MoonKnight.clearTransient(handler.getPlayer());
			com.projecthero.mod.supersoldier.SuperSoldier.clearTransient(handler.getPlayer());
			com.projecthero.mod.oathbreaker.entity.OathbreakerEntity.releaseIfHeld(handler.getPlayer());
		});
		// A Titan never survives a server stop: put every shifter back on the ground before the world saves.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
				com.projecthero.mod.titanshifter.TitanShifter::onServerStopping);

		LOGGER.info("ProjectHero is assembling!");
		com.projecthero.mod.diagnostics.StartupRegistrations.record(); // v0.18.11: keep this last
	}

	/**
	 * Every per-player system tick of the mod (once per server tick for every online player). v0.17.7: skipped on the
	 * held ticks of a player in a Time-Slowed dimension ({@code LevelTimeScale}); the caster is never held.
	 */
	public static void tickPlayerSystems(net.minecraft.server.level.ServerPlayer player) {
		TickWatchdog.run("ThorPowers.serverTick", () -> powers(player, () -> ThorPowers.serverTick(player)));
		TickWatchdog.run("GuidebookHint.tick", () -> com.projecthero.mod.hero.guide.GuidebookHint.tick(player));
		TickWatchdog.run("HeroFlight.tick", () -> powers(player, () -> HeroFlight.tick(player)));
		TickWatchdog.run("AbilityRouter.serverTick", () -> powers(player, () -> AbilityRouter.serverTick(player)));
		TickWatchdog.run("MutationManager.serverTick", () -> powers(player, () -> MutationManager.serverTick(player)));
		TickWatchdog.run("IronManSuitTicker.tick", () -> IronManSuitTicker.tick(player));
		// "changes 22": bare Repulsor boots -- flight without a suit, so it has its own tick.
		TickWatchdog.run("RepulsorBoots.tick", () -> com.projecthero.mod.ironman.RepulsorBoots.tick(player));
		TickWatchdog.run("GraveboundEvents.serverTick", () -> com.projecthero.mod.grave.GraveboundEvents.serverTick(player));
		TickWatchdog.run("FirearmManager.serverTick", () -> com.projecthero.mod.firearm.FirearmManager.serverTick(player));
		TickWatchdog.run("PunisherWeaponAbilities.tick", () -> com.projecthero.mod.punisher.ability.PunisherWeaponAbilities.tick(player)); // v0.15.18
		TickWatchdog.run("Squads.serverTick", () -> com.projecthero.mod.squad.Squads.serverTick(player));
		TickWatchdog.run("TitansTogether.tick", () -> com.projecthero.mod.titans.TitansTogether.tick(player)); // v0.17.3
	}

	/** v0.18.11: a tick of the player's powers, for the Power Dampener. */
	private static void powers(net.minecraft.server.level.ServerPlayer player, Runnable tick) {
		com.projecthero.mod.dampener.PowersOff.act(player, tick);
	}

	/**
	 * True while the player cannot attack / use / place / break: (v0.12.31) they are inside a Titan -- their hands are ten blocks
	 * up and the Titan's abilities are the only way to act.
	 */
	private static boolean titanFrozen(net.minecraft.world.entity.player.Player player) {
		return player.getVehicle() instanceof com.projecthero.mod.titanshifter.entity.TitanFormEntity;
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
