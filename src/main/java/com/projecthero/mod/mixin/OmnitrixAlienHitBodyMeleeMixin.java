package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.omnitrix.alien.AlienHitBody;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.5 (Way Big): a mob in reach of a giant alien's body can hit it, not only his feet ({@link AlienHitBody}; the vanilla check reads
 * the small box's corners).
 */
@Mixin(Mob.class)
public abstract class OmnitrixAlienHitBodyMeleeMixin {
	@Shadow
	protected abstract AABB getAttackBoundingBox();

	@Inject(method = "isWithinMeleeAttackRange", at = @At("RETURN"), cancellable = true)
	private void projecthero$alienHitBody(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && target instanceof Player p && !p.isPassenger() && p.getBoundingBox() instanceof AlienHitBody.Box box
				&& box.intersects(getAttackBoundingBox())) {
			cir.setReturnValue(true);
		}
	}
}
