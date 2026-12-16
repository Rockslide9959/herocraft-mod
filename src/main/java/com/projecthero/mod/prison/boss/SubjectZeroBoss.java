package com.projecthero.mod.prison.boss;

import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.prison.PrisonEntities;
import com.projecthero.mod.prison.block.SecurityGateBlock;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison final boss, Special Containment: <b>Subject Zero</b> -- the prison's worst inmate, a man
 * who soaks up every power that touches him, kept in restraints under 25 blocks of rock. Player model x2 (CLAUDE.md
 * allows GeckoLib for this one; the restraint-suit skin on the player rig reads better and matches the inmates).
 * <ul>
 * <li><b>Null Slam</b> -- crouches (0.5 s, a white ring where the target stands), leaps, and lands in a shockwave: 14 + a
 * launch within 6.</li>
 * <li><b>Power Drain</b> -- tethers the nearest player within 12 he can see for 2 s: 3 every 0.5 s, he heals 6 each.
 * Break line of sight or get 14 away to snap it.</li>
 * <li><b>Null Wave</b> -- stomps out three expanding rings (to 14 blocks): 9 + a launch to anyone on the ground as a ring
 * passes. Jump them.</li>
 * <li><b>Containment Breach</b> -- at 75% and 25% health, two Brawlers break out of their pods beside him.</li>
 * <li>Phase 2 (<b>Unbound</b>, his restraints shatter): <b>Overload</b> -- a 2 s charge (a white ring at 9); everyone
 * within 9 he can see takes 18 + a launch. Get behind a pillar.</li>
 * </ul>
 * Beaten: the evidence vault's gate opens and a <b>Tier 3 Hero Vault</b> appears in it (positions saved by the builder).
 */
public class SubjectZeroBoss extends PrisonBoss {
	public static final byte ACTION_SLAM = 1;
	public static final byte ACTION_DRAIN = 2;
	public static final byte ACTION_WAVE = 3;
	public static final byte ACTION_OVERLOAD = 4;
	public static final int SLAM_WINDUP = 10;
	public static final double SLAM_RADIUS = 6.0;
	public static final int DRAIN_TICKS = 40;
	public static final int WAVE_WINDUP = 14;
	public static final double WAVE_MAX = 14.0;
	public static final double WAVE_SPEED = 0.6;
	public static final int OVERLOAD_WINDUP = 40;
	public static final double OVERLOAD_RADIUS = 9.0;
	private static final int WHITE = 0xEEF2FF;
	private static final int VOID = 0x6E7BFF;

	private int slamCd = 60;
	private int drainCd = 100;
	private int waveCd = 140;
	private int overloadCd = 60;
	private int breaches;
	private Vec3 slamAt = Vec3.ZERO;
	private boolean airborne;
	private int landedTick;
	private LivingEntity drained;
	private final java.util.Set<LivingEntity> waveHit = new java.util.HashSet<>();
	private BlockPos vaultPos;
	private Direction vaultFacing = Direction.SOUTH;
	private BlockPos vaultGate;

