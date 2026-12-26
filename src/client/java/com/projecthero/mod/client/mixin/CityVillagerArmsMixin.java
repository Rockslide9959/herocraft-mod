package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.city.CityBuilderArms;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 City v2: two loose arms in the villager model, hidden for everyone but the Repair Workers ({@link CityBuilderArms}). */
@Mixin(VillagerModel.class)
public abstract class CityVillagerArmsMixin {
	@Inject(method = "createBodyModel", at = @At("RETURN"))
	private static void projecthero$looseArms(CallbackInfoReturnable<MeshDefinition> cir) {
		PartDefinition root = cir.getReturnValue().getRoot();
		CubeDeformation hand = new CubeDeformation(-0.01f);
		root.addOrReplaceChild(CityBuilderArms.RIGHT, CubeListBuilder.create().texOffs(44, 22).addBox(-2, -2, -2, 4, 8, 4)
				.texOffs(40, 38).addBox(-2, 6, -2, 4, 4, 4, hand), PartPose.offset(-6, 2, 0));
		root.addOrReplaceChild(CityBuilderArms.LEFT, CubeListBuilder.create().texOffs(44, 22).mirror().addBox(-2, -2, -2, 4, 8, 4)
				.texOffs(40, 38).addBox(-2, 6, -2, 4, 4, 4, hand), PartPose.offset(6, 2, 0));
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void projecthero$hidden(ModelPart root, CallbackInfo ci) {
		for (String arm : new String[] {CityBuilderArms.RIGHT, CityBuilderArms.LEFT}) {
			if (root.hasChild(arm)) {
				root.getChild(arm).visible = false;
			}
		}
	}
}
