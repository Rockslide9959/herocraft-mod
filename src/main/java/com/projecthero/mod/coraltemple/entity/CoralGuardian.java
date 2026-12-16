package com.projecthero.mod.coraltemple.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: a <b>Coral Guardian</b> -- the temple's guardian-kin: a vanilla Guardian's brain (laser, spikes) in a coral-pink
 * and gold shell, a little tougher. Allied with the cultists and the Priestess.
 */
public class CoralGuardian extends Guardian implements CoralTempleFoe {
	public CoralGuardian(EntityType<? extends CoralGuardian> type, Level level) {
		super(type, level);
		this.xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Guardian.createAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.ATTACK_DAMAGE, 7.0);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return other instanceof CoralTempleFoe || super.isAlliedTo(other);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof CoralTempleFoe && source.getEntity() != this) {
			return false;
		}
		return super.hurt(source, amount);
	}
}
