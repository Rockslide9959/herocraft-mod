package com.projecthero.mod.incursion.other;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.CityPlanner;
import com.projecthero.mod.city.big.Lot;
import com.projecthero.mod.city.big.Model;
import com.projecthero.mod.city.big.Models;
import com.projecthero.mod.city.big.Terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: one of the Earths that come in an Incursion: an island with a whole City on it, and in the middle of the City the laboratory of the
 * Superior Spider-Man. Every Incursion brings another one ({@code number}), and each lies somewhere else in the same dimension, so nothing that
 * happened on the last one is left. Everything here follows from the number alone.
 */
public final class OtherPlan {
	public static final int SPACING = 8192, SIZE = 600, GROUND = 68, SEA = 62;
	/** The island ends here, and further out than this nobody gets. */
	public static final int SHORE = 420, EDGE = 700;
	/** The roof of the laboratory, from its middle: how far the deck reaches. */
	public static final int DECK_X = 11, DECK_N = 19, DECK_S = 16;
	private static final long SEED = 0x5075AE1L;
	private static final Map<Integer, OtherPlan> PLANS = new ConcurrentHashMap<>();

	public final int number;
	public final CityPlan city;
	public final Lot tower;
	/** The middle of the deck: the block one stands on is one below. */
	public final BlockPos roof;
	/** Where this Earth's visitors arrive, and where its machine has to stand: the middle of a square. */
	public final BlockPos square;
	/** The lift: at the foot of the tower, and on the deck. */
	public final BlockPos liftLow, liftHigh;

	private OtherPlan(int number) {
		this.number = number;
		int cx = number * SPACING;
		city = CityPlanner.create(cx, 0, SEED, SIZE, Terrain.sample((x, z) -> height(x - cx, z), cx, 0, CityPlanner.terrainReach(SIZE)));
		List<Lot> lots = city.lots();
		tower = lots.stream().filter(l -> l.type().endsWith("lab_tower")).findFirst().orElseGet(() -> lots.stream().filter(l -> l.type().endsWith("skyscraper") || l.type().endsWith("tower"))
				.max(Comparator.comparingInt(Lot::floors)).orElse(lots.get(0)));
		int mu = tower.u() + tower.sizeU() / 2, mv = tower.v() + tower.sizeV() / 2;
		roof = new BlockPos(cx + mu, tower.level() + roofOf(tower) + 2, mv);
		Lot plaza = lots.stream().filter(l -> l.type().endsWith("plaza") && l.sizeU() >= 13 && l.sizeV() >= 13).min(Comparator.comparingDouble(l -> away(l, mu, mv))).orElse(null);
		if (plaza == null) {
			plaza = lots.stream().filter(l -> l.type().contains("park") && l.sizeU() >= 15 && l.sizeV() >= 15).min(Comparator.comparingDouble(l -> away(l, mu, mv))).orElse(tower);
		}
		square = new BlockPos(cx + plaza.u() + plaza.sizeU() / 2, plaza.level() + 1, plaza.v() + plaza.sizeV() / 2);
		int w = tower.w() / 2 + 4, front = tower.d() + 1; // on the pavement beside the door
		liftLow = new BlockPos(cx + tower.toU(w, front), tower.level() + 1, tower.toV(w, front));
		liftHigh = roof.offset(-8, 0, 13);
	}

	private static double away(Lot l, int u, int v) {
		return Math.hypot(l.u() + l.sizeU() / 2.0 - u, l.v() + l.sizeV() / 2.0 - v);
	}

	/** The highest level of the building that is still a roof and not a mast: two fifths of its ground are covered. */
	private static int roofOf(Lot l) {
		Model m = Models.of(l);
		for (int y = m.highest(); y > 0; y--) {
			int n = 0;
			for (int x = 0; x < l.w(); x++) {
				for (int z = 0; z < l.d(); z++) {
					var s = m.at(x, y, z, l.facing());
					n += s != null && !s.isAir() ? 1 : 0;
				}
			}
			if (n >= l.w() * l.d() * 0.4) {
				return y;
			}
		}
		return m.highest();
	}

	public static OtherPlan of(int number) {
		return PLANS.computeIfAbsent(number, OtherPlan::new);
	}

	/** Which Earth lies at this x. */
	public static int numberAt(double x) {
		return (int) Math.floor((x + SPACING / 2.0) / SPACING);
	}

	public static void clear() {
		PLANS.clear();
	}

	public int middleX() {
		return number * SPACING;
	}

	/** The natural ground, {@code dx} and {@code dz} from the middle: level under the City, then a beach and the sea floor. */
	public static double height(double dx, double dz) {
		double out = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), Math.hypot(dx, dz) * 0.86);
		double t = Math.max(0, Math.min(1, (out - SHORE + 70) / 150));
		return GROUND - t * t * (3 - 2 * t) * 30 + (out > SIZE / 2.0 + 20 ? Math.sin(dx * 0.05) * Math.cos(dz * 0.043) * 1.6 : 0);
	}

	/** A place on the roof by the scenes' own measure: x to the right, z towards the visitors, from the middle of the deck. */
	public Vec3 onRoof(double x, double y, double z) {
		return new Vec3(roof.getX() + 0.5 + x, roof.getY() + y, roof.getZ() + 0.5 + z);
	}

	/** The foot of the sign over his deck, where he hangs before he answers: the only thing up there a web holds on to. */
	public Vec3 sign() {
		return onRoof(-3.5, 10, -4);
	}

	/** The laboratory, the deck and the square stand; the rest of the City may be fought over. */
	public boolean guarded(BlockPos p) {
		int x = p.getX() - roof.getX(), z = p.getZ() - roof.getZ();
		if (Math.abs(x) <= DECK_X && z >= -DECK_N && z <= DECK_S && p.getY() >= roof.getY() - 3) {
			return true;
		}
		int u = p.getX() - middleX(), v = p.getZ();
		if (u >= tower.u() && v >= tower.v() && u <= tower.maxU() && v <= tower.maxV() && p.getY() >= tower.level()) {
			return true;
		}
		return p.distManhattan(liftLow) < 3 || Math.abs(p.getX() - square.getX()) <= 7 && Math.abs(p.getZ() - square.getZ()) <= 7 && p.getY() < square.getY();
	}
}
