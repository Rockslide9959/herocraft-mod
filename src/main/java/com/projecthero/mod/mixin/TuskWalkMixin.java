package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 Tusk Act 4 (user: "Yes, walk at Act 4"): back on his feet, but he can't sprint (swimming, flying and gliding are left alone). */
@Mixin(LivingEntity.class)
public abstract class TuskWalkMixin {
	@ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true)
	private boolean projecthero$tuskNoSprint(boolean sprint) {
		return sprint && !((Object) this instanceof Player p && Tusk.crippled(p) && Tusk.walks(p) && !p.isInWater() && !p.getAbilities().flying
				&& !p.isFallFlying());
	}
}
