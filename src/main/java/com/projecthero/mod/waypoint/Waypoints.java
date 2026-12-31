package com.projecthero.mod.waypoint;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** All of one player's waypoints, the spawn and death ones included. Never changed, only replaced. */
public record Waypoints(List<Waypoint> list) {
	/** Of the player's own; the spawn and death waypoints don't count. */
	public static final int MOST = 10;
	public static final Waypoints EMPTY = new Waypoints(List.of());
	public static final Codec<Waypoints> CODEC = Waypoint.CODEC.listOf().xmap(Waypoints::new, Waypoints::list);
	public static final StreamCodec<RegistryFriendlyByteBuf, Waypoints> STREAM_CODEC = StreamCodec.of((b, w) -> {
		b.writeVarInt(w.list.size());
		w.list.forEach(x -> Waypoint.write(b, x));
	}, b -> {
		List<Waypoint> out = new ArrayList<>();
		for (int n = b.readVarInt(); n > 0; n--) {
			out.add(Waypoint.read(b));
		}
		return new Waypoints(out);
	});

	public Waypoints {
		list = List.copyOf(list);
	}

	public int own() {
		return (int) list.stream().filter(w -> w.kind() == Waypoint.Kind.OWN).count();
	}

	public Waypoint byId(int id) {
		return list.stream().filter(w -> w.id() == id).findFirst().orElse(null);
	}

	public Waypoint first(Waypoint.Kind kind) {
		return list.stream().filter(w -> w.kind() == kind).findFirst().orElse(null);
	}

	int nextId() {
		return list.stream().mapToInt(Waypoint::id).max().orElse(0) + 1;
	}

	Waypoints with(Waypoint w) {
		List<Waypoint> out = new ArrayList<>(list);
		out.add(w);
		return new Waypoints(out);
	}

	Waypoints replace(Waypoint w) {
		return new Waypoints(list.stream().map(o -> o.id() == w.id() ? w : o).toList());
	}

	Waypoints without(int id) {
		return new Waypoints(list.stream().filter(o -> o.id() != id).toList());
	}
}
