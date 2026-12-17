package com.projecthero.mod.atlantis.entity;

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
 * v0.18.7: an <b>Atlantean Soldier</b> -- a living warrior of the Sunken City in teal scale and a bronze fin-crested helm,
 * trident in hand. Player-model human in a detailed skin ({@link Skin}, {@code textures/entity/atlantis/}); the body is the
 * vanilla drowned's (so it swims, thrusts and throws its trident like one) without the drowned's undead habits: no sunburn,
 * no gurgling, no swimming up to the surface at night, no baby or jockey spawns, no reinforcements, no picking up loot. Like
 * the drowned it hunts in the water: by day a player standing in one of the city's air pockets is left alone.
 * {@link Skin#CAPTAIN} is the Tide Captain of the Hall of Tides (stronger, white-and-gold).
 */
public class AtlanteanSoldier extends Drowned {
	private static final EntityDataAccessor<Byte> DATA_SKIN = SynchedEntityData.defineId(AtlanteanSoldier.class, EntityDataSerializers.BYTE);
	public static final String TAG = "projecthero.atlantis_guard";

	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/atlantis/soldier_a.png <- https://www.minecraftskins.com/skin/18002234/atlantean-guard--atlantis-will-rise---ce-/
	//   textures/entity/atlantis/soldier_b.png <- https://www.minecraftskins.com/skin/18707396/undead-atlantean/
	//   textures/entity/atlantis/tide_captain.png <- https://www.minecraftskins.com/skin/14313308/knight-of-atlantis/
	public enum Skin {
		SOLDIER_A("soldier_a"), SOLDIER_B("soldier_b"), CAPTAIN("tide_captain");

		private final ResourceLocation texture;

		Skin(String name) {
			this.texture = ProjectHeroMod.id("textures/entity/atlantis/" + name + ".png");
		}

		public ResourceLocation texture() {
			return texture;
		}
	}

	public AtlanteanSoldier(EntityType<? extends AtlanteanSoldier> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 36.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SKIN, (byte) 0);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// drop the drowned's "go to the beach" (5) and "swim up to the surface at night" (6): a soldier keeps to his city
		goalSelector.getAvailableGoals().removeIf(w -> w.getPriority() == 5 || w.getPriority() == 6);
	}

	public Skin skin() {
		int i = entityData.get(DATA_SKIN);
		Skin[] all = Skin.values();
		return i >= 0 && i < all.length ? all[i] : Skin.SOLDIER_A;
	}

	public void setSkin(Skin skin) {
		entityData.set(DATA_SKIN, (byte) skin.ordinal());
	}

	public boolean captain() {
		return skin() == Skin.CAPTAIN;
	}

	/** Makes this soldier the Tide Captain: white-and-gold skin, 60 health, harder hits. */
	public void makeCaptain() {
		setSkin(Skin.CAPTAIN);
		var hp = getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) {
			hp.setBaseValue(60.0);
		}
		var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmg != null) {
			dmg.setBaseValue(8.0);
		}
		var armour = getAttribute(Attributes.ARMOR);
		if (armour != null) {
			armour.setBaseValue(10.0);
		}
		setHealth(getMaxHealth());
		xpReward = 25;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, new Zombie.ZombieGroupData(false, false));
		setBaby(false);
		setCanPickUpLoot(false);
		var reinf = getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
		if (reinf != null) {
			reinf.setBaseValue(0.0);
		}
		setSkin(random.nextBoolean() ? Skin.SOLDIER_A : Skin.SOLDIER_B);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
		setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		setDropChance(EquipmentSlot.MAINHAND, 0.05f);
		addTag(TAG);
		return out;
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
	}

	@Override
	protected boolean isSunSensitive() {
		return false;
	}

	@Override
	protected boolean convertsInWater() {
		return false;
	}

	@Override
	public boolean isBaby() {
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
		return SoundEvents.ARMOR_EQUIP_CHAIN.value();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("AtlantisSkin", entityData.get(DATA_SKIN));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("AtlantisSkin")) {
			entityData.set(DATA_SKIN, tag.getByte("AtlantisSkin"));
		}
	}
}
