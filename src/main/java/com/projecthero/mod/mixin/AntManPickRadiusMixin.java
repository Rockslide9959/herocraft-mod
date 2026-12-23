package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.data.AntManState;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: "make ant mans tiny form 1 pixel tall"): at 1 px his hitbox is 0.02 x 0.06 blocks, too small to aim a sword at.
 * A tiny Ant-Man's pick radius (only how close another player's crosshair must come; never his collision or what he can fit
 * through) is widened to {@link #TINY_PICK}, so other players and the crosshair can still find him.
 */
@Mixin(Entity.class)
public abstract class AntManPickRadiusMixin {
	private static final float TINY_PICK = 0.06f;

	@Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true)
	private void projecthero$tinyAntManPick(CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof Player p) {
			AntManState s = AntMan.peek(p);
			if (s != null && s.hasPower && s.size == AntManState.SIZE_TINY && cir.getReturnValueF() < TINY_PICK) {
				cir.setReturnValue(TINY_PICK);
			}
		}
	}
}
