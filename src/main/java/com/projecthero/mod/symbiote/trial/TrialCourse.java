package com.projecthero.mod.symbiote.trial;

import com.projecthero.mod.symbiote.block.SymbioteBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the place inside the player's mind, all of it living Symbiote. Three rooms in a row along +Z from the slot's origin: the
 * broken way ({@link TrialState#RUN}), the round chamber where the dark copy waits ({@link TrialState#FACE}) and the light
 * ({@link TrialState#HOLD}). Everything here is plain numbers, so the rules work (and are tested) without the blocks.
 */
public final class TrialCourse {
	/** One stretch of ground: x and z from-to (blocks, both ends in), and the height of its top block. */
	public record Pad(int x0, int x1, int z0, int z1, int y) {
		boolean over(double x, double z, double margin) {
			return x >= x0 - margin && x <= x1 + 1 + margin && z >= z0 - margin && z <= z1 + 1 + margin;
		}
	}

	/** The way to the light. No gap is wider than two blocks and no step higher than one: a run and a normal jump clear all of it. */
	public static final Pad[] PADS = {
			new Pad(-4, 4, -5, 8, 0),
			new Pad(-3, 3, 10, 18, 0),
			new Pad(-3, 3, 19, 24, 1),
			new Pad(-3, 2, 27, 34, 1),
			new Pad(-1, 4, 37, 42, 1),
			new Pad(-1, 4, 43, 50, 2),
			new Pad(0, 2, 53, 62, 2),
			new Pad(-4, 4, 63, 70, 2),
			new Pad(-3, 3, 71, 74, 3),
			new Pad(-3, 3, 75, 78, 4),
			new Pad(-4, 1, 81, 88, 4),
			new Pad(-3, 2, 91, 96, 4),
			new Pad(-3, 3, 97, 99, 5),
			new Pad(-5, 5, 100, 110, 6),
	};
	/** Sparks of the player's own will on the way: x, height over the pad, z. Taking one gives will back and drives the tide back. */
	public static final double[][] SPARKS = {
			{ 0, 1, 6 }, { 2, 1, 15 }, { -2, 1, 22 }, { 0, 1, 31 }, { 3, 1, 40 }, { 0.5, 1, 48 }, { 1, 1, 58 }, { -3, 1, 67 }, { 2, 1, 77 }, { -2.5, 1, 85 },
			{ 1, 1, 94 },
	};

	/** Where spark {@code i} floats. */
	public static Vec3 spark(BlockPos origin, int i) {
		double[] s = SPARKS[i];
		return at(origin, s[0], PADS[Math.max(0, padAt(s[0] + 0.5, s[2]))].y + s[1], s[2]);
	}

	/** Where the run begins and where its light stands. */
	public static final double START_Z = 2.5, GOAL_Z = 105.5;
	/** Fallen this far under the ground they stood on last: caught, and set back. */
	public static final double FALL = 5.0;

	/** The dark copy's chamber: middle (z along the course) and how far from it the ground goes. */
	public static final int ARENA_Z = 170;
	public static final double ARENA_R = 11.0;

	/** The room of light: its middle, and how wide the light falls. */
	public static final int LIGHT_Z = 230;
	public static final double LIGHT_R = 3.0;
	/** Tendrils reach out of the wall of dark this far away. */
	public static final double DARK_R = 8.5;

	private TrialCourse() {
	}

	public static Vec3 at(BlockPos origin, double x, double y, double z) {
		return new Vec3(origin.getX() + 0.5 + x, origin.getY() + 1 + y, origin.getZ() + z);
	}

	/** The pad under (or right beside) a spot relative to the origin, or -1. */
	public static int padAt(double x, double z) {
		for (int i = 0; i < PADS.length; i++) {
			if (PADS[i].over(x, z, 0.35)) {
				return i;
			}
		}
		return -1;
	}

	/** Where someone who fell is set down again: the near end of pad {@code i}. */
	public static Vec3 padStart(BlockPos origin, int i) {
		Pad p = PADS[Math.max(0, i)];
		return at(origin, (p.x0 + p.x1) / 2.0, p.y, i <= 0 ? START_Z : p.z0 + 1.5);
	}

	// ---------------------------------------------------------------- building it

	/** Bumped when the look changes: an older place is built over. */
	private static final int LOOK = 3;

	/** Builds the rooms at {@code o} unless they already stand there (nothing in the mind can be broken). */
	static void build(ServerLevel level, BlockPos o) {
		BlockPos mark = o.offset(0, -40, 0);
		if (level.getBlockState(mark).is(Blocks.LIGHT) && level.getBlockState(mark).getValue(LightBlock.LEVEL) == LOOK) {
			return;
		}
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		// the way: a long throat, open at neither end
		for (int z = -14; z <= 124; z++) {
			double end = z < -6 ? (-6 - z) / 8.0 : z > 116 ? (z - 116) / 8.0 : 0;
			double shrink = Math.sqrt(Math.max(0, 1 - end * end));
			double rise = Math.max(0, Math.min(6, z / 17.0));
			for (int x = -18; x <= 18; x++) {
				for (int y = -14; y <= 26; y++) {
					double d = Math.sqrt(x * x + (y - 5 - rise) * (y - 5 - rise)) + 1.6 * wave(x, y, z);
					if (shrink < 0.15 ? d < 14.5 : d >= 13.0 * shrink && d < 13.0 * shrink + 1.6) {
						set(level, p, o, x, y, z, wall(x, y, z));
					}
				}
			}
		}
		for (Pad pad : PADS) {
			for (int x = pad.x0; x <= pad.x1; x++) {
				for (int z = pad.z0; z <= pad.z1; z++) {
					boolean edge = x == pad.x0 || x == pad.x1 || z == pad.z0 || z == pad.z1;
					set(level, p, o, x, pad.y, z, z == pad.z0 || z == pad.z1 || edge && hash(x, pad.y, z) < 0.62 ? vein() : flesh());
					int deep = 1 + (int) (hash(x * 3, 7, z * 5) * (edge ? 2.2 : 5));
					for (int k = 1; k <= deep; k++) {
						set(level, p, o, x, pad.y - k, z, wall(x, pad.y - k, z));
					}
				}
			}
		}
		// strings of it hang and stand beside the way
		for (int i = 0; i < 46; i++) {
			int z = 4 + (int) (hash(i, 1, 9) * 108);
			int x = (hash(i, 2, 9) < 0.5 ? -1 : 1) * (7 + (int) (hash(i, 3, 9) * 4));
			boolean hang = hash(i, 4, 9) < 0.6;
			int len = 3 + (int) (hash(i, 5, 9) * 9);
			for (int k = 0; k < len; k++) {
				set(level, p, o, x, hang ? 17 - k : -7 + k, z, wall(x, k, z));
			}
		}
		light(level, p, o, 0, 9, 105, 15);
		light(level, p, o, 0, 10, 100, 9);
		light(level, p, o, 0, 6, 2, 7);
		// the round chambers
		dome(level, p, o, ARENA_Z, 12.6, 4);
		dome(level, p, o, LIGHT_Z, 10.6, 5);
		for (int a = 0; a < 6; a++) {
			double t = a * Math.PI / 3;
			light(level, p, o, (int) Math.round(Math.cos(t) * 7), 4, ARENA_Z + (int) Math.round(Math.sin(t) * 7), 13);
		}
		light(level, p, o, 0, 7, LIGHT_Z, 15);
		light(level, p, o, 0, 3, LIGHT_Z, 12);
		set(level, p, o, 0, -40, 0, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LOOK));
	}

	/** A dome over a round floor whose veins run in from the edge. */
	private static void dome(ServerLevel level, BlockPos.MutableBlockPos p, BlockPos o, int cz, double r, int arms) {
		int n = (int) r + 3;
		for (int x = -n; x <= n; x++) {
			for (int z = -n; z <= n; z++) {
				double flat = Math.sqrt(x * x + z * z);
				for (int y = -3; y <= n; y++) {
					double d = Math.sqrt(flat * flat + y * y) + 1.4 * wave(x, y, z + cz);
					if (y > 0 && d >= r && d < r + 1.7 || y <= 0 && y >= -2 && flat < r + 1.5) {
						double turn = Math.atan2(z, x) + flat * 0.16;
						boolean arm = y == 0 && flat > 1.5 && Math.abs(Math.sin(turn * arms / 2.0)) < 0.75 / flat;
						set(level, p, o, x, y, cz + z, arm ? vein() : y == 0 ? flesh() : wall(x, y, cz + z));
					}
				}
			}
		}
	}

	private static void light(ServerLevel level, BlockPos.MutableBlockPos p, BlockPos o, int x, int y, int z, int power) {
		set(level, p, o, x, y, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, power));
	}

	private static void set(ServerLevel level, BlockPos.MutableBlockPos p, BlockPos o, int x, int y, int z, BlockState s) {
		level.setBlock(p.set(o.getX() + x, o.getY() + y, o.getZ() + z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	private static BlockState flesh() {
		return SymbioteBlocks.LIVING_SYMBIOTE.defaultBlockState();
	}

	private static BlockState vein() {
		return SymbioteBlocks.LIVING_SYMBIOTE_VEIN.defaultBlockState();
	}

	/** Mostly dark, with thin wandering veins. */
	private static BlockState wall(int x, int y, int z) {
		double v = Math.sin(x * 0.31 + Math.sin(z * 0.17) * 2.1) + Math.sin(y * 0.37 + Math.sin(z * 0.11 + x * 0.2) * 2.4);
		return Math.abs(v) < 0.09 && hash(x, y, z) < 0.8 ? vein() : flesh();
	}

	private static double wave(int x, int y, int z) {
		return Math.sin(x * 0.55 + z * 0.23) * Math.cos(y * 0.5 - z * 0.31);
	}

	private static double hash(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 42317861L;
		h = h * h * 42317861L + h * 11L;
		return (h >> 16 & 0xFFFF) / 65536.0;
	}
}
