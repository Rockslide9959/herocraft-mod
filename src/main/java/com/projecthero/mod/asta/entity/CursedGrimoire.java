package com.projecthero.mod.asta.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 a Cursed Grimoire: a spellbook that lost its mage and floats on its own, pages flapping. It hovers a few blocks off the floor,
 * drifts round its target and fires page volleys (three paper spells at once). Drawn with the enchanting table's book model in burnt
 * leather (a book, so no player model).
 */
public class CursedGrimoire extends Monster {
	private int volleyCd = 30;

	public CursedGrimoire(EntityType<? extends CursedGrimoire> type, Level level) {
		super(type, level);
		setNoGravity(true);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FLYING_SPEED, 0.4)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (random.nextInt(4) == 0) {
				level().addParticle(ParticleTypes.ENCHANT, getX(), getY() + 0.3, getZ(), random.nextGaussian() * 0.3, 0.1, random.nextGaussian() * 0.3);
			}
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		LivingEntity t = getTarget();
		Vec3 want;
		if (t != null && t.isAlive()) {
			double a = tickCount * 0.04 + getId();
			want = t.position().add(Math.cos(a) * 5.0, 2.5 + Math.sin(tickCount * 0.1) * 0.5, Math.sin(a) * 5.0);
			getLookControl().setLookAt(t, 40f, 40f);
			double dx = t.getX() - getX(), dz = t.getZ() - getZ();
			setYRot((float) (Math.atan2(dz, dx) * 57.29577951308232) - 90f);
			yBodyRot = getYRot();
		} else {
			want = position().add(0, Math.sin(tickCount * 0.05) * 0.02, 0);
		}
		Vec3 d = want.subtract(position());
		Vec3 v = getDeltaMovement().scale(0.8).add(d.normalize().scale(Math.min(0.06, d.length() * 0.02)));
		setDeltaMovement(v);
		volleyCd--;
		if (t != null && t.isAlive() && volleyCd <= 0 && distanceToSqr(t) < 22 * 22 && hasLineOfSight(t)) {
			volleyCd = 60 + random.nextInt(30);
			Vec3 from = position().add(0, 0.3, 0);
			Vec3 dir = t.getEyePosition().subtract(from).normalize();
			for (int i = -1; i <= 1; i++) {
				AstaSpellProjectile.cast(server, this, AstaSpellProjectile.PAGE, 4f, from, dir.yRot(i * 0.12f), 0.9);
			}
			playSound(SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.7f);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}
}
