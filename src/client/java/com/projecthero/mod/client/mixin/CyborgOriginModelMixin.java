package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cyborg.CyborgOriginRender;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 Cyborg revamp: blown apart by the crude Mother Box -- no legs, half-length arms -- and the legs / arms growing back in the
 * build ({@link CyborgOriginRender#parts}). Third person and, because {@code renderHand} runs {@code setupAnim} too, the first-person arm.
 */
@Mixin(PlayerModel.class)
public abstract class CyborgOriginModelMixin<T extends LivingEntity> {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$cyborgOriginParts(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		if (entity instanceof Player player) {
			CyborgOriginRender.parts(player, (PlayerModel<?>) (Object) this);
		}
	}
}
