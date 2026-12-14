package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.squad.Squads;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The Ki half of the kit:
 * <ul>
 *   <li>G, {@code ki_blast}: Ki Blast Volley -- one tap, 6 homing spheres from alternating hands in 1.5 s. Super Saiyan's fly 25%
 *   faster; Blue's pierce.</li>
 *   <li>G held (release to fire), {@code beam}: Kamehameha -- 2.5 s to full charge, up to 3x by 10 s; size, range and damage grow. v0.18.5: it
 *   fires 6 s, 10 s from a full charge. It breaks weak blocks and beam-clashes ({@link BeamClash#report} every live tick).</li>
 *   <li>C, {@code kiai}: Kiai Burst -- a shout that throws everyone back and wipes out projectiles. Mastered Ultra Instinct: the
 *   Silver Dragon Flash, wider, and it launches them.</li>
 *   <li>Shift+V, {@code flare}: Solar Flare (v0.18.5: was Base's Shift+Z) -- blinds and stuns everyone who can see it; mobs lose their target.</li>
 *   <li>v0.18.5: the forms' Z beams ({@link SaiyanKitSignature.Beam}) run through the Kamehameha's code, and X while charging is the
 *   Instant Kamehameha ({@link SaiyanKit#instantKame}).</li>
 * </ul>
 * Ki spheres are simulated here (not entities) and drawn by every client from {@link SaiyanKitFxPayload#SHOT}, re-sent as they turn.
 */
final class SaiyanKitKi {
	/** A Ki sphere in flight. Holds its level and target: dropped by {@link #clearSessionState}. */
	private static final class Shot {
		final int id;
		final UUID owner;
		final ServerLevel level;
		final float damage;
		final int rgb;
		final boolean pierce;
		/** v0.18.7 Big Bang Attack: it bursts into a sphere this wide where it ends (0: a plain blast). */
		double burst;
		final Set<Integer> hit = new HashSet<>();
		Vec3 pos;
		Vec3 vel;
		LivingEntity target;
		int life;
		int age;

		Shot(int id, ServerPlayer p, Vec3 pos, Vec3 vel, LivingEntity target, float damage, int rgb, boolean pierce) {
			this.id = id;
			this.owner = p.getUUID();
			this.level = level(p);
			this.pos = pos;
			this.vel = vel;
			this.target = target;
			this.damage = damage;
			this.rgb = rgb;
			this.pierce = pierce;
			this.life = (int) Math.ceil(SaiyanKitConfig.BLAST_RANGE / vel.length());
		}
	}

	/** A mob the Solar Flare blinded: it keeps losing its target until {@code until}. */
	private record Flared(UUID owner, Mob mob, long until) {
	}

	private static final List<Shot> SHOTS = new ArrayList<>();
	private static final List<Flared> FLARED = new ArrayList<>();
	private static int nextShot = 1;

	private SaiyanKitKi() {
	}

	static void clearSessionState() {
		SHOTS.clear();
		FLARED.clear();
		nextShot = 1;
	}

	static void forget(UUID id) {
		SHOTS.removeIf(s -> s.owner.equals(id));
		FLARED.removeIf(f -> f.owner().equals(id));
	}

	static int shotsInFlight() {
		return SHOTS.size();
	}

	static void serverTick(MinecraftServer server) {
		tickShots(server);
		tickFlared();
	}

	// ---------------------------------------------------------------- G: Ki Blast Volley

	/** One hand in front of the chest: {@code hand} even = the main one. */
	private static Vec3 handPos(Player p, int hand) {
		float side = (p.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f) * (hand % 2 == 0 ? 1f : -1f);
		float yaw = (float) Math.toRadians(p.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return p.getEyePosition().add(0, -0.35, 0).add(p.getLookAngle().scale(0.6)).add(right.scale(0.35 * side));
	}

	static void volley(ServerPlayer p) {
		cooldown(p, KI_BLAST);
		fireBlast(p, begin(p, KI_BLAST, false));
	}

	static void tickVolley(ServerPlayer p, Run r, long age) {
		if (age < (long) r.stage * SaiyanKitConfig.BLAST_EVERY) {
			return;
		}
		if (r.stage >= SaiyanKitConfig.BLAST_SHOTS) {
			end(p, r);
			return;
		}
		fireBlast(p, r);
	}

	private static void fireBlast(ServerPlayer p, Run r) {
		int hand = r.stage++;
		SaiyanForm form = Saiyan.form(p);
		if (r.target == null || !r.target.isAlive() || r.target.level() != p.level()) {
			r.target = null;
		}
		LivingEntity aimed = SaiyanKitMelee.crosshairTarget(p, SaiyanKitConfig.BLAST_RANGE);
		r.target = aimed != null ? aimed : r.target;
		Vec3 from = handPos(p, hand);
		// a little wide of the aim, so the spheres curve in from both sides
		Vec3 dir = p.getLookAngle().yRot((hand % 2 == 0 ? -1 : 1) * (r.target == null ? 0.01f : 0.16f));
		double speed = SaiyanKitConfig.BLAST_SPEED * (form.firstSuper() ? SaiyanKitConfig.BLAST_SSJ_SPEED : 1.0);
		boolean blue = form == SaiyanForm.SSB;
		Shot s = new Shot(nextShot++, p, from, dir.scale(speed), r.target, damage(p, SaiyanKitConfig.BLAST), kiColor(form), blue);
		SHOTS.add(s);
		show(s, p.getId());
		anim(p, hand % 2 == 0 ? ANIM_BLAST_R : ANIM_BLAST_L);
		sound(p, SaiyanKitSounds.KI_SHOT, 0.35f, 0.95f + p.getRandom().nextFloat() * 0.12f);
	}

	private static void show(Shot s, int owner) {
		fxAt(s.level, s.pos, SaiyanKitFxPayload.SHOT, owner, s.pos, s.vel, s.burst > 0 ? VegetaKit.BIG_BANG_SIZE : SaiyanKitConfig.BLAST_SIZE, s.rgb, s.id);
	}

	/**
	 * v0.18.7 Vegeta path, Big Bang Attack: one big, fast Ki ball from the main palm at {@code target} (steering after it), {@code reach}
	 * blocks at most; it bursts into a sphere of {@code radius} where it ends ({@link #burst}).
	 */
	static void bigBang(ServerPlayer p, LivingEntity target, float damage, double radius, float size, int rgb, double speed, double reach) {
		Vec3 from = handPos(p, 0);
		Vec3 dir = centre(target).subtract(from);
		dir = dir.lengthSqr() < 1.0e-4 ? p.getLookAngle() : dir.normalize();
		Shot s = new Shot(nextShot++, p, from, dir.scale(speed), target, damage, rgb, false);
		s.burst = radius;
		s.life = (int) Math.ceil(reach / speed);
		SHOTS.add(s);
		fxAt(s.level, s.pos, SaiyanKitFxPayload.SHOT, p.getId(), s.pos, s.vel, size, s.rgb, s.id);
	}

	/** The Big Bang's sphere: everyone in it but the one already struck, from full at the heart to {@link VegetaKit#BURST_EDGE} at the edge. */
	private static void burst(ServerPlayer owner, Shot s) {
		Vec3 at = s.pos;
		for (LivingEntity e : around(owner, at, s.burst)) {
			if (s.hit.contains(e.getId()) || !HeroTargets.isHostile(owner, e)) {
				continue;
			}
			double d = Math.sqrt(com.projecthero.mod.hero.power.AbilityHelpers.distanceSqToBox(e, at));
			float share = 1f - (1f - VegetaKit.BURST_EDGE) * (float) Math.min(1.0, d / s.burst);
			if (strike(owner, e, at, s.damage * share, 1.2, 0.4, false)) {
				fx(owner, SaiyanKitFxPayload.IMPACT, e.getId(), centre(e), s.vel, 1.0f, s.rgb, 0);
			}
		}
		fxAt(s.level, at, SaiyanKitFxPayload.SHOT_END, owner.getId(), at, Vec3.ZERO, 3.2f, s.rgb, -1);
		fxAt(s.level, at, SaiyanKitFxPayload.DOME, owner.getId(), at, Vec3.ZERO, (float) s.burst, s.rgb, 0);
		soundAt(s.level, at, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.9f);
	}

	/** {@code vel} turned toward {@code want} by at most {@link SaiyanKitConfig#BLAST_TURN} degrees. */
	static Vec3 steer(Vec3 vel, Vec3 want) {
		double speed = vel.length();
		Vec3 a = vel.scale(1.0 / speed);
		Vec3 b = want.normalize();
		double angle = Math.acos(Math.max(-1.0, Math.min(1.0, a.dot(b))));
		double max = Math.toRadians(SaiyanKitConfig.BLAST_TURN);
		if (angle <= max) {
			return b.scale(speed);
		}
		Vec3 side = b.subtract(a.scale(a.dot(b)));
		side = side.lengthSqr() < 1.0e-8 ? a.cross(new Vec3(0, 1, 0.01)) : side;
		return a.scale(Math.cos(max)).add(side.normalize().scale(Math.sin(max))).scale(speed);
	}

	private static void tickShots(MinecraftServer server) {
		for (Shot s : new ArrayList<>(SHOTS)) {
			ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
			if (owner == null || owner.level() != s.level) {
				SHOTS.remove(s);
				continue;
			}
			if (s.target != null) {
				if (!s.target.isAlive() || s.target.level() != s.level || s.hit.contains(s.target.getId())) {
					s.target = null;
				} else {
					Vec3 turned = steer(s.vel, centre(s.target).subtract(s.pos));
					boolean bent = turned.distanceToSqr(s.vel) > 1.0e-4;
					s.vel = turned;
					if (bent && s.age % 2 == 0) {
						show(s, owner.getId());
					}
				}
			}
			s.age++;
			Vec3 next = s.pos.add(s.vel);
			double wide = SaiyanKitConfig.BLAST_SIZE, high = wide;
			BlockHitResult wall = s.level.clip(new ClipContext(s.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
			boolean over = wall.getType() != HitResult.Type.MISS;
			if (over) {
				next = wall.getLocation();
			}
			while (true) {
				LivingEntity first = null;
				Vec3 at = next;
				for (LivingEntity e : HeroTargets.harmable(s.level, owner, new AABB(s.pos, next).inflate(wide + 0.5))) {
					AABB box = e.getBoundingBox().inflate(wide, high, wide);
					Optional<Vec3> in = box.contains(s.pos) ? Optional.of(s.pos) : box.clip(s.pos, next);
					if (e != owner && e.isAlive() && !s.hit.contains(e.getId()) && in.isPresent()
							&& (first == null || s.pos.distanceToSqr(in.get()) < s.pos.distanceToSqr(at))) {
						first = e;
						at = in.get();
					}
				}
				if (first == null) {
					break;
				}
				s.hit.add(first.getId());
				strike(owner, first, at.subtract(s.vel), s.damage, s.burst > 0 ? 1.4 : 0.25, s.burst > 0 ? 0.4 : 0.0, false);
				soundAt(s.level, at, SaiyanKitSounds.BLAST, 0.3f, 1.0f + owner.getRandom().nextFloat() * 0.15f);
				if (!s.pierce) {
					next = at;
					over = true;
					break;
				}
				fx(owner, SaiyanKitFxPayload.IMPACT, first.getId(), at, s.vel, 0.7f, s.rgb, 0);
			}
			s.pos = next;
			if (over || s.age >= s.life) {
				if (s.burst > 0) {
					burst(owner, s); // v0.18.7 Big Bang Attack
					SHOTS.remove(s);
					continue;
				}
				if (over && s.hit.isEmpty()) {
					soundAt(s.level, s.pos, SaiyanKitSounds.BLAST, 0.25f, 1.1f);
				}
				fxAt(s.level, s.pos, SaiyanKitFxPayload.SHOT_END, owner.getId(), s.pos, Vec3.ZERO, over ? 1.0f : 0.3f, s.rgb, s.id);
				SHOTS.remove(s);
			}
		}
	}

	// ---------------------------------------------------------------- G held: Kamehameha

	/** Where the beam leaves the hands: chest height, just in front. */
	private static Vec3 beamFrom(Player p) {
		return p.getEyePosition().add(0, -0.45, 0).add(p.getLookAngle().scale(0.8));
	}

	/** Half-width at charge {@code c}: Super Saiyan 4's and Blue's are wider. */
	static double beamWidth(SaiyanForm f, float c) {
		return (SaiyanKitConfig.BEAM_WIDTH + SaiyanKitConfig.BEAM_WIDTH_CHARGE * c) * (f == SaiyanForm.SSB ? SaiyanKitConfig.BEAM_SSB_WIDTH : 1.0);
	}

	static double beamRange(SaiyanForm f, float c) {
		return SaiyanKitConfig.BEAM_RANGE + SaiyanKitConfig.BEAM_RANGE_CHARGE * c;
	}

	// v0.18.5: the forms' Z beams run through the same code with their own numbers (SaiyanKitSignature.Beam)
	private static double width(Run r, SaiyanForm f, float c) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		if (b == null) {
			return beamWidth(f, c) * (1.0 + SaiyanKitConfig.BEAM_OVER_WIDTH * r.over);
		}
		double w = b.width() * (1.0 + SaiyanKitConfig.BEAM_OVER_WIDTH * r.over); // v0.18.7: held longer, wider (like the Kamehameha)
		if (SaiyanKitSignature.KAIOKEN_KAME.equals(r.id)) {
			w += SaiyanKitSignature.KAIOKEN_KAME_WIDEN * Math.max(0, f.kaiokenLevel() - 1);
		}
		return b.charge() <= 0 ? w : w * (0.55 + 0.45 * c);
	}

	private static double range(Run r, SaiyanForm f, float c) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		return b == null ? beamRange(f, c) : b.range();
	}

	private static int colour(Run r, SaiyanForm f) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		return b == null ? (GALICK.equals(r.id) ? VegetaKit.galickColor(f) : kameColor(f)) : b.rgb(); // v0.18.7: the Galick Gun is purple
	}

	/** v0.18.5: the beam's outer colour (the Kamehameha's is its own colour). */
	private static int edge(Run r, SaiyanForm f) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		if (b != null && SaiyanKitSignature.KAIOKEN_KAME.equals(r.id) && f.kaiokenLevel() > 0) {
			return f.auraColor & 0xFFFFFF; // v0.18.5: the red edge deepens with the step (it widens with it below)
		}
		return b == null ? (GALICK.equals(r.id) ? VegetaKit.GALICK_EDGE : kameColor(f)) : b.edge();
	}

	/** v0.18.7: ticks from the key going down before this beam can fire (Final Flash: longer). */
	private static int minCast(Run r) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		return b == null ? SaiyanKitConfig.BEAM_MIN_CAST : b.cast();
	}

	private static int fullCharge(String id) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(id);
		return b == null ? SaiyanKitConfig.BEAM_FULL_CHARGE : Math.max(1, b.charge());
	}

	/**
	 * v0.18.7 (user): every beam fires {@link SaiyanKitConfig#BEAM_FIRE_MIN} ticks (4 s) held {@link SaiyanKitConfig#BEAM_MIN_CAST} (1.5 s)
	 * or less, {@link SaiyanKitConfig#BEAM_FIRE_MAX} (7 s) held to {@link SaiyanKitConfig#BEAM_MAX_TOTAL} (10 s), in a straight line between.
	 */
	public static int beamFireTicks(int held) {
		int lo = SaiyanKitConfig.BEAM_MIN_CAST, hi = SaiyanKitConfig.BEAM_MAX_TOTAL;
		float t = (Math.max(lo, Math.min(hi, held)) - lo) / (float) (hi - lo);
		return Math.round(SaiyanKitConfig.BEAM_FIRE_MIN + (SaiyanKitConfig.BEAM_FIRE_MAX - SaiyanKitConfig.BEAM_FIRE_MIN) * t);
	}

	private static int fireTicks(Run r) {
		return beamFireTicks(r.cast);
	}

	/** The beam's whole damage on someone in it from start to end. */
	private static float damageOf(Player p, Run r) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		float[] range = b == null ? SaiyanKitConfig.BEAM : b.damage();
		float mult = 1f;
		SaiyanForm f = Saiyan.form(p);
		if (SaiyanKitSignature.KAIOKEN_KAME.equals(r.id)) {
			mult += SaiyanKitSignature.KAIOKEN_KAME_LEVEL * Math.max(0, f.kaiokenLevel() - 1);
		} else if ((SaiyanKitSignature.SUPER_KAME.equals(r.id) || VegetaKit.SUPER_GALICK.equals(r.id)) && f == SaiyanForm.SSJ_FULL) {
			mult = SaiyanKitSignature.FULL_POWER_KAME;
		}
		float share = b != null && b.charge() <= 0 ? 1f : SaiyanKitConfig.BEAM_MIN_SHARE + (1f - SaiyanKitConfig.BEAM_MIN_SHARE) * r.charge;
		return damage(p, range) * share * (b == null ? overMult(r.over) : formOverMult(r.over)) * mult;
	}

	/**
	 * One pulse of the beam on someone: the Kamehameha's is {@link SaiyanKitConfig#BEAM_PULSE_SHARE} of its damage (the longer it fires, the more
	 * pulses); v0.18.7: a form beam's is its damage split over a tap's 8 pulses (4 s), so a tap deals its listed damage and a longer hold
	 * fires longer and harder.
	 */
	static float pulseDamage(Player p, Run r) {
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(r.id);
		return b == null ? damageOf(p, r) * SaiyanKitConfig.BEAM_PULSE_SHARE : damageOf(p, r) / pulses(SaiyanKitConfig.BEAM_FIRE_MIN);
	}

	/** v0.18.7: a form beam's multiplier held {@code over} (0..1) of the way from 1.5 s to 10 s: 1 rising to {@link SaiyanKitConfig#FORM_BEAM_OVER_MULT}. */
	public static float formOverMult(float over) {
		return 1f + (SaiyanKitConfig.FORM_BEAM_OVER_MULT - 1f) * Math.max(0f, Math.min(1f, over));
	}

	/** How many pulses a beam that fires {@code fire} ticks gives (on fire ticks 1, 11, 21...). */
	public static int pulses(int fire) {
		return Math.max(1, (fire - 1) / SaiyanKitConfig.BEAM_PULSE_EVERY + 1);
	}

	/** v0.18.3: the Kamehameha's damage multiplier held {@code over} (0..1) of the way from full charge to 10 s: 1 rising to 3. */
	public static float overMult(float over) {
		return 1f + (SaiyanKitConfig.BEAM_OVER_MULT - 1f) * Math.max(0f, Math.min(1f, over));
	}

	/** The Kamehameha's {@link SaiyanKitConfig#BEAM} at charge {@code c} (0..1); a pulse is {@link SaiyanKitConfig#BEAM_PULSE_SHARE} of it. */
	static float beamDamage(Player p, float c) {
		return damage(p, SaiyanKitConfig.BEAM) * (SaiyanKitConfig.BEAM_MIN_SHARE + (1f - SaiyanKitConfig.BEAM_MIN_SHARE) * c);
	}

	/** How hard the beam pushes in a clash (an ordinary beam is 1). */
	private static float beamPower(Player p, float c) {
		return (0.7f + 0.6f * c) * (1f + 0.8f * Saiyan.power(p));
	}

	static void beamStart(ServerPlayer p) {
		beamStart(p, BEAM);
	}

	static void beamStart(ServerPlayer p, String id) {
		beamStart(p, id, 0);
	}

	/** {@code held}: ticks the key was already down (hold G), counted toward the charge. */
	static void beamStart(ServerPlayer p, String id, int held) {
		Run r = begin(p, id, true);
		r.heldBefore = Math.max(0, held);
		r.stage = Math.min(held, fullCharge(id));
		r.charge = r.stage / (float) fullCharge(id);
		SaiyanForm f = Saiyan.form(p);
		SaiyanKitSignature.Beam b = SaiyanKitSignature.beamOf(id);
		if (b != null && b.charge() <= 0) {
			r.stage = fullCharge(id);
			r.charge = 1f;
			r.held = false;
			r.instant = true; // no charge: it fires on the next tick
			return;
		}
		// v0.18.7: b.y = the pose (VegetaKit.style: the Kamehameha's, the Galick Gun's, Final Flash's)
		fx(p, SaiyanKitFxPayload.BEAM_CHARGE, p.getId(), new Vec3(width(r, f, 1f), 0, 0), new Vec3(edge(r, f), VegetaKit.style(id), 0), fullCharge(id) - r.stage,
				colour(r, f), 0);
		sound(p, SaiyanKitSounds.BEAM_CHARGE, 0.55f, b != null ? 0.85f : 1.0f);
	}

	/** v0.18.7: a beam's pulse; the Final Flash (like the Spirit Bomb) is past the per-hit cap. */
	private static boolean beamStrike(Run r, ServerPlayer p, LivingEntity e, Vec3 from, float pulse, double knockback, double lift, boolean melee) {
		uncapped = VegetaKit.FINAL_FLASH.equals(r.id);
		try {
			return strike(p, e, from, pulse, knockback, lift, melee);
		} finally {
			uncapped = false;
		}
	}

	static void tickBeam(ServerPlayer p, Run r, long now) {
		long age = now - r.start;
		SaiyanForm form = Saiyan.form(p);
		p.resetFallDistance();
		if (r.fired < 0) {
			int full = fullCharge(r.id);
			if (r.stage < full) {
				r.stage++;
				r.charge = r.stage / (float) full;
			}
			boolean kame = kame(r.id); // v0.18.7: the Galick Gun times as the Kamehameha
			// v0.18.3: walks slower on the ground and hovers in the air (v0.18.7: every beam, at 70%); held past full the Kamehameha's damage
			// climbs to 3x at 10 s, a form beam's (v0.18.7) from 1.5 s to 2x at 10 s
			long down = age + r.heldBefore; // ticks since the key went down
			int cast = minCast(r); // v0.18.7: 1.5 s; Final Flash 3 s
			int from = kame ? full : cast;
			r.over = Math.max(0f, Math.min(1f, (down - from) / (float) (SaiyanKitConfig.BEAM_MAX_TOTAL - from)));
			beamMove(p);
			boolean instant = r.instant;
			// v0.18.7 (user): let go before 1.5 s and it keeps charging until then; at 10 s held it fires on its own
			if (instant || !r.held && down >= cast || down >= SaiyanKitConfig.BEAM_MAX_TOTAL) {
				r.cast = (int) Math.min(down, SaiyanKitConfig.BEAM_MAX_TOTAL);
				fire(p, r, now, form, instant);
			}
			return;
		}
		SaiyanKitSignature.Beam spec = SaiyanKitSignature.beamOf(r.id);
		if (spec != null && spec.homing()) {
			silver(p, r, now, form);
			return;
		}
		Vec3 from = beamFrom(p);
		Vec3 look = p.getLookAngle();
		double range = range(r, form, r.charge);
		int rgb = colour(r, form);
		float push = beamPower(p, r.charge) * (kame(r.id) ? 1f : VegetaKit.FINAL_FLASH.equals(r.id) ? 2f : 1.25f);
		beamMove(p); // v0.18.7: firing moves at 70% too (was 15% a tick: stuck in place)
		if (BeamClash.locked(p)) {
			r.fired++; // locked in a clash: its clock stops until that is settled
			BeamClash.report(p, from, look, range, push, rgb);
			return;
		}
		long fireAge = now - r.fired;
		if (fireAge >= r.fireTicks) {
			beamEnd(p, r);
			return;
		}
		BeamClash.report(p, from, look, range, push, rgb);
		if (BeamClash.inClash(p)) {
			return;
		}
		double width = width(r, form, r.charge);
		Vec3 end;
		boolean splash;
		if (spec != null && !spec.walls()) {
			end = from.add(look.scale(range)); // the God Kamehameha goes through blocks (and breaks none)
			splash = false;
		} else {
			BlockHitResult wall = bore(p, from, from.add(look.scale(range)), width);
			end = wall.getLocation();
			splash = wall.getType() != HitResult.Type.MISS;
		}
		// pulses on fire ticks 1, 11, 21...
		if (fireAge % SaiyanKitConfig.BEAM_PULSE_EVERY != 1) {
			return;
		}
		Set<LivingEntity> hit = along(p, from, end, width);
		if (splash) {
			hit.addAll(around(p, end, width + 1.0)); // a splash where it meets a wall
		}
		float pulse = pulseDamage(p, r);
		int most = pulses(r.fireTicks);
		for (LivingEntity e : hit) {
			if (r.pulses.getOrDefault(e.getId(), 0) < most && beamStrike(r, p, e, from, pulse, 0.3, 0.0, false)) {
				r.pulses.merge(e.getId(), 1, Integer::sum);
			}
		}
		if (spec != null && spec.chain() > 0) {
			chainFromBeam(p, from, end, hit, pulse * SaiyanKitSignature.LIGHTNING_KAME_SHARE, spec.chain());
		}
		soundAt(level(p), end, SaiyanKitSounds.BLAST, 0.3f, 0.9f);
	}

	/** The beam goes out: its length is fixed now, the Kaioken beams take their health, and every viewer is told. */
	private static void fire(ServerPlayer p, Run r, long now, SaiyanForm form, boolean instant) {
		r.fired = now;
		r.fireTicks = fireTicks(r);
		SaiyanKitSignature.Beam spec = SaiyanKitSignature.beamOf(r.id);
		if (spec != null && spec.hp() > 0f && !p.getAbilities().instabuild) {
			float cost = SaiyanKitSignature.KAIOKEN_KAME.equals(spec.id()) ? Math.min(8f, spec.hp() * Math.max(1, Saiyan.form(p).kaiokenLevel())) : spec.hp(); // v0.18.5: 8 at most (x20)
			p.setHealth(Math.max(2f, p.getHealth() - cost)); // like Kaioken: never below a heart, never a kill
		}
		if (spec != null && spec.homing()) {
			r.target = silverLock(p, beamFrom(p), p.getLookAngle(), spec.range());
			r.dir = p.getLookAngle();
			r.reach = 0;
		}
		anim(p, ANIM_KAME_FIRE);
		fx(p, SaiyanKitFxPayload.BEAM_FIRE, p.getId(), new Vec3(width(r, form, r.charge), range(r, form, r.charge), 0),
				new Vec3(edge(r, form), spec != null && !spec.walls() ? 1 : 0, VegetaKit.style(r.id)), r.charge, colour(r, form), r.fireTicks); // v0.18.7: b.z = the pose
		sound(p, SaiyanKitSounds.BEAM_FIRE, 0.8f, (instant ? 0.85f : spec != null ? 0.95f : 1.05f) - 0.1f * r.charge);
	}

	/**
	 * v0.18.5 Silver Kamehameha, firing: a bent beam. It leaves the hands along the look and curves round to its tip, and the tip swings
	 * after the locked target ({@link SaiyanKitSignature#SILVER_TURN} degrees a tick at most), so a target that sidesteps is followed and
	 * one off to the side or round a corner is reached. Damage, walls and the splash follow the curve; a beam clash is reported from the
	 * end piece. Viewers get the tip and the target every tick ({@code BEAM_AIM}) and draw the same curve.
	 */
	private static void silver(ServerPlayer p, Run r, long now, SaiyanForm form) {
		Vec3 from = beamFrom(p);
		Vec3 look = p.getLookAngle();
		double range = range(r, form, r.charge);
		int rgb = colour(r, form);
		float push = beamPower(p, r.charge) * 1.25f;
		beamMove(p); // v0.18.7: firing moves at 70% too (was 15% a tick: stuck in place)
		Vec3[] path = silverTip(p, r, from, look, range);
		int n = path.length - 1;
		Vec3 tail = path[n - 1], tip = path[n];
		Vec3 endDir = tip.subtract(tail).lengthSqr() < 1.0e-6 ? look : tip.subtract(tail).normalize();
		double endRange = tail.distanceTo(tip) + 1.0;
		if (BeamClash.locked(p)) {
			r.fired++; // locked in a clash: its clock stops until that is settled
			BeamClash.report(p, tail, endDir, endRange, push, rgb);
			return;
		}
		long fireAge = now - r.fired;
		if (fireAge >= r.fireTicks) {
			beamEnd(p, r);
			return;
		}
		BeamClash.report(p, tail, endDir, endRange, push, rgb);
		if (BeamClash.inClash(p)) {
			return;
		}
		double width = width(r, form, r.charge);
		// walls: piece by piece, stopping at the first block that holds
		int last = n;
		boolean splash = false;
		for (int i = 0; i < n; i++) {
			BlockHitResult wall = bore(p, path[i], path[i + 1], width);
			if (wall.getType() != HitResult.Type.MISS) {
				path[i + 1] = wall.getLocation();
				last = i + 1;
				splash = true;
				break;
			}
		}
		if (fireAge % SaiyanKitConfig.BEAM_PULSE_EVERY != 1) {
			return;
		}
		Set<LivingEntity> hit = new java.util.LinkedHashSet<>();
		for (int i = 0; i < last; i++) {
			hit.addAll(along(p, path[i], path[i + 1], width));
		}
		if (splash) {
			hit.addAll(around(p, path[last], width + 1.0));
		}
		float pulse = pulseDamage(p, r);
		int most = pulses(r.fireTicks);
		for (LivingEntity e : hit) {
			if (r.pulses.getOrDefault(e.getId(), 0) < most && beamStrike(r, p, e, path[Math.max(0, last - 1)], pulse, 0.3, 0.0, false)) {
				r.pulses.merge(e.getId(), 1, Integer::sum);
			}
		}
		soundAt(level(p), path[last], SaiyanKitSounds.BLAST, 0.3f, 0.9f);
	}

	/** The Silver Kamehameha's curve this tick: re-locks if its target is gone, swings the tip after it, tells the viewers. */
	static Vec3[] silverTip(ServerPlayer p, Run r, Vec3 from, Vec3 look, double range) {
		LivingEntity t = r.target;
		if (t == null || !t.isAlive() || t.level() != p.level() || centre(t).distanceTo(from) > range + 4.0) {
			t = r.target = silverLock(p, from, look, range);
		}
		if (r.dir.lengthSqr() < 1.0e-6) {
			r.dir = look;
		}
		Vec3 want = t != null ? centre(t).subtract(from) : look;
		if (want.lengthSqr() > 1.0e-6) {
			Vec3 a = r.dir.normalize(), b = want.normalize();
			double angle = Math.acos(Math.max(-1.0, Math.min(1.0, a.dot(b))));
			double max = Math.toRadians(SaiyanKitSignature.SILVER_TURN);
			if (angle <= max) {
				r.dir = b;
			} else {
				Vec3 side = b.subtract(a.scale(a.dot(b)));
				side = side.lengthSqr() < 1.0e-8 ? a.cross(new Vec3(0, 1, 0.01)) : side;
				r.dir = a.scale(Math.cos(max)).add(side.normalize().scale(Math.sin(max))).normalize();
			}
		}
		double dist = t != null ? Math.min(range, centre(t).distanceTo(from)) : range;
		r.reach = r.reach <= 0 ? dist : r.reach + (dist - r.reach) * 0.35;
		Vec3 tip = from.add(r.dir.scale(r.reach));
		fx(p, SaiyanKitFxPayload.BEAM_AIM, p.getId(), tip, new Vec3(t != null ? t.getId() : -1, 0, 0), 0f, 0, 0);
		return SaiyanKitSignature.silverPath(from, look, tip, SaiyanKitSignature.SILVER_SEGMENTS);
	}

	/** Who the Silver Kamehameha locks onto: the one under the crosshair, else the nearest enemy within the cone round the look. */
	static LivingEntity silverLock(ServerPlayer p, Vec3 from, Vec3 look, double range) {
		LivingEntity aimed = SaiyanKitMelee.crosshairTarget(p, range);
		if (aimed != null) {
			return aimed;
		}
		double cos = Math.cos(Math.toRadians(SaiyanKitSignature.SILVER_LOCK_CONE));
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(range))) {
			if (e == p || !e.isAlive() || !HeroTargets.isHostile(p, e)) {
				continue;
			}
			Vec3 to = centre(e).subtract(from);
			double d = to.length();
			if (d > range || d < 1.0e-3 || to.scale(1 / d).dot(look) < cos) {
				continue;
			}
			double score = d * (2.0 - to.scale(1 / d).dot(look)); // nearer and nearer the look first
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	/** v0.18.5 Lightning Kamehameha: each pulse, bolts jump from the beam to the {@code most} nearest enemies near it (not in it). */
	private static void chainFromBeam(ServerPlayer p, Vec3 from, Vec3 end, Set<LivingEntity> inBeam, float damage, int most) {
		double jump = SaiyanKitSignature.LIGHTNING_KAME_JUMP;
		List<LivingEntity> near = new ArrayList<>(along(p, from, end, jump));
		near.removeIf(e -> inBeam.contains(e) || !HeroTargets.isHostile(p, e));
		Vec3 seg = end.subtract(from);
		double len2 = Math.max(1.0e-6, seg.lengthSqr());
		near.sort(java.util.Comparator.comparingDouble(e -> centre(e).distanceToSqr(from.add(seg.scale(Math.max(0, Math.min(1, centre(e).subtract(from).dot(seg) / len2)))))));
		for (LivingEntity e : near.subList(0, Math.min(most, near.size()))) {
			Vec3 c = centre(e);
			Vec3 on = from.add(seg.scale(Math.max(0, Math.min(1, c.subtract(from).dot(seg) / len2))));
			fx(p, SaiyanKitFxPayload.LIGHTNING, e.getId(), on, c, 1f, 0xBFE6FF, 0);
			strike(p, e, on, damage, 0.2, 0.0, false);
		}
	}

	/**
	 * v0.18.7 (user): every tick of a beam's charge and fire. Walking (sprint included) and Saiyan flight go at {@link SaiyanKitConfig#BEAM_MOVE}
	 * (the walk modifier; {@code DirectionalFlight} scales the flight by it while the modifier is on). Airborne without flight he hovers:
	 * the fall is held to 0.02 a tick, the sideways drift is the client's own (its reported movement, so the server's stale velocity
	 * never pins him).
	 */
	private static void beamMove(ServerPlayer p) {
		walkSlow(p);
		if (!p.onGround() && !p.isInWater() && !p.getAbilities().flying && !Saiyan.isFlying(p)) {
			Vec3 k = p.getKnownMovement();
			p.setDeltaMovement(k.x, Math.max(-0.02, k.y * 0.5), k.z);
			p.hurtMarked = true;
		}
	}

	/** Breaks the weak blocks in the beam's way (with mobGriefing on) and returns where it finally stops. */
	private static BlockHitResult bore(ServerPlayer p, Vec3 from, Vec3 far, double width) {
		ServerLevel level = level(p);
		boolean may = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && HeroConfig.get().abilityTerrainDamage;
		int left = SaiyanKitConfig.BEAM_BREAKS_A_TICK;
		while (true) {
			BlockHitResult hit = level.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() == HitResult.Type.MISS || !may || left <= 0 || !weak(p, level, hit.getBlockPos())) {
				return hit;
			}
			BlockPos c = hit.getBlockPos().immutable();
			level.destroyBlock(c, false, p);
			left--;
			int r = (int) Math.ceil(width);
			for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
				if (left > 0 && q.distSqr(c) <= width * width && weak(p, level, q)) {
					level.destroyBlock(q.immutable(), false, p);
					left--;
				}
			}
		}
	}

	private static boolean weak(ServerPlayer p, ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		float hard = s.getDestroySpeed(level, pos);
		return !s.isAir() && hard >= 0f && hard <= SaiyanKitConfig.BEAM_BREAKS && s.getFluidState().isEmpty() && level.getBlockEntity(pos) == null
				&& level.mayInteract(p, pos);
	}

	/** The beam goes out. A beam that fired starts its cooldown; one broken off while charging does too. */
	static void beamEnd(ServerPlayer p, Run r) {
		fx(p, SaiyanKitFxPayload.BEAM_END, p.getId(), Vec3.ZERO, Vec3.ZERO, 0f, 0, 0);
		anim(p, ANIM_NONE);
		cooldown(p, r.id);
		end(p, r);
	}

	// ---------------------------------------------------------------- the beams' slowdown (v0.18.3; v0.18.7: 70%, charge and fire)

	private static final net.minecraft.resources.ResourceLocation WALK_ID = com.projecthero.mod.ProjectHeroMod.id("saiyan_kame_walk");

	/** Moving at {@link SaiyanKitConfig#BEAM_MOVE} of the usual speed (an attribute, so the client's own movement obeys it). */
	private static void walkSlow(ServerPlayer p) {
		net.minecraft.world.entity.ai.attributes.AttributeInstance a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (a != null && !a.hasModifier(WALK_ID)) {
			a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(WALK_ID, SaiyanKitConfig.BEAM_MOVE - 1.0,
					net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** The beam slowdown is on (it syncs with the attributes, so this is client-safe: the client's flight reads it). */
	public static boolean beamSlowed(net.minecraft.world.entity.player.Player p) {
		net.minecraft.world.entity.ai.attributes.AttributeInstance a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		return a != null && a.hasModifier(WALK_ID);
	}

	/** Back to the usual speed (every move's end, and any tick with no move running). */
	static void walkFree(ServerPlayer p) {
		net.minecraft.world.entity.ai.attributes.AttributeInstance a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (a != null && a.hasModifier(WALK_ID)) {
			a.removeModifier(WALK_ID);
		}
	}

	// ---------------------------------------------------------------- Shift+G: Ki Explosion (v0.18.3)

	/**
	 * One blast at once over a box {@link SaiyanKitConfig#EXPLOSION_WIDTH} wide and {@link SaiyanKitConfig#EXPLOSION_LENGTH} long in front of
	 * the Saiyan (along the look's yaw), {@link SaiyanKitConfig#EXPLOSION_HEIGHT} tall round the eyes. Everyone in it the Saiyan may hurt
	 * (squadmates are spared by the friendly-fire rule) takes the same hit and is thrown back. No block is touched.
	 */
	static void explosion(ServerPlayer p) {
		cooldown(p, EXPLOSION);
		begin(p, EXPLOSION, true);
		anim(p, ANIM_EXPLOSION);
		SaiyanForm form = Saiyan.form(p);
		Vec3 fwd = explosionForward(p);
		Vec3 from = p.position();
		float d = damage(p, SaiyanKitConfig.EXPLOSION);
		for (LivingEntity e : inExplosion(p)) {
			Vec3 away = from.subtract(fwd.scale(2.0)); // thrown away from the Saiyan, mostly along the blast
			if (strike(p, e, away, d, SaiyanKitConfig.EXPLOSION_KNOCKBACK, SaiyanKitConfig.EXPLOSION_LIFT, false)) {
				impact(p, e, 1.2f);
			}
		}
		Vec3 eye = p.getEyePosition();
		fx(p, SaiyanKitFxPayload.KI_EXPLOSION, p.getId(), eye, fwd, (float) SaiyanKitConfig.EXPLOSION_LENGTH, kameColor(form),
				(int) Math.round(SaiyanKitConfig.EXPLOSION_WIDTH * 10));
		sound(p, SaiyanKitSounds.BEAM_FIRE, 0.9f, 1.25f);
		soundAt(level(p), eye.add(fwd.scale(SaiyanKitConfig.EXPLOSION_LENGTH * 0.5)), SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.9f);
	}

	static void tickExplosion(ServerPlayer p, Run r, long age) {
		if (age >= SaiyanKitConfig.EXPLOSION_BUSY) {
			anim(p, ANIM_NONE);
			end(p, r);
		}
	}

	/** Flat, along the look's yaw. */
	static Vec3 explosionForward(Player p) {
		float yaw = (float) Math.toRadians(p.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	/** Who stands in the Ki Explosion's box right now. Public for the tests. */
	public static List<LivingEntity> inExplosion(ServerPlayer p) {
		Vec3 fwd = explosionForward(p);
		Vec3 from = p.position();
		double half = SaiyanKitConfig.EXPLOSION_WIDTH / 2, len = SaiyanKitConfig.EXPLOSION_LENGTH, eye = p.getEyeY();
		Vec3 far = from.add(fwd.scale(len));
		AABB area = new AABB(from, far).inflate(half + 1.0, SaiyanKitConfig.EXPLOSION_HEIGHT, half + 1.0);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, area)) {
			if (e == p || !e.isAlive() || spared(e)) {
				continue;
			}
			if (inBox(from, fwd, eye, e.getBoundingBox())) {
				out.add(e);
			}
		}
		return out;
	}

	/** v0.18.3 (user): the Ki Explosion spares villagers (and wandering traders) and anyone's pet; squadmates are spared by canHarm. */
	public static boolean spared(LivingEntity e) {
		return e instanceof net.minecraft.world.entity.npc.AbstractVillager || HeroTargets.ownerOf(e) != null;
	}

	/** Whether a body {@code b} is in the Ki Explosion's box from feet {@code from}, flat {@code fwd}, eyes at {@code eyeY}. Public for the tests. */
	public static boolean inBox(Vec3 from, Vec3 fwd, double eyeY, AABB b) {
		Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 d = new Vec3((b.minX + b.maxX) / 2 - from.x, 0, (b.minZ + b.maxZ) / 2 - from.z);
		double r = (b.maxX - b.minX) / 2, along = d.dot(fwd), across = Math.abs(d.dot(side));
		double half = SaiyanKitConfig.EXPLOSION_WIDTH / 2, len = SaiyanKitConfig.EXPLOSION_LENGTH, h = SaiyanKitConfig.EXPLOSION_HEIGHT / 2;
		return along >= -r && along <= len + r && across <= half + r && b.maxY >= eyeY - h && b.minY <= eyeY + h;
	}

	// ---------------------------------------------------------------- C: Kiai Burst

	static void kiai(ServerPlayer p) {
		cooldown(p, KIAI);
		begin(p, KIAI, true);
		anim(p, ANIM_KIAI);
	}

	static void tickKiai(ServerPlayer p, Run r, long age) {
		if (age >= SaiyanKitConfig.SHORT_BUSY) {
			end(p, r);
		}
		if (age < SaiyanKitConfig.KIAI_WINDUP || r.stage > 0) {
			return;
		}
		r.stage = 1;
		SaiyanForm form = Saiyan.form(p);
		boolean silver = form == SaiyanForm.MASTERED_UI;
		double radius = silver ? SaiyanKitConfig.KIAI_ULTRA_RADIUS : SaiyanKitConfig.KIAI_RADIUS;
		Vec3 c = p.position().add(0, 1.0, 0);
		for (LivingEntity e : around(p, c, radius)) {
			if (strike(p, e, p.position(), damage(p, SaiyanKitConfig.KIAI), SaiyanKitConfig.KIAI_KNOCKBACK,
					silver ? SaiyanKitConfig.KIAI_ULTRA_LIFT : SaiyanKitConfig.KIAI_LIFT, false)) {
				impact(p, e, 0.8f);
			}
		}
		for (Projectile shot : level(p).getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(radius), s -> s.distanceToSqr(c) <= radius * radius)) {
			if (shot.getOwner() != p && (shot.getOwner() == null || !Squads.areAllies(p, shot.getOwner()))) {
				level(p).sendParticles(ParticleTypes.POOF, shot.getX(), shot.getY(), shot.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
				shot.discard();
			}
		}
		fx(p, SaiyanKitFxPayload.DOME, p.getId(), c, Vec3.ZERO, (float) radius, hitColor(form), silver ? 1 : 0);
		sound(p, SaiyanKitSounds.WAVE, 0.7f, silver ? 1.15f : 1.0f);
	}

	// ---------------------------------------------------------------- Shift+Z: Solar Flare

	static void flare(ServerPlayer p) {
		cooldown(p, FLARE);
		begin(p, FLARE, true);
		anim(p, ANIM_FLARE);
		fx(p, SaiyanKitFxPayload.FLASH, p.getId(), p.getEyePosition().add(p.getLookAngle().scale(0.25)), Vec3.ZERO, (float) SaiyanKitConfig.FLARE_RANGE,
				0xFFFFF4, 0);
		sound(p, SaiyanKitSounds.VANISH, 0.5f, 1.35f);
		long until = p.level().getGameTime() + SaiyanKitConfig.FLARE_TICKS;
		for (LivingEntity e : around(p, p.getEyePosition(), SaiyanKitConfig.FLARE_RANGE)) {
			if (isBoss(e) || !e.hasLineOfSight(p)) {
				continue; // bosses resist it
			}
			AbilityHelpers.applyControl(e, MobEffects.BLINDNESS, SaiyanKitConfig.FLARE_TICKS, 0);
			AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, SaiyanKitConfig.FLARE_TICKS, 6);
			if (e instanceof Mob m) {
				dropTarget(m);
				FLARED.add(new Flared(p.getUUID(), m, until));
			}
		}
	}

	private static void tickFlared() {
		FLARED.removeIf(f -> f.mob().isRemoved() || !f.mob().isAlive() || f.mob().level().getGameTime() > f.until());
		for (Flared f : FLARED) {
			if (f.mob().getTarget() != null) {
				dropTarget(f.mob());
			}
		}
	}

	static boolean flared(Mob m) {
		for (Flared f : FLARED) {
			if (f.mob() == m) {
				return true;
			}
		}
		return false;
	}
}
