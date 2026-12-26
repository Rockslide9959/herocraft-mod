package com.projecthero.mod.ironman.ability.era1;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user) Mk V Stealth: <b>Shift + hold C</b> opens a two-option picker (client {@code IronManMk5CPicker}: hold
 * {@link #PICK_HOLD_TICKS}, steer with the mouse, release or click to pick) whose choice comes here as an
 * {@code IronManActionPayload}:
 * <ul>
 *   <li><b>Suitcase</b> ({@link #SUITCASE}) -- the Mk III's attache fold, the very same code ({@link EraOneAttache#beginFold}: the
 *       3 s fold animation into a Stark attache case item; right-click the case to unfold it back on). {@code mark_v} is in
 *       {@link EraOneAttache#ATTACHE_FOLD} for that; the Shift+C eject hold never starts on the Mk V ({@link #ownsShiftC}).</li>
 *   <li><b>Cloak</b> ({@link #CLOAK}) -- the armour stops being drawn for every viewer ({@link ModAttachments#IRON_MAN_MK5_CLOAKED}:
 *       the armour layer, glow, first-person gauntlet, battle damage and the busy helmet HUD are skipped; the wearer's own skin
 *       with all its layers shows), so he looks like a normal player. The suit is still worn and still protects him. Every hit
 *       taken while cloaked adds its raw size to {@link ModAttachments#IRON_MAN_MK5_CLOAK_TAKEN}; at {@link #BREAK_DAMAGE} the
 *       cloak fails with a shimmer and can't come back for {@link #RECLOAK_COOLDOWN_TICKS}. Shift + hold C while cloaked
 *       decloaks ({@link #DECLOAK}, no picker).</li>
 * </ul>
 * v0.18.11 (user: "for the mark 12 add the option to cloak just the armour please similar to the mark 5"): the Mk XII Wraith has the
 * same cloak ({@link #SUITS}), next to its Full Cloak -- one of the two at a time. Its hold-H choice is Sentry Mode / Cloak.
 *
 * The cloak also ends (quietly) when the suit comes off, is disabled or folds. All state is in synced, non-persistent player
 * attachments (no static maps, nothing for {@code ServerStateReset}).
 */
public final class EraOneMk5Cloak {
	/** Payload choices. */
	public static final int SUITCASE = 0;
	public static final int CLOAK = 1;
	public static final int DECLOAK = 2;
	/** The cooldown key (in the Mk V's {@code abilityReadyAt}, so the HUD can read it). */
	public static final String CLOAK_ID = "e1mk5_cloak";
	/** Shift + C held this long opens the picker (or, cloaked, decloaks). */
	public static final int PICK_HOLD_TICKS = 10;
	/** v0.17.7 (user: "a set amount of damage while cloaked"): raw damage taken while cloaked before it fails. */
	public static final float BREAK_DAMAGE = 20f;
	/** After the cloak fails to damage it can't be put back up for this long (a manual decloak has no wait). */
	public static final int RECLOAK_COOLDOWN_TICKS = 10 * 20;

	/** The suits that can cloak just their armour. */
	public static final java.util.Set<String> SUITS = java.util.Set.of(EraOneMk5Moves.SUIT, EraThreeWraith.SUIT);
	private static final DustParticleOptions SHIMMER = new DustParticleOptions(new org.joml.Vector3f(0.55f, 0.85f, 1.0f), 0.8f);
	private static final DustParticleOptions SHIMMER_DARK = new DustParticleOptions(new org.joml.Vector3f(0.12f, 0.14f, 0.18f), 1.0f);
	private static boolean initialized;

	private EraOneMk5Cloak() {
	}

	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk5Cloak::serverTick);
	}

	/**
	 * {@code IronManDamage.onAllowDamage} (the suit wearer's incoming-hit hook, before the suit soaks its share -- the reissued
	 * remainder never comes back here): {@code amount} is the hit's full size. A hit inside the hurt cooldown that vanilla would
	 * ignore is not counted.
	 */
	public static void onIncoming(ServerPlayer p, DamageSource source, float amount) {
		if (!cloaked(p) || p.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
			return;
		}
		onDamaged(p, amount);
	}

	/** Either side: is {@code p} cloaked (the suit not drawn)? */
	public static boolean cloaked(Player p) {
		return p != null && p.getAttachedOrElse(ModAttachments.IRON_MAN_MK5_CLOAKED, false);
	}

	/** Either side (the wearer's own client for the HUD): damage taken so far this cloak. */
	public static float taken(Player p) {
		return p == null ? 0f : p.getAttachedOrElse(ModAttachments.IRON_MAN_MK5_CLOAK_TAKEN, 0f);
	}

	/** Does Shift+C on this suit belong to the picker (not the Era I eject hold)? */
	public static boolean ownsShiftC(String suitId) {
		return EraOneMk5Moves.SUIT.equals(suitId);
	}

	/** Can this suit cloak just its armour? */
	public static boolean has(String suitId) {
		return suitId != null && SUITS.contains(suitId);
	}

	/**
	 * v0.18.11 (user: "Yes, show it"): is Tony's own chest reactor to be seen? Not under an Iron Man chest plate -- but with only the armour
	 * cloaked he looks like himself, reactor and all. Never on somebody invisible (Full Cloak, Active Camo). Either side.
	 */
	public static boolean ownReactorShows(Player p) {
		return TonyStark.hasPower(p) && !p.isInvisible()
				&& (!(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) || cloaked(p));
	}

	private static boolean wearing(ServerPlayer p) {
		String suit = IronManArmor.wornSuitId(p);
		return has(suit) && IronManArmor.hasChestplate(p, suit);
	}

	/** The Mk XII's Full Cloak takes over: this one ends without a word. */
	public static void end(ServerPlayer p) {
		if (cloaked(p)) {
			setCloaked(p, false);
		}
	}

	/**
	 * A picker choice from the client (re-checked here). True when it went through. {@link #SUITCASE}: decloak (quietly) and start
	 * the attache fold. {@link #CLOAK}: cloak, unless it is still recovering. {@link #DECLOAK}: drop the cloak by hand.
	 */
	public static boolean choose(ServerPlayer p, int choice) {
		if (!p.isAlive() || !wearing(p) || IronManSuitUpManager.inTransition(p) || EraOneAttache.foldAnimating(p)
				|| EraOneAttache.unfolding(p)) {
			return false;
		}
		String suit = IronManArmor.wornSuitId(p);
		switch (choice) {
			case SUITCASE -> {
				if (!ownsShiftC(suit)) {
					return false;
				}
				boolean was = cloaked(p);
				if (was) {
					setCloaked(p, false);
				}
				boolean ok = EraOneAttache.beginFold(p);
				if (!ok && was) {
					setCloaked(p, true);
				}
				return ok;
			}
			case CLOAK -> {
				if (cloaked(p)) {
					return false;
				}
				if (!TonyStark.abilityReady(p, suit, CLOAK_ID)) {
					p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.cloak_recharging",
							String.format(java.util.Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit, CLOAK_ID) / 20.0f))
							.withStyle(ChatFormatting.GRAY), true);
					return false;
				}
				EraThreeWraith.endCloak(p);
				setCloaked(p, true);
				shimmer(p, true);
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.cloak_on", (int) BREAK_DAMAGE)
						.withStyle(ChatFormatting.DARK_AQUA), true);
				return true;
			}
			case DECLOAK -> {
				if (!cloaked(p)) {
					return false;
				}
				setCloaked(p, false);
				shimmer(p, false);
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.cloak_off"), true);
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	private static void setCloaked(ServerPlayer p, boolean on) {
		p.setAttached(ModAttachments.IRON_MAN_MK5_CLOAKED, on);
		p.setAttached(ModAttachments.IRON_MAN_MK5_CLOAK_TAKEN, 0f);
	}

	/** A hit landed on {@code entity}: {@code amount} (its raw size) counts toward the cloak's {@link #BREAK_DAMAGE}. */
	private static void onDamaged(LivingEntity entity, float amount) {
		if (!(entity instanceof ServerPlayer p) || !cloaked(p) || amount <= 0f) {
			return;
		}
		float total = taken(p) + amount;
		if (total >= BREAK_DAMAGE - 1.0e-4f) {
			setCloaked(p, false);
			shimmer(p, false);
			TonyStark.triggerCooldown(p, has(IronManArmor.wornSuitId(p)) ? IronManArmor.wornSuitId(p) : EraOneMk5Moves.SUIT, CLOAK_ID, RECLOAK_COOLDOWN_TICKS);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.cloak_broken", RECLOAK_COOLDOWN_TICKS / 20)
					.withStyle(ChatFormatting.RED), true);
			return;
		}
		p.setAttached(ModAttachments.IRON_MAN_MK5_CLOAK_TAKEN, total);
		// a hit ripples the cloak for a moment: only the wearer sees it (v0.18.11: it told everybody there was a suit)
		((ServerLevel) p.level()).sendParticles(p, SHIMMER, false, p.getX(), p.getY() + 1.0, p.getZ(), 6, 0.25, 0.5, 0.25, 0.0);
	}

	/** The cloak going up ({@code on}) or failing / dropping: a shimmer down the body for every viewer, and a soft sound. */
	private static void shimmer(ServerPlayer p, boolean on) {
		ServerLevel level = (ServerLevel) p.level();
		for (double y = 0.1; y <= 1.9; y += 0.3) {
			level.sendParticles(SHIMMER, p.getX(), p.getY() + y, p.getZ(), 3, 0.28, 0.06, 0.28, 0.0);
			if (!on) {
				level.sendParticles(SHIMMER_DARK, p.getX(), p.getY() + y, p.getZ(), 2, 0.25, 0.06, 0.25, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0, p.getZ(), on ? 6 : 14, 0.3, 0.6, 0.3, 0.05);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.3, 0.6, 0.3, 0.01);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.35f, on ? 1.6f : 0.9f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, on ? 1.8f : 1.2f);
	}

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tickPlayer(p);
		}
	}

	/** The cloak only lasts while the working suit is worn. */
	static void tickPlayer(ServerPlayer p) {
		if (!cloaked(p)) {
			return;
		}
		if (!p.isAlive() || !wearing(p) || com.projecthero.mod.ironman.IronManIntegrity.disabled(p, IronManArmor.wornSuitId(p))
				|| EraOneAttache.foldAnimating(p)) {
			setCloaked(p, false);
		}
	}

	// ------------------------------------------------------------------ gametest helpers

	/** {@code p} took a hit of {@code amount} (mock players never fire the damage events themselves). */
	public static void damagedForTests(ServerPlayer p, float amount) {
		onDamaged(p, amount);
	}

	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p);
	}

	/** Drop the cloak and its cooldown (so one test never leaks into the next). */
	public static void resetForTests(ServerPlayer p) {
		setCloaked(p, false);
	}
}
