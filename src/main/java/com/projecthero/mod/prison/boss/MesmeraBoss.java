package com.projecthero.mod.prison.boss;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.prison.PrisonEntities;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison mini-boss #3, the Warden's Office: <b>Mesmera</b> -- the mind-controller who talked the
 * Warden into opening every door. Player model.
 * <ul>
 * <li><b>Psychic Lance</b> -- 0.8 s, then a slow violet orb that drifts after the target (2 s): 7 + Nausea + Slowness.
 * Out-walk it or break line.</li>
 * <li><b>Mind Puppet</b> -- 1 s, then up to two nearby inmates / guards become her puppets (violet glow, faster, harder
 * hits). With nobody to take she makes a Mirror Image instead.</li>
 * <li><b>Mirror Images</b> -- two copies of her (one hit pops them; max 4 near) and she slips 6 blocks aside.</li>
 * <li>Phase 2 (<b>Mind Break</b>): <b>Mind Crush</b> -- a shrinking violet ring on every player within 16 (max 4),
 * 1.5 s: still inside it = 10 + Darkness + Nausea.</li>
 * </ul>
 * Her puppets are released when she falls.
 */
public class MesmeraBoss extends PrisonBoss {
	public static final byte ACTION_LANCE = 1;
	public static final byte ACTION_PUPPET = 2;
	public static final byte ACTION_MIRROR = 3;
	public static final byte ACTION_CRUSH = 4;
	public static final int LANCE_WINDUP = 16;
	public static final int LANCE_LIFE = 40;
	public static final int PUPPET_WINDUP = 20;
	public static final int MIRROR_WINDUP = 15;
	public static final int CRUSH_WINDUP = 30;
	public static final double CRUSH_RADIUS = 2.5;
	private static final int VIOLET = 0xC46BFF;

	private int lanceCd = 30;
	private int puppetCd = 60;
	private int mirrorCd = 120;
	private int crushCd = 40;
	private Vec3 orb;
	private final List<PrisonMob> chosen = new ArrayList<>();
	private final List<Vec3> marks = new ArrayList<>();

