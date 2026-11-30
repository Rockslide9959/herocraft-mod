package com.projecthero.mod.space.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.17.7 space travel, phase 2: a Cryo Geyser vent (icy moon geyser fields). Every 8-16 s (fixed per vent) it erupts for 2.5 s:
 * a tall plume of vapour and ice crystals, and anything standing on or over it is launched upward (about 15 blocks in the icy
 * moon's gravity). Before an eruption it bubbles for 1.5 s as a warning. The timing comes from the world time and the vent's
 * position ({@link #phase}), so client and server agree without any packets.
 */
public final class CryoGeyserBlock extends BaseEntityBlock {
	public static final MapCodec<CryoGeyserBlock> CODEC = simpleCodec(CryoGeyserBlock::new);

	/** Eruption length, warning length (ticks) and the launch speed (blocks/tick, upward). */
	public static final int ERUPT_TICKS = 50, WARN_TICKS = 30, PLUME_HEIGHT = 9;
	public static final double LAUNCH_SPEED = 0.78;

	public CryoGeyserBlock(Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	/** The vent's cycle length in ticks (160..319, fixed per position). */
	public static int period(BlockPos pos) {
		long h = pos.asLong() * 0x9E3779B97F4A7C15L;
		h ^= h >>> 29;
		return 160 + (int) Math.floorMod(h, 160L);
	}

	/** Where the vent is in its cycle: 0..period-1; erupting while below {@link #ERUPT_TICKS}. */
	public static int phase(long gameTime, BlockPos pos) {
		long off = (pos.getX() * 31L + pos.getZ() * 17L + pos.getY()) * 7L;
		return (int) Math.floorMod(gameTime + off, (long) period(pos));
	}

	public static boolean erupting(long gameTime, BlockPos pos) {
		return phase(gameTime, pos) < ERUPT_TICKS;
	}

	public static boolean warning(long gameTime, BlockPos pos) {
		return phase(gameTime, pos) >= period(pos) - WARN_TICKS;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!level.isClientSide && erupting(level.getGameTime(), pos)) {
			CryoGeyserBlockEntity.launch(entity);
		}
		super.stepOn(level, pos, state, entity);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CryoGeyserBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, SpaceBlockEntities.CRYO_GEYSER, level.isClientSide ? CryoGeyserBlockEntity::clientTick : CryoGeyserBlockEntity::serverTick);
	}
}
