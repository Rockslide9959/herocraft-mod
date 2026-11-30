package com.projecthero.mod.ironman;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user, Mk III: "double-tap Left Ctrl while sprint-flying enters a boost mode at 45 b/s, like the Mark 4's Hydro Boost"):
 * the shared, PER-SUIT sprint-flight boost. A suit opts in with {@link #register register(suitId, blocksPerSecond)}; then a double tap
 * of the sprint key while that suit sprint-flies (client: {@code client.ironman.IronManSprintBoostClient}, sending
 * {@code IronManActionPayload.Action.SPRINT_BOOST}) switches the boost on ({@link #request}) and it stays on, with no time limit,
 * until the sprint flight ends ({@link #tick}): sprint let go, landed, flight off, the suit taken off / browned out / disabled.
 *
 * <p>The flag rides in the synced {@code TonyStarkState.abilityReadyAt} map ({@code <suit>/sprint_boost_on} = MAX), so every client
 * sees it: {@code DirectionalFlight} flies at the boost speed ({@link #multiplier}), the Mk III flight look gives it the boost pose
 * weight, the HUD shows a BOOST tag and the wearer gets an FOV kick. The Mk IV's underwater Hydro Boost keeps its own code.
 * Registered speeds are code (one entry per suit at mod init), never worlds or entities.
 */
public final class IronManSprintBoost {
	/** Two sprint-key presses within this many ticks count as the double tap. */
	public static final int DOUBLE_TAP_TICKS = 7;
	/** The synced flag's key (prefixed with the suit id). */
	public static final String KEY = "sprint_boost_on";

	private static final Map<String, Double> SPEEDS = new ConcurrentHashMap<>();
	private static boolean ticking;

	private IronManSprintBoost() {
	}

	/** {@code suitId} gets the boost: a double tap while sprint-flying flies it at {@code blocksPerSecond}. */
	public static synchronized void register(String suitId, double blocksPerSecond) {
		SPEEDS.put(suitId, blocksPerSecond);
		if (!ticking) {
			ticking = true;
			ServerTickEvents.END_SERVER_TICK.register(IronManSprintBoost::serverTick);
		}
	}

	/** The boost speed (blocks a second) for this suit, or 0 when it has none. */
	public static double speedFor(String suitId) {
		Double v = suitId == null ? null : SPEEDS.get(suitId);
		return v == null ? 0.0 : v;
	}

	public static boolean supports(String suitId) {
		return speedFor(suitId) > 0.0;
	}

	/** Is the flag on for {@code suitId}? Either side. */
	public static boolean on(TonyStarkState state, String suitId) {
		return state != null && suitId != null && state.abilityReadyAt.getOrDefault(suitId + "/" + KEY, 0L) == Long.MAX_VALUE;
	}

	/** Sprint-flying in a suit that may: flying, sprinting, the chestplate on (boots alone never sprint-fly). Either side. */
	public static boolean sprintFlying(Player p) {
		String suit = IronManArmor.wornSuitId(p);
		return p != null && suit != null && p.isSprinting() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				&& IronManArmor.hasChestplate(p, suit) && supports(suit);
	}

	/** Boosting right now: the flag for the worn suit and still sprint-flying. Either side (the client flight reads it). */
	public static boolean boosting(Player p) {
		if (p == null) {
			return false;
		}
		String suit = IronManArmor.wornSuitId(p);
		return on(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null), suit) && sprintFlying(p);
	}

	/**
	 * The flight speed multiplier for {@code suit} while sprint-flying ({@code sprintFlying}): the boost speed over the suit's own
	 * sprint speed while boosting, else 1.
	 */
	public static double multiplier(Player p, IronManSuit suit, boolean sprintFlying) {
		if (!sprintFlying || suit == null || suit.flightSprintBps() <= 0.0 || !boosting(p)) {
			return 1.0;
		}
		return Math.max(1.0, speedFor(suit.id()) / suit.flightSprintBps());
	}

	/** The client asked for the boost (the double tap): on if the worn suit has one and is sprint-flying and working. */
	public static boolean request(ServerPlayer p) {
		String suit = IronManArmor.wornSuitId(p);
		if (suit == null || !supports(suit) || !TonyStark.hasPower(p) || !IronManFlight.isFlying(p) || !p.isSprinting()
				|| !IronManArmor.hasChestplate(p, suit) || IronManEnergy.brownedOut(p, suit) || IronManIntegrity.disabled(p, suit)) {
			return false;
		}
		IronManSuit s = IronManSuits.byId(suit);
		if (s == null || !s.sprintFlight() || on(TonyStark.state(p), suit)) {
			return false;
		}
		sync(p, suit, Long.MAX_VALUE);
		if (p.level() instanceof ServerLevel level) {
			Vec3 back = p.position().add(0, 0.9, 0).subtract(p.getLookAngle().scale(0.8));
			level.sendParticles(ParticleTypes.FLASH, back.x, back.y, back.z, 1, 0, 0, 0, 0);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 0.9f, 0.7f);
		}
		IronManSounds.play(p, IronManSounds.SUPERSONIC, 0.7f, 1.0f);
		return true;
	}

	/** Gametests / server: is the flag on for the suit this player wears? */
	public static boolean on(ServerPlayer p) {
		return on(TonyStark.state(p), IronManArmor.wornSuitId(p));
	}

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tick(p);
		}
	}

	/** The boost ends when the sprint flight does (or the suit stops working / comes off). Public for the gametests. */
	public static void tick(ServerPlayer p) {
		TonyStarkState st = TonyStark.state(p);
		if (st == null || st.abilityReadyAt.isEmpty()) {
			return;
		}
		for (String suit : SPEEDS.keySet()) {
			if (!on(st, suit)) {
				continue;
			}
			boolean keep = suit.equals(IronManArmor.wornSuitId(p)) && IronManFlight.isFlying(p) && p.isSprinting()
					&& IronManArmor.hasChestplate(p, suit) && !IronManEnergy.brownedOut(p, suit) && !IronManIntegrity.disabled(p, suit);
			if (!keep) {
				sync(p, suit, null);
				IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.3f, 1.6f);
			}
		}
	}

	private static void sync(ServerPlayer p, String suit, Long want) {
		String k = suit + "/" + KEY;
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
}
