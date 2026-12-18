package com.projecthero.mod.dinocharge.zord;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: what each Zord does on each key while ridden ({@link ZordMoves} has the table). Quick moves land at once; charges,
 * leaps, the Para's sonic beam and the finishers run over several ticks ({@link #tickRunning}). Particles only -- no block is ever
 * changed.
 */
public final class ZordActions {
	private ZordActions() {
	}

	/** A key press while riding: R, G, C, X or the Shift+Z finisher. */
	public static void use(ServerPlayer rider, ZordEntity z, int move) {
		if (!z.isActive()) {
			return;
		}
		if (z.runMove >= 0 && move != ZordMoves.X) {
			return; // one move at a time (X can still toggle the Para's flight)
		}
		int left = z.cooldownLeft(move);
		if (left > 0) {
			rider.displayClientMessage(Component.translatable("message.projecthero.dinocharge.zord_cooldown",
					Component.translatable("projecthero.dinocharge.zord_move." + ZordMoves.id(z.kind(), move)), (left + 19) / 20)
					.withStyle(ChatFormatting.GRAY), true);
			return;
		}
		int cd = ZordMoves.COOLDOWN[move];
		if (DinoCharge.superCharged(rider)) {
			cd = Math.round(cd * DinoCharge.SUPER_COOLDOWN);
		}
		z.setCooldown(move, cd);
		Kind k = z.kind();
		if (move == ZordMoves.X) {
			x(rider, z, k);
			return;
		}
		if (move == ZordMoves.R) {
			quick(rider, z, k);
			return;
		}
		start(z, move);
		z.play(move == ZordMoves.G ? "signature" : move == ZordMoves.C ? "charge_burst" : "finisher");
		sound(z, move == ZordMoves.FINISHER ? z.roarSound() : SoundEvents.RAVAGER_ATTACK, move == ZordMoves.FINISHER ? 2.0f : 1.2f,
				move == ZordMoves.FINISHER ? z.roarPitch() * 0.9f : 0.8f);
		if (move == ZordMoves.FINISHER) {
			rider.serverLevel().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.projecthero.dinocharge.zord_finisher_call",
					rider.getDisplayName(), Component.translatable("projecthero.dinocharge.zord_move." + ZordMoves.id(k, move))).withStyle(ChatFormatting.GOLD), false);
		}
	}

	private static void start(ZordEntity z, int move) {
		z.runMove = move;
		z.runAge = 0;
		z.runLeftGround = false;
		z.runMark = 0;
		z.runHits.clear();
	}

	private static void end(ZordEntity z) {
		z.runMove = -1;
		z.runHits.clear();
		z.setFlag(ZordEntity.FLAG_CHARGING, false);
	}

	// ---------------------------------------------------------------- R: the quick hit

	private static void quick(ServerPlayer rider, ZordEntity z, Kind k) {
		z.play("bite");
		float dmg = ZordMoves.damage(k, ZordMoves.R);
		Vec3 from = z.mouth();
		double reach = k == Kind.STEGO ? 6.5 : 6.0, half = k == Kind.STEGO ? 120 : 55;
		Vec3 dir = k == Kind.PARA && z.flying() ? rider.getLookAngle() : z.forward();
		Vec3 origin = k == Kind.STEGO ? z.position().add(0, 1.5, 0) : from.subtract(dir.scale(2.0));
		int hits = 0;
		for (LivingEntity e : ZordCombat.cone(rider, z, origin, dir, reach, half)) {
			if (ZordCombat.hit(rider, e, z.position(), dmg, 1.3, k == Kind.TRICERA ? 0.6 : 0.25, ZordCombat.TIER_MOVE, z.energem())) {
				hits++;
			}
		}
		ServerLevel sl = rider.serverLevel();
		Vec3 c = from.add(dir.scale(1.5));
		ZordFx.burstAt(sl, c, z.energem(), 18, 0.8);
		sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 2, 0.6, 0.3, 0.6, 0);
		SoundEvent s = switch (k) {
			case TREX -> SoundEvents.EVOKER_FANGS_ATTACK;
			case PARA -> SoundEvents.PHANTOM_BITE;
			case STEGO -> SoundEvents.IRON_GOLEM_ATTACK;
			case RAPTOR -> SoundEvents.PLAYER_ATTACK_SWEEP;
			case TRICERA -> SoundEvents.RAVAGER_ATTACK;
		};
		sound(z, s, 1.4f, 0.8f);
		if (hits > 0) {
			ZordFx.shake(z, 0.25f, 6, 10);
		}
	}

	// ---------------------------------------------------------------- X: movement

	private static void x(ServerPlayer rider, ZordEntity z, Kind k) {
		if (k == Kind.PARA) {
			boolean fly = !z.flying();
			z.setFlag(ZordEntity.FLAG_FLYING, fly);
			z.setNoGravity(fly);
			if (fly) {
				z.impulse(new Vec3(0, 0.9, 0));
				ZordFx.groundBurst(z, 4.0, 30);
				sound(z, SoundEvents.ENDER_DRAGON_FLAP, 2.0f, 0.9f);
			} else {
				sound(z, SoundEvents.ENDER_DRAGON_FLAP, 1.5f, 0.6f);
			}
			z.play("jump");
			return;
		}
		Vec3 f = z.forward();
		z.play("jump");
		switch (k) {
			case RAPTOR -> z.impulse(new Vec3(f.x * 1.3, 1.25, f.z * 1.3)); // Raptor Leap: far and high, no damage
			case TRICERA -> z.impulse(new Vec3(f.x * 0.7, 0.95, f.z * 0.7));
			default -> {
				z.impulse(new Vec3(f.x * 0.6, 1.1, f.z * 0.6)); // T-Rex Stomp Leap / Stego Quake Hop: they land hard
				start(z, ZordMoves.X);
			}
		}
		sound(z, SoundEvents.RAVAGER_STEP, 1.5f, 0.7f);
		ZordFx.groundBurst(z, 3.0, 20);
	}

	// ---------------------------------------------------------------- the running moves

	/** Every server tick of an active Zord. */
	static void tickRunning(ZordEntity z) {
		if (z.runMove < 0) {
			return;
		}
		ServerPlayer rider = z.getControllingPassenger() instanceof ServerPlayer p ? p : null;
		if (rider == null) {
			end(z);
			return;
		}
		int age = ++z.runAge;
		if (!z.onGround()) {
			z.runLeftGround = true;
		}
		Kind k = z.kind();
		switch (z.runMove) {
			case ZordMoves.X -> {
				if (landed(z, age)) {
					slam(rider, z, 6.5, ZordMoves.damage(k, ZordMoves.X), ZordCombat.TIER_MOVE, 0.45f);
					end(z);
				} else if (age > 60) {
					end(z);
				}
			}
			case ZordMoves.G -> signature(rider, z, k, age);
			case ZordMoves.C -> charge(rider, z, k, age);
			case ZordMoves.FINISHER -> finisher(rider, z, k, age);
			default -> end(z);
		}
	}

	private static boolean landed(ZordEntity z, int age) {
		return age > 4 && z.runLeftGround && z.onGround();
	}

	/** A heavy landing: a ring that hits everything around it. */
	private static void slam(ServerPlayer rider, ZordEntity z, double r, float dmg, int tier, float shake) {
		ServerLevel sl = rider.serverLevel();
		Vec3 c = z.position();
		for (LivingEntity e : ZordCombat.around(rider, z, c, r)) {
			ZordCombat.hit(rider, e, c, dmg, 1.4, 0.55, tier, z.energem());
		}
		ZordFx.ring(z, c, r, z.energem());
		ZordFx.ring(z, c, r * 0.55, z.energem());
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, tier == ZordCombat.TIER_MOVE ? 0 : 1, 0, 0, 0, 0);
		sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 4, r * 0.3, 0.3, r * 0.3, 0);
		sound(z, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.7f);
		ZordFx.shake(z, shake, tier == ZordCombat.TIER_MOVE ? 10 : 20, r * 4);
	}

	/** Landing from high up with no move running: dust and a little shake (never damage). */
	static void landing(ZordEntity z, float distance) {
		if (z.runMove >= 0) {
			return;
		}
		ZordFx.groundBurst(z, Math.min(6.0, 2.0 + distance * 0.3), 30);
		sound(z, SoundEvents.RAVAGER_STEP, 1.5f, 0.6f);
		ZordFx.shake(z, Math.min(0.5f, distance * 0.04f), 8, 16);
	}

	private static void hitOnce(ServerPlayer rider, ZordEntity z, LivingEntity e, float dmg, double kb, double lift, int tier) {
		if (z.runHits.add(e.getId())) {
			ZordCombat.hit(rider, e, z.position(), dmg, kb, lift, tier, z.energem());
		}
	}

	// ---------------------------------------------------------------- G: signatures

	private static void signature(ServerPlayer rider, ZordEntity z, Kind k, int age) {
		ServerLevel sl = rider.serverLevel();
		float dmg = ZordMoves.damage(k, ZordMoves.G);
		switch (k) {
			case TREX -> {
				// Dino Roar: a cone of sound 14 blocks out -- hits once, slows, knocks back
				Vec3 m = z.mouth();
				Vec3 dir = z.forward();
				if (age == 6) {
					sound(z, SoundEvents.ENDER_DRAGON_GROWL, 2.5f, 0.85f);
					for (LivingEntity e : ZordCombat.cone(rider, z, m, dir, 14, 32)) {
						ZordCombat.hit(rider, e, m, dmg, 2.2, 0.3, ZordCombat.TIER_MOVE, z.energem());
						RangerCombat.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 2);
					}
					ZordFx.shake(z, 0.45f, 16, 24);
				}
				if (age >= 4 && age <= 20) {
					double d = (age - 4) * 0.9;
					Vec3 c = m.add(dir.scale(d));
					double r = 0.8 + d * 0.28;
					for (int i = 0; i < 14; i++) {
						double a = Math.PI * 2 * i / 14;
						Vec3 side = new Vec3(-dir.z, 0, dir.x);
						Vec3 p = c.add(side.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
						sl.sendParticles(ZordFx.dust(z.energem(), 1.8f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
					}
					sl.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, age % 4 == 0 ? 1 : 0, 0, 0, 0, 0);
				}
				if (age >= 22) {
					end(z);
				}
			}
			case PARA -> {
				// Sonic Screech: a 40-tick beam where the rider looks; hits along it every 4 ticks
				Vec3 m = z.mouth();
				Vec3 dir = rider.getLookAngle();
				double range = 24;
				z.setBeamUntil(sl.getGameTime() + 2);
				BeamClash.report(rider, m, dir, range, 1.0f, z.energem().glow() & 0xFFFFFF);
				Vec3 end = m.add(dir.scale(range));
				ZordFx.line(sl, m, end, z.energem(), 1.2f, 1.5);
				if (age % 4 == 0) {
					for (LivingEntity e : ZordCombat.line(rider, z, m, end, 1.3)) {
						ZordCombat.hit(rider, e, m, dmg, 0.3, 0.0, ZordCombat.TIER_MOVE, z.energem());
					}
				}
				if (age % 8 == 1) {
					sound(z, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 1.6f);
				}
				if (age >= 40) {
					z.setBeamUntil(0);
					end(z);
				}
			}
			case STEGO -> {
				// Plate Burst: the back plates fire out all around
				if (age == 8) {
					sound(z, SoundEvents.TRIDENT_RIPTIDE_3.value(), 2.0f, 0.7f);
					for (LivingEntity e : ZordCombat.around(rider, z, z.position(), 9.0)) {
						ZordCombat.hit(rider, e, z.position(), dmg, 1.6, 0.4, ZordCombat.TIER_MOVE, z.energem());
					}
					ZordFx.shake(z, 0.35f, 10, 16);
				}
				if (age >= 8 && age <= 16) {
					double r = (age - 7) * 1.1;
					for (int i = 0; i < 18; i++) {
						double a = Math.PI * 2 * i / 18 + age * 0.2;
						Vec3 p = z.position().add(Math.cos(a) * r, 2.5 + (age - 8) * 0.1, Math.sin(a) * r);
						sl.sendParticles(ZordFx.dust(z.energem(), 2.0f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
						sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
					}
				}
				if (age >= 18) {
					end(z);
				}
			}
			case RAPTOR -> {
				// Raptor Pounce: leap at the creature you look at (16 blocks) and land claws first
				if (age == 1) {
					LivingEntity target = aimed(rider, z, 18);
					Vec3 to = target != null ? target.position().subtract(z.position()) : z.forward().scale(8);
					Vec3 flat = new Vec3(to.x, 0, to.z);
					double dist = Math.min(16, flat.length());
					Vec3 v = flat.lengthSqr() < 1e-4 ? Vec3.ZERO : flat.normalize().scale(0.35 + dist * 0.09);
					z.impulse(new Vec3(v.x, 0.95, v.z));
					sound(z, SoundEvents.RAVAGER_ROAR, 1.5f, 1.6f);
				}
				ZordFx.trail(z, 4);
				if (landed(z, age)) {
					for (LivingEntity e : ZordCombat.around(rider, z, z.position().add(z.forward().scale(1.5)), 4.0)) {
						ZordCombat.hit(rider, e, z.position(), dmg, 1.2, 0.3, ZordCombat.TIER_MOVE, z.energem());
						RangerCombat.stun(e, 20);
					}
					ZordFx.ring(z, z.position(), 4.0, z.energem());
					sl.sendParticles(ParticleTypes.SWEEP_ATTACK, z.getX(), z.getY() + 1.5, z.getZ(), 5, 1.5, 0.5, 1.5, 0);
					sound(z, SoundEvents.PLAYER_ATTACK_CRIT, 1.6f, 0.7f);
					ZordFx.shake(z, 0.35f, 8, 14);
					end(z);
				} else if (age > 50) {
					end(z);
				}
			}
			case TRICERA -> {
				// Horn Drill: 25 ticks of a spinning drill in front, a hit every 5 ticks
				Vec3 m = z.mouth();
				Vec3 dir = z.forward();
				for (int i = 0; i < 6; i++) {
					double a = age * 0.9 + Math.PI * 2 * i / 6;
					Vec3 side = new Vec3(-dir.z, 0, dir.x);
					Vec3 p = m.add(dir.scale(1.0 + (i % 3) * 0.6)).add(side.scale(Math.cos(a) * 0.7)).add(0, Math.sin(a) * 0.7, 0);
					sl.sendParticles(ZordFx.dust(z.energem(), 1.6f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
				}
				sl.sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 3, 0.4, 0.4, 0.4, 0.3);
				if (age % 5 == 0) {
					for (LivingEntity e : ZordCombat.cone(rider, z, m.subtract(dir.scale(1.5)), dir, 6.5, 30)) {
						ZordCombat.hit(rider, e, m, dmg, 0.4, 0.1, ZordCombat.TIER_MOVE, z.energem());
					}
					sound(z, SoundEvents.GRINDSTONE_USE, 1.2f, 0.6f);
				}
				if (age >= 25) {
					end(z);
				}
			}
		}
	}

	private static LivingEntity aimed(ServerPlayer rider, ZordEntity z, double range) {
		Vec3 eye = rider.getEyePosition();
		Vec3 end = eye.add(rider.getLookAngle().scale(range));
		for (LivingEntity e : ZordCombat.line(rider, z, eye, end, 1.5)) {
			return e;
		}
		return null;
	}

	// ---------------------------------------------------------------- C: charges

	private static void charge(ServerPlayer rider, ZordEntity z, Kind k, int age) {
		int len = switch (k) {
			case RAPTOR -> 16;
			case PARA -> 20;
			case STEGO -> 34;
			default -> 30;
		};
		double speed = switch (k) {
			case RAPTOR -> 1.4;
			case PARA -> 1.35;
			case STEGO -> 0.8;
			case TRICERA -> 1.0;
			default -> 0.9;
		};
		z.setFlag(ZordEntity.FLAG_CHARGING, true);
		Vec3 dir = k == Kind.PARA && z.flying() ? rider.getLookAngle() : z.forward();
		Vec3 v = k == Kind.PARA && z.flying() ? dir.scale(speed) : new Vec3(dir.x * speed, z.getDeltaMovement().y, dir.z * speed);
		z.impulse(v);
		ZordFx.trail(z, 5);
		if (age % 4 == 0 && z.onGround()) {
			ZordFx.groundBurst(z, 2.0, 8);
			sound(z, SoundEvents.RAVAGER_STEP, 1.2f, 0.8f);
		}
		Vec3 front = z.position().add(dir.scale(z.getBbWidth() * 0.6)).add(0, 1.0, 0);
		for (LivingEntity e : ZordCombat.around(rider, z, front, z.getBbWidth() * 0.6 + 1.2)) {
			hitOnce(rider, z, e, ZordMoves.damage(k, ZordMoves.C), k == Kind.TRICERA ? 3.0 : 2.2, 0.5, ZordCombat.TIER_MOVE);
		}
		if (age >= len || (age > 3 && z.horizontalCollision)) {
			if (z.horizontalCollision) {
				ZordFx.groundBurst(z, 2.5, 20);
				ZordFx.shake(z, 0.3f, 6, 12);
			}
			z.impulse(new Vec3(dir.x * 0.1, 0, dir.z * 0.1));
			end(z);
		}
	}

	// ---------------------------------------------------------------- Shift+Z: finishers

	private static void finisher(ServerPlayer rider, ZordEntity z, Kind k, int age) {
		ServerLevel sl = rider.serverLevel();
		float dmg = ZordMoves.damage(k, ZordMoves.FINISHER);
		Energem e = z.energem();
		if (age <= 10) {
			ZordFx.burst(z, 8); // the Energem glow builds up
		}
		switch (k) {
			case TREX, STEGO -> {
				// Super Stomp / Plate Storm Slam: up high, then down with three shockwave rings
				if (age == 10) {
					z.impulse(new Vec3(0, 1.55, 0));
				}
				if (z.runMark == 0 && age > 14 && z.runLeftGround && z.onGround()) {
					z.runMark = age;
					slam(rider, z, 10.0, dmg, ZordCombat.TIER_FINISHER, 1.0f);
				}
				int since = z.runMark == 0 ? -1 : age - z.runMark;
				if (since > 0 && since <= 8 && since % 4 == 0) {
					ZordFx.wave(z, z.position(), 14, since / 4, 2, e); // the after-rings
				}
				if (since > 10 || (z.runMark == 0 && age > 80)) {
					end(z);
				}
			}
			case PARA -> {
				// Sonic Thunder Dive: climb, then dive where the rider looks and burst on impact
				if (age == 10) {
					z.setFlag(ZordEntity.FLAG_FLYING, true);
					z.setNoGravity(true);
					z.impulse(new Vec3(0, 1.4, 0));
				}
				if (age >= 22 && age < 60) {
					z.setFlag(ZordEntity.FLAG_CHARGING, true);
					Vec3 dir = rider.getLookAngle();
					if (dir.y > -0.25) {
						dir = new Vec3(dir.x, -0.45, dir.z).normalize();
					}
					z.impulse(dir.scale(1.6));
					ZordFx.trail(z, 8);
					sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, z.getX(), z.getY() + 2, z.getZ(), 8, 1.5, 1, 1.5, 0.2);
					if (age > 24 && (z.onGround() || z.horizontalCollision || z.verticalCollision)) {
						slam(rider, z, 8.0, dmg, ZordCombat.TIER_FINISHER, 0.9f);
						sl.sendParticles(ParticleTypes.FLASH, z.getX(), z.getY() + 1, z.getZ(), 1, 0, 0, 0, 0);
						z.impulse(new Vec3(0, 0.6, 0));
						end(z);
						return;
					}
				}
				if (age >= 60) {
					end(z);
				}
			}
			case RAPTOR -> {
				// Cyclone Slash: a spinning blur, four quick cuts then the big one
				z.setYRot(z.getYRot() + 36f);
				for (int i = 0; i < 8; i++) {
					double a = age * 0.7 + Math.PI * 2 * i / 8;
					Vec3 p = z.position().add(Math.cos(a) * 4.0, 1.5 + (i % 2), Math.sin(a) * 4.0);
					sl.sendParticles(ZordFx.dust(e, 2.0f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
				}
				if (age > 10 && age % 6 == 0 && age < 34) {
					sl.sendParticles(ParticleTypes.SWEEP_ATTACK, z.getX(), z.getY() + 1.6, z.getZ(), 6, 3, 0.5, 3, 0);
					sound(z, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.8f);
					for (LivingEntity t : ZordCombat.around(rider, z, z.position(), 6.0)) {
						ZordCombat.hit(rider, t, z.position(), 10f, 0.2, 0.15, ZordCombat.TIER_MOVE, e); // v0.18.7 A tier: 10 a cut (was 12)
					}
				}
				if (age == 40) {
					for (LivingEntity t : ZordCombat.around(rider, z, z.position(), 7.0)) {
						ZordCombat.hit(rider, t, z.position(), dmg, 2.0, 0.6, ZordCombat.TIER_FINISHER, e);
					}
					ZordFx.ring(z, z.position(), 7.0, e);
					sound(z, SoundEvents.PLAYER_ATTACK_CRIT, 2.0f, 0.6f);
					ZordFx.shake(z, 0.7f, 14, 24);
					end(z);
				}
			}
			case TRICERA -> {
				// Drill Rampage: a 40-tick drill charge that runs everything over, then a ring
				if (age > 10) {
					z.setFlag(ZordEntity.FLAG_CHARGING, true);
					Vec3 dir = z.forward();
					z.impulse(new Vec3(dir.x * 1.15, z.getDeltaMovement().y, dir.z * 1.15));
					ZordFx.trail(z, 8);
					Vec3 m = z.mouth();
					sl.sendParticles(ZordFx.dust(e, 2.2f), m.x, m.y, m.z, 6, 0.6, 0.6, 0.6, 0);
					sl.sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 4, 0.5, 0.5, 0.5, 0.3);
					if (age % 3 == 0) {
						ZordFx.groundBurst(z, 2.5, 10);
					}
					for (LivingEntity t : ZordCombat.around(rider, z, m, 3.2)) {
						hitOnce(rider, z, t, dmg, 3.2, 0.7, ZordCombat.TIER_FINISHER);
					}
				}
				if (age >= 50 || (age > 14 && z.horizontalCollision)) {
					ZordFx.ring(z, z.position(), 6.0, e);
					ZordFx.shake(z, 0.6f, 12, 20);
					sound(z, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.8f);
					end(z);
				}
			}
		}
	}

	static void sound(ZordEntity z, SoundEvent s, float vol, float pitch) {
		z.level().playSound(null, z.getX(), z.getY(), z.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}
}
