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
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the Mk XVIII Endo-Sym, liquid metal (docs/IRONMAN_ERA4_PLAN.md). Nanites a hit knocks off lie on the ground and crawl
 * back to a wearer who stays close. G Liquid Lash / Swarm, X Slipstream / Splash Step, C tap Absorb / hold Reactor Overload, Sneak+C
 * Liquid Spikes, V Hybrid Shield and Liquid Copy.
 */
public final class EraFourEndoSym {
	public static final String SUIT = "mark_18";
	public static final String LASH_ID = "e4mk18_liquid_lash";
	public static final String SWARM_ID = "e4mk18_swarm";
	public static final String SLIP_ID = "e4mk18_slipstream";
	public static final String SPLASH_ID = "e4mk18_splash_step";
	public static final String C_ID = "e4mk18_absorb";
	public static final String OVERLOAD_ID = "e4mk18_reactor_overload";
	public static final String SPIKES_ID = "e4mk18_liquid_spikes";

	/** The share of the nanites a hit knocks off that falls to the ground alive. */
	public static final float SPILL_SHARE = 0.4f;
	public static final double SPILL_REACH = 10.0, SPILL_SPEED = 0.16;
	public static final int SPILL_TICKS = 200, SPILL_WAIT = 20, SPILLS_MAX = 6;

	public static final float LASH_DAMAGE = 28f, LASH_NANITES = 120f, LASH_ENERGY = 16f;
	public static final int LASH_TARGETS = 5, LASH_TICKS = 12, LASH_COOLDOWN_TICKS = 60;
	public static final double LASH_RANGE = 10.0;

	public static final float SWARM_DAMAGE = 8f, SWARM_NANITES = 450f, SWARM_ENERGY = 60f;
	public static final int SWARM_TICKS = 100, SWARM_EVERY = 10, SWARM_TARGETS = 4, SWARM_COOLDOWN_TICKS = 700;
	public static final double SWARM_RANGE = 24.0;

	public static final double SLIP_BLOCKS = 16.0, SLIP_SPEED = 1.5, SLIP_WIDTH = 1.4;
	public static final float SLIP_DAMAGE = 18f, SLIP_ENERGY = 14f;
	public static final int SLIP_COOLDOWN_TICKS = 90;

	public static final float SPLASH_DAMAGE = 24f, SPLASH_ENERGY = 18f;
	public static final double SPLASH_RADIUS = 5.0;
	public static final int SPLASH_COOLDOWN_TICKS = 120, SPLASH_MAX_TICKS = 60;

	public static final float ABSORB_DAMAGE = 30f, ABSORB_BACK = 60f, ABSORB_ENERGY = 20f;
	public static final double ABSORB_RANGE = 6.0;
	public static final int ABSORB_HOLD = 14, ABSORB_COOLDOWN_TICKS = 200;

	public static final float SPIKES_DAMAGE = 34f, SPIKES_NANITES = 120f, SPIKES_USES = 40f, SPIKES_ENERGY = 26f;
	public static final double SPIKES_RADIUS = 6.0;
	public static final int SPIKES_TICKS = 24, SPIKES_HIT_AT = 3, SPIKES_COOLDOWN_TICKS = 200;

	public static final float COPY_NANITES = 100f, COPY_ENERGY = 18f;
	public static final int COPY_TICKS = 120, COPY_COOLDOWN_TICKS = 300;

	static final DustParticleOptions LIQUID = new DustParticleOptions(new org.joml.Vector3f(0.78f, 0.84f, 0.9f), 1.2f);

	/** Nanites on the ground. */
	private static final class Spill {
		Vec3 at;
		float amount;
		int age;
	}

	private static final class S {
		int spikes, splash, absorb;
		int held = -1;
		Vec3 at = Vec3.ZERO;
		int swarm; // ticks left
		int copy; // ticks left
		final List<Spill> spills = new ArrayList<>();
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourEndoSym() {
	}

