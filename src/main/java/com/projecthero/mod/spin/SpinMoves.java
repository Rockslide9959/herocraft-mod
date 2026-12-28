package com.projecthero.mod.spin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.spin.data.SpinState;
import com.projecthero.mod.spin.entity.SteelBallEntity;
import com.projecthero.mod.spin.network.SpinFxPayload;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 the Spin: every Spin move ({@link SpinAbilityManager} routes the keys here), re-laid in the v0.17.7 revamp. Each press checks,
 * in order, the move's cooldown, the ball it needs, and the Spin it costs; a move that can't find what it needs (no one in reach) costs
 * nothing. The two rectangle holds (Golden Spin, Ball Breaker) run the Golden Rectangle: {@link #startCharge} on the press,
 * {@link #releaseCharge} on the release, a Perfect Spin when the release lands within {@link SpinConfig#PERFECT_WINDOW} ticks of the close.
 * The Spin Shield is a plain hold ({@link #startShield} / {@link #stopShield}).
 *
 * <p>Static state, all UUID-keyed, holding entities only while a move runs: {@link #STRIKES} (Ball Breaker's figure on its way),
 * {@link #WRECKS} (Wrecking Ball's studs round their target), {@link #STEPS} (a Spin Step's heading) and {@link #SHIELDS} (the shield's
 * ball). {@code ServerStateReset} clears them all through {@link #clearSessionState}.
 */
public final class SpinMoves {
	/** v0.18.3 Ball Breaker: the tiny figure is out of the ball on {@code target}; it explodes at game time {@code at} ({@code where} if the target is gone). */
	private record Strike(LivingEntity target, long at, float damage, Vec3 where) {
	}

	/** Wrecking Ball's studs round one target: they orbit from {@code start}, then {@code done} of them have landed. */
	private static final class Wreck {
		final LivingEntity target;
		final long start;
		int done;

		Wreck(LivingEntity target, long start) {
			this.target = target;
			this.start = start;
		}
	}

	private record Step(Vec3 dir, long until) {
	}

	private static final Map<UUID, Strike> STRIKES = new ConcurrentHashMap<>();
	private static final Map<UUID, Wreck> WRECKS = new ConcurrentHashMap<>();
	private static final Map<UUID, Step> STEPS = new ConcurrentHashMap<>();
	/** Spin Shield up: player -> the ball spinning in front of him. */
	private static final Map<UUID, Integer> SHIELDS = new ConcurrentHashMap<>();

	private SpinMoves() {
	}

	static void clearSessionState() {
		STRIKES.clear();
		lastBreakerHit = null; // v0.18.3: holds an entity
		WRECKS.clear();
		STEPS.clear();
		SHIELDS.clear();
	}

	static void forget(UUID id) {
		STRIKES.remove(id);
		WRECKS.remove(id);
		STEPS.remove(id);
		SHIELDS.remove(id);
	}

	// ---------------------------------------------------------------- shared checks

	/** Cooldown, balls, Spin. True if the move may go (nothing spent yet). */
	private static boolean ready(ServerPlayer p, String id) {
		int cd = SpinAbilityManager.cooldownRemaining(p, id);
		if (cd > 0) {
			Spin.say(p, "message.projecthero.spin.cooldown", ChatFormatting.GRAY, Component.translatable("projecthero.spin.ability." + id),
					(cd + 19) / 20);
			return false;
		}
		if (!SpinAbilityManager.ballsAllow(p, id)) {
			Spin.say(p, "message.projecthero.spin.need_ball", ChatFormatting.GRAY);
			return false;
		}
		if (!Spin.hasSpin(p, SpinAbilityManager.cost(id))) {
			Spin.say(p, "message.projecthero.spin.no_spin", ChatFormatting.GRAY);
			return false;
		}
		return true;
	}

	/** Pays for a move that went: Spin and cooldown. */
	private static void pay(ServerPlayer p, String id, float cost, int cooldown) {
		Spin.spendSpin(p, cost);
		if (cooldown > 0) {
			Spin.startCooldown(p, id, cooldown);
		}
	}

	private static void fx(ServerPlayer p, SpinFxPayload payload) {
		for (ServerPlayer viewer : PlayerLookup.tracking(p)) {
			if (viewer != p && ServerPlayNetworking.canSend(viewer, SpinFxPayload.TYPE)) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
		if (ServerPlayNetworking.canSend(p, SpinFxPayload.TYPE)) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	private static void fxSelf(ServerPlayer p, SpinFxPayload payload) {
		if (ServerPlayNetworking.canSend(p, SpinFxPayload.TYPE)) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	/** The first creature he may harm along his aim within {@code range}, walls in the way. */
	public static LivingEntity aimed(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getViewVector(1f).scale(range));
		BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getLocation();
		}
		AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, box,
				e -> e instanceof LivingEntity le && le.isAlive() && e.isPickable() && HeroTargets.canHarm(p, e), 0.3f);
		return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
	}

	/** His flat look (y = 0, unit); his yaw's heading when he looks straight up or down. */
	private static Vec3 flatLook(Player p) {
		Vec3 look = p.getViewVector(1f);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		if (flat.lengthSqr() < 1.0e-4) {
			float yaw = p.getYRot() * ((float) Math.PI / 180f);
			return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		}
		return flat.normalize();
	}

	// ---------------------------------------------------------------- the taps

	/** A tap move (everything but the holds). True if it went. */
	public static boolean use(ServerPlayer p, String id) {
		if (Spin.charging(p) != SpinState.CHARGE_NONE) {
			return false;
		}
		// R with no ball in the main hand: call back a ball that was dropped or left somewhere
		if (SpinAbilityManager.STEEL_BALL.equals(id) && Spin.readyBall(p) < 0 && p.getMainHandItem().isEmpty() && SpinBalls.recall(p)) {
			return true;
		}
		if (!ready(p, id)) {
			return false;
		}
		return switch (id) {
			case SpinAbilityManager.STEEL_BALL -> steelBall(p);
			case SpinAbilityManager.WRECKING_BALL -> wreckingBall(p);
			case SpinAbilityManager.SPIN_TOUCH -> spinTouch(p);
			case SpinAbilityManager.SPIN_QUAKE -> spinQuake(p);
			case SpinAbilityManager.SPIN_STEP -> spinStep(p);
			case SpinAbilityManager.VALKYRIE -> valkyrie(p);
			case SpinAbilityManager.SPIN_SCAN -> spinScan(p);
			case SpinAbilityManager.SPIN_HEAL -> spinHeal(p);
			case SpinAbilityManager.FACE_SPIN -> faceSpin(p);
			default -> false;
		};
	}

	/**
	 * R: one ball, 30 blocks out and back. The main-hand ball, or (user, 2026-11-12) the off-hand one when the main hand has none:
	 * it leaves the off hand and the catch puts it back there.
	 */
	static boolean steelBall(ServerPlayer p) {
		InteractionHand hand = InteractionHand.MAIN_HAND;
		int i = SpinBalls.inHand(p, hand);
		if (i < 0) {
			hand = InteractionHand.OFF_HAND;
			i = SpinBalls.inHand(p, hand);
		}
		if (i < 0) {
			return false;
		}
		throwBall(p, i, hand, SteelBallEntity.MODE_HIT);
		pay(p, SpinAbilityManager.STEEL_BALL, SpinConfig.BALL_COST, SpinConfig.BALL_COOLDOWN);
		return true;
	}

	/** The plain throw of ball {@code i} from {@code hand} (no payment): curving after the look, back to the same hand. */
	private static void throwBall(ServerPlayer p, int i, InteractionHand hand, byte mode) {
		Vec3 look = p.getViewVector(1f);
		SteelBallEntity.launch(p, i, hand, mode, look.scale(SpinConfig.BALL_SPEED), p.getEyePosition().add(look.scale(SpinConfig.BALL_RANGE)),
				false, SpinConfig.BALL_RANGE, false);
		Spin.sound(p, SpinSounds.BALL_THROW, 0.7f, 1.0f);
		p.swing(hand, true);
	}

	/**
	 * Shift+R: Wrecking Ball. The main-hand ball is thrown like R; where it lands ({@link #startWreck}), its studs pop off, orbit the
	 * target and then pelt its left side, which it loses for a few seconds.
	 */
	static boolean wreckingBall(ServerPlayer p) {
		int i = Spin.readyBall(p);
		if (i < 0) {
			return false;
		}
		throwBall(p, i, InteractionHand.MAIN_HAND, SteelBallEntity.MODE_WRECK);
		pay(p, SpinAbilityManager.WRECKING_BALL, SpinConfig.WRECK_COST, SpinConfig.WRECK_COOLDOWN);
		return true;
	}

	/** The Wrecking Ball landed on {@code t} (its own hit dealt by the ball): the studs pop off and start orbiting. */
	public static void startWreck(ServerPlayer p, LivingEntity t) {
		WRECKS.put(p.getUUID(), new Wreck(t, Spin.now(p)));
		fx(p, new SpinFxPayload(SpinFxPayload.WRECK, t.getId(), t.position(), Vec3.ZERO, SpinConfig.WRECK_ORBIT_TICKS, false,
				new int[] { SpinConfig.WRECK_STUDS, SpinConfig.WRECK_PELT_GAP }));
		p.level().playSound(null, t.getX(), t.getY() + 1, t.getZ(), SpinSounds.BALL_HIT, SoundSource.PLAYERS, 0.7f, 1.6f);
	}

	/** For the tests: studs that landed in the last Wrecking Ball volley. */
	public static int lastWreckStuds;

	/** Wrecking Ball's volley is running on someone (for the tests). */
	public static boolean wreckPending(ServerPlayer p) {
		return WRECKS.containsKey(p.getUUID());
	}

	private static void wreckTick(ServerPlayer p, long now) {
		Wreck w = WRECKS.get(p.getUUID());
		if (w == null) {
			return;
		}
		LivingEntity t = w.target;
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level()) {
			WRECKS.remove(p.getUUID());
			return;
		}
		long age = now - w.start;
		while (w.done < SpinConfig.WRECK_STUDS && age >= SpinConfig.WRECK_ORBIT_TICKS + (long) w.done * SpinConfig.WRECK_PELT_GAP) {
			if (w.done == 0) {
				lastWreckStuds = 0;
			}
			w.done++;
			if (Spin.hit(p, t, SpinConfig.WRECK_STUD_DAMAGE, false)) {
				lastWreckStuds++;
			}
			if (w.done == 1 && t.isAlive()) {
				SpinMarks.wreck(t, SpinConfig.WRECK_DISORIENT_TICKS);
			}
			// the stud strikes the left flank
			float yaw = t.getYRot() * ((float) Math.PI / 180f);
			Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
			Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0).add(left.scale(t.getBbWidth() * 0.5 + 0.1));
			((ServerLevel) p.level()).sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 4, 0.08, 0.15, 0.08, 0.15);
			p.level().playSound(null, c.x, c.y, c.z, SpinSounds.BALL_HIT, SoundSource.PLAYERS, 0.35f, 1.8f + 0.05f * w.done);
			if (!t.isAlive()) {
				break;
			}
		}
		if (w.done >= SpinConfig.WRECK_STUDS || !t.isAlive()) {
			WRECKS.remove(p.getUUID());
		}
	}

	/**
	 * G: Spin Touch. The spinning ball pressed to the target twists its muscles: hit, slowed (Slowness III, 3 s), and a mob drops what it
	 * holds. A player is only slowed, never made to drop his items.
	 */
	static boolean spinTouch(ServerPlayer p) {
		LivingEntity t = aimed(p, SpinConfig.TOUCH_REACH);
		if (t == null) {
			Spin.say(p, "message.projecthero.spin.no_target", ChatFormatting.GRAY);
			return false;
		}
		Spin.hit(p, t, SpinConfig.TOUCH_DAMAGE, false);
		t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SpinConfig.TOUCH_SLOW_TICKS, SpinConfig.TOUCH_SLOW_AMP), p);
		if (t instanceof Mob mob && !(t instanceof Player)) {
			ItemStack held = mob.getMainHandItem();
			if (!held.isEmpty()) {
				mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				ItemEntity drop = mob.spawnAtLocation(held, t.getBbHeight() * 0.6f);
				if (drop != null) {
					drop.setPickUpDelay(SpinConfig.TOUCH_DROP_PICKUP_DELAY);
				}
			}
		}
		Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
		((ServerLevel) p.level()).sendParticles(Spin.dust(Spin.GOLD, 1.0f), c.x, c.y, c.z, 14, 0.3, 0.4, 0.3, 0.0);
		p.level().playSound(null, t.getX(), t.getY() + 1, t.getZ(), SpinSounds.BODY_SPIN, SoundSource.PLAYERS, 0.7f, 1.2f);
		pay(p, SpinAbilityManager.SPIN_TOUCH, SpinConfig.TOUCH_COST, SpinConfig.TOUCH_COOLDOWN);
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/** Shift+G: Spin Quake. The ball spins the ground in a cone ahead: everything in it is hit, thrown up and spun. */
	static boolean spinQuake(ServerPlayer p) {
		int i = Spin.readyBall(p);
		if (i < 0) {
			return false;
		}
		Spin.takeBusy(p, i, SpinConfig.QUAKE_BALL_TICKS, InteractionHand.MAIN_HAND);
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position();
		Vec3 dir = flatLook(p);
		double r = SpinConfig.QUAKE_RANGE;
		int hits = 0;
		for (LivingEntity t : HeroTargets.harmable(level, p, p.getBoundingBox().inflate(r, 3.0, r))) {
			if (!inCone(c, dir, t.position())) {
				continue;
			}
			if (Spin.hit(p, t, SpinConfig.QUAKE_DAMAGE, false)) {
				hits++;
			}
			if (t.isAlive()) {
				t.setDeltaMovement(dir.x * 0.25, SpinConfig.QUAKE_LAUNCH, dir.z * 0.25);
				t.hurtMarked = true;
				SpinMarks.spin(t, SpinConfig.QUAKE_SPIN_TICKS);
			}
		}
		lastQuakeHits = hits;
		// block dust thrown up along the cone
		for (double d = 1.0; d <= r; d += 1.0) {
			double half = d * Math.tan(Math.toRadians(SpinConfig.QUAKE_CONE_DEG));
			Vec3 at = c.add(dir.scale(d));
			BlockState floor = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
			if (!floor.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.1, at.z, (int) (6 + half * 4), half * 0.5, 0.1,
						half * 0.5, 0.2);
			}
		}
		fx(p, new SpinFxPayload(SpinFxPayload.QUAKE, -1, c, dir, 12, false, new int[0])); // the spinning shock arcs racing out
		level.playSound(null, c.x, c.y, c.z, SpinSounds.QUAKE, SoundSource.PLAYERS, 0.9f, 1.0f);
		pay(p, SpinAbilityManager.SPIN_QUAKE, SpinConfig.QUAKE_COST, SpinConfig.QUAKE_COOLDOWN);
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/** Is {@code at} inside Spin Quake's cone from {@code from} along {@code dir}? Pure; public for the tests. */
	public static boolean inCone(Vec3 from, Vec3 dir, Vec3 at) {
		Vec3 to = at.subtract(from).multiply(1, 0, 1);
		double d = to.length();
		if (d > SpinConfig.QUAKE_RANGE || Math.abs(at.y - from.y) > 3.0) {
			return false;
		}
		if (d < 1.0) {
			return true; // right at his feet
		}
		return to.scale(1.0 / d).dot(dir) >= Math.cos(Math.toRadians(SpinConfig.QUAKE_CONE_DEG));
	}

	/** For the tests: creatures the last Spin Quake hit. */
	public static int lastQuakeHits;

	/** X: Spin Step. The Spin in his legs: a fast, low skating dash along his flat look. On a horse, the horse skates. */
	static boolean spinStep(ServerPlayer p) {
		Vec3 dir = flatLook(p);
		long now = Spin.now(p);
		STEPS.put(p.getUUID(), new Step(dir, now + SpinConfig.STEP_TICKS));
		SpinState n = Spin.state(p).copy();
		n.leapUntil = now + SpinConfig.STEP_SAFE_TICKS;
		Spin.save(p, n);
		stepPush(p, dir);
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.3, 0.05, 0.3, 0.02);
		Spin.sound(p, SpinSounds.LEAP, 0.8f, 1.2f);
		pay(p, SpinAbilityManager.SPIN_STEP, SpinConfig.STEP_COST, SpinConfig.STEP_COOLDOWN);
		return true;
	}

	/** One tick of a Spin Step: along the ground at {@link SpinConfig#STEP_SPEED}, never lifting (it may drop off a ledge). */
	private static void stepPush(ServerPlayer p, Vec3 dir) {
		Entity mover = p.getVehicle() != null ? p.getVehicle() : p;
		Vec3 v = mover.getDeltaMovement();
		double y = mover.onGround() ? 0.0 : Math.min(v.y, 0.0);
		mover.setDeltaMovement(dir.x * SpinConfig.STEP_SPEED, y, dir.z * SpinConfig.STEP_SPEED);
		mover.hurtMarked = true;
		mover.resetFallDistance();
		ServerLevel level = (ServerLevel) p.level();
		double a = p.tickCount * 1.3;
		level.sendParticles(Spin.dust(Spin.GOLD, 0.9f), mover.getX() + Math.cos(a) * 0.35, mover.getY() + 0.1, mover.getZ() + Math.sin(a) * 0.35, 2,
				0.05, 0.02, 0.05, 0.0);
	}

	/** A Spin Step is running (for the tests and the HUD's leg pose). */
	public static boolean stepping(ServerPlayer p) {
		return STEPS.containsKey(p.getUUID());
	}

	/** Shift+X: whistle for Valkyrie. */
	static boolean valkyrie(ServerPlayer p) {
		if (!SpinValkyrie.whistle(p)) {
			return false;
		}
		Spin.startCooldown(p, SpinAbilityManager.VALKYRIE, SpinConfig.VALKYRIE_WHISTLE_COOLDOWN);
		return true;
	}

	/** V: Spin Scan. A ball spins on the ground; mobs within 40 blocks glow through walls for him for a few seconds. */
	static boolean spinScan(ServerPlayer p) {
		int i = Spin.readyBall(p);
		if (i < 0) {
			return false;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getViewVector(1f).scale(5.0));
		BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 spot = block.getType() != HitResult.Type.MISS ? block.getLocation() : p.position().add(p.getViewVector(1f).multiply(2, 0, 2));
		BlockHitResult down = p.level().clip(new ClipContext(spot.add(0, 0.5, 0), spot.add(0, -6, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, p));
		if (down.getType() != HitResult.Type.MISS) {
			spot = down.getLocation();
		}
		Spin.takeBusy(p, i, SpinConfig.SCAN_BALL_TICKS, InteractionHand.MAIN_HAND);
		List<Mob> found = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SpinConfig.SCAN_RADIUS),
				e -> e.isAlive() && e.distanceToSqr(p) <= SpinConfig.SCAN_RADIUS * SpinConfig.SCAN_RADIUS);
		int[] ids = new int[found.size()];
		for (int k = 0; k < ids.length; k++) {
			ids[k] = found.get(k).getId();
		}
		fx(p, SpinFxPayload.at(SpinFxPayload.SCAN_BALL, spot, SpinConfig.SCAN_BALL_TICKS));
		fxSelf(p, new SpinFxPayload(SpinFxPayload.SCAN_GLOW, -1, spot, Vec3.ZERO, SpinConfig.SCAN_GLOW_TICKS, false, ids));
		p.level().playSound(null, spot.x, spot.y, spot.z, SpinSounds.SCAN, SoundSource.PLAYERS, 0.7f, 1.0f);
		p.displayClientMessage(Component.translatable("message.projecthero.spin.scan", found.size()).withStyle(ChatFormatting.GOLD), true);
		pay(p, SpinAbilityManager.SPIN_SCAN, SpinConfig.SCAN_COST, SpinConfig.SCAN_COOLDOWN);
		lastScan = found.size();
		lastScanIds = ids;
		return true;
	}

	/** For the tests: how many mobs the last Spin Scan found, and their entity ids. */
	public static int lastScan;
	public static int[] lastScanIds = new int[0];

	/** Shift+V: Spin Heal. 6 hearts over 3 s and poison / slowness cleared -- on himself, or on the player he's looking at. */
	static boolean spinHeal(ServerPlayer p) {
		LivingEntity who = healTarget(p);
		SpinMarks.heal(who, SpinConfig.HEAL_TOTAL / SpinConfig.HEAL_TICKS, SpinConfig.HEAL_TICKS);
		who.removeEffect(MobEffects.POISON);
		who.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		Vec3 c = who.position().add(0, who.getBbHeight() * 0.5, 0);
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(Spin.dust(Spin.GREEN, 1.0f), c.x, c.y, c.z, 20, 0.35, 0.5, 0.35, 0.0);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, 8, 0.4, 0.5, 0.4, 0.0);
		level.playSound(null, c.x, c.y, c.z, SpinSounds.HEAL, SoundSource.PLAYERS, 0.7f, 1.0f);
		if (who != p && who instanceof ServerPlayer mate) {
			mate.displayClientMessage(Component.translatable("message.projecthero.spin.healed_by", p.getDisplayName()).withStyle(ChatFormatting.GREEN),
					true);
			p.displayClientMessage(Component.translatable("message.projecthero.spin.heal_mate", mate.getDisplayName()).withStyle(ChatFormatting.GREEN),
					true);
		}
		pay(p, SpinAbilityManager.SPIN_HEAL, SpinConfig.HEAL_COST, SpinConfig.HEAL_COOLDOWN);
		return true;
	}

	/** The player he's looking at within 16 blocks, else himself. */
	public static LivingEntity healTarget(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getViewVector(1f).scale(SpinConfig.HEAL_AIM_RANGE));
		BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getLocation();
		}
		AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, box,
				e -> e instanceof Player other && other != p && other.isAlive() && !other.isSpectator(), 0.5f);
		return hit != null && hit.getEntity() instanceof LivingEntity le ? le : p;
	}

	/** Shift+C: Face Spin, a 20 s disguise. */
	static boolean faceSpin(ServerPlayer p) {
		SpinState n = Spin.state(p).copy();
		n.disguiseUntil = Spin.now(p) + SpinConfig.FACE_TICKS;
		Spin.save(p, n);
		SpinDisguise.start(p);
		Vec3 c = p.getEyePosition();
		((ServerLevel) p.level()).sendParticles(Spin.dust(Spin.GOLD, 0.8f), c.x, c.y, c.z, 16, 0.25, 0.25, 0.25, 0.0);
		Spin.sound(p, SpinSounds.BODY_SPIN, 0.6f, 1.4f);
		p.displayClientMessage(Component.translatable("message.projecthero.spin.disguised").withStyle(ChatFormatting.GOLD), true);
		pay(p, SpinAbilityManager.FACE_SPIN, SpinConfig.FACE_COST, SpinConfig.FACE_COOLDOWN);
		return true;
	}

	// ---------------------------------------------------------------- hold C: the Spin Shield

	/** C went down: the main-hand ball spins in front of him while the key is held. True if it went up. */
	public static boolean startShield(ServerPlayer p) {
		if (Spin.charging(p) != SpinState.CHARGE_NONE || SHIELDS.containsKey(p.getUUID()) || !ready(p, SpinAbilityManager.SPIN_SHIELD)) {
			return false;
		}
		int i = Spin.readyBall(p);
		if (i < 0) {
			return false;
		}
		Spin.takeBusy(p, i, SpinConfig.SHIELD_MAX_TICKS, InteractionHand.MAIN_HAND);
		SpinState n = Spin.state(p).copy();
		n.shieldUntil = Spin.now(p) + SpinConfig.SHIELD_MAX_TICKS;
		Spin.save(p, n);
		SHIELDS.put(p.getUUID(), i);
		Spin.spendSpin(p, SpinConfig.SHIELD_COST);
		Spin.sound(p, SpinSounds.BALL_THROW, 0.7f, 1.3f);
		return true;
	}

	/** C came up (or the bar ran dry, or time ran out): the ball drops back into his hand. */
	public static void stopShield(ServerPlayer p) {
		Integer i = SHIELDS.remove(p.getUUID());
		if (i == null) {
			return;
		}
		SpinState n = Spin.state(p).copy();
		n.shieldUntil = 0L;
		n.setBusy(i, Spin.now(p)); // SpinBalls gives the owed ball back next tick
		Spin.save(p, n);
		Spin.startCooldown(p, SpinAbilityManager.SPIN_SHIELD, SpinConfig.SHIELD_COOLDOWN);
	}

	/** The Spin Shield is up (for the tests). */
	public static boolean shieldUp(ServerPlayer p) {
		return SHIELDS.containsKey(p.getUUID());
	}

	/** Where the shield ball spins: a little in front of his chest. Client-safe. */
	public static Vec3 shieldCentre(Player p, float partial) {
		Vec3 look = p.getViewVector(partial);
		return p.getEyePosition(partial).add(0, -0.4, 0).add(look.scale(SpinConfig.SHIELD_BALL_FORWARD));
	}

	/** Projectiles heading in from the front are knocked back the way he faces (and become his). */
	private static void shieldTick(ServerPlayer p) {
		Vec3 c = p.getEyePosition().add(0, -0.4, 0);
		Vec3 face = flatLook(p);
		Vec3 look = p.getViewVector(1f);
		AABB box = new AABB(c, c).inflate(SpinConfig.SHIELD_DEFLECT_RADIUS);
		for (Projectile proj : p.level().getEntitiesOfClass(Projectile.class, box, e -> !(e instanceof SteelBallEntity) && e.getOwner() != p)) {
			Vec3 v = proj.getDeltaMovement();
			Vec3 toMe = c.subtract(proj.position());
			if (v.lengthSqr() < 1.0e-4 || v.dot(toMe) <= 0 || proj.position().distanceToSqr(c) > SpinConfig.SHIELD_DEFLECT_RADIUS
					* SpinConfig.SHIELD_DEFLECT_RADIUS) {
				continue; // already going away, or outside the reach
			}
			Vec3 flatTo = proj.position().subtract(c).multiply(1, 0, 1);
			if (flatTo.lengthSqr() > 1.0e-4 && flatTo.normalize().dot(face) <= SpinConfig.SHIELD_FRONT_DOT) {
				continue; // behind him: the ball only guards the front
			}
			proj.setDeltaMovement(look.scale(Math.max(SpinConfig.SHIELD_DEFLECT_SPEED, v.length())));
			proj.setOwner(p);
			proj.hurtMarked = true;
			((ServerLevel) p.level()).sendParticles(ParticleTypes.CRIT, proj.getX(), proj.getY(), proj.getZ(), 5, 0.1, 0.1, 0.1, 0.2);
			p.level().playSound(null, proj.getX(), proj.getY(), proj.getZ(), SpinSounds.BALL_HIT, SoundSource.PLAYERS, 0.5f, 1.4f);
			deflected++;
		}
	}

	/** For the tests: projectiles turned away by Spin Shields so far. */
	public static int deflected;

	// ---------------------------------------------------------------- the holds (the Golden Rectangle)

	/** Z / Shift+Z went down. True if the rectangle started. Ball Breaker only starts with a FULL Spin bar. */
	public static boolean startCharge(ServerPlayer p, String id) {
		if (Spin.charging(p) != SpinState.CHARGE_NONE || SHIELDS.containsKey(p.getUUID())) {
			return false;
		}
		boolean breaker = SpinAbilityManager.BALL_BREAKER.equals(id);
		if (breaker && !Spin.riding(p)) { // v0.18.3 (user): the ultimate only works on horseback; on foot nothing is spent
			lastRefusal = "not riding";
			Spin.say(p, "message.projecthero.spin.breaker_horse", ChatFormatting.GRAY);
			return false;
		}
		if (breaker && SpinAbilityManager.cooldownRemaining(p, id) <= 0 && !p.getAbilities().instabuild
				&& Spin.state(p).spin + 1.0e-3f < SpinConfig.SPIN_MAX) {
			lastRefusal = "bar not full";
			Spin.say(p, "message.projecthero.spin.breaker_full", ChatFormatting.GRAY);
			return false;
		}
		if (!ready(p, id)) {
			return false;
		}
		SpinState n = Spin.state(p).copy();
		n.chargeStart = Spin.now(p);
		n.chargeMove = breaker ? SpinState.CHARGE_BREAKER : SpinState.CHARGE_GOLDEN;
		n.chargeTicks = breaker ? Spin.chargeTicksFor(p) : Spin.goldenChargeTicks(p);
		Spin.save(p, n);
		return true;
	}

	/** The key came up: fire (Perfect if it lined up). True if a move went. */
	public static boolean releaseCharge(ServerPlayer p, String id) {
		SpinState s = Spin.state(p);
		if (s.chargeStart <= 0L) {
			return false;
		}
		int elapsed = (int) Math.max(0L, Spin.now(p) - s.chargeStart);
		int target = s.chargeTicks > 0 ? s.chargeTicks : Spin.chargeTicksFor(p);
		int move = s.chargeMove;
		SpinState n = s.copy();
		n.chargeStart = 0L;
		n.chargeMove = SpinState.CHARGE_NONE;
		Spin.save(p, n);
		if (move == SpinState.CHARGE_BREAKER) {
			// v0.18.3: Ball Breaker's rectangle is only the wind-up -- no Perfect bonus, no Perfect flash, the streak untouched
			return ballBreaker(p);
		}
		boolean perfect = Spin.isPerfect(elapsed, target);
		fxSelf(p, new SpinFxPayload(SpinFxPayload.PERFECT, -1, Vec3.ZERO, Vec3.ZERO, 0, perfect, new int[0]));
		boolean went = goldenSpin(p, perfect);
		streak(p, perfect, went);
		return went;
	}

	/**
	 * The Perfect streak (v0.17.7 passive): a Perfect release that went adds one (and refunds {@link SpinConfig#STREAK_REFUND} Spin), so the
	 * next Golden Spin's rectangle closes faster; any missed release resets it.
	 */
	private static void streak(ServerPlayer p, boolean perfect, boolean went) {
		SpinState s = Spin.state(p);
		if (!perfect) {
			if (s.perfectStreak != 0) {
				SpinState n = s.copy();
				n.perfectStreak = 0;
				Spin.save(p, n);
			}
			return;
		}
		if (!went) {
			return;
		}
		SpinState n = s.copy();
		n.perfectStreak = Math.min(99, s.perfectStreak + 1);
		n.spin = Math.min(SpinConfig.SPIN_MAX, s.spin + SpinConfig.STREAK_REFUND);
		Spin.save(p, n);
		if (n.perfectStreak > 1) {
			p.displayClientMessage(Component.translatable("message.projecthero.spin.streak", n.perfectStreak).withStyle(ChatFormatting.GOLD), true);
		}
	}

	/**
	 * Z released. A Perfect Spin: 24 through armour to everything on a 40-block line, walls or not. Not Perfect (user, 2026-11-12): the
	 * ball just goes as a plain Steel Ball throw, paid like R (R's Spin, R's cooldown, no Golden Spin cooldown).
	 */
	static boolean goldenSpin(ServerPlayer p, boolean perfect) {
		int i = Spin.readyBall(p);
		if (!perfect) {
			if (i < 0 || !Spin.hasSpin(p, SpinConfig.BALL_COST)) {
				Spin.say(p, i < 0 ? "message.projecthero.spin.need_ball" : "message.projecthero.spin.no_spin", ChatFormatting.GRAY);
				return false;
			}
			throwBall(p, i, InteractionHand.MAIN_HAND, SteelBallEntity.MODE_HIT);
			pay(p, SpinAbilityManager.STEEL_BALL, SpinConfig.BALL_COST, SpinConfig.BALL_COOLDOWN);
			lastGoldenHits = 0;
			return true;
		}
		if (i < 0 || !Spin.hasSpin(p, SpinConfig.GOLDEN_COST)) {
			Spin.say(p, i < 0 ? "message.projecthero.spin.need_ball" : "message.projecthero.spin.no_spin", ChatFormatting.GRAY);
			return false;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getViewVector(1f);
		Vec3 end = eye.add(look.scale(SpinConfig.GOLDEN_RANGE));
		AABB sweep = new AABB(eye, end).inflate(SpinConfig.GOLDEN_WIDTH + 1.0);
		List<LivingEntity> line = new ArrayList<>();
		for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, sweep, e -> e != p && HeroTargets.canHarm(p, e))) {
			if (t.getBoundingBox().inflate(SpinConfig.GOLDEN_WIDTH).clip(eye, end).isPresent() || t.getBoundingBox().contains(eye)) {
				line.add(t);
			}
		}
		for (LivingEntity t : line) {
			if (Spin.hit(p, t, SpinConfig.GOLDEN_PERFECT_DAMAGE, true)) {
				SpinMarks.spin(t, SpinConfig.SPIN_TICKS);
			}
		}
		SteelBallEntity golden = SteelBallEntity.launch(p, i, SteelBallEntity.MODE_PIERCE, look.scale(SpinConfig.BALL_SPEED * 1.8), end, false,
				SpinConfig.GOLDEN_RANGE, true);
		if (golden != null) {
			for (LivingEntity t : line) {
				golden.alreadyStruck(t); // the line took its damage already: the ball coming back down it passes them by
			}
		}
		fx(p, new SpinFxPayload(SpinFxPayload.GOLDEN_LINE, -1, Spin.handPos(p), end, 10, true, new int[0])); // fades over 0.5 s
		Spin.sound(p, SpinSounds.GOLDEN_RELEASE, 1.0f, 1.25f);
		p.displayClientMessage(Component.translatable("message.projecthero.spin.perfect").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
		pay(p, SpinAbilityManager.GOLDEN_SPIN, SpinConfig.GOLDEN_COST, SpinConfig.GOLDEN_COOLDOWN);
		lastGoldenHits = line.size();
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/** For the tests: how many creatures the last Golden Spin's line held. */
	public static int lastGoldenHits;

	/** For the tests: why the last Ball Breaker failed. */
	public static String lastRefusal = "";

	/**
	 * Shift+Z released: the ULTIMATE (v0.18.3 rework). It needed a full bar to start and takes all of it, with the 3 min cooldown, the moment
	 * the ball leaves his hand: the Steel Ball goes out as a real golden projectile, curving after his look like R. If it hits a creature,
	 * {@link #breakerLanded}; if it misses, it just comes home ({@link #breakerMissed}) and the bar and cooldown stay spent.
	 */
	static boolean ballBreaker(ServerPlayer p) {
		if (!Spin.riding(p)) { // got off during the wind-up: refused, nothing spent (a ball already thrown still resolves)
			lastRefusal = "not riding";
			Spin.say(p, "message.projecthero.spin.breaker_horse", ChatFormatting.GRAY);
			return false;
		}
		int i = Spin.readyBall(p);
		if (i < 0 || !Spin.hasSpin(p, SpinConfig.BREAKER_COST)) {
			lastRefusal = "ball " + i + " spin " + Spin.state(p).spin;
			Spin.say(p, i < 0 ? "message.projecthero.spin.need_ball" : "message.projecthero.spin.no_spin", ChatFormatting.GRAY);
			return false;
		}
		lastRefusal = "";
		lastBreakerHit = null;
		Vec3 look = p.getViewVector(1f);
		SteelBallEntity.launch(p, i, InteractionHand.MAIN_HAND, SteelBallEntity.MODE_BREAKER, look.scale(SpinConfig.BREAKER_BALL_SPEED),
				p.getEyePosition().add(look.scale(SpinConfig.BREAKER_RANGE)), false, SpinConfig.BREAKER_RANGE, true);
		Spin.sound(p, SpinSounds.GOLDEN_RELEASE, 1.0f, 0.8f);
		Spin.sound(p, SpinSounds.BALL_THROW, 0.9f, 0.8f);
		p.displayClientMessage(Component.translatable("message.projecthero.spin.ball_breaker").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				true);
		pay(p, SpinAbilityManager.BALL_BREAKER, SpinConfig.BREAKER_COST, SpinConfig.BREAKER_COOLDOWN);
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/**
	 * v0.18.3: the Ball Breaker ball hit {@code t} at {@code at}. The tiny Ball Breaker (the size of the ball) bursts out of it there, spins and
	 * strikes; {@link SpinConfig#BREAKER_STRIKE_DELAY} ticks later it explodes in energy for {@link SpinConfig#BREAKER_DAMAGE} to {@code t} alone.
	 */
	public static void breakerLanded(ServerPlayer p, LivingEntity t, Vec3 at) {
		lastBreakerHit = t;
		STRIKES.put(p.getUUID(), new Strike(t, Spin.now(p) + SpinConfig.BREAKER_STRIKE_DELAY, SpinConfig.BREAKER_DAMAGE, at));
		fx(p, new SpinFxPayload(SpinFxPayload.BREAKER, t.getId(), p.position(), at, SpinConfig.BREAKER_STRIKE_DELAY, false, new int[0]));
		p.level().playSound(null, at.x, at.y, at.z, SpinSounds.BALL_BREAKER, SoundSource.PLAYERS, 1.0f, 1.4f);
		if (p.level() instanceof ServerLevel level) {
			level.sendParticles(Spin.dust(Spin.GOLD, 1.0f), at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.0);
		}
	}

	/** v0.18.3: the Ball Breaker ball turned back without hitting anyone. */
	public static void breakerMissed(ServerPlayer p) {
		lastBreakerHit = null;
		Spin.say(p, "message.projecthero.spin.breaker_missed", ChatFormatting.GRAY);
	}

	/** For the tests: who the last Ball Breaker ball hit (null: not yet, or a miss). */
	public static LivingEntity lastBreakerHit;

	/** Ball Breaker's tiny figure is out and about to explode (for the tests). */
	public static boolean strikePending(ServerPlayer p) {
		return STRIKES.containsKey(p.getUUID());
	}

	/** The explosion: {@link SpinConfig#BREAKER_DAMAGE} through armour to the one target (no splash), and the burst of energy round it. */
	private static void breakerExplode(ServerPlayer p, Strike strike) {
		LivingEntity t = strike.target;
		boolean there = t.isAlive() && !t.isRemoved() && t.level() == p.level();
		Vec3 c = there ? t.position().add(0, t.getBbHeight() * 0.55, 0) : strike.where;
		if (there) {
			Spin.hitFlat(p, t, strike.damage, true);
			p.displayClientMessage(Component.translatable("message.projecthero.spin.breaker_exploded", Math.round(strike.damage))
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
		}
		if (!(p.level() instanceof ServerLevel level)) {
			return;
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 2, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 5, 0.7, 0.5, 0.7, 0);
		level.sendParticles(Spin.dust(Spin.GOLD, 2.0f), c.x, c.y, c.z, 60, 1.1, 0.9, 1.1, 0.0);
		level.sendParticles(Spin.dust(BREAKER_LIME, 2.0f), c.x, c.y, c.z, 45, 1.0, 0.8, 1.0, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.1, 0.1, 0.1, 0.4);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.8, 0.8, 0.8, 0.6);
		level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.1f);
		level.playSound(null, c.x, c.y, c.z, SpinSounds.BALL_BREAKER, SoundSource.PLAYERS, 1.2f, 0.7f);
	}

	/** Ball Breaker's lime (the figure's body colour), for the explosion's sparks. */
	private static final int BREAKER_LIME = 0x8CFF3A;

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p) {
		SpinState s = Spin.state(p);
		long now = Spin.now(p);
		// a hold held too long goes on its own (never Perfect); losing the ball cancels it
		if (s.chargeStart > 0L) {
			int target = s.chargeTicks > 0 ? s.chargeTicks : Spin.chargeTicksFor(p);
			if (Spin.readyBall(p) < 0) { // the ball left his main hand
				SpinState n = s.copy();
				n.chargeStart = 0L;
				n.chargeMove = SpinState.CHARGE_NONE;
				Spin.save(p, n);
			} else if (now - s.chargeStart > target + SpinConfig.CHARGE_OVERHOLD) {
				releaseCharge(p, s.chargeMove == SpinState.CHARGE_BREAKER ? SpinAbilityManager.BALL_BREAKER : SpinAbilityManager.GOLDEN_SPIN);
			}
		}
		// Ball Breaker explodes
		Strike strike = STRIKES.get(p.getUUID());
		if (strike != null && now >= strike.at) {
			STRIKES.remove(p.getUUID());
			breakerExplode(p, strike);
		}
		wreckTick(p, now);
		// Spin Step
		Step step = STEPS.get(p.getUUID());
		if (step != null) {
			if (now >= step.until || !p.isAlive()) {
				STEPS.remove(p.getUUID());
			} else {
				stepPush(p, step.dir);
			}
		}
		// Spin Shield (held)
		if (SHIELDS.containsKey(p.getUUID())) {
			if (!p.isAlive() || s.shieldUntil <= now || (!p.getAbilities().instabuild && s.spin < SpinConfig.SHIELD_DRAIN_PER_TICK)) {
				stopShield(p);
			} else {
				if (!p.getAbilities().instabuild) {
					s.spin = Math.max(0f, s.spin - SpinConfig.SHIELD_DRAIN_PER_TICK); // in place, like the regen (re-sent every few ticks)
				}
				shieldTick(p);
			}
		} else if (s.shieldUntil > 0L) {
			SpinState n = s.copy();
			n.shieldUntil = 0L;
			Spin.save(p, n);
		}
	}

	/** Every ball he has out comes home at once (revoke, death, a new world). */
	static void recallBalls(ServerPlayer p) {
		if (!(p.level() instanceof ServerLevel level)) {
			return;
		}
		for (SteelBallEntity ball : level.getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(SpinConfig.GOLDEN_RANGE + 16),
				b -> b.getOwner() == p)) {
			ball.discard();
		}
	}
}
