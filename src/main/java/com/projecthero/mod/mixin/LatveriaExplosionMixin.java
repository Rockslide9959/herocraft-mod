package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.incursion.latveria.LatveriaGuard;

import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;

/** v0.18.11 The Incursion: explosions leave Doom's castle standing, and shake no blocks out of it. */
@Mixin(Explosion.class)
public abstract class LatveriaExplosionMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "finalizeExplosion", at = @At("HEAD"))
	private void projecthero$castleStands(boolean spawnParticles, CallbackInfo ci) {
		if (!level.isClientSide) {
			LatveriaGuard.explosion(level, ((Explosion) (Object) this).getToBlow());
			com.projecthero.mod.incursion.battleworld.Battleworld.explosion(level, ((Explosion) (Object) this).getToBlow());
			((Explosion) (Object) this).getToBlow().removeIf(pos -> com.projecthero.mod.incursion.other.OtherEarth.guarded(level, pos));
		}
	}
}
