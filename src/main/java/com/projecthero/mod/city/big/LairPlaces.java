package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.CityLayout.Kind;
import com.projecthero.mod.city.CityLayout.Part;
import com.projecthero.mod.city.CitySavedData;
import com.projecthero.mod.city.lair.LairDesign;
import com.projecthero.mod.city.lair.LairKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** City v2 part 6: where in a big City a hidden base fits, without touching the City's pipes, tunnels and cellars or anything a player built. */
public final class LairPlaces {
	/** Board cell (0, 0, 0) in the world, how it is turned, how far down the hall lies; {@code flat} is the size of a penthouse, or null. */
	public record Site(LairKind kind, int lot, BlockPos zero, int turn, int drop, int[] flat, BlockPos near) {
	}

	private LairPlaces() {
	}

	/** A cell of the board in the world. */
	public static BlockPos world(BlockPos zero, int turn, int x, int y, int z) {
		return zero.offset(new BlockPos(x, y, z).rotate(Model.ROTATION[turn]));
	}

	private static BlockPos zero(BlockPos world, int turn, BlockPos board) {
		return world.subtract(board.rotate(Model.ROTATION[turn]));
	}

	/** A place for a base of this kind in what is loaded, at least {@code away} from every player; or null. At once: see {@link Search}. */
	public static Site find(ServerLevel level, CityPlan p, LairKind kind, List<BlockPos> taken, double away) {
		Search s = new Search(level, p, List.of(kind), taken, away);
		while (!s.step(level, Long.MAX_VALUE / 4)) {
			// (all of it now)
		}
		return s.found;
	}

	/** Looking for a place, a little every tick: there are hundreds to look at, and most of them are full of pipes. */
	public static final class Search {
		private final CityPlan p;
		private final List<LairKind> kinds;
		private final List<BlockPos> taken;
		private final double away;
		private final Random r;
		private final BigCityLayout layout;
		private final java.util.Map<Integer, Model> halls = new java.util.HashMap<>();
		private final List<Site> all = new ArrayList<>();
		private int kind;
		private int lot = -1;
		private int next = -1;
		private int full;
		private int cell = -1;
		/** The place, once {@link #step} says it is done; or null. */
		public Site found;

		public Search(ServerLevel level, CityPlan p, List<LairKind> kinds, List<BlockPos> taken, double away) {
			this.p = p;
			this.kinds = kinds;
			this.taken = taken;
			this.away = away;
			this.r = new Random(level.random.nextLong());
			this.layout = new BigCityLayout(p);
		}

		public CityPlan plan() {
			return p;
		}

		/** Goes on for about this long. True once it is over. */
		public boolean step(ServerLevel level, long nanos) {
			long until = System.nanoTime() + nanos;
			while (kind < kinds.size()) {
				if (next < 0 ? !gather(level, kinds.get(kind), until) : !look(level, until)) {
					return false;
				}
				if (found != null) {
					return true;
				}
				if (next >= 0 && (next >= all.size() || full > 24)) {
					kind++;
					lot = -1;
					next = -1;
					full = 0;
					all.clear();
				}
				if (System.nanoTime() > until) {
					return kind >= kinds.size();
				}
			}
			return true;
		}

		private boolean gather(ServerLevel level, LairKind k, long until) {
			switch (k) {
				case SEWER -> {
					for (Underground.Spot s : Underground.chambers(p)) {
						int f = Underground.sewerFloor(p, s.u(0), s.v(0));
						Direction out = s.road().alongX() ? s.side() > 0 ? Direction.SOUTH : Direction.NORTH : s.side() > 0 ? Direction.EAST : Direction.WEST;
						wall(all, k, p, new BlockPos(p.cx + s.u(15), f + 1, p.cz + s.v(15)), out);
					}
				}
				case METRO -> {
					for (BlockPos b : Underground.forgotten(p, true)) {
						wall(all, k, p, b, Direction.SOUTH);
					}
					for (BlockPos b : Underground.forgotten(p, false)) {
						wall(all, k, p, b, Direction.EAST);
					}
				}
				default -> {
					while (++lot < p.lots.size()) {
						lot(level, p, k, lot, all, r);
						if (System.nanoTime() > until) {
							return false;
						}
					}
				}
			}
			Collections.shuffle(all, r);
			next = 0;
			return true;
		}

