package com.projecthero.mod.saiyan.ape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.hulk.GroundCracks;
import com.projecthero.mod.ironman.ability.IronManBlockBreak;
import com.projecthero.mod.quirk.fx.QuirkCamera;
import com.projecthero.mod.quirk.fx.QuirkFx;
import com.projecthero.mod.saiyan.SaiyanApeBridge;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Great Ape and the Golden Great Ape -- the body (size, growth, shrinking back) and the moves. When he changes, for how
 * long, the cooldowns and the keys are the form rules' ({@code saiyan}), which reach this through {@link SaiyanApeBridge}.
 *
 * <p>He stays the player (scaled 3x, like the Hulk), so the hitbox, camera and reach are vanilla's own. Runs tick here off the server
 * tick. Death, leaving, changing dimension or going spectator ends it at once: {@link #isApe} turning false is how the form rules
 * find out.
 */
public final class SaiyanApe implements SaiyanApeBridge.Impl {
	/** The user approves the model before it goes into the game: until then the moon does nothing. */
	public static final boolean ENABLED = true;

	public static final int MOVE_NONE = 0;
	public static final int MOVE_STOMP_RIGHT = 1;
	public static final int MOVE_STOMP_LEFT = 2;
	public static final int MOVE_STOMP_BOTH = 3;
	public static final int MOVE_POUND = 4;
	public static final int MOVE_CHARGE = 5;
	public static final int MOVE_FIRE = 6;
	public static final int MOVE_LEAP = 7;
	public static final int MOVE_LAND = 8;
	public static final int MOVE_CHEST = 9;

	public static final SaiyanApe INSTANCE = new SaiyanApe();
	public static final AttachmentType<ApeState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("saiyan_ape"),
			builder -> builder.syncWith(ApeState.CODEC, AttachmentSyncPredicate.all()));

	/** A sword or axe took the tail off: the form rules take it from him here. The ape shrinks back by himself. */
	public static Consumer<ServerPlayer> onTailCut = player -> {
	};

	private static final ResourceLocation SCALE_ID = PowerToggles.id("saiyan_ape_scale");
	private static final ResourceLocation BODY_ID = PowerToggles.id("saiyan_ape_body");
	private static final ResourceLocation HOLD_ID = PowerToggles.id("saiyan_ape_hold");

	private static final Map<UUID, Run> RUNS = new HashMap<>();

	private static final class Run {
		final ServerPlayer player;
		double scale;
		double shrinkFrom;
		int combo;
		long comboAt = -1000L;
		boolean held;
		boolean struck;
		boolean quake;
		long waveAt = -1L;
		Vec3 waveFrom;
		final Set<Integer> waveHit = new HashSet<>();
		boolean airborne;
		double fellFrom;
		double walked;
		Vec3 last;
		final Map<Integer, Integer> pulses = new HashMap<>();

		Run(ServerPlayer player) {
			this.player = player;
			this.last = player.position();
		}
	}

	private SaiyanApe() {
	}

	public static void initialize() {
		ApeSounds.initialize();
		SaiyanApeBridge.register(INSTANCE);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Run r : new ArrayList<>(RUNS.values())) {
				tickRun(r);
			}
		});
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register((entity, source, amount) -> !(entity instanceof Player p) || !growing(p)
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		com.projecthero.mod.dampener.PowerHooks.AFTER.register((entity, source, base, dealt, blocked) -> {
			if (entity instanceof ServerPlayer p && INSTANCE.isApe(p) && !blocked && dealt > 0f) {
				hurtAsApe(p, source, base);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				INSTANCE.exit(p, true);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> INSTANCE.exit(player, true));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> INSTANCE.exit(handler.getPlayer(), true));
		// those hands don't hold food or work doors
		com.projecthero.mod.dampener.PowerHooks.USE_ITEM.register((player, level, hand) -> INSTANCE.isApe(player) && !player.isSpectator()
				? InteractionResultHolder.fail(player.getItemInHand(hand)) : InteractionResultHolder.pass(ItemStack.EMPTY));
		com.projecthero.mod.dampener.PowerHooks.USE_BLOCK.register((player, level, hand, hit) -> INSTANCE.isApe(player) && !player.isSpectator()
				? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static void clearSessionState() {
		RUNS.clear();
	}

	// ---------------------------------------------------------------- state (client and server)

	/** Null unless he is an ape or shrinking back. */
	public static ApeState state(Player player) {
		return player.getAttachedOrElse(STATE, null);
	}

	/** Mid-change: rooted, and nothing hurts him. */
	public static boolean growing(Player player) {
		ApeState s = state(player);
		return s != null && !s.exiting() && player.level().getGameTime() - s.since() < ApeConfig.GROW_TICKS;
	}

	/** How long a move owns the body, or 0 for one that ends on its own terms. */
	public static int moveTicks(int move) {
		return switch (move) {
			case MOVE_STOMP_RIGHT, MOVE_STOMP_LEFT, MOVE_LAND -> 16;
			case MOVE_STOMP_BOTH -> 24;
			case MOVE_POUND -> 34;
			case MOVE_CHEST -> 48;
			default -> 0;
		};
	}

	/** Where the Mouth Blast leaves him: firing, he leans low and forward. */
	public static Vec3 mouth(Player player, float partial, boolean firing) {
		double size = player.getScale() / (1.0 + ApeConfig.SCALE_BONUS);
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getViewYRot(partial));
		return player.getPosition(partial).add(0, player.getEyeHeight() - (firing ? 1.6 : 0.05) * size, 0).add(ahead.scale((firing ? 1.7 : 0.3) * size))
				.add(player.getViewVector(partial).scale(1.5 * size));
	}

	/** Where the beam ends: on the block under his crosshair, or {@link ApeConfig#BLAST_RANGE} out. */
	public static BlockHitResult blastEnd(Player player, float partial) {
		Vec3 eye = player.getEyePosition(partial);
		return player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(partial).scale(ApeConfig.BLAST_RANGE)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	public static int blastRgb(boolean golden) {
		return golden ? ApeConfig.GOLD_RGB : ApeConfig.BLAST_RGB;
	}

	private static float powered(ApeState s, float[] range) {
		float power = (s.golden() ? SaiyanForm.GOLDEN_GREAT_APE : SaiyanForm.GREAT_APE).power;
		return range[0] + (range[1] - range[0]) * power;
	}

	@Override
	public boolean enabled() {
		return ENABLED;
	}

	@Override
	public boolean isApe(Player player) {
		ApeState s = state(player);
		return s != null && !s.exiting();
	}

	@Override
	public boolean busy(ServerPlayer player) {
		ApeState s = state(player);
		return s != null && !ready(player, true); // the key code drops presses while busy: a chained stomp must get through
	}

	// ---------------------------------------------------------------- in and out

	private static AABB box(Vec3 at, double bonus) {
		double w = ApeConfig.WIDTH * (1.0 + bonus) / 2.0;
		return new AABB(at.x - w, at.y, at.z - w, at.x + w, at.y + ApeConfig.HEIGHT * (1.0 + bonus), at.z + w);
	}

	/** The nearest spot the whole ape fits: here, or up to 1.25 blocks to a side his own body can slide to. Null = nowhere. */
	private static Vec3 room(ServerPlayer player) {
		Vec3 here = player.position();
		Vec3 best = null;
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				Vec3 at = here.add(x * 0.25, 0.0, z * 0.25);
				if (best != null && at.distanceToSqr(here) >= best.distanceToSqr(here)) {
					continue;
				}
				AABB path = player.getBoundingBox().expandTowards(at.subtract(here)).deflate(1.0e-4);
				if (player.level().noCollision(player, box(at, ApeConfig.SCALE_BONUS).deflate(1.0e-4))
						&& player.level().noCollision(player, path)) {
					best = at;
				}
			}
		}
		return best;
	}

	@Override
	public boolean canEnter(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || player.isSleeping() || state(player) != null) {
			return false;
		}
		if (room(player) == null) {
			player.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.no_room"), true);
			return false;
		}
		return true;
	}

	@Override
	public void enter(ServerPlayer player, boolean golden) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		exit(player, true);
		player.stopRiding();
		player.ejectPassengers();
		player.stopFallFlying();
		player.stopUsingItem();
		if (player.getAbilities().flying) {
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}
		Vec3 at = room(player);
		if (at != null && at.distanceToSqr(player.position()) > 1.0e-4) {
			player.teleportTo(at.x, at.y, at.z);
		}
		player.setAttached(STATE, new ApeState(golden, player.level().getGameTime(), 0L, MOVE_NONE, 0L, 0f));
		RUNS.put(player.getUUID(), new Run(player));
		PowerToggles.modifier(player, Attributes.KNOCKBACK_RESISTANCE, BODY_ID, 1.0, Operation.ADD_VALUE);
		hold(player, 1.0, true);
	}

	@Override
	public void makeGolden(ServerPlayer player) {
		ApeState s = state(player);
		if (s != null && !s.golden() && !s.exiting()) {
			player.setAttached(STATE, new ApeState(true, s.since(), s.exitAt(), s.move(), s.moveAt(), s.charge()));
		}
	}

	@Override
	public void exit(ServerPlayer player, boolean instant) {
		ApeState s = state(player);
		Run r = RUNS.get(player.getUUID());
		if (s == null && r == null) {
			return;
		}
		if (instant || s == null || r == null || !player.isAlive()) {
			clear(player);
			return;
		}
		if (s.exiting()) {
			return;
		}
		r.shrinkFrom = r.scale;
		player.setAttached(STATE, s.leaving(player.level().getGameTime()));
		hold(player, 1.0, true);
		sound(player, ApeSounds.SHRINK, 1.6f, 1f);
	}

	private static void clear(ServerPlayer player) {
		RUNS.remove(player.getUUID());
		player.removeAttached(STATE);
		PowerToggles.clearModifier(player, Attributes.SCALE, SCALE_ID);
		for (Holder<Attribute> a : List.of(Attributes.KNOCKBACK_RESISTANCE, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH,
				Attributes.STEP_HEIGHT, Attributes.ENTITY_INTERACTION_RANGE, Attributes.BLOCK_INTERACTION_RANGE)) {
			PowerToggles.clearModifier(player, a, BODY_ID);
			PowerToggles.clearModifier(player, a, HOLD_ID);
		}
		player.resetFallDistance();
	}

	/** Slows him by {@code slow} (1 = rooted) and, with {@code noJump}, keeps his feet down. */
	private static void hold(ServerPlayer player, double slow, boolean noJump) {
		if (slow <= 0.0) {
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, HOLD_ID);
		} else {
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, HOLD_ID, -slow, Operation.ADD_MULTIPLIED_TOTAL);
		}
		if (noJump) {
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, HOLD_ID, -1.0, Operation.ADD_MULTIPLIED_TOTAL);
		} else {
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, HOLD_ID);
		}
	}

	/** Moves his size to {@code bonus}: a step at a time going up, waiting rather than growing into a block. */
	private static void size(Run r, double bonus) {
		ServerPlayer p = r.player;
		double next = Math.round(bonus * 1000.0) / 1000.0;
		if (next == r.scale) {
			return;
		}
		if (next > r.scale) {
			next = Math.min(next, r.scale + 0.2);
			if (!p.level().noCollision(p, box(p.position(), next).deflate(1.0e-3))) {
				return;
			}
		}
		r.scale = next;
		if (next <= 0.0) {
			PowerToggles.clearModifier(p, Attributes.SCALE, SCALE_ID);
		} else {
			PowerToggles.modifier(p, Attributes.SCALE, SCALE_ID, next, Operation.ADD_MULTIPLIED_BASE);
		}
		double k = next / ApeConfig.SCALE_BONUS;
		PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, BODY_ID, ApeConfig.SPEED * k, Operation.ADD_MULTIPLIED_BASE);
		PowerToggles.modifier(p, Attributes.JUMP_STRENGTH, BODY_ID, ApeConfig.JUMP * k, Operation.ADD_MULTIPLIED_BASE);
		PowerToggles.modifier(p, Attributes.STEP_HEIGHT, BODY_ID, ApeConfig.STEP * k, Operation.ADD_VALUE);
		PowerToggles.modifier(p, Attributes.ENTITY_INTERACTION_RANGE, BODY_ID, ApeConfig.REACH * k, Operation.ADD_VALUE);
		PowerToggles.modifier(p, Attributes.BLOCK_INTERACTION_RANGE, BODY_ID, ApeConfig.REACH * k, Operation.ADD_VALUE);
	}

	/** The size bonus {@code age} ticks into the change. */
	public static double growthAt(long age) {
		double bonus = 0.0;
		for (double[] s : ApeConfig.SURGES) {
			if (age >= s[1]) {
				bonus = s[2];
			} else {
				return age > s[0] ? Mth.lerp((age - s[0]) / (s[1] - s[0]), bonus, s[2]) : bonus;
			}
		}
		return bonus;
	}

	private static void hurtAsApe(ServerPlayer p, DamageSource source, float base) {
		if (p.getRandom().nextInt(3) == 0) {
			sound(p, ApeSounds.HURT, 1.4f, 1f);
		}
		if (base < ApeConfig.TAIL_CUT || !p.isAlive() || !(source.getEntity() instanceof LivingEntity by) || by == p
				|| source.getDirectEntity() != by) {
			return;
		}
		if (!(by.getMainHandItem().getItem() instanceof SwordItem || by.getMainHandItem().getItem() instanceof AxeItem)) {
			return;
		}
		cutTail(p);
	}

	/** Off it comes, and the ape with it. */
	public static void cutTail(ServerPlayer p) {
		Vec3 back = p.position().add(Vec3.directionFromRotation(0f, p.yBodyRot).scale(-1.4)).add(0, 2.6, 0);
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, back.x, back.y, back.z, 3, 0.4, 0.3, 0.4, 0);
		level.sendParticles(ParticleTypes.CRIT, back.x, back.y, back.z, 30, 0.4, 0.4, 0.4, 0.5);
		sound(p, ApeSounds.ROAR, 2.5f, 1.25f);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.ape.tail_cut"), true);
		onTailCut.accept(p);
		INSTANCE.exit(p, false);
	}

	// ---------------------------------------------------------------- the tick

	/** Nothing to do: the runs tick themselves (a shrinking ape is no longer one to the form rules). */
	@Override
	public void tick(ServerPlayer player) {
	}

	private static void tickRun(Run r) {
		ServerPlayer p = r.player;
		ApeState s = state(p);
		if (s == null || !p.isAlive() || p.isRemoved() || p.isSpectator()) {
			clear(p);
			return;
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
		long now = p.level().getGameTime();
		if (s.exiting()) {
			long age = now - s.exitAt();
			double t = Mth.clamp((age - 5) / (double) (ApeConfig.SHRINK_TICKS - 7), 0.0, 1.0);
			size(r, r.shrinkFrom * (1.0 - t * t * (3.0 - 2.0 * t)));
			if (age >= ApeConfig.SHRINK_TICKS) {
				clear(p);
				p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.6, 0.4, 0.03);
			}
			return;
		}
		long age = now - s.since();
		if (age < ApeConfig.GROW_TICKS) {
			tickGrowth(r, s, age);
			return;
		}
		if (s.move() == MOVE_NONE) {
			hold(p, 0.0, false);
		}
		size(r, ApeConfig.SCALE_BONUS); // a blocked growth carries on when there is room
		tickMove(r, s, now);
		tickWave(r, s, now);
		tickFeet(r);
	}

	private static void tickGrowth(Run r, ApeState s, long age) {
		ServerPlayer p = r.player;
		ServerLevel level = p.serverLevel();
		p.setSprinting(false);
		for (int beat : ApeConfig.HEARTBEATS) {
			if (age == beat) {
				sound(p, ApeSounds.HEARTBEAT, 1.5f, 0.8f + beat * 0.015f);
				QuirkCamera.vignette(p, 0xB00010, 0.55f, 8);
			}
		}
		size(r, growthAt(age));
		for (int i = 0; i < ApeConfig.SURGES.length; i++) {
			if (age != (long) ApeConfig.SURGES[i][0] + 1) {
				continue;
			}
			float big = 1f + i;
			sound(p, ApeSounds.GROW, 1.4f, 1.1f - 0.15f * i);
			sound(p, ApeSounds.GROWL, 1.4f, 1.1f - 0.15f * i);
			ring(level, p.position(), s.golden() ? 0xFFE9A0 : 0xD8C0A0, s.golden() ? 0xFFB020 : 0x705038, 1.5f + big, 12);
			dust(level, p.position(), 0.6 + 0.4 * i, 16);
			QuirkCamera.shakeAround(level, p.position(), 14, 0.25f * big, 8);
		}
		if (age == ApeConfig.ROAR_AT) {
			sound(p, ApeSounds.ROAR, 4f, 0.9f);
			sound(p, ApeSounds.ROAR_LOW, 4f, 0.7f);
			QuirkCamera.shakeAround(level, p.position(), 24, 0.7f, 18);
			ring(level, p.position(), s.golden() ? 0xFFF2C0 : 0xFFFFFF, s.golden() ? 0xFFC030 : 0x9A8468, 9f, 20);
			dust(level, p.position(), 2.5, 50);
		}
	}

	private static void tickFeet(Run r) {
		ServerPlayer p = r.player;
		Vec3 at = p.position();
		if (!p.onGround()) {
			r.fellFrom = r.airborne ? Math.max(r.fellFrom, at.y) : at.y;
			r.airborne = true;
			r.last = at;
			return;
		}
		if (r.airborne) {
			r.airborne = false;
			ApeState s = state(p);
			if (r.fellFrom - at.y > 1.2 && s != null && s.move() == MOVE_NONE) {
				start(p, MOVE_LAND, 0f);
				sound(p, ApeSounds.STEP, 1.6f, 0.7f);
				dust(p.serverLevel(), at, 1.4, 24);
			}
		}
		double step = at.subtract(r.last).horizontalDistance();
		r.last = at;
		r.walked += Math.min(step, 2.0);
		if (r.walked > (p.isSprinting() ? 4.2 : 2.6)) {
			r.walked = 0;
			sound(p, ApeSounds.STEP, 0.9f, 0.85f + p.getRandom().nextFloat() * 0.15f);
			dust(p.serverLevel(), at, 0.7, 6);
		}
		if (step > 0.02 && p.tickCount % 4 == 0 && grief(p)) { // leaves and plants give way at chest height, not the grass underfoot
			AABB body = p.getBoundingBox();
			TitanCombat.breakWeakBlocks(p.serverLevel(), body.inflate(0.4, 0, 0.4).setMinY(body.minY + 1.2), 24);
		}
	}

	// ---------------------------------------------------------------- the moves

	/** Free to start something: an ape, done growing, not in a move ({@code chain}: or far enough into a light stomp). */
	private static boolean ready(ServerPlayer p, boolean chain) {
		ApeState s = state(p);
		if (s == null || s.exiting() || !RUNS.containsKey(p.getUUID()) || !p.isAlive() || growing(p)) {
			return false;
		}
		if (s.move() == MOVE_NONE || s.move() == MOVE_LAND) {
			return true;
		}
		boolean light = s.move() == MOVE_STOMP_RIGHT || s.move() == MOVE_STOMP_LEFT;
		return chain && light && p.level().getGameTime() - s.moveAt() >= ApeConfig.STOMP_CHAIN_AT;
	}

	private static void start(ServerPlayer p, int move, float charge) {
		ApeState s = state(p);
		Run r = RUNS.get(p.getUUID());
		if (s == null || r == null) {
			return;
		}
		r.struck = false;
		r.quake = false;
		p.setAttached(STATE, s.withMove(move, p.level().getGameTime(), charge));
		switch (move) {
			case MOVE_STOMP_RIGHT, MOVE_STOMP_LEFT -> hold(p, 0.6, true);
			case MOVE_STOMP_BOTH, MOVE_POUND, MOVE_CHEST -> hold(p, 1.0, true);
			case MOVE_CHARGE, MOVE_FIRE -> hold(p, 1.0 - com.projecthero.mod.saiyan.kit.SaiyanKitConfig.BEAM_MOVE, true); // v0.18.7: the Mouth Blast 30% slower (was 85%)
			default -> hold(p, 0.0, false);
		}
	}

	@Override
	public boolean stomp(ServerPlayer p) {
		if (!ready(p, true) || !p.onGround()) {
			return false;
		}
		Run r = RUNS.get(p.getUUID());
		long now = p.level().getGameTime();
		int step = now - r.comboAt > ApeConfig.STOMP_COMBO_WINDOW ? 0 : r.combo;
		r.combo = (step + 1) % 3;
		r.comboAt = now;
		start(p, MOVE_STOMP_RIGHT + step, 0f);
		sound(p, ApeSounds.GROWL, 0.8f, 1f + 0.05f * step);
		return true;
	}

	/** v0.18.5 Shift+Z: both feet come down and a shockwave ring rolls out across the ground. */
	@Override
	public boolean apeStomp(ServerPlayer p) {
		if (!ready(p, true) || !p.onGround()) {
			return false;
		}
		start(p, MOVE_STOMP_BOTH, 0f);
		RUNS.get(p.getUUID()).quake = true;
		sound(p, ApeSounds.ROAR, 1.8f, 0.95f);
		return true;
	}

	@Override
	public boolean groundPound(ServerPlayer p) {
		if (!ready(p, true) || !p.onGround()) {
			return false;
		}
		start(p, MOVE_POUND, 0f);
		sound(p, ApeSounds.ROAR, 1.6f, 1.1f);
		return true;
	}

	@Override
	public boolean chestBeat(ServerPlayer p) {
		if (!ready(p, false) || !p.onGround()) {
			return false;
		}
		start(p, MOVE_CHEST, 0f);
		return true;
	}

	@Override
	public boolean leap(ServerPlayer p) {
		if (!ready(p, true) || !p.onGround()) {
			return false;
		}
		Vec3 dir = Vec3.directionFromRotation(0f, p.getYRot());
		double up = 1.05 + 0.35 * Mth.clamp(-p.getXRot() / 60.0, 0.0, 1.0);
		start(p, MOVE_LEAP, 0f);
		AbilityHelpers.launchSelf(p, new Vec3(dir.x * 1.5, up, dir.z * 1.5));
		sound(p, ApeSounds.GROWL, 1.4f, 0.85f);
		sound(p, ApeSounds.STEP, 1.6f, 0.7f);
		dust(p.serverLevel(), p.position(), 1.6, 36);
		return true;
	}

	@Override
	public boolean mouthBlastStart(ServerPlayer p) {
		if (!ready(p, false)) {
			return false;
		}
		Run r = RUNS.get(p.getUUID());
		r.held = true;
		r.pulses.clear();
		start(p, MOVE_CHARGE, 0f);
		sound(p, ApeSounds.BLAST_CHARGE, 1.8f, 0.8f);
		return true;
	}

	/** Let go early, it still fires once the shortest charge is in. */
	@Override
	public boolean mouthBlastRelease(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r == null || !r.held) {
			return false;
		}
		r.held = false;
		return true;
	}

	private static void tickMove(Run r, ApeState s, long now) {
		ServerPlayer p = r.player;
		long age = now - s.moveAt();
		switch (s.move()) {
			case MOVE_STOMP_RIGHT, MOVE_STOMP_LEFT -> {
				if (age >= ApeConfig.STOMP_IMPACT && !r.struck) {
					r.struck = true;
					slam(p, ahead(p, 2.2), ApeConfig.STOMP_RADIUS, powered(s, ApeConfig.STOMP), 0.5, 0.15, ApeSounds.STOMP, 0.35f);
				}
			}
			case MOVE_STOMP_BOTH -> {
				if (age >= ApeConfig.STOMP_BOTH_IMPACT && !r.struck && r.quake) {
					r.struck = true;
					quake(r, s, now);
				} else if (age >= ApeConfig.STOMP_BOTH_IMPACT && !r.struck) {
					r.struck = true;
					slam(p, ahead(p, 2.2), ApeConfig.STOMP_BOTH_RADIUS, powered(s, ApeConfig.STOMP), 1.4, 0.45, ApeSounds.STOMP, 0.6f);
				}
			}
			case MOVE_POUND -> {
				if (age >= ApeConfig.POUND_IMPACT && !r.struck) {
					r.struck = true;
					slam(p, ahead(p, 2.0), ApeConfig.POUND_RADIUS, powered(s, ApeConfig.POUND), 1.2, 0.8, ApeSounds.POUND, 1f);
				}
			}
			case MOVE_LEAP -> {
				if ((age >= 5 && (p.onGround() || p.isInWater())) || age >= ApeConfig.LEAP_MAX) {
					start(p, MOVE_LAND, 0f);
					r.airborne = false;
					if (p.onGround()) {
						slam(p, p.position(), ApeConfig.LEAP_RADIUS, powered(s, ApeConfig.LEAP), 1.0, 0.4, ApeSounds.POUND, 0.7f);
					}
				}
				return;
			}
			case MOVE_CHEST -> tickChest(p, age);
			case MOVE_CHARGE -> tickCharge(r, age);
			case MOVE_FIRE -> tickFire(r, s, age);
			default -> {
			}
		}
		int length = moveTicks(s.move());
		if (length > 0 && age >= length) {
			start(p, MOVE_NONE, 0f);
		}
	}

	/** The Ape Stomp lands: a blow at the feet, then the wave starts rolling out. */
	private static void quake(Run r, ApeState s, long now) {
		ServerPlayer p = r.player;
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		slam(p, at, 3.0, powered(s, ApeConfig.QUAKE), ApeConfig.QUAKE_KNOCK, ApeConfig.QUAKE_LIFT, ApeSounds.POUND, 1f);
		r.waveAt = now;
		r.waveFrom = at;
		r.waveHit.clear();
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(3.0))) {
			r.waveHit.add(e.getId()); // the blow at the feet already had them
		}
		int rgb = s.golden() ? ApeConfig.GOLD_RGB : 0xC8A070;
		QuirkFx.ring(level, at.add(0, 0.15, 0)).colours(0xFFFFFF, rgb).size((float) ApeConfig.QUAKE_RADIUS).life(ApeConfig.QUAKE_WAVE_TICKS + 6).ground().spawn();
		QuirkCamera.shakeAround(level, at, ApeConfig.QUAKE_RADIUS * 3, 1f, 20);
		GroundCracks.star(level, at, ApeConfig.QUAKE_RADIUS * 0.7, 12, 140);
		level.playSound(null, at.x, at.y, at.z, ApeSounds.STOMP, SoundSource.PLAYERS, 3.5f, 0.6f);
	}

	/** The shockwave ring: everyone it reaches, once each, as it rolls out. */
	private static void tickWave(Run r, ApeState s, long now) {
		if (r.waveAt < 0L || r.waveFrom == null) {
			return;
		}
		ServerPlayer p = r.player;
		long age = now - r.waveAt;
		if (age > ApeConfig.QUAKE_WAVE_TICKS) {
			r.waveAt = -1L;
			return;
		}
		ServerLevel level = p.serverLevel();
		double radius = 3.0 + (ApeConfig.QUAKE_RADIUS - 3.0) * age / ApeConfig.QUAKE_WAVE_TICKS;
		Vec3 at = r.waveFrom;
		float damage = powered(s, ApeConfig.QUAKE) * 0.75f; // the wave is a little softer than the blow at the feet
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(radius, 3.0, radius))) {
			if (e != p && (e.onGround() || e.getY() - at.y < 2.5)) { // a ground wave: high fliers ride over it
				if (AbilityHelpers.distanceSqToBox(e, at) <= radius * radius && r.waveHit.add(e.getId()) && strike(p, e, at, damage, ApeConfig.QUAKE_KNOCK, ApeConfig.QUAKE_LIFT)) {
					AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, ApeConfig.QUAKE_SLOW_TICKS, 1);
				}
			}
		}
		if (age % 2 == 0) { // the rolling edge: dust thrown up along the ring
			int n = 10 + (int) (radius * 2);
			for (int k = 0; k < n; k++) {
				double a = Mth.TWO_PI * k / n;
				dust(level, at.add(Math.sin(a) * radius, 0, Math.cos(a) * radius), 0.4, 3);
			}
		}
	}

	private static Vec3 ahead(ServerPlayer p, double by) {
		return p.position().add(Vec3.directionFromRotation(0f, p.getYRot()).scale(by));
	}

	/** One blow into the ground: everyone near it, cracks, dust, plants flattened. */
	private static void slam(ServerPlayer p, Vec3 at, double radius, float damage, double knock, double lift, SoundEvent sound, float weight) {
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(radius, 3.0, radius))) {
			if (AbilityHelpers.distanceSqToBox(e, at) <= radius * radius) {
				strike(p, e, at, damage, knock, lift);
			}
		}
		GroundCracks.star(level, at, radius * 0.8, 5 + Math.round(weight * 5), 100);
		ring(level, at, 0xF0E4D0, 0x8A7458, (float) radius, 10 + Math.round(8 * weight));
		dust(level, at, radius * 0.45, 20 + Math.round(50 * weight));
		QuirkCamera.shakeAround(level, at, radius * 2.5, weight, 6 + Math.round(8 * weight));
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 1.2f + 1.5f * weight, 1f - 0.15f * weight);
		if (grief(p)) {
			TitanCombat.breakWeakBlocks(level, new AABB(at, at.add(0, 2, 0)).inflate(radius * 0.6, 0, radius * 0.6), 60);
		}
	}

	private static boolean strike(ServerPlayer p, LivingEntity e, Vec3 from, float damage, double knock, double lift) {
		if (e == p || !e.isAlive() || !AbilityHelpers.hurtBurst(p, e, damage)) {
			return false;
		}
		if (!TitanCombat.isBoss(e)) {
			AbilityHelpers.knockbackFrom(e, from, knock);
			if (lift > 0.0) {
				AbilityHelpers.push(e, new Vec3(0, lift * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0));
			}
		}
		return true;
	}

	private static void tickChest(ServerPlayer p, long age) {
		long beat = age - ApeConfig.BEAT_FROM;
		if (beat >= 0 && beat % ApeConfig.BEAT_EVERY == 0 && beat / ApeConfig.BEAT_EVERY < ApeConfig.BEATS) {
			sound(p, ApeSounds.CHEST, 1.6f, beat / ApeConfig.BEAT_EVERY % 2 == 0 ? 0.75f : 0.85f);
		}
		if (age != ApeConfig.BELLOW_AT) {
			return;
		}
		ServerLevel level = p.serverLevel();
		sound(p, ApeSounds.ROAR, 3f, 1f);
		sound(p, ApeSounds.ROAR_LOW, 3f, 0.8f);
		QuirkCamera.shakeAround(level, p.position(), 16, 0.5f, 14);
		ring(level, p.position(), 0xFFFFFF, 0xC8A070, (float) ApeConfig.BELLOW_RADIUS, 16);
		for (LivingEntity e : HeroTargets.harmable(level, p, p.getBoundingBox().inflate(ApeConfig.BELLOW_RADIUS))) {
			if (e != p && e.distanceToSqr(p) <= ApeConfig.BELLOW_RADIUS * ApeConfig.BELLOW_RADIUS) {
				AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, ApeConfig.BELLOW_TICKS, 1);
				AbilityHelpers.applyControl(e, MobEffects.WEAKNESS, ApeConfig.BELLOW_TICKS, 0);
			}
		}
	}

	private static void tickCharge(Run r, long age) {
		ServerPlayer p = r.player;
		if (age < ApeConfig.BLAST_MIN_CHARGE || (r.held && age < ApeConfig.BLAST_FULL_CHARGE + ApeConfig.BLAST_MAX_HOLD)) {
			return;
		}
		r.held = false;
		float charge = Mth.clamp((age - ApeConfig.BLAST_MIN_CHARGE) / (float) (ApeConfig.BLAST_FULL_CHARGE - ApeConfig.BLAST_MIN_CHARGE), 0f, 1f);
		start(p, MOVE_FIRE, charge);
		sound(p, ApeSounds.BLAST_FIRE, 3f, 0.9f - 0.15f * charge);
		sound(p, ApeSounds.ROAR, 2f, 0.9f);
		QuirkCamera.shakeAround(p.serverLevel(), p.position(), 14, 0.4f, ApeConfig.BLAST_TICKS);
	}

	private static void tickFire(Run r, ApeState s, long age) {
		ServerPlayer p = r.player;
		Vec3 from = mouth(p, 1f, true);
		BlockHitResult wall = blastEnd(p, 1f);
		Vec3 end = wall.getLocation();
		if (end.distanceToSqr(p.getEyePosition()) < 16.0) {
			from = p.getEyePosition(); // point blank: never from the far side of a wall
		}
		boolean clash = BeamClash.locked(p);
		if (!clash && age >= ApeConfig.BLAST_TICKS) {
			if (s.golden()) {
				goldBoom(p, s, end);
			}
			start(p, MOVE_NONE, 0f);
			return;
		}
		BeamClash.report(p, from, end.distanceToSqr(from) < 1.0 ? p.getLookAngle() : end.subtract(from), ApeConfig.BLAST_RANGE, (s.golden() ? 1.8f : 1.5f) + 0.5f * s.charge(), blastRgb(s.golden()));
		if (clash) { // the clash owns the beam: its clock stands still
			p.setAttached(STATE, s.withMove(MOVE_FIRE, s.moveAt() + 1, s.charge()));
			return;
		}
		if (age % ApeConfig.BLAST_PULSE_EVERY != 1) {
			return;
		}
		boolean met = wall.getType() != HitResult.Type.MISS;
		Set<LivingEntity> hit = new HashSet<>();
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(from, end).inflate(ApeConfig.BLAST_WIDTH + 1.5))) {
			AABB body = e.getBoundingBox().inflate(ApeConfig.BLAST_WIDTH);
			if ((met && AbilityHelpers.distanceSqToBox(e, end) <= 6.25) || body.contains(from) || body.clip(from, end).isPresent()) {
				hit.add(e);
			}
		}
		float pulse = powered(s, ApeConfig.BLAST) * Mth.lerp(s.charge(), ApeConfig.BLAST_MIN, 1f) / ApeConfig.BLAST_PULSES;
		for (LivingEntity e : hit) {
			int n = r.pulses.getOrDefault(e.getId(), 0);
			if (n < ApeConfig.BLAST_PULSES && strike(p, e, from, pulse, 0.5, 0.0)) {
				r.pulses.put(e.getId(), n + 1);
			}
		}
		if (met) {
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 3, 0.8, 0.8, 0.8, 0);
			level.playSound(null, end.x, end.y, end.z, ApeSounds.BLAST_BOOM, SoundSource.PLAYERS, 1.2f, 1.2f);
			if (grief(p)) {
				TitanCombat.breakWeakBlocks(level, new AABB(end, end).inflate(1.5), 40);
			}
		}
	}

	/** The golden blast goes up where it ends. */
	private static void goldBoom(ServerPlayer p, ApeState s, Vec3 at) {
		ServerLevel level = p.serverLevel();
		double radius = ApeConfig.GOLD_BOOM_RADIUS;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(radius))) {
			if (AbilityHelpers.distanceSqToBox(e, at) <= radius * radius) {
				strike(p, e, at, powered(s, ApeConfig.GOLD_BOOM), 1.3, 0.5);
			}
		}
		QuirkFx.blast(level, at).colours(0xFFF6C8, ApeConfig.GOLD_RGB).size((float) radius).life(22).spawn();
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.playSound(null, at.x, at.y, at.z, ApeSounds.BLAST_BOOM, SoundSource.PLAYERS, 4f, 0.7f);
		QuirkCamera.shakeAround(level, at, 24, 0.9f, 14);
		if (grief(p)) {
			IronManBlockBreak.breakCluster(level, p, BlockPos.containing(at), ApeConfig.GOLD_CRATER);
		}
	}

	// ---------------------------------------------------------------- small things

	/** The mod's terrain setting, the gamerule, and he may build here. */
	private static boolean grief(ServerPlayer p) {
		return AbilityHelpers.canGrief() && p.mayBuild() && p.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
	}

	private static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY() + p.getBbHeight() * 0.7, p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	private static void ring(ServerLevel level, Vec3 at, int a, int b, float size, int life) {
		QuirkFx.ring(level, at.add(0, 0.12, 0)).colours(a, b).size(size).life(life).ground().spawn();
	}

	private static void dust(ServerLevel level, Vec3 at, double spread, int count) {
		BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
		if (ground.getRenderShape() != RenderShape.INVISIBLE) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, 0.15);
		}
		if (count >= 8) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.1, at.z, count / 8, spread, 0.05, spread, 0.02);
		}
	}
}
