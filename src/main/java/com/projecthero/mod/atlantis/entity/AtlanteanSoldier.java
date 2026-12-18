package com.projecthero.mod.atlantis.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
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
		SOLDIER_A("soldier_a"), SOLDIER_B("soldier_b"), CAPTAIN("tide_captain"),
		/** v0.18.7 Charybdis rework: soldier_b's undead Atlantean re-dyed into violet abyss robes, eyes glowing (scratchpad/v0187/gen_charybdis_v2_v0187.js). */
		CHANTER("abyssal_chanter");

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

	// ---------------------------------------------------------------- v0.18.7 Charybdis rework: the Abyssal Chanters

	public static final double CHANTER_HEALTH = 50.0;
	public static final int BOLT_EVERY = 70;
	public static final int BOLT_WINDUP = 15;
	public static final double BOLT_RANGE = 24.0;
	public static final float BOLT_DAMAGE = 4f;
	private static final DustParticleOptions VIOLET = new DustParticleOptions(new org.joml.Vector3f(0.7f, 0.35f, 1.0f), 1.2f);

	private BlockPos altar;
	private int boltClock;
	private ServerPlayer boltAt;

	public boolean chanter() {
		return skin() == Skin.CHANTER;
	}

	public BlockPos altar() {
		return altar;
	}

	/**
	 * Makes this soldier an <b>Abyssal Chanter</b> standing on {@code altar} (a Tide Altar): violet robes, empty hands raised, 50 health.
	 * It never leaves its altar; every {@link #BOLT_EVERY} ticks it fires a telegraphed tide bolt at the nearest swimmer in sight.
	 */
	public void makeChanter(BlockPos altar) {
		setSkin(Skin.CHANTER);
		this.altar = altar.immutable();
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		var hp = getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) {
			hp.setBaseValue(CHANTER_HEALTH);
		}
		var kb = getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kb != null) {
			kb.setBaseValue(0.6);
		}
		setHealth(getMaxHealth());
		boltClock = random.nextInt(BOLT_EVERY);
		xpReward = 15;
		setCustomName(net.minecraft.network.chat.Component.translatable("entity.projecthero.abyssal_chanter"));
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!chanter() || altar == null || !(level() instanceof ServerLevel server)) {
			return;
		}
		// hold the altar: no chasing, no trident
		getNavigation().stop();
		setTarget(null);
		Vec3 stand = Vec3.atBottomCenterOf(altar.above());
		Vec3 off = stand.subtract(position());
		if (off.lengthSqr() > 0.6 * 0.6) {
			setDeltaMovement(off.normalize().scale(Math.min(0.25, off.length() * 0.3)));
		} else {
			setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
		}
		if (tickCount % 20 == 0) {
			server.sendParticles(ParticleTypes.NAUTILUS, getX(), getY() + 2.2, getZ(), 3, 0.3, 0.2, 0.3, 0.4);
		}
		// tide bolts
		boltClock++;
		if (boltAt == null && boltClock >= BOLT_EVERY) {
			boltAt = boltTarget(server);
			boltClock = boltAt == null ? BOLT_EVERY - 10 : 0;
			if (boltAt != null) {
				server.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.2f, 0.7f);
			}
		}
		if (boltAt != null) {
			lookAt(boltAt, 30f, 30f);
			Vec3 from = getEyePosition(), to = boltAt.position().add(0, boltAt.getBbHeight() * 0.5, 0);
			if (boltClock % 3 == 0) {
				for (int i = 1; i <= 8; i++) {
					Vec3 p = from.lerp(to, i / 8.0 * Math.min(1.0, boltClock / (double) BOLT_WINDUP));
					server.sendParticles(VIOLET, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
				}
			}
			if (boltClock >= BOLT_WINDUP) {
				if (boltAt.isAlive() && hasLineOfSight(boltAt) && boltAt.distanceTo(this) <= BOLT_RANGE + 4) {
					boltAt.hurt(damageSources().indirectMagic(this, this), BOLT_DAMAGE);
					server.sendParticles(ParticleTypes.WITCH, to.x, to.y, to.z, 12, 0.3, 0.3, 0.3, 0.05);
				}
				boltAt = null;
				boltClock = 0;
			}
		}
	}

	private ServerPlayer boltTarget(ServerLevel server) {
		ServerPlayer best = null;
		double bestD = BOLT_RANGE * BOLT_RANGE;
		for (ServerPlayer p : server.players()) {
			if (!p.isAlive() || p.isCreative() || p.isSpectator()) {
				continue;
			}
			double d = p.distanceToSqr(this);
			if (d < bestD && hasLineOfSight(p)) {
				bestD = d;
				best = p;
			}
		}
		return best;
	}

	@Override
	public void knockback(double strength, double x, double z) {
		super.knockback(chanter() ? strength * 0.3 : strength, x, z);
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
		if (altar != null) {
			tag.put("ChanterAltar", NbtUtils.writeBlockPos(altar));
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("AtlantisSkin")) {
			entityData.set(DATA_SKIN, tag.getByte("AtlantisSkin"));
		}
		NbtUtils.readBlockPos(tag, "ChanterAltar").ifPresent(p -> altar = p);
	}
}
