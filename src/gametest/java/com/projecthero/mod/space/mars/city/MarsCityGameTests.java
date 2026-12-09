package com.projecthero.mod.space.mars.city;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.2: the Martian cities: you can walk in from the surface and everywhere, the forbidden zones are exact, the trades. */
public class MarsCityGameTests implements FabricGameTest {
	private static final byte WALL = 0, OPEN = 1, LOW = 2, WET = 3;

	/** What the generator draws, as something to walk through (anything it leaves alone counts as rock). */
	private static final class Walk {
		final CityPlan p;
		final Map<Long, byte[]> chunks = new HashMap<>();
		final Map<BlockState, Byte> kinds = new IdentityHashMap<>();
		final Map<Long, java.util.BitSet> seen = new HashMap<>();

		Walk(CityPlan p) {
			this.p = p;
		}

		static long key(int x, int z) {
			return (long) (x >> 4) << 32 | (z >> 4) & 0xFFFFFFFFL;
		}

		static int cell(int x, int y, int z) {
			return (y - Canvas.LOW) << 8 | (z & 15) << 4 | x & 15;
		}

		byte at(int x, int y, int z) {
			if (y < Canvas.LOW || y >= Canvas.HIGH) {
				return WALL;
			}
			return chunks.computeIfAbsent(key(x, z), k -> {
				byte[] b = new byte[(Canvas.HIGH - Canvas.LOW) << 8];
				Canvas c = CityPainter.paint(p, x >> 4, z >> 4);
				for (int i = 0; c != null && i < b.length; i++) {
					b[i] = c.b[i] == null ? WALL : kinds.computeIfAbsent(c.b[i], Walk::kind);
				}
				return b;
			})[cell(x, y, z)];
		}

		static byte kind(BlockState s) {
			if (s.is(MarsCityBlocks.MARTIAN_SEAL)) {
				return OPEN;
			}
			if (!s.getFluidState().isEmpty()) {
				return s.getFluidState().is(net.minecraft.tags.FluidTags.WATER) ? WET : WALL;
			}
			var shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			return shape.isEmpty() ? OPEN : shape.max(Direction.Axis.Y) <= 0.6 ? LOW : WALL;
		}

		boolean stand(int x, int y, int z) {
			byte f = at(x, y, z), h = at(x, y + 1, z);
			return f != WALL && (h == OPEN || h == WET) && (f != OPEN || at(x, y - 1, z) == WALL || at(x, y - 1, z) == WET);
		}

		boolean been(BlockPos q) {
			java.util.BitSet s = seen.get(key(q.getX(), q.getZ()));
			return s != null && (s.get(cell(q.getX(), q.getY(), q.getZ())) || s.get(cell(q.getX(), q.getY() - 1, q.getZ())) || s.get(cell(q.getX(), q.getY() + 1, q.getZ())));
		}

		/** Steps and jumps up one block, drops of three at most: what anyone can do without hurting themselves. */
		void from(int x, int y, int z) {
			ArrayDeque<int[]> q = new ArrayDeque<>();
			q.add(new int[] { x, y, z });
			while (!q.isEmpty()) {
				int[] c = q.poll();
				for (Direction d : Direction.Plane.HORIZONTAL) {
					int nx = c[0] + d.getStepX(), nz = c[2] + d.getStepZ();
					for (int ny = c[1] + 1; ny >= c[1] - 3; ny--) {
						if (stand(nx, ny, nz)) {
							if (ny <= c[1] || at(c[0], c[1] + 2, c[2]) == OPEN) {
								java.util.BitSet s = seen.computeIfAbsent(key(nx, nz), k -> new java.util.BitSet());
								int i = cell(nx, ny, nz);
								if (!s.get(i)) {
									s.set(i);
									q.add(new int[] { nx, ny, nz });
								}
							}
							break;
						}
						if (ny <= c[1] && at(nx, ny, nz) == WALL) {
							break;
						}
					}
				}
			}
		}
	}

	private static CityPlan plan(CityPlan.Style style, long seed) {
		return new CityPlan(new PlanetTerrain(PlanetTerrain.Planet.MARS, 4242L + seed), 0, 0, style, 991 * seed + style.ordinal());
	}

