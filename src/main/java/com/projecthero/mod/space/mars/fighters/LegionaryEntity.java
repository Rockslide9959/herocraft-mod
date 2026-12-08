package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * v0.18.2 Mars: the soldiers of Ares, recruit and guard (match 2, the chariots' crews, the prison's guards and the captors). In a
 * {@link Wall} recruits advance shield to shield behind their captain and little gets through from the front; with the captain dead
 * they fight alone, shields down.
 */
public class LegionaryEntity extends Gladiator {
	static final float SHIELDED = 0.15f;

	/** A line of shields and its captain. It turns slowly: go round it. */
	static final class Wall {
		final List<LegionaryEntity> line = new ArrayList<>();
		@Nullable
		LegionaryEntity captain;
		Vec3 at;
		float yaw;
		boolean broken;

		/** One tick: closes in on the nearest fighter, about 0.9 degrees a tick, at a run from afar and slower than a walk up close. */
		void tick(@Nullable LivingEntity v) {
			line.removeIf(l -> !l.isAlive());
			if (!broken && (captain == null || !captain.isAlive() || line.isEmpty())) {
				broken = true;
				for (LegionaryEntity l : line) {
					l.scatter();
				}
			}
			if (broken || v == null || line.stream().anyMatch(TrialMob::marching)) {
				return;
			}
			float want = (float) (Mth.atan2(v.getZ() - at.z, v.getX() - at.x) * Mth.RAD_TO_DEG) - 90;
			yaw = Mth.approachDegrees(yaw, want, 0.9f);
			double d = v.position().subtract(at).horizontalDistance() - v.getBbWidth() / 2;
			if (d > 1.9) {
				at = at.add(Vec3.directionFromRotation(0, yaw).scale(d > 24 ? 0.26 : d > 10 ? 0.15 : 0.085));
			}
		}

		Vec3 slot(LegionaryEntity e) {
			Vec3 f = Vec3.directionFromRotation(0, yaw), r = new Vec3(-f.z, 0, f.x);
			if (e == captain) {
				return at.subtract(f.scale(3.2));
			}
			return at.add(r.scale((line.indexOf(e) - (line.size() - 1) / 2.0) * 1.05));
		}
	}

	@Nullable
	Wall wall;
	private final boolean guard;
	private int ready = 20, wild;

	public LegionaryEntity(EntityType<? extends LegionaryEntity> type, Level level) {
		super(type, level);
		guard = type == MarsFighters.GUARD;
	}

	public static AttributeSupplier.Builder recruit() {
		return stats(34, 6, 0.27, 4, 0.3);
	}

	public static AttributeSupplier.Builder guard() {
		return stats(60, 8, 0.28, 6, 0.4);
	}

	void scatter() {
		if (playing("block")) {
			stop();
		}
		wild = 1;
		ready = 10 + random.nextInt(20);
		sound(SoundEvents.VINDICATOR_CELEBRATE, 1, 1.2f);
	}

	/** At the reins. */
	void drive() {
		if (clip() == null) {
			loop("drive");
		}
	}

	/** A spear from the back of a chariot. */
	void hurl(double reach) {
		LivingEntity v = getTarget();
		if (v != null && clip() == null && gap(v) < reach) {
			play("hurl");
		}
	}

	private boolean inLine() {
		return wall != null && !wall.broken;
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		if (isPassenger()) {
			return; // the chariots' match steers those
		}
		if (playing("drive")) {
			stop();
		}
		ready--;
		double gap = gap(v);
		if (inLine()) {
			Vec3 s = wall.slot(this);
			if (flat(s) > 0.25) {
				go(s, flat(s) > 2.5 ? 1.25 : flat(s) > 0.8 ? 1 : 0.75);
			} else {
				halt();
			}
			if (this != wall.captain) {
				loop("block");
				if (ready <= 0 && gap < 2.6 && above(v) < 1 && ahead(v.position()) > 0.5) {
					play("thrust");
					ready = 30 + random.nextInt(30);
				}
			} else if (ready <= 0 && gap < 2.4 && above(v) < 1) {
				play(random.nextBoolean() ? "sweep" : "slam");
				ready = 40;
			} else if (ready <= 0 && random.nextInt(60) == 0) {
				play("cheer");
				ready = 60;
			}
			face(this == wall.captain ? v.position() : position().add(Vec3.directionFromRotation(0, wall.yaw)), 8);
			return;
		}
		if (ready <= 0 && above(v) < 1 && (match == null || match.turn(this, v, 2))) {
			if (guard && gap < 2.6) {
				play(random.nextInt(3) == 0 ? "slam" : "sweep");
				ready = 30 + random.nextInt(20);
				return;
			}
			if (!guard && gap < 2.4) {
				play(random.nextInt(3) == 0 ? "bash" : "thrust");
				ready = 22 + random.nextInt(20);
				return;
			}
			if (!guard && gap > 7 && gap < 18 && random.nextInt(40) == 0 && hasLineOfSight(v)) {
				play("hurl");
				ready = 60;
				return;
			}
		}
		if (gap > 1.6) {
			go(v.position(), wild > 0 ? 1.25 : 1.1);
		} else {
			halt();
		}
		getLookControl().setLookAt(v);
	}

	@Override
	protected boolean walksDuring(String clip) {
		return super.walksDuring(clip) || clip.equals("drive");
	}

	@Override
	protected void idle(ServerLevel level) {
		if (playing("block")) {
			stop();
		}
		super.idle(level);
	}

	@Override
	protected void strike(ServerLevel level, String clip, int hit) {
		switch (clip) {
			case "thrust" -> {
				sound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.1f);
				swing(2.9, 0.8, 1, 0.3, 0.1);
			}
			case "bash" -> {
				sound(SoundEvents.SHIELD_BLOCK, 1, 0.7f);
				swing(1.9, 0.5, 0.6f, 0.9, 0.25);
			}
			case "hurl" -> {
				LivingEntity v = getTarget();
				if (v != null) {
					GladiatorShot.spear(this, v, 1);
				}
			}
			case "sweep" -> {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
				swing(2.9, -0.1, 1, 0.5, 0.15);
			}
			case "slam" -> {
				sound(SoundEvents.MACE_SMASH_GROUND, 1, 0.8f);
				dust(level, local(0, 0, 1.8), 16, 0.6, 0.2);
				swing(2.6, 0.6, 1.5f, 0.4, 0.4);
			}
			case "cheer" -> sound(SoundEvents.VINDICATOR_CELEBRATE, 1.5f, 0.6f);
			default -> {
			}
		}
	}

	/** The captors' net-throw: the kidnapping calls it through the swing it makes. */
	@Override
	public void swing(net.minecraft.world.InteractionHand hand) {
		if (match == null && !busy() && !level().isClientSide) {
			play("net");
		}
		super.swing(hand);
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		Vec3 from = source.getSourcePosition();
		if (inLine() && this != wall.captain && from != null && !source.is(DamageTypeTags.BYPASSES_SHIELD) && ahead(from) > 0.25 && from.y - getY() < 4) {
			sound(SoundEvents.SHIELD_BLOCK, 1, 0.8f + random.nextFloat() * 0.3f);
			if (level() instanceof ServerLevel s) {
				far(s, ParticleTypes.CRIT, local(0, 1.1, 0.7), 4, 0.2, 0.2, 0.2, 0.1);
			}
			return amount * SHIELDED;
		}
		return amount;
	}

	@Override
	public void knockback(double strength, double x, double z) {
		super.knockback(inLine() ? strength * 0.15 : strength, x, z);
	}
}
