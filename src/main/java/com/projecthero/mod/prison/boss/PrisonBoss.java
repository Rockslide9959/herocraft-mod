package com.projecthero.mod.prison.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Vector3f;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.prison.PrisonAllies;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison: what the prison's escaped villains share (Ironjaw, Livewire, Mesmera and Subject Zero).
 * All on the player model with their own skin (Subject Zero scaled up), so no GeckoLib body.
 * <ul>
 * <li>the shared <b>threat table</b> ({@link BossThreat}; no {@code HurtByTargetGoal}): whoever hurts it most takes its
 * attention, held while a move runs;</li>
 * <li>a <b>boss bar</b> for players within {@link #BAR_RANGE};</li>
 * <li>a <b>home</b> (its arena, saved): past {@link #LEASH} with nobody to fight it walks back, past {@link #TETHER} it is
 * put back;</li>
 * <li>a <b>second phase</b> below half health ({@link #phase2()}: an announcement, a red "(enraged)" bar, +20% speed and
 * the boss's own extra move);</li>
 * <li>a tiny <b>move system</b> like the hideout mini-bosses: one synced action byte (the renderer poses from it), a
 * per-move tick counter, melee only while no move runs.</li>
 * </ul>
 * No static state; instance fields only.
 */
public abstract class PrisonBoss extends Monster {
	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(PrisonBoss.class, EntityDataSerializers.BYTE);
	public static final byte ACTION_NONE = 0;
	public static final double BAR_RANGE = 40.0;
	public static final double LEASH = 24.0;
	public static final double TETHER = 64.0;
	private static final net.minecraft.resources.ResourceLocation ENRAGE_ID = com.projecthero.mod.ProjectHeroMod.id("prison_enraged");

	protected final BossThreat threat;
	protected final ServerBossEvent bar;
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final BossEvent.BossBarColor colour;
	protected BlockPos home;
	protected boolean phase2;
	protected int moveTicks;
	/** Client: the tick the current action started (for the pose). */
	public float actionStartTick;

	protected PrisonBoss(EntityType<? extends PrisonBoss> type, Level level, BossEvent.BossBarColor colour) {
		super(type, level);
		this.colour = colour;
		this.threat = new BossThreat(this).range(48).holdWhile(this::busy);
		this.bar = new ServerBossEvent(type.getDescription(), colour, BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = 150;
		setPersistenceRequired();
	}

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

	public boolean phase2() {
		return phase2;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_NONE);
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	protected void setAction(byte a) {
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
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return PrisonAllies.isPrisoner(other) || super.isAlliedTo(other);
	}

	/** A valid victim for an area move: alive, not a prisoner, not a creative / spectator player. */
	protected boolean victim(LivingEntity e) {
		return e != this && e.isAlive() && !PrisonAllies.isPrisoner(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
				&& (e instanceof Player || e instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame()
						|| e instanceof net.minecraft.world.entity.animal.IronGolem || e == getTarget());
	}

	/** Victims within {@code radius} of {@code centre}. */
	protected List<LivingEntity> victimsNear(Vec3 centre, double radius) {
		return new ArrayList<>(level().getEntitiesOfClass(LivingEntity.class,
				new net.minecraft.world.phys.AABB(centre, centre).inflate(radius, 3, radius),
				e -> victim(e) && e.position().distanceTo(centre) <= radius + e.getBbWidth() * 0.5));
	}

	/** Hurts {@code e} for {@code dmg} as this boss's attack and throws it {@code push} away from {@code from} (+{@code up}). */
	protected boolean strike(LivingEntity e, float dmg, Vec3 from, double push, double up) {
		boolean hit = e.hurt(damageSources().mobAttack(this), dmg);
		if (hit && (push > 0 || up > 0)) {
			Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
			d = d.lengthSqr() < 1e-4 ? flatLook() : d.normalize();
			e.push(d.x * push, up, d.z * push);
			e.hurtMarked = true;
		}
		return hit;
	}

	/** A ring of coloured dust (a telegraph). */
	protected void ring(ServerLevel level, Vec3 centre, double radius, int rgb, int points) {
		DustParticleOptions dust = dust(rgb, 1.4f);
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			level.sendParticles(dust, centre.x + Math.cos(a) * radius, centre.y + 0.1, centre.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
		}
	}

	protected static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
	}

	/** Damage multiplier for incoming hits. */
	protected float incoming(DamageSource source, float amount) {
		return amount;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() != null && source.getEntity() != this && PrisonAllies.isPrisoner(source.getEntity())) {
			return false;
		}
		boolean hurt = super.hurt(source, incoming(source, amount));
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (!phase2 && getHealth() <= getMaxHealth() * 0.5f && isAlive()) {
				enterPhase2(server);
			}
		}
		return hurt;
	}

	/** Below half health: the announcement, the red bar, +20% speed, then the boss's own {@link #onPhase2}. Test hook too. */
	public void enterPhase2(ServerLevel level) {
		if (phase2) {
			return;
		}
		phase2 = true;
		applyEnrage();
		bar.setColor(BossEvent.BossBarColor.RED);
		bar.setName(getType().getDescription().copy().append(Component.translatable("projecthero.prison.enraged")));
		Component line = Component.translatable("projecthero.prison.phase2." + getType().builtInRegistryHolder().key().location().getPath())
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) < BAR_RANGE * BAR_RANGE)) {
			p.displayClientMessage(line, false);
		}
		onPhase2(level);
	}

	private void applyEnrage() {
		AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null && !speed.hasModifier(ENRAGE_ID)) {
			speed.addPermanentModifier(new AttributeModifier(ENRAGE_ID, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	protected void onPhase2(ServerLevel level) {
	}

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
		ambient(server);
		tickCooldowns();
		if (busy()) {
			moveTicks++;
			getNavigation().stop();
			LivingEntity t = getTarget();
			if (t != null && lockLook()) {
				getLookControl().setLookAt(t, 30f, 30f);
			}
			tickMove(server, action(), moveTicks);
			return;
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			return;
		}
		byte next = chooseMove(server, t, distanceTo(t));
		if (next != ACTION_NONE) {
			start(next);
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

	/** Starts a move now (test hook too). */
	public void start(byte action) {
		setAction(action);
		moveTicks = 0;
		getNavigation().stop();
		onStart(action);
	}

	protected void end() {
		setAction(ACTION_NONE);
	}

	/** Whether the boss keeps facing its target during a move (a charge does not). */
	protected boolean lockLook() {
		return true;
	}

	protected abstract void tickCooldowns();

	/** The move to start now, or {@link #ACTION_NONE}. */
	protected abstract byte chooseMove(ServerLevel level, LivingEntity target, double distance);

	protected void onStart(byte action) {
	}

	protected abstract void tickMove(ServerLevel level, byte action, int ticks);

	/** Idle particles. */
	protected void ambient(ServerLevel level) {
	}

	/** Horizontal look direction (yaw), normalised. */
	protected Vec3 flatLook() {
		double r = Math.toRadians(getYRot());
		return new Vec3(-Math.sin(r), 0, Math.cos(r));
	}

	/** Called once when it dies (after loot). */
	protected void onDefeated(ServerLevel level) {
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			Component line = Component.translatable("projecthero.prison.defeated", getDisplayName()).withStyle(ChatFormatting.GOLD);
			for (ServerPlayer p : server.getPlayers(p -> p.distanceToSqr(this) < 64 * 64)) {
				p.displayClientMessage(line, false);
			}
			onDefeated(server);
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
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.put("PrisonHome", NbtUtils.writeBlockPos(home));
		}
		tag.putBoolean("Phase2", phase2);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		home = NbtUtils.readBlockPos(tag, "PrisonHome").orElse(null);
		phase2 = tag.getBoolean("Phase2");
		if (phase2) {
			applyEnrage();
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(getType().getDescription().copy().append(Component.translatable("projecthero.prison.enraged")));
		} else {
			bar.setColor(colour);
		}
	}
}
