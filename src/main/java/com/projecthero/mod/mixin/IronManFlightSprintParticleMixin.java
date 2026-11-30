package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 round 4 (user: "remove the particle effects from the repulsor flights"): vanilla throws block-crack "sprint" particles
 * from the block just under a sprinting player even off the ground, so skimming the floor in sprint flight kicked up dirt bits
 * behind the boots. No sprint particles while Iron Man flight is on (the synced {@code IRON_MAN_FLYING} flag, so every client
 * agrees).
 */
@Mixin(Entity.class)
public abstract class IronManFlightSprintParticleMixin {
	@Inject(method = "canSpawnSprintParticle", at = @At("HEAD"), cancellable = true)
	private void projecthero$noSprintDustInFlight(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Player p && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			cir.setReturnValue(false);
		}
	}
}
