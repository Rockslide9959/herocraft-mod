package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicMk5Access;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I Mk V Stealth: everything the Mk V's moves leave RUNNING, and its passives
 * ({@link EraOneMk5Moves} has the numbers):
 * <ul>
 * <li><b>Ambush</b> ({@link #ambushMultiplier}, read by {@code IronManComicState.outgoingMultiplier}): the first hit on a mob that is
 * not targeting the wearer does x2, once per mob per {@link EraOneMk5Moves#AMBUSH_REARM_TICKS}; never on the Takedown or the
 * Phantom Strike ({@link #withoutAmbush}).</li>
 * <li><b>Half detection range</b> ({@link #detectionFactor}, {@code mixin.IronManMk5VisibilityMixin} on {@code getVisibilityPercent}).</li>
 * <li><b>Active Camo</b>: invisible; mobs beyond {@link EraOneMk5Moves#CAMO_NOTICE_RANGE} drop the wearer and cannot take him
 * ({@code mixin.IronManMk5MobMixin} -> {@link #refusesTarget}); {@link #breakCamo} (the loud moves, a big hit) shows him for
 * {@link #CAMO_BREAK_TICKS}.</li>
 * <li>The Takedown's stun ({@link #freeze}: no AI, no target -- {@code IronManMk5MobMixin}).</li>
 * <li>The Silenced Darts in flight, the Shadow Dash's steps, the Phantom Strike's blinks, the Surveillance Scan's marks, the
 * Signal Jammer's fields and the C key's hold.</li>
 * </ul>
 *
 * <p>All static server state (players by UUID, mobs only while stunned, darts / fields as positions + dimension keys), cleared
 * by {@link #clearSessionState} (ServerStateReset); a player's statuses end when the Mk V comes off or is disabled.
 */
public final class EraOneMk5Stealth {
	public static final String SUIT = EraOneMk5Moves.SUIT;
	/** Active Camo is broken this long by a loud move or a big hit. */
	public static final int CAMO_BREAK_TICKS = 5 * 20;
	/** Mobs out to this far are checked when the camo shakes them off. */
	public static final double SHAKE_RANGE = 48.0;
	/** Synced flags in {@code abilityReadyAt} (HUD): camo on, how many live marks. */
	public static final String CAMO_FLAG = "e1mk5_camo_on";
	public static final String MARKS_KEY = "e1mk5_marks";
	/** The private mark over each marked mob is refreshed this often. */
	public static final int MARK_ICON_EVERY = 10;

	private static final DustParticleOptions MARK_DUST = new DustParticleOptions(new org.joml.Vector3f(1.0f, 0.25f, 0.2f), 0.9f);
	private static final DustParticleOptions TRAIL = new DustParticleOptions(new org.joml.Vector3f(0.6f, 0.75f, 0.8f), 0.35f);
	private static final DustParticleOptions STATIC = new DustParticleOptions(new org.joml.Vector3f(0.55f, 0.95f, 0.75f), 0.7f);

	public static final class Mk5 {
		boolean camo;
		long camoBrokenUntil;
		/** The camo put this Invisibility on (so switching off only takes away our own). */
		boolean camoInvis;
		// C key
		boolean cHeld;
		long cDownAt;
		boolean cOverloadDone;
		// Shadow Dash
		Vec3 dashFrom;
		Vec3 dashTo;
		long dashStart;
		// Phantom Strike
		final List<UUID> phantomTargets = new ArrayList<>();
		int phantomIndex;
		long phantomNext;
		Vec3 phantomHome;
		float homeYaw;
		float homePitch;
		boolean phantom;
		int phantomHits;
		// Surveillance Scan marks
		final List<UUID> marks = new ArrayList<>();
		long marksUntil;
		int marksSynced;
		// Ambush: mob id -> game time it was last ambushed
		final Map<Integer, Long> ambushed = new HashMap<>();

		boolean busy(long now) {
			return camo || cHeld || dashTo != null || phantom || marksUntil > now || marksSynced != 0;
		}
	}

	private record Freeze(long until) {
	}

	/** One silenced dart in flight. */
	private static final class Dart {
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		final Vec3 vel;
		int age;

		Dart(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
		}
	}

	/** One Signal Jammer field. */
	private record Jammer(UUID owner, ResourceKey<Level> dim, Vec3 centre, double radius, long until) {
		boolean contains(Entity e) {
			return e.level().dimension().equals(dim) && e.position().add(0, e.getBbHeight() * 0.5, 0).distanceToSqr(centre) <= radius * radius;
		}
	}

	private static final Map<UUID, Mk5> PLAYERS = new HashMap<>();
	private static final Map<Mob, Freeze> FROZEN = new HashMap<>();
	private static final List<Dart> DARTS = new ArrayList<>();
	private static final List<Jammer> JAMMERS = new ArrayList<>();
	private static final ThreadLocal<Boolean> NO_AMBUSH = ThreadLocal.withInitial(() -> false);
	private static boolean initialized;

	private EraOneMk5Stealth() {
	}

	/** Registers the server tick and the big-hit hook. Called once from {@link EraOneMk5Moves#init}. */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk5Stealth::serverTick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!blocked) {
				onDamaged(entity, taken);
			}
		});
	}

	public static void clearSessionState() {
		PLAYERS.clear();
		FROZEN.clear();
		DARTS.clear();
		JAMMERS.clear();
	}

	static Mk5 state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new Mk5());
	}

	private static Mk5 peek(LivingEntity p) {
		return PLAYERS.isEmpty() ? null : PLAYERS.get(p.getUUID());
	}

	/** True while {@code p} wears the full-power Mk V (chest on, not disabled). */
	static boolean suited(Player p) {
		return p instanceof ServerPlayer sp && SUIT.equals(IronManArmor.wornSuitId(sp)) && IronManArmor.hasChestplate(sp, SUIT)
				&& !IronManIntegrity.disabled(sp, SUIT);
	}

	// ------------------------------------------------------------------ passives

	/** {@code IronManMk5VisibilityMixin}: how much of a mob's normal detection range it uses against {@code p} (1 = untouched). */
	public static double detectionFactor(Player p) {
		return !p.level().isClientSide() && suited(p) ? EraOneMk5Moves.DETECTION_FACTOR : 1.0;
	}

	/** Run {@code r} with the ambush x2 switched off (the Takedown has its own x2; the Phantom Strike never stacks it). */
	public static void withoutAmbush(Runnable r) {
		boolean was = NO_AMBUSH.get();
		NO_AMBUSH.set(true);
		try {
			r.run();
		} finally {
			NO_AMBUSH.set(was);
		}
	}

	/**
	 * Outgoing ({@code IronManComicState.outgoingMultiplier}): a Mk V wearer's hit on a mob that is not targeting him is an AMBUSH,
	 * x{@link EraOneMk5Moves#AMBUSH_MULT} -- once per mob per {@link EraOneMk5Moves#AMBUSH_REARM_TICKS}. 1 = untouched.
	 */
	public static float ambushMultiplier(ServerPlayer attacker, LivingEntity target) {
		if (NO_AMBUSH.get() || !(target instanceof Mob mob) || mob.getTarget() == attacker || !suited(attacker)) {
			return 1f;
		}
		Mk5 s = state(attacker);
		long now = attacker.level().getGameTime();
		Long last = s.ambushed.get(mob.getId());
		if (last != null && now - last < EraOneMk5Moves.AMBUSH_REARM_TICKS) {
			return 1f;
		}
		if (s.ambushed.size() > 64) {
			s.ambushed.values().removeIf(t -> now - t >= EraOneMk5Moves.AMBUSH_REARM_TICKS);
		}
		s.ambushed.put(mob.getId(), now);
		if (attacker.level() instanceof ServerLevel sl) {
			Vec3 c = target.position().add(0, target.getBbHeight() * 0.7, 0);
			sl.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 10, 0.25, 0.25, 0.25, 0.15);
		}
		attacker.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.ambush"), true);
		return EraOneMk5Moves.AMBUSH_MULT;
	}

	// ------------------------------------------------------------------ queries (mixins, HUD, tests)

	/** {@code Mob.serverAiStep}: is this mob stunned by a takedown right now (skip its AI)? */
	public static boolean frozen(Mob mob) {
		if (FROZEN.isEmpty()) {
			return false;
		}
		Freeze f = FROZEN.get(mob);
		return f != null && f.until > mob.level().getGameTime();
	}

	/**
	 * {@code Mob.setTarget}: a stunned mob takes no target; a hostile inside a Signal Jammer takes none; a camouflaged wearer is
	 * only taken from within {@link EraOneMk5Moves#CAMO_NOTICE_RANGE}; a player in a jammer field (the owner's or a squadmate's)
	 * is not taken by any hostile. Bosses are never jammed.
	 */
	public static boolean refusesTarget(Mob self, LivingEntity target) {
		if (target == null) {
			return false;
		}
		if (frozen(self)) {
			return true;
		}
		// v0.17.7 (user) Mk VII Silver Centurion Radar Stealth: hostiles further than 16 blocks cannot take its wearer
		if (EraOneMk7Moves.radarHides(self, target)) {
			return true;
		}
		// v0.18.11 Mk XII Wraith: its Full Cloak
		if (ExtremisArsenal.hides(self, target) || EraThreeWraith.hides(self, target) || EraThreeWraith.shaded(self, target)) { // ... and its parked, cloaked suit hides who stands behind it
			return true;
		}
		if (!JAMMERS.isEmpty() && !EraOneMk5Moves.boss(self) && self instanceof Enemy) {
			if (jammed(self) || target instanceof Player tp && shieldedByJammer(tp)) {
				return true;
			}
		}
		if (target instanceof ServerPlayer p && camoHidden(p)) {
			return self.distanceTo(p) > EraOneMk5Moves.CAMO_NOTICE_RANGE;
		}
		return false;
	}

	/** v0.16.7 (user): Active Camo is switched on (it may be broken for a moment). */
	public static boolean camo(ServerPlayer p) {
		Mk5 s = peek(p);
		return s != null && s.camo;
	}

	/** Active Camo is on and not broken: invisible, suit and all, and only noticed up close. */
	public static boolean camoHidden(ServerPlayer p) {
		Mk5 s = peek(p);
		return s != null && s.camo && s.camoBrokenUntil <= p.level().getGameTime();
	}

	/** Was the camo broken (still on, showing for a moment)? */
	public static boolean camoBroken(ServerPlayer p) {
		Mk5 s = peek(p);
		return s != null && s.camo && s.camoBrokenUntil > p.level().getGameTime();
	}

	/** HUD (either side): is the synced camo flag up? */
	public static boolean camoSynced(TonyStarkState state) {
		return state != null && state.abilityReadyAt.getOrDefault(SUIT + "/" + CAMO_FLAG, 0L) == Long.MAX_VALUE;
	}

	/** HUD (either side): how many live marks. */
	public static int marksSynced(TonyStarkState state) {
		return state == null ? 0 : (int) (long) state.abilityReadyAt.getOrDefault(SUIT + "/" + MARKS_KEY, 0L);
	}

	public static boolean phantomRunning(ServerPlayer p) {
		Mk5 s = peek(p);
		return s != null && s.phantom;
	}

	public static boolean dashing(ServerPlayer p) {
		Mk5 s = peek(p);
		return s != null && s.dashTo != null;
	}

	/** Is {@code mob} inside a live Signal Jammer field? */
	public static boolean jammed(Mob mob) {
		if (JAMMERS.isEmpty()) {
			return false;
		}
		long now = mob.level().getGameTime();
		for (Jammer j : JAMMERS) {
			if (j.until > now && j.contains(mob)) {
				return true;
			}
		}
		return false;
	}

	private static boolean shieldedByJammer(Player p) {
		long now = p.level().getGameTime();
		MinecraftServer server = p.getServer();
		for (Jammer j : JAMMERS) {
			if (j.until > now && j.contains(p)
					&& (j.owner.equals(p.getUUID()) || server != null && SquadManager.get(server).sameSquad(j.owner, p.getUUID()))) {
				return true;
			}
		}
		return false;
	}

	/** The live marks of {@code p} within {@code range}, alive (nearest first is the caller's job). */
	static List<LivingEntity> liveMarks(ServerPlayer p, double range) {
		Mk5 s = peek(p);
		List<LivingEntity> out = new ArrayList<>();
		if (s == null || s.marksUntil <= p.level().getGameTime()) {
			return out;
		}
		ServerLevel level = (ServerLevel) p.level();
		for (UUID id : s.marks) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive() && e.distanceToSqr(p) <= range * range) {
				out.add(e);
			}
		}
		return out;
	}

	/** Gametests / HUD: how many marks are live right now. */
	public static int markCount(ServerPlayer p) {
		return liveMarks(p, Double.MAX_VALUE / 4).size();
	}

	// ------------------------------------------------------------------ the stun

	/** Put {@code mob} out of action for {@code ticks}: no AI, no target (the Takedown from behind). */
	static void freeze(Mob mob, int ticks) {
		Freeze old = FROZEN.get(mob);
		long until = mob.level().getGameTime() + ticks;
		if (old != null && old.until > until) {
			return;
		}
		FROZEN.put(mob, new Freeze(until));
		mob.setTarget(null);
		forgetBrainTarget(mob, null);
		mob.getNavigation().stop();
		halt(mob);
	}

	/** Kept for the old call shape ({@code wakeOnHit} is gone with the Sleeper Dart). */
	static void freeze(Mob mob, int ticks, boolean wakeOnHit) {
		freeze(mob, ticks);
	}

	private static void halt(Mob mob) {
		mob.setZza(0f);
		mob.setXxa(0f);
		mob.setYya(0f);
		mob.setJumping(false);
		Vec3 v = mob.getDeltaMovement();
		mob.setDeltaMovement(0, Math.min(v.y, 0.0), 0);
		if (mob instanceof Creeper c) {
			c.setSwellDir(-1);
		}
	}

	/** Brain mobs (piglins, hoglins, the warden...) keep their target in a memory, not in {@code setTarget}. */
	private static void forgetBrainTarget(Mob mob, LivingEntity only) {
		try {
			if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
				LivingEntity t = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
				if (only == null || t == only) {
					mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
				}
			}
		} catch (RuntimeException ignored) {
			// a mob whose brain has no such memory slot
		}
	}

	/** Mobs within {@code range} that are on {@code p} and further than {@code keepWithin} lose them. Returns how many. */
	static int shake(ServerPlayer p, double range, double keepWithin) {
		int n = 0;
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range), Mob::isAlive)) {
			if (m.distanceTo(p) <= keepWithin) {
				continue;
			}
			if (m.getTarget() == p) {
				m.setTarget(null);
				m.getNavigation().stop();
				n++;
			}
			forgetBrainTarget(m, p);
		}
		return n;
	}

	private static void onDamaged(LivingEntity entity, float taken) {
		// a big hit taken shows the camouflaged wearer
		if (entity instanceof ServerPlayer hurt && taken >= EraOneMk5Moves.CAMO_BIG_HIT) {
			breakCamo(hurt);
		}
	}

	/** The camo flickers out for {@link #CAMO_BREAK_TICKS} (a loud move, a big hit); it comes back on its own if still on. */
	static void breakCamo(ServerPlayer p) {
		Mk5 s = peek(p);
		if (s == null || !s.camo) {
			return;
		}
		boolean wasHidden = s.camoBrokenUntil <= p.level().getGameTime();
		s.camoBrokenUntil = p.level().getGameTime() + CAMO_BREAK_TICKS;
		dropCamoInvisibility(p, s);
		if (wasHidden) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.camo_broken", CAMO_BREAK_TICKS / 20), true);
		}
	}

	// ------------------------------------------------------------------ statuses

	/** Active Camo on / off. Off takes the camo's own Invisibility straight away. */
	static void setCamo(ServerPlayer p, boolean on) {
		Mk5 s = state(p);
		s.camo = on;
		s.camoBrokenUntil = 0L;
		if (on) {
			applyInvisibility(p);
			s.camoInvis = true;
		} else {
			dropCamoInvisibility(p, s);
		}
		setFlag(p, CAMO_FLAG, on ? Long.MAX_VALUE : null);
	}

	/** A short, ambient, icon-less Invisibility -- refreshed by the tick, gone on its own the moment it stops being refreshed. */
	private static void applyInvisibility(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv == null || (inv.isAmbient() && inv.getDuration() < 10)) {
			p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false, false));
		}
	}

	private static void dropCamoInvisibility(ServerPlayer p, Mk5 s) {
		if (!s.camoInvis) {
			return;
		}
		s.camoInvis = false;
		if (!s.phantom) {
			dropInvisibility(p);
		}
	}

	private static void dropInvisibility(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv != null && inv.isAmbient() && !inv.isVisible() && inv.getDuration() <= 20) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
	}

	/** Sets (or, null, clears) a synced {@code mark_v/<key>} value for the HUD, only when it changes. */
	private static void setFlag(ServerPlayer p, String key, Long value) {
		String k = SUIT + "/" + key;
		TonyStarkState st = TonyStark.state(p);
		Long cur = st.abilityReadyAt.get(k);
		if (value == null ? cur == null : value.equals(cur)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (value == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, value);
		}
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, c);
	}

	/** The Scan's marks: these, for {@link EraOneMk5Moves#SCAN_MARK_TICKS}. */
	static void setMarks(ServerPlayer p, List<LivingEntity> marks) {
		Mk5 s = state(p);
		s.marks.clear();
		for (LivingEntity e : marks) {
			s.marks.add(e.getUUID());
		}
		s.marksUntil = marks.isEmpty() ? 0L : p.level().getGameTime() + EraOneMk5Moves.SCAN_MARK_TICKS;
		syncMarks(p, s, marks.size());
		markIcons(p, marks);
	}

	private static void syncMarks(ServerPlayer p, Mk5 s, int count) {
		if (s.marksSynced != count) {
			s.marksSynced = count;
			setFlag(p, MARKS_KEY, count > 0 ? (long) count : null);
		}
	}

	/** A small red chevron over each marked mob -- sent to the wearer alone. */
	private static void markIcons(ServerPlayer p, List<LivingEntity> marks) {
		ServerLevel level = (ServerLevel) p.level();
		for (LivingEntity e : marks) {
			double y = e.getY() + e.getBbHeight() + 0.55;
			level.sendParticles(p, MARK_DUST, true, e.getX(), y, e.getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(p, MARK_DUST, true, e.getX() - 0.14, y + 0.14, e.getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(p, MARK_DUST, true, e.getX() + 0.14, y + 0.14, e.getZ(), 1, 0, 0, 0, 0);
		}
	}

	/** Shadow Dash: from here to there over {@link EraOneMk5Moves#DASH_TICKS}. */
	static void startDash(ServerPlayer p, Vec3 from, Vec3 to) {
		Mk5 s = state(p);
		s.dashFrom = from;
		s.dashTo = to;
		s.dashStart = p.level().getGameTime();
	}

	/** Phantom Strike: blink through these, then home. */
	static void startPhantom(ServerPlayer p, List<LivingEntity> targets) {
		Mk5 s = state(p);
		s.phantomTargets.clear();
		for (LivingEntity e : targets) {
			s.phantomTargets.add(e.getUUID());
		}
		s.phantomIndex = 0;
		s.phantomHits = 0;
		s.phantomHome = p.position();
		s.homeYaw = p.getYRot();
		s.homePitch = p.getXRot();
		s.phantom = true;
		s.phantomNext = p.level().getGameTime();
		applyInvisibility(p);
		phantomTick(p, s, p.level().getGameTime());
	}

	/** Signal Jammer: a field here; whatever hostile is inside loses its target at once (bosses too, this once). */
	static int startJammer(ServerPlayer p, Vec3 centre, double radius, int ticks) {
		ServerLevel level = (ServerLevel) p.level();
		Jammer j = new Jammer(p.getUUID(), level.dimension(), centre.add(0, 1.0, 0), radius, level.getGameTime() + ticks);
		JAMMERS.add(j);
		int n = 0;
		for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(radius + 2.0), Mob::isAlive)) {
			if (!(m instanceof Enemy) || !j.contains(m)) {
				continue;
			}
			if (m.getTarget() != null) {
				n++;
			}
			m.setTarget(null);
			forgetBrainTarget(m, null);
		}
		return n;
	}

	/** Silenced Darts: one dart from {@code from} flying {@code vel} a tick. */
	static void launchDart(ServerPlayer p, Vec3 from, Vec3 vel) {
		DARTS.add(new Dart(p.getUUID(), p.level().dimension(), from, vel));
	}

	/** Everything this player has running ends (the suit came off / was disabled). */
	static void shutDown(ServerPlayer p) {
		Mk5 s = peek(p);
		if (s == null) {
			return;
		}
		if (s.camo) {
			setCamo(p, false);
		}
		if (s.phantom) {
			endPhantom(p, s);
		}
		s.dashTo = null;
		s.cHeld = false;
		s.marks.clear();
		s.marksUntil = 0L;
		syncMarks(p, s, 0);
	}

	// ------------------------------------------------------------------ ticking

	private static void serverTick(MinecraftServer server) {
		if (!FROZEN.isEmpty()) {
			tickFrozen();
		}
		if (!DARTS.isEmpty()) {
			tickDarts(server);
		}
		if (!JAMMERS.isEmpty()) {
			tickJammers(server);
		}
		if (PLAYERS.isEmpty()) {
			return;
		}
		List<UUID> gone = new ArrayList<>();
		for (Map.Entry<UUID, Mk5> en : PLAYERS.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) {
				gone.add(en.getKey());
				continue;
			}
			tickPlayer(p, en.getValue());
		}
		for (UUID id : gone) {
			PLAYERS.remove(id);
		}
	}

	private static void tickFrozen() {
		for (Iterator<Map.Entry<Mob, Freeze>> it = FROZEN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Mob, Freeze> en = it.next();
			Mob mob = en.getKey();
			if (!mob.isAlive() || mob.isRemoved() || en.getValue().until <= mob.level().getGameTime()) {
				it.remove();
				continue;
			}
			mob.setTarget(null);
			mob.getNavigation().stop();
			halt(mob);
			if (mob.level() instanceof ServerLevel sl && mob.tickCount % 8 == 0) {
				sl.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 2, 0.2, 0.05, 0.2, 0.0);
			}
		}
	}

	private static void tickDarts(MinecraftServer server) {
		for (Iterator<Dart> it = DARTS.iterator(); it.hasNext();) {
			Dart d = it.next();
			ServerLevel level = server.getLevel(d.dim);
			ServerPlayer owner = server.getPlayerList().getPlayer(d.owner);
			if (level == null || owner == null || owner.level() != level || d.age * EraOneMk5Moves.DART_SPEED > EraOneMk5Moves.DART_RANGE) {
				it.remove();
				continue;
			}
			if (stepDart(level, owner, d)) {
				it.remove();
			}
		}
	}

	/** One tick of a dart; true when it is spent (hit something or a wall). */
	private static boolean stepDart(ServerLevel level, ServerPlayer owner, Dart d) {
		Vec3 from = d.pos;
		Vec3 to = from.add(d.vel);
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
		Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
		List<LivingEntity> hits = EraOneMk34Access.along(owner, from, end, EraOneMk5Moves.DART_WIDTH);
		// a faint thin trail
		for (int i = 1; i <= 3; i++) {
			Vec3 at = from.add(end.subtract(from).scale(i / 3.0));
			level.sendParticles(TRAIL, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		if (!hits.isEmpty()) {
			LivingEntity t = hits.get(0);
			IronManComicMk5Access.hit(owner, t, EraOneMk5Moves.DART_DAMAGE);
			IronManComicMk5Access.control(t, MobEffects.MOVEMENT_SLOWDOWN, EraOneMk5Moves.DART_SLOW_TICKS, EraOneMk5Moves.DART_SLOW_AMPLIFIER);
			IronManComicMk5Access.control(t, MobEffects.WEAKNESS, EraOneMk5Moves.DART_WEAK_TICKS, EraOneMk5Moves.DART_WEAK_AMPLIFIER);
			Vec3 c = IronManComicMk5Access.centre(t);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 3, 0.1, 0.1, 0.1, 0.05);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.ARROW_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 0.15f, 1.9f);
			return true;
		}
		if (block.getType() != HitResult.Type.MISS) {
			level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 1, 0, 0, 0, 0);
			return true;
		}
		d.pos = end;
		d.age++;
		return false;
	}

	private static void tickJammers(MinecraftServer server) {
		for (Iterator<Jammer> it = JAMMERS.iterator(); it.hasNext();) {
			Jammer j = it.next();
			ServerLevel level = server.getLevel(j.dim);
			if (level == null || j.until <= level.getGameTime()) {
				it.remove();
				continue;
			}
			tickJammer(level, j);
		}
	}

	private static void tickJammer(ServerLevel level, Jammer j) {
		long now = level.getGameTime();
		AABB box = new AABB(j.centre, j.centre).inflate(j.radius + 1.0);
		for (Mob m : level.getEntitiesOfClass(Mob.class, box, Mob::isAlive)) {
			if (m instanceof Enemy && !EraOneMk5Moves.boss(m) && j.contains(m)) {
				if (m.getTarget() != null) {
					m.setTarget(null);
				}
				forgetBrainTarget(m, null);
			}
		}
		// mob projectiles fired inside fizzle (never a boss's)
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, box, pr -> !pr.isRemoved())) {
			if (proj.getOwner() instanceof Mob owner && !EraOneMk5Moves.boss(owner) && j.contains(proj)) {
				level.sendParticles(ParticleTypes.SMOKE, proj.getX(), proj.getY(), proj.getZ(), 4, 0.05, 0.05, 0.05, 0.01);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, proj.getX(), proj.getY(), proj.getZ(), 3, 0.05, 0.05, 0.05, 0.05);
				proj.discard();
			}
		}
		// the static sphere: flickering glitch motes on its shell, sparks on the rim
		if (now % 3 == 0) {
			var rnd = level.getRandom();
			for (int i = 0; i < 14; i++) {
				double u = rnd.nextDouble() * 2 - 1, a = rnd.nextDouble() * Math.PI * 2;
				double r = Math.sqrt(1 - u * u) * j.radius;
				double y = j.centre.y - 1.0 + Math.abs(u) * j.radius * 0.6;
				level.sendParticles(i % 4 == 0 ? ParticleTypes.ELECTRIC_SPARK : STATIC, j.centre.x + Math.cos(a) * r, y,
						j.centre.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
			}
		}
		if (now % 20 == 0) {
			level.playSound(null, j.centre.x, j.centre.y, j.centre.z, SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS, 0.25f,
					1.9f);
		}
	}

	/** One player's Mk V statuses, once a tick. */
	static void tickPlayer(ServerPlayer p, Mk5 s) {
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		if (!s.busy(now)) {
			return;
		}
		if (!suited(p)) {
			shutDown(p);
			return;
		}
		// ---- C held: the overload at 1 s
		if (s.cHeld) {
			EraOneMk5Moves.cHoldTick(p, s, now);
		}
		// ---- Shadow Dash steps
		if (s.dashTo != null) {
			dashTick(p, s, now);
		}
		// ---- Phantom Strike
		if (s.phantom) {
			phantomTick(p, s, now);
		}
		// ---- Active Camo: pays 2/s even while broken; a brown-out / dry reactor ends it
		if (s.camo) {
			if (!EraOneMk5Moves.drain(p, EraOneMk5Moves.CAMO_ID)) {
				setCamo(p, false);
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.camo_off"), true);
			} else if (s.camoBrokenUntil <= now) {
				if (s.camoBrokenUntil != 0L) {
					s.camoBrokenUntil = 0L;
					p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.camo_back"), true);
				}
				applyInvisibility(p);
				s.camoInvis = true;
				if (now % 5 == 0) {
					shake(p, SHAKE_RANGE, EraOneMk5Moves.CAMO_NOTICE_RANGE);
				}
			} else {
				dropCamoInvisibility(p, s);
			}
		}
		// ---- marks: the private chevrons, the count for the HUD
		if (s.marksUntil != 0L || s.marksSynced != 0) {
			List<LivingEntity> live = liveMarks(p, Double.MAX_VALUE / 4);
			if (s.marksUntil <= now) {
				s.marks.clear();
				s.marksUntil = 0L;
				live = List.of();
			}
			syncMarks(p, s, live.size());
			if (now % MARK_ICON_EVERY == 0 && !live.isEmpty()) {
				markIcons(p, live);
			}
		}
	}

	private static void dashTick(ServerPlayer p, Mk5 s, long now) {
		double k = Math.min(1.0, (now - s.dashStart + 1) / (double) EraOneMk5Moves.DASH_TICKS);
		Vec3 at = s.dashFrom.lerp(s.dashTo, k);
		EraOneMk5Moves.slip(p, at, p.getYRot(), p.getXRot());
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, 3, 0.2, 0.4, 0.2, 0.0);
		if (k >= 1.0) {
			s.dashTo = null;
			EraOneMk5Moves.afterimage(level, at);
		}
	}

	private static void phantomTick(ServerPlayer p, Mk5 s, long now) {
		applyInvisibility(p);
		p.resetFallDistance();
		IronManAbilityFx.hold(p, IronManAbilityFx.MK5_PHANTOM);
		if (now < s.phantomNext) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		while (s.phantomIndex < s.phantomTargets.size()) {
			UUID id = s.phantomTargets.get(s.phantomIndex++);
			if (!(level.getEntity(id) instanceof LivingEntity t) || !t.isAlive()) {
				continue;
			}
			Vec3 spot = EraOneMk5Moves.besideSpot(p, t);
			if (spot == null) {
				continue; // unreachable: skipped
			}
			EraOneMk5Moves.afterimage(level, p.position());
			float[] rot = EraOneMk5Moves.lookAt(p, spot, t);
			EraOneMk5Moves.slip(p, spot, rot[0], rot[1]);
			withoutAmbush(() -> IronManComicMk5Access.hit(p, t, EraOneMk5Moves.PHANTOM_DAMAGE));
			s.phantomHits++;
			Vec3 c = IronManComicMk5Access.centre(t);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.25, 0.3, 0.25, 0.2);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 1.0, spot.z, 12, 0.25, 0.6, 0.25, 0.03);
			level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, 0.15f, 1.8f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_SWEEP, net.minecraft.sounds.SoundSource.PLAYERS, 0.3f, 1.4f);
			// the next blink a step later; after the last one, home a beat later
			s.phantomNext = now + (s.phantomIndex >= s.phantomTargets.size() ? EraOneMk5Moves.PHANTOM_RETURN_TICKS
					: EraOneMk5Moves.PHANTOM_STEP_TICKS);
			return;
		}
		// every target done (or the rest unreachable / gone): home
		endPhantom(p, s);
	}

	/** The Phantom Strike ends: back where it started (if the body still fits there), seen again -- it breaks the camo. */
	private static void endPhantom(ServerPlayer p, Mk5 s) {
		s.phantom = false;
		ServerLevel level = (ServerLevel) p.level();
		if (s.phantomHome != null) {
			Vec3 home = EraOneMk5Moves.fit(p, s.phantomHome);
			if (home != null) {
				EraOneMk5Moves.afterimage(level, p.position());
				EraOneMk5Moves.slip(p, home, s.homeYaw, s.homePitch);
			}
		}
		s.phantomTargets.clear();
		if (!s.camo || s.camoBrokenUntil > level.getGameTime()) {
			dropInvisibility(p);
		}
		breakCamo(p);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.3, 0.7, 0.3, 0.04);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f,
				0.7f);
	}

	// ------------------------------------------------------------------ gametest helpers

	/** Run one Mk V tick for {@code p}. */
	public static void tickForTests(ServerPlayer p) {
		Mk5 s = peek(p);
		if (s != null) {
			tickPlayer(p, s);
		}
	}

	/** End everything {@code p} has running (so one test's statuses never leak into the next). */
	public static void shutDownForTests(ServerPlayer p) {
		shutDown(p);
		PLAYERS.remove(p.getUUID());
		DARTS.removeIf(d -> d.owner.equals(p.getUUID()));
		JAMMERS.removeIf(j -> j.owner.equals(p.getUUID()));
	}

	/** {@code entity} took {@code taken} (mock players never fire the damage events themselves). */
	public static void damagedForTests(LivingEntity entity, float taken) {
		onDamaged(entity, taken);
	}

	public static void tickFrozenForTests() {
		if (!FROZEN.isEmpty()) {
			tickFrozen();
		}
	}

	/** One step of every dart / jammer field. */
	public static void tickDartsForTests(MinecraftServer server) {
		if (!DARTS.isEmpty()) {
			tickDarts(server);
		}
	}

	public static void tickJammersForTests(MinecraftServer server) {
		if (!JAMMERS.isEmpty()) {
			tickJammers(server);
		}
	}

	public static int dartsInFlight(ServerPlayer p) {
		int n = 0;
		for (Dart d : DARTS) {
			if (d.owner.equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	/** Play the whole Phantom Strike / Shadow Dash now (every step at once). */
	public static void finishPhantomForTests(ServerPlayer p) {
		Mk5 s = peek(p);
		while (s != null && s.phantom) {
			s.phantomNext = Long.MIN_VALUE + 1;
			phantomTick(p, s, p.level().getGameTime());
		}
	}

	public static void finishDashForTests(ServerPlayer p) {
		Mk5 s = peek(p);
		if (s != null && s.dashTo != null) {
			s.dashStart = p.level().getGameTime() - EraOneMk5Moves.DASH_TICKS;
			dashTick(p, s, p.level().getGameTime());
		}
	}

	/** Forget who was ambushed (so a test can ambush the same mob again). */
	public static void resetAmbushForTests(ServerPlayer p) {
		Mk5 s = peek(p);
		if (s != null) {
			s.ambushed.clear();
		}
	}
}
