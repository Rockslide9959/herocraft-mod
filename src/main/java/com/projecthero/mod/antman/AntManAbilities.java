package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Ant-Man's moves (see {@code docs/ANT_MAN_DESIGN.md}). Each key's move depends on his size: normal, tiny (H) or Giant-Man
 * (Shift+H). The dashes and blinks run as a short {@link Session} ticked from {@link AntMan#tick}; while one runs (and while he is
 * resizing) the clients draw afterimages ({@code AntManState.trailUntil}).
 */
public final class AntManAbilities {
	// normal size
	public static final String SHRINK_STRIKE = "shrink_strike";
	public static final String PYM_DISC = "pym_disc";
	public static final String SWARM = "ant_swarm";
	public static final String STING = "bullet_ant_sting";
	public static final String DISTRACT = "crazy_ant_distraction";
	public static final String BARRAGE = "pym_barrage";
	public static final String LEAP = "pym_leap";
	public static final String ANTONY = "call_antony";
	public static final String UPPERCUT = "grow_uppercut";
	public static final String COMMAND = "ant_command";
	public static final String RECALL = "ant_recall";
	// tiny
	public static final String BULLET_PUNCH = "bullet_punch";
	public static final String ZIP = "zip";
	public static final String POP_UP = "pop_up";
	// giant
	public static final String SWAT = "giant_swat";
	public static final String STOMP = "stomp";
	public static final String STRIDE = "giant_stride";
	public static final String CLAP = "thunder_clap";

	private static final int S_STRIKE = 1, S_LEAP = 2, S_ZIP = 3, S_POPUP = 4, S_BARRAGE = 5, S_STRIDE = 6, S_UPPERCUT = 7;

	/** A running dash / blink. */
	private static final class Session {
		final int kind;
		final long start;
		int targetId = -1;
		final List<Integer> queue = new ArrayList<>();
		int hits;
		boolean done;

		Session(int kind, long start) {
			this.kind = kind;
			this.start = start;
		}
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
	/** Mobs a Red Pym Disc shrank: entity UUID -> game time it wears off (the modifier lives on the mob, this only times it). */
	private static final Map<UUID, Long> DISCED = new ConcurrentHashMap<>();
	private static final net.minecraft.resources.ResourceLocation DISC_SCALE = com.projecthero.mod.hero.power.PowerToggles.id("antman_disc_scale");
	private static final net.minecraft.resources.ResourceLocation DISC_DAMAGE_ID = com.projecthero.mod.hero.power.PowerToggles.id("antman_disc_damage");

	private AntManAbilities() {
	}

	static void clearSessionState() {
		SESSIONS.clear();
		DISCED.clear();
	}

	static void forget(UUID id) {
		SESSIONS.remove(id);
	}

	/** The suit came off / he died: stop whatever runs. */
	static void clear(ServerPlayer p) {
		SESSIONS.remove(p.getUUID());
	}

