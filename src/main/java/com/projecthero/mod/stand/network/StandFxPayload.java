package com.projecthero.mod.stand.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.17.2 server -&gt; Stand users only (user: "i dont want so much purple particle effects for star platinums abilities, can you
 * make it vfx instead"): one rendered effect ({@code StandFx}) in place of the old violet dust. {@code (dx, dy, dz)} is a direction
 * (a ring's facing, an uppercut's rise) or, for {@link #BEAM}, the far end; {@code size} scales it.
 */
public record StandFxPayload(int kind, double x, double y, double z, double dx, double dy, double dz, float size) implements CustomPacketPayload {
	/** A fist landing: a bright flash and a thin shockwave ring. */
	public static final int IMPACT = 0;
	/** A heavy blow (finisher, Star Breaker, catch): a bigger flash, two rings and spokes. */
	public static final int BURST = 1;
	/** Star Finger: a glowing line from the point to {@code (dx, dy, dz)}. */
	public static final int BEAM = 2;
	/**
	 * v0.18.2 (user: no ring flowing round you, "just make effects pop out of the player thats the same colour as the stand"): shards
	 * of energy popping out of the body, on a summon, a dismissal (smaller) and a Stand's first awakening. {@code dx} is the main
	 * colour and {@code dz} the second one (RGB); {@code dy} is +1 out / -1 away, or +-(10 + yaw) for a body lying along that yaw.
	 * Sent by {@code Stands.burst}.
	 */
	public static final int AURA = 3;
	/** The Uppercut: a rising streak. */
	public static final int RISE = 4;
	/** The World: a wide ground ring and a fading dome of light. */
	public static final int WORLD = 5;
	/** A flicked ball bearing: a steel ball flying from the point to {@code (dx, dy, dz)}. */
	public static final int BEARING = 6;
	/** v0.18.2 Road Roller Da!: a yellow road roller falling onto the point over {@code size} ticks. */
	public static final int ROAD_ROLLER = 7;
	/** v0.18.2 Mandom's rewind: a pale clock-face ripple (rings and twelve ticks) widening from the point. */
	public static final int CLOCK = 8;
	/** v0.18.2 Tusk Act 3: a spinning dark hole with a gold rim, facing {@code (dx, dy, dz)}. */
	public static final int WORMHOLE = 9;
	/** v0.18.2 Tusk round 3, sent to EVERYONE (real nails, not the Stand): a nail striking (size = Act, +0.5 a heavy one). */
	public static final int NAIL_HIT = 10;
	/** Nail Slash: a crescent of spin along {@code (dx, dy, dz)} (size = Act). */
	public static final int NAIL_SLASH = 11;
	/** The golden rectangle and its spiral unrolling, facing {@code (dx, dy, dz)} (size = Act). */
	public static final int SPIRAL = 12;
	/** Ground Slash: one stretch of the slash running along the ground, from the point to {@code (dx, dy, dz)} further on. Sent to everyone. */
	public static final int GROUND_SLASH = 13;
	/** v0.18.2 Tusk Act 4's own, Stand users only. Golden Ripper: one stretch of the spiral tearing forward (size = blocks gone, +0.5 the later of two). */
	public static final int RIPPER = 14;
	/** Ten Spin: the victim is sent spinning (the point is its feet; size about half its height). */
	public static final int WHIRL = 15;
	/** Dimension Tear: space ripped open, facing {@code (dx, dy, dz)} (+0.5: his arm reaches out of it). */
	public static final int TEAR = 16;
	/** Wormhole Barrage: a hole at the point with his fist coming out of it along {@code (dx, dy, dz)} (size 0 right, 1 left). */
	public static final int FIST_HOLE = 17;
	/** A blow with the golden spin in it: rings and the spiral thrown out along {@code (dx, dy, dz)}. */
	public static final int GOLDEN_HIT = 18;

	public static final CustomPacketPayload.Type<StandFxPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("stand_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, StandFxPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.kind);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		buf.writeDouble(p.dx);
		buf.writeDouble(p.dy);
		buf.writeDouble(p.dz);
		buf.writeFloat(p.size);
	}, buf -> new StandFxPayload(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
			buf.readDouble(), buf.readFloat()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
