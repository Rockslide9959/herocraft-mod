package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the Mk XVII Bleeding Edge, the walking armoury (docs/IRONMAN_ERA4_PLAN.md). G Twin Hammers / Full Arsenal, X Wing
 * Blades / Booster Pack, C tap Shoulder Cannons / hold Reactor Overload, Sneak+C Impaler, V Nano Shield, Razor Darts, Chain Whip.
 */
public final class EraFourBleedingEdge {
	public static final String SUIT = "mark_17";
	public static final String HAMMERS_ID = "e4mk17_twin_hammers";
	public static final String ARSENAL_ID = "e4mk17_full_arsenal";
	public static final String WINGS_ID = "e4mk17_wing_blades";
	public static final String BOOSTER_ID = "e4mk17_booster_pack";
	public static final String C_ID = "e4mk17_shoulder_cannons";
	public static final String OVERLOAD_ID = "e4mk17_reactor_overload";
	public static final String IMPALER_ID = "e4mk17_impaler";

	public static final float HAMMERS_DAMAGE = 36f, HAMMERS_NANITES = 120f, HAMMERS_ENERGY = 18f;
	public static final double HAMMERS_REACH = 4.8, HAMMERS_HALF_ANGLE = 60.0;
	public static final int HAMMERS_TICKS = 16, HAMMERS_HIT_AT = 4, HAMMERS_COOLDOWN_TICKS = 60;

	/** 16 volleys of 8 over 4 seconds, round the enemies in front: about 130 on a single one. */
	public static final int ARSENAL_TICKS = 80, ARSENAL_EVERY = 5, ARSENAL_TARGETS = 4, ARSENAL_COOLDOWN_TICKS = 900;
	public static final float ARSENAL_DAMAGE = 8f, ARSENAL_USES = 350f, ARSENAL_ENERGY = 80f;
	public static final double ARSENAL_RANGE = 40.0;

	public static final double WINGS_BLOCKS = 18.0, WINGS_SPEED = 1.7, WINGS_WIDTH = 2.4;
	public static final float WINGS_DAMAGE = 26f, WINGS_NANITES = 120f, WINGS_ENERGY = 18f;
	public static final int WINGS_COOLDOWN_TICKS = 120;

	public static final int BOOSTER_TICKS = 80, BOOSTER_COOLDOWN_TICKS = 280;
	public static final float BOOSTER_NANITES = 80f, BOOSTER_ENERGY = 30f;

	public static final float CANNON_DAMAGE = 30f, CANNON_SPLASH = 15f, CANNON_RADIUS = 2.5f, CANNONS_NANITES = 100f, CANNONS_ENERGY = 28f;
	public static final int CANNONS_TICKS = 24, CANNONS_COOLDOWN_TICKS = 140;

	public static final float IMPALER_DAMAGE = 44f, IMPALER_NANITES = 150f, IMPALER_ENERGY = 26f;
	public static final double IMPALER_REACH = 7.0;
	public static final int IMPALER_TICKS = 16, IMPALER_HIT_AT = 4, IMPALER_COOLDOWN_TICKS = 180;

	public static final int DARTS = 6, DARTS_COOLDOWN_TICKS = 80;
	public static final float DART_DAMAGE = 5f, DARTS_ENERGY = 12f, DARTS_NANITES = 30f;
	public static final double DARTS_RANGE = 30.0;

	public static final float WHIP_DAMAGE = 24f, WHIP_NANITES = 60f, WHIP_ENERGY = 12f;
	public static final double WHIP_REACH = 8.5, WHIP_HALF_ANGLE = 45.0;
	public static final int WHIP_TICKS = 12, WHIP_COOLDOWN_TICKS = 70;

	static final DustParticleOptions BLUE = new DustParticleOptions(new org.joml.Vector3f(0.45f, 0.85f, 1f), 1.0f);

	private static final class S {
		int hammers, impaler, arsenal; // ticks since the press, 0 = none
		long boosterUntil;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourBleedingEdge() {
	}

