package com.projecthero.mod.ironman.ability.era1;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the Mk XII WRAITH's own moves (docs/IRONMAN_ERA3_PLAN.md). The stealth suit: G Backstab Blink / Blackout, X Ghost Step
 * / Full Cloak, C tap Ghost Net. Its steps, jets and landings make no sound and no sculk hears them ({@code IronManSuit.stealth}). The
 * first hit out of the cloak does more. Every number is a constant here.
 */
public final class EraThreeWraith {
	public static final String SUIT = EraThree.WRAITH;
	public static final String BLINK_ID = "e3mk12_backstab_blink";
	public static final String BLACKOUT_ID = "e3mk12_blackout";
	public static final String STEP_ID = "e3mk12_ghost_step";
	public static final String CLOAK_ID = "e3mk12_full_cloak";
	/** The C key's kit move; its tap is the net. */
	public static final String C_ID = "e3mk12_ghost_net";
	public static final String OVERLOAD_ID = "e3mk12_reactor_overload";

	public static final double BLINK_RANGE = 12.0;
	public static final float BLINK_DAMAGE = 24f;
	public static final float BLINK_UNAWARE = 1.5f;
	public static final float BLINK_ENERGY = 16f;
	public static final int BLINK_COOLDOWN_TICKS = 80;

	public static final double BLACKOUT_RADIUS = 14.0;
	public static final float BLACKOUT_DAMAGE = 20f;
	public static final int BLACKOUT_FREEZE_TICKS = 80;
	/** Bosses are only slowed. */
	public static final int BLACKOUT_BOSS_TICKS = 60;
	/** Enemy Iron Man suits: no flight and no moves. */
	public static final int BLACKOUT_SUIT_TICKS = 60;
	public static final float BLACKOUT_ENERGY = 50f;
	public static final int BLACKOUT_COOLDOWN_TICKS = 800;

	public static final double STEP_BLOCKS = 12.0;
	public static final double STEP_SPEED = 2.0;
	public static final int STEP_IMAGE_TICKS = 60;
	public static final float STEP_ENERGY = 14f;
	public static final int STEP_COOLDOWN_TICKS = 80;

	public static final float CLOAK_ENERGY_PER_SECOND = 4f;
	public static final int CLOAK_COOLDOWN_TICKS = 60;
	/** Attacking shows you for this long; the cloak comes back by itself. */
	public static final int CLOAK_BREAK_TICKS = 60;
	/** Mobs this close still notice you. In water or rain the outline shows, so it is further. */
	public static final double CLOAK_NOTICE = 3.0;
	public static final double CLOAK_NOTICE_WET = 10.0;
	/** The first hit out of the cloak. */
	public static final float CLOAK_STRIKE = 1.6f;
	/** ...which still counts this long after the shot that broke it (a rocket takes a while to arrive). */
	public static final int CLOAK_STRIKE_TICKS = 40;

	public static final double NET_RANGE = 40.0;
	public static final int NET_TARGETS = 8;
	public static final int NET_TICKS = 300;
	public static final float NET_FACTOR = 1.15f;
	public static final float NET_ENERGY = 20f;
	public static final int NET_COOLDOWN_TICKS = 280;

	// Sentry Mode: the scout
	public static final double SCOUT_RANGE = 48.0;
	public static final int SCOUT_EVERY = 40;

	private static final DustParticleOptions VIOLET = new DustParticleOptions(new org.joml.Vector3f(0.55f, 0.4f, 0.95f), 1.0f);
	private static final DustParticleOptions DARK = new DustParticleOptions(new org.joml.Vector3f(0.12f, 0.1f, 0.18f), 1.2f);

	/** Per-player runtime: numbers only. */
	private static final class S {
		boolean cloak;
		long brokenUntil;
		boolean strike;
		long strikeUntil;
		long strikeTick = -1L;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();
	/** Suit wearers hit by a Blackout -> game time their suit works again. */
	private static final Map<UUID, Long> JAMMED = new HashMap<>();

	private EraThreeWraith() {
	}

