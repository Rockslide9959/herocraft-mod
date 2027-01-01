package com.projecthero.mod.diagnostics;

import com.projecthero.mod.hero.power.ConjuredStructures;
import com.projecthero.mod.hero.power.TempBlocks;
import com.projecthero.mod.hero.power.p07.ElectrokinesisHandlers;
import com.projecthero.mod.hero.power.p19.ShadowManipulationHandlers;
import com.projecthero.mod.hero.power.p26.MagneticHandlers;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.worldgen.CraterAmbience;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.server.MinecraftServer;

/**
 * One place that drops every piece of <em>static</em> server-side scratch state when a server stops,
 * plus a slow sweep that prunes the couple of caches which would otherwise only be pruned while some
 * player happens to have the owning power selected.
 *
 * <h2>Why this exists (the "long session gets laggy" report)</h2>
 * Several systems keep their live bookkeeping in {@code static} maps/queues rather than in
 * {@link net.minecraft.world.level.saveddata.SavedData} -- correctly, since none of it should be
 * persisted. But a static field outlives the server that filled it, and a singleplayer client keeps
 * one JVM for every world it opens in a session. Those entries hold hard references to
 * {@link net.minecraft.server.level.ServerLevel}, {@link net.minecraft.world.entity.Entity} and
 * {@link net.minecraft.world.level.block.state.BlockState} objects, so quitting to the title screen
 * and opening another world used to pin the <em>entire previous world</em> in memory: every level, its
 * chunk map and its entities stayed reachable and uncollectable. Do that a few times in one sitting
 * and the heap fills with dead worlds, the GC starts working much harder for the same allocation
 * rate, and the game gets progressively choppier the longer the session runs -- which is exactly the
 * shape of "it lags after playing for a long time".
 *
 * <p>Two of those maps ({@code ElectrokinesisHandlers.SHOCKED}, {@code ShadowManipulationHandlers.BOUND})
 * had a second, smaller version of the same problem while a single world was running: entries are
 * added whenever those abilities hit something, but the code that expires them only runs inside the
 * owning power's passive tick. Switch away from the power (or log out) with entries still in the map
 * and nothing ever removes them again. {@link #sweep} gives them a cheap, unconditional owner, and
 * Spider-Man's cocoon markers ({@code SpiderWebs}) are swept from there for the same reason.
 *
 * <p>{@link TempBlocks} deserves its own note: its queue expires entries by comparing against
 * {@code server.overworld().getGameTime()}. A new world starts near game time 0, so entries left over
 * from a previous world have an {@code expiresAt} far in the future and would never be reached --
 * they would sit at the head of the deque holding a dead {@code ServerLevel} until the 4096-entry cap
 * eventually pushed them out.
 */
public final class ServerStateReset {
	/** Ticks between sweeps. Deliberately slow -- everything it touches is tiny and expiry-stamped. */
	private static final int SWEEP_INTERVAL_TICKS = 200; // 10s

	private ServerStateReset() {
	}

