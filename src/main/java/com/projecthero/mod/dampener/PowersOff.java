package com.projecthero.mod.dampener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.PowerPassives;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.space.mars.trials.TrialsGuard;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Power Dampener + Power Cuffs: the one answer to "are this player's powers off, and why".
 *
 * <p>Powers go off through one state, worked out at the start of every server tick from the loaded dampeners ({@link DampenerFields}) and the
 * cuffs ({@link Cuffs}). While it is on:
 * <ul>
 *   <li><b>Keys</b>: {@link PowerSuppression} is held on the player, so every key, action packet and flight refuses (releases still pass).
 *       The packets that don't ask it are dropped by {@link #blocksPayload}.</li>
 *   <li><b>Transformations</b> end once, on the way in, through each power's own way out ({@link TrialsGuard#toBase}).</li>
 *   <li><b>Strength, speed, health, armour, size</b>: the powers' attribute modifiers stay on the player but don't count
 *       ({@link DampenedAttribute}). Nothing is taken away, so nothing can be lost.</li>
 *   <li><b>Toughness, dodges, death saves, drain, on-hit effects</b>: the powers' damage and click hooks are registered through
 *       {@link PowerHooks}, which skips them.</li>
 *   <li><b>Healing and buffs</b> a power gives in its own tick are refused ({@link #refusesHeal}, {@link #refusesEffect}).</li>
 *   <li><b>Anyone in the air</b> floats down.</li>
 * </ul>
 * Iron Man suits and the other machines are only weakened: see {@link DampenedTech}.
 */
public final class PowersOff {
	public static final int DAMPENED = 1, CUFFED = 2;
	/** v0.18.11: inside a Symbiote's mind trial, where everybody has only their own two hands. */
	public static final int MIND = 4;

	/** Why this player's powers are off (the bits above), for every client. Not saved: worked out again every tick. */
	public static final AttachmentType<Integer> STATE = AttachmentRegistry.create(ProjectHeroMod.id("powers_off"),
			b -> b.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));

	/**
	 * Loads this class, so {@link #STATE} is registered at start-up. Left to the first server tick, a player who had not opened a world of
	 * their own yet joined a friend without it ("Client does not support the syncable attachments projecthero:powers_off").
	 */
	static void initialize() {
	}

	/** What was put aside for one player. */
	private static final class Held {
		final ServerPlayer player;
		/** Hidden, endless effects a power had given; handed back when the powers return. */
		final List<MobEffectInstance> effects = new ArrayList<>();
		/** Came in off the ground: floats down, no fall damage until landed. */
		boolean falling;

		Held(ServerPlayer player) {
			this.player = player;
		}
	}

	/** Read by the packet filter on the network thread. */
	private static final Map<UUID, Integer> WHY = new ConcurrentHashMap<>();
	private static final Map<UUID, Held> HELD = new ConcurrentHashMap<>();
	/** The player whose powers are being ticked, or whose key is being handled, right now (server thread). */
	private static ServerPlayer acting;

	private PowersOff() {
	}

	// ---------------------------------------------------------------- questions

	/** Why {@code e}'s powers are off (0 = they aren't). Both sides, for any player. */
	public static int why(Entity e) {
		if (!(e instanceof Player p)) {
			return 0;
		}
		if (p.level().isClientSide()) {
			Integer s = p.getAttached(STATE);
			return s == null ? 0 : s;
		}
		return WHY.getOrDefault(p.getUUID(), 0);
	}

	public static boolean off(Entity e) {
		return why(e) != 0;
	}

	public static boolean dampened(Entity e) {
		return (why(e) & DAMPENED) != 0;
	}

	public static boolean cuffed(Entity e) {
		return (why(e) & CUFFED) != 0;
	}

	/** Is it a dampener or cuffs holding {@code e}'s powers (a mob's too), and not an Eraser's stare? */
	public static boolean heldOff(Entity e) {
		return off(e) || Cuffs.worn(e) != null || !e.level().isClientSide() && DampenerFields.covers(e);
	}

	/** Nobody flies with their powers off, on wings, jets or repulsors either. */
	public static boolean grounded(Player p) {
		return off(p);
	}

	// ---------------------------------------------------------------- every tick

	/** Start of the server tick: who is off now, who just got their powers back. */
	static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			int now = p.isSpectator() || !p.isAlive() ? 0
					: (DampenerFields.covers(p.level(), p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ()) ? DAMPENED : 0) | (Cuffs.cuffed(p) ? CUFFED : 0)
							| (com.projecthero.mod.symbiote.trial.SymbioteTrial.inTrial(p) ? MIND : 0);
			set(p, now);
			if (now != 0) {
				hold(p);
			}
		}
	}

	static void set(ServerPlayer p, int now) {
		UUID id = p.getUUID();
		Integer was = now == 0 ? WHY.remove(id) : WHY.put(id, now);
		Held held = HELD.get(id);
		if (held != null && held.player != p) { // respawned, or back from the End: a new body
			HELD.remove(id);
			held = null;
			was = null;
		}
		Integer shown = p.getAttached(STATE);
		if ((shown == null ? 0 : shown) != now) {
			if (now == 0) {
				p.removeAttached(STATE);
			} else {
				p.setAttached(STATE, now);
			}
		}
		if (now != 0 && (was == null || held == null)) {
			enter(p);
		} else if (now == 0 && held != null) {
			leave(p, held);
		}
	}

	/** Ticks the suppression is renewed for, every tick. */
	private static final int HOLD = 5;

	private static void enter(ServerPlayer p) {
		Held held = new Held(p);
		HELD.put(p.getUUID(), held);
		held.falling = !p.onGround() && !p.isInWater() && !p.isPassenger() && !(p.isCreative() && p.getAbilities().flying);
		TrialsGuard.toBase(p); // every form ends through its own way out, stowed armour comes back
		if (com.projecthero.mod.antman.AntMan.size(p) != com.projecthero.mod.antman.data.AntManState.SIZE_NORMAL) {
			com.projecthero.mod.antman.AntMan.setSize(p, com.projecthero.mod.antman.data.AntManState.SIZE_NORMAL);
		}
		DampenedTech.ground(p);
		PowerSuppression.suppress(p, HOLD);
		// the hidden effects a power keeps on its player
		for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) {
			if (e.getEffect().value().isBeneficial() && !e.isVisible() && !DampenedTech.suited(p)) {
				if (e.isInfiniteDuration()) {
					held.effects.add(new MobEffectInstance(e));
				}
				p.removeEffect(e.getEffect());
			}
		}
		mute(p, true);
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
	}

	private static void leave(ServerPlayer p, Held held) {
		HELD.remove(p.getUUID());
		if (PowerSuppression.remaining(p) <= HOLD) { // ours, not an Eraser's stare
			PowerSuppression.release(p);
		}
		mute(p, false);
		if (!p.isAlive()) {
			return;
		}
		for (MobEffectInstance e : held.effects) {
			if (!p.hasEffect(e.getEffect())) {
				p.addEffect(e);
			}
		}
		try {
			PowerPassives.reconcileActive(p);
			com.projecthero.mod.hero.ExperimentalPowers.reconcileToggles(p);
			com.projecthero.mod.power.ThorPassives.onPlayerRespawn(p);
			com.projecthero.mod.spider.SpiderPassives.backOn(p);
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.warn("[dampener] passives didn't come straight back for {}", p.getGameProfile().getName(), e);
		}
	}

	/** Every tick with the powers off. */
	private static void hold(ServerPlayer p) {
		PowerSuppression.suppress(p, HOLD);
		TrialsGuard.smallAgain(p);
		if (p.tickCount % 20 == 0) {
			mute(p, true); // an attribute that only just came into use
		}
		DampenedTech.ground(p);
		if (!p.isCreative() && !p.isSpectator() && (p.getAbilities().mayfly || p.getAbilities().flying)) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
		Held held = HELD.get(p.getUUID());
		if (held != null && held.falling) {
			if (p.onGround() || p.isInWater() || p.isPassenger() || p.onClimbable()) {
				held.falling = false;
				p.resetFallDistance();
			} else {
				p.resetFallDistance();
				if (p.getDeltaMovement().y < 0) {
					MobEffectInstance cur = p.getEffect(MobEffects.SLOW_FALLING);
					if (cur == null || cur.getDuration() < 10) {
						p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false, false));
					}
				}
			}
		}
	}

	/** Still floating down from where the powers cut out. */
	public static boolean floating(Player p) {
		Held held = HELD.get(p.getUUID());
		return held != null && held.falling;
	}

	/** The powers' numbers stop counting, or count again. Health keeps its share of the full bar. */
	private static void mute(ServerPlayer p, boolean on) {
		float share = p.getHealth() / Math.max(1f, p.getMaxHealth()), max = p.getMaxHealth();
		for (Holder<Attribute> a : BuiltInRegistries.ATTRIBUTE.asHolderIdMap()) {
			AttributeInstance i = p.getAttributes().hasAttribute(a) ? p.getAttribute(a) : null;
			if (i != null) {
				((DampenedAttribute) i).projecthero$dampen(on);
			}
		}
		if (p.isAlive() && Math.abs(p.getMaxHealth() - max) > 0.01f) {
			p.setHealth(Math.max(1f, share * p.getMaxHealth()));
		}
	}

	// ---------------------------------------------------------------- what the powers do in their own tick

	/** Runs a power tick or a power key of {@code p}: what it heals, gives and hits is known to come from a power. */
	public static void act(ServerPlayer p, Runnable powers) {
		ServerPlayer before = acting;
		acting = p;
		try {
			powers.run();
		} finally {
			acting = before;
		}
	}

	/** Is it {@code p}'s powers doing this? */
	public static boolean acting(Entity p) {
		return acting != null && acting == p;
	}

	/** {@code DampenedLivingMixin}: a power healing its own dampened player. */
	public static boolean refusesHeal(Entity e) {
		return acting == e && acting != null && off(e);
	}

	/** {@code DampenedLivingMixin}: a power buffing its own dampened player. */
	public static boolean refusesEffect(Entity e, Holder<MobEffect> effect) {
		return acting == e && acting != null && off(e) && effect.value().isBeneficial();
	}

	// ---------------------------------------------------------------- packets

	/** Power packets whose receivers don't ask {@link PowerSuppression} themselves. A new one goes here. */
	private static final java.util.Set<String> POWER_PACKETS = java.util.Set.of("adam_warlock_action", "alien_x_council", "beast_boy_pick",
			"black_panther_suit_toggle", "cap_shield_guard", "doom_armour_flight", "flash_ring_toggle", "flight_boost", "flight_power_toggle",
			"luffy_action", "mind_stone_hold", "raven_action", "rogue_flight", "rogue_psyche", "rogue_wheel", "sentry_action", "shazam_flight",
			"spider_glide", "stand_action", "starfire_action", "vision_action", "worthy_action");

	/** The packet filter (network thread): with cuffs on, nothing but the few packets that aren't an action gets through. */
	public static boolean blocksPayload(ServerPlayer player, ResourceLocation id) {
		if (player == null || id == null || !ProjectHeroMod.MOD_ID.equals(id.getNamespace())) {
			return false;
		}
		int why = WHY.getOrDefault(player.getUUID(), 0);
		String path = id.getPath();
		if ((why & (CUFFED | MIND)) != 0) {
			return !path.startsWith("squad_") && !path.startsWith("mars_trials_") && !path.startsWith("cuff_") && !path.startsWith("select_title")
					&& !path.startsWith("set_armour_look") && !path.contains("version");
		}
		return why != 0 && POWER_PACKETS.contains(path);
	}

	static void forget(ServerPlayer p) {
		WHY.remove(p.getUUID());
		HELD.remove(p.getUUID());
	}

	public static void clearSessionState() {
		WHY.clear();
		HELD.clear();
		acting = null;
	}
}
