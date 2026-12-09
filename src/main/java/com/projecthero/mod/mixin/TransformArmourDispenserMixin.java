package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.armor.TransformArmourLock;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: a dispenser doesn't pick a transformed player to put armour on ({@link TransformArmourLock}) -- the piece is shot out as an
 * item instead, like with nobody in front.
 */
@Mixin(targets = "net.minecraft.world.entity.EntitySelector$MobCanWearArmorEntitySelector")
public abstract class TransformArmourDispenserMixin {
	@Shadow
	@Final
	private ItemStack itemStack;

	@Inject(method = "test(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void projecthero$skipTransformed(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof Player p && TransformArmourLock.refuses(p, itemStack)) {
			cir.setReturnValue(false);
		}
	}
}
