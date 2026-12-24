package com.projecthero.mod.ghostrider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.GhostRiderEntityTypes;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.ghostrider.network.GhostRiderMarkPayload;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ghost Rider's moves (v0.16.5, the kit revamped in v0.18.11): the gate, the judgement moves, the bike and the Rush. The chain
 * moves live in {@link GhostRiderChain}, the Breath and the Shotgun in {@link GhostRiderFire}. Each one is gated by {@link #begin} (transformed, off cooldown, enough Hellfire),
 * runs as a small per-player session ticked from {@link #tick}, and deals its damage through {@link GhostRiderCombat}.
 *
 * <pre>
 *   R (1)  Chain Combo / hold: Hellfire Breath     Shift+R  Hellfire Shotgun
 *   G (2)  Chain Hook              Shift+G  Chain Cyclone
 *   X (3)  Hell Cycle / riding: Cycle Jump      Shift+X  send the bike back
 *   Z (4)  Penance Stare           Shift+Z  Judgement Day
 *   V (5)  Hellfire Rush           Shift+V  Hellfire Eruption
 *   C (6)  Chain Guard (hold)      Shift+C  Judgement Mark
 * </pre>
 */
public final class GhostRiderAbilities {
	public static final String COMBO = "chain_combo";
	public static final String BREATH = "hellfire_breath";
	public static final String SHOTGUN = "hellfire_shotgun";
	public static final String HOOK = "chain_hook";
	public static final String CYCLONE = "chain_cyclone";
	public static final String GUARD = "chain_guard";
	public static final String CYCLE = "hell_cycle";
	public static final String CYCLE_JUMP = "cycle_jump";
	public static final String MARK = "judgement_mark";
	public static final String STARE = "penance_stare";
	public static final String JUDGEMENT = "judgement_day";
	public static final String RUSH = "hellfire_rush";
	public static final String ERUPTION = "hellfire_eruption";
	public static final String DRIFT = "hell_drift";

	private static final class Rush {
		final Vec3 dir;
		final long start;
		Vec3 last;
		double travelled;
		final Set<Integer> hit = new HashSet<>();

		Rush(Vec3 dir, long start, Vec3 last) {
			this.dir = dir;
			this.start = start;
			this.last = last;
		}
	}

	private static final class Eruption {
		final Vec3 center;
		final long start;

		Eruption(Vec3 center, long start) {
			this.center = center;
			this.start = start;
		}
	}

	private static final Map<UUID, Rush> RUSHES = new ConcurrentHashMap<>();
	private static final Map<UUID, Eruption> ERUPTIONS = new ConcurrentHashMap<>();
	/** Transformation effect start times. */
	private static final Map<UUID, Long> TRANSFORM_FX = new ConcurrentHashMap<>();
	/** The Hell Cycle each rider summoned (entity id). */
	private static final Map<UUID, Integer> CYCLES = new ConcurrentHashMap<>();
	/** When he whistled for a bike he is not on yet. */
	private static final Map<UUID, Long> WHISTLES = new ConcurrentHashMap<>();

	private GhostRiderAbilities() {
	}

	static void clearSessionState() {
		GhostRiderChain.clearSessionState();
		GhostRiderFire.clearSessionState();
		HellfireGround.clearSessionState();
		RUSHES.clear();
		ERUPTIONS.clear();
		GhostRiderJudgement.clearSessionState();
		TRANSFORM_FX.clear();
		CYCLES.clear();
		WHISTLES.clear();
	}

	/** Ends every running move of this player (revert, death, logout, revoke). The bike is {@link #dismissCycle}. */
	public static void clear(ServerPlayer p) {
		UUID id = p.getUUID();
		GhostRiderChain.clear(p);
		GhostRiderFire.clear(p);
		RUSHES.remove(id);
		ERUPTIONS.remove(id);
		GhostRiderJudgement.clear(p);
		TRANSFORM_FX.remove(id);
		WHISTLES.remove(id);
	}

	/** Is this move's session running for {@code p}? (Tests.) */
	public static boolean running(ServerPlayer p, String id) {
		UUID u = p.getUUID();
		return switch (id) {
			case BREATH -> GhostRiderFire.breathing(p);
			case HOOK -> GhostRiderChain.hooked(p);
			case RUSH -> RUSHES.containsKey(u);
			case ERUPTION -> ERUPTIONS.containsKey(u);
			case STARE -> GhostRiderJudgement.staring(p);
			case JUDGEMENT -> GhostRiderJudgement.judging(p);
			case CYCLONE -> GhostRider.state(p).spinUntil > p.level().getGameTime();
			case GUARD -> GhostRider.guardUp(p);
			case CYCLE -> cycleOf(p) != null;
			default -> false;
		};
	}

	// ---------------------------------------------------------------- the gate

	static boolean begin(ServerPlayer p, String id, float cost) {
		if (!GhostRider.canAct(p) || GhostRiderJudgement.busy(p)) {
			return false;
		}
		int cd = GhostRider.cooldownRemaining(p, id);
		if (cd > 0) {
			GhostRider.say(p, "message.projecthero.ghost_rider.cooldown", ChatFormatting.GRAY,
					Component.translatable("projecthero.ghost_rider.ability." + id), String.format(java.util.Locale.ROOT, "%.1f", cd / 20.0f));
			return false;
		}
		if (!GhostRider.spendHellfire(p, cost)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.low_hellfire", ChatFormatting.GOLD, (int) Math.ceil(cost),
					(int) Math.floor(GhostRider.hellfire(p)));
			return false;
		}
		return true;
	}

	static void cooldown(ServerPlayer p, String id, int ticks) {
		GhostRiderState n = GhostRider.state(p).copy();
		n.abilityReadyAt.put(id, p.level().getGameTime() + ticks);
		GhostRider.save(p, n);
	}

	static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}

	/** In front of the right hand, roughly. */
	static Vec3 hand(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		return eye.add(look.scale(0.7)).add(right.scale(0.35)).add(0, -0.35, 0);
	}

	static Vec3 flatLook(ServerPlayer p) {
		Vec3 l = p.getLookAngle();
		Vec3 f = new Vec3(l.x, 0, l.z);
		return f.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : f.normalize();
	}

	// ================================================================ the transformation effect

	static void beginTransformFx(ServerPlayer p) {
		TRANSFORM_FX.put(p.getUUID(), p.level().getGameTime());
		sound(p, SoundEvents.FIRECHARGE_USE, 0.9f, 0.5f);
	}

	/**
	 * What the change sounds like, and the few real particles it adds to what each client draws for itself ({@code GhostRiderChange}).
	 * Beats, in {@link GhostRiderConfig#changeAge} ticks: leather hauled round each limb and pulled tight; flesh catching, cracking and
	 * dripping, a heartbeat under it; the breath drawn in; the burst; the roar of the blaze; the crackle it settles to.
	 */
	private static void tickTransformFx(ServerPlayer p, long start, long now) {
		GhostRiderState s = GhostRider.state(p);
		ServerLevel level = level(p);
		if (s.halfShift) {
			tickRiseFx(p, s, level, (int) (now - start));
			return;
		}
		int age = Math.round(GhostRiderConfig.changeAge(s.half, now - start));
		if (age > GhostRiderConfig.TRANSFORM_TICKS || !s.transformed || !p.isAlive()) {
			TRANSFORM_FX.remove(p.getUUID());
			return;
		}
		if (!s.half && age <= GhostRiderConfig.WRAP_TICKS) {
			wrapFx(p, level, age);
		}
		if (age >= GhostRiderConfig.MELT_START && age < GhostRiderConfig.MELT_END) {
			int t = age - GhostRiderConfig.MELT_START;
			if (t == 0) {
				sound(p, SoundEvents.FIRECHARGE_USE, 0.8f, 0.7f);
				sound(p, SoundEvents.RAVAGER_STUNNED, 0.7f, 0.6f);
			}
			if (t % 9 == 0) {
				sound(p, SoundEvents.FIRE_AMBIENT, 1.3f, 0.7f + 0.01f * t);
				sound(p, SoundEvents.WARDEN_HEARTBEAT, 0.9f, 0.8f + 0.012f * t);
			}
			if (t % 7 == 3) {
				sound(p, SoundEvents.LAVA_POP, 0.9f, 0.6f + 0.05f * (t % 4));
				sound(p, SoundEvents.BONE_BLOCK_HIT, 0.5f, 0.6f);
			}
			if (t == 22) {
				sound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 0.7f);
			}
			if (t % 2 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getEyeY() + 0.35, p.getZ(), 2, 0.14, 0.1, 0.14, 0.015);
			}
		}
		if (age == GhostRiderConfig.MELT_END) {
			sound(p, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9f, 0.6f); // the breath drawn in
		}
		if (age == GhostRiderConfig.BURST_TICK) {
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.9f);
			sound(p, SoundEvents.BLAZE_SHOOT, 1.6f, 0.5f);
			sound(p, SoundEvents.RAVAGER_ROAR, 1.1f, 0.55f);
			GhostRiderCombat.shake(level, p.position(), 0.6f, 10, 12.0);
		}
		if (age > GhostRiderConfig.BURST_TICK && age < GhostRiderConfig.CALM_TICK && age % 6 == 0) {
			sound(p, SoundEvents.BLAZE_BURN, 1.4f, 0.6f);
			sound(p, SoundEvents.FIRE_AMBIENT, 1.6f, 0.6f);
		}
		if (age == GhostRiderConfig.CALM_TICK + 6) {
			level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getEyeY() + 1.2, p.getZ(), 10, 0.15, 0.3, 0.15, 0.03);
			sound(p, SoundEvents.FIRE_AMBIENT, 1.0f, 0.9f);
		}
	}

	/** Leather dragged round him, limb after limb, and the snap of it closing; {@code age} ticks into the wrap. */
	/** Nightfall, Half Spirit to full: the leather goes on over a skull already burning, and the fire flares as it closes. */
	static void beginRiseFx(ServerPlayer p) {
		beginTransformFx(p);
	}

	private static void tickRiseFx(ServerPlayer p, GhostRiderState s, ServerLevel level, int age) {
		if (age > GhostRiderConfig.RISE_TICKS || s.half || !s.transformed || !p.isAlive()) {
			TRANSFORM_FX.remove(p.getUUID());
			return;
		}
		if (age <= GhostRiderConfig.WRAP_TICKS) {
			wrapFx(p, level, age);
		}
		if (age == GhostRiderConfig.RISE_FLARE) {
			sound(p, SoundEvents.BLAZE_SHOOT, 1.4f, 0.5f);
			sound(p, SoundEvents.RAVAGER_ROAR, 0.8f, 0.6f);
			GhostRiderCombat.shake(level, p.position(), 0.35f, 7, 8.0);
		}
	}

	/** The way back: the fire gutters, and the leather ({@code leather}) burns off him in smoke. */
	static void backFx(ServerPlayer p, boolean leather) {
		TRANSFORM_FX.remove(p.getUUID());
		ServerLevel level = level(p);
		sound(p, SoundEvents.BLAZE_SHOOT, 0.7f, 0.6f);
		sound(p, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.7f);
		if (leather) {
			sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0f, 0.5f);
		}
		level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + (leather ? 1.0 : 1.7), p.getZ(), 16, 0.25, leather ? 0.5 : 0.2, 0.25, 0.02);
	}

	static void wrapFx(ServerPlayer p, ServerLevel level, int age) {
		if (age % 5 == 1) {
			sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0f, 0.55f + 0.008f * age);
			sound(p, SoundEvents.FIRE_AMBIENT, 0.7f, 1.2f);
		}
		if (age == 34 || age == 40 || age == 46) {
			sound(p, SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.9f, 0.7f);
		}
		if (age % 4 == 0) {
			Vec3 back = p.position().add(0, 0.9, 0).subtract(Vec3.directionFromRotation(0f, p.yBodyRot).scale(0.3));
			level.sendParticles(ParticleTypes.SMOKE, back.x, back.y, back.z, 1, 0.2, 0.5, 0.2, 0.01);
		}
	}

	static double groundY(ServerLevel level, Vec3 at) {
		BlockPos pos = BlockPos.containing(at.x, at.y + 2, at.z);
		for (int i = 0; i < 6; i++) {
			if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
				return pos.getY();
			}
			pos = pos.below();
		}
		return at.y;
	}

	// ================================================================ X: Hell Cycle

	public static HellCycleEntity cycleOf(ServerPlayer p) {
		Integer id = CYCLES.get(p.getUUID());
		if (id == null) {
			return null;
		}
		Entity e = p.level().getEntity(id);
		if (e instanceof HellCycleEntity c && c.isAlive()) {
			return c;
		}
		CYCLES.remove(p.getUUID());
		return null;
	}

	/**
	 * X (v0.16.5 rework): riding his bike, the Cycle Jump; otherwise a bike under him (one left standing somewhere is
	 * called back to hell first). Shift+X is {@link #sendCycleBack}.
	 */
	public static void cycleKey(ServerPlayer p) {
		HellCycleEntity bike = cycleOf(p);
		if (bike != null && p.getVehicle() == bike) {
			cycleJump(p);
		} else {
			cycle(p);
		}
	}

	/** Shift+X: the bike goes back to hell (v0.16.5 rework). */
	public static void sendCycleBack(ServerPlayer p) {
		if (cycleOf(p) == null) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_cycle", ChatFormatting.GRAY);
			return;
		}
		dismissCycle(p);
	}

	/** On his Hell Cycle right now? */
	public static boolean riding(net.minecraft.world.entity.player.Player p) {
		return p.getVehicle() instanceof HellCycleEntity;
	}

	/**
	 * Summons the Hell Cycle (replacing one left standing). v0.18.11: on the ground he whistles, it bursts out of the ground beside
	 * him and he swings onto it; in the air or the water there is nothing to burst out of, and it is simply under him.
	 */
	public static void cycle(ServerPlayer p) {
		if (!begin(p, CYCLE, 0f)) {
			return;
		}
		if (p.isPassenger()) {
			GhostRider.say(p, "message.projecthero.ghost_rider.cycle_busy", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, CYCLE, GhostRiderConfig.CYCLE_COOLDOWN);
		dismissCycle(p);
		if (!p.onGround()) {
			HellCycleEntity bike = callBike(p, p.position(), false);
			if (bike != null) {
				p.startRiding(bike, true);
				arrival(p, bike);
			}
			return;
		}
		WHISTLES.put(p.getUUID(), p.level().getGameTime());
		GhostRider.setAnim(p, GhostRiderState.ANIM_SUMMON);
		sound(p, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.6f, 1.5f);
	}

	private static HellCycleEntity callBike(ServerPlayer p, Vec3 at, boolean rising) {
		ServerLevel level = level(p);
		HellCycleEntity bike = GhostRiderEntityTypes.HELL_CYCLE.create(level);
		if (bike == null) {
			return null;
		}
		bike.moveTo(at.x, at.y, at.z, p.getYRot(), 0f);
		bike.setOwner(p.getUUID());
		if (rising) {
			bike.rise();
		}
		level.addFreshEntity(bike);
		CYCLES.put(p.getUUID(), bike.getId());
		return bike;
	}

	private static void arrival(ServerPlayer p, HellCycleEntity bike) {
		ServerLevel level = level(p);
		if (GhostRider.transformed(p)) {
			level.sendParticles(GhostRider.flame(p), bike.getX(), bike.getY() + 0.4, bike.getZ(), 40, 0.7, 0.3, 0.7, 0.07);
			level.playSound(null, bike.getX(), bike.getY(), bike.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2f, 0.4f);
		} else {
			// v0.16.5: a human's bike arrives cold -- smoke, no fire
			level.playSound(null, bike.getX(), bike.getY(), bike.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6f, 0.6f);
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE, bike.getX(), bike.getY() + 0.5, bike.getZ(), 6, 0.8, 0.3, 0.8, 0.02);
		level.playSound(null, bike.getX(), bike.getY(), bike.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	/** Room for the bike beside him (right, left, ahead), or where he stands. */
	private static Vec3 besideHim(ServerPlayer p) {
		ServerLevel level = level(p);
		Vec3 f = flatLook(p), r = new Vec3(-f.z, 0, f.x);
		for (Vec3 way : new Vec3[] { r, r.scale(-1), f }) {
			Vec3 at = p.position().add(way.scale(1.7));
			at = new Vec3(at.x, groundY(level, at), at.z);
			AABB box = GhostRiderEntityTypes.HELL_CYCLE.getDimensions().makeBoundingBox(at);
			if (Math.abs(at.y - p.getY()) <= 1.1 && level.noCollision(box) && !level.noCollision(box.move(0, -0.3, 0))) {
				return at;
			}
		}
		return p.position();
	}

	private static void tickWhistle(ServerPlayer p, long at, long now) {
		long age = now - at;
		HellCycleEntity bike = cycleOf(p);
		if (age == 2) {
			sound(p, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.6f, 2.0f);
		}
		if (age >= GhostRiderConfig.CYCLE_CALL_TICK && bike == null) {
			if (age > GhostRiderConfig.CYCLE_CALL_TICK) {
				WHISTLES.remove(p.getUUID()); // (it is gone again)
				return;
			}
			bike = callBike(p, besideHim(p), true);
			if (bike != null) {
				com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.send(level(p), com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.crack(p),
						bike.position(), p.getYRot(), 2.2);
				arrival(p, bike);
				GhostRiderCombat.shake(level(p), bike.position(), 0.5f, 10, 10.0);
			}
		}
		if (age >= GhostRiderConfig.CYCLE_MOUNT_TICK) {
			WHISTLES.remove(p.getUUID());
			if (bike != null && GhostRider.canAct(p) && !p.isPassenger() && !bike.isVehicle()) {
				if (bike.distanceToSqr(p) > 9.0) {
					bike.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0f); // (he walked on: it comes to him)
				}
				p.startRiding(bike, true);
			}
		}
	}

	/** Sends the bike back to hell (Shift+X, revert, death, logout). */
	public static void dismissCycle(ServerPlayer p) {
		HellCycleEntity bike = cycleOf(p);
		CYCLES.remove(p.getUUID());
		WHISTLES.remove(p.getUUID());
		if (bike == null) {
			return;
		}
		ServerLevel level = (ServerLevel) bike.level();
		level.sendParticles(ParticleTypes.FLAME, bike.getX(), bike.getY() + 0.5, bike.getZ(), 30, 0.7, 0.3, 0.7, 0.04);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, bike.getX(), bike.getY() + 0.5, bike.getZ(), 15, 0.6, 0.3, 0.6, 0.02);
		level.playSound(null, bike.getX(), bike.getY(), bike.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.6f);
		bike.ejectPassengers();
		bike.discard();
	}

	// ================================================================ X while riding: Cycle Jump

	public static void cycleJump(ServerPlayer p) {
		HellCycleEntity bike = cycleOf(p);
		if (bike == null || p.getVehicle() != bike) {
			GhostRider.say(p, "message.projecthero.ghost_rider.not_riding", ChatFormatting.GRAY);
			return;
		}
		if (!begin(p, CYCLE_JUMP, GhostRiderConfig.CYCLE_JUMP_COST)) {
			return;
		}
		cooldown(p, CYCLE_JUMP, GhostRiderConfig.CYCLE_JUMP_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_CYCLE_JUMP);
		Vec3 look = flatLook(p).add(0, 0.55, 0);
		Vec3 v = AbilityHelpers.ballisticLaunch(look, GhostRiderConfig.CYCLE_JUMP_DISTANCE, bike.onGround());
		bike.leap(v, p);
		sound(p, SoundEvents.BLAZE_SHOOT, 1.2f, 0.5f);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.5f, 1.8f);
	}

	/** The bike came down from a Cycle Jump: a burning landing. */
	public static void cycleLanded(ServerPlayer p, Vec3 at) {
		ServerLevel level = level(p);
		GhostRiderCombat.radial(p, at, GhostRiderConfig.CYCLE_JUMP_RADIUS, GhostRiderConfig.CYCLE_JUMP_DAMAGE, 1.0, 0.5, 5, null);
		com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.send(level, com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.crack(p), at,
				p.getYRot(), GhostRiderConfig.CYCLE_JUMP_RADIUS);
		com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.send(level, com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.ring(p), at,
				p.getYRot(), GhostRiderConfig.CYCLE_JUMP_RADIUS);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * 2 * i / 12;
			HellfireGround.lightFloor(p, at.add(Math.cos(a) * 3.2, 0, Math.sin(a) * 3.2));
		}
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 10, 1.0, 0.2, 1.0, 0.0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
		GhostRiderCombat.shake(level, at, 0.8f, 10, 16.0);
	}

	// ================================================================ C while riding: the drift

	/** One hard burning circle, to the side he steers (right when he steers neither way). */
	public static void drift(ServerPlayer p) {
		HellCycleEntity bike = cycleOf(p);
		if (bike == null || p.getVehicle() != bike || bike.drifting() != 0 || bike.leaping() || GhostRiderChain.hooked(p)
				|| !begin(p, DRIFT, GhostRiderConfig.DRIFT_COST)) {
			return;
		}
		cooldown(p, DRIFT, GhostRiderConfig.DRIFT_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_DRIFT);
		bike.drift(p.xxa > 0.01f ? -1 : 1);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 1.9f);
		sound(p, SoundEvents.GRINDSTONE_USE, 1.2f, 0.6f);
	}

	/** The circle is closed: everything caught inside the ring burns. */
	public static void drifted(ServerPlayer p, Vec3 centre, Set<Integer> hit) {
		ServerLevel level = level(p);
		double r = GhostRiderConfig.DRIFT_RADIUS;
		GhostRiderCombat.radial(p, centre.add(0, 0.5, 0), r + 1.0, GhostRiderConfig.DRIFT_DAMAGE, 0.2, 0.3, 4, hit);
		com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.send(level, com.projecthero.mod.ghostrider.network.GhostRiderFxPayload.ring(p), centre,
				p.getYRot(), r);
		for (int i = 0; i < 24; i++) {
			double a = Math.PI * 2 * i / 24;
			HellfireGround.lightFloor(p, centre.add(Math.cos(a) * r, 0, Math.sin(a) * r));
		}
		level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.4f, 0.5f);
	}

	// ================================================================ Shift+C: Judgement Mark

	public static void mark(ServerPlayer p) {
		List<LivingEntity> guilty = GhostRiderCombat.within(p, p.getEyePosition(), GhostRiderConfig.MARK_RANGE,
				e -> GhostRiderCombat.isTarget(p, e) && GhostRiderDamage.guilt(e) > 0);
		if (guilty.isEmpty()) {
			if (GhostRider.canAct(p)) {
				GhostRider.say(p, "message.projecthero.ghost_rider.no_guilty", ChatFormatting.GRAY);
			}
			return;
		}
		if (!begin(p, MARK, GhostRiderConfig.MARK_COST)) {
			return;
		}
		cooldown(p, MARK, GhostRiderConfig.MARK_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_MARK);
		ServerLevel level = level(p);
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity e : guilty) {
			GhostRiderDamage.mark(p, e, GhostRiderConfig.MARK_TICKS);
			ids.add(e.getId());
			Vec3 c = e.position().add(0, e.getBbHeight() + 0.3, 0);
			level.sendParticles(GhostRider.EMBER, c.x, c.y, c.z, 12, 0.2, 0.2, 0.2, 0.0);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0.02);
		}
		ServerPlayNetworking.send(p, new GhostRiderMarkPayload(ids, GhostRiderConfig.MARK_TICKS));
		sound(p, SoundEvents.WITHER_AMBIENT, 0.8f, 0.6f);
		sound(p, SoundEvents.BELL_RESONATE, 0.8f, 0.5f);
		GhostRider.say(p, "message.projecthero.ghost_rider.marked", ChatFormatting.RED, ids.size());
	}

	// ================================================================ Shift+X on foot: Hellfire Rush

	public static void rush(ServerPlayer p) {
		if (RUSHES.containsKey(p.getUUID()) || !begin(p, RUSH, GhostRiderConfig.RUSH_COST)) {
			return;
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		cooldown(p, RUSH, GhostRiderConfig.RUSH_COOLDOWN);
		long now = p.level().getGameTime();
		RUSHES.put(p.getUUID(), new Rush(flatLook(p), now, p.position()));
		GhostRiderState n = GhostRider.state(p).copy();
		n.rushing = true;
		n.animId = GhostRiderState.ANIM_RUSH;
		n.animStart = now;
		GhostRider.save(p, n);
		sound(p, SoundEvents.BLAZE_SHOOT, 1.4f, 0.4f);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 1.2f);
	}

	private static void endRush(ServerPlayer p) {
		RUSHES.remove(p.getUUID());
		GhostRiderState s = GhostRider.state(p);
		if (s.rushing) {
			GhostRiderState n = s.copy();
			n.rushing = false;
			GhostRider.save(p, n);
		}
		AbilityHelpers.launchSelf(p, p.getDeltaMovement().multiply(0.2, 1.0, 0.2));
	}

	private static void tickRush(ServerPlayer p, Rush r, long now) {
		long age = now - r.start;
		r.travelled += p.position().subtract(r.last).horizontalDistance();
		r.last = p.position();
		if (r.travelled >= GhostRiderConfig.RUSH_DISTANCE || age > 20 || (age > 2 && p.horizontalCollision) || !p.isAlive()) {
			endRush(p);
			return;
		}
		AbilityHelpers.launchSelf(p, new Vec3(r.dir.x * GhostRiderConfig.RUSH_SPEED, Math.min(0.0, p.getDeltaMovement().y), r.dir.z * GhostRiderConfig.RUSH_SPEED));
		ServerLevel level = level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.0, p.getZ(), 14, 0.4, 0.6, 0.4, 0.03);
		level.sendParticles(GhostRider.HELLFIRE_BIG, p.getX(), p.getY() + 1.0, p.getZ(), 4, 0.3, 0.5, 0.3, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.5, p.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
		HellfireGround.lightFloor(p, p.position().subtract(r.dir.scale(1.2)));
		AABB box = p.getBoundingBox().inflate(1.2, 0.5, 1.2).expandTowards(r.dir.scale(1.2));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> GhostRiderCombat.isTarget(p, e))) {
			if (r.hit.add(e.getId())) {
				if (GhostRiderCombat.strike(p, e, p.position().subtract(r.dir), GhostRiderConfig.RUSH_DAMAGE, GhostRiderConfig.RUSH_KNOCKBACK, 0.55, 5)) {
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f);
					GhostRiderCombat.shake(level, e.position(), 0.4f, 6, 10.0);
				}
			}
		}
	}

	// ================================================================ Shift+V: Hellfire Eruption

	public static void eruption(ServerPlayer p) {
		if (ERUPTIONS.containsKey(p.getUUID()) || !begin(p, ERUPTION, GhostRiderConfig.ERUPTION_COST)) {
			return;
		}
		cooldown(p, ERUPTION, GhostRiderConfig.ERUPTION_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_ERUPTION);
		ERUPTIONS.put(p.getUUID(), new Eruption(p.position(), p.level().getGameTime()));
		sound(p, SoundEvents.RAVAGER_ROAR, 0.8f, 0.5f);
	}

	private static void tickEruption(ServerPlayer p, Eruption er, long now) {
		long age = now - er.start;
		ServerLevel level = level(p);
		Vec3 c = er.center;
		double r = GhostRiderConfig.ERUPTION_RADIUS;
		if (age == 7) {
			// the fist hits the ground: pillars burst up all round
			GhostRiderCombat.radial(p, c.add(0, 0.5, 0), r, GhostRiderConfig.ERUPTION_DAMAGE, 0.4, GhostRiderConfig.ERUPTION_LIFT, 6, null);
			for (int i = 0; i < 14; i++) {
				double a = Math.PI * 2 * i / 14 + p.getRandom().nextDouble() * 0.3;
				double d = 1.5 + p.getRandom().nextDouble() * (r - 1.5);
				pillar(level, c.add(Math.cos(a) * d, 0, Math.sin(a) * d));
			}
			pillar(level, c);
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f, 0.6f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.6f, 0.4f);
			GhostRiderCombat.shake(level, c, 1.2f, 16, 24.0);
		}
		if (age > 7) {
			// the ground keeps burning
			if (age % 3 == 0) {
				for (int i = 0; i < 6; i++) {
					double a = p.getRandom().nextDouble() * Math.PI * 2;
					double d = Math.sqrt(p.getRandom().nextDouble()) * r;
					Vec3 at = c.add(Math.cos(a) * d, 0, Math.sin(a) * d);
					double y = groundY(level, at);
					level.sendParticles(ParticleTypes.FLAME, at.x, y + 0.1, at.z, 2, 0.15, 0.05, 0.15, 0.02);
				}
			}
			if (age % 20 == 0) {
				for (LivingEntity e : GhostRiderCombat.within(p, c.add(0, 0.5, 0), r, e -> GhostRiderCombat.isHostile(p, e) && e.onGround())) {
					GhostRiderCombat.strike(p, e, c, GhostRiderConfig.ERUPTION_GROUND_DAMAGE, 0.0, 0.0, 2);
				}
			}
		}
		if (age >= 7 + GhostRiderConfig.ERUPTION_BURN_TICKS) {
			ERUPTIONS.remove(p.getUUID());
		}
	}

	private static void pillar(ServerLevel level, Vec3 at) {
		double y = groundY(level, at);
		for (int k = 0; k < 7; k++) {
			level.sendParticles(ParticleTypes.FLAME, at.x, y + k * 0.5, at.z, 5, 0.2, 0.2, 0.2, 0.04);
		}
		level.sendParticles(GhostRider.HELLFIRE_BIG, at.x, y + 1.5, at.z, 6, 0.25, 1.2, 0.25, 0.0);
		level.sendParticles(ParticleTypes.LAVA, at.x, y + 0.5, at.z, 2, 0.2, 0.2, 0.2, 0.0);
	}

	// ================================================================ tick

	static void tick(ServerPlayer p) {
		UUID u = p.getUUID();
		long now = p.level().getGameTime();
		Long fx = TRANSFORM_FX.get(u);
		if (fx != null) {
			tickTransformFx(p, fx, now);
		}
		Long whistle = WHISTLES.get(u);
		if (whistle != null) {
			tickWhistle(p, whistle, now);
		}
		GhostRiderChain.tick(p, now);
		GhostRiderFire.tick(p, now);
		Rush r = RUSHES.get(u);
		if (r != null) {
			tickRush(p, r, now);
		}
		Eruption er = ERUPTIONS.get(u);
		if (er != null) {
			tickEruption(p, er, now);
		}
		GhostRiderJudgement.tick(p, now);
		GhostRiderState s = GhostRider.state(p);
		if (s.chainUntil != 0L && s.chainUntil <= now) {
			GhostRiderState n = s.copy();
			n.chainUntil = 0L;
			n.chainTarget = List.of();
			GhostRider.save(p, n);
		}
		// a bike whose rider got off (or that lost its rider) goes back to hell after a moment
		HellCycleEntity bike = cycleOf(p);
		if (bike != null && bike.getFirstPassenger() != p && bike.tickCount % 20 == 0 && bike.idleTicks() > 200) {
			dismissCycle(p);
		}
	}
}
