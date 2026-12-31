package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XX's held G and Z and eight more wheel weapons, all of a size to fight gods with. */
public final class GodkillerArsenal {
	static final String SUIT = EraFourGodkiller.SUIT;
	public static final String STOMP_ID = "e4mk20_celestial_stomp", REACTORS_ID = "e4mk20_eight_reactors";
	static final int GOLD = 0xFFD860;

	public static final float STOMP_DAMAGE = 48f, STOMP_NANITES = 200f, STOMP_ENERGY = 44f;
	public static final double STOMP_RANGE = 14.0, STOMP_RADIUS = 6.0;
	public static final int STOMP_FALL = 9, STOMP_COOLDOWN_TICKS = 260;

	public static final int REACTOR_SHOTS = 8, REACTORS_CHARGE = 8, REACTORS_EVERY = 3, REACTORS_COOLDOWN_TICKS = 280;
	public static final float REACTOR_DAMAGE = 14f, REACTORS_NANITES = 160f, REACTORS_ENERGY = 44f;
	public static final double REACTORS_RANGE = 40.0;

	public static final float ORBITAL_DAMAGE = 70f, ORBITAL_ENERGY = 80f;
	public static final double ORBITAL_RANGE = 64.0, ORBITAL_RADIUS = 5.0;
	public static final int ORBITAL_WAIT = 40, ORBITAL_COOLDOWN_TICKS = 700;

	public static final float HANDS_DAMAGE = 9f, HANDS_NANITES = 150f, HANDS_ENERGY = 40f;
	public static final double HANDS_REACH = 7.0, HANDS_HALF_ANGLE = 40.0;
	public static final int HANDS_TICKS = 200, HANDS_EVERY = 10, HANDS_COOLDOWN_TICKS = 600;

	public static final float LANCE_DAMAGE = 48f, LANCE_NANITES = 120f, LANCE_ENERGY = 34f;
	public static final double LANCE_RANGE = 48.0;
	public static final int LANCE_COOLDOWN_TICKS = 190;

	/** Three squeezes and the last one. */
	public static final float CRUSH_DAMAGE = 11f, CRUSH_LAST = 18f, CRUSH_ENERGY = 36f;
	public static final double CRUSH_RANGE = 28.0, CRUSH_RADIUS = 4.0;
	public static final int CRUSH_TICKS = 40, CRUSH_COOLDOWN_TICKS = 280;

	public static final float LIGHTNING_DAMAGE = 30f, LIGHTNING_KEEP = 0.85f, LIGHTNING_ENERGY = 32f;
	public static final double LIGHTNING_RANGE = 32.0, LIGHTNING_JUMP = 9.0;
	public static final int LIGHTNING_JUMPS = 6, LIGHTNING_COOLDOWN_TICKS = 170;

	public static final float RING_DAMAGE = 28f, RING_ENERGY = 30f;
	public static final double RING_RADIUS = 12.0;
	public static final int RING_TICKS = 14, RING_COOLDOWN_TICKS = 200;

	public static final float METEOR_DAMAGE = 22f, METEOR_SPLASH = 16f, METEORS_NANITES = 200f, METEORS_ENERGY = 70f;
	public static final double METEORS_RANGE = 40.0, METEORS_SPREAD = 6.0, METEOR_RADIUS = 3.0;
	public static final int METEORS = 7, METEORS_EVERY = 8, METEORS_COOLDOWN_TICKS = 620;

	public static final float OVERDRIVE_BOOST = 1.4f, OVERDRIVE_ENERGY = 40f, OVERDRIVE_REGEN = 0.35f;
	public static final int OVERDRIVE_TICKS = 160, OVERDRIVE_SLOW_TICKS = 240, OVERDRIVE_COOLDOWN_TICKS = 700;

	private static final class S {
		int hands, sinceBlow;
		boolean swung;
		long slowUntil;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private GodkillerArsenal() {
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

	private static boolean ready(ServerPlayer p, float nanites, boolean big) {
		return EraFourGodkiller.free(p) && Nanites.can(p, nanites, big);
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return (t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, range)).subtract(from).normalize();
	}

