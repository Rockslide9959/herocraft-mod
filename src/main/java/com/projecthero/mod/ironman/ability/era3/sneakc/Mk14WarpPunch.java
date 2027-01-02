package com.projecthero.mod.ironman.ability.era3.sneakc;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XIII Starbound, Sneak + C: <b>Warp Punch</b>. A portal opens at the fist and another behind the enemy looked at, up to 40
 * blocks off and in sight; the punch comes out there and knocks them toward you (a boss stands its ground). Between Star Cutter (24) and
 * the Orbital Lance (12 every half second for 6 s).
 */
public final class Mk14WarpPunch {
	public static final String SUIT = EraThree.STARBOUND, ID = "e3mk14_warp_punch";
	public static final double RANGE = 40.0;
	public static final float DAMAGE = 38f;
	public static final double SHOVE = 1.6;
	public static final float ENERGY = 30f;
	public static final int COOLDOWN_TICKS = 9 * 20;
	/** The portals open, the fist lands, the portals shut. */
	public static final int HIT_TICK = 8, TICKS = 18;
	/** The far portal stands this far behind them (nearer with a wall there). */
	public static final double BEHIND = 0.9;

	private Mk14WarpPunch() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.ENDER_EYE, ENERGY), EraThreeSneakC.onPress(Mk14WarpPunch::press));
	}

	private static void press(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, RANGE);
		if (t == null || !EraThreeSneakC.clear(p, p.getEyePosition(), EraOneMk34Access.centre(t)) && !EraThreeSneakC.clear(p, p.getEyePosition(), t.getEyePosition())) {
			EraThreeSneakC.say(p, "no_target");
			return;
		}
		Vec3 c = EraOneMk34Access.centre(t), away = EraThreeSneakC.flat(c.subtract(p.position()));
		double half = t.getBbWidth() / 2, gap = Math.max(half * 0.5, Math.min(half + BEHIND, EraOneMk34Access.wallDistance(p, c, away, half + BEHIND + 0.2) - 0.15));
		Vec3 offset = away.scale(gap);
		int id = t.getId();
		ServerLevel level = p.serverLevel();
		EraThreeSneakC.fx(p, EraThreeSneakC.FX_WARP, id, c, offset, TICKS);
		EraOneMk34Access.pose(p, EraThreeSneakC.POSE_WARP, TICKS);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.PORTAL_TRIGGER, 0.35f, 2.0f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ENDER_EYE_DEATH, 1.2f, 0.7f);
		int[] tick = { 0 };
		EraThreeSneakC.start(p, SUIT, w -> {
			if (++tick[0] < HIT_TICK) {
				return true;
			}
			if (w.level().getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				land(w, e, offset);
			}
			return false;
		});
	}

	private static void land(ServerPlayer p, LivingEntity e, Vec3 offset) {
		ServerLevel level = p.serverLevel();
		Vec3 c = EraOneMk34Access.centre(e), out = c.add(offset);
		boolean hit = EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, DAMAGE);
		if (hit && !EraOneMk5Moves.boss(e)) {
			EraOneMk34Access.shove(e, e.position().add(offset), SHOVE, 0.35);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 24, 0.3, 0.4, 0.3, 0.6);
		level.sendParticles(ParticleTypes.PORTAL, out.x, out.y, out.z, 30, 0.3, 0.3, 0.3, 0.6);
		EraOneMk34Access.soundAt(level, c, IronManSounds.PUNCH, 1.4f, 0.7f);
		EraOneMk34Access.soundAt(level, c, IronManSounds.ENERGY_IMPACT, 1.1f, 0.8f);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.7f, 0.9f);
	}
}
