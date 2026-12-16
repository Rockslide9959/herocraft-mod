package com.projecthero.mod.coraltemple.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7: a <b>Tide Cultist</b> -- the Coral Temple's guards, on the player model in a detailed skin per kind (the Drowned's
 * brain underneath, so they swim after you through the flooded halls and walk the dry sanctum). Never babies, never
 * burn in daylight, never call zombie reinforcements, and hunt you on land too (a Drowned only does in water or at
 * night).
 * <ul>
 * <li><b>Acolyte</b>: a coral-hilted blade (an iron sword).</li>
 * <li><b>Harpooner</b>: a trident, thrown from range like a Drowned.</li>
 * </ul>
 */
public class TideCultist extends Drowned implements CoralTempleFoe {
	public enum Kind {
		ACOLYTE, HARPOONER;

		public String skin() {
			return "cultist_" + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(TideCultist.class, EntityDataSerializers.BYTE);

	public TideCultist(EntityType<? extends TideCultist> type, Level level) {
		super(type, level);
		this.xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Drowned.createAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, (byte) 0);
	}

	public Kind kind() {
		Kind[] all = Kind.values();
		return all[Math.floorMod(entityData.get(DATA_KIND), all.length)];
	}

	public void setKind(Kind kind) {
		entityData.set(DATA_KIND, (byte) kind.ordinal());
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(kind() == Kind.HARPOONER ? Items.TRIDENT : Items.IRON_SWORD));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setBaby(false);
		populateDefaultEquipmentSlots(random, difficulty);
		setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		setCanPickUpLoot(false);
		if (getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE) != null) {
			getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(0.0);
		}
		return out;
	}

	@Override
	public void setBaby(boolean baby) {
		super.setBaby(false);
	}

	@Override
	protected boolean isSunSensitive() {
		return false;
	}

	@Override
	public boolean okTarget(LivingEntity target) {
		return target != null && !(target instanceof CoralTempleFoe);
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

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putString("CultistKind", kind().name());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		try {
			setKind(Kind.valueOf(tag.getString("CultistKind")));
		} catch (IllegalArgumentException ex) {
			setKind(Kind.ACOLYTE);
		}
	}
}
