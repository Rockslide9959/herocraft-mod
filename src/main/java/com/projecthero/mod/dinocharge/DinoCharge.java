package com.projecthero.mod.dinocharge;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.data.RangerState;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: Power Rangers Dino Charge (docs/DINO_CHARGE_DESIGN.md). v0.18.7 (user): its own power -- the core is {@link Rangers}
 * (state {@code RangerState}, kits {@link RangerKits}, stats {@link RangerStats}, keys {@link RangerAbilityManager}), no
 * countdown and no forced power-down; Super Charge has its own cooldown; Shift + hold Z calls the Ranger's rideable Zord
 * ({@code dinocharge.zord}).
 *
 * <p>This class: the shared Super Charge / Team Bond reads and the one init.
 */
public final class DinoCharge {
	/** Kit-owned synced values every Ranger shares. */
	public static final String V_SUPER_UNTIL = "dc_super_until";
	public static final String V_BOND = "dc_bond";

	/** Super Charge: 45 s, +25% damage, cooldowns x0.7; then a 3-minute cooldown (v0.18.7, was once per morph). */
	public static final int SUPER_TICKS = 45 * 20;
	public static final int SUPER_COOLDOWN_TICKS = 3 * 60 * 20;
	public static final float SUPER_DAMAGE = 1.25f;
	public static final float SUPER_COOLDOWN = 0.7f;
	/** Team Bond: +5% per other morphed Ranger in the squad within 24, at most +20%. */
	public static final double BOND_RANGE = 24.0;
	public static final float BOND_STEP = 0.05f;
	public static final int BOND_MAX = 4;
	/**
	 * One hit's cap. v0.18.7 balance (user: "on par with miraculous and super soldier"): 45, the Super Soldier Shield Storm's per-hit
	 * ultimate, so the 40 Zord Strike fits (was 30); 56 in Super Charge (45 x 1.25, was 36).
	 */
	public static final float MAX_HIT = 45f;
	public static final float MAX_HIT_SUPER = 56f;

	private DinoCharge() {
	}

	public static void initialize() {
		// v0.18.7 balance: the morph's natural diamond armour is the shared one (never stacks with another power's)
		com.projecthero.mod.combat.HeroNaturalArmour.register("dino_charge", Rangers::transformed);
		DinoChargeItems.initialize();
		DinoChargeEntities.initialize();
		com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen.initialize();
		com.projecthero.mod.dinocharge.trial.EnergemTrial.initialize();
		RangerKits.register(Energem.RED_ENERGEM, new com.projecthero.mod.dinocharge.kit.RedRangerKit());
		RangerKits.register(Energem.BLACK_ENERGEM, new com.projecthero.mod.dinocharge.kit.BlackRangerKit());
		RangerKits.register(Energem.BLUE_ENERGEM, new com.projecthero.mod.dinocharge.kit.BlueRangerKit());
		RangerKits.register(Energem.GREEN_ENERGEM, new com.projecthero.mod.dinocharge.kit.GreenRangerKit());
		RangerKits.register(Energem.PINK_ENERGEM, new com.projecthero.mod.dinocharge.kit.PinkRangerKit());
		RangerDamage.initialize();
		com.projecthero.mod.dinocharge.zord.ZordNet.initialize();
		// v0.18.8: a Zord's or the Megazord's cockpit is sealed, like a rocket's cabin (no oxygen use in space)
		com.projecthero.mod.space.oxygen.SpaceOxygen.registerCabin(com.projecthero.mod.dinocharge.zord.Zords::sealedCabin,
				com.projecthero.mod.space.oxygen.SpaceOxygen.Supply.ZORD_CABIN);

		// the phrases are spoken in chat and go out as the Ranger ("<Red Ranger> Dino Charger, ready! Energize!")
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
			if (!Rangers.hasPower(sender)) {
				return true;
			}
			String text = message.signedContent();
			if (RangerPhrases.match(text) == null) {
				return true;
			}
			Energem e = Rangers.energem(sender);
			sender.server.getPlayerList().broadcastSystemMessage(Component.translatable("chat.type.text", Rangers.rangerName(e),
					Component.literal(text.strip())), false);
			sender.server.execute(() -> Rangers.onChat(sender, text));
			return false;
		});
		ServerPlayerEvents.JOIN.register(Rangers::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Rangers.onPlayerRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Rangers.hasPower(p)) {
				Rangers.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> Rangers.clearTransient(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (server.isSameThread()) {
				Rangers.clearTransient(handler.getPlayer());
			} else {
				server.executeIfPossible(() -> Rangers.clearTransient(handler.getPlayer()));
			}
		});
	}

	public static void clearSessionState() {
		com.projecthero.mod.dinocharge.trial.EnergemTrial.clearSessionState();
		Rangers.clearSessionState();
		com.projecthero.mod.dinocharge.zord.Zords.clearSessionState();
	}

	// ---------------------------------------------------------------- who

	/** Client-safe: holds an Energem (any Ranger). */
	public static @Nullable Energem ranger(Player player) {
		return Rangers.energem(player);
	}

	/** Client-safe: morphed as a Ranger. */
	public static boolean morphed(Player player) {
		return ranger(player) != null && Rangers.transformed(player);
	}

	// ---------------------------------------------------------------- Super Charge / Team Bond (client-safe reads)

	public static boolean superCharged(Player player) {
		RangerState s = Rangers.peek(player);
		return s != null && s.transformed && s.val(V_SUPER_UNTIL) > player.level().getGameTime();
	}

	public static int superTicksLeft(Player player) {
		RangerState s = Rangers.peek(player);
		if (s == null || !s.transformed) {
			return 0;
		}
		return (int) Math.max(0L, s.val(V_SUPER_UNTIL) - player.level().getGameTime());
	}

	/** Client-safe: ticks until Super Charge can be used again (0 = ready, also 0 while it is on). */
	public static int superCooldownLeft(Player player) {
		return superCharged(player) ? 0 : Rangers.cooldownRemaining(player, com.projecthero.mod.dinocharge.kit.RangerKit.SUPER);
	}

	public static int bond(Player player) {
		RangerState s = Rangers.peek(player);
		return s == null || !s.transformed ? 0 : (int) Math.min(BOND_MAX, s.val(V_BOND));
	}

	public static float damageScale(Player player) {
		float m = superCharged(player) ? SUPER_DAMAGE : 1f;
		return m * (1f + BOND_STEP * bond(player));
	}

	public static float maxHit(Player player) {
		return superCharged(player) ? MAX_HIT_SUPER : MAX_HIT;
	}
}
