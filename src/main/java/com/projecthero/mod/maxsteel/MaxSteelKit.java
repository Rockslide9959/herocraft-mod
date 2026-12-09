package com.projecthero.mod.maxsteel;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.maxsteel.data.MaxSteelState;
import com.projecthero.mod.maxsteel.entity.TurboBoltEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * v0.17.7 Max Steel revamp (user: "for his different modes make it a weapon wheel type thing where he can choose different
 * modes"). The modes are picked on the hold-V Turbo Mode wheel; this class is every mode's kit on the other keys.
 * <pre>
 *   R  Turbo Blast in every mode ({@link MaxSteelBlast})
 *   G / Z / C  the mode's three attacks      X  the mode's movement      tap V  the mode's utility
 * </pre>
 * <table>
 *   <tr><th>Mode</th><th>G</th><th>Z</th><th>C</th><th>X</th><th>tap V</th></tr>
 *   <tr><td>Base</td><td>Turbo Combo</td><td>Turbo Uppercut</td><td>Shoulder Bash</td><td>Turbo Leap</td><td>Steel Scan</td></tr>
 *   <tr><td>Strength</td><td>Heavy Punch</td><td>Ground Slam</td><td>Grab &amp; Throw</td><td>Charging Tackle</td><td>Brace</td></tr>
 *   <tr><td>Speed</td><td>Rapid Flurry</td><td>Tornado Spin</td><td>Slide Kick</td><td>Turbo Dash</td><td>Speed Lock</td></tr>
 *   <tr><td>Flight</td><td>Dive Bomb</td><td>Wing Slash</td><td>Bolt Barrage</td><td>Afterburner</td><td>Hover Lock</td></tr>
 *   <tr><td>Stealth</td><td>Backstab</td><td>Silent Takedown</td><td>Decoy</td><td>Shadow Step</td><td>Re-cloak</td></tr>
 *   <tr><td>Cannon</td><td>Arm Cannon (hold)</td><td>Cannon Slam</td><td>Turbo Cannonball (hold)</td><td>Recoil Hop</td><td>Vent</td></tr>
 *   <tr><td>Spike</td><td>Spike Lash</td><td>Grapple Pull</td><td>Pufferfish Burst</td><td>Whip Swing</td><td>Spike Guard</td></tr>
 *   <tr><td>Scuba</td><td>Torpedo Ram</td><td>Sonar Pulse</td><td>Bubble Vortex</td><td>Jet Surge</td><td>Pressure Seal</td></tr>
 * </table>
 * Every number is a placeholder in {@link MaxSteelConfig} (the user sets damage). All effects are blue / cyan (Max Steel stays blue).
 *
 * <p>Per-player scratch state below is keyed by UUID and holds only numbers / vectors (no worlds or entities); it is cleared on
 * cleanup and by {@link #clearSessionState} (server stop, via {@link MaxSteelAbilityManager#clearSessionState}).
 */
public final class MaxSteelKit {
	// ability ids (cooldown keys + HUD / lang names)
	public static final String COMBO = "turbo_combo";
	public static final String UPPERCUT = "turbo_uppercut";
	public static final String BASH = "shoulder_bash";
	public static final String LEAP = "turbo_leap";
	public static final String SCAN = "steel_scan";
	public static final String THROW = "grab_throw";
	public static final String TACKLE = "charging_tackle";
	public static final String BRACE = "brace";
	public static final String FLURRY = "rapid_flurry";
	public static final String TORNADO = "tornado_spin";
	public static final String SLIDE = "slide_kick";
	public static final String SPEED_LOCK = "speed_lock";
	public static final String DIVE = "dive_bomb";
	public static final String WING_SLASH = "wing_slash";
	public static final String BARRAGE = "bolt_barrage";
	public static final String AFTERBURNER = "afterburner";
	public static final String HOVER = "hover_lock";
	public static final String BACKSTAB = "backstab";
	public static final String TAKEDOWN = "silent_takedown";
	public static final String DECOY = "decoy";
	public static final String SHADOW_STEP = "shadow_step";
	public static final String RECLOAK = "recloak";
	public static final String CANNON_SLAM = "cannon_slam";
	public static final String CANNONBALL = "turbo_cannonball";
	public static final String RECOIL_HOP = "recoil_hop";
	public static final String VENT = "vent";
	public static final String LASH = "spike_lash";
	public static final String GRAPPLE = "grapple_pull";
	public static final String BURST = "pufferfish_burst";
	public static final String SWING = "whip_swing";
	public static final String SPIKE_GUARD = "spike_guard";
	public static final String TORPEDO = "torpedo_ram";
	public static final String SONAR = "sonar_pulse";
	public static final String VORTEX = "bubble_vortex";
	public static final String JET_SURGE = "jet_surge";
	public static final String PRESSURE_SEAL = "pressure_seal";

	/** The ability id on each key (G, X, Z, C, V) for a mode -- the HUD boxes and the Guidebook read this. */
	public static String[] moves(MaxSteelMode mode) {
		return switch (mode) {
			case BASE -> new String[] { COMBO, LEAP, UPPERCUT, BASH, SCAN };
			case STRENGTH -> new String[] { MaxSteelStrength.HEAVY_PUNCH, TACKLE, MaxSteelStrength.SLAM, THROW, BRACE };
			case SPEED -> new String[] { FLURRY, MaxSteelSpeed.DASH, TORNADO, SLIDE, SPEED_LOCK };
			case FLIGHT -> new String[] { DIVE, AFTERBURNER, WING_SLASH, BARRAGE, HOVER };
			case STEALTH -> new String[] { BACKSTAB, SHADOW_STEP, TAKEDOWN, DECOY, RECLOAK };
			case CANNON -> new String[] { MaxSteelCannon.ABILITY, RECOIL_HOP, CANNON_SLAM, CANNONBALL, VENT };
			case SPIKE -> new String[] { LASH, SWING, GRAPPLE, BURST, SPIKE_GUARD };
			case SCUBA -> new String[] { TORPEDO, JET_SURGE, SONAR, VORTEX, PRESSURE_SEAL };
		};
	}

	/** Full cooldown length of a move, for the HUD boxes (1 for the toggles / moves without one). */
	public static int cooldownTicks(String id) {
		return switch (id) {
			case COMBO -> MaxSteelConfig.COMBO_FINISHER_COOLDOWN_TICKS;
			case UPPERCUT -> MaxSteelConfig.UPPERCUT_COOLDOWN_TICKS;
			case BASH -> MaxSteelConfig.BASH_COOLDOWN_TICKS;
			case LEAP -> MaxSteelConfig.LEAP_COOLDOWN_TICKS;
			case SCAN -> MaxSteelConfig.SCAN_COOLDOWN_TICKS;
			case MaxSteelStrength.HEAVY_PUNCH -> MaxSteelConfig.HEAVY_PUNCH_COOLDOWN_TICKS;
			case MaxSteelStrength.SLAM -> MaxSteelConfig.STRENGTH_SLAM_COOLDOWN_TICKS;
			case THROW -> MaxSteelConfig.THROW_COOLDOWN_TICKS;
			case TACKLE -> MaxSteelConfig.TACKLE_COOLDOWN_TICKS;
			case BRACE -> MaxSteelConfig.BRACE_COOLDOWN_TICKS;
			case FLURRY -> MaxSteelConfig.FLURRY_COOLDOWN_TICKS;
			case MaxSteelSpeed.DASH -> MaxSteelConfig.TURBO_DASH_COOLDOWN_TICKS;
			case TORNADO -> MaxSteelConfig.TORNADO_COOLDOWN_TICKS;
			case SLIDE -> MaxSteelConfig.SLIDE_COOLDOWN_TICKS;
			case DIVE -> MaxSteelConfig.DIVE_COOLDOWN_TICKS;
			case WING_SLASH -> MaxSteelConfig.WING_SLASH_COOLDOWN_TICKS;
			case BARRAGE -> MaxSteelConfig.BARRAGE_COOLDOWN_TICKS;
			case AFTERBURNER -> MaxSteelConfig.AFTERBURNER_COOLDOWN_TICKS;
			case BACKSTAB -> MaxSteelConfig.BACKSTAB_COOLDOWN_TICKS;
			case TAKEDOWN -> MaxSteelConfig.TAKEDOWN_COOLDOWN_TICKS;
			case DECOY -> MaxSteelConfig.DECOY_COOLDOWN_TICKS;
			case SHADOW_STEP -> MaxSteelConfig.SHADOW_STEP_COOLDOWN_TICKS;
			case MaxSteelStealth.ABILITY -> MaxSteelConfig.STEALTH_COOLDOWN_TICKS;
			case MaxSteelCannon.ABILITY -> MaxSteelConfig.CANNON_COOLDOWN_TICKS;
			case CANNON_SLAM -> MaxSteelConfig.CANNON_SLAM_COOLDOWN_TICKS;
			case CANNONBALL -> MaxSteelConfig.CANNONBALL_COOLDOWN_TICKS;
			case RECOIL_HOP -> MaxSteelConfig.RECOIL_HOP_COOLDOWN_TICKS;
			case VENT -> MaxSteelConfig.VENT_COOLDOWN_TICKS;
			case LASH -> MaxSteelConfig.LASH_COOLDOWN_TICKS;
			case GRAPPLE -> MaxSteelConfig.GRAPPLE_COOLDOWN_TICKS;
			case BURST -> MaxSteelConfig.BURST_COOLDOWN_TICKS;
			case SWING -> MaxSteelConfig.SWING_COOLDOWN_TICKS;
			case SPIKE_GUARD -> MaxSteelConfig.SPIKE_GUARD_COOLDOWN_TICKS;
			case TORPEDO -> MaxSteelConfig.TORPEDO_COOLDOWN_TICKS;
			case SONAR -> MaxSteelConfig.SONAR_COOLDOWN_TICKS;
			case VORTEX -> MaxSteelConfig.VORTEX_COOLDOWN_TICKS;
			case JET_SURGE -> MaxSteelConfig.JET_SURGE_COOLDOWN_TICKS;
			case PRESSURE_SEAL -> MaxSteelConfig.PRESSURE_SEAL_COOLDOWN_TICKS;
			case MaxSteelBlast.ABILITY -> MaxSteelConfig.BLAST_COOLDOWN_TICKS;
			default -> 1;
		};
	}

	/** Index into {@link #moves} for a slot: G 0, X 1, Z 2, C 3, V 4; -1 for R (Turbo Blast) and the rest. */
	public static int moveIndex(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_2 -> 0;
			case SLOT_3 -> 1;
			case SLOT_4 -> 2;
			case SLOT_6 -> 3;
			case SLOT_5 -> 4;
			default -> -1;
		};
	}

	// ---------------------------------------------------------------- per-player scratch
	private static final Map<UUID, Long> COMBO_UNTIL = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> COMBO_STEP = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> BRACE_UNTIL = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> GUARD_UNTIL = new ConcurrentHashMap<>();
	private static final Map<UUID, Boolean> SPEED_LOCKED = new ConcurrentHashMap<>();
	private static final Map<UUID, Boolean> HOVER_LOCKED = new ConcurrentHashMap<>();
	/** Rapid Flurry: hits still to land (the target is re-found in front each hit). */
	private static final Map<UUID, Integer> FLURRY_LEFT = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> BARRAGE_LEFT = new ConcurrentHashMap<>();
	/** Dive Bomb in progress: game time it gives up. */
	private static final Map<UUID, Long> DIVING_UNTIL = new ConcurrentHashMap<>();
	/** Whip Swing anchor + game time it lets go. */
	private static final Map<UUID, Vec3> SWING_ANCHOR = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> SWING_UNTIL = new ConcurrentHashMap<>();
	/** Bubble Vortex centre + game time it ends. */
	private static final Map<UUID, Vec3> VORTEX_AT = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> VORTEX_UNTIL = new ConcurrentHashMap<>();
	/** Turbo Cannonball: charge start (while C held) and flight end + launch charge. */
	private static final Map<UUID, Long> BALL_CHARGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> BALL_FLYING_UNTIL = new ConcurrentHashMap<>();
	private static final Map<UUID, Float> BALL_FRAC = new ConcurrentHashMap<>();
	private static final Map<UUID, Vec3> BALL_DIR = new ConcurrentHashMap<>();

	private MaxSteelKit() {
	}

	public static void clearSessionState() {
		for (Map<UUID, ?> m : allMaps()) {
			m.clear();
		}
	}

	public static void onCleanup(UUID id) {
		for (Map<UUID, ?> m : allMaps()) {
			m.remove(id);
		}
	}

	private static java.util.List<Map<UUID, ?>> allMaps() {
		return java.util.List.of(COMBO_UNTIL, COMBO_STEP, BRACE_UNTIL, GUARD_UNTIL, SPEED_LOCKED, HOVER_LOCKED, FLURRY_LEFT,
				BARRAGE_LEFT, DIVING_UNTIL, SWING_ANCHOR, SWING_UNTIL, VORTEX_AT, VORTEX_UNTIL, BALL_CHARGE, BALL_FLYING_UNTIL,
				BALL_FRAC, BALL_DIR, ARM_PRESSED);
	}

	/** Mode changed (wheel, overload, power down): end the timed / toggled moves that belong to the old mode. */
	public static void onModeChange(ServerPlayer player) {
		UUID id = player.getUUID();
		BRACE_UNTIL.remove(id);
		GUARD_UNTIL.remove(id);
		SPEED_LOCKED.remove(id);
		HOVER_LOCKED.remove(id);
		FLURRY_LEFT.remove(id);
		BARRAGE_LEFT.remove(id);
		DIVING_UNTIL.remove(id);
		SWING_ANCHOR.remove(id);
		SWING_UNTIL.remove(id);
		BALL_CHARGE.remove(id);
		BALL_FLYING_UNTIL.remove(id);
		BALL_FRAC.remove(id);
		BALL_DIR.remove(id);
		MaxSteelVisuals.cannonCharge(player, 0L, 0);
		MaxSteelCannon.cancel(player);
		synchronized (ARM_PRESSED) {
			ARM_PRESSED.remove(id);
		}
	}

	// ---------------------------------------------------------------- queries (damage hooks, HUD, tests)

	public static boolean bracing(ServerPlayer p) {
		return active(BRACE_UNTIL, p);
	}

	public static boolean spikeGuarded(ServerPlayer p) {
		return active(GUARD_UNTIL, p);
	}

	public static boolean speedLocked(ServerPlayer p) {
		return SPEED_LOCKED.containsKey(p.getUUID());
	}

	public static boolean hoverLocked(ServerPlayer p) {
		return HOVER_LOCKED.containsKey(p.getUUID());
	}

	/** In Turbo Cannonball flight: unstoppable, takes no damage. */
	public static boolean cannonballing(ServerPlayer p) {
		return active(BALL_FLYING_UNTIL, p);
	}

	public static boolean chargingCannonball(ServerPlayer p) {
		return BALL_CHARGE.containsKey(p.getUUID());
	}

	public static int comboStep(ServerPlayer p) {
		return active(COMBO_UNTIL, p) ? COMBO_STEP.getOrDefault(p.getUUID(), 0) : 0;
	}

	private static boolean active(Map<UUID, Long> m, ServerPlayer p) {
		Long until = m.get(p.getUUID());
		return until != null && p.level().getGameTime() < until;
	}

	// ---------------------------------------------------------------- key dispatch

	/** G / X / Z / C (press and release). The caller has checked the suit is on and settled. */
	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		MaxSteelMode mode = MaxSteel.mode(p);
		// the two hold moves
		if (mode == MaxSteelMode.CANNON && slot == AbilitySlot.SLOT_2) {
			armCannon(p, pressed);
			return;
		}
		if (mode == MaxSteelMode.CANNON && slot == AbilitySlot.SLOT_6) {
			cannonball(p, pressed);
			return;
		}
		if (!pressed) {
			return;
		}
		switch (mode) {
			case BASE -> {
				switch (slot) {
					case SLOT_2 -> combo(p);
					case SLOT_3 -> leap(p);
					case SLOT_4 -> uppercut(p);
					case SLOT_6 -> bash(p);
					default -> {
					}
				}
			}
			case STRENGTH -> {
				switch (slot) {
					case SLOT_2 -> heavyPunch(p);
					case SLOT_3 -> tackle(p);
					case SLOT_4 -> MaxSteelStrength.slam(p);
					case SLOT_6 -> grabThrow(p);
					default -> {
					}
				}
			}
			case SPEED -> {
				switch (slot) {
					case SLOT_2 -> flurry(p);
					case SLOT_3 -> MaxSteelSpeed.dash(p);
					case SLOT_4 -> tornado(p);
					case SLOT_6 -> slide(p);
					default -> {
					}
				}
			}
			case FLIGHT -> {
				switch (slot) {
					case SLOT_2 -> dive(p);
					case SLOT_3 -> afterburner(p);
					case SLOT_4 -> wingSlash(p);
					case SLOT_6 -> barrage(p);
					default -> {
					}
				}
			}
			case STEALTH -> {
				switch (slot) {
					case SLOT_2 -> backstab(p);
					case SLOT_3 -> shadowStep(p);
					case SLOT_4 -> takedown(p);
					case SLOT_6 -> decoy(p);
					default -> {
					}
				}
			}
			case CANNON -> {
				switch (slot) {
					case SLOT_3 -> recoilHop(p);
					case SLOT_4 -> cannonSlam(p);
					default -> {
					}
				}
			}
			case SPIKE -> {
				switch (slot) {
					case SLOT_2 -> lash(p);
					case SLOT_3 -> swing(p);
					case SLOT_4 -> grapple(p);
					case SLOT_6 -> burst(p);
					default -> {
					}
				}
			}
			case SCUBA -> {
				switch (slot) {
					case SLOT_2 -> torpedo(p);
					case SLOT_3 -> jetSurge(p);
					case SLOT_4 -> sonar(p);
					case SLOT_6 -> vortex(p);
					default -> {
					}
				}
			}
		}
	}

	/** Tap V: the mode's utility. */
	public static void utility(ServerPlayer p) {
		switch (MaxSteel.mode(p)) {
			case BASE -> scan(p);
			case STRENGTH -> brace(p);
			case SPEED -> speedLock(p);
			case FLIGHT -> hoverLock(p);
			case STEALTH -> MaxSteelStealth.recloak(p);
			case CANNON -> vent(p);
			case SPIKE -> spikeGuard(p);
			case SCUBA -> pressureSeal(p);
		}
	}

	// ---------------------------------------------------------------- shared helpers

	/** Cooldown ready + energy paid, or says why and returns false. Paying marks combat for attacks. */
	private static boolean pay(ServerPlayer p, String id, float cost, int cooldown, boolean attack) {
		if (!MaxSteel.abilityReady(p, id)) {
			MaxSteelFeedback.onCooldown(p, id, MaxSteel.cooldownRemaining(p, id));
			return false;
		}
		if (cost > 0f && !MaxSteelEnergy.spend(p, cost)) {
			MaxSteelFeedback.noEnergy(p, cost);
			return false;
		}
		MaxSteel.triggerCooldown(p, id, cooldown);
		if (attack) {
			MaxSteelEnergy.markCombat(p);
			MaxSteelStealth.onOffensiveAction(p);
		}
		return true;
	}

	/** The first enemy in front within {@code range} (crosshair ray, then a short cone fallback). */
	static LivingEntity front(ServerPlayer p, double range) {
		LivingEntity hit = AbilityHelpers.raycastEntity(p, range);
		if (hit != null && !isDecoy(hit)) {
			return hit;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity best = null;
		double bestDot = 0.8;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, eye, range)) {
			if (isDecoy(e)) {
				continue;
			}
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.normalize().dot(look);
			if (d > bestDot && p.hasLineOfSight(e)) {
				bestDot = d;
				best = e;
			}
		}
		return best;
	}

	/** Max Steel's own (or anyone's) holographic decoy is never a target -- moves look past it. */
	private static boolean isDecoy(LivingEntity e) {
		return e instanceof com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
	}

	private static Vec3 flatLook(ServerPlayer p) {
		Vec3 l = p.getLookAngle();
		Vec3 f = new Vec3(l.x, 0, l.z);
		return f.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : f.normalize();
	}

	/** Every enemy along a straight sweep (a fat line) from a to b. */
	private static java.util.List<LivingEntity> along(ServerPlayer p, Vec3 a, Vec3 b, double width) {
		java.util.List<LivingEntity> out = new java.util.ArrayList<>();
		Vec3 ab = b.subtract(a);
		double len2 = Math.max(1.0E-6, ab.lengthSqr());
		Vec3 mid = a.add(ab.scale(0.5));
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, mid, Math.sqrt(len2) / 2 + width + 1)) {
			Vec3 c = e.getBoundingBox().getCenter();
			double t = Math.max(0, Math.min(1, c.subtract(a).dot(ab) / len2));
			if (c.distanceTo(a.add(ab.scale(t))) <= width + e.getBbWidth() / 2) {
				out.add(e);
			}
		}
		return out;
	}

	private static void blueBurst(ServerLevel level, Vec3 c, int count, double spread) {
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, count, spread, spread, spread, 0.08);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, count / 2, spread, spread, spread, 0.04);
	}

	private static void ring(ServerLevel level, Vec3 c, double r) {
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0.0);
		}
	}

	private static void say(ServerPlayer p, String key) {
		p.displayClientMessage(Component.translatable("message.projecthero.max_steel." + key).withStyle(net.minecraft.ChatFormatting.AQUA), true);
	}

	private static void glow(ServerPlayer p, double radius, int ticks) {
		for (LivingEntity e : AbilityHelpers.hostilesAround(p, p.position(), radius)) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
		}
	}

	// ---------------------------------------------------------------- Base

	/** G: a three-hit chain -- each press inside the window is the next hit; the third is a heavier finisher. */
	static void combo(ServerPlayer p) {
		UUID id = p.getUUID();
		if (!MaxSteel.abilityReady(p, COMBO)) {
			return; // the short step gap: mashing just waits
		}
		int step = comboStep(p) % 3;
		boolean finisher = step == 2;
		MaxSteel.triggerCooldown(p, COMBO, finisher ? MaxSteelConfig.COMBO_FINISHER_COOLDOWN_TICKS : MaxSteelConfig.COMBO_STEP_COOLDOWN_TICKS);
		COMBO_STEP.put(id, finisher ? 0 : step + 1);
		COMBO_UNTIL.put(id, p.level().getGameTime() + MaxSteelConfig.COMBO_WINDOW_TICKS);
		MaxSteelEnergy.markCombat(p);
		MaxSteelStealth.onOffensiveAction(p);
		p.swing(step == 1 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND, true);
		LivingEntity t = front(p, 3.5);
		if (t != null) {
			AbilityHelpers.hurt(p, t, finisher ? MaxSteelConfig.COMBO_FINISHER_DAMAGE : MaxSteelConfig.COMBO_DAMAGE);
			AbilityHelpers.knockbackFrom(t, p.position(), finisher ? 1.3 : 0.3);
			blueBurst(p.serverLevel(), t.getBoundingBox().getCenter(), finisher ? 14 : 6, 0.3);
		}
		AbilityHelpers.sound(p, finisher ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.2f + 0.15f * step);
	}

	/** Z: launches the target straight up. */
	static void uppercut(ServerPlayer p) {
		LivingEntity t = front(p, 3.5);
		if (!pay(p, UPPERCUT, MaxSteelConfig.UPPERCUT_COST, MaxSteelConfig.UPPERCUT_COOLDOWN_TICKS, true)) {
			return;
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		if (t != null) {
			AbilityHelpers.hurt(p, t, MaxSteelConfig.UPPERCUT_DAMAGE);
			AbilityHelpers.push(t, new Vec3(0, 1.1, 0));
			blueBurst(p.serverLevel(), t.position(), 16, 0.3);
		}
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
	}

	/** C: a short shoulder-first lunge; the first enemy in the way is hit and shoved. */
	static void bash(ServerPlayer p) {
		if (!pay(p, BASH, MaxSteelConfig.BASH_COST, MaxSteelConfig.BASH_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 dir = flatLook(p);
		AbilityHelpers.launchSelf(p, dir.scale(1.1).add(0, 0.1, 0));
		Vec3 a = p.position().add(0, 1, 0);
		for (LivingEntity e : along(p, a, a.add(dir.scale(4.5)), 0.9)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.BASH_DAMAGE);
			AbilityHelpers.knockbackFrom(e, p.position(), 1.4);
			break;
		}
		AbilityHelpers.sound(p, SoundEvents.SHIELD_BLOCK, 0.9f, 0.7f);
	}

	/** X: a dash-jump forward and up. */
	static void leap(ServerPlayer p) {
		if (!pay(p, LEAP, MaxSteelConfig.LEAP_COST, MaxSteelConfig.LEAP_COOLDOWN_TICKS, false)) {
			return;
		}
		AbilityHelpers.launchSelf(p, flatLook(p).scale(1.2).add(0, 0.75, 0));
		p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.1, p.getZ(), 10, 0.3, 0.05, 0.3, 0.03);
		AbilityHelpers.sound(p, SoundEvents.WIND_CHARGE_BURST, 0.5f, 1.4f);
	}

	/** tap V: Steel scans the area -- every hostile within {@link MaxSteelConfig#SCAN_RADIUS} glows for a while. */
	static void scan(ServerPlayer p) {
		if (!pay(p, SCAN, 0f, MaxSteelConfig.SCAN_COOLDOWN_TICKS, false)) {
			return;
		}
		glow(p, MaxSteelConfig.SCAN_RADIUS, MaxSteelConfig.SCAN_TICKS);
		ring(p.serverLevel(), p.position(), 3);
		LivingEntity t = front(p, 32);
		if (t != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.max_steel.scan_target", t.getDisplayName(),
					Math.round(t.getHealth()), Math.round(t.getMaxHealth())).withStyle(net.minecraft.ChatFormatting.AQUA), true);
		} else {
			say(p, "scan");
		}
		AbilityHelpers.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.8f);
	}

	// ---------------------------------------------------------------- Strength

	/** G: the Heavy Punch on its own key -- a big hit on the target in front plus a shockwave around it. */
	static void heavyPunch(ServerPlayer p) {
		LivingEntity t = front(p, 4.0);
		if (!pay(p, MaxSteelStrength.HEAVY_PUNCH, MaxSteelConfig.HEAVY_PUNCH_COST, MaxSteelConfig.HEAVY_PUNCH_COOLDOWN_TICKS, true)) {
			return;
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		Vec3 centre = t != null ? t.position() : p.position().add(flatLook(p).scale(2));
		if (t != null) {
			AbilityHelpers.hurt(p, t, MaxSteelConfig.HEAVY_PUNCH_BONUS_DAMAGE);
			AbilityHelpers.knockbackFrom(t, p.position(), 1.6);
		}
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, centre, MaxSteelConfig.HEAVY_PUNCH_SHOCKWAVE_RADIUS)) {
			if (e != t) {
				AbilityHelpers.hurt(p, e, MaxSteelConfig.HEAVY_PUNCH_SHOCKWAVE_DAMAGE);
				AbilityHelpers.knockbackFrom(e, p.position(), 1.1);
			}
		}
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.SONIC_BOOM, centre.x, centre.y + 1, centre.z, 1, 0, 0, 0, 0);
		blueBurst(level, centre.add(0, 1, 0), 18, 0.5);
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.6f);
	}

	/** C: grab the enemy in front and hurl it the way you look. */
	static void grabThrow(ServerPlayer p) {
		LivingEntity t = front(p, 3.5);
		if (t == null) {
			say(p, "no_target");
			return;
		}
		if (!pay(p, THROW, MaxSteelConfig.THROW_COST, MaxSteelConfig.THROW_COOLDOWN_TICKS, true)) {
			return;
		}
		AbilityHelpers.hurt(p, t, MaxSteelConfig.THROW_DAMAGE);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.push(t, new Vec3(look.x * 2.2, Math.max(0.5, look.y * 2.2 + 0.4), look.z * 2.2));
		blueBurst(p.serverLevel(), t.getBoundingBox().getCenter(), 12, 0.4);
		AbilityHelpers.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.8f);
	}

	/** X: a shoulder charge that ploughs through everything in a short line. */
	static void tackle(ServerPlayer p) {
		if (!pay(p, TACKLE, MaxSteelConfig.TACKLE_COST, MaxSteelConfig.TACKLE_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 dir = flatLook(p);
		Vec3 a = p.position().add(0, 1, 0);
		AbilityHelpers.launchSelf(p, dir.scale(1.6).add(0, 0.1, 0));
		for (LivingEntity e : along(p, a, a.add(dir.scale(7)), 1.1)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.TACKLE_DAMAGE);
			AbilityHelpers.knockbackFrom(e, p.position(), 1.5);
			e.push(0, 0.3, 0);
		}
		AbilityHelpers.line(p.serverLevel(), a, a.add(dir.scale(7)), ParticleTypes.ELECTRIC_SPARK, 2);
		AbilityHelpers.sound(p, SoundEvents.RAVAGER_ROAR, 0.4f, 1.6f);
	}

	/** tap V: brace for a few seconds -- incoming damage is cut ({@link MaxSteelConfig#BRACE_DAMAGE_REDUCTION}). */
	static void brace(ServerPlayer p) {
		if (!pay(p, BRACE, 0f, MaxSteelConfig.BRACE_COOLDOWN_TICKS, false)) {
			return;
		}
		BRACE_UNTIL.put(p.getUUID(), p.level().getGameTime() + MaxSteelConfig.BRACE_TICKS);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, MaxSteelConfig.BRACE_TICKS, 1, false, false));
		say(p, "brace");
		AbilityHelpers.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 0.7f);
	}

	// ---------------------------------------------------------------- Speed

	/** G: five rapid strikes on whatever is in front, one every other tick. */
	static void flurry(ServerPlayer p) {
		if (!pay(p, FLURRY, MaxSteelConfig.FLURRY_COST, MaxSteelConfig.FLURRY_COOLDOWN_TICKS, true)) {
			return;
		}
		FLURRY_LEFT.put(p.getUUID(), MaxSteelConfig.FLURRY_HITS);
	}

	/** Z: spin into a vortex -- enemies around are pulled in and hit. */
	static void tornado(ServerPlayer p) {
		if (!pay(p, TORNADO, MaxSteelConfig.TORNADO_COST, MaxSteelConfig.TORNADO_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 c = p.position();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, MaxSteelConfig.TORNADO_RADIUS)) {
			Vec3 in = c.subtract(e.position());
			AbilityHelpers.push(e, new Vec3(in.x * 0.35, 0.35, in.z * 0.35));
			AbilityHelpers.hurt(p, e, MaxSteelConfig.TORNADO_DAMAGE);
		}
		ServerLevel level = p.serverLevel();
		for (int i = 0; i < 3; i++) {
			ring(level, c.add(0, i * 0.7, 0), 1.5 + i);
		}
		AbilityHelpers.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.9f, 1.1f);
	}

	/** C: a low slide forward -- enemies in the path are hit and tripped (slowed). */
	static void slide(ServerPlayer p) {
		if (!pay(p, SLIDE, MaxSteelConfig.SLIDE_COST, MaxSteelConfig.SLIDE_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 dir = flatLook(p);
		Vec3 a = p.position().add(0, 0.4, 0);
		AbilityHelpers.launchSelf(p, dir.scale(1.5));
		for (LivingEntity e : along(p, a, a.add(dir.scale(6)), 0.9)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.SLIDE_DAMAGE);
			AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 2);
			e.push(0, 0.35, 0);
		}
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 10, 0.3, 0.05, 0.3, 0.02);
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.6f);
	}

	/** tap V: toggle the top speed gear (faster, drains more). */
	static void speedLock(ServerPlayer p) {
		UUID id = p.getUUID();
		if (SPEED_LOCKED.remove(id) != null) {
			say(p, "speed_lock_off");
		} else {
			SPEED_LOCKED.put(id, true);
			say(p, "speed_lock_on");
		}
		AbilityHelpers.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.5f, SPEED_LOCKED.containsKey(id) ? 1.6f : 1.0f);
	}

	// ---------------------------------------------------------------- Flight

	/** G: dive straight down; slam on landing (on the ground it is an instant slam). */
	static void dive(ServerPlayer p) {
		if (!pay(p, DIVE, MaxSteelConfig.DIVE_COST, MaxSteelConfig.DIVE_COOLDOWN_TICKS, true)) {
			return;
		}
		HOVER_LOCKED.remove(p.getUUID());
		if (p.onGround()) {
			diveImpact(p);
			return;
		}
		DIVING_UNTIL.put(p.getUUID(), p.level().getGameTime() + 40);
		AbilityHelpers.launchSelf(p, new Vec3(p.getDeltaMovement().x * 0.3, -2.4, p.getDeltaMovement().z * 0.3));
		AbilityHelpers.sound(p, SoundEvents.ELYTRA_FLYING, 0.5f, 1.6f);
	}

	private static void diveImpact(ServerPlayer p) {
		Vec3 c = p.position();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, MaxSteelConfig.DIVE_RADIUS)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.DIVE_DAMAGE);
			AbilityHelpers.knockbackFrom(e, c, 1.3);
			e.push(0, 0.4, 0);
		}
		p.resetFallDistance();
		ServerLevel level = p.serverLevel();
		ring(level, c, MaxSteelConfig.DIVE_RADIUS);
		blueBurst(level, c.add(0, 0.3, 0), 24, 0.8);
		AbilityHelpers.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.3f);
	}

	/** Z: a fast strafe along the look, wings cutting everything passed. */
	static void wingSlash(ServerPlayer p) {
		if (!pay(p, WING_SLASH, MaxSteelConfig.WING_SLASH_COST, MaxSteelConfig.WING_SLASH_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 dir = p.getLookAngle();
		Vec3 a = p.position().add(0, 1, 0);
		AbilityHelpers.launchSelf(p, dir.scale(2.0));
		for (LivingEntity e : along(p, a, a.add(dir.scale(9)), 1.4)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.WING_SLASH_DAMAGE);
			AbilityHelpers.knockbackFrom(e, a, 0.8);
		}
		AbilityHelpers.line(p.serverLevel(), a, a.add(dir.scale(9)), ParticleTypes.END_ROD, 2);
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.8f);
	}

	/** C: a volley of six small Turbo bolts, one every other tick. */
	static void barrage(ServerPlayer p) {
		if (!pay(p, BARRAGE, MaxSteelConfig.BARRAGE_COST, MaxSteelConfig.BARRAGE_COOLDOWN_TICKS, true)) {
			return;
		}
		BARRAGE_LEFT.put(p.getUUID(), MaxSteelConfig.BARRAGE_BOLTS);
	}

	/** X: an afterburner kick along the look. */
	static void afterburner(ServerPlayer p) {
		if (!pay(p, AFTERBURNER, MaxSteelConfig.AFTERBURNER_COST, MaxSteelConfig.AFTERBURNER_COOLDOWN_TICKS, false)) {
			return;
		}
		HOVER_LOCKED.remove(p.getUUID());
		AbilityHelpers.launchSelf(p, p.getLookAngle().scale(2.4));
		p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.8, p.getZ(), 14, 0.3, 0.3, 0.3, 0.06);
		AbilityHelpers.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 1.2f);
	}

	/** tap V: hold position in the air (toggle). */
	static void hoverLock(ServerPlayer p) {
		UUID id = p.getUUID();
		if (HOVER_LOCKED.remove(id) != null) {
			say(p, "hover_off");
		} else {
			HOVER_LOCKED.put(id, true);
			say(p, "hover_on");
		}
		AbilityHelpers.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.5f, HOVER_LOCKED.containsKey(id) ? 1.5f : 1.0f);
	}

	// ---------------------------------------------------------------- Stealth

	/** G: a strike that hits much harder from cloak (it uncloaks you). */
	static void backstab(ServerPlayer p) {
		LivingEntity t = front(p, 3.5);
		boolean cloaked = MaxSteelStealth.isStealthed(p);
		if (!pay(p, BACKSTAB, 0f, MaxSteelConfig.BACKSTAB_COOLDOWN_TICKS, true)) {
			return;
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		if (t != null) {
			float dmg = MaxSteelConfig.BACKSTAB_DAMAGE * (cloaked ? MaxSteelConfig.BACKSTAB_CLOAK_MULTIPLIER : 1f);
			AbilityHelpers.hurt(p, t, dmg); // v0.18.2 (user: "I want those gone aswell"): no MAX_HIT cap any more
			p.serverLevel().sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 1, t.getZ(), cloaked ? 20 : 6, 0.3, 0.4, 0.3, 0.2);
		}
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 0.8f, cloaked ? 0.7f : 1.2f);
	}

	/** Z: a stun hold -- the target is frozen in place and weakened for a few seconds. Stays cloaked. */
	static void takedown(ServerPlayer p) {
		LivingEntity t = front(p, 3.5);
		if (t == null) {
			say(p, "no_target");
			return;
		}
		if (!MaxSteel.abilityReady(p, TAKEDOWN)) {
			MaxSteelFeedback.onCooldown(p, TAKEDOWN, MaxSteel.cooldownRemaining(p, TAKEDOWN));
			return;
		}
		if (!MaxSteelEnergy.spend(p, MaxSteelConfig.TAKEDOWN_COST)) {
			MaxSteelFeedback.noEnergy(p, MaxSteelConfig.TAKEDOWN_COST);
			return;
		}
		MaxSteel.triggerCooldown(p, TAKEDOWN, MaxSteelConfig.TAKEDOWN_COOLDOWN_TICKS);
		MaxSteelEnergy.markCombat(p); // deliberately not an "offensive action": the silent one keeps the cloak
		AbilityHelpers.hurt(p, t, MaxSteelConfig.TAKEDOWN_DAMAGE);
		AbilityHelpers.applyControl(t, MobEffects.MOVEMENT_SLOWDOWN, MaxSteelConfig.TAKEDOWN_STUN_TICKS, 6);
		AbilityHelpers.applyControl(t, MobEffects.WEAKNESS, MaxSteelConfig.TAKEDOWN_STUN_TICKS, 1);
		if (t instanceof Mob mob && mob.getTarget() == p) {
			mob.setTarget(null);
		}
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + 1, t.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
		AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.6f, 0.6f);
	}

	/** C: Steel projects a shimmering copy of you; nearby hostiles go after it instead. */
	static void decoy(ServerPlayer p) {
		if (!MaxSteel.abilityReady(p, DECOY)) {
			MaxSteelFeedback.onCooldown(p, DECOY, MaxSteel.cooldownRemaining(p, DECOY));
			return;
		}
		if (!MaxSteelEnergy.spend(p, MaxSteelConfig.DECOY_COST)) {
			MaxSteelFeedback.noEnergy(p, MaxSteelConfig.DECOY_COST);
			return;
		}
		MaxSteel.triggerCooldown(p, DECOY, MaxSteelConfig.DECOY_COOLDOWN_TICKS);
		Vec3 at = p.position().add(flatLook(p).scale(2.0));
		com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity.spawnWalking(p.serverLevel(), p, at, MaxSteelConfig.DECOY_TICKS,
				com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity.STYLE_STEALTH, Vec3.ZERO, 0);
		blueBurst(p.serverLevel(), at.add(0, 1, 0), 12, 0.4);
		AbilityHelpers.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, 1.4f);
	}

	/** X: a short silent blink along the look (stops at walls). */
	static void shadowStep(ServerPlayer p) {
		if (!pay(p, SHADOW_STEP, MaxSteelConfig.SHADOW_STEP_COST, MaxSteelConfig.SHADOW_STEP_COOLDOWN_TICKS, false)) {
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 dir = flatLook(p);
		double dist = MaxSteelConfig.SHADOW_STEP_DISTANCE;
		BlockHitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(dir.scale(dist)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.MISS) {
			dist = Math.max(0, hit.getLocation().distanceTo(eye) - 0.8);
		}
		Vec3 to = p.position().add(dir.scale(dist));
		p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
		p.teleportTo(to.x, to.y, to.z);
		p.resetFallDistance();
		p.serverLevel().sendParticles(ParticleTypes.SMOKE, to.x, to.y + 1, to.z, 10, 0.3, 0.5, 0.3, 0.01);
	}

	// ---------------------------------------------------------------- Cannon

	/** G (hold): the arm cannon beam -- charge, lock on, release ({@link MaxSteelCannon}). */
	private static final Map<UUID, Long> ARM_PRESSED = new HashMap<>();

	static void armCannon(ServerPlayer p, boolean pressed) {
		if (pressed) {
			if (MaxSteelCannon.beginCharge(p)) {
				synchronized (ARM_PRESSED) {
					ARM_PRESSED.put(p.getUUID(), p.level().getGameTime());
				}
			}
			return;
		}
		Long since;
		synchronized (ARM_PRESSED) {
			since = ARM_PRESSED.remove(p.getUUID());
		}
		if (since != null) {
			long held = p.level().getGameTime() - since;
			MaxSteelCannon.release(p, Math.min(1f, (float) held / MaxSteelConfig.CANNON_MAX_CHARGE_TICKS));
		}
	}

	/** Z: drive both fists down -- a heavy shockwave. */
	static void cannonSlam(ServerPlayer p) {
		if (!pay(p, CANNON_SLAM, MaxSteelConfig.CANNON_SLAM_COST, MaxSteelConfig.CANNON_SLAM_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 c = p.position();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, MaxSteelConfig.CANNON_SLAM_RADIUS)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.CANNON_SLAM_DAMAGE);
			AbilityHelpers.knockbackFrom(e, c, 1.6);
			e.push(0, 0.5, 0);
		}
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 0.6, c.z, 1, 0, 0, 0, 0); // blue-teal, not grey smoke (Max Steel stays blue)
		ring(level, c, MaxSteelConfig.CANNON_SLAM_RADIUS);
		ring(level, c, MaxSteelConfig.CANNON_SLAM_RADIUS * 0.6);
		AbilityHelpers.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.8f);
	}

	/**
	 * C (hold): Turbo Cannonball (the show's Cannon Mode). Charge while held; on release Max launches himself along the look,
	 * unstoppable and taking no damage, and explodes on the first enemy or wall he hits (or when the flight runs out).
	 */
	static void cannonball(ServerPlayer p, boolean pressed) {
		UUID id = p.getUUID();
		long now = p.level().getGameTime();
		if (pressed) {
			if (cannonballing(p)) {
				return;
			}
			if (!MaxSteel.abilityReady(p, CANNONBALL)) {
				MaxSteelFeedback.onCooldown(p, CANNONBALL, MaxSteel.cooldownRemaining(p, CANNONBALL));
				return;
			}
			if (MaxSteelEnergy.get(p) < MaxSteelConfig.CANNONBALL_MIN_COST) {
				MaxSteelFeedback.noEnergy(p, MaxSteelConfig.CANNONBALL_MIN_COST);
				return;
			}
			BALL_CHARGE.put(id, now);
			MaxSteelVisuals.cannonCharge(p, now, -2); // -2 = the Turbo Cannonball (the HUD tells it from the arm cannon)
			AbilityHelpers.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.4f);
			return;
		}
		Long since = BALL_CHARGE.remove(id);
		MaxSteelVisuals.cannonCharge(p, 0L, 0);
		if (since == null) {
			return;
		}
		float frac = Math.min(1f, (float) (now - since) / MaxSteelConfig.CANNONBALL_MAX_CHARGE_TICKS);
		float available = MaxSteelEnergy.get(p);
		float affordable = available >= MaxSteelConfig.CANNONBALL_FULL_COST ? 1f
				: Math.max(0f, (available - MaxSteelConfig.CANNONBALL_MIN_COST) / (MaxSteelConfig.CANNONBALL_FULL_COST - MaxSteelConfig.CANNONBALL_MIN_COST));
		frac = Math.min(frac, affordable);
		float cost = MaxSteelConfig.CANNONBALL_MIN_COST + (MaxSteelConfig.CANNONBALL_FULL_COST - MaxSteelConfig.CANNONBALL_MIN_COST) * frac;
		if (!MaxSteelEnergy.spend(p, cost)) {
			MaxSteelFeedback.noEnergy(p, cost);
			return;
		}
		MaxSteel.triggerCooldown(p, CANNONBALL, MaxSteelConfig.CANNONBALL_COOLDOWN_TICKS);
		MaxSteelEnergy.markCombat(p);
		MaxSteelStealth.onOffensiveAction(p);
		Vec3 dir = p.getLookAngle();
		BALL_DIR.put(id, dir);
		BALL_FRAC.put(id, frac);
		BALL_FLYING_UNTIL.put(id, now + MaxSteelConfig.CANNONBALL_FLIGHT_TICKS);
		AbilityHelpers.launchSelf(p, dir.scale(MaxSteelConfig.CANNONBALL_SPEED));
		AbilityHelpers.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.7f);
		AbilityHelpers.sound(p, SoundEvents.WIND_CHARGE_BURST, 0.9f, 0.6f);
	}

	private static void cannonballImpact(ServerPlayer p) {
		UUID id = p.getUUID();
		float frac = BALL_FRAC.getOrDefault(id, 0f);
		BALL_FLYING_UNTIL.remove(id);
		BALL_DIR.remove(id);
		BALL_FRAC.remove(id);
		float dmg = MaxSteelConfig.CANNONBALL_MIN_DAMAGE
				+ (MaxSteelConfig.CANNONBALL_FULL_DAMAGE - MaxSteelConfig.CANNONBALL_MIN_DAMAGE) * frac; // v0.18.2 (user: "I want those gone aswell"): no MAX_HIT cap any more
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, MaxSteelConfig.CANNONBALL_RADIUS)) {
			AbilityHelpers.hurt(p, e, dmg);
			AbilityHelpers.knockbackFrom(e, c, 1.8);
			e.push(0, 0.5, 0);
		}
		p.setDeltaMovement(p.getDeltaMovement().scale(0.2));
		p.hurtMarked = true;
		p.resetFallDistance();
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 3, 0.8, 0.5, 0.8, 0); // blue-teal, not grey smoke (Max Steel stays blue)
		ring(level, c.add(0, -0.9, 0), MaxSteelConfig.CANNONBALL_RADIUS);
		blueBurst(level, c, 40, 1.2);
		AbilityHelpers.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.1f, 0.9f);
	}

	/** X: blast backwards off the arm cannon -- a big hop away from where you look. */
	static void recoilHop(ServerPlayer p) {
		if (!pay(p, RECOIL_HOP, MaxSteelConfig.RECOIL_HOP_COST, MaxSteelConfig.RECOIL_HOP_COOLDOWN_TICKS, false)) {
			return;
		}
		Vec3 back = flatLook(p).scale(-1.4).add(0, 0.8, 0);
		AbilityHelpers.launchSelf(p, back);
		Vec3 m = MaxSteelCannon.muzzle(p);
		blueBurst(p.serverLevel(), m, 12, 0.2);
		AbilityHelpers.sound(p, SoundEvents.WIND_CHARGE_BURST, 0.8f, 0.8f);
	}

	/** tap V: vent the core -- ends an overload lock-out early, sheds slows / weakness, and blows nearby enemies back. */
	static void vent(ServerPlayer p) {
		if (!pay(p, VENT, 0f, MaxSteelConfig.VENT_COOLDOWN_TICKS, false)) {
			return;
		}
		MaxSteelState c = MaxSteel.state(p).copy();
		c.lockoutUntil = 0L;
		MaxSteel.save(p, c);
		p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		p.removeEffect(MobEffects.WEAKNESS);
		p.removeEffect(MobEffects.DIG_SLOWDOWN);
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.position(), MaxSteelConfig.VENT_RADIUS)) {
			AbilityHelpers.knockbackFrom(e, p.position(), 1.2);
		}
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.6, 0.6, 0.6, 0.15);
		blueBurst(level, p.position().add(0, 1, 0), 16, 0.6);
		AbilityHelpers.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.9f, 1.2f);
	}

	// ---------------------------------------------------------------- Spike

	/** G: crack an arm whip -- every enemy along a long thin line is hit. */
	static void lash(ServerPlayer p) {
		if (!pay(p, LASH, MaxSteelConfig.LASH_COST, MaxSteelConfig.LASH_COOLDOWN_TICKS, true)) {
			return;
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		Vec3 a = AbilityHelpers.handPosition(p);
		Vec3 b = p.getEyePosition().add(p.getLookAngle().scale(MaxSteelConfig.LASH_RANGE));
		for (LivingEntity e : along(p, a, b, 0.6)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.LASH_DAMAGE);
			AbilityHelpers.knockbackFrom(e, p.position(), 0.4);
		}
		AbilityHelpers.line(p.serverLevel(), a, b, ParticleTypes.ELECTRIC_SPARK, 4);
		AbilityHelpers.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.6f);
	}

	/** Z: spear the enemy in front with a whip and yank it to you. */
	static void grapple(ServerPlayer p) {
		LivingEntity t = front(p, MaxSteelConfig.GRAPPLE_RANGE);
		if (t == null) {
			say(p, "no_target");
			return;
		}
		if (!pay(p, GRAPPLE, MaxSteelConfig.GRAPPLE_COST, MaxSteelConfig.GRAPPLE_COOLDOWN_TICKS, true)) {
			return;
		}
		AbilityHelpers.hurt(p, t, MaxSteelConfig.GRAPPLE_DAMAGE);
		Vec3 pull = p.position().subtract(t.position());
		double d = pull.length();
		AbilityHelpers.push(t, pull.normalize().scale(Math.min(2.4, 0.35 + d * 0.16)).add(0, 0.35, 0));
		AbilityHelpers.line(p.serverLevel(), AbilityHelpers.handPosition(p), t.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 3);
		AbilityHelpers.sound(p, SoundEvents.FISHING_BOBBER_RETRIEVE, 1f, 0.8f);
	}

	/** C: spikes burst out of the whole suit -- everything close is hit. */
	static void burst(ServerPlayer p) {
		if (!pay(p, BURST, MaxSteelConfig.BURST_COST, MaxSteelConfig.BURST_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, MaxSteelConfig.BURST_RADIUS)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.BURST_DAMAGE);
			AbilityHelpers.knockbackFrom(e, c, 1.0);
		}
		ServerLevel level = p.serverLevel();
		for (int i = 0; i < 40; i++) {
			double yaw = i * 2.399963; // golden angle spray
			double y = 1 - (i + 0.5) / 20.0;
			double r = Math.sqrt(Math.max(0, 1 - y * y));
			Vec3 d = new Vec3(Math.cos(yaw) * r, y, Math.sin(yaw) * r);
			AbilityHelpers.line(level, c, c.add(d.scale(MaxSteelConfig.BURST_RADIUS * 0.8)), ParticleTypes.ELECTRIC_SPARK, 1.5);
		}
		AbilityHelpers.sound(p, SoundEvents.PUFFER_FISH_BLOW_UP, 1f, 0.8f);
	}

	/** X: whip onto the block you look at and swing / pull toward it. */
	static void swing(ServerPlayer p) {
		BlockHitResult hit = AbilityHelpers.raycastBlock(p, MaxSteelConfig.SWING_RANGE);
		if (hit == null || hit.getType() == HitResult.Type.MISS) {
			say(p, "no_anchor");
			return;
		}
		if (!pay(p, SWING, MaxSteelConfig.SWING_COST, MaxSteelConfig.SWING_COOLDOWN_TICKS, false)) {
			return;
		}
		UUID id = p.getUUID();
		SWING_ANCHOR.put(id, hit.getLocation());
		SWING_UNTIL.put(id, p.level().getGameTime() + 30);
		AbilityHelpers.sound(p, SoundEvents.FISHING_BOBBER_THROW, 1f, 0.9f);
	}

	/** tap V: spikes out for a few seconds -- anything that hits you in melee takes damage back. */
	static void spikeGuard(ServerPlayer p) {
		if (!pay(p, SPIKE_GUARD, 0f, MaxSteelConfig.SPIKE_GUARD_COOLDOWN_TICKS, false)) {
			return;
		}
		GUARD_UNTIL.put(p.getUUID(), p.level().getGameTime() + MaxSteelConfig.SPIKE_GUARD_TICKS);
		say(p, "spike_guard");
		AbilityHelpers.sound(p, SoundEvents.PUFFER_FISH_BLOW_UP, 0.6f, 1.4f);
	}

	/** Damage hook: a melee attacker hit a spike-guarded Max Steel. */
	public static void onHurtBy(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source) {
		if (spikeGuarded(p) && source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity()
				&& attacker != p && attacker.distanceTo(p) < 5) {
			AbilityHelpers.hurt(p, attacker, MaxSteelConfig.SPIKE_GUARD_THORNS);
			p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, attacker.getX(), attacker.getY() + 1, attacker.getZ(), 8, 0.3, 0.4, 0.3, 0.05);
		}
	}

	// ---------------------------------------------------------------- Scuba

	private static double waterBoost(ServerPlayer p) {
		return p.isInWaterOrBubble() ? 1.6 : 1.0;
	}

	/** G: ram forward like a torpedo (much stronger in water). */
	static void torpedo(ServerPlayer p) {
		if (!pay(p, TORPEDO, MaxSteelConfig.TORPEDO_COST, MaxSteelConfig.TORPEDO_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 dir = p.getLookAngle();
		Vec3 a = p.position().add(0, 0.8, 0);
		double reach = 6 * waterBoost(p);
		AbilityHelpers.launchSelf(p, dir.scale(1.4 * waterBoost(p)));
		for (LivingEntity e : along(p, a, a.add(dir.scale(reach)), 1.0)) {
			AbilityHelpers.hurt(p, e, MaxSteelConfig.TORPEDO_DAMAGE);
			AbilityHelpers.knockbackFrom(e, a, 1.2);
		}
		AbilityHelpers.line(p.serverLevel(), a, a.add(dir.scale(reach)), ParticleTypes.BUBBLE, 3);
		AbilityHelpers.sound(p, SoundEvents.DOLPHIN_SPLASH, 1f, 0.8f);
	}

	/** Z: a sonar ping -- every creature around lights up (through walls) for a while. */
	static void sonar(ServerPlayer p) {
		if (!pay(p, SONAR, MaxSteelConfig.SONAR_COST, MaxSteelConfig.SONAR_COOLDOWN_TICKS, false)) {
			return;
		}
		glow(p, MaxSteelConfig.SONAR_RADIUS, MaxSteelConfig.SONAR_TICKS);
		ServerLevel level = p.serverLevel();
		for (int r = 2; r <= 8; r += 3) {
			ring(level, p.position().add(0, 1, 0), r);
		}
		AbilityHelpers.sound(p, SoundEvents.CONDUIT_ACTIVATE, 0.7f, 1.6f);
	}

	/** C: a swirling bubble vortex in front -- enemies inside are held, slowed and take damage over time. */
	static void vortex(ServerPlayer p) {
		if (!pay(p, VORTEX, MaxSteelConfig.VORTEX_COST, MaxSteelConfig.VORTEX_COOLDOWN_TICKS, true)) {
			return;
		}
		Vec3 at = AbilityHelpers.aimPoint(p, 10);
		VORTEX_AT.put(p.getUUID(), at);
		VORTEX_UNTIL.put(p.getUUID(), p.level().getGameTime() + MaxSteelConfig.VORTEX_TICKS);
		AbilityHelpers.sound(p, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1f, 1.0f);
	}

	/** X: a jet surge along the look (much stronger in water). */
	static void jetSurge(ServerPlayer p) {
		if (!pay(p, JET_SURGE, MaxSteelConfig.JET_SURGE_COST, MaxSteelConfig.JET_SURGE_COOLDOWN_TICKS, false)) {
			return;
		}
		AbilityHelpers.launchSelf(p, p.getLookAngle().scale(1.3 * waterBoost(p)));
		p.serverLevel().sendParticles(p.isInWaterOrBubble() ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD,
				p.getX(), p.getY() + 0.5, p.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
		AbilityHelpers.sound(p, SoundEvents.DOLPHIN_JUMP, 1f, 1.1f);
	}

	/** tap V: seal the suit for deep water -- Conduit Power and Dolphin's Grace for a long while. */
	static void pressureSeal(ServerPlayer p) {
		if (!pay(p, PRESSURE_SEAL, 0f, MaxSteelConfig.PRESSURE_SEAL_COOLDOWN_TICKS, false)) {
			return;
		}
		p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, MaxSteelConfig.PRESSURE_SEAL_TICKS, 0, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, MaxSteelConfig.PRESSURE_SEAL_TICKS, 0, false, false, true));
		say(p, "pressure_seal");
		AbilityHelpers.sound(p, SoundEvents.CONDUIT_AMBIENT_SHORT, 1f, 1.2f);
	}

	// ---------------------------------------------------------------- per-tick

	/** Server tick while suited (from {@link MaxSteelAbilityManager#serverTick}). */
	public static void tick(ServerPlayer p) {
		UUID id = p.getUUID();
		long now = p.level().getGameTime();
		MaxSteelMode mode = MaxSteel.mode(p);
		ServerLevel level = p.serverLevel();

		// Rapid Flurry
		Integer left = FLURRY_LEFT.get(id);
		if (left != null && p.tickCount % 2 == 0) {
			LivingEntity t = front(p, 3.5);
			p.swing(left % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
			if (t != null) {
				t.invulnerableTime = 0;
				AbilityHelpers.hurt(p, t, MaxSteelConfig.FLURRY_HIT_DAMAGE);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + 1, t.getZ(), 4, 0.3, 0.3, 0.3, 0.05);
			}
			AbilityHelpers.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.6f, 1.6f);
			if (left <= 1) {
				FLURRY_LEFT.remove(id);
			} else {
				FLURRY_LEFT.put(id, left - 1);
			}
		}

		// Bolt Barrage
		Integer bolts = BARRAGE_LEFT.get(id);
		if (bolts != null && p.tickCount % 2 == 0) {
			Vec3 look = p.getLookAngle();
			double spread = 0.06;
			Vec3 v = look.add((p.getRandom().nextDouble() - 0.5) * spread, (p.getRandom().nextDouble() - 0.5) * spread,
					(p.getRandom().nextDouble() - 0.5) * spread).normalize();
			Vec3 spawn = AbilityHelpers.handPosition(p).add(look.scale(0.5));
			TurboBoltEntity bolt = new TurboBoltEntity(level, p, v.scale(MaxSteelConfig.BLAST_PROJECTILE_SPEED))
					.configure(MaxSteelConfig.BARRAGE_BOLT_DAMAGE, 0f);
			bolt.setPos(spawn.x, spawn.y, spawn.z);
			level.addFreshEntity(bolt);
			AbilityHelpers.sound(p, SoundEvents.WIND_CHARGE_BURST, 0.4f, 1.6f);
			if (bolts <= 1) {
				BARRAGE_LEFT.remove(id);
			} else {
				BARRAGE_LEFT.put(id, bolts - 1);
			}
		}

		// Dive Bomb landing
		Long diving = DIVING_UNTIL.get(id);
		if (diving != null) {
			if (p.onGround() || p.isInWater()) {
				DIVING_UNTIL.remove(id);
				diveImpact(p);
			} else if (now > diving) {
				DIVING_UNTIL.remove(id);
			} else {
				level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 3, 0.2, 0.3, 0.2, 0.0);
			}
		}

		// Hover Lock
		if (HOVER_LOCKED.containsKey(id)) {
			if (mode != MaxSteelMode.FLIGHT || p.onGround()) {
				HOVER_LOCKED.remove(id);
			} else {
				p.setDeltaMovement(0, 0, 0);
				p.hurtMarked = true;
			}
		}

		// Speed Lock: extra speed, extra drain
		if (SPEED_LOCKED.containsKey(id)) {
			if (mode != MaxSteelMode.SPEED) {
				SPEED_LOCKED.remove(id);
			} else {
				MaxSteelEnergy.drain(p, MaxSteelConfig.SPEED_LOCK_EXTRA_DRAIN_PER_SEC / 20f);
				if (p.getDeltaMovement().horizontalDistanceSqr() > 0.01 && p.onGround()) {
					Vec3 v = p.getDeltaMovement();
					p.setDeltaMovement(v.x * 1.18, v.y, v.z * 1.18);
					p.hurtMarked = true;
				}
			}
		}

		// Whip Swing: pull toward the anchor until close or timed out
		Vec3 anchor = SWING_ANCHOR.get(id);
		if (anchor != null) {
			Long until = SWING_UNTIL.get(id);
			Vec3 to = anchor.subtract(p.position().add(0, 1, 0));
			if (until == null || now > until || to.lengthSqr() < 2.5 * 2.5 || mode != MaxSteelMode.SPIKE) {
				SWING_ANCHOR.remove(id);
				SWING_UNTIL.remove(id);
				p.resetFallDistance();
			} else {
				Vec3 v = p.getDeltaMovement().scale(0.85).add(to.normalize().scale(0.32)).add(0, 0.04, 0);
				p.setDeltaMovement(v);
				p.hurtMarked = true;
				p.resetFallDistance();
				if (p.tickCount % 2 == 0) {
					AbilityHelpers.line(level, AbilityHelpers.handPosition(p), anchor, ParticleTypes.ELECTRIC_SPARK, 1.5);
				}
			}
		}

		// Bubble Vortex
		Vec3 vortex = VORTEX_AT.get(id);
		if (vortex != null) {
			Long until = VORTEX_UNTIL.get(id);
			if (until == null || now > until) {
				VORTEX_AT.remove(id);
				VORTEX_UNTIL.remove(id);
			} else {
				for (LivingEntity e : AbilityHelpers.enemiesAround(p, vortex, MaxSteelConfig.VORTEX_RADIUS)) {
					Vec3 in = vortex.subtract(e.position());
					e.setDeltaMovement(in.x * 0.15, Math.max(-0.02, in.y * 0.1 + 0.02), in.z * 0.15);
					e.hurtMarked = true;
					if (p.tickCount % 10 == 0) {
						e.invulnerableTime = 0;
						AbilityHelpers.hurt(p, e, MaxSteelConfig.VORTEX_TICK_DAMAGE);
					}
				}
				if (p.tickCount % 2 == 0) {
					double a = p.tickCount * 0.6;
					for (int i = 0; i < 4; i++) {
						double r = 0.6 + i * 0.8;
						level.sendParticles(ParticleTypes.BUBBLE_POP, vortex.x + Math.cos(a + i) * r, vortex.y + i * 0.4,
								vortex.z + Math.sin(a + i) * r, 2, 0.05, 0.05, 0.05, 0.0);
						level.sendParticles(ParticleTypes.ELECTRIC_SPARK, vortex.x + Math.cos(a + i + Math.PI) * r, vortex.y + i * 0.4,
								vortex.z + Math.sin(a + i + Math.PI) * r, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
		}

		// Turbo Cannonball
		if (BALL_CHARGE.containsKey(id) && mode != MaxSteelMode.CANNON) {
			BALL_CHARGE.remove(id);
			MaxSteelVisuals.cannonCharge(p, 0L, 0);
		}
		if (cannonballing(p)) {
			Vec3 dir = BALL_DIR.getOrDefault(id, p.getLookAngle());
			p.setDeltaMovement(dir.scale(MaxSteelConfig.CANNONBALL_SPEED));
			p.hurtMarked = true;
			p.resetFallDistance();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 6, 0.4, 0.4, 0.4, 0.05);
			level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
			boolean hitEnemy = !AbilityHelpers.enemiesAround(p, p.position().add(0, 1, 0), 1.6).isEmpty();
			if (hitEnemy || p.horizontalCollision || p.verticalCollision && dir.y < -0.2 || now + 1 >= BALL_FLYING_UNTIL.get(id)) {
				cannonballImpact(p);
			}
		} else if (BALL_FLYING_UNTIL.containsKey(id)) {
			cannonballImpact(p); // timed out on the last tick
		}

		// Brace / Spike Guard shimmer
		if (bracing(p) && p.tickCount % 4 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.6, 0.4, 0.0);
		}
		if (spikeGuarded(p) && p.tickCount % 4 == 0) {
			level.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.6, 0.4, 0.05);
		}

		// Scuba passive: fast, sure swimming
		if (mode == MaxSteelMode.SCUBA && p.isInWaterOrBubble() && p.tickCount % 20 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 40, 0, false, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, false, false, false));
		}
	}
}
