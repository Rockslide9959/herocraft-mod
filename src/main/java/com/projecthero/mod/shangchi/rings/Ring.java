package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: one of the Ten Rings, as the server says it is right now. A ring is always exactly one of these; clients work out
 * where it is drawn from it ({@code RingFlight}). Immutable: a change is a new record in {@link RingsState}.
 *
 * @param mode  {@link #HOME} .. {@link #PLACED}
 * @param shape the {@link RingShape} kind it is part of ({@link #SHAPE} only)
 * @param idx   its place in that shape
 * @param at    when this began
 * @param ticks how long it takes (shot: the way out; placed: how long it stays; back as a ghost: until it is on his arm)
 * @param a     shot, back: where it started; placed: the way its hole faces
 * @param b     shot: the far end; placed: where it hangs
 * @param bend  shot: how far it curves sideways; placed: its radius; back: how fast it goes at the start
 * @param how   back only: {@link #FLY}, {@link #WAIT}, {@link #AFAR} or {@link #GHOST}
 * @param way   back only: the corners it flies round, in order; from the last one it goes straight to him
 */
public record Ring(byte mode, byte shape, byte idx, long at, int ticks, Vec3 a, Vec3 b, float bend, byte how, List<Vec3> way) {
	public static final byte HOME = 0, SHOT = 1, SHAPE = 2, BACK = 3, PLACED = 4;
	/** H: it slid off over his hand, went round once and is gone in light ({@link #GONE}); it lies in the heap, {@code idx} its place in it ({@link #PILE}). */
	public static final byte GONE = 5, PILE = 6;
	/** Ticks a ring takes to be gone, or to form again out of the light before it flies on to his arm. */
	public static final int CIRCLE = 16;
	/**
	 * How a ring comes home. {@link #FLY}: from where it is, round what is in the way. {@link #WAIT}: called, but its way is still being looked for
	 * (a few ticks). {@link #AFAR}: from another dimension or land that isn't loaded: it flies in from the side it lies on. {@link #GHOST}: there
	 * is no way at all, so it burns out where it is and forms again before his hand.
	 */
	public static final byte FLY = 0, WAIT = 1, AFAR = 2, GHOST = 3;
	/** H, on again: it forms out of light beside him, goes round once and flies on to his arm. */
	public static final byte FORM = 4;
	public static final Ring ON_ARM = new Ring(HOME, (byte) 0, (byte) 0, 0L, 0, Vec3.ZERO, Vec3.ZERO, 0f, FLY, List.of());

	static Ring shot(long at, int ticks, Vec3 a, Vec3 b, float bend) {
		return new Ring(SHOT, (byte) 0, (byte) 0, at, Math.max(1, ticks), a, b, bend, FLY, List.of());
	}

	static Ring inShape(long at, int kind, int idx) {
		return new Ring(SHAPE, (byte) kind, (byte) idx, at, 0, Vec3.ZERO, Vec3.ZERO, 0f, FLY, List.of());
	}

	/** On its way home from {@code from}, {@code speed} blocks a tick to begin with. */
	static Ring back(long at, byte how, Vec3 from, List<Vec3> way, float speed) {
		return new Ring(BACK, (byte) 0, (byte) 0, at, 16, from, Vec3.ZERO, speed, how, List.copyOf(way));
	}

	/** The same flight, on along these corners. */
	Ring along(List<Vec3> corners) {
		return new Ring(mode, shape, idx, at, ticks, a, b, bend, how, List.copyOf(corners));
	}

	static Ring placed(long at, int ticks, Vec3 pos, Vec3 axis, float radius) {
		return new Ring(PLACED, (byte) 0, (byte) 0, at, Math.max(1, ticks), axis, pos, radius, FLY, List.of());
	}

	static Ring gone(long at) {
		return new Ring(GONE, (byte) 0, (byte) 0, at, CIRCLE, Vec3.ZERO, Vec3.ZERO, 0f, FLY, List.of());
	}

	/** To the heap at {@code spot}: it gets there {@code ticks} later and falls on it. */
	static Ring pile(long at, int ticks, Vec3 spot, int idx) {
		return new Ring(PILE, (byte) 0, (byte) idx, at, ticks, Vec3.ZERO, spot, 0f, FLY, List.of());
	}

	public boolean home() {
		return mode == HOME;
	}

	public boolean ghost() {
		return how == GHOST;
	}

	void write(RegistryFriendlyByteBuf buf) {
		buf.writeByte(mode);
		if (mode == HOME) {
			return;
		}
		buf.writeVarLong(at);
		buf.writeVarInt(ticks);
		switch (mode) {
			case SHAPE -> {
				buf.writeByte(shape);
				buf.writeByte(idx);
			}
			case GONE -> {
			}
			case PILE -> {
				buf.writeByte(idx);
				vec(buf, b);
			}
			case BACK -> {
				buf.writeByte(how);
				buf.writeFloat(bend);
				vec(buf, a);
				buf.writeVarInt(way.size());
				way.forEach(v -> vec(buf, v));
			}
			default -> {
				vec(buf, a);
				vec(buf, b);
				buf.writeFloat(bend);
			}
		}
	}

	static Ring read(RegistryFriendlyByteBuf buf) {
		byte mode = buf.readByte();
		if (mode == HOME) {
			return ON_ARM;
		}
		long at = buf.readVarLong();
		int ticks = buf.readVarInt();
		return switch (mode) {
			case SHAPE -> new Ring(mode, buf.readByte(), buf.readByte(), at, ticks, Vec3.ZERO, Vec3.ZERO, 0f, FLY, List.of());
			case GONE -> new Ring(mode, (byte) 0, (byte) 0, at, ticks, Vec3.ZERO, Vec3.ZERO, 0f, FLY, List.of());
			case PILE -> new Ring(mode, (byte) 0, buf.readByte(), at, ticks, Vec3.ZERO, vec(buf), 0f, FLY, List.of());
			case BACK -> {
				byte how = buf.readByte();
				float speed = buf.readFloat();
				Vec3 from = vec(buf);
				int n = Math.min(256, buf.readVarInt());
				List<Vec3> way = new ArrayList<>(n);
				for (int i = 0; i < n; i++) {
					way.add(vec(buf));
				}
				yield new Ring(mode, (byte) 0, (byte) 0, at, ticks, from, Vec3.ZERO, speed, how, List.copyOf(way));
			}
			default -> new Ring(mode, (byte) 0, (byte) 0, at, ticks, vec(buf), vec(buf), buf.readFloat(), FLY, List.of());
		};
	}

	static void vec(RegistryFriendlyByteBuf buf, Vec3 v) {
		buf.writeDouble(v.x);
		buf.writeDouble(v.y);
		buf.writeDouble(v.z);
	}

	static Vec3 vec(RegistryFriendlyByteBuf buf) {
		return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
	}
}
