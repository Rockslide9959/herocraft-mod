package com.projecthero.mod.gambit.entity;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitMoves;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: one of Gambit's charged playing cards. The client flies it the same way from the synced target; only the server's hits count. */
public class GambitCardEntity extends Entity {
	/** Straight at what he aimed at; homing (52 Pickup); left behind by the vault; for show; Royal Flush; v0.18.7 the Piercing Card (through
	 * several); the Ace of Spades (one big card, flies and goes off like a Royal Flush card). */
	public static final int FLY = 0, HOMING = 1, MINE = 2, FLARE = 3, ROYAL = 4, PIERCE = 5, BIG = 6;

	private static final EntityDataAccessor<Integer> FACE = SynchedEntityData.defineId(GambitCardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(GambitCardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(GambitCardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(GambitCardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> ACE = SynchedEntityData.defineId(GambitCardEntity.class, EntityDataSerializers.BOOLEAN);

	private ServerPlayer owner;
	private float damage;
	private GambitMoves.Volley volley;
	/** v0.18.7 PIERCE: how many more it may go through, and who it has hit. */
	private int pierceLeft;
	private final java.util.Set<java.util.UUID> pierced = new java.util.HashSet<>();

	public GambitCardEntity(EntityType<?> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public GambitCardEntity(ServerPlayer owner, Vec3 at, Vec3 velocity, int mode, int life, int face, boolean ace, float damage, GambitMoves.Volley volley,
			LivingEntity target) {
		this(GambitEntities.CARD, owner.level());
		this.owner = owner;
		this.damage = damage;
		this.volley = volley;
		setPos(at);
		setDeltaMovement(velocity);
		entityData.set(FACE, face);
		entityData.set(MODE, mode);
		entityData.set(LIFE, life);
		entityData.set(ACE, ace);
		entityData.set(TARGET, target == null ? 0 : target.getId());
	}

	/** v0.18.7: a Piercing Card goes through this many creatures. */
	public GambitCardEntity pierce(int targets) {
		pierceLeft = targets;
		return this;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(FACE, 0).define(MODE, FLY).define(LIFE, 20).define(TARGET, 0).define(ACE, false);
	}

	public int face() {
		return entityData.get(FACE);
	}

	public int mode() {
		return entityData.get(MODE);
	}

	public boolean ace() {
		return entityData.get(ACE);
	}

	public int life() {
		return entityData.get(LIFE);
	}

	@Override
	public void tick() {
		super.tick();
		int mode = mode();
		Vec3 v = steer(mode, getDeltaMovement());
		setDeltaMovement(v);
		if (!(level() instanceof ServerLevel level)) {
			setPos(position().add(v));
			return;
		}
		if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.level() != level) {
			discard();
			return;
		}
		if (mode == MINE) {
			tickMine(level);
		} else if (mode == FLARE) {
			setPos(position().add(v));
		} else if (fly(v)) {
			return;
		}
		if (!isRemoved() && tickCount >= life()) {
			if (mode != FLARE) {
				pop(null, mode == MINE);
			}
			discard();
		}
	}

	private Vec3 steer(int mode, Vec3 v) {
		if (mode == MINE) {
			// out from under him, then down to hover just over the ground
			boolean low = !level().noCollision(this, getBoundingBox().move(0, -0.35, 0));
			return new Vec3(v.x * 0.85, low ? 0.0 : Math.max(-0.5, v.y - 0.05), v.z * 0.85);
		}
		if (mode == FLARE) {
			return v.yRot(0.16f).multiply(0.97, 0.94, 0.97);
		}
		if (mode != HOMING && mode != ROYAL && mode != BIG) {
			return v;
		}
		Entity t = level().getEntity(entityData.get(TARGET));
		if (t == null || !t.isAlive()) {
			return v;
		}
		Vec3 to = t.getBoundingBox().getCenter().subtract(position());
		double speed = mode == ROYAL ? GambitConfig.ROYAL_SPEED : mode == BIG ? GambitConfig.ACE_SPEED : Math.min(1.5, v.length() + 0.04);
		// the deck spreads out first, then closes in harder the longer it flies
		double turn = mode == ROYAL ? 0.45 : mode == BIG ? 0.2 : tickCount < 4 ? 0.02 : Math.min(0.75, 0.10 + 0.028 * (tickCount - 4));
		return v.normalize().scale(1 - turn).add(to.normalize().scale(turn)).normalize().scale(Math.min(speed, Math.max(0.4, to.length())));
	}

	/** One step of flight, walls and creatures on the way. True if it ended. */
	private boolean fly(Vec3 v) {
		Vec3 from = position();
		Vec3 to = from.add(v);
		HitResult wall = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (wall.getType() != HitResult.Type.MISS) {
			to = wall.getLocation();
		}
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		java.util.List<LivingEntity> through = new java.util.ArrayList<>();
		for (Entity e : level().getEntities(this, new AABB(from, to).inflate(0.6), e -> e != owner && e.isPickable())) {
			LivingEntity living = AbilityHelpers.asLiving(e);
			if (living == null || !HeroTargets.canHarm(owner, living) || volley != null && volley.full(living) || pierced.contains(living.getUUID())) {
				continue;
			}
			if (mode() == PIERCE && e.getBoundingBox().inflate(0.3).clip(from, to).isPresent() || mode() == PIERCE && e.getBoundingBox().inflate(0.3).contains(from)) {
				through.add(living);
				continue;
			}
			AABB box = e.getBoundingBox().inflate(0.3);
			double d = box.contains(from) ? 0.0 : box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < bestD) {
				bestD = d;
				best = living;
			}
		}
		if (!through.isEmpty()) {
			// v0.18.7 the Piercing Card: everything on this step's line, nearest first, until it has gone through its number
			through.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(from)));
			for (LivingEntity e : through) {
				if (pierceLeft <= 0) {
					break;
				}
				pierceLeft--;
				pierced.add(e.getUUID());
				GambitMoves.cardHit(owner, e, damage, volley);
				GambitMoves.burstFx((ServerLevel) level(), e.getBoundingBox().getCenter(), ace() ? 1.2f : 0.7f, false);
				Gambit.sound((ServerLevel) level(), e.getBoundingBox().getCenter(), SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f, 1.5f);
			}
			if (pierceLeft <= 0) {
				setPos(to);
				discard();
				return true;
			}
		}
		if (best != null) {
			setPos(from.lerp(to, Math.min(1.0, Math.sqrt(bestD) / Math.max(1.0e-3, v.length()))));
			GambitMoves.cardHit(owner, best, damage, volley);
			pop(best, false);
			discard();
			return true;
		}
		setPos(to);
		if (wall.getType() != HitResult.Type.MISS) {
			pop(null, false);
			discard();
			return true;
		}
		return false;
	}

	private void tickMine(ServerLevel level) {
		Vec3 v = getDeltaMovement();
		if (level.clip(new ClipContext(position(), position().add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
			setPos(position().add(v));
		}
		if (tickCount >= GambitConfig.MINE_ARM && !AbilityHelpers.enemiesAround(owner, position(), GambitConfig.MINE_TRIGGER).isEmpty()) {
			pop(null, true);
			discard();
		}
	}

	/** The card goes off. Only a vault card and a Royal Flush card hurt anyone but the creature they met. */
	private void pop(LivingEntity hit, boolean mine) {
		ServerLevel level = (ServerLevel) level();
		Vec3 c = position();
		if (mine) {
			GambitMoves.blast(owner, c, GambitConfig.MINE_RADIUS, damage, null, 0.4);
		} else if (mode() == ROYAL || mode() == BIG) {
			GambitMoves.blast(owner, c, GambitConfig.ROYAL_SPLASH_RADIUS + (ace() ? 1.0 : 0.0), damage * GambitConfig.ROYAL_SPLASH, hit, ace() ? 0.9 : 0.3);
		} else {
			boolean small = mode() == HOMING;
			GambitMoves.burstFx(level, c, ace() ? 1.7f : small ? 0.55f : 0.95f, ace());
			if (!small || random.nextInt(3) == 0) {
				Gambit.sound(level, c, SoundEvents.FIREWORK_ROCKET_BLAST, small ? 0.4f : 0.7f, 1.3f + random.nextFloat() * 0.3f);
			}
			if (ace() && hit != null) {
				Gambit.sound(level, c, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.9f);
				Gambit.sound(level, c, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 1.2f);
			}
		}
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
