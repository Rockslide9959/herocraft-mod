package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.attachment.ModAttachments;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Era I: everything the Mk II Golden Avenger's moves leave RUNNING (numbers in {@link EraOneMk2Moves}) -- the
 * Charged Repulsor wind-up, the Skate Charge, the Jet Skates (a toggle), the Boot Jets' rise and glide, the Chest Searchlight
 * (a toggle with its light blocks), the Image Reproducer's holograms, Reverse Magnetism's projectile deflection, the Ground
 * Pound dive and the C hold (Reactor Overload; the armed x2 itself is {@link EraOneMk12State}'s, shared with the Mk I).
 *
 * <p>Static server state keyed by player UUID, cleared by {@link #clearSessionState} ({@code ServerStateReset}) and per player
 * on disconnect. Ticked on the server tick, and every status ends the moment its suit comes off, is swapped or is disabled
 * ({@link #shutDown}). Every searchlight light block is taken down again on toggle-off, suit-off, death, logout, dimension
 * change and {@code SERVER_STOPPING} (only ever put into air / a water source, only removed while still a light block), so none
 * is ever saved. The holograms are never saved either ({@code noSave}) and vanish with their owner.
 */
public final class EraOneMk2State {
	private EraOneMk2State() {
	}

	/** One placed searchlight light block. */
	record Light(ResourceKey<Level> dim, BlockPos pos, boolean waterlogged) {
	}

	static final class Rt {
		String suit;
		long chargeStart;
		/** v0.17.7 (user) Charged Repulsor: the left palm's second hit is due (0 = none), its damage, full charge, targets, line. */
		long secondAt;
		float secondDamage;
		boolean secondFull;
		final List<Integer> secondIds = new ArrayList<>();
		Vec3 secondDir;
		/** Skate Charge: the path (start, level direction, length), its own tick clock, the damage and who it already hit. */
		Vec3 chargeFrom;
		Vec3 chargeDir;
		double chargeLen;
		int chargeTick;
		float chargeDamage;
		boolean charging;
		long chargeSafeUntil;
		final Set<Integer> chargeHit = new HashSet<>();
		/** Jet Skates: out (since when). */
		boolean skates;
		long skatesSince;
		/** Boot Jets: when they fired, when the glide started (0 = rising), fall-safe until, the one re-boost used. */
		long jetsStart;
		long jetsGlideStart;
		long jetsSafeUntil;
		boolean jetsReboosted;
		/** v0.17.7 round 2 (user) the Shift+X key (tap = Magnetic Swing, hold 2 s = Jet Skates toggle). */
		long xDownAt;
		boolean xHeld;
		boolean xHoldDone;
		/** Magnetic Swing: on the tether (anchor, rope length, its own tick clock and velocity), fall-safe until. */
		boolean swinging;
		Vec3 swingAnchor;
		double swingRope;
		int swingTick;
		Vec3 swingVel = Vec3.ZERO;
		long swingSafeUntil;
		/** Chest Searchlight: on, its light blocks, and when each mob may be made to lose you again. */
		boolean light;
		final List<Light> lights = new ArrayList<>();
		final Map<Integer, Long> loseAgainAt = new HashMap<>();
		/** Image Reproducer: the holograms standing. */
		final List<UUID> decoys = new ArrayList<>();
		/** Reverse Magnetism: projectiles turned back until. */
		long deflectUntil;
		/** Ground Pound: diving. */
		boolean pounding;
		long poundStart;
		/** Round 3: the floor Ground Pound's launch up is running (the dive starts at its top). */
		boolean poundLaunching;
		/** The C key (tap = Ground Pound, hold 1 s = Reactor Overload). */
		long cDownAt;
		boolean cHeld;
		boolean cOverloadDone;

		boolean idle(long now) {
			return chargeStart == 0L && secondAt == 0L && !charging && chargeSafeUntil <= now && !skates && jetsSafeUntil <= now && !light && lights.isEmpty()
					&& decoys.isEmpty() && deflectUntil <= now && !pounding && !cHeld && !xHeld && !swinging && swingSafeUntil <= now;
		}
	}

	private static final Map<UUID, Rt> RT = new HashMap<>();
	private static boolean initialized;

	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk2State::serverTick);
		ServerLifecycleEvents.SERVER_STOPPING.register(EraOneMk2State::takeEverythingDown);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer(), server));
		// a crash can leave the synced searchlight flag / skate modifiers on a saved player: clear them on join
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> clearFlags(handler.getPlayer()));
	}

	public static void clearSessionState() {
		RT.clear();
	}

	static Rt rt(ServerPlayer p, IronManSuit suit) {
		Rt r = RT.computeIfAbsent(p.getUUID(), k -> new Rt());
		r.suit = suit.id();
		return r;
	}

	static Rt peek(ServerPlayer p) {
		return RT.get(p.getUUID());
	}

	private static void forget(ServerPlayer p, MinecraftServer server) {
		Rt r = RT.remove(p.getUUID());
		if (r != null) {
			removeLights(server, r);
			discardDecoys(server, r);
			clearSkateModifiers(p);
		}
	}

	private static void takeEverythingDown(MinecraftServer server) {
		for (Rt r : RT.values()) {
			removeLights(server, r);
			discardDecoys(server, r);
		}
	}

	// ------------------------------------------------------------------ queries (HUD / gametests)

	public static boolean charging(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.chargeStart != 0L;
	}

	public static boolean skateCharging(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.charging;
	}

	public static boolean skating(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.skates;
	}

	public static boolean jetsSafe(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.jetsSafeUntil > p.level().getGameTime();
	}

	public static boolean gliding(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.jetsGlideStart != 0L && r.jetsSafeUntil > p.level().getGameTime();
	}

	/** v0.17.7 round 2: on the Magnetic Swing's tether right now. */
	public static boolean swinging(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.swinging;
	}

	/** v0.17.7 round 2: fall-safe after a Magnetic Swing (on the tether or until the landing). */
	public static boolean swingSafe(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && (r.swinging || r.swingSafeUntil > p.level().getGameTime());
	}

	/** v0.17.7 round 2: is Shift+X held down right now (pressed, not yet released)? */
	public static boolean xHeld(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.xHeld;
	}

	public static boolean searchlight(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.light;
	}

	/** Gametests: where the searchlight's light blocks are right now. */
	public static List<BlockPos> lightPositions(ServerPlayer p) {
		Rt r = peek(p);
		List<BlockPos> out = new ArrayList<>();
		if (r != null) {
			for (Light l : r.lights) {
				out.add(l.pos());
			}
		}
		return out;
	}

	public static List<IronManHoloDecoyEntity> decoys(ServerPlayer p) {
		Rt r = peek(p);
		List<IronManHoloDecoyEntity> out = new ArrayList<>();
		if (r != null) {
			for (UUID id : r.decoys) {
				if (p.serverLevel().getEntity(id) instanceof IronManHoloDecoyEntity d && d.isAlive()) {
					out.add(d);
				}
			}
		}
		return out;
	}

	public static boolean deflecting(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.deflectUntil > p.level().getGameTime();
	}

	public static boolean pounding(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.pounding;
	}

	public static boolean cHeld(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.cHeld;
	}

	// ------------------------------------------------------------------ damage hook (EraOneMk12State.incomingFactor)

	/** Incoming: while Reverse Magnetism's deflection runs, projectiles never hurt. 1 = untouched. */
	public static float incomingFactor(ServerPlayer player, DamageSource source) {
		Rt r = peek(player);
		if (r == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return 1f;
		}
		if (r.deflectUntil > player.level().getGameTime()
				&& (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) {
			IronManSounds.play(player, IronManSounds.SHIELD_DEFLECT, 0.8f, 1.3f);
			return 0f;
		}
		return 1f;
	}

	// ------------------------------------------------------------------ the tick

	private static void serverTick(MinecraftServer server) {
		if (RT.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Rt>> it = RT.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Rt> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			Rt r = en.getValue();
			if (p == null) {
				removeLights(server, r);
				discardDecoys(server, r);
				it.remove();
				continue;
			}
			if (!p.isAlive() || r.suit == null || !r.suit.equals(IronManArmor.wornSuitId(p)) || IronManIntegrity.disabled(p, r.suit)
					|| !IronManArmor.hasChestplate(p, r.suit)) {
				shutDown(p, r);
				it.remove();
				continue;
			}
			tickPlayer(p, r);
			if (r.idle(p.level().getGameTime())) {
				it.remove();
			}
		}
	}

	/** Gametest helper: one server tick of everything here. */
	public static void tickForTests(MinecraftServer server) {
		serverTick(server);
	}

	private static void tickPlayer(ServerPlayer p, Rt r) {
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		IronManSuit suit = IronManSuits.byId(r.suit);
		if (r.chargeStart != 0L) {
			EraOneMk2Moves.chargeWindup(p, r, now);
		}
		if (r.secondAt != 0L && now >= r.secondAt) {
			EraOneMk2Moves.chargedSecond(p, r);
		}
		if (r.charging) {
			r.charging = EraOneMk2Moves.chargeTick(p, r);
		}
		if (r.chargeSafeUntil > now) {
			p.resetFallDistance();
			if (!r.charging && now - (r.chargeSafeUntil - EraOneMk2Moves.SKATE_CHARGE_SAFE_TICKS) > 4 && (p.onGround() || p.isInWater())) {
				r.chargeSafeUntil = 0L;
			}
		}
		if (r.cHeld) {
			EraOneMk2Moves.cHoldTick(p, suit, r, now);
		}
		if (r.xHeld) {
			EraOneMk2Moves.xHoldTick(p, r, now);
		}
		if (r.swinging) {
			r.swinging = EraOneMk2Moves.swingTick(p, r, now);
		}
		if (r.swingSafeUntil > now) {
			p.resetFallDistance();
			if (!r.swinging && now - (r.swingSafeUntil - EraOneMk2Moves.SWING_SAFE_TICKS) > 4 && (p.onGround() || p.isInWater())) {
				r.swingSafeUntil = 0L;
			}
		}
		if (r.pounding) {
			EraOneMk2Moves.poundTick(p, r, now);
		}
		if (r.skates) {
			skatesTick(p, suit, r, now);
		}
		if (r.jetsSafeUntil > now) {
			jetsTick(p, r, now);
		}
		if (r.light) {
			lightTick(p, suit, r, now);
		}
		if (!r.decoys.isEmpty()) {
			r.decoys.removeIf(id -> !(level.getEntity(id) instanceof IronManHoloDecoyEntity d) || !d.isAlive());
		}
		if (r.deflectUntil > now) {
			Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
			if (now % 4 == 0) {
				IronManComicAccess.ring(level, c, 1.4, ParticleTypes.ELECTRIC_SPARK, 10);
			}
			if (now % 6 == 0) {
				IronManComicAccess.ring(level, c.add(0, -0.4, 0), 1.6, EraOneMk2Moves.GOLD_SMALL, 10);
			}
			if (now % 20 == 0) {
				IronManSounds.play(p, IronManSounds.SHIELD_HUM, 0.35f, 1.5f);
			}
			EraOneMk2Moves.deflect(p, c);
		} else if (r.deflectUntil != 0L) {
			r.deflectUntil = 0L;
			IronManSounds.play(p, IronManSounds.SHIELD_DOWN, 0.6f, 1.4f);
		}
	}

	// ------------------------------------------------------------------ jet skates

	/** Why the skates cannot come out right now (a lang key tail), or null. */
	/** In water (the flag, or water at the feet -- the flag only updates on a moving player's tick). */
	static boolean inWater(ServerPlayer p) {
		return p.isInWater() || p.level().getFluidState(p.blockPosition()).is(net.minecraft.tags.FluidTags.WATER);
	}

	static String skateRefusal(ServerPlayer p) {
		if (inWater(p)) {
			return "skates_water";
		}
		if (IronManFlight.isFlying(p) || p.getAbilities().flying || p.isFallFlying()) {
			return "skates_flying";
		}
		return null;
	}

	static void unfoldSkates(ServerPlayer p, Rt r) {
		r.skates = true;
		r.skatesSince = p.level().getGameTime();
		modifier(p, Attributes.MOVEMENT_SPEED, EraOneMk2Moves.SKATES_SPEED_ID, EraOneMk2Moves.SKATES_SPEED_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		modifier(p, Attributes.JUMP_STRENGTH, EraOneMk2Moves.SKATES_JUMP_ID, EraOneMk2Moves.SKATES_JUMP_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		modifier(p, Attributes.STEP_HEIGHT, EraOneMk2Moves.SKATES_STEP_ID, EraOneMk2Moves.SKATES_STEP_BONUS,
				AttributeModifier.Operation.ADD_VALUE);
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.05, p.getZ(), 14, 0.3, 0.02, 0.3, 0.1);
		level.sendParticles(EraOneMk2Moves.GOLD, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.3, 0.02, 0.3, 0.0);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_SKATES_TOGGLE, IronManAbilityFx.MK2_TOGGLE_TICKS);
		IronManSounds.play(p, IronManSounds.SERVO, 0.9f, 1.5f);
		IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 1.6f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.skates_on"), true);
	}

	/** The skates fold away ({@code announce} = the action-bar note: a manual fold or an auto-fold with a reason given). */
	static void foldSkates(ServerPlayer p, Rt r, boolean announce) {
		if (!r.skates) {
			return;
		}
		r.skates = false;
		clearSkateModifiers(p);
		IronManSounds.play(p, IronManSounds.SERVO, 0.7f, 1.2f);
		IronManSounds.play(p, IronManSounds.RELEASE, 0.5f, 1.5f);
		if (announce) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.skates_off"), true);
		}
	}

	/** Auto-fold with a reason (out of power, water, flying). */
	private static void autoFold(ServerPlayer p, Rt r, String why) {
		foldSkates(p, r, false);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.skates_folded_" + why), true);
	}

	private static void skatesTick(ServerPlayer p, IronManSuit suit, Rt r, long now) {
		if (suit == null || !IronManEraOne.drainTick(p, suit, "e1mk2_jet_skates")) {
			autoFold(p, r, "power");
			return;
		}
		if (inWater(p)) {
			autoFold(p, r, "water");
			return;
		}
		if (IronManFlight.isFlying(p) || p.getAbilities().flying || p.isFallFlying()) {
			autoFold(p, r, "flying");
			return;
		}
		// v0.17.7 round 2 (user): the push-off sparks, flame and scrape are timed to each stride on every viewer's client
		// (IronManMk2SkatesLayer.clientTick); here only a faint gold wake behind the heels
		ServerLevel level = p.serverLevel();
		double speed = p.getDeltaMovement().horizontalDistance();
		if (p.onGround() && speed > 0.05 && now % 4 == 0) {
			Vec3 back = EraOneMk1Moves.flatLook(p).scale(-0.4);
			level.sendParticles(EraOneMk2Moves.GOLD_SMALL, p.getX() + back.x, p.getY() + 0.1, p.getZ() + back.z, 1, 0.15, 0.0, 0.15, 0.0);
		}
	}

	private static void clearSkateModifiers(ServerPlayer p) {
		clear(p, Attributes.MOVEMENT_SPEED, EraOneMk2Moves.SKATES_SPEED_ID);
		clear(p, Attributes.JUMP_STRENGTH, EraOneMk2Moves.SKATES_JUMP_ID);
		clear(p, Attributes.STEP_HEIGHT, EraOneMk2Moves.SKATES_STEP_ID);
	}

	// ------------------------------------------------------------------ boot jets

	private static void jetsTick(ServerPlayer p, Rt r, long now) {
		p.resetFallDistance();
		long age = now - r.jetsStart;
		ServerLevel level = p.serverLevel();
		if (age < 10 && now % 2 == 0) {
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 5, 0.12, 0.05, 0.12, 0.02);
			level.sendParticles(EraOneMk2Moves.GOLD_SMALL, p.getX(), p.getY(), p.getZ(), 2, 0.15, 0.05, 0.15, 0.0);
		}
		// the apex: the server's own copy of the velocity can lag the client's, so the rise's predicted length counts too
		if (r.jetsGlideStart == 0L && age > 3 && (p.getDeltaMovement().y <= 0.0 || age >= riseTicks(r.jetsReboosted
				? EraOneMk2Moves.BOOT_JETS_REBOOST_VY : EraOneMk2Moves.BOOT_JETS_VY))) {
			r.jetsGlideStart = now; // the apex: the glide starts
			IronManComicAccess.pose(p, IronManAbilityFx.MK2_GLIDE, EraOneMk2Moves.BOOT_JETS_GLIDE_TICKS);
			IronManSounds.play(p, IronManSounds.THRUSTER, 0.5f, 1.4f);
		}
		if (r.jetsGlideStart != 0L && now - r.jetsGlideStart < EraOneMk2Moves.BOOT_JETS_GLIDE_TICKS && !p.onGround() && !p.isInWater()
				&& !r.swinging) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK2_GLIDE);
			Vec3 nv = glideVelocity(p.getDeltaMovement(), p.getLookAngle(), p.getXRot());
			if (nv.distanceToSqr(p.getDeltaMovement()) > 1.0e-5) {
				IronManComicAccess.launch(p, nv);
			}
			if (now % 3 == 0) {
				level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() - 0.05, p.getZ(), 2, 0.1, 0.02, 0.1, 0.0);
				level.sendParticles(EraOneMk2Moves.GOLD_SMALL, p.getX(), p.getY(), p.getZ(), 1, 0.1, 0.02, 0.1, 0.0);
			}
			if (now % 12 == 0) {
				IronManSounds.loop(p, IronManSounds.THRUSTER, 0.3f, 1.5f);
			}
		}
		if (age > 6 && (p.onGround() || p.isInWater())) {
			r.jetsSafeUntil = 0L;
			r.jetsGlideStart = 0L;
		}
	}

	/**
	 * v0.17.7 round 2 (user): one tick of the Boot Jets' glide -- the horizontal velocity turns toward the look
	 * ({@code BOOT_JETS_GLIDE_TURN} of the way a tick) at the glide speed, the fall held to {@code BOOT_JETS_GLIDE_FALL}; looking
	 * well down ({@code BOOT_JETS_DIVE_FROM_DEG}..{@code _FULL_DEG}) trades height for speed, down to {@code BOOT_JETS_DIVE_FALL}.
	 * Public for the tests.
	 */
	/** Ticks a jump at {@code vy} rises for (vanilla gravity 0.08 and drag 0.98 a tick). */
	static int riseTicks(double vy) {
		int n = 0;
		while (vy > 0 && n < 60) {
			vy = (vy - 0.08) * 0.98;
			n++;
		}
		return n;
	}

	public static Vec3 glideVelocity(Vec3 v, Vec3 look, float pitchDeg) {
		double dive = Math.max(0.0, Math.min(1.0, (pitchDeg - EraOneMk2Moves.BOOT_JETS_DIVE_FROM_DEG)
				/ (EraOneMk2Moves.BOOT_JETS_DIVE_FULL_DEG - EraOneMk2Moves.BOOT_JETS_DIVE_FROM_DEG)));
		double speed = EraOneMk2Moves.BOOT_JETS_GLIDE_SPEED + (EraOneMk2Moves.BOOT_JETS_DIVE_SPEED - EraOneMk2Moves.BOOT_JETS_GLIDE_SPEED) * dive;
		double fall = EraOneMk2Moves.BOOT_JETS_GLIDE_FALL + (EraOneMk2Moves.BOOT_JETS_DIVE_FALL - EraOneMk2Moves.BOOT_JETS_GLIDE_FALL) * dive;
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize().scale(speed);
		double k = EraOneMk2Moves.BOOT_JETS_GLIDE_TURN;
		double vy0 = Math.min(v.y, 0.0);
		double vy = Math.max(vy0, fall);
		if (dive > 0) {
			vy = Math.max(fall, Math.min(vy, fall * 0.6 + vy0 * 0.4)); // nosing down pulls the fall toward the dive rate
		}
		return new Vec3(v.x + (flat.x - v.x) * k, vy, v.z + (flat.z - v.z) * k);
	}

	// ------------------------------------------------------------------ chest searchlight

	private static void setLightFlag(ServerPlayer p, boolean on) {
		TonyStarkState s = TonyStark.state(p);
		boolean was = s.abilityReadyAt.getOrDefault(EraOneMk2Moves.SUIT + "/" + EraOneMk2Moves.SEARCHLIGHT_FLAG, 0L) == Long.MAX_VALUE;
		if (was == on) {
			return;
		}
		TonyStarkState c = s.copy();
		if (on) {
			c.abilityReadyAt.put(EraOneMk2Moves.SUIT + "/" + EraOneMk2Moves.SEARCHLIGHT_FLAG, Long.MAX_VALUE);
		} else {
			c.abilityReadyAt.remove(EraOneMk2Moves.SUIT + "/" + EraOneMk2Moves.SEARCHLIGHT_FLAG);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static void clearFlags(ServerPlayer p) {
		if (p == null) {
			return;
		}
		if (!RT.containsKey(p.getUUID())) {
			setLightFlag(p, false);
			clearSkateModifiers(p);
		}
	}

	static void lightOn(ServerPlayer p, Rt r) {
		r.light = true;
		setLightFlag(p, true);
		followLights(p, r);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_SEARCHLIGHT, IronManAbilityFx.MK2_TOGGLE_TICKS);
		Vec3 chest = IronManComicAccess.chest(p);
		p.serverLevel().sendParticles(ParticleTypes.END_ROD, chest.x, chest.y, chest.z, 8, 0.1, 0.1, 0.1, 0.05);
		IronManComicAccess.soundAt(p.serverLevel(), chest, SoundEvents.LEVER_CLICK, 0.7f, 1.4f);
		IronManSounds.play(p, IronManSounds.HUD_ON, 0.6f, 0.9f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.light_on"), true);
	}

	static void lightOff(ServerPlayer p, Rt r, boolean announce) {
		r.light = false;
		r.loseAgainAt.clear();
		setLightFlag(p, false);
		removeLights(p.getServer(), r);
		if (announce) {
			IronManComicAccess.soundAt(p.serverLevel(), p.getEyePosition(), SoundEvents.LEVER_CLICK, 0.6f, 0.9f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.light_off"), true);
		}
	}

	private static void lightTick(ServerPlayer p, IronManSuit suit, Rt r, long now) {
		if (suit == null || !IronManEraOne.drainTick(p, suit, ArmourySpec.W_SEARCHLIGHT)) {
			lightOff(p, r, false);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.light_power"), true);
			return;
		}
		followLights(p, r);
		ServerLevel level = p.serverLevel();
		Vec3 from = IronManComicAccess.chest(p);
		Vec3 dir = p.getLookAngle();
		double reach = IronManComicAccess.wallDistance(p, from, dir, EraOneMk2Moves.SEARCHLIGHT_RANGE);
		if (now % 3 == 0) {
			// the beam: a faint warm shaft of motes (the light blocks do the real lighting)
			for (double d = 1.0; d < reach; d += 2.5) {
				Vec3 m = from.add(dir.scale(d + (now % 6) * 0.2));
				level.sendParticles(EraOneMk2Moves.GOLD_SMALL, m.x, m.y, m.z, 1, 0.08 * d / 4, 0.08 * d / 4, 0.08 * d / 4, 0.0);
			}
		}
		if (now % EraOneMk2Moves.SEARCHLIGHT_SCAN_EVERY == 0) {
			scanBeam(p, r, now);
		}
		r.loseAgainAt.values().removeIf(t -> t <= now);
	}

	/**
	 * Mobs caught in the beam: outlined (Glowing) for a moment, refreshed while they stay in it, and the first time a mob that
	 * was after you is caught it loses you (its target and path reset) -- not again for {@link EraOneMk2Moves#SEARCHLIGHT_LOSE_COOLDOWN_TICKS}.
	 * Returns how many mobs it lit. Public for the tests.
	 */
	public static int scanBeam(ServerPlayer p, long now) {
		Rt r = peek(p);
		return r == null ? 0 : scanBeam(p, r, now);
	}

	private static int scanBeam(ServerPlayer p, Rt r, long now) {
		Vec3 from = IronManComicAccess.chest(p);
		Vec3 dir = p.getLookAngle();
		double reach = IronManComicAccess.wallDistance(p, from, dir, EraOneMk2Moves.SEARCHLIGHT_RANGE);
		double cos = Math.cos(Math.toRadians(EraOneMk2Moves.SEARCHLIGHT_HALF_DEG));
		int n = 0;
		ServerLevel level = p.serverLevel();
		for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(reach + 1.0),
				e -> e.isAlive() && !(e instanceof IronManHoloDecoyEntity))) {
			Vec3 to = IronManComicAccess.centre(mob).subtract(from);
			double len = to.length();
			if (len > reach + 0.5 || len < 0.5 || to.normalize().dot(dir) < cos) {
				continue;
			}
			n++;
			mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, EraOneMk2Moves.SEARCHLIGHT_GLOW_TICKS, 0, false, false, false), p);
			// v0.17.7 (user): the lamp briefly blinds what it holds on
			mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ArmourySpec.SEARCHLIGHT_BLIND_TICKS, 0), p);
			mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ArmourySpec.SEARCHLIGHT_BLIND_TICKS, 0), p);
			Long again = r.loseAgainAt.get(mob.getId());
			if (mob.getTarget() == p && (again == null || again <= now)) {
				mob.setTarget(null);
				mob.getNavigation().stop();
				r.loseAgainAt.put(mob.getId(), now + EraOneMk2Moves.SEARCHLIGHT_LOSE_COOLDOWN_TICKS);
				level.sendParticles(EraOneMk2Moves.GOLD, mob.getX(), mob.getEyeY() + 0.2, mob.getZ(), 6, 0.2, 0.15, 0.2, 0.0);
			}
		}
		return n;
	}

	/** The cells the beam should light: where it lands, and every {@code SPACING} blocks before that. */
	private static List<BlockPos> wantedCells(ServerPlayer p) {
		List<BlockPos> out = new ArrayList<>();
		Vec3 from = IronManComicAccess.chest(p);
		Vec3 dir = p.getLookAngle();
		double reach = IronManComicAccess.wallDistance(p, from, dir, EraOneMk2Moves.SEARCHLIGHT_RANGE);
		double end = Math.max(1.0, reach - 0.6);
		out.add(BlockPos.containing(from.add(dir.scale(end))));
		for (double d = end - EraOneMk2Moves.SEARCHLIGHT_LIGHT_SPACING; d > 2.0 && out.size() < EraOneMk2Moves.SEARCHLIGHT_MAX_LIGHTS;
				d -= EraOneMk2Moves.SEARCHLIGHT_LIGHT_SPACING) {
			BlockPos bp = BlockPos.containing(from.add(dir.scale(d)));
			if (!out.contains(bp)) {
				out.add(bp);
			}
		}
		return out;
	}

	private static boolean placeable(BlockState s) {
		return s.isAir() || s.is(Blocks.WATER) && s.getFluidState().isSource();
	}

	private static boolean ours(ServerLevel level, Light l) {
		return level != null && level.isLoaded(l.pos()) && level.getBlockState(l.pos()).is(Blocks.LIGHT);
	}

	private static void removeLight(ServerLevel level, Light l) {
		if (ours(level, l)) {
			BlockState back = l.waterlogged() ? Fluids.WATER.defaultFluidState().createLegacyBlock() : Blocks.AIR.defaultBlockState();
			// clients + light only: no neighbour updates (nothing next to a light block in the air cares)
			level.setBlock(l.pos(), back, Block.UPDATE_CLIENTS);
		}
	}

	static void removeLights(MinecraftServer server, Rt r) {
		if (server != null) {
			for (Light l : r.lights) {
				removeLight(server.getLevel(l.dim()), l);
			}
		}
		r.lights.clear();
	}

	/** Move the light blocks to where the beam lands now (only the cells that changed are touched). */
	private static void followLights(ServerPlayer p, Rt r) {
		ServerLevel level = p.serverLevel();
		List<BlockPos> wanted = wantedCells(p);
		for (Iterator<Light> it = r.lights.iterator(); it.hasNext();) {
			Light l = it.next();
			if (l.dim() != level.dimension() || !wanted.contains(l.pos()) || !ours(level, l)) {
				removeLight(p.getServer().getLevel(l.dim()), l);
				it.remove();
			}
		}
		for (BlockPos cell : wanted) {
			boolean have = false;
			for (Light l : r.lights) {
				have |= l.pos().equals(cell);
			}
			if (have || !level.isLoaded(cell)) {
				continue;
			}
			BlockState here = level.getBlockState(cell);
			if (!placeable(here)) {
				continue;
			}
			boolean water = here.is(Blocks.WATER);
			level.setBlock(cell, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, EraOneMk2Moves.SEARCHLIGHT_LIGHT_LEVEL)
					.setValue(BlockStateProperties.WATERLOGGED, water), Block.UPDATE_CLIENTS);
			r.lights.add(new Light(level.dimension(), cell.immutable(), water));
		}
	}

	// ------------------------------------------------------------------ image reproducer

	static void clearDecoys(ServerPlayer p, Rt r) {
		discardDecoys(p.getServer(), r);
	}

	private static void discardDecoys(MinecraftServer server, Rt r) {
		if (server != null) {
			for (UUID id : r.decoys) {
				for (ServerLevel level : server.getAllLevels()) {
					Entity e = level.getEntity(id);
					if (e instanceof IronManHoloDecoyEntity d) {
						d.vanish();
						break;
					}
				}
			}
		}
		r.decoys.clear();
	}

	// ------------------------------------------------------------------ ends

	/** The suit came off / was swapped / was disabled / its wearer died: every running status ends, held wind-ups are dropped. */
	static void shutDown(ServerPlayer p, Rt r) {
		r.chargeStart = 0L;
		r.secondAt = 0L;
		r.secondIds.clear();
		r.charging = false;
		r.chargeSafeUntil = 0L;
		r.cHeld = false;
		r.xHeld = false;
		r.swinging = false;
		r.swingSafeUntil = 0L;
		r.pounding = false;
		r.poundLaunching = false;
		r.jetsSafeUntil = 0L;
		r.deflectUntil = 0L;
		foldSkates(p, r, false);
		clearSkateModifiers(p);
		if (r.light || !r.lights.isEmpty()) {
			lightOff(p, r, false);
		}
		discardDecoys(p.getServer(), r);
	}

	private static void modifier(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
			ResourceLocation id, double amount, AttributeModifier.Operation op) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst != null) {
			inst.removeModifier(id);
			inst.addTransientModifier(new AttributeModifier(id, amount, op));
		}
	}

	private static void clear(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
			ResourceLocation id) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst != null) {
			inst.removeModifier(id);
		}
	}

	/** Gametests: the holograms' lure pass right now (normally every few ticks from each hologram's own tick). */
	public static void lureForTests(ServerPlayer p) {
		for (IronManHoloDecoyEntity d : decoys(p)) {
			d.lure();
		}
	}

	/** Is {@code e} one of {@code p}'s holograms? */
	public static boolean isDecoyOf(ServerPlayer p, LivingEntity e) {
		return e instanceof IronManHoloDecoyEntity d && d.ownerId().map(p.getUUID()::equals).orElse(false);
	}
}
