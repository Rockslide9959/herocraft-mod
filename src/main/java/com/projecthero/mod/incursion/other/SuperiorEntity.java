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
 * sides, wide blasts and whatever comes while he attacks himself get through, but only so much at a time ({@link #BURST}): then he gets out of it.
 * After every attack he changes place on his webs ({@link WebPaths}), and whoever flies he fetches ({@link #ZIP}, {@link #AIR}, {@link #SLAM}).
 * The four arms and the Spider-Bots are there from the beginning. Stage 1 he fights as Spider-Man does; in stage 2 the arms lead, with the
 * scanner (what you use most he learns) and the jammer; in stage 3 everything at once, one move into the next, and every quarter of what is left
 * of him breaks one arm off. He is never killed: he goes down on one knee ({@link #BEATEN}). On our side ({@link #ALLY}) he fights
 * monsters and Doom's men, and gets up again after a minute. Never saved; {@code OtherEarth} brings him back. Drawn by {@code SuperiorRenderer}.
 */
public class SuperiorEntity extends Monster {
	public static final int IDLE = 0, STRIKE = 1, KICK = 2, UPPER = 3, WHIP = 4, COUNTER = 5, SHOTS = 6, BOMB = 7, YANK = 8, HURL = 9, MINES = 10, NET = 11, BLOSSOM = 12, HIDE = 13, SWING = 14, DODGE = 15, OPEN = 16,
			STAGE = 17, SLASH = 18, SKEWER = 19, GRAB = 20, HOLD = 21, GUARD = 22, BOTS = 23, JAM = 24, KNEEL = 25, RISE = 26, PERCH = 27, SWOOP = 28, ZIP = 29, AIR = 30, SLAM = 31, FLURRY = 32, TIE = 33;
	/** {@link #mood()}. */
	public static final int FOE = 0, ALLY = 1, BEATEN = 2, DOWNED = 3;
	public static final int DODGES = 4, SCANNED = 3, DOWN_TIME = 1200;
	/** When things happen in a move, in ticks. */
	public static final int[] STRIKES = { 8, 15, 24 }, SLASHES = { 10, 17, 24 }, SKEWERS = { 18, 27, 36, 45 }, SHOT_AT = { 10, 16, 22 };
	public static final int[] BLOCKS = { 12, 24, 36 }, HITS_UP = { 5, 12, 19 };
	public static final int SWOOP_GO = 9, ZIP_GO = 10, ZIP_END = 44, AIR_END = 26, SLAM_AT = 10, FLURRY_FROM = 18, FLURRY_TO = 50, FLURRY_LAST = 57, FLURRY_END = 65;
	public static final int KICK_GO = 12, KICK_END = 24, UPPER_AT = 10, UPPER_DOWN = 24, WHIP_AT = 15, COUNTER_FROM = 6, COUNTER_TO = 28, THROW_AT = 14, YANK_AT = 13, HURL_AT = 12, HURL_GO = 32, BLOSSOM_AT = 26, STAGE_TIME = 46, GRAB_AT = 16, HOLD_TIME = 60, GUARD_TIME = 44,
			JAM_AT = 34, HIDES = 30;
	/** What he takes at once while he isn't open before he gets out of it, and what he takes in one opening before he is up again. */
	public static final float BURST = 40, OPENING = 60;
	public static final double WHIP_REACH = 5.5, SLASH_REACH = 4.6, SKEWER_RADIUS = 1.5, GRAB_REACH = 5.4, JAM_RADIUS = 10, FLURRY_REACH = 5;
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
	private int age, rest = 20, openFor, openAgain, fighters = 1, last = -1, dodged, sinceHit, down, struggles, chat, moves;
	private Vec3 from = Vec3.ZERO, mark = Vec3.ZERO;
	private int swing = 14, then = IDLE;
	/** The curve he swings on, and whether it leads through things because there is no way round them. */
	private Vec3 bow = Vec3.ZERO;
	private boolean ghost;
	/** Has he shown his arms; has he changed place since the last attack. */
	private boolean shown, moved = true;
	private int droneAt = -1, controlAt, webs, steppedAt = -100, perching = 14, stuck;
	private float heat, opened, taken;
	private Vec3 creep = Vec3.ZERO;
	private UUID slammed;
	private int slamTill;
	private final int[] ready = new int[64];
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
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1800).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 6)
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
		return actionKey() & 63;
	}

	public boolean variant() {
		return (actionKey() & 64) != 0;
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
		return (mood() == FOE || mood() == ALLY) && !loaded() && (isAggressive() || action() >= SLASH && action() <= HOLD);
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
			setAggressive(false);
		}
	}

	/** He has been hit hard enough to let go of it. */
	public boolean drops() {
		return loaded() && load >= 20;
	}

	private void errand(ServerLevel level) {
		if (action() == SWING) {
			swing(level, null);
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
		entityData.set(ACTION, ((actionKey() >> 7) + 1 & 0xFFFFF) << 7 | (variant ? 64 : 0) | id);
		age = 0;
		noPhysics = false;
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
		heat = Math.max(0, heat - 0.2f * crowdFactor());
		falling(level);
		LivingEntity t = pickTarget(level);
		setAggressive(t != null);
		if (mood() == FOE && tickCount % 20 == 1) {
			crowd(level);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		tracer(level);
		if (t != null) {
			drones(level);
		}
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
			return e.hurt(damageSources().mobAttack(this), damage * 0.55f);
		}
		damage *= e.getUUID().equals(traced) ? 1.2f : 1;
		if (!(e instanceof ServerPlayer p)) {
			return HeliodorEntity.strike(e, damageSources().mobAttack(this), damage);
		}
		// as the witches' blows (HeliodorEntity.strike), but Superman, Sentry and Thor feel less of his
		var source = damageSources().mobAttack(this);
		damage = Math.min(damage, p.getMaxHealth() * 0.4f);
		boolean suit = com.projecthero.mod.ironman.nanite.Nanites.shrugs(p, source); // before the hit: it may take the last nanites
		float had = life(p);
		boolean hit = p.hurt(source, damage);
		float lost = had - life(p), least = damage * (hit ? 0.33f : 0.22f);
		if (!hit && lost <= 0) {
			return false;
		}
		if (!suit && lost >= 0 && lost < least && !p.isBlocking() && p.isAlive()) { // those three call the hit off and deal themselves a smaller one: that was a hit too
			p.setHealth(Math.max(1, p.getHealth() - (least - lost)));
		}
		return true;
	}

	private static float life(ServerPlayer p) {
		return com.projecthero.mod.ironman.HulkbusterShield.vitality(p) + p.getAbsorptionAmount();
	}

	private void fight(ServerLevel level, LivingEntity t) {
		if (action() != IDLE) {
			getNavigation().stop();
		}
		if (t == null && action() != HOLD && action() != SWING) {
			return;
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
						if (before(e, 0.2) && strike(e, 12)) {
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
							strike(e, 9);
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
						if (e.getY() - getY() < 0.8 && strike(e, 13)) { // over it if you jump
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
					if (age == at && !(variant() && at == SHOT_AT[1])) {
						Vec3 to = aim(t, 1.45);
						for (int i = variant() ? -2 : 0; i <= (variant() ? 2 : 0); i++) { // one after the other, or twice a fan
							shoot(level, SuperiorWebEntity.SHOT, to.yRot(i * 0.2f), 1.45, 8);
						}
					}
				}
				if (age >= SHOT_AT[2] + 8) {
					done(pause());
				}
			}
			case BOMB, NET, TIE -> {
				turn(t.position(), 20);
				if (age == THROW_AT) {
					switch (action()) {
						case NET -> shoot(level, SuperiorWebEntity.NET, aim(t, 1.15), 1.15, 6);
						case TIE -> shoot(level, SuperiorWebEntity.TIE, aim(t, 1.3), 1.3, 6);
						default -> shoot(level, SuperiorWebEntity.BOMB, aim(t, 1).add(0, distanceTo(t) * 0.022, 0), 1, 14);
					}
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
						SuperiorWebEntity.shoot(level, this, SuperiorWebEntity.MINE, g.add(0, 0.05, 0), Vec3.ZERO, 10);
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
						SuperiorWebEntity.shoot(level, this, SuperiorWebEntity.SHOT, position().add(v.x * 0.7, 1, v.z * 0.7), v.scale(0.95), 9);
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
				if (age % 10 == 0) {
					DoomFx.forced(level, ParticleTypes.WHITE_ASH, position().add(0, 1, 0), 4, 0.3, 0.02);
				}
				if (age >= HIDES) {
					begin(level, KICK, t);
				}
			}
			case SWING -> swing(level, t);
			case PERCH -> perch(level, t);
			case SWOOP -> swoop(level, t);
			case ZIP -> zip(level, t);
			case AIR -> air(level, t);
			case SLAM -> slam(level, t);
			case FLURRY -> flurry(level, t);
			case DODGE -> {
				if (age >= 8) { // out of the step into his next move
					done(Math.min(2, rest));
				}
			}
			case OPEN -> {
				if (age % 8 == 0) {
					DoomFx.forced(level, ParticleTypes.CRIT, position().add(0, getBbHeight() + 0.25, 0), 4, 0.3, 0.05);
				}
				if (age >= openFor) {
					done(3);
					moved = false;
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
				turn(t.position(), 6);
				if (distanceTo(t) > 2.2 && onGround()) {
					Vec3 f = facing();
					setDeltaMovement(f.x * 0.17, getDeltaMovement().y, f.z * 0.17);
				}
				for (int at : BLOCKS) { // the low pair blocks, the high one strikes
					if (age == at) {
						sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 1);
						for (LivingEntity e : victims(4.2)) {
							if (before(e, 0.4) && strike(e, 9)) {
								push(e, 0.3, 0.1);
							}
						}
					}
				}
				if (age >= GUARD_TIME) {
					done(8);
				}
			}
			case BOTS -> {
				if (age == 14) {
					send(level, 8);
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
							strike(e, 10);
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
		int base = mood() == ALLY ? 14 : armed(last) ? 2 : stage() == 1 ? 11 : stage() == 2 ? 8 : 3;
		return Math.max(2, base - Math.min(4, (fighters - 1) * 2));
	}

	/** Which way {@code t} will be when a web of that speed gets there. */
	private Vec3 aim(LivingEntity t, double speed) {
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.55, 0), hand = hand();
		double ticks = Math.min(12, at.distanceTo(hand) / speed);
		Vec3 v = t.onGround() ? t.getDeltaMovement().multiply(1, 0, 1) : t.getKnownMovement();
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
			if (!shown) { // the arms come out when the fight begins
				shown = true;
				begin(level, STAGE, t);
				return;
			}
			float share = getHealth() / getMaxHealth();
			int want = share <= 0.34f ? 3 : share <= 0.67f ? 2 : 1;
			if (want > stage()) {
				entityData.set(STAGE_NOW, stage() + 1);
				say("stage" + stage());
				begin(level, STAGE, t);
				droneAt = tickCount + 50;
				return;
			}
		}
		turn(t.position(), 24);
		double d = distanceTo(t), up = t.getY() - getY();
		boolean high = aloft(level, t);
		if (rest-- > 0) {
			circles(t, d, high);
			return;
		}
		if (d > 44 || !high && Math.abs(up) > 13) { // after them, whatever is in the way
			comesClose(level, t, high);
			return;
		}
		if (!high && Math.abs(up) < 2.4 && arms() > 0 && !armed(last)) { // his feet, fists or webs were first: the arms next
			int m = d < 6.5 ? random.nextFloat() < 0.65f ? armMove() : -1 : d < 16 && may(SKEWER) && random.nextFloat() < 0.35f ? SKEWER : -1;
			if (m >= 0) {
				moved = false;
				begin(level, m, t);
				return;
			}
		}
		if (!moved && (armed(last) || random.nextFloat() < 0.8f) || d > 26 && !high) { // after the arms always up and away again
			moved = true;
			if (changesPlace(level, t, high)) {
				return;
			}
		}
		if (mood() == FOE && ++moves % 7 == 0) {
			taunt();
		}
		moved = false;
		begin(level, pick(d, up, high), t);
	}

	/** Never standing about: round them while he waits. */
	private void circles(LivingEntity t, double d, boolean high) {
		if (high || !onGround()) {
			return;
		}
		if (tickCount % 3 == 0) {
			Vec3 off = position().subtract(t.position()).multiply(1, 0, 1);
			off = off.lengthSqr() < 1e-3 ? facing().scale(-1) : off.normalize();
			Vec3 to = t.position().add(off.yRot((getId() + moves & 1) == 0 ? 0.7f : -0.7f).scale(Mth.clamp(d, 2.4, 6)));
			getNavigation().moveTo(to.x, to.y, to.z, 1.4);
		}
	}

	/** Really up there, not in the middle of a jump. */
	private static boolean aloft(ServerLevel level, LivingEntity t) {
		return !t.onGround() && !t.isInWater() && !t.isPassenger() && level.noCollision(t, t.getBoundingBox().expandTowards(0, -3.2, 0));
	}

	/** On his webs to somewhere else around them, and from there on with something. False: nowhere to go. */
	private boolean changesPlace(ServerLevel level, LivingEntity t, boolean high) {
		Vec3 over = random.nextFloat() < 0.7f ? WebPaths.over(level, this, t.position(), random) : null;
		if (!high && arms() > 0 && random.nextFloat() < 0.3f) { // down beside them, and the arms at once
			Vec3 off = new Vec3(1, 0, 0).yRot(random.nextFloat() * Mth.TWO_PI).scale(2.7), at = floor(level, t.position().add(off).add(0, 1, 0));
			if (Math.abs(at.y - t.getY()) < 2.5 && at.distanceToSqr(position()) > 20 && WebPaths.fits(level, this, at)) {
				swingTo(level, at, armMove());
				shootsOnTheWay(t);
				return true;
			}
		}
		if (over != null && WebPaths.hook(level, this, position(), over) != null) { // out of the swing at them, without landing first
			float r = random.nextFloat();
			swingTo(level, over, r < 0.45f ? KICK : r < 0.8f ? SWOOP : ZIP);
			shootsOnTheWay(t);
			return true;
		}
		WebPaths.Spot s = WebPaths.spot(level, this, t.position(), 5, high ? 26 : 20, high, random);
		if (s == null) {
			return false;
		}
		float r = random.nextFloat();
		int next = s.wall() != null ? PERCH : r < 0.4f ? KICK : r < 0.6f ? SWOOP : high ? ZIP : r < 0.8f ? PERCH : IDLE;
		swingTo(level, s.at(), next);
		if (next == PERCH) {
			perching = s.wall() != null ? 16 + random.nextInt(14) : 6 + random.nextInt(6);
			mark = s.at();
			wallAt = s.wall();
		}
		shootsOnTheWay(t);
		return true;
	}

	private static boolean armed(int m) {
		return m == SLASH || m == SKEWER || m == GRAB || m == HOLD || m == GUARD || m == WHIP || m == FLURRY || m == JAM;
	}

	private int armMove() {
		int[] of = stage() == 1 ? new int[] { SLASH, GRAB, GUARD, WHIP, SLASH } : new int[] { SLASH, FLURRY, GRAB, WHIP, GUARD, FLURRY, SKEWER };
		int m = of[random.nextInt(of.length)];
		for (int i = 0; i < 8 && !may(m); i++) {
			m = of[random.nextInt(of.length)];
		}
		return may(m) ? m : SLASH;
	}

	private Vec3 wallAt;

	/** The free hand shoots while the other one holds the thread. */
	private void shootsOnTheWay(LivingEntity t) {
		if (webs < 2 && swing >= 12 && random.nextFloat() < 0.65f) {
			entityData.set(ACTION, actionKey() | 64);
			entityData.set(VICTIM, t.getId());
			webs++;
		}
	}

	/** They are far off, or far over or under him. */
	private void comesClose(ServerLevel level, LivingEntity t, boolean high) {
		if (high && distanceTo(t) < 48 && WebPaths.sees(level, this, hand(), t.getEyePosition())) {
			begin(level, ZIP, t);
			return;
		}
		WebPaths.Spot s = WebPaths.spot(level, this, t.position(), 4, high ? 24 : 10, high, random);
		Vec3 dir = position().subtract(t.position()).multiply(1, 0, 1);
		Vec3 beside = t.position().add((dir.lengthSqr() < 1e-3 ? facing() : dir.normalize()).scale(3));
		Vec3 to = s != null ? s.at() : high ? new Vec3(beside.x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(beside.x), (int) Math.floor(beside.z)), beside.z) : floor(level, beside);
		if (s == null && high && to.distanceToSqr(position()) < 36) { // right under them already
			begin(level, last == SHOTS ? BOMB : SHOTS, t);
			return;
		}
		moved = true;
		swingTo(level, to, high ? ZIP : random.nextBoolean() ? KICK : IDLE);
	}

	private static final int[] NEAR1 = { STRIKE, UPPER, SLASH, WHIP, GUARD, HURL, COUNTER, SLASH, GRAB, SHOTS, NET }, FAR1 = { SHOTS, ZIP, SWOOP, KICK, YANK, NET, TIE, BOMB, SWOOP, SHOTS },
			NEAR2 = { SLASH, FLURRY, GRAB, GUARD, WHIP, STRIKE, SKEWER, SLASH, UPPER, TIE, SHOTS }, FAR2 = { SKEWER, SWOOP, ZIP, TIE, HIDE, MINES, SHOTS, NET, YANK, KICK, BOTS },
			NEAR3 = { FLURRY, SLASH, STRIKE, UPPER, GRAB, GUARD, JAM, WHIP, TIE, BOMB }, FAR3 = { BLOSSOM, SWOOP, ZIP, KICK, BOMB, SKEWER, TIE, YANK, SHOTS, NET, BOTS },
			SKY = { ZIP, ZIP, SWOOP, YANK, SHOTS, ZIP, KICK, TIE, NET, BOMB }, WITH_US_NEAR = { STRIKE, SLASH, UPPER, FLURRY, SLASH }, WITH_US_FAR = { SHOTS, KICK, SWOOP, ZIP, YANK, BOMB, SWOOP };

	private int pick(double d, double up, boolean high) {
		int[] of;
		boolean near = d < 4.4 && Math.abs(up) < 2.4;
		if (high) {
			if (d < 3.6 && ready[AIR] <= tickCount) {
				return AIR;
			}
			of = SKY;
		} else if (mood() == ALLY) {
			of = near ? WITH_US_NEAR : WITH_US_FAR;
		} else if (stage() == 1) {
			of = near ? NEAR1 : FAR1;
		} else if (stage() == 2) {
			of = near ? NEAR2 : FAR2;
			if (d < 9 && random.nextInt(9) == 0 && ready[JAM] < tickCount) {
				return JAM;
			}
		} else {
			of = near ? NEAR3 : FAR3;
		}
		int m = of[random.nextInt(of.length)];
		for (int i = 0; i < 16 && !may(m); i++) {
			m = of[random.nextInt(of.length)];
		}
		return may(m) ? m : near ? STRIKE : SWOOP;
	}

	private static boolean controls(int m) {
		return m == NET || m == TIE || m == YANK || m == GRAB || m == HURL;
	}

	private static boolean webbing(int m) {
		return m == SHOTS || m == NET || m == TIE || m == BOMB || m == YANK || m == MINES || m == BLOSSOM;
	}

	/** Not the same twice, no third web in a row, and time to breathe after everything that takes the ground from under their feet. */
	private boolean may(int m) {
		if (m == last || ready[m] > tickCount || controls(m) && tickCount < controlAt || webbing(m) && webs >= 2) {
			return false;
		}
		if ((m == GRAB || m == FLURRY) && arms() < 2 || (m == SLASH || m == GUARD || m == SKEWER) && arms() < 1) {
			return false;
		}
		return m != BLOSSOM && m != MINES && m != SKEWER || onGround();
	}

	private static int waits(int m) {
		return switch (m) {
			case FLURRY, SKEWER -> 150;
			case BLOSSOM -> 220;
			case JAM, HIDE, COUNTER, MINES -> 320;
			case BOTS -> 400;
			case AIR -> 90;
			case NET, TIE, GRAB, HURL -> 160;
			default -> 0;
		};
	}

	// ================================================================ his robots

	private int droneLimit() {
		return mood() == ALLY ? 3 : Math.min(8, 2 + 2 * stage() + fighters - 1);
	}

	/** From the beginning, and again and again; more of them later on. */
	private void drones(ServerLevel level) {
		if (loaded() || action() == STAGE || action() == HOLD || action() == RISE) {
			return;
		}
		if (droneAt < 0) {
			droneAt = tickCount + 60;
		}
		if (tickCount >= droneAt) {
			send(level, mood() == ALLY ? 2 : 1 + stage() + (fighters - 1) / 2);
			droneAt = tickCount + (mood() == ALLY ? 260 : 220 - 40 * stage());
		}
	}

	/** Up to {@code n}, never more than his limit alive. */
	private void send(ServerLevel level, int n) {
		int alive = level.getEntitiesOfClass(SpiderBotEntity.class, getBoundingBox().inflate(80), b -> b.isAlive() && b.of(this)).size();
		n = Math.min(n, droneLimit() - alive);
		for (int i = 0; i < n; i++) {
			SpiderBotEntity.send(level, this, position().add(0, 1, 0), sent++, false);
		}
		if (n > 0) {
			sound(SoundEvents.SPIDER_AMBIENT, 1.4f, 1.6f);
			if (sent <= 8) {
				hint("bots");
			}
		}
	}

	private int sent;

	private void done(int pause) {
		setNoGravity(false);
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
		if (tickCount < openAgain) { // they have just had their chance: he is up again at once
			done(6);
			return;
		}
		openAgain = tickCount + ticks + 140;
		setNoGravity(false);
		entityData.set(VICTIM, -1);
		opened = 0;
		openFor = ticks;
		act(OPEN, false);
	}

	/** Starts a move at once (also the tests). */
	public void begin(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		struck.clear();
		setNoGravity(false);
		last = move;
		ready[move] = tickCount + waits(move);
		if (controls(move)) {
			controlAt = tickCount + (stage() == 3 ? 70 : 95);
		}
		webs = webbing(move) ? webs + 1 : 0;
		taken = 0;
		stuck = 0;
		// the whip in two of the arms instead of the hand; the shots as two fans
		act(move, move == WHIP && arms() >= 2 && random.nextBoolean() || move == SHOTS && stage() >= 2 && random.nextBoolean());
		entityData.set(VICTIM, t == null ? -1 : t.getId());
		switch (move) {
			case KICK -> {
				mark = t == null ? position() : t.position().add(onGround() ? Vec3.ZERO : t.getKnownMovement().scale(4));
				entityData.set(ANCHOR, mark.add(0, 1, 0).toVector3f());
				setNoGravity(true); // from a wall or out of a swing he stays up for the kick
				setDeltaMovement(getDeltaMovement().scale(0.2));
				sound(SoundEvents.COBWEB_PLACE, 1.2f, 1.3f);
				hint("kick");
			}
			case COUNTER -> hint("counter");
			case WHIP -> hint("whip");
			case HIDE -> {
				Vec3 about = t == null ? position() : t.position();
				WebPaths.Spot s = WebPaths.spot(level, this, about, 6, 14, false, random);
				swingTo(level, s != null ? s.at() : position().add(0, 7, 0), HIDE);
				wallAt = s == null ? null : s.wall();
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
				sound(SoundEvents.SHIELD_BLOCK, 1.4f, 0.7f);
				hint("guard");
			}
			case NET -> hint("net");
			case TIE -> hint("tie");
			case SWOOP -> {
				Vec3 over = t == null ? position().add(facing().scale(8)) : t.position();
				Vec3 h = WebPaths.hook(level, this, position(), over);
				entityData.set(ANCHOR, (h != null ? h : over.add(0, 0.2, 0)).toVector3f());
				setNoGravity(true);
				sound(SoundEvents.COBWEB_PLACE, 1.3f, 1.5f);
				hint("swoop");
			}
			case ZIP -> {
				setNoGravity(true);
				sound(SoundEvents.COBWEB_PLACE, 1.4f, 1.2f);
				hint("zip");
			}
			case AIR -> {
				setNoGravity(true);
				hint("air");
			}
			case SLAM -> {
				setNoGravity(true);
				sound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
			}
			case FLURRY -> {
				sound(SoundEvents.PISTON_EXTEND, 1.6f, 0.6f);
				hint("flurry");
			}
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

	// ================================================================ on his webs

	private void swingTo(ServerLevel level, Vec3 to, int next) {
		getNavigation().stop();
		from = position();
		mark = to;
		then = next;
		double d = from.distanceTo(to), pace = errand != null ? 1.5 : 1.25 + 0.15 * stage();
		swing = Mth.clamp((int) (d / pace), errand != null ? 7 : 11, 40);
		Vec3 b = errand != null ? null : WebPaths.bow(level, this, from, to, random), h = WebPaths.hook(level, this, from, to);
		bow = b != null ? b : from.lerp(to, 0.5).add(0, Math.max(4, d * 0.45), 0);
		entityData.set(ANCHOR, (h != null ? h : to.add(0, 0.1, 0)).toVector3f()); // a real place: over the way, else where he lands
		act(SWING, false);
		stuck = 0;
		noPhysics = ghost = b == null;
		setNoGravity(true);
		sound(SoundEvents.COBWEB_PLACE, 1.3f, 1.5f);
	}

	private void glide(Vec3 to) {
		setDeltaMovement(to.subtract(position()));
	}

	private void swing(ServerLevel level, LivingEntity t) {
		double u = Math.min(1, age / (double) swing);
		noPhysics = ghost;
		if (!ghost && age > 2 && position().distanceToSqr(WebPaths.on(from, bow, mark, WebPaths.pendulum(Math.min(1, (age - 1) / (double) swing)))) > 5 && ++stuck > 2) {
			noPhysics = ghost = true; // something moved into the way: on, whatever it is
		}
		glide(WebPaths.on(from, bow, mark, WebPaths.pendulum(u)));
		if (t != null && variant()) {
			turn(t.position(), 30);
			if ((age == swing / 3 || age == swing * 2 / 3) && hasLineOfSight(t) && distanceTo(t) < 40) {
				shoot(level, SuperiorWebEntity.SHOT, aim(t, 1.45), 1.45, 8);
			}
		} else {
			turn(mark, 30);
		}
		if (u < 1) {
			return;
		}
		if (position().distanceToSqr(mark) > 0.6) {
			if (age < swing + 4) {
				return; // the last bit
			}
			if (ghost) {
				setPos(mark);
			}
		}
		setDeltaMovement(Vec3.ZERO);
		if (then == HIDE || then == PERCH) {
			act(then, false);
			entityData.set(VICTIM, -1);
			entityData.set(ANCHOR, (wallAt != null ? wallAt : position()).toVector3f());
			creep = wallAt == null ? Vec3.ZERO : wallAt.subtract(position()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2 * (random.nextBoolean() ? 1 : -1)).scale(0.07).add(0, 0.05, 0);
			return;
		}
		setNoGravity(false);
		if (then != IDLE && t != null && harms(t)) {
			begin(level, then, t);
			moved = false;
			return;
		}
		DoomFx.forced(level, ParticleTypes.CLOUD, position(), 8, 0.5, 0.04);
		sound(SoundEvents.PLAYER_SMALL_FALL, 1.2f, 0.8f);
		done(Math.min(Math.max(rest, 0), 4));
	}

	/** Clinging to a wall, climbing on along it with his arms, or crouched on a roof; from there he comes down on them. */
	private void perch(ServerLevel level, LivingEntity t) {
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
		turn(t.position(), 30);
		if (wallAt != null && creep.lengthSqr() > 0 && age > 3) {
			Vec3 to = wallAt.add(creep), in = wallAt.subtract(position()).multiply(1, 0, 1).normalize().scale(0.3);
			if (WebPaths.fits(level, this, position().add(creep.scale(3))) && !WebPaths.sees(level, this, to.subtract(in), to.add(in))) {
				setDeltaMovement(creep);
				wallAt = to;
				entityData.set(ANCHOR, to.toVector3f());
			} else {
				creep = Vec3.ZERO;
			}
		}
		if (age >= perching) {
			setNoGravity(false);
			wallAt = null;
			boolean high = aloft(level, t);
			int[] of = high ? new int[] { ZIP, KICK, SWOOP, ZIP } : new int[] { SHOTS, BOMB, NET, TIE, YANK, KICK, SWOOP, ZIP };
			int m = of[random.nextInt(of.length)];
			for (int i = 0; i < 8 && !may(m); i++) {
				m = of[random.nextInt(of.length)];
			}
			moved = false;
			begin(level, may(m) ? m : SWOOP, t);
			if (m != KICK) {
				setNoGravity(true); // he stays where he is while he aims
			}
		}
	}

	/** On his web right through them and up on the other side. */
	private void swoop(ServerLevel level, LivingEntity t) {
		if (age < SWOOP_GO) {
			turn(t.position(), 40);
			setDeltaMovement(-facing().x * 0.08, onGround() || age < 5 ? 0.24 : 0.05, -facing().z * 0.08);
			return;
		}
		if (age == SWOOP_GO) {
			from = position();
			Vec3 v = t.getKnownMovement().scale(5), hit = t.position().add(v.length() > 4 ? v.normalize().scale(4) : v).add(0, t.onGround() ? 0.15 : 0, 0), dir = hit.subtract(from).multiply(1, 0, 1);
			dir = dir.lengthSqr() < 1e-3 ? facing() : dir.normalize();
			double d = hit.distanceTo(from), on = Mth.clamp(d * 0.6, 4, 11);
			for (int i = 0; i < 4; i++) { // as far on as there is room
				mark = hit.add(dir.scale(on)).add(0, 1.2 + on * 0.35, 0);
				if (WebPaths.sees(level, this, hit.add(0, 1, 0), mark.add(0, 1, 0)) && WebPaths.fits(level, this, mark)) {
					break;
				}
				on *= 0.5;
			}
			bow = hit.scale(2).subtract(from.add(mark).scale(0.5)); // the middle of the curve is where they are
			swing = Mth.clamp((int) (from.distanceTo(mark) / (1.35 + 0.15 * stage())), 7, 30);
			setNoGravity(true);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 1.3f);
		}
		double u = Math.min(1, (age - SWOOP_GO + 1) / (double) swing);
		glide(WebPaths.on(from, bow, mark, u));
		turn(mark, 40);
		for (LivingEntity e : victims(2.1)) {
			if (struck.add(e.getUUID()) && strike(e, 16)) {
				Vec3 f = facing();
				fling(e, new Vec3(f.x * 1.5, 0.5, f.z * 1.5));
				entityData.set(VICTIM, e.getId());
				sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.8f);
			}
		}
		if (u >= 1 || horizontalCollision && age > SWOOP_GO + 3) {
			setNoGravity(false);
			setDeltaMovement(getDeltaMovement().scale(0.3));
			done(2);
		}
	}

	/** A web into them, and along it, wherever they are. A shield, a wall between them or a good blow stops him. */
	private void zip(ServerLevel level, LivingEntity t) {
		turn(t.position(), 40);
		Vec3 to = t.position().add(0, t.getBbHeight() * 0.2, 0), way = to.subtract(position());
		if (age < ZIP_GO) {
			setDeltaMovement(getDeltaMovement().scale(0.4).add(0, onGround() && age == 4 ? 0.3 : 0, 0));
			return;
		}
		if (age == ZIP_GO) {
			if (way.length() > 52 || t.isBlocking() || !hasLineOfSight(t)) {
				sound(SoundEvents.COBWEB_BREAK, 1.2f, 1.2f);
				setNoGravity(false);
				done(4);
				return;
			}
			sound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.6f, 0.7f);
		}
		if (way.length() < 2.3) {
			boolean up = aloft(level, t);
			if (strike(t, 11)) {
				struck.add(t.getUUID());
				sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
			}
			if (up && ready[AIR] <= tickCount && t.isAlive() && harms(t)) {
				begin(level, AIR, t);
			} else {
				push(t, 0.9, 0.35);
				setNoGravity(false);
				setDeltaMovement(Vec3.ZERO);
				done(pause());
			}
			return;
		}
		double speed = Math.min(2.9, 1.3 + 0.2 * stage() + (age - ZIP_GO) * 0.07);
		setDeltaMovement(way.normalize().scale(Math.min(speed, way.length() - 1.2)));
		stuck = horizontalCollision ? stuck + 1 : 0;
		if (age >= ZIP_END || stuck > 3) {
			setNoGravity(false);
			setDeltaMovement(getDeltaMovement().scale(0.4));
			done(2);
		}
	}

	/** Three blows in the air, close to them all the time; then he throws them down. */
	private void air(ServerLevel level, LivingEntity t) {
		Vec3 off = position().subtract(t.position()).multiply(1, 0, 1), to = t.position().add((off.lengthSqr() < 1e-3 ? facing().scale(-1) : off.normalize()).scale(1.5)), way = to.subtract(position());
		if (way.length() > 9 || t.onGround()) { // they got away
			setNoGravity(false);
			done(3);
			return;
		}
		setDeltaMovement(way.length() > 2.2 ? way.normalize().scale(2.2) : way);
		turn(t.position(), 60);
		for (int i = 0; i < 3; i++) {
			if (age == HITS_UP[i] && distanceTo(t) < 3.4) {
				sound(i == 1 ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_STRONG, 1.2f, 0.9f + i * 0.1f);
				if (t.isBlocking() && i < 2) {
					strike(t, 4);
					continue;
				}
				t.invulnerableTime = 0;
				if (strike(t, i == 2 ? 11 : 8)) {
					fling(t, new Vec3(0, i == 2 ? 0.55 : 0.12, 0));
				}
			}
		}
		if (age >= AIR_END) {
			if (distanceTo(t) < 4) {
				begin(level, SLAM, t);
			} else {
				setNoGravity(false);
				done(3);
			}
		}
	}

	/** On his web round and down: it hurts when they hit the ground, not if they catch themselves before that. */
	private void slam(ServerLevel level, LivingEntity t) {
		setDeltaMovement(getDeltaMovement().scale(0.5));
		if (age < SLAM_AT) {
			turn(t.position(), 40);
			if (distanceTo(t) > 9) {
				setNoGravity(false);
				done(3);
			}
			return;
		}
		if (age == SLAM_AT && !t.isBlocking()) {
			Vec3 f = facing();
			if (strike(t, 6)) {
				grounds(t);
				fling(t, new Vec3(f.x * 0.5, -2.6, f.z * 0.5));
				slammed = t.getUUID();
				slamTill = tickCount + 40;
			}
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
		}
		if (age >= SLAM_AT + 7) {
			setNoGravity(false);
			done(2);
			moved = false;
		}
	}

	/** Whoever flies by a power doesn't for a moment; they can take off again at once. */
	private static void grounds(LivingEntity e) {
		e.stopRiding();
		if (e instanceof ServerPlayer p) {
			if (p.getAbilities().flying) {
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
			}
			if (p.isFallFlying()) {
				p.stopFallFlying();
			}
		}
	}

	private static void fling(LivingEntity e, Vec3 v) {
		if (!(e instanceof Player) && e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1) {
			return;
		}
		e.setDeltaMovement(v);
		e.hurtMarked = true;
	}

	/** Whom he threw down, until they are down. */
	private void falling(ServerLevel level) {
		if (slammed == null) {
			return;
		}
		if (!(level.getEntity(slammed) instanceof LivingEntity e) || !e.isAlive() || tickCount > slamTill || e instanceof Player p && p.getAbilities().flying) {
			slammed = null;
			return;
		}
		e.resetFallDistance(); // the blow is his, not the height
		if (slamTill - tickCount < 38 && (e.onGround() || e.horizontalCollision)) {
			slammed = null;
			e.invulnerableTime = 0;
			if (harms(e)) {
				strike(e, 14);
			}
			DoomFx.shake(level, e.position(), 0.6f, 12, 24);
			DoomFx.sound(level, e.position(), SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
			var under = level.getBlockState(e.blockPosition().below());
			if (!under.isAir()) {
				DoomFx.forced(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), e.position().add(0, 0.2, 0), 40, 0.8, 0.2);
			}
		}
	}

	/** All arms at once, step by step after them; out of reach or behind him nothing happens. */
	private void flurry(ServerLevel level, LivingEntity t) {
		turn(t.position(), age < FLURRY_FROM ? 12 : 5);
		if (age >= FLURRY_FROM && age <= FLURRY_TO) {
			Vec3 f = facing();
			if (distanceTo(t) > 2.4) {
				setDeltaMovement(f.x * 0.2, getDeltaMovement().y, f.z * 0.2);
			}
			if ((age - FLURRY_FROM) % 4 == 0) {
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.1f + random.nextFloat() * 0.3f);
				for (LivingEntity e : victims(FLURRY_REACH)) {
					if (before(e, 0.55)) {
						e.invulnerableTime = 0;
						strike(e, 2 + arms());
					}
				}
			}
		}
		if (age == FLURRY_LAST) {
			sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
			for (LivingEntity e : victims(FLURRY_REACH + 0.4)) {
				if (before(e, 0.5)) {
					e.invulnerableTime = 0;
					if (strike(e, 16)) {
						push(e, 1.8, 0.5);
					}
				}
			}
		}
		if (age >= FLURRY_END) {
			open(26);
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
				if (struck.add(e.getUUID()) && strike(e, 18)) {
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
						if (strike(e, i == 2 ? 13 : 8)) {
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
				boolean up = aloft(level, t);
				if (up) {
					grounds(t);
				}
				fling(t, new Vec3(d.x * 0.24, up ? d.y * 0.24 : 0.28 + Math.max(0, d.y) * 0.1, d.z * 0.24));
				strike(t, 6);
				struck.add(t.getUUID());
				sound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
			} else {
				sound(SoundEvents.COBWEB_BREAK, 1, 1.2f);
			}
		}
		if (age >= YANK_AT + 9) {
			if (!struck.isEmpty() && distanceTo(t) < 4.5) {
				begin(level, aloft(level, t) && ready[AIR] <= tickCount ? AIR : arms() > 0 ? SLASH : STRIKE, t);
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
			strike(p, 14);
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
				strike(p, 14);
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
						if (strike(e, 5 + arms()) && mood() == FOE && e instanceof ServerPlayer p && !p.isBlocking()) {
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
						strike(e, 18);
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
			strike(p, 7);
			sound(SoundEvents.TRIDENT_HIT, 0.9f, 1.2f);
			if (held == null) {
				return; // that was the end of it
			}
		}
		if (age >= HOLD_TIME) {
			free(level);
			strike(p, 11);
			Vec3 f = facing();
			p.setDeltaMovement(f.x * 1.7, 0.6, f.z * 1.7);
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
			fall(level, damageSources().explosion(null, null), 60);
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
			openAgain = 0;
			open(40);
		}
		Vec3 where = (source.getDirectEntity() == null ? by : source.getDirectEntity()).position();
		if (action() == COUNTER && age >= COUNTER_FROM && age <= COUNTER_TO) {
			counters(level, by, source);
			return false;
		}
		if (action() == GUARD && front(where)) {
			sound(SoundEvents.SHIELD_BLOCK, 1, 1.2f);
			if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile q) {
				q.discard();
			}
			return false;
		}
		String kind = kind(source);
		boolean two = tickCount - lastAt < 25 && !by.getUUID().equals(lastBy) && across(where, lastFrom), wide = source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() == null, busy = action() != IDLE && action() != DODGE && action() != HIDE && action() != SWING && action() != PERCH,
				known = stage() >= 2 && kind.equals(learns) && seen >= SCANNED;
		lastBy = by.getUUID();
		lastFrom = where;
		lastAt = tickCount;
		boolean open = action() == OPEN, enough = !open && heat >= BURST * crowdFactor();
		if (enough || !open && !two && !wide && (!busy || known && random.nextBoolean())) {
			sinceHit = 0;
			if (action() == DODGE && age < 6 || tickCount - steppedAt < 8) {
				return false; // still the same step
			}
			steppedAt = tickCount;
			if (enough && busy) { // in the middle of a blow he only twists out of it
				sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 1.8f);
				return false;
			}
			if (++dodged > DODGES + (known ? 2 : 0)) {
				dodged = 0;
				say("open");
				openAgain = 0; // four times past him: that always counts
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
		float most = open ? 48 : 26, share = Math.min(open ? amount * 1.4f : amount, most);
		if (open) {
			opened += share;
		} else {
			heat += share;
			taken += share;
		}
		boolean hit = fall(level, source, share);
		if (hit && mood() == FOE && isAlive()) {
			if (action() == OPEN && opened >= OPENING * crowdFactor()) { // that is enough: up, and away
				done(0);
				if (getTarget() != null && !changesPlace(level, getTarget(), aloft(level, getTarget()))) {
					moved = false;
				}
			} else if ((action() == AIR || action() == ZIP || action() == SLAM) && taken >= 30) { // struck off them
				open(26);
			}
		}
		return hit;
	}

	/** More of them do more to him, but not twice as much. */
	private float crowdFactor() {
		return 1 + 0.5f * (fighters - 1);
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
			openAgain = 0;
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
		if (busy || action() == SWING) {
			return;
		}
		setNoGravity(false);
		wallAt = null;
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
			strike(e, 15);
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
		level.getEntitiesOfClass(SpiderBotEntity.class, box, b -> b.of(this)).forEach(Entity::discard);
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
	public boolean onClimbable() {
		return false; // on his webs a ladder would only hold him up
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
