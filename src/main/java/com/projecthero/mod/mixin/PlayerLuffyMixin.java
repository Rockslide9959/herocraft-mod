package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyDamage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 Luffy: the rubber body's toughness (at {@code actuallyHurt}, so once a hit, before armour -- as the Saiyan's) and meat
 * refilling stamina.
 */
@Mixin(Player.class)
public abstract class PlayerLuffyMixin {
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float projecthero$luffyRubber(float amount, DamageSource source) {
		return LuffyDamage.toughen((Player) (Object) this, source, amount);
	}

	@Inject(method = "eat", at = @At("HEAD"))
	private void projecthero$luffyMeat(Level level, ItemStack stack, FoodProperties food, CallbackInfoReturnable<ItemStack> cir) {
		if ((Object) this instanceof ServerPlayer p && stack.is(ItemTags.MEAT)) {
			Luffy.ateMeat(p);
		}
	}
}
