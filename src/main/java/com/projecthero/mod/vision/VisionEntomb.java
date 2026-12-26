package com.projecthero.mod.vision;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.vision.data.VisionAttachments;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Vision, C: Entomb. A creature is phased halfway into the ground it stands on and held there; no block is touched. The height it
 * stood at is saved on it ({@link VisionAttachments#ENTOMBED_Y}), so if it is unloaded or the server stops meanwhile it is put back on
 * top when it loads. The ground never suffocates it. A player is only rooted on the spot, for a moment.
 */
public final class VisionEntomb {
	private VisionEntomb() {
	}

	static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof LivingEntity le && le.hasAttached(VisionAttachments.ENTOMBED_Y)) {
				raise(le);
			}
		});
	}

	public static boolean entombed(Entity e) {
		return e.hasAttached(VisionAttachments.ENTOMBED_Y);
	}

	/** On solid ground, not a boss, not riding or ridden. */
	public static boolean entombable(ServerPlayer p, LivingEntity t) {
		return HeroTargets.canHarm(p, t) && !VisionMind.isBoss(t) && !t.isPassenger() && !t.isVehicle() && !entombed(t) && t.onGround()
				&& !ground(t).getCollisionShape(t.level(), t.getOnPos()).isEmpty();
	}

	private static BlockState ground(LivingEntity t) {
		return t.level().getBlockState(t.getOnPos());
	}

	static int ticksFor(LivingEntity t) {
		return t instanceof Player ? VisionConfig.ENTOMB_PLAYER_TICKS : VisionConfig.ENTOMB_TICKS;
	}

	static void sink(LivingEntity t) {
		t.setAttached(VisionAttachments.ENTOMBED_Y, t.getY());
		t.stopRiding();
		dust(t);
	}

	/** Held where it is; it sinks over the first ticks. */
	static void hold(LivingEntity t, Vec3 at, int age) {
		double depth = t instanceof Player ? 0.0 : t.getBbHeight() * 0.5 * Math.min(1.0, age / (double) VisionConfig.ENTOMB_SINK_TICKS);
		if (t instanceof ServerPlayer sp) {
			if (sp.position().distanceToSqr(at) > 0.04) {
				sp.teleportTo(at.x, at.y, at.z);
			}
		} else {
			t.setPos(at.x, at.y - depth, at.z);
		}
		t.setDeltaMovement(Vec3.ZERO);
		t.hurtMarked = true;
		t.resetFallDistance();
		if (age < VisionConfig.ENTOMB_SINK_TICKS) {
			dust(t);
		}
	}

	/** Back on top of the ground, wherever it is let go. */
	static void raise(LivingEntity t) {
		Double y = t.removeAttached(VisionAttachments.ENTOMBED_Y);
		if (y != null && !(t instanceof Player) && t.getY() < y) {
			t.setPos(t.getX(), y, t.getZ());
			t.setDeltaMovement(Vec3.ZERO);
		}
	}

	private static void dust(LivingEntity t) {
		if (t.level() instanceof ServerLevel level) {
			BlockPos on = BlockPos.containing(t.getX(), t.getAttachedOrElse(VisionAttachments.ENTOMBED_Y, t.getY()) - 0.2, t.getZ());
			BlockState state = level.getBlockState(on);
			if (!state.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), t.getX(), on.getY() + 1.05, t.getZ(), 12, 0.4, 0.05, 0.4, 0.1);
			}
		}
	}
}
