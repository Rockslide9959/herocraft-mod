package com.projecthero.mod.rogue;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.targetdummy.TargetDummyEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 Rogue's <b>Absorb Meter</b>, one per target (docs/ROGUE_MOVESET_PROPOSAL.md). Every bare-skin contact fills it ({@link #touch})
 * and slows the target; full, she takes one of its moves, its memories and a hit that grows with every fill ({@link RogueConfig#FILL_DAMAGE}),
 * the drained body flashes over her, and it starts again. Three fills on the same target in two minutes and it gives nothing more for a
 * while. Every permanent psyche makes her fill slower. Also the <b>Total Drain</b> ({@link #totalDrain}): the Ms. Marvel moment.
 *
 * <p>Static maps (cleared by {@code ServerStateReset} through {@code RogueMod.clearSessionState}): her meters by target UUID, and when each
 * player may be Totally Drained by her again.
 */
public final class RogueAbsorb {
	private static final class Meter {
		int entity;
		float value;
		long touched;
		int fills;
		long firstFill;
		float sent = -1f;
	}

	private static final Map<UUID, Map<UUID, Meter>> METERS = new ConcurrentHashMap<>();
	/** "rogue uuid|victim uuid" -> game time she may Totally Drain that player again. */
	private static final Map<String, Long> AGAIN = new ConcurrentHashMap<>();

	private RogueAbsorb() {
	}

	static void clearSessionState() {
		METERS.clear();
		AGAIN.clear();
	}

	static void forget(UUID id) {
		METERS.remove(id);
	}

	/** How fast her meters fill: 10% slower per permanent psyche, never below 60%. Both sides. */
	public static float rate(Player p) {
		return Math.max(RogueConfig.FILL_RATE_FLOOR, 1f - RogueConfig.PSYCHE_SLOWDOWN * Rogue.psycheCount(p));
	}

	/** Server: {@code e}'s meter for her, 0..100. */
	public static float meter(ServerPlayer p, LivingEntity e) {
		Meter m = get(p, e, false);
		return m == null ? 0f : m.value;
	}

	/** Server: how often she filled {@code e}'s meter in the current two minutes. */
	public static int fills(ServerPlayer p, LivingEntity e) {
		Meter m = get(p, e, false);
		return m == null ? 0 : m.fills;
	}

	private static Meter get(ServerPlayer p, LivingEntity e, boolean make) {
		Map<UUID, Meter> mine = make ? METERS.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>()) : METERS.get(p.getUUID());
		if (mine == null) {
			return null;
		}
		Meter m = make ? mine.computeIfAbsent(e.getUUID(), k -> new Meter()) : mine.get(e.getUUID());
		if (m != null) {
			m.entity = e.getId();
		}
		return m;
	}

	/** Bare skin on {@code e}: slows it a moment and fills its meter by {@code amount}. Nothing with the gloves on. */
	public static void touch(ServerPlayer p, LivingEntity e, float amount) {
		if (!Rogue.bare(p) || e == null || e == p || !e.isAlive() || !HeroTargets.canHarm(p, e)) {
			return;
		}
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RogueConfig.TOUCH_SLOW, 0, false, true), p);
		long now = Rogue.now(p);
		Meter m = get(p, e, true);
		if (m.fills > 0 && now - m.firstFill > RogueConfig.FILL_WINDOW) {
			m.fills = 0;
		}
		m.touched = now;
		if (m.fills >= RogueConfig.FILL_DAMAGE.length) {
			sync(p, e, m, true);
			return;
		}
		m.value += amount * rate(p);
		if (m.value >= RogueConfig.METER_FULL) {
			m.value = 0f;
			fill(p, e, m);
		}
		sync(p, e, m, true);
	}

	private static void fill(ServerPlayer p, LivingEntity e, Meter m) {
		int i = m.fills;
		if (i == 0) {
			m.firstFill = Rogue.now(p);
		}
		m.fills++;
		float extra = RogueConfig.FILL_DAMAGE[i];
		if (RogueMoves.totalDraining(p, e)) {
			extra = Math.min(extra, Math.max(0f, e.getHealth() - 1f) / Rogue.boost(p)); // knocked out, not killed
		}
		if (extra > 0f) {
			Rogue.hit(p, e, extra, p.damageSources().indirectMagic(p, p));
		}
		RogueSteal.Stolen s = RogueSteal.take(p, e);
		if (e instanceof ServerPlayer v) {
			Rogue.weaken(v, i);
			Rogue.say(v, "message.projecthero.rogue.robbed", ChatFormatting.RED, p.getDisplayName());
		}
		Rogue.drained(p, e, e.getHealth() / Math.max(1f, e.getMaxHealth()));
		RogueMemories.absorb(p, e);
		RogueNet.flash(p, e, s == null ? Rogue.DRAIN : s.colour(), false); // null: all technology, nothing taken
		Vec3 c = p.position().add(0, 1.2, 0);
		p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.DRAIN, 1.5f), c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0);
		Rogue.sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.8f, 1.3f);
		Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1.2f);
	}

	/** Her meters drain back after a while without contact. Every tick, from {@link Rogue#tick}. */
	static void tick(ServerPlayer p) {
		Map<UUID, Meter> mine = METERS.get(p.getUUID());
		if (mine == null || mine.isEmpty()) {
			return;
		}
		long now = Rogue.now(p);
		for (Iterator<Map.Entry<UUID, Meter>> it = mine.entrySet().iterator(); it.hasNext();) {
			Meter m = it.next().getValue();
			if (m.fills > 0 && now - m.firstFill > RogueConfig.FILL_WINDOW) {
				m.fills = 0;
				m.sent = -1f;
			}
			if (now - m.touched > RogueConfig.METER_DECAY_AFTER && m.value > 0f) {
				m.value = Math.max(0f, m.value - RogueConfig.METER_DECAY / 20f);
			}
			Entity e = p.serverLevel().getEntity(m.entity);
			if (e instanceof LivingEntity l && (Math.abs(m.sent - m.value) >= 2f || m.value == 0f && m.sent != 0f)) {
				sync(p, l, m, false);
			}
			if (m.value <= 0f && m.fills == 0) {
				it.remove();
			}
		}
	}

	private static void sync(ServerPlayer p, LivingEntity e, Meter m, boolean force) {
		if (force || m.sent != m.value) {
			m.sent = m.value;
			RogueNet.meter(p, e, m.value, m.fills);
		}
	}

	// ---------------------------------------------------------------- Total Drain

	/** Could her drain on {@code e} (grabbed at {@code share} of its health) end in a Total Drain? */
	static boolean canTotalDrain(ServerPlayer p, LivingEntity e, float share) {
		if (!Rogue.bare(p) || share > RogueConfig.BOSS_HEALTH_SHARE || e instanceof TargetDummyEntity) {
			return false;
		}
		Long again = e instanceof Player ? AGAIN.get(p.getUUID() + "|" + e.getUUID()) : null;
		return again == null || again <= Rogue.now(p);
	}

	/** She held on too long: {@code e} is knocked out (not killed) and she may keep one of its moves for good. Public for the tests. */
	public static void totalDrain(ServerPlayer p, LivingEntity e) {
		if (e.getHealth() > 1f) {
			e.setHealth(1f);
		}
		e.setAbsorptionAmount(0f);
		if (e instanceof ServerPlayer v) {
			v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RogueConfig.KNOCKED_OUT_PLAYER_EFFECTS, 2), p);
			v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, RogueConfig.KNOCKED_OUT_PLAYER_EFFECTS, 1), p);
			PowerSuppression.suppress(v, RogueConfig.KNOCKED_OUT_PLAYER_POWERS);
			AGAIN.put(p.getUUID() + "|" + v.getUUID(), Rogue.now(p) + RogueConfig.TOTAL_DRAIN_AGAIN);
			Rogue.weaken(v, RogueConfig.WEAKENED_FACTORS.length - 1);
			Rogue.say(v, "message.projecthero.rogue.knocked_out", ChatFormatting.DARK_RED, p.getDisplayName());
		} else {
			PowerSuppression.suppress(e, RogueConfig.KNOCKED_OUT_MOB);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RogueConfig.KNOCKED_OUT_MOB, 9, false, true), p);
			e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, RogueConfig.KNOCKED_OUT_MOB, 4, false, true), p);
			if (e instanceof Mob mob) {
				mob.setTarget(null);
				mob.getNavigation().stop();
			}
		}
		List<String> ids = new ArrayList<>();
		RogueState st = Rogue.peek(p);
		for (RogueSteal.Stolen s : RogueSteal.pool(e)) {
			if (st.psyches.stream().noneMatch(x -> x.id().equals(s.id())) && !ids.contains(s.id())) {
				ids.add(s.id());
			}
		}
		String from = e.getName().getString();
		RogueSteal.Stolen first = RogueSteal.from(e);
		int colour = first == null ? Rogue.DRAIN : first.colour();
		if (!ids.isEmpty()) {
			boolean full = st.psyches.size() >= RogueConfig.PSYCHE_SLOTS;
			if (ids.size() == 1 && !full) {
				RogueSteal.keep(p, ids.get(0), from);
			} else {
				Rogue.edit(p, n -> {
					n.offer = new ArrayList<>(ids);
					n.offerFrom = from;
					n.offerUntil = Rogue.now(p) + RogueConfig.OFFER_TICKS;
				});
				Rogue.say(p, full ? "message.projecthero.rogue.psyches_full" : "message.projecthero.rogue.choose", ChatFormatting.GOLD, RogueConfig.PSYCHE_SLOTS);
				RogueNet.openWheel(p);
			}
		} else if (first == null) {
			RogueSteal.sayTech(p, e); // v0.18.7: a suit has nothing in it to keep
		} else {
			Rogue.say(p, "message.projecthero.rogue.nothing_new", ChatFormatting.GRAY, e.getDisplayName());
		}
		Meter m = get(p, e, true);
		m.value = 0f;
		m.fills = RogueConfig.FILL_DAMAGE.length;
		m.firstFill = Rogue.now(p);
		sync(p, e, m, true);
		RogueMemories.absorb(p, e);
		RogueNet.flash(p, e, colour, true);
		Vec3 c = p.position().add(0, 1.1, 0);
		p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.YELLOW, 2f), c.x, c.y, c.z, 60, 0.6, 0.9, 0.6, 0);
		p.serverLevel().sendParticles(MutantAwakening.dust(colour, 2f), c.x, c.y, c.z, 60, 0.9, 1.1, 0.9, 0);
		p.serverLevel().sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 30, 0.4, 0.5, 0.4, 0.04);
		Rogue.sound(p, SoundEvents.TOTEM_USE, 0.6f, 1.5f);
		Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
		Rogue.say(p, "message.projecthero.rogue.total_drain", ChatFormatting.GOLD, e.getDisplayName());
		if (Rogue.isBoss(e)) {
			Rogue.totalDrainedBoss(p, e);
		} else {
			Rogue.drained(p, e, 0f);
		}
	}
}
