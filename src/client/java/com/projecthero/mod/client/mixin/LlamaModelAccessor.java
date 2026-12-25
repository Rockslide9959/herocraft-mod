package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.model.LlamaModel;
import net.minecraft.client.model.geom.ModelPart;

/** v0.18.11: the llama's bones, for the Iron Man armour it can be sent ({@code PetArmorLayer}). */
@Mixin(LlamaModel.class)
public interface LlamaModelAccessor {
	@Accessor("head")
	ModelPart projecthero$head();

	@Accessor("body")
	ModelPart projecthero$body();

	@Accessor("rightHindLeg")
	ModelPart projecthero$rightHindLeg();

	@Accessor("leftHindLeg")
	ModelPart projecthero$leftHindLeg();

	@Accessor("rightFrontLeg")
	ModelPart projecthero$rightFrontLeg();

	@Accessor("leftFrontLeg")
	ModelPart projecthero$leftFrontLeg();
}
