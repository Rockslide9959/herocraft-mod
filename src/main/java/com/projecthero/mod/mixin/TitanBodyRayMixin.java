package com.projecthero.mod.mixin;

import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.titan.TitanBodyRays;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: vanilla's entity ray searches meet the Titan boss's posed body boxes, not its vanilla box (see
 * {@link TitanBodyRays}). The first pair covers the crosshair pick (and powers' look-vector aim); the second pair
 * covers projectiles (arrows, tridents, thrown items, and every power that uses the projectile search).
 */
@Mixin(ProjectileUtil.class)
public abstract class TitanBodyRayMixin {
	private static final String PICK = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;"
			+ "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)"
			+ "Lnet/minecraft/world/phys/EntityHitResult;";
	private static final String PROJECTILE = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;"
			+ "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;"
			+ "Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;";

	@ModifyVariable(method = PICK, at = @At("HEAD"), argsOnly = true)
	private static Predicate<Entity> projecthero$pickSkipsTitanBox(Predicate<Entity> filter) {
		return TitanBodyRays.wrap(filter);
	}

	@Inject(method = PICK, at = @At("RETURN"), cancellable = true)
	private static void projecthero$pickTitanBody(Entity shooter, Vec3 from, Vec3 to, AABB box, Predicate<Entity> filter,
			double maxDistSq, CallbackInfoReturnable<EntityHitResult> cir) {
		EntityHitResult vanilla = cir.getReturnValue();
		EntityHitResult hit = TitanBodyRays.pick(shooter.level(), shooter, from, to, box, filter, 0.0, true, maxDistSq, vanilla);
		if (hit != vanilla) {
			cir.setReturnValue(hit);
		}
	}

	@ModifyVariable(method = PROJECTILE, at = @At("HEAD"), argsOnly = true)
	private static Predicate<Entity> projecthero$projectileSkipsTitanBox(Predicate<Entity> filter) {
		return TitanBodyRays.wrap(filter);
	}

	@Inject(method = PROJECTILE, at = @At("RETURN"), cancellable = true)
	private static void projecthero$projectileTitanBody(Level level, Entity projectile, Vec3 from, Vec3 to, AABB box,
			Predicate<Entity> filter, float inflate, CallbackInfoReturnable<EntityHitResult> cir) {
		EntityHitResult vanilla = cir.getReturnValue();
		EntityHitResult hit = TitanBodyRays.pick(level, projectile, from, to, box, filter, inflate, false, Double.MAX_VALUE, vanilla);
		if (hit != vanilla) {
			cir.setReturnValue(hit);
		}
	}
}
