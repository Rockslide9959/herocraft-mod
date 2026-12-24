package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.HydroTorpedoEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.TidalWallEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the Mk XIII LEVIATHAN's own moves (docs/IRONMAN_ERA3_PLAN.md). The deep-sea suit: G Hydro Claw / Tidal Wall, X
 * Riptide Surge / Undertow, C tap Deep Sonar, and the Torpedo Fan on its weapon wheel. Clear sight and full-speed mining underwater,
 * and the hull mends itself in water; lightning hurts it more, and five minutes on dry land halve its reactor's regen.
 */
public final class EraThreeLeviathan {
	public static final String SUIT = EraThree.LEVIATHAN;
	public static final String CLAW_ID = "e3mk13_hydro_claw";
	public static final String WALL_ID = "e3mk13_tidal_wall";
	public static final String SURGE_ID = "e3mk13_riptide_surge";
	public static final String UNDERTOW_ID = "e3mk13_undertow";
	/** The C key's kit move; its tap is the sonar. */
	public static final String C_ID = "e3mk13_deep_sonar";
	public static final String OVERLOAD_ID = "e3mk13_reactor_overload";

	public static final double CLAW_REACH = 6.0;
	public static final float CLAW_DAMAGE = 26f;
	/** In water (you or it). */
	public static final float CLAW_WET = 1.25f;
	public static final float CLAW_ENERGY = 14f;
	public static final int CLAW_COOLDOWN_TICKS = 60;

	public static final double WALL_BLOCKS = 20.0;
	public static final float WALL_DAMAGE = 38f;
	public static final float WALL_ENERGY = 50f;
	public static final int WALL_COOLDOWN_TICKS = 800;

	public static final double SURGE_WATER_BLOCKS = 20.0;
	public static final double SURGE_LAND_BLOCKS = 10.0;
	public static final double SURGE_SPEED = 1.8;
	public static final double SURGE_WIDTH = 1.8;
	public static final float SURGE_DAMAGE = 18f;
	public static final float SURGE_ENERGY = 14f;
	public static final int SURGE_COOLDOWN_TICKS = 80;

	public static final double UNDERTOW_RANGE = 24.0;
	public static final float UNDERTOW_DAMAGE = 24f;
	public static final double UNDERTOW_DEPTH = 12.0;
	public static final int UNDERTOW_DRAG_TICKS = 15;
	public static final int UNDERTOW_SLAM_TICKS = 9;
	public static final float UNDERTOW_ENERGY = 20f;
	public static final int UNDERTOW_COOLDOWN_TICKS = 180;

	public static final double SONAR_RANGE = 48.0;
	public static final int SONAR_TICKS = 240;
	public static final float SONAR_DAMAGE = 8f;
	public static final int SONAR_STUN_TICKS = 40;
	public static final float SONAR_ENERGY = 18f;
	public static final int SONAR_COOLDOWN_TICKS = 240;

	public static final int FAN_COUNT = 4;
	public static final double FAN_RANGE = 40.0;
	public static final float FAN_ENERGY = 18f;
	public static final int FAN_COOLDOWN_TICKS = 160;

	public static final float WATER_REPAIR_PER_SECOND = 10f;
	public static final float LIGHTNING_FACTOR = 1.5f;
	public static final int DRY_TICKS = 5 * 60 * 20;
	public static final float DRY_REGEN = 0.5f;
	public static final double WATER_CRUISE_BPS = 24.0;
	public static final double WATER_SPRINT_BPS = 40.0;

	// Sentry Mode: the water patrol
	/** Half of the 24-block circle it swims round its post. */
	public static final double PATROL_RADIUS = 12.0;
	public static final double DRAG_RANGE = 10.0;
	public static final float DRAG_DAMAGE = 8f;
	public static final float SENTRY_TORPEDO = 16f;
	public static final int SENTRY_TORPEDO_TICKS = 60;

	private static final ResourceLocation MINING = ProjectHeroMod.id("ironman_leviathan_mining");

	/** Ticks since each wearer last touched water. */
	private static final Map<UUID, Integer> DRY = new HashMap<>();

	private EraThreeLeviathan() {
	}

	static void init() {
		EraOneMk3Moves.tap(CLAW_ID, (p, suit, m) -> hydroClaw(p));
		EraOneMk3Moves.tap(WALL_ID, (p, suit, m) -> tidalWall(p));
		EraOneMk3Moves.tap(SURGE_ID, (p, suit, m) -> riptideSurge(p));
		EraOneMk3Moves.tap(UNDERTOW_ID, (p, suit, m) -> undertow(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, SONAR_COOLDOWN_TICKS, SONAR_ENERGY, EraThreeLeviathan::deepSonar));
	}

