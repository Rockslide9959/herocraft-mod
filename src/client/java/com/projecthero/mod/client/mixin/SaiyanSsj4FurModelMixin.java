package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.saiyan.SaiyanSsj4Fur;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 SSJ4 fur: notes which of the Super Saiyan 4 player's torso and arms are showing so {@link SaiyanSsj4Fur}
 * can draw the red fur over them (his own skin stays). setupAnim TAIL -- third person and, since {@code renderHand} runs setupAnim too, the
 * first-person arm. A late priority so it runs after every other part hider and sees what they left showing.
 */
@Mixin(value = PlayerModel.class, priority = 2000)
public abstract class SaiyanSsj4FurModelMixin<T extends LivingEntity> {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$ssj4Fur(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		if (entity instanceof Player player) {
			SaiyanSsj4Fur.hide(player, (PlayerModel<?>) (Object) this);
		}
	}
}
