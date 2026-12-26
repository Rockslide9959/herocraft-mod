package com.projecthero.mod.ironman.entity;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * v0.18.11 (user: "suit swap in the air"): with one suit on you call another. It flies up beside you, on the ground or in the air; the moment it
 * opens, the one you wear slips off the other way and flies home. For that second you hang where you are (no gravity; an attribute modifier
 * that is never saved) and nothing hurts you.
 */
public final class SuitSwap {
	private static final ResourceLocation HOLD = ProjectHeroMod.id("suit_swap_hold");
	/** A change that never finished lets go by itself. */
	private static final int LONGEST = 100;

	/** Who hangs between two suits: until when, and were they flying? */
	private record Held(long until, boolean flying) {
	}

	private static final Map<UUID, Held> HELD = new ConcurrentHashMap<>();

	private SuitSwap() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SuitSwap::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HELD.remove(handler.getPlayer().getUUID()));
	}

	/** {@code ServerStateReset}. */
	static void clearSessionState() {
		HELD.clear();
	}

	/** Can what {@code p} wears come off them for another suit: a whole suit that can stand as a sentry, not a Hulkbuster? */
	public static boolean canLeave(ServerPlayer p) {
		String on = IronManArmor.wornSuitId(p);
		return on != null && SentrySend.kind(on) && IronManArmor.wearingFullSuit(p, on) && !IronManSuitUpManager.inTransition(p) && !p.isPassenger();
	}

	/** The old suit is coming off now. */
	static void hold(ServerPlayer p) {
		HELD.put(p.getUUID(), new Held(p.level().getGameTime() + LONGEST, IronManFlight.isFlying(p)));
		AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
		if (g != null) {
			g.addOrUpdateTransientModifier(new AttributeModifier(HOLD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		p.resetFallDistance();
	}

	public static boolean holding(ServerPlayer p) {
		return HELD.containsKey(p.getUUID());
	}

	/** The new one is on ({@code flies}: they go on flying in it), or nothing came of it. */
	static void letGo(ServerPlayer p, boolean flies) {
		Held h = HELD.remove(p.getUUID());
		AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
		if (g != null) {
			g.removeModifier(HOLD);
		}
		if (h == null) {
			return;
		}
		p.resetFallDistance();
		if (flies && h.flying() && IronManArmor.wearingAnyIronMan(p) && !p.onGround()) {
			IronManFlight.setFlying(p, true);
		}
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<UUID> it = HELD.keySet().iterator(); it.hasNext(); ) {
			UUID id = it.next();
			ServerPlayer p = com.projecthero.mod.ironman.suit.StarboundCall.owner(server, id);
			if (p == null) {
				it.remove();
			} else if (!p.isAlive() || p.level().getGameTime() > HELD.get(id).until()) {
				letGo(p, false);
			}
		}
	}

	static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_swap." + key, args).withStyle(colour), true);
	}
}
