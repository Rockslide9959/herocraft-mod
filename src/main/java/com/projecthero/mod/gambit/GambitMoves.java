package com.projecthero.mod.gambit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.gambit.data.GambitState;
import com.projecthero.mod.gambit.entity.ChargedBlockEntity;
import com.projecthero.mod.gambit.entity.ChargedItemEntity;
import com.projecthero.mod.gambit.entity.GambitCardEntity;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.quirk.explosion.ExplosionTerrain;
import com.projecthero.mod.quirk.fx.QuirkCamera;
import com.projecthero.mod.quirk.fx.QuirkFx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Gambit's six moves (v0.18.7: and a Shift move on each key). A press plays the animation and books the strike for its strike frame ({@link #after}); {@link Run} is one
 * player's bookkeeping, dropped on death, a world change, leaving and with the server.
 */
public final class GambitMoves {
	private record Task(long at, Runnable run) {
	}

	/** Damage waiting for a player's hurt window to pass, so a volley isn't swallowed by it. */
	private record Owed(UUID target, float amount, long until) {
	}

	private static final class Run {
		final List<Task> tasks = new ArrayList<>();
		final List<Owed> owed = new ArrayList<>();
		Vec3 lastPos;
		Vec3 motion = Vec3.ZERO;
		long movedAt = Long.MIN_VALUE / 2, dodgeChargeAt, vaultUntil, softUntil;
		int combo;
		long comboUntil;
	}

	/** Cards thrown together: how much each creature has had from them, and the most it may have. */
	public static final class Volley {
		final Map<UUID, Float> dealt = new HashMap<>();
		final float max;

		public Volley(float max) {
			this.max = max;
		}

		/** What's left of {@code amount} under the limit. */
		float take(LivingEntity e, float amount) {
			float had = dealt.getOrDefault(e.getUUID(), 0f);
			float now = Math.max(0f, Math.min(amount, max - had));
			dealt.put(e.getUUID(), had + now);
			return now;
		}

		public boolean full(LivingEntity e) {
			return dealt.getOrDefault(e.getUUID(), 0f) >= max - 0.01f;
		}
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private GambitMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	static void forget(UUID id) {
		RUNS.remove(id);
	}

	private static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	static void after(ServerPlayer p, int ticks, Runnable r) {
		run(p).tasks.add(new Task(Gambit.now(p) + ticks, r));
	}

	// ================================================================ every tick

	static void tick(ServerPlayer p) {
		Run r = run(p);
		long now = Gambit.now(p);
		move(p, r, p.position(), now);
		for (Task t : List.copyOf(r.tasks)) {
			if (t.at <= now && r.tasks.remove(t) && p.isAlive() && Gambit.hasPower(p)) {
				t.run.run();
			}
		}
		for (Iterator<Owed> it = r.owed.iterator(); it.hasNext();) {
			Owed o = it.next();
			if (!(p.serverLevel().getEntity(o.target) instanceof LivingEntity e) || !e.isAlive() || now > o.until) {
				it.remove();
			} else if (e.invulnerableTime <= 10) {
				float sum = 0f;
				for (Owed all : r.owed) {
					sum += all.target.equals(o.target) ? all.amount : 0f;
				}
				r.owed.removeIf(x -> x.target.equals(o.target));
				Gambit.hit(p, e, sum);
				break;
			}
		}
	}

	/** Moving under his own steam fills the bar, by the block. */
	private static void move(ServerPlayer p, Run r, Vec3 pos, long now) {
		Vec3 d = r.lastPos == null ? Vec3.ZERO : pos.subtract(r.lastPos).multiply(1, 0, 1);
		r.lastPos = pos;
		double len = d.length();
		if (len > 4.0 || p.isPassenger() || p.isSpectator()) {
			r.motion = Vec3.ZERO;
			return;
		}
		r.motion = d;
		if (len >= GambitConfig.MOVING_SPEED) {
			r.movedAt = now;
			Gambit.addCharge(p, (float) Math.min(len, GambitConfig.CHARGE_SPEED_CAP) * GambitConfig.CHARGE_PER_BLOCK);
		}
	}

	/** Public for the tests: he walked {@code blocks} in one tick. */
	public static void walked(ServerPlayer p, double blocks) {
		Run r = run(p);
		r.lastPos = p.position().subtract(blocks, 0, 0);
		move(p, r, p.position(), Gambit.now(p));
	}

	public static boolean moving(ServerPlayer p) {
		return Gambit.now(p) - run(p).movedAt <= GambitConfig.MOVING_GRACE;
	}

	static boolean vaulting(ServerPlayer p) {
		return Gambit.now(p) <= run(p).vaultUntil;
	}

	static boolean softLanding(ServerPlayer p) {
		return Gambit.now(p) <= run(p).softUntil;
	}

