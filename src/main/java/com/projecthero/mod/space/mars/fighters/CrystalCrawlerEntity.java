package com.projecthero.mod.space.mars.fighters;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars, match 3: the shell turns most of a blow. It rears up (belly showing) and slams a line of spikes out of the floor; a
 * crawler that another's spikes catch, or that takes one huge hit, lands on its back and is soft.
 */
public class CrystalCrawlerEntity extends TrialBeast {
	static final float SHELL = 0.35f, SOFT = 2;
	static final int FLIPPED = 90;
	/** One blow this hard turns it over. */
	private static final float HEAVY = 20;

	private int ready = 30, snap;

	public CrystalCrawlerEntity(EntityType<? extends CrystalCrawlerEntity> type, Level level) {
		super(type, level);
		ready += random.nextInt(50);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(45, 9, 0.24, 2, 0.8);
	}

	@Override
	public String model() {
		return "crystal_crawler";
	}

	@Override
	protected String[] loops() {
		return new String[] { "idle", "walk", "flip" };
	}

	@Override
	protected String[] moves() {
		return new String[] { "snap", "slam" };
	}

	@Override
	protected String shown(float speed) {
		return resting().equals("flip") ? "flip" : speed > 0.05f ? "walk" : "idle";
	}

	public boolean flipped() {
		return resting().equals("flip");
	}

	/** On its back. */
	public void flip() {
		if (flipped() || !isAlive()) {
			return;
		}
		rest("flip");
		begin("flip");
		halt();
		setDeltaMovement(0, up(0.35), 0);
		sound(SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6f);
		sound(SoundEvents.SPIDER_HURT, 1.6f, 0.6f);
		if (match != null) {
			match.arena().cheer(1);
		}
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		double gap = gap(v);
		ready--;
		snap--;
		if (gap < 1.7 && above(v) < 1 && snap <= 0) {
			play("snap");
			snap = 30;
		} else if (ready <= 0 && gap > 2 && gap < 14 && onGround()) {
			play("slam");
			ready = 90 + random.nextInt(50);
		} else {
			go(v.position(), 1);
			getLookControl().setLookAt(v);
		}
	}

	@Override
	protected boolean act(ServerLevel level) {
		if (!busy()) {
			return false;
		}
		t++;
		halt();
		LivingEntity v = getTarget();
		switch (move) {
			case "snap" -> {
				if (v != null && t < 5) {
					face(v.position(), 14);
				}
				if (t == 8) {
					sound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.6f);
					swing(2, 0.4, 1, 0.35, 0.1);
				}
				if (t >= 18) {
					end();
				}
			}
			case "slam" -> {
				if (v != null && t < 22) {
					face(v.position(), 8);
				}
				if (t == 4) {
					sound(SoundEvents.SPIDER_AMBIENT, 1.6f, 0.5f);
				}
				if (t == 28) {
					sound(SoundEvents.DEEPSLATE_BREAK, 2, 0.5f);
					dust(level, local(0, 0, 1.2), 20, 0.8, 0.2);
					if (match instanceof Matches.Crawlers c) {
						c.line(this);
					} else {
						swing(3.5, 0.3, 1.2f, 0.4, 0.4);
					}
				}
				if (t >= 46) {
					end();
				}
			}
			case "flip" -> {
				if (t % 8 == 0) {
					far(level, ParticleTypes.CRIT, position().add(0, 0.9, 0), 4, 0.5, 0.2, 0.5, 0.1);
				}
				if (t >= FLIPPED) {
					rest("idle");
					end();
					setDeltaMovement(0, up(0.3), 0);
					ready = Math.max(ready, 40);
				}
			}
			default -> end();
		}
		return true;
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		if (flipped()) {
			return amount * SOFT;
		}
		if (in("slam") && t > 8 && t < 28) {
			return amount; // the belly
		}
		if (amount >= HEAVY && source.getEntity() != null && !source.is(DamageTypeTags.IS_FIRE)) {
			flip();
			return amount;
		}
		if (source.getEntity() != null) {
			sound(SoundEvents.AMETHYST_BLOCK_HIT, 1, 0.7f);
			if (level() instanceof ServerLevel s) {
				far(s, ParticleTypes.CRIT, position().add(0, 1.2, 0), 3, 0.4, 0.2, 0.4, 0.05);
			}
		}
		return amount * SHELL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SPIDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SPIDER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.55f;
	}

	/** Where its {@code i}th spike comes up. */
	Vec3 spike(int i) {
		return local(0, 0, 2.6 + i * 2.2);
	}
}
