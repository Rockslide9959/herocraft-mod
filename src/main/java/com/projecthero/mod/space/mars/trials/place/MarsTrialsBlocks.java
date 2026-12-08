package com.projecthero.mod.space.mars.trials.place;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2 Trials of Ares: the mess hall's stew pot (right-click: a full belly, free). Only found in the prison, no item. */
public final class MarsTrialsBlocks {
	public static final Block STEW_POT = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("martian_stew_pot"),
			new StewPot(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).noOcclusion().noLootTable().strength(-1f, 3_600_000f).sound(SoundType.COPPER)));

	private MarsTrialsBlocks() {
	}

	public static void initialize() {
	}

	private static final class StewPot extends Block {
		private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 11, 14);

		StewPot(Properties p) {
			super(p);
		}

		@Override
		protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!player.getFoodData().needsFood()) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				player.getFoodData().eat(20, 0.8f);
				level.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.8f, 0.9f);
			}
			return InteractionResult.sidedSuccess(level.isClientSide());
		}

		@Override
		public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
			if (r.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 0.75, pos.getZ() + 0.3 + r.nextDouble() * 0.4,
						0, 0.02, 0);
			}
		}
	}
}
