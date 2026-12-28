package com.projecthero.mod.incursion.other;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what the Superior Spider-Man shoots and leaves lying about: a web shot, a web bomb, a net, a trip mine (one blow tears it), and a
 * web that ties whoever it hits to the wall behind them or to somebody else ({@link #TIE}, then {@link #ROPE}; sneaking tears it). Never saved. */
public class SuperiorWebEntity extends Entity {
	public static final int SHOT = 0, BOMB = 1, NET = 2, MINE = 3, TIE = 4, ROPE = 5;
	public static final int ROPE_LIFE = 50;
	public static final double ROPE_FAR = 10;
	public static final int MINE_LIFE = 400, MINE_READY = 20;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SuperiorWebEntity.class, EntityDataSerializers.INT);
	/** {@link #ROPE}: who is tied. */
	private static final EntityDataAccessor<Integer> TIED = SynchedEntityData.defineId(SuperiorWebEntity.class, EntityDataSerializers.INT);
	private UUID owner;
	private float damage;
	/** Whom they are tied to, since when, whether they have been there, and how long they have pulled at it. */
	private LivingEntity other;
	private int since, tears;
	private boolean reached;

	public SuperiorWebEntity(EntityType<? extends SuperiorWebEntity> type, Level level) {
		super(type, level);
	}

	static SuperiorWebEntity shoot(ServerLevel level, SuperiorEntity by, int kind, Vec3 from, Vec3 velocity, float damage) {
		SuperiorWebEntity w = OtherItems.WEB.create(level);
		if (w == null) {
			return null;
		}
		w.entityData.set(KIND, kind);
		w.owner = by.getUUID();
		w.damage = damage;
		w.moveTo(from.x, from.y, from.z, 0, 0);
		w.setDeltaMovement(velocity);
		level.addFreshEntity(w);
		return w;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SHOT).define(TIED, -1);
	}

	public int tied() {
		return entityData.get(TIED);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (kind() == MINE) {
			if (level() instanceof ServerLevel level) {
				mine(level);
			}
			return;
		}
		if (!(level() instanceof ServerLevel level)) {
			if (kind() != ROPE) {
				setPos(position().add(v));
			}
			return;
		}
		if (kind() == ROPE) {
			rope(level);
			return;
		}
		SuperiorEntity by = owner == null ? null : level.getEntity(owner) instanceof SuperiorEntity s ? s : null;
		if (by == null || tickCount > 60) {
			discard();
			return;
		}
		Vec3 to = position().add(v);
		BlockHitResult wall = level.clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (wall.getType() != HitResult.Type.MISS) {
			to = wall.getLocation();
		}
		LivingEntity hit = null;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), to).inflate(0.6), by::harms)) {
			if (e.getBoundingBox().inflate(0.35).clip(position(), to).isPresent() || e.getBoundingBox().inflate(0.35).contains(position())) {
				hit = hit == null || e.distanceToSqr(this) < hit.distanceToSqr(this) ? e : hit;
			}
		}
		setPos(to);
		if (hit != null) {
			lands(level, by, hit);
		} else if (wall.getType() != HitResult.Type.MISS) {
			lands(level, by, null);
		} else if (kind() == BOMB) {
			setDeltaMovement(v.add(0, -0.045, 0));
		}
	}

	private void lands(ServerLevel level, SuperiorEntity by, LivingEntity hit) {
		if (kind() == BOMB) {
			DoomFx.sound(level, position(), SoundEvents.COBWEB_PLACE, 2, 0.5f);
			DoomFx.forced(level, ParticleTypes.CLOUD, position(), 40, 1.6, 0.08);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.4), by::harms)) {
				by.strike(e, damage);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
			}
		} else if (hit != null) {
			if (kind() == TIE && ties(level, by, hit)) {
				return;
			}
			if (kind() == NET && hit instanceof ServerPlayer p && !p.isBlocking() && WebTrap.wrap(p, () -> by.reels(p))) {
				discard();
				return;
			}
			by.strike(hit, damage);
			hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, kind() == NET ? 80 : 30, kind() == NET ? 4 : 1));
			DoomFx.sound(level, position(), SoundEvents.COBWEB_BREAK, 1, 1.3f);
		}
		discard();
	}

	/** From them on the way it flew: to somebody else there, or to the wall. False: nothing to tie them to. */
	private boolean ties(ServerLevel level, SuperiorEntity by, LivingEntity hit) {
		if (hit.isBlocking() || !by.strike(hit, damage) || !hit.isAlive()) {
			return false;
		}
		Vec3 c = hit.getBoundingBox().getCenter(), way = getDeltaMovement().normalize();
		other = level.getEntitiesOfClass(LivingEntity.class, hit.getBoundingBox().inflate(ROPE_FAR), e -> e != hit && by.harms(e) && e.distanceToSqr(hit) < ROPE_FAR * ROPE_FAR).stream()
				.min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(hit))).orElse(null);
		if (other == null) {
			BlockHitResult wall = level.clip(new ClipContext(c, c.add(way.scale(ROPE_FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, hit));
			if (wall.getType() == HitResult.Type.MISS) {
				return false;
			}
			setPos(wall.getLocation());
		} else {
			setPos(other.getBoundingBox().getCenter());
		}
		setDeltaMovement(Vec3.ZERO);
		entityData.set(TIED, hit.getId());
		entityData.set(KIND, ROPE);
		since = tickCount;
		DoomFx.sound(level, position(), SoundEvents.COBWEB_PLACE, 1.6f, 0.9f);
		if (hit instanceof ServerPlayer p) {
			p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.superior.hint.tied").withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD), true);
		}
		return true;
	}

	/** It pulls them there and holds them a moment. */
	private void rope(ServerLevel level) {
		SuperiorEntity by = owner != null && level.getEntity(owner) instanceof SuperiorEntity s ? s : null;
		if (by == null || !(level.getEntity(tied()) instanceof LivingEntity e) || !by.harms(e) || tickCount - since > ROPE_LIFE || other != null && !by.harms(other)) {
			discard();
			return;
		}
		tears = e.isShiftKeyDown() ? tears + 1 : 0;
		if (tears > 6) {
			DoomFx.sound(level, e.position(), SoundEvents.COBWEB_BREAK, 1.4f, 1);
			discard();
			return;
		}
		if (other != null) {
			setPos(other.getBoundingBox().getCenter());
		}
		Vec3 way = position().subtract(e.getBoundingBox().getCenter());
		boolean here = way.length() < (other != null ? 1.5 : 1.3) || e.horizontalCollision && way.length() < 2.4;
		if (!reached && !here) {
			pull(e, way);
			if (other != null) {
				pull(other, way.reverse());
			}
			return;
		}
		if (!reached) {
			reached = true;
			since = Math.max(since, tickCount - ROPE_LIFE + (other != null ? 2 : 24));
			by.strike(e, 8);
			if (other != null) {
				by.strike(other, 8);
			}
			DoomFx.sound(level, e.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
		}
		if (other == null) {
			e.setDeltaMovement(way.scale(0.2));
			e.hurtMarked = true;
			e.resetFallDistance();
		}
	}

	private static void pull(LivingEntity e, Vec3 way) {
		if (e instanceof net.minecraft.world.entity.player.Player || e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) < 1) {
			e.setDeltaMovement(e.getDeltaMovement().scale(0.4).add(way.normalize().scale(0.55)));
			e.hurtMarked = true;
		}
	}

	private void mine(ServerLevel level) {
		SuperiorEntity by = owner == null ? null : level.getEntity(owner) instanceof SuperiorEntity s ? s : null;
		if (by == null || tickCount > MINE_LIFE) {
			discard();
			return;
		}
		if (tickCount < MINE_READY || tickCount % 2 != 0) {
			return;
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.1, 0.5, 1.1), by::harms)) {
			by.strike(e, damage);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
			DoomFx.sound(level, position(), SoundEvents.TRIPWIRE_CLICK_ON, 2, 0.8f);
			DoomFx.sound(level, position(), SoundEvents.COBWEB_PLACE, 1.5f, 0.8f);
			discard();
			return;
		}
	}

	@Override
	public boolean isPickable() {
		return kind() == MINE;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (kind() == MINE && !level().isClientSide && source.getEntity() != null && !(source.getEntity() instanceof SuperiorEntity)) {
			DoomFx.sound((ServerLevel) level(), position(), SoundEvents.COBWEB_BREAK, 1.4f, 1);
			discard();
			return true;
		}
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
