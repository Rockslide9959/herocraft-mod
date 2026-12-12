package com.projecthero.mod.saiyan.ape;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.SaiyanApeControl;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.squad.Squads;

import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "make the power ball shootable but if you do that make the power ball raise higher in the sky"): the Power Ball on
 * its way up in the ape cutscene ({@link SaiyanApeControl#playScene}) is a real entity that anyone can see and hit -- arrows, mod
 * projectiles, melee if they can reach it. It has {@link SaiyanConfig#POWER_BALL_HP} health; its thrower and their squadmates can't
 * hurt it. Shot down before the burst it shatters and the change is called off ({@link SaiyanApeControl#ballShot}). The cutscene moves
 * it every tick ({@link #follow}); left alone for a few ticks (the scene ended, the thrower left or died) it vanishes. Never saved.
 */
public class PowerBallEntity extends Entity {
	public static final EntityType<PowerBallEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("power_ball")),
			EntityType.Builder.<PowerBallEntity>of(PowerBallEntity::new, MobCategory.MISC)
					.sized(1.5f, 1.5f)
					.fireImmune()
					.noSave()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("power_ball"));

	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(PowerBallEntity.class, EntityDataSerializers.INT);

	private UUID owner;
	private float health = SaiyanConfig.POWER_BALL_HP;
	private long followedAt;

	public PowerBallEntity(EntityType<? extends PowerBallEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	/** Loads the class (registers the type). */
	public static void initialize() {
	}

	/** A new ball for {@code thrower}, at {@code at} (not yet added to the level). */
	public static PowerBallEntity create(ServerPlayer thrower, Vec3 at) {
		PowerBallEntity b = new PowerBallEntity(TYPE, thrower.level());
		b.owner = thrower.getUUID();
		b.entityData.set(OWNER_ID, thrower.getId());
		b.moveTo(at.x, at.y - 0.75, at.z, 0f, 0f);
		b.followedAt = thrower.level().getGameTime();
		return b;
	}

	/** The cutscene's tick: the ball's centre is now {@code at}. */
	public void follow(Vec3 at) {
		setPos(at.x, at.y - 0.75, at.z);
		followedAt = level().getGameTime();
	}

	public float health() {
		return health;
	}

	public UUID ownerId() {
		return owner;
	}

	/** The thrower on either side (null if not here). */
	public Player owner() {
		Entity e = level().getEntity(this.entityData.get(OWNER_ID));
		return e instanceof Player p ? p : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER_ID, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.END_ROD, getX(), getY() + 0.75, getZ(), 0, -0.03, 0);
			}
			return;
		}
		ServerPlayer o = owner == null ? null : (ServerPlayer) ((ServerLevel) level()).getPlayerByUUID(owner);
		if (o == null || !o.isAlive() || o.level() != level() || level().getGameTime() - followedAt > 3L) {
			discard();
		}
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean isAttackable() {
		return true;
	}

	/** Only hits from someone (a mob, a player, their arrows and moves) count; never its thrower or their squad. */
	public boolean protectedFrom(DamageSource source) {
		Entity by = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
		if (by == null) {
			return true; // fire, the void, falling: nothing up there should wear it down
		}
		if (owner != null && owner.equals(by.getUUID())) {
			return true;
		}
		Player thrower = owner();
		return thrower != null && by instanceof Player p && Squads.shields(p, thrower);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved() || amount <= 0f || protectedFrom(source)) {
			return false;
		}
		health -= amount;
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 2.0f, 1.4f);
		if (health <= 0f) {
			shatter();
		}
		return true;
	}

	/** Shot down: glass and a blast of light, no block damage, and the change is off. */
	private void shatter() {
		ServerLevel level = (ServerLevel) level();
		Vec3 c = position().add(0, 0.75, 0);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), c.x, c.y, c.z, 80, 1.2, 1.2, 1.2, 0.3);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.4, 0.4, 0.4, 0.35);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 4.0f, 0.7f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0f, 1.2f);
		ServerPlayer o = owner == null ? null : (ServerPlayer) level.getPlayerByUUID(owner);
		discard();
		if (o != null) {
			SaiyanApeControl.ballShot(o);
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256.0 * 256.0;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
