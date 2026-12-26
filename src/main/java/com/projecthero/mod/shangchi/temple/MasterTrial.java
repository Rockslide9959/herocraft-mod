package com.projecthero.mod.shangchi.temple;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.network.ShangActionPayload;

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

/**
 * v0.18.11 Shang-Chi: who is in a {@link Trial} right now (the Temple Master's court, the martial artist's lessons), and what they can't do
 * meanwhile. All powers are off but one: Shang-Chi's own kung fu, without the rings ({@link ShangChi#seal}). Nothing here is saved.
 */
public final class MasterTrial {
	/** Also read by the packet filter on the network thread. */
	private static final Map<UUID, Trial> IN = new ConcurrentHashMap<>();
	private static final ResourceLocation FIRST = ProjectHeroMod.id("temple_master");

	private MasterTrial() {
	}

	public static void clearSessionState() {
		IN.clear();
	}

	public static void add(ServerPlayer p, Trial t) {
		IN.put(p.getUUID(), t);
		hold(p);
	}

	/** Every tick while they are in it. */
	public static void hold(ServerPlayer p) {
		PowerSuppression.suppress(p, 5);
		ShangChi.seal(p, true);
	}

	/** Out of it; {@code p} null when they are gone. */
	public static void remove(UUID id, ServerPlayer p) {
		if (IN.remove(id) != null && p != null) {
			PowerSuppression.release(p);
			ShangChi.seal(p, false);
		}
	}

	/** Their keys are the kung fu's, whatever other power they hold ({@code AbilityRouter}). */
	public static boolean kungFu(ServerPlayer p) {
		return in(p) && ShangChi.hasPower(p);
	}

	/** What they are in, or null. */
	public static Trial of(ServerPlayer p) {
		return IN.get(p.getUUID());
	}

	public static boolean in(Player p) {
		return IN.containsKey(p.getUUID());
	}

	/** Client: beside somebody who holds a trial (the game's own "your power is erased" lines stay away, they say it themselves). */
	public static boolean near(Player p) {
		return !p.level().getEntitiesOfClass(KungFuFoe.class, p.getBoundingBox().inflate(40)).isEmpty();
	}

	/** The packet filter ({@code SquadKnockdownPayloadMixin}): this mod's keys do nothing in the fight, suits and gadgets included; only Shang-Chi's get through. */
	public static boolean blocksPayload(ServerPlayer p, ResourceLocation id) {
		return p != null && id != null && ProjectHeroMod.MOD_ID.equals(id.getNamespace()) && in(p) && !id.getPath().startsWith("squad_") && !id.getPath().equals("temple_master_skip")
				&& !(ShangChi.hasPower(p) && (id.getPath().equals("ability_input") || id.equals(ShangActionPayload.TYPE.id())));
	}

	static void initialize() {
		// before any power's own way of cheating death: this death doesn't happen, so nothing should be spent on it
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(FIRST, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(FIRST, (entity, source, amount) -> {
			Trial m = entity instanceof ServerPlayer p ? IN.get(p.getUUID()) : null;
			if (m == null) {
				return true;
			}
			ServerPlayer p = (ServerPlayer) entity;
			if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || m.over()) {
				m.leave(p.getUUID(), p, null);
				remove(p.getUUID(), p);
				return true;
			}
			m.fall(p);
			return false;
		});
		// thrown about, not dropped; and safe while the arena changes
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p && IN.get(p.getUUID()) instanceof Trial t
				&& (source.is(DamageTypeTags.IS_FALL) || t.scene() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Trial m = IN.get(handler.getPlayer().getUUID());
			if (m != null) {
				m.leave(handler.getPlayer().getUUID(), handler.getPlayer(), null);
			}
		});
		// he ticks no more (his chunk is unloaded, or they were taken far away): nobody stays without their powers
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			MasterArena.tick(server);
			if (IN.isEmpty() || server.getTickCount() % 20 != 0) {
				return;
			}
			for (var e : java.util.List.copyOf(IN.entrySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				Trial m = e.getValue();
				if (p == null || m.over() || p.level() != m.trialLevel() || p.distanceToSqr(m.trialPosition()) > 64 * 64) {
					m.leave(e.getKey(), p, null);
					remove(e.getKey(), p);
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
