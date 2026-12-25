package com.projecthero.mod.ironman.ability.era1.sneakc;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.entity.DepthChargeEntity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk IV's Sneak+C, <b>Depth Charge</b>: heaves a barrel bomb off the hip ({@link DepthChargeEntity}). In water it
 * sinks, trailing bubbles; on land it drops and rolls. It goes off when its fuse runs out or an enemy bumps into it, in a burst of
 * water that is wider and nearly half as strong again when it is submerged.
 */
public final class Mk4DepthCharge {
	public static final String SUIT = "mark_4";
	public static final String ID = "e1mk4_depth_charge";
	/** Full damage within {@link #FULL_RADIUS}, falling to half at the edge. */
	public static final float DAMAGE = 28f;
	public static final float WATER_DAMAGE = 40f;
	public static final float EDGE_FACTOR = 0.5f;
	public static final double FULL_RADIUS = 2.0;
	public static final double RADIUS = 4.0;
	public static final double WATER_RADIUS = 6.0;
	public static final int COOLDOWN_TICKS = 12 * 20;
	public static final float ENERGY = 25f;
	public static final int FUSE_TICKS = 50;
	/** From here on an enemy this close sets it off early. */
	public static final int ARM_TICKS = 12;
	public static final double TOUCH_RANGE = 0.6;
	public static final double KNOCK = 1.2;
	public static final double LIFT = 0.55;
	/** The block blast (mobGriefing and the terrain setting must allow it). */
	public static final float BLOCK_POWER = 2.0f;
	/** The barrel leaves his hands this long after the press. */
	public static final int HEAVE_TICKS = 5;
	private static final int POSE_TICKS = 15;

	private Mk4DepthCharge() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.BARREL, ENERGY), (p, pressed) -> {
			if (pressed) {
				go(p);
			}
		});
	}

	private static void go(ServerPlayer p) {
		IronManSneakC.wentOff(p, SUIT);
		int[] age = { 0 };
		EraOneSneakC.start(p, SUIT, pl -> {
			if (++age[0] < HEAVE_TICKS) {
				return true;
			}
			release(pl);
			return false;
		});
		IronManComicAccess.pose(p, EraOneSneakC.POSE_DEPTH_CHARGE, POSE_TICKS);
		IronManSounds.play(p, SoundEvents.BARREL_OPEN, 0.8f, 0.7f);
		IronManSounds.play(p, IronManSounds.SERVO, 0.7f, 0.8f);
	}

	private static void release(ServerPlayer p) {
		Vec3 dir = EraOneSneakC.flatLook(p);
		Vec3 at = p.position().add(dir.scale(EraOneSneakC.clearAhead(p, dir, 0.9))).add(0, 0.7, 0);
		DepthChargeEntity.drop(p, at, dir.scale(0.28).add(0, 0.08, 0));
		IronManSounds.play(p, SoundEvents.CHAIN_BREAK, 0.9f, 0.7f);
		IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.7f, 0.6f);
	}

	/** Damage {@code dist} blocks from a charge that goes off {@code wet} (under water) or dry. */
	public static float damageAt(double dist, boolean wet) {
		double radius = wet ? WATER_RADIUS : RADIUS;
		double k = Math.max(0.0, Math.min(1.0, (dist - FULL_RADIUS) / (radius - FULL_RADIUS)));
		return (float) ((wet ? WATER_DAMAGE : DAMAGE) * (1.0 - (1.0 - EDGE_FACTOR) * k));
	}
}
