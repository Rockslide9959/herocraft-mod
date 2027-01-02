package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.endosym.EndoSymDouble;
import com.projecthero.mod.ironman.endosym.EndoSymState;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII, as the user asked for it: Repulsor Threads, Rocket Elbow, Inside Out, Shoulder Rockets, Arm Tasers, Tune In, and off the
 * wheel Living Shell, Silver Double, the Hulkbuster Form and the Cannon Arms. Also what the suit always does (it mends itself; sound, fire and
 * EMPs do nothing to it; its lights are red in a fight) and its weak points: the reactor on its chest, and the spare metal it needs.
 */
public final class EndoSymMoves {
	static final String SUIT = EraFourEndoSym.SUIT;
	private static final int METAL = EndoSymArsenal.METAL;

	public static final String THREADS_ID = "e4mk18_repulsor_threads", ELBOW_ID = "e4mk18_rocket_elbow", INSIDE_ID = "e4mk18_inside_out", ROCKETS_ID = "e4mk18_shoulder_rockets",
			TASERS_ID = "e4mk18_arm_tasers", TUNE_ID = "e4mk18_tune_in";

	public static final float THREADS_DAMAGE = 12f, THREADS_ENERGY = 28f, THREADS_NANITES = 120f;
	public static final double THREADS_RANGE = 14.0;
	public static final int THREADS_TARGETS = 6, THREADS_TICKS = 60, THREADS_COOLDOWN_TICKS = 240;

	public static final float ELBOW_DAMAGE = 30f, ELBOW_ENERGY = 18f;
	public static final double ELBOW_REACH = 6.0;
	public static final int ELBOW_HIT_AT = 5, ELBOW_COOLDOWN_TICKS = 80;

	public static final float INSIDE_DAMAGE = 40f, INSIDE_SPLASH = 12f, INSIDE_ENERGY = 30f, INSIDE_NANITES = 120f, INSIDE_USES = 20f;
	public static final double INSIDE_RANGE = 9.0, INSIDE_RADIUS = 3.0;
	public static final int INSIDE_TICKS = 40, INSIDE_COOLDOWN_TICKS = 280;

	public static final float ROCKET_DAMAGE = 8f, ROCKET_SPLASH = 4f, ROCKETS_ENERGY = 24f, ROCKETS_NANITES = 60f;
	public static final double ROCKET_RANGE = 40.0;
	public static final int ROCKETS = 6, ROCKETS_COOLDOWN_TICKS = 140;

	public static final float TASER_DAMAGE = 4f, TASERS_ENERGY = 12f, TASERS_PER_SECOND = 24f, TASERS_NANITES = 80f;
	public static final double TASERS_RANGE = 10.0;
	public static final int TASERS_TARGETS = 3, TASERS_EVERY = 5, TASERS_MOST_TICKS = 80, TASERS_COOLDOWN_TICKS = 160;

	/** One kind of energy at a time: that much of it is stopped, and every point stopped turns into so much metal and so many nanites. */
	public static final int LIGHTNING = 1, HEAT = 2, COLD = 3, BLAST = 4, MAGIC = 5, BEAM = 6;
	private static final String[] KINDS = { "none", "lightning", "heat", "cold", "blast", "magic", "beam" };
	public static final float TUNED_STOPS = 0.7f, TUNED_METAL = 0.6f, TUNED_NANITES = 2f, TUNE_ENERGY = 10f;
	public static final int TUNE_COOLDOWN_TICKS = 160;

	public static final float SHELL_ENERGY = 22f, SHELL_NANITES = 120f, SHELL_DAMAGE = 10f;
	public static final double SHELL_RANGE = 20.0;
	public static final int SHELL_FRIEND_TICKS = 200, SHELL_ENEMY_TICKS = 80, SHELL_COOLDOWN_TICKS = 320;

	public static final float DOUBLE_ENERGY = 30f, DOUBLE_NANITES = 200f, DOUBLE_DAMAGE = 9f;
	public static final int DOUBLE_TICKS = 240, DOUBLE_COOLDOWN_TICKS = 700;

	public static final float CANNON_DAMAGE = 8f, CANNONS_ENERGY = 10f, CANNONS_METAL = 0.7f;
	public static final double CANNONS_RANGE = 40.0;
	public static final int CANNONS_SPIN = 7, CANNONS_EVERY = 4, CANNONS_MOST_TICKS = 160, CANNONS_COOLDOWN_TICKS = 100;

	public static final float METAL_MOST = 100f, METAL_PER_INGOT = 8f, METAL_PER_KILL = 6f, METAL_PER_DAMAGE = 0.05f;

