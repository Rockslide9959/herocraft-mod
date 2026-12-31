package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/** v0.18.11: going into an Iron Man suit as Upgrade tells him his keys; the game's "Press Sneak to Dismount" would write over it. */
@Mixin(ClientPacketListener.class)
public abstract class UpgradeSuitDismountHintMixin {
	@WrapOperation(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private void projecthero$ownHint(Gui gui, Component text, boolean animate, Operation<Void> original) {
		if (!UpgradeSuits.inside(Minecraft.getInstance().player)) {
			original.call(gui, text, animate);
		}
	}
}
