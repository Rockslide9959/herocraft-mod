package com.projecthero.mod.prison.boss;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison mini-boss #1, the Cell Block: <b>Ironjaw</b> -- a wrecking-ball of a man with a steel jaw,
 * still wearing his broken shackles. Player model x1.5.
 * <ul>
 * <li><b>Ground Pound</b> -- 1 s wind-up (an orange ring grows round him), then 11 + a launch to everything within 5 on
 * the ground.</li>
 * <li><b>Bull Charge</b> -- 0.6 s pawing, then a straight charge (up to 1.2 s): 12 + a big throw; hitting a wall dazes
 * him for a second.</li>
 * <li><b>Shackle Whirl</b> -- spins his chains for 1.5 s: 5 + a shove every 0.3 s within 3.5.</li>
 * <li>Phase 2 (<b>Unchained</b>): <b>Rubble Toss</b> -- three marked spots round the target, 1.25 s, 9 each.</li>
 * </ul>
 */
public class IronjawBoss extends PrisonBoss {
	public static final byte ACTION_POUND = 1;
	public static final byte ACTION_CHARGE = 2;
	public static final byte ACTION_WHIRL = 3;
	public static final byte ACTION_RUBBLE = 4;
	public static final byte ACTION_DAZED = 5;
	public static final int POUND_WINDUP = 20;
	public static final double POUND_RADIUS = 5.0;
	public static final int CHARGE_WINDUP = 12;
	public static final int CHARGE_MAX = 24;
	public static final int RUBBLE_WINDUP = 25;
	private static final int ORANGE = 0xFF8A2A;

	private int poundCd = 60;
	private int chargeCd = 100;
	private int whirlCd = 40;
	private int rubbleCd = 40;
	private Vec3 chargeDir = Vec3.ZERO;
	private final List<LivingEntity> chargeHit = new ArrayList<>();
	private final List<Vec3> rubble = new ArrayList<>();

