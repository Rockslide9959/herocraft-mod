package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the moves of the Mk XVI Extremis, a suit of real plates (docs/EXTREMIS_PLAN.md, section 4). G Interface Blade (hacks a
 * machine: {@link MachineHack}) / Sonic Blast, Z tap Arm Rocket and hold Smart Bombs, X Hyper Burst / Mach 3 Punch, C tap Nanosprites and hold
 * Reactor Overload, Sneak+C Full-Form Repulsor. R, Shift+Z and the wheel's keys are the shared kit ({@link ArmourySpec}); the wheel's own
 * weapons are {@link ExtremisArsenal}. Every number is a constant here.
 */
public final class EraFourExtremis {
	public static final String SUIT = EraFour.EXTREMIS;
	public static final String BLADE_ID = "e4mk16_interface_blade";
	public static final String SONIC_ID = "e4mk16_sonic_blast";
	public static final String BOMBS_ID = "e4mk16_smart_bombs";
	public static final String BURST_ID = "e4mk16_hyper_burst";
	public static final String PUNCH_ID = "e4mk16_mach_punch";
	/** The C key's kit move; its tap is the Nanosprites. */
	public static final String C_ID = "e4mk16_nanosprites";
	public static final String OVERLOAD_ID = "e4mk16_reactor_overload";
	public static final String NOVA_ID = "e4mk16_full_form";

	public static final float BLADE_DAMAGE = 32f, BLADE_ENERGY = 14f;
	public static final double BLADE_REACH = 5.0, BLADE_HALF_ANGLE = 50.0;
	public static final int BLADE_TICKS = 14, BLADE_COOLDOWN_TICKS = 40;

	public static final double SONIC_RANGE = 12.0, SONIC_HALF_ANGLE = 35.0;
	public static final float SONIC_DAMAGE = 30f, SONIC_ENERGY = 28f;
	public static final int SONIC_STUN_TICKS = 50, SONIC_STUN_SHORT = 20, SONIC_COOLDOWN_TICKS = 180;

	public static final int BOMBS = 6, BOMBS_HOLD_TICKS = 10, BOMBS_COOLDOWN_TICKS = 200;
	public static final double BOMBS_RANGE = 30.0, BOMBS_SPEED = 1.1;
	public static final float BOMB_DAMAGE = 13f, BOMB_RADIUS = 1.8f, BOMBS_ENERGY = 32f;

	public static final double SPRITES_RANGE = 16.0, SPRITES_RADIUS = 5.0;
	public static final int SPRITES_TICKS = 120, SPRITES_CHOKE_TICKS = 80, SPRITES_CHOKE_SHORT = 30, SPRITES_COOLDOWN_TICKS = 340;
	public static final float SPRITES_DAMAGE = 1f, SPRITES_ENERGY = 30f;

	public static final double NOVA_RADIUS = 9.0;
	public static final float NOVA_DAMAGE = 44f, NOVA_ENERGY = 45f;
	public static final int NOVA_CHARGE_TICKS = 10, NOVA_COOLDOWN_TICKS = 320;

	public static final double BURST_BLOCKS = 30.0, BURST_SPEED = 3.0, BURST_WIDTH = 1.5;
	public static final float BURST_DAMAGE = 24f, BURST_ENERGY = 18f;
	public static final int BURST_COOLDOWN_TICKS = 100;

	public static final double PUNCH_RANGE = 24.0, PUNCH_PULL = 2.0, PUNCH_SHOVE = 3.4;
	public static final float PUNCH_DAMAGE = 55f, PUNCH_ENERGY = 34f;
	public static final int PUNCH_PULL_MAX = 16, PUNCH_COOLDOWN_TICKS = 240;

	/** The Extremis glow, a hot orange. */
	static final DustParticleOptions HOT = new DustParticleOptions(new org.joml.Vector3f(1f, 0.55f, 0.16f), 1.1f);

