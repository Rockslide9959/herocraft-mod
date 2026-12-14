package com.projecthero.mod.asta.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaGrimoire;
import com.projecthero.mod.asta.AstaHeart;
import com.projecthero.mod.asta.worldgen.GrimoireAltarBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.7 the Grimoire's Devil: the black thing sealed in the five-leaf grimoire. It wakes when a powerless player takes the book from the
 * tower's altar and is bound to that challenger ({@link #bind}). GeckoLib body (a boss), shared threat table, boss bar.
 * <ul>
 *   <li><b>Claw</b>: a wide swipe in front.</li>
 *   <li><b>Black Wave</b>: a dark slash that runs 14 blocks along the ground.</li>
 *   <li><b>Leap Slam</b>: jumps at its target and smashes a ring.</li>
 *   <li>At half health it <b>roars</b> (Darkness, a push) and enters phase 2: faster moves and a widening <b>Curse Ring</b> (Wither).</li>
 * </ul>
 * Killing it opens the grimoire for the challenger ({@link AstaGrimoire#win}). The <b>inner</b> version ({@code inner = true}) is the
 * Devil inside Asta himself, fought in the dark arena ({@link AstaHeart}); it has 900 HP and hits twice as hard (Asta already takes
 * 60% less), and winning it unlocks Devil Union. Nothing it does breaks blocks.
 */
public class GrimoireDevil extends TowerBoss implements GeoEntity {
	public static final int MOVE_NONE = 0, MOVE_CLAW = 1, MOVE_WAVE = 2, MOVE_SLAM = 3, MOVE_ROAR = 4, MOVE_RING = 5;
	public static final float NORMAL_HP = 300f, INNER_HP = 900f, INNER_DAMAGE = 2f;
	private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(GrimoireDevil.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_INNER = SynchedEntityData.defineId(GrimoireDevil.class, EntityDataSerializers.BOOLEAN);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final Set<UUID> struck = new HashSet<>();
	private UUID challenger;
	private BlockPos altar;
	private int move = MOVE_NONE, moveTick, clawCd = 20, waveCd = 60, slamCd = 120, ringCd = 160, lostFor;
	private boolean phase2, settled;
	private Vec3 aim = Vec3.ZERO;

	public GrimoireDevil(EntityType<? extends GrimoireDevil> type, Level level) {
		super(type, level, "entity.projecthero.grimoire_devil", BossEvent.BossBarColor.RED);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.monster.Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, NORMAL_HP)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.5);
	}

	/** Binds the Devil to its challenger; {@code inner} makes it the Devil inside Asta (900 HP, harder hits). */
	public void bind(UUID challenger, BlockPos altar, boolean inner) {
		this.challenger = challenger;
		this.altar = altar;
		entityData.set(DATA_INNER, inner);
		if (inner) {
			var hp = getAttribute(Attributes.MAX_HEALTH);
			if (hp != null) {
				hp.setBaseValue(INNER_HP);
			}
			setHealth(INNER_HP);
			bar.setName(Component.translatable("entity.projecthero.inner_devil").withStyle(net.minecraft.ChatFormatting.DARK_RED));
		}
	}

	public UUID challenger() {
		return challenger;
	}

	public boolean inner() {
		return entityData.get(DATA_INNER);
	}

	public int move() {
		return entityData.get(DATA_MOVE);
	}

	public boolean phase2() {
		return phase2;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MOVE, MOVE_NONE);
		builder.define(DATA_INNER, false);
	}

	@Override
	protected boolean busy() {
		return move != MOVE_NONE;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 20f));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.WITHER) && !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	private ServerPlayer challengerPlayer(ServerLevel level) {
		return challenger == null ? null : level.getServer().getPlayerList().getPlayer(challenger);
	}

	// ---------------------------------------------------------------- tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		ServerPlayer owner = challengerPlayer(server);
		boolean present = owner != null && owner.isAlive() && owner.level() == server && owner.distanceToSqr(this) < 64 * 64;
		lostFor = present ? 0 : lostFor + 1;
		if (challenger != null && lostFor > (inner() ? 40 : 200)) {
			abandon(server);
			return;
		}
		if (inner() && owner != null && present) {
			setTarget(owner); // the Devil inside only wants its host
		}
		clawCd--;
		waveCd--;
		slamCd--;
		ringCd--;
		if (!phase2 && getHealth() <= getMaxHealth() * 0.5f) {
			phase2 = true;
			startMove(MOVE_ROAR);
		}
		if (tickCount % 4 == 0) {
			server.sendParticles(Asta.dust(Asta.BLACK, 2.0f), getX(), getY() + 1.6, getZ(), 3, 0.6, 1.0, 0.6, 0.0);
		}
		if (move != MOVE_NONE) {
			tickMove(server);
			return;
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			return;
		}
		getLookControl().setLookAt(t, 40f, 40f);
		double d = distanceToSqr(t);
		float speed = phase2 ? 1.25f : 1.0f;
		if (d > 9) {
			getNavigation().moveTo(t, speed);
		} else {
			getNavigation().stop();
		}
		if (phase2 && ringCd <= 0) {
			startMove(MOVE_RING);
		} else if (d < 4.5 * 4.5 && clawCd <= 0) {
			startMove(MOVE_CLAW);
		} else if (d > 7 * 7 && d < 22 * 22 && slamCd <= 0) {
			startMove(MOVE_SLAM);
		} else if (d < 16 * 16 && waveCd <= 0 && hasLineOfSight(t)) {
			startMove(MOVE_WAVE);
		}
	}

	private void startMove(int m) {
		move = m;
		moveTick = 0;
		struck.clear();
		entityData.set(DATA_MOVE, m);
		getNavigation().stop();
		LivingEntity t = getTarget();
		aim = t != null ? t.position().subtract(position()).multiply(1, 0, 1).normalize() : getLookAngle().multiply(1, 0, 1).normalize();
		String clip = switch (m) {
			case MOVE_CLAW -> "claw";
			case MOVE_WAVE -> "wave";
			case MOVE_SLAM -> "slam";
			case MOVE_ROAR -> "roar";
			default -> "ring";
		};
		triggerAnim("action", clip);
	}

	private void endMove() {
		move = MOVE_NONE;
		entityData.set(DATA_MOVE, MOVE_NONE);
	}

	private float dmg(float base) {
		return base * (inner() ? INNER_DAMAGE : 1f) * (phase2 ? 1.2f : 1f);
	}

	private void strike(LivingEntity e, float base) {
		if (!struck.add(e.getUUID())) {
			return;
		}
		e.hurt(damageSources().mobAttack(this), dmg(base));
	}

	private void tickMove(ServerLevel server) {
		moveTick++;
		int fast = phase2 ? 2 : 0;
		switch (move) {
			case MOVE_CLAW -> {
				if (moveTick == 9 - fast) {
					Vec3 c = position().add(aim.scale(2.0)).add(0, 1.2, 0);
					for (LivingEntity e : foesNear(c, 2.6)) {
						strike(e, 9f);
						e.push(aim.x * 0.8, 0.3, aim.z * 0.8);
						e.hurtMarked = true;
					}
					server.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 3, 0.8, 0.2, 0.8, 0);
					playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				}
				if (moveTick >= 18 - fast) {
					clawCd = phase2 ? 18 : 28;
					endMove();
				}
			}
			case MOVE_WAVE -> {
				int fire = 12 - fast;
				if (moveTick >= fire && moveTick < fire + 10) {
					double from = (moveTick - fire) * 1.4, to = from + 1.4;
					for (double s = from; s < to; s += 0.35) {
						Vec3 p = position().add(aim.scale(s + 1));
						server.sendParticles(Asta.dust(Asta.BLACK, 2.2f), p.x, p.y + 0.6, p.z, 2, 0.15, 0.4, 0.15, 0);
						for (LivingEntity e : foesNear(p.add(0, 0.8, 0), 1.2)) {
							strike(e, 8f);
						}
					}
					if (moveTick == fire) {
						playSound(SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.4f);
					}
				}
				if (moveTick >= fire + 14) {
					waveCd = phase2 ? 50 : 80;
					endMove();
				}
			}
			case MOVE_SLAM -> {
				LivingEntity t = getTarget();
				if (moveTick == 6 && t != null) {
					Vec3 d = t.position().subtract(position());
					setDeltaMovement(d.x * 0.16, 1.0, d.z * 0.16);
					hurtMarked = true;
					playSound(SoundEvents.RAVAGER_ROAR, 0.8f, 1.4f);
				}
				if (moveTick > 10 && (onGround() || moveTick > 40) && moveTick < 100) {
					for (LivingEntity e : foesNear(position(), 4.5)) {
						strike(e, 12f);
						e.push(0, 0.6, 0);
						e.hurtMarked = true;
					}
					server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 3, 1.5, 0.1, 1.5, 0);
					server.sendParticles(Asta.dust(Asta.BLACK, 2.6f), getX(), getY() + 0.2, getZ(), 60, 3, 0.2, 3, 0);
					playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
					moveTick = 100;
				}
				if (moveTick >= 112) {
					slamCd = phase2 ? 90 : 140;
					endMove();
				}
			}
			case MOVE_ROAR -> {
				if (moveTick == 10) {
					for (LivingEntity e : foesNear(position(), 10)) {
						Vec3 away = e.position().subtract(position()).normalize();
						e.push(away.x * 1.4, 0.5, away.z * 1.4);
						e.hurtMarked = true;
						e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
					}
					server.sendParticles(Asta.dust(Asta.RED, 2.4f), getX(), getY() + 2, getZ(), 80, 2, 1.5, 2, 0);
					playSound(SoundEvents.WITHER_SPAWN, 0.6f, 0.8f);
				}
				if (moveTick >= 30) {
					endMove();
				}
			}
			default -> { // curse ring
				double r = moveTick * 0.35;
				if (moveTick > 8 && r < 7) {
					for (int i = 0; i < 24; i++) {
						double a = i * Math.PI / 12;
						server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
					}
					for (LivingEntity e : foesNear(position(), r + 0.5)) {
						if (e.distanceToSqr(this) > (r - 1) * (r - 1) && struck.add(e.getUUID())) {
							e.hurt(damageSources().indirectMagic(this, this), dmg(6f));
							e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
						}
					}
				}
				if (moveTick >= 30) {
					ringCd = 200;
					endMove();
				}
			}
		}
	}

	// ---------------------------------------------------------------- endings

	private void restoreAltar(ServerLevel level) {
		if (altar == null) {
			return;
		}
		BlockState s = level.getBlockState(altar);
		if (s.getBlock() instanceof GrimoireAltarBlock && !s.getValue(GrimoireAltarBlock.HAS_GRIMOIRE)) {
			level.setBlockAndUpdate(altar, s.setValue(GrimoireAltarBlock.HAS_GRIMOIRE, true));
		}
	}

	/** The challenger left, died or logged off: the Devil sinks back into the book, which returns to its altar. */
	public void abandon(ServerLevel level) {
		if (settled) {
			return;
		}
		settled = true;
		level.sendParticles(Asta.dust(Asta.BLACK, 2.5f), getX(), getY() + 1.5, getZ(), 80, 0.8, 1.4, 0.8, 0);
		restoreAltar(level);
		ServerPlayer owner = challengerPlayer(level);
		if (inner() && owner != null) {
			AstaHeart.lose(owner);
		}
		discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		triggerAnim("action", "death");
		if (!(level() instanceof ServerLevel server) || settled) {
			return;
		}
		settled = true;
		ServerPlayer owner = challengerPlayer(server);
		server.sendParticles(Asta.dust(Asta.BLACK, 3f), getX(), getY() + 1.5, getZ(), 160, 1.2, 1.6, 1.2, 0);
		server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.5, getZ(), 40, 1, 1, 1, 0.05);
		if (inner()) {
			if (owner != null) {
				AstaHeart.win(owner);
			}
			return;
		}
		restoreAltar(server);
		if (owner != null) {
			AstaGrimoire.win(owner);
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (challenger != null) {
			tag.putUUID("Challenger", challenger);
		}
		if (altar != null) {
			tag.put("Altar", NbtUtils.writeBlockPos(altar));
		}
		tag.putBoolean("Inner", inner());
		tag.putBoolean("Phase2", phase2);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		challenger = tag.hasUUID("Challenger") ? tag.getUUID("Challenger") : null;
		altar = NbtUtils.readBlockPos(tag, "Altar").orElse(null);
		entityData.set(DATA_INNER, tag.getBoolean("Inner"));
		phase2 = tag.getBoolean("Phase2");
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<GrimoireDevil> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
		for (String name : new String[] {"claw", "wave", "slam", "roar", "ring", "death"}) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.grimoire_devil." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 5, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<GrimoireDevil> state) {
		if (isDeadOrDying() || move() != MOVE_NONE) {
			return PlayState.STOP;
		}
		if (state.getLimbSwingAmount() > 0.04f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop("animation.grimoire_devil.walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop("animation.grimoire_devil.idle"));
	}
}
