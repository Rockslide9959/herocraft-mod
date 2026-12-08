package com.projecthero.mod.space.mars.fighters;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * v0.18.2 Mars, match 4: four alien prisoners who fight as one. Urgh takes blows for whoever stands near him and calls you over,
 * Sylith shoots from the back, Omna mends whoever is hurt worst, Skarr vanishes and comes out behind you. The last one standing gives up
 * ({@link #surrender}). Off duty they sit in the prison's mess hall.
 */
public class PrisonerEntity extends Gladiator {
	public enum Who {
		BRUTE, ARCHER, HEALER, BLADE
	}

	/** Flag 0: gone from sight (Skarr). */
	public static final int HIDDEN = 0;
	private static final DustParticleOptions MEND = new DustParticleOptions(new Vector3f(0.35f, 1f, 0.75f), 1.2f);
	/** How near Urgh a friend has to be for him to take half of it. */
	static final double COVER = 5;

	private int ready = 40, special = 120;
	private boolean yielded;
	@Nullable
	private PrisonerEntity patient;

	public PrisonerEntity(EntityType<? extends PrisonerEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes(Who who) {
		return switch (who) {
			case BRUTE -> stats(170, 13, 0.25, 6, 0.8);
			case ARCHER -> stats(95, 10, 0.29, 2, 0.1);
			case HEALER -> stats(100, 6, 0.27, 2, 0.2);
			case BLADE -> stats(95, 10, 0.34, 2, 0.1);
		};
	}

	public Who who() {
		EntityType<?> t = getType();
		return t == MarsFighters.PRISONERS[0] ? Who.BRUTE : t == MarsFighters.PRISONERS[1] ? Who.ARCHER : t == MarsFighters.PRISONERS[2] ? Who.HEALER : Who.BLADE;
	}

	/** On one knee, done fighting. */
	void surrender() {
		yielded = true;
		flag(HIDDEN, false);
		play("kneel");
		sound(SoundEvents.VILLAGER_NO, 1.5f, 0.6f);
	}

	boolean yielded() {
		return yielded;
	}

	@Nullable
	private PrisonerEntity friend(Who who) {
		if (match != null) {
			for (TrialMob m : match.mobs) {
				if (m instanceof PrisonerEntity p && p.who() == who && p.isAlive() && p != this) {
					return p;
				}
			}
		}
		return null;
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		ready--;
		special--;
		double gap = gap(v);
		switch (who()) {
			case BRUTE -> {
				if (special <= 0 && gap > 4 && gap < 20) {
					play("taunt");
					special = 240;
				} else if (ready <= 0 && gap < 3.4 && above(v) < 1.5) {
					play("flail");
					ready = 46;
				} else {
					// stays between you and the others
					PrisonerEntity f = friend(Who.HEALER);
					Vec3 to = gap > 9 && f != null && f.gap(v) < 26 ? f.position().lerp(v.position(), 0.5) : v.position();
					near(to, v, 1.1, gap, 2);
				}
			}
			case ARCHER -> {
				PrisonerEntity wall = friend(Who.BRUTE);
				if (ready <= 0 && hasLineOfSight(v) && gap < 40) {
					play("shoot");
					ready = 44 + random.nextInt(20);
				} else if (gap < 7) {
					Vec3 away = position().subtract(v.position()).multiply(1, 0, 1).normalize();
					go(inside(position().add(away.scale(7)).add(new Vec3(-away.z, 0, away.x).scale(3))), 1.15);
				} else if (gap > 20 || wall != null && distanceTo(wall) > 14) {
					go(wall != null ? wall.position().add(wall.position().subtract(v.position()).multiply(1, 0, 1).normalize().scale(7)) : v.position(), 1);
				} else {
					halt();
					face(v.position(), 12);
				}
			}
			case HEALER -> {
				patient = worst();
				if (gap < 2.8 && special <= 0) {
					play("burst");
					special = 130;
				} else if (patient != null && distanceTo(patient) < 9) {
					halt();
					play("mend");
				} else if (patient != null) {
					go(patient.position(), 1.2);
				} else if (gap > 18) {
					go(v.position(), 1);
				} else if (gap < 6) {
					PrisonerEntity b = friend(Who.BRUTE);
					Vec3 away = position().subtract(v.position()).multiply(1, 0, 1).normalize();
					go(inside(b != null ? b.position().add(b.position().subtract(v.position()).multiply(1, 0, 1).normalize().scale(4)) : position().add(away.scale(6))), 1.15);
				} else {
					halt();
					face(v.position(), 10);
				}
			}
			case BLADE -> {
				if (special <= 0 && gap < 16) {
					play("vanish");
					special = 170;
				} else if (ready <= 0 && gap < 2.2 && above(v) < 1) {
					play("combo");
					ready = 50;
				} else if (ready > 25 && gap < 5) {
					// steps away after a combo
					Vec3 away = position().subtract(v.position()).multiply(1, 0, 1).normalize();
					go(inside(position().add(away.scale(4)).add(new Vec3(-away.z, 0, away.x).scale(getId() % 2 == 0 ? 4 : -4))), 1.1);
				} else {
					near(v.position(), v, 1.15, gap, 1.2);
				}
			}
		}
	}

	private void near(Vec3 to, LivingEntity v, double speed, double gap, double stop) {
		if (gap > stop) {
			go(to, speed);
		} else {
			halt();
		}
		getLookControl().setLookAt(v);
	}

	private Vec3 inside(Vec3 p) {
		if (match == null) {
			return p;
		}
		Vec3 c = match.arena().centre().getBottomCenter(), d = p.subtract(c).multiply(1, 0, 1);
		double edge = match.arena().floorRadius() - 5;
		return d.length() > edge ? c.add(d.normalize().scale(edge)) : p;
	}

	/** The friend (or herself) most in need. */
	@Nullable
	private PrisonerEntity worst() {
		PrisonerEntity out = null;
		float least = 0.8f;
		if (match != null) {
			for (TrialMob m : match.mobs) {
				if (m instanceof PrisonerEntity p && p.isAlive() && p.getHealth() / p.getMaxHealth() < least) {
					least = p.getHealth() / p.getMaxHealth();
					out = p;
				}
			}
		}
		return out;
	}

	@Override
	protected void during(ServerLevel level, String clip, int t) {
		switch (clip) {
			case "kneel" -> halt();
			case "mend" -> {
				halt();
				LivingEntity v = getTarget();
				if (patient == null || !patient.isAlive() || patient.getHealth() >= patient.getMaxHealth() || distanceTo(patient) > 12 || t > 70 || v != null && gap(v) < 2.8 && special <= 0) {
					stop();
					ready = 30;
					return;
				}
				if (patient != this) {
					face(patient.position(), 15);
				}
				if (t % 10 == 0) {
					patient.heal(patient.getMaxHealth() * 0.02f);
					sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.2f);
				}
				Vec3 a = getEyePosition(), b = patient.getBoundingBox().getCenter();
				for (int i = 0; i < 10; i++) {
					far(level, MEND, a.lerp(b, random.nextDouble()), 1, 0.05, 0.05, 0.05, 0);
				}
			}
			case "vanish" -> {
				if (t == 1) {
					sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.2f);
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected void strike(ServerLevel level, String clip, int hit) {
		LivingEntity v = getTarget();
		switch (clip) {
			case "flail" -> {
				sound(SoundEvents.CHAIN_BREAK, 1.2f, 0.6f);
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				swing(3.6, hit == 0 ? 0.1 : -0.3, 1, 0.7, 0.2);
			}
			case "taunt" -> {
				sound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.1f);
				// hauled a few steps toward him
				for (LivingEntity e : victims(getBoundingBox().inflate(14, 4, 14))) {
					shove(e, position().subtract(e.position()), 0.9, 0.2);
				}
			}
			case "shoot" -> {
				if (v != null) {
					face(v.position(), 60);
					GladiatorShot.arrow(this, v, 1, 0);
					if (getHealth() < getMaxHealth() / 2) {
						GladiatorShot.arrow(this, v, 1, 0.12);
						GladiatorShot.arrow(this, v, 1, -0.12);
					}
				}
			}
			case "burst" -> {
				sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.6f);
				far(level, MEND, position().add(0, 0.5, 0), 60, 1.6, 0.4, 1.6, 0);
				swing(4, -1, 1, 1.4, 0.35);
			}
			case "combo" -> {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.3f);
				shove(this, facing(), 0.35, 0);
				for (LivingEntity e : swing(2.1, 0.4, hit == 2 ? 1.1f : 0.6f, hit == 2 ? 0.5 : 0.1, 0.05)) {
					e.invulnerableTime = Math.min(e.invulnerableTime, 12);
				}
			}
			case "vanish" -> {
				far(level, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 24, 0.4, 0.7, 0.4, 0.02);
				flag(HIDDEN, true);
				special = 170;
			}
			default -> {
			}
		}
	}

	@Override
	protected void after(String clip) {
		if (clip.equals("vanish")) {
			loop("drive"); // unseen; only marks that he is busy
		}
	}

	@Override
	protected boolean act(ServerLevel level) {
		if (!flag(HIDDEN) || playing("vanish")) {
			return super.act(level);
		}
		// Skarr out of sight: a trickle of smoke going round to your back, then he's there
		t++;
		LivingEntity v = getTarget();
		far(level, ParticleTypes.SMOKE, position().add(0, 0.2, 0), 1, 0.15, 0.05, 0.15, 0.01);
		if (v == null) {
			flag(HIDDEN, false);
			stop();
			return true;
		}
		Vec3 back = inside(v.position().subtract(Vec3.directionFromRotation(0, v.getYRot()).scale(1.4 + v.getBbWidth() / 2)));
		go(new Vec3(back.x, getY(), back.z), 1.5);
		if (t > 30 && flat(back) < 1 || t > 80) {
			flag(HIDDEN, false);
			face(v.position(), 360);
			far(level, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 16, 0.3, 0.6, 0.3, 0.02);
			sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 0.8f);
			if (gap(v) < 3) {
				play("combo");
			} else {
				stop();
			}
			ready = 50;
		}
		return true;
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		if (yielded) {
			return 0;
		}
		if (flag(HIDDEN)) {
			return amount * 0.3f;
		}
		PrisonerEntity b = who() == Who.BRUTE ? null : friend(Who.BRUTE);
		if (b != null && !b.yielded && b.distanceTo(this) < COVER && source.getEntity() != null) {
			sound(SoundEvents.SHIELD_BLOCK, 0.8f, 0.6f);
			if (level() instanceof ServerLevel s) {
				Vec3 x = b.getBoundingBox().getCenter(), y = getBoundingBox().getCenter();
				for (int i = 0; i < 8; i++) {
					far(s, ParticleTypes.CRIT, x.lerp(y, i / 8.0), 1, 0, 0, 0, 0);
				}
			}
			return amount * 0.5f;
		}
		return amount;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (who()) {
			case BRUTE -> SoundEvents.PIGLIN_BRUTE_HURT;
			case ARCHER -> SoundEvents.WITCH_HURT;
			case HEALER -> SoundEvents.WANDERING_TRADER_HURT;
			case BLADE -> SoundEvents.ILLUSIONER_HURT;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return switch (who()) {
			case BRUTE -> SoundEvents.PIGLIN_BRUTE_DEATH;
			case ARCHER -> SoundEvents.WITCH_DEATH;
			case HEALER -> SoundEvents.WANDERING_TRADER_DEATH;
			case BLADE -> SoundEvents.ILLUSIONER_DEATH;
		};
	}
}
