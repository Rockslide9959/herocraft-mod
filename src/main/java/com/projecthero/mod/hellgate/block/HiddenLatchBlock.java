package com.projecthero.mod.hellgate.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Hell Gate: a <b>Loose Brick</b> -- looks like any chiseled polished blackstone (under the skull in the Hall of
 * Contracts' west wall). Pressing it slides the {@code SECRET} gate within {@link #RADIUS} aside: the debtor's hiding place.
 */
public class HiddenLatchBlock extends Block {
	public static final MapCodec<HiddenLatchBlock> CODEC = simpleCodec(HiddenLatchBlock::new);
	public static final int RADIUS = 8;

	public HiddenLatchBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			press(server, pos, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** Opens the secret gate near {@code pos}. Returns how many gate blocks opened. */
	public static int press(ServerLevel level, BlockPos pos, Player player) {
		level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0f, 0.5f);
		int n = InfernalGateBlock.open(level, pos, InfernalGateBlock.Group.SECRET, RADIUS);
		if (n > 0) {
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0f, 0.5f);
			if (player != null) {
				player.displayClientMessage(Component.translatable("block.projecthero.hidden_latch.open").withStyle(ChatFormatting.GOLD), true);
			}
		}
		return n;
	}
}
