package com.projecthero.mod.client.mixin;

import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.arthur.network.ArthurActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v0.18.5 Arthur Pendragon: in the form with Excalibur in hand, a left click is the Knight's Combo (the server swings and hits,
 * {@code ArthurMoves#combo}) instead of a vanilla attack. Aimed at a block, it stays vanilla so he can still mine.
 */
@Mixin(Minecraft.class)
public abstract class ArthurComboAttackMixin {
	@Shadow
	public LocalPlayer player;

	@Shadow
	public HitResult hitResult;

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void projecthero$arthurCombo(CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer p = this.player;
		if (p == null || !p.getMainHandItem().is(ArthurItems.EXCALIBUR) || !Arthur.inForm(p) || p.isUsingItem() || p.isSpectator()) {
			return;
		}
		if (this.hitResult != null && this.hitResult.getType() == HitResult.Type.BLOCK) {
			return;
		}
		ClientPlayNetworking.send(new ArthurActionPayload(ArthurActionPayload.Action.COMBO));
		cir.setReturnValue(false);
	}
}
