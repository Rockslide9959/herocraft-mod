package com.projecthero.mod.incursion.latveria;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.11: what stands where in Latveria: the ground's height, what lies on it, and every block of the castle, the village and the woods.
 * Read from {@code data/projecthero/latveria.bin}, which {@code scratchpad/incursion/latveria/make_latveria.js} makes. World generation
 * writes it into the world and the repairs ask it what belongs at a place, so the two always agree. Coordinates: {@code u, v} from the
 * land's north-west corner (0 to {@link #SIZE}), y as in the world.
 *
 * <p>The scenes' previews used the castle's own coordinates; {@link #u}, {@link #v} and {@link #UP} turn those into these.
 */
public final class LatveriaPlan {
	public static final int SIZE = 816, CHUNKS = SIZE / 16, UP = 52, LOWEST = 50;
	/** What lies on the ground. */
	static final byte ROCK = 0, SNOW = 1, ROAD = 2, YARD = 3, ICE = 4;
	/** Above this share (of 255) the ground is the old land's. */
	static final int OURS = 150;
	private static volatile LatveriaPlan plan;

	private final BlockState[] states;
	private final short[] height;
	private final byte[] top, blend, guarded;
	/** Per chunk where its runs begin; a run is a column, a height, a length and a state. */
	private final int[] first;
	private final byte[] column, length, state;
	private final short[] from;
	/** Highest place of each chunk's runs, and where the villagers live (u, y, v). */
	private final short[] highest;
	final int[][] homes;

	private LatveriaPlan(DataInputStream in) throws IOException {
		if (in.readInt() != 0x4C415456 || in.readInt() != SIZE || in.readInt() != UP || in.readInt() != -X0 || in.readInt() != -Z0) {
			throw new IOException("not this version's Latveria");
		}
		states = new BlockState[in.readInt()];
		for (int i = 0; i < states.length; i++) {
			byte[] b = new byte[in.readShort()];
			in.readFully(b);
			states[i] = parse(new String(b, StandardCharsets.UTF_8));
		}
		int all = SIZE * SIZE;
		height = shorts(in, all);
		top = in.readNBytes(all);
		blend = in.readNBytes(all);
		guarded = in.readNBytes(all);
		first = new int[CHUNKS * CHUNKS + 1];
		for (int i = 0; i < CHUNKS * CHUNKS; i++) {
			first[i + 1] = first[i] + in.readInt();
		}
		int n = first[CHUNKS * CHUNKS];
		column = in.readNBytes(n);
		from = shorts(in, n);
		length = in.readNBytes(n);
		state = in.readNBytes(n);
		homes = new int[in.readInt()][];
		for (int i = 0; i < homes.length; i++) {
			homes[i] = new int[] { in.readShort() - X0, in.readShort(), in.readShort() - Z0 };
		}
		highest = new short[CHUNKS * CHUNKS];
		for (int c = 0; c < highest.length; c++) {
			int h = 0;
			for (int i = first[c]; i < first[c + 1]; i++) {
				h = Math.max(h, from[i] + (length[i] & 255));
			}
			highest[c] = (short) h;
		}
	}

	/** The castle coordinates of the north-west corner. */
	static final int X0 = -288, Z0 = -256;

	public static LatveriaPlan get() {
		LatveriaPlan p = plan;
		if (p == null) {
			synchronized (LatveriaPlan.class) {
				p = plan;
				if (p == null) {
					try (InputStream raw = LatveriaPlan.class.getResourceAsStream("/data/projecthero/latveria.bin");
							DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16))) {
						plan = p = new LatveriaPlan(in);
					} catch (IOException | NullPointerException e) {
						throw new IllegalStateException("Latveria's plan can't be read", e);
					}
				}
			}
		}
		return p;
	}

	private static short[] shorts(DataInputStream in, int n) throws IOException {
		short[] a = new short[n];
		byte[] b = in.readNBytes(n * 2);
		for (int i = 0; i < n; i++) {
			a[i] = (short) ((b[i * 2] & 255) << 8 | b[i * 2 + 1] & 255);
		}
		return a;
	}

	private static BlockState parse(String s) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
		} catch (CommandSyntaxException e) {
			ProjectHeroMod.LOGGER.error("[ProjectHero] Latveria: no block {}", s);
			return Blocks.STONE.defaultBlockState();
		}
	}

	/** From the castle's coordinates (those of the previews less 80 and 60). */
	public static double u(double castleX) {
		return castleX - X0;
	}

	public static double v(double castleZ) {
		return castleZ - Z0;
	}

	public static boolean in(int u, int v) {
		return u >= 0 && v >= 0 && u < SIZE && v < SIZE;
	}

	/** The ground's height (its highest block). */
	public int height(int u, int v) {
		return height[v * SIZE + u];
	}

	/** 0 in the land, 255 where the old land lies untouched. */
	public int blend(int u, int v) {
		return blend[v * SIZE + u] & 255;
	}

	/** Under the castle, its rock and its bridge nobody breaks or builds anything. */
	public boolean guarded(int u, int v) {
		return guarded[v * SIZE + u] != 0 || LatveriaLab.covers(u, v);
	}

	byte top(int u, int v) {
		return top[v * SIZE + u];
	}

	/** Above everything that is built in this chunk of the land. */
	int highest(int cu, int cv) {
		return Math.max(highest[cv * CHUNKS + cu], LatveriaLab.near(cu, cv) ? LatveriaLab.top() : 0);
	}

	/** Everything built in one chunk by column ({@code v << 4 | u}) and height above {@code low}; null = nothing there. */
	void fill(int cu, int cv, int low, BlockState[] cells) {
		int c = cv * CHUNKS + cu;
		for (int i = first[c]; i < first[c + 1]; i++) {
			BlockState s = states[state[i] & 255];
			int col = column[i] & 255, y0 = from[i] - low, n = length[i] & 255;
			for (int y = Math.max(0, y0); y < y0 + n; y++) {
				int at = y << 8 | col;
				if (at < cells.length) {
					cells[at] = s;
				}
			}
		}
		for (int col = 0; col < 256; col++) {
			int u = (cu << 4) + (col & 15), v = (cv << 4) + (col >> 4);
			for (int y = low; LatveriaLab.covers(u, v) && y <= LatveriaLab.top() && (y - low << 8 | col) < cells.length; y++) {
				BlockState lab = LatveriaLab.at(u, y, v);
				if (lab != null) {
					cells[y - low << 8 | col] = lab;
				}
			}
		}
	}

	/** What is built at a place (air counts), or null. */
	private BlockState built(int u, int y, int v) {
		BlockState lab = LatveriaLab.covers(u, v) ? LatveriaLab.at(u, y, v) : null;
		if (lab != null) {
			return lab;
		}
		int c = (v >> 4) * CHUNKS + (u >> 4), col = (v & 15) << 4 | u & 15;
		int lo = first[c], hi = first[c + 1];
		while (lo < hi) {
			int mid = lo + hi >>> 1, k = column[mid] & 255;
			if (k < col || k == col && from[mid] + (length[mid] & 255) <= y) {
				lo = mid + 1;
			} else {
				hi = mid;
			}
		}
		return lo < first[c + 1] && (column[lo] & 255) == col && from[lo] <= y ? states[state[lo] & 255] : null;
	}

	/** What belongs at a place in the land; null: nothing in particular (deep below, or out where the old land begins). */
	public BlockState at(int u, int y, int v) {
		if (!in(u, v) || blend(u, v) > 0) {
			return null;
		}
		BlockState s = built(u, y, v);
		if (s != null) {
			return s;
		}
		int h = height(u, v);
		if (y > h) {
			return AIR;
		}
		return y < (guarded(u, v) ? LOWEST : h - 10) ? null : ground(u, y, v, h);
	}

	static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** The ground itself, {@code h} high here: snow over layers of grey rock. */
	BlockState ground(int u, int y, int v, int h) {
		byte t = top(u, v);
		int deep = h - y;
		if (deep == 0 && t != SNOW && t != ROCK) {
			double q = hash(u, 3, v);
			Block b = switch (t) {
				case ICE -> Blocks.PACKED_ICE;
				case YARD -> q < 0.5 ? Blocks.STONE_BRICKS : q < 0.85 ? Blocks.COBBLESTONE : Blocks.CRACKED_STONE_BRICKS;
				default -> q < 0.45 ? Blocks.GRAVEL : q < 0.75 ? Blocks.COBBLESTONE : Blocks.PACKED_MUD;
			};
			return b.defaultBlockState();
		}
		if (t == SNOW && deep < (h > 110 + UP ? 3 : h > 90 + UP ? 2 : 1)) {
			return Blocks.SNOW_BLOCK.defaultBlockState();
		}
		double k = noise(u * 0.08 + y * 0.05, v * 0.08 - y * 0.11) + hash(u, y, v) * 0.22;
		return (k < 0.38 ? Blocks.DEEPSLATE : k < 0.62 ? Blocks.TUFF : k < 0.95 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
	}

	static double hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
	}

	static double noise(double x, double z) {
		int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
		double a = x - xi, b = z - zi;
		a = a * a * (3 - 2 * a);
		b = b * b * (3 - 2 * b);
		double p = hash(xi, 7, zi) + (hash(xi + 1, 7, zi) - hash(xi, 7, zi)) * a, q = hash(xi, 7, zi + 1) + (hash(xi + 1, 7, zi + 1) - hash(xi, 7, zi + 1)) * a;
		return p + (q - p) * b;
	}

	/** The least blend in a chunk of the land. */
	int leastBlend(int cu, int cv) {
		int least = 255;
		for (int v = cv << 4; v < (cv << 4) + 16; v++) {
			for (int u = cu << 4; u < (cu << 4) + 16; u++) {
				least = Math.min(least, blend(u, v));
			}
		}
		return least;
	}

	/** Tests: every name in the plan was a real block. */
	public boolean complete() {
		return Arrays.stream(states).noneMatch(s -> s.is(Blocks.STONE));
	}
}
