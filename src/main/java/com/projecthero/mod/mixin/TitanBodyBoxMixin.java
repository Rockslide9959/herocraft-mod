package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.titan.TitanBodyBox;
import com.projecthero.mod.titan.entity.TitanEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: the Titan boss's bounding box is hit as its posed body ({@link TitanBodyBox}); blocks still see the 4.4 x 18 box it moves
 * with. Both sides, so every player's crosshair sees the body too.
 */
@Mixin(Entity.class)
public abstract class TitanBodyBoxMixin {
	@ModifyVariable(method = "setBoundingBox", at = @At("HEAD"), argsOnly = true)
	private AABB projecthero$titanBodyBox(AABB box) {
		if ((Object) this instanceof TitanEntity titan && !(box instanceof TitanBodyBox)) {
			return new TitanBodyBox(titan, box);
		}
		return box;
	}
}
