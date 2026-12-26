package com.projecthero.mod.doctordoom.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.doctordoom.DoomCinematics;
import com.projecthero.mod.doctordoom.DoomClockEvent;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.DoomTuning;
import com.projecthero.mod.doctordoom.DoomVariants;
import com.projecthero.mod.doctordoom.ThroneArena;
import com.projecthero.mod.doctordoom.ThroneWorld;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.hero.PowerSuppression;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: <b>Doctor Doom</b> -- the hardest boss in the mod. See {@code docs/DOCTOR_DOOM_REFERENCE.md} section 3.
 *
 * <p>A player-model boss (the user's PlanetMinecraft skin, its painted cape replaced by a cloth cape layer) who hovers on his
 * armour's jets. Five phases by health -- Armour, Sorcery, Multiverse, Fury, God Emperor -- each change a short cutscene. One move
 * at a time, every move with a telegraph ({@link #action} drives the poses, the server draws the markers). The shared
 * {@link BossThreat} table picks his target; every hit he lands is capped ({@link DoomCombat}).
 *
 * <p><b>Health floors</b>: in phase {@code p < 5} his health never drops below the next phase's threshold until the change has
 * played, so every phase is fought. A Doom that may not become God Emperor ({@link #allowGod} false: the early Time Platform fight,
 * a spawn egg) is <b>beaten</b> at 15% instead ({@link #defeated}).
 *
 * <p><b>Time clones</b> are this same class with {@link #FLAG_CLONE}: one hit pops them, they cast weak bolts and flicker.
 */
public class DoctorDoomEntity extends Monster {
	// ---------------------------------------------------------------- actions (synced: the client poses by them)
	public static final byte IDLE = 0, SHIELD = 1, BEAM = 2, MISSILES = 3, BOTS = 4, GRAB = 5, GRAB_HOLD = 6, BOLTS = 7, BIND = 8, DEMONS = 9,
			CLONES = 10, TELEPORT = 11, COMBO = 12, STEAL = 13, STOLEN = 14, KNEEL = 15, STARFALL = 16, UNMAKE = 17, TRANSITION = 18,
			STAGGER = 19, DEFEATED = 20, ARRIVE = 21;
	/**
	 * v0.18.8 moves: Kinetic Repulse, Crimson Bands, Hex Rings, Rift Lance; and one <b>set piece</b> a phase -- Orbital Strike (1),
	 * Gate of the Dark Dimension (2), Incursion (3), Doom's Wrath (4), Judgement (5). See {@code docs/DOCTOR_DOOM_DESIGN.md} 3.4.
	 */
	public static final byte REPULSE = 22, ORBITAL = 23, BANDS = 24, HEX = 25, GATE = 26, LANCE = 27, INCURSION = 28, WRATH = 29, JUDGEMENT = 30;
	public static final int FLAG_SHIELD = 1, FLAG_CLONE = 2, FLAG_CRACKED = 4, FLAG_GOD = 8, FLAG_CHANNEL = 16, FLAG_STOLEN = 32, FLAG_EXPOSED = 64;
	/** v0.18.8: the Council of Dooms (phase 3) -- this class with a variant: Doom 2099 (tech) or the Sorcerer Supreme (magic). */
	public static final byte V_NONE = 0, V_2099 = 1, V_SORCERER = 2;
	/** Stolen-power families (what Doom does with the power he took). */
	public static final byte FAM_ENERGY = 0, FAM_STRENGTH = 1, FAM_LIGHTNING = 2, FAM_SPEED = 3, FAM_FIRE = 4;

	private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> ACTION_START = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(DoctorDoomEntity.class, EntityDataSerializers.BYTE);

	// timings
	public static final int SHIELD_T = 20, BEAM_CHARGE = 30, BEAM_END = 70, MISSILE_T = 30, BOTS_T = 20, GRAB_T = 16, GRAB_HOLD_T = 40,
			BOLTS_T = 20, BIND_T = 30, DEMONS_T = 24, CLONES_T = 30, TELE_T = 20, COMBO_T = 24, COMBO_END = 60, STEAL_T = 40, STOLEN_T = 20,
			ULT_T = 50, STAGGER_T = 60, DEFEATED_T = DoomTuning.FALL_TICKS, ARRIVE_T = 80;
	public static final int REPULSE_T = 18, ORBITAL_T = 40, ORBITAL_GAP = 8, BANDS_T = 20, HEX_T = 20, HEX_GAP = 12, GATE_OPEN = 20, GATE_END = 100,
			LANCE_T = 24, INCURSION_PULL = 20, INCURSION_HIT = 80, WRATH_T = 30, WRATH_END = 110, JUDGE_T = 80;
	/** Doom's Wrath: six spokes, turning this far (radians) while they fire. */
	public static final int WRATH_SPOKES = 6;
	public static final float WRATH_TURN = (float) (Math.PI / 3);
	public static final double WRATH_REACH = 22.0;

	// ---------------------------------------------------------------- server state
	private UUID eventId;
	private boolean allowGod;
	private boolean early;
	private int fighters = 1;
	private final BossThreat threat;
	private ServerBossEvent bar;

	private int nextMoveAt = 40;
	private final Map<Byte, Integer> readyAt = new HashMap<>();
	private UUID actionTarget;
	private Vec3 actionPos = Vec3.ZERO;
	private final List<Vec3> marks = new ArrayList<>();
	private Vec3 beamAim = Vec3.ZERO;
	private int pendingPhase;
	private boolean beaten;

	private float shieldHp;
	private int shieldUntil;
	private UUID grabbed;
	private float grabTaken;
	/** Bound players -> {until tick, swings so far, last swing time seen}. */
	private final Map<UUID, int[]> bound = new HashMap<>();
	private final Map<UUID, Vec3> boundAt = new HashMap<>();
	private final List<UUID> clones = new ArrayList<>();
	private UUID parent;
	private int cloneUntil;
	private final List<UUID> tethers = new ArrayList<>();
	private final List<UUID> allies = new ArrayList<>();
	private UUID stolenFrom;
	private int stealUntil;
	private byte family;
	private int stuck;
	private Vec3 lastPos = Vec3.ZERO;
	private int voidCatchCooldown;
	// v0.18.8
	private int setPieceAt = DoomTuning.SET_PIECE_FIRST;
	private int exposedUntil;
	private float gateTaken;
	private Vec3 laneDir = new Vec3(1, 0, 0);
	private final List<UUID> aegis = new ArrayList<>();
	private boolean arriveScene;
	private final List<UUID> council = new ArrayList<>();

	public DoctorDoomEntity(EntityType<? extends DoctorDoomEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
		xpReward = 500;
		threat = new BossThreat(this).range(72).holdWhile(() -> action() != IDLE);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, DoomTuning.HEALTH).add(Attributes.ARMOR, DoomTuning.ARMOR)
				.add(Attributes.ARMOR_TOUGHNESS, DoomTuning.TOUGHNESS).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.ATTACK_DAMAGE, DoomTuning.MELEE).add(Attributes.FOLLOW_RANGE, 72.0).add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.SCALE, 1.2);
	}

	// ---------------------------------------------------------------- setup

	/**
	 * Sets him up for a fight: {@code fighters} scales his health, {@code allowGod} says whether he may become God Emperor (the
	 * Earth finale only), {@code early} marks the weaker Time Platform Doom.
	 */
	public void configure(UUID eventId, int fighters, boolean allowGod, boolean early) {
		this.eventId = eventId;
		this.fighters = Math.max(1, fighters);
		this.allowGod = allowGod;
		this.early = early;
		double hp = DoomTuning.health(this.fighters, early);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		setHealth((float) hp);
		entityData.set(PHASE, (byte) 1);
	}

	/** v0.18.8: full health set to {@code scale} of a full Doom for his fighters (the early Doom: by how much clock is left). */
	public void rescale(double scale) {
		double hp = DoomTuning.health(fighters, scale);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		super.setHealth((float) hp);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, (byte) 1);
		builder.define(ACTION, IDLE);
		builder.define(ACTION_START, 0);
		builder.define(FLAGS, 0);
		builder.define(AIM, new Vector3f());
		builder.define(VARIANT, V_NONE);
	}

	/** v0.18.8: a Council variant (Doom 2099 / the Sorcerer Supreme), not Doom himself. */
	public byte variant() {
		return entityData.get(VARIANT);
	}

	public boolean isVariant() {
		return variant() != V_NONE;
	}

	/** Doom himself: neither a time clone nor a Council variant. */
	public boolean isMain() {
		return !isClone() && !isVariant();
	}

	public boolean exposed() {
		return flag(FLAG_EXPOSED);
	}

	/** v0.18.8: the Wrath spokes' turn at {@code elapsed} ticks (radians from their start angle, synced in {@link #aim}'s x). */
	public static float wrathTurn(float elapsed) {
		float k = Mth.clamp((elapsed - WRATH_T) / (float) (WRATH_END - WRATH_T), 0f, 1f);
		return k * WRATH_TURN;
	}

	// ---------------------------------------------------------------- synced reads (client too)

	public int phase() {
		return entityData.get(PHASE);
	}

	public byte action() {
		return entityData.get(ACTION);
	}

	public int actionStartTick() {
		return entityData.get(ACTION_START);
	}

	public boolean flag(int f) {
		return (entityData.get(FLAGS) & f) != 0;
	}

	private void setFlag(int f, boolean on) {
		int v = entityData.get(FLAGS);
		entityData.set(FLAGS, on ? v | f : v & ~f);
	}

	public boolean isClone() {
		return flag(FLAG_CLONE);
	}

	public boolean shieldUp() {
		return flag(FLAG_SHIELD);
	}

	public boolean cracked() {
		return flag(FLAG_CRACKED);
	}

	/** Where the beam points (world), synced for the renderer. */
	public Vec3 aim() {
		Vector3f v = entityData.get(AIM);
		return new Vec3(v.x, v.y, v.z);
	}

	public boolean transitioning() {
		return action() == TRANSITION || action() == ARRIVE;
	}

	public boolean defeated() {
		return beaten;
	}

	public boolean early() {
		return early;
	}

	public boolean allowGod() {
		return allowGod;
	}

	public UUID eventId() {
		return eventId;
	}

	public UUID stolenFrom() {
		return stolenFrom;
	}

	public int pendingPhase() {
		return pendingPhase;
	}

	public BossThreat threat() {
		return threat;
	}

	/** The right gauntlet (world): where beams and bolts leave. */
	public Vec3 gauntlet(boolean right) {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? 0.45 : -0.45);
		Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		return position().add(side.scale(getScale())).add(fwd.scale(0.6 * getScale())).add(0, 1.35 * getScale(), 0);
	}

	private void startAction(byte a) {
		entityData.set(ACTION, a);
		entityData.set(ACTION_START, tickCount);
	}

	private int elapsed() {
		return tickCount - actionStartTick();
	}

	// ---------------------------------------------------------------- damage in

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return super.isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
				|| source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide) {
			return false;
		}
		ServerLevel level = (ServerLevel) level();
		if (DoomCombat.isDoomSide(source.getEntity()) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (isClone()) {
			// one hit and the duplicate unravels
			DoomFx.poof(level, position());
			DoomFx.sound(level, position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 1.2f);
			discard();
			return true;
		}
		if (isVariant()) {
			boolean hit = super.hurt(source, amount);
			if (hit) {
				threat.record(source, amount);
			}
			return hit;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (transitioning() || beaten) {
			return false;
		}
		if (shieldUp() && com.projecthero.mod.combat.AntiMagic.pierces(source)) {
			breakShield(level); // v0.18.7: anti-magic (Asta) cuts the sorcery shield down and the hit lands
		}
		if (shieldUp()) {
			shieldHp -= amount;
			threat.record(source, amount);
			DoomFx.forced(level, DoomFx.GREEN, getX(), getY() + 1.2, getZ(), 6, 1.2, 1.2, 1.2, 0.05);
			DoomFx.sound(level, position(), SoundEvents.SHIELD_BLOCK, 1.0f, 0.6f);
			if (shieldHp <= 0) {
				breakShield(level);
			}
			return false;
		}
		float amt = amount;
		if (flag(FLAG_CHANNEL)) {
			amt *= 0.5f;
		}
		if (action() == STAGGER) {
			amt *= 1.25f;
		}
		if (exposed()) {
			amt *= DoomTuning.EXPOSED_MULT; // v0.18.8: after a set piece
		}
		if (action() == GATE) {
			amt *= 1.25f; // channelling the gate: he is open
		}
		boolean hit = super.hurt(source, amt);
		if (hit) {
			threat.record(source, amt);
			if (action() == GRAB_HOLD) {
				grabTaken += amt;
			}
			if (action() == GATE) {
				gateTaken += amt;
				if (gateTaken >= getMaxHealth() * DoomTuning.GATE_BREAK) {
					// the channel breaks: he reels, then he is exposed
					say(level, "gate_broken");
					DoomFx.forced(level, DoomFx.GREEN_BIG, getX(), getY() + 1.4, getZ(), 50, 1.2, 1.2, 1.2, 0.2);
					DoomFx.sound(level, position(), SoundEvents.GLASS_BREAK, 2.0f, 0.6f);
					stagger(level, 40);
					expose(level);
				}
			}
		}
		return hit;
	}

	/** v0.18.8: Exposed for {@link DoomTuning#EXPOSED_TICKS}: he takes {@link DoomTuning#EXPOSED_MULT}x damage. */
	public void expose(ServerLevel level) {
		exposedUntil = tickCount + DoomTuning.EXPOSED_TICKS;
		setFlag(FLAG_EXPOSED, true);
		DoomFx.sound(level, position(), SoundEvents.ANVIL_LAND, 1.0f, 0.6f);
		for (ServerPlayer p : near(level, 64)) {
			p.displayClientMessage(Component.translatable("message.projecthero.doom.exposed").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
		}
	}

	/** The health floors: nothing skips a phase, and a Doom who may not ascend is beaten at 15% instead of dying. */
	@Override
	public void setHealth(float health) {
		if (!level().isClientSide && !isClone() && !isVariant() && getMaxHealth() > 0 && !beaten && health < getHealth()) {
			int p = Math.max(1, entityData == null ? 1 : phase());
			// v0.18.8: the God Emperor stops at 1 too -- his fall plays as a scene before he goes
			float floor = p >= 5 ? 1f : getMaxHealth() * DoomTuning.PHASE_AT[Math.min(4, p)];
			if (p >= 4 && !allowGod) {
				floor = getMaxHealth() * DoomTuning.PHASE_AT[4];
			}
			health = Math.max(health, floor);
		}
		super.setHealth(health);
	}

	private void breakShield(ServerLevel level) {
		setFlag(FLAG_SHIELD, false);
		shieldHp = 0;
		DoomFx.forced(level, DoomFx.GREEN_BIG, getX(), getY() + 1.2, getZ(), 60, 1.5, 1.5, 1.5, 0.2);
		DoomFx.sound(level, position(), SoundEvents.GLASS_BREAK, 2.0f, 0.5f);
		say(level, "shield_broken");
		stagger(level, STAGGER_T);
	}

	private void stagger(ServerLevel level, int ticks) {
		releaseGrab(level, false);
		startAction(STAGGER);
		nextMoveAt = tickCount + ticks;
		DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.4, getZ(), 30, 0.5, 0.8, 0.5, 0.3);
	}

	// ---------------------------------------------------------------- the server tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (isClone()) {
			cloneTick(level);
			return;
		}
		if (isVariant()) {
			variantTick(level);
			return;
		}
		LivingEntity switched = threat.tick();
		LivingEntity target = target(level);
		if (switched != null && switched == target && !transitioning()) {
			markTarget(level, switched);
		}
		tickBar(level);
		if (exposed() && tickCount >= exposedUntil) {
			setFlag(FLAG_EXPOSED, false);
		}
		if (exposed() && tickCount % 4 == 0) {
			DoomFx.forced(level, DoomFx.GOLD, getX(), getY() + 1.4 * getScale(), getZ(), 4, 0.5, 0.9, 0.5, 0.05);
		}
		tickBound(level);
		tickSteal(level);
		tickTethers(level);
		if (flag(FLAG_GOD)) {
			tickGodZones(level);
		}
		catchFromVoid(level);
		if (shieldUp() && tickCount > shieldUntil) {
			setFlag(FLAG_SHIELD, false);
		}

		byte a = action();
		if (a == TRANSITION) {
			hover(level, target, true);
			transitionFx(level, pendingPhase, elapsed());
			if (elapsed() >= transitionLength(pendingPhase)) {
				finishTransition(level);
			}
			return;
		}
		if (a == ARRIVE) {
			hover(level, null, true);
			if (elapsed() == 1 && arriveScene) {
				DoomCinematics.play(level, this, DoomCinematics.ARRIVE);
			}
			if (elapsed() % 5 == 0) {
				DoomFx.forced(level, DoomFx.GREEN_BIG, getX(), getY() + 1, getZ(), 10, 0.6, 1.0, 0.6, 0.05);
			}
			if (elapsed() == 30) {
				DoomFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 1.4f, 1.3f);
				DoomFx.shake(level, position(), 0.6f, 12, 48);
			}
			if (elapsed() >= (arriveScene ? ARRIVE_T : 40)) {
				startAction(IDLE);
				nextMoveAt = tickCount + 20;
				setPieceAt = tickCount + DoomTuning.SET_PIECE_FIRST;
			}
			return;
		}
		if (a == DEFEATED) {
			// v0.18.8: he drops to the ground in the first second or so (the fall scene's camera follows him down)
			setDeltaMovement(getDeltaMovement().scale(0.5).add(0, onGround() ? 0 : -0.12, 0));
			int el = elapsed();
			if (el % 4 == 0) {
				DoomFx.forced(level, phase() >= 5 ? DoomFx.GOLD : DoomFx.GREEN, getX(), getY() + 1, getZ(), 8, 0.4, 0.8, 0.4, 0.05);
			}
			if (el == 40) {
				DoomFx.forced(level, DoomFx.STEEL, getX(), getEyeY(), getZ(), 40, 0.3, 0.3, 0.3, 0.2);
				DoomFx.sound(level, position(), SoundEvents.ANVIL_BREAK, 1.5f, 0.5f);
			}
			if (el >= DEFEATED_T) {
				DoomFx.poof(level, position());
				DoomClockEvent e = event(level);
				boolean god = phase() >= 5;
				cleanupSummons(level);
				if (e != null) {
					if (god) {
						e.onDoomSlain(level, this);
					} else {
						e.onDoomBeaten(level, this);
					}
				}
				discard();
			}
			return;
		}
		if (allowGod && phase() >= 5 && getHealth() <= 1.01f) {
			beginDefeat(level);
			return;
		}
		// the phase thresholds
		float fraction = getHealth() / getMaxHealth();
		// the floors leave him exactly on a threshold; float rounding may put the fraction a hair above it
		int want = Math.min(DoomTuning.phaseFor(fraction - 1.0e-4f), allowGod ? 5 : 4);
		if (!allowGod && phase() >= 4 && fraction <= DoomTuning.PHASE_AT[4] + 1.0e-4f) {
			beginDefeat(level);
			return;
		}
		if (want > phase() && a != GRAB_HOLD) {
			beginTransition(level, phase() + 1);
			return;
		}
		hover(level, target, a == GRAB_HOLD || a == STAGGER || isSetPiece(a));
		if (a == STAGGER) {
			if (elapsed() >= STAGGER_T) {
				startAction(IDLE);
			}
			return;
		}
		if (a != IDLE) {
			tickAction(level, target);
			return;
		}
		if (target != null && tickCount >= nextMoveAt) {
			chooseMove(level, target);
		}
	}

	/** v0.18.8: the threat table moved his eyes: a green ring over the new target, and they are told. */
	private void markTarget(ServerLevel level, LivingEntity t) {
		DoomFx.ring(level, DoomFx.GREEN_BIG, t.position().add(0, t.getBbHeight() + 0.6, 0), 0.7, 14);
		if (t instanceof ServerPlayer sp) {
			sp.displayClientMessage(Component.translatable("message.projecthero.doom.gaze").withStyle(ChatFormatting.GREEN), true);
		}
	}

	/** v0.18.8: how long the change into {@code next} plays (the God Emperor's ascension is the long one). */
	public static int transitionLength(int next) {
		return next >= 5 ? DoomTuning.ASCEND_TICKS : DoomTuning.TRANSITION_TICKS;
	}

	/** v0.18.8: what the world shows during each phase change (the camera is {@link DoomCinematics}'). */
	private void transitionFx(ServerLevel level, int next, int e) {
		Vec3 me = position();
		double g = DoombotEntity.groundAt(level, getX(), getZ(), getY());
		switch (next) {
			case 2 -> {
				// rune circles rise round him, one after another
				if (e % 3 == 0) {
					for (int k = 0; k < 3; k++) {
						double y = g + 0.2 + ((e * 0.08 + k * 1.4) % 4.2);
						DoomFx.runes(level, new Vec3(getX(), y, getZ()), 2.2 + k * 0.6, tickCount + k * 20);
					}
				}
				if (e == 40) {
					DoomFx.sound(level, me, SoundEvents.EVOKER_PREPARE_WOLOLO, 2.0f, 0.6f);
				}
			}
			case 3 -> {
				if (e == 15 || e == 30) {
					double side = e == 15 ? 1.4 : -1.4;
					double a = getYRot() * Mth.DEG_TO_RAD + side;
					Vec3 at = new Vec3(getX() + Math.cos(a) * 9, g, getZ() + Math.sin(a) * 9);
					DoomRiftEntity.open(level, at, 2.0f, null, 0, "").life(60);
				}
				if (e % 4 == 0) {
					DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 1.2, getZ(), 6, 1.0, 1.2, 1.0, 0.05);
				}
			}
			case 4 -> {
				if (e < 30 && e % 3 == 0) {
					DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, getX(), getEyeY(), getZ(), 4, 0.15, 0.15, 0.15, 0.1);
				}
				if (e == 30) {
					setFlag(FLAG_CRACKED, true); // the mask cracks on camera
					DoomFx.forced(level, DoomFx.STEEL, getX(), getEyeY(), getZ(), 40, 0.2, 0.2, 0.2, 0.25);
					DoomFx.forced(level, DoomFx.RED_BIG, getX(), getEyeY(), getZ(), 20, 0.3, 0.3, 0.3, 0.1);
					DoomFx.sound(level, me, SoundEvents.GLASS_BREAK, 2.0f, 0.4f);
					DoomFx.shake(level, me, 1.0f, 16, 48);
				}
			}
			case 5 -> {
				// a pillar of gold light, rising
				if (e % 2 == 0) {
					DoomFx.column(level, DoomFx.GOLD_BIG, new Vec3(getX(), g, getZ()), Math.min(40, e * 0.6), 1.2);
				}
				if (e > 40) {
					setDeltaMovement(0, 0.03, 0);
				}
				if (e == 70) {
					DoomFx.forced(level, ParticleTypes.FLASH, getX(), getY() + 1.5, getZ(), 1, 0, 0, 0, 0);
					DoomFx.forced(level, DoomFx.GOLD_BIG, getX(), getY() + 1.5, getZ(), 120, 3, 3, 3, 0.3);
					DoomFx.sound(level, me, SoundEvents.TOTEM_USE, 2.0f, 0.5f);
					DoomFx.shake(level, me, 1.2f, 20, 64);
				}
			}
			default -> {
			}
		}
	}

	private DoomClockEvent event(ServerLevel level) {
		return eventId == null ? null : DoomClockEvent.find(level.getServer(), eventId);
	}

	private LivingEntity target(ServerLevel level) {
		LivingEntity t = getTarget();
		if (t != null && (!t.isAlive() || !DoomCombat.mayHit(this, t) || t.level() != level || t.distanceToSqr(this) > 80 * 80)) {
			setTarget(null);
			t = null;
		}
		if (t == null) {
			Player best = null;
			double bd = 64 * 64;
			for (Player p : level.players()) {
				double d = p.distanceToSqr(this);
				if (d < bd && DoomCombat.mayHit(this, p)) {
					bd = d;
					best = p;
				}
			}
			if (best != null) {
				setTarget(best);
				t = best;
			}
		}
		return t;
	}

	/** He hovers: 1.5 over the ground (or level with a flier), 7-14 blocks off his target, blinking out of corners. */
	private void hover(ServerLevel level, LivingEntity target, boolean still) {
		if (still || target == null) {
			double g = DoombotEntity.groundAt(level, getX(), getZ(), getY());
			// v0.18.8: he rises for the orbital strike, the gate and Judgement, and comes down low for his Wrath
			byte a = action();
			double lift = a == ORBITAL || a == GATE || a == JUDGEMENT ? 5.0 : a == WRATH ? 0.4 : 1.2;
			double y = lift > 1.2 ? Math.min(getY() + 0.12, g + lift) : Math.max(getY() - 0.05, g + lift);
			DoombotEntity.steer(this, new Vec3(getX(), y, getZ()), lift > 1.2 ? 0.2 : 0.1, target == null ? null : target.getEyePosition());
			return;
		}
		double d = distanceTo(target);
		double keep = phase() >= 4 ? 7.0 : 10.0;
		Vec3 away = position().subtract(target.position());
		away = new Vec3(away.x, 0, away.z);
		away = away.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : away.normalize();
		Vec3 side = new Vec3(-away.z, 0, away.x).scale(Mth.sin(tickCount * 0.02f) * 3.0);
		Vec3 want = target.position().add(away.scale(Mth.clamp(d, keep, keep + 4))).add(side);
		double g = DoombotEntity.groundAt(level, want.x, want.z, getY());
		double y = Math.max(g + 1.5, target.getY() + (target.onGround() ? 0.5 : 1.5)) + Mth.sin(tickCount * 0.07f) * 0.25;
		DoombotEntity.steer(this, new Vec3(want.x, y, want.z), 0.38, target.getEyePosition());
		if (tickCount % 20 == 0) {
			if (position().distanceToSqr(lastPos) < 0.05 && d > keep + 6) {
				if (++stuck >= 3) {
					blinkNear(level, target, 6.0);
					stuck = 0;
				}
			} else {
				stuck = 0;
			}
			lastPos = position();
		}
	}

	private void blinkNear(ServerLevel level, LivingEntity target, double r) {
		double a = random.nextDouble() * Math.PI * 2;
		Vec3 to = target.position().add(Math.cos(a) * r, 1.5, Math.sin(a) * r);
		DoomFx.poof(level, position());
		teleportTo(to.x, to.y, to.z);
		DoomFx.poof(level, to);
		DoomFx.sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 1.0f, 0.6f);
	}

	// ---------------------------------------------------------------- choosing a move

	private boolean ready(byte m) {
		return tickCount >= readyAt.getOrDefault(m, 0);
	}

	private void cool(byte m, int ticks) {
		float k = phase() >= 4 ? 0.8f : 1f;
		readyAt.put(m, tickCount + (int) (ticks * k));
	}

	private void chooseMove(ServerLevel level, LivingEntity target) {
		int p = phase();
		boolean sorceryHeld = PowerSuppression.isSuppressed(this); // an Eraser's stare holds his magic; the armour still works
		List<Byte> pool = new ArrayList<>();
		List<Integer> weight = new ArrayList<>();
		double d = distanceTo(target);
		java.util.function.BiConsumer<Byte, Integer> add = (m, w) -> {
			if (ready(m)) {
				pool.add(m);
				weight.add(w);
			}
		};
		// v0.18.8: one set piece a phase, on a fixed rhythm (8 s after the change, then every 22 s)
		if (tickCount >= setPieceAt) {
			byte sp = setPieceFor(p);
			if (sp != IDLE && !(sorceryHeld && sp == GATE)) {
				setPieceAt = tickCount + DoomTuning.SET_PIECE_EVERY;
				begin(level, sp, target);
				return;
			}
		}
		// v0.18.8: each phase has its own kit; the samey carry-overs are gone
		switch (p) {
			case 1 -> {
				if (!shieldUp()) {
					add.accept(SHIELD, 4);
				}
				add.accept(BEAM, 3);
				add.accept(MISSILES, 3);
				add.accept(BOTS, 2);
				add.accept(REPULSE, d < 8 ? 5 : 1);
				if (d < 9) {
					add.accept(GRAB, 4);
				}
			}
			case 2 -> {
				if (!shieldUp()) {
					add.accept(SHIELD, 1);
				}
				add.accept(BEAM, 1);
				if (!sorceryHeld) {
					add.accept(BOLTS, 4);
					add.accept(BIND, 3);
					add.accept(BANDS, 3);
					add.accept(HEX, d < 10 ? 4 : 2);
					add.accept(DEMONS, 2);
					add.accept(CLONES, 3);
				} else {
					add.accept(MISSILES, 3);
					add.accept(REPULSE, 2);
				}
			}
			case 3 -> {
				add.accept(BEAM, 3);
				add.accept(MISSILES, 1);
				if (!sorceryHeld) {
					add.accept(BOLTS, 4);
					add.accept(BIND, 2);
					add.accept(LANCE, 4);
				}
			}
			case 4 -> {
				add.accept(MISSILES, 2);
				add.accept(REPULSE, d < 8 ? 4 : 1);
				add.accept(BOTS, 1);
				add.accept(TELEPORT, 4);
				add.accept(COMBO, 3);
				if (d < 9) {
					add.accept(GRAB, 2);
				}
				if (stolenFrom == null) {
					add.accept(STEAL, 4);
				} else {
					add.accept(STOLEN, 6);
				}
			}
			default -> {
				add.accept(KNEEL, 4);
				add.accept(STARFALL, 4);
				add.accept(UNMAKE, 4);
				add.accept(TELEPORT, 2);
				add.accept(BEAM, 2);
				if (!sorceryHeld) {
					add.accept(BOLTS, 2);
				}
			}
		}
		if (pool.isEmpty()) {
			nextMoveAt = tickCount + 10;
			return;
		}
		int total = weight.stream().mapToInt(Integer::intValue).sum();
		int roll = random.nextInt(total);
		byte m = pool.get(pool.size() - 1);
		for (int i = 0; i < pool.size(); i++) {
			roll -= weight.get(i);
			if (roll < 0) {
				m = pool.get(i);
				break;
			}
		}
		begin(level, m, target);
	}

	/** v0.18.8: phase {@code p}'s set piece. */
	public static byte setPieceFor(int p) {
		return switch (p) {
			case 1 -> ORBITAL;
			case 2 -> GATE;
			case 3 -> INCURSION;
			case 4 -> WRATH;
			case 5 -> JUDGEMENT;
			default -> IDLE;
		};
	}

	public static boolean isSetPiece(byte a) {
		return a == ORBITAL || a == GATE || a == INCURSION || a == WRATH || a == JUDGEMENT;
	}

	/** Test hook: the next set piece is due now. */
	public void debugSetPieceNow() {
		setPieceAt = tickCount;
	}

	/** Starts move {@code m} on {@code target} (public for the tests and the debug command). */
	public void begin(ServerLevel level, byte m, LivingEntity target) {
		actionTarget = target == null ? null : target.getUUID();
		actionPos = target == null ? position() : target.position();
		marks.clear();
		startAction(m);
		switch (m) {
			case SHIELD -> {
				cool(SHIELD, 30 * 20);
				DoomFx.sound(level, position(), SoundEvents.BEACON_ACTIVATE, 1.5f, 1.4f);
			}
			case BEAM -> {
				cool(BEAM, 9 * 20);
				beamAim = target == null ? position().add(getLookAngle().scale(10)) : target.position().add(0, 1, 0);
				DoomFx.sound(level, position(), SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.6f);
			}
			case MISSILES -> {
				cool(MISSILES, 12 * 20);
				List<LivingEntity> victims = DoomCombat.around(level, this, position(), 40);
				for (int i = 0; i < 8; i++) {
					LivingEntity v = victims.isEmpty() ? target : victims.get(i % victims.size());
					Vec3 base = v == null ? position() : v.position();
					double a = random.nextDouble() * Math.PI * 2, r = i < victims.size() ? 0.5 : 1.5 + random.nextDouble() * 4;
					double x = base.x + Math.cos(a) * r, z = base.z + Math.sin(a) * r;
					marks.add(new Vec3(x, DoombotEntity.groundAt(level, x, z, base.y), z));
				}
				DoomFx.sound(level, position(), SoundEvents.PISTON_EXTEND, 1.5f, 0.5f);
			}
			case BOTS -> cool(BOTS, 25 * 20);
			case GRAB -> {
				cool(GRAB, 14 * 20);
				DoomFx.sound(level, position(), SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.8f);
			}
			case BOLTS -> cool(BOLTS, 6 * 20);
			case BIND -> {
				cool(BIND, 16 * 20);
				DoomFx.sound(level, actionPos, SoundEvents.EVOKER_PREPARE_ATTACK, 1.5f, 0.8f);
			}
			case DEMONS -> {
				cool(DEMONS, 30 * 20);
				DoomFx.sound(level, position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.5f, 0.7f);
			}
			case CLONES -> {
				cool(CLONES, 35 * 20);
				DoomFx.sound(level, position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.5f, 0.8f);
			}
			case TELEPORT -> {
				cool(TELEPORT, 10 * 20);
				DoomFx.sound(level, position(), SoundEvents.ENDERMAN_STARE, 1.0f, 0.6f);
			}
			case COMBO -> {
				cool(COMBO, 14 * 20);
				beamAim = target == null ? position() : target.position().add(0, 1, 0);
			}
			case STEAL -> {
				cool(STEAL, 40 * 20);
				if (target instanceof ServerPlayer sp) {
					title(sp, Component.translatable("title.projecthero.doom.covet").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
							Component.translatable("title.projecthero.doom.covet.sub").withStyle(ChatFormatting.GRAY));
				}
				DoomFx.sound(level, position(), SoundEvents.WARDEN_SONIC_CHARGE, 1.5f, 1.2f);
			}
			case STOLEN -> {
				cool(STOLEN, 5 * 20);
				planStolen(level, target);
			}
			case KNEEL, STARFALL, UNMAKE -> {
				cool(KNEEL, 9 * 20);
				cool(STARFALL, 9 * 20);
				cool(UNMAKE, 9 * 20);
				cool(m, 16 * 20);
				planUltimate(level, m, target);
				for (ServerPlayer p : near(level, 96)) {
					title(p, Component.translatable("title.projecthero.doom.wills_it").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
							Component.translatable("title.projecthero.doom.ult." + (m == KNEEL ? "kneel" : m == STARFALL ? "starfall" : "unmake"))
									.withStyle(ChatFormatting.YELLOW));
				}
				DoomFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 2.0f, 1.4f);
			}
			// ---------------------------------------------------------------- v0.18.8
			case REPULSE -> {
				cool(REPULSE, 9 * 20);
				DoomFx.sound(level, position(), SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.5f);
			}
			case BANDS -> {
				cool(BANDS, 12 * 20);
				Vec3 from = gauntlet(true);
				Vec3 to = target == null ? from.add(getLookAngle().scale(24)) : target.position().add(0, 1, 0);
				Vec3 dir = to.subtract(from);
				dir = dir.lengthSqr() < 1.0e-4 ? getLookAngle() : dir.normalize();
				marks.add(from.add(dir.scale(24)));
				DoomFx.sound(level, position(), SoundEvents.EVOKER_PREPARE_ATTACK, 1.5f, 1.4f);
			}
			case HEX -> {
				cool(HEX, 14 * 20);
				actionPos = new Vec3(getX(), DoombotEntity.groundAt(level, getX(), getZ(), getY()), getZ());
				DoomFx.sound(level, position(), SoundEvents.EVOKER_PREPARE_WOLOLO, 1.5f, 1.2f);
			}
			case LANCE -> {
				cool(LANCE, 7 * 20);
				if (target != null) {
					actionPos = new Vec3(target.getX(), DoombotEntity.groundAt(level, target.getX(), target.getZ(), target.getY()), target.getZ());
				}
				DoomFx.sound(level, actionPos, SoundEvents.PORTAL_TRIGGER, 0.7f, 1.6f);
			}
			case ORBITAL -> {
				actionPos = victimsCentre(level, 40);
				double a = random.nextDouble() * Math.PI * 2;
				laneDir = new Vec3(Math.cos(a), 0, Math.sin(a));
				List<Double> offs = new ArrayList<>(List.of(-8.0, 0.0, 8.0));
				java.util.Collections.shuffle(offs, new java.util.Random(random.nextLong()));
				for (double o : offs) {
					marks.add(new Vec3(o, 0, 0)); // x = the lane's offset across
				}
				setPieceTitle(level, "orbital");
				DoomFx.sound(level, position(), SoundEvents.BEACON_ACTIVATE, 2.0f, 0.5f);
			}
			case GATE -> {
				gateTaken = 0;
				actionPos = victimsCentre(level, 40);
				setPieceTitle(level, "gate");
				DoomFx.sound(level, position(), SoundEvents.END_PORTAL_SPAWN, 1.5f, 0.8f);
			}
			case INCURSION -> {
				actionPos = victimsCentre(level, 40);
				double a = random.nextDouble() * Math.PI * 2;
				laneDir = new Vec3(Math.cos(a), 0, Math.sin(a));
				for (int s = -1; s <= 1; s += 2) {
					Vec3 at = actionPos.add(laneDir.scale(14 * s));
					DoomRiftEntity.open(level, new Vec3(at.x, DoombotEntity.groundAt(level, at.x, at.z, at.y), at.z), 3.0f, null, 0, "").life(INCURSION_HIT + 20);
				}
				setPieceTitle(level, "incursion");
			}
			case WRATH -> {
				Vec3 d = target == null ? getLookAngle() : target.position().subtract(position());
				float base = (float) Math.atan2(d.z, d.x);
				entityData.set(AIM, new Vector3f(base, 1f, 0f));
				setPieceTitle(level, "wrath");
				DoomFx.sound(level, position(), SoundEvents.WARDEN_SONIC_CHARGE, 2.0f, 0.6f);
			}
			case JUDGEMENT -> {
				planAegis(level, target);
				for (ServerPlayer p : near(level, 96)) {
					title(p, Component.translatable("title.projecthero.doom.wills_it").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
							Component.translatable("title.projecthero.doom.ult.judgement").withStyle(ChatFormatting.YELLOW));
				}
				DoomFx.sound(level, position(), SoundEvents.BEACON_ACTIVATE, 2.0f, 0.4f);
				DoomFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 2.0f, 1.6f);
			}
			default -> {
			}
		}
	}

	/** v0.18.8: the middle of everyone he can hit within {@code r} (on the ground), or under him. */
	private Vec3 victimsCentre(ServerLevel level, double r) {
		List<LivingEntity> vs = DoomCombat.around(level, this, position(), r);
		Vec3 c = Vec3.ZERO;
		int n = 0;
		for (LivingEntity v : vs) {
			if (v instanceof Player) {
				c = c.add(v.position());
				n++;
			}
		}
		Vec3 at = n == 0 ? position() : c.scale(1.0 / n);
		return new Vec3(at.x, DoombotEntity.groundAt(level, at.x, at.z, at.y), at.z);
	}

	/** v0.18.8: the set piece's warning: its name and how to live through it, to everyone near. */
	private void setPieceTitle(ServerLevel level, String name) {
		for (ServerPlayer p : near(level, 96)) {
			title(p, Component.translatable("title.projecthero.doom.sp." + name).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.doom.sp." + name + ".sub").withStyle(ChatFormatting.YELLOW));
		}
	}

	/** A set piece ends: the usual breather, then he is Exposed. */
	private void endSetPiece(ServerLevel level) {
		endAction();
		expose(level);
	}

	/** Judgement: three gold Aegis shards to hide behind (islands in the Throne World, a ring round him on Earth). */
	private void planAegis(ServerLevel level, LivingEntity t) {
		clearAegis(level);
		List<Vec3> spots = new ArrayList<>();
		if (flag(FLAG_GOD) && level.dimension() == ThroneWorld.DIMENSION) {
			List<Vec3> isl = new ArrayList<>(ThroneArena.islands(ThroneWorld.ORIGIN, ThroneArena.RADIUS));
			if (isl.size() > 1) {
				isl.remove(0);
			}
			java.util.Collections.shuffle(isl, new java.util.Random(random.nextLong()));
			for (int i = 0; i < 3 && i < isl.size(); i++) {
				Vec3 c = isl.get(i);
				// halfway between him and the island's middle, so the shadow falls across the island
				Vec3 toward = c.subtract(position()).multiply(1, 0, 1);
				double len = toward.length();
				Vec3 s = len < 1 ? c : position().add(toward.scale(Math.max(0.0, (len - 3.0) / len)));
				spots.add(new Vec3(s.x, c.y, s.z));
			}
		} else {
			double base = t == null ? random.nextDouble() * Math.PI * 2 : Math.atan2(t.getZ() - getZ(), t.getX() - getX());
			for (int i = 0; i < 3; i++) {
				double a = base + i * Math.PI * 2 / 3;
				double x = getX() + Math.cos(a) * 9, z = getZ() + Math.sin(a) * 9;
				spots.add(new Vec3(x, DoombotEntity.groundAt(level, x, z, getY()), z));
			}
		}
		for (Vec3 s : spots) {
			DoomCoreEntity c = DoomCoreEntity.spawn(level, DoomCoreEntity.AEGIS, s.add(0, 0.2, 0), DoomTuning.AEGIS_HEALTH, eventId);
			aegis.add(c.getUUID());
			DoomFx.column(level, DoomFx.GOLD_BIG, s, 6, 0.6);
		}
	}

	private List<DoomCoreEntity> liveAegis(ServerLevel level) {
		List<DoomCoreEntity> out = new ArrayList<>();
		for (UUID u : aegis) {
			if (level.getEntity(u) instanceof DoomCoreEntity c && c.isAlive()) {
				out.add(c);
			}
		}
		return out;
	}

	private void clearAegis(ServerLevel level) {
		for (UUID u : aegis) {
			Entity c = level.getEntity(u);
			if (c != null) {
				DoomFx.forced(level, DoomFx.GOLD_BIG, c.getX(), c.getY() + 1, c.getZ(), 20, 0.4, 1.0, 0.4, 0.1);
				c.discard();
			}
		}
		aegis.clear();
	}

	/**
	 * v0.18.8 Judgement's rule: {@code player} is safe if a shard stands between them and Doom -- within 1.6 blocks of the line from
	 * Doom through the shard, past the shard, and no more than 4.5 blocks beyond it. Flat (x, z) only. Public for the tests.
	 */
	public static boolean shadowed(Vec3 doom, Vec3 shard, Vec3 player) {
		double sx = shard.x - doom.x, sz = shard.z - doom.z, px = player.x - doom.x, pz = player.z - doom.z;
		double sl = Math.sqrt(sx * sx + sz * sz);
		if (sl < 1.0e-3) {
			return false;
		}
		double ux = sx / sl, uz = sz / sl;
		double along = px * ux + pz * uz, across = Math.abs(px * -uz + pz * ux);
		return along >= sl - 0.5 && along <= sl + 4.5 && across <= 1.6;
	}

	/** v0.18.8 Orbital Strike: is {@code at} inside the lane {@code offset} blocks across from the strike's centre line? */
	public static boolean inLane(Vec3 centre, Vec3 laneDir, double offset, Vec3 at) {
		Vec3 rel = at.subtract(centre);
		Vec3 perp = new Vec3(-laneDir.z, 0, laneDir.x);
		double along = rel.x * laneDir.x + rel.z * laneDir.z, across = rel.x * perp.x + rel.z * perp.z;
		return Math.abs(across - offset) <= 2.5 && Math.abs(along) <= 22.0;
	}

	private LivingEntity actionTarget(ServerLevel level) {
		return actionTarget != null && level.getEntity(actionTarget) instanceof LivingEntity l && l.isAlive() ? l : null;
	}

	private void endAction() {
		startAction(IDLE);
		nextMoveAt = tickCount + (isVariant() ? 50 : phase() >= 4 ? 16 : 20);
		setFlag(FLAG_CHANNEL, !liveTethers().isEmpty());
	}

	// ---------------------------------------------------------------- the moves

	private void tickAction(ServerLevel level, LivingEntity fallback) {
		LivingEntity t = actionTarget(level);
		if (t == null) {
			t = fallback;
		}
		int e = elapsed();
		switch (action()) {
			case SHIELD -> {
				if (e % 3 == 0) {
					DoomFx.forced(level, DoomFx.GREEN, getX(), getY() + 2.4, getZ(), 6, 0.6, 0.2, 0.6, 0.02);
				}
				if (e == SHIELD_T) {
					shieldHp = Math.min(DoomTuning.SHIELD_MAX, getMaxHealth() * DoomTuning.SHIELD_FRACTION);
					shieldUntil = tickCount + DoomTuning.SHIELD_LIFE;
					setFlag(FLAG_SHIELD, true);
					DoomFx.sound(level, position(), SoundEvents.BEACON_POWER_SELECT, 2.0f, 1.6f);
				}
				if (e >= SHIELD_T + 6) {
					endAction();
				}
			}
			case BEAM -> tickBeam(level, t, e, BEAM_CHARGE, BEAM_END);
			case MISSILES -> {
				if (e < MISSILE_T && e % 4 == 0) {
					for (Vec3 m : marks) {
						DoomFx.ring(level, DoomFx.RED, m.add(0, 0.15, 0), 3.0, 18);
					}
				}
				if (e == MISSILE_T) {
					for (int i = 0; i < marks.size(); i++) {
						Vec3 from = position().add(0, 2.4 * getScale(), 0).add((i % 2 == 0 ? 0.4 : -0.4), 0, 0);
						DoomProjectileEntity.lob(level, this, DoomProjectileEntity.MISSILE, from, marks.get(i), 14 + i, DoomTuning.MISSILE);
					}
					DoomFx.sound(level, position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0f, 0.6f);
				}
				if (e >= MISSILE_T + 16) {
					endAction();
				}
			}
			case BOTS -> {
				Vec3 behind = position().subtract(getLookAngle().scale(3)).add(0, 1, 0);
				if (e < BOTS_T && e % 3 == 0) {
					DoomFx.forced(level, DoomFx.RIFT_BIG, behind.x, behind.y, behind.z, 8, 0.5, 1.0, 0.5, 0.02);
				}
				if (e == BOTS_T) {
					summonBots(level, behind, 3);
				}
				if (e >= BOTS_T + 10) {
					endAction();
				}
			}
			case GRAB -> {
				Vec3 hand = gauntlet(true);
				DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 4, 0.2, 0.2, 0.2, 0.1);
				if (t != null && e == GRAB_T - 6) {
					Vec3 to = t.position().subtract(position()).normalize().scale(1.4);
					setDeltaMovement(to.x, to.y * 0.5, to.z);
				}
				if (e >= GRAB_T) {
					if (t != null && t.distanceTo(this) < 3.6 && DoomCombat.mayHit(this, t)) {
						grabbed = t.getUUID();
						grabTaken = 0;
						startAction(GRAB_HOLD);
						DoomFx.sound(level, position(), SoundEvents.TRIDENT_THUNDER.value(), 1.2f, 1.4f);
					} else {
						endAction();
					}
				}
			}
			case GRAB_HOLD -> tickGrab(level, e);
			case BOLTS -> {
				if (e < BOLTS_T && e % 2 == 0) {
					runesAtHands(level);
				}
				if (t != null && (e == BOLTS_T || e == BOLTS_T + 6 || e == BOLTS_T + 12)) {
					DoomProjectileEntity.shoot(level, this, DoomProjectileEntity.BOLT, gauntlet(e != BOLTS_T + 6), t, 0.55, DoomTuning.BOLT);
					DoomFx.sound(level, position(), SoundEvents.EVOKER_CAST_SPELL, 1.0f, 1.3f);
				}
				if (e >= BOLTS_T + 20) {
					endAction();
				}
			}
			case BIND -> {
				if (e < BIND_T && e % 3 == 0) {
					DoomFx.runes(level, actionPos, 2.5, tickCount);
				}
				if (e == BIND_T) {
					for (LivingEntity v : DoomCombat.around(level, this, actionPos.add(0, 0.5, 0), 2.8)) {
						if (v instanceof ServerPlayer sp && Math.abs(v.getY() - actionPos.y) < 3) {
							bind(level, sp);
						}
					}
				}
				if (e >= BIND_T + 6) {
					endAction();
				}
			}
			case DEMONS -> {
				if (e < DEMONS_T && e % 3 == 0) {
					DoomFx.runes(level, position().subtract(0, 1.4, 0), 3.0, tickCount);
				}
				if (e == DEMONS_T) {
					summonDemons(level, t, 3);
				}
				if (e >= DEMONS_T + 8) {
					endAction();
				}
			}
			case CLONES -> {
				if (e < CLONES_T && e % 2 == 0) {
					DoomFx.ring(level, DoomFx.GREEN, position().add(0, 1, 0), 1.0 + e * 0.15, 20);
				}
				if (e == CLONES_T) {
					splitIntoClones(level, t);
				}
				if (e >= CLONES_T + 6) {
					endAction();
				}
			}
			case TELEPORT -> tickTeleport(level, t, e);
			case COMBO -> {
				if (e < COMBO_T && e % 2 == 0) {
					runesAtHands(level);
				}
				tickBeam(level, t, e, COMBO_T, COMBO_END - 6);
				if (t != null && (e == COMBO_T + 6 || e == COMBO_T + 12 || e == COMBO_T + 18 || e == COMBO_T + 24)) {
					DoomProjectileEntity.shoot(level, this, DoomProjectileEntity.BOLT, gauntlet(false), t, 0.55, DoomTuning.BOLT);
				}
				if (e >= COMBO_END) {
					endAction();
				}
			}
			case STEAL -> {
				if (t != null && e % 2 == 0) {
					Vec3 over = t.position().add(0, t.getBbHeight() + 0.8, 0);
					DoomFx.ring(level, DoomFx.GREEN, over, 0.8, 10);
					DoomFx.line(level, DoomFx.GREEN, gauntlet(true), over, 1.2);
				}
				if (e == STEAL_T) {
					if (t instanceof ServerPlayer sp && t.distanceTo(this) < 32 && hasLineOfSight(t)) {
						stealPower(level, sp);
					}
				}
				if (e >= STEAL_T + 6) {
					endAction();
				}
			}
			case STOLEN -> tickStolen(level, t, e);
			case KNEEL, STARFALL, UNMAKE -> tickUltimate(level, t, e);
			case REPULSE -> tickRepulse(level, e);
			case BANDS -> tickBands(level, e);
			case HEX -> tickHex(level, e);
			case LANCE -> tickLance(level, e);
			case ORBITAL -> tickOrbital(level, e);
			case GATE -> tickGate(level, e);
			case INCURSION -> tickIncursion(level, e);
			case WRATH -> tickWrath(level, e);
			case JUDGEMENT -> tickJudgement(level, e);
			default -> endAction();
		}
	}

	// ---------------------------------------------------------------- v0.18.8 moves

	private Vec3 groundUnder() {
		return new Vec3(getX(), level() instanceof ServerLevel l ? DoombotEntity.groundAt(l, getX(), getZ(), getY()) : getY(), getZ());
	}

	/** Kinetic Repulse: arms crossed, a red ring shows the 7-block reach, then a force wave throws everyone inside out. */
	private void tickRepulse(ServerLevel level, int e) {
		Vec3 g = groundUnder();
		if (e < REPULSE_T && e % 3 == 0) {
			DoomFx.ring(level, DoomFx.RED, g.add(0, 0.15, 0), 7.0, 36);
			DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.3, getZ(), 4, 0.3, 0.3, 0.3, 0.1);
		}
		if (e == REPULSE_T) {
			DoomCombat.blast(level, this, position().add(0, 1, 0), 7.0, DoomTuning.REPULSE, 1.6);
			for (int i = 0; i < 4; i++) {
				DoomFx.ring(level, DoomFx.GREEN_BIG, g.add(0, 0.5 + i * 0.4, 0), 2.0 + i * 1.6, 30);
			}
			DoomFx.sound(level, position(), SoundEvents.WARDEN_SONIC_BOOM, 1.6f, 1.4f);
		}
		if (e >= REPULSE_T + 10) {
			endAction();
		}
	}

	/** Crimson Bands: a red rune line from his hand for 1 s, then bands snap shut on everyone along it (rooted 2 s). */
	private void tickBands(ServerLevel level, int e) {
		Vec3 from = gauntlet(true);
		Vec3 to = marks.isEmpty() ? from.add(getLookAngle().scale(24)) : marks.get(0);
		if (e < BANDS_T && e % 2 == 0) {
			DoomFx.line(level, DoomFx.CRIMSON, from, to, 1.2);
			runesAtHands(level);
		}
		if (e == BANDS_T) {
			for (LivingEntity v : DoomCombat.alongRay(level, this, from, to, 1.2)) {
				if (DoomCombat.hit(this, v, DoomTuning.BANDS, true) && v instanceof ServerPlayer sp) {
					bind(level, sp, DoomTuning.BANDS_ROOT, 99);
				}
				DoomFx.forced(level, DoomFx.CRIMSON, v.getX(), v.getY() + 1, v.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
			}
			DoomFx.sound(level, position(), SoundEvents.CHAIN_BREAK, 1.6f, 0.6f);
		}
		if (e >= BANDS_T + 8) {
			endAction();
		}
	}

	/** Hex Rings: three bands round him (0-4, 4-8, 8-12) glow red in turn and go off inside out, {@link #HEX_GAP} ticks apart. */
	private void tickHex(ServerLevel level, int e) {
		Vec3 c = actionPos.add(0, 0.15, 0);
		for (int k = 0; k < 3; k++) {
			int fire = HEX_T + k * HEX_GAP;
			int warn = k == 0 ? 0 : fire - HEX_GAP - 4;
			if (e >= warn && e < fire && e % 3 == 0) {
				DoomFx.band(level, DoomFx.RED, c, k * 4.0, k * 4.0 + 4.0, 20 + k * 14);
			}
			if (e == fire) {
				for (LivingEntity v : DoomCombat.around(level, this, actionPos, k * 4.0 + 4.5)) {
					double dx = v.getX() - actionPos.x, dz = v.getZ() - actionPos.z, r = Math.sqrt(dx * dx + dz * dz);
					if (r >= k * 4.0 && r < k * 4.0 + 4.0 && Math.abs(v.getY() - actionPos.y) < 4) {
						DoomCombat.hit(this, v, DoomTuning.HEX, false);
					}
				}
				DoomFx.band(level, DoomFx.GREEN_BIG, c.add(0, 0.4, 0), k * 4.0, k * 4.0 + 4.0, 30 + k * 16);
				DoomFx.sound(level, actionPos, SoundEvents.EVOKER_CAST_SPELL, 1.6f, 0.7f + k * 0.2f);
			}
		}
		if (e >= HEX_T + 2 * HEX_GAP + 10) {
			endAction();
		}
	}

	/** Rift Lance: a violet rift opens under the target (1.2 s), then erupts. */
	private void tickLance(ServerLevel level, int e) {
		if (e < LANCE_T && e % 2 == 0) {
			DoomFx.ring(level, DoomFx.RIFT_BIG, actionPos.add(0, 0.15, 0), 1.8, 16);
			DoomFx.forced(level, ParticleTypes.REVERSE_PORTAL, actionPos.x, actionPos.y + 0.3, actionPos.z, 4, 0.6, 0.1, 0.6, 0.05);
		}
		if (e == LANCE_T) {
			for (LivingEntity v : DoomCombat.around(level, this, actionPos.add(0, 1, 0), 3.0)) {
				double dx = v.getX() - actionPos.x, dz = v.getZ() - actionPos.z;
				if (dx * dx + dz * dz <= 4.0 && v.getY() - actionPos.y > -1 && v.getY() - actionPos.y < 4 && DoomCombat.hit(this, v, DoomTuning.LANCE, false)) {
					v.push(0, 1.0, 0);
					v.hurtMarked = true;
				}
			}
			DoomFx.column(level, DoomFx.RIFT_BIG, actionPos, 7, 0.4);
			DoomFx.sound(level, actionPos, SoundEvents.ENDER_DRAGON_SHOOT, 1.4f, 0.7f);
		}
		if (e >= LANCE_T + 10) {
			endAction();
		}
	}

	/** Orbital Strike (set piece, phase 1): three 5-wide lanes sweep red for 2 s, then a beam from orbit strikes down each in turn. */
	private void tickOrbital(ServerLevel level, int e) {
		Vec3 perp = new Vec3(-laneDir.z, 0, laneDir.x);
		for (int i = 0; i < marks.size(); i++) {
			double o = marks.get(i).x;
			int fire = ORBITAL_T + i * ORBITAL_GAP;
			if (e < fire && e % 4 == 0) {
				for (int s = -1; s <= 1; s += 2) {
					Vec3 mid = actionPos.add(perp.scale(o + s * 2.5)).add(0, 0.2, 0);
					DoomFx.line(level, DoomFx.RED, mid.subtract(laneDir.scale(22)), mid.add(laneDir.scale(22)), 1.6);
				}
			}
			if (e == fire) {
				for (LivingEntity v : DoomCombat.around(level, this, actionPos, 30)) {
					if (inLane(actionPos, laneDir, o, v.position()) && v.getY() - actionPos.y < 10) {
						DoomCombat.hit(this, v, DoomTuning.ORBITAL, false, true);
					}
				}
				Vec3 mid = actionPos.add(perp.scale(o));
				for (int k = -22; k <= 22; k += 3) {
					Vec3 p = mid.add(laneDir.scale(k));
					DoomFx.column(level, ParticleTypes.END_ROD, p, 14, 1.4);
					DoomFx.forced(level, DoomFx.GREEN_BIG, p.x, p.y + 0.4, p.z, 3, 1.0, 0.2, 1.0, 0.02);
				}
				DoomFx.forced(level, ParticleTypes.EXPLOSION, mid.x, mid.y + 0.5, mid.z, 6, 1.5, 0.2, 1.5, 0);
				DoomFx.sound(level, mid, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, 1.4f);
				DoomFx.shake(level, mid, 0.7f, 10, 40);
			}
		}
		if (e >= ORBITAL_T + marks.size() * ORBITAL_GAP + 10) {
			endSetPiece(level);
		}
	}

	/** Gate of the Dark Dimension (set piece, phase 2): a rune gate over the arena; he channels and mystic fire falls on marked spots. */
	private void tickGate(ServerLevel level, int e) {
		Vec3 gate = new Vec3(actionPos.x, Math.max(actionPos.y, getY()) + 11, actionPos.z);
		if (e % 3 == 0) {
			double r = Math.min(9.0, 2.0 + e * 0.35);
			DoomFx.ring(level, DoomFx.GREEN_BIG, gate, r, 40);
			DoomFx.ring(level, DoomFx.GREEN, gate.add(0, -0.3, 0), r * 0.7, 28);
			DoomFx.line(level, DoomFx.GREEN, gauntlet(true), gate, 1.5);
			DoomFx.line(level, DoomFx.GREEN, gauntlet(false), gate, 1.5);
		}
		if (e >= GATE_OPEN && e < GATE_END && (e - GATE_OPEN) % 8 == 0) {
			List<Vec3> spots = new ArrayList<>();
			for (LivingEntity v : DoomCombat.around(level, this, actionPos, 40)) {
				if (v instanceof Player) {
					double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 1.8;
					spots.add(new Vec3(v.getX() + Math.cos(a) * r, v.getY(), v.getZ() + Math.sin(a) * r));
				}
			}
			double a = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 9;
			spots.add(actionPos.add(Math.cos(a) * r, 0, Math.sin(a) * r));
			for (Vec3 s : spots) {
				Vec3 dest = new Vec3(s.x, DoombotEntity.groundAt(level, s.x, s.z, s.y), s.z);
				DoomProjectileEntity.lob(level, this, DoomProjectileEntity.HEXFIRE, dest.add(0, 18, 0), dest, 20, DoomTuning.GATE_FIRE);
			}
			DoomFx.sound(level, gate, SoundEvents.EVOKER_CAST_SPELL, 1.6f, 0.5f);
		}
		if (e >= GATE_END) {
			endSetPiece(level);
		}
	}

	/** Incursion (set piece, phase 3): two great rifts pull everything to the middle for 3 s, then the worlds collide there. */
	private void tickIncursion(ServerLevel level, int e) {
		if (e % 3 == 0) {
			DoomFx.ring(level, e >= INCURSION_PULL ? DoomFx.RED_BIG : DoomFx.RIFT_BIG, actionPos.add(0, 0.2, 0), 8.0, 44);
		}
		if (e >= INCURSION_PULL && e < INCURSION_HIT) {
			for (LivingEntity v : DoomCombat.around(level, this, actionPos, 26)) {
				Vec3 d = actionPos.subtract(v.position()).multiply(1, 0, 1);
				if (d.lengthSqr() > 2.0) {
					Vec3 pull = d.normalize().scale(0.055);
					v.push(pull.x, 0, pull.z);
					v.hurtMarked = true;
				}
			}
			if (e % 4 == 0) {
				for (int s = -1; s <= 1; s += 2) {
					Vec3 rift = actionPos.add(laneDir.scale(14 * s)).add(0, 2, 0);
					DoomFx.line(level, DoomFx.RIFT, rift, actionPos.add(0, 1, 0), 1.0);
				}
			}
			if (e % 10 == 0) {
				DoomFx.sound(level, actionPos, SoundEvents.PORTAL_TRAVEL, 0.25f, 0.5f + (e - INCURSION_PULL) / 120f);
			}
		}
		if (e == INCURSION_HIT) {
			DoomCombat.bigBlast(level, this, actionPos.add(0, 1, 0), 8.0, DoomTuning.INCURSION, 1.8);
			DoomFx.forced(level, ParticleTypes.FLASH, actionPos.x, actionPos.y + 1, actionPos.z, 1, 0, 0, 0, 0);
			DoomFx.forced(level, DoomFx.RIFT_BIG, actionPos.x, actionPos.y + 1, actionPos.z, 140, 4, 2, 4, 0.3);
			DoomFx.forced(level, ParticleTypes.EXPLOSION_EMITTER, actionPos.x, actionPos.y + 1, actionPos.z, 1, 0, 0, 0, 0);
			DoomFx.sound(level, actionPos, SoundEvents.GENERIC_EXPLODE.value(), 2.5f, 0.5f);
			DoomFx.shake(level, actionPos, 1.4f, 20, 64);
		}
		if (e >= INCURSION_HIT + 15) {
			endSetPiece(level);
		}
	}

	/** The Wrath spokes' directions at {@code e} (flat unit vectors). */
	public List<Vec3> wrathSpokes(float e) {
		float base = (float) aim().x + wrathTurn(e);
		List<Vec3> out = new ArrayList<>();
		for (int k = 0; k < WRATH_SPOKES; k++) {
			double a = base + k * Math.PI * 2 / WRATH_SPOKES;
			out.add(new Vec3(Math.cos(a), 0, Math.sin(a)));
		}
		return out;
	}

	/** Doom's Wrath (set piece, phase 4): six red spokes (1.5 s), then six beams fire and turn 60 degrees over 4 s. Move with the gaps. */
	private void tickWrath(ServerLevel level, int e) {
		Vec3 from = position().add(0, 1.0, 0);
		List<Vec3> spokes = wrathSpokes(e);
		if (e < WRATH_T) {
			if (e % 3 == 0) {
				for (Vec3 d : spokes) {
					DoomFx.line(level, DoomFx.RED, from, from.add(d.scale(WRATH_REACH)), 1.4);
				}
			}
			if (e == WRATH_T - 4) {
				DoomFx.shake(level, position(), 0.8f, 10, 40);
				DoomFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.6f);
			}
			return;
		}
		if (e <= WRATH_END) {
			com.projecthero.mod.beamclash.BeamClash.report(this, from, spokes.get(0), WRATH_REACH, 2.0f, 0xFF3020);
			if (e % 5 == 0 && !com.projecthero.mod.beamclash.BeamClash.inClash(this)) {
				for (Vec3 d : spokes) {
					Vec3 end = from.add(d.scale(WRATH_REACH));
					HitResult hr = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
					Vec3 stop = hr.getType() == HitResult.Type.MISS ? end : hr.getLocation();
					for (LivingEntity v : DoomCombat.alongRay(level, this, from, stop, 0.7)) {
						DoomCombat.hit(this, v, DoomTuning.WRATH, true);
					}
				}
			}
			if (e % 10 == 0) {
				DoomFx.sound(level, from, SoundEvents.BEACON_AMBIENT, 1.8f, 0.6f);
			}
			return;
		}
		if (e >= WRATH_END + 10) {
			entityData.set(AIM, new Vector3f());
			endSetPiece(level);
		}
	}

	/** Judgement (set piece, phase 5): a sun of gold light charges for 4 s; then everyone not in an Aegis shard's shadow is struck. */
	private void tickJudgement(ServerLevel level, int e) {
		Vec3 sun = position().add(0, 5.5 * getScale(), 0);
		List<DoomCoreEntity> shards = liveAegis(level);
		if (e < JUDGE_T) {
			if (e % 2 == 0) {
				double r = 0.4 + e * 0.03;
				DoomFx.forced(level, DoomFx.GOLD_BIG, sun.x, sun.y, sun.z, 6 + e / 6, r, r, r, 0.02);
			}
			if (e % 4 == 0) {
				for (DoomCoreEntity c : shards) {
					// its shadow: the safe strip behind the shard, away from Doom
					Vec3 away = c.position().subtract(position()).multiply(1, 0, 1);
					away = away.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : away.normalize();
					Vec3 base = new Vec3(c.getX(), DoombotEntity.groundAt(level, c.getX(), c.getZ(), c.getY()) + 0.15, c.getZ());
					DoomFx.line(level, DoomFx.SAFE, base.add(away.scale(0.5)), base.add(away.scale(4.5)), 0.6);
					Vec3 side = new Vec3(-away.z, 0, away.x).scale(1.4);
					DoomFx.line(level, DoomFx.SAFE, base.add(side).add(away.scale(0.5)), base.add(side).add(away.scale(4.5)), 0.9);
					DoomFx.line(level, DoomFx.SAFE, base.subtract(side).add(away.scale(0.5)), base.subtract(side).add(away.scale(4.5)), 0.9);
				}
			}
			if (e % 20 == 0) {
				DoomFx.sound(level, sun, SoundEvents.BEACON_POWER_SELECT, 2.0f, 0.5f + e / 160f);
			}
		}
		if (e == JUDGE_T) {
			for (LivingEntity v : DoomCombat.around(level, this, position(), 64)) {
				boolean safe = false;
				for (DoomCoreEntity c : shards) {
					safe |= shadowed(position(), c.position(), v.position());
				}
				if (!safe && DoomCombat.hit(this, v, DoomTuning.JUDGEMENT, false, true)) {
					DoomFx.column(level, DoomFx.GOLD_BIG, v.position(), 8, 0.5);
				}
			}
			DoomFx.forced(level, ParticleTypes.FLASH, sun.x, sun.y, sun.z, 1, 0, 0, 0, 0);
			DoomFx.forced(level, DoomFx.GOLD_BIG, getX(), getY() + 1, getZ(), 160, 14, 2, 14, 0.2);
			DoomFx.sound(level, position(), SoundEvents.TOTEM_USE, 2.0f, 0.6f);
			DoomFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.8f);
			DoomFx.shake(level, position(), 1.3f, 20, 64);
			clearAegis(level);
		}
		if (e >= JUDGE_T + 20) {
			endSetPiece(level);
		}
	}

	private void runesAtHands(ServerLevel level) {
		for (boolean r : new boolean[] { true, false }) {
			Vec3 h = gauntlet(r);
			DoomFx.forced(level, DoomFx.GREEN, h.x, h.y, h.z, 2, 0.15, 0.15, 0.15, 0.0);
			DoomFx.forced(level, ParticleTypes.ENCHANT, h.x, h.y, h.z, 2, 0.2, 0.2, 0.2, 0.3);
		}
	}

	private void tickBeam(ServerLevel level, LivingEntity t, int e, int charge, int end) {
		Vec3 from = gauntlet(true);
		if (t != null) {
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.5, 0);
			// it sweeps after the target at a fixed pace: run sideways and it misses
			Vec3 d = want.subtract(beamAim);
			double step = e < charge ? 0.6 : 0.22;
			beamAim = d.length() <= step ? want : beamAim.add(d.normalize().scale(step));
		}
		Vec3 dir = beamAim.subtract(from);
		if (dir.lengthSqr() < 1.0e-4) {
			dir = getLookAngle();
		}
		Vec3 end3 = from.add(dir.normalize().scale(40));
		HitResult hr = level.clip(new ClipContext(from, end3, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 stop = hr.getType() == HitResult.Type.MISS ? end3 : hr.getLocation();
		entityData.set(AIM, new Vector3f((float) stop.x, (float) stop.y, (float) stop.z));
		if (e < charge) {
			if (e % 2 == 0) {
				DoomFx.forced(level, DoomFx.GREEN, from.x, from.y, from.z, 3, 0.1, 0.1, 0.1, 0.0);
				DoomFx.line(level, DoomFx.RED, from, stop, 2.0); // the aim line: get out of it
			}
			return;
		}
		if (e > end) {
			entityData.set(AIM, new Vector3f());
			if (action() == BEAM && e >= end + 10) {
				endAction();
			}
			return;
		}
		com.projecthero.mod.beamclash.BeamClash.report(this, from, dir, 40, 2.0f, 0x3CFF6A);
		if (e % 4 == 0 && !com.projecthero.mod.beamclash.BeamClash.inClash(this)) {
			for (LivingEntity v : DoomCombat.alongRay(level, this, from, stop, 0.6)) {
				DoomCombat.hit(this, v, DoomTuning.BEAM, true);
			}
			DoomFx.forced(level, DoomFx.GREEN_BIG, stop.x, stop.y, stop.z, 6, 0.3, 0.3, 0.3, 0.05);
		}
		if (e % 10 == 0) {
			DoomFx.sound(level, from, SoundEvents.BEACON_AMBIENT, 1.5f, 1.8f);
		}
	}

	private void tickGrab(ServerLevel level, int e) {
		LivingEntity v = grabbed != null && level.getEntity(grabbed) instanceof LivingEntity l && l.isAlive() ? l : null;
		if (v == null) {
			releaseGrab(level, false);
			endAction();
			return;
		}
		Vec3 fwd = getLookAngle().multiply(1, 0, 1).normalize();
		Vec3 hold = position().add(fwd.scale(1.3 * getScale())).add(0, 0.4, 0);
		v.teleportTo(hold.x, hold.y, hold.z);
		v.setDeltaMovement(Vec3.ZERO);
		v.fallDistance = 0;
		DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, v.getX(), v.getY() + 1, v.getZ(), 6, 0.3, 0.6, 0.3, 0.2);
		if (e % 10 == 5) {
			DoomCombat.hit(this, v, DoomTuning.GRAB_SHOCK, true);
			DoomFx.sound(level, v.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.6f);
		}
		boolean broken = grabTaken >= getMaxHealth() * DoomTuning.GRAB_BREAK;
		if (broken || e >= GRAB_HOLD_T) {
			releaseGrab(level, true);
			if (broken) {
				say(level, "grab_broken");
				stagger(level, 30);
			} else {
				endAction();
			}
		}
	}

	private void releaseGrab(ServerLevel level, boolean throwThem) {
		if (grabbed != null && level.getEntity(grabbed) instanceof LivingEntity v) {
			if (throwThem) {
				Vec3 fwd = getLookAngle().multiply(1, 0, 1).normalize();
				v.setDeltaMovement(fwd.x * 1.8, 0.7, fwd.z * 1.8);
				v.hurtMarked = true;
			}
		}
		grabbed = null;
		grabTaken = 0;
	}

	public boolean holding(Entity e) {
		return grabbed != null && e.getUUID().equals(grabbed);
	}

	// binding

	/** Roots {@code p} in a glyph until they mash free ({@link DoomTuning#BIND_SWINGS} swings) or it fades. Public for tests. */
	public void bind(ServerLevel level, ServerPlayer p) {
		bind(level, p, DoomTuning.BIND_TICKS, 0);
	}

	/** v0.18.8: a root of {@code ticks}; {@code swingsHeld} > 0 makes it unbreakable by swinging (the Crimson Bands). */
	public void bind(ServerLevel level, ServerPlayer p, int ticks, int swingsHeld) {
		bound.put(p.getUUID(), new int[] { tickCount + ticks, -swingsHeld, p.swingTime });
		boundAt.put(p.getUUID(), p.position());
		p.displayClientMessage(swingsHeld > 0 ? Component.translatable("message.projecthero.doom.bands").withStyle(ChatFormatting.RED)
				: Component.translatable("message.projecthero.doom.bound", DoomTuning.BIND_SWINGS).withStyle(ChatFormatting.GREEN), true);
		DoomFx.sound(level, p.position(), SoundEvents.CHAIN_PLACE, 1.5f, 0.6f);
	}

	public boolean isBound(Player p) {
		return bound.containsKey(p.getUUID());
	}

	private void tickBound(ServerLevel level) {
		Iterator<Map.Entry<UUID, int[]>> it = bound.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, int[]> en = it.next();
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(en.getKey());
			int[] s = en.getValue();
			if (p == null || !p.isAlive() || p.level() != level || tickCount >= s[0]) {
				it.remove();
				boundAt.remove(en.getKey());
				continue;
			}
			// a new swing (the attack key) counts toward breaking free
			if (p.swinging && p.swingTime < s[2] || p.swinging && s[2] < 0) {
				s[1]++;
			}
			s[2] = p.swinging ? p.swingTime : 99;
			if (s[1] >= DoomTuning.BIND_SWINGS) {
				it.remove();
				boundAt.remove(en.getKey());
				p.displayClientMessage(Component.translatable("message.projecthero.doom.unbound").withStyle(ChatFormatting.GREEN), true);
				DoomFx.forced(level, DoomFx.GREEN_BIG, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.1);
				continue;
			}
			Vec3 at = boundAt.get(en.getKey());
			if (at != null && p.position().distanceToSqr(at) > 0.25) {
				p.teleportTo(at.x, at.y, at.z);
			}
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			if (tickCount % 5 == 0) {
				if (s[1] < 0) {
					DoomFx.ring(level, DoomFx.CRIMSON, p.position().add(0, 1.0, 0), 0.7, 10);
					DoomFx.ring(level, DoomFx.CRIMSON, p.position().add(0, 0.4, 0), 0.7, 10);
				} else {
					DoomFx.runes(level, p.position(), 0.9, tickCount);
					p.displayClientMessage(Component.translatable("message.projecthero.doom.bound_mash", DoomTuning.BIND_SWINGS - s[1])
							.withStyle(ChatFormatting.GREEN), true);
				}
			}
		}
	}

	// summons

	private void summonBots(ServerLevel level, Vec3 at, int n) {
		int alive = 0;
		for (DoombotEntity b : level.getEntitiesOfClass(DoombotEntity.class, getBoundingBox().inflate(48), b -> b.side() == null)) {
			alive++;
		}
		DoomClockEvent ev = event(level);
		for (int i = 0; i < n && alive + i < 6; i++) {
			DoombotEntity b = DoombotEntity.spawn(level, at.add(i - 1, 0, 0), false);
			if (b != null && ev != null) {
				ev.own(b);
			}
		}
		DoomFx.sound(level, at, SoundEvents.END_PORTAL_SPAWN, 1.0f, 1.6f);
	}

	private void summonDemons(ServerLevel level, LivingEntity t, int n) {
		DoomClockEvent ev = event(level);
		int alive = level.getEntitiesOfClass(Vex.class, getBoundingBox().inflate(48), v -> v.getTags().contains(DoomCombat.DOOM_SIDE)).size();
		for (int i = 0; i < n && alive + i < 6; i++) {
			Vex v = EntityType.VEX.create(level);
			if (v == null) {
				continue;
			}
			double a = i * Math.PI * 2 / n;
			v.moveTo(getX() + Math.cos(a) * 2, getY() + 1.5, getZ() + Math.sin(a) * 2, 0f, 0f);
			v.setOwner(this);
			v.setLimitedLife(DoomTuning.DEMON_LIFE);
			v.addTag(DoomCombat.DOOM_SIDE);
			v.setCustomName(Component.translatable("entity.projecthero.mystic_imp"));
			if (t != null) {
				v.setTarget(t);
			}
			level.addFreshEntity(v);
			if (ev != null) {
				ev.own(v);
			}
			DoomFx.forced(level, ParticleTypes.SOUL_FIRE_FLAME, v.getX(), v.getY(), v.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
		}
	}

	private void splitIntoClones(ServerLevel level, LivingEntity t) {
		Vec3 centre = t == null ? position() : t.position();
		double base = random.nextDouble() * Math.PI * 2;
		List<Vec3> spots = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			double a = base + i * Math.PI * 2 / 3;
			double x = centre.x + Math.cos(a) * 8, z = centre.z + Math.sin(a) * 8;
			spots.add(new Vec3(x, Math.max(DoombotEntity.groundAt(level, x, z, getY()) + 1.5, centre.y + 1), z));
		}
		int real = random.nextInt(3);
		for (int i = 0; i < 3; i++) {
			if (i == real) {
				DoomFx.poof(level, position());
				teleportTo(spots.get(i).x, spots.get(i).y, spots.get(i).z);
				continue;
			}
			DoctorDoomEntity c = DoomEntityTypes.DOCTOR_DOOM.create(level);
			if (c == null) {
				continue;
			}
			c.setFlag(FLAG_CLONE, true);
			c.entityData.set(PHASE, entityData.get(PHASE));
			c.setFlag(FLAG_CRACKED, cracked());
			c.parent = getUUID();
			c.cloneUntil = DoomTuning.CLONE_LIFE;
			c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0);
			c.setHealth(1f);
			c.moveTo(spots.get(i).x, spots.get(i).y, spots.get(i).z, getYRot(), 0f);
			c.addTag(DoomCombat.DOOM_SIDE);
			if (t != null) {
				c.setTarget(t);
			}
			level.addFreshEntity(c);
			clones.add(c.getUUID());
			DoomFx.poof(level, spots.get(i));
		}
	}

	private void cloneTick(ServerLevel level) {
		Entity p = parent == null ? null : level.getEntity(parent);
		if (p == null || !p.isAlive() || tickCount > cloneUntil) {
			DoomFx.poof(level, position());
			discard();
			return;
		}
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			t = target(level);
		}
		hover(level, t, false);
		if (t != null && tickCount % 50 == 25 && hasLineOfSight(t)) {
			startAction(BOLTS);
			DoomProjectileEntity.shoot(level, this, DoomProjectileEntity.CLONE_BOLT, gauntlet(true), t, 0.5, DoomTuning.CLONE_BOLT);
		}
		if (tickCount % 50 == 35) {
			startAction(IDLE);
		}
	}

	// teleport strike

	private void tickTeleport(ServerLevel level, LivingEntity t, int e) {
		int[] marksAt = { 0, 30 };
		for (int k = 0; k < 2; k++) {
			int s = marksAt[k];
			if (t != null && e >= s && e < s + TELE_T && e % 2 == 0) {
				DoomFx.ring(level, DoomFx.GREEN, t.position().add(0, 0.1, 0), 1.6, 16);
				DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 2, 0.3, 0.6, 0.3, 0.01);
			}
			if (t != null && e == s + TELE_T) {
				Vec3 back = t.getLookAngle().multiply(1, 0, 1);
				back = back.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : back.normalize();
				Vec3 to = t.position().subtract(back.scale(2.2)).add(0, 0.3, 0);
				DoomFx.poof(level, position());
				teleportTo(to.x, to.y, to.z);
				DoomFx.poof(level, to);
				DoomFx.sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 1.2f, 0.5f);
				getLookControl().setLookAt(t);
			}
			if (t != null && e == s + TELE_T + 4) {
				swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				Vec3 front = position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
				for (LivingEntity v : DoomCombat.around(level, this, front.add(0, 1, 0), 2.6)) {
					if (DoomCombat.hit(this, v, DoomTuning.TELE_STRIKE, false)) {
						v.push(0, 0.8, 0);
						v.hurtMarked = true;
					}
				}
				DoomFx.forced(level, DoomFx.GREEN_BIG, front.x, front.y + 1, front.z, 20, 0.6, 0.6, 0.6, 0.1);
				DoomFx.sound(level, front, SoundEvents.PLAYER_ATTACK_STRONG, 1.5f, 0.6f);
			}
		}
		if (e >= 30 + TELE_T + 12) {
			endAction();
		}
	}

	// ---------------------------------------------------------------- the power steal (phase 4)

	/** Takes {@code p}'s power for 15 s: they can't use it, and Doom uses his own version of it. Public for tests. */
	public void stealPower(ServerLevel level, ServerPlayer p) {
		PowerSuppression.suppress(p, DoomTuning.STEAL_TICKS);
		stolenFrom = p.getUUID();
		stealUntil = tickCount + DoomTuning.STEAL_TICKS;
		family = familyOf(p);
		setFlag(FLAG_STOLEN, true);
		readyAt.put(STOLEN, tickCount + 20);
		Component power = com.projecthero.mod.squad.HeroIdentity.render(com.projecthero.mod.squad.HeroIdentity.describe(p));
		p.sendSystemMessage(Component.translatable("message.projecthero.doom.stolen_you", DoomTuning.STEAL_TICKS / 20).withStyle(ChatFormatting.DARK_GREEN));
		if (com.projecthero.mod.doomarmour.DoomArmour.hasPower(p)) { // v0.18.11: his own armour
			p.sendSystemMessage(Component.translatable("message.projecthero.doom.only_one").withStyle(ChatFormatting.GREEN));
		}
		String seen = com.projecthero.mod.squad.HeroIdentity.shown(p); // v0.18.11: a cloaked Iron Man suit is not named to the others
		for (ServerPlayer o : near(level, 64)) {
			o.displayClientMessage(Component.translatable("message.projecthero.doom.stolen", p.getDisplayName(), o == p || !seen.isEmpty() ? power : Component.literal("???")).withStyle(ChatFormatting.GREEN), true);
		}
		DoomFx.line(level, DoomFx.GREEN_BIG, p.position().add(0, 1, 0), position().add(0, 1.4, 0), 0.6);
		DoomFx.sound(level, position(), SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.4f);
	}

	/** Which of Doom's versions a stolen power becomes. */
	public static byte familyOf(ServerPlayer p) {
		String k = com.projecthero.mod.squad.HeroIdentity.describe(p);
		if (k.contains("hulk") || k.contains("viltrumite") || k.contains("kryptonian") || k.contains("all_might") || k.contains("super_soldier") || k.contains("titan")
				|| k.contains("wolverine") || k.contains("saiyan") || k.contains("shazam") || k.contains("banner")) {
			return FAM_STRENGTH;
		}
		if (k.contains("thor") || k.contains("storm") || k.contains("black_panther") || k.contains("blue_beetle")) {
			return FAM_LIGHTNING;
		}
		if (k.contains("speed") || k.contains("flash") || k.contains("quicksilver")) {
			return FAM_SPEED;
		}
		if (k.contains("ghost_rider") || k.contains("starfire") || k.contains("human_torch")) {
			return FAM_FIRE;
		}
		return FAM_ENERGY;
	}

	public byte family() {
		return family;
	}

	private void tickSteal(ServerLevel level) {
		if (stolenFrom != null && tickCount >= stealUntil) {
			restoreStolen(level);
		}
	}

	private void restoreStolen(ServerLevel level) {
		if (stolenFrom == null) {
			return;
		}
		ServerPlayer p = level.getServer().getPlayerList().getPlayer(stolenFrom);
		if (p != null) {
			PowerSuppression.release(p);
			p.displayClientMessage(Component.translatable("message.projecthero.doom.power_back").withStyle(ChatFormatting.AQUA), true);
		}
		stolenFrom = null;
		setFlag(FLAG_STOLEN, false);
	}

	private void planStolen(ServerLevel level, LivingEntity t) {
		marks.clear();
		Vec3 c = t == null ? position() : t.position();
		switch (family) {
			case FAM_LIGHTNING -> {
				for (int i = 0; i < 5; i++) {
					double a = random.nextDouble() * Math.PI * 2, r = i == 0 ? 0 : 2 + random.nextDouble() * 4;
					double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
					marks.add(new Vec3(x, DoombotEntity.groundAt(level, x, z, c.y), z));
				}
			}
			case FAM_SPEED -> {
				for (int i = 0; i < 4; i++) {
					double a = random.nextDouble() * Math.PI * 2;
					marks.add(c.add(Math.cos(a) * 8, 0, Math.sin(a) * 8));
				}
			}
			default -> marks.add(c);
		}
	}

	private void tickStolen(ServerLevel level, LivingEntity t, int e) {
		Vec3 me = position();
		switch (family) {
			case FAM_STRENGTH -> {
				if (e < STOLEN_T && e % 3 == 0) {
					DoomFx.ring(level, DoomFx.RED, new Vec3(getX(), DoombotEntity.groundAt(level, getX(), getZ(), getY()) + 0.1, getZ()), 8.0, 40);
				}
				if (e == STOLEN_T) {
					Vec3 g = new Vec3(getX(), DoombotEntity.groundAt(level, getX(), getZ(), getY()), getZ());
					DoomCombat.blast(level, this, g.add(0, 0.5, 0), 8.0, DoomTuning.STOLEN, 1.4);
					DoomFx.shake(level, g, 1.0f, 14, 32);
					DoomFx.forced(level, ParticleTypes.EXPLOSION, g.x, g.y, g.z, 8, 4, 0.2, 4, 0);
					DoomFx.sound(level, g, SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.6f);
				}
			}
			case FAM_LIGHTNING -> {
				if (e < STOLEN_T && e % 3 == 0) {
					for (Vec3 m : marks) {
						DoomFx.ring(level, DoomFx.RED, m.add(0, 0.1, 0), 2.0, 14);
					}
				}
				if (e == STOLEN_T) {
					for (Vec3 m : marks) {
						LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
						if (bolt != null) {
							bolt.moveTo(m.x, m.y, m.z);
							bolt.setVisualOnly(true);
							level.addFreshEntity(bolt);
						}
						DoomCombat.blast(level, this, m.add(0, 0.5, 0), 2.2, DoomTuning.STOLEN, 0.4);
					}
				}
			}
			case FAM_SPEED -> {
				if (e < STOLEN_T && e % 3 == 0) {
					for (Vec3 m : marks) {
						DoomFx.line(level, DoomFx.RED, me, m, 1.5);
					}
				}
				if (e >= STOLEN_T && e < STOLEN_T + marks.size() * 3 && (e - STOLEN_T) % 3 == 0) {
					Vec3 to = marks.get((e - STOLEN_T) / 3);
					for (LivingEntity v : DoomCombat.alongRay(level, this, me.add(0, 1, 0), to.add(0, 1, 0), 0.9)) {
						DoomCombat.hit(this, v, DoomTuning.STOLEN * 0.6f, true);
					}
					DoomFx.line(level, ParticleTypes.ELECTRIC_SPARK, me.add(0, 1, 0), to.add(0, 1, 0), 0.8);
					teleportTo(to.x, to.y + 1, to.z);
				}
			}
			case FAM_FIRE -> {
				Vec3 fwd = t == null ? getLookAngle() : t.position().subtract(me).normalize();
				if (e < STOLEN_T && e % 3 == 0) {
					DoomFx.line(level, DoomFx.RED, me.add(0, 1, 0), me.add(0, 1, 0).add(fwd.scale(12)), 1.5);
				}
				if (e >= STOLEN_T && e < STOLEN_T + 16) {
					for (int i = 0; i < 4; i++) {
						Vec3 v = fwd.add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.5);
						DoomFx.forced(level, ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 0, v.x, v.y, v.z, 0.9);
					}
					if (e % 4 == 0) {
						for (LivingEntity v : DoomCombat.around(level, this, me.add(fwd.scale(6)), 6)) {
							Vec3 to = v.position().subtract(me);
							if (to.normalize().dot(fwd) > 0.6 && DoomCombat.hit(this, v, DoomTuning.STOLEN * 0.4f, true)) {
								v.igniteForSeconds(4);
							}
						}
					}
				}
			}
			default -> {
				if (e < STOLEN_T && e % 2 == 0) {
					DoomFx.ring(level, DoomFx.GREEN, me.add(0, 1, 0), 1.0 + e * 0.3, 30);
				}
				if (e == STOLEN_T) {
					DoomCombat.blast(level, this, me.add(0, 1, 0), 9.0, DoomTuning.STOLEN, 1.2);
					DoomFx.forced(level, DoomFx.GREEN_BIG, getX(), getY() + 1, getZ(), 80, 4, 1, 4, 0.2);
					DoomFx.sound(level, me, SoundEvents.WARDEN_SONIC_BOOM, 2.0f, 0.8f);
				}
			}
		}
		if (e >= STOLEN_T + 20) {
			endAction();
		}
	}

	// ---------------------------------------------------------------- God Emperor: the ultimates (phase 5)

	private void planUltimate(ServerLevel level, byte m, LivingEntity t) {
		marks.clear();
		Vec3 c = flag(FLAG_GOD) ? Vec3.atBottomCenterOf(ThroneWorld.ORIGIN) : position();
		switch (m) {
			case KNEEL -> {
				// three safe circles on the islands (or around him, on Earth)
				List<Vec3> isl = flag(FLAG_GOD) ? ThroneArena.islands(ThroneWorld.ORIGIN, ThroneArena.RADIUS) : null;
				for (int i = 0; i < 3; i++) {
					if (isl != null) {
						marks.add(isl.get(1 + random.nextInt(isl.size() - 1)));
					} else {
						double a = random.nextDouble() * Math.PI * 2;
						double x = c.x + Math.cos(a) * 10, z = c.z + Math.sin(a) * 10;
						marks.add(new Vec3(x, DoombotEntity.groundAt(level, x, z, c.y), z));
					}
				}
			}
			case STARFALL -> {
				List<LivingEntity> victims = DoomCombat.around(level, this, position(), 48);
				for (int i = 0; i < 12; i++) {
					Vec3 base = victims.isEmpty() ? c : victims.get(i % victims.size()).position();
					double a = random.nextDouble() * Math.PI * 2, r = i < victims.size() ? 0 : 1 + random.nextDouble() * 6;
					double x = base.x + Math.cos(a) * r, z = base.z + Math.sin(a) * r;
					marks.add(new Vec3(x, DoombotEntity.groundAt(level, x, z, base.y), z));
				}
			}
			default -> {
				Vec3 dir = t == null ? getLookAngle() : t.position().subtract(position());
				marks.add(new Vec3(dir.x, 0, dir.z).normalize());
			}
		}
	}

	private void tickUltimate(ServerLevel level, LivingEntity t, int e) {
		byte m = action();
		if (e % 3 == 0 && e < ULT_T) {
			DoomFx.forced(level, DoomFx.GOLD, getX(), getY() + 2.6, getZ(), 6, 0.8, 0.4, 0.8, 0.05);
			switch (m) {
				case KNEEL -> {
					for (Vec3 s : marks) {
						DoomFx.ring(level, DoomFx.SAFE, s.add(0, 0.15, 0), 3.0, 24);
					}
				}
				case STARFALL -> {
					for (Vec3 s : marks) {
						DoomFx.ring(level, DoomFx.RED, s.add(0, 0.15, 0), 2.5, 14);
					}
				}
				default -> {
					Vec3 dir = marks.isEmpty() ? getLookAngle() : marks.get(0);
					for (int i = -2; i <= 2; i++) {
						Vec3 d = dir.yRot(i * 0.18f);
						DoomFx.line(level, DoomFx.RED, position().add(0, 0.3, 0), position().add(0, 0.3, 0).add(d.scale(22)), 1.6);
					}
				}
			}
		}
		if (e == ULT_T) {
			switch (m) {
				case KNEEL -> {
					for (LivingEntity v : DoomCombat.around(level, this, position(), 64)) {
						boolean safe = false;
						for (Vec3 s : marks) {
							double dx = v.getX() - s.x, dz = v.getZ() - s.z;
							safe |= dx * dx + dz * dz <= 9.0 && Math.abs(v.getY() - s.y) < 4;
						}
						if (!safe && DoomCombat.hit(this, v, DoomTuning.KNEEL, false)) {
							v.setDeltaMovement(0, -0.8, 0);
							v.hurtMarked = true;
							v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
						}
					}
					DoomFx.forced(level, DoomFx.GOLD, getX(), getY() + 1, getZ(), 120, 12, 1, 12, 0.1);
					DoomFx.shake(level, position(), 1.2f, 20, 64);
					DoomFx.sound(level, position(), SoundEvents.WARDEN_SONIC_BOOM, 2.0f, 0.5f);
				}
				case STARFALL -> {
					for (int i = 0; i < marks.size(); i++) {
						Vec3 s = marks.get(i);
						DoomProjectileEntity.lob(level, this, DoomProjectileEntity.STAR, s.add(0, 26, 0), s, 10 + i % 4, DoomTuning.STARFALL);
					}
				}
				default -> {
					Vec3 dir = marks.isEmpty() ? getLookAngle() : marks.get(0);
					for (LivingEntity v : DoomCombat.around(level, this, position(), 24)) {
						Vec3 to = v.position().subtract(position());
						Vec3 flat = new Vec3(to.x, 0, to.z);
						if (flat.lengthSqr() > 1.0e-3 && flat.normalize().dot(dir) > Math.cos(0.42) && DoomCombat.hit(this, v, DoomTuning.UNMAKE, false)) {
							v.push(dir.x * 1.5, 0.6, dir.z * 1.5);
							v.hurtMarked = true;
						}
					}
					for (int k = 0; k < 12; k++) {
						Vec3 p = position().add(dir.scale(2 + k * 1.8)).add(0, 1, 0);
						DoomFx.forced(level, DoomFx.GOLD, p.x, p.y, p.z, 8, 0.6 + k * 0.15, 0.6, 0.6 + k * 0.15, 0.05);
					}
					DoomFx.sound(level, position(), SoundEvents.ENDER_DRAGON_GROWL, 2.0f, 1.2f);
				}
			}
		}
		if (e >= ULT_T + 14) {
			endAction();
		}
	}

	// ---------------------------------------------------------------- phases

	private void beginTransition(ServerLevel level, int next) {
		releaseGrab(level, true);
		pendingPhase = next;
		startAction(TRANSITION);
		setFlag(FLAG_SHIELD, false);
		setDeltaMovement(Vec3.ZERO);
		DoomCinematics.phase(level, this, next);
		say(level, "phase" + next);
		DoomFx.sound(level, position(), next == 4 ? SoundEvents.GLASS_BREAK : SoundEvents.EVOKER_PREPARE_WOLOLO, 2.0f, 0.5f);
		if (next == 4) {
			setFlag(FLAG_CRACKED, true);
			DoomFx.forced(level, DoomFx.STEEL, getX(), getEyeY(), getZ(), 30, 0.2, 0.2, 0.2, 0.2);
		}
		DoomClockEvent e = event(level);
		if (e != null) {
			e.onDoomPhase(level, this, next);
		}
	}

	private void finishTransition(ServerLevel level) {
		int next = pendingPhase;
		pendingPhase = 0;
		entityData.set(PHASE, (byte) next);
		startAction(IDLE);
		nextMoveAt = tickCount + 10;
		setPieceAt = tickCount + DoomTuning.SET_PIECE_FIRST;
		readyAt.clear();
		switch (next) {
			case 3 -> pullVariants(level);
			case 4 -> setFlag(FLAG_CRACKED, true);
			case 5 -> ascend(level);
			default -> {
			}
		}
	}

	/** Test / debug: jump straight into phase {@code p} (no cutscene). */
	public void debugSetPhase(ServerLevel level, int p) {
		entityData.set(PHASE, (byte) Mth.clamp(p, 1, 5));
		setFlag(FLAG_CRACKED, p >= 4);
		setFlag(FLAG_GOD, p >= 5);
		float f = DoomTuning.PHASE_AT[Mth.clamp(p, 1, 5) - 1];
		super.setHealth(getMaxHealth() * f);
		startAction(IDLE);
	}

	/** Test / debug / respawn: sets his health to {@code f} of max (bypasses the phase floors). */
	public void debugSetHealthFraction(float f) {
		super.setHealth(getMaxHealth() * Mth.clamp(f, 0.001f, 1f));
	}

	/** He steps out of a rift: an untouchable entrance, with the arrival cutscene (v0.18.8) for everyone watching. */
	public void arrive() {
		arriveScene = true;
		startAction(ARRIVE);
	}

	/** Test / debug: finish the cutscene now. */
	public void debugFinishTransition(ServerLevel level) {
		if (action() == TRANSITION) {
			finishTransition(level);
		}
	}

	private void beginDefeat(ServerLevel level) {
		beaten = true;
		releaseGrab(level, false);
		restoreStolen(level);
		setFlag(FLAG_SHIELD, false);
		setFlag(FLAG_EXPOSED, false);
		clearAegis(level);
		startAction(DEFEATED);
		say(level, phase() >= 5 ? "slain" : early ? "early_beaten" : "beaten");
		DoomFx.sound(level, position(), SoundEvents.WITHER_DEATH, 1.5f, 1.4f);
		DoomCinematics.play(level, this, DoomCinematics.FALL); // v0.18.8
	}

	/**
	 * Phase 3, v0.18.8: the <b>Council of Dooms</b>. One variant boss and two Doom variants (Doom 2099, the Sorcerer Supreme) step
	 * out of rifts; each is fed by a Rift Tether over Doom (while any stands, Doom takes half damage).
	 */
	private void pullVariants(ServerLevel level) {
		List<String> pool = new ArrayList<>(DoomVariants.POOL);
		java.util.Collections.shuffle(pool, new java.util.Random(random.nextLong()));
		DoomClockEvent ev = event(level);
		Vec3[] offs = { new Vec3(2.5, 3.5, 0), new Vec3(-2.5, 3.5, 0), new Vec3(0, 4.6, 0) };
		for (int i = 0; i < 3; i++) {
			double a = getYRot() * Mth.DEG_TO_RAD + Math.PI / 2 + (i - 1) * 1.3;
			double x = getX() + Math.cos(a) * 10, z = getZ() + Math.sin(a) * 10;
			Vec3 at = new Vec3(x, DoombotEntity.groundAt(level, x, z, getY()), z);
			DoomRiftEntity.open(level, at, 1.8f, null, 0, "").life(80);
			Mob v;
			if (i == 0 && !pool.isEmpty()) {
				v = DoomVariants.spawn(level, pool.get(0), at, true);
				if (v != null) {
					allies.add(v.getUUID());
					if (ev != null) {
						ev.own(v);
						ev.noteVariant(v);
					}
				}
			} else {
				v = spawnCouncil(level, i == 1 ? V_2099 : V_SORCERER, at.add(0, 1.5, 0));
				if (v != null && ev != null) {
					ev.own(v);
				}
			}
			if (v == null) {
				continue;
			}
			DoomCoreEntity tether = DoomCoreEntity.spawn(level, DoomCoreEntity.TETHER, position().add(offs[i]), DoomTuning.TETHER_HEALTH, eventId);
			tether.tether(this, v, offs[i]);
			tethers.add(tether.getUUID());
		}
		setFlag(FLAG_CHANNEL, !tethers.isEmpty());
	}

	/** A Doom variant of the Council: {@link DoomTuning#COUNCIL_SCALE} of Doom's health, its own small kit, no loot, no credit. */
	public DoctorDoomEntity spawnCouncil(ServerLevel level, byte kind, Vec3 at) {
		DoctorDoomEntity c = DoomEntityTypes.DOCTOR_DOOM.create(level);
		if (c == null) {
			return null;
		}
		c.entityData.set(VARIANT, kind);
		c.eventId = eventId;
		c.parent = getUUID();
		double hp = Math.max(200.0, getMaxHealth() * DoomTuning.COUNCIL_SCALE);
		c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		c.setHealth((float) hp);
		c.getAttribute(Attributes.SCALE).setBaseValue(1.05);
		c.moveTo(at.x, at.y, at.z, getYRot(), 0f);
		c.addTag(DoomCombat.DOOM_SIDE);
		c.addTag(com.projecthero.mod.event.boss.BigBossKills.NO_CREDIT_TAG);
		c.setCustomName(Component.translatable(kind == V_2099 ? "entity.projecthero.doom_2099" : "entity.projecthero.doom_sorcerer"));
		c.xpReward = 40;
		level.addFreshEntity(c);
		council.add(c.getUUID());
		DoomFx.poof(level, at);
		return c;
	}

	/** A Council variant's tick: hover, the shared threat table, its own two moves (2099: beam and missiles; Sorcerer: bolts and binding). */
	private void variantTick(ServerLevel level) {
		Entity p = parent == null ? null : level.getEntity(parent);
		if (parent != null && (p == null || !p.isAlive()) && tickCount > 40) {
			DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.05);
			discard(); // Doom gone: his Council goes home
			return;
		}
		threat.tick();
		LivingEntity t = target(level);
		tickBar(level);
		tickBound(level);
		byte a = action();
		hover(level, t, a == STAGGER || a == GRAB_HOLD);
		if (tickCount % 6 == 0) {
			DoomFx.forced(level, variant() == V_2099 ? DoomFx.RED : DoomFx.RIFT, getX(), getY() + 1.2, getZ(), 2, 0.3, 0.6, 0.3, 0.02);
		}
		if (a != IDLE) {
			tickAction(level, t);
			return;
		}
		if (t != null && tickCount >= nextMoveAt) {
			byte m = variant() == V_2099 ? (random.nextBoolean() ? BEAM : MISSILES) : (random.nextInt(3) == 0 ? BIND : BOLTS);
			begin(level, m, t);
		}
	}

	private List<DoomCoreEntity> liveTethers() {
		List<DoomCoreEntity> out = new ArrayList<>();
		if (level() instanceof ServerLevel level) {
			for (UUID u : tethers) {
				if (level.getEntity(u) instanceof DoomCoreEntity c && c.isAlive()) {
					out.add(c);
				}
			}
		}
		return out;
	}

	private void tickTethers(ServerLevel level) {
		if (tethers.isEmpty() || tickCount % 20 != 0) {
			return;
		}
		List<DoomCoreEntity> live = liveTethers();
		for (DoomCoreEntity c : live) {
			if (level.getEntity(c.linkId()) instanceof LivingEntity v && v.isAlive()) {
				v.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 1, false, true));
				v.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, false, true));
				v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, false, true));
			}
		}
		tethers.removeIf(u -> !(level.getEntity(u) instanceof DoomCoreEntity c && c.isAlive()));
		setFlag(FLAG_CHANNEL, !live.isEmpty());
	}

	/** A tether broke: its variant loses the buffs and a quarter of its health, and Doom reels. */
	public void onTetherBroken(ServerLevel level, DoomCoreEntity c) {
		tethers.remove(c.getUUID());
		if (c.linkId() != null && level.getEntity(c.linkId()) instanceof LivingEntity v && v.isAlive()) {
			v.removeEffect(MobEffects.DAMAGE_RESISTANCE);
			v.removeEffect(MobEffects.DAMAGE_BOOST);
			v.removeEffect(MobEffects.REGENERATION);
			v.hurt(level.damageSources().magic(), v.getMaxHealth() * 0.25f);
		}
		setFlag(FLAG_CHANNEL, !liveTethers().isEmpty());
		say(level, "tether_broken");
		if (!transitioning() && !beaten) {
			stagger(level, 30);
		}
	}

	/** Phase 5: God Emperor Doom. The event takes everyone into the rewritten Throne World; alone, he just shines. */
	private void ascend(ServerLevel level) {
		setFlag(FLAG_GOD, true);
		DoomClockEvent e = event(level);
		if (e != null) {
			e.onGodPhase(level, this);
		}
	}

	/** Set on the Doom the event spawns in the Throne World for phase 5. */
	public void becomeGod(float healthFraction) {
		entityData.set(PHASE, (byte) 5);
		setFlag(FLAG_GOD, true);
		setFlag(FLAG_CRACKED, true);
		super.setHealth(getMaxHealth() * healthFraction);
		startAction(ARRIVE);
	}

	/** Phase 5's zones in the Throne World: flipped gravity columns and null zones (no powers). */
	private void tickGodZones(ServerLevel level) {
		if (level.dimension() != ThroneWorld.DIMENSION) {
			return;
		}
		List<Vec3> grav = ThroneArena.gravityZones(ThroneWorld.ORIGIN, ThroneArena.RADIUS);
		List<Vec3> nulls = ThroneArena.nullZones(ThroneWorld.ORIGIN, ThroneArena.RADIUS);
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) {
				continue;
			}
			for (Vec3 g : grav) {
				double dx = p.getX() - g.x, dz = p.getZ() - g.z;
				if (dx * dx + dz * dz <= 9.0 && p.getY() < g.y + 24) {
					p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 10, 2, false, false));
					p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
				}
			}
			for (Vec3 n : nulls) {
				double dx = p.getX() - n.x, dz = p.getZ() - n.z;
				if (dx * dx + dz * dz <= 16.0 && Math.abs(p.getY() - n.y) < 6) {
					PowerSuppression.suppress(p, 10);
				}
			}
		}
		if (tickCount % 4 == 0) {
			for (Vec3 g : grav) {
				for (int i = 0; i < 3; i++) {
					double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 3;
					DoomFx.forced(level, ParticleTypes.REVERSE_PORTAL, g.x + Math.cos(a) * r, g.y + random.nextDouble() * 10, g.z + Math.sin(a) * r, 1, 0, 0, 0, 0.05);
				}
				DoomFx.ring(level, DoomFx.RIFT, g.add(0, 0.2, 0), 3.0, 18);
			}
			for (Vec3 n : nulls) {
				DoomFx.ring(level, DoomFx.RIFT_BIG, n.add(0, 0.2, 0), 4.0, 24);
			}
		}
	}

	/** In the Throne World nobody falls to their death: 30 below the arena they are put back on an island (6 damage). */
	private void catchFromVoid(ServerLevel level) {
		if (level.dimension() != ThroneWorld.DIMENSION || tickCount % 5 != 0) {
			return;
		}
		double floor = ThroneWorld.ORIGIN.getY() - 30;
		List<Vec3> isl = ThroneArena.islands(ThroneWorld.ORIGIN, ThroneArena.RADIUS);
		for (ServerPlayer p : level.players()) {
			if (p.getY() < floor && !p.isSpectator()) {
				Vec3 to = isl.get(random.nextInt(isl.size())).add(0, 1, 0);
				p.teleportTo(to.x, to.y, to.z);
				p.fallDistance = 0;
				p.setDeltaMovement(Vec3.ZERO);
				p.hurt(level.damageSources().fellOutOfWorld(), DoomTuning.FALL_PENALTY);
				p.displayClientMessage(Component.translatable("message.projecthero.doom.caught").withStyle(ChatFormatting.GREEN), true);
			}
		}
		if (getY() < floor) {
			teleportTo(ThroneWorld.ORIGIN.getX() + 0.5, ThroneWorld.ORIGIN.getY() + 3, ThroneWorld.ORIGIN.getZ() + 0.5);
		}
	}

	// ---------------------------------------------------------------- the end

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level && isVariant()) {
			DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 1, getZ(), 40, 0.4, 0.8, 0.4, 0.1);
			DoomFx.sound(level, position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.5f, 0.6f);
			for (ServerPlayer p : near(level, 64)) {
				p.displayClientMessage(Component.translatable("message.projecthero.doom.council_down", getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE),
						true);
			}
		}
		if (level() instanceof ServerLevel level && isMain()) {
			restoreStolen(level);
			say(level, "slain");
			cleanupSummons(level);
			DoomClockEvent e = event(level);
			if (e != null) {
				e.onDoomSlain(level, this);
			}
		}
		super.die(source);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (bar != null) {
			bar.removeAllPlayers();
			bar = null;
		}
		if (level() instanceof ServerLevel level && isMain() && reason.shouldDestroy()) {
			restoreStolen(level);
			clearAegis(level);
		}
		super.remove(reason);
	}

	/** His clones, tethers and summoned imps go with him; his variants collapse home. */
	public void cleanupSummons(ServerLevel level) {
		for (UUID u : clones) {
			Entity c = level.getEntity(u);
			if (c != null) {
				c.discard();
			}
		}
		clones.clear();
		for (UUID u : tethers) {
			Entity c = level.getEntity(u);
			if (c != null) {
				c.discard();
			}
		}
		tethers.clear();
		for (UUID u : council) {
			Entity c = level.getEntity(u);
			if (c != null) {
				DoomFx.forced(level, DoomFx.RIFT_BIG, c.getX(), c.getY() + 1, c.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
				c.discard();
			}
		}
		council.clear();
		clearAegis(level);
		for (UUID u : allies) {
			if (level.getEntity(u) instanceof Mob m) {
				DoomVariants.collapse(level, m);
			}
		}
		allies.clear();
		bound.clear();
		boundAt.clear();
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	// ---------------------------------------------------------------- the bar, lines, titles

	private void tickBar(ServerLevel level) {
		if (bar == null) {
			bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
			bar.setDarkenScreen(true);
		}
		if (tickCount % 10 != 0) {
			return;
		}
		int p = phase();
		if (isVariant()) {
			bar.setName(getDisplayName().copy().withStyle(variant() == V_2099 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
			bar.setColor(variant() == V_2099 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
			bar.setOverlay(BossEvent.BossBarOverlay.PROGRESS);
			bar.setDarkenScreen(false);
		} else {
			Component name = Component.translatable("entity.projecthero.doctor_doom.bar", Component.translatable("entity.projecthero.doctor_doom.phase" + p), p)
					.withStyle(p == 5 ? ChatFormatting.GOLD : ChatFormatting.GREEN, ChatFormatting.BOLD);
			if (shieldUp()) {
				name = name.copy().append(Component.translatable("entity.projecthero.doctor_doom.shielded").withStyle(ChatFormatting.AQUA));
			}
			if (exposed()) {
				name = name.copy().append(Component.translatable("entity.projecthero.doctor_doom.exposed").withStyle(ChatFormatting.GOLD));
			}
			if (flag(FLAG_CHANNEL)) {
				name = name.copy().append(Component.translatable("entity.projecthero.doctor_doom.tethered").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			bar.setName(name);
			bar.setColor(p == 5 ? BossEvent.BossBarColor.YELLOW : p == 3 ? BossEvent.BossBarColor.PURPLE : p == 4 ? BossEvent.BossBarColor.RED
					: BossEvent.BossBarColor.GREEN);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		for (ServerPlayer pl : level.players()) {
			if (pl.distanceToSqr(this) < (isVariant() ? 48 * 48 : 96 * 96)) {
				bar.addPlayer(pl);
			} else {
				bar.removePlayer(pl);
			}
		}
		for (ServerPlayer pl : List.copyOf(bar.getPlayers())) {
			if (pl.level() != level) {
				bar.removePlayer(pl);
			}
		}
	}

	public List<ServerPlayer> near(ServerLevel level, double r) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < r * r) {
				out.add(p);
			}
		}
		return out;
	}

	/** One of Doom's lines, to everyone near: chat plus the subtitle line. */
	public void say(ServerLevel level, String key) {
		Component line = Component.translatable("message.projecthero.doom.say", Component.translatable("dialogue.projecthero.doom." + key))
				.withStyle(ChatFormatting.DARK_GREEN);
		for (ServerPlayer p : near(level, 96)) {
			p.sendSystemMessage(line);
		}
	}

	public static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
		if (sub != null) {
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		}
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (eventId != null) {
			tag.putUUID("Event", eventId);
		}
		tag.putBoolean("AllowGod", allowGod);
		tag.putBoolean("Early", early);
		tag.putInt("Fighters", fighters);
		tag.putByte("Phase", (byte) phase());
		tag.putInt("Flags", entityData.get(FLAGS) & (FLAG_CRACKED | FLAG_GOD | FLAG_CLONE));
		tag.putByte("Variant", variant());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
		allowGod = tag.getBoolean("AllowGod");
		early = tag.getBoolean("Early");
		fighters = Math.max(1, tag.getInt("Fighters"));
		entityData.set(PHASE, (byte) Math.max(1, tag.getByte("Phase")));
		entityData.set(FLAGS, tag.getInt("Flags"));
		entityData.set(VARIANT, tag.getByte("Variant"));
		if (isClone() || isVariant()) {
			discard(); // clones and the Council belong to a live fight
		}
	}

	/** For the client: is this the God Emperor (gold glow)? */
	public boolean god() {
		return flag(FLAG_GOD);
	}

	/** Test hook: the stolen power is due back now (the next tick hands it back). */
	public void debugExpireSteal() {
		stealUntil = tickCount;
	}

	/** Test hook: is this Doom's power-steal still running? */
	public boolean stealing() {
		return stolenFrom != null;
	}

	/** Test hook: the beam's sweep point. */
	public Vec3 beamAim() {
		return beamAim;
	}

	/** Used by the cutscene director: the player-facing yaw toward Doom from {@code from}. */
	public float yawFrom(Vec3 from) {
		Vec3 d = position().subtract(from);
		return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
	}

	/** Spawn-egg / command Doom: no event, no God Emperor; beaten at 15%. */
	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
			net.minecraft.world.entity.SpawnGroupData data) {
		if (getMaxHealth() <= 1024f && isMain()) {
			configure(null, 1, false, false);
		}
		return super.finalizeSpawn(level, difficulty, reason, data);
	}
}
