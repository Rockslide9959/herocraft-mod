package com.projecthero.mod.ironman.endosym;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII, Silver Double: a second body out of the suit's metal that fights beside its owner. It flows from enemy to enemy, stands up and strikes with
 * its tendrils. Nothing can hurt it; it runs back when its time is up, or when its owner has no metal left for it.
 */
public class EndoSymDouble extends EndoSymEntity {
	private static final double SEES = 18.0, REACH = 4.5;
	private static final int STRIKE_EVERY = 12, RISE = 8;
	private int left, struck = -99;
	private float damage;

	public EndoSymDouble(EntityType<? extends EndoSymDouble> type, Level level) {
		super(type, level);
	}

	public static EndoSymDouble spawn(ServerPlayer p, Vec3 at, int ticks, float damage) {
		EndoSymDouble e = new EndoSymDouble(IronManEntityTypes.ENDO_SYM_DOUBLE, p.serverLevel());
		e.owner = p.getUUID();
		e.left = ticks;
		e.damage = damage;
		e.getEntityData().set(OWNER, p.getId());
		e.moveTo(at.x, at.y, at.z, p.getYRot(), 0f);
		e.state(FORM, 16);
		p.serverLevel().addFreshEntity(e);
		return e;
	}

	/** It runs into the ground. */
	public void melt() {
		((ServerLevel) level()).playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_CRAWL_A, SoundSource.PLAYERS, 0.8f, 0.8f);
		discard();
	}

	@Override
	public void tick() {
		if (level().isClientSide()) {
			super.tick();
			return;
		}
		baseTick();
		ServerPlayer p = owner();
		if (p == null || --left <= 0) {
			melt();
			return;
		}
		int age = tickCount - since;
		if (state() == FORM) {
			if (age >= span()) {
				state(STAND, 0);
			}
			return;
		}
		if (targetEntityId() >= 0 && tickCount - struck > STRIKE_TICKS) {
			getEntityData().set(TARGET, -1);
		}
		LivingEntity t = nearest(p);
		Vec3 to = t != null ? beside(t) : distanceTo(p) > 7 ? beside(p) : null;
		if (state() == STAND) {
			if (t != null && distanceTo(t) < REACH + t.getBbWidth()) {
				if (tickCount - struck >= STRIKE_EVERY) {
					struck = tickCount;
					getEntityData().set(TARGET, t.getId());
					setYRot((float) Math.toDegrees(Math.atan2(-(t.getX() - getX()), t.getZ() - getZ())));
					EraOneMk34Access.hit(p, t, damage);
					level().playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_CRAWL_B, SoundSource.PLAYERS, 0.7f, 1.0f);
				}
			} else if (to != null && age > 6) {
				state(FLY, 0);
			}
			return;
		}
		if (to == null || position().distanceTo(to) < 1.0 || age > 60) {
			Vec3 at = EraOneMk34Access.groundAt(p, position().add(0, 0.6, 0));
			setPos(at.x, at.y, at.z);
			state(FORM, RISE);
			return;
		}
		Vec3 d = to.subtract(position());
		Vec3 next = position().add(d.normalize().scale(Math.min(d.length(), 0.95)));
		setPos(next.x, next.y, next.z);
	}

	private Vec3 beside(LivingEntity e) {
		Vec3 away = position().subtract(e.position()).multiply(1, 0, 1);
		away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
		return e.position().add(away.scale(1.4 + e.getBbWidth() * 0.5));
	}

	private LivingEntity nearest(ServerPlayer p) {
		LivingEntity best = null;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SEES), e -> e.isAlive() && HeroTargets.isHostile(p, e))) {
			if (best == null || distanceToSqr(e) < distanceToSqr(best)) {
				best = e;
			}
		}
		return best;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}
}
