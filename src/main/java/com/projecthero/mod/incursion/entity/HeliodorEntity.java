package com.projecthero.mod.incursion.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.network.BrokenMindPayload;
import com.projecthero.mod.ironman.HulkbusterShield;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>Heliodor</b>, the deceiver, the first of Doom's three witches (the user's skin, her magic scarlet). Between dagger slashes and
 * scarlet bolts she uses four tricks: <b>Borrowed Face</b> (she and three copies wear the same face, one casts no shadow and glints),
 * <b>Golden Dagger</b> (gone, a glint behind you, a stab), <b>Broken Mind</b> (a scream that turns your controls around if you look at her)
 * and <b>Hall of Faces</b> (six of her walk round you). Finding the real one leaves her open. At the end she flees and drops the shard.
 *
 * <p>Her copies are this same entity with {@link #copy()} set: one hit and they burst. Never saved: {@link Incursion} brings her back.
 */
public class HeliodorEntity extends Monster {
	public static final int IDLE = 0, SLASH = 1, BOLTS = 2, FACE = 3, DAGGER = 4, MIND = 5, HALL = 6, STUN = 7, FLEE = 8,
			/** Whoever fights her from the air: a thread of light first, then down they come. Out of her sight it breaks. */
			SNARE = 9;
	/** When each thing in a move happens, in ticks. */
	public static final int SLASH_HIT = 11, SLASH_END = 24, BOLT_FIRST = 16, BOLT_EVERY = 5, BOLTS_END = 48, FACE_TIME = 260, GLINT = 14, STAB = 36, DAGGER_END = 46,
			SCREAM = 34, MIND_END = 52, HALL_TIME = 260, FLEE_TIME = 50, SCREAM_LASTS = 60, SNARE_AT = 30, SNARE_END = 56, THROWS = 5;
	public static final double SCREAM_RANGE = 22;
	public static final DustParticleOptions SCARLET = new DustParticleOptions(new Vector3f(0.95f, 0.06f, 0.1f), 1.3f);
	public static final DustParticleOptions SCARLET_BIG = new DustParticleOptions(new Vector3f(0.8f, 0.03f, 0.08f), 2.6f);
	private static final int[] TRICKS = { FACE, DAGGER, MIND };

	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(HeliodorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> COPY = SynchedEntityData.defineId(HeliodorEntity.class, EntityDataSerializers.BOOLEAN);
	/** Whose face she wears: empty = her own, "villager", or a player's id. */
	private static final EntityDataAccessor<String> WEARS = SynchedEntityData.defineId(HeliodorEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Boolean> GONE = SynchedEntityData.defineId(HeliodorEntity.class, EntityDataSerializers.BOOLEAN);

	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> action() != IDLE);
	private final ServerBossEvent bar = new ServerBossEvent(IncursionItems.HELIODOR.getDescription(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
	private final List<UUID> copies = new ArrayList<>();
	private UUID original;
	private Vec3 home;
	private float homeYaw;
	private int age, trick, sinceTrick, sinceHall, stunFor, fighters = 1, slot, rest, high;
	private float bruised;
	private boolean met, hallUsed, doubled;
	/** She defends Latveria: no shard, and the countdown knows nothing of her. */
	public boolean guard;
	private Vec3 mark = Vec3.ZERO;

	/** Client: when the present action began. */
	public float actionSeen = -1000;
	public int actionKeySeen;

	public HeliodorEntity(EntityType<? extends HeliodorEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2600).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 6).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_DAMAGE, 9);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ACTION, IDLE).define(COPY, false).define(WEARS, "").define(GONE, false);
	}

	/** Where she waits, and which way she looks. */
	public void setHome(Vec3 at, float yaw) {
		home = at;
		homeYaw = yaw;
		moveTo(at.x, at.y, at.z, yaw, 0);
		yBodyRot = yHeadRot = yaw;
		if (level() instanceof ServerLevel) {
			health(1);
			setHealth(getMaxHealth());
		}
	}

	// ================================================================ what the client reads

	public int actionKey() {
		return entityData.get(ACTION);
	}

	public int action() {
		return actionKey() & 15;
	}

	public boolean copy() {
		return entityData.get(COPY);
	}

	public String wears() {
		return entityData.get(WEARS);
	}

	/** Between vanishing and stabbing: nothing of her is there. */
	public boolean gone() {
		return entityData.get(GONE);
	}

	public int actionAge() {
		return age;
	}

	// ================================================================ her tick

	private void act(int id) {
		entityData.set(ACTION, ((actionKey() >> 4) + 1 & 0xFFFFF) << 4 | id);
		age = 0;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel level) {
			if (copy()) {
				copyTick(level);
			}
		} else if (!gone()) {
			mist();
		}
	}

	/** Client: scarlet round her hands while she casts, and the real one's glint behind a borrowed face. */
	private void mist() {
		if (!wears().isEmpty()) {
			if (!copy() && tickCount % 22 < 2) {
				level().addParticle(SCARLET, getX() + (random.nextDouble() - 0.5) * 0.5, getEyeY() + 0.05, getZ() + (random.nextDouble() - 0.5) * 0.5, 0, 0, 0);
			}
			return;
		}
		int a = action();
		if (a == HALL && !copy() && tickCount % 16 < 2) {
			level().addParticle(DoomFx.GOLD, getX() + (random.nextDouble() - 0.5) * 0.6, getY() + 1.1, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0, 0);
		}
		if (random.nextInt(4) == 0) {
			level().addParticle(ParticleTypes.SMOKE, getX() + (random.nextDouble() - 0.5) * 0.7, getY() + 0.05, getZ() + (random.nextDouble() - 0.5) * 0.7, 0, 0.01, 0);
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (copy() || !(level() instanceof ServerLevel level)) {
			return;
		}
		if (home == null) {
			setHome(position(), getYRot());
		}
		age++;
		if (action() == FLEE) {
			flee(level);
			return;
		}
		threat.tick();
		LivingEntity t = getTarget();
		if (t == null || !BossTargets.isVictim(this, t) || t.level() != level() || t.distanceToSqr(this) > 48 * 48) {
			t = threat.strongest();
			if (t == null) {
				t = victims(26).stream().filter(e -> e instanceof Player).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			}
			setTarget(t);
		}
		if (tickCount % 20 == 0) {
			crowd(level);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (t == null) {
			alone(level);
			return;
		}
		if (!met) {
			met = true;
			say("greet");
		}
		fight(level, t);
	}

	/** Nobody to fight: whatever she was doing ends, and she goes back to where she waits. */
	private void alone(ServerLevel level) {
		if (action() != IDLE) {
			clear(level);
			show(level);
			act(IDLE);
		}
		if (distanceToSqr(home) > 4) {
			if (tickCount % 100 == 0 || distanceToSqr(home) > 40 * 40) {
				smoke(level, position());
				teleportTo(home.x, home.y, home.z);
				smoke(level, home);
			} else if (getNavigation().isDone()) {
				getNavigation().moveTo(home.x, home.y, home.z, 0.8);
			}
		} else {
			getNavigation().stop();
			Player near = level.getNearestPlayer(this, 40);
			if (near != null) {
				turn(near.position(), 6);
			} else {
				setYRot(Mth.approachDegrees(getYRot(), homeYaw, 6));
			}
		}
		if (tickCount % 20 == 0 && getHealth() < getMaxHealth() && victims(48).isEmpty()) {
			setHealth(Math.min(getMaxHealth(), getHealth() + getMaxHealth() * 0.05f));
		}
	}

	private void fight(ServerLevel level, LivingEntity t) {
		sinceTrick++;
		sinceHall++;
		bruised = Math.max(0, bruised - getMaxHealth() * 0.0006f);
		high = Might.above(this, t) ? high + 1 : 0;
		resetFallDistance();
		switch (action()) {
			case SLASH -> {
				getNavigation().stop();
				if (age < SLASH_HIT) {
					turn(t.position(), 14);
				} else if (age == SLASH_HIT) {
					slash();
				} else if (age >= SLASH_END) {
					done(12);
				}
			}
			case BOLTS -> bolts(level, t);
			case FACE -> {
				getNavigation().stop();
				if (age >= FACE_TIME) {
					say("bored");
					clear(level);
					show(level);
					begin(level, DAGGER, t);
				}
			}
			case DAGGER -> dagger(level, t);
			case MIND -> mind(level, t);
			case HALL -> hall(level, t);
			case SNARE -> snare(level, t);
			case STUN -> {
				getNavigation().stop();
				if (age % 10 == 0) {
					DoomFx.forced(level, SCARLET, position().add(0, getBbHeight() + 0.2, 0), 4, 0.3, 0);
				}
				if (age >= stunFor) {
					doubled = false;
					say("up");
					done(10);
				}
			}
			default -> choose(level, t);
		}
	}

	/** Nothing going on: keep the right distance and pick what comes next. */
	private void choose(ServerLevel level, LivingEntity t) {
		turn(t.position(), 12);
		double d = distanceTo(t);
		if (!Might.turn(this, t)) { // two others fight them already
			if (tickCount % 10 == 0) {
				Might.circle(this, t);
			}
			rest = Math.max(rest, 10);
			return;
		}
		if (tickCount % 5 == 0) {
			if (d > 9) {
				getNavigation().moveTo(t, 1.15);
			} else if (d > 2.6) {
				getNavigation().moveTo(t, 0.95);
			} else {
				getNavigation().stop();
			}
		}
		if (rest-- > 0) {
			return;
		}
		boolean big = Might.mayGoBig(this, t);
		if (big && high > 60 && d < 44 && hasLineOfSight(t)) {
			begin(level, SNARE, t);
		} else if (big && getHealth() < getMaxHealth() * 0.6f && (!hallUsed || sinceHall > 700)) {
			hallUsed = true;
			begin(level, HALL, t);
		} else if (big && sinceTrick > (hurried() ? 60 : 100)) {
			begin(level, TRICKS[trick++ % TRICKS.length], t);
		} else if (d < 3.1 && Math.abs(t.getY() - getY()) < 2.2) {
			begin(level, SLASH, t);
		} else if (d > 4.5 && hasLineOfSight(t)) {
			begin(level, BOLTS, t);
		}
	}

	/** Under half her health she gives nobody time to breathe. */
	private boolean hurried() {
		return getHealth() < getMaxHealth() * 0.5f;
	}

	private void done(int pause) {
		act(IDLE);
		rest = hurried() ? pause / 2 : pause;
	}

	/** Starts a move at once (also the tests). */
	public void begin(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		act(move);
		if (move == FACE || move == DAGGER || move == MIND || move == SNARE) {
			sinceTrick = 0;
		}
		switch (move) {
			case SLASH -> sound(SoundEvents.TRIDENT_THROW.value(), 0.7f, 1.6f);
			case BOLTS -> sound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 1.3f);
			case FACE -> {
				say("face");
				gather(level, t, 3, face(t), 6);
			}
			case DAGGER -> {
				smoke(level, position());
				entityData.set(GONE, true);
				sound(SoundEvents.ENDERMAN_TELEPORT, 1, 0.6f);
			}
			case MIND -> {
				say("mind");
				sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.6f, 1.2f);
			}
			case SNARE -> {
				high = 0;
				sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.6f, 0.7f);
				if (t instanceof ServerPlayer p) {
					p.displayClientMessage(Component.translatable("message.projecthero.witch.hint.snare").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
				}
			}
			case HALL -> {
				sinceHall = 0;
				sinceTrick = 0;
				say("hall");
				gather(level, t, 5, "", 6.5);
			}
			default -> {
			}
		}
	}

	// ---------------------------------------------------------------- dagger and bolts

	private void slash() {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.2f);
		for (LivingEntity e : victims(3.4)) {
			Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
			if (to.lengthSqr() < 0.5 || to.normalize().dot(f) > 0.35) {
				blow(e, damageSources().mobAttack(this), 9);
				push(e, 0.45);
			}
		}
	}

	private void bolts(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 10);
		if (age < BOLT_FIRST && age % 4 == 0) {
			DoomFx.forced(level, SCARLET, position().add(0, 1.9, 0), 4, 0.35, 0);
		}
		if (age >= BOLT_FIRST && (age - BOLT_FIRST) % BOLT_EVERY == 0 && age < BOLT_FIRST + BOLT_EVERY * THROWS) {
			throwBolt(level, t);
		}
		if (age >= BOLTS_END) {
			done(18);
		}
	}

	private void throwBolt(ServerLevel level, LivingEntity t) {
		HeliodorBoltEntity.shoot(level, this, position().add(0, 1.5, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(0.7)), t);
		sound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.9f, 1.3f);
	}

	/** Down from the sky with whoever keeps out of her reach. */
	private void snare(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 20);
		if (age % 2 == 0) {
			DoomFx.line(level, SCARLET, position().add(0, 1.7, 0), t.position().add(0, 1, 0), age < SNARE_AT ? 1.4 : 0.6);
		}
		if (age < SNARE_AT) {
			if (age > 8 && !hasLineOfSight(t)) {
				done(20);
			}
			return;
		}
		if (age == SNARE_AT) {
			sound(SoundEvents.CHAIN_PLACE, 1.6f, 0.6f);
		}
		if (Might.drag(t, position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.8)).add(0, 0.3, 0))) {
			blow(t, damageSources().indirectMagic(this, this), 8);
			begin(level, SLASH, t);
		} else if (age >= SNARE_END) {
			done(16);
		}
	}

	// ---------------------------------------------------------------- Golden Dagger

	private void dagger(ServerLevel level, LivingEntity t) {
		setDeltaMovement(Vec3.ZERO);
		if (age == GLINT) {
			Vec3 back = Vec3.directionFromRotation(0, t.getYRot()).scale(-1.7);
			mark = t.position().add(back);
			if (!level.noCollision(getDimensions(Pose.STANDING).makeBoundingBox(mark.add(0, 0.05, 0)))) {
				mark = t.position();
			}
			level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.AMETHYST_BLOCK_CHIME, getSoundSource(), 2.2f, 1.7f);
			if (t instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("message.projecthero.heliodor.hint.dagger").withStyle(ChatFormatting.GOLD), true);
			}
		}
		if (age >= GLINT && age < STAB) {
			DoomFx.forced(level, DoomFx.GOLD, mark.add(0, 1.2, 0), 2, 0.08, 0);
			if (age % 4 == 0) {
				DoomFx.forced(level, ParticleTypes.END_ROD, mark.add(0, 1.2, 0), 1, 0.05, 0.02);
			}
		}
		if (age == STAB) {
			teleportTo(mark.x, mark.y, mark.z);
			turn(t.position(), 360);
			show(level);
			smoke(level, mark);
			sound(SoundEvents.TRIDENT_RETURN, 1, 1.4f);
			boolean hit = false;
			for (LivingEntity e : victims(2.5)) {
				hit |= blow(e, damageSources().mobAttack(this), 14);
			}
			if (hit) {
				sound(SoundEvents.PLAYER_ATTACK_CRIT, 1, 0.8f);
			} else {
				say("miss");
				stun(60, false); // she stumbles past
				return;
			}
		}
		if (age >= DAGGER_END) {
			done(20);
		}
	}

	private void show(ServerLevel level) {
		entityData.set(GONE, false);
		entityData.set(WEARS, "");
	}

	// ---------------------------------------------------------------- Broken Mind

	private void mind(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 20);
		if (age < SCREAM) {
			if (age % 3 == 0) {
				double r = 3.2 * (1 - age / (double) SCREAM) + 0.4;
				DoomFx.ring(level, SCARLET, position().add(0, 1.6, 0), r, 14);
			}
			if (age == 2) {
				for (LivingEntity e : victims(SCREAM_RANGE)) {
					if (e instanceof ServerPlayer p) {
						p.displayClientMessage(Component.translatable("message.projecthero.heliodor.hint.mind").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
					}
				}
			}
			return;
		}
		if (age == SCREAM) {
			sound(SoundEvents.GHAST_SCREAM, 2, 0.6f);
			sound(SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.3f);
			DoomFx.shake(level, position(), 0.5f, 14, 24);
			for (int i = 1; i <= 4; i++) {
				DoomFx.ring(level, SCARLET_BIG, position().add(0, 1.5, 0), i * 2.4, 20 + i * 12);
			}
			for (LivingEntity e : victims(SCREAM_RANGE)) {
				if (looksAtHer(e)) {
					blow(e, damageSources().indirectMagic(this, this), 5);
					if (e instanceof ServerPlayer p && ServerPlayNetworking.canSend(p, BrokenMindPayload.TYPE)) {
						ServerPlayNetworking.send(p, new BrokenMindPayload(SCREAM_LASTS));
					}
				}
			}
		}
		if (age >= MIND_END) {
			done(24);
		}
	}

	/** Is she in {@code e}'s sight: within some sixty degrees of where they look, with nothing in between? */
	public boolean looksAtHer(LivingEntity e) {
		Vec3 to = getEyePosition().subtract(e.getEyePosition());
		return to.lengthSqr() < 0.3 || e.getLookAngle().dot(to.normalize()) > 0.5 && e.hasLineOfSight(this);
	}

	// ---------------------------------------------------------------- the copies

	/** Whose face the four of them wear: somebody else's here if there is anybody else, or a villager's. */
	private String face(LivingEntity t) {
		List<LivingEntity> others = victims(40);
		others.removeIf(e -> !(e instanceof ServerPlayer) || e == t);
		return others.isEmpty() ? "villager" : others.get(random.nextInt(others.size())).getUUID().toString();
	}

	/** She and {@code more} copies stand round {@code t}; nobody can tell from the places which one she is. */
	private void gather(ServerLevel level, LivingEntity t, int more, String face, double radius) {
		clear(level);
		smoke(level, position());
		sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4f, 0.8f);
		int all = more + 1, me = random.nextInt(all);
		double turn = random.nextDouble() * Math.PI * 2;
		mark = t.position();
		for (int i = 0; i < all; i++) {
			double a = turn + i * Math.PI * 2 / all;
			Vec3 at = ground(level, t.position().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), t.position());
			HeliodorEntity h = i == me ? this : IncursionItems.HELIODOR.create(level);
			if (h == null) {
				continue;
			}
			h.slot = i;
			if (h != this) {
				h.entityData.set(COPY, true);
				h.original = getUUID();
				h.home = at;
				h.entityData.set(ACTION, actionKey());
				h.moveTo(at.x, at.y, at.z, 0, 0);
				h.setHealth(h.getMaxHealth() * Math.max(0.02f, getHealth() / getMaxHealth()));
			} else {
				teleportTo(at.x, at.y, at.z);
			}
			h.entityData.set(WEARS, face);
			h.turn(t.position(), 360);
			if (h != this) {
				level.addFreshEntity(h);
				copies.add(h.getUUID());
			}
			smoke(level, at);
		}
	}

	/** Free ground near {@code at}, or {@code or}. */
	private Vec3 ground(ServerLevel level, Vec3 at, Vec3 or) {
		for (int i = 0; i < 9; i++) {
			Vec3 v = new Vec3(at.x, Math.floor(or.y + 0.01) + (i % 2 == 0 ? i / 2 : -(i + 1) / 2), at.z);
			AABB box = getDimensions(Pose.STANDING).makeBoundingBox(v.add(0, 0.01, 0));
			if (level.noCollision(box) && !level.noCollision(box.move(0, -0.3, 0))) {
				return v;
			}
		}
		return or;
	}

	private void hall(ServerLevel level, LivingEntity t) {
		int all = 6;
		walkRound(t.position(), age, all);
		if (age % 32 == 20) { // one of them throws, whichever
			List<HeliodorEntity> there = copies(level);
			there.add(this);
			there.get(random.nextInt(there.size())).throwBolt(level, t);
		}
		if (age >= HALL_TIME) {
			clear(level);
			begin(level, MIND, t);
		}
	}

	/** One step of the circle; its middle follows slowly. */
	private void walkRound(Vec3 middle, int t, int all) {
		mark = mark.lengthSqr() == 0 ? middle : mark.lerp(middle, 0.04);
		double a = slot * Math.PI * 2 / all + t * 0.022;
		Vec3 want = new Vec3(mark.x + Math.cos(a) * 6.5, getY(), mark.z + Math.sin(a) * 6.5), step = want.subtract(position()).multiply(1, 0, 1);
		double most = 0.3;
		if (step.lengthSqr() > most * most) {
			step = step.normalize().scale(most);
		}
		setDeltaMovement(step.x, getDeltaMovement().y, step.z);
		if (horizontalCollision && onGround()) {
			setDeltaMovement(step.x, 0.42, step.z);
		}
		turn(middle, 30);
	}

	private void copyTick(ServerLevel level) {
		HeliodorEntity o = original != null && level.getEntity(original) instanceof HeliodorEntity h && h.isAlive() ? h : null;
		if (o == null || o.action() != FACE && o.action() != HALL) {
			pop(level);
			return;
		}
		LivingEntity t = o.getTarget();
		if (t != null) {
			if (o.action() == HALL) {
				walkRound(t.position(), o.age, 6);
			} else {
				turn(t.position(), 12);
			}
		}
	}

	private List<HeliodorEntity> copies(ServerLevel level) {
		List<HeliodorEntity> l = new ArrayList<>();
		for (UUID id : copies) {
			if (level.getEntity(id) instanceof HeliodorEntity h && h.isAlive()) {
				l.add(h);
			}
		}
		return l;
	}

	private void clear(ServerLevel level) {
		for (HeliodorEntity h : copies(level)) {
			h.pop(level);
		}
		copies.clear();
	}

	private void pop(ServerLevel level) {
		smoke(level, position());
		sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 1.4f);
		discard();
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
		if (action() == FLEE || gone() || source.getEntity() == null || source.getEntity() instanceof HeliodorEntity) {
			return false;
		}
		if (copy()) {
			if (source.getEntity() instanceof LivingEntity who && who.distanceToSqr(this) < 25) {
				blow(who, damageSources().indirectMagic(this, this), 4); // it bursts in their face
			}
			pop(level);
			return true;
		}
		boolean found = action() == FACE || action() == HALL;
		boolean open = action() == STUN;
		if (open && doubled) {
			amount *= 2;
		}
		amount = Math.min(amount, most() * (open ? 2 : 1));
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, amount);
			bruised += amount;
			if (action() == IDLE && bruised > getMaxHealth() * 0.06f && getTarget() instanceof LivingEntity t && isAlive()) { // she doesn't stand there and take it
				bruised = 0;
				if (Might.spot(this, t, 9) instanceof Vec3 to) {
					smoke(level, position());
					teleportTo(to.x, to.y, to.z);
					smoke(level, to);
					sound(SoundEvents.ENDERMAN_TELEPORT, 1, 1.2f);
					begin(level, BOLTS, t);
				}
			}
			if (found && isAlive() && action() != FLEE) {
				boolean all = action() == HALL;
				clear(level);
				show(level);
				say("found");
				stun(all ? 100 : 70, all);
			}
		}
		return hit;
	}

	/** One blow takes at most this much off her (twice that while she is stunned). */
	public float most() {
		return Math.max(24, getMaxHealth() * Might.WITCH_CAP);
	}

	/** Leaves her open for {@code ticks}. {@code twice}: hits count double. */
	private void stun(int ticks, boolean twice) {
		stunFor = ticks;
		doubled = twice;
		act(STUN);
		sound(SoundEvents.SHIELD_BREAK, 1.2f, 0.8f);
	}

	/** She doesn't die: she flees. */
	@Override
	public void die(DamageSource source) {
		if (copy() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		setHealth(1);
		clear(level);
		show(level);
		act(FLEE);
		getNavigation().stop();
		setTarget(null);
		say("lost");
	}

	private void flee(ServerLevel level) {
		setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
		if (age % 2 == 0) {
			DoomFx.forced(level, SCARLET_BIG, getX(), getY() + 0.8, getZ(), 2 + age / 6, 0.4, 0.8, 0.4, 0);
			DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 1 + age / 12, 0.4, 0.6, 0.4, 0.01);
		}
		if (age < FLEE_TIME) {
			return;
		}
		if (guard) {
			ExperienceOrb.award(level, position(), 150);
			if (!com.projecthero.mod.incursion.machines.Defence.fled(level, this) && !com.projecthero.mod.incursion.battleworld.WarSoldiers.fled(level, this)) {
				com.projecthero.mod.incursion.latveria.LatveriaDefence.down(this);
			}
			slipAway();
			return;
		}
		ItemEntity shard = new ItemEntity(level, getX(), getY() + 1, getZ(), new ItemStack(IncursionItems.SHARD));
		shard.setUnlimitedLifetime();
		shard.setGlowingTag(true);
		shard.setInvulnerable(true);
		shard.setDeltaMovement(0, 0.25, 0);
		level.addFreshEntity(shard);
		ExperienceOrb.award(level, position(), 300);
		sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5f, 0.6f);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < 48 * 48) {
				p.sendSystemMessage(Component.translatable("message.projecthero.heliodor.beaten").withStyle(ChatFormatting.GREEN));
			}
		}
		Incursion.witchBeaten(level, getUUID());
		slipAway();
	}

	/** Gone in scarlet smoke, without a fight lost. */
	public void slipAway() {
		if (level() instanceof ServerLevel level) {
			clear(level);
			for (int i = 0; i < 3; i++) {
				smoke(level, position().add(0, i * 0.4, 0));
			}
			sound(SoundEvents.ENDERMAN_TELEPORT, 1, 0.5f);
		}
		discard();
	}

	// ================================================================ helpers

	private void crowd(ServerLevel level) {
		int n = 0;
		for (ServerPlayer p : level.players()) {
			boolean in = p.distanceToSqr(this) < 40 * 40 && !p.isSpectator() && met;
			if (in) {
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

	/** Her health for {@code n} fighters; what is missing stays missing in the same share. */
	private void health(int n) {
		fighters = n;
		AttributeInstance a = getAttribute(Attributes.MAX_HEALTH);
		double want = IncursionConfig.get().heliodorHealth + (n - 1) * IncursionConfig.get().heliodorHealthPerExtraFighter;
		if (a != null && a.getBaseValue() != want) {
			float share = getHealth() / getMaxHealth();
			a.setBaseValue(Math.max(20, want));
			setHealth(getMaxHealth() * share);
		}
	}

	private List<LivingEntity> victims(double range) {
		List<LivingEntity> l = BossTargets.victims(level(), this, getBoundingBox().inflate(range));
		l.removeIf(e -> e.distanceToSqr(this) > range * range);
		return l;
	}

	/**
	 * {@code damage} is as written at the move: {@link Might} makes the witches' and Doom's heavier. Whatever they are made of, a third of it gets through
	 * (more of theirs); whatever they are not, never more than two fifths of them. Only a nanotech suit
	 * (Mk XVI to XX) keeps what it stops by itself (user, 2026-12-28).
	 */
	public static boolean strike(LivingEntity e, DamageSource source, float damage) {
		Entity by = source.getEntity();
		boolean again = damage < 5; // it comes several times: a smaller share of them each time
		float raw = Might.of(by, damage), most = e.getMaxHealth() * (again && Might.strong(by) ? 0.2f : 0.4f), least = Math.min(most, (Might.strong(by) ? raw : Math.min(raw, most)) * Might.through(by));
		boolean hard = e instanceof net.minecraft.world.entity.player.Player && source.scalesWithDifficulty() && e.level().getDifficulty() == net.minecraft.world.Difficulty.HARD;
		damage = Math.min(raw, hard ? most / 1.5f : most); // the game makes it half as much again on Hard: never more than {@code most} all the same
		if (!(e instanceof ServerPlayer p)) {
			return e.hurt(source, damage);
		}
		boolean suit = com.projecthero.mod.ironman.nanite.Nanites.shrugs(p, source); // before the hit: it may take the last nanites
		float had = HulkbusterShield.vitality(p) + p.getAbsorptionAmount();
		boolean hit = p.hurt(source, damage);
		float lost = had - HulkbusterShield.vitality(p) - p.getAbsorptionAmount();
		if (!hit && lost <= 0) { // Superman, Sentry and Thor call the hit off and deal themselves a smaller one: that was a hit too
			return false;
		}
		if (suit) {
			return true;
		}
		if (lost >= 0 && lost < least && !p.isBlocking() && p.isAlive()) {
			float left = p.getHealth() - (least - lost);
			if (left > 0 || had > p.getMaxHealth() * 0.25f) {
				p.setHealth(Math.max(1, left)); // the last bit of a hit doesn't kill who still stood well
			} else { // but nobody lives on at two hearts for ever
				p.setHealth(0.01f);
				p.setAbsorptionAmount(0);
				p.invulnerableTime = 0;
				p.hurt(source, Math.max(1, damage));
			}
		}
		return true;
	}

	private boolean blow(LivingEntity e, DamageSource source, float damage) {
		return strike(e, source, damage);
	}

	private void push(LivingEntity e, double by) {
		Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
		if (d.lengthSqr() > 1e-4) {
			d = d.normalize().scale(by);
			e.push(d.x, 0.12, d.z);
			e.hurtMarked = true;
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

	private void smoke(ServerLevel level, Vec3 at) {
		DoomFx.forced(level, SCARLET_BIG, at.x, at.y + 1, at.z, 24, 0.35, 0.7, 0.35, 0.02);
		DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.9, at.z, 10, 0.3, 0.6, 0.3, 0.02);
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, getSoundSource(), volume, pitch);
	}

	private void say(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 40 * 40) {
				p.sendSystemMessage(Component.translatable("message.projecthero.heliodor.name").withStyle(ChatFormatting.RED)
						.append(Component.translatable("message.projecthero.heliodor." + key).withStyle(ChatFormatting.WHITE)));
			}
		}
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
		if (!copy() && level() instanceof ServerLevel level) {
			clear(level);
		}
		super.remove(reason);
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
	public boolean isPickable() {
		return !gone() && super.isPickable();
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
	protected SoundEvent getDeathSound() {
		return SoundEvents.ILLUSIONER_MIRROR_MOVE;
	}
}
