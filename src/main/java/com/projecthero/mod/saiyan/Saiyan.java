package com.projecthero.mod.saiyan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * The single server-side API of the Saiyan core (v0.18.2: the forms rebuild). The numbers are in {@link SaiyanConfig} and
 * {@link SaiyanForm}; stepping between forms is {@link SaiyanForms}, the moon and tail {@link SaiyanMoon}, the moves
 * {@link SaiyanKit} (routed by {@link SaiyanAbilityManager}).
 *
 * <ul>
 *   <li><b>The body</b>: 40 max health, faster, knockback resistance, a 2-block jump, Regeneration I, no fall damage at all
 *   (v0.18.3, {@link SaiyanDamage}), hunger 25% faster.</li>
 *   <li><b>Ki</b> (100, up to 200 with Zenkai; v0.18.5, was 200 and 300): +2 a second in Base and Full Power Super Saiyan; V charges it; every other form
 *   drains it, and at 0 the Saiyan drops to Base, Exhausted.</li>
 *   <li><b>Power %</b> ({@link #powered}): the only thing that scales a move's damage, inside that move's fixed range.</li>
 *   <li><b>Battle Hunger</b>: melee hits give Ki. <b>Zenkai</b>: surviving a near death raises max Ki for good.</li>
 * </ul>
 */
public final class Saiyan {
	public static final String KEY = "saiyan";
	/** Progress: bonus max Ki, and when the next one can come. */
	public static final String ZENKAI = "zen", ZENKAI_AT = "zen_at";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("saiyan_health");
	private static final ResourceLocation SPEED_ID = PowerToggles.id("saiyan_speed");
	private static final ResourceLocation ATTACK_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("saiyan_attack"));
	private static final ResourceLocation ATTACK_SPEED_ID = PowerToggles.id("saiyan_attack_speed");
	private static final ResourceLocation KNOCKBACK_ID = PowerToggles.id("saiyan_knockback");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("saiyan_jump");
	private static final ResourceLocation SAFE_FALL_ID = PowerToggles.id("saiyan_safe_fall");
	private static final ResourceLocation FORM_SPEED_ID = PowerToggles.id("saiyan_form_speed");
	private static final ResourceLocation FORM_ARMOR_ID = PowerToggles.id("saiyan_form_armor");

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();
	/** The last blow either way; the last one taken from a creature; the last either way with a boss. */
	private static final Map<UUID, Long> LAST_COMBAT = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_WOUND = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_BOSS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_WITHER_HIT = new ConcurrentHashMap<>();
	/** Dropped below 10% health in this fight. */
	private static final Map<UUID, Boolean> NEAR_DEATH = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_HUNGER = new ConcurrentHashMap<>();
	/** The Ki last sent to the clients. */
	private static final Map<UUID, Float> SENT_KI = new ConcurrentHashMap<>();
	private static final List<Map<UUID, ?>> SESSION = List.of(LAST_MESSAGE, LAST_TICK, LAST_COMBAT, LAST_WOUND, LAST_BOSS, LAST_WITHER_HIT, NEAR_DEATH,
			LAST_HUNGER, SENT_KI);

	private Saiyan() {
	}

	public static void clearSessionState() {
		SESSION.forEach(Map::clear);
		SaiyanFlight.clearSessionState();
		com.projecthero.mod.saiyan.beacon.KiTransmission.clearSessionState();
		SaiyanForms.clearSessionState();
		SaiyanMoon.clearSessionState();
		SaiyanApeControl.clearSessionState();
		SaiyanUltraInstinct.clearSessionState();
		SaiyanAbilityManager.clearSessionState();
		SaiyanKit.clearSessionState();
	}

	static void forget(UUID id) {
		SESSION.forEach(m -> m.remove(id));
		SaiyanFlight.forget(id);
		SaiyanForms.forget(id);
		SaiyanMoon.forget(id);
		SaiyanApeControl.forget(id);
		SaiyanUltraInstinct.forget(id);
		SaiyanAbilityManager.forget(id);
	}

	// ---------------------------------------------------------------- state (client and server)

	public static SaiyanState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.SAIYAN_STATE);
	}

	static void save(ServerPlayer player, SaiyanState state) {
		player.setAttached(ModAttachments.SAIYAN_STATE, state);
	}

	public static SaiyanState peek(Player player) {
		return player.getAttachedOrElse(ModAttachments.SAIYAN_STATE, null);
	}

	public static boolean hasPower(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.hasPower;
	}

	private static long now(Player player) {
		return player.level().getGameTime();
	}

	/** {@link SaiyanForm#BASE} without the power. Client-safe, like every read here. */
	public static SaiyanForm form(Player player) {
		SaiyanState s = peek(player);
		return s == null || !s.hasPower ? SaiyanForm.BASE : s.form;
	}

	/** Any form that isn't Base. */
	public static boolean transformed(Player player) {
		return form(player) != SaiyanForm.BASE;
	}

	/** Great Ape and Super Saiyan 4 need it. */
	public static boolean hasTail(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.hasPower && !s.has(SaiyanMoon.TAIL);
	}

	/** The form's Power, 0..1. */
	public static float power(Player player) {
		return form(player).power + com.projecthero.mod.saiyan.potara.Potara.powerBonus(player) // v0.18.2: a Potara fusion, +30%
				+ SaiyanUltraEgo.bonus(player); // v0.18.7 Vegeta path: Ultra Ego's stacks
	}

	/** A move's value at the form's Power %: {@code at0} in Base, {@code at100} in Mastered Ultra Instinct. */
	public static float powered(Player player, float at0, float at100) {
		return at0 + (at100 - at0) * power(player);
	}

	public static float ki(Player player) {
		SaiyanState s = peek(player);
		return s == null ? 0f : s.ki;
	}

	/** 100, plus what Zenkai has earned (kept as it was from older saves: +100 is the 200 maximum). */
	public static float kiMax(Player player) {
		SaiyanState s = peek(player);
		return SaiyanConfig.KI_MAX + (s == null ? 0L : s.get(ZENKAI));
	}

	/** V is charging Ki (the charge aura). */
	public static boolean charging(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.hasPower && s.charging;
	}

	public static boolean isFlying(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.hasPower && s.flying;
	}

	/** Any Kaioken is burning: I, II, III or Blue's. */
	public static boolean kaioken(Player player) {
		return form(player).kaioken();
	}

	/** Fighting a significantly stronger enemy right now. */
	public static boolean strongFoe(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.hasPower && s.strongFoeUntil > now(player);
	}

	/**
	 * Ticks since the player last changed form (the transformation burst plays over the first
	 * {@link SaiyanConfig#TRANSFORM_BURST_TICKS}); {@link Integer#MAX_VALUE} without the power or before any change.
	 */
	public static int transformingTicks(Player player) {
		SaiyanState s = peek(player);
		if (s == null || !s.hasPower || s.formSince <= 0L) {
			return Integer.MAX_VALUE;
		}
		return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, now(player) - s.formSince));
	}

	/** Ki a second V held gives, in place of the natural regen. None until {@code chargeSince}: a Mastered dodge puts that off. */
	public static float chargeRate(Player player) {
		SaiyanState s = peek(player);
		return s == null || !s.charging || now(player) < s.chargeSince ? 0f
				: SaiyanConfig.CHARGE_RATE * com.projecthero.mod.saiyan.item.SaiyanOutfitItem.kiMultiplier(player); // v0.18.2: a full outfit, +30%
	}

	/** Ki a second that comes back on its own: Base and Full Power Super Saiyan only, halved while Exhausted. */
	public static float kiRegen(Player player) {
		SaiyanForm f = form(player);
		if (!hasPower(player) || charging(player) || f != SaiyanForm.BASE && f != SaiyanForm.SSJ_FULL) {
			return 0f;
		}
		float outfit = com.projecthero.mod.saiyan.item.SaiyanOutfitItem.kiMultiplier(player); // v0.18.2: a full outfit, +30%
		return (SaiyanForms.exhaustedTicks(player) > 0 ? SaiyanConfig.KI_REGEN * 0.5f : SaiyanConfig.KI_REGEN) * outfit;
	}

	/** Ki a second the form takes. */
	public static float kiDrain(Player player) {
		// v0.18.5: nothing drains while a cutscene plays (the God ritual, the Blue awakening)
		if (player instanceof ServerPlayer sp && com.projecthero.mod.cinematic.Cinematics.playing(sp)) {
			return 0f;
		}
		return player.getAbilities().instabuild ? 0f : form(player).drain;
	}

	/** Extra walking speed of the form (Kaioken). */
	private static double formSpeed(SaiyanForm f) {
		int k = f == SaiyanForm.SSB_KAIOKEN ? 3 : f.kaiokenLevel();
		return k == 0 ? 0.0 : SaiyanConfig.KAIOKEN_SPEED[k - 1];
	}

	/** Sprint-flying with the boost on. */
	public static boolean boosting(Player player) {
		return isFlying(player) && com.projecthero.mod.flight.FlightBoost.on(player);
	}

	/** N: the Saiyan hair is off and their own skin shows. */
	public static boolean hairOff(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.has(SaiyanState.HAIR_OFF);
	}

	/**
	 * v0.18.3 (user: "pressing N opens a menu to choose whether you want the saiyan hair to be on or off and also if u want the saiyan
	 * tail to wrap around your waist"): the tail is drawn coiled round the waist. Looks only: a wrapped tail is still a tail (the moon,
	 * Great Ape and Super Saiyan 4 don't care), and the client draws it loose again while he is a Great Ape.
	 */
	public static boolean tailWrapped(Player player) {
		SaiyanState s = peek(player);
		return s != null && s.has(SaiyanState.TAIL_WRAP);
	}

	/**
	 * The Saiyan Look menu's choices as bits (the SET_LOOK payload's argument). v0.18.3: hair off, tail wrapped. v0.18.5 (user): Super
	 * Saiyan 4's red fur, waist sash and wristbands off. Every one is "on" (unset) by default. LOOK_POSES_OFF was the idle poses
	 * switch (removed in v0.18.5): the bit and its save key stay so old saves still load, and nothing reads them.
	 */
	public static final int LOOK_HAIR_OFF = 1, LOOK_TAIL_WRAP = 2, LOOK_FUR_OFF = 4, LOOK_SASH_OFF = 8, LOOK_BANDS_OFF = 16, LOOK_POSES_OFF = 32,
			LOOK_AURA_OFF = 64, // v0.18.7 (user): the form / Ki-charge aura hidden (looks only; beams and attack effects stay)
			LOOK_HAIR_VEGETA = 128; // v0.18.7 (user): Vegeta's hair style instead of the Goku-style hairs
	private static final String[] LOOK_KEYS = { SaiyanState.HAIR_OFF, SaiyanState.TAIL_WRAP, SaiyanState.SSJ4_FUR_OFF, SaiyanState.SSJ4_SASH_OFF,
			SaiyanState.SSJ4_BANDS_OFF, SaiyanState.POSES_OFF, SaiyanState.AURA_OFF, SaiyanState.HAIR_VEGETA };

	/** The look bits saved for this player (0 = everything as it comes). Client-safe. */
	public static int lookBits(Player player) {
		SaiyanState s = peek(player);
		int bits = 0;
		for (int i = 0; s != null && i < LOOK_KEYS.length; i++) {
			if (s.has(LOOK_KEYS[i])) {
				bits |= 1 << i;
			}
		}
		return bits;
	}

	/** One look bit set for this player. Client-safe. */
	public static boolean look(Player player, int bit) {
		return (lookBits(player) & bit) != 0;
	}

	/** v0.18.3: the Saiyan Look menu's choices, kept for good (relog, death) and synced to every client with the rest of the state. */
	public static void setLook(ServerPlayer player, int bits) {
		SaiyanState n = state(player).copy();
		if (lookBits(player) == (bits & ((1 << LOOK_KEYS.length) - 1))) {
			return;
		}
		for (int i = 0; i < LOOK_KEYS.length; i++) {
			flag(n, LOOK_KEYS[i], (bits & (1 << i)) != 0);
		}
		save(player, n);
	}

	/** The two v0.18.3 choices, keeping the rest. */
	public static void setLook(ServerPlayer player, boolean hairOff, boolean tailWrapped) {
		int bits = lookBits(player) & ~(LOOK_HAIR_OFF | LOOK_TAIL_WRAP);
		setLook(player, bits | (hairOff ? LOOK_HAIR_OFF : 0) | (tailWrapped ? LOOK_TAIL_WRAP : 0));
	}

	private static void flag(SaiyanState s, String key, boolean on) {
		if (on) {
			s.progress.put(key, 1L);
		} else {
			s.progress.remove(key);
		}
	}

	public static void toggleHair(ServerPlayer player) {
		SaiyanState n = state(player).copy();
		boolean off = !n.has(SaiyanState.HAIR_OFF);
		if (off) {
			n.progress.put(SaiyanState.HAIR_OFF, 1L);
		} else {
			n.progress.remove(SaiyanState.HAIR_OFF);
		}
		save(player, n);
		player.displayClientMessage(Component.translatable(off ? "message.projecthero.saiyan.hair_off" : "message.projecthero.saiyan.hair_on")
				.withStyle(ChatFormatting.GRAY), true);
	}

	public static int cooldownRemaining(Player player, String id) {
		SaiyanState s = peek(player);
		Long ready = s == null ? null : s.abilityReadyAt.get(id);
		return ready == null ? 0 : (int) Math.max(0L, ready - now(player));
	}

	/** Starts a cooldown exactly as given (the kit shortens its own for the form first). */
	public static void startCooldown(ServerPlayer player, String id, int ticks) {
		long now = now(player);
		SaiyanState n = state(player).copy();
		n.abilityReadyAt.values().removeIf(t -> t <= now); // the map is sent with the bar: only what still runs
		if (ticks > 0) {
			n.abilityReadyAt.put(id, now + ticks);
		}
		save(player, n);
	}

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		say(player, Component.translatable(key, args).withStyle(colour));
	}

	/** On the action bar, at most one every half second. */
	static void say(ServerPlayer player, Component text) {
		long now = now(player);
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(text, true);
	}

	// ---------------------------------------------------------------- Ki

	/** Spends Ki if there is enough. False (and nothing spent, "Not enough Ki" shown) if not. Creative never pays. */
	public static boolean spendKi(ServerPlayer player, float amount) {
		SaiyanState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		if (player.getAbilities().instabuild || amount <= 0f) {
			return true;
		}
		if (s.ki + 1.0e-3f < amount) {
			say(player, "message.projecthero.saiyan.no_ki", ChatFormatting.GRAY);
			return false;
		}
		setKi(player, s.ki - amount);
		return true;
	}

	public static void addKi(ServerPlayer player, float amount) {
		if (hasPower(player)) {
			setKi(player, state(player).ki + amount);
		}
	}

	/** Clamped to 0..max. */
	public static void setKi(ServerPlayer player, float value) {
		SaiyanState n = state(player).copy();
		n.ki = Math.max(0f, Math.min(kiMax(player), value));
		save(player, n);
		SENT_KI.put(player.getUUID(), n.ki);
	}

	/** Zenkai's bonus to max Ki, 0..100. */
	public static void setZenkai(ServerPlayer player, int bonus) {
		SaiyanState n = state(player).copy();
		n.progress.put(ZENKAI, (long) Math.max(0, Math.min(SaiyanConfig.ZENKAI_MAX, bonus)));
		save(player, n);
		setKi(player, n.ki);
	}

	/** V held: charge Ki. Nothing else can be done meanwhile but change form. */
	public static void setCharging(ServerPlayer player, boolean on) {
		SaiyanState s = state(player);
		if (s.charging == on || on && (!SaiyanAbilityManager.canAct(player) || s.form.ape())) {
			return;
		}
		SaiyanState n = s.copy();
		n.charging = on;
		// a dodge's pause outlasts letting go of V and pressing it again
		n.chargeSince = Mth.clamp(s.chargeSince, now(player), now(player) + SaiyanUltraInstinct.CHARGE_BREAK);
		save(player, n);
		if (on) {
			SaiyanKit.cancel(player); // a volley still going
			// the power-up swell; the loop that follows is the client's (SaiyanLoopSounds)
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SaiyanSounds.KI_CHARGE_START, SoundSource.PLAYERS, 0.7f, 1.0f);
		}
	}

	// ---------------------------------------------------------------- the fight hooks

	/** Took damage from {@code attacker} (null for none), and lived. */
	static void onHurt(ServerPlayer player, LivingEntity attacker) {
		if (attacker == null || attacker == player) {
			return;
		}
		LAST_WOUND.put(player.getUUID(), now(player));
		noteFoe(player, attacker);
		SaiyanUltraInstinct.onHurt(player);
	}

	/** Landed a hit on {@code target} that it survived. */
	static void onHitLanded(ServerPlayer player, LivingEntity target) {
		noteFoe(player, target);
		if (target instanceof WitherBoss && form(player).firstSuper()) {
			LAST_WITHER_HIT.put(player.getUUID(), now(player));
		}
	}

	/** Battle Hunger: a melee hit gives 1 Ki, a combo finisher 2. Transformed, at most once every 2 s. */
	public static void battleHunger(ServerPlayer player, boolean finisher) {
		SaiyanForm f = form(player);
		if (f.ape()) {
			return;
		}
		if (f != SaiyanForm.BASE) {
			long now = now(player);
			Long last = LAST_HUNGER.get(player.getUUID());
			if (last != null && now >= last && now - last < SaiyanConfig.HUNGER_FORM_GAP) {
				return;
			}
			LAST_HUNGER.put(player.getUUID(), now);
		}
		addKi(player, finisher ? SaiyanConfig.HUNGER_FINISH_KI : SaiyanConfig.HUNGER_KI);
	}

	/** v0.18.5: hit or hurt by a boss lately (Super Saiyan's awakenings need it). */
	public static boolean inBossFight(Player player) {
		return within(LAST_BOSS, player, SaiyanConfig.COMBAT_OVER);
	}

	/** Tests and film harnesses: as if a boss fight had just begun. */
	public static void markBossFight(Player player) {
		LAST_BOSS.put(player.getUUID(), now(player));
		LAST_COMBAT.put(player.getUUID(), now(player));
	}

	/** A significantly stronger enemy: a boss, or at least 1.5x the Saiyan's max health. */
	public static boolean isStronger(Player player, LivingEntity foe) {
		return foe != null && foe != player && foe.isAlive()
				&& (TitanCombat.isBoss(foe) || foe.getMaxHealth() >= player.getMaxHealth() * SaiyanConfig.STRONG_HEALTH_RATIO);
	}

	private static void noteFoe(ServerPlayer player, LivingEntity foe) {
		long now = now(player);
		LAST_COMBAT.put(player.getUUID(), now);
		if (TitanCombat.isBoss(foe)) {
			LAST_BOSS.put(player.getUUID(), now);
		}
		SaiyanState s = state(player);
		// only the Ultra Instinct trial reads it: no need to re-send it on every blow
		if (isStronger(player, foe) && s.strongFoeUntil < now + SaiyanConfig.STRONG_WINDOW - 20) {
			SaiyanState n = s.copy();
			n.strongFoeUntil = now + SaiyanConfig.STRONG_WINDOW;
			save(player, n);
		}
	}

	private static boolean within(Map<UUID, Long> map, Player player, int ticks) {
		Long at = map.get(player.getUUID());
		long now = now(player);
		return at != null && now >= at && now - at <= ticks;
	}

	/** Something died: a pet's or ally's death can awaken Super Saiyan, the Wither's unlocks Super Saiyan 2. */
	static void onDeath(LivingEntity dead, DamageSource source) {
		if (!(dead.level() instanceof ServerLevel level)) {
			return;
		}
		boolean wither = dead instanceof WitherBoss;
		UUID owner = wither ? null : HeroTargets.petOwnerOf(dead);
		if (!wither && owner == null && !(dead instanceof Player)) {
			return;
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p == dead || !p.isAlive() || p.isSpectator() || !hasPower(p)) {
				continue;
			}
			boolean killer = source.getEntity() == p;
			if (wither) {
				if (form(p).firstSuper() && SaiyanForms.ssj2Ready(p) && (killer || within(LAST_WITHER_HIT, p, SaiyanConfig.COMBAT_OVER))
						&& p.distanceTo(dead) <= SaiyanConfig.WITHER_RANGE) {
					SaiyanForms.unlock(p, SaiyanForms.SSJ2, SaiyanForm.SSJ2);
				}
			} else if (!killer && p.distanceTo(dead) <= SaiyanConfig.SSJ_LOSS_RANGE && inBossFight(p) // v0.18.5: only while fighting a boss
					&& (p.getUUID().equals(owner) || dead instanceof Player && Squads.areAllies(p, dead))) {
				SaiyanForms.awaken(p);
			}
		}
	}

	// ---------------------------------------------------------------- the power

	/** Saiyan Blood, a random roll or the command. False if the player already holds it (or someone else does). */
	public static boolean grant(ServerPlayer player) {
		if (hasPower(player) || com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		SaiyanState s = state(player).copy(); // what was earned before comes back
		s.hasPower = true;
		s.form = SaiyanForm.BASE;
		s.formSince = now(player);
		save(player, s);
		setKi(player, kiMax(player));
		reconcile(player);
		player.setHealth(player.getMaxHealth());
		ServerLevel level = player.serverLevel();
		Vec3 c = player.position().add(0, 1.0, 0);
		level.playSound(null, c.x, c.y, c.z, SaiyanSounds.TRANSFORM_BURST, SoundSource.PLAYERS, 0.8f, 1.1f);
		level.sendParticles(dust(SaiyanForm.SSJ.auraColor, 2.0f), c.x, c.y, c.z, 30, 0.5, 0.9, 0.5, 0.0);
		player.connection.send(new ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.saiyan.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.saiyan.subtitle").withStyle(ChatFormatting.YELLOW)));
		player.displayClientMessage(Component.translatable("message.projecthero.saiyan.acquired").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.saiyan.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	/** The power goes; unlocks, mastery and Zenkai are kept for if it ever comes back. */
	public static void revoke(ServerPlayer player) {
		clearTransient(player);
		SaiyanState n = new SaiyanState();
		n.progress.putAll(state(player).progress);
		n.progress.remove(SaiyanForms.EXHAUSTED);
		n.progress.remove(SaiyanForms.LOCKOUT);
		SaiyanForms.clearRecovery(n); // v0.18.7
		save(player, n);
		reconcile(player);
		forget(player.getUUID());
	}

	/** Death, a new world, leaving: the charge, the running move, the flight and an ape end. Other forms stay. */
	public static void clearTransient(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		setCharging(player, false);
		SaiyanKit.cancel(player);
		SaiyanMoon.end(player, true, false);
		SaiyanFlight.stop(player);
		reconcile(player);
	}

	public static void onPlayerJoin(ServerPlayer player) {
		clearTransient(player);
	}

	/** A new body: Base, a full bar, not Exhausted. Cooldowns and progress stay. */
	public static void onPlayerRespawn(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		SaiyanState n = state(player).copy();
		n.form = SaiyanForm.BASE;
		n.charging = false;
		n.flying = false;
		n.strongFoeUntil = 0L;
		n.progress.remove(SaiyanForms.EXHAUSTED);
		n.progress.remove(SaiyanForms.LOCKOUT);
		SaiyanForms.clearRecovery(n); // v0.18.7
		save(player, n);
		forget(player.getUUID());
		setKi(player, kiMax(player));
		reconcile(player);
	}

	public static DustParticleOptions dust(int argb, float size) {
		return new DustParticleOptions(new Vector3f(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f), size);
	}

	// ---------------------------------------------------------------- stats

	public static void reconcile(ServerPlayer player) {
		boolean on = hasPower(player);
		SaiyanForm f = form(player);
		double knockback = f.firstSuper() ? SaiyanConfig.SSJ_KNOCKBACK_RESIST : SaiyanConfig.KNOCKBACK_RESIST;
		double armor = f == SaiyanForm.SSJ4 ? SaiyanConfig.SSJ4_ARMOR : f.ape() ? SaiyanConfig.APE_ARMOR : 0.0;
		AttributeModifier.Operation add = AttributeModifier.Operation.ADD_VALUE;
		AttributeModifier.Operation share = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
		stat(player, Attributes.MAX_HEALTH, HEALTH_ID, on ? SaiyanConfig.HEALTH_BONUS : 0.0, add);
		stat(player, Attributes.MOVEMENT_SPEED, SPEED_ID, on ? SaiyanConfig.SPEED_BONUS : 0.0, share);
		stat(player, Attributes.ATTACK_DAMAGE, ATTACK_ID, on ? SaiyanConfig.MELEE_BONUS : 0.0, add);
		stat(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, on ? SaiyanConfig.ATTACK_SPEED_BONUS : 0.0, share);
		stat(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, on ? knockback : 0.0, add);
		stat(player, Attributes.JUMP_STRENGTH, JUMP_ID, on ? SaiyanConfig.JUMP_BONUS : 0.0, add);
		stat(player, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID, on ? SaiyanConfig.SAFE_FALL_BONUS : 0.0, add);
		stat(player, Attributes.MOVEMENT_SPEED, FORM_SPEED_ID, formSpeed(f), share);
		stat(player, Attributes.ARMOR, FORM_ARMOR_ID, armor, add);
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/** 0 takes the modifier off. */
	private static void stat(ServerPlayer player, Holder<Attribute> attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
		if (amount != 0.0) {
			PowerToggles.modifier(player, attr, id, amount, op);
		} else {
			PowerToggles.clearModifier(player, attr, id);
		}
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		long now = now(player);
		UUID id = player.getUUID();
		Long prev = LAST_TICK.put(id, now);
		if (prev != null && prev == now) {
			return;
		}
		if (player.isAlive()) {
			tickKi(player);
			tickForm(player, now);
			tickFight(player, now);
			SaiyanForms.master(player);
			SaiyanUltraInstinct.tick(player);
			SaiyanUltraEgo.tick(player); // v0.18.7 Vegeta path
			SaiyanMoon.tick(player);
		}
		if (player.tickCount % 20 == 0) {
			reconcile(player);
		}
		SaiyanFlight.tick(player);
		SaiyanAbilityManager.tick(player);
		SaiyanKit.tick(player);
		if (now % SaiyanConfig.SYNC_INTERVAL == 0) {
			float ki = ki(player);
			Float sent = SENT_KI.get(id);
			if (sent == null || sent != ki || transformed(player) && now % SaiyanConfig.SLOW_SYNC_INTERVAL == 0) {
				SENT_KI.put(id, ki);
				save(player, state(player).copy());
			}
		}
	}

	private static void tickKi(ServerPlayer player) {
		SaiyanState s = state(player);
		float perSecond = kiRegen(player) + chargeRate(player) - kiDrain(player);
		s.ki = Math.max(0f, Math.min(kiMax(player), s.ki + perSecond / 20f)); // in place: re-sent every few ticks
		if (s.ki > 0f || player.getAbilities().instabuild) {
			return;
		}
		if (s.form != SaiyanForm.BASE && !s.form.ape()) {
			SaiyanForms.exhaust(player);
		}
	}

	/** Regeneration, Kaioken's burn, the healing of Super Saiyan 4 and God, and God's hidden Ki. */
	private static void tickForm(ServerPlayer player, long now) {
		SaiyanForm f = form(player);
		if (f.burn > 0f) {
			if (now % SaiyanConfig.BURN_EVERY == 0 && player.getHealth() > SaiyanConfig.BURN_FLOOR && !player.getAbilities().instabuild) {
				player.setHealth(Math.max(SaiyanConfig.BURN_FLOOR, player.getHealth() - f.burn * SaiyanConfig.BURN_EVERY / 20f));
			}
			return;
		}
		if (now % SaiyanConfig.REGEN_INTERVAL == 0) {
			player.heal(SaiyanConfig.REGEN_AMOUNT);
		}
		if (f == SaiyanForm.SSJ4 && now % SaiyanConfig.SSJ4_HEAL_EVERY == 0 && enemyWithin(player, SaiyanConfig.SSJ4_HEAL_RANGE)) {
			player.heal(1f);
		}
		if (f == SaiyanForm.SSG) {
			if (now % SaiyanConfig.SSG_HEAL_EVERY == 0) {
				player.heal(1f);
			}
			if (now % 10 == 0) {
				for (Mob m : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), m -> m.getTarget() == player)) {
					if (hiddenFrom(player, m)) {
						m.setTarget(null);
					}
				}
			}
		}
	}

	private static boolean enemyWithin(ServerPlayer player, double range) {
		for (LivingEntity e : HeroTargets.harmable(player.level(), player, player.getBoundingBox().inflate(range))) {
			if (e.isAlive() && e.distanceTo(player) <= range + e.getBbWidth() * 0.5 && HeroTargets.isHostile(player, e)) {
				return true;
			}
		}
		return false;
	}

	/** Super Saiyan God's calm Ki: mobs further than 16 blocks can't pick this player out (bosses can). */
	public static boolean hiddenFrom(Player player, Mob mob) {
		if (com.projecthero.mod.dampener.PowersOff.off(player)) { // v0.18.11: powers off
			return false;
		}
		return form(player) == SaiyanForm.SSG && mob.distanceToSqr(player) > SaiyanConfig.SSG_HIDE_RANGE * SaiyanConfig.SSG_HIDE_RANGE
				&& !TitanCombat.isBoss(mob);
	}

	/** What a fight can bring out: the Super Saiyan awakening and Zenkai. */
	private static void tickFight(ServerPlayer player, long now) {
		UUID id = player.getUUID();
		float share = player.getHealth() / player.getMaxHealth();
		if (share < SaiyanConfig.SSJ_UNLOCK_HEALTH && !SaiyanForms.has(player, SaiyanForms.SSJ) && within(LAST_BOSS, player, SaiyanConfig.COMBAT_OVER)) {
			SaiyanForms.awaken(player);
		}
		if (share < SaiyanConfig.ZENKAI_HEALTH && within(LAST_WOUND, player, SaiyanConfig.COMBAT_OVER)) {
			NEAR_DEATH.put(id, true);
		} else if (NEAR_DEATH.containsKey(id) && !within(LAST_COMBAT, player, SaiyanConfig.COMBAT_OVER)) {
			NEAR_DEATH.remove(id);
			zenkai(player, now);
		}
		// v0.18.5: the old charging-circle God Ritual is gone: God comes from the Ritual Beacon (saiyan.scene.GodRitual)
	}

	private static void zenkai(ServerPlayer player, long now) {
		SaiyanState s = state(player);
		int bonus = (int) s.get(ZENKAI);
		if (bonus >= SaiyanConfig.ZENKAI_MAX || now < s.get(ZENKAI_AT)) {
			return;
		}
		SaiyanState n = s.copy();
		n.progress.put(ZENKAI_AT, now + SaiyanConfig.ZENKAI_COOLDOWN);
		save(player, n);
		setZenkai(player, bonus + SaiyanConfig.ZENKAI_STEP);
		player.level().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SaiyanSounds.KI_CHARGE_START, SoundSource.PLAYERS, 0.9f, 1.15f);
		player.serverLevel().sendParticles(dust(0xFFFFB020, 1.6f), player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.4, 0.8, 0.4, 0.0);
		player.displayClientMessage(Component.translatable("message.projecthero.saiyan.zenkai", Math.round(kiMax(player)))
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
	}
}
