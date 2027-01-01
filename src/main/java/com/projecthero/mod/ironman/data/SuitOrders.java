package com.projecthero.mod.ironman.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user: "Build all of it please"): what a player has told their Iron Man suits to do by themselves, picked in the Call Armour menu.
 * Per player, saved, kept through death, sent to that player only. Unchangeable: every change makes a new one ({@link #change}).
 *
 * @param noEmergency suits that do NOT come by themselves when their owner is nearly dead (user: on for every suit from the start)
 * @param goHomeLow   suits that fly home to charge when they are low, and come back
 * @param quiet       no warnings about parked suits
 * @param emergencyAt the game time the next emergency call may be
 * @param partyAt     the game time the next House Party may be
 * @param favourites  what for ({@code normal, nether, water, space}) to the suit
 * @param wanted      suit to the items it brings from the chest next to its platform
 * @param posts       suits away charging, and where they go back to
 * @param noSquad     v0.18.12: suits squad mates may NOT get into by themselves (on for every suit from the start)
 */
public record SuitOrders(Set<String> noEmergency, Set<String> goHomeLow, boolean quiet, long emergencyAt, long partyAt, Map<String, String> favourites,
		List<Place> places, List<Route> routes, Map<String, List<ResourceLocation>> wanted, Map<String, Post> posts, Set<String> noSquad) {
	public static final int MAX_PLACES = 8, MAX_ROUTES = 4, MIN_POINTS = 2, MAX_POINTS = 8, MAX_WANTED = 3, NAME_LENGTH = 20;
	public static final List<String> FAVOURITES = List.of("normal", "nether", "water", "space");

	/** A named spot a suit can be sent to. */
	public record Place(String name, GlobalPos pos, float yaw) {
		static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Place::name),
				GlobalPos.CODEC.fieldOf("pos").forGetter(Place::pos), Codec.FLOAT.fieldOf("yaw").forGetter(Place::yaw)).apply(i, Place::new));
	}

	/** A loop of points a suit walks its rounds on. */
	public record Route(String name, ResourceKey<Level> dimension, List<BlockPos> points) {
		static final Codec<Route> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Route::name),
				ResourceKey.codec(Registries.DIMENSION).fieldOf("dim").forGetter(Route::dimension),
				BlockPos.CODEC.listOf().fieldOf("points").forGetter(Route::points)).apply(i, Route::new));
	}

	/** Where a suit that is charging goes back to, in which mode, and the saved place's name if it guards one (else ""); {@code round}: a patrol's name. */
	public record Post(GlobalPos pos, int mode, float yaw, String name, boolean round) {
		static final Codec<Post> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("pos").forGetter(Post::pos),
				Codec.INT.fieldOf("mode").forGetter(Post::mode), Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Post::yaw),
				Codec.STRING.optionalFieldOf("name", "").forGetter(Post::name), Codec.BOOL.optionalFieldOf("round", false).forGetter(Post::round)).apply(i, Post::new));
	}

	private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(l -> Set.copyOf(l), l -> l.stream().sorted().toList());

	public static final Codec<SuitOrders> CODEC = RecordCodecBuilder.create(i -> i.group(
			NAMES.optionalFieldOf("no_emergency", Set.of()).forGetter(SuitOrders::noEmergency),
			NAMES.optionalFieldOf("go_home_low", Set.of()).forGetter(SuitOrders::goHomeLow),
			Codec.BOOL.optionalFieldOf("quiet", false).forGetter(SuitOrders::quiet),
			Codec.LONG.optionalFieldOf("emergency_at", 0L).forGetter(SuitOrders::emergencyAt),
			Codec.LONG.optionalFieldOf("party_at", 0L).forGetter(SuitOrders::partyAt),
			Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("favourites", Map.of()).forGetter(SuitOrders::favourites),
			Place.CODEC.listOf().optionalFieldOf("places", List.of()).forGetter(SuitOrders::places),
			Route.CODEC.listOf().optionalFieldOf("routes", List.of()).forGetter(SuitOrders::routes),
			Codec.unboundedMap(Codec.STRING, ResourceLocation.CODEC.listOf()).optionalFieldOf("wanted", Map.of()).forGetter(SuitOrders::wanted),
			Codec.unboundedMap(Codec.STRING, Post.CODEC).optionalFieldOf("posts", Map.of()).forGetter(SuitOrders::posts),
			NAMES.optionalFieldOf("no_squad", Set.of()).forGetter(SuitOrders::noSquad)).apply(i, SuitOrders::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitOrders> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

	public static final SuitOrders NONE = new SuitOrders(Set.of(), Set.of(), false, 0L, 0L, Map.of(), List.of(), List.of(), Map.of(), Map.of(), Set.of());

	public static SuitOrders of(Player p) {
		return p.getAttachedOrElse(ModAttachments.SUIT_ORDERS, NONE);
	}

	/** Server side. */
	public static void change(Player p, UnaryOperator<SuitOrders> how) {
		SuitOrders was = of(p), now = how.apply(was);
		if (!now.equals(was)) {
			p.setAttached(ModAttachments.SUIT_ORDERS, now);
		}
	}

	public boolean emergency(String suitId) {
		return !noEmergency.contains(suitId);
	}

	private static Set<String> flip(Set<String> in, String id, boolean on) {
		Set<String> out = new HashSet<>(in);
		if (on ? !out.add(id) : !out.remove(id)) {
			return in;
		}
		return Set.copyOf(out);
	}

	public SuitOrders emergency(String suitId, boolean on) {
		return new SuitOrders(flip(noEmergency, suitId, !on), goHomeLow, quiet, emergencyAt, partyAt, favourites, places, routes, wanted, posts, noSquad);
	}

	public boolean squadMayUse(String suitId) {
		return !noSquad.contains(suitId);
	}

	public SuitOrders squadMayUse(String suitId, boolean on) {
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, favourites, places, routes, wanted, posts, flip(noSquad, suitId, !on));
	}

	public SuitOrders goHomeLow(String suitId, boolean on) {
		return new SuitOrders(noEmergency, flip(goHomeLow, suitId, on), quiet, emergencyAt, partyAt, favourites, places, routes, wanted, posts, noSquad);
	}

	public SuitOrders quiet(boolean on) {
		return new SuitOrders(noEmergency, goHomeLow, on, emergencyAt, partyAt, favourites, places, routes, wanted, posts, noSquad);
	}

	public SuitOrders emergencyAt(long at) {
		return new SuitOrders(noEmergency, goHomeLow, quiet, at, partyAt, favourites, places, routes, wanted, posts, noSquad);
	}

	public SuitOrders partyAt(long at) {
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, at, favourites, places, routes, wanted, posts, noSquad);
	}

	/** {@code suitId} null or empty = none. */
	public SuitOrders favourite(String what, String suitId) {
		Map<String, String> out = new HashMap<>(favourites);
		if (suitId == null || suitId.isEmpty()) {
			out.remove(what);
		} else {
			out.put(what, suitId);
		}
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, Map.copyOf(out), places, routes, wanted, posts, noSquad);
	}

	public SuitOrders places(List<Place> now) {
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, favourites, List.copyOf(now), routes, wanted, posts, noSquad);
	}

	public SuitOrders routes(List<Route> now) {
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, favourites, places, List.copyOf(now), wanted, posts, noSquad);
	}

	public SuitOrders wanted(String suitId, List<ResourceLocation> items) {
		Map<String, List<ResourceLocation>> out = new HashMap<>(wanted);
		if (items.isEmpty()) {
			out.remove(suitId);
		} else {
			out.put(suitId, List.copyOf(new ArrayList<>(items).subList(0, Math.min(MAX_WANTED, items.size()))));
		}
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, favourites, places, routes, Map.copyOf(out), posts, noSquad);
	}

	/** {@code post} null = it has none to go back to. */
	public SuitOrders post(String suitId, Post post) {
		Map<String, Post> out = new HashMap<>(posts);
		if (post == null) {
			out.remove(suitId);
		} else {
			out.put(suitId, post);
		}
		return new SuitOrders(noEmergency, goHomeLow, quiet, emergencyAt, partyAt, favourites, places, routes, wanted, Map.copyOf(out), noSquad);
	}
}
