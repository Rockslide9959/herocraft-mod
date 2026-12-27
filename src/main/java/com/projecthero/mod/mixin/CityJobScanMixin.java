package com.projecthero.mod.mixin;

import com.projecthero.mod.city.big.Citizens;

import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.PoiCompetitorScan;
import net.minecraft.world.entity.npc.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 City v2: everybody in a crowd asking everybody else on every tick whether they want the same workplace is too much. */
@Mixin(PoiCompetitorScan.class)
public abstract class CityJobScanMixin {
	@Inject(method = "create", at = @At("RETURN"), cancellable = true)
	private static void projecthero$lookSeldom(CallbackInfoReturnable<BehaviorControl<Villager>> cir) {
		cir.setReturnValue(new Citizens.SeldomSearch<>(cir.getReturnValue()));
	}
}
