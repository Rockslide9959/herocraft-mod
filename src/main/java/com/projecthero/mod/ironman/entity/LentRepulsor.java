package com.projecthero.mod.ironman.entity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user: "players should be able to use repulsor blast if they are given the suit"): R in a suit a squad mate sent is that suit's
 * Repulsor Blast, on the ground and in the air, with its own damage, cooldown, look and sound, out of its own reactor. The one who fires it
 * needs no Tony Stark power, and whatever R does for them otherwise waits until the suit is off. The hit is theirs: their kill, their squad spared.
 */
public final class LentRepulsor {
	/** Whose R went down in a lent suit: letting it go is the suit's too, even if that has come off since. Cleared in {@code ServerStateReset}. */
	private static final Set<UUID> DOWN = ConcurrentHashMap.newKeySet();

	private LentRepulsor() {
	}

	static void clearSessionState() {
		DOWN.clear();
	}

	/** R, from {@code AbilityRouter} before any power sees it. True when it was the suit's. */
	public static boolean key(ServerPlayer p, boolean pressed) {
		if (!pressed) {
			return DOWN.remove(p.getUUID());
		}
		IronManSentryEntity s = SentryLend.wornBy(p);
		if (s == null) {
			DOWN.remove(p.getUUID());
			return false;
		}
		DOWN.add(p.getUUID());
		fire(p, s);
		return true;
	}

	/** One blast, if the suit can. */
	private static void fire(ServerPlayer p, IronManSentryEntity s) {
		ArmourySpec.Spec spec = ArmourySpec.of(s.suitId());
		if (spec == null || s.integrity() <= 0f || p.isSpectator() || !ready(p)) {
			return;
		}
		if (s.reactorCharge() < spec.repulsorEnergy()) {
			SentryLend.say(p, ChatFormatting.RED, "no_energy");
			return;
		}
		s.drain(spec.repulsorEnergy());
		s.chargeNow();
		p.setAttached(ModAttachments.LENT_BLAST, p.level().getGameTime() + spec.repulsorCooldown());
		IronManArmoury.lentBlast(p, spec);
	}

	private static boolean ready(ServerPlayer p) {
		long left = p.getAttachedOrElse(ModAttachments.LENT_BLAST, 0L) - p.level().getGameTime();
		return left <= 0 || left > 200; // (a clock that was set back)
	}
}
