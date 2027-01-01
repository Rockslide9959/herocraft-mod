package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XVIII's Living Jaws (held G, v0.18.12) and four of its wheel weapons: Tendril Grab, Living Blade, Smother and Liquid Hammer. */
public final class EndoSymArsenal {
	static final String SUIT = EraFourEndoSym.SUIT;
	public static final String JAWS_ID = "e4mk18_living_jaws";
	/** Its metal, and its light in a fight. */
	static final int METAL = 0xD4DCE6, RED = 0xFF3A2A;

	/** The bite, and what it tears out, which no armour stops; a smaller bite for whoever stands right beside it. */
	public static final float JAWS_BITE_DAMAGE = 24f, JAWS_RIP_DAMAGE = 21f, JAWS_SPLASH = 12f, JAWS_NANITES = 120f, JAWS_ENERGY = 24f;
	/** What that feeds the suit: spare metal and nanites, and the same from a machine or somebody in armour. */
	public static final float JAWS_METAL = 12f, JAWS_METAL_RICH = 20f, JAWS_MENDS = 50f, JAWS_MENDS_RICH = 90f;
	public static final double JAWS_RANGE = 10.0, JAWS_BESIDE = 2.5, JAWS_AIR = 6.5, JAWS_HOLDS = 1.7;
	/** Ticks: it has swollen up and shoots out, bites, tears, and is back inside; the same for a snap at the air. */
	public static final int JAWS_OUT = 7, JAWS_BITE = 11, JAWS_RIP = 23, JAWS_TICKS = 34, JAWS_AIR_TICKS = 25, JAWS_COOLDOWN_TICKS = 180, JAWS_MISS_TICKS = 30;

	public static final float GRAB_DAMAGE = 24f, GRAB_NANITES = 150f, GRAB_ENERGY = 20f;
	public static final double GRAB_RANGE = 14.0;
	public static final int GRAB_TARGETS = 3, GRAB_TICKS = 16, GRAB_COOLDOWN_TICKS = 180;

	public static final float BLADE_DAMAGE = 9f, BLADE_NANITES = 120f, BLADE_ENERGY = 26f;
	public static final double BLADE_RANGE = 16.0;
	public static final int BLADE_TICKS = 160, BLADE_EVERY = 14, BLADE_COOLDOWN_TICKS = 400;

	public static final float SMOTHER_DAMAGE = 5f, SMOTHER_NANITES = 100f, SMOTHER_ENERGY = 20f;
	public static final double SMOTHER_RANGE = 18.0;
	public static final int SMOTHER_TICKS = 100, SMOTHER_EVERY = 10, SMOTHER_COOLDOWN_TICKS = 260;

