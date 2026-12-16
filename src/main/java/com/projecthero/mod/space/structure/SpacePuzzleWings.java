package com.projecthero.mod.space.structure;

import com.projecthero.mod.hideout.puzzle.PuzzleBlocks;
import com.projecthero.mod.hideout.puzzle.PuzzleWing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: the puzzle wings of the two space hideouts, drawn in template coordinates after the template is placed.
 * <ul>
 * <li><b>Pirate Outpost</b>: under the hub (frame origin (21, 12, 13)), a hatch in the hub floor at (24, 18, 26) and a
 * ladder down; the lever puzzle; a crumbling-floor pit in front of the gate.</li>
 * <li><b>Crashed Ship</b>: in the ice under the cargo bay (frame origin (22, -5, 7)), a hatch in the deck at x 25, z 20;
 * the lamp (lights) puzzle; a fire-charge crossfire across the room.</li>
 * </ul>
 */
public final class SpacePuzzleWings {
	private SpacePuzzleWings() {
	}

	/** Builds the wing for a template id path, if it has one. Clipped to {@code box}. */
	public static void build(WorldGenLevel level, BoundingBox box, String path, StructurePlaceSettings settings, BlockPos templatePos) {
		Sink sink = new Sink(level, box, settings, templatePos);
		long seed = templatePos.asLong() ^ 0x5EC2E7L;
		switch (path) {
			case "space/pirate_outpost" -> pirate(sink, seed);
			case "space/crashed_ship" -> crashedShip(sink, seed);
			default -> {
			}
		}
	}

	/** Template-local spot of the pirate outpost's wing frame origin. */
	public static final BlockPos PIRATE_ORIGIN = new BlockPos(21, 12, 13);
	/** Template-local spot of the crashed ship's wing frame origin. */
	public static final BlockPos SHIP_ORIGIN = new BlockPos(22, -5, 7);

