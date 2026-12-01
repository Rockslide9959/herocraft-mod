package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk IX INFERNO moveset ({@code mark_9}, ids {@code e2mk9_*}; every number a named constant here so the user
 * can tune it -- the damage numbers are placeholders at or above the Mk VIII's). It replaces the old comic kit ({@code IronManMark9},
 * {@code mk9_*}).
 * <pre>
 *   R        Fire Blast         an orange-pink plasma bolt from a random palm; sets the target alight
 *   Shift+R  Inferno Stream     HOLD: a flamethrower beam, damage every half second, builds Heat fast; BeamClash
 *   G        Magma Fist         a molten punch with a small fire burst
 *   Shift+G  Molten Lash        a lava whip arc that yanks the first enemy to you
 *   Z        Magma Bomb         a lobbed bomb: burst + a burning patch for 5 s
 *   Shift+Z  Hellfire Nova      ULTIMATE: needs half the Heat bar; dumps it all as an exploding fire tornado (scales with Heat, White-Hot x1.5)
 *   X        Afterburner        a fire-trail dash; the trail burns
 *   Shift+X  Eruption Leap      blast up, slam down, a ring of lava geysers launches what is round you
 *   V        Thermal Siphon     pulls heat from fire / lava / burning mobs near you: puts them out, refills reactor and Heat
 *   Shift+V  Heat Dump          a cone of scalding steam that blinds; vents all Heat and ends White-Hot safely
 *   hold C   Reactor Overload   held 1 s: the next hit x2 (the shared Era I overload)
 *   Shift + hold C              Sentry Mode ({@link SentryShiftC})
 * </pre>
 *
 * <p><b>Heat</b> (0-100, a Meter under Reactor): the fire moves build it, standing in fire or lava builds it fast, it cools slowly
 * otherwise. Full = <b>White-Hot</b> for {@link #WHITE_HOT_TICKS}: fire moves x{@link #WHITE_HOT_MULTIPLIER} and leave burning ground;
 * when it runs out the suit <b>overheats</b> (every move locked for {@link #OVERHEAT_TICKS}) unless Heat Dump vented it first.
 *
 * <p>Passives: Inferno Plating (fire / lava immunity, {@code IronManDamage}), Lava Diving (fly and swim through lava at full flight
 * speed, no lava fog -- {@code client.ironman.IronManMk9Client}), Heat Shield (fireballs bounce back at their shooter).
 *
 * <p>Burning ground and geysers are VISUAL fire + damage only -- no fire or lava block is ever placed. All running state is static
 * (players by UUID, patches / bombs as positions + dimension keys), cleared in {@code ServerStateReset} and on logout.
 */
public final class EraTwoMk9Moves {
	public static final String SUIT = "mark_9";

	// ------------------------------------------------------------------ flight / passives
	public static final double FLIGHT_CRUISE_BPS = 15.0; // v0.17.7 (user) flight table: 15 / 35 / 55 (IronManSuits)
	public static final double FLIGHT_SPRINT_BPS = 35.0;
	public static final double BOOST_BPS = 55.0;
	public static final float MELEE = 7f;
	/** Lava Diving: swim through lava at the suit's own cruise / sprint flight speed. */
	public static final double LAVA_SWIM_CRUISE_BPT = FLIGHT_CRUISE_BPS / 20.0;
	public static final double LAVA_SWIM_SPRINT_BPT = FLIGHT_SPRINT_BPS / 20.0;
	/** Heat Shield: fireballs within this many blocks heading at you bounce back. */
	public static final double HEAT_SHIELD_RADIUS = 3.0;
	/** A deflected fireball flies back this much faster than it came. */
	public static final double HEAT_SHIELD_SPEED_FACTOR = 1.25;

	// ------------------------------------------------------------------ Heat
	public static final float HEAT_MAX = 100f;
	public static final float LAVA_HEAT_PER_SECOND = 15f;
	public static final float FIRE_HEAT_PER_SECOND = 8f;
	public static final float VENT_PER_SECOND = 2f;
	public static final float WET_VENT_PER_SECOND = 8f;
	/** Per point of fire damage from an attacker (blaze / ghast fire) the plating shrugs off. */
	public static final float HIT_HEAT_PER_DAMAGE = 1.5f;
	public static final int WHITE_HOT_TICKS = 10 * 20;
	public static final float WHITE_HOT_MULTIPLIER = 1.5f;
	public static final int OVERHEAT_TICKS = 3 * 20;
	/** White-Hot burning ground: a patch where a fire move lands. */
	public static final double SCORCH_RADIUS = 1.5;
	public static final int SCORCH_TICKS = 3 * 20;
	public static final float SCORCH_DAMAGE = 3f;
	/** Every burning patch hits what stands in it this often. */
	public static final int PATCH_HIT_EVERY = 10;

	// ------------------------------------------------------------------ R
	public static final String BLAST_ID = "e2mk9_fire_blast";
	public static final float BLAST_DAMAGE = 18f;
	public static final int BLAST_FIRE_TICKS = 4 * 20;
	public static final int BLAST_COOLDOWN_TICKS = 15; // v0.17.7 (user): 0.75 s, like every Repulsor Blast from the Mk VI up
	public static final float BLAST_ENERGY = 10f;
	public static final float BLAST_HEAT = 4f;
	public static final double BLAST_RANGE = 40.0;
	public static final double BLAST_KNOCK = 0.5;
	/** The bolt's beam kind (orange-pink plasma; 36 -- 31-35 are the Mk VIII's). */
	public static final int BEAM_BLAST = 36;
	public static final String STREAM_ID = "e2mk9_inferno_stream";
	public static final float STREAM_DAMAGE = 12f;
	public static final int STREAM_HIT_EVERY = 10;
	public static final int STREAM_FIRE_TICKS = 5 * 20;
	public static final double STREAM_RANGE = 10.0;
	public static final double STREAM_HALF_ANGLE = 18.0;
	public static final float STREAM_ENERGY = 5f;
	public static final float STREAM_ENERGY_PER_SECOND = 8f;
	public static final float STREAM_HEAT_PER_SECOND = 15f;
	public static final float STREAM_CLASH_POWER = 1.2f;
	public static final int STREAM_COLOUR = 0xFF6A3C;
	/** The held flamethrower's beam kind (re-sent every 2 ticks). */
	public static final int BEAM_STREAM = 37;

	// ------------------------------------------------------------------ G
	public static final String FIST_ID = "e2mk9_magma_fist";
	public static final float FIST_DAMAGE = 21f; // v0.17.7 unified kit: between the Mk 6 Haymaker (18) and the Mk 7 Pulse Fist (24)
	public static final float FIST_BURST_DAMAGE = 8f;
	public static final double FIST_REACH = 4.0;
	public static final double FIST_BURST_RADIUS = 2.5;
	public static final int FIST_HIT_DELAY = 3;
	public static final int FIST_COOLDOWN_TICKS = 30;
	public static final float FIST_ENERGY = 12f;
	public static final float FIST_HEAT = 6f;
	public static final String LASH_ID = "e2mk9_molten_lash";
	public static final float LASH_DAMAGE = 18f;
	public static final double LASH_REACH = 10.0;
	public static final double LASH_HALF_ANGLE = 30.0;
	public static final int LASH_HIT_DELAY = 4;
	public static final double LASH_YANK = 1.1;
	public static final int LASH_COOLDOWN_TICKS = 5 * 20;
	public static final float LASH_ENERGY = 15f;
	public static final float LASH_HEAT = 6f;

	// ------------------------------------------------------------------ Z
	public static final String BOMB_ID = "e2mk9_magma_bomb";
	public static final float BOMB_DAMAGE = 24f;
	public static final double BOMB_RADIUS = 3.5;
	public static final double BOMB_SPEED = 1.1;
	public static final int BOMB_FUSE_TICKS = 3 * 20;
	public static final double PATCH_RADIUS = 2.5;
	public static final int PATCH_TICKS = 5 * 20;
	public static final float PATCH_DAMAGE = 4f;
	public static final int BOMB_COOLDOWN_TICKS = 6 * 20;
	public static final float BOMB_ENERGY = 20f;
	public static final float BOMB_HEAT = 8f;
	public static final String NOVA_ID = "e2mk9_hellfire_nova";
	/** The Nova needs at least this much Heat (half the bar). */
	// v0.17.7 unified kit: the Nova is the Shift+G close-combat AoE now -- always usable, the Heat it dumps adds to it
	public static final float NOVA_MIN_HEAT = 0f;
	public static final float NOVA_BASE_DAMAGE = 23f;
	public static final float NOVA_DAMAGE_PER_HEAT = 0.3f;
	public static final double NOVA_RADIUS = 6.0;
	/** The tornado spins this long (pulling enemies in, small hits) before it explodes. */
	public static final int NOVA_TORNADO_TICKS = 20;
	public static final float NOVA_TORNADO_DAMAGE = 4f;
	public static final double NOVA_PULL = 0.35;
	public static final double NOVA_KNOCK = 2.2;
	public static final double NOVA_LIFT = 0.9;
	public static final int NOVA_COOLDOWN_TICKS = 8 * 20;
	public static final float NOVA_ENERGY = 20f;

	// ------------------------------------------------------------------ X
	public static final String BURNER_ID = "e2mk9_afterburner";
	public static final double BURNER_SPEED = 1.8;
	public static final int BURNER_TICKS = 8;
	public static final double TRAIL_RADIUS = 1.2;
	public static final int TRAIL_TICKS = 3 * 20;
	public static final float TRAIL_DAMAGE = 4f;
	public static final int BURNER_COOLDOWN_TICKS = 3 * 20;
	public static final float BURNER_ENERGY = 12f;
	public static final float BURNER_HEAT = 5f;
	public static final String LEAP_ID = "e2mk9_eruption_leap";
	public static final double LEAP_RISE = 1.4;
	/** Through lava the leap drives you up this many blocks a tick until your feet clear the surface (lava drag eats a single kick). */
	public static final double LEAP_LAVA_RISE = 1.0;
	public static final int LEAP_MAX_DRIVE_TICKS = 24;
	/** The leap turns into the slam this many ticks after the launch (or at the top of the arc). */
	public static final int LEAP_RISE_TICKS = 12;
	public static final double SLAM_SPEED = 2.5;
	public static final float SLAM_DAMAGE = 20f;
	public static final double SLAM_RADIUS = 5.0;
	public static final int GEYSER_COUNT = 6;
	public static final double GEYSER_RING_RADIUS = 4.0;
	public static final double GEYSER_RADIUS = 1.6;
	public static final float GEYSER_DAMAGE = 10f;
	public static final double GEYSER_LAUNCH = 1.2;
	public static final int LEAP_COOLDOWN_TICKS = 10 * 20;
	public static final float LEAP_ENERGY = 25f;
	public static final float LEAP_HEAT = 10f;

	// ------------------------------------------------------------------ V
	public static final String SIPHON_ID = "e2mk9_thermal_siphon";
	public static final double SIPHON_RADIUS = 8.0;
	public static final int SIPHON_MAX_SOURCES = 12;
	public static final float SIPHON_HEAT_PER_SOURCE = 6f;
	public static final float SIPHON_MAX_HEAT = 40f;
	public static final float SIPHON_ENERGY_PER_SOURCE = 10f;
	public static final float SIPHON_BURN_DAMAGE = 6f;
	public static final int SIPHON_COOLDOWN_TICKS = 8 * 20;
	public static final String DUMP_ID = "e2mk9_heat_dump";
	public static final float DUMP_BASE_DAMAGE = 10f;
	public static final float DUMP_DAMAGE_PER_HEAT = 0.2f;
	public static final double DUMP_RANGE = 8.0;
	public static final double DUMP_HALF_ANGLE = 35.0;
	public static final int DUMP_BLIND_TICKS = 3 * 20;
	public static final int DUMP_COOLDOWN_TICKS = 8 * 20;
	public static final float DUMP_ENERGY = 10f;

	// ------------------------------------------------------------------ C
	public static final String C_ID = "e2mk9_c";
	public static final String OVERLOAD_ID = "e2mk9_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 60f;

	// ------------------------------------------------------------------ synced flags (abilityReadyAt, "mark_9/<key>")
	public static final String WHITE_HOT_KEY = "e2mk9_white_hot_until";
	public static final String OVERHEAT_KEY = "e2mk9_overheat_until";
	public static final String STREAM_KEY = "e2mk9_stream_on";

	/** The skin's pink-red / orange. */
	private static final DustParticleOptions PINK = new DustParticleOptions(new org.joml.Vector3f(1f, 0.35f, 0.42f), 1.4f);
	private static final DustParticleOptions ORANGE = new DustParticleOptions(new org.joml.Vector3f(1f, 0.5f, 0.15f), 1.2f);
	private static final DustParticleOptions WHITE_HOT = new DustParticleOptions(new org.joml.Vector3f(1f, 0.9f, 0.85f), 1.0f);
	private static final DustParticleOptions STEAM = new DustParticleOptions(new org.joml.Vector3f(0.92f, 0.92f, 0.95f), 1.6f);

	/** Per-player running state. */
	static final class S {
		float heat;
		float synced = -1f;
		long whiteHotUntil;
		long overheatUntil;
		boolean stream;
		long streamStart;
		int burnerLeft;
		Vec3 burnerDir = Vec3.ZERO;
		int leapPhase; // 0 none, 1 driving up through lava, 2 rising, 3 slamming
		long leapStart;
		int leapDrive;
		long noFallUntil;
		boolean nova;
		long novaStart;
		float novaDamage;
		boolean cHeld;
		long cDownAt;
		boolean cOverloadDone;
	}

	/** A burning patch on the ground (magma bomb, afterburner trail, White-Hot scorch). Visual fire + damage only. */
	record Patch(UUID owner, ResourceKey<Level> dim, Vec3 centre, double radius, long born, long until, float damage) {
	}

	/** A Magma Bomb in flight (a simulated point). */
	static final class Bomb {
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		Vec3 vel;
		final long born;
		final float damage;
		final boolean whiteHot;

		Bomb(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, long born, float damage, boolean whiteHot) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
			this.born = born;
			this.damage = damage;
			this.whiteHot = whiteHot;
		}
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();
	private static final List<Patch> PATCHES = new ArrayList<>();
	private static final List<Bomb> BOMBS = new ArrayList<>();
	private static boolean initialized;

	private EraTwoMk9Moves() {
	}

	/** Mod init (IronManEraOne.initialize): the server tick, logout cleanup. */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraTwoMk9Moves::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	static void init() {
		com.projecthero.mod.ironman.IronManSprintBoost.register(SUIT, BOOST_BPS);
		IronManEraOne.register(BLAST_ID, guarded((p, suit, m) -> fireBlast(p)));
		IronManEraOne.register(STREAM_ID, (p, suit, m, pressed) -> streamKey(p, pressed));
		IronManEraOne.register(FIST_ID, guarded((p, suit, m) -> magmaFist(p)));
		IronManEraOne.register(LASH_ID, guarded((p, suit, m) -> moltenLash(p)));
		IronManEraOne.register(BOMB_ID, guarded((p, suit, m) -> magmaBomb(p)));
		IronManEraOne.register(NOVA_ID, guarded((p, suit, m) -> hellfireNova(p)));
		IronManEraOne.register(BURNER_ID, guarded((p, suit, m) -> afterburner(p)));
		IronManEraOne.register(LEAP_ID, guarded((p, suit, m) -> eruptionLeap(p)));
		IronManEraOne.register(SIPHON_ID, guarded((p, suit, m) -> thermalSiphon(p, suit)));
		IronManEraOne.register(DUMP_ID, guarded((p, suit, m) -> heatDump(p)));
		IronManEraOne.register(C_ID, EraTwoMk9Moves::cKey);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** A TAP move refused (no cooldown, no energy) while the suit is overheated. */
	private static IronManEraOne.Handler guarded(EraOneMk3Moves.TapMove move) {
		return (p, suit, m, pressed) -> {
			if (!pressed) {
				return false;
			}
			if (overheated(p)) {
				refuseOverheated(p);
				return false;
			}
			return move.fire(p, suit, m);
		};
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		PLAYERS.clear();
		PATCHES.clear();
		BOMBS.clear();
	}

	private static void forget(UUID id) {
		PLAYERS.remove(id);
		PATCHES.removeIf(p -> p.owner().equals(id));
		BOMBS.removeIf(b -> b.owner.equals(id));
	}

	static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static S peek(Player p) {
		return p == null ? null : PLAYERS.get(p.getUUID());
	}

	static IronManSuit mk9() {
		return IronManSuits.byId(SUIT);
	}

	/** Wearing the Mk IX with its chestplate on (either side). */
	public static boolean wearing(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, SUIT);
	}

	/** Wearing all four pieces (the plating's immunity, Lava Diving and the Heat Shield need the whole suit). Either side. */
	public static boolean fullSuit(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && IronManArmor.wearingFullSuit(p, SUIT);
	}

	static boolean working(ServerPlayer p) {
		return wearing(p) && p.isAlive() && !IronManIntegrity.disabled(p, SUIT) && !IronManEnergy.brownedOut(p, SUIT);
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk9." + key, args), true);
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

	private static void syncKey(ServerPlayer p, String key, Long want) {
		String k = SUIT + "/" + key;
		TonyStarkState st = TonyStark.state(p);
		if (java.util.Objects.equals(st.abilityReadyAt.get(k), want)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (want == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, want);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static long flag(TonyStarkState state, String key) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(SUIT + "/" + key, 0L);
	}

	// ================================================================== Heat

	/** Server: the Heat (0..100). While White-Hot it reads the time left as a share of the bar. */
	public static float heat(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0f : s.heat;
	}

	/** Client / any side: the synced Heat (the HUD Meter). */
	public static float syncedHeat(Player p) {
		Float v = p.getAttachedOrElse(ModAttachments.IRON_MAN_HEAT_SINK, 0f);
		return v == null ? 0f : v;
	}

	/** Either side: when White-Hot ends (synced), or 0. */
	public static long whiteHotUntil(TonyStarkState state) {
		return flag(state, WHITE_HOT_KEY);
	}

	/** Either side: when the overheat lockout ends (synced), or 0. */
	public static long overheatUntil(TonyStarkState state) {
		return flag(state, OVERHEAT_KEY);
	}

	/** Either side: is the Inferno Stream lit (synced, for the HUD's R box)? */
	public static boolean streamSynced(TonyStarkState state) {
		return flag(state, STREAM_KEY) != 0L;
	}

	public static boolean whiteHot(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.whiteHotUntil > p.level().getGameTime();
	}

	public static boolean overheated(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.overheatUntil > p.level().getGameTime();
	}

	/** The fire moves' multiplier: x{@link #WHITE_HOT_MULTIPLIER} while White-Hot. */
	public static float fireMultiplier(ServerPlayer p) {
		return whiteHot(p) ? WHITE_HOT_MULTIPLIER : 1f;
	}

	/** Set the Heat; reaching full turns the suit White-Hot. While White-Hot or overheated the bar is driven by the clock instead. */
	public static void setHeat(ServerPlayer p, float value) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (s.whiteHotUntil > now || s.overheatUntil > now) {
			return;
		}
		s.heat = Math.max(0f, Math.min(HEAT_MAX, value));
		if (s.heat >= HEAT_MAX - 1.0e-3f) {
			startWhiteHot(p, s, now);
		}
		sync(p, s);
	}

	public static void addHeat(ServerPlayer p, float delta) {
		if (delta != 0f) {
			setHeat(p, heat(p) + delta);
		}
	}

	private static void startWhiteHot(ServerPlayer p, S s, long now) {
		s.heat = HEAT_MAX;
		s.whiteHotUntil = now + WHITE_HOT_TICKS;
		syncKey(p, WHITE_HOT_KEY, s.whiteHotUntil);
		say(p, "white_hot");
		IronManSounds.play(p, IronManSounds.REPULSOR_READY, 0.8f, 0.6f);
		EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.BLAZE_SHOOT, 1.0f, 0.5f);
	}

	/** End White-Hot. {@code vented} = Heat Dump / the Nova (no overheat); else the overheat lockout starts. */
	private static void endWhiteHot(ServerPlayer p, S s, long now, boolean vented) {
		s.whiteHotUntil = 0L;
		syncKey(p, WHITE_HOT_KEY, null);
		s.heat = 0f;
		if (!vented) {
			s.overheatUntil = now + OVERHEAT_TICKS;
			syncKey(p, OVERHEAT_KEY, s.overheatUntil);
			stopStream(p, s, true);
			say(p, "overheat", OVERHEAT_TICKS / 20);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.6f, 1.2f);
			EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.6f);
		}
		sync(p, s);
	}

	/** Vent everything (Heat Dump / the Nova): the bar to 0 and White-Hot ends safely. */
	static void ventAll(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (s.whiteHotUntil > now) {
			endWhiteHot(p, s, now, true);
		} else {
			s.heat = 0f;
			sync(p, s);
		}
	}

	private static void sync(ServerPlayer p, S s) {
		float shown = s.heat;
		if (Math.abs(shown - s.synced) >= 0.5f || shown == 0f && s.synced != 0f || shown >= HEAT_MAX && s.synced < HEAT_MAX) {
			s.synced = shown;
			p.setAttached(ModAttachments.IRON_MAN_HEAT_SINK, shown);
		}
	}

	private static void refuseOverheated(ServerPlayer p) {
		say(p, "overheated");
		EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
	}

	/**
	 * {@code IronManDamage}: the full Mk IX just shrugged off a fire hit. Fire an attacker threw (blaze / ghast fire) heats the bar; the
	 * environment (lava, fire blocks, burning) is counted by the tick instead.
	 */
	public static void onFireShrugged(ServerPlayer p, DamageSource source, float amount) {
		if (source.getEntity() != null && SUIT.equals(IronManArmor.wornSuitId(p))) {
			addHeat(p, amount * HIT_HEAT_PER_DAMAGE);
		}
	}

	/** A fire move landed at {@code at}: while White-Hot it leaves a patch of burning ground. */
	private static void scorch(ServerPlayer p, Vec3 at) {
		if (whiteHot(p)) {
			long now = p.level().getGameTime();
			Vec3 ground = EraOneMk34Access.groundAt(p, at);
			PATCHES.add(new Patch(p.getUUID(), p.level().dimension(), ground, SCORCH_RADIUS, now, now + SCORCH_TICKS, SCORCH_DAMAGE));
		}
	}

	// ================================================================== passives

	/** Lava Diving: the swim speed through lava in blocks a tick (the suit's cruise / sprint flight speed). Either side. */
	public static double lavaSwimSpeed(boolean sprinting) {
		return sprinting ? LAVA_SWIM_SPRINT_BPT : LAVA_SWIM_CRUISE_BPT;
	}

	/** Lava Diving: does {@code viewer} see clearly through lava (the lava fog removed)? The client's fog hook asks this. */
	public static boolean clearLavaVision(Player viewer) {
		return fullSuit(viewer);
	}

	/** Feet (or body) in lava, by the block (the server's {@code isInLava} lags a tick behind a fast rise). */
	public static boolean inLava(Player p) {
		Level level = p.level();
		return level.getFluidState(BlockPos.containing(p.getX(), p.getY() + 0.1, p.getZ())).is(FluidTags.LAVA)
				|| level.getFluidState(BlockPos.containing(p.getX(), p.getY() + 0.9, p.getZ())).is(FluidTags.LAVA);
	}

	/**
	 * Heat Shield: every fireball (ghast, blaze, dispenser -- {@link Fireball}) within {@link #HEAT_SHIELD_RADIUS} heading at the full
	 * suit that isn't the wearer's or a squadmate's bounces straight back at whoever threw it (or back the way it came) and is the
	 * wearer's now. Returns how many bounced. Public for the tests.
	 */
	public static int heatShield(ServerPlayer p) {
		if (!fullSuit(p) || IronManIntegrity.disabled(p, SUIT)) {
			return 0;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		int n = 0;
		for (Fireball fb : level.getEntitiesOfClass(Fireball.class, p.getBoundingBox().inflate(HEAT_SHIELD_RADIUS))) {
			Entity shooter = fb.getOwner();
			if (shooter == p || shooter != null && !HeroTargets.canHarm(p, shooter) && shooter instanceof Player) {
				continue;
			}
			Vec3 v = fb.getDeltaMovement();
			Vec3 toMe = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(fb.position());
			if (v.lengthSqr() > 1.0e-6 && v.dot(toMe) <= 0) {
				continue; // flying away already
			}
			double speed = Math.max(0.6, v.length()) * HEAT_SHIELD_SPEED_FACTOR;
			Vec3 back = shooter != null && shooter.isAlive()
					? shooter.position().add(0, shooter.getBbHeight() * 0.5, 0).subtract(fb.position()).normalize()
					: (v.lengthSqr() > 1.0e-6 ? v.normalize().scale(-1) : p.getLookAngle());
			fb.setDeltaMovement(back.scale(speed));
			((AbstractHurtingProjectile) fb).accelerationPower = Math.abs(((AbstractHurtingProjectile) fb).accelerationPower);
			fb.setOwner(p);
			fb.hurtMarked = true;
			level.sendParticles(PINK, fb.getX(), fb.getY(), fb.getZ(), 8, 0.2, 0.2, 0.2, 0.0);
			level.sendParticles(ParticleTypes.FLAME, fb.getX(), fb.getY(), fb.getZ(), 6, 0.15, 0.15, 0.15, 0.05);
			EraOneMk34Access.soundAt(level, fb.position(), SoundEvents.FIRECHARGE_USE, 0.8f, 1.6f);
			n++;
		}
		return n;
	}

	// ================================================================== R

	/** R: an orange-pink plasma bolt from a random palm -- {@link #BLAST_DAMAGE} and fire to the first thing on the aim. */
	static boolean fireBlast(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), BLAST_RANGE).normalize();
		List<LivingEntity> hits = EraOneMk34Access.beam(p, from, dir, BLAST_RANGE, 0.6, false, BEAM_BLAST, 0f, 0.0);
		LivingEntity direct = hits.isEmpty() ? null : hits.get(0);
		Vec3 end = direct != null ? EraOneMk34Access.centre(direct) : from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, BLAST_RANGE)));
		if (direct != null) {
			EraOneMk34Access.burn(p, direct, BLAST_DAMAGE * fireMultiplier(p), BLAST_FIRE_TICKS);
			EraOneMk34Access.shove(direct, from, BLAST_KNOCK, 0.12);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(PINK, end.x, end.y, end.z, 10, 0.25, 0.25, 0.25, 0.0);
		level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 12, 0.25, 0.25, 0.25, 0.06);
		level.sendParticles(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, 6, 0.05, 0.05, 0.05, 0.03);
		scorch(p, end);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK9I_BLAST_LEFT : IronManAbilityFx.MK9I_BLAST, IronManAbilityFx.MK9I_SHOT_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BLAZE_SHOOT, 0.8f, 0.9f + p.getRandom().nextFloat() * 0.15f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.6f, 0.75f);
		addHeat(p, BLAST_HEAT);
		return true;
	}

	/** Shift+R (HOLD): the press lights the stream (the router pays {@link #STREAM_ENERGY}); it drains per second; the release stops it. */
	private static boolean streamKey(ServerPlayer p, boolean pressed) {
		S s = state(p);
		if (!pressed) {
			stopStream(p, s, false);
			return false;
		}
		if (s.stream) {
			return false;
		}
		if (overheated(p)) {
			refuseOverheated(p);
			return false;
		}
		s.stream = true;
		s.streamStart = p.level().getGameTime();
		syncKey(p, STREAM_KEY, 1L);
		IronManSounds.move(p, IronManSounds.FLAMETHROWER_IGNITE, 1.0f, 0.85f);
		return true;
	}

	private static void stopStream(ServerPlayer p, S s, boolean choked) {
		if (!s.stream) {
			return;
		}
		s.stream = false;
		syncKey(p, STREAM_KEY, null);
		EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.FIRE_EXTINGUISH, choked ? 0.8f : 0.5f, choked ? 0.8f : 1.3f);
	}

	private static void tickStream(ServerPlayer p, S s, long now) {
		long age = now - s.streamStart;
		if (age > 0 && !IronManEraOne.drainTick(p, mk9(), STREAM_ID)) {
			stopStream(p, s, true);
			return;
		}
		Vec3 from = EraOneMk34Access.palm(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), STREAM_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, STREAM_RANGE);
		Vec3 end = from.add(dir.scale(len));
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, len, STREAM_CLASH_POWER, STREAM_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK9I_STREAM);
		addHeat(p, STREAM_HEAT_PER_SECOND / 20f);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: the clash draws the beam and settles it
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, end, BEAM_STREAM);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		for (int i = 0; i < 3; i++) {
			double t = 1.0 + p.getRandom().nextDouble() * (len - 1.0);
			Vec3 at = from.add(dir.scale(t));
			double spread = 0.08 * t;
			level.sendParticles(i == 0 ? PINK : ParticleTypes.FLAME, at.x, at.y, at.z, 2, spread, spread, spread, 0.02);
		}
		if (age % 10 == 0) {
			IronManSounds.move(p, IronManSounds.FLAMETHROWER, 0.8f, 0.85f);
		}
		if (age % STREAM_HIT_EVERY == 0) {
			float dmg = STREAM_DAMAGE * fireMultiplier(p);
			for (LivingEntity e : EraOneMk34Access.cone(p, from, dir, len, STREAM_HALF_ANGLE)) {
				EraOneMk34Access.burn(p, e, dmg, STREAM_FIRE_TICKS);
			}
			scorch(p, end);
		}
	}

	/** Gametests / HUD: is the Inferno Stream lit (server)? */
	public static boolean streaming(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.stream;
	}

	// ================================================================== G

	/** G: a molten punch -- {@link #FIST_DAMAGE} + fire to what's in front, then a small fire burst round the fist. */
	static boolean magmaFist(ServerPlayer p) {
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9_MAGMA_FIST, 12);
		EraOneMk34Access.sound(p, SoundEvents.FIRECHARGE_USE, 0.7f, 0.7f);
		addHeat(p, FIST_HEAT);
		final float mult = fireMultiplier(p);
		EraOneMk34Access.later(p, FIST_HIT_DELAY, w -> {
			if (!wearing(w)) {
				return;
			}
			punch(w, mult);
		});
		return true;
	}

	/** The Magma Fist's hit (public for the tests: lands it now with {@code mult}). Returns the burst centre. */
	public static Vec3 punch(ServerPlayer w, float mult) {
		ServerLevel level = EraOneMk34Access.level(w);
		Vec3 eye = w.getEyePosition();
		Vec3 look = w.getLookAngle();
		Vec3 fist = eye.add(look.scale(1.4)).add(0, -0.35, 0);
		LivingEntity e = EraOneMk34Access.target(w, FIST_REACH);
		if (e == null) {
			List<LivingEntity> in = EraOneMk34Access.cone(w, eye, look, FIST_REACH, 40.0);
			e = in.isEmpty() ? null : in.get(0);
		}
		if (e != null) {
			EraOneMk34Access.burn(w, e, FIST_DAMAGE * mult, 100);
			EraOneMk34Access.shove(e, w.position(), 1.4, 0.3);
			fist = EraOneMk34Access.centre(e);
		}
		for (LivingEntity o : EraOneMk34Access.around(w, fist, FIST_BURST_RADIUS)) {
			if (o != e) {
				EraOneMk34Access.burn(w, o, FIST_BURST_DAMAGE * mult, 60);
			}
		}
		level.sendParticles(ParticleTypes.LAVA, fist.x, fist.y, fist.z, 6, 0.2, 0.2, 0.2, 0.0);
		level.sendParticles(ParticleTypes.FLAME, fist.x, fist.y, fist.z, 18, 0.35, 0.35, 0.35, 0.12);
		level.sendParticles(PINK, fist.x, fist.y, fist.z, 10, 0.4, 0.4, 0.4, 0.0);
		EraOneMk34Access.sound(w, IronManSounds.PUNCH, 1.0f, 0.75f);
		EraOneMk34Access.soundAt(level, fist, SoundEvents.FIRECHARGE_USE, 0.6f, 1.2f);
		scorch(w, fist);
		return fist;
	}

	/** Shift+G: a lava whip cracked along the aim -- the first enemy in a {@link #LASH_REACH}-block arc takes the hit and is yanked to you. */
	static boolean moltenLash(ServerPlayer p) {
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9_LASH, 14);
		EraOneMk34Access.sound(p, SoundEvents.FIRECHARGE_USE, 0.8f, 0.6f);
		addHeat(p, LASH_HEAT);
		final float mult = fireMultiplier(p);
		for (int t = 1; t < LASH_HIT_DELAY; t++) {
			EraOneMk34Access.later(p, t, w -> {
				Vec3 h = EraOneMk34Access.palm(w);
				EraOneMk34Access.level(w).sendParticles(ParticleTypes.DRIPPING_LAVA, h.x, h.y, h.z, 3, 0.1, 0.1, 0.1, 0.0);
			});
		}
		EraOneMk34Access.later(p, LASH_HIT_DELAY, w -> {
			if (wearing(w)) {
				lash(w, mult);
			}
		});
		return true;
	}

	/** The Molten Lash's crack (public for the tests). Returns what it caught, or null. */
	public static LivingEntity lash(ServerPlayer w, float mult) {
		ServerLevel level = EraOneMk34Access.level(w);
		Vec3 eye = w.getEyePosition().add(0, -0.35, 0);
		Vec3 look = w.getLookAngle();
		List<LivingEntity> in = EraOneMk34Access.cone(w, eye, look, LASH_REACH, LASH_HALF_ANGLE);
		in.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(w)));
		LivingEntity caught = in.isEmpty() ? null : in.get(0);
		Vec3 tip = eye.add(look.scale(LASH_REACH));
		if (caught != null) {
			EraOneMk34Access.burn(w, caught, LASH_DAMAGE * mult, 100);
			tip = EraOneMk34Access.centre(caught);
			Vec3 pull = w.position().subtract(caught.position());
			Vec3 flat = new Vec3(pull.x, 0, pull.z);
			if (flat.lengthSqr() > 1.0e-4) {
				double resist = caught instanceof Mob m && EraOneMk5Moves.boss(m) ? 0.2 : 1.0;
				caught.setDeltaMovement(flat.normalize().scale(LASH_YANK * resist).add(0, 0.35 * resist, 0));
				caught.hurtMarked = true;
			}
			scorch(w, tip);
		}
		// the lash: a glowing pink-orange line from the hand to the tip, sagging a little
		Vec3 hand = EraOneMk34Access.palm(w);
		int n = (int) Math.max(6, hand.distanceTo(tip) * 3);
		for (int k = 0; k <= n; k++) {
			double f = k / (double) n;
			Vec3 at = hand.lerp(tip, f).add(0, -Math.sin(f * Math.PI) * 0.4, 0);
			level.sendParticles(k % 3 == 0 ? ParticleTypes.FLAME : k % 2 == 0 ? ORANGE : PINK, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		level.sendParticles(ParticleTypes.LAVA, tip.x, tip.y, tip.z, 4, 0.2, 0.2, 0.2, 0.0);
		EraOneMk34Access.sound(w, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
		EraOneMk34Access.soundAt(level, tip, SoundEvents.FIRECHARGE_USE, 0.6f, 1.6f);
		return caught;
	}

	// ================================================================== Z

	/** Z: a lobbed molten bomb -- bursts on a block, a mob or at {@link #BOMB_FUSE_TICKS}, then a burning patch. */
	static boolean magmaBomb(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 from = EraOneMk34Access.palm(p);
		Vec3 vel = look.scale(BOMB_SPEED).add(0, 0.35, 0);
		BOMBS.add(new Bomb(p.getUUID(), p.level().dimension(), from, vel, p.level().getGameTime(), BOMB_DAMAGE * fireMultiplier(p), whiteHot(p)));
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9_LOB, 12);
		EraOneMk34Access.sound(p, SoundEvents.FIRECHARGE_USE, 0.8f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.LAVA_POP, 0.8f, 1.2f);
		addHeat(p, BOMB_HEAT);
		return true;
	}

	/** The Nova's explosion damage for {@code heat} spent: {@link #NOVA_BASE_DAMAGE} + {@link #NOVA_DAMAGE_PER_HEAT} x Heat, x1.5 White-Hot. */
	public static float novaDamage(float heat, boolean whiteHot) {
		float d = NOVA_BASE_DAMAGE + NOVA_DAMAGE_PER_HEAT * heat;
		return whiteHot ? d * WHITE_HOT_MULTIPLIER : d;
	}

	/**
	 * Shift+Z ULTIMATE: needs {@link #NOVA_MIN_HEAT}; dumps all Heat (White-Hot counts as a full bar and ends safely) into a fire tornado
	 * round you for {@link #NOVA_TORNADO_TICKS} that drags enemies in, then explodes for {@link #novaDamage}.
	 */
	static boolean hellfireNova(ServerPlayer p) {
		S s = state(p);
		if (s.nova) {
			return false;
		}
		boolean hot = whiteHot(p);
		float spent = hot ? HEAT_MAX : s.heat;
		if (spent < NOVA_MIN_HEAT - 1.0e-3f) {
			say(p, "nova_heat", Math.round(NOVA_MIN_HEAT));
			EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
			return false;
		}
		s.novaDamage = novaDamage(spent, hot);
		ventAll(p);
		s.nova = true;
		s.novaStart = p.level().getGameTime();
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_NOVA_CHARGE, NOVA_TORNADO_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BLAZE_AMBIENT, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 0.9f, 0.6f);
		return true;
	}

	private static void tickNova(ServerPlayer p, S s, long now) {
		long age = now - s.novaStart;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position();
		p.resetFallDistance();
		IronManAbilityFx.hold(p, IronManAbilityFx.MK9I_NOVA_CHARGE);
		// the tornado: spiralling flame / pink embers round you, widening as it spins
		float k = Math.min(1f, age / (float) NOVA_TORNADO_TICKS);
		for (int arm = 0; arm < 3; arm++) {
			for (int h = 0; h < 8; h++) {
				double ang = age * 0.5 + arm * (Math.PI * 2 / 3) + h * 0.35;
				double r = 0.8 + h * 0.35 * (0.5 + k);
				double y = h * 0.6;
				level.sendParticles(h % 2 == 0 ? ParticleTypes.FLAME : PINK, c.x + Math.cos(ang) * r, c.y + y, c.z + Math.sin(ang) * r,
						1, 0.03, 0.03, 0.03, 0.0);
			}
		}
		if (age % 4 == 0) {
			level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.3, c.z, 3, 1.2, 0.2, 1.2, 0.0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.FIRE_AMBIENT, 1.2f, 0.6f);
		}
		if (age % PATCH_HIT_EVERY == 0) {
			for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 1, 0), NOVA_RADIUS)) {
				EraOneMk34Access.burn(p, e, NOVA_TORNADO_DAMAGE, 60);
				EraOneMk34Access.pull(e, c.add(0, 1.5, 0), NOVA_PULL);
			}
		}
		if (age >= NOVA_TORNADO_TICKS) {
			s.nova = false;
			novaExplode(p, s.novaDamage);
		}
	}

	/** The Nova's explosion: {@code damage} to everything within {@link #NOVA_RADIUS}, thrown hard. Public for the tests. */
	public static int novaExplode(ServerPlayer p, float damage) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c, NOVA_RADIUS)) {
			if (EraOneMk34Access.burn(p, e, damage, 160)) {
				n++;
			}
			EraOneMk34Access.shove(e, c, NOVA_KNOCK, NOVA_LIFT);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 120, 1.0, 1.0, 1.0, 0.45);
		level.sendParticles(PINK, c.x, c.y, c.z, 80, NOVA_RADIUS * 0.3, 1.2, NOVA_RADIUS * 0.3, 0.0);
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.ring(level, c, NOVA_RADIUS * i / 4.0, ParticleTypes.FLAME, 24 + i * 14);
			EraOneMk34Access.groundRing(level, p.position(), NOVA_RADIUS * i / 4.0, 20 + i * 10);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_NOVA_BURST, IronManAbilityFx.MK9I_NOVA_BURST_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BLAZE_SHOOT, 1.5f, 0.5f);
		say(p, "nova", Math.round(damage));
		return n;
	}

	/** Gametests: is the Nova's tornado spinning? */
	public static boolean novaSpinning(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.nova;
	}

	/** Gametests: the explosion damage the spinning tornado will deal. */
	public static float novaPending(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0f : s.novaDamage;
	}

	// ================================================================== X

	/** X: a fast fire-trail dash along the look (grounded: never down); the trail burns for {@link #TRAIL_TICKS}. */
	static boolean afterburner(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		if (p.onGround() && look.y < 0) {
			look = new Vec3(look.x, 0, look.z);
			look = look.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : look.normalize();
		}
		S s = state(p);
		s.burnerDir = look.normalize();
		s.burnerLeft = BURNER_TICKS;
		p.setDeltaMovement(s.burnerDir.scale(BURNER_SPEED));
		p.hurtMarked = true;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_DASH, IronManAbilityFx.MK9I_DASH_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
		EraOneMk34Access.sound(p, IronManSounds.SUPERSONIC, 0.6f, 1.1f);
		addHeat(p, BURNER_HEAT);
		return true;
	}

	private static void tickBurner(ServerPlayer p, S s, long now) {
		s.burnerLeft--;
		p.setDeltaMovement(s.burnerDir.scale(BURNER_SPEED));
		p.hurtMarked = true;
		p.resetFallDistance();
		Vec3 at = p.position().add(0, 0.2, 0);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 10, 0.3, 0.4, 0.3, 0.02);
		level.sendParticles(PINK, at.x, at.y + 0.6, at.z, 4, 0.3, 0.3, 0.3, 0.0);
		trail(p, at, now);
	}

	/** One afterburner trail patch at {@code at} (public for the tests). */
	public static void trail(ServerPlayer p, Vec3 at, long now) {
		Vec3 ground = EraOneMk34Access.groundAt(p, at);
		if (ground.y < at.y - 3.0) {
			ground = at; // high in the air: the trail hangs where you flew
		}
		float dmg = TRAIL_DAMAGE * fireMultiplier(p);
		PATCHES.add(new Patch(p.getUUID(), p.level().dimension(), ground, TRAIL_RADIUS, now, now + TRAIL_TICKS, dmg));
	}

	/** Shift+X: blast straight up; at the top it turns into a slam; the landing raises a ring of lava geysers. */
	static boolean eruptionLeap(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		s.leapStart = now;
		if (inLava(p)) {
			s.leapPhase = 1;
			s.leapDrive = LEAP_MAX_DRIVE_TICKS;
			EraOneMk34Access.launch(p, new Vec3(p.getDeltaMovement().x * 0.3, LEAP_LAVA_RISE, p.getDeltaMovement().z * 0.3));
		} else {
			s.leapPhase = 2;
			EraOneMk34Access.launch(p, new Vec3(p.getDeltaMovement().x * 0.3, LEAP_RISE, p.getDeltaMovement().z * 0.3));
		}
		s.noFallUntil = now + 100;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 base = p.position();
		for (int i = 0; i < 8; i++) {
			level.sendParticles(ParticleTypes.FLAME, base.x, base.y + i * 0.5, base.z, 5, 0.25, 0.1, 0.25, 0.03);
		}
		level.sendParticles(ParticleTypes.LAVA, base.x, base.y, base.z, 10, 0.7, 0.1, 0.7, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_LEAP, IronManAbilityFx.MK9I_LEAP_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.8f);
		EraOneMk34Access.soundAt(level, base, SoundEvents.BLAZE_SHOOT, 1.0f, 0.6f);
		addHeat(p, LEAP_HEAT);
		return true;
	}

	private static void tickLeap(ServerPlayer p, S s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 v = p.getDeltaMovement();
		switch (s.leapPhase) {
			case 1 -> {
				// through lava: keep driving up until the feet clear the surface, then the open-air kick
				if (inLava(p) && --s.leapDrive > 0) {
					EraOneMk34Access.launch(p, new Vec3(v.x * 0.8, LEAP_LAVA_RISE, v.z * 0.8));
					level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.4, p.getZ(), 6, 0.35, 0.4, 0.35, 0.04);
					return;
				}
				s.leapPhase = 2;
				s.leapStart = now;
				EraOneMk34Access.launch(p, new Vec3(v.x * 0.8, LEAP_RISE, v.z * 0.8));
			}
			case 2 -> {
				level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
				if (now - s.leapStart >= LEAP_RISE_TICKS || v.y <= 0.05 && now - s.leapStart > 3) {
					s.leapPhase = 3;
					EraOneMk34Access.launch(p, new Vec3(v.x * 0.4, -SLAM_SPEED, v.z * 0.4));
					EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_SLAM_DIVE, 40);
					EraOneMk34Access.sound(p, IronManSounds.SUPERSONIC, 0.9f, 0.7f);
				}
			}
			case 3 -> {
				IronManAbilityFx.hold(p, IronManAbilityFx.MK9I_SLAM_DIVE);
				p.resetFallDistance();
				level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.0, p.getZ(), 6, 0.3, 0.6, 0.3, 0.02);
				level.sendParticles(PINK, p.getX(), p.getY() + 1.2, p.getZ(), 3, 0.3, 0.6, 0.3, 0.0);
				boolean landed = p.onGround() || p.isInWater() || inLava(p) || now - s.leapStart > 80;
				if (!landed) {
					if (v.y > -SLAM_SPEED * 0.8) {
						EraOneMk34Access.launch(p, new Vec3(v.x, -SLAM_SPEED, v.z));
					}
					return;
				}
				s.leapPhase = 0;
				slamLanding(p);
			}
			default -> s.leapPhase = 0;
		}
	}

	/** The Eruption Leap's landing: {@link #SLAM_DAMAGE} round you, then a ring of geysers (public for the tests). Returns geyser hits. */
	public static int slamLanding(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		float mult = fireMultiplier(p);
		Vec3 c = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), SLAM_RADIUS)) {
			EraOneMk34Access.burn(p, e, SLAM_DAMAGE * mult, 80);
			EraOneMk34Access.shove(e, c, 0.8, 0.3);
		}
		EraOneMk34Access.groundRing(level, c, SLAM_RADIUS * 0.5, 20);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.5, 0, 0.5, 0);
		level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.2, c.z, 20, 1.5, 0.2, 1.5, 0.0);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.7f);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9_ERUPTION, 12);
		// the geysers: a ring of lava columns -- they launch whatever stands on them
		int hits = 0;
		float yaw = p.getYRot() * (float) (Math.PI / 180.0);
		for (int i = 0; i < GEYSER_COUNT; i++) {
			double a = yaw + i * Math.PI * 2 / GEYSER_COUNT;
			Vec3 g = EraOneMk34Access.groundAt(p, c.add(-Math.sin(a) * GEYSER_RING_RADIUS, 1.0, Math.cos(a) * GEYSER_RING_RADIUS));
			for (LivingEntity e : EraOneMk34Access.around(p, g.add(0, 0.8, 0), GEYSER_RADIUS)) {
				if (EraOneMk34Access.burn(p, e, GEYSER_DAMAGE * mult, 80)) {
					hits++;
				}
				double resist = e instanceof Mob m && EraOneMk5Moves.boss(m) ? 0.2 : 1.0;
				e.setDeltaMovement(e.getDeltaMovement().x * 0.3, GEYSER_LAUNCH * resist, e.getDeltaMovement().z * 0.3);
				e.hurtMarked = true;
			}
			geyserColumn(p, g);
			scorch(p, g);
		}
		return hits;
	}

	private static void geyserColumn(ServerPlayer p, Vec3 g) {
		for (int t = 0; t < 10; t += 2) {
			final int tt = t;
			EraOneMk34Access.later(p, t, w -> {
				ServerLevel level = EraOneMk34Access.level(w);
				double top = Math.min(4.0, 1.0 + tt * 0.5);
				for (double y = 0; y <= top; y += 0.4) {
					level.sendParticles(y > top - 0.8 ? ParticleTypes.LAVA : ParticleTypes.FLAME, g.x, g.y + y, g.z, 2, 0.18, 0.05, 0.18, 0.02);
				}
				level.sendParticles(ORANGE, g.x, g.y + top, g.z, 4, 0.25, 0.2, 0.25, 0.0);
				if (tt == 0) {
					EraOneMk34Access.soundAt(level, g, SoundEvents.LAVA_POP, 1.0f, 0.6f);
				}
			});
		}
	}

	/** Gametests: is the Eruption Leap running (phase 1-3)? */
	public static int leapPhase(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0 : s.leapPhase;
	}

	// ================================================================== V

	/** V: draw the heat out of fire, lava and burning mobs within {@link #SIPHON_RADIUS}: they go out; reactor and Heat refill. */
	static boolean thermalSiphon(ServerPlayer p, IronManSuit suit) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 chest = EraOneMk34Access.chest(p);
		List<Vec3> sources = new ArrayList<>();
		for (LivingEntity e : EraOneMk34Access.around(p, chest, SIPHON_RADIUS)) {
			if (sources.size() >= SIPHON_MAX_SOURCES) {
				break;
			}
			if (e.isOnFire()) {
				e.clearFire();
				EraOneMk34Access.hit(p, e, SIPHON_BURN_DAMAGE);
				sources.add(EraOneMk34Access.centre(e));
			}
		}
		int r = (int) SIPHON_RADIUS;
		BlockPos centre = p.blockPosition();
		BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
		outer:
		for (int dy = -r; dy <= r; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (sources.size() >= SIPHON_MAX_SOURCES) {
						break outer;
					}
					if (dx * dx + dy * dy + dz * dz > r * r) {
						continue;
					}
					mp.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
					BlockState st = level.getBlockState(mp);
					if (st.is(BlockTags.FIRE)) {
						level.removeBlock(mp, false); // puts the fire out (never places one)
						sources.add(Vec3.atCenterOf(mp));
					} else if (hotBlock(st)) {
						sources.add(Vec3.atCenterOf(mp));
					}
				}
			}
		}
		// the suit's own burning patches count too (and go out)
		Iterator<Patch> it = PATCHES.iterator();
		while (it.hasNext() && sources.size() < SIPHON_MAX_SOURCES) {
			Patch patch = it.next();
			if (patch.owner().equals(p.getUUID()) && patch.dim() == p.level().dimension() && patch.centre().distanceTo(chest) <= SIPHON_RADIUS) {
				sources.add(patch.centre());
				it.remove();
			}
		}
		if (sources.isEmpty()) {
			say(p, "siphon_none");
			return false;
		}
		for (Vec3 s : sources) {
			EraOneMk34Access.line(level, s, chest, ParticleTypes.FLAME, 2.0);
			level.sendParticles(ParticleTypes.SMOKE, s.x, s.y, s.z, 4, 0.2, 0.2, 0.2, 0.01);
		}
		level.sendParticles(PINK, chest.x, chest.y, chest.z, 16, 0.2, 0.2, 0.2, 0.0);
		addHeat(p, Math.min(SIPHON_MAX_HEAT, sources.size() * SIPHON_HEAT_PER_SOURCE));
		if (suit != null) {
			IronManEnergy.setEnergy(p, SUIT, IronManEnergy.energy(p, SUIT) + sources.size() * SIPHON_ENERGY_PER_SOURCE);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9_SIPHON, 20);
		EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.4f);
		return true;
	}

	private static boolean hotBlock(BlockState st) {
		return st.is(Blocks.LAVA) || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.LAVA_CAULDRON)
				|| st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT);
	}

	/** The Heat Dump's damage for {@code heat} vented. */
	public static float dumpDamage(float heat) {
		return DUMP_BASE_DAMAGE + DUMP_DAMAGE_PER_HEAT * heat;
	}

	/** Shift+V: a cone of scalding steam -- damage and Blindness; vents every point of Heat and ends White-Hot with no overheat. */
	static boolean heatDump(ServerPlayer p) {
		boolean hot = whiteHot(p);
		float vented = hot ? HEAT_MAX : heat(p);
		float dmg = dumpDamage(vented);
		ventAll(p);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, from, look, DUMP_RANGE, DUMP_HALF_ANGLE)) {
			EraOneMk34Access.hit(p, e, dmg);
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, DUMP_BLIND_TICKS, 0), p);
			if (e instanceof Mob m && !EraOneMk5Moves.boss(m) && m.getTarget() == p) {
				m.setTarget(null);
			}
		}
		for (int i = 0; i < 40; i++) {
			double t = 1.0 + p.getRandom().nextDouble() * (DUMP_RANGE - 1.0);
			double spread = Math.tan(Math.toRadians(DUMP_HALF_ANGLE)) * t * 0.6;
			Vec3 at = from.add(look.scale(t));
			level.sendParticles(i % 3 == 0 ? ParticleTypes.CLOUD : STEAM, at.x, at.y, at.z, 1, spread, spread * 0.6, spread, 0.02);
		}
		level.sendParticles(ParticleTypes.CLOUD, from.x, from.y + 0.6, from.z, 12, 0.3, 0.4, 0.3, 0.06);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK9I_STEAM, IronManAbilityFx.MK9I_STEAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.LAVA_EXTINGUISH, 1.0f, 0.7f);
		say(p, "vented", Math.round(vented));
		return true;
	}

	// ================================================================== C: hold = Reactor Overload (Shift + hold C = Sentry Mode, SentryShiftC)

	/** The C key: the press marks the time; held 1 s = the overload; a shorter tap does nothing. */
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
		if (!s.cOverloadDone && now - s.cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else if (!s.cOverloadDone) {
			// v0.17.7 unified kit (user: "if theres an ability key that doesn't have a move give it a move"): a C tap is the Heat Dump
			if (overheated(p)) {
				refuseOverheated(p);
			} else if (cooledDown(p, DUMP_ID) && IronManEraOne.canPayAmount(p, suit, DUMP_ENERGY) && heatDump(p)) {
				cooldown(p, DUMP_ID, DUMP_COOLDOWN_TICKS);
				IronManEraOne.payAmount(p, suit, DUMP_ENERGY);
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
			IronManAbilityFx.hold(p, IronManAbilityFx.MK9I_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 1 + (int) (held / 6), 0.12, 0.12, 0.12, 0.04);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.35f, 0.9f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, mk9());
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

	/** Gametests: C held {@code holdTicks} and let go. True when the overload went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		S s = state(p);
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS && tryOverload(p, mk9());
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (wearing(p) && !PLAYERS.containsKey(p.getUUID())) {
				state(p);
			}
		}
		if (!PLAYERS.isEmpty()) {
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
		if (!BOMBS.isEmpty()) {
			tickBombs(server);
		}
		if (!PATCHES.isEmpty()) {
			tickPatches(server);
		}
	}

	static void tickPlayer(ServerPlayer p, S s) {
		long now = p.level().getGameTime();
		if (!wearing(p) || !p.isAlive()) {
			stopStream(p, s, false);
			s.burnerLeft = 0;
			s.leapPhase = 0;
			s.nova = false;
			s.cHeld = false;
			if (s.heat > 0f || s.synced > 0f || s.whiteHotUntil > 0L || s.overheatUntil > 0L) {
				s.whiteHotUntil = 0L;
				s.overheatUntil = 0L;
				s.heat = 0f;
				syncKey(p, WHITE_HOT_KEY, null);
				syncKey(p, OVERHEAT_KEY, null);
				sync(p, s);
			}
			return;
		}
		if (s.noFallUntil > now) {
			p.resetFallDistance();
		}
		tickHeat(p, s, now);
		if (!working(p)) {
			stopStream(p, s, true);
			s.burnerLeft = 0;
			s.cHeld = false;
			return;
		}
		heatShield(p);
		if (s.stream) {
			tickStream(p, s, now);
		}
		if (s.burnerLeft > 0) {
			tickBurner(p, s, now);
		}
		if (s.leapPhase != 0) {
			tickLeap(p, s, now);
		}
		if (s.nova) {
			tickNova(p, s, now);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
	}

	/** One tick of Heat: White-Hot drains its clock (then the overheat), else the bar fills in fire / lava or cools. */
	private static void tickHeat(ServerPlayer p, S s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.whiteHotUntil > 0L) {
			if (now >= s.whiteHotUntil) {
				endWhiteHot(p, s, now, false);
			} else {
				s.heat = HEAT_MAX * (s.whiteHotUntil - now) / (float) WHITE_HOT_TICKS;
				sync(p, s);
				if (now % 3 == 0) {
					Vec3 c = EraOneMk34Access.chest(p);
					level.sendParticles(WHITE_HOT, c.x, c.y, c.z, 3, 0.35, 0.6, 0.35, 0.0);
					level.sendParticles(ParticleTypes.SMALL_FLAME, c.x, c.y, c.z, 2, 0.35, 0.6, 0.35, 0.01);
				}
				return;
			}
		}
		if (s.overheatUntil > 0L) {
			if (now >= s.overheatUntil) {
				s.overheatUntil = 0L;
				syncKey(p, OVERHEAT_KEY, null);
			} else {
				if (now % 4 == 0) {
					level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.4, p.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
				}
				return;
			}
		}
		float perSecond;
		if (p.isInLava() || inLava(p)) {
			perSecond = LAVA_HEAT_PER_SECOND;
		} else if (inFire(p)) {
			perSecond = FIRE_HEAT_PER_SECOND;
		} else if (s.stream) {
			perSecond = 0f; // the stream adds its own
		} else if (p.isInWaterOrRain()) {
			perSecond = -WET_VENT_PER_SECOND;
		} else {
			perSecond = -VENT_PER_SECOND;
		}
		if (perSecond != 0f && !(perSecond < 0f && s.heat <= 0f)) {
			addHeat(p, perSecond / 20f);
		}
	}

	private static boolean inFire(ServerPlayer p) {
		if (p.level().getBlockStatesIfLoaded(p.getBoundingBox().deflate(1.0e-3)).anyMatch(st -> st.is(BlockTags.FIRE) || hotBlock(st))) {
			return true;
		}
		BlockState below = p.level().getBlockState(p.getOnPos());
		return below.is(Blocks.MAGMA_BLOCK) || below.getBlock() instanceof CampfireBlock && below.getValue(CampfireBlock.LIT);
	}

	private static void tickBombs(MinecraftServer server) {
		Iterator<Bomb> it = BOMBS.iterator();
		while (it.hasNext()) {
			Bomb b = it.next();
			ServerLevel level = server.getLevel(b.dim);
			ServerPlayer owner = server.getPlayerList().getPlayer(b.owner);
			if (level == null || owner == null || owner.level() != level) {
				it.remove();
				continue;
			}
			long now = level.getGameTime();
			Vec3 next = b.pos.add(b.vel);
			b.vel = b.vel.scale(0.98).add(0, -0.05, 0);
			level.sendParticles(ParticleTypes.FLAME, next.x, next.y, next.z, 2, 0.05, 0.05, 0.05, 0.01);
			level.sendParticles(PINK, next.x, next.y, next.z, 1, 0.05, 0.05, 0.05, 0.0);
			boolean burst = now - b.born > BOMB_FUSE_TICKS;
			var clip = level.clip(new net.minecraft.world.level.ClipContext(b.pos, next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
					net.minecraft.world.level.ClipContext.Fluid.ANY, owner));
			if (clip.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
				next = clip.getLocation();
				burst = true;
			}
			if (!burst && !EraOneMk34Access.around(owner, next, 0.9).isEmpty()) {
				burst = true;
			}
			b.pos = next;
			if (burst) {
				it.remove();
				explodeBomb(owner, level, b, now);
			}
		}
	}

	private static void explodeBomb(ServerPlayer owner, ServerLevel level, Bomb b, long now) {
		Vec3 c = b.pos;
		for (LivingEntity e : EraOneMk34Access.around(owner, c, BOMB_RADIUS)) {
			EraOneMk34Access.burn(owner, e, b.damage, 100);
			EraOneMk34Access.shove(e, c, 0.5, 0.3);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 16, 1.0, 0.3, 1.0, 0.0);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 30, 1.2, 0.4, 1.2, 0.05);
		level.sendParticles(PINK, c.x, c.y, c.z, 16, 1.0, 0.4, 1.0, 0.0);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.1f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.LAVA_EXTINGUISH, 0.9f, 0.7f);
		Vec3 ground = EraOneMk34Access.groundAt(owner, c);
		float patchDmg = b.whiteHot ? PATCH_DAMAGE * WHITE_HOT_MULTIPLIER : PATCH_DAMAGE;
		PATCHES.add(new Patch(owner.getUUID(), level.dimension(), ground, PATCH_RADIUS, now, now + PATCH_TICKS, patchDmg));
	}

	private static void tickPatches(MinecraftServer server) {
		Iterator<Patch> it = PATCHES.iterator();
		while (it.hasNext()) {
			Patch patch = it.next();
			ServerLevel level = server.getLevel(patch.dim());
			ServerPlayer owner = server.getPlayerList().getPlayer(patch.owner());
			long now = level == null ? 0L : level.getGameTime();
			if (level == null || owner == null || now >= patch.until()) {
				it.remove();
				continue;
			}
			Vec3 c = patch.centre();
			long age = now - patch.born();
			if (age % 2 == 0) {
				int n = (int) Math.max(2, patch.radius() * 3);
				level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.1, c.z, n, patch.radius() * 0.45, 0.02, patch.radius() * 0.45, 0.01);
				level.sendParticles(PINK, c.x, c.y + 0.15, c.z, 1, patch.radius() * 0.4, 0.02, patch.radius() * 0.4, 0.0);
			}
			if (age % PATCH_HIT_EVERY == 0 && owner.level() == level) {
				for (LivingEntity e : EraOneMk34Access.around(owner, c, patch.radius())) {
					if (Math.abs(e.getY() - c.y) > 2.0) {
						continue;
					}
					EraOneMk34Access.burn(owner, e, patch.damage(), 60);
				}
			}
		}
	}

	// ================================================================== tests

	/** Gametests: one tick of this player's Mk IX state now. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p, state(p));
	}

	/** Gametests: run the bombs and the burning patches {@code ticks} times. */
	public static void tickWorldForTests(MinecraftServer server, int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickBombs(server);
			tickPatches(server);
		}
	}

	public static int activeBombs() {
		return BOMBS.size();
	}

	public static int activePatches() {
		return PATCHES.size();
	}

	/** Gametests: patches belonging to {@code p}. */
	public static int patchesOf(ServerPlayer p) {
		int n = 0;
		for (Patch patch : PATCHES) {
			if (patch.owner().equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	/** Gametests: hold Shift+R for {@code ticks} server ticks (the press is the router's job: no energy here), then let go. */
	public static void streamForTests(ServerPlayer p, int ticks) {
		streamKey(p, true);
		S s = state(p);
		long start = p.level().getGameTime();
		s.streamStart = start;
		for (int i = 0; i < ticks && s.stream; i++) {
			tickStream(p, s, start + i);
		}
		streamKey(p, false);
	}

	/** Gametests: run White-Hot's clock forward to its end (as if {@link #WHITE_HOT_TICKS} passed), then one tick. */
	public static void expireWhiteHotForTests(ServerPlayer p) {
		S s = state(p);
		if (s.whiteHotUntil > 0L) {
			s.whiteHotUntil = p.level().getGameTime();
			tickHeat(p, s, p.level().getGameTime());
		}
	}

	/** Gametests: end the overheat lockout now. */
	public static void endOverheatForTests(ServerPlayer p) {
		S s = state(p);
		s.overheatUntil = 0L;
		syncKey(p, OVERHEAT_KEY, null);
	}

	/** Gametests: a fresh Mk IX state (no Heat, nothing running). */
	public static void resetForTests(ServerPlayer p) {
		S s = state(p);
		stopStream(p, s, false);
		s.whiteHotUntil = 0L;
		s.overheatUntil = 0L;
		s.heat = 0f;
		s.nova = false;
		s.leapPhase = 0;
		s.burnerLeft = 0;
		syncKey(p, WHITE_HOT_KEY, null);
		syncKey(p, OVERHEAT_KEY, null);
		sync(p, s);
		forgetWorld(p);
	}

	private static void forgetWorld(ServerPlayer p) {
		PATCHES.removeIf(x -> x.owner().equals(p.getUUID()));
		BOMBS.removeIf(b -> b.owner.equals(p.getUUID()));
	}

	/** Gametests: fire a move by id as a press, the way the router would (true when it went off). */
	public static boolean pressForTests(ServerPlayer p, String id) {
		IronManComicKit.Move m = IronManComicKit.byId(id);
		return m != null && IronManEraOne.fire(p, mk9(), m, true);
	}

	// ================================================================== v0.17.7 (user): Sentry Mode (SentryShiftC)

	/** The Mk IX sentry fires its Fire Blast this often. */
	public static final int SENTRY_BLAST_TICKS = 24;
	/** The beam kind the sentry's Fire Blast is drawn with (the worn bolt's). */
	public static final int SENTRY_BEAM_KIND = BEAM_BLAST;
	/** The sentry's splash round the target (it has no Heat of its own). */
	public static final float SENTRY_SPLASH = 8f;

	/** The Fire Blast's damage (the R move). */
	public static float fireBlastDamage() {
		return BLAST_DAMAGE;
	}

	/**
	 * The sentry's Fire Blast at {@code t}: {@link #BLAST_DAMAGE} + fire, shoved; {@link #SENTRY_SPLASH} + fire to everything else harmable
	 * within 2 blocks of it -- credited to the owner, no Heat. Returns how many it hit. Public for the tests.
	 */
	public static int sentryFireBlast(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		ServerLevel level = owner.serverLevel();
		Vec3 end = EraOneMk34Access.centre(t);
		int n = 0;
		if (EraOneMk34Access.burn(owner, t, fireBlastDamage(), BLAST_FIRE_TICKS)) {
			n++;
		}
		EraOneMk34Access.shove(t, origin, BLAST_KNOCK, 0.12);
		for (LivingEntity e : EraOneMk34Access.around(owner, end, 2.0)) {
			if (e != t && EraOneMk34Access.burn(owner, e, SENTRY_SPLASH, 60)) {
				n++;
			}
		}
		level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 18, 0.3, 0.3, 0.3, 0.08);
		level.sendParticles(PINK, end.x, end.y, end.z, 8, 0.25, 0.25, 0.25, 0.0);
		EraOneMk34Access.soundAt(level, end, SoundEvents.FIRECHARGE_USE, 0.7f, 1.0f);
		return n;
	}
}
