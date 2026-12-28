package com.projecthero.mod.incursion.hold;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.power.ThorPassives;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.shazam.Shazam;
import com.projecthero.mod.silversurfer.SilverSurfer;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;
import com.projecthero.mod.vision.Vision;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user): who may hold up the other Earth, and where. Strong powers that can fly do it from half way between the two Earths, the Hulk
 * only when it is "really really close". The client asks the same questions for what it writes on the screen.
 */
public final class HoldRules {
	/** A power that is strong enough. {@code ready}: right now, in the air (or as the Hulk). */
	public record Strong(String id, Predicate<Player> has, Predicate<Player> ready) {
	}

	/** Those who fly. Ghost Rider is as strong but can't get there; Iron Man's suits don't count. */
	public static final List<Strong> FLYERS = List.of(
			new Strong("kryptonian", Kryptonian::hasPower, Kryptonian::isFlying),
			new Strong("thor", ThorPassives::hasPowerOfThor, ThorPowers::isFlying),
			new Strong("sentry", Sentry::hasPower, Sentry::isFlying),
			new Strong("viltrumite", ViltrumitePower::hasPower, ViltrumitePower::isFlying),
			new Strong("saiyan", Saiyan::hasPower, p -> Saiyan.isFlying(p) && highForm(Saiyan.form(p))),
			new Strong("silver_surfer", SilverSurfer::hasPower, SilverSurfer::surfing),
			new Strong("shazam", Shazam::hasPower, Shazam::isFlying),
			new Strong("adam_warlock", AdamWarlock::hasPower, AdamWarlock::isFlying),
			new Strong("vision", Vision::hasPower, Vision::isFlying),
			new Strong("doctor_fate", DoctorFate::hasPower, DoctorFate::isFlying));
	public static final Strong HULK = new Strong("hulk", Hulk::isHulk, p -> Hulk.isHulk(p) && !Hulk.changing(p));

	/** How long before the end the Hulk can reach it, and how high he must be over the ground, or stand at all. */
	public static final int HULK_TIME = 5 * 60 * 20, HULK_LEAP = 12, HULK_STANDS = 100;
	/** The sea, and how high the other Earth hangs over it when the last day begins and when it ends. */
	private static final double SEA = 64, HIGH = 1200, LOW = 240;

	public enum Offer {
		NONE, YES,
		/** The Hulk would, but it is still too far away. */
		TOO_FAR
	}

	private HoldRules() {
	}

	/** Super Saiyan 3 and everything over it. */
	public static boolean highForm(SaiyanForm f) {
		return !f.ape() && !(f.line == SaiyanForm.Line.KAIOKEN) && f.power >= 0.6f;
	}

	/** How long the ground hangs overhead: the last day, or half of the time if there is only one. */
	public static int lastDay(int total) {
		return total <= Incursion.DAY ? total / 2 : Incursion.DAY;
	}

	public static boolean overhead(int remaining, int total) {
		return total > 0 && remaining > 0 && remaining <= lastDay(total);
	}

	/** 0 when the last day begins, 1 when they meet. */
	public static double sunk(double remaining, int total) {
		return 1 - Math.max(0, Math.min(1, remaining / Math.max(1, lastDay(total))));
	}

	/** How high the other Earth hangs. */
	public static double planet(double remaining, int total) {
		return HIGH + (LOW - HIGH) * sunk(remaining, total);
	}

	/** Half way between the two. Always far under where the way over begins ({@code OtherEarth.top}). */
	public static double halfWay(double remaining, int total) {
		return SEA + (planet(remaining, total) - SEA) / 2;
	}

	/** How near one is: 0 on the ground, 1 there. */
	public static double climbed(double y, double remaining, int total) {
		return Math.max(0, Math.min(1, (y - SEA) / (planet(remaining, total) - SEA)));
	}

	public static Strong strong(Player p) {
		for (Strong s : FLYERS) {
			if (s.has.test(p)) {
				return s;
			}
		}
		return HULK.has.test(p) ? HULK : null;
	}

	/** What {@code p} could do where they are. Doesn't ask for their rest. */
	public static Offer offer(Player p, int remaining, int total) {
		if (!overhead(remaining, total) || !p.isAlive() || p.isSpectator() || p.isPassenger()
				|| p.level().dimension() != Level.OVERWORLD && p.level().dimension() != OtherEarth.DIMENSION || PowersOff.off(p)) {
			return Offer.NONE;
		}
		if (p.getY() >= halfWay(remaining, total) && p.getY() < OtherEarth.top(p.level().dimension() == OtherEarth.DIMENSION)) {
			for (Strong s : FLYERS) {
				if (s.ready.test(p)) {
					return Offer.YES;
				}
			}
		}
		if (HULK.ready.test(p) && (p.onGround() ? p.getY() >= HULK_STANDS : leaping(p))) {
			return remaining <= HULK_TIME ? Offer.YES : Offer.TOO_FAR;
		}
		return Offer.NONE;
	}

	private static boolean leaping(Player p) {
		BlockPos at = p.blockPosition();
		for (int i = 1; i <= HULK_LEAP; i++) {
			if (!p.level().getBlockState(at.below(i)).getCollisionShape(p.level(), at.below(i)).isEmpty()) {
				return false;
			}
		}
		return true;
	}
}
