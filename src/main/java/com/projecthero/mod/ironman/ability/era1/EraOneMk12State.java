package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) Era I: everything the Mk I Cave-Forged moves leave RUNNING -- the flamethrower stream, the Gauntlet Smash
 * wind-up, rocket-jump fall safety, the Iron Shell, the Fire Nova ring, the Mk I's C hold and Reactor Overload (whose armed
 * x2 the Mk II's C hold shares). v0.17.7 (user): the Fire Wall is gone, and the Mk II's own running moves (skates,
 * searchlight, holograms, Ground Pound, Charged Repulsor...) moved to {@link EraOneMk2State} with its new moveset.
 *
 * <p>Static server state keyed by player UUID, cleared by {@link #clearSessionState}
 * ({@code ServerStateReset}) and per player on disconnect. Ticked on the server tick (not the suit ticker), and every
 * status ends the moment its suit comes off, is swapped or is disabled ({@link #shutDown}). The damage hooks
 * ({@link #incomingFactor}, {@link #outgoingMultiplier}) are read by {@code IronManComicState}.
 */
public final class EraOneMk12State {
	// ------------------------------------------------------------------ the numbers (plan rows Mk I / Mk II)
	// v0.17.7 (user): the Mk I's own numbers (flamethrower, Gauntlet Smash, rockets, Iron Shell, smoke...) live in EraOneMk1Moves
	/** Reactor Overload: armed for 10 s; the next hit lands x2, or (Mk I) the next 3 s of flamethrower. */
	public static final float OVERLOAD_MULT = 2f;
	public static final int OVERLOAD_ARMED_TICKS = 10 * 20;
	public static final int OVERLOAD_FLAME_TICKS = 3 * 20;

	// (the Iron Shell keeps the old Brace's modifier ids, so one left on a player by a crash is still cleared)
	private static final ResourceLocation SHELL_ROOT = ResourceLocation.fromNamespaceAndPath("projecthero", "e1_brace_root");
	private static final ResourceLocation SHELL_JUMP = ResourceLocation.fromNamespaceAndPath("projecthero", "e1_brace_jump");
	private static final ResourceLocation SHELL_KNOCK = ResourceLocation.fromNamespaceAndPath("projecthero", "e1_brace_knockback");

	private EraOneMk12State() {
	}

	// ------------------------------------------------------------------ per-player runtime

	static final class Rt {
		String suit;
		boolean flame;
		long flameStart;
		long smashStart;
		long rocketUntil;
		long rocketStart;
		long shellUntil;
		/** Fire Nova: when its ring started rolling out (0 = none), and where. */
		long novaStart;
		Vec3 novaAt;
		/** The C key (tap = Smoke Screen, hold 1 s = Reactor Overload): pressed when, still down, the hold already fired. */
		long cDownAt;
		boolean cHeld;
		boolean cOverloadDone;
		long overloadUntil;
		long overloadFlameUntil;
		long smokeUntil;
		Vec3 smokeAt;

		boolean idle(long now) {
			return !flame && smashStart == 0L && rocketUntil <= now && shellUntil == 0L && overloadUntil <= now
					&& overloadFlameUntil <= now && smokeUntil <= now && novaStart == 0L && !cHeld;
		}
	}

	private static final Map<UUID, Rt> RT = new HashMap<>();
	/** Set while the flamethrower deals its own damage, so {@link #outgoingMultiplier} knows the hit is flame. */
	private static final ThreadLocal<Boolean> FLAME_HIT = ThreadLocal.withInitial(() -> false);
	private static boolean initialized;

	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk12State::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	public static void clearSessionState() {
		RT.clear();
	}

	public static void forget(UUID player) {
		RT.remove(player);
	}

	static Rt rt(ServerPlayer p, IronManSuit suit) {
		Rt r = RT.computeIfAbsent(p.getUUID(), k -> new Rt());
		r.suit = suit.id();
		return r;
	}

	static Rt peek(ServerPlayer p) {
		return RT.get(p.getUUID());
	}

	// ------------------------------------------------------------------ queries (HUD / gametests)

	public static boolean flaming(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.flame;
	}

	/** v0.17.7 (user): is the Mk I's Iron Shell up? */
	public static boolean shelled(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.shellUntil > p.level().getGameTime();
	}

	/** v0.17.7 (user): is the Mk I's Gauntlet Smash winding up? */
	public static boolean smashing(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.smashStart != 0L;
	}

	public static boolean overloadArmed(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.overloadUntil > p.level().getGameTime();
	}

	public static boolean rocketSafe(ServerPlayer p) {
		Rt r = peek(p);
		return r != null && r.rocketUntil > p.level().getGameTime();
	}

	// ------------------------------------------------------------------ damage hooks (read by IronManComicState)

	/**
	 * Incoming: the Iron Shell stops 60% and every projectile; (v0.17.7 (user)) the Mk II's Reverse Magnetism stops every
	 * projectile outright while it deflects ({@link EraOneMk2State#incomingFactor}). 1 = untouched.
	 */
	public static float incomingFactor(ServerPlayer player, DamageSource source) {
		float mk2 = EraOneMk2State.incomingFactor(player, source);
		Rt r = peek(player);
		if (r == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return mk2;
		}
		long now = player.level().getGameTime();
		float f = mk2;
		if (r.shellUntil > now) {
			if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile) {
				f = 0f; // v0.17.7 (user): projectiles bounce off the Iron Shell
			}
			f *= EraOneMk1Moves.IRON_SHELL_FACTOR;
		}
		return f;
	}

	/**
	 * Outgoing: an armed Reactor Overload makes the wearer's next hit land x2 (and is spent); the flamethrower instead
	 * turns it into 3 s of double flame. 1 = untouched.
	 */
	public static float outgoingMultiplier(ServerPlayer attacker, LivingEntity target) {
		Rt r = peek(attacker);
		if (r == null) {
			return 1f;
		}
		long now = attacker.level().getGameTime();
		if (FLAME_HIT.get()) {
			if (r.overloadFlameUntil > now) {
				return OVERLOAD_MULT;
			}
			if (r.overloadUntil > now) {
				r.overloadUntil = 0L;
				r.overloadFlameUntil = now + OVERLOAD_FLAME_TICKS;
				attacker.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk12.overload_flame"), true);
				return OVERLOAD_MULT;
			}
			return 1f;
		}
		if (r.overloadUntil > now) {
			r.overloadUntil = 0L;
			if (attacker.level() instanceof ServerLevel sl) {
				Vec3 c = target.position().add(0, target.getBbHeight() * 0.6, 0);
				sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.4, 0.4, 0.4, 0.3);
				sl.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.08);
				IronManComicAccess.soundAt(sl, c, IronManSounds.ENERGY_IMPACT, 1.3f, 0.6f);
			}
			return OVERLOAD_MULT;
		}
		return 1f;
	}

	/** Run {@code r} as a flamethrower hit (see {@link #outgoingMultiplier}). */
	static void asFlame(Runnable r) {
		FLAME_HIT.set(true);
		try {
			r.run();
		} finally {
			FLAME_HIT.set(false);
		}
	}

	// ------------------------------------------------------------------ the tick

	private static void serverTick(MinecraftServer server) {
		if (RT.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Rt>> it = RT.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Rt> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			Rt r = en.getValue();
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
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		IronManSuit suit = IronManSuits.byId(r.suit);
		if (r.flame) {
			if (suit == null || !EraOneMk1Moves.flameTick(p, suit, r, now)) {
				r.flame = false;
			}
		}
		if (r.smashStart != 0L) {
			EraOneMk1Moves.smashWindup(p, r, now);
		}
		if (r.novaStart != 0L) {
			EraOneMk1Moves.novaTick(p, r, now);
		}
		if (r.cHeld) {
			EraOneMk1Moves.cHoldTick(p, suit, r, now);
		}
		if (r.rocketUntil > now) {
			p.resetFallDistance();
			if (now - r.rocketStart < 14 && now % 2 == 0) {
				level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 6, 0.15, 0.05, 0.15, 0.02);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(), p.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
			}
			if (now - r.rocketStart > 6 && (p.onGround() || p.isInWater())) {
				r.rocketUntil = 0L;
			}
		}
		if (r.shellUntil > now) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK1_IRON_SHELL);
			if (now % 6 == 0) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.5, 0.05, 0.5, 0.02);
				level.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.0, p.getZ(), 3, 0.4, 0.6, 0.4, 0.02);
			}
			EraOneMk1Moves.bounce(p);
		} else if (r.shellUntil != 0L) {
			endShell(p, r);
		}
		if (r.overloadUntil > now && now % 5 == 0) {
			Vec3 c = IronManComicAccess.chest(p);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 3, 0.15, 0.15, 0.15, 0.05);
		} else if (r.overloadUntil != 0L && r.overloadUntil <= now) {
			r.overloadUntil = 0L;
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk12.overload_faded"), true);
		}
		if (r.smokeUntil > now && r.smokeAt != null && p.position().distanceToSqr(r.smokeAt) < 5.5 * 5.5) {
			// standing in your own smoke: nothing out to 16 blocks can keep you as its target
			for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16.0), m -> m.getTarget() == p)) {
				m.setTarget(null);
			}
		}
	}

	// ------------------------------------------------------------------ ends

	static void startShell(ServerPlayer p, Rt r, long now) {
		r.shellUntil = now + EraOneMk1Moves.IRON_SHELL_TICKS;
		modifier(p, Attributes.MOVEMENT_SPEED, SHELL_ROOT, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		modifier(p, Attributes.JUMP_STRENGTH, SHELL_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		modifier(p, Attributes.KNOCKBACK_RESISTANCE, SHELL_KNOCK, 1.0, AttributeModifier.Operation.ADD_VALUE);
	}

	static void endShell(ServerPlayer p, Rt r) {
		r.shellUntil = 0L;
		clear(p, Attributes.MOVEMENT_SPEED, SHELL_ROOT);
		clear(p, Attributes.JUMP_STRENGTH, SHELL_JUMP);
		clear(p, Attributes.KNOCKBACK_RESISTANCE, SHELL_KNOCK);
		IronManSounds.play(p, IronManSounds.CLAMP, 0.8f, 1.3f);
	}

	/** The suit came off / was swapped / was disabled: every running status ends, held wind-ups are dropped. */
	static void shutDown(ServerPlayer p, Rt r) {
		r.flame = false;
		r.smashStart = 0L;
		r.novaStart = 0L;
		r.cHeld = false;
		r.overloadUntil = 0L;
		r.overloadFlameUntil = 0L;
		r.smokeUntil = 0L;
		if (r.shellUntil != 0L) {
			endShell(p, r);
		}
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

	// ------------------------------------------------------------------ shared bits

	/** How far the ground (or water) is below the wearer's feet, up to {@code reach} (reach if none). */
	static double groundGap(ServerPlayer p, double reach) {
		Vec3 from = p.position().add(0, 0.05, 0);
		var hit = p.level().clip(new ClipContext(from, from.subtract(0, reach, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return hit.getType() == HitResult.Type.MISS ? reach : from.y - hit.getLocation().y;
	}
}
