package com.projecthero.mod.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2 in Sentry Mode: the wall. Enemies near it (not bosses) leave its owner alone and go for the suit, which takes
 * half of what they do; when three of them crowd it, it stamps.
 */
public final class HulkbusterWall {
	public static final double DRAW_RANGE = 12.0, STAMP_RANGE = 4.5;
	public static final int DRAWN = 12, STAMP_CROWD = 3, STAMP_EVERY_TICKS = 6 * 20, BLOW_TICKS = 24;
	/** Damage the parked suit lets through, and what its stamp does. */
	public static final float TAKES = 0.5f, STAMP_DAMAGE = 14f;

	/** Who is drawn, and until which game time (ids only). While it lasts they take nobody as a target ({@code HulkbusterWallMobMixin}). */
	private static final Map<UUID, Long> DRAWN_UNTIL = new HashMap<>();

	private HulkbusterWall() {
	}

	public static void clearSessionState() {
		DRAWN_UNTIL.clear();
	}

	/** Is this mob busy with a parked Hulkbuster V2? */
	public static boolean holds(Mob m) {
		if (DRAWN_UNTIL.isEmpty()) {
			return false;
		}
		Long until = DRAWN_UNTIL.get(m.getUUID());
		return until != null && m.level().getGameTime() <= until;
	}

	public static boolean is(IronManSentryEntity s) {
		return EraThree.HULKBUSTER.equals(s.suitId());
	}

	/** Every tick while it is on guard. {@code stamp}: may it stamp now? True = it did. */
	public static boolean tick(IronManSentryEntity s, ServerPlayer owner, boolean stamp) {
		if (s.tickCount % 2 != 0) {
			return false;
		}
		ServerLevel level = (ServerLevel) s.level();
		if (s.tickCount % 40 == 0) {
			long now = level.getGameTime();
			DRAWN_UNTIL.values().removeIf(until -> until < now);
		}
		List<LivingEntity> near = HeroTargets.hostiles(level, owner, HeroTargets.around(s.position(), DRAW_RANGE));
		near.removeIf(e -> e.distanceTo(s) > DRAW_RANGE || !e.isAlive());
		int drawn = 0, close = 0;
		for (LivingEntity e : near) {
			if (e.distanceTo(s) <= STAMP_RANGE) {
				close++;
			}
			if (e instanceof Mob m && !m.isNoAi() && !EraOneMk5Moves.boss(m) && drawn < DRAWN) {
				drawn++;
				draw(s, m);
			}
		}
		if (!stamp || close < STAMP_CROWD) {
			return false;
		}
		Vec3 at = s.position();
		for (LivingEntity e : near) {
			if (e.distanceTo(s) <= STAMP_RANGE && EraOneMk34Access.hit(owner, e, STAMP_DAMAGE)) {
				EraOneMk34Access.shove(e, at, 0.9, 0.6);
			}
		}
		EraOneMk34Access.groundRing(level, at, STAMP_RANGE * 0.5, 16);
		EraOneMk34Access.groundRing(level, at, STAMP_RANGE, 28);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 2, 0.8, 0.1, 0.8, 0);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 0.9f, 0.6f);
		EraOneMk34Access.soundAt(level, at, IronManSounds.POD_LAND, 1.0f, 0.7f);
		return true;
	}

	/** This one goes for the suit: it walks up to it and hits it with its own strength. */
	private static void draw(IronManSentryEntity s, Mob m) {
		DRAWN_UNTIL.put(m.getUUID(), m.level().getGameTime() + 4);
		m.setTarget(null);
		m.getLookControl().setLookAt(s, 30f, 30f);
		double reach = 1.4 + (m.getBbWidth() + s.getBbWidth()) * 0.5;
		if (s.position().subtract(m.position()).horizontalDistance() > reach || Math.abs(m.getY() - s.getY()) > s.getBbHeight()) {
			if ((m.tickCount + m.getId()) % 10 < 2) {
				m.getNavigation().moveTo(s, 1.15);
			}
			return;
		}
		m.getNavigation().stop();
		if ((s.tickCount / 2 + m.getId()) % (BLOW_TICKS / 2) == 0) {
			m.swing(InteractionHand.MAIN_HAND);
			double damage = m.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 2.0 : m.getAttributeValue(Attributes.ATTACK_DAMAGE);
			s.hurt(m.damageSources().mobAttack(m), (float) damage);
		}
	}
}
