package com.projecthero.mod.prison.boss;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison mini-boss #2, the Security Wing's generator hall: <b>Livewire</b> -- a power-line worker who became
 * a living current; the prison kept her on rubber floors. Player model x1.1. Immune to lightning (the floors, her own
 * Grid Surge).
 * <ul>
 * <li><b>Arc Bolt</b> -- 0.7 s spark-up, then an instant arc to the target (needs sight, 20 blocks) that jumps to one
 * more victim within 5: 7 + Slowness.</li>
 * <li><b>Overcharge Field</b> -- 1.25 s yellow ring (6 blocks), then three pulses: 5 + a shove each.</li>
 * <li><b>Static Dash</b> -- blinks behind the target in a burst of sparks and hits for 6.</li>
 * <li>Phase 2 (<b>Overload</b>): <b>Grid Surge</b> -- 6 marked spots round the players, 1.5 s, then (visual) lightning: 9
 * each.</li>
 * </ul>
 */
public class LivewireBoss extends PrisonBoss {
	public static final byte ACTION_ARC = 1;
	public static final byte ACTION_FIELD = 2;
	public static final byte ACTION_DASH = 3;
	public static final byte ACTION_SURGE = 4;
	public static final int ARC_WINDUP = 14;
	public static final int FIELD_WINDUP = 25;
	public static final double FIELD_RADIUS = 6.0;
	public static final int SURGE_WINDUP = 30;
	private static final int YELLOW = 0xFFE14A;

	private int arcCd = 30;
	private int fieldCd = 80;
	private int dashCd = 100;
	private int surgeCd = 40;
	private final List<Vec3> surge = new ArrayList<>();

