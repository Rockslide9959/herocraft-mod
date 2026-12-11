package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.space.loot.SquadLoot;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;

/** v0.18.5: explosions leave space squad chests standing, so nobody can blow up every squad's loot ({@link SquadLoot}). */
@Mixin(Explosion.class)
public abstract class SquadLootExplosionMixin {
	@Shadow
	@Final
	private Level level;

	@Shadow
	@Final
	private ObjectArrayList<BlockPos> toBlow;

	@Inject(method = "explode", at = @At("TAIL"))
	private void projecthero$spareSquadChests(CallbackInfo ci) {
		if (!level.isClientSide()) {
			toBlow.removeIf(p -> SquadLoot.protectedAt(level, p));
		}
	}
}
