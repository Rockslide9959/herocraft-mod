package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: one chunk's worth of city being drawn. Everything is drawn with world coordinates and whatever falls outside the chunk is
 * dropped, so a building that crosses chunks is simply drawn once for each of them. Null = leave the ground as it is.
 */
final class Canvas {
	static final int LOW = MarsDeep.BOTTOM, HIGH = 208;
	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	final int x0, z0;
	final BlockState[] b = new BlockState[(HIGH - LOW) << 8];
	final List<CompoundTag> entities = new ArrayList<>();
	/** The highest Y written. */
	int top = LOW;

	Canvas(int chunkX, int chunkZ) {
		x0 = chunkX << 4;
		z0 = chunkZ << 4;
	}

	boolean in(int x, int z) {
		return (x - x0 & ~15 | z - z0 & ~15) == 0;
	}

	void set(int x, int y, int z, BlockState s) {
		int lx = x - x0, lz = z - z0;
		if (((lx | lz) & ~15) == 0 && y > LOW + 2 && y < HIGH) {
			b[(y - LOW) << 8 | lz << 4 | lx] = s;
			if (y > top) {
				top = y;
			}
		}
	}

	/** What was drawn here, or null (the ground, or outside this chunk). */
	BlockState get(int x, int y, int z) {
		int lx = x - x0, lz = z - z0;
		return ((lx | lz) & ~15) == 0 && y >= LOW && y < HIGH ? b[(y - LOW) << 8 | lz << 4 | lx] : null;
	}

	boolean free(int x, int y, int z) {
		BlockState s = get(x, y, z);
		return s != null && s.isAir();
	}

	void fill(int ax, int ay, int az, int bx, int by, int bz, BlockState s) {
		for (int x = Math.max(ax, x0); x <= Math.min(bx, x0 + 15); x++) {
			for (int z = Math.max(az, z0); z <= Math.min(bz, z0 + 15); z++) {
				for (int y = ay; y <= by; y++) {
					set(x, y, z, s);
				}
			}
		}
	}

	boolean touches(int ax, int az, int bx, int bz) {
		return bx >= x0 && ax <= x0 + 15 && bz >= z0 && az <= z0 + 15;
	}

	void loot(int x, int y, int z, BlockState chest, String table, long seed) {
		if (!in(x, z)) {
			return;
		}
		set(x, y, z, chest);
		CompoundTag t = new CompoundTag();
		t.putString("id", chest.is(Blocks.BARREL) ? "minecraft:barrel" : "minecraft:chest");
		t.putInt("x", x);
		t.putInt("y", y);
		t.putInt("z", z);
		t.putString("LootTable", ProjectHeroMod.MOD_ID + ":chests/" + table);
		t.putLong("LootTableSeed", seed);
		entities.add(t);
	}

	/** Drawing in a building's own frame: x to the right, z towards its front. */
	static final class Frame {
		final Canvas c;
		final int ox, oy, oz;
		final Rotation rot;

		/** (ox, oz) is the world spot of local (0, 0); {@code turns}: 0 the front faces south, 1 west, 2 north, 3 east. */
		Frame(Canvas c, int ox, int oy, int oz, int turns) {
			this.c = c;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.rot = Rotation.values()[turns & 3];
		}

		int x(int x, int z) {
			return ox + switch (rot) {
				case NONE -> x;
				case CLOCKWISE_90 -> -z;
				case CLOCKWISE_180 -> -x;
				case COUNTERCLOCKWISE_90 -> z;
			};
		}

		int z(int x, int z) {
			return oz + switch (rot) {
				case NONE -> z;
				case CLOCKWISE_90 -> x;
				case CLOCKWISE_180 -> -z;
				case COUNTERCLOCKWISE_90 -> -x;
			};
		}

		void set(int x, int y, int z, BlockState s) {
			int wx = x(x, z), wz = z(x, z);
			if (c.in(wx, wz)) {
				c.set(wx, oy + y, wz, rot == Rotation.NONE || s.getValues().isEmpty() ? s : s.rotate(rot));
			}
		}

		void fill(int ax, int ay, int az, int bx, int by, int bz, BlockState s) {
			BlockState r = rot == Rotation.NONE || s.getValues().isEmpty() ? s : s.rotate(rot);
			int p = x(ax, az), q = x(bx, bz), u = z(ax, az), v = z(bx, bz);
			c.fill(Math.min(p, q), oy + ay, Math.min(u, v), Math.max(p, q), oy + by, Math.max(u, v), r);
		}

		void loot(int x, int y, int z, BlockState s, String table, long seed) {
			c.loot(x(x, z), oy + y, z(x, z), s.rotate(rot), table, seed);
		}
	}
}
