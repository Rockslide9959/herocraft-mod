package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.PetFlightClient;

import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** v0.18.11: a flying horse's legs ({@link PetFlightClient#legs}). */
@Mixin(HorseModel.class)
public abstract class PetFlightHorseModelMixin {
	@Shadow
	@Final
	private ModelPart rightHindLeg;
	@Shadow
	@Final
	private ModelPart leftHindLeg;
	@Shadow
	@Final
	private ModelPart rightFrontLeg;
	@Shadow
	@Final
	private ModelPart leftFrontLeg;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/animal/horse/AbstractHorse;FFFFF)V", at = @At("TAIL"))
	private void projecthero$petFlightLegs(AbstractHorse horse, float swing, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		PetFlightClient.legs(horse, age, rightFrontLeg, leftFrontLeg, rightHindLeg, leftHindLeg);
	}
}
