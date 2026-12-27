package com.projecthero.mod.mixin;

import com.projecthero.mod.city.big.Citizens;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.AcquirePoi;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v0.18.11 City v2: a City's people know their bed and their work. Hundreds of them looking for a bell with a free place
 * around the clock took a quarter of the server's time, so they only look around now and then.
 */
@Mixin(AcquirePoi.class)
public abstract class CityPoiSearchMixin {
	@Inject(method = "create(Ljava/util/function/Predicate;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;ZLjava/util/Optional;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
			at = @At("RETURN"), cancellable = true)
	private static void projecthero$lookSeldom(CallbackInfoReturnable<BehaviorControl<PathfinderMob>> cir) {
		cir.setReturnValue(new Citizens.SeldomSearch<>(cir.getReturnValue()));
	}
}