	static void init() {
		com.projecthero.mod.ironman.nano.NanoUnit.initialize();
		EraOneMk3Moves.tap(BLINK_ID, (p, suit, m) -> backstab(p));
		EraOneMk3Moves.tap(BLACKOUT_ID, (p, suit, m) -> blackout(p));
		EraOneMk3Moves.tap(STEP_ID, (p, suit, m) -> ghostStep(p));
		EraOneMk3Moves.tap(CLOAK_ID, (p, suit, m) -> toggleCloak(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, NET_COOLDOWN_TICKS, NET_ENERGY, EraThreeWraith::ghostNet));
	}

	static void forget(UUID id) {
		PLAYERS.remove(id);
		JAMMED.remove(id);
	}

	static void clear() {
		PLAYERS.clear();
		JAMMED.clear();
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk12." + key, args).withStyle(ChatFormatting.LIGHT_PURPLE), true);
	}

	// ================================================================== G

	/** Has {@code e} not noticed the player? */
	private static boolean unaware(ServerPlayer p, LivingEntity e) {
		return e instanceof Mob m ? m.getTarget() != p : cloakHidden(p) || EraOneMk5Moves.behind(p, e);
	}

	private static boolean backstab(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, BLINK_RANGE);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
			return false;
		}
		Vec3 spot = EraOneMk5Moves.besideSpot(p, t);
		if (spot == null) {
			say(p, "no_room");
			return false;
		}
		boolean unaware = unaware(p, t);
		ServerLevel level = p.serverLevel();
		EraOneMk5Moves.afterimage(level, p.position());
		float[] rot = EraOneMk5Moves.lookAt(p, spot, t);
		EraOneMk5Moves.slip(p, spot, rot[0], rot[1]);
		EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, BLINK_DAMAGE * (unaware ? BLINK_UNAWARE : 1f));
		Vec3 c = EraOneMk34Access.centre(t);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0);
		level.sendParticles(unaware ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT, c.x, c.y, c.z, 18, 0.3, 0.4, 0.3, 0.25);
		level.sendParticles(VIOLET, spot.x, spot.y + 1, spot.z, 14, 0.3, 0.6, 0.3, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_TAKEDOWN, IronManAbilityFx.MK5_TAKEDOWN_TICKS);
		EraOneMk34Access.soundAt(level, spot, SoundEvents.ENDERMAN_TELEPORT, 0.3f, 1.7f);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.7f, 1.3f);
		if (unaware) {
			say(p, "backstab");
		}
		return true;
	}

	private static boolean blackout(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		int frozen = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c, BLACKOUT_RADIUS)) {
			EraOneMk34Access.hit(p, e, BLACKOUT_DAMAGE);
			if (!e.isAlive()) {
				continue;
			}
			if (e instanceof ServerPlayer victim) {
				jam(victim);
			} else if (EraOneMk5Moves.boss(e)) {
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BLACKOUT_BOSS_TICKS, 1), p);
			} else if (e instanceof Mob m) {
				EraOneMk5Stealth.freeze(m, BLACKOUT_FREEZE_TICKS);
				frozen++;
			}
			Vec3 at = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.3, 0.5, 0.3, 0.15);
		}
		Vec3 feet = p.position().add(0, 0.3, 0);
		for (int i = 1; i <= 7; i++) {
			double r = BLACKOUT_RADIUS * i / 7.0;
			int points = 16 + 7 * i;
			EraOneMk34Access.later(p, i, w -> {
				EraOneMk34Access.ring(w.serverLevel(), feet, r, ParticleTypes.ELECTRIC_SPARK, points);
				EraOneMk34Access.ring(w.serverLevel(), feet.add(0, 0.9, 0), r, VIOLET, points);
				EraOneMk34Access.ring(w.serverLevel(), feet.add(0, 1.8, 0), r * 0.92, DARK, points);
			});
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_JAMMER, IronManAbilityFx.MK5_JAMMER_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BEACON_DEACTIVATE, 1.4f, 1.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.8f);
		say(p, "blackout", frozen);
		return true;
	}

	/** A Blackout caught this player: a worn Iron Man suit loses its flight and moves for a moment. */
	static void jam(ServerPlayer victim) {
		if (EndoSymMoves.immune(victim)) {
			return; // living metal: an EMP does nothing to it
		}
		com.projecthero.mod.ironman.extremis.Extremis.emp(victim); // v0.18.11: his link to the virus too
		String suitId = IronManArmor.wornSuitId(victim);
		if (suitId == null || !TonyStark.hasPower(victim)) {
			return;
		}
		JAMMED.put(victim.getUUID(), victim.level().getGameTime() + BLACKOUT_SUIT_TICKS);
		IronManEnergy.jammed(victim, suitId);
	}

	/** {@code IronManEnergy.brownedOut}, server side: is this player's suit down from a Blackout? */
	public static boolean jammed(Player p) {
		if (JAMMED.isEmpty() || p.level().isClientSide()) {
			return false;
		}
		Long until = JAMMED.get(p.getUUID());
		return until != null && until > p.level().getGameTime();
	}

	// ================================================================== X

	private static boolean ghostStep(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 from = p.position();
		for (IronManHoloDecoyEntity old : level.getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(96.0),
				d -> d.style() == IronManHoloDecoyEntity.STYLE_ERA3 && d.ownerId().map(p.getUUID()::equals).orElse(false))) {
			old.vanish();
		}
		IronManHoloDecoyEntity image = IronManHoloDecoyEntity.spawnWalking(level, p, from, STEP_IMAGE_TICKS, IronManHoloDecoyEntity.STYLE_ERA3, Vec3.ZERO, 0.0);
		EraOneMk34Access.soundAt(level, from, SoundEvents.PHANTOM_FLAP, 0.35f, 1.6f);
		if (image != null) {
			// whatever was on you goes for the image
			for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(IronManHoloDecoyEntity.LURE_RANGE), m -> m.getTarget() == p)) {
				if (!EraOneMk5Moves.boss(m)) {
					m.setTarget(image);
				}
			}
		}
		EraThreeDash.start(p, SUIT, STEP_BLOCKS, STEP_SPEED, IronManAbilityFx.MK5_DASH, (w, a, b, dir, hit) -> {
			w.serverLevel().sendParticles(VIOLET, b.x, b.y + 1, b.z, 8, 0.25, 0.6, 0.25, 0);
			w.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, b.x, b.y + 1, b.z, 6, 0.25, 0.6, 0.25, 0.01);
		}, null);
		return true;
	}

	private static boolean toggleCloak(ServerPlayer p) {
		S s = PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
		if (s.cloak) {
			dropCloak(p, s);
			say(p, "cloak_off");
			return true;
		}
		EraOneMk5Cloak.end(p); // one cloak at a time
		s.cloak = true;
		s.brokenUntil = 0L;
		s.strike = true;
		invisible(p);
		EraThreeCommon.flag(p, SUIT, 3, Long.MAX_VALUE);
		int lost = EraOneMk5Stealth.shake(p, EraOneMk5Stealth.SHAKE_RANGE, CLOAK_NOTICE);
		shimmer(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_CAMO, IronManAbilityFx.MK5_CAMO_TICKS);
		say(p, "cloak_on", lost);
		return true;
	}

	private static void shimmer(ServerPlayer p) {
		p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 14, 0.3, 0.7, 0.3, 0.01);
		p.serverLevel().sendParticles(VIOLET, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.7, 0.3, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.2f, 1.6f);
	}

	/** A short, hidden Invisibility the tick refreshes; the armour is not drawn on an invisible Iron Man. */
	private static void invisible(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv == null || inv.isAmbient() && inv.getDuration() < 10) {
			p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false, false));
		}
	}

	private static void visible(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv != null && inv.isAmbient() && !inv.isVisible() && inv.getDuration() <= 20) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
	}

	private static void dropCloak(ServerPlayer p, S s) {
		s.cloak = false;
		s.strike = false;
		visible(p);
		EraThreeCommon.flag(p, SUIT, 3, null);
		shimmer(p);
	}

	/** The armour-only cloak ({@link EraOneMk5Cloak}) takes over: the Full Cloak ends without a word. */
	public static void endCloak(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null && s.cloak) {
			dropCloak(p, s);
		}
	}

	/** Cloaked and not showing. */
	public static boolean cloakHidden(LivingEntity p) {
		S s = PLAYERS.isEmpty() ? null : PLAYERS.get(p.getUUID());
		return s != null && s.cloak && s.brokenUntil <= p.level().getGameTime();
	}

	/** {@code Mob.setTarget}: may this mob not take the cloaked wearer (too far off to notice)? */
	static boolean hides(Mob self, LivingEntity target) {
		return cloakHidden(target) && self.distanceTo(target) > (target.isInWaterOrRain() ? CLOAK_NOTICE_WET : CLOAK_NOTICE);
	}

	private static void breakCloak(ServerPlayer p, S s) {
		long now = p.level().getGameTime();
		boolean was = s.brokenUntil <= now;
		s.brokenUntil = now + CLOAK_BREAK_TICKS;
		if (was) {
			s.strikeUntil = now + CLOAK_STRIKE_TICKS;
			visible(p);
			shimmer(p);
			say(p, "cloak_broken", CLOAK_BREAK_TICKS / 20);
		}
	}

	/** {@code IronManComicMoves.fire}: an attack went off, which shows the wearer. */
	public static void moved(ServerPlayer p, IronManComicKit.Move m, boolean pressed, boolean ok) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null && s.cloak && m.damage() > 0f && (ok || pressed && m.input() == IronManComicKit.Input.HOLD)) {
			breakCloak(p, s);
		}
	}

	/** {@code IronManDamage}, outgoing: the first hit out of the cloak does {@link #CLOAK_STRIKE}, and any hit of your own breaks it. */
	public static float outgoing(ServerPlayer p, LivingEntity target, DamageSource source) {
		S s = PLAYERS.isEmpty() ? null : PLAYERS.get(p.getUUID());
		if (s == null || !s.cloak || EraThreeCommon.sentryActing || source.getDirectEntity() instanceof IronManSentryEntity) {
			return 1f;
		}
		long now = p.level().getGameTime();
		if (s.strikeTick == now) {
			return CLOAK_STRIKE; // everything the same attack hits
		}
		boolean hidden = s.brokenUntil <= now;
		boolean strike = s.strike && (hidden || s.strikeUntil > now);
		if (!(source.getDirectEntity() instanceof IronManMissileEntity) || strike) {
			breakCloak(p, s);
		}
		if (!strike) {
			return 1f;
		}
		s.strike = false;
		s.strikeTick = now;
		p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + target.getBbHeight() * 0.7, target.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
		return CLOAK_STRIKE;
	}

	// ================================================================== C: the Ghost Net

	private static boolean ghostNet(ServerPlayer p) {
		List<LivingEntity> found = com.projecthero.mod.ironman.IronManTargetFilter.picks(p.level(), p, HeroTargets.around(p.position(), NET_RANGE));
		found.removeIf(e -> e.distanceTo(p) > NET_RANGE);
		found.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		if (found.isEmpty()) {
			say(p, "net_none");
			return false;
		}
		List<LivingEntity> marks = found.size() > NET_TARGETS ? List.copyOf(found.subList(0, NET_TARGETS)) : found;
		EraThreeMarks.mark(p, marks, NET_TICKS, NET_FACTOR, true);
		// only you see the net go out
		for (int i = 0; i < 36; i++) {
			double a = i * Math.PI / 18;
			p.serverLevel().sendParticles(p, VIOLET, false, p.getX() + Math.cos(a) * 2.5, p.getY() + 0.3, p.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_SCAN, IronManAbilityFx.MK5_SCAN_TICKS);
		p.playNotifySound(IronManSounds.SCAN_CHIRP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.2f);
		say(p, "net", marks.size());
		return true;
	}

	// ================================================================== Sentry Mode

	/** The parked Wraith's job: every enemy within {@link #SCOUT_RANGE} outlined through walls for its owner and their squad. */
	public static int sentryScout(IronManSentryEntity sentry, ServerPlayer owner) {
		List<LivingEntity> found = HeroTargets.hostiles(sentry.level(), owner, HeroTargets.around(sentry.position(), SCOUT_RANGE));
		found.removeIf(e -> e.distanceTo(sentry) > SCOUT_RANGE);
		EraThreeMarks.show(owner, found, SCOUT_EVERY + 20, true);
		return found.size();
	}

	/** X on a parked Wraith: the owner has to look at it from this near when X is also another power's. */
	public static final double SENTRY_LOOK_RANGE = 16.0;
	/** With X free, any parked Wraith of theirs this near. */
	public static final double SENTRY_X_RANGE = 128.0;
	/** Somebody this near behind the cloaked suit is hidden by it. */
	public static final double SHADE_BEHIND = 8.0;

	/**
	 * v0.18.11 (user: "if the suit is in sentry mode then pressing X cloaks or uncloaks it aswell"): X without a suit on. {@code looking}:
	 * X belongs to another power too, so only a Wraith they look straight at within {@link #SENTRY_LOOK_RANGE} takes it; else their nearest
	 * one within {@link #SENTRY_X_RANGE}. Sneak + X stays the other power's. True when a suit took the press.
	 */
	public static boolean sentryKey(ServerPlayer p, boolean looking) {
		if (p.isShiftKeyDown() || p.isSpectator() || !p.isAlive() || !com.projecthero.mod.ironman.TonyStark.hasPower(p) || IronManArmor.wearingAnyIronMan(p)) {
			return false;
		}
		double range = looking ? SENTRY_LOOK_RANGE : SENTRY_X_RANGE;
		IronManSentryEntity best = null;
		for (IronManSentryEntity s : p.serverLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(range),
				s -> p.getUUID().equals(s.ownerId()) && s.canCloak() && (!looking || looksAt(p, s)))) {
			if (best == null || s.distanceToSqr(p) < best.distanceToSqr(p)) {
				best = s;
			}
		}
		return best != null && best.toggleCloak(p);
	}

	/** Either side: is {@code p} looking straight at {@code s}, with no block in the way? */
	public static boolean looksAt(Player p, IronManSentryEntity s) {
		Vec3 eye = p.getEyePosition(), to = eye.add(p.getViewVector(1f).scale(SENTRY_LOOK_RANGE));
		Vec3 hit = s.getBoundingBox().inflate(0.15).clip(eye, to).orElse(null);
		return hit != null && p.level().clip(new net.minecraft.world.level.ClipContext(eye, hit, net.minecraft.world.level.ClipContext.Block.VISUAL,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	/** Is {@code who} behind the cloaked suit {@code s}, seen from {@code eye}? Their chest and head both have to be covered. */
	public static boolean shades(IronManSentryEntity s, Vec3 eye, LivingEntity who) {
		if (!s.isInvisible() || who.distanceToSqr(s) > SHADE_BEHIND * SHADE_BEHIND || eye.distanceToSqr(who.position()) <= eye.distanceToSqr(s.position())) {
			return false;
		}
		var box = s.getBoundingBox().inflate(0.12, 0.05, 0.12);
		return !box.contains(eye) && box.clip(eye, who.getEyePosition()).isPresent()
				&& box.clip(eye, who.position().add(0, who.getBbHeight() * 0.55, 0)).isPresent();
	}

	/** {@code Mob.setTarget}: a mob does not notice a player it can't see for a cloaked suit in between. One already after them stays on them. */
	static boolean shaded(Mob self, LivingEntity target) {
		if (!(target instanceof Player) || self.getTarget() == target || EraOneMk5Moves.boss(self) || self.getLastHurtByMob() == target) {
			return false;
		}
		for (IronManSentryEntity s : target.level().getEntitiesOfClass(IronManSentryEntity.class, target.getBoundingBox().inflate(SHADE_BEHIND), IronManSentryEntity::isInvisible)) {
			if (shades(s, self.getEyePosition(), target)) {
				return true;
			}
		}
		return false;
	}

	// ================================================================== tick

	static void serverTick(MinecraftServer server) {
		for (UUID id : Set.copyOf(PLAYERS.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				PLAYERS.remove(id);
			} else {
				tickPlayer(p, PLAYERS.get(id));
			}
		}
	}

	private static void tickPlayer(ServerPlayer p, S s) {
		if (!s.cloak) {
			return;
		}
		IronManSuit suit = IronManSuits.byId(SUIT);
		if (!p.isAlive() || !EraThreeCommon.wearing(p, SUIT) || IronManIntegrity.disabled(p, SUIT) || !IronManEraOne.drainTick(p, suit, CLOAK_ID)) {
			dropCloak(p, s);
			return;
		}
		long now = p.level().getGameTime();
		if (s.brokenUntil > now) {
			return;
		}
		if (s.brokenUntil == now) {
			s.strike = true; // hidden again: the next first hit counts
			shimmer(p);
		}
		invisible(p);
		if (now % 3 == 0 && p.isInWaterOrRain()) {
			// water runs down the plates: the outline shows
			p.serverLevel().sendParticles(p.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.FALLING_WATER, p.getX(), p.getY() + 1, p.getZ(), 5, 0.28, 0.6, 0.28, 0);
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			tickPlayer(p, s);
		}
		EraThreeDash.tickForTests(p);
	}
}
