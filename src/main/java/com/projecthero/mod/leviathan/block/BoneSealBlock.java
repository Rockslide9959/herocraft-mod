package com.projecthero.mod.leviathan.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.leviathan.LeviathanMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>Bone Seal</b> -- fused vertebrae plugging the hatch to the secret chamber in the crown of the
 * Leviathan's skull. Unbreakable; the Litany puzzle crumbles it ({@link com.projecthero.mod.leviathan.LeviathanClearing#openSecret}).
 */
public class BoneSealBlock extends Block {
	public static final MapCodec<BoneSealBlock> CODEC = simpleCodec(BoneSealBlock::new);

	public BoneSealBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.displayClientMessage(Component.translatable("block.projecthero.bone_seal.locked").withStyle(s -> s.withColor(LeviathanMod.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
