package com.projecthero.mod.ironman.gantry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;

/**
 * v0.18.11 (approved from the film sheet, 2:24-2:36): the <b>walk-off</b> -- a line of Stark Gantry Floor running out from the middle
 * of a gantry takes the suit off while its wearer keeps walking. One stage per tile; the arms come up out of the tile just left.
 * Pure numbers read by the server (when a real stack moves), the renderer, the plates and the tests; it is run by the gantry's centre
 * tile ({@link StarkGantryFloorBlockEntity}, {@code MODE_WALK}).
 *
 * <p>Tiles count along the line: 0 = the gantry's centre, 1 and 2 its own front tiles, 3 .. {@link #LAST} the strip.
 */
public final class WalkOff {
	public static final int HELM = 0, ARMS = 1, FRONT = 2, BACK = 3, LEGS = 4, BOOTS = 5, STAGES = 6;
	/** The tile the boots stay in. */
	public static final int LAST = 6;
	/** Tiles needed beyond the gantry's edge. */
	public static final int STRIP = LAST - StarkGantry.HALF;

	/** A stage's own clock: the jaws have hold, the part is loose, it is under the floor, the tile is shut. */
	public static final int GRIP = 6, FREE = 10, DOWN = 20, END = 28;
	/** The fewest ticks between one stage and the next. */
	public static final int GAP = 8;
	/** The boots: clamped to the pad and opened over this many ticks (he may step out then); how long they take to sink; the end. */
	public static final int BOOTS_LOOSE = 8, SINK = 9, BOOTS_END = 16;

	/** His movement speed on the strip (0.1 = an ordinary walk; this is about 12 ticks a tile), and while the boots are clamped. */
	private static final double PACE = 0.038, CLAMPED = 0.006;
	private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath("projecthero", "gantry_walk_off_pace");
	private static final ResourceLocation NO_JUMP = ResourceLocation.fromNamespaceAndPath("projecthero", "gantry_walk_off_no_jump");

	private WalkOff() {
	}

	/** The progress along the line (tiles from the centre) at which stage {@code s} is due. */
	public static double due(int s) {
		return s == BOOTS ? LAST - 0.12 : s + 0.56;
	}

	/** The rack slot stage {@code s} takes plates of. */
	public static int slot(int s) {
		return s == HELM ? GantryTimeline.HEAD : s == LEGS ? GantryTimeline.LEGS : s == BOOTS ? GantryTimeline.FEET : GantryTimeline.CHEST;
	}

