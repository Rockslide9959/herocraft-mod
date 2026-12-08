package com.projecthero.mod.space.mars.fighters;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.space.mars.api.TrialHazards;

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

/**
 * v0.18.2 Mars, match 5: Gorehorn, a horned beast the size of a house. Its hide turns more than half of every blow; get it to charge
 * into a pillar and it lies there stunned and soft.
 */
public class GorehornEntity extends GiantFighter {
	static final float HIDE = 0.4f, SOFT = 1.5f;
	static final int STUN = 140;
	private static final double GIRTH = 3.2, HORNS = 5.6;
	private static final BodyRig RIG = new BodyRig("gorehorn", 8, new BodyRig.Group("body", 20), new BodyRig.Group("chest", 20), new BodyRig.Group("rump", 22), new BodyRig.Group("neck", 20),
			new BodyRig.Group("head jaw", 15), new BodyRig.Group("tail1 tail2", 14), new BodyRig.Group("arm_#", 20), new BodyRig.Group("fore_# hand_#", 14), new BodyRig.Group("thigh_#", 20),
			new BodyRig.Group("shin_# foot_#", 14));

	private int ready = 60, stunned;
	private final Set<Integer> hit = new HashSet<>();

	public GorehornEntity(EntityType<? extends GorehornEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(520, 17, 0.3, 0, 1);
	}

	@Override
	BodyRig rig() {
		return RIG;
	}

	@Override
	protected double[] trunk() {
		return new double[] { 1.2, 1.2, 3.6 };
	}

	@Override
	public String model() {
		return "gorehorn";
	}

	@Override
	protected String[] loops() {
		return new String[] { "idle", "walk", "charge", "stun" };
	}

	@Override
	protected String[] moves() {
		return new String[] { "!paw", "gore", "stomp", "tail", "!crash", "roar", "!death" };
	}

	public boolean stunned() {
		return in("stun") || in("crash") && stunned == STUN;
	}

	@Override
	protected void marchOn(Vec3 to) {
		rest("walk");
		stride(to, 0.22, 6, 0);
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		ready--;
		double d = flat(v.position()) - v.getBbWidth() / 2, a = ahead(v.position());
		if (ready <= 0) {
			if (d < 6 && a < -0.35) {
				play("tail");
				ready = 30;
				return;
			}
			if (d < 7.6 && a > 0.6) {
				play(random.nextInt(3) == 0 ? "stomp" : "gore");
				ready = 34;
				return;
			}
			if (d < 5) {
				play("stomp");
				ready = 40;
				return;
			}
			if (d > 11 || random.nextInt(50) == 0) {
				play("paw");
				ready = 60;
				return;
			}
		}
		rest("walk");
		// keeps its distance half the time, so that there is room to charge
		if (tickCount / 160 % 2 == 0 && d < 18) {
			Vec3 away = position().subtract(v.position()).multiply(1, 0, 1).normalize(), round = away.add(new Vec3(-away.z, 0, away.x).scale(0.8)).normalize();
			stride(position().add(round.scale(8)), 0.24, 4, GIRTH);
		} else {
			stride(v.position(), 0.2, 4, GIRTH);
		}
		if (tickCount % 9 == 0) {
			sound(SoundEvents.RAVAGER_STEP, 1.6f, 0.5f);
		}
	}

	@Override
	protected void idle(ServerLevel level) {
		rest("idle");
	}

