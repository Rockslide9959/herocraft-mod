package com.projecthero.mod.ironman.entity;

import java.util.function.Predicate;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: which animals a suit climbs off by itself ({@link PetClimb}), and where on each (somebody in the saddle or not: ask once, as it starts). The rest give it back plate by plate. */
public final class PetClimbs {
	private PetClimbs() {
	}

	/** The points of {@code pet}, or null when no suit climbs off this kind yet. */
	public static PetClimb.Points of(LivingEntity pet) {
		PetBody b = PetBody.of(pet);
		return b == null || !ready(b) ? null : pet.isVehicle() ? PetClimb.Points.ridden(b, PetBody.size(pet)) : PetClimb.Points.of(b, PetBody.size(pet));
	}

	/** Can be switched off here for one that looks wrong. */
	public static boolean ready(PetBody b) {
		return true;
	}

	/** From the client: is this the animal a suit it can see is climbing off, or coming down on? */
	public static Predicate<LivingEntity> clientHolds = pet -> false;

	/** Is a suit climbing off {@code pet} right now, or folding itself round it from above? It stands still for that, whoever is in the saddle (both sides). */
	public static boolean holds(LivingEntity pet) {
		if (pet.level().isClientSide()) {
			return clientHolds.test(pet);
		}
		IronManSentryEntity suit = SentryLend.onPet(pet);
		return suit != null && (suit.risingOffPet() || suit.overPet());
	}

	/** Instead of a ridden mount's own tick, from the mixin: it stays where it is, and turns with nobody (nor to look at something: its body follows its head). */
	public static void ridden(LivingEntity mount) {
		mount.setYHeadRot(mount.getYRot());
		mount.setYBodyRot(mount.getYRot());
		if (mount.isControlledByLocalInstance()) {
			mount.setDeltaMovement(0.0, Math.min(0.0, mount.getDeltaMovement().y), 0.0);
			mount.travel(Vec3.ZERO);
		} else {
			mount.calculateEntityAnimation(false);
			mount.setDeltaMovement(Vec3.ZERO);
		}
	}
}