	/** Is there a clear line of floor to walk from {@code centre} toward {@code dir}? */
	public static boolean strip(BlockGetter level, BlockPos centre, Direction dir) {
		for (int i = 1; i <= LAST; i++) {
			BlockPos p = centre.relative(dir, i);
			if (!StarkGantry.isFloor(level, p) || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
					|| !level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Where the walk has got to: the tick each stage began (-1 = not yet), the tick he left the boots (-1), which slots come off. */
	public record State(int[] at, int out, int mask, boolean dome) {
		public boolean has(int stage) {
			return (mask & 1 << slot(stage)) != 0;
		}

		/** Ticks since stage {@code s} began; negative = it has not. */
		public float age(int s, float t) {
			return at[s] < 0 ? -1f : t - at[s];
		}

		/** Ticks since he stepped out of the boots; negative = he has not. */
		public float sinceOut(float t) {
			return out < 0 ? -1f : t - out;
		}

		/** The next stage to come, or {@link #STAGES}. */
		public int next() {
			for (int s = 0; s < STAGES; s++) {
				if (has(s) && at[s] < 0) {
					return s;
				}
			}
			return STAGES;
		}

		/** The latest stage begun, or -1. */
		public int latest() {
			for (int s = STAGES - 1; s >= 0; s--) {
				if (at[s] >= 0) {
					return s;
				}
			}
			return -1;
		}

		/** Is everything off and every tile shut? */
		public boolean over(float t) {
			if (next() < STAGES) {
				return false;
			}
			if (has(BOOTS) && (out < 0 || t - out < BOOTS_END)) {
				return false;
			}
			int l = latest();
			return l < 0 || l == BOOTS || t - at[l] >= END;
		}

		/** Is rack slot {@code slot}'s last plate off him at {@code t}: under the floor, or (when {@code cut} short) already loose? */
		public boolean off(int slot, float t, boolean cut) {
			if (slot == GantryTimeline.FEET) {
				return out >= 0 && (cut || t - out >= SINK);
			}
			int s = slot == GantryTimeline.HEAD ? HELM : slot == GantryTimeline.LEGS ? LEGS : BACK;
			return at[s] >= 0 && t - at[s] >= (cut ? FREE : DOWN);
		}
	}

	// ---------------- where a part is ----------------

	/** Per stage: how far it is drawn off the body first (out, up, back), and where it goes under the floor (sideways, down) -- blocks. */
	private static final float[][] WAY = {
			{ 0.30f, 0.10f, 0.05f, 0.04f, -2.20f }, // helmet halves
			{ 0.34f, 0.02f, 0.05f, -0.12f, -1.70f }, // sleeves
			{ 0.46f, 0.00f, -0.30f, 0.10f, -1.70f }, // chest plate halves: forward, open, and round him
			{ 0.00f, 0.03f, 0.30f, 0.00f, -1.70f }, // back and inner frame
			{ 0.24f, 0.00f, 0.04f, 0.10f, -0.95f } }; // leg shells

	/**
	 * How far stage {@code s}'s part has been carried off its place on the body (out to its own side, up, back; blocks, the wearer's
	 * frame), or null once it is under the floor. {@code p}, {@code lat}: where he is now (tiles along the line; blocks to his right of it),
	 * {@code side} 1 = right.
	 */
	public static float[] carry(int s, float a, double p, double lat, int side) {
		if (a < GRIP) {
			return new float[3];
		}
		if (a >= DOWN) {
			return null;
		}
		float[] w = WAY[s];
		float pull = GantryTimeline.smooth((a - GRIP) / 4f);
		// round behind him first, then down
		float h = GantryTimeline.smooth((a - FREE) / 6f), v = GantryTimeline.smooth((a - FREE - 3) / (DOWN - FREE - 3f));
		float out = Mth.lerp(v, w[0] * pull, w[3] - (float) lat * side);
		float up = Mth.lerp(v, w[1] * pull, w[4]);
		float back = Mth.lerp(h, w[2] * pull, (float) (p - s));
		return new float[] { out, up, back };
	}

	/** How far (0..1) the arms of stage {@code s} are up out of the floor. */
	public static float rise(float a) {
		return GantryTimeline.smooth((a - 1f) / 4f) * (1f - GantryTimeline.smooth((a - DOWN + 1) / 4f));
	}

	/** The panel over the tile of a stage: 0 shut .. 1 standing beside it ({@link GantryTimeline#slab}). */
	public static float hatch(float a) {
		return a < 0 ? 0f : GantryTimeline.clamp(a / 4.5f) * (1f - GantryTimeline.clamp((a - END + 7) / 6f));
	}

	/** How far (0..1) the boots and their pad are down. */
	public static float sunk(float sinceOut) {
		return sinceOut < 0f ? 0f : GantryTimeline.smooth(sinceOut / SINK);
	}

	/** The pad itself: down with the boots, then back up empty. */
	public static float pad(float sinceOut) {
		return sunk(sinceOut) * (1f - GantryTimeline.smooth((sinceOut - SINK) / 5f));
	}

	// ---------------- his pace ----------------

	/** Hold him to walking pace whatever else is on his speed; no jumping. */
	static void pace(ServerPlayer player, boolean clamped) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
		if (speed != null) {
			AttributeModifier mine = speed.getModifier(SLOW);
			double own = mine == null ? 0 : mine.amount();
			double free = speed.getValue() / (1 + own);
			double want = free < 1e-6 ? 0 : Math.min(0, (clamped ? CLAMPED : PACE) / free - 1);
			if (mine == null || Math.abs(want - own) > 0.01) {
				speed.removeModifier(SLOW);
				speed.addTransientModifier(new AttributeModifier(SLOW, want, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
		if (jump != null && !jump.hasModifier(NO_JUMP)) {
			jump.addTransientModifier(new AttributeModifier(NO_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Let him go. Also the safety net for a pace left behind with no removal running. */
	public static void release(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
		if (speed != null) {
			speed.removeModifier(SLOW);
		}
		if (jump != null) {
			jump.removeModifier(NO_JUMP);
		}
	}

	/** Is his pace held by a walk-off right now? */
	public static boolean paced(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		return speed != null && speed.hasModifier(SLOW);
	}
}
