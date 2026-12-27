package com.projecthero.mod.mixin;

import com.projecthero.mod.city.big.Citizens;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.11 City v2: two of a City's people who meet on a narrow stair let each other pass instead of pushing for ever. */
@Mixin(LivingEntity.class)
public abstract class CityPassingMixin {
	@Inject(method = "doPush", at = @At("HEAD"), cancellable = true)
	private void projecthero$letPass(Entity other, CallbackInfo ci) {
		if (other instanceof Villager b && (Object) this instanceof Villager a && Citizens.passing(a, b)) {
			ci.cancel();
		}
	}
}