	static void dodged(ServerPlayer p, Entity from) {
		Run r = run(p);
		long now = Gambit.now(p);
		if (now - r.dodgeChargeAt >= GambitConfig.DODGE_CHARGE_GAP) {
			r.dodgeChargeAt = now;
			Gambit.addCharge(p, GambitConfig.CHARGE_PER_DODGE);
			GambitState s = Gambit.state(p);
			if (!busy(p) && s.holdStart == 0L && now - s.moveStart > 12) {
				Gambit.play(p, GambitState.DODGE, p.getRandom().nextBoolean() ? 1 : -1);
			}
			Gambit.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.7f, 1.6f);
			p.serverLevel().sendParticles(Gambit.dust(Gambit.PINK, 0.8f), p.getX(), p.getY() + 0.9, p.getZ(), 8, 0.35, 0.5, 0.35, 0);
		}
	}

	/** In a move that uses his hands. */
	private static boolean busy(ServerPlayer p) {
		GambitState s = Gambit.state(p);
		long age = Gambit.now(p) - s.moveStart;
		return age < switch (s.move) {
			case GambitState.THROW -> 6;
			case GambitState.FAN -> 8;
			case GambitState.STAFF_1, GambitState.STAFF_2 -> 8;
			case GambitState.STAFF_3 -> 14;
			case GambitState.PICKUP -> 22;
			case GambitState.VAULT -> 12;
			case GambitState.CHARGE_ITEM -> 14;
			case GambitState.CHARGE_BLOCK -> 10;
			case GambitState.ROYAL -> GambitConfig.ROYAL_TICKS - 4;
			case GambitState.PIERCE -> GambitConfig.PIERCE_RELEASE + 3;
			case GambitState.VOLLEY -> GambitConfig.CARD_RELEASE + GambitConfig.VOLLEY_GAP * (GambitConfig.VOLLEY_CARDS - 1) + 2;
			case GambitState.SWEEP -> 12;
			case GambitState.RING -> 16;
			case GambitState.ACE -> GambitConfig.ACE_THROW + 2;
			case GambitState.AWAKEN -> 20;
			default -> 0;
		};
	}

	// ================================================================ routing

	public static boolean use(ServerPlayer p, String id, boolean shift) {
		String key = shift ? shiftOf(id) : id;
		if (key == null || Gambit.cooldownRemaining(p, GambitAbilityManager.cooldownKey(key)) > 0 || busy(p) || Gambit.state(p).holdStart > 0L) {
			return false;
		}
		return switch (key) {
			case GambitAbilityManager.CARDS -> throwOne(p);
			case GambitAbilityManager.STAFF -> staff(p);
			case GambitAbilityManager.PICKUP -> pickup(p);
			case GambitAbilityManager.VAULT -> vault(p, false);
			case GambitAbilityManager.OBJECT -> object(p, false);
			case GambitAbilityManager.ROYAL -> royal(p);
			// v0.18.7 the Shift moves
			case GambitAbilityManager.PIERCE -> pierce(p);
			case GambitAbilityManager.SWEEP -> sweep(p);
			case GambitAbilityManager.RING -> ring(p);
			case GambitAbilityManager.BACK_VAULT -> vault(p, true);
			case GambitAbilityManager.BLOCK -> object(p, true);
			case GambitAbilityManager.ACE -> ace(p);
			default -> false;
		};
	}

	/** v0.18.7: the Shift move of a key's plain move. */
	private static String shiftOf(String id) {
		return switch (id) {
			case GambitAbilityManager.CARDS -> GambitAbilityManager.PIERCE;
			case GambitAbilityManager.STAFF -> GambitAbilityManager.SWEEP;
			case GambitAbilityManager.PICKUP -> GambitAbilityManager.RING;
			case GambitAbilityManager.VAULT -> GambitAbilityManager.BACK_VAULT;
			case GambitAbilityManager.OBJECT -> GambitAbilityManager.BLOCK;
			case GambitAbilityManager.ROYAL -> GambitAbilityManager.ACE;
			default -> null;
		};
	}

	// ================================================================ R: Charged Cards

	public static boolean startHold(ServerPlayer p, boolean shift) {
		if (Gambit.cooldownRemaining(p, shift ? GambitAbilityManager.PIERCE : GambitAbilityManager.CARDS) > 0 || busy(p)) {
			return false;
		}
		GambitState n = Gambit.state(p).copy();
		n.holdStart = Gambit.now(p);
		n.staffUntil = 0L;
		Gambit.save(p, n);
		return true;
	}

	public static void releaseHold(ServerPlayer p, boolean shift) {
		GambitState s = Gambit.state(p);
		if (s.holdStart <= 0L) {
			return;
		}
		long held = Gambit.now(p) - s.holdStart;
		GambitState n = s.copy();
		n.holdStart = 0L;
		Gambit.save(p, n);
		if (!p.isAlive() || !Gambit.hasPower(p)) {
			return;
		}
		if (shift) { // v0.18.7 Shift+R: the Card Volley held, the Piercing Card tapped (or with no charge for a volley)
			if (held >= GambitConfig.FAN_HOLD && Gambit.hasCharge(p, GambitConfig.VOLLEY_COST)) {
				volley(p);
			} else {
				pierce(p);
			}
		} else if (held >= GambitConfig.FAN_HOLD && Gambit.hasCharge(p, GambitConfig.FAN_COST)) {
			fan(p);
		} else {
			throwOne(p); // too short for a fan, or no charge for one
		}
	}

