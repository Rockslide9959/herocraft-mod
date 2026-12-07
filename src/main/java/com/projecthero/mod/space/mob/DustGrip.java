package com.projecthero.mod.space.mob;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * v0.18.2 Moon update: being dragged into the powder by a Dust Lurker. It is a short mob effect, because effects reach the client
 * that predicts the victim's movement: while it lasts, {@code MoonPowderBlock} has no collision for them.
 *
 * <p>It can't trap anyone: the effect runs out by itself ({@link #HOLD_TICKS}) whatever happens to the Lurker, the powder never
 * suffocates, the head stays out ({@link #DEPTH}), and {@link #tick} lifts any player found standing in powder without the effect.
 */
public final class DustGrip {
	public static final int HOLD_TICKS = 45;
	/** How far down it pulls: to the chest, so the eyes stay above the surface. */
	public static final double DEPTH = 1.2;

	public static final Holder<MobEffect> EFFECT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectHeroMod.id("dust_grip"),
			new MobEffect(MobEffectCategory.HARMFUL, 0xD9D8D0) {
			}.addAttributeModifier(Attributes.MOVEMENT_SPEED, ProjectHeroMod.id("dust_grip_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
					.addAttributeModifier(Attributes.JUMP_STRENGTH, ProjectHeroMod.id("dust_grip_jump"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

	private DustGrip() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				tick(p);
			}
		});
	}

	public static boolean sinking(Entity e) {
		return e instanceof LivingEntity l && l.hasEffect(EFFECT);
	}

	public static void grab(LivingEntity victim) {
		victim.addEffect(new MobEffectInstance(EFFECT, HOLD_TICKS, 0, false, false, false));
	}

	/** Lets go at once (the next {@link #tick} lifts them out). */
	public static void release(LivingEntity victim) {
		victim.removeEffect(EFFECT);
	}

	private static boolean powder(Entity e, double y) {
		return e.level().getBlockState(BlockPos.containing(e.getX(), y, e.getZ())).is(SpaceBlocks.MOON_POWDER);
	}

	/** Lifts a player standing inside powder out of it once nothing holds them. Public for tests. */
	public static void tick(ServerPlayer p) {
		if (!powder(p, p.getY() + 0.02) || sinking(p) || p.isSpectator() || p.noPhysics || p.isPassenger() || p.isDeadOrDying()) {
			return;
		}
		int top = p.getBlockY();
		for (int i = 0; i < 8 && p.level().getBlockState(new BlockPos(p.getBlockX(), top, p.getBlockZ())).is(SpaceBlocks.MOON_POWDER); i++) {
			top++;
		}
		p.teleportTo(p.getX(), top, p.getZ());
		p.setDeltaMovement(0, 0.22, 0);
		p.hurtMarked = true;
		p.fallDistance = 0;
	}
}
