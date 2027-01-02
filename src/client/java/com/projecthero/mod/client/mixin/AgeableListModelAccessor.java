package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;

/** v0.18.11: the bones of cats, horses, foxes and axolotls, for the Iron Man armour they can be sent ({@code PetArmorLayer}). */
@Mixin(AgeableListModel.class)
public interface AgeableListModelAccessor {
	@Invoker("headParts")
	Iterable<ModelPart> projecthero$headParts();

	@Invoker("bodyParts")
	Iterable<ModelPart> projecthero$bodyParts();

	@Accessor("scaleHead")
	boolean projecthero$scaleHead();

	@Accessor("babyYHeadOffset")
	float projecthero$babyYHeadOffset();

	@Accessor("babyZHeadOffset")
	float projecthero$babyZHeadOffset();

	@Accessor("babyHeadScale")
	float projecthero$babyHeadScale();

	@Accessor("babyBodyScale")
	float projecthero$babyBodyScale();

	@Accessor("bodyYOffset")
	float projecthero$bodyYOffset();
}
