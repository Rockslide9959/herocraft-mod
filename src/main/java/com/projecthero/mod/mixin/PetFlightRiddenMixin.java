package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetClimbs;
import com.projecthero.mod.ironman.entity.PetFlight;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: in the air a mount in an Iron Man suit goes where {@link PetFlight} takes it; while a suit climbs off it, it stands still. */
@Mixin(LivingEntity.class)
public abstract class PetFlightRiddenMixin {
	@Inject(method = "travelRidden", at = @At("HEAD"), cancellable = true)
	private void projecthero$petFlies(Player rider, Vec3 input, CallbackInfo ci) {
		if ((Object) this instanceof AbstractHorse horse && PetFlight.airborne(horse)) {
			PetFlight.ridden(horse, rider);
			ci.cancel();
		} else if (PetBody.of((LivingEntity) (Object) this) != null && PetClimbs.holds((LivingEntity) (Object) this)) {
			PetClimbs.ridden((LivingEntity) (Object) this);
			ci.cancel();
		}
	}
}
