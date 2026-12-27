package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSuitReturnQueue;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.gear.StarkGear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * v0.18.11 (user: "I think the house party protocol needs to be a stark gear that gets equipped"): with the gear on, a button in the Armour menu
 * calls every ready suit of theirs in this dimension, parked or racked. They fight round their owner for a minute and go home again; so they do
 * when the gear comes off, or its owner dies or leaves. No Micro-Repeaters needed.
 */
public final class HouseParty {
	public static final int LASTS = 60 * 20, COOLDOWN = 15 * 60 * 20, MOST = 10;
	/** Of its charge, for each suit. */
	public static final float COST = 0.25f;

	private HouseParty() {
	}

	private record Guest(String suitId, IronManSentryEntity out, BlockPos rack, float charge) {
	}

	/** Ticks until the next one, 0 = now. */
	public static long wait(ServerPlayer p) {
		return Math.max(0, SuitOrders.of(p).partyAt() - p.server.overworld().getGameTime());
	}

	/** Everybody who could come, best charged first. */
	private static List<Guest> guests(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		List<Guest> out = new ArrayList<>();
		for (IronManSentryEntity s : SuitErrands.out(p)) {
			float charge = Math.min(s.energy(), s.reactorCharge()) / Math.max(1f, IronManEnergy.capacity(s.suitId()));
			if (SentrySend.kind(s.suitId()) && SuitErrands.free(s) && !s.isOpen() && !s.crated() && s.command() == null && s.powered() && !s.wrecked() && charge >= COST + 0.05f) {
				out.add(new Guest(s.suitId(), s, null, charge));
			}
		}
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(level).platformsFor(p.getUUID(), level.dimension())) {
			float charge = e.suitEnergy() / Math.max(1f, IronManEnergy.capacity(e.suitId()));
			if (e.pieceMask() == 15 && e.ownedBy(p.getUUID()) && SentrySend.kind(e.suitId()) && e.suitIntegrity() > 0f && charge >= COST + 0.05f
					&& !StarkSuitReturnQueue.get(level).hasPendingFor(level, e.blockPos())) {
				out.add(new Guest(e.suitId(), null, e.blockPos().immutable(), charge));
			}
		}
		out.sort(Comparator.comparingDouble(g -> -g.charge));
		return out.size() > MOST ? new ArrayList<>(out.subList(0, MOST)) : out;
	}

	/** The button. Returns how many are coming. */
	public static int start(ServerPlayer p) {
		if (!TonyStark.hasPower(p) || !StarkGear.hasParty(p) || !p.isAlive()) {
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
		long until = p.level().getGameTime() + LASTS;
		int slot = 0;
		for (Guest g : all) {
			SentryDuty duty = SentryDuty.party(p.position(), until, slot++, g.out);
			if (g.out != null) {
				g.out.giveDuty(duty, COST);
			} else {
				SuitErrands.ask(p, g.suitId, g.rack, duty);
			}
		}
		SuitOrders.change(p, o -> o.partyAt(p.server.overworld().getGameTime() + COOLDOWN));
		say(p, ChatFormatting.GOLD, "on", all.size());
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		return all.size();
	}

	/** Is it still on for {@code p}? */
	public static boolean on(ServerPlayer p, long until) {
		return p != null && p.isAlive() && StarkGear.hasParty(p) && p.level().getGameTime() < until;
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		SuitErrands.note(p, "party_" + key);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.party." + key, args).withStyle(colour), true);
	}
}
