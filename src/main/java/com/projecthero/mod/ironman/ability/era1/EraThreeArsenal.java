package com.projecthero.mod.ironman.ability.era1;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the new armours need more weapons like the older armours ... 10 weapons in their weapon wheels"): the wheel weapons
 * only the Sentry Age suits have. The Sentinel's are its barriers ({@link EraThreeBarriers}); the Wraith's Smoke Veil, Shock Darts and
 * Decoy Drone, the Starbound's Gravity Well, Solar Flare and Meteor Shot and the Legion Command's Drone Swarm and Airstrike are here,
 * carried out by {@link ArsenalEntity}. All are V taps: {@link IronManArmoury} checks and pays cooldown and energy.
 */
public final class EraThreeArsenal {
	/** One wheel weapon: what it costs, how long it rests, its headline damage (0 = none), and what V does (false = nothing happened, free). */
	public record Weapon(String id, float energy, int cooldown, float damage, Predicate<ServerPlayer> fire) {
	}

	// ---- Wraith
	public static final double SMOKE_RANGE = 16.0, SMOKE_RADIUS = 5.0;
	public static final int SMOKE_TICKS = 160;
	/** An enemy this close still sees who stands in the smoke. */
	public static final double SMOKE_NOTICE = 2.5;
	public static final float SMOKE_ENERGY = 20f;
	public static final int SMOKE_COOLDOWN_TICKS = 16 * 20;

	public static final int DARTS = 5;
	public static final double DART_RANGE = 28.0, DART_SPEED = 2.0;
	public static final float DART_DAMAGE = 4f, DART_SHOCK = 1.5f;
	public static final int DART_SHOCKS = 3, DART_SHOCK_EVERY = 20;
	public static final float DARTS_ENERGY = 16f;
	public static final int DARTS_COOLDOWN_TICKS = 6 * 20;

	public static final double DRONE_AHEAD = 5.0;
	public static final int DRONE_TICKS = 160;
	public static final float DRONE_DAMAGE = 22f;
	public static final double DRONE_RADIUS = 4.0;
	public static final float DRONE_ENERGY = 22f;
	public static final int DRONE_COOLDOWN_TICKS = 16 * 20;

	// ---- Starbound
	public static final double WELL_RANGE = 28.0, WELL_RADIUS = 8.0, WELL_CORE = 3.0;
	public static final int WELL_FLIGHT_TICKS = 8, WELL_TICKS = 80, WELL_HIT_EVERY = 10;
	public static final float WELL_DAMAGE = 3f, WELL_COLLAPSE = 16f;
	public static final float WELL_ENERGY = 35f;
	public static final int WELL_COOLDOWN_TICKS = 16 * 20;

	public static final int FLARE_CHARGE_TICKS = 10;
	public static final double FLARE_RADIUS = 9.0;
	public static final float FLARE_DAMAGE = 22f;
	/** In daylight under the open sky (the Sky Reactor's sun). */
	public static final float FLARE_SUN = 1.5f;
	public static final int FLARE_BLIND_TICKS = 60, FLARE_FIRE_TICKS = 80;
	public static final float FLARE_ENERGY = 30f;
	public static final int FLARE_COOLDOWN_TICKS = 12 * 20;

	/** It grows over this many blocks: from the small to the big numbers. */
	public static final double METEOR_GROW = 30.0, METEOR_SPEED = 1.15, METEOR_RANGE = 56.0;
	public static final float METEOR_DAMAGE_MIN = 20f, METEOR_DAMAGE_MAX = 40f;
	public static final double METEOR_RADIUS_MIN = 2.5, METEOR_RADIUS_MAX = 4.5;
	public static final float METEOR_ENERGY = 28f;
	public static final int METEOR_COOLDOWN_TICKS = 9 * 20;

	// ---- Legion Command
	public static final int SWARM_DRONES = 6, SWARM_TICKS = 240, SWARM_EVERY = 5;
	public static final double SWARM_RANGE = 16.0;
	public static final float SWARM_DAMAGE = 3f;
	public static final float SWARM_ENERGY = 40f;
	public static final int SWARM_COOLDOWN_TICKS = 26 * 20;

