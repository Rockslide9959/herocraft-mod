package com.projecthero.mod.incursion.other;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Superior Spider-Man, Doctor Octopus' mind in Spider-Man's body ({@code docs/INCURSION_REFERENCE.md}, part 5).
 *
 * <p>His spider-sense: he steps out of the way of every ordinary attack, but only of {@link #DODGES} in a row, then he is open. Blows from two
 * sides, wide blasts and whatever comes while he attacks himself get through. Stage 1 he fights as Spider-Man does; in stage 2 the four arms
 * unfold, with the Spider-Bots, the scanner (what you use most he learns) and the jammer; in stage 3 everything at once, and every quarter of what
 * is left of him breaks one arm off. He is never killed: he goes down on one knee ({@link #BEATEN}). On our side ({@link #ALLY}) he fights
 * monsters and Doom's men, and gets up again after a minute. Never saved; {@code OtherEarth} brings him back. Drawn by {@code SuperiorRenderer}.
 */
public class SuperiorEntity extends Monster {
	public static final int IDLE = 0, STRIKE = 1, KICK = 2, UPPER = 3, WHIP = 4, COUNTER = 5, SHOTS = 6, BOMB = 7, YANK = 8, HURL = 9, MINES = 10, NET = 11, BLOSSOM = 12, HIDE = 13, SWING = 14, DODGE = 15, OPEN = 16,
			STAGE = 17, SLASH = 18, SKEWER = 19, GRAB = 20, HOLD = 21, GUARD = 22, BOTS = 23, JAM = 24, KNEEL = 25, RISE = 26;
	/** {@link #mood()}. */
	public static final int FOE = 0, ALLY = 1, BEATEN = 2, DOWNED = 3;
	public static final int DODGES = 4, SCANNED = 3, DOWN_TIME = 1200;
	/** When things happen in a move, in ticks. */
	public static final int[] STRIKES = { 8, 15, 24 }, SLASHES = { 10, 17, 24 }, SKEWERS = { 18, 27, 36, 45 }, SHOT_AT = { 10, 16, 22 };
	public static final int KICK_GO = 12, KICK_END = 24, UPPER_AT = 10, UPPER_DOWN = 24, WHIP_AT = 15, COUNTER_FROM = 6, COUNTER_TO = 40, THROW_AT = 14, YANK_AT = 13, HURL_AT = 12, HURL_GO = 32, BLOSSOM_AT = 26, STAGE_TIME = 46, GRAB_AT = 16, HOLD_TIME = 60, GUARD_TIME = 54,
			JAM_AT = 34, HIDES = 56;
	public static final double WHIP_REACH = 5.5, SLASH_REACH = 4.6, SKEWER_RADIUS = 1.5, GRAB_REACH = 5.4, JAM_RADIUS = 10;
	private static final int RED = 0xFF3A2A;
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STAGE_NOW = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LOST = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.INT);
	/** He has one of the machines on his back. */
	private static final EntityDataAccessor<Boolean> LOADED = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Vector3f> ANCHOR = SynchedEntityData.defineId(SuperiorEntity.class, EntityDataSerializers.VECTOR3);

	private final BossThreat threat = new BossThreat(this).range(72).holdWhile(() -> action() != IDLE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.superior_spider_man"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
	private int age, rest = 20, openFor, fighters = 1, last = -1, dodged, sinceHit, down, struggles, chat, moves;
	private Vec3 from = Vec3.ZERO, mark = Vec3.ZERO;
	private int swing = 14, then = IDLE;
	private UUID held;
	private final Set<UUID> struck = new HashSet<>(), fought = new HashSet<>();
	/** The last blow: who, from where, when. */
	private UUID lastBy;
	private Vec3 lastFrom = Vec3.ZERO;
	private int lastAt = -100;
	/** What he has learned: the attack he has seen most of late, and how often. */
	private String learns = "";
	private int seen;
	/** Whom the arms' tracer sits in, until when. */
	private UUID traced;
	private int tracedTill;
	private final Vec3[] spots = new Vec3[4];

	/** Client: when the present action began, and the one before. */
	public float actionSeen = -1000;
	public int actionKeySeen, actionNow, actionBefore;
	/** Client: how far the arms are out, 0..1, and how much of him is to be seen. */
	public float out, outO, seenNow = 1, seenO = 1;

	public SuperiorEntity(EntityType<? extends SuperiorEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 900).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 6)
				.add(Attributes.STEP_HEIGHT, 1.2).add(Attributes.ATTACK_DAMAGE, 8);
	}

	/** Facing {@code yaw}, with {@code fighters} against him. */
	public static SuperiorEntity spawn(ServerLevel level, Vec3 at, float yaw, int fighters, int mood) {
		SuperiorEntity s = OtherItems.SUPERIOR.create(level);
		if (s == null) {
			return null;
		}
		s.moveTo(at.x, at.y, at.z, yaw, 0);
		s.yBodyRot = s.yHeadRot = yaw;
		s.entityData.set(MOOD, mood);
		s.health(Math.max(1, fighters));
		s.setHealth(s.getMaxHealth());
		if (mood == BEATEN) {
			s.act(KNEEL, false);
		}
		level.addFreshEntity(s);
		return s;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ACTION, IDLE).define(VICTIM, -1).define(STAGE_NOW, 1).define(MOOD, FOE).define(LOST, 0).define(ANCHOR, new Vector3f()).define(LOADED, false);
	}

	// ================================================================ what the client reads

	public int actionKey() {
		return entityData.get(ACTION);
	}

	public int action() {
		return actionKey() & 31;
	}

	public boolean variant() {
		return (actionKey() & 32) != 0;
	}

	public int victim() {
		return entityData.get(VICTIM);
	}

	public int stage() {
		return entityData.get(STAGE_NOW);
	}

	public int mood() {
		return entityData.get(MOOD);
	}

	public boolean hostile() {
		return mood() == FOE;
	}

	/** One bit for each arm that is broken off: 1 right top, 2 left top, 4 right low, 8 left low. */
	public int lost() {
		return entityData.get(LOST);
	}

	/** Where his web is fixed ({@link #SWING}), or the place a move is aimed at. */
	public Vec3 anchor() {
		return new Vec3(entityData.get(ANCHOR));
	}

	public int actionAge() {
		return age;
	}

	/** The arms are out in a fight, never otherwise. */
	public boolean armsOut() {
		return stage() >= 2 && mood() == FOE || mood() == ALLY && getTarget() != null || action() >= SLASH && action() <= HOLD || mood() == ALLY && isAggressive();
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide) {
			return;
		}
		if (actionKey() != actionKeySeen || actionSeen < 0) {
			actionBefore = actionNow;
			actionNow = action();
			actionKeySeen = actionKey();
			actionSeen = tickCount;
		}
		outO = out;
		out = Mth.clamp(out + (armsOut() ? 0.09f : -0.07f), 0, 1);
		seenO = seenNow;
		seenNow = Mth.approach(seenNow, action() == HIDE ? 0.28f : 1, 0.12f);
	}

	// ================================================================ the machines

	private Vec3 post, errand;
	private float load;
	private UUID friend;
	private int stays;

	public boolean loaded() {
		return entityData.get(LOADED);
	}

	/** Where he stands while there is nobody to fight; null = on his roof. */
	public void post(Vec3 at) {
		post = at;
	}

	/** Straight there on his webs, fighting nobody; with {@code loaded} a machine on his back. */
	public void errand(Vec3 to, boolean loaded) {
		errand = to;
		load = 0;
		entityData.set(LOADED, loaded);
		if (to != null && level() instanceof ServerLevel level) {
			free(level);
			setTarget(null);
		}
	}

	/** He has been hit hard enough to let go of it. */
	public boolean drops() {
		return loaded() && load >= 20;
	}

	private void errand(ServerLevel level) {
		if (action() == SWING) {
			swing(level);
			return;
		}
		if (action() != IDLE) {
			act(IDLE, false);
			setNoGravity(false);
		}
		double d = position().distanceTo(errand);
		if (d > 5 && age > 3) {
			Vec3 to = errand;
			if (d > 40) {
				Vec3 on = position().lerp(errand, 34 / d);
				to = new Vec3(on.x, Math.max(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(on.x), (int) Math.floor(on.z)), on.y - 20), on.z);
			}
			swingTo(level, to, IDLE);
		}
	}

	/** He comes when {@code p} calls and stays for {@code ticks}. */
	public void visits(Player p, int ticks) {
		friend = p.getUUID();
		stays = ticks;
	}

	/** False: his time is up. */
	private boolean visiting(ServerLevel level) {
		Player p = level.getPlayerByUUID(friend);
		if (--stays <= 0 || p == null) {
			say("bye");
			DoomFx.forced(level, ParticleTypes.CLOUD, position().add(0, 1, 0), 16, 0.4, 0.05);
			sound(SoundEvents.COBWEB_PLACE, 1.4f, 1.4f);
			discard();
			return false;
		}
		post = p.position();
		if (distanceToSqr(p) > 34 * 34 && action() == IDLE) {
			swingTo(level, p.position().add(Vec3.directionFromRotation(0, p.getYRot() + 130).scale(3)), IDLE);
		}
		return true;
	}

	// ================================================================ his tick

	private void act(int id, boolean variant) {
		entityData.set(ACTION, ((actionKey() >> 6) + 1 & 0xFFFFF) << 6 | (variant ? 32 : 0) | id);
		age = 0;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		age++;
		sinceHit++;
		chat--;
		resetFallDistance();
		if (mood() == BEATEN || mood() == DOWNED) {
			getNavigation().stop();
			bar.removeAllPlayers();
			setAggressive(false);
			if (mood() == DOWNED && --down <= 0) {
				getsUp();
			} else if (mood() == BEATEN && level.dimension() != OtherEarth.DIMENSION && age > 300) {
				discard();
			}
			return;
		}
		if (action() == RISE) {
			getNavigation().stop();
			if (age >= 30) {
				done(20);
			}
			return;
		}
		if (friend != null && !visiting(level)) {
			return;
		}
		if (errand != null) {
			errand(level);
			return;
		}
		if (sinceHit > 100) {
			dodged = 0;
		}
		LivingEntity t = pickTarget(level);
		setAggressive(t != null);
		if (mood() == FOE && tickCount % 20 == 1) {
			crowd(level);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		tracer(level);
		if (t == null && action() != HOLD && action() != SWING) {
			if (action() != IDLE) {
				free(level);
				act(IDLE, false);
				setNoGravity(false);
			}
			idle(level);
			return;
		}
		fight(level, t);
	}

	private LivingEntity pickTarget(ServerLevel level) {
		LivingEntity t = getTarget();
		if (mood() == ALLY) {
			if (t == null || !harms(t) || !t.isAlive() || t.distanceToSqr(this) > 32 * 32 || tickCount % 40 == 0) {
				t = victims(26).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
				setTarget(t);
			}
			return t;
		}
		threat.tick();
		if (t == null || !harms(t) && !t.getUUID().equals(held) || t.level() != level() || t.distanceToSqr(this) > 72 * 72) {
			t = threat.strongest();
			if (t == null || !harms(t)) {
				t = victims(64).stream().filter(e -> e instanceof Player).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			}
			setTarget(t);
		}
		return t;
	}

	/** Nobody to fight: on his roof, eyes on whoever is near. */
	private void idle(ServerLevel level) {
		Vec3 home = post != null ? post : level.dimension() == OtherEarth.DIMENSION ? OtherPlan.of(OtherPlan.numberAt(getX())).onRoof(0, 0, 0) : null;
		if (home != null && home.distanceToSqr(position()) > 9 && tickCount % 20 == 0 && onGround()) {
			swingTo(level, home, IDLE);
			return;
		}
		getNavigation().stop();
		Player p = level.getNearestPlayer(this, 12);
		if (p != null) {
			turn(p.position(), 12);
		}
		if (mood() == FOE) {
			heal(0.2f);
		} else if (getHealth() < getMaxHealth()) {
			heal(0.1f);
		}
	}

	/** Everything he can hurt now. */
	public boolean harms(LivingEntity e) {
		if (e == this || !e.isAlive() || e instanceof SpiderBotEntity || e instanceof SuperiorEntity) {
			return false;
		}
		if (mood() == ALLY) {
			return !(e instanceof Player) && (e instanceof Enemy || DoomCombat.isDoomSide(e)) && !e.isInvulnerable();
		}
		return mood() == FOE && BossTargets.isVictim(this, e) && !(e instanceof ServerPlayer p && Cinematics.playing(p));
	}

	boolean strike(LivingEntity e, float damage) {
		if (mood() == ALLY) {
			return e.hurt(damageSources().mobAttack(this), damage * 0.7f);
		}
		return HeliodorEntity.strike(e, damageSources().mobAttack(this), damage * (e.getUUID().equals(traced) ? 1.2f : 1));
	}

	private void fight(ServerLevel level, LivingEntity t) {
		if (t != null && action() != SWING && action() != KICK) {
			boolean still = action() != IDLE;
			if (still) {
				getNavigation().stop();
			}
		}
		switch (action()) {
			case STRIKE -> strikes(level, t);
			case KICK -> kick(level);
			case UPPER -> {
				if (age < UPPER_AT) {
					turn(t.position(), 20);
				}
				if (age == UPPER_AT) {
					for (LivingEntity e : victims(2.9)) {
						if (before(e, 0.2) && strike(e, 6)) {
							e.setDeltaMovement(e.getDeltaMovement().x * 0.2, 1.0, e.getDeltaMovement().z * 0.2);
							e.hurtMarked = true;
							struck.add(e.getUUID());
							entityData.set(VICTIM, e.getId());
						}
					}
					sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.3f);
				}
				if (age == UPPER_DOWN) { // and down again on a web
					for (LivingEntity e : victims(12)) {
						if (struck.contains(e.getUUID()) && !e.onGround()) {
							e.setDeltaMovement(0, -1.5, 0);
							e.hurtMarked = true;
							strike(e, 4);
						}
					}
				}
				if (age >= UPPER_DOWN + 8) {
					done(pause());
				}
			}
			case WHIP -> {
				if (age == WHIP_AT) {
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.7f);
					for (LivingEntity e : victims(WHIP_REACH)) {
						if (e.getY() - getY() < 0.8 && strike(e, 7)) { // over it if you jump
							push(e, 1.1, 0.3);
						}
					}
				}
				if (age >= WHIP_AT + 10) {
					done(pause());
				}
			}
			case COUNTER -> {
				turn(t.position(), 16);
				if (age >= COUNTER_TO + 4) {
					open(26);
				}
			}
			case SHOTS -> {
				turn(t.position(), 24);
				for (int at : SHOT_AT) {
					if (age == at) {
						shoot(level, SuperiorWebEntity.SHOT, aim(t, 1.35), 1.35, 4);
					}
				}
				if (age >= SHOT_AT[2] + 8) {
					done(pause());
				}
			}
			case BOMB, NET -> {
				turn(t.position(), 20);
				if (age == THROW_AT) {
					boolean net = action() == NET;
					shoot(level, net ? SuperiorWebEntity.NET : SuperiorWebEntity.BOMB, net ? aim(t, 1.05) : aim(t, 0.9).add(0, distanceTo(t) * 0.022, 0), net ? 1.05 : 0.9, net ? 4 : 7);
				}
				if (age >= THROW_AT + 14) {
					done(pause());
				}
			}
			case YANK -> yank(level, t);
			case HURL -> hurl(level, t);
			case MINES -> {
				turn(t.position(), 20);
				if (age == 12) {
					for (int i = 0; i < 5; i++) {
						double a = i * 1.257 + random.nextDouble(), r = i == 0 ? 0.6 : 2.6 + random.nextDouble() * 2;
						Vec3 g = floor(level, t.position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
						SuperiorWebEntity.shoot(level, this, SuperiorWebEntity.MINE, g.add(0, 0.05, 0), Vec3.ZERO, 5);
					}
					sound(SoundEvents.TRIPWIRE_ATTACH, 2, 0.9f);
				}
				if (age >= 22) {
					done(pause());
				}
			}
			case BLOSSOM -> {
				if (age == 4) {
					setNoGravity(true);
					setDeltaMovement(0, 0.32, 0);
				} else if (age > 14 && age < BLOSSOM_AT + 4) {
					setDeltaMovement(Vec3.ZERO);
				}
				if (age == BLOSSOM_AT) {
					sound(SoundEvents.COBWEB_PLACE, 2, 0.6f);
					for (int i = 0; i < 18; i++) {
						double a = i * Math.PI / 9;
						Vec3 v = new Vec3(Math.cos(a), -0.24 - (i % 2) * 0.16, Math.sin(a)).normalize();
						SuperiorWebEntity.shoot(level, this, SuperiorWebEntity.SHOT, position().add(v.x * 0.7, 1, v.z * 0.7), v.scale(0.95), 5);
					}
				}
				if (age == BLOSSOM_AT + 4) {
					setNoGravity(false);
				}
				if (age >= BLOSSOM_AT + 14) {
					open(24);
				}
			}
			case HIDE -> {
				setDeltaMovement(Vec3.ZERO);
				turn(t.position(), 30);
				if (age % 14 == 0) {
					DoomFx.forced(level, ParticleTypes.WHITE_ASH, position().add(0, 1, 0), 4, 0.3, 0.02);
				}
				if (age >= HIDES) {
					begin(level, KICK, t);
				}
			}
			case SWING -> swing(level);
			case DODGE -> {
				if (age >= 9) {
					done(Math.max(4, rest));
				}
			}
			case OPEN -> {
				if (age % 8 == 0) {
					DoomFx.forced(level, ParticleTypes.CRIT, position().add(0, getBbHeight() + 0.25, 0), 4, 0.3, 0.05);
				}
				if (age >= openFor) {
					done(6);
				}
			}
			case STAGE -> {
				turn(t.position(), 10);
				if (age == 14) {
					sound(SoundEvents.PISTON_EXTEND, 1.5f, 1.2f);
				}
				if (age == 26) {
					sound(SoundEvents.ANVIL_LAND, 1, 1.4f);
					DoomFx.shake(level, position(), 0.6f, 14, 30);
					for (LivingEntity e : victims(6)) {
						push(e, 1.3, 0.4);
					}
				}
				if (age >= STAGE_TIME) {
					done(4);
				}
			}
			case SLASH -> slash(level, t);
			case SKEWER -> skewer(level, t);
			case GRAB -> grab(level, t);
			case HOLD -> hold(level);
			case GUARD -> {
				turn(t.position(), 5);
				if (age >= GUARD_TIME) {
					done(8);
				}
			}
			case BOTS -> {
				if (age == 14) {
					for (int i = 0; i < 6; i++) {
						SpiderBotEntity.send(level, this, position().add(0, 1, 0), i, false);
					}
					sound(SoundEvents.SPIDER_AMBIENT, 1.4f, 1.6f);
				}
				if (age >= 26) {
					done(pause());
				}
			}
			case JAM -> {
				if (age == JAM_AT) {
					sound(SoundEvents.BEACON_DEACTIVATE, 2, 1.6f);
					sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1, 1.8f);
					for (LivingEntity e : victims(JAM_RADIUS)) {
						if (e.position().subtract(position()).horizontalDistance() <= JAM_RADIUS) {
							strike(e, 4);
							SuperiorGear.jam(e, 80);
							if (e instanceof ServerPlayer p) {
								p.displayClientMessage(Component.translatable("message.projecthero.superior.jammed").withStyle(ChatFormatting.RED), true);
							}
						}
					}
				}
				if (age >= JAM_AT + 12) {
					done(pause());
				}
			}
			default -> choose(level, t);
		}
	}

	private int pause() {
		int base = mood() == ALLY ? 22 : stage() == 1 ? 18 : stage() == 2 ? 14 : 7;
		return Math.max(4, base - Math.min(6, (fighters - 1) * 2));
	}

	/** Which way {@code t} will be when a web of that speed gets there. */
	private Vec3 aim(LivingEntity t, double speed) {
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.55, 0), hand = hand();
		double ticks = Math.min(12, at.distanceTo(hand) / speed);
		Vec3 v = t.getDeltaMovement().multiply(1, 0, 1);
		return at.add(v.lengthSqr() > 1 ? v.normalize().scale(ticks) : v.scale(ticks)).subtract(hand).normalize();
	}

	private Vec3 hand() {
		return position().add(0, 1.3, 0).add(facing().scale(0.5));
	}

	private void shoot(ServerLevel level, int kind, Vec3 dir, double speed, float damage) {
		SuperiorWebEntity.shoot(level, this, kind, hand(), dir.scale(speed), damage);
		sound(SoundEvents.COBWEB_PLACE, 1.2f, 1.6f);
	}

	private void choose(ServerLevel level, LivingEntity t) {
		if (mood() == FOE) {
			float share = getHealth() / getMaxHealth();
			int want = share <= 0.34f ? 3 : share <= 0.67f ? 2 : 1;
			if (want > stage()) {
				entityData.set(STAGE_NOW, stage() + 1);
				say("stage" + stage());
				begin(level, STAGE, t);
				return;
			}
		}
		turn(t.position(), 16);
		double d = distanceTo(t), up = t.getY() - getY();
		if (tickCount % 4 == 0) {
			if (d > 2.2 && d < 14) {
				getNavigation().moveTo(t, d > 6 ? 1.35 : 1.05);
			} else if (d <= 2.2) {
				getNavigation().stop();
			}
		}
		if (d > 15 || Math.abs(up) > 4.5 && !(up < 0 && !t.onGround())) {
			if (rest <= 8 && onGround()) {
				Vec3 dir = position().subtract(t.position()).multiply(1, 0, 1).normalize();
				swingTo(level, floor(level, t.position().add(dir.scale(3))), IDLE);
				return;
			}
		}
		if (rest-- > 0) {
			return;
		}
		if (d > 24) {
			return;
		}
		if (mood() == FOE && ++moves % 6 == 0) {
			taunt();
		}
		begin(level, pick(d, up), t);
	}

	private int pick(double d, double up) {
		int[] of;
		if (mood() == ALLY) {
			of = d < 3.4 ? new int[] { STRIKE, SLASH, UPPER } : new int[] { SHOTS, KICK, YANK, SHOTS, BOMB };
		} else if (stage() == 1) {
			of = d < 3.6 ? new int[] { STRIKE, STRIKE, UPPER, WHIP, COUNTER, HURL, GUARD } : new int[] { SHOTS, KICK, YANK, NET, BOMB, MINES, HIDE, KICK, BLOSSOM };
		} else {
			int arms = 4 - Integer.bitCount(lost());
			int hold = arms >= 2 ? GRAB : SLASH;
			of = d < 4.6 ? new int[] { SLASH, STRIKE, hold, WHIP, GUARD, SLASH, HURL, SKEWER, stage() == 3 ? SLASH : COUNTER } : new int[] { SKEWER, KICK, BOTS, NET, SHOTS, JAM, YANK, HIDE, SKEWER, BLOSSOM, MINES };
			if (d < 9 && random.nextInt(9) == 0) {
				return last == JAM ? SLASH : JAM;
			}
		}
		int m = of[random.nextInt(of.length)];
		for (int i = 0; i < 8 && m == last; i++) {
			m = of[random.nextInt(of.length)];
		}
		return m;
	}

	private void done(int pause) {
		entityData.set(VICTIM, -1);
		act(IDLE, false);
		rest = pause;
	}

	/** Now is the time to hit him. */
	private void open(int ticks) {
		if (level() instanceof ServerLevel level) {
			free(level);
		}
		if (mood() == ALLY) {
			done(20);
			return;
		}
		setNoGravity(false);
		entityData.set(VICTIM, -1);
		openFor = ticks;
		act(OPEN, false);
	}

	/** Starts a move at once (also the tests). */
	public void begin(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		struck.clear();
		setNoGravity(false);
		last = move;
		boolean variant = move == GUARD && stage() == 1; // a wall of web instead of the arms
		act(move, variant);
		entityData.set(VICTIM, t == null ? -1 : t.getId());
		switch (move) {
			case KICK -> {
				mark = t == null ? position() : t.position();
				entityData.set(ANCHOR, mark.add(0, 1, 0).toVector3f());
				sound(SoundEvents.COBWEB_PLACE, 1.2f, 1.3f);
				hint("kick");
			}
			case COUNTER -> hint("counter");
			case WHIP -> hint("whip");
			case HIDE -> {
				Vec3 side = t == null ? facing() : t.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((random.nextBoolean() ? 1 : -1) * 1.3f);
				mark = perch(level, (t == null ? position() : t.position()).add(side.scale(9)).add(0, 6, 0));
				teleportTo(getX(), getY() + 0.1, getZ());
				swingTo(level, mark, HIDE);
				hint("hide");
			}
			case SKEWER -> {
				hint("skewer");
				java.util.Arrays.fill(spots, null);
			}
			case GRAB -> {
				sound(SoundEvents.PISTON_EXTEND, 1.2f, 0.8f);
				hint("grab");
			}
			case GUARD -> {
				sound(variant ? SoundEvents.COBWEB_PLACE : SoundEvents.SHIELD_BLOCK, 1.4f, 0.7f);
				hint("guard");
			}
			case NET -> hint("net");
			case BOTS -> hint("bots");
			case BLOSSOM -> sound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.4f, 0.6f);
			case JAM -> {
				HexEntity ring = HexEntity.open(level, HexEntity.MARK, floor(level, position()), 0, (float) JAM_RADIUS, JAM_AT, this);
				if (ring != null) {
					ring.tint(0xFFB020);
				}
				sound(SoundEvents.BEACON_POWER_SELECT, 1.6f, 1.8f);
				hint("jam");
			}
			case SLASH -> sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f, 1.6f);
			default -> {
			}
		}
	}

	/** A place to cling to: against the nearest wall, else in the air on his web. */
	private Vec3 perch(ServerLevel level, Vec3 about) {
		var hit = level.clip(new net.minecraft.world.level.ClipContext(position().add(0, 1.5, 0), about, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? about : hit.getLocation().add(position().subtract(about).normalize().scale(0.8));
	}

	// ================================================================ on his webs

	private void swingTo(ServerLevel level, Vec3 to, int next) {
		getNavigation().stop();
		from = position();
		mark = to;
		then = next;
		double d = from.distanceTo(to);
		swing = Mth.clamp((int) (d / 1.5), 9, 40);
		Vec3 mid = from.lerp(to, 0.55);
		entityData.set(ANCHOR, new Vec3(mid.x, Math.max(from.y, to.y) + 9 + d * 0.15, mid.z).toVector3f());
		act(SWING, false);
		setNoGravity(true);
		sound(SoundEvents.COBWEB_PLACE, 1.3f, 1.5f);
	}

	private void swing(ServerLevel level) {
		double u = Math.min(1, age / (double) swing), dip = Math.sin(u * Math.PI) * (then == HIDE ? 1 : Math.max(2, from.distanceTo(mark) * 0.12));
		Vec3 at = from.lerp(mark, u).add(0, dip, 0);
		noPhysics = true;
		setDeltaMovement(at.subtract(position()));
		setPos(at);
		noPhysics = false;
		Vec3 to = mark;
		turn(to, 30);
		if (u >= 1) {
			setDeltaMovement(Vec3.ZERO);
			if (then == HIDE) {
				act(HIDE, false);
				return;
			}
			setNoGravity(false);
			DoomFx.forced(level, ParticleTypes.CLOUD, position(), 8, 0.5, 0.04);
			sound(SoundEvents.PLAYER_SMALL_FALL, 1.2f, 0.8f);
			done(Math.min(rest, 8));
		}
	}

	private void kick(ServerLevel level) {
		if (age < KICK_GO) {
			getNavigation().stop();
			turn(mark, 30);
			return;
		}
		if (age == KICK_GO) {
			setNoGravity(true);
			from = position();
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 1.4f);
		}
		double len = Math.max(0.1, mark.distanceTo(from)), step = Math.max(1.6, len / 8);
		Vec3 dir = mark.subtract(from).normalize();
		if (age - KICK_GO < 9 && position().subtract(from).dot(dir) < len + 1.2 && !horizontalCollision) {
			setDeltaMovement(dir.scale(step));
			hurtMarked = true;
			for (LivingEntity e : victims(2.0)) {
				if (struck.add(e.getUUID()) && strike(e, 9)) {
					push(e, 1.5, 0.45);
					sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
				}
			}
		} else {
			setNoGravity(false);
			setDeltaMovement(getDeltaMovement().multiply(0.2, 0.5, 0.2));
		}
		if (age >= KICK_END) {
			setNoGravity(false);
			if (struck.isEmpty()) {
				open(18);
			} else {
				done(pause());
			}
		}
	}

	private void strikes(ServerLevel level, LivingEntity t) {
		turn(t.position(), 18);
		for (int i = 0; i < 3; i++) {
			if (age == STRIKES[i] - 3 && distanceTo(t) > 1.7) {
				Vec3 f = facing();
				setDeltaMovement(f.x * 0.5, 0.02, f.z * 0.5);
			}
			if (age == STRIKES[i]) {
				sound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 1 + i * 0.1f);
				for (LivingEntity e : victims(2.8)) {
					if (before(e, 0.3)) {
						e.invulnerableTime = 0;
						if (strike(e, i == 2 ? 7 : 4)) {
							push(e, i == 2 ? 1.1 : 0.15, i == 2 ? 0.35 : 0.05);
						}
					}
				}
			}
		}
		if (age >= STRIKES[2] + 6) {
			done(pause());
		}
	}

	private void yank(ServerLevel level, LivingEntity t) {
		turn(t.position(), 26);
		if (age == YANK_AT) {
			if (hasLineOfSight(t) && !t.isBlocking() && distanceTo(t) < 26) {
				Vec3 d = position().add(facing().scale(1.6)).subtract(t.position());
				t.setDeltaMovement(d.x * 0.24, 0.28 + Math.max(0, d.y) * 0.1, d.z * 0.24);
				t.hurtMarked = true;
				strike(t, 3);
				struck.add(t.getUUID());
				sound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
			} else {
				sound(SoundEvents.COBWEB_BREAK, 1, 1.2f);
			}
		}
		if (age >= YANK_AT + 9) {
			if (!struck.isEmpty() && distanceTo(t) < 4.5) {
				begin(level, stage() >= 2 && mood() == FOE ? SLASH : STRIKE, t);
			} else {
				done(pause());
			}
		}
	}

	/** {@link WebTrap} was lost: he pulls them in and hits. */
	void reels(ServerPlayer p) {
		if (hostile() && com.projecthero.mod.incursion.machines.Machines.webbed(p)) {
			return;
		}
		if (level() instanceof ServerLevel level && isAlive() && mood() == FOE && p.level() == level) {
			Vec3 at = position().add(p.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.8));
			Vec3 g = floor(level, at.add(0, 1, 0));
			p.teleportTo(g.x, g.y, g.z);
			strike(p, 8);
			push(p, 0.6, 0.3);
			say("reel");
		}
	}

	/** Round his head once, and away. */
	private void hurl(ServerLevel level, LivingEntity t) {
		if (age < HURL_AT) {
			turn(t.position(), 20);
			return;
		}
		if (age == HURL_AT) {
			LivingEntity e = victims(2.8).stream().filter(v -> before(v, 0.2) && !v.isBlocking() && v instanceof ServerPlayer).findFirst().orElse(null);
			if (e == null) {
				open(18);
				return;
			}
			seize(level, (ServerPlayer) e);
		}
		setYRot(getYRot() + 28);
		yBodyRot = getYRot();
		if (age == HURL_GO) {
			ServerPlayer p = held(level);
			free(level);
			if (p != null) {
				strike(p, 7);
				Vec3 f = facing();
				p.setDeltaMovement(f.x * 1.5, 0.6, f.z * 1.5);
				p.hurtMarked = true;
				sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.7f);
			}
		}
		if (age >= HURL_GO + 8) {
			done(pause());
		}
	}

	// ================================================================ the four arms

	private int arms() {
		return 4 - Integer.bitCount(lost());
	}

	private void slash(ServerLevel level, LivingEntity t) {
		turn(t.position(), 12);
		for (int i = 0; i < 3; i++) {
			if (age == SLASHES[i]) {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.8f + i * 0.15f);
				if (distanceTo(t) > 2.5) {
					Vec3 f = facing();
					setDeltaMovement(f.x * 0.45, 0, f.z * 0.45);
				}
				for (LivingEntity e : victims(SLASH_REACH)) {
					if (before(e, 0.15)) {
						e.invulnerableTime = 0;
						if (strike(e, 3 + arms()) && mood() == FOE && e instanceof ServerPlayer p && !p.isBlocking()) {
							trace(p);
						}
					}
				}
			}
		}
		if (age >= SLASHES[2] + 10) {
			done(pause());
		}
	}

	private void trace(ServerPlayer p) {
		if (!p.getUUID().equals(traced)) {
			p.displayClientMessage(Component.translatable("message.projecthero.superior.traced").withStyle(ChatFormatting.RED), true);
		}
		traced = p.getUUID();
		tracedTill = tickCount + 400;
		threat.add(p, 12);
	}

	/** The tracer blinks; water washes it off. */
	private void tracer(ServerLevel level) {
		if (traced == null) {
			return;
		}
		ServerPlayer p = level.getServer().getPlayerList().getPlayer(traced);
		if (p == null || !p.isAlive() || p.level() != level || tickCount > tracedTill || p.isInWater()) {
			if (p != null) {
				p.displayClientMessage(Component.translatable("message.projecthero.superior.washed").withStyle(ChatFormatting.GREEN), true);
			}
			traced = null;
		} else if (tickCount % 12 == 0) {
			DoomFx.forced(level, DoomFx.RED, p.position().add(0, 1.2, 0), 3, 0.15, 0);
		}
	}

	private void skewer(ServerLevel level, LivingEntity t) {
		turn(t.position(), 10);
		int n = Math.max(1, arms());
		for (int i = 0; i < n; i++) {
			if (age == SKEWERS[i] - 15) {
				Vec3 v = t.getDeltaMovement().multiply(1, 0, 1), at = t.position().add(v.lengthSqr() > 0.4 ? v.normalize().scale(1.5) : v.scale(6)), off = at.subtract(position());
				spots[i] = floor(level, off.horizontalDistance() > 9 ? position().add(off.multiply(1, 0, 1).normalize().scale(9)) : at);
				HexEntity ring = HexEntity.open(level, HexEntity.MARK, spots[i], 0, (float) SKEWER_RADIUS, 15, this);
				if (ring != null) {
					ring.tint(RED);
				}
			}
			if (age == SKEWERS[i] - 4 && spots[i] != null) {
				entityData.set(ANCHOR, spots[i].toVector3f());
			}
			if (age == SKEWERS[i] && spots[i] != null) {
				sound(SoundEvents.TRIDENT_HIT_GROUND, 1.6f, 0.6f);
				var is = level.getBlockState(BlockPos.containing(spots[i]).below());
				if (!is.isAir()) {
					DoomFx.forced(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, is), spots[i].add(0, 0.2, 0), 16, 0.4, 0.1);
				}
				for (LivingEntity e : BossTargets.victims(level, this, new net.minecraft.world.phys.AABB(spots[i], spots[i]).inflate(SKEWER_RADIUS, 2.2, SKEWER_RADIUS))) {
					if (harms(e) && e.position().subtract(spots[i]).horizontalDistance() < SKEWER_RADIUS + 0.3) {
						strike(e, 9);
					}
				}
			}
		}
		if (age >= SKEWERS[n - 1] + 3) { // the last one sticks
			open(40);
		}
	}

	private void grab(ServerLevel level, LivingEntity t) {
		if (age < GRAB_AT - 3) {
			turn(t.position(), 12);
		} else if (age >= GRAB_AT && age < GRAB_AT + 4) {
			for (LivingEntity e : victims(GRAB_REACH)) {
				if (e instanceof ServerPlayer p && before(e, 0.75) && !p.isBlocking()) {
					seize(level, p);
					act(HOLD, false);
					entityData.set(VICTIM, p.getId());
					p.displayClientMessage(Component.translatable("message.projecthero.superior.hint.held").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
					for (ServerPlayer o : level.players()) {
						if (o != p && o.distanceToSqr(this) < 40 * 40) {
							o.displayClientMessage(Component.translatable("message.projecthero.superior.hint.friend", p.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
						}
					}
					return;
				}
			}
		} else if (age >= GRAB_AT + 6) {
			open(24);
		}
	}

	private void seize(ServerLevel level, ServerPlayer p) {
		held = p.getUUID();
		struggles = 4;
		WebTrap.free(p);
		p.stopRiding();
		if (!p.startRiding(this, true)) {
			held = null;
		}
		sound(SoundEvents.CHAIN_PLACE, 1.4f, 0.8f);
	}

	private ServerPlayer held(ServerLevel level) {
		return held == null ? null : level.getServer().getPlayerList().getPlayer(held);
	}

	private void hold(ServerLevel level) {
		ServerPlayer p = held(level);
		if (p == null || !p.isAlive() || p.level() != level) {
			free(level);
			done(10);
			return;
		}
		if (p.getVehicle() != this) {
			p.startRiding(this, true);
		}
		if (age % 13 == 0) {
			strike(p, 4);
			sound(SoundEvents.TRIDENT_HIT, 0.9f, 1.2f);
			if (held == null) {
				return; // that was the end of it
			}
		}
		if (age >= HOLD_TIME) {
			free(level);
			strike(p, 5);
			Vec3 f = facing();
			p.setDeltaMovement(f.x * 1.3, 0.5, f.z * 1.3);
			p.hurtMarked = true;
			done(pause());
		}
	}

	private void free(ServerLevel level) {
		ServerPlayer p = held(level);
		held = null;
		if (p != null && p.getVehicle() == this) {
			p.stopRiding();
			Vec3 at = position().add(facing().scale(1.4));
			p.teleportTo(at.x, getY() + 0.3, at.z);
			p.resetFallDistance();
		}
	}

	/** One of his own robots has gone off on him. */
	void ownMedicine(ServerLevel level) {
		if (mood() == FOE) {
			fall(level, damageSources().explosion(null, null), 36);
			say("bot");
			if (mood() == FOE && action() != STAGE) {
				open(50);
			}
		}
	}

	// ================================================================ being hit

	/** What sort of attack this is: his scanner tells them apart by the way it hurts and what is in the hand. */
	private static String kind(DamageSource s) {
		String held = s.getEntity() instanceof LivingEntity e ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getMainHandItem().getItem()).getPath() : "";
		return s.getMsgId() + "/" + held + (s.getDirectEntity() == s.getEntity() ? "" : "/far");
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!(level() instanceof ServerLevel level)) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		Entity by = source.getEntity();
		if (mood() == ALLY) {
			return !(by instanceof Player) && by != null && super.hurt(source, Math.min(amount, 14));
		}
		if (mood() != FOE || by == null || by == this || by instanceof SuperiorEntity || action() == STAGE || action() == RISE || amount <= 0) {
			return false;
		}
		if (by instanceof Player p) {
			fought.add(p.getUUID());
		}
		if (loaded()) { // both hands full: he can't get out of the way
			load += amount;
			sound(SoundEvents.ANVIL_PLACE, 0.6f, 1.3f);
			return fall(level, source, Math.min(amount, 26));
		}
		if (action() == HOLD || action() == HURL && held != null) {
			if (by.getUUID().equals(held) && --struggles > 0) {
				sound(SoundEvents.ANVIL_PLACE, 0.5f, 1.5f);
				return false;
			}
			sound(SoundEvents.CHAIN_BREAK, 1.4f, 1);
			open(40);
		}
		Vec3 where = (source.getDirectEntity() == null ? by : source.getDirectEntity()).position();
		if (action() == COUNTER && age >= COUNTER_FROM && age <= COUNTER_TO) {
			counters(level, by, source);
			return false;
		}
		if (action() == GUARD && front(where)) {
			sound(variant() ? SoundEvents.COBWEB_PLACE : SoundEvents.SHIELD_BLOCK, 1, 1.2f);
			if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile q) {
				q.discard();
			}
			return false;
		}
		String kind = kind(source);
		boolean two = tickCount - lastAt < 25 && !by.getUUID().equals(lastBy) && across(where, lastFrom), wide = source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() == null, busy = action() != IDLE && action() != DODGE && action() != HIDE && action() != SWING,
				known = stage() >= 2 && kind.equals(learns) && seen >= SCANNED;
		lastBy = by.getUUID();
		lastFrom = where;
		lastAt = tickCount;
		boolean open = action() == OPEN;
		if (!open && !two && !wide && (!busy || known && random.nextBoolean())) {
			sinceHit = 0;
			if (action() == DODGE && age < 6) {
				return false; // still the same step
			}
			if (++dodged > DODGES + (known ? 2 : 0)) {
				dodged = 0;
				say("open");
				open(60);
				open = true;
			} else {
				dodge(level, where, busy);
				if (known && chat <= 0) {
					say("scan");
					chat = 200;
				}
				return false;
			}
		}
		learn(kind);
		return fall(level, source, Math.min(open ? amount * 1.4f : amount, open ? 48 : 26));
	}

	private void learn(String kind) {
		if (stage() < 2) {
			return;
		}
		if (kind.equals(learns)) {
			seen++;
		} else if (--seen <= 0) {
			learns = kind;
			seen = 1;
		}
	}

	/** Takes it; an arm goes, or he goes down. */
	private boolean fall(ServerLevel level, DamageSource source, float amount) {
		invulnerableTime = 0;
		boolean hit = super.hurt(source, amount);
		if (!hit) {
			return false;
		}
		threat.record(source, amount);
		if (stage() == 3 && mood() == FOE) {
			int gone = Mth.clamp((int) ((0.34f - getHealth() / getMaxHealth()) / 0.085f), 0, 3);
			while (Integer.bitCount(lost()) < gone) {
				breaks(level);
			}
		}
		return true;
	}

	private void breaks(ServerLevel level) {
		int[] order = { 2, 1, 3, 0 };
		for (int i : order) {
			if ((lost() & 1 << i) == 0) {
				entityData.set(LOST, lost() | 1 << i);
				break;
			}
		}
		sound(SoundEvents.ITEM_BREAK, 2, 0.6f);
		sound(SoundEvents.ANVIL_DESTROY, 0.8f, 1.5f);
		DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, position().add(0, 1.4, 0), 30, 0.5, 0.4);
		DoomFx.forced(level, DoomFx.RED_BIG, position().add(0, 1.4, 0), 12, 0.4, 0.1);
		say("arm" + Math.min(3, Integer.bitCount(lost())));
		if (action() != HOLD) {
			open(34);
		}
	}

	private boolean across(Vec3 a, Vec3 b) {
		Vec3 u = a.subtract(position()).multiply(1, 0, 1).normalize(), v = b.subtract(position()).multiply(1, 0, 1).normalize();
		return u.dot(v) < -0.1;
	}

	private boolean front(Vec3 where) {
		return where.subtract(position()).multiply(1, 0, 1).normalize().dot(facing()) > 0.1;
	}

	private void dodge(ServerLevel level, Vec3 where, boolean busy) {
		Vec3 d = where.subtract(position()).multiply(1, 0, 1).normalize(), side = d.yRot(random.nextBoolean() ? 1.45f : -1.45f);
		for (int i = 0; i < 2; i++) { // not off the roof
			Vec3 to = position().add(side.scale(2.6));
			if (floor(level, to).y > getY() - 2.5) {
				break;
			}
			side = side.scale(-1);
		}
		sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 1.6f);
		if (busy) {
			return;
		}
		if (action() == HIDE) {
			setNoGravity(false);
		}
		setDeltaMovement(side.x * 0.75, 0.18, side.z * 0.75);
		hurtMarked = true;
		act(DODGE, random.nextBoolean());
	}

	private void counters(ServerLevel level, Entity by, DamageSource source) {
		turn(by.position(), 360);
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile q) {
			q.discard();
		}
		if (by instanceof LivingEntity e && harms(e) && e.distanceToSqr(this) < 30) {
			strike(e, 7);
			push(e, 1.5, 0.45);
		}
		sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 1.1f);
		entityData.set(VICTIM, by.getId());
		act(DODGE, true);
		rest = 6;
	}

	/** He isn't killed. */
	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		boolean ally = mood() == ALLY;
		free(level);
		setHealth(ally ? 1 : getMaxHealth());
		setNoGravity(false);
		getNavigation().stop();
		setTarget(null);
		entityData.set(LOST, ally ? 0 : 15);
		entityData.set(MOOD, ally ? DOWNED : BEATEN);
		act(KNEEL, false);
		clear(level);
		if (ally) {
			down = DOWN_TIME;
			say("downed");
			return;
		}
		say("beaten");
		DoomFx.shake(level, position(), 0.6f, 14, 30);
		if (level.dimension() == OtherEarth.DIMENSION) {
			OtherEarth.beaten(level, this, fought);
		}
	}

	private void clear(ServerLevel level) {
		var box = getBoundingBox().inflate(72);
		level.getEntitiesOfClass(SuperiorWebEntity.class, box).forEach(Entity::discard);
		level.getEntitiesOfClass(SpiderBotEntity.class, box, b -> b.getTarget() instanceof Player).forEach(Entity::discard);
	}

	/** Up again: an ally goes on, the other one starts afresh. */
	public void getsUp() {
		boolean ally = mood() == DOWNED;
		entityData.set(MOOD, ally ? ALLY : FOE);
		entityData.set(LOST, 0);
		entityData.set(STAGE_NOW, 1);
		setHealth(getMaxHealth());
		act(RISE, false);
		say(ally ? "up" : "again");
	}

	// ================================================================ words

	public static Component words(String key) {
		return Component.translatable("message.projecthero.superior.name").withStyle(ChatFormatting.RED).append(Component.translatable("message.projecthero.superior." + key).withStyle(ChatFormatting.WHITE));
	}

	public void say(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 64 * 64) {
				p.sendSystemMessage(words(key));
			}
		}
	}

	private void taunt() {
		if (chat <= 0) {
			chat = 260;
			say("taunt" + (1 + random.nextInt(6)));
		}
	}

	private void hint(String key) {
		if (mood() != FOE) {
			return;
		}
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 40 * 40) {
				p.displayClientMessage(Component.translatable("message.projecthero.superior.hint." + key).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
			}
		}
	}

	/** Talk to him while he is on our side, and be insulted. */
	@Override
	protected InteractionResult mobInteract(Player p, InteractionHand hand) {
		if (mood() != ALLY || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!level().isClientSide && chat <= 0) {
			chat = 40;
			p.sendSystemMessage(words("talk" + (1 + random.nextInt(8))));
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	// ================================================================ helpers

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions d, float scale) {
		return new Vec3(0, action() == HURL ? 1.0 : 0.7, action() == HURL ? 2.1 : 1.9).yRot(-yBodyRot * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return position().add(facing().scale(1.4)).add(0, 0.2, 0);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	private void crowd(ServerLevel level) {
		int n = 0;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < 72 * 72 && !p.isSpectator()) {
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
		IncursionConfig c = IncursionConfig.get();
		double want = mood() == ALLY ? c.superiorAllyHealth : c.superiorHealth + (n - 1) * c.superiorHealthPerExtraFighter;
		if (a != null && a.getBaseValue() != want) {
			float share = getHealth() / getMaxHealth();
			a.setBaseValue(Math.max(20, want));
			setHealth(getMaxHealth() * share);
		}
	}

	private Vec3 facing() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private boolean before(LivingEntity e, double least) {
		Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
		return Math.abs(e.getY() - getY()) < 2.8 && (to.lengthSqr() < 0.7 || to.normalize().dot(facing()) > least);
	}

	private List<LivingEntity> victims(double range) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> harms(e) && e.distanceToSqr(this) < range * range + 2);
	}

	private void push(LivingEntity e, double by, double up) {
		Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
		d = d.lengthSqr() > 1e-4 ? d.normalize() : facing();
		e.push(d.x * by, up, d.z * by);
		e.hurtMarked = true;
	}

	/** Solid ground under {@code at}. */
	static Vec3 floor(ServerLevel level, Vec3 at) {
		BlockPos.MutableBlockPos p = BlockPos.containing(at.x, at.y + 1.5, at.z).mutable();
		for (int i = 0; i < 24; i++) {
			if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				return new Vec3(at.x, p.getY(), at.z);
			}
			p.move(0, -1, 0);
		}
		return at;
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

	/** Also when its land is unloaded: {@link #remove} isn't called then, and the bar would stay on the screen. */
	@Override
	public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer p) {
		super.stopSeenByPlayer(p);
		bar.removePlayer(p);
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
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6f;
	}
}
