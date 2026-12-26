package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.ironman.nano.NanoView;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * v0.18.11 Mk XII nanotech: the pixel skeleton and the under-armour are the player's own skin for a moment, so the game draws and lights them
 * as ever. Not in {@code PlayerRenderer.getTextureLocation}: with the modpack's mods a hook at its return was never reached.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class NanoSkinMixin {
	@ModifyVariable(method = "getRenderType", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
	private ResourceLocation projecthero$nanoSkin(ResourceLocation skin, LivingEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
		return entity instanceof AbstractClientPlayer player ? NanoView.skin(player, skin) : skin;
	}
}
