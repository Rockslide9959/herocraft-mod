package com.projecthero.mod.ironman.hulkbuster2;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** v0.18.11 Hulkbuster V2: a destroyed part being replaced on the worn suit ({@link HulkbusterPlates}); synced to every viewer, never saved. */
public record HulkbusterSwap(int part, long start) {
	/** Real ticks from the call to the new part locking on, and when the old one lets go. */
	public static final int TICKS = 76, DROP = 6;
	/** The chest is mended where it is, by the repair pod (as long as its clip). */
	public static final int CHEST_TICKS = 112;
	public static final HulkbusterSwap NONE = new HulkbusterSwap(-1, 0L);

	public static final StreamCodec<RegistryFriendlyByteBuf, HulkbusterSwap> STREAM_CODEC = StreamCodec.of((buf, s) -> {
		buf.writeByte(s.part);
		buf.writeVarLong(s.start);
	}, buf -> new HulkbusterSwap(buf.readByte(), buf.readVarLong()));

	/** Real ticks this one takes. */
	public int ticks() {
		return part == HulkbusterPlates.TORSO ? CHEST_TICKS : TICKS;
	}

	public boolean active() {
		return part >= 0;
	}
}
