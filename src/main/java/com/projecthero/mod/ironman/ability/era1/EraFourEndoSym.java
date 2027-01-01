package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the Mk XVIII Endo-Sym, liquid metal (docs/IRONMAN_ERA4_PLAN.md). Nanites a hit knocks off lie on the ground and crawl
 * back to a wearer who stays close. Here: that, Liquid Lash (wheel), X Slipstream / Splash Step, hold C Reactor Overload and Sneak+C Liquid Spikes; the rest:
 * {@link EndoSymMoves} and {@link EndoSymArsenal}.
 */
public final class EraFourEndoSym {
	public static final String SUIT = "mark_18";
	public static final String SLIP_ID = "e4mk18_slipstream";
	public static final String SPLASH_ID = "e4mk18_splash_step";
	public static final String OVERLOAD_ID = "e4mk18_reactor_overload";
	public static final String SPIKES_ID = "e4mk18_liquid_spikes";

	/** The share of the nanites a hit knocks off that falls to the ground alive. */
	public static final float SPILL_SHARE = 0.4f;
	public static final double SPILL_REACH = 10.0, SPILL_SPEED = 0.16;
	public static final int SPILL_TICKS = 200, SPILL_WAIT = 20, SPILLS_MAX = 6;

	public static final float LASH_DAMAGE = 28f, LASH_NANITES = 120f, LASH_ENERGY = 16f;
	public static final int LASH_TARGETS = 5, LASH_TICKS = 12, LASH_COOLDOWN_TICKS = 60;
	public static final double LASH_RANGE = 10.0;

	public static final double SLIP_BLOCKS = 16.0, SLIP_SPEED = 1.5, SLIP_WIDTH = 1.4;
	public static final float SLIP_DAMAGE = 18f, SLIP_ENERGY = 14f;
	public static final int SLIP_COOLDOWN_TICKS = 90;

	public static final float SPLASH_DAMAGE = 24f, SPLASH_ENERGY = 18f;
	public static final double SPLASH_RADIUS = 5.0;
	public static final int SPLASH_COOLDOWN_TICKS = 120, SPLASH_MAX_TICKS = 60;

	public static final float SPIKES_DAMAGE = 34f, SPIKES_NANITES = 120f, SPIKES_USES = 40f, SPIKES_ENERGY = 26f;
	public static final double SPIKES_RADIUS = 6.0;
	public static final int SPIKES_TICKS = 24, SPIKES_HIT_AT = 3, SPIKES_COOLDOWN_TICKS = 200;

	static final DustParticleOptions LIQUID = new DustParticleOptions(new org.joml.Vector3f(0.78f, 0.84f, 0.9f), 1.2f);

	/** Nanites on the ground. */
	private static final class Spill {
		Vec3 at;
		float amount;
		int age;
	}

	private static final class S {
		int spikes, splash;
		Vec3 at = Vec3.ZERO;
		final List<Spill> spills = new ArrayList<>();
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourEndoSym() {
	}

