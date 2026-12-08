package com.projecthero.mod.space.mars.city;

import static com.projecthero.mod.space.mars.city.CityHomes.*;
import static com.projecthero.mod.space.mars.city.CityPlan.*;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.CityFolk.Place;
import com.projecthero.mod.space.mars.city.CityFolk.Use;
import com.projecthero.mod.space.mars.city.CityPlan.Box;
import com.projecthero.mod.space.mars.surface.MarsMap;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: the ways down to a city.
 *
 * <pre>
 *   the tomb      on the surface: a round domed ruin with one sealed door
 *   the well      a shaft 25 wide under it, a stair winding down its wall, cages and great chains, a pool at the bottom
 *   the hall      from the well's foot to the Great Seal: murals, chains, drums (all of this is only the warning)
 *   the Seal      behind it the city's look-out (from here on you are taken)
 *   the Underway  off every well at Y -45, behind a small seal: a long patrol tunnel that breaks into the natural caves, with vaults
 * </pre>
 * Under one of the surface's plateaus ({@link MarsMap}) there is no tomb: the same round hall lies inside the rock, and a passage runs out
 * to the plateau's door. A door without a gate below it opens on a vault. The hatches on the plains drop to a vault of their own.
 */
final class CityWays {
	/** The shaft's radius, its stair's width, and the Underway's floor. */
	static final int WELL = 12, STAIR = 4, UNDER = -45;
	/** The floor of the vaults under the hatches. */
	static final int HATCH = -24;
	/** From the cavern's wall to the well's middle. */
	private static final int HALL = 46;

	private CityWays() {
	}

	static void add(CityLayout l, PlanetTerrain terrain) {
		CityPlan p = l.p;
		MarsMap.Spot spot = MarsCities.plateau(terrain, Math.floorDiv(p.cx, MarsCities.CELL), Math.floorDiv(p.cz, MarsCities.CELL));
		boolean under = spot != null && spot.x() == p.cx && spot.z() == p.cz;
		for (int t = 0; t < 4; t++) {
			if (t == 1 || t == 3 && p.style == Style.RIFT) {
				if (under) {
					int out = p.turn + t & 3, x = p.cx + turnX(0, MarsMap.DOOR_DISTANCE, out), z = p.cz + turnZ(0, MarsMap.DOOR_DISTANCE, out);
					long seed = p.random.nextLong();
					p.add(x - 19, z - 19, x + 19, z + 19, c -> {
						door(new Canvas.Frame(c, x, MarsMap.DOOR_Y, z, out));
						vault(p, new Canvas.Frame(c, x + turnX(0, -2, out), MarsMap.DOOR_Y, z + turnZ(0, -2, out), out + 2), seed);
					});
				}
				continue; // three gates; the rift runs through the other two walls
			}
			way(l, terrain, t, t == 0, under);
		}
	}

