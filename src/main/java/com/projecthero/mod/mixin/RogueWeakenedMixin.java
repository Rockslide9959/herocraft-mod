package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.projecthero.mod.rogue.Rogue;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.2: a player Rogue drained hits weaker. Once per hit, even when a power's damage rules re-issue it. */
@Mixin(LivingEntity.class)
public abstract class RogueWeakenedMixin {
	@Unique
	private boolean projecthero$rogueScaled;

	@WrapMethod(method = "hurt")
	private boolean projecthero$weakened(DamageSource source, float amount, Operation<Boolean> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		float k = !self.level().isClientSide() && !projecthero$rogueScaled && source.getEntity() instanceof LivingEntity dealer ? Rogue.outgoing(dealer) : 1f;
		if (k == 1f) {
			return original.call(source, amount);
		}
		projecthero$rogueScaled = true;
		try {
			return original.call(source, amount * k);
		} finally {
			projecthero$rogueScaled = false;
		}
	}
}