	public static void initialize() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
		ServerTickEvents.END_SERVER_TICK.register(ServerStateReset::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % SWEEP_INTERVAL_TICKS != 0) {
			return;
		}
		sweep(server);
	}

	/** Expire anything time-stamped that nothing else is currently responsible for expiring. */
	private static void sweep(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		ElectrokinesisHandlers.pruneExpired(now);
		ShadowManipulationHandlers.pruneExpired(now);
		com.projecthero.mod.spider.SpiderWebs.pruneExpired(now);
		com.projecthero.mod.combat.SonicVulnerability.pruneExpired(now);
		com.projecthero.mod.kryptonian.KryptoniteStrikes.pruneExpired(now); // v0.17.2 kryptonite tools
	}

	/**
	 * Drop every static scratch collection. Safe to call at any point after a server has stopped --
	 * none of it is persisted state, and everything that owns it re-populates on demand.
	 */
	public static void clearAll() {
		com.projecthero.mod.dampener.DampenerMod.clearSessionState(); // v0.18.11: running dampeners, whose powers are off, holds and struggles
		com.projecthero.mod.hammer.FarReturn.clearSessionState(); // v0.18.11: Thor weapons on their way home (hold their level)
		com.projecthero.mod.hero.HeroNames.clearSessionState(); // v0.18.11: the hero names last sent (UUIDs)
		com.projecthero.mod.dungeon.DungeonReset.clearStatics(); // v0.18.7: a dungeon reset in progress (holds its ServerLevel)
		com.projecthero.mod.armor.TransformArmourLock.clearSessionState(); // v0.18.2: who was last told their armour is locked (UUIDs)
		com.projecthero.mod.armor.PowerlessArmour.clearSessionState(); // v0.18.8: who was last told they count as powered (UUIDs)
		com.projecthero.mod.server.ServerRules.clearSessionState(); // v0.18.2: border/lock message clocks, lock test clock + op overrides
		com.projecthero.mod.space.belt.BeltWorm.clearSessionState(); // v0.18.2: Voidmaw death spots (spawn cooldown)
		com.projecthero.mod.space.viltrum.ViltrumArena.clearSessionState(); // v0.18.7: the Imperial Arena's duel in progress (fighter UUIDs)
		com.projecthero.mod.squad.SquadKnockdown.clearSessionState(); // v0.17.5: squad knockdowns (boss bars hold players)
		com.projecthero.mod.loot.LootMod.clearSessionState(); // v0.17.5: Med Kit heal timers
		com.projecthero.mod.ironman.suit.MicroRepeaterCall.clearSessionState(); // v0.17.7: gametest situation overrides
		com.projecthero.mod.skyfortress.SkyFortressMod.clearSessionState(); // v0.17.7: Sky Fortress launch-pad flings + turbine sabotage progress
		com.projecthero.mod.gear.GearMod.clearSessionState(); // v0.17.5: Utility Belt spare charges
		com.projecthero.mod.targetdummy.TargetDummyLabels.clearSessionState(); // v0.17.5: Target Dummy ability-key presses
		com.projecthero.mod.powerarmour.PowerArmourMod.clearSessionState(); // v0.17.5: Power Armour -- grips, charges, thrown mobs, beams
		com.projecthero.mod.galactus.orbit.GalactusRaidStatics.clear(); // v0.17.2 Galactus raid v2 (debris, cutscene holds, orbit rules)
		com.projecthero.mod.hero.power.EyeBeamHits.clear(); // v0.17.7 per-target eye-beam hit clocks
		com.projecthero.mod.alarm.AlarmRoles.clear(); // v0.18.7 guard roles: sniper aim clocks + laser recipients (UUIDs only)
		com.projecthero.mod.omnitrix.OmnitrixMod.clearSessionState(); // v0.17.1
		com.projecthero.mod.darkseid.entity.BoomTubePortalEntity.clearSessionState(); // v0.17.1
		// Moon Knight Phase 3-4 (R / X / G / Z static maps)
		com.projecthero.mod.moonknight.ability.MoonKnightCombat.clearSessionState();
		// v0.14.27 Iron Man landing slam (motion history + cooldowns)
		com.projecthero.mod.ironman.IronManLandingSlam.clearSessionState();
		com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.clearSessionState(); // v0.17.7 Mk VIII moveset: beams, mines, flares, strikes, chilled mobs (UUIDs + dimension keys)
		com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.clearSessionState(); // v0.17.7 Mk VII moveset: players + pulse bolts (UUIDs + dimension keys)
		com.projecthero.mod.ironman.HulkbusterLanding.clearSessionState(); // v0.16.7 (user): the Hulkbuster landing
		com.projecthero.mod.ironman.IronManFallLanding.clearSessionState(); // v0.16.7 (user): the fall landing, every suit
		CraterAmbience.clearSessionState();
		com.projecthero.mod.stormbreaker.BifrostTravel.clearSessionState(); // v0.17.7: Bifrost Travel trips in progress (UUIDs + positions)
		com.projecthero.mod.thoracquire.ThorAcquire.clearSessionState(); // v0.17.7: running lifts and Trials of Asgard (player UUIDs), test overrides
		com.projecthero.mod.shazam.journey.ShazamJourney.clearSessionState(); // v0.17.7: Shazam journeys, illusions, realm builds (player UUIDs / dimension keys), test overrides
		com.projecthero.mod.kryptonian.KryptoniteStrikes.clearSessionState(); // v0.17.2 kryptonite tools
		TempBlocks.clearSessionState();
		com.projecthero.mod.hero.power.p09.CryoIce.clearSessionState(); // v0.16.5: Cryokinesis ice (melted on SERVER_STOPPING)
		com.projecthero.mod.hero.power.p05.GeoTerrain.clearSessionState(); // v0.16.5: the wall / sinkhole ledger (restored on STOPPING)
		ConjuredStructures.clearSessionState();
		com.projecthero.mod.hero.power.ComboMoves.reset();
		MagneticHandlers.clearSessionState();
		ElectrokinesisHandlers.clearSessionState();
		ShadowManipulationHandlers.clearSessionState();
		IronManSuitCall.clearPending();
		com.projecthero.mod.flight.PhaseFlight.clearSessionState(); // v0.18.11: who is phasing, whose starting Shift is down
		com.projecthero.mod.flight.FlightLanding.clearSessionState(); // v0.15.19: take-off ticks for the landing rule
		com.projecthero.mod.ironman.IronManGround.clearSessionState();
		com.projecthero.mod.ironman.IronManFlight.clearSessionState(); // v0.18.11: who flies a called suit in Creative
		com.projecthero.mod.flight.FlightTouchdown.clearSessionState(); // v0.17.7: the touchdown backstop
		com.projecthero.mod.ironman.IronManSuitArrows.clearSessionState(); // v0.15.9: last suit signature per player
		com.projecthero.mod.ironman.ability.RepulsorArm.clear(); // v0.17.7 (user): last repulsor hand per player
		com.projecthero.mod.ironman.IronManHandEquip.clearSessionState(); // v0.17.7 (user): last worn pieces per player
		com.projecthero.mod.ironman.suit.PortableDeploy.clearSessionState(); // v0.16.7 (user) Era II: Shift+C fold holds
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.clearSessionState(); // v0.17.7 (user): Mk VIII / Mk IX Sentry Mode holds
		com.projecthero.mod.ironman.crate.HulkbusterCrate.clearSessionState(); // v0.16.7 (user) Era II: Hulkbuster crate folds
		com.projecthero.mod.ironman.HulkbusterShield.clearSessionState(); // v0.16.7 (user): Hulkbuster hit i-frames, v0.18.11: what its suits took
		com.projecthero.mod.ironman.entity.HulkbusterPodEntity.clearSessionState(); // v0.16.7 (user): Hulkbuster mid-air builds
		com.projecthero.mod.ironman.gantry.StarkGantry.clearSessionState(); // v0.15.4: where each suit last came from
		com.projecthero.mod.ironman.drone.IronManDrones.clearSessionState(); // v0.14.29 agent E: Remote Pilot links
		com.projecthero.mod.ironman.suit.SuitMenuOrders.clearSessionState(); // v0.18.11: Armour menus opened (ids only)
		com.projecthero.mod.ironman.extremis.EveryMark.clearSessionState(); // v0.18.11: suits called and sent home (ids and places)
		com.projecthero.mod.ironman.extremis.MindLink.clearSessionState(); // v0.18.11: suits reached for
		com.projecthero.mod.event.boss.BossThreat.clearSessionState(); // v0.18.11
		com.projecthero.mod.ironman.entity.IronManSentryEntity.clearSessionState(); // v0.15.9: Sentry Mode step-in immunity
		com.projecthero.mod.ironman.ability.IronManMark3.clearSessionState(); // v0.14.27 (agent D)
		com.projecthero.mod.ironman.ability.IronManMark6.clearSessionState(); // v0.14.29 (agent C)
		com.projecthero.mod.ironman.ability.IronManMark7.clearSessionState();
		com.projecthero.mod.ironman.ability.IronManHeldBeam.clearSessionState();
		// v0.16.1 Iron Man comic rework: running comic moves / areas / follow-ups, held keys, the combat clock
		com.projecthero.mod.ironman.ability.IronManComicState.clearSessionState();
		com.projecthero.mod.ironman.ability.era1.IronManArmoury.clearSessionState(); // v0.17.7 unified Iron Man kit (UUID map: charge, vent, shield, tap)
		com.projecthero.mod.ironman.extremis.ExtremisCall.clearSessionState(); // v0.18.11: N held down, and split armours (ids only)
		com.projecthero.mod.ironman.ability.era1.LegionCalls.clearSessionState(); // v0.18.11: racked suits on call for a Mk XIV (ids only)
		com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.clearSessionState(); // v0.18.11 Era III: charge, leap, challenge, the C hold (ids only)
		com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.clearSessionState(); // v0.18.11: mobs a parked Hulkbuster V2 holds (ids only)
		com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall.clearSessionState(); // v0.18.11: where a called Hulkbuster V2 waits (ids + spots)
		com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.clearSessionState(); // v0.18.11: Hulkbuster V2 suit-ups under way (positions + dimension keys)
		com.projecthero.mod.ironman.ability.era1.EraThreeHulkbuster.clearSessionState(); // v0.18.11: its running moves (ids only)
		com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC.clearSessionState(); // v0.18.11: the Sentry Age Sneak+C moves under way
		com.projecthero.mod.ironman.suit.SuitAfterDeath.clearSessionState();
		com.projecthero.mod.ironman.suit.EmergencyExit.clearSessionState(); // v0.18.11: suits about to throw their wearer out
		com.projecthero.mod.ironman.entity.SentryLend.clearSessionState(); // v0.18.11: suits lent to squad mates (entities)
		com.projecthero.mod.ironman.endosym.EndoSymSuit.clearSessionState(); // v0.18.11: the living suits' bodies, by id
		com.projecthero.mod.ironman.entity.SentryCatch.clearSessionState(); // v0.18.11: catches waiting for their boots (ids only)
		com.projecthero.mod.ironman.suit.StarboundCall.clearSessionState(); // v0.18.11: Mk XIII calls through dimensions (ids only)
		com.projecthero.mod.ironman.storage.StorageCall.clearSessionState(); // v0.18.11: suits on their way out of containers (ids and places only)
		com.projecthero.mod.ironman.suit.EraThreeCall.clearSessionState(); // v0.18.11 Era III: C calls under way (ids only)
		com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.clearSessionState(); // v0.17.7: Mk IX Heat, magma bombs + burning patches
		com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.clearSessionState(); // v0.17.7: Hulkbuster moveset (grab, charge, slam, beam, C hold -- ids only)
		com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth.clearSessionState(); // v0.16.7 (user): Mk V Active Camo / Silent Running / sleepers
		com.projecthero.mod.ironman.ability.IronManComicRouter.clearSessionState();
		com.projecthero.mod.ironman.ability.IronManHKey.clearSessionState(); // v0.18.11: held H
		com.projecthero.mod.ironman.ability.IronManSneakC.clearSessionState(); // v0.18.11: held Sneak+C
		com.projecthero.mod.ironman.ability.era1.EraOneMk34State.clearSessionState(); // v0.16.7 Era I: Mk III / Mk IV running moves, mines, charges, lamps
		com.projecthero.mod.ironman.ability.era1.EraOneMk12State.clearSessionState(); // v0.16.7 Era I Mk I / Mk II running moves
		com.projecthero.mod.ironman.ability.era1.EraOneMk2State.clearSessionState(); // v0.17.7 Mk II moveset: skates, searchlight lights, holograms
		com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.clearSessionState(); // v0.17.7 Mk VI moveset: beams, marks, overcharge, ram (UUIDs only)
		com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC.clearSessionState(); // v0.18.11: Mk I-V Sneak+C moves still running
		com.projecthero.mod.ironman.ability.era1.sneakc.EraTwoSneakC.clearSessionState(); // v0.18.11 Sneak+C attacks in progress (UUIDs only)
		com.projecthero.mod.ironman.ability.era1.EraOneMk1Smoke.clearSessionState(); // v0.17.7 round 2: Mk I Smoke Screen clouds (hide players)
		com.projecthero.mod.ironman.IronManIntegrity.clearSessionState();
		com.projecthero.mod.ironman.ability.era1.EraFourCommon.clearSessionState(); // v0.18.11 Era IV: borrowed nanites, running moves (UUIDs)
		com.projecthero.mod.ironman.ability.era1.EraOneEject.clearSessionState(); // v0.16.7: the eject holds + launches
		com.projecthero.mod.ironman.ability.era1.EraOneAttache.clearSessionState(); // v0.17.7 (user): Mk III attache unfolds running
		com.projecthero.mod.ironman.crate.CrateSuitUp.clearSessionState(); // v0.16.7 (user): who is suiting up from which Suit Crate
		com.projecthero.mod.event.entity.CursedZombieSpawns.clearSessionState();
		com.projecthero.mod.event.raid.ZombieRaidNetworking.clearSessionState();
		com.projecthero.mod.worldgen.GraveyardTracker.clearSessionState();
		com.projecthero.mod.power.ThorTwinThunder.clearSessionState(); // v0.16.1: queued Twin Thunder Strikes
		com.projecthero.mod.power.ThunderField.clearSessionState(); // v0.16.1: Thunder Field throws + live fields
		com.projecthero.mod.power.ThorSequences.clearSessionState(); // v0.17.7: Thor's timed moves / ultimates
		com.projecthero.mod.power.ThorSunder.clearSessionState(); // v0.17.7: Sundered victims
		com.projecthero.mod.spider.SpiderWebs.clearSessionState();
		com.projecthero.mod.spider.SpiderCombat.clearSessionState();
		com.projecthero.mod.spider.web.WebStructures.clearSessionState(); // v0.16.1: the web structure registry
		com.projecthero.mod.spider.SpiderWrap.clearSessionState(); // v0.16.1: cocoon pins
		com.projecthero.mod.spider.SpiderStruggle.clearSessionState(); // v0.16.4: cocoon struggle progress
		com.projecthero.mod.spider.SpiderFlyerTether.clearSessionState(); // v0.18.7: Spider-Man lines stuck to flyers
		com.projecthero.mod.spider.SpiderMoves.clearSessionState(); // v0.16.1: key holds, combos, stances, grabs
		com.projecthero.mod.spider.SpiderTripMines.clearSessionState(); // v0.16.2: each player's Trip Mines (the 6 cap)
		com.projecthero.mod.spider.SpiderFreerun.clearSessionState(); // v0.16.2: wall runs + trick combos
		com.projecthero.mod.maxsteel.MaxSteelAbilityManager.clearSessionState();
		com.projecthero.mod.maxsteel.MaxSteelCannon.clearSessionState();
		com.projecthero.mod.maxsteel.worldgen.SteelCrashAmbience.clearSessionState();
		com.projecthero.mod.symbiote.worldgen.SymbioteWorldgen.clearSessionState();
		com.projecthero.mod.firearm.FirearmManager.clearSessionState();
		com.projecthero.mod.punisher.PunisherControl.clearSessionState(); // v0.15.18: stuns / no-target windows
		com.projecthero.mod.punisher.ability.PunisherMark.clearSessionState(); // v0.15.18
		com.projecthero.mod.punisher.ability.PunisherSmoke.clearSessionState(); // v0.15.18
		com.projecthero.mod.punisher.ability.PunisherWarzone.clearSessionState(); // v0.15.18
		com.projecthero.mod.punisher.PunisherAbilityManager.clearSessionState();
		com.projecthero.mod.behemoth.BehemothSpawner.clearSessionState();
		com.projecthero.mod.carnage.CarnageSpawner.clearSessionState(); // v0.14.25
		com.projecthero.mod.crime.CrimeScheduler.clearSessionState(); // v0.16.2: per-player / per-village crime cooldowns
		com.projecthero.mod.waypoint.WaypointMod.clearSessionState(); // v0.18.11: soft waypoints on show, last firm ground (UUIDs, positions)
		com.projecthero.mod.city.City.clearSessionState(); // v0.16.2 City part B: city chunks, blueprint cache, damage queue, jobs, cops
		com.projecthero.mod.city.big.BigCities.clearSessionState(); // v0.18.11: big City plans, painted chunks, buildings
		com.projecthero.mod.sentinel.SentinelSpawner.clearSessionState(); // v0.15.1
		com.projecthero.mod.sentinel.SentinelTargets.clearSessionState(); // v0.15.1
		com.projecthero.mod.ultron.MindStoneCharm.clearSessionState(); // v0.15.12: Mind Stone charms
		com.projecthero.mod.ultron.UltronJam.clearSessionState(); // v0.16.1: jammed ability keys (Hijacker / Network Override)
		com.projecthero.mod.frostgiant.entity.IcePrisonEntity.clearSessionState(); // v0.16.1: who is inside Laufey's ice
		com.projecthero.mod.ultron.contagion.SuitHijack.clearSessionState(); // v0.16.1: hijack attempts / locks
		com.projecthero.mod.ultron.contagion.MindStoneBeam.clearSessionState(); // v0.16.1: Mind Stone Beam holds
		com.projecthero.mod.ultron.contagion.NaniteCorruption.clearSessionState(); // v0.16.1: revert-queue cursor
		com.projecthero.mod.ironman.IronManTargeting.clearSessionState(); // v0.14.26
		com.projecthero.mod.ironman.IronManTargetFilter.clearSessionState(); // v0.18.12
		com.projecthero.mod.ironman.ability.IronManDash.clearSessionState(); // v0.14.27
		com.projecthero.mod.ironman.ability.IronManFlares.clearSessionState(); // v0.14.27
		com.projecthero.mod.ironman.IronManCombo.clearSessionState(); // v0.14.29 agent F
		com.projecthero.mod.ironman.IronManSuitUpSounds.clearSessionState(); // v0.18.11
		com.projecthero.mod.ironman.JarvisDialogue.clearSessionState(); // v0.14.29 agent F
		com.projecthero.mod.oathbreaker.OathbreakerSummon.clearSessionState();
		com.projecthero.mod.punisher.PunisherArmorGate.clearSessionState();
		com.projecthero.mod.punisher.ability.PunisherWeaponAbilities.clearSessionState(); // v0.15.18: Weapon Ability (V) effects
		com.projecthero.mod.combat.SonicVulnerability.clearSessionState();
		com.projecthero.mod.symbiote.SymbioteAbilityManager.clearSessionState();
		com.projecthero.mod.symbiote.monster.SymbioteMonster.clearSessionState(); // v0.17.5 Monster form move maps
		com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.clearSessionState();
		com.projecthero.mod.spider.SpiderStealth.clearSessionState();
		com.projecthero.mod.spider.SpiderTakedown.clearSessionState(); // v0.16.2
		com.projecthero.mod.spider.SpiderPerfectDodge.clearSessionState(); // v0.16.2
		com.projecthero.mod.spider.SpiderWebs.clearGunk();
		com.projecthero.mod.symbiote.SymbioteAgentVenomAbilities.clearSessionState();
		com.projecthero.mod.symbiote.SymbioteVitalsManager.clearSessionState();
		com.projecthero.mod.symbiote.SymbioteDialogue.clearSessionState();
		com.projecthero.mod.symbiote.trial.SymbioteTrial.clearSessionState();
		com.projecthero.mod.symbiote.Symbiote.clearSessionState();
		com.projecthero.mod.hero.power.p11.TeleportationHandlers.clearSessionState();
		com.projecthero.mod.hero.power.p27.SizeHandlers.clearSessionState();
		com.projecthero.mod.wolverine.WolverineAbilityManager.clearSessionState();
		com.projecthero.mod.wolverine.WolverineHealSounds.clearSessionState(); // v0.17.3: heal-sound throttles
		com.projecthero.mod.titanshifter.TitanShifterAbilityManager.clearSessionState();
		com.projecthero.mod.allmight.AllMightAbilityManager.clearSessionState();
		com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager.clearSessionState();
		// Moon Knight Phases 5 + 6: Fist / Vanish timers, Eye holds, Judgement marks, the resurrection shield
		com.projecthero.mod.moonknight.ability.MoonKnightAlters.clearSessionState();
		com.projecthero.mod.moonknight.ability.MoonKnightKhonshu.clearSessionState();
		com.projecthero.mod.moonknight.MoonKnight.clearSessionState(); // v0.14.4: combat tracking for the Vengeance regen
		// v0.14.8: Kryptonian move sessions, flight / kryptonite trackers, and the Kryptonite Meteor schedule
		com.projecthero.mod.kryptonian.KryptonianMod.clearSessionState();
		// v0.15.13: Nova move sessions (beam, bolts, slam, dash, launch, lock), Worldmind marks, flight / toggle trackers
		com.projecthero.mod.nova.NovaMod.clearSessionState();
		// v0.16.5: Ghost Rider move sessions, bolts, guilt, Judgement Marks, summoned bikes
		com.projecthero.mod.ghostrider.GhostRiderMod.clearSessionState();
		// v0.17.2: Stands -- the running time stop, move sessions, thrown things, bleeding
		com.projecthero.mod.stand.StandMod.clearSessionState();
		com.projecthero.mod.ultron.contagion.tracker.NexusTracker.clear(); // v0.18.4 Nexus Tracker holders (UUIDs only)
		com.projecthero.mod.rewind.WorldRewind.clear(); // v0.18.2: the shared world rewind (Viperion's Second Chance, Mandom's history)
		// v0.17.7: per-dimension time scales (Time Slow / Flash Time) and the running slows -- dimension keys and UUIDs only
		com.projecthero.mod.time.LevelTimeScale.clearAll();
		com.projecthero.mod.hero.power.p04.SuperSpeedTimeSlow.clearSessionState();
		// v0.16.6: the Miraculous core + kits (move sessions, summoned things)
		com.projecthero.mod.miraculous.MiraculousMod.clearSessionState();
		com.projecthero.mod.dinocharge.DinoCharge.clearSessionState(); // v0.18.2: Energem Trial quests (hold Messenger/Vivix ids, boss bars)
		// v0.16.7: the Quirk core + kits, and Erasure's power suppression
		com.projecthero.mod.quirk.QuirkMod.clearSessionState();
		// v0.16.6: open spawn-in calling offers
		com.projecthero.mod.calling.SpawnCallings.clearSessionState();
		// v0.16.6: keys waiting to be resolved as tap or hold
		com.projecthero.mod.hero.HoldTap.clearSessionState();
		// v0.16.5: Cyborg move sessions, hacked machines, hover flight grants
		com.projecthero.mod.cyborg.CyborgMod.clearSessionState();
		// v0.17.1: Falcon move sessions, Redwing drones, carries, last positions
		com.projecthero.mod.falcon.FalconMod.clearSessionState();
		// v0.18.11: Ant-Man move sessions, disc-shrunk mobs, message / footstep timers
		com.projecthero.mod.antman.AntManMod.clearSessionState();
		// v0.17.1: Silver Surfer move sessions, statues, lent board flight
		com.projecthero.mod.silversurfer.SilverSurferMod.clearSessionState();
		// v0.17.1: Speed Force Speedster runs (momentum readings, Rewind history), remnants, rescues, upgrade candidates
		com.projecthero.mod.speedforce.SpeedForceMod.clearSessionState();
		// v0.16.5: Blue Beetle move sessions, bubbles, Adaptation counts, Khaji-Da's lines, lent flight
		com.projecthero.mod.bluebeetle.BlueBeetleMod.clearSessionState();
		com.projecthero.mod.doomarmour.DoomArmourMod.clearSessionState(); // v0.18.11: Doom's Armour -- running moves, held keys, flight starts
		com.projecthero.mod.blackpanther.BlackPantherMod.clearSessionState(); // v0.17.3 (v0.17.7: + Ancestral Plane dreams, pending wake-ups, slot builds)
		com.projecthero.mod.undead.UndeadMod.clearSessionState(); // v0.17.3
		com.projecthero.mod.saiyan.SaiyanMod.clearSessionState(); // v0.17.3
		com.projecthero.mod.incursion.Incursion.clearStatics(); // v0.18.11: The Incursion -- machines pressed once, the running scene
		com.projecthero.mod.cinematic.Cinematics.clearStatics(); // v0.18.5: running cutscenes (UUID-keyed)
		com.projecthero.mod.saiyan.trial.VegetaTrial.clearSessionState(); // v0.18.7: Vegeta's Saiyan Blood trials (UUIDs, boss bars)
		com.projecthero.mod.viltrumite.ViltrumScout.clearStatics(); // v0.18.7: the scout's timer bar (players)
		com.projecthero.mod.viltrumite.gear.ViltrumiteSet.clearSessionState(); // v0.18.11: when each wearer was last hurt (UUIDs)
		com.projecthero.mod.viltrumite.ViltrumiteEntity.clearStatics(); // v0.18.11: who was grabbed a moment ago (UUIDs)
		com.projecthero.mod.viltrumite.ViltrumInvasion.clearStatics(); // v0.18.7: the invasion pressure bar (players)
		com.projecthero.mod.saiyan.scene.BlueAwakening.clearStatics(); // v0.18.5: boss damage ledgers, waiting Blue awakenings (UUID-keyed)
		com.projecthero.mod.saiyan.potara.Potara.clearSessionState(); // v0.18.2: Potara fusions, first-worn times, cooldowns (UUID-keyed)
		com.projecthero.mod.saiyan.ape.SaiyanApe.clearSessionState(); // v0.18.2: Great Ape runs (players)
		com.projecthero.mod.spin.SpinMod.clearSessionState(); // v0.17.3: Spin -- marked creatures, Valkyrie calls, strikes, witnesses
		com.projecthero.mod.hero.SaddleShift.clearSessionState(); // v0.18.5: Tusk / Spin saddle Shift presses (UUID-keyed)
		com.projecthero.mod.starfire.StarfireMod.clearSessionState(); // v0.17.3: Starfire -- runs (grabbed / carried creatures), bolts, homing bolts, lights
		com.projecthero.mod.raven.RavenMod.clearSessionState(); // v0.17.3: Raven -- holds, thrown/lifted creatures, debris, pending block restores
		com.projecthero.mod.beastboy.BeastBoyMod.clearSessionState(); // v0.17.3: Beast Boy -- bleeds, fears, holds, fed ocelots, flight
		com.projecthero.mod.shazam.ShazamMod.clearSessionState(); // v0.17.3: Shazam -- move sessions (lifted / flying entity ids), flight
		com.projecthero.mod.doctorfate.DoctorFateMod.clearSessionState(); // v0.17.3: Doctor Fate -- chains, storms, wards, whispers, possession
		com.projecthero.mod.sentry.SentryMod.clearSessionState(); // v0.17.5: Sentry -- combo / beam / grip / dive keys, dash hits, the Void's brains and zones (ids + positions only; the eaten world is SavedData)
		com.projecthero.mod.vision.VisionMod.clearSessionState(); // v0.17.3: Vision -- gripped / thrown / punched creatures, dive targets, flight
		com.projecthero.mod.gambit.Gambit.clearSessionState(); // v0.18.2: Gambit -- running moves
		com.projecthero.mod.rogue.RogueMod.clearSessionState(); // v0.18.2: Rogue -- who she holds, who hits weaker, running stolen moves, flight
		com.projecthero.mod.adamwarlock.AdamWarlockMod.clearSessionState(); // v0.18.2: Adam Warlock -- confused mobs, portal timers, flight
		com.projecthero.mod.asta.AstaMod.clearSessionState(); // v0.18.7: Asta -- move tasks / slash waves (display entities), holds, dodge/aura clocks, Inner Devil sessions
		com.projecthero.mod.shangchi.ShangChi.clearSessionState(); // v0.18.11: Shang-Chi -- rings about to leave, casts, constructs, message clocks
		com.projecthero.mod.viltrumitepower.ViltrumitePower.clearSessionState(); // v0.18.11: running moves, who is carried or thrown, flight clocks
		com.projecthero.mod.viltrumite.ViltrumiteBloodItem.clearSessionState();
		com.projecthero.mod.arthur.ArthurMod.clearSessionState(); // v0.18.2: Arthur Pendragon -- dash / smash bookkeeping (entity ids), message clocks
		com.projecthero.mod.luffy.LuffyMod.clearSessionState(); // v0.18.7: Luffy -- running moves (they capture players), Ground Grab display ids, key holds
		com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.clearSessionState(); // v0.17.3: casters, thrown bombs, craters (hold levels)
		com.projecthero.mod.beamclash.BeamClash.clearSessionState(); // v0.17.3
		com.projecthero.mod.hulk.Hulk.clearSessionState();
		com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.clearSessionState(); // v0.14.8: move timers, ultimate, marks
		com.projecthero.mod.moonknight.temple.KhonshuRitual.clearSessionState();
		com.projecthero.mod.hero.power.p23.GravityHandlers.clearSessionState();
		com.projecthero.mod.hero.power.p22.PlantManipulationHandlers.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternAbilityManager.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternCombat.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternBattery.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternEnergy.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternFlight.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternShield.clearSessionState();
		com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.clearSessionState();
		com.projecthero.mod.greenlantern.GreenLanternTrial.clearSessionState();
		com.projecthero.mod.hero.UniquePowers.clearSessionState(); // v0.16.1: refusal-message throttle
		com.projecthero.mod.flight.landing.HeroLanding.clearSessionState(); // v0.17.1: hero landing tracks / holds
		com.projecthero.mod.space.SpaceTravel.clearSessionState(); // v0.17.7: space travel per-player positions / cooldowns
		com.projecthero.mod.space.weather.MarsDustStorm.reset(); // v0.17.7: the Mars dust storm
		com.projecthero.mod.space.ares.AresPhase3.clearSessionState(); // v0.17.7 space phase 3: Ares Colossus storm zones (UUIDs, dimension keys, positions)
		com.projecthero.mod.space.moonfolk.MoonfolkMod.clearSessionState(); // v0.18.2: what each Moon quest tracker shows
		com.projecthero.mod.space.mars.MarsMod.clearSessionState(); // v0.18.2: Mars and the Trials of Ares (v0.18.5: incl. WormHunt.QUIET, the per-player Sandworm quiet spells)
	}
}
