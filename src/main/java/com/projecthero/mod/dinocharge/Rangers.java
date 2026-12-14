package com.projecthero.mod.dinocharge;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.dinocharge.data.RangerState;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.miraculous.data.MiraculousState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Dino Charge core -- the Rangers' own power, off the Miraculous core (user: "make power rangers their own power
 * please instead of copying the miraculous").
 *
 * <h2>For the kits</h2>
 * Read with {@link #state} / {@link #peek}; change only through {@link #edit}. Cooldowns: {@link #ready} + {@link #setCooldown}.
 * Poses: {@link #setAnim}. Kit-owned synced values: {@link #setVal} / {@link #setVec} (dropped on power-down unless the key
 * starts with {@code core_}).
 *
 * <h2>The core</h2>
 * grant / revoke, the spoken phrases ({@link #onChat}: "Dino Charger, ready! Energize!" / "Power down!"), the 40-tick morph,
 * the shared stats ({@link RangerStats}), the lifecycle and the migration of pre-0.18.7 saves ({@link #migrate}). A Ranger
 * stays morphed until they say "Power down!", are downed, or the power is revoked: there is no countdown and no recharge.
 */
public final class Rangers {
	/** The morph: the Charger into the Morpher, the dino-head light, the flash at {@link #FLASH_TICK}. Moves wait for it. */
	public static final int MORPH_TICKS = 40;
	public static final int SWIRL_SOUND_TICK = 14;
	public static final int FLASH_TICK = 30;
	/** Gap between two morphs / power-downs. */
	public static final int TOGGLE_COOLDOWN = 20;
	/** The intro's three chat lines. */
	private static final int INTRO_FIRST = 15;
	private static final int INTRO_GAP = 50;

	/** Core-owned: a movement move fired at this game time -- the next landing takes no fall damage. */
	public static final String V_SAFE_LAND = "core_safe_land";
	public static final String V_SAFE_AIR = "core_safe_air";

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();
	private record Line(long at, String key) {
	}
	private static final Map<UUID, Deque<Line>> INTRO = new ConcurrentHashMap<>();

	private Rangers() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_TICK.clear();
		INTRO.clear();
		RangerAbilityManager.clearSessionState();
		RangerKits.clearSessionState();
	}

	// ---------------------------------------------------------------- state

	public static RangerState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.RANGER_STATE);
	}

	/** Client-safe read (null if never attached). */
	public static @Nullable RangerState peek(Player player) {
		return player.getAttachedOrElse(ModAttachments.RANGER_STATE, null);
	}

	public static void save(ServerPlayer player, RangerState state) {
		player.setAttached(ModAttachments.RANGER_STATE, state);
	}

	public static void edit(ServerPlayer player, Consumer<RangerState> change) {
		RangerState n = state(player).copy();
		change.accept(n);
		save(player, n);
	}

	public static boolean hasPower(Player player) {
		RangerState s = peek(player);
		return s != null && s.hasPower && Energem.byId(s.energem) != null;
	}

	/** Client-safe: which Energem (null without the power). */
	public static @Nullable Energem energem(Player player) {
		RangerState s = peek(player);
		return s == null || !s.hasPower ? null : Energem.byId(s.energem);
	}

	public static boolean holds(Player player, Energem e) {
		return energem(player) == e;
	}

	/** Client-safe: morphed. */
	public static boolean transformed(Player player) {
		RangerState s = peek(player);
		return s != null && s.hasPower && s.transformed;
	}

	public static int cooldownRemaining(Player player, String abilityId) {
		RangerState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long ready = s.abilityReadyAt.get(abilityId);
		return ready == null ? 0 : (int) Math.max(0L, ready - player.level().getGameTime());
	}

	public static boolean ready(ServerPlayer player, String abilityId) {
		return cooldownRemaining(player, abilityId) <= 0;
	}

	public static void setCooldown(ServerPlayer player, String abilityId, int ticks) {
		long at = player.level().getGameTime() + ticks;
		edit(player, n -> n.abilityReadyAt.put(abilityId, at));
	}

	/** The next landing takes no fall damage (dashes, leaps, the Zord's jump). */
	public static void safeLanding(ServerPlayer player) {
		long now = player.level().getGameTime();
		edit(player, n -> {
			n.vals.put(V_SAFE_LAND, Math.max(1L, now));
			n.vals.remove(V_SAFE_AIR);
		});
	}

	public static boolean hasSafeLanding(ServerPlayer player) {
		return state(player).val(V_SAFE_LAND) > 0L;
	}

	public static void clearSafeLanding(ServerPlayer player) {
		RangerState s = state(player);
		if (s.val(V_SAFE_LAND) > 0L || s.val(V_SAFE_AIR) > 0L) {
			edit(player, n -> {
				n.vals.remove(V_SAFE_LAND);
				n.vals.remove(V_SAFE_AIR);
			});
		}
	}

	public static void setAnim(ServerPlayer player, int animId) {
		long now = player.level().getGameTime();
		edit(player, n -> {
			n.animId = animId;
			n.animStart = now;
		});
	}

	public static void setVal(ServerPlayer player, String key, long value) {
		edit(player, n -> {
			if (value == 0L) {
				n.vals.remove(key);
			} else {
				n.vals.put(key, value);
			}
		});
	}

	public static void setVec(ServerPlayer player, String key, @Nullable Vec3 v) {
		edit(player, n -> {
			if (v == null) {
				n.vecs.remove(key);
			} else {
				n.vecs.put(key, List.of(v.x, v.y, v.z));
			}
		});
	}

	public static @Nullable Vec3 vec(RangerState s, String key) {
		List<Double> v = s.vec(key);
		return v.size() < 3 ? null : new Vec3(v.get(0), v.get(1), v.get(2));
	}

	/** Client-safe: the morph has finished playing. */
	public static boolean morphDone(Player player) {
		RangerState s = peek(player);
		return s != null && s.transformed && player.level().getGameTime() - s.formChangeAt >= MORPH_TICKS;
	}

	/** Morphed, done morphing, alive: the kits' moves may run. */
	public static boolean canAct(ServerPlayer player) {
		RangerState s = state(player);
		if (!s.hasPower || !s.transformed || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		return player.level().getGameTime() - s.formChangeAt >= MORPH_TICKS;
	}

	/** Action-bar message, rate limited. */
	public static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = player.level().getGameTime();
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	/** The Ranger's name in the Energem colour ({@code projecthero.hero_tier.red_ranger}). */
	public static MutableComponent rangerName(Energem e) {
		return Component.translatable("projecthero.hero_tier." + e.heroKey).withStyle(st -> st.withColor(TextColor.fromRgb(e.glow() & 0xFFFFFF)));
	}

	/** Client-safe: the name shown for a morphed Ranger (secret identity), null when not morphed. */
	public static @Nullable MutableComponent heroName(Player player) {
		Energem e = energem(player);
		return e == null || !transformed(player) ? null : rangerName(e);
	}

	// ---------------------------------------------------------------- grant / revoke

	/** An Energem bond, the Trial, the command. False if refused (already this Ranger, UniquePowers, the release gate). */
	public static boolean grant(ServerPlayer player, Energem energem) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(energem.heroKey)) {
			return false;
		}
		RangerState s = state(player);
		if (s.hasPower && energem.id.equals(s.energem)) {
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, energem.heroKey)) {
			return false;
		}
		if (s.hasPower) {
			revoke(player);
		}
		HeroTiers.claimPrimary(player, energem.heroKey);
		RangerState n = new RangerState();
		n.hasPower = true;
		n.energem = energem.id;
		save(player, n);
		RangerStats.reconcile(player);
		introduce(player, energem);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.3f);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
		return true;
	}

	private static void introduce(ServerPlayer player, Energem e) {
		long now = player.level().getGameTime();
		Deque<Line> q = new ArrayDeque<>();
		for (int i = 1; i <= 3; i++) {
			q.add(new Line(now + INTRO_FIRST + (long) (i - 1) * INTRO_GAP, "message.projecthero.miraculous.intro." + e.id + "." + i));
		}
		INTRO.put(player.getUUID(), q);
	}

	/** A line from the Dino Com in chat: {@code [Dino Com] ...} in the Energem colour. */
	public static void dinoCom(ServerPlayer player, String key, Object... args) {
		Energem e = energem(player);
		if (e == null) {
			return;
		}
		player.sendSystemMessage(Component.literal("[").append(Component.translatable("entity.projecthero.kwami." + e.id)).append("] ")
				.withStyle(st -> st.withColor(TextColor.fromRgb(e.glow() & 0xFFFFFF)))
				.append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE)));
	}

	/** Shift+N held: the Energem comes off (bonded to you, so it goes straight back on without a new Trial). Not while morphed. */
	public static boolean takeOff(ServerPlayer player) {
		RangerState s = state(player);
		Energem e = Energem.byId(s.energem);
		if (!s.hasPower || e == null) {
			return false;
		}
		if (s.transformed) {
			say(player, "message.projecthero.dinocharge.take_off_morphed", ChatFormatting.GOLD);
			return false;
		}
		revoke(player);
		ItemStack gem = new ItemStack(DinoChargeItems.energemOf(e));
		DinoChargeItems.bond(gem, player);
		if (!player.getInventory().add(gem)) {
			player.drop(gem, false);
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.8f);
		player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.taken_off", Component.translatable(gem.getDescriptionId()))
				.withStyle(ChatFormatting.LIGHT_PURPLE), false);
		return true;
	}

	public static void revoke(ServerPlayer player) {
		RangerState s = state(player);
		if (s.transformed) {
			RangerKits.of(Energem.byId(s.energem)).onDetransform(player);
		}
		com.projecthero.mod.dinocharge.zord.Zords.onPowerLost(player);
		save(player, new RangerState());
		RangerStats.reconcile(player);
		forget(player);
	}

	private static void forget(ServerPlayer player) {
		UUID id = player.getUUID();
		LAST_MESSAGE.remove(id);
		LAST_TICK.remove(id);
		INTRO.remove(id);
		RangerAbilityManager.forget(id);
		for (Energem e : Energem.values()) {
			RangerKits.of(e).forget(id);
		}
	}

	// ---------------------------------------------------------------- morphing

	/** Morph / power down (commands and tests; players SAY the phrases, {@link #onChat}). */
	public static void toggleForm(ServerPlayer player) {
		RangerState s = state(player);
		if (!s.hasPower || !player.isAlive() || player.isSpectator() || settling(player, s)) {
			return;
		}
		if (s.transformed) {
			detransform(player);
		} else {
			transform(player);
		}
	}

	private static boolean settling(ServerPlayer player, RangerState s) {
		long since = player.level().getGameTime() - s.formChangeAt;
		return s.formChangeAt > 0L && since >= 0L && since < (s.transformed ? MORPH_TICKS : TOGGLE_COOLDOWN);
	}

	/** The spoken phrase. True if it was one of the holder's phrases. */
	public static boolean onChat(ServerPlayer player, String message) {
		Energem e = energem(player);
		if (e == null) {
			return false;
		}
		RangerPhrases.Spoken spoken = RangerPhrases.match(message);
		if (spoken == null) {
			return false;
		}
		RangerState s = state(player);
		if (spoken == RangerPhrases.Spoken.MEGAZORD) {
			com.projecthero.mod.dinocharge.zord.Zords.callFormation(player);
			return true;
		}
		if (settling(player, s)) {
			return true;
		}
		if (spoken == RangerPhrases.Spoken.TRANSFORM && !s.transformed) {
			transform(player);
		} else if (spoken == RangerPhrases.Spoken.DETRANSFORM && s.transformed) {
			detransform(player);
		}
		return true;
	}

	public static void transform(ServerPlayer player) {
		RangerState s = state(player);
		if (!s.hasPower || s.transformed || !player.isAlive() || player.isSpectator() || settling(player, s)) {
			return;
		}
		if (Energem.byId(s.energem) == null || com.projecthero.mod.hero.PowerSuppression.refuse(player)) {
			return;
		}
		long now = player.level().getGameTime();
		edit(player, n -> {
			n.transformed = true;
			n.formChangeAt = now;
			n.animId = RangerState.ANIM_TRANSFORM;
			n.animStart = now;
		});
		RangerStats.reconcile(player);
		sound(player, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0f, 1.2f);
		sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0f, 1.5f);
		sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0f, 1.2f);
	}

	/** "Power down!" (or downed / revoked / suppressed). The Super Charge and Zord cooldowns are kept. */
	public static void detransform(ServerPlayer player) {
		RangerState s = state(player);
		if (!s.transformed) {
			return;
		}
		RangerKits.of(Energem.byId(s.energem)).onDetransform(player);
		com.projecthero.mod.dinocharge.zord.Zords.onPowerDown(player);
		long now = player.level().getGameTime();
		edit(player, n -> {
			n.transformed = false;
			n.formChangeAt = now;
			n.animId = RangerState.ANIM_DETRANSFORM;
			n.animStart = now;
			n.vals.keySet().removeIf(key -> !key.startsWith("core_"));
			n.vecs.clear();
		});
		RangerStats.reconcile(player);
		sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.9f);
		sound(player, SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.7f);
	}

	private static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		RangerState s = player.getAttachedOrElse(ModAttachments.RANGER_STATE, null);
		if (s == null || !s.hasPower) {
			return;
		}
		long now = player.level().getGameTime();
		Long prev = LAST_TICK.put(player.getUUID(), now);
		if (prev != null && prev == now) {
			return;
		}
		if (player.tickCount % 20 == 0) {
			RangerStats.reconcile(player);
		}
		Deque<Line> intro = INTRO.get(player.getUUID());
		if (intro != null) {
			Line l = intro.peek();
			if (l != null && now >= l.at()) {
				intro.poll();
				dinoCom(player, l.key());
			}
			if (intro.isEmpty()) {
				INTRO.remove(player.getUUID());
			}
		}
		if (s.transformed) {
			long age = now - s.formChangeAt;
			if (age == SWIRL_SOUND_TICK) {
				sound(player, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.6f);
			} else if (age == FLASH_TICK) {
				sound(player, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
				sound(player, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.9f, 1.2f);
				sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.35f, 1.9f);
			}
		}
		long safeAt = s.val(V_SAFE_LAND);
		if (safeAt > 0L) {
			boolean ground = player.onGround() || player.isInWater() || player.onClimbable();
			if (!ground && s.val(V_SAFE_AIR) == 0L) {
				edit(player, n -> n.vals.put(V_SAFE_AIR, 1L));
			} else if (ground && (s.val(V_SAFE_AIR) != 0L ? now - safeAt > 2L : now - safeAt > 400L)) {
				clearSafeLanding(player);
			}
		}
		RangerKits.of(energem(player)).tick(player);
		com.projecthero.mod.dinocharge.zord.Zords.tick(player);
	}

	// ---------------------------------------------------------------- lifecycle

	public static void onPlayerJoin(ServerPlayer player) {
		migrate(player);
		RangerState s = state(player);
		if (!s.hasPower) {
			return;
		}
		edit(player, n -> {
			n.animId = RangerState.ANIM_NONE;
			n.formChangeAt = 0L;
		});
		RangerStats.reconcile(player);
	}

	/**
	 * v0.18.7: a save from before the split holds the Ranger in the Miraculous state (the Energem as its {@code kwami}). Move it
	 * over: which Ranger, morphed or not, the move cooldowns and the Dino Charger values; the old countdown and the spent-Charger
	 * recharge are dropped (neither exists any more). The Miraculous state is cleared. True if anything moved.
	 */
	public static boolean migrate(ServerPlayer player) {
		MiraculousState old = player.getAttachedOrElse(ModAttachments.MIRACULOUS_STATE, null);
		if (old == null || !old.hasPower) {
			return false;
		}
		Energem e = Energem.byId(old.kwami);
		if (e == null) {
			return false;
		}
		RangerState n = new RangerState();
		n.hasPower = true;
		n.energem = e.id;
		n.transformed = old.transformed;
		n.abilityReadyAt.putAll(old.abilityReadyAt);
		old.vals.forEach((k, v) -> {
			if (k.startsWith("dc_") && !k.equals("dc_super_used") && !k.equals("dc_zord_used")) {
				n.vals.put(k, v);
			}
		});
		player.setAttached(ModAttachments.MIRACULOUS_STATE, new MiraculousState());
		save(player, n);
		RangerStats.reconcile(player);
		com.projecthero.mod.ProjectHeroMod.LOGGER.info("[dinocharge] migrated {} ({}) from the Miraculous state", player.getGameProfile().getName(), e.id);
		return true;
	}

	/** Downed: the Ranger is powered down (their Zord goes home); the cooldowns stay. */
	public static void onPlayerRespawn(ServerPlayer player) {
		RangerState s = state(player);
		if (!s.hasPower) {
			return;
		}
		edit(player, n -> {
			n.transformed = false;
			n.formChangeAt = 0L;
			n.animId = RangerState.ANIM_NONE;
			n.vals.keySet().removeIf(key -> !key.startsWith("core_"));
			n.vecs.clear();
		});
		RangerStats.reconcile(player);
	}

	/** Death / logout / dimension change: running moves end (the power and the morph stay, except on death). */
	public static void clearTransient(ServerPlayer player) {
		RangerState s = player.getAttachedOrElse(ModAttachments.RANGER_STATE, null);
		if (s == null || !s.hasPower) {
			return;
		}
		if (s.transformed) {
			RangerKits.of(Energem.byId(s.energem)).onDetransform(player);
		}
		com.projecthero.mod.dinocharge.zord.Zords.onLeave(player);
		if (!s.vecs.isEmpty() || s.vals.keySet().stream().anyMatch(k -> !k.startsWith("core_"))) {
			edit(player, n -> {
				n.vals.keySet().removeIf(key -> !key.startsWith("core_"));
				n.vecs.clear();
			});
		}
		forget(player);
	}
}
