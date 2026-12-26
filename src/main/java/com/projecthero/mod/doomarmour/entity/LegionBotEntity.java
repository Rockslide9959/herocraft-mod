package com.projecthero.mod.doomarmour.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomAlly;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a Doombot of a player's Legion: Doom's own machine ({@link DoombotEntity}: the same body, roles, blaster, dash and Sentinel
 * shield) on the side of the player who opened the rift. It goes for what he fights, follows him otherwise, drops nothing, leaves after its
 * time and is never saved into the world.
 */
public class LegionBotEntity extends DoombotEntity implements DoomAlly {
	private static final double LEASH = 32.0;

	private UUID owner;
	private int life = 600;

	public LegionBotEntity(EntityType<? extends LegionBotEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
	}

	public static LegionBotEntity spawn(ServerLevel level, ServerPlayer owner, Vec3 at, byte role, int life) {
		LegionBotEntity b = DoomArmourEntities.LEGION_BOT.create(level);
		if (b == null) {
			return null;
		}
		b.owner = owner.getUUID();
		b.life = life;
		b.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		b.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null);
		b.setRole(role);
		level.addFreshEntity(b);
		DoomFx.poof(level, at);
		return b;
	}

	@Override
	public UUID getOwnerUUID() {
		return owner;
	}

	@Override
	public UUID side() {
		return owner;
	}

	@Override
	protected boolean immuneTo(DamageSource source) {
		LivingEntity by = source.getEntity() instanceof LivingEntity l ? l : null;
		return by != null && (by.getUUID().equals(owner) || by instanceof DoomAlly a && owner != null && owner.equals(a.getOwnerUUID()));
	}

	@Override
	protected LivingEntity findTarget(ServerLevel level) {
		ServerPlayer p = wielder();
		if (p == null) {
			return null;
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive() || !DoomCombat.mayHit(this, t) || t.distanceToSqr(p) > LEASH * LEASH || tickCount % 40 == 0) {
			t = pick(this, p, 24.0);
			setTarget(t);
		}
		return t;
	}

	/** What a summon of {@code p}'s goes for: what he hit last, what hit him last, else the nearest threat to him. */
	static LivingEntity pick(LivingEntity summon, ServerPlayer p, double range) {
		for (LivingEntity e : new LivingEntity[] { p.getLastHurtMob(), p.getLastHurtByMob() }) {
			if (e != null && e.level() == summon.level() && e.isAlive() && e.distanceToSqr(p) < LEASH * LEASH && DoomCombat.mayHit(summon, e)) {
				return e;
			}
		}
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : AbilityHelpers.hostilesAround(p, p.position(), range)) {
			double d = e.distanceToSqr(summon);
			if (d < bestD && DoomCombat.mayHit(summon, e)) {
				best = e;
				bestD = d;
			}
		}
		return best;
	}

	@Override
	protected void idle(ServerLevel level) {
		ServerPlayer p = wielder();
		if (p == null) {
			super.idle(level);
			return;
		}
		if (p.distanceToSqr(this) > LEASH * LEASH) {
			DoomFx.poof(level, position());
			teleportTo(p.getX(), p.getY() + 2, p.getZ());
		}
		double a = getId() * 2.4;
		steer(this, p.position().add(Math.cos(a) * 3, 1.2, Math.sin(a) * 3), 0.4, p.getEyePosition().add(p.getLookAngle().scale(12)));
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerPlayer p = wielder();
		if (tickCount > life || p == null || !p.isAlive()) {
			if (level() instanceof ServerLevel level) {
				DoomFx.poof(level, position());
			}
			discard();
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recent) {
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean isPreventingPlayerRest(Player player) {
		return false;
	}
}
