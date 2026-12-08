package com.projecthero.mod.space.mars.fighters;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: Kharak's Spear in flight: out for 14 ticks or until it meets a wall, then back to the thrower. Only a picture of the item, so it can't be lost. */
public class ThrownArenaSpear extends Projectile {
	private static final int OUT = 14;
	private static final double SPEED = 1.9;
	private float damage;
	private boolean back;
	private final Set<Integer> hit = new HashSet<>();

	public ThrownArenaSpear(EntityType<? extends ThrownArenaSpear> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	ThrownArenaSpear(ServerPlayer p, ItemStack stack) {
		this(MarsFighters.ARENA_SPEAR, p.level());
		setOwner(p);
		damage = GladiatorGear.power(p, 1.4);
		setPos(p.getEyePosition().add(p.getLookAngle().scale(0.8)));
		setDeltaMovement(p.getLookAngle().scale(SPEED));
		aim();
		yRotO = getYRot();
		xRotO = getXRot();
	}

	private void aim() {
		Vec3 v = back ? getDeltaMovement().reverse() : getDeltaMovement();
		setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
		setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (!(level() instanceof ServerLevel level)) {
			setPos(position().add(v));
			return;
		}
		if (!(getOwner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level || tickCount > ArenaWeapon.Spear.AWAY) {
			discard();
			return;
		}
		if (!back) {
			HitResult wall = level.clip(new ClipContext(position(), position().add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (wall.getType() != HitResult.Type.MISS) {
				v = wall.getLocation().subtract(position()).scale(0.95);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1, 0.8f);
			}
			if (wall.getType() != HitResult.Type.MISS || tickCount > OUT) {
				back = true;
				hit.clear();
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.5f, 0.8f);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(v).inflate(0.3), e -> e != p && !hit.contains(e.getId()) && HeroTargets.canHarm(p, e))) {
			hit.add(e.getId());
			if (e.hurt(damageSources().thrown(this, p), back ? damage / 2 : damage)) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1, 0.8f);
			}
		}
		level.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.02);
		setPos(position().add(v));
		if (back) {
			Vec3 to = p.position().add(0, p.getBbHeight() * 0.6, 0).subtract(position());
			if (to.length() < 2.2) {
				p.getCooldowns().removeCooldown(GladiatorGear.SPEAR);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.7f);
				discard();
				return;
			}
			setDeltaMovement(to.normalize().scale(Math.min(to.length(), 2.2)));
		}
		aim();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}
}
