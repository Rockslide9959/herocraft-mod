package com.projecthero.mod.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.server.DimensionLocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.portal.PortalShape;

/**
 * v0.18.2 (user): "the nether portal cant be lit" while the Nether is locked. {@code findEmptyPortalShape} is only used to light
 * a frame (fire placed by flint and steel, fire charges, dispensers, lava or spreading fire, in {@code BaseFireBlock}), so with
 * no shape the fire is just fire and no portal blocks form. Existing portals still refuse entry ({@code ServerRulesNetherPortalMixin}).
 */
@Mixin(PortalShape.class)
public abstract class ServerRulesPortalLightMixin {
	@Inject(method = "findEmptyPortalShape", at = @At("HEAD"), cancellable = true)
	private static void projecthero$locked(LevelAccessor level, BlockPos pos, Direction.Axis axis, CallbackInfoReturnable<Optional<PortalShape>> cir) {
		if (level.getServer() != null && DimensionLocks.locked(level.getServer(), Level.NETHER)) {
			cir.setReturnValue(Optional.empty());
		}
	}
}
