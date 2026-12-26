package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: a Saiyan's hunger drains 25% faster, except in Full Power Super Saiyan. */
@Mixin(Player.class)
public abstract class SaiyanHungerMixin {
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float projecthero$saiyanHunger(float exhaustion) {
		if (exhaustion > 0f && (Object) this instanceof ServerPlayer sp && Saiyan.hasPower(sp) && !com.projecthero.mod.dampener.PowersOff.off(sp) && Saiyan.form(sp) != SaiyanForm.SSJ_FULL) {
			return exhaustion * SaiyanConfig.HUNGER_MULT;
		}
		return exhaustion;
	}
}