	private static boolean throwOne(ServerPlayer p) {
		Gambit.play(p, GambitState.THROW, 0);
		Gambit.startCooldown(p, GambitAbilityManager.CARDS, GambitConfig.CARD_COOLDOWN);
		after(p, GambitConfig.CARD_RELEASE, () -> {
			card(p, p.getLookAngle(), GambitConfig.CARD_SPEED, GambitConfig.CARD_DAMAGE, GambitCardEntity.FLY, GambitConfig.CARD_LIFE, null, null);
			Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 0.9f, 1.7f);
			Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.35f, 1.8f);
		});
		return true;
	}

	private static void fan(ServerPlayer p) {
		Gambit.spend(p, GambitConfig.FAN_COST);
		Gambit.play(p, GambitState.FAN, 0);
		Gambit.startCooldown(p, GambitAbilityManager.CARDS, GambitConfig.FAN_COOLDOWN);
		after(p, GambitConfig.CARD_RELEASE, () -> {
			Volley v = new Volley(GambitConfig.FAN_DAMAGE * GambitConfig.FAN_MAX_PER_TARGET);
			for (int i = 0; i < GambitConfig.FAN_CARDS; i++) {
				float off = (i - (GambitConfig.FAN_CARDS - 1) / 2f) * GambitConfig.FAN_SPREAD;
				card(p, turned(p, off, 0f), GambitConfig.CARD_SPEED, GambitConfig.FAN_DAMAGE, GambitCardEntity.FLY, GambitConfig.CARD_LIFE, v, null);
			}
			Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.3f);
			Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.4f);
		});
	}

	/** v0.18.7 Shift+R tap: a slower, heavier card that goes through up to three creatures. Free. Public for the tests. */
	public static boolean pierce(ServerPlayer p) {
		Gambit.play(p, GambitState.PIERCE, 0);
		Gambit.startCooldown(p, GambitAbilityManager.PIERCE, GambitConfig.PIERCE_COOLDOWN);
		Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 1.8f);
		after(p, GambitConfig.PIERCE_RELEASE, () -> {
			card(p, p.getLookAngle(), GambitConfig.PIERCE_SPEED, GambitConfig.PIERCE_DAMAGE, GambitCardEntity.PIERCE, GambitConfig.PIERCE_LIFE, null, null)
					.pierce(GambitConfig.PIERCE_TARGETS);
			Gambit.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.6f, 1.6f);
			Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 0.9f, 1.2f);
		});
		return true;
	}

	/** v0.18.7 Shift+R held: three cards, one after another, homing on what he aims at. 12 charge. Public for the tests. */
	public static boolean volley(ServerPlayer p) {
		if (!Gambit.spend(p, GambitConfig.VOLLEY_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.VOLLEY, 0);
		Gambit.startCooldown(p, GambitAbilityManager.PIERCE, GambitConfig.VOLLEY_COOLDOWN);
		LivingEntity aimed = AbilityHelpers.raycastEntity(p, GambitConfig.VOLLEY_RANGE);
		LivingEntity target = aimed != null && HeroTargets.canHarm(p, aimed) ? aimed : null;
		for (int i = 0; i < GambitConfig.VOLLEY_CARDS; i++) {
			final int n = i;
			after(p, GambitConfig.CARD_RELEASE + i * GambitConfig.VOLLEY_GAP, () -> {
				boolean lock = target != null && target.isAlive();
				card(p, p.getLookAngle(), GambitConfig.CARD_SPEED, GambitConfig.VOLLEY_DAMAGE, lock ? GambitCardEntity.HOMING : GambitCardEntity.FLY,
						GambitConfig.CARD_LIFE, null, lock ? target : null);
				Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.6f + 0.1f * n);
				Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 0.8f, 1.5f + 0.1f * n);
			});
		}
		return true;
	}

	/** His look turned by {@code yaw} sideways and {@code pitch} up, in degrees, as he sees it. */
	private static Vec3 turned(ServerPlayer p, float yaw, float pitch) {
		Vec3 look = p.getLookAngle();
		Vec3 right = Vec3.directionFromRotation(0f, p.getYRot() + 90f);
		Vec3 up = right.cross(look);
		return look.add(right.scale(Math.tan(yaw * Mth.DEG_TO_RAD))).add(up.scale(Math.tan(pitch * Mth.DEG_TO_RAD))).normalize();
	}

	/** Throws one counted card from his hand at where he's looking. */
	private static GambitCardEntity card(ServerPlayer p, Vec3 dir, double speed, float damage, int mode, int life, Volley volley, LivingEntity target) {
		boolean ace = Gambit.drawCard(p);
		Vec3 eye = p.getEyePosition();
		Vec3 from = handPos(p);
		Vec3 vel = mode == GambitCardEntity.FLY ? eye.add(dir.scale(16)).subtract(from).normalize().scale(speed) : dir.scale(speed);
		GambitCardEntity c = new GambitCardEntity(p, from, vel, mode, life, ace ? aceFace(p.getRandom()) : plainFace(p.getRandom()), ace,
				damage * (ace ? GambitConfig.ACE_MULT : 1f), volley, target);
		p.serverLevel().addFreshEntity(c);
		if (ace) {
			Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1.6f);
		}
		return c;
	}

	/** His hand, or his eyes when a wall is in the way. */
	private static Vec3 handPos(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), hand = Gambit.handPos(p);
		return p.level().clip(new ClipContext(eye, hand, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS ? hand : eye;
	}

	/** Faces are suit * 13 + rank: suits hearts, diamonds, clubs, spades; rank 0 is the Ace, 12 the King. */
	private static int plainFace(RandomSource r) {
		return r.nextInt(4) * 13 + 1 + r.nextInt(12);
	}

	private static int aceFace(RandomSource r) {
		return r.nextInt(4) * 13;
	}

	/** A card strikes home (from the card). Returns whether it landed. */
	public static boolean cardHit(ServerPlayer p, LivingEntity e, float amount, Volley volley) {
		if (!HeroTargets.canHarm(p, e)) {
			return false;
		}
		if (volley != null) {
			amount = volley.take(e, amount);
			if (amount <= 0f) {
				return false;
			}
		}
		if (e instanceof Player && e.invulnerableTime > 10) {
			run(p).owed.add(new Owed(e.getUUID(), amount, Gambit.now(p) + 60));
			return true;
		}
		return Gambit.hit(p, e, amount);
	}

	// ================================================================ G: Bo Staff

	private static boolean staff(ServerPlayer p) {
		Run r = run(p);
		long now = Gambit.now(p);
		int step = now <= r.comboUntil ? r.combo : 0;
		r.combo = (step + 1) % 3;
		r.comboUntil = now + GambitConfig.COMBO_WINDOW;
		Gambit.play(p, GambitState.STAFF_1 + step, 0);
		Gambit.startCooldown(p, GambitAbilityManager.STAFF, GambitConfig.STAFF_COOLDOWN[step]);
		Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, step == 2 ? 0.7f : 1.15f + 0.1f * step);
		after(p, GambitConfig.STAFF_HIT[step], () -> staffHit(p, step));
		return true;
	}

	/** One swing lands: everything in the arc in front of him; the third also blasts. Public for the tests. */
	public static int staffHit(ServerPlayer p, int step) {
		ServerLevel level = p.serverLevel();
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.getEyePosition();
		List<LivingEntity> struck = new ArrayList<>();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, eye.add(0, -0.6, 0), GambitConfig.STAFF_REACH)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye.add(0, -0.6, 0));
			boolean touching = e.getBoundingBox().inflate(0.3).intersects(p.getBoundingBox());
			if ((touching || to.normalize().dot(look) >= GambitConfig.STAFF_ARC_COS) && p.hasLineOfSight(e)) {
				struck.add(e);
			}
		}
		int n = 0;
		for (LivingEntity e : struck) {
			if (cardHit(p, e, GambitConfig.STAFF_DAMAGE[step], null)) {
				n++;
				Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0.25);
				level.sendParticles(Gambit.dust(Gambit.PINK, 1.1f), c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0);
				Gambit.sound(level, c, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, step == 2 ? 0.7f : 1.1f);
				Gambit.sound(level, c, SoundEvents.BAMBOO_WOOD_HIT, 0.9f, 0.8f + 0.15f * step);
				if (step < 2 && !Gambit.isBoss(e)) {
					AbilityHelpers.knockbackFrom(e, p.position(), 0.25);
				}
			}
		}
		if (step == 2) {
			Vec3 tip = eye.add(look.multiply(1, 0, 1).normalize().scale(2.4)).add(0, -1.1, 0);
			burstFx(level, tip, (float) GambitConfig.BLAST_RADIUS * 0.8f, true);
			Gambit.sound(level, tip, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.5f);
			for (LivingEntity e : AbilityHelpers.enemiesAround(p, tip, GambitConfig.BLAST_RADIUS)) {
				if (struck.contains(e) || cardHit(p, e, GambitConfig.BLAST_SPLASH, null)) {
					throwBack(p, e, GambitConfig.BLAST_KNOCKBACK, 0.35);
				}
			}
			QuirkCamera.shakeAround(level, tip, 10, 0.25f, 6);
		}
		return n;
	}

	// ================================================================ Shift+G: Staff Sweep

	private static boolean sweep(ServerPlayer p) {
		Gambit.play(p, GambitState.SWEEP, 0);
		Gambit.startCooldown(p, GambitAbilityManager.SWEEP, GambitConfig.SWEEP_COOLDOWN);
		Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.8f);
		after(p, 3, () -> Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.0f));
		after(p, GambitConfig.SWEEP_HIT, () -> sweepHit(p));
		return true;
	}

	/** v0.18.7 Shift+G lands: the staff spun all the way round, everyone within reach. Public for the tests. */
	public static int sweepHit(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 mid = p.position().add(0, 0.9, 0);
		int n = 0;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, mid, GambitConfig.SWEEP_RADIUS)) {
			if (p.hasLineOfSight(e) && cardHit(p, e, GambitConfig.SWEEP_DAMAGE, null)) {
				n++;
				throwBack(p, e, GambitConfig.SWEEP_KNOCKBACK, 0.3);
				Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				level.sendParticles(Gambit.dust(Gambit.PINK, 1.1f), c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0);
				Gambit.sound(level, c, SoundEvents.BAMBOO_WOOD_HIT, 0.9f, 0.9f);
			}
		}
		QuirkFx.ring(level, mid).colours(Gambit.PINK, Gambit.PINK_DEEP).size((float) GambitConfig.SWEEP_RADIUS * 1.4f).thickness(0.25f).life(9).spawn();
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 8;
			level.sendParticles(Gambit.dust(Gambit.PINK, 0.9f), p.getX() + Math.cos(a) * 2.6, p.getY() + 0.9, p.getZ() + Math.sin(a) * 2.6, 1, 0, 0, 0, 0);
		}
		return n;
	}

	private static void throwBack(ServerPlayer p, LivingEntity e, double strength, double lift) {
		if (!Gambit.isBoss(e)) {
			Vec3 away = e.position().subtract(p.position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 1.0e-4 ? p.getLookAngle().multiply(1, 0, 1) : away;
			away = away.normalize().scale(strength * (1.0 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
			e.push(away.x, lift, away.z);
			e.hurtMarked = true;
		}
	}

	// ================================================================ Z: 52 Pickup

	private static boolean pickup(ServerPlayer p) {
		if (!Gambit.spend(p, GambitConfig.PICKUP_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.PICKUP, 0);
		Gambit.startCooldown(p, GambitAbilityManager.PICKUP, GambitConfig.PICKUP_COOLDOWN);
		Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.2f);
		Volley v = new Volley(GambitConfig.PICKUP_MAX_PER_TARGET);
		int[] left = { GambitConfig.PICKUP_CARDS };
		int ticks = Mth.positiveCeilDiv(GambitConfig.PICKUP_CARDS, GambitConfig.PICKUP_PER_TICK);
		for (int t = 0; t < ticks; t++) {
			final int at = t;
			after(p, GambitConfig.PICKUP_RELEASE + t, () -> {
				List<LivingEntity> targets = pickupTargets(p);
				RandomSource rnd = p.getRandom();
				for (int i = 0; i < GambitConfig.PICKUP_PER_TICK && left[0] > 0; i++) {
					int n = left[0]--;
					LivingEntity target = targets.isEmpty() ? null : targets.get(n % targets.size());
					Vec3 dir = turned(p, (rnd.nextFloat() - 0.5f) * 110f, (rnd.nextFloat() - 0.25f) * 70f);
					card(p, dir, GambitConfig.PICKUP_SPEED * (0.8 + 0.4 * rnd.nextDouble()), GambitConfig.PICKUP_DAMAGE, GambitCardEntity.HOMING,
							GambitConfig.PICKUP_LIFE, v, target);
				}
				if (at % 2 == 0) {
					Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.2f + 0.05f * at);
				}
			});
		}
		return true;
	}

	// ================================================================ Shift+Z: House of Cards

	private static boolean ring(ServerPlayer p) {
		if (!Gambit.spend(p, GambitConfig.RING_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.RING, 0);
		Gambit.startCooldown(p, GambitAbilityManager.RING, GambitConfig.RING_COOLDOWN);
		Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.0f);
		after(p, GambitConfig.RING_RELEASE, () -> ringBurst(p));
		return true;
	}

	/** v0.18.7 Shift+Z: the cards burst out flat all round him, in two rings a little apart in height. Public for the tests. */
	public static int ringBurst(ServerPlayer p) {
		Volley v = new Volley(GambitConfig.RING_MAX_PER_TARGET);
		Vec3 mid = p.position().add(0, 1.0, 0);
		for (int i = 0; i < GambitConfig.RING_CARDS; i++) {
			double a = i * Math.PI * 2 / GambitConfig.RING_CARDS;
			Vec3 dir = new Vec3(Math.cos(a), i % 2 == 0 ? 0.04 : -0.04, Math.sin(a)).normalize();
			boolean ace = Gambit.drawCard(p);
			p.serverLevel().addFreshEntity(new GambitCardEntity(p, mid.add(dir.scale(0.5)).add(0, i % 2 == 0 ? 0.25 : -0.25, 0), dir.scale(GambitConfig.RING_SPEED),
					GambitCardEntity.FLY, GambitConfig.RING_LIFE, ace ? aceFace(p.getRandom()) : plainFace(p.getRandom()), ace,
					GambitConfig.RING_DAMAGE * (ace ? GambitConfig.ACE_MULT : 1f), v, null));
		}
		burstFx(p.serverLevel(), mid, 1.6f, true);
		Gambit.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7f, 1.3f);
		Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.9f);
		Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.2f);
		return GambitConfig.RING_CARDS;
	}

	/** What the deck goes for: whatever he's looking at, then the threats ahead of him, nearest first. Public for the tests. */
	public static List<LivingEntity> pickupTargets(ServerPlayer p) {
		List<LivingEntity> out = new ArrayList<>();
		LivingEntity aimed = AbilityHelpers.raycastEntity(p, GambitConfig.PICKUP_RANGE);
		if (aimed != null && HeroTargets.canHarm(p, aimed)) {
			out.add(aimed);
		}
		List<LivingEntity> near = new ArrayList<>(AbilityHelpers.hostilesAround(p, p.getEyePosition(), GambitConfig.PICKUP_RANGE));
		near.removeIf(e -> e == aimed || e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) < 0.2 || !p.hasLineOfSight(e));
		near.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
		out.addAll(near.subList(0, Math.min(6, near.size())));
		return out;
	}

	// ================================================================ X: Cajun Vault

	/** {@code back}: v0.18.7 Shift+X, the Back Vault -- straight back from where he's looking, whichever way he's moving; the cards stay in front. */
	private static boolean vault(ServerPlayer p, boolean back) {
		if (p.isPassenger() || !Gambit.spend(p, GambitConfig.VAULT_COST)) {
			return false;
		}
		Run r = run(p);
		// the way he's already going, or straight ahead (back: straight back)
		Vec3 dir = back ? Vec3.directionFromRotation(0f, p.getYRot() + 180f) : r.motion.lengthSqr() > 0.05 * 0.05 ? r.motion : Vec3.directionFromRotation(0f, p.getYRot());
		Vec3 way = dir.normalize();
		int angle = Math.round(Mth.wrapDegrees((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG) - p.getYRot()));
		long now = Gambit.now(p);
		r.vaultUntil = now + GambitConfig.VAULT_SAFE;
		r.softUntil = now + GambitConfig.VAULT_NO_FALL;
		Gambit.play(p, GambitState.VAULT, angle);
		Gambit.startCooldown(p, GambitAbilityManager.VAULT, GambitConfig.VAULT_COOLDOWN);
		Gambit.sound(p, SoundEvents.BAMBOO_WOOD_PLACE, 1.0f, 0.8f);
		after(p, GambitConfig.VAULT_PLANT, () -> {
			AbilityHelpers.launchSelf(p, new Vec3(way.x * GambitConfig.VAULT_SPEED, GambitConfig.VAULT_LIFT, way.z * GambitConfig.VAULT_SPEED));
			Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.9f);
			Gambit.sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.5f);
			for (int i = 0; i < GambitConfig.MINE_CARDS; i++) {
				double a = (i + 0.5) * Math.PI * 2 / GambitConfig.MINE_CARDS;
				Vec3 vel = new Vec3(Math.cos(a) * 0.16, 0.02, Math.sin(a) * 0.16);
				boolean ace = Gambit.drawCard(p);
				p.serverLevel().addFreshEntity(new GambitCardEntity(p, p.position().add(0, 0.6, 0), vel, GambitCardEntity.MINE,
						GambitConfig.MINE_LIFE + i * 2, ace ? aceFace(p.getRandom()) : plainFace(p.getRandom()), ace,
						GambitConfig.MINE_DAMAGE * (ace ? GambitConfig.ACE_MULT : 1f), null, null));
			}
		});
		return true;
	}

	// ================================================================ V: Charge Object

	/** He'd throw this: it stacks (so never a tool, armour or a filled box) and isn't a treasure. Client-safe. */
	public static boolean chargeable(ItemStack stack) {
		return !stack.isEmpty() && stack.getMaxStackSize() > 1 && stack.getRarity().ordinal() < Rarity.RARE.ordinal() && !stack.is(Items.NETHER_STAR);
	}

	private static boolean object(ServerPlayer p, boolean block) {
		return !block && chargeable(p.getMainHandItem()) ? chargeItem(p) : chargeBlock(p);
	}

	private static boolean chargeItem(ServerPlayer p) {
		if (!Gambit.spend(p, GambitConfig.ITEM_COST)) {
			return false;
		}
		var item = p.getMainHandItem().getItem();
		Gambit.play(p, GambitState.CHARGE_ITEM, 0);
		Gambit.startCooldown(p, GambitAbilityManager.OBJECT, GambitConfig.ITEM_COOLDOWN);
		Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.5f);
		after(p, GambitConfig.ITEM_RELEASE, () -> {
			ItemStack held = p.getMainHandItem();
			if (!held.is(item) || !chargeable(held)) {
				return; // put away: nothing thrown, nothing lost
			}
			throwItem(p);
		});
		return true;
	}

	/** One of the held item leaves the stack and flies. Public for the tests. */
	public static ChargedItemEntity throwItem(ServerPlayer p) {
		ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
		ItemStack one = held.copyWithCount(1);
		held.consume(1, p);
		Vec3 from = handPos(p);
		Vec3 vel = p.getEyePosition().add(p.getLookAngle().scale(16)).subtract(from).normalize().scale(GambitConfig.ITEM_SPEED);
		ChargedItemEntity e = new ChargedItemEntity(p, from, vel, one);
		p.serverLevel().addFreshEntity(e);
		Gambit.sound(p, SoundEvents.SNOWBALL_THROW, 0.9f, 0.6f);
		return e;
	}

	private static boolean chargeBlock(ServerPlayer p) {
		BlockHitResult hit = AbilityHelpers.raycastBlock(p, GambitConfig.BLOCK_RANGE);
		if (hit.getType() == HitResult.Type.MISS) {
			Gambit.say(p, "message.projecthero.gambit.nothing_to_charge", ChatFormatting.GRAY);
			return false;
		}
		if (!ExplosionTerrain.canBreak(p, p.serverLevel(), hit.getBlockPos(), GambitConfig.BLOCK_MAX_HARDNESS)) {
			Gambit.say(p, "message.projecthero.gambit.no_hold", ChatFormatting.GRAY);
			return false;
		}
		if (!Gambit.spend(p, GambitConfig.BLOCK_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.CHARGE_BLOCK, 0);
		Gambit.startCooldown(p, GambitAbilityManager.OBJECT, GambitConfig.BLOCK_COOLDOWN);
		BlockPos pos = hit.getBlockPos();
		after(p, 4, () -> {
			p.serverLevel().addFreshEntity(new ChargedBlockEntity(p, pos));
			Gambit.sound(p.serverLevel(), Vec3.atCenterOf(pos), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.8f, 1.5f);
			AbilityHelpers.line(p.serverLevel(), Gambit.handPos(p), hit.getLocation(), Gambit.dust(Gambit.PINK, 0.8f), 3);
		});
		return true;
	}

	/** A charged block goes off: it breaks (and drops) where blocks may be broken, whole where they may not. Public for the tests. */
	public static void blockGoesOff(ServerPlayer p, BlockPos pos, BlockState was) {
		ServerLevel level = p.serverLevel();
		if (!level.isLoaded(pos) || level.getBlockState(pos) != was) {
			return;
		}
		Vec3 c = Vec3.atCenterOf(pos);
		if (AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
				&& ExplosionTerrain.canBreak(p, level, pos, GambitConfig.BLOCK_MAX_HARDNESS)) {
			QuirkFx.shards(level, c).block(was).size(2.2f).count(14).life(26).spawn();
			level.destroyBlock(pos, true, p);
		}
		blast(p, c, GambitConfig.BLOCK_RADIUS, GambitConfig.BLOCK_DAMAGE, null, 0.8);
		QuirkCamera.shakeAround(level, c, 14, 0.35f, 8);
	}

	// ================================================================ C: Royal Flush

	private static boolean royal(ServerPlayer p) {
		// v0.18.7 (user: "Dont lock any moves for master mold ... let him have access to all his abilities all the time"): no unlock any more
		if (!Gambit.spend(p, GambitConfig.ROYAL_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.ROYAL, 0);
		Gambit.startCooldown(p, GambitAbilityManager.ROYAL, GambitConfig.ROYAL_COOLDOWN);
		LivingEntity[] mark = new LivingEntity[1];
		for (int i = 0; i < 5; i++) {
			final int n = i;
			after(p, 4 + i * 3, () -> Gambit.sound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.9f, new float[] { 1.0f, 1.26f, 1.5f, 1.78f, 2.0f }[n]));
			after(p, GambitConfig.ROYAL_THROW[i], () -> {
				if (mark[0] == null || !HeroTargets.canHarm(p, mark[0])) {
					LivingEntity e = AbilityHelpers.raycastEntity(p, GambitConfig.ROYAL_RANGE);
					mark[0] = e != null && HeroTargets.canHarm(p, e) ? e : null;
				}
				royalCard(p, n, mark[0]);
			});
		}
		return true;
	}

	// ================================================================ Shift+C: Ace of Spades

	private static boolean ace(ServerPlayer p) {
		if (!Gambit.spend(p, GambitConfig.ACE_COST)) {
			return false;
		}
		Gambit.play(p, GambitState.ACE, 0);
		Gambit.startCooldown(p, GambitAbilityManager.ACE, GambitConfig.ACE_COOLDOWN);
		Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 0.7f);
		Gambit.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.6f);
		after(p, GambitConfig.ACE_THROW, () -> {
			LivingEntity e = AbilityHelpers.raycastEntity(p, GambitConfig.ROYAL_RANGE);
			aceCard(p, e != null && HeroTargets.canHarm(p, e) ? e : null);
		});
		return true;
	}

	/** v0.18.7 Shift+C: the Ace of Spades at {@code target} (light homing) or straight ahead. Never counted for Lucky Draw. Public for the tests. */
	public static GambitCardEntity aceCard(ServerPlayer p, LivingEntity target) {
		Vec3 from = handPos(p);
		Vec3 vel = p.getEyePosition().add(p.getLookAngle().scale(20)).subtract(from).normalize().scale(GambitConfig.ACE_SPEED);
		GambitCardEntity c = new GambitCardEntity(p, from, vel, GambitCardEntity.BIG, 40, 39, true, GambitConfig.ACE_DAMAGE, null, target);
		p.serverLevel().addFreshEntity(c);
		Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.9f);
		Gambit.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 0.8f);
		return c;
	}

	/** Card {@code n} (0 the Ten .. 4 the Ace) at {@code target}, or straight ahead. Never counted for Lucky Draw. Public for the tests. */
	public static GambitCardEntity royalCard(ServerPlayer p, int n, LivingEntity target) {
		Vec3 from = handPos(p);
		Vec3 vel = p.getEyePosition().add(p.getLookAngle().scale(20)).subtract(from).normalize().scale(GambitConfig.ROYAL_SPEED);
		GambitCardEntity c = new GambitCardEntity(p, from, vel, GambitCardEntity.ROYAL, 40, n == 4 ? 0 : 9 + n, n == 4, GambitConfig.ROYAL_DAMAGE[n], null, target);
		p.serverLevel().addFreshEntity(c);
		Gambit.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.2f + 0.1f * n);
		Gambit.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.5f, 1.2f + 0.1f * n);
		return c;
	}

	// ================================================================ shared

	/** Cards whirling out of him, for show. */
	static void flare(ServerPlayer p, int count, boolean royal) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / count * (royal ? 1 : 3);
			double up = royal ? 0.12 : 0.02 + 0.22 * i / count;
			Vec3 vel = new Vec3(Math.cos(a) * 0.36, up, Math.sin(a) * 0.36);
			int face = royal ? new int[] { 9, 10, 11, 12, 0 }[i % 5] : i % 52;
			p.serverLevel().addFreshEntity(new GambitCardEntity(p, p.position().add(0, 0.5 + 1.0 * i / count, 0), vel, GambitCardEntity.FLARE,
					24 + i % 10, face, royal, 0f, null, null));
		}
	}

	/** Everyone he may hurt within {@code radius} takes {@code damage}, half at the edge. */
	public static int blast(ServerPlayer p, Vec3 c, double radius, float damage, LivingEntity skip, double knockback) {
		ServerLevel level = p.serverLevel();
		burstFx(level, c, (float) radius * 0.85f, radius > 2.0);
		Gambit.sound(level, c, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0f, radius > 2.5 ? 0.7f : 1.1f);
		Gambit.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.35f + 0.12f * (float) radius, 1.6f);
		int n = 0;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, radius)) {
			if (e == skip) {
				continue;
			}
			float k = (float) (1.0 - (1.0 - GambitConfig.BLAST_EDGE) * Math.min(1.0, Math.sqrt(AbilityHelpers.distanceSqToBox(e, c)) / radius));
			if (cardHit(p, e, damage * k, null)) {
				n++;
				if (!Gambit.isBoss(e)) {
					AbilityHelpers.knockbackFrom(e, c, knockback);
				}
			}
		}
		return n;
	}

	/** A pop of kinetic energy. */
	public static void burstFx(ServerLevel level, Vec3 c, float size, boolean ring) {
		QuirkFx.blast(level, c).colours(Gambit.PINK, Gambit.PINK_DEEP).size(size).life(size > 1.5f ? 14 : 9).flags(QuirkFx.F_NO_RING | QuirkFx.F_NO_SMOKE | QuirkFx.F_NO_FIRE).spawn();
		if (ring) {
			QuirkFx.ring(level, c).colours(Gambit.PINK, Gambit.PINK_DEEP).size(size * 1.5f).thickness(0.35f).life(11).ground().spawn();
		}
		level.sendParticles(Gambit.dust(Gambit.PINK, 1.2f), c.x, c.y, c.z, 4 + (int) (size * 5), size * 0.3, size * 0.3, size * 0.3, 0);
		level.sendParticles(ParticleTypes.FIREWORK, c.x, c.y, c.z, 1 + (int) size, 0.05, 0.05, 0.05, 0.12);
	}
}
