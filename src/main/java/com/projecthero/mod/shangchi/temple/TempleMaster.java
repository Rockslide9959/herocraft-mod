package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.item.TenRingsItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the <b>Temple Master</b>, who keeps the Ten Rings. He waits in the middle of his courtyard. Right-click: he tells the
 * rules; again: the fight. He only takes on who already has the kung fu ({@link ShangChi#hasPower}). Beaten, he gives the rings to the one
 * who asked for the fight and rests for {@link #REST} ticks.
 *
 * <p>Five phases (the user's design), a fifth of his health each ({@link #PHASE}, begun at {@link #since}):
 * <ol><li>the temple's court, his kung fu, the whip and the ring shield;
 * <li>the rings lift ten pillars out of the ground: he lets them fall on you, throws pieces of them and shoots from their tops;
 * <li>one punch, and everyone is in a clearing among mountains ({@link MasterArena}): wheels of energy, rings of light that run along the ground, and
 * the dragon, from which only a stone saves you;
 * <li>the earth itself, seven pieces of it in the sky, each carried by an energy ring. Energy rings at their edges throw you from one to the next. They
 * break as he is hurt, and he breaks them himself;
 * <li>the last piece, with a storm round it.</ol>
 * From the third phase on it is another entity that fights, in the other world: this one is {@link #AWAY} and waits for how it ends ({@link #other}).
 * Everything is announced before it hurts ({@link #court}: what the client draws), and where things are is worked out from the game time alone, the
 * same on both sides. {@link MasterScenes} is where the cutscenes between the phases go.
 */
public class TempleMaster extends KungFuFoe {
	/** 250 for each phase (user, 2026-12-27). More than vanilla's 1024: {@link com.projecthero.mod.titan.TitanHealthCap}. */
	public static final double HEALTH = 1250, COURT = 15.5;
	/** One blow takes at most this much off him. */
	public static final float MOST = 20f;
	public static final int REST = 24000, PHASES = 5;
	private static final float[] COMBO = { 7, 8, 9, 14 };
	private static final float PALM = 16, LEAP = 12, THROWN = 10, SHOT = 7, WHIP = 11, WHEEL = 11, WALL = 6, SWEEP = 8, BOLT = 12, DRAGON = 24,
			TOPPLE = 16, ROCK = 13, WAVE = 10, FALL = 4;
	public static final int SHOT_FLY = 8, SHOT_BACK = 9;
	public static final double SHOT_RANGE = 15;
	/** Ticks: between two phases; a lane or a mark is shown before it is struck; a wheel's way; a hop. */
	public static final int CHANGE_TICKS = 64, LANE_WARN = 26, LANE_ROLL = 34, MARK_WARN = 24, HOP = 14, HOP_WARN = 10, WHIP_WARN = 14;
	public static final double LANE = 30, WHEEL_R = 1.15, WHIP_REACH = 6.8;
	/** Phase 2: the pillars, one for each ring: how many, how far out, how high at most. */
	public static final int PILLARS = 10, TALL = 14, TOPPLE_WARN = 30, TOPPLE_FALL = 12;
	public static final double PILLAR_R = 11;
	/** A piece of stone is lifted, then flies. A wave of light along the ground. A piece of the earth breaks. */
	public static final int ROCK_LIFT = 12, ROCK_FLY = 16, WAVE_TICKS = 34, SMASH_WARN = 50, VICTORY = 124;
	public static final double WAVE_SPEED = 0.42;
	/** Phase 3: rising, gathering, and the dragon out of his hands. */
	public static final int UP = 14, GATHER = 34, AIMED = 84, FLIES = AIMED + 22, DOWN = FLIES + 34;
	public static final double HIGH = 5.5;

	private static final EntityDataAccessor<Boolean> GAVE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<BlockPos> PEDESTAL = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<BlockPos> MIDDLE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ALIVE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	/** What is about to happen: "Lanes", "Marks", "Falls" and "Rises" (pillars), "Rocks", "Waves", "Smash" ({@code T} game time, {@code X Y Z}, {@code U V W}
	 * the way or a size, {@code I} which), "Dragon". */
	private static final EntityDataAccessor<CompoundTag> OMENS = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.COMPOUND_TAG);

	private enum Act {
		NONE, COMBO, PALM, LEAP, COUNTER, SHOTS, WHIP, CHANGE, DRAGON, SPENT, TOPPLE, HURL, PERCH, QUAKE, SMASH, VICTORY
	}

	/** Everyone who is in a fight: for what the client draws. A list for each side: an entity and its copy on the client are equal (the same id). */
	private static final Set<TempleMaster> HERE = ConcurrentHashMap.newKeySet(), CLIENT = ConcurrentHashMap.newKeySet();

	private final Map<UUID, Long> told = new HashMap<>();
	private final Map<UUID, Integer> burnt = new HashMap<>(), onPad = new HashMap<>();
	private final Set<BlockPos> changed = new HashSet<>();
	private Act act = Act.NONE, before = Act.NONE;
	private int actTick, step, stepAt, pause, counterCd, leapCd, palmCd, shotCd, whipCd, laneCd, dragonCd, toppleCd, hurlCd, perchCd, quakeCd, smashCd, hopTicks = HOP;
	/** Phase 2: how high each pillar stands now, and when it may grow (again). */
	private final int[] pillars = new int[PILLARS];
	private final long[] growsAt = new long[PILLARS];
	private int perch = -1;
	/** He is the one in the other world; the one at home (or the other way round); their place there. Never saved. */
	private boolean realm, won, gone;
	private TempleMaster other;
	/** The cutscene that plays now, or null; never saved. */
	private MasterScenes.Show show;
	/** The change goes on from here (ticks of {@link #actTick}). */
	private int wait;
	/** The cutscene of this change was shown (so what it shows is done at once); the next one is left out; which way the court lies. */
	private boolean seen, quick;
	private float turned;
	private int slot = -1;
	private boolean wind, strikes;
	private Vec3 line = Vec3.ZERO, hopFrom = Vec3.ZERO, hopTo = Vec3.ZERO;
	/** Client: when he took the rings, and whatever the renderer keeps of them. */
	public double ringsSeen = -1;
	public Object rings;

	public TempleMaster(EntityType<? extends TempleMaster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED);
	}

	public static void clearSessionState() {
		HERE.clear();
		CLIENT.clear();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 6)
				.add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.SAFE_FALL_DISTANCE, 1000);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(GAVE, false).define(AIM, new Vector3f()).define(PEDESTAL, BlockPos.ZERO).define(MIDDLE, BlockPos.ZERO).define(PHASE, 0).define(SINCE, 0)
				.define(OMENS, new CompoundTag()).define(ALIVE, 0);
	}

	@Override
	protected String who() {
		return "temple_master";
	}

	@Override
	protected float most() {
		return MOST;
	}

	@Override
	protected boolean busy() {
		return act != Act.NONE;
	}

	/** The change between two phases, and the end: nobody is hurt. */
	@Override
	public boolean scene() {
		return act == Act.CHANGE || act == Act.VICTORY;
	}

	MasterScenes.Show show() {
		return show;
	}

	/** Where a cutscene leaves him, looking at them. */
	void placeFor(Vec3 at, Vec3 look) {
		noPhysics = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		float yaw = (float) Math.toDegrees(Mth.atan2(at.x - look.x, look.z - at.z));
		moveTo(at.x, at.y, at.z, yaw, 0);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	/** True while the cutscene plays. */
	private boolean playing() {
		if (show == null) {
			return false;
		}
		List<ServerPlayer> all = present();
		MasterScenes.hold(show, all);
		if (!show.skipped && actTick < show.ticks) {
			return true;
		}
		MasterScenes.over(show, all);
		turned = show.turn;
		wait = actTick;
		return false;
	}

	// ================================================================ what the client reads

	/** 0 = no fight, 1..{@link #PHASES}. */
	public int phase() {
		return entityData.get(PHASE);
	}

	/** The rings are his (else on their pedestal). */
	public boolean ringed() {
		return phase() > 0 && !isInvisible();
	}

	/** Nobody to be seen: he fights elsewhere, or is gone until he has rested. */
	public boolean hidden() {
		return mode() == AWAY || mode() == RESTING;
	}

	/** Which pieces of the earth are still up (a bit each, {@link MasterArena}). */
	public int alive() {
		return entityData.get(ALIVE);
	}

	/** Who is fighting now: himself, or the one in the other world. */
	public TempleMaster fighting() {
		return mode() == AWAY && other != null ? other : this;
	}

	/** Game ticks since this phase began. */
	public double since(double now) {
		return now - entityData.get(SINCE);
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

	public CompoundTag court() {
		return entityData.get(OMENS);
	}

	/** The middle of the court, on the floor. */
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(entityData.get(MIDDLE));
	}

	/** The client's. */
	public static Set<TempleMaster> courts() {
		return CLIENT;
	}

	private static Set<TempleMaster> courts(Level level) {
		return level.isClientSide() ? CLIENT : HERE;
	}

	// ================================================================ where things are, by the game time (both sides)

	private static double ease(double k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	/** Phase 2: the middle of pillar {@code i}'s foot, and how high it stands when it is whole. */
	public Vec3 pillar(int i) {
		double a = Math.toRadians(18 + 36 * i);
		Vec3 m = middle();
		return new Vec3(Mth.floor(m.x + Math.cos(a) * PILLAR_R) + 0.5, m.y, Mth.floor(m.z + Math.sin(a) * PILLAR_R) + 0.5);
	}

	public static int tall(int i) {
		return 9 + (i * 7 + 3) % 6;
	}

	/** Where a thrown stone is, {@code t} ticks after it was taken: up, then over in an arc. */
	public static Vec3 rock(CompoundTag tag, double t) {
		Vec3 from = at(tag), to = from.add(way(tag));
		if (t < ROCK_LIFT) {
			return from.add(0, 2.4 * ease(t / ROCK_LIFT), 0);
		}
		double k = Mth.clamp((t - ROCK_LIFT) / ROCK_FLY, 0, 1);
		return from.add(0, 2.4, 0).lerp(to, k).add(0, Math.sin(k * Math.PI) * 2.2, 0);
	}

	/** Phase 5: how wide the storm is. */
	public double storm(double now) {
		double t = since(now) - CHANGE_TICKS;
		return t < 0 ? 13 : 9.6 + 3.2 * Math.cos(t * Mth.TWO_PI / 420);
	}

	/** Phase 5: the ground's lightning arms, 0 = none, up to 0.3 = only a warning, 1 = they burn. */
	public float arms(double now) {
		double t = since(now) - CHANGE_TICKS;
		if (t < 0) {
			return 0;
		}
		t %= 460;
		return t < 30 ? 0.25f : t < 230 ? 1 : 0;
	}

	public double armsAngle(double now) {
		return since(now) * 0.031;
	}

	@Override
	public void tick() {
		super.tick();
		if (gone) {
			discard();
			return;
		}
		if (phase() > 0 && !isRemoved()) {
			courts(level()).add(this);
		} else {
			courts(level()).remove(this);
		}
	}

	@Override
	public void onClientRemoval() {
		courts(level()).remove(this);
		super.onClientRemoval();
	}

	@Override
	public void remove(RemovalReason reason) {
		courts(level()).remove(this);
		super.remove(reason);
	}

	// ================================================================ his place

	public void settle(BlockPos home, float yaw, BlockPos gate, BlockPos pedestal) {
		settle(home, yaw, gate);
		entityData.set(PEDESTAL, pedestal.immutable());
	}

	/** In the courtyard: within {@link #COURT} blocks of its middle, and not far above it. In the other world the arena itself keeps them in. */
	@Override
	public boolean inCourt(Vec3 at) {
		Vec3 m = Vec3.atBottomCenterOf(home());
		if (realm) {
			return at.subtract(m).horizontalDistance() < 52 && at.y > m.y - 45 && at.y < m.y + 45;
		}
		return Math.abs(at.x - m.x) <= COURT && Math.abs(at.z - m.z) <= COURT + 4 && at.y > m.y - 6 && at.y < m.y + (phase() == 2 ? 20 : 14);
	}

	@Override
	public boolean shouldBeSaved() {
		return !realm && super.shouldBeSaved();
	}

	@Override
	public boolean isPickable() {
		return !hidden() && !isInvisible() && super.isPickable();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putLong("Pedestal", pedestal().asLong());
		tag.putBoolean("Gave", gave());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		var most = getAttribute(Attributes.MAX_HEALTH);
		if (most != null && most.getBaseValue() != HEALTH) { // saved when he had 600
			most.setBaseValue(HEALTH);
			setHealth(getMaxHealth());
		}
		entityData.set(PEDESTAL, BlockPos.of(tag.getLong("Pedestal")));
		entityData.set(GAVE, tag.getBoolean("Gave"));
	}

	// ================================================================ asking for it

	/** Right-click: the rules the first time, the fight the second. Public for the tests. */
	@Override
	public void talk(ServerPlayer p) {
		long now = level().getGameTime();
		if (fighters.contains(p.getUUID())) {
			return;
		}
		if (mode() == AWAY || realm) {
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
		if (!ShangChi.hasPower(p)) {
			say(p, "learn");
			return;
		}
		Long at = told.get(p.getUUID());
		if (at == null || now - at > 1200) {
			told.put(p.getUUID(), now);
			say(p, mode() == FIGHTING ? "join" : "greet");
			rules(p, 4);
			say(p, "again");
			return;
		}
		if (now - at >= 10) { // (not the same click held down)
			enter(p);
		}
	}

	@Override
	protected void begins(ServerPlayer p) {
		entityData.set(MIDDLE, home());
		act = before = Act.NONE;
		counterCd = 200;
		leapCd = 60;
		palmCd = 100;
		whipCd = 40;
		shotCd = 60;
		laneCd = 120;
		change(1);
	}

	@Override
	protected void ends() {
		restore();
		act = Act.NONE;
		show = null;
		noPhysics = false;
		burnt.clear();
		onPad.clear();
		perch = -1;
		java.util.Arrays.fill(pillars, 0);
		java.util.Arrays.fill(growsAt, 0);
		entityData.set(PHASE, 0);
		entityData.set(OMENS, new CompoundTag());
		entityData.set(ALIVE, 0);
		courts(level()).remove(this);
		if (slot >= 0) {
			MasterArena.free(slot);
			slot = -1;
		}
		if (realm) {
			gone = true;
			if (other != null) {
				other.back(won);
				other = null;
			}
		}
	}

	/** The fight elsewhere is over. */
	private void back(boolean beaten) {
		other = null;
		if (mode() == AWAY) {
			stand(beaten ? RESTING : WAITING, beaten ? REST : 0);
			entityData.set(GAVE, beaten);
		}
	}

	@Override
	protected void idle() {
		if (mode() == AWAY) {
			if (tickCount % 20 == 0) {
				MasterArena.holdHome((ServerLevel) level(), blockPosition());
			}
			if (other == null || other.isRemoved()) {
				back(false);
			}
			return;
		}
		if (mode() != RESTING) {
			super.idle();
		}
	}

	/** Out of it: from the other world to the temple's gate. (Whoever logged out there is sent home when they come back.) */
	@Override
	public void leave(UUID id, ServerPlayer p, String key) {
		boolean was = fighters().contains(id);
		super.leave(id, p, key);
		if (was && show != null && p != null && p.connection != null && p.connection.isAcceptingMessages()) {
			MasterScenes.stop(p);
		}
		if (was && realm && p != null && p.connection != null && p.connection.isAcceptingMessages()) {
			MasterArena.sendHome(p);
		}
	}

	@Override
	public void fall(ServerPlayer p) {
		if (realm) {
			mend(p);
			leave(p.getUUID(), p, "fell");
		} else {
			super.fall(p);
		}
	}

	@Override
	protected void rested() {
		entityData.set(GAVE, false);
	}

	/** Beaten. */
	@Override
	protected void concede() {
		List<ServerPlayer> all = present();
		List<ServerPlayer> get = all.stream().filter(p -> !ShangChi.hasRings(p) && !p.getInventory().contains(new ItemStack(TenRingsItem.TEN_RINGS))).toList(); // everyone who fought
		for (ServerPlayer p : all) {
			p.giveExperiencePoints(200);
		}
		won = true;
		begin(Act.VICTORY);
		entityData.set(OMENS, new CompoundTag());
		noPhysics = false;
		setNoGravity(false);
		Vec3 m = middle();
		teleportTo(m.x, m.y, m.z);
		show = realm ? MasterScenes.begin(this, MasterScenes.VICTORY, all, false) : null;
		if (show == null) {
			sound(SoundEvents.BELL_BLOCK, 1.6f, 0.8f);
		}
		for (ServerPlayer p : all) {
			say(p, get.contains(p) ? "give" : "spar");
		}
		for (ServerPlayer p : get) {
			ItemStack rings = new ItemStack(TenRingsItem.TEN_RINGS);
			if (!p.getInventory().add(rings)) {
				net.minecraft.world.entity.item.ItemEntity drop;
				if (realm && other != null) { // no room: they wait at the gate, where everyone comes back to
					Vec3 g = Vec3.atBottomCenterOf(other.gate());
					drop = new net.minecraft.world.entity.item.ItemEntity(other.level(), g.x, g.y + 0.2, g.z, rings);
					drop.setUnlimitedLifetime();
					other.level().addFreshEntity(drop);
				} else {
					drop = p.drop(rings, false);
				}
				if (drop != null) {
					drop.setNoPickUpDelay();
					drop.setTarget(p.getUUID());
				}
			}
			if (show == null) {
				level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, getSoundSource(), 0.8f, 1f);
			}
		}
	}

	/** Beaten: he kneels, bows, and goes up in light. Then everyone is back at the gate. */
	private void victory() {
		ServerLevel l = (ServerLevel) level();
		if (playing()) {
			return;
		}
		if (show != null) {
			show = null;
			actTick = VICTORY;
		}
		if (actTick == 0) {
			play(ShangAnim.KNEEL);
		} else if (actTick == 40) {
			play(ShangAnim.BOW);
		} else if (actTick > 70 && actTick < 100) {
			l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.07 * (actTick - 70), getZ(), 6, 0.3, 0.1, 0.3, 0.03);
			l.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 1.4, getZ(), 4, 0.5, 0.7, 0.5, 0.02);
			if (actTick == 88) {
				setInvisible(true);
				sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6f, 0.6f);
			}
		} else if (actTick >= VICTORY) {
			List<ServerPlayer> all = present();
			boolean there = realm;
			stand(there ? WAITING : RESTING, there ? 0 : REST);
			setInvisible(false);
			if (there) {
				all.forEach(MasterArena::sendHome);
			} else {
				entityData.set(GAVE, true);
			}
		}
	}

	// ================================================================ being hit

	@Override
	protected float meet(ServerPlayer from, float amount, boolean thrown) {
		if (act == Act.VICTORY) {
			return 0;
		}
		if (act == Act.CHANGE || act == Act.DRAGON || act == Act.SMASH) {
			sound(SoundEvents.AMETHYST_BLOCK_HIT, 1, 0.7f); // the rings are round him
			return 0;
		}
		if (act == Act.COUNTER && actTick >= 6) {
			if (thrown) {
				sound(SoundEvents.SHIELD_BLOCK, 1, 1.5f);
			} else {
				counter(from);
			}
			return 0;
		}
		return super.meet(from, amount, thrown);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		int p = phase();
		if (hit && mode() == FIGHTING && p > 0 && p < PHASES) {
			float floor = getMaxHealth() * (PHASES - p) / PHASES;
			if (getHealth() <= floor) { // every phase is seen, whoever hits him
				setHealth(floor);
				change(p + 1);
			}
		}
		return hit;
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

	// ================================================================ the court

	/** The next phase: he goes back to the middle, everyone gets their breath back, and the rings make another place of it. */
	private void change(int to) {
		done(0);
		begin(Act.CHANGE);
		show = null;
		step = to;
		perch = -1;
		entityData.set(OMENS, new CompoundTag());
	}

	/** For the tests and the film: straight on to that phase. */
	public void skipTo(int phase) {
		setHealth(getMaxHealth() * (PHASES + 1 - phase) / PHASES);
		if (phase > 3 && !realm) {
			handOver();
			other.skipTo(phase);
			return;
		}
		if (phase > 3 && phase() < 3) {
			entityData.set(PHASE, 3);
		}
		if (phase == 5 && phase() < 4) {
			toTheSky();
		}
		change(phase);
	}

	private void changing() {
		if (step == 3 && !realm) {
			punch();
			return;
		}
		if (actTick == 0) {
			seen = false;
			if (step == 3 && quick) { // (they have skipped the first half of it)
				quick = false;
				wait = 0;
				seen = true;
				placeFor(middle().add(0.3, 0, MasterArena.cliff() + 13), middle().add(0, 0, MasterArena.cliff()));
			} else {
				show = MasterScenes.begin(this, step, present(), step == 3);
				seen = show != null;
				if (seen) {
					restore();
				} else {
					hop(home().getBottomCenter(), false);
					wait = hopTicks;
				}
			}
		}
		if (playing()) {
			return;
		}
		show = null;
		if (actTick < wait) {
			hopping();
			return;
		}
		int t = actTick - wait;
		if (t == 0) {
			if (!seen) {
				land();
			}
			restore();
			if (step != 4) {
				entityData.set(PHASE, step);
				entityData.set(SINCE, (int) level().getGameTime());
			}
			play(step == 2 || step == 4 ? ShangAnim.STOMP : ShangAnim.CALL);
			sound(SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.1f + 0.1f * step);
			for (ServerPlayer p : present()) {
				say(p, "phase" + step);
				if (step > 1) {
					p.heal(p.getMaxHealth() * 0.35f);
				}
			}
			if (step == 2) {
				slot = MasterArena.take(MasterArena.level(getServer()), getUUID());
				java.util.Arrays.fill(growsAt, level().getGameTime() + 10);
				toppleCd = 50;
				hurlCd = 110;
				perchCd = 200;
				if (seen) { // they have watched them grow: they stand, and he is on one
					perch = 0;
					Vec3 on = middle().add(new Vec3(3.4, 0, 10.5).yRot(turned));
					for (int i = 0; i < PILLARS; i++) {
						while (grow(i, true)) {
							perch = pillar(i).distanceToSqr(on) < pillar(perch).distanceToSqr(on) ? i : perch;
						}
					}
					Vec3 top = pillar(perch);
					placeFor(top.add(0, tall(perch), 0), present().isEmpty() ? middle() : present().getFirst().position());
				} else {
					for (int i = 0; i < PILLARS; i++) {
						omen("Rises", pillar(i), new Vec3(0, tall(i), 0));
					}
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f);
				}
			} else if (step == 3) {
				laneCd = 60;
				dragonCd = 260;
				quakeCd = 90;
			}
		}
		if (step == 4) {
			if (t == (seen ? 0 : 30)) {
				toTheSky();
				entityData.set(SINCE, (int) level().getGameTime());
				hurlCd = 80;
				smashCd = 260;
			}
		} else if (step == 5) {
			quakeCd = 80;
			if (seen && t == 0) {
				for (int i = 1; i < MasterArena.COUNT; i++) {
					if ((alive() >> i & 1) != 0) {
						MasterArena.remove((ServerLevel) level(), slot, i);
					}
				}
				entityData.set(ALIVE, 1);
			} else if (t % 7 == 5) {
				for (int i = 1; i < MasterArena.COUNT; i++) {
					if ((alive() >> i & 1) != 0) {
						drop(i);
						break;
					}
				}
			}
			for (ServerPlayer p : present()) {
				if (MasterArena.pieceAt(middle(), 1, p.position(), 0) != 0 && MasterArena.pieceAt(middle(), alive(), p.position(), 0) < 0 || t == 2 && MasterArena.pieceAt(middle(), 1, p.position(), 0) != 0) {
					rescue(p, 1);
				}
			}
		}
		if (!seen && t % 14 == 13 && t < 50) {
			play(ShangAnim.CALL);
		}
		if (t >= (seen ? step == 5 ? 30 : 16 : CHANGE_TICKS + (step == 4 ? 20 : 0))) {
			for (int i = 1; step == 5 && i < MasterArena.COUNT; i++) {
				if ((alive() >> i & 1) != 0) {
					drop(i);
				}
			}
			done(10);
			leapCd = Math.min(leapCd, 60);
			if (seen && step == 2) {
				perch = -1;
				begin(Act.LEAP);
				actTick = -1;
			}
		}
	}

	/** The end of phase 2: blow after blow, and one that throws them into the next place. */
	private void punch() {
		List<ServerPlayer> all = present();
		if (actTick == 0) {
			restore();
			show = MasterScenes.begin(this, 3, all, false);
			if (show != null) {
				show.ticks = MasterScenes.SKY;
			} else {
				play(ShangAnim.FIST_4);
				sound(SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.4f);
			}
		}
		if (show != null) {
			MasterScenes.hold(show, all);
			if (show.skipped || actTick >= show.ticks) {
				quick = show.skipped;
				handOver();
			}
			return;
		}
		if (actTick == 6) {
			for (ServerPlayer p : all) {
				Vec3 f = flat(p);
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 50, 0, false, false));
				throwBy(p, f.scale(1.5), 1.0);
			}
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.8f);
		}
		if (actTick >= 20) {
			handOver();
		}
	}

	/** Everyone into the other world, where another one of him goes on. */
	private void handOver() {
		ServerLevel l = MasterArena.level(getServer());
		if (slot < 0) {
			slot = MasterArena.take(l, getUUID());
		}
		MasterArena.finish(slot);
		TempleMaster d = RingTempleWorldgen.MASTER.create(l);
		BlockPos c = MasterArena.clearing(l, slot);
		d.realm = true;
		d.slot = slot;
		d.other = this;
		d.settle(c, 0, gate(), BlockPos.ZERO);
		d.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
		l.addFreshEntity(d);
		List<ServerPlayer> all = present();
		UUID who = starter;
		float health = getHealth();
		slot = -1; // (his now)
		stand(AWAY, 0);
		other = d;
		Vec3 out = Vec3.atBottomCenterOf(gate());
		for (int i = 0; i < all.size(); i++) {
			MasterArena.sendIn(all.get(i), l, Vec3.atBottomCenterOf(c).add((i - (all.size() - 1) / 2.0) * 2.5, 0, -16), 0, level(), out);
		}
		d.takeOver(all, who, health);
		d.entityData.set(MIDDLE, c);
		d.counterCd = 200;
		d.change(3);
		d.quick = quick;
		quick = false;
		show = null;
	}

	/** Up onto the pieces of the earth. */
	private void toTheSky() {
		ServerLevel l = (ServerLevel) level();
		restore();
		MasterArena.finish(slot);
		BlockPos c = MasterArena.sky(l, slot);
		settle(c, 0, gate(), BlockPos.ZERO);
		entityData.set(MIDDLE, c);
		entityData.set(ALIVE, MasterArena.ALL);
		entityData.set(PHASE, 4);
		entityData.set(OMENS, new CompoundTag());
		Vec3 m = middle();
		teleportTo(m.x, m.y, m.z);
		List<ServerPlayer> all = present();
		for (int i = 0; i < all.size(); i++) {
			double a = -Math.PI / 2 + (i - (all.size() - 1) / 2.0) * 0.5, side = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 2.0;
			ServerPlayer p = all.get(i);
			if (seen) { // as the cutscene left them
				p.teleportTo(l, m.x + 1.2 + side, m.y, m.z + 9.2, 180, 0);
			} else {
				p.teleportTo(l, m.x + Math.cos(a) * 7, m.y, m.z + Math.sin(a) * 7, 0, 0);
			}
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			p.resetFallDistance();
		}
	}

	/** One layer more of pillar {@code i}; false if somebody is in the way. */
	private boolean grow(int i, boolean quiet) {
		ServerLevel l = (ServerLevel) level();
		int y = pillars[i], h = tall(i);
		Vec3 f = pillar(i);
		if (y >= h) {
			return false;
		}
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(f.x - 1.5, f.y + y, f.z - 1.5, f.x + 1.5, f.y + y + 1, f.z + 1.5))) {
			Vec3 in = middle().subtract(e.position()).multiply(1, 0, 1).normalize();
			if (e instanceof ServerPlayer p) {
				throwBy(p, in.scale(0.5), 0.25);
			} else {
				return false;
			}
		}
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				BlockPos at = BlockPos.containing(f.x + x, f.y + y + 0.1, f.z + z);
				if (l.getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty() && CourtBlockEntity.change(l, at, this, true, y == h - 2 ? 2 : 1)) {
					changed.add(at);
				}
			}
		}
		if (y % 3 == 0 && !quiet) {
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), f.x, f.y + 0.2, f.z, 14, 1.4, 0.1, 1.4, 0.1);
			l.playSound(null, BlockPos.containing(f), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 0.8f, 0.6f);
		}
		pillars[i] = y + 1;
		return true;
	}

	/** Its top {@code layers} are gone; when none is left it grows again after a while. */
	private void cut(int i, int layers) {
		ServerLevel l = (ServerLevel) level();
		Vec3 f = pillar(i);
		int to = Math.max(0, pillars[i] - layers);
		for (int y = to; y < pillars[i]; y++) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					BlockPos at = BlockPos.containing(f.x + x, f.y + y + 0.1, f.z + z);
					if (changed.remove(at)) {
						CourtBlockEntity.restore(l, at);
					}
				}
			}
		}
		pillars[i] = to;
		growsAt[i] = level().getGameTime() + (to == 0 ? 220 : 300);
	}

	/** The ring that carried piece {@code i} lets go. */
	private void drop(int i) {
		if ((alive() >> i & 1) == 0 || i == 0) {
			return;
		}
		entityData.set(ALIVE, alive() & ~(1 << i));
		MasterArena.drop((ServerLevel) level(), slot, i);
		Vec3 c = MasterArena.piece(middle(), i);
		level().playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 3f, 0.55f);
		level().playSound(null, BlockPos.containing(c), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 3f, 0.5f);
	}

	/** Fell off: a ring catches them and sets them down on the nearest piece ({@code only}: which may be used). */
	private void rescue(ServerPlayer p, int only) {
		int i = MasterArena.nearest(middle(), alive() & only, p.position(), -1);
		Vec3 c = MasterArena.piece(middle(), i), out = p.position().subtract(c).multiply(1, 0, 1);
		out = out.lengthSqr() < 1.0E-3 ? new Vec3(1, 0, 0) : out.normalize();
		Vec3 to = c.add(out.scale(MasterArena.radius(i) * 0.5));
		p.teleportTo(to.x, to.y + 0.1, to.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		if (!scene()) { // it costs a little, never the fight
			p.setHealth(Math.max(1, p.getHealth() - FALL));
			burnt.put(p.getUUID(), tickCount + 24);
		}
		((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, to.x, to.y + 1, to.z, 24, 0.5, 0.8, 0.5, 0.06);
		level().playSound(null, BlockPos.containing(to), SoundEvents.TRIDENT_RETURN, getSoundSource(), 1.4f, 0.8f);
	}

	/** Before the dragon: the stones, a layer at a time ({@code y} 0..2). Not where somebody stands. */
	private void stones(int y) {
		ServerLevel l = (ServerLevel) level();
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 6 + i * Math.PI / 3, c = Math.cos(a), s = Math.sin(a);
			for (int w = -1; w <= 1; w++) {
				BlockPos at = home().offset(Mth.floor(c * 7.5 - s * w * 1.05 + 0.5), y, Mth.floor(s * 7.5 + c * w * 1.05 + 0.5));
				boolean free = l.getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty();
				if (free && (y == 0 || holds(at.below())) && CourtBlockEntity.change(l, at, this, true)) {
					changed.add(at);
					l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState()), at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 4, 0.3, 0.1,
							0.3, 0.1);
				}
			}
		}
		sound(SoundEvents.DEEPSLATE_BREAK, 1.2f, 0.6f);
	}

	private void shatter(Vec3 at, double r) {
		ServerLevel l = (ServerLevel) level();
		for (BlockPos p : List.copyOf(changed)) {
			if (Vec3.atCenterOf(p).distanceToSqr(at) < r * r) {
				changed.remove(p);
				CourtBlockEntity.restore(l, p);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState()), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.15);
				l.playSound(null, p, SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 0.8f, 0.8f);
			}
		}
	}

	/** Everything back, and nobody left inside the floor. */
	private void restore() {
		if (changed.isEmpty() || !(level() instanceof ServerLevel l)) {
			return;
		}
		List<BlockPos> all = List.copyOf(changed);
		changed.clear();
		for (BlockPos p : all) {
			CourtBlockEntity.restore(l, p);
		}
		Vec3 m = Vec3.atBottomCenterOf(home());
		for (Entity e : l.getEntities(this, new AABB(m, m).inflate(COURT, 4, COURT))) {
			if (!realm && e.getY() < m.y && e.position().subtract(m).horizontalDistance() < COURT) {
				e.teleportTo(e.getX(), m.y + 0.05, e.getZ());
			}
		}
	}

	/** Is {@code pos} still changed for this fight ({@link CourtBlockEntity})? */
	boolean holds(BlockPos pos) {
		return mode() == FIGHTING && !isRemoved() && changed.contains(pos);
	}

	public int changedBlocks() {
		return changed.size();
	}

	private void omen(String list, Vec3 at, Vec3 way) {
		omen(list, at, way, 0, 0);
	}

	private void omen(String list, Vec3 at, Vec3 way, int which, int later) {
		CompoundTag o = court().copy(), t = new CompoundTag();
		int now = (int) level().getGameTime();
		ListTag old = o.getList(list, Tag.TAG_COMPOUND), l = new ListTag();
		for (Tag q : old) {
			if (now - ((CompoundTag) q).getInt("T") < 80) {
				l.add(q);
			}
		}
		t.putInt("T", now + later);
		t.putInt("I", which);
		t.putFloat("X", (float) at.x);
		t.putFloat("Y", (float) at.y);
		t.putFloat("Z", (float) at.z);
		t.putFloat("U", (float) way.x);
		t.putFloat("V", (float) way.y);
		t.putFloat("W", (float) way.z);
		l.add(t);
		o.put(list, l);
		entityData.set(OMENS, o);
	}

	public static Vec3 at(CompoundTag t) {
		return new Vec3(t.getFloat("X"), t.getFloat("Y"), t.getFloat("Z"));
	}

	public static Vec3 way(CompoundTag t) {
		return new Vec3(t.getFloat("U"), t.getFloat("V"), t.getFloat("W"));
	}

	/** What the court itself does to them, every tick. */
	private void arena() {
		long now = level().getGameTime();
		Vec3 m = middle();
		boolean calm = scene();
		List<ServerPlayer> all = present();
		// the wheels
		if (phase() == 3 && !calm && act != Act.DRAGON && act != Act.SPENT && --laneCd <= 0 && !all.isEmpty()) {
			laneCd = 170;
			ServerPlayer p = all.get(random.nextInt(all.size()));
			double a = random.nextDouble() * Mth.TWO_PI;
			Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a)), at = new Vec3(p.getX(), m.y, p.getZ()).subtract(way.scale(LANE / 2));
			omen("Lanes", at, way);
			if (getHealth() < getMaxHealth() * 0.5f) { // two, crossing
				Vec3 other = new Vec3(-way.z, 0, way.x);
				omen("Lanes", new Vec3(p.getX(), m.y, p.getZ()).subtract(other.scale(LANE / 2)), other);
			}
			sound(SoundEvents.BELL_RESONATE, 0.8f, 1.7f);
		}
		for (Tag q : court().getList("Lanes", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			long in = now - t.getInt("T") - LANE_WARN;
			if (in == 0) {
				sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 0.8f);
			}
			if (in >= 0 && in <= LANE_ROLL) {
				Vec3 way = way(t), at = at(t).add(way.scale(LANE * in / LANE_ROLL)).add(0, WHEEL_R, 0);
				for (ServerPlayer p : all) {
					Vec3 d = p.getBoundingBox().getCenter().subtract(at);
					if (Math.abs(d.x * way.x + d.z * way.z) < 1.1 && Math.abs(d.x * way.z - d.z * way.x) < 0.75 && Math.abs(d.y) < WHEEL_R + 0.8 && burn(p, 20)) {
						blow(p, WHEEL);
						throwBy(p, way.scale(0.7), 0.5);
					}
				}
			}
		}
		// marks: bolts from above
		for (Tag q : court().getList("Marks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			if (now - t.getInt("T") == MARK_WARN && t.getFloat("V") < 0.5f) { // (not where he only comes down)
				Vec3 at = at(t);
				level().playSound(null, BlockPos.containing(at), SoundEvents.TRIDENT_THUNDER.value(), getSoundSource(), 0.7f, 1.5f);
				for (ServerPlayer p : all) {
					if (p.position().subtract(at).horizontalDistance() < 1.9 && p.getY() < at.y + 3) {
						blow(p, BOLT);
						throwBy(p, flat(p).scale(0.3), 0.5);
					}
				}
			}
		}
		waves(all, now, calm);
		rocks(all, now);
		switch (phase()) {
			case 2 -> pillars(all, now);
			case 3 -> fence(all, m);
			case 4 -> pieces(all, now, m, calm);
			case 5 -> {
				for (ServerPlayer p : all) {
					if (p.getY() < m.y - MasterArena.DEPTH) {
						rescue(p, 1);
					}
				}
				storm(all, m, now, calm);
			}
			default -> {
			}
		}
		if (realm && now % 20 == 0) {
			MasterArena.hold((ServerLevel) level(), slot);
		}
	}

	/** Rings of light that run outwards along the ground: jump over them. */
	private void waves(List<ServerPlayer> all, long now, boolean calm) {
		for (Tag q : court().getList("Waves", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double r = (now - t.getInt("T")) * WAVE_SPEED;
			if (calm || r < 0 || r > WAVE_TICKS * WAVE_SPEED) {
				continue;
			}
			Vec3 c = at(t);
			for (ServerPlayer p : all) {
				if (Math.abs(p.position().subtract(c).horizontalDistance() - r) < 0.55 && p.getY() < c.y + 0.45 && p.getY() > c.y - 1.5 && burn(p, 20)) {
					blow(p, WAVE);
					throwBy(p, flat(p).scale(0.45), 0.5);
				}
			}
		}
	}

	private void rocks(List<ServerPlayer> all, long now) {
		for (Tag q : court().getList("Rocks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			if (now - t.getInt("T") == ROCK_LIFT + ROCK_FLY) {
				Vec3 to = at(t).add(way(t));
				crash(to, 40);
				for (ServerPlayer p : all) {
					Vec3 d = p.position().subtract(to);
					if (d.horizontalDistance() < 2.6 && Math.abs(d.y) < 2.5) {
						blow(p, ROCK);
						throwBy(p, d.multiply(1, 0, 1).normalize().scale(0.45), 0.4);
					}
				}
			}
		}
	}

	private void crash(Vec3 at, int n) {
		ServerLevel l = (ServerLevel) level();
		l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), at.x, at.y + 0.4, at.z, n, 1.1, 0.4, 1.1, 0.2);
		l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.4, at.z, n / 6, 1, 0.2, 1, 0.02);
		l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.9f, 1.1f);
		l.playSound(null, BlockPos.containing(at), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 1.4f, 0.6f);
	}

	/** Phase 2: they grow, and they fall where he points. */
	private void pillars(List<ServerPlayer> all, long now) {
		for (int i = 0; i < PILLARS; i++) {
			if (growsAt[i] > 0 && now >= growsAt[i] && now % 2 == 0 && pillars[i] < tall(i)) {
				if (pillars[i] == 0 && now > growsAt[i] + 1 && act != Act.CHANGE) {
					omen("Rises", pillar(i), new Vec3(0, tall(i), 0));
				}
				grow(i, false);
			}
		}
		for (Tag q : court().getList("Falls", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			long in = now - t.getInt("T");
			Vec3 foot = at(t), way = new Vec3(way(t).x, 0, way(t).z);
			double h = way(t).y;
			if (in < TOPPLE_WARN && in % 6 == 0) {
				((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), foot.x, foot.y + 0.3, foot.z, 8, 1.5, 0.2, 1.5, 0.1);
			} else if (in == TOPPLE_WARN) {
				cut(t.getInt("I"), TALL);
				level().playSound(null, BlockPos.containing(foot), SoundEvents.WARDEN_DIG, getSoundSource(), 1.6f, 0.7f);
			} else if (in == TOPPLE_WARN + TOPPLE_FALL) {
				for (double d = 1.5; d < h; d += 3) {
					crash(foot.add(way.scale(d)), 24);
				}
				for (ServerPlayer p : all) {
					Vec3 d = p.position().subtract(foot);
					double along = d.x * way.x + d.z * way.z, off = d.x * way.z - d.z * way.x;
					if (along > -0.5 && along < h + 0.6 && Math.abs(off) < 1.8 && p.getY() < foot.y + 3) {
						blow(p, TOPPLE);
						throwBy(p, new Vec3(way.z, 0, -way.x).scale(off < 0 ? -0.55 : 0.55), 0.35);
					}
				}
			}
		}
	}

	/** Phase 3: the cliffs are too steep, and whoever gets up them anyway is brought back. */
	private void fence(List<ServerPlayer> all, Vec3 m) {
		for (ServerPlayer p : all) {
			Vec3 d = p.position().subtract(m);
			double r = d.horizontalDistance();
			if (r > MasterArena.FENCE + 6 || d.y < -8) {
				Vec3 to = m.add(new Vec3(d.x, 0, d.z).normalize().scale(MasterArena.CLEARING - 3));
				p.teleportTo(to.x, to.y + 0.1, to.z);
				p.setDeltaMovement(Vec3.ZERO);
				p.hurtMarked = true;
				p.resetFallDistance();
			} else if (r > MasterArena.FENCE && d.y > 1.5) {
				throwBy(p, new Vec3(-d.x / r, 0, -d.z / r).scale(0.7), 0.1);
			}
		}
	}

	/** Phase 4: from piece to piece, and down with them. */
	private void pieces(List<ServerPlayer> all, long now, Vec3 m, boolean calm) {
		List<MasterArena.Pad> pads = MasterArena.pads(m, alive());
		for (ServerPlayer p : all) {
			if (p.getY() < m.y - MasterArena.DEPTH - 3) {
				rescue(p, MasterArena.ALL);
				continue;
			}
			MasterArena.Pad on = null;
			for (MasterArena.Pad a : pads) {
				if (p.onGround() && Math.abs(p.getY() - a.at().y) < 1.2 && p.position().subtract(a.at()).horizontalDistance() < 1.15) {
					on = a;
				}
			}
			if (on == null) {
				onPad.remove(p.getUUID());
			} else if (onPad.merge(p.getUUID(), 1, Integer::sum) == 5) {
				onPad.remove(p.getUUID());
				p.setDeltaMovement(com.projecthero.mod.galactus.orbit.OrbitArena.launch(p.position(), on.land(), 26));
				p.hurtMarked = true;
				p.resetFallDistance();
				level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), getSoundSource(), 1f, 1.4f);
			}
		}
		for (Tag q : court().getList("Smash", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			long in = now - t.getInt("T");
			if (in == SMASH_WARN && !calm) {
				drop(t.getInt("I"));
			} else if (in >= 0 && in < SMASH_WARN && in % 10 == 0) {
				level().playSound(null, BlockPos.containing(at(t)), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), getSoundSource(), 2f, 0.7f + in / 100f);
			}
		}
		if (calm) {
			return;
		}
		// they go as he is hurt
		float floor = getMaxHealth() * (PHASES - 4) / PHASES, k = Mth.clamp((getHealth() - floor) / (getMaxHealth() / PHASES), 0, 1);
		int left = Integer.bitCount(alive()) - 1;
		if (left > Math.max(1, Mth.ceil(k * (MasterArena.COUNT - 1))) && !breaking(-1, now)) {
			int pick = -1;
			for (int i = 1; i < MasterArena.COUNT; i++) {
				if ((alive() >> i & 1) != 0 && (pick < 0 || crowd(all, i) < crowd(all, pick) || crowd(all, i) == crowd(all, pick) && random.nextBoolean())) {
					pick = i;
				}
			}
			omen("Smash", MasterArena.piece(m, pick), new Vec3(0, MasterArena.radius(pick), 0), pick, 0);
		}
	}

	private int crowd(List<ServerPlayer> all, int i) {
		int n = 0;
		for (ServerPlayer p : all) {
			n += MasterArena.pieceAt(middle(), alive(), p.position(), 1) == i ? 1 : 0;
		}
		return n;
	}

	/** Is piece {@code i} (-1: any) about to break? */
	private boolean breaking(int i, long now) {
		for (Tag q : court().getList("Smash", Tag.TAG_COMPOUND)) {
			if (now - ((CompoundTag) q).getInt("T") <= SMASH_WARN && (i < 0 || ((CompoundTag) q).getInt("I") == i)) {
				return true;
			}
		}
		return false;
	}

	private void storm(List<ServerPlayer> all, Vec3 m, long now, boolean calm) {
		double wide = storm(now), a = armsAngle(now);
		boolean burns = arms(now) >= 1 && !calm;
		int t = (int) since(now) - CHANGE_TICKS;
		for (ServerPlayer p : all) {
			Vec3 d = p.position().subtract(m);
			double r = d.horizontalDistance();
			if (r > wide - 0.7) {
				Vec3 in = d.multiply(-1 / Math.max(0.1, r), 0, -1 / Math.max(0.1, r));
				if (!calm && burn(p, 16)) {
					blow(p, WALL);
				}
				throwBy(p, in.scale(r > wide + 1 ? 0.9 : 0.6), 0.2);
			}
			if (burns && r > 1.9 && r < wide && p.getY() < m.y + 0.5) {
				double off = Math.abs(d.x * Math.sin(a) - d.z * Math.cos(a));
				if (off < 0.45 && burn(p, 20)) {
					blow(p, SWEEP);
					throwBy(p, Vec3.ZERO, 0.45);
				}
			}
			if (!calm && !burns && t % 460 > 240 && t % 44 == 0) {
				omen("Marks", new Vec3(p.getX(), m.y, p.getZ()), Vec3.ZERO);
			}
		}
	}

	/** Not twice within {@code ticks}. */
	private boolean burn(ServerPlayer p, int ticks) {
		if (burnt.getOrDefault(p.getUUID(), 0) > tickCount) {
			return false;
		}
		burnt.put(p.getUUID(), tickCount + ticks);
		return true;
	}

	private void throwBy(ServerPlayer p, Vec3 way, double up) {
		p.setDeltaMovement(way.x, up, way.z);
		p.hurtMarked = true;
	}

	// ================================================================ the fight

	@Override
	protected void fight(LivingEntity t) {
		arena();
		if (mode() != FIGHTING) {
			return;
		}
		counterCd--;
		leapCd--;
		palmCd--;
		shotCd--;
		whipCd--;
		dragonCd--;
		toppleCd--;
		hurlCd--;
		perchCd--;
		quakeCd--;
		smashCd--;
		if (act != Act.NONE) {
			run(t);
			actTick++;
			return;
		}
		if (getY() < middle().y - 6 || phase() >= 4 && here() < 0 || phase() == 2 && onGround() && getY() > middle().y + 3) { // off the edge, or still up there
			begin(Act.LEAP);
			hop(home().getBottomCenter(), true);
			return;
		}
		roam(t);
	}

	/** Which piece of the earth he stands over. */
	private int here() {
		return MasterArena.pieceAt(middle(), alive(), position(), -0.4);
	}

	/** Can he walk to {@code t}? */
	private boolean reach(LivingEntity t) {
		return phase() < 4 || here() >= 0 && here() == MasterArena.pieceAt(middle(), alive(), t.position(), -0.6);
	}

	/** Is there ground for him {@code far} blocks that way? */
	private boolean footing(Vec3 way, double far) {
		return phase() < 4 || MasterArena.pieceAt(middle(), alive(), position().add(way.scale(far)), -1.2) == here();
	}

	private void roam(LivingEntity t) {
		getLookControl().setLookAt(t, 40, 40);
		double d = distanceTo(t);
		boolean walk = reach(t);
		if (pause > 0) {
			pause--;
			// circles just out of reach while he gets his breath: that is when to hit him
			if (!walk || phase() >= 4 && !footing(position().subtract(MasterArena.piece(middle(), Math.max(0, here()))).multiply(1, 0, 1).normalize(), 1.5)) {
				getNavigation().stop();
			} else if (d < 2.4) {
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
		if (phase() == 3 && dragonCd <= 0) {
			begin(Act.DRAGON);
		} else if (phase() == 2 && toppleCd <= 0) {
			begin(Act.TOPPLE);
		} else if (phase() == 2 && perchCd <= 0 && d > 4) {
			begin(Act.PERCH);
		} else if ((phase() == 2 || phase() == 4) && hurlCd <= 0 && d > 5) {
			begin(Act.HURL);
		} else if (phase() == 4 && smashCd <= 0 && Integer.bitCount(alive()) > 3 && MasterArena.pieceAt(middle(), alive(), t.position(), 0) > 0 && !breaking(-1, level().getGameTime())) {
			begin(Act.SMASH);
		} else if ((phase() == 3 || phase() == 5) && quakeCd <= 0 && d < 12) {
			begin(Act.QUAKE);
		} else if (d < 3.1) {
			if (counterCd <= 0 && before != Act.COUNTER && random.nextInt(3) == 0) {
				begin(Act.COUNTER);
			} else if (whipCd <= 0 && before != Act.WHIP && random.nextInt(3) > 0) { // the rings first, his fists while they come back
				begin(Act.WHIP);
			} else if (palmCd <= 0 && random.nextInt(2) == 0) {
				begin(Act.PALM);
			} else {
				begin(Act.COMBO);
			}
		} else if (sees && whipCd <= 0 && d < WHIP_REACH - 0.5) {
			begin(Act.WHIP);
		} else if (sees && shotCd <= 0 && d < SHOT_RANGE && random.nextInt(4) == 0) {
			begin(Act.SHOTS);
		} else if (leapCd <= 0 && (d > 4.5 || !walk)) {
			begin(Act.LEAP);
		} else if (walk) {
			getNavigation().moveTo(t, phase() == 3 ? 1.45 : 1.3);
		} else if (sees && shotCd <= 0) {
			begin(Act.SHOTS);
		}
	}

	private void begin(Act a) {
		act = before = a;
		actTick = step = stepAt = 0;
		struck.clear();
		getNavigation().stop();
		getMoveControl().strafe(0, 0);
		wind = random.nextBoolean();
		strikes = true;
		hopTo = null;
	}

	private void done(int rest) {
		act = Act.NONE;
		noPhysics = false;
		setNoGravity(false);
		pause = Math.max(4, rest - 3 * phase());
	}

	/** From here to {@code to} in {@link #HOP} ticks, on rings that come and go under his feet. {@code quiet}: not to strike. */
	private void hop(Vec3 to, boolean quiet) {
		hopFrom = position();
		hopTo = to;
		strikes = !quiet;
		hopTicks = Math.max(HOP, Math.min(26, (int) (to.distanceTo(hopFrom) / 1.5)));
		play(ShangAnim.STEPS);
		sound(SoundEvents.ENDER_DRAGON_FLAP, 0.7f, 1.5f);
	}

	private void hopping() {
		noPhysics = true;
		setNoGravity(true);
		double k = Mth.clamp((actTick % 1000 + 1) / (double) hopTicks, 0, 1);
		if (act == Act.LEAP) {
			k = Mth.clamp((actTick - stepAt + 1) / (double) hopTicks, 0, 1);
		}
		Vec3 at = hopFrom.lerp(hopTo, k).add(0, Math.sin(k * Math.PI) * (2.6 + 0.12 * Math.max(0, hopFrom.distanceTo(hopTo) - 12)), 0);
		setDeltaMovement(Vec3.ZERO);
		setPos(at);
	}

	private void land() {
		noPhysics = false;
		setNoGravity(false);
		setPos(hopTo);
		setOnGround(true);
	}

	/** Where to come down on {@code t}. */
	private Vec3 landing(LivingEntity t) {
		Vec3 m = middle(), at = t.position();
		if (phase() >= 4) {
			int i = MasterArena.nearest(m, alive(), at, -1);
			Vec3 c = MasterArena.piece(m, i), d = at.subtract(c).multiply(1, 0, 1);
			double most = MasterArena.radius(i) - 1.6;
			return d.length() < most ? c.add(d) : c.add(d.normalize().scale(most));
		}
		HitResult hit = level().clip(new ClipContext(at.add(0, 0.5, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 to = hit.getType() == HitResult.Type.MISS ? new Vec3(at.x, m.y, at.z) : hit.getLocation();
		if (phase() == 3) {
			Vec3 d = to.subtract(m).multiply(1, 0, 1);
			return d.length() < MasterArena.CLEARING - 2 ? to : m.add(d.normalize().scale(MasterArena.CLEARING - 2));
		}
		return new Vec3(Mth.clamp(to.x, m.x - 14, m.x + 14), to.y, Mth.clamp(to.z, m.z - 15, m.z + 15));
	}

	private void run(LivingEntity t) {
		switch (act) {
			case CHANGE -> changing();
			case COMBO -> {
				int first = wind ? ShangAnim.WIND_1 : ShangAnim.FIST_1, blows = 4, id = first + step;
				if (actTick == stepAt) {
					face(t, 90);
					play(id);
					Vec3 to = flat(t);
					if (distanceTo(t) > 1.7 && footing(to, 2.2)) {
						setDeltaMovement(to.x * 0.42, getDeltaMovement().y, to.z * 0.42);
					}
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f + step * 0.1f);
				}
				if (actTick == stepAt + ShangAnim.hit(id)) {
					strike(3.1, 0.45, COMBO[step], step < blows - 1 ? 0.12 : 0.8);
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
					strike(6.5, 0.7, PALM, phase() >= 4 ? 0.7 : 1.5);
					sound(SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 0.7f);
					((ServerLevel) level()).sendParticles(ParticleTypes.GUST, getX() + getLookAngle().x * 2, getY() + 1.1, getZ() + getLookAngle().z * 2, 2, 0.3, 0.2, 0.3, 0);
				} else if (actTick > 44) {
					palmCd = 180;
					done(24);
				}
			}
			case LEAP -> {
				if (actTick == 0 && hopTo == null) {
					hopTo = landing(t);
					play(ShangAnim.CALL);
					omen("Marks", hopTo, new Vec3(0, 1, 0), 0, Math.max(0, Math.min(26, (int) (hopTo.distanceTo(position()) / 1.5)) - HOP)); // (V = 1: his landing, no bolt)
					stepAt = HOP_WARN;
				}
				if (actTick < stepAt) {
					face(t, 40);
					return;
				}
				if (actTick == stepAt && stepAt > 0) {
					hop(hopTo, false);
				}
				if (actTick < stepAt + hopTicks) {
					hopping();
					return;
				}
				if (actTick == stepAt + hopTicks) {
					land();
					play(ShangAnim.STOMP);
					if (strikes) {
						sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.5f);
						((ServerLevel) level()).sendParticles(ParticleTypes.GUST, getX(), getY() + 0.3, getZ(), 2, 0.4, 0.1, 0.4, 0);
						for (ServerPlayer p : present()) {
							if (p.distanceToSqr(this) < 2.5 * 2.5 && p.getY() < getY() + 1.6) {
								blow(p, LEAP);
								shove(p, phase() >= 4 ? 0.5 : 0.9, 0.35);
							}
						}
					}
				} else if (actTick > stepAt + hopTicks + 8) {
					leapCd = phase() == 4 ? 60 : phase() == 3 ? 100 : 130;
					done(20);
				}
			}
			case WHIP -> {
				if (actTick == 0) {
					play(ShangAnim.CALL);
					CompoundTag o = court().copy(); // (which of his calls is the whip's)
					o.putInt("Whip", animKey());
					entityData.set(OMENS, o);
					sound(SoundEvents.CHAIN_PLACE, 1.4f, 0.6f);
				}
				if (actTick < WHIP_WARN) {
					face(t, 30);
				} else if (actTick == WHIP_WARN) {
					play(ShangAnim.WHIP);
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				} else if (actTick >= WHIP_WARN + 5 && actTick <= WHIP_WARN + 11) { // from his right to his left, low: jump over it
					double yaw = Math.toRadians(Mth.lerp((actTick - WHIP_WARN - 5) / 6.0, 105, -100));
					Vec3 f = Vec3.directionFromRotation(0, getYRot());
					for (ServerPlayer p : present()) {
						Vec3 to = p.position().subtract(position());
						double r = to.horizontalDistance(), at = Math.atan2(f.z * to.x - f.x * to.z, f.x * to.x + f.z * to.z);
						if (r < WHIP_REACH && p.getY() < getY() + 0.75 && p.getY() > getY() - 1.5 && (r < 1 || Math.abs(Mth.wrapDegrees(Math.toDegrees(at + yaw))) < 26) && hasLineOfSight(p)
								&& struck.add(p.getUUID())) {
							blow(p, WHIP);
							shove(p, phase() >= 4 ? 0.3 : 0.6, 0.3);
						}
					}
				} else if (actTick > WHIP_WARN + 20) {
					whipCd = 150;
					done(24);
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
				if (shots(t, actTick)) {
					shotCd = 120;
					done(14);
				}
			}
			case VICTORY -> victory();
			case TOPPLE -> topple(t);
			case HURL -> hurl(t);
			case PERCH -> perch(t);
			case QUAKE -> {
				if (actTick == 0) {
					face(t, 180);
					play(ShangAnim.CALL);
					sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f, 0.8f);
				}
				int waves = phase() == 5 ? 3 : 2, in = actTick - 14;
				if (in >= 0 && in % 13 == 0 && in / 13 < waves) {
					play(ShangAnim.STOMP);
					omen("Waves", position(), Vec3.ZERO);
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f + 0.1f * in / 13);
					crash(position(), 30);
				} else if (in > waves * 13 + 6) {
					quakeCd = 190;
					done(18);
				}
			}
			case SMASH -> smash(t);
			case DRAGON -> dragon(t);
			case SPENT -> {
				if (actTick == 0) {
					play(ShangAnim.KNEEL);
				} else if (actTick > 90) {
					dragonCd = 260;
					done(6);
				}
			}
			default -> act = Act.NONE;
		}
	}

	/** Three rings, one after the other. True when he is done. */
	private boolean shots(LivingEntity t, int at) {
		int gap = 13, k = at / gap, in = at % gap;
		if (k >= 3) {
			return at > 3 * gap + 10;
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
		return false;
	}

	/** Phase 2: a pillar falls on where {@code t} stands; two of them once he is hurt. */
	private void topple(LivingEntity t) {
		int n = getHealth() < getMaxHealth() * (PHASES - 1.5f) / PHASES ? 2 : 1;
		if (actTick == 0) {
			face(t, 180);
			play(ShangAnim.CALL);
			sound(SoundEvents.TRIDENT_RIPTIDE_2.value(), 1f, 0.7f);
		}
		if (actTick % 12 == 6 && actTick / 12 < n) {
			Vec3 at = t.position();
			int best = -1;
			double least = Double.MAX_VALUE;
			for (int i = 0; i < PILLARS; i++) {
				double d = pillar(i).subtract(at).horizontalDistance();
				if (pillars[i] >= 6 && d > 2.2 && d < pillars[i] + 0.5 && !falling(i) && d < least) {
					least = d;
					best = i;
				}
			}
			if (best >= 0) {
				Vec3 foot = pillar(best), way = at.subtract(foot).multiply(1, 0, 1).normalize();
				omen("Falls", foot, new Vec3(way.x, pillars[best], way.z), best, 0);
				growsAt[best] = 0; // (not while it leans)
				sound(SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.5f);
			}
		}
		if (actTick > 12 * n + 8) {
			toppleCd = 120;
			done(8);
		}
	}

	private boolean falling(int i) {
		for (Tag q : court().getList("Falls", Tag.TAG_COMPOUND)) {
			if (((CompoundTag) q).getInt("I") == i && level().getGameTime() - ((CompoundTag) q).getInt("T") <= TOPPLE_WARN) {
				return true;
			}
		}
		return false;
	}

	/** Stone, one piece after the other, thrown at where {@code t} stands: from the top of a pillar, or out of the earth he stands on. */
	private void hurl(LivingEntity t) {
		int gap = 15, k = actTick / gap, in = actTick % gap;
		if (k < 3) {
			if (in == 0) {
				face(t, 180);
				play(ShangAnim.CALL);
			} else if (in == 3) {
				Vec3 from = null;
				if (phase() == 2) {
					int best = -1;
					for (int i = 0; i < PILLARS; i++) {
						if (pillars[i] >= 5 && i != perch && !falling(i) && (best < 0 || pillar(i).distanceToSqr(position()) < pillar(best).distanceToSqr(position()))) {
							best = i;
						}
					}
					if (best >= 0) {
						cut(best, 2);
						from = pillar(best).add(0, pillars[best] + 1, 0);
					}
				} else {
					from = position().add(flat(t).scale(1.6)).add(0, 0.4, 0);
				}
				if (from != null) {
					omen("Rocks", from, landing(t).subtract(from), phase(), 0);
					level().playSound(null, BlockPos.containing(from), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 1.4f, 0.8f);
				}
			} else if (in == 12) {
				play(k % 2 == 0 ? ShangAnim.SHOOT_R : ShangAnim.SHOOT_L);
				entityData.set(AIM, new Vector3f());
			}
		} else if (actTick > 3 * gap + 6) {
			hurlCd = phase() == 4 ? 150 : 190;
			done(12);
		}
	}

	/** Up on a pillar: shots from there, then down on them. */
	private void perch(LivingEntity t) {
		if (actTick == 0) {
			perch = -1;
			for (int i = 0; i < PILLARS; i++) {
				if (pillars[i] == tall(i) && !falling(i) && (perch < 0 || pillar(i).distanceToSqr(position()) < pillar(perch).distanceToSqr(position()))) {
					perch = i;
				}
			}
			perchCd = 330;
			if (perch < 0) {
				done(0);
				return;
			}
			hop(pillar(perch).add(0, tall(perch), 0), true);
		}
		if (actTick < hopTicks) {
			hopping();
		} else if (actTick == hopTicks) {
			land();
		} else if (shots(t, actTick - hopTicks - 1)) {
			perch = -1;
			begin(Act.LEAP);
			actTick = -1;
		}
	}

	/** Phase 4: down onto the piece {@code t} stands on, and it breaks; he is off it in time. */
	private void smash(LivingEntity t) {
		if (actTick == 0) {
			step = MasterArena.pieceAt(middle(), alive(), t.position(), 0);
			if (step <= 0) {
				smashCd = 60;
				done(0);
				return;
			}
			hop(MasterArena.piece(middle(), step), true);
		}
		if (actTick < hopTicks && stepAt == 0) {
			hopping();
		} else if (stepAt == 0) {
			land();
			stepAt = actTick;
			play(ShangAnim.STOMP);
			Vec3 c = MasterArena.piece(middle(), step);
			omen("Smash", c, new Vec3(0, MasterArena.radius(step), 0), step, 0);
			crash(c, 60);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, 0.5f);
			for (ServerPlayer p : present()) {
				if (MasterArena.pieceAt(middle(), alive(), p.position(), 0) == step) {
					p.displayClientMessage(Component.translatable("message.projecthero.temple_master.breaks").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
				}
			}
		} else if (actTick == stepAt + 16) {
			hop(MasterArena.piece(middle(), MasterArena.nearest(middle(), alive(), position(), step)), true);
			stepAt -= 1000; // (from now on: off it)
			actTick = 0;
			step = -1;
		} else if (stepAt < 0) {
			if (actTick < hopTicks) {
				hopping();
			} else {
				land();
				smashCd = 330;
				done(10);
			}
		}
	}

	private void dragon(LivingEntity t) {
		Vec3 m = home().getBottomCenter(), top = m.add(0, HIGH, 0);
		if (actTick == 0) {
			hop(m, true);
		}
		if (actTick < UP) {
			hopTicks = Math.min(hopTicks, UP);
			hopping();
			return;
		}
		if (actTick == UP) {
			play(ShangAnim.BALL_HOLD);
			sound(SoundEvents.BEACON_ACTIVATE, 1.4f, 0.7f);
			for (ServerPlayer p : present()) {
				p.displayClientMessage(Component.translatable("message.projecthero.temple_master.hide").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
			}
		}
		if (actTick >= UP + 4 && actTick <= UP + 12 && (actTick - UP) % 4 == 0) {
			stones((actTick - UP) / 4 - 1);
		}
		if (actTick < DOWN) {
			noPhysics = true;
			setNoGravity(true);
			setDeltaMovement(Vec3.ZERO);
			setPos(m.lerp(top, ease((actTick - UP) / (double) (GATHER - UP))));
		}
		if (actTick < AIMED) {
			face(t, 16);
			if (actTick % 12 == 0) {
				sound(SoundEvents.BEACON_AMBIENT, 1.4f, 0.8f + actTick / 100f);
			}
		} else if (actTick == AIMED) {
			face(t, 180);
			Vec3 from = position().add(0, 1.3, 0);
			line = t.position().add(0, 0.6, 0).subtract(from).normalize();
			CompoundTag o = new CompoundTag(), d = new CompoundTag();
			d.putInt("T", (int) level().getGameTime());
			d.putFloat("X", (float) from.x);
			d.putFloat("Y", (float) from.y);
			d.putFloat("Z", (float) from.z);
			d.putFloat("U", (float) line.x);
			d.putFloat("V", (float) line.y);
			d.putFloat("W", (float) line.z);
			o.put("Dragon", d);
			entityData.set(OMENS, o);
			play(ShangAnim.DRAGON);
		} else if (actTick >= FLIES && actTick < DOWN) {
			if (actTick == FLIES) {
				sound(SoundEvents.ENDER_DRAGON_GROWL, 1.4f, 1.3f);
			}
			dragonFlies(actTick - FLIES);
		} else if (actTick >= DOWN) {
			noPhysics = false;
			setNoGravity(false);
			if (onGround() || actTick > DOWN + 30) {
				begin(Act.SPENT);
				actTick = -1;
			}
		}
	}

	/** Its head goes down the line and through the ground; whoever has a stone between them and him is safe, the stone is not. */
	private void dragonFlies(int t) {
		Vec3 from = position().add(0, 1.3, 0), a = from.add(line.scale(ShangTable.DRAGON_RANGE * t / ShangTable.DRAGON_FLY)), b = from.add(line.scale(ShangTable.DRAGON_RANGE * (t + 1) / ShangTable.DRAGON_FLY + 1.5));
		if (a.y < middle().y - 2) {
			return;
		}
		for (ServerPlayer p : present()) {
			if (struck.contains(p.getUUID()) || !p.getBoundingBox().inflate(b.y < middle().y + 1 ? 3.2 : 2.2).clip(a, b).isPresent() && !p.getBoundingBox().inflate(2.2).contains(b)) {
				continue;
			}
			struck.add(p.getUUID());
			if (level().clip(new ClipContext(from, p.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
				blow(p, DRAGON);
				throwBy(p, new Vec3(line.x, 0, line.z).normalize().scale(1.1), 0.6);
			}
		}
		shatter(b, 2.6);
	}

	private void puff(int n) {
		((ServerLevel) level()).sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.1, getZ(), n, 0.5, 0.5, 0.5, 0.2);
	}

}
