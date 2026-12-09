package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.server.HeroBorders;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;

/**
 * v0.18.2 (user): every player dimension change in 1.21.1 ends here (portals, {@code /tp} and {@code /execute in}, power
 * teleports, seamless space travel). A locked dimension refuses non-ops (the player stays put with the message), and an arrival
 * outside the target's border is moved inside it.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerRulesChangeDimensionMixin {
	@Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
	private void projecthero$locked(DimensionTransition t, CallbackInfoReturnable<Entity> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (t.newLevel() != null && t.newLevel() != self.level() && DimensionLocks.refuse(self, t.newLevel().dimension())) {
			cir.setReturnValue(null);
		}
	}

	@ModifyVariable(method = "changeDimension", at = @At("HEAD"), argsOnly = true)
	private DimensionTransition projecthero$insideBorder(DimensionTransition t) {
		return t == null ? null : HeroBorders.clampArrival(t);
	}
}
