package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.city.metro.MetroContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * What runs under the streets: a sewer below every avenue, and two metro lines crossing under the middle of the City.
 * Everything here is worked out from the plan's streets alone.
 */
public final class Underground {
	/** The sewers' walkways lie this far below the street. */
	public static final int SEWER = 12;
	private static final int METRO = 28;
	private static final int DEEPER = 9;
	/** Half the length of a metro station, and how far its walls are from the middle of the line. */
	private static final int STATION = 16;
	private static final int WIDE = 9;

	private static final BlockState AIR = Kit.AIR;

	private Underground() {
	}

	/** The gravel between the rails of one of the two metro lines. */
	static int metroFloor(CityPlan p, boolean alongX) {
		return p.minLevel() - METRO - (alongX ? 0 : DEEPER);
	}

	static int lowest(CityPlan p) {
		return p.minLevel() - 40;
	}

	// ---------------------------------------------------------------- places along the avenues

	/** Something at one spot of an avenue: {@code side} is -1 or 1. */
	record Spot(Road road, int along, int side) {
		int u(int across) {
			return road.alongX() ? along : road.c() + across * side;
		}

		int v(int across) {
			return road.alongX() ? road.c() + across * side : along;
		}
	}

	private static boolean dry(CityPlan p, Road r, int along, int reach) {
		for (int a = along - reach; a <= along + reach; a++) {
			int u = r.alongX() ? a : r.c();
			int v = r.alongX() ? r.c() : a;
			if (a <= r.a0() + 2 || a >= r.a1() - 2 || p.water(u, v) || p.groundAt(u, v) != Math.floor(p.groundAt(u, v))) {
				return false;
			}
		}
		return true;
	}

	/** Manholes with a ladder: two for each district's stretch of each avenue. */
	static List<Spot> manholes(CityPlan p) {
		List<Spot> out = new ArrayList<>();
		for (Road r : p.roads) {
			if (r.kind() != Road.Kind.AVENUE) {
				continue;
			}
			for (int lane : r.alongX() ? p.laneU : p.laneV) {
				if (dry(p, r, lane - 27, 3)) {
					out.add(new Spot(r, lane - 27, 1));
				}
				if (dry(p, r, lane + 31, 3)) {
					out.add(new Spot(r, lane + 31, -1));
				}
			}
		}
		return out;
	}

