package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.city.jobs.CityJobs;
import com.projecthero.mod.city.jobs.CityProfessions;
import com.projecthero.mod.city.jobs.JobToolItem;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

/** v0.18.11 City v2 part 5: a City's villagers trade better with those the City thinks well of. */
@Mixin(Villager.class)
public abstract class CityVillagerTradesMixin {
	@Inject(method = "updateSpecialPrices", at = @At("TAIL"))
	private void projecthero$cityFriend(Player player, CallbackInfo ci) {
		CityProfessions.opened((Villager) (Object) this, player);
	}

	/** A work tool in hand is for work: nobody starts to trade when an extinguisher is pointed past them, or over a patient. */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void projecthero$atWork(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (player.getItemInHand(hand).getItem() instanceof JobToolItem || CityJobs.held((Villager) (Object) this)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}

	@Inject(method = "stopTrading", at = @At("HEAD"))
	private void projecthero$cityFriendLeft(CallbackInfo ci) {
		CityProfessions.closed((Villager) (Object) this);
	}
}
