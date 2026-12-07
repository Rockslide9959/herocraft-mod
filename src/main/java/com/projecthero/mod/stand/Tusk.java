package com.projecthero.mod.stand;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.entity.SpinHoleEntity;
import com.projecthero.mod.stand.entity.StandEntities;
import com.projecthero.mod.stand.entity.TuskNailEntity;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 <b>Tusk</b> (Johnny Joestar's Stand), {@code docs/TUSK_DESIGN.md}. Four Acts, unlocked by Tusk XP (damage dealt with Tusk,
 * +10 a kill): Act 2 at {@link #ACT2_XP}, Act 3 at {@link #ACT3_XP}, Act 4 at {@link #ACT4_XP}. There is no Act key: using a move of
 * an Act switches Tusk to that Act (user's rule). Act 4 only fires from a horse.
 *
 * <p>The user is Johnny: crippled (user: "make him slow on foot as he can crawl around, give him a leap ability and he can still jump
 * 1 block gaps and he can run but hes still not very fast, hes also basically 1 block tall since hes crawling, make him fast on the
 * horse aswell") -- the crawl pose ({@code TuskCrawlPoseMixin}), a slow crawl and a slow run (attribute modifiers here), a hop that
 * carries forward, X Leap, and +50% speed for the horse he rides.
 */
public final class Tusk {
	// ---------------------------------------------------------------- Acts
	public static final int ACT2_XP = 150;
	public static final int ACT3_XP = 400;
	public static final int ACT4_XP = 800;
	public static final int KILL_XP = 10;

	// ---------------------------------------------------------------- nails
	public static final int NAILS = 10;
	public static final int NAIL_REGROW = 30;
	public static final double NAIL_SPEED = 2.0;

	public static final float NAIL_DAMAGE = 6f;
	public static final int NAIL_COOLDOWN = 6;
	public static final float VOLLEY_DAMAGE = 5f;
	public static final int VOLLEY_MAX = 5;
	public static final int VOLLEY_COOLDOWN = 80;
	public static final float VOLLEY_COST = 8f;

	public static final float GOLDEN_DAMAGE = 10f;
	public static final int GOLDEN_COOLDOWN = 60;
	public static final float GOLDEN_COST = 10f;
	public static final int HOLE_LIFE = 120;
	public static final double HOLE_RANGE = 16.0;
	public static final float HOLE_DAMAGE = 3f;
	public static final int HOLE_CUT_EVERY = 10;
	public static final double HOLE_SPEED = 0.16;
	public static final int MAX_HOLES = 4;
	public static final int HUNT_TICKS = 60;
	public static final int HUNT_COOLDOWN = 100;
	public static final float HUNT_COST = 8f;

	public static final double TRAVEL_RANGE = 14.0;
	public static final int TRAVEL_COOLDOWN = 160;
	public static final float TRAVEL_COST = 15f;
	public static final float WORMHOLE_DAMAGE = 14f;
	public static final double WORMHOLE_RANGE = 32.0;
	public static final int WORMHOLE_COOLDOWN = 100;
	public static final float WORMHOLE_COST = 14f;

	public static final float INFINITE_DAMAGE = 5f;
	public static final int INFINITE_EVERY = 10;
	public static final int INFINITE_TICKS = 200;
	public static final int INFINITE_COOLDOWN = 40 * 20;
	public static final float INFINITE_COST = 30f;

	public static final int HORSE_COOLDOWN = 200;
	/** Herbal Tea (Shift+V): two seconds to pull the cup out and drink it, then what it gives. */
	public static final int TEA_COOLDOWN = 400;
	public static final float TEA_COST = 20f;
	public static final int TEA_DRINK = 40;
	public static final int TEA_FREE_NAILS = 40;
	public static final int TEA_REGEN = 140;
	public static final int TEA_REGEN_AMPLIFIER = 2;

	// ---------------------------------------------------------------- the crippled body
	public static final int LEAP_COOLDOWN = 50;
	public static final float LEAP_COST = 6f;
	public static final double LEAP_FORWARD = 0.8;
	public static final double LEAP_UP = 0.5;
	/** Crawl: x0.4 of walking (about 1.7 blocks a second). */
	public static final double CRAWL_SPEED = -0.6;
	/** Run (sprint-crawl): on top of the sprint's own +30%, about 3 blocks a second. */
	public static final double RUN_BONUS = 0.35;
	public static final double HORSE_BONUS = 0.5;
	public static final double HOP_PUSH = 0.18;
	public static final double HOP_PUSH_RUN = 0.26;

	private static final ResourceLocation CRAWL_ID = ProjectHeroMod.id("tusk_crawl");
	private static final ResourceLocation RUN_ID = ProjectHeroMod.id("tusk_run");
	private static final ResourceLocation HORSE_ID = ProjectHeroMod.id("tusk_horse_speed");

	/** A creature caught in the Golden Spin (Act 4): who did it, until when, the next cut. */
	private record Spin(UUID owner, ResourceKey<Level> dim, long until, long next) {
	}

	private static final Map<UUID, Spin> INFINITE = new ConcurrentHashMap<>();
	/** The horse each Tusk user is riding (its speed bonus comes off when he gets down). */
	private static final Map<UUID, UUID> RIDDEN = new ConcurrentHashMap<>();

	private Tusk() {
	}

	static void clearSessionState() {
		INFINITE.clear();
		RIDDEN.clear();
	}

	static void forget(UUID id) {
		INFINITE.values().removeIf(s -> s.owner.equals(id));
		RIDDEN.remove(id);
	}

	// ---------------------------------------------------------------- client-safe reads

	/** Holds Tusk (the crippled body), client-safe. */
	public static boolean crippled(Player p) {
		return Boolean.TRUE.equals(p.getAttachedOrElse(ModAttachments.TUSK_CRIPPLED, false));
	}

	/** Game time the cup of tea is empty (0: not drinking). Synced to everyone, so every client draws the cup. */
	public static long teaUntil(Player p) {
		Long until = p.getAttachedOrElse(ModAttachments.TUSK_TEA_UNTIL, 0L);
		return until == null ? 0L : until;
	}

	/** Ticks into the drink (0..{@link #TEA_DRINK}), or -1 when not drinking. Client-safe. */
	public static float teaAge(Player p, float partial) {
		long until = teaUntil(p);
		if (until == 0L) {
			return -1f;
		}
		float age = p.level().getGameTime() - (until - TEA_DRINK) + partial;
		return age >= 0f && age <= TEA_DRINK ? age : -1f;
	}

	/** Shots use no nails right now (the two seconds after a cup of tea). */
	public static boolean freeNails(StandState s, long now) {
		return s.freeNailsUntil > now && s.freeNailsUntil - now <= TEA_FREE_NAILS;
	}

	/** On foot: the crawl pose and the slow speeds. Client-safe (the pose mixin runs on both sides). */
	public static boolean crawls(Player p) {
		return crippled(p) && !p.isPassenger() && !p.isSpectator() && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater()
				&& !p.isSleeping() && p.isAlive();
	}

	/** The highest Act unlocked at {@code xp}. */
	public static int unlocked(int xp) {
		return xp >= ACT4_XP ? 4 : xp >= ACT3_XP ? 3 : xp >= ACT2_XP ? 2 : 1;
	}

	/** XP needed for Act {@code act} (0 for Act 1). */
	public static int xpFor(int act) {
		return switch (act) {
			case 2 -> ACT2_XP;
			case 3 -> ACT3_XP;
			case 4 -> ACT4_XP;
			default -> 0;
		};
	}

	/** Which Act a move belongs to (0: any). */
	public static int actOf(String moveId) {
		return switch (moveId) {
			case StandMove.NAIL_SHOT, StandMove.NAIL_VOLLEY -> 1;
			case StandMove.GOLDEN_RECTANGLE, StandMove.HOLE_HUNT -> 2;
			case StandMove.WORMHOLE_TRAVEL, StandMove.WORMHOLE_SHOT -> 3;
			case StandMove.INFINITE_ROTATION -> 4;
			default -> 0;
		};
	}

	/** The stat card per Act (Power, Speed, Range, Stamina, Precision, Potential). */
	public static String[] stats(int act) {
		return switch (act) {
			case 2 -> new String[] { "D", "D", "D", "C", "C", "A" };
			case 3 -> new String[] { "D", "D", "D", "D", "C", "A" };
			case 4 -> new String[] { "A", "B", "C", "A", "B", "E" };
			default -> StandType.TUSK.stats();
		};
	}

	// ---------------------------------------------------------------- keys

	static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed, boolean shift) {
		if (!pressed || teaUntil(p) != 0L) {
			return; // both hands are busy with the cup
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					volley(p);
				} else {
					nailShot(p);
				}
			}
			case SLOT_2 -> {
				if (shift) {
					holeHunt(p);
				} else {
					goldenRectangle(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					wormholeTravel(p);
				} else {
					leap(p);
				}
			}
			case SLOT_4 -> {
				if (!shift) {
					wormholeShot(p);
				}
			}
			// C, not Shift+Z: on horseback Shift dismounts, and Act 4 only works on horseback
			case SLOT_6 -> infiniteRotation(p);
			case SLOT_5 -> {
				if (shift) {
					herbalTea(p);
				} else {
					slowDancer(p);
				}
			}
			case SLOT_8 -> {
				if (!shift) {
					Stands.togglePose(p);
				}
			}
			default -> {
			}
		}
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static boolean cooling(ServerPlayer p, String id) {
		if (Stands.ready(p, id)) {
			return false;
		}
		Stands.say(p, "message.projecthero.stand.cooldown", ChatFormatting.GRAY, (Stands.cooldownRemaining(p, id) + 19) / 20);
		return true;
	}

	/**
	 * A move's shared start: its Act unlocked (Act 4 only on horseback), enough nails, then the Stand engine's cooldown / Stamina
	 * check. Tusk switches to the move's Act. False (with a message) if it can't start.
	 */
	public static boolean start(ServerPlayer p, String moveId, float cost, int nails) {
		StandState s = Stands.state(p);
		int act = actOf(moveId);
		if (act > 0 && unlocked(s.tuskXp) < act) {
			Stands.say(p, "message.projecthero.tusk.locked", ChatFormatting.GRAY, act, xpFor(act) - s.tuskXp);
			return false;
		}
		if (act == 4 && !(p.getVehicle() instanceof AbstractHorse)) {
			Stands.say(p, "message.projecthero.tusk.need_horse", ChatFormatting.GOLD);
			return false;
		}
		if (freeNails(s, p.level().getGameTime())) {
			nails = 0; // fresh from the tea
		}
		if (s.nails < nails) {
			Stands.say(p, "message.projecthero.tusk.no_nails", ChatFormatting.GRAY);
			return false;
		}
		if (!StarPlatinum.begin(p, moveId, cost)) {
			return false;
		}
		StandState n = Stands.state(p).copy();
		long now = p.level().getGameTime();
		if (n.nails >= NAILS && nails > 0) {
			n.nailAt = now + NAIL_REGROW; // the regrow clock starts with the first nail gone
		}
		n.nails -= nails;
		if (act > 0 && n.tuskAct != act) {
			n.tuskAct = act;
			Stands.vfx(level(p), StandFxPayload.AURA, p.position(), new Vec3(0, 1, 0), 0.6f + 0.15f * act);
			Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_ACT, 0.8f, 0.8f + 0.15f * act);
			p.displayClientMessage(Component.translatable("message.projecthero.tusk.act", act).withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
		Stands.save(p, n);
		return true;
	}

	private static void finish(ServerPlayer p, String moveId, int cooldown, int anim) {
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(moveId, now + cooldown);
		n.animId = anim;
		n.animStart = now;
		Stands.save(p, n);
	}

	/** Tusk XP: {@code amount} more; an Act unlocking says so. */
	public static void gainXp(ServerPlayer p, int amount) {
		StandState s = Stands.state(p);
		if (amount <= 0 || !StandType.TUSK.id().equals(s.standId)) {
			return;
		}
		int before = unlocked(s.tuskXp);
		StandState n = s.copy();
		n.tuskXp = Math.min(1_000_000, s.tuskXp + amount);
		Stands.save(p, n);
		int after = unlocked(n.tuskXp);
		if (after > before) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.translatable("message.projecthero.tusk.unlocked_title", after).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.translatable("message.projecthero.tusk.unlocked_" + after).withStyle(ChatFormatting.GOLD)));
			p.displayClientMessage(Component.translatable("message.projecthero.tusk.unlocked", after).withStyle(ChatFormatting.LIGHT_PURPLE), false);
			Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_ACT, 1.0f, 1.0f);
			Stands.vfx(level(p), StandFxPayload.WORLD, p.position(), Vec3.ZERO, 1f);
		}
	}

	/** A Tusk hit that landed: XP = the damage (at least 1), +10 if it killed. */
	static void hitXp(ServerPlayer p, LivingEntity target, float damage) {
		gainXp(p, Math.max(1, Math.round(damage)) + (target.isAlive() ? 0 : KILL_XP));
	}

	// ---------------------------------------------------------------- Act 1

	static TuskNailEntity fire(ServerPlayer p, Vec3 from, Vec3 velocity, int kind, float damage) {
		TuskNailEntity nail = new TuskNailEntity(StandEntities.TUSK_NAIL, level(p));
		nail.setOwner(p);
		nail.setKind(kind);
		nail.damage = damage;
		nail.moveTo(from.x, from.y, from.z, p.getYRot(), p.getXRot());
		nail.setDeltaMovement(velocity);
		level(p).addFreshEntity(nail);
		return nail;
	}

	/** Where the nails leave from: Johnny's fingertip (low -- he is crawling). */
	static Vec3 muzzle(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(look.scale(0.6)).add(StarPlatinum.rightOf(StarPlatinum.forward(p)).scale(0.2)).subtract(0, 0.1, 0);
	}

	public static void nailShot(ServerPlayer p) {
		if (!start(p, StandMove.NAIL_SHOT, 0f, 1)) {
			return;
		}
		fire(p, muzzle(p), p.getLookAngle().scale(NAIL_SPEED), 1, NAIL_DAMAGE);
		finish(p, StandMove.NAIL_SHOT, NAIL_COOLDOWN, StandState.ANIM_FLICK);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), StandSounds.TUSK_NAIL, SoundSource.PLAYERS, 0.7f, 1.2f);
	}

	/** Shift+R: up to five nails at once (as many as you have), a tight fan. */
	public static void volley(ServerPlayer p) {
		StandState st = Stands.state(p);
		int n = freeNails(st, p.level().getGameTime()) ? VOLLEY_MAX : Math.min(VOLLEY_MAX, st.nails);
		if (n <= 0) {
			Stands.say(p, "message.projecthero.tusk.no_nails", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.NAIL_VOLLEY, VOLLEY_COST, n)) {
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 from = muzzle(p);
		for (int i = 0; i < n; i++) {
			float yaw = (i - (n - 1) / 2f) * 4f;
			fire(p, from, look.yRot(yaw * Mth.DEG_TO_RAD).scale(NAIL_SPEED), 1, VOLLEY_DAMAGE);
		}
		finish(p, StandMove.NAIL_VOLLEY, VOLLEY_COOLDOWN, StandState.ANIM_FLICK);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), StandSounds.TUSK_NAIL, SoundSource.PLAYERS, 0.9f, 0.9f);
	}

	// ---------------------------------------------------------------- Act 2

	/** G: the Golden Rectangle nail -- where it strikes, a hole opens and chases. */
	public static void goldenRectangle(ServerPlayer p) {
		if (!start(p, StandMove.GOLDEN_RECTANGLE, GOLDEN_COST, 1)) {
			return;
		}
		fire(p, muzzle(p), p.getLookAngle().scale(NAIL_SPEED * 1.1), 2, GOLDEN_DAMAGE);
		finish(p, StandMove.GOLDEN_RECTANGLE, GOLDEN_COOLDOWN, StandState.ANIM_FLICK);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), StandSounds.TUSK_GOLDEN, SoundSource.PLAYERS, 0.8f, 1.0f);
	}

	/** Shift+G: every hole of yours turns on the creature you aim at (else the nearest to each), twice as fast, for 3 s. */
	public static void holeHunt(ServerPlayer p) {
		List<SpinHoleEntity> holes = holes(p);
		if (holes.isEmpty()) {
			Stands.say(p, "message.projecthero.tusk.no_holes", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.HOLE_HUNT, HUNT_COST, 0)) {
			return;
		}
		LivingEntity t = StarPlatinum.aimed(p, HOLE_RANGE * 2);
		long now = p.level().getGameTime();
		for (SpinHoleEntity h : holes) {
			h.huntTarget = t != null ? t.getId() : -1;
			h.huntUntil = now + HUNT_TICKS;
			Stands.vfx(level(p), StandFxPayload.IMPACT, h.position().add(0, 0.2, 0), new Vec3(0, 1, 0), 0.6f);
		}
		finish(p, StandMove.HOLE_HUNT, HUNT_COOLDOWN, StandState.ANIM_NONE);
		Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_HOLE, 0.8f, 1.3f);
	}

	public static List<SpinHoleEntity> holes(ServerPlayer p) {
		return level(p).getEntitiesOfClass(SpinHoleEntity.class, p.getBoundingBox().inflate(64), h -> p.getUUID().equals(h.owner) && h.isAlive());
	}

	public static void openHole(ServerPlayer p, Vec3 at) {
		List<SpinHoleEntity> mine = new ArrayList<>(holes(p));
		mine.sort(Comparator.comparingInt(h -> -h.tickCount));
		while (mine.size() >= MAX_HOLES) {
			mine.remove(0).discard();
		}
		SpinHoleEntity h = new SpinHoleEntity(StandEntities.SPIN_HOLE, level(p));
		h.owner = p.getUUID();
		h.moveTo(at.x, at.y, at.z, 0f, 0f);
		h.nextCut = p.level().getGameTime() + 4;
		level(p).addFreshEntity(h);
		Stands.vfx(level(p), StandFxPayload.WORMHOLE, at.add(0, 0.05, 0), new Vec3(0, 1, 0), 0.7f);
		Stands.sound(level(p), at, StandSounds.TUSK_HOLE, 0.7f, 1.0f);
	}

	/** One server tick of a hole: crawl after its prey and cut what it reaches. */
	public static void tickHole(ServerPlayer p, SpinHoleEntity h) {
		ServerLevel level = level(p);
		long now = level.getGameTime();
		LivingEntity prey = null;
		boolean hunting = now < h.huntUntil;
		if (hunting && h.huntTarget >= 0 && level.getEntity(h.huntTarget) instanceof LivingEntity le && le.isAlive()) {
			prey = le;
		}
		if (prey == null) {
			double reach = hunting ? HOLE_RANGE * 2 : HOLE_RANGE;
			double best = reach * reach;
			for (Entity e : level.getEntities(h, h.getBoundingBox().inflate(reach))) {
				if (e != p && StandCombat.isTarget(p, e) && com.projecthero.mod.combat.HeroTargets.isHostile(p, e)) {
					double d = e.distanceToSqr(h);
					if (d < best) {
						best = d;
						prey = (LivingEntity) e;
					}
				}
			}
		}
		if (prey != null) {
			Vec3 to = prey.position().subtract(h.position());
			double speed = HOLE_SPEED * (hunting ? 2.0 : 1.0);
			Vec3 step = to.lengthSqr() > speed * speed ? to.normalize().scale(speed) : to;
			h.setPos(h.getX() + step.x, h.getY() + step.y, h.getZ() + step.z);
			if (to.horizontalDistanceSqr() < 0.8 * 0.8 && Math.abs(to.y) < 1.2 && now >= h.nextCut) {
				h.nextCut = now + HOLE_CUT_EVERY;
				if (StandCombat.hit(p, prey, HOLE_DAMAGE, Vec3.ZERO)) {
					hitXp(p, prey, HOLE_DAMAGE);
				}
			}
		}
		if (h.tickCount % 3 == 0) {
			Stands.particles(level, ParticleTypes.WAX_ON, h.getX(), h.getY() + 0.1, h.getZ(), 2, 0.2, 0.02, 0.2, 0.0);
		}
	}

	// ---------------------------------------------------------------- Act 3

	/** Shift+X: Tusk shoots Johnny into his own wormhole -- up to 14 blocks along the look, through walls. */
	public static void wormholeTravel(ServerPlayer p) {
		Vec3 from = p.position();
		Vec3 look = p.getLookAngle();
		Vec3 to = null;
		for (double d = TRAVEL_RANGE; d >= 2.0; d -= 0.5) {
			Vec3 c = from.add(look.scale(d));
			if (p.level().noCollision(p, p.getBoundingBox().move(c.subtract(from)))) {
				to = c;
				break;
			}
		}
		if (to == null) {
			Stands.say(p, "message.projecthero.tusk.no_room", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.WORMHOLE_TRAVEL, TRAVEL_COST, 1)) {
			return;
		}
		ServerLevel level = level(p);
		Stands.vfx(level, StandFxPayload.WORMHOLE, from.add(0, 0.4, 0), look, 1.2f);
		if (p.isPassenger()) {
			p.stopRiding();
		}
		p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
		p.fallDistance = 0f;
		Stands.vfx(level, StandFxPayload.WORMHOLE, to.add(0, 0.4, 0), look, 1.2f);
		finish(p, StandMove.WORMHOLE_TRAVEL, TRAVEL_COOLDOWN, StandState.ANIM_NONE);
		Stands.sound(level, to.add(0, 0.5, 0), StandSounds.TUSK_WORMHOLE, 0.9f, 1.0f);
	}

	/** Z: a nail into a wormhole -- it comes out beside the creature you look toward (32 blocks, walls don't matter). */
	public static void wormholeShot(ServerPlayer p) {
		LivingEntity t = throughWalls(p, WORMHOLE_RANGE);
		if (t == null) {
			Stands.say(p, "message.projecthero.stand.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.WORMHOLE_SHOT, WORMHOLE_COST, 1)) {
			return;
		}
		ServerLevel level = level(p);
		Vec3 c = t.getBoundingBox().getCenter();
		Vec3 back = p.getEyePosition().subtract(c);
		back = back.lengthSqr() < 1.0e-4 ? new Vec3(0, 1, 0) : back.normalize();
		Vec3 exit = null;
		for (Vec3 dir : new Vec3[] { back, new Vec3(0, 1, 0), back.scale(-1), new Vec3(back.z, 0, -back.x) }) {
			Vec3 e = c.add(dir.scale(t.getBbWidth() * 0.5 + 1.3));
			if (level.noCollision(new AABB(e, e).inflate(0.1))) {
				exit = e;
				break;
			}
		}
		if (exit == null) {
			exit = c.add(0, t.getBbHeight() * 0.5 + 0.4, 0);
		}
		Stands.vfx(level, StandFxPayload.WORMHOLE, muzzle(p), p.getLookAngle(), 0.6f);
		Stands.vfx(level, StandFxPayload.WORMHOLE, exit, c.subtract(exit), 0.6f);
		fire(p, exit, c.subtract(exit).normalize().scale(1.4), 3, WORMHOLE_DAMAGE);
		finish(p, StandMove.WORMHOLE_SHOT, WORMHOLE_COOLDOWN, StandState.ANIM_FLICK);
		Stands.sound(level, exit, StandSounds.TUSK_WORMHOLE, 0.8f, 1.4f);
		level.playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), StandSounds.TUSK_NAIL, SoundSource.PLAYERS, 0.7f, 0.8f);
	}

	/** The nearest target in a narrow cone along the look, walls ignored. */
	static LivingEntity throughWalls(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(range))) {
			if (!StandCombat.isTarget(p, e)) {
				continue;
			}
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.length();
			if (d > range || d < 0.5) {
				continue;
			}
			double dot = to.scale(1 / d).dot(look);
			if (dot < 0.95) {
				continue;
			}
			double score = d * (2.0 - dot);
			if (score < bestScore) {
				bestScore = score;
				best = (LivingEntity) e;
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- Act 4

	/** Shift+Z (mounted): the Golden Spin nail -- what it hits keeps spinning, cut through armour, for 10 s. */
	public static void infiniteRotation(ServerPlayer p) {
		if (!start(p, StandMove.INFINITE_ROTATION, INFINITE_COST, 1)) {
			return;
		}
		fire(p, muzzle(p), p.getLookAngle().scale(NAIL_SPEED * 1.2), 4, NAIL_DAMAGE * 1.5f);
		finish(p, StandMove.INFINITE_ROTATION, INFINITE_COOLDOWN, StandState.ANIM_FLICK);
		Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_INFINITE, 1.0f, 1.0f);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), StandSounds.TUSK_GOLDEN, SoundSource.PLAYERS, 1.0f, 0.7f);
	}

	public static void startSpin(ServerPlayer p, LivingEntity target) {
		long now = p.level().getGameTime();
		INFINITE.put(target.getUUID(), new Spin(p.getUUID(), p.level().dimension(), now + INFINITE_TICKS, now + INFINITE_EVERY));
	}

	/** Is this creature caught in the infinite rotation? (tests) */
	public static boolean spinning(LivingEntity e) {
		return INFINITE.containsKey(e.getUUID());
	}

	private static void tickSpins(ServerPlayer p, long now) {
		if (INFINITE.isEmpty()) {
			return;
		}
		ServerLevel level = level(p);
		Iterator<Map.Entry<UUID, Spin>> it = INFINITE.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Spin> en = it.next();
			Spin s = en.getValue();
			if (!s.owner.equals(p.getUUID())) {
				continue;
			}
			Entity e = s.dim == level.dimension() ? level.getEntity(en.getKey()) : null;
			if (!(e instanceof LivingEntity le) || !le.isAlive() || now >= s.until) {
				it.remove();
				continue;
			}
			le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, false, true));
			if (now % 2 == 0) {
				double a = now * 0.7;
				Vec3 c = le.position().add(0, le.getBbHeight() * 0.5, 0);
				level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * 0.6, c.y + Math.sin(a * 0.5) * 0.4, c.z + Math.sin(a) * 0.6, 1, 0, 0, 0, 0);
			}
			if (now >= s.next) {
				en.setValue(new Spin(s.owner, s.dim, s.until, now + INFINITE_EVERY));
				float dmg = StandCombat.isBoss(le) ? Math.min(INFINITE_DAMAGE, le.getMaxHealth() * StandConfig.BOSS_MAX_FRACTION_PER_HIT) : INFINITE_DAMAGE;
				le.invulnerableTime = 0;
				// through armour: the spin is not a blow
				if (le.hurt(level.damageSources().indirectMagic(p, p), dmg)) {
					hitXp(p, le, dmg);
				}
			}
		}
	}

	// ---------------------------------------------------------------- nails landing

	/** A nail hit a creature (from {@link TuskNailEntity}). */
	public static void nailHit(ServerPlayer p, TuskNailEntity nail, LivingEntity target) {
		Vec3 v = nail.getDeltaMovement();
		Vec3 knock = v.lengthSqr() < 1.0e-4 ? Vec3.ZERO : v.normalize().scale(0.12);
		if (!StandCombat.hit(p, target, nail.damage, knock)) {
			return;
		}
		switch (nail.kind()) {
			case 2 -> openHole(p, target.position());
			case 4 -> {
				if (target.isAlive()) {
					startSpin(p, target);
				}
			}
			default -> {
			}
		}
		hitXp(p, target, nail.damage);
	}

	/** A nail hit a block: a Golden Rectangle nail leaves its hole there. */
	public static void nailHitBlock(ServerPlayer p, TuskNailEntity nail, BlockHitResult hit) {
		if (nail.kind() == 2) {
			Vec3 at = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.05));
			openHole(p, at);
		}
	}

	// ---------------------------------------------------------------- X: Leap

	public static void leap(ServerPlayer p) {
		if (p.isPassenger() || cooling(p, StandMove.TUSK_LEAP) || !Stands.spendStamina(p, LEAP_COST)) {
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p) : flat.normalize();
		p.setDeltaMovement(flat.scale(LEAP_FORWARD).add(0, LEAP_UP, 0));
		p.hurtMarked = true;
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(StandMove.TUSK_LEAP, now + LEAP_COOLDOWN);
		n.tuskLeapAt = now;
		Stands.save(p, n);
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), StandSounds.TUSK_LEAP, SoundSource.PLAYERS, 0.6f, 1.0f);
	}

	// ---------------------------------------------------------------- V: Slow Dancer, Shift+V: Herbal Tea

	/** V: whistle for Slow Dancer -- your horse comes to you (a new one if it's gone). */
	public static void slowDancer(ServerPlayer p) {
		if (p.getVehicle() instanceof AbstractHorse || cooling(p, StandMove.SLOW_DANCER)) {
			return;
		}
		ServerLevel level = level(p);
		StandState s = Stands.state(p);
		AbstractHorse horse = null;
		if (!s.horse.isEmpty()) {
			try {
				if (level.getEntity(UUID.fromString(s.horse)) instanceof AbstractHorse h && h.isAlive()) {
					horse = h;
				}
			} catch (IllegalArgumentException ignored) {
				// a bad id: a new horse
			}
		}
		Vec3 spot = p.position().add(StarPlatinum.forward(p).scale(-2.0));
		if (!level.noCollision(EntityType.HORSE.getDimensions().makeBoundingBox(spot))) {
			spot = p.position();
		}
		if (horse == null) {
			Horse h = EntityType.HORSE.create(level);
			if (h == null) {
				return;
			}
			h.setVariant(Variant.CHESTNUT);
			h.setTamed(true);
			h.setOwnerUUID(p.getUUID());
			h.equipSaddle(new ItemStack(Items.SADDLE), null);
			setBase(h, Attributes.MAX_HEALTH, 30.0);
			setBase(h, Attributes.MOVEMENT_SPEED, 0.3375);
			setBase(h, Attributes.JUMP_STRENGTH, 0.95);
			h.setHealth(h.getMaxHealth());
			h.setPersistenceRequired();
			h.setCustomName(Component.translatable("entity.projecthero.slow_dancer"));
			h.moveTo(spot.x, spot.y, spot.z, p.getYRot(), 0f);
			level.addFreshEntity(h);
			horse = h;
		} else {
			horse.teleportTo(spot.x, spot.y, spot.z);
		}
		level.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 0.5, spot.z, 12, 0.5, 0.4, 0.5, 0.02);
		StandState n = Stands.state(p).copy();
		n.horse = horse.getUUID().toString();
		n.abilityReadyAt.put(StandMove.SLOW_DANCER, level.getGameTime() + HORSE_COOLDOWN);
		Stands.save(p, n);
		level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.TUSK_WHISTLE, SoundSource.PLAYERS, 1.0f, 1.0f);
	}

	private static void setBase(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
		AttributeInstance i = e.getAttribute(a);
		if (i != null) {
			i.setBaseValue(v);
		}
	}

	/**
	 * Shift+V (user: "Herbal Tea"): he pulls out a cup of tea and drinks it. Two seconds with his hands full (no other Tusk moves;
	 * he can still crawl, ride and be hit), and only then {@link #finishTea}. Dying, changing dimension, logging out or losing the
	 * Stand first spills it: nothing is given, the Stamina is gone, but the cooldown is handed back ({@link #spillTea}).
	 */
	public static void herbalTea(ServerPlayer p) {
		if (teaUntil(p) != 0L || !StarPlatinum.begin(p, StandMove.HERBAL_TEA, TEA_COST)) {
			return;
		}
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(StandMove.HERBAL_TEA, now + TEA_COOLDOWN);
		Stands.save(p, n);
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, now + TEA_DRINK);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
	}

	private static void tickTea(ServerPlayer p, long now) {
		long until = teaUntil(p);
		if (until == 0L) {
			return;
		}
		long left = until - now;
		if (left <= 0L) {
			finishTea(p, now);
		} else if (left > TEA_DRINK) {
			spillTea(p); // a clock from another world
		} else if (left <= 24 && left % 6 == 0) {
			level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5f,
					0.95f + p.getRandom().nextFloat() * 0.15f);
		}
	}

	/** The cup is empty: ten nails, two seconds of free ones, Regeneration III for seven seconds. */
	private static void finishTea(ServerPlayer p, long now) {
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, 0L);
		StandState n = Stands.state(p).copy();
		n.nails = NAILS;
		n.freeNailsUntil = now + TEA_FREE_NAILS;
		Stands.save(p, n);
		p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, TEA_REGEN, TEA_REGEN_AMPLIFIER));
		Stands.vfx(level(p), StandFxPayload.AURA, p.position(), new Vec3(0, 1, 0), 0.5f);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.5f, 1.2f);
	}

	/** The drink was cut short: no benefit, but the tea can be brewed again at once. */
	static void spillTea(ServerPlayer p) {
		if (teaUntil(p) == 0L) {
			return;
		}
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, 0L);
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.remove(StandMove.HERBAL_TEA);
		Stands.save(p, n);
	}

	// ---------------------------------------------------------------- the body and the tick

	/** Sets (or clears) the crippled body: the synced flag and the speed modifiers. */
	static void body(ServerPlayer p, boolean tusk) {
		if (crippled(p) != tusk) {
			p.setAttached(ModAttachments.TUSK_CRIPPLED, tusk);
		}
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		boolean crawl = tusk && crawls(p);
		boolean run = crawl && p.isSprinting();
		toggle(speed, CRAWL_ID, crawl, CRAWL_SPEED);
		toggle(speed, RUN_ID, run, RUN_BONUS);
		// his horse: +50% while he rides it
		Entity v = p.getVehicle();
		UUID was = RIDDEN.get(p.getUUID());
		if (tusk && v instanceof AbstractHorse h) {
			if (was != null && !was.equals(h.getUUID())) {
				dropHorseBonus(p, was);
			}
			AttributeInstance hs = h.getAttribute(Attributes.MOVEMENT_SPEED);
			if (hs != null) {
				toggle(hs, HORSE_ID, true, HORSE_BONUS);
			}
			RIDDEN.put(p.getUUID(), h.getUUID());
		} else if (was != null) {
			dropHorseBonus(p, was);
			RIDDEN.remove(p.getUUID());
		}
	}

	private static void dropHorseBonus(ServerPlayer p, UUID horse) {
		if (level(p).getEntity(horse) instanceof LivingEntity h) {
			AttributeInstance hs = h.getAttribute(Attributes.MOVEMENT_SPEED);
			if (hs != null) {
				hs.removeModifier(HORSE_ID);
			}
		}
	}

	private static void toggle(AttributeInstance i, ResourceLocation id, boolean want, double amount) {
		boolean has = i.getModifier(id) != null;
		if (want && !has) {
			i.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (!want && has) {
			i.removeModifier(id);
		}
	}

	/** Revoke / swap: the body back to normal. */
	static void clear(ServerPlayer p) {
		spillTea(p);
		body(p, false);
		forget(p.getUUID());
	}

	static void tick(ServerPlayer p) {
		long now = p.level().getGameTime();
		body(p, true);
		tickTea(p, now);
		StandState s = Stands.state(p);
		if (s.tuskLeapAt != 0L) {
			if (now - s.tuskLeapAt < 60 && !p.onGround()) {
				p.fallDistance = 0f;
			} else if (now - s.tuskLeapAt >= 5 && p.onGround()) {
				StandState n = s.copy();
				n.tuskLeapAt = 0L;
				Stands.save(p, n);
				s = n;
			}
		}
		if (s.nails < NAILS && now >= s.nailAt) {
			StandState n = s.copy();
			n.nails = Math.min(NAILS, n.nails + 1);
			n.nailAt = now + NAIL_REGROW;
			Stands.save(p, n);
		}
		tickSpins(p, now);
	}
}
