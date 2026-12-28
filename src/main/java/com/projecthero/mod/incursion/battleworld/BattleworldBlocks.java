package com.projecthero.mod.incursion.battleworld;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.11: what one can use in Battleworld: the war table, the supplies, the market, the pedestals, the pit's bell, a cage's lock and Doom's door. */
public final class BattleworldBlocks {
	/** On a pedestal: 0 nothing, else the land whose power source lies there, plus one. */
	public static final IntegerProperty SOURCE = IntegerProperty.create("source", 0, 4);
	/** A piece of the door: 0 green, 1 iron, 2 stone, 3 gold, 4 the middle of a socket. */
	public static final IntegerProperty LOOK = IntegerProperty.create("look", 0, 4);

	public static Block WAR_TABLE, SUPPLIES, MARKET, PEDESTAL, PIT_BELL, LOCK, DOOR, CATAPULT;

	private BattleworldBlocks() {
	}

	private static BlockBehaviour.Properties solid(MapColor c, SoundType s, int light) {
		return BlockBehaviour.Properties.of().mapColor(c).strength(-1, 3600000).noLootTable().noOcclusion().isSuffocating((a, l, p) -> false).isViewBlocking((a, l, p) -> false).sound(s).lightLevel(a -> light);
	}

	static void initialize() {
		WAR_TABLE = block("war_table", new Part(solid(MapColor.WOOD, SoundType.WOOD, 5), Block.box(0, 0, 0, 16, 15, 16), "war"));
		SUPPLIES = block("camp_supplies", new Part(solid(MapColor.WOOD, SoundType.WOOD, 0), Block.box(1, 0, 1, 15, 14, 15), "supplies"));
		MARKET = block("battleworld_market", new Part(solid(MapColor.WOOD, SoundType.WOOD, 7), Block.box(0, 0, 0, 16, 16, 16), "market"));
		PEDESTAL = block("source_pedestal", new Pedestal(solid(MapColor.STONE, SoundType.DEEPSLATE, 0).lightLevel(s -> s.getValue(SOURCE) > 0 ? 14 : 3)));
		PIT_BELL = block("pit_bell", new Part(solid(MapColor.GOLD, SoundType.ANVIL, 0), Block.box(2, 0, 2, 14, 16, 14), "pit"));
		LOCK = block("cage_lock", new Part(solid(MapColor.METAL, SoundType.NETHERITE_BLOCK, 4), Block.box(0, 0, 5, 16, 16, 11), "lock"));
		CATAPULT = block("war_catapult", new Part(solid(MapColor.WOOD, SoundType.WOOD, 0), Block.box(0, 0, 0, 16, 14, 16), "catapult"));
		DOOR = block("doom_door", new Door(solid(MapColor.COLOR_GREEN, SoundType.NETHERITE_BLOCK, 0).lightLevel(s -> s.getValue(LOOK) == 4 ? 4 : 0)));
	}

	private static Block block(String path, Block b) {
		return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), b);
	}

	/** The three sockets of the door: x, height over the threshold. */
	public static final int[][] SOCKETS = { { -6, 13 }, { 0, 21 }, { 6, 13 } };

	/** The door's block {@code x} beside its middle and {@code y} over its threshold. */
	static BlockState doorAt(int x, int y) {
		int look = x == 0 || Math.abs(x) == 11 || y == 0 || y == 34 ? 1 : y % 8 == 0 || Math.abs(x) % 5 == 0 ? 2 : 0;
		for (int[] s : SOCKETS) {
			double r = Math.hypot(x - s[0], y - s[1]);
			look = r < 1.3 ? 4 : r < 2.5 ? 3 : look;
		}
		return DOOR.defaultBlockState().setValue(LOOK, look);
	}

	/** Somebody's hand on something of the camp's. */
	private static InteractionResult use(Level level, BlockPos pos, Player who, String part) {
		if (who instanceof ServerPlayer p && !p.isSpectator()) {
			Battleworld.used(p, pos, part);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static final class Part extends Block {
		private final VoxelShape shape;
		private final String part;

		Part(Properties p, VoxelShape shape, String part) {
			super(p);
			this.shape = shape;
			this.part = part;
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return shape;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) {
			return use(l, p, who, part);
		}
	}

	private static final class Pedestal extends Block {
		private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

		Pedestal(Properties p) {
			super(p);
			registerDefaultState(defaultBlockState().setValue(SOURCE, 0));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(SOURCE);
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
			return SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) {
			return use(l, p, who, "pedestal");
		}
	}

	private static final class Door extends Block {
		Door(Properties p) {
			super(p);
			registerDefaultState(defaultBlockState().setValue(LOOK, 0));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(LOOK);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) {
			return use(l, p, who, "door");
		}
	}
}