	public LivewireBoss(EntityType<? extends LivewireBoss> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 260.0).add(Attributes.ARMOR, 6.0).add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
				.add(Attributes.SCALE, 1.1);
	}

	@Override
	protected float incoming(DamageSource source, float amount) {
		return source.is(net.minecraft.tags.DamageTypeTags.IS_LIGHTNING) ? 0f : amount;
	}

	@Override
	public void thunderHit(ServerLevel level, LightningBolt bolt) {
		// she drinks it
	}

	@Override
	protected void tickCooldowns() {
		arcCd--;
		fieldCd--;
		dashCd--;
		surgeCd--;
	}

	@Override
	protected byte chooseMove(ServerLevel level, LivingEntity target, double distance) {
		if (phase2 && surgeCd <= 0 && distance < 18) {
			return ACTION_SURGE;
		}
		if (fieldCd <= 0 && distance < FIELD_RADIUS) {
			return ACTION_FIELD;
		}
		if (dashCd <= 0 && distance > 7 && distance < 20) {
			return ACTION_DASH;
		}
		if (arcCd <= 0 && distance < 20 && hasLineOfSight(target)) {
			return ACTION_ARC;
		}
		return ACTION_NONE;
	}

	@Override
	protected void onStart(byte action) {
		switch (action) {
			case ACTION_ARC -> arcCd = 50;
			case ACTION_FIELD -> {
				fieldCd = 180;
				playSound(SoundEvents.BEACON_POWER_SELECT, 1.5f, 1.8f);
			}
			case ACTION_DASH -> dashCd = 140;
			case ACTION_SURGE -> {
				surgeCd = 160;
				surge.clear();
				List<LivingEntity> near = victimsNear(position(), 18);
				for (int i = 0; i < 6; i++) {
					Vec3 base = near.isEmpty() ? position() : near.get(i % near.size()).position();
					double a = getRandom().nextDouble() * Math.PI * 2;
					double r = i < near.size() ? 0 : 1.5 + getRandom().nextDouble() * 3;
					surge.add(base.add(Math.cos(a) * r, 0, Math.sin(a) * r));
				}
				playSound(SoundEvents.TRIDENT_THUNDER.value(), 1.0f, 1.6f);
			}
			default -> {
			}
		}
	}

	@Override
	protected void tickMove(ServerLevel level, byte action, int t) {
		switch (action) {
			case ACTION_ARC -> {
				if (t < ARC_WINDUP) {
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.6, getZ(), 3, 0.4, 0.4, 0.4, 0.1);
				} else if (t == ARC_WINDUP) {
					LivingEntity first = getTarget();
					if (first != null && first.isAlive() && distanceTo(first) < 22 && hasLineOfSight(first)) {
						zap(level, getEyePosition(), first);
						for (LivingEntity e : victimsNear(first.position(), 5)) {
							if (e != first) {
								zap(level, first.getEyePosition(), e);
								break;
							}
						}
					}
				} else if (t > ARC_WINDUP + 6) {
					end();
				}
			}
			case ACTION_FIELD -> {
				if (t < FIELD_WINDUP) {
					ring(level, position(), FIELD_RADIUS, YELLOW, 32);
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 4, 0.6, 0.6, 0.6, 0.2);
				} else if ((t - FIELD_WINDUP) % 10 == 0 && t <= FIELD_WINDUP + 20) {
					level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.4f, 2.0f);
					for (int i = 0; i < 3; i++) {
						ring(level, position().add(0, 0.3 + i * 0.5, 0), FIELD_RADIUS * (0.4 + i * 0.3), YELLOW, 28);
					}
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 40, FIELD_RADIUS * 0.5, 0.6, FIELD_RADIUS * 0.5, 0.3);
					for (LivingEntity e : victimsNear(position(), FIELD_RADIUS)) {
						strike(e, 5f, position(), 0.6, 0.2);
					}
				} else if (t > FIELD_WINDUP + 24) {
					end();
				}
			}
			case ACTION_DASH -> {
				if (t == 4) {
					LivingEntity tg = getTarget();
					if (tg != null && tg.isAlive()) {
						Vec3 look = tg.getLookAngle().multiply(1, 0, 1);
						look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
						Vec3 to = tg.position().subtract(look.scale(2.5));
						level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.3);
						if (randomTeleport(to.x, to.y, to.z, false)) {
							level.playSound(null, blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.HOSTILE, 1f, 1.8f);
							level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.3);
							getLookControl().setLookAt(tg);
						}
					}
				} else if (t == 8) {
					LivingEntity tg = getTarget();
					if (tg != null && tg.isAlive() && distanceTo(tg) < 3.5) {
						strike(tg, 6f, position(), 0.5, 0.1);
					}
				} else if (t > 12) {
					end();
				}
			}
			case ACTION_SURGE -> {
				if (t < SURGE_WINDUP) {
					for (Vec3 c : surge) {
						ring(level, c, 1.6, YELLOW, 14);
						if (t % 4 == 0) {
							level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 0.2, c.z, 3, 0.4, 0.1, 0.4, 0.1);
						}
					}
				} else if (t == SURGE_WINDUP) {
					for (Vec3 c : surge) {
						LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
						if (bolt != null) {
							bolt.moveTo(c.x, c.y, c.z);
							bolt.setVisualOnly(true);
							level.addFreshEntity(bolt);
						}
						for (LivingEntity e : victimsNear(c, 1.6)) {
							e.hurt(damageSources().mobAttack(this), 9f);
							e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
						}
					}
				} else if (t > SURGE_WINDUP + 8) {
					end();
				}
			}
			default -> end();
		}
	}

	/** An instant arc from {@code from} to {@code e}: sparks along the line, 7 + Slowness. */
	private void zap(ServerLevel level, Vec3 from, LivingEntity e) {
		Vec3 to = e.getBoundingBox().getCenter();
		Vec3 d = to.subtract(from);
		int steps = (int) Math.max(4, d.length() * 3);
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.add(d.scale((double) i / steps));
			double j = (i % 2 == 0 ? 0.15 : -0.15);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x + j, p.y + (getRandom().nextDouble() - 0.5) * 0.3, p.z - j, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLASH, to.x, to.y, to.z, 1, 0, 0, 0, 0);
		level.playSound(null, BlockPos.containing(to), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.4f, 2.0f);
		e.hurt(damageSources().mobAttack(this), 7f);
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
	}

	@Override
	protected void ambient(ServerLevel level) {
		if (tickCount % 6 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.8, getZ(), 1, 0.3, 0.4, 0.3, 0.05);
		}
	}

	@Override
	protected void onPhase2(ServerLevel level) {
		surgeCd = 0;
		level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.5f, 1.2f);
	}
}
