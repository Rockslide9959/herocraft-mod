package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/**
 * v0.18.11 (user: Defense "goes in front of the player and guards, and pulls aggro like a dog, so that the player can sometimes reach cover"):
 * who a guarding suit draws onto itself. A mob that is after its owner turns on the suit for {@link #HOLD} ticks, then may go back to the owner,
 * and can be drawn off again {@link #REST} ticks later. A boss is only ever drawn through its own threat table ({@link #draw}).
 */
public final class SentryGuard {
	/** How long the suit keeps what it has drawn, and how long it takes to draw the same one again. */
	public static final int HOLD = 160, REST = 100;
	/** How far from the owner. */
	public static final double RANGE = 16.0;
	/** What the suit's threat is to the owner's own (a boss changes its mind at {@link BossThreat#SWITCH_MARGIN}). */
	public static final float BOSS_SHARE = 1.35f;
	private static final int EVERY = 10;

	/** When each mob was drawn. */
	private final Map<UUID, Integer> drawn = new HashMap<>();
	private final IronManSentryEntity suit;

	SentryGuard(IronManSentryEntity suit) {
		this.suit = suit;
	}

	/** Every tick of Defense. */
	void tick(ServerLevel level, ServerPlayer owner) {
		if (suit.tickCount % EVERY != 0 || suit.body() == null || suit.distanceTo(owner) > RANGE) {
			return;
		}
		int now = suit.tickCount;
		drawn.values().removeIf(at -> now - at > HOLD + REST || at > now);
		for (Mob m : level.getEntitiesOfClass(Mob.class, HeroTargets.around(owner.position(), RANGE), Mob::isAlive)) {
			LivingEntity after = m.getTarget();
			Integer at = drawn.get(m.getUUID());
			if (after == owner) {
				if (at != null && now - at < HOLD) { // hurt by a shot that counts as its owner's: it stays with the suit
					turn(m, suit.body());
				} else if (at == null && !BossThreat.keeps(m) && HeroTargets.canHarm(owner, m)) {
					drawn.put(m.getUUID(), now);
					turn(m, suit.body());
				}
			} else if (after == suit.body() && at != null && now - at >= HOLD && !owner.isSpectator() && !owner.getAbilities().invulnerable
					&& m.hasLineOfSight(owner)) {
				turn(m, owner); // it remembers who it came for
			}
		}
	}

	/** Has it drawn {@code m} just now? */
	boolean holds(Mob m) {
		Integer at = drawn.get(m.getUUID());
		return at != null && suit.tickCount - at < HOLD;
	}

	/** Something the suit hit turns on the suit, not on an owner who may be nowhere near, and what it is holding off them stays with it. */
	static void answer(IronManSentryEntity suit, ServerPlayer owner, LivingEntity hit) {
		if (hit instanceof Mob m && m.isAlive() && suit.body() != null && !BossThreat.keeps(m) && (m.getTarget() == null || m.getTarget() == owner && (owner.distanceTo(m) > RANGE || suit.drew(m)))) {
			turn(m, suit.body());
		}
	}

	private static void turn(Mob m, LivingEntity to) {
		m.setTarget(to);
		if (m.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) { // piglins, hoglins, wardens...
			m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, to);
		}
	}

	/** A boss thinks about its target: a suit guarding whoever it is after counts for a little more than they do, for a while, then not at all. */
	public static void draw(BossThreat threat, Mob boss) {
		if (!(boss.level() instanceof ServerLevel level)) {
			return;
		}
		for (SentryBody b : level.getEntitiesOfClass(SentryBody.class, boss.getBoundingBox().inflate(32))) {
			IronManSentryEntity s = b.suit();
			ServerPlayer owner = s == null || !s.guarding() ? null : s.owner(level);
			boolean on = owner != null && s.distanceTo(owner) <= RANGE * 1.5 && (level.getGameTime() + b.getId() * 37L) % (HOLD + REST) < HOLD;
			float theirs = on ? threat.threatOf(owner) : 0f;
			if (on && (theirs > 0f || boss.getTarget() == owner || boss.getTarget() == b)) {
				threat.atLeast(b, Math.max(4f, theirs * BOSS_SHARE));
			} else {
				threat.forget(b);
				if (boss.getTarget() == b && threat.isEmpty() && owner != null && threat.isEligible(owner)) {
					boss.setTarget(owner);
				}
			}
		}
	}
}
