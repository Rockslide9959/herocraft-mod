package com.projecthero.mod.waypoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RespawnAnchorBlock;

/**
 * v0.18.11 (user): the waypoint at the spawn point the player set. It is never made by itself and never at the world spawn: after waking
 * up in a bed that is now the spawn point (or setting a respawn anchor) the player is asked, once per bed. It goes when that spawn point
 * is lost. The client may only answer the question it was asked.
 */
public final class SpawnWaypoint {
	/** What is remembered of the questions. {@code cleaned}: the waypoint older versions made by themselves has been dealt with. */
	public record Asked(boolean cleaned, List<GlobalPos> no) {
		static final Asked NEW = new Asked(false, List.of());
		static final Codec<Asked> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("cleaned", false).forGetter(Asked::cleaned),
				GlobalPos.CODEC.listOf().optionalFieldOf("no", List.of()).forGetter(Asked::no)).apply(i, Asked::new));

		Asked refuse(GlobalPos bed) {
			List<GlobalPos> out = new ArrayList<>(no);
			out.remove(bed);
			out.add(bed);
			return new Asked(cleaned, List.copyOf(out.subList(Math.max(0, out.size() - REMEMBERED), out.size())));
		}

		Asked allow(GlobalPos bed) {
			return new Asked(cleaned, no.stream().filter(b -> !b.equals(bed)).toList());
		}
	}

	private static final int REMEMBERED = 32;
	/** Half a second after getting up: the view is back and the night has ended. */
	private static final int AFTER = 10;

	public static final AttachmentType<Asked> ASKED = AttachmentRegistry.create(ProjectHeroMod.id("spawn_waypoint_asked"), b -> b.persistent(Asked.CODEC).copyOnDeath());
	/** For the Waypoints page: there is a set spawn point without a waypoint at it. */
	public static final AttachmentType<Boolean> OFFER = AttachmentRegistry.create(ProjectHeroMod.id("spawn_waypoint_offer"),
			b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	private record Due(GlobalPos at, int tick) {
	}

	private static final Map<UUID, Due> SOON = new HashMap<>();
	/** The question each player has open. */
	private static final Map<UUID, GlobalPos> OPEN = new HashMap<>();

	/** Server to client: ask them. {@code move}: they have a spawn waypoint somewhere else. */
	public record Ask(boolean move) implements CustomPacketPayload {
		public static final Type<Ask> TYPE = new Type<>(ProjectHeroMod.id("spawn_waypoint_ask"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Ask::move, Ask::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server. */
	public record Answer(boolean yes) implements CustomPacketPayload {
		public static final Type<Answer> TYPE = new Type<>(ProjectHeroMod.id("spawn_waypoint_answer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Answer::yes, Answer::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private SpawnWaypoint() {
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Ask.TYPE, Ask.CODEC);
		PayloadTypeRegistry.playC2S().register(Answer.TYPE, Answer.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Answer.TYPE, (a, ctx) -> answer(ctx.player(), a.yes()));
		EntitySleepEvents.STOP_SLEEPING.register((e, bed) -> {
			if (e instanceof ServerPlayer p) {
				soon(p, bed);
			}
		});
		UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
			if (p instanceof ServerPlayer sp && level.getBlockState(hit.getBlockPos()).getBlock() instanceof RespawnAnchorBlock) {
				soon(sp, hit.getBlockPos());
			}
			return InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> joined(h.player));
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			SOON.remove(h.player.getUUID());
			OPEN.remove(h.player.getUUID());
		});
	}

	static void clearSessionState() {
		SOON.clear();
		OPEN.clear();
	}

	private static Asked asked(ServerPlayer p) {
		return p.getAttachedOrElse(ASKED, Asked.NEW);
	}

	private static GlobalPos at(Waypoint w) {
		var id = net.minecraft.resources.ResourceLocation.tryParse(w.dimension());
		return id == null ? null : GlobalPos.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id), w.pos());
	}

	/** In Doom's Battleworld the real spawn point is put away until they are home again: nothing changes till then. */
	private static boolean away(ServerPlayer p) {
		return p.hasAttached(ClosedWorld.HOME);
	}

	/** The spawn point this player set, or null: none, or its bed or anchor is gone. Never the world spawn. */
	public static GlobalPos set(ServerPlayer p) {
		BlockPos at = p.getRespawnPosition();
		if (at == null) {
			return null;
		}
		GlobalPos g = GlobalPos.of(p.getRespawnDimension(), at.immutable());
		return p.isRespawnForced() ? p.server.getLevel(g.dimension()) == null ? null : g : gone(p.server, g) ? null : g;
	}

	/** Is there no bed or anchor there (any more)? A place that isn't loaded gets the benefit of the doubt. */
	private static boolean gone(MinecraftServer server, GlobalPos g) {
		ServerLevel level = server.getLevel(g.dimension());
		if (level == null) {
			return true;
		}
		if (!level.isLoaded(g.pos())) {
			return false;
		}
		Block b = level.getBlockState(g.pos()).getBlock();
		return !(b instanceof BedBlock) && !(b instanceof RespawnAnchorBlock);
	}

	// ---------------------------------------------------------------- the question

	private static void soon(ServerPlayer p, BlockPos at) {
		SOON.put(p.getUUID(), new Due(GlobalPos.of(p.level().dimension(), at.immutable()), p.server.getTickCount() + AFTER));
	}

	static void tick(MinecraftServer server) {
		if (SOON.isEmpty()) {
			return;
		}
		int now = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Due d = SOON.get(p.getUUID());
			if (d != null && now >= d.tick) {
				SOON.remove(p.getUUID());
				ask(p, d.at);
			}
		}
	}

	/** They got up from this bed, or used this anchor. True if there is something to ask. */
	static boolean ask(ServerPlayer p, GlobalPos at) {
		if (!p.isAlive() || p.isSleeping() || away(p) || !at.equals(set(p)) || asked(p).no.contains(at)) {
			return false;
		}
		if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 100) {
			return false; // not in the middle of a fight; the next morning will do
		}
		Waypoint w = WaypointMod.of(p).first(Waypoint.Kind.SPAWN);
		if (w != null && at.equals(at(w))) {
			return false;
		}
		OPEN.put(p.getUUID(), at);
		if (ServerPlayNetworking.canSend(p, Ask.TYPE)) {
			ServerPlayNetworking.send(p, new Ask(w != null));
		}
		return true;
	}

	/** Their answer. Nothing happens if they weren't asked, or if their spawn point isn't there any more. */
	static boolean answer(ServerPlayer p, boolean yes) {
		GlobalPos at = OPEN.remove(p.getUUID());
		if (at == null) {
			return false;
		}
		if (!yes) {
			refuse(p, at);
			return true;
		}
		return !away(p) && at.equals(set(p)) && put(p, at);
	}

	private static void refuse(ServerPlayer p, GlobalPos at) {
		p.setAttached(ASKED, asked(p).refuse(at));
	}

	private static boolean put(ServerPlayer p, GlobalPos at) {
		Waypoints all = WaypointMod.of(p);
		Waypoint w = all.first(Waypoint.Kind.SPAWN);
		String dim = at.dimension().location().toString();
		WaypointMod.set(p, w != null ? all.replace(w.moved(dim, at.pos()))
				: all.with(new Waypoint(all.nextId(), Waypoint.Kind.SPAWN, "", dim, at.pos(), Waypoint.SPAWN_COLOUR, false, 0)));
		p.setAttached(ASKED, asked(p).allow(at));
		offer(p, false);
		return true;
	}

	/** The Waypoints page's own button: add it (or bring it) without being asked. */
	static boolean add(ServerPlayer p) {
		GlobalPos at = away(p) ? null : set(p);
		return at != null && put(p, at);
	}

	/** They deleted it: that bed doesn't ask again. */
	static void deleted(ServerPlayer p, Waypoint w) {
		GlobalPos at = at(w);
		if (at != null) {
			refuse(p, at);
		}
	}

	// ---------------------------------------------------------------- every second

	static void second(ServerPlayer p) {
		if (away(p)) {
			offer(p, false);
			return;
		}
		GlobalPos at = set(p);
		Waypoints all = WaypointMod.of(p);
		Waypoint w = all.first(Waypoint.Kind.SPAWN);
		GlobalPos has = w == null ? null : at(w);
		if (w != null && (at == null || !at.equals(has) && (has == null || gone(p.server, has)))) {
			WaypointMod.set(p, all.without(w.id())); // the spawn point is lost, or the old bed it was left at
			has = null;
		}
		offer(p, at != null && !at.equals(has));
	}

	private static void offer(ServerPlayer p, boolean on) {
		if (p.getAttachedOrElse(OFFER, false) != on) {
			p.setAttached(OFFER, on);
		}
	}

	/** Once per player: the one that used to come by itself goes. One they gave a name stays, as one of their own if it isn't at a set spawn point. */
	static void joined(ServerPlayer p) {
		if (asked(p).cleaned) {
			return;
		}
		Waypoints all = WaypointMod.of(p);
		Waypoint w = all.first(Waypoint.Kind.SPAWN);
		if (w != null && w.name().isEmpty()) {
			WaypointMod.set(p, all.without(w.id()));
		} else if (w != null && !away(p) && !java.util.Objects.equals(at(w), set(p))) {
			WaypointMod.set(p, all.replace(new Waypoint(w.id(), Waypoint.Kind.OWN, w.name(), w.dimension(), w.pos(), w.colour(), w.hidden(), 0)));
		}
		p.setAttached(ASKED, new Asked(true, asked(p).no));
	}
}
