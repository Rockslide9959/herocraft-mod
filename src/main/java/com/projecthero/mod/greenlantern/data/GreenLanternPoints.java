package com.projecthero.mod.greenlantern.data;

import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.construct.ConstructType;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.11: what the client knows about a Lantern's construct points -- how many are in use, and which constructs are out that
 * another press only toggles, recalls or replaces ({@code out}, one bit per {@link ConstructType#ordinal}), so the HUD and the
 * wheel never warn about those. Counted by {@code GreenLanternConstructLimit}; never persisted.
 */
public record GreenLanternPoints(int used, long out) {
	public static final GreenLanternPoints EMPTY = new GreenLanternPoints(0, 0L);

	public static final StreamCodec<ByteBuf, GreenLanternPoints> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GreenLanternPoints::used,
			ByteBufCodecs.VAR_LONG, GreenLanternPoints::out,
			GreenLanternPoints::new);

	public int free() {
		return Math.max(0, GreenLanternConfig.CONSTRUCT_POINTS - used);
	}

	/** Whether pressing {@code type} now would be refused for want of points. */
	public boolean blocks(ConstructType type) {
		return type.points() > free() && (out & (1L << type.ordinal())) == 0L;
	}
}