	public static final double STRIKE_RANGE = 48.0, STRIKE_LENGTH = 14.0, STRIKE_HEIGHT = 9.0, STRIKE_RADIUS = 2.6;
	/** The marker lies this long before the run, the run takes this long (it comes from and leaves over {@link #STRIKE_APPROACH} blocks). */
	public static final int STRIKE_WARN_TICKS = 18, STRIKE_RUN_TICKS = 30;
	public static final double STRIKE_APPROACH = 20.0;
	public static final int STRIKE_SHOTS = 8, STRIKE_MAX_HITS = 2;
	public static final float STRIKE_DAMAGE = 16f;
	/** Share of its charge a parked suit spends on the run. */
	public static final float STRIKE_SUIT_COST = 0.02f;
	public static final float STRIKE_ENERGY = 45f;
	public static final int STRIKE_COOLDOWN_TICKS = 24 * 20;

	private static final Map<String, Weapon> BY_ID = new LinkedHashMap<>();

	static {
		put(ArmourySpec.W_BARRIER_WALL, EraThreeBarriers.WALL_ENERGY, EraThreeBarriers.WALL_COOLDOWN_TICKS, 0f, EraThreeBarriers::wall);
		put(ArmourySpec.W_BARRIER_DISC, EraThreeBarriers.DISC_ENERGY, EraThreeBarriers.DISC_COOLDOWN_TICKS, EraThreeBarriers.DISC_DAMAGE, EraThreeBarriers::disc);
		put(ArmourySpec.W_BARRIER_CAGE, EraThreeBarriers.CAGE_ENERGY, EraThreeBarriers.CAGE_COOLDOWN_TICKS, 0f, EraThreeBarriers::cage);
		put(ArmourySpec.W_GUARDIAN_LINK, EraThreeBarriers.LINK_ENERGY, EraThreeBarriers.LINK_COOLDOWN_TICKS, 0f, EraThreeBarriers::link);
		put(ArmourySpec.W_SMOKE, SMOKE_ENERGY, SMOKE_COOLDOWN_TICKS, 0f, EraThreeArsenal::smoke);
		put(ArmourySpec.W_DARTS, DARTS_ENERGY, DARTS_COOLDOWN_TICKS, DART_DAMAGE, EraThreeArsenal::darts);
		put(ArmourySpec.W_DECOY_DRONE, DRONE_ENERGY, DRONE_COOLDOWN_TICKS, DRONE_DAMAGE, EraThreeArsenal::decoyDrone);
		put(ArmourySpec.W_GRAVITY_WELL, WELL_ENERGY, WELL_COOLDOWN_TICKS, WELL_COLLAPSE, EraThreeArsenal::gravityWell);
		put(ArmourySpec.W_SOLAR_FLARE, FLARE_ENERGY, FLARE_COOLDOWN_TICKS, FLARE_DAMAGE, EraThreeArsenal::solarFlare);
		put(ArmourySpec.W_METEOR, METEOR_ENERGY, METEOR_COOLDOWN_TICKS, METEOR_DAMAGE_MAX, EraThreeArsenal::meteor);
		put(ArmourySpec.W_SWARM, SWARM_ENERGY, SWARM_COOLDOWN_TICKS, SWARM_DAMAGE, EraThreeArsenal::swarm);
		put(ArmourySpec.W_JACKHAMMER, EraThreeHulkbuster.JACK_ENERGY, EraThreeHulkbuster.JACK_COOLDOWN_TICKS, EraThreeHulkbuster.JACK_DAMAGE, EraThreeHulkbuster::jackhammer);
		put(ArmourySpec.W_CONTAINMENT, EraThreeHulkbuster.CAGE_ENERGY, EraThreeHulkbuster.CAGE_COOLDOWN_TICKS, EraThreeHulkbuster.CAGE_DAMAGE, EraThreeHulkbuster::containmentCage);
		put(ArmourySpec.W_VERONICA, EraThreeHulkbuster.DROP_ENERGY, EraThreeHulkbuster.DROP_COOLDOWN_TICKS, EraThreeHulkbuster.DROP_DAMAGE, EraThreeHulkbuster::veronicaDrop);
		put(ArmourySpec.W_RAZOR, EraFourBleedingEdge.DARTS_ENERGY, EraFourBleedingEdge.DARTS_COOLDOWN_TICKS, EraFourBleedingEdge.DART_DAMAGE, EraFourBleedingEdge::darts);
		put(ArmourySpec.W_WHIP, EraFourBleedingEdge.WHIP_ENERGY, EraFourBleedingEdge.WHIP_COOLDOWN_TICKS, EraFourBleedingEdge.WHIP_DAMAGE, EraFourBleedingEdge::whip);
		put(ArmourySpec.W_WATER, 0f, 10, 0f, p -> EraFourModelPrime.pick(p, EraFourModelPrime.WATER));
		put(ArmourySpec.W_SPACE, 0f, 10, 0f, p -> EraFourModelPrime.pick(p, EraFourModelPrime.SPACE));
		put(ArmourySpec.W_FIRE, 0f, 10, 0f, p -> EraFourModelPrime.pick(p, EraFourModelPrime.FIRE));
		put(ArmourySpec.W_STEALTH, 0f, 10, 0f, p -> EraFourModelPrime.pick(p, EraFourModelPrime.STEALTH));
		put(ArmourySpec.W_ANCHOR, EraFourGodkiller.ANCHOR_ENERGY, EraFourGodkiller.ANCHOR_COOLDOWN_TICKS, 0f, EraFourGodkiller::anchor);
		put(ArmourySpec.W_BE_CANNON, BleedingEdgeArsenal.CANNON_ENERGY, BleedingEdgeArsenal.CANNON_COOLDOWN_TICKS, BleedingEdgeArsenal.CANNON_MOST, p -> false); // both edges of V: EraFourHold
		put(ArmourySpec.W_BE_GATLING, 0f, BleedingEdgeArsenal.GATLING_COOLDOWN_TICKS, BleedingEdgeArsenal.GATLING_DAMAGE, p -> false);
		put(ArmourySpec.W_BE_SWORD, BleedingEdgeArsenal.SWORD_ENERGY, BleedingEdgeArsenal.SWORD_COOLDOWN_TICKS, BleedingEdgeArsenal.SWORD_DAMAGE, BleedingEdgeArsenal::sword);
		put(ArmourySpec.W_BE_TASER, BleedingEdgeArsenal.TASER_ENERGY, BleedingEdgeArsenal.TASER_COOLDOWN_TICKS, BleedingEdgeArsenal.TASER_DAMAGE, BleedingEdgeArsenal::taser);
		put(ArmourySpec.W_BE_SAWS, BleedingEdgeArsenal.SAWS_ENERGY, BleedingEdgeArsenal.SAWS_COOLDOWN_TICKS, BleedingEdgeArsenal.SAW_DAMAGE, BleedingEdgeArsenal::saws);
		put(ArmourySpec.W_BE_RAIL, BleedingEdgeArsenal.RAIL_ENERGY, BleedingEdgeArsenal.RAIL_COOLDOWN_TICKS, BleedingEdgeArsenal.RAIL_DAMAGE, BleedingEdgeArsenal::rail);
		put(ArmourySpec.W_BE_SONIC, BleedingEdgeArsenal.SONIC_ENERGY, BleedingEdgeArsenal.SONIC_COOLDOWN_TICKS, BleedingEdgeArsenal.SONIC_DAMAGE, BleedingEdgeArsenal::sonic);
		put(ArmourySpec.W_ES_SHELL, EndoSymMoves.SHELL_ENERGY, EndoSymMoves.SHELL_COOLDOWN_TICKS, 0f, EndoSymMoves::shell);
		put(ArmourySpec.W_ES_DOUBLE, EndoSymMoves.DOUBLE_ENERGY, EndoSymMoves.DOUBLE_COOLDOWN_TICKS, EndoSymMoves.DOUBLE_DAMAGE, EndoSymMoves::twin);
		put(ArmourySpec.W_ES_BUSTER, EndoSymMoves.BUSTER_ENERGY, EndoSymMoves.BUSTER_COOLDOWN_TICKS, EndoSymMoves.SLAM_DAMAGE, EndoSymMoves::buster);
		put(ArmourySpec.W_ES_CANNONS, EndoSymMoves.CANNONS_ENERGY, EndoSymMoves.CANNONS_COOLDOWN_TICKS, EndoSymMoves.CANNON_DAMAGE, p -> false); // both edges of V: EraFourHold
		put(ArmourySpec.W_ES_LASH, EraFourEndoSym.LASH_ENERGY, EraFourEndoSym.LASH_COOLDOWN_TICKS, EraFourEndoSym.LASH_DAMAGE, EraFourEndoSym::lash);
		put(ArmourySpec.W_ES_GRAB, EndoSymArsenal.GRAB_ENERGY, EndoSymArsenal.GRAB_COOLDOWN_TICKS, EndoSymArsenal.GRAB_DAMAGE, EndoSymArsenal::grab);
		put(ArmourySpec.W_ES_BLADE, EndoSymArsenal.BLADE_ENERGY, EndoSymArsenal.BLADE_COOLDOWN_TICKS, EndoSymArsenal.BLADE_DAMAGE, EndoSymArsenal::blade);
		put(ArmourySpec.W_ES_SMOTHER, EndoSymArsenal.SMOTHER_ENERGY, EndoSymArsenal.SMOTHER_COOLDOWN_TICKS, EndoSymArsenal.SMOTHER_DAMAGE, EndoSymArsenal::smother);
		put(ArmourySpec.W_ES_HAMMER, EndoSymArsenal.HAMMER_ENERGY, EndoSymArsenal.HAMMER_COOLDOWN_TICKS, EndoSymArsenal.HAMMER_DAMAGE, EndoSymArsenal::hammer);
		put(ArmourySpec.W_MP_BUSTER, 0f, 10, 0f, p -> EraFourModelPrime.pick(p, EraFourModelPrime.BUSTER));
		put(ArmourySpec.W_MP_PULSE, ModelPrimeArsenal.PULSE_ENERGY, ModelPrimeArsenal.PULSE_COOLDOWN_TICKS, ModelPrimeArsenal.PULSE_DAMAGE, ModelPrimeArsenal::pulse);
		put(ArmourySpec.W_MP_LANCE, ModelPrimeArsenal.LANCE_ENERGY, ModelPrimeArsenal.LANCE_COOLDOWN_TICKS, ModelPrimeArsenal.LANCE_DAMAGE, ModelPrimeArsenal::lance);
		put(ArmourySpec.W_MP_BOW, ModelPrimeArsenal.BOW_ENERGY, ModelPrimeArsenal.BOW_COOLDOWN_TICKS, ModelPrimeArsenal.BOW_MOST, p -> false); // both edges of V: EraFourHold
		put(ArmourySpec.W_MP_TRI, 0f, ModelPrimeArsenal.TRI_COOLDOWN_TICKS, ModelPrimeArsenal.TRI_DAMAGE, p -> false);
		put(ArmourySpec.W_GK_ORBITAL, GodkillerArsenal.ORBITAL_ENERGY, GodkillerArsenal.ORBITAL_COOLDOWN_TICKS, GodkillerArsenal.ORBITAL_DAMAGE, GodkillerArsenal::orbital);
		put(ArmourySpec.W_GK_HANDS, GodkillerArsenal.HANDS_ENERGY, GodkillerArsenal.HANDS_COOLDOWN_TICKS, GodkillerArsenal.HANDS_DAMAGE, GodkillerArsenal::hands);
		put(ArmourySpec.W_GK_LANCE, GodkillerArsenal.LANCE_ENERGY, GodkillerArsenal.LANCE_COOLDOWN_TICKS, GodkillerArsenal.LANCE_DAMAGE, GodkillerArsenal::lance);
		put(ArmourySpec.W_GK_CRUSH, GodkillerArsenal.CRUSH_ENERGY, GodkillerArsenal.CRUSH_COOLDOWN_TICKS, GodkillerArsenal.CRUSH_DAMAGE, GodkillerArsenal::crush);
		put(ArmourySpec.W_GK_LIGHTNING, GodkillerArsenal.LIGHTNING_ENERGY, GodkillerArsenal.LIGHTNING_COOLDOWN_TICKS, GodkillerArsenal.LIGHTNING_DAMAGE, GodkillerArsenal::lightning);
		put(ArmourySpec.W_GK_RING, GodkillerArsenal.RING_ENERGY, GodkillerArsenal.RING_COOLDOWN_TICKS, GodkillerArsenal.RING_DAMAGE, GodkillerArsenal::ring);
		put(ArmourySpec.W_GK_METEORS, GodkillerArsenal.METEORS_ENERGY, GodkillerArsenal.METEORS_COOLDOWN_TICKS, GodkillerArsenal.METEOR_DAMAGE, GodkillerArsenal::meteors);
		put(ArmourySpec.W_GK_OVERDRIVE, GodkillerArsenal.OVERDRIVE_ENERGY, GodkillerArsenal.OVERDRIVE_COOLDOWN_TICKS, 0f, GodkillerArsenal::overdrive);
		put(ArmourySpec.W_X_SATELLITE, ExtremisPlateArsenal.SAT_ENERGY, ExtremisPlateArsenal.SAT_COOLDOWN_TICKS, ExtremisPlateArsenal.SAT_DAMAGE, ExtremisPlateArsenal::satellite);
		put(ArmourySpec.W_X_DISH, 0f, ExtremisPlateArsenal.DISH_COOLDOWN_TICKS, 0f, p -> false); // held: EraFourHold
		// the Mk XVI's: ExtremisArsenal takes both edges of V itself (IronManArmoury.use)
		put(ArmourySpec.W_X_CLOAK, 0f, ExtremisArsenal.CLOAK_COOLDOWN_TICKS, 0f, p -> false);
		put(ArmourySpec.W_X_GRIPS, 0f, 0, 0f, p -> false);
		put(ArmourySpec.W_X_PULSE, ExtremisArsenal.PULSE_ENERGY, ExtremisArsenal.PULSE_COOLDOWN_TICKS, ExtremisArsenal.PULSE_DAMAGE, p -> false);
		put(ArmourySpec.W_X_STORM, ExtremisArsenal.STORM_ENERGY, ExtremisArsenal.STORM_COOLDOWN_TICKS, ExtremisArsenal.STORM_DAMAGE, p -> false);
		put(ArmourySpec.W_X_EMP, ExtremisArsenal.EMP_ENERGY, ExtremisArsenal.EMP_COOLDOWN_TICKS, ExtremisArsenal.EMP_MACHINE_DAMAGE, p -> false);
		put(ArmourySpec.W_X_LASERS, ExtremisArsenal.LASER_ENERGY, ExtremisArsenal.LASER_COOLDOWN_TICKS, ExtremisArsenal.LASER_DAMAGE, p -> false);
		put(ArmourySpec.W_X_THOUGHT, ExtremisArsenal.THOUGHT_ENERGY, ExtremisArsenal.THOUGHT_COOLDOWN_TICKS, 0f, p -> false);
		put(ArmourySpec.W_X_SPLIT, com.projecthero.mod.ironman.extremis.ExtremisCall.SPLIT_ENERGY, com.projecthero.mod.ironman.extremis.ExtremisCall.SPLIT_COOLDOWN_TICKS, 0f, p -> false);
		put(ArmourySpec.W_X_MIND, com.projecthero.mod.ironman.extremis.MindLink.ENERGY, com.projecthero.mod.ironman.extremis.MindLink.COOLDOWN_TICKS, 0f, p -> false);
		put(ArmourySpec.W_AIRSTRIKE, STRIKE_ENERGY, STRIKE_COOLDOWN_TICKS, STRIKE_DAMAGE, EraThreeArsenal::airstrike);
	}

