package com.projecthero.mod.mixin;

import com.projecthero.mod.wolverine.Wolverine;
import com.projecthero.mod.wolverine.WolverineConfig;

import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** v0.18.2: adamantium claws ignore 30% of the target's armour -- claw punches and every claw move alike (bone claws do not). */
@Mixin(CombatRules.class)
public class WolverineArmourPierceMixin {
	@ModifyVariable(method = "getDamageAfterAbsorb", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private static float projecthero$adamantiumPierces(float armour, LivingEntity entity, float damage, DamageSource source) {
		if (armour > 0.0f && source.getDirectEntity() instanceof Player p && source.is(DamageTypes.PLAYER_ATTACK) && Wolverine.clawsOut(p) && !com.projecthero.mod.dampener.PowersOff.off(p)
				&& Wolverine.adamantium(p)) {
			return armour * (1.0f - WolverineConfig.ARMOUR_IGNORED);
		}
		return armour;
	}
}
