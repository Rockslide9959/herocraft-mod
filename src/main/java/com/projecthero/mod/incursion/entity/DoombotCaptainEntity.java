package com.projecthero.mod.incursion.entity;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.latveria.LatveriaDefence;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the <b>Doombot Captain</b>, bigger, with a green cape. He shields the bots near him like a Sentinel and fires twice; now and then he
 * jets up over somebody and comes down on the red ring under them ({@link #RISE}, then {@link #DOWN}: stuck in the ground, hits count double).
 * At half health he calls three more bots. Never saved.
 */
public class DoombotCaptainEntity extends DoombotEntity {
	public static final int NONE = 0, RISE = 1, DROP = 2, DOWN = 3;
	public static final int RISE_TIME = 26, DOWN_TIME = 50;
	public static final double SLAM = 4;
	private static final EntityDataAccessor<Integer> SLAMS = SynchedEntityData.defineId(DoombotCaptainEntity.class, EntityDataSerializers.INT);
	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> move() != NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.doombot_captain"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
	private int since, next = 90;
	private boolean called;
	private Vec3 mark = Vec3.ZERO;

	public DoombotCaptainEntity(EntityType<? extends DoombotCaptainEntity> type, Level level) {
		super(type, level);
		xpReward = 60;
		setPersistenceRequired();
	}

	public static DoombotCaptainEntity spawn(ServerLevel level, Vec3 at, int fighters) {
		DoombotCaptainEntity c = IncursionItems.CAPTAIN.create(level);
		if (c == null) {
			return null;
		}
		c.moveTo(at.x, at.y, at.z, 0, 0);
		c.addTag(DoomCombat.DOOM_SIDE);
		c.setRole(SENTINEL);
		c.setCustomName(null);
		double h = IncursionConfig.get().captainHealth + (Math.max(1, fighters) - 1) * IncursionConfig.get().captainHealthPerExtraFighter;
		c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(20, h));
		c.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		c.setHealth(c.getMaxHealth());
		level.addFreshEntity(c);
		return c;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(SLAMS, NONE);
	}

	public int move() {
		return entityData.get(SLAMS);
	}

	private void go(int m) {
		entityData.set(SLAMS, m);
		since = 0;
	}

	@Override
	protected boolean special(ServerLevel level, LivingEntity t) {
		threat.tick();
		since++;
		if (tickCount % 20 == 1) {
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(this) < 48 * 48) {
					bar.addPlayer(p);
				} else {
					bar.removePlayer(p);
				}
			}
		}
		bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (!called && getHealth() < getMaxHealth() * 0.5f) {
			called = true;
			for (int i = 0; i < 3; i++) {
				if (getTags().contains(com.projecthero.mod.incursion.machines.Bots.TAG)) {
					com.projecthero.mod.incursion.machines.Bots.arrive(level, t.position(), 9, i == 0 ? BRUISER : BLASTER, false);
				} else {
					LatveriaDefence.arrive(level, t.position(), 9, i == 0 ? BRUISER : BLASTER);
				}
			}
			DoomFx.sound(level, position(), SoundEvents.RAID_HORN.value(), 6, 1.4f);
		}
		switch (move()) {
			case RISE -> {
				if (since < RISE_TIME - 8) {
					mark = IncursionDoomEntity.floor(level, t.position());
				}
				steer(this, mark.add(0, 7, 0), 0.9, t.getEyePosition());
				if (since % 3 == 0) {
					DoomFx.ring(level, DoomFx.RED_BIG, mark.add(0, 0.15, 0), SLAM, 30);
					DoomFx.forced(level, ParticleTypes.FLAME, getX(), getY() - 0.1, getZ(), 6, 0.2, 0, 0.2, 0.02);
				}
				if (since >= RISE_TIME) {
					go(DROP);
				}
			}
			case DROP -> {
				Vec3 d = mark.subtract(position());
				if (d.length() < 1.6 || since > 14 || since > 2 && onGround()) {
					teleportTo(mark.x, mark.y, mark.z);
					setDeltaMovement(Vec3.ZERO);
					DoomCombat.blast(level, this, mark, SLAM, 12, 1.0);
					DoomFx.blast(level, mark, SLAM);
					DoomFx.shake(level, mark, 0.6f, 10, 20);
					go(DOWN);
				} else {
					setDeltaMovement(d.normalize().scale(1.7));
				}
			}
			case DOWN -> {
				setDeltaMovement(Vec3.ZERO);
				if (since % 6 == 0) {
					DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, position().add(0, 1.4, 0), 6, 0.4, 0.1);
				}
				if (since >= DOWN_TIME) {
					go(NONE);
					next = 110 + random.nextInt(60);
				}
			}
			default -> {
				if (--next <= 0 && action() == IDLE && distanceTo(t) < 30) {
					go(RISE);
					DoomFx.sound(level, position(), SoundEvents.BREEZE_CHARGE, 1.6f, 0.6f);
				}
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!level().isClientSide && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (source.getEntity() == null) {
				return false;
			}
			boolean down = move() == DOWN;
			amount = Math.min(down ? amount * 2 : amount, down ? 40 : 20);
		}
		boolean hit = super.hurt(source, amount);
		if (hit && !level().isClientSide) {
			threat.record(source, amount);
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		LatveriaDefence.down(this);
	}

	/** Also when its land is unloaded: {@link #remove} isn't called then, and the bar would stay on the screen. */
	@Override
	public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer p) {
		super.stopSeenByPlayer(p);
		bar.removePlayer(p);
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}
}
