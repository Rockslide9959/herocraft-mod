package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: what every Sentry Age suit's moves share -- the C key (a tap is the suit's signature move, held 1 s is the Reactor
 * Overload; Shift + hold C is Sentry Mode, {@link SentryShiftC}) and the cooldown / energy checks for moves that pay for themselves.
 */
public final class EraThreeCommon {
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 400;
	public static final float OVERLOAD_ENERGY = 60f;

	/** One suit's C: its kit move id, its overload id, and the tap move with its own cooldown and energy. */
	record CKey(String suit, String cId, String overloadId, String tapId, int tapCooldown, float tapEnergy, Predicate<ServerPlayer> tap) {
	}

	private static final Map<String, CKey> C_KEYS = new HashMap<>();
	private static final Map<String, CKey> BY_MOVE = new HashMap<>();
	/** True while a parked suit fires: its shots carry the owner's name but are not the owner's own attack. */
	public static boolean sentryActing;
	/** What a sentry suit's shot is worth right now: more while the Legion Command leads it ({@code EraThreeLegion.LINK_DAMAGE}). */
	public static float linkFactor = 1f;

	private static final class Held {
		final String suit;
		final long since;
		boolean done;

		Held(String suit, long since) {
			this.suit = suit;
			this.since = since;
		}
	}

	private static final Map<UUID, Held> HELD = new HashMap<>();

	private EraThreeCommon() {
	}

	/** The kit id of a suit's Reactor Overload ({@code e3mk11_reactor_overload}). */
	public static String overloadId(String suitId) {
		return (com.projecthero.mod.ironman.suit.EraFour.is(suitId) ? "e4" : "e3") + suitId.replace("mark_", "mk") + "_reactor_overload";
	}

	static void registerC(CKey key) {
		C_KEYS.put(key.suit(), key);
		BY_MOVE.put(key.cId(), key);
		IronManEraOne.register(key.cId(), (p, suit, m, pressed) -> cKey(p, suit, key, pressed));
	}

	/** Is this kit move an Era III C key (its tap and its hold check and pay their own)? */
	public static boolean isC(String moveId) {
		return cMove(moveId) != null;
	}

	/** Cooldown (ticks) and energy of an Era III C key's tap move; null for any other move. */
	public static float[] cMove(String moveId) {
		IronManEraOne.has(moveId); // the moves are registered
		CKey k = BY_MOVE.get(moveId);
		return k == null ? null : new float[] { k.tapCooldown(), k.tapEnergy() };
	}

	/**
	 * A synced note for the HUD's key cell {@code cell} (1 = R .. 6 = C): {@code Long.MAX_VALUE} = lit until cleared, a small number = that
	 * count, null = nothing. Its word is {@code hud.projecthero.ironman.e3.<suit>.<cell>}.
	 */
	static void flag(ServerPlayer p, String suit, int cell, Long value) {
		String k = suit + "/e3_lit_" + cell;
		TonyStarkState st = TonyStark.state(p);
		if (java.util.Objects.equals(st.abilityReadyAt.get(k), value)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (value == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, value);
		}
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, c);
	}

	/** Either side: the note on that key cell ({@link #flag}); 0 = none. */
	public static long lit(TonyStarkState state, String suit, int cell) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(suit + "/e3_lit_" + cell, 0L);
	}

	/** A worn Era III suit's reactor regen: the Starbound in the sun (x2) or under a roof (x0.5). */
	public static float regenFactor(ServerPlayer p, String suitId) {
		return EraThreeStarbound.SUIT.equals(suitId) ? EraThreeStarbound.regenFactor(p) : EraFourGodkiller.SUIT.equals(suitId) ? GodkillerArsenal.regen(p) : 1f;
	}

	static boolean wearing(ServerPlayer p, String suit) {
		return suit.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, suit)
				|| com.projecthero.mod.ironman.suit.SuitParts.covers(suit) && suit.equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p));
	}

	static boolean cooledDown(ServerPlayer p, String suit, String key) {
		if (TonyStark.abilityReady(p, suit, key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit, key) / 20.0f)), true);
		return false;
	}

	private static boolean cKey(ServerPlayer p, IronManSuit suit, CKey key, boolean pressed) {
		if (pressed) {
			HELD.put(p.getUUID(), new Held(key.suit(), p.level().getGameTime()));
			return false;
		}
		Held h = HELD.remove(p.getUUID());
		if (h != null && !h.done && h.suit.equals(key.suit())) {
			cRelease(p, suit, key, (int) (p.level().getGameTime() - h.since));
		}
		return false; // both halves start their own cooldown and pay for themselves
	}

	private static boolean cRelease(ServerPlayer p, IronManSuit suit, CKey key, int heldTicks) {
		if (heldTicks >= OVERLOAD_HOLD_TICKS) {
			return overload(p, suit, key);
		}
		if (!cooledDown(p, key.suit(), key.tapId()) || !IronManEraOne.canPayAmount(p, suit, key.tapEnergy()) || !key.tap().test(p)) {
			return false;
		}
		TonyStark.triggerCooldown(p, key.suit(), key.tapId(), key.tapCooldown());
		IronManEraOne.payAmount(p, suit, key.tapEnergy());
		return true;
	}

	private static boolean overload(ServerPlayer p, IronManSuit suit, CKey key) {
		if (!cooledDown(p, key.suit(), key.overloadId()) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(key.cId()));
		TonyStark.triggerCooldown(p, key.suit(), key.overloadId(), OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C held {@code holdTicks} and let go. True when either half went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		CKey key = C_KEYS.get(IronManArmor.wornSuitId(p));
		return key != null && cRelease(p, IronManSuits.byId(key.suit()), key, holdTicks);
	}

	/** The overload's charge while C is held; at 1 s it goes off by itself. */
	static void serverTick(MinecraftServer server) {
		EraThreeDash.serverTick(server);
		EraThreeWraith.serverTick(server);
		EraThreeStarbound.serverTick(server);
		EraThreeLegion.serverTick(server);
		for (Iterator<Map.Entry<UUID, Held>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Held> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Held h = e.getValue();
			if (p == null || !p.isAlive() || !wearing(p, h.suit)) {
				it.remove();
				continue;
			}
			if (h.done) {
				continue;
			}
			long held = p.level().getGameTime() - h.since;
			if (held >= 4) {
				IronManAbilityFx.hold(p, IronManAbilityFx.MK9I_OVERLOAD_CHARGE);
				if (held % 4 == 0) {
					Vec3 c = EraOneMk34Access.chest(p);
					p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 1 + (int) (held / 6), 0.12, 0.12, 0.12, 0.04);
				}
				if (held == 6) {
					IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.35f, 0.9f);
				}
			}
			if (held >= OVERLOAD_HOLD_TICKS) {
				h.done = true;
				overload(p, IronManSuits.byId(h.suit), C_KEYS.get(h.suit));
			}
		}
	}

	public static void clearSessionState() {
		HELD.clear();
		sentryActing = false;
		linkFactor = 1f;
		EraThreeDash.clear();
		EraThreeMarks.clear();
		EraThreeWraith.clear();
		EraThreeStarbound.clear();
	}
}