	@Override
	protected boolean act(ServerLevel level) {
		if (!busy()) {
			return false;
		}
		t++;
		LivingEntity v = getTarget();
		switch (move) {
			case "paw" -> {
				if (v != null && t < 40) {
					face(v.position(), 4.5f);
				}
				if (t == 4 || t == 18 || t == 32) {
					sound(SoundEvents.RAVAGER_STEP, 2, 0.6f);
					dust(level, local(1.4, 0, 2), 20, 0.5, 0.3);
				}
				if (t == 10) {
					sound(SoundEvents.RAVAGER_ROAR, 2.5f, 0.6f);
				}
				if (t >= 44) {
					hit.clear();
					rest("charge");
					begin("charge");
				}
			}
			case "charge" -> charge(level, v);
			case "gore" -> {
				if (v != null && t < 7) {
					face(v.position(), 6);
				}
				if (t == 11) {
					sound(SoundEvents.RAVAGER_ATTACK, 2, 0.7f);
					blow(local(0, 1.8, 5.4), 2.8, 1, 0.9, 0.55);
				}
				over(34);
			}
			case "stomp" -> {
				if (t == 6) {
					sound(SoundEvents.RAVAGER_ROAR, 2, 0.8f);
				}
				if (t == 20) {
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5f);
					AllMightShockwave.shake(level, position(), 1.2f, 10);
					blow(local(0, 0.5, 2.5), 3, 1.1f, 0.6, 0.5);
					wave(local(0, 0, 2), 2.5, 18, 0.7f);
				}
				over(48);
			}
			case "tail" -> {
				if (t == 14) {
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4f);
					blow(local(0, 1.5, -5.5), 3.2, 0.9f, 1, 0.3);
				}
				over(34);
			}
			case "crash" -> {
				if (t >= 24) {
					rest("stun");
					begin("stun");
				}
			}
			case "stun" -> {
				if (t % 10 == 0) {
					far(level, ParticleTypes.CRIT, pose().spot("head").add(0, 2, 0), 8, 0.8, 0.2, 0.8, 0.1);
				}
				if (--stunned <= 0) {
					rest("idle");
					play("roar");
				}
			}
			case "roar" -> {
				if (t == 12) {
					sound(SoundEvents.RAVAGER_ROAR, 4, 0.5f);
				}
				over(50);
			}
			case "death" -> {
				if (t == 30) {
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.4f);
					dust(level, position(), 80, 3, 0.3);
				}
				if (t > 110) {
					far(level, ParticleTypes.POOF, position().add(0, 1.5, 0), 60, 2, 1, 2, 0.05);
					discard();
				}
			}
			default -> end();
		}
		return true;
	}

	private void over(int length) {
		if (t >= length) {
			rest("idle");
			end();
		}
	}

	/** Head down, straight on, hardly turning. A pillar ends it badly. */
	private void charge(ServerLevel level, LivingEntity v) {
		if (v != null && t < 60 && ahead(v.position()) > 0.5) {
			face(v.position(), 1.1f);
		}
		double speed = Math.min(0.95, 0.35 + t * 0.04);
		Vec3 horns = local(0, 1.5, HORNS);
		if (t % 4 == 0) {
			sound(SoundEvents.RAVAGER_STEP, 2, 0.7f);
			dust(level, position(), 12, 1.2, 0.2);
		}
		for (LivingEntity e : victims(getBoundingBox().inflate(6))) {
			if (!hit.contains(e.getId()) && (gap(e) < 1.8 || e.getBoundingBox().inflate(1.9).contains(horns)) && e.getY() < getY() + 5) {
				hit.add(e.getId());
				if (strike(e, 1.6f, 1.5, 0.7, facing().add(e.position().subtract(position()).normalize().scale(0.6)))) {
					sound(SoundEvents.RAVAGER_ATTACK, 2.5f, 0.6f);
				}
			}
		}
		if (match != null) {
			TrialHazards h = match.arena().hazards();
			int id = h.pillarAt(horns, 1);
			if (id >= 0) {
				h.breakPillar(id);
				sound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6f);
				sound(SoundEvents.RAVAGER_STUNNED, 3, 0.6f);
				AllMightShockwave.shake(level, position(), 2, 14);
				stunned = (int) (STUN / (match.arena().champion() ? 1.4 : 1));
				rest("stun");
				play("crash");
				match.arena().cheer(4);
				match.arena().roar();
				return;
			}
		}
		Vec3 step = facing().scale(speed), to = position().add(step);
		boolean edge = match != null && to.subtract(match.arena().centre().getBottomCenter()).horizontalDistance() > match.arena().floorRadius() - HORNS;
		if (edge || t > 110) {
			if (edge) {
				sound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8f);
				AllMightShockwave.shake(level, position(), 1.2f, 10);
				stunned = 26;
				rest("stun");
				play("crash");
			} else {
				rest("idle");
				end();
			}
			return;
		}
		setPos(to.x, floor(), to.z);
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		if (in("stun") || in("crash")) {
			return amount * SOFT;
		}
		if (random.nextInt(3) == 0) {
			sound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1, 0.6f);
		}
		return amount * HIDE;
	}

	@Override
	protected boolean untouchable() {
		return in("death");
	}

	@Override
	public void die(DamageSource source) {
		if (!in("death")) {
			super.die(source);
			play("death");
			sound(SoundEvents.RAVAGER_DEATH, 4, 0.5f);
		}
	}

	/** Dead, but its clip still runs. */
	@Override
	protected void tickDeath() {
		if (level() instanceof ServerLevel level) {
			if (!in("death")) {
				play("death");
			}
			act(level);
		}
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.RAVAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return null;
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}
}
