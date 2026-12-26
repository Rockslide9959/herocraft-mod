package com.projecthero.mod.shangchi.rings;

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
 * @param ticks how long it takes (shot: the way out; back: the way home; placed: how long it stays)
 * @param a     shot: where it started; placed: the way its hole faces
 * @param b     shot: the far end; placed: where it hangs
 * @param bend  shot: how far it curves sideways; placed: its radius
 * @param ghost back only: it can't fly home (blocks, too far), so it burns out where it is and forms again on his arm
 */
public record Ring(byte mode, byte shape, byte idx, long at, int ticks, Vec3 a, Vec3 b, float bend, boolean ghost) {
	public static final byte HOME = 0, SHOT = 1, SHAPE = 2, BACK = 3, PLACED = 4;
	public static final Ring ON_ARM = new Ring(HOME, (byte) 0, (byte) 0, 0L, 0, Vec3.ZERO, Vec3.ZERO, 0f, false);

	static Ring shot(long at, int ticks, Vec3 a, Vec3 b, float bend) {
		return new Ring(SHOT, (byte) 0, (byte) 0, at, Math.max(1, ticks), a, b, bend, false);
	}

	static Ring inShape(long at, int kind, int idx) {
		return new Ring(SHAPE, (byte) kind, (byte) idx, at, 0, Vec3.ZERO, Vec3.ZERO, 0f, false);
	}

	/** {@code from}: where it sets off (only the server's own sums use it). */
	static Ring back(long at, int ticks, Vec3 from, boolean ghost) {
		return new Ring(BACK, (byte) 0, (byte) 0, at, Math.max(1, ticks), from, Vec3.ZERO, 0f, ghost);
	}

	static Ring placed(long at, int ticks, Vec3 pos, Vec3 axis, float radius) {
		return new Ring(PLACED, (byte) 0, (byte) 0, at, Math.max(1, ticks), axis, pos, radius, false);
	}

	public boolean home() {
		return mode == HOME;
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
			case BACK -> {
				buf.writeBoolean(ghost);
				vec(buf, a);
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
			case SHAPE -> new Ring(mode, buf.readByte(), buf.readByte(), at, ticks, Vec3.ZERO, Vec3.ZERO, 0f, false);
			case BACK -> {
				boolean ghost = buf.readBoolean();
				yield new Ring(mode, (byte) 0, (byte) 0, at, ticks, vec(buf), Vec3.ZERO, 0f, ghost);
			}
			default -> new Ring(mode, (byte) 0, (byte) 0, at, ticks, vec(buf), vec(buf), buf.readFloat(), false);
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
