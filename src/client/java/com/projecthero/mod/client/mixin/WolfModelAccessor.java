package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;

/** v0.18.11: the wolf's bones, for the Iron Man armour a dog can be sent ({@code WolfArmorLayer}). */
@Mixin(WolfModel.class)
public interface WolfModelAccessor {
	@Accessor("head")
	ModelPart projecthero$head();

	@Accessor("realHead")
	ModelPart projecthero$realHead();

	@Accessor("body")
	ModelPart projecthero$body();

	@Accessor("upperBody")
	ModelPart projecthero$mane();

	@Accessor("rightHindLeg")
	ModelPart projecthero$rightHindLeg();

	@Accessor("leftHindLeg")
	ModelPart projecthero$leftHindLeg();

	@Accessor("rightFrontLeg")
	ModelPart projecthero$rightFrontLeg();

	@Accessor("leftFrontLeg")
	ModelPart projecthero$leftFrontLeg();

	@Accessor("tail")
	ModelPart projecthero$tail();

	@Accessor("realTail")
	ModelPart projecthero$realTail();
}
