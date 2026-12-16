package com.projecthero.mod.subpen.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.subpen.SubPenClearing;
import com.projecthero.mod.subpen.SubPenGuards;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;
import com.projecthero.mod.syndicate.entity.SyndicateEnforcer;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7: <b>Commander Varga</b>, the Sunken Submarine Pen's boss -- a cyborg diver (x{@link #SCALE}, player model in
 * a detailed skin: black wetsuit, steel arm, brass diving helmet with a red visor) holding the command bunker with a
 * harpoon gun. {@link #MAX_HEALTH} health, armour 12.
 * <ul>
 * <li><b>Harpoon</b> (5-22 blocks, in sight): aims 0.6 s, then a harpoon flies {@link #HARPOON_SPEED} blocks a tick;
 * 8 damage and you are reeled in for 0.7 s (Slowness II). Walls stop it.</li>
 * <li><b>Depth Charge</b> (4-16, in sight): lobs a charge (three in phase 2) that lands, flashes a red ring for
 * {@link #CHARGE_FUSE} ticks and bursts: up to 12 within {@link #CHARGE_RADIUS}, a throw.</li>
 * <li><b>Sonar Pulse</b> (someone within 7, or two players within 9): a 1 s rising whine and rings, then a pulse --
 * everyone within {@link #SONAR_RADIUS} with a clear line takes 4 and is stunned (Slowness IV 2 s, Nausea, Mining
 * Fatigue, a flash of Darkness).</li>
 * <li><b>All Hands</b> (at 2/3 and 1/3 health): a klaxon; two salvage mercenaries and a drowned sailor join in.</li>
 * <li><b>Battle Stations</b> (half health): the bar turns red, he speeds up, cooldowns x0.7, three charges a throw.</li>
 * </ul>
 * Shared {@link BossThreat} threat table (hurt-by removed, switches targets), boss bar within {@link #BAR_RANGE},
 * leashed to his bunker. His death opens the Commander's Strongbox ({@link SubPenClearing#bossDefeated}).
 * Transient move state lives on the entity; nothing static.
 */
public class SubCommanderBoss extends SyndicateEnforcer {
	public static final float SCALE = 1.35f;
	public static final double MAX_HEALTH = 440.0;
	public static final double BAR_RANGE = 44.0;
	public static final double LEASH = 15.0;
	public static final double TETHER = 34.0;
	public static final double HARPOON_SPEED = 1.6;
	public static final double HARPOON_RANGE = 24.0;
	public static final int CHARGE_FUSE = 30;
	public static final double CHARGE_RADIUS = 4.0;
	public static final double SONAR_RADIUS = 9.0;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_HARPOON = 1;
	public static final byte MOVE_CHARGE = 2;
	public static final byte MOVE_SONAR = 3;

	static final int HARPOON_AIM = 12;
	static final int CHARGE_WIND = 10;
	static final int CHARGE_FLIGHT = 18;
	static final int SONAR_CHARGE = 20;
	private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.2f, 0.12f), 1.5f);
	private static final DustParticleOptions TEAL = new DustParticleOptions(new Vector3f(0.25f, 0.9f, 0.95f), 1.2f);

	private final BossThreat threat = new BossThreat(this).range(40).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.sub_commander").withStyle(ChatFormatting.AQUA),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private BlockPos home;
	private boolean phase2;
	private int crewCalls;
	private boolean reported;

	byte move;
	int moveTicks;
	int harpoonCd = 40;
	int chargeCd = 80;
	int sonarCd = 120;
	int gap;
	private int movesUsed;
	// harpoon
	private Vec3 harpoonPos;
	private Vec3 harpoonDir;
	private double harpoonTravel;
	private LivingEntity reeled;
	private int reelTicks;
	private int harpoonHits;
	// depth charges: thrown arcs and armed charges on the floor
	private final List<Vec3> chargeTargets = new ArrayList<>();
	private final List<double[]> armed = new ArrayList<>();

	public SubCommanderBoss(EntityType<? extends SubCommanderBoss> type, Level level) {
		super(type, level);
		this.xpReward = 150;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.ATTACK_KNOCKBACK, 0.6)
				.add(Attributes.ARMOR, 12.0)
				.add(Attributes.ARMOR_TOUGHNESS, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.FOLLOW_RANGE, 36.0)
				.add(Attributes.STEP_HEIGHT, 1.0)
				.add(Attributes.SCALE, SCALE);
	}

	@Override
	protected SyndicateSkin defaultSkin() {
		return SyndicateSkin.SUB_PEN_COMMANDER;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setSkin(SyndicateSkin.SUB_PEN_COMMANDER);
		arm(new ItemStack(Items.CROSSBOW));
		return out;
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.removeAllGoals(g -> g instanceof HurtByTargetGoal); // the threat table picks targets
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(1, new MovesGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
	}

	// ---------------------------------------------------------------- state

	public BlockPos home() {
		return home;
	}

	public void setHome(BlockPos home) {
		this.home = home == null ? null : home.immutable();
		if (home != null) {
			restrictTo(home, (int) LEASH);
		}
	}

	/** Test seam: true if a hurt-by target goal is still registered (it should not be: the threat table picks). */
	public boolean usesHurtByTarget() {
		return targetSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof HurtByTargetGoal);
	}

	public BossThreat threat() {
		return threat;
	}

	public ServerBossEvent bar() {
		return bar;
	}

	public boolean phase2() {
		return phase2;
	}

	public int crewCalls() {
		return crewCalls;
	}

	public byte move() {
		return move;
	}

	public int movesUsed() {
		return movesUsed;
	}

	public int armedCharges() {
		return armed.size();
	}

	/** Test seam: harpoons that struck someone. */
	public int harpoonHits() {
		return harpoonHits;
	}

	public LivingEntity reeled() {
		return reelTicks > 0 ? reeled : null;
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server && isAlive()) {
			threat.record(source, amount);
			float f = getHealth() / getMaxHealth();
			if (!phase2 && f <= 0.5f) {
				enterPhase2(server);
			}
			if ((crewCalls == 0 && f <= 2f / 3f) || (crewCalls == 1 && f <= 1f / 3f)) {
				callCrew(server);
			}
		}
		return hurt;
	}

	/** Battle Stations (half health). */
	public void enterPhase2(ServerLevel level) {
		if (phase2) {
			return;
		}
		phase2 = true;
		bar.setColor(BossEvent.BossBarColor.RED);
		bar.setName(Component.translatable("entity.projecthero.sub_commander").append(" ")
				.append(Component.translatable("projecthero.sub_pen.boss.enraged")).withStyle(ChatFormatting.RED));
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.setBaseValue(0.31);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5f, 0.8f);
		Component msg = Component.translatable("projecthero.sub_pen.boss.phase2").withStyle(ChatFormatting.RED);
		for (ServerPlayer p : SubPenClearing.playersNear(level, blockPosition(), 48)) {
			p.displayClientMessage(msg, false);
		}
	}

	/** All Hands: two mercenaries and a drowned sailor join the fight. Returns how many arrived. */
	public int callCrew(ServerLevel level) {
		crewCalls++;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2.5f, 0.7f);
		BlockPos centre = home != null ? home : blockPosition();
		var players = SubPenClearing.playersNear(level, centre, 36);
		int near = level.getEntitiesOfClass(Mob.class, new AABB(centre).inflate(20), m -> m != this && m.isAlive() && SubPenGuards.isGuard(m)).size();
		int n = 0;
		SubPenGuards.Role[] crew = { SubPenGuards.Role.MERC, SubPenGuards.Role.MERC, SubPenGuards.Role.SAILOR };
		for (SubPenGuards.Role role : crew) {
			if (near + n >= 8) {
				break;
			}
			BlockPos spot = SubPenGuards.findSpot(level, centre, 4, 9, random, false);
			if (spot == null) {
				continue;
			}
			Mob m = SubPenGuards.spawn(level, role, spot, random.nextFloat() * 360f, 16);
			if (m != null) {
				n++;
				level.sendParticles(ParticleTypes.BUBBLE_POP, m.getX(), m.getY() + 1, m.getZ(), 16, 0.3, 0.6, 0.3, 0.05);
				if (!players.isEmpty()) {
					m.setTarget(players.get(random.nextInt(players.size())));
				}
			}
		}
		Component msg = Component.translatable("projecthero.sub_pen.boss.crew").withStyle(ChatFormatting.GOLD);
		for (ServerPlayer p : players) {
			p.displayClientMessage(msg, true);
		}
		return n;
	}

	private int cd(int base, int spread) {
		int v = base + random.nextInt(spread);
		return phase2 ? (int) (v * 0.7f) : v;
	}

	// ---------------------------------------------------------------- tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		threat.tick();
		if (harpoonCd > 0) {
			harpoonCd--;
		}
		if (chargeCd > 0) {
			chargeCd--;
		}
		if (sonarCd > 0) {
			sonarCd--;
		}
		if (gap > 0) {
			gap--;
		}
		tickHarpoonFlight(server);
		tickReel(server);
		tickArmed(server);
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
		}
		if (home != null && tickCount % 40 == 0) {
			leash();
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
		boolean engaged = t != null && t.isAlive() && t.distanceToSqr(this) < 12 * 12;
		if (d > TETHER) {
			moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, getYRot(), 0f);
			getNavigation().stop();
			setTarget(null);
			threat.clear();
		} else if (d > LEASH && !engaged) {
			getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel server) {
			bar.removeAllPlayers();
			viewers.clear();
			if (!reported) {
				reported = true;
				SubPenClearing.bossDefeated(server, home != null ? home : blockPosition());
			}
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

	// ---------------------------------------------------------------- moves

	static boolean victim(LivingEntity e, LivingEntity self) {
		return e != self && e.isAlive() && !(e instanceof SyndicateCriminal) && !(e instanceof DrownedSailor)
				&& !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	private void begin(byte which) {
		move = which;
		moveTicks = 0;
		movesUsed++;
		getNavigation().stop();
	}

	/** Starts aiming the harpoon at the current target now (test / harness hook too). */
	public void startHarpoon() {
		begin(MOVE_HARPOON);
		setAction(ACTION_AIM);
	}

	/** Starts a depth-charge toss at the current target (or 6 blocks ahead) now. */
	public void startCharge() {
		begin(MOVE_CHARGE);
		chargeTargets.clear();
		LivingEntity t = getTarget();
		Vec3 at = t != null ? t.position() : position().add(getViewVector(1f).multiply(6, 0, 6));
		chargeTargets.add(at);
		if (phase2) {
			Vec3 side = new Vec3(-(at.z - getZ()), 0, at.x - getX());
			side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize().scale(3.5);
			chargeTargets.add(at.add(side));
			chargeTargets.add(at.subtract(side));
		}
		setAction(ACTION_WINDUP);
	}

	/** Starts charging the Sonar Pulse now. */
	public void startSonar() {
		begin(MOVE_SONAR);
		setAction(ACTION_WINDUP);
		if (level() instanceof ServerLevel server) {
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.0f, 1.2f);
		}
	}

	void endMove() {
		switch (move) {
			case MOVE_HARPOON -> harpoonCd = cd(90, 40);
			case MOVE_CHARGE -> chargeCd = cd(130, 50);
			case MOVE_SONAR -> sonarCd = cd(170, 60);
			default -> {
			}
		}
		move = MOVE_NONE;
		moveTicks = 0;
		gap = phase2 ? 12 : 20;
		setAction(ACTION_NONE);
	}

	void tickMove(ServerLevel level) {
		moveTicks++;
		switch (move) {
			case MOVE_HARPOON -> tickHarpoonAim(level);
			case MOVE_CHARGE -> tickChargeToss(level);
			case MOVE_SONAR -> tickSonar(level);
			default -> endMove();
		}
	}

	private void tickHarpoonAim(ServerLevel level) {
		getNavigation().stop();
		LivingEntity t = getTarget();
		if (t != null) {
			getLookControl().setLookAt(t, 60f, 60f);
		}
		if (moveTicks == 4) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.HOSTILE, 1.2f, 0.7f);
		}
		if (moveTicks >= HARPOON_AIM) {
			Vec3 from = getEyePosition().add(getViewVector(1f).scale(0.8));
			Vec3 to = t != null ? t.position().add(0, t.getBbHeight() * 0.55, 0) : from.add(getViewVector(1f).scale(10));
			fireHarpoon(level, from, to);
			endMove();
		}
	}

	/** Fires a harpoon from {@code from} toward {@code to} (test hook too). */
	public void fireHarpoon(ServerLevel level, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		harpoonDir = d.lengthSqr() < 1.0e-4 ? getViewVector(1f) : d.normalize();
		harpoonPos = from;
		harpoonTravel = 0;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1.6f, 0.6f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.2f, 0.8f);
	}

	public boolean harpoonFlying() {
		return harpoonPos != null;
	}

	private void tickHarpoonFlight(ServerLevel level) {
		if (harpoonPos == null) {
			return;
		}
		Vec3 next = harpoonPos.add(harpoonDir.scale(HARPOON_SPEED));
		// the line back to the gun, and the head
		Vec3 gun = getEyePosition();
		int dots = (int) Math.min(24, gun.distanceTo(next) * 1.5);
		for (int i = 0; i < dots; i++) {
			Vec3 p = gun.lerp(next, i / (double) dots);
			level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, next.x, next.y, next.z, 2, 0.05, 0.05, 0.05, 0.0);
		List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, new AABB(harpoonPos, next).inflate(0.8), e -> victim(e, this));
		if (!hits.isEmpty()) {
			LivingEntity hit = hits.get(0);
			hit.hurt(damageSources().mobAttack(this), 8f);
			hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
			reeled = hit;
			harpoonHits++;
			reelTicks = 14;
			level.playSound(null, hit.getX(), hit.getY(), hit.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.HOSTILE, 1.4f, 0.8f);
			harpoonPos = null;
			return;
		}
		harpoonTravel += HARPOON_SPEED;
		if (level.clip(new ClipContext(harpoonPos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK
				|| harpoonTravel > HARPOON_RANGE) {
			level.playSound(null, next.x, next.y, next.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1.0f, 0.8f);
			harpoonPos = null;
			return;
		}
		harpoonPos = next;
	}

	private void tickReel(ServerLevel level) {
		if (reelTicks <= 0 || reeled == null) {
			return;
		}
		if (!reeled.isAlive() || reeled.distanceToSqr(this) < 2.5 * 2.5) {
			reelTicks = 0;
			reeled = null;
			return;
		}
		reelTicks--;
		Vec3 pull = position().add(0, 0.5, 0).subtract(reeled.position()).normalize().scale(0.55);
		reeled.setDeltaMovement(pull.x, Math.max(pull.y, 0.05), pull.z);
		reeled.hurtMarked = true;
		Vec3 a = getEyePosition();
		Vec3 b = reeled.position().add(0, reeled.getBbHeight() * 0.5, 0);
		for (int i = 0; i < 10; i++) {
			Vec3 p = a.lerp(b, i / 10.0);
			level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	private void tickChargeToss(ServerLevel level) {
		getNavigation().stop();
		if (chargeTargets.isEmpty()) {
			endMove();
			return;
		}
		Vec3 aim = chargeTargets.get(0);
		getLookControl().setLookAt(aim.x, aim.y + 1, aim.z);
		if (moveTicks == CHARGE_WIND) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.2f, 0.5f);
		}
		Vec3 from = position().add(0, 1.6 * SCALE, 0);
		if (moveTicks > CHARGE_WIND && moveTicks < CHARGE_WIND + CHARGE_FLIGHT) {
			double k = (moveTicks - CHARGE_WIND) / (double) CHARGE_FLIGHT;
			for (Vec3 t : chargeTargets) {
				Vec3 p = from.lerp(t.add(0, 0.2, 0), k).add(0, Math.sin(k * Math.PI) * 3.0, 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
				level.sendParticles(RED, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
		if (moveTicks >= CHARGE_WIND + CHARGE_FLIGHT) {
			for (Vec3 t : chargeTargets) {
				armCharge(level, t);
			}
			chargeTargets.clear();
			endMove();
		}
	}

	/** A depth charge lands at {@code at} and starts its fuse (test hook too). */
	public void armCharge(ServerLevel level, Vec3 at) {
		if (armed.size() >= 6) {
			return;
		}
		armed.add(new double[] { at.x, at.y, at.z, CHARGE_FUSE });
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.8f, 0.6f);
	}

	private void tickArmed(ServerLevel level) {
		for (int i = armed.size() - 1; i >= 0; i--) {
			double[] c = armed.get(i);
			c[3]--;
			if ((int) c[3] % 3 == 0) {
				for (int k = 0; k < 14; k++) {
					double a = k * Math.PI * 2 / 14;
					level.sendParticles(RED, c[0] + Math.cos(a) * CHARGE_RADIUS * 0.8, c[1] + 0.15, c[2] + Math.sin(a) * CHARGE_RADIUS * 0.8, 1, 0, 0, 0, 0);
				}
				level.sendParticles(ParticleTypes.SMOKE, c[0], c[1] + 0.3, c[2], 1, 0.05, 0.05, 0.05, 0.0);
			}
			if ((int) c[3] % 8 == 0) {
				level.playSound(null, c[0], c[1], c[2], SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1.4f, 1.6f);
			}
			if (c[3] <= 0) {
				armed.remove(i);
				chargeBurst(level, new Vec3(c[0], c[1], c[2]));
			}
		}
	}

	/** A depth charge bursts at {@code at}. Returns how many were caught. */
	public int chargeBurst(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2f, 0.7f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.4, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 0.5, at.z, 40, 1.4, 0.8, 1.4, 0.1);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(CHARGE_RADIUS), e -> victim(e, this))) {
			double d = e.position().distanceTo(at);
			if (d > CHARGE_RADIUS) {
				continue;
			}
			e.hurt(damageSources().explosion(this, this), (float) Math.max(4.0, 12.0 * (1.0 - d / (CHARGE_RADIUS + 1.0))));
			Vec3 push = e.position().subtract(at).multiply(1, 0, 1);
			push = push.lengthSqr() < 1.0e-4 ? Vec3.ZERO : push.normalize();
			e.push(push.x * 0.8, 0.6, push.z * 0.8);
			e.hurtMarked = true;
			n++;
		}
		return n;
	}

	private void tickSonar(ServerLevel level) {
		getNavigation().stop();
		if (moveTicks % 4 == 0) {
			double r = 1.0 + moveTicks * (SONAR_RADIUS / SONAR_CHARGE);
			for (int k = 0; k < 24; k++) {
				double a = k * Math.PI * 2 / 24;
				level.sendParticles(TEAL, getX() + Math.cos(a) * r, getY() + 1.2, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
			}
		}
		if (moveTicks >= SONAR_CHARGE) {
			pulse(level);
			endMove();
		}
	}

	/** The Sonar Pulse goes off. Returns how many were stunned. */
	public int pulse(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 1.3f);
		level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.3, getZ(), 1, 0, 0, 0, 0);
		Vec3 eye = getEyePosition();
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SONAR_RADIUS), e -> victim(e, this))) {
			if (e.distanceToSqr(this) > SONAR_RADIUS * SONAR_RADIUS) {
				continue;
			}
			if (level.clip(new ClipContext(eye, e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK) {
				continue;
			}
			e.hurt(damageSources().sonicBoom(this), 4f);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3), this);
			e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 1), this);
			e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0), this);
			e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0), this);
			e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
			e.hurtMarked = true;
			n++;
		}
		return n;
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.put("CommanderHome", NbtUtils.writeBlockPos(home));
		}
		tag.putBoolean("Phase2", phase2);
		tag.putInt("CrewCalls", crewCalls);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setHome(NbtUtils.readBlockPos(tag, "CommanderHome").orElse(null));
		crewCalls = tag.getInt("CrewCalls");
		if (tag.getBoolean("Phase2")) {
			phase2 = true;
			bar.setColor(BossEvent.BossBarColor.RED);
		}
	}

	/** The moves as one goal above the melee, so they never overlap. */
	static final class MovesGoal extends Goal {
		private final SubCommanderBoss mob;

		MovesGoal(SubCommanderBoss mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (mob.move != MOVE_NONE) {
				return true;
			}
			LivingEntity t = mob.getTarget();
			if (t == null || !t.isAlive() || mob.gap > 0) {
				return false;
			}
			double d = mob.distanceTo(t);
			boolean sees = mob.getSensing().hasLineOfSight(t);
			if (mob.sonarCd <= 0 && (d <= 7 || mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(SONAR_RADIUS),
					p -> victim(p, mob)).size() >= 2)) {
				mob.startSonar();
				return true;
			}
			if (mob.chargeCd <= 0 && d >= 4 && d <= 16 && sees && mob.random.nextInt(2) == 0) {
				mob.startCharge();
				return true;
			}
			if (mob.harpoonCd <= 0 && d >= 5 && d <= 22 && sees) {
				mob.startHarpoon();
				return true;
			}
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return mob.move != MOVE_NONE && mob.isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (mob.level() instanceof ServerLevel level) {
				mob.tickMove(level);
			}
		}

		@Override
		public void stop() {
			if (mob.move != MOVE_NONE) {
				mob.endMove();
			}
		}
	}
}
