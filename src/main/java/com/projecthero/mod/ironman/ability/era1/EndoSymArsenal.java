package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XVIII's held G and Z and eight more wheel weapons, everything living metal can be thrown, stretched or hardened into. */
public final class EndoSymArsenal {
	static final String SUIT = EraFourEndoSym.SUIT;
	public static final String CLAWS_ID = "e4mk18_claw_frenzy", VOLLEY_ID = "e4mk18_liquid_volley";
	/** Its metal, and its light (red while it is angry). */
	static final int METAL = 0xD4DCE6, RED = 0xFF3A2A;

	public static final int CLAWS_SWIPES = 8, CLAWS_EVERY = 3, CLAWS_COOLDOWN_TICKS = 140;
	public static final float CLAW_DAMAGE = 7f, CLAW_LAST = 16f, CLAWS_NANITES = 120f, CLAWS_ENERGY = 22f;
	public static final double CLAWS_REACH = 4.8, CLAWS_HALF_ANGLE = 50.0;

	/** Each blob does 4, sticks, and bursts into spikes for 6, 3 to whoever stands next to it. */
	public static final int VOLLEY_BLOBS = 8, VOLLEY_COOLDOWN_TICKS = 200, BLOB_FUSE = 24;
	public static final float BLOB_DAMAGE = 4f, BLOB_BURST = 6f, BLOB_SPLASH = 3f, VOLLEY_NANITES = 100f, VOLLEY_ENERGY = 24f;
	public static final double VOLLEY_RANGE = 32.0, BLOB_RADIUS = 2.0;

	public static final float GRAB_DAMAGE = 24f, GRAB_NANITES = 150f, GRAB_ENERGY = 20f;
	public static final double GRAB_RANGE = 14.0;
	public static final int GRAB_TARGETS = 3, GRAB_TICKS = 16, GRAB_COOLDOWN_TICKS = 180;

	public static final float SPIKE_DAMAGE = 26f, SPIKE_NANITES = 40f, SPIKE_ENERGY = 10f;
	public static final double SPIKE_RANGE = 40.0;
	public static final int SPIKE_COOLDOWN_TICKS = 50;

	public static final float BLADE_DAMAGE = 9f, BLADE_NANITES = 120f, BLADE_ENERGY = 26f;
	public static final double BLADE_RANGE = 16.0;
	public static final int BLADE_TICKS = 160, BLADE_EVERY = 14, BLADE_COOLDOWN_TICKS = 400;

	public static final float SMOTHER_DAMAGE = 5f, SMOTHER_NANITES = 100f, SMOTHER_ENERGY = 20f;
	public static final double SMOTHER_RANGE = 18.0;
	public static final int SMOTHER_TICKS = 100, SMOTHER_EVERY = 10, SMOTHER_COOLDOWN_TICKS = 260;

	public static final float HAMMER_DAMAGE = 38f, HAMMER_NANITES = 160f, HAMMER_ENERGY = 20f;
	public static final double HAMMER_RADIUS = 4.5, HAMMER_AHEAD = 3.5;
	public static final int HAMMER_HIT_AT = 9, HAMMER_COOLDOWN_TICKS = 140;

	public static final float RAIN_DAMAGE = 7f, RAIN_NANITES = 200f, RAIN_ENERGY = 28f;
	public static final double RAIN_RANGE = 32.0, RAIN_RADIUS = 5.0;
	public static final int RAIN_HITS = 6, RAIN_EVERY = 10, RAIN_COOLDOWN_TICKS = 320;

	public static final float MIND_DAMAGE = 16f, MIND_ENERGY = 24f;
	public static final double MIND_RANGE = 12.0, MIND_HALF_ANGLE = 32.0;
	public static final int MIND_STUN_TICKS = 40, MIND_COOLDOWN_TICKS = 240;

	public static final float ANGER_BOOST = 1.35f, ANGER_LOSS = 1.5f, ANGER_ENERGY = 30f;
	public static final int ANGER_TICKS = 160, ANGER_COOLDOWN_TICKS = 600;

