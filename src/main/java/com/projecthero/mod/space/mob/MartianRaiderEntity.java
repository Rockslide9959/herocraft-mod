package com.projecthero.mod.space.mob;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.17.7 space phase 3: the <b>Martian Raider</b> -- a tall rust-red alien warrior in bronze scale armour with a crested helm,
 * a glowing amber visor slit and a war-blade. They hunt in packs of three to five, leap at their prey in Mars's low gravity, and
 * call the pack in when one is hurt. During a dust storm a pack ambushes from behind ({@link SpaceMobSpawns}); the pack that
 * leads an ambush gives a war cry.
 */
public class MartianRaiderEntity extends SpaceHostile {
	public MartianRaiderEntity(EntityType<? extends MartianRaiderEntity> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	/**
	 * A leap at the target that keeps the same height and reach in low gravity: vanilla's fixed 0.4 / 0.35 b/t launch would carry
	 * a Raider ten blocks up and twenty across at Mars's 0.38 g, so both parts are scaled by sqrt(gravity).
	 */
	static final class LowGravityLeapGoal extends LeapAtTargetGoal {
		private final net.minecraft.world.entity.Mob mob;
		private final float yd;

		LowGravityLeapGoal(net.minecraft.world.entity.Mob mob, float yd) {
			super(mob, yd);
			this.mob = mob;
			this.yd = yd;
		}

		@Override
		public void start() {
			LivingEntity t = mob.getTarget();
			if (t == null) {
				return;
			}
			double g = Math.max(0.05, com.projecthero.mod.space.SpaceGravity.factor(mob.level(), mob.getX(), mob.getY(), mob.getZ()));
			double k = Math.sqrt(Math.min(1.0, g));
			net.minecraft.world.phys.Vec3 v = mob.getDeltaMovement();
			net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(t.getX() - mob.getX(), 0, t.getZ() - mob.getZ());
			if (flat.lengthSqr() > 1.0e-7) {
				flat = flat.normalize().scale(0.4 * k).add(v.scale(0.2));
			}
			mob.setDeltaMovement(flat.x, yd * k, flat.z);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 26.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ATTACK_KNOCKBACK, 0.3)
				.add(Attributes.FOLLOW_RANGE, 36.0);
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(2, new LowGravityLeapGoal(this, 0.35f));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false));
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		// the war-blade: an iron sword in the hand (never dropped -- the loot is Martian iron)
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		setDropChance(EquipmentSlot.MAINHAND, 0.0f);
		return out;
	}

	/** An ambush leader's war cry (the storm ambush calls this on one of the pack). */
	public void warCry(ServerLevel level, LivingEntity prey) {
		setTarget(prey);
		level.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.RAIDER_WARCRY, SoundSource.HOSTILE, 2.0f, 0.9f + random.nextFloat() * 0.2f);
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.RAIDER_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.RAIDER_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.RAIDER_DEATH;
	}
}
