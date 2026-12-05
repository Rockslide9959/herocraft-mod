package com.projecthero.mod.dinocharge;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.miraculous.MiraculousKits;
import com.projecthero.mod.miraculous.data.MiraculousState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: Power Rangers Dino Charge (docs/DINO_CHARGE_DESIGN.md). The five Rangers ride the Miraculous core as five extra
 * {@link Kwami} entries ({@link Kwami#ranger()}): the Energem is the jewel, "Dino Charger, ready! Energize!" / "Power down!" are
 * the phrases, Shift+Z (the Zord Strike) or Shift+V (Super Charge) starts the 3-minute countdown, and after every power-down
 * the Dino Charger recharges for {@link #RECHARGE_TICKS} (the core's {@code hungry} flag, cleared by time instead of food).
 * There is no Kwami entity and no N.
 *
 * <p>This class: the recharge, who is a Ranger, the shared Super Charge / Team Bond reads, and the one init.
 */
public final class DinoCharge {
	/** User: the Chargers recharge after 90 seconds. */
	public static final int RECHARGE_TICKS = 90 * 20;
	/** Core-owned (kept across logout, cleared with the state): when the Charger is ready again. */
	public static final String V_RECHARGE_AT = "core_recharge_at";

	/** Kit-owned synced values every Ranger shares. */
	public static final String V_SUPER_UNTIL = "dc_super_until";
	public static final String V_SUPER_USED = "dc_super_used";
	public static final String V_ZORD_USED = "dc_zord_used";
	public static final String V_BOND = "dc_bond";

	/** Super Charge: 45 s, +25% damage, cooldowns x0.7. */
	public static final int SUPER_TICKS = 45 * 20;
	public static final float SUPER_DAMAGE = 1.25f;
	public static final float SUPER_COOLDOWN = 0.7f;
	/** Team Bond: +5% per other morphed Ranger in the squad within 24, at most +20%. */
	public static final double BOND_RANGE = 24.0;
	public static final float BOND_STEP = 0.05f;
	public static final int BOND_MAX = 4;
	/** One hit's cap: 30 (the Miraculous City tier), 36 in Super Charge. */
	public static final float MAX_HIT = 30f;
	public static final float MAX_HIT_SUPER = 36f;

	private DinoCharge() {
	}

	public static void initialize() {
		DinoChargeItems.initialize();
		DinoChargeEntities.initialize();
		com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen.initialize();
		com.projecthero.mod.dinocharge.trial.EnergemTrial.initialize();
		MiraculousKits.register(Kwami.RED_ENERGEM, new com.projecthero.mod.dinocharge.kit.RedRangerKit());
		MiraculousKits.register(Kwami.BLACK_ENERGEM, new com.projecthero.mod.dinocharge.kit.BlackRangerKit());
		MiraculousKits.register(Kwami.BLUE_ENERGEM, new com.projecthero.mod.dinocharge.kit.BlueRangerKit());
		MiraculousKits.register(Kwami.GREEN_ENERGEM, new com.projecthero.mod.dinocharge.kit.GreenRangerKit());
		MiraculousKits.register(Kwami.PINK_ENERGEM, new com.projecthero.mod.dinocharge.kit.PinkRangerKit());
	}

	public static void clearSessionState() {
		com.projecthero.mod.dinocharge.trial.EnergemTrial.clearSessionState();
	}

	// ---------------------------------------------------------------- who

	/** Client-safe: holds an Energem (any Ranger). */
	public static @Nullable Kwami ranger(Player player) {
		Kwami k = Miraculous.kwami(player);
		return k != null && k.ranger() ? k : null;
	}

	/** Client-safe: morphed as a Ranger. */
	public static boolean morphed(Player player) {
		return ranger(player) != null && Miraculous.transformed(player);
	}

	// ---------------------------------------------------------------- the Charger recharge

	/** The recharge is over (or was never started: an old state without the timer counts as ready). */
	public static boolean rechargeDone(ServerPlayer player, MiraculousState s) {
		Kwami k = Kwami.byId(s.kwami);
		if (k == null || !k.ranger()) {
			return false;
		}
		long at = s.val(V_RECHARGE_AT);
		return at <= 0L || player.level().getGameTime() >= at;
	}

	/** Client-safe: seconds until the Charger is ready (0 = ready). */
	public static int rechargeSecondsLeft(Player player) {
		MiraculousState s = Miraculous.peek(player);
		if (s == null || !s.hungry) {
			return 0;
		}
		long left = s.val(V_RECHARGE_AT) - player.level().getGameTime();
		return left <= 0L ? 0 : (int) Math.ceil(left / 20.0);
	}

	/** Client-safe: 0..1 of the recharge done (1 = ready). */
	public static float rechargeProgress(Player player) {
		MiraculousState s = Miraculous.peek(player);
		if (s == null || !s.hungry) {
			return 1f;
		}
		long left = s.val(V_RECHARGE_AT) - player.level().getGameTime();
		return left <= 0L ? 1f : 1f - Math.min(1f, left / (float) RECHARGE_TICKS);
	}

	static void playReady(ServerPlayer player) {
		player.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.8f);
		player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
	}

	/** The Charger is ready again: a chime and an action-bar line. */
	public static void onRecharged(ServerPlayer player) {
		playReady(player);
		player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.recharged").withStyle(ChatFormatting.GREEN), true);
	}

	// ---------------------------------------------------------------- Super Charge / Team Bond (client-safe reads)

	/** Client-safe: Super Charge is on. */
	public static boolean superCharged(Player player) {
		MiraculousState s = Miraculous.peek(player);
		return s != null && s.transformed && s.val(V_SUPER_UNTIL) > player.level().getGameTime();
	}

	/** Client-safe: ticks of Super Charge left. */
	public static int superTicksLeft(Player player) {
		MiraculousState s = Miraculous.peek(player);
		if (s == null || !s.transformed) {
			return 0;
		}
		return (int) Math.max(0L, s.val(V_SUPER_UNTIL) - player.level().getGameTime());
	}

	/** Client-safe: how many other morphed Rangers count toward Team Bond (0..4, synced once a second). */
	public static int bond(Player player) {
		MiraculousState s = Miraculous.peek(player);
		return s == null || !s.transformed ? 0 : (int) Math.min(BOND_MAX, s.val(V_BOND));
	}

	/** The damage multiplier for this Ranger's hits right now. */
	public static float damageScale(Player player) {
		float m = superCharged(player) ? SUPER_DAMAGE : 1f;
		return m * (1f + BOND_STEP * bond(player));
	}

	public static float maxHit(Player player) {
		return superCharged(player) ? MAX_HIT_SUPER : MAX_HIT;
	}
}
