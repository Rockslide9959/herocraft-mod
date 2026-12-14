package com.projecthero.mod.saiyan.kit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Saiyan's move kit: {@code SaiyanAbilityManager} routes each key to {@link #press}. The moves are in {@link SaiyanKitMelee}
 * (combo, Saiyan Rush, Meteor Strike, Instant Transmission, Afterimage, Earth Breaker), {@link SaiyanKitKi} (Ki Blast Volley,
 * Kamehameha, Kiai Burst, Solar Flare) and {@link SaiyanSpiritBomb}; the numbers in {@link SaiyanKitConfig}. Everything is
 * server-side; the look goes to every viewer as {@link SaiyanKitFxPayload}s.
 *
 * <p>Every hit goes through {@link #strike}, which is also where the forms' hit perks live. Every static map here holds players
 * or creatures and is dropped by {@link #clearSessionState}.
 */
public final class SaiyanKit {
	public static final String COMBO = "combo", RUSH = "rush", DRAGON_THROW = "dragon_throw", KI_BLAST = "ki_blast", BEAM = "beam", BLINK = "blink",
			AFTERIMAGE = "afterimage", KIAI = "kiai", BREAKER = "breaker", SPIRIT_BOMB = "spirit_bomb", FLARE = "flare",
			TRANSMIT = "transmit", EXPLOSION = "ki_explosion", INSTANT_KAME = "instant_kamehameha";
	/** v0.18.7 Vegeta path: the Galick Gun, the Prince's hold G in Base and SSJ3 -- the Kamehameha's numbers and timing, purple ({@link VegetaKit}). */
	public static final String GALICK = "galick_gun";

	/** v0.18.7: the Kamehameha or the Galick Gun (the same move on the two paths). */
	public static boolean kame(String id) {
		return BEAM.equals(id) || GALICK.equals(id);
	}
	/** Every keyed move, in key order (for the HUD and the tests). v0.18.5: Meteor Strike, the Destructo Disc, Final Flash and the counter stance are gone. */
	public static final String[] IDS = buildIds();

	private static String[] buildIds() {
		String[] core = { RUSH, DRAGON_THROW, KI_BLAST, BEAM, GALICK, EXPLOSION, BLINK, AFTERIMAGE, KIAI, BREAKER, SPIRIT_BOMB, FLARE };
		String[] out = java.util.Arrays.copyOf(core, core.length + SaiyanKitSignature.IDS.length);
		System.arraycopy(SaiyanKitSignature.IDS, 0, out, core.length, SaiyanKitSignature.IDS.length);
		return out;
	}

	/** Pose ids sent to the client ({@code client.saiyan.kit.SaiyanKitPose}). */
	public static final int ANIM_NONE = 0, ANIM_JAB_R = 1, ANIM_JAB_L = 2, ANIM_KICK = 3, ANIM_HOOK = 4, ANIM_FINISH = 5, ANIM_FLIP_KICK = 6,
			ANIM_BLAST_R = 8, ANIM_BLAST_L = 9, ANIM_KAME_FIRE = 10, ANIM_SMASH = 11, ANIM_DASH = 12, ANIM_RUSH = 13, ANIM_RUSH_FINISH = 14,
			ANIM_KIAI = 15, ANIM_FLARE = 17, ANIM_WHIFF_KICK = 18, ANIM_CLAW_R = 19, ANIM_CLAW_L = 20, ANIM_CLAW_FINISH = 21, ANIM_BLINK = 22,
			ANIM_LEAP = 23, ANIM_BREAKER = 24, ANIM_FLURRY = 25, ANIM_DRAGON_FIST = 26, ANIM_COUNTER = 27, ANIM_GROUND = 28,
			ANIM_TRANSMIT = 32, ANIM_EXPLOSION = 33,
			// v0.18.5
			ANIM_POLE = 34, ANIM_THROW = 35, ANIM_BLITZ = 36,
			// v0.18.5 Ultra Instinct's dodges (SaiyanUltraInstinct picks one by where the blow comes from; client.saiyan.kit.SaiyanDodgePose)
			ANIM_DODGE_SLIP_L = 40, ANIM_DODGE_SLIP_R = 41, ANIM_DODGE_LEAN_BACK = 42, ANIM_DODGE_DUCK = 43, ANIM_DODGE_SLIDE_L = 44,
			ANIM_DODGE_SLIDE_R = 45, ANIM_DODGE_STEP_L = 46, ANIM_DODGE_STEP_R = 47, ANIM_DODGE_PIVOT = 48, ANIM_DODGE_GLIDE_BACK = 49,
			ANIM_DODGE_RISE = 50, ANIM_DODGE_SHOULDER = 51;
	public static final int ANIM_DODGE_FIRST = ANIM_DODGE_SLIP_L, ANIM_DODGE_LAST = ANIM_DODGE_SHOULDER;

	/** v0.18.5: one of the twelve dodge poses. */
	public static boolean dodgeAnim(int anim) {
		return anim >= ANIM_DODGE_FIRST && anim <= ANIM_DODGE_LAST;
	}

	private static final ResourceLocation PIERCE_ID = com.projecthero.mod.ProjectHeroMod.id("saiyan_god_pierce");

	/** A move in progress: one at a time (the combo is tracked apart). */
	static final class Run {
		final String id;
		final long start;
		/** Holds the player's other inputs ({@link #busy}). The volley does not. */
		final boolean busy;
		/** The key is still down (Kamehameha). */
		boolean held = true;
		/** Kamehameha: when it fired. Rush: when the hits began. -1 before. */
		long fired = -1;
		float charge;
		/** v0.18.3 Kamehameha: how far past full charge it was held, 0..1 (1 = 10 s). */
		float over;
		/** v0.18.3 Kamehameha: ticks G was already held when the Run began. */
		int heldBefore;
		/** v0.18.7: ticks from the key going down to the beam firing (sets how long it fires). */
		int cast;
		/** v0.18.5: how long the beam fires (set as it fires). */
		int fireTicks;
		/** v0.18.5 Instant Kamehameha: fire on the next tick. */
		boolean instant;
		float kiPaid;
		LivingEntity target;
		Vec3 origin = Vec3.ZERO;
		Vec3 dir = Vec3.ZERO;
		/** v0.18.5 Silver Kamehameha: how far out its tip is (eased toward the target's distance). */
		double reach;
		int hits;
		int stage;
		/** Blue Kaioken Rush: who it blinks between. */
		List<LivingEntity> targets = List.of();
		/** Damage a player target still has coming (their hurt-immunity would swallow fast hits). */
		float owed;
		final Map<Integer, Integer> pulses = new HashMap<>();

		Run(String id, long start, boolean busy) {
			this.id = id;
			this.start = start;
			this.busy = busy;
		}
	}

	static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
	/** The combo: {next hit 0-4, last hit's game time, recovering until}. */
	static final Map<UUID, long[]> COMBO_STATE = new ConcurrentHashMap<>();
	/** {since, until}: no fall damage until then or the first landing. */
	static final Map<UUID, long[]> FALL_SAFE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> TICKED = new ConcurrentHashMap<>();
	/** Whoever a move threw into the air: {until (game time), the height they left from}. Their landing isn't extra damage. */
	private static final Map<UUID, double[]> THROWN = new ConcurrentHashMap<>();

	private SaiyanKit() {
	}

	// ---------------------------------------------------------------- lifecycle

	/** The packet and the kit's own server tick (so a move keeps running whoever calls {@link #tick}). From ProjectHeroMod. */
	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(SaiyanKitFxPayload.TYPE, SaiyanKitFxPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(SaiyanKit::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> forget(h.player.getUUID()));
	}

	private static void forget(UUID id) {
		RUNS.remove(id);
		COMBO_STATE.remove(id);
		FALL_SAFE.remove(id);
		TICKED.remove(id);
		SaiyanKitKi.forget(id);
		SaiyanKitSignature.forget(id);
		SaiyanKitMelee.forget(id);
	}

	/** Session reset. */
	public static void clearSessionState() {
		SaiyanSpiritBomb.clearSessionState();
		RUNS.clear();
		COMBO_STATE.clear();
		FALL_SAFE.clear();
		TICKED.clear();
		THROWN.clear();
		SaiyanKitKi.clearSessionState();
		SaiyanKitSignature.clearSessionState(); // v0.18.5: the Blitz's delayed strikes (creatures, levels), the counters' clock
		SaiyanKitMelee.clearSessionState(); // v0.18.5: Dragon Throw flights (creatures, levels)
	}

	/** Breaks off the running move (death, a new world, the power gone, an ape). */
	public static void cancel(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null) {
			if (kame(r.id) || SaiyanKitSignature.beam(r.id)) {
				SaiyanKitKi.beamEnd(p, r);
			}
			if (TRANSMIT.equals(r.id)) {
				anim(p, ANIM_NONE);
			}
			end(p, r);
		}
	}

	/** Every cooldown off, the combo and the running move dropped (the command, the tests and the harness). */
	public static void resetCooldowns(ServerPlayer p) {
		cancel(p);
		COMBO_STATE.remove(p.getUUID());
		for (String id : IDS) {
			Saiyan.startCooldown(p, id, 0);
		}
		Saiyan.state(p).abilityReadyAt.clear();
		SaiyanSpiritBomb.resetCooldown(p);
	}

	private static void serverTick(MinecraftServer server) {
		for (UUID id : new ArrayList<>(RUNS.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				RUNS.remove(id);
			} else {
				tickKit(p);
			}
		}
		for (UUID id : new ArrayList<>(FALL_SAFE.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				FALL_SAFE.remove(id);
			} else {
				tickFallSafe(p);
			}
		}
		SaiyanKitKi.serverTick(server);
		SaiyanKitSignature.serverTick(server);
		SaiyanKitMelee.serverTick(server);
	}

	// ---------------------------------------------------------------- the keys

	/** A key went down ({@code down}) or up for move {@code id}. */
	public static void press(ServerPlayer p, String id, boolean down) {
		if (SaiyanKitSignature.KAIOKEN_RAISE.equals(id)) {
			SaiyanKaioken.press(p, down); // v0.18.5: tap raises, hold lowers
			return;
		}
		if (SPIRIT_BOMB.equals(id) && (!down || RUNS.get(p.getUUID()) == null)) {
			SaiyanSpiritBomb.press(p, down);
			return;
		}
		if (!p.isAlive() || p.isSpectator()) {
			return;
		}
		Run cur = RUNS.get(p.getUUID());
		if (!down) {
			if (cur != null && cur.id.equals(id)) {
				cur.held = false;
			}
			return;
		}
		if (busy(p)) {
			return;
		}
		int cd = cooldownRemaining(p, id);
		if (cd > 0) {
			say(p, "message.projecthero.saiyan.kit.cooldown", Component.translatable("projecthero.saiyan.ability." + id),
					String.format(Locale.ROOT, "%.1f", cd / 20.0f));
			return;
		}
		if (cur != null) {
			end(p, cur); // a new move cuts the volley short
		}
		switch (id) {
			case RUSH -> SaiyanKitMelee.rush(p);
			case DRAGON_THROW -> SaiyanKitMelee.dragonThrow(p);
			case BLINK -> SaiyanKitMelee.blink(p);
			case AFTERIMAGE -> SaiyanKitMelee.afterimage(p);
			case BREAKER -> SaiyanKitMelee.breaker(p);
			case KI_BLAST -> SaiyanKitKi.volley(p);
			case BEAM, GALICK -> SaiyanKitKi.beamStart(p, id);
			case EXPLOSION -> SaiyanKitKi.explosion(p);
			case KIAI -> SaiyanKitKi.kiai(p);
			case FLARE -> SaiyanKitKi.flare(p);
			case SPIRIT_BOMB -> SaiyanSpiritBomb.press(p, true);
			default -> SaiyanKitSignature.press(p, id); // v0.18.5: the forms' Z and Shift+Z moves
		}
	}

	/** Every server tick for every Saiyan. */
	public static void tick(ServerPlayer p) {
		SaiyanSpiritBomb.tick(p);
		SaiyanKaioken.tick(p);
		tickKit(p);
	}

	/** Left click on a creature: the next hit of the combo. */
	public static void attack(ServerPlayer p) {
		if (p.isAlive() && !p.isSpectator() && !busy(p)) {
			SaiyanKitMelee.combo(p);
		}
	}

	/** Client-safe. */
	public static int cooldownRemaining(Player p, String id) {
		return SPIRIT_BOMB.equals(id) ? SaiyanSpiritBomb.cooldownRemaining(p) : Saiyan.cooldownRemaining(p, id);
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case SPIRIT_BOMB -> SaiyanSpiritBomb.COOLDOWN;
			case RUSH -> SaiyanKitConfig.RUSH_COOLDOWN;
			case DRAGON_THROW -> SaiyanKitConfig.THROW_COOLDOWN;
			case KI_BLAST -> SaiyanKitConfig.BLAST_COOLDOWN;
			case BEAM, GALICK -> SaiyanKitConfig.BEAM_COOLDOWN;
			case EXPLOSION -> SaiyanKitConfig.EXPLOSION_COOLDOWN;
			case BLINK -> SaiyanKitConfig.BLINK_COOLDOWN;
			case AFTERIMAGE -> SaiyanKitConfig.AFTERIMAGE_COOLDOWN;
			case KIAI -> SaiyanKitConfig.KIAI_COOLDOWN;
			case BREAKER -> SaiyanKitConfig.BREAKER_COOLDOWN;
			case FLARE -> SaiyanKitConfig.FLARE_COOLDOWN;
			case TRANSMIT -> SaiyanKitConfig.TRANSMIT_COOLDOWN;
			default -> SaiyanKitSignature.is(id) ? SaiyanKitSignature.maxCooldown(id) : 1;
		};
	}

	/** v0.18.7: a beam's 30% slowdown is on (client-safe; {@code DirectionalFlight} scales Saiyan flight by it). */
	public static boolean beamSlowed(Player p) {
		return SaiyanKitKi.beamSlowed(p);
	}

	/** A move holds the player (rooted / channelling). */
	public static boolean busy(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.busy || SaiyanSpiritBomb.busy(p);
	}

	/** No fall damage right now. */
	public static boolean fallSafe(Player p) {
		long[] safe = FALL_SAFE.get(p.getUUID());
		Run r = RUNS.get(p.getUUID());
		return safe != null && safe[1] >= p.level().getGameTime() || r != null && r.busy;
	}

	// ---------------------------------------------------------------- reads for the tests

	/** The move running now ({@code null}: none). */
	public static String running(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? null : r.id;
	}

	/** Kamehameha: how far past full charge it is held, 0..1. */
	public static float overcharge(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? 0f : r.over;
	}

	/** v0.18.7: how long any Saiyan beam fires when it was held {@code held} ticks (4 s at 1.5 s or less, 7 s at 10 s). */
	public static int beamFireTicks(int held) {
		return SaiyanKitKi.beamFireTicks(held);
	}

	/** v0.18.7: the fire time of the beam firing now (0: none firing). */
	public static int firingTicks(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null || r.fired < 0 ? 0 : r.fireTicks;
	}

	/** v0.18.7: a form beam's damage multiplier held {@code over} (0..1) of the way from 1.5 s to 10 s (1 to 2). */
	public static float formBeamOverMult(float over) {
		return SaiyanKitKi.formOverMult(over);
	}

	/** v0.18.3: the Kamehameha's damage multiplier held {@code over} past full (1 to 3). */

	/** v0.18.5: how many pulses a beam that fires {@code fire} ticks gives. */
	public static int beamPulses(int fire) {
		return SaiyanKitKi.pulses(fire);
	}

	public static float beamOverMult(float over) {
		return SaiyanKitKi.overMult(over);
	}

	/** v0.18.3: whether body {@code b} is in a Ki Explosion's box (feet {@code from}, flat {@code fwd}, eyes at {@code eyeY}). */
	public static boolean inExplosionBox(Vec3 from, Vec3 fwd, double eyeY, AABB b) {
		return SaiyanKitKi.inBox(from, fwd, eyeY, b);
	}

	/** Kamehameha: the charge 0..1. */
	public static float charge(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? 0f : r.charge;
	}

	public static int shotsInFlight() {
		return SaiyanKitKi.shotsInFlight();
	}

	/** True while a Solar Flare keeps this mob off any target. */
	public static boolean flared(Mob m) {
		return SaiyanKitKi.flared(m);
	}

	/** The combo's next hit, 0-4. */
	public static int comboStep(Player p) {
		long[] st = COMBO_STATE.get(p.getUUID());
		return st == null ? 0 : (int) st[0];
	}

	// ---------------------------------------------------------------- the tick

	private static void tickKit(ServerPlayer p) {
		long now = p.level().getGameTime();
		Long last = TICKED.put(p.getUUID(), now);
		Run r = RUNS.get(p.getUUID());
		if (r == null) {
			SaiyanKitKi.walkFree(p); // v0.18.7: never a beam slowdown left behind without its beam
			return;
		}
		if (last != null && last == now) {
			return;
		}
		if (!p.isAlive() || p.isSpectator() || !Saiyan.hasPower(p)) {
			cancel(p);
			return;
		}
		long age = now - r.start;
		switch (r.id) {
			case RUSH -> SaiyanKitMelee.tickRush(p, r, age);
			case DRAGON_THROW -> SaiyanKitMelee.tickThrow(p, r, age);
			case BLINK -> SaiyanKitMelee.tickBlink(p, r, age);
			case BREAKER -> SaiyanKitMelee.tickBreaker(p, r, age);
			case KI_BLAST -> SaiyanKitKi.tickVolley(p, r, age);
			case BEAM, GALICK -> SaiyanKitKi.tickBeam(p, r, now);
			case EXPLOSION -> SaiyanKitKi.tickExplosion(p, r, age);
			case KIAI -> SaiyanKitKi.tickKiai(p, r, age);
			case TRANSMIT -> com.projecthero.mod.saiyan.beacon.KiTransmission.tick(p, age);
			default -> {
				if (!SaiyanKitSignature.tick(p, r, age) && age >= SaiyanKitConfig.SHORT_BUSY) {
					end(p, r);
				}
			}
		}
	}

	private static void tickFallSafe(ServerPlayer p) {
		long[] safe = FALL_SAFE.get(p.getUUID());
		if (safe == null) {
			return;
		}
		long now = p.level().getGameTime();
		if (!RUNS.containsKey(p.getUUID()) && (now > safe[1] || p.onGround() && now > safe[0] + 3)) {
			FALL_SAFE.remove(p.getUUID());
			return;
		}
		p.resetFallDistance();
	}

	// ---------------------------------------------------------------- shared helpers

	static Run begin(ServerPlayer p, String id, boolean busy) {
		Run r = new Run(id, p.level().getGameTime(), busy);
		RUNS.put(p.getUUID(), r);
		return r;
	}

	static void end(ServerPlayer p, Run r) {
		RUNS.remove(p.getUUID(), r);
		SaiyanKitKi.walkFree(p); // v0.18.3: the beams' slowdown (v0.18.7: 70%, charge and fire)
	}

	/**
	 * v0.18.3: G held past {@link SaiyanKitConfig#KAME_HOLD_TICKS}: the Kamehameha, those ticks already counted toward its charge. False
	 * (with the cooldown message) when it can't start.
	 */
	public static boolean holdBeam(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || busy(p)) {
			return false;
		}
		String id = SaiyanKitSignature.beamFor(Saiyan.form(p), com.projecthero.mod.saiyan.SaiyanPath.vegeta(p)); // v0.18.7: one place picks the beam hold G fires in each form (and path)
		int cd = cooldownRemaining(p, id);
		if (cd > 0) {
			say(p, "message.projecthero.saiyan.kit.cooldown", Component.translatable("projecthero.saiyan.ability." + id),
					String.format(Locale.ROOT, "%.1f", cd / 20.0f));
			return false;
		}
		Run cur = RUNS.get(p.getUUID());
		if (cur != null) {
			end(p, cur);
		}
		SaiyanKitKi.beamStart(p, id, SaiyanKitConfig.KAME_HOLD_TICKS);
		return true;
	}

	/** v0.18.5: a Kamehameha is charging (G held, not fired yet): X then is the Instant Kamehameha. v0.18.7: any form's hold-G beam. */
	public static boolean chargingBeam(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && (kame(r.id) || SaiyanKitSignature.beam(r.id)) && r.fired < 0;
	}

	/**
	 * v0.18.5 Instant Kamehameha (X while charging the Kamehameha): beside the creature aimed at within
	 * {@link SaiyanKitConfig#INSTANT_KAME_RANGE} (none: that far along the look, walls stop it), facing it, and the beam fires at once
	 * at the charge it has. It shares the Kamehameha's cooldown. False (nothing happens) when there is nowhere to go.
	 */
	public static boolean instantKame(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r == null || !(kame(r.id) || SaiyanKitSignature.beam(r.id)) || r.fired >= 0) {
			return false;
		}
		ServerLevel level = level(p);
		LivingEntity t = SaiyanKitMelee.crosshairTarget(p, SaiyanKitConfig.INSTANT_KAME_RANGE);
		Vec3 spot = t != null ? SaiyanKitMelee.besideFor(p, t) : SaiyanKitMelee.alongLook(p, SaiyanKitConfig.INSTANT_KAME_RANGE);
		if (spot == null) {
			say(p, "message.projecthero.saiyan.kit.no_room");
			return false;
		}
		float yaw = p.getYRot(), pitch = p.getXRot();
		if (t != null) {
			Vec3 face = centre(t).subtract(spot.add(0, p.getEyeHeight(), 0));
			yaw = (float) Math.toDegrees(Math.atan2(-face.x, face.z));
			pitch = (float) -Math.toDegrees(Math.atan2(face.y, Math.sqrt(face.x * face.x + face.z * face.z)));
		}
		transmit(p, level, spot, yaw, pitch);
		p.setYRot(yaw);
		p.setXRot(pitch);
		r.held = false;
		r.instant = true; // fires on its next tick, whatever the charge
		r.target = t;
		return true;
	}

	static void fallSafe(ServerPlayer p) {
		fallSafe(p, SaiyanKitConfig.FALL_SAFE_TICKS);
	}

	/** Until the first landing, or a minute: after a long teleport that may end in the air. */
	static void fallSafeLong(ServerPlayer p) {
		fallSafe(p, SaiyanKitConfig.FALL_SAFE_LONG);
	}

	private static void fallSafe(ServerPlayer p, int ticks) {
		long now = p.level().getGameTime();
		FALL_SAFE.put(p.getUUID(), new long[] { now, now + ticks });
		p.resetFallDistance();
	}

	/** Instant Transmission: gone from here, standing (or hovering) at {@code spot}. */
	public static void transmit(ServerPlayer p, ServerLevel to, Vec3 spot, float yaw, float pitch) {
		Vec3 from = p.position();
		int rgb = hitColor(Saiyan.form(p));
		List<ServerPlayer> along = passengers(p); // v0.18.3: who is within 2 blocks the moment it fires
		ghost(p, from, from, rgb);
		sound(p, SaiyanKitSounds.VANISH, 0.6f, 1.0f);
		p.stopRiding();
		p.teleportTo(to, spot.x, spot.y, spot.z, yaw, pitch);
		p.setYHeadRot(yaw);
		soundAt(to, spot, SaiyanKitSounds.APPEAR, 0.6f, 1.0f);
		fxAt(to, spot, SaiyanKitFxPayload.SHOT_END, p.getId(), spot.add(0, 1.0, 0), Vec3.ZERO, 0.8f, rgb, -1);
		fallSafe(p, SaiyanKitConfig.FALL_SAFE_LONG);
		boolean air = !p.isInWater() && !floor(to, spot);
		if (air) {
			com.projecthero.mod.saiyan.SaiyanFlight.start(p);
		}
		if (p.level() == to) { // a /herolock refusal kept the Saiyan here: nobody goes
			bring(p, along, to, spot, yaw, rgb, air);
		}
	}

	/**
	 * v0.18.3 (user: "make squad mates within 2 blocks teleport with him"): squadmates within {@link SaiyanKitConfig#TRANSMIT_CARRY} of the
	 * Saiyan when Instant Transmission fires, alive, not spectating, not riding or ridden.
	 */
	public static List<ServerPlayer> passengers(ServerPlayer p) {
		List<ServerPlayer> out = new ArrayList<>();
		double r = SaiyanKitConfig.TRANSMIT_CARRY;
		for (Player o : p.serverLevel().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(r), o -> o != p)) {
			if (o instanceof ServerPlayer s && s.isAlive() && !s.isSpectator() && !s.isPassenger() && !s.isVehicle()
					&& s.position().distanceTo(p.position()) <= r && com.projecthero.mod.squad.Squads.areAllies(p, s)) {
				out.add(s);
			}
		}
		return out;
	}

	/** Each passenger lands beside the Saiyan: a free spot of its own, nobody inside a wall or each other. */
	private static void bring(ServerPlayer p, List<ServerPlayer> along, ServerLevel to, Vec3 spot, float yaw, int rgb, boolean air) {
		List<AABB> taken = new ArrayList<>();
		taken.add(p.getBoundingBox());
		for (ServerPlayer s : along) {
			Vec3 at = besideSpot(s, to, spot, taken, air);
			if (at == null) {
				s.displayClientMessage(Component.translatable("message.projecthero.saiyan.transmit.left_behind").withStyle(ChatFormatting.RED), true);
				continue;
			}
			Vec3 was = s.position();
			ServerLevel wasLevel = s.serverLevel();
			soundAt(wasLevel, was, SaiyanKitSounds.VANISH, 0.6f, 1.0f);
			fxAt(wasLevel, was, SaiyanKitFxPayload.SHOT_END, s.getId(), was.add(0, 1.0, 0), Vec3.ZERO, 0.8f, rgb, -1);
			s.teleportTo(to, at.x, at.y, at.z, yaw, 0f);
			if (s.level() != to) {
				continue; // their own /herolock refusal: they stay
			}
			s.setYHeadRot(yaw);
			s.resetFallDistance();
			s.setDeltaMovement(Vec3.ZERO);
			s.hurtMarked = true;
			taken.add(s.getBoundingBox());
			fxAt(to, at, SaiyanKitFxPayload.SHOT_END, s.getId(), at.add(0, 1.0, 0), Vec3.ZERO, 0.8f, rgb, -1);
			if (air && !s.getAbilities().flying) {
				// the Saiyan hovers on arrival; they can't, so they float down
				s.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SLOW_FALLING, SaiyanKitConfig.FALL_SAFE_LONG, 0, false, false, true));
			}
		}
	}

	@org.jetbrains.annotations.Nullable
	private static Vec3 besideSpot(ServerPlayer s, ServerLevel to, Vec3 spot, List<AABB> taken, boolean air) {
		for (double r : new double[] { 1.2, 2.0, 2.8 }) {
			for (int up : new int[] { 0, 1, -1 }) {
				for (int k = 0; k < 8; k++) {
					Vec3 at = spot.add(Math.cos(k * Math.PI / 4) * r, up, Math.sin(k * Math.PI / 4) * r);
					to.getChunk(BlockPos.containing(at));
					AABB box = s.getDimensions(s.getPose()).makeBoundingBox(at);
					if (!to.noCollision(s, box) || !to.getWorldBorder().isWithinBounds(box) || (!air && !floor(to, at))
							|| taken.stream().anyMatch(box::intersects)) {
						continue;
					}
					BlockPos feet = BlockPos.containing(at);
					if (to.getBlockState(feet).getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || to.getBlockState(feet.below()).is(net.minecraft.tags.BlockTags.FIRE)) {
						continue;
					}
					return at;
				}
			}
		}
		return null;
	}

	/** Something to land on within 3 blocks. */
	static boolean floor(ServerLevel level, Vec3 feet) {
		BlockPos b = BlockPos.containing(feet.add(0, -0.01, 0));
		for (int i = 0; i <= 3; i++) {
			if (!level.getBlockState(b.below(i)).getCollisionShape(level, b.below(i)).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** The menu's two-second channel ({@code KiTransmission}). */
	public static void channel(ServerPlayer p) {
		Run cur = RUNS.get(p.getUUID());
		if (cur != null) {
			end(p, cur);
		}
		begin(p, TRANSMIT, true);
		anim(p, ANIM_TRANSMIT);
		sound(p, net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, 0.8f, 1.8f);
	}

	public static void boostBurst(ServerPlayer p) {
		fx(p, SaiyanKitFxPayload.BOOST, p.getId(), p.position().add(0, p.getBbHeight() * 0.5, 0), p.getLookAngle(), 1f, hitColor(Saiyan.form(p)), 0);
		boostTrail(p);
		sound(p, com.projecthero.mod.saiyan.SaiyanSounds.TAKE_OFF, 0.6f, 1.25f);
	}

	public static void boostTrail(ServerPlayer p) {
		fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 0f, hitColor(Saiyan.form(p)), 12);
	}

	/** Starts a move's cooldown: Blue -15%, Blue Kaioken -40%, and Saiyan Rush under Kaioken -30%. */
	static void cooldown(ServerPlayer p, String id) {
		Saiyan.startCooldown(p, id, cooldownFor(p, id));
	}

	static int cooldownFor(Player p, String id) {
		SaiyanForm f = Saiyan.form(p);
		// v0.18.7: Blue Evolved keeps Blue's -15%
		float mult = f == SaiyanForm.SSB || f == SaiyanForm.SSB_EVOLVED ? SaiyanConfig.SSB_COOLDOWN : f == SaiyanForm.SSB_KAIOKEN ? SaiyanConfig.SSBK_COOLDOWN
				: f.kaioken() && RUSH.equals(id) ? SaiyanKitConfig.RUSH_KAIOKEN_COOLDOWN : 1f;
		return Math.round(maxCooldown(id) * mult);
	}

	/** A damage pair at the form's Power %. */
	static float damage(Player p, float[] range) {
		return Saiyan.powered(p, range[0], range[1]);
	}

	static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
	}

	static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}

	static void soundAt(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	/** One effect for the Saiyan and everyone who can see them. */
	static void fx(Entity near, int kind, int entity, Vec3 a, Vec3 b, float f, int rgb, int extra) {
		if (near.level().isClientSide) {
			return;
		}
		SaiyanKitFxPayload pl = new SaiyanKitFxPayload(kind, entity, a, b, f, rgb, extra);
		for (ServerPlayer viewer : PlayerLookup.tracking(near)) {
			send(viewer, pl);
		}
		if (near instanceof ServerPlayer self && !PlayerLookup.tracking(near).contains(self)) {
			send(self, pl);
		}
	}

	/** One effect for everyone near a point. */
	static void fxAt(ServerLevel level, Vec3 at, int kind, int entity, Vec3 a, Vec3 b, float f, int rgb, int extra) {
		SaiyanKitFxPayload pl = new SaiyanKitFxPayload(kind, entity, a, b, f, rgb, extra);
		for (ServerPlayer viewer : PlayerLookup.around(level, at, 96.0)) {
			send(viewer, pl);
		}
	}

	private static void send(ServerPlayer viewer, SaiyanKitFxPayload pl) {
		if (viewer.connection != null) {
			ServerPlayNetworking.send(viewer, pl);
		}
	}

	static void anim(ServerPlayer p, int anim) {
		fx(p, SaiyanKitFxPayload.ANIM, p.getId(), Vec3.ZERO, Vec3.ZERO, 0f, 0, anim);
	}

	static Vec3 centre(LivingEntity t) {
		return t.position().add(0, t.getBbHeight() * 0.55, 0);
	}

	static void impact(ServerPlayer p, LivingEntity t, float size) {
		fx(p, SaiyanKitFxPayload.IMPACT, t.getId(), centre(t), p.getLookAngle(), size, hitColor(Saiyan.form(p)), 0);
	}

	/** The Ki colour of the form: blasts and beams. */
	public static int kiColor(SaiyanForm f) {
		return switch (f) {
			case BASE, KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20, GREAT_APE, GOLDEN_GREAT_APE -> 0x4FB6FF;
			case SSJ, SSJ_FULL, SSJ2, SSJ3 -> 0x8FE0FF;
			case SSJ4 -> 0xFF4A32;
			case SSG -> 0xFF7A3C;
			case SSB, SSB_KAIOKEN -> 0x3AB4FF;
			case UI_SIGN, MASTERED_UI -> 0xDCE6F5;
			case SSB_EVOLVED -> 0x2A4CE6; // v0.18.7 Vegeta path
			case ULTRA_EGO -> 0xB45AFF;
		};
	}

	/**
	 * v0.18.3 (user): the Kamehameha and Ki Explosion colour. Blue in every form (Base, Super Saiyan 1-3, God, Blue, Blue Kaioken
	 * and both Ultra Instincts), red only in Super Saiyan 4.
	 */
	public static int kameColor(SaiyanForm f) {
		return switch (f) {
			case SSJ4 -> 0xFF4A32;
			case SSJ, SSJ_FULL, SSJ2, SSJ3 -> 0x8FE0FF;
			case SSB, SSB_KAIOKEN -> 0x3AB4FF;
			default -> 0x4FB6FF;
		};
	}

	/** The colour of punches, trails and shockwaves: the aura's once transformed. */
	public static int hitColor(SaiyanForm f) {
		return f == SaiyanForm.BASE ? kiColor(f) : f.auraColor & 0xFFFFFF;
	}

	/** An afterimage left at {@code from} and a streak to {@code to}, for every viewer. */
	public static void ghost(ServerPlayer p, Vec3 from, Vec3 to, int rgb) {
		fx(p, SaiyanKitFxPayload.GHOST, p.getId(), from, to, p.getYRot(), rgb, 0);
	}

	/** The burst of Ki when a form begins. */
	public static void shockwave(ServerPlayer p, float radius, int rgb) {
		fx(p, SaiyanKitFxPayload.SHOCKWAVE, p.getId(), p.position(), Vec3.ZERO, radius, rgb, Saiyan.form(p).ultra() ? 1 : 0);
	}

	/** v0.18.5 Ultra Instinct: one of the twelve dodge poses (unless a move or the charge holds the body). */
	public static void dodgePose(ServerPlayer p, int anim) {
		if (!busy(p) && !Saiyan.charging(p)) {
			anim(p, anim);
		}
	}

	/** Nothing harmful at {@code feet}, and (unless {@code air}) safe ground within 3 blocks. */
	public static boolean harmless(ServerLevel level, Vec3 feet, boolean air) {
		return SaiyanKitMelee.harmless(level, feet, air);
	}

	/** v0.18.7 Divine Palm: the hit landing now ignores all of the target's armour. */
	static boolean ignoreArmour;
	/** v0.18.7: this hit is past the per-hit cap (the Final Flash's pulses). */
	static boolean uncapped;

	/** A counter punch is landing: it doesn't feed Battle Hunger, or the dodges would pay for themselves. */
	private static boolean countering;

	/** v0.18.5 Ultra Instinct answers a dodged blow by itself ({@link SaiyanKitSignature#autoCounter}): one loose, snapping blow. */
	static boolean counter(ServerPlayer p, LivingEntity foe, Vec3 from, float damage) {
		if (!busy(p)) {
			anim(p, ANIM_COUNTER);
		}
		countering = true;
		boolean landed;
		try {
			foe.invulnerableTime = 0;
			landed = strike(p, foe, from, damage, 0.6, 0.15, true);
		} finally {
			countering = false;
		}
		if (landed) {
			impact(p, foe, 1.0f);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.2f);
		}
		return landed;
	}

	static boolean isBoss(LivingEntity t) {
		return t.getMaxHealth() >= 300f || TitanCombat.isBoss(t);
	}

	/** This fall came from a move's throw, which is priced into the move. Off a cliff (over 3 blocks below the throw) it counts. */
	public static boolean landsFromThrow(LivingEntity e) {
		double[] t = THROWN.remove(e.getUUID());
		return t != null && e.level().getGameTime() <= t[0] && e.getY() > t[1] - 3.0;
	}

	static boolean strike(ServerPlayer p, LivingEntity t, Vec3 from, float damage, double knockback, double lift, boolean melee) {
		return strike(p, t, from, damage, knockback, lift, melee, false);
	}

	/**
	 * One hit: {@code damage} exactly, knockback away from {@code from} and a lift (both grow with Power %, never on a boss). The
	 * forms' perks: Super Saiyan 2's melee can crit (the hit's 100% Power value) and chains lightning; God's Ki ignores 40% of
	 * armour; Weakness cuts melee; a melee hit feeds Battle Hunger.
	 */
	static boolean strike(ServerPlayer p, LivingEntity t, Vec3 from, float damage, double knockback, double lift, boolean melee, boolean finisher) {
		if (t == p || !t.isAlive() || !HeroTargets.canHarm(p, t)) {
			return false;
		}
		SaiyanForm form = Saiyan.form(p);
		float d = damage;
		boolean ssj2 = melee && form == SaiyanForm.SSJ2;
		if (ssj2 && p.getRandom().nextFloat() < SaiyanConfig.SSJ2_CRIT) {
			d *= 2f / (1f + form.power);
			p.crit(t);
		}
		if (melee && p.hasEffect(MobEffects.WEAKNESS)) {
			d *= 1f - SaiyanKitConfig.WEAKNESS_MELEE;
		}
		if (!uncapped) {
			d = Math.min(d, maxHit(form));
		} // v0.18.7: Thor's 60 a hit (100 in the ultimate forms), after every bonus
		Vec3 at = centre(t);
		AttributeInstance armor = ignoreArmour || !melee && form == SaiyanForm.SSG ? t.getAttribute(Attributes.ARMOR) : null;
		if (armor != null) {
			armor.addOrUpdateTransientModifier(new AttributeModifier(PIERCE_ID, ignoreArmour ? -1.0 : -SaiyanConfig.SSG_ARMOR_IGNORE,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		float before = t.getHealth() + t.getAbsorptionAmount();
		boolean dealt = AbilityHelpers.hurtBurst(p, t, p.level().damageSources().playerAttack(p), d);
		if (armor != null) {
			armor.removeModifier(PIERCE_ID);
		}
		// another power's rules may cancel the hit and re-issue it changed: hurt() then says false although it landed
		if (!dealt && t.isAlive() && t.getHealth() + t.getAbsorptionAmount() >= before - 1.0e-4f) {
			return false;
		}
		if (!isBoss(t)) {
			double k = 1.0 + SaiyanKitConfig.KNOCKBACK_POWER * form.power;
			if (knockback > 0) {
				AbilityHelpers.knockbackFrom(t, from, knockback * k);
			}
			if (knockback > 0.3 || lift > 0) {
				THROWN.values().removeIf(x -> x[0] < t.level().getGameTime());
				THROWN.putIfAbsent(t.getUUID(), new double[] { t.level().getGameTime() + 120, t.getY() });
			}
			if (lift != 0) {
				AbilityHelpers.push(t, new Vec3(0, lift * (0.7 + 0.3 * k), 0));
			}
		}
		if (melee && !countering) {
			Saiyan.battleHunger(p, finisher);
		}
		if (ssj2) {
			chain(p, t, at, d * SaiyanConfig.SSJ2_CHAIN_SHARE);
		}
		return true;
	}

	/** Super Saiyan 2: lightning jumps from the one struck to the 3 nearest enemies within 4 blocks. */
	private static void chain(ServerPlayer p, LivingEntity struck, Vec3 at, float damage) {
		List<LivingEntity> near = around(p, at, SaiyanConfig.SSJ2_CHAIN_RANGE);
		near.removeIf(e -> e == struck || !HeroTargets.isHostile(p, e));
		near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(struck)));
		for (LivingEntity e : near.subList(0, Math.min(SaiyanConfig.SSJ2_CHAIN, near.size()))) {
			fx(p, SaiyanKitFxPayload.LIGHTNING, e.getId(), at, centre(e), 1f, 0x9FD8FF, 0);
			AbilityHelpers.hurtBurst(p, e, p.level().damageSources().playerAttack(p), Math.min(damage, maxHit(Saiyan.form(p))));
		}
	}

	/** v0.18.7: the most one hit can do in {@code f} ({@link SaiyanKitConfig#MAX_HIT}, or the ultimate forms' 100). */
	public static float maxHit(SaiyanForm f) {
		return f.ultra() || f == SaiyanForm.ULTRA_EGO ? SaiyanKitConfig.MAX_HIT_ULTIMATE : SaiyanKitConfig.MAX_HIT;
	}

	/** Who stands in front, nearest first: within {@code range}, inside a cone ({@code minDot} of the look). */
	static List<LivingEntity> inFront(ServerPlayer p, double range, double minDot) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(range))) {
			if (e == p || !e.isAlive()) {
				continue;
			}
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.length() - e.getBbWidth() * 0.5 > range || to.lengthSqr() > 0.25 && to.normalize().dot(look) < minDot) {
				continue;
			}
			out.add(e);
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		return out;
	}

	static LivingEntity nearestInFront(ServerPlayer p, double range) {
		List<LivingEntity> l = inFront(p, range, 0.5);
		return l.isEmpty() ? null : l.get(0);
	}

	/** Creatures whose box is within {@code radius} of {@code c}. */
	static List<LivingEntity> around(ServerPlayer p, Vec3 c, double radius) {
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(c, c).inflate(radius + 2))) {
			if (e != p && e.isAlive() && Math.sqrt(AbilityHelpers.distanceSqToBox(e, c)) <= radius) {
				out.add(e);
			}
		}
		return out;
	}

	/** Everyone a beam or a dragon of half-width {@code width} passes through between two points. */
	static Set<LivingEntity> along(ServerPlayer p, Vec3 from, Vec3 to, double width) {
		Set<LivingEntity> out = new HashSet<>();
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(from, to).inflate(width + 1.0))) {
			AABB box = e.getBoundingBox().inflate(width);
			if (e != p && e.isAlive() && (box.contains(from) || box.clip(from, to).isPresent())) {
				out.add(e);
			}
		}
		return out;
	}

	/** A mob that loses its target (Solar Flare). */
	static void dropTarget(Mob m) {
		m.setTarget(null);
		m.getNavigation().stop();
		m.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
	}
}
