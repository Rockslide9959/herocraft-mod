package com.projecthero.mod.abyssalrig.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Abyssal Research Rig: the <b>Hull Strain Sensor</b> in the glass tube's floor -- it remembers the tube's shape
 * and runs the implosion ({@link ImplosionCoreBlockEntity}). Unbreakable.
 */
public class ImplosionCoreBlock extends BaseEntityBlock {
	public static final MapCodec<ImplosionCoreBlock> CODEC = simpleCodec(ImplosionCoreBlock::new);

	public ImplosionCoreBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ImplosionCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, RigBlocks.IMPLOSION_CORE_BE, ImplosionCoreBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.displayClientMessage(Component.translatable("block.projecthero.rig_strain_sensor.use").withStyle(c -> c.withColor(0xFF8A5C)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
