package com.projecthero.mod.ghostrider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.ghostrider.network.GhostRiderFxPayload;
import com.projecthero.mod.hellgate.entity.MephistoBoss;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the two moves that pass judgement.
 * <ul>
 *   <li><b>Penance Stare</b> (Z): he takes one creature by the throat, lifts it to his skull and burns its sins out through its eyes.
 *       What is too big or too rooted to lift (every boss) is stared down where it stands.</li>
 *   <li><b>Judgement Day</b> (Shift+Z, only while his fire burns blue, which it uses up): chains burst out of the ground round every
 *       guilty enemy near him, hold it, and drag it down into hellfire.</li>
 * </ul>
 * Nothing here is stored on a victim: who is held lives in this class and in the Rider's own synced state, so a victim is free the
 * moment either ends (his death, logout, change of dimension, the pillar, turning back, or the victim's own death).
 */
public final class GhostRiderJudgement {
	private static final class Stare {
		final LivingEntity target;
		final long start;
		boolean lifted;
		boolean judged;

		Stare(LivingEntity target, long start, boolean lifted) {
			this.target = target;
			this.start = start;
			this.lifted = lifted;
		}

		int strikeTick() {
			return target instanceof Player ? GhostRiderConfig.STARE_STRIKE_TICK_PLAYER : GhostRiderConfig.STARE_STRIKE_TICK;
		}
	}

	private static final class Judgement {
		final long start;
		final List<LivingEntity> bound = new ArrayList<>();
		boolean struck;

		Judgement(long start) {
			this.start = start;
		}
	}

	private static final Map<UUID, Stare> STARES = new ConcurrentHashMap<>();
	private static final Map<UUID, Judgement> JUDGEMENTS = new ConcurrentHashMap<>();

	private GhostRiderJudgement() {
	}

	static void clearSessionState() {
		STARES.clear();
		JUDGEMENTS.clear();
	}

	/** Lets go of everyone at once (the state's own fields are {@link GhostRiderState#clearMoves}). */
	static void clear(ServerPlayer p) {
		Stare st = STARES.remove(p.getUUID());
		if (st != null) {
			release(st);
		}
		JUDGEMENTS.remove(p.getUUID());
	}

	public static boolean staring(ServerPlayer p) {
		return STARES.containsKey(p.getUUID());
	}

	public static boolean judging(ServerPlayer p) {
		return JUDGEMENTS.containsKey(p.getUUID());
	}

	/** Is he holding someone's throat, or calling the chains? No other move starts, and he stands still. */
	public static boolean busy(ServerPlayer p) {
		if (STARES.containsKey(p.getUUID())) {
			return true;
		}
		Judgement j = JUDGEMENTS.get(p.getUUID());
		return j != null && p.level().getGameTime() - j.start < GhostRiderConfig.JUDGE_CAST_TICKS;
	}

	/** Is this creature held by any Rider's stare or chains, too tightly to strike back? (Never a player or a boss.) */
	static boolean helpless(Entity e) {
		if (!(e instanceof LivingEntity) || e instanceof Player || STARES.isEmpty() && JUDGEMENTS.isEmpty()) {
			return false;
		}
		for (Stare st : STARES.values()) {
			if (st.target == e && st.lifted) {
				return true;
			}
		}
		for (Judgement j : JUDGEMENTS.values()) {
			if (!j.struck && j.bound.contains(e) && !GhostRiderCombat.isBoss((LivingEntity) e)) {
				return true;
			}
		}
		return false;
	}

	// ================================================================ Z: Penance Stare

	public static void stare(ServerPlayer p) {
		if (GhostRiderChain.busy(p) || GhostRiderFire.breathing(p) || GhostRiderFire.shooting(p) || busy(p) || !GhostRider.canAct(p)) {
			return;
		}
		if (p.isPassenger() && !(p.getVehicle() instanceof HellCycleEntity)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.cycle_busy", ChatFormatting.GRAY);
			return;
		}
		LivingEntity target = AbilityHelpers.raycastEntity(p, GhostRiderConfig.STARE_RANGE);
		if (target == null || !GhostRiderCombat.isTarget(p, target)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_stare_target", ChatFormatting.GRAY);
			return;
		}
		if (!GhostRiderAbilities.begin(p, GhostRiderAbilities.STARE, GhostRiderConfig.STARE_COST)) {
			return;
		}
		if (p.isPassenger()) {
			p.stopRiding(); // he steps off to do this
		}
		GhostRiderChain.dropCombo(p);
		long now = p.level().getGameTime();
		boolean lift = GhostRiderChain.draggable(p, target);
		STARES.put(p.getUUID(), new Stare(target, now, lift));
		GhostRiderState n = GhostRider.state(p).copy();
		n.stareTarget = target.getId();
		n.stareLift = lift;
		n.stareAt = now;
		n.animId = GhostRiderState.ANIM_NONE;
		n.animStart = now;
		GhostRider.save(p, n);
		GhostRider.reconcile(p);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		GhostRiderAbilities.sound(p, SoundEvents.WITHER_AMBIENT, 1.0f, 0.4f);
		GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.5f);
		if (target instanceof ServerPlayer tp) {
			tp.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.stared_at").withStyle(ChatFormatting.DARK_RED), true);
		}
	}

	private static void release(Stare st) {
		LivingEntity t = st.target;
		if (st.lifted && t.isAlive()) {
			t.resetFallDistance();
			t.setDeltaMovement(Vec3.ZERO);
			t.hurtMarked = true;
		}
	}

	private static void endStare(ServerPlayer p, Stare st, int cooldown) {
		STARES.remove(p.getUUID());
		release(st);
		GhostRiderState n = GhostRider.state(p).copy();
		n.stareTarget = -1;
		n.stareLift = false;
		GhostRider.save(p, n);
		GhostRider.reconcile(p);
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.STARE, cooldown);
	}

	/** Where a lifted body's feet belong: its throat at the end of his raised arm. */
	public static Vec3 gripSpot(Player p, LivingEntity t) {
		Vec3 f = Vec3.directionFromRotation(0f, p.getYRot());
		double lift = Math.max(0.15, GhostRiderConfig.STARE_GRIP_HEIGHT - t.getBbHeight() * 0.74);
		return p.position().add(f.scale(GhostRiderConfig.STARE_GRIP_REACH + t.getBbWidth() * 0.45)).add(0, lift, 0);
	}

	private static void tickStare(ServerPlayer p, Stare st, long now) {
		LivingEntity t = st.target;
		long age = now - st.start;
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level()) {
			// (dead by the stare itself: the full cooldown; anything else took it from him)
			endStare(p, st, st.judged ? GhostRiderConfig.STARE_COOLDOWN : GhostRiderConfig.STARE_COOLDOWN / 4);
			return;
		}
		double most = GhostRiderConfig.STARE_RANGE + 4;
		if (!st.judged && (!GhostRider.canAct(p) || !GhostRiderCombat.isTarget(p, t) || t.distanceToSqr(p) > most * most || !p.hasLineOfSight(t))) {
			endStare(p, st, GhostRiderConfig.STARE_COOLDOWN / 4);
			return;
		}
		if (st.lifted && st.judged && age >= st.strikeTick() + 3) {
			castOff(p, st, t);
		}
		if (st.lifted) {
			hold(p, t, age);
		}
		ServerLevel level = GhostRiderAbilities.level(p);
		if (age % 10 == 4) {
			level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.6f, 0.5f + age * 0.012f);
			GhostRiderAbilities.sound(p, SoundEvents.FIRE_AMBIENT, 1.2f, 0.5f);
		}
		int strike = st.strikeTick();
		if (!st.judged && age >= strike) {
			st.judged = true;
			judge(p, t);
		} else if (age >= strike + GhostRiderConfig.STARE_END_TICKS) {
			endStare(p, st, GhostRiderConfig.STARE_COOLDOWN);
		}
	}

	/** Keeps a lifted body at the end of his arm. A player is only drawn there (his own client moves him). */
	private static void hold(ServerPlayer p, LivingEntity t, long age) {
		Vec3 d = gripSpot(p, t).subtract(t.position());
		t.resetFallDistance();
		if (t instanceof Player) {
			Vec3 v = d.scale(0.45);
			double most = 0.9;
			t.setDeltaMovement((v.length() > most ? v.normalize().scale(most) : v).add(0, 0.08, 0)); // (and gravity made up for)
			t.hurtMarked = true;
			return;
		}
		Vec3 step = age < 5 ? d.scale(1.0 / (5 - age)) : d; // snatched in over the first quarter second
		if (t.level().noCollision(t, t.getBoundingBox().move(step))) {
			t.setPos(t.getX() + step.x, t.getY() + step.y, t.getZ() + step.z);
		}
		t.setDeltaMovement(Vec3.ZERO);
		t.hurtMarked = true;
		float yaw = p.getYRot() + 180f;
		t.setYRot(yaw);
		t.setYBodyRot(yaw);
		t.setYHeadRot(yaw);
		calm(t);
		if (t instanceof Mob mob) {
			mob.getLookControl().setLookAt(p, 90f, 90f);
		}
	}

	/** Judged: he throws what is left away from him (so it isn't in his face when his own view comes back). */
	private static void castOff(ServerPlayer p, Stare st, LivingEntity t) {
		release(st);
		st.lifted = false;
		GhostRiderState n = GhostRider.state(p).copy();
		n.stareLift = false;
		GhostRider.save(p, n);
		Vec3 f = Vec3.directionFromRotation(0f, p.getYRot());
		t.setDeltaMovement(f.x * 0.75, 0.22, f.z * 0.75);
		t.hurtMarked = true;
		GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.7f);
	}

	private static void calm(LivingEntity t) {
		if (t instanceof Mob mob) {
			mob.getNavigation().stop();
		}
		if (t instanceof Creeper c) {
			c.setSwellDir(-1);
		}
	}

	private static void judge(ServerPlayer p, LivingEntity t) {
		ServerLevel level = GhostRiderAbilities.level(p);
		boolean blue = GhostRider.blue(p);
		float dmg = penanceDamage(p, t);
		GhostRiderCombat.strike(p, t, p.position(), dmg, 0.0, 0.0, 6);
		if (t instanceof MephistoBoss lord) {
			lord.penance(p); // v0.18.7: the Penance Stare staggers Mephisto
		}
		if (!blue && !(t instanceof MephistoBoss)) {
			// what it burned is spent (after the hit, which would otherwise feed some straight back); blue fire pays for itself
			GhostRiderState n = GhostRider.state(p).copy();
			n.vengeance = Math.max(0f, n.vengeance - GhostRiderConfig.STARE_VENGEANCE_SPENT);
			GhostRider.save(p, n);
		}
		Vec3 eyes = t.getEyePosition();
		level.sendParticles(GhostRider.flame(p), eyes.x, eyes.y, eyes.z, 26, 0.15, 0.12, 0.15, 0.07);
		level.sendParticles(ParticleTypes.SOUL, eyes.x, eyes.y, eyes.z, 10, 0.2, 0.2, 0.2, 0.04);
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0f, 0.4f);
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 1.2f, 0.5f);
		GhostRiderAbilities.sound(p, SoundEvents.BLAZE_SHOOT, 1.2f, 0.4f);
		GhostRiderCombat.shake(level, t.position(), 0.5f, 8, 10.0);
		if (t instanceof Mob mob && !GhostRiderCombat.isBoss(t) && t.isAlive()) {
			mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
		}
	}

	/** How hard the Penance Stare burns {@code target} for this Ghost Rider, before his form's and his Vengeance's share (tests read it too). */
	public static float penanceDamage(ServerPlayer p, LivingEntity target) {
		if (target instanceof MephistoBoss) {
			return MephistoBoss.PENANCE_DAMAGE; // v0.18.7: the Rider judges the one who sold him the Spirit
		}
		if (GhostRiderCombat.isBoss(target)) {
			return GhostRiderConfig.STARE_BOSS;
		}
		if (target instanceof ServerPlayer tp) {
			int kills = tp.getStats().getValue(Stats.CUSTOM.get(Stats.PLAYER_KILLS));
			return Math.min(GhostRiderConfig.STARE_PLAYER_MAX, GhostRiderConfig.STARE_PLAYER_BASE + kills * GhostRiderConfig.STARE_PER_PLAYER_KILL);
		}
		float vengeance = GhostRider.blue(p) ? GhostRiderConfig.VENGEANCE_MAX : GhostRider.vengeance(p);
		float dmg = Math.min(GhostRiderConfig.STARE_MAX, GhostRiderConfig.STARE_BASE + vengeance * GhostRiderConfig.STARE_PER_VENGEANCE
				+ GhostRiderDamage.guilt(target) * GhostRiderConfig.STARE_PER_GUILT);
		return target.getType().is(EntityTypeTags.UNDEAD) ? dmg * GhostRiderConfig.STARE_UNDEAD : dmg; // hardly a soul left to burn
	}

	// ================================================================ Shift+Z: Judgement Day

	/** Everything Judgement Day would take: guilty, his to harm, in sight; the nearest first. */
	static List<LivingEntity> guiltyNear(ServerPlayer p) {
		List<LivingEntity> out = GhostRiderCombat.within(p, p.position().add(0, 1, 0), GhostRiderConfig.JUDGE_RADIUS,
				e -> e.isAlive() && GhostRiderCombat.isTarget(p, e) && GhostRiderDamage.guilt(e) > 0 && p.hasLineOfSight(e));
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		return out.size() > GhostRiderConfig.JUDGE_MAX_TARGETS ? new ArrayList<>(out.subList(0, GhostRiderConfig.JUDGE_MAX_TARGETS)) : out;
	}

	public static void judgementDay(ServerPlayer p) {
		if (judging(p) || busy(p) || GhostRiderChain.busy(p) || GhostRiderFire.breathing(p) || GhostRiderFire.shooting(p) || !GhostRider.canAct(p)) {
			return;
		}
		if (!GhostRider.blue(p)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.needs_blue", ChatFormatting.GRAY, Math.round(GhostRider.vengeance(p)));
			return;
		}
		List<LivingEntity> guilty = guiltyNear(p);
		if (guilty.isEmpty()) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_guilty", ChatFormatting.GRAY);
			return;
		}
		if (!GhostRiderAbilities.begin(p, GhostRiderAbilities.JUDGEMENT, GhostRiderConfig.JUDGE_COST)) {
			return;
		}
		GhostRiderChain.dropCombo(p);
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.JUDGEMENT, GhostRiderConfig.JUDGE_COOLDOWN);
		long now = p.level().getGameTime();
		Judgement j = new Judgement(now);
		j.bound.addAll(guilty);
		JUDGEMENTS.put(p.getUUID(), j);
		GhostRiderState n = GhostRider.state(p).copy();
		n.judgeAt = now;
		n.judgeTargets = guilty.stream().map(Entity::getId).toList();
		n.blueUntil = now + GhostRiderConfig.JUDGE_STRIKE_TICK + 10; // the last of the blue fire goes into this
		n.animId = GhostRiderState.ANIM_JUDGEMENT;
		n.animStart = now;
		GhostRider.save(p, n);
		GhostRider.reconcile(p);
		GhostRiderAbilities.sound(p, SoundEvents.WITHER_SPAWN, 0.8f, 0.6f);
		GhostRiderAbilities.sound(p, SoundEvents.BELL_RESONATE, 1.2f, 0.5f);
		for (LivingEntity e : guilty) {
			if (e instanceof ServerPlayer tp) {
				tp.displayClientMessage(Component.translatable("message.projecthero.ghost_rider.judged").withStyle(ChatFormatting.DARK_RED), true);
			}
		}
	}

	private static void endJudgement(ServerPlayer p) {
		JUDGEMENTS.remove(p.getUUID());
		GhostRiderState n = GhostRider.state(p).copy();
		n.judgeAt = 0L;
		n.judgeTargets = List.of();
		GhostRider.save(p, n);
		GhostRider.reconcile(p);
	}

	private static void tickJudgement(ServerPlayer p, Judgement j, long now) {
		long age = now - j.start;
		ServerLevel level = GhostRiderAbilities.level(p);
		if (!GhostRider.canAct(p)) {
			endJudgement(p);
			return;
		}
		if (age == GhostRiderConfig.JUDGE_CAST_TICKS) {
			GhostRider.reconcile(p); // he may walk again
		}
		if (age == GhostRiderConfig.JUDGE_CHAINS_TICK) {
			// his fist hits the ground and the chains come up
			GhostRiderFxPayload.send(level, GhostRiderFxPayload.crack(p), p.position(), p.getYRot(), 4.0);
			GhostRiderFxPayload.send(level, GhostRiderFxPayload.ring(p), p.position(), p.getYRot(), GhostRiderConfig.JUDGE_RADIUS);
			GhostRiderAbilities.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.5f);
			GhostRiderCombat.shake(level, p.position(), 1.2f, 16, 26.0);
			for (LivingEntity e : j.bound) {
				if (e.isAlive() && e.level() == level) {
					Vec3 at = floor(level, e);
					GhostRiderFxPayload.send(level, GhostRiderFxPayload.crack(p), at, e.getYRot(), 1.2 + e.getBbWidth());
					level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 4, 0.4, 0.1, 0.4, 0.0);
					level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.6f, 0.5f);
				}
			}
		}
		if (age < GhostRiderConfig.JUDGE_CHAINS_TICK) {
			return;
		}
		if (!j.struck) {
			for (LivingEntity e : j.bound) {
				bind(p, e, age, level);
			}
			if (age >= GhostRiderConfig.JUDGE_STRIKE_TICK) {
				j.struck = true;
				for (LivingEntity e : j.bound) {
					dragDown(p, e, level);
				}
				GhostRiderCombat.shake(level, p.position(), 1.4f, 14, 26.0);
				GhostRiderAbilities.sound(p, SoundEvents.WITHER_DEATH, 0.7f, 0.6f);
			}
		} else if (age >= GhostRiderConfig.JUDGE_STRIKE_TICK + GhostRiderConfig.JUDGE_END_TICKS) {
			endJudgement(p);
		}
	}

	private static Vec3 floor(ServerLevel level, LivingEntity e) {
		return new Vec3(e.getX(), GhostRiderAbilities.groundY(level, e.position()), e.getZ());
	}

	private static void bind(ServerPlayer p, LivingEntity e, long age, ServerLevel level) {
		if (!e.isAlive() || e.level() != level || !GhostRiderCombat.isTarget(p, e)) {
			return;
		}
		if (e instanceof Player) {
			// a player is slowed to a crawl for a moment, never locked
			if (age < GhostRiderConfig.JUDGE_CHAINS_TICK + GhostRiderConfig.JUDGE_PLAYER_HOLD_TICKS) {
				AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, 5, 3);
			}
		} else if (GhostRiderCombat.isMovable(p, e)) {
			e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
			e.hurtMarked = true;
			calm(e);
		}
		if (age % 8 == 0) {
			Vec3 at = floor(level, e);
			level.sendParticles(GhostRider.flame(p), at.x, at.y + 0.1, at.z, 5, e.getBbWidth() * 0.5, 0.05, e.getBbWidth() * 0.5, 0.02);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.9f, 0.5f);
		}
	}

	private static void dragDown(ServerPlayer p, LivingEntity e, ServerLevel level) {
		if (!e.isAlive() || e.level() != level) {
			return;
		}
		double most = GhostRiderConfig.JUDGE_RADIUS * 2;
		if (e.distanceToSqr(p) > most * most) {
			return; // it got away
		}
		Vec3 at = floor(level, e);
		GhostRiderCombat.strike(p, e, p.position(), e instanceof Player ? GhostRiderConfig.JUDGE_DAMAGE_PLAYER : GhostRiderConfig.JUDGE_DAMAGE, 0.0, 0.0, 6);
		for (int k = 0; k < 6; k++) {
			level.sendParticles(GhostRider.flame(p), at.x, at.y + k * 0.45, at.z, 6, 0.3 + e.getBbWidth() * 0.2, 0.2, 0.3 + e.getBbWidth() * 0.2, 0.05);
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 6, 0.4, 0.3, 0.4, 0.02);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2f, 0.4f);
	}

	// ================================================================ tick

	static void tick(ServerPlayer p, long now) {
		Stare st = STARES.get(p.getUUID());
		if (st != null) {
			tickStare(p, st, now);
		}
		Judgement j = JUDGEMENTS.get(p.getUUID());
		if (j != null) {
			tickJudgement(p, j, now);
		}
	}
}
