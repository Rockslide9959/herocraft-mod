package com.projecthero.mod.ironman.ability.era3.sneakc;

import java.util.List;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XIV Legion Command, Sneak + C: <b>Twin Beam</b>. A hologram of the suit steps out beside the wearer and both fire at what the
 * wearer aims at for two seconds. The hologram is only light: it is drawn by the clients and can't be hit. The wearer's beam can lock in a
 * beam clash; the clock then waits. Between Commander's Blow (28) and House Party (30 to 75).
 */
public final class Mk15TwinBeam {
	public static final String SUIT = EraThree.LEGION, ID = "e3mk15_twin_beam";
	public static final double RANGE = 40.0, WIDTH = 0.7;
	/** Each beam, every {@link #HIT_EVERY}: four hits from two beams, 64 in all. */
	public static final float DAMAGE = 8f;
	public static final int STEP_OUT_TICKS = 8, FIRE_TICKS = 40, HIT_EVERY = 10;
	public static final float ENERGY = 55f;
	public static final int COOLDOWN_TICKS = 18 * 20;
	public static final float CLASH_POWER = 2f;
	public static final int COLOUR = 0xFFE0A0, HOLO_COLOUR = 0x6FE3FF;
	/** Where the hologram stands: this far to the side and ahead. */
	public static final double SIDE = 1.5, AHEAD = 1.0;

	private Mk15TwinBeam() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.SPECTRAL_ARROW, ENERGY), EraThreeSneakC.onPress(Mk15TwinBeam::press));
	}

	/** The hologram's feet next to feet {@code pos} facing {@code yaw}; {@code side} 1 = right, -1 = left (both sides of the game). */
	public static Vec3 holoAt(Vec3 pos, float yaw, int side, double scale) {
		Vec3 f = Vec3.directionFromRotation(0f, yaw);
		return pos.add(f.scale(AHEAD * scale)).add(-f.z * SIDE * side * scale, 0, f.x * SIDE * side * scale);
	}

	/** The palm a beam leaves from: the wearer's on the hologram's side, the hologram's on the wearer's. */
	public static Vec3 palm(Vec3 feet, Vec3 look, float yaw, int arm, double scale) {
		Vec3 f = Vec3.directionFromRotation(0f, yaw);
		return feet.add(0, 1.3 * scale, 0).add(-f.z * 0.33 * arm * scale, 0, f.x * 0.33 * arm * scale).add(look.scale(0.75 * scale));
	}

	/** The palm of {@code p}'s hologram ({@code holo}) or its own. */
	private static Vec3 palm(Player p, boolean holo, int side) {
		Vec3 feet = holo ? holoAt(p.position(), p.getYRot(), side, p.getScale()) : p.position();
		return palm(feet, p.getLookAngle(), p.getYRot(), holo ? -side : side, p.getScale());
	}

	private static void press(ServerPlayer p) {
		// on the right, or on the left with a wall there
		Vec3 chest = p.position().add(0, 1, 0);
		int side = EraThreeSneakC.clear(p, chest, holoAt(chest, p.getYRot(), 1, p.getScale() * 1.2))
				|| !EraThreeSneakC.clear(p, chest, holoAt(chest, p.getYRot(), -1, p.getScale() * 1.2)) ? 1 : -1;
		ServerLevel level = p.serverLevel();
		Vec3 at = holoAt(p.position(), p.getYRot(), side, p.getScale());
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 24, 0.3, 0.6, 0.3, 0.1);
		EraOneMk34Access.soundAt(level, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 1.3f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.0f, 1.1f);
		EraThreeSneakC.start(p, SUIT, new Firing(side));
	}

	private static final class Firing implements EraThreeSneakC.Run {
		private final int side;
		private int tick;

		Firing(int side) {
			this.side = side;
		}

		@Override
		public boolean tick(ServerPlayer p) {
			IronManAbilityFx.hold(p, side > 0 ? EraThreeSneakC.POSE_TWIN : EraThreeSneakC.POSE_TWIN_LEFT);
			int t = tick++ - STEP_OUT_TICKS;
			if (t < 0) {
				EraThreeSneakC.fx(p, EraThreeSneakC.FX_TWIN, side, Vec3.ZERO, Vec3.ZERO, 0);
				return true;
			}
			if (t >= FIRE_TICKS) {
				return false;
			}
			LivingEntity aimed = EraOneMk34Access.target(p, RANGE);
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			Vec3 aim = aimed != null ? EraOneMk34Access.centre(aimed) : eye.add(look.scale(EraOneMk34Access.wallDistance(p, eye, look, RANGE)));
			Vec3 from = palm(p, false, side), dir = aim.subtract(from).normalize();
			if (BeamClash.locked(p)) {
				BeamClash.report(p, from, dir, RANGE, CLASH_POWER, COLOUR);
				EraThreeSneakC.fx(p, EraThreeSneakC.FX_TWIN, side, Vec3.ZERO, Vec3.ZERO, 0);
				tick--; // the clash draws and settles it; the clock waits
				return true;
			}
			boolean hits = t % HIT_EVERY == 0;
			Vec3 end = beam(p, from, dir, hits), end2 = beam(p, palm(p, true, side), aim.subtract(palm(p, true, side)).normalize(), hits);
			BeamClash.report(p, from, dir, from.distanceTo(end), CLASH_POWER, COLOUR);
			EraThreeSneakC.fx(p, EraThreeSneakC.FX_TWIN, side, end, end2, 1);
			if (t == 0) {
				EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.1f, 1.0f);
			}
			if (t % 8 == 0) {
				EraOneMk34Access.sound(p, IronManSounds.BEAM_CRACKLE, 0.9f, 1.2f);
			}
			return true;
		}

		/** One beam, stopping at the first wall or enemy; returns where it ends. */
		private static Vec3 beam(ServerPlayer p, Vec3 from, Vec3 dir, boolean hits) {
			Vec3 end = from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, RANGE)));
			List<LivingEntity> in = EraOneMk34Access.along(p, from, end, WIDTH);
			if (!in.isEmpty()) {
				LivingEntity e = in.get(0);
				end = EraOneMk34Access.centre(e);
				if (hits && EraOneMk34Access.hit(p, e, DAMAGE)) {
					EraOneMk34Access.shove(e, from, 0.25, 0.05);
				}
			}
			if (p.tickCount % 2 == 0) {
				p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 4, 0.15, 0.15, 0.15, 0.15);
			}
			return end;
		}

		@Override
		public void end(ServerPlayer p) {
			if (p.isAlive() && !p.hasDisconnected()) {
				Vec3 at = holoAt(p.position(), p.getYRot(), side, p.getScale());
				p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 30, 0.3, 0.7, 0.3, 0.15);
				EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_END, 0.9f, 1.3f);
			}
		}
	}
}
