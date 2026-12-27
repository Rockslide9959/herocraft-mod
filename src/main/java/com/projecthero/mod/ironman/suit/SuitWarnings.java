package com.projecthero.mod.ironman.suit;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 (user): one short line when a parked suit is attacked or nearly empty; at most one a minute from each suit, and off if they like. */
public final class SuitWarnings {
	private static final int EVERY = 60 * 20;
	public static final float LOW = 0.15f;
	private static final Map<UUID, Long> LAST = new HashMap<>();

	private SuitWarnings() {
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LAST.clear();
	}

	/** {@code what}: attacked or low. True when it was said. */
	public static boolean warn(IronManSentryEntity s, String what) {
		ServerPlayer p = s.getServer() == null || s.ownerId() == null ? null : StarboundCall.owner(s.getServer(), s.ownerId());
		if (p == null || SuitOrders.of(p).quiet()) {
			return false;
		}
		long now = s.getServer().overworld().getGameTime();
		Long last = LAST.get(s.getUUID());
		if (last != null && now - last < EVERY && now >= last) {
			return false;
		}
		LAST.put(s.getUUID(), now);
		boolean here = p.level() == s.level();
		Component name = EraThreeCall.name(s.suitId());
		p.displayClientMessage((here ? Component.translatable("message.projecthero.ironman.suit_warning." + what, name, (int) p.distanceTo(s))
				: Component.translatable("message.projecthero.ironman.suit_warning." + what + "_away", name)).withStyle(ChatFormatting.GOLD), true);
		return true;
	}
}
