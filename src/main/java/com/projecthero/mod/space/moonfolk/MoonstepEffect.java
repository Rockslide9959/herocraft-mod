package com.projecthero.mod.space.moonfolk;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** v0.18.2: Moonstep, from Moonfolk food: you weigh less than half, jump higher and land softly, in any world. */
public final class MoonstepEffect extends MobEffect {
	public MoonstepEffect() {
		super(MobEffectCategory.BENEFICIAL, 0x9FE8F2);
		addAttributeModifier(Attributes.GRAVITY, ProjectHeroMod.id("moonstep_gravity"), -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		addAttributeModifier(Attributes.JUMP_STRENGTH, ProjectHeroMod.id("moonstep_jump"), 0.04, AttributeModifier.Operation.ADD_VALUE);
		addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, ProjectHeroMod.id("moonstep_fall"), 14, AttributeModifier.Operation.ADD_VALUE);
	}
}
