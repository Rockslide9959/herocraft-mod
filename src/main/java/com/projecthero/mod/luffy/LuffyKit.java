package com.projecthero.mod.luffy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.luffy.LuffyMoves.Kind;
import com.projecthero.mod.luffy.LuffyMoves.Move;
import com.projecthero.mod.luffy.network.LuffyFxPayload;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Luffy: runs the moves of {@link LuffyMoves} by kind. Every blow goes through {@link #hit} (Armament Haki, the per-hit cap,
 * squadmates never hit). Nothing breaks blocks: Ground Grab lifts block displays and the giant moves are particles and shockwaves.
 * Timed parts of a move (a gatling's blows, a slam's wind-up, a roll) are queued per player ({@link #TASKS}, UUID keys, cleared by
 * {@code ServerStateReset}).
 */
public final class LuffyKit {
	/** A queued step of a running move. */
	private static final class Task {
		int wait;
		final Consumer<ServerPlayer> run;

		Task(int wait, Consumer<ServerPlayer> run) {
			this.wait = wait;
			this.run = run;
		}
	}

	private static final Map<UUID, List<Task>> TASKS = new ConcurrentHashMap<>();
	/** Ground Grab's lifted displays (entity ids) per player, removed when the move ends. */
	private static final Map<UUID, List<Integer>> DISPLAYS = new ConcurrentHashMap<>();

	private LuffyKit() {
	}

	static void clearSessionState() {
		TASKS.clear();
		DISPLAYS.clear();
	}

	static void forget(UUID id) {
		TASKS.remove(id);
		DISPLAYS.remove(id);
	}

	/** Death, a new world, losing the power: every running move ends (Ground Grab's displays go). */
	static void endAll(ServerPlayer p) {
		TASKS.remove(p.getUUID());
		removeDisplays(p);
	}

	/** A move is still running (no new move starts until it ends). */
	public static boolean busy(ServerPlayer p) {
		List<Task> l = TASKS.get(p.getUUID());
		return l != null && !l.isEmpty();
	}

	static void later(ServerPlayer p, int wait, Consumer<ServerPlayer> run) {
		TASKS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(new Task(wait, run));
	}

	static void tick(ServerPlayer p) {
		List<Task> l = TASKS.get(p.getUUID());
		if (l == null || l.isEmpty()) {
			return;
		}
		List<Task> due = new ArrayList<>();
		for (Iterator<Task> it = l.iterator(); it.hasNext();) {
			Task t = it.next();
			if (--t.wait <= 0) {
				it.remove();
				due.add(t);
			}
		}
		for (Task t : due) {
			if (p.isAlive() && Luffy.hasPower(p)) {
				t.run.accept(p);
			}
		}
	}

	// ---------------------------------------------------------------- using a move

	/** Why a move can't be used now (null = it can). Client-safe apart from the stamina check, which the server makes. */
	public static String refusal(net.minecraft.world.entity.player.Player p, Move m) {
		if (Luffy.submerged(p)) {
			return "message.projecthero.luffy.water";
		}
		if (Luffy.shrunk(p)) {
			return "message.projecthero.luffy.shrunk";
		}
		if (m.kind() == Kind.RELEASE && (Luffy.peek(p) == null || Luffy.peek(p).absorbed <= 0f)) {
			return "message.projecthero.luffy.nothing_stored";
		}
		return null;
	}

	public static void use(ServerPlayer p, Move m) {
		if (m == null || LuffyScenes.playing(p)) {
			return;
		}
		String why = refusal(p, m);
		if (why != null) {
			Luffy.say(p, why, ChatFormatting.RED);
			return;
		}
		if (busy(p) && m.kind() != Kind.FLIGHT && m.kind() != Kind.DODGE) {
			return;
		}
		if (Luffy.cooldownRemaining(p, m.id()) > 0) {
			return;
		}
		if (!Luffy.spend(p, m.cost())) {
			Luffy.say(p, "message.projecthero.luffy.low_stamina", ChatFormatting.RED);
			return;
		}
		Luffy.startCooldown(p, m.id(), m.cooldown());
		Luffy.edit(p, n -> n.lastMoveAt = Luffy.now(p));
		Luffy.countUse(p, m.gear());
		switch (m.kind()) {
			case PUNCH -> punch(p, m);
			case GATLING -> gatling(p, m);
			case BAZOOKA -> bazooka(p, m);
			case WHIP -> whip(p, m);
			case SLAM -> slam(p, m);
			case STORM -> storm(p, m);
			case DASH_STRIKE -> dashStrike(p, m);
			case ROCKET -> rocket(p, m);
			case SWING -> swing(p, m);
			case BLINK -> blink(p, m);
			case GUARD, ABSORB, BRACE -> stance(p, m);
			case RELEASE -> release(p, m);
			case FLIGHT -> Luffy.toggleFlight(p);
			case LEAP -> leap(p, m);
			case ROLL -> roll(p, m);
			case DODGE -> dodge(p, m);
			case GROUND_GRAB -> groundGrab(p, m);
			case LIGHTNING_GRAB -> lightningGrab(p, m);
		}
	}

	// ---------------------------------------------------------------- the blow

	/** The cap, Armament Haki, the weakened body in water. Public for the tests. */
	public static float damage(net.minecraft.world.entity.player.Player p, Move m, float amount) {
		float dmg = amount;
		if (Luffy.armament(p)) {
			dmg *= LuffyConfig.ARMAMENT_MULT;
		}
		if (Luffy.wading(p)) {
			dmg *= 0.75f;
		}
		return Math.min(dmg, LuffyMoves.cap(m == null ? Luffy.gear(p) : m.gear()));
	}

	/** One blow. Squadmates, pets and (PvP off) players are never hit. */
	public static boolean hit(ServerPlayer p, LivingEntity t, Move m, float amount, Vec3 from) {
		if (t == null || t == p || !t.isAlive() || !HeroTargets.canHarm(p, t)) {
			return false;
		}
		float dmg = damage(p, m, amount);
		ServerLevel level = p.serverLevel();
		boolean landed;
		if (Luffy.armament(p)) {
			// part of an Armament blow goes straight through armour
			float pierce = dmg * LuffyConfig.ARMAMENT_PIERCE;
			landed = AbilityHelpers.hurtBurst(p, t, p.damageSources().playerAttack(p), dmg - pierce);
			if (t.isAlive()) {
				int inv = t.invulnerableTime;
				t.invulnerableTime = 0;
				AbilityHelpers.hurt(p, t, level.damageSources().indirectMagic(p, p), pierce);
				t.invulnerableTime = Math.max(inv, t.invulnerableTime);
			}
		} else {
			DamageSource src = m != null && m.has(LuffyMoves.FIRE) ? level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.IN_FIRE, p)
					: p.damageSources().playerAttack(p);
			landed = AbilityHelpers.hurtBurst(p, t, src, dmg);
		}
		if (!landed) {
			return false;
		}
		if (m != null) {
			if (m.has(LuffyMoves.FIRE)) {
				t.setRemainingFireTicks(Math.max(t.getRemainingFireTicks(), 100));
			}
			if (m.knock() > 0f && from != null) {
				AbilityHelpers.knockbackFrom(t, from, m.knock());
			}
			if (m.has(LuffyMoves.LIFT)) {
				AbilityHelpers.push(t, new Vec3(0, 0.6 + m.knock() * 0.15, 0));
			}
			if (m.has(LuffyMoves.TWIST)) {
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
			}
			if (m.has(LuffyMoves.LIGHTNING)) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
			}
		}
		Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
		level.sendParticles(Luffy.armament(p) ? Luffy.dust(0x15151A, 1.4f) : ParticleTypes.CRIT, c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.1);
		return true;
	}

	/** Everything harmable within {@code r} of {@code c}. */
	static List<LivingEntity> around(ServerPlayer p, Vec3 c, double r) {
		return AbilityHelpers.enemiesAround(p, c, r);
	}

	/** A blow on every creature round {@code c}, with the falloff of a shockwave (full in the middle, 60% at the edge). */
	static int area(ServerPlayer p, Move m, Vec3 c, double r, float amount) {
		int n = 0;
		for (LivingEntity e : around(p, c, r)) {
			double d = Math.sqrt(AbilityHelpers.distanceSqToBox(e, c));
			float k = (float) (1.0 - 0.4 * Math.min(1.0, d / Math.max(0.1, r)));
			if (hit(p, e, m, amount * k, c)) {
				n++;
			}
		}
		return n;
	}

	// ---------------------------------------------------------------- aiming

	/** Who a punch reaches: the creature on the look line, or (homing) the best one in a cone, round walls with {@code NO_WALLS}. */
	static LivingEntity target(ServerPlayer p, Move m, double range) {
		if (!m.has(LuffyMoves.HOMING)) {
			LivingEntity e = AbilityHelpers.raycastEntity(p, range);
			return e != null && HeroTargets.canHarm(p, e) ? e : null;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity e : around(p, eye, range)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			double dist = to.length();
			if (dist < 0.5 || dist > range) {
				continue;
			}
			double cos = to.normalize().dot(look);
			if (cos < 0.82) { // ~35 degrees either side
				continue;
			}
			if (!m.has(LuffyMoves.NO_WALLS) && !p.hasLineOfSight(e)) {
				continue;
			}
			double score = (1.0 - cos) * 40.0 + dist * 0.2;
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	/** Where a missed punch / slam stops: a block, or the full reach. */
	static Vec3 reach(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getLookAngle().scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return bhr.getType() == HitResult.Type.MISS ? end : bhr.getLocation();
	}

	static Vec3 centre(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	// ---------------------------------------------------------------- the stretched limb (client draws it)

	static void fx(ServerPlayer p, int limb, double length, float girth, int ticks, Move m) {
		int style = 0;
		if (m != null) {
			if (m.has(LuffyMoves.CURVE)) {
				style |= LuffyFxPayload.CURVE;
			}
			if (m.has(LuffyMoves.FIRE)) {
				style |= LuffyFxPayload.FIRE;
			}
			if (m.has(LuffyMoves.LIGHTNING)) {
				style |= LuffyFxPayload.LIGHTNING;
			}
		}
		if (Luffy.armament(p) || Luffy.gear(p) == LuffyGear.SNAKEMAN) {
			style |= LuffyFxPayload.BLACK;
		}
		LuffyFxPayload pay = new LuffyFxPayload(p.getId(), limb, (float) length, girth, ticks, style, p.getXRot());
		ServerPlayNetworking.send(p, pay);
		for (ServerPlayer viewer : PlayerLookup.tracking(p)) {
			if (viewer != p) {
				ServerPlayNetworking.send(viewer, pay);
			}
		}
	}

	static void sound(ServerPlayer p, Vec3 at, SoundEvent s, float vol, float pitch) {
		p.serverLevel().playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	private static int limbOf(Move m, ServerPlayer p) {
		if (m.has(LuffyMoves.FOOT)) {
			return p.tickCount % 2 == 0 ? LuffyFxPayload.RIGHT_LEG : LuffyFxPayload.LEFT_LEG;
		}
		return p.tickCount % 2 == 0 ? LuffyFxPayload.RIGHT_ARM : LuffyFxPayload.LEFT_ARM;
	}

	// ---------------------------------------------------------------- the kinds

	/** A stretched punch / kick: the limb shoots out (a tick of travel per 4 blocks), hits, snaps back. */
	static void punch(ServerPlayer p, Move m) {
		LivingEntity t = target(p, m, m.range());
		Vec3 eye = p.getEyePosition();
		Vec3 end = t != null ? centre(t) : reach(p, m.range());
		double len = end.distanceTo(eye);
		int travel = Math.max(1, (int) Math.ceil(len / (p.isSprinting() || Luffy.gear(p) == LuffyGear.GEAR2 ? 8.0 : 5.0)));
		fx(p, limbOf(m, p), len, m.scale(), travel + 6, m);
		sound(p, eye, m.scale() >= 3f ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.SLIME_SQUISH, 1.0f, m.scale() >= 3f ? 0.6f : 1.3f);
		later(p, travel, q -> {
			Vec3 at = t != null && t.isAlive() ? centre(t) : end;
			if (t != null) {
				hit(q, t, m, m.damage(), q.position());
			}
			if (m.radius() > 0) {
				for (LivingEntity e : around(q, at, m.radius())) {
					if (e != t) {
						hit(q, e, m, m.damage() * 0.6f, at);
					}
				}
			}
			impactFx(q, at, m);
		});
	}

	static void impactFx(ServerPlayer p, Vec3 at, Move m) {
		ServerLevel level = p.serverLevel();
		float big = Math.max(1f, m.scale());
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, Math.min(6, (int) big), big * 0.2, big * 0.2, big * 0.2, 0.0);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, (int) (6 * big), big * 0.3, big * 0.3, big * 0.3, 0.05);
		if (m.has(LuffyMoves.FIRE)) {
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 40, big * 0.4, big * 0.4, big * 0.4, 0.08);
		}
		sound(p, at, big >= 3f ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.PLAYER_ATTACK_STRONG, big >= 3f ? 0.8f : 1.0f, big >= 3f ? 1.3f : 0.9f);
	}

	/** Many blows into the cone ahead over {@code hits} ticks (two a tick past 8). */
	static void gatling(ServerPlayer p, Move m) {
		int hits = m.hits();
		int ticks = Math.max(4, hits <= 8 ? hits : (hits + 1) / 2 + 2);
		fx(p, m.has(LuffyMoves.FOOT) ? LuffyFxPayload.RIGHT_LEG : LuffyFxPayload.GATLING, m.range(), m.scale(), ticks + 4, m);
		int per = Math.max(1, (int) Math.ceil(hits / (double) ticks));
		int[] left = { hits };
		for (int i = 0; i < ticks; i++) {
			later(p, i + 1, q -> {
				int n = Math.min(per, left[0]);
				left[0] -= n;
				for (int k = 0; k < n; k++) {
					Vec3 look = q.getLookAngle();
					Vec3 c = q.getEyePosition().add(look.scale(m.range() * 0.55));
					List<LivingEntity> in = around(q, c, m.range() * 0.5 + m.radius());
					in.removeIf(e -> e.position().subtract(q.position()).normalize().dot(look) < 0.35);
					if (m.has(LuffyMoves.HOMING)) {
						LivingEntity h = target(q, m, m.range());
						if (h != null && !in.contains(h)) {
							in.add(h);
						}
					}
					for (LivingEntity e : in) {
						hit(q, e, m, m.damage(), q.position());
					}
					Vec3 r = c.add((q.getRandom().nextDouble() - 0.5) * 2.0, (q.getRandom().nextDouble() - 0.5) * 1.4, (q.getRandom().nextDouble() - 0.5) * 2.0);
					q.serverLevel().sendParticles(ParticleTypes.CRIT, r.x, r.y, r.z, 3, 0.2, 0.2, 0.2, 0.1);
				}
				if (q.tickCount % 2 == 0) {
					sound(q, q.getEyePosition(), SoundEvents.PLAYER_ATTACK_WEAK, 0.7f, 1.2f + q.getRandom().nextFloat() * 0.4f);
				}
			});
		}
	}

	/** Both palms, short and heavy: everything in front is thrown. */
	static void bazooka(ServerPlayer p, Move m) {
		LivingEntity t = target(p, m, m.range());
		Vec3 eye = p.getEyePosition();
		Vec3 end = t != null ? centre(t) : reach(p, m.range());
		double len = end.distanceTo(eye);
		fx(p, LuffyFxPayload.BOTH_ARMS, len, m.scale(), 14, m);
		sound(p, eye, SoundEvents.SLIME_SQUISH, 1.0f, 0.7f);
		later(p, 6, q -> {
			Vec3 at = t != null && t.isAlive() ? centre(t) : end;
			if (t != null) {
				hit(q, t, m, m.damage(), q.position());
			}
			for (LivingEntity e : around(q, at, m.radius())) {
				if (e != t) {
					hit(q, e, m, m.damage() * 0.6f, q.position());
				}
			}
			impactFx(q, at, m);
		});
	}

	/** A leg sweep all round him. */
	static void whip(ServerPlayer p, Move m) {
		fx(p, LuffyFxPayload.RIGHT_LEG, m.radius(), m.scale(), 10, m);
		sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
		later(p, 3, q -> {
			Vec3 c = q.position().add(0, 0.6, 0);
			area(q, m, c, m.radius(), m.damage());
			ServerLevel level = q.serverLevel();
			for (int i = 0; i < 24; i++) {
				double a = i / 24.0 * Math.PI * 2.0;
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x + Math.cos(a) * m.radius() * 0.8, c.y, c.z + Math.sin(a) * m.radius() * 0.8, 1, 0, 0, 0, 0);
			}
		});
	}

	/** The big wind-up hits: the limb rises, then lands on the aimed point (or round him when the aim is 0). */
	static void slam(ServerPlayer p, Move m) {
		Vec3 aim = m.range() <= 0 ? p.position() : groundAt(p, reach(p, m.range()));
		int wind = m.scale() >= 6f ? 16 : 10;
		fx(p, m.has(LuffyMoves.FOOT) ? LuffyFxPayload.RIGHT_LEG : LuffyFxPayload.RIGHT_ARM, Math.max(2.0, aim.distanceTo(p.getEyePosition())), m.scale(), wind + 8, m);
		ServerLevel level = p.serverLevel();
		sound(p, p.position(), m.scale() >= 4f ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.SLIME_SQUISH, 1.6f, 0.5f);
		level.sendParticles(ParticleTypes.CLOUD, aim.x, aim.y + 0.2, aim.z, 20, m.radius() * 0.4, 0.1, m.radius() * 0.4, 0.02);
		for (int i = 0; i < wind; i += 2) {
			later(p, i, q -> q.serverLevel().sendParticles(Luffy.dust(0xFFE070, 1.2f), aim.x, aim.y + 0.1, aim.z, 6, m.radius() * 0.5, 0.05, m.radius() * 0.5, 0.0));
		}
		later(p, wind, q -> {
			area(q, m, aim.add(0, 0.5, 0), m.radius(), m.damage());
			shockwave(q, aim, m.radius());
			impactFx(q, aim.add(0, 0.5, 0), m);
			for (ServerPlayer near : q.serverLevel().players()) {
				if (near.distanceToSqr(aim) < 30 * 30) {
					ServerPlayNetworking.send(near, new com.projecthero.mod.network.TitanShakePayload(Math.min(1.0f, m.scale() * 0.12f), 10));
				}
			}
		});
	}

	/** The ground under a point (for a slam's dust and ring), at most 6 blocks down. */
	static Vec3 groundAt(ServerPlayer p, Vec3 at) {
		BlockHitResult bhr = p.level().clip(new ClipContext(at.add(0, 0.5, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return bhr.getType() == HitResult.Type.MISS ? at : bhr.getLocation();
	}

	/** Dust in a ring of the ground's own block (looks only, nothing broken). */
	static void shockwave(ServerPlayer p, Vec3 c, double r) {
		ServerLevel level = p.serverLevel();
		BlockState ground = level.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
		if (ground.isAir()) {
			ground = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
		}
		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
		int n = (int) (r * 10);
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2.0;
			level.sendParticles(dust, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 3, 0.2, 0.1, 0.2, 0.15);
		}
	}

	/** A storm of blows on everything in a wide area ahead. */
	static void storm(ServerPlayer p, Move m) {
		fx(p, LuffyFxPayload.GATLING, m.range(), m.scale(), m.hits() * 2 + 6, m);
		for (int i = 0; i < m.hits(); i++) {
			later(p, 2 + i * 2, q -> {
				Vec3 c = q.getEyePosition().add(q.getLookAngle().scale(m.range() * 0.6));
				for (LivingEntity e : around(q, c, m.radius())) {
					hit(q, e, m, m.damage(), q.position());
				}
				q.serverLevel().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 20, m.radius() * 0.5, 1.0, m.radius() * 0.5, 0.2);
				sound(q, c, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 1.0f + q.getRandom().nextFloat() * 0.5f);
			});
		}
	}

	/** Through the air to the target (or as far as he aims), then the blow and a small blast. */
	static void dashStrike(ServerPlayer p, Move m) {
		LivingEntity t = AbilityHelpers.raycastEntity(p, m.range());
		if (t != null && !HeroTargets.canHarm(p, t)) {
			t = null;
		}
		Vec3 to;
		if (t != null) {
			Vec3 back = t.position().subtract(p.position()).normalize();
			to = t.position().subtract(back.scale(t.getBbWidth() * 0.5 + 1.0));
		} else {
			Vec3 r = reach(p, m.range());
			to = r.subtract(p.getLookAngle().scale(1.0));
		}
		to = safeSpot(p, to);
		Vec3 from = p.position();
		ServerLevel level = p.serverLevel();
		AbilityHelpers.line(level, from.add(0, 1, 0), to.add(0, 1, 0), m.has(LuffyMoves.LIGHTNING) ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CLOUD, 2.0);
		p.teleportTo(to.x, to.y, to.z);
		p.resetFallDistance();
		sound(p, to, SoundEvents.SLIME_JUMP, 1.4f, 0.6f);
		LivingEntity target = t;
		fx(p, LuffyFxPayload.BOTH_ARMS, 2.5, m.scale(), 10, m);
		later(p, 3, q -> {
			Vec3 at = target != null && target.isAlive() ? centre(target) : q.getEyePosition().add(q.getLookAngle().scale(2.0));
			if (target != null) {
				hit(q, target, m, m.damage(), q.position());
			}
			for (LivingEntity e : around(q, at, m.radius())) {
				if (e != target) {
					hit(q, e, m, m.damage() * 0.5f, q.position());
				}
			}
			impactFx(q, at, m);
		});
	}

	/** A spot near {@code to} with room for him (never inside blocks): steps back toward him until it fits. */
	static Vec3 safeSpot(ServerPlayer p, Vec3 to) {
		Vec3 from = p.position();
		for (int i = 0; i <= 10; i++) {
			Vec3 c = to.lerp(from, i / 10.0);
			AABB box = p.getBoundingBox().move(c.subtract(from));
			if (p.level().noCollision(p, box)) {
				return c;
			}
		}
		return from;
	}

	/** Grab what he aims at: a creature is pulled in to a headbutt; a block slingshots him to it. */
	static void rocket(ServerPlayer p, Move m) {
		LivingEntity t = target(p, m, m.range());
		Vec3 eye = p.getEyePosition();
		if (t != null) {
			fx(p, LuffyFxPayload.BOTH_ARMS, centre(t).distanceTo(eye), m.scale(), 12, m);
			Vec3 dir = centre(t).subtract(eye).normalize();
			AbilityHelpers.launchSelf(p, dir.scale(2.2).add(0, 0.25, 0));
			later(p, 5, q -> {
				if (t.isAlive() && q.distanceToSqr(t) < 36) {
					hit(q, t, m, m.damage(), q.position());
					impactFx(q, centre(t), m);
					AbilityHelpers.launchSelf(q, q.getDeltaMovement().scale(-0.3).add(0, 0.4, 0));
				}
			});
			return;
		}
		Vec3 end = reach(p, m.range());
		if (end.distanceTo(eye) >= m.range() - 0.1) {
			Luffy.say(p, "message.projecthero.luffy.nothing_to_grab", ChatFormatting.GRAY);
			Luffy.edit(p, n -> n.readyAt.remove(m.id())); // nothing to grab: no cooldown (the stamina is gone)
			return;
		}
		fx(p, LuffyFxPayload.BOTH_ARMS, end.distanceTo(eye), 1f, 10, m);
		sound(p, eye, SoundEvents.SLIME_SQUISH, 1.0f, 0.6f);
		Vec3 dir = end.subtract(eye).normalize();
		double dist = end.distanceTo(eye);
		AbilityHelpers.launchSelf(p, dir.scale(Math.min(3.2, 1.2 + dist * 0.09)).add(0, 0.35, 0));
		LuffyDamage.noFallFor(p, 60);
		// anything he passes on the way is hit
		for (int i = 1; i <= 8; i++) {
			later(p, i, q -> {
				for (LivingEntity e : around(q, q.position().add(0, 1, 0), 1.6 + m.radius())) {
					hit(q, e, m, m.damage() * 0.5f, q.position());
				}
			});
		}
	}

	/** Grab a block high ahead and swing: a long arc forward. */
	static void swing(ServerPlayer p, Move m) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		Vec3 up = new Vec3(look.x, Math.max(0.6, look.y + 0.6), look.z).normalize();
		BlockHitResult bhr = p.level().clip(new ClipContext(eye, eye.add(up.scale(m.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (bhr.getType() == HitResult.Type.MISS) {
			Luffy.say(p, "message.projecthero.luffy.nothing_to_grab", ChatFormatting.GRAY);
			Luffy.edit(p, n -> n.readyAt.remove(m.id()));
			return;
		}
		Vec3 anchor = bhr.getLocation();
		fx(p, LuffyFxPayload.RIGHT_ARM, anchor.distanceTo(eye), 1f, 16, m);
		sound(p, eye, SoundEvents.SLIME_SQUISH, 1.0f, 0.8f);
		Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
		double d = anchor.distanceTo(eye);
		AbilityHelpers.launchSelf(p, flat.scale(Math.min(2.4, 0.9 + d * 0.08)).add(0, 0.9, 0));
		LuffyDamage.noFallFor(p, 80);
	}

	/** A blink dash: there and gone in a puff of steam. */
	static void blink(ServerPlayer p, Move m) {
		Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
		Vec3 to = safeSpot(p, p.position().add(flat.scale(m.range())));
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
		p.teleportTo(to.x, to.y, to.z);
		level.sendParticles(ParticleTypes.CLOUD, to.x, to.y + 1, to.z, 20, 0.3, 0.6, 0.3, 0.05);
		sound(p, to, SoundEvents.FIRE_EXTINGUISH, 0.8f, 1.6f);
	}

	/** Balloon / Absorb / Brace: a stance for {@code hits} ticks. */
	static void stance(ServerPlayer p, Move m) {
		long until = Luffy.now(p) + m.hits();
		Luffy.edit(p, n -> {
			n.guardUntil = until;
			n.guardId = m.id();
		});
		Luffy.reconcile(p);
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		if (m.kind() == Kind.GUARD) {
			sound(p, c, SoundEvents.PUFFER_FISH_BLOW_UP, 1.4f, 0.8f);
			level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 20, 0.8, 0.8, 0.8, 0.05);
		} else if (m.kind() == Kind.ABSORB) {
			sound(p, c, SoundEvents.PUFFER_FISH_BLOW_UP, 1.6f, 0.5f);
		} else {
			sound(p, c, SoundEvents.ANVIL_PLACE, 0.6f, 0.6f);
		}
		later(p, m.hits(), Luffy::reconcile);
	}

	/** Tankman: every stored point of damage back at what he aims at (capped). */
	static void release(ServerPlayer p, Move m) {
		float stored = Luffy.state(p).absorbed;
		Luffy.edit(p, n -> n.absorbed = 0f);
		float dmg = Math.min(LuffyMoves.cap(m.gear()), Math.max(10f, stored));
		Move shot = new Move(m.id(), m.gear(), m.slot(), Kind.BAZOOKA, dmg, m.range(), m.radius(), 0f, 0, 1, m.knock(), m.scale(), m.flags());
		bazooka(p, shot);
		p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 40, 0.6, 0.6, 0.6, 0.1);
	}

	/** A huge bouncing leap. */
	static void leap(ServerPlayer p, Move m) {
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x * 1.6, 1.6, look.z * 1.6));
		LuffyDamage.noFallFor(p, 100);
		sound(p, p.position(), SoundEvents.SLIME_JUMP, 1.6f, 0.5f);
		p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(), p.getZ(), 20, 0.6, 0.1, 0.6, 0.05);
	}

	/** A charge along the ground: everything on the way is hit once. */
	static void roll(ServerPlayer p, Move m) {
		Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
		double speed = m.range() / Math.max(1, m.hits());
		List<LivingEntity> done = new ArrayList<>();
		sound(p, p.position(), SoundEvents.SLIME_SQUISH, 1.2f, 0.6f);
		for (int i = 0; i < m.hits(); i++) {
			later(p, i + 1, q -> {
				AbilityHelpers.launchSelf(q, new Vec3(flat.x * speed, Math.min(0.0, q.getDeltaMovement().y), flat.z * speed));
				for (LivingEntity e : around(q, q.position().add(0, 1, 0), 1.4 + m.radius())) {
					if (!done.contains(e) && hit(q, e, m, m.damage(), q.position())) {
						done.add(e);
					}
				}
				q.serverLevel().sendParticles(ParticleTypes.POOF, q.getX(), q.getY() + 0.5, q.getZ(), 3, 0.4, 0.3, 0.4, 0.02);
			});
		}
	}

	/** A moment of untouchable dodging and a sidestep. */
	static void dodge(ServerPlayer p, Move m) {
		Luffy.edit(p, n -> {
			n.guardUntil = Luffy.now(p) + m.hits();
			n.guardId = m.id();
		});
		Vec3 look = p.getLookAngle();
		Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(p.getRandom().nextBoolean() ? 1 : -1);
		AbilityHelpers.launchSelf(p, side.scale(m.range() * 0.25).add(0, 0.25, 0));
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.5, 0.3, 0.03);
		sound(p, p.position(), SoundEvents.SLIME_SQUISH_SMALL, 1.0f, 1.6f);
	}

	/**
	 * Gear 5 Ground Grab: the ground in front lifts like rubber (block displays copied from the real blocks, which never change), swings
	 * over, and is flung down on the aimed spot.
	 */
	static void groundGrab(ServerPlayer p, Move m) {
		ServerLevel level = p.serverLevel();
		Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
		Vec3 start = p.position().add(flat.scale(3.0));
		Vec3 aim = groundAt(p, reach(p, m.range()));
		List<Integer> ids = DISPLAYS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		List<Display.BlockDisplay> made = new ArrayList<>();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = 0; dz <= 3; dz++) {
				Vec3 side = new Vec3(-flat.z, 0, flat.x);
				Vec3 at = start.add(side.scale(dx)).add(flat.scale(dz));
				BlockPos pos = BlockPos.containing(at.x, p.getY() - 0.5, at.z);
				BlockState bs = level.getBlockState(pos);
				if (bs.isAir() || !bs.getFluidState().isEmpty()) {
					continue;
				}
				Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
				if (d == null) {
					continue;
				}
				d.setPos(pos.getX(), pos.getY(), pos.getZ());
				setDisplayBlock(d, bs);
				d.addTag("projecthero.luffy_ground");
				level.addFreshEntity(d);
				ids.add(d.getId());
				made.add(d);
			}
		}
		sound(p, start, SoundEvents.ROOTED_DIRT_BREAK, 2.0f, 0.5f);
		fx(p, LuffyFxPayload.BOTH_ARMS, 4.0, 2f, 30, m);
		// lift for 12 ticks, swing over for 8, then slam
		for (int t = 1; t <= 20; t++) {
			int tt = t;
			later(p, t, q -> {
				for (Display.BlockDisplay d : made) {
					if (!d.isAlive()) {
						continue;
					}
					Vec3 v = tt <= 12 ? new Vec3(0, 0.45, 0) : aim.subtract(d.position()).scale(1.0 / Math.max(1, 21 - tt));
					d.setPos(d.position().add(v));
				}
			});
		}
		later(p, 21, q -> {
			for (Display.BlockDisplay d : made) {
				d.discard();
			}
			removeDisplays(q);
			area(q, m, aim.add(0, 0.5, 0), m.radius(), m.damage());
			shockwave(q, aim, m.radius());
			impactFx(q, aim.add(0, 0.5, 0), new Move(m.id(), m.gear(), m.slot(), m.kind(), 0, 0, 0, 0, 0, 0, 0, 6f, 0));
		});
	}

	private static void setDisplayBlock(Display.BlockDisplay d, BlockState bs) {
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		tag.put("block_state", net.minecraft.nbt.NbtUtils.writeBlockState(bs));
		d.load(mergeIntoSaved(d, tag));
	}

	private static net.minecraft.nbt.CompoundTag mergeIntoSaved(Display.BlockDisplay d, net.minecraft.nbt.CompoundTag extra) {
		net.minecraft.nbt.CompoundTag all = new net.minecraft.nbt.CompoundTag();
		d.saveWithoutId(all);
		all.merge(extra);
		return all;
	}

	static void removeDisplays(ServerPlayer p) {
		List<Integer> ids = DISPLAYS.remove(p.getUUID());
		if (ids == null) {
			return;
		}
		for (int id : ids) {
			var e = p.serverLevel().getEntity(id);
			if (e != null && e.getTags().contains("projecthero.luffy_ground")) {
				e.discard();
			}
		}
	}

	/** Gear 5 Lightning Grab: a bolt from the sky caught in the hand and thrown down the look line. */
	static void lightningGrab(ServerPlayer p, Move m) {
		ServerLevel level = p.serverLevel();
		net.minecraft.world.entity.LightningBolt sky = EntityType.LIGHTNING_BOLT.create(level);
		if (sky != null) {
			sky.moveTo(p.getX(), p.getY(), p.getZ());
			sky.setVisualOnly(true);
			level.addFreshEntity(sky);
		}
		fx(p, LuffyFxPayload.RIGHT_ARM, 3.0, 1.2f, 20, m);
		later(p, 10, q -> {
			Vec3 eye = q.getEyePosition();
			Vec3 end = reach(q, m.range());
			AbilityHelpers.line(q.serverLevel(), eye, end, ParticleTypes.ELECTRIC_SPARK, 4.0);
			AbilityHelpers.line(q.serverLevel(), eye, end, ParticleTypes.END_ROD, 1.5);
			// everything along the line
			Vec3 dir = end.subtract(eye).normalize();
			double len = end.distanceTo(eye);
			List<LivingEntity> done = new ArrayList<>();
			for (double d = 1; d < len; d += 1.5) {
				for (LivingEntity e : around(q, eye.add(dir.scale(d)), m.radius())) {
					if (!done.contains(e) && hit(q, e, m, m.damage(), eye)) {
						done.add(e);
					}
				}
			}
			net.minecraft.world.entity.LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(q.serverLevel());
			if (bolt != null) {
				bolt.moveTo(end.x, end.y, end.z);
				bolt.setVisualOnly(true);
				q.serverLevel().addFreshEntity(bolt);
			}
			sound(q, end, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0f, 1.2f);
		});
	}

	// ---------------------------------------------------------------- Conqueror's Haki (hold V in Gear 5)

	public static void conqueror(ServerPlayer p) {
		if (Luffy.cooldownRemaining(p, "conqueror") > 0) {
			Luffy.say(p, "message.projecthero.luffy.conqueror_wait", ChatFormatting.GRAY, Luffy.cooldownRemaining(p, "conqueror") / 20 + 1);
			return;
		}
		Luffy.startCooldown(p, "conqueror", LuffyConfig.CONQUEROR_COOLDOWN);
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		int fainted = 0;
		for (LivingEntity e : around(p, c, LuffyConfig.CONQUEROR_RADIUS)) {
			boolean boss = Mob.class.isInstance(e) && (e.getType().is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags.BOSSES) || e.getMaxHealth() >= 150f);
			if (!boss && e.getMaxHealth() <= LuffyConfig.CONQUEROR_WEAK && !(e instanceof ServerPlayer) && HeroTargets.isHostile(p, e)) {
				// the weak faint where they stand
				e.hurt(p.damageSources().playerAttack(p), Float.MAX_VALUE);
				fainted++;
			} else {
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, boss ? LuffyConfig.CONQUEROR_BOSS_STUN : 80, 9, false, false, true));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, boss ? LuffyConfig.CONQUEROR_BOSS_STUN : 80, 2, false, false, true));
				if (e instanceof Mob mob) {
					mob.getNavigation().stop();
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			int r = i;
			later(p, i * 4, q -> {
				for (int k = 0; k < 60; k++) {
					double a = k / 60.0 * Math.PI * 2.0;
					double rr = 4 + r * 7;
					level.sendParticles(Luffy.dust(0x1A0A2A, 2.4f), c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr, 1, 0, 0.5, 0, 0);
				}
			});
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 80, 2.0, 1.5, 2.0, 0.3);
		sound(p, c, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.7f);
		sound(p, c, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.4f);
		for (ServerPlayer near : level.players()) {
			if (near.distanceToSqr(c) < 40 * 40) {
				ServerPlayNetworking.send(near, new com.projecthero.mod.network.TitanShakePayload(0.6f, 20));
			}
		}
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.luffy.conqueror", fainted)
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
	}

	/** Bounce a projectile back where it came from (Balloon, rubber vs bullets). */
	public static void bounce(Projectile proj, LivingEntity victim) {
		Vec3 v = proj.getDeltaMovement();
		proj.setDeltaMovement(v.scale(-0.8));
		proj.setOwner(victim);
		proj.hurtMarked = true;
		proj.setYRot(proj.getYRot() + 180f);
		if (victim.level() instanceof ServerLevel level) {
			level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 1.0f, 1.6f);
		}
	}

	/** For the tests and the HUD: the raw total of a move (before Haki), never above the cap. */
	public static float capped(Move m) {
		return Math.min(m.damage(), LuffyMoves.cap(m.gear()));
	}

	static float clamp01(float v) {
		return Mth.clamp(v, 0f, 1f);
	}
}
