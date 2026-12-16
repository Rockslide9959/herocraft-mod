package com.projecthero.mod.ghostgalleon.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ghostgalleon.GalleonItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Ghost Galleon: the <b>Captain's Lock</b> -- the open, page-torn log bolted beside the treasure-room portcullis. Each
 * Captain's Log Page used on it goes back in ({@link #PAGES} 0..3); the third lifts every {@link BarnacledGateBlock} within
 * {@link #GATE_REACH} blocks. Two pages lie in the wreck (the gun deck's and the brig's chests), the ghost captain carries the third.
 * Unbreakable.
 */
public class CaptainsLockBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<CaptainsLockBlock> CODEC = simpleCodec(CaptainsLockBlock::new);
	public static final int NEEDED = 3;
	public static final IntegerProperty PAGES = IntegerProperty.create("pages", 0, NEEDED);
	public static final int GATE_REACH = 6;

	public CaptainsLockBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PAGES, 0));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PAGES);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!stack.is(GalleonItems.LOG_PAGE)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (state.getValue(PAGES) >= NEEDED) {
			return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
		}
		if (level instanceof ServerLevel server) {
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
			insertPage(server, pos, player);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			int n = state.getValue(PAGES);
			player.displayClientMessage(n >= NEEDED
					? Component.translatable("block.projecthero.captains_lock.open").withStyle(s -> s.withColor(0x7FE0C8))
					: Component.translatable("block.projecthero.captains_lock.missing", n, NEEDED).withStyle(s -> s.withColor(0x7FE0C8)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** One page goes back in (no item check; the use path and the tests call it). Returns the new page count. */
	public static int insertPage(ServerLevel level, BlockPos pos, Player player) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof CaptainsLockBlock)) {
			return 0;
		}
		int n = Math.min(NEEDED, s.getValue(PAGES) + 1);
		level.setBlock(pos, s.setValue(PAGES, n), 3);
		level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0f, 0.8f);
		level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.4, 0.3, 0.4, 0.5);
		if (n >= NEEDED) {
			int lifted = openGate(level, pos);
			if (player != null) {
				player.displayClientMessage(Component.translatable("block.projecthero.captains_lock.opened").withStyle(s2 -> s2.withColor(0x7FE0C8)), true);
			}
			if (lifted > 0) {
				level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.5f);
				level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
			}
		} else if (player != null) {
			player.displayClientMessage(Component.translatable("block.projecthero.captains_lock.missing", n, NEEDED).withStyle(s2 -> s2.withColor(0x7FE0C8)), true);
		}
		return n;
	}

	/** Lifts every portcullis block within {@link #GATE_REACH}. Returns how many went. */
	public static int openGate(ServerLevel level, BlockPos lock) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(lock.offset(-GATE_REACH, -GATE_REACH, -GATE_REACH), lock.offset(GATE_REACH, GATE_REACH, GATE_REACH))) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof BarnacledGateBlock) {
				level.setBlock(p, s.getValue(BarnacledGateBlock.WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
				n++;
			}
		}
		return n;
	}
}
