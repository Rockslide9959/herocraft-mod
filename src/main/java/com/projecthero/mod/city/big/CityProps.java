package com.projecthero.mod.city.big;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Everything small that stands in the streets and on the green: lamps, trees, benches, parked cars. */
final class CityProps {
	private CityProps() {
	}

	static void paint(CityPlan p, ChunkCanvas c) {
		green(p, c);
		for (int i = 0; i < p.roads.size(); i++) {
			Road r = p.roads.get(i);
			boolean avenue = r.kind() == Road.Kind.AVENUE;
			if (!c.touches(r.minU() - 3, r.minV() - 3, r.maxU() + 3, r.maxV() + 3)) {
				continue;
			}
			int first = Math.max(r.a0(), (r.alongX() ? c.u0 : c.v0) - 6);
			int last = Math.min(r.a1(), (r.alongX() ? c.u0 : c.v0) + 21);
			for (int a = first; a <= last; a++) {
				int k = Math.floorMod(a - r.a0(), 12);
				for (int side = -1; side <= 1; side += 2) {
					Rng rng = Rng.of(p.seed, 77 + i * 2L + (side > 0 ? 1 : 0), a);
					switch (r.kind()) {
						case AVENUE, STREET -> {
							int edge = avenue ? 5 : 3;
							int u = r.alongX() ? a : r.c() + side * edge;
							int v = r.alongX() ? r.c() + side * edge : a;
							Direction road = r.alongX() ? side > 0 ? Direction.NORTH : Direction.SOUTH : side > 0 ? Direction.WEST : Direction.EAST;
							if (k == (side > 0 ? 2 : 8)) {
								if (pavement(p, u, v, r)) {
									lamp(p, c, u, v, road, avenue);
								}
							} else if (k == (side > 0 ? 8 : 2) && avenue) {
								if (pavement(p, u, v, r) && flat(p, u, v) && !manhole(p, u, v)) {
									tree(p, c, u, v, rng);
								}
							} else if (k == 5 && rng.chance(avenue ? 0.5 : 0.25)) {
								if (pavement(p, u, v, r) && flat(p, u, v) && !manhole(p, u, v)) {
									small(p, c, u, v, road, rng);
								}
							} else if (k == 0 && rng.chance(avenue ? 0.22 : 0.16)) {
								car(p, c, r, a, side, rng);
							}
						}
						case ALLEY -> {
							if (side > 0 && Math.floorMod(a - r.a0(), 9) == 4) {
								int u = r.alongX() ? a : r.c() + 1;
								int v = r.alongX() ? r.c() + 1 : a;
								if (p.surfaceAt(u, v) == CityPlan.ALLEY) {
									int y = top(p, u, v);
									if (rng.chance(0.75)) {
										c.set(u, y + 1, v, Blocks.COBBLESTONE_WALL);
										c.set(u, y + 2, v, Blocks.LANTERN);
									} else {
										c.set(u, y + 1, v, rng.pick(Blocks.BARREL, Blocks.SPRUCE_PLANKS, Blocks.HAY_BLOCK));
										c.set(u, y + 2, v, Blocks.LANTERN);
									}
								}
							}
						}
						case WALK, COUNTRY -> {
							int every = r.kind() == Road.Kind.WALK ? 11 : 13;
							if (side > 0 && Math.floorMod(a - r.a0(), every) == 5) {
								int h = r.kind().half;
								int u = r.alongX() ? a : r.c() + h;
								int v = r.alongX() ? r.c() + h : a;
								byte s = p.surfaceAt(u, v);
								if ((s == CityPlan.WALK || s == CityPlan.COUNTRY) && p.wildness(u, v) < 0.1) {
									int y = drawnTop(c, u, v);
									if (y != Integer.MIN_VALUE) {
										post(c, u, y + 1, v);
									}
								}
							}
						}
					}
				}
			}
		}
	}

	/** The road's surface as it was drawn in this chunk (out in the country it follows the land); MIN_VALUE if there is none. */
	private static int drawnTop(ChunkCanvas c, int u, int v) {
		int a = u - c.u0;
		int b = v - c.v0;
		if ((a & -16) != 0 || (b & -16) != 0) {
			return Integer.MIN_VALUE;
		}
		int y = c.clearAbove[b << 4 | a];
		BlockState s = y == Integer.MAX_VALUE ? null : c.get(u, y, v);
		return s == null || s.isAir() || !s.getFluidState().isEmpty() ? Integer.MIN_VALUE : y;
	}

