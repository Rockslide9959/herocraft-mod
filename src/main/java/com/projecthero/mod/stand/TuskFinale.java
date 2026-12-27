package com.projecthero.mod.stand;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.stand.data.SpinCharge;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskFinaleLook;
import com.projecthero.mod.stand.data.TuskLook;
import com.projecthero.mod.stand.entity.TuskNailEntity;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 Tusk Act 4's ultimate, <b>Infinite Rotation</b> (Shift+Z; it replaces Golden Spin). The user: "player charges and fires a nail and
 * if it hits the target then tusk flies from the player to the target and grabs them and holds them by the neck and forcing them onto their
 * knees as tusk goes stares down at their face. Tusk then throws them into the air and barrage them for 200 punches into the air shouting
 * ora, after that the target falls onto the ground and tusk keeps punching them into ground creating a large crater shouting ora. He then
 * lands one final punch exploding in spin energy. This move deals 200 damage from the punches. and then gives the target a spin charged
 * effect until they die, every 5 seconds target takes 30 damage until they die or player shoots them with a golden rectangle which is the
 * only way to end it ... Target shouldnt be able to do anything or die before the move ends."
 *
 * <ul>
 *   <li><b>Hold Shift+Z</b> to charge (at least {@link #TAP} ticks), let go to fire; at {@link #MAX_CHARGE} it fires by itself. It costs a
 *       full Stamina bar and has a 3 minute cooldown, spent on the shot, hit or miss (the user's answers).</li>
 *   <li><b>Tap Shift+Z</b>: a Golden Rectangle nail. On whoever carries your own Spin Charge it ends it; it is the only thing that does.</li>
 *   <li>The scene's timeline is {@link TuskFinaleLook}; the victim (a boss too, the user's choice) is held still, its own tick paused (a mob) or
 *       its keys and camera taken (a player), and kept at 1 health until the last punch. The caster can't be hurt and stays put.</li>
 * </ul>
 */
public final class TuskFinale {
	public static final float COST = StandConfig.STAMINA_MAX;
	public static final int COOLDOWN = 3 * 60 * 20;
	/** Let go before this: a Golden Rectangle shot. Held this long: the charge has begun. */
	public static final int TAP = 8;
	/** Held this long, the nail leaves by itself. */
	public static final int MAX_CHARGE = 50;

	/** 200 punches in the air at 0.36, 16 into the ground at 1.5, the last 24: 120 in all (the user's number; it was 200 until the retune). */
	public static final int AIR_PUNCHES = 200, GROUND_PUNCHES = 16;
	public static final float AIR_HIT = 0.36f, GROUND_HIT = 1.5f, FINAL_HIT = 24f, TOTAL = AIR_PUNCHES * AIR_HIT + GROUND_PUNCHES * GROUND_HIT + FINAL_HIT;

	/** The Spin Charge: 8 every 5 s until death, each tick also 2 s of Slowness II, Weakness I and Nausea (the user's numbers after the retune). */
	public static final int CURSE_EVERY = 100;
	public static final float CURSE_DAMAGE = 8f;
	public static final int CURSE_EFFECT_TICKS = 40;

	public static final float RECT_COST = 10f, RECT_DAMAGE = 12f;
	public static final int RECT_COOLDOWN = 100;

	public static final double LEASH = 128.0;

	public static final ResourceKey<DamageType> FINALE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("tusk_finale"));
	public static final ResourceKey<DamageType> CHARGE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("spin_charge"));

	/** The status effect players see (a marker: the attachment is what counts, and puts it back if anything takes it off). */
	public static final Holder<MobEffect> SPIN_CHARGED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectHeroMod.id("spin_charged"),
			new Marker(0xF2C230));

	private static final class Marker extends MobEffect {
		Marker(int colour) {
			super(MobEffectCategory.HARMFUL, colour);
		}

		@Override
		public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
			return false;
		}
	}

	private static final class Charging {
		long start;
		boolean decided, ult;
	}

	private static final class Scene {
		final UUID caster, target;
		final ResourceKey<Level> dim;
		final TuskFinaleLook look;
		/** Damage dealt (the sum of the punches) and what could not land yet (the 1-health floor, armour a boss ignores). */
		float dealt, owed;
		int done = -1;
		boolean released;
		final Set<Long> dug = new HashSet<>();

		Scene(UUID caster, UUID target, ResourceKey<Level> dim, TuskFinaleLook look) {
			this.caster = caster;
			this.target = target;
			this.dim = dim;
			this.look = look;
		}
	}

	private static final Map<UUID, Charging> CHARGES = new ConcurrentHashMap<>();
	/** By caster. */
	private static final Map<UUID, Scene> SCENES = new ConcurrentHashMap<>();
	/** Victim -> caster, while it is held. */
	private static final Map<UUID, UUID> HELD = new ConcurrentHashMap<>();

	private TuskFinale() {
	}

	/** Class load: the effect, and the hooks that keep the victim alive and the caster unhurt. */
	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!HELD.containsKey(entity.getUUID()) || killCommand(source)) {
				return true;
			}
			entity.setHealth(1f); // the move isn't over: on the brink, not dead
			return false;
		});
		// the caster, and the horse he stays in the saddle of for the whole scene, can't be hurt until it ends
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> killCommand(source) || !SCENES.containsKey(entity.getUUID())
				&& !(entity.getFirstPassenger() instanceof Player rider && SCENES.containsKey(rider.getUUID())));
	}

	private static boolean killCommand(DamageSource source) {
		return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	static void clearSessionState() {
		CHARGES.clear();
		SCENES.clear();
		HELD.clear();
	}

	static void forget(UUID id) {
		CHARGES.remove(id);
		Scene s = SCENES.remove(id);
		if (s != null) {
			HELD.remove(s.target);
		}
	}

	// ---------------------------------------------------------------- queries

	/** The scene on a caster, never null. Client-safe. */
	public static TuskFinaleLook look(Entity e) {
		TuskFinaleLook l = e.getAttachedOrElse(ModAttachments.TUSK_FINALE, TuskFinaleLook.NONE);
		return l == null ? TuskFinaleLook.NONE : l;
	}

	/** Caught in a scene or casting one (server): no keys, attacks, items or blocks. */
	public static boolean locked(Entity e) {
		return !SCENES.isEmpty() && (HELD.containsKey(e.getUUID()) || SCENES.containsKey(e.getUUID()));
	}

	/** A held creature (not a player) skips its own tick: no AI, no attacks, no gravity (nor suffocating in its crater after the last punch). */
	public static boolean holdsTick(Entity e) {
		if (SCENES.isEmpty() || e instanceof Player || !e.isAlive()) {
			return false;
		}
		if (HELD.containsKey(e.getUUID())) {
			return true;
		}
		for (Scene s : SCENES.values()) {
			if (s.target.equals(e.getUUID())) {
				return true;
			}
		}
		return false;
	}

	/** Is this creature being held by a scene? (tests) */
	public static boolean held(Entity e) {
		return HELD.containsKey(e.getUUID());
	}

	/** Is this player in the middle of casting one? */
	public static boolean casting(ServerPlayer p) {
		return SCENES.containsKey(p.getUUID());
	}

	/** The damage a scene has dealt so far (tests). */
	public static float dealt(ServerPlayer p) {
		Scene s = SCENES.get(p.getUUID());
		return s == null ? -1f : s.dealt;
	}

	public static SpinCharge charge(LivingEntity e) {
		return e.getAttached(ModAttachments.SPIN_CHARGE);
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	/** A sound everyone in range hears: the ultimate is meant to be seen. */
	private static void sound(ServerLevel level, Vec3 at, SoundEvent e, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, e, SoundSource.PLAYERS, volume, pitch);
	}

	private static void fx(ServerLevel level, int kind, Vec3 at, Vec3 dir, float size) {
		TuskMoves.fx(level, kind, at, dir, size);
	}

	// ---------------------------------------------------------------- Shift+Z: charge, or tap

	/** Shift+Z went down: the finger starts to glow. */
	public static void press(ServerPlayer p) {
		if (SCENES.containsKey(p.getUUID()) || CHARGES.containsKey(p.getUUID()) || TuskAct4.busy(p)) {
			return;
		}
		Charging c = new Charging();
		c.start = p.level().getGameTime();
		CHARGES.put(p.getUUID(), c);
		Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_CHARGE, c.start, 1));
	}

	/** Shift+Z came up: a tap is a Golden Rectangle nail, a charge fires the ultimate. */
	public static void release(ServerPlayer p) {
		Charging c = CHARGES.remove(p.getUUID());
		if (c == null) {
			return;
		}
		long held = p.level().getGameTime() - c.start;
		if (held < TAP) {
			rectangle(p);
		} else if (c.ult) {
			fire(p);
		} else {
			Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
		}
	}

	/** Holding a charge (from {@link TuskMoves#tick}), and a scene running. */
	public static void tick(ServerPlayer p, long now) {
		Charging c = CHARGES.get(p.getUUID());
		if (c != null) {
			long held = now - c.start;
			if (held < 0 || held > MAX_CHARGE + 20) {
				CHARGES.remove(p.getUUID());
			} else if (held >= TAP && !c.decided) {
				c.decided = true;
				c.ult = canFire(p);
				if (c.ult) {
					sound(level(p), p.getEyePosition(), StandSounds.TUSK_INFINITE, 0.9f, 0.6f);
					sound(level(p), p.getEyePosition(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.6f);
				} else {
					Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
				}
			} else if (c.ult && held >= MAX_CHARGE) {
				CHARGES.remove(p.getUUID());
				fire(p);
			} else if (c.ult && held % 6 == 0) {
				sound(level(p), p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 0.6f + held * 0.02f);
				fx(level(p), StandFxPayload.SPIRAL, p.getEyePosition().add(p.getLookAngle().scale(0.6)), p.getLookAngle(), 0.4f + held * 0.02f);
			}
		}
		tickScene(p, now);
	}

	/**
	 * v0.18.3 (user: "tusk and spin ultimates can only be used when on horseback"): in the saddle of a horse, donkey, mule, or skeleton or
	 * zombie horse. Llamas and camels don't count.
	 */
	public static boolean mounted(Player p) {
		Entity v = p.getVehicle();
		return v instanceof AbstractHorse && !(v instanceof Llama) && !(v instanceof Camel);
	}

	/** On horseback, off cooldown, a full Stamina bar: say why not. */
	private static boolean canFire(ServerPlayer p) {
		if (!mounted(p)) {
			Stands.say(p, "message.projecthero.tusk.needs_horse", ChatFormatting.GRAY);
			return false;
		}
		if (!Stands.ready(p, StandMove.TUSK_INFINITE_ROTATION)) {
			Stands.say(p, "message.projecthero.stand.cooldown", ChatFormatting.GRAY, (Stands.cooldownRemaining(p, StandMove.TUSK_INFINITE_ROTATION) + 19) / 20);
			return false;
		}
		if (Stands.state(p).stamina + 1.0e-3f < COST && !TimeStop.isCaster(p)) {
			Stands.say(p, "message.projecthero.tusk.full_stamina", ChatFormatting.GRAY);
			return false;
		}
		return true;
	}

	/** The nail leaves: a full bar and the cooldown are spent now, whether it hits or not. */
	public static void fire(ServerPlayer p) {
		if (!mounted(p)) { // on foot it refuses: nothing spent, no cooldown
			Stands.say(p, "message.projecthero.tusk.needs_horse", ChatFormatting.GRAY);
			Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
			return;
		}
		if (!TuskMoves.start(p, StandMove.TUSK_INFINITE_ROTATION, COST, 1)) {
			Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
			return;
		}
		long now = p.level().getGameTime();
		TuskMoves.finish(p, StandMove.TUSK_INFINITE_ROTATION, COOLDOWN, StandState.ANIM_TUSK_SPIN);
		Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_SPIN, now - TuskMoves.FOCUS_CHARGE, 1));
		Vec3 look = p.getLookAngle(), from = p.getEyePosition().add(look.scale(0.3));
		TuskNailEntity nail = TuskMoves.fire(p, from, look.scale(TuskMoves.NAIL_SPEED * 1.3), 4, TuskNailEntity.SPIN, 0, 0f);
		LivingEntity t = StarPlatinum.aimed(p, 64.0);
		if (t != null) {
			nail.home(t, 0.3);
		}
		sound(level(p), p.getEyePosition(), StandSounds.TUSK_GOLDEN, 1.2f, 0.6f);
		sound(level(p), p.getEyePosition(), StandSounds.TUSK_NAIL, 1.0f, 0.7f);
	}

	/** A tap: the Golden Rectangle nail. */
	static void rectangle(ServerPlayer p) {
		if (!TuskMoves.start(p, StandMove.GOLDEN_RECTANGLE, RECT_COST, 1)) {
			Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
			return;
		}
		long now = p.level().getGameTime();
		TuskMoves.finish(p, StandMove.GOLDEN_RECTANGLE, RECT_COOLDOWN, StandState.ANIM_FLICK);
		Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_FOCUS, now - TuskMoves.FOCUS_CHARGE, 1));
		Vec3 look = p.getLookAngle(), from = p.getEyePosition().add(look.scale(0.3));
		TuskNailEntity nail = TuskMoves.fire(p, from, look.scale(TuskMoves.NAIL_SPEED * 1.2), 4, TuskNailEntity.RECTANGLE, 0, RECT_DAMAGE);
		LivingEntity t = StarPlatinum.aimed(p, 48.0);
		if (t != null) {
			nail.home(t, 0.25);
		}
		sound(level(p), p.getEyePosition(), StandSounds.TUSK_GOLDEN, 0.9f, 1.3f);
	}

	/** A Golden Rectangle nail hit {@code t}: your own Spin Charge on it ends; anything else takes a nail. */
	public static void rectangleHit(ServerPlayer p, TuskNailEntity nail, LivingEntity t) {
		SpinCharge c = charge(t);
		Vec3 centre = t.getBoundingBox().getCenter();
		if (c != null && c.caster().equals(p.getUUID())) {
			end(t);
			fx(level(p), StandFxPayload.GOLDEN_HIT, centre, centre.subtract(p.getEyePosition()), 2.2f);
			fx(level(p), StandFxPayload.SPIRAL, centre, new Vec3(0, 1, 0), 3f);
			sound(level(p), centre, SoundEvents.BEACON_DEACTIVATE, 1.0f, 1.4f);
			sound(level(p), centre, StandSounds.TUSK_GOLDEN, 1.0f, 1.6f);
			p.displayClientMessage(Component.translatable("message.projecthero.tusk.charge_ended", t.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
			if (t instanceof ServerPlayer sp) {
				sp.displayClientMessage(Component.translatable("message.projecthero.tusk.charge_lifted").withStyle(ChatFormatting.GOLD), true);
			}
			return;
		}
		if (c != null) {
			Stands.say(p, "message.projecthero.tusk.charge_not_yours", ChatFormatting.GRAY);
		}
		Vec3 v = nail.getDeltaMovement();
		Vec3 dir = v.lengthSqr() < 1.0e-4 ? Vec3.ZERO : v.normalize();
		fx(level(p), StandFxPayload.NAIL_HIT, centre, dir.scale(-1), 4.5f);
		if (StandCombat.hit(p, t, nail.damage, dir.scale(0.25), p.damageSources().source(TuskMoves.PIERCING, nail, p))) {
			Tusk.hitXp(p, t, nail.damage);
		}
	}

	/** Ends the Spin Charge on {@code t} (the caster's Golden Rectangle, or a command). */
	public static void end(LivingEntity t) {
		t.removeAttached(ModAttachments.SPIN_CHARGE);
		t.removeEffect(SPIN_CHARGED);
	}

	// ---------------------------------------------------------------- the scene

	/** The ultimate's nail landed on {@code t}. */
	public static void landed(ServerPlayer p, LivingEntity t) {
		if (!t.isAlive() || !StandCombat.isTarget(p, t) || HELD.containsKey(t.getUUID()) || SCENES.containsKey(t.getUUID()) || SCENES.containsKey(p.getUUID())
				|| TimeStop.frozen(t)) {
			return;
		}
		start(p, t);
	}

	/** Starts the scene on {@code t} (public for the tests and the film harness). */
	public static void start(ServerPlayer p, LivingEntity t) {
		ServerLevel level = level(p);
		long now = level.getGameTime();
		t.stopRiding();
		t.ejectPassengers();
		t.stopUsingItem();
		if (t instanceof ServerPlayer sp) {
			sp.closeContainer();
		}
		Vec3 hit = t.position();
		Vec3 ground = floor(level, t, hit.add(0, 0.4, 0), 6.0);
		Vec3 anchor = ground != null ? ground : hit;
		Vec3 to = p.position().subtract(anchor);
		to = new Vec3(to.x, 0, to.z);
		if (to.lengthSqr() < 1.0e-4) {
			Vec3 l = p.getLookAngle();
			to = new Vec3(-l.x, 0, -l.z);
		}
		to = to.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : to.normalize();
		float yaw = (float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
		float w = t.getBbWidth(), h = t.getBbHeight();
		// as high as there is room for, up to about seven blocks over its head
		double want = 7.0 + h * 0.5;
		BlockHitResult roof = level.clip(new ClipContext(anchor.add(0, h + 0.1, 0), anchor.add(0, h + want + 2.0, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, t));
		double room = roof.getType() == HitResult.Type.MISS ? want + 2.0 : roof.getLocation().y - anchor.y - h;
		float height = (float) Mth.clamp(room - 1.0, 1.5, want);
		float depth = ground == null ? 0f : craterDepth(p, level, anchor, (float) Math.min(3.0, 1.7 + w * 0.3));
		TuskFinaleLook look = new TuskFinaleLook(t.getId(), now, hit, anchor, p.position(), yaw, height, w, h, depth);
		Scene s = new Scene(p.getUUID(), t.getUUID(), level.dimension(), look);
		SCENES.put(p.getUUID(), s);
		HELD.put(t.getUUID(), p.getUUID());
		p.setAttached(ModAttachments.TUSK_FINALE, look);
		CHARGES.remove(p.getUUID());
		StarPlatinum.stopBarrage(p);
		Tusk.stopGlide(p);
		if (!Stands.summoned(p)) {
			Stands.summon(p);
		}
		Stands.breakPose(p);
		Stands.markCombat(p);
		sound(level, p.getEyePosition(), StandSounds.TUSK_GOLDEN, 1.5f, 0.5f);
		sound(level, hit, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.2f, 0.8f);
	}

	/** How deep the crater may go: down the column under the victim, as far as the blocks may be broken (0: no block damage here). */
	private static float craterDepth(ServerPlayer p, ServerLevel level, Vec3 anchor, float max) {
		if (!AbilityHelpers.canGrief() || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			return 0f;
		}
		BlockPos top = BlockPos.containing(anchor.x, anchor.y - 0.5, anchor.z);
		int n = 0;
		while (n < Mth.ceil(max) && breakable(p, level, top.below(n))) {
			n++;
		}
		return Math.min(max, n);
	}

	private static boolean digging;

	/** The crater is asking the block-break event whether it may break a block (the Stand lock lets it through). */
	public static boolean digging() {
		return digging;
	}

	private static boolean breakable(ServerPlayer p, ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
			return false;
		}
		BlockState st = level.getBlockState(pos);
		if (st.isAir() || st.hasBlockEntity() || !st.getFluidState().isEmpty() || st.is(BlockTags.WITHER_IMMUNE) || st.is(BlockTags.DRAGON_IMMUNE)) {
			return false;
		}
		if (touchesBlockEntity(level, pos)) {
			return false; // v0.18.4: graves, chests, signs and the like keep the blocks holding them up
		}
		float hard = st.getDestroySpeed(level, pos);
		if (hard < 0f || hard > 30f) {
			return false; // bedrock, barriers, arena walls; obsidian holds too
		}
		if (!p.mayBuild() || !level.mayInteract(p, pos) || p.blockActionRestricted(level, pos, p.gameMode.getGameModeForPlayer())) {
			return false;
		}
		digging = true; // (the caster is locked in the scene, and the Stand lock refuses a locked player's block breaks: not this one)
		try {
			return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, p, pos, st, null);
		} finally {
			digging = false;
		}
	}

	/**
	 * v0.18.4: whether a block with a block entity sits on, under or beside {@code pos}. The crater leaves such blocks alone so it never pulls
	 * the support out from under one: a "Yet Another Gravestone" grave whose floor goes turns into a falling grave
	 * (GraveStoneBlock#tick -> startFalling) and drops into the crater mid-scene, and anything hung on a wall or ceiling pops off.
	 */
	private static boolean touchesBlockEntity(ServerLevel level, BlockPos pos) {
		for (Direction d : Direction.values()) {
			BlockPos q = pos.relative(d);
			if (level.isLoaded(q) && level.getBlockState(q).hasBlockEntity()) {
				return true;
			}
		}
		return false;
	}

	/** The top of the ground under {@code from}, within {@code down}; null if there is none (or it starts inside a block). */
	private static Vec3 floor(ServerLevel level, Entity e, Vec3 from, double down) {
		BlockHitResult hit = level.clip(new ClipContext(from, from.subtract(0, down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
	}

	private static void tickScene(ServerPlayer p, long now) {
		Scene s = SCENES.get(p.getUUID());
		if (s == null) {
			return;
		}
		ServerLevel level = level(p);
		TuskFinaleLook l = s.look;
		int age = (int) (now - l.start());
		Entity e = s.dim == level.dimension() ? level.getEntity(s.target) : null;
		if (!(e instanceof LivingEntity t) || !t.isAlive() || age < 0 || age > TuskFinaleLook.END + 40 || t.distanceToSqr(p) > LEASH * LEASH) {
			stop(p, s, e instanceof LivingEntity le ? le : null);
			return;
		}
		hold(t, l, Math.min(age, TuskFinaleLook.END));
		holdCaster(p, l);
		for (int k = s.done + 1; k <= Math.min(age, TuskFinaleLook.END); k++) {
			beat(p, t, s, k);
			s.done = k;
			if (!t.isAlive()) {
				stop(p, s, t);
				return;
			}
		}
		if (age >= TuskFinaleLook.END) {
			stop(p, s, t);
		}
	}

	/** Puts the victim where the scene has it this tick, facing Tusk, still. */
	private static void hold(LivingEntity t, TuskFinaleLook l, int age) {
		Vec3 at = l.targetFeet(age);
		float yaw = l.yaw();
		t.setDeltaMovement(Vec3.ZERO);
		t.fallDistance = 0f;
		t.setYRot(yaw);
		t.setYHeadRot(yaw);
		t.yBodyRot = yaw;
		if (t instanceof ServerPlayer sp) {
			if (sp.position().distanceToSqr(at) > 1.0e-4) {
				sp.connection.teleport(at.x, at.y, at.z, yaw, -20f);
			}
		} else {
			t.setPos(at.x, at.y, at.z);
			if (t instanceof Mob m) {
				m.setTarget(null);
				m.getNavigation().stop();
			}
		}
	}

	/** The caster stays where he cast it: no walking off mid-scene. */
	private static void holdCaster(ServerPlayer p, TuskFinaleLook l) {
		p.fallDistance = 0f;
		if (!p.isPassenger() && p.position().distanceToSqr(l.from()) > 0.09) {
			p.connection.teleport(l.from().x, l.from().y, l.from().z, p.getYRot(), p.getXRot());
		}
	}

	/** What happens on tick {@code k} of the scene. */
	private static void beat(ServerPlayer p, LivingEntity t, Scene s, int k) {
		ServerLevel level = level(p);
		TuskFinaleLook l = s.look;
		Vec3 chest = l.chest(k), face = l.face(k), tusk = l.tuskFeet(k).add(0, 1.0, 0);
		var rnd = p.getRandom();
		switch (k) {
			case 0 -> {
				sound(level, l.from(), StandSounds.TUSK_WORMHOLE, 1.0f, 1.4f);
				sound(level, l.from(), SoundEvents.ELYTRA_FLYING, 0.6f, 1.6f);
			}
			case TuskFinaleLook.FLY -> {
				sound(level, face, StandSounds.of(StandType.TUSK, StandSounds.GRAB), 1.2f, 0.8f);
				sound(level, face, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.6f);
				fx(level, StandFxPayload.GOLDEN_HIT, face.subtract(0, 0.25, 0), l.d(), 1.0f);
			}
			case TuskFinaleLook.KNEEL -> {
				sound(level, l.anchor(), SoundEvents.MACE_SMASH_GROUND, 1.0f, 0.7f);
				knees(level, l);
			}
			case TuskFinaleLook.KNEEL + 14 -> sound(level, face, StandSounds.of(StandType.TUSK, StandSounds.MENACING), 1.3f, 0.9f);
			case TuskFinaleLook.THROW + 4 -> {
				sound(level, chest, StandSounds.of(StandType.TUSK, StandSounds.THROW), 1.3f, 0.8f);
				sound(level, chest, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.0f, 0.7f);
				fx(level, StandFxPayload.BURST, l.anchor().add(0, 0.2, 0), new Vec3(0, 1, 0), 1.6f);
			}
			case TuskFinaleLook.AIR -> sound(level, chest, StandSounds.TUSK_ORA_BARRAGE, 2.0f, 1.0f);
			case TuskFinaleLook.AIR_END -> {
				sound(level, chest, StandSounds.of(StandType.TUSK, StandSounds.ORA_FINISHER), 1.5f, 0.9f);
				fx(level, StandFxPayload.BURST, chest, new Vec3(0, -1, 0), 2.0f);
			}
			case TuskFinaleLook.LAND -> {
				sound(level, l.anchor(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.6f);
				sound(level, l.anchor(), SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
				sound(level, chest, StandSounds.TUSK_ORA_BARRAGE, 2.0f, 0.95f);
				shock(level, l, 1.2f);
			}
			case TuskFinaleLook.WIND -> {
				sound(level, tusk, StandSounds.TUSK_INFINITE, 1.6f, 0.7f);
				sound(level, tusk, SoundEvents.BEACON_POWER_SELECT, 1.0f, 0.5f);
			}
			default -> {
			}
		}
		if (k > TuskFinaleLook.FLY && k < TuskFinaleLook.AIR && k % 7 == 0) {
			fx(level, StandFxPayload.SPIRAL, face, l.d(), 0.8f); // Tusk's grip, spinning
		}
		int punches = TuskFinaleLook.airPunches(k);
		if (punches > 0) {
			hit(p, t, s, AIR_HIT * punches);
			Vec3 at = chest.add((rnd.nextDouble() - 0.5) * l.width() * 1.1, (rnd.nextDouble() - 0.4) * l.tall() * 0.7, (rnd.nextDouble() - 0.5) * l.width() * 1.1);
			fx(level, StandFxPayload.IMPACT, at, at.subtract(tusk), 0.7f);
			if (k % 2 == 0) {
				sound(level, at, StandSounds.of(StandType.TUSK, StandSounds.PUNCH), 0.8f, 0.8f + rnd.nextFloat() * 0.5f);
			}
			if (k % 10 == 0) {
				fx(level, StandFxPayload.GOLDEN_HIT, chest, chest.subtract(tusk), 1.1f);
				level.sendParticles(ParticleTypes.CRIT, chest.x, chest.y, chest.z, 8, 0.4, 0.4, 0.4, 0.4);
			}
		}
		if (TuskFinaleLook.groundPunch(k)) {
			hit(p, t, s, GROUND_HIT);
			dig(p, level, s, k + 1);
			fx(level, StandFxPayload.GOLDEN_HIT, chest, new Vec3(0, -1, 0), 1.3f);
			fx(level, StandFxPayload.IMPACT, chest, new Vec3(0, -1, 0), 1.2f);
			sound(level, chest, SoundEvents.MACE_SMASH_GROUND, 1.2f, 0.7f + rnd.nextFloat() * 0.2f);
			sound(level, chest, StandSounds.of(StandType.TUSK, StandSounds.PUNCH), 1.0f, 0.7f);
			if ((k - TuskFinaleLook.LAND) % 12 == 0) {
				shock(level, l, 0.6f);
			}
		}
		if (k > TuskFinaleLook.WIND && k < TuskFinaleLook.FINAL && k % 3 == 0) {
			fx(level, StandFxPayload.SPIRAL, tusk.add(0, 0.6, 0), new Vec3(0, -1, 0), 1f + (k - TuskFinaleLook.WIND) * 0.12f);
		}
		if (k == TuskFinaleLook.FINAL) {
			finalPunch(p, t, s);
		}
	}

	/** One blow: the damage lands through any hurt time; what armour, a boss's own rules or the 1-health floor kept off is still counted. */
	private static void hit(ServerPlayer p, LivingEntity t, Scene s, float amount) {
		DamageSource src = p.damageSources().source(FINALE, p);
		float before = com.projecthero.mod.ironman.HulkbusterShield.vitality(t) + t.getAbsorptionAmount();
		t.invulnerableTime = 0;
		Stands.markCombat(p);
		t.hurt(src, amount);
		t.setDeltaMovement(Vec3.ZERO);
		float missing = amount - (before - (com.projecthero.mod.ironman.HulkbusterShield.vitality(t) + t.getAbsorptionAmount()));
		if (missing > 0.01f && t instanceof ServerPlayer pilot && com.projecthero.mod.ironman.HulkbusterShield.takeRaw(pilot, src, missing)) {
			missing = 0f; // v0.18.11: the rest is their Hulkbuster's
		}
		if (missing > 0.01f && t.isAlive() && !SquadKnockdown.isKnocked(t) && !com.projecthero.mod.ironman.entity.PetGuard.inSuit(t)) { // v0.18.7: a knocked-down player keeps their 1 health
			// v0.18.7: a player is never taken to 0 here (that skipped every death check, the squad knockdown too): the rest is owed
			// and the last punch's finish decides, knockdown or death
			float room = Math.max(0f, t.getHealth() - (s.released && !(t instanceof Player) ? 0f : 1f));
			float take = Math.min(room, missing);
			if (take > 0f) {
				t.setHealth(t.getHealth() - take);
				missing -= take;
			}
			s.owed += missing;
		}
		s.dealt += amount;
		Tusk.hitXp(p, t, amount);
	}

	/** The last punch: everything left goes through, it explodes in Spin, and whoever lives through it carries the Spin Charge. */
	private static void finalPunch(ServerPlayer p, LivingEntity t, Scene s) {
		ServerLevel level = level(p);
		TuskFinaleLook l = s.look;
		Vec3 chest = l.chest(TuskFinaleLook.FINAL);
		HELD.remove(t.getUUID());
		s.released = true;
		dig(p, level, s, TuskFinaleLook.FINAL + 4);
		hit(p, t, s, FINAL_HIT);
		if (t.isAlive() && s.owed > 0.01f && !com.projecthero.mod.ironman.HulkbusterShield.sealed(t) && !com.projecthero.mod.ironman.entity.PetGuard.inSuit(t)) {
			// the punches it was held up through were more than it had: it dies on this one
			DamageSource src = p.damageSources().source(FINALE, p);
			t.invulnerableTime = 0;
			t.hurt(src, s.owed + t.getHealth() + t.getAbsorptionAmount());
			// v0.18.7: a squad knockdown caught the blow (or would have): crawling, not dead. Only a mob some other hook kept up,
			// or a player with nobody standing to pick them up, is finished off.
			if (t.isAlive() && !SquadKnockdown.sparedFromFinish(t, src)) {
				t.setHealth(0f);
				t.die(src);
			}
		}
		fx(level, StandFxPayload.BURST, chest, new Vec3(0, 1, 0), 3.2f);
		fx(level, StandFxPayload.SPIRAL, chest, new Vec3(0, 1, 0), 7f);
		fx(level, StandFxPayload.GOLDEN_HIT, chest, new Vec3(0, -1, 0), 3f);
		fx(level, StandFxPayload.WHIRL, chest, new Vec3(0, 1, 0), 2.5f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, chest.x, chest.y, chest.z, 60, 0.3, 0.3, 0.3, 0.6);
		sound(level, chest, SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.7f);
		sound(level, chest, StandSounds.of(StandType.TUSK, StandSounds.ORA_FINISHER), 2.0f, 0.8f);
		sound(level, chest, StandSounds.TUSK_GOLDEN, 2.0f, 0.5f);
		sound(level, chest, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0f, 0.5f);
		shock(level, l, 2.5f);
		// a shockwave: anyone else close is thrown clear (no damage: it was all for the victim)
		for (Entity o : level.getEntities(t, new AABB(chest, chest).inflate(6.0), o -> o instanceof LivingEntity && o != p && o != p.getVehicle() && o.isAlive())) {
			Vec3 away = o.position().subtract(chest);
			away = new Vec3(away.x, 0, away.z);
			if (away.lengthSqr() > 1.0e-4 && !StandCombat.isBoss((LivingEntity) o)) {
				Vec3 v = away.normalize().scale(1.1);
				o.push(v.x, 0.45, v.z);
				o.hurtMarked = true;
			}
		}
		if (t.isAlive()) {
			// v0.18.7: a knocked-down victim carries it too, but its clock waits (tickCharge) until they are revived
			t.setAttached(ModAttachments.SPIN_CHARGE, new SpinCharge(p.getUUID(), level.getGameTime() + CURSE_EVERY));
			t.addEffect(new MobEffectInstance(SPIN_CHARGED, -1, 0, false, false, true));
			if (t instanceof ServerPlayer sp) {
				sp.displayClientMessage(Component.translatable("message.projecthero.tusk.charged").withStyle(ChatFormatting.GOLD), true);
			}
		}
	}

	/** The ground round the knees cracks. */
	private static void knees(ServerLevel level, TuskFinaleLook l) {
		BlockState under = level.getBlockState(BlockPos.containing(l.anchor().x, l.anchor().y - 0.5, l.anchor().z));
		if (!under.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), l.anchor().x, l.anchor().y + 0.1, l.anchor().z, 24, 0.5, 0.05, 0.5, 0.15);
		}
	}

	/** A ring of dust and stone off the impact. */
	private static void shock(ServerLevel level, TuskFinaleLook l, float size) {
		Vec3 c = l.anchor().subtract(0, l.depth() * 0.5, 0);
		BlockState under = level.getBlockState(BlockPos.containing(l.anchor().x, l.anchor().y - 0.5, l.anchor().z));
		for (int i = 0; i < 24; i++) {
			double a = i * Mth.TWO_PI / 24;
			double r = 1.0 + size;
			double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
			level.sendParticles(ParticleTypes.CLOUD, x, l.anchor().y + 0.2, z, 1, 0, 0.05, 0, 0.12 * size);
			if (!under.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), x, l.anchor().y + 0.2, z, 3, 0.2, 0.1, 0.2, 0.2);
			}
		}
		fx(level, StandFxPayload.IMPACT, l.anchor().add(0, 0.1, 0), new Vec3(0, 1, 0), 1.2f * size);
	}

	/** The crater as deep as the scene has it at {@code t}: a bowl, deepest under the victim, never past what may be broken. */
	private static void dig(ServerPlayer p, ServerLevel level, Scene s, float t) {
		TuskFinaleLook l = s.look;
		float d = l.sink(t);
		if (l.depth() <= 0f || d <= 0.05f) {
			return;
		}
		double rMax = Math.min(6.0, 3.6 + l.width() * 0.6);
		double r = rMax * (0.4 + 0.6 * d / l.depth());
		Vec3 c = l.anchor();
		int ri = Mth.ceil(r), top = Mth.floor(c.y - 0.5), low = Mth.floor(c.y - d - 0.5);
		int broken = 0;
		for (int x = -ri; x <= ri; x++) {
			for (int z = -ri; z <= ri; z++) {
				double rr = Math.sqrt((x + 0.5 + Math.floor(c.x) - c.x) * (x + 0.5 + Math.floor(c.x) - c.x) + (z + 0.5 + Math.floor(c.z) - c.z) * (z + 0.5 + Math.floor(c.z) - c.z));
				if (rr > r) {
					continue;
				}
				double surface = c.y - d * (1.0 - (rr / r) * (rr / r));
				for (int y = top; y >= low; y--) {
					BlockPos pos = new BlockPos(Mth.floor(c.x) + x, y, Mth.floor(c.z) + z);
					if (y + 1.0 <= surface + 0.15 || s.dug.contains(pos.asLong())) {
						continue;
					}
					s.dug.add(pos.asLong());
					if (!breakable(p, level, pos)) {
						continue;
					}
					BlockState st = level.getBlockState(pos);
					level.removeBlock(pos, false);
					if (broken++ % 3 == 0) {
						level.levelEvent(2001, pos, Block.getId(st));
					}
				}
			}
		}
	}

	/** The scene ends (finished, or cut short): the victim is put down safely on the crater floor, the caster let go. */
	private static void stop(ServerPlayer p, Scene s, LivingEntity t) {
		SCENES.remove(p.getUUID());
		HELD.remove(s.target);
		p.setAttached(ModAttachments.TUSK_FINALE, TuskFinaleLook.NONE);
		Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_NONE, 0L, 0));
		if (t != null && t.isAlive()) {
			Vec3 at = t.position();
			for (int i = 0; i < 8 && !t.level().noCollision(t, t.getDimensions(t.getPose()).makeBoundingBox(at)); i++) {
				at = at.add(0, 0.5, 0);
			}
			t.fallDistance = 0f;
			if (t instanceof ServerPlayer sp) {
				sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), 0f);
			} else {
				t.setPos(at.x, at.y, at.z);
			}
		}
	}

	/** Every scene this player is in stops (death, logout, another dimension, Tusk put away). */
	static void cancel(ServerPlayer p) {
		CHARGES.remove(p.getUUID());
		Scene s = SCENES.get(p.getUUID());
		if (s != null) {
			Entity e = p.level().dimension() == s.dim ? level(p).getEntity(s.target) : null;
			stop(p, s, e instanceof LivingEntity le ? le : null);
		}
	}

	// ---------------------------------------------------------------- the Spin Charge (each living thing's tick, LivingEntity#baseTick)

	/** 8 every 5 s for as long as it lives, with 2 s of Slowness II, Weakness I and Nausea each time; the status effect comes back if anything clears it (milk, a totem, a command). */
	public static void tickCharge(LivingEntity e) {
		SpinCharge c = e.getAttached(ModAttachments.SPIN_CHARGE);
		if (c == null) {
			return;
		}
		if (!e.isAlive() || HELD.containsKey(e.getUUID()) || !(e.level() instanceof ServerLevel level)) {
			return;
		}
		if (SquadKnockdown.isKnocked(e)) {
			// v0.18.7: knocked down, the Spin waits: the first tick comes 5 s after the revive (not lost, and never a kill while down)
			e.setAttached(ModAttachments.SPIN_CHARGE, c.due(level.getGameTime() + CURSE_EVERY));
			if (!e.hasEffect(SPIN_CHARGED)) {
				e.addEffect(new MobEffectInstance(SPIN_CHARGED, -1, 0, false, false, true));
			}
			return;
		}
		if (!e.hasEffect(SPIN_CHARGED)) {
			e.addEffect(new MobEffectInstance(SPIN_CHARGED, -1, 0, false, false, true));
		}
		long now = level.getGameTime();
		if (c.due() > now + CURSE_EVERY * 2L) {
			e.setAttached(ModAttachments.SPIN_CHARGE, c.due(now + CURSE_EVERY)); // a clock from another save
			return;
		}
		if (now < c.due()) {
			if ((c.due() - now) % 20 == 0) {
				Vec3 m = e.getBoundingBox().getCenter();
				level.sendParticles(ParticleTypes.WAX_ON, m.x, m.y, m.z, 3, e.getBbWidth() * 0.4, e.getBbHeight() * 0.3, e.getBbWidth() * 0.4, 0.02);
			}
			return;
		}
		e.setAttached(ModAttachments.SPIN_CHARGE, c.due(now + CURSE_EVERY));
		ServerPlayer caster = level.getServer().getPlayerList().getPlayer(c.caster());
		DamageSource src = caster != null ? level.damageSources().source(CHARGE, caster) : level.damageSources().source(CHARGE);
		Vec3 m = e.getBoundingBox().getCenter();
		float before = e.getHealth() + e.getAbsorptionAmount();
		e.invulnerableTime = 0;
		if (caster != null && e instanceof Mob mob) {
			mob.setLastHurtByPlayer(caster);
		}
		e.hurt(src, CURSE_DAMAGE);
		if (e.isAlive()) {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CURSE_EFFECT_TICKS, 1, false, true, true));
			e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, CURSE_EFFECT_TICKS, 0, false, true, true));
			e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, CURSE_EFFECT_TICKS, 0, false, true, true));
		}
		float missing = CURSE_DAMAGE - (before - (e.getHealth() + e.getAbsorptionAmount()));
		if (e.isAlive() && missing > 0.01f && StandCombat.isBoss(e)) {
			// a boss's own damage rules don't hold the Spin back
			e.setHealth(e.getHealth() - missing);
			if (e.getHealth() <= 0f) {
				e.die(src);
			}
		}
		TuskMoves.fx(level, StandFxPayload.SPIRAL, m, new Vec3(0, 1, 0), 2.2f);
		TuskMoves.fx(level, StandFxPayload.GOLDEN_HIT, m, new Vec3(0, 1, 0), 1.2f);
		level.playSound(null, m.x, m.y, m.z, StandSounds.TUSK_GOLDEN, SoundSource.PLAYERS, 1.0f, 0.7f);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.8f, 0.8f);
	}
}
