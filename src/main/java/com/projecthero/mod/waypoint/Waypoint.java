package com.projecthero.mod.waypoint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * v0.18.11 (user): one of a player's own waypoints.
 *
 * @param name   empty for the spawn and death waypoints until the player names them ({@link #title})
 * @param colour a place in {@link #COLOURS}
 * @param until  a death waypoint: the player's play time (ticks) at which it goes away; else 0
 */
public record Waypoint(int id, Kind kind, String name, String dimension, BlockPos pos, int colour, boolean hidden, long until) {
	/** The order is saved: only add at the end. */
	public enum Kind {
		OWN, SPAWN, DEATH;

		static Kind byId(int i) {
			return i < 0 || i >= values().length ? OWN : values()[i];
		}
	}

	public static final int NAME_MAX = 24;
	public static final int[] COLOURS = {0x7FD8FF, 0x6BE08A, 0xFFD84A, 0xFF9A3C, 0xFF6A5A, 0xFF8AC8, 0xC08AFF, 0x6A8CFF, 0x4FE0D0, 0xFFFFFF};
	static final int SPAWN_COLOUR = 1, DEATH_COLOUR = 4;

	public static final Codec<Waypoint> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("id").forGetter(Waypoint::id),
			Codec.INT.xmap(Kind::byId, Kind::ordinal).fieldOf("kind").forGetter(Waypoint::kind),
			Codec.STRING.optionalFieldOf("name", "").forGetter(Waypoint::name),
			Codec.STRING.fieldOf("dim").forGetter(Waypoint::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(Waypoint::pos),
			Codec.INT.optionalFieldOf("colour", 0).forGetter(Waypoint::colour),
			Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Waypoint::hidden),
			Codec.LONG.optionalFieldOf("until", 0L).forGetter(Waypoint::until)
	).apply(i, Waypoint::new));

	static void write(RegistryFriendlyByteBuf b, Waypoint w) {
		b.writeVarInt(w.id);
		b.writeVarInt(w.kind.ordinal());
		b.writeUtf(w.name, 64);
		b.writeUtf(w.dimension);
		b.writeBlockPos(w.pos);
		b.writeVarInt(w.colour);
		b.writeBoolean(w.hidden);
		b.writeVarLong(w.until);
	}

	static Waypoint read(RegistryFriendlyByteBuf b) {
		return new Waypoint(b.readVarInt(), Kind.byId(b.readVarInt()), b.readUtf(64), b.readUtf(), b.readBlockPos(), b.readVarInt(), b.readBoolean(), b.readVarLong());
	}

	public Component title() {
		return !name.isEmpty() ? Component.literal(name) : Component.translatable("waypoint.projecthero." + switch (kind) {
			case SPAWN -> "spawn";
			case DEATH -> "death";
			default -> "own";
		});
	}

	public int rgb() {
		return COLOURS[Math.floorMod(colour, COLOURS.length)];
	}

	Waypoint named(String to) {
		return new Waypoint(id, kind, to, dimension, pos, colour, hidden, until);
	}

	Waypoint coloured(int to) {
		return new Waypoint(id, kind, name, dimension, pos, Math.floorMod(to, COLOURS.length), hidden, until);
	}

	Waypoint moved(String dim, BlockPos to) {
		return new Waypoint(id, kind, name, dim, to.immutable(), colour, hidden, until);
	}

	Waypoint hidden(boolean on) {
		return new Waypoint(id, kind, name, dimension, pos, colour, on, until);
	}

	/** A name as it is kept: trimmed, no control characters or colour codes. */
	public static String clean(String name) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; name != null && i < name.length() && b.length() < NAME_MAX; i++) {
			char c = name.charAt(i);
			if (c >= 32 && c != 127 && c != '\u00a7') {
				b.append(c);
			}
		}
		return b.toString().trim();
	}
}
