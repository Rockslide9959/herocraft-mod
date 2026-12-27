package com.projecthero.mod.city.crime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityPlaces;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.syndicate.entity.SyndicateThug;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** City v2 part 6: a crime that knows its way round a City: places in its buildings, and ways through its streets to get away by. */
public abstract class CityCrime extends CrimeEvent {
	private final CrimeType type;
	private final Map<UUID, Way> ways = new HashMap<>();

	private static final class Way {
		List<BlockPos> points;
		int next;
		double nearest = Double.MAX_VALUE;
		int stuck;
		int still;
		double gone;
		BlockPos from;
	}

	protected CityCrime(UUID id, CrimeType type) {
		super(id);
		this.type = type;
	}

	@Override
	public final CrimeType crimeType() {
		return type;
	}

	protected static CrimeConfig.CityCrimes config() {
		return CrimeConfig.city();
	}

	/** A chase leads a long way from where it began: whoever is at its scene is there. */
	@Override
	protected boolean offsitePresent(ServerLevel level) {
		return !nearby(level).isEmpty();
	}

	// ---------------------------------------------------------------- places

	/** Somewhere people work on the ground floor of one of these kinds of building, within {@code reach} blocks and awake; or null. */
	public static CityPlaces.Job workplace(ServerLevel level, BlockPos around, double reach, String... types) {
		CityPlan p = BigCities.at(level, around);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		if (places == null) {
			return null;
		}
		List<CityPlaces.Job> found = new ArrayList<>();
		List<String> wanted = List.of(types);
		for (CityPlaces.Job j : places.jobs) {
			var lot = p.lots().get(j.lot());
			if (wanted.contains(lot.type()) && Math.abs(j.stand().getY() - lot.level()) <= 3 && Math.hypot(j.stand().getX() - around.getX(), j.stand().getZ() - around.getZ()) <= reach
					&& level.isPositionEntityTicking(j.stand())) {
				found.add(j);
			}
		}
		return found.isEmpty() ? null : found.get(level.random.nextInt(found.size()));
	}

	/** Everybody's workplace on the ground floor of the building {@code lot}. */
	public static List<BlockPos> stands(ServerLevel level, BlockPos in, int lot) {
		CityPlan p = BigCities.at(level, in);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		return places == null ? List.of() : places.jobs.stream().filter(j -> j.lot() == lot && Math.abs(j.stand().getY() - p.lots().get(lot).level()) <= 3).map(CityPlaces.Job::stand).distinct().toList();
	}

	/** From a spot in a building out of its door. */
	static List<BlockPos> wayOut(ServerLevel level, BlockPos from) {
		CityPlan p = BigCities.at(level, from);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		return places == null ? List.of() : places.wayOut(from);
	}

	// ---------------------------------------------------------------- getting away

	/** A way along the pavements to somewhere about {@code far} blocks off, or nothing. */
	static List<BlockPos> escape(ServerLevel level, BlockPos from, double far) {
		CityPlan p = BigCities.at(level, from);
		CityPlaces places = p == null ? null : CityPlaces.of(p);
		if (places == null) {
			return List.of();
		}
		var net = places.net;
		int start = net.nearest(from);
		if (start < 0) {
			return List.of();
		}
		for (int i = 0, tries = 0; i < 400 && tries < 4; i++) {
			var n = net.nodes().get(level.random.nextInt(net.nodes().size()));
			double d = Math.hypot(n.pos().getX() - from.getX(), n.pos().getZ() - from.getZ());
			if (n.lot() < 0 && d > far * 0.8 && d < far * 1.15 && Math.abs(n.pos().getY() - from.getY()) < 14) {
				tries++;
				List<BlockPos> way = net.route(start, n.id());
				if (way.size() > 2) {
					return way;
				}
			}
		}
		return List.of();
	}

	/** Gives somebody a way to go; {@link #along} takes them there. */
	protected void send(Mob m, List<BlockPos> points) {
		Way w = new Way();
		w.points = points;
		w.from = m.blockPosition();
		ways.put(m.getUUID(), w);
	}

	protected boolean sent(Mob m) {
		return ways.containsKey(m.getUUID());
	}

