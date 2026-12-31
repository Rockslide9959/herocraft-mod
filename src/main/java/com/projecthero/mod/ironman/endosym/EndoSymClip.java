package com.projecthero.mod.ironman.endosym;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII: the living suit flowing onto its wearer ({@code dir} +1) or off them (-1), as every viewer is told it. Nobody is sent a
 * picture: from where it touched them and {@code seed} each viewer works out for itself when which pixel of the skin turns to metal
 * (client {@code EndoFlow}), so all of them see the same. {@code done}: the armour has changed places, only the last ripple is left. {@code virus}:
 * it drives the Extremis out of them.
 */
public record EndoSymClip(int dir, long start, int ticks, boolean done, Touch touch, int seed, boolean virus) {
	/** The rig's numbers for the parts and faces ({@code NanoRig}). */
	public static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
	public static final int R = 0, F = 1, L = 2, B = 3, T = 4, D = 5;

	/** Where it touches the body first: a part, a face of it, and the spot in skin pixels. */
	public record Touch(int part, int face, float u, float v) {
	}

	public static final Touch BACK = new Touch(BODY, B, 4f, 3f);
	public static final EndoSymClip IDLE = new EndoSymClip(0, 0L, 0, true, BACK, 0, false);

	public static final StreamCodec<RegistryFriendlyByteBuf, EndoSymClip> STREAM_CODEC = StreamCodec.of((buf, c) -> {
		buf.writeByte(c.dir + 1 | (c.done ? 4 : 0) | (c.virus ? 8 : 0));
		if (c.dir != 0) {
			buf.writeVarLong(c.start);
			buf.writeVarInt(c.ticks);
			buf.writeByte(c.touch.part << 3 | c.touch.face);
			buf.writeFloat(c.touch.u);
			buf.writeFloat(c.touch.v);
			buf.writeByte(c.seed);
		}
	}, buf -> {
		int b = buf.readByte(), dir = (b & 3) - 1;
		if (dir == 0) {
			return IDLE;
		}
		long start = buf.readVarLong();
		int ticks = buf.readVarInt(), spot = buf.readByte();
		return new EndoSymClip(dir, start, ticks, (b & 4) != 0, new Touch(Mth.clamp(spot >> 3, 0, 5), Mth.clamp(spot & 7, 0, 5), buf.readFloat(), buf.readFloat()), buf.readByte(), (b & 8) != 0);
	});

	public static EndoSymClip of(Player p) {
		return p.getAttachedOrElse(ModAttachments.ENDO_SYM_CLIP, IDLE);
	}

	public boolean running() {
		return dir != 0 && !done;
	}

	/** Spots it can take hold of, with where they are on a standing body (px; x to the wearer's right, y up, z backwards). */
	private record Spot(Touch touch, double x, double y, double z) {
	}

	private static final Spot[] SPOTS = {
			new Spot(new Touch(HEAD, T, 4f, 4f), 0, 32.5, 0), new Spot(BACK, 0, 21, 2.5), new Spot(new Touch(BODY, B, 4f, 8f), 0, 16, 2.5),
			new Spot(new Touch(BODY, F, 4f, 3f), 0, 21, -2.5), new Spot(new Touch(BODY, F, 4f, 8f), 0, 16, -2.5),
			new Spot(new Touch(RARM, R, 2f, 3f), 8.3, 21, 0), new Spot(new Touch(LARM, L, 2f, 3f), -8.3, 21, 0),
			new Spot(new Touch(RARM, D, 2f, 2f), 6.5, 11.5, 0), new Spot(new Touch(LARM, D, 2f, 2f), -6.5, 11.5, 0),
			new Spot(new Touch(RLEG, R, 2f, 5f), 4.3, 7, 0), new Spot(new Touch(LLEG, L, 2f, 5f), -4.3, 7, 0),
			new Spot(new Touch(RLEG, D, 2f, 2f), 2, -.5, 0), new Spot(new Touch(LLEG, D, 2f, 2f), -2, -.5, 0) };

	/** The part of {@code p} nearest to {@code from} (world): that is where it takes hold. */
	public static Touch nearest(Player p, Vec3 from) {
		double yaw = Math.toRadians(p.yBodyRot), k = 16.0 / 0.9375 / Math.max(0.1, p.getScale());
		Vec3 d = from.subtract(p.position()).scale(k);
		double right = -d.x * Math.cos(yaw) - d.z * Math.sin(yaw), back = d.x * Math.sin(yaw) - d.z * Math.cos(yaw), best = Double.MAX_VALUE;
		Touch out = BACK;
		for (Spot s : SPOTS) {
			double a = s.x - right, b = s.y - d.y, c = s.z - back, far = a * a + b * b + c * c;
			if (far < best) {
				best = far;
				out = s.touch;
			}
		}
		return out;
	}

	/** The middle of a body: what comes at them comes at this. */
	public static Vec3 middle(Player p) {
		return p.position().add(0, p.getBbHeight() * 0.62, 0);
	}

	/** Coming at {@code p} from {@code from} (world), where does it take hold: behind the back, in front the chest, beside them that arm, above the head, below the boots. */
	public static Touch facing(Player p, Vec3 from) {
		Vec3 mid = middle(p), way = from.subtract(mid);
		return way.lengthSqr() < 1.0e-4 ? BACK : nearest(p, mid.add(way.normalize().scale(2.0 * p.getScale())));
	}

	/** That spot as a number, for an entity to tell its viewers. */
	static int number(Touch touch) {
		for (int i = 0; i < SPOTS.length; i++) {
			if (SPOTS[i].touch.equals(touch)) {
				return i;
			}
		}
		return 1;
	}

	static Touch touch(int number) {
		return SPOTS[Mth.clamp(number, 0, SPOTS.length - 1)].touch;
	}

	/** Where that spot of {@code p} is in the world right now (standing). */
	public static Vec3 at(Player p, Touch touch) {
		for (Spot s : SPOTS) {
			if (s.touch.equals(touch)) {
				double yaw = Math.toRadians(p.yBodyRot), k = 0.9375 / 16.0 * p.getScale();
				return p.position().add((-s.x * Math.cos(yaw) + s.z * Math.sin(yaw)) * k, s.y * k, (-s.x * Math.sin(yaw) - s.z * Math.cos(yaw)) * k);
			}
		}
		return p.position().add(0, p.getBbHeight() * 0.6, 0);
	}
}