	/** The spot on the ground he looks at, or under the enemy he looks at. */
	private static Vec3 spot(ServerPlayer p, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, range));
	}

	// ================================================================== G and Z held

	static boolean stomp(ServerPlayer p) {
		if (!ready(p, STOMP_NANITES, false)) {
			return false;
		}
		Vec3 at = spot(p, STOMP_RANGE), d = at.subtract(p.position());
		if (d.horizontalDistance() < 4.5) { // not on his own head
			at = EraOneMk34Access.groundAt(p, p.position().add(EraOneMk1Moves.flatLook(p).scale(4.5)));
		}
		Vec3 on = at;
		state(p); // so that the tick gives them back if the suit comes off
		Nanites.borrow(p, "stomp", STOMP_NANITES);
		EraFourHold.busy(p, STOMP_FALL + 4);
		EraFourWorld.leg(p, on, EraOneMk1Moves.flatLook(p), STOMP_FALL, GOLD);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, STOMP_FALL + 8);
		EraOneMk34Access.soundAt(p.serverLevel(), on, SoundEvents.BEACON_ACTIVATE, 1.2f, 0.5f);
		EraFourHold.after(p, SUIT, STOMP_FALL, q -> {
			for (LivingEntity e : EraOneMk34Access.around(q, on.add(0, 0.8, 0), STOMP_RADIUS)) {
				if (EraOneMk34Access.hit(q, e, STOMP_DAMAGE)) {
					EraOneMk34Access.shove(e, on, 1.2, 0.5);
				}
			}
			EraOneMk34Access.groundRing(q.serverLevel(), on, STOMP_RADIUS, 60);
			EraOneMk34Access.groundRing(q.serverLevel(), on, STOMP_RADIUS * 0.5, 30);
			EraOneMk34Access.soundAt(q.serverLevel(), on, SoundEvents.GENERIC_EXPLODE, 1.3f, 0.5f);
		});
		EraFourHold.after(p, SUIT, STOMP_FALL + 14, q -> Nanites.giveBack(q, "stomp"));
		return true;
	}

	static boolean reactors(ServerPlayer p) {
		if (!ready(p, REACTORS_NANITES, false)) {
			return false;
		}
		int all = REACTORS_CHARGE + REACTOR_SHOTS * REACTORS_EVERY;
		EraFourCommon.form(p, NaniteForm.REACTORS, REACTORS_NANITES, all + 5, Vec3.ZERO);
		EraFourHold.busy(p, all);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, all);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.3f);
		for (int i = 0; i < REACTOR_SHOTS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, REACTORS_CHARGE + i * REACTORS_EVERY, q -> {
				List<LivingEntity> on = EraOneMk34Access.frontTargets(q, REACTORS_RANGE, 16).stream().filter(q::hasLineOfSight).limit(REACTOR_SHOTS).toList();
				Vec3 from = reactor(q, n);
				LivingEntity t = on.isEmpty() ? null : on.get(n % on.size());
				Vec3 to = t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(q, REACTORS_RANGE), d = to.subtract(from);
				if (t != null) {
					EraOneMk34Access.hit(q, t, REACTOR_DAMAGE);
				}
				EraFourWorld.rail(q, from, d, d.length(), 7, GOLD);
				EraFourWorld.pop(q, to, 0.8, GOLD);
				EraOneMk34Access.sound(q, IronManSounds.REPULSOR_CHARGED_BLAST, 0.8f, 1.0f + 0.08f * n);
			});
		}
		return true;
	}

	/** Where reactor {@code n} of the eight behind his shoulders is. */
	private static Vec3 reactor(ServerPlayer p, int n) {
		Vec3 look = Vec3.directionFromRotation(0, p.yBodyRot), right = EraOneMk34Access.rightOf(p, look);
		double a = Math.PI * 2 * n / REACTOR_SHOTS;
		return p.position().add(0, 1.35 * p.getScale() + Math.cos(a) * 1.05, 0).add(right.scale(Math.sin(a) * 1.05)).add(look.scale(-0.35));
	}

	// ================================================================== the wheel

	static boolean orbital(ServerPlayer p) {
		if (!EraFourGodkiller.free(p) || Nanites.empty(p, SUIT)) {
			return false;
		}
		Vec3 at = spot(p, ORBITAL_RANGE);
		EraFourWorld.column(p, at, ORBITAL_WAIT, ORBITAL_RADIUS, 0xFF9A50);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_DARTS, 14);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.6f);
		EraFourHold.after(p, SUIT, ORBITAL_WAIT, q -> {
			for (LivingEntity e : EraOneMk34Access.around(q, at.add(0, 1.5, 0), ORBITAL_RADIUS)) {
				if (EraOneMk34Access.hit(q, e, ORBITAL_DAMAGE)) {
					EraOneMk34Access.shove(e, at, 1.2, 0.5);
				}
			}
			EraOneMk34Access.groundRing(q.serverLevel(), at, ORBITAL_RADIUS, 60);
			EraOneMk34Access.soundAt(q.serverLevel(), at, SoundEvents.GENERIC_EXPLODE, 1.5f, 0.6f);
			EraOneMk34Access.soundAt(q.serverLevel(), at, SoundEvents.TRIDENT_THUNDER, 1.0f, 0.7f);
		});
		return true;
	}

	static boolean hands(ServerPlayer p) {
		S s = state(p);
		if (s.hands > 0 || !ready(p, HANDS_NANITES, false)) {
			return false;
		}
		Nanites.borrow(p, "hands", HANDS_NANITES);
		s.hands = HANDS_TICKS;
		s.sinceBlow = HANDS_EVERY;
		EraFourWorld.hands(p, HANDS_TICKS, GOLD);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.8f);
		return true;
	}

	/** Are the Giant Hands out ({@code EraFourWorld})? */
	public static boolean handsOut(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.hands > 0;
	}

	/** They do what his own hands do: every swing of his is a blow of theirs. */
	private static void handsTick(ServerPlayer p, S s) {
		s.sinceBlow++;
		boolean swings = p.swinging;
		if (swings && !s.swung && s.sinceBlow >= HANDS_EVERY) {
			s.sinceBlow = 0;
			for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), HANDS_REACH, HANDS_HALF_ANGLE)) {
				if (p.hasLineOfSight(e) && EraOneMk34Access.hit(p, e, HANDS_DAMAGE)) {
					EraOneMk34Access.shove(e, p.position(), 0.6, 0.12);
				}
			}
			EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.0f, 0.5f);
		}
		s.swung = swings;
		if (--s.hands == 0) {
			Nanites.giveBack(p, "hands");
			EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.0f);
		}
	}

	static boolean lance(ServerPlayer p) {
		if (!ready(p, LANCE_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.STAR_LANCE, LANCE_NANITES, 12, Vec3.ZERO);
		EraFourHold.busy(p, 10);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 14);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.9f, 0.7f);
		EraFourHold.after(p, SUIT, 7, q -> {
			Vec3 from = EraOneMk34Access.palm(q).add(0, 0.3, 0);
			EraFourWorld.starLance(q, from, aim(q, from, LANCE_RANGE), LANCE_RANGE, LANCE_DAMAGE, GOLD);
			EraOneMk34Access.sound(q, SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.6f);
		});
		return true;
	}

	static boolean crush(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, CRUSH_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!EraFourGodkiller.free(p) || Nanites.empty(p, SUIT)) {
			return false;
		}
		Vec3 at = t.position();
		EraFourWorld.crush(p, at, CRUSH_TICKS + 4, CRUSH_RADIUS);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 20);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.5f);
		for (int i = 1; i <= CRUSH_TICKS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, i, q -> squeeze(q, at, n));
		}
		return true;
	}

	private static void squeeze(ServerPlayer p, Vec3 at, int n) {
		boolean blow = n % (CRUSH_TICKS / 4) == 0;
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), CRUSH_RADIUS)) {
			if (!EraFourCommon.immovable(e) && !(e instanceof Player)) { // drawn in and pressed down, never lifted
				Vec3 d = at.subtract(e.position());
				e.setDeltaMovement(d.x * 0.12, Math.min(-0.3, e.getDeltaMovement().y), d.z * 0.12);
				e.hurtMarked = true;
			}
			if (blow) {
				EraOneMk34Access.hit(p, e, n == CRUSH_TICKS ? CRUSH_LAST : CRUSH_DAMAGE);
			}
		}
		if (blow) {
			EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.ANVIL_LAND, 0.6f, 0.5f);
		}
	}

	static boolean lightning(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, LIGHTNING_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!EraFourGodkiller.free(p) || Nanites.empty(p, SUIT)) {
			return false;
		}
		Set<LivingEntity> done = new HashSet<>();
		LivingEntity from = p;
		float damage = LIGHTNING_DAMAGE;
		for (int i = 0; i <= LIGHTNING_JUMPS && t != null; i++) {
			done.add(t);
			EraOneMk34Access.hit(p, t, damage);
			EraFourWorld.lightning(p, from, t, 16);
			Vec3 c = EraOneMk34Access.centre(t);
			p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.3, 0.5, 0.3, 0.3);
			damage *= LIGHTNING_KEEP;
			from = t;
			t = BleedingEdgeArsenal.next(p, c, LIGHTNING_JUMP, done);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_DARTS, 14);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.5f);
		return true;
	}

	static boolean ring(ServerPlayer p) {
		if (!EraFourGodkiller.free(p) || Nanites.empty(p, SUIT)) {
			return false;
		}
		EraFourWorld.shockRing(p, EraOneMk34Access.groundAt(p, p.position()), RING_RADIUS, RING_TICKS, RING_DAMAGE, GOLD);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, 14);
		EraOneMk34Access.sound(p, IronManSounds.SONIC_CLAP, 1.2f, 0.6f);
		return true;
	}

	static boolean meteors(ServerPlayer p) {
		if (!ready(p, METEORS_NANITES, true)) {
			return false;
		}
		Vec3 at = spot(p, METEORS_RANGE);
		state(p);
		Nanites.borrow(p, "meteors", METEORS_NANITES);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 20);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.5f);
		for (int i = 0; i < METEORS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 4 + i * METEORS_EVERY, q -> {
				double a = n * 2.4, r = n == 0 ? 0 : METEORS_SPREAD * Math.sqrt(n / (double) METEORS);
				Vec3 to = EraOneMk34Access.groundAt(q, at.add(Math.cos(a) * r, 1.5, Math.sin(a) * r));
				EraFourWorld.meteor(q, to, METEOR_DAMAGE, METEOR_SPLASH, METEOR_RADIUS);
			});
		}
		EraFourHold.after(p, SUIT, 14 + METEORS * METEORS_EVERY, q -> Nanites.giveBack(q, "meteors"));
		return true;
	}

	static boolean overdrive(ServerPlayer p) {
		S s = state(p);
		if (Nanites.empty(p, SUIT) || EraFourHold.boosted(p) || s.slowUntil > p.level().getGameTime()) {
			return false;
		}
		EraFourHold.boost(p, OVERDRIVE_BOOST, OVERDRIVE_TICKS);
		s.slowUntil = p.level().getGameTime() + OVERDRIVE_TICKS + OVERDRIVE_SLOW_TICKS;
		EraFourWorld.aura(p, OVERDRIVE_TICKS, 0xFFFFFF);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 14);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.2f, 0.9f);
		return true;
	}

	/** The reactors' recharge ({@code EraThreeCommon.regenFactor}): slow while they cool down from an overdrive. */
	static float regen(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.slowUntil > p.level().getGameTime() && !EraFourHold.boosted(p) ? OVERDRIVE_REGEN : 1f;
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.hands = 0;
		}
		for (String part : new String[] { "hands", "stomp", "meteors" }) {
			Nanites.giveBack(p, part);
		}
	}

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return;
		}
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			release(p);
			long slow = s.slowUntil;
			forget(p);
			if (slow > p.level().getGameTime()) {
				state(p).slowUntil = slow; // taking it off does not cool the reactors
			}
			return;
		}
		if (s.hands > 0) {
			handsTick(p, s);
		}
	}
}
