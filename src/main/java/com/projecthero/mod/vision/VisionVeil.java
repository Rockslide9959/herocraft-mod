package com.projecthero.mod.vision;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.vision.data.VisionAttachments;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Vision, V: Phase Veil. He, his squad mates and their pets near him can't be hurt for 3 s and can still attack. The end time sits
 * on each of them ({@link VisionAttachments#VEIL_UNTIL}): synced for the look, never saved.
 */
public final class VisionVeil {
	private VisionVeil() {
	}

	/** Client-safe. */
	public static boolean veiled(Entity e) {
		Long until = e.getAttachedOrElse(VisionAttachments.VEIL_UNTIL, null);
		return until != null && until > e.level().getGameTime() && until - e.level().getGameTime() <= VisionConfig.VEIL_TICKS;
	}

	/** Returns how many it covers, himself included. */
	public static int cast(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		double r = VisionConfig.VEIL_RADIUS;
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> covers(p, e))) {
			e.setAttached(VisionAttachments.VEIL_UNTIL, level.getGameTime() + VisionConfig.VEIL_TICKS);
			level.sendParticles(Vision.dust(Vision.GOLD, 1.1f), e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 20, 0.35, 0.6, 0.35, 0.0);
			n++;
		}
		Vec3 c = p.position();
		for (int i = 0; i < 64; i++) {
			double a = i * (Math.PI * 2 / 64);
			level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r, c.y + 0.3, c.z + Math.sin(a) * r, 1, 0.0, 0.1, 0.0, 0.01);
		}
		Vision.sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.8f, 1.4f);
		Vision.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 1.2f);
		return n;
	}

	private static boolean covers(ServerPlayer p, LivingEntity e) {
		return e.isAlive() && e.distanceToSqr(p) <= VisionConfig.VEIL_RADIUS * VisionConfig.VEIL_RADIUS
				&& (e == p || Squads.areAllies(p, e) || HeroTargets.isFriendlyPet(p, e));
	}

	static void tick(ServerPlayer p) {
		if (p.hasAttached(VisionAttachments.VEIL_UNTIL) && !veiled(p)) {
			p.removeAttached(VisionAttachments.VEIL_UNTIL);
		}
	}
}
