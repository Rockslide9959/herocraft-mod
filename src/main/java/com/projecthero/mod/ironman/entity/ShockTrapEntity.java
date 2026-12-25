package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk5ShockTrap;
import com.projecthero.mod.squad.Squads;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk V's {@link Mk5ShockTrap Shock Trap}: a disc in the ground that the game only ever sends to its owner and their
 * squad ({@link #broadcastToPlayer}), so to anyone else's client it does not exist. Arms after a second, goes off under the first
 * enemy to reach it. Never saved, and gone quietly when its time is up or its owner logs out, dies or leaves the dimension.
 */
public class ShockTrapEntity extends Entity {
	private static final EntityDataAccessor<Boolean> ARMED = SynchedEntityData.defineId(ShockTrapEntity.class, EntityDataSerializers.BOOLEAN);

	private UUID owner;

	public ShockTrapEntity(EntityType<? extends ShockTrapEntity> type, Level level) {
		super(type, level);
	}

	/** Set one down, taking up the oldest past the cap. */
	public static ShockTrapEntity place(ServerPlayer owner, Vec3 at) {
		List<ShockTrapEntity> out = owned(owner);
		out.sort(Comparator.comparingInt((ShockTrapEntity t) -> t.tickCount).reversed());
		for (int i = 0; i <= out.size() - Mk5ShockTrap.MAX; i++) {
			out.get(i).discard();
		}
		ShockTrapEntity e = new ShockTrapEntity(IronManEntityTypes.SHOCK_TRAP, owner.level());
		e.owner = owner.getUUID();
		e.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		owner.level().addFreshEntity(e);
		return e;
	}

	/** This player's traps in the dimension they are in, however far off (loaded ones). */
	public static List<ShockTrapEntity> owned(ServerPlayer owner) {
		return new ArrayList<>(owner.serverLevel().getEntities(IronManEntityTypes.SHOCK_TRAP, t -> t.isAlive() && owner.getUUID().equals(t.owner)));
	}

	@Override
	public boolean broadcastToPlayer(ServerPlayer viewer) {
		if (owner == null || viewer.getUUID().equals(owner)) {
			return owner != null;
		}
		ServerPlayer p = viewer.server.getPlayerList().getPlayer(owner);
		return p != null && Squads.areAllies(p, viewer);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(ARMED, false);
	}

	public boolean armed() {
		return entityData.get(ARMED);
	}

	@Override
	public void tick() {
		super.tick();
		if (!onGround()) {
			setDeltaMovement(getDeltaMovement().add(0.0, -0.06, 0.0).multiply(0.9, 0.98, 0.9));
			move(MoverType.SELF, getDeltaMovement());
		} else {
			setDeltaMovement(Vec3.ZERO);
		}
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		ServerPlayer p = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
		if (p == null || p.level() != sl || !p.isAlive() || tickCount >= Mk5ShockTrap.LIFE_TICKS || getY() < sl.getMinBuildHeight()) {
			discard();
			return;
		}
		if (tickCount == Mk5ShockTrap.ARM_TICKS) {
			entityData.set(ARMED, true);
			p.playNotifySound(IronManSounds.SCAN_CHIRP, SoundSource.PLAYERS, 0.4f, 1.4f);
		}
		if (armed() && steppedOn(sl, p)) {
			spring(sl, p);
		}
	}

	private boolean steppedOn(ServerLevel sl, ServerPlayer p) {
		AABB box = new AABB(position(), position()).inflate(Mk5ShockTrap.TRIGGER, 0.0, Mk5ShockTrap.TRIGGER).expandTowards(0, 0.6, 0);
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != p)) {
			if (HeroTargets.isHostile(p, e)) {
				return true;
			}
		}
		return false;
	}

	/** Goes off. Public for the gametests; returns how many it hurt. */
	public int spring(ServerLevel sl, ServerPlayer p) {
		discard();
		Vec3 c = position().add(0, 0.2, 0);
		int[] n = { 0 };
		// the Mk V's Ambush would double it on anything that hasn't noticed him, which is everything a trap ever catches
		EraOneMk5Stealth.withoutAmbush(() -> {
			for (LivingEntity e : IronManComicAccess.around(p, c, Mk5ShockTrap.RADIUS)) {
				if (!IronManComicAccess.hit(p, e, Mk5ShockTrap.DAMAGE)) {
					continue;
				}
				n[0]++;
				if (EraOneMk5Moves.boss(e)) {
					AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, Mk5ShockTrap.BOSS_SLOW_TICKS, 1);
				} else if (e instanceof Mob mob) {
					if (mob.isAlive()) {
						IronManComicAccess.stun(mob, Mk5ShockTrap.STUN_TICKS);
					}
				} else {
					AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, Mk5ShockTrap.STUN_TICKS, 4);
				}
				Vec3 at = IronManComicAccess.centre(e);
				IronManComicAccess.drawBeam(p, c, at, EraOneSneakC.BEAM_TRAP);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 18, 0.3, 0.4, 0.3, 0.2);
			}
		});
		// a cage of arcs snapping up out of the ground round it
		for (int i = 0; i < 5; i++) {
			double a = Math.PI * 2 * i / 5 + 0.3;
			Vec3 foot = c.add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2);
			IronManComicAccess.drawBeam(p, foot, c.add(0, 2.2, 0), EraOneSneakC.BEAM_TRAP);
		}
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.8, 0.3, 0.8, 0.3);
		sl.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 10, 0.3, 0.1, 0.3, 0.02);
		IronManSounds.playAt(sl, c.x, c.y, c.z, IronManSounds.REPULSOR_ZAP, 1.2f, 0.7f);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.4f, 1.5f);
		return n[0];
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
