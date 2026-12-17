package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hulk.HulkRampageAI;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.network.ApeControlPayload;
import com.projecthero.mod.saiyan.scene.SaiyanScenes;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user): the Great Ape's fight for control, its rampage, and the Power Ball.
 * <ul>
 *   <li><b>The fight</b> -- right after the change, then every {@link SaiyanConfig#SURGE_EVERY}, the beast's instinct surges. v0.18.7
 *       (user: not based on audio; picked Chain Break): {@link SaiyanConfig#CHAINS} chains on its wrists to break in
 *       {@link SaiyanConfig#SURGE_TICKS}. The client sends each A / D press ({@link #pull}); the server judges it: the other arm from
 *       the last pull adds {@link SaiyanConfig#CHAIN_PULL} strain, the same arm adds nothing, and a pull while the chain's lock glows
 *       red (after a {@link SaiyanConfig#LOCK_WARN}-tick warning, with {@link SaiyanConfig#LOCK_GRACE} ticks of lag allowed) snaps it
 *       back {@link SaiyanConfig#CHAIN_SNAP}. All chains broken = the Saiyan holds on; time up first = control lost. The ape stands
 *       while it fights itself (its client drops the movement keys).</li>
 *   <li><b>The rampage</b> -- lost control is lost until the ape's time is up, with no second try (user). The server drives the
 *       body like a rampaging Hulk (aims with {@link HulkRampageAI#aim}, walks with {@code launchSelf}) and uses the ape's own moves
 *       on the nearest living thing -- players and pets too, so everyone near is warned. The owner's camera stays on the ape.</li>
 *   <li><b>The Power Ball</b> -- the Great Ape on the form wheel opens a timing minigame on the client (3 hits); a win plays the
 *       Power Ball cutscene and the change ({@link #powerBall}), a loss costs {@link SaiyanConfig#POWER_BALL_COOLDOWN}. In Full Power
 *       with Golden open the cutscene goes on to Golden; on the 6th Golden change it goes on again to Super Saiyan 4.</li>
 *   <li><b>Golden charge</b> -- once a player has been Golden, a Great Ape holding Shift+V for {@link SaiyanConfig#APE_GOLD_CHARGE}
 *       turns Golden.</li>
 * </ul>
 * The per-player bookkeeping holds no worlds or entities (ids only) and is cleared with the rest of the Saiyan session state.
 */
public final class SaiyanApeControl {
	/** The minigame's lost-try cooldown, and the Shift+V Golden hold's ability id. */
	public static final String TRY = "power_ball", GOLD_CHARGE = "ape_gold";

	private static final class Fight {
		long nextSurge = Long.MIN_VALUE;
		long surgeAt = -1L;
		// v0.18.7 Chain Break
		int chain;
		float strain;
		int side = -1;
		long lastPull = -1000L; // never Long.MIN_VALUE: now - lastPull would overflow
		/** The lock's next warning starts at this tick, glows red at {@code warnAt + LOCK_WARN}, and calms at {@link #redEnd}. */
		long warnAt, redEnd;
		int lockShown = -1;
		boolean lost;
		int target = -1;
		long nextMove;
		long blastAt = -1L;
		long goldSince = -1L;
		long lastSync = -1000L;
		boolean dirty = true;
	}

	private static final Map<UUID, Fight> FIGHTS = new ConcurrentHashMap<>();

	private SaiyanApeControl() {
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(ApeControlPayload.TYPE, ApeControlPayload.CODEC);
	}

	static void clearSessionState() {
		FIGHTS.clear();
	}

	static void forget(UUID id) {
		FIGHTS.remove(id);
	}

	// ---------------------------------------------------------------- the counts (kept for good)

	private static void add(ServerPlayer p, String key) {
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(key, n.get(key) + 1L);
		Saiyan.save(p, n);
	}

	/** An ape began (the moon, the Power Ball): a Great Ape counts toward Golden. */
	static void began(ServerPlayer p, SaiyanForm to) {
		add(p, to == SaiyanForm.GOLDEN_GREAT_APE ? SaiyanForms.GOLD_N : SaiyanForms.APE_N);
		Fight f = new Fight();
		f.nextSurge = p.level().getGameTime() + com.projecthero.mod.saiyan.ape.ApeConfig.GROW_TICKS + SaiyanConfig.SURGE_FIRST;
		FIGHTS.put(p.getUUID(), f);
	}

	/** The ape is over (any way): the HUD clears. */
	static void ended(ServerPlayer p) {
		if (FIGHTS.remove(p.getUUID()) != null) {
			send(p, ApeControlPayload.off());
		}
	}

	/** A Great Ape's fur turns gold where it stands, and it counts as a Golden change. */
	public static boolean goldNow(ServerPlayer p) {
		SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
		if (ape == null || Saiyan.form(p) != SaiyanForm.GREAT_APE || !ape.isApe(p)) {
			return false;
		}
		ape.makeGolden(p);
		SaiyanForms.set(p, SaiyanForm.GOLDEN_GREAT_APE);
		add(p, SaiyanForms.GOLD_N);
		ServerLevel level = p.serverLevel();
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SaiyanSounds.TRANSFORM_BURST, SoundSource.PLAYERS, 2.0f, 0.7f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.0f, 0.55f);
		level.sendParticles(Saiyan.dust(0xFFD84A, 3.0f), p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 80, 1.5, p.getBbHeight() * 0.4, 1.5, 0.0);
		return true;
	}

	// ---------------------------------------------------------------- the fight for control

	/** Every tick while an ape (not during the Power Ball cutscene). */
	static void tick(ServerPlayer p) {
		if (Cinematics.playing(p)) {
			return;
		}
		long now = p.level().getGameTime();
		Fight f = FIGHTS.computeIfAbsent(p.getUUID(), k -> {
			Fight n = new Fight();
			n.nextSurge = now + SaiyanConfig.SURGE_FIRST; // a relog or an old save mid-ape
			return n;
		});
		if (f.lost) {
			rampage(p, f, now);
		} else if (f.surgeAt < 0L) {
			// v0.18.7 Vegeta path (user: "Vegeta controls it straight away, with no control minigame"): the Prince's beast never surges
			if (now >= f.nextSurge && !com.projecthero.mod.saiyan.ape.SaiyanApe.growing(p) && !SaiyanPath.vegeta(p)) {
				startSurge(p, f, now);
			}
		} else {
			if (now >= f.redEnd) {
				f.warnAt = now + calm(p);
				f.redEnd = f.warnAt + SaiyanConfig.LOCK_WARN + SaiyanConfig.LOCK_RED;
			}
			int lock = lock(f, now);
			if (lock != f.lockShown) {
				f.lockShown = lock;
				f.dirty = true;
			}
			if (now - f.surgeAt >= SaiyanConfig.SURGE_TICKS) {
				lose(p, f);
			}
		}
		tickGoldCharge(p, f, now);
		if (f.dirty || now - f.lastSync >= 5L) {
			sync(p, f, now);
		}
	}

	private static int calm(ServerPlayer p) {
		return SaiyanConfig.LOCK_CALM_MIN + p.getRandom().nextInt(SaiyanConfig.LOCK_CALM_MAX - SaiyanConfig.LOCK_CALM_MIN + 1);
	}

	/** 0 calm, 1 the warning, 2 red. */
	private static int lock(Fight f, long now) {
		long redAt = f.warnAt + SaiyanConfig.LOCK_WARN;
		return now < f.warnAt ? 0 : now < redAt ? 1 : now < f.redEnd ? 2 : 0;
	}

	private static int lockAge(Fight f, long now) {
		long redAt = f.warnAt + SaiyanConfig.LOCK_WARN;
		return (int) Math.max(0L, switch (lock(f, now)) {
			case 1 -> now - f.warnAt;
			case 2 -> now - redAt;
			default -> 0L; // the client only times the warning and the red
		});
	}

	private static void startSurge(ServerPlayer p, Fight f, long now) {
		f.surgeAt = now;
		f.chain = 0;
		f.strain = 0f;
		f.side = -1;
		f.lastPull = -1000L;
		f.warnAt = now + SaiyanConfig.LOCK_FIRST;
		f.redEnd = f.warnAt + SaiyanConfig.LOCK_WARN + SaiyanConfig.LOCK_RED;
		f.lockShown = 0;
		f.dirty = true;
		ServerLevel level = p.serverLevel();
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.2f, 0.5f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 2.0f, 0.5f);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.surge").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
	}

	/**
	 * v0.18.7 Chain Break: an A ({@code side} 0) or D (1) press in a surge. The other arm from the last pull strains the chain; the same
	 * arm does nothing; a pull while the lock glows red (past the lag grace) snaps it back and keeps the lock red a little longer.
	 * Presses closer than {@link SaiyanConfig#CHAIN_PRESS_GAP} ticks count once, so a burst of packets can't stack.
	 */
	public static void pull(ServerPlayer p, int side) {
		Fight f = FIGHTS.get(p.getUUID());
		long now = p.level().getGameTime();
		if (f == null || f.lost || f.surgeAt < 0L || now - f.lastPull < SaiyanConfig.CHAIN_PRESS_GAP) {
			return;
		}
		ServerLevel level = p.serverLevel();
		if (lock(f, now) == 2 && now - (f.warnAt + SaiyanConfig.LOCK_WARN) >= SaiyanConfig.LOCK_GRACE) {
			f.lastPull = now;
			f.strain = Math.max(0f, f.strain - SaiyanConfig.CHAIN_SNAP);
			f.redEnd = Math.max(f.redEnd, now + SaiyanConfig.LOCK_EXTEND);
			f.side = -1;
			f.dirty = true;
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.6f, 0.5f);
			return;
		}
		if (side == f.side) {
			return; // the same arm twice: the chain doesn't give
		}
		f.lastPull = now;
		f.side = side;
		f.strain += SaiyanConfig.CHAIN_PULL;
		f.dirty = true;
		if (f.strain >= 100f) {
			f.chain++;
			f.strain = 0f;
			f.side = -1;
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 2.5f, 0.5f);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.6f);
			level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHAIN)), p.getX(), p.getY() + p.getBbHeight() * 0.55, p.getZ(),
					24, p.getBbWidth() * 0.6, 0.4, p.getBbWidth() * 0.6, 0.15);
			if (f.chain >= SaiyanConfig.CHAINS) {
				holdOn(p, f, now);
			} else if (lock(f, now) == 0 && f.warnAt < now + 10L) {
				f.warnAt = now + 10L; // a breath after each chain before the lock can warn
				f.redEnd = f.warnAt + SaiyanConfig.LOCK_WARN + SaiyanConfig.LOCK_RED;
			}
		}
	}

	private static void holdOn(ServerPlayer p, Fight f, long now) {
		f.surgeAt = -1L;
		f.nextSurge = now + SaiyanConfig.SURGE_EVERY;
		f.dirty = true;
		ServerLevel level = p.serverLevel();
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 0.6f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), com.projecthero.mod.saiyan.ape.ApeSounds.CHEST, SoundSource.PLAYERS, 1.6f, 0.9f);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.held").withStyle(ChatFormatting.GOLD), true);
	}

	private static void lose(ServerPlayer p, Fight f) {
		f.surgeAt = -1L;
		f.lost = true;
		f.dirty = true;
		ServerLevel level = p.serverLevel();
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 3.0f, 0.4f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 0.6f);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.lost").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
		// user: allies get a warning
		for (ServerPlayer o : level.players()) {
			if (o != p && o.distanceTo(p) <= SaiyanConfig.APE_WARN_RANGE) {
				o.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.warn", p.getDisplayName()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
				o.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0f, 0.5f);
			}
		}
	}

	private static void sync(ServerPlayer p, Fight f, long now) {
		f.dirty = false;
		f.lastSync = now;
		boolean on = f.surgeAt >= 0L;
		send(p, new ApeControlPayload(true, on ? (int) (now - f.surgeAt) : -1, f.lost, f.lost ? f.target : -1, f.chain, f.strain, f.side,
				on ? lock(f, now) : 0, on ? lockAge(f, now) : 0));
	}

	private static void send(ServerPlayer p, ApeControlPayload payload) {
		if (ServerPlayNetworking.canSend(p, ApeControlPayload.TYPE)) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	/** The ape is fighting itself right now (it stands still). */
	public static boolean surging(Player p) {
		Fight f = FIGHTS.get(p.getUUID());
		return f != null && f.surgeAt >= 0L;
	}

	/** The beast has the body. */
	public static boolean lost(Player p) {
		Fight f = FIGHTS.get(p.getUUID());
		return f != null && f.lost;
	}

	/** Chains broken in the current (or last) surge. */
	public static int chains(Player p) {
		Fight f = FIGHTS.get(p.getUUID());
		return f == null ? 0 : f.chain;
	}

	/** The strain on the chain being pulled, 0..100. */
	public static float strain(Player p) {
		Fight f = FIGHTS.get(p.getUUID());
		return f == null ? 0f : f.strain;
	}

	/** The lock right now: 0 calm, 1 warning, 2 red (0 outside a surge). */
	public static int lock(Player p) {
		Fight f = FIGHTS.get(p.getUUID());
		return f == null || f.surgeAt < 0L ? 0 : lock(f, p.level().getGameTime());
	}

	/** Tests: the next surge now. */
	public static void surgeNow(ServerPlayer p) {
		Fight f = FIGHTS.computeIfAbsent(p.getUUID(), k -> new Fight());
		f.lost = false;
		startSurge(p, f, p.level().getGameTime());
	}

	/** Tests: the lock's next warning starts {@code inTicks} from now (it glows red {@link SaiyanConfig#LOCK_WARN} later). */
	public static void lockIn(ServerPlayer p, int inTicks) {
		Fight f = FIGHTS.get(p.getUUID());
		if (f != null && f.surgeAt >= 0L) {
			f.warnAt = p.level().getGameTime() + inTicks;
			f.redEnd = f.warnAt + SaiyanConfig.LOCK_WARN + SaiyanConfig.LOCK_RED;
			f.dirty = true;
		}
	}

	// ---------------------------------------------------------------- the rampage

	private static boolean fair(ServerPlayer p, LivingEntity e) {
		return e != p && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand) && !(e instanceof Player o && o.isCreative())
				&& e.distanceTo(p) <= SaiyanConfig.APE_RAMPAGE_RANGE;
	}

	private static LivingEntity nearest(ServerPlayer p) {
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		double r = SaiyanConfig.APE_RAMPAGE_RANGE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> fair(p, e))) {
			double d = e.distanceToSqr(p);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	private static void rampage(ServerPlayer p, Fight f, long now) {
		ServerLevel level = p.serverLevel();
		SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
		if (ape == null || com.projecthero.mod.saiyan.ape.SaiyanApe.growing(p)) {
			return;
		}
		LivingEntity t = f.target >= 0 && level.getEntity(f.target) instanceof LivingEntity l && fair(p, l) ? l : null;
		if (t == null || now % 20L == 0L) {
			t = nearest(p);
		}
		int id = t == null ? -1 : t.getId();
		if (id != f.target) {
			f.target = id;
			f.dirty = true;
		}
		if (now % 70L == 0L) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.0f, 0.5f);
		}
		if (f.blastAt >= 0L) {
			if (now - f.blastAt >= 36L) {
				ape.mouthBlastRelease(p);
				f.blastAt = -1L;
			} else if (t != null) {
				HulkRampageAI.aim(p, HulkRampageAI.aimPoint(t), true, 40f);
			}
			return;
		}
		if (t == null) {
			if (now >= f.nextMove && !ape.busy(p)) {
				ape.chestBeat(p);
				f.nextMove = now + 100L;
			}
			return;
		}
		HulkRampageAI.aim(p, HulkRampageAI.aimPoint(t), false, 30f);
		double d = p.distanceTo(t);
		boolean busy = ape.busy(p);
		if (!busy && now >= f.nextMove) {
			var rand = p.getRandom();
			if (d < 6.0) {
				if (rand.nextFloat() < 0.3f ? ape.groundPound(p) : ape.stomp(p)) {
					f.nextMove = now + 24L;
				}
			} else if (d > 12.0 && rand.nextFloat() < 0.35f && ape.mouthBlastStart(p)) {
				f.blastAt = now;
				f.nextMove = now + 90L;
			} else if (d > 16.0 && rand.nextFloat() < 0.3f && ape.leap(p)) {
				f.nextMove = now + 60L;
			} else {
				f.nextMove = now + 10L;
			}
		}
		if (!ape.busy(p) && d > 4.0) {
			Vec3 to = t.position().subtract(p.position());
			Vec3 dir = new Vec3(to.x, 0, to.z).normalize();
			double vy = p.onGround() && p.horizontalCollision ? 0.7 : p.getDeltaMovement().y;
			AbilityHelpers.launchSelf(p, new Vec3(dir.x * 0.32, vy, dir.z * 0.32));
		}
	}

	// ---------------------------------------------------------------- the Golden charge (Shift+V as a Great Ape)

	/** Shift+V pressed or let go as an ape. */
	public static void goldCharge(ServerPlayer p, boolean down) {
		Fight f = FIGHTS.get(p.getUUID());
		if (f == null) {
			return;
		}
		if (down && Saiyan.form(p) == SaiyanForm.GREAT_APE && SaiyanForms.clockOf(p, SaiyanForms.GOLD_N) > 0L && !f.lost) {
			f.goldSince = p.level().getGameTime();
		} else {
			if (!down && f.goldSince >= 0L) {
				p.displayClientMessage(Component.empty(), true);
			}
			f.goldSince = -1L;
		}
	}

	/** Whether a Great Ape could turn Golden with Shift+V (it has been Golden before). Client-safe. */
	public static boolean canGoldCharge(Player p) {
		return Saiyan.form(p) == SaiyanForm.GREAT_APE && SaiyanForms.clockOf(p, SaiyanForms.GOLD_N) > 0L;
	}

	private static void tickGoldCharge(ServerPlayer p, Fight f, long now) {
		if (f.goldSince < 0L) {
			return;
		}
		if (f.lost || Saiyan.form(p) != SaiyanForm.GREAT_APE) {
			f.goldSince = -1L;
			return;
		}
		long held = now - f.goldSince;
		if (held % 20L == 0L) {
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.gold_charge", held / 20L, SaiyanConfig.APE_GOLD_CHARGE / 20)
					.withStyle(ChatFormatting.GOLD), true);
			p.serverLevel().sendParticles(Saiyan.dust(0xFFD84A, 2.0f), p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 12, 1.2, p.getBbHeight() * 0.4, 1.2, 0.0);
		}
		if (held >= SaiyanConfig.APE_GOLD_CHARGE) {
			f.goldSince = -1L;
			goldNow(p);
		}
	}

	// ---------------------------------------------------------------- the Power Ball

	/** Which cutscene a Power Ball would play now: 0 Great Ape, 1 on to Golden, 2 on to Super Saiyan 4. Client-safe. */
	public static int stage(Player p) {
		if (Saiyan.form(p) != SaiyanForm.SSJ_FULL || !SaiyanForms.goldenReady(p)) {
			return 0;
		}
		return SaiyanForms.clockOf(p, SaiyanForms.GOLD_N) >= SaiyanConfig.SSJ4_GOLDENS && !SaiyanForms.has(p, SaiyanForms.SSJ4) ? 2 : 1;
	}

	/** Why the minigame can't open right now (a lang key), or null when it can. Client-safe. */
	public static String blocked(Player p) {
		if (!Saiyan.hasPower(p) || !SaiyanForms.has(p, SaiyanForms.APE_WHEEL) || !SaiyanApeBridge.enabled()) {
			return "message.projecthero.saiyan.ape.no_wheel";
		}
		if (!Saiyan.hasTail(p)) {
			return "message.projecthero.saiyan.ape.no_tail";
		}
		if (Saiyan.form(p).ape()) { // v0.18.5 (user): an ape needs no Ki, so the Ki-out lockout and exhaustion don't stop the Power Ball
			return "message.projecthero.saiyan.ape.not_now";
		}
		// v0.18.7: the staged recovery after a top form: the Great Ape at 2 min, the Golden one at 3
		if (SaiyanForms.recoveryTicks(p, stage(p) > 0 ? SaiyanForm.GOLDEN_GREAT_APE : SaiyanForm.GREAT_APE) > 0) {
			return "message.projecthero.saiyan.ape.recovering";
		}
		if (Saiyan.cooldownRemaining(p, TRY) > 0 || Saiyan.cooldownRemaining(p, stage(p) > 0 ? SaiyanMoon.GOLDEN_APE : SaiyanMoon.APE) > 0) {
			return "message.projecthero.saiyan.ape.cooldown";
		}
		return null;
	}

	/** The minigame's result. A win plays the cutscene and the change; a loss is a short wait. */
	public static void powerBall(ServerPlayer p, boolean won) {
		String why = blocked(p);
		if (why != null || SaiyanKit.busy(p) || Cinematics.playing(p) || !HeroConfig.get().saiyanGreatApe) {
			if (why != null) {
				p.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.GRAY), true);
			}
			return;
		}
		if (!won) {
			Saiyan.startCooldown(p, TRY, SaiyanConfig.POWER_BALL_COOLDOWN);
			p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.8f);
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.fizzle").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		playScene(p, stage(p));
	}

	/**
	 * v0.18.5 (user): the thrown Power Ball was shot down before it burst. The cutscene ends (camera back, nothing changed, no Golden or
	 * Super Saiyan 4 progress) and the minigame's fizzle wait starts.
	 */
	public static void ballShot(ServerPlayer p) {
		if (Cinematics.playing(p)) {
			Cinematics.stop(p);
		}
		Saiyan.startCooldown(p, TRY, SaiyanConfig.POWER_BALL_COOLDOWN);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.shot_down").withStyle(ChatFormatting.RED), true);
	}

	/**
	 * v0.18.7 (user: "when a great ape gets downed he keeps rampaging and just becomes immortal"): a squad knockdown
	 * ({@code SquadKnockdown.KNOCKED_DOWN}) ends the ape the way its time running out does -- the Chain Break and the rampage stop,
	 * the body shrinks back to normal size over {@code ApeConfig.SHRINK_TICKS}, the form goes to Base and the ape's usual cooldown
	 * starts. A Power Ball cutscene still playing is cut short first. The charge and any running Saiyan move end too. While knocked
	 * no ape can start again ({@link SaiyanMoon#transform} refuses, the moon stops counting).
	 */
	public static void knockedDown(ServerPlayer p) {
		if (!Saiyan.hasPower(p)) {
			return;
		}
		String scene = Cinematics.scene(p);
		if (scene != null && (scene.equals(SaiyanScenes.APE.id) || scene.equals(SaiyanScenes.APE_GOLD.id) || scene.equals(SaiyanScenes.APE_SSJ4.id))) {
			Cinematics.stop(p);
		}
		Saiyan.setCharging(p, false);
		SaiyanKit.cancel(p);
		if (Saiyan.form(p).ape()) {
			SaiyanMoon.end(p, false, false);
		}
		FIGHTS.remove(p.getUUID());
		send(p, ApeControlPayload.off());
	}

	/** The Power Ball cutscene (also the test command): 0 Great Ape, 1 on to Golden, 2 on to Super Saiyan 4. */
	public static boolean playScene(ServerPlayer p, int stage) {
		CinematicScript script = stage >= 2 ? SaiyanScenes.APE_SSJ4 : stage == 1 ? SaiyanScenes.APE_GOLD : SaiyanScenes.APE;
		Saiyan.setCharging(p, false);
		SaiyanFlight.stop(p);
		Vec3 anchor = ground(p);
		float yaw = p.getYRot();
		boolean[] grown = { false }, gold = { false }, four = { false };
		com.projecthero.mod.saiyan.ape.PowerBallEntity[] ball = { null };
		return Cinematics.play(p, script, anchor, yaw, anchor, 0f, null, new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer pl, int t) {
				ServerLevel level = pl.serverLevel();
				if (t == SaiyanScenes.A_THROW + 4) {
					level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), SaiyanSounds.TRANSFORM_BURST, SoundSource.PLAYERS, 1.0f, 1.6f);
				}
				// v0.18.5 (user): the ball on its way up is a real entity anyone can shoot down (PowerBallEntity.shatter -> ballShot)
				if (t == SaiyanScenes.A_THROW && ball[0] == null) {
					ball[0] = com.projecthero.mod.saiyan.ape.PowerBallEntity.create(pl, SaiyanScenes.ball(anchor, yaw, t));
					level.addFreshEntity(ball[0]);
				} else if (t > SaiyanScenes.A_THROW && t < SaiyanScenes.A_BURST && ball[0] != null && !ball[0].isRemoved()) {
					ball[0].follow(SaiyanScenes.ball(anchor, yaw, t));
				}
				if (t == SaiyanScenes.A_BURST && ball[0] != null) {
					ball[0].discard(); // it bursts into the moon: too late to stop it now
				}
				if (t == SaiyanScenes.A_BURST) {
					Vec3 m = SaiyanScenes.moon(anchor, yaw);
					level.playSound(null, m.x, pl.getY() + 8, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0f, 0.6f);
					level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2.0f, 0.5f);
				}
				if (t >= SaiyanScenes.A_GAZE && t < SaiyanScenes.A_GROW && (t - SaiyanScenes.A_GAZE) % 12 == 0) {
					level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.6f,
							0.7f + (t - SaiyanScenes.A_GAZE) * 0.004f);
				}
				if (t == SaiyanScenes.A_GROW && !grown[0]) {
					grown[0] = true;
					if (!SaiyanMoon.transform(pl, SaiyanForm.GREAT_APE)) {
						pl.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.no_room").withStyle(ChatFormatting.GRAY), true);
						Cinematics.stop(pl);
						return;
					}
				}
				if (t == SaiyanScenes.A_GOLD + 10 && stage >= 1) {
					level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.0f, 0.6f);
				}
				if (t == SaiyanScenes.A_GOLD_FLASH && stage >= 1 && !gold[0]) {
					gold[0] = goldNow(pl);
				}
				if (t == SaiyanScenes.A_SHRINK && stage >= 2 && Saiyan.form(pl).ape()) {
					SaiyanMoon.end(pl, false, false);
					level.playSound(null, pl.getX(), pl.getY(), pl.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.0f, 0.8f);
				}
				if (t == SaiyanScenes.A_SSJ4 && stage >= 2 && !four[0]) {
					four[0] = true;
					becomeSsj4(pl);
				}
			}

			@Override
			public void abort(ServerPlayer pl, Cinematics.Reason why) {
				if (ball[0] != null && !ball[0].isRemoved()) {
					ball[0].discard();
				}
				// cut short after the change: what it reached is kept (like the Blue awakening)
				if (pl == null || !pl.isAlive() || !grown[0]) {
					return;
				}
				if (stage >= 1 && !gold[0] && Saiyan.form(pl) == SaiyanForm.GREAT_APE) {
					gold[0] = goldNow(pl);
				}
				if (stage >= 2 && !four[0]) {
					four[0] = true;
					if (Saiyan.form(pl).ape()) {
						SaiyanMoon.end(pl, true, false);
					}
					becomeSsj4(pl);
				}
			}
		});
	}

	private static void becomeSsj4(ServerPlayer p) {
		SaiyanForms.unlock(p, SaiyanForms.SSJ4, SaiyanForm.SSJ4);
		if (Saiyan.hasTail(p)) {
			SaiyanForms.set(p, SaiyanForm.SSJ4);
			SaiyanForms.burst(p, SaiyanForm.SSJ4);
		}
	}

	/** The ground under them (the scene's anchor). */
	private static Vec3 ground(ServerPlayer p) {
		BlockPos at = p.blockPosition();
		for (int i = 0; i < 24 && at.getY() > p.level().getMinBuildHeight(); i++, at = at.below()) {
			if (!p.level().getBlockState(at.below()).getCollisionShape(p.level(), at.below()).isEmpty()) {
				return new Vec3(p.getX(), at.getY(), p.getZ());
			}
		}
		return p.position();
	}
}
