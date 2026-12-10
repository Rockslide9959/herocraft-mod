package com.projecthero.mod.stand.data;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 Tusk Act 4's ultimate, Infinite Rotation (user: "tusk flies from the player to the target and grabs them and holds them by the
 * neck and forcing them onto their knees ... throws them into the air and barrage them for 200 punches ... keeps punching them into
 * ground creating a large crater ... one final punch exploding in spin energy"). The scene on its caster ({@code ModAttachments.TUSK_FINALE},
 * synced to everyone, never saved). Everything in it is a pure function of the scene clock, so the server (where the victim is held) and
 * every client (where Tusk, the camera and the effects are drawn) agree tick for tick.
 *
 * @param target entity id of the victim (-1: no scene)
 * @param start  game time the nail landed
 * @param hit    the victim's feet when the nail landed
 * @param anchor where it kneels: the ground under it (or {@code hit} if there is none close)
 * @param from   the caster's feet: where Tusk flies out from
 * @param yaw    the way from the victim towards the caster, degrees ({@link #d})
 * @param height how high the throw goes (feet over {@code anchor})
 * @param width  the victim's width
 * @param tall   the victim's height
 * @param depth  how deep the crater gets (0: no block damage there)
 */
public record TuskFinaleLook(int target, long start, Vec3 hit, Vec3 anchor, Vec3 from, float yaw, float height, float width, float tall, float depth) {
	/** The beats, in ticks from the nail landing. */
	public static final int FLY = 20, KNEEL = 26, THROW = 72, AIR = 86, AIR_END = 186, LAND = 200, GROUND_END = 262, WIND = 264, FINAL = 282, END = 300;
	/** Phases ({@link #phase}). */
	public static final int P_FLY = 0, P_GRAB = 1, P_THROW = 2, P_AIR = 3, P_FALL = 4, P_GROUND = 5, P_WIND = 6, P_FINAL = 7;

	public static final TuskFinaleLook NONE = new TuskFinaleLook(-1, 0L, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 0f, 0f, 0f, 0f, 0f);

	public static final StreamCodec<RegistryFriendlyByteBuf, TuskFinaleLook> STREAM_CODEC = StreamCodec.of((b, l) -> {
		b.writeVarInt(l.target + 1);
		if (l.target >= 0) {
			b.writeVarLong(l.start);
			b.writeVec3(l.hit);
			b.writeVec3(l.anchor);
			b.writeVec3(l.from);
			b.writeFloat(l.yaw);
			b.writeFloat(l.height);
			b.writeFloat(l.width);
			b.writeFloat(l.tall);
			b.writeFloat(l.depth);
		}
	}, b -> {
		int t = b.readVarInt() - 1;
		return t < 0 ? NONE
				: new TuskFinaleLook(t, b.readVarLong(), b.readVec3(), b.readVec3(), b.readVec3(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
						b.readFloat());
	});

	public boolean active() {
		return target >= 0;
	}

	/** Ticks into the scene (-1: none, or a clock from somewhere else). */
	public float age(long now, float partial) {
		float a = now - start + partial;
		return target < 0 || a < 0f || a > END + 40 ? -1f : a;
	}

	public static float ease(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	private static float out(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return 1f - (1f - t) * (1f - t);
	}

	public static int phase(float t) {
		return t < FLY ? P_FLY : t < THROW ? P_GRAB : t < AIR ? P_THROW : t < AIR_END ? P_AIR : t < LAND ? P_FALL : t < WIND ? P_GROUND : t < FINAL ? P_WIND : P_FINAL;
	}

	/** Flat unit vector from the victim towards the caster. */
	public Vec3 d() {
		float r = yaw * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
	}

	/** Flat unit vector to the right of {@link #d}. */
	public Vec3 right() {
		Vec3 d = d();
		return new Vec3(-d.z, 0, d.x);
	}

	/** How deep the crater is at {@code t}. */
	public float sink(float t) {
		if (t < LAND) {
			return 0f;
		}
		float k = 0.75f * ease((t - LAND) / (GROUND_END - LAND)) + 0.25f * ease((t - FINAL) / 3f);
		return depth * k;
	}

	/** The victim's feet at {@code t}. */
	public Vec3 targetFeet(float t) {
		if (t < FLY) {
			return hit.lerp(anchor, ease(t / 8f));
		}
		if (t < THROW) {
			return anchor;
		}
		if (t < AIR) {
			return anchor.add(0, height * out((t - THROW) / (AIR - THROW)), 0);
		}
		if (t < AIR_END) {
			return anchor.add(0, height + 0.9 * (t - AIR) / (AIR_END - AIR) + 0.12 * Mth.sin(t * 1.7f), 0);
		}
		if (t < LAND) {
			float u = (t - AIR_END) / (LAND - AIR_END);
			return anchor.add(0, (height + 0.9) * (1f - u * u), 0);
		}
		return anchor.add(0, -sink(t), 0);
	}

	/** 0: on its feet, 1: on its knees. */
	public float kneel(float t) {
		return t < FLY || t >= AIR ? 0f : ease((t - FLY) / (KNEEL - FLY)) * (1f - ease((t - THROW) / 5f));
	}

	/** 0: upright, 1: flat on its back (the head away from {@link #d}). */
	public float lie(float t) {
		if (t < THROW) {
			return 0f;
		}
		if (t < AIR_END) {
			return 0.3f * ease((t - THROW) / 8f);
		}
		return 0.3f + 0.7f * ease((t - AIR_END) / (LAND - AIR_END));
	}

	/** The middle of the victim's body at {@code t} (its chest, lying down or not). */
	public Vec3 chest(float t) {
		float l = lie(t);
		double up = tall * 0.6 * (1.0 - 0.45 * kneel(t));
		double a = l * Mth.HALF_PI;
		return targetFeet(t).add(d().scale(-Math.sin(a) * up)).add(0, Math.cos(a) * up + 0.2 * l, 0);
	}

	/** The victim's face (where Tusk stares down into it). */
	public Vec3 face(float t) {
		return targetFeet(t).add(0, tall * (0.9 - 0.32 * kneel(t)), 0);
	}

	private Vec3 grabSpot() {
		return anchor.add(d().scale(0.75 + width * 0.5));
	}

	private Vec3 airSpot(float t) {
		return targetFeet(t).add(d().scale(1.05 + width * 0.5)).add(0, tall * 0.55 - 1.0, 0);
	}

	private Vec3 groundSpot(float t) {
		return chest(t).add(right().scale(0.85 + width * 0.3)).add(0, 0.25, 0);
	}

	/** Tusk Act 4's feet at {@code t}. */
	public Vec3 tuskFeet(float t) {
		if (t < FLY) {
			float u = ease(t / FLY);
			Vec3 a = from.add(right().scale(-0.9)), b = grabSpot();
			return a.lerp(b, u).add(0, 1.2 * Mth.sin(u * Mth.PI), 0);
		}
		if (t < THROW) {
			return grabSpot();
		}
		if (t < AIR) {
			float u = (t - THROW) / (AIR - THROW);
			return grabSpot().lerp(airSpot(t), ease((u - 0.2f) / 0.8f));
		}
		if (t < AIR_END) {
			return airSpot(t);
		}
		if (t < LAND) {
			return airSpot(t).lerp(groundSpot(t).add(0, 0.6, 0), ease((t - AIR_END) / (LAND - AIR_END)));
		}
		if (t < GROUND_END) {
			float beat = ((t - LAND) % 4f) / 4f;
			return groundSpot(t).add(0, 0.6 * (1f - ease((t - LAND) / 4f)) + 0.12 * Mth.sin(beat * Mth.PI), 0);
		}
		if (t < FINAL) {
			return groundSpot(t).add(right().scale(0.35 * ease((t - GROUND_END) / 8f))).add(0, 1.3 * ease((t - GROUND_END) / 10f), 0);
		}
		return groundSpot(t).add(right().scale(0.35 * (1f - ease((t - FINAL) / 2f)))).add(0, 1.3 * (1f - ease((t - FINAL) / 2f)), 0);
	}

	/** Where Tusk looks (and punches) at {@code t}. */
	public Vec3 focus(float t) {
		if (t < FLY) {
			return face(FLY);
		}
		if (t < AIR) {
			return face(t);
		}
		return chest(t);
	}

	/** Tusk's facing at {@code t}, degrees (Minecraft yaw). */
	public float tuskYaw(float t) {
		Vec3 to = focus(t).subtract(tuskFeet(t));
		if (to.horizontalDistanceSqr() < 1.0e-4) {
			return yaw + 180f;
		}
		return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
	}

	/** Which punch of the air barrage lands this tick (two a tick, 200 in all), or none: how many land on tick {@code t}. */
	public static int airPunches(int t) {
		return t >= AIR && t < AIR + 100 ? 2 : 0;
	}

	/** A ground punch lands on tick {@code t} (16 of them, every 4 ticks). */
	public static boolean groundPunch(int t) {
		return t >= LAND && t <= LAND + 60 && (t - LAND) % 4 == 0;
	}
}
