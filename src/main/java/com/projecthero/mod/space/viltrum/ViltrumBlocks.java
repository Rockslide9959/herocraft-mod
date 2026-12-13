package com.projecthero.mod.space.viltrum;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** v0.18.7: the Challenge Dais in the middle of the Imperial Arena. Unbreakable, no item; right-click it to challenge Thragg. */
public final class ViltrumBlocks {
	public static Block CHALLENGE_DAIS;

	private ViltrumBlocks() {
	}

	public static void initialize() {
		CHALLENGE_DAIS = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("challenge_dais"), new ChallengeDaisBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_RED).strength(-1.0f, 3_600_000.0f).noLootTable().lightLevel(s -> 9).sound(SoundType.GILDED_BLACKSTONE)
				.pushReaction(PushReaction.BLOCK)));
	}

	public static final class ChallengeDaisBlock extends Block {
		public static final MapCodec<ChallengeDaisBlock> CODEC = simpleCodec(ChallengeDaisBlock::new);

		public ChallengeDaisBlock(Properties p) {
			super(p);
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp && !sp.isSpectator()) {
				ViltrumArena.challenge(sl, sp);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.CRIMSON_SPORE, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
			}
		}
	}
}
