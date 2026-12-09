package com.projecthero.mod.stand;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.rewind.WorldRewind;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 <b>Mandom</b> (Ringo Roadagain's Stand), {@code docs/MANDOM_DESIGN.md}. User: "Mandom rewinds everything in the world similar
 * to how viperions ability works, make him able to rewind 6 seconds with a 6 second cooldown".
 *
 * <p>While you hold Mandom the world keeps a rolling history: a {@link WorldRewind} checkpoint every {@link #CHECKPOINT_EVERY} ticks,
 * the ones older than {@link #HISTORY_TICKS} dropped. V turns the whole world back to the one {@link #REWIND_TICKS} old (or the oldest
 * there is): blocks, creatures (the dead come back), what was dropped or spawned since, the squad, and you. Only you remember -- your
 * own cooldowns, rounds and Stamina are not put back (unlike Second Chance), and other players outside your squad are never moved.
 * The history then starts again (so the next rewind is another 6 s back at most). The rest of the kit is Ringo's revolver.
 */
public final class Mandom {
	// ---------------------------------------------------------------- the rewind (the user's numbers)
	public static final int REWIND_TICKS = 6 * 20;
	public static final int REWIND_COOLDOWN = 6 * 20;
	public static final int CHECKPOINT_EVERY = 10;
	/** A little more than 6 s, so there is always one at least 6 s old once the history is full. */
	public static final int HISTORY_TICKS = REWIND_TICKS + 10;
	/** Creatures noted per checkpoint (nearest first). */
	public static final int MAX_MOBS = 1500;

	// ---------------------------------------------------------------- the revolver (my numbers)
	public static final int ROUNDS = 6;
	public static final double SHOT_RANGE = 48.0;
	public static final float SHOT_DAMAGE = 9f;
	public static final int SHOT_COOLDOWN = 8;
	public static final float FAN_DAMAGE = 6f;
	public static final int FAN_GAP = 3;
	public static final int FAN_COOLDOWN = 60;
	public static final int RELOAD_TICKS = 20;
	public static final int AUTO_RELOAD_TICKS = 40;
	public static final int RELOAD_COOLDOWN = 20;
	public static final double SIDESTEP_DISTANCE = 5.0;
	public static final int SIDESTEP_COOLDOWN = 50;
	public static final float SIDESTEP_COST = 8f;

	static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.62f, 0.91f, 0.95f), 1.4f);
	static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.8f), 1.1f);
	/** v0.18.2 (user: "mandom doesnt seem to affect other players, please fix that"): every player this close goes back too. */
	public static final double PLAYER_RANGE = 48.0;
	private static final WorldRewind.Options OPTIONS = new WorldRewind.Options(MAX_MOBS, false, false, PALE, PINK, PLAYER_RANGE);

	/** Each Mandom user's checkpoint keys, oldest first. */
	private static final Map<UUID, Deque<UUID>> HISTORY = new ConcurrentHashMap<>();

	private Mandom() {
	}

	static void clearSessionState() {
		HISTORY.clear(); // (WorldRewind.clear() drops the checkpoints themselves)
	}

	static void forget(UUID id) {
		Deque<UUID> h = HISTORY.remove(id);
		if (h != null) {
			h.forEach(WorldRewind::remove);
		}
	}

	/** How far back a rewind would go right now, in ticks (0 if there is no history). */
	public static int historyTicks(ServerPlayer p) {
		Deque<UUID> h = HISTORY.get(p.getUUID());
		WorldRewind.Checkpoint oldest = h == null || h.isEmpty() ? null : WorldRewind.get(h.peekFirst());
		return oldest == null ? 0 : (int) Math.min(REWIND_TICKS, p.level().getGameTime() - oldest.at);
	}

	static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed, boolean shift) {
		if (!pressed) {
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					fan(p);
				} else {
					shoot(p);
				}
			}
			case SLOT_3 -> sidestep(p);
			case SLOT_5 -> {
				if (shift) {
					reload(p);
				} else {
					rewind(p);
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

	private static boolean onCooldown(ServerPlayer p, String id) {
		if (Stands.ready(p, id)) {
			return false;
		}
		Stands.say(p, "message.projecthero.stand.cooldown", ChatFormatting.GRAY, (Stands.cooldownRemaining(p, id) + 19) / 20);
		return true;
	}

	// ---------------------------------------------------------------- V: the rewind

	/** V: the world six seconds back. False if there was nothing to rewind to (or it is cooling down). */
	public static boolean rewind(ServerPlayer p) {
		if (onCooldown(p, StandMove.MANDOM_REWIND) || TimeStop.frozen(p)) {
			return false;
		}
		Deque<UUID> h = HISTORY.get(p.getUUID());
		long now = p.level().getGameTime();
		WorldRewind.Checkpoint target = null;
		if (h != null) {
			// the newest one at least 6 s old, else the oldest there is
			for (UUID k : h) {
				WorldRewind.Checkpoint cp = WorldRewind.get(k);
				if (cp == null || cp.dim != p.level().dimension()) {
					continue;
				}
				if (target == null || now - cp.at >= REWIND_TICKS) {
					target = cp;
				}
				if (now - cp.at < REWIND_TICKS && target != null) {
					break;
				}
			}
		}
		if (target == null || now - target.at < CHECKPOINT_EVERY) {
			Stands.say(p, "message.projecthero.mandom.no_history", ChatFormatting.GRAY);
			return false;
		}
		if (!Stands.summoned(p)) {
			Stands.summon(p);
		}
		Stands.breakPose(p);
		ServerLevel level = level(p);
		Vec3 from = p.position();
		int secs = (int) Math.round((now - target.at) / 20.0);
		// your own state is yours: the rounds, cooldowns and Stamina you have now stay (only you remember)
		StandState keep = Stands.state(p).copy();
		WorldRewind.restore(p, target, null);
		forget(p.getUUID());
		keep.abilityReadyAt.put(StandMove.MANDOM_REWIND, now + REWIND_COOLDOWN);
		keep.animId = StandState.ANIM_THE_WORLD;
		keep.animStart = now;
		Stands.save(p, keep);
		Vec3 to = p.position();
		Stands.vfx(level, StandFxPayload.CLOCK, from, Vec3.ZERO, 1f);
		Stands.vfx(level, StandFxPayload.CLOCK, to, Vec3.ZERO, 1f);
		WorldRewind.clockRipple(level, to, 2.0, PALE, PINK);
		rewindSound(p, from, target);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.mandom.rewound", secs)
				.withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	/**
	 * v0.18.2 (user: "have this sound effect play whenever a mandom player rewinds time"): once, for the user, the squadmates moved
	 * back with them and everyone near either end (Stand user or not: the world just changed round them too). It is tied to each
	 * listener, so being thrown back across the map never leaves it behind.
	 */
	private static void rewindSound(ServerPlayer p, Vec3 from, WorldRewind.Checkpoint cp) {
		var holder = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(StandSounds.MANDOM_REWIND);
		long seed = p.getRandom().nextLong();
		for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
			boolean with = o == p || cp.moves(o.getUUID());
			double away = o.level() != p.level() ? Double.MAX_VALUE : Math.sqrt(Math.min(o.distanceToSqr(p), o.distanceToSqr(from)));
			float volume = with ? 1f : rewindVolume(away);
			if (volume > 0f) {
				o.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundEntityPacket(holder, SoundSource.PLAYERS, o, volume, 1f, seed));
			}
		}
	}

	/** How loud someone {@code away} blocks from the rewind hears it: full within 8 blocks, nothing past 48. */
	public static float rewindVolume(double away) {
		return (float) net.minecraft.util.Mth.clamp(1.0 - (away - 8.0) / (StandConfig.FX_RANGE - 8.0), 0.0, 1.0);
	}

	// ---------------------------------------------------------------- R: the revolver

	public static void shoot(ServerPlayer p) {
		if (onCooldown(p, StandMove.REVOLVER_SHOT) || !loaded(p)) {
			return;
		}
		fire(p, SHOT_DAMAGE);
		StandState n = Stands.state(p).copy();
		n.rounds = Math.max(0, n.rounds - 1);
		n.abilityReadyAt.put(StandMove.REVOLVER_SHOT, p.level().getGameTime() + SHOT_COOLDOWN);
		if (n.rounds == 0) {
			n.reloadUntil = p.level().getGameTime() + AUTO_RELOAD_TICKS;
		}
		Stands.save(p, n);
	}

	/** Shift+R: every round left, one every 3 ticks. */
	public static void fan(ServerPlayer p) {
		if (onCooldown(p, StandMove.FAN_THE_HAMMER) || !loaded(p)) {
			return;
		}
		StandState n = Stands.state(p).copy();
		long now = p.level().getGameTime();
		n.fanLeft = n.rounds;
		n.fanAt = now;
		n.abilityReadyAt.put(StandMove.FAN_THE_HAMMER, now + FAN_COOLDOWN);
		Stands.save(p, n);
	}

	/** Shift+V: a full cylinder in a second. */
	public static void reload(ServerPlayer p) {
		StandState s = Stands.state(p);
		if (s.rounds >= ROUNDS || s.reloadUntil > p.level().getGameTime() || onCooldown(p, StandMove.RELOAD)) {
			return;
		}
		StandState n = s.copy();
		long now = p.level().getGameTime();
		n.reloadUntil = now + RELOAD_TICKS;
		n.fanLeft = 0;
		n.abilityReadyAt.put(StandMove.RELOAD, now + RELOAD_COOLDOWN);
		Stands.save(p, n);
		level(p).playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.MANDOM_RELOAD, SoundSource.PLAYERS, 0.7f, 1.0f);
	}

	private static boolean loaded(ServerPlayer p) {
		StandState s = Stands.state(p);
		if (s.reloadUntil > p.level().getGameTime()) {
			return false;
		}
		if (s.rounds <= 0) {
			level(p).playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.MANDOM_CLICK, SoundSource.PLAYERS, 0.6f, 1.4f);
			return false;
		}
		return true;
	}

	/** One shot along the look: the first creature in the way (else the wall gets a spark). A real gun: everyone hears and sees it. */
	static void fire(ServerPlayer p, float damage) {
		ServerLevel level = level(p);
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity t = StarPlatinum.aimed(p, SHOT_RANGE);
		Vec3 end;
		if (t != null) {
			end = t.getBoundingBox().getCenter();
			StandCombat.hit(p, t, damage, look.scale(0.2));
		} else {
			BlockHitResult bh = level.clip(new ClipContext(eye, eye.add(look.scale(SHOT_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			end = bh.getLocation();
			if (bh.getType() != HitResult.Type.MISS) {
				level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.15);
			}
		}
		Vec3 muzzle = eye.add(look.scale(0.7)).add(StarPlatinum.rightOf(StarPlatinum.forward(p)).scale(0.3)).subtract(0, 0.2, 0);
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.02, 0.02, 0.02, 0.01);
		level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		int steps = (int) Math.min(40, muzzle.distanceTo(end) * 2);
		for (int i = 1; i < steps; i++) {
			Vec3 at = muzzle.lerp(end, i / (double) steps);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.MANDOM_SHOT, SoundSource.PLAYERS, 1.0f, 1.0f);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
	}

	// ---------------------------------------------------------------- X: sidestep

	public static void sidestep(ServerPlayer p) {
		if (!StarPlatinum.begin(p, StandMove.SIDESTEP, SIDESTEP_COST)) {
			return;
		}
		Vec3 fwd = StarPlatinum.forward(p);
		Vec3 right = StarPlatinum.rightOf(fwd);
		float strafe = p.xxa; // server copy of the strafe input (A = +, D = -)
		Vec3 dir = strafe > 0.1f ? right.scale(-1) : strafe < -0.1f ? right : p.zza < -0.1f ? fwd.scale(-1) : right;
		p.setDeltaMovement(dir.scale(SIDESTEP_DISTANCE * 0.32).add(0, 0.18, 0));
		p.hurtMarked = true;
		p.fallDistance = 0f;
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(StandMove.SIDESTEP, p.level().getGameTime() + SIDESTEP_COOLDOWN);
		Stands.save(p, n);
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.4f, 1.6f);
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p) {
		long now = p.level().getGameTime();
		StandState s = Stands.state(p);
		if (s.reloadUntil != 0L && now >= s.reloadUntil) {
			StandState n = s.copy();
			n.reloadUntil = 0L;
			n.rounds = ROUNDS;
			Stands.save(p, n);
			s = n;
		}
		if (s.fanLeft > 0 && now >= s.fanAt && !TimeStop.frozen(p)) {
			if (s.rounds > 0 && s.reloadUntil == 0L) {
				fire(p, FAN_DAMAGE);
			}
			StandState n = s.copy();
			n.rounds = Math.max(0, n.rounds - 1);
			n.fanLeft = n.rounds == 0 ? 0 : n.fanLeft - 1;
			n.fanAt = now + FAN_GAP;
			if (n.rounds == 0) {
				n.reloadUntil = now + AUTO_RELOAD_TICKS;
			}
			Stands.save(p, n);
		}
		tickHistory(p, now);
	}

	/** The rolling history: a checkpoint every half second, the old ones dropped. */
	public static void tickHistory(ServerPlayer p, long now) {
		Deque<UUID> h = HISTORY.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
		while (!h.isEmpty()) {
			WorldRewind.Checkpoint cp = WorldRewind.get(h.peekFirst());
			if (cp != null && now - cp.at <= HISTORY_TICKS && cp.dim == p.level().dimension()) {
				break;
			}
			WorldRewind.remove(h.pollFirst());
		}
		if (!p.isAlive() || p.isSpectator() || TimeStop.frozen(p)) {
			return;
		}
		WorldRewind.Checkpoint last = h.isEmpty() ? null : WorldRewind.get(h.peekLast());
		if (last == null || now - last.at >= CHECKPOINT_EVERY) {
			UUID key = UUID.randomUUID();
			WorldRewind.take(p, key, Long.MAX_VALUE, OPTIONS);
			h.addLast(key);
		}
	}
}
