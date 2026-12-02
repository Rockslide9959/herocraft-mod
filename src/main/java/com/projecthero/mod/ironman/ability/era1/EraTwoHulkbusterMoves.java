package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the HULKBUSTER moveset ({@code mark_8}, ids {@code hbm_*}; every number a named constant here so the
 * user can tune it -- the damage numbers are placeholders). It replaces the old comic kit row ({@code mk8_*} in
 * {@code IronManComicMoves}).
 * <pre>
 *   R        Palm Repulsor      a heavy blast from alternating palms ({@link RepulsorArm})
 *   Shift+R  Palm Cannon        HOLD: both palms charge 1 s, the release fires one huge piercing blast
 *   G        Hammer Combo       jab, jab, overhead hammer-fist -- one hit per press, the third knocks down
 *   Shift+G  Grab               seize a mob in one hand; G taps pound it into the ground; hold G and let go to throw it where you look
 *   Z        Ground Pound       both fists down: a shockwave ring to 6 blocks that knocks enemies up
 *   Shift+Z  Missile Swarm      the shoulder pods fire 10 mini-missiles that rain down over the aimed area
 *   X        Thruster Charge    a boot-jet ram along the ground
 *   Shift+X  Thruster Slam      rocket up, crash down at the aim: a crater shockwave to 8 blocks
 *   V        Veronica Uplink    eject the most damaged part and call a replacement pod (a pod charge)
 *   Shift+V  Hydraulic Brace    plant the feet: 70% less damage for 5 s, no knockback
 *   C tap    Chest Mega-Beam    the ultimate: a long, thick chest beam that sweeps right to left (BeamClash)
 *   hold C   Reactor Overload   held 1 s: the next hit x2 (the shared Era I overload)
 *   Shift+C  Palm Shockwave     both palms slam together: a 7-block cone shockwave, 22 damage, knockback, slowed 2 s
 *   Shift + hold C   Climb out   held 0.9 s (a HUD fill): the back opens and you climb out, the suit left standing ({@link SentryShiftC})
 * </pre>
 * A missing arm takes that side's blows away (the move fires from the other side, two-fisted moves at
 * {@link HulkbusterParts#ONE_ARM_FACTOR}); a missing helmet means no lock-on (the beam / missiles wander). Running state is static
 * (players by UUID), cleared by {@code ServerStateReset} and on logout.
 */
public final class EraTwoHulkbusterMoves {
	public static final String SUIT = HulkbusterParts.SUIT_ID;
	public static final float MELEE = 24f; // the suit's bare punch (IronManSuits .strength); v0.17.7 (user): S tier, melee 21-28

	// ------------------------------------------------------------------ R: Palm Repulsor
	public static final String PALM_ID = "hbm_palm_repulsor";
	public static final float PALM_DAMAGE = 18f; // v0.17.7 (user-approved balance: on par with a 50%-rage Hulk)
	public static final int PALM_FIRE_DELAY = 3; // the palm_blast clip's shot frame
	public static final int PALM_COOLDOWN_TICKS = 15; // v0.17.7 (user): 0.75 s, like every Repulsor Blast from the Mk VI up
	public static final float PALM_ENERGY = 12f;
	public static final double PALM_RANGE = 40.0;
	public static final double PALM_WIDTH = 0.9;
	public static final double PALM_KNOCK = 0.9;

	// ------------------------------------------------------------------ Shift+R: Palm Cannon (HOLD)
	public static final String CANNON_ID = "hbm_palm_cannon";
	public static final int CANNON_CHARGE_TICKS = 20;
	/** Held this long, it fires on its own. */
	public static final int CANNON_MAX_HOLD_TICKS = 5 * 20;
	public static final float CANNON_DAMAGE = 24f;
	public static final float CANNON_SPLASH_DAMAGE = 16f;
	public static final double CANNON_SPLASH_RADIUS = 3.0;
	public static final double CANNON_RANGE = 48.0;
	public static final double CANNON_WIDTH = 1.6;
	public static final double CANNON_KNOCK = 2.0;
	public static final double CANNON_RECOIL = 0.45;
	public static final int CANNON_COOLDOWN_TICKS = 8 * 20;
	public static final float CANNON_ENERGY = 40f;

	// ------------------------------------------------------------------ G: Hammer Combo
	public static final String COMBO_ID = "hbm_hammer_combo";
	public static final float JAB_DAMAGE = 18f; // v0.17.7 (user-approved balance: on par with a 50%-rage Hulk)
	public static final float HAMMER_DAMAGE = 22f;
	public static final int JAB_HIT = 6;
	public static final int HAMMER_HIT = 12;
	/** The next press must come this soon after the last blow or the combo starts again. */
	public static final int COMBO_WINDOW_TICKS = 30;
	/** The least time between two presses (each blow's swing). */
	public static final int JAB_RECOVER_TICKS = 8;
	public static final int HAMMER_RECOVER_TICKS = 22;
	public static final double JAB_REACH = 4.5;
	public static final double JAB_HALF_ANGLE = 35.0;
	public static final double JAB_KNOCK = 0.8;
	public static final double HAMMER_REACH = 4.5;
	public static final double HAMMER_RADIUS = 3.0;
	/** The hammer knocks down: launched up a little, slammed, Slowness IV for this long. */
	public static final int KNOCKDOWN_TICKS = 30;
	public static final float COMBO_ENERGY = 8f;

	// ------------------------------------------------------------------ Shift+G: Grab / pound / throw
	public static final String GRAB_ID = "hbm_grab";
	public static final double GRAB_REACH = 5.0;
	/** With nothing on the look ray, the grab takes the nearest mob within this cone in front. */
	public static final double GRAB_HALF_ANGLE = 40.0;
	public static final int GRAB_SEIZE = 6;
	/** It drops what it holds after this long. */
	public static final int GRAB_MAX_TICKS = 8 * 20;
	public static final float POUND_DAMAGE = 18f;
	public static final int POUND_HIT = 9;
	public static final int POUND_RECOVER_TICKS = 14;
	/** G held this long while holding a mob winds up the throw; the release throws. */
	public static final int THROW_HOLD_TICKS = 8;
	public static final int THROW_RELEASE = 4;
	public static final float THROW_DAMAGE = 20f;
	public static final float THROW_IMPACT_DAMAGE = 16f;
	public static final double THROW_SPEED = 2.6;
	public static final int GRAB_COOLDOWN_TICKS = 8 * 20;
	public static final float GRAB_ENERGY = 20f;

	// ------------------------------------------------------------------ Z: Ground Pound
	public static final String POUND_ID = "hbm_ground_pound";
	public static final float GROUND_POUND_DAMAGE = 20f;
	public static final double GROUND_POUND_RADIUS = 6.0;
	public static final int GROUND_POUND_HIT = 12;
	public static final double GROUND_POUND_LIFT = 0.9;
	public static final double GROUND_POUND_SHOVE = 0.6;
	public static final int GROUND_POUND_COOLDOWN_TICKS = 8 * 20;
	public static final float GROUND_POUND_ENERGY = 30f;

	// ------------------------------------------------------------------ Shift+Z: Missile Swarm
	public static final String MISSILES_ID = "hbm_missile_swarm";
	public static final int MISSILE_COUNT = 10;
	public static final float MISSILE_DAMAGE = 2f; // v0.17.7 (user-approved balance: on par with a 50%-rage Hulk) -- 20 to a target caught by all 10
	public static final float MISSILE_SPLASH_DAMAGE = 2f;
	public static final float MISSILE_SPLASH_RADIUS = 2.5f;
	public static final double MISSILE_AREA_RADIUS = 4.5;
	/** Helmet gone: no lock-on, the rain spreads this much wider. */
	public static final double MISSILE_AREA_NO_LOCK = 1.8;
	public static final double MISSILE_RANGE = 48.0;
	public static final int MISSILE_FIRST = 16;
	public static final int MISSILE_GAP = 2;
	/** Each mini-missile climbs for this long, then a warhead falls from {@link #MISSILE_DROP_HEIGHT} over its spot. */
	public static final int MISSILE_CLIMB_TICKS = 8;
	public static final double MISSILE_DROP_HEIGHT = 14.0;
	public static final double MISSILE_DROP_SPEED = 1.6;
	public static final int MISSILE_COOLDOWN_TICKS = 15 * 20;
	public static final float MISSILE_ENERGY = 40f;

	// ------------------------------------------------------------------ X: Thruster Charge
	public static final String CHARGE_ID = "hbm_thruster_charge";
	public static final double CHARGE_SPEED = 1.6;
	public static final int CHARGE_TICKS = 12;
	public static final float CHARGE_DAMAGE = 18f;
	public static final double CHARGE_KNOCK = 2.0;
	public static final double CHARGE_HIT_RADIUS = 2.0;
	public static final int CHARGE_COOLDOWN_TICKS = 4 * 20;
	public static final float CHARGE_ENERGY = 15f;

	// ------------------------------------------------------------------ Shift+X: Thruster Slam
	public static final String SLAM_ID = "hbm_thruster_slam";
	public static final double SLAM_RISE = 1.6;
	public static final int SLAM_RISE_TICKS = 10;
	public static final double SLAM_SPEED = 2.4;
	public static final double SLAM_AIM_RANGE = 40.0;
	public static final int SLAM_MAX_DIVE_TICKS = 40;
	public static final float SLAM_DAMAGE = 24f;
	public static final double SLAM_RADIUS = 8.0;
	public static final double SLAM_LIFT = 1.0;
	/** Blocks broken round the impact (only with mobGriefing and the mod's terrain switch on). */
	public static final int SLAM_CRATER_RADIUS = 2;
	public static final int SLAM_COOLDOWN_TICKS = 12 * 20;
	public static final float SLAM_ENERGY = 35f;

	// ------------------------------------------------------------------ V: Veronica Uplink
	public static final String UPLINK_ID = "hbm_veronica_uplink";
	public static final int UPLINK_COOLDOWN_TICKS = 5 * 20;

	// ------------------------------------------------------------------ Shift+V: Hydraulic Brace
	public static final String BRACE_ID = "hbm_hydraulic_brace";
	public static final int BRACE_TICKS = 5 * 20;
	/** Share of a hit that gets through (70% less). */
	public static final float BRACE_FACTOR = 0.3f;
	public static final int BRACE_COOLDOWN_TICKS = 20 * 20;
	public static final float BRACE_ENERGY = 15f;
	public static final ResourceLocation BRACE_KNOCKBACK_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "hulkbuster_brace");

	// ------------------------------------------------------------------ C: Mega-Beam (tap) / Reactor Overload (hold)
	public static final String C_ID = "hbm_c";
	public static final String BEAM_ID = "hbm_mega_beam";
	public static final int BEAM_START = 16;
	public static final int BEAM_END = 76;
	public static final int BEAM_PULSE = 4;
	public static final float BEAM_DAMAGE = 3.6f; // v0.17.7 (user): S tier ultimate 45-60 -- 15 pulses, 54 to a target held in the beam
	public static final double BEAM_RANGE = 48.0;
	public static final double BEAM_WIDTH = 2.4;
	/** The sweep: right this far, across to the left as far, back to the middle (the mega_beam clip's waist turn). */
	public static final float BEAM_SWEEP_DEG = 35f;
	public static final float BEAM_CLASH_POWER = 2.2f;
	public static final int BEAM_COLOUR = 0x6ADFFF;
	public static final int BEAM_COOLDOWN_TICKS = 45 * 20;
	public static final float BEAM_ENERGY = 80f;
	public static final String OVERLOAD_ID = "hbm_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 60f;

	// ------------------------------------------------------------------ Shift+C: Palm Shockwave (Shift + hold C = climb out)
	/** v0.17.7 (user: "Give shift+C an ability and make shift+holdC the climb out move"): both palms slam together forward. */
	public static final String CLAP_ID = "hbm_palm_shockwave";
	public static final float CLAP_DAMAGE = 22f;
	public static final double CLAP_RANGE = 7.0;
	/** Half the cone's angle (degrees). */
	public static final double CLAP_HALF_ANGLE = 35.0;
	public static final double CLAP_SHOVE = 1.8, CLAP_LIFT = 0.35;
	public static final int CLAP_SLOW_TICKS = 40;
	/** The palms meet this many ticks into the pose. */
	public static final int CLAP_HIT = 5;
	public static final int CLAP_COOLDOWN_TICKS = 12 * 20;
	public static final float CLAP_ENERGY = 30f;

	// ------------------------------------------------------------------ walking
	/** A heavy stomp every this many blocks walked: block dust round the foot and a thud. */
	public static final double STOMP_STRIDE = 1.45;

	/** Per-player running state. */
	static final class S {
		int comboStep; // 0 = next is jab 1
		long comboLast = -1000L;
		long comboReadyAt;
		// grab
		int grabbed = -1;
		long grabStart;
		long gDownAt = -1L;
		boolean windup;
		long poundReadyAt;
		int thrown = -1;
		long thrownUntil;
		// cannon
		boolean charging;
		long chargeStart;
		// charge
		int chargeLeft;
		Vec3 chargeDir = Vec3.ZERO;
		final Set<Integer> chargeHit = new HashSet<>();
		// slam: 0 none, 1 rising, 2 diving
		int slamPhase;
		long slamStart;
		Vec3 slamAim;
		long noFallUntil;
		// beam
		boolean beam;
		long beamStart;
		// C
		boolean cHeld;
		long cDownAt;
		boolean cOverloadDone;
		// walking
		double walked;
		Vec3 lastPos;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();
	private static boolean initialized;

	private EraTwoHulkbusterMoves() {
	}

	/** Mod init (IronManEraOne.initialize): the server tick, logout cleanup. */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraTwoHulkbusterMoves::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PLAYERS.remove(handler.getPlayer().getUUID()));
	}

	static void init() {
		IronManEraOne.register(PALM_ID, tapOnly((p, suit, m) -> palmRepulsor(p)));
		IronManEraOne.register(CANNON_ID, (p, suit, m, pressed) -> cannonKey(p, pressed));
		IronManEraOne.register(COMBO_ID, (p, suit, m, pressed) -> gKey(p, pressed));
		IronManEraOne.register(GRAB_ID, (p, suit, m, pressed) -> pressed ? grabPress(p) : gKey(p, false));
		IronManEraOne.register(POUND_ID, tapOnly((p, suit, m) -> groundPound(p)));
		IronManEraOne.register(MISSILES_ID, tapOnly((p, suit, m) -> missileSwarm(p)));
		IronManEraOne.register(CHARGE_ID, tapOnly((p, suit, m) -> thrusterCharge(p)));
		IronManEraOne.register(SLAM_ID, tapOnly((p, suit, m) -> thrusterSlam(p)));
		IronManEraOne.register(UPLINK_ID, tapOnly((p, suit, m) -> veronicaUplink(p)));
		IronManEraOne.register(BRACE_ID, tapOnly((p, suit, m) -> hydraulicBrace(p)));
		IronManEraOne.register(C_ID, EraTwoHulkbusterMoves::cKey);
		// the beam's / overload's own ids stay loadable (stale cooldowns / bindings): they are the halves of C
		EraOneMk3Moves.tap(BEAM_ID, (p, suit, m) -> tryMegaBeam(p, suit));
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	private static IronManEraOne.Handler tapOnly(EraOneMk3Moves.TapMove move) {
		return (p, suit, m, pressed) -> pressed && move.fire(p, suit, m);
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		PLAYERS.clear();
	}

	static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static S peek(Player p) {
		return p == null ? null : PLAYERS.get(p.getUUID());
	}

	static IronManSuit hb() {
		return IronManSuits.byId(SUIT);
	}

	/** Wearing the whole Hulkbuster (either side). */
	public static boolean wearing(Player p) {
		return HulkbusterParts.wearing(p);
	}

	static boolean working(ServerPlayer p) {
		return wearing(p) && p.isAlive() && !IronManIntegrity.disabled(p, SUIT) && !IronManEnergy.brownedOut(p, SUIT);
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hbm." + key, args), true);
	}

	private static boolean cooledDown(ServerPlayer p, String key) {
		if (TonyStark.abilityReady(p, SUIT, key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(java.util.Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, SUIT, key) / 20.0f)), true);
		return false;
	}

	private static void cooldown(ServerPlayer p, String key, int ticks) {
		TonyStark.triggerCooldown(p, SUIT, key, ticks);
	}

	private static Vec3 flatLook(ServerPlayer p) {
		Vec3 l = p.getLookAngle().multiply(1, 0, 1);
		return l.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : l.normalize();
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		Vec3 look = p.getLookAngle();
		// a missing helmet: no lock-on, and the aim wanders
		Vec3 d = HulkbusterParts.helmetWorks(p) ? IronManTargeting.aim(p, from, look, range) : HulkbusterParts.beamWobble(p, look);
		return d.normalize();
	}

	private static void deadFist(ServerPlayer p, boolean left) {
		Vec3 c = RepulsorArm.palm(p, left);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 10, 0.15, 0.15, 0.15, 0.15);
		level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 4, 0.1, 0.1, 0.1, 0.02);
		EraOneMk34Access.soundAt(level, c, SoundEvents.CHAIN_BREAK, 0.7f, 0.6f);
	}

	/** The side a one-sided blow comes from: {@code wantLeft} if that arm is there, else the other one; null with no arms. */
	public static Boolean side(ServerPlayer p, boolean wantLeft) {
		boolean l = HulkbusterParts.armWorks(p, false), r = HulkbusterParts.armWorks(p, true);
		if (wantLeft ? l : r) {
			return wantLeft;
		}
		if (wantLeft ? r : l) {
			return !wantLeft;
		}
		return null;
	}

	// ================================================================== R

	/** R: a heavy blast from the next palm in turn ({@link RepulsorArm}); a missing arm's turn goes to the other palm. */
	static boolean palmRepulsor(ServerPlayer p) {
		Boolean left = side(p, RepulsorArm.pick(p));
		if (left == null) {
			return false;
		}
		final boolean l = left;
		EraOneMk34Access.pose(p, l ? IronManAbilityFx.HBM_PALM_L : IronManAbilityFx.HBM_PALM_R, IronManAbilityFx.HBM_PALM_TICKS);
		IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.4f, 0.7f);
		EraOneMk34Access.later(p, PALM_FIRE_DELAY, w -> {
			if (wearing(w)) {
				palmShot(w, l);
			}
		});
		return true;
	}

	/** The Palm Repulsor's blast from that palm (public for the tests: lands it now). Returns what it hit first, or null. */
	public static LivingEntity palmShot(ServerPlayer p, boolean left) {
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = aim(p, from, PALM_RANGE);
		List<LivingEntity> hits = EraOneMk34Access.beam(p, from, dir, PALM_RANGE, PALM_WIDTH, false, EraOneMk34Access.BEAM_PALM_CANNON, PALM_DAMAGE,
				PALM_KNOCK);
		LivingEntity first = hits.isEmpty() ? null : hits.get(0);
		Vec3 end = first != null ? EraOneMk34Access.centre(first) : from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, PALM_RANGE)));
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 10, 0.2, 0.2, 0.2, 0.12);
		level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.1f, 0.6f);
		return first;
	}

	// ================================================================== Shift+R

	/** Shift+R (HOLD): the press starts the charge; the release after 1 s fires (the router pays + starts the cooldown then). */
	private static boolean cannonKey(ServerPlayer p, boolean pressed) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (pressed) {
			if (HulkbusterParts.arms(p) == 0) {
				return false;
			}
			s.charging = true;
			s.chargeStart = now;
			IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 1.2f, 0.5f);
			return false;
		}
		if (!s.charging) {
			return false;
		}
		s.charging = false;
		if (now - s.chargeStart < CANNON_CHARGE_TICKS) {
			EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.4f); // let go too early: it fizzles, free
			return false;
		}
		return palmCannon(p);
	}

	/** The Palm Cannon blast (public for the tests: fires now). One huge piercing blast between both palms (one palm x0.6). */
	public static boolean palmCannon(ServerPlayer p) {
		float k = HulkbusterParts.twoFistFactor(p);
		if (k <= 0f) {
			return false;
		}
		Vec3 from = EraOneMk34Access.chest(p).add(p.getLookAngle().scale(1.2 * p.getScale())).add(0, -0.15 * p.getScale(), 0);
		Vec3 dir = aim(p, from, CANNON_RANGE);
		List<LivingEntity> hits = EraOneMk34Access.beam(p, from, dir, CANNON_RANGE, CANNON_WIDTH, true, EraOneMk34Access.BEAM_PALM_CANNON,
				CANNON_DAMAGE * k, CANNON_KNOCK);
		double len = EraOneMk34Access.wallDistance(p, from, dir, CANNON_RANGE);
		Vec3 end = from.add(dir.scale(len));
		for (LivingEntity e : EraOneMk34Access.around(p, end, CANNON_SPLASH_RADIUS)) {
			if (!hits.contains(e)) {
				EraOneMk34Access.hit(p, e, CANNON_SPLASH_DAMAGE * k);
				EraOneMk34Access.shove(e, end, 0.8, 0.3);
			}
		}
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 20, 0.3, 0.3, 0.3, 0.2);
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_CANNON_FIRE, IronManAbilityFx.HBM_CANNON_FIRE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.8f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.8f);
		Vec3 back = flatLook(p).scale(-CANNON_RECOIL);
		p.setDeltaMovement(p.getDeltaMovement().add(back));
		p.hurtMarked = true;
		return true;
	}

	private static void tickCannon(ServerPlayer p, S s, long now) {
		long held = now - s.chargeStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.HBM_CANNON_CHARGE);
		if (held % 3 == 0) {
			for (boolean left : new boolean[] { false, true }) {
				if (HulkbusterParts.armWorks(p, !left)) {
					Vec3 c = RepulsorArm.palm(p, left);
					EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 8), 0.1, 0.1, 0.1,
							0.06);
				}
			}
		}
		if (held == CANNON_CHARGE_TICKS) {
			IronManSounds.play(p, IronManSounds.REPULSOR_READY, 1.0f, 0.6f);
		}
		if (held >= CANNON_MAX_HOLD_TICKS) {
			s.charging = false; // held too long: it fires by itself (cooldown / energy charged here)
			IronManSuit suit = hb();
			if (palmCannon(p) && suit != null) {
				cooldown(p, CANNON_ID, CANNON_COOLDOWN_TICKS);
				IronManEraOne.payAmount(p, suit, CANNON_ENERGY);
			}
		}
	}

	// ================================================================== G

	/**
	 * G (a HOLD key): with nothing held, each press is the next blow of the combo (jab, jab, hammer). Holding a mob, the press
	 * starts timing: let go quickly = a pound into the ground; hold {@link #THROW_HOLD_TICKS} = the wind-up, the release throws.
	 * Returns true only for a combo blow (the router pays its energy).
	 */
	private static boolean gKey(ServerPlayer p, boolean pressed) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (holding(p, s)) {
			if (pressed) {
				s.gDownAt = now;
				return false;
			}
			if (s.gDownAt < 0L) {
				return false;
			}
			long held = now - s.gDownAt;
			s.gDownAt = -1L;
			if (held >= THROW_HOLD_TICKS || s.windup) {
				throwHeld(p, s);
			} else {
				pound(p, s);
			}
			return false;
		}
		s.gDownAt = -1L;
		return pressed && comboStrike(p, s, now);
	}

	private static boolean comboStrike(ServerPlayer p, S s, long now) {
		if (now < s.comboReadyAt) {
			return false;
		}
		if (now - s.comboLast > COMBO_WINDOW_TICKS) {
			s.comboStep = 0;
		}
		int step = s.comboStep;
		if (step < 2) {
			Boolean left = side(p, step == 1);
			if (left == null) {
				return false;
			}
			boolean l = left;
			EraOneMk34Access.pose(p, l ? IronManAbilityFx.HBM_JAB_L : IronManAbilityFx.HBM_JAB_R, IronManAbilityFx.HBM_JAB_TICKS);
			IronManSounds.play(p, IronManSounds.SERVO, 0.8f, 0.8f);
			EraOneMk34Access.later(p, JAB_HIT, w -> {
				if (wearing(w)) {
					jab(w, l);
				}
			});
			s.comboReadyAt = now + JAB_RECOVER_TICKS;
		} else {
			float k = HulkbusterParts.twoFistFactor(p);
			if (k <= 0f) {
				return false;
			}
			EraOneMk34Access.pose(p, IronManAbilityFx.HBM_HAMMER, IronManAbilityFx.HBM_HAMMER_TICKS);
			IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.6f);
			EraOneMk34Access.later(p, HAMMER_HIT, w -> {
				if (wearing(w)) {
					hammer(w, k);
				}
			});
			s.comboReadyAt = now + HAMMER_RECOVER_TICKS;
		}
		s.comboStep = (step + 1) % 3;
		s.comboLast = now;
		return true;
	}

	/** A jab from that fist (public for the tests). Returns how many it hit. */
	public static int jab(ServerPlayer p, boolean left) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, JAB_REACH * p.getScale() / 1.45, JAB_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, JAB_DAMAGE)) {
				n++;
			}
			EraOneMk34Access.shove(e, p.position(), JAB_KNOCK, 0.15);
		}
		Vec3 fist = RepulsorArm.palm(p, left).add(look.scale(0.8));
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.CRIT, fist.x, fist.y, fist.z, 8, 0.25, 0.25, 0.25, 0.1);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.1f, 0.8f);
		return n;
	}

	/** The overhead hammer-fist: everything within {@link #HAMMER_RADIUS} of the impact, knocked down. Public for the tests. */
	public static int hammer(ServerPlayer p, float factor) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(flatLook(p).scale(HAMMER_REACH * 0.6)).add(0, 1.0, 0));
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), HAMMER_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, HAMMER_DAMAGE * factor)) {
				n++;
			}
			knockDown(e);
		}
		EraOneMk34Access.groundRing(level, at, 1.5, 14);
		EraOneMk34Access.groundRing(level, at, 3.0, 22);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 0.6f, 0.7f);
		return n;
	}

	/** Knocked down: slammed into the ground and slowed to a crawl for {@link #KNOCKDOWN_TICKS}. */
	static void knockDown(LivingEntity e) {
		e.setDeltaMovement(e.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -0.6, 0));
		e.hurtMarked = true;
		e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, KNOCKDOWN_TICKS, 3,
				false, false));
		if (e instanceof Mob m) {
			EraOneMk34Access.stun(m, KNOCKDOWN_TICKS);
		}
	}

	// ================================================================== Shift+G

	private static boolean holding(ServerPlayer p, S s) {
		return s.grabbed >= 0 && p.level().getEntity(s.grabbed) instanceof LivingEntity t && t.isAlive();
	}

	/** Shift+G press: seize the mob in front in the free hand (right first). Bosses can't be lifted. */
	static boolean grabPress(ServerPlayer p) {
		S s = state(p);
		if (holding(p, s)) {
			s.gDownAt = p.level().getGameTime(); // Shift+G while holding = the same as G
			return false;
		}
		if (!TonyStark.abilityReady(p, SUIT, GRAB_ID)) {
			cooledDown(p, GRAB_ID);
			return false;
		}
		Boolean left = side(p, false);
		if (left == null) {
			return false;
		}
		double reach = GRAB_REACH * p.getScale() / 1.45;
		LivingEntity t = EraOneMk34Access.target(p, reach);
		if (t == null) {
			// the suit's eyes are over a normal mob's head: take the nearest thing in front at chest height
			List<LivingEntity> in = EraOneMk34Access.cone(p, EraOneMk34Access.chest(p), flatLook(p), reach, GRAB_HALF_ANGLE);
			t = in.isEmpty() ? null : in.get(0);
		}
		if (t == null) {
			say(p, "no_target");
			return false;
		}
		if (com.projecthero.mod.blackpanther.BlackPantherCombat.isBoss(t)) {
			say(p, "too_big");
			return false;
		}
		s.grabbed = t.getId();
		s.grabStart = p.level().getGameTime();
		s.gDownAt = -1L;
		s.windup = false;
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_GRAB, GRAB_SEIZE + 4);
		IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.7f);
		cooldown(p, GRAB_ID, GRAB_COOLDOWN_TICKS);
		return true;
	}

	/** Where the held mob is: the hand up beside the shoulder. */
	private static Vec3 hand(ServerPlayer p) {
		Vec3 look = flatLook(p);
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		double s = p.getScale();
		boolean left = !HulkbusterParts.armWorks(p, true);
		return p.position().add(0, 1.55 * s, 0).add(look.scale(0.9 * s)).add(right.scale((left ? -0.75 : 0.75) * s));
	}

	private static void tickGrab(ServerPlayer p, S s, long now) {
		Entity raw = p.level().getEntity(s.grabbed);
		if (!(raw instanceof LivingEntity t) || !t.isAlive() || t.distanceToSqr(p) > 16 * 16 || HulkbusterParts.arms(p) == 0) {
			s.grabbed = -1;
			s.windup = false;
			return;
		}
		long age = now - s.grabStart;
		if (age >= GRAB_MAX_TICKS) {
			release(t, Vec3.ZERO);
			s.grabbed = -1;
			s.windup = false;
			return;
		}
		if (age < GRAB_SEIZE) {
			t.setDeltaMovement(t.getDeltaMovement().multiply(0.2, 1, 0.2));
			t.hurtMarked = true;
			return;
		}
		Vec3 h = hand(p);
		t.teleportTo(h.x, h.y - t.getBbHeight() * 0.5, h.z);
		t.setDeltaMovement(Vec3.ZERO);
		t.resetFallDistance();
		if (t instanceof Mob m) {
			m.getNavigation().stop();
		}
		if (age == GRAB_SEIZE) {
			IronManSounds.play(p, IronManSounds.CLAMP, 1.2f, 0.7f);
		}
		if (s.gDownAt >= 0L && now - s.gDownAt >= THROW_HOLD_TICKS && !s.windup) {
			s.windup = true;
			IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.5f);
		}
		if (s.windup) {
			IronManAbilityFx.hold(p, IronManAbilityFx.HBM_THROW_WINDUP);
		} else if (now >= s.poundReadyAt && age > GRAB_SEIZE + 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.HBM_GRAB_HOLD);
		}
	}

	/** A pound: the held mob driven into the ground (public for the tests). */
	public static boolean pound(ServerPlayer p) {
		S s = state(p);
		return holding(p, s) && pound(p, s);
	}

	private static boolean pound(ServerPlayer p, S s) {
		long now = p.level().getGameTime();
		if (now < s.poundReadyAt) {
			return false;
		}
		s.poundReadyAt = now + POUND_RECOVER_TICKS;
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_POUND, IronManAbilityFx.HBM_POUND_TICKS);
		final int id = s.grabbed;
		EraOneMk34Access.later(p, POUND_HIT, w -> {
			if (!(w.level().getEntity(id) instanceof LivingEntity t) || !t.isAlive()) {
				return;
			}
			poundHit(w, t);
		});
		return true;
	}

	/** One pound's impact on {@code t}. Public for the tests. */
	public static void poundHit(ServerPlayer p, LivingEntity t) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(flatLook(p).scale(1.4)).add(0, 1.0, 0));
		t.teleportTo(at.x, at.y + 0.05, at.z);
		EraOneMk34Access.hit(p, t, POUND_DAMAGE);
		EraOneMk34Access.groundRing(level, at, 1.4, 12);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.3, at.z, 14, 0.4, 0.2, 0.4, 0.2);
		EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
	}

	private static void throwHeld(ServerPlayer p, S s) {
		Entity raw = p.level().getEntity(s.grabbed);
		s.windup = false;
		if (!(raw instanceof LivingEntity t)) {
			s.grabbed = -1;
			return;
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_THROW, IronManAbilityFx.HBM_THROW_TICKS);
		IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.9f);
		final int id = s.grabbed;
		s.poundReadyAt = p.level().getGameTime() + THROW_RELEASE + 2; // keeps the hold until the release frame
		EraOneMk34Access.later(p, THROW_RELEASE, w -> {
			S st = state(w);
			if (st.grabbed == id && w.level().getEntity(id) instanceof LivingEntity tt && tt.isAlive()) {
				throwNow(w, tt);
			}
		});
	}

	/** The throw: along the look at {@link #THROW_SPEED} (public for the tests). It hurts again when it smacks into something. */
	public static void throwNow(ServerPlayer p, LivingEntity t) {
		S s = state(p);
		Vec3 dir = aim(p, p.getEyePosition(), 40.0);
		EraOneMk34Access.hit(p, t, THROW_DAMAGE); // the hit first: its knockback must not cancel the throw
		release(t, dir.scale(THROW_SPEED).add(0, 0.35, 0));
		s.grabbed = -1;
		s.thrown = t.getId();
		s.thrownUntil = p.level().getGameTime() + 40;
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.6f);
	}

	private static void release(LivingEntity t, Vec3 velocity) {
		t.setDeltaMovement(velocity);
		t.hurtMarked = true;
		t.hasImpulse = true;
	}

	private static void tickThrown(ServerPlayer p, S s, long now) {
		Entity raw = p.level().getEntity(s.thrown);
		if (!(raw instanceof LivingEntity t) || !t.isAlive() || now > s.thrownUntil) {
			s.thrown = -1;
			return;
		}
		if (t.horizontalCollision || t.onGround() && now > s.thrownUntil - 34) {
			s.thrown = -1;
			EraOneMk34Access.hit(p, t, THROW_IMPACT_DAMAGE);
			ServerLevel level = EraOneMk34Access.level(p);
			EraOneMk34Access.groundRing(level, t.position(), 1.2, 10);
			EraOneMk34Access.soundAt(level, t.position(), SoundEvents.ANVIL_LAND, 0.8f, 0.8f);
		}
	}

	/** Gametests / HUD: the id of the mob in the hand, or -1. */
	public static int held(ServerPlayer p) {
		S s = peek(p);
		return s == null || !holding(p, s) ? -1 : s.grabbed;
	}

	// ================================================================== Z

	/** Z: both fists into the ground -- {@link #GROUND_POUND_DAMAGE} to everything within {@link #GROUND_POUND_RADIUS}, knocked up. */
	static boolean groundPound(ServerPlayer p) {
		float k = HulkbusterParts.twoFistFactor(p);
		if (k <= 0f) {
			return false;
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_GROUND_POUND, IronManAbilityFx.HBM_GROUND_POUND_TICKS);
		IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.55f);
		EraOneMk34Access.later(p, GROUND_POUND_HIT, w -> {
			if (wearing(w)) {
				groundPoundHit(w, k);
			}
		});
		return true;
	}

	/** The Ground Pound's shockwave now (public for the tests). Returns how many it hit. */
	public static int groundPoundHit(ServerPlayer p, float factor) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.groundAt(p, p.position().add(0, 1.0, 0));
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), GROUND_POUND_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, GROUND_POUND_DAMAGE * factor)) {
				n++;
			}
			Vec3 away = e.position().subtract(c).multiply(1, 0, 1);
			away = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize().scale(GROUND_POUND_SHOVE);
			e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0, 0.3).add(away).add(0, GROUND_POUND_LIFT, 0));
			e.hurtMarked = true;
		}
		shockwaveFx(level, c, GROUND_POUND_RADIUS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 1.0f, 0.4f);
		return n;
	}

	private static void shockwaveFx(ServerLevel level, Vec3 c, double radius) {
		for (double r = 1.5; r <= radius + 0.01; r += 1.5) {
			EraOneMk34Access.groundRing(level, c, r, (int) (8 + r * 5));
		}
		BlockState st = level.getBlockState(BlockPos.containing(c).below());
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), c.x, c.y + 0.1, c.z, 40, radius * 0.4, 0.1, radius * 0.4, 0.15);
		}
	}

	// ================================================================== Shift+C

	/** Shift+C (a tap -- a hold climbs out, {@link SentryShiftC}): the Palm Shockwave. Needs both arms. */
	public static boolean palmShockwave(ServerPlayer p) {
		if (!working(p)) {
			return false;
		}
		String block = HulkbusterParts.blockedBy(CANNON_ID, HulkbusterParts.of(p)); // two palms, like the Palm Cannon
		if (block != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.offline_" + block), true);
			return false;
		}
		if (!cooledDown(p, CLAP_ID)) {
			return false;
		}
		if (IronManEnergy.energy(p, SUIT) < CLAP_ENERGY) {
			return false;
		}
		IronManEnergy.addEnergy(p, SUIT, -CLAP_ENERGY);
		cooldown(p, CLAP_ID, CLAP_COOLDOWN_TICKS);
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_CANNON_FIRE, IronManAbilityFx.HBM_CANNON_FIRE_TICKS);
		IronManSounds.play(p, IronManSounds.SERVO, 1.0f, 0.6f);
		EraOneMk34Access.later(p, CLAP_HIT, w -> {
			if (wearing(w)) {
				palmShockwaveHit(w);
			}
		});
		return true;
	}

	/** The shockwave now: everything in the cone in front takes {@link #CLAP_DAMAGE}, is thrown back and slowed. Public for the tests. */
	public static int palmShockwaveHit(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 dir = flatLook(p);
		Vec3 c = p.position().add(0, 1.6, 0).add(dir.scale(1.2));
		double cos = Math.cos(Math.toRadians(CLAP_HALF_ANGLE));
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, p.position().add(0, 1.0, 0), CLAP_RANGE)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(p.position().add(0, 1.0, 0));
			Vec3 flat = to.multiply(1, 0, 1);
			if (flat.lengthSqr() > 1.0e-4 && flat.normalize().dot(dir) < cos) {
				continue;
			}
			if (EraOneMk34Access.hit(p, e, CLAP_DAMAGE)) {
				n++;
			}
			e.setDeltaMovement(e.getDeltaMovement().multiply(0.2, 0, 0.2).add(dir.scale(CLAP_SHOVE)).add(0, CLAP_LIFT, 0));
			e.hurtMarked = true;
			e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, CLAP_SLOW_TICKS, 1));
		}
		// the clap: a white flash between the palms, a cone of air rolling out
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x + dir.x * 1.5, c.y, c.z + dir.z * 1.5, 1, 0, 0, 0, 0);
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		for (double d = 1.5; d <= CLAP_RANGE; d += 1.25) {
			double half = d * Math.tan(Math.toRadians(CLAP_HALF_ANGLE));
			for (double o = -half; o <= half; o += 0.8) {
				Vec3 at = c.add(dir.scale(d)).add(side.scale(o)).add(0, -0.6, 0);
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 1, 0.05, 0.25, 0.05, 0.02);
			}
		}
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.4f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.6f);
		return n;
	}

	// ================================================================== Shift+Z

	/** Shift+Z: {@link #MISSILE_COUNT} mini-missiles leave the shoulder pods and rain over the aimed area. */
	static boolean missileSwarm(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = aim(p, eye, MISSILE_RANGE);
		Vec3 area = eye.add(dir.scale(EraOneMk34Access.wallDistance(p, eye, dir, MISSILE_RANGE)));
		area = EraOneMk34Access.groundAt(p, area.add(0, 1.0, 0));
		final Vec3 centre = area;
		double spread = MISSILE_AREA_RADIUS * (HulkbusterParts.helmetWorks(p) ? 1.0 : MISSILE_AREA_NO_LOCK);
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_MISSILES, IronManAbilityFx.HBM_MISSILES_TICKS);
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 0.8f, 0.8f);
		for (int i = 0; i < MISSILE_COUNT; i++) {
			final int k = i;
			double a = k * 2.399963 + p.getRandom().nextDouble() * 0.4; // golden-angle spiral over the area
			double r = spread * Math.sqrt((k + 0.5) / MISSILE_COUNT);
			final Vec3 spot = EraOneMk34Access.groundAt(p, centre.add(Math.cos(a) * r, 1.0, Math.sin(a) * r));
			EraOneMk34Access.later(p, MISSILE_FIRST + k * MISSILE_GAP, w -> {
				if (wearing(w)) {
					launchMini(w, k % 2);
				}
			});
			EraOneMk34Access.later(p, MISSILE_FIRST + k * MISSILE_GAP + MISSILE_CLIMB_TICKS, w -> dropWarhead(w, spot));
		}
		return true;
	}

	/** The climb out of a pod: a short-lived harmless missile straight up (the look). */
	private static void launchMini(ServerPlayer p, int pod) {
		Vec3 from = EraOneMk34Access.shoulder(p, pod).add(0, 0.4 * p.getScale(), 0);
		IronManMissileEntity m = EraOneMk34Access.missile(p, from, new Vec3(0, 1, 0), 1.2, 0f, 0f, 0f).withoutTerrain();
		EraOneMk34Access.spawn(p, m);
		EraOneMk34Access.later(p, MISSILE_CLIMB_TICKS - 1, w -> m.discard());
		EraOneMk34Access.sound(p, IronManSounds.ROCKET_LAUNCH, 0.5f, 1.3f);
	}

	/** A warhead falling onto {@code spot} (public for the tests). */
	public static IronManMissileEntity dropWarhead(ServerPlayer p, Vec3 spot) {
		Vec3 from = spot.add((p.getRandom().nextDouble() - 0.5) * 1.5, MISSILE_DROP_HEIGHT, (p.getRandom().nextDouble() - 0.5) * 1.5);
		Vec3 dir = spot.subtract(from).normalize();
		IronManMissileEntity m = EraOneMk34Access.missile(p, from, dir, MISSILE_DROP_SPEED, MISSILE_DAMAGE, MISSILE_SPLASH_DAMAGE, MISSILE_SPLASH_RADIUS)
				.withExactBlast().withoutTerrain();
		EraOneMk34Access.spawn(p, m);
		return m;
	}

	// ================================================================== X

	/** X: a boot-jet ram along the ground for {@link #CHARGE_TICKS}; everything in the way takes the hit and is thrown aside. */
	static boolean thrusterCharge(ServerPlayer p) {
		S s = state(p);
		s.chargeLeft = CHARGE_TICKS;
		s.chargeDir = flatLook(p);
		s.chargeHit.clear();
		EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 1.4f, 0.6f);
		return true;
	}

	private static void tickCharge(ServerPlayer p, S s) {
		s.chargeLeft--;
		IronManAbilityFx.hold(p, IronManAbilityFx.HBM_CHARGE);
		Vec3 v = s.chargeDir.scale(CHARGE_SPEED);
		p.setDeltaMovement(v.x, Math.min(p.getDeltaMovement().y, 0.0), v.z);
		p.hurtMarked = true;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 feet = p.position();
		level.sendParticles(ParticleTypes.FLAME, feet.x, feet.y + 0.2, feet.z, 4, 0.3, 0.05, 0.3, 0.02);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, feet.x, feet.y + 0.3, feet.z, 2, 0.3, 0.1, 0.3, 0.01);
		Vec3 front = feet.add(s.chargeDir.scale(1.2)).add(0, p.getBbHeight() * 0.45, 0);
		for (LivingEntity e : EraOneMk34Access.around(p, front, CHARGE_HIT_RADIUS)) {
			if (s.chargeHit.add(e.getId())) {
				EraOneMk34Access.hit(p, e, CHARGE_DAMAGE);
				Vec3 side = EraOneMk34Access.rightOf(p, s.chargeDir).scale(e.position().subtract(feet).dot(EraOneMk34Access.rightOf(p, s.chargeDir)) >= 0 ? 0.6 : -0.6);
				e.setDeltaMovement(s.chargeDir.scale(CHARGE_KNOCK).add(side).add(0, 0.5, 0));
				e.hurtMarked = true;
				EraOneMk34Access.soundAt(level, front, SoundEvents.ANVIL_LAND, 0.7f, 0.7f);
			}
		}
	}

	/** Gametests: run the whole charge now. Returns how many it hit. */
	public static int chargeForTests(ServerPlayer p) {
		S s = state(p);
		thrusterCharge(p);
		while (s.chargeLeft > 0) {
			tickCharge(p, s);
			p.setPos(p.position().add(s.chargeDir.scale(CHARGE_SPEED)));
		}
		return s.chargeHit.size();
	}

	// ================================================================== Shift+X

	/** Shift+X: rocket up for {@link #SLAM_RISE_TICKS}, then crash down at the aimed spot. */
	static boolean thrusterSlam(ServerPlayer p) {
		S s = state(p);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = aim(p, eye, SLAM_AIM_RANGE);
		Vec3 aimPt = eye.add(dir.scale(EraOneMk34Access.wallDistance(p, eye, dir, SLAM_AIM_RANGE)));
		s.slamAim = EraOneMk34Access.groundAt(p, aimPt.add(0, 1.0, 0));
		s.slamPhase = 1;
		s.slamStart = p.level().getGameTime();
		if (com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
			com.projecthero.mod.ironman.IronManFlight.setFlying(p, false);
		}
		EraOneMk34Access.launch(p, new Vec3(0, SLAM_RISE, 0));
		EraOneMk34Access.sound(p, IronManSounds.ROCKET_LAUNCH, 1.4f, 0.6f);
		s.noFallUntil = p.level().getGameTime() + 100;
		return true;
	}

	private static void tickSlam(ServerPlayer p, S s, long now) {
		long age = now - s.slamStart;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 feet = p.position();
		level.sendParticles(ParticleTypes.FLAME, feet.x, feet.y, feet.z, 3, 0.2, 0.05, 0.2, 0.02);
		if (s.slamPhase == 1) {
			IronManAbilityFx.hold(p, IronManAbilityFx.HBM_SLAM_RISE);
			if (age >= SLAM_RISE_TICKS) {
				s.slamPhase = 2;
				s.slamStart = now;
				EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 1.4f, 0.5f);
			}
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.HBM_SLAM_DIVE);
		Vec3 to = s.slamAim.subtract(feet);
		Vec3 v = to.lengthSqr() < 1.0e-4 ? new Vec3(0, -1, 0) : to.normalize();
		if (v.y > -0.35) {
			v = new Vec3(v.x, -0.35, v.z).normalize(); // always coming down
		}
		p.setDeltaMovement(v.scale(SLAM_SPEED));
		p.hurtMarked = true;
		if (p.onGround() && age > 1 || to.lengthSqr() < 1.0 || age > SLAM_MAX_DIVE_TICKS) {
			s.slamPhase = 0;
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			slamLanding(p);
		}
	}

	/** The Thruster Slam's impact where {@code p} stands (public for the tests). Returns how many it hit. */
	public static int slamLanding(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.groundAt(p, p.position().add(0, 1.0, 0));
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), SLAM_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, SLAM_DAMAGE)) {
				n++;
			}
			EraOneMk34Access.shove(e, c, 1.2, SLAM_LIFT);
		}
		shockwaveFx(level, c, SLAM_RADIUS);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 1.2f, 0.35f);
		if (com.projecthero.mod.hero.power.AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			com.projecthero.mod.ironman.ability.IronManBlockBreak.breakCluster(level, p, BlockPos.containing(c).below(), SLAM_CRATER_RADIUS);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_SLAM_LAND, IronManAbilityFx.HBM_SLAM_LAND_TICKS);
		return n;
	}

	/** Gametests / HUD: 0 none, 1 rising, 2 diving. */
	public static int slamPhase(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0 : s.slamPhase;
	}

	// ================================================================== V

	/**
	 * V: the Veronica Uplink -- the most damaged part blows off (a swap: the chest too, without shutting the suit down) and a pod
	 * brings a new one (a pod charge). Refused, free, with nothing damaged, no charge left or a pod already coming.
	 */
	static boolean veronicaUplink(ServerPlayer p) {
		// v0.17.7 (user): one pod replaces ONE destroyed piece (a random one if several). The old piece is ejected 2.5 s after the call --
		// always, even if the pod is shot down -- and the new one leaves the pod at 5 s.
		int piece = HulkbusterParts.randomDestroyed(p);
		if (piece < 0) {
			say(p, "nothing_to_swap");
			return false;
		}
		if (com.projecthero.mod.ironman.entity.HulkbusterPodEntity.activePart(p) != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.busy"), true);
			return false;
		}
		if (com.projecthero.mod.ironman.entity.HulkbusterPodEntity.callPart(p, piece) == null) {
			return false;
		}
		EraOneMk34Access.later(p, com.projecthero.mod.ironman.HulkbusterCallSchedule.EJECT_AT, w -> HulkbusterParts.ejectPiece(w, piece));
		return true;
	}

	// ================================================================== Shift+V

	/** Shift+V: the Hydraulic Brace -- 70% less damage for 5 s and no knockback (the shared brace in {@code IronManComicState}). */
	static boolean hydraulicBrace(ServerPlayer p) {
		IronManComicState.startBrace(p, BRACE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.CLAMP, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.5f);
		say(p, "brace");
		return true;
	}

	private static void tickBraceKnockback(ServerPlayer p) {
		AttributeInstance kb = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kb == null) {
			return;
		}
		boolean braced = IronManComicState.braced(p) && wearing(p);
		AttributeModifier cur = kb.getModifier(BRACE_KNOCKBACK_ID);
		if (braced && cur == null) {
			kb.addTransientModifier(new AttributeModifier(BRACE_KNOCKBACK_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
		} else if (!braced && cur != null) {
			kb.removeModifier(BRACE_KNOCKBACK_ID);
		}
	}

	// ================================================================== C

	/** C (HOLD): a tap is the Mega-Beam, a 1 s hold the Reactor Overload. Both check and pay their own. */
	private static boolean cKey(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		S s = state(p);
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
		if (!s.cOverloadDone) {
			if (now - s.cDownAt >= OVERLOAD_HOLD_TICKS) {
				tryOverload(p, suit);
			} else {
				tryMegaBeam(p, suit);
			}
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, S s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.HBM_OVERLOAD);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 1 + (int) (held / 6), 0.2, 0.2, 0.2, 0.04);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.35f, 0.7f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, hb());
		}
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !cooledDown(p, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(C_ID));
		cooldown(p, OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** The C tap: the Chest Mega-Beam (its own cooldown and energy). */
	static boolean tryMegaBeam(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !working(p)) {
			return false;
		}
		String block = HulkbusterParts.blockedBy(C_ID, HulkbusterParts.of(p));
		if (block != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.offline_" + block), true);
			return false;
		}
		S s = state(p);
		if (s.beam || !cooledDown(p, BEAM_ID) || !IronManEraOne.canPayAmount(p, suit, BEAM_ENERGY)) {
			return false;
		}
		s.beam = true;
		s.beamStart = p.level().getGameTime();
		EraOneMk34Access.pose(p, IronManAbilityFx.HBM_MEGA_BEAM, IronManAbilityFx.HBM_MEGA_BEAM_TICKS);
		IronManSounds.play(p, IronManSounds.UNIBEAM_CHARGE, 1.4f, 0.5f);
		cooldown(p, BEAM_ID, BEAM_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, BEAM_ENERGY);
		return true;
	}

	/** The sweep at beam tick {@code t} (0 at {@link #BEAM_START}): degrees to the right, +35 -> -35 -> 0. */
	public static float sweep(float t) {
		float u = Mth.clamp(t / (BEAM_END - BEAM_START), 0f, 1f);
		if (u < 0.5f) {
			float k = u / 0.5f;
			k = k * k * (3f - 2f * k);
			return BEAM_SWEEP_DEG * (1f - 2f * k);
		}
		float k = (u - 0.5f) / 0.5f;
		k = k * k * (3f - 2f * k);
		return -BEAM_SWEEP_DEG * (1f - k);
	}

	private static Vec3 beamDir(ServerPlayer p, long t) {
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 base = aim(p, from, BEAM_RANGE);
		return base.yRot((float) Math.toRadians(-sweep(t))).normalize();
	}

	private static void tickBeam(ServerPlayer p, S s, long now) {
		long age = now - s.beamStart;
		Vec3 from = EraOneMk34Access.chest(p).add(0, -0.1, 0);
		if (age >= BEAM_START && com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			s.beamStart++; // locked in a clash: no damage, the timer waits (the clash draws and settles it)
			com.projecthero.mod.beamclash.BeamClash.report(p, from, beamDir(p, age - BEAM_START), BEAM_RANGE, BEAM_CLASH_POWER, BEAM_COLOUR);
			return;
		}
		if (age >= BEAM_END) {
			s.beam = false;
			IronManSounds.play(p, IronManSounds.UNIBEAM_END, 1.0f, 0.6f);
			return;
		}
		if (age < BEAM_START) {
			if (age % 3 == 0) {
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 3, 0.2, 0.2, 0.2, 0.05);
			}
			return; // the chest plates are opening
		}
		Vec3 dir = beamDir(p, age - BEAM_START);
		double len = EraOneMk34Access.wallDistance(p, from, dir, BEAM_RANGE);
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, len, BEAM_CLASH_POWER, BEAM_COLOUR);
		if ((age - BEAM_START) % BEAM_PULSE == 0) {
			EraOneMk34Access.beam(p, from, dir, BEAM_RANGE, BEAM_WIDTH, true, EraOneMk34Access.BEAM_MEGA, BEAM_DAMAGE, 0.6);
			if ((age - BEAM_START) % (BEAM_PULSE * 2) == 0) {
				IronManSounds.play(p, IronManSounds.BEAM_CRACKLE, 1.0f, 0.55f);
			}
		} else {
			EraOneMk34Access.broadcastBeam(p, from, from.add(dir.scale(len)), EraOneMk34Access.BEAM_MEGA);
		}
		Vec3 end = from.add(dir.scale(len));
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.3, 0.3, 0.3, 0);
	}

	/** Gametests / HUD: is the Mega-Beam firing (server)? */
	public static boolean beaming(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.beam;
	}

	/** Gametests: C held {@code holdTicks} and let go (true when the overload / beam went off). */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		S s = state(p);
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, hb()) : tryMegaBeam(p, hb());
	}

	/** Gametests: tick the beam {@code ticks} times. */
	public static void beamForTests(ServerPlayer p, int ticks) {
		S s = state(p);
		for (int i = 0; i < ticks && s.beam; i++) {
			s.beamStart--;
			tickBeam(p, s, p.level().getGameTime());
		}
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (wearing(p) && !PLAYERS.containsKey(p.getUUID())) {
				state(p);
			}
		}
		if (PLAYERS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, S>> it = PLAYERS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, S> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			tickPlayer(p, e.getValue());
		}
	}

	static void tickPlayer(ServerPlayer p, S s) {
		long now = p.level().getGameTime();
		tickBraceKnockback(p);
		if (s.noFallUntil > now) {
			p.resetFallDistance();
		}
		if (!wearing(p) || !p.isAlive()) {
			s.charging = false;
			s.chargeLeft = 0;
			s.slamPhase = 0;
			s.beam = false;
			s.cHeld = false;
			if (s.grabbed >= 0 && p.level().getEntity(s.grabbed) instanceof LivingEntity t) {
				release(t, Vec3.ZERO);
			}
			s.grabbed = -1;
			return;
		}
		tickStomp(p, s);
		if (s.thrown >= 0) {
			tickThrown(p, s, now);
		}
		if (!working(p)) {
			s.charging = false;
			s.chargeLeft = 0;
			s.beam = false;
			s.cHeld = false;
			return;
		}
		if (s.charging) {
			tickCannon(p, s, now);
		}
		if (s.grabbed >= 0) {
			tickGrab(p, s, now);
		}
		if (s.chargeLeft > 0) {
			tickCharge(p, s);
		}
		if (s.slamPhase != 0) {
			tickSlam(p, s, now);
		}
		if (s.beam) {
			tickBeam(p, s, now);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
	}

	/** Walking: a stomp every {@link #STOMP_STRIDE} blocks -- dust kicked off the block underfoot and a heavy thud. */
	private static void tickStomp(ServerPlayer p, S s) {
		Vec3 pos = p.position();
		if (s.lastPos == null || !p.onGround() || com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
			s.lastPos = pos;
			return;
		}
		double dx = pos.x - s.lastPos.x, dz = pos.z - s.lastPos.z;
		s.lastPos = pos;
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d > 1.0) {
			return; // a teleport, not a step
		}
		s.walked += d;
		if (s.walked < STOMP_STRIDE) {
			return;
		}
		s.walked -= STOMP_STRIDE;
		ServerLevel level = EraOneMk34Access.level(p);
		BlockPos below = p.blockPosition().below();
		BlockState st = level.getBlockState(below);
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.x, pos.y + 0.05, pos.z, 14, 0.6, 0.02, 0.6, 0.12);
		}
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.IRON_GOLEM_STEP, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 0.55f);
	}

	/** Gametests: one server tick of the moveset for {@code p}. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p, state(p));
	}

	/** Gametests: forget {@code p}'s running state. */
	public static void resetForTests(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
	}

	/** Gametests: fire a move by id as a press, the way the router would (true when it went off). */
	public static boolean pressForTests(ServerPlayer p, String id) {
		IronManComicKit.Move m = IronManComicKit.byId(id);
		return m != null && IronManEraOne.fire(p, hb(), m, true);
	}

	/** Gametests: release a HOLD move's key. */
	public static boolean releaseForTests(ServerPlayer p, String id) {
		IronManComicKit.Move m = IronManComicKit.byId(id);
		return m != null && IronManEraOne.fire(p, hb(), m, false);
	}

	/** Gametests: a list of every move id in key order. */
	public static List<String> ids() {
		List<String> out = new ArrayList<>(List.of(PALM_ID, CANNON_ID, COMBO_ID, GRAB_ID, CHARGE_ID, SLAM_ID, POUND_ID, MISSILES_ID, UPLINK_ID,
				BRACE_ID, C_ID));
		return out;
	}
}