	/** The Hulkbuster Form: between the two real Hulkbusters' size and a man's, and weaker than either. */
	public static final float BUSTER_ENERGY = 40f, BUSTER_NEEDS = 35f, BUSTER_PER_SECOND = 2.2f, BUSTER_FISTS = 9f, SLAM_DAMAGE = 36f, LAND_DAMAGE = 16f;
	public static final double BUSTER_SCALE = 1.5, SLAM_RADIUS = 6.0, LAND_RADIUS = 4.0;
	public static final int BUSTER_COOLDOWN_TICKS = 600, SLAM_HIT_AT = 9, SLAM_TICKS = 20, SLAM_COOLDOWN_TICKS = 80;

	/** A hit this strong, this close to the reactor, shorts it for so long; not again for a while. */
	public static final float SHORT_DAMAGE = 14f;
	public static final double SHORT_RADIUS = 0.3;
	public static final int SHORT_TICKS = 50, SHORT_AGAIN_TICKS = 400;

	/** Through armour. */
	private static final ResourceKey<DamageType> PIERCE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("endo_sym_pierce"));
	private static final ResourceLocation BIG = ProjectHeroMod.id("endo_sym_hulkbuster");

	private static final class S {
		int twin; // ticks the Silver Double has left
		int heard; // the kind of energy that hit it last
		int tuned;
		long shortUntil, shortAgain;
		int big; // as in EndoSymState
		long since;
		boolean cannonLeft;
		double fell;
		UUID body;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EndoSymMoves() {
	}

	static void init() {
		EraOneMk3Moves.tap(THREADS_ID, (p, suit, m) -> threads(p));
		EraFourHold.key(SUIT, 2, ELBOW_ID, EndoSymMoves::elbow, EndoSymArsenal.JAWS_ID, EndoSymArsenal::jaws);
		EraOneMk3Moves.tap(INSIDE_ID, (p, suit, m) -> insideOut(p));
		EraFourHold.key(SUIT, 4, ROCKETS_ID, EndoSymMoves::rockets, TASERS_ID, p -> false);
		EraFourHold.weapon(TASERS_ID, new EraFourHold.Held(SUIT, EndoSymMoves::tasersStart, EndoSymMoves::tasersTick, EndoSymMoves::tasersEnd));
		EraFourHold.weapon(ArmourySpec.W_ES_CANNONS, new EraFourHold.Held(SUIT, EndoSymMoves::cannonsStart, EndoSymMoves::cannonsTick, EndoSymMoves::cannonsEnd));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, TUNE_ID, EraFourEndoSym.OVERLOAD_ID, TUNE_ID, TUNE_COOLDOWN_TICKS, TUNE_ENERGY, EndoSymMoves::tune));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof ServerPlayer p && ignores(p, source)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, raw, taken, blocked) -> {
			if (e instanceof ServerPlayer p && worn(p)) {
				struck(p, source, raw);
			}
			if (source.getEntity() instanceof ServerPlayer p && p != e && worn(p) && HeroTargets.isHostile(p, e)) {
				metal(p, Math.min(2f, taken * METAL_PER_DAMAGE));
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (source.getEntity() instanceof ServerPlayer p && p != e && worn(p)) {
				metal(p, METAL_PER_KILL);
			}
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack iron = player.getItemInHand(hand);
			if (!iron.is(Items.IRON_INGOT) || player.isSpectator() || !SUIT.equals(IronManArmor.wornSuitId(player)) || EndoSymState.of(player).metal() >= (int) METAL_MOST) {
				return InteractionResultHolder.pass(iron);
			}
			if (player instanceof ServerPlayer p && worn(p)) {
				eat(p, iron);
			}
			return InteractionResultHolder.sidedSuccess(iron, level.isClientSide());
		});
	}

	static void clear() {
		PLAYERS.clear();
	}

	static void forget(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static boolean worn(ServerPlayer p) {
		return EraFourCommon.wearing(p, SUIT) && !EndoSymSuit.running(p);
	}

	private static boolean ready(ServerPlayer p, float nanites, boolean big) {
		return !EndoSymArsenal.tooBig(p) && EraFourHold.free(p) && Nanites.can(p, nanites, big);
	}

	// ================================================================== always on

	/** Sound and fire do nothing to a whole, working suit. */
	private static boolean ignores(ServerPlayer p, DamageSource source) {
		boolean fire = source.is(DamageTypeTags.IS_FIRE), sound = source.is(DamageTypes.SONIC_BOOM);
		if (!fire && !sound || !whole(p)) {
			return false;
		}
		if (fire) {
			state(p).heard = HEAT;
			if (state(p).tuned == HEAT && p.tickCount % 10 == 0) {
				metal(p, 1f);
				Nanites.add(p, 4f);
			}
		}
		return true;
	}

	private static boolean whole(ServerPlayer p) {
		return EraFourCommon.wearing(p, SUIT) && IronManArmor.wearingFullSuit(p, SUIT) && !Nanites.empty(p, SUIT);
	}

	/** EMPs, blackouts and hacks run off it. */
	public static boolean immune(Player p) {
		return p instanceof ServerPlayer s && whole(s);
	}

	/** {@code Nanites.second}: it knits itself together even in a fight, faster with Extremis. */
	public static float mends(ServerPlayer p) {
		return IronManEnergy.maxIntegrity(SUIT) * (Extremis.active(p) ? 0.008f : 0.004f);
	}

	/** {@code EraFourHold.boost}: with Extremis in him it answers faster and hits harder. */
	static float extremis(ServerPlayer p) {
		return Extremis.active(p) && EraFourCommon.wearing(p, SUIT) ? 1.15f : 1f;
	}

	// ================================================================== weak point: the reactor

	private static void struck(ServerPlayer p, DamageSource source, float raw) {
		S s = state(p);
		int kind = kind(source);
		if (kind != 0) {
			s.heard = kind;
		}
		long now = p.level().getGameTime();
		if (raw < SHORT_DAMAGE || now < s.shortAgain || !onReactor(p, source)) {
			return;
		}
		s.shortUntil = now + SHORT_TICKS;
		s.shortAgain = now + SHORT_AGAIN_TICKS;
		IronManEnergy.jammed(p, SUIT, "message.projecthero.ironman.endo_sym.shorted");
		Vec3 c = reactor(p);
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.2, 0.25, 0.2, 0.3);
	}

	/** Is the reactor out for a moment ({@code IronManEnergy.brownedOut})? */
	public static boolean shorted(Player p) {
		if (PLAYERS.isEmpty() || p.level().isClientSide()) {
			return false;
		}
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.shortUntil > p.level().getGameTime();
	}

	private static Vec3 reactor(Player p) {
		double yaw = Math.toRadians(p.yBodyRot);
		return p.position().add(-Math.sin(yaw) * 0.16 * p.getScale(), p.getBbHeight() * 0.69, Math.cos(yaw) * 0.16 * p.getScale());
	}

	/** From the front, and right on it: where a projectile flew, or where the attacker was looking. */
	private static boolean onReactor(ServerPlayer p, DamageSource source) {
		Entity by = source.getDirectEntity();
		if (by == null) {
			return false;
		}
		Vec3 c = reactor(p), from, dir;
		if (by instanceof Projectile) {
			dir = by.getDeltaMovement();
			from = by.position().subtract(dir.scale(2));
		} else {
			dir = by.getLookAngle();
			from = by.getEyePosition();
		}
		if (dir.lengthSqr() < 1.0e-6) {
			return false;
		}
		dir = dir.normalize();
		double yaw = Math.toRadians(p.yBodyRot), along = c.subtract(from).dot(dir);
		return along > 0 && dir.x * -Math.sin(yaw) + dir.z * Math.cos(yaw) < -0.3 && from.add(dir.scale(along)).distanceTo(c) < SHORT_RADIUS * p.getScale();
	}

	// ================================================================== Tune In

	public static String kindName(int kind) {
		return KINDS[Math.max(0, Math.min(KINDS.length - 1, kind))];
	}

	/** What sort of energy {@code source} is, 0 = none (a fist, a sword, an arrow). */
	public static int kind(DamageSource source) {
		if (source.is(DamageTypeTags.IS_LIGHTNING)) {
			return LIGHTNING;
		}
		if (source.is(DamageTypeTags.IS_FIRE)) {
			return HEAT;
		}
		if (source.is(DamageTypeTags.IS_FREEZING)) {
			return COLD;
		}
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return BLAST;
		}
		String id = source.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse("");
		if (id.contains("lightning") || id.contains("electric") || id.contains("shock")) {
			return LIGHTNING;
		}
		if (id.contains("beam") || id.contains("laser") || id.contains("energy") || id.contains("light") || id.contains("repulsor")) {
			return BEAM;
		}
		return AntiMagic.isMagic(source) ? MAGIC : 0;
	}

	private static boolean tune(ServerPlayer p) {
		S s = state(p);
		if (s.heard == 0 || s.heard == s.tuned) {
			Nanites.say(p, s.heard == 0 ? "nothing_to_tune" : "tuned_already");
			return false;
		}
		s.tuned = s.heard;
		Nanites.say(p, "tuned", net.minecraft.network.chat.Component.translatable("hud.projecthero.ironman.endo_sym.kind." + kindName(s.tuned)));
		EraFourWorld.pop(p, p.position().add(0, 1.1, 0), 1.6, METAL);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 0.8f, 1.5f);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_SPREAD_A, 0.8f, 1.2f);
		return true;
	}

	/** {@code PlayerEndoSymTunedMixin}: before armour. What it is tuned in to is soaked up and becomes metal. */
	public static float soak(Player player, DamageSource source, float amount) {
		if (!(player instanceof ServerPlayer p) || amount <= 0f || !IronManDamage.absorbable(source)) {
			return amount;
		}
		S s = PLAYERS.get(p.getUUID());
		if (s == null || s.tuned == 0 || kind(source) != s.tuned || !whole(p)) {
			return amount;
		}
		float stopped = amount * TUNED_STOPS;
		metal(p, Math.min(20f, stopped * TUNED_METAL));
		Nanites.add(p, Math.min(80f, stopped * TUNED_NANITES));
		return amount - stopped;
	}

	// ================================================================== spare metal

	public static float metal(ServerPlayer p) {
		return p.getAttachedOrElse(ModAttachments.ENDO_SYM_METAL, 40f);
	}

	/** Adds (or takes) spare metal. */
	public static void metal(ServerPlayer p, float more) {
		p.setAttached(ModAttachments.ENDO_SYM_METAL, Math.max(0f, Math.min(METAL_MOST, metal(p) + more)));
	}

	/** Iron in the hand runs into the suit: one ingot, or with Shift as many as fit. */
	private static void eat(ServerPlayer p, ItemStack iron) {
		int n = p.isShiftKeyDown() ? Math.min(iron.getCount(), (int) Math.ceil((METAL_MOST - metal(p)) / METAL_PER_INGOT)) : 1;
		metal(p, n * METAL_PER_INGOT);
		iron.consume(n, p);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_CRAWL_B, 0.8f, 0.9f);
		p.serverLevel().sendParticles(EraFourEndoSym.LIQUID, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.3, 0.3, 0.3, 0);
	}

	// ================================================================== R, G and Z

	/** Shift+R: a thread to each of them ties it down; whatever magic was on it, or on its way, breaks. */
	private static boolean threads(ServerPlayer p) {
		List<LivingEntity> on = EraOneMk34Access.around(p, p.getEyePosition(), THREADS_RANGE).stream().filter(p::hasLineOfSight)
				.sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(THREADS_TARGETS).toList();
		if (on.isEmpty()) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!ready(p, THREADS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GRAB, THREADS_NANITES, THREADS_TICKS, Vec3.ZERO);
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity e : on) {
			ids.add(e.getId());
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, THREADS_DAMAGE);
			dispel(e);
			EraFourWorld.tendril(p, e, THREADS_TICKS, METAL);
		}
		for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(THREADS_RANGE), AntiMagic::isMagicProjectile)) {
			if (e instanceof Projectile q && q.getOwner() != p) {
				p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY(), e.getZ(), 10, 0.2, 0.2, 0.2, 0.1);
				e.discard();
			}
		}
		for (int t = 1; t < THREADS_TICKS; t++) {
			EraFourHold.after(p, SUIT, t, q -> {
				for (int id : ids) {
					if (q.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive() && e.distanceTo(q) < THREADS_RANGE * 2) {
						EraFourCommon.hold(e);
					}
				}
			});
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 14);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 0.7f, 1.6f);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.7f);
		return true;
	}

	private static void dispel(LivingEntity e) {
		for (MobEffectInstance i : List.copyOf(e.getActiveEffects())) {
			if (i.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL && !i.isInfiniteDuration()) {
				e.removeEffect(i.getEffect());
			}
		}
	}

	/** G: a jet behind the elbow, and straight through whatever armour is in the way. In the Hulkbuster Form both fists come down instead. */
	private static boolean elbow(ServerPlayer p) {
		if (grown(p)) {
			return slam(p);
		}
		if (!ready(p, 0f, false)) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, ELBOW_REACH);
		Vec3 look = p.getLookAngle();
		double far = t == null ? 3.0 : Math.max(0, t.distanceTo(p) - 1.6);
		EraOneMk34Access.launch(p, new Vec3(look.x, Math.max(-0.2, look.y * 0.6), look.z).scale(0.25 + far * 0.28));
		EraFourCommon.form(p, NaniteForm.ELBOW, 0f, ELBOW_HIT_AT + 9, Vec3.ZERO);
		EraFourHold.busy(p, ELBOW_HIT_AT + 3);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 0.9f, 1.3f);
		int id = t == null ? -1 : t.getId();
		EraFourHold.after(p, SUIT, ELBOW_HIT_AT, q -> {
			LivingEntity e = q.serverLevel().getEntity(id) instanceof LivingEntity l && l.isAlive() && l.distanceTo(q) < 4.5 ? l : EraOneMk34Access.target(q, 4.0);
			if (e == null || !pierce(q, e, ELBOW_DAMAGE)) {
				return;
			}
			EraOneMk34Access.shove(e, q.position(), 1.3, 0.35);
			Vec3 c = EraOneMk34Access.centre(e);
			q.serverLevel().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 24, 0.3, 0.4, 0.3, 0.5);
			EraOneMk34Access.sound(q, IronManSounds.CLAP_CLANG, 1.1f, 0.9f);
		});
		return true;
	}

	/** One hit that no armour stops. */
	static boolean pierce(ServerPlayer p, LivingEntity e, float damage) {
		DamageSource s = new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PIERCE), p);
		return AbilityHelpers.hurtBurst(p, e, s, damage * EraFourHold.boost(p));
	}

	/** Shift+G: tendrils go in; two seconds later they come out again, all of them at once. */
	private static boolean insideOut(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, INSIDE_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!ready(p, INSIDE_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GRAB, INSIDE_NANITES, 14, Vec3.ZERO);
		EraFourWorld.tendril(p, t, 12, METAL);
		EraFourWorld.smother(p, t, INSIDE_TICKS, METAL, false);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 12);
		EraOneMk34Access.sound(p, SoundEvents.SLIME_ATTACK, 1.0f, 0.5f);
		int id = t.getId();
		for (int i = 8; i < INSIDE_TICKS; i += 8) {
			EraFourHold.after(p, SUIT, i, q -> {
				if (q.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive()) {
					EraOneMk34Access.soundAt(q.serverLevel(), e.position(), SoundEvents.SLIME_SQUISH_SMALL, 0.8f, 0.6f);
				}
			});
		}
		EraFourHold.after(p, SUIT, INSIDE_TICKS, q -> burst(q, id));
		return true;
	}

	private static void burst(ServerPlayer p, int id) {
		if (!(p.serverLevel().getEntity(id) instanceof LivingEntity e) || !e.isAlive()) {
			return;
		}
		Vec3 c = EraOneMk34Access.centre(e);
		boolean machine = MachineHack.machine(e);
		EraOneMk34Access.hit(p, e, machine ? INSIDE_DAMAGE * 2 : INSIDE_DAMAGE);
		for (LivingEntity o : EraOneMk34Access.around(p, c, INSIDE_RADIUS)) {
			if (o != e) {
				EraOneMk34Access.hit(p, o, INSIDE_SPLASH);
			}
		}
		Nanites.use(p, INSIDE_USES);
		EraFourWorld.pop(p, c, 2.4, METAL);
		p.serverLevel().sendParticles(EraFourEndoSym.LIQUID, c.x, c.y, c.z, 50, 0.6, 0.8, 0.6, 0);
		p.serverLevel().sendParticles(machine ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT, c.x, c.y, c.z, 30, 0.3, 0.5, 0.3, 0.4);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.TRIDENT_HIT_GROUND, 1.2f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.SLIME_BLOCK_BREAK, 1.2f, 0.6f);
	}

	private static Vec3 aim(ServerPlayer p, Vec3 from, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		return (t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, range)).subtract(from).normalize();
	}

	private static boolean rockets(ServerPlayer p) {
		if (!ready(p, ROCKETS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.RACKS, ROCKETS_NANITES, 10 + ROCKETS * 2 + NaniteForm.GROW_TICKS, Vec3.ZERO);
		EraFourHold.busy(p, 6 + ROCKETS * 2);
		for (int i = 0; i < ROCKETS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 5 + i * 2, q -> rocket(q, n));
		}
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 0.9f, 1.2f);
		return true;
	}

	private static void rocket(ServerPlayer p, int n) {
		List<LivingEntity> on = EraOneMk34Access.frontTargets(p, ROCKET_RANGE, 16).stream().filter(p::hasLineOfSight).limit(ROCKETS).toList();
		Vec3 look = p.getLookAngle(), right = EraOneMk34Access.rightOf(p, look);
		int side = n % 2 == 0 ? 1 : -1;
		Vec3 from = p.getEyePosition().add(right.scale(side * 0.55)).add(0, 0.3, 0);
		Vec3 dir = aim(p, from, ROCKET_RANGE).add(right.scale(side * 0.16)).add(0, 0.2 + 0.05 * (n % 3), 0).normalize();
		var m = EraOneMk34Access.missile(p, from, dir, 1.5, ROCKET_DAMAGE, ROCKET_SPLASH, 1.8f).withExactBlast().withoutTerrain().withSmallFlash().ignoringIframes();
		EraOneMk34Access.spawn(p, on.isEmpty() ? m : m.withTarget(on.get(n % on.size())).withFilter());
		p.serverLevel().sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.02);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_POD, 0.6f, 1.1f + 0.05f * n);
	}

	private static boolean tasersStart(ServerPlayer p) {
		if (!ready(p, TASERS_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.TASERS, TASERS_NANITES, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 0.9f, 1.2f);
		return true;
	}

	private static boolean tasersTick(ServerPlayer p, int age) {
		if (age >= TASERS_MOST_TICKS || !EraFourHold.draw(p, SUIT, TASERS_ID)) {
			return false;
		}
		if (age % TASERS_EVERY != 0) {
			return true;
		}
		List<LivingEntity> on = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), TASERS_RANGE, 40.0).stream().filter(p::hasLineOfSight).limit(TASERS_TARGETS).toList();
		for (LivingEntity e : on) {
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, TASER_DAMAGE);
			EraFourExtremis.stun(p, e, TASERS_EVERY + 4, 4);
			EraFourWorld.arc(p, p, e, TASERS_EVERY, true);
		}
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 0.6f, on.isEmpty() ? 1.7f : 1.3f);
		return true;
	}

	private static boolean tasersEnd(ServerPlayer p, int age) {
		EraFourCommon.form(p, NaniteForm.TASERS, TASERS_NANITES, NaniteForm.GROW_TICKS + 1, Vec3.ZERO);
		return true;
	}

	// ================================================================== the wheel

	/** Whoever is on the crosshair, friend or enemy. */
	private static LivingEntity anyone(ServerPlayer p, double range) {
		Vec3 a = p.getEyePosition(), look = p.getLookAngle();
		double best = EraOneMk34Access.wallDistance(p, a, look, range);
		LivingEntity on = null;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, a.add(look.scale(range))).inflate(1.5), e -> e != p && e.isAlive() && !e.isSpectator())) {
			var hit = e.getBoundingBox().inflate(0.35).clip(a, a.add(look.scale(range)));
			double d = hit.map(a::distanceTo).orElse(e.getBoundingBox().contains(a) ? 0.0 : 999.0);
			if (d < best) {
				best = d;
				on = e;
			}
		}
		return on;
	}

	static boolean shell(ServerPlayer p) {
		LivingEntity t = anyone(p, SHELL_RANGE);
		if (t == null) {
			Nanites.say(p, "no_target");
			return false;
		}
		if (!ready(p, SHELL_NANITES, false)) {
			return false;
		}
		boolean enemy = HeroTargets.canHarm(p, t);
		int ticks = enemy ? SHELL_ENEMY_TICKS : SHELL_FRIEND_TICKS, id = t.getId();
		Nanites.borrow(p, "shell", SHELL_NANITES);
		EraFourHold.after(p, SUIT, ticks, q -> Nanites.giveBack(q, "shell"));
		EraFourWorld.tendril(p, t, 8, METAL);
		EraFourWorld.smother(p, t, ticks, METAL, false);
		if (enemy) {
			EraOneMk34Access.hit(p, t, SHELL_DAMAGE);
			for (int i = 1; i < ticks; i++) {
				EraFourHold.after(p, SUIT, i, q -> {
					if (q.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive()) {
						EraFourCommon.hold(e);
					}
				});
			}
		} else {
			t.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 2, false, false, true), p);
			t.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 3, false, false, true), p);
			t.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks, 0, false, false, true), p);
			t.clearFire();
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_SPREAD_A, 1.0f, 0.9f);
		return true;
	}

	static boolean twin(ServerPlayer p) {
		S s = state(p);
		if (s.twin > 0 || !ready(p, DOUBLE_NANITES, false)) {
			return false;
		}
		Vec3 f = EraOneMk1Moves.flatLook(p), side = EraOneMk34Access.rightOf(p, f);
		EndoSymDouble body = EndoSymDouble.spawn(p, EraOneMk34Access.groundAt(p, p.position().add(side.scale(1.4)).add(0, 0.5, 0)), DOUBLE_TICKS, DOUBLE_DAMAGE);
		s.body = body.getUUID();
		s.twin = DOUBLE_TICKS;
		Nanites.borrow(p, "double", DOUBLE_NANITES);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 12);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_SPREAD_A, 1.0f, 0.7f);
		return true;
	}

	private static void untwin(ServerPlayer p, S s) {
		s.twin = 0;
		Nanites.giveBack(p, "double");
		if (s.body != null && p.serverLevel().getEntity(s.body) instanceof EndoSymDouble d) {
			d.melt();
		}
		s.body = null;
	}

	private static boolean spare(ServerPlayer p, float needs) {
		if (metal(p) >= needs) {
			return true;
		}
		Nanites.say(p, "no_metal", (int) Math.ceil(needs));
		EraOneMk34Access.sound(p, IronManSounds.POWER_FAIL, 0.5f, 1.4f);
		return false;
	}

	private static boolean cannonsStart(ServerPlayer p) {
		if (!ready(p, 0f, false) || !spare(p, 8f)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.TWIN_CANNONS, 0f, 0, Vec3.ZERO);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.0f, 0.8f);
		return true;
	}

	private static boolean cannonsTick(ServerPlayer p, int age) {
		if (age >= CANNONS_MOST_TICKS) {
			return false;
		}
		if (age < CANNONS_SPIN || age % CANNONS_EVERY != 0) {
			return true;
		}
		if (metal(p) < CANNONS_METAL) {
			Nanites.say(p, "no_metal", 8);
			return false;
		}
		metal(p, -CANNONS_METAL);
		S s = state(p);
		s.cannonLeft = !s.cannonLeft;
		Vec3 from = s.cannonLeft ? EraOneMk34Access.leftPalm(p) : EraOneMk34Access.palm(p), dir = aim(p, from, CANNONS_RANGE);
		EraFourWorld.bolt(p, from.add(dir.scale(0.8)), dir, 2.4, CANNONS_RANGE, CANNON_DAMAGE, CANNON_DAMAGE * 0.4f, 1.6, 0.26f, EndoSymArsenal.RED);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 0.6f, s.cannonLeft ? 1.5f : 1.35f);
		return true;
	}

	private static boolean cannonsEnd(ServerPlayer p, int age) {
		EraFourCommon.form(p, NaniteForm.TWIN_CANNONS, 0f, NaniteForm.GROW_TICKS + 1, Vec3.ZERO);
		return age >= CANNONS_SPIN;
	}

	// ================================================================== the Hulkbuster Form

	/** Any of the big body is there. */
	public static boolean big(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.big != 0;
	}

	/** It is finished and can fight. */
	public static boolean grown(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.big > 0 && p.level().getGameTime() - s.since >= EndoSymState.GROW;
	}

	/** V on it: grows, and V again: back to a man's size. */
	static boolean buster(ServerPlayer p) {
		S s = state(p);
		if (s.big > 0) {
			if (grown(p)) {
				shrink(p, s);
			}
			return false;
		}
		var suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT);
		if (s.big < 0 || !EraFourHold.free(p) || Nanites.empty(p, SUIT) || !IronManEraOne.canPayAmount(p, suit, BUSTER_ENERGY) || !spare(p, BUSTER_NEEDS)) {
			return false;
		}
		double k = BUSTER_SCALE / p.getScale();
		AABB b = p.getBoundingBox();
		AABB room = new AABB(b.getCenter().x - b.getXsize() * k / 2, b.minY + 0.6, b.getCenter().z - b.getZsize() * k / 2, b.getCenter().x + b.getXsize() * k / 2, b.minY + b.getYsize() * k,
				b.getCenter().z + b.getZsize() * k / 2);
		if (!p.level().noCollision(p, room)) {
			Nanites.say(p, "no_room");
			return false;
		}
		IronManEraOne.payAmount(p, suit, BUSTER_ENERGY);
		EraFourCommon.unform(p);
		s.big = 1;
		s.since = p.level().getGameTime();
		EraFourHold.busy(p, EndoSymState.GROW);
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_SPREAD_A, 1.2f, 0.5f);
		EraFourHold.after(p, SUIT, 58, q -> EraOneMk34Access.sound(q, IronManSounds.CLAP_CLANG, 1.0f, 0.5f));
		EraFourHold.after(p, SUIT, EndoSymState.GROW - 2, q -> pound(q, LAND_RADIUS, LAND_DAMAGE)); // it beats the ground once it is there
		return false; // (paid; and the cooldown starts when it is gone)
	}

	private static void shrink(ServerPlayer p, S s) {
		s.big = -1;
		s.since = p.level().getGameTime();
		EraOneMk34Access.sound(p, IronManSuitUpSounds.NANO_CRAWL_A, 1.2f, 0.6f);
		TonyStark.triggerCooldown(p, SUIT, ArmourySpec.W_ES_BUSTER, BUSTER_COOLDOWN_TICKS);
	}

	private static boolean slam(ServerPlayer p) {
		if (!EraFourHold.free(p)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.BIG_SLAM, 0f, SLAM_TICKS, Vec3.ZERO);
		EraFourHold.busy(p, SLAM_HIT_AT + 5);
		EraFourHold.after(p, SUIT, SLAM_HIT_AT, q -> pound(q, SLAM_RADIUS, SLAM_DAMAGE));
		return true;
	}

	private static void pound(ServerPlayer p, double radius, float damage) {
		Vec3 at = EraOneMk34Access.groundAt(p, p.position());
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), radius)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, damage)) {
				EraOneMk34Access.shove(e, at, 0.9, 0.55);
			}
		}
		EraOneMk34Access.groundRing(p.serverLevel(), at, radius, 48);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.3f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.ANVIL_LAND, 0.5f, 0.5f);
	}

	private static void set(ServerPlayer p, net.minecraft.core.Holder<Attribute> a, double v, AttributeModifier.Operation op) {
		var i = p.getAttribute(a);
		if (i == null) {
			return;
		}
		AttributeModifier was = i.getModifier(BIG);
		if (v == 0) {
			if (was != null) {
				i.removeModifier(BIG);
			}
		} else if (was == null || Math.abs(was.amount() - v) > 1.0e-4) {
			i.addOrUpdateTransientModifier(new AttributeModifier(BIG, v, op));
		}
	}

	private static void bigTick(ServerPlayer p, S s) {
		int age = (int) (p.level().getGameTime() - s.since);
		if (s.big < 0 && age >= EndoSymState.SHRINK) {
			s.big = 0;
		}
		if (s.big > 0 && age >= EndoSymState.GROW && p.tickCount % 5 == 0) {
			metal(p, -BUSTER_PER_SECOND / 4f);
			if (metal(p) <= 0f || Nanites.empty(p, SUIT)) {
				Nanites.say(p, "buster_empty");
				shrink(p, s);
			}
		}
		// the hit box grows while the metal swells (ticks 26 to 58), and goes back at once
		double k = s.big > 0 ? Math.max(0, Math.min(1, (age - 26) / 32.0)) : s.big < 0 ? Math.max(0, 1 - age / 16.0) : 0;
		boolean on = s.big > 0 && age >= EndoSymState.GROW;
		set(p, Attributes.SCALE, (BUSTER_SCALE - 1) * k, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(p, Attributes.ATTACK_DAMAGE, on ? BUSTER_FISTS : 0, AttributeModifier.Operation.ADD_VALUE);
		set(p, Attributes.ENTITY_INTERACTION_RANGE, on ? 1.5 : 0, AttributeModifier.Operation.ADD_VALUE);
		set(p, Attributes.ATTACK_KNOCKBACK, on ? 1.0 : 0, AttributeModifier.Operation.ADD_VALUE);
		set(p, Attributes.KNOCKBACK_RESISTANCE, s.big != 0 ? 0.8 : 0, AttributeModifier.Operation.ADD_VALUE);
		set(p, Attributes.STEP_HEIGHT, on ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
		set(p, Attributes.MOVEMENT_SPEED, on ? -0.2 : s.big > 0 ? -0.85 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		if (on) { // coming down hard hurts what it lands on
			if (p.onGround()) {
				if (s.fell > 3.5) {
					pound(p, LAND_RADIUS, LAND_DAMAGE);
				}
				s.fell = 0;
			} else {
				s.fell = p.getAbilities().flying ? 0 : Math.max(s.fell, p.fallDistance);
			}
		}
	}

	private static void small(ServerPlayer p) {
		for (var a : List.of(Attributes.SCALE, Attributes.ATTACK_DAMAGE, Attributes.ENTITY_INTERACTION_RANGE, Attributes.ATTACK_KNOCKBACK, Attributes.KNOCKBACK_RESISTANCE, Attributes.STEP_HEIGHT,
				Attributes.MOVEMENT_SPEED)) {
			set(p, a, 0, AttributeModifier.Operation.ADD_VALUE);
		}
	}

	// ================================================================== tick

	/** The body has no nanites left, or the suit is off. */
	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			untwin(p, s);
			Nanites.giveBack(p, "shell");
			if (s.big != 0) {
				s.big = 0;
				small(p);
			}
		}
	}

	static void tick(ServerPlayer p) {
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			if (PLAYERS.containsKey(p.getUUID())) {
				release(p);
				forget(p);
			}
			if (p.hasAttached(ModAttachments.ENDO_SYM_STATE)) {
				p.removeAttached(ModAttachments.ENDO_SYM_STATE);
			}
			return;
		}
		S s = state(p);
		if (s.twin > 0 && --s.twin == 0) {
			untwin(p, s);
		}
		if (s.big != 0) {
			bigTick(p, s);
		}
		if (p.isOnFire() && whole(p)) {
			p.clearFire();
		}
		EndoSymState now = new EndoSymState(!IronManIntegrity.outOfCombat(p), Math.round(metal(p)), s.tuned, s.big, s.big == 0 ? 0L : s.since);
		if (!now.equals(p.getAttached(ModAttachments.ENDO_SYM_STATE))) {
			p.setAttached(ModAttachments.ENDO_SYM_STATE, now);
		}
	}
}
