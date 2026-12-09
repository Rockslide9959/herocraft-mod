package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.SpaceBeds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** v0.18.2: a charged respawn anchor in an event arena (the Galactus orbit, the Trials) neither explodes nor sets spawn ({@link SpaceBeds}). */
@Mixin(RespawnAnchorBlock.class)
public abstract class SpaceAnchorMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$arenaAnchor(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		if (SpaceBeds.arena(level.dimension()) && state.getValue(RespawnAnchorBlock.CHARGE) > 0) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("message.projecthero.space.bed_arena").withStyle(ChatFormatting.GRAY), true);
			}
			cir.setReturnValue(InteractionResult.sidedSuccess(level.isClientSide));
		}
	}
}
