package com.projecthero.mod.hideout.puzzle;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hideout.puzzle.PuzzleLockBlock.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: the puzzle wing every Tier 3 hideout gets -- a puzzle room and, behind its gate, a secret room with a bonus
 * chest. Drawn in its own frame and handed to a {@link Sink} (a hideout canvas or a space template piece):
 *
 * <pre>
 *   x -4..4 (x = 4 is the door wall), y 0 floor .. 5 ceiling, z 0..16
 *   secret room   interior x -3..3, z 1..6     bonus chest at (0, 1, 2)
 *   gate wall     z 7, the gate x -1..1, y 1..3 (cleared by the {@link PuzzleLockBlock})
 *   puzzle room   interior x -3..3, z 8..15    door at (4, 1..2, 12)
 * </pre>
 *
 * {@link Puzzle} picks what is in the puzzle room; every write goes through the frame's rotation.
 */
public final class PuzzleWing {
	public static final int DOOR_X = 4;
	public static final int DOOR_Z = 12;

	/** The puzzle in the room (the lock's {@link Kind} plus how its inputs are dressed). */
	public enum Puzzle {
		/** levers set by the lit candles under them. */
		LEVERS(Kind.LEVERS),
		/** each lever flips two lamps: light all four (a small redstone lock). */
		LIGHTS(Kind.LIGHTS),
		/** pressure plates stepped in candle order; a wrong step fires arrows. */
		PLATES(Kind.PLATES),
		/** a target block high on the gate wall: shoot it (a bow and arrows in the corner barrel). */
		TARGET(Kind.POWER),
		/** a bookshelf room: one "bookshelf" is the lock, with a button on it. */
		HIDDEN(Kind.POWER);

		public final Kind kind;

		Puzzle(Kind kind) {
			this.kind = kind;
		}
	}

	/** Where the wing's blocks go. Coordinates and states are the caller's local ones. */
	public interface Sink {
		void set(int x, int y, int z, BlockState state);

		BlockPos world(int x, int y, int z);

		/** The block entity at a local spot, or null if it is outside what is being generated now. */
		BlockEntity blockEntity(int x, int y, int z);

