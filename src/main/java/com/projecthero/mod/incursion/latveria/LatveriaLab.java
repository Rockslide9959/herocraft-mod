package com.projecthero.mod.incursion.latveria;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Doom's laboratory under the courtyard, as preview 8 shows it: a hall cut out of the rock, steel ribs, robots in the walls, his mask over
 * a window of green glass, and the two machines before it. Its door opens on the road through the gorge under the bridge, so nobody has to pass the
 * witches. It is part of {@link LatveriaPlan} (which asks {@link #at}), so it is guarded and mended like the castle, also in a Latveria that was
 * made before it. Coordinates here are the preview's; {@link #place} turns them into the world's.
 */
public final class LatveriaLab {
	private static final int W = 64, H = 40, D = 90, F = 10;
	/** Where the machines stand, and where the robots stand in the walls (x is 32 minus or plus {@link #BAY_X}). */
	public static final Vec3[] MACHINES = { new Vec3(28.5, F + 1.5, 26.5), new Vec3(36.5, F + 1.5, 26.5) };
	public static final int[] BAYS = { 20, 27, 34, 41, 48, 55 };
	public static final double BAY_X = 11.2;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static BlockState[] calm, red;
	/** The alarm is on: its lights are red. */
	private static volatile boolean alarm;

	private LatveriaLab() {
	}

	private static final class Mason {
		final BlockState[] c = new BlockState[W * H * D];

		void set(int x, int y, int z, BlockState s) {
			if (x >= 0 && y >= 0 && z >= 0 && x < W && y < H && z < D) {
				c[(z * H + y) * W + x] = s;
			}
		}

		void set(int x, int y, int z, Block b) {
			set(x, y, z, b.defaultBlockState());
		}

		void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
			for (int z = z0; z <= z1; z++) {
				for (int y = y0; y <= y1; y++) {
					for (int x = x0; x <= x1; x++) {
						set(x, y, z, b);
					}
				}
			}
		}
	}

	private static BlockState parse(String s) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
		} catch (CommandSyntaxException e) {
			ProjectHeroMod.LOGGER.error("[ProjectHero] The laboratory: no block {}", s);
			return Blocks.STONE.defaultBlockState();
		}
	}

	private static BlockState[] build() {
		Mason m = new Mason();
		for (int z = 14; z < 74; z++) {
			for (int x = 18; x < 47; x++) {
				for (int y = F; y < 30; y++) {
					double u = Math.abs(x - 32), wall = 11.4 + (LatveriaPlan.noise(z * .3, y * .3) - .5) * 2, top = F + 13 - u * u * .035 + (LatveriaPlan.noise(x * .3, z * .3) - .5) * 2.4;
					if (u < wall && y < top) {
						m.set(x, y, z, AIR);
					}
				}
			}
		}
		for (int z = 14; z < 74; z++) {
			for (int x = 20; x <= 44; x++) {
				m.set(x, F - 1, z, LatveriaPlan.hash(x, 5, z) < .67 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
			}
		}
		m.box(30, F - 1, 14, 34, F - 1, 73, Blocks.SMOOTH_STONE);
		for (int z = 14; z < 74; z++) {
			for (int x : new int[] { 29, 35 }) {
				m.set(x, F - 1, z, z % 4 == 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.WAXED_OXIDIZED_CUT_COPPER);
			}
		}
		BlockState lamp = parse("minecraft:redstone_lamp[lit=true]");
		for (int z = 16; z < 74; z += 7) {
			for (int s = -1; s <= 1; s += 2) {
				int x = 32 + s * 10;
				m.box(x, F, z, x, F + 9, z, Blocks.POLISHED_BLACKSTONE);
				m.box(x + s, F, z, x + s, F + 9, z, Blocks.IRON_BLOCK);
				m.set(x, F + 4, z, lamp);
				m.set(x, F + 8, z, Blocks.CUT_COPPER);
			}
			m.box(23, F + 10, z, 41, F + 10, z, Blocks.POLISHED_BLACKSTONE);
			m.box(26, F + 10, z, 38, F + 10, z, Blocks.IRON_BLOCK);
			m.box(31, F + 9, z, 33, F + 9, z, Blocks.VERDANT_FROGLIGHT);
		}
		for (int z : BAYS) {
			for (int s = -1; s <= 1; s += 2) {
				int x = 32 + s * 11;
				m.box(Math.min(x, x + s * 2), F, z - 2, Math.max(x, x + s * 2), F + 4, z + 1, Blocks.POLISHED_BLACKSTONE);
				m.box(x - 1, F, z - 1, x + 1, F + 3, z, Blocks.AIR);
				m.set(x, F + 4, z, Blocks.VERDANT_FROGLIGHT);
				m.box(x, F + 5, z - 2, x, F + 5, z + 1, Blocks.WAXED_OXIDIZED_CUT_COPPER);
			}
		}
		// the end wall: his mask over a window of green glass, and the two pedestals
		m.box(20, F, 13, 44, F + 13, 15, Blocks.POLISHED_DEEPSLATE);
		m.box(26, F + 1, 16, 38, F + 1, 16, Blocks.WAXED_OXIDIZED_CUT_COPPER);
		for (int x = 24; x <= 40; x += 4) {
			m.box(x, F, 16, x + 1, F + 5, 16, Blocks.GREEN_STAINED_GLASS);
			m.box(x, F + 2, 15, x + 1, F + 3, 15, Blocks.VERDANT_FROGLIGHT);
		}
		String[] mask = { ".ggggggg.", "gg.....gg", "g.......g", "g.oo.oo.g", "g.......g", "g...n...g", "g.mmmmm.g", "gg.....gg", ".ggggggg." };
		for (int j = 0; j < 9; j++) {
			for (int i = 0; i < 9; i++) {
				char ch = mask[j].charAt(i);
				if (F + 15 - j < F + 13 && !((j == 0 || j == 8) && ch == '.')) {
					m.set(28 + i, F + 14 - j, 16, switch (ch) {
						case 'g' -> Blocks.GREEN_CONCRETE;
						case 'o' -> Blocks.VERDANT_FROGLIGHT;
						case 'n' -> Blocks.GRAY_CONCRETE;
						case 'm' -> Blocks.POLISHED_BLACKSTONE;
						default -> Blocks.LIGHT_GRAY_CONCRETE;
					});
				}
			}
		}
		for (Vec3 p : MACHINES) {
			int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
			m.box(x - 1, F, z - 1, x + 1, F, z + 1, Blocks.POLISHED_BLACKSTONE);
			m.set(x, F + 1, z, Blocks.SMOOTH_STONE_SLAB);
			for (int a = -1; a <= 1; a += 2) {
				m.set(x + a, F, z - 1, Blocks.CUT_COPPER);
			}
		}
		// the way out: a steel gate, four steps up, the road
		m.box(21, F, 74, 43, F + 12, 74, Blocks.POLISHED_DEEPSLATE);
		for (int z = 74; z <= 81; z++) {
			int up = Math.max(0, (z - 74) / 2 + (z % 2 == 1 ? 1 : 0)), feet = F + Math.min(4, up); // 75, 77, 79 and 81 are steps
			m.box(28, F - 1, z, 36, feet + 6, z, Blocks.POLISHED_DEEPSLATE);
			m.box(29, feet, z, 35, feet + 5, z, Blocks.AIR);
			if (z % 2 == 1) {
				for (int x = 29; x <= 35; x++) {
					m.set(x, feet - 1, z, parse("minecraft:polished_deepslate_stairs[facing=south,half=bottom,shape=straight]"));
				}
			}
			if (z == 74 || z == 78) {
				for (int x : new int[] { 28, 36 }) {
					m.box(x, feet, z, x, feet + 5, z, Blocks.IRON_BLOCK);
					m.set(x, feet + 3, z, Blocks.VERDANT_FROGLIGHT);
				}
			}
		}
		for (int z = 82; z <= 87; z++) { // free of rock before the door
			m.box(29, F + 4, z, 35, F + 9, z, Blocks.AIR);
		}
		for (int x : new int[] { 28, 36 }) {
			m.box(x, F + 4, 82, x, F + 9, 82, Blocks.POLISHED_BLACKSTONE);
			m.set(x, F + 7, 82, Blocks.VERDANT_FROGLIGHT);
		}
		m.box(28, F + 10, 82, 36, F + 10, 82, Blocks.IRON_BLOCK);
		return m.c;
	}

	private static BlockState[] cells() {
		if (red == null) {
			synchronized (LatveriaLab.class) {
				if (red == null) {
					BlockState[] a = build(), b = a.clone();
					for (int i = 0; i < b.length; i++) {
						if (b[i] == null) {
							continue;
						}
						int x = i % W, y = i / W % H, z = i / W / H;
						if (b[i].is(Blocks.VERDANT_FROGLIGHT)) {
							b[i] = (y < F || (x + z) % 2 == 1 ? Blocks.REDSTONE_BLOCK : Blocks.SHROOMLIGHT).defaultBlockState();
						} else if (b[i].is(Blocks.REDSTONE_LAMP)) {
							b[i] = Blocks.SHROOMLIGHT.defaultBlockState();
						}
					}
					calm = a;
					red = b;
				}
			}
		}
		return alarm ? red : calm;
	}

	private static int u(LatveriaPlan plan) {
		return (int) plan.places.labFrame().x;
	}

	private static int v(LatveriaPlan plan) {
		return (int) plan.places.labFrame().z;
	}

	private static int low(LatveriaPlan plan) {
		return (int) plan.places.labFrame().y;
	}

	/** Is there something of it over or under this place of the land? */
	static boolean covers(LatveriaPlan plan, int u, int v) {
		int x = u - u(plan), z = v - v(plan);
		return x >= 18 && x <= 46 && z >= 12 && z <= 87;
	}

	static boolean near(LatveriaPlan plan, int cu, int cv) {
		int u = u(plan), v = v(plan);
		return cu >= u + 18 >> 4 && cu <= u + 46 >> 4 && cv >= v + 12 >> 4 && cv <= v + 87 >> 4;
	}

	/** What belongs at a place of the land, or null: nothing of the laboratory. */
	static BlockState at(LatveriaPlan plan, int u, int y, int v) {
		int x = u - u(plan), h = y - low(plan), z = v - v(plan);
		return x < 0 || h < 0 || z < 0 || x >= W || h >= H || z >= D ? null : cells()[(z * H + h) * W + x];
	}

	/** The highest of it. */
	static int top(LatveriaPlan plan) {
		return low(plan) + F + 14;
	}

	/** A place in the preview's coordinates. */
	public static Vec3 place(ServerLevel level, Vec3 p) {
		return Latveria.at(level, Latveria.places(level).labFrame().add(p));
	}

	/** Is this in the hall or on its steps? */
	public static boolean inside(ServerLevel level, Vec3 at) {
		if (LatveriaSite.of(level) == null) {
			return false;
		}
		Vec3 p = at.subtract(place(level, Vec3.ZERO));
		return p.x > 18 && p.x < 46 && p.y > F - 1.5 && p.y < F + 15 && p.z > 13 && p.z < 83;
	}

	public static boolean alarm() {
		return alarm;
	}

	/** Its lights: red while the alarm is on. Chunks that aren't loaded are put right when they are ({@code LatveriaGuard.look}). */
	public static void alarm(ServerLevel level, boolean on) {
		if (alarm == on) {
			return;
		}
		alarm = on;
		cells();
		if (LatveriaSite.of(level) == null) {
			return;
		}
		BlockPos o = BlockPos.containing(place(level, Vec3.ZERO));
		LatveriaGuard.allowed(() -> {
			BlockState[] now = on ? red : calm, was = on ? calm : red;
			for (int i = 0; i < now.length; i++) {
				if (now[i] != was[i]) {
					BlockPos at = o.offset(i % W, i / W % H, i / W / H);
					if (level.isLoaded(at)) {
						level.setBlock(at, now[i], Block.UPDATE_CLIENTS);
					}
				}
			}
		});
	}

	static void clear() {
		alarm = false;
	}
}