		/** One place after the other. False: out of time in the middle of one. */
		private boolean look(ServerLevel level, long until) {
			while (next < all.size() && full <= 24) {
				Site s = all.get(next);
				if (cell < 0) {
					BlockPos m = world(s.zero, s.turn, 12, s.drop, 10);
					if (level.players().stream().anyMatch(q -> !q.isSpectator() && q.blockPosition().distSqr(m) < away * away) || taken.stream().anyMatch(t -> t.distSqr(m) < 90 * 90)
							|| !entrance(level, p, layout, s) || s.flat == null && !fits(level, s, true, Long.MAX_VALUE)) {
						next++;
						if (System.nanoTime() > until) {
							return false;
						}
						continue;
					}
					cell = 0;
				}
				if (s.flat != null || fits(level, s, false, until)) {
					// it took a few ticks: is everything still as it was?
					if (entrance(level, p, layout, s)) {
						found = s;
						return true;
					}
				} else if (cell >= 0) {
					return false;
				} else {
					full++;
				}
				cell = -1;
				next++;
			}
			return true;
		}

		/**
		 * Nothing but the earth where the hall goes, and nobody's things close by? {@code rough}: only a few cells, as most places fail
		 * there. Otherwise from {@link #cell} on, which is -1 afterwards if something is in the way.
		 */
		private boolean fits(ServerLevel level, Site s, boolean rough, long until) {
			CitySavedData data = CitySavedData.get(level);
			Model m = halls.computeIfAbsent(s.kind.ordinal() * 100 + s.drop, k -> LairDesign.hall(s.kind, s.drop, 1).model);
			BlockPos a = LairDesign.anchor(s.kind.door(), s.drop);
			if (rough) {
				for (int y = -2; y <= m.highest() + 1; y += 5) {
					for (int z = -2; z <= LairDesign.DEPTH + 1; z += 4) {
						for (int x = -2; x <= LairDesign.W + 1; x += 3) {
							if (!free(level, data, m, a, s, x, y, z)) {
								return false;
							}
						}
					}
				}
				return true;
			}
			int w = LairDesign.W + 4;
			int d = LairDesign.DEPTH + 4;
			int n = w * d * (m.highest() + 4);
			for (; cell < n; cell++) {
				if (!free(level, data, m, a, s, cell % w - 2, cell / (w * d) - 2, cell / w % d - 2)) {
					cell = -1;
					return false;
				}
				if (cell % 64 == 63 && System.nanoTime() > until) {
					cell++;
					return false;
				}
			}
			return true;
		}

		private boolean free(ServerLevel level, CitySavedData data, Model m, BlockPos a, Site s, int x, int y, int z) {
			boolean mine = m.at(x, y, z, 0) != null;
			boolean way = x >= a.getX() && s.kind.door() || y >= a.getY() && !s.kind.door();
			if (way || !mine && (y < -1 || y > LairDesign.H)) {
				return true;
			}
			BlockPos w = world(s.zero, s.turn, x, y, z);
			if (level.isOutsideBuildHeight(w) || !level.hasChunkAt(w)) {
				return false;
			}
			Part part = layout.at(level, w);
			BlockState now = level.getBlockState(w);
			if (mine && (part != null && part.kind() != Kind.GROUND || !natural(now))) {
				return false;
			}
			return (mine || part != null || natural(now)) && !data.isByHand(p.id(), w);
		}
	}

	/** A door in a wall: {@code b} is the wall's cell above the floor, {@code out} points away from the room it belongs to. */
	private static void wall(List<Site> all, LairKind kind, CityPlan p, BlockPos b, Direction out) {
		int turn = switch (out.getOpposite()) {
			case EAST -> 0;
			case SOUTH -> 1;
			case WEST -> 2;
			default -> 3;
		};
		for (int drop : new int[] {5, 6}) {
			for (int along = -4; along <= 3; along++) {
				BlockPos at = b.relative(out.getClockWise(), along);
				BlockPos zero = zero(at, turn, LairDesign.anchor(true, drop));
				all.add(new Site(kind, -1, zero, turn, drop, null, at.relative(out.getOpposite(), 2)));
			}
		}
	}

