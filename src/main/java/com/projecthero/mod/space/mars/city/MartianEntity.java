package com.projecthero.mod.space.mars.city;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.CityFolk.Place;
import com.projecthero.mod.space.mars.city.CityFolk.Resident;
import com.projecthero.mod.space.mars.city.CityFolk.Use;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * v0.18.2: someone who lives in a Martian city. Never saved: {@link CityLife} brings each {@link Resident} out near players and puts
 * them away again. They keep to their place in the plan (work, watch, spar, sit), stroll the streets or sleep; soldiers fight whoever
 * is wanted.
 */
public class MartianEntity extends PathfinderMob {
	public static final int IDLE = 0, WORK = 1, SIT = 2, SLEEP = 3, CHEER = 4, SPAR = 5;
	private static final int DAY = 24_000, NIGHT = 7_000;

	private static final EntityDataAccessor<Byte> JOB = SynchedEntityData.defineId(MartianEntity.class, EntityDataSerializers.BYTE);
	/** Bit 1 a woman, bits 2-3 the age, the rest the look. */
	private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(MartianEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(MartianEntity.class, EntityDataSerializers.BYTE);

	CityPlan city;
	Resident who;
	final Set<ServerPlayer> trading = new HashSet<>();

	public MartianEntity(EntityType<? extends MartianEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 0).add(Attributes.KNOCKBACK_RESISTANCE, 0.2).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(JOB, (byte) Job.FOLK.ordinal());
		b.define(LOOK, (byte) 0);
		b.define(ACTION, (byte) IDLE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.45, true) {
			@Override
			public boolean canUse() {
				return job().soldier() && super.canUse();
			}
		});
		goalSelector.addGoal(1, new PanicGoal(this, 1.7) {
			@Override
			public boolean canUse() {
				return !job().soldier() && super.canUse();
			}
		});
		goalSelector.addGoal(2, new LifeGoal());
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8f, 0.04f) {
			@Override
			public boolean canUse() {
				return (action() == IDLE || action() == SIT) && super.canUse();
			}
		});
	}

	// ------------------------------------------------------------------ who

	void be(CityPlan city, Resident r) {
		this.city = city;
		this.who = r;
		entityData.set(JOB, (byte) r.job().ordinal());
		entityData.set(LOOK, (byte) ((r.female() ? 1 : 0) | r.age() << 1 | (r.job() == Job.HERALD ? r.look() & 1 : r.look()) << 3));
		getAttribute(Attributes.SCALE).setBaseValue((r.age() == 1 ? 0.62 : r.age() == 2 ? 0.96 : 1.02) + r.id() % 7 * 0.012 + (r.job().soldier() || r.job() == Job.FIGHTER ? 0.07 : 0));
		if (r.job().soldier() || r.job() == Job.FIGHTER) {
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(70);
			getAttribute(Attributes.ARMOR).setBaseValue(12);
			setHealth(70);
		}
		Item tool = switch (r.job()) {
			case GUARD -> Items.TRIDENT;
			case FIGHTER -> r.look() % 3 == 0 ? Items.GOLDEN_AXE : r.look() % 3 == 1 ? Items.GOLDEN_SWORD : Items.TRIDENT;
			case SMITH -> r.main().use() == Use.WORK ? Items.IRON_AXE : Items.AIR;
			case FARMER -> r.main().use() == Use.WORK ? Items.IRON_HOE : Items.AIR;
			case SCHOLAR -> Items.BOOK;
			case HERALD -> Items.GOAT_HORN;
			default -> Items.AIR;
		};
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
	}

	/** The ruler who watches the Trials: a grand herald before the throne. The Trials place them and speak for them. */
	static MartianEntity makeRuler(ServerLevel level) {
		MartianEntity m = CityLife.MARTIAN.create(level);
		if (m != null) {
			m.entityData.set(JOB, (byte) Job.HERALD.ordinal());
			m.entityData.set(LOOK, (byte) (7 << 3));
			m.getAttribute(Attributes.SCALE).setBaseValue(1.25);
			m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
		}
		return m;
	}

	public boolean ruler() {
		return job() == Job.HERALD && look() == 7;
	}

	public Job job() {
		return Job.byIndex(entityData.get(JOB));
	}

	public boolean female() {
		return (entityData.get(LOOK) & 1) != 0;
	}

	/** 0 grown, 1 a child, 2 old. */
	public int age() {
		return entityData.get(LOOK) >> 1 & 3;
	}

	public int look() {
		return entityData.get(LOOK) >> 3 & 7;
	}

	public int action() {
		return entityData.get(ACTION);
	}

	private void act(int a) {
		if (action() != a) {
			entityData.set(ACTION, (byte) a);
		}
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.projecthero.martian." + (age() == 1 ? "child" : job().id()));
	}

	// ------------------------------------------------------------------ the day

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		trading.removeIf(p -> p.isRemoved() || distanceToSqr(p) > 144);
		if (!trading.isEmpty()) {
			getLookControl().setLookAt(trading.iterator().next(), 30, 30);
		}
		if (getTarget() != null && (tickCount & 7) == 0 && !(getTarget() instanceof ServerPlayer p && CityLife.wanted(p) && p.serverLevel() == level())) {
			setTarget(null);
		}
		if (random.nextInt(60) == 0) {
			switch (action()) {
				case WORK -> {
					if (job() == Job.SMITH) {
						playSound(SoundEvents.ANVIL_USE, 0.14f, 1.2f + random.nextFloat() * 0.3f);
					} else if (job() == Job.FARMER) {
						playSound(SoundEvents.HOE_TILL, 0.4f, 0.9f);
					}
				}
				case SPAR -> playSound(random.nextBoolean() ? SoundEvents.SHIELD_BLOCK : SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 0.8f + random.nextFloat() * 0.3f);
				case CHEER -> {
					if (random.nextInt(4) == 0) {
						playSound(SoundEvents.VILLAGER_CELEBRATE, 0.6f, getVoicePitch());
					}
				}
				default -> {
				}
			}
		}
	}

	/** At their place, or out for a walk and back. */
	private final class LifeGoal extends Goal {
		private BlockPos stroll;
		private int wait = 20 + random.nextInt(400), repath, tries;

		LifeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return who != null && getTarget() == null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			act(IDLE);
			setNoGravity(false);
			stroll = null;
			wait = 200;
		}

		private boolean walker() {
			Use u = who.main().use();
			return who.job() == Job.FOLK && (u == Use.STAND || u == Use.WORK) || who.job() == Job.GUARD && who.id() % 2 == 0 || who.job() == Job.SCHOLAR && u == Use.STAND;
		}

		@Override
		public void tick() {
			if (!trading.isEmpty()) {
				getNavigation().stop();
				return;
			}
			if (stroll != null) {
				if (distanceToSqr(stroll.getBottomCenter()) < 4 || ++tries > 600) {
					stroll = null;
					tries = 0;
					wait = 60 + random.nextInt(260);
					getNavigation().stop();
				} else if (getNavigation().isDone() && --repath <= 0) {
					repath = 40;
					if (!getNavigation().moveTo(stroll.getX() + 0.5, stroll.getY(), stroll.getZ() + 0.5, age() == 1 ? 1.35 : age() == 2 ? 0.75 : 0.9)) {
						stroll = null;
						wait = 100;
					}
				}
				act(IDLE);
				return;
			}
			if (walker()) {
				if (--wait <= 0) {
					wait = 40;
					List<BlockPos> w = city.walks;
					for (int i = 0; i < 30 && !w.isEmpty(); i++) {
						BlockPos p = w.get(random.nextInt(w.size()));
						if (Math.abs(p.getY() - getY()) < 10 && p.closerThan(blockPosition(), 26) && p.closerThan(who.main().pos(), 60)) {
							stroll = p;
							repath = tries = 0;
							break;
						}
					}
				}
				return;
			}
			// everyone else stays where they belong
			boolean night = who.bed() != null && Math.floorMod(level().getGameTime() + who.id() * 5_077L, DAY) < NIGHT;
			Place at = night ? who.bed() : who.main();
			BlockPos p = at.pos();
			double dx = getX() - p.getX() - 0.5, dz = getZ() - p.getZ() - 0.5, d = dx * dx + dz * dz;
			if (d > 0.1 || Math.abs(getY() - p.getY()) > 1.2) {
				act(IDLE);
				setNoGravity(false);
				if (d < 2 && Math.abs(getY() - p.getY()) < 1.5 || ++tries > 400) {
					tries = 0;
					setPos(p.getX() + 0.5, p.getY() + 0.01, p.getZ() + 0.5);
				} else if (getNavigation().isDone() && --repath <= 0) {
					repath = 40;
					getNavigation().moveTo(getNavigation().createPath(p, 1), 1.0);
				}
				return;
			}
			tries = 0;
			getNavigation().stop();
			int a = switch (at.use()) {
				case BED -> SLEEP;
				case SIT -> SIT;
				case SPAR -> SPAR;
				case WORK -> WORK;
				case WATCH -> Math.floorMod(level().getGameTime() / 60 + who.id(), 5) < 2 ? CHEER : SIT;
				default -> IDLE;
			};
			act(a);
			if (a == SIT || a == SLEEP) {
				// on top of the seat or the mat
				var shape = level().getBlockState(p).getCollisionShape(level(), p);
				setNoGravity(true);
				setDeltaMovement(0, 0, 0);
				setPos(p.getX() + 0.5, p.getY() + (shape.isEmpty() ? 0 : Math.min(0.5, shape.max(net.minecraft.core.Direction.Axis.Y))), p.getZ() + 0.5);
			} else {
				setNoGravity(false);
			}
			if (a != IDLE || tickCount % 80 == 0) {
				setYRot(at.yaw());
				yBodyRot = at.yaw();
				if (a == SLEEP || a == SPAR || a == WORK) {
					setYHeadRot(at.yaw());
				}
			}
		}
	}

	// ------------------------------------------------------------------ people

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer p) {
			getLookControl().setLookAt(p, 60, 60);
			CityLife.talk(this, p);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit && source.getEntity() instanceof ServerPlayer p && level() instanceof ServerLevel) {
			CityLife.attacked(this, p, !isAlive());
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!level().isClientSide) {
			CityLife.died(this);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		// what they carry stays theirs
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return target instanceof Player && super.canAttack(target);
	}

	@Override
	public boolean isPushable() {
		return action() == IDLE && super.isPushable();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	// ------------------------------------------------------------------ voices: vanilla's, deeper

	@Override
	public float getVoicePitch() {
		return (age() == 1 ? 1.25f : female() ? 0.86f : 0.68f) + (random.nextFloat() - 0.5f) * 0.08f;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 500;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return action() == SLEEP ? null : SoundEvents.WANDERING_TRADER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.VINDICATOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VINDICATOR_DEATH;
	}
}
