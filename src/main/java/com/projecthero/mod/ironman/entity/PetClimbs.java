package com.projecthero.mod.ironman.entity;

import net.minecraft.world.entity.LivingEntity;

/** v0.18.11: which animals a suit climbs off by itself ({@link PetClimb}), and where on each. The rest give it back plate by plate. */
public final class PetClimbs {
	private PetClimbs() {
	}

	/** The points of {@code pet}, or null when no suit climbs off this kind yet. */
	public static PetClimb.Points of(LivingEntity pet) {
		PetBody b = PetBody.of(pet);
		return b == null || !ready(b) ? null : points(b).scaled(PetBody.size(pet));
	}

	/** Switched on here once its layer draws it ({@code DogClimbClient.onPet}) and it has been looked at. */
	public static boolean ready(PetBody b) {
		return b == PetBody.WOLF;
	}

	private static PetClimb.Points points(PetBody b) {
		return b == PetBody.WOLF ? PetClimb.Points.DOG
				: new PetClimb.Points((float) b.beside(), (float) b.back(), (float) b.shoulderFwd(), (float) b.handSide(), (float) b.handFwd(), b.onBack());
	}
}