	public static final float HAMMER_DAMAGE = 38f, HAMMER_NANITES = 160f, HAMMER_ENERGY = 20f;
	public static final double HAMMER_RADIUS = 4.5, HAMMER_AHEAD = 3.5;
	public static final int HAMMER_HIT_AT = 9, HAMMER_COOLDOWN_TICKS = 140;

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
		return !tooBig(p) && EraFourHold.free(p) && Nanites.can(p, nanites, big);
	}

	/** Inside the Hulkbuster Form the arms are too thick for these; says so. */
	static boolean tooBig(ServerPlayer p) {
		if (!EndoSymMoves.big(p)) {
			return false;
		}
		Nanites.say(p, "form_too_big");
		return true;
	}

	/** Can it be dragged about? Bosses and players can't. */
	private static boolean loose(LivingEntity e) {
		return !EraFourCommon.immovable(e) && !(e instanceof Player);
	}

	// ================================================================== G held

	/** A huge head of living metal shoots out of the chest, bites, drags what it bit to the wearer and tears a piece out of it: that feeds the suit. */
	static boolean jaws(ServerPlayer p) {
		if (!ready(p, JAWS_NANITES, false)) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, JAWS_RANGE);
		if (t != null && !p.hasLineOfSight(t)) {
			t = null;
		}
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		Vec3 at = t != null ? EraOneMk34Access.centre(t) : eye.add(look.scale(Math.max(1.0, EraOneMk34Access.wallDistance(p, eye, look, JAWS_AIR) - 0.7)));
		int ticks = t != null ? JAWS_TICKS : JAWS_AIR_TICKS;
		EraFourCommon.form(p, NaniteForm.JAWS, JAWS_NANITES, ticks, at);
		EraFourHold.busy(p, t != null ? JAWS_RIP + 3 : JAWS_BITE + 3);
		EraFourWorld.jaws(p, t, at, ticks, t == null ? EraFourWorld.JAWS_AIR : loose(t) ? EraFourWorld.JAWS_DRAG : EraFourWorld.JAWS_STAND);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_SQUISH, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_SPREAD_A, 1.0f, 0.7f);
		EraFourHold.after(p, SUIT, JAWS_OUT, q -> EraOneMk34Access.sound(q, SoundEvents.RAVAGER_ATTACK, 1.0f, 0.7f));
		if (t == null) { // it snaps at the air: soon ready again, and nothing paid
			EraFourHold.after(p, SUIT, JAWS_BITE, q -> EraOneMk34Access.soundAt(q.serverLevel(), at, SoundEvents.EVOKER_FANGS_ATTACK, 1.0f, 0.8f));
			TonyStark.triggerCooldown(p, SUIT, JAWS_ID, JAWS_MISS_TICKS);
			return false;
		}
		int id = t.getId();
		boolean[] bitten = { false };
		EraFourHold.after(p, SUIT, JAWS_BITE, q -> bitten[0] = bite(q, id));
		for (int i = JAWS_BITE + 1; i < JAWS_RIP; i++) {
			EraFourHold.after(p, SUIT, i, q -> {
				if (bitten[0]) {
					haul(q, id);
				}
			});
		}
		EraFourHold.after(p, SUIT, JAWS_RIP, q -> {
			if (bitten[0]) {
				rip(q, id);
			}
		});
		return true;
	}

	/** Are they still out ({@code EraFourWorld})? */
	public static boolean jawsOut(ServerPlayer p) {
		return NaniteForm.of(p).kind() == NaniteForm.JAWS;
	}

	private static boolean bite(ServerPlayer p, int id) {
		if (!(p.serverLevel().getEntity(id) instanceof LivingEntity e) || !e.isAlive() || e.distanceTo(p) > JAWS_RANGE * 1.6) {
			return false;
		}
		Vec3 c = EraOneMk34Access.centre(e);
		boolean landed = EraOneMk34Access.hit(p, e, JAWS_BITE_DAMAGE);
		for (LivingEntity o : EraOneMk34Access.around(p, c, JAWS_BESIDE)) {
			if (o != e) {
				EraOneMk34Access.hit(p, o, JAWS_SPLASH);
			}
		}
		p.serverLevel().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 24, 0.3, 0.4, 0.3, 0.5);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.EVOKER_FANGS_ATTACK, 1.3f, 0.7f);
		EraOneMk34Access.soundAt(p.serverLevel(), c, IronManSounds.CLAP_CLANG, 0.9f, 0.7f);
		return landed || !e.isAlive(); // (whoever the bite kills is eaten all the same)
	}

	/** In the teeth, and on its way to the wearer. Bosses and players stand where they are. */
	private static void haul(ServerPlayer p, int id) {
		if (!(p.serverLevel().getEntity(id) instanceof LivingEntity e) || !e.isAlive() || !loose(e)) {
			return;
		}
		Vec3 to = p.position().add(EraOneMk1Moves.flatLook(p).scale(JAWS_HOLDS + e.getBbWidth() * 0.5)).add(0, 0.15, 0), d = to.subtract(e.position());
		e.setDeltaMovement(d.length() < 1.0 ? d.scale(0.5) : d.normalize().scale(Math.min(1.5, 0.3 + d.length() * 0.28)));
		e.hurtMarked = true;
		e.resetFallDistance();
	}

	private static void rip(ServerPlayer p, int id) {
		Entity on = p.serverLevel().getEntity(id);
		boolean rich = false;
		Vec3 c = p.getEyePosition().add(p.getLookAngle().scale(1.5));
		if (on instanceof LivingEntity e) {
			c = EraOneMk34Access.centre(e);
			rich = armoured(e);
			if (e.isAlive()) {
				EndoSymMoves.pierce(p, e, JAWS_RIP_DAMAGE);
				if (loose(e)) {
					EraOneMk34Access.shove(e, p.position(), 0.5, 0.25);
				}
			}
		}
		EndoSymMoves.metal(p, rich ? JAWS_METAL_RICH : JAWS_METAL);
		Nanites.add(p, rich ? JAWS_MENDS_RICH : JAWS_MENDS);
		p.serverLevel().sendParticles(rich ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT, c.x, c.y, c.z, 26, 0.3, 0.4, 0.3, 0.45);
		p.serverLevel().sendParticles(EraFourEndoSym.LIQUID, c.x, c.y, c.z, 16, 0.4, 0.4, 0.4, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.IRON_GOLEM_DAMAGE, 1.1f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.RAVAGER_ROAR, 0.5f, 1.5f);
		EraFourHold.after(p, SUIT, JAWS_TICKS - JAWS_RIP - 2, q -> EraOneMk34Access.sound(q, IronManSuitUpSounds.NANO_CRAWL_B, 0.9f, 0.8f)); // swallowed
	}

	/** More to eat: a machine, or whoever wears armour. */
	private static boolean armoured(LivingEntity e) {
		if (MachineHack.machine(e) || e instanceof net.minecraft.world.entity.animal.IronGolem || e.getArmorValue() >= 10) {
			return true;
		}
		for (net.minecraft.world.item.ItemStack s : e.getArmorSlots()) {
			if (s.getItem() instanceof net.minecraft.world.item.ArmorItem) {
				return true;
			}
		}
		return false;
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
				EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, GRAB_DAMAGE);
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
