package com.projecthero.mod.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.projecthero.mod.city.CityVillagers;
import com.projecthero.mod.city.big.Citizens;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.npc.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.16.2 City part B: City Cops, Doctors, Firefighters and the newspaper seller tick after the villager's brain. */
@Mixin(Villager.class)
public abstract class CityVillagerMixin {
	/** v0.18.11 City v2: far from every player a City's people think every second or third tick. */
	@WrapWithCondition(method = "customServerAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/Brain;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V"))
	private boolean projecthero$thinks(Brain<Villager> brain, ServerLevel level, LivingEntity self) {
		return Citizens.thinks((Villager) (Object) this);
	}

	@Inject(method = "customServerAiStep", at = @At("TAIL"))
	private void projecthero$cityJobs(CallbackInfo ci) {
		CityVillagers.tick((Villager) (Object) this);
	}
}