	/** A short scale pop on top of his size (the Grow Uppercut), or 1. */
	static float scaleBoost(ServerPlayer p, long now) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null || s.kind != S_UPPERCUT) {
			return 1f;
		}
		long t = now - s.start;
		if (t < 0 || t > 10) {
			return 1f;
		}
		return (float) (1.0 + 0.6 * Math.sin(Math.PI * t / 10.0));
	}

	// ---------------------------------------------------------------- shared

	static boolean ready(ServerPlayer p, String id) {
		int cd = AntMan.cooldownRemaining(p, id);
		if (cd > 0) {
			AntMan.say(p, "message.projecthero.antman.cooldown", ChatFormatting.GRAY,
					net.minecraft.network.chat.Component.translatable("projecthero.antman.ability." + id), String.format(java.util.Locale.ROOT, "%.1f", cd / 20f));
			return false;
		}
		return true;
	}

	static void cooldown(ServerPlayer p, String id, int ticks) {
		AntManState n = AntMan.state(p).copy();
		n.abilityReadyAt.put(id, p.level().getGameTime() + ticks);
		AntMan.save(p, n);
	}

	/** Afterimages for the next {@code ticks}. */
	static void trail(ServerPlayer p, int ticks) {
		AntManState s = AntMan.state(p);
		long until = p.level().getGameTime() + ticks;
		if (s.trailUntil >= until) {
			return;
		}
		AntManState n = s.copy();
		n.trailUntil = until;
		AntMan.save(p, n);
	}

	private static float dmg(ServerPlayer p, float base) {
		return base + (AntMan.scott(p) ? AntManConfig.SCOTT_BONUS : 0f);
	}

	private static ServerLevel level(ServerPlayer p) {
		return p.serverLevel();
	}

	private static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}

	/** What he is looking at, out to {@code range} blocks (his eyes are wherever his size puts them). */
	private static LivingEntity target(ServerPlayer p, double range) {
		LivingEntity t = AbilityHelpers.raycastEntity(p, range);
		if (t instanceof AntEntity a && p.getUUID().equals(a.getOwnerUUID())) {
			return null;
		}
		return t;
	}

	private static List<LivingEntity> enemies(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, r)) {
			if (!(e instanceof AntEntity a && p.getUUID().equals(a.getOwnerUUID()))) {
				out.add(e);
			}
		}
		return out;
	}

	private static void hit(ServerPlayer p, LivingEntity t, float amount, Vec3 push) {
		if (AbilityHelpers.hurtBurst(p, t, amount)) {
			if (push != null) {
				AbilityHelpers.push(t, push);
			}
		}
	}

	private static void dustRing(ServerPlayer p, Vec3 c, double r, int n) {
		ServerLevel l = level(p);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			l.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0.02);
		}
	}

	private static void groundBurst(ServerPlayer p, Vec3 c, double r) {
		ServerLevel l = level(p);
		BlockState under = l.getBlockState(net.minecraft.core.BlockPos.containing(c.x, c.y - 0.5, c.z));
		if (!under.isAir()) {
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), c.x, c.y + 0.1, c.z, (int) (30 * r), r * 0.5, 0.1, r * 0.5, 0.15);
		}
		dustRing(p, c, r, 24);
	}

	// ---------------------------------------------------------------- R

	public static void r(ServerPlayer p, boolean shift) {
		if (AntMan.giant(p)) {
			swat(p);
		} else if (shift) {
			pymDisc(p);
		} else if (AntMan.tiny(p)) {
			bulletPunch(p);
		} else {
			shrinkStrike(p);
		}
	}

	/** Shrink, zip at the target leaving afterimages, hit at full force, pop back to full size. */
	private static void shrinkStrike(ServerPlayer p) {
		if (!ready(p, SHRINK_STRIKE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, AntManConfig.SHRINK_STRIKE_RANGE);
		if (!AntMan.spend(p, true, AntManConfig.DASH_COST)) {
			return;
		}
		cooldown(p, SHRINK_STRIKE, AntManConfig.SHRINK_STRIKE_COOLDOWN);
		Session s = new Session(S_STRIKE, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		SESSIONS.put(p.getUUID(), s);
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 24);
	}

	/** Tiny R: full force and a huge shove, with an afterimage. */
	private static void bulletPunch(ServerPlayer p) {
		if (!ready(p, BULLET_PUNCH)) {
			return;
		}
		LivingEntity t = target(p, 3.0);
		cooldown(p, BULLET_PUNCH, AntManConfig.BULLET_PUNCH_COOLDOWN);
		trail(p, 8);
		Vec3 look = p.getLookAngle();
		if (t == null) {
			AbilityHelpers.addImpulse(p, new Vec3(look.x, 0.05, look.z).scale(0.6));
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 2.0f);
			return;
		}
		AbilityHelpers.addImpulse(p, t.position().subtract(p.position()).normalize().scale(0.5));
		hit(p, t, dmg(p, AntManConfig.BULLET_PUNCH_DAMAGE), new Vec3(look.x * 1.6, 0.45, look.z * 1.6));
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.4, 0);
		level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.4);
		level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0);
		level(p).playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.7f);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
	}

	/** Shift+R: a red disc that shrinks the mob it hits for 8 s (half size, half damage). */
	private static void pymDisc(ServerPlayer p) {
		if (!ready(p, PYM_DISC)) {
			return;
		}
		LivingEntity t = target(p, 18.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.DISC_COST)) {
			return;
		}
		cooldown(p, PYM_DISC, AntManConfig.DISC_COOLDOWN);
		Vec3 from = AbilityHelpers.handPosition(p);
		Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
		AbilityHelpers.line(level(p), from, to, AntMan.RED, 4);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 0.7f, 1.8f);
		hit(p, t, dmg(p, AntManConfig.DISC_DAMAGE), null);
		if (!(t instanceof net.minecraft.world.entity.player.Player)) {
			var scale = t.getAttribute(Attributes.SCALE);
			if (scale != null) {
				scale.addOrUpdateTransientModifier(new AttributeModifier(DISC_SCALE, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			var atk = t.getAttribute(Attributes.ATTACK_DAMAGE);
			if (atk != null) {
				atk.addOrUpdateTransientModifier(new AttributeModifier(DISC_DAMAGE_ID, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			DISCED.put(t.getUUID(), p.level().getGameTime() + AntManConfig.DISC_SHRINK_TICKS);
		}
		level(p).sendParticles(AntMan.RED, to.x, to.y, to.z, 30, 0.3, 0.4, 0.3, 0);
		level(p).playSound(null, to.x, to.y, to.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9f, 1.8f);
	}

	/** Disc-shrunk mobs grow back when it wears off (checked once a second, near any Ant-Man). */
	static void tickDiscs(ServerLevel level) {
		if (DISCED.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		DISCED.entrySet().removeIf(e -> {
			if (e.getValue() > now) {
				return false;
			}
			if (level.getEntity(e.getKey()) instanceof LivingEntity le) {
				var scale = le.getAttribute(Attributes.SCALE);
				if (scale != null) {
					scale.removeModifier(DISC_SCALE);
				}
				var atk = le.getAttribute(Attributes.ATTACK_DAMAGE);
				if (atk != null) {
					atk.removeModifier(DISC_DAMAGE_ID);
				}
				level.sendParticles(AntMan.BLUE, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), 16, 0.3, 0.4, 0.3, 0);
				return true;
			}
			return now - e.getValue() > 6000; // unloaded for five minutes: give up (the modifier is transient, a reload clears it)
		});
	}

	/** Giant R: a backhand that clears an arc in front of him. */
	private static void swat(ServerPlayer p) {
		if (!ready(p, SWAT)) {
			return;
		}
		cooldown(p, SWAT, AntManConfig.SWAT_COOLDOWN);
		float scale = p.getScale();
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
		Vec3 c = p.position().add(flat.scale(scale * 0.8)).add(0, scale * 0.9, 0);
		double r = AntManConfig.SWAT_RANGE * scale / 3.0;
		for (LivingEntity e : enemies(p, c, r)) {
			Vec3 to = e.position().subtract(p.position());
			if (new Vec3(to.x, 0, to.z).normalize().dot(flat) < 0.1) {
				continue;
			}
			hit(p, e, dmg(p, AntManConfig.SWAT_DAMAGE), flat.scale(1.8).add(0, 0.5, 0));
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		level(p).sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 3, r * 0.3, 0.2, r * 0.3, 0);
		sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
		sound(p, SoundEvents.RAVAGER_ATTACK, 0.8f, 0.6f);
	}

	// ---------------------------------------------------------------- G

	public static void g(ServerPlayer p, boolean shift) {
		if (AntMan.giant(p) && !shift) {
			stomp(p);
		} else if (shift) {
			sting(p);
		} else {
			swarm(p);
		}
	}

	/** Fire ants pour out of the suit and swarm the target, biting and setting it alight. */
	private static void swarm(ServerPlayer p) {
		if (!ready(p, SWARM)) {
			return;
		}
		LivingEntity t = target(p, 20.0);
		if (t == null) {
			t = nearestEnemy(p, 12.0);
		}
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, SWARM, AntManConfig.SWARM_COOLDOWN);
		int n = AntMan.scott(p) ? AntManConfig.SCOTT_ANTS : AntManConfig.HANK_ANTS;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 at = p.position().add(Math.cos(a) * 0.6, 0.1, Math.sin(a) * 0.6);
			AntEntity ant = AntEntity.summon(p, AntKind.FIRE, at, AntEntity.MODE_SWARM, AntManConfig.SWARM_TICKS);
			if (ant != null) {
				ant.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(AntManConfig.SWARM_BITE);
				ant.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.42);
				ant.setTarget(t);
			}
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 1.0f, 1.6f);
		level(p).sendParticles(AntMan.RED, p.getX(), p.getY() + 0.3, p.getZ(), 12, 0.4, 0.1, 0.4, 0);
	}

	/** Shift+G: one bullet ant flies to the target and stings: agony (Slowness II, Weakness). */
	private static void sting(ServerPlayer p) {
		if (!ready(p, STING)) {
			return;
		}
		LivingEntity t = target(p, 24.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, STING, AntManConfig.STING_COOLDOWN);
		Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(0.5));
		AntEntity ant = AntEntity.summon(p, AntKind.BULLET, at, AntEntity.MODE_STING, 120);
		if (ant != null) {
			ant.sting(t, dmg(p, AntManConfig.STING_DAMAGE));
		}
		sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.8f, 1.4f);
	}

	/** Giant G: a stomp whose shockwave knocks everything nearby off its feet. */
	private static void stomp(ServerPlayer p) {
		if (!ready(p, STOMP)) {
			return;
		}
		cooldown(p, STOMP, AntManConfig.STOMP_COOLDOWN);
		double r = AntManConfig.STOMP_RADIUS * p.getScale() / 3.0;
		Vec3 c = p.position();
		for (LivingEntity e : enemies(p, c, r)) {
			Vec3 out = e.position().subtract(c);
			Vec3 flat = new Vec3(out.x, 0, out.z);
			flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
			hit(p, e, dmg(p, AntManConfig.STOMP_DAMAGE), flat.scale(0.9).add(0, 0.75, 0));
		}
		groundBurst(p, c, r * 0.6);
		dustRing(p, c, r * 0.9, 32);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.6f);
		sound(p, SoundEvents.RAVAGER_STEP, 1.5f, 0.4f);
		shake(p, 18);
	}

	// ---------------------------------------------------------------- Z

	public static void z(ServerPlayer p, boolean shift) {
		if (shift) {
			if (AntMan.giant(p)) {
				thunderClap(p);
			} else {
				barrage(p);
			}
		} else {
			distract(p);
		}
	}

	/** Crazy ants scatter round him; mobs nearby go after them instead. */
	private static void distract(ServerPlayer p) {
		if (!ready(p, DISTRACT)) {
			return;
		}
		cooldown(p, DISTRACT, AntManConfig.DISTRACT_COOLDOWN);
		List<AntEntity> ants = new ArrayList<>();
		int n = AntMan.scott(p) ? 6 : 4;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n + p.getRandom().nextDouble();
			Vec3 at = p.position().add(Math.cos(a) * 1.5, 0.1, Math.sin(a) * 1.5);
			AntEntity ant = AntEntity.summon(p, AntKind.CRAZY, at, AntEntity.MODE_DISTRACT, AntManConfig.DISTRACT_TICKS);
			if (ant != null) {
				ants.add(ant);
			}
		}
		if (ants.isEmpty()) {
			return;
		}
		int i = 0;
		for (Mob m : level(p).getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(AntManConfig.DISTRACT_RANGE),
				m -> m.isAlive() && !(m instanceof AntEntity) && m.getTarget() != null && m.getTarget() == p)) {
			m.setTarget(ants.get(i++ % ants.size()));
		}
		// and any hostile with nothing to do
		for (Mob m : level(p).getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(AntManConfig.DISTRACT_RANGE),
				m -> m.isAlive() && m instanceof net.minecraft.world.entity.monster.Enemy && m.getTarget() == null)) {
			m.setTarget(ants.get(i++ % ants.size()));
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 1.0f, 2.0f);
	}

	/** Shift+Z (ultimate): shrink and blink between up to five enemies, one full-force hit each, then pop up. */
	private static void barrage(ServerPlayer p) {
		if (!ready(p, BARRAGE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		List<LivingEntity> foes = enemies(p, p.position(), AntManConfig.BARRAGE_RANGE);
		foes.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		if (foes.isEmpty()) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.ULT_COST)) {
			return;
		}
		cooldown(p, BARRAGE, AntManConfig.BARRAGE_COOLDOWN);
		Session s = new Session(S_BARRAGE, p.level().getGameTime());
		for (int i = 0; i < Math.min(AntManConfig.BARRAGE_TARGETS, foes.size()); i++) {
			s.queue.add(foes.get(i).getId());
		}
		s.hits = AntMan.tiny(p) ? 1 : 0; // 1: he was already tiny, stays tiny afterwards
		SESSIONS.put(p.getUUID(), s);
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 8 + s.queue.size() * AntManConfig.BARRAGE_STEP + 10);
		sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.0f, 1.4f);
	}

	/** Giant Shift+Z (ultimate): a clap whose shockwave flattens a cone in front of him. */
	private static void thunderClap(ServerPlayer p) {
		if (!ready(p, CLAP)) {
			return;
		}
		if (!AntMan.spend(p, false, AntManConfig.ULT_COST)) {
			return;
		}
		cooldown(p, CLAP, AntManConfig.CLAP_COOLDOWN);
		float scale = p.getScale();
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.position().add(0, scale * 1.2, 0);
		double range = AntManConfig.CLAP_RANGE * scale / 3.0;
		for (LivingEntity e : enemies(p, p.position(), range)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.normalize().dot(look) < 0.55) {
				continue;
			}
			hit(p, e, dmg(p, AntManConfig.CLAP_DAMAGE), look.scale(2.2).add(0, 0.6, 0));
		}
		for (int i = 1; i <= 8; i++) {
			Vec3 at = eye.add(look.scale(range * i / 8.0));
			double w = 0.4 + i * 0.35;
			level(p).sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level(p).sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, w, w * 0.5, w, 0.05);
		}
		sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 0.7f);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.5f);
		shake(p, 28);
	}

	// ---------------------------------------------------------------- X

	public static void x(ServerPlayer p, boolean shift) {
		if (shift) {
			antony(p);
		} else if (AntMan.giant(p)) {
			stride(p);
		} else if (AntMan.tiny(p)) {
			zip(p);
		} else {
			leap(p);
		}
	}

	/** Shrink mid-jump and fly forward with an afterimage trail; full size again on landing. */
	private static void leap(ServerPlayer p) {
		if (!ready(p, LEAP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.DASH_COST)) {
			return;
		}
		cooldown(p, LEAP, AntManConfig.LEAP_COOLDOWN);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.25).add(0, 0.62, 0));
		SESSIONS.put(p.getUUID(), new Session(S_LEAP, p.level().getGameTime()));
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 40);
		sound(p, SoundEvents.PHANTOM_FLAP, 0.6f, 1.8f);
	}

	/** Tiny X: a dash with afterimages. */
	private static void zip(ServerPlayer p) {
		if (!ready(p, ZIP)) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.ZIP_COST)) {
			return;
		}
		cooldown(p, ZIP, AntManConfig.ZIP_COOLDOWN);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.1).add(0, 0.18, 0));
		trail(p, 12);
		sound(p, SoundEvents.ELYTRA_FLYING, 0.25f, 2.0f);
	}

	/** Giant X: a long leap; the landing shakes the ground. */
	private static void stride(ServerPlayer p) {
		if (!ready(p, STRIDE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		cooldown(p, STRIDE, AntManConfig.STRIDE_COOLDOWN);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.3).add(0, 0.9, 0));
		SESSIONS.put(p.getUUID(), new Session(S_STRIDE, p.level().getGameTime()));
		sound(p, SoundEvents.RAVAGER_STEP, 1.2f, 0.4f);
	}

	/** Shift+X: Antony, a carpenter ant, flies in; he shrinks and climbs on. Shift gets off. */
	private static void antony(ServerPlayer p) {
		if (p.getVehicle() instanceof AntEntity) {
			p.stopRiding();
			return;
		}
		if (!ready(p, ANTONY)) {
			return;
		}
		if (AntMan.giant(p)) {
			AntMan.say(p, "message.projecthero.antman.too_big", ChatFormatting.GRAY);
			return;
		}
		for (AntEntity a : AntEntity.summonsOf(p, 48)) {
			if (a.mode() == AntEntity.MODE_MOUNT) {
				a.vanish();
			}
		}
		cooldown(p, ANTONY, AntManConfig.MOUNT_COOLDOWN);
		Vec3 look = p.getLookAngle();
		Vec3 at = p.position().add(new Vec3(look.x, 0, look.z).normalize().scale(1.2));
		AntEntity ant = AntEntity.summon(p, AntKind.CARPENTER, at, AntEntity.MODE_MOUNT, -1);
		if (ant == null) {
			return;
		}
		if (!AntMan.tiny(p)) {
			AntMan.setSize(p, AntManState.SIZE_TINY); // the ride is the shrink
		}
		p.startRiding(ant, true);
		sound(p, SoundEvents.BEE_LOOP, 0.8f, 0.6f);
		AntMan.say(p, "message.projecthero.antman.antony", ChatFormatting.GOLD);
	}

	// ---------------------------------------------------------------- C

	public static void c(ServerPlayer p, boolean shift) {
		if (shift || AntMan.giant(p)) {
			AntMan.say(p, "message.projecthero.antman.phase2", ChatFormatting.GRAY);
			return;
		}
		if (AntMan.tiny(p)) {
			popUp(p);
		} else {
			uppercut(p);
		}
	}

	/** Grow for one swing and launch the target into the air. */
	private static void uppercut(ServerPlayer p) {
		if (!ready(p, UPPERCUT) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, 4.5);
		if (!AntMan.spend(p, false, AntManConfig.UPPERCUT_COST)) {
			return;
		}
		cooldown(p, UPPERCUT, AntManConfig.UPPERCUT_COOLDOWN);
		Session s = new Session(S_UPPERCUT, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		SESSIONS.put(p.getUUID(), s);
		trail(p, 12);
		sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.9f, 0.6f);
	}

	/** Tiny C: grow to full size under the target's chin, launching it, then shrink again. */
	private static void popUp(ServerPlayer p) {
		if (!ready(p, POP_UP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, 3.5);
		if (t == null) {
			t = nearestEnemy(p, 2.5);
		}
		if (!AntMan.spend(p, false, AntManConfig.UPPERCUT_COST)) {
			return;
		}
		cooldown(p, POP_UP, AntManConfig.UPPERCUT_COOLDOWN);
		Session s = new Session(S_POPUP, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		SESSIONS.put(p.getUUID(), s);
		if (t != null) {
			Vec3 under = t.position().subtract(t.getLookAngle().multiply(1, 0, 1).normalize().scale(-0.1));
			p.teleportTo(under.x, t.getY(), under.z);
		}
		AntMan.setSize(p, AntManState.SIZE_NORMAL);
		trail(p, 16);
	}

	// ---------------------------------------------------------------- V

	public static void v(ServerPlayer p, boolean shift) {
		if (shift) {
			for (AntEntity a : AntEntity.summonsOf(p, 64)) {
				if (a.mode() != AntEntity.MODE_MOUNT || !a.isVehicle()) {
					a.vanish();
				}
			}
			sound(p, SoundEvents.SILVERFISH_AMBIENT, 0.6f, 1.2f);
			AntMan.say(p, "message.projecthero.antman.recalled", ChatFormatting.GRAY);
			return;
		}
		if (!ready(p, COMMAND)) {
			return;
		}
		LivingEntity t = target(p, 32.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, COMMAND, AntManConfig.COMMAND_COOLDOWN);
		int n = 0;
		for (AntEntity a : level(p).getEntitiesOfClass(AntEntity.class, p.getBoundingBox().inflate(16), a -> a.isAlive() && a != t
				&& (p.getUUID().equals(a.getOwnerUUID()) || (!a.summoned() && a.carried().isEmpty())))) {
			if (a.mode() == AntEntity.MODE_MOUNT || a.mode() == AntEntity.MODE_STING) {
				continue;
			}
			a.command(t, 200);
			n++;
		}
		Vec3 at = t.position().add(0, t.getBbHeight() + 0.3, 0);
		level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 12, 0.2, 0.1, 0.2, 0);
		sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.8f);
		AntMan.say(p, "message.projecthero.antman.commanded", ChatFormatting.GOLD, n);
	}

	// ---------------------------------------------------------------- the running moves

	static void tick(ServerPlayer p) {
		long now = p.level().getGameTime();
		if (now % 20 == 0) {
			tickDiscs(p.serverLevel());
		}
		Session s = SESSIONS.get(p.getUUID());
		if (s == null) {
			return;
		}
		long t = now - s.start;
		switch (s.kind) {
			case S_STRIKE -> tickStrike(p, s, t);
			case S_LEAP -> {
				if (t > 4 && (p.onGround() || p.isInWater() || t > 60)) {
					AntMan.setSize(p, AntManState.SIZE_NORMAL);
					dustRing(p, p.position(), 0.8, 16);
					s.done = true;
				}
			}
			case S_STRIDE -> {
				if (t > 4 && (p.onGround() || t > 60)) {
					double r = AntManConfig.STRIDE_RADIUS * p.getScale() / 3.0;
					for (LivingEntity e : enemies(p, p.position(), r)) {
						hit(p, e, dmg(p, AntManConfig.STRIDE_DAMAGE), e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.5, 0));
					}
					groundBurst(p, p.position(), r * 0.6);
					sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.6f);
					shake(p, 14);
					s.done = true;
				}
			}
			case S_UPPERCUT -> {
				if (t == 4) {
					Entity e = p.level().getEntity(s.targetId);
					if (e instanceof LivingEntity le && le.isAlive()) {
						hit(p, le, dmg(p, AntManConfig.UPPERCUT_DAMAGE), new Vec3(0, 1.1, 0).add(p.getLookAngle().multiply(0.3, 0, 0.3)));
						Vec3 at = le.position().add(0, le.getBbHeight() * 0.5, 0);
						level(p).sendParticles(AntMan.BLUE, at.x, at.y, at.z, 20, 0.3, 0.3, 0.3, 0);
						level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.3);
					}
					p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
					sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.5f);
				}
				if (t >= 10) {
					s.done = true;
				}
			}
			case S_POPUP -> {
				if (t == 3) {
					Entity e = p.level().getEntity(s.targetId);
					if (e instanceof LivingEntity le && le.isAlive()) {
						hit(p, le, dmg(p, AntManConfig.UPPERCUT_DAMAGE), new Vec3(0, 1.2, 0));
						level(p).sendParticles(AntMan.BLUE, le.getX(), le.getY() + 0.5, le.getZ(), 20, 0.3, 0.3, 0.3, 0);
					}
					p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
					sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
				}
				if (t == 9) {
					AntMan.setSize(p, AntManState.SIZE_TINY);
				}
				if (t >= 10) {
					s.done = true;
				}
			}
			case S_BARRAGE -> tickBarrage(p, s, t);
			default -> s.done = true;
		}
		if (s.done) {
			SESSIONS.remove(p.getUUID(), s);
		}
	}

	/** The Shrink Strike: 0-5 the squeeze, 3+ the zip, contact (or 14) the hit and the pop back to full size. */
	private static void tickStrike(ServerPlayer p, Session s, long t) {
		Entity e = s.targetId < 0 ? null : p.level().getEntity(s.targetId);
		LivingEntity target = e instanceof LivingEntity le && le.isAlive() ? le : null;
		if (t >= 3 && t < 14 && s.hits == 0) {
			Vec3 to = target == null ? p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.0)
					: target.position().add(0, target.getBbHeight() * 0.3, 0).subtract(p.position());
			if (target != null && to.length() < 0.9 + target.getBbWidth() * 0.5) {
				Vec3 look = p.getLookAngle();
				hit(p, target, dmg(p, AntManConfig.SHRINK_STRIKE_DAMAGE), new Vec3(look.x * 1.4, 0.55, look.z * 1.4));
				Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
				level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.25, 0.25, 0.25, 0.4);
				level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0);
				level(p).playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.3f, 0.6f);
				p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
				p.setDeltaMovement(p.getDeltaMovement().scale(0.2));
				p.hurtMarked = true;
				s.hits = 1;
				popBack(p, s, t);
				return;
			}
			Vec3 v = to.normalize().scale(1.15);
			p.setDeltaMovement(v.x, Math.max(v.y, 0.08), v.z);
			p.hurtMarked = true;
			p.resetFallDistance();
		}
		if (t >= 14 && s.hits == 0) {
			popBack(p, s, t);
		}
	}

	private static void popBack(ServerPlayer p, Session s, long t) {
		AntMan.setSize(p, AntManState.SIZE_NORMAL);
		dustRing(p, p.position(), 0.9, 20);
		trail(p, 10);
		s.done = true;
	}

	/** Pym Barrage: every BARRAGE_STEP ticks he blinks to the next foe and hits it; then he pops back up (unless he started tiny). */
	private static void tickBarrage(ServerPlayer p, Session s, long t) {
		int step = AntManConfig.BARRAGE_STEP;
		if (t < 6) {
			return;
		}
		long k = t - 6;
		if (k % step == 0) {
			int idx = (int) (k / step);
			if (idx < s.queue.size()) {
				Entity e = p.level().getEntity(s.queue.get(idx));
				if (e instanceof LivingEntity le && le.isAlive()) {
					Vec3 off = p.position().subtract(le.position()).multiply(1, 0, 1);
					off = off.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : off.normalize();
					Vec3 at = le.position().add(off.scale(le.getBbWidth() * 0.5 + 0.3));
					level(p).sendParticles(AntMan.SILVER, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.1, 0.1, 0.1, 0);
					p.teleportTo(at.x, le.getY(), at.z);
					Vec3 face = le.position().subtract(at);
					p.setYRot((float) Math.toDegrees(Math.atan2(-face.x, face.z)));
					hit(p, le, dmg(p, AntManConfig.BARRAGE_DAMAGE), off.scale(-1.3).add(0, 0.5, 0));
					Vec3 c = le.position().add(0, le.getBbHeight() * 0.5, 0);
					level(p).sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.25, 0.25, 0.25, 0.4);
					level(p).sendParticles(AntMan.RED, c.x, c.y, c.z, 10, 0.2, 0.2, 0.2, 0);
					level(p).playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f + idx * 0.1f);
					p.swing(idx % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
				}
				trail(p, step + 6);
			} else {
				if (s.hits == 0) {
					AntMan.setSize(p, AntManState.SIZE_NORMAL);
					dustRing(p, p.position(), 1.0, 24);
				}
				s.done = true;
			}
		}
		p.resetFallDistance();
	}

	// ---------------------------------------------------------------- helpers

	private static LivingEntity nearestEnemy(ServerPlayer p, double r) {
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		for (LivingEntity e : enemies(p, p.position(), r)) {
			double d = e.distanceToSqr(p);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** A short camera tremor for players near Giant-Man (the shake payload). */
	static void shake(ServerPlayer p, int ticks) {
		for (ServerPlayer other : level(p).getEntitiesOfClass(ServerPlayer.class, new AABB(p.blockPosition()).inflate(24))) {
			float strength = (float) Math.max(0.15, 1.0 - other.distanceTo(p) / 24.0);
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(other,
					new com.projecthero.mod.antman.network.AntManShakePayload(ticks, strength));
		}
	}
}
