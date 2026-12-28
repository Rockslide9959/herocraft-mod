package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.other.SpiderBotEntity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.sentinel.entity.SentinelRobot;
import com.projecthero.mod.ultron.contagion.entity.ContagionStructureEntity;
import com.projecthero.mod.ultron.entity.UltronDroneEntity;
import com.projecthero.mod.ultron.entity.UltronFistRocketEntity;
import com.projecthero.mod.ultron.entity.UltronPylonEntity;
import com.projecthero.mod.ultron.entity.UltronRobot;
import com.projecthero.mod.vision.VisionMind;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVI Extremis: a hacked machine fights for whoever hacked it. Its own mind is switched off ({@code setNoAi}) and this class flies
 * and fires it, so one piece of code works for every kind of robot. It picks its targets by {@link HeroTargets#isHostile} -- never a villager,
 * a pet, a squad mate or its owner -- and {@code HeroTargets.ownerOf} names the hacker while it lasts, so nobody on his side shoots it.
 *
 * <p>Nothing of it is saved: a tag on the entity gives it its own mind back if it is unloaded in the middle.
 */
public final class MachineHack {
	public static final int TICKS = 300, MOST = 3, SHOT_EVERY = 16;
	public static final float SHOT_DAMAGE = 9f;
	public static final double RANGE = 24.0;
	private static final double KEEP = 7.0, SPEED = 0.42;
	private static final String TAG = "projecthero.hacked";

	private static final class Hack {
		final Mob mob;
		final UUID owner;
		long until;
		int reload = 10;
		LivingEntity target;

		Hack(Mob mob, UUID owner) {
			this.mob = mob;
			this.owner = owner;
		}
	}

	private static final List<Hack> LIVE = new ArrayList<>();

	private MachineHack() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(MachineHack::serverTick);
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob m && m.getTags().contains(TAG) && LIVE.stream().noneMatch(h -> h.mob == m)) {
				m.removeTag(TAG);
				m.setNoAi(false);
			}
		});
	}

	static void clear() {
		LIVE.clear();
	}

	/** Who has hacked {@code e}, or null. Either side. */
	public static UUID hacker(Entity e) {
		return e instanceof Mob ? e.getAttachedOrElse(ModAttachments.MACHINE_HACKER, null) : null;
	}

	/** A robot of any kind: what an EMP stops and a magnet grips hardest. */
	public static boolean machine(Entity e) {
		return e instanceof UltronRobot || e instanceof DoombotEntity || e instanceof SentinelRobot || e instanceof SpiderBotEntity
				|| e instanceof com.projecthero.mod.ironman.drone.IronManDroneEntity;
	}

	/** Robots that move and are nobody's already; no boss, no structure, no giant. */
	public static boolean hackable(ServerPlayer p, LivingEntity e) {
		return e instanceof Mob m && machine(e) && !VisionMind.isBoss(e) && !EraFourCommon.immovable(e) && e.getBbHeight() < 4f && !m.isNoAi()
				&& !(e instanceof ContagionStructureEntity || e instanceof UltronPylonEntity || e instanceof UltronFistRocketEntity
						|| e instanceof UltronDroneEntity d && d.isShieldCarrier())
				&& HeroTargets.ownerOf(e) == null && HeroTargets.canHarm(p, e);
	}

	public static void take(ServerPlayer p, Mob mob, int ticks) {
		List<Hack> mine = LIVE.stream().filter(h -> h.owner.equals(p.getUUID())).toList();
		if (mine.size() >= MOST) {
			free(mine.get(0), true); // the oldest one goes
		}
		Hack h = new Hack(mob, p.getUUID());
		h.until = p.level().getGameTime() + ticks;
		LIVE.add(h);
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		mob.getNavigation().stop();
		mob.setDeltaMovement(Vec3.ZERO);
		mob.addTag(TAG);
		mob.setNoAi(true);
		mob.setAttached(ModAttachments.MACHINE_HACKER, p.getUUID());
		EraOneMk34Access.privateMark(p, List.of(mob), ticks);
		Vec3 c = EraOneMk34Access.centre(mob);
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 24, 0.4, 0.5, 0.4, 0.2);
		EraOneMk34Access.soundAt(p.serverLevel(), c, IronManSounds.SCAN_CHIRP, 1.0f, 0.7f);
	}

	private static void free(Hack h, boolean show) {
		LIVE.remove(h);
		Mob m = h.mob;
		m.removeTag(TAG);
		m.removeAttached(ModAttachments.MACHINE_HACKER);
		if (m.isRemoved()) {
			return;
		}
		m.setNoAi(false);
		m.setTarget(null);
		m.setLastHurtByMob(null);
		if (show && m.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SMOKE, m.getX(), m.getEyeY(), m.getZ(), 8, 0.3, 0.2, 0.3, 0.01);
		}
	}

	/** The hacker's link is gone (death, a log-out, the suit off). */
	static void release(ServerPlayer p) {
		if (!LIVE.isEmpty()) {
			List.copyOf(LIVE).stream().filter(h -> h.owner.equals(p.getUUID())).forEach(h -> free(h, true));
		}
	}

	private static void serverTick(MinecraftServer server) {
		if (LIVE.isEmpty()) {
			return;
		}
		for (Hack h : List.copyOf(LIVE)) {
			ServerPlayer p = server.getPlayerList().getPlayer(h.owner);
			if (p == null || !p.isAlive() || !h.mob.isAlive() || h.mob.isRemoved() || h.mob.level() != p.level() || h.mob.level().getGameTime() >= h.until) {
				free(h, h.mob.isAlive());
			} else {
				drive(p, h);
			}
		}
	}

	/** Gametests: one tick of every machine {@code p} has hacked. */
	public static void tickForTests(ServerPlayer p) {
		for (Hack h : List.copyOf(LIVE)) {
			if (h.owner.equals(p.getUUID())) {
				drive(p, h);
			}
		}
	}

	public static void freeForTests(ServerPlayer p) {
		release(p);
	}

	private static void drive(ServerPlayer p, Hack h) {
		Mob m = h.mob;
		ServerLevel level = (ServerLevel) m.level();
		LivingEntity t = h.target;
		if (t == null || !t.isAlive() || t.level() != level || m.distanceToSqr(t) > RANGE * RANGE * 1.5 || !HeroTargets.isHostile(p, t)) {
			h.target = t = null;
		}
		if (t == null && m.tickCount % 5 == 0) {
			h.target = t = HeroTargets.hostiles(level, p, m.getBoundingBox().inflate(RANGE)).stream()
					.filter(e -> e != m && m.distanceToSqr(e) <= RANGE * RANGE && m.hasLineOfSight(e)).min(Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
		}
		boolean flies = m.isNoGravity();
		Vec3 focus = t != null ? t.position() : p.position();
		Vec3 off = m.position().subtract(focus).multiply(1, 0, 1);
		double far = off.length();
		Vec3 out = far < 0.01 ? new Vec3(1, 0, 0) : off.scale(1 / far);
		Vec3 side = new Vec3(-out.z, 0, out.x).scale((m.getId() & 1) == 0 ? 0.12 : -0.12); // round it, so it is no sitting target
		double wrong = (t != null ? KEEP : 4.0) - far;
		Vec3 v = Math.abs(wrong) < 1.0 ? t != null ? side : Vec3.ZERO : out.scale(Mth.clamp(wrong * 0.15, -SPEED, SPEED)).add(t != null ? side : Vec3.ZERO);
		double up = flies ? Mth.clamp((focus.y + 2.2 + 0.3 * Math.sin(m.tickCount * 0.1) - m.getY()) * 0.15, -0.3, 0.3) : -0.4;
		m.move(MoverType.SELF, new Vec3(v.x, up, v.z));
		m.resetFallDistance();
		Vec3 look = (t != null ? EraOneMk34Access.centre(t) : p.getEyePosition()).subtract(m.getEyePosition());
		float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
		m.setYRot(yaw);
		m.setYBodyRot(yaw);
		m.setYHeadRot(yaw);
		m.setXRot((float) -(Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
		if (m.tickCount % 8 == 0) {
			level.sendParticles(EraFourExtremis.HOT, m.getX(), m.getEyeY() + 0.4, m.getZ(), 2, 0.2, 0.1, 0.2, 0);
		}
		if (t != null && --h.reload <= 0) {
			if (!m.hasLineOfSight(t)) {
				h.reload = 5;
				h.target = null;
				return;
			}
			h.reload = SHOT_EVERY;
			Vec3 from = m.position().add(0, m.getBbHeight() * 0.65, 0).add(look.normalize().scale(m.getBbWidth() * 0.6)), to = EraOneMk34Access.centre(t);
			BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m));
			EraOneMk34Access.broadcastBeam(p, from, wall.getType() == HitResult.Type.MISS ? to : wall.getLocation(), 0);
			IronManSounds.play(m, IronManSounds.REPULSOR_BLAST, 0.6f, 1.4f);
			if (wall.getType() == HitResult.Type.MISS) {
				boolean was = EraThreeCommon.sentryActing;
				EraThreeCommon.sentryActing = true; // the owner's name, not his own attack
				try {
					EraOneMk34Access.hit(p, t, SHOT_DAMAGE);
				} finally {
					EraThreeCommon.sentryActing = was;
				}
			}
		}
	}
}
