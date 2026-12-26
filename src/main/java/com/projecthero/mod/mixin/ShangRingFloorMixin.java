package com.projecthero.mod.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.projecthero.mod.shangchi.RingConstructs;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.11 Shang-Chi's Ring Bridge is solid underfoot for everyone, both sides, without placing a block ({@link RingConstructs#floors}). */
@Mixin(Entity.class)
public abstract class ShangRingFloorMixin {
	@ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<VoxelShape> projecthero$ringFloor(List<VoxelShape> original, Vec3 movement) {
		Entity self = (Entity) (Object) this;
		if (!(self instanceof LivingEntity)) {
			return original;
		}
		List<AABB> rings = RingConstructs.floors(self, self.getBoundingBox().expandTowards(movement));
		List<AABB> slabs = com.projecthero.mod.shangchi.temple.TempleMaster.floors(self, self.getBoundingBox().expandTowards(movement)); // the Temple Master's court
		if (rings.isEmpty() && slabs.isEmpty()) {
			return original;
		}
		List<VoxelShape> all = new ArrayList<>(original);
		for (AABB b : rings) {
			all.add(Shapes.create(b));
		}
		for (AABB b : slabs) {
			all.add(Shapes.create(b));
		}
		return all;
	}
}
