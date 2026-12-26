package com.projecthero.mod.shangchi.temple;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;

/** v0.18.11 Shang-Chi: who is fighting a {@link TempleMaster} right now, and what they can't do meanwhile. Nothing here is saved. */
public final class MasterTrial {
	/** Also read by the packet filter on the network thread. */
	private static final Map<UUID, TempleMaster> IN = new ConcurrentHashMap<>();
	private static final ResourceLocation FIRST = ProjectHeroMod.id("temple_master");

	private MasterTrial() {
	}

	public static void clearSessionState() {
		IN.clear();
	}

	static void add(ServerPlayer p, TempleMaster m) {
		IN.put(p.getUUID(), m);
	}

	static void remove(UUID id) {
		IN.remove(id);
	}

	/** Client: the local player is in one (their powers are off, and the master in front of them is fighting). */
	public static boolean near(Player p) {
		return !p.level().getEntitiesOfClass(TempleMaster.class, p.getBoundingBox().inflate(40), m -> m.mode() == TempleMaster.FIGHTING).isEmpty();
	}

	public static boolean in(Player p) {
		return IN.containsKey(p.getUUID());
	}

	/** The packet filter ({@code SquadKnockdownPayloadMixin}): this mod's keys do nothing in the fight, suits and gadgets included. */
	public static boolean blocksPayload(ServerPlayer p, ResourceLocation id) {
		return p != null && id != null && ProjectHeroMod.MOD_ID.equals(id.getNamespace()) && in(p) && !id.getPath().startsWith("squad_");
	}

	static void initialize() {
		// before any power's own way of cheating death: this death doesn't happen, so nothing should be spent on it
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(FIRST, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(FIRST, (entity, source, amount) -> {
			TempleMaster m = entity instanceof ServerPlayer p ? IN.get(p.getUUID()) : null;
			if (m == null) {
				return true;
			}
			ServerPlayer p = (ServerPlayer) entity;
			if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || m.isRemoved()) {
				m.leave(p.getUUID(), p, null);
				remove(p.getUUID());
				return true;
			}
			m.fall(p);
			return false;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			TempleMaster m = IN.get(handler.getPlayer().getUUID());
			if (m != null) {
				m.leave(handler.getPlayer().getUUID(), handler.getPlayer(), null);
			}
		});
		// he ticks no more (his chunk is unloaded, or they were taken far away): nobody stays without their powers
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (IN.isEmpty() || server.getTickCount() % 20 != 0) {
				return;
			}
			for (var e : java.util.List.copyOf(IN.entrySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				TempleMaster m = e.getValue();
				if (p == null || m.isRemoved() || p.level() != m.level() || p.distanceToSqr(m) > 64 * 64) {
					m.leave(e.getKey(), p, null);
					remove(e.getKey());
				}
			}
		});
		// no walls to hide behind and no holes to drop him in
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> level.isClientSide() || !in(player));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !in(player)) {
				return InteractionResult.PASS;
			}
			var item = player.getItemInHand(hand).getItem();
			return item instanceof BlockItem && !player.getItemInHand(hand).has(net.minecraft.core.component.DataComponents.FOOD) || item instanceof BucketItem
					? InteractionResult.FAIL : InteractionResult.PASS;
		});
	}
}
