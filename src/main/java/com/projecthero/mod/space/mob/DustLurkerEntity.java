package com.projecthero.mod.space.mob;

import java.util.EnumSet;

import com.projecthero.mod.space.SpaceBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 Moon update: the <b>Dust Lurker</b> (Silver Dunes). It waits under the powder: a low mound with two pale eyes that puffs
 * dust. Walk over it (within {@link #TRIGGER}; {@link #TRIGGER_SNEAK} when sneaking) and it bursts out, hits and drags you down to
 * the chest ({@link DustGrip}); hitting it frees you. Hitting the mound first stuns it. It fights in the open for
 * {@link #FIGHT_TICKS}, then digs in and tunnels back at you as a moving mound. It only digs in powder and regolith.
 *
 * <pre> BURIED -> BURST -> GRAB (on powder) -> fight -> DIG -> BURIED;  hit while BURIED, DIG or GRAB -> STUN -> fight </pre>
 */
public class DustLurkerEntity extends MoonHostile {
	public static final byte ACTION_BURIED = 2, ACTION_BURST = 3, ACTION_GRAB = 4, ACTION_STUN = 5, ACTION_DIG = 6;
	public static final double TRIGGER = 2.2, TRIGGER_SNEAK = 1.0, REACH = 2.8;
	public static final int BURST_TICKS = 5, STUN_TICKS = 30, DIG_TICKS = 16, FIGHT_TICKS = 100;
	private static final EntityDimensions MOUND = EntityDimensions.scalable(0.9f, 0.45f).withEyeHeight(0.3f);

	/** Ticks in this state; ticks fought in the open (above 0 under the powder: it is hunting, not waiting). */
	private int timer, fight;
	private double surfaceY;
	private LivingEntity held;
	/** Client: how far the model is drawn into the ground (blocks). */
	public float sink, oldSink;

	public DustLurkerEntity(EntityType<? extends DustLurkerEntity> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(1, new Digging());
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
	}

	public boolean buried() {
		return action() == ACTION_BURIED;
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		return buried() ? MOUND : super.getDefaultDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (buried() != (getBbHeight() < 1f)) {
			refreshDimensions();
		}
	}

	@Override
	public boolean isPushable() {
		return !buried() && super.isPushable();
	}

	public static boolean diggable(BlockState s) {
		return s.is(SpaceBlocks.MOON_POWDER) || s.is(SpaceBlocks.REGOLITH);
	}

	private static BlockState under(LivingEntity e) {
		return e.level().getBlockState(BlockPos.containing(e.getX(), e.getY() - 0.2, e.getZ()));
	}

	private void enter(byte state) {
		timer = 0;
		setAction(state);
	}

	/** Goes under at once (spawns, tests). */
	public void bury() {
		enter(ACTION_BURIED);
	}

	private void puff(double x, double y, double z, int count, double spread, double speed) {
		if (level() instanceof ServerLevel server) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.MOON_POWDER.defaultBlockState()), x, y + 0.15, z, count, spread, 0.1,
					spread, speed);
		}
	}

	private void sound(SoundEvent s, float volume) {
		level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, 0.9f + random.nextFloat() * 0.2f);
	}

	/** Pure: does someone {@code dist} blocks off (level) and {@code dy} above set the trap off? */
	public static boolean triggers(double dist, double dy, boolean sneaking, boolean grounded) {
		return grounded && Math.abs(dy) < 1.6 && dist < (sneaking ? TRIGGER_SNEAK : TRIGGER);
	}

	/** One tick of the trap's states. Public for tests. */
	public void digTick() {
		timer++;
		LivingEntity t = getTarget();
		switch (action()) {
			case ACTION_BURIED -> {
				if (timer > 10 && (!onGround() || !diggable(under(this)))) {
					setAction(ACTION_NONE);
					return;
				}
				boolean prey = t != null && t.isAlive();
				if (prey && triggers(Math.hypot(t.getX() - getX(), t.getZ() - getZ()), t.getY() - getY(), t.isCrouching(), t.onGround())) {
					getNavigation().stop();
					enter(ACTION_BURST);
					sound(SpaceMobSounds.LURKER_BURST, 1.3f);
					puff(getX(), getY(), getZ(), 60, 0.5, 0.25);
					return;
				}
				// after a fight it tunnels back at you; before one it lies in wait
				if (prey && fight > 0 && timer > 20) {
					if (timer % 5 == 0) {
						getNavigation().moveTo(t, 1.0);
					}
					if (timer % 2 == 0) {
						puff(getX(), getY(), getZ(), 6, 0.3, 0.06);
					}
					if (timer % 8 == 0) {
						sound(SpaceMobSounds.LURKER_BURROW, 0.8f);
					}
				} else if (timer % 25 == 0) {
					puff(getX(), getY(), getZ(), 5, 0.2, 0.04);
				}
				if (prey) {
					getLookControl().setLookAt(t, 30f, 30f);
				} else {
					fight = 0;
				}
			}
			case ACTION_BURST -> {
				if (timer < BURST_TICKS) {
					return;
				}
				fight = 1;
				if (t != null && t.isAlive() && distanceTo(t) < REACH) {
					boolean drag = canDrag(t); // before the hit's knockback lifts them
					swing(InteractionHand.MAIN_HAND);
					if (doHurtTarget(t) && t.isAlive()) {
						if (drag) {
							held = t;
							surfaceY = Math.floor(t.getY() + 0.01);
							DustGrip.grab(t);
							enter(ACTION_GRAB);
							return;
						}
						t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
					}
				}
				setAction(ACTION_NONE);
			}
			case ACTION_GRAB -> {
				if (held == null || !held.isAlive() || !DustGrip.sinking(held) || timer >= DustGrip.HOLD_TICKS || distanceTo(held) > 4) {
					letGo();
					setAction(ACTION_NONE);
					return;
				}
				// down to the chest and held there
				held.setDeltaMovement(0, Mth.clamp((surfaceY - DustGrip.DEPTH - held.getY()) * 0.35, -0.16, 0.1), 0);
				held.hurtMarked = true;
				held.fallDistance = 0;
				getLookControl().setLookAt(held, 60f, 60f);
				if (timer % 3 == 0) {
					puff(held.getX(), surfaceY, held.getZ(), 8, 0.35, 0.08);
				}
			}
			case ACTION_STUN -> {
				if (timer >= STUN_TICKS) {
					setAction(ACTION_NONE);
				}
			}
			case ACTION_DIG -> {
				puff(getX(), getY(), getZ(), 6, 0.35, 0.12);
				if (timer >= DIG_TICKS) {
					bury();
				}
			}
			default -> {
			}
		}
	}

	/** Only someone standing on powder, on their own feet. */
	private static boolean canDrag(LivingEntity t) {
		return t.onGround() && !t.isPassenger() && under(t).is(SpaceBlocks.MOON_POWDER) && !(t instanceof Player p && (p.getAbilities().flying || p.isCreative()));
	}

	private void letGo() {
		if (held != null) {
			DustGrip.release(held);
			held = null;
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			oldSink = sink;
			float to = switch (action()) {
				case ACTION_BURIED, ACTION_DIG -> 1.4f;
				case ACTION_GRAB -> 0.75f;
				default -> 0f;
			};
			sink = Mth.approach(sink, to, action() == ACTION_DIG ? 0.1f : tickCount < 5 ? 2f : 0.3f);
			return;
		}
		if (action() != ACTION_NONE) {
			return;
		}
		// in the open: back under after the fight (or with nobody to fight)
		fight++;
		if (fight > FIGHT_TICKS && onGround() && hurtTime == 0 && diggable(under(this))) {
			fight = getTarget() == null ? 0 : 1;
			enter(ACTION_DIG);
			sound(SpaceMobSounds.LURKER_BURROW, 1.2f);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit && !level().isClientSide && source.getEntity() != null && (buried() || action() == ACTION_GRAB || action() == ACTION_DIG)) {
			letGo();
			fight = 1;
			puff(getX(), getY(), getZ(), 30, 0.4, 0.15);
			enter(ACTION_STUN);
		}
		return hit;
	}

	@Override
	public void remove(RemovalReason reason) {
		letGo();
		super.remove(reason);
	}

	@Override
	public void die(DamageSource source) {
		letGo();
		super.die(source);
	}

	/** Holds the body still (or tunnelling) while any of the trap's states runs. */
	private final class Digging extends Goal {
		Digging() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return action() != ACTION_NONE;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			digTick();
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Buried", buried() || action() == ACTION_DIG);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.getBoolean("Buried")) {
			bury();
		}
	}

	@Override
	protected SoundEvent ambient() {
		return buried() ? SpaceMobSounds.LURKER_BURROW : SpaceMobSounds.LURKER_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.LURKER_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.LURKER_DEATH;
	}
}
