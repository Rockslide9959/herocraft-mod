package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a Kree <b>energy-shield door</b> -- a humming wall of green-gold light filling a doorway. Solid and unbreakable;
 * it drops when what powers it fails ({@link ShieldGroup}): its deck's shield generators are destroyed, its power console is
 * fed a cell, or (the vault) the commander dies. Using it says what to do. Bolts and arrows stop on it.
 */
public class EnergyShieldBlock extends HalfTransparentBlock {
	public static final MapCodec<EnergyShieldBlock> CODEC = simpleCodec(EnergyShieldBlock::new);
	public static final EnumProperty<ShieldGroup> GROUP = EnumProperty.create("group", ShieldGroup.class);

	public EnergyShieldBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(GROUP, ShieldGroup.ARMOURY));
	}

	@Override
	protected MapCodec<? extends HalfTransparentBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GROUP);
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel) {
			player.displayClientMessage(Component.translatable("block.projecthero.kree_energy_shield." + state.getValue(GROUP).getSerializedName())
					.withStyle(s -> s.withColor(com.projecthero.mod.kree.KreeWarshipMod.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
					pos.getZ() + random.nextDouble(), 0, 0, 0);
		}
	}

	/** Drops every {@code group} shield within {@code r} (horizontal, ±8 vertical) of {@code centre}. Returns how many. */
	public static int open(ServerLevel level, BlockPos centre, ShieldGroup group, int r) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -8, -r), centre.offset(r, 8, r))) {
			BlockState s = level.getBlockState(p);
			if (s.is(KreeBlocks.ENERGY_SHIELD) && s.getValue(GROUP) == group) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.4, 0.3, 0.1);
				if (n++ == 0) {
					level.playSound(null, p, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.0f, 1.2f);
				}
			}
		}
		return n;
	}

	/** How many {@code group} shields stand within {@code r} of {@code centre}. */
	public static int count(ServerLevel level, BlockPos centre, ShieldGroup group, int r) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -8, -r), centre.offset(r, 8, r))) {
			BlockState s = level.getBlockState(p);
			if (s.is(KreeBlocks.ENERGY_SHIELD) && s.getValue(GROUP) == group) {
				n++;
			}
		}
		return n;
	}
}
