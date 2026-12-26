package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * v0.18.11 (user: "When sending suits to pets it should augment them ... horses should run a lot faster"): what a suit adds to the pet that
 * wears it, all the numbers in one place (a mount's flight is in {@link PetFlight}). Only modifiers that are never saved: a pet that unloads
 * or a server that stops leaves none behind, and the suit puts them back when both are there again.
 */
public final class PetBoost {
	/** On top of its own speed, as a share of it: 1.3 = 2.3 times as fast. */
	public static final double MOUNT_RUN = 1.3, SMALL_RUN = 0.6, SMALL_FLY = 0.8;
	/** Of the Mark's Repulsor Blast ({@link ArmourySpec}, 13 to 20): what its bite gains, and what the shoulder emitters hit for. */
	public static final float BITE_SHARE = 0.5f, SHOT_SHARE = 0.5f;

	private static final ResourceLocation RUN = ProjectHeroMod.id("pet_suit_run"), FLY = ProjectHeroMod.id("pet_suit_fly"), BITE = ProjectHeroMod.id("pet_suit_bite");

	/** Who has it, by which suit. Entities: cleared in {@code ServerStateReset} through {@link SentryLend}. */
	private static final Map<LivingEntity, IronManSentryEntity> ON = new HashMap<>();

	private PetBoost() {
	}

	static void clearSessionState() {
		ON.clear();
	}

	private static float blast(String suitId) {
		ArmourySpec.Spec spec = ArmourySpec.of(suitId);
		return spec == null ? 12f : spec.repulsor();
	}

	public static float bite(String suitId) {
		return blast(suitId) * BITE_SHARE;
	}

	public static float shot(String suitId) {
		return blast(suitId) * SHOT_SHARE;
	}

	public static double run(PetBody body) {
		return body != null && body.onBack() ? MOUNT_RUN : SMALL_RUN;
	}

	/** Every server tick, after everything has moved. */
	static void tick() {
		for (IronManSentryEntity s : SentryLend.LENT.values()) {
			LivingEntity pet = s.wornPet();
			if (pet != null && ON.get(pet) != s) {
				ON.put(pet, s);
				PetBody body = PetBody.of(pet);
				set(pet, Attributes.MOVEMENT_SPEED, RUN, run(body), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
				set(pet, Attributes.FLYING_SPEED, FLY, SMALL_FLY, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
				set(pet, Attributes.ATTACK_DAMAGE, BITE, bite(s.suitId()), AttributeModifier.Operation.ADD_VALUE);
			}
		}
		ON.entrySet().removeIf(e -> {
			if (!e.getKey().isRemoved() && e.getValue().wornPet() == e.getKey()) {
				return false;
			}
			take(e.getKey());
			return true;
		});
	}

	private static void set(LivingEntity pet, Holder<Attribute> what, ResourceLocation id, double by, AttributeModifier.Operation how) {
		AttributeInstance a = pet.getAttribute(what); // (a horse bites nobody: it has no such number)
		if (a != null) {
			a.addOrUpdateTransientModifier(new AttributeModifier(id, by, how));
		}
	}

	private static void take(LivingEntity pet) {
		drop(pet.getAttribute(Attributes.MOVEMENT_SPEED), RUN);
		drop(pet.getAttribute(Attributes.FLYING_SPEED), FLY);
		drop(pet.getAttribute(Attributes.ATTACK_DAMAGE), BITE);
	}

	private static void drop(AttributeInstance a, ResourceLocation id) {
		if (a != null) {
			a.removeModifier(id);
		}
	}
}
