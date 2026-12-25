package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.suit.flight.SuitFlightPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: where a called suit's parts are on this screen. The server flies them and says where they are ({@link SuitFlightPayload}); this
 * keeps the last few answers and plays them back a moment late, so they move smoothly at any frame rate, and gives each its own tumble
 * after a knock (with the clank and the sparks). Keyed by the wearer's entity id; a flight nobody has reported on for a while is dropped.
 */
public final class SuitFlightClient {
	/** Played back this many ticks late (enough to always have the next answer in hand). */
	private static final double LATE = 1.4;
	private static final int KEEP = 6;
	private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();
	private static int clock;

	private SuitFlightClient() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SuitFlightPayload.TYPE, (p, context) -> context.client().execute(() -> take(p)));
	}

	static void clear() {
		FLIGHTS.clear();
	}

	/** One suit's parts in the air. */
	static final class Flight {
		final int player;
		private final SuitFlightPayload[] last = new SuitFlightPayload[KEEP];
		private int have;
		/** Server time minus this client's own tick count, smoothed. */
		private double offset;
		int seen, born = clock;
		boolean first;
		private final float[] spin = new float[MicroRepeaterSchedule.COUNT], turn = new float[MicroRepeaterSchedule.COUNT],
				turnWas = new float[MicroRepeaterSchedule.COUNT];

		Flight(int player) {
			this.player = player;
		}

		SuitFlightPayload newest() {
			return last[0];
		}

		/** Ticks since this screen first heard of it (a long time if it was already under way). */
		float age(float partial) {
			return (float) (first ? clock + partial - born : 1000);
		}

		boolean waiting() {
			return last[0].waiting();
		}

		private double time(float partial) {
			return clock + partial + offset - LATE;
		}

		/** Where part {@code i} is right now. */
		Vec3 pos(int i, float partial) {
			double t = time(partial);
			SuitFlightPayload b = last[0];
			for (int k = 0; k < have; k++) {
				SuitFlightPayload a = last[k];
				if (a.time() <= t || k == have - 1) {
					if (k == 0 || a.landed(i) || b.landed(i)) {
						return at(a.landed(i) ? b : a, i);
					}
					double f = Mth.clamp((t - a.time()) / Math.max(1, b.time() - a.time()), 0, 1);
					Vec3 u = at(a, i), v = at(b, i);
					return u.distanceToSqr(v) > 40 * 40 ? v : u.lerp(v, f);
				}
				b = a;
			}
			return at(b, i);
		}

		/** Where the wearer stood (their feet) in the same moment. */
		Vec3 wearer(float partial) {
			double t = time(partial);
			SuitFlightPayload b = last[0];
			for (int k = 0; k < have; k++) {
				SuitFlightPayload a = last[k];
				if (a.time() <= t || k == have - 1) {
					double f = k == 0 ? 1 : Mth.clamp((t - a.time()) / Math.max(1, b.time() - a.time()), 0, 1);
					Vec3 u = new Vec3(a.wx(), a.wy(), a.wz()), v = new Vec3(b.wx(), b.wy(), b.wz());
					return u.distanceToSqr(v) > 40 * 40 ? v : u.lerp(v, f);
				}
				b = a;
			}
			return new Vec3(b.wx(), b.wy(), b.wz());
		}

		/** Its way, blocks a tick. */
		Vec3 velocity(int i, float partial) {
			return pos(i, partial).subtract(pos(i, partial - 1f));
		}

		boolean docking(int i) {
			return last[0].docking(i);
		}

		boolean landed(int i) {
			return last[0].landed(i);
		}

		/** The tumble after a knock (radians). */
		float turn(int i, float partial) {
			return Mth.lerp(partial, turnWas[i], turn[i]);
		}

		private static Vec3 at(SuitFlightPayload p, int i) {
			return new Vec3(p.x() + p.xyz()[i * 3], p.y() + p.xyz()[i * 3 + 1], p.z() + p.xyz()[i * 3 + 2]);
		}

		private void add(SuitFlightPayload p) {
			double off = p.time() - (double) clock;
			offset = have == 0 || Math.abs(off - offset) > 4 ? off : offset + (off - offset) * 0.15;
			SuitFlightPayload was = have == 0 ? null : last[0];
			if (was == null) {
				for (int i = 0; i < MicroRepeaterSchedule.COUNT; i++) {
					first |= p.fresh(i); // still coming off the suit
				}
			}
			if (was != null && p.time() <= was.time()) {
				return;
			}
			System.arraycopy(last, 0, last, 1, KEEP - 1);
			last[0] = p;
			have = Math.min(KEEP, have + 1);
			seen = clock;
			if (was != null) {
				for (int i = 0; i < MicroRepeaterSchedule.COUNT; i++) {
					if (!p.landed(i) && p.knocks(i) != was.knocks(i)) {
						knocked(i, at(p, i));
					}
				}
			}
		}

		private void knocked(int i, Vec3 at) {
			ClientLevel level = Minecraft.getInstance().level;
			spin[i] += (i % 2 == 0 ? 1 : -1) * (0.75f + 0.25f * level.random.nextFloat());
			for (int k = 0; k < 7; k++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, level.random.nextGaussian() * 0.25, level.random.nextGaussian() * 0.25,
						level.random.nextGaussian() * 0.25);
			}
			level.playLocalSound(at.x, at.y, at.z, IronManSounds.CLAMP, SoundSource.PLAYERS, i == Part.CHEST.ordinal() ? 0.9f : 0.6f,
					(i == Part.CHEST.ordinal() ? 0.95f : 1.35f) + level.random.nextFloat() * 0.3f, false);
		}

		private void tick() {
			for (int i = 0; i < spin.length; i++) {
				turnWas[i] = turn[i];
				turn[i] += spin[i];
				spin[i] *= 0.9f;
				if (Math.abs(spin[i]) < 0.12f) {
					// righting itself: on to the nearest whole turn
					float home = Math.round(turn[i] / Mth.TWO_PI) * Mth.TWO_PI;
					turn[i] += (home - turn[i]) * 0.2f;
					spin[i] *= 0.7f;
				}
			}
		}
	}

	private static void take(SuitFlightPayload p) {
		if (Minecraft.getInstance().level != null) {
			Flight old = FLIGHTS.get(p.player());
			if (old != null && old.newest().whole() != p.whole()) {
				FLIGHTS.remove(p.player());
			}
			FLIGHTS.computeIfAbsent(p.player(), Flight::new).add(p);
		}
	}

	static void tick() {
		clock++;
		FLIGHTS.values().removeIf(f -> clock - f.seen > 30);
		FLIGHTS.values().forEach(Flight::tick);
	}

	static Flight of(int player) {
		Flight f = FLIGHTS.get(player);
		return f == null || f.newest().whole() ? null : f;
	}

	/** A whole suit on its way to this player, or null. */
	static Flight whole(int player) {
		Flight f = FLIGHTS.get(player);
		return f != null && f.newest().whole() ? f : null;
	}

	/** Suits that come in twelve parts (a whole one is an entity and draws itself). */
	static Iterable<Flight> all() {
		return FLIGHTS.values().stream().filter(f -> !f.newest().whole())::iterator;
	}

	/** How a flat part lies in the air: nose along its way, banked by how much it climbs, plus its tumble. */
	static Quaternionf lie(Flight f, int i, float partial, float restYaw) {
		Vec3 v = f.velocity(i, partial);
		double flat = Math.hypot(v.x, v.z);
		float yaw = flat > 0.04 ? (float) Math.toDegrees(Math.atan2(-v.x, v.z)) : restYaw;
		float pitch = (float) Mth.clamp(flat * 0.55, 0, 1.1);
		Quaternionf q = new Quaternionf().rotationY((float) Math.toRadians(180f - yaw)).rotateZ((float) Math.PI).rotateX(pitch);
		float t = f.turn(i, partial);
		return t == 0f ? q : q.mul(new Quaternionf().rotateAxis(t, axis(i)));
	}

	private static Vector3f axis(int i) {
		double a = i * 1.618;
		return new Vector3f((float) Math.cos(a), 0.6f, (float) Math.sin(a)).normalize();
	}
}
