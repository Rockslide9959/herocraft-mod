package com.projecthero.mod.ironman.hulkbuster2;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Hulkbuster V2: a suit-up or suit-down that is running, synced to every watcher. The clip time comes from the world's clock
 * alone, so everybody sees the same moment. {@code rush} = the tick danger came (0 = none): from there it runs {@link #RUSH} times
 * as fast. {@code headroom} = blocks of free space over the feet (pieces fly in under a ceiling).
 */
public record HulkbusterBuild(int kind, long start, long rush, float yaw, boolean air, float headroom) {
	public static final int NONE = 0, UP = 1, DOWN = 2;
	public static final float RUSH = 2.5f;
	/** The suit-down is the same film backwards, a little brisker. */
	public static final float DOWN_SPEED = 1.5f;
	/** The suit-down ends here: every piece is gone, only the pilot is left standing. */
	public static final float DOWN_END = 6f;

	public static final HulkbusterBuild IDLE = new HulkbusterBuild(NONE, 0L, 0L, 0f, false, 0f);

	public static final StreamCodec<RegistryFriendlyByteBuf, HulkbusterBuild> STREAM_CODEC = StreamCodec.of((buf, b) -> {
		buf.writeByte(b.kind);
		buf.writeVarLong(b.start);
		buf.writeVarLong(b.rush);
		buf.writeFloat(b.yaw);
		buf.writeBoolean(b.air);
		buf.writeFloat(b.headroom);
	}, buf -> new HulkbusterBuild(buf.readByte(), buf.readVarLong(), buf.readVarLong(), buf.readFloat(), buf.readBoolean(), buf.readFloat()));

	public static HulkbusterBuild of(Player p) {
		return p.getAttachedOrElse(ModAttachments.HULKBUSTER_2_BUILD, IDLE);
	}

	public boolean active() {
		return kind != NONE;
	}

	public boolean up() {
		return kind == UP;
	}

	public HulkbusterBuild rushed(long now) {
		return rush != 0L ? this : new HulkbusterBuild(kind, start, now, yaw, air, headroom);
	}

	/** The film it plays: on the ground or in the air. */
	public HulkbusterClip clip() {
		return HulkbusterClip.of(air);
	}

	/** The clip time at {@code now} (game time + partial tick), held at its ends. */
	public float clipTime(double now) {
		float t = looseTime(now);
		return up() ? Math.min(clip().length, t) : Math.max(DOWN_END, t);
	}

	/** The same, running on past the ends (dust and sparks outlive the clip). */
	public float looseTime(double now) {
		HulkbusterClip c = clip();
		double e = Math.max(0.0, now - start);
		if (rush != 0L && now > rush) {
			e += (now - Math.max(rush, start)) * (RUSH - 1f);
		}
		double t = e * c.rate;
		return up() ? (float) t : (float) (c.length - t * DOWN_SPEED);
	}

	public boolean over(double now) {
		float t = clipTime(now);
		return up() ? t >= clip().length : t <= DOWN_END;
	}
}
