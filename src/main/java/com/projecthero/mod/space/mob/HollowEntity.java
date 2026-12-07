package com.projecthero.mod.space.mob;

import java.util.EnumSet;
import java.util.function.BiConsumer;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Moon update: the <b>Hollow</b> (Shadow Craters) -- moon people twisted by the thing in the Maw: tall, pale, masked and
 * blind. It hunts by sound only and runs to where the last sound was, not to you:
 * <ul>
 *   <li>{@link #LOUD} blocks: sprinting, dashing, hitting, shooting, breaking blocks;</li>
 *   <li>{@link #QUIET} blocks: walking;</li>
 *   <li>silent: sneaking and standing still, unless you are within {@link #TOUCH};</li>
 *   <li>a projectile landing or an explosion draws it to that spot (throw something to send it away).</li>
 * </ul>
 * The first sound makes it screech, which calls the others. At the spot it stops and listens, then gives up.
 */
public class HollowEntity extends MoonHostile {
	public static final byte ACTION_LISTEN = 2, ACTION_SCREECH = 3, ACTION_HUNT = 4;
	public static final double LOUD = 25, QUIET = 9, TOUCH = 1.6, CALL = 20;
	public static final int MEMORY = 70, SCREECH_TICKS = 16, SCREECH_COOLDOWN = 240, LISTEN_TICKS = 50;

	private Vec3 heard;
	private int memory, screech, listen, screechCooldown, attackCooldown, contact;
	private DynamicGameEventListener<Ears> ears;

	public HollowEntity(EntityType<? extends HollowEntity> type, Level level) {
		super(type, level);
		this.xpReward = 9;
	}

	static void initialize() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> noise(level, Vec3.atCenterOf(pos), player, LOUD));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
			if (source.getEntity() instanceof Player p && p.level() == victim.level()) {
				noise(victim.level(), p.position(), p, LOUD);
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Projectile pr && entity.tickCount == 0 && pr.getOwner() instanceof Player p && p.level() == level) {
				noise(level, p.position(), p, LOUD);
			}
		});
	}

	/** A sound at {@code at} made by {@code by}: every Hollow within {@code range} hears it. */
	public static void noise(Level level, Vec3 at, Player by, double range) {
		if (level.isClientSide || !audible(by)) {
			return;
		}
		for (HollowEntity h : level.getEntitiesOfClass(HollowEntity.class, new AABB(at, at).inflate(range), LivingEntity::isAlive)) {
			if (h.position().distanceTo(at) <= range) {
				h.hear(at, true);
			}
		}
	}

	private static boolean audible(Player p) {
		return !p.isCreative() && !p.isSpectator() && p.isAlive();
	}

	/** Pure: how far off someone moving {@code speed} blocks a tick is heard. */
	public static double stepRange(double speed, boolean sprinting, boolean sneaking) {
		return sneaking || speed < 0.03 ? 0 : sprinting || speed > 0.3 ? LOUD : QUIET;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.ARMOR, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() { // none of SpaceHostile's sight-based looking and targeting
		goalSelector.addGoal(0, new FloatGoal(this));
		registerCombatGoals();
		registerIdleGoals();
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(1, new Hunt());
	}

	@Override
	protected void registerIdleGoals() {
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.55));
	}

	/** It heard something at {@code at}; {@code call} = screech and pass it on if it was calm. */
	public void hear(Vec3 at, boolean call) {
		boolean calm = heard == null;
		heard = at;
		memory = MEMORY;
		listen = 0;
		if (calm && call && screechCooldown <= 0 && level() instanceof ServerLevel server) {
			screech = SCREECH_TICKS;
			screechCooldown = SCREECH_COOLDOWN;
			server.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.HOLLOW_SCREECH, SoundSource.HOSTILE, 1.6f, 0.9f + random.nextFloat() * 0.2f);
			for (HollowEntity h : server.getEntitiesOfClass(HollowEntity.class, getBoundingBox().inflate(CALL), h -> h != this && h.isAlive() && h.heard == null)) {
				h.hear(at, false);
			}
		}
	}

	/** Where it is headed, or null when it's calm (tests). */
	public Vec3 heardAt() {
		return heard;
	}

	/** Someone close enough to feel. */
	private Player touching() {
		for (Player p : level().players()) {
			if (audible(p) && p.distanceToSqr(this) < 16
					&& (p.getBoundingBox().distanceToSqr(position().add(0, 1, 0)) < TOUCH * TOUCH || heard != null && isWithinMeleeAttackRange(p))) {
				return p;
			}
		}
		return null;
	}

	/** Footsteps in range. Public for tests. */
	public void listenForSteps() {
		for (Player p : level().players()) {
			if (!audible(p)) {
				continue;
			}
			double range = stepRange(p.getKnownMovement().length(), p.isSprinting(), p.isCrouching());
			if (range > 0 && p.distanceToSqr(this) <= range * range) {
				hear(p.position(), true);
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			return;
		}
		screechCooldown--;
		attackCooldown--;
		if (tickCount % 4 == 0 && isAlive() && !isNoAi()) {
			listenForSteps();
			Player p = touching();
			if (p != null) {
				hear(p.position(), true);
			}
			setTarget(p);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit && !level().isClientSide && source.getEntity() instanceof LivingEntity by && !(by instanceof HollowEntity) && !(by instanceof Player p && !audible(p))) {
			hear(by.position(), true);
		}
		return hit;
	}

	private final class Hunt extends Goal {
		Hunt() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return heard != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (heard == null) {
				return;
			}
			if (screech > 0) {
				screech--;
				getNavigation().stop();
				getLookControl().setLookAt(heard);
				setAction(ACTION_SCREECH);
				return;
			}
			Player prey = touching();
			contact--;
			if (prey != null) {
				contact = 20;
				getLookControl().setLookAt(prey, 60f, 60f);
				if (attackCooldown <= 0 && isWithinMeleeAttackRange(prey)) {
					attackCooldown = 20;
					swing(InteractionHand.MAIN_HAND);
					doHurtTarget(prey);
				}
			}
			if (listen > 0) { // at the spot: stands and listens, then gives up
				setAction(ACTION_LISTEN);
				if (listen % 18 == 0) {
					level().playSound(null, getX(), getY(), getZ(), SpaceMobSounds.HOLLOW_LISTEN, SoundSource.HOSTILE, 1f, 0.9f + random.nextFloat() * 0.2f);
				}
				if (--listen == 0) {
					heard = null;
				}
				return;
			}
			setAction(ACTION_HUNT);
			memory--;
			double dx = heard.x - getX(), dz = heard.z - getZ();
			if (contact <= 0 && (dx * dx + dz * dz < 2.2 || memory < -60 || memory <= 0 && getNavigation().isDone())) {
				getNavigation().stop();
				listen = LISTEN_TICKS;
				return;
			}
			if (tickCount % 5 == 0 || getNavigation().isDone()) {
				getNavigation().moveTo(heard.x, heard.y, heard.z, 1.5);
			}
		}

		@Override
		public void stop() {
			getNavigation().stop();
			setAction(ACTION_NONE);
		}
	}

	// ------------------------------------------------------------------ landing projectiles and explosions

	@Override
	public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> consumer) {
		if (level() instanceof ServerLevel server) {
			if (ears == null) {
				ears = new DynamicGameEventListener<>(new Ears());
			}
			consumer.accept(ears, server);
		}
	}

	private final class Ears implements GameEventListener {
		private final PositionSource source = new EntityPositionSource(HollowEntity.this, 1.5f);

		@Override
		public PositionSource getListenerSource() {
			return source;
		}

		@Override
		public int getListenerRadius() {
			return 16;
		}

		@Override
		public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context ctx, Vec3 pos) {
			if (isAlive() && !isNoAi() && (event.is(GameEvent.PROJECTILE_LAND.key()) || event.is(GameEvent.EXPLODE.key()))) {
				hear(pos, true);
				return true;
			}
			return false;
		}
	}

	@Override
	protected SoundEvent ambient() {
		return SpaceMobSounds.HOLLOW_AMBIENT;
	}

	@Override
	protected SoundEvent hurt() {
		return SpaceMobSounds.HOLLOW_HURT;
	}

	@Override
	protected SoundEvent death() {
		return SpaceMobSounds.HOLLOW_DEATH;
	}
}