	public IronjawBoss(EntityType<? extends IronjawBoss> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320.0).add(Attributes.ARMOR, 10.0).add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.SCALE, 1.5).add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void tickCooldowns() {
		poundCd--;
		chargeCd--;
		whirlCd--;
		rubbleCd--;
	}

	@Override
	protected byte chooseMove(ServerLevel level, LivingEntity target, double distance) {
		if (phase2 && rubbleCd <= 0 && distance < 20) {
			return ACTION_RUBBLE;
		}
		if (chargeCd <= 0 && distance > 5 && distance < 16 && hasLineOfSight(target)) {
			return ACTION_CHARGE;
		}
		if (poundCd <= 0 && distance < 5.5) {
			return ACTION_POUND;
		}
		if (whirlCd <= 0 && distance < 3.5) {
			return ACTION_WHIRL;
		}
		return ACTION_NONE;
	}

	@Override
	protected void onStart(byte action) {
		switch (action) {
			case ACTION_POUND -> {
				poundCd = 140;
				playSound(SoundEvents.RAVAGER_ROAR, 1.6f, 0.8f);
			}
			case ACTION_CHARGE -> {
				chargeCd = 160;
				chargeHit.clear();
				LivingEntity t = getTarget();
				chargeDir = t == null ? flatLook() : t.position().subtract(position()).multiply(1, 0, 1).normalize();
				setYRot((float) Math.toDegrees(Math.atan2(-chargeDir.x, chargeDir.z)));
				playSound(SoundEvents.RAVAGER_STEP, 1.5f, 0.6f);
			}
			case ACTION_WHIRL -> {
				whirlCd = 120;
				playSound(SoundEvents.CHAIN_PLACE, 1.5f, 0.6f);
			}
			case ACTION_RUBBLE -> {
				rubbleCd = 120;
				rubble.clear();
				LivingEntity t = getTarget();
				Vec3 c = t == null ? position() : t.position();
				rubble.add(c);
				for (int i = 0; i < 2; i++) {
					double a = getRandom().nextDouble() * Math.PI * 2;
					rubble.add(c.add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5));
				}
				playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.5f, 0.5f);
			}
			default -> {
			}
		}
	}

	@Override
	protected boolean lockLook() {
		return action() != ACTION_CHARGE && action() != ACTION_DAZED;
	}

	@Override
	protected void tickMove(ServerLevel level, byte action, int t) {
		switch (action) {
			case ACTION_POUND -> {
				if (t < POUND_WINDUP) {
					ring(level, position(), POUND_RADIUS * t / POUND_WINDUP, ORANGE, 24);
				} else if (t == POUND_WINDUP) {
					pound(level);
				} else if (t > POUND_WINDUP + 8) {
					end();
				}
			}
			case ACTION_CHARGE -> {
				if (t < CHARGE_WINDUP) {
					level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.1, getZ(), 2, 0.3, 0.05, 0.3, 0.01);
					return;
				}
				setDeltaMovement(chargeDir.x * 0.85, getDeltaMovement().y, chargeDir.z * 0.85);
				hurtMarked = true;
				for (LivingEntity e : victimsNear(position(), 1.8)) {
					if (!chargeHit.contains(e)) {
						chargeHit.add(e);
						strike(e, 12f, position(), 1.8, 0.5);
						level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.4f, 0.7f);
					}
				}
				if (t > CHARGE_WINDUP + 3 && horizontalCollision) {
					level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.4f, 0.5f);
					level.sendParticles(ParticleTypes.EXPLOSION, getX() + chargeDir.x, getY() + 1, getZ() + chargeDir.z, 1, 0, 0, 0, 0);
					setDeltaMovement(Vec3.ZERO);
					start(ACTION_DAZED);
				} else if (t > CHARGE_WINDUP + CHARGE_MAX) {
					setDeltaMovement(Vec3.ZERO);
					end();
				}
			}
			case ACTION_DAZED -> {
				if (t % 5 == 0) {
					level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.2, getZ(), 4, 0.3, 0.05, 0.3, 0.0);
				}
				if (t > 20) {
					end();
				}
			}
			case ACTION_WHIRL -> {
				setYRot(getYRot() + 36f);
				setYBodyRot(getYRot());
				if (t % 6 == 0) {
					level.playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.0f, 0.8f + getRandom().nextFloat() * 0.3f);
					ring(level, position().add(0, 1, 0), 3.0, 0x9AA0A8, 16);
					for (LivingEntity e : victimsNear(position(), 3.5)) {
						strike(e, 5f, position(), 0.8, 0.2);
					}
				}
				if (t >= 30) {
					end();
				}
			}
			case ACTION_RUBBLE -> {
				if (t < RUBBLE_WINDUP) {
					for (Vec3 c : rubble) {
						ring(level, c, 1.8 * (1 - (double) t / RUBBLE_WINDUP) + 0.3, ORANGE, 12);
					}
				} else if (t == RUBBLE_WINDUP) {
					BlockParticleOption stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState());
					for (Vec3 c : rubble) {
						level.sendParticles(stone, c.x, c.y + 1.5, c.z, 40, 0.6, 1.0, 0.6, 0.1);
						level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
						level.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8f, 1.3f);
						for (LivingEntity e : victimsNear(c, 1.8)) {
							strike(e, 9f, c, 0.6, 0.3);
						}
					}
				} else if (t > RUBBLE_WINDUP + 6) {
					end();
				}
			}
			default -> end();
		}
	}

	private void pound(ServerLevel level) {
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.6f);
		BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockPosition().below()));
		level.sendParticles(dirt, getX(), getY() + 0.1, getZ(), 80, POUND_RADIUS * 0.5, 0.1, POUND_RADIUS * 0.5, 0.2);
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 3, 1.5, 0, 1.5, 0);
		for (LivingEntity e : victimsNear(position(), POUND_RADIUS)) {
			if (e.onGround() || e.getY() - getY() < 1.0) {
				strike(e, 11f, position(), 1.0, 0.6);
			}
		}
	}

	@Override
	protected void onPhase2(ServerLevel level) {
		rubbleCd = 0;
		level.playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2f, 0.5f);
		level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.5, getZ(), 40, 0.6, 0.8, 0.6, 0.3);
	}
}
