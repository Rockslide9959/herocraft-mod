package com.projecthero.mod.ironman.ability.era1;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.BarrierEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the mark 11 needs more abilities that use its barrier abilities, these barrier abilities need to take more power to
 * use"): the Mk XI Sentinel's four wheel barriers ({@link BarrierEntity}) and what every barrier of its costs. Used without a break (all
 * four, the Aegis Dome and the Energy Shield) they empty a full reactor in about a minute; one at the right moment barely shows.
 */
public final class EraThreeBarriers {
	/** What a shot that isn't an arrow takes off a barrier (as on the dome). */
	public static final float SHOT_DAMAGE = 12f;
	/** How far from a hit's victim a wall can still be the thing in the way. */
	public static final double WALL_REACH = 40.0;

	public static final float WALL_WIDTH = 7f, WALL_HEIGHT = 4f;
	public static final double WALL_AHEAD = 3.0;
	public static final float WALL_HP = 260f;
	public static final int WALL_TICKS = 240;
	/** What an enemy (a boss) pushing against it takes off it a second. */
	public static final float WALL_PUSH_WEAR = 3f, WALL_BOSS_WEAR = 20f;
	public static final float WALL_ENERGY = 120f;
	public static final int WALL_COOLDOWN_TICKS = 18 * 20;

	public static final float DISC_RADIUS = 0.55f;
	public static final double DISC_SPEED = 1.5;
	public static final double DISC_RANGE = 24.0;
	public static final double DISC_BOUNCE = 10.0;
	public static final int DISC_HITS = 6;
	public static final float DISC_DAMAGE = 14f;
	public static final int DISC_MAX_TICKS = 140;
	public static final float DISC_ENERGY = 60f;
	public static final int DISC_COOLDOWN_TICKS = 8 * 20;

	public static final double CAGE_RANGE = 24.0;
	public static final float CAGE_HP = 150f;
	public static final int CAGE_TICKS = 100;
	public static final int CAGE_BOSS_TICKS = 25;
	public static final float CAGE_ENERGY = 110f;
	public static final int CAGE_COOLDOWN_TICKS = 20 * 20;

	public static final double LINK_RANGE = 30.0;
	public static final float LINK_HP = 100f;
	public static final int LINK_TICKS = 200;
	public static final float LINK_ENERGY = 90f;
	public static final int LINK_COOLDOWN_TICKS = 20 * 20;

	// the Sentinel's Energy Shield (every other suit: ArmourySpec's)
	public static final float SHIELD_RAISE_ENERGY = 20f;
	public static final float SHIELD_ENERGY_PER_SECOND = 10f;
	/** Reactor per point of damage it stops. */
	public static final float SHIELD_ENERGY_PER_DAMAGE = 0.5f;

	private EraThreeBarriers() {
	}

	static boolean wall(ServerPlayer p) {
		Vec3 f = EraOneMk1Moves.flatLook(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(f.scale(WALL_AHEAD)).add(0, 1.0, 0));
		if (Math.abs(at.y - p.getY()) > 4.0) {
			at = new Vec3(at.x, p.getY(), at.z); // off a ledge or up in the air: level with your feet
		}
		BarrierEntity.wall(p, at, p.getYRot());
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_SHIELD_BASH, IronManAbilityFx.MK7_BASH_TICKS);
		return true;
	}

	static boolean disc(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, DISC_RANGE);
		Vec3 from = p.getEyePosition().add(0, -0.35, 0).add(p.getLookAngle().scale(0.8));
		BarrierEntity.disc(p, from, t != null ? EraOneMk34Access.centre(t).subtract(from) : p.getLookAngle(), t);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		return true;
	}

	static boolean cage(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, CAGE_RANGE);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
			return false;
		}
		BarrierEntity.cage(p, t);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_GRAB, 14);
		return true;
	}

	static boolean link(ServerPlayer p) {
		LivingEntity friend = EraThreeSentinel.friendInSight(p, LINK_RANGE);
		BarrierEntity.link(p, friend == null ? p : friend);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_MAGNET, 12);
		p.displayClientMessage(friend == null ? Component.translatable("message.projecthero.ironman.e3mk11.link_self")
				: Component.translatable("message.projecthero.ironman.e3mk11.link_on", friend.getDisplayName()), true);
		return true;
	}
}
