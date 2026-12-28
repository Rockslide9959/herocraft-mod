package com.projecthero.mod.incursion.other;

import java.util.Comparator;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: one of the Superior Spider-Man's small robots. It runs at somebody and webs their feet ({@link #WEBS}), blinds them ({@link #BLINDS}) or
 * blows up ({@link #BLOWS}). One hit ends it: it flies the way the hitter looks, and if that is into him it goes off on him. Those of a player
 * who wears his suit do the same to monsters. Never saved.
 */
public class SpiderBotEntity extends PathfinderMob {
	public static final int WEBS = 0, BLINDS = 1, BLOWS = 2, LIFE = 360;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SpiderBotEntity.class, EntityDataSerializers.INT);
	/** It hovers up to somebody in the air. */
	private static final EntityDataAccessor<Boolean> HOVERS = SynchedEntityData.defineId(SpiderBotEntity.class, EntityDataSerializers.BOOLEAN);
	private UUID owner;
	private boolean friendly;
	private int flying, fuel = 90;

	public SpiderBotEntity(EntityType<? extends SpiderBotEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0.42).add(Attributes.STEP_HEIGHT, 1.2).add(Attributes.FOLLOW_RANGE, 32);
	}

	/** {@code friendly}: a player's own. */
	static SpiderBotEntity send(ServerLevel level, LivingEntity by, Vec3 at, int n, boolean friendly) {
		SpiderBotEntity b = OtherItems.BOT.create(level);
		if (b == null) {
			return null;
		}
		b.entityData.set(KIND, friendly ? BLOWS : n % 6 == 5 ? BLINDS : n % 2 == 0 ? WEBS : BLOWS);
		b.owner = by.getUUID();
		b.friendly = friendly;
		double a = n * 1.047 + by.getYRot() * 0.0175;
		b.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
		b.setDeltaMovement(Math.cos(a) * 0.35, 0.35, Math.sin(a) * 0.35);
		level.addFreshEntity(b);
		return b;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(KIND, WEBS).define(HOVERS, false);
	}

	public boolean hovers() {
		return entityData.get(HOVERS);
	}

	/** One of {@code who}'s. */
	boolean of(Entity who) {
		return who.getUUID().equals(owner);
	}

	private boolean prey(LivingEntity e) {
		return owner() instanceof LivingEntity o && (o instanceof SuperiorEntity s ? s.harms(e) : friendly && SuperiorGear.foe(o, e)) && !(e instanceof SpiderBotEntity);
	}

	private Entity owner() {
		return owner != null && level() instanceof ServerLevel l ? l.getEntity(owner) : null;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount > LIFE || !(owner() instanceof LivingEntity o1) || o1 instanceof SuperiorEntity s1 && (s1.mood() == SuperiorEntity.BEATEN || s1.mood() == SuperiorEntity.DOWNED)) {
			DoomFx.forced(level, ParticleTypes.SMOKE, position(), 6, 0.2, 0.02);
			discard();
			return;
		}
		resetFallDistance();
		if (flying > 0) {
			SuperiorEntity s = level.getEntitiesOfClass(SuperiorEntity.class, getBoundingBox().inflate(0.7).expandTowards(getDeltaMovement()), e -> !friendly).stream().findFirst().orElse(null);
			if (s != null) {
				burst(level);
				s.ownMedicine(level);
				discard();
			} else if (--flying == 0 || onGround() && flying < 30 || horizontalCollision) {
				burst(level);
				discard();
			}
			return;
		}
		if (tickCount % 5 == 0 || getTarget() == null) {
			setTarget(level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(24, 20, 24), this::prey).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
		}
		LivingEntity t = getTarget();
		boolean up = t != null && tickCount > 14 && fuel > 0 && !t.onGround() && t.getY() - getY() > (hovers() ? -1 : 2.5);
		if (up != hovers()) {
			entityData.set(HOVERS, up);
			setNoGravity(up);
		}
		if (t == null) {
			return;
		}
		if (up) {
			fuel--;
			getNavigation().stop();
			Vec3 way = t.position().add(0, t.getBbHeight() * 0.4, 0).subtract(position());
			setDeltaMovement(getDeltaMovement().scale(0.7).add(way.normalize().scale(0.17)));
			if (fuel % 3 == 0) {
				DoomFx.forced(level, ParticleTypes.SMALL_FLAME, position(), 1, 0.05, 0.01);
			}
		} else if (tickCount % 4 == 0) {
			getNavigation().moveTo(t, 1.1);
		}
		if (tickCount > 14 && distanceToSqr(t) < 1.9 + t.getBbWidth()) {
			int kind = kind();
			if (kind == BLOWS) {
				burst(level);
				LivingEntity o = (LivingEntity) owner();
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.2), this::prey)) {
					if (o instanceof SuperiorEntity s) {
						s.strike(e, 11);
					} else {
						e.hurt(o instanceof Player p ? damageSources().playerAttack(p) : damageSources().generic(), 9);
					}
				}
			} else {
				t.addEffect(kind == WEBS ? new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3) : new MobEffectInstance(MobEffects.BLINDNESS, 30));
				DoomFx.sound(level, position(), kind == WEBS ? SoundEvents.COBWEB_PLACE : SoundEvents.FIREWORK_ROCKET_BLAST, 1, 1.4f);
				DoomFx.forced(level, kind == WEBS ? ParticleTypes.CLOUD : ParticleTypes.SQUID_INK, t.position().add(0, kind == WEBS ? 0.2 : t.getEyeHeight(), 0), 14, 0.3, 0.03);
			}
			discard();
		}
	}

	private void burst(ServerLevel level) {
		DoomFx.forced(level, ParticleTypes.EXPLOSION, position(), 1, 0, 0);
		DoomFx.forced(level, DoomFx.RED, position(), 10, 0.4, 0.1);
		DoomFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.7f);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!(level() instanceof ServerLevel level) || flying > 0) {
			return false;
		}
		if (source.getEntity() instanceof LivingEntity by && by != owner() && !(by instanceof SuperiorEntity)) {
			Vec3 v = source.getDirectEntity() == by ? by.getLookAngle() : source.getDirectEntity() == null ? by.getLookAngle() : source.getDirectEntity().getDeltaMovement().normalize();
			getNavigation().stop();
			entityData.set(HOVERS, false);
			setNoGravity(false);
			flying = 40;
			setDeltaMovement(v.scale(1.5).add(0, 0.22, 0));
			hurtMarked = true;
			DoomFx.sound(level, position(), SoundEvents.SHIELD_BLOCK, 0.8f, 1.8f);
			return true;
		}
		if (source.getEntity() == null) {
			burst(level);
			discard();
		}
		return false;
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SPIDER_STEP;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 20;
	}
}
