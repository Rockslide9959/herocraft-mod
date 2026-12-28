package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.ironman.nano.WraithShift;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** v0.18.11: the Mk XII dissolving on your own hand in first person: the sleeve comes back patch by patch, as it does on the body. */
@Mixin(PlayerRenderer.class)
public abstract class NanoHandMixin {
	@ModifyVariable(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "STORE", ordinal = 0), ordinal = 0, require = 0)
	private ResourceLocation projecthero$shiftingHand(ResourceLocation skin, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			ModelPart arm, ModelPart sleeve) {
		return WraithShift.skin(player, skin);
	}
}
