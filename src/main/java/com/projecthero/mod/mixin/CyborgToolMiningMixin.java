package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.cyborg.CyborgTools;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.17.7 Cyborg revamp (user): with the Arm Drill out he digs like a netherite pickaxe and shovel; with the Arm Saw out, like a
 * netherite axe (and hoe, for leaves) -- the speed is the best of what he holds and the tool, and the drops are the tool's. Both sides
 * (the client predicts the break progress). Unbreakable blocks stay unbreakable; the break is the player's own (claims still apply).
 */
@Mixin(Player.class)
public abstract class CyborgToolMiningMixin {
	@WrapOperation(method = "getDestroySpeed", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Inventory;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F"))
	private float projecthero$cyborgToolSpeed(Inventory inv, BlockState state, Operation<Float> original) {
		float base = original.call(inv, state);
		return Math.max(base, CyborgTools.destroySpeed((Player) (Object) this, state));
	}

	@WrapOperation(method = "hasCorrectToolForDrops", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;isCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean projecthero$cyborgToolHarvests(ItemStack stack, BlockState state, Operation<Boolean> original) {
		return original.call(stack, state) || CyborgTools.harvests((Player) (Object) this, state);
	}
}
