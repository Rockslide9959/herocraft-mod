package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.space.mars.worm.SandwormConfig;
import com.projecthero.mod.space.mars.worm.WormHunt;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;

/** v0.18.2: the Sandworm hears explosions. */
@Mixin(Explosion.class)
public abstract class WormNoiseMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "finalizeExplosion", at = @At("HEAD"))
	private void projecthero$wormHears(boolean spawnParticles, CallbackInfo ci) {
		if (level instanceof ServerLevel server) {
			WormHunt.noise(server, ((Explosion) (Object) this).center(), SandwormConfig.noise().explosion);
		}
	}
}
