package com.projecthero.mod.space.mars.fighters;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2 Mars, match 9: Phobos (two axes, slow and crushing) and Deimos (two blades, all leaps and spins). A twin who runs out of health
 * kneels ({@link #down}); if the other falls within ten seconds it is over, else the match brings them back
 * ({@link Matches.Twins}). The one left standing fights harder.
 */
public class TwinEntity extends Gladiator {
	/** Flag 0: down; 1: the other one is down. */
	public static final int DOWN = 0, ANGRY = 1;
	static final DustParticleOptions THREAD = new DustParticleOptions(new Vector3f(1f, 0.25f, 0.2f), 1.1f);

	private int ready = 40, special = 100;
	private boolean landed;
	/** Set by the match when both are down: from now on dying is dying. */
	boolean over;

	public TwinEntity(EntityType<? extends TwinEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder phobos() {
		return stats(300, 14, 0.27, 8, 0.8);
	}

	public static AttributeSupplier.Builder deimos() {
		return stats(300, 12, 0.33, 6, 0.4);
	}

	public boolean isPhobos() {
		return getType() == MarsFighters.PHOBOS;
	}

	boolean down() {
		return flag(DOWN);
	}

	void kneel() {
		flag(DOWN, true);
		flag(ANGRY, false);
		setHealth(1);
		play("kneel");
		setDeltaMovement(Vec3.ZERO);
		sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
	}

	void rise(float share) {
		flag(DOWN, false);
		setHealth(Math.max(1, getMaxHealth() * share));
		play("taunt");
		sound(SoundEvents.TOTEM_USE, 1.5f, 0.7f);
		ready = 30;
	}

	void anger(boolean on) {
		if (flag(ANGRY) != on) {
			flag(ANGRY, on);
			if (on) {
				sound(SoundEvents.RAVAGER_ROAR, 2, 1.3f);
			}
		}
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		int quick = flag(ANGRY) ? 2 : 1;
		ready -= quick;
		special -= quick;
		double gap = gap(v);
		if (isPhobos()) {
			if (special <= 0 && gap > 4 && gap < 14 && onGround()) {
				play("spring");
				special = 170;
				return;
			}
			if (ready <= 0 && gap < 2.8 && above(v) < 1.5) {
				play(random.nextInt(3) == 0 ? "slam" : "axes");
				ready = 34;
				return;
			}
		} else {
			if (special <= 0 && gap < 5 && above(v) < 1.5) {
				play("spin");
				special = 150;
				return;
			}
			if (special < 100 && gap > 5 && gap < 16 && onGround() && random.nextInt(12) == 0) {
				play("spring");
				special += 60;
				return;
			}
			if (ready <= 0 && gap < 2.2 && above(v) < 1.5) {
				play("combo");
				ready = 30;
				return;
			}
		}
		if (gap > 1.3) {
			go(v.position(), flag(ANGRY) ? 1.3 : 1.1);
		} else {
			halt();
		}
		getLookControl().setLookAt(v);
	}

	@Override
	protected void during(ServerLevel level, String clip, int t) {
		switch (clip) {
			case "kneel" -> halt();
			case "spin" -> {
				if (t > 6 && t < 24) {
					setYRot(getYRot() + 60);
					yBodyRot = yHeadRot = getYRot();
					LivingEntity v = getTarget();
					if (v != null) {
						Vec3 d = v.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.32);
						setDeltaMovement(d.x, getDeltaMovement().y, d.z);
					}
				}
			}
			case "spring" -> landed = false;
			default -> {
			}
		}
	}

	@Override
	protected boolean halts(String clip) {
		return !clip.equals("spin");
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide && !landed && onGround() && !playing("spring") && level() instanceof ServerLevel level) {
			landed = true;
			if (tickCount > 20 && !down()) {
				sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, isPhobos() ? 0.6f : 1);
				dust(level, position(), 30, 1.4, 0.25);
				double r = isPhobos() ? 3.6 : 2.4;
				for (LivingEntity e : victims(new AABB(position(), position()).inflate(r, 1, r))) {
					if (gap(e) < r) {
						strike(e, isPhobos() ? 1.4f : 1, 0.7, 0.4);
					}
				}
			}
		}
	}

	@Override
	protected void strike(ServerLevel level, String clip, int hit) {
		LivingEntity v = getTarget();
		switch (clip) {
			case "axes" -> {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.55f);
				shove(this, facing(), 0.5, 0);
				swing(2.9, 0.1, hit == 2 ? 1.4f : 0.9f, hit == 2 ? 0.9 : 0.25, hit == 2 ? 0.3 : 0.05);
			}
			case "slam" -> {
				sound(SoundEvents.MACE_SMASH_GROUND, 1.4f, 0.6f);
				dust(level, local(0, 0, 2), 24, 0.7, 0.25);
				swing(3, 0.5, 1.7f, 0.5, 0.45);
			}
			case "combo" -> {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.4f);
				shove(this, facing(), 0.4, 0);
				for (LivingEntity e : swing(2.2, 0.3, hit == 2 ? 1 : 0.6f, hit == 2 ? 0.5 : 0.1, 0.05)) {
					e.invulnerableTime = Math.min(e.invulnerableTime, 12);
				}
			}
			case "spin" -> {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 1);
				far(level, ParticleTypes.SWEEP_ATTACK, position().add(0, 1, 0), 3, 1.3, 0.1, 1.3, 0);
				swing(2.6, -1, 0.9f, 0.4, 0.1);
			}
			case "spring" -> {
				if (v != null) {
					sound(SoundEvents.BREEZE_JUMP, 1.2f, isPhobos() ? 0.6f : 1.1f);
					leap(v.position(), Mth.clamp((int) ((14 + gap(v) * 0.7) / Math.sqrt(gravity())), 14, 42));
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		return down() && !over ? 0 : amount;
	}

	/** In the match nobody dies on their own: they go down. */
	@Override
	public void die(DamageSource source) {
		if (match instanceof Matches.Twins && !over && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			kneel();
			return;
		}
		super.die(source);
	}
}