	/** Numbers only: what the Living Blade and Smother have borrowed, and for how long. */
	private static final class S {
		int blade, smother;
		int held = -1;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EndoSymArsenal() {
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
		return EraFourHold.free(p) && Nanites.can(p, nanites, big);
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return (t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, range)).subtract(from).normalize();
	}

	/** Can it be dragged about? Bosses and players can't. */
	private static boolean loose(LivingEntity e) {
		return !EraFourCommon.immovable(e) && !(e instanceof Player);
	}

	// ================================================================== G and Z held

	static boolean claws(ServerPlayer p) {
		if (!ready(p, CLAWS_NANITES, false)) {
			return false;
		}
		int all = 4 + CLAWS_SWIPES * CLAWS_EVERY;
		EraFourCommon.form(p, NaniteForm.CLAWS, CLAWS_NANITES, all + 5, Vec3.ZERO);
		EraFourHold.busy(p, all);
		for (int i = 0; i < CLAWS_SWIPES; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 4 + i * CLAWS_EVERY, q -> swipe(q, n));
		}
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.6f);
		return true;
	}

	private static void swipe(ServerPlayer p, int n) {
		boolean last = n == CLAWS_SWIPES - 1;
		Vec3 look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), look, CLAWS_REACH, CLAWS_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, last ? CLAW_LAST : CLAW_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), last ? 0.9 : 0.05, last ? 0.35 : 0.02);
			}
		}
		Vec3 at = p.getEyePosition().add(look.scale(2.4)).add(EraOneMk34Access.rightOf(p, look).scale(n % 2 == 0 ? 0.5 : -0.5)).add(0, -0.3, 0);
		p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, last ? 2 : 1, 0.2, 0.2, 0.2, 0);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, last ? 0.8f : 1.3f + 0.05f * n);
	}

	static boolean volley(ServerPlayer p) {
		if (!ready(p, VOLLEY_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.VOLLEY, VOLLEY_NANITES, 6 + VOLLEY_BLOBS * 2 + NaniteForm.GROW_TICKS, Vec3.ZERO);
		EraFourHold.busy(p, 4 + VOLLEY_BLOBS * 2);
		for (int i = 0; i < VOLLEY_BLOBS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 4 + i * 2, q -> {
				List<LivingEntity> on = EraOneMk34Access.frontTargets(q, VOLLEY_RANGE, 16).stream().filter(q::hasLineOfSight).limit(4).toList();
				Vec3 from = n % 2 == 0 ? EraOneMk34Access.palm(q) : EraOneMk34Access.leftPalm(q);
				Vec3 dir = on.isEmpty() ? aim(q, from, VOLLEY_RANGE).add((q.getRandom().nextDouble() - 0.5) * 0.12, 0.03, (q.getRandom().nextDouble() - 0.5) * 0.12)
						: EraOneMk34Access.centre(on.get(n % on.size())).subtract(from);
				EraFourWorld.blob(q, from.add(dir.normalize().scale(1.2)), dir.normalize(), VOLLEY_RANGE, BLOB_DAMAGE, BLOB_BURST, BLOB_SPLASH, BLOB_RADIUS, BLOB_FUSE, METAL);
				EraOneMk34Access.sound(q, SoundEvents.SLIME_JUMP_SMALL, 0.8f, 0.9f + 0.05f * n);
			});
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, 22);
		return true;
	}

	// ================================================================== the wheel

	static boolean grab(ServerPlayer p) {
		List<LivingEntity> on = EraOneMk34Access.frontTargets(p, GRAB_RANGE, 16).stream().filter(p::hasLineOfSight).limit(GRAB_TARGETS).toList();
		if (on.isEmpty()) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!ready(p, GRAB_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GRAB, GRAB_NANITES, GRAB_TICKS + 6, Vec3.ZERO);
		EraFourHold.busy(p, GRAB_TICKS);
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity e : on) {
			ids.add(e.getId());
			EraFourWorld.tendril(p, e, GRAB_TICKS + 2, METAL);
		}
		for (int t = 3; t < GRAB_TICKS; t++) {
			EraFourHold.after(p, SUIT, t, q -> drag(q, ids));
		}
		EraFourHold.after(p, SUIT, GRAB_TICKS, q -> slam(q, ids));
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, GRAB_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.7f);
		return true;
	}

	/** Where the tendrils bring them together. */
	private static Vec3 knot(ServerPlayer p) {
		Vec3 f = EraOneMk1Moves.flatLook(p);
		return p.position().add(f.scale(4.0)).add(0, 1.4, 0);
	}

	private static void drag(ServerPlayer p, List<Integer> ids) {
		Vec3 to = knot(p);
		for (int id : ids) {
			if (p.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive() && loose(e)) {
				Vec3 d = to.subtract(e.position());
				e.setDeltaMovement(d.length() < 0.8 ? d.scale(0.4) : d.normalize().scale(Math.min(1.1, 0.25 + d.length() * 0.18)));
				e.hurtMarked = true;
				e.resetFallDistance();
			}
		}
	}

	private static void slam(ServerPlayer p, List<Integer> ids) {
		for (int id : ids) {
			if (p.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				EraOneMk34Access.hit(p, e, GRAB_DAMAGE);
				if (loose(e)) {
					e.setDeltaMovement(0, -1.2, 0);
					e.hurtMarked = true;
				}
			}
		}
		EraFourWorld.pop(p, knot(p), 1.8, METAL);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_BLOCK_FALL, 1.0f, 0.6f);
	}

	static boolean spike(ServerPlayer p) {
		if (!ready(p, SPIKE_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.SPIKE_ARM, SPIKE_NANITES, 12, Vec3.ZERO);
		Vec3 from = EraOneMk34Access.palm(p), dir = aim(p, from, SPIKE_RANGE);
		EraFourWorld.spike(p, from.add(dir.scale(0.8)), dir, SPIKE_RANGE, SPIKE_DAMAGE, METAL);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_DARTS, 10);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0f, 1.3f);
		return true;
	}

	static boolean blade(ServerPlayer p) {
		S s = state(p);
		if (s.blade > 0 || !ready(p, BLADE_NANITES, false)) {
			return false;
		}
		Nanites.borrow(p, "blade", BLADE_NANITES);
		s.blade = BLADE_TICKS;
		EraFourWorld.livingBlade(p, p.getEyePosition().add(p.getLookAngle().scale(1.2)), BLADE_TICKS, METAL);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, IronManSounds.BLADE_EXTEND, 1.0f, 1.2f);
		return true;
	}

	/** Is the Living Blade still out ({@code EraFourWorld})? */
	public static boolean bladeOut(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.blade > 0;
	}

	/** Is somebody still wrapped up? */
	public static boolean smothering(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.smother > 0;
	}

	static boolean smother(ServerPlayer p) {
		S s = state(p);
		LivingEntity t = EraOneMk34Access.target(p, SMOTHER_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (s.smother > 0 || !ready(p, SMOTHER_NANITES, false)) {
			return false;
		}
		Nanites.borrow(p, "smother", SMOTHER_NANITES);
		s.smother = SMOTHER_TICKS;
		s.held = t.getId();
		EraFourWorld.tendril(p, t, 8, METAL);
		EraFourWorld.smother(p, t, SMOTHER_TICKS, METAL);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.5f);
		return true;
	}

	private static void smotherTick(ServerPlayer p, S s) {
		LivingEntity e = p.serverLevel().getEntity(s.held) instanceof LivingEntity l && l.isAlive() ? l : null;
		if (e == null || --s.smother <= 0) {
			s.smother = 0;
			Nanites.giveBack(p, "smother");
			EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 0.8f, 1.2f);
			return;
		}
		if (s.smother % SMOTHER_EVERY == 0) {
			EraOneMk34Access.hit(p, e, SMOTHER_DAMAGE);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, loose(e) ? 4 : 1, false, false, true), p);
			EraOneMk34Access.soundAt(p.serverLevel(), e.position(), SoundEvents.SLIME_SQUISH_SMALL, 0.7f, 0.7f);
		}
	}

	static boolean hammer(ServerPlayer p) {
		if (!ready(p, HAMMER_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.BIG_HAMMER, HAMMER_NANITES, HAMMER_HIT_AT + 10, Vec3.ZERO);
		EraFourHold.busy(p, HAMMER_HIT_AT + 4);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 1.0f, 0.5f);
		EraFourHold.after(p, SUIT, HAMMER_HIT_AT, q -> {
			Vec3 at = EraOneMk34Access.groundAt(q, q.position().add(EraOneMk1Moves.flatLook(q).scale(HAMMER_AHEAD)));
			for (LivingEntity e : EraOneMk34Access.around(q, at.add(0, 0.8, 0), HAMMER_RADIUS)) {
				if (EraOneMk34Access.hit(q, e, HAMMER_DAMAGE)) {
					EraOneMk34Access.shove(e, at, 0.7, 0.6);
				}
			}
			EraOneMk34Access.groundRing(q.serverLevel(), at, HAMMER_RADIUS, 40);
			EraFourWorld.pop(q, at.add(0, 0.4, 0), HAMMER_RADIUS * 0.8, METAL);
			EraOneMk34Access.sound(q, IronManSounds.CLAP_CLANG, 1.2f, 0.5f);
			EraOneMk34Access.sound(q, SoundEvents.ANVIL_LAND, 0.6f, 0.6f);
		});
		return true;
	}

	static boolean rain(ServerPlayer p) {
		if (!ready(p, RAIN_NANITES, true)) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, RAIN_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, RAIN_RANGE));
		int all = 10 + RAIN_HITS * RAIN_EVERY;
		EraFourCommon.form(p, NaniteForm.SCATTER, RAIN_NANITES, all, at);
		EraFourWorld.rain(p, at, all + 6, RAIN_RADIUS, METAL);
		for (int i = 0; i < RAIN_HITS; i++) {
			EraFourHold.after(p, SUIT, 12 + i * RAIN_EVERY, q -> {
				for (LivingEntity e : EraOneMk34Access.around(q, at.add(0, 0.8, 0), RAIN_RADIUS)) {
					EraOneMk34Access.hit(q, e, RAIN_DAMAGE);
				}
				EraOneMk34Access.soundAt(q.serverLevel(), at, SoundEvents.TRIDENT_HIT_GROUND, 0.8f, 1.5f);
			});
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 16);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_JUMP, 1.0f, 0.6f);
		return true;
	}

	static boolean mind(ServerPlayer p) {
		if (!EraFourHold.free(p) || Nanites.empty(p, SUIT)) {
			return false;
		}
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, MIND_RANGE, MIND_HALF_ANGLE)) {
			if (p.hasLineOfSight(e) && EraOneMk34Access.hit(p, e, MIND_DAMAGE)) {
				EraFourExtremis.stun(p, e, MIND_STUN_TICKS, MIND_STUN_TICKS / 2);
				Vec3 c = e.getEyePosition();
				p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.1);
			}
		}
		EraFourWorld.waves(p, eye.add(look.scale(0.6)), look, MIND_RANGE, RED);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 12);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.8f);
		return true;
	}

	static boolean anger(ServerPlayer p) {
		if (Nanites.empty(p, SUIT) || EraFourHold.boosted(p)) {
			return false;
		}
		EraFourHold.boost(p, ANGER_BOOST, ANGER_TICKS);
		EraFourWorld.aura(p, ANGER_TICKS, RED);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 14);
		EraOneMk34Access.sound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 1.3f);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.0f, 0.7f);
		return true;
	}

	/** How much more a hit knocks off: an angry suit takes less care of itself ({@code Nanites.pay}). */
	public static float loss(ServerPlayer p) {
		return EraFourHold.boosted(p) ? ANGER_LOSS : 1f;
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.blade = s.smother = 0;
			Nanites.giveBack(p, "blade");
			Nanites.giveBack(p, "smother");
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
		if (s.blade > 0 && --s.blade == 0) {
			Nanites.giveBack(p, "blade");
			EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 0.8f, 1.2f);
		}
		if (s.smother > 0) {
			smotherTick(p, s);
		}
	}
}