	/** Side chambers of the sewers, big enough for a hidden base. */
	static List<Spot> chambers(CityPlan p) {
		List<Spot> out = new ArrayList<>();
		for (Road r : p.roads) {
			if (r.kind() != Road.Kind.AVENUE) {
				continue;
			}
			int[] lanes = r.alongX() ? p.laneU : p.laneV;
			for (int i = 0; i < lanes.length; i++) {
				Rng rng = Rng.of(p.seed, 41 + r.c() * 2L + (r.alongX() ? 1 : 0), i);
				int at = lanes[i] + (rng.chance(0.5) ? 1 : -1) * 42;
				int side = rng.chance(0.5) ? 1 : -1;
				if (rng.chance(0.6) && dry(p, r, at, 8)) {
					out.add(new Spot(r, at, side));
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- painting

	static void paint(CityPlan p, ChunkCanvas c) {
		List<Road> avenues = new ArrayList<>();
		for (Road r : p.roads) {
			if (r.kind() == Road.Kind.AVENUE) {
				avenues.add(r);
			}
		}
		for (int pass = 0; pass < 2; pass++) { // all the walls first, then the space inside, so that crossings are open
			for (Road r : avenues) {
				sewer(p, c, r, pass);
			}
		}
		for (Spot s : chambers(p)) {
			chamber(p, c, s);
		}
		for (Spot s : manholes(p)) {
			manhole(p, c, s);
		}
		int m = p.n / 2;
		int f1 = p.minLevel() - METRO;
		int f2 = f1 - DEEPER;
		line(p, c, true, p.laneV[m], p.laneU, f1);
		line(p, c, false, p.laneU[m], p.laneV, f2);
		interchange(p, c, p.laneU[m], p.laneV[m], f1);
	}

	private static BlockState sewerStone(int u, int v, int y) {
		return CityPainter.mix(u, v, 60 + y, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
	}

	/** Height of a sewer's walkway. */
	public static int sewerFloor(CityPlan p, int u, int v) {
		return (int) Math.floor(p.groundAt(u, v)) - SEWER;
	}

	private static void sewer(CityPlan p, ChunkCanvas c, Road r, int pass) {
		boolean x = r.alongX();
		int a0 = Math.max(r.a0() - 1, x ? c.u0 : c.v0);
		int a1 = Math.min(r.a1() + 1, (x ? c.u0 : c.v0) + 15);
		int s0 = (x ? c.v0 : c.u0) - r.c();
		if (s0 > 4 || s0 + 15 < -4) {
			return;
		}
		for (int a = a0; a <= a1; a++) {
			boolean end = a < r.a0() || a > r.a1();
			int f = sewerFloor(p, x ? a : r.c(), x ? r.c() : a);
			for (int s = Math.max(-4, s0); s <= Math.min(4, s0 + 15); s++) {
				int u = x ? a : r.c() + s;
				int v = x ? r.c() + s : a;
				int q = Math.abs(s);
				if (pass == 0) {
					for (int y = f - 2; y <= f + 5; y++) {
						c.set(u, y, v, sewerStone(u, v, y));
					}
				} else if (!end && q <= 3) {
					c.fill(u, f + 1, v, u, q == 3 ? f + 3 : f + 4, v, AIR);
					if (q <= 1) {
						c.set(u, f, v, AIR);
						c.set(u, f - 1, v, Blocks.WATER);
					} else {
						c.set(u, f, v, sewerStone(u, v, 0));
					}
					if (q == 2 && Math.floorMod(a, 9) == (s > 0 ? 0 : 4)) {
						c.set(u, f + 4, v, Kit.hanging(Blocks.LANTERN));
					}
					if (q == 0 && Math.floorMod(a, 18) == 2) { // a plank across
						for (int k = -1; k <= 1; k++) {
							c.set(x ? a : r.c() + k, f, x ? r.c() + k : a, Kit.slab(Blocks.SPRUCE_SLAB, true));
						}
					}
				}
			}
		}
		for (int a = a0; pass == 1 && a <= a1; a++) { // the planks again, whole
			if (Math.floorMod(a, 18) == 2 && a >= r.a0() && a <= r.a1()) {
				int f = sewerFloor(p, x ? a : r.c(), x ? r.c() : a);
				for (int k = -1; k <= 1; k++) {
					c.set(x ? a : r.c() + k, f, x ? r.c() + k : a, Kit.slab(Blocks.SPRUCE_SLAB, true));
				}
			}
		}
	}

	private static void box(ChunkCanvas c, Spot s, int b1, int b2, int s1, int s2, int y1, int y2, BlockState b) {
		Spot q = s;
		int u1 = q.road().alongX() ? q.along() + b1 : q.u(s1);
		int u2 = q.road().alongX() ? q.along() + b2 : q.u(s2);
		int v1 = q.road().alongX() ? q.v(s1) : q.along() + b1;
		int v2 = q.road().alongX() ? q.v(s2) : q.along() + b2;
		c.fill(u1, y1, v1, u2, y2, v2, b);
	}

	/** The direction from the middle of the avenue out to this side. */
	private static Direction out(Spot s) {
		return s.road().alongX() ? s.side() > 0 ? Direction.SOUTH : Direction.NORTH : s.side() > 0 ? Direction.EAST : Direction.WEST;
	}

	private static void chamber(CityPlan p, ChunkCanvas c, Spot s) {
		if (!c.touches(Math.min(s.u(4), s.u(16)) - 8, Math.min(s.v(4), s.v(16)) - 8, Math.max(s.u(4), s.u(16)) + 8, Math.max(s.v(4), s.v(16)) + 8)) {
			return;
		}
		int f = sewerFloor(p, s.u(0), s.v(0));
		box(c, s, -6, 6, 4, 15, f - 1, f + 5, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
		box(c, s, -5, 5, 5, 14, f + 1, f + 4, AIR);
		box(c, s, 0, 1, 4, 4, f + 1, f + 2, AIR);
		box(c, s, -4, -4, 13, 14, f + 1, f + 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
		box(c, s, -5, -5, 14, 14, f + 1, f + 2, Blocks.SPRUCE_PLANKS.defaultBlockState());
		box(c, s, 4, 5, 14, 14, f + 1, f + 1, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
		for (int[] l : new int[][] {{-3, 7}, {3, 12}}) {
			box(c, s, l[0], l[0], l[1], l[1], f + 4, f + 4, Kit.hanging(Blocks.LANTERN));
		}
		c.spot(Model.Mark.BASE_SEWER, s.u(9), f + 1, s.v(9), -1);
	}

	private static void manhole(CityPlan p, ChunkCanvas c, Spot s) {
		int u = s.u(5);
		int v = s.v(5);
		if (!c.touches(Math.min(u, s.u(4)), Math.min(v, s.v(4)), Math.max(u, s.u(4)), Math.max(v, s.v(4)))) {
			return;
		}
		int f = sewerFloor(p, s.u(0), s.v(0));
		int g = (int) Math.floor(p.groundAt(u, v));
		c.fill(s.u(4), f + 1, s.v(4), s.u(4), f + 2, s.v(4), AIR);
		Direction in = out(s).getOpposite();
		for (int y = f + 1; y < g; y++) {
			c.set(u, y, v, Kit.facing(Blocks.LADDER, in));
		}
		c.set(u, f, v, Blocks.STONE_BRICKS);
		c.set(u, g, v, Kit.trap(Blocks.DARK_OAK_TRAPDOOR, in, true, false));
	}

	// ---------------------------------------------------------------- metro

	/** Draws in the line's own directions: {@code a} along it, {@code s} across. */
	private record Rail(ChunkCanvas c, boolean x, int mid) {
		void fill(int a1, int s1, int y1, int a2, int s2, int y2, BlockState b) {
			c.fill(x ? a1 : mid + s1, y1, x ? mid + s1 : a1, x ? a2 : mid + s2, y2, x ? mid + s2 : a2, b);
		}

		void fill(int a1, int s1, int y1, int a2, int s2, int y2, Block b) {
			fill(a1, s1, y1, a2, s2, y2, b.defaultBlockState());
		}

		void set(int a, int s, int y, BlockState b) {
			c.set(x ? a : mid + s, y, x ? mid + s : a, b);
		}

		boolean touches(int a1, int s1, int a2, int s2) {
			return x ? c.touches(a1, mid + s1, a2, mid + s2) : c.touches(mid + s1, a1, mid + s2, a2);
		}
	}

	private static void line(CityPlan p, ChunkCanvas c, boolean x, int mid, int[] stops, int f) {
		Rail r = new Rail(c, x, mid);
		int from = stops[0] - STATION - 12;
		int to = stops[stops.length - 1] + STATION + 12;
		if (!r.touches(from - 1, -14, to + 1, 14)) {
			return;
		}
		r.fill(from - 1, -4, f - 1, to + 1, 4, f + 6, Blocks.STONE_BRICKS);
		r.fill(from, -3, f + 1, to, 3, f + 5, AIR);
		r.fill(from, -3, f, to, 3, f, Blocks.GRAVEL);
		for (int i = 0; i < stops.length; i++) {
			station(p, r, stops[i], f, i + (x ? 0 : 1));
			if (i > 0) { // a forgotten platform between two stops
				int a = (stops[i - 1] + stops[i]) / 2 + 9;
				r.fill(a - 7, 4, f - 1, a + 7, 14, f + 6, Blocks.DEEPSLATE_BRICKS);
				r.fill(a - 6, 4, f + 1, a + 6, 13, f + 5, AIR);
				r.fill(a - 6, 4, f + 1, a + 6, 13, f + 1, Blocks.POLISHED_DEEPSLATE);
				r.fill(a - 6, 5, f + 2, a + 6, 5, f + 4, Blocks.IRON_BARS);
				r.fill(a, 5, f + 2, a + 1, 5, f + 3, AIR);
				r.set(a - 3, 10, f + 5, Kit.hanging(Blocks.LANTERN));
				r.set(a + 4, 8, f + 5, Kit.hanging(Blocks.LANTERN));
				r.fill(a - 6, 13, f + 2, a - 5, 13, f + 2, Blocks.SPRUCE_PLANKS);
				c.spot(Model.Mark.BASE_METRO, x ? a : mid + 9, f + 2, x ? mid + 9 : a, -1);
			}
		}
		RailShape shape = x ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
		int a0 = Math.max(from, x ? c.u0 : c.v0);
		int a1 = Math.min(to, (x ? c.u0 : c.v0) + 15);
		for (int a = a0; a <= a1; a++) {
			boolean trains = CityLook.since(CityLook.TRAINS);
			boolean power = !trains && (Math.floorMod(a, 7) == 0 || a == from || a == to);
			if (power) {
				r.set(a, 2, f, Blocks.REDSTONE_BLOCK.defaultBlockState());
			}
			r.set(a, 2, f + 1, power ? Blocks.POWERED_RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT, shape).setValue(BlockStateProperties.POWERED, true)
					: Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape));
			r.set(a, -2, f, (Math.floorMod(a, 2) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.GRAVEL).defaultBlockState());
			if (trains) {
				r.set(a, 2, f, (Math.floorMod(a, 2) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.GRAVEL).defaultBlockState());
				r.set(a, -2, f + 1, Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape));
			}
			if (Math.floorMod(a, 10) == 5) {
				r.set(a, 0, f + 5, Kit.facing(Blocks.END_ROD, Direction.DOWN));
			}
		}
	}

	/** The middle of the back wall of every forgotten platform of one line, just above its floor, in the world. */
	static List<BlockPos> forgotten(CityPlan p, boolean x) {
		List<BlockPos> out = new ArrayList<>();
		int m = p.n / 2;
		int[] stops = x ? p.laneU : p.laneV;
		int mid = x ? p.laneV[m] : p.laneU[m];
		int f = p.minLevel() - METRO - (x ? 0 : DEEPER);
		for (int i = 1; i < stops.length; i++) {
			int a = (stops[i - 1] + stops[i]) / 2 + 9;
			out.add(new BlockPos(p.cx + (x ? a : mid + 14), f + 2, p.cz + (x ? mid + 14 : a)));
		}
		return out;
	}

	/** A platform where a train stops: at its doors, further back on the platform, and which way the train stands. */
	public record Train(BlockPos aisle, BlockPos platform, Direction along) {
	}

	/** The first platform of every station, in the world. */
	public static List<Train> trains(CityPlan p) {
		List<Train> out = new ArrayList<>();
		int m = p.n / 2;
		int f1 = p.minLevel() - METRO;
		for (int l = 0; l < 2; l++) {
			boolean x = l == 0;
			int[] stops = x ? p.laneU : p.laneV;
			int mid = x ? p.laneV[m] : p.laneU[m];
			int f = x ? f1 : f1 - DEEPER;
			for (int i = 0; i < stops.length; i++) {
				int a = stops[i];
				out.add(new Train(new BlockPos(p.cx + (x ? a + 2 : mid - 5), f + 2, p.cz + (x ? mid - 5 : a + 2)), new BlockPos(p.cx + (x ? a + 2 : mid - 7), f + 2, p.cz + (x ? mid - 7 : a + 2)),
						x ? Direction.EAST : Direction.SOUTH));
			}
		}
		return out;
	}

	private static void station(CityPlan p, Rail r, int at, int f, int n) {
		int a1 = at - STATION;
		int a2 = at + STATION;
		if (!r.touches(a1 - 1, -WIDE - 1, a2 + 1, WIDE + 1)) {
			return;
		}
		Block[] colour = {Blocks.BLUE_CONCRETE, Blocks.RED_CONCRETE, Blocks.LIME_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.CYAN_CONCRETE};
		Block band = colour[Math.floorMod(n * 5 + (r.x ? 0 : 3), colour.length)];
		r.fill(a1 - 1, -WIDE - 1, f - 1, a2 + 1, WIDE + 1, f + 7, Blocks.STONE_BRICKS);
		r.fill(a1, -WIDE - 1, f + 2, a2, WIDE + 1, f + 5, Blocks.WHITE_CONCRETE);
		r.fill(a1, -WIDE - 1, f + 4, a2, WIDE + 1, f + 4, band);
		r.fill(a1, -WIDE, f + 1, a2, WIDE, f + 6, AIR);
		r.fill(a1 - 1, -3, f + 1, a2 + 1, 3, f + 5, AIR);
		r.fill(a1, -3, f, a2, 3, f, Blocks.GRAVEL);
		for (int s = -1; s <= 1; s += 2) {
			r.fill(a1, s * 4, f, a2, s * WIDE, f + 1, Blocks.POLISHED_ANDESITE);
			r.fill(a1, s * 4, f + 1, a2, s * 4, f + 1, Blocks.YELLOW_CONCRETE);
			for (int a = a1 + 4; a <= a2 - 4; a += 8) {
				r.fill(a, s * 6, f + 2, a, s * 6, f + 6, Blocks.QUARTZ_PILLAR);
				r.set(a + 3, s * WIDE, f + 2, Kit.stair(Blocks.SPRUCE_STAIRS, r.x ? s > 0 ? Direction.SOUTH : Direction.NORTH : s > 0 ? Direction.EAST : Direction.WEST, false));
			}
		}
		for (int a = a1 + 2; a <= a2; a += 6) {
			r.fill(a, -5, f + 7, a + 1, -5, f + 7, Blocks.SEA_LANTERN);
			r.fill(a, 5, f + 7, a + 1, 5, f + 7, Blocks.SEA_LANTERN);
		}
		if (CityLook.since(CityLook.TRAINS)) {
			for (int a = a1 + 1; a <= a2 - 1; a += 3) { // a good deal brighter than it was
				for (int s : new int[] {-8, -5, 0, 5, 8}) {
					r.fill(a, s, f + 7, a + 1, s, f + 7, Blocks.SEA_LANTERN);
				}
			}
			fittings(r, at, f);
			return;
		}
		if (Math.floorMod(n, 2) == 0) { // a train stands at the other platform
			int t1 = at - 13;
			int t2 = at + 13;
			r.fill(t1, -3, f + 1, t2, -1, f + 1, Blocks.GRAY_CONCRETE);
			r.fill(t1, -3, f + 2, t2, -1, f + 4, Blocks.WHITE_CONCRETE);
			r.fill(t1, -3, f + 2, t2, -3, f + 2, Blocks.LIGHT_BLUE_CONCRETE);
			r.fill(t1, -1, f + 2, t2, -1, f + 2, Blocks.LIGHT_BLUE_CONCRETE);
			r.fill(t1 + 1, -3, f + 3, t2 - 1, -3, f + 3, Blocks.LIGHT_BLUE_STAINED_GLASS);
			r.fill(t1 + 1, -1, f + 3, t2 - 1, -1, f + 3, Blocks.LIGHT_BLUE_STAINED_GLASS);
			r.fill(t1 + 1, -2, f + 2, t2 - 1, -2, f + 4, AIR);
			r.fill(t1, -3, f + 5, t2, -1, f + 5, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
			r.fill(t1, -2, f + 3, t1, -2, f + 3, Blocks.BLACK_STAINED_GLASS);
			r.fill(t2, -2, f + 3, t2, -2, f + 3, Blocks.BLACK_STAINED_GLASS);
			for (int a = t1 + 4; a <= t2 - 3; a += 6) {
				r.fill(a, -3, f + 2, a + 1, -3, f + 3, AIR);
				r.set(a + 3, -2, f + 5, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}
		r.c.spot(Model.Mark.CART, r.x ? at + 3 : r.mid + 2, f + 1, r.x ? r.mid + 2 : at + 3, -1);
	}

	/** What a station needs for its trains: gates along the platforms (open at both ends, for the tunnel), ticket machines, boards and maps. */
	private static void fittings(Rail r, int at, int f) {
		for (int s = -1; s <= 1; s += 2) {
			Direction out = r.x ? s > 0 ? Direction.SOUTH : Direction.NORTH : s > 0 ? Direction.EAST : Direction.WEST;
			Direction in = out.getOpposite();
			r.fill(at - STATION + 2, s * 4, f + 2, at + STATION - 2, s * 4, f + 2, Kit.facing(MetroContent.GATE, in));
			r.fill(at - STATION, s * 5, f + 1, at + STATION, s * 5, f + 1, Blocks.SMOOTH_STONE);
			for (int a : new int[] {-5, 3}) {
				r.set(at + a, s * WIDE, f + 2, Kit.facing(MetroContent.TICKET_MACHINE, in));
				r.set(at + a, s * WIDE, f + 3, Kit.facing(MetroContent.TICKET_MACHINE, in).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
			}
			for (int a : new int[] {-9, 9}) {
				r.set(at + a, s * 6, f + 5, Kit.facing(MetroContent.BOARD, r.x ? Direction.EAST : Direction.SOUTH));
			}
			for (int a : new int[] {-13, 11}) {
				r.set(at + a, s * WIDE, f + 3, Kit.facing(MetroContent.MAP, in));
			}
		}
	}

	/** Stairs from the upper line's platform down to the lower one, where the two cross. */
	private static void interchange(CityPlan p, ChunkCanvas c, int cu, int cv, int f1) {
		int top = f1 + 1;
		if (!c.touches(cu + 4, cv + 5, cu + 17, cv + 10)) {
			return;
		}
		for (int i = 0; i <= DEEPER; i++) {
			int u = cu + 15 - i;
			int y = top - i;
			for (int v = cv + 7; v <= cv + 8; v++) {
				c.fill(u, y + 1, v, u, Math.min(y + 4, top + 4), v, AIR);
				if (i < DEEPER) {
					c.set(u - 1, y, v, Kit.stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
					if (y - 1 > f1 - DEEPER + 1) {
						c.set(u - 1, y - 1, v, Blocks.STONE_BRICKS);
					}
				}
			}
			if (y > f1 - DEEPER + 6) {
				for (int v : new int[] {cv + 6, cv + 9}) {
					for (int yy = y; yy <= Math.min(y + 4, f1 - 1); yy++) {
						c.set(u, yy, v, Blocks.STONE_BRICKS);
					}
				}
			}
			if (i > 0 && i < 6) {
				c.set(u, top + 1, cv + 6, CityPainter.rail(Blocks.IRON_BARS, false, true, false, true));
			}
		}
	}

	// ---------------------------------------------------------------- the ways down

	/** Where the shaft below a metro pavilion is: its middle, and what it leads to. */
	record Shaft(int u, int v, int facing, int level, boolean alongX, int mid, int stop, int floor) {
	}

	static List<Shaft> ways(CityPlan p) {
		List<Shaft> out = new ArrayList<>();
		int m = p.n / 2;
		for (Lot l : p.lots) {
			if (!l.type().equals("metro_station")) {
				continue;
			}
			int d = p.districtIndex(l.u(), l.v());
			int i = d % p.n;
			int j = d / p.n;
			boolean x = j == m;
			int f = p.minLevel() - METRO - (x ? 0 : DEEPER);
			out.add(new Shaft(l.toU(5, l.d() - 9), l.toV(5, l.d() - 9), l.facing(), l.level(), x, x ? p.laneV[m] : p.laneU[m], x ? p.laneU[i] : p.laneV[j], f + 1));
		}
		return out;
	}

	private static final int[][] CORNER = {{-3, -3}, {2, -3}, {2, 2}, {-3, 2}};
	private static final Direction[] GO = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};

	static void shafts(CityPlan p, ChunkCanvas c) {
		c.pen = ChunkCanvas.BUILDING;
		for (Shaft s : ways(p)) {
			int line = (s.alongX ? s.v : s.u) - s.mid;
			int at = (s.alongX ? s.u : s.v) - s.stop;
			int side = line > 0 ? 1 : -1;
			int reach = Math.max(-STATION + 2, Math.min(STATION - 2, at));
			Rail r = new Rail(c, s.alongX, s.mid);
			// the corridor: from the shaft towards the line, then along it to the platform
			int own = s.stop + at;
			int end = s.stop + reach;
			int row = side * (reach == at ? WIDE : WIDE - 2);
			for (int pass = 0; pass < 2; pass++) {
				int g = pass == 0 ? 2 : 1;
				BlockState b = pass == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : AIR;
				int y1 = pass == 0 ? s.floor : s.floor + 1;
				int y2 = s.floor + (pass == 0 ? 4 : 3);
				if (pass == 0) {
					r.fill(own - g, line, y1, own + g, side * (WIDE + 1), y2, b);
					if (reach != at) {
						int far = s.stop + (at > 0 ? 1 : -1) * (STATION + 1);
						r.fill(own - g, side * (WIDE - 2 - g), y1, own + g, side * (WIDE + 1), y2, b);
						r.fill(far, side * (WIDE - 2 - g), y1, own, side * (WIDE - 2 + g), y2, b);
					}
				} else {
					r.fill(own - g, line, y1, own + g, row, y2, b);
					r.fill(own - 1, line, s.floor, own + 1, row, s.floor, Blocks.POLISHED_ANDESITE);
					if (reach != at) {
						r.fill(end, side * (WIDE - 2 - g), y1, own + (at > 0 ? g : -g), side * (WIDE - 2 + g), y2, b);
						r.fill(end, side * (WIDE - 3), s.floor, own + (at > 0 ? 1 : -1), side * (WIDE - 1), s.floor, Blocks.POLISHED_ANDESITE);
					}
					for (int k = 6; k < Math.abs(line) - 4; k += 6) {
						r.set(own, side * k, s.floor + 4, Blocks.SEA_LANTERN.defaultBlockState());
					}
					if (reach != at) {
						r.set(own, side * (WIDE - 2), s.floor + 4, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			if (!c.touches(s.u - 4, s.v - 4, s.u + 4, s.v + 4)) {
				continue;
			}
			int drop = s.level - s.floor;
			int flights = (drop + 2) / 3;
			int gate = gate(s);
			int start = start(s);
			for (int y = s.floor - 1; y < s.level; y++) {
				for (int a = -4; a <= 4; a++) {
					for (int b = -4; b <= 4; b++) {
						int q = Math.max(Math.abs(a), Math.abs(b));
						if (q == 4 && y > s.floor && y <= s.floor + 3 && facesGate(a, b, gate)) {
							continue;
						}
						c.set(s.u + a, y, s.v + b, q == 4 ? Blocks.WHITE_CONCRETE.defaultBlockState() : y <= s.floor ? Blocks.POLISHED_ANDESITE.defaultBlockState()
								: q <= 1 ? (Math.floorMod(y, 4) == 0 && q == 1 && (a == 0 || b == 0) ? Blocks.SEA_LANTERN : Blocks.BLUE_CONCRETE).defaultBlockState() : AIR);
					}
				}
			}
			for (int a = -3; a <= 3; a++) {
				for (int b = -3; b <= 3; b++) {
					c.set(s.u + a, s.level, s.v + b, Math.max(Math.abs(a), Math.abs(b)) <= 1 ? Blocks.BLUE_CONCRETE.defaultBlockState() : AIR);
				}
			}
			int y = s.floor;
			for (int i = 0; i < flights; i++) {
				int k = Math.floorMod(start + i, 4);
				Direction go = GO[k];
				int steps = i == 0 && drop % 3 != 0 ? drop % 3 : 3;
				for (int n = 0; n < 3; n++) {
					for (int w = 0; w < 2; w++) {
						int a = k == 0 ? n - 1 : k == 2 ? 1 - n : k == 1 ? 2 + w : -3 + w;
						int b = k == 1 ? n - 1 : k == 3 ? 1 - n : k == 0 ? -3 + w : 2 + w;
						int up = n - (3 - steps);
						if (up >= 0) {
							c.set(s.u + a, y + 1 + up, s.v + b, Kit.stair(Blocks.QUARTZ_STAIRS, go, false));
							if (y + up > s.floor) {
								c.set(s.u + a, y + up, s.v + b, Blocks.SMOOTH_QUARTZ);
							}
						}
					}
				}
				y += steps;
				int[] q = CORNER[(k + 1) % 4];
				for (int a = 0; a < 2; a++) {
					for (int b = 0; b < 2; b++) {
						c.set(s.u + q[0] + a, y, s.v + q[1] + b, Blocks.SMOOTH_QUARTZ);
					}
				}
			}
			// a railing where the pavilion's floor ends, open at the landing
			int landing = Math.floorMod(start + flights, 4);
			for (int t = -3; t <= 3; t++) {
				int a = s.facing == 1 ? -3 : s.facing == 3 ? 3 : t;
				int b = s.facing == 0 ? 3 : s.facing == 2 ? -3 : t;
				int[] q = CORNER[landing];
				if (a >= q[0] && a < q[0] + 2 && b >= q[1] && b < q[1] + 2) {
					continue;
				}
				boolean flat = (s.facing & 1) == 0;
				c.set(s.u + a, s.level + 1, s.v + b, CityPainter.rail(Blocks.GLASS_PANE, !flat, flat, !flat, flat));
			}
		}
	}

	/** On which side of the shaft the corridor to the trains begins. */
	private static int gate(Shaft s) {
		int side = (s.alongX ? s.v : s.u) - s.mid > 0 ? 1 : -1;
		Direction out = s.alongX ? side > 0 ? Direction.NORTH : Direction.SOUTH : side > 0 ? Direction.WEST : Direction.EAST;
		return out == Direction.NORTH ? 0 : out == Direction.EAST ? 1 : out == Direction.SOUTH ? 2 : 3;
	}

	/** In which corner the stairs begin at the bottom, so that they end at the pavilion's front. */
	private static int start(Shaft s) {
		int flights = (s.level - s.floor + 2) / 3;
		int[] front = switch (s.facing) {
			case 1 -> new int[] {0, 3};
			case 2 -> new int[] {0, 1};
			case 3 -> new int[] {1, 2};
			default -> new int[] {2, 3};
		};
		int start = Math.floorMod(front[0] - flights, 4);
		return start == gate(s) ? Math.floorMod(front[1] - flights, 4) : start;
	}

	/** The way down into a metro station: the landings from the street to the bottom, then the corridor's beginning; and places to stand along it. */
	record WayDown(List<net.minecraft.core.BlockPos> steps, List<net.minecraft.core.BlockPos> spots) {
	}

	static WayDown wayDown(CityPlan p, Lot l) {
		for (Shaft s : ways(p)) {
			if (s.u != l.toU(5, l.d() - 9) || s.v != l.toV(5, l.d() - 9)) {
				continue;
			}
			List<net.minecraft.core.BlockPos> up = new ArrayList<>();
			int drop = s.level - s.floor;
			int flights = (drop + 2) / 3;
			int y = s.floor;
			for (int i = 0; i <= flights; i++) {
				int[] q = CORNER[Math.floorMod(start(s) + i, 4)];
				up.add(new net.minecraft.core.BlockPos(p.cx + s.u + (q[0] < 0 ? -3 : 3), y + 1, p.cz + s.v + (q[1] < 0 ? -3 : 3)));
				y += i == 0 && drop % 3 != 0 ? drop % 3 : 3;
			}
			int line = (s.alongX ? s.v : s.u) - s.mid;
			int to = line > 0 ? -1 : 1;
			List<net.minecraft.core.BlockPos> steps = new ArrayList<>(up.reversed());
			steps.add(along(p, s, to * 5, 0));
			List<net.minecraft.core.BlockPos> spots = new ArrayList<>();
			int length = Math.max(1, Math.abs(line) - WIDE - 6);
			for (int k = 0; k < 14; k++) {
				spots.add(along(p, s, to * (6 + k * length / 14), k % 3 - 1));
			}
			return new WayDown(steps, spots.stream().distinct().toList());
		}
		return null;
	}

	/** In the corridor, so far from the shaft's middle towards the line. */
	private static net.minecraft.core.BlockPos along(CityPlan p, Shaft s, int far, int aside) {
		return new net.minecraft.core.BlockPos(p.cx + s.u + (s.alongX ? aside : far), s.floor + 1, p.cz + s.v + (s.alongX ? far : aside));
	}

	private static boolean facesGate(int a, int b, int gate) {
		return switch (gate) {
			case 0 -> b == -4 && Math.abs(a) <= 1;
			case 1 -> a == 4 && Math.abs(b) <= 1;
			case 2 -> b == 4 && Math.abs(a) <= 1;
			default -> a == -4 && Math.abs(b) <= 1;
		};
	}
}
