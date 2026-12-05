package com.projecthero.mod.adamwarlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.adamwarlock.data.AdamWarlockState;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Adam Warlock's twelve moves (numbers in {@link AdamWarlockConfig}, keys in {@link AdamWarlockAbilityManager}). The per-player
 * {@link Run} holds creatures (the Judgement's marks, the confused mobs, portal reuse timers), so the map is dropped by
 * {@link #clearSessionState} (from {@code ServerStateReset} through {@code AdamWarlockMod}) and on leaving.
 */
public final class AdamWarlockMoves {
	/** Server-only bookkeeping for one player's running moves. */
	public static final class Run {
		long beamStart;
		/** Telepathy: confused mob id -> {the time it ends, the mob it was turned on (may be null)}. */
		final Map<UUID, Confused> confused = new HashMap<>();
		/** Portals: entity id -> the time it may go through again. */
		final Map<UUID, Long> portalReuse = new HashMap<>();
	}

	record Confused(Mob mob, long until, LivingEntity rival) {
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private AdamWarlockMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	static void forget(UUID id) {
		RUNS.remove(id);
	}

	static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	/** Death, a world change, leaving, revoke: confused mobs calm down, portal timers go. */
	static void endAll(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null) {
			r.confused.clear();
			r.portalReuse.clear();
		}
	}

	/** The cocoon closes: the beam and the Judgement stop (cooldowns run as if they finished). */
	static void endForCocoon(ServerPlayer p) {
		stopBeam(p);
		if (AdamWarlock.judging(p)) {
			AdamWarlockState n = AdamWarlock.state(p).copy();
			n.judgeStart = 0L;
			AdamWarlock.save(p, n);
		}
	}

	// ================================================================ routing

	/** A press. True if the move went off. */
	public static boolean use(ServerPlayer p, String id) {
		if (!canAct(p, id)) {
			return false;
		}
		return switch (id) {
			case AdamWarlockAbilityManager.BLAST -> blast(p);
			case AdamWarlockAbilityManager.STRIKE -> strike(p);
			case AdamWarlockAbilityManager.TRANSMUTE -> transmute(p);
			case AdamWarlockAbilityManager.NOVA -> nova(p);
			case AdamWarlockAbilityManager.JUDGE -> judge(p);
			case AdamWarlockAbilityManager.STEP -> step(p);
			case AdamWarlockAbilityManager.PORTAL -> portal(p);
			case AdamWarlockAbilityManager.TELEPATHY -> telepathy(p);
			case AdamWarlockAbilityManager.SIPHON -> siphon(p);
			case AdamWarlockAbilityManager.AWARE -> awareness(p);
			case AdamWarlockAbilityManager.COCOON -> cocoon(p);
			default -> false;
		};
	}

	public static boolean startHold(ServerPlayer p, String id) {
		if (AdamWarlockAbilityManager.BEAM.equals(id) && canAct(p, id)) {
			return startBeam(p);
		}
		return false;
	}

	public static void release(ServerPlayer p, String id) {
		if (AdamWarlockAbilityManager.BEAM.equals(id)) {
			stopBeam(p);
		}
	}

	/** Off cooldown, not in the cocoon, not mid-Judgement, and (for the Soul Gem moves) not locked by an overload. */
	private static boolean canAct(ServerPlayer p, String id) {
		if (AdamWarlock.cooldownRemaining(p, id) > 0 || AdamWarlock.cocooned(p) || AdamWarlock.judging(p)) {
			return false;
		}
		if (AdamWarlockAbilityManager.isSoulGem(id) && AdamWarlock.soulLocked(p)) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.soul_locked", ChatFormatting.DARK_PURPLE);
			return false;
		}
		return true;
	}

	// ================================================================ the per-tick work

	static void tick(ServerPlayer p) {
		long now = AdamWarlock.now(p);
		Run r = run(p);
		tickBeam(p, r, now);
		tickJudge(p, now);
		tickPortals(p, r, now);
		tickConfused(p, r, now);
	}

	// ================================================================ aim helpers

	static Vec3 blockEnd(ServerPlayer p, Vec3 from, Vec3 look, double range) {
		Vec3 to = from.add(look.scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return bhr.getType() == HitResult.Type.MISS ? to : bhr.getLocation();
	}

	static LivingEntity rayTarget(ServerPlayer p, Vec3 from, Vec3 end, double inflate) {
		EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, from, end, new AABB(from, end).inflate(inflate),
				e -> e != p && e.isPickable() && e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator(), from.distanceToSqr(end));
		return ehr != null && ehr.getEntity() instanceof LivingEntity le ? le : null;
	}

	/** The creature he's looking at within {@code range} (blocks stop the look). */
	static LivingEntity lookTarget(ServerPlayer p, double range, double inflate) {
		Vec3 from = p.getEyePosition();
		Vec3 end = blockEnd(p, from, p.getLookAngle(), range);
		return rayTarget(p, from, end, inflate);
	}

	static void line(ServerLevel level, Vec3 a, Vec3 b, int rgb, float size, double step) {
		double len = a.distanceTo(b);
		Vec3 d = len < 1.0e-4 ? Vec3.ZERO : b.subtract(a).scale(1.0 / len);
		for (double t = 0; t < len; t += step) {
			Vec3 at = a.add(d.scale(t));
			level.sendParticles(AdamWarlock.dust(rgb, size), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
	}

	// ================================================================ R: Quantum Blast

	static boolean blast(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.BLAST_COST)) {
			return false;
		}
		fireBlast(p);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.BLAST, AdamWarlockConfig.BLAST_COOLDOWN);
		return true;
	}

	/** The bolt: 24 to the first creature on the line, 12 to others within 2.5 of where it lands. Public for the tests. */
	public static int fireBlast(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		Vec3 end = blockEnd(p, eye, look, AdamWarlockConfig.BLAST_RANGE);
		LivingEntity first = rayTarget(p, eye, end, 0.4);
		Vec3 impact = first != null ? first.position().add(0, first.getBbHeight() * 0.5, 0) : end;
		int n = 0;
		if (first != null && AdamWarlock.hit(p, first, AdamWarlockConfig.BLAST_DAMAGE)) {
			n++;
		}
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, impact, AdamWarlockConfig.BLAST_SPLASH_RADIUS)) {
			if (e != first && AdamWarlock.hit(p, e, AdamWarlockConfig.BLAST_SPLASH)) {
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 hand = AdamWarlock.handPos(p);
		line(level, hand, impact, AdamWarlock.GOLD, 1.3f, 0.5);
		line(level, hand, impact, AdamWarlock.GOLD_PALE, 0.6f, 1.1);
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
		level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.8f), impact.x, impact.y, impact.z, 24, 0.6, 0.6, 0.6, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y, impact.z, 8, 0.3, 0.3, 0.3, 0.12);
		AdamWarlock.sound(level, hand, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 0.7f);
		AdamWarlock.sound(level, impact, SoundEvents.GENERIC_EXPLODE.value(), 0.35f, 1.6f);
		return n;
	}

	// ================================================================ Shift+R (hold): Soul Gem Beam

	private static boolean startBeam(ServerPlayer p) {
		if (AdamWarlock.beaming(p) || !AdamWarlock.spend(p, AdamWarlockConfig.BEAM_START_COST)) {
			return false;
		}
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.beam = true;
		AdamWarlock.save(p, n);
		run(p).beamStart = AdamWarlock.now(p);
		AdamWarlock.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.4f, 0.7f);
		return true;
	}

	static void stopBeam(ServerPlayer p) {
		if (!AdamWarlock.beaming(p)) {
			return;
		}
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.beam = false;
		AdamWarlock.save(p, n);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.BEAM, AdamWarlockConfig.BEAM_COOLDOWN);
	}

	private static void tickBeam(ServerPlayer p, Run r, long now) {
		if (!AdamWarlock.beaming(p)) {
			return;
		}
		Vec3 from = AdamWarlock.gemPos(p);
		Vec3 look = p.getLookAngle();
		if (BeamClash.locked(p)) {
			r.beamStart++; // locked in a clash: no drain, damage, strain or timer
			BeamClash.report(p, from, look, AdamWarlockConfig.BEAM_RANGE, 1.2f, AdamWarlock.SOUL);
			return;
		}
		if (!AdamWarlock.drain(p, AdamWarlockConfig.BEAM_COST_PER_SECOND) || now - r.beamStart > AdamWarlockConfig.BEAM_MAX_TICKS) {
			stopBeam(p);
			return;
		}
		if (AdamWarlock.addStrain(p, AdamWarlockConfig.BEAM_STRAIN_PER_SECOND / 20f)) {
			AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.BEAM, AdamWarlockConfig.BEAM_COOLDOWN);
			return; // overloaded: the beam was cut
		}
		BeamClash.report(p, from, look, AdamWarlockConfig.BEAM_RANGE, 1.2f, AdamWarlock.SOUL);
		Vec3 end = blockEnd(p, from, look, AdamWarlockConfig.BEAM_RANGE);
		LivingEntity target = rayTarget(p, from, end, 1.0);
		if (target != null && !BeamClash.inClash(p)
				&& com.projecthero.mod.hero.power.EyeBeamHits.due(p, "soul_gem_beam", target, AdamWarlockConfig.BEAM_HIT_INTERVAL)) {
			beamHit(p, target);
		}
		if ((now - r.beamStart) % 5 == 0) {
			ServerLevel level = (ServerLevel) p.level();
			Vec3 at = target != null ? target.position().add(0, target.getBbHeight() * 0.6, 0) : end;
			level.sendParticles(AdamWarlock.dust(AdamWarlock.SOUL, 1.3f), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.0);
			level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.02);
			if ((now - r.beamStart) % 10 == 0) {
				AdamWarlock.sound(level, from, SoundEvents.BEACON_AMBIENT, 0.5f, 1.6f);
			}
		}
	}

	/** One beam hit: 24 (armour-ignoring) and he heals 1. Public for the tests. */
	public static boolean beamHit(ServerPlayer p, LivingEntity target) {
		float dealt = AdamWarlock.soulHit(p, target, AdamWarlockConfig.BEAM_DAMAGE);
		if (dealt > 0f) {
			p.heal(AdamWarlockConfig.BEAM_HEAL);
			return true;
		}
		return false;
	}

	// ================================================================ G: Cosmic Strike

	static boolean strike(ServerPlayer p) {
		LivingEntity target = lookTarget(p, AdamWarlockConfig.STRIKE_REACH, 0.6);
		if (target == null || !HeroTargets.canHarm(p, target)) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!AdamWarlock.spend(p, AdamWarlockConfig.STRIKE_COST)) {
			return false;
		}
		strikeHit(p, target);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.STRIKE, AdamWarlockConfig.STRIKE_COOLDOWN);
		return true;
	}

	/** 26 and a launch along his look. Public for the tests. */
	public static boolean strikeHit(ServerPlayer p, LivingEntity target) {
		boolean hit = AdamWarlock.hit(p, target, AdamWarlockConfig.STRIKE_DAMAGE);
		if (hit && !AdamWarlock.isBoss(target)) {
			Vec3 push = p.getLookAngle().multiply(1, 0, 1);
			push = push.lengthSqr() < 1.0e-4 ? Vec3.ZERO : push.normalize().scale(AdamWarlockConfig.STRIKE_LAUNCH);
			target.push(push.x, AdamWarlockConfig.STRIKE_LIFT, push.z);
			target.hurtMarked = true;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = target.position().add(0, target.getBbHeight() * 0.6, 0);
		level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.6f), c.x, c.y, c.z, 18, 0.3, 0.3, 0.3, 0.0);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.3);
		AdamWarlock.sound(level, c, SoundEvents.PLAYER_ATTACK_STRONG, 0.9f, 0.7f);
		AdamWarlock.sound(level, c, SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 0.6f);
		return hit;
	}

	// ================================================================ Shift+G: Transmutation

	static boolean transmute(ServerPlayer p) {
		if (!AdamWarlock.hasEnergy(p, AdamWarlockConfig.TRANSMUTE_COST)) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.no_energy", ChatFormatting.GRAY);
			return false;
		}
		LivingEntity target = lookTarget(p, AdamWarlockConfig.TRANSMUTE_RANGE, 0.4);
		boolean done;
		if (target != null && HeroTargets.canHarm(p, target)) {
			done = transmuteCreature(p, target);
		} else {
			Vec3 from = p.getEyePosition();
			Vec3 to = from.add(p.getLookAngle().scale(AdamWarlockConfig.TRANSMUTE_RANGE));
			BlockHitResult bhr = p.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
			if (bhr.getType() == HitResult.Type.MISS) {
				AdamWarlock.say(p, "message.projecthero.adam_warlock.nothing_to_transmute", ChatFormatting.GRAY);
				return false;
			}
			int n = AdamWarlockTransmute.transmuteAround(p, bhr.getBlockPos());
			done = n > 0;
			if (done) {
				ServerLevel level = (ServerLevel) p.level();
				Vec3 c = Vec3.atCenterOf(bhr.getBlockPos());
				level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.4f), c.x, c.y, c.z, 40, 1.0, 1.0, 1.0, 0.0);
				level.sendParticles(ParticleTypes.ENCHANT, c.x, c.y, c.z, 40, 1.0, 1.0, 1.0, 0.5);
				AdamWarlock.sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.3f);
				AdamWarlock.sound(level, c, SoundEvents.ILLUSIONER_CAST_SPELL, 0.5f, 1.4f);
			} else {
				AdamWarlock.say(p, "message.projecthero.adam_warlock.nothing_to_transmute", ChatFormatting.GRAY);
			}
		}
		if (!done) {
			return false;
		}
		AdamWarlock.spend(p, AdamWarlockConfig.TRANSMUTE_COST);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.TRANSMUTE, AdamWarlockConfig.TRANSMUTE_COOLDOWN);
		return true;
	}

	/** A small, nameless, wild creature turns to gold (gone, gold nuggets left behind). Public for the tests. */
	public static boolean turnsToGold(LivingEntity e) {
		return e instanceof Mob && !(e instanceof AbstractVillager) && !(e instanceof TamableAnimal t && t.isTame()) && !e.hasCustomName()
				&& e.getMaxHealth() <= AdamWarlockConfig.GOLD_MAX_HEALTH && !AdamWarlock.isBoss(e);
	}

	/** The creature half of Transmutation. Public for the tests. */
	public static boolean transmuteCreature(ServerPlayer p, LivingEntity target) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
		if (turnsToGold(target)) {
			int nuggets = AdamWarlockConfig.GOLD_NUGGETS_MIN
					+ p.getRandom().nextInt(AdamWarlockConfig.GOLD_NUGGETS_MAX - AdamWarlockConfig.GOLD_NUGGETS_MIN + 1);
			ItemEntity drop = new ItemEntity(level, c.x, c.y, c.z, new ItemStack(Items.GOLD_NUGGET, nuggets));
			drop.setDefaultPickUpDelay();
			level.addFreshEntity(drop);
			level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 2.0f), c.x, c.y, c.z, 50, 0.4, target.getBbHeight() * 0.4, 0.4, 0.0);
			level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 20, 0.4, 0.4, 0.4, 0.3);
			AdamWarlock.sound(level, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0f, 0.8f);
			AdamWarlock.sound(level, c, SoundEvents.ILLUSIONER_CAST_SPELL, 0.5f, 1.2f);
			target.discard();
			return true;
		}
		boolean hit = AdamWarlock.hit(p, target, AdamWarlockConfig.TRANSMUTE_DAMAGE, p.damageSources().indirectMagic(p, p));
		if (hit) {
			target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AdamWarlockConfig.TRANSMUTE_SLOW_TICKS, 2, false, true), p);
		}
		level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.6f), c.x, c.y, c.z, 30, 0.4, target.getBbHeight() * 0.4, 0.4, 0.0);
		AdamWarlock.sound(level, c, SoundEvents.ILLUSIONER_CAST_SPELL, 0.5f, 1.0f);
		return hit;
	}

	// ================================================================ Z: Cosmic Nova

	static boolean nova(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.NOVA_COST)) {
			return false;
		}
		novaBlast(p);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.NOVA, AdamWarlockConfig.NOVA_COOLDOWN);
		return true;
	}

	/** 28 to everything within 7, flung up and out. Public for the tests. Returns how many it hit. */
	public static int novaBlast(ServerPlayer p) {
		Vec3 c = p.position().add(0, 1.0, 0);
		int n = 0;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, AdamWarlockConfig.NOVA_RADIUS)) {
			if (AdamWarlock.hit(p, e, AdamWarlockConfig.NOVA_DAMAGE)) {
				n++;
				if (!AdamWarlock.isBoss(e)) {
					Vec3 away = e.position().subtract(p.position()).multiply(1, 0, 1);
					away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : away.normalize();
					e.push(away.x * AdamWarlockConfig.NOVA_PUSH, AdamWarlockConfig.NOVA_LIFT, away.z * AdamWarlockConfig.NOVA_PUSH);
					e.hurtMarked = true;
				}
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		for (int ring = 1; ring <= 3; ring++) {
			double r = AdamWarlockConfig.NOVA_RADIUS * ring / 3.0;
			int points = 18 * ring;
			for (int i = 0; i < points; i++) {
				double a = Math.PI * 2 * i / points;
				level.sendParticles(AdamWarlock.dust(ring == 3 ? AdamWarlock.GOLD_PALE : AdamWarlock.GOLD, 1.5f), c.x + Math.cos(a) * r, c.y - 0.6,
						c.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.5, 0.5, 0.5, 0.35);
		AdamWarlock.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.3f);
		AdamWarlock.sound(level, c, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.8f);
		return n;
	}

	// ================================================================ Shift+Z: Soul Gem Judgement

	static boolean judge(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.JUDGE_COST)) {
			return false;
		}
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.judgeStart = AdamWarlock.now(p);
		AdamWarlock.save(p, n);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.JUDGE, AdamWarlockConfig.JUDGE_COOLDOWN);
		boolean overloaded = AdamWarlock.addStrain(p, AdamWarlockConfig.JUDGE_STRAIN);
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = AdamWarlock.gemPos(p);
		AdamWarlock.sound(level, c, SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.5f);
		AdamWarlock.sound(level, c, SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.7f);
		p.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.judgement").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC), true);
		if (overloaded) {
			endJudge(p);
		}
		return true;
	}

	private static void endJudge(ServerPlayer p) {
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.judgeStart = 0L;
		AdamWarlock.save(p, n);
	}

	private static void tickJudge(ServerPlayer p, long now) {
		AdamWarlockState s = AdamWarlock.state(p);
		if (s.judgeStart <= 0L) {
			return;
		}
		long age = now - s.judgeStart;
		// he hovers while the gem works
		p.setDeltaMovement(0, age < 10 ? 0.06 : 0.0, 0);
		p.hurtMarked = true;
		p.resetFallDistance();
		ServerLevel level = (ServerLevel) p.level();
		Vec3 gem = AdamWarlock.gemPos(p);
		if (age < AdamWarlockConfig.JUDGE_TICKS) {
			if (age % AdamWarlockConfig.JUDGE_DRAIN_INTERVAL == 0) {
				judgeDrain(p);
			}
			if (age % 2 == 0) {
				level.sendParticles(AdamWarlock.dust(AdamWarlock.SOUL, 1.2f), gem.x, gem.y, gem.z, 4, 0.2, 0.2, 0.2, 0.0);
			}
			return;
		}
		judgeFinish(p);
		endJudge(p);
	}

	/** Every 5 ticks of the channel: 8 to each enemy within 16, a green tether, he heals a quarter of it. Public for the tests. */
	public static int judgeDrain(ServerPlayer p) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 gem = AdamWarlock.gemPos(p);
		int n = 0;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.position(), AdamWarlockConfig.JUDGE_RADIUS)) {
			float dealt = AdamWarlock.soulHit(p, e, AdamWarlockConfig.JUDGE_DRAIN);
			if (dealt > 0f) {
				n++;
				p.heal(dealt * AdamWarlockConfig.JUDGE_HEAL_SHARE);
				line(level, e.position().add(0, e.getBbHeight() * 0.6, 0), gem, AdamWarlock.SOUL, 0.9f, 0.6);
			}
		}
		return n;
	}

	/** The end of the channel: 55 to every enemy within 16; a non-boss left at 15% or less has its soul taken. Public for the tests. */
	public static int judgeFinish(ServerPlayer p) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position().add(0, 1.0, 0);
		int n = 0;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.position(), AdamWarlockConfig.JUDGE_RADIUS)) {
			if (AdamWarlock.soulHit(p, e, AdamWarlockConfig.JUDGE_DAMAGE) > 0f) {
				n++;
			}
			if (e.isAlive() && !(e instanceof Player) && !AdamWarlock.isBoss(e) && e.getHealth() <= e.getMaxHealth() * AdamWarlockConfig.JUDGE_EXECUTE) {
				AdamWarlock.soulHit(p, e, AdamWarlockConfig.MAX_HIT);
			}
			Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0);
			level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 8, 0.3, 0.4, 0.3, 0.05);
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(AdamWarlock.dust(AdamWarlock.SOUL, 2.0f), c.x, c.y, c.z, 80, 3.0, 1.5, 3.0, 0.0);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 40, 2.5, 1.0, 2.5, 0.05);
		AdamWarlock.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.8f);
		AdamWarlock.sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.4f);
		return n;
	}

	// ================================================================ X: Quantum Step

	static boolean step(ServerPlayer p) {
		Vec3 dest = stepDestination(p, AdamWarlockConfig.STEP_RANGE);
		if (dest == null) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.no_room", ChatFormatting.GRAY);
			return false;
		}
		if (!AdamWarlock.spend(p, AdamWarlockConfig.STEP_COST)) {
			return false;
		}
		teleport(p, dest);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.STEP, AdamWarlockConfig.STEP_COOLDOWN);
		return true;
	}

	/** Where a Quantum Step along his look lands (on the surface he points at, or the full range in the air); null = no room. */
	public static Vec3 stepDestination(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 to = eye.add(p.getLookAngle().scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 want;
		if (bhr.getType() == HitResult.Type.MISS) {
			want = to.subtract(0, p.getEyeHeight(), 0);
		} else if (bhr.getDirection() == net.minecraft.core.Direction.UP) {
			want = bhr.getLocation();
		} else {
			Vec3 n = Vec3.atLowerCornerOf(bhr.getDirection().getNormal());
			want = bhr.getLocation().add(n.scale(0.6)).subtract(0, p.getEyeHeight() * 0.5, 0);
		}
		return safeSpot(p, want);
	}

	/** The nearest spot at or just above {@code want} where his body fits; null when there is none within 3 up. */
	static Vec3 safeSpot(Entity e, Vec3 want) {
		double w = e.getBbWidth() / 2.0;
		double h = e.getBbHeight();
		for (int up = 0; up <= 6; up++) {
			Vec3 at = want.add(0, up * 0.5, 0);
			AABB box = new AABB(at.x - w, at.y, at.z - w, at.x + w, at.y + h, at.z + w);
			if (e.level().noCollision(e, box) && e.level().getWorldBorder().isWithinBounds(BlockPos.containing(at))) {
				return at;
			}
		}
		return null;
	}

	static void teleport(ServerPlayer p, Vec3 dest) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 from = p.position().add(0, 1.0, 0);
		level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.6f), from.x, from.y, from.z, 30, 0.4, 0.8, 0.4, 0.0);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y, from.z, 30, 0.3, 0.7, 0.3, 0.1);
		AdamWarlock.sound(level, from, SoundEvents.CHORUS_FRUIT_TELEPORT, 0.6f, 1.3f);
		p.teleportTo(dest.x, dest.y, dest.z);
		p.resetFallDistance();
		Vec3 at = dest.add(0, 1.0, 0);
		level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD, 1.6f), at.x, at.y, at.z, 30, 0.4, 0.8, 0.4, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 10, 0.3, 0.6, 0.3, 0.08);
		AdamWarlock.sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.5f);
	}

	// ================================================================ Shift+X: Quantum Portal

	static boolean portal(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 flat = look.multiply(1, 0, 1);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 a = safeSpot(p, p.position().add(flat.scale(AdamWarlockConfig.PORTAL_NEAR)));
		Vec3 b = stepDestination(p, AdamWarlockConfig.PORTAL_RANGE);
		if (a == null || b == null || a.distanceTo(b) < AdamWarlockConfig.PORTAL_MIN_APART) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.no_room", ChatFormatting.GRAY);
			return false;
		}
		if (!AdamWarlock.spend(p, AdamWarlockConfig.PORTAL_COST)) {
			return false;
		}
		openPortals(p, a, b, p.getYRot());
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.PORTAL, AdamWarlockConfig.PORTAL_COOLDOWN);
		return true;
	}

	/** Opens the linked pair at {@code a} and {@code b} (feet positions) for 15 s. Public for the tests. */
	public static void openPortals(ServerPlayer p, Vec3 a, Vec3 b, float yaw) {
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.portal = new ArrayList<>(List.of(a.x, a.y, a.z, b.x, b.y, b.z, (double) yaw));
		n.portalUntil = AdamWarlock.now(p) + AdamWarlockConfig.PORTAL_TICKS;
		AdamWarlock.save(p, n);
		run(p).portalReuse.clear();
		ServerLevel level = (ServerLevel) p.level();
		AdamWarlock.sound(level, a, SoundEvents.END_PORTAL_SPAWN, 0.25f, 1.8f);
		AdamWarlock.sound(level, b, SoundEvents.END_PORTAL_SPAWN, 0.25f, 1.8f);
	}

	static Vec3 portalEnd(AdamWarlockState s, int which) {
		int o = which * 3;
		return new Vec3(s.portal.get(o), s.portal.get(o + 1), s.portal.get(o + 2));
	}

	static AABB doorway(Vec3 feet) {
		double w = AdamWarlockConfig.PORTAL_HALF_WIDTH;
		return new AABB(feet.x - w, feet.y, feet.z - w, feet.x + w, feet.y + AdamWarlockConfig.PORTAL_HEIGHT, feet.z + w);
	}

	private static void tickPortals(ServerPlayer p, Run r, long now) {
		AdamWarlockState s = AdamWarlock.state(p);
		if (s.portal.size() != 7) {
			return;
		}
		if (s.portalUntil <= now) {
			AdamWarlockState n = s.copy();
			n.portal = new ArrayList<>();
			n.portalUntil = 0L;
			AdamWarlock.save(p, n);
			r.portalReuse.clear();
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 a = portalEnd(s, 0);
		Vec3 b = portalEnd(s, 1);
		double yaw = Math.toRadians(s.portal.get(6));
		if (now % 2 == 0) {
			ring(level, a, yaw, now);
			ring(level, b, yaw, now);
		}
		r.portalReuse.values().removeIf(t -> t <= now);
		passThrough(p, r, level, a, b, now);
		passThrough(p, r, level, b, a, now);
	}

	/** A standing gold oval facing along {@code yaw}, swirling. */
	private static void ring(ServerLevel level, Vec3 feet, double yaw, long now) {
		Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
		Vec3 mid = feet.add(0, AdamWarlockConfig.PORTAL_HEIGHT / 2.0, 0);
		int points = 20;
		for (int i = 0; i < points; i++) {
			double t = Math.PI * 2 * i / points + now * 0.15;
			Vec3 at = mid.add(side.scale(Math.cos(t) * AdamWarlockConfig.PORTAL_HALF_WIDTH * 1.1)).add(0, Math.sin(t) * AdamWarlockConfig.PORTAL_HEIGHT * 0.5, 0);
			level.sendParticles(AdamWarlock.dust(i % 3 == 0 ? AdamWarlock.GOLD_PALE : AdamWarlock.GOLD, 1.0f), at.x, at.y, at.z, 1, 0, 0, 0, 0.0);
		}
		level.sendParticles(ParticleTypes.PORTAL, mid.x, mid.y, mid.z, 3, 0.2, 0.5, 0.2, 0.3);
	}

	/** Everything stepping into {@code from}'s doorway comes out of {@code to}'s (1 s before it can go back). Returns how many. */
	static int passThrough(ServerPlayer p, Run r, ServerLevel level, Vec3 from, Vec3 to, long now) {
		int n = 0;
		for (Entity e : level.getEntities((Entity) null, doorway(from),
				e -> e.isAlive() && !e.isSpectator() && !e.isPassenger() && !e.isVehicle() && (e instanceof LivingEntity || e instanceof ItemEntity)
						&& !(e instanceof ArmorStand))) {
			Long until = r.portalReuse.get(e.getUUID());
			if (until != null && until > now) {
				continue;
			}
			Vec3 out = safeSpot(e, to);
			if (out == null) {
				continue;
			}
			r.portalReuse.put(e.getUUID(), now + AdamWarlockConfig.PORTAL_REUSE);
			Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, mid.x, mid.y, mid.z, 12, 0.2, 0.4, 0.2, 0.1);
			if (e instanceof ServerPlayer sp) {
				sp.teleportTo(out.x, out.y, out.z);
				sp.resetFallDistance();
			} else {
				e.teleportTo(out.x, out.y, out.z);
			}
			AdamWarlock.sound(level, out, SoundEvents.CHORUS_FRUIT_TELEPORT, 0.4f, 1.5f);
			n++;
		}
		return n;
	}

	/** Public for the tests: one pass of both doorways right now. */
	public static int portalPass(ServerPlayer p) {
		AdamWarlockState s = AdamWarlock.state(p);
		if (s.portal.size() != 7) {
			return 0;
		}
		ServerLevel level = (ServerLevel) p.level();
		long now = AdamWarlock.now(p);
		Run r = run(p);
		return passThrough(p, r, level, portalEnd(s, 0), portalEnd(s, 1), now) + passThrough(p, r, level, portalEnd(s, 1), portalEnd(s, 0), now);
	}

	// ================================================================ C: Telepathic Assault

	static boolean telepathy(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.TELEPATHY_COST)) {
			return false;
		}
		telepathicWave(p);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.TELEPATHY, AdamWarlockConfig.TELEPATHY_COOLDOWN);
		return true;
	}

	/** The cone: 16 damage; mobs forget him and turn on each other; players reel. Public for the tests. Returns how many it hit. */
	public static int telepathicWave(ServerPlayer p) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, eye, AdamWarlockConfig.TELEPATHY_RANGE)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.lengthSqr() < 1.0e-4 || to.normalize().dot(look) >= AdamWarlockConfig.TELEPATHY_CONE) {
				hit.add(e);
			}
		}
		Run r = run(p);
		long now = AdamWarlock.now(p);
		int n = 0;
		for (LivingEntity e : hit) {
			boolean boss = AdamWarlock.isBoss(e);
			if (!AdamWarlock.hit(p, e, boss ? AdamWarlockConfig.TELEPATHY_BOSS_DAMAGE : AdamWarlockConfig.TELEPATHY_DAMAGE,
					p.damageSources().indirectMagic(p, p))) {
				continue;
			}
			n++;
			if (boss) {
				continue;
			}
			if (e instanceof Player victim) {
				victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, AdamWarlockConfig.TELEPATHY_PLAYER_TICKS, 0, false, true), p);
				victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AdamWarlockConfig.TELEPATHY_PLAYER_TICKS, 1, false, true), p);
			} else if (e instanceof Mob mob && e.isAlive()) {
				LivingEntity rival = null;
				double best = Double.MAX_VALUE;
				for (LivingEntity o : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(AdamWarlockConfig.TELEPATHY_RIVAL_RADIUS),
						o -> o != mob && o.isAlive() && HeroTargets.canHarm(p, o))) {
					double d = o.distanceToSqr(mob);
					if (d < best) {
						best = d;
						rival = o;
					}
				}
				mob.setTarget(rival);
				mob.getNavigation().stop();
				mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AdamWarlockConfig.TELEPATHY_CONFUSE_TICKS, 0, false, true), p);
				r.confused.put(mob.getUUID(), new Confused(mob, now + AdamWarlockConfig.TELEPATHY_CONFUSE_TICKS, rival));
			}
			Vec3 at = e.position().add(0, e.getBbHeight() + 0.3, 0);
			level.sendParticles(AdamWarlock.dust(AdamWarlock.PSYCHIC, 1.0f), at.x, at.y, at.z, 10, 0.3, 0.2, 0.3, 0.0);
		}
		for (double d = 1.0; d < AdamWarlockConfig.TELEPATHY_RANGE; d += 1.5) {
			Vec3 at = eye.add(look.scale(d));
			double spread = d * 0.45;
			level.sendParticles(AdamWarlock.dust(AdamWarlock.PSYCHIC, 1.1f), at.x, at.y, at.z, 4, spread * 0.5, spread * 0.3, spread * 0.5, 0.0);
			level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y, at.z, 3, spread * 0.5, spread * 0.3, spread * 0.5, 0.2);
		}
		AdamWarlock.sound(level, eye, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.7f, 1.2f);
		AdamWarlock.sound(level, eye, SoundEvents.EVOKER_CAST_SPELL, 0.5f, 1.5f);
		return n;
	}

	/** Confused mobs keep their minds off him (and his squad) until the confusion wears off. */
	private static void tickConfused(ServerPlayer p, Run r, long now) {
		if (r.confused.isEmpty()) {
			return;
		}
		r.confused.values().removeIf(c -> c.until() <= now || !c.mob().isAlive() || c.mob().level() != p.level());
		for (Confused c : r.confused.values()) {
			LivingEntity t = c.mob().getTarget();
			if (t instanceof Player pl && (pl == p || !HeroTargets.canHarm(p, pl))) {
				c.mob().setTarget(c.rival() != null && c.rival().isAlive() ? c.rival() : null);
			}
			if (now % 10 == 0) {
				Vec3 at = c.mob().position().add(0, c.mob().getBbHeight() + 0.3, 0);
				((ServerLevel) p.level()).sendParticles(AdamWarlock.dust(AdamWarlock.PSYCHIC, 0.8f), at.x, at.y, at.z, 2, 0.2, 0.1, 0.2, 0.0);
			}
		}
	}

	/** Public for the tests: the mob is still confused by {@code p}. */
	public static boolean isConfused(ServerPlayer p, Mob mob) {
		Confused c = run(p).confused.get(mob.getUUID());
		return c != null && c.until() > AdamWarlock.now(p);
	}

	// ================================================================ Shift+C: Soul Siphon

	static boolean siphon(ServerPlayer p) {
		LivingEntity target = lookTarget(p, AdamWarlockConfig.SIPHON_RANGE, 0.6);
		if (target == null || !HeroTargets.canHarm(p, target)) {
			AdamWarlock.say(p, "message.projecthero.adam_warlock.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!AdamWarlock.spend(p, AdamWarlockConfig.SIPHON_COST)) {
			return false;
		}
		siphonHit(p, target);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.SIPHON, AdamWarlockConfig.SIPHON_COOLDOWN);
		AdamWarlock.addStrain(p, AdamWarlockConfig.SIPHON_STRAIN);
		return true;
	}

	/** 26 armour-ignoring; he heals half of what it took and gets 10 energy back. Public for the tests. Returns the health taken. */
	public static float siphonHit(ServerPlayer p, LivingEntity target) {
		float dealt = AdamWarlock.soulHit(p, target, AdamWarlockConfig.SIPHON_DAMAGE);
		if (dealt > 0f) {
			p.heal(dealt * AdamWarlockConfig.SIPHON_HEAL_SHARE);
			AdamWarlock.absorb(p, AdamWarlockConfig.SIPHON_ENERGY);
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 from = target.position().add(0, target.getBbHeight() * 0.6, 0);
		line(level, from, AdamWarlock.gemPos(p), AdamWarlock.SOUL, 1.1f, 0.4);
		level.sendParticles(ParticleTypes.SOUL, from.x, from.y, from.z, 8, 0.3, 0.4, 0.3, 0.04);
		AdamWarlock.sound(level, from, SoundEvents.SOUL_ESCAPE.value(), 1.0f, 1.0f);
		AdamWarlock.sound(level, from, SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1.4f);
		return dealt;
	}

	// ================================================================ V: Cosmic Awareness

	static boolean awareness(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.AWARE_COST)) {
			return false;
		}
		int[] counts = awarenessPulse(p);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.AWARE, AdamWarlockConfig.AWARE_COOLDOWN);
		p.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.aware", counts[0], counts[1])
				.withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** Outlines on for 10 s; returns {hostiles, other players} within 48. Public for the tests. */
	public static int[] awarenessPulse(ServerPlayer p) {
		AdamWarlockState n = AdamWarlock.state(p).copy();
		n.awareUntil = AdamWarlock.now(p) + AdamWarlockConfig.AWARE_TICKS;
		AdamWarlock.save(p, n);
		int hostiles = 0;
		int players = 0;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(AdamWarlockConfig.AWARE_RADIUS),
				e -> e != p && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand))) {
			if (e instanceof Player) {
				players++;
			} else if (e instanceof net.minecraft.world.entity.monster.Enemy) {
				hostiles++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = AdamWarlock.gemPos(p);
		for (int i = 0; i < 32; i++) {
			double a = Math.PI * 2 * i / 32;
			level.sendParticles(AdamWarlock.dust(AdamWarlock.GOLD_PALE, 0.9f), p.getX() + Math.cos(a) * 2.5, p.getY() + 0.2, p.getZ() + Math.sin(a) * 2.5,
					1, 0, 0, 0, 0.0);
		}
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.1, 0.1, 0.1, 0.05);
		AdamWarlock.sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 1.8f);
		AdamWarlock.sound(level, c, SoundEvents.BEACON_POWER_SELECT, 0.4f, 2.0f);
		return new int[] { hostiles, players };
	}

	// ================================================================ Shift+V: Quantum Cocoon

	static boolean cocoon(ServerPlayer p) {
		if (!AdamWarlock.spend(p, AdamWarlockConfig.COCOON_COST)) {
			return false;
		}
		AdamWarlock.startCocoon(p, AdamWarlockState.COCOON_MANUAL, AdamWarlockConfig.COCOON_TICKS);
		AdamWarlock.startCooldown(p, AdamWarlockAbilityManager.COCOON, AdamWarlockConfig.COCOON_COOLDOWN);
		return true;
	}
}
