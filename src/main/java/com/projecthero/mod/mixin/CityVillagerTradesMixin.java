package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.city.jobs.CityProfessions;

import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 City v2 part 5: a City's villagers trade better with those the City thinks well of. */
@Mixin(Villager.class)
public abstract class CityVillagerTradesMixin {
	@Inject(method = "updateSpecialPrices", at = @At("TAIL"))
	private void projecthero$cityFriend(Player player, CallbackInfo ci) {
		CityProfessions.opened((Villager) (Object) this, player);
	}

	@Inject(method = "stopTrading", at = @At("HEAD"))
	private void projecthero$cityFriendLeft(CallbackInfo ci) {
		CityProfessions.closed((Villager) (Object) this);
	}
}
