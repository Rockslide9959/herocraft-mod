package com.projecthero.mod.incursion.entity;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.incursion.IncursionConfig;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what {@link EmeraldEntity} and {@link AmethystEntity} share. They fight as a pair in Doom's courtyard: a blade up close, bolts from
 * afar, and every few seconds one of their own tricks. Beaten, a witch goes down on her knees ({@link #KNEEL}); Doom restores her
 * ({@link #restore}) unless her sister falls soon after. The castle ({@code LatveriaCastle}) keeps count. Never saved.
 */
public abstract class HaazarethEntity extends Monster {
	public static final int IDLE = 0, SLASH = 1, BOLTS = 2, SNARE = 12, STUN = 13, KNEEL = 14, RISE = 15;
	public static final int SLASH_HIT = 11, SLASH_END = 24, BOLT_FIRST = 16, BOLT_EVERY = 5, BOLTS_END = 48, RISE_TIME = 36, SNARE_AT = 30, SNARE_END = 56, THROWS = 5;
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(HaazarethEntity.class, EntityDataSerializers.INT);

	protected final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> action() != IDLE);
	private final ServerBossEvent bar;
	protected Vec3 home, mark = Vec3.ZERO;
	protected int age, sinceTrick, rest = 30;
	private int trick, stunFor, fighters = 1, restored, high;
	private float bruised;
	private boolean met;

	/** Client: when the present action began. */
	public float actionSeen = -1000;
	public int actionKeySeen;

	protected HaazarethEntity(EntityType<? extends HaazarethEntity> type, Level level, BossEvent.BossBarColor colour) {
		super(type, level);
		bar = new ServerBossEvent(type.getDescription(), colour, BossEvent.BossBarOverlay.PROGRESS);
		xpReward = 0;
		setPersistenceRequired();
		addTag(DoomCombat.DOOM_SIDE);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2600).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 6).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_DAMAGE, 8);
	}

	// ================================================================ what each of them adds

	/** The part of her text keys. */
	protected abstract String key();

	/** {@link HeliodorBoltEntity#SCARLET_BOLT} and so on. */
	protected abstract int colour();

	protected abstract DustParticleOptions dust();

	/** Her tricks, in the order she uses them. */
	protected abstract int[] tricks();

	/** One tick of one of her tricks. */
	protected abstract void trick(ServerLevel level, int move, LivingEntity t);

	/** The first tick of it. */
	protected abstract void starts(ServerLevel level, int move, LivingEntity t);

	/** Whatever she left lying about goes. */
	protected void clear(ServerLevel level) {
	}

	/** She is about to go down. False: not yet. */
	protected boolean falls(ServerLevel level) {
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ACTION, IDLE);
	}

	public int actionKey() {
		return entityData.get(ACTION);
	}

	public int action() {
		return actionKey() & 15;
	}

	public int actionAge() {
		return age;
	}

	/** On her knees. */
	public boolean down() {
		return action() == KNEEL;
	}

	/** How often Doom has raised her again. */
	public int restored() {
		return restored;
	}

	/** Where she waits, and which way she looks. */
	public void setHome(Vec3 at, float yaw, int fighters) {
		home = at;
		moveTo(at.x, at.y, at.z, yaw, 0);
		yBodyRot = yHeadRot = yaw;
		health(Math.max(1, fighters));
		setHealth(getMaxHealth());
	}

	// ================================================================ her tick

	protected void act(int id) {
		entityData.set(ACTION, ((actionKey() >> 4) + 1 & 0xFFFFF) << 4 | id);
		age = 0;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (home == null) {
			setHome(position(), getYRot(), 1);
		}
		age++;
		resetFallDistance();
		if (tickCount % 20 == 1) {
			crowd(level);
		}
		bar.setProgress(down() ? 0 : Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (down()) {
			getNavigation().stop();
			return;
		}
		if (action() == RISE) {
			getNavigation().stop();
			if (age >= RISE_TIME) {
				done(10);
			}
			return;
		}
		threat.tick();
		LivingEntity t = getTarget();
		if (t == null || !BossTargets.isVictim(this, t) || t.level() != level() || t.distanceToSqr(this) > 48 * 48) {
			t = threat.strongest();
			if (t == null) {
				t = victims(40).stream().filter(e -> e instanceof Player).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			}
			setTarget(t);
		}
		if (t == null) {
			getNavigation().stop();
			if (action() != IDLE) {
				clear(level);
				act(IDLE);
			}
			return;
		}
		if (!met) {
			met = true;
			say("greet");
		}
		sinceTrick++;
		bruised = Math.max(0, bruised - getMaxHealth() * 0.0006f);
		high = Might.above(this, t) ? high + 1 : 0;
		switch (action()) {
			case SLASH -> {
				getNavigation().stop();
				if (age < SLASH_HIT) {
					turn(t.position(), 14);
				} else if (age == SLASH_HIT) {
					slash();
				} else if (age >= SLASH_END) {
					done(14);
				}
			}
			case BOLTS -> {
				getNavigation().stop();
				turn(t.position(), 10);
				if (age >= BOLT_FIRST && (age - BOLT_FIRST) % BOLT_EVERY == 0 && age < BOLT_FIRST + BOLT_EVERY * THROWS) {
					bolt(level, t);
				}
				if (age >= BOLTS_END) {
					done(24);
				}
			}
			case STUN -> {
				getNavigation().stop();
				if (age % 10 == 0) {
					DoomFx.forced(level, ParticleTypes.CRIT, position().add(0, getBbHeight() + 0.2, 0), 4, 0.3, 0.05);
				}
				if (age >= stunFor) {
					done(10);
				}
			}
			case SNARE -> snare(level, t);
			case IDLE -> choose(level, t);
			default -> trick(level, action(), t);
		}
	}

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
			if (d > 10) {
				getNavigation().moveTo(t, 1.15);
			} else if (d > 2.6) {
				getNavigation().moveTo(t, 0.9);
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
		} else if (big && sinceTrick > (hurried() ? 70 : 115)) {
			begin(level, tricks()[trick++ % tricks().length], t);
		} else if (d < 3.1 && Math.abs(t.getY() - getY()) < 2.2) {
			begin(level, SLASH, t);
		} else if (d > 5 && hasLineOfSight(t)) {
			begin(level, BOLTS, t);
		}
	}

	/** Starts a move at once (also the castle and the tests). */
	public void begin(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		act(move);
		switch (move) {
			case SLASH -> sound(SoundEvents.TRIDENT_THROW.value(), 0.7f, 1.6f);
			case BOLTS -> sound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 1.1f);
			case SNARE -> {
				high = 0;
				sinceTrick = 0;
				sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.6f, 0.7f);
				if (t instanceof ServerPlayer p) {
					p.displayClientMessage(Component.translatable("message.projecthero.witch.hint.snare").withStyle(ink(), ChatFormatting.BOLD), true);
				}
			}
			default -> {
				sinceTrick = 0;
				starts(level, move, t);
			}
		}
	}

	/** Under half her health she gives nobody time to breathe. */
	private boolean hurried() {
		return getHealth() < getMaxHealth() * 0.5f;
	}

	protected void done(int pause) {
		act(IDLE);
		rest = hurried() ? pause / 2 : pause;
	}

	/** Down from the sky with whoever keeps out of her reach. */
	private void snare(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		turn(t.position(), 20);
		if (age % 2 == 0) {
			DoomFx.line(level, dust(), position().add(0, 1.7, 0), t.position().add(0, 1, 0), age < SNARE_AT ? 1.6 : 0.8);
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
			HeliodorEntity.strike(t, damageSources().indirectMagic(this, this), 8);
			begin(level, SLASH, t);
		} else if (age >= SNARE_END) {
			done(16);
		}
	}

	/** Leaves her open for {@code ticks}. */
	protected void stun(int ticks) {
		stunFor = ticks;
		act(STUN);
		sound(SoundEvents.SHIELD_BREAK, 1.2f, 0.8f);
	}

	protected void slash() {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.1f);
		for (LivingEntity e : victims(3.4)) {
			Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
			if (to.lengthSqr() < 0.5 || to.normalize().dot(f) > 0.35) {
				HeliodorEntity.strike(e, damageSources().mobAttack(this), 8);
			}
		}
	}

	protected void bolt(ServerLevel level, LivingEntity t) {
		HeliodorBoltEntity.shoot(level, this, position().add(0, 1.5, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(0.7)), t, colour(), 5);
		sound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.9f, 1.1f);
	}

	// ================================================================ being hit, going down, getting up

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!(level() instanceof ServerLevel)) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		Entity by = source.getEntity();
		if (by == null || by instanceof HaazarethEntity || DoomCombat.isDoomSide(by) || down() || action() == RISE) {
			return false;
		}
		boolean open = action() == STUN;
		amount = Math.min(open ? amount * 1.5f : amount, most() * (open ? 2 : 1));
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, amount);
			bruised += amount;
			if (action() == IDLE && bruised > getMaxHealth() * 0.06f && getTarget() instanceof LivingEntity t && level() instanceof ServerLevel level) { // she doesn't stand there and take it
				bruised = 0;
				if (Might.spot(this, t, 9) instanceof Vec3 to) {
					smoke(level, position());
					teleportTo(to.x, to.y, to.z);
					smoke(level, to);
					sound(SoundEvents.ENDERMAN_TELEPORT, 1, 1.2f);
					begin(level, BOLTS, t);
				}
			}
		}
		return hit;
	}

	/** One blow takes at most this much off her (twice that while she is stunned). */
	public float most() {
		return Math.max(24, getMaxHealth() * Might.WITCH_CAP);
	}

	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
			super.die(source);
			return;
		}
		setHealth(1);
		if (down() || !falls(level)) {
			return;
		}
		goDown(level);
	}

	protected void goDown(ServerLevel level) {
		clear(level);
		getNavigation().stop();
		setHealth(1);
		act(KNEEL);
		setTarget(null);
		say("down");
		smoke(level, position());
	}

	/** Doom raises her again with {@code share} of her health. */
	public void restore(ServerLevel level, float share) {
		restored++;
		setHealth(getMaxHealth() * share);
		act(RISE);
		smoke(level, position());
		sound(SoundEvents.TOTEM_USE, 0.7f, 0.6f);
	}

	/** Gone in smoke of her colour. */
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
			if (p.distanceToSqr(this) < 48 * 48 && !p.isSpectator()) {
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
		double want = IncursionConfig.get().pairHealth + (n - 1) * IncursionConfig.get().pairHealthPerExtraFighter;
		if (a != null && a.getBaseValue() != want) {
			float share = getHealth() / getMaxHealth();
			a.setBaseValue(Math.max(20, want));
			setHealth(getMaxHealth() * share);
		}
	}

	protected List<LivingEntity> victims(double range) {
		List<LivingEntity> l = BossTargets.victims(level(), this, getBoundingBox().inflate(range));
		l.removeIf(e -> e.distanceToSqr(this) > range * range);
		return l;
	}

	protected void turn(Vec3 to, float most) {
		Vec3 d = to.subtract(position());
		if (d.x * d.x + d.z * d.z > 1e-4) {
			setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), most));
		}
		yBodyRot = getYRot();
		setYHeadRot(getYRot());
		setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))), -40, 40));
	}

	protected void smoke(ServerLevel level, Vec3 at) {
		DoomFx.forced(level, dust(), at.x, at.y + 1, at.z, 24, 0.35, 0.7, 0.35, 0.02);
		DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.9, at.z, 10, 0.3, 0.6, 0.3, 0.02);
	}

	protected void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, getSoundSource(), volume, pitch);
	}

	/** What to do about it, for whoever is near. */
	protected void hint(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 40 * 40) {
				p.displayClientMessage(Component.translatable("message.projecthero." + key() + ".hint." + key).withStyle(ink(), ChatFormatting.BOLD), true);
			}
		}
	}

	protected abstract ChatFormatting ink();

	protected void say(String key) {
		for (Player p : level().players()) {
			if (p.distanceToSqr(this) < 48 * 48) {
				p.sendSystemMessage(Component.translatable("message.projecthero." + key() + ".name").withStyle(ink())
						.append(Component.translatable("message.projecthero." + key() + "." + key).withStyle(ChatFormatting.WHITE)));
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
		if (level() instanceof ServerLevel level) {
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
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}
}