	private static void way(CityLayout l, PlanetTerrain terrain, int t, boolean grand, boolean under) {
		CityPlan p = l.p;
		int wall = (int) p.radius(turnX(0, 1, t), turnZ(0, 1, t)) + TIERS * LEDGE, dist = wall + HALL, y = p.gateY, turns = p.turn + t & 3;
		int x = p.cx + turnX(0, dist, turns), z = p.cz + turnZ(0, dist, turns);
		int surface = under ? MarsMap.DOOR_Y : terrain.surfaceHeight(x, z);
		boolean open = under || surface < 150 && !MarsCities.reserved(terrain, x, z);
		p.ways.add(new Way(x, z, surface, turns, grand, open));

		int half = grand ? 7 : 4, high = grand ? 17 : 10;
		int seal = wall + 8;
		p.secret.add(box(p, turns, -half, y, wall - 4, half, y + high, seal));
		p.approach.add(box(p, turns, -half, y, seal + 1, half, y + high, dist));
		// the well
		int r = WELL + 2, top = open ? surface : -50;
		double phase = Math.atan2(turnZ(0, 1, turns), turnX(0, 1, turns)) / (2 * Math.PI);
		p.add(x - 21, z - 21, x + 21, z + 21, c -> {
			well(p, c, x, z, y, top, phase);
			if (open) {
				tomb(p, new Canvas.Frame(c, x, surface, z, turns), surface, under);
			}
		});
		if (under) {
			int len = MarsMap.DOOR_DISTANCE - dist;
			p.add(x + turnX(-6, 19, turns), z + turnZ(-6, 19, turns), x + turnX(6, len, turns), z + turnZ(6, len, turns), c -> passage(p, new Canvas.Frame(c, x, surface, z, turns), len));
			p.approach.add(Box.of(x + turnX(-4, 0, turns), surface, z + turnZ(-4, 0, turns), x + turnX(4, len, turns), surface + 9, z + turnZ(4, len, turns)));
		}
		p.approach.add(new Box(x - r, y - 4, z - r, x + r, top + 1, z + r));
		// the hall, from the look-out (z = wall) to the well (z = dist)
		int s = half + 2; // drawn over the well's wall
		p.add(p.cx + turnX(-s, wall - 12, turns), p.cz + turnZ(-s, wall - 12, turns), p.cx + turnX(s, dist - 8, turns), p.cz + turnZ(s, dist - 8, turns),
				c -> hall(p, new Canvas.Frame(c, p.cx, y, p.cz, turns), wall, dist, half, high, grand));
		underway(l, x, z, turns);

		l.live(Job.GATEKEEPER, new Place(at(p, turns, half - 2, y + 1, wall - 3), CityLayout.yaw(180, turns), Use.STAND), null);
		l.live(Job.GUARD, new Place(at(p, turns, -half + 2, y + 1, wall - 3), CityLayout.yaw(180, turns), Use.STAND), null);
		if (grand) {
			for (int side = -1; side <= 1; side += 2) {
				l.live(Job.GUARD, new Place(at(p, turns, side * 12, y + 1, wall - 6), CityLayout.yaw(180, turns), Use.STAND), null);
			}
		}
	}

	private static BlockPos at(CityPlan p, int turns, int u, int y, int v) {
		return new BlockPos(p.cx + turnX(u, v, turns), y, p.cz + turnZ(u, v, turns));
	}

