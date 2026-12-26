package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.city.big.BigCityPlacer;
import com.projecthero.mod.city.big.BigCityStructure;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.PlaceCommand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

/** v0.18.11 City v2: {@code /place structure projecthero:big_city} plans a City on the spot and builds it over a while. */
@Mixin(PlaceCommand.class)
public abstract class BigCityPlaceMixin {
	@Inject(method = "placeStructure", at = @At("HEAD"), cancellable = true)
	private static void projecthero$placeBigCity(CommandSourceStack source, Holder.Reference<Structure> structure, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (structure.value() instanceof BigCityStructure) {
			BigCityPlacer.place(source.getLevel(), new ChunkPos(pos));
			source.sendSuccess(() -> Component.translatable("commands.projecthero.big_city.building", pos.getX(), pos.getZ()), true);
			cir.setReturnValue(1);
		}
	}
}
