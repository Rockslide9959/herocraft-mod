package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.luffy.Luffy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 Luffy: meat refilling stamina (the toughness is {@code LuffyDamage.takenFactor} through {@code HeroToughness}).
 */
@Mixin(Player.class)
public abstract class PlayerLuffyMixin {
	@Inject(method = "eat", at = @At("HEAD"))
	private void projecthero$luffyMeat(Level level, ItemStack stack, FoodProperties food, CallbackInfoReturnable<ItemStack> cir) {
		if ((Object) this instanceof ServerPlayer p && stack.is(ItemTags.MEAT)) {
			Luffy.ateMeat(p);
		}
	}
}
