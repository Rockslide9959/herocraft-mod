package com.projecthero.mod.space.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Moon update: the <b>Lost Astronaut</b> (Highlands) -- the dead, still walking in a cracked space suit. A player's hit can
 * rupture the air tank on its back ({@link #RUPTURE_CHANCE}; always from behind): it hisses and is dragged about by the jet for
 * {@link #FUSE} ticks, then bursts. The burst breaks no blocks, hurts everything near it and can rupture other tanks. Killed while
 * it hisses, it doesn't burst.
 */
public class LostAstronautEntity extends MoonHostile {
	public static final byte ACTION_RUPTURED = 2;
	public static final float RUPTURE_CHANCE = 0.35f;
	public static final int FUSE = 40;
	public static final double BLAST_RADIUS = 3.5;
	public static final float BLAST_MAX = 9f, BLAST_MIN = 2f;

	private int fuse;

	public LostAstronautEntity(EntityType<? extends LostAstronautEntity> type, Level level) {
		super(type, level);
		this.xpReward = 7;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 26.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
	}

	public boolean ruptured() {
		return action() == ACTION_RUPTURED;
	}

	/** Starts the leak ({@code ticks} until it bursts). */
	public void rupture(int ticks) {
		if (!ruptured() && isAlive()) {
			fuse = ticks;
			setAction(ACTION_RUPTURED);
		}
	}

	/** Pure: is {@code from} behind someone at {@code pos} whose body faces {@code yaw}? */
	public static boolean behind(Vec3 pos, float yaw, Vec3 from) {
		Vec3 d = new Vec3(from.x - pos.x, 0, from.z - pos.z);
		return d.lengthSqr() > 1.0e-4 && d.normalize().dot(Vec3.directionFromRotation(0, yaw)) < -0.35;
	}

	/** Pure: the burst's damage at {@code dist} blocks. */
	public static float blastDamage(double dist) {
		return dist > BLAST_RADIUS ? 0f : Mth.lerp((float) (dist / BLAST_RADIUS), BLAST_MAX, BLAST_MIN);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit && isAlive() && !level().isClientSide && source.getEntity() instanceof Player p
				&& (behind(position(), yBodyRot, p.position()) || random.nextFloat() < RUPTURE_CHANCE)) {
			rupture(FUSE);
		}
		return hit;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || !ruptured() || !isAlive()) {
			return;
		}
		// the jet: gas out of the pack, the body shoved and spun about
		Vec3 back = Vec3.directionFromRotation(0, yBodyRot).scale(-1);
		server.sendParticles(ParticleTypes.CLOUD, getX() + back.x * 0.4, getY() + 1.3, getZ() + back.z * 0.4, 0, back.x + (random.nextDouble() - 0.5) * 0.6,
				0.35 + random.nextDouble() * 0.3, back.z + (random.nextDouble() - 0.5) * 0.6, 0.35);
		if (tickCount % 2 == 0) {
			server.sendParticles(ParticleTypes.WHITE_SMOKE, getX() + back.x * 0.35, getY() + 1.3, getZ() + back.z * 0.35, 2, 0.06, 0.06, 0.06, 0.03);
		}
		if (fuse % 5 == 0) {
			Vec3 v = getDeltaMovement();
			setDeltaMovement(v.x * 0.6 + (random.nextDouble() - 0.5) * 0.35, v.y, v.z * 0.6 + (random.nextDouble() - 0.5) * 0.35);
		}
		if (fuse % 8 == 0) {
			server.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.ASTRONAUT_HISS, SoundSource.HOSTILE, 1.2f, 1.6f - 0.8f * fuse / FUSE);
		}
		if (--fuse <= 0) {
			burst(server);
		}
	}

	/** The tank goes. Public for tests. */
	public void burst(ServerLevel server) {
		Vec3 at = position().add(0, 1, 0);
		server.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 0.5, 0.4, 0.5, 0);
		server.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 45, 0.3, 0.3, 0.3, 0.28);
		server.playSound(null, at.x, at.y, at.z, SpaceMobSounds.ASTRONAUT_BURST, SoundSource.HOSTILE, 1.6f, 1f);
		server.gameEvent(this, GameEvent.EXPLODE, at);
		for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> e != this && e.isAlive())) {
			float damage = blastDamage(e.getBoundingBox().getCenter().distanceTo(at));
			if (damage <= 0 || !hasLineOfSight(e)) {
				continue;
			}
			if (e.hurt(damageSources().explosion(this, this), damage)) {
				Vec3 away = e.position().subtract(position()).multiply(1, 0, 1).normalize();
				e.push(away.x * 0.35, 0.12, away.z * 0.35);
				e.hurtMarked = true;
			}
			if (e instanceof LostAstronautEntity other) {
				other.rupture(12 + random.nextInt(10));
			}
		}
		hurt(damageSources().genericKill(), Float.MAX_VALUE); // a player who hit it within 5 s still gets the kill and the loot
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Fuse", ruptured() ? fuse : 0);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.getInt("Fuse") > 0) {
			rupture(tag.getInt("Fuse"));
		}
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.ASTRONAUT_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.ASTRONAUT_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.ASTRONAUT_DEATH;
	}
}
