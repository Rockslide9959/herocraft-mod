package com.projecthero.mod.ultron.contagion.tracker;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;
import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.contagion.item.ContagionItems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * v0.18.4 Nexus Tracker: the item, its packet and the server sync.
 *
 * <p>Source of truth: {@link ContagionState#nexus} -- every Nexus record, kept in the world save, <b>including Nexus in
 * unloaded chunks</b> (a record is added when a Nexus spawns, and dropped when it falls or {@code /projecthero contagion
 * stop} clears them). Nothing here ever loads a chunk. Every 10 ticks the list is hashed; holders get a {@link Positions}
 * packet when they start holding the tracker and whenever the list changes. Only holders are sent anything.
 */
public final class NexusTracker {
	public static Item NEXUS_TRACKER;

	/** Every standing Nexus (ground positions), in the server's list order (spawn order). */
	public record Positions(long[] positions) implements CustomPacketPayload {
		public static final Type<Positions> TYPE = new Type<>(ProjectHeroMod.id("nexus_tracker_positions"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Positions> CODEC = StreamCodec.of((buf, p) -> {
			int count = Math.min(p.positions.length, 4096); // no more than is read back
			buf.writeVarInt(count);
			for (long l : java.util.Arrays.copyOf(p.positions, count)) {
				buf.writeLong(l);
			}
		}, buf -> {
			int n = Math.min(buf.readVarInt(), 4096);
			long[] out = new long[n];
			for (int i = 0; i < n; i++) {
				out[i] = buf.readLong();
			}
			return new Positions(out);
		});

		public List<BlockPos> list() {
			List<BlockPos> out = new ArrayList<>(positions.length);
			for (long l : positions) {
				out.add(BlockPos.of(l));
			}
			return out;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static final int SYNC_INTERVAL = 10;
	/** Players who were holding a tracker at the last sweep (UUIDs only). Cleared in ServerStateReset. */
	private static final Set<UUID> HOLDERS = new HashSet<>();
	private static long lastHash = Long.MIN_VALUE;

	private NexusTracker() {
	}

	public static void initialize() {
		NEXUS_TRACKER = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("nexus_tracker")),
				new NexusTrackerItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(entries -> entries.addAfter(ContagionItems.PURGE_CHARGE,
				NEXUS_TRACKER));
		PayloadTypeRegistry.playS2C().register(Positions.TYPE, Positions.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(NexusTracker::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HOLDERS.remove(handler.getPlayer().getUUID()));
	}

	public static boolean holds(Player p) {
		return NEXUS_TRACKER != null && (p.getMainHandItem().is(NEXUS_TRACKER) || p.getOffhandItem().is(NEXUS_TRACKER));
	}

	/** Every recorded Nexus position (loaded or not), in list order. */
	public static long[] positions(ContagionState st) {
		long[] out = new long[st.nexus.size()];
		int i = 0;
		for (ContagionState.NexusRecord r : st.nexus.values()) {
			out[i++] = r.pos.asLong();
		}
		return out;
	}

	static long hash(long[] ps) {
		long h = 1125899906842597L + ps.length;
		for (long l : ps) {
			h = 31 * h + l;
		}
		return h;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % SYNC_INTERVAL != 0) {
			return;
		}
		List<ServerPlayer> holding = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (holds(p)) {
				holding.add(p);
			}
		}
		if (holding.isEmpty()) {
			HOLDERS.clear();
			return;
		}
		long[] ps = positions(ContagionState.get(server));
		long h = hash(ps);
		boolean changed = h != lastHash;
		lastHash = h;
		Positions payload = new Positions(ps);
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : holding) {
			now.add(p.getUUID());
			if ((changed || !HOLDERS.contains(p.getUUID())) && ServerPlayNetworking.canSend(p, Positions.TYPE)) {
				ServerPlayNetworking.send(p, payload);
			}
		}
		HOLDERS.clear();
		HOLDERS.addAll(now);
	}

	/** World switch / server stop. */
	public static void clear() {
		HOLDERS.clear();
		lastHash = Long.MIN_VALUE;
	}
}
