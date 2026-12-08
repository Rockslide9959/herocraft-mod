package com.projecthero.mod.space.mars.surface;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.2 Mars update: the small things worth finding on the surface, and the outside of what leads down.
 *
 * <p>About every second {@link #CELL}-block square has one: a giant worm's skeleton (dunes), a broken obelisk, a buried cache, a crashed
 * probe or a chained post with claw marks. The plateaus' old gates and the hatches on the plains are drawn here too.
 */
public final class MarsFinds {
	public static final int CELL = 88, REACH = 34;

	/** Draws a find; it may reach {@link #REACH} blocks out. */
	@FunctionalInterface
	public interface Find {
		void build(MarsCanvas canvas, RandomSource random);
	}

	public enum Kind {
		WORM_SKELETON, OBELISK, CACHE, PROBE, CHAINS
	}

	/** One find and where it is. */
	public record Site(Kind kind, int x, int y, int z, long seed) {
	}

	private MarsFinds() {
	}

	/** The find of grid square (i, j), or null. */
	public static Site site(PlanetTerrain t, long i, long j) {
		if (t.hash(i, j, 401) > 0.45) {
			return null;
		}
		int x = (int) ((i + 0.15 + 0.7 * t.hash(i, j, 402)) * CELL), z = (int) ((j + 0.15 + 0.7 * t.hash(i, j, 403)) * CELL);
		PlanetTerrain.Column c = t.column(x, z);
		if (c.fresh < 1 || c.lava || c.path > 0 || c.polar > 0 && c.polar < 1 || t.mars().map().reserved(x, z, 12)) {
			return null;
		}
		double k = t.hash(i, j, 404);
		Kind kind;
		switch (c.variant) {
			case MARS_DUNES -> kind = k < 0.27 ? Kind.WORM_SKELETON : k < 0.42 ? Kind.OBELISK : k < 0.64 ? Kind.CACHE : null;
			case MARS_POLAR -> kind = k < 0.4 ? Kind.PROBE : null;
			case MARS_OLYMPUS -> kind = k < 0.3 ? Kind.CACHE : k < 0.5 ? Kind.CHAINS : null;
			case MARS_CRYSTAL -> kind = k < 0.35 ? Kind.CACHE : k < 0.6 ? Kind.PROBE : k < 0.8 ? Kind.CHAINS : null;
			default -> kind = k < 0.22 ? Kind.OBELISK : k < 0.42 ? Kind.CACHE : k < 0.6 ? Kind.PROBE : k < 0.82 ? Kind.CHAINS : null;
		}
		if (kind == null) {
			return null;
		}
		if (kind != Kind.WORM_SKELETON) {
			// level enough to stand on
			int a = t.surfaceHeight(x + 4, z), b = t.surfaceHeight(x - 4, z), d = t.surfaceHeight(x, z + 4), e = t.surfaceHeight(x, z - 4);
			if (Math.max(Math.max(a, b), Math.max(d, e)) - Math.min(Math.min(a, b), Math.min(d, e)) > 5) {
				return null;
			}
		}
		return new Site(kind, x, c.top(), z, (long) (t.hash(i, j, 405) * Long.MAX_VALUE));
	}

	/** Draws everything that reaches the blocks x0..x1, z0..z1. {@code free}: whether nothing else (a structure) stands at (x, z). */
	public static void build(PlanetTerrain t, int x0, int x1, int z0, int z1, java.util.function.BiPredicate<Integer, Integer> free, MarsCanvas.Sink sink) {
		for (long i = Math.floorDiv(x0 - REACH, CELL); i <= Math.floorDiv(x1 + REACH, CELL); i++) {
			for (long j = Math.floorDiv(z0 - REACH, CELL); j <= Math.floorDiv(z1 + REACH, CELL); j++) {
				Site s = site(t, i, j);
				if (s == null || s.x < x0 - REACH || s.x > x1 + REACH || s.z < z0 - REACH || s.z > z1 + REACH || !free.test(s.x, s.z)) {
					continue;
				}
				RandomSource r = RandomSource.create(s.seed);
				Rotation turn = Rotation.getRandom(r);
				if (s.kind == Kind.CHAINS) {
					// the drag marks (+Z) lead towards the nearest city
					MarsMap.Spot c = t.mars().map().nearestCity(s.x, s.z);
					turn = out(Direction.getNearest(c.x() - s.x, 0, c.z() - s.z));
				}
				find(s.kind).build(new MarsCanvas(t, s.x, s.y, s.z, turn, sink), r);
			}
		}
		MarsMap map = t.mars().map();
		for (long k = MarsMap.cell(x0) - 1; k <= MarsMap.cell(x1) + 1; k++) {
			for (MarsMap.Entrance e : map.entrances(k)) {
				if (e.x() > x0 - 60 && e.x() < x1 + 60 && e.z() > z0 - 60 && e.z() < z1 + 60) {
					door(new MarsCanvas(t, e.x(), e.y(), e.z(), out(e.facing()), sink), RandomSource.create(e.x() * 31L + e.z()));
				}
			}
			for (MarsMap.Shaft s : map.shafts(k)) {
				if (s.x() > x0 - 12 && s.x() < x1 + 12 && s.z() > z0 - 12 && s.z() < z1 + 12) {
					hatch(new MarsCanvas(t, s.x(), s.y(), s.z(), Rotation.NONE, sink), RandomSource.create(s.x() * 31L + s.z()));
				}
			}
		}
	}

	/** Turns a drawing's +Z to {@code d}. */
	private static Rotation out(Direction d) {
		return switch (d) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	private static Find find(Kind kind) {
		return switch (kind) {
			case WORM_SKELETON -> MarsFinds::skeleton;
			case OBELISK -> MarsFinds::obelisk;
			case CACHE -> MarsFinds::cache;
			case PROBE -> MarsFinds::probe;
			case CHAINS -> MarsFinds::chains;
		};
	}

	// ---------------------------------------------------------------- the finds

	private static final String LOOT = "projecthero:chests/space/";

	private static BlockState bone(Direction.Axis axis) {
		return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
	}

	private static BlockState brick(RandomSource r) {
		return (r.nextInt(5) == 0 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : r.nextInt(3) == 0 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS)
				.defaultBlockState();
	}

	/** A giant worm's bones rising out of the sand: ribs in pairs along a bent spine, and the open ring of its jaw. */
	private static void skeleton(MarsCanvas c, RandomSource r) {
		double bend = (r.nextDouble() - 0.5) * 0.9, size = 5.5 + 2 * r.nextDouble();
		int spineY = 0;
		for (int i = -26; i <= 26; i++) {
			int side = (int) Math.round(bend * i * i / 26.0);
			double w = size * Math.min(1, (i + 30) / 14.0);
			if (i % 3 == 0) {
				spineY = c.ground(i, side) - 1;
			}
			c.set(i, spineY, side, bone(Direction.Axis.X));
			if (i % 4 == 0 && i < 22) {
				// a pair of ribs, some snapped short
				for (int s = -1; s <= 1; s += 2) {
					double end = r.nextInt(4) == 0 ? 0.35 + 0.3 * r.nextDouble() : 0.92;
					int px = Integer.MIN_VALUE, py = 0;
					for (double q = 0; q <= end; q += 0.04) {
						int out = side + (int) Math.round(s * w * Math.sin(q * Math.PI * 0.94)), up = spineY + (int) Math.round(w * 0.95 * (1 - Math.cos(q * Math.PI * 0.94)));
						if (out != px || up != py) {
							c.set(i, up, out, bone(Math.abs(q - 0.5) < 0.22 ? Direction.Axis.Y : Direction.Axis.Z));
							px = out;
							py = up;
						}
					}
				}
			}
		}
		// the jaw: a ring of bone with teeth pointing in
		int jz = (int) Math.round(bend * 26);
		double jr = size + 0.6;
		for (int k = 0; k < 64; k++) {
			double a = k / 64.0 * 2 * Math.PI;
			int dz = jz + (int) Math.round(Math.cos(a) * jr), dy = spineY + (int) Math.round(jr * 0.8 + Math.sin(a) * jr);
			c.set(27, dy, dz, bone(Math.abs(Math.cos(a)) > 0.7 ? Direction.Axis.Y : Direction.Axis.Z));
			c.set(28, dy, dz, bone(Direction.Axis.X));
			if (k % 8 == 0) {
				for (double q = 0.5; q <= 2.5; q += 0.5) {
					c.set(28, spineY + (int) Math.round(jr * 0.8 + Math.sin(a) * (jr - q)), jz + (int) Math.round(Math.cos(a) * (jr - q)), Blocks.CALCITE);
				}
			}
		}
	}

	/** A four-sided pillar from before the Martians went below, snapped off, with its top in the sand beside it. */
	private static void obelisk(MarsCanvas c, RandomSource r) {
		int h = 7 + r.nextInt(8);
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				int edge = Math.max(Math.abs(x), Math.abs(z));
				for (int y = -5; y <= (edge == 3 ? 0 : 1); y++) {
					if (y < 0 || edge < 3 || r.nextInt(4) > 0) {
						c.set(x, y, z, brick(r));
					}
				}
			}
		}
		for (int y = 2; y <= h; y++) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					if (y > h - 3 && r.nextInt(4) < y - h + 3) {
						continue; // the broken top
					}
					boolean corner = x != 0 && z != 0;
					c.set(x, y, z, corner ? SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState()
							: x == 0 && z == 0 || y % 4 != 0 ? SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState() : Blocks.CHISELED_RED_SANDSTONE.defaultBlockState());
				}
			}
		}
		// the fallen top, pointing away
		for (int i = 0; i < 8; i++) {
			int x = 6 + i, w = i < 5 ? 1 : 0, g = c.ground(x, 1);
			for (int z = -w; z <= w; z++) {
				for (int y = 0; y <= w; y++) {
					c.set(x, g + y, 1 + z, i == 7 ? Blocks.GOLD_BLOCK.defaultBlockState() : brick(r));
				}
			}
		}
		c.set(2, 2, 2, Blocks.CHAIN);
		c.set(-2, 2, 2, Blocks.SKELETON_SKULL);
	}

	/** A low cairn; the chest is three blocks under it. */
	private static void cache(MarsCanvas c, RandomSource r) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				for (int y = -4; y <= -1; y++) {
					c.set(x, y, z, y == -4 || x != 0 || z != 0 ? brick(r) : y == -3 ? Blocks.AIR.defaultBlockState() : SpaceBlocks.MARTIAN_ROCK.defaultBlockState());
				}
				if (r.nextInt(3) > 0) {
					c.set(x, 0, z, brick(r));
				}
			}
		}
		c.loot(0, -3, 0, Blocks.CHEST.defaultBlockState(), LOOT + "mars_cache", r.nextLong());
		c.set(0, 0, 0, SpaceBlocks.POLISHED_MARTIAN_ROCK);
		c.set(0, 1, 0, SpaceBlocks.MARTIAN_ROCK_SLAB);
		c.set(1, 1, 0, Blocks.CHAIN);
	}

	/** An old probe from Earth that came down hard: a scorched scrape, a tilted body, one solar wing and its mast. */
	private static void probe(MarsCanvas c, RandomSource r) {
		for (int i = -9; i <= 3; i++) {
			for (int z = -2; z <= 2; z++) {
				if (Math.abs(z) < 2 || r.nextInt(3) == 0) {
					int g = c.ground(i, z);
					c.set(i, g, z, Blocks.AIR);
					c.set(i, g - 1, z, r.nextInt(3) == 0 ? Blocks.BLACKSTONE : SpaceBlocks.SCORCHED_ROCK);
				}
			}
		}
		for (int x = -1; x <= 2; x++) {
			for (int z = -1; z <= 1; z++) {
				for (int y = -1; y <= 1; y++) {
					boolean edge = x == -1 || x == 2;
					c.set(x, y, z, (y == 0 ? edge ? Blocks.YELLOW_TERRACOTTA : Blocks.GOLD_BLOCK : y == 1 ? Blocks.SMOOTH_QUARTZ : Blocks.IRON_BLOCK).defaultBlockState());
					if (y == 0 && !edge && z != 0) {
						c.set(x, y, z, Blocks.YELLOW_TERRACOTTA);
					}
				}
			}
		}
		c.loot(0, 0, 0, Blocks.BARREL.defaultBlockState(), LOOT + "mars_probe", r.nextLong());
		c.set(-1, 0, 0, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.WEST)
				.setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
		for (int z = 2; z <= 6; z++) {
			c.set(0, 1, z, Blocks.DAYLIGHT_DETECTOR); // the wing that held
			c.set(1, 1, z, Blocks.DAYLIGHT_DETECTOR);
		}
		for (int k = 0; k < 4; k++) {
			c.set(4 + k, c.ground(4 + k, -3 - k / 2) + 1, -3 - k / 2, Blocks.DAYLIGHT_DETECTOR); // and the one that didn't
		}
		c.set(2, 2, 0, Blocks.IRON_BARS);
		c.set(2, 3, 0, Blocks.IRON_BARS);
		c.set(2, 4, 0, Blocks.LIGHTNING_ROD);
		c.set(1, 2, -1, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(net.minecraft.world.level.block.ButtonBlock.FACE,
				net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
	}

	/** Two posts with hanging chains, bones and gouged rock: someone was held here, and dragged off. */
	private static void chains(MarsCanvas c, RandomSource r) {
		for (int s = -1; s <= 1; s += 2) {
			int h = 5 - (s > 0 ? r.nextInt(3) : 0);
			for (int y = -2; y <= h; y++) {
				c.set(s * 3, y, 0, y == 0 || y == 1 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : y == h ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS);
			}
			c.set(s * 2, h, 0, SpaceBlocks.MARTIAN_ROCK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
			for (int y = h - 1; y > h - 3; y--) {
				c.set(s * 2, y, 0, Blocks.CHAIN);
			}
		}
		c.set(0, 1, 0, Blocks.SKELETON_SKULL);
		c.set(-1, 0, 1, bone(Direction.Axis.X));
		// the drag marks
		for (int i = 2; i < 13; i++) {
			for (int z = -1; z <= 1; z++) {
				if (z != 0 && r.nextInt(5) > 0) {
					c.set(z + i / 5, c.ground(z + i / 5, i), i, SpaceBlocks.CLAWED_MARTIAN_ROCK);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the ways down

	private static Block wall(int x, int y, RandomSource r) {
		return r.nextInt(9) == 0 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : y % 6 == 5 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS;
	}

	/**
	 * An old gate, drawn looking out along +Z. The doorway is x -3..3, y 1..9 at z 0, walled up with polished rock. Behind it is a hall that
	 * the Martians brought down. Where the city below has a gate, mars/city draws its seal and passage over this.
	 */
	private static void door(MarsCanvas c, RandomSource r) {
		gateHall(c, r);
		for (int x = -8; x <= 8; x++) {
			for (int y = 0; y <= 20; y++) {
				boolean open = Math.abs(x) <= MarsMap.DOOR_HALF && y >= 1 && y <= MarsMap.DOOR_HEIGHT;
				if (open) {
					c.set(x, y, 0, SpaceBlocks.POLISHED_MARTIAN_ROCK);
					c.set(x, y, 1, Blocks.AIR);
					continue;
				}
				int ax = Math.abs(x);
				boolean frame = ax == 4 && y <= 10 || y == 10 && ax <= 4;
				c.set(x, y, 0, frame ? Blocks.POLISHED_BLACKSTONE : wall(x, y, r));
				c.set(x, y, 1, y == 0 ? SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState()
						: frame ? (ax == 4 && y == 10 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE).defaultBlockState()
						: ax == 6 || ax == 7 || y >= 18 ? wall(x, y, r).defaultBlockState() : Blocks.AIR.defaultBlockState());
				if (ax == 6 || ax == 7 || y >= 19) {
					c.set(x, y, 2, y <= 17 || y >= 19 ? wall(x, y, r).defaultBlockState() : Blocks.AIR.defaultBlockState()); // pillars and a brow
				}
			}
		}
		// the mask over the door: two burning eyes and a mouth of bars
		for (int s = -1; s <= 1; s += 2) {
			c.set(s * 2, 15, 1, Blocks.POLISHED_BLACKSTONE);
			c.set(s * 2, 14, 1, SpaceBlocks.BRIGHT_CANYON_CRYSTAL);
			c.set(s * 3, 15, 1, Blocks.POLISHED_BLACKSTONE);
			c.set(s * 3, 14, 1, SpaceBlocks.CANYON_CRYSTAL);
			c.set(s * 4, 16, 1, Blocks.POLISHED_BLACKSTONE);
			for (int y = 18; y > 12 - r.nextInt(3); y--) {
				c.set(s * 5, y, 2, Blocks.CHAIN); // chains down both sides
			}
			for (int z = 8; z <= 32; z += 8) {
				// posts along the way in, some fallen
				int h = r.nextInt(3) == 0 ? 2 : 6;
				for (int y = 1; y <= h; y++) {
					c.set(s * 6, y, z, y == 2 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS);
				}
				if (h == 6) {
					c.set(s * 5, 6, z, SpaceBlocks.POLISHED_MARTIAN_ROCK);
					c.set(s * 5, 5, z, Blocks.CHAIN);
					c.set(s * 5, 4, z, r.nextInt(2) == 0 ? Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.CHAIN.defaultBlockState());
				} else {
					c.set(s * 6, 3, z, Blocks.SKELETON_SKULL);
				}
			}
		}
		for (int x = -1; x <= 1; x++) {
			c.set(x, 12, 1, Blocks.IRON_BARS.defaultBlockState().setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true)
					.setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true));
		}
		// a worn pavement with claw marks dragged towards the door
		for (int z = 2; z <= 34; z++) {
			for (int x = -4; x <= 4; x++) {
				int k = r.nextInt(12 + z / 2);
				if (k < 9) {
					c.set(x, 0, z, k < 2 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : k < 5 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS);
				}
			}
		}
	}

	/** The hall behind an old gate: pillars, lanterns, skulls and a chest, then the roof that was brought down on it. */
	private static void gateHall(MarsCanvas c, RandomSource r) {
		for (int z = -1; z >= -26; z--) {
			for (int x = -6; x <= 6; x++) {
				for (int y = 0; y <= 12; y++) {
					int ax = Math.abs(x);
					if (ax == 6 || y == 0 || y == 12 || z == -26) {
						c.set(x, y, z, y == 0 && ax < 2 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : wall(x, y, r));
						continue;
					}
					double fallen = (-14 - z) * 1.1 - ax * 0.35 + r.nextDouble() * 1.6; // the cave-in's slope
					boolean pillar = ax == 5 && z % 5 == 0;
					c.set(x, y, z, y <= fallen ? (r.nextInt(3) == 0 ? SpaceBlocks.MARTIAN_ROCK_BRICKS : r.nextInt(4) == 0 ? SpaceBlocks.CLAWED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK)
							: pillar ? SpaceBlocks.POLISHED_MARTIAN_ROCK : Blocks.AIR);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			for (int z = -5; z >= -10; z -= 5) {
				c.set(s * 3, 11, z, Blocks.CHAIN);
				c.set(s * 3, 10, z, Blocks.CHAIN);
				c.set(s * 3, 9, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
			c.set(s * 4, 1, -8, Blocks.SKELETON_SKULL);
		}
		c.loot(4, 1, -12, Blocks.BARREL.defaultBlockState(), LOOT + "mars_cache", r.nextLong());
	}

	/** A hatch: a ring of old stone round a copper grate, and a ladder down to a guard post with a filled-in tunnel. */
	private static void hatch(MarsCanvas c, RandomSource r) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				int edge = Math.max(Math.abs(x), Math.abs(z));
				for (int y = -15; y <= 1; y++) {
					if (edge <= 1) {
						c.set(x, y, z, y == 0 ? Blocks.WEATHERED_COPPER_GRATE.defaultBlockState() : y == -15 ? brick(r) : Blocks.AIR.defaultBlockState());
					} else if (edge == 2 || y == 0) {
						if (y < 1 || x != 0 && z != 0 && r.nextInt(5) > 0) {
							c.set(x, y, z, brick(r));
						}
					}
				}
			}
		}
		for (int x = -2; x <= 2; x += 4) {
			for (int z = -2; z <= 2; z += 4) {
				for (int y = 2; y <= 3 + r.nextInt(2); y++) {
					c.set(x, y, z, SpaceBlocks.POLISHED_MARTIAN_ROCK);
				}
				c.set(x, 1, z, SpaceBlocks.CLAWED_MARTIAN_ROCK);
			}
		}
		for (int y = -1; y >= -14; y--) {
			c.set(0, y, -1, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
			if (y >= -4) {
				c.set(1, y, 1, Blocks.CHAIN);
				c.set(-1, y, 1, Blocks.CHAIN);
			}
		}
		// the guard post, along +Z from the foot of the ladder
		for (int z = 2; z <= 10; z++) {
			for (int x = -3; x <= 3; x++) {
				for (int y = -15; y <= -10; y++) {
					boolean room = Math.abs(x) < 3 && y > -15 && y < -10 && z > 2 && z < 10, way = Math.abs(x) < 2 && y > -15 && y < -11 && z == 2;
					c.set(x, y, z, way || room && y > -15 + (z - 7) * 1.7 ? Blocks.AIR.defaultBlockState() : room ? SpaceBlocks.MARTIAN_ROCK.defaultBlockState() : brick(r));
				}
			}
		}
		c.set(0, -11, 5, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		c.set(-2, -14, 4, Blocks.SKELETON_SKULL);
		c.loot(2, -14, 5, Blocks.BARREL.defaultBlockState(), LOOT + "mars_cache", r.nextLong());
	}
}
