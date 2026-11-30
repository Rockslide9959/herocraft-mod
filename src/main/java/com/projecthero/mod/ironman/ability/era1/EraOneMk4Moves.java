package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I: the Mk IV HYDRO moveset ({@code mark_4}, ids {@code e1mk4_*}) -- the deep-sea suit: compressed-air
 * repulsors, electric-eel arcs, a harpoon, water-pressure crushes, jets, an ink screen, a tractor beam and a sonar ping.
 * <pre>
 *   R        Repulsor Blast (air)   12, a compressed-air shockwave (no glowing beam), knockback; random hand
 *   Shift+R  Pressure Cannon        HOLD: charge 1 s, release = 22 to everything on a ~20-block line, strong knockback
 *   G        Eel Lash               10 + arcs to 2 more nearby (6 each), 1 s stun; underwater also every mob in water within 4 (6)
 *   Shift+G  Eel Discharge          14 within 5 (10 underwater), 1 s stun
 *   Z        Harpoon                10; a mob is reeled in (a boss / big mob reels YOU in), a block pulls you to it; fall-safe
 *   Shift+Z  Abyssal Crush          ULTIMATE: charge 1 s, then 30 at the centre falling to 10 at 8 blocks + Slowness III 4 s;
 *                                   underwater / in rain: radius 12 and everything is dragged in first
 *   X        Hydro Jets             a jet burst along the aim: ~6 blocks on land, a 16-block dash underwater; fall-safe
 *   Shift+X  Depth Dive             rocket along the aim (down into a slam, up out of the water for a breach); 12 within 3
 *   V        Ink Screen             a 6 s ink cloud: mobs cannot target you / your squad in it (the Mk I smoke rules), blinded
 *   Shift+V  Tractor Beam           a TOGGLE: latch onto what you aim at within 30 (items, players, squadmates, mobs) and hold
 *                                   it out along your look; the scroll wheel sets the distance (2-30); 4 energy a second
 *   C        Sonar Ping             tap: every mob within 32 outlined 6 s (yours only), ores within 16 shown
 *   hold C   Reactor Overload       held 1 s: the next hit x2 (the Mk I's shared overload)
 * </pre>
 * Passives (here + {@code IronManPassives} + {@code mixin.LivingEntityHydroWalkMixin}): 25% slower walking and lower jumps on
 * land; in water it walks like on land (land physics, no float), sprint-swims much faster, flies faster; clear water vision;
 * unlimited air; the faceplate stays sealed. Every number the user sets is a named constant here (the kit reads them).
 */
public final class EraOneMk4Moves {
	public static final String SUIT = "mark_4";

	// ---------------------------------------------------------------- passives
	/** Walking on land: -25% (ADD_MULTIPLIED_TOTAL) -- not in water, not flying. */
	public static final double LAND_WALK_PENALTY = -0.25;
	/** Jumping on land: -8% jump strength (~1.06 blocks instead of 1.25, a full block still clears). */
	public static final double LAND_JUMP_PENALTY = -0.08;
	/** Sprint-swimming: +50% movement speed on top of the full water efficiency and Dolphin's Grace. */
	public static final double SWIM_SPEED_BONUS = 0.5;
	/** Flying underwater: x1.6 flight speed. */
	public static final double WATER_FLIGHT_MULTIPLIER = 1.6;

	// ---------------------------------------------------------------- R / Shift+R
	public static final String AIR_BLAST_ID = "e1mk4_air_blast";
	public static final float AIR_BLAST_DAMAGE = 12f;
	public static final int AIR_BLAST_COOLDOWN_TICKS = 20;
	public static final float AIR_BLAST_ENERGY = 8f;
	public static final double AIR_BLAST_RANGE = 32.0;
	public static final double AIR_BLAST_WIDTH = 0.8;
	public static final double AIR_BLAST_KNOCK = 1.3;
	public static final String CANNON_ID = "e1mk4_pressure_cannon";
	public static final float CANNON_DAMAGE = 22f;
	public static final int CANNON_COOLDOWN_TICKS = 6 * 20;
	public static final float CANNON_ENERGY = 20f;
	public static final int CANNON_CHARGE_TICKS = 20;
	/** A held charge fires itself after this long. */
	public static final int CANNON_MAX_HOLD_TICKS = 3 * 20;
	public static final double CANNON_RANGE = 20.0;
	public static final double CANNON_WIDTH = 1.1;
	public static final double CANNON_KNOCK = 2.4;
	public static final double CANNON_LIFT = 0.4;
	/** An early release deals this share at the least (full at {@link #CANNON_CHARGE_TICKS}). */
	public static final float CANNON_MIN_SHARE = 0.5f;

	// ---------------------------------------------------------------- G / Shift+G
	public static final String EEL_LASH_ID = "e1mk4_eel_lash";
	public static final float EEL_LASH_DAMAGE = 10f;
	public static final float EEL_CHAIN_DAMAGE = 6f;
	public static final int EEL_CHAIN_COUNT = 2;
	public static final double EEL_CHAIN_RADIUS = 6.0;
	public static final double EEL_WATER_ARC_RADIUS = 4.0;
	public static final int EEL_STUN_TICKS = 20;
	public static final double EEL_RANGE = 20.0;
	public static final int EEL_LASH_COOLDOWN_TICKS = 5 * 20;
	public static final float EEL_LASH_ENERGY = 12f;
	public static final String DISCHARGE_ID = "e1mk4_eel_discharge";
	public static final float DISCHARGE_DAMAGE = 14f;
	public static final double DISCHARGE_RADIUS = 5.0;
	public static final double DISCHARGE_WATER_RADIUS = 10.0;
	public static final int DISCHARGE_STUN_TICKS = 20;
	public static final int DISCHARGE_COOLDOWN_TICKS = 10 * 20;
	public static final float DISCHARGE_ENERGY = 20f;

	// ---------------------------------------------------------------- Z / Shift+Z
	public static final String HARPOON_ID = "e1mk4_harpoon";
	public static final float HARPOON_DAMAGE = 10f;
	public static final double HARPOON_RANGE = 24.0;
	public static final int HARPOON_COOLDOWN_TICKS = 6 * 20;
	public static final float HARPOON_ENERGY = 10f;
	/** Reel speeds (blocks a tick) and when the reel stops. */
	public static final double HARPOON_PULL_MOB_SPEED = 1.1;
	public static final double HARPOON_PULL_SELF_SPEED = 1.3;
	public static final double HARPOON_STOP_DISTANCE = 2.0;
	public static final int HARPOON_MAX_TICKS = 30;
	/** A mob wider / taller than this (or any boss) is too heavy: you are reeled to it instead. */
	public static final double HARPOON_HEAVY_WIDTH = 1.4;
	public static final double HARPOON_HEAVY_HEIGHT = 2.6;
	public static final String CRUSH_ID = "e1mk4_abyssal_crush";
	public static final float CRUSH_DAMAGE = 30f;
	public static final float CRUSH_EDGE_DAMAGE = 10f;
	/** Full damage out to here, then falling off to {@link #CRUSH_EDGE_DAMAGE} at the edge. */
	public static final double CRUSH_FULL_RADIUS = 2.0;
	public static final double CRUSH_RADIUS = 8.0;
	public static final double CRUSH_WET_RADIUS = 12.0;
	public static final int CRUSH_CHARGE_TICKS = 20;
	public static final int CRUSH_SLOW_TICKS = 4 * 20;
	public static final int CRUSH_SLOW_AMPLIFIER = 2;
	/** Underwater / in rain: the drag toward you during the charge (blocks a tick, capped). */
	public static final double CRUSH_DRAG_SPEED = 0.5;
	public static final int CRUSH_COOLDOWN_TICKS = 90 * 20;
	public static final float CRUSH_ENERGY = 60f;

	// ---------------------------------------------------------------- X / Shift+X
	public static final String JETS_ID = "e1mk4_hydro_jets";
	public static final double JETS_LAND_BLOCKS = 6.0;
	public static final double JETS_WATER_BLOCKS = 16.0;
	public static final double JETS_WATER_SPEED = 1.6;
	public static final int JETS_COOLDOWN_TICKS = 3 * 20;
	public static final float JETS_ENERGY = 8f;
	public static final String DIVE_ID = "e1mk4_depth_dive";
	public static final float DIVE_DAMAGE = 12f;
	public static final double DIVE_RADIUS = 3.0;
	public static final double DIVE_SPEED = 1.8;
	public static final int DIVE_MAX_TICKS = 40;
	/** Leaving the water going up: a breach launch of this much upward speed (then fall-safe, a slam on landing). */
	public static final double DIVE_BREACH_VY = 1.2;
	public static final int DIVE_COOLDOWN_TICKS = 8 * 20;
	public static final float DIVE_ENERGY = 15f;
	public static final int FALL_SAFE_TICKS = 100;

	// ---------------------------------------------------------------- V / Shift+V
	public static final String INK_ID = "e1mk4_ink_screen";
	public static final int INK_TICKS = 6 * 20;
	public static final double INK_RADIUS = 5.0;
	public static final double INK_WATER_RADIUS = 7.0;
	public static final int INK_COOLDOWN_TICKS = 14 * 20;
	public static final float INK_ENERGY = 15f;
	public static final String TRACTOR_ID = "e1mk4_tractor_beam";
	public static final double TRACTOR_RANGE = 30.0;
	public static final float TRACTOR_MIN_DISTANCE = 2f;
	public static final float TRACTOR_MAX_DISTANCE = 30f;
	/** One scroll notch moves the hold point this far. */
	public static final float TRACTOR_SCROLL_STEP = 1f;
	public static final float TRACTOR_ENERGY_PER_SECOND = 4f;
	/** The hold distance eases toward the scrolled one by this share a tick. */
	public static final float TRACTOR_SMOOTH = 0.25f;
	/** The pull toward the hold point: velocity = gap x spring, capped. Bosses move at a fraction of it. */
	public static final double TRACTOR_SPRING = 0.35;
	public static final double TRACTOR_MAX_SPEED = 1.6;
	public static final double TRACTOR_BOSS_FACTOR = 0.2;
	/** Line of sight lost this long lets go. */
	public static final int TRACTOR_LOS_GRACE_TICKS = 20;
	/** A dropped player takes no fall damage for this long. */
	public static final int TRACTOR_FALL_GRACE_TICKS = 60;
	/** The cooldown after letting go. */
	public static final int TRACTOR_COOLDOWN_TICKS = 10 * 20;
	public static final float TRACTOR_CLASH_POWER = 0.8f;
	public static final int TRACTOR_COLOUR = 0x7FFFE8;
	/** Synced (TonyStarkState.abilityReadyAt, {@code mark_4/<key>}): the hold distance in tenths while latched; absent = off. */
	public static final String TRACTOR_DIST_KEY = "e1mk4_tractor_dist";

	// ---------------------------------------------------------------- C
	public static final String SONAR_ID = "e1mk4_sonar_ping";
	public static final double SONAR_RADIUS = 32.0;
	public static final int SONAR_MARK_TICKS = 6 * 20;
	public static final int SONAR_ORE_RADIUS = 16;
	public static final int SONAR_ORE_MAX = 96;
	public static final int SONAR_COOLDOWN_TICKS = 12 * 20;
	public static final float SONAR_ENERGY = 10f;
	public static final String OVERLOAD_ID = "e1mk4_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;

	private static final DustParticleOptions EEL = new DustParticleOptions(new org.joml.Vector3f(0.55f, 0.85f, 1f), 0.9f);
	private static final DustParticleOptions ORE = new DustParticleOptions(new org.joml.Vector3f(0.25f, 1f, 0.85f), 1.4f);
	private static final DustParticleOptions WATER = new DustParticleOptions(new org.joml.Vector3f(0.15f, 0.45f, 0.85f), 1.6f);

	/** Pose / beam kinds (client IronManAbilityVisuals / IronManMk4Visuals). */
	public static final int BEAM_AIR = 17;
	public static final int BEAM_EEL = 18;
	public static final int BEAM_TRACTOR = 19;
	public static final int BEAM_HARPOON = 20;
	public static final int BEAM_CANNON = 21;

	private static boolean hooked;

	private EraOneMk4Moves() {
	}

	static void init() {
		EraOneMk34State.initialize();
		hooks();
		EraOneMk3Moves.tap(AIR_BLAST_ID, (p, suit, m) -> airBlast(p, m.damage()));
		IronManEraOne.register(CANNON_ID, (p, suit, m, pressed) -> cannonKey(p, pressed));
		EraOneMk3Moves.tap(EEL_LASH_ID, (p, suit, m) -> eelLash(p));
		EraOneMk3Moves.tap(DISCHARGE_ID, (p, suit, m) -> eelDischarge(p));
		EraOneMk3Moves.tap(HARPOON_ID, (p, suit, m) -> harpoon(p));
		EraOneMk3Moves.tap(CRUSH_ID, (p, suit, m) -> abyssalCrush(p));
		EraOneMk3Moves.tap(JETS_ID, (p, suit, m) -> hydroJets(p));
		EraOneMk3Moves.tap(DIVE_ID, (p, suit, m) -> depthDive(p));
		EraOneMk3Moves.tap(INK_ID, (p, suit, m) -> inkScreen(p));
		EraOneMk3Moves.tap(TRACTOR_ID, (p, suit, m) -> tractorKey(p, suit));
		IronManEraOne.register(SONAR_ID, EraOneMk4Moves::sonarOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** A player dropped by a tractor beam takes no fall damage for a moment (the wearer's own fall safety is the Mk III hook's). */
	private static void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p
				&& source.is(DamageTypeTags.IS_FALL) && tractorGrace(p)));
	}

	private static IronManSuit mk4() {
		return IronManSuits.byId(SUIT);
	}

	/** The suit the moves belong to (gametests). */
	public static IronManSuit suit() {
		return mk4();
	}

	// ================================================================== passives (either side)

	/** Is the full Mk IV worn? Either side (the armour slots are synced). */
	public static boolean wearing(Player p) {
		return p != null && IronManArmor.wearingFullSuit(p, SUIT);
	}

	/**
	 * Does this player walk underwater like on land right now (the full Mk IV, in water, not sprint-swimming, not flying)? Either
	 * side: {@code mixin.LivingEntityHydroWalkMixin} gives them the land physics in water (no drag, normal gravity, seabed jumps).
	 */
	public static boolean walksUnderwater(Player p) {
		return p.isInWater() && !p.isSwimming() && !p.getAbilities().flying && !p.isSpectator() && !p.isPassenger()
				&& !p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) && wearing(p);
	}

	/** Clear water vision (no water fog, full water brightness): the full Mk IV with its eyes under water. Either side. */
	public static boolean clearWaterVision(Player p) {
		return p != null && p.isEyeInFluid(FluidTags.WATER) && wearing(p);
	}

	/** The land penalty applies (the full Mk IV on its feet out of the water, not flying). */
	public static boolean landPenalty(Player p) {
		return !p.isInWater() && !p.getAbilities().flying && !p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false);
	}

	/** The client flight's speed multiplier underwater ({@link #WATER_FLIGHT_MULTIPLIER} in water, else 1). */
	public static double waterFlightMultiplier(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && p.isInWater() ? WATER_FLIGHT_MULTIPLIER : 1.0;
	}

	/** In water (the fluid at the feet / body, not only the synced flag -- works the tick you jump in). */
	public static boolean wet(ServerPlayer p) {
		return p.isInWater() || p.level().getFluidState(BlockPos.containing(p.getX(), p.getY() + 0.3, p.getZ())).is(FluidTags.WATER);
	}

	private static boolean wetAt(ServerLevel level, Vec3 at) {
		return level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
	}

	/** Underwater or standing in rain (the Abyssal Crush's big version). */
	public static boolean soaked(ServerPlayer p) {
		return wet(p) || p.level().isRainingAt(BlockPos.containing(p.getEyePosition())) || p.level().isRainingAt(p.blockPosition());
	}

	/** Standing on something (the synced flag, or a solid block right under the feet). */
	private static boolean grounded(ServerPlayer p) {
		if (p.onGround()) {
			return true;
		}
		BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
		return !p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty();
	}

	private static void fallSafe(ServerPlayer p, EraOneMk34State.P s) {
		long now = p.level().getGameTime();
		s.fallSafeStart = now;
		s.fallSafeUntil = now + FALL_SAFE_TICKS;
		p.resetFallDistance();
	}

	private static void cooldown(ServerPlayer p, String key, int ticks) {
		TonyStark.triggerCooldown(p, SUIT, key, ticks);
	}

	private static boolean cooledDown(ServerPlayer p, String key) {
		if (TonyStark.abilityReady(p, SUIT, key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, SUIT, key) / 20.0f)), true);
		return false;
	}

	// ================================================================== R: Repulsor Blast (air)

	/**
	 * One compressed-air shot from {@code from} along the aim: {@code damage} to the first thing within {@code width} of the line
	 * (every one when {@code pierce}), each shoved {@code knock} along the shot. Drawn as a travelling shockwave (beam kind
	 * {@code kind}); underwater a bubble trail. Returns what it hit.
	 */
	private static List<LivingEntity> airShot(ServerPlayer p, Vec3 from, double range, double width, boolean pierce, float damage,
			double knock, double lift, int kind) {
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), range).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, range);
		Vec3 end = from.add(dir.scale(len));
		List<LivingEntity> hits = EraOneMk34Access.along(p, from, end, width);
		if (!pierce && !hits.isEmpty()) {
			hits = List.of(hits.get(0));
			end = EraOneMk34Access.centre(hits.get(0));
		}
		EraOneMk34Access.broadcastBeam(p, from, end, kind);
		for (LivingEntity e : hits) {
			if (EraOneMk34Access.hit(p, e, damage)) {
				double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				e.setDeltaMovement(e.getDeltaMovement().scale(0.2).add(dir.scale(knock * resist)).add(0, lift * resist, 0));
				e.hurtMarked = true;
				e.hasImpulse = true;
			}
		}
		ServerLevel level = EraOneMk34Access.level(p);
		if (wet(p) || wetAt(level, from)) {
			EraOneMk34Access.line(level, from, end, ParticleTypes.BUBBLE, 3.0);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, end.x, end.y, end.z, 16, 0.3, 0.3, 0.3, 0.1);
		} else {
			level.sendParticles(ParticleTypes.GUST, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.CLOUD, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.05);
		return hits;
	}

	private static boolean airBlast(ServerPlayer p, float damage) {
		boolean left = RepulsorArm.pick(p); // v0.17.7 (user): either palm, 50/50 per shot
		Vec3 from = RepulsorArm.palm(p, left);
		airShot(p, from, AIR_BLAST_RANGE, AIR_BLAST_WIDTH, false, damage, AIR_BLAST_KNOCK, 0.2, BEAM_AIR);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.SMALL_GUST, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.02);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK4_AIR_BLAST_LEFT : IronManAbilityFx.MK4_AIR_BLAST, IronManAbilityFx.MK4_SHOT_TICKS);
		EraOneMk34Access.soundAt(level, from, SoundEvents.WIND_CHARGE_BURST, 0.9f, 1.35f + p.getRandom().nextFloat() * 0.1f);
		if (wet(p)) {
			EraOneMk34Access.soundAt(level, from, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.8f, 1.6f);
		}
		return true;
	}

	// ================================================================== Shift+R: Pressure Cannon (HOLD)

	/** The charge share {@link #CANNON_MIN_SHARE}..1 for a hold of {@code held} ticks. */
	public static float cannonShare(long held) {
		return (float) Math.max(CANNON_MIN_SHARE, Math.min(1.0, held / (double) CANNON_CHARGE_TICKS));
	}

	/** HOLD: the press commits (pays, cooldown) and starts the charge; the release (or 3 s) fires the cannon. */
	private static boolean cannonKey(ServerPlayer p, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			if (s.cannonStart != 0L) {
				return false;
			}
			s.cannonStart = now;
			EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_CHARGE, 8);
			IronManSounds.play(p, SoundEvents.BREEZE_INHALE, 0.9f, 0.7f);
			return true;
		}
		if (s.cannonStart != 0L) {
			fireCannon(p, s, now);
		}
		return false;
	}

	private static void tickCannon(ServerPlayer p, EraOneMk34State.P s, long now) {
		long held = now - s.cannonStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_CANNON_CHARGE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = cannonMuzzle(p);
		if (held % 3 == 0) {
			// air drawn in toward the palms
			for (int i = 0; i < 4; i++) {
				double a = p.getRandom().nextDouble() * Math.PI * 2;
				Vec3 off = new Vec3(Math.cos(a), p.getRandom().nextDouble() - 0.5, Math.sin(a)).scale(1.2);
				Vec3 at = c.add(off);
				Vec3 v = off.scale(-0.12);
				level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD, at.x, at.y, at.z, 0, v.x, v.y, v.z, 1.0);
			}
		}
		if (held == CANNON_CHARGE_TICKS) {
			level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			IronManSounds.play(p, IronManSounds.REPULSOR_READY, 0.7f, 0.7f);
		}
		if (held >= CANNON_MAX_HOLD_TICKS) {
			fireCannon(p, s, now);
		}
	}

	private static Vec3 cannonMuzzle(ServerPlayer p) {
		return p.getEyePosition().add(p.getLookAngle().scale(0.7)).add(0, -0.35, 0);
	}

	private static void fireCannon(ServerPlayer p, EraOneMk34State.P s, long now) {
		long held = now - s.cannonStart;
		s.cannonStart = 0L;
		float share = cannonShare(held);
		Vec3 from = cannonMuzzle(p);
		airShot(p, from, CANNON_RANGE, CANNON_WIDTH, true, CANNON_DAMAGE * share, CANNON_KNOCK * share, CANNON_LIFT, BEAM_CANNON);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_BLAST, IronManAbilityFx.MK4_BLAST_TICKS);
		EraOneMk34Access.soundAt(level, from, SoundEvents.BREEZE_WIND_CHARGE_BURST, 1.3f, 0.6f + 0.2f * share);
		EraOneMk34Access.soundAt(level, from, SoundEvents.WIND_CHARGE_BURST, 1.0f, 0.75f);
		// the recoil
		EraOneMk34Access.launch(p, p.getDeltaMovement().add(p.getLookAngle().scale(-0.35 * share)));
	}

	/** Gametests: is the Pressure Cannon charging? */
	public static boolean cannonCharging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.cannonStart != 0L;
	}

	// ================================================================== G: Eel Lash / Shift+G: Eel Discharge

	private static LivingEntity aimTarget(ServerPlayer p, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		if (t == null) {
			List<LivingEntity> c = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), range, 12.0);
			t = c.isEmpty() ? null : c.get(0);
		}
		return t;
	}

	private static void shock(ServerPlayer p, LivingEntity e, float damage, int stunTicks) {
		EraOneMk34Access.hit(p, e, damage);
		if (e instanceof Mob m) {
			EraOneMk34Access.stun(m, stunTicks);
		}
		Vec3 c = EraOneMk34Access.centre(e);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.4, 0.3, 0.15);
	}

	/**
	 * {@link #EEL_LASH_DAMAGE} + a 1 s stun to the target, then it arcs on to the {@link #EEL_CHAIN_COUNT} nearest others within
	 * {@link #EEL_CHAIN_RADIUS} ({@link #EEL_CHAIN_DAMAGE} each); in water also to every mob in water within
	 * {@link #EEL_WATER_ARC_RADIUS} of the target.
	 */
	private static boolean eelLash(ServerPlayer p) {
		LivingEntity t = aimTarget(p, EEL_RANGE);
		Vec3 from = EraOneMk34Access.palm(p);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_EEL_LASH, IronManAbilityFx.MK4_LASH_TICKS);
		EraOneMk34Access.soundAt(level, from, SoundEvents.TRIDENT_THUNDER, 0.35f, 1.9f);
		IronManSounds.play(p, IronManSounds.REPULSOR_ZAP, 0.9f, 0.6f);
		if (t == null) {
			Vec3 end = from.add(p.getLookAngle().scale(EraOneMk34Access.wallDistance(p, from, p.getLookAngle(), EEL_RANGE * 0.5)));
			EraOneMk34Access.broadcastBeam(p, from, end, BEAM_EEL);
			return true; // a whiff still costs the move
		}
		Set<Integer> done = new HashSet<>();
		done.add(t.getId());
		shock(p, t, EEL_LASH_DAMAGE, EEL_STUN_TICKS);
		EraOneMk34Access.broadcastBeam(p, from, EraOneMk34Access.centre(t), BEAM_EEL);
		Vec3 tc = EraOneMk34Access.centre(t);
		List<LivingEntity> near = new ArrayList<>(EraOneMk34Access.around(p, tc, EEL_CHAIN_RADIUS));
		near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(t)));
		LivingEntity prev = t;
		int chained = 0;
		for (LivingEntity e : near) {
			if (chained >= EEL_CHAIN_COUNT) {
				break;
			}
			if (!done.add(e.getId())) {
				continue;
			}
			shock(p, e, EEL_CHAIN_DAMAGE, EEL_STUN_TICKS);
			EraOneMk34Access.broadcastBeam(p, EraOneMk34Access.centre(prev), EraOneMk34Access.centre(e), BEAM_EEL);
			prev = e;
			chained++;
		}
		if (wet(p) || t.isInWater()) {
			for (LivingEntity e : EraOneMk34Access.around(p, tc, EEL_WATER_ARC_RADIUS)) {
				if (e.isInWater() && done.add(e.getId())) {
					shock(p, e, EEL_CHAIN_DAMAGE, EEL_STUN_TICKS);
					EraOneMk34Access.broadcastBeam(p, tc, EraOneMk34Access.centre(e), BEAM_EEL);
				}
			}
			level.sendParticles(ParticleTypes.BUBBLE, tc.x, tc.y, tc.z, 30, EEL_WATER_ARC_RADIUS * 0.4, 0.6, EEL_WATER_ARC_RADIUS * 0.4, 0.05);
		}
		EraOneMk34Access.soundAt(level, tc, SoundEvents.GUARDIAN_ATTACK, 0.6f, 1.8f);
		return true;
	}

	/** The Eel Discharge's radius: {@link #DISCHARGE_RADIUS}, doubled underwater. */
	public static double dischargeRadius(boolean wet) {
		return wet ? DISCHARGE_WATER_RADIUS : DISCHARGE_RADIUS;
	}

	private static boolean eelDischarge(ServerPlayer p) {
		boolean wet = wet(p);
		double r = dischargeRadius(wet);
		Vec3 c = p.position().add(0, 1.0, 0);
		ServerLevel level = EraOneMk34Access.level(p);
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c, r)) {
			shock(p, e, DISCHARGE_DAMAGE, DISCHARGE_STUN_TICKS);
			if (n++ < 8) {
				EraOneMk34Access.broadcastBeam(p, c, EraOneMk34Access.centre(e), BEAM_EEL);
			}
		}
		for (int i = 1; i <= 3; i++) {
			EraOneMk34Access.ring(level, c, r * i / 3.0, i == 3 ? ParticleTypes.ELECTRIC_SPARK : EEL, 16 + i * 10);
		}
		if (wet) {
			level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 80, r * 0.4, 1.0, r * 0.4, 0.1);
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_EEL_DISCHARGE, IronManAbilityFx.MK4_DISCHARGE_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.TRIDENT_THUNDER, 0.6f, 1.6f);
		IronManSounds.play(p, IronManSounds.REPULSOR_CHARGED_BLAST, 0.7f, 1.6f);
		return true;
	}

	// ================================================================== Z: Harpoon

	/** Too heavy to reel in (a boss, or wider / taller than the harpoon can drag): the wearer goes to it instead. */
	public static boolean heavy(LivingEntity e) {
		return com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e) || e.getBbWidth() > HARPOON_HEAVY_WIDTH
				|| e.getBbHeight() > HARPOON_HEAVY_HEIGHT;
	}

	/**
	 * A harpoon on a cable along the aim (hit-scan, {@link #HARPOON_RANGE}): a mob takes {@link #HARPOON_DAMAGE} and is reeled to
	 * you (a heavy one reels you to it); a block reels you to it. Nothing in range: refused, no cooldown.
	 */
	private static boolean harpoon(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = IronManTargeting.aim(p, eye, p.getLookAngle(), HARPOON_RANGE).normalize();
		Vec3 far = eye.add(dir.scale(HARPOON_RANGE));
		BlockHitResult bh = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 stop = bh.getType() == HitResult.Type.MISS ? far : bh.getLocation();
		EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, stop,
				new AABB(eye, stop).inflate(1.0), e -> e instanceof LivingEntity le && e != p && le.isAlive() && HeroTargets.canHarm(p, e), 0.3f);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 hand = EraOneMk34Access.palm(p);
		long now = p.level().getGameTime();
		if (eh != null && eh.getEntity() instanceof LivingEntity t) {
			EraOneMk34Access.hit(p, t, HARPOON_DAMAGE);
			s.harpoonTarget = t.getId();
			s.harpoonPhase = heavy(t) ? 2 : 1;
			s.harpoonPoint = EraOneMk34Access.centre(t);
			EraOneMk34Access.soundAt(level, s.harpoonPoint, SoundEvents.TRIDENT_HIT, 1.0f, 0.9f);
		} else if (bh.getType() == HitResult.Type.BLOCK) {
			s.harpoonTarget = -1;
			s.harpoonPhase = 3;
			s.harpoonPoint = bh.getLocation();
			EraOneMk34Access.soundAt(level, s.harpoonPoint, SoundEvents.TRIDENT_HIT_GROUND, 1.0f, 1.0f);
		} else {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.harpoon_nothing"), true);
			return false;
		}
		s.harpoonStart = now;
		if (s.harpoonPhase != 1) {
			fallSafe(p, s);
		}
		EraOneMk34Access.broadcastBeam(p, hand, s.harpoonPoint, BEAM_HARPOON);
		level.sendParticles(ParticleTypes.CRIT, s.harpoonPoint.x, s.harpoonPoint.y, s.harpoonPoint.z, 10, 0.2, 0.2, 0.2, 0.2);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON, IronManAbilityFx.MK4_HARPOON_TICKS);
		EraOneMk34Access.soundAt(level, hand, SoundEvents.CROSSBOW_SHOOT, 1.0f, 0.7f);
		EraOneMk34Access.soundAt(level, hand, SoundEvents.TRIDENT_THROW, 0.9f, 0.8f);
		return true;
	}

	private static void tickHarpoon(ServerPlayer p, EraOneMk34State.P s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		Entity t = s.harpoonTarget >= 0 ? level.getEntity(s.harpoonTarget) : null;
		if (s.harpoonPhase != 3 && (t == null || !t.isAlive())) {
			s.harpoonPhase = 0;
			return;
		}
		Vec3 to = s.harpoonPhase == 3 ? s.harpoonPoint : EraOneMk34Access.centre((LivingEntity) t);
		Vec3 hand = EraOneMk34Access.palm(p);
		boolean done = now - s.harpoonStart > HARPOON_MAX_TICKS;
		if (s.harpoonPhase == 1) {
			// reel the mob in to just in front of you
			Vec3 front = p.position().add(EraOneMk1Moves.flatLook(p).scale(1.4)).add(0, 0.2, 0);
			Vec3 d = front.subtract(t.position());
			if (d.length() <= HARPOON_STOP_DISTANCE) {
				done = true;
			} else {
				t.setDeltaMovement(d.normalize().scale(Math.min(HARPOON_PULL_MOB_SPEED, d.length() * 0.5)).add(0, 0.08, 0));
				t.hurtMarked = true;
				t.hasImpulse = true;
				t.resetFallDistance();
				if (t instanceof Mob m) {
					m.getNavigation().stop();
				}
			}
		} else {
			Vec3 d = to.subtract(p.position().add(0, 0.9, 0));
			if (d.length() <= HARPOON_STOP_DISTANCE) {
				done = true;
				EraOneMk34Access.launch(p, p.getDeltaMovement().scale(0.2));
			} else {
				EraOneMk34Access.launch(p, d.normalize().scale(Math.min(HARPOON_PULL_SELF_SPEED, d.length() * 0.5)).add(0, 0.05, 0));
			}
			p.resetFallDistance();
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, hand, to, BEAM_HARPOON);
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_HARPOON_REEL);
		if (now % 6 == 0) {
			IronManSounds.play(p, SoundEvents.FISHING_BOBBER_RETRIEVE, 0.6f, 0.8f);
		}
		if (done) {
			s.harpoonPhase = 0;
			IronManSounds.play(p, SoundEvents.CHAIN_PLACE, 0.8f, 1.2f);
		}
	}

	/** Gametests: 0 none / 1 reeling a mob in / 2 reeled to a heavy mob / 3 reeled to a block. */
	public static int harpoonPhase(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.harpoonPhase;
	}

	// ================================================================== Shift+Z: Abyssal Crush (ULTIMATE)

	/** Underwater / in rain the crush reaches {@link #CRUSH_WET_RADIUS}. */
	public static double crushRadius(boolean soaked) {
		return soaked ? CRUSH_WET_RADIUS : CRUSH_RADIUS;
	}

	/** The crush's damage at {@code distance} from you: {@link #CRUSH_DAMAGE} out to 2, falling off to {@link #CRUSH_EDGE_DAMAGE}. */
	public static float crushDamage(double distance, double radius) {
		if (distance <= CRUSH_FULL_RADIUS) {
			return CRUSH_DAMAGE;
		}
		double k = Math.min(1.0, (distance - CRUSH_FULL_RADIUS) / Math.max(0.1, radius - CRUSH_FULL_RADIUS));
		return (float) (CRUSH_DAMAGE + (CRUSH_EDGE_DAMAGE - CRUSH_DAMAGE) * k);
	}

	private static boolean abyssalCrush(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.crushStart != 0L) {
			return false;
		}
		s.crushStart = p.level().getGameTime();
		s.crushSoaked = soaked(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CRUSH_CHARGE, 8);
		IronManSounds.play(p, SoundEvents.CONDUIT_ACTIVATE, 1.0f, 0.6f);
		EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.2f, 0.5f);
		return true;
	}

	private static void tickCrush(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.crushStart;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position().add(0, 1.0, 0);
		double r = crushRadius(s.crushSoaked);
		if (age < CRUSH_CHARGE_TICKS) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK4_CRUSH_CHARGE);
			// water gathering in toward the reactor
			double rr = r * (1.0 - age / (double) CRUSH_CHARGE_TICKS);
			if (age % 2 == 0) {
				EraOneMk34Access.ring(level, c, Math.max(0.6, rr), s.crushSoaked ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, 28);
				EraOneMk34Access.ring(level, p.position().add(0, 0.1, 0), Math.max(0.6, rr * 0.8), WATER, 20);
			}
			if (s.crushSoaked) {
				for (LivingEntity e : EraOneMk34Access.around(p, c, r)) {
					if (com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e)) {
						continue;
					}
					Vec3 d = p.position().subtract(e.position());
					if (d.length() > CRUSH_FULL_RADIUS) {
						e.setDeltaMovement(d.normalize().scale(Math.min(CRUSH_DRAG_SPEED, d.length() * 0.15)).add(0, 0.02, 0));
						e.hurtMarked = true;
						e.hasImpulse = true;
					}
				}
			}
			if (age % 5 == 0) {
				EraOneMk34Access.soundAt(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 0.9f, 0.5f + age / 40f);
			}
			return;
		}
		s.crushStart = 0L;
		for (LivingEntity e : EraOneMk34Access.around(p, c, r)) {
			double d = Math.sqrt(e.distanceToSqr(p.getX(), p.getY(), p.getZ()));
			if (d > r) {
				continue;
			}
			EraOneMk34Access.hit(p, e, crushDamage(d, r));
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRUSH_SLOW_TICKS, CRUSH_SLOW_AMPLIFIER, false, true, true));
			EraOneMk34Access.shove(e, p.position(), 0.6, 0.25);
		}
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.ring(level, p.position().add(0, 0.2, 0), r * i / 4.0, i % 2 == 0 ? WATER : ParticleTypes.SPLASH, 24 + i * 12);
		}
		level.sendParticles(s.crushSoaked ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.SPLASH, c.x, c.y, c.z, 140, r * 0.4, 1.4, r * 0.4,
				0.3);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CRUSH_SLAM, IronManAbilityFx.MK4_CRUSH_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.45f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4f, 0.6f);
	}

	/** Gametests: is the crush charging? */
	public static boolean crushCharging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.crushStart != 0L;
	}

	// ================================================================== X: Hydro Jets

	/** How far a Hydro Jets burst goes: {@link #JETS_WATER_BLOCKS} underwater, {@link #JETS_LAND_BLOCKS} on land. */
	public static double jetsBlocks(boolean wet) {
		return wet ? JETS_WATER_BLOCKS : JETS_LAND_BLOCKS;
	}

	private static boolean hydroJets(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean wet = wet(p);
		Vec3 look = p.getLookAngle().normalize();
		ServerLevel level = EraOneMk34Access.level(p);
		if (wet) {
			// a long fast dash along the aim, by its own clock, stopped at a wall
			double len = Math.min(EraOneMk34Access.wallDistance(p, p.position().add(0, 0.4, 0), look, JETS_WATER_BLOCKS),
					EraOneMk34Access.wallDistance(p, p.position().add(0, 1.4, 0), look, JETS_WATER_BLOCKS));
			s.jetsDir = look;
			s.jetsLen = Math.max(0.0, len - 0.4);
			s.jetsTick = 0;
			s.jetting = s.jetsLen > 0.1;
			EraOneMk34Access.launch(p, look.scale(JETS_WATER_SPEED));
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX(), p.getY() + 0.8, p.getZ(), 40, 0.4, 0.4, 0.4, 0.2);
		} else {
			Vec3 dir = look;
			if (grounded(p) && dir.y < 0.0) {
				dir = new Vec3(dir.x, 0.0, dir.z);
			}
			if (dir.lengthSqr() < 1.0e-4) {
				dir = new Vec3(0, 1, 0);
			}
			EraOneMk34Access.launch(p, AbilityHelpers.ballisticLaunch(dir.normalize(), JETS_LAND_BLOCKS, grounded(p)));
			Vec3 back = p.position().subtract(look.scale(0.5));
			level.sendParticles(ParticleTypes.SPLASH, back.x, back.y + 0.4, back.z, 40, 0.3, 0.2, 0.3, 0.2);
			level.sendParticles(ParticleTypes.CLOUD, back.x, back.y + 0.4, back.z, 12, 0.3, 0.1, 0.3, 0.08);
		}
		fallSafe(p, s);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HYDRO_JETS, IronManAbilityFx.MK4_JETS_TICKS);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_2, 0.9f, wet ? 0.8f : 1.2f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.8f, wet ? 0.7f : 1.1f);
		return true;
	}

	private static boolean jetsTick(ServerPlayer p, EraOneMk34State.P s) {
		s.jetsTick++;
		double b = s.jetsTick * JETS_WATER_SPEED;
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getY() + 0.8, p.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
		p.resetFallDistance();
		if (b >= s.jetsLen - 1.0e-3 || s.jetsTick > 20 || !wet(p)) {
			EraOneMk34Access.launch(p, p.getDeltaMovement().scale(0.25));
			return false;
		}
		EraOneMk34Access.launch(p, s.jetsDir.scale(JETS_WATER_SPEED));
		return true;
	}

	/** Gametests: the length of the running underwater dash (0 = none). */
	public static double jetsLength(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null || !s.jetting ? 0.0 : s.jetsLen;
	}

	// ================================================================== Shift+X: Depth Dive

	private static boolean depthDive(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.diveActive) {
			return false;
		}
		Vec3 dir = p.getLookAngle().normalize();
		s.diveActive = true;
		s.diveDir = dir;
		s.depthDiveStart = p.level().getGameTime();
		s.diveBreached = false;
		s.diveWasWet = wet(p);
		fallSafe(p, s);
		EraOneMk34Access.launch(p, dir.scale(DIVE_SPEED));
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(s.diveWasWet ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.CLOUD, p.getX(), p.getY() + 0.8, p.getZ(), 30, 0.3,
				0.3, 0.3, 0.15);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_DEPTH_DIVE, 8);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_3, 1.0f, 0.8f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 0.8f);
		return true;
	}

	private static void tickDive(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.depthDiveStart;
		p.resetFallDistance();
		boolean wetNow = wet(p);
		ServerLevel level = EraOneMk34Access.level(p);
		if (!s.diveBreached && s.diveWasWet && !wetNow && s.diveDir.y > 0.2) {
			// out of the water going up: the breach launch -- ballistic from here, the slam comes on landing
			s.diveBreached = true;
			EraOneMk34Access.launch(p, new Vec3(s.diveDir.x * DIVE_SPEED * 0.5, DIVE_BREACH_VY, s.diveDir.z * DIVE_SPEED * 0.5));
			level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 80, 0.8, 0.3, 0.8, 0.4);
			EraOneMk34Access.soundAt(level, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.9f);
			fallSafe(p, s);
		}
		boolean hitSomething = age >= 2 && (grounded(p) || p.horizontalCollision || p.verticalCollision && s.diveDir.y < 0);
		if (hitSomething && (!s.diveBreached || age > 6)) {
			diveSlam(p, s);
			return;
		}
		if (age > (s.diveBreached ? DIVE_MAX_TICKS + 40 : DIVE_MAX_TICKS)) {
			s.diveActive = false;
			return;
		}
		if (!s.diveBreached) {
			EraOneMk34Access.launch(p, s.diveDir.scale(DIVE_SPEED));
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_DEPTH_DIVE);
		level.sendParticles(wetNow ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD, p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
	}

	private static void diveSlam(ServerPlayer p, EraOneMk34State.P s) {
		s.diveActive = false;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), DIVE_RADIUS)) {
			EraOneMk34Access.hit(p, e, DIVE_DAMAGE);
			EraOneMk34Access.shove(e, c, 1.1, 0.5);
		}
		p.resetFallDistance();
		EraOneMk34Access.launch(p, new Vec3(0, Math.max(0.0, p.getDeltaMovement().y * 0.1), 0));
		boolean wetHere = wet(p);
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS * 0.5, 16);
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS, 24);
		level.sendParticles(wetHere ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.SPLASH, c.x, c.y + 0.3, c.z, 50, 1.4, 0.3, 1.4, 0.2);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_DIVE_SLAM, IronManAbilityFx.MK4_SLAM_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_SPLASH, 1.2f, 0.7f);
	}

	/** Gametests: is a Depth Dive running? */
	public static boolean diving(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.diveActive;
	}

	// ================================================================== V: Ink Screen

	/** The Ink Screen's radius: {@link #INK_RADIUS}, {@link #INK_WATER_RADIUS} underwater. */
	public static double inkRadius(boolean wet) {
		return wet ? INK_WATER_RADIUS : INK_RADIUS;
	}

	private static boolean inkScreen(ServerPlayer p) {
		boolean wet = wet(p);
		EraOneMk1Smoke.spawnInk(p, p.position(), inkRadius(wet), INK_TICKS, wet);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_INK, IronManAbilityFx.MK4_INK_TICKS);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.SQUID_SQUIRT, 1.4f, 0.6f);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.GLOW_SQUID_SQUIRT, 0.8f, 0.5f);
		return true;
	}

	// ================================================================== Shift+V: Tractor Beam (toggle, scroll distance)

	/** May the tractor beam take hold of {@code e}? Items, any living thing you may harm, and your squadmates. */
	public static boolean tractorable(ServerPlayer p, Entity e) {
		if (e == null || e == p || !e.isAlive() || e.isSpectator()) {
			return false;
		}
		if (e instanceof ItemEntity) {
			return true;
		}
		if (!(e instanceof LivingEntity) || e instanceof net.minecraft.world.entity.decoration.ArmorStand) {
			return false;
		}
		if (e instanceof Player other) {
			if (other.getAbilities().invulnerable) {
				return false;
			}
			// squadmates may be carried (a lift / a rescue) even though they can never be harmed
			if (p.getServer() != null && com.projecthero.mod.squad.SquadManager.get(p.getServer()).sameSquad(p.getUUID(), other.getUUID())) {
				return true;
			}
		}
		return HeroTargets.canHarm(p, e);
	}

	/** What the tractor beam would latch onto now: the first tractorable entity on the look within {@link #TRACTOR_RANGE}. */
	public static Entity tractorPick(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle().normalize();
		double len = EraOneMk34Access.wallDistance(p, eye, look, TRACTOR_RANGE);
		Vec3 end = eye.add(look.scale(len));
		EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, end,
				new AABB(eye, end).inflate(1.0), e -> tractorable(p, e), 0.4f);
		return eh == null ? null : eh.getEntity();
	}

	/** Shift+V: latch onto what you aim at (refused with no cooldown if nothing), or let go if already holding something. */
	private static boolean tractorKey(ServerPlayer p, IronManSuit suit) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.tractorTarget >= 0) {
			releaseTractor(p, s, true);
			return false;
		}
		if (!cooledDown(p, TRACTOR_ID) || !IronManEraOne.canPayAmount(p, suit, 0f)) {
			return false;
		}
		Entity t = tractorPick(p);
		if (t == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.tractor_nothing"), true);
			return false;
		}
		s.tractorTarget = t.getId();
		float d = (float) Math.max(TRACTOR_MIN_DISTANCE, Math.min(TRACTOR_MAX_DISTANCE, p.getEyePosition().distanceTo(t.position())));
		s.tractorDist = d;
		s.tractorWant = d;
		s.tractorLosLost = 0;
		syncTractor(p, s);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_TRACTOR, 8);
		IronManSounds.play(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
		IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.4f);
		return true;
	}

	/** The scroll wheel (C2S): the distance the tractor beam holds its target at, clamped to 2..30. */
	public static void setTractorDistance(ServerPlayer p, float distance) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		if (s == null || s.tractorTarget < 0 || Float.isNaN(distance)) {
			return;
		}
		s.tractorWant = clampTractor(distance);
		syncTractor(p, s);
	}

	public static float clampTractor(float d) {
		return Math.max(TRACTOR_MIN_DISTANCE, Math.min(TRACTOR_MAX_DISTANCE, d));
	}

	private static void releaseTractor(ServerPlayer p, EraOneMk34State.P s, boolean sound) {
		ServerLevel level = EraOneMk34Access.level(p);
		Entity t = s.tractorTarget >= 0 ? level.getEntity(s.tractorTarget) : null;
		if (t instanceof ServerPlayer held) {
			EraOneMk34State.TRACTOR_FALL_GRACE.put(held.getUUID(), level.getGameTime() + TRACTOR_FALL_GRACE_TICKS);
			held.resetFallDistance();
		}
		if (t != null) {
			t.resetFallDistance();
		}
		s.tractorTarget = -1;
		syncTractor(p, s);
		cooldown(p, TRACTOR_ID, TRACTOR_COOLDOWN_TICKS);
		if (sound) {
			IronManSounds.play(p, SoundEvents.BEACON_DEACTIVATE, 0.7f, 1.6f);
		}
	}

	/** The synced hold distance (tenths of a block) while latched; absent when off (the HUD reads it). */
	private static void syncTractor(ServerPlayer p, EraOneMk34State.P s) {
		String key = SUIT + "/" + TRACTOR_DIST_KEY;
		TonyStarkState st = TonyStark.state(p);
		Long cur = st.abilityReadyAt.get(key);
		Long want = s.tractorTarget >= 0 ? (long) Math.round(s.tractorWant * 10f) : null;
		if (java.util.Objects.equals(cur, want)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (want == null) {
			c.abilityReadyAt.remove(key);
		} else {
			c.abilityReadyAt.put(key, want);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	/** HUD (either side): the tractor beam's hold distance in blocks while latched, else -1. */
	public static float tractorSynced(TonyStarkState state) {
		if (state == null) {
			return -1f;
		}
		Long v = state.abilityReadyAt.get(SUIT + "/" + TRACTOR_DIST_KEY);
		return v == null ? -1f : v / 10f;
	}

	private static void tickTractor(ServerPlayer p, EraOneMk34State.P s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		Entity t = level.getEntity(s.tractorTarget);
		IronManSuit suit = mk4();
		if (t == null || !t.isAlive() || t.isRemoved() || t.level() != level || t.distanceTo(p) > TRACTOR_RANGE + 2.0
				|| t instanceof Player pl && (pl.isSpectator() || pl.getAbilities().invulnerable)) {
			releaseTractor(p, s, true);
			return;
		}
		if (!IronManEraOne.drainTick(p, suit, TRACTOR_ID)) {
			releaseTractor(p, s, true);
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 tc = t.position().add(0, t.getBbHeight() * 0.5, 0);
		BlockHitResult sight = level.clip(new ClipContext(eye, tc, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		s.tractorLosLost = sight.getType() == HitResult.Type.MISS ? 0 : s.tractorLosLost + 1;
		if (s.tractorLosLost > TRACTOR_LOS_GRACE_TICKS) {
			releaseTractor(p, s, true);
			return;
		}
		Vec3 look = p.getLookAngle().normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, eye, look, s.tractorDist, TRACTOR_CLASH_POWER, TRACTOR_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_TRACTOR);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: the clash draws the beam, nothing is moved
		}
		s.tractorDist += (s.tractorWant - s.tractorDist) * TRACTOR_SMOOTH;
		Vec3 hold = eye.add(look.scale(s.tractorDist)).subtract(0, t.getBbHeight() * 0.5, 0);
		Vec3 gap = hold.subtract(t.position());
		double factor = t instanceof LivingEntity le && com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(le) ? TRACTOR_BOSS_FACTOR : 1.0;
		Vec3 v = gap.scale(TRACTOR_SPRING);
		if (v.length() > TRACTOR_MAX_SPEED) {
			v = v.normalize().scale(TRACTOR_MAX_SPEED);
		}
		t.setDeltaMovement(v.scale(factor));
		t.hurtMarked = true;
		t.hasImpulse = true;
		t.resetFallDistance();
		if (t instanceof Mob m) {
			m.getNavigation().stop();
		}
		if (t instanceof ServerPlayer held) {
			EraOneMk34State.TRACTOR_FALL_GRACE.put(held.getUUID(), now + TRACTOR_FALL_GRACE_TICKS);
		}
		Vec3 hand = EraOneMk34Access.palm(p);
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, hand, tc, BEAM_TRACTOR);
		}
		if (now % 4 == 0) {
			level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.END_ROD, tc.x, tc.y, tc.z, 3, 0.3, 0.3, 0.3, 0.01);
		}
		if (now % 10 == 0) {
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.5f, 1.9f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.tractor_distance", Math.round(s.tractorWant))
					.withStyle(ChatFormatting.AQUA), true);
		}
	}

	/** Gametests: the entity the tractor beam holds, or null. */
	public static Entity tractorHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null || s.tractorTarget < 0 ? null : p.level().getEntity(s.tractorTarget);
	}

	/** Gametests: the hold distance the scroll wheel asked for. */
	public static float tractorWanted(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0f : s.tractorWant;
	}

	/** Is this player held by (or just dropped from) a tractor beam -- no fall damage, no fly kick? */
	public static boolean tractorGrace(ServerPlayer p) {
		Long until = EraOneMk34State.TRACTOR_FALL_GRACE.get(p.getUUID());
		return until != null && until > p.level().getGameTime();
	}

	// ================================================================== C: Sonar Ping (tap) / Reactor Overload (hold 1 s)

	private static boolean sonarOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.m4cDownAt = now;
			s.m4cHeld = true;
			s.m4cDone = false;
			return false;
		}
		if (!s.m4cHeld) {
			return false;
		}
		s.m4cHeld = false;
		if (s.m4cDone) {
			return false;
		}
		if (now - s.m4cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else {
			trySonar(p);
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (s.m4cDone) {
			return;
		}
		long held = now - s.m4cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK4_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 5), 0.15, 0.15, 0.15, 0.05);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 0.8f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.m4cDone = true;
			tryOverload(p, mk4());
		}
	}

	private static boolean trySonar(ServerPlayer p) {
		IronManSuit suit = mk4();
		if (!cooledDown(p, SONAR_ID) || !IronManEraOne.canPayAmount(p, suit, SONAR_ENERGY)) {
			return false;
		}
		sonarPing(p);
		cooldown(p, SONAR_ID, SONAR_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, SONAR_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(SONAR_ID));
		cooldown(p, OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.m4cDownAt = p.level().getGameTime() - holdTicks;
		s.m4cHeld = false;
		s.m4cDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk4()) : trySonar(p);
	}

	/** Gametests: is C held down right now? */
	public static boolean cHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.m4cHeld;
	}

	/**
	 * Every mob within {@link #SONAR_RADIUS} outlined through walls and water for 6 s (the wearer's own screen only), and the ores
	 * within {@link #SONAR_ORE_RADIUS} flagged with private particles, like a fish-finder.
	 */
	private static void sonarPing(ServerPlayer p) {
		List<LivingEntity> found = new ArrayList<>();
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SONAR_RADIUS),
				e -> e != p && e.isAlive() && e.distanceToSqr(p) <= SONAR_RADIUS * SONAR_RADIUS && !(e instanceof Player))) {
			found.add(e);
		}
		EraOneMk34Access.privateMark(p, found, SONAR_MARK_TICKS);
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.lastPing = found.size();
		List<BlockPos> ores = oresNear(p);
		s.lastOres = ores.size();
		ServerLevel level = EraOneMk34Access.level(p);
		for (int pass = 0; pass < 4; pass++) {
			EraOneMk34Access.later(p, pass * 15, w -> {
				ServerLevel lv = EraOneMk34Access.level(w);
				for (BlockPos o : ores) {
					lv.sendParticles(w, ORE, true, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0.0);
					lv.sendParticles(w, ParticleTypes.GLOW, true, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.0);
				}
			});
		}
		boolean wet = wet(p);
		Vec3 c = p.position().add(0, 1.0, 0);
		for (int i = 1; i <= 6; i++) {
			final double r = SONAR_RADIUS * i / 6.0;
			EraOneMk34Access.later(p, i * 2, w -> EraOneMk34Access.ring(EraOneMk34Access.level(w), c, r,
					wet ? ParticleTypes.BUBBLE : ParticleTypes.SCULK_CHARGE_POP, 24 + (int) r));
		}
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, IronManAbilityFx.MK4_SONAR_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SCAN, 0.9f, 0.8f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BELL_RESONATE, 0.6f, 1.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.CONDUIT_ATTACK_TARGET, 0.7f, 1.4f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.sonar", found.size(), ores.size())
				.withStyle(ChatFormatting.AQUA), true);
	}

	/** The ore blocks within {@link #SONAR_ORE_RADIUS} (nearest first, at most {@link #SONAR_ORE_MAX}). */
	static List<BlockPos> oresNear(ServerPlayer p) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos c = p.blockPosition();
		int r = SONAR_ORE_RADIUS;
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (b.distSqr(c) <= r * r && p.level().getBlockState(b).is(ConventionalBlockTags.ORES)) {
				out.add(b.immutable());
			}
		}
		out.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(c)));
		return out.size() > SONAR_ORE_MAX ? new ArrayList<>(out.subList(0, SONAR_ORE_MAX)) : out;
	}

	/** Gametests: how many mobs the last Sonar Ping outlined. */
	public static int lastPing(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.lastPing;
	}

	/** Gametests: how many ores the last Sonar Ping found. */
	public static int lastOres(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.lastOres;
	}

	// ================================================================== tick

	/** Per server tick for a player with state ({@code active} = the Mk IV is worn and working). */
	static void tick(ServerPlayer p, EraOneMk34State.P s, boolean active) {
		long now = p.level().getGameTime();
		if (!active) {
			s.cannonStart = 0L;
			s.harpoonPhase = 0;
			s.crushStart = 0L;
			s.jetting = false;
			s.diveActive = false;
			s.m4cHeld = false;
			if (s.tractorTarget >= 0) {
				releaseTractor(p, s, false);
			}
			return;
		}
		if (s.cannonStart != 0L) {
			tickCannon(p, s, now);
		}
		if (s.harpoonPhase != 0) {
			tickHarpoon(p, s, now);
		}
		if (s.crushStart != 0L) {
			tickCrush(p, s, now);
		}
		if (s.jetting) {
			s.jetting = jetsTick(p, s);
		}
		if (s.diveActive) {
			tickDive(p, s, now);
		}
		if (s.tractorTarget >= 0) {
			tickTractor(p, s, now);
		}
		if (s.m4cHeld) {
			cHoldTick(p, s, now);
		}
		if (s.fallSafeUntil > now) {
			p.resetFallDistance();
			if (now - s.fallSafeStart > 6 && !s.diveActive && !s.jetting && s.harpoonPhase == 0 && (p.onGround() || p.isInWater())) {
				s.fallSafeUntil = 0L;
			}
		}
	}
}
