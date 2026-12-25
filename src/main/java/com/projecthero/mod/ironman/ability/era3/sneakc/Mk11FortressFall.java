package com.projecthero.mod.ironman.ability.era3.sneakc;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XI Sentinel, Sneak + C: <b>Fortress Fall</b>. A shield of light seven blocks tall comes together in the sky over the spot you
 * look at and slams down point first. Breaks no blocks. Between Bulwark Bash (26) and a whole Unibeam (18 every half second).
 */
public final class Mk11FortressFall {
	public static final String SUIT = EraThree.SENTINEL, ID = "e3mk11_fortress_fall";
	public static final double RANGE = 32.0, RADIUS = 5.0, INNER_RADIUS = 2.2;
	/** Under it, and out to {@link #RADIUS}. */
	public static final float DAMAGE = 36f, EDGE_DAMAGE = 27f;
	/** Like the suit's other barriers it takes a lot of power. */
	public static final float ENERGY = 110f;
	public static final int COOLDOWN_TICKS = 16 * 20;
	/** How high it forms (lower under a roof), how long that takes, and how long it falls and then stands. */
	public static final double HEIGHT = 14.0, MIN_HEIGHT = 3.0;
	public static final int FORM_TICKS = 14, FALL_TICKS = 5, STAND_TICKS = 18;
	public static final int SLOW_TICKS = 40;

	private Mk11FortressFall() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.SHIELD, ENERGY), EraThreeSneakC.onPress(Mk11FortressFall::press));
	}

	/** The ground at or under what the player looks at; null = nothing there. */
	private static Vec3 spot(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, RANGE);
		Vec3 at;
		if (t != null) {
			at = t.position().add(0, 0.5, 0);
		} else {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			at = eye.add(look.scale(Math.max(0, EraOneMk34Access.wallDistance(p, eye, look, RANGE) - 0.3)));
		}
		BlockHitResult hit = p.level().clip(new ClipContext(at.add(0, 0.2, 0), at.subtract(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	private static void press(ServerPlayer p) {
		Vec3 spot = spot(p);
		if (spot == null) {
			EraThreeSneakC.say(p, "no_ground");
			return;
		}
		double room = EraOneMk34Access.wallDistance(p, spot.add(0, 1, 0), new Vec3(0, 1, 0), HEIGHT);
		double height = Math.max(MIN_HEIGHT, room);
		Vec3 to = EraThreeSneakC.flat(spot.subtract(p.position()));
		EraThreeSneakC.fx(p, EraThreeSneakC.FX_SHIELD, 0, spot, new Vec3(height, Math.atan2(to.x, to.z), 0), FORM_TICKS + FALL_TICKS + STAND_TICKS);
		EraOneMk34Access.pose(p, EraThreeSneakC.POSE_FORTRESS, FORM_TICKS + FALL_TICKS + 11);
		Vec3 sky = spot.add(0, height, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), sky, IronManSounds.SHIELD_UP, 1.6f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), sky, SoundEvents.BEACON_ACTIVATE, 1.2f, 1.4f);
		int[] t = { 0 };
		EraThreeSneakC.start(p, SUIT, w -> {
			t[0]++;
			if (t[0] == FORM_TICKS) {
				EraOneMk34Access.soundAt(w.serverLevel(), sky, SoundEvents.TRIDENT_RIPTIDE_3, 1.2f, 0.6f);
			}
			if (t[0] < FORM_TICKS + FALL_TICKS) {
				return true;
			}
			land(w, spot);
			return false;
		});
	}

	private static void land(ServerPlayer p, Vec3 spot) {
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : EraOneMk34Access.around(p, spot.add(0, 0.8, 0), RADIUS)) {
			boolean under = e.position().subtract(spot).horizontalDistance() - e.getBbWidth() / 2 <= INNER_RADIUS;
			if (EraOneMk34Access.hit(p, e, under ? DAMAGE : EDGE_DAMAGE)) {
				EraOneMk34Access.shove(e, spot, 0.8, 0.5);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 1), p);
			}
		}
		EraOneMk34Access.groundRing(level, spot, 1.4, 14);
		EraOneMk34Access.groundRing(level, spot, RADIUS * 0.8, 30);
		EraOneMk34Access.ring(level, spot.add(0, 0.3, 0), RADIUS, IronManArmoury.SHIELD_STYLE.dustBig(), 48);
		level.sendParticles(ParticleTypes.EXPLOSION, spot.x, spot.y + 0.5, spot.z, 3, 0.8, 0.2, 0.8, 0);
		level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 1, spot.z, 40, 1.2, 0.8, 1.2, 0.15);
		EraOneMk34Access.soundAt(level, spot, SoundEvents.ANVIL_LAND, 1.4f, 0.5f);
		EraOneMk34Access.soundAt(level, spot, SoundEvents.GENERIC_EXPLODE, 1.3f, 0.7f);
		EraOneMk34Access.soundAt(level, spot, IronManSounds.SHIELD_DEFLECT, 1.5f, 0.6f);
	}
}
