package com.projecthero.mod.ironman.endosym;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Mk XVIII: what every viewer needs to know of a worn living suit.
 *
 * @param fight its lights are red
 * @param metal spare metal, 0..100
 * @param tuned the kind of energy it soaks up ({@link com.projecthero.mod.ironman.ability.era1.EndoSymMoves}), 0 = none
 * @param big the Hulkbuster Form: 0 no, +1 growing or grown, -1 shrinking
 * @param since the game tick that began
 */
public record EndoSymState(boolean fight, int metal, int tuned, int big, long since) {
	public static final EndoSymState NONE = new EndoSymState(false, 0, 0, 0, 0L);
	/** Ticks it takes to grow, and to run back. */
	public static final int GROW = 74, SHRINK = 30;

	public static final StreamCodec<RegistryFriendlyByteBuf, EndoSymState> STREAM_CODEC = StreamCodec.of((buf, s) -> {
		buf.writeByte((s.fight ? 1 : 0) | s.big + 1 << 1 | s.tuned << 3);
		buf.writeByte(s.metal);
		if (s.big != 0) {
			buf.writeVarLong(s.since);
		}
	}, buf -> {
		int b = buf.readByte(), metal = buf.readByte(), big = (b >> 1 & 3) - 1;
		return new EndoSymState((b & 1) != 0, metal, b >> 3 & 15, big, big == 0 ? 0L : buf.readVarLong());
	});

	public static EndoSymState of(Player p) {
		return p.getAttachedOrElse(ModAttachments.ENDO_SYM_STATE, NONE);
	}

	/** Is any of the big body there? */
	public static boolean swallowed(Player p) {
		return of(p).big != 0;
	}
}
