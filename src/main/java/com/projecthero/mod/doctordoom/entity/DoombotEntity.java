package com.projecthero.mod.doctordoom.entity;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.DoomTuning;
import com.projecthero.mod.event.boss.BossTargets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>Doombot</b> -- one of Doom's robot doubles, the Doomsday Clock's foot soldier. A player-model mob in a painted
 * Doombot skin (steel, no hood, red eyes). It hovers on boot jets, keeps 6-11 blocks from its target and fires a wrist blaster
 * ({@link DoomTuning#DOOMBOT_BLAST}) after a red glow telegraph; up close it punches. An <b>elite</b> (Embassy sentinels) has double
 * health and fires twice.
 */
public class DoombotEntity extends Monster {
	public static final byte IDLE = 0, CHARGE = 1;
	private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(DoombotEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> ELITE = SynchedEntityData.defineId(DoombotEntity.class, EntityDataSerializers.BOOLEAN);
	private static final int CHARGE_TICKS = 14;

	private int nextShot = 40, chargeStart, stuck;
	private Vec3 lastPos = Vec3.ZERO;
	private final float orbit;

	public DoombotEntity(EntityType<? extends DoombotEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		xpReward = 8;
		orbit = level.random.nextFloat() * Mth.TWO_PI;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.ARMOR, 8.0).add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	public static DoombotEntity spawn(ServerLevel level, Vec3 at, boolean elite) {
		DoombotEntity b = DoomEntityTypes.DOOMBOT.create(level);
		if (b == null) {
			return null;
		}
		b.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0f);
		b.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
		b.addTag(DoomCombat.DOOM_SIDE);
		if (elite) {
			b.entityData.set(ELITE, true);
			b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80.0);
			b.setHealth(80f);
			b.setCustomName(Component.translatable("entity.projecthero.doombot.elite"));
		}
		level.addFreshEntity(b);
		DoomFx.poof(level, at);
		return b;
	}

	public byte action() {
		return entityData.get(ACTION);
	}

	public boolean elite() {
		return entityData.get(ELITE);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, IDLE);
		builder.define(ELITE, false);
	}

	/**
	 * Hover steering shared by Doom and his Doombots: eases {@code mob}'s velocity toward {@code desired} (at most {@code max}
	 * blocks a tick) and faces {@code look}.
	 */
	public static void steer(Mob mob, Vec3 desired, double max, Vec3 look) {
		Vec3 d = desired.subtract(mob.position());
		double len = d.length();
		Vec3 want = len < 0.2 ? Vec3.ZERO : d.scale(Math.min(max, len * 0.12) / len);
		mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6).add(want.scale(0.4)));
		if (look != null) {
			Vec3 to = look.subtract(mob.getEyePosition());
			float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
			float pitch = (float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * Mth.RAD_TO_DEG);
			mob.setYRot(Mth.rotLerp(0.35f, mob.getYRot(), yaw));
			mob.yBodyRot = Mth.rotLerp(0.25f, mob.yBodyRot, yaw);
			mob.yHeadRot = Mth.rotLerp(0.5f, mob.yHeadRot, yaw);
			mob.setXRot(Mth.clamp(pitch, -60f, 60f));
		}
	}

	/** Ground height under {@code x, z} (the heightmap; safe in an unloaded column: the mob's own y). */
	public static double groundAt(ServerLevel level, double x, double z, double fallback) {
		BlockPos p = BlockPos.containing(x, fallback, z);
		if (!level.isLoaded(p)) {
			return fallback;
		}
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
		// under a roof / in a cave the heightmap is far above: use the floor below us instead
		if (top > fallback + 6) {
			for (int y = (int) Math.floor(fallback); y > fallback - 12; y--) {
				if (!level.getBlockState(new BlockPos(p.getX(), y - 1, p.getZ())).getCollisionShape(level, p).isEmpty()) {
					return y;
				}
			}
			return fallback - 2;
		}
		return top;
	}

	private LivingEntity findTarget(ServerLevel level) {
		LivingEntity t = getTarget();
		if (t != null && t.isAlive() && DoomCombat.mayHit(this, t) && t.distanceToSqr(this) < 48 * 48) {
			return t;
		}
		Player best = null;
		double bestD = 40 * 40;
		for (Player p : level.players()) {
			double d = p.distanceToSqr(this);
			if (d < bestD && BossTargets.isPlayerVictim(this, p)) {
				best = p;
				bestD = d;
			}
		}
		setTarget(best);
		return best;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity t = findTarget(level);
		if (t == null) {
			double g = groundAt(level, getX(), getZ(), getY());
			steer(this, new Vec3(getX(), g + 2.0, getZ()), 0.15, null);
			entityData.set(ACTION, IDLE);
			return;
		}
		double dist = distanceTo(t);
		boolean close = dist < 2.6;
		double a = orbit + tickCount * 0.012;
		double keep = close && nextShot > 10 ? 1.6 : 8.0;
		Vec3 want = t.position().add(Math.cos(a) * keep, 0, Math.sin(a) * keep);
		double g = groundAt(level, want.x, want.z, getY());
		double y = Math.max(g + 1.5 + Mth.sin(tickCount * 0.1f) * 0.4, t.getY() + (t.onGround() ? 1.0 : 0.0));
		steer(this, new Vec3(want.x, y, want.z), 0.32, t.getEyePosition());
		if (tickCount % 4 == 0) {
			DoomFx.forced(level, ParticleTypes.FLAME, getX(), getY() - 0.1, getZ(), 1, 0.1, 0.0, 0.1, 0.0);
		}
		// stuck in a wall: blink out next to the target
		if (tickCount % 20 == 0) {
			if (position().distanceToSqr(lastPos) < 0.04 && dist > 6) {
				if (++stuck >= 3) {
					Vec3 to = t.position().add(Math.cos(a) * 5, 2, Math.sin(a) * 5);
					DoomFx.poof(level, position());
					teleportTo(to.x, to.y, to.z);
					stuck = 0;
				}
			} else {
				stuck = 0;
			}
			lastPos = position();
		}
		if (close && tickCount % 20 == 0) {
			swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			DoomCombat.hit(this, t, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), false);
		}
		if (action() == IDLE && --nextShot <= 0 && dist < 32 && hasLineOfSight(t)) {
			entityData.set(ACTION, CHARGE);
			chargeStart = tickCount;
			DoomFx.sound(level, position(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.8f);
		}
		if (action() == CHARGE) {
			int e = tickCount - chargeStart;
			Vec3 wrist = wrist();
			DoomFx.forced(level, DoomFx.RED, wrist.x, wrist.y, wrist.z, 2, 0.05, 0.05, 0.05, 0.0);
			if (e == CHARGE_TICKS || elite() && e == CHARGE_TICKS + 6) {
				DoomProjectileEntity.shoot(level, this, DoomProjectileEntity.BLAST, wrist, t, 0.9, DoomTuning.DOOMBOT_BLAST * (elite() ? 1.5f : 1f));
				DoomFx.sound(level, wrist, SoundEvents.FIREWORK_ROCKET_SHOOT, 0.8f, 1.6f);
			}
			if (e >= CHARGE_TICKS + (elite() ? 8 : 2)) {
				entityData.set(ACTION, IDLE);
				nextShot = 34 + random.nextInt(20);
			}
		}
	}

	/** The right wrist, in the world. */
	public Vec3 wrist() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		return position().add(right.scale(0.35)).add(fwd.scale(0.5)).add(0, 1.3, 0);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (DoomCombat.isDoomSide(source.getEntity()) || source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		return super.hurt(source, amount);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) {
			DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.2);
			DoomFx.forced(level, ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
			DoomFx.sound(level, position(), SoundEvents.IRON_GOLEM_DEATH, 0.8f, 1.6f);
		}
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recent) {
		if (random.nextFloat() < 0.35f) {
			spawnAtLocation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 1 + random.nextInt(2)));
		}
		if (random.nextFloat() < 0.08f) {
			spawnAtLocation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.REDSTONE, 2 + random.nextInt(3)));
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Elite", elite());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(ELITE, tag.getBoolean("Elite"));
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return super.getBoundingBoxForCulling().inflate(0.5);
	}
}
