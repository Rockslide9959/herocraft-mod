package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.space.mars.trials.Trials;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user: "emergency call", on for every suit from the start): below three hearts with no Iron Man suit on, their best ready suit comes by
 * itself, puts itself between them and whoever is hurting them, and closes round them. A parked one first; with none, one off a Suit Platform.
 */
public final class SuitEmergency {
	public static final float HEALTH = 6f;
	public static final int COOLDOWN_TICKS = 3 * 60 * 20;
	/** From this near the better suit comes, from farther the nearer one. */
	public static final double SOON = 300;
	/** Ticks a platform's land has to turn up. */
	private static final int LOAD_TICKS = 200;

	/** A racked suit whose land is loading, or ({@code pos} null) a parked one that has been told. Ids and numbers only. */
	private record Call(String suitId, BlockPos pos, ResourceKey<Level> level, long since) {
	}

	private static final Map<UUID, Call> CALLS = new HashMap<>();

	private SuitEmergency() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SuitEmergency::tick);
	}

	/** {@code ServerStateReset}. */
	static void clearSessionState() {
		CALLS.clear();
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (CALLS.containsKey(p.getUUID()) || (server.getTickCount() + p.getId()) % 5 == 0) {
				tickPlayer(p);
			}
		}
	}

	/** Is the suit that is coming to {@code p} an emergency's? */
	public static boolean pending(ServerPlayer p) {
		return CALLS.containsKey(p.getUUID());
	}

	/** Public for the gametests (their mock players are not on the server's list). */
	public static void tickPlayer(ServerPlayer p) {
		Call c = CALLS.get(p.getUUID());
		if (c != null) {
			if (c.level() != p.level().dimension() || !p.isAlive() || IronManArmor.wearingAnyIronMan(p)) {
				CALLS.remove(p.getUUID());
			} else if (c.pos() != null) {
				lift(p, c);
			} else if (p.level().getGameTime() - c.since() > 40 && !EraThreeCall.coming(p)) {
				CALLS.remove(p.getUUID());
			}
			return;
		}
		if (p.getHealth() >= HEALTH || !allowed(p) || p.level().getGameTime() < SuitOrders.of(p).emergencyAt()) {
			return;
		}
		String suit = EraThreeCall.emergency(p);
		if (suit != null) {
			CALLS.put(p.getUUID(), new Call(suit, null, p.level().dimension(), p.level().getGameTime()));
			began(p, suit);
			EraThreeCall.callSuit(p, suit);
			if (!EraThreeCall.coming(p)) {
				CALLS.remove(p.getUUID()); // (it said why not)
			}
			return;
		}
		StarkPlatformRegistry.Entry rack = rack(p);
		if (rack != null) {
			LegionCalls.ticket(p.serverLevel(), rack.blockPos());
			Call call = new Call(rack.suitId(), rack.blockPos().immutable(), p.level().dimension(), p.level().getGameTime());
			CALLS.put(p.getUUID(), call);
			began(p, rack.suitId());
			lift(p, call);
			return;
		}
		for (com.projecthero.mod.ironman.storage.StoredSuits.Note n : com.projecthero.mod.ironman.storage.StorageCall.here(p)) { // v0.18.11 (user): none stands or hangs anywhere: one out of a chest
			if (n.whole() && SentrySend.kind(n.suitId()) && SuitOrders.of(p).emergency(n.suitId()) && n.integrity() > 0f
					&& n.charge() >= OUT_OF_BOX.cost(p, n.at().pos()) && com.projecthero.mod.ironman.storage.StorageCall.start(p, n, OUT_OF_BOX)) {
				began(p, n.suitId());
				return;
			}
		}
	}

	private static final com.projecthero.mod.ironman.storage.StorageCall.Job OUT_OF_BOX = new com.projecthero.mod.ironman.storage.StorageCall.Job() {
		@Override
		public boolean wanted(ServerPlayer p, ServerLevel box) {
			return p.level() == box && com.projecthero.mod.ironman.TonyStark.hasPower(p) && !com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(p);
		}

		@Override
		public boolean go(ServerPlayer p, IronManSentryEntity s) {
			if (!com.projecthero.mod.ironman.suit.MicroRepeaterCall.plates(p, s)) {
				s.callTo(p, cost(p, s.blockPosition()));
				s.forEmergency(p);
			}
			return true;
		}

		@Override
		public float cost(ServerPlayer p, BlockPos from) {
			return EraThree.callCost(Math.sqrt(from.distSqr(p.blockPosition())));
		}

		@Override
		public boolean toOwner() {
			return true;
		}
	};

	private static void began(ServerPlayer p, String suitId) {
		SuitOrders.change(p, o -> o.emergencyAt(p.level().getGameTime() + COOLDOWN_TICKS));
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.emergency.coming", EraThreeCall.name(suitId)).withStyle(ChatFormatting.GOLD), true);
		p.playNotifySound(IronManSounds.SCAN_CHIRP, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 0.8f);
	}

	/** May a suit come to {@code p} by itself right now? */
	public static boolean allowed(ServerPlayer p) {
		return p.isAlive() && !com.projecthero.mod.squad.SquadKnockdown.isKnocked(p) && TonyStark.hasPower(p) && !p.getAbilities().invulnerable && !p.isSpectator() && !p.isPassenger() && !IronManArmor.wearingAnyIronMan(p)
				&& SentryLend.sentTo(p) == null && TransformArmourLock.activeSource(p) == null && !com.projecthero.mod.dampener.PowersOff.grounded(p)
				&& Trials.teamOf(p) == null && !EraThreeCall.coming(p);
	}

	/** The better of two, both of them {@code far} away: near enough to be there soon, the later mark; else the nearer one. */
	public static double worth(String suitId, double far) {
		IronManSuit s = IronManSuits.byId(suitId);
		return far <= SOON ? 1000 + (s == null ? 0 : s.progressionIndex()) * 10 - far / SOON : -far;
	}

	private static StarkPlatformRegistry.Entry rack(ServerPlayer p) {
		StarkPlatformRegistry.Entry best = null;
		double worth = 0;
		for (StarkPlatformRegistry.Entry e : LegionCalls.whole(p)) {
			double far = Math.sqrt(e.blockPos().distSqr(p.blockPosition()));
			if (SentrySend.kind(e.suitId()) && SuitOrders.of(p).emergency(e.suitId()) && (best == null || worth(e.suitId(), far) > worth)) {
				best = e;
				worth = worth(e.suitId(), far);
			}
		}
		return best;
	}

	private static void lift(ServerPlayer p, Call c) {
		ServerLevel level = p.serverLevel();
		long waited = level.getGameTime() - c.since();
		if (level.isPositionEntityTicking(c.pos())) {
			IronManSentryEntity s = LegionCalls.offRack(p, level, c.pos(), c.suitId(), EraThree.callCost(Math.sqrt(c.pos().distSqr(p.blockPosition()))));
			CALLS.remove(p.getUUID());
			if (s != null && !com.projecthero.mod.ironman.suit.MicroRepeaterCall.plates(p, s)) {
				s.callTo(p, 0f);
				s.forEmergency(p);
			}
		} else if (waited > LOAD_TICKS) {
			CALLS.remove(p.getUUID());
		} else if (waited % 40 == 39) {
			LegionCalls.ticket(level, c.pos());
		}
	}
}