	/** A city whose grand way starts in a tomb on open ground. */
	private static CityPlan underTomb(CityPlan.Style style) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, 4243L);
		for (int n = 0; n < 40; n++) {
			CityPlan p = new CityPlan(t, n * 700, 5_000, style, 991 + style.ordinal());
			if (p.ways.get(0).open()) {
				return p;
			}
		}
		throw new net.minecraft.gametest.framework.GameTestAssertException("no open ground for a tomb");
	}

	/** One under a plateau of the surface's. */
	private static CityPlan underPlateau(CityPlan.Style style) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, 4244L);
		var s = t.mars().map().city(style.ordinal());
		return new CityPlan(t, s.x(), s.z(), style, 77 + style.ordinal());
	}

	/** Every plateau has a city right under it, its gates open, cities keep apart, and most others can be walked into too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void marsCitiesLieUnderThePlateaus(GameTestHelper h) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, 909L);
		int open = 0, all = 0;
		for (long i = -4; i < 4; i++) {
			for (long j = -2; j < 2; j++) {
				int[] c = MarsCities.centre(t, i, j);
				h.assertTrue(Math.floorDiv(c[0] - CityPlan.HALF, MarsCities.CELL) == i && Math.floorDiv(c[0] + CityPlan.HALF, MarsCities.CELL) == i
						&& Math.floorDiv(c[1] - CityPlan.HALF, MarsCities.CELL) == j && Math.floorDiv(c[1] + CityPlan.HALF, MarsCities.CELL) == j, "a city lies inside its own cell");
				for (int k = 0; k < 2; k++) {
					int[] o = MarsCities.centre(t, i + k, j + 1 - k);
					h.assertTrue(Math.max(Math.abs(o[0] - c[0]), Math.abs(o[1] - c[1])) > 640, "cities keep apart");
				}
				boolean under = MarsCities.plateau(t, i, j) != null;
				CityPlan p = MarsCities.plan(t, i, j);
				all++;
				open += p.ways.stream().anyMatch(CityPlan.Way::open) ? 1 : 0;
				h.assertTrue(!under || p.ways.stream().allMatch(CityPlan.Way::open), "a plateau's gates are open");
			}
		}
		for (long k = -2; k < 2; k++) {
			var s = t.mars().map().city(k);
			int[] c = MarsCities.centre(t, Math.floorDiv(s.x(), MarsCities.CELL), Math.floorDiv(s.z(), MarsCities.CELL));
			h.assertTrue(c[0] == s.x() && c[1] == s.z(), "a city under plateau " + k);
		}
		com.projecthero.mod.ProjectHeroMod.LOGGER.info("Martian cities with a way in from the surface: {} of {}", open, all);
		h.assertTrue(open * 10 >= all * 8, "cities with a way in " + open + " of " + all);
		h.succeed();
	}

	private static void walk(GameTestHelper h, CityPlan.Style style) {
		for (long seed = 1; seed <= 2; seed++) {
			CityPlan p = seed == 1 ? underTomb(style) : underPlateau(style);
			String what = style + " " + seed;
			Walk w = new Walk(p);
			CityPlan.Way in = p.ways.get(0);
			h.assertTrue(in.open(), what + " has its grand way down");
			w.from(in.x() + CityPlan.turnX(0, in.door(), in.turn()), in.surface() + 1, in.z() + CityPlan.turnZ(0, in.door(), in.turn()));
			for (CityPlan.Way o : p.ways) {
				int back = 30;
				h.assertTrue(w.been(new BlockPos(o.x() - CityPlan.turnX(0, back, o.turn()), p.gateY + 1, o.z() - CityPlan.turnZ(0, back, o.turn()))), what + ": you can walk from the surface to the hall of " + o);
				h.assertTrue(!o.open() || w.been(new BlockPos(o.x() + CityPlan.turnX(0, o.door(), o.turn()), o.surface() + 1, o.z() + CityPlan.turnZ(0, o.door(), o.turn()))), what + ": and out again by " + o);
			}
			long streets = p.walks.stream().filter(w::been).count();
			h.assertTrue(streets > p.walks.size() * 0.93, what + ": streets you can reach " + streets + " of " + p.walks.size());
			for (Job j : Job.values()) {
				h.assertTrue(p.people.stream().anyMatch(r -> r.job() == j), what + " has a " + j);
				long near = p.people.stream().filter(r -> r.job() == j && near(w, r.main().pos())).count();
				h.assertTrue(near > 0, what + ": you can walk up to a " + j);
			}
		}
		h.succeed();
	}

	private static boolean near(Walk w, BlockPos at) {
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
			if (w.been(q)) {
				return true;
			}
		}
		return false;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void marsBowlCityIsWalkable(GameTestHelper h) {
		walk(h, CityPlan.Style.BOWL);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void marsRiftCityIsWalkable(GameTestHelper h) {
		walk(h, CityPlan.Style.RIFT);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void marsSpireCityIsWalkable(GameTestHelper h) {
		walk(h, CityPlan.Style.SPIRE);
	}

	/** Every open spot of the cavern is forbidden; nothing near the surface is. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void marsCityZonesAreExact(GameTestHelper h) {
		for (CityPlan.Style style : CityPlan.Style.values()) {
			CityPlan p = plan(style, 5), again = plan(style, 5);
			h.assertTrue(java.util.Arrays.equals(p.ground, again.ground) && p.people.equals(again.people) && p.ways.equals(again.ways), style + ": the same seed makes the same city");
			for (int cx = -18; cx < 18; cx += 3) {
				for (int cz = -18; cz < 18; cz += 3) {
					Canvas c = CityPainter.paint(p, cx, cz);
					for (int y = MarsDeep.BOTTOM; c != null && y < MarsDeep.TOP; y += 3) {
						for (int i = 0; i < 256; i += 5) {
							BlockState s = c.b[(y - Canvas.LOW) << 8 | i];
							int x = c.x0 + (i & 15), z = c.z0 + (i >> 4), yy = y;
							if (s != null && s.isAir() && !p.cavern(x, y, z, 3)) {
								// homes cut into the cliff and the ways in are covered by the rim, the passages or the warning
								h.assertTrue(p.cavern(x, y, z, 14) || p.secret.stream().anyMatch(b -> b.has(x, yy, z)) || p.approach.stream().anyMatch(b -> b.has(x, yy, z)),
										style + ": open but in no zone " + x + " " + y + " " + z);
							}
						}
					}
				}
			}
			h.assertTrue(p.cavern(0, -150, 0, 3) && !p.cavern(0, CityPlan.ROOF + 12, 0, 3), style + ": the cavern ends at its roof");
			for (CityPlan.Box b : p.secret) {
				h.assertTrue(b.by() <= CityWays.UNDER + 9, style + ": nothing forbidden near the surface " + b);
				h.assertTrue(Math.max(Math.max(Math.abs(b.ax()), Math.abs(b.bx())), Math.max(Math.abs(b.az()), Math.abs(b.bz()))) < MarsCities.REACH, style + ": inside its reach " + b);
			}
		}
		h.succeed();
	}

	/** v0.18.2: deep in every well you are taken, and the grand way's tomb stands open while the others keep their seal. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1000)
	public void marsCityWellsTakeYouDeepDown(GameTestHelper h) {
		CityPlan p = underTomb(CityPlan.Style.BOWL);
		for (CityPlan.Way w : p.ways) {
			int x = w.x() + CityWays.WELL - 2, z = w.z();
			h.assertTrue(p.secret.stream().anyMatch(b -> b.has(x, CityWays.TAKEN_BELOW - 1, z)), "the well of " + w + " is theirs below Y -40");
			h.assertFalse(p.secret.stream().anyMatch(b -> b.has(x, CityWays.TAKEN_BELOW + 1, z)), "but not above it");
			h.assertTrue(p.approach.stream().anyMatch(b -> b.has(x, CityWays.TAKEN_BELOW + 20, z)), "with the drums first");
			if (w.open()) {
				int dx = w.x() + CityPlan.turnX(0, 17, w.turn()), dz = w.z() + CityPlan.turnZ(0, 17, w.turn()), dy = w.surface() + 2;
				Canvas c = CityPainter.paint(p, dx >> 4, dz >> 4);
				BlockState door = c.b[(dy - Canvas.LOW) << 8 | (dz - c.z0) << 4 | (dx - c.x0)];
				h.assertTrue(w.grand() == (door == null || door.isAir()), "the tomb door of " + w + " is " + (w.grand() ? "open" : "sealed") + ": " + door);
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void martianTrades(GameTestHelper h) {
		for (Job j : Job.values()) {
			h.assertTrue(MartianTrades.offers(j).size() >= 4 == j.trades(), j + "'s list");
			for (MerchantOffer o : MartianTrades.offers(j)) {
				h.assertFalse(o.getResult().isEmpty(), j + " sells something real");
				h.assertTrue(o.getBaseCostA().is(SpaceItems.ARES_CRYSTAL) != o.getResult().is(SpaceItems.ARES_CRYSTAL), j + ": crystals on one side");
			}
		}
		h.assertTrue(MartianTrades.discount(10, 1) == 0 && MartianTrades.discount(10, 3) == 2 && MartianTrades.discount(10, 50) == 3 && MartianTrades.discount(1, 50) == 0, "the champion's discount");
		h.succeed();
	}
}
