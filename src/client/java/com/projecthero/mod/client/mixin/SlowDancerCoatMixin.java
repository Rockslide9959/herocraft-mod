package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.horse.Horse;

/** v0.18.2 Tusk: Slow Dancer is plain white (vanilla's white horse is a dappled grey). Known by its name, which the client has. */
@Mixin(HorseRenderer.class)
public abstract class SlowDancerCoatMixin {
	@Unique
	private static final ResourceLocation PROJECTHERO$COAT = ProjectHeroMod.id("textures/entity/stand/slow_dancer.png");

	@Inject(method = "getTextureLocation(Lnet/minecraft/world/entity/animal/horse/Horse;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$slowDancer(Horse horse, CallbackInfoReturnable<ResourceLocation> cir) {
		if (horse.getCustomName() != null && horse.getCustomName().getContents() instanceof TranslatableContents t
				&& t.getKey().equals("entity.projecthero.slow_dancer")) {
			cir.setReturnValue(PROJECTHERO$COAT);
		}
	}
}
