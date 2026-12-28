package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentryFall;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.gear.StarkGear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * v0.18.11 (user: "I think the house party protocol needs to be a stark gear that gets equipped"): with the gear on, a button in the Armour menu
 * calls every ready suit of theirs in this dimension, parked or racked. No Micro-Repeaters needed.
 *
 * <p>(User: "Remove the time limit on house part protocol, it keeps going until the armours run out of power, armours get destroyed or player ends
 * it.") They fight round their owner until the button is pressed again, the gear comes off, its owner dies, leaves or changes dimension, or none
 * of them stands any more. One that is empty or destroyed falls and lies there ({@link com.projecthero.mod.ironman.entity.SentryFall}); at the end
 * each suit that still can takes one of those home, and recovery drones fetch the rest.
 *
 * <p>Which parties are on is known only while the server runs: after a stop or a crash there is none, and every suit that was at one goes home.
 */
public final class HouseParty {
	/** Until the next one, from the END of the last. */
	public static final int COOLDOWN = 15 * 60 * 20;
	public static final int MOST = 10;
	/** Of its charge, for each suit. */
	public static final float COST = 0.25f;
	/** A suit takes a fallen one home if it has at least this much charge left. */
	public static final float CARRY_FROM = 0.12f;
	private static final double CARRY_RANGE = 96;
	/** Nobody has been seen fighting for this long: it is over. */
	private static final int NOBODY = 60;

	/** One that is on: {@code id} is the game time it began at. */
	private static final class Party {
		private final ResourceKey<Level> level;
		private final long id;
		/** Ticks nobody has stood for. */
		private int nobody, age;

		private Party(ResourceKey<Level> level, long id) {
			this.level = level;
			this.id = id;
		}
	}

	private static final Map<UUID, Party> PARTIES = new HashMap<>();

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		PARTIES.clear();
	}

	private HouseParty() {
	}

	/** Either side: the button is there. With the Extremis virus he needs no gear for it (user); a party that is on goes on while his link is cut. */
	public static boolean mayHold(Player p) {
		return StarkGear.hasParty(p) || Extremis.has(p);
	}

	/** Either side: he could begin one, the wait aside. */
	public static boolean mayStart(Player p) {
		return StarkGear.hasParty(p) || Extremis.active(p);
	}

	private record Guest(String suitId, IronManSentryEntity out, BlockPos rack, com.projecthero.mod.ironman.storage.StoredSuits.Note stored, float charge) {
	}

	/** Ticks until the next one, 0 = now (or while one is on). */
	public static long wait(ServerPlayer p) {
		return running(p) ? 0 : Math.max(0, SuitOrders.of(p).partyAt() - p.server.overworld().getGameTime());
	}

	/** Everybody who could come, best charged first. */
	private static List<Guest> guests(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		List<Guest> out = new ArrayList<>();
		for (IronManSentryEntity s : SuitErrands.out(p)) {
			float charge = Math.min(s.energy(), s.reactorCharge()) / Math.max(1f, IronManEnergy.capacity(s.suitId()));
			if (SentrySend.kind(s.suitId()) && SuitErrands.free(s) && !s.isOpen() && !s.crated() && s.command() == null && s.powered() && !s.wrecked() && charge >= COST + 0.05f) {
				out.add(new Guest(s.suitId(), s, null, null, charge));
			}
		}
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(level).platformsFor(p.getUUID(), level.dimension())) {
			float charge = e.suitEnergy() / Math.max(1f, IronManEnergy.capacity(e.suitId()));
			if (e.pieceMask() == 15 && e.ownedBy(p.getUUID()) && SentrySend.kind(e.suitId()) && e.suitIntegrity() > 0f && charge >= COST + 0.05f
					&& !StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos())) {
				out.add(new Guest(e.suitId(), null, e.blockPos().immutable(), null, charge));
			}
		}
		out.sort(Comparator.comparingDouble(g -> -g.charge));
		List<Guest> boxed = new ArrayList<>(); // v0.18.11 (user): and out of chests, after all the others
		for (com.projecthero.mod.ironman.storage.StoredSuits.Note n : com.projecthero.mod.ironman.storage.StorageCall.here(p)) {
			if (n.whole() && SentrySend.kind(n.suitId()) && n.integrity() > 0f && n.charge() >= COST + 0.05f) {
				boxed.add(new Guest(n.suitId(), null, null, n, n.charge()));
			}
		}
		boxed.sort(Comparator.comparingDouble(g -> -g.charge));
		out.addAll(boxed);
		return out.size() > MOST ? new ArrayList<>(out.subList(0, MOST)) : out;
	}

	/** The button: on, or off again. */
	public static void press(ServerPlayer p) {
		if (running(p)) {
			end(p.server, p.getUUID(), p, false);
		} else {
			start(p);
		}
	}

	/** Everybody comes. Returns how many. */
	public static int start(ServerPlayer p) {
		if (running(p) || !TonyStark.hasPower(p) || !p.isAlive()) {
			return 0;
		}
		if (!mayStart(p)) {
			if (Extremis.has(p)) {
				p.displayClientMessage(Component.translatable("message.projecthero.extremis.cut").withStyle(ChatFormatting.GOLD), true);
			}
			return 0;
		}
		long wait = wait(p);
		if (wait > 0) {
			say(p, ChatFormatting.RED, "wait", (int) Math.ceil(wait / 1200.0));
			return 0;
		}
		List<Guest> all = guests(p);
		if (all.isEmpty()) {
			say(p, ChatFormatting.RED, "nobody");
			return 0;
		}
		long id = p.level().getGameTime();
		PARTIES.put(p.getUUID(), new Party(p.level().dimension(), id));
		int slot = 0;
		for (Guest g : all) {
			SentryDuty duty = SentryDuty.party(p.position(), id, slot++, g.out);
			if (g.out != null) {
				g.out.giveDuty(duty, COST);
			} else if (g.stored != null) {
				com.projecthero.mod.ironman.storage.StorageCall.start(p, g.stored, com.projecthero.mod.ironman.storage.StorageCall.duty(duty));
			} else {
				SuitErrands.ask(p, g.suitId, g.rack, duty);
			}
		}
		waitFrom(p);
		say(p, ChatFormatting.GOLD, "on", all.size());
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		return all.size();
	}

	/** The wait runs from now (kept up to date while one is on, so that a crash doesn't give another one for nothing). */
	private static void waitFrom(ServerPlayer p) {
		SuitOrders.change(p, o -> o.partyAt(p.server.overworld().getGameTime() + COOLDOWN));
	}

	/** Is the one that began at {@code id} still on, and {@code p} here for it? */
	public static boolean on(ServerPlayer p, long id) {
		return p != null && p.isAlive() && runs(p.getUUID(), id);
	}

	/** Is {@code owner}'s party of {@code id} still on? */
	public static boolean runs(UUID owner, long id) {
		Party party = owner == null ? null : PARTIES.get(owner);
		return party != null && party.id == id;
	}

	public static boolean running(ServerPlayer p) {
		return PARTIES.containsKey(p.getUUID());
	}

	private static List<IronManSentryEntity> theirs(MinecraftServer server, UUID owner, Party party) {
		ServerLevel level = server.getLevel(party.level);
		return level == null ? List.of() : List.copyOf(level.getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				s -> !s.isRemoved() && s.pieceCount() > 0 && owner.equals(s.ownerId())));
	}

	private static boolean stands(IronManSentryEntity s, Party party) {
		return !s.fallen() && s.duty() != null && s.duty().job() == SentryDuty.Job.PARTY && s.duty().partyId() == party.id;
	}

	/** How many of theirs still fight (or are on their way there); -1 = no party. */
	public static int standing(ServerPlayer p) {
		Party party = PARTIES.get(p.getUUID());
		return party == null ? -1 : (int) theirs(p.server, p.getUUID(), party).stream().filter(s -> stands(s, party)).count() + SuitErrands.comingToParty(p.getUUID());
	}

	/** {@code s} went down at it. */
	public static void fell(IronManSentryEntity s, int kind) {
		ServerPlayer p = s.getServer() == null ? null : StarboundCall.owner(s.getServer(), s.ownerId());
		if (p != null && running(p)) {
			say(p, ChatFormatting.RED, kind == SentryFall.DESTROYED ? "destroyed" : "empty", EraThreeCall.name(s.suitId()), standing(p));
		}
	}

	// ------------------------------------------------------------------ and its end

	/** Every server tick. */
	static void tick(MinecraftServer server) {
		for (UUID id : List.copyOf(PARTIES.keySet())) {
			if (StarboundCall.owner(server, id) == null) {
				end(server, id, null, false); // they are gone
			}
		}
	}

	static void tickPlayer(ServerPlayer p) {
		Party party = PARTIES.get(p.getUUID());
		if (party == null) {
			return;
		}
		if (!p.isAlive() || p.level().dimension() != party.level || !mayHold(p) || !TonyStark.hasPower(p)) {
			end(p.server, p.getUUID(), p, false);
			return;
		}
		if (++party.age % 200 == 0) {
			waitFrom(p);
		}
		if (party.age % 10 != 0) {
			return;
		}
		party.nobody = standing(p) > 0 ? 0 : party.nobody + 10;
		if (party.nobody > NOBODY) {
			end(p.server, p.getUUID(), p, true);
		}
	}

	/** Its owner is leaving the game. */
	public static void leaving(ServerPlayer p) {
		if (running(p)) {
			end(p.server, p.getUUID(), p, false);
		}
	}

	private static void end(MinecraftServer server, UUID owner, ServerPlayer p, boolean allDown) {
		Party party = PARTIES.remove(owner);
		if (party == null) {
			return;
		}
		SuitErrands.partyOver(owner);
		com.projecthero.mod.ironman.storage.StorageCall.partyOver(server, owner);
		if (p != null) {
			waitFrom(p);
		}
		ServerLevel level = server.getLevel(party.level);
		if (level == null) {
			return;
		}
		ServerPlayer here = p != null && p.isAlive() && p.level() == level ? p : null;
		List<IronManSentryEntity> up = new ArrayList<>(), down = new ArrayList<>();
		for (IronManSentryEntity s : theirs(server, owner, party)) {
			if (stands(s, party)) {
				up.add(s);
			} else if (s.fall() != null && s.fall().waits()) {
				down.add(s);
			}
		}
		int home = up.size(), fallen = down.size();
		down.removeIf(s -> !s.fall().bringHome(level, here)); // each has its platform now (or its owner)
		up.removeIf(s -> s.reactorCharge() < IronManEnergy.capacity(s.suitId()) * CARRY_FROM || s.integrity() <= 0f);
		while (!up.isEmpty() && !down.isEmpty()) { // the nearest two first
			IronManSentryEntity by = null, load = null;
			double best = CARRY_RANGE * CARRY_RANGE;
			for (IronManSentryEntity a : up) {
				for (IronManSentryEntity b : down) {
					if (a.distanceToSqr(b) < best) {
						best = a.distanceToSqr(b);
						by = a;
						load = b;
					}
				}
			}
			if (by == null) {
				break;
			}
			load.fall().claim(by);
			by.giveDuty(SentryDuty.carry(load, by.duty()), 0f);
			up.remove(by);
			down.remove(load);
		}
		if (p != null) {
			say(p, ChatFormatting.GOLD, allDown ? "all_down" : fallen > 0 ? "over_fallen" : "over", fallen > 0 && !allDown ? fallen : home);
			level.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
		}
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		SuitErrands.note(p, "party_" + key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.party." + key, args).withStyle(colour), true);
	}
}
