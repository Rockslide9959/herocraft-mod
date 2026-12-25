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

	/** Can be switched off here for one that looks wrong. */
	public static boolean ready(PetBody b) {
		return true;
	}

	private static PetClimb.Points points(PetBody b) {
		return b == PetBody.WOLF ? PetClimb.Points.DOG
				: new PetClimb.Points((float) b.climbSide(), (float) b.back(), (float) b.shoulderFwd(), (float) b.handSide(), (float) b.handFwd(), b.onBack());
	}
}
