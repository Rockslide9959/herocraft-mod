package com.projecthero.mod.hellgate.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: a <b>demon</b> of the Hell Gate -- red-skinned, horned, in blackened plate and a contract-scrap tabard, with a burning
 * blade (a golden sword). Its hits set you alight. A <b>demon brute</b> ({@link #makeBrute}) is the heavy: a hulking grey-horned
 * gate warden with a netherite axe, more health and armour.
 */
public class HellDemon extends HellMob {
	public static final double BRUTE_HEALTH = 70.0;
	private boolean brute;

	public HellDemon(EntityType<? extends HellDemon> type, Level level) {
		super(type, level);
		this.xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.FOLLOW_RANGE, 36.0);
	}

	@Override
	protected Skin defaultHellSkin() {
		return Skin.DEMON_A;
	}

	@Override
	protected void outfit() {
		setHellSkin(random.nextBoolean() ? Skin.DEMON_A : Skin.DEMON_B);
		arm(new ItemStack(Items.GOLDEN_SWORD));
		setDropChance(EquipmentSlot.MAINHAND, 0f);
	}

	public boolean isBrute() {
		return brute;
	}

	/** The gate warden: 70 health, 10 armour, 9 damage, a netherite axe. */
	public void makeBrute() {
		brute = true;
		setHellSkin(Skin.BRUTE);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(BRUTE_HEALTH);
		getAttribute(Attributes.ARMOR).setBaseValue(10.0);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(9.0);
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
		setHealth(getMaxHealth());
		arm(new ItemStack(Items.NETHERITE_AXE));
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		this.xpReward = 20;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && !target.fireImmune()) {
			target.igniteForSeconds(brute ? 5 : 3);
		}
		return hit;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Brute", brute);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		brute = tag.getBoolean("Brute");
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PIGLIN_BRUTE_ANGRY;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PIGLIN_BRUTE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BLAZE_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return brute ? 0.6f : 0.8f;
	}
}
