package com.projecthero.mod.doomarmour;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.combat.MeleeBonus;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.data.DoomArmourState;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>Doom's Armour</b>, the reward for beating Doctor Doom (Hero-Tier, Primary). The server-side API: the power, the armour on
 * and off, the two modes and their bars, the ranks and the looks. The moves are in {@link DoomArmourMoves}, the damage rules in
 * {@link DoomArmourDamage}, flight in {@link DoomArmourFlight}, numbers in {@link DoomArmourConfig}. Design:
 * {@code docs/DOOM_ARMOUR_DESIGN.md}.
 */
public final class DoomArmour {
	public static final String KEY = "doctor_doom";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("doom_armour_health");
	private static final ResourceLocation MELEE_ID = MeleeBonus.register(PowerToggles.id("doom_armour_melee"));

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

	private DoomArmour() {
	}

	static void clearSessionState() {
		LAST_MESSAGE.clear();
		DoomArmourKeys.clearSessionState();
		DoomArmourMoves.clearSessionState();
		DoomArmourFlight.clearSessionState();
	}

	// ---------------------------------------------------------------- state (client-safe reads)

	public static DoomArmourState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.DOOM_ARMOUR_STATE);
	}

	static void save(ServerPlayer player, DoomArmourState state) {
		player.setAttached(ModAttachments.DOOM_ARMOUR_STATE, state);
	}

	public static DoomArmourState peek(Player player) {
		return player.getAttachedOrElse(ModAttachments.DOOM_ARMOUR_STATE, null);
	}

	public static boolean hasPower(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.hasPower;
	}

	/** The armour is on, or coming on. */
	public static boolean worn(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.hasPower && s.worn;
	}

	public static boolean sorcery(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.sorcery;
	}

	public static boolean flying(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.hasPower && s.worn && s.flying;
	}

	public static boolean god(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.hasPower && s.rank >= DoomArmourConfig.RANK_GOD;
	}

	/** How long the running change takes. */
	public static int changeTicks(DoomArmourState s) {
		return !s.worn ? DoomArmourConfig.SUIT_DOWN_TICKS : s.quick ? DoomArmourConfig.QUICK_UP_TICKS : DoomArmourConfig.SUIT_UP_TICKS;
	}

	/** How much of the armour is on the body: 0 none .. 1 all of it. */
	public static float progress(Player player, float partial) {
		DoomArmourState s = peek(player);
		if (s == null || !s.hasPower || s.changeAt <= 0L && !s.worn) {
			return 0f;
		}
		float k = Math.max(0f, Math.min(1f, (player.level().getGameTime() - s.changeAt + partial) / changeTicks(s)));
		return s.worn ? k : 1f - k;
	}

	/** The armour is all the way on: the moves work. */
	public static boolean ready(Player player) {
		return worn(player) && progress(player, 0f) >= 1f;
	}

	/** The Force Field is up. */
	public static boolean fieldUp(Player player) {
		DoomArmourState s = peek(player);
		return s != null && s.worn && s.field > 0f && player.level().getGameTime() < s.fieldUntil;
	}

	/** Ticks left of a mode's burnout (0 = it works). */
	public static int burnout(Player player, boolean sorcery) {
		DoomArmourState s = peek(player);
		return s == null ? 0 : (int) Math.max(0L, (sorcery ? s.sorceryOut : s.reactorOut) - player.level().getGameTime());
	}

	public static int cooldownRemaining(Player player, String move) {
		DoomArmourState s = peek(player);
		Long at = s == null ? null : s.readyAt.get(move);
		return at == null ? 0 : (int) Math.max(0L, at - player.level().getGameTime());
	}

	// ---------------------------------------------------------------- small changes

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = player.level().getGameTime();
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable("message.projecthero.doom_armour." + key, args).withStyle(colour), true);
	}

	static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	static void cool(ServerPlayer player, String move, int ticks) {
		DoomArmourState n = state(player).copy();
		n.readyAt.put(move, player.level().getGameTime() + ticks);
		save(player, n);
	}

	public static void clearCooldowns(ServerPlayer player) {
		if (hasPower(player)) {
			DoomArmourState n = state(player).copy();
			n.readyAt.clear();
			save(player, n);
		}
	}

	static void anim(ServerPlayer player, int id) {
		DoomArmourState n = state(player).copy();
		n.animId = id;
		n.animStart = player.level().getGameTime();
		save(player, n);
	}

	/** The damage a move of {@code base} does for this player (the God Emperor's hits are harder). */
	public static float damage(Player player, float base) {
		return god(player) ? base * DoomArmourConfig.GOD_DAMAGE : base;
	}

	// ---------------------------------------------------------------- the bars

	/**
	 * Takes {@code cost} from one bar. Not enough: false, nothing taken. Spending it to nothing burns that half out for
	 * {@link DoomArmourConfig#BURNOUT}.
	 */
	static boolean spend(ServerPlayer player, boolean sorcery, float cost) {
		DoomArmourState s = state(player);
		float have = sorcery ? s.sorceryBar : s.reactor;
		if (have + 1.0e-3f < cost) {
			return false;
		}
		setBar(player, sorcery, have - cost);
		return true;
	}

	public static float bar(Player player, boolean sorcery) {
		DoomArmourState s = peek(player);
		return s == null ? 0f : sorcery ? s.sorceryBar : s.reactor;
	}

	public static void setBar(ServerPlayer player, boolean sorcery, float value) {
		DoomArmourState n = state(player).copy();
		float before = sorcery ? n.sorceryBar : n.reactor;
		float v = Math.max(0f, Math.min(DoomArmourConfig.BAR_MAX, value));
		boolean out = v <= 1.0e-3f && before > 0f;
		long until = player.level().getGameTime() + DoomArmourConfig.BURNOUT;
		if (sorcery) {
			n.sorceryBar = v;
			n.sorceryOut = out ? until : n.sorceryOut;
		} else {
			n.reactor = v;
			n.reactorOut = out ? until : n.reactorOut;
		}
		save(player, n);
		if (out && player.level() instanceof ServerLevel level) {
			say(player, sorcery ? "burnout_sorcery" : "burnout_tech", ChatFormatting.RED);
			DoomFx.forced(level, sorcery ? ParticleTypes.LARGE_SMOKE : ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.1, player.getZ(), 20,
					0.4, 0.4, 0.4, 0.1);
			sound(player, SoundEvents.BEACON_DEACTIVATE, 0.9f, sorcery ? 0.7f : 1.3f);
		}
	}

	// ---------------------------------------------------------------- the power

	/** The burning mask is on, or the command. False if refused (nothing changed). */
	public static boolean grant(ServerPlayer player) {
		DoomArmourState old = state(player);
		if (old.hasPower || UniquePowers.refuse(player, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		DoomArmourState n = new DoomArmourState();
		n.hasPower = true;
		n.rank = Math.max(1, old.rank);
		n.look = old.look;
		save(player, n);
		reconcile(player);
		player.displayClientMessage(Component.translatable("message.projecthero.doom_armour.acquired").withStyle(ChatFormatting.DARK_GREEN,
				ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.doom_armour.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	/** The burning mask goes on: it burns him down to one heart (never dead), the power is his and the armour comes with it. */
	public static boolean putOnMask(ServerPlayer player) {
		if (!grant(player)) {
			return false;
		}
		player.setHealth(Math.min(player.getHealth(), 2f));
		sound(player, SoundEvents.PLAYER_HURT_ON_FIRE, 1.0f, 0.8f);
		sound(player, SoundEvents.LAVA_EXTINGUISH, 0.8f, 0.7f);
		if (player.level() instanceof ServerLevel level) {
			DoomFx.forced(level, ParticleTypes.FLAME, player.getEyePosition(), 24, 0.25, 0.03);
			DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, player.getEyePosition(), 14, 0.25, 0.03);
		}
		award(player, "doom_armour");
		suitUp(player, !player.onGround());
		return true;
	}

	private static void award(ServerPlayer player, String advancement) {
		var a = player.server.getAdvancements().get(com.projecthero.mod.ProjectHeroMod.id(advancement));
		if (a != null) {
			player.getAdvancements().award(a, "code_trigger");
		}
	}

	/** Takes the power. The rank and look stay with the player for the next mask. */
	public static void revoke(ServerPlayer player) {
		DoomArmourMoves.clear(player, true);
		DoomArmourFlight.stop(player);
		DoomArmourState n = new DoomArmourState();
		n.rank = state(player).rank;
		n.look = state(player).look;
		save(player, n);
		reconcile(player);
		forget(player.getUUID());
	}

	private static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		DoomArmourKeys.forget(id);
	}

	/** Death, another world, leaving: moves and summons end. The armour stays on ({@link #onDeath} takes it off). */
	static void clearTransient(ServerPlayer player) {
		if (hasPower(player)) {
			DoomArmourMoves.clear(player, true);
			DoomArmourFlight.stop(player);
		}
		DoomArmourKeys.forget(player.getUUID());
	}

	static void onDeath(ServerPlayer player) {
		clearTransient(player);
		DoomArmourState n = state(player).copy();
		n.worn = false;
		n.changeAt = 0L;
		n.reactor = n.sorceryBar = DoomArmourConfig.BAR_AFTER_DEATH;
		n.reactorOut = n.sorceryOut = 0L;
		n.animId = DoomArmourState.ANIM_NONE;
		save(player, n);
	}

	/** One more shard: the next rank. False (nothing used up) without the power or at the top. */
	public static boolean rankUp(ServerPlayer player) {
		DoomArmourState s = state(player);
		if (!s.hasPower) {
			say(player, "shard_needs_power", ChatFormatting.GRAY);
			return false;
		}
		if (s.rank >= DoomArmourConfig.MAX_RANK) {
			say(player, "rank_max", ChatFormatting.GRAY);
			return false;
		}
		DoomArmourState n = s.copy();
		n.rank++;
		n.look = n.rank - 1; // the new look straight away: he can go back with Shift+V
		save(player, n);
		if (n.rank >= DoomArmourConfig.RANK_GOD) {
			award(player, "doom_god_emperor");
		}
		if (player.level() instanceof ServerLevel level) {
			boolean god = n.rank >= DoomArmourConfig.RANK_GOD;
			DoomFx.column(level, god ? DoomFx.GOLD_BIG : DoomFx.GREEN_BIG, player.position(), 6, 0.3);
			DoomFx.runes(level, player.position(), 2.0, level.getGameTime());
			sound(player, SoundEvents.BELL_BLOCK, 1.5f, 0.5f);
			sound(player, SoundEvents.TOTEM_USE, 0.8f, god ? 0.7f : 1.0f);
		}
		player.displayClientMessage(Component.translatable("message.projecthero.doom_armour.rank." + n.rank).withStyle(ChatFormatting.GREEN,
				ChatFormatting.BOLD), false);
		return true;
	}

	public static void setRank(ServerPlayer player, int rank) {
		DoomArmourState n = state(player).copy();
		n.rank = Math.max(1, Math.min(DoomArmourConfig.MAX_RANK, rank));
		n.look = Math.min(n.look, n.rank - 1);
		save(player, n);
	}

	static void nextLook(ServerPlayer player) {
		DoomArmourState n = state(player).copy();
		if (n.rank <= 1) {
			say(player, "look_none", ChatFormatting.GRAY);
			return;
		}
		n.look = (n.look + 1) % n.rank;
		save(player, n);
		if (player.level() instanceof ServerLevel level) {
			DoomFx.poof(level, player.position());
		}
		say(player, "look." + n.look, ChatFormatting.GREEN);
	}

	// ---------------------------------------------------------------- the armour on and off

	public static void suitUp(ServerPlayer player) {
		DoomArmourState s = state(player);
		if (!s.hasPower || s.worn || !player.isAlive() || player.isSpectator() || Cinematics.playing(player)) {
			return;
		}
		boolean hitLately = player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < DoomArmourConfig.QUICK_AFTER_HIT;
		suitUp(player, hitLately || !player.onGround() || player.isShiftKeyDown() || player.isPassenger());
	}

	/** {@code quick}: no camera and no hold. */
	public static void suitUp(ServerPlayer player, boolean quick) {
		DoomArmourState n = state(player).copy();
		if (!n.hasPower || n.worn) {
			return;
		}
		if (!quick) {
			quick = !DoomSuitUp.play(player);
		}
		n.worn = true;
		n.quick = quick;
		n.changeAt = player.level().getGameTime();
		n.animId = DoomArmourState.ANIM_NONE;
		save(player, n);
		reconcile(player);
	}

	public static void suitDown(ServerPlayer player) {
		if (!worn(player) || Cinematics.playing(player)) {
			return;
		}
		clearTransient(player);
		DoomArmourState n = state(player).copy();
		n.worn = false;
		n.quick = false;
		n.changeAt = player.level().getGameTime();
		n.animId = DoomArmourState.ANIM_NONE;
		save(player, n);
		reconcile(player);
		sound(player, SoundEvents.ANVIL_LAND, 0.4f, 1.5f);
		sound(player, SoundEvents.FIRECHARGE_USE, 0.6f, 0.7f);
	}

	static void switchMode(ServerPlayer player) {
		if (!ready(player)) {
			return;
		}
		DoomArmourMoves.releaseBeam(player);
		DoomArmourState n = state(player).copy();
		n.sorcery = !n.sorcery;
		n.modeAt = player.level().getGameTime();
		n.animId = DoomArmourState.ANIM_MODE;
		n.animStart = n.modeAt;
		save(player, n);
		if (player.level() instanceof ServerLevel level) {
			Vec3 c = player.position().add(0, 1.1, 0);
			if (n.sorcery) {
				DoomFx.runes(level, player.position(), 1.4, level.getGameTime());
				DoomFx.forced(level, ParticleTypes.ENCHANT, c, 24, 0.5, 0.6);
				sound(player, SoundEvents.EVOKER_PREPARE_SUMMON, 0.7f, 1.4f);
			} else {
				DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, c, 20, 0.4, 0.1);
				sound(player, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.6f);
			}
		}
		say(player, n.sorcery ? "mode_sorcery" : "mode_tech", n.sorcery ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN);
	}

	// ---------------------------------------------------------------- stats and the tick

	public static void reconcile(ServerPlayer player) {
		if (worn(player)) {
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, DoomArmourConfig.HEALTH, AttributeModifier.Operation.ADD_VALUE);
			MeleeBonus.fist(player, MELEE_ID, DoomArmourConfig.MELEE);
			PowerToggles.effect(player, MobEffects.WATER_BREATHING, 0, false);
		} else {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
			MeleeBonus.clear(player, MELEE_ID);
			PowerToggles.clearEffect(player, MobEffects.WATER_BREATHING);
			if (player.getHealth() > player.getMaxHealth()) {
				player.setHealth(player.getMaxHealth());
			}
		}
	}

	/** Every server tick, from {@code AbilityRouter}. */
	public static void tick(ServerPlayer player) {
		DoomArmourState s = peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		if (player.tickCount % 20 == 0) {
			reconcile(player);
		}
		DoomArmourKeys.tick(player);
		if (s.worn && player.isSpectator()) {
			suitDown(player);
			return;
		}
		DoomSuitUp.tick(player);
		DoomArmourFlight.tick(player);
		DoomArmourMoves.tick(player);
		refill(player);
	}

	private static void refill(ServerPlayer player) {
		long now = player.level().getGameTime();
		if (now % DoomArmourConfig.REFILL_EVERY != 0) {
			return;
		}
		DoomArmourState s = state(player);
		boolean tech = now >= s.reactorOut && !DoomArmourMoves.beaming(player), magic = now >= s.sorceryOut;
		boolean resting = !s.worn;
		float r = !tech ? s.reactor : Math.min(DoomArmourConfig.BAR_MAX, s.reactor + (resting || s.sorcery ? DoomArmourConfig.REFILL_RESTING : DoomArmourConfig.REFILL_USED));
		float m = !magic ? s.sorceryBar : Math.min(DoomArmourConfig.BAR_MAX, s.sorceryBar + (resting || !s.sorcery ? DoomArmourConfig.REFILL_RESTING : DoomArmourConfig.REFILL_USED));
		if (r != s.reactor || m != s.sorceryBar) {
			DoomArmourState n = s.copy();
			n.reactor = r;
			n.sorceryBar = m;
			save(player, n);
		}
	}
}
