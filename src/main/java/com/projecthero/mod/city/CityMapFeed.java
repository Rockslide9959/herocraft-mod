package com.projecthero.mod.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.attack.CityAttack;
import com.projecthero.mod.city.attack.CityAttacks;
import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityMap;
import com.projecthero.mod.city.big.CityOffice;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.city.big.Lot;
import com.projecthero.mod.city.big.Road;
import com.projecthero.mod.city.big.StreetNames;
import com.projecthero.mod.city.lair.Lairs;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.Crimes;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.waypoint.SoftMark;
import com.projecthero.mod.waypoint.SoftMarks;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): the City Map page of the comma menu, server side. Tells every player whether they are in a City, and whoever has
 * the page open what is where: the City's names once, and friends, crimes, attacks and known hidden bases every second.
 */
public final class CityMapFeed {
	/** What a fixed name on the map is. */
	public static final int DISTRICT = 0, STREET = 1, STREET_DOWN = 2, BUILDING = 3, STATION = 4;

	/** A name on the map. {@code kind}: one of the above, or for what is going on the number of its {@link SoftMark.Icon}. */
	public record Spot(int kind, int rgb, int x, int z, Component label) {
		static void write(RegistryFriendlyByteBuf b, Spot s) {
			b.writeVarInt(s.kind);
			b.writeInt(s.rgb);
			b.writeInt(s.x);
			b.writeInt(s.z);
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, s.label);
		}