	private static int top(CityPlan p, int u, int v) {
		return (int) Math.floor(p.groundAt(u, v) + 0.26);
	}

	private static boolean flat(CityPlan p, int u, int v) {
		double g = p.groundAt(u, v);
		return g == Math.floor(g) && p.groundAt(u - 3, v) == g && p.groundAt(u + 3, v) == g && p.groundAt(u, v - 3) == g && p.groundAt(u, v + 3) == g;
	}

	private static boolean manhole(CityPlan p, int u, int v) {
		for (Underground.Spot s : Underground.manholes(p)) {
			if (Math.abs(s.u(5) - u) + Math.abs(s.v(5) - v) < 3) {
				return true;
			}
		}
		return false;
	}

	private static boolean pavement(CityPlan p, int u, int v, Road r) {
		return p.surfaceAt(u, v) == CityPlan.PAVEMENT && p.roadAt(u, v) == r && !manhole(p, u, v);
	}

	static void post(ChunkCanvas c, int u, int y, int v) {
		c.set(u, y, v, Blocks.SPRUCE_LOG);
		c.set(u, y + 1, v, Blocks.SPRUCE_FENCE);
		c.set(u, y + 2, v, Blocks.LANTERN);
	}

	private static void lamp(CityPlan p, ChunkCanvas c, int u, int v, Direction road, boolean big) {
		int y = top(p, u, v) + 1;
		District d = p.districtAt(u, v);
		if (d == District.OLD_TOWN || d == District.HILL || d == District.PARK || !big) {
			c.set(u, y, v, Blocks.POLISHED_BLACKSTONE_WALL);
			c.set(u, y + 1, v, Blocks.DARK_OAK_FENCE);
			c.set(u, y + 2, v, Blocks.DARK_OAK_FENCE);
			c.set(u, y + 3, v, Blocks.LANTERN);
			return;
		}
		c.set(u, y, v, Blocks.POLISHED_BLACKSTONE);
		for (int i = 1; i < 5; i++) {
			c.set(u, y + i, v, Blocks.POLISHED_BLACKSTONE_WALL);
		}
		c.set(u, y + 5, v, Kit.slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
		int a = u + road.getStepX();
		int b = v + road.getStepZ();
		c.set(a, y + 5, b, Kit.slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
		c.set(a, y + 4, b, Kit.hanging(Blocks.LANTERN));
		c.set(u - road.getStepX(), y + 5, v - road.getStepZ(), Kit.slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
	}

	/** A round tree in its square of earth. */
	static void tree(CityPlan p, ChunkCanvas c, int u, int v, Rng rng) {
		int y = greenTop(p, u, v) + 1;
		int kind = rng.below(5);
		Block log = kind == 0 ? Blocks.CHERRY_LOG : kind == 1 ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
		BlockState leaf = Kit.leaves(kind == 0 ? Blocks.CHERRY_LEAVES : kind == 1 ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES);
		int h = rng.range(5, 7);
		for (int yy = h - 3; yy <= h; yy++) {
			int r = yy == h || yy == h - 3 ? 1 : 2;
			for (int a = -r; a <= r; a++) {
				for (int b = -r; b <= r; b++) {
					if (Math.abs(a) + Math.abs(b) < 2 * r || r == 1 && yy < h) {
						c.set(u + a, y + yy, v + b, leaf);
					}
				}
			}
		}
		c.set(u, y - 1, v, Blocks.ROOTED_DIRT);
		c.fill(u, y, v, u, y + h - 1, v, log);
	}

	private static void small(CityPlan p, ChunkCanvas c, int u, int v, Direction road, Rng rng) {
		int y = top(p, u, v) + 1;
		int du = road.getAxis() == Direction.Axis.Z ? 1 : 0;
		int dv = 1 - du;
		switch (rng.below(5)) {
			case 0, 1 -> { // a bench, its back to the traffic
				c.set(u, y, v, Kit.stair(Blocks.SPRUCE_STAIRS, road, false));
				c.set(u + du, y, v + dv, Kit.stair(Blocks.SPRUCE_STAIRS, road, false));
			}
			case 2 -> { // a planter
				c.set(u, y, v, Blocks.STONE_BRICKS);
				c.set(u, y + 1, v, Kit.leaves(rng.chance(0.5) ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
			}
			case 3 -> { // a hydrant
				c.set(u, y, v, Blocks.RED_NETHER_BRICK_WALL);
			}
			default -> { // a letter box
				c.set(u, y, v, Blocks.RED_TERRACOTTA);
				c.set(u, y + 1, v, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
			}
		}
	}

	private static void car(CityPlan p, ChunkCanvas c, Road r, int a, int side, Rng rng) {
		int across = r.kind() == Road.Kind.AVENUE ? 2 : 1;
		int u = r.alongX() ? a : r.c() + side * across;
		int v = r.alongX() ? r.c() + side * across : a;
		for (int i = -4; i <= 4; i++) {
			byte s = p.surfaceAt(r.alongX() ? a + i : u, r.alongX() ? v : a + i);
			if (s != CityPlan.AVENUE && s != CityPlan.STREET && s != CityPlan.LINE || p.water(r.alongX() ? a + i : u, r.alongX() ? v : a + i)) {
				return;
			}
		}
		if (!flat(p, u, v) || !c.touches(u - 4, v - 4, u + 4, v + 4)) {
			return;
		}
		int y = top(p, u, v);
		Direction f = r.alongX() ? side > 0 ? Direction.EAST : Direction.WEST : side > 0 ? Direction.NORTH : Direction.SOUTH;
		if (CityLook.since(CityLook.CARS)) {
			c.car(u, y + 1, v, f.get2DDataValue(), null, 2);
			return;
		}
		Kit k = new Kit(7, 7, 0, 4, rng);
		Works.car(k, 3, 3, f, Works.paint(rng));
		Model m = k.build();
		for (int yy = 1; yy <= 3; yy++) {
			for (int x = 0; x < 7; x++) {
				for (int z = 0; z < 7; z++) {
					BlockState s = m.at(x, yy, z, 0);
					if (s != null && !s.isAir()) {
						c.set(u + x - 3, y + yy, v + z - 3, s);
					}
				}
			}
		}
	}

	private static boolean open(CityPlan p, int u, int v) {
		if (u < -p.half || v < -p.half || u >= p.half || v >= p.half) {
			return false; // (the chunks at the edge reach a little further than the City)
		}
		byte s = p.surfaceAt(u, v);
		return (s == CityPlan.GREEN || s == CityPlan.BANDS || s == CityPlan.FIELD && p.wildness(u, v) == 0) && p.lotAt(u, v) == null && !p.water(u, v);
	}

	private static int greenTop(CityPlan p, int u, int v) {
		return p.surfaceAt(u, v) == CityPlan.FIELD ? CityPainter.fieldTop(p, u, v) : top(p, u, v);
	}

	/** Trees, bushes, flowers and lamps on the grass that belongs to nobody. */
	private static void green(CityPlan p, ChunkCanvas c) {
		for (int gv = Math.floorDiv(c.v0 - 4, 7); gv <= Math.floorDiv(c.v0 + 20, 7); gv++) {
			for (int gu = Math.floorDiv(c.u0 - 4, 7); gu <= Math.floorDiv(c.u0 + 20, 7); gu++) {
				Rng rng = Rng.of(p.seed, 90 + gu * 1024L, gv);
				int u = gu * 7 + rng.range(1, 5);
				int v = gv * 7 + rng.range(1, 5);
				if (!open(p, u, v)) {
					continue;
				}
				boolean room = open(p, u - 2, v) && open(p, u + 2, v) && open(p, u, v - 2) && open(p, u, v + 2);
				int y = greenTop(p, u, v) + 1;
				if (Math.floorMod(gu + gv, 2) == 0) {
					post(c, u, y, v);
				} else if (room && rng.chance(0.8)) {
					tree(p, c, u, v, rng);
				} else {
					c.set(u, y, v, Kit.leaves(rng.chance(0.5) ? Blocks.AZALEA_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES));
				}
			}
		}
		for (int b = 0; b < 16; b++) {
			for (int a = 0; a < 16; a++) {
				int u = c.u0 + a;
				int v = c.v0 + b;
				if (!open(p, u, v)) {
					continue;
				}
				int y = greenTop(p, u, v) + 1;
				long h = Rng.mix(u * 341873128712L ^ v * 132897987541L ^ p.seed) >>> 1;
				BlockState ground = c.get(u, y - 1, v);
				if (h % 100 < 18 && c.get(u, y, v) == null && ground != null && ground.is(Blocks.GRASS_BLOCK)) {
					Block f = h % 100 < 14 ? Blocks.SHORT_GRASS : (h >> 8) % 3 == 0 ? Blocks.POPPY : (h >> 8) % 3 == 1 ? Blocks.DANDELION : Blocks.OXEYE_DAISY;
					c.set(u, y, v, f);
				}
			}
		}
	}
}
