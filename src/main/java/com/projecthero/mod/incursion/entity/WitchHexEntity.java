package com.projecthero.mod.incursion.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.mixin.LivingEntityAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the witches' magic where it stands by itself. {@link #CRYSTAL} holds somebody still until friends break it or they jump themselves
 * free (also Doom's Cellar). {@link #CHAIN} ties two players together, or one to the stone it stands on. {@link #WALL}: one of the walls of
 * Emerald's Vault. {@link #GRAVE}: Amethyst's hands. Never saved. Drawn by {@code WitchHexRenderer}.
 */
public class WitchHexEntity extends Entity {
	public static final int CRYSTAL = 0, CHAIN = 1, WALL = 2, GRAVE = 3;
	/** The hands close after this long. */
	public static final int CLOSES = 26, GRAVE_LIFE = 66, JUMPS = 12;
	public static final double GRAVE_RADIUS = 2.4, LEASH = 6;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.INT);
	/** The two it is about, as entity ids; -1 = nobody. */
	private static final EntityDataAccessor<Integer> A = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> B = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.INT);
	/** 0..12: how broken it is. */
	private static final EntityDataAccessor<Integer> CRACKS = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(WitchHexEntity.class, EntityDataSerializers.BOOLEAN);
	private UUID owner, first, second;
	private float damage;
	private boolean jumped, freed;

	public WitchHexEntity(EntityType<? extends WitchHexEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	private static WitchHexEntity make(ServerLevel level, int kind, Vec3 at, float yaw, int life, Entity owner) {
		WitchHexEntity e = IncursionItems.WITCH_HEX.create(level);
		if (e == null) {
			return null;
		}
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.owner = owner == null ? null : owner.getUUID();
		e.moveTo(at.x, at.y, at.z, yaw, 0);
		e.refreshDimensions();
		return e;
	}

	/** Crystal round {@code e}; if nobody breaks it in {@code life} ticks it bursts for {@code damage}. */
	public static WitchHexEntity freeze(ServerLevel level, LivingEntity e, int life, float damage, Entity owner) {
		if (e.getVehicle() instanceof WitchHexEntity) {
			return null;
		}
		if (!(e instanceof ServerPlayer p)) {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false));
			HeliodorEntity.strike(e, level.damageSources().indirectMagic(owner == null ? e : owner, owner), damage);
			return null;
		}
		WitchHexEntity c = make(level, CRYSTAL, e.position(), e.getYRot(), life, owner);
		if (c == null) {
			return null;
		}
		c.damage = damage;
		c.first = e.getUUID();
		c.entityData.set(A, e.getId());
		level.addFreshEntity(c);
		p.stopRiding();
		p.startRiding(c, true);
		c.jumped = true;
		DoomFx.sound(level, e.position(), SoundEvents.AMETHYST_BLOCK_PLACE, 2, 0.6f);
		p.displayClientMessage(Component.translatable("message.projecthero.emerald.hint.frozen").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
		for (ServerPlayer o : level.players()) {
			if (o != p && o.distanceToSqr(e) < 40 * 40) {
				o.displayClientMessage(Component.translatable("message.projecthero.emerald.hint.friend", p.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
			}
		}
		return c;
	}

	/** {@code b} null = to the stone where {@code a} stands. */
	public static void chain(ServerLevel level, LivingEntity a, LivingEntity b, int life, Entity owner) {
		WitchHexEntity c = make(level, CHAIN, IncursionDoomEntity.floor(level, a.position()), 0, life, owner);
		if (c != null) {
			c.first = a.getUUID();
			c.second = b == null ? null : b.getUUID();
			c.entityData.set(A, a.getId());
			c.entityData.set(B, b == null ? -1 : b.getId());
			c.refreshDimensions();
			level.addFreshEntity(c);
		}
	}

	static WitchHexEntity wall(ServerLevel level, Vec3 at, float yaw, boolean lit, int life, Entity owner) {
		WitchHexEntity c = make(level, WALL, at, yaw, life, owner);
		if (c != null) {
			c.entityData.set(LIT, lit);
			level.addFreshEntity(c);
		}
		return c;
	}

	static void grave(ServerLevel level, Vec3 at, Entity owner) {
		WitchHexEntity c = make(level, GRAVE, at, 0, GRAVE_LIFE, owner);
		if (c != null) {
			level.addFreshEntity(c);
		}
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public int life() {
		return entityData.get(LIFE);
	}

	public int a() {
		return entityData.get(A);
	}

	public int b() {
		return entityData.get(B);
	}

	public int cracks() {
		return entityData.get(CRACKS);
	}

	public boolean lit() {
		return entityData.get(LIT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, CRYSTAL).define(LIFE, 100).define(A, -1).define(B, -1).define(CRACKS, 0).define(LIT, false);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key) || B.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return switch (kind()) {
			case CRYSTAL -> EntityDimensions.fixed(1.5f, 2.3f);
			case WALL -> EntityDimensions.fixed(1.9f, 3.2f);
			case CHAIN -> b() < 0 ? EntityDimensions.fixed(0.9f, 0.8f) : EntityDimensions.fixed(0.1f, 0.1f);
			default -> EntityDimensions.fixed(0.2f, 0.2f);
		};
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount > life()) {
			if (kind() == CRYSTAL && who(level, first) instanceof LivingEntity e) {
				Entity by = who(level, owner);
				shatter(level);
				HeliodorEntity.strike(e, damageSources().indirectMagic(this, by), damage);
				return;
			}
			discard();
			return;
		}
		switch (kind()) {
			case CRYSTAL -> crystal(level);
			case CHAIN -> chain(level);
			case GRAVE -> grave(level);
			default -> {
			}
		}
	}

	private static LivingEntity who(ServerLevel level, UUID id) {
		return id != null && level.getEntity(id) instanceof LivingEntity e && e.isAlive() ? e : null;
	}

	private void crystal(ServerLevel level) {
		LivingEntity e = who(level, first);
		if (e == null || e.isSpectator()) {
			discard();
			return;
		}
		if (e.getVehicle() != this && !freed) {
			if (e.distanceToSqr(this) > 100) {
				discard(); // something else took them away
				return;
			}
			e.stopRiding();
			e.startRiding(this, true);
		}
		e.resetFallDistance();
		boolean jumps = ((LivingEntityAccessor) e).projecthero$isJumping();
		if (jumps && !jumped) {
			crack(level, 1);
		}
		jumped = jumps;
	}

	private void crack(ServerLevel level, int by) {
		entityData.set(CRACKS, Math.min(JUMPS, cracks() + by));
		DoomFx.sound(level, position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1.3f, 0.7f + cracks() * 0.05f);
		if (cracks() >= JUMPS) {
			shatter(level);
		}
	}

	void shatter(ServerLevel level) {
		freed = true;
		Entity held = getFirstPassenger();
		ejectPassengers();
		if (held != null) {
			held.teleportTo(getX(), getY() + 0.1, getZ());
		}
		DoomFx.forced(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GREEN_STAINED_GLASS.defaultBlockState()), position().add(0, 1.2, 0), 50, 0.6, 0.15);
		DoomFx.sound(level, position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.7f);
		discard();
	}

	private void chain(ServerLevel level) {
		LivingEntity a = who(level, first), b = who(level, second);
		if (a == null || second != null && b == null) {
			discard();
			return;
		}
		Vec3 to = b == null ? position() : b.position();
		double d = a.position().distanceTo(to);
		if (d <= LEASH) {
			return;
		}
		if (d > 40) {
			discard();
			return;
		}
		if (tickCount % 10 == 0) {
			Entity by = who(level, owner);
			HeliodorEntity.strike(a, damageSources().indirectMagic(this, by), 3);
			if (b != null) {
				HeliodorEntity.strike(b, damageSources().indirectMagic(this, by), 3);
			}
			DoomFx.sound(level, a.position(), SoundEvents.CHAIN_HIT, 1.2f, 0.6f);
		}
		Vec3 pull = to.subtract(a.position()).scale(Math.min(0.5, (d - LEASH) * 0.12) / d);
		a.push(pull.x, pull.y * 0.5, pull.z);
		a.hurtMarked = true;
		if (b != null) {
			b.push(-pull.x, -pull.y * 0.5, -pull.z);
			b.hurtMarked = true;
		}
	}

	private void grave(ServerLevel level) {
		if (tickCount != CLOSES) {
			return;
		}
		DoomFx.sound(level, position(), SoundEvents.SKELETON_HURT, 1.4f, 0.5f);
		Entity by = who(level, owner);
		for (LivingEntity e : BossTargets.victims(level, by, new AABB(position(), position()).inflate(GRAVE_RADIUS, 1, GRAVE_RADIUS))) {
			if (e.onGround() && e.position().subtract(position()).horizontalDistance() < GRAVE_RADIUS) {
				HeliodorEntity.strike(e, damageSources().indirectMagic(this, by), 8);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6, false, false));
				e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
				e.hurtMarked = true;
			}
		}
	}

	// ================================================================ being hit

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (isRemoved() || !(level() instanceof ServerLevel level) || !(source.getEntity() instanceof Player by) || by.isSpectator()) {
			return false;
		}
		switch (kind()) {
			case CRYSTAL -> crack(level, by.getUUID().equals(first) ? 1 : 4);
			case CHAIN -> {
				if (second != null) {
					return false;
				}
				crack(level, 4);
			}
			case WALL -> {
				if (cracks() < 6) {
					crack(level, 6);
					return true;
				}
				boolean lit = lit();
				Entity o = who(level, owner);
				shatter(level);
				if (!lit) { // only her crystal: it bites back
					HeliodorEntity.strike(by, damageSources().indirectMagic(this, o), 4);
				}
				if (o instanceof EmeraldEntity e) {
					e.wallBroken(level, lit);
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && (kind() == CRYSTAL || kind() == WALL || kind() == CHAIN && b() < 0);
	}

	@Override
	public boolean canBeCollidedWith() {
		return kind() == WALL && !isRemoved();
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions d, float scale) {
		return new Vec3(0, 0.12, 0);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return position().add(0, 0.1, 0);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 96 * 96;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(kind() == CHAIN ? 16 : 3);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
