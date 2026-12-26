package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.item.TenRingsItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the <b>Temple Master</b>, who keeps the Ten Rings. He waits in the middle of his courtyard and nobody can hurt him
 * there. Right-click: he tells the rules. Right-click again: the fight. Everyone in it has their powers off; whoever would die is put
 * outside the gate, healed, with everything they had; walking out ends it too. Others may join the same way. Beaten, he gives the
 * rings to the one who asked for the fight and rests for {@link #REST} ticks before he takes on the next.
 *
 * <p>He fights with Shang-Chi's own clips ({@link ShangAnim}); at half health the rings leave their pedestal for his arms. The shared
 * {@link BossThreat} table picks whom he goes for. The trial lives in him; only who is in one is also kept in {@link MasterTrial}.
 */
public class TempleMaster extends PathfinderMob {
	public static final int WAITING = 0, FIGHTING = 1, RESTING = 2;
	public static final double HEALTH = 260, COURT = 15.5;
	/** One blow takes at most this much off him. */
	public static final float MOST = 20f;
	public static final int REST = 24000;
	private static final float PALM = 12f, LEAP = 10f, THROWN = 8f, SHOT = 6f;
	public static final int SHOT_FLY = 8, SHOT_BACK = 9;
	public static final double SHOT_RANGE = 15;

	private static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> RINGS = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> GAVE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<BlockPos> PEDESTAL = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BLOCK_POS);

	private enum Act {
		NONE, COMBO, PALM, LEAP, COUNTER, SHOTS
	}

	private final BossThreat threat = new BossThreat(this).range(40).holdWhile(() -> this.act != Act.NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.temple_master"), BossEvent.BossBarColor.RED,
			BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<UUID> fighters = new LinkedHashSet<>();
	private final Map<UUID, Long> told = new HashMap<>(), outside = new HashMap<>();
	private final Set<UUID> struck = new HashSet<>();
	private UUID starter;
	private BlockPos home, gate;
	private float homeYaw;
	private long restUntil;
	private Act act = Act.NONE, before = Act.NONE;
	private int actTick, step, stepAt, pause, counterCd, leapCd, palmCd, shotCd;
	private boolean wind;
	private Vec3 line = Vec3.ZERO;
	/** Client: when the clip now playing began, on whatever clock the renderer uses. */
	public double animSeen = -1;
	public int animSeenId, animWas;
	public double ringsSeen = -1;

	public TempleMaster(EntityType<? extends TempleMaster> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 6)
				.add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.SAFE_FALL_DISTANCE, 1000);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ANIM, 0).define(MODE, WAITING).define(RINGS, false).define(GAVE, false).define(AIM, new Vector3f()).define(PEDESTAL, BlockPos.ZERO);
	}

	// ================================================================ what the client reads

	/** The clip, with a counter above it so that the same one twice is seen twice. */
	public int animKey() {
		return entityData.get(ANIM);
	}

	public int anim() {
		return animKey() & 255;
	}

	public int mode() {
		return entityData.get(MODE);
	}

	/** The rings are on his arms (else on their pedestal). */
	public boolean ringed() {
		return entityData.get(RINGS);
	}

	/** He has just given them away: the pedestal is empty until he has rested. */
	public boolean gave() {
		return entityData.get(GAVE);
	}

	public Vec3 aim() {
		return new Vec3(entityData.get(AIM));
	}

	public BlockPos pedestal() {
		return entityData.get(PEDESTAL);
	}

	// ================================================================ his place

	public void settle(BlockPos home, float yaw, BlockPos gate, BlockPos pedestal) {
		this.home = home.immutable();
		this.homeYaw = yaw;
		this.gate = gate.immutable();
		entityData.set(PEDESTAL, pedestal.immutable());
	}

	public BlockPos home() {
		return home == null ? blockPosition() : home;
	}

	/** In the courtyard: within {@link #COURT} blocks of its middle, and not far above it. */
	public boolean inCourt(Vec3 at) {
		Vec3 m = Vec3.atBottomCenterOf(home());
		return Math.abs(at.x - m.x) <= COURT && Math.abs(at.z - m.z) <= COURT + 4 && at.y > m.y - 4 && at.y < m.y + 14;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.putLong("Home", home.asLong());
			tag.putLong("Gate", gate.asLong());
			tag.putFloat("HomeYaw", homeYaw);
		}
		tag.putLong("Pedestal", pedestal().asLong());
		tag.putLong("RestUntil", restUntil);
		tag.putBoolean("Gave", gave());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Home")) {
			home = BlockPos.of(tag.getLong("Home"));
			gate = BlockPos.of(tag.getLong("Gate"));
			homeYaw = tag.getFloat("HomeYaw");
		}
		entityData.set(PEDESTAL, BlockPos.of(tag.getLong("Pedestal")));
		restUntil = tag.getLong("RestUntil");
		entityData.set(GAVE, tag.getBoolean("Gave"));
		entityData.set(MODE, restUntil > 0 ? RESTING : WAITING);
		setHealth(getMaxHealth()); // no fight outlives a restart
	}

	// ================================================================ asking for it

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResult.SUCCESS;
		}
		talk(p);
		return InteractionResult.CONSUME;
	}

	/** Right-click: the rules the first time, the fight the second. Public for the tests. */
	public void talk(ServerPlayer p) {
		long now = level().getGameTime();
		if (fighters.contains(p.getUUID())) {
			return;
		}
		if (mode() == RESTING) {
			say(p, "resting", Math.max(1, (int) ((restUntil - now) / 1200)));
			return;
		}
		if (p.isCreative() || p.isSpectator()) {
			say(p, "creative");
			return;
		}
		if (MasterTrial.in(p)) {
			return;
		}
		Long at = told.get(p.getUUID());
		if (at == null || now - at > 1200) {
			told.put(p.getUUID(), now);
			say(p, mode() == FIGHTING ? "join" : "greet");
			for (int i = 1; i <= 4; i++) {
				p.sendSystemMessage(Component.literal(" • ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("message.projecthero.temple_master.rule" + i).withStyle(ChatFormatting.GRAY)));
			}
			say(p, "again");
			return;
		}
		if (now - at >= 10) { // (not the same click held down)
			enter(p);
		}
	}

	/** {@code p} is in the fight from now on. */
	public void enter(ServerPlayer p) {
		told.remove(p.getUUID());
		com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p);
		fighters.add(p.getUUID());
		MasterTrial.add(p, this);
		PowerSuppression.suppress(p, 5);
		bar.addPlayer(p);
		if (mode() != FIGHTING) {
			starter = p.getUUID();
			entityData.set(MODE, FIGHTING);
			setHealth(getMaxHealth());
			threat.clear();
			setTarget(p);
			act = before = Act.NONE;
			pause = 40;
			counterCd = 200;
			leapCd = 60;
			palmCd = 100;
			shotCd = 0;
			sound(SoundEvents.BELL_BLOCK, 1.4f, 0.6f);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.temple_master.begin").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
	}

	private void say(ServerPlayer p, String key, Object... args) {
		p.sendSystemMessage(Component.translatable("message.projecthero.temple_master.name").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("message.projecthero.temple_master." + key, args).withStyle(ChatFormatting.WHITE)));
	}

	// ================================================================ the trial

	public Set<UUID> fighters() {
		return fighters;
	}

	private List<ServerPlayer> present() {
		List<ServerPlayer> l = new ArrayList<>();
		for (UUID id : fighters) {
			if (getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p && p.level() == level()) {
				l.add(p);
			}
		}
		return l;
	}

	/** {@code p} is out: their powers come back. {@code key}: what he says to that, or null. */
	void leave(UUID id, ServerPlayer p, String key) {
		if (!fighters.remove(id)) {
			return;
		}
		MasterTrial.remove(id);
		outside.remove(id);
		if (p != null) {
			bar.removePlayer(p);
			PowerSuppression.release(p);
			if (key != null) {
				say(p, key);
			}
		}
		if (getTarget() == p) {
			setTarget(null);
		}
		if (fighters.isEmpty() && mode() == FIGHTING) {
			stand(WAITING, 0);
		}
	}

	/** Would have died: out of the gate, whole again, with everything they had. */
	void fall(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		for (var e : List.copyOf(p.getActiveEffects())) { // (good ones are theirs, they keep those)
			if (!e.getEffect().value().isBeneficial()) {
				p.removeEffect(e.getEffect());
			}
		}
		p.getFoodData().setFoodLevel(Math.max(10, p.getFoodData().getFoodLevel()));
		p.stopRiding();
		Vec3 at = Vec3.atBottomCenterOf(gate == null ? home() : gate);
		p.teleportTo((ServerLevel) level(), at.x, at.y, at.z, p.getYRot(), 0);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		p.invulnerableTime = 60;
		leave(p.getUUID(), p, "fell");
	}

	private void stand(int mode, int rest) {
		for (UUID id : List.copyOf(fighters)) {
			fighters.remove(id);
			MasterTrial.remove(id);
			if (getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
				bar.removePlayer(p);
				PowerSuppression.release(p);
			}
		}
		bar.removeAllPlayers();
		outside.clear();
		starter = null;
		setTarget(null);
		threat.clear();
		act = Act.NONE;
		entityData.set(RINGS, false);
		entityData.set(MODE, mode);
		restUntil = rest > 0 ? level().getGameTime() + rest : 0;
		setHealth(getMaxHealth());
		clearFire();
		play(ShangAnim.NONE);
	}

	/** Beaten. */
	private void concede(LivingEntity last) {
		List<ServerPlayer> all = present();
		ServerPlayer to = null;
		for (ServerPlayer p : all) {
			if (p.getUUID().equals(starter)) {
				to = p;
			}
		}
		if (to == null && threat.strongest() instanceof ServerPlayer p && all.contains(p)) {
			to = p;
		}
		if (to == null && !all.isEmpty()) {
			to = all.get(0);
		}
		boolean gives = to != null && !ShangChi.hasPower(to);
		for (ServerPlayer p : all) {
			say(p, p != to ? "beaten" : gives ? "give" : "spar");
			p.giveExperiencePoints(120);
		}
		stand(RESTING, REST);
		entityData.set(GAVE, gives);
		sound(SoundEvents.BELL_BLOCK, 1.6f, 0.8f);
		if (level() instanceof ServerLevel l) {
			l.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 2.4, getZ(), 40, 1.6, 0.8, 1.6, 0.02);
		}
		if (gives) {
			ItemStack rings = new ItemStack(TenRingsItem.TEN_RINGS);
			if (!to.getInventory().add(rings)) {
				var drop = to.drop(rings, false);
				if (drop != null) {
					drop.setNoPickUpDelay();
					drop.setTarget(to.getUUID());
				}
			}
			level().playSound(null, to.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, getSoundSource(), 0.8f, 1f);
		}
	}

	// ================================================================ being hit

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide()) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (mode() != FIGHTING || !(source.getEntity() instanceof ServerPlayer p) || !fighters.contains(p.getUUID())) {
			if (source.getEntity() instanceof ServerPlayer p && mode() != FIGHTING && !p.isCreative()) {
				sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 1.2f); // he turns it aside
			}
			return false;
		}
		boolean thrown = source.getDirectEntity() instanceof Projectile;
		if (act == Act.COUNTER && actTick >= 6) {
			if (thrown) {
				sound(SoundEvents.SHIELD_BLOCK, 1, 1.5f);
			} else {
				counter(p);
			}
			return false;
		}
		amount = Math.min(MOST, thrown ? amount * 0.5f : amount);
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, amount);
			if (mode() == FIGHTING && !ringed() && getHealth() <= getMaxHealth() / 2) {
				entityData.set(RINGS, true);
				act = Act.NONE;
				pause = 34;
				play(ShangAnim.CALL);
				sound(SoundEvents.BEACON_POWER_SELECT, 1, 1.3f);
				for (ServerPlayer q : present()) {
					say(q, "rings");
				}
			}
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		if (mode() == FIGHTING && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && level() instanceof ServerLevel) {
			setHealth(1);
			concede(source.getEntity() instanceof LivingEntity e ? e : null);
			return;
		}
		if (level() instanceof ServerLevel) {
			stand(WAITING, 0);
			setHealth(0);
		}
		super.die(source);
	}

	private void counter(ServerPlayer p) {
		act = Act.NONE;
		pause = 22;
		counterCd = 220;
		face(p, 180);
		play(ShangAnim.COUNTER);
		sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.8f);
		blow(p, THROWN);
		shove(p, 1.1, 0.42);
	}

	// ================================================================ his tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (home == null) {
			settle(blockPosition(), getYRot(), blockPosition(), blockPosition());
		}
		if (mode() != FIGHTING) {
			if (mode() == RESTING && level().getGameTime() >= restUntil) {
				restUntil = 0;
				entityData.set(GAVE, false);
				entityData.set(MODE, WAITING);
			}
			idle();
			return;
		}
		guard();
		if (mode() != FIGHTING) {
			return;
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		threat.tick();
		LivingEntity t = getTarget();
		if (!(t instanceof ServerPlayer sp) || !fighters.contains(sp.getUUID()) || !t.isAlive()) {
			t = present().stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			setTarget(t);
		}
		if (t == null) {
			return;
		}
		if (!inCourt(position())) { // knocked out of his own court
			getNavigation().stop();
			teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
		}
		counterCd--;
		leapCd--;
		palmCd--;
		shotCd--;
		if (act == Act.NONE) {
			roam(t);
		} else {
			run(t);
			actTick++;
		}
	}

	/** Who is still in it, and their powers off. */
	private void guard() {
		for (UUID id : List.copyOf(fighters)) {
			ServerPlayer p = getServer().getPlayerList().getPlayer(id);
			if (p == null || p.level() != level() || !p.isAlive() || p.isSpectator() || p.isCreative()) {
				leave(id, p, null);
				continue;
			}
			PowerSuppression.suppress(p, 5);
			if (p.isFallFlying()) {
				p.stopFallFlying();
			}
			if (p.getAbilities().mayfly || p.getAbilities().flying) { // suits too
				p.getAbilities().mayfly = p.getAbilities().flying = false;
				p.onUpdateAbilities();
			}
			if (inCourt(p.position())) {
				outside.remove(id);
			} else {
				long now = level().getGameTime(), since = outside.computeIfAbsent(id, k -> now);
				if (now - since > 60) {
					leave(id, p, "left");
				} else if ((now - since) % 20 == 0) {
					p.displayClientMessage(Component.translatable("message.projecthero.temple_master.leaving").withStyle(ChatFormatting.RED), true);
				}
			}
		}
	}

	private void idle() {
		Vec3 h = Vec3.atBottomCenterOf(home());
		if (distanceToSqr(h) > 1.2) {
			if (distanceToSqr(h) > 40 * 40 || getNavigation().isDone() && tickCount % 40 == 0 && !getNavigation().moveTo(h.x, h.y, h.z, 0.7)) {
				teleportTo(h.x, h.y, h.z);
			} else if (getNavigation().isDone()) {
				getNavigation().moveTo(h.x, h.y, h.z, 0.7);
			}
			return;
		}
		getNavigation().stop();
		Player near = level().getNearestPlayer(this, 9);
		if (near != null) {
			getLookControl().setLookAt(near, 12, 30);
		} else {
			setYRot(Mth.approachDegrees(getYRot(), homeYaw, 6));
			setYHeadRot(getYRot());
		}
	}

	// ================================================================ the fight

	private void roam(LivingEntity t) {
		getLookControl().setLookAt(t, 40, 40);
		double d = distanceTo(t);
		if (pause > 0) {
			pause--;
			// circles just out of reach while he gets his breath: that is when to hit him
			if (d < 2.4) {
				getMoveControl().strafe(-0.5f, 0.35f);
			} else if (d > 5) {
				getNavigation().moveTo(t, 1.0);
			} else {
				getNavigation().stop();
				getMoveControl().strafe(0, tickCount / 40 % 2 == 0 ? 0.35f : -0.35f);
			}
			return;
		}
		boolean sees = hasLineOfSight(t);
		if (d < 3.1) {
			if (counterCd <= 0 && before != Act.COUNTER && random.nextInt(3) == 0) {
				begin(Act.COUNTER);
			} else if (palmCd <= 0 && random.nextInt(3) == 0) {
				begin(Act.PALM);
			} else {
				begin(Act.COMBO);
			}
		} else if (sees && ringed() && shotCd <= 0 && d < SHOT_RANGE) {
			begin(Act.SHOTS);
		} else if (sees && leapCd <= 0 && d > 4 && d < 10) {
			begin(Act.LEAP);
		} else {
			getNavigation().moveTo(t, ringed() ? 1.35 : 1.2);
		}
	}

	private void begin(Act a) {
		act = before = a;
		actTick = step = stepAt = 0;
		struck.clear();
		getNavigation().stop();
		getMoveControl().strafe(0, 0);
		wind = random.nextBoolean();
	}

	private void done(int rest) {
		act = Act.NONE;
		pause = ringed() ? rest * 2 / 3 : rest;
	}

	private void run(LivingEntity t) {
		switch (act) {
			case COMBO -> {
				int first = wind ? ShangAnim.WIND_1 : ShangAnim.FIST_1, blows = ringed() ? 4 : 3, id = first + step;
				if (actTick == stepAt) {
					face(t, 90);
					play(id);
					Vec3 to = flat(t);
					if (distanceTo(t) > 1.7) {
						setDeltaMovement(to.x * 0.42, getDeltaMovement().y, to.z * 0.42);
					}
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f + step * 0.1f);
				}
				if (actTick == stepAt + ShangAnim.hit(id)) {
					strike(3.1, 0.45, step < blows - 1 ? 5 + step : 9, step < blows - 1 ? 0.12 : 0.8);
				}
				if (actTick >= stepAt + ShangAnim.length(id)) {
					stepAt = actTick + 1;
					if (++step >= blows) {
						done(26);
					}
				}
			}
			case PALM -> {
				if (actTick == 0) {
					play(ShangAnim.PALM_HOLD);
					sound(SoundEvents.BEACON_AMBIENT, 1.2f, 1.6f);
				}
				if (actTick < 20) {
					face(t, 14);
					puff(1);
				} else if (actTick == 24) {
					play(ShangAnim.PALM);
				} else if (actTick == 24 + ShangAnim.hit(ShangAnim.PALM)) {
					struck.clear();
					strike(6.5, 0.7, PALM, 1.5);
					sound(SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 0.7f);
					((ServerLevel) level()).sendParticles(ParticleTypes.GUST, getX() + getLookAngle().x * 2, getY() + 1.1, getZ() + getLookAngle().z * 2, 2, 0.3, 0.2, 0.3, 0);
				} else if (actTick > 44) {
					palmCd = 180;
					done(24);
				}
			}
			case LEAP -> {
				if (actTick == 0) {
					play(ShangAnim.CALL);
				}
				if (actTick < 9) {
					face(t, 40);
				} else if (actTick == 9) {
					play(ShangAnim.KICK);
					sound(SoundEvents.ENDER_DRAGON_FLAP, 0.7f, 1.5f);
					Vec3 to = t.position().subtract(position());
					setDeltaMovement(to.x * 0.13, 0.42, to.z * 0.13);
					hasImpulse = true;
				} else if (actTick < 26) {
					for (ServerPlayer p : present()) {
						if (p.getBoundingBox().inflate(0.6).intersects(getBoundingBox()) && struck.add(p.getUUID())) {
							blow(p, LEAP);
							shove(p, 0.9, 0.35);
						}
					}
				}
				if (actTick > 12 && onGround() || actTick > 40) {
					leapCd = 130;
					done(20);
				}
			}
			case COUNTER -> {
				if (actTick == 0) {
					play(ShangAnim.SHIELD);
					sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.8f);
				}
				face(t, 20);
				if (actTick % 4 == 0) {
					puff(3); // hands off while he shines
				}
				if (actTick > 40) {
					counterCd = 200;
					play(ShangAnim.NONE);
					done(16);
				}
			}
			case SHOTS -> {
				int gap = 13, k = actTick / gap, in = actTick % gap;
				if (k >= 3) {
					if (actTick > 3 * gap + 10) {
						shotCd = 120;
						done(14);
					}
					return;
				}
				if (in == 0) {
					face(t, 180);
					struck.clear();
					Vec3 from = position().add(0, 1.3, 0), to = t.position().add(0, t.getBbHeight() * 0.55, 0);
					line = to.subtract(from).normalize().scale(SHOT_RANGE);
					entityData.set(AIM, line.toVector3f());
					play(k % 2 == 0 ? ShangAnim.SHOOT_R : ShangAnim.SHOOT_L);
					sound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.5f);
				} else if (in > 2 && in <= 2 + SHOT_FLY) {
					Vec3 from = position().add(0, 1.3, 0), a = from.add(line.scale((in - 3) / (double) SHOT_FLY)), b = from.add(line.scale((in - 2) / (double) SHOT_FLY));
					for (ServerPlayer p : present()) {
						if (!struck.contains(p.getUUID()) && p.getBoundingBox().inflate(0.35).clip(a, b).isPresent() && hasLineOfSight(p)) {
							struck.add(p.getUUID());
							blow(p, SHOT);
							shove(p, 0.35, 0.1);
						}
					}
				}
			}
			default -> act = Act.NONE;
		}
	}

	private void strike(double reach, double cos, float damage, double push) {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		boolean any = false;
		for (ServerPlayer p : present()) {
			Vec3 to = p.position().subtract(position());
			double d = Math.sqrt(to.x * to.x + to.z * to.z);
			if (d > reach || Math.abs(to.y) > 2.5 || d > 0.6 && (to.x * f.x + to.z * f.z) / d < cos || !hasLineOfSight(p)) {
				continue;
			}
			any = true;
			blow(p, damage);
			shove(p, push, push > 0.5 ? 0.35 : 0.08);
		}
		if (any) {
			sound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.9f);
		}
	}

	/** Hard skin and suits still feel him: at least a third of the blow gets through whatever they are made of (a shield stops all of it). */
	private void blow(ServerPlayer p, float damage) {
		float had = p.getHealth() + p.getAbsorptionAmount();
		if (!p.hurt(damageSources().mobAttack(this), damage) || !fighters.contains(p.getUUID())) {
			return;
		}
		float lost = had - p.getHealth() - p.getAbsorptionAmount(), least = damage * 0.35f;
		if (lost >= 0 && lost < least && !p.isBlocking()) {
			p.setHealth(Math.max(1, p.getHealth() - (least - lost)));
		}
	}

	private void shove(ServerPlayer p, double push, double up) {
		Vec3 f = flat(p);
		p.setDeltaMovement(p.getDeltaMovement().multiply(0.3, 0.3, 0.3).add(f.x * push, up, f.z * push));
		p.hurtMarked = true;
	}

	private Vec3 flat(Entity to) {
		Vec3 d = to.position().subtract(position()).multiply(1, 0, 1);
		return d.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
	}

	private void face(Entity to, float most) {
		Vec3 d = flat(to);
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		setYRot(Mth.approachDegrees(getYRot(), yaw, most));
		yBodyRot = getYRot();
		setYHeadRot(getYRot());
	}

	private void play(int id) {
		entityData.set(ANIM, ((animKey() >> 8) + 1 & 0xFFFF) << 8 | id);
	}

	private void puff(int n) {
		((ServerLevel) level()).sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.1, getZ(), n, 0.5, 0.5, 0.5, 0.2);
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, blockPosition(), s, getSoundSource(), volume, pitch);
	}

	// ================================================================ what he is not

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel && !fighters.isEmpty()) {
			stand(WAITING, 0); // unloaded or removed: nobody stays without their powers
		}
		super.remove(reason);
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected boolean canRide(Entity e) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean passengers) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_BREATH;
	}

	@Override
	public int getMaxHeadYRot() {
		return 60;
	}
}