	static void init() {
		EndoSymMoves.init();
		EraOneMk3Moves.tap(SLIP_ID, (p, suit, m) -> slip(p));
		EraOneMk3Moves.tap(SPLASH_ID, (p, suit, m) -> splash(p));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(SPIKES_ID, SPIKES_COOLDOWN_TICKS, SPIKES_DAMAGE, Items.POINTED_DRIPSTONE, SPIKES_ENERGY), (p, pressed) -> {
			if (pressed && spikes(p)) {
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

	// ================================================================== the nanites that fell off

	/** From {@link Nanites}: a hit destroyed {@code amount} of this suit's nanites; some of them only fell off. */
	public static void spilled(ServerPlayer p, float amount) {
		if (amount < 2f) {
			return;
		}
		S s = state(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add((p.getRandom().nextDouble() - 0.5) * 4, 0.3, (p.getRandom().nextDouble() - 0.5) * 4));
		Spill puddle = s.spills.size() < SPILLS_MAX ? null : s.spills.get(s.spills.size() - 1);
		if (puddle == null) {
			puddle = new Spill();
			puddle.at = at;
			s.spills.add(puddle);
		}
		puddle.amount += amount * SPILL_SHARE;
		puddle.age = 0;
	}

	/** How many nanites lie on the ground (gametests). */
	public static float onTheGround(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s == null ? 0f : (float) s.spills.stream().mapToDouble(x -> x.amount).sum();
	}

	private static void spillTick(ServerPlayer p, S s) {
		for (var it = s.spills.iterator(); it.hasNext();) {
			Spill x = it.next();
			Vec3 to = p.position().subtract(x.at);
			if (++x.age > SPILL_TICKS || to.lengthSqr() > 40 * 40) {
				it.remove(); // left behind for too long
				continue;
			}
			if (x.age > SPILL_WAIT && to.length() < SPILL_REACH) {
				x.at = x.at.add(to.normalize().scale(Math.min(to.length(), SPILL_SPEED)));
				if (to.length() < 1.0) {
					Nanites.add(p, x.amount);
					EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH_SMALL, 0.4f, 1.6f);
					it.remove();
					continue;
				}
			}
			if (x.age % 4 == 0) {
				p.serverLevel().sendParticles(LIQUID, x.at.x, x.at.y + 0.08, x.at.z, 3, 0.18, 0.02, 0.18, 0);
			}
		}
	}

	// ================================================================== Liquid Lash

	static boolean lash(ServerPlayer p) {
		if (EndoSymArsenal.tooBig(p) || !EraFourHold.free(p) || !Nanites.can(p, LASH_NANITES, false)) {
			return false;
		}
		int n = 0;
		Vec3 reach = null;
		for (LivingEntity e : EraOneMk34Access.frontTargets(p, LASH_RANGE, 16)) {
			if (n >= LASH_TARGETS || !p.hasLineOfSight(e)) {
				continue;
			}
			Vec3 from = n % 2 == 0 ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p), c = EraOneMk34Access.centre(e);
			EraOneMk34Access.line(p.serverLevel(), from, c, LIQUID, 4);
			reach = reach == null ? c : reach;
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, LASH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.4, 0.15);
			}
			n++;
		}
		EraFourCommon.form(p, NaniteForm.LASH, LASH_NANITES, LASH_TICKS, reach != null ? reach : p.getEyePosition().add(p.getLookAngle().scale(LASH_RANGE)));
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 10);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 0.8f, 0.8f);
		return true;
	}

	// ================================================================== X

	private static boolean slip(ServerPlayer p) {
		EraFourCommon.form(p, NaniteForm.WAVE, 0f, 16, Vec3.ZERO);
		EraThreeDash.start(p, SUIT, SLIP_BLOCKS, SLIP_SPEED, IronManAbilityFx.DASH, (q, a, b, dir, hit) -> {
			for (LivingEntity e : EraOneMk34Access.along(q, a.add(0, 0.7, 0), b.add(dir.scale(0.8)).add(0, 0.7, 0), SLIP_WIDTH)) {
				if (hit.add(e.getId())) {
					EraOneMk34Access.hit(q, e, SLIP_DAMAGE);
				}
			}
			q.serverLevel().sendParticles(LIQUID, a.x, a.y + 0.1, a.z, 8, 0.4, 0.05, 0.4, 0);
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 0.8f, 0.8f);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_SPLASH, 0.7f, 1.4f);
		return true;
	}

	private static boolean splash(ServerPlayer p) {
		S s = state(p);
		if (s.splash > 0) {
			return false;
		}
		Vec3 look = p.getLookAngle();
		s.splash = 1;
		EraOneMk34Access.launch(p, new Vec3(look.x * 1.1, 0.75 + Math.max(0, look.y) * 0.4, look.z * 1.1));
		EraOneMk34Access.sound(p, SoundEvents.SLIME_JUMP, 1.0f, 0.7f);
		return true;
	}

	private static void splashTick(ServerPlayer p, S s) {
		p.resetFallDistance();
		if (++s.splash > SPLASH_MAX_TICKS || p.getAbilities().flying && s.splash > 20) {
			s.splash = 0;
			return;
		}
		if (s.splash < 6 || !p.onGround() && !p.isInWater()) {
			return;
		}
		s.splash = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, p.position(), SPLASH_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, SPLASH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.9, 0.4);
			}
		}
		EraOneMk34Access.ring(p.serverLevel(), p.position().add(0, 0.2, 0), SPLASH_RADIUS, LIQUID, 40);
		EraOneMk34Access.ring(p.serverLevel(), p.position().add(0, 0.3, 0), SPLASH_RADIUS * 0.5, LIQUID, 20);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0f, 0.9f);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_BLOCK_FALL, 1.0f, 0.6f);
	}

	// ================================================================== C and Sneak+C

	private static boolean spikes(ServerPlayer p) {
		S s = state(p);
		if (s.spikes > 0 || !EraFourHold.free(p) || !Nanites.can(p, SPIKES_NANITES, true)) {
			return false;
		}
		s.at = EraOneMk34Access.groundAt(p, p.position());
		EraFourCommon.form(p, NaniteForm.SPIKES, SPIKES_NANITES, SPIKES_TICKS, s.at);
		s.spikes = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 1.0f, 0.5f);
		return true;
	}


	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.spikes = 0;
		}
	}

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return;
		}
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			release(p);
			forget(p);
			return;
		}
		spillTick(p, s);
		if (s.spikes > 0 && s.spikes++ == SPIKES_HIT_AT) {
			s.spikes = 0;
			Nanites.loseFrom(p, EraFourCommon.FORM, SPIKES_USES);
			EraFourCommon.spikesHit(p, s.at, SPIKES_RADIUS, SPIKES_DAMAGE);
		}
		if (s.splash > 0) {
			splashTick(p, s);
		}
	}
}
