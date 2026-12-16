package com.projecthero.mod.prison.mob;

import java.util.Locale;

import org.joml.Vector3f;

import com.projecthero.mod.prison.PrisonAllies;
import com.projecthero.mod.prison.PrisonItems;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 Supervillain Prison: the rank and file, on the player model with a detailed skin per {@link Kind} (CLAUDE.md:
 * regular mobs are player models). Two entity types share the class:
 * <ul>
 * <li><b>Escaped Convicts</b> ({@code escaped_convict}): Convict (a shiv; three faces), Brawler (big fists), Lifer (a
 * fire axe, tough), and Mesmera's Mirror Images (one hit and they burst, 30 s).</li>
 * <li><b>Rogue Guards</b> ({@code rogue_guard}): the guards who opened the doors. Guard (baton), Riot Guard (shield),
 * Marksman (crossbow, the watchtowers), Guard Captain (drops the <b>Security Keycard</b>) and the Warden (drops the
 * <b>Warden's Keycard</b>; Mesmera has him on a string).</li>
 * </ul>
 * A {@linkplain #isPuppet() puppet} is a mob under Mesmera's control: violet glow, faster, harder hits. The kind and
 * puppet flag are synced and saved; no static state.
 */
public class PrisonMob extends Monster implements RangedAttackMob {
	public enum Kind {
		CONVICT, BRAWLER, LIFER, ILLUSION, GUARD, RIOT, MARKSMAN, CAPTAIN, WARDEN;

		public boolean guard() {
			return ordinal() >= GUARD.ordinal();
		}

		public boolean ranged() {
			return this == MARKSMAN;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(PrisonMob.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_PUPPET = SynchedEntityData.defineId(PrisonMob.class, EntityDataSerializers.BOOLEAN);
	public static final int ILLUSION_LIFE = 600;

	private int life;

	public PrisonMob(EntityType<? extends PrisonMob> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.ARMOR, 2.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, (byte) 0);
		builder.define(DATA_PUPPET, false);
	}

	/** Each kind shows its own name (the Guard Captain and the Warden carry the keycards). */
	@Override
	protected net.minecraft.network.chat.Component getTypeName() {
		return net.minecraft.network.chat.Component.translatable("entity.projecthero.prison." + kind().id());
	}

	public Kind kind() {
		int k = entityData.get(DATA_KIND);
		return Kind.values()[Math.floorMod(k, Kind.values().length)];
	}

	/** The convict skin variant (0..2) from the UUID, so a yard of convicts doesn't share one face. */
	public int variant() {
		return Math.floorMod(getUUID().hashCode(), 3);
	}

	/** Sets the kind and its stats, gear and health (full). */
	public void setKind(Kind k) {
		entityData.set(DATA_KIND, (byte) k.ordinal());
		double hp;
		double dmg;
		double speed;
		double armour;
		float scale = 1f;
		ItemStack main = ItemStack.EMPTY;
		ItemStack off = ItemStack.EMPTY;
		switch (k) {
			case BRAWLER -> {
				hp = 40;
				dmg = 7;
				speed = 0.25;
				armour = 4;
				scale = 1.15f;
			}
			case LIFER -> {
				hp = 34;
				dmg = 8;
				speed = 0.26;
				armour = 3;
				main = new ItemStack(Items.IRON_AXE);
			}
			case ILLUSION -> {
				hp = 2;
				dmg = 2;
				speed = 0.32;
				armour = 0;
				scale = 1.1f;
			}
			case GUARD -> {
				hp = 26;
				dmg = 5;
				speed = 0.27;
				armour = 6;
				main = new ItemStack(Items.IRON_SWORD);
			}
			case RIOT -> {
				hp = 30;
				dmg = 5;
				speed = 0.24;
				armour = 10;
				main = new ItemStack(Items.IRON_SWORD);
				off = new ItemStack(Items.SHIELD);
			}
			case MARKSMAN -> {
				hp = 22;
				dmg = 3;
				speed = 0.26;
				armour = 4;
				main = new ItemStack(Items.CROSSBOW);
			}
			case CAPTAIN -> {
				hp = 50;
				dmg = 7;
				speed = 0.28;
				armour = 8;
				main = new ItemStack(Items.IRON_SWORD);
				off = new ItemStack(Items.SHIELD);
			}
			case WARDEN -> {
				hp = 60;
				dmg = 8;
				speed = 0.28;
				armour = 8;
				main = new ItemStack(Items.IRON_SWORD);
			}
			default -> { // CONVICT
				hp = 22;
				dmg = 4;
				speed = 0.29;
				armour = 1;
				main = new ItemStack(Items.STONE_SWORD);
			}
		}
		base(Attributes.MAX_HEALTH, hp);
		base(Attributes.ATTACK_DAMAGE, dmg);
		base(Attributes.MOVEMENT_SPEED, speed);
		base(Attributes.ARMOR, armour);
		base(Attributes.SCALE, scale);
		setItemSlot(EquipmentSlot.MAINHAND, main);
		setItemSlot(EquipmentSlot.OFFHAND, off);
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		setDropChance(EquipmentSlot.OFFHAND, 0f);
		setHealth(getMaxHealth());
		xpReward = switch (k) {
			case CAPTAIN, WARDEN -> 30;
			case BRAWLER, LIFER -> 14;
			case ILLUSION -> 0;
			default -> 8;
		};
		if (k == Kind.ILLUSION) {
			life = ILLUSION_LIFE;
		}
	}

	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
			net.minecraft.world.entity.SpawnGroupData data) {
		net.minecraft.world.entity.SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		// spawn eggs / summons: a plain Convict or Guard (the prison builder sets its own kind right after)
		setKind(getType() == com.projecthero.mod.prison.PrisonEntities.GUARD ? Kind.GUARD : Kind.CONVICT);
		return out;
	}

	private void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
		AttributeInstance i = getAttribute(a);
		if (i != null) {
			i.setBaseValue(v);
		}
	}

	public boolean isPuppet() {
		return entityData.get(DATA_PUPPET);
	}

	/** Mesmera takes (or lets go of) this mob's mind. */
	public void setPuppet(boolean puppet) {
		entityData.set(DATA_PUPPET, puppet);
		if (puppet) {
			addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60, 0, false, false));
			addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 60, 0, false, false));
			addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 60, 0, false, false));
		} else {
			removeEffect(MobEffects.GLOWING);
			removeEffect(MobEffects.MOVEMENT_SPEED);
			removeEffect(MobEffects.DAMAGE_BOOST);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 18f) {
			@Override
			public boolean canUse() {
				return kind().ranged() && super.canUse();
			}
		});
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false) {
			@Override
			public boolean canUse() {
				return !kind().ranged() && super.canUse();
			}
		});
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(PrisonMob.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		Arrow bolt = new Arrow(level(), this, new ItemStack(Items.ARROW), getMainHandItem());
		double dx = target.getX() - getX();
		double dy = target.getY(0.33) - bolt.getY();
		double dz = target.getZ() - getZ();
		double flat = Math.sqrt(dx * dx + dz * dz);
		bolt.shoot(dx, dy + flat * 0.15, dz, 2.2f, 6f);
		bolt.setBaseDamage(3.0);
		bolt.pickup = AbstractArrow.Pickup.DISALLOWED;
		playSound(SoundEvents.CROSSBOW_SHOOT, 1f, 1f / (getRandom().nextFloat() * 0.4f + 0.8f));
		level().addFreshEntity(bolt);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return PrisonAllies.isPrisoner(other) || super.isAlliedTo(other);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() != null && source.getEntity() != this && PrisonAllies.isPrisoner(source.getEntity())) {
			return false;
		}
		return super.hurt(source, amount);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel server) {
			if (kind() == Kind.ILLUSION && --life <= 0) {
				poof(server);
				discard();
				return;
			}
			if ((isPuppet() || kind() == Kind.ILLUSION) && tickCount % 5 == 0) {
				server.sendParticles(new DustParticleOptions(new Vector3f(0.75f, 0.35f, 1f), 1.0f), getX(), getY() + getBbHeight() * 0.9, getZ(),
						2, 0.25, 0.2, 0.25, 0.0);
			}
		}
	}

	@Override
	public void die(DamageSource source) {
		if (kind() == Kind.ILLUSION && level() instanceof ServerLevel server) {
			poof(server);
		}
		super.die(source);
	}

	private void poof(ServerLevel server) {
		server.sendParticles(new DustParticleOptions(new Vector3f(0.8f, 0.4f, 1f), 1.6f), getX(), getY() + 1, getZ(), 30, 0.3, 0.6, 0.3, 0.05);
		server.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, getSoundSource(), 1f, 1.2f);
	}

	@Override
	protected boolean shouldDropLoot() {
		return kind() != Kind.ILLUSION && super.shouldDropLoot();
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		if (kind() == Kind.CAPTAIN) {
			spawnAtLocation(new ItemStack(PrisonItems.SECURITY_KEYCARD));
		} else if (kind() == Kind.WARDEN) {
			spawnAtLocation(new ItemStack(PrisonItems.WARDEN_KEYCARD));
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return kind() == Kind.ILLUSION || (!isPersistenceRequired() && super.removeWhenFarAway(distance));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return kind() == Kind.ILLUSION ? null : (kind().guard() ? SoundEvents.PILLAGER_AMBIENT : SoundEvents.VINDICATOR_AMBIENT);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return kind().guard() ? SoundEvents.PILLAGER_HURT : SoundEvents.VINDICATOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return kind() == Kind.ILLUSION ? SoundEvents.ILLUSIONER_MIRROR_MOVE : (kind().guard() ? SoundEvents.PILLAGER_DEATH : SoundEvents.VINDICATOR_DEATH);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putString("Kind", kind().name());
		tag.putBoolean("Puppet", isPuppet());
		tag.putInt("Life", life);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		try {
			entityData.set(DATA_KIND, (byte) Kind.valueOf(tag.getString("Kind")).ordinal());
		} catch (IllegalArgumentException ignored) {
			// keep the default
		}
		entityData.set(DATA_PUPPET, tag.getBoolean("Puppet"));
		life = tag.getInt("Life");
	}
}
