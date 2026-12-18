package com.projecthero.mod.doctordoom;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.8 server -> client: what the Doomsday Clock HUD shows ({@code docs/DOCTOR_DOOM_DESIGN.md} 1.1). Positions are
 * {@code BlockPos.asLong} or {@link #NONE}. Sent every 2 s while the clock runs and whenever an objective changes; {@code active}
 * false clears the HUD.
 *
 * @param fraction     clock left, 0..1
 * @param rate         its speed (1 = full)
 * @param stage        0 opening, 1 clock, 2 early Throne fight, 3 finale, 4 God Emperor
 * @param anchorsDown  destroyed anchors
 * @param anchorsTotal anchors in all
 * @param anchors      standing anchors' positions
 * @param embassyState 0 unknown, 1 rough (the position is a rounded guess), 2 known
 * @param embassy      the Embassy (or the guess)
 * @param vaultOpen    the Vault Lock is broken
 * @param platformCold ticks until the Time Platform can be used again (0 = ready)
 * @param earlyScale   the early Doom's share of full health right now
 * @param incursion    the open Incursion Rift
 * @param incursionLeft its ticks left
 * @param greatRift    the Great Rift
 * @param arena        the finale arena's centre (Doom), or NONE
 */
public record DoomClockPayload(boolean active, float fraction, float rate, int stage, int anchorsDown, int anchorsTotal, List<Long> anchors,
		int embassyState, long embassy, boolean vaultOpen, int platformCold, float earlyScale, long incursion, int incursionLeft, long greatRift,
		long arena) implements CustomPacketPayload {
	public static final long NONE = Long.MIN_VALUE;
	public static final Type<DoomClockPayload> TYPE = new Type<>(ProjectHeroMod.id("doom_clock_hud"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DoomClockPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeBoolean(p.active);
		buf.writeFloat(p.fraction);
		buf.writeFloat(p.rate);
		buf.writeVarInt(p.stage);
		buf.writeVarInt(p.anchorsDown);
		buf.writeVarInt(p.anchorsTotal);
		int count = Math.min(16, p.anchors.size());
		buf.writeVarInt(count);
		for (int i = 0; i < count; i++) {
			buf.writeLong(p.anchors.get(i));
		}
		buf.writeVarInt(p.embassyState);
		buf.writeLong(p.embassy);
		buf.writeBoolean(p.vaultOpen);
		buf.writeVarInt(p.platformCold);
		buf.writeFloat(p.earlyScale);
		buf.writeLong(p.incursion);
		buf.writeVarInt(p.incursionLeft);
		buf.writeLong(p.greatRift);
		buf.writeLong(p.arena);
	}, buf -> {
		boolean active = buf.readBoolean();
		float fraction = buf.readFloat(), rate = buf.readFloat();
		int stage = buf.readVarInt(), down = buf.readVarInt(), total = buf.readVarInt();
		int n = Math.min(16, buf.readVarInt());
		List<Long> anchors = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			anchors.add(buf.readLong());
		}
		return new DoomClockPayload(active, fraction, rate, stage, down, total, anchors, buf.readVarInt(), buf.readLong(), buf.readBoolean(),
				buf.readVarInt(), buf.readFloat(), buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readLong());
	});

	public static DoomClockPayload off() {
		return new DoomClockPayload(false, 0f, 1f, 0, 0, 0, List.of(), 0, NONE, false, 0, 0f, NONE, 0, NONE, NONE);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
