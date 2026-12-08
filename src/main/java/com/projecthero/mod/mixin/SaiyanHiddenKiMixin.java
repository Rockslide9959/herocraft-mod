package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.saiyan.Saiyan;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: no mob further than 16 blocks can target a Super Saiyan God (bosses can). */
@Mixin(Mob.class)
public abstract class SaiyanHiddenKiMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity projecthero$godKiIsHidden(LivingEntity target) {
		return target instanceof Player p && !p.level().isClientSide() && Saiyan.hiddenFrom(p, (Mob) (Object) this) ? null : target;
	}
}
