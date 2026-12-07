package com.projecthero.mod.stand.data;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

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
 * @param beat       entity id Tusk Act 4 is beating down far from its user (-1: none)
 */
public record TuskLook(boolean out, int act, int shot, long shotAt, int shots, boolean gliding, int evolveFrom, long evolveAt, long sunkAt, int beat) {
	public static final int SHOT_NONE = 0;
	public static final int SHOT_NAIL = 1;
	public static final int SHOT_VOLLEY = 2;
	public static final int SHOT_FOCUS = 3;
	public static final int SHOT_SPIN = 4;
	public static final int SHOT_SLASH = 5;

	public static final TuskLook NONE = new TuskLook(false, 0, 0, 0L, 0, false, 0, 0L, 0L, -1);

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
	}, b -> new TuskLook(b.readBoolean(), b.readByte(), b.readByte(), b.readVarLong(), b.readByte(), b.readBoolean(), b.readByte(), b.readVarLong(),
			b.readVarLong(), b.readVarInt() - 1));

	public TuskLook body(boolean out, int act) {
		return new TuskLook(out, act, shot, shotAt, shots, gliding, evolveFrom, evolveAt, sunkAt, beat);
	}

	public TuskLook hand(int shot, long at, int shots) {
		return new TuskLook(out, act, shot, at, shots, gliding, evolveFrom, evolveAt, sunkAt, beat);
	}

	public TuskLook glide(boolean on) {
		return new TuskLook(out, act, shot, shotAt, shots, on, evolveFrom, evolveAt, sunkAt, beat);
	}

	public TuskLook evolve(int from, int to, long at) {
		return new TuskLook(out, to, shot, shotAt, shots, false, from, at, sunkAt, beat);
	}

	public TuskLook sunk(long at) {
		return new TuskLook(out, act, shot, shotAt, shots, false, evolveFrom, evolveAt, at, beat);
	}

	public TuskLook beat(int id) {
		return new TuskLook(out, act, shot, shotAt, shots, gliding, evolveFrom, evolveAt, sunkAt, id);
	}
}
