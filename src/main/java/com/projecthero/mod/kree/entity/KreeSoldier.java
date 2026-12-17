package com.projecthero.mod.kree.entity;

import java.util.EnumSet;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.kree.KreeShip;
import com.projecthero.mod.kree.item.KreeItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>Kree soldier</b> of the crashed warship -- a blue-skinned alien trooper in green-and-black Kree armour with
 * gold trim and a glowing visor, on the player model in a detailed skin. Two kinds ({@link Role}):
 * <ul>
 * <li><b>Rifleman</b>: an energy rifle. Keeps 6-12 blocks off, aims {@link #AIM_TICKS} (rifle up), then a two-shot burst
 * of green-gold plasma ({@link #BOLT_DAMAGE} each), {@link #BURST_REST} ticks between bursts.</li>
 * <li><b>Shield trooper</b>: a shield and a blade. Walks you down; anything that hits him from the front -- bolts and arrows
 * stopped dead, blows cut to {@link #FRONT_MELEE} -- so flank him.</li>
 * </ul>
 * Crew ({@link KreeShip#CREW_TAG}): their fire passes each other, the ship's vents and gravity plates ignore them.
 */
public class KreeSoldier extends Monster {
	public static final int AIM_TICKS = 16;
	public static final int BURST_GAP = 6;
	public static final int BURST_REST = 34;
	public static final float BOLT_DAMAGE = 5.0f;
	public static final float BOLT_SPEED = 1.4f;
	public static final float FRONT_MELEE = 0.4f;
	public static final byte ACTION_NONE = 0;
	public static final byte ACTION_AIM = 1;

	public enum Role {
		RIFLE, SHIELD
	}

	/** The soldier skins, {@code textures/entity/kree/<name>.png} (+ {@code _glow}), painted by {@code scratchpad/v0187/gen_kree_warship.js}. */
	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/kree/trooper_a.png <- https://www.minecraftskins.com/skin/22843683/starship-trooper/
	//   textures/entity/kree/trooper_b.png <- https://www.minecraftskins.com/skin/19942958/kree-warrior/
	//   textures/entity/kree/guard_a.png <- https://www.minecraftskins.com/skin/15563603/kree-soldier/
	//   textures/entity/kree/guard_b.png <- https://www.minecraftskins.com/skin/20351016/tell-karr-kree/
	public enum Skin {
		TROOPER_A("trooper_a"), TROOPER_B("trooper_b"), GUARD_A("guard_a"), GUARD_B("guard_b");

		private final ResourceLocation texture;
		private final ResourceLocation glow;

		Skin(String name) {
			this.texture = ProjectHeroMod.id("textures/entity/kree/" + name + ".png");
			this.glow = ProjectHeroMod.id("textures/entity/kree/" + name + "_glow.png");
		}

		public ResourceLocation texture() {
			return texture;
		}

		public ResourceLocation glow() {
			return glow;
		}
	}

	private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(KreeSoldier.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_SKIN = SynchedEntityData.defineId(KreeSoldier.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(KreeSoldier.class, EntityDataSerializers.BYTE);

	public int shotsFired;

	public KreeSoldier(EntityType<? extends KreeSoldier> type, Level level) {
		super(type, level);
		this.xpReward = 12;
		addTag(KreeShip.CREW_TAG);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 34.0)
				.add(Attributes.MOVEMENT_SPEED, 0.31)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.ARMOR_TOUGHNESS, 2.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ROLE, (byte) 0);
		builder.define(DATA_SKIN, (byte) 0);
		builder.define(DATA_ACTION, ACTION_NONE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new RifleGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false) {
			@Override
			public boolean canUse() {
				LivingEntity t = getTarget();
				return (role() == Role.SHIELD || (t != null && distanceToSqr(t) < 2.5 * 2.5)) && super.canUse();
			}
		});
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, KreeSoldier.class, KreeCommanderBoss.class).setAlertOthers(KreeSoldier.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// ---------------------------------------------------------------- state

	public Role role() {
		return entityData.get(DATA_ROLE) == 1 ? Role.SHIELD : Role.RIFLE;
	}

	public Skin skin() {
		int i = entityData.get(DATA_SKIN);
		Skin[] all = Skin.values();
		return i >= 0 && i < all.length ? all[i] : Skin.TROOPER_A;
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	void setAction(byte a) {
		if (entityData.get(DATA_ACTION) != a) {
			entityData.set(DATA_ACTION, a);
		}
	}

	/** Makes this a rifleman or a shield trooper, with the matching skin and kit. */
	public void setRole(Role role) {
		entityData.set(DATA_ROLE, (byte) role.ordinal());
		boolean b = random.nextBoolean();
		entityData.set(DATA_SKIN, (byte) (role == Role.SHIELD ? (b ? Skin.GUARD_A : Skin.GUARD_B).ordinal() : (b ? Skin.TROOPER_A : Skin.TROOPER_B).ordinal()));
		if (role == Role.SHIELD) {
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		} else {
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(KreeItems.KREE_RIFLE));
			setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		}
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		setDropChance(EquipmentSlot.OFFHAND, 0f);
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setRole(random.nextInt(3) == 0 ? Role.SHIELD : Role.RIFLE);
		return out;
	}

	// ---------------------------------------------------------------- the shield

	/** Whether {@code source} comes at him from the front (within 70 degrees of where his body faces). */
	public boolean fromFront(DamageSource source) {
		Vec3 at = source.getSourcePosition();
		if (at == null) {
			return false;
		}
		Vec3 to = at.subtract(position()).multiply(1, 0, 1);
		if (to.lengthSqr() < 1.0e-4) {
			return false;
		}
		Vec3 facing = Vec3.directionFromRotation(0, yBodyRot);
		return to.normalize().dot(facing) > Math.cos(Math.toRadians(70));
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (role() == Role.SHIELD && !source.is(DamageTypeTags.BYPASSES_SHIELD) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && fromFront(source)) {
			if (source.is(DamageTypeTags.IS_PROJECTILE)) {
				level().playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0f, 0.9f);
				if (source.getEntity() instanceof LivingEntity l && getTarget() == null) {
					setTarget(l);
				}
				return false;
			}
			amount *= FRONT_MELEE;
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.7f, 1.1f);
		}
		return super.hurt(source, amount);
	}

	// ---------------------------------------------------------------- the rifle

	/** Fires one bolt at {@code target} (the burst's shots; tests). */
	public void fireAt(LivingEntity target) {
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		Vec3 look = Vec3.directionFromRotation(0, yHeadRot);
		Vec3 from = getEyePosition().add(look.scale(0.6)).add(0, -0.25, 0);
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
		KreeShip.fireBolt(server, this, from, at, BOLT_SPEED, 2.5f, BOLT_DAMAGE);
		server.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 0.9f, 1.7f);
		shotsFired++;
	}

	/** The rifleman's fight: keep 6-12 blocks off, aim, fire a burst of two, rest. */
	static final class RifleGoal extends Goal {
		private final KreeSoldier mob;
		private int timer;
		private int shotsLeft;
		private int rest;

		RifleGoal(KreeSoldier mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity t = mob.getTarget();
			return mob.role() == Role.RIFLE && t != null && t.isAlive() && mob.distanceToSqr(t) < 20 * 20 && mob.distanceToSqr(t) > 2.5 * 2.5;
		}

		@Override
		public void start() {
			timer = 0;
			shotsLeft = 0;
		}

		@Override
		public void stop() {
			mob.setAction(ACTION_NONE);
			mob.getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity t = mob.getTarget();
			if (t == null) {
				return;
			}
			mob.getLookControl().setLookAt(t, 30f, 30f);
			double d = mob.distanceTo(t);
			boolean sees = mob.getSensing().hasLineOfSight(t);
			if (!sees || d > 12) {
				mob.getNavigation().moveTo(t, 1.0);
			} else if (d < 6) {
				Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1);
				if (away.lengthSqr() > 1.0e-4) {
					Vec3 to = mob.position().add(away.normalize().scale(4));
					mob.getNavigation().moveTo(to.x, mob.getY(), to.z, 1.1);
				}
			} else {
				mob.getNavigation().stop();
			}
			if (rest > 0) {
				rest--;
				mob.setAction(ACTION_NONE);
				return;
			}
			if (!sees) {
				timer = 0;
				mob.setAction(ACTION_NONE);
				return;
			}
			mob.setAction(ACTION_AIM);
			timer++;
			if (shotsLeft == 0 && timer >= AIM_TICKS) {
				shotsLeft = 2;
				timer = BURST_GAP;
			}
			if (shotsLeft > 0 && timer >= BURST_GAP) {
				mob.fireAt(t);
				shotsLeft--;
				timer = 0;
				if (shotsLeft == 0) {
					rest = BURST_REST;
				}
			}
		}
	}

	// ---------------------------------------------------------------- misc

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PILLAGER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.65f + random.nextFloat() * 0.1f;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("KreeRole", entityData.get(DATA_ROLE));
		tag.putByte("KreeSkin", entityData.get(DATA_SKIN));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(DATA_ROLE, tag.getByte("KreeRole"));
		entityData.set(DATA_SKIN, tag.getByte("KreeSkin"));
	}
}