	public MesmeraBoss(EntityType<? extends MesmeraBoss> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PURPLE);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240.0).add(Attributes.ARMOR, 4.0).add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
	}

	@Override
	protected void tickCooldowns() {
		lanceCd--;
		puppetCd--;
		mirrorCd--;
		crushCd--;
	}

	@Override
	protected byte chooseMove(ServerLevel level, LivingEntity target, double distance) {
		if (phase2 && crushCd <= 0 && distance < 16) {
			return ACTION_CRUSH;
		}
		if (puppetCd <= 0) {
			return ACTION_PUPPET;
		}
		if (mirrorCd <= 0 && distance < 8) {
			return ACTION_MIRROR;
		}
		if (lanceCd <= 0 && distance > 3 && distance < 20 && hasLineOfSight(target)) {
			return ACTION_LANCE;
		}
		return ACTION_NONE;
	}

	@Override
	protected void onStart(byte action) {
		switch (action) {
			case ACTION_LANCE -> {
				lanceCd = 60;
				orb = null;
			}
			case ACTION_PUPPET -> {
				puppetCd = 300;
				chosen.clear();
				for (PrisonMob m : level().getEntitiesOfClass(PrisonMob.class, getBoundingBox().inflate(16),
						m -> m.isAlive() && !m.isPuppet() && m.kind() != PrisonMob.Kind.ILLUSION)) {
					if (chosen.size() < 2) {
						chosen.add(m);
					}
				}
				playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.5f, 1.3f);
			}
			case ACTION_MIRROR -> {
				mirrorCd = 220;
				playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.5f, 1.0f);
			}
			case ACTION_CRUSH -> {
				crushCd = 150;
				marks.clear();
				for (LivingEntity e : victimsNear(position(), 16)) {
					if (marks.size() < 4) {
						marks.add(e.position());
					}
				}
				playSound(SoundEvents.WARDEN_HEARTBEAT, 2.0f, 1.4f);
			}
			default -> {
			}
		}
	}

	@Override
	protected void tickMove(ServerLevel level, byte action, int t) {
		switch (action) {
			case ACTION_LANCE -> {
				if (t < LANCE_WINDUP) {
					level.sendParticles(dust(VIOLET, 1.2f), getX(), getEyeY() + 0.3, getZ(), 3, 0.2, 0.2, 0.2, 0);
					return;
				}
				LivingEntity tg = getTarget();
				if (orb == null) {
					orb = getEyePosition().add(flatLook().scale(0.8));
					level.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 1.2f, 1.4f);
				}
				if (tg != null && tg.isAlive()) {
					Vec3 to = tg.getBoundingBox().getCenter().subtract(orb);
					orb = orb.add(to.normalize().scale(Math.min(0.55, to.length())));
				}
				level.sendParticles(dust(VIOLET, 2.0f), orb.x, orb.y, orb.z, 6, 0.12, 0.12, 0.12, 0);
				level.sendParticles(ParticleTypes.WITCH, orb.x, orb.y, orb.z, 1, 0.05, 0.05, 0.05, 0);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(orb, orb).inflate(1.0), this::victim)) {
					e.hurt(damageSources().indirectMagic(this, this), 7f);
					e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
					e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
					level.sendParticles(dust(VIOLET, 2.4f), orb.x, orb.y, orb.z, 30, 0.4, 0.4, 0.4, 0.05);
					level.playSound(null, e.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1f, 0.8f);
					end();
					return;
				}
				if (t > LANCE_WINDUP + LANCE_LIFE || !level.getBlockState(BlockPos.containing(orb)).getCollisionShape(level, BlockPos.containing(orb)).isEmpty()) {
					level.sendParticles(dust(VIOLET, 2.0f), orb.x, orb.y, orb.z, 15, 0.3, 0.3, 0.3, 0.02);
					end();
				}
			}
			case ACTION_PUPPET -> {
				if (t < PUPPET_WINDUP) {
					for (PrisonMob m : chosen) {
						ring(level, m.position(), 0.9, VIOLET, 10);
					}
					level.sendParticles(dust(VIOLET, 1.0f), getX(), getEyeY() + 0.2, getZ(), 2, 0.3, 0.1, 0.3, 0);
				} else if (t == PUPPET_WINDUP) {
					int taken = 0;
					for (PrisonMob m : chosen) {
						if (m.isAlive()) {
							m.setPuppet(true);
							if (getTarget() != null) {
								m.setTarget(getTarget());
							}
							level.sendParticles(dust(VIOLET, 2.0f), m.getX(), m.getEyeY(), m.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
							taken++;
						}
					}
					if (taken == 0) {
						mirrorImages(level, 1);
					}
					level.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.4f, 1.2f);
				} else if (t > PUPPET_WINDUP + 6) {
					end();
				}
			}
			case ACTION_MIRROR -> {
				if (t == MIRROR_WINDUP) {
					mirrorImages(level, 2);
					Vec3 side = flatLook().cross(new Vec3(0, 1, 0)).normalize().scale(getRandom().nextBoolean() ? 6 : -6);
					level.sendParticles(dust(VIOLET, 1.8f), getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
					randomTeleport(getX() + side.x, getY(), getZ() + side.z, false);
				} else if (t > MIRROR_WINDUP + 6) {
					end();
				}
			}
			case ACTION_CRUSH -> {
				if (t < CRUSH_WINDUP) {
					double r = CRUSH_RADIUS * (1.6 - 0.6 * t / CRUSH_WINDUP);
					for (Vec3 c : marks) {
						ring(level, c, r, VIOLET, 18);
					}
				} else if (t == CRUSH_WINDUP) {
					for (Vec3 c : marks) {
						level.sendParticles(dust(VIOLET, 2.5f), c.x, c.y + 1, c.z, 40, 0.8, 0.8, 0.8, 0.05);
						level.playSound(null, BlockPos.containing(c), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.5f, 1.8f);
						for (LivingEntity e : victimsNear(c, CRUSH_RADIUS)) {
							e.hurt(damageSources().indirectMagic(this, this), 10f);
							e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
							e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0));
						}
					}
				} else if (t > CRUSH_WINDUP + 6) {
					end();
				}
			}
			default -> end();
		}
	}

	/** Spawns up to {@code n} Mirror Images round her (at most 4 near). */
	private void mirrorImages(ServerLevel level, int n) {
		int near = level.getEntitiesOfClass(PrisonMob.class, getBoundingBox().inflate(20), m -> m.kind() == PrisonMob.Kind.ILLUSION).size();
		for (int i = 0; i < n && near < 4; i++, near++) {
			PrisonMob m = PrisonEntities.INMATE.create(level);
			if (m == null) {
				return;
			}
			double a = getRandom().nextDouble() * Math.PI * 2;
			m.moveTo(getX() + Math.cos(a) * 2, getY(), getZ() + Math.sin(a) * 2, getYRot(), 0f);
			m.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
			m.setKind(PrisonMob.Kind.ILLUSION);
			m.setTarget(getTarget());
			level.addFreshEntity(m);
			level.sendParticles(dust(VIOLET, 1.8f), m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
		}
	}

	@Override
	protected void ambient(ServerLevel level) {
		if (tickCount % 8 == 0) {
			level.sendParticles(dust(VIOLET, 0.9f), getX(), getEyeY() + 0.35, getZ(), 1, 0.25, 0.05, 0.25, 0);
		}
	}

	@Override
	protected void onPhase2(ServerLevel level) {
		crushCd = 0;
		mirrorImages(level, 2);
	}

	@Override
	protected void onDefeated(ServerLevel level) {
		for (PrisonMob m : level.getEntitiesOfClass(PrisonMob.class, getBoundingBox().inflate(32), PrisonMob::isPuppet)) {
			m.setPuppet(false);
		}
		for (PrisonMob m : level.getEntitiesOfClass(PrisonMob.class, getBoundingBox().inflate(32), m -> m.kind() == PrisonMob.Kind.ILLUSION)) {
			m.kill();
		}
	}
}
