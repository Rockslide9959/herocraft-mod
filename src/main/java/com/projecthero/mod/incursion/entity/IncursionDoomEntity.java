package com.projecthero.mod.incursion.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>Doctor Doom</b> as he fights in the Incursion: on his own two feet, up close. Every move has a clear sign and leaves an opening.
 * Stage 1, Iron: three {@link #FISTS}, a raised hand that {@link #CATCH catches} what you strike or throw, a {@link #GRAB} by the throat, and a
 * {@link #PULSE} of green cracks. Stage 2, Sorcery, adds his {@link #CLOUD}, {@link #ROT}, {@link #AWAY a portal under your feet} and
 * {@link #SOULS the dead}. Whoever stays out of reach is {@link #PULL pulled in}. He is never killed: {@link Ending} says what happens instead.
 */
public class IncursionDoomEntity extends Monster {
	public static final int IDLE = 0, FISTS = 1, CATCH = 2, GRAB = 3, HOLD = 4, PULSE = 5, CLOUD = 6, ROT = 7, AWAY = 8, SOULS = 9, PULL = 10, OPEN = 11, STAGE = 12, THROW = 13;
	/** When each thing in a move happens, in ticks. */
	public static final int BLOW_1 = 16, BLOW_2 = 30, BLOW_3 = 48, FISTS_END = 52, CATCH_FROM = 9, CATCH_TO = 52, CATCH_END = 56, GRAB_AT = 17, HOLD_TIME = 64, PULSE_AT = 20, PULSE_END = 26,
			CAST_AT = 14, CAST_END = 30, PULL_AT = 24, PULL_END = 44, STAGE_TIME = 56, THROW_TIME = 14;
	public static final int CRACKS = 8;
	public static final double CRACK_REACH = 16, CRACK_SPEED = 0.8;
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(IncursionDoomEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(IncursionDoomEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(IncursionDoomEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> STAGE_NOW = SynchedEntityData.defineId(IncursionDoomEntity.class, EntityDataSerializers.INT);

	/** What becomes of him when he is beaten, and what he does when nobody is left. */
	public interface Ending {
		void beaten(ServerLevel level, IncursionDoomEntity doom);
	}

	private final BossThreat threat = new BossThreat(this).range(56).holdWhile(() -> action() != IDLE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.incursion_doom"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_6);
	private int age, rest = 30, openFor, fighters = 1, struggles, far, last = -1, before = -1, sorcery;
	private boolean over, stages;
	private UUID held;
	private Vec3 mark = Vec3.ZERO;
	private final java.util.Set<UUID> struck = new java.util.HashSet<>();
	public Ending ending;
	/** Where {@link #AWAY} drops people; null = a little behind him. */
	public Vec3 court;

	/** Client: when the present action began. */
	public float actionSeen = -1000;
	public int actionKeySeen;
	public int actionNow, actionBefore, pulseSeen = -1000;
	public boolean leftNow, leftBefore;

	public IncursionDoomEntity(EntityType<? extends IncursionDoomEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1200).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.FOLLOW_RANGE, 56)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 10).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_DAMAGE, 10);
	}

	public static IncursionDoomEntity spawn(ServerLevel level, Vec3 at, float yaw, int fighters, Ending ending) {
		IncursionDoomEntity d = IncursionItems.DOOM.create(level);
		if (d == null) {
			return null;
		}
		d.moveTo(at.x, at.y, at.z, yaw, 0);
		d.yBodyRot = d.yHeadRot = yaw;
		d.ending = ending;
		d.addTag(DoomCombat.DOOM_SIDE);
		d.health(Math.max(1, fighters));
		d.setHealth(d.getMaxHealth());
		level.addFreshEntity(d);
		return d;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ACTION, IDLE).define(VICTIM, -1).define(ANGLE, 0f).define(STAGE_NOW, 1);
	}

	// ================================================================ what the client reads

	public int actionKey() {
		return entityData.get(ACTION);
	}

	public int action() {
		return actionKey() & 31;
	}

	/** {@link #FISTS}: the left one comes first. {@link #CATCH}: he has caught something. */
	public boolean variant() {
		return (actionKey() & 32) != 0;
	}

	/** The entity id of whoever his magic or his hand is on, or -1. */
	public int victim() {
		return entityData.get(VICTIM);
	}

	/** Which way the first of the {@link #CRACKS} runs, in radians. */
	public float angle() {
		return entityData.get(ANGLE);
	}

	/** 1 Iron, 2 Sorcery. */
	public int stage() {
		return entityData.get(STAGE_NOW);
	}

	public int actionAge() {
		return age;
	}

	private long stopFrom, stopSeen;

	/** Stopped time holds him for one second. */
	public boolean breaksFree() {
		long now = level().getGameTime();
		if (now - stopSeen > 5) {
			stopFrom = now;
		}
		stopSeen = now;
		return now - stopFrom > 20;
	}

	/** How far the cracks have run, {@code t} ticks into {@link #PULSE} or the opening after it. */
	public static double cracks(double t) {
		return Math.min(CRACK_REACH, Math.max(0, (t - PULSE_AT) * CRACK_SPEED));
	}

	// ================================================================ his tick

	private void act(int id, boolean variant) {
		entityData.set(ACTION, ((actionKey() >> 6) + 1 & 0xFFFFF) << 6 | (variant ? 32 : 0) | id);
		age = 0;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level) || over) {
			return;
		}
		age++;
		resetFallDistance();
		threat.tick();
		LivingEntity t = getTarget();
		if (t == null || !BossTargets.isVictim(this, t) && !t.getUUID().equals(held) || t.level() != level() || t.distanceToSqr(this) > 56 * 56) {
			t = threat.strongest();
			if (t == null) {
				t = victims(56).stream().filter(e -> e instanceof Player).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			}
			setTarget(t);
		}
		if (tickCount % 20 == 1) {
			crowd(level);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (t == null && action() != HOLD) {
			getNavigation().stop();
			if (action() != IDLE) {
				free(level);
				act(IDLE, false);
			}
			return;
		}
		fight(level, t);
	}

	private void fight(ServerLevel level, LivingEntity t) {
		switch (action()) {
			case FISTS -> fists(level, t);
			case CATCH -> {
				getNavigation().stop();
				turn(t.position(), 14);
				if (age >= CATCH_END) {
					open(24);
				}
			}
			case THROW -> {
				getNavigation().stop();
				if (age >= THROW_TIME) {
					done(16);
				}
			}
			case GRAB -> grab(level, t);
			case HOLD -> hold(level);
			case PULSE -> {
				getNavigation().stop();
				if (age == PULSE_AT) {
					sound(SoundEvents.GENERIC_EXPLODE.value(), 1.1f, 0.7f);
					sound(SoundEvents.SCULK_CATALYST_BLOOM, 2, 0.6f);
					DoomFx.shake(level, position(), 0.6f, 12, 26);
					for (LivingEntity e : victims(2.4)) {
						blow(e, 10);
						push(e, 0.9, 0.35);
					}
				}
				crackHits(level, age);
				if (age >= PULSE_END) {
					open(44);
				}
			}
			case CLOUD, ROT, AWAY, SOULS -> cast(level, t);
			case PULL -> pull(level, t);
			case OPEN -> {
				getNavigation().stop();
				crackHits(level, last == PULSE ? PULSE_END + age : 0);
				if (age % 8 == 0) {
					DoomFx.forced(level, ParticleTypes.CRIT, position().add(0, getBbHeight() + 0.25, 0), 4, 0.3, 0.05);
				}
				if (age >= openFor) {
					done(8);
				}
			}
			case STAGE -> {
				getNavigation().stop();
				turn(t.position(), 10);
				if (age == 22) {
					sound(SoundEvents.WITHER_SPAWN, 0.7f, 1.3f);
					DoomFx.shake(level, position(), 0.8f, 16, 30);
					for (LivingEntity e : victims(6)) {
						push(e, 1.3, 0.45);
					}
				}
				if (age >= STAGE_TIME) {
					done(6);
				}
			}
			default -> choose(level, t);
		}
	}

	/** Nothing going on: walk up to them and pick what comes next, never the same three times. */
	private void choose(ServerLevel level, LivingEntity t) {
		if (!stages && getHealth() <= getMaxHealth() * 0.5f) {
			stages = true;
			entityData.set(STAGE_NOW, 2);
			say("stage2");
			begin(level, STAGE, t);
			return;
		}
		turn(t.position(), 14);
		double d = distanceTo(t), up = t.getY() - getY();
		if (tickCount % 4 == 0) {
			if (d > 2.2) {
				getNavigation().moveTo(t, d > 10 ? 1.5 : 1.2);
			} else {
				getNavigation().stop();
			}
		}
		far = d > 9 || up > 3.2 ? far + 1 : Math.max(0, far - 2);
		if (rest-- > 0) {
			return;
		}
		boolean sees = hasLineOfSight(t);
		if (far > 70 && sees) {
			begin(level, PULL, t);
			return;
		}
		if (stage() == 2 && ++sorcery >= 2 && d < 26) {
			sorcery = 0;
			int[] magic = { CLOUD, SOULS, ROT, AWAY };
			begin(level, pick(magic), t);
			return;
		}
		if (d < 3.4 && Math.abs(up) < 2.4) {
			begin(level, pick(new int[] { FISTS, FISTS, GRAB, CATCH, PULSE }), t);
		} else if (d < 13 && sees && up < 3 && random.nextInt(stage() == 2 ? 26 : 34) == 0) {
			begin(level, pick(new int[] { PULSE, CATCH }), t);
		} else if (stage() == 2) {
			sorcery--; // not chosen yet: don't count this tick
		}
	}

	private int pick(int[] of) {
		int m = of[random.nextInt(of.length)];
		for (int i = 0; i < 8 && (m == last || m == before && of.length > 3 && m != FISTS); i++) {
			m = of[random.nextInt(of.length)];
		}
		return m;
	}

	private void done(int pause) {
		entityData.set(VICTIM, -1);
		act(IDLE, false);
		rest = pause;
	}

	/** His guard is down for {@code ticks}: now is the time to hit him. */
	private void open(int ticks) {
		entityData.set(VICTIM, -1);
		openFor = ticks;
		act(OPEN, false);
	}

	/** Starts a move at once (also the tests). */
	public void begin(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		struck.clear();
		if (move != last) {
			before = last;
		}
		last = move;
		boolean left = move == FISTS && random.nextBoolean();
		act(move, left);
		entityData.set(VICTIM, t == null ? -1 : t.getId());
		switch (move) {
			case FISTS -> sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9f, 0.7f);
			case CATCH -> {
				sound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1, 1.3f);
				hint("catch");
			}
			case GRAB -> sound(SoundEvents.IRON_GOLEM_REPAIR, 1.1f, 0.6f);
			case PULSE -> {
				entityData.set(ANGLE, t == null ? 0 : (float) Mth.atan2(t.getZ() - getZ(), t.getX() - getX()));
				sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, 1.5f);
				hint("pulse");
			}
			case CLOUD, ROT, AWAY, SOULS -> sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.2f, 0.8f);
			case PULL -> {
				far = 0;
				sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.4f, 0.6f);
			}
			default -> {
			}
		}
	}

	// ---------------------------------------------------------------- Iron

	private void fists(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		int[] when = { BLOW_1, BLOW_2, BLOW_3 };
		for (int i = 0; i < 3; i++) {
			int w = when[i];
			if (age < w - 4 && (i == 0 || age > when[i - 1] + 2)) {
				turn(t.position(), i == 2 ? 6 : 9);
			}
			if (age == w - 3) { // a step into the blow
				Vec3 f = facing();
				double go = Mth.clamp(distanceTo(t) - 1.6, 0, 2.2) * 0.28;
				setDeltaMovement(f.x * go, getDeltaMovement().y, f.z * go);
			}
			if (age == w) {
				boolean last = i == 2;
				sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.3f, last ? 0.5f : 0.7f);
				boolean hit = false;
				for (LivingEntity e : victims(last ? 3.8 : 3.3)) {
					if (before(e, last ? 0.4 : 0.55)) {
						if (blow(e, last ? 14 : 9)) {
							push(e, last ? 1.1 : 0.35, last ? 0.4 : 0.1);
							hit = true;
						}
					}
				}
				if (last) {
					ground(level, position().add(facing().scale(1.8)), 24);
					DoomFx.shake(level, position(), 0.45f, 8, 14);
					sound(SoundEvents.MACE_SMASH_GROUND, 1, 0.8f);
				} else if (hit) {
					sound(SoundEvents.ANVIL_LAND, 0.35f, 1.5f);
				}
			}
		}
		if (age >= FISTS_END) {
			open(34);
		}
	}

	private void grab(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		if (age < GRAB_AT - 3) {
			turn(t.position(), 10);
		} else if (age == GRAB_AT - 3) {
			Vec3 f = facing();
			setDeltaMovement(f.x * 0.85, 0.05, f.z * 0.85);
		} else if (age >= GRAB_AT && age < GRAB_AT + 4) {
			for (LivingEntity e : victims(2.3)) {
				if (e instanceof ServerPlayer p && before(e, 0.4) && !p.isBlocking()) {
					held = p.getUUID();
					struggles = 5;
					p.stopRiding();
					if (!p.startRiding(this, true)) {
						held = null;
						break;
					}
					act(HOLD, false);
					entityData.set(VICTIM, p.getId());
					sound(SoundEvents.CHAIN_PLACE, 1.5f, 0.5f);
					p.displayClientMessage(Component.translatable("message.projecthero.idoom.hint.grab").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
					for (ServerPlayer o : level.players()) {
						if (o != p && o.distanceToSqr(this) < 40 * 40) {
							o.displayClientMessage(Component.translatable("message.projecthero.idoom.hint.friend", p.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
						}
					}
					return;
				}
			}
		} else if (age >= GRAB_AT + 6) {
			open(26);
		}
	}

	private ServerPlayer held(ServerLevel level) {
		return held == null ? null : level.getServer().getPlayerList().getPlayer(held);
	}

	private void hold(ServerLevel level) {
		getNavigation().stop();
		ServerPlayer p = held(level);
		if (p == null || !p.isAlive() || p.level() != level || p.isSpectator()) {
			free(level);
			done(10);
			return;
		}
		if (p.getVehicle() != this) {
			p.startRiding(this, true);
		}
		if (age % 12 == 0) {
			strike(p, damageSources().mobAttack(this), 3);
			sound(SoundEvents.PLAYER_ATTACK_CRIT, 0.7f, 0.5f);
		}
		if (age >= HOLD_TIME && held != null) {
			free(level);
			strike(p, damageSources().mobAttack(this), 9);
			Vec3 f = facing();
			p.setDeltaMovement(f.x * 1.5, 0.55, f.z * 1.5);
			p.hurtMarked = true;
			sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.6f);
			act(THROW, true);
		}
	}

	/** Lets go of whoever he holds. */
	private void free(ServerLevel level) {
		ServerPlayer p = held(level);
		held = null;
		if (p != null && p.getVehicle() == this) {
			p.stopRiding();
			Vec3 at = position().add(facing().scale(1.3));
			p.teleportTo(at.x, getY() + 0.3, at.z);
			p.resetFallDistance();
		}
	}

	/** Broken free: he staggers. */
	private void escaped(ServerLevel level) {
		free(level);
		sound(SoundEvents.CHAIN_BREAK, 1.5f, 0.8f);
		open(44);
	}

	/** Whoever stands on a crack as its front passes. Jump. */
	private void crackHits(ServerLevel level, int t) {
		if (t < PULSE_AT || cracks(t - 1) >= CRACK_REACH) {
			return;
		}
		double from = cracks(t - 1) - 0.4, to = cracks(t) + 0.4;
		for (LivingEntity e : victims(CRACK_REACH + 1)) {
			Vec3 d = e.position().subtract(position());
			double r = d.horizontalDistance();
			if (r < from || r > to || d.y > 1.6 && !e.onGround() || struck.contains(e.getUUID())) {
				continue;
			}
			if (!e.onGround()) {
				continue;
			}
			double a = Mth.atan2(d.z, d.x) - angle(), step = Math.PI * 2 / CRACKS, off = Math.abs(a / step - Math.round(a / step)) * step * r;
			if (off < 1.0) {
				struck.add(e.getUUID());
				blow(e, 10);
				e.push(0, 0.5, 0);
				e.hurtMarked = true;
			}
		}
		if (t % 2 == 0) {
			for (int i = 0; i < CRACKS; i++) {
				double a = angle() + i * Math.PI * 2 / CRACKS;
				ground(level, position().add(Math.cos(a) * to, 0, Math.sin(a) * to), 5);
			}
		}
	}

	// ---------------------------------------------------------------- Sorcery

	private void cast(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 12);
		if (age == CAST_AT) {
			Vec3 at = floor(level, t.position());
			switch (action()) {
				case CLOUD -> {
					HexEntity.open(level, HexEntity.CLOUD, at, 0, (float) HexEntity.CLOUD_RADIUS, 200, this);
					hint("cloud");
				}
				case ROT -> {
					for (LivingEntity e : several(t, 3)) {
						HexEntity.open(level, HexEntity.ROT, floor(level, e.position()), 0, (float) HexEntity.ROT_RADIUS, 220, this);
					}
					hint("rot");
				}
				case AWAY -> {
					for (LivingEntity e : several(t, 2)) {
						HexEntity h = HexEntity.open(level, HexEntity.HOLE, floor(level, e.position()), 0, 1.7f, 46, this);
						if (h != null) {
							h.into(this::sendAway);
						}
					}
					hint("away");
				}
				default -> {
					int n = Math.min(16, 6 + 2 * fighters), fire = random.nextInt(n);
					double turn = random.nextDouble() * Math.PI * 2;
					for (int i = 0; i < n; i++) {
						double a = turn + i * Math.PI * 2 / n, r = 7 + random.nextDouble() * 3;
						DamnedSoulEntity.rise(level, floor(level, t.position().add(Math.cos(a) * r, 0, Math.sin(a) * r)), this, i == fire);
					}
					hint("souls");
				}
			}
			sound(SoundEvents.EVOKER_CAST_SPELL, 1.4f, 0.7f);
		}
		if (age >= CAST_END) {
			open(20);
		}
	}

	/** {@code t} and up to {@code n - 1} others. */
	private List<LivingEntity> several(LivingEntity t, int n) {
		List<LivingEntity> l = new ArrayList<>(List.of(t));
		for (LivingEntity e : victims(30)) {
			if (e != t && e instanceof Player && l.size() < n) {
				l.add(e);
			}
		}
		return l;
	}

	/** Through the hole in the floor and out of the sky. */
	private void sendAway(Entity e) {
		if (!(level() instanceof ServerLevel level) || !(e instanceof LivingEntity v)) {
			return;
		}
		Vec3 to = court;
		if (to == null) {
			Vec3 f = facing();
			to = floor(level, position().subtract(f.scale(7))).add(0, 11, 0);
		}
		HexEntity.open(level, HexEntity.FLOOR, to.add(0, 2.4, 0), 0, 1.7f, 30, this);
		v.stopRiding();
		if (v instanceof ServerPlayer p) {
			p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
		} else {
			v.teleportTo(to.x, to.y, to.z);
		}
		v.resetFallDistance();
		v.setDeltaMovement(0, -0.3, 0);
		v.hurtMarked = true;
		level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 1, 0.6f);
	}

	private void pull(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 20);
		if (age < PULL_AT) {
			if (!hasLineOfSight(t)) {
				open(14); // they hid in time
			}
			return;
		}
		if (age < PULL_END) {
			Vec3 to = position().add(facing().scale(2)).add(0, 0.3, 0).subtract(t.position());
			double d = to.length();
			if (d < 1.6) {
				blow(t, 5);
				far = 0;
				begin(level, FISTS, t);
				return;
			}
			t.stopRiding();
			t.setDeltaMovement(to.scale(Math.min(1.5, 0.35 + d * 0.09) / d));
			t.hurtMarked = true;
			t.resetFallDistance();
			return;
		}
		far = 0;
		done(6);
	}

	// ================================================================ being hit

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!(level() instanceof ServerLevel level)) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		Entity by = source.getEntity();
		if (over || by == null || by == this || DoomCombat.isDoomSide(by) || action() == STAGE) {
			return false;
		}
		if (action() == HOLD) {
			if (by.getUUID().equals(held)) {
				if (--struggles > 0) {
					sound(SoundEvents.ANVIL_PLACE, 0.5f, 1.4f);
					return false;
				}
				escaped(level);
			} else if (by instanceof LivingEntity) {
				escaped(level);
			}
		}
		if (action() == CATCH && age >= CATCH_FROM && age <= CATCH_TO && by instanceof LivingEntity who) {
			caught(level, who, source);
			return false;
		}
		boolean open = action() == OPEN;
		amount = Math.min(open ? amount * 1.5f : amount, most() * (open ? 2 : 1));
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, amount);
		}
		return hit;
	}

	/** Two fingers were enough: a blow throws its owner back, a shot goes back the way it came. */
	private void caught(ServerLevel level, LivingEntity who, DamageSource source) {
		sound(SoundEvents.SHIELD_BLOCK, 1.4f, 0.6f);
		sound(SoundEvents.TRIDENT_RETURN, 1.2f, 0.7f);
		turn(who.position(), 360);
		if (source.getDirectEntity() instanceof Projectile q) {
			q.discard();
		}
		entityData.set(VICTIM, who.getId());
		act(THROW, false);
		if (BossTargets.isVictim(this, who)) {
			if (who.distanceToSqr(this) < 36) {
				blow(who, 7);
				push(who, 1.7, 0.45);
			} else {
				DoomFx.line(level, DoomFx.GREEN_BIG, position().add(0, 1.6, 0), who.position().add(0, 1, 0), 0.8);
				strike(who, damageSources().indirectMagic(this, this), 7);
			}
		}
		say("catch");
	}

	/** One blow takes at most this much off him (twice that while his guard is down). */
	public float most() {
		return 30;
	}

	/** Nobody kills Doom. */
	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		setHealth(1);
		if (over) {
			return;
		}
		over = true;
		free(level);
		getNavigation().stop();
		setTarget(null);
		clear(level);
		if (ending != null) {
			ending.beaten(level, this);
		} else {
			vanish();
		}
	}

	/** His magic goes with him. */
	private void clear(ServerLevel level) {
		AABB box = getBoundingBox().inflate(72);
		level.getEntitiesOfClass(HexEntity.class, box, h -> h.kind() == HexEntity.CLOUD || h.kind() == HexEntity.ROT || h.kind() == HexEntity.HOLE).forEach(Entity::discard);
		level.getEntitiesOfClass(DamnedSoulEntity.class, box).forEach(DamnedSoulEntity::fall);
	}

	/** Gone, without a fight won or lost. */
	public void vanish() {
		if (level() instanceof ServerLevel level) {
			free(level);
			clear(level);
			DoomFx.forced(level, DoomFx.GREEN_BIG, position().add(0, 1, 0), 30, 0.6, 0.05);
			DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 20, 0.5, 0.05);
		}
		discard();
	}

	// ================================================================ holding somebody

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions d, float scale) {
		return new Vec3(0, 0.95, 1.05).yRot(-yBodyRot * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return position().add(facing().scale(1.3)).add(0, 0.2, 0);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	// ================================================================ helpers

	private void crowd(ServerLevel level) {
		int n = 0;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < 64 * 64 && !p.isSpectator()) {
				bar.addPlayer(p);
				n++;
			} else {
				bar.removePlayer(p);
			}
		}
		if (n > fighters) {
			health(n);
		}
	}

	private void health(int n) {
		fighters = n;
		AttributeInstance a = getAttribute(Attributes.MAX_HEALTH);
		double want = IncursionConfig.get().doomHealth + (n - 1) * IncursionConfig.get().doomHealthPerExtraFighter;
		if (a != null && a.getBaseValue() != want) {
			float share = getHealth() / getMaxHealth();
			a.setBaseValue(Math.max(20, want));
			setHealth(getMaxHealth() * share);
		}
	}

	private Vec3 facing() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	/** In front of him, within an angle. */
	private boolean before(LivingEntity e, double least) {
		Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
		return Math.abs(e.getY() - getY()) < 2.6 && (to.lengthSqr() < 0.7 || to.normalize().dot(facing()) > least);
	}

	private List<LivingEntity> victims(double range) {
		List<LivingEntity> l = BossTargets.victims(level(), this, getBoundingBox().inflate(range));
		l.removeIf(e -> e.distanceToSqr(this) > range * range + 4);
		return l;
	}

	private boolean blow(LivingEntity e, float damage) {
		return strike(e, damageSources().mobAttack(this), damage);
	}

	private static boolean strike(LivingEntity e, DamageSource source, float damage) {
		return HeliodorEntity.strike(e, source, damage);
	}

	private void push(LivingEntity e, double by, double up) {
		Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
		d = d.lengthSqr() > 1e-4 ? d.normalize() : facing();
		e.push(d.x * by, up, d.z * by);
		e.hurtMarked = true;
	}

	/** Solid ground under {@code at}. */
	static Vec3 floor(ServerLevel level, Vec3 at) {
		net.minecraft.core.BlockPos.MutableBlockPos p = net.minecraft.core.BlockPos.containing(at.x, at.y + 0.5, at.z).mutable();
		for (int i = 0; i < 14; i++) {
			if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
				return new Vec3(at.x, p.getY(), at.z);
			}
			p.move(0, -1, 0);
		}
		return at;
	}

	private static void ground(ServerLevel level, Vec3 at, int n) {
		BlockState s = level.getBlockState(net.minecraft.core.BlockPos.containing(at).below());
		if (!s.isAir()) {
			DoomFx.forced(level, new BlockParticleOption(ParticleTypes.BLOCK, s), at.add(0, 0.2, 0), n, 0.4, 0.1);
		}
	}

	private void turn(Vec3 to, float most) {
		Vec3 d = to.subtract(position());
		if (d.x * d.x + d.z * d.z > 1e-4) {
			setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), most));
		}
		yBodyRot = getYRot();
		setYHeadRot(getYRot());
		setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))), -40, 40));
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, getSoundSource(), volume, pitch);
	}

	/** What to do about it, for whoever is near. */
	private void hint(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 48 * 48) {
				p.displayClientMessage(Component.translatable("message.projecthero.idoom.hint." + key).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
			}
		}
	}

	public void say(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 64 * 64) {
				p.sendSystemMessage(Component.translatable("message.projecthero.idoom.name").withStyle(ChatFormatting.GREEN)
						.append(Component.translatable("message.projecthero.idoom." + key).withStyle(ChatFormatting.WHITE)));
			}
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) {
		return e.getEffect().value().isBeneficial();
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canRide(Entity e) {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6f;
	}
}
