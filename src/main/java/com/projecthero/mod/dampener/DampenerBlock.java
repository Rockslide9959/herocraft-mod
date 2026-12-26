package com.projecthero.mod.dampener;

import java.util.function.BiConsumer;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the Power Dampener, small (50 blocks across) and large (100). It isn't mined: every hit, arrow and blast takes from the machine's
 * own health ({@link DampenerBlockEntity#hit}), so no pickaxe and no power makes short work of it. Right-click opens it; its owner takes a
 * switched-off one back with sneak + right-click.
 */
public class DampenerBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape SMALL = Shapes.or(box(1, 0, 1, 15, 6, 15), box(4, 6, 4, 12, 15, 12));
	private static final VoxelShape LARGE = Shapes.or(box(0, 0, 0, 16, 16, 16), box(5, 16, 5, 11, 32, 11));

	public final boolean large;

	public DampenerBlock(boolean large, Properties properties) {
		super(properties);
		this.large = large;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	/** Blocks it reaches to each side, and up and down. */
	public int radius() {
		return large ? 50 : 25;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new DampenerBlock(large, p));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return large ? LARGE : SMALL;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DampenerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, Dampeners.BLOCK_ENTITY, level.isClientSide ? DampenerBlockEntity::clientTick : DampenerBlockEntity::serverTick);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (placer instanceof Player p && level.getBlockEntity(pos) instanceof DampenerBlockEntity be) {
			be.owner(p.getUUID());
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof DampenerBlockEntity be) {
			if (sp.isSecondaryUseActive() && sp.getMainHandItem().isEmpty()) {
				if (be.running()) {
					sp.displayClientMessage(Component.translatable("projecthero.dampener.switch_off_first"), true);
				} else if (!be.isOwner(sp)) {
					sp.displayClientMessage(Component.translatable("projecthero.dampener.not_yours"), true);
				} else if (!be.whole()) {
					sp.displayClientMessage(Component.translatable("projecthero.dampener.damaged"), true);
				} else {
					level.removeBlock(pos, false);
					if (!sp.getInventory().add(new ItemStack(this))) {
						Block.popResource(level, pos, new ItemStack(this));
					}
					level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 0.8f);
				}
			} else {
				sp.openMenu(be);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	// ---------------------------------------------------------------- being hit

	/** A left click: one blow with whatever is held. */
	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof DampenerBlockEntity be) {
			be.blow(sp);
		}
	}

	@Override
	protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
		if (level instanceof ServerLevel && level.getBlockEntity(hit.getBlockPos()) instanceof DampenerBlockEntity be && !DampenedTech.powerThing(projectile)) {
			float speed = (float) projectile.getDeltaMovement().length();
			be.hit(projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow a ? (float) Math.max(2.0, Math.min(12.0, a.getBaseDamage() * speed)) : 5f,
					projectile.getOwner() instanceof ServerPlayer p ? p : null);
		}
	}

	/** A blast wears it down instead of taking it away. */
	@Override
	protected void onExplosionHit(BlockState state, Level level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops) {
		if (!level.isClientSide && explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK && level.getBlockEntity(pos) instanceof DampenerBlockEntity be) {
			be.hit(explosion.radius() * 5f, explosion.getIndirectSourceEntity() instanceof ServerPlayer p ? p : null);
		}
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!state.is(next.getBlock())) {
			DampenerFields.gone(level, pos);
			level.destroyBlockProgress(DampenerBlockEntity.crackId(pos), pos, -1);
			Containers.dropContentsOnDestroy(state, next, level, pos);
		}
		super.onRemove(state, level, pos, next, moved);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	/** 0 while off, else how full of fuel it is. */
	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof DampenerBlockEntity be ? be.signal() : 0;
	}
}
