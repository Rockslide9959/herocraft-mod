package com.projecthero.mod.abyssalrig.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7 Abyssal Research Rig: a <b>mercenary diver</b> -- Doctor Benthos's hired guns. Player model with a detailed
 * skin (a wetsuit, rebreather and visor, tanks on the back, drawn by {@code RigClient}). Built on the drowned so they
 * swim and fight under water as well as in the dry decks, but they are not undead: no burning, no groans, no babies, no
 * reinforcements, no wandering off to beaches.
 * <ul>
 * <li>{@link Kind#KNIFE} -- a dive knife (iron sword), fast; {@link Kind#HARPOON} -- throws harpoons (tridents that cannot be
 * picked up); {@link Kind#CHIEF} -- the dive chief, tougher, an axe.</li>
 * </ul>
 */
public class RigDiver extends Drowned {
	private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(RigDiver.class, EntityDataSerializers.BYTE);

	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/abyssal_rig/diver_a.png <- https://www.minecraftskins.com/skin/15071566/deap-sea-diver/
	//   textures/entity/abyssal_rig/diver_b.png <- https://www.minecraftskins.com/skin/22213471/sea-strider/
	//   textures/entity/abyssal_rig/diver_chief.png <- https://www.minecraftskins.com/skin/23798735/--deep-sea-diver--/
	public enum Kind {
		KNIFE("diver_a"), HARPOON("diver_b"), CHIEF("diver_chief");

		private final ResourceLocation texture;

		Kind(String skin) {
			this.texture = ProjectHeroMod.id("textures/entity/abyssal_rig/" + skin + ".png");
		}

		public ResourceLocation texture() {
			return texture;
		}
	}

	public RigDiver(EntityType<? extends RigDiver> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Drowned.createAttributes()
				.add(Attributes.MAX_HEALTH, 34.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, (byte) 0);
	}

	public Kind kind() {
		int i = entityData.get(DATA_KIND);
		Kind[] all = Kind.values();
		return i >= 0 && i < all.length ? all[i] : Kind.KNIFE;
	}

	/** Sets the kind and its gear (call after {@code finalizeSpawn}). */
	public void setKind(Kind kind) {
		entityData.set(DATA_KIND, (byte) kind.ordinal());
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (kind) {
			case HARPOON -> Items.TRIDENT;
			case CHIEF -> Items.IRON_AXE;
			default -> Items.IRON_SWORD;
		}));
		setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		setDropChance(EquipmentSlot.MAINHAND, 0.0f);
		if (kind == Kind.CHIEF) {
			var hp = getAttribute(Attributes.MAX_HEALTH);
			if (hp != null) {
				hp.setBaseValue(60.0);
			}
			var armour = getAttribute(Attributes.ARMOR);
			if (armour != null) {
				armour.setBaseValue(10.0);
			}
			setHealth(getMaxHealth());
		}
	}

	@Override
	protected void addBehaviourGoals() {
		goalSelector.addGoal(2, new HarpoonGoal(this));
		goalSelector.addGoal(3, new KnifeGoal(this));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
		goalSelector.addGoal(7, new RandomStrollGoal(this, 0.8));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	boolean throwsHarpoons() {
		return getMainHandItem().is(Items.TRIDENT);
	}

	/** Divers fight anyone, wet or dry, day or night. */
	@Override
	public boolean okTarget(LivingEntity target) {
		return target != null;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setBaby(false);
		setCanPickUpLoot(false);
		setKind(kind());
		return out;
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
	}

	@Override
	protected void randomizeReinforcementsChance() {
	}

	@Override
	protected void handleAttributes(float difficulty) {
	}

	@Override
	protected boolean isSunSensitive() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	@Override
	protected SoundEvent getStepSound() {
		return SoundEvents.ARMOR_EQUIP_IRON.value();
	}

	@Override
	protected ItemStack getSkull() {
		return ItemStack.EMPTY;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("RigKind", entityData.get(DATA_KIND));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(DATA_KIND, tag.getByte("RigKind"));
	}

	/** Harpooners keep their distance and throw. */
	static final class HarpoonGoal extends RangedAttackGoal {
		private final RigDiver diver;

		HarpoonGoal(RigDiver diver) {
			super(diver, 1.0, 40, 12.0f);
			this.diver = diver;
		}

		@Override
		public boolean canUse() {
			return diver.throwsHarpoons() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return diver.throwsHarpoons() && super.canContinueToUse();
		}
	}

	/** Everyone else closes in. */
	static final class KnifeGoal extends ZombieAttackGoal {
		private final RigDiver diver;

		KnifeGoal(RigDiver diver) {
			super(diver, 1.1, false);
			this.diver = diver;
		}

		@Override
		public boolean canUse() {
			return !diver.throwsHarpoons() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !diver.throwsHarpoons() && super.canContinueToUse();
		}
	}
}
