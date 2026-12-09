package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.datafixers.util.Either;
import com.projecthero.mod.space.SpaceBeds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.dimension.DimensionType;

/** v0.18.2: beds in space ({@link SpaceBeds}): they set your spawn on the planets and in space, and do nothing in the event arenas. */
@Mixin(ServerPlayer.class)
public abstract class SpaceBedMixin {
	@Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
	private void projecthero$arenaBed(BlockPos pos, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (SpaceBeds.arena(self.level().dimension())) {
			self.displayClientMessage(Component.translatable("message.projecthero.space.bed_arena").withStyle(ChatFormatting.GRAY), true);
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.NOT_POSSIBLE_HERE));
		}
	}

	@ModifyExpressionValue(method = "startSleepInBed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/DimensionType;natural()Z"))
	private boolean projecthero$spaceBed(boolean natural) {
		return natural || SpaceBeds.settles(((ServerPlayer) (Object) this).level().dimension());
	}
}
