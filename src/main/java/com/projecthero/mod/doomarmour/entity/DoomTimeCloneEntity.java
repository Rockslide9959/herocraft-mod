package com.projecthero.mod.doomarmour.entity;

import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.doctordoom.DoomAlly;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoomProjectileEntity;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a <b>time clone</b> of a player in Doom's Armour (Sorcery's Z): the armour with nobody in it. It floats beside him, draws the
 * mobs that were after him, copies his bolts and fires a few of its own; one hit pops it, and the pop hurts whoever is close. Never saved.
 */
public class DoomTimeCloneEntity extends PathfinderMob implements DoomAlly {
	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(DoomTimeCloneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(DoomTimeCloneEntity.class, EntityDataSerializers.INT);

	private int index;
	private boolean popped;

	public DoomTimeCloneEntity(EntityType<? extends DoomTimeCloneEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	public static DoomTimeCloneEntity spawn(ServerLevel level, ServerPlayer owner, int index) {
		DoomTimeCloneEntity c = DoomArmourEntities.TIME_CLONE.create(level);
		if (c == null) {
			return null;
		}
		c.entityData.set(OWNER, Optional.of(owner.getUUID()));
		c.index = index;
		Vec3 at = c.post(owner);
		if (!level.noCollision(c, c.getDimensions(c.getPose()).makeBoundingBox(at))) {
			at = owner.position();
		}
		c.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		c.setYHeadRot(owner.getYRot());
		level.addFreshEntity(c);
		DoomFx.poof(level, at);
		return c;
	}

	/** Its place: to his right (the first) or left. */
	private Vec3 post(ServerPlayer p) {
		float yaw = p.getYRot() * Mth.DEG_TO_RAD;
		double s = (index % 2 == 0 ? 1 : -1) * 2.6;
		return p.position().add(-Mth.cos(yaw) * s, 0.2 + Mth.sin((tickCount + index * 20) * 0.08f) * 0.12, -Mth.sin(yaw) * s);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OWNER, Optional.empty());
		builder.define(CAST, -100);
	}

	@Override
	public UUID getOwnerUUID() {
		return entityData.get(OWNER).orElse(null);
	}

	/** Its own {@code tickCount} when it last threw a bolt (the clients pose the arm by it). */
	public int castAt() {
		return entityData.get(CAST);
	}

	/** He threw his bolts: so does it. */
	public void copyShot(LivingEntity target) {
		LivingEntity t = target != null ? target : getTarget();
		ServerPlayer p = wielder();
		if (p == null || !(level() instanceof ServerLevel level) || t == null || !t.isAlive() || !DoomCombat.mayHit(p, t)) {
			return;
		}
		entityData.set(CAST, tickCount);
		// thrown as his, so it may hit whatever he aimed at
		DoomProjectileEntity.shoot(level, p, DoomProjectileEntity.CLONE_BOLT, position().add(0, 1.3, 0), t, 0.9, DoomArmour.damage(p, DoomArmourConfig.CLONE_BOLT));
		DoomFx.sound(level, position(), SoundEvents.EVOKER_CAST_SPELL, 0.35f, 1.7f);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayer p = wielder();
		if (p == null || !p.isAlive() || tickCount > DoomArmourConfig.CLONE_LIFE) {
			DoomFx.poof(level, position());
			discard();
			return;
		}
		if (p.distanceToSqr(this) > 24 * 24) {
			teleportTo(p.getX(), p.getY(), p.getZ());
		}
		LivingEntity t = LegionBotEntity.pick(this, p, 24.0);
		setTarget(t);
		DoombotEntity.steer(this, post(p), 0.6, t != null ? t.getEyePosition() : p.getEyePosition().add(p.getLookAngle().scale(12)));
		if (t != null && (tickCount + index * 20) % DoomArmourConfig.CLONE_SHOT_EVERY == 20 && hasLineOfSight(t)) {
			copyShot(t);
		}
		if (tickCount % 10 == 0) { // the mobs after him take it for him
			for (Mob m : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DoomArmourConfig.CLONE_TAUNT), m -> m.getTarget() == p && !RangerCombat.isBoss(m))) {
				if (m.getRandom().nextInt(3) != 0) {
					m.setTarget(this);
				}
			}
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (popped || !(level() instanceof ServerLevel level) || source.getEntity() != null && source.getEntity().getUUID().equals(getOwnerUUID())) {
			return false;
		}
		popped = true;
		ServerPlayer p = wielder();
		DoomFx.poof(level, position());
		DoomFx.sound(level, position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.9f, 1.6f);
		if (p != null) {
			for (LivingEntity v : DoomCombat.around(level, this, position().add(0, 1, 0), DoomArmourConfig.CLONE_POP_RADIUS)) {
				DoomCombat.hit(this, v, DoomArmour.damage(p, DoomArmourConfig.CLONE_POP), true);
			}
		}
		discard();
		return true;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}
}
