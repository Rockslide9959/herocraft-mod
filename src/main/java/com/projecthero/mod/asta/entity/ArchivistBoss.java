package com.projecthero.mod.asta.entity;

import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.combat.AntiMagic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Archivist: the tower's keeper, a mini-boss halfway up (floor 3). A tall player-shaped mage in a grey scholar's robe with a
 * floating tome. 260 HP, shared threat table.
 * <ul>
 *   <li><b>Tome Barrage</b>: a fan of five page spells.</li>
 *   <li><b>Curse Bolt</b>: one slow curse (Weakness) that hits hard.</li>
 *   <li><b>Rebind</b>: calls up to three Cursed Grimoires.</li>
 *   <li><b>Page Step</b>: teleports behind a target that ran off.</li>
 *   <li><b>Page Shield</b>: a 5 s ward of whirling pages that turns every blow aside -- except anti-magic ({@link AntiMagic#pierces}),
 *   which cuts straight through and tears the ward down.</li>
 * </ul>
 */
public class ArchivistBoss extends TowerBoss {
	private static final EntityDataAccessor<Boolean> DATA_SHIELD = SynchedEntityData.defineId(ArchivistBoss.class, EntityDataSerializers.BOOLEAN);

	private int barrageCd = 40, boltCd = 80, summonCd = 120, stepCd = 100, shieldCd = 200, shieldLeft;

	public ArchivistBoss(EntityType<? extends ArchivistBoss> type, Level level) {
		super(type, level, "entity.projecthero.archivist", BossEvent.BossBarColor.PURPLE);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.monster.Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 260.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.FOLLOW_RANGE, 40.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SHIELD, false);
	}

	public boolean shielded() {
		return entityData.get(DATA_SHIELD);
	}

	@Override
	protected boolean busy() {
		return false;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (shielded() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (AntiMagic.pierces(source)) {
				breakShield();
			} else {
				if (level() instanceof ServerLevel server) {
					server.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.2, getZ(), 20, 0.6, 0.8, 0.6, 0.4);
				}
				playSound(SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.4f);
				return false;
			}
		}
		return super.hurt(source, amount);
	}

	/** Raises the Page Shield now (the AI does it below 85% health; the tests call it). */
	public void raiseShield() {
		entityData.set(DATA_SHIELD, true);
		shieldLeft = 100;
	}

	public void breakShield() {
		if (!shielded()) {
			return;
		}
		entityData.set(DATA_SHIELD, false);
		shieldLeft = 0;
		shieldCd = 260;
		if (level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.2, getZ(), 40, 0.8, 1.0, 0.8, 0.08);
		}
		playSound(SoundEvents.SHIELD_BREAK, 1.0f, 0.7f);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		barrageCd--;
		boltCd--;
		summonCd--;
		stepCd--;
		shieldCd--;
		if (shielded()) {
			if (--shieldLeft <= 0) {
				entityData.set(DATA_SHIELD, false);
				shieldCd = 260;
			} else if (tickCount % 3 == 0) {
				double a = tickCount * 0.3;
				for (int i = 0; i < 3; i++) {
					double b = a + i * Math.PI * 2 / 3;
					server.sendParticles(ParticleTypes.ENCHANT, getX() + Math.cos(b) * 1.1, getY() + 0.4 + i * 0.6, getZ() + Math.sin(b) * 1.1, 2, 0, 0, 0, 0);
				}
			}
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			return;
		}
		getLookControl().setLookAt(t, 30f, 30f);
		double d = distanceToSqr(t);
		if (shieldCd <= 0 && !shielded() && getHealth() < getMaxHealth() * 0.85f) {
			entityData.set(DATA_SHIELD, true);
			shieldLeft = 100;
			playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.2f, 0.6f);
			return;
		}
		if (stepCd <= 0 && d > 14 * 14) {
			stepCd = 160;
			Vec3 behind = t.position().subtract(t.getLookAngle().multiply(2.5, 0, 2.5));
			server.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1, getZ(), 40, 0.4, 0.8, 0.4, 0.5);
			teleportTo(behind.x, t.getY(), behind.z);
			playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.3f);
			return;
		}
		Vec3 from = getEyePosition().add(getLookAngle().scale(0.8));
		Vec3 dir = t.getEyePosition().subtract(from).normalize();
		if (barrageCd <= 0 && d < 26 * 26 && hasLineOfSight(t)) {
			barrageCd = 70;
			for (int i = -2; i <= 2; i++) {
				AstaSpellProjectile.cast(server, this, AstaSpellProjectile.PAGE, 5f, from, dir.yRot(i * 0.14f), 1.0);
			}
			playSound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.6f);
			swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		} else if (boltCd <= 0 && d < 26 * 26 && hasLineOfSight(t)) {
			boltCd = 110;
			AstaSpellProjectile.cast(server, this, AstaSpellProjectile.CURSE, 11f, from, dir, 0.7);
			playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0f, 0.6f);
		} else if (summonCd <= 0) {
			summonCd = 300;
			int have = level().getEntitiesOfClass(CursedGrimoire.class, getBoundingBox().inflate(24)).size();
			for (int i = have; i < 3; i++) {
				CursedGrimoire g = AstaItems.CURSED_GRIMOIRE.create(server);
				if (g == null) {
					break;
				}
				double a = random.nextDouble() * Math.PI * 2;
				g.moveTo(getX() + Math.cos(a) * 2.5, getY() + 2.0, getZ() + Math.sin(a) * 2.5, 0, 0);
				g.finalizeSpawn(server, server.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
				g.setTarget(t);
				server.addFreshEntity(g);
				server.sendParticles(ParticleTypes.ENCHANT, g.getX(), g.getY(), g.getZ(), 20, 0.3, 0.3, 0.3, 0.5);
			}
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
	}
}
