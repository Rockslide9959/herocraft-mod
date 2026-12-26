package com.projecthero.mod.mixin;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.projecthero.mod.dampener.DampenedAttribute;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** v0.18.11 Power Dampener: while dampened, a power's modifiers stay on the attribute but are left out of its sum and of what clients are sent. */
@Mixin(AttributeInstance.class)
public abstract class DampenedAttributeMixin implements DampenedAttribute {
	@Unique
	private boolean projecthero$dampened;

	@Shadow
	protected abstract void setDirty();

	@Override
	public void projecthero$dampen(boolean on) {
		if (projecthero$dampened != on) {
			projecthero$dampened = on;
			setDirty();
		}
	}

	@ModifyReturnValue(method = "getModifiersOrEmpty", at = @At("RETURN"))
	private Collection<AttributeModifier> projecthero$withoutPowers(Collection<AttributeModifier> all) {
		return projecthero$dampened && !all.isEmpty() ? all.stream().filter(m -> !DampenedAttribute.isPower(m.id())).toList() : all;
	}

	@ModifyReturnValue(method = "getModifiers()Ljava/util/Set;", at = @At("RETURN"))
	private Set<AttributeModifier> projecthero$sentWithoutPowers(Set<AttributeModifier> all) {
		return projecthero$dampened && !all.isEmpty() ? all.stream().filter(m -> !DampenedAttribute.isPower(m.id())).collect(Collectors.toUnmodifiableSet()) : all;
	}
}
