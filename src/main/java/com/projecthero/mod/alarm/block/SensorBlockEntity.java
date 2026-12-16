package com.projecthero.mod.alarm.block;


import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The block entity behind the camera and laser props (v0.17.7 sensors). v0.18.7: inert -- it ticks nothing and saves
 * nothing; the type stays registered so old worlds' block entities load without warnings.
 */
public abstract class SensorBlockEntity extends BlockEntity {
	public static final BooleanProperty LIVE = BooleanProperty.create("live");

	protected SensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}
}
