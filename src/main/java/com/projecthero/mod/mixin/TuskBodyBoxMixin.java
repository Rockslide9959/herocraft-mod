package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskBody;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** v0.18.2 Tusk: a crawling Tusk user's bounding box is hit as a whole lying body ({@link TuskBody.Box}); blocks still see the small one. */
@Mixin(Entity.class)
public abstract class TuskBodyBoxMixin {
	@ModifyVariable(method = "setBoundingBox", at = @At("HEAD"), argsOnly = true)
	private AABB projecthero$tuskBody(AABB box) {
		return (Object) this instanceof Player p && !(box instanceof TuskBody.Box) && Tusk.crippled(p) ? new TuskBody.Box(p, box) : box;
	}
}
