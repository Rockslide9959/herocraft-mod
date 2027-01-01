package com.projecthero.mod.luffy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.luffy.data.LuffyAttachments;
import com.projecthero.mod.luffy.data.LuffyState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Luffy, the Gum-Gum Fruit (docs/LUFFY_DESIGN.md): the API and the per-player tick. Stamina, the Gears, Haki, the unlock
 * ladder, the water weakness and the lockouts live here; the moves in {@link LuffyKit}, the hits taken in {@link LuffyDamage}, the
 * keys in {@link LuffyAbilityManager}. Static maps are keyed by UUID only and cleared by {@code ServerStateReset}.
 */
public final class Luffy {
	public static final String KEY = "luffy";
	private static final ResourceLocation SPEED_ID = PowerToggles.id("luffy_gear_speed");
	private static final ResourceLocation SCALE_ID = PowerToggles.id("luffy_scale");
	private static final ResourceLocation KNOCK_ID = PowerToggles.id("luffy_knockback");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("luffy_jump");
	private static final ResourceLocation STEP_ID = PowerToggles.id("luffy_step");

	/** The last tick run for each player (the tick is called from more than one place). */
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();
	/** A message key -> when it was last shown (no spam). */
	private static final Map<UUID, Long> LAST_SAY = new ConcurrentHashMap<>();

	private Luffy() {
	}

	public static void clearSessionState() {
		LAST_TICK.clear();
		LAST_SAY.clear();
		LuffyKit.clearSessionState();
		LuffyAbilityManager.clearSessionState();
		LuffyScenes.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_TICK.remove(id);
		LAST_SAY.remove(id);
		LuffyKit.forget(id);
		LuffyAbilityManager.forget(id);
	}

	// ---------------------------------------------------------------- state

	public static LuffyState state(ServerPlayer p) {
		return p.getAttachedOrCreate(LuffyAttachments.STATE);
	}

	static void save(ServerPlayer p, LuffyState s) {
		p.setAttached(LuffyAttachments.STATE, s);
	}

	/** Changes a copy and saves it (and syncs it). */
	public static void edit(ServerPlayer p, java.util.function.Consumer<LuffyState> change) {
		LuffyState n = state(p).copy();
		change.accept(n);
		save(p, n);
	}