	private static Box box(CityPlan p, int turns, int au, int ay, int av, int bu, int by, int bv) {
		BlockPos a = at(p, turns, au, ay, av), b = at(p, turns, bu, by, bv);
		return new Box(Math.min(a.getX(), b.getX()), ay, Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), by, Math.max(a.getZ(), b.getZ()));
	}

	// ------------------------------------------------------------------ the hall and the Great Seal

	private static void hall(CityPlan p, Canvas.Frame f, int wall, int dist, int half, int high, boolean grand) {
		int seal = wall + 8;
		f.fill(-half - 2, -1, wall - 1, half + 2, high + 2, dist - WELL - 1, BRICKS);
		f.fill(-half, 0, wall - 1, half, 0, dist - WELL, PAVING);
		f.fill(-half, 1, wall - 2, half, high, dist - WELL, AIR);
		f.fill(-1, 0, wall, 1, 0, dist - WELL, POLISHED);
		// a pointed roof
		for (int i = 0; i < half - 1; i++) {
			f.fill(-half + (high - i > 0 ? 0 : 0), high - i, seal + 1, -half + (half - 2 - i), high - i, dist - WELL, BRICKS);
			f.fill(half - (half - 2 - i), high - i, seal + 1, half, high - i, dist - WELL, BRICKS);
		}
		for (int v = seal + 4; v < dist - WELL; v += 5) {
			for (int side = -1; side <= 1; side += 2) {
				f.fill(side * half, 1, v, side * half, high - half + 1, v, PILLAR);
				f.fill(side * (half + 1), 2, v + 1, side * (half + 1), 4, v + 3, CityLandmarks.mural(v / 5 + (side > 0 ? 2 : 0)));
				f.set(side * (half - 1), 1, v, v % 2 == 0 ? DRUM : st(Blocks.SKELETON_SKULL));
			}
			f.fill(-2, high - 4, v, -2, high, v, CHAIN);
			f.fill(2, high - 2, v, 2, high, v, CHAIN);
			f.set(2, high - 3, v, HANGING);
		}
		// the Seal: a wall of it in a lit frame
		int w = grand ? 4 : 2, h = grand ? 10 : 5;
		f.fill(-half, 1, seal, half, high, seal + 2, BRICKS);
		f.fill(-w - 1, 1, seal, w + 1, h + 1, seal + 2, GLYPHS);
		f.fill(-w, 1, seal, w, h, seal + 2, AIR);
		f.fill(-w, 0, seal, w, 0, seal + 2, st(Blocks.POLISHED_BLACKSTONE));
		f.fill(-w, 1, seal + 1, w, h, seal + 1, st(MarsCityBlocks.MARTIAN_SEAL));
		// the gate seen from the city
		for (int side = -1; side <= 1; side += 2) {
			f.fill(side * (half + 1), 1, wall - 2, side * (half + 2), high + 4, wall, PILLAR);
			f.fill(side * (half + 1), high + 5, wall - 2, side * (half + 2), high + 5, wall, HEART);
		}
		f.fill(-half - 2, high + 1, wall - 2, half + 2, high + 3, wall, COPPER);
		f.fill(-half, high + 2, wall - 2, half, high + 2, wall - 2, GLYPHS);
		if (grand) {
			for (int u = -4; u <= 4; u += 4) {
				CityLandmarks.banner(f, u, high + 1, wall - 3, 7, Direction.NORTH);
			}
		}
	}

	// ------------------------------------------------------------------ the well

	private static void well(CityPlan p, Canvas c, int x, int z, int bottom, int top, double phase) {
		for (int dx = -WELL - 2; dx <= WELL + 2; dx++) {
			for (int dz = -WELL - 2; dz <= WELL + 2; dz++) {
				int wx = x + dx, wz = z + dz;
				double d = Math.hypot(dx, dz);
				if (!c.in(wx, wz) || d >= WELL + 2) {
					continue;
				}
				double a = Math.atan2(dz, dx) / (2 * Math.PI) - phase;
				a -= Math.floor(a);
				for (int y = bottom - 5; y <= top; y++) {
					int q = y - bottom;
					if (d >= WELL) {
						double v = p.hash(wx, y, wz);
						c.set(wx, y, wz, Math.floorMod(y, 12) == 0 ? PILLAR : Math.floorMod(y, 12) == 6 && Math.floorMod((int) (a * 48), 6) == 0 ? GLYPHS
								: v < 0.04 && y < -60 ? CityLandmarks.mural(2) : y > -50 && v < 0.2 ? CityHomes.ROCK : BRICKS);
						continue;
					}
					if (q <= 0) {
						c.set(wx, y, wz, d < 6 && q > -4 ? st(Blocks.WATER) : q == 0 ? PAVING : BRICKS);
						continue;
					}
					// the stair: two slabs a block, 64 half steps to a turn and 32 blocks of headroom; it meets the Underway's door
					BlockState s = AIR;
					if (d >= WELL - STAIR) {
						double turn = (y - UNDER) / 32.0 - a;
						turn -= Math.floor(turn);
						if (turn < 1 / 32.0) {
							s = turn < 1 / 64.0 ? BRICKS : st(MarsCityBlocks.ARES_PAVING_SLAB);
							boolean lamp = d < WELL - STAIR + 1 && Math.floorMod(y, 8) == 0 && y < 20;
							if (lamp) {
								c.set(wx, y - 1, wz, HANGING);
							}
						} else if (turn > 31 / 32.0) {
							s = BRICKS;
						}
					}
					if (s == AIR && c.get(wx, y, wz) == HANGING) {
						continue;
					}
					c.set(wx, y, wz, s);
				}
			}
		}
		// great chains down the middle, and cages on them
		for (int k = 0; k < 3; k++) {
			int kx = x + (int) Math.round(5 * Math.cos(k * 2.1 + phase * 6)), kz = z + (int) Math.round(5 * Math.sin(k * 2.1 + phase * 6)), end = bottom + 26 + k * 34;
			c.fill(kx, end, kz, kx, top, kz, CHAIN);
			c.fill(kx - 1, end - 4, kz - 1, kx + 1, end - 1, kz + 1, st(Blocks.IRON_BARS));
			c.fill(kx, end - 3, kz, kx, end - 2, kz, AIR);
			c.fill(kx - 1, end - 4, kz - 1, kx + 1, end - 4, kz + 1, st(Blocks.POLISHED_BLACKSTONE));
			c.set(kx, end - 3, kz, st(Blocks.BONE_BLOCK));
			c.set(kx, end - 2, kz, st(Blocks.SKELETON_SKULL));
		}
	}

	// ------------------------------------------------------------------ the plateau's doors, and the hatches

	/** The seal in a plateau's doorway (the surface draws its front; +z is out). */
	private static void door(Canvas.Frame f) {
		f.fill(-MarsMap.DOOR_HALF, 1, 0, MarsMap.DOOR_HALF, MarsMap.DOOR_HEIGHT, 0, st(MarsCityBlocks.MARTIAN_SEAL));
		f.fill(-4, 0, -2, 4, 10, -1, BRICKS);
		f.fill(-3, 0, -2, 3, 0, -1, PAVING);
		f.fill(-MarsMap.DOOR_HALF, 1, -1, MarsMap.DOOR_HALF, MarsMap.DOOR_HEIGHT, -1, AIR);
	}

	/** From the round hall over the well (z 19) out to the plateau's door (z len). */
	private static void passage(CityPlan p, Canvas.Frame f, int len) {
		f.fill(-5, -1, 19, 5, 11, len - 1, BRICKS);
		f.fill(-4, 0, 19, 4, 0, len - 1, PAVING);
		f.fill(-1, 0, 19, 1, 0, len - 1, POLISHED);
		f.fill(-4, 1, 20, 4, 9, len - 2, AIR);
		f.fill(-2, 1, 19, 2, 5, 19, AIR);
		for (int z = 24; z < len - 3; z += 6) {
			for (int side = -1; side <= 1; side += 2) {
				f.fill(side * 4, 1, z, side * 4, 9, z, PILLAR);
				f.fill(side * 5, 2, z + 2, side * 5, 4, z + 4, CityLandmarks.mural(z / 6 + (side > 0 ? 1 : 0)));
				f.fill(side * 3, 7, z, side * 3, 9, z, CHAIN);
				f.set(side * 3, 6, z, HANGING);
				f.set(side * 4, 1, z + 3, z % 4 == 0 ? DRUM : st(Blocks.SKELETON_SKULL));
			}
		}
		door(new Canvas.Frame(f.c, f.x(0, len), f.oy, f.z(0, len), f.rot.ordinal()));
	}

	/** The room of the vault under a hatch. */
	static Box hatchVault(MarsMap.Shaft s) {
		return new Box(s.x() - 7, HATCH, s.z() + 3, s.x() + 7, HATCH + 9, s.z() + 19);
	}

	/** Under the grate the surface draws: a ladder down to a small landing, and a vault behind a seal. */
	static void hatch(CityPlan p, Canvas c, MarsMap.Shaft s) {
		Canvas.Frame f = new Canvas.Frame(c, s.x(), HATCH, s.z(), 0);
		int top = s.y() - HATCH - 1;
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				boolean skin = Math.max(Math.abs(x), Math.abs(z)) == 2;
				for (int y = 0; y <= (skin ? top - 5 : top); y++) {
					f.set(x, y, z, !skin && y > 0 ? AIR : p.hash(s.x() + x, y, s.z() + z) < 0.2 ? CityHomes.ROCK : y % 12 == 0 ? PILLAR : BRICKS);
				}
			}
		}
		f.fill(0, 1, -1, 0, top, -1, st(Blocks.LADDER).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
		f.fill(1, 8, 1, 1, top, 1, CHAIN);
		for (int y = 6; y < top; y += 14) {
			f.set(-1, y, 1, st(Blocks.SOUL_LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
			f.set(-1, y + 1, 1, CHAIN);
			f.set(-1, y + 2, 1, BRICKS);
		}
		f.set(2, 2, 0, CityLandmarks.mural(2));
		f.set(-2, 2, 0, CityLandmarks.mural(2));
		vault(p, new Canvas.Frame(c, s.x(), HATCH, s.z() + 3, 0), s.x() * 341873128712L + s.z() * 132897987541L);
		f.fill(-1, 1, 2, 1, 4, 2, AIR);
	}

	// ------------------------------------------------------------------ the tomb on the surface

	/** {@code under}: inside a plateau, so nothing is cleared round it and its door has no seal. */
	private static void tomb(CityPlan p, Canvas.Frame f, int surface, boolean under) {
		int r = 17;
		for (int x = -20; x <= 20; x++) {
			for (int z = -20; z <= 20; z++) {
				double d = Math.hypot(x, z), h = p.hash(x + p.cx, 5, z + p.cz);
				if (d >= 20.5) {
					continue;
				}
				// level ground under it
				if (d >= WELL + 2) {
					f.fill(x, -14, z, x, -1, z, CityHomes.ROCK);
					f.set(x, 0, z, h < 0.35 ? st(SpaceBlocks.MARTIAN_SAND) : h < 0.7 ? PAVING : POLISHED);
				} else if (d >= WELL) {
					f.set(x, 0, z, PAVING);
				} else if (d >= WELL - 1) {
					// a parapet, but for where the stair comes up (in this frame the stair turns the same way: both start at the door)
					double a = Math.atan2(-x, z) / (2 * Math.PI), top = (surface - UNDER) / 32.0 - a;
					top -= Math.floor(top);
					f.set(x, 1, z, top < 3 / 32.0 || top > 30 / 32.0 ? AIR : WALL);
				}
				for (int y = 1; y <= 24; y++) {
					if (d < WELL && y == 1 && d >= WELL - 1) {
						continue;
					}
					double dome = y < 7 ? r : Math.sqrt(Math.max(0, r * r - (y - 7) * (y - 7) * 1.5));
					BlockState s = null;
					if (d < dome - 1.6) {
						s = AIR;
					} else if (d < dome) {
						s = y == 6 ? COPPER : y > 6 && h < 0.12 ? st(SpaceBlocks.SCORCHED_ROCK) : y < 6 && Math.floorMod(x + z, 5) == 0 ? PILLAR : y > 14 ? PATINA : BRICKS;
					} else if (y > 1 || d < 19) {
						s = AIR;
					}
					if (s != null && !(s == AIR && d >= dome && (under || y > 9))) {
						f.set(x, y, z, s);
					}
				}
			}
		}
		// where the stair starts, and the door
		f.fill(-3, 1, 15, 3, 6, 19, BRICKS);
		f.fill(-2, 1, 14, 2, 5, 19, AIR);
		f.fill(-3, 0, 13, 3, 0, 20, PAVING);
		f.fill(0, 12, 0, 0, 20, 0, CHAIN);
		f.set(0, 11, 0, HEART);
		if (under) {
			return;
		}
		f.fill(-2, 1, 17, 2, 5, 17, st(MarsCityBlocks.MARTIAN_SEAL));
		f.fill(-3, 6, 19, 3, 6, 19, GLYPHS);
		f.fill(-3, 7, 16, 3, 7, 19, COPPER);
		for (int side = -1; side <= 1; side += 2) {
			f.fill(side * 4, 1, 19, side * 4, 4, 19, CityLandmarks.mural(2));
			f.fill(side * 6, 1, 19, side * 6, 4 + (side > 0 ? 3 : 0), 19, PILLAR);
			f.fill(side * 9, 1, 18, side * 9, 2 + (side < 0 ? 4 : 0), 18, PILLAR);
			f.set(side * 5, 1, 19, DRUM);
			f.set(side * 4, 5, 19, LANTERN);
		}
		f.set(-7, 1, 19, st(Blocks.SKELETON_SKULL));
		f.set(8, 1, 18, st(Blocks.BONE_BLOCK));
	}

	// ------------------------------------------------------------------ the Underway

	private static void underway(CityLayout l, int x, int z, int turns) {
		CityPlan p = l.p;
		int dir = turns, px = x + turnX(0, WELL + 1, dir), pz = z + turnZ(0, WELL + 1, dir);
		int runs = 4 + p.random.nextInt(2);
		for (int i = 0; i < runs; i++) {
			int len = i == 0 ? 34 : 46 + p.random.nextInt(40), ex = px + turnX(0, len, dir), ez = pz + turnZ(0, len, dir);
			int ax = px, az = pz, d = dir;
			boolean first = i == 0;
			p.add(ax + turnX(-4, -3, d), az + turnZ(-4, -3, d), ex + turnX(4, 3, d), ez + turnZ(4, 3, d), c -> tunnel(p, new Canvas.Frame(c, ax, UNDER, az, d), len, first));
			p.secret.add(tube(ax, az, d, first ? 4 : -2, len + 2));
			if (i > 0) {
				// a vault off the middle of the run
				int side = p.random.nextBoolean() ? 1 : -1, mid = len / 2, vx = px + turnX(side * 4, mid, d), vz = pz + turnZ(side * 4, mid, d), vt = d + (side > 0 ? 3 : 1);
				long seed = p.random.nextLong();
				p.add(vx + turnX(-9, -2, vt), vz + turnZ(-9, -2, vt), vx + turnX(9, 18, vt), vz + turnZ(9, 18, vt), c -> vault(p, new Canvas.Frame(c, vx, UNDER, vz, vt), seed));
				int qx = vx + turnX(-7, 0, vt), qz = vz + turnZ(-7, 0, vt), rx = vx + turnX(7, 16, vt), rz = vz + turnZ(7, 16, vt);
				p.secret.add(new Box(Math.min(qx, rx), UNDER, Math.min(qz, rz), Math.max(qx, rx), UNDER + 9, Math.max(qz, rz)));
			}
			px = ex;
			pz = ez;
			// always on outward: left or right, then out again
			dir = dir == turns ? turns + (p.random.nextBoolean() ? 1 : 3) & 3 : turns;
		}
	}

	private static Box tube(int x, int z, int d, int from, int to) {
		int ax = x + turnX(-2, from, d), az = z + turnZ(-2, from, d), bx = x + turnX(2, to, d), bz = z + turnZ(2, to, d);
		return new Box(Math.min(ax, bx), UNDER, Math.min(az, bz), Math.max(ax, bx), UNDER + 5, Math.max(az, bz));
	}

	private static void tunnel(CityPlan p, Canvas.Frame f, int len, boolean first) {
		for (int v = first ? -1 : -2; v <= len + 2; v++) {
			boolean rib = Math.floorMod(v, 7) == 0;
			for (int u = -3; u <= 3; u++) {
				for (int y = 0; y <= 6; y++) {
					boolean skin = Math.abs(u) == 3 || y == 0 || y == 6 || Math.abs(u) == 2 && y == 5;
					int wx = f.x(u, v), wz = f.z(u, v);
					if (!f.c.in(wx, wz)) {
						continue;
					}
					double h = p.hash(wx, y, wz);
					if (!skin) {
						f.set(u, y, v, rib && (Math.abs(u) == 2 || y == 5) ? PILLAR : AIR);
					} else if (f.c.get(wx, UNDER + y, wz) != AIR) { // never wall off the run it turned from
						f.set(u, y, v, y == 0 ? h < 0.3 ? POLISHED : PAVING : Math.abs(u) == 3 && y == 3 && Math.floorMod(v, 14) == 4 ? CityLandmarks.mural(2)
								: h < 0.16 ? CityHomes.ROCK : BRICKS);
					}
				}
			}
			if (Math.floorMod(v, 14) == 7 && v > 0 && v < len) {
				f.set(0, 5, v, HANGING);
			} else if (Math.floorMod(v, 14) == 11 && v < len) {
				f.set(1, 5, v, CHAIN);
				f.set(1, 4, v, CHAIN);
			}
		}
		if (first) {
			f.fill(-3, 1, 3, 3, 5, 3, BRICKS);
			f.fill(-1, 1, 3, 1, 4, 3, st(MarsCityBlocks.MARTIAN_SEAL));
			f.fill(-1, 5, 3, 1, 5, 3, GLYPHS);
		}
	}

	private static void vault(CityPlan p, Canvas.Frame f, long seed) {
		f.fill(-8, -1, 0, 8, 10, 17, BRICKS);
		f.fill(-7, 1, 1, 7, 9, 16, AIR);
		f.fill(-7, 0, 1, 7, 0, 16, PAVING);
		f.fill(-1, 1, -1, 1, 4, 0, AIR);
		f.fill(-1, 1, 0, 1, 4, 0, st(MarsCityBlocks.MARTIAN_SEAL));
		f.fill(-1, 0, -1, 1, 0, 0, PAVING);
		for (int z = 3; z < 16; z += 4) {
			for (int side = -1; side <= 1; side += 2) {
				f.fill(side * 5, 1, z, side * 5, 9, z, PILLAR);
				f.fill(side * 8, 2, z, side * 8, 4, z + 1, CityLandmarks.mural(z / 4 + (side > 0 ? 1 : 0)));
				f.set(side * 4, 9, z, HANGING);
			}
		}
		f.fill(-3, 1, 11, 3, 1, 15, POLISHED);
		f.fill(-1, 2, 13, 1, 2, 15, st(Blocks.GILDED_BLACKSTONE));
		CityStatues.draw(p, f.c, f.x(0, 14), f.oy + 3, f.z(0, 14), 5, f.rot.ordinal() + 2, (int) (seed & 3), true);
		BlockState chest = st(Blocks.CHEST).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
		f.loot(-3, 2, 12, chest, "mars_vault", seed);
		f.loot(3, 2, 12, chest, "mars_vault", seed * 31);
		f.set(-6, 1, 2, DRUM);
		f.set(6, 1, 2, POT);
		f.set(6, 1, 15, POT);
		f.set(-6, 1, 15, BARREL);
	}
}
