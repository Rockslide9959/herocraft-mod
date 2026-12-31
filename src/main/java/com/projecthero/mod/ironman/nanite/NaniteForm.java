package com.projecthero.mod.ironman.nanite;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the thing a nanotech suit has formed right now, as every viewer is told it (never saved). It grows for {@link
 * #GROW_TICKS} from {@code start}, stands, and flows back over the last {@link #GROW_TICKS} of {@code ticks}; {@code ticks} 0 = until it is
 * taken away. {@code at}: where it reaches (a grapple's hook) or stands (spikes). Shapes: client {@code NaniteFormRenderer}.
 */
public record NaniteForm(int kind, long start, int ticks, Vec3 at) {
	public static final int NONE = 0, BLADE = 1, RAM = 2, GRAPPLE = 3, SPIKES = 4, CLAMPS = 5, SURGE = 6, HAMMERS = 7, ARSENAL = 8, WINGS = 9, CANNONS = 10, LANCE = 11, WHIP = 12,
			LASH = 13, SWARM = 14, WAVE = 15, ENERGY_BLADES = 16, CAGE = 17, FIST = 18, GOD_BEAM = 19, GREATSWORD = 20, ANCHOR = 21, DISC = 22;
	/** v0.18.11 the Mk XVII's seven new arms, its gloves and racks (client {@code NaniteArsenalShapes}). */
	public static final int GLOVES = 23, RACKS = 24, ARM_CANNON = 25, GATLING = 26, SWORD = 27, TASER = 28, SAWS = 29, RAIL = 30, SONIC_ARM = 31;
	/** The Mk XVIII's. */
	public static final int CLAWS = 32, TASERS = 33, GRAB = 34, ELBOW = 35, BIG_HAMMER = 36, TWIN_CANNONS = 37, BIG_SLAM = 47;
	/** The Mk XIX's. */
	public static final int BUSTER_FISTS = 38, GUN_ARM = 39, PULSE_HANDS = 40, LIGHT_LANCE = 41, BOW = 42, TRI_BEAM = 43;
	/** The Mk XX's. */
	public static final int REACTORS = 44, STAR_LANCE = 45;
	/** The Mk XVI's, folded out of its plates. */
	public static final int DISH = 46;
	public static final int GROW_TICKS = 4;
	public static final NaniteForm IDLE = new NaniteForm(NONE, 0L, 0, Vec3.ZERO);

	public static final StreamCodec<RegistryFriendlyByteBuf, NaniteForm> STREAM_CODEC = StreamCodec.of((buf, f) -> {
		buf.writeByte(f.kind);
		if (f.kind != NONE) {
			buf.writeVarLong(f.start);
			buf.writeVarInt(f.ticks);
			FriendlyByteBuf b = buf;
			b.writeVec3(f.at);
		}
	}, buf -> {
		int kind = buf.readByte();
		return kind == NONE ? IDLE : new NaniteForm(kind, buf.readVarLong(), buf.readVarInt(), buf.readVec3());
	});

	public static NaniteForm of(Player p) {
		return p.getAttachedOrElse(ModAttachments.NANITE_FORM, IDLE);
	}

	/** 0 = not there, 1 = fully formed, at {@code now} (game time + partial tick). */
	public float grown(double now) {
		double age = now - start;
		if (kind == NONE || age < 0 || ticks > 0 && age >= ticks) {
			return 0f;
		}
		double in = age / GROW_TICKS, out = ticks > 0 ? (ticks - age) / GROW_TICKS : 1.0;
		return (float) Math.max(0.0, Math.min(1.0, Math.min(in, out)));
	}

	public boolean over(long now) {
		return kind == NONE || ticks > 0 && now >= start + ticks;
	}
}