	/** One step further on their way. True once they are at its end. */
	protected boolean along(ServerLevel level, Mob m, double speed, double far) {
		Way w = ways.get(m.getUUID());
		if (w == null) {
			send(m, List.of());
			w = ways.get(m.getUUID());
		}
		if (w.points.isEmpty()) { // no map of the streets: straight away from here
			runAway(level, m, speed);
			return horizontalFromVillage(m.position()) >= far;
		}
		if (!level.isPositionEntityTicking(m.blockPosition())) {
			return ++w.still > 20; // nobody is after them any more
		}
		w.still = 0;
		while (w.next < w.points.size()) {
			BlockPos to = w.points.get(w.next);
			double d = Math.hypot(m.getX() - to.getX() - 0.5, m.getZ() - to.getZ() - 0.5);
			if (d < 2.0 && Math.abs(m.getY() - to.getY()) < 2.5) {
				w.next++;
				w.nearest = Double.MAX_VALUE;
				w.stuck = 0;
				continue;
			}
			if (d < w.nearest - 0.4) {
				w.nearest = d;
				w.stuck = 0;
			} else if (++w.stuck > 14) { // seven seconds without getting nearer: over the fence, whatever it is
				if (level.isPositionEntityTicking(to) && CrimeVillages.standable(level, to)) {
					m.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
				}
				w.next++;
				w.nearest = Double.MAX_VALUE;
				w.stuck = 0;
				continue;
			}
			if (m.getNavigation().isDone() || !to.equals(m.getNavigation().getTargetPos()) || w.stuck == 6) {
				m.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, speed);
			}
			return false;
		}
		return true;
	}

	/** How much of their way is still ahead, in blocks. */
	protected double toGo(Mob m) {
		Way w = ways.get(m.getUUID());
		if (w == null || w.points.isEmpty() || w.next >= w.points.size()) {
			return 0;
		}
		double d = Math.sqrt(m.blockPosition().distSqr(w.points.get(w.next)));
		for (int i = w.next; i + 1 < w.points.size(); i++) {
			d += Math.sqrt(w.points.get(i).distSqr(w.points.get(i + 1)));
		}
		return d;
	}

	// ---------------------------------------------------------------- people

	/** One more of them for every further player around. */
	protected int more(ServerLevel level, int n) {
		return n + Math.min(4, Math.max(0, nearby(level).size() - 1));
	}

	protected Mob gunman(ServerLevel level, BlockPos at, SyndicateGunman.Kind kind) {
		return spawnCrook(level, SyndicateEntityTypes.GUNMAN, at, CrimeAI.Role.GUARD, (SyndicateGunman m) -> m.setKind(kind));
	}

	protected Mob thug(ServerLevel level, BlockPos at, CrimeAI.Role role, SyndicateSkin skin) {
		return spawnCrook(level, SyndicateEntityTypes.THUG, at, role, (SyndicateThug m) -> {
			if (skin != null) {
				m.setSkin(skin);
			}
		});
	}

	/** A place to stand close to {@code at}, or {@code at} itself. */
	protected BlockPos by(ServerLevel level, BlockPos at, double min, double max) {
		BlockPos p = CrimeVillages.spotNear(level, at, min, max, level.random);
		return p == null || Math.abs(p.getY() - at.getY()) > 2 ? at : p;
	}

	/** Those with nobody to fight stay close to {@code lead}. */
	protected void cover(ServerLevel level, Iterable<Mob> guards, Mob lead, double speed) {
		for (Mob m : guards) {
			LivingEntity t = m.getTarget();
			if (m != lead && !m.isPassenger() && (t == null || !t.isAlive()) && m.distanceToSqr(lead) > 20) {
				m.getNavigation().moveTo(lead, speed);
			}
		}
	}

	protected static void sound(ServerLevel level, BlockPos at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at, s, SoundSource.HOSTILE, volume, pitch);
	}

	protected static Mob nearest(List<Mob> all, Mob to) {
		return all.stream().filter(m -> m != to).min(Comparator.comparingDouble(m -> m.distanceToSqr(to))).orElse(null);
	}
}
