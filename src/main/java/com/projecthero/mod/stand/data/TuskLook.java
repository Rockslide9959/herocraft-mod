package com.projecthero.mod.stand.data;

import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3: what everyone can see of a Tusk user's own body ({@code ModAttachments.TUSK_LOOK}, synced to every client,
 * never saved). {@link StandState} only reaches Stand users, but the raised hand, the nails, the stars on the arm, the glide and
 * which Act he is in (does he crawl or walk?) are real-world things.
 *
 * @param out        Tusk is summoned (the stars show on the arm)
 * @param act        the current Act, 1-4 (0: no Tusk)
 * @param shot       what the shooting hand is doing (the {@code SHOT_} kinds)
 * @param shotAt     game time that started
 * @param shots      how many nails leave, finger by finger
 * @param gliding    riding his spinning nails (Nail Glide)
 * @param evolveFrom the Act he is evolving out of
 * @param evolveAt   game time the evolution scene started (0: none)
 * @param sunkAt     game time he sank into a wormhole for the Uppercut (0: not)
 * @param travelAt   game time Wormhole Travel started (0: not)
 * @param travel     how long its hole slides
 * @param from       where the hole starts (his feet)
 * @param to         where the hole ends up, on the surface
 * @param side       which way that surface faces (up: a floor, down: a ceiling)
 * @param exit       where he himself comes out of it
 * @param beat       entity id Tusk Act 4 is beating down far from its user (-1: none)
 */
public record TuskLook(boolean out, int act, int shot, long shotAt, int shots, boolean gliding, int evolveFrom, long evolveAt, long sunkAt, int beat,
		long travelAt, int travel, Vec3 from, Vec3 to, Direction side, Vec3 exit) {
	public static final int SHOT_NONE = 0;
	public static final int SHOT_NAIL = 1;
	public static final int SHOT_VOLLEY = 2;
	public static final int SHOT_FOCUS = 3;
	public static final int SHOT_SPIN = 4;
	public static final int SHOT_SLASH = 5;
	/** Ground Slash: the nails pressed to the ground. */
	public static final int SHOT_GROUND = 6;
	/** Wormhole Travel: a nail into his own chest. */
	public static final int SHOT_SELF = 7;
	/** Ten-Nail Storm (Act 4): the nails circle him, then leave one by one. */
	public static final int SHOT_STORM = 8;
	/** v0.18.3 Infinite Rotation: Shift+Z held, the finger glowing brighter (it leaves as a {@link #SHOT_SPIN}). */
	public static final int SHOT_CHARGE = 9;

	public static final TuskLook NONE = new TuskLook(false, 0, 0, 0L, 0, false, 0, 0L, 0L, -1, 0L, 0, Vec3.ZERO, Vec3.ZERO, Direction.UP, Vec3.ZERO);

	public static final StreamCodec<RegistryFriendlyByteBuf, TuskLook> STREAM_CODEC = StreamCodec.of((b, l) -> {
		b.writeBoolean(l.out);
		b.writeByte(l.act);
		b.writeByte(l.shot);
		b.writeVarLong(l.shotAt);
		b.writeByte(l.shots);
		b.writeBoolean(l.gliding);
		b.writeByte(l.evolveFrom);
		b.writeVarLong(l.evolveAt);
		b.writeVarLong(l.sunkAt);
		b.writeVarInt(l.beat + 1);
		b.writeVarLong(l.travelAt);
		if (l.travelAt != 0L) {
			b.writeByte(l.travel);
			b.writeVec3(l.from);
			b.writeVec3(l.to);
			b.writeByte(l.side.get3DDataValue());
			b.writeVec3(l.exit);
		}
	}, b -> {
		TuskLook l = new TuskLook(b.readBoolean(), b.readByte(), b.readByte(), b.readVarLong(), b.readByte(), b.readBoolean(), b.readByte(), b.readVarLong(),
				b.readVarLong(), b.readVarInt() - 1, 0L, 0, Vec3.ZERO, Vec3.ZERO, Direction.UP, Vec3.ZERO);
		long at = b.readVarLong();
		return at == 0L ? l : l.travel(at, b.readByte(), b.readVec3(), b.readVec3(), Direction.from3DDataValue(b.readByte()), b.readVec3());
	});

	public TuskLook body(boolean out, int act) {
		return new TuskLook(out, act, shot, shotAt, shots, gliding, evolveFrom, evolveAt, sunkAt, beat, travelAt, travel, from, to, side, exit);
	}

	public TuskLook hand(int shot, long at, int shots) {
		return new TuskLook(out, act, shot, at, shots, gliding, evolveFrom, evolveAt, sunkAt, beat, travelAt, travel, from, to, side, exit);
	}

	public TuskLook glide(boolean on) {
		return new TuskLook(out, act, shot, shotAt, shots, on, evolveFrom, evolveAt, sunkAt, beat, travelAt, travel, from, to, side, exit);
	}

	public TuskLook evolve(int from, int to, long at) {
		return new TuskLook(out, to, shot, shotAt, shots, false, from, at, sunkAt, beat, travelAt, travel, this.from, this.to, side, exit);
	}

	public TuskLook sunk(long at) {
		return new TuskLook(out, act, shot, shotAt, shots, false, evolveFrom, evolveAt, at, beat, travelAt, travel, from, to, side, exit);
	}

	public TuskLook beat(int id) {
		return new TuskLook(out, act, shot, shotAt, shots, gliding, evolveFrom, evolveAt, sunkAt, id, travelAt, travel, from, to, side, exit);
	}

	public TuskLook travel(long at, int ticks, Vec3 from, Vec3 to, Direction side, Vec3 exit) {
		return new TuskLook(out, act, shot, shotAt, shots, false, evolveFrom, evolveAt, sunkAt, beat, at, ticks, from, to, side, exit);
	}

	public TuskLook noTravel() {
		return travelAt == 0L ? this : new TuskLook(out, act, shot, shotAt, shots, gliding, evolveFrom, evolveAt, sunkAt, beat, 0L, 0, Vec3.ZERO, Vec3.ZERO, Direction.UP, Vec3.ZERO);
	}
}
