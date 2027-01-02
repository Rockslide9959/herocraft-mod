package com.projecthero.mod.ironman.ability.era3.sneakc;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XII Wraith, Sneak + C: <b>Thousand Cuts</b>. The wearer vanishes and is at up to five enemies one after another, a dark blur
 * between them, and stands behind the last one when it is over. There are always five cuts: with fewer enemies they go round again, and a
 * cut on someone already cut does {@link #REPEAT_DAMAGE}. Bosses are cut like anyone else. Every stop is a place the wearer fits, in sight
 * of the enemy, with floor under it and no lava or fire; where there is none the cut lands and the wearer stays put.
 */
public final class Mk12ThousandCuts {
	public static final String SUIT = EraThree.WRAITH, ID = "e3mk12_thousand_cuts";
	public static final double RADIUS = 10.0;
	public static final int CUTS = 5;
	/** The first cut on each enemy, and every one after it: 26 each on five, 50 on one alone (Backstab Blink 24 to 36). */
	public static final float DAMAGE = 26f, REPEAT_DAMAGE = 6f;
	public static final float ENERGY = 40f;
	public static final int COOLDOWN_TICKS = 13 * 20;
	/** Gone for this long before the first cut, then one cut this often. */
	public static final int FIRST_TICKS = 4, EVERY_TICKS = 4;
	/** A floor at most this far below, unless flying. */
	private static final double MAX_DROP = 3.0;

	private static final DustParticleOptions DARK = new DustParticleOptions(new org.joml.Vector3f(0.12f, 0.1f, 0.18f), 1.3f);

	private Mk12ThousandCuts() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.NETHERITE_SWORD, ENERGY),
				EraThreeSneakC.onPress(Mk12ThousandCuts::press));
	}

	/** Who gets cut, in order: the one aimed at first, then always the nearest to the last, each in sight of the one before. */
	static List<LivingEntity> victims(ServerPlayer p) {
		List<LivingEntity> left = com.projecthero.mod.ironman.IronManTargetFilter.picks(p.level(), p, HeroTargets.around(p.position(), RADIUS));
		left.removeIf(e -> e.distanceTo(p) > RADIUS + e.getBbWidth() / 2);
		LivingEntity aimed = EraOneMk34Access.target(p, RADIUS);
		if (aimed != null && !left.contains(aimed)) {
			left.add(aimed);
		}
		List<LivingEntity> out = new ArrayList<>();
		Vec3 from = p.getEyePosition();
		while (out.size() < CUTS) {
			LivingEntity best = null;
			for (LivingEntity e : left) {
				if (!EraThreeSneakC.clear(p, from, EraOneMk34Access.centre(e))) {
					continue;
				}
				if (out.isEmpty() && e == aimed) {
					best = e;
					break;
				}
				if (best == null || e.distanceToSqr(from) < best.distanceToSqr(from)) {
					best = e;
				}
			}
			if (best == null) {
				break;
			}
			out.add(best);
			left.remove(best);
			from = EraOneMk34Access.centre(best);
		}
		return out;
	}

	/** A place to stand by {@code t}, {@code turn} degrees round from its back if that is free, else the next free one round it; or null. */
	static Vec3 stand(ServerPlayer p, LivingEntity t, float turn) {
		double gap = t.getBbWidth() * 0.5 + 0.8;
		for (int off : new int[] { 0, 45, -45, 90, -90, 135, -135, 180 }) {
			Vec3 dir = Vec3.directionFromRotation(0f, t.yBodyRot + 180f + turn + off);
			for (double up = 0.0; up <= 1.01; up += 0.5) {
				Vec3 at = t.position().add(dir.scale(gap)).add(0, up, 0);
				if (safe(p, t, at)) {
					return at;
				}
			}
		}
		return null;
	}

	private static boolean safe(ServerPlayer p, LivingEntity t, Vec3 at) {
		AABB box = p.getDimensions(Pose.STANDING).makeBoundingBox(at);
		if (!p.level().noCollision(p, box) || !EraThreeSneakC.clear(p, EraOneMk34Access.centre(t), at.add(0, 1, 0))) {
			return false;
		}
		boolean flying = IronManFlight.isFlying(p);
		if (!flying && EraOneMk34Access.wallDistance(p, at.add(0, 0.1, 0), new Vec3(0, -1, 0), MAX_DROP + 0.1) > MAX_DROP) {
			return false;
		}
		AABB around = flying ? box : box.expandTowards(0, -1, 0);
		return BlockPos.betweenClosedStream(around).noneMatch(b -> {
			var st = p.level().getBlockState(b);
			return st.getFluidState().is(FluidTags.LAVA) || st.is(BlockTags.FIRE);
		});
	}

	private static void press(ServerPlayer p) {
		List<LivingEntity> victims = victims(p);
		if (victims.isEmpty()) {
			EraThreeSneakC.say(p, "no_enemies");
			return;
		}
		ServerLevel level = p.serverLevel();
		p.stopRiding();
		vanish(p);
		level.sendParticles(DARK, p.getX(), p.getY() + 1, p.getZ(), 24, 0.3, 0.6, 0.3, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 10, 0.25, 0.5, 0.25, 0.02);
		EraOneMk34Access.soundAt(level, p.position(), IronManSounds.BLADE_EXTEND, 0.9f, 1.3f);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.7f, 1.6f);
		EraThreeSneakC.start(p, SUIT, new Cutting(victims));
	}

	private static final class Cutting implements EraThreeSneakC.Run {
		private final int[] ids;
		private final boolean[] cut;
		private int tick, done;

		Cutting(List<LivingEntity> victims) {
			ids = victims.stream().mapToInt(LivingEntity::getId).toArray();
			cut = new boolean[ids.length];
		}

		/** The next one round still standing and near, or -1. */
		private int next(ServerPlayer p) {
			for (int i = 0; i < ids.length; i++) {
				int k = (done + i) % ids.length;
				if (p.level().getEntity(ids[k]) instanceof LivingEntity e && e.isAlive() && e.distanceTo(p) < RADIUS * 2.5 && HeroTargets.canHarm(p, e)) {
					return k;
				}
			}
			return -1;
		}

		@Override
		public boolean tick(ServerPlayer p) {
			vanish(p);
			if (++tick < FIRST_TICKS || (tick - FIRST_TICKS) % EVERY_TICKS != 0) {
				return true;
			}
			int k = next(p);
			if (k < 0) {
				return false;
			}
			LivingEntity t = (LivingEntity) p.level().getEntity(ids[k]);
			boolean last = done == CUTS - 1;
			Vec3 from = p.position(), at = stand(p, t, last ? 0f : (done * 144f + 72f) % 360f);
			if (at != null) {
				Vec3 look = EraOneMk34Access.centre(t).subtract(at.add(0, p.getEyeHeight(Pose.STANDING), 0));
				float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
				float pitch = (float) -(Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
				p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, Mth.clamp(pitch, -60f, 60f));
				p.resetFallDistance();
				EraThreeSneakC.fx(p, EraThreeSneakC.FX_BLUR, 0, from, at, 10);
			}
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, cut[k] ? REPEAT_DAMAGE : DAMAGE);
			cut[k] = true;
			Vec3 c = EraOneMk34Access.centre(t);
			EraThreeSneakC.fx(p, EraThreeSneakC.FX_SLASH, 0, c, new Vec3((done % 2 == 0 ? 0.6 : -0.6) + done * 0.25, 0.9 + t.getBbWidth() * 0.6, 0), 7);
			p.serverLevel().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.25, 0.35, 0.25, 0.3);
			EraOneMk34Access.soundAt(p.serverLevel(), c, IronManSounds.BLADE_RING, 0.9f, 1.1f + done * 0.12f);
			EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.5f);
			return ++done < CUTS;
		}

		@Override
		public void end(ServerPlayer p) {
			MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
			if (inv != null && inv.isAmbient() && !inv.isVisible() && inv.getDuration() <= 20) {
				p.removeEffect(MobEffects.INVISIBILITY);
			}
			if (p.isAlive() && !p.hasDisconnected()) {
				p.serverLevel().sendParticles(DARK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0);
				EraOneMk34Access.pose(p, EraThreeSneakC.POSE_CUTS_END, 14);
				EraOneMk34Access.sound(p, IronManSounds.BLADE_RETRACT, 0.8f, 1.2f);
			}
		}
	}

	/** The cloak's own short, hidden Invisibility (an invisible Iron Man's armour is not drawn), kept up every tick. */
	private static void vanish(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv == null || inv.isAmbient() && inv.getDuration() < 10) {
			p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false, false));
		}
	}
}
