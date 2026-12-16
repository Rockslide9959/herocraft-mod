package com.projecthero.mod.subpen.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7: a <b>drowned sailor</b> -- the Sub Pen's old crew, still at their posts. Vanilla drowned behaviour (swims,
 * throws tridents) on the player model in a detailed waterlogged naval-uniform skin. Unlike a vanilla drowned it hunts
 * you in daylight and out of the water too, never burns, never spawns as a baby or a jockey and never calls zombie
 * reinforcements. Persistent (the dungeon places it).
 */
public class DrownedSailor extends Drowned {
	public DrownedSailor(EntityType<? extends DrownedSailor> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 32.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
	}

	@Override
	public boolean okTarget(LivingEntity target) {
		return target != null;
	}

	@Override
	protected boolean isSunSensitive() {
		return false;
	}

	@Override
	protected void randomizeReinforcementsChance() {
		var attr = getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
		if (attr != null) {
			attr.setBaseValue(0.0);
		}
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data == null ? new Zombie.ZombieGroupData(false, false) : data);
		setBaby(false);
		return out;
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		ItemStack weapon = random.nextFloat() < 0.35f ? new ItemStack(Items.TRIDENT) : new ItemStack(Items.IRON_SWORD);
		setItemSlot(EquipmentSlot.MAINHAND, weapon);
		setDropChance(EquipmentSlot.MAINHAND, 0.0f);
	}
}