	private static void pirate(Sink s, long seed) {
		BlockPos o = PIRATE_ORIGIN;
		PuzzleWing.Palette p = new PuzzleWing.Palette(Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.DARK_OAK_PLANKS.defaultBlockState(),
				Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
				Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.SPRUCE_WALL_SIGN);
		PuzzleWing.build(s, o.getX(), o.getY(), o.getZ(), Rotation.NONE, p, PuzzleWing.Puzzle.LEVERS, seed);
		sealDoor(s, o, p.wall());
		// a pit in front of the gate: cracked tiles over magma
		for (int x = -1; x <= 1; x++) {
			for (int z = 9; z <= 10; z++) {
				s.set(o.getX() + x, o.getY() - 2, o.getZ() + z, Blocks.MAGMA_BLOCK.defaultBlockState());
				s.set(o.getX() + x, o.getY() - 1, o.getZ() + z, Blocks.AIR.defaultBlockState());
				s.set(o.getX() + x, o.getY(), o.getZ() + z, com.projecthero.mod.temple.block.TempleBlocks.CRUMBLING_FLOOR.defaultBlockState());
			}
		}
		// the hatch: a trapdoor in the hub floor, a ladder down the wing's corner
		int hx = o.getX() + 3, hz = o.getZ() + 13;
		s.set(hx, 18, hz, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
				.setValue(TrapDoorBlock.FACING, Direction.WEST));
		for (int y = o.getY() + 1; y <= 17; y++) {
			s.set(hx, y, hz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		}
	}

	private static void crashedShip(Sink s, long seed) {
		BlockPos o = SHIP_ORIGIN;
		PuzzleWing.Palette p = new PuzzleWing.Palette(Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.PRISMARINE_BRICKS.defaultBlockState(), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
				Blocks.WARPED_WALL_SIGN);
		PuzzleWing.build(s, o.getX(), o.getY(), o.getZ(), Rotation.NONE, p, PuzzleWing.Puzzle.LIGHTS, seed);
		sealDoor(s, o, p.wall());
		// a fire crossfire across the middle of the room
		int z = o.getZ() + 11;
		s.dispenser(o.getX() - 4, o.getY() + 1, z, Direction.EAST);
		s.dispenser(o.getX() + 4, o.getY() + 1, z, Direction.WEST);
		for (int x = -1; x <= 1; x++) {
			s.set(o.getX() + x, o.getY() + 1, z, Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE.defaultBlockState());
		}
		// the hatch from the cargo bay's deck down the ice to the wing's corner
		int hx = o.getX() + 3, hz = o.getZ() + 13;
		int deck = deckY(hx, hz);
		if (deck < 0) {
			deck = 8;
		}
		int top = o.getY() + 5;
		for (int y = top; y <= deck - 2; y++) {
			for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
				s.set(hx + d[0], y, hz + d[1], Blocks.PACKED_ICE.defaultBlockState());
			}
		}
		s.set(hx + 1, deck - 1, hz, Blocks.DARK_PRISMARINE.defaultBlockState());
		for (int y = o.getY() + 1; y <= deck - 2; y++) {
			s.set(hx, y, hz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		}
		s.set(hx, deck - 1, hz, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
				.setValue(TrapDoorBlock.FACING, Direction.WEST));
	}

	/** In space the wing's side door would open into rock or ice: wall it up again. */
	private static void sealDoor(Sink s, BlockPos o, BlockState wall) {
		for (int y = 1; y <= 3; y++) {
			s.set(o.getX() + PuzzleWing.DOOR_X, o.getY() + y, o.getZ() + PuzzleWing.DOOR_Z, wall);
		}
	}

	/** The first air above the ship's deck at template (x, z), from the same shape as scratchpad/space_structures_v0177.js. */
	public static int deckY(int x, int z) {
		double cx = 22, cy = 9, cz = 15, pitch = Math.toRadians(9), roll = Math.toRadians(6);
		for (int y = 0; y < 22; y++) {
			double dx = x + 0.5 - cx, dy = y + 0.5 - cy, dz = z + 0.5 - cz;
			double y1 = dy * Math.cos(roll) + dz * Math.sin(roll), z1 = -dy * Math.sin(roll) + dz * Math.cos(roll);
			double x2 = dx * Math.cos(pitch) - y1 * Math.sin(pitch), y2 = dx * Math.sin(pitch) + y1 * Math.cos(pitch);
			double body = sq(x2 / (18 - 1.2)) + sq(y2 / (4.6 - 1.2)) + sq(z1 / (7.6 - 1.2));
			if (y2 > -2.4 && body <= 1) {
				return y;
			}
		}
		return -1;
	}

	private static double sq(double v) {
		return v * v;
	}

	/** Template-local -> world writes, clipped to the chunk box, states turned by the template's rotation. */
	static final class Sink implements PuzzleWing.Sink {
		private final WorldGenLevel level;
		private final BoundingBox box;
		private final StructurePlaceSettings settings;
		private final BlockPos origin;

		Sink(WorldGenLevel level, BoundingBox box, StructurePlaceSettings settings, BlockPos origin) {
			this.level = level;
			this.box = box;
			this.settings = settings;
			this.origin = origin;
		}

		@Override
		public BlockPos world(int x, int y, int z) {
			return origin.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(x, y, z)));
		}

		@Override
		public void set(int x, int y, int z, BlockState state) {
			BlockPos w = world(x, y, z);
			if (box.isInside(w)) {
				level.setBlock(w, state.rotate(settings.getRotation()), 2);
			}
		}

		@Override
		public BlockEntity blockEntity(int x, int y, int z) {
			BlockPos w = world(x, y, z);
			return box.isInside(w) ? level.getBlockEntity(w) : null;
		}

		@Override
		public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
			set(x, y, z, state);
			if (blockEntity(x, y, z) instanceof RandomizableContainerBlockEntity c) {
				c.setLootTable(table, world(x, y, z).asLong());
			}
		}

		void dispenser(int x, int y, int z, Direction facing) {
			set(x, y, z, Blocks.DISPENSER.defaultBlockState().setValue(BlockStateProperties.FACING, facing));
			if (blockEntity(x, y, z) instanceof DispenserBlockEntity d) {
				d.setItem(0, new ItemStack(Items.FIRE_CHARGE, 16));
			}
		}
	}
}
