package com.projecthero.mod.ultron.contagion.entity;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ultron.UltronCombat;
import com.projecthero.mod.ultron.UltronFx;
import com.projecthero.mod.ultron.contagion.ContagionConfig;
import com.projecthero.mod.ultron.contagion.item.ContagionItems;
import com.projecthero.mod.ultron.entity.UltronRobot;
import com.projecthero.mod.ultron.entity.UltronSkin;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.4: an <b>Ultron Enforcer</b> -- the brute an Ultron Nexus builds about every
 * {@link ContagionConfig.Minions#enforcerIntervalTicks} while a player is near (one alive per Nexus). Player-shaped, a
 * fifth bigger than a player ({@link ContagionConfig.Minions#enforcerScale}), heavy punches and a telegraphed <b>ground
 * slam</b>: both fists go up over {@link ContagionConfig.Minions#enforcerSlamWindupTicks} ticks (a red ring marks the
 * blast, rising beeps), then they come down -- damage and a knock-up to everything on the ground in the ring. No ranged
 * attacks. It <b>always drops a Nanite Sample</b>, so it is the sure way to the first Override Spike. Unlike the Grunts it
 * keeps fighting after its Nexus falls.
 */
public class UltronEnforcerEntity extends NexusMinionEntity {
	public static final byte ACTION_WINDUP = 2;
	public static final byte ACTION_SLAM = 3;
	/** Ticks the slammed-down pose holds after the impact. */
	static final int SLAM_RECOVER = 10;

	private int slamCooldown = 60;
	private int slamTicks = -1;

	public UltronEnforcerEntity(EntityType<? extends UltronEnforcerEntity> type, Level level) {
		super(type, level);
		this.xpReward = 30;
		refreshDimensions(); // the SCALE attribute sizes its hit-box
	}

	public static AttributeSupplier.Builder createAttributes() {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, cfg.enforcerHealth)
				.add(Attributes.ARMOR, cfg.enforcerArmor)
				.add(Attributes.ARMOR_TOUGHNESS, 2.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.enforcerPunchDamage)
				.add(Attributes.ATTACK_KNOCKBACK, 1.0)
				.add(Attributes.MOVEMENT_SPEED, cfg.enforcerSpeed)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0)
				.add(Attributes.SCALE, cfg.enforcerScale);
	}

	@Override
	public UltronSkin skin() {
		return UltronSkin.ENFORCER;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, UltronRobot.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		if (slamTicks >= 0) {
			return false; // no punches mid-slam
		}
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof ServerPlayer sp) {
			UltronCombat.drainSuit(sp, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		}
		if (hit && level() instanceof ServerLevel server) {
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.0f, 0.7f);
		}
		return hit;
	}

	/** True while the slam is winding up or landing. */
	public boolean slamming() {
		return slamTicks >= 0;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server) || isStunned()) {
			if (isStunned() && slamTicks >= 0) {
				endSlam(); // an EMP cancels it
			}
			return;
		}
		if (slamCooldown > 0) {
			slamCooldown--;
		}
		if (slamTicks >= 0) {
			tickSlam(server);
			return;
		}
		LivingEntity target = getTarget();
		if (target != null && target.isAlive() && slamCooldown <= 0 && distanceTo(target) < ContagionConfig.minions().enforcerSlamRadius - 0.5) {
			startSlam(server);
		}
	}

	/** Starts the slam's telegraph now (also a test / film hook). */
	public void startSlam(ServerLevel server) {
		slamTicks = 0;
		setAction(ACTION_WINDUP);
		getNavigation().stop();
		server.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.2f, 0.6f);
	}

	private void tickSlam(ServerLevel server) {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		getNavigation().stop();
		setDeltaMovement(getDeltaMovement().multiply(0.2, 1.0, 0.2));
		LivingEntity target = getTarget();
		if (target != null && slamTicks < cfg.enforcerSlamWindupTicks) {
			getLookControl().setLookAt(target, 30f, 30f);
		}
		int windup = Math.max(1, cfg.enforcerSlamWindupTicks);
		Vec3 c = position();
		if (slamTicks < windup) {
			// telegraph: a red ring on the ground closes in toward the blast radius; beeps climb in pitch
			if (slamTicks % 3 == 0) {
				double frac = (slamTicks + 1) / (double) windup;
				UltronFx.ring(server, UltronFx.RED_SMALL, c.add(0, 0.15, 0), cfg.enforcerSlamRadius, 28);
				UltronFx.ring(server, UltronFx.RED, c.add(0, 0.15, 0), cfg.enforcerSlamRadius * frac, 16);
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 1.05, getZ(), 3, 0.4, 0.15, 0.4, 0.05);
			}
			if (slamTicks % 6 == 0) {
				server.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 1.2f,
						0.7f + 1.1f * slamTicks / windup);
			}
		} else if (slamTicks == windup) {
			impact(server, cfg, c);
		} else if (slamTicks >= windup + SLAM_RECOVER) {
			endSlam();
			slamCooldown = cfg.enforcerSlamCooldownTicks + random.nextInt(40);
			return;
		}
		slamTicks++;
	}

	private void impact(ServerLevel server, ContagionConfig.Minions cfg, Vec3 c) {
		setAction(ACTION_SLAM);
		double r = cfg.enforcerSlamRadius;
		BlockState ground = server.getBlockState(blockPosition().below());
		if (!ground.isAir()) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 60, r * 0.45, 0.1, r * 0.45, 0.25);
		}
		server.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 3, 1.0, 0.1, 1.0, 0.0);
		for (double rr = 1.0; rr <= r; rr += 1.0) {
			UltronFx.ring(server, UltronFx.RED, c.add(0, 0.2, 0), rr, (int) (rr * 10));
		}
		server.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.3f, 0.55f);
		server.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.0f, 0.5f);
		for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 1.5, r), UltronCombat::canTarget)) {
			double dx = e.getX() - c.x, dz = e.getZ() - c.z;
			if (dx * dx + dz * dz <= r * r && Math.abs(e.getY() - c.y) <= 1.5) {
				UltronCombat.hit(server, this, e, cfg.enforcerSlamDamage);
				Vec3 push = new Vec3(dx, 0, dz).normalize().scale(0.6);
				e.push(push.x, cfg.enforcerSlamKnockUp, push.z);
				e.hurtMarked = true;
			}
		}
	}

	private void endSlam() {
		slamTicks = -1;
		setAction(ACTION_NONE);
	}

	/** What an Enforcer drops: always {@code enforcerSamples} Nanite Samples, plus {@code enforcerScrapMin..Max} Ultron Scrap. */
	public static List<ItemStack> rollDrops(RandomSource random) {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		List<ItemStack> out = new ArrayList<>();
		if (cfg.enforcerSamples > 0) {
			out.add(new ItemStack(ContagionItems.NANITE_SAMPLE, cfg.enforcerSamples));
		}
		int scrap = cfg.enforcerScrapMin + random.nextInt(Math.max(1, cfg.enforcerScrapMax - cfg.enforcerScrapMin + 1));
		if (scrap > 0) {
			out.add(new ItemStack(ContagionItems.ULTRON_SCRAP, scrap));
		}
		return out;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		for (ItemStack s : rollDrops(random)) {
			spawnAtLocation(s, 1.0f);
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("SlamCooldown", slamCooldown);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		slamCooldown = tag.getInt("SlamCooldown");
	}
}