	static void init() {
		EraFourHold.key(SUIT, 2, LASH_ID, EraFourEndoSym::lash, EndoSymArsenal.CLAWS_ID, EndoSymArsenal::claws);
		EraOneMk3Moves.tap(SWARM_ID, (p, suit, m) -> swarm(p));
		EraOneMk3Moves.tap(SLIP_ID, (p, suit, m) -> slip(p));
		EraOneMk3Moves.tap(SPLASH_ID, (p, suit, m) -> splash(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, ABSORB_COOLDOWN_TICKS, ABSORB_ENERGY, EraFourEndoSym::absorb));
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

	// ================================================================== G

	private static boolean lash(ServerPlayer p) {
		if (!EraFourHold.free(p) || !Nanites.can(p, LASH_NANITES, false)) {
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
			if (EraOneMk34Access.hit(p, e, LASH_DAMAGE)) {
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

	/** Shift+G: nearly half of the suit flies off as a cloud; until it is back the rest stops less. */
	private static boolean swarm(ServerPlayer p) {
		S s = state(p);
		if (s.swarm > 0 || !Nanites.can(p, SWARM_NANITES, true)) {
			return false;
		}
		Nanites.borrow(p, "swarm", SWARM_NANITES);
		s.swarm = SWARM_TICKS;
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 16);
		EraOneMk34Access.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.9f, 0.7f);
		return true;
	}

	/** Is this wearer's Swarm out? */
	public static boolean swarming(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.swarm > 0;
	}

	private static void swarmTick(ServerPlayer p, S s) {
		List<LivingEntity> on = EraOneMk34Access.around(p, p.position(), SWARM_RANGE).stream()
				.sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(SWARM_TARGETS).toList();
		if (s.swarm % 5 == 0) {
			for (LivingEntity e : on) {
				Vec3 c = EraOneMk34Access.centre(e);
				p.serverLevel().sendParticles(LIQUID, c.x, c.y, c.z, 12, e.getBbWidth() * 0.6, e.getBbHeight() * 0.35, e.getBbWidth() * 0.6, 0);
			}
		}
		if (s.swarm % SWARM_EVERY == 0) {
			for (LivingEntity e : on) {
				EraOneMk34Access.hit(p, e, SWARM_DAMAGE);
			}
			EraOneMk34Access.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5f, 0.8f);
		}
		if (--s.swarm <= 0) {
			Nanites.giveBack(p, "swarm");
			EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 0.8f, 1.2f);
		}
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

	/** Tap C: holds the enemy on the crosshair, then squeezes 60 nanites out of it. A boss can't be held, only hurt. */
	private static boolean absorb(ServerPlayer p) {
		S s = state(p);
		LivingEntity e = s.absorb > 0 || !EraFourHold.free(p) ? null : EraOneMk34Access.target(p, ABSORB_RANGE);
		if (e == null) {
			if (s.absorb <= 0) {
				Nanites.say(p, "no_hold");
			}
			return false;
		}
		s.absorb = 1;
		s.held = e.getId();
		s.at = e.position();
		if (e instanceof Mob m && !EraFourCommon.immovable(e)) {
			EraOneMk34Access.stun(m, ABSORB_HOLD + 4);
		}
		EraFourCommon.form(p, NaniteForm.LASH, 0f, ABSORB_HOLD + 2, Vec3.ZERO);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.6f);
		return true;
	}

	private static void absorbTick(ServerPlayer p, S s) {
		LivingEntity e = p.serverLevel().getEntity(s.held) instanceof LivingEntity l && l.isAlive() ? l : null;
		if (e == null || e.distanceTo(p) > ABSORB_RANGE + 4) {
			s.absorb = 0;
			return;
		}
		Vec3 c = EraOneMk34Access.centre(e);
		if (s.absorb % 3 == 0) {
			EraOneMk34Access.line(p.serverLevel(), c, EraOneMk34Access.palm(p), LIQUID, 4);
		}
		if (!EraFourCommon.immovable(e)) {
			e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
			e.hurtMarked = true;
		}
		if (++s.absorb > ABSORB_HOLD) {
			s.absorb = 0;
			if (EraOneMk34Access.hit(p, e, ABSORB_DAMAGE)) {
				Nanites.add(p, ABSORB_BACK);
				p.serverLevel().sendParticles(LIQUID, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0);
				EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 1.0f, 0.7f);
			}
		}
	}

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

	// ================================================================== V

	/** Liquid Copy: a double of you made of your own nanites that enemies go for. */
	static boolean copy(ServerPlayer p) {
		S s = state(p);
		if (s.copy > 0 || !Nanites.can(p, COPY_NANITES, false)) {
			return false;
		}
		Vec3 f = EraOneMk1Moves.flatLook(p);
		IronManHoloDecoyEntity image = IronManHoloDecoyEntity.spawnWalking(p.serverLevel(), p, p.position().add(f.scale(1.2)), COPY_TICKS,
				IronManHoloDecoyEntity.STYLE_ENDO_SYM, f, 0.06);
		if (image == null) {
			return false;
		}
		Nanites.borrow(p, "copy", COPY_NANITES);
		s.copy = COPY_TICKS;
		EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 1.0f, 1.2f);
		return true;
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.swarm = s.copy = s.absorb = s.spikes = 0;
			Nanites.giveBack(p, "swarm");
			Nanites.giveBack(p, "copy");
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
		if (s.absorb > 0) {
			absorbTick(p, s);
		}
		if (s.swarm > 0) {
			swarmTick(p, s);
		}
		if (s.copy > 0 && --s.copy == 0) {
			Nanites.giveBack(p, "copy");
		}
	}
}