	/** Per-player runtime: numbers and ids only. */
	private static final class S {
		long zDown = -1L; // when Z went down, -1 = it isn't
		int nova; // ticks since the press, 0 = none
		int punch;
		int punched = -1;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();
	/** Who can't attack because of the Nanosprites, and until when (game time). */
	private static final Map<UUID, Long> CHOKED = new HashMap<>();

	private EraFourExtremis() {
	}

	static void init() {
		EraFourHold.key(SUIT, 2, BLADE_ID, EraFourExtremis::blade, ExtremisPlateArsenal.RUSH_ID, ExtremisPlateArsenal::rush);
		ExtremisPlateArsenal.init();
		EraOneMk3Moves.tap(SONIC_ID, (p, suit, m) -> sonic(p));
		EraOneMk3Moves.tap(BURST_ID, (p, suit, m) -> burst(p));
		EraOneMk3Moves.tap(PUNCH_ID, (p, suit, m) -> punch(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, SPRITES_COOLDOWN_TICKS, SPRITES_ENERGY, EraFourExtremis::sprites));
	}

	static void initialize() {
		MachineHack.initialize();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !chokes(source));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(NOVA_ID, NOVA_COOLDOWN_TICKS, NOVA_DAMAGE, Items.END_CRYSTAL, NOVA_ENERGY), (p, pressed) -> {
			if (pressed && nova(p)) {
				IronManSneakC.wentOff(p, SUIT);
			}
		});
	}

	static void clear() {
		PLAYERS.clear();
		CHOKED.clear();
		MachineHack.clear();
	}

	static void forget(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
		MachineHack.release(p);
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.extremis." + key, args), true);
	}

	// ================================================================== G

	/** A slash; every machine it touches that is nobody's and no boss is hacked. Public for the gametests. */
	public static boolean blade(ServerPlayer p) {
		p.setAttached(ModAttachments.NANITE_FORM, new NaniteForm(NaniteForm.BLADE, p.level().getGameTime(), BLADE_TICKS, Vec3.ZERO));
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		ServerLevel level = p.serverLevel();
		int hacked = 0;
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, BLADE_REACH, BLADE_HALF_ANGLE)) {
			if (hacked < MachineHack.MOST && MachineHack.hackable(p, e)) {
				MachineHack.take(p, (Mob) e, MachineHack.TICKS);
				hacked++;
				say(p, "hacked", e.getDisplayName(), MachineHack.TICKS / 20);
				continue;
			}
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, BLADE_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.5, 0.1);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.3);
				level.sendParticles(HOT, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0);
			}
		}
		Vec3 at = eye.add(look.scale(2.2)).add(0, -0.4, 0);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.5f, 1.7f);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
		return true;
	}

	public static boolean sonic(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, SONIC_RANGE, SONIC_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, SONIC_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.8, 0.15);
				stun(p, e, SONIC_STUN_TICKS, SONIC_STUN_SHORT);
			}
		}
		ArsenalEntity.show(p, ArsenalEntity.SONIC, eye.add(look.scale(0.6)).add(0, -0.25, 0), look, 16, 1f);
		EraOneMk34Access.pose(p, IronManAbilityFx.SONIC_CLAP, 12);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 1.5f);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 0.7f, 1.6f);
		return true;
	}

	/** Helpless for {@code ticks}; a boss and a player are only slowed, and for {@code brief}. */
	static void stun(ServerPlayer p, LivingEntity e, int ticks, int brief) {
		if (e instanceof com.projecthero.mod.ultron.entity.UltronRobot r && !EraFourCommon.immovable(e)) {
			r.stun(ticks);
		} else if (e instanceof Mob m && !EraFourCommon.immovable(e)) {
			EraOneMk34Access.stun(m, ticks);
		} else {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, brief, 3, false, true, true), p);
			e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, brief, 1, false, true, true), p);
		}
	}

	// ================================================================== Z

	/** Z: a tap is the Arm Rocket (on the release), held {@link #BOMBS_HOLD_TICKS} the Smart Bombs go off by themselves. */
	static boolean zKey(ServerPlayer p, IronManSuit suit, boolean pressed) {
		S s = state(p);
		if (pressed) {
			s.zDown = p.level().getGameTime();
			return false;
		}
		if (s.zDown >= 0L) {
			s.zDown = -1L;
			pay(p, suit, ArmourySpec.of(SUIT).rocketId(), ArmourySpec.of(SUIT).rocketCooldown(), ArmourySpec.of(SUIT).rocketEnergy(),
					() -> IronManArmoury.armRocket(p, ArmourySpec.of(SUIT)) != null);
		}
		return false; // both halves pay for themselves
	}

	private static boolean pay(ServerPlayer p, IronManSuit suit, String key, int cooldown, float energy, java.util.function.BooleanSupplier move) {
		if (!EraThreeCommon.cooledDown(p, SUIT, key) || !IronManEraOne.canPayAmount(p, suit, energy) || !move.getAsBoolean()) {
			return false;
		}
		TonyStark.triggerCooldown(p, SUIT, key, cooldown);
		IronManEraOne.payAmount(p, suit, energy);
		return true;
	}

	/** Gametests: Z held for {@code ticks} and let go. */
	public static void zForTests(ServerPlayer p, int ticks) {
		IronManSuit suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT);
		zKey(p, suit, true);
		state(p).zDown -= ticks;
		tick(p);
		zKey(p, suit, false);
	}

	/** Six small bombs. Each goes for a target of its own; with fewer enemies than bombs the nearest get two. */
	static boolean bombs(ServerPlayer p) {
		List<LivingEntity> targets = new ArrayList<>();
		for (LivingEntity e : com.projecthero.mod.ironman.IronManTargetFilter.picks(p.level(), p, p.getBoundingBox().inflate(BOMBS_RANGE))) {
			if (!(e instanceof IronManHoloDecoyEntity) && p.distanceToSqr(e) <= BOMBS_RANGE * BOMBS_RANGE && p.hasLineOfSight(e)) {
				targets.add(e);
			}
		}
		LivingEntity aimed = EraOneMk34Access.target(p, BOMBS_RANGE);
		if (aimed != null && !targets.contains(aimed)) {
			targets.add(aimed); // whatever he looks at counts, hostile or not
		}
		if (targets.isEmpty()) {
			say(p, "no_target");
			return false;
		}
		targets.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
		Vec3 look = p.getLookAngle(), right = EraOneMk34Access.rightOf(p, look);
		for (int i = 0; i < BOMBS; i++) {
			LivingEntity t = targets.get(i % targets.size());
			Vec3 from = EraOneMk34Access.shoulder(p, i).add(0, 0.2, 0);
			double fan = Math.min(1, Math.max(0.25, from.distanceTo(t.position()) / 14)); // somebody close: no wide swing, or they fly past
			Vec3 dir = EraOneMk34Access.centre(t).subtract(from).normalize().scale(0.6).add(right.scale((i % 2 == 0 ? 1 : -1) * (0.25 + 0.15 * (i / 2)) * fan)).add(0, 0.55 * fan, 0).normalize();
			IronManMissileEntity m = EraOneMk34Access.missile(p, from, dir, BOMBS_SPEED, BOMB_DAMAGE, BOMB_DAMAGE * 0.5f, BOMB_RADIUS).withExactBlast().withoutTerrain()
					.ignoringIframes().withTarget(t).withFilter();
			m.setDeltaMovement(dir.scale(BOMBS_SPEED));
			EraOneMk34Access.spawn(p, m);
			p.serverLevel().sendParticles(HOT, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, IronManAbilityFx.MK6_ROCKETS_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_LAUNCH, 1.0f, 1.6f);
		EraOneMk34Access.sound(p, IronManSounds.TARGET_LOCK, 0.7f, 1.5f);
		return true;
	}

	// ================================================================== X

	public static boolean burst(ServerPlayer p) {
		EraThreeDash.start(p, SUIT, BURST_BLOCKS, BURST_SPEED, IronManAbilityFx.DASH, (q, a, b, dir, hit) -> {
			for (LivingEntity e : EraOneMk34Access.along(q, a.add(0, 0.9, 0), b.add(dir.scale(0.8)).add(0, 0.9, 0), BURST_WIDTH)) {
				if (hit.add(e.getId()) && EraOneMk34Access.hit(q, e, BURST_DAMAGE)) {
					EraOneMk34Access.shove(e, q.position(), 1.2, 0.35);
				}
			}
			q.serverLevel().sendParticles(HOT, a.x, a.y + 0.9, a.z, 8, 0.3, 0.45, 0.3, 0);
			ArsenalEntity.show(q, ArsenalEntity.SONIC, b.add(0, 0.9, 0), dir.scale(-1), 9, 0.45f);
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.8f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 1.0f, 1.0f);
		return true;
	}

	/** Shift+X: the magnet drags whoever is on the crosshair into the fist. A boss doesn't come: he goes to it. */
	public static boolean punch(ServerPlayer p) {
		S s = state(p);
		LivingEntity e = EraOneMk34Access.target(p, PUNCH_RANGE);
		if (s.punch > 0) {
			return false;
		}
		if (e == null) {
			say(p, "no_target");
			return false;
		}
		s.punch = 1;
		s.punched = e.getId();
		ArsenalEntity.magnet(p, e, true, PUNCH_PULL_MAX);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_MAGNET, PUNCH_PULL_MAX);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 1.0f, 0.7f);
		return true;
	}

	private static void punchTick(ServerPlayer p, S s) {
		LivingEntity e = p.serverLevel().getEntity(s.punched) instanceof LivingEntity l && l.isAlive() ? l : null;
		if (e == null || com.projecthero.mod.combat.HeroTargets.ownerOf(e) != null) {
			s.punch = 0;
			return;
		}
		Vec3 fist = p.getEyePosition().add(p.getLookAngle().scale(1.6)).add(0, -0.4, 0), gap = EraOneMk34Access.centre(e).subtract(fist);
		double left = gap.length() - e.getBbWidth() * 0.5;
		if (left > 1.4 && s.punch++ < PUNCH_PULL_MAX) {
			Vec3 way = gap.normalize().scale(Math.min(PUNCH_PULL, 0.4 + left * 0.45));
			if (EraFourCommon.immovable(e)) {
				EraOneMk34Access.launch(p, way);
				p.resetFallDistance();
			} else {
				e.setDeltaMovement(way.scale(-1));
				e.hurtMarked = true;
				e.resetFallDistance();
			}
			return;
		}
		s.punch = 0;
		if (left > 5.0) {
			return; // it got away
		}
		ServerLevel level = p.serverLevel();
		if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, PUNCH_DAMAGE) && !EraFourCommon.immovable(e)) {
			EraOneMk34Access.shove(e, p.position(), PUNCH_SHOVE, 0.5);
		}
		Vec3 c = EraOneMk34Access.centre(e);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		ArsenalEntity.show(p, ArsenalEntity.SONIC, c, p.getLookAngle(), 12, 0.8f);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.2f, 0.6f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.3f);
	}

	// ================================================================== C and Sneak+C

	public static boolean sprites(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, SPRITES_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, SPRITES_RANGE));
		ArsenalEntity.spawn(p, ArsenalEntity.SPRITES, at, SPRITES_TICKS);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.BEEHIVE_WORK, 1.6f, 1.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), at, IronManSounds.SURGE_CRACKLE, 0.7f, 1.8f);
		return true;
	}

	/** One second in the cloud, from {@link ArsenalEntity}: it can't attack for a while and coughs. It never kills. */
	public static void choke(ServerPlayer p, LivingEntity e) {
		boolean brief = EraFourCommon.immovable(e) || e instanceof Player;
		long now = e.level().getGameTime(), until = now + (brief ? SPRITES_CHOKE_SHORT : SPRITES_CHOKE_TICKS);
		boolean fresh = CHOKED.getOrDefault(e.getUUID(), 0L) <= now + 20;
		if (!brief || fresh && !recovering(e, now)) { // (bosses and players only once a cloud: then they get a breath)
			CHOKED.put(e.getUUID(), until);
			if (fresh) {
				stun(p, e, SPRITES_CHOKE_TICKS, SPRITES_CHOKE_SHORT);
			}
		}
		if (e.getHealth() > SPRITES_DAMAGE + 1f) {
			EraOneMk34Access.hit(p, e, SPRITES_DAMAGE);
		}
		p.serverLevel().sendParticles(HOT, e.getX(), e.getEyeY(), e.getZ(), 4, 0.2, 0.15, 0.2, 0);
	}

	/** It was choked less than this cloud's life ago. */
	private static boolean recovering(LivingEntity e, long now) {
		return CHOKED.getOrDefault(e.getUUID(), -10000L) > now - SPRITES_TICKS;
	}

	public static boolean choked(LivingEntity e) {
		return CHOKED.getOrDefault(e.getUUID(), 0L) > e.level().getGameTime();
	}

	private static boolean chokes(DamageSource source) {
		return !CHOKED.isEmpty() && source.getEntity() instanceof LivingEntity by && choked(by) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	public static boolean nova(ServerPlayer p) {
		S s = state(p);
		if (s.nova > 0) {
			return false;
		}
		s.nova = 1;
		ArsenalEntity.show(p, ArsenalEntity.NOVA, p.position().add(0, 1.0, 0), Vec3.ZERO, NOVA_CHARGE_TICKS + 14, (float) NOVA_RADIUS);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK1_FIRE_NOVA, NOVA_CHARGE_TICKS + 10);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.8f);
		return true;
	}

	private static void novaHit(ServerPlayer p) {
		Vec3 c = p.position().add(0, 1.0, 0);
		for (LivingEntity e : EraOneMk34Access.around(p, c, NOVA_RADIUS)) {
			if ((p.hasLineOfSight(e) || e.hasLineOfSight(p)) && EraOneMk34Access.hit(p, e, NOVA_DAMAGE)) {
				EraOneMk34Access.shove(e, c, 1.8, 0.45);
			}
		}
		EraOneMk34Access.groundRing(p.serverLevel(), p.position(), NOVA_RADIUS, 36);
		EraOneMk34Access.sound(p, IronManSounds.SURGE, 1.2f, 0.9f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.1f);
	}

	// ================================================================== tick

	static void tick(ServerPlayer p) {
		if (p.tickCount % 200 == 0 && !CHOKED.isEmpty()) {
			long old = p.level().getGameTime() - 400;
			CHOKED.values().removeIf(t -> t < old);
		}
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return;
		}
		if (!p.isAlive() || !SUIT.equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p))) {
			PLAYERS.remove(p.getUUID()); // (what he hacked stays his: the link is in the machine, not in the suit)
			return;
		}
		if (s.zDown >= 0L && p.level().getGameTime() - s.zDown >= BOMBS_HOLD_TICKS) {
			s.zDown = -1L;
			if (com.projecthero.mod.ironman.suit.SuitParts.can(p, SUIT, BOMBS_ID)) pay(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT), BOMBS_ID, BOMBS_COOLDOWN_TICKS, BOMBS_ENERGY, () -> bombs(p));
		}
		if (s.nova > 0 && s.nova++ == NOVA_CHARGE_TICKS) {
			s.nova = 0;
			novaHit(p);
		}
		if (s.punch > 0) {
			punchTick(p, s);
		}
	}
}
