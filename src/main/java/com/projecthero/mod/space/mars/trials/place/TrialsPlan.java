package com.projecthero.mod.space.mars.trials.place;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: where everything is. The Trials have their own dimension with one <b>slot</b> per team, {@link #SPACING}
 * blocks apart along X; a slot holds the whole arena with the prison under its south stands. All positions here are local to the
 * slot's middle (the centre of the arena floor is 0, {@link #FLOOR}, 0); {@link #origin} turns them into world positions.
 *
 * <pre>
 *   r 0..80     the fighting floor (feet at Y 64); under it the Pit (r 58, feet at Y 12)
 *   r 80..84    the wall, 14 high, with 8 gates (0 south, then clockwise; 4 is the great gate, north, under the ruler's box)
 *   r 84..156   three tiers of stands with arcades between them
 *   r 156..164  the colonnade; over everything the dome, up to Y 196
 *   the lift    x 0, z 68: from the lift hall (feet Y 30) up through the floor
 *   the prison  z 60..160, feet Y 30
 * </pre>
 */
public final class TrialsPlan {
	public static final ResourceKey<Level> TRIALS = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("trials"));

	public static final int SPACING = 4096;
	public static final int MAX_SLOTS = 256;
	/** Feet height on the fighting floor. */
	public static final int FLOOR = 64;
	public static final int FLOOR_R = 80;
	public static final int WALL_TOP = 77;
	public static final int OUTER_R = 164;
	/** Rock out to here, nothing beyond. */
	public static final int ROCK_R = 178;
	public static final int DOME = 196;
	public static final int PIT_R = 58;
	/** Feet height on the Pit's floor. */
	public static final int PIT_FLOOR = 12;

	/** Feet height in the prison. */
	public static final int PRISON = 30;
	public static final int LIFT_Z = 68;
	public static final double LIFT_R = 5.3;

	public static final int GATES = 8;
	public static final int CELLS = 16;

	private TrialsPlan() {
	}

	public static int slotOf(double worldX) {
		return Mth.floor((worldX + SPACING / 2.0) / SPACING);
	}

	public static int originX(int slot) {
		return slot * SPACING;
	}

	public static Vec3 world(int slot, double x, double y, double z) {
		return new Vec3(originX(slot) + x, y, z);
	}

	public static BlockPos blockPos(int slot, int x, int y, int z) {
		return new BlockPos(originX(slot) + x, y, z);
	}

	public static Vec3 local(Vec3 world) {
		return new Vec3(world.x - originX(slotOf(world.x)), world.y, world.z);
	}

	// ---- angles: 0 is south (+Z), clockwise seen from above (west is 90) ----

	public static double gateAngle(int gate) {
		return gate * Math.PI / 4;
	}

	public static Vec3 polar(double r, double angle, double y) {
		return new Vec3(-Math.sin(angle) * r, y, Math.cos(angle) * r);
	}

	/** The yaw of somebody at this angle looking at the middle. */
	public static float inwardYaw(double angle) {
		return Mth.wrapDegrees((float) Math.toDegrees(angle) + 180f);
	}

	public static int gateHalfWidth(int gate) {
		return gate == 4 ? 10 : 5;
	}

	public static int gateHeight(int gate) {
		return gate == 4 ? 24 : 10;
	}

	// ---- spots ----

	/** Feet position in a cell: 8 on each side of the aisle, west then east, from the yard's end. */
	public static Vec3 cell(int i) {
		int n = Math.floorMod(i, CELLS);
		int side = n % 2 == 0 ? -1 : 1;
		int row = n / 2 % 4;
		int up = n / 8;
		return new Vec3(side * 9.5 + 0.5, PRISON + up * 6, 122.5 + row * 7);
	}

	public static float cellYaw(int i) {
		return Math.floorMod(i, CELLS) % 2 == 0 ? -90f : 90f;
	}

	/** Where the fallen watch from: the balcony over the team's gate. */
	public static Vec3 balcony(int i) {
		return new Vec3(0.5 + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2 % 4) * 1.5, 80, switch (i / 8 % 3) {
			case 0 -> 84.5;
			case 1 -> 82.5;
			default -> 88.5; // between the benches
		});
	}

	/** The drag's path (slot-local), from the dark end of the tunnel (0) to the cell block's back door (1). */
	public static Vec3 drag(double k) {
		double a = Mth.lerp(k, Math.toRadians(34), Math.toRadians(0));
		double r = 157;
		return new Vec3(-Math.sin(a) * r, PRISON + 4 * Math.pow(1 - k, 1.5), Math.cos(a) * r);
	}

	/** Anywhere a prisoner may be: the prison's rooms, the lift's shaft. */
	public static boolean inPrison(Vec3 l) {
		return l.y > PRISON - 2 && l.y < PRISON + 16 && l.z > LIFT_Z - 12 && l.z < 164 && Math.abs(l.x) < 100 && l.x * l.x + l.z * l.z < 166 * 166;
	}

	/** Anywhere a fighter may be: over the floor, the stands, in the gates and (after the collapse) the Pit. */
	public static boolean inArena(Vec3 l, boolean collapsed) {
		double r = Math.sqrt(l.x * l.x + l.z * l.z);
		if (l.y >= FLOOR - 3) {
			return r < 158 && l.y < DOME + 2;
		}
		return collapsed && r < PIT_R + 4 && l.y > PIT_FLOOR - 3;
	}

	public static boolean inBalcony(Vec3 l) {
		return Math.abs(l.x) < 8.5 && l.z > 80 && l.z < 98 && l.y > 78 && l.y < 90;
	}
}