	private EraThreeArsenal() {
	}

	private static void put(String id, float energy, int cooldown, float damage, Predicate<ServerPlayer> fire) {
		BY_ID.put(id, new Weapon(id, energy, cooldown, damage, fire));
	}

	/** The weapon with this wheel id, or null (one of the shared ones). */
	public static Weapon of(String id) {
		return BY_ID.get(id);
	}

	public static java.util.Collection<Weapon> all() {
		return BY_ID.values();
	}

	// ================================================================== Wraith

	private static boolean smoke(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, SMOKE_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, SMOKE_RANGE));
		ArsenalEntity.spawn(p, ArsenalEntity.SMOKE, at, SMOKE_TICKS);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.CANDLE_EXTINGUISH, 1.4f, 0.5f);
		return true;
	}

	private static boolean darts(ServerPlayer p) {
		List<LivingEntity> targets = EraOneMk34Access.frontTargets(p, DART_RANGE, 24).stream()
				.filter(p::hasLineOfSight).limit(DARTS).toList(); // none wasted on somebody behind a wall
		Vec3 look = p.getLookAngle(), right = EraOneMk34Access.rightOf(p, look);
		for (int i = 0; i < DARTS; i++) {
			Vec3 from = (i % 2 == 0 ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p));
			LivingEntity t = targets.isEmpty() ? null : targets.get(i % targets.size());
			Vec3 dir = look.add(right.scale((i - (DARTS - 1) / 2.0) * 0.16)).normalize(); // a fan; the ones with a target bend to it
			ArsenalEntity.dart(p, from, dir, t);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 10);
		EraOneMk34Access.sound(p, SoundEvents.CROSSBOW_SHOOT, 0.9f, 1.7f);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 0.6f, 1.6f);
		return true;
	}

	private static boolean decoyDrone(ServerPlayer p) {
		Vec3 f = EraOneMk1Moves.flatLook(p);
		double ahead = Math.max(1.0, Math.min(DRONE_AHEAD, EraOneMk34Access.wallDistance(p, p.getEyePosition(), f, DRONE_AHEAD + 0.6) - 0.6));
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(f.scale(ahead)).add(0, 0.5, 0));
		IronManHoloDecoyEntity image = IronManHoloDecoyEntity.spawnWalking(p.serverLevel(), p, at, DRONE_TICKS + 10, IronManHoloDecoyEntity.STYLE_ERA3, f, 0.04);
		if (image == null) {
			return false;
		}
		ArsenalEntity.decoy(p, p.getEyePosition().add(f.scale(0.6)), image);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, IronManSounds.SERVO, 0.9f, 1.6f);
		EraOneMk34Access.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5f, 1.8f);
		return true;
	}

	// ================================================================== Starbound

	private static boolean gravityWell(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, WELL_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, WELL_RANGE)).add(0, 1.6, 0);
		ArsenalEntity.well(p, EraOneMk34Access.palm(p), at);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 14);
		EraOneMk34Access.sound(p, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.0f, 0.6f);
		return true;
	}

	private static boolean solarFlare(ServerPlayer p) {
		ArsenalEntity.spawn(p, ArsenalEntity.FLARE, EraOneMk34Access.chest(p), FLARE_CHARGE_TICKS + 18);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK1_FIRE_NOVA, FLARE_CHARGE_TICKS + 10);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.6f);
		return true;
	}

	private static boolean meteor(ServerPlayer p) {
		Vec3 from = EraOneMk34Access.palm(p), look = p.getLookAngle();
		LivingEntity t = EraOneMk34Access.target(p, METEOR_RANGE);
		Vec3 at = t != null ? EraOneMk34Access.centre(t) : p.getEyePosition().add(look.scale(METEOR_RANGE));
		ArsenalEntity.meteor(p, from.add(look.scale(0.6)), at.subtract(from).normalize());
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_BLAST, 14);
		EraOneMk34Access.sound(p, SoundEvents.GHAST_SHOOT, 1.0f, 0.6f);
		EraOneMk34Access.sound(p, IronManSounds.ROCKET_LAUNCH, 0.9f, 0.7f);
		return true;
	}

	// ================================================================== Legion Command

	private static boolean swarm(ServerPlayer p) {
		ArsenalEntity.spawn(p, ArsenalEntity.SWARM, p.position(), SWARM_TICKS);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 14);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_POD, 1.0f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.7f, 1.5f);
		return true;
	}

	/** A parked suit (the nearest that can fly) strafes the line; with none out, two of the armour's own drones do. */
	private static Component suitName(String id) {
		var suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(id);
		return suit == null ? Component.literal(id) : Component.translatable(suit.nameKey());
	}

	private static boolean airstrike(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, STRIKE_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, STRIKE_RANGE));
		Vec3 way = at.subtract(p.position()).multiply(1, 0, 1);
		way = way.lengthSqr() < 1.0 ? EraOneMk1Moves.flatLook(p) : way.normalize();
		IronManSentryEntity suit = p.serverLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(STRIKE_RANGE),
				s -> s.isOwner(p) && EraThreeLegion.joins(s) && !s.striking()).stream().min(Comparator.comparingDouble(s -> s.distanceToSqr(at))).orElse(null);
		ArsenalEntity strike = ArsenalEntity.strike(p, at, way, suit != null);
		if (suit != null) {
			suit.strafe(p, strike);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, 14);
		EraOneMk34Access.sound(p, IronManSounds.TARGET_LOCK, 1.0f, 0.8f);
		p.displayClientMessage(suit != null ? Component.translatable("message.projecthero.ironman.e3mk15.strike_suit", suitName(suit.suitId()))
				: Component.translatable("message.projecthero.ironman.e3mk15.strike_drones"), true);
		return true;
	}

	/** Where whatever flies the airstrike is, {@code age} ticks after the call: in low over the line, climbing away at both ends. */
	public static Vec3 strikePath(Vec3 at, Vec3 way, double height, double age) {
		double k = Math.max(0, Math.min(1, (age - STRIKE_WARN_TICKS) / STRIKE_RUN_TICKS)), u = (k * 2 - 1) * STRIKE_APPROACH;
		double off = u / STRIKE_APPROACH;
		return at.add(way.scale(u)).add(0, height + 6.0 * off * off, 0);
	}

	/** A burst both blasts here share: hurt and shove everything round {@code at}. */
	public static int blast(ServerPlayer p, ServerLevel level, Vec3 at, double radius, float damage, double shove) {
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, at, radius)) {
			if (EraOneMk34Access.hit(p, e, damage)) {
				EraOneMk34Access.shove(e, at, shove, 0.3);
				n++;
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, radius * 0.25, radius * 0.15, radius * 0.25, 0);
		return n;
	}
}
