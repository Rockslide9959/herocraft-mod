package com.projecthero.mod.gambit;

import com.projecthero.mod.gambit.data.GambitAttachments;
import com.projecthero.mod.squad.Squads;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: Rogue and Gambit in the same squad within {@link GambitConfig#DUO_RANGE} both deal 10% more damage. Re-checked twice a second
 * (the Titans Together pattern: a synced, unsaved flag). Her bare touch still hurts him: that is Rogue's own rule.
 */
public final class GambitDuo {
	private GambitDuo() {
	}

	/** Set by Rogue's power when it loads. */
	public static java.util.function.Predicate<Player> rogue = p -> false;

	public static boolean active(Player p) {
		return p != null && !com.projecthero.mod.dampener.PowersOff.off(p) && p.getAttachedOrElse(GambitAttachments.DUO, false);
	}

	private static boolean member(Player p) {
		return Gambit.hasPower(p) || rogue.test(p);
	}

	public static void tick(ServerPlayer p) {
		if (p.tickCount % 10 != 0) {
			return;
		}
		boolean on = compute(p);
		if (active(p) != on) {
			p.setAttached(GambitAttachments.DUO, on);
		}
	}

	/** {@code p} is one of the two and the other is a living squadmate in range. Public for the tests. */
	public static boolean compute(ServerPlayer p) {
		boolean gambit = Gambit.hasPower(p), isRogue = rogue.test(p);
		if (!p.isAlive() || p.isSpectator() || !gambit && !isRogue) {
			return false;
		}
		for (ServerPlayer o : p.serverLevel().players()) {
			if (o != p && o.isAlive() && !o.isSpectator() && o.distanceToSqr(p) <= GambitConfig.DUO_RANGE * GambitConfig.DUO_RANGE
					&& (gambit && rogue.test(o) || isRogue && Gambit.hasPower(o)) && Squads.areAllies(p, o)) {
				return true;
			}
		}
		return false;
	}

	/** From the head of {@code LivingEntity#hurt}. */
	public static float scaleOutgoing(LivingEntity victim, DamageSource source, float amount) {
		return source.getEntity() instanceof Player dealer && dealer != victim && active(dealer) && member(dealer) ? amount * GambitConfig.DUO_MULT : amount;
	}
}
