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
import com.projecthero.mod.asta.AstaDamageTable.Cast;
import com.projecthero.mod.asta.AstaDamageTable.Row;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.asta.entity.AstaSlash;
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
 *
 * <p>v0.18.7 rework (user: too much damage, stiff and unclear): every move
 * <ul>
 *   <li>takes its damage from {@link AstaDamageTable} (one {@link Cast} per use, inside the A-tier bands),</li>
 *   <li>plays a body clip ({@link AstaAnim}, {@code AstaPose} on the client) with a wind-up, and lands on the clip's contact tick,</li>
 *   <li>draws its cut as a solid curved blade ({@link AstaSlash}) in the plane the arm swings through, from where he aims.</li>
 * </ul>
 * The drawn sword flavours them: Demon-Dweller's slashes carry stored magic, Demon-Destroyer's hits cleanse ({@link Asta#hit}),
 * Demon-Slayer hits a little harder and breaks shields, the katana reaches further and recovers faster.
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

	/** A travelling slash (drawn by an {@link AstaSlash}), or a thrown / falling / orbiting sword (with {@link #display}). */
	static final class Wave {
		final ServerLevel level;
		Vec3 pos;
		Vec3 dir;
		final double speed;
		final int life;
		final double width;
		final float perHit;
		final Cast cast;
		/** Comes back to him after half its life (the Grimoire Toss). */
		boolean boomerang;
		/** Each target is hit once (true) or every 10 ticks (false). */
		boolean once = true;
		int age;
		Display.ItemDisplay display;
		AstaSlash picture;
		final Set<Integer> hit = new HashSet<>();

		Wave(ServerLevel level, Vec3 pos, Vec3 dir, double speed, int life, double width, float perHit, Cast cast) {
			this.level = level;
			this.pos = pos;
			this.dir = dir.normalize();
			this.speed = speed;
			this.life = life;
			this.width = width;
			this.perHit = perHit;
			this.cast = cast;
		}
	}

	private static final Map<UUID, List<Task>> TASKS = new ConcurrentHashMap<>();
	private static final Map<UUID, List<Wave>> WAVES = new ConcurrentHashMap<>();
	/** Shift+X Ki Sense Dodge / Devil Step: untouchable until this game time. */
	private static final Map<UUID, Long> DODGE_UNTIL = new ConcurrentHashMap<>();
	/** Shift+V Devil Aura: on until this game time, and its one cast (16 at most to anyone over the 8 s). */
	private static final Map<UUID, Long> AURA_UNTIL = new ConcurrentHashMap<>();
	private static final Map<UUID, Cast> AURA_CAST = new ConcurrentHashMap<>();

	/** The blade's black core, and the edge each form draws round it. */
	static final int CORE = 0x0C0B10;

	private AstaMoves() {
	}

	static void clearSessionState() {
		for (List<Wave> l : WAVES.values()) {
			for (Wave w : l) {
				drop(w);
			}
		}
		TASKS.clear();
		WAVES.clear();
		DODGE_UNTIL.clear();
		AURA_UNTIL.clear();
		AURA_CAST.clear();
	}

	static void forget(UUID id) {
		List<Wave> l = WAVES.remove(id);
		if (l != null) {
			for (Wave w : l) {
				drop(w);
			}
		}
		TASKS.remove(id);
		DODGE_UNTIL.remove(id);
		AURA_UNTIL.remove(id);
		AURA_CAST.remove(id);
	}

	private static void drop(Wave w) {
		if (w.display != null) {
			w.display.discard();
		}
		if (w.picture != null) {
			w.picture.discard();
		}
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

	/** Runs {@code r} once, {@code delay} ticks from now (0: this tick's task pass). */
	static void at(ServerPlayer player, int delay, java.util.function.Consumer<ServerPlayer> r) {
		schedule(player, delay, (p, age) -> {
			r.accept(p);
			return true;
		});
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
		if (Asta.orbing(player)) {
			return; // v0.18.10: inside the transformation orb nothing can be done until it bursts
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
					if (w.picture != null) {
						w.picture.endIn(4); // fades where it stopped
					}
					it.remove();
				}
			}
		}
		if (aura(player) && player.tickCount % 20 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			Cast cast = AURA_CAST.get(player.getUUID());
			for (LivingEntity e : enemies(player, player.position(), 8.0)) {
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1));
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
				if (cast != null) {
					Asta.hit(player, e, 2f, cast);
				}
			}
			ring(level, player.position().add(0, 0.2, 0), 8.0, Asta.RED, 40);
		} else if (!aura(player)) {
			AURA_CAST.remove(player.getUUID());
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
		if (w.picture != null) {
			w.picture.follow(w.pos, w.dir);
			if (w.age % 2 == 0) {
				w.level.sendParticles(ParticleTypes.SMOKE, w.pos.x, w.pos.y, w.pos.z, 2, w.width * 0.3, 0.15, w.width * 0.3, 0.01);
			}
		} else if (w.display != null) {
			w.display.teleportTo(w.pos.x, w.pos.y - 0.5, w.pos.z);
			float yaw = (float) (Mth.atan2(w.dir.z, w.dir.x) * Mth.RAD_TO_DEG) - 90f;
			w.display.setYRot(yaw);
			w.level.sendParticles(ParticleTypes.SMOKE, w.pos.x, w.pos.y, w.pos.z, 1, 0.1, 0.1, 0.1, 0.0);
		}
		// spells in the way are cut apart
		AABB sweep = new AABB(from, w.pos).inflate(w.width, 1.2, w.width);
		for (Projectile pr : w.level.getEntitiesOfClass(Projectile.class, sweep, AntiMagic::isMagicProjectile)) {
			if (pr.getOwner() != player) {
				Asta.slice(player, pr);
			}
		}
		if (w.cast != null && w.perHit > 0f) {
			for (LivingEntity e : w.level.getEntitiesOfClass(LivingEntity.class, sweep, e -> e != player && e.isAlive() && HeroTargets.canHarm(player, e))) {
				if (w.once ? w.hit.add(e.getId()) : w.age % 10 == 0) {
					if (Asta.hit(player, e, w.perHit, w.cast)) {
						AbilityHelpers.knockbackFrom(e, from, 0.5);
						impact(w.level, e);
					}
				}
			}
		}
		return blocked && !w.boomerang;
	}

	// ---------------------------------------------------------------- drawing

	/** The edge round his black blade: off-white in Base, smoke grey in the Black forms, red in Devil Union. */
	static int edge(AstaForm f) {
		return switch (f) {
			case BASE -> 0xE6E1D3;
			case BLACK_PARTIAL, BLACK_FULL -> 0x7C7688;
			case DEVIL_UNION -> Asta.RED;
		};
	}

	/** Where a swing's trail is centred: his chest, just under his eyes. */
	static Vec3 chest(ServerPlayer p) {
		return p.getEyePosition().add(0, -0.4, 0);
	}

	/**
	 * A swing's trail, opening across its arc in {@code sweep} ticks in the plane of the cut ({@code roll}, see {@link AstaSlash}). Facing
	 * where he looks, tipped at most 40 degrees up or down so a cut at the ground still reads.
	 */
	static AstaSlash sweepFx(ServerPlayer p, float roll, float radius, float arc, float thick, int sweep, int edge) {
		return AstaSlash.spawn(level(p), AstaSlash.SWEEP, chest(p), p.getYRot(), Mth.clamp(p.getXRot(), -40f, 40f), roll, radius, arc, thick, CORE, edge,
				sweep, sweep + 6);
	}

	/** A flying crescent: the picture for a {@link Wave}. */
	static Wave slashWave(ServerPlayer p, Vec3 start, Vec3 dir, double speed, int life, double width, float perHit, Cast cast, float roll, int edge) {
		Wave w = new Wave(level(p), start, dir, speed, life, width, perHit, cast);
		AstaSlash pic = AstaSlash.spawn(level(p), AstaSlash.WAVE, start, 0f, 0f, roll, (float) width, 62f, (float) Math.max(0.3, width * 0.22), CORE, edge,
				1, life + 6);
		pic.follow(start, w.dir);
		w.picture = pic;
		return addWave(p, w);
	}

	/** The spark of a blade landing on something. */
	static void impact(ServerLevel level, LivingEntity e) {
		Vec3 c = e.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 8, 0.25, 0.3, 0.25, 0.35);
		level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 4, 0.2, 0.3, 0.2, 0.02);
	}

	/**
	 * A melee swing: clip {@code anim} starts now, the trail opens a tick before contact and the cone in front is hit at contact. {@code
	 * then} (may be null) runs at contact after the hits.
	 */
	static void swing(ServerPlayer player, int anim, float roll, double range, double cos, float arc, float thick, Cast cast, float perHit, double knock,
			java.util.function.Consumer<ServerPlayer> then) {
		Asta.anim(player, anim);
		int hit = AstaAnim.hit(anim);
		AstaForm f = Asta.form(player);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.3f); // the wind-up's whoosh
		at(player, Math.max(0, hit - 1), p -> sweepFx(p, roll, (float) (range * 0.8), arc, thick, 3, edge(f)));
		at(player, hit, p -> {
			p.swing(InteractionHand.MAIN_HAND, false);
			Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.75f);
			for (LivingEntity e : inFront(p, range, cos)) {
				if (Asta.hit(p, e, perHit, cast)) {
					impact(level(p), e);
					if (knock > 0) {
						AbilityHelpers.knockbackFrom(e, p.position(), knock);
					}
				}
			}
			if (then != null) {
				then.accept(p);
			}
		});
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

	/** Dirt (or whatever he stands on) kicked up at {@code at}'s feet. */
	static void kick(ServerLevel level, Vec3 at, int n) {
		BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
		if (ground.isAir()) {
			return;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.05, at.z, n, 0.35, 0.02, 0.35, 0.15);
	}

	static void ring(ServerLevel level, Vec3 c, double r, int colour, int n) {
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			level.sendParticles(Asta.dust(colour, 1.5f), c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** A shockwave (no blocks broken): hits and throws up everything in {@code r}, with the ground's own particles. */
	static void shockwave(ServerPlayer player, Vec3 c, double r, Cast cast, float perHit, int colour) {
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
		if (cast == null || perHit <= 0f) {
			return;
		}
		for (LivingEntity e : enemies(player, c, r)) {
			if (Asta.hit(player, e, perHit, cast)) {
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
		level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 1, from.z, 12, 0.3, 0.6, 0.3, 0.02);
		player.teleportTo(level, to.x, to.y, to.z, yaw, player.getXRot());
		player.resetFallDistance();
		Asta.forOthers(level, player, ParticleTypes.LARGE_SMOKE, to.x, to.y + 1, to.z, 12, 0.3, 0.6, 0.3, 0.02); // round 3: not in his own eyes
		Asta.sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.6f);
	}

	static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90f;
	}

	/** Demon-Dweller: some stored magic rides on the slash (a few points, inside the band), and is used up. */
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
		return take * 0.4f;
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
		double range = 3.4 + Asta.sword(player).reach + (f.tier() > 0 ? 0.6 : 0.0);
		Row row = step == 1 ? Row.COMBO_1 : step == 2 ? Row.COMBO_2 : Row.COMBO_3;
		Cast cast = AstaDamageTable.cast(player, row);
		int anim = step == 1 ? AstaAnim.SWING_R : step == 2 ? AstaAnim.SWING_L : AstaAnim.OVERHEAD;
		float roll = step == 1 ? 12f : step == 2 ? 192f : -90f;
		java.util.function.Consumer<ServerPlayer> then = null;
		if (step == 3) {
			Asta.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
			if (f.tier() > 0) {
				// the Black / Union combo's last cut flies on as a short upright crescent (the same cast: no double hit)
				then = p -> slashWave(p, chest(p), p.getLookAngle(), 1.3, 8, 1.4, cast.cap * 0.6f, cast, -90f, edge(f));
			}
		}
		swing(player, anim, roll, range, 0.35, step == 3 ? 55f : 75f, 0.55f, cast, cast.cap, step == 3 ? (f.tier() == 2 ? 1.2 : 0.8) : 0.25, then);
		return true;
	}

	static boolean thrust(ServerPlayer player, AstaForm f) {
		Asta.anim(player, AstaAnim.THRUST);
		Vec3 look = player.getLookAngle();
		double power = f.tier() == 0 ? 1.6 : f.tier() == 1 ? 2.0 : 2.4;
		Asta.sound(player, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.2f);
		Cast cast = AstaDamageTable.cast(player, Row.THRUST);
		Set<Integer> struck = new HashSet<>();
		at(player, 1, p -> {
			AbilityHelpers.launchSelf(p, new Vec3(look.x * power, Math.max(0.15, look.y * power * 0.5), look.z * power));
			// a narrow upright sliver ahead of the point
			sweepFx(p, -90f, 2.6f, 9f, 0.35f, 2, edge(f));
		});
		schedule(player, 1, (p, age) -> {
			Vec3 c = p.position().add(0, 1.0, 0);
			level(p).sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 2, 0.15, 0.15, 0.15, 0.0);
			for (LivingEntity e : enemies(p, c.add(p.getLookAngle().scale(1.2)), 1.8 + Asta.sword(p).reach * 0.5)) {
				if (struck.add(e.getId()) && Asta.hit(p, e, cast)) {
					impact(level(p), e);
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
		Cast cast = AstaDamageTable.cast(player, Row.SLASH, carried(player));
		Asta.anim(player, AstaAnim.RISING);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.3f);
		int hit = AstaAnim.hit(AstaAnim.RISING);
		at(player, hit - 1, p -> sweepFx(p, 30f, 2.4f, 70f, 0.5f, 2, edge(f)));
		at(player, hit, p -> {
			Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, t == 2 ? 0.5f : 0.8f);
			double width = t == 0 ? 1.6 : t == 1 ? 2.2 : 3.0;
			int life = t == 0 ? 16 : t == 1 ? 22 : 26;
			slashWave(p, chest(p), p.getLookAngle(), 1.5, life, width, cast.cap, cast, 30f, edge(f));
		});
		return true;
	}

	static boolean magicReturn(ServerPlayer player, AstaForm f) {
		AstaState s = Asta.state(player);
		float stored = s.stored;
		AstaState n = s.copy();
		n.stored = 0f;
		Asta.save(player, n);
		Cast cast = AstaDamageTable.cast(player, Row.RETURN, stored * 0.15f);
		Asta.anim(player, AstaAnim.OVERHEAD);
		Asta.sound(player, SoundEvents.EVOKER_CAST_SPELL, 1.0f, 0.7f);
		int purple = f.tier() == 2 ? Asta.RED : 0xB050FF; // the magic he soaked up
		int hit = AstaAnim.hit(AstaAnim.OVERHEAD);
		at(player, hit - 1, p -> sweepFx(p, -90f, 2.6f, 60f, 0.6f, 2, purple));
		at(player, hit, p -> {
			Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
			Vec3 look = p.getLookAngle();
			if (f.tier() < 2) {
				slashWave(p, chest(p), look, 1.6, 24, f.tier() == 0 ? 2.4 : 3.0, cast.cap, cast, -90f, purple);
			} else {
				// Ultimate Return: three crescents in a fan (one cast: a target in two of them still takes the row's number)
				for (int i = -1; i <= 1; i++) {
					slashWave(p, chest(p), look.yRot(i * 0.3f), 1.6, 26, 3.0, cast.cap, cast, -90f, purple);
				}
			}
		});
		return true;
	}

	static boolean toss(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.TOSS, carried(player));
		Asta.anim(player, AstaAnim.THROW);
		at(player, AstaAnim.hit(AstaAnim.THROW), p -> {
			ServerLevel level = level(p);
			Vec3 start = chest(p);
			Wave w = new Wave(level, start, p.getLookAngle(), 1.2, 30, 1.0, cast.cap, cast);
			w.boomerang = true;
			w.display = swordDisplay(level, start, 0f, Asta.sword(p));
			addWave(p, w);
			Asta.sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0f, 0.7f);
		});
		return true;
	}

	static boolean swordRain(ServerPlayer player) {
		ServerLevel level = level(player);
		Vec3 aim = aimPoint(player, 26);
		Cast cast = AstaDamageTable.cast(player, Row.SWORD_RAIN);
		Asta.anim(player, AstaAnim.RAISE);
		Asta.sound(player, SoundEvents.EVOKER_PREPARE_ATTACK, 1.0f, 0.6f);
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI * 2 / 8 + player.getRandom().nextDouble() * 0.4;
			double r = 1.0 + player.getRandom().nextDouble() * 4.0;
			Vec3 top = aim.add(Math.cos(a) * r, 9 + player.getRandom().nextDouble() * 3, Math.sin(a) * r);
			at(player, AstaAnim.hit(AstaAnim.RAISE) + i * 2, p -> {
				Wave w = new Wave(level, top, new Vec3(0, -1, 0), 1.0, 14, 0.9, 8f, cast);
				w.display = swordDisplay(level, top, (float) Math.PI, Asta.sword(p));
				addWave(p, w);
			});
		}
		return true;
	}

	static boolean swordStorm(ServerPlayer player) {
		ServerLevel level = level(player);
		Cast cast = AstaDamageTable.cast(player, Row.SWORD_STORM);
		Asta.anim(player, AstaAnim.RAISE);
		Asta.sound(player, SoundEvents.WITHER_SHOOT, 0.8f, 0.6f);
		List<Display.ItemDisplay> swords = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			swords.add(swordDisplay(level, player.position().add(0, 1, 0), 0f, Asta.sword(player)));
		}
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
					Asta.hit(p, e, 3f, cast);
				}
				ring(level(p), p.position().add(0, 1, 0), 3.2, Asta.RED, 20);
			}
			if (age >= 60) {
				// fired outward
				for (int i = 0; i < swords.size(); i++) {
					Display.ItemDisplay d = swords.get(i);
					double a = spin + i * Math.PI * 2 / swords.size();
					Vec3 dir = new Vec3(Math.cos(a), 0.05, Math.sin(a));
					Wave w = new Wave(level(p), d.position().add(0, 0.5, 0), dir, 1.4, 16, 1.0, 10f, cast);
					w.display = d;
					addWave(p, w);
				}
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
		kick(level, c, 18); // round 2: dirt kicked up at his feet (clouds bloomed over his own first-person view)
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
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.0, c.z, 14, 0.5, 0.4, 0.5, 0.02);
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
		kick(level, player.position(), 10);
		Asta.sound(player, SoundEvents.BREEZE_JUMP, 0.8f, 1.3f);
		return true;
	}

	static boolean blackDash(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 h = new Vec3(look.x, 0, look.z).normalize();
		Asta.anim(player, AstaAnim.DRAW_CUT);
		AbilityHelpers.launchSelf(player, new Vec3(h.x * 2.2, 0.15, h.z * 2.2));
		DODGE_UNTIL.put(player.getUUID(), player.level().getGameTime() + 8);
		Cast cast = AstaDamageTable.cast(player, Row.BLACK_DASH);
		Set<Integer> struck = new HashSet<>();
		Asta.sound(player, SoundEvents.BREEZE_JUMP, 1.0f, 0.8f);
		at(player, AstaAnim.hit(AstaAnim.DRAW_CUT) - 1, p -> sweepFx(p, 8f, 2.4f, 70f, 0.5f, 2, edge(Asta.form(p))));
		schedule(player, 0, (p, age) -> {
			Vec3 c = p.position().add(0, 1, 0);
			level(p).sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 2, 0.3, 0.4, 0.3, 0.0);
			for (LivingEntity e : enemies(p, c, 2.0)) {
				if (struck.add(e.getId()) && Asta.hit(p, e, cast)) {
					impact(level(p), e);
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
		n.anim = AstaAnim.GUARD;
		n.animAt = player.level().getGameTime();
		Asta.save(player, n);
		Asta.sound(player, SoundEvents.SHIELD_BLOCK, 0.6f, 1.4f);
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
				Asta.slice(player, pr);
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

	/** A parry worked: the flash, a little stamina back, a count toward the katana. */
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
		sweepFx(player, 30f, 2.0f, 60f, 0.45f, 2, edge(Asta.form(player)));
		AstaUnlocks.parried(player); // v0.18.8: toward the katana
	}

	/** Demon-Dweller soaks magic into {@code stored}. */
	static void soak(ServerPlayer player, float amount) {
		AstaState n = Asta.state(player).copy();
		n.stored = Math.min(AstaConfig.STORED_MAX, n.stored + amount);
		Asta.save(player, n);
	}

	/** The parry's counter on a melee attacker: a rising cut, at once (he was already braced). */
	static void counter(ServerPlayer player, LivingEntity attacker) {
		AstaForm f = Asta.form(player);
		Cast cast = AstaDamageTable.cast(player, Row.COUNTER);
		Asta.anim(player, AstaAnim.RISING);
		sweepFx(player, 30f, 2.4f, 70f, 0.55f, 2, edge(f));
		if (Asta.hit(player, attacker, cast)) {
			impact(level(player), attacker);
			AbilityHelpers.knockbackFrom(attacker, player.position(), 1.0);
		}
		parried(player);
	}

	static boolean groundSmash(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.GROUND_SMASH);
		Asta.anim(player, AstaAnim.PLUNGE);
		Asta.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.6f);
		at(player, AstaAnim.hit(AstaAnim.PLUNGE) - 1, p -> sweepFx(p, -90f, 2.0f, 50f, 0.55f, 2, edge(Asta.form(p))));
		at(player, AstaAnim.hit(AstaAnim.PLUNGE), p -> {
			Vec3 c = p.position().add(p.getLookAngle().multiply(1.5, 0, 1.5));
			shockwave(p, new Vec3(c.x, p.getY(), c.z), 5.0, cast, cast.cap, edge(Asta.form(p)));
		});
		return true;
	}

	static boolean meteorite(ServerPlayer player, AstaForm f) {
		Vec3 look = player.getLookAngle();
		Vec3 h = new Vec3(look.x, 0, look.z).normalize();
		Cast cast = AstaDamageTable.cast(player, Row.METEORITE);
		Asta.stopFlight(player);
		Asta.anim(player, AstaAnim.PLUNGE);
		AbilityHelpers.launchSelf(player, new Vec3(h.x * 0.6, 1.3, h.z * 0.6));
		Asta.sound(player, SoundEvents.WITHER_SHOOT, 0.6f, 0.8f);
		double r = f.tier() == 2 ? 8.0 : 6.5;
		schedule(player, 0, (p, age) -> {
			if (age == 10) {
				AbilityHelpers.launchSelf(p, new Vec3(h.x * 0.6, -2.4, h.z * 0.6)); // down like a meteor
			}
			if (age > 2) {
				Vec3 c = p.position();
				level(p).sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1, c.z, 2, 0.25, 0.4, 0.25, 0.0);
			}
			if (age > 10 && (p.onGround() || age > 50)) {
				Asta.anim(p, AstaAnim.OVERHEAD);
				sweepFx(p, -90f, 2.2f, 50f, 0.6f, 2, edge(f));
				shockwave(p, p.position(), r, cast, cast.cap, edge(f));
				p.resetFallDistance();
				return true;
			}
			return false;
		});
		return true;
	}

	// ---------------------------------------------------------------- Shift+V

	static boolean cleanse(ServerPlayer player) {
		Asta.anim(player, AstaAnim.RAISE);
		int n = Asta.cleanse(player, 10.0, true);
		ServerLevel level = level(player);
		ring(level, player.position().add(0, 0.3, 0), 10.0, Asta.BLACK, 60);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 30, 1.5, 1.0, 1.5, 0.02);
		Asta.sound(player, SoundEvents.BEACON_DEACTIVATE, 1.0f, 0.7f);
		Asta.say(player, "message.projecthero.asta.cleansed", ChatFormatting.GRAY, n);
		return true;
	}

	static boolean devilAura(ServerPlayer player) {
		Asta.anim(player, AstaAnim.RAISE);
		AURA_UNTIL.put(player.getUUID(), player.level().getGameTime() + 8 * 20);
		AURA_CAST.put(player.getUUID(), AstaDamageTable.cast(player, Row.DEVIL_AURA));
		Asta.sound(player, SoundEvents.WARDEN_ROAR, 0.6f, 1.3f);
		ring(level(player), player.position().add(0, 0.3, 0), 8.0, Asta.RED, 60);
		return true;
	}

	// ---------------------------------------------------------------- Z tap

	/** The big two-handed chop's wind-up: the sword held high, the air pulled in. */
	static void windUp(ServerPlayer player, int ticks, int edge) {
		Asta.sound(player, SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 0.6f);
		schedule(player, 0, (p, age) -> {
			if (age % 2 == 0) {
				Vec3 c = p.position().add(0, 2.4, 0);
				level(p).sendParticles(Asta.dust(edge, 1.2f), c.x, c.y, c.z, 3, 0.6, 0.4, 0.6, 0.0);
				level(p).sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 1, 0.3, 0.2, 0.3, 0.0);
			}
			return age >= ticks - 1;
		});
	}

	static boolean cleave(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.CLEAVE);
		int hit = AstaAnim.hit(AstaAnim.BIG_CHOP);
		Asta.anim(player, AstaAnim.BIG_CHOP);
		windUp(player, hit, edge(AstaForm.BASE));
		double range = 5.0 + Asta.sword(player).reach;
		at(player, hit - 1, p -> sweepFx(p, -90f, 3.6f, 70f, 0.9f, 2, edge(AstaForm.BASE)));
		at(player, hit, p -> {
			Asta.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.5f);
			Asta.sound(p, SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
			for (LivingEntity e : inFront(p, range, 0.45)) {
				if (Asta.hit(p, e, 26f, cast)) {
					impact(level(p), e);
					AbilityHelpers.knockbackFrom(e, p.position(), 1.2);
				}
			}
			Vec3 c = p.position().add(p.getLookAngle().multiply(2.5, 0, 2.5));
			shockwave(p, new Vec3(c.x, p.getY(), c.z), 3.0, null, 0f, edge(AstaForm.BASE));
			slashWave(p, chest(p), p.getLookAngle(), 1.5, 14, 1.8, 14f, cast, -90f, edge(AstaForm.BASE));
		});
		return true;
	}

	static boolean hurricane(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.HURRICANE);
		int edge = edge(Asta.form(player));
		Asta.anim(player, AstaAnim.SPIN);
		Asta.sound(player, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.0f, 0.6f);
		schedule(player, 0, (p, age) -> {
			ServerLevel level = level(p);
			// round 2: his body spins in the clip (AstaPose SPIN); his own view stays put (turning the camera 40 degrees a tick was sickening)
			if (age % 5 == 0 && age < 30) {
				// a full ring cut each turn
				AstaSlash.spawn(level, AstaSlash.SWEEP, chest(p), p.getYRot() + age * 40f, 0f, age % 10 == 0 ? 0f : 180f, 4.2f, 180f, 0.55f, CORE, edge, 3, 8);
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.9f);
				for (LivingEntity e : enemies(p, p.position(), 5.0)) {
					if (Asta.hit(p, e, 5f, cast)) {
						AbilityHelpers.push(e, e.position().subtract(p.position()).normalize().scale(0.2).add(0, 0.2, 0));
					}
				}
			}
			if (age % 3 == 0) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.1, p.getZ(), 2, 2.4, 0.05, 2.4, 0.01);
			}
			if (age >= 32) {
				AstaSlash.spawn(level, AstaSlash.SWEEP, chest(p).add(0, -0.3, 0), p.getYRot(), 0f, 0f, 5.5f, 180f, 1.0f, CORE, edge, 2, 10);
				for (LivingEntity e : enemies(p, p.position(), 5.5)) {
					if (Asta.hit(p, e, 22f, cast)) {
						impact(level, e);
						AbilityHelpers.knockbackFrom(e, p.position(), 1.4);
					}
				}
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.6f);
				return true;
			}
			return false;
		});
		return true;
	}

	static boolean divider(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.DIVIDER);
		int hit = AstaAnim.hit(AstaAnim.BIG_CHOP);
		Asta.anim(player, AstaAnim.BIG_CHOP);
		windUp(player, hit, Asta.RED);
		Asta.sound(player, SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 0.8f);
		at(player, hit - 1, p -> sweepFx(p, -90f, 3.8f, 70f, 1.0f, 2, Asta.RED));
		at(player, hit, p -> {
			Asta.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.0f, 0.7f);
			Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
			// one tall upright crescent that cuts all the way through
			slashWave(p, chest(p), p.getLookAngle(), 2.0, 22, 4.5, cast.cap, cast, -90f, Asta.RED);
		});
		return true;
	}

	// ---------------------------------------------------------------- hold Z

	static boolean bullRush(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.BULL_RUSH);
		Asta.anim(player, AstaAnim.CHARGE);
		Asta.sound(player, SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
		Set<Integer> struck = new HashSet<>();
		schedule(player, 0, (p, age) -> {
			Vec3 look = p.getLookAngle();
			Vec3 h = new Vec3(look.x, 0, look.z).normalize();
			if (age < 28) {
				AbilityHelpers.launchSelf(p, new Vec3(h.x * 0.9, p.getDeltaMovement().y, h.z * 0.9));
				Vec3 c = p.position().add(0, 1, 0);
				kick(level(p), p.position(), 3);
				for (LivingEntity e : enemies(p, c.add(h.scale(1.0)), 2.2)) {
					if (struck.add(e.getId()) && Asta.hit(p, e, 18f, cast)) {
						AbilityHelpers.push(e, h.scale(1.0).add(0, 0.4, 0));
					}
				}
			}
			if (age == 28) {
				// the finishing cut out of the run
				swing(p, AstaAnim.SWING_R, 12f, 4.5, 0.3, 80f, 0.8f, cast, 28f, 1.0, null);
				return true;
			}
			return false;
		});
		return true;
	}

	static boolean meteoriteStorm(ServerPlayer player) {
		Vec3 aim = aimPoint(player, 24);
		Cast cast = AstaDamageTable.cast(player, Row.METEOR_STORM);
		Asta.anim(player, AstaAnim.RAISE);
		Asta.sound(player, SoundEvents.WITHER_SPAWN, 0.5f, 1.4f);
		for (int i = 0; i < 6; i++) {
			double a = player.getRandom().nextDouble() * Math.PI * 2;
			double r = player.getRandom().nextDouble() * 5.0;
			Vec3 at = aim.add(Math.cos(a) * r, 0, Math.sin(a) * r);
			at(player, 6 + i * 6, p -> {
				// a black crescent falls out of the sky and bursts where it lands
				Wave w = new Wave(level(p), at.add(0, 9, 0), new Vec3(0, -1, 0), 1.5, 6, 1.2, 0f, null);
				w.picture = AstaSlash.spawn(level(p), AstaSlash.WAVE, w.pos, 0f, 0f, 0f, 1.6f, 70f, 0.5f, CORE, edge(Asta.form(p)), 1, 12);
				w.picture.follow(w.pos, w.dir);
				addWave(p, w);
			});
			at(player, 12 + i * 6, p -> shockwave(p, at, 4.0, cast, 16f, Asta.BLACK));
		}
		return true;
	}

	static boolean annihilation(ServerPlayer player) {
		Cast cast = AstaDamageTable.cast(player, Row.ANNIHILATION);
		Asta.anim(player, AstaAnim.FLURRY);
		Asta.sound(player, SoundEvents.WARDEN_ROAR, 1.0f, 0.6f);
		schedule(player, 0, (p, age) -> {
			ServerLevel level = level(p);
			p.setDeltaMovement(0, 0, 0);
			p.hurtMarked = true;
			if (age % 5 == 0 && age < 55) {
				// cuts all round him, each in its own plane
				float yaw = p.getYRot() + (age * 47) % 360;
				float roll = (age * 73) % 360;
				AstaSlash.spawn(level, AstaSlash.SWEEP, chest(p), yaw, 0f, roll, 5.0f + (age % 3), 80f, 0.6f, CORE, Asta.RED, 2, 8);
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.6f);
				for (LivingEntity e : enemies(p, p.position(), 8.0)) {
					Asta.hit(p, e, 4f, cast);
				}
			}
			if (age >= 60) {
				AstaSlash.spawn(level, AstaSlash.SWEEP, chest(p), p.getYRot(), 0f, 0f, 8.0f, 180f, 1.2f, CORE, Asta.RED, 2, 10);
				for (LivingEntity e : enemies(p, p.position(), 9.0)) {
					if (Asta.hit(p, e, 30f, cast)) {
						impact(level, e);
						AbilityHelpers.knockbackFrom(e, p.position(), 1.8);
					}
				}
				shockwave(p, p.position(), 9.0, null, 0f, Asta.RED);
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
		Cast cast = AstaDamageTable.cast(player, t == 2 ? Row.DEVIL_FLASH : Row.BLINK_STRIKE);
		Asta.anim(player, AstaAnim.DRAW_CUT);
		for (int i = 0; i < targets.size(); i++) {
			LivingEntity target = targets.get(i);
			at(player, i * 8, p -> {
				if (!target.isAlive()) {
					return;
				}
				Vec3 behind = target.position().add(target.getLookAngle().multiply(-1.4, 0, -1.4));
				Vec3 spot = safeSpot(level(p), behind);
				if (spot == null) {
					spot = target.position().add(0, target.getBbHeight() + 0.2, 0);
				}
				teleport(p, spot, yawTo(spot, target.position()));
				Asta.anim(p, AstaAnim.DRAW_CUT);
			});
			at(player, i * 8 + AstaAnim.hit(AstaAnim.DRAW_CUT) - 1, p -> sweepFx(p, 8f, 2.6f, 80f, t == 2 ? 0.8f : 0.6f, 2, edge(f)));
			at(player, i * 8 + AstaAnim.hit(AstaAnim.DRAW_CUT), p -> {
				if (!target.isAlive()) {
					return;
				}
				Asta.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.7f);
				if (Asta.hit(p, target, cast)) {
					impact(level(p), target);
				}
			});
		}
		return true;
	}

	/** v0.18.8: about how many seconds of Devil Union his stamina has left at the form's own drain (the HUD); 0 out of it. */
	public static int unionLeft(net.minecraft.world.entity.player.Player player) {
		AstaState s = Asta.peek(player);
		if (s == null || !s.hasPower || AstaForm.of(s.form) != AstaForm.DEVIL_UNION) {
			return 0;
		}
		return (int) Math.ceil(s.stamina / AstaConfig.UNION_DRAIN);
	}

	/** Used by {@link AstaDamage}: an entity standing in front of him (for the parry's arc). */
	static boolean inFrontOf(ServerPlayer player, Entity attacker) {
		Vec3 to = attacker.position().subtract(player.position());
		Vec3 look = player.getLookAngle();
		return to.horizontalDistanceSqr() < 1.0e-4 || new Vec3(to.x, 0, to.z).normalize().dot(new Vec3(look.x, 0, look.z).normalize()) > 0.0;
	}
}