		static Spot read(RegistryFriendlyByteBuf b) {
			return new Spot(b.readVarInt(), b.readInt(), b.readInt(), b.readInt(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b));
		}
	}

	private static void write(RegistryFriendlyByteBuf b, List<Spot> l) {
		b.writeVarInt(l.size());
		l.forEach(s -> Spot.write(b, s));
	}

	private static List<Spot> read(RegistryFriendlyByteBuf b) {
		List<Spot> out = new ArrayList<>();
		for (int n = b.readVarInt(); n > 0; n--) {
			out.add(Spot.read(b));
		}
		return out;
	}

	/** Server to client: the City they are in now, or 0. {@code drawn}: there is a map of it (older Cities have none). */
	public record Here(long city, boolean drawn) implements CustomPacketPayload {
		public static final Type<Here> TYPE = new Type<>(ProjectHeroMod.id("city_here"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Here> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Here::city, ByteBufCodecs.BOOL, Here::drawn, Here::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server to client, once each time the page is opened: the City and its names. */
	public record Names(long city, String name, int x0, int z0, int size, List<Spot> spots) implements CustomPacketPayload {
		public static final Type<Names> TYPE = new Type<>(ProjectHeroMod.id("city_map_names"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Names> CODEC = StreamCodec.of((b, n) -> {
			b.writeLong(n.city);
			b.writeUtf(n.name);
			b.writeInt(n.x0);
			b.writeInt(n.z0);
			b.writeVarInt(n.size);
			CityMapFeed.write(b, n.spots);
		}, b -> new Names(b.readLong(), b.readUtf(), b.readInt(), b.readInt(), b.readVarInt(), CityMapFeed.read(b)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server to client, every second the page is open. */
	public record Now(long city, List<Spot> spots) implements CustomPacketPayload {
		public static final Type<Now> TYPE = new Type<>(ProjectHeroMod.id("city_map_now"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Now> CODEC = StreamCodec.of((b, n) -> {
			b.writeLong(n.city);
			CityMapFeed.write(b, n.spots);
		}, b -> new Now(b.readLong(), CityMapFeed.read(b)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: the page was opened or closed. */
	public record Look(boolean on) implements CustomPacketPayload {
		public static final Type<Look> TYPE = new Type<>(ProjectHeroMod.id("city_map_look"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Look::on, Look::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: show me the way to this spot of the map, or no longer. */
	public record Pick(boolean on, int x, int z) implements CustomPacketPayload {
		public static final Type<Pick> TYPE = new Type<>(ProjectHeroMod.id("city_map_pick"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Pick> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Pick::on, ByteBufCodecs.INT, Pick::x, ByteBufCodecs.INT, Pick::z, Pick::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Where trains stop. */
	public record Station(BlockPos at, Component name) {
	}

	public interface Stations {
		List<Station> of(ServerLevel level, CityPlan plan);
	}

	/** Source of the mark a player sets on the map. */
	public static final String PICKED = "map";
	/** This close and they have found it. */
	private static final double THERE = 5;

	private static final Map<UUID, Here> HERE = new HashMap<>();
	private static final Set<UUID> LOOKING = new HashSet<>();
	/** Whose computer has the picture and the names of which City. */
	private static final Map<UUID, Set<Long>> PICTURE = new HashMap<>();
	private static final Map<UUID, Long> NAMES = new HashMap<>();
	private static final Map<UUID, GlobalPos> PICK = new HashMap<>();

	private static Stations stations = CityMapFeed::metro;

	private CityMapFeed() {
	}

	/** Who knows where the trains stop (until then: every metro station of the plan). */
	public static void stations(Stations s) {
		stations = s;
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(Here.TYPE, Here.CODEC);
		PayloadTypeRegistry.playS2C().register(Names.TYPE, Names.CODEC);
		PayloadTypeRegistry.playS2C().register(Now.TYPE, Now.CODEC);
		PayloadTypeRegistry.playC2S().register(Look.TYPE, Look.CODEC);
		PayloadTypeRegistry.playC2S().register(Pick.TYPE, Pick.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Look.TYPE, (l, ctx) -> look(ctx.player(), l.on));
		ServerPlayNetworking.registerGlobalReceiver(Pick.TYPE, (k, ctx) -> pick(ctx.player(), k));
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			UUID id = h.player.getUUID();
			HERE.remove(id);
			LOOKING.remove(id);
			PICTURE.remove(id);
			NAMES.remove(id);
			PICK.remove(id);
		});
		ServerTickEvents.END_SERVER_TICK.register(CityMapFeed::tick);
	}

	public static void clearSessionState() {
		HERE.clear();
		LOOKING.clear();
		PICTURE.clear();
		NAMES.clear();
		PICK.clear();
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 7) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Here now = here(p);
			if (!now.equals(HERE.get(p.getUUID())) && ServerPlayNetworking.canSend(p, Here.TYPE)) {
				HERE.put(p.getUUID(), now);
				ServerPlayNetworking.send(p, now);
			}
			if (LOOKING.contains(p.getUUID())) {
				send(p);
			}
			GlobalPos to = PICK.get(p.getUUID());
			if (to != null && to.dimension() == p.level().dimension() && Math.hypot(to.pos().getX() + 0.5 - p.getX(), to.pos().getZ() + 0.5 - p.getZ()) <= THERE) {
				PICK.remove(p.getUUID());
				SoftMarks.done(p, PICKED);
			}
		}
	}

	/** The City this player is in. */
	public static Here here(ServerPlayer p) {
		CityPlan plan = BigCities.at(p.serverLevel(), p.blockPosition());
		if (plan != null) {
			return new Here(plan.id(), true);
		}
		CityArea a = CityLocator.cityAround(p.serverLevel(), p.blockPosition());
		return a == null ? new Here(0, false) : new Here(a.id(), false);
	}

	private static void look(ServerPlayer p, boolean on) {
		NAMES.remove(p.getUUID());
		if (on) {
			LOOKING.add(p.getUUID());
			send(p);
		} else {
			LOOKING.remove(p.getUUID());
		}
	}

	private static void send(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		CityPlan plan = BigCities.at(level, p.blockPosition());
		if (plan == null) {
			return;
		}
		Set<Long> has = PICTURE.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
		if (!has.contains(plan.id())) {
			CityMap.Image img = CityMap.of(plan); // (null while it is being drawn)
			if (img != null) {
				has.add(plan.id());
				ServerPlayNetworking.send(p, new CityOfficePayload.Map(plan.id(), img.size(), img.packed()));
			}
		}
		if (!Long.valueOf(plan.id()).equals(NAMES.put(p.getUUID(), plan.id()))) {
			String name = CityOffice.nameAt(level, p.blockPosition());
			ServerPlayNetworking.send(p, new Names(plan.id(), name == null ? "" : name, plan.cx - plan.half, plan.cz - plan.half, plan.size, names(level, plan)));
		}
		ServerPlayNetworking.send(p, new Now(plan.id(), now(p, plan)));
	}

	// ---------------------------------------------------------------- what never moves

	/** Districts, streets, the buildings people know by name, and stations. */
	public static List<Spot> names(ServerLevel level, CityPlan plan) {
		List<Spot> out = new ArrayList<>();
		for (Station s : stations.of(level, plan)) {
			out.add(new Spot(STATION, SoftMark.Icon.TRAIN.rgb, s.at.getX(), s.at.getZ(), s.name));
		}
		for (int i = 0; i < plan.n * plan.n; i++) {
			int[] c = plan.crossing(i);
			out.add(new Spot(DISTRICT, 0xFFFFFF, plan.cx + c[0], plan.cz + c[1],
					Component.translatable("city.projecthero.district." + plan.districtAt(c[0], c[1]).name().toLowerCase(java.util.Locale.ROOT))));
		}
		for (Lot l : plan.lots()) {
			BlockPos m = new BlockPos(plan.cx + (l.u() + l.maxU()) / 2, 0, plan.cz + (l.v() + l.maxV()) / 2);
			String known = StreetNames.at(plan, m).building();
			if (!known.isEmpty()) {
				out.add(new Spot(BUILDING, 0xFFFFFF, m.getX(), m.getZ(), Component.translatable("city.projecthero.building." + known)));
			}
		}
		Map<String, Road> longest = new LinkedHashMap<>(); // (a street may be in pieces)
		for (Road r : plan.roads()) {
			if (r.kind() != Road.Kind.AVENUE && r.kind() != Road.Kind.STREET) {
				continue;
			}
			String name = StreetNames.at(plan, middle(plan, r)).street();
			if (!name.isEmpty()) {
				longest.merge(name, r, (a, b) -> a.a1() - a.a0() >= b.a1() - b.a0() ? a : b);
			}
		}
		longest.entrySet().stream().sorted(Comparator.comparing(e -> e.getValue().kind())).forEach(e -> {
			BlockPos m = middle(plan, e.getValue());
			out.add(new Spot(e.getValue().alongX() ? STREET : STREET_DOWN, 0xD8DCE4, m.getX(), m.getZ(), Component.literal(e.getKey())));
		});
		return out;
	}

	private static BlockPos middle(CityPlan plan, Road r) {
		int along = (r.a0() + r.a1()) / 2;
		return new BlockPos(plan.cx + (r.alongX() ? along : r.c()), 0, plan.cz + (r.alongX() ? r.c() : along));
	}

	private static List<Station> metro(ServerLevel level, CityPlan plan) {
		List<Station> out = new ArrayList<>();
		for (Lot l : plan.lots()) {
			if (l.type().equals("metro_station")) {
				BlockPos m = new BlockPos(plan.cx + (l.u() + l.maxU()) / 2, l.level(), plan.cz + (l.v() + l.maxV()) / 2);
				out.add(new Station(m, Component.translatable("city.projecthero.map.station", StreetNames.at(plan, m).street())));
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- what is going on

	/** Friends, crimes, an attack and the hidden bases that have been found. (Their own job's places are on their screen already.) */
	public static List<Spot> now(ServerPlayer p, CityPlan plan) {
		ServerLevel level = p.serverLevel();
		List<Spot> out = new ArrayList<>();
		CityAttack a = CityAttacks.running(level, plan.id());
		if (a != null) {
			BlockPos at = a.hotSpot(level);
			out.add(new Spot(SoftMark.Icon.VILLAIN.ordinal(), SoftMark.Icon.VILLAIN.rgb, at.getX(), at.getZ(), a.displayName()));
		}
		for (CrimeEvent c : Crimes.active(p.server)) {
			if (c.dimension() == level.dimension() && c.center() != null && inside(plan, c.center().getX(), c.center().getZ()) && c.state().active()) {
				Vec3 at = c.where(level);
				out.add(new Spot(SoftMark.Icon.CROOK.ordinal(), SoftMark.Icon.CROOK.rgb, (int) Math.floor(at.x), (int) Math.floor(at.z), Component.translatable(c.crimeType().nameKey())));
			}
		}
		for (Tag t : Lairs.board(level, plan.id())) {
			CompoundTag l = (CompoundTag) t;
			if (l.getBoolean("Known") && !l.getBoolean("Beaten")) {
				out.add(new Spot(SoftMark.Icon.BASE.ordinal(), SoftMark.Icon.BASE.rgb, l.getInt("X"), l.getInt("Z"), Component.translatable("city.projecthero.map.base")));
			}
		}
		Squad s = SquadManager.get(p.server).squadOf(p.getUUID());
		if (s != null) {
			for (UUID id : s.members()) {
				ServerPlayer mate = p.server.getPlayerList().getPlayer(id);
				if (mate != null && mate != p && mate.level() == level && !mate.isSpectator() && inside(plan, mate.getBlockX(), mate.getBlockZ())) {
					out.add(new Spot(SoftMark.Icon.OWN.ordinal(), 0x6BE08A, mate.getBlockX(), mate.getBlockZ(), mate.getName()));
				}
			}
		}
		return out;
	}

	private static boolean inside(CityPlan plan, int x, int z) {
		return Math.abs(x - plan.cx) <= plan.half && Math.abs(z - plan.cz) <= plan.half;
	}

	/** Marks a spot of the map for this player alone, until they are there. */
	public static void pick(ServerPlayer p, Pick k) {
		if (!k.on) {
			PICK.remove(p.getUUID());
			SoftMarks.done(p, PICKED);
			return;
		}
		ServerLevel level = p.serverLevel();
		CityPlan plan = BigCities.at(level, p.blockPosition());
		if (plan == null || !inside(plan, k.x, k.z)) {
			return;
		}
		// (the ground as planned: the chunk may not be there)
		BlockPos at = new BlockPos(k.x, (int) Math.round(plan.groundAt(k.x - plan.cx, k.z - plan.cz)) + 1, k.z);
		PICK.put(p.getUUID(), GlobalPos.of(level.dimension(), at));
		SoftMarks.show(List.of(p), level, PICKED, List.of(SoftMark.at(SoftMark.Icon.PLACE, at, CityStreets.address(level, at))), Component.empty(), SoftMarks.UNTIL_DONE);
	}
}