	public SubjectZeroBoss(EntityType<? extends SubjectZeroBoss> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
		this.xpReward = 400;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 700.0).add(Attributes.ARMOR, 14.0).add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.ATTACK_DAMAGE, 14.0).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.SCALE, 2.0).add(Attributes.STEP_HEIGHT, 1.5)
				.add(Attributes.SAFE_FALL_DISTANCE, 32.0);
	}

	/** The builder tells him where the evidence vault and its gate are. */
	public void bindVault(BlockPos vault, Direction facing, BlockPos gate) {
		this.vaultPos = vault == null ? null : vault.immutable();
		this.vaultFacing = facing;
		this.vaultGate = gate == null ? null : gate.immutable();
	}

	public BlockPos vaultPos() {
		return vaultPos;
	}

	public BlockPos vaultGate() {
		return vaultGate;
	}

	public LivingEntity drained() {
		return drained;
	}

	@Override
	protected void tickCooldowns() {
		slamCd--;
		drainCd--;
		waveCd--;
		overloadCd--;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server && isAlive()) {
			float f = getHealth() / getMaxHealth();
			if ((breaches == 0 && f <= 0.75f) || (breaches == 1 && f <= 0.25f)) {
				breaches++;
				breach(server);
			}
		}
		return hurt;
	}

	/** Two Brawlers break out of their pods beside him (test hook too). */
	public void breach(ServerLevel level) {
		level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
		Component line = Component.translatable("projecthero.prison.breach").withStyle(ChatFormatting.RED);
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) < BAR_RANGE * BAR_RANGE)) {
			p.displayClientMessage(line, true);
		}
		for (int i = 0; i < 2; i++) {
			PrisonMob m = PrisonEntities.INMATE.create(level);
			if (m == null) {
				return;
			}
			double a = getRandom().nextDouble() * Math.PI * 2;
			m.moveTo(getX() + Math.cos(a) * 4, getY(), getZ() + Math.sin(a) * 4, getYRot(), 0f);
			m.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
			m.setKind(PrisonMob.Kind.BRAWLER);
			m.setPersistenceRequired();
			m.setTarget(getTarget());
			level.addFreshEntity(m);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), m.getX(), m.getY() + 1, m.getZ(),
					30, 0.4, 0.8, 0.4, 0.1);
		}
	}

	@Override
	protected byte chooseMove(ServerLevel level, LivingEntity target, double distance) {
		if (phase2 && overloadCd <= 0 && distance < OVERLOAD_RADIUS + 2) {
			return ACTION_OVERLOAD;
		}
		if (waveCd <= 0 && distance < 12) {
			return ACTION_WAVE;
		}
		if (slamCd <= 0 && distance > 4 && distance < 16) {
			return ACTION_SLAM;
		}
		if (drainCd <= 0 && distance < 12 && hasLineOfSight(target)) {
			return ACTION_DRAIN;
		}
		return ACTION_NONE;
	}

	@Override
	protected void onStart(byte action) {
		switch (action) {
			case ACTION_SLAM -> {
				slamCd = 160;
				airborne = false;
				LivingEntity t = getTarget();
				slamAt = t == null ? position() : t.position();
				playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.5f, 0.6f);
			}
			case ACTION_DRAIN -> {
				drainCd = 200;
				drained = null;
				double best = 12 * 12;
				for (LivingEntity e : victimsNear(position(), 12)) {
					double d = e.distanceToSqr(this);
					if (d < best && hasLineOfSight(e)) {
						best = d;
						drained = e;
					}
				}
				playSound(SoundEvents.BEACON_AMBIENT, 2f, 0.5f);
			}
			case ACTION_WAVE -> {
				waveCd = 180;
				waveHit.clear();
				playSound(SoundEvents.WARDEN_ROAR, 1.2f, 1.2f);
			}
			case ACTION_OVERLOAD -> {
				overloadCd = 240;
				playSound(SoundEvents.BEACON_POWER_SELECT, 2f, 0.5f);
			}
			default -> {
			}
		}
	}

	@Override
	protected boolean lockLook() {
		return action() != ACTION_SLAM;
	}

	@Override
	protected void tickMove(ServerLevel level, byte action, int t) {
		switch (action) {
			case ACTION_SLAM -> {
				if (t < SLAM_WINDUP) {
					ring(level, slamAt, SLAM_RADIUS, WHITE, 32);
				} else if (t == SLAM_WINDUP) {
					Vec3 d = slamAt.subtract(position());
					double flat = Math.sqrt(d.x * d.x + d.z * d.z);
					setDeltaMovement(d.x / Math.max(1, flat) * Math.min(1.6, flat * 0.11), 0.95, d.z / Math.max(1, flat) * Math.min(1.6, flat * 0.11));
					hurtMarked = true;
					airborne = true;
					level.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5f, 0.5f);
				} else if (airborne) {
					ring(level, slamAt, SLAM_RADIUS, WHITE, 20);
					if ((t > SLAM_WINDUP + 4 && onGround()) || t > SLAM_WINDUP + 50) {
						airborne = false;
						landedTick = t;
						land(level);
					}
				} else if (t > landedTick + 10) {
					end();
				}
			}
			case ACTION_DRAIN -> {
				if (drained == null || !drained.isAlive() || drained.distanceTo(this) > 14 || !hasLineOfSight(drained)) {
					if (drained != null && t > 1) {
						level.playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1f, 1.5f);
					}
					drained = null;
					end();
					return;
				}
				Vec3 from = drained.getBoundingBox().getCenter();
				Vec3 to = getBoundingBox().getCenter();
				Vec3 d = to.subtract(from);
				for (int i = 0; i < 8; i++) {
					double f = ((t * 0.15 + i / 8.0) % 1.0);
					Vec3 p = from.add(d.scale(f));
					level.sendParticles(dust(i % 2 == 0 ? WHITE : VOID, 1.2f), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
				}
				if (t % 10 == 0) {
					if (drained.hurt(damageSources().indirectMagic(this, this), 3f)) {
						heal(6f);
					}
				}
				if (t >= DRAIN_TICKS) {
					drained = null;
					end();
				}
			}
			case ACTION_WAVE -> {
				if (t < WAVE_WINDUP) {
					level.sendParticles(dust(VOID, 1.5f), getX(), getY() + 0.2, getZ(), 6, 1.0, 0.1, 1.0, 0);
					return;
				}
				if (t == WAVE_WINDUP) {
					level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.5f);
				}
				int dt = t - WAVE_WINDUP;
				boolean any = false;
				for (int k = 0; k < 3; k++) {
					double r = 1.0 + (dt - k * 10) * WAVE_SPEED;
					if (r < 1.0 || r > WAVE_MAX) {
						continue;
					}
					any = true;
					ring(level, position(), r, k == 1 ? VOID : WHITE, (int) (r * 6) + 8);
					for (LivingEntity e : victimsNear(position(), r + 0.8)) {
						double d = Math.sqrt(e.distanceToSqr(getX(), e.getY(), getZ()));
						if (d > r - 0.8 && e.onGround() && Math.abs(e.getY() - getY()) < 1.5 && waveHit.add(e)) {
							strike(e, 9f, position(), 0.6, 0.55);
						}
					}
					if (dt % 10 == 0) {
						waveHit.clear(); // each ring may hit again
					}
				}
				if (!any && dt > 5) {
					end();
				}
			}
			case ACTION_OVERLOAD -> {
				if (t < OVERLOAD_WINDUP) {
					ring(level, position(), OVERLOAD_RADIUS, WHITE, 40);
					double r = 0.5 + 1.5 * t / OVERLOAD_WINDUP;
					level.sendParticles(dust(WHITE, 2.0f), getX(), getY() + getBbHeight() * 0.55, getZ(), 6, r, r, r, 0);
					if (t % 10 == 0) {
						level.playSound(null, blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 2f, 0.6f + t / 40f);
					}
				} else if (t == OVERLOAD_WINDUP) {
					level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5, getZ(), 1, 0, 0, 0, 0);
					level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 80, OVERLOAD_RADIUS * 0.4, 1.5, OVERLOAD_RADIUS * 0.4, 0.3);
					level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.4f);
					Vec3 eye = getEyePosition();
					for (LivingEntity e : victimsNear(position(), OVERLOAD_RADIUS)) {
						HitResult hit = level.clip(new ClipContext(eye, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
						if (hit.getType() == HitResult.Type.MISS) {
							strike(e, 18f, position(), 1.4, 0.7);
						}
					}
				} else if (t > OVERLOAD_WINDUP + 10) {
					end();
				}
			}
			default -> end();
		}
	}

	private void land(ServerLevel level) {
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.5f);
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 4, 2, 0, 2, 0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockPosition().below())), getX(), getY() + 0.1, getZ(),
				100, SLAM_RADIUS * 0.5, 0.1, SLAM_RADIUS * 0.5, 0.2);
		for (LivingEntity e : victimsNear(position(), SLAM_RADIUS)) {
			strike(e, 14f, position(), 1.2, 0.7);
		}
	}

	@Override
	protected void ambient(ServerLevel level) {
		if (tickCount % 5 == 0) {
			level.sendParticles(dust(phase2 ? WHITE : VOID, 1.0f), getX(), getY() + getBbHeight() * 0.5, getZ(), 1, 0.5, 0.8, 0.5, 0);
		}
	}

	@Override
	protected void onPhase2(ServerLevel level) {
		overloadCd = 20;
		level.playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2f, 0.4f);
		level.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6f, 1.6f);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CHAIN.defaultBlockState()), getX(), getY() + 2, getZ(), 60, 0.8, 1.2, 0.8, 0.2);
	}

	@Override
	protected void onDefeated(ServerLevel level) {
		openVault(level);
		Component title = Component.translatable("projecthero.prison.cleared.title").withStyle(s -> s.withColor(0xFF8A2A).withBold(true));
		Component sub = Component.translatable("projecthero.prison.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) < 64 * 64)) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.prison.cleared.chat").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
		com.projecthero.mod.thoracquire.Valor.addNear(level, blockPosition(), 64, com.projecthero.mod.thoracquire.Valor.Source.CLEARED);
	}

	/** Opens the evidence vault's gate and puts a Tier 3 Hero Vault in it (once; test hook too). */
	public void openVault(ServerLevel level) {
		if (vaultGate != null) {
			SecurityGateBlock.open(level, vaultGate);
		}
		if (vaultPos != null && HeroVault.tierAt(level, vaultPos) == 0) {
			HeroVault.place(level, vaultPos, 3, vaultFacing);
			level.sendParticles(ParticleTypes.END_ROD, vaultPos.getX() + 0.5, vaultPos.getY() + 0.5, vaultPos.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
			level.playSound(null, vaultPos, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Breaches", breaches);
		if (vaultPos != null) {
			tag.put("VaultPos", NbtUtils.writeBlockPos(vaultPos));
			tag.putInt("VaultFacing", vaultFacing.get2DDataValue());
		}
		if (vaultGate != null) {
			tag.put("VaultGate", NbtUtils.writeBlockPos(vaultGate));
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		breaches = tag.getInt("Breaches");
		vaultPos = NbtUtils.readBlockPos(tag, "VaultPos").orElse(null);
		vaultFacing = Direction.from2DDataValue(tag.getInt("VaultFacing"));
		vaultGate = NbtUtils.readBlockPos(tag, "VaultGate").orElse(null);
	}
}