	public static LuffyState peek(Player p) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			return null; // v0.18.8: held back -- the power sleeps, the saved state stays for when it ships
		}
		return p.getAttachedOrElse(LuffyAttachments.STATE, null);
	}

	public static boolean hasPower(Player p) {
		LuffyState s = peek(p);
		return s != null && s.hasPower;
	}

	public static LuffyGear gear(Player p) {
		LuffyState s = peek(p);
		return s == null || !s.hasPower ? LuffyGear.BASE : LuffyGear.byOrdinal(s.gear);
	}

	public static float stamina(Player p) {
		LuffyState s = peek(p);
		return s == null ? 0f : s.stamina;
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	public static boolean unlocked(Player p, LuffyGear g) {
		LuffyState s = peek(p);
		if (s == null || !s.hasPower) {
			return false;
		}
		return switch (g) {
			case BASE, GEAR2 -> true;
			case GEAR3 -> s.gear3;
			case BOUNDMAN, SNAKEMAN, TANKMAN -> s.gear4;
			case GEAR5 -> s.gear5;
		};
	}

	/** Ticks of lockout left (no Gears; after Gear 4 also no moves). */
	public static int lockout(Player p) {
		LuffyState s = peek(p);
		return s == null ? 0 : (int) Math.max(0L, s.lockoutUntil - now(p));
	}

	/** Shrunk and powerless after Gear 4. */
	public static boolean shrunk(Player p) {
		LuffyState s = peek(p);
		return s != null && s.lockoutShrunk && lockout(p) > 0;
	}

	/** Fully underwater: the Devil Fruit curse switches the powers off. */
	public static boolean submerged(Player p) {
		return p.isEyeInFluid(FluidTags.WATER) && !p.isSpectator();
	}

	/** In water up to the waist (not over the head): weakened. */
	public static boolean wading(Player p) {
		return !submerged(p) && p.isInWater() && p.getFluidHeight(FluidTags.WATER) >= 0.6;
	}

	public static boolean armament(Player p) {
		LuffyState s = peek(p);
		return s != null && s.hasPower && s.armament && !submerged(p);
	}

	public static boolean observation(Player p) {
		LuffyState s = peek(p);
		return s != null && s.hasPower && s.observation && !submerged(p);
	}

	public static boolean guarding(Player p, String kindPrefix) {
		LuffyState s = peek(p);
		return s != null && s.guardUntil > now(p) && (kindPrefix == null || s.guardId.endsWith(kindPrefix));
	}

	/** The running guard / stance's move (null = none). */
	public static LuffyMoves.Move guard(Player p) {
		LuffyState s = peek(p);
		return s == null || s.guardUntil <= now(p) ? null : LuffyMoves.get(s.guardId);
	}

	public static int cooldownRemaining(Player p, String id) {
		LuffyState s = peek(p);
		if (s == null) {
			return 0;
		}
		Long at = s.readyAt.get(id);
		return at == null ? 0 : (int) Math.max(0L, at - now(p));
	}

	static void startCooldown(ServerPlayer p, String id, int ticks) {
		edit(p, n -> n.readyAt.put(id, now(p) + ticks));
	}

	public static void clearCooldowns(ServerPlayer p) {
		edit(p, n -> n.readyAt.clear());
	}

	/** Spends stamina; false (and nothing spent) if there isn't enough. Wading costs more. */
	static boolean spend(ServerPlayer p, float amount) {
		if (p.getAbilities().instabuild) {
			return true;
		}
		float cost = wading(p) ? amount * LuffyConfig.WADING_COST : amount;
		LuffyState s = state(p);
		if (s.stamina < cost) {
			return false;
		}
		s.stamina -= cost;
		return true;
	}

	public static void setStamina(ServerPlayer p, float v) {
		edit(p, n -> n.stamina = Math.max(0f, Math.min(LuffyConfig.STAMINA_MAX, v)));
	}

	/** Meat: stamina back fast (from {@code PlayerLuffyMixin}, when any meat is eaten). */
	public static void ateMeat(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		edit(p, n -> n.stamina = Math.min(LuffyConfig.STAMINA_MAX, n.stamina + LuffyConfig.MEAT_STAMINA));
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.6, p.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
	}

	static void say(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
		long now = now(p);
		Long last = LAST_SAY.get(p.getUUID());
		if (last != null && now - last < 15) {
			return;
		}
		LAST_SAY.put(p.getUUID(), now);
		p.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new org.joml.Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size);
	}

	// ---------------------------------------------------------------- the power

	/** Eating the fruit or the command. False if he already has it. */
	public static boolean grant(ServerPlayer p) {
		LuffyState old = state(p);
		if (old.hasPower || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) { // v0.18.8: ReleaseGate
			return false;
		}
		HeroTiers.claimPrimary(p, KEY);
		LuffyState s = new LuffyState();
		s.hasPower = true;
		s.ateFruit = true;
		s.stamina = LuffyConfig.STAMINA_MAX;
		// a lost-then-regained power keeps the unlocks (they are learned, like every power's)
		s.gear2Uses = old.gear2Uses;
		s.gear3Uses = old.gear3Uses;
		s.gear3 = old.gear3;
		s.gear4 = old.gear4;
		s.gear5 = old.gear5;
		save(p, s);
		reconcile(p);
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.luffy.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.luffy.subtitle").withStyle(ChatFormatting.GOLD)));
		p.displayClientMessage(Component.translatable("message.projecthero.luffy.acquired").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
		p.displayClientMessage(Component.translatable("message.projecthero.luffy.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	public static void revoke(ServerPlayer p) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			return; // v0.18.11: held back -- a sleeping power's save is never wiped
		}
		LuffyKit.endAll(p);
		LuffyState old = state(p);
		LuffyState fresh = new LuffyState();
		fresh.ateFruit = old.ateFruit; // the body remembers: a second Devil Fruit still kills
		fresh.gear2Uses = old.gear2Uses;
		fresh.gear3Uses = old.gear3Uses;
		fresh.gear3 = old.gear3;
		fresh.gear4 = old.gear4;
		fresh.gear5 = old.gear5;
		save(p, fresh);
		stopFlight(p);
		reconcile(p);
		forget(p.getUUID());
	}

	public static void onJoin(ServerPlayer p) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			// v0.18.11: held back -- a flight saved in the air must not stay as free flight (the saved state is only read)
			LuffyState saved = p.getAttachedOrElse(LuffyAttachments.STATE, null);
			if (saved != null && saved.hasPower && saved.flying) {
				PowerToggles.dropSavedFlight(p);
			}
			return;
		}
		if (hasPower(p)) {
			edit(p, n -> {
				n.guardUntil = 0L;
				n.flying = false;
			});
			reconcile(p);
		}
	}

	/** A death: back to Base, full stamina, no lockout. */
	public static void onRespawn(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		LuffyKit.endAll(p);
		edit(p, n -> {
			n.gear = LuffyGear.BASE.ordinal();
			n.stamina = LuffyConfig.STAMINA_MAX;
			n.lockoutUntil = 0L;
			n.lockoutShrunk = false;
			n.guardUntil = 0L;
			n.absorbed = 0f;
			n.flying = false;
		});
		reconcile(p);
	}

	/** The attributes for the Gear and the lockout (speed, size, knockback, jump). */
	public static void reconcile(ServerPlayer p) {
		LuffyState s = peek(p);
		if (s == null || !s.hasPower) {
			PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(p, Attributes.SCALE, SCALE_ID);
			PowerToggles.clearModifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCK_ID);
			PowerToggles.clearModifier(p, Attributes.JUMP_STRENGTH, JUMP_ID);
			PowerToggles.clearModifier(p, Attributes.STEP_HEIGHT, STEP_ID);
			return;
		}
		LuffyGear g = LuffyGear.byOrdinal(s.gear);
		double speed = g.speed;
		if (wading(p)) {
			speed -= 0.3;
		}
		if (speed != 0.0) {
			PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		} else {
			PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
		}
		double scale = shrunk(p) ? LuffyConfig.SHRUNK_SCALE : g == LuffyGear.BOUNDMAN ? 0.35 : g == LuffyGear.TANKMAN ? 0.25 : g == LuffyGear.GEAR5 ? 0.1 : 0.0;
		if (scale != 0.0) {
			PowerToggles.modifier(p, Attributes.SCALE, SCALE_ID, scale, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		} else {
			PowerToggles.clearModifier(p, Attributes.SCALE, SCALE_ID);
		}
		boolean braced = g == LuffyGear.TANKMAN || guarding(p, "_sx");
		if (braced) {
			PowerToggles.modifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCK_ID, guarding(p, "_sx") ? 1.0 : 0.6, AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCK_ID);
		}
		// rubber legs: a springier jump (Boundman bounces higher still)
		double jump = g == LuffyGear.BOUNDMAN ? 0.35 : g == LuffyGear.GEAR5 ? 0.25 : 0.12;
		PowerToggles.modifier(p, Attributes.JUMP_STRENGTH, JUMP_ID, jump, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		PowerToggles.modifier(p, Attributes.STEP_HEIGHT, STEP_ID, g.customBody() ? 0.5 : 0.0, AttributeModifier.Operation.ADD_VALUE);
	}

	// ---------------------------------------------------------------- the Gears

	/** Why he can't go into {@code g} right now (null = he can). */
	public static String refusal(Player p, LuffyGear g) {
		if (!hasPower(p)) {
			return "message.projecthero.luffy.no_power";
		}
		if (submerged(p)) {
			return "message.projecthero.luffy.water";
		}
		if (g != LuffyGear.BASE && lockout(p) > 0) {
			return shrunk(p) ? "message.projecthero.luffy.shrunk" : "message.projecthero.luffy.exhausted";
		}
		if (!unlocked(p, g)) {
			return "message.projecthero.luffy.locked";
		}
		LuffyState s = peek(p);
		if (g.fourth && gear(p) != g && s.stamina < LuffyConfig.GEAR4_ENTRY && !p.getAbilities().instabuild) {
			return "message.projecthero.luffy.low_stamina";
		}
		if (g.fifth && gear(p) != g && s.stamina < LuffyConfig.GEAR5_ENTRY && !p.getAbilities().instabuild) {
			return "message.projecthero.luffy.low_stamina";
		}
		return null;
	}

	/** H's pick / the wheel. */
	public static void setGear(ServerPlayer p, LuffyGear g) {
		LuffyGear cur = gear(p);
		if (g == cur) {
			return;
		}
		String why = refusal(p, g);
		if (why != null) {
			say(p, why, ChatFormatting.RED, Component.translatable(g.nameKey()));
			return;
		}
		if (LuffyScenes.playing(p)) {
			return;
		}
		long now = now(p);
		LuffyState s = state(p);
		if (now - s.gearChangeAt < LuffyConfig.GEAR_SWITCH_COOLDOWN && g != LuffyGear.BASE) {
			return;
		}
		leaveGear(p, cur, g);
		edit(p, n -> {
			n.gear = g.ordinal();
			n.gearChangeAt = now;
			n.guardUntil = 0L;
		});
		reconcile(p);
		gearBurst(p, g);
		p.displayClientMessage(Component.translatable("message.projecthero.luffy.gear_on", Component.translatable(g.nameKey()))
				.withStyle(Style.of(g.colour)), true);
	}

	/** The next unlocked Gear after the current one (H tap). */
	public static LuffyGear next(Player p) {
		LuffyGear cur = gear(p);
		LuffyGear[] all = LuffyGear.values();
		for (int i = 1; i <= all.length; i++) {
			LuffyGear g = all[(cur.ordinal() + i) % all.length];
			if (g != LuffyGear.BASE && unlocked(p, g)) {
				return g;
			}
		}
		return cur;
	}

	/** Leaving {@code from}: the Gear 4 / Gear 5 price. */
	private static void leaveGear(ServerPlayer p, LuffyGear from, LuffyGear to) {
		if (from.customBody() && !to.customBody()) {
			stopFlight(p);
		}
		if (from.fourth && !to.fourth && !to.fifth) {
			lockout(p, LuffyConfig.GEAR4_LOCKOUT, true);
		} else if (from.fifth) {
			lockout(p, LuffyConfig.GEAR5_LOCKOUT, false);
		}
		if (from == LuffyGear.TANKMAN) {
			edit(p, n -> n.absorbed = 0f);
		}
	}

	static void lockout(ServerPlayer p, int ticks, boolean shrunk) {
		long until = now(p) + ticks;
		edit(p, n -> {
			n.lockoutUntil = until;
			n.lockoutShrunk = shrunk;
		});
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position();
		level.sendParticles(ParticleTypes.POOF, c.x, c.y + 1.0, c.z, 30, 0.5, 0.6, 0.5, 0.05);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.0f, shrunk ? 1.6f : 0.8f);
		p.displayClientMessage(Component.translatable(shrunk ? "message.projecthero.luffy.shrunk_start" : "message.projecthero.luffy.exhausted_start",
				ticks / 20).withStyle(ChatFormatting.GRAY), false);
	}

	/** Back to Base at once (the water, an empty bar, the command). */
	public static void dropToBase(ServerPlayer p) {
		LuffyGear cur = gear(p);
		if (cur == LuffyGear.BASE) {
			return;
		}
		leaveGear(p, cur, LuffyGear.BASE);
		edit(p, n -> {
			n.gear = LuffyGear.BASE.ordinal();
			n.gearChangeAt = now(p);
			n.guardUntil = 0L;
		});
		reconcile(p);
	}

	private static void gearBurst(ServerPlayer p, LuffyGear g) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1.0, 0);
		switch (g) {
			case GEAR2 -> {
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 40, 0.5, 0.8, 0.5, 0.06);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.8f);
			}
			case GEAR3 -> {
				level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0.05);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 1.2f, 0.6f);
			}
			case BOUNDMAN, SNAKEMAN, TANKMAN -> {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 60, 0.7, 1.0, 0.7, 0.04);
				level.sendParticles(dust(g.colour, 2.0f), c.x, c.y, c.z, 40, 0.8, 1.0, 0.8, 0.0);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 1.6f, 0.4f);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
			}
			case GEAR5 -> {
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 80, 1.0, 1.2, 1.0, 0.08);
				level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 1.0, 1.2, 1.0, 0.05);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 2.0f, 0.7f);
			}
			default -> level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 10, 0.3, 0.5, 0.3, 0.02);
		}
	}

	// ---------------------------------------------------------------- flight (Bounce Flight, Cloud Step)

	public static boolean flying(Player p) {
		LuffyState s = peek(p);
		return s != null && s.flying;
	}

	static void toggleFlight(ServerPlayer p) {
		if (flying(p)) {
			stopFlight(p);
			return;
		}
		edit(p, n -> n.flying = true);
		if (!p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
		if (p.onGround()) {
			com.projecthero.mod.hero.power.AbilityHelpers.launchSelf(p, new Vec3(p.getDeltaMovement().x, 0.7, p.getDeltaMovement().z));
		}
	}

	static void stopFlight(ServerPlayer p) {
		LuffyState s = peek(p);
		if (s != null && s.flying) {
			edit(p, n -> n.flying = false);
			if (!p.getAbilities().instabuild && !p.isSpectator()) {
				p.getAbilities().mayfly = false;
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
			}
		}
	}

	// ---------------------------------------------------------------- unlocks

	/** A move was used in {@code gear}: the ladder. */
	public static void countUse(ServerPlayer p, LuffyGear gear) {
		LuffyState s = state(p);
		if (gear == LuffyGear.GEAR2 && !s.gear3) {
			s.gear2Uses++;
			if (s.gear2Uses >= LuffyConfig.GEAR3_USES) {
				unlock(p, LuffyGear.GEAR3);
			}
		} else if (gear == LuffyGear.GEAR3 && s.gear3 && !s.gear4) {
			s.gear3Uses++;
			if (s.gear3Uses >= LuffyConfig.GEAR4_USES) {
				unlock(p, LuffyGear.BOUNDMAN);
			}
		}
	}

	/** Unlocks a Gear (and the ones before it). Gear 5 also plays the awakening when {@code scene}. */
	public static void unlock(ServerPlayer p, LuffyGear g) {
		edit(p, n -> {
			if (g == LuffyGear.GEAR3 || g.fourth || g.fifth) {
				n.gear3 = true;
				n.gear2Uses = Math.max(n.gear2Uses, LuffyConfig.GEAR3_USES);
			}
			if (g.fourth || g.fifth) {
				n.gear4 = true;
				n.gear3Uses = Math.max(n.gear3Uses, LuffyConfig.GEAR4_USES);
			}
			if (g.fifth) {
				n.gear5 = true;
			}
		});
		String key = g.fifth ? "gear5" : g.fourth ? "gear4" : "gear3";
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.luffy.unlock_title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("projecthero.luffy.unlock." + key)));
		p.displayClientMessage(Component.translatable("message.projecthero.luffy.unlocked." + key).withStyle(ChatFormatting.GOLD), false);
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.0f);
	}

	/** Locks every Gear above Gear 2 again (testing). */
	public static void lockAll(ServerPlayer p) {
		dropToBase(p);
		edit(p, n -> {
			n.gear3 = n.gear4 = n.gear5 = false;
			n.gear2Uses = n.gear3Uses = 0;
			n.lockoutUntil = 0L;
		});
		reconcile(p);
	}

	public static void setUses(ServerPlayer p, int gear2, int gear3) {
		edit(p, n -> {
			n.gear2Uses = gear2;
			n.gear3Uses = gear3;
		});
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(ServerPlayer p) {
		LuffyState s = peek(p); // v0.18.8: through peek, so a held-back Luffy doesn't tick
		if (s == null || !s.hasPower) {
			return;
		}
		long now = now(p);
		Long prev = LAST_TICK.put(p.getUUID(), now);
		if (prev != null && prev == now) {
			return;
		}
		LuffyGear g = LuffyGear.byOrdinal(s.gear);
		// the sea's curse
		if (submerged(p)) {
			if (g != LuffyGear.BASE) {
				dropToBase(p);
				say(p, "message.projecthero.luffy.water", ChatFormatting.AQUA);
				g = LuffyGear.BASE;
				s = state(p);
			}
			if (s.flying) {
				stopFlight(p);
			}
			Vec3 v = p.getDeltaMovement();
			if (v.y > -LuffyConfig.SINK) {
				p.setDeltaMovement(v.x * 0.6, -LuffyConfig.SINK, v.z * 0.6);
				p.hurtMarked = true;
			}
			if (!p.getAbilities().instabuild && p.getAirSupply() > -19 && !p.hasEffect(MobEffects.WATER_BREATHING) && !p.hasEffect(MobEffects.CONDUIT_POWER)) {
				p.setAirSupply(p.getAirSupply() - 1); // twice as fast as anyone else's
			}
			if (now % 20 == 0) {
				PowerToggles.effect(p, MobEffects.WEAKNESS, 1, false);
			}
		}
		// stamina
		float drain = g.drain + (s.armament ? LuffyConfig.ARMAMENT_DRAIN : 0f) + (s.observation ? LuffyConfig.OBSERVATION_DRAIN : 0f);
		boolean resting = now - s.lastMoveAt > LuffyConfig.REST_DELAY;
		float regen = g == LuffyGear.BASE && !submerged(p) ? (resting ? LuffyConfig.REST_REGEN : LuffyConfig.BASE_REGEN) : 0f;
		if (lockout(p) > 0 && !s.lockoutShrunk) {
			regen *= 0.5f;
		}
		if (p.getAbilities().instabuild) {
			drain = 0f;
		}
		s.stamina = Math.max(0f, Math.min(LuffyConfig.STAMINA_MAX, s.stamina + (regen - drain) / 20f));
		if (s.stamina <= 0f && g != LuffyGear.BASE) {
			dropToBase(p);
			say(p, "message.projecthero.luffy.out_of_stamina", ChatFormatting.RED);
			s = state(p);
			g = LuffyGear.BASE;
		}
		if ((s.armament || s.observation) && s.stamina <= 0f) {
			edit(p, n -> {
				n.armament = false;
				n.observation = false;
			});
			s = state(p);
		}
		// the lockout's end
		if (s.lockoutUntil > 0L && now >= s.lockoutUntil) {
			edit(p, n -> {
				n.lockoutUntil = 0L;
				n.lockoutShrunk = false;
			});
			reconcile(p);
			p.displayClientMessage(Component.translatable("message.projecthero.luffy.lockout_over").withStyle(ChatFormatting.GREEN), true);
			s = state(p);
		}
		if (shrunk(p) && now % 20 == 0) {
			PowerToggles.effect(p, MobEffects.WEAKNESS, 1, false);
		} else if (lockout(p) > 0 && now % 20 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, true));
		}
		// flight ends on landing (and out of the flying Gears)
		if (s.flying) {
			if (!(g == LuffyGear.BOUNDMAN || g == LuffyGear.GEAR5)) {
				stopFlight(p);
			} else if (!p.getAbilities().flying && !p.getAbilities().instabuild) {
				p.getAbilities().flying = true;
				p.getAbilities().mayfly = true;
				p.onUpdateAbilities();
			}
		}
		if (g == LuffyGear.BOUNDMAN && p.onGround() && !s.flying && now % 14 == 0 && p.isAlive() && !LuffyScenes.playing(p)) {
			// Boundman can't stand still: he bounces
			p.setDeltaMovement(p.getDeltaMovement().x, 0.42, p.getDeltaMovement().z);
			p.hurtMarked = true;
		}
		gearFx(p, g, now);
		if (now % 20 == 0) {
			reconcile(p);
			observationPing(p);
		}
		LuffyKit.tick(p);
		LuffyAbilityManager.tick(p);
		if (now % LuffyConfig.SYNC_INTERVAL == 0) {
			save(p, state(p).copy());
		}
	}

	/** Observation Haki: hostile mobs near glow for a moment. */
	private static void observationPing(ServerPlayer p) {
		if (!observation(p)) {
			return;
		}
		for (var e : com.projecthero.mod.hero.power.AbilityHelpers.hostilesAround(p, p.position(), 24.0)) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
		}
	}

	/** Steam, smoke and cloud wisps. */
	private static void gearFx(ServerPlayer p, LuffyGear g, long now) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position();
		double h = p.getBbHeight();
		switch (g) {
			case GEAR2 -> {
				if (now % 3 == 0) {
					level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + h * 0.6, c.z, 2, 0.3, h * 0.3, 0.3, 0.02);
					level.sendParticles(dust(0xFF8FB4, 0.9f), c.x, c.y + h * 0.5, c.z, 1, 0.3, h * 0.3, 0.3, 0.0);
				}
			}
			case BOUNDMAN, SNAKEMAN, TANKMAN -> {
				if (now % 2 == 0) {
					level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + h * 0.9, c.z, 1, 0.4, 0.2, 0.4, 0.01);
					level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + h * 0.5, c.z, 2, 0.5, h * 0.3, 0.5, 0.01);
				}
			}
			case GEAR5 -> {
				if (now % 2 == 0) {
					level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + h * 0.9, c.z, 1, 0.5, 0.2, 0.5, 0.01);
					level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + h * 0.5, c.z, 3, 0.6, h * 0.4, 0.6, 0.01);
				}
			}
			default -> {
			}
		}
	}

	/** A coloured chat style. */
	static final class Style {
		static net.minecraft.network.chat.Style of(int rgb) {
			return net.minecraft.network.chat.Style.EMPTY.withColor(rgb);
		}
	}
}