	static void forget(UUID id) {
		DRY.remove(id);
	}

	static void clear() {
		DRY.clear();
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk13." + key, args).withStyle(colour), true);
	}

	private static void noTarget(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
	}

	// ================================================================== G

	private static boolean hydroClaw(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, CLAW_REACH);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			noTarget(p);
			return false;
		}
		boolean wet = EraOneMk4Moves.wet(p) || t.isInWater();
		EraOneMk34Access.hit(p, t, CLAW_DAMAGE * (wet ? CLAW_WET : 1f));
		if (!EraOneMk5Moves.boss(t)) {
			EraOneMk34Access.pull(t, p.position().add(p.getLookAngle().scale(1.6)), 0.7);
			if (t instanceof Mob m) {
				EraOneMk34Access.stun(m, 12);
			}
		}
		Vec3 c = EraOneMk34Access.centre(t);
		ServerLevel level = p.serverLevel();
		level.sendParticles(wet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, c.x, c.y, c.z, 40, 0.4, 0.5, 0.4, 0.3);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.3);
		level.sendParticles(ParticleTypes.NAUTILUS, c.x, c.y, c.z, 16, 0.6, 0.6, 0.6, 0.4);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON_REEL, 12);
		EraOneMk34Access.sound(p, IronManSounds.CLAMP, 1.0f, 0.7f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f, 1.2f);
		return true;
	}

	private static boolean tidalWall(ServerPlayer p) {
		Vec3 dir = EraOneMk1Moves.flatLook(p);
		TidalWallEntity.roll(p, p.position().add(dir.scale(1.5)), p.getYRot(), WALL_BLOCKS, WALL_DAMAGE);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CRUSH_SLAM, 16);
		EraOneMk34Access.soundAt(p.serverLevel(), p.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.0f, 0.7f);
		return true;
	}

	// ================================================================== X

	private static boolean riptideSurge(ServerPlayer p) {
		boolean wet = EraOneMk4Moves.wet(p);
		EraThreeDash.start(p, SUIT, wet ? SURGE_WATER_BLOCKS : SURGE_LAND_BLOCKS, SURGE_SPEED, IronManAbilityFx.MK4_DEPTH_DIVE, (w, a, b, dir, hit) -> {
			ServerLevel level = w.serverLevel();
			for (LivingEntity e : EraOneMk34Access.along(w, a.add(0, 1, 0), b.add(dir.scale(1.5)).add(0, 1, 0), SURGE_WIDTH)) {
				if (hit.add(e.getId())) {
					EraOneMk34Access.hit(w, e, SURGE_DAMAGE);
				}
				if (!EraOneMk5Moves.boss(e)) {
					e.setDeltaMovement(dir.scale(SURGE_SPEED));
					e.hurtMarked = true;
				}
			}
			for (int i = 0; i < 10; i++) {
				double ang = i * Math.PI / 5 + w.tickCount * 0.6;
				Vec3 side = EraOneMk34Access.rightOf(w, dir).scale(Math.cos(ang)).add(0, Math.sin(ang), 0);
				Vec3 at = b.add(0, 1, 0).add(side);
				level.sendParticles(w.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.05);
			}
		}, null);
		EraOneMk34Access.soundAt(p.serverLevel(), p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.9f, 1.0f);
		return true;
	}

	private static boolean undertow(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, UNDERTOW_RANGE);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			noTarget(p);
			return false;
		}
		ServerLevel level = p.serverLevel();
		Vec3 hand = p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(0, -0.4, 0), c = EraOneMk34Access.centre(t);
		Vec3 line = c.subtract(hand);
		for (int i = 0; i <= 24; i++) {
			Vec3 at = hand.add(line.scale(i / 24.0));
			level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 2, 0.04, 0.04, 0.04, 0);
			level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 1, 0.04, 0.04, 0.04, 0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON, 14);
		EraOneMk34Access.soundAt(level, c, SoundEvents.FISHING_BOBBER_RETRIEVE, 1.0f, 0.6f);
		boolean boss = EraOneMk5Moves.boss(t);
		if (t.isInWater()) {
			// dragged under
			EraOneMk34Access.hit(p, t, UNDERTOW_DAMAGE);
			if (!boss) {
				double floor = t.getY() - UNDERTOW_DEPTH;
				for (int i = 0; i < UNDERTOW_DRAG_TICKS; i++) {
					EraOneMk34Access.later(p, i + 1, w -> {
						if (t.isAlive() && t.isInWater() && t.getY() > floor) {
							t.setDeltaMovement(0, -UNDERTOW_DEPTH / UNDERTOW_DRAG_TICKS * 1.15, 0);
							t.hurtMarked = true;
							w.serverLevel().sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, t.getX(), t.getY() + t.getBbHeight(), t.getZ(), 6, 0.3, 0.2, 0.3, 0.1);
						}
					});
				}
			}
			return true;
		}
		// on land: up off its feet, then slammed down
		if (!boss) {
			t.setDeltaMovement(0, 0.75, 0);
			t.hurtMarked = true;
			EraOneMk34Access.later(p, UNDERTOW_SLAM_TICKS - 3, w -> {
				if (t.isAlive()) {
					t.setDeltaMovement(0, -1.6, 0);
					t.hurtMarked = true;
				}
			});
		}
		EraOneMk34Access.later(p, UNDERTOW_SLAM_TICKS, w -> {
			if (t.isAlive() && t.level() == w.level()) {
				t.resetFallDistance();
				EraOneMk34Access.hit(w, t, UNDERTOW_DAMAGE);
				EraOneMk34Access.groundRing(w.serverLevel(), t.position(), 2.0, 14);
				w.serverLevel().sendParticles(ParticleTypes.SPLASH, t.getX(), t.getY() + 0.2, t.getZ(), 40, 0.8, 0.1, 0.8, 0.3);
				w.serverLevel().playSound(null, t.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.9f, 0.7f);
			}
		});
		return true;
	}

	// ================================================================== C: Deep Sonar

	private static boolean deepSonar(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		List<LivingEntity> seen = level.getEntitiesOfClass(LivingEntity.class, HeroTargets.around(p.position(), SONAR_RANGE),
				e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceTo(p) <= SONAR_RANGE);
		EraThreeMarks.show(p, seen, SONAR_TICKS, false);
		int stunned = 0;
		for (LivingEntity e : seen) {
			if (e.isInWater() && HeroTargets.isHostile(p, e)) {
				EraOneMk34Access.hit(p, e, SONAR_DAMAGE);
				if (e instanceof Mob m && e.isAlive() && !EraOneMk5Moves.boss(e)) {
					EraOneMk34Access.stun(m, SONAR_STUN_TICKS);
					stunned++;
				}
			}
		}
		Vec3 c = p.position().add(0, 0.3, 0);
		for (int i = 1; i <= 8; i++) {
			double r = i * 2.5;
			EraOneMk34Access.later(p, i * 2, w -> EraOneMk34Access.ring(w.serverLevel(), c, r, w.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.GLOW, (int) (14 + r * 3)));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, 16);
		EraOneMk34Access.soundAt(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.5f);
		EraOneMk34Access.sound(p, IronManSounds.SCAN_CHIRP, 0.7f, 0.6f);
		say(p, ChatFormatting.AQUA, "sonar", seen.size(), stunned);
		return true;
	}

	// ================================================================== V: the Torpedo Fan

	/** Four homing torpedoes, spread out, each on the nearest enemies in front. Returns them. */
	public static List<HydroTorpedoEntity> torpedoFan(ServerPlayer p, float damage) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize(), right = EraOneMk34Access.rightOf(p, look);
		List<LivingEntity> targets = new ArrayList<>(EraOneMk34Access.cone(p, eye, look, FAN_RANGE, 40.0));
		targets.removeIf(e -> !HeroTargets.isHostile(p, e));
		targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		List<HydroTorpedoEntity> out = new ArrayList<>();
		for (int i = 0; i < FAN_COUNT; i++) {
			double spread = (i - (FAN_COUNT - 1) / 2.0) * 0.22;
			Vec3 dir = look.add(right.scale(spread)).normalize();
			HydroTorpedoEntity t = HydroTorpedoEntity.fire(p, EraOneMk34Access.shoulder(p, i).add(look.scale(0.5)), dir, damage, damage * 0.5f, 2.0, 0f);
			t.ignoringIframes();
			if (!targets.isEmpty()) {
				t.homing(targets.get(i % targets.size()));
			}
			EraOneMk34Access.spawn(p, t);
			out.add(t);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_MISSILE, 12);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_LAUNCH, 1.0f, 0.8f);
		return out;
	}

	// ================================================================== passives

	/** Either side: the whole Leviathan worn, eyes under water -- no fog, full brightness. */
	public static boolean clearWaterVision(Player p) {
		return p != null && p.isEyeInFluid(FluidTags.WATER) && IronManArmor.wearingFullSuit(p, SUIT);
	}

	/** The client's directional flight while it flies under water. */
	public static DirectionalFlightModel.Tune waterFlightTune(IronManSuit s, boolean sprint) {
		return DirectionalFlightModel.ironManSuit(s.flightSpeed(), s.flightAcceleration(), s.maxFlightSpeedMps(),
				sprint ? WATER_SPRINT_BPS : WATER_CRUISE_BPS, sprint, false, 1.0);
	}

	/** {@code IronManDamage}: lightning does half as much again. */
	public static float incomingFactor(ServerPlayer p, IronManSuit suit, DamageSource source) {
		return suit != null && SUIT.equals(suit.id()) && source.is(DamageTypeTags.IS_LIGHTNING) ? LIGHTNING_FACTOR : 1f;
	}

	/** Reactor regen: halved once it has been dry too long. */
	static float regenFactor(ServerPlayer p) {
		return DRY.getOrDefault(p.getUUID(), 0) >= DRY_TICKS ? DRY_REGEN : 1f;
	}

	static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tickPlayer(p);
		}
		for (UUID id : Set.copyOf(DRY.keySet())) {
			if (server.getPlayerList().getPlayer(id) == null) {
				DRY.remove(id);
			}
		}
	}

	private static void tickPlayer(ServerPlayer p) {
		AttributeInstance mining = p.getAttribute(Attributes.SUBMERGED_MINING_SPEED);
		if (!SUIT.equals(IronManArmor.wornSuitId(p)) || !EraThreeCommon.wearing(p, SUIT)) {
			DRY.remove(p.getUUID());
			if (mining != null) {
				mining.removeModifier(MINING);
			}
			return;
		}
		if (mining != null && p.tickCount % 5 == 0) {
			// as fast as on land: vanilla also mines five times slower off the ground, so that is made up for while swimming
			double want = (p.onGround() ? 1.0 : 5.0) - mining.getBaseValue();
			AttributeModifier now = mining.getModifier(MINING);
			if (now == null || now.amount() != want) {
				mining.addOrUpdateTransientModifier(new AttributeModifier(MINING, want, AttributeModifier.Operation.ADD_VALUE));
			}
		}
		if (EraOneMk4Moves.wet(p)) {
			if (DRY.getOrDefault(p.getUUID(), 0) >= DRY_TICKS) {
				say(p, ChatFormatting.AQUA, "wet_again");
			}
			DRY.put(p.getUUID(), 0);
			float max = IronManEnergy.maxIntegrity(SUIT), cur = IronManEnergy.integrity(p, SUIT);
			if (p.tickCount % 20 == 0 && cur < max && !IronManIntegrity.disabled(p, SUIT)) {
				IronManEnergy.setIntegrity(p, SUIT, Math.min(max, cur + WATER_REPAIR_PER_SECOND));
			}
		} else if (DRY.merge(p.getUUID(), 1, Integer::sum) == DRY_TICKS) {
			say(p, ChatFormatting.GOLD, "dried_out");
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p, int ticks) {
		for (int i = 0; i < ticks; i++) {
			p.tickCount++;
			tickPlayer(p);
		}
		EraThreeDash.tickForTests(p);
	}

	// ================================================================== Sentry Mode

	/** The swimming Leviathan drags enemies in the water round it under. Returns how many. */
	public static int sentryDrag(IronManSentryEntity sentry, ServerPlayer owner, boolean bite) {
		int n = 0;
		for (LivingEntity e : HeroTargets.hostiles(sentry.level(), owner, HeroTargets.around(sentry.position(), DRAG_RANGE))) {
			if (!e.isInWater() || e.distanceTo(sentry) > DRAG_RANGE) {
				continue;
			}
			n++;
			if (!EraOneMk5Moves.boss(e)) {
				e.setDeltaMovement(e.getDeltaMovement().x * 0.5, -0.3, e.getDeltaMovement().z * 0.5);
				e.hurtMarked = true;
			}
			if (bite) {
				EraOneMk34Access.hit(owner, e, DRAG_DAMAGE);
				((ServerLevel) sentry.level()).sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, e.getX(), e.getY() + 0.5, e.getZ(), 14, 0.4, 0.5, 0.4, 0.1);
			}
		}
		return n;
	}

	public static void sentryTorpedo(ServerPlayer owner, Vec3 from, LivingEntity t) {
		HydroTorpedoEntity shot = HydroTorpedoEntity.fire(owner, from, EraOneMk34Access.centre(t).subtract(from).normalize(), SENTRY_TORPEDO, SENTRY_TORPEDO * 0.5f, 2.0, 0f);
		shot.homing(t);
		EraOneMk34Access.spawn(owner, shot);
	}
}
