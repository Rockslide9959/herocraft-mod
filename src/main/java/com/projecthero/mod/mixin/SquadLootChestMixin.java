package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.loot.SquadLoot;

import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** v0.18.5: a double chest with a squad half opens each player's own view of both halves ({@link SquadLoot#doubleChest}). */
@Mixin(ChestBlock.class)
public abstract class SquadLootChestMixin {
	@Inject(method = "getMenuProvider", at = @At("RETURN"), cancellable = true)
	private void projecthero$squadDoubleChest(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<MenuProvider> cir) {
		MenuProvider vanilla = cir.getReturnValue();
		if (vanilla == null || level.isClientSide || !state.hasProperty(ChestBlock.TYPE) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
			return;
		}
		BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
		if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity here) || !(level.getBlockEntity(other) instanceof ChestBlockEntity there)) {
			return;
		}
		if (!SquadLoot.isSquadChest(here) && !SquadLoot.isSquadChest(there)) {
			return;
		}
		// vanilla's double chest: the RIGHT half is the first (top) one
		boolean hereFirst = state.getValue(ChestBlock.TYPE) == ChestType.RIGHT;
		cir.setReturnValue(SquadLoot.doubleChest(hereFirst ? here : there, hereFirst ? there : here, vanilla.getDisplayName()));
	}
}
