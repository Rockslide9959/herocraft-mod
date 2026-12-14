package com.projecthero.mod.asta.entity;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 shared bits of the Lost Grimoire Tower's two bosses: the shared {@link BossThreat} table (CLAUDE.md: every boss switches
 * targets to whoever hurts it most; no HurtByTargetGoal) and a boss bar shown to players within {@link #BAR_RANGE}.
 */
public abstract class TowerBoss extends Monster {
	public static final double BAR_RANGE = 40;

	protected final BossThreat threat = new BossThreat(this).range(48).holdWhile(this::busy);
	protected final ServerBossEvent bar;
	private final Set<ServerPlayer> viewers = new HashSet<>();

	protected TowerBoss(EntityType<? extends TowerBoss> type, Level level, String nameKey, BossEvent.BossBarColor colour) {
		super(type, level);
		bar = new ServerBossEvent(Component.translatable(nameKey).withStyle(ChatFormatting.DARK_RED), colour, BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = 60;
	}

	/** True while a move is running (the threat table won't swap targets mid-swing). */
	protected abstract boolean busy();

	public BossThreat threat() {
		return threat;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		if (hurt && !level().isClientSide()) {
			threat.record(source, amount);
		}
		return hurt;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		LivingEntity t = threat.tick();
		if (t != null && t != getTarget()) {
			setTarget(t);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
		}
	}

	private void refreshViewers(ServerLevel level) {
		viewers.removeIf(p -> {
			boolean keep = p.isAlive() && !p.isRemoved() && p.level() == level && p.distanceToSqr(this) <= (BAR_RANGE + 8) * (BAR_RANGE + 8);
			if (!keep) {
				bar.removePlayer(p);
			}
			return !keep;
		});
		for (ServerPlayer p : level.players()) {
			if (!viewers.contains(p) && !p.isSpectator() && p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE) {
				viewers.add(p);
				bar.addPlayer(p);
			}
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		viewers.remove(player);
		bar.removePlayer(player);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bar.removeAllPlayers();
		viewers.clear();
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);
		bar.removeAllPlayers();
		viewers.clear();
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	/** Enemies (players and their allies are the only things these bosses hunt) around {@code center}. */
	protected java.util.List<LivingEntity> foesNear(net.minecraft.world.phys.Vec3 center, double r) {
		return level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(center, center).inflate(r),
				e -> e != this && e.isAlive() && !(e instanceof TowerBoss) && !(e instanceof FallenMage) && !(e instanceof CursedGrimoire)
						&& !(e instanceof net.minecraft.world.entity.player.Player p && (p.isSpectator() || p.isCreative())));
	}
}
