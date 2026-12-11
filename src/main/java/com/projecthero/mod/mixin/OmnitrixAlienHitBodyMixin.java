package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.omnitrix.alien.AlienHitBody;
import com.projecthero.mod.stand.TuskBody;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.5 (Way Big): a giant alien's bounding box is hit as his whole drawn body ({@link AlienHitBody.Box}); blocks still see the small
 * box he moves with. Both sides, so other players' crosshairs see the body too.
 */
@Mixin(Entity.class)
public abstract class OmnitrixAlienHitBodyMixin {
	@ModifyVariable(method = "setBoundingBox", at = @At("HEAD"), argsOnly = true)
	private AABB projecthero$alienHitBody(AABB box) {
		if ((Object) this instanceof Player p && !(box instanceof AlienHitBody.Box) && !(box instanceof TuskBody.Box)
				&& AlienHitBody.parts(p) != null) {
			return new AlienHitBody.Box(p, box);
		}
		return box;
	}
}