	private static void lot(ServerLevel level, CityPlan p, LairKind kind, int i, List<Site> all, Random r) {
		Lot l = p.lots.get(i);
		boolean lab = l.type().equals("lab") || l.type().equals("lab_tower") || l.type().equals("observatory") || l.type().equals("power_plant");
		boolean fits = switch (kind) {
			case WAREHOUSE -> l.type().equals("warehouse") || l.type().equals("factory");
			case CELLAR -> l.type().equals("skyscraper") || l.type().equals("midrise");
			case PENTHOUSE -> l.type().equals("skyscraper");
			default -> lab;
		};
		if (!fits || !level.hasChunkAt(new BlockPos(p.cx + l.u() + l.sizeU() / 2, l.level(), p.cz + l.v() + l.sizeV() / 2))) {
			return;
		}
		Model m = Models.of(l);
		List<Model.Spot> rooms = m.spots(switch (kind) {
			case WAREHOUSE -> Model.Mark.BASE_WAREHOUSE;
			case PENTHOUSE -> Model.Mark.BASE_PENTHOUSE;
			case CELLAR -> Model.Mark.BASE_BASEMENT;
			default -> m.spots(Model.Mark.BASE_BASEMENT).isEmpty() ? Model.Mark.BASE_LAB : Model.Mark.BASE_BASEMENT;
		});
		for (Model.Spot s : rooms) {
			if (kind == LairKind.PENTHOUSE) {
				if (s.sx() >= 15 && s.sz() >= 13) {
					BlockPos zero = CityPlaces.world(p, l, s.x(), s.y() - 1, s.z());
					all.add(new Site(kind, i, zero, l.facing(), 1, new int[] {s.sx(), s.sy(), s.sz()}, street(p, l, zero)));
				}
				continue;
			}
			if (s.y() > 1) {
				continue; // (a laboratory upstairs without a cellar)
			}
			int drop = s.y() == 1 ? 13 : 12;
			for (int x = 1; x < s.sx() - 1; x += 2) {
				for (int z = 1; z < s.sz() - 1; z += 2) {
					int turn = r.nextInt(4);
					BlockPos at = CityPlaces.world(p, l, s.x() + x, s.y() - 1, s.z() + z);
					BlockPos zero = zero(at, turn, LairDesign.anchor(false, drop));
					all.add(new Site(kind, i, zero, turn, drop, null, street(p, l, at)));
				}
			}
		}
	}

	/** In front of the building's door. */
	private static BlockPos street(CityPlan p, Lot l, BlockPos otherwise) {
		List<Model.Spot> d = Models.of(l).spots(Model.Mark.DOOR);
		return d.isEmpty() ? otherwise : CityPlaces.world(p, l, d.get(0).x(), d.get(0).y(), Math.min(l.d() - 1, d.get(0).z() + 2));
	}

	/** Is the floor (or wall) that is to open still the City's own, with room in front of it? */
	private static boolean entrance(ServerLevel level, CityPlan p, BigCityLayout layout, Site s) {
		CitySavedData data = CitySavedData.get(level);
		if (s.flat != null) {
			for (int x = 0; x < s.flat[0]; x++) {
				for (int z = 0; z < s.flat[2]; z++) {
					for (int y = 0; y <= s.flat[1]; y++) {
						BlockPos w = world(s.zero, s.turn, x, y, z);
						if (!level.hasChunkAt(w) || data.isByHand(p.id(), w) || data.isOptedOut(p.id(), w)) {
							return false;
						}
						Part part = layout.at(level, w);
						BlockState now = level.getBlockState(w);
						if (part == null ? !now.isAir() : !now.is(part.state().getBlock())) {
							return false; // damaged, or somebody has moved in
						}
					}
				}
			}
			return true;
		}
		boolean door = s.kind.door();
		BlockPos a = LairDesign.anchor(door, s.drop);
		for (int i = 0; i < (door ? 1 : 4); i++) {
			for (int k = 0; k < 2; k++) {
				for (int h = 0; h < (door ? 2 : 1); h++) {
					BlockPos w = world(s.zero, s.turn, a.getX() + i, a.getY() + h, a.getZ() + k);
					if (!level.hasChunkAt(w)) {
						return false;
					}
					Part part = layout.at(level, w);
					BlockState now = level.getBlockState(w);
					if (part == null || part.kind() != Kind.BUILDING || !now.is(part.state().getBlock()) || now.hasBlockEntity() || !Block.isShapeFullBlock(now.getCollisionShape(level, w))
							|| data.isByHand(p.id(), w) || data.isOptedOut(p.id(), w)) {
						return false;
					}
				}
				for (int h = 1; h <= 2; h++) { // room to stand
					BlockPos w = door ? world(s.zero, s.turn, a.getX() + 1 + h - 1, a.getY(), a.getZ() + k) : world(s.zero, s.turn, a.getX() + i, a.getY() + h, a.getZ() + k);
					if (!level.getBlockState(w).isAir() || layout.at(level, w) != null) {
						return false;
					}
				}
			}
		}
		if (!door) { // and beside the top step
			for (int h = 1; h <= 2; h++) {
				if (!level.getBlockState(world(s.zero, s.turn, 22, s.drop + h, 1)).isAir()) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean natural(BlockState s) {
		return !s.hasBlockEntity() && (CityDamageTracker.airish(s) || CityDamageTracker.isGround(s) || s.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES));
	}
}
