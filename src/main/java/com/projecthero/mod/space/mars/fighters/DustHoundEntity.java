package com.projecthero.mod.space.mars.fighters;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars, match 1: hunts in a pack. They circle just out of reach and come in one or two at a time, but a hound behind you doesn't
 * wait its turn. The Alpha is bigger and howls for more.
 */
public class DustHoundEntity extends TrialBeast {
	private int ready = 20, side = 1, howls;
	private boolean alpha, struck;

	public DustHoundEntity(EntityType<? extends DustHoundEntity> type, Level level) {
		super(type, level);
		side = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(22, 5, 0.34, 0, 0);
	}

	void alpha() {
		alpha = true;
		getAttribute(Attributes.SCALE).setBaseValue(1.45);
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
		double up = 2.8;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttribute(Attributes.MAX_HEALTH).getBaseValue() * up);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 1.4);
		setHealth(getMaxHealth());
		ready = 100;
	}

	@Override
	public String model() {
		return "dust_hound";
	}

	@Override
	protected String[] loops() {
		return new String[] { "idle", "walk", "run", "leap" };
	}

	@Override
	protected String[] moves() {
		return new String[] { "bite", "!crouch", "howl" };
	}

	@Override
	protected String shown(float speed) {
		return resting().equals("leap") ? "leap" : speed > 0.55f ? "run" : speed > 0.06f ? "walk" : "idle";
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		double gap = gap(v);
		ready--;
		if (alpha && match != null && howls < 2 && getHealth() < getMaxHealth() * (howls == 0 ? 0.75f : 0.35f)) {
			howls++;
			play("howl");
			return;
		}
		Vec3 look = Vec3.directionFromRotation(0, v.getYRot());
		boolean behind = look.dot(position().subtract(v.position()).multiply(1, 0, 1).normalize()) < -0.2;
		boolean mine = match == null || behind || match.turn(this, v, 1 + (match.arena().champion() ? 1 : 0) + (v.getBbHeight() > 4 ? 3 : 0));
		if (ready <= 0 && mine && onGround()) {
			if (gap < 1.4 && above(v) < 1) {
				struck = false;
				play("bite");
				ready = 24 + random.nextInt(16);
				return;
			}
			if (gap < 8 && gap > 2.5 && above(v) < 3) {
				struck = false;
				play("crouch");
				ready = 40 + random.nextInt(30);
				return;
			}
		}
		if (mine && ready < 10 || gap > 12) {
			go(v.position(), 1.25);
			return;
		}
		// round and round, just out of reach
		if (random.nextInt(90) == 0) {
			side = -side;
		}
		Vec3 off = position().subtract(v.position()).multiply(1, 0, 1);
		double a = Math.atan2(off.z, off.x) + side * 0.5, r = 5.5 + v.getBbWidth() / 2 + getId() % 3;
		go(new Vec3(v.getX() + Math.cos(a) * r, getY(), v.getZ() + Math.sin(a) * r), 0.95);
		getLookControl().setLookAt(v);
	}

	@Override
	protected boolean act(ServerLevel level) {
		if (!busy()) {
			return false;
		}
		t++;
		LivingEntity v = getTarget();
		switch (move) {
			case "bite" -> {
				halt();
				if (v != null && t < 4) {
					face(v.position(), 20);
				}
				if (t == 6) {
					sound(SoundEvents.WOLF_GROWL, 1, 0.7f);
					swing(1.8, 0.5, 1, 0.3, 0.1);
				}
				if (t >= 14) {
					end();
				}
			}
			case "crouch" -> {
				halt();
				if (v == null) {
					end();
				} else if (t < 8) {
					face(v.position(), 20);
				} else if (t == 10) {
					rest("leap");
					begin("leap");
					sound(SoundEvents.WOLF_GROWL, 1.2f, 0.9f);
					leap(position().add(v.position().subtract(position()).multiply(1.15, 1, 1.15)), Mth.clamp((int) (gap(v) * 1.6 / Math.sqrt(gravity())), 9, 26));
				}
			}
			case "leap" -> {
				if (!struck) {
					for (LivingEntity e : victims(getBoundingBox().inflate(0.35))) {
						if (strike(e, 1.3f, 0.55, 0.2)) {
							struck = true;
							sound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.8f);
						}
					}
				}
				if (t > 4 && onGround() || t > 50) {
					rest("idle");
					end();
				}
			}
			case "howl" -> {
				halt();
				if (t == 6) {
					sound(SoundEvents.WOLF_HOWL, 4, 0.6f);
				}
				if (t == 30 && match instanceof Matches.Hounds h) {
					h.howled();
				}
				if (t >= 44) {
					end();
				}
			}
			default -> end();
		}
		return true;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.WOLF_GROWL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.WOLF_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WOLF_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return alpha ? 0.5f : 0.7f + random.nextFloat() * 0.15f;
	}
}