		void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table);
	}

	/** The blocks a wing is dressed in. */
	public record Palette(BlockState wall, BlockState floor, BlockState trim, BlockState accent, BlockState light, Block sign) {
	}

	/** The world positions a wing ended up with (tests and the film harness read them). */
	public record Built(BlockPos lock, BlockPos chest, List<BlockPos> inputs, BlockPos gateMin, BlockPos gateMax, BlockPos door) {
	}

	private final Sink sink;
	private final int ox, oy, oz;
	private final Rotation rot;

	private PuzzleWing(Sink sink, int ox, int oy, int oz, Rotation rot) {
		this.sink = sink;
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
		this.rot = rot;
	}

	/** The bonus chest's loot. */
	public static final String SECRET_TABLE = "chests/hideout_secret";

	/**
	 * Draws a wing whose frame origin sits at caller-local {@code (ox, oy, oz)} turned by {@code rot}. The caller carves
	 * its own side of the doorway (the frame's door is at {@link #DOOR_X}, {@link #DOOR_Z}).
	 */
	public static Built build(Sink sink, int ox, int oy, int oz, Rotation rot, Palette p, Puzzle puzzle, long seed) {
		return new PuzzleWing(sink, ox, oy, oz, rot).draw(p, puzzle, seed);
	}

	// ---------------------------------------------------------------- frame -> caller

	private int cx(int x, int z) {
		return ox + switch (rot) {
			case CLOCKWISE_90 -> -z;
			case CLOCKWISE_180 -> -x;
			case COUNTERCLOCKWISE_90 -> z;
			default -> x;
		};
	}

	private int cz(int x, int z) {
		return oz + switch (rot) {
			case CLOCKWISE_90 -> x;
			case CLOCKWISE_180 -> -z;
			case COUNTERCLOCKWISE_90 -> -x;
			default -> z;
		};
	}

	private void set(int x, int y, int z, BlockState s) {
		sink.set(cx(x, z), oy + y, cz(x, z), s.rotate(rot));
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, s);
				}
			}
		}
	}

	private BlockPos world(int x, int y, int z) {
		return sink.world(cx(x, z), oy + y, cz(x, z));
	}

	private BlockEntity be(int x, int y, int z) {
		return sink.blockEntity(cx(x, z), oy + y, cz(x, z));
	}

	// ---------------------------------------------------------------- the wing

	private Built draw(Palette p, Puzzle puzzle, long seed) {
		BlockState air = Blocks.AIR.defaultBlockState();
		// shell, rooms, gate wall, doorway
		fill(-4, 0, 0, 4, 5, 16, p.wall());
		fill(-3, 1, 1, 3, 4, 6, air);
		fill(-3, 1, 8, 3, 4, 15, air);
		for (int x = -3; x <= 3; x++) {
			for (int z = 1; z <= 15; z++) {
				if (z != 7) {
					set(x, 0, z, (x == -3 || x == 3) && z > 7 ? p.trim() : p.floor());
				}
			}
		}
		fill(DOOR_X, 1, DOOR_Z, DOOR_X, 2, DOOR_Z, air);
		set(DOOR_X, 3, DOOR_Z, p.trim());
		BlockState gate = puzzle == Puzzle.HIDDEN ? Blocks.BOOKSHELF.defaultBlockState() : p.trim();
		fill(-1, 1, 7, 1, 3, 7, gate);
		if (puzzle != Puzzle.HIDDEN) {
			fill(-2, 1, 7, -2, 4, 7, p.accent()); // a frame round the gate
			fill(2, 1, 7, 2, 4, 7, p.accent());
			fill(-1, 4, 7, 1, 4, 7, p.accent());
		}
		// lights
		set(0, 5, 3, p.light());
		set(-2, 5, 11, p.light());
		set(2, 5, 14, p.light());

		// the secret room: the bonus chest, two stash barrels, a gold pile, candles
		sink.container(cx(0, 2), oy + 1, cz(0, 2), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH).rotate(rot),
				table(SECRET_TABLE));
		sink.container(cx(-3, 1), oy + 1, cz(-3, 1), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP),
				table("chests/vault_tier1"));
		sink.container(cx(3, 1), oy + 1, cz(3, 1), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP),
				table("chests/vault_tier1"));
		set(-3, 1, 6, Blocks.GOLD_BLOCK);
		set(-3, 2, 6, Blocks.RAW_GOLD_BLOCK);
		set(3, 1, 6, p.accent());
		set(3, 2, 6, candle(3, true));
		set(-1, 1, 1, candle(2, true));
		set(1, 1, 1, candle(4, true));
		BlockPos chest = world(0, 1, 2);

		// the puzzle
		java.util.Random r = new java.util.Random(seed);
		List<BlockPos> inputs = new ArrayList<>();
		BlockPos lock;
		int[] values = new int[0];
		List<BlockPos> lamps = new ArrayList<>();
		int lampStart = 0;
		List<BlockPos> slits = new ArrayList<>();
		int[] leverX = { -3, -2, 2, 3 };
		switch (puzzle) {
			case LEVERS -> {
				values = new int[4];
				int mask = 1 + r.nextInt(14); // never all down, never all up
				for (int i = 0; i < 4; i++) {
					values[i] = (mask >> i) & 1;
					set(leverX[i], 2, 8, lever());
					set(leverX[i], 1, 8, candle(1, values[i] == 1));
					inputs.add(world(leverX[i], 2, 8));
				}
				lock = lockAt(0, 4, 6);
				sign(p, 0, 4, 8, "levers");
			}
			case LIGHTS -> {
				int toggles = 1 + r.nextInt(14); // a start that the levers can solve, and not already solved
				lampStart = 0b1111;
				for (int i = 0; i < 4; i++) {
					if (((toggles >> i) & 1) == 1) {
						lampStart ^= 1 << i;
						lampStart ^= 1 << ((i + 1) % 4);
					}
				}
				if (lampStart == 0b1111) {
					lampStart = 0b0110;
				}
				for (int i = 0; i < 4; i++) {
					set(leverX[i], 2, 8, lever());
					inputs.add(world(leverX[i], 2, 8));
					set(leverX[i], 4, 7, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, ((lampStart >> i) & 1) == 1));
					lamps.add(world(leverX[i], 4, 7));
				}
				lock = lockAt(0, 4, 6);
				sign(p, 0, 3, 15, "lights");
			}
			case PLATES -> {
				int[][] spots = { { -2, 10 }, { 2, 10 }, { -2, 13 }, { 2, 13 } };
				values = new int[] { 0, 1, 2, 3 };
				for (int i = 3; i > 0; i--) {
					int j = r.nextInt(i + 1);
					int t = values[i];
					values[i] = values[j];
					values[j] = t;
				}
				for (int i = 0; i < 4; i++) {
					int x = spots[i][0], z = spots[i][1];
					set(x, 1, z, Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE);
					set(x < 0 ? -3 : 3, 1, z, candle(values[i] + 1, true));
					inputs.add(world(x, 1, z));
				}
				set(-4, 2, 11, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
				set(4, 2, 10, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST));
				slits.add(world(-4, 2, 11));
				slits.add(world(4, 2, 10));
				lock = lockAt(0, 4, 6);
				sign(p, 0, 4, 8, "plates");
			}
			case TARGET -> {
				set(2, 4, 7, Blocks.TARGET);
				lock = lockAt(2, 4, 6);

				set(-3, 1, 15, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
				if (be(-3, 1, 15) instanceof BarrelBlockEntity b) {
					b.setItem(0, new ItemStack(Items.BOW));
					b.setItem(1, new ItemStack(Items.ARROW, 8));
				}
				inputs.add(world(2, 4, 7));
				sign(p, 0, 3, 15, "target");
			}
			default -> { // HIDDEN
				fill(-4, 1, 8, -4, 4, 15, Blocks.BOOKSHELF.defaultBlockState());
				fill(-3, 1, 7, 3, 4, 7, Blocks.BOOKSHELF.defaultBlockState());
				fill(-3, 4, 7, 3, 4, 7, Blocks.BOOKSHELF.defaultBlockState());
				for (int z = 9; z <= 14; z += 5) {
					set(-3, 1, z, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
				}
				int lz = 10 + r.nextInt(4);
				lock = lockAt(-4, 2, lz);
				set(-3, 2, lz, Blocks.SPRUCE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL)
						.setValue(ButtonBlock.FACING, Direction.EAST));
				inputs.add(world(-3, 2, lz));
				set(2, 1, 14, Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
				sign(p, 3, 3, 15, "hidden");
			}
		}

		BlockPos gateMin = world(-1, 1, 7), gateMax = world(1, 3, 7);
		BlockPos lockLocal = lock;
		if (sinkEntity(lockLocal) instanceof PuzzleLockBlock.Entity e) {
			e.kind = puzzle.kind;
			e.inputs.clear();
			e.inputs.addAll(puzzle.kind == Kind.POWER ? List.of() : inputs);
			e.values = values;
			e.lamps.clear();
			e.lamps.addAll(lamps);
			e.lampStart = lampStart;
			e.arrowSlits.clear();
			e.arrowSlits.addAll(slits);
			e.gateMin = gateMin;
			e.gateMax = gateMax;
			e.setChanged();
		}
		return new Built(world(lockFrame[0], lockFrame[1], lockFrame[2]), chest, inputs, gateMin, gateMax, world(DOOR_X, 1, DOOR_Z));
	}

	private final int[] lockFrame = new int[3];

	private BlockPos lockAt(int x, int y, int z) {
		set(x, y, z, PuzzleBlocks.PUZZLE_LOCK.defaultBlockState());
		lockFrame[0] = x;
		lockFrame[1] = y;
		lockFrame[2] = z;
		return new BlockPos(x, y, z);
	}

	private BlockEntity sinkEntity(BlockPos frame) {
		return be(frame.getX(), frame.getY(), frame.getZ());
	}

	private static BlockState lever() {
		return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.SOUTH)
				.setValue(LeverBlock.POWERED, false);
	}

	private static BlockState candle(int n, boolean lit) {
		return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, n))).setValue(CandleBlock.LIT, lit);
	}

	/** A wall sign facing local +z (on the wall at z - 1) or, at z 15, facing -z, with the puzzle's four hint lines. */
	private void sign(Palette p, int x, int y, int z, String key) {
		Direction facing = z >= 15 ? Direction.NORTH : Direction.SOUTH;
		if (!(p.sign().defaultBlockState().hasProperty(WallSignBlock.FACING))) {
			return;
		}
		set(x, y, z, p.sign().defaultBlockState().setValue(WallSignBlock.FACING, facing));
		if (be(x, y, z) instanceof SignBlockEntity s) {
			SignText t = new SignText();
			for (int i = 0; i < 4; i++) {
				t = t.setMessage(i, Component.translatable("projecthero.puzzle.hint." + key + "." + (i + 1)));
			}
			if (s.getLevel() != null) {
				s.setText(t, true);
				s.setWaxed(true);
			} else {
				// v0.18.10: a sign placed during world generation has no level yet, and setText/setWaxed push a block
				// update through it (that crashed servers when a Symbiote Hive generated): write the fields directly
				com.projecthero.mod.mixin.SignBlockEntityAccessor a = (com.projecthero.mod.mixin.SignBlockEntityAccessor) s;
				a.projecthero$setFrontText(t);
				a.projecthero$setWaxed(true);
			}
			s.setChanged();
		}
	}

	private static ResourceKey<LootTable> table(String path) {
		return ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, com.projecthero.mod.ProjectHeroMod.id(path));
	}
}
