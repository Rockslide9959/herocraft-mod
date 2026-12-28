package com.projecthero.mod.incursion.latveria;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what stands where in Latveria: the ground's height, what lies on it, and every block of the castle, the town and the woods.
 * There are two lands. {@link #get} is today's, 1104 blocks across with Doomstadt and the great castle, from {@code latveria2.bin}, which
 * {@code scratchpad/incursion/latveria2/make.js} writes. {@link #first} is the one worlds had before; it is still needed for the rest of such a
 * land and for Battleworld, whose castle is a copy of it. World generation writes the plan into the world and the repairs ask it what belongs
 * at a place, so the two always agree. Coordinates: {@code u, v} from the land's north-west corner (0 to {@link #size}), y as in the world.
 *
 * <p>Today's file keeps a mix of stones as one entry; which of them stands at a place comes from {@link #hash}, the same way in the script. So
 * the runs are long and the file is small. The script's {@code core.js} has the same tables for the ground: change both or neither.
 */
public final class LatveriaPlan {
	/** The first land's sizes: the castle's coordinates in the previews are {@link #X0}, {@link #UP} and {@link #Z0} off the land's. */
	public static final int UP = 52, LOWEST = 50;
	private static final int FIRST_SIZE = 816, SIZE = 1104, WATER_Y = 79;
	/** What lies on the ground. */
	static final byte ROCK = 0, SNOW = 1, ROAD = 2, YARD = 3, ICE = 4, WATER = 5, STREET = 6, FOREST = 7, SCREE = 8, FIELD = 9;
	/** Above this share (of 255) the ground is the old land's. */
	static final int OURS = 150;
	private static volatile LatveriaPlan before, now;

	/** Across, in blocks and in chunks; below {@link #lowest} nothing is ever guarded or built. */
	public final int size, chunks, lowest;
	public final LatveriaPlaces places;
	private final boolean old;
	/** Every kind of block, or mix of blocks with how often each comes (they add up to 100). */
	private final BlockState[][] states;
	private final int[][] share;
	private final byte[] layers;
	/** Trees: u, v, height; and per chunk which of them reach into it. */
	private final short[] tu, tv, th;
	private final int[] treeFirst, treeOf;
	/** Chests: u, y, v and which of {@link #kinds}. */
	final int[][] chests;
	final String[] kinds;
	private final short[] height;
	private final byte[] top, blend, guarded;
	/** Per chunk where its runs begin; a run is a column, a height, a length and a state. */
	private final int[] first;
	private final byte[] column, length;
	private final short[] from, state;
	/** Highest place of each chunk's runs, and where the villagers live (u, y, v). */
	private final short[] highest;
	final int[][] homes;

	/** The first land. */
	private LatveriaPlan(DataInputStream in, LatveriaPlaces places) throws IOException {
		size = FIRST_SIZE;
		chunks = size / 16;
		lowest = LOWEST;
		old = true;
		this.places = places;
		if (in.readInt() != 0x4C415456 || in.readInt() != size || in.readInt() != UP || in.readInt() != -X0 || in.readInt() != -Z0) {
			throw new IOException("not this version's Latveria");
		}
		states = new BlockState[in.readInt()][];
		share = new int[states.length][];
		for (int i = 0; i < states.length; i++) {
			states[i] = new BlockState[] { parse(text(in)) };
		}
		int all = size * size;
		height = shorts(in, all);
		top = in.readNBytes(all);
		blend = in.readNBytes(all);
		guarded = in.readNBytes(all);
		first = new int[chunks * chunks + 1];
		for (int i = 0; i < chunks * chunks; i++) {
			first[i + 1] = first[i] + in.readInt();
		}
		int n = first[chunks * chunks];
		column = in.readNBytes(n);
		from = shorts(in, n);
		length = in.readNBytes(n);
		state = new short[n];
		byte[] kind = in.readNBytes(n);
		for (int i = 0; i < n; i++) {
			state[i] = (short) (kind[i] & 255);
		}
		homes = new int[in.readInt()][];
		for (int i = 0; i < homes.length; i++) {
			homes[i] = new int[] { in.readShort() - X0, in.readShort(), in.readShort() - Z0 };
		}
		highest = tops();
		layers = null;
		tu = tv = th = new short[0];
		treeFirst = new int[chunks * chunks + 1];
		treeOf = new int[0];
		chests = new int[0][];
		kinds = new String[0];
	}

	/** Today's land. */
	private LatveriaPlan(DataInputStream in) throws IOException {
		old = false;
		if (in.readInt() != 0x4C415432 || in.readInt() != SIZE) {
			throw new IOException("not this version's Latveria");
		}
		size = SIZE;
		chunks = size / 16;
		lowest = in.readInt();
		states = new BlockState[in.readInt()][];
		share = new int[states.length][];
		for (int i = 0; i < states.length; i++) {
			int n = in.readShort();
			states[i] = new BlockState[n];
			share[i] = new int[n];
			for (int k = 0; k < n; k++) {
				states[i][k] = parse(text(in));
				share[i][k] = in.readShort();
			}
		}
		int all = size * size;
		byte[] lo = in.readNBytes(all), hi = in.readNBytes(all);
		short[] eighths = new short[all];
		height = new short[all];
		layers = new byte[all];
		for (int v = 0, i = 0; v < size; v++) {
			for (int u = 0; u < size; u++, i++) {
				int up = v > 0 ? eighths[i - size] : 0, left = u > 0 ? eighths[i - 1] : up;
				eighths[i] = (short) ((u > 0 && v > 0 ? left + up - eighths[i - size - 1] : left) + (short) ((hi[i] & 255) << 8 | lo[i] & 255));
				height[i] = (short) (eighths[i] >> 3);
			}
		}
		top = in.readNBytes(all);
		blend = in.readNBytes(all);
		guarded = in.readNBytes(all);
		for (int i = 0; i < all; i++) {
			layers[i] = top[i] == SNOW || top[i] == SCREE || top[i] == FOREST || top[i] == FIELD ? (byte) (eighths[i] & 7) : 0;
		}
		first = new int[chunks * chunks + 1];
		for (int i = 0; i < chunks * chunks; i++) {
			first[i + 1] = first[i] + in.readInt();
		}
		int n = first[chunks * chunks];
		column = in.readNBytes(n);
		from = halves(in, n);
		for (int i = 0; i < n; i++) {
			from[i] += (short) lowest;
		}
		length = in.readNBytes(n);
		state = halves(in, n);
		int trees = in.readInt();
		tu = shorts(in, trees);
		tv = shorts(in, trees);
		th = shorts(in, trees);
		homes = new int[in.readInt()][];
		for (int i = 0; i < homes.length; i++) {
			homes[i] = new int[] { in.readShort(), in.readShort(), in.readShort() };
		}
		kinds = new String[in.readInt()];
		for (int i = 0; i < kinds.length; i++) {
			kinds[i] = text(in);
		}
		chests = new int[in.readInt()][];
		for (int i = 0; i < chests.length; i++) {
			int u = in.readShort(), y = in.readShort(), v = in.readShort();
			in.readShort(); // which way it faces: in the block itself
			chests[i] = new int[] { u, y, v, in.readShort() };
		}
		Map<String, Vec3> named = new HashMap<>();
		for (int i = in.readInt(); i > 0; i--) {
			named.put(text(in), new Vec3(in.readInt() / 100.0, in.readInt() / 100.0, in.readInt() / 100.0));
		}
		places = LatveriaPlaces.read(named);
		highest = tops();
		// which trees reach into which chunk
		treeFirst = new int[chunks * chunks + 1];
		int[] of = null;
		for (int pass = 0; pass < 2; pass++) {
			int[] next = treeFirst.clone();
			for (int t = 0; t < trees; t++) {
				for (int cv = Math.max(0, tv[t] - WIDE >> 4); cv <= Math.min(chunks - 1, tv[t] + WIDE >> 4); cv++) {
					for (int cu = Math.max(0, tu[t] - WIDE >> 4); cu <= Math.min(chunks - 1, tu[t] + WIDE >> 4); cu++) {
						int c = cv * chunks + cu;
						if (pass == 0) {
							treeFirst[c + 1]++;
						} else {
							of[next[c]++] = t;
							highest[c] = (short) Math.max(highest[c], height(tu[t], tv[t]) + th[t] + 2);
						}
					}
				}
			}
			if (pass == 0) {
				for (int c = 0; c < chunks * chunks; c++) {
					treeFirst[c + 1] += treeFirst[c];
				}
				of = new int[treeFirst[chunks * chunks]];
			}
		}
		treeOf = of;
	}

	/** How far a tree's branches reach. */
	private static final int WIDE = 5;

	private short[] tops() {
		short[] most = new short[chunks * chunks];
		for (int c = 0; c < most.length; c++) {
			int h = 0;
			for (int i = first[c]; i < first[c + 1]; i++) {
				h = Math.max(h, from[i] + (length[i] & 255));
			}
			most[c] = (short) h;
		}
		return most;
	}

	private static String text(DataInputStream in) throws IOException {
		byte[] b = new byte[in.readShort()];
		in.readFully(b);
		return new String(b, StandardCharsets.UTF_8);
	}

	/** Shorts whose low bytes all come before their high ones. */
	private static short[] halves(DataInputStream in, int n) throws IOException {
		byte[] lo = in.readNBytes(n), hi = in.readNBytes(n);
		short[] a = new short[n];
		for (int i = 0; i < n; i++) {
			a[i] = (short) ((hi[i] & 255) << 8 | lo[i] & 255);
		}
		return a;
	}

	/** The castle coordinates of the north-west corner. */
	static final int X0 = -288, Z0 = -256;

	/** Today's Latveria. */
	public static LatveriaPlan get() {
		LatveriaPlan p = now;
		if (p == null) {
			synchronized (LatveriaPlan.class) {
				p = now;
				if (p == null) {
					now = p = read("latveria2.bin", LatveriaPlan::new);
				}
			}
		}
		return p;
	}

	/** The one before: older worlds still have it, and Battleworld's castle is a copy of its. */
	public static LatveriaPlan first() {
		LatveriaPlan p = before;
		if (p == null) {
			synchronized (LatveriaPlan.class) {
				p = before;
				if (p == null) {
					before = p = read("latveria.bin", in -> new LatveriaPlan(in, LatveriaPlaces.first()));
				}
			}
		}
		return p;
	}

	private interface Reader {
		LatveriaPlan read(DataInputStream in) throws IOException;
	}

	private static LatveriaPlan read(String file, Reader reader) {
		try (InputStream raw = LatveriaPlan.class.getResourceAsStream("/data/projecthero/" + file); DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16))) {
			return reader.read(in);
		} catch (IOException | NullPointerException e) {
			throw new IllegalStateException("Latveria's plan can't be read", e);
		}
	}

	private static short[] shorts(DataInputStream in, int n) throws IOException {
		short[] a = new short[n];
		byte[] b = in.readNBytes(n * 2);
		for (int i = 0; i < n; i++) {
			a[i] = (short) ((b[i * 2] & 255) << 8 | b[i * 2 + 1] & 255);
		}
		return a;
	}

	/** Names in the files that were no block. */
	private static int broken;

	private static BlockState parse(String s) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
		} catch (CommandSyntaxException e) {
			broken++;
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

	public boolean in(int u, int v) {
		return u >= 0 && v >= 0 && u < size && v < size;
	}

	/** The ground's height (its highest block). */
	public int height(int u, int v) {
		return height[v * size + u];
	}

	/** 0 in the land, 255 where the old land lies untouched. */
	public int blend(int u, int v) {
		return blend[v * size + u] & 255;
	}

	/** Under the castle, its rock and its bridge nobody breaks or builds anything. */
	public boolean guarded(int u, int v) {
		return guarded[v * size + u] != 0 || LatveriaLab.covers(this, u, v);
	}

	byte top(int u, int v) {
		return top[v * size + u];
	}

	/** Above everything that is built or grows in this chunk of the land. */
	int highest(int cu, int cv) {
		return Math.max(highest[cv * chunks + cu], LatveriaLab.near(this, cu, cv) ? LatveriaLab.top(this) : 0);
	}

	/** One of the entries of the list, at this place. */
	private BlockState state(int i, int u, int y, int v) {
		BlockState[] of = states[i];
		if (of.length == 1) {
			return of[0];
		}
		double q = hash(u, y, v) * 100;
		int k = 0;
		while (k < of.length - 1 && (q -= share[i][k]) >= 0) {
			k++;
		}
		return of[k];
	}

	/** Everything built or growing in one chunk by column ({@code v << 4 | u}) and height above {@code low}; null = nothing there. */
	void fill(int cu, int cv, int low, BlockState[] cells) {
		int c = cv * chunks + cu, u0 = cu << 4, v0 = cv << 4;
		for (int i = treeFirst[c]; i < treeFirst[c + 1]; i++) {
			int t = treeOf[i], g = height(tu[t], tv[t]);
			for (int v = Math.max(v0, tv[t] - WIDE); v <= Math.min(v0 + 15, tv[t] + WIDE); v++) {
				for (int u = Math.max(u0, tu[t] - WIDE); u <= Math.min(u0 + 15, tu[t] + WIDE); u++) {
					if (blend(u, v) > 0) {
						continue;
					}
					for (int y = Math.max(g + 1, height(u, v) + 1); y <= g + th[t] + 2; y++) {
						int at = y - low << 8 | (v & 15) << 4 | u & 15;
						if (at >= 0 && at < cells.length && !tree(cells[at])) {
							BlockState s = part(tu[t], tv[t], th[t], u - tu[t], y - g, v - tv[t]);
							if (s != null) {
								cells[at] = s;
							}
						}
					}
				}
			}
		}
		for (int i = first[c]; i < first[c + 1]; i++) {
			int col = column[i] & 255, u = u0 + (col & 15), v = v0 + (col >> 4), y0 = from[i] - low, n = length[i] & 255;
			for (int y = Math.max(0, y0); y < y0 + n; y++) {
				int at = y << 8 | col;
				if (at < cells.length) {
					BlockState s = state(state[i], u, y + low, v);
					if (!s.isAir() || !tree(cells[at])) {
						cells[at] = s;
					}
				}
			}
		}
		if (!LatveriaLab.near(this, cu, cv)) {
			return;
		}
		int top = LatveriaLab.top(this);
		for (int col = 0; col < 256; col++) {
			int u = u0 + (col & 15), v = v0 + (col >> 4);
			for (int y = low; LatveriaLab.covers(this, u, v) && y <= top && (y - low << 8 | col) < cells.length; y++) {
				BlockState lab = LatveriaLab.at(this, u, y, v);
				if (lab != null) {
					cells[y - low << 8 | col] = lab;
				}
			}
		}
	}

	private static final BlockState LOG = Blocks.SPRUCE_LOG.defaultBlockState(), LEAF = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), SNOW1 = Blocks.SNOW.defaultBlockState(),
			SNOW2 = SNOW1.setValue(SnowLayerBlock.LAYERS, 2);

	private static boolean tree(BlockState s) {
		return s == LOG || s == LEAF;
	}

	/** Which part of a fir {@code h} high with its trunk at {@code tu, tv} is {@code u, y, v} from it (y 1: on the ground), or null. The same as {@code trees.js}. */
	private static BlockState part(int tu, int tv, int h, int u, int y, int v) {
		if (u == 0 && v == 0 && y < h) {
			return LOG;
		}
		if (leaf(tu, tv, h, u, y, v)) {
			return LEAF;
		}
		return y > 1 && leaf(tu, tv, h, u, y - 1, v) && hash(tu + u, y + 9, tv + v) < 0.62 ? hash(tu + u, y + 5, tv + v) < 0.6 ? SNOW1 : SNOW2 : null;
	}

	private static boolean leaf(int tu, int tv, int h, int u, int y, int v) {
		if (y < (h > 11 ? 4 : 2) || y > h + 1) {
			return false;
		}
		int top = h + 1 - y;
		double r = Math.min(top * (h > 11 ? 0.3 : 0.42) * (y % 2 != 0 ? 1 : 0.66) + 0.45, h > 11 ? 4.6 : 3.4), l = Math.sqrt(u * u + v * v);
		return l <= r && !(l > r - 0.7 && l > 1 && hash(tu + u, y, tv + v) < 0.16);
	}

	/** What is built at a place (air counts), or null. */
	private BlockState built(int u, int y, int v) {
		BlockState lab = LatveriaLab.covers(this, u, v) ? LatveriaLab.at(this, u, y, v) : null;
		if (lab != null) {
			return lab;
		}
		int c = (v >> 4) * chunks + (u >> 4), col = (v & 15) << 4 | u & 15;
		int lo = first[c], hi = first[c + 1];
		while (lo < hi) {
			int mid = lo + hi >>> 1, k = column[mid] & 255;
			if (k < col || k == col && from[mid] + (length[mid] & 255) <= y) {
				lo = mid + 1;
			} else {
				hi = mid;
			}
		}
		BlockState s = lo < first[c + 1] && (column[lo] & 255) == col && from[lo] <= y ? state(state[lo], u, y, v) : null;
		if ((s == null || s.isAir()) && y > height(u, v)) {
			for (int i = treeFirst[c]; i < treeFirst[c + 1]; i++) {
				int t = treeOf[i], g = height(tu[t], tv[t]);
				if (Math.abs(u - tu[t]) <= WIDE && Math.abs(v - tv[t]) <= WIDE && y > g && y <= g + th[t] + 2) {
					BlockState p = part(tu[t], tv[t], th[t], u - tu[t], y - g, v - tv[t]);
					if (p != null) { // wood before snow, else the last one, as in fill
						s = p;
						if (tree(p)) {
							break;
						}
					}
				}
			}
		}
		return s;
	}

	/** What lies over the ground where nothing is built: water, a little snow, air. */
	BlockState over(int u, int y, int v, int h) {
		if (!old && y > h) {
			if (y <= WATER_Y && top(u, v) == WATER) {
				return Blocks.WATER.defaultBlockState();
			}
			int n = y == h + 1 ? layers[v * size + u] : 0;
			if (n > 0) {
				return SNOW1.setValue(SnowLayerBlock.LAYERS, n);
			}
		}
		return AIR;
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
			return over(u, y, v, h);
		}
		return y < (guarded(u, v) ? lowest : h - 10) ? null : ground(u, y, v, h);
	}

	static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** The ground itself, {@code h} high here: snow over layers of grey rock. */
	BlockState ground(int u, int y, int v, int h) {
		byte t = top(u, v);
		int deep = h - y;
		if (!old) {
			return soil(u, y, v, h, t, deep).defaultBlockState();
		}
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

	/** Today's ground; the same as {@code ground} in {@code core.js}. Rock that no side of the hill shows is plain. */
	private Block soil(int u, int y, int v, int h, byte t, int deep) {
		if (t == SNOW && deep < 2) {
			return Blocks.SNOW_BLOCK;
		}
		if (deep == 0) {
			double q = hash(u, 3, v);
			switch (t) {
				case ROAD:
					return q < 0.4 ? Blocks.GRAVEL : q < 0.65 ? Blocks.COBBLESTONE : q < 0.85 ? Blocks.PACKED_MUD : Blocks.COARSE_DIRT;
				case YARD:
					return q < 0.45 ? Blocks.STONE_BRICKS : q < 0.75 ? Blocks.COBBLESTONE : q < 0.9 ? Blocks.ANDESITE : Blocks.CRACKED_STONE_BRICKS;
				case ICE:
					return q < 0.7 ? Blocks.PACKED_ICE : Blocks.ICE;
				case WATER:
					return q < 0.6 ? Blocks.GRAVEL : Blocks.STONE;
				case STREET:
					return q < 0.46 ? Blocks.COBBLESTONE : q < 0.62 ? Blocks.ANDESITE : q < 0.76 ? Blocks.STONE : q < 0.88 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRAVEL;
				case FOREST:
					return noise(u * 0.2, v * 0.2) < 0.34 ? Blocks.COARSE_DIRT : Blocks.PODZOL;
				case SCREE:
					return q < 0.4 ? Blocks.GRAVEL : q < 0.7 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF;
				case FIELD:
					return (u + (v >> 5)) % 4 == 0 ? Blocks.PACKED_MUD : q < 0.7 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT;
				default:
			}
		}
		if (deep < 4 && (t == FOREST || t == FIELD)) {
			return Blocks.DIRT;
		}
		if (deep > 9 && u > 0 && v > 0 && u < size - 1 && v < size - 1) {
			int i = v * size + u, side = Math.min(Math.min(height[i - 1], height[i + 1]), Math.min(height[i - size], height[i + size]));
			if (y < side - 3) {
				return hash(u >> 2, y >> 1, v >> 2) < 0.6 ? Blocks.DEEPSLATE : Blocks.TUFF;
			}
		}
		double k = noise(u * 0.045 + y * 0.03, v * 0.045 - y * 0.075) * 0.75 + noise(u * 0.16 - y * 0.11, v * 0.16 + y * 0.19) * 0.25 + (hash(u, y, v) - 0.5) * 0.16;
		return k < 0.3 ? Blocks.DEEPSLATE : k < 0.44 ? Blocks.COBBLED_DEEPSLATE : k < 0.6 ? Blocks.TUFF : k < 0.78 ? Blocks.ANDESITE : Blocks.STONE;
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

	/** Tests: in how many places of these chunks {@link #at} says something else than {@link #fill} lays. */
	public int disagreements(int[][] of) {
		int wrong = 0;
		for (int[] c : of) {
			int high = highest(c[0], c[1]);
			BlockState[] cells = new BlockState[high - lowest + 1 << 8];
			fill(c[0], c[1], lowest, cells);
			for (int k = 0; k < cells.length; k++) {
				int u = (c[0] << 4) + (k & 15), v = (c[1] << 4) + (k >> 4 & 15), y = lowest + (k >> 8);
				if (cells[k] != null && blend(u, v) == 0 && at(u, y, v) != cells[k]) {
					wrong++;
				}
			}
		}
		for (int[] c : chests) {
			wrong += at(c[0], c[1], c[2]).is(Blocks.CHEST) ? 0 : 1;
		}
		return wrong;
	}

	/** Tests: every name in the plan was a real block. */
	public boolean complete() {
		return broken == 0;
	}
}
