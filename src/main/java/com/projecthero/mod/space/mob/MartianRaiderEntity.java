package com.projecthero.mod.space.mob;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;

/**
 * v0.17.7 space phase 3: the <b>Martian Raider</b> -- a tall rust-red alien warrior in bronze scale armour with a crested helm,
 * a glowing amber visor slit and a war-blade. They leap at their prey in Mars's low gravity and call the pack in when one is hurt.
 *
 * <p>v0.18.2: on the surface they roam in patrols of three to five ({@link RaiderPatrols}). The leader wears a banner and walks a long
 * route with rests; the others follow it loosely. When one notices a player it gives a war cry and the whole patrol attacks; when they
 * lose the player they go back to the route. If the leader dies, another takes the banner. Raiders outside a patrol (the Ares
 * Colossus's summons, spawn eggs) just wander.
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
		goalSelector.addGoal(6, new PatrolGoal(this));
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

	// ------------------------------------------------------------------ the patrol (v0.18.2)

	/** How far members look for each other, and how loosely they follow their leader. */
	private static final double MATES = 48.0, FOLLOW_NEAR = 5.0, FOLLOW_FAR = 14.0;
	/** Out of sight this long and the player has got away (longer than vanilla's own 15 s memory of an attacker). */
	private static final int GIVE_UP_TICKS = 320;
	private static final int WARCRY_GAP = 600;

	private UUID patrol;
	private boolean leader;
	private BlockPos waypoint;
	private int unseenTicks;
	private long nextCry;

	public boolean patrolling() {
		return patrol != null;
	}

	public UUID patrol() {
		return patrol;
	}

	public boolean patrolLeader() {
		return leader;
	}

	void joinPatrol(UUID id, boolean lead, BlockPos to) {
		patrol = id;
		waypoint = to;
		if (lead) {
			lead();
		}
	}

	private void lead() {
		leader = true;
		setItemSlot(EquipmentSlot.HEAD, RaiderPatrols.banner(registryAccess()));
		setDropChance(EquipmentSlot.HEAD, 0.0f);
	}

	private List<MartianRaiderEntity> mates() {
		return level().getEntitiesOfClass(MartianRaiderEntity.class, getBoundingBox().inflate(MATES), r -> r != this && r.isAlive() && patrol.equals(r.patrol));
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (patrol == null || tickCount % 10 != 0 || !(level() instanceof ServerLevel server)) {
			return;
		}
		LivingEntity t = getTarget();
		if (t == null) {
			unseenTicks = 0;
			return;
		}
		double range = getAttributeValue(Attributes.FOLLOW_RANGE);
		if (distanceToSqr(t) <= range * range && getSensing().hasLineOfSight(t)) {
			unseenTicks = 0;
			boolean cry = server.getGameTime() >= nextCry;
			for (MartianRaiderEntity m : mates()) { // one sees you, all of them come
				if (m.getTarget() == null && m.canAttack(t)) {
					m.setTarget(t);
				}
				cry &= server.getGameTime() >= m.nextCry;
			}
			if (cry) {
				warCry(server);
			}
			nextCry = server.getGameTime() + WARCRY_GAP;
		} else if ((unseenTicks += 10) >= GIVE_UP_TICKS) {
			setTarget(null);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return patrol == null ? super.removeWhenFarAway(distanceSq)
				: distanceSq > RaiderPatrols.DESPAWN_DIST * RaiderPatrols.DESPAWN_DIST && level() instanceof ServerLevel server && RaiderPatrols.unseen(server, position());
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (patrol != null) {
			tag.putUUID("Patrol", patrol);
			tag.putBoolean("PatrolLeader", leader);
			if (waypoint != null) {
				tag.putLong("PatrolTo", waypoint.asLong());
			}
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.hasUUID("Patrol")) {
			patrol = tag.getUUID("Patrol");
			leader = tag.getBoolean("PatrolLeader");
			waypoint = tag.contains("PatrolTo") ? BlockPos.of(tag.getLong("PatrolTo")) : null;
		}
	}

	/** The leader walks from waypoint to waypoint and rests at each; the others keep loosely round it. */
	static final class PatrolGoal extends Goal {
		private static final double WALK = 0.75, KEEP_UP = 0.85, CATCH_UP = 1.05;
		private final MartianRaiderEntity raider;
		private MartianRaiderEntity head;
		private int rest, alone, blocked, wait;
		private double heading = Double.NaN;

		PatrolGoal(MartianRaiderEntity raider) {
			this.raider = raider;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return raider.patrol != null && raider.getTarget() == null;
		}

		@Override
		public void stop() {
			raider.getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (--wait > 0) {
				return;
			}
			wait = 10;
			if (raider.leader) {
				walk();
			} else {
				follow();
			}
		}

		private void walk() {
			if (rest > 0) {
				rest -= 10;
				return;
			}
			RandomSource r = raider.getRandom();
			if (raider.waypoint != null && Math.hypot(raider.waypoint.getX() - raider.getX(), raider.waypoint.getZ() - raider.getZ()) < 8) {
				raider.waypoint = null;
				raider.getNavigation().stop();
				rest = r.nextIntBetweenInclusive(200, 500);
				return;
			}
			if (raider.waypoint == null) { // onward, more or less the way they were going
				double a = Double.isNaN(heading) ? r.nextDouble() * Math.PI * 2 : heading + (r.nextDouble() - 0.5) * 2.0;
				int d = r.nextIntBetweenInclusive(60, 120);
				raider.waypoint = raider.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
			}
			if (!raider.getNavigation().isDone() || !raider.onGround()) {
				return; // in the air (just spawned, or a low-gravity hop) no path is ever found: that is not a dead end
			}
			heading = Math.atan2(raider.waypoint.getZ() - raider.getZ(), raider.waypoint.getX() - raider.getX());
			for (double turn : new double[] { 0, 0.6, -0.6, 1.3, -1.3 }) { // a stretch at a time, round whatever is in the way
				BlockPos to = BlockPos.containing(raider.getX() + Math.cos(heading + turn) * 14, 0, raider.getZ() + Math.sin(heading + turn) * 14);
				if (!raider.level().hasChunkAt(to)) {
					continue;
				}
				to = raider.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to);
				Path path = RaiderPatrols.walkable((ServerLevel) raider.level(), to) ? raider.getNavigation().createPath(to, 2) : null;
				if (path != null && path.canReach() && raider.getNavigation().moveTo(path, WALK)) {
					blocked = Math.max(0, blocked - (turn == 0 ? 2 : 0));
					if (turn != 0 && ++blocked > 8) {
						break; // going round in circles
					}
					return;
				}
			}
			blocked = 0;
			raider.waypoint = null;
			heading += Math.PI * (0.5 + r.nextDouble()); // a dead end: turn back
			rest = 60;
		}

		private void follow() {
			if (head == null || !head.isAlive() || !head.leader || raider.distanceToSqr(head) > MATES * MATES) {
				head = null;
				boolean first = true;
				for (MartianRaiderEntity m : raider.mates()) {
					if (m.leader) {
						head = m;
					}
					first &= raider.getId() < m.getId();
				}
				if (head == null) { // the leader is gone: after a while one of them takes the banner
					alone += 10;
					if (first && alone >= 100) {
						raider.lead();
					}
					return;
				}
			}
			alone = 0;
			double d = raider.distanceTo(head);
			if (d > FOLLOW_NEAR && (raider.getNavigation().isDone() || d > FOLLOW_FAR)) {
				raider.getNavigation().moveTo(head, d > FOLLOW_FAR ? CATCH_UP : KEEP_UP);
			} else if (d < 2.5) {
				raider.getNavigation().stop();
			}
		}
	}

	private void warCry(ServerLevel level) {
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