	static void init() {
		EraFourHold.key(SUIT, 2, HAMMERS_ID, EraFourBleedingEdge::hammers, BleedingEdgeArsenal.GLOVES_ID, BleedingEdgeArsenal::gloves);
		BleedingEdgeArsenal.init();
		EraOneMk3Moves.tap(ARSENAL_ID, (p, suit, m) -> arsenal(p));
		EraOneMk3Moves.tap(WINGS_ID, (p, suit, m) -> wings(p));
		EraOneMk3Moves.tap(BOOSTER_ID, (p, suit, m) -> booster(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, CANNONS_COOLDOWN_TICKS, CANNONS_ENERGY, EraFourBleedingEdge::cannons));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(IMPALER_ID, IMPALER_COOLDOWN_TICKS, IMPALER_DAMAGE, Items.TRIDENT, IMPALER_ENERGY), (p, pressed) -> {
			if (pressed && impaler(p)) {
				IronManSneakC.wentOff(p, SUIT);
			}
		});
	}

	static void clear() {
		PLAYERS.clear();
	}

	static void forget(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	/** Something slow is still swinging. */
	private static boolean busy(S s) {
		return s.hammers > 0 || s.impaler > 0 || s.arsenal > 0;
	}

	/** Nothing slow is going on, here or in {@link BleedingEdgeArsenal}. */
	static boolean free(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return (s == null || !busy(s)) && EraFourHold.free(p);
	}

	// ================================================================== G

	private static boolean hammers(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, HAMMERS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.HAMMERS, HAMMERS_NANITES, HAMMERS_TICKS, Vec3.ZERO);
		s.hammers = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 0.9f, 0.9f);
		return true;
	}

	private static void hammersHit(ServerPlayer p) {
		Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, HAMMERS_REACH, HAMMERS_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, HAMMERS_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 1.2, 0.35);
			}
		}
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(EraOneMk1Moves.flatLook(p).scale(2.5)));
		EraOneMk34Access.groundRing(p.serverLevel(), at, 2.2, 24);
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.0f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.ANVIL_LAND, 0.5f, 0.7f);
	}

	private static boolean arsenal(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, ARSENAL_USES, true)) {
			return false;
		}
		Nanites.use(p, ARSENAL_USES);
		EraFourCommon.form(p, NaniteForm.ARSENAL, 0f, ARSENAL_TICKS + NaniteForm.GROW_TICKS, Vec3.ZERO);
		s.arsenal = 1;
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.6f);
		return true;
	}

	private static void volley(ServerPlayer p, int n) {
		List<LivingEntity> targets = EraOneMk34Access.frontTargets(p, ARSENAL_RANGE, 16).stream().filter(p::hasLineOfSight).limit(ARSENAL_TARGETS).toList();
		Vec3 look = p.getLookAngle(), right = EraOneMk34Access.rightOf(p, look);
		LivingEntity t = targets.isEmpty() ? null : targets.get(n % targets.size());
		Vec3 aim = t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, ARSENAL_RANGE);
		// four barrels in turn: both shoulders, both palms
		Vec3 from = switch (n % 4) {
			case 0 -> EraOneMk34Access.palm(p);
			case 1 -> EraOneMk34Access.leftPalm(p);
			case 2 -> p.getEyePosition().add(right.scale(0.6)).add(0, 0.1, 0);
			default -> p.getEyePosition().add(right.scale(-0.6)).add(0, 0.1, 0);
		};
		EraOneMk34Access.broadcastBeam(p, from, aim, 0);
		if (t != null && EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, ARSENAL_DAMAGE)) {
			p.serverLevel().sendParticles(BLUE, aim.x, aim.y, aim.z, 8, 0.25, 0.25, 0.25, 0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 8);
		EraOneMk34Access.sound(p, n % 2 == 0 ? IronManSounds.LASER_START : IronManSounds.MISSILE_POD, 0.5f, 1.5f);
	}

	// ================================================================== X

	private static boolean wings(ServerPlayer p) {
		if (!free(p) || !Nanites.can(p, WINGS_NANITES, false)) {
			return false;
		}
		int ticks = (int) Math.ceil(WINGS_BLOCKS / WINGS_SPEED);
		EraFourCommon.form(p, NaniteForm.WINGS, WINGS_NANITES, ticks + 2 * NaniteForm.GROW_TICKS, Vec3.ZERO);
		EraThreeDash.start(p, SUIT, WINGS_BLOCKS, WINGS_SPEED, IronManAbilityFx.DASH, (q, a, b, dir, hit) -> {
			for (LivingEntity e : EraOneMk34Access.along(q, a.add(0, 0.9, 0), b.add(dir.scale(0.8)).add(0, 0.9, 0), WINGS_WIDTH)) {
				if (hit.add(e.getId()) && EraOneMk34Access.hit(q, e, WINGS_DAMAGE)) {
					Vec3 c = EraOneMk34Access.centre(e);
					q.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				}
			}
			q.serverLevel().sendParticles(BLUE, a.x, a.y + 0.9, a.z, 5, 0.6, 0.2, 0.6, 0);
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.2f);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.3f);
		return true;
	}

	/** Double flight speed; from the ground it takes off first. */
	private static boolean booster(ServerPlayer p) {
		if (!Nanites.can(p, BOOSTER_NANITES, false)) {
			return false;
		}
		if (!com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
			p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.nanites.need_flight")
					.withStyle(net.minecraft.ChatFormatting.RED), true);
			return false;
		}
		state(p).boosterUntil = p.level().getGameTime() + BOOSTER_TICKS;
		Nanites.borrow(p, "booster", BOOSTER_NANITES);
		EraThreeCommon.flag(p, SUIT, 3, Long.MAX_VALUE);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.9f);
		p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.9, p.getZ(), 30, 0.3, 0.3, 0.3, 0.12);
		return true;
	}

	/** Either side: is the Booster Pack doubling this suit's flight speed? */
	public static boolean boosting(TonyStarkState s, String suitId) {
		return SUIT.equals(suitId) && EraThreeCommon.lit(s, SUIT, 3) != 0L;
	}

	// ================================================================== C and Sneak+C

	private static boolean cannons(ServerPlayer p) {
		if (!free(p) || !Nanites.can(p, CANNONS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.CANNONS, CANNONS_NANITES, CANNONS_TICKS, Vec3.ZERO);
		for (int i = 0; i < 2; i++) {
			int side = i;
			EraOneMk34Access.later(p, 5 + i * 5, q -> cannon(q, side));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 16);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 0.8f, 1.2f);
		return true;
	}

	private static void cannon(ServerPlayer p, int side) {
		if (!EraFourCommon.wearing(p, SUIT) || !p.isAlive()) {
			return;
		}
		Vec3 look = p.getLookAngle(), from = p.getEyePosition().add(EraOneMk34Access.rightOf(p, look).scale(side == 0 ? 0.55 : -0.55)).add(0, 0.15, 0);
		LivingEntity t = EraOneMk34Access.target(p, 64.0);
		Vec3 at = t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, 64.0);
		// (exactly 30 to what it hits, 15 around it; the second one is not lost to the first one's hurt cooldown)
		EraOneMk34Access.spawn(p, EraOneMk34Access.missile(com.projecthero.mod.ironman.PartDamage.arms(p), from, at.subtract(from).normalize(), 2.4, CANNON_DAMAGE, CANNON_SPLASH, CANNON_RADIUS).withExactBlast().withoutTerrain().ignoringIframes());
		EraOneMk34Access.sound(p, IronManSounds.ROCKET_LAUNCH, 0.9f, 0.8f);
		p.serverLevel().sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 8, 0.1, 0.1, 0.1, 0.05);
	}

	private static boolean impaler(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, IMPALER_NANITES, true)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.LANCE, IMPALER_NANITES, IMPALER_TICKS, Vec3.ZERO);
		s.impaler = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.3f);
		return true;
	}

	private static void impalerHit(ServerPlayer p) {
		Vec3 eye = p.getEyePosition().add(0, -0.3, 0), look = p.getLookAngle();
		double reach = EraOneMk34Access.wallDistance(p, eye, look, IMPALER_REACH);
		ServerLevel level = p.serverLevel();
		EraOneMk34Access.launch(p, look.multiply(1, 0.3, 1).normalize().scale(0.6));
		for (LivingEntity e : EraOneMk34Access.along(p, eye, eye.add(look.scale(reach)), 0.9)) {
			breakGuard(e);
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, IMPALER_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.8, 0.15);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 20, 0.3, 0.3, 0.3, 0.4);
			}
		}
		EraOneMk34Access.line(level, eye.add(look), eye.add(look.scale(reach)), BLUE, 3);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_HIT, 1.0f, 0.7f);
	}

	/** A raised shield, held or an Iron Man suit's, is gone. */
	static void breakGuard(LivingEntity e) {
		if (e instanceof Player t && t.isBlocking()) {
			t.disableShield();
			t.stopUsingItem();
		}
		if (e instanceof ServerPlayer t) {
			IronManArmoury.collapseShield(t);
		}
	}

	// ================================================================== V

	static boolean darts(ServerPlayer p) {
		if (!Nanites.can(p, DARTS_NANITES, false)) {
			return false;
		}
		Nanites.borrow(p, "darts", DARTS_NANITES);
		for (int i = 0; i < DARTS; i++) {
			int n = i;
			EraOneMk34Access.later(p, 1 + i * 2, q -> dart(q, n));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 14);
		return true;
	}

	private static void dart(ServerPlayer p, int n) {
		if (n == DARTS - 1) {
			Nanites.giveBack(p, "darts");
		}
		if (!EraFourCommon.wearing(p, SUIT) || !p.isAlive()) {
			return;
		}
		List<LivingEntity> targets = EraOneMk34Access.frontTargets(p, DARTS_RANGE, 16).stream().filter(p::hasLineOfSight).limit(DARTS).toList();
		LivingEntity t = targets.isEmpty() ? null : targets.get(n % targets.size());
		Vec3 from = n % 2 == 0 ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p);
		Vec3 at = t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, DARTS_RANGE);
		EraOneMk34Access.line(p.serverLevel(), from, at, ParticleTypes.CRIT, 1.5);
		if (t != null) {
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, DART_DAMAGE);
		}
		EraOneMk34Access.sound(p, SoundEvents.CROSSBOW_SHOOT, 0.7f, 1.8f);
	}

	static boolean whip(ServerPlayer p) {
		if (!free(p) || !Nanites.can(p, WHIP_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.WHIP, WHIP_NANITES, WHIP_TICKS, Vec3.ZERO);
		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), WHIP_REACH, WHIP_HALF_ANGLE)) {
			if (p.hasLineOfSight(e) && EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, WHIP_DAMAGE) && !EraFourCommon.immovable(e)) {
				EraOneMk34Access.pull(e, p.position().add(0, 0.4, 0), 0.7);
			}
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, SoundEvents.CHAIN_BREAK, 1.0f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
		return true;
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.arsenal = 0;
			s.hammers = 0;
			s.impaler = 0;
			endBooster(p, s);
		}
	}

	private static void endBooster(ServerPlayer p, S s) {
		if (s.boosterUntil != 0L) {
			s.boosterUntil = 0L;
			Nanites.giveBack(p, "booster");
		}
		EraThreeCommon.flag(p, SUIT, 3, null);
	}

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			if (p.tickCount % 20 == 0 && EraFourCommon.wearing(p, SUIT)) {
				EraThreeCommon.flag(p, SUIT, 3, null); // (left over from a log-out)
			}
			return;
		}
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			release(p);
			forget(p);
			return;
		}
		if (s.hammers > 0 && s.hammers++ == HAMMERS_HIT_AT) {
			hammersHit(p);
			s.hammers = 0;
		}
		if (s.impaler > 0 && s.impaler++ == IMPALER_HIT_AT) {
			impalerHit(p);
			s.impaler = 0;
		}
		if (s.arsenal > 0) {
			if (s.arsenal % ARSENAL_EVERY == 0) {
				volley(p, s.arsenal / ARSENAL_EVERY - 1);
			}
			if (++s.arsenal > ARSENAL_TICKS) {
				s.arsenal = 0;
			}
		}
		if (s.boosterUntil != 0L) {
			if (s.boosterUntil <= p.level().getGameTime() || !com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
				endBooster(p, s);
			} else {
				p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
			}
		}
	}
}
