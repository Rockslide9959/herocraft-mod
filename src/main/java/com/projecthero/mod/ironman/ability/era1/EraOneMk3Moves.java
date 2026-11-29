package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I: the Mk III CLASSIC moveset ({@code mark_iii}, ids {@code e1mk3_*}) -- the comics' Model 02 era:
 * red and gold, light, true flight, repulsors, magnetic tricks, the briefcase fold and recharging from electricity.
 * <pre>
 *   R        Repulsor Ray       12, a quick palm blast
 *   Shift+R  Repulsor Barrage   hold: 5 shots x 5 over 1 s, alternating palms (stops on release)
 *   G        Servo Punch        14; in the air a flying punch that carries you into the target
 *   Shift+G  Dive Strike        from the air: rocket down where you aim, 16 within 4 (ground: a hop, then 16 within 3)
 *   Z        Oil Slick          a 4x4 oil patch ahead for 6 s: Slowness III + sliding; a repulsor or any fire lights it: 8/s
 *   Shift+Z  Radar Pulse        mobs within 32 outlined for you 6 s; the closest hostile takes +25% from you for 6 s
 *   X        Jet Boost          a fast ~8-block burst along the aim (flying: a short x1.8 speed boost)
 *   Shift+X  Hover Lock         toggle (air only): frozen in place, repulsors +20%, 1 energy/s; a big hit ends it
 *   V        Magnetic Grapple   a magnetic line: a block within 24 pulls you to it; a small mob is yanked to you
 *   Shift+V  Power Tap          channel 3 s: +40% reactor next to redstone (within 2), +10% elsewhere; moving cancels
 *   C        Turbo Ram          tap: 15 to everything along a shoulder-first jet charge (10 blocks in the air, 6 on the ground)
 *   hold C   Reactor Overload   held 1 s: the next hit x2 (the Mk I's shared overload)
 *   Shift+C  Attache Fold       the suit folds into a Stark attache case item ({@link EraOneAttache})
 * </pre>
 * Every number the user sets is a named constant here (the kit table in {@link IronManComicKit} reads them). What the moves
 * leave running is {@link EraOneMk34State.P}. Passive: rain tops the reactor up (+1% every 2 s) and a lightning strike within
 * 8 blocks gives +15%.
 */
public final class EraOneMk3Moves {
	public static final String SUIT = "mark_iii";

	// ------------------------------------------------------------------ R: Repulsor Ray / Repulsor Barrage
	public static final float REPULSOR_DAMAGE = 12f;
	public static final int REPULSOR_COOLDOWN_TICKS = 20;
	public static final float REPULSOR_ENERGY = 8f;
	public static final double REPULSOR_RANGE = 40.0;
	/** Barrage: 5 shots of 5, one every 4 ticks (all five inside 1 s), alternating palms; 4 energy a shot; cd 6 s. */
	public static final float BARRAGE_SHOT_DAMAGE = 5f;
	public static final int BARRAGE_SHOTS = 5;
	public static final int BARRAGE_INTERVAL_TICKS = 4;
	public static final int BARRAGE_COOLDOWN_TICKS = 6 * 20;
	public static final float BARRAGE_SHOT_ENERGY = 4f;

	// ------------------------------------------------------------------ G: Servo Punch / Dive Strike
	public static final float SERVO_PUNCH_DAMAGE = 14f;
	public static final int SERVO_PUNCH_COOLDOWN_TICKS = 2 * 20;
	public static final float SERVO_PUNCH_ENERGY = 10f;
	public static final double SERVO_REACH = 4.0;
	public static final double SERVO_KNOCK = 1.4;
	/** In the air: a target within 7 blocks of the look is flown at (carried at 1.1 blocks a tick); none = a 3-block lunge. */
	public static final double SERVO_AIR_REACH = 7.0;
	public static final double SERVO_AIR_CARRY_SPEED = 1.1;
	public static final double SERVO_AIR_LUNGE_SPEED = 0.9;
	public static final float DIVE_DAMAGE = 16f;
	public static final double DIVE_RADIUS = 4.0;
	public static final double DIVE_GROUND_RADIUS = 3.0;
	public static final int DIVE_COOLDOWN_TICKS = 8 * 20;
	public static final float DIVE_ENERGY = 20f;
	/** From the air: rocket down at 2.2 blocks a tick toward the ground where you aim (within 32), at most 2 s. */
	public static final double DIVE_SPEED = 2.2;
	public static final double DIVE_AIM_RANGE = 32.0;
	public static final int DIVE_MAX_TICKS = 40;
	/** On the ground: a short hop (1.5 blocks), the slam when you land (at the earliest 6 ticks in). */
	public static final double DIVE_HOP_VY = 0.6;
	public static final int DIVE_HOP_MIN_TICKS = 6;
	public static final double DIVE_KNOCK = 1.1;

	// ------------------------------------------------------------------ Z: Oil Slick / Radar Pulse
	public static final int OIL_TICKS = 6 * 20;
	/** The patch is 4 x 4 (2 each way from its centre), set 3 blocks ahead on the ground (looked for up to 8 down). */
	public static final double OIL_HALF_SIZE = 2.0;
	public static final double OIL_AHEAD = 3.0;
	public static final double OIL_MAX_DROP = 8.0;
	/** What counts as standing in it / a shot crossing it: up to 1.6 above the ground. */
	public static final double OIL_HEIGHT = 1.6;
	public static final int OIL_COOLDOWN_TICKS = 12 * 20;
	public static final float OIL_ENERGY = 15f;
	/** Slowness III (amplifier 2) while on it, refreshed every tick; mobs slip (their motion carries on, a little sideways). */
	public static final int OIL_SLOW_AMPLIFIER = 2;
	public static final int OIL_SLOW_TICKS = 20;
	public static final double OIL_SLIDE = 0.18;
	public static final double OIL_SLIDE_MAX_SPEED = 0.3;
	/** Lit: 8 a second to everything standing in it (+ 2 s of burning) for the rest of its 6 s. */
	public static final float OIL_BURN_DAMAGE = 8f;
	public static final int OIL_BURN_EVERY = 20;
	public static final int OIL_FIRE_TICKS = 40;
	public static final double RADAR_RADIUS = 32.0;
	public static final int RADAR_GLOW_TICKS = 6 * 20;
	public static final int RADAR_MARK_TICKS = 6 * 20;
	public static final float RADAR_MARK_BONUS = 1.25f;
	public static final int RADAR_COOLDOWN_TICKS = 15 * 20;
	public static final float RADAR_ENERGY = 15f;

	// ------------------------------------------------------------------ X: Jet Boost / Hover Lock
	public static final double JET_BOOST_BLOCKS = 8.0;
	public static final int JET_BOOST_COOLDOWN_TICKS = 3 * 20;
	public static final float JET_BOOST_ENERGY = 8f;
	/** Flying: 1.5 s at x1.8 flight speed (plus a kick along the aim). */
	public static final int JET_BOOST_FLY_TICKS = 30;
	public static final double JET_BOOST_FLY_MULTIPLIER = 1.8;
	public static final double JET_BOOST_FLY_KICK = 1.2;
	/** The flying boost's timer rides in the synced cooldown map under this key, so the client's flight can read it. */
	public static final String FLIGHT_BOOST_KEY = "e1mk3_flight_boost_on";
	/** No fall damage this long after a boost / dive / grapple / ram (it ends on landing). */
	public static final int FALL_SAFE_TICKS = 100;
	public static final float HOVER_ENERGY_PER_SECOND = 1f;
	public static final float HOVER_REPULSOR_BONUS = 1.2f;
	/** A hit of at least this much (before armour) knocks you out of the Hover Lock. */
	public static final float HOVER_BREAK_DAMAGE = 8f;
	public static final int HOVER_TOGGLE_COOLDOWN_TICKS = 20;
	/** Pulled back to the locked spot when it is this far off. */
	public static final double HOVER_DRIFT = 0.4;
	/** The synced "Hover Lock on" flag (refreshed every 10 ticks to 30 ticks ahead, so a stale one dies on its own). */
	public static final String HOVER_FLAG_KEY = "e1mk3_hover_lock_on";
	public static final int HOVER_FLAG_TICKS = 30;
	/** The synced "radar mark up" flag (the HUD's lit Z box). */
	public static final String RADAR_FLAG_KEY = "e1mk3_radar_mark_on";

	// ------------------------------------------------------------------ V: Magnetic Grapple / Power Tap
	public static final double GRAPPLE_RANGE = 24.0;
	public static final int GRAPPLE_COOLDOWN_TICKS = 6 * 20;
	public static final float GRAPPLE_ENERGY = 8f;
	public static final double GRAPPLE_PULL_SPEED = 1.3;
	public static final double GRAPPLE_YANK_SPEED = 1.1;
	public static final int GRAPPLE_MAX_TICKS = 30;
	/** The pull ends this close (you stop next to the block, the mob in front of you). */
	public static final double GRAPPLE_STOP = 1.6;
	/** Mobs wider / taller than this, and bosses, are too heavy to yank. */
	public static final double GRAPPLE_MAX_WIDTH = 1.2;
	public static final double GRAPPLE_MAX_HEIGHT = 2.4;
	public static final int POWER_TAP_TICKS = 3 * 20;
	public static final float POWER_TAP_REDSTONE_SHARE = 0.40f;
	public static final float POWER_TAP_BASE_SHARE = 0.10f;
	public static final int POWER_TAP_RADIUS = 2;
	public static final int POWER_TAP_COOLDOWN_TICKS = 20 * 20;
	public static final float POWER_TAP_ENERGY = 0f;
	/** Moving this far from where the channel started cancels it. */
	public static final double POWER_TAP_MOVE = 0.35;

	// ------------------------------------------------------------------ C: Turbo Ram (tap) / Reactor Overload (hold)
	public static final float TURBO_RAM_DAMAGE = 15f;
	public static final int TURBO_RAM_COOLDOWN_TICKS = 7 * 20;
	public static final float TURBO_RAM_ENERGY = 15f;
	public static final double TURBO_RAM_AIR_BLOCKS = 10.0;
	public static final double TURBO_RAM_GROUND_BLOCKS = 6.0;
	public static final double TURBO_RAM_SPEED = 1.25;
	public static final double TURBO_RAM_WIDTH = 1.3;
	public static final double TURBO_RAM_KNOCK = 1.3;
	public static final double TURBO_RAM_LIFT = 0.35;
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;
	public static final String RAM_ID = "e1mk3_turbo_ram";
	public static final String OVERLOAD_ID = "e1mk3_reactor_overload";
	public static final String POWER_TAP_ID = "e1mk3_power_tap";

	// ------------------------------------------------------------------ passive: weather
	public static final int RAIN_EVERY_TICKS = 40;
	public static final float RAIN_SHARE = 0.01f;
	public static final float LIGHTNING_SHARE = 0.15f;
	public static final double LIGHTNING_RADIUS = 8.0;

	private static final DustParticleOptions OIL = new DustParticleOptions(new org.joml.Vector3f(0.07f, 0.06f, 0.05f), 1.6f);
	private static final DustParticleOptions OIL_SHEEN = new DustParticleOptions(new org.joml.Vector3f(0.25f, 0.2f, 0.35f), 0.9f);
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(0.85f, 0.1f, 0.08f), 1.1f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.1f);
	/** Set while a Repulsor Ray / Barrage shot deals its damage (Hover Lock's +20%). */
	private static final ThreadLocal<Boolean> REPULSOR_SHOT = ThreadLocal.withInitial(() -> false);
	private static boolean hooked;

	private EraOneMk3Moves() {
	}

	static void init() {
		EraOneMk34State.initialize();
		hooks();
		tap("e1mk3_repulsor", (p, suit, m) -> repulsorRay(p, m.damage()));
		IronManEraOne.register("e1mk3_repulsor_barrage", (p, suit, m, pressed) -> barrage(p, suit, pressed));
		tap("e1mk3_servo_punch", (p, suit, m) -> servoPunch(p, m.damage()));
		tap("e1mk3_dive_strike", (p, suit, m) -> diveStrike(p));
		tap("e1mk3_oil_slick", (p, suit, m) -> oilSlick(p));
		tap("e1mk3_radar_pulse", (p, suit, m) -> radarPulse(p));
		tap("e1mk3_jet_boost", (p, suit, m) -> jetBoost(p));
		tap("e1mk3_hover_lock", (p, suit, m) -> toggleHover(p));
		tap("e1mk3_magnetic_grapple", (p, suit, m) -> grapple(p));
		tap(POWER_TAP_ID, (p, suit, m) -> powerTap(p));
		IronManEraOne.register(RAM_ID, EraOneMk3Moves::ramOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** No fall damage while a Mk III move keeps you fall-safe; a big hit knocks you out of the Hover Lock. */
	private static void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && fallSafe(p)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p && base >= HOVER_BREAK_DAMAGE && hoverLocked(p)) {
				EraOneMk34State.P s = EraOneMk34State.peek(p);
				if (s != null) {
					endHover(p, s, "message.projecthero.ironman.e1mk3.hover_broken");
				}
			}
		});
	}

	@FunctionalInterface
	interface TapMove {
		boolean fire(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m);
	}

	/** A TAP move: only the press does anything (the Mk IV registers its moves through this too). */
	static void tap(String id, TapMove move) {
		IronManEraOne.register(id, (p, suit, m, pressed) -> pressed && move.fire(p, suit, m));
	}

	private static IronManSuit mk3() {
		return IronManSuits.byId(SUIT);
	}

	private static void fallSafe(ServerPlayer p, EraOneMk34State.P s) {
		long now = p.level().getGameTime();
		s.fallSafeStart = now;
		s.fallSafeUntil = now + FALL_SAFE_TICKS;
		p.resetFallDistance();
	}

	/** Is this player kept safe from fall damage by a Mk III move right now? */
	public static boolean fallSafe(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.fallSafeUntil > p.level().getGameTime();
	}

	// ================================================================== R

	/** One repulsor bolt from {@code from} along the aim: {@code damage} to the first thing hit; lights any oil it crosses. */
	private static void bolt(ServerPlayer p, Vec3 from, float damage, double width) {
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), REPULSOR_RANGE);
		double len = EraOneMk34Access.wallDistance(p, from, dir, REPULSOR_RANGE);
		REPULSOR_SHOT.set(true);
		List<LivingEntity> hits;
		try {
			hits = EraOneMk34Access.beam(p, from, dir, REPULSOR_RANGE, width, false, EraOneMk34Access.BEAM_REPULSOR, damage, 0.9);
		} finally {
			REPULSOR_SHOT.set(false);
		}
		Vec3 end = hits.isEmpty() ? from.add(dir.scale(len)) : EraOneMk34Access.centre(hits.get(0));
		igniteAlong(p, from, end);
	}

	private static boolean repulsorRay(ServerPlayer p, float damage) {
		boolean left = com.projecthero.mod.ironman.ability.RepulsorArm.pick(p); // v0.17.7 (user): either palm, 50/50 per shot
		Vec3 from = com.projecthero.mod.ironman.ability.RepulsorArm.palm(p, left);
		bolt(p, from, damage, 0.6);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 5, 0.05, 0.05, 0.05, 0.05);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, com.projecthero.mod.ironman.ability.RepulsorArm.mk3Pose(left), IronManAbilityFx.MK3_SHOT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.05f + p.getRandom().nextFloat() * 0.1f);
		return true;
	}

	/**
	 * HOLD: the press fires the first shot (the router pays its {@link #BARRAGE_SHOT_ENERGY} and starts the 6 s cooldown); while
	 * held a shot every {@link #BARRAGE_INTERVAL_TICKS} from the other palm, each paying its own energy, up to
	 * {@link #BARRAGE_SHOTS}; the release stops it.
	 */
	private static boolean barrage(ServerPlayer p, IronManSuit suit, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (!pressed) {
			s.barrageHeld = false;
			return false;
		}
		if (s.barrageHeld) {
			return false;
		}
		s.barrageHeld = true;
		s.barrageStart = p.level().getGameTime();
		s.barrageShots = 0;
		barrageShot(p, s);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.6f);
		return true;
	}

	private static void barrageShot(ServerPlayer p, EraOneMk34State.P s) {
		boolean right = s.barrageShots % 2 == 0;
		Vec3 from = right ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p);
		bolt(p, from, BARRAGE_SHOT_DAMAGE, 0.5);
		s.barrageShots++;
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 3, 0.04, 0.04, 0.04, 0.05);
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_BARRAGE, 8);
		IronManSounds.play(p, IronManSounds.REPULSOR_ZAP, 0.8f, right ? 1.25f : 1.4f);
	}

	private static void tickBarrage(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (!s.barrageHeld) {
			return;
		}
		if (s.barrageShots >= BARRAGE_SHOTS) {
			s.barrageHeld = false;
			return;
		}
		long age = now - s.barrageStart;
		if (age > 0 && age % BARRAGE_INTERVAL_TICKS == 0) {
			IronManSuit suit = mk3();
			if (!IronManEraOne.canPayAmount(p, suit, BARRAGE_SHOT_ENERGY)) {
				s.barrageHeld = false;
				return;
			}
			IronManEraOne.payAmount(p, suit, BARRAGE_SHOT_ENERGY);
			barrageShot(p, s);
		}
	}

	/** Gametests: is the Barrage still firing? */
	public static boolean barraging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.barrageHeld;
	}

	// ================================================================== G

	private static LivingEntity frontTarget(ServerPlayer p, double reach, double halfDeg) {
		LivingEntity t = EraOneMk34Access.target(p, reach);
		if (t == null) {
			List<LivingEntity> close = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), reach, halfDeg);
			t = close.isEmpty() ? null : close.get(0);
		}
		return t;
	}

	/** On the ground a servo-boosted straight right; in the air the whole suit flies the fist into the target. */
	private static boolean servoPunch(ServerPlayer p, float damage) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean air = !p.onGround();
		LivingEntity t = air ? frontTarget(p, SERVO_AIR_REACH, 25.0) : frontTarget(p, SERVO_REACH, 40.0);
		ServerLevel level = EraOneMk34Access.level(p);
		if (air) {
			Vec3 dir = t != null ? EraOneMk34Access.centre(t).subtract(p.getEyePosition()).normalize() : p.getLookAngle();
			EraOneMk34Access.launch(p, dir.scale(t != null ? SERVO_AIR_CARRY_SPEED : SERVO_AIR_LUNGE_SPEED));
			fallSafe(p, s);
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.2, p.getZ(), 12, 0.2, 0.1, 0.2, 0.04);
			EraOneMk34Access.pose(p, IronManAbilityFx.MK3_FLYING_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS + 4);
			IronManSounds.play(p, IronManSounds.THRUSTER, 0.9f, 1.4f);
		} else {
			EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		}
		IronManSounds.move(p, IronManSounds.SERVO, 0.9f, 1.3f);
		IronManSounds.move(p, IronManSounds.PUNCH, 1.0f, 1.0f);
		if (t != null) {
			EraOneMk34Access.hit(p, t, damage);
			Vec3 away = EraOneMk34Access.centre(t).subtract(p.getEyePosition()).normalize();
			double resist = 1.0 - Math.min(0.9, t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			t.setDeltaMovement(away.scale(SERVO_KNOCK * resist).add(0, 0.3 * resist, 0));
			t.hurtMarked = true;
			Vec3 c = EraOneMk34Access.centre(t);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(GOLD, c.x, c.y, c.z, 6, 0.25, 0.25, 0.25, 0.0);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, 0.9f);
		} else {
			IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 0.9f);
		}
		return true;
	}

	/**
	 * From the air: rocket straight down to the ground where you aim (within {@link #DIVE_AIM_RANGE}; aiming up = straight
	 * down) and slam: {@link #DIVE_DAMAGE} within {@link #DIVE_RADIUS}. On the ground: a short hop, then the slam when you
	 * land, within {@link #DIVE_GROUND_RADIUS}. No fall damage either way.
	 */
	private static boolean diveStrike(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.diving) {
			return false;
		}
		boolean air = !p.onGround();
		s.diving = true;
		s.diveFromAir = air;
		s.diveStart = p.level().getGameTime();
		fallSafe(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		if (air) {
			Vec3 aim = EraOneMk34Access.aimPoint(p, DIVE_AIM_RANGE);
			Vec3 target = aim.y < p.getY() - 0.5 ? EraOneMk34Access.groundAt(p, aim) : EraOneMk34Access.groundAt(p, p.position());
			s.diveTarget = target;
			if (IronManFlight.isFlying(p)) {
				IronManFlight.setFlying(p, false);
			}
			EraOneMk34Access.launch(p, diveDir(p, target).scale(DIVE_SPEED));
			EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.1f, 0.8f);
		} else {
			s.diveTarget = p.position();
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.3, DIVE_HOP_VY, v.z * 0.3));
			EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 0.9f, 1.2f);
		}
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 16, 0.2, 0.05, 0.2, 0.05);
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_DIVE, 8);
		return true;
	}

	private static void tickDive(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.diveStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_DIVE);
		p.resetFallDistance();
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.diveFromAir) {
			boolean landed = age >= 1 && (p.onGround() || p.isInWater() || s.diveTarget != null && p.position().distanceTo(s.diveTarget) < 1.2);
			if (landed || age >= DIVE_MAX_TICKS) {
				slam(p, s, DIVE_RADIUS);
				return;
			}
			if (s.diveTarget != null) {
				EraOneMk34Access.launch(p, diveDir(p, s.diveTarget).scale(DIVE_SPEED));
			}
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.6, p.getZ(), 4, 0.15, 0.1, 0.15, 0.02);
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1.8, p.getZ(), 2, 0.2, 0.1, 0.2, 0.02);
		} else if (age >= DIVE_HOP_MIN_TICKS && (p.onGround() || p.isInWater()) || age >= DIVE_MAX_TICKS) {
			slam(p, s, DIVE_GROUND_RADIUS);
		}
	}

	/** Toward the dive's ground point -- straight down when it is (almost) right underneath. */
	private static Vec3 diveDir(ServerPlayer p, Vec3 target) {
		Vec3 d = target.subtract(p.position());
		return d.lengthSqr() < 0.25 ? new Vec3(0, -1, 0) : d.normalize();
	}

	private static void slam(ServerPlayer p, EraOneMk34State.P s, double radius) {
		s.diving = false;
		fallSafe(p, s);
		Vec3 at = p.position();
		Vec3 v = p.getDeltaMovement();
		EraOneMk34Access.launch(p, new Vec3(v.x * 0.1, 0.0, v.z * 0.1));
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.5, 0), radius)) {
			EraOneMk34Access.hit(p, e, DIVE_DAMAGE);
			EraOneMk34Access.shove(e, at, DIVE_KNOCK, 0.45);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.groundRing(level, at, radius * 0.5, 14);
		EraOneMk34Access.groundRing(level, at, radius, 24);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.5, 0.1, 0.5, 0);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.1, at.z, 24, radius * 0.4, 0.05, radius * 0.4, 0.04);
		level.sendParticles(GOLD, at.x, at.y + 0.3, at.z, 16, radius * 0.4, 0.1, radius * 0.4, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_DIVE_SLAM, IronManAbilityFx.MK3_SLAM_TICKS);
		EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_LAND, 1.0f, 0.7f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 0.8f, 0.9f);
	}

	/** Gametests: is a Dive Strike running? */
	public static boolean diving(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.diving;
	}

	// ================================================================== Z: oil slick

	/** The ground straight below {@code at}, looked for up to {@link #OIL_MAX_DROP} down; null if there is none. */
	private static Vec3 groundBelow(ServerPlayer p, Vec3 at) {
		BlockHitResult hit = p.level().clip(new ClipContext(at.add(0, 0.5, 0), at.subtract(0, OIL_MAX_DROP, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	/** Boot nozzles spray a 4 x 4 oil patch on the ground 3 blocks ahead (particles only -- never blocks), for 6 s. */
	private static boolean oilSlick(ServerPlayer p) {
		Vec3 ahead = p.position().add(EraOneMk1Moves.flatLook(p).scale(OIL_AHEAD));
		Vec3 ground = groundBelow(p, ahead);
		if (ground == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.no_ground"), true);
			return false;
		}
		long now = p.level().getGameTime();
		EraOneMk34State.SLICKS.removeIf(sl -> sl.owner.equals(p.getUUID()));
		EraOneMk34State.SLICKS.add(new EraOneMk34State.Slick(p.getUUID(), p.level().dimension(), ground, now + OIL_TICKS));
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 boots = p.position().add(0, 0.15, 0);
		EraOneMk34Access.line(level, boots, ground.add(0, 0.1, 0), OIL, 4.0);
		level.sendParticles(OIL, ground.x, ground.y + 0.08, ground.z, 40, OIL_HALF_SIZE * 0.5, 0.02, OIL_HALF_SIZE * 0.5, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_OIL_SLICK, IronManAbilityFx.MK3_OIL_TICKS);
		EraOneMk34Access.soundAt(level, ground, SoundEvents.HONEY_BLOCK_SLIDE, 1.2f, 0.6f);
		EraOneMk34Access.soundAt(level, boots, SoundEvents.BUCKET_EMPTY, 0.9f, 0.7f);
		IronManSounds.play(p, IronManSounds.RELEASE, 0.6f, 1.4f);
		return true;
	}

	private static boolean inSlick(EraOneMk34State.Slick sl, Vec3 pos) {
		return Math.abs(pos.x - sl.centre.x) <= OIL_HALF_SIZE && Math.abs(pos.z - sl.centre.z) <= OIL_HALF_SIZE
				&& pos.y >= sl.centre.y - 0.5 && pos.y <= sl.centre.y + OIL_HEIGHT;
	}

	private static AABB box(EraOneMk34State.Slick sl) {
		return new AABB(sl.centre.x - OIL_HALF_SIZE, sl.centre.y - 0.5, sl.centre.z - OIL_HALF_SIZE, sl.centre.x + OIL_HALF_SIZE,
				sl.centre.y + OIL_HEIGHT, sl.centre.z + OIL_HALF_SIZE);
	}

	private static void ignite(ServerLevel level, EraOneMk34State.Slick sl, long now) {
		if (sl.burningUntil > 0L) {
			return;
		}
		sl.burningUntil = sl.until;
		sl.nextBurn = now;
		level.sendParticles(ParticleTypes.FLAME, sl.centre.x, sl.centre.y + 0.2, sl.centre.z, 50, OIL_HALF_SIZE * 0.5, 0.1, OIL_HALF_SIZE * 0.5,
				0.03);
		EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
		EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.BLAZE_SHOOT, 0.8f, 0.6f);
	}

	/** A repulsor shot from {@code a} to {@code b}: any oil patch it crosses goes up in flames. */
	private static void igniteAlong(ServerPlayer p, Vec3 a, Vec3 b) {
		if (EraOneMk34State.SLICKS.isEmpty()) {
			return;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		long now = level.getGameTime();
		double len = a.distanceTo(b);
		Vec3 dir = len < 1.0e-4 ? Vec3.ZERO : b.subtract(a).scale(1.0 / len);
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.burningUntil > 0L || !sl.dim.equals(level.dimension())) {
				continue;
			}
			for (double d = 0; d <= len + 0.01; d += 0.4) {
				if (inSlick(sl, a.add(dir.scale(d)))) {
					ignite(level, sl, now);
					break;
				}
			}
		}
	}

	/** Is something burning in or on this patch (a fire / lava block, a burning mob, a flaming projectile)? */
	private static boolean fireTouches(ServerLevel level, EraOneMk34State.Slick sl) {
		AABB box = box(sl);
		for (Entity e : level.getEntities((Entity) null, box, e -> e.isOnFire() && (e instanceof LivingEntity || e instanceof Projectile))) {
			return true;
		}
		int y = (int) Math.floor(sl.centre.y + 0.01);
		for (int dx = (int) -OIL_HALF_SIZE; dx <= OIL_HALF_SIZE; dx++) {
			for (int dz = (int) -OIL_HALF_SIZE; dz <= OIL_HALF_SIZE; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockState st = level.getBlockState(BlockPos.containing(sl.centre.x + dx, y + dy, sl.centre.z + dz));
					if (st.is(BlockTags.FIRE) || st.is(Blocks.LAVA) || st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Every tick: what stands on the oil slips and slows; lit oil burns them 8 a second. */
	static void tickSlicks(MinecraftServer server) {
		for (Iterator<EraOneMk34State.Slick> it = EraOneMk34State.SLICKS.iterator(); it.hasNext();) {
			EraOneMk34State.Slick sl = it.next();
			ServerPlayer owner = server.getPlayerList().getPlayer(sl.owner);
			ServerLevel level = server.getLevel(sl.dim);
			long now = level == null ? Long.MAX_VALUE : level.getGameTime();
			if (owner == null || level == null || now >= sl.until) {
				if (level != null) {
					level.sendParticles(ParticleTypes.SMOKE, sl.centre.x, sl.centre.y + 0.1, sl.centre.z, 12, OIL_HALF_SIZE * 0.5, 0.02,
							OIL_HALF_SIZE * 0.5, 0.01);
				}
				it.remove();
				continue;
			}
			boolean burning = sl.burningUntil > 0L;
			if (!burning && now % 5 == 0 && fireTouches(level, sl)) {
				ignite(level, sl, now);
				burning = true;
			}
			boolean burnNow = burning && now >= sl.nextBurn;
			if (burnNow) {
				sl.nextBurn = now + OIL_BURN_EVERY;
			}
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box(sl), e -> e.isAlive() && e != owner)) {
				if (!HeroTargets.canHarm(owner, e)) {
					continue;
				}
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, OIL_SLOW_TICKS, OIL_SLOW_AMPLIFIER, false, false, true));
				Vec3 v = e.getDeltaMovement();
				double speed = Math.sqrt(v.x * v.x + v.z * v.z);
				if (e.onGround() && speed > 0.01 && speed < OIL_SLIDE_MAX_SPEED) {
					// slipping: the motion carries on (and skews a little) instead of being stopped by friction -- capped, so a
					// mob that never moves on its own cannot build up speed
					double k = Math.min(speed * (1.0 + OIL_SLIDE), OIL_SLIDE_MAX_SPEED) / speed;
					double jx = (e.getRandom().nextDouble() - 0.5) * 0.03, jz = (e.getRandom().nextDouble() - 0.5) * 0.03;
					e.setDeltaMovement(v.x * k + jx, v.y, v.z * k + jz);
					e.hurtMarked = true;
				}
				if (burnNow) {
					com.projecthero.mod.ironman.ability.IronManComicAccess.burn(owner, e, OIL_BURN_DAMAGE, OIL_FIRE_TICKS);
				}
			}
			if (now % 4 == 0) {
				level.sendParticles(OIL, sl.centre.x, sl.centre.y + 0.06, sl.centre.z, 10, OIL_HALF_SIZE * 0.5, 0.0, OIL_HALF_SIZE * 0.5, 0.0);
				level.sendParticles(OIL_SHEEN, sl.centre.x, sl.centre.y + 0.07, sl.centre.z, 3, OIL_HALF_SIZE * 0.5, 0.0, OIL_HALF_SIZE * 0.5, 0.0);
			}
			if (burning && now % 2 == 0) {
				level.sendParticles(ParticleTypes.FLAME, sl.centre.x, sl.centre.y + 0.15, sl.centre.z, 10, OIL_HALF_SIZE * 0.5, 0.15,
						OIL_HALF_SIZE * 0.5, 0.01);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, sl.centre.x, sl.centre.y + 0.5, sl.centre.z, 2, OIL_HALF_SIZE * 0.5, 0.2,
						OIL_HALF_SIZE * 0.5, 0.01);
				if (now % 20 == 0) {
					EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.FIRE_AMBIENT, 1.0f, 0.8f);
				}
			}
		}
	}

	/** Gametests: this player's oil patch (null if none), and whether it burns. */
	public static Vec3 slickAt(ServerPlayer p) {
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID())) {
				return sl.centre;
			}
		}
		return null;
	}

	public static boolean slickBurning(ServerPlayer p) {
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID())) {
				return sl.burningUntil > 0L;
			}
		}
		return false;
	}

	// ================================================================== Shift+Z: radar pulse

	/** Mobs within 32 outlined for the wearer only (6 s); the closest hostile marked: +25% from you for 6 s. */
	private static boolean radarPulse(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		List<Mob> mobs = new ArrayList<>();
		Mob closest = null;
		double best = Double.MAX_VALUE;
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(RADAR_RADIUS),
				m -> m.isAlive() && m.distanceToSqr(p) <= RADAR_RADIUS * RADAR_RADIUS)) {
			mobs.add(m);
			double d = m.distanceToSqr(p);
			if (HeroTargets.isHostile(p, m) && d < best) {
				best = d;
				closest = m;
			}
		}
		EraOneMk34Access.privateMark(p, mobs, RADAR_GLOW_TICKS); // through walls, on the wearer's own screen only
		long now = p.level().getGameTime();
		ServerLevel level = EraOneMk34Access.level(p);
		if (closest != null) {
			s.radarMark = closest.getId();
			s.radarMarkUntil = now + RADAR_MARK_TICKS;
			TonyStark.triggerCooldown(p, SUIT, RADAR_FLAG_KEY, RADAR_MARK_TICKS);
			Vec3 c = EraOneMk34Access.centre(closest);
			level.sendParticles(RED, c.x, c.y + closest.getBbHeight() * 0.6, c.z, 12, 0.3, 0.3, 0.3, 0.0);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.radar", mobs.size(), closest.getDisplayName())
					.withStyle(ChatFormatting.RED), true);
		} else {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.radar_none", mobs.size()), true);
		}
		Vec3 c = p.position().add(0, 1.0, 0);
		for (int i = 1; i <= 4; i++) {
			double r = RADAR_RADIUS * i / 16.0;
			EraOneMk34Access.later(p, i * 2, w -> EraOneMk34Access.ring(EraOneMk34Access.level(w), c, r, ParticleTypes.ELECTRIC_SPARK, 24));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_RADAR, IronManAbilityFx.MK3_RADAR_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SCAN, 1.0f, 1.0f);
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 0.8f, 1.2f);
		return true;
	}

	/** The mob the Radar Pulse marked (if the mark is still up), else -1. */
	public static int radarMarked(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null || s.radarMarkUntil <= p.level().getGameTime() ? -1 : s.radarMark;
	}

	/** HUD (either side): is the radar mark up (the lit Z box)? */
	public static boolean radarLit(TonyStarkState state, String suitId, long gameTime) {
		return state != null && SUIT.equals(suitId) && state.abilityReadyAt.getOrDefault(SUIT + "/" + RADAR_FLAG_KEY, 0L) > gameTime;
	}

	// ================================================================== X: jet boost / hover lock

	/** The Jet Boost's launch for a look vector: ~{@link #JET_BOOST_BLOCKS} along it (on the ground never into the ground). */
	public static Vec3 jetBoostVelocity(Vec3 look, boolean grounded) {
		Vec3 dir = look.normalize();
		if (grounded && dir.y < 0.0) {
			dir = new Vec3(dir.x, 0.0, dir.z);
		}
		if (dir.lengthSqr() < 1.0e-4) {
			dir = new Vec3(0, 1, 0);
		}
		return AbilityHelpers.ballisticLaunch(dir.normalize(), JET_BOOST_BLOCKS, grounded);
	}

	/** The client flight's speed multiplier from a running flying Jet Boost (1 = none). Either side. */
	public static double flightBoostMultiplier(TonyStarkState state, String suitId, long gameTime) {
		if (state == null || !SUIT.equals(suitId)) {
			return 1.0;
		}
		return state.abilityReadyAt.getOrDefault(suitId + "/" + FLIGHT_BOOST_KEY, 0L) > gameTime ? JET_BOOST_FLY_MULTIPLIER : 1.0;
	}

	private static boolean jetBoost(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.hoverLock) {
			endHover(p, s, null); // boosting out of the lock
		}
		boolean flying = IronManFlight.isFlying(p);
		if (flying) {
			TonyStark.triggerCooldown(p, SUIT, FLIGHT_BOOST_KEY, JET_BOOST_FLY_TICKS);
			EraOneMk34Access.launch(p, p.getLookAngle().scale(JET_BOOST_FLY_KICK));
		} else {
			EraOneMk34Access.launch(p, jetBoostVelocity(p.getLookAngle(), p.onGround()));
		}
		fallSafe(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().subtract(p.getLookAngle().scale(0.5));
		level.sendParticles(ParticleTypes.FLAME, back.x, back.y + 0.3, back.z, 24, 0.25, 0.1, 0.25, 0.08);
		level.sendParticles(ParticleTypes.CLOUD, back.x, back.y + 0.3, back.z, 14, 0.3, 0.1, 0.3, 0.1);
		level.sendParticles(ParticleTypes.EXPLOSION, back.x, back.y + 0.4, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_JET_BOOST, IronManAbilityFx.MK3_BOOST_TICKS);
		EraOneMk34Access.sound(p, flying ? IronManSounds.SUPERSONIC : IronManSounds.FLIGHT_BURST, 1.0f, 1.25f);
		return true;
	}

	/** Toggle (in the air only): frozen in place, repulsors +20%, 1 energy a second. */
	private static boolean toggleHover(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.hoverLock) {
			endHover(p, s, "message.projecthero.ironman.e1mk3.hover_off");
			return true;
		}
		if (p.onGround() || p.isInWater()) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.hover_air_only"), true);
			return false;
		}
		s.hoverLock = true;
		s.hoverPos = p.position();
		s.hoverNextFlag = 0L;
		if (!IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, true);
		}
		EraOneMk34Access.launch(p, Vec3.ZERO);
		refreshHoverFlag(p, s, p.level().getGameTime());
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.ring(level, p.position(), 0.8, ParticleTypes.END_ROD, 16);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_HOVER_LOCK, 8);
		EraOneMk34Access.sound(p, IronManSounds.CLAMP, 0.8f, 1.4f);
		IronManSounds.play(p, IronManSounds.HUD_ON, 0.7f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.hover_on").withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	private static void refreshHoverFlag(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (now >= s.hoverNextFlag) {
			s.hoverNextFlag = now + 10;
			TonyStark.triggerCooldown(p, SUIT, HOVER_FLAG_KEY, HOVER_FLAG_TICKS);
		}
	}

	static void endHover(ServerPlayer p, EraOneMk34State.P s, String messageKey) {
		if (!s.hoverLock) {
			return;
		}
		s.hoverLock = false;
		s.hoverPos = null;
		TonyStark.triggerCooldown(p, SUIT, HOVER_FLAG_KEY, 1); // the synced flag runs out next tick
		IronManSounds.play(p, IronManSounds.RELEASE, 0.7f, 1.3f);
		if (messageKey != null) {
			p.displayClientMessage(Component.translatable(messageKey), true);
		}
	}

	private static void tickHover(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (!IronManEraOne.drainTick(p, mk3(), "e1mk3_hover_lock")) {
			endHover(p, s, "message.projecthero.ironman.e1mk3.hover_off");
			return;
		}
		refreshHoverFlag(p, s, now);
		if (!IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, true);
		}
		if (s.hoverPos != null && p.position().distanceTo(s.hoverPos) > HOVER_DRIFT) {
			p.teleportTo(s.hoverPos.x, s.hoverPos.y, s.hoverPos.z); // held in place (the client freezes too: DirectionalFlight)
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_HOVER_LOCK);
		if (now % 4 == 0) {
			ServerLevel level = EraOneMk34Access.level(p);
			level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() - 0.05, p.getZ(), 1, 0.15, 0.02, 0.15, 0.0);
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() - 0.1, p.getZ(), 2, 0.1, 0.02, 0.1, 0.0);
		}
		if (now % 30 == 0) {
			IronManSounds.play(p, IronManSounds.SHIELD_HUM, 0.3f, 1.7f);
		}
	}

	/** Is the Hover Lock on for this player (server)? */
	public static boolean hoverLocked(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.hoverLock;
	}

	/** Client flight / HUD (either side): is the Hover Lock on (the synced flag)? */
	public static boolean hoverLocked(TonyStarkState state, String suitId, long gameTime) {
		return state != null && SUIT.equals(suitId) && state.abilityReadyAt.getOrDefault(SUIT + "/" + HOVER_FLAG_KEY, 0L) > gameTime;
	}

	// ================================================================== V: magnetic grapple

	private static boolean yankable(LivingEntity e) {
		return e.getBbWidth() <= GRAPPLE_MAX_WIDTH && e.getBbHeight() <= GRAPPLE_MAX_HEIGHT
				&& !com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e) && !(e instanceof net.minecraft.world.entity.player.Player);
	}

	/** A magnetic line: a small mob on it is yanked to you; else a block within 24 pulls you to it. */
	private static boolean grapple(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity t = EraOneMk34Access.target(p, GRAPPLE_RANGE);
		ServerLevel level = EraOneMk34Access.level(p);
		long now = p.level().getGameTime();
		if (t != null) {
			EraOneMk34Access.broadcastBeam(p, EraOneMk34Access.leftPalm(p), EraOneMk34Access.centre(t), EraOneMk34Access.BEAM_TRACTOR);
			if (!yankable(t)) {
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.grapple_heavy"), true);
				EraOneMk34Access.sound(p, SoundEvents.CHAIN_BREAK, 0.8f, 0.8f);
				return false;
			}
			s.grappleMob = t.getId();
			s.grappleAnchor = null;
			s.grappleStart = now;
		} else {
			BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(GRAPPLE_RANGE)), ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.BLOCK) {
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
				return false;
			}
			s.grappleAnchor = hit.getLocation().subtract(look.scale(0.6)).subtract(0, p.getBbHeight() * 0.5, 0);
			s.grappleMob = -1;
			s.grappleStart = now;
			fallSafe(p, s);
			EraOneMk34Access.broadcastBeam(p, EraOneMk34Access.leftPalm(p), hit.getLocation(), EraOneMk34Access.BEAM_TRACTOR);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 10, 0.1, 0.1, 0.1,
					0.1);
			EraOneMk34Access.soundAt(level, hit.getLocation(), SoundEvents.CHAIN_PLACE, 1.0f, 0.8f);
			tickGrapple(p, s, now); // the first pull straight away
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_GRAPPLE, IronManAbilityFx.MK3_GRAPPLE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_ZAP, 0.8f, 0.7f);
		IronManSounds.play(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.5f);
		return true;
	}

	private static void tickGrapple(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.grappleStart;
		if (s.grappleMob >= 0) {
			Entity e = p.level().getEntity(s.grappleMob);
			Vec3 front = p.position().add(EraOneMk1Moves.flatLook(p).scale(GRAPPLE_STOP)).add(0, 0.2, 0);
			if (e == null || !e.isAlive() || age > GRAPPLE_MAX_TICKS || e.position().distanceTo(front) < 1.0) {
				if (e != null) {
					e.setDeltaMovement(e.getDeltaMovement().scale(0.2));
					e.hurtMarked = true;
				}
				s.grappleMob = -1;
				return;
			}
			EraOneMk34Access.pull(e, front, GRAPPLE_YANK_SPEED);
			e.resetFallDistance();
			if (e instanceof Mob m) {
				m.getNavigation().stop();
			}
			if (age % 2 == 0) {
				Vec3 c = e instanceof LivingEntity le ? EraOneMk34Access.centre(le) : e.position();
				EraOneMk34Access.broadcastBeam(p, EraOneMk34Access.leftPalm(p), c, EraOneMk34Access.BEAM_TRACTOR);
			}
			return;
		}
		if (s.grappleAnchor == null) {
			return;
		}
		Vec3 d = s.grappleAnchor.subtract(p.position());
		double len = d.length();
		if (len < GRAPPLE_STOP || age > GRAPPLE_MAX_TICKS) {
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.1, Math.max(0.0, v.y * 0.1), v.z * 0.1));
			s.grappleAnchor = null;
			fallSafe(p, s);
			return;
		}
		EraOneMk34Access.launch(p, d.scale(Math.min(GRAPPLE_PULL_SPEED, len * 0.6) / len));
		if (age % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, EraOneMk34Access.leftPalm(p), s.grappleAnchor.add(0, p.getBbHeight() * 0.5, 0),
					EraOneMk34Access.BEAM_TRACTOR);
		}
	}

	/** Gametests: where the grapple is pulling the wearer (null if not), and the mob it is yanking (-1). */
	public static Vec3 grappleAnchor(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? null : s.grappleAnchor;
	}

	public static int grappleMob(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? -1 : s.grappleMob;
	}

	// ================================================================== Shift+V: power tap

	/** Is a redstone source (redstone block, lit redstone torch, lightning rod, a powered block) within 2 blocks? */
	public static BlockPos redstoneNear(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		BlockPos base = p.blockPosition();
		for (BlockPos bp : BlockPos.betweenClosed(base.offset(-POWER_TAP_RADIUS, -POWER_TAP_RADIUS, -POWER_TAP_RADIUS),
				base.offset(POWER_TAP_RADIUS, POWER_TAP_RADIUS + 1, POWER_TAP_RADIUS))) {
			BlockState st = level.getBlockState(bp);
			if (st.isAir()) {
				continue;
			}
			boolean torch = (st.is(Blocks.REDSTONE_TORCH) || st.is(Blocks.REDSTONE_WALL_TORCH)) && st.getValue(RedstoneTorchBlock.LIT);
			if (st.is(Blocks.REDSTONE_BLOCK) || torch || st.is(Blocks.LIGHTNING_ROD) || level.hasNeighborSignal(bp)) {
				return bp.immutable();
			}
		}
		return null;
	}

	/** Channel 3 s standing still: +40% reactor next to redstone, +10% anywhere else. The cooldown starts when it completes. */
	private static boolean powerTap(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.tapStart != 0L) {
			return false;
		}
		s.tapStart = p.level().getGameTime();
		s.tapPos = p.position();
		s.tapNearRedstone = redstoneNear(p) != null;
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_POWER_TAP, 8);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.8f, 0.6f);
		p.displayClientMessage(Component.translatable(s.tapNearRedstone ? "message.projecthero.ironman.e1mk3.tap_redstone"
				: "message.projecthero.ironman.e1mk3.tap_start").withStyle(ChatFormatting.AQUA), true);
		return false; // the cooldown waits for the channel to finish
	}

	private static void tickTap(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.tapStart;
		if (s.tapPos != null && p.position().distanceTo(s.tapPos) > POWER_TAP_MOVE) {
			s.tapStart = 0L;
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.tap_cancelled"), true);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.5f, 1.3f);
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_POWER_TAP);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 chest = EraOneMk34Access.chest(p);
		if (age % 3 == 0) {
			BlockPos src = s.tapNearRedstone ? redstoneNear(p) : null;
			if (src != null) {
				Vec3 a = Vec3.atCenterOf(src);
				EraOneMk34Access.line(level, a, chest, ParticleTypes.ELECTRIC_SPARK, 3.0);
				level.sendParticles(net.minecraft.core.particles.DustParticleOptions.REDSTONE, a.x, a.y, a.z, 4, 0.3, 0.3, 0.3, 0.0);
			} else {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, 4, 0.5, 0.6, 0.5, 0.08);
			}
		}
		if (age % 20 == 0) {
			IronManSounds.play(p, IronManSounds.SURGE_CRACKLE, 0.6f, s.tapNearRedstone ? 1.0f : 1.4f);
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.6f, 1.6f);
		}
		if (age >= POWER_TAP_TICKS) {
			finishTap(p, s);
		}
	}

	private static void finishTap(ServerPlayer p, EraOneMk34State.P s) {
		s.tapStart = 0L;
		boolean near = redstoneNear(p) != null;
		float share = near ? POWER_TAP_REDSTONE_SHARE : POWER_TAP_BASE_SHARE;
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * share);
		TonyStark.triggerCooldown(p, SUIT, POWER_TAP_ID, POWER_TAP_COOLDOWN_TICKS);
		Vec3 chest = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.0f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.tap_done", Math.round(share * 100f))
				.withStyle(ChatFormatting.AQUA), true);
	}

	/** Gametests: is the Power Tap channelling? */
	public static boolean tapping(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.tapStart != 0L;
	}

	// ================================================================== C: turbo ram (tap) / reactor overload (hold 1 s)

	/**
	 * The C key. The press marks the time; held {@link #OVERLOAD_HOLD_TICKS} the overload goes off right then (the tick does it);
	 * let go before that and it is the Turbo Ram. Each keeps its own cooldown and energy (checked and paid here). Always false
	 * for the router.
	 */
	private static boolean ramOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.cDownAt = now;
			s.cHeld = true;
			s.cOverloadDone = false;
			return false;
		}
		if (!s.cHeld) {
			return false;
		}
		s.cHeld = false;
		if (s.cOverloadDone) {
			return false;
		}
		if (now - s.cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else {
			tryRam(p, suit);
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK3_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 5), 0.15, 0.15, 0.15, 0.05);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 0.8f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, mk3());
		}
	}

	private static boolean cooledDown(ServerPlayer p, IronManSuit suit, String key) {
		if (TonyStark.abilityReady(p, suit.id(), key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit.id(), key) / 20.0f)), true);
		return false;
	}

	private static boolean tryRam(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, RAM_ID) || !IronManEraOne.canPayAmount(p, suit, TURBO_RAM_ENERGY)) {
			return false;
		}
		turboRam(p);
		TonyStark.triggerCooldown(p, suit.id(), RAM_ID, TURBO_RAM_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, TURBO_RAM_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(RAM_ID));
		TonyStark.triggerCooldown(p, suit.id(), OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.cDownAt = p.level().getGameTime() - holdTicks;
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk3()) : tryRam(p, mk3());
	}

	/** Gametests: is C held down right now? */
	public static boolean cHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.cHeld;
	}

	/** How far a Turbo Ram goes: {@link #TURBO_RAM_AIR_BLOCKS} in the air, {@link #TURBO_RAM_GROUND_BLOCKS} on the ground. */
	public static double ramBlocks(boolean grounded) {
		return grounded ? TURBO_RAM_GROUND_BLOCKS : TURBO_RAM_AIR_BLOCKS;
	}

	/**
	 * A shoulder-first jet charge along the aim (kept level on the ground): {@link #TURBO_RAM_DAMAGE} to everything within
	 * {@link #TURBO_RAM_WIDTH} of the path, each once, knocked aside. Stops at a wall; fall-safe.
	 */
	private static void turboRam(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean grounded = p.onGround();
		Vec3 dir = grounded ? EraOneMk1Moves.flatLook(p) : p.getLookAngle().normalize();
		Vec3 from = p.position();
		double blocks = ramBlocks(grounded);
		double knee = EraOneMk34Access.wallDistance(p, from.add(0, 0.4, 0), dir, blocks);
		double chest = EraOneMk34Access.wallDistance(p, from.add(0, 1.2, 0), dir, blocks);
		s.ramFrom = from;
		s.ramDir = dir;
		s.ramLen = Math.max(0.0, Math.min(knee, chest) - 0.4);
		s.ramTick = 0;
		s.ramHit.clear();
		fallSafe(p, s);
		if (s.hoverLock) {
			endHover(p, s, null);
		}
		EraOneMk34Access.launch(p, dir.scale(TURBO_RAM_SPEED).add(0, grounded ? 0.05 : 0.0, 0));
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_TURBO_RAM, IronManAbilityFx.MK3_RAM_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.0f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 1.3f);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 20, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.8, p.getZ(), 1, 0, 0, 0, 0);
		s.ramming = ramTick(p, s);
	}

	/** One tick of the ram: the stretch of the path covered this tick (by the ram's own clock) hits what is on it. */
	private static boolean ramTick(ServerPlayer p, EraOneMk34State.P s) {
		s.ramTick++;
		double a = Math.min(s.ramLen, (s.ramTick - 1) * TURBO_RAM_SPEED);
		double b = Math.min(s.ramLen, s.ramTick * TURBO_RAM_SPEED);
		Vec3 pa = s.ramFrom.add(s.ramDir.scale(a)).add(0, 0.9, 0);
		Vec3 pb = s.ramFrom.add(s.ramDir.scale(Math.max(b, a + 0.5))).add(0, 0.9, 0);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 side = new Vec3(-s.ramDir.z, 0, s.ramDir.x);
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		for (LivingEntity e : EraOneMk34Access.along(p, pa, pb, TURBO_RAM_WIDTH)) {
			if (!s.ramHit.add(e.getId())) {
				continue;
			}
			EraOneMk34Access.hit(p, e, TURBO_RAM_DAMAGE);
			Vec3 off = e.position().subtract(s.ramFrom);
			double sign = Math.signum(off.dot(side));
			Vec3 push = side.scale(sign == 0 ? 1 : sign).scale(TURBO_RAM_KNOCK).add(s.ramDir.scale(0.4));
			double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(push.scale(resist).add(0, TURBO_RAM_LIFT, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(RED, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
		}
		p.resetFallDistance();
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.6, p.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
		boolean done = b >= s.ramLen - 1.0e-3 || s.ramTick > 20;
		if (done) {
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.15, Math.min(v.y, 0.0) * 0.15, v.z * 0.15));
			return false;
		}
		EraOneMk34Access.launch(p, s.ramDir.scale(TURBO_RAM_SPEED));
		return true;
	}

	// ================================================================== damage hooks (read by IronManComicState)

	/** Outgoing: the radar-marked mob takes +25% from you; a repulsor shot fired from the Hover Lock +20%. 1 = untouched. */
	public static float outgoingMultiplier(ServerPlayer attacker, LivingEntity target) {
		EraOneMk34State.P s = EraOneMk34State.peek(attacker);
		if (s == null || !SUIT.equals(IronManArmor.wornSuitId(attacker))) {
			return 1f;
		}
		float m = 1f;
		if (s.radarMark == target.getId() && s.radarMarkUntil > attacker.level().getGameTime()) {
			m *= RADAR_MARK_BONUS;
		}
		if (s.hoverLock && REPULSOR_SHOT.get()) {
			m *= HOVER_REPULSOR_BONUS;
		}
		return m;
	}

	// ================================================================== passive: rain / lightning

	/** One weather step: in rain, +{@link #RAIN_SHARE} every {@link #RAIN_EVERY_TICKS}; a new bolt within 8, +15%. */
	private static void tickWeather(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (now >= s.rainNext) {
			s.rainNext = now + RAIN_EVERY_TICKS;
			if (p.level().isRainingAt(BlockPos.containing(p.getEyePosition())) || p.level().isRainingAt(p.blockPosition())) {
				rainStep(p);
			}
		}
		if (now % 2 == 0) {
			List<LightningBolt> bolts = p.level().getEntitiesOfClass(LightningBolt.class, p.getBoundingBox().inflate(LIGHTNING_RADIUS));
			if (bolts.isEmpty()) {
				s.boltsSeen.clear();
			}
			for (LightningBolt b : bolts) {
				if (b.distanceTo(p) <= LIGHTNING_RADIUS + 1.0 && s.boltsSeen.add(b.getId())) {
					lightningStep(p);
				}
			}
		}
	}

	/** Gametests / the weather tick: one rain top-up. */
	public static void rainStep(ServerPlayer p) {
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * RAIN_SHARE);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.2, p.getZ(), 2, 0.3, 0.4, 0.3, 0.02);
	}

	private static void lightningStep(ServerPlayer p) {
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * LIGHTNING_SHARE);
		Vec3 c = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0.2);
		IronManSounds.play(p, IronManSounds.POWER_UP, 0.9f, 1.5f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.lightning", Math.round(LIGHTNING_SHARE * 100f))
				.withStyle(ChatFormatting.AQUA), true);
	}

	// ================================================================== tick

	/** Per server tick for a player with state ({@code active} = the Mk III is worn and working). */
	static void tick(ServerPlayer p, EraOneMk34State.P s, boolean active) {
		long now = p.level().getGameTime();
		if (!active) {
			s.barrageHeld = false;
			s.diving = false;
			s.grappleAnchor = null;
			s.grappleMob = -1;
			s.tapStart = 0L;
			s.ramming = false;
			s.cHeld = false;
			s.radarMark = -1;
			if (s.hoverLock) {
				endHover(p, s, null);
			}
			if (s.fallSafeUntil > now) {
				p.resetFallDistance();
			}
			return;
		}
		tickBarrage(p, s, now);
		if (s.diving) {
			tickDive(p, s, now);
		}
		if (s.hoverLock) {
			tickHover(p, s, now);
		}
		if (s.grappleMob >= 0 || s.grappleAnchor != null) {
			tickGrapple(p, s, now);
		}
		if (s.tapStart != 0L) {
			tickTap(p, s, now);
		}
		if (s.ramming) {
			s.ramming = ramTick(p, s);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
		if (s.fallSafeUntil > now) {
			p.resetFallDistance();
			if (now - s.fallSafeStart > 6 && !s.diving && s.grappleAnchor == null && !s.ramming && (p.onGround() || p.isInWater())) {
				s.fallSafeUntil = 0L;
			}
		}
		tickWeather(p, s, now);
	}

	/** The suit the moves belong to (gametests). */
	public static IronManSuit suit() {
		return mk3();
	}
}
