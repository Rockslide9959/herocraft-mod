package com.projecthero.mod.waypoint;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user): the comma menu's waypoints, server side. They are saved with the player, kept through death and sent to nobody but
 * their owner. One follows the player's spawn point, one is left where the player died until they have been back, delete it, or have
 * played for another {@link #DEATH_TICKS}. For the markers the game itself shows see {@link SoftMarks}.
 */
public final class WaypointMod {
	public static final AttachmentType<Waypoints> WAYPOINTS = AttachmentRegistry.create(ProjectHeroMod.id("waypoints"),
			b -> b.persistent(Waypoints.CODEC).copyOnDeath().syncWith(Waypoints.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** 20 minutes of play. */
	public static final int DEATH_TICKS = 20 * 60 * 20;
	/** This close to a death waypoint it has done its work. */
	public static final double DEATH_REACHED = 5;

	/** Where everybody last stood on firm ground, for those who die where nobody can get to. */
	private static final Map<UUID, GlobalPos> FIRM = new HashMap<>();

	/** Client to server, from the Waypoints page. {@link #CHANGE} takes name, place and colour; the spawn and death waypoints keep their place. */
	public record Edit(int what, int id, String name, BlockPos pos, int colour) implements CustomPacketPayload {
		public static final int DROP = 0, ADD = 1, CHANGE = 2, HIDE = 3, DELETE = 4;
		public static final Type<Edit> TYPE = new Type<>(ProjectHeroMod.id("waypoint_edit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Edit> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Edit::what,
				ByteBufCodecs.VAR_INT, Edit::id,
				ByteBufCodecs.stringUtf8(64), Edit::name,
				BlockPos.STREAM_CODEC, Edit::pos,
				ByteBufCodecs.VAR_INT, Edit::colour,
				Edit::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private WaypointMod() {
	}

	public static void initialize() {
		SoftMarks.initialize();
		com.projecthero.mod.city.CityMapFeed.initialize();
		PayloadTypeRegistry.playC2S().register(Edit.TYPE, Edit.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Edit.TYPE, (e, ctx) -> edit(ctx.player(), e));
		ServerTickEvents.END_SERVER_TICK.register(WaypointMod::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer p) {
				died(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> FIRM.remove(h.player.getUUID()));
	}

	public static void clearSessionState() {
		FIRM.clear();
		SoftMarks.clearSessionState();
		com.projecthero.mod.city.CityMapFeed.clearSessionState();
	}

	public static Waypoints of(Player p) {
		return p.getAttachedOrElse(WAYPOINTS, Waypoints.EMPTY);
	}

	private static void set(ServerPlayer p, Waypoints w) {
		p.setAttached(WAYPOINTS, w);
	}

	// ---------------------------------------------------------------- the page

	/** What a player asked for on the Waypoints page. False if it can't be done. */
	public static boolean edit(ServerPlayer p, Edit e) {
		Waypoints all = of(p);
		String name = Waypoint.clean(e.name());
		String here = p.level().dimension().location().toString();
		if (e.what() == Edit.DROP || e.what() == Edit.ADD) {
			if (all.own() >= Waypoints.MOST) {
				p.displayClientMessage(Component.translatable("waypoint.projecthero.full", Waypoints.MOST).withStyle(ChatFormatting.RED), true);
				return false;
			}
			BlockPos at = e.what() == Edit.DROP ? p.blockPosition() : inWorld(p.level(), e.pos());
			set(p, all.with(new Waypoint(all.nextId(), Waypoint.Kind.OWN, name.isEmpty() ? freeName(all) : name, here, at, Math.floorMod(e.colour(), Waypoint.COLOURS.length), false, 0)));
			return true;
		}
		Waypoint w = all.byId(e.id());
		if (w == null) {
			return false;
		}
		switch (e.what()) {
			case Edit.CHANGE -> {
				Waypoint n = w.coloured(e.colour()).named(name.isEmpty() && w.kind() == Waypoint.Kind.OWN ? w.name() : name);
				set(p, all.replace(w.kind() == Waypoint.Kind.OWN ? n.moved(w.dimension(), inWorld(p.level(), e.pos())) : n));
			}
			case Edit.HIDE -> set(p, all.replace(w.hidden(!w.hidden())));
			case Edit.DELETE -> {
				if (w.kind() == Waypoint.Kind.SPAWN) {
					return false; // it would be back in a second: it can be hidden
				}
				set(p, all.without(w.id()));
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private static BlockPos inWorld(Level level, BlockPos p) {
		return new BlockPos(Mth.clamp(p.getX(), -29_999_984, 29_999_984), Mth.clamp(p.getY(), -2032, 2031), Mth.clamp(p.getZ(), -29_999_984, 29_999_984));
	}

	private static String freeName(Waypoints all) {
		for (int i = 1;; i++) {
			String n = "Waypoint " + i;
			if (all.list().stream().noneMatch(w -> w.name().equals(n))) {
				return n;
			}
		}
	}

	// ---------------------------------------------------------------- by themselves

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 5 == 0) {
			SoftMarks.send(server);
		}
		if (now % 10 != 3) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive()) {
				continue;
			}
			if (p.onGround() && !p.isInLava() && p.getY() > p.level().getMinBuildHeight()) {
				FIRM.put(p.getUUID(), GlobalPos.of(p.level().dimension(), p.blockPosition()));
			}
			if (now % 20 == 3) {
				spawn(p);
				back(p);
			}
		}
	}

	/** Keeps the spawn waypoint at the player's spawn point: their bed or anchor, or the world's. */
	public static void spawn(ServerPlayer p) {
		BlockPos at = p.getRespawnPosition();
		String dim = p.getRespawnDimension().location().toString();
		if (at == null) {
			at = p.server.overworld().getSharedSpawnPos();
			dim = Level.OVERWORLD.location().toString();
		}
		Waypoints all = of(p);
		Waypoint w = all.first(Waypoint.Kind.SPAWN);
		if (w == null) {
			set(p, all.with(new Waypoint(all.nextId(), Waypoint.Kind.SPAWN, "", dim, at.immutable(), Waypoint.SPAWN_COLOUR, false, 0)));
		} else if (!w.pos().equals(at) || !w.dimension().equals(dim)) {
			set(p, all.replace(w.moved(dim, at)));
		}
	}

	private static long played(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
	}

	/** One death waypoint at a time: the newest. */
	public static void died(ServerPlayer p) {
		if (p.isSpectator()) {
			return;
		}
		Waypoints all = of(p);
		Waypoint old = all.first(Waypoint.Kind.DEATH);
		if (old != null) {
			all = all.without(old.id());
		}
		set(p, all.with(new Waypoint(all.nextId(), Waypoint.Kind.DEATH, "", p.level().dimension().location().toString(), grave(p), Waypoint.DEATH_COLOUR, false, played(p) + DEATH_TICKS)));
	}

	/** Where they died; or, in the void or in lava, where they last stood on firm ground. */
	private static BlockPos grave(ServerPlayer p) {
		Level level = p.level();
		BlockPos at = p.blockPosition();
		boolean lost = at.getY() < level.getMinBuildHeight();
		if (!lost && !p.isInLava()) {
			return at;
		}
		GlobalPos firm = FIRM.get(p.getUUID());
		if (firm != null && firm.dimension() == level.dimension()) {
			return firm.pos();
		}
		return lost ? new BlockPos(at.getX(), Math.max(level.getMinBuildHeight() + 1, level.getSeaLevel()), at.getZ()) : at;
	}

	/** Been back, or long enough ago. */
	private static void back(ServerPlayer p) {
		Waypoints all = of(p);
		Waypoint w = all.first(Waypoint.Kind.DEATH);
		if (w == null) {
			return;
		}
		boolean here = w.dimension().equals(p.level().dimension().location().toString()) && w.pos().getCenter().distanceTo(p.position().add(0, 0.5, 0)) <= DEATH_REACHED;
		if (here || played(p) >= w.until()) {
			set(p, all.without(w.id()));
		}
	}

	/** Tests: what the clock does every second, now. */
	public static void secondForTest(ServerPlayer p) {
		spawn(p);
		back(p);
	}
}
