package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.PetFlightClient;

import net.minecraft.client.model.CamelModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.animal.camel.Camel;

/** v0.18.11: a flying camel's legs and neck ({@link PetFlightClient#legs}). */
@Mixin(CamelModel.class)
public abstract class PetFlightCamelModelMixin {
	@Shadow
	@Final
	private ModelPart root;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/animal/camel/Camel;FFFFF)V", at = @At("TAIL"))
	private void projecthero$petFlightLegs(Camel camel, float swing, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		PetFlightClient.legs(camel, age, root.getChild("right_front_leg"), root.getChild("left_front_leg"), root.getChild("right_hind_leg"), root.getChild("left_hind_leg"));
		PetFlightClient.neck(camel, age, root.getChild("body").getChild("head"));
	}
}
