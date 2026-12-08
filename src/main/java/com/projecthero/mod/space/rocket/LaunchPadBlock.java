package com.projecthero.mod.space.rocket;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: the launch pad plate. 25 of them in a 5 x 5 square lock together ({@link #PART} 1..25, row by row) into one painted pad with lit
 * corners; breaking any of them unlocks the rest.
 */
public class LaunchPadBlock extends Block {
	public static final MapCodec<LaunchPadBlock> CODEC = simpleCodec(LaunchPadBlock::new);
	/** 0 = loose; otherwise z * 5 + x + 1 in the finished pad. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 25);
	public static final double HEIGHT = 3 / 16.0;
	private static final VoxelShape SHAPE = box(0, 0, 0, 16, 3, 16);

	public LaunchPadBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(PART, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(PART);
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}

	@Override
	protected boolean isPathfindable(BlockState s, PathComputationType t) {
		return false;
	}

	/** The middle of the finished pad this block belongs to, or null. */
	public static BlockPos centre(BlockGetter level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof LaunchPadBlock) || s.getValue(PART) == 0) {
			return null;
		}
		int i = s.getValue(PART) - 1;
		return pos.offset(2 - i % 5, 0, 2 - i / 5);
	}

	/** Whether a finished pad has its middle here. */
	public static boolean complete(BlockGetter level, BlockPos centre) {
		for (int i = 0; i < 25; i++) {
			BlockState s = level.getBlockState(centre.offset(i % 5 - 2, 0, i / 5 - 2));
			if (!(s.getBlock() instanceof LaunchPadBlock) || s.getValue(PART) != i + 1) {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (level.isClientSide || old.is(this) || s.getValue(PART) != 0) {
			return;
		}
		for (int i = 0; i < 25; i++) {
			BlockPos corner = pos.offset(-(i % 5), 0, -(i / 5));
			if (loose(level, corner)) {
				for (int k = 0; k < 25; k++) {
					level.setBlock(corner.offset(k % 5, 0, k / 5), defaultBlockState().setValue(PART, k + 1), UPDATE_ALL);
				}
				BlockPos c = corner.offset(2, 0, 2);
				level.playSound(null, c, Rockets.CLAMP, SoundSource.BLOCKS, 1, 1);
				for (int k = 0; k < 4; k++) {
					((ServerLevel) level).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.getX() + (k % 2 == 0 ? -2 : 3), c.getY() + 0.4, c.getZ() + (k < 2 ? -2 : 3), 12, 0.3, 0.2, 0.3, 0.1);
				}
				return;
			}
		}
	}

	private boolean loose(Level level, BlockPos corner) {
		for (int k = 0; k < 25; k++) {
			BlockState s = level.getBlockState(corner.offset(k % 5, 0, k / 5));
			if (!s.is(this) || s.getValue(PART) != 0) {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!level.isClientSide && s.getValue(PART) != 0 && !now.is(this)) {
			int i = s.getValue(PART) - 1;
			BlockPos corner = pos.offset(-(i % 5), 0, -(i / 5));
			for (int k = 0; k < 25; k++) {
				BlockPos at = corner.offset(k % 5, 0, k / 5);
				BlockState o = level.getBlockState(at);
				if (o.is(this) && o.getValue(PART) == k + 1) {
					level.setBlock(at, defaultBlockState(), UPDATE_ALL);
				}
			}
		}
		super.onRemove(s, level, pos, now, moved);
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof RocketItems.Part) && !(stack.getItem() instanceof RocketItems.Packed)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (p instanceof ServerPlayer sp) {
			Rockets.usePad(sp, (ServerLevel) level, pos, stack);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
		if (!p.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (p instanceof ServerPlayer sp) {
			Rockets.usePad(sp, (ServerLevel) level, pos, ItemStack.EMPTY);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected boolean useShapeForLightOcclusion(BlockState s) {
		return true;
	}

	/** Lit corners on a finished pad. */
	public static int light(BlockState s) {
		int p = s.getValue(PART);
		return p == 1 || p == 5 || p == 21 || p == 25 ? 13 : 0;
	}

	@Override
	protected BlockState updateShape(BlockState s, Direction d, BlockState o, net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockPos q) {
		return s;
	}
}
