package com.projecthero.mod.coraltemple.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.coraltemple.CoralTempleMod;
import com.projecthero.mod.coraltemple.block.CoralCageBlock;
import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.block.TideSealBlock;
import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the <b>Tide Priestess</b> -- the Coral Temple's boss, on the slim player model (x1.25) in a detailed sea-priestess
 * skin, a trident in hand. 380 health, armour 10. Uses the shared {@link BossThreat} table (no {@code HurtByTargetGoal}):
 * whoever hurts her most takes her attention. Her own boss bar (players within {@value #BAR_RANGE}) and a leash to the
 * sanctum.
 * <ul>
 * <li><b>Water Jets</b> (5-24 blocks, in sight): 0.6 s wind-up, a fan of 3 jets (5 in the second phase), 6 each + shove +
 * Slowness.</li>
 * <li><b>Tidal Wave</b>: 1 s wind-up (a ring of spray at her feet), then a knee-high ring of water rolls out to
 * {@value #WAVE_RADIUS} blocks: 9 + a hard shove outwards. Jump it.</li>
 * <li><b>Coral Cage</b> (within 14, in sight): coral grows round the target's feet and head for 5 s (4 damage). Break out
 * or wait.</li>
 * <li><b>Shrine Healing</b>: below 80% health, while Tide Shrines stand within {@value #SHRINE_RANGE}, she kneels for 3 s
 * and heals 0.75% of her health per shrine every half second. 30 damage interrupts her; breaking the shrines stops it for good.</li>
 * <li><b>High Tide</b> (below half): an announcement, +20% speed, 5-jet fans, faster waves and two cultists (again every 30 s
 * while fewer than three are near).</li>
 * </ul>
 * Death opens every sealed Tide Vault within {@link TideSealBlock#UNSEAL_RADIUS} of her sanctum. Instance state only.
 */
public class TidePriestess extends Monster implements CoralTempleFoe {
	public static final float SCALE = 1.25f;
	public static final double BAR_RANGE = 40.0;
	public static final double LEASH = 22.0;
	public static final double TETHER = 48.0;
	public static final int SHRINE_RANGE = 20;
	public static final double WAVE_RADIUS = 14.0;
	public static final float HEAL_PER_SHRINE = 0.0075f;
	public static final float HEAL_INTERRUPT = 30.0f;

	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(TidePriestess.class, EntityDataSerializers.BYTE);
	public static final byte ACTION_NONE = 0;
	public static final byte ACTION_JET = 1;
	public static final byte ACTION_WAVE = 2;
	public static final byte ACTION_CAGE = 3;
	public static final byte ACTION_HEAL = 4;
	public static final byte ACTION_SUMMON = 5;

	private static final ResourceLocation HIGH_TIDE_SPEED = CoralTempleMod.id("high_tide_speed");

	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(this::busy);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.tide_priestess"),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final Set<Integer> waveHit = new HashSet<>();
	private final List<BlockPos> shrines = new ArrayList<>();
	private BlockPos home;
	private boolean highTide;
	private boolean warnedShrines;
	private int moveTicks;
	private int jetCooldown = 40;
	private int waveCooldown = 120;
	private int cageCooldown = 160;
	private int healCooldown = 100;
	private int summonCooldown = 600;
	private float healDamage;
	private double waveRadius;
	/** Client: the tick the current action started (for the pose). */
	public float actionStartTick;

	public TidePriestess(EntityType<? extends TidePriestess> type, Level level) {
		super(type, level);
		this.xpReward = 150;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 380.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ARMOR_TOUGHNESS, 4.0)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0)
				.add(Attributes.OXYGEN_BONUS, 1024.0) // she never drowns
				.add(Attributes.SCALE, SCALE);
	}

	// ---------------------------------------------------------------- state

	public BossThreat threat() {
		return threat;
	}

	public ServerBossEvent bar() {
		return bar;
	}

	public BlockPos home() {
		return home;
	}

	public void setHome(BlockPos home) {
		this.home = home == null ? null : home.immutable();
	}

	public boolean highTide() {
		return highTide;
	}

	public double waveRadius() {
		return waveRadius;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_NONE);
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	private void setAction(byte a) {
		entityData.set(DATA_ACTION, a);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_ACTION.equals(accessor)) {
			actionStartTick = tickCount;
		}
	}

	public boolean busy() {
		return action() != ACTION_NONE;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true) {
			@Override
			public boolean canUse() {
				return !busy() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return !busy() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		populateDefaultEquipmentSlots(random, difficulty);
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		if (home == null) {
			setHome(blockPosition());
		}
		return out;
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return other instanceof CoralTempleFoe || super.isAlliedTo(other);
	}

	private boolean victim(LivingEntity e) {
		return e.isAlive() && !(e instanceof CoralTempleFoe) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof CoralTempleFoe && source.getEntity() != this) {
			return false;
		}
		float before = getHealth();
		boolean hurt = super.hurt(source, amount);
		if (hurt && !level().isClientSide()) {
			threat.record(source, amount);
			if (action() == ACTION_HEAL) {
				healDamage += Math.max(0f, before - getHealth());
			}
		}
		return hurt;
	}

	// ---------------------------------------------------------------- the brain

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		threat.tick();
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
		}
		if (home != null && tickCount % 40 == 0) {
			leash();
		}
		if (tickCount % 40 == 0) {
			scanShrines(server);
		}
		if (!highTide && getHealth() < getMaxHealth() * 0.5f) {
			enterHighTide(server);
		}
		if (tickCount % 6 == 0) {
			server.sendParticles(ParticleTypes.DRIPPING_WATER, getX(), getY() + getBbHeight() * 0.8, getZ(), 2, 0.4, 0.4, 0.4, 0.0);
		}
		jetCooldown = Math.max(0, jetCooldown - 1);
		waveCooldown = Math.max(0, waveCooldown - 1);
		cageCooldown = Math.max(0, cageCooldown - 1);
		healCooldown = Math.max(0, healCooldown - 1);
		summonCooldown = Math.max(0, summonCooldown - 1);
		if (busy()) {
			moveTicks++;
			getNavigation().stop();
			LivingEntity t = getTarget();
			if (t != null && action() != ACTION_HEAL) {
				getLookControl().setLookAt(t, 30f, 30f);
			}
			tickMove(server, action(), moveTicks);
			return;
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			return;
		}
		double d = distanceTo(t);
		if (healCooldown <= 0 && getHealth() < getMaxHealth() * 0.8f && !shrines.isEmpty()) {
			start(ACTION_HEAL);
		} else if (highTide && summonCooldown <= 0 && cultistsNear(server) < 3) {
			start(ACTION_SUMMON);
		} else if (waveCooldown <= 0 && (d < 9 || playersNear(server, 10) >= 2)) {
			start(ACTION_WAVE);
		} else if (cageCooldown <= 0 && d < 14 && hasLineOfSight(t)) {
			start(ACTION_CAGE);
		} else if (jetCooldown <= 0 && d > 4.5 && d < 24 && hasLineOfSight(t)) {
			start(ACTION_JET);
		}
	}

	/** Starts a move now (test hook too). */
	public void start(byte action) {
		setAction(action);
		moveTicks = 0;
		getNavigation().stop();
		healDamage = 0f;
		waveHit.clear();
		waveRadius = 0;
		SoundEvent s = switch (action) {
			case ACTION_WAVE -> SoundEvents.ELDER_GUARDIAN_CURSE;
			case ACTION_HEAL -> SoundEvents.CONDUIT_AMBIENT;
			case ACTION_CAGE -> SoundEvents.CORAL_BLOCK_PLACE;
			case ACTION_SUMMON -> SoundEvents.CONDUIT_ACTIVATE;
			default -> SoundEvents.DROWNED_SHOOT;
		};
		level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, 1.6f, action == ACTION_WAVE ? 1.4f : 1.0f);
	}

	private void end() {
		setAction(ACTION_NONE);
	}

	private void tickMove(ServerLevel level, byte action, int ticks) {
		LivingEntity t = getTarget();
		switch (action) {
			case ACTION_JET -> {
				Vec3 hand = handPos();
				if (ticks < 12 && ticks % 2 == 0) {
					level.sendParticles(ParticleTypes.SPLASH, hand.x, hand.y, hand.z, 6, 0.2, 0.2, 0.2, 0.05);
				}
				if (ticks == 12 && t != null) {
					fireJets(level, t);
				}
				if (ticks >= 22) {
					end();
					jetCooldown = (highTide ? 40 : 55) + random.nextInt(25);
				}
			}
			case ACTION_WAVE -> {
				if (ticks < 20) {
					ring(level, 1.0 + ticks * 0.1, ParticleTypes.SPLASH, 16);
					if (ticks % 5 == 0) {
						ring(level, 2.2, ParticleTypes.BUBBLE_POP, 18);
					}
				} else {
					if (ticks == 20) {
						waveRadius = 1.2;
						level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 2.0f, 0.6f);
						level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2.0f, 0.5f);
					}
					waveRadius += 0.55;
					rollWave(level);
					if (waveRadius >= WAVE_RADIUS) {
						end();
						waveCooldown = (highTide ? 100 : 150) + random.nextInt(40);
					}
				}
			}
			case ACTION_CAGE -> {
				if (t != null && ticks < 14 && ticks % 2 == 0) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, CoralTempleBlocks.CORAL_CAGE.defaultBlockState()),
							t.getX(), t.getY() + 0.1, t.getZ(), 10, 0.6, 0.05, 0.6, 0.0);
				}
				if (ticks == 14 && t != null && victim(t) && hasLineOfSight(t)) {
					cage(level, t);
				}
				if (ticks >= 20) {
					end();
					cageCooldown = 200 + random.nextInt(60);
					jetCooldown = Math.min(jetCooldown, 10); // a jet at the caged target soon after
				}
			}
			case ACTION_HEAL -> {
				if (ticks == 1 && !warnedShrines) {
					warnedShrines = true;
					tell(level, Component.translatable("entity.projecthero.tide_priestess.shrines").withStyle(s -> s.withColor(CoralTempleMod.COLOUR)));
				}
				if (healDamage >= HEAL_INTERRUPT) {
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 1.6f, 1.3f);
					level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.5, getZ(), 30, 0.6, 0.8, 0.6, 0.3);
					end();
					healCooldown = 200;
					return;
				}
				if (ticks % 10 == 0) {
					int live = liveShrines(level);
					if (live > 0) {
						heal(getMaxHealth() * HEAL_PER_SHRINE * live);
					}
				}
				if (ticks % 2 == 0) {
					shrineStreams(level);
				}
				if (ticks >= 60 || shrines.isEmpty()) {
					end();
					healCooldown = highTide ? 240 : 300;
				}
			}
			case ACTION_SUMMON -> {
				if (ticks % 4 == 0) {
					ring(level, 2.5, ParticleTypes.NAUTILUS, 20);
				}
				if (ticks == 20) {
					for (int i = 0; i < 2; i++) {
						BlockPos spot = blockPosition().offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
						if (!level.getBlockState(spot).isCollisionShapeFullBlock(level, spot)
								&& !level.getBlockState(spot.above()).isCollisionShapeFullBlock(level, spot.above())) {
							TideCultist c = CoralTempleEntityTypes.spawnCultist(level, i == 0 ? TideCultist.Kind.ACOLYTE : TideCultist.Kind.HARPOONER,
									spot, random.nextFloat() * 360f, home == null ? blockPosition() : home, 16);
							if (c != null && t != null) {
								c.setTarget(t);
							}
						}
					}
				}
				if (ticks >= 30) {
					end();
					summonCooldown = 600;
				}
			}
			default -> end();
		}
	}

	private Vec3 handPos() {
		Vec3 look = flatLook();
		return position().add(look.x * 0.6, getBbHeight() * 0.65, look.z * 0.6);
	}

	private Vec3 flatLook() {
		double r = Math.toRadians(getYRot());
		return new Vec3(-Math.sin(r), 0, Math.cos(r));
	}

	/** Fires the jet fan at {@code t} (test hook too). */
	public void fireJets(ServerLevel level, LivingEntity t) {
		Vec3 from = handPos();
		Vec3 aim = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(from).normalize();
		int n = highTide ? 5 : 3;
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians((i - (n - 1) / 2.0) * 12.0);
			Vec3 d = new Vec3(aim.x * Math.cos(a) - aim.z * Math.sin(a), aim.y, aim.x * Math.sin(a) + aim.z * Math.cos(a));
			TideJet.shoot(this, from.add(d.scale(0.6)), d, 1.6f, 6.0f);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1.4f, 1.2f);
	}

	private void ring(ServerLevel level, double r, net.minecraft.core.particles.ParticleOptions p, int n) {
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			level.sendParticles(p, getX() + Math.cos(a) * r, getY() + 0.15, getZ() + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** One tick of the rolling wave: draw the front, hit everyone it reaches once. */
	private void rollWave(ServerLevel level) {
		int n = (int) Math.max(16, waveRadius * 7);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			double x = getX() + Math.cos(a) * waveRadius;
			double z = getZ() + Math.sin(a) * waveRadius;
			level.sendParticles(ParticleTypes.SPLASH, x, getY() + 0.4, z, 2, 0.15, 0.3, 0.15, 0.1);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE_POP, x, getY() + 0.9, z, 1, 0.1, 0.2, 0.1, 0.0);
				level.sendParticles(ParticleTypes.FALLING_WATER, x, getY() + 1.1, z, 1, 0.1, 0.1, 0.1, 0.0);
			}
		}
		AABB box = getBoundingBox().inflate(waveRadius + 1, 2, waveRadius + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::victim)) {
			if (waveHit.contains(e.getId())) {
				continue;
			}
			double dx = e.getX() - getX();
			double dz = e.getZ() - getZ();
			double dist = Math.sqrt(dx * dx + dz * dz);
			if (dist < waveRadius - 0.9 || dist > waveRadius + 0.5) {
				continue;
			}
			double above = e.getY() - getY();
			if (above > 1.0 || above < -2.0) {
				continue; // jumped over it (or below the floor)
			}
			waveHit.add(e.getId());
			if (e.hurt(damageSources().mobAttack(this), 9.0f)) {
				Vec3 out = new Vec3(dx, 0, dz).normalize().scale(1.3);
				e.push(out.x, 0.45, out.z);
				e.hurtMarked = true;
			}
		}
	}

	/** Grows a coral cage round {@code t} (test hook too). Returns how many cage blocks grew. */
	public int cage(ServerLevel level, LivingEntity t) {
		BlockPos feet = t.blockPosition();
		int n = 0;
		for (int dy = 0; dy <= 2; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					boolean wall = dx != 0 || dz != 0;
					if ((dy < 2 && !wall) || (dy == 2 && wall)) {
						continue; // the victim's own column stays open, the roof is one block
					}
					BlockPos p = feet.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					boolean water = s.is(Blocks.WATER);
					if (s.isAir() || water) {
						level.setBlock(p, CoralTempleBlocks.CORAL_CAGE.defaultBlockState().setValue(CoralCageBlock.WATERLOGGED, water), 3);
						n++;
					}
				}
			}
		}
		t.teleportTo(feet.getX() + 0.5, t.getY(), feet.getZ() + 0.5);
		t.hurt(damageSources().mobAttack(this), 4.0f);
		level.playSound(null, feet, SoundEvents.CORAL_BLOCK_PLACE, SoundSource.HOSTILE, 1.6f, 0.6f);
		return n;
	}

	private void scanShrines(ServerLevel level) {
		shrines.clear();
		BlockPos c = home != null ? home : blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-SHRINE_RANGE, -6, -SHRINE_RANGE), c.offset(SHRINE_RANGE, 6, SHRINE_RANGE))) {
			if (level.getBlockState(p).is(CoralTempleBlocks.TIDE_SHRINE)) {
				shrines.add(p.immutable());
			}
		}
	}

	/** Shrines still standing (drops broken ones). Test hook too. */
	public int liveShrines(ServerLevel level) {
		shrines.removeIf(p -> !level.getBlockState(p).is(CoralTempleBlocks.TIDE_SHRINE));
		return shrines.size();
	}

	/** Test hook: re-reads the shrines round her home now. */
	public int rescanShrines(ServerLevel level) {
		scanShrines(level);
		return shrines.size();
	}

	private void shrineStreams(ServerLevel level) {
		Vec3 to = position().add(0, getBbHeight() * 0.6, 0);
		for (BlockPos p : shrines) {
			Vec3 from = Vec3.atCenterOf(p);
			Vec3 step = to.subtract(from);
			double f = ((tickCount % 10) / 10.0);
			for (int i = 0; i < 4; i++) {
				Vec3 q = from.add(step.scale(Math.min(1.0, f + i * 0.25) % 1.0));
				level.sendParticles(ParticleTypes.GLOW, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.0);
				level.sendParticles(ParticleTypes.BUBBLE, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.9, getZ(), 1, 0.4, 0.3, 0.4, 0.0);
	}

	private void enterHighTide(ServerLevel level) {
		highTide = true;
		bar.setColor(BossEvent.BossBarColor.PURPLE);
		bar.setName(Component.translatable("entity.projecthero.tide_priestess.high_tide"));
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null && !speed.hasModifier(HIGH_TIDE_SPEED)) {
			speed.addPermanentModifier(new AttributeModifier(HIGH_TIDE_SPEED, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
		tell(level, Component.translatable("entity.projecthero.tide_priestess.high_tide.announce").withStyle(s -> s.withColor(CoralTempleMod.COLOUR)));
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0f, 0.7f);
		summonCooldown = 0;
	}

	/** Test hook. */
	public void forceHighTide() {
		if (level() instanceof ServerLevel server && !highTide) {
			enterHighTide(server);
		}
	}

	private int cultistsNear(ServerLevel level) {
		return level.getEntitiesOfClass(TideCultist.class, getBoundingBox().inflate(20), TideCultist::isAlive).size();
	}

	private int playersNear(ServerLevel level, double r) {
		return level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(r), this::victim).size();
	}

	private void tell(ServerLevel level, Component msg) {
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE) {
				p.sendSystemMessage(msg);
			}
		}
	}

	private void refreshViewers(ServerLevel level) {
		viewers.removeIf(p -> {
			boolean keep = p.isAlive() && !p.isRemoved() && p.level() == level && p.distanceToSqr(this) <= (BAR_RANGE + 8) * (BAR_RANGE + 8);
			if (!keep) {
				bar.removePlayer(p);
			}
			return !keep;
		});
		for (ServerPlayer p : level.players()) {
			if (!viewers.contains(p) && !p.isSpectator() && p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE) {
				viewers.add(p);
				bar.addPlayer(p);
			}
		}
	}

	private void leash() {
		double d = Math.sqrt(distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5));
		LivingEntity t = getTarget();
		boolean engaged = t != null && t.isAlive() && t.distanceToSqr(this) < 16 * 16;
		if (d > TETHER) {
			moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, getYRot(), 0f);
			getNavigation().stop();
			setTarget(null);
			threat.clear();
		} else if (d > LEASH && !engaged) {
			getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
		}
	}

	// ---------------------------------------------------------------- death / bookkeeping

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.NAUTILUS, getX(), getY() + 1.5, getZ(), 120, 1.0, 1.4, 1.0, 0.6);
			server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1.0, getZ(), 120, 1.4, 1.0, 1.4, 0.3);
			int opened = TideSealBlock.unsealNear(server, home != null ? home : blockPosition(), TideSealBlock.UNSEAL_RADIUS);
			tell(server, Component.translatable(opened > 0 ? "entity.projecthero.tide_priestess.defeated" : "entity.projecthero.tide_priestess.defeated_plain")
					.withStyle(s -> s.withColor(CoralTempleMod.COLOUR)));
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		viewers.remove(player);
		bar.removePlayer(player);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		bar.removeAllPlayers();
		viewers.clear();
		super.remove(reason);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ELDER_GUARDIAN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.DROWNED_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ELDER_GUARDIAN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.5f;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.put("TempleHome", NbtUtils.writeBlockPos(home));
		}
		tag.putBoolean("HighTide", highTide);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		home = NbtUtils.readBlockPos(tag, "TempleHome").orElse(null);
		highTide = tag.getBoolean("HighTide");
		if (highTide) {
			bar.setColor(BossEvent.BossBarColor.PURPLE);
			bar.setName(Component.translatable("entity.projecthero.tide_priestess.high_tide"));
		}
	}
}
