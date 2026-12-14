package com.projecthero.mod.asta;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.math.Transformation;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * v0.18.7 Asta's moves. One id per key ({@link AstaAbilityManager}); the form's tier picks the variant (0 Base, 1 Black, 2 Devil Union).
 * The drawn sword flavours them: Demon-Dweller's slashes carry stored magic, Demon-Destroyer's hits cleanse ({@link Asta#hit}),
 * Demon-Slayer hits harder and breaks shields, the katana reaches further and recovers faster.
 *
 * <p>Multi-tick moves are {@link Step}s run every tick from {@link #tick}; travelling slashes and thrown swords are {@link Wave}s. Both
 * live in per-player lists (they hold worlds and display entities), cleared on leaving, death, a world change and by
 * {@code ServerStateReset}. No move ever breaks a block: the shockwaves only throw up block particles.
 */
public final class AstaMoves {
	/** A running piece of a move: called every tick from its start until it returns true. */
	interface Step {
		boolean run(ServerPlayer player, int age);
	}

	private static final class Task {
		final long start;
		final Step step;

		Task(long start, Step step) {
			this.start = start;
			this.step = step;
		}
	}

	/** A travelling slash, or a thrown / falling / orbiting sword (with {@link #display}). */
	static final class Wave {
		final ServerLevel level;
		Vec3 pos;
		Vec3 dir;
		final double speed;
		final int life;
		final double width;
		final float damage;
		final int colour;
		final boolean superMove;
		final boolean flat;
		/** Comes back to him after half its life (the Grimoire Toss). */
		boolean boomerang;
		/** Each target is hit once (true) or every 10 ticks (false: the storm). */
		boolean once = true;
		int age;
		Display.ItemDisplay display;
		final Set<Integer> hit = new HashSet<>();

		Wave(ServerLevel level, Vec3 pos, Vec3 dir, double speed, int life, double width, float damage, int colour, boolean superMove, boolean flat) {
			this.level = level;
			this.pos = pos;
			this.dir = dir.normalize();
			this.speed = speed;
			this.life = life;
			this.width = width;
			this.damage = damage;
			this.colour = colour;
			this.superMove = superMove;
			this.flat = flat;
		}
	}

	private static final Map<UUID, List<Task>> TASKS = new ConcurrentHashMap<>();
	private static final Map<UUID, List<Wave>> WAVES = new ConcurrentHashMap<>();
	/** Shift+X Ki Sense Dodge / Devil Step: untouchable until this game time. */
	private static final Map<UUID, Long> DODGE_UNTIL = new ConcurrentHashMap<>();
	/** Shift+V Devil Aura: on until this game time. */
	private static final Map<UUID, Long> AURA_UNTIL = new ConcurrentHashMap<>();

	private AstaMoves() {
	}

	static void clearSessionState() {
		for (List<Wave> l : WAVES.values()) {
			for (Wave w : l) {
				if (w.display != null) {
					w.display.discard();
				}
			}
		}
		TASKS.clear();
		WAVES.clear();
		DODGE_UNTIL.clear();
		AURA_UNTIL.clear();
	}

	static void forget(UUID id) {
		List<Wave> l = WAVES.remove(id);
		if (l != null) {
			for (Wave w : l) {
				if (w.display != null) {
					w.display.discard();
				}
			}
		}
		TASKS.remove(id);
		DODGE_UNTIL.remove(id);
		AURA_UNTIL.remove(id);
	}

	static void endAll(ServerPlayer player) {
		forget(player.getUUID());
	}

	/** Any move still running (the HUD dims the keys). */
	public static boolean busy(net.minecraft.world.entity.player.Player player) {
		List<Task> t = TASKS.get(player.getUUID());
		return t != null && !t.isEmpty();
	}

	public static boolean dodging(ServerPlayer player) {
		Long u = DODGE_UNTIL.get(player.getUUID());
		return u != null && u > player.level().getGameTime();
	}

	public static boolean aura(ServerPlayer player) {
		Long u = AURA_UNTIL.get(player.getUUID());
		return u != null && u > player.level().getGameTime();
	}

	static void schedule(ServerPlayer player, int delay, Step step) {
		TASKS.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).add(new Task(player.level().getGameTime() + delay, step));
	}

	static Wave addWave(ServerPlayer player, Wave w) {
		WAVES.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).add(w);
		return w;
	}

	// ---------------------------------------------------------------- using a move

	public static void use(ServerPlayer player, String id) {
		if (!Asta.hasPower(player) || com.projecthero.mod.hero.PowerSuppression.refuse(player)) {
			return;
		}
		if (Asta.cooldownRemaining(player, id) > 0) {
			return;
		}
		if (!AstaAbilityManager.allowed(player, id)) {
			if (AstaAbilityManager.RETURN.equals(id)) {
				Asta.say(player, "message.projecthero.asta.nothing_stored", ChatFormatting.GRAY);
			}
			return;
		}
		if (!Asta.spend(player, AstaAbilityManager.cost(id))) {
			return;
		}
		AstaForm f = Asta.form(player);
		int t = f.tier();
		Asta.drawSword(player);
		boolean ok = switch (id) {
			case AstaAbilityManager.COMBO -> combo(player, f);
			case AstaAbilityManager.THRUST -> thrust(player, f);
			case AstaAbilityManager.SLASH -> slash(player, f);
			case AstaAbilityManager.RETURN -> magicReturn(player, f);
			case AstaAbilityManager.TOSS -> t == 0 ? toss(player) : t == 1 ? swordRain(player) : swordStorm(player);
			case AstaAbilityManager.LEAP -> leap(player, f);
			case AstaAbilityManager.DODGE -> t == 0 ? dodge(player) : t == 1 ? blackDash(player) : devilStep(player);
			case AstaAbilityManager.PARRY -> parry(player, f);
			case AstaAbilityManager.SMASH -> t == 0 ? groundSmash(player) : meteorite(player, f);
			case AstaAbilityManager.SWITCH -> {
				Asta.switchSword(player);
				yield true;
			}
			case AstaAbilityManager.CLEANSE -> t == 2 ? devilAura(player) : cleanse(player);
			case AstaAbilityManager.CLEAVE -> t == 0 ? cleave(player) : t == 1 ? hurricane(player) : divider(player);
			case AstaAbilityManager.RUSH -> t == 0 ? bullRush(player) : t == 1 ? meteoriteStorm(player) : annihilation(player);
			case AstaAbilityManager.BLINK -> blinkStrike(player, f);
			default -> false;
		};
		if (ok) {
			Asta.startCooldown(player, id, AstaAbilityManager.maxCooldown(id));
		}
	}

	// ---------------------------------------------------------------- the tick

	static void tick(ServerPlayer player) {
		AstaAbilityManager.tickHolds(player);
		long now = player.level().getGameTime();
		List<Task> tasks = TASKS.get(player.getUUID());
		if (tasks != null && !tasks.isEmpty()) {
			for (Task task : List.copyOf(tasks)) {
				if (now < task.start) {
					continue;
				}
				boolean done;
				try {
					done = !player.isAlive() || task.step.run(player, (int) (now - task.start));
				} catch (RuntimeException e) {
					done = true;
				}
				if (done || now - task.start > 400) {
					tasks.remove(task);
				}
			}
		}
		List<Wave> waves = WAVES.get(player.getUUID());
		if (waves != null && !waves.isEmpty()) {
			Iterator<Wave> it = waves.iterator();
			while (it.hasNext()) {
				Wave w = it.next();
				if (w.level != player.level() || tickWave(player, w)) {
					if (w.display != null) {
						w.display.discard();
					}
					it.remove();
				}
			}
		}
		if (aura(player) && player.tickCount % 20 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			for (LivingEntity e : enemies(player, player.position(), 8.0)) {
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1));
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
				Asta.hit(player, e, 4f, false, true);
			}
			ring(level, player.position().add(0, 0.2, 0), 8.0, Asta.RED, 40);
		}
	}

	/** True when the wave is done. */
	private static boolean tickWave(ServerPlayer player, Wave w) {
		w.age++;
		if (w.age > w.life) {
			return true;
		}
		if (w.boomerang && w.age > w.life / 2) {
			Vec3 home = player.position().add(0, 1.2, 0).subtract(w.pos);
			if (home.length() < 1.2) {
				return true;
			}
			w.dir = home.normalize();
		}
		Vec3 next = w.pos.add(w.dir.scale(w.speed));
		BlockHitResult bh = w.level.clip(new ClipContext(w.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		boolean blocked = bh.getType() == HitResult.Type.BLOCK;
		if (blocked && !w.boomerang) {
			next = bh.getLocation();
		}
		Vec3 from = w.pos;
		w.pos = next;
		// the slash: a line of particles across the path
		Vec3 side = w.dir.cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1.0e-4) {
			side = new Vec3(1, 0, 0);
		}
		side = side.normalize();
		if (w.display == null) {
			for (double k = -w.width; k <= w.width; k += 0.4) {
				Vec3 p = w.pos.add(side.scale(k)).add(0, Math.abs(k) * -0.15, 0);
				w.level.sendParticles(Asta.dust(w.colour, 1.3f), p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
			if (w.age % 3 == 0) {
				w.level.sendParticles(ParticleTypes.SWEEP_ATTACK, w.pos.x, w.pos.y, w.pos.z, 1, 0, 0, 0, 0);
			}
		} else {
			w.display.teleportTo(w.pos.x, w.pos.y - 0.5, w.pos.z);
			float yaw = (float) (Mth.atan2(w.dir.z, w.dir.x) * Mth.RAD_TO_DEG) - 90f;
			w.display.setYRot(yaw);
			w.level.sendParticles(Asta.dust(w.colour, 1.0f), w.pos.x, w.pos.y, w.pos.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
		// spells in the way are cut apart
		AABB sweep = new AABB(from, w.pos).inflate(w.width, 1.2, w.width);
		for (Projectile pr : w.level.getEntitiesOfClass(Projectile.class, sweep, AntiMagic::isMagicProjectile)) {
			if (pr.getOwner() != player) {
				Asta.slice(w.level, pr);
			}
		}
		for (LivingEntity e : w.level.getEntitiesOfClass(LivingEntity.class, sweep, e -> e != player && e.isAlive() && HeroTargets.canHarm(player, e))) {
			if (w.once ? w.hit.add(e.getId()) : w.age % 10 == 0) {
				if (Asta.hit(player, e, w.damage, w.superMove, w.flat)) {
					AbilityHelpers.knockbackFrom(e, from, 0.5);
				}
			}
		}
		return blocked && !w.boomerang;
	}

	// ---------------------------------------------------------------- helpers

	static List<LivingEntity> enemies(ServerPlayer player, Vec3 c, double r) {
		return player.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
				e -> e != player && e.isAlive() && e.distanceToSqr(c) <= r * r + 4 && HeroTargets.canHarm(player, e));
	}

	/** Everything in a cone in front of him. */
	static List<LivingEntity> inFront(ServerPlayer player, double range, double cos) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : enemies(player, eye, range + 1.0)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.length();
			if (d <= range + e.getBbWidth() * 0.5 && (d < 1.0 || to.normalize().dot(look) >= cos)) {
				out.add(e);
			}
		}
		return out;
	}

	static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	static void arc(ServerPlayer player, double range, int colour) {
		ServerLevel level = level(player);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 side = look.cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1.0e-4) {
			side = new Vec3(1, 0, 0);
		}
		side = side.normalize();
		for (int i = -6; i <= 6; i++) {
			double a = i / 6.0 * 1.1;
			Vec3 d = look.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
			Vec3 p = eye.add(d.scale(range * 0.8)).add(0, -0.3, 0);
			level.sendParticles(Asta.dust(colour, 1.2f), p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
		}
		Vec3 m = eye.add(look.scale(range * 0.6));
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, m.x, m.y - 0.3, m.z, 1, 0, 0, 0, 0);
	}

	static void ring(ServerLevel level, Vec3 c, double r, int colour, int n) {
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			level.sendParticles(Asta.dust(colour, 1.5f), c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** A shockwave (no blocks broken): hits and throws up everything in {@code r}, with the ground's own particles. */
	static void shockwave(ServerPlayer player, Vec3 c, double r, float damage, boolean superMove, boolean flat, int colour) {
		ServerLevel level = level(player);
		BlockPos under = BlockPos.containing(c.x, c.y - 0.5, c.z);
		BlockState ground = level.getBlockState(under);
		for (int k = 1; k <= 3; k++) {
			ring(level, c.add(0, 0.15, 0), r * k / 3.0, colour, 16 + 8 * k);
		}
		if (!ground.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.2, c.z, 60, r * 0.4, 0.2, r * 0.4, 0.2);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 2, 0.5, 0.1, 0.5, 0.0);
		Asta.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.7f);
		for (LivingEntity e : enemies(player, c, r)) {
			if (Asta.hit(player, e, damage, superMove, flat)) {
				AbilityHelpers.push(e, e.position().subtract(c).normalize().scale(0.7).add(0, 0.6, 0));
			}
		}
	}

	/** Ray from his eyes to the first block (or {@code range}). */
	static Vec3 aimPoint(ServerPlayer player, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(range));
		BlockHitResult bh = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return bh.getType() == HitResult.Type.BLOCK ? bh.getLocation() : end;
	}

	/** The enemy he's looking at within {@code range} (a generous aim). */
	static LivingEntity aimed(ServerPlayer player, double range) {
		LivingEntity direct = AbilityHelpers.raycastEntity(player, range);
		if (direct != null && HeroTargets.canHarm(player, direct)) {
			return direct;
		}
		LivingEntity best = null;
		double bestDot = 0.93;
		Vec3 eye = player.getEyePosition();
		for (LivingEntity e : enemies(player, eye, range)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye).normalize();
			double dot = to.dot(player.getLookAngle());
			if (dot > bestDot && player.hasLineOfSight(e)) {
				bestDot = dot;
				best = e;
			}
		}
		return best;
	}

	/** A safe spot near {@code at} (two blocks of air), or null. */
	static Vec3 safeSpot(ServerLevel level, Vec3 at) {
		for (int dy = 0; dy <= 3; dy++) {
			BlockPos p = BlockPos.containing(at.x, at.y + dy, at.z);
			if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
				return new Vec3(at.x, p.getY(), at.z);
			}
		}
		return null;
	}

	static void teleport(ServerPlayer player, Vec3 to, float yaw) {
		ServerLevel level = level(player);
		Vec3 from = player.position();
		level.sendParticles(Asta.dust(Asta.slashColour(Asta.form(player)), 1.4f), from.x, from.y + 1, from.z, 20, 0.3, 0.6, 0.3, 0.0);
		player.teleportTo(level, to.x, to.y, to.z, yaw, player.getXRot());
		player.resetFallDistance();
		level.sendParticles(Asta.dust(Asta.slashColour(Asta.form(player)), 1.4f), to.x, to.y + 1, to.z, 20, 0.3, 0.6, 0.3, 0.0);
		Asta.sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.6f);
	}

	static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90f;
	}

	/** Demon-Dweller: some stored magic rides on the slash (up to +12), and is used up. */
	static float carried(ServerPlayer player) {
		if (Asta.sword(player) != AstaSword.DWELLER) {
			return 0f;
		}
		AstaState s = Asta.state(player);
		float take = Math.min(s.stored, 16f);
		if (take <= 0f) {
			return 0f;
		}
		AstaState n = s.copy();
		n.stored -= take;
		Asta.save(player, n);
		return take * 0.75f;
	}

	static Display.ItemDisplay swordDisplay(ServerLevel level, Vec3 at, float spin, AstaSword sword) {
		Display.ItemDisplay d = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		d.setItemStack(new ItemStack(AstaItems.sword(sword)));
		d.setItemTransform(ItemDisplayContext.FIXED);
		d.setPosRotInterpolationDuration(1);
		d.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), new Quaternionf().rotateZ(spin), new Vector3f(1.6f, 1.6f, 1.6f), null));
		d.moveTo(at.x, at.y, at.z, 0f, 0f);
		level.addFreshEntity(d);
		return d;
	}

	// ---------------------------------------------------------------- R / Shift+R

	static boolean combo(ServerPlayer player, AstaForm f) {
		AstaState s = Asta.state(player);
		long now = player.level().getGameTime();
		int step = now - s.comboAt <= 25 ? s.comboStep % 3 + 1 : 1;
		AstaState n = s.copy();
		n.comboStep = step;
		n.comboAt = now;
		Asta.save(player, n);
		player.swing(InteractionHand.MAIN_HAND, true);
		double range = 3.6 + Asta.sword(player).reach + (f.tier() > 0 ? 0.8 : 0.0);
		float dmg = step == 1 ? AstaConfig.COMBO_1 : step == 2 ? AstaConfig.COMBO_2 : AstaConfig.COMBO_3;
		arc(player, range, Asta.slashColour(f));
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, step == 3 ? 0.7f : 1.0f);
		for (LivingEntity e : inFront(player, range, 0.35)) {
			if (Asta.hit(player, e, dmg) && step == 3) {
				AbilityHelpers.knockbackFrom(e, player.position(), f.tier() == 2 ? 1.4 : 0.9);
			}
		}
		if (step == 3 && f.tier() > 0) {
			// the Black / Union combo's third cut flies on as a short wave
			addWave(player, new Wave(level(player), player.getEyePosition().add(0, -0.3, 0), player.getLookAngle(), 1.3, 8, 1.4, dmg * 0.6f,
					Asta.slashColour(f), false, false));
		}
		return true;
	}

	static boolean thrust(ServerPlayer player, AstaForm f) {
		Vec3 look = player.getLookAngle();
		double power = f.tier() == 0 ? 1.6 : f.tier() == 1 ? 2.0 : 2.4;
		AbilityHelpers.launchSelf(player, new Vec3(look.x * power, Math.max(0.15, look.y * power * 0.5), look.z * power));
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.2f);
		Set<Integer> struck = new HashSet<>();
		float dmg = AstaConfig.THRUST;
		schedule(player, 0, (p, age) -> {
			Vec3 c = p.position().add(0, 1.0, 0);
			level(p).sendParticles(Asta.dust(Asta.slashColour(f), 1.2f), c.x, c.y, c.z, 4, 0.2, 0.2, 0.2, 0.0);
			for (LivingEntity e : enemies(p, c.add(p.getLookAngle().scale(1.2)), 1.8 + Asta.sword(p).reach * 0.5)) {
				if (struck.add(e.getId())) {
					Asta.hit(p, e, dmg);
					AbilityHelpers.knockbackFrom(e, p.position(), 0.8);
				}
			}
			return age >= 8;
		});
		return true;
	}

	// ---------------------------------------------------------------- G / hold G / Shift+G

	static boolean slash(ServerPlayer player, AstaForm f) {
		int t = f.tier();
		float dmg = AstaConfig.SLASH + carried(player);
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, t == 2 ? 0.5f : 0.8f);
		Vec3 start = player.getEyePosition().add(0, -0.3, 0);
		double width = t == 0 ? 1.6 : t == 1 ? 2.2 : 3.0;
		int life = t == 0 ? 16 : t == 1 ? 22 : 26;
		addWave(player, new Wave(level(player), start, player.getLookAngle(), 1.5, life, width, dmg, Asta.slashColour(f), false, false));
		return true;
	}

	static boolean magicReturn(ServerPlayer player, AstaForm f) {
		AstaState s = Asta.state(player);
		float stored = s.stored;
		AstaState n = s.copy();
		n.stored = 0f;
		Asta.save(player, n);
		float dmg = Math.min(AstaConfig.CAP, AstaConfig.RETURN_BASE + stored);
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.EVOKER_CAST_SPELL, 1.0f, 0.7f);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
		int colour = f.tier() == 2 ? Asta.RED : 0xB050FF; // the magic he soaked up, purple
		Vec3 start = player.getEyePosition().add(0, -0.3, 0);
		Vec3 look = player.getLookAngle();
		if (f.tier() < 2) {
			addWave(player, new Wave(level(player), start, look, 1.6, 24, f.tier() == 0 ? 2.4 : 3.0, dmg, colour, false, false));
		} else {
			// Ultimate Return: three waves in a fan
			for (int i = -1; i <= 1; i++) {
				Vec3 d = look.yRot(i * 0.3f);
				addWave(player, new Wave(level(player), start, d, 1.6, 26, 3.0, dmg, colour, false, false));
			}
		}
		return true;
	}

	static boolean toss(ServerPlayer player) {
		ServerLevel level = level(player);
		Vec3 start = player.getEyePosition().add(0, -0.3, 0);
		Wave w = new Wave(level, start, player.getLookAngle(), 1.2, 30, 1.0, AstaConfig.TOSS + carried(player), Asta.WHITE, false, false);
		w.boomerang = true;
		w.display = swordDisplay(level, start, 0f, Asta.sword(player));
		addWave(player, w);
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.TRIDENT_THROW.value(), 1.0f, 0.7f);
		return true;
	}

	static boolean swordRain(ServerPlayer player) {
		ServerLevel level = level(player);
		Vec3 aim = aimPoint(player, 26);
		Asta.sound(player, SoundEvents.EVOKER_PREPARE_ATTACK, 1.0f, 0.6f);
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI * 2 / 8 + player.getRandom().nextDouble() * 0.4;
			double r = 1.0 + player.getRandom().nextDouble() * 4.0;
			Vec3 top = aim.add(Math.cos(a) * r, 9 + player.getRandom().nextDouble() * 3, Math.sin(a) * r);
			int delay = i * 2;
			schedule(player, delay, (p, age) -> {
				Wave w = new Wave(level, top, new Vec3(0, -1, 0), 1.0, 14, 0.9, 26f, Asta.BLACK, false, false);
				w.display = swordDisplay(level, top, (float) Math.PI, Asta.sword(p));
				addWave(p, w);
				return true;
			});
		}
		return true;
	}

	static boolean swordStorm(ServerPlayer player) {
		ServerLevel level = level(player);
		Asta.sound(player, SoundEvents.WITHER_SHOOT, 0.8f, 0.6f);
		List<Display.ItemDisplay> swords = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			swords.add(swordDisplay(level, player.position().add(0, 1, 0), 0f, Asta.sword(player)));
		}
		Set<Integer> dummy = new HashSet<>();
		schedule(player, 0, (p, age) -> {
			double spin = age * 0.25;
			for (int i = 0; i < swords.size(); i++) {
				double a = spin + i * Math.PI * 2 / swords.size();
				Vec3 at = p.position().add(Math.cos(a) * 3.2, 0.6 + Math.sin(age * 0.2 + i) * 0.3, Math.sin(a) * 3.2);
				swords.get(i).teleportTo(at.x, at.y, at.z);
				swords.get(i).setYRot((float) (a * Mth.RAD_TO_DEG));
			}
			if (age % 10 == 0) {
				for (LivingEntity e : enemies(p, p.position(), 4.5)) {
					Asta.hit(p, e, 22f);
				}
				ring(level(p), p.position().add(0, 1, 0), 3.2, Asta.RED, 20);
			}
			if (age >= 60) {
				// fired outward
				for (int i = 0; i < swords.size(); i++) {
					Display.ItemDisplay d = swords.get(i);
					double a = spin + i * Math.PI * 2 / swords.size();
					Vec3 dir = new Vec3(Math.cos(a), 0.05, Math.sin(a));
					Wave w = new Wave(level(p), d.position().add(0, 0.5, 0), dir, 1.4, 16, 1.0, 30f, Asta.RED, false, false);
					w.display = d;
					addWave(p, w);
				}
				dummy.clear();
				return true;
			}
			return false;
		});
		return true;
	}

	// ---------------------------------------------------------------- X / Shift+X

	static boolean leap(ServerPlayer player, AstaForm f) {
		if (f.flies()) {
			Asta.toggleFlight(player);
			return true;
		}
		Vec3 look = player.getLookAngle();
		if (f == AstaForm.BLACK_PARTIAL) {
			return wingDash(player, look);
		}
		double up = 1.5;
		double fwd = 0.7;
		Vec3 h = new Vec3(look.x, 0, look.z);
		h = h.lengthSqr() > 1.0e-4 ? h.normalize() : h;
		AbilityHelpers.launchSelf(player, new Vec3(h.x * fwd, up, h.z * fwd));
		ServerLevel level = level(player);
		Vec3 c = player.position();
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 14, 0.4, 0.05, 0.4, 0.05);
		Asta.sound(player, SoundEvents.GOAT_LONG_JUMP, 1.0f, 0.8f);
		return true;
	}

	/**
	 * v0.18.7 (user: "black form with 1 wing"): the one-wing Black Form's X. One beat of the wing throws him the way he looks (a dash, or
	 * a leap when he looks up), then he hangs in the air for a second on the beating wing before a slow glide down. No free flight.
	 */
	static boolean wingDash(ServerPlayer player, Vec3 look) {
		Vec3 v = new Vec3(look.x * 1.7, Math.max(0.55, look.y * 1.4 + 0.45), look.z * 1.7);
		AbilityHelpers.launchSelf(player, v);
		ServerLevel level = level(player);
		Vec3 c = player.position();
		level.sendParticles(Asta.dust(Asta.BLACK, 1.6f), c.x, c.y + 1.0, c.z, 30, 0.5, 0.4, 0.5, 0.0);
		level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 1.0, c.z, 12, 0.4, 0.3, 0.4, 0.02);
		Asta.sound(player, SoundEvents.ENDER_DRAGON_FLAP, 0.9f, 1.3f);
		// the hover: after the dash, about a second of near-still air, the wing beating
		schedule(player, 10, (p, age) -> {
			if (Asta.form(p) != AstaForm.BLACK_PARTIAL || p.onGround() || age > 22) {
				if (!p.onGround() && Asta.form(p) == AstaForm.BLACK_PARTIAL) {
					p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true));
				}
				return true;
			}
			Vec3 m = p.getDeltaMovement();
			p.setDeltaMovement(m.x * 0.8, Math.max(m.y * 0.5, 0.0) + 0.01, m.z * 0.8);
			p.hurtMarked = true;
			p.resetFallDistance();
			if (age % 5 == 0) {
				Asta.sound(p, SoundEvents.ENDER_DRAGON_FLAP, 0.5f, 1.5f);
				level(p).sendParticles(Asta.dust(Asta.BLACK, 1.2f), p.getX(), p.getY() + 1.1, p.getZ() + 0.0, 6, 0.4, 0.2, 0.4, 0.0);
			}
			return false;
		});
		return true;
	}

	static boolean dodge(ServerPlayer player) {
		Vec3 v = player.getDeltaMovement();
		Vec3 h = new Vec3(v.x, 0, v.z);
		Vec3 dir = h.lengthSqr() > 0.002 ? h.normalize() : player.getLookAngle().multiply(-1, 0, -1).normalize();
		AbilityHelpers.launchSelf(player, new Vec3(dir.x * 1.3, 0.25, dir.z * 1.3));
		DODGE_UNTIL.put(player.getUUID(), player.level().getGameTime() + 10);
		ServerLevel level = level(player);
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
		Asta.sound(player, SoundEvents.BREEZE_JUMP, 0.8f, 1.3f);
		return true;
	}

	static boolean blackDash(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 h = new Vec3(look.x, 0, look.z).normalize();
		AbilityHelpers.launchSelf(player, new Vec3(h.x * 2.2, 0.15, h.z * 2.2));
		DODGE_UNTIL.put(player.getUUID(), player.level().getGameTime() + 8);
		Set<Integer> struck = new HashSet<>();
		Asta.sound(player, SoundEvents.BREEZE_JUMP, 1.0f, 0.8f);
		schedule(player, 0, (p, age) -> {
			Vec3 c = p.position().add(0, 1, 0);
			level(p).sendParticles(Asta.dust(Asta.BLACK, 1.6f), c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.0);
			for (LivingEntity e : enemies(p, c, 2.0)) {
				if (struck.add(e.getId())) {
					Asta.hit(p, e, 22f);
				}
			}
			return age >= 7;
		});
		return true;
	}

	static boolean devilStep(ServerPlayer player) {
		Vec3 aim = aimPoint(player, 10);
		Vec3 back = aim.subtract(player.getLookAngle().scale(0.8));
		Vec3 spot = safeSpot(level(player), new Vec3(back.x, Math.floor(back.y), back.z));
		if (spot == null) {
			return false;
		}
		teleport(player, spot, player.getYRot());
		DODGE_UNTIL.put(player.getUUID(), player.level().getGameTime() + 10);
		return true;
	}

	// ---------------------------------------------------------------- C / Shift+C

	static boolean parry(ServerPlayer player, AstaForm f) {
		AstaState n = Asta.state(player).copy();
		int window = AstaConfig.PARRY_WINDOW + f.tier() * 4;
		n.parryUntil = player.level().getGameTime() + window;
		Asta.save(player, n);
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.SHIELD_BLOCK, 0.6f, 1.4f);
		arc(player, 2.5, Asta.slashColour(f));
		return true;
	}

	/** Every tick of the parry window: spells in front are sliced (Dweller soaks them), the rest thrown back at their owners. */
	static void parryTick(ServerPlayer player) {
		ServerLevel level = level(player);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		for (Projectile pr : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(4.5), pr -> pr.getOwner() != player)) {
			Vec3 to = pr.position().subtract(eye);
			if (to.lengthSqr() > 0.01 && to.normalize().dot(look) < 0.2) {
				continue;
			}
			if (AntiMagic.isMagicProjectile(pr)) {
				Asta.slice(level, pr);
				if (Asta.sword(player) == AstaSword.DWELLER) {
					soak(player, 8f);
				}
			} else {
				Vec3 v = pr.getDeltaMovement();
				pr.setDeltaMovement(v.scale(-1.2));
				pr.setOwner(player);
				pr.hurtMarked = true;
				level.sendParticles(ParticleTypes.CRIT, pr.getX(), pr.getY(), pr.getZ(), 6, 0.1, 0.1, 0.1, 0.2);
			}
			parried(player);
		}
	}

	/** A parry worked: the flash, a little stamina back, training. */
	static void parried(ServerPlayer player) {
		AstaState s = Asta.state(player);
		long now = player.level().getGameTime();
		if (now - s.parriedAt < 4) {
			return;
		}
		AstaState n = s.copy();
		n.parriedAt = now;
		n.stamina = Math.min(AstaConfig.STAMINA_MAX, n.stamina + 4f);
		Asta.save(player, n);
		Asta.sound(player, SoundEvents.ANVIL_PLACE, 0.4f, 1.8f);
		Asta.train(player, AstaConfig.MASTERY_PARRY);
	}

	/** Demon-Dweller soaks magic into {@code stored}. */
	static void soak(ServerPlayer player, float amount) {
		AstaState n = Asta.state(player).copy();
		n.stored = Math.min(AstaConfig.STORED_MAX, n.stored + amount);
		Asta.save(player, n);
	}

	/** The parry's counter on a melee attacker. */
	static void counter(ServerPlayer player, LivingEntity attacker) {
		AstaForm f = Asta.form(player);
		float dmg = f.tier() == 0 ? 22f : f.tier() == 1 ? 26f : 34f;
		if (Asta.hit(player, attacker, dmg)) {
			AbilityHelpers.knockbackFrom(attacker, player.position(), 1.0);
		}
		arc(player, 2.5, Asta.slashColour(f));
		parried(player);
	}

	static boolean groundSmash(ServerPlayer player) {
		player.swing(InteractionHand.MAIN_HAND, true);
		Vec3 c = player.position().add(player.getLookAngle().multiply(1.5, 0, 1.5));
		shockwave(player, new Vec3(c.x, player.getY(), c.z), 5.0, AstaConfig.SMASH, false, false, Asta.WHITE);
		return true;
	}

	static boolean meteorite(ServerPlayer player, AstaForm f) {
		Vec3 look = player.getLookAngle();
		Vec3 h = new Vec3(look.x, 0, look.z).normalize();
		Asta.stopFlight(player);
		AbilityHelpers.launchSelf(player, new Vec3(h.x * 0.6, 1.3, h.z * 0.6));
		Asta.sound(player, SoundEvents.WITHER_SHOOT, 0.6f, 0.8f);
		double r = f.tier() == 2 ? 9.0 : 7.0;
		float dmg = f.tier() == 2 ? 58f : 48f;
		schedule(player, 0, (p, age) -> {
			if (age == 10) {
				AbilityHelpers.launchSelf(p, new Vec3(h.x * 0.6, -2.4, h.z * 0.6)); // down like a meteor
			}
			if (age > 2) {
				Vec3 c = p.position();
				level(p).sendParticles(Asta.dust(Asta.slashColour(f), 1.8f), c.x, c.y + 1, c.z, 4, 0.3, 0.5, 0.3, 0.0);
			}
			if (age > 10 && (p.onGround() || age > 50)) {
				shockwave(p, p.position(), r, dmg, false, false, Asta.slashColour(f));
				p.resetFallDistance();
				return true;
			}
			return false;
		});
		return true;
	}

	// ---------------------------------------------------------------- Shift+V

	static boolean cleanse(ServerPlayer player) {
		int n = Asta.cleanse(player, 10.0, true);
		ServerLevel level = level(player);
		ring(level, player.position().add(0, 0.3, 0), 10.0, Asta.BLACK, 60);
		level.sendParticles(Asta.dust(Asta.BLACK, 2.0f), player.getX(), player.getY() + 1, player.getZ(), 40, 1.5, 1.0, 1.5, 0.0);
		Asta.sound(player, SoundEvents.BEACON_DEACTIVATE, 1.0f, 0.7f);
		Asta.say(player, "message.projecthero.asta.cleansed", ChatFormatting.GRAY, n);
		return true;
	}

	static boolean devilAura(ServerPlayer player) {
		AURA_UNTIL.put(player.getUUID(), player.level().getGameTime() + 8 * 20);
		Asta.sound(player, SoundEvents.WARDEN_ROAR, 0.6f, 1.3f);
		ring(level(player), player.position().add(0, 0.3, 0), 8.0, Asta.RED, 60);
		return true;
	}

	// ---------------------------------------------------------------- Z tap

	static boolean cleave(ServerPlayer player) {
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.5f);
		Asta.sound(player, SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
		double range = 5.0 + Asta.sword(player).reach;
		arc(player, range, Asta.WHITE);
		for (LivingEntity e : inFront(player, range, 0.45)) {
			if (Asta.hit(player, e, AstaConfig.CLEAVE)) {
				AbilityHelpers.knockbackFrom(e, player.position(), 1.2);
			}
		}
		Vec3 c = player.position().add(player.getLookAngle().multiply(2.5, 0, 2.5));
		shockwave(player, new Vec3(c.x, player.getY(), c.z), 3.0, 0f, false, true, Asta.WHITE);
		addWave(player, new Wave(level(player), player.getEyePosition().add(0, -0.4, 0), player.getLookAngle(), 1.5, 14, 1.8, 30f, Asta.WHITE, false,
				false));
		return true;
	}

	static boolean hurricane(ServerPlayer player) {
		Asta.sound(player, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.0f, 0.6f);
		schedule(player, 0, (p, age) -> {
			ServerLevel level = level(p);
			double a = age * 0.9;
			for (int k = 0; k < 4; k++) {
				double b = a + k * Math.PI / 2;
				for (double r = 1.0; r <= 5.0; r += 1.0) {
					level.sendParticles(Asta.dust(Asta.BLACK, 1.4f), p.getX() + Math.cos(b) * r, p.getY() + 0.8 + r * 0.1, p.getZ() + Math.sin(b) * r, 1,
							0.05, 0.05, 0.05, 0.0);
				}
			}
			p.setYRot(p.getYRot() + 40f);
			if (age % 5 == 0 && age < 30) {
				p.swing(InteractionHand.MAIN_HAND, true);
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.9f);
				for (LivingEntity e : enemies(p, p.position(), 5.0)) {
					if (Asta.hit(p, e, 12f)) {
						AbilityHelpers.push(e, e.position().subtract(p.position()).normalize().scale(0.2).add(0, 0.2, 0));
					}
				}
			}
			if (age >= 32) {
				for (LivingEntity e : enemies(p, p.position(), 5.5)) {
					if (Asta.hit(p, e, 40f)) {
						AbilityHelpers.knockbackFrom(e, p.position(), 1.4);
					}
				}
				ring(level, p.position().add(0, 1, 0), 5.5, Asta.BLACK, 50);
				return true;
			}
			return false;
		});
		return true;
	}

	static boolean divider(ServerPlayer player) {
		player.swing(InteractionHand.MAIN_HAND, true);
		Asta.sound(player, SoundEvents.WARDEN_SONIC_BOOM, 1.0f, 0.7f);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
		Vec3 start = player.getEyePosition().add(0, -0.3, 0);
		Wave w = new Wave(level(player), start, player.getLookAngle(), 2.0, 22, 5.0, AstaConfig.DIVIDER, Asta.RED, true, true);
		addWave(player, w);
		// the black edge either side
		addWave(player, new Wave(level(player), start.add(0, 0.4, 0), player.getLookAngle(), 2.0, 22, 4.0, 0f, Asta.BLACK, true, true));
		return true;
	}

	// ---------------------------------------------------------------- hold Z

	static boolean bullRush(ServerPlayer player) {
		Asta.sound(player, SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
		Set<Integer> struck = new HashSet<>();
		schedule(player, 0, (p, age) -> {
			Vec3 look = p.getLookAngle();
			Vec3 h = new Vec3(look.x, 0, look.z).normalize();
			AbilityHelpers.launchSelf(p, new Vec3(h.x * 0.9, p.getDeltaMovement().y, h.z * 0.9));
			Vec3 c = p.position().add(0, 1, 0);
			level(p).sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.3, 0.05, 0.3, 0.02);
			for (LivingEntity e : enemies(p, c.add(h.scale(1.0)), 2.2)) {
				if (struck.add(e.getId())) {
					Asta.hit(p, e, AstaConfig.RUSH);
					AbilityHelpers.push(e, h.scale(1.0).add(0, 0.4, 0));
				}
			}
			if (age >= 30) {
				p.swing(InteractionHand.MAIN_HAND, true);
				arc(p, 4.5, Asta.WHITE);
				for (LivingEntity e : inFront(p, 4.5, 0.3)) {
					Asta.hit(p, e, 30f);
				}
				return true;
			}
			return false;
		});
		return true;
	}

	static boolean meteoriteStorm(ServerPlayer player) {
		Vec3 aim = aimPoint(player, 24);
		Asta.sound(player, SoundEvents.WITHER_SPAWN, 0.5f, 1.4f);
		for (int i = 0; i < 6; i++) {
			double a = player.getRandom().nextDouble() * Math.PI * 2;
			double r = player.getRandom().nextDouble() * 5.0;
			Vec3 at = aim.add(Math.cos(a) * r, 0, Math.sin(a) * r);
			schedule(player, 6 + i * 6, (p, age) -> {
				ServerLevel level = level(p);
				if (age < 6) {
					level.sendParticles(Asta.dust(Asta.BLACK, 2.0f), at.x, at.y + 8 - age * 1.3, at.z, 6, 0.2, 0.2, 0.2, 0.0);
					return false;
				}
				shockwave(p, at, 4.0, 30f, false, false, Asta.BLACK);
				return true;
			});
		}
		return true;
	}

	static boolean annihilation(ServerPlayer player) {
		Asta.sound(player, SoundEvents.WARDEN_ROAR, 1.0f, 0.6f);
		schedule(player, 0, (p, age) -> {
			ServerLevel level = level(p);
			p.setDeltaMovement(0, 0, 0);
			p.hurtMarked = true;
			if (age % 5 == 0 && age < 55) {
				p.swing(age % 10 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
				double a = age * 0.7;
				for (int k = 0; k < 3; k++) {
					double b = a + k * Math.PI * 2 / 3;
					Vec3 d = new Vec3(Math.cos(b), 0, Math.sin(b));
					for (double r = 0.5; r <= 8.0; r += 0.6) {
						Vec3 q = p.position().add(d.scale(r)).add(0, 1.0, 0);
						level.sendParticles(Asta.dust(k == 0 ? Asta.RED : Asta.BLACK, 1.5f), q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.0);
					}
				}
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.6f);
				for (LivingEntity e : enemies(p, p.position(), 8.0)) {
					Asta.hit(p, e, 20f, true, true);
				}
			}
			if (age >= 60) {
				for (LivingEntity e : enemies(p, p.position(), 9.0)) {
					if (Asta.hit(p, e, 85f, true, true)) {
						AbilityHelpers.knockbackFrom(e, p.position(), 1.8);
					}
				}
				shockwave(p, p.position(), 9.0, 0f, true, true, Asta.RED);
				return true;
			}
			return false;
		});
		return true;
	}

	// ---------------------------------------------------------------- Shift+Z

	static boolean blinkStrike(ServerPlayer player, AstaForm f) {
		int t = f.tier();
		LivingEntity first = aimed(player, 22);
		if (first == null) {
			Asta.say(player, "message.projecthero.asta.no_target", ChatFormatting.GRAY);
			return false;
		}
		List<LivingEntity> targets = new ArrayList<>();
		targets.add(first);
		if (t == 1) {
			for (LivingEntity e : enemies(player, first.position(), 10)) {
				if (targets.size() >= 3) {
					break;
				}
				if (!targets.contains(e)) {
					targets.add(e);
				}
			}
		}
		float dmg = t == 0 ? AstaConfig.BLINK_STRIKE : t == 1 ? 40f : AstaConfig.DEVIL_FLASH;
		for (int i = 0; i < targets.size(); i++) {
			LivingEntity target = targets.get(i);
			schedule(player, i * 6, (p, age) -> {
				if (!target.isAlive()) {
					return true;
				}
				Vec3 behind = target.position().add(target.getLookAngle().multiply(-1.4, 0, -1.4));
				Vec3 spot = safeSpot(level(p), behind);
				if (spot == null) {
					spot = target.position().add(0, target.getBbHeight() + 0.2, 0);
				}
				teleport(p, spot, yawTo(spot, target.position()));
				p.swing(InteractionHand.MAIN_HAND, true);
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.7f);
				level(p).sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 2, 0.3, 0.3, 0.3, 0);
				level(p).sendParticles(Asta.dust(Asta.slashColour(f), 2.0f), target.getX(), target.getY() + 1, target.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
				Asta.hit(p, target, dmg, t == 2, t == 2);
				return true;
			});
		}
		return true;
	}

	/** Ticks left of Devil Union, for the HUD (the form's own timer). */
	public static int unionLeft(net.minecraft.world.entity.player.Player player) {
		AstaState s = Asta.peek(player);
		if (s == null || s.unionUntil <= 0L) {
			return 0;
		}
		return (int) Math.max(0L, s.unionUntil - player.level().getGameTime());
	}

	/** Used by {@link AstaDamage}: an entity standing in front of him (for the parry's arc). */
	static boolean inFrontOf(ServerPlayer player, Entity attacker) {
		Vec3 to = attacker.position().subtract(player.position());
		Vec3 look = player.getLookAngle();
		return to.horizontalDistanceSqr() < 1.0e-4 || new Vec3(to.x, 0, to.z).normalize().dot(new Vec3(look.x, 0, look.z).normalize()) > 0.0;
	}
}
