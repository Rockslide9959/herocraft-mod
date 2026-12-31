package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EndoSymArsenal;
import com.projecthero.mod.ironman.ability.era1.EraFourHold;
import com.projecthero.mod.ironman.ability.era1.GodkillerArsenal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what the weapons of the Mk XVII to XX leave in the world, as {@link ArsenalEntity} kinds from {@link ArsenalEntity#BOLT} up. An
 * entity's {@code count} is its colour, except where a kind says otherwise. Drawn by the client's {@code EraFourWorldRenderer}.
 */
public final class EraFourWorld {
	/** What a flying thing does. {@code grow}: it does this many times its damage at the end of its range. */
	static final class Shot {
		double speed, range, width = 0.35;
		float damage, splash, grow = 1f;
		double radius;
		boolean pierce;
		int side;
		int fuse; // > 0: it sticks to what it hits and bursts after so many ticks
		float burst;
	}

	private EraFourWorld() {
	}

	private static ArsenalEntity shot(ServerPlayer p, int kind, Vec3 from, Vec3 dir, Shot s, int rgb, float size) {
		ArsenalEntity a = ArsenalEntity.make(p, kind, from, (int) Math.ceil(s.range / s.speed) + 1);
		a.shot = s;
		a.way = dir.normalize();
		a.face(a.way);
		a.look(rgb, -1, size);
		return ArsenalEntity.add(p, a);
	}

	/** A ball of energy that bursts on the first thing it meets: {@code damage} to that, {@code splash} round it. */
	public static ArsenalEntity bolt(ServerPlayer p, Vec3 from, Vec3 dir, double speed, double range, float damage, float splash, double radius, float size, int rgb) {
		Shot s = new Shot();
		s.speed = speed;
		s.range = range;
		s.damage = damage;
		s.splash = splash;
		s.radius = radius;
		return shot(p, ArsenalEntity.BOLT, from, dir, s, rgb, size);
	}

	/** The edge of a cut, flying on through everything. */
	public static ArsenalEntity crescent(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, int rgb) {
		Shot s = new Shot();
		s.speed = 1.3;
		s.range = range;
		s.damage = damage;
		s.width = 1.1;
		s.pierce = true;
		return shot(p, ArsenalEntity.CRESCENT, from, dir, s, rgb, 1.5f);
	}

	/** Out in a curve, {@code side} 1 or -1, and back to the hand: {@code damage} on each way. */
	public static ArsenalEntity saw(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, int side, int rgb) {
		Shot s = new Shot();
		s.speed = 1.2;
		s.range = range * 2.2;
		s.damage = damage;
		s.width = 0.6;
		s.pierce = true;
		s.side = side;
		ArsenalEntity a = shot(p, ArsenalEntity.SAW, from, dir, s, rgb, 0.45f);
		a.goal = from.add(dir.scale(range));
		return a;
	}

	/** A lump of liquid metal: {@code damage} where it hits, then it sticks for {@code fuse} ticks and bursts into spikes. */
	public static void blob(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, float burst, float splash, double radius, int fuse, int rgb) {
		Shot s = new Shot();
		s.speed = 1.4;
		s.range = range;
		s.damage = damage;
		s.burst = burst;
		s.splash = splash;
		s.radius = radius;
		s.fuse = fuse;
		shot(p, ArsenalEntity.BLOB, from, dir, s, rgb, 0.2f);
	}

	/** A long metal spike that goes through the first enemy and on. */
	public static void spike(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, int rgb) {
		Shot s = new Shot();
		s.speed = 3.0;
		s.range = range;
		s.damage = damage;
		s.pierce = true;
		shot(p, ArsenalEntity.SPIKE, from, dir, s, rgb, 0.8f);
	}

	/** The Mk XVIII's Living Blade: it cuts whatever is near its owner, by itself. */
	public static void livingBlade(ServerPlayer p, Vec3 from, int life, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.LIVING_BLADE, from, life);
		a.look(rgb, -1, 1f);
		ArsenalEntity.add(p, a);
	}

	private static void on(ServerPlayer p, int kind, Entity on, int life, int rgb, float size) {
		ArsenalEntity a = ArsenalEntity.make(p, kind, on.position(), life);
		a.look(rgb, on.getId(), size);
		ArsenalEntity.add(p, a);
	}

	/** Metal wrapped round {@code e} (only a look). */
	public static void smother(ServerPlayer p, LivingEntity e, int life, int rgb) {
		on(p, ArsenalEntity.SMOTHER, e, life, rgb, 1f);
	}

	/** A thick arm of metal from the wearer's hand to {@code e} (only a look). */
	public static void tendril(ServerPlayer p, LivingEntity e, int life, int rgb) {
		on(p, ArsenalEntity.TENDRIL, e, life, rgb, 1f);
	}

	/** The wearer's own lights turn {@code rgb} for a while (only a look). */
	public static void aura(ServerPlayer p, int life, int rgb) {
		on(p, ArsenalEntity.AURA, p, life, rgb, 1f);
	}

	/** Shards of metal falling on a circle (only a look). */
	public static void rain(ServerPlayer p, Vec3 at, int life, double radius, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.RAIN, at, life);
		a.look(rgb, -1, (float) radius);
		ArsenalEntity.add(p, a);
	}

	/** Rings that run out over {@code range} blocks (only a look). */
	public static void waves(ServerPlayer p, Vec3 from, Vec3 dir, double range, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.WAVES, from, 16);
		a.face(dir);
		a.look(rgb, -1, (float) range);
		ArsenalEntity.add(p, a);
	}

	/** A bolt that does {@code grow} times its damage at the end of its way, and looks it. */
	public static void pulse(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, float grow, int rgb) {
		Shot s = new Shot();
		s.speed = 2.0;
		s.range = range;
		s.damage = damage;
		s.grow = grow;
		shot(p, ArsenalEntity.PULSE, from, dir, s, rgb, 0.16f);
	}

	/** An arrow of light; a fully drawn one ({@code through}) goes on through everyone, with half the force each time. */
	public static void arrow(ServerPlayer p, Vec3 from, Vec3 dir, double speed, double range, float damage, boolean through, float size, int rgb) {
		Shot s = new Shot();
		s.speed = speed;
		s.range = range;
		s.damage = damage;
		s.pierce = through;
		shot(p, ArsenalEntity.ARROW, from, dir, s, rgb, size);
	}

	private static ArsenalEntity still(ServerPlayer p, int kind, Vec3 at, int life, int rgb, double size) {
		ArsenalEntity a = ArsenalEntity.make(p, kind, at, life);
		a.look(rgb, -1, (float) size);
		return ArsenalEntity.add(p, a);
	}

	/** How long the leg stands, and the beam from orbit burns, after they came down. */
	public static final int LEG_STANDS = 14, COLUMN_BURNS = 16;

	/** A giant's leg of light: it is on the ground after {@code fall} ticks (only a look). */
	public static void leg(ServerPlayer p, Vec3 at, Vec3 way, int fall, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.LEG, at, fall + LEG_STANDS);
		a.face(way);
		a.look(rgb, -1, fall);
		ArsenalEntity.add(p, a);
	}

	/** A mark on the ground, and after {@code wait} ticks a beam out of the sky (only a look; it always burns {@link #COLUMN_BURNS}). */
	public static void column(ServerPlayer p, Vec3 at, int wait, double radius, int rgb) {
		still(p, ArsenalEntity.COLUMN, at, wait + COLUMN_BURNS, rgb, radius);
	}

	/** Two giant hands in front of the wearer (only a look). */
	public static void hands(ServerPlayer p, int life, int rgb) {
		on(p, ArsenalEntity.HANDS, p, life, rgb, 1f);
	}

	/** A great lance of light, through everyone in its way. */
	public static void starLance(ServerPlayer p, Vec3 from, Vec3 dir, double range, float damage, int rgb) {
		Shot s = new Shot();
		s.speed = 2.2;
		s.range = range;
		s.damage = damage;
		s.width = 0.8;
		s.pierce = true;
		shot(p, ArsenalEntity.STAR_LANCE, from, dir, s, rgb, 2.6f);
	}

	/** A dark ball that presses the ground under it (only a look). */
	public static void crush(ServerPlayer p, Vec3 at, int life, double radius) {
		still(p, ArsenalEntity.CRUSH, at, life, 0x7A4BFF, radius);
	}

	/** A ring that runs out over the ground and hits everyone once. */
	public static void shockRing(ServerPlayer p, Vec3 at, double radius, int ticks, float damage, int rgb) {
		ArsenalEntity a = still(p, ArsenalEntity.SHOCK_RING, at, ticks, rgb, radius);
		a.shot = new Shot();
		a.shot.damage = damage;
	}

	/** A burning rock out of the sky onto {@code to}: {@code damage} in the middle, {@code splash} round it. It breaks nothing. */
	public static void meteor(ServerPlayer p, Vec3 to, float damage, float splash, double radius) {
		Shot s = new Shot();
		s.speed = 1.6;
		s.range = 28;
		s.width = 0.6;
		s.damage = damage;
		s.splash = splash;
		s.radius = radius;
		Vec3 up = new Vec3(p.getRandom().nextDouble() - 0.5, 2.2, p.getRandom().nextDouble() - 0.5).normalize();
		BlockHitResult roof = wall(p.serverLevel(), to.add(0, 0.5, 0), to.add(up.scale(24)), p); // under a roof it starts below it
		Vec3 from = roof.getType() == HitResult.Type.MISS ? to.add(up.scale(24)) : roof.getLocation().subtract(up.scale(0.8));
		shot(p, ArsenalEntity.FALLING, from, to.subtract(from), s, 0xFF8A30, 0.7f);
	}

	/** Golden lightning between two (only a look). */
	public static void lightning(ServerPlayer p, Entity from, Entity to, int life) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.ARC, from.position(), life);
		a.look(from.getId(), to.getId(), 2f);
		ArsenalEntity.add(p, a);
	}

	/** Lightning along a wire from one to the other (only a look). */
	public static void arc(ServerPlayer p, Entity from, Entity to, int life, boolean wire) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.ARC, from.position(), life);
		a.look(from.getId(), to.getId(), wire ? 1f : 0f);
		ArsenalEntity.add(p, a);
	}

	/** A straight line of light that fades (only a look). */
	public static void rail(ServerPlayer p, Vec3 from, Vec3 dir, double length, int life, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.RAIL, from, life);
		a.face(dir);
		a.look(rgb, -1, (float) length);
		ArsenalEntity.add(p, a);
	}

	/** A burst of light (only a look). */
	public static void pop(ServerPlayer p, Vec3 at, double radius, int rgb) {
		ArsenalEntity a = ArsenalEntity.make(p, ArsenalEntity.POP, at, 10);
		a.look(rgb, -1, (float) radius);
		ArsenalEntity.add(p, a);
	}

	static void tick(ArsenalEntity a, ServerLevel level, ServerPlayer p) {
		switch (a.kind()) {
			case ArsenalEntity.BOLT, ArsenalEntity.CRESCENT, ArsenalEntity.SPIKE, ArsenalEntity.PULSE, ArsenalEntity.ARROW, ArsenalEntity.STAR_LANCE, ArsenalEntity.FALLING -> fly(a, level, p);
			case ArsenalEntity.BLOB -> {
				if (a.homing == null) {
					fly(a, level, p);
				} else {
					stuck(a, level, p);
				}
			}
			case ArsenalEntity.LIVING_BLADE -> livingBlade(a, level, p);
			case ArsenalEntity.HANDS -> {
				if (!GodkillerArsenal.handsOut(p)) {
					a.discard();
				} else {
					a.setPos(p.getX(), p.getY(), p.getZ());
				}
			}
			case ArsenalEntity.SHOCK_RING -> {
				double r = a.size() * Math.min(1.0, (a.tickCount + 1.0) / a.life());
				for (LivingEntity e : a.shot == null ? java.util.List.<LivingEntity>of() : EraOneMk34Access.around(p, a.position().add(0, 0.8, 0), r)) {
					if (Math.abs(e.getY() - a.getY()) < 3 && a.hits.putIfAbsent(e.getId(), 1) == null && EraOneMk34Access.hit(p, e, a.shot.damage)) {
						EraOneMk34Access.shove(e, a.position(), 1.1, 0.4);
					}
				}
			}
			case ArsenalEntity.SMOTHER, ArsenalEntity.TENDRIL, ArsenalEntity.AURA -> {
				Entity e = level.getEntity(a.targetEntityId());
				if (e == null || !e.isAlive() || a.kind() == ArsenalEntity.AURA && !EraFourHold.boosted(p) || a.kind() == ArsenalEntity.SMOTHER && !EndoSymArsenal.smothering(p)) {
					a.discard();
				} else {
					a.setPos(e.getX(), e.getY(), e.getZ());
				}
			}
			case ArsenalEntity.SAW -> saw(a, level, p);
			case ArsenalEntity.ARC -> {
				if (!(level.getEntity(a.count()) instanceof Entity from) || level.getEntity(a.targetEntityId()) == null) {
					a.discard();
				} else {
					a.setPos(from.getX(), from.getY(), from.getZ());
				}
			}
			case ArsenalEntity.RAIL, ArsenalEntity.POP, ArsenalEntity.RAIN, ArsenalEntity.WAVES, ArsenalEntity.LEG, ArsenalEntity.COLUMN, ArsenalEntity.CRUSH -> {
			}
			default -> a.discard();
		}
	}

	private static BlockHitResult wall(ServerLevel level, Vec3 from, Vec3 to, ServerPlayer p) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	private static void fly(ArsenalEntity a, ServerLevel level, ServerPlayer p) {
		Shot s = a.shot;
		if (s == null) {
			a.discard();
			return;
		}
		Vec3 from = a.position(), to = from.add(a.way.scale(s.speed));
		BlockHitResult wall = wall(level, from, to, p);
		boolean stopped = wall.getType() != HitResult.Type.MISS;
		to = stopped ? wall.getLocation() : to;
		a.flown += s.speed;
		float damage = s.damage * (1f + (s.grow - 1f) * (float) Math.min(1.0, a.flown / s.range));
		LivingEntity direct = null;
		for (LivingEntity e : EraOneMk34Access.along(p, from, to, s.width)) {
			if (a.hits.putIfAbsent(e.getId(), 1) != null) {
				continue;
			}
			EraOneMk34Access.hit(p, e, damage);
			EraOneMk34Access.shove(e, from, 0.4, 0.1);
			if (a.kind() == ArsenalEntity.ARROW) { // half for whoever stands behind
				damage *= 0.5f;
				s.damage *= 0.5f;
			}
			if (!s.pierce) {
				direct = e;
				to = EraOneMk34Access.centre(e);
				break;
			}
		}
		a.setPos(to.x, to.y, to.z);
		if (direct == null && !stopped) {
			return;
		}
		if (s.fuse > 0 && direct != null) {
			a.homing = direct;
			a.goal = to.subtract(direct.position()).add((level.random.nextDouble() - 0.5) * direct.getBbWidth(), (level.random.nextDouble() - 0.5) * direct.getBbHeight() * 0.6, (level.random.nextDouble() - 0.5) * direct.getBbWidth());
			a.lifeLeft(s.fuse + 2);
			EraOneMk34Access.soundAt(level, to, SoundEvents.SLIME_ATTACK, 0.6f, 1.4f);
			return;
		}
		if (s.fuse > 0) {
			a.discard(); // into a wall: only a splash
			pop(p, to, 0.5, a.count());
			return;
		}
		if (s.radius > 0) {
			for (LivingEntity e : EraOneMk34Access.around(p, to, s.radius)) {
				if (e != direct && EraOneMk34Access.hit(p, e, s.splash)) {
					EraOneMk34Access.shove(e, to, 0.7, 0.25);
				}
			}
		}
		pop(p, to, Math.max(s.radius, a.size() * 2.5), a.count());
		EraOneMk34Access.soundAt(level, to, IronManSounds.ENERGY_IMPACT, 0.8f, s.radius > 0 ? 0.8f : 1.2f);
		a.discard();
	}

	private static void stuck(ArsenalEntity a, ServerLevel level, ServerPlayer p) {
		LivingEntity e = a.homing;
		if (e.level() != level || e.isRemoved()) {
			a.discard();
			return;
		}
		Vec3 at = e.position().add(a.goal);
		a.setPos(at.x, at.y, at.z);
		if (--a.shot.fuse > 0) {
			return;
		}
		EraOneMk34Access.hit(p, e, a.shot.burst);
		for (LivingEntity o : EraOneMk34Access.around(p, at, a.shot.radius)) {
			if (o != e) {
				EraOneMk34Access.hit(p, o, a.shot.splash);
			}
		}
		pop(p, at, 1.0, a.count());
		EraOneMk34Access.soundAt(level, at, SoundEvents.TRIDENT_HIT, 0.7f, 1.5f);
		a.discard();
	}

	/** Circles its owner; every {@link EndoSymArsenal#BLADE_EVERY} ticks it goes through the nearest enemy and out on the other side. */
	private static void livingBlade(ArsenalEntity a, ServerLevel level, ServerPlayer p) {
		if (!EndoSymArsenal.bladeOut(p)) {
			a.discard();
			return;
		}
		int step = a.tickCount % EndoSymArsenal.BLADE_EVERY;
		if (step == 0) {
			a.homing = null;
			for (LivingEntity e : EraOneMk34Access.around(p, p.position(), EndoSymArsenal.BLADE_RANGE)) {
				if (HeroTargets.isHostile(p, e) && p.hasLineOfSight(e) && (a.homing == null || e.distanceToSqr(a) < a.homing.distanceToSqr(a))) {
					a.homing = e;
				}
			}
		}
		Vec3 from = a.position(), to;
		if (a.homing != null && a.homing.isAlive() && step < 6) {
			Vec3 c = EraOneMk34Access.centre(a.homing), d = c.subtract(from);
			to = from.add(d.scale(1.0 / (6 - step)));
			a.way = d.lengthSqr() < 1.0e-4 ? a.way : d.normalize();
			if (step == 5) {
				EraOneMk34Access.hit(p, a.homing, EndoSymArsenal.BLADE_DAMAGE);
				EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.5f);
			}
		} else if (a.homing != null && step < 10) {
			to = from.add(a.way.scale(0.6)).add(0, 0.12, 0);
		} else {
			double t = a.tickCount * 0.2;
			Vec3 want = p.position().add(Math.cos(t) * 2.0, 1.9, Math.sin(t) * 2.0), d = want.subtract(from);
			to = from.add(d.scale(0.35));
			a.way = d.lengthSqr() < 1.0e-4 ? a.way : d.normalize();
		}
		a.face(a.way);
		a.setPos(to.x, to.y, to.z);
	}

	private static void saw(ArsenalEntity a, ServerLevel level, ServerPlayer p) {
		Shot s = a.shot;
		if (s == null) {
			a.discard();
			return;
		}
		Vec3 from = a.position(), home = p.getEyePosition().add(0, -0.4, 0), goal = a.hits.containsKey(-1) ? home : a.goal, d = goal.subtract(from);
		if (d.length() <= s.speed * 1.2) {
			if (a.hits.containsKey(-1)) {
				IronManSounds.play(p, IronManSounds.CLAMP, 0.5f, 1.7f);
				a.discard();
				return;
			}
			a.hits.clear();
			a.hits.put(-1, 1); // on the way back, everyone can be hit once more
			return;
		}
		Vec3 to = from.add(d.normalize().scale(s.speed));
		if (!a.hits.containsKey(-1)) { // the curve: widest half way
			double left = d.length() / Math.max(1.0, a.goal.distanceTo(a.start));
			to = to.add(d.normalize().cross(new Vec3(0, 1, 0)).scale(s.side * 0.75 * (left - 0.5)));
			BlockHitResult wall = wall(level, from, to, p);
			if (wall.getType() != HitResult.Type.MISS) {
				a.hits.clear();
				a.hits.put(-1, 1);
				return;
			}
		}
		for (LivingEntity e : EraOneMk34Access.along(p, from, to, s.width)) {
			if (a.hits.putIfAbsent(e.getId(), 1) == null) {
				EraOneMk34Access.hit(p, e, s.damage);
				EraOneMk34Access.soundAt(level, to, SoundEvents.TRIDENT_HIT, 0.6f, 1.6f);
			}
		}
		a.setPos(to.x, to.y, to.z);
	}
}
