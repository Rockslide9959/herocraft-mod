package com.projecthero.mod.mixin;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTickList;

/** v0.18.11 The Incursion: while everybody is in Battleworld nothing moves in the old world. Only its clock goes on, because every timer of the mod reads it. */
@Mixin(ServerLevel.class)
public abstract class ClosedWorldLevelMixin {
	@Shadow
	protected abstract void tickTime();

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/TickRateManager;runsNormally()Z"))
	private boolean projecthero$stands(TickRateManager rate, Operation<Boolean> run) {
		return run.call(rate) && !ClosedWorld.frozen((ServerLevel) (Object) this);
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/entity/EntityTickList;forEach(Ljava/util/function/Consumer;)V"))
	private void projecthero$nobodyMoves(EntityTickList list, Consumer<Entity> each, Operation<Void> run) {
		if (!ClosedWorld.frozen((ServerLevel) (Object) this)) {
			run.call(list, each);
		}
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tickBlockEntities()V"))
	private void projecthero$nothingWorks(ServerLevel level, Operation<Void> run) {
		if (!ClosedWorld.frozen(level)) {
			run.call(level);
		}
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void projecthero$clockGoesOn(BooleanSupplier time, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		if (self.tickRateManager().runsNormally() && ClosedWorld.frozen(self)) {
			tickTime();
		}
	}
}
