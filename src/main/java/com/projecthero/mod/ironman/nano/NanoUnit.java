package com.projecthero.mod.ironman.nano;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;

/**
 * v0.18.11: the Mk XII's third hold-H choice, Tony's first and simplest nanotech. The suit dissolves into the clothes you are wearing, with
 * nothing to be seen of it, and a tap of H brings it back (user, 2026-12-28: "so that it doesnt go back into a chest housing unit, make it so
 * that maybe it dissipates into clothes"). What it looks like is {@code client.ironman.nano.WraithShift}.
 *
 * <p><b>Where the suit is.</b> Always in exactly one place. Packed, the four real stacks are kept in {@link ModAttachments#NANO_UNIT} (saved
 * with the player, kept through death), their charge and integrity stamped on. Going on, all four are worn from the first tick; coming off
 * they stay worn until the clip's last moment ({@link #SHIFT}) and then change over in a single tick. A log-out, a death or a trip to another
 * dimension half-way therefore finds the whole suit on the player.
 *
 * <p><b>Rules.</b> A tap calls only the packed suit, never one in Sentry Mode, and there is room for one. Charge and integrity stand still
 * meanwhile. <b>Death</b> is as for a worn suit: with keepInventory it stays, without it the four pieces drop where you died. <b>Losing the
 * power</b>: the pieces go to the inventory (or the feet).
 */
public final class NanoUnit {
	public static final String SUIT = EraThree.WRAITH;
	/** Seconds the suit takes to go on, and to dissolve; what is left of the clip after that is only there for the armour to have arrived everywhere. */
	public static final float SHIFT = 1.5f, SHIFT_END = 1.7f;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Hurt, or having hit something, this recently is a fight. */
	private static final int FIGHT_TICKS = 100;
	private static final double DANGER_RANGE = 16.0;
	private static final float FALLING = 4f;

	private NanoUnit() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p) {
				hurry(p);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
	}

	// ------------------------------------------------------------------ state

	/** Is a suit packed away in this player's clothes? (Server side; clients read {@link NanoClip#unit}.) */
	public static boolean has(ServerPlayer p) {
		return !pieces(p).isEmpty();
	}

	/** The packed stacks. Never change them. */
	public static List<ItemStack> pieces(ServerPlayer p) {
		return p.getAttachedOrElse(ModAttachments.NANO_UNIT, List.of());
	}

	/** Is the suit going on or dissolving right now? */
	public static boolean running(ServerPlayer p) {
		return NanoClip.of(p).running();
	}

	private static List<ItemStack> empty(ServerPlayer p) {
		List<ItemStack> out = new ArrayList<>();
		pieces(p).forEach(s -> out.add(s.copy()));
		p.removeAttached(ModAttachments.NANO_UNIT);
		return out;
	}

	private static void show(ServerPlayer p, NanoClip clip) {
		if (!clip.equals(NanoClip.of(p))) {
			p.setAttached(ModAttachments.NANO_CLIP, clip);
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.nanotech." + key).withStyle(colour), true);
	}

	// ------------------------------------------------------------------ into the clothes

	/** The hold-H choice Nanotech. False when it can't (with a line saying why). */
	public static boolean fold(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || !TonyStark.hasPower(p) || !SUIT.equals(IronManArmor.wornSuitId(p))
				|| IronManSuitUpManager.inTransition(p) || com.projecthero.mod.ultron.contagion.SuitHijack.blocksAbilities(p, true)) {
			return false;
		}
		if (!IronManArmor.wearingFullSuit(p, SUIT)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.need_full").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (has(p)) {
			say(p, "full", ChatFormatting.RED);
			return false;
		}
		if (IronManFlight.isFlying(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.land_first").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (IronManEnergy.integrity(p, SUIT) <= 0f) {
			return false; // it is about to throw its wearer out
		}
		EraOneMk5Cloak.end(p);
		EraThreeWraith.endCloak(p);
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(SUIT));
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		long now = p.level().getGameTime();
		show(p, new NanoClip(false, NanoClip.DOWN, now, fighting(p) ? now : 0L, 0f, false));
		return true;
	}

	/** It has dissolved: the four worn pieces change over, all in this tick. */
	private static boolean stow(ServerPlayer p) {
		if (!IronManArmor.wearingFullSuit(p, SUIT) || has(p) || IronManEnergy.integrity(p, SUIT) <= 0f) {
			return false;
		}
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(SUIT));
		float energy = IronManEnergy.energy(p, SUIT), integrity = IronManEnergy.integrity(p, SUIT);
		List<ItemStack> in = new ArrayList<>();
		for (EquipmentSlot slot : SLOTS) {
			ItemStack s = p.getItemBySlot(slot).copy();
			IronManEnergy.stampStack(s, energy, integrity);
			in.add(s);
		}
		for (EquipmentSlot slot : SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		p.setAttached(ModAttachments.NANO_UNIT, List.copyOf(in));
		TonyStark.setActiveSuit(p, "");
		p.containerMenu.broadcastChanges();
		say(p, "folded", ChatFormatting.AQUA);
		return true;
	}

	// ------------------------------------------------------------------ and back

	/** Could a tap of H bring the suit back now? */
	public static boolean ready(ServerPlayer p) {
		return has(p) && p.isAlive() && !p.isSpectator() && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p)
				&& !IronManSuitUpManager.inTransition(p) && !EraThreeCall.coming(p) && !EraThreeCall.onItsWay(p) && !MicroRepeaterCall.locating(p);
	}

	/** H tapped: back onto the player. Other armour goes to the inventory. */
	public static boolean unfold(ServerPlayer p) {
		if (!ready(p)) {
			return false;
		}
		List<ItemStack> out = empty(p);
		long now = p.level().getGameTime();
		show(p, new NanoClip(false, NanoClip.UP, now, fighting(p) ? now : 0L, 0f, false)); // (first: nobody sees the whole suit before it forms)
		IronManEnergy.loadFromStack(p, SUIT, out.get(0));
		for (ItemStack s : out) {
			if (!IronManSuitUpManager.wearClosed(p, s)) {
				IronManSuitUpManager.giveBack(p, s);
			}
		}
		p.containerMenu.broadcastChanges();
		return true;
	}

	/** In a fight, hunted or falling: it has to go faster. */
	public static boolean fighting(ServerPlayer p) {
		if (p.fallDistance > FALLING && !p.isInWater()
				|| p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < FIGHT_TICKS
				|| p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < FIGHT_TICKS) {
			return true;
		}
		return !p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DANGER_RANGE), m -> m.isAlive() && m.getTarget() == p).isEmpty();
	}

	/** Hurt half-way: the rest goes faster. */
	public static void hurry(ServerPlayer p) {
		NanoClip c = NanoClip.of(p);
		if (c.running()) {
			show(p, c.rushed(p.level().getGameTime()));
		}
	}

	// ------------------------------------------------------------------ every tick

	/** From {@code IronManSuitTicker}, for every player. */
	public static void tick(ServerPlayer p) {
		if (has(p) && p.isAlive() && !TonyStark.hasPower(p)) {
			empty(p).forEach(s -> IronManSuitUpManager.giveBack(p, s));
			say(p, "power_lost", ChatFormatting.GRAY);
		}
		NanoClip c = NanoClip.of(p);
		if (!c.active()) {
			show(p, NanoClip.idle(has(p)));
			return;
		}
		if (!p.isAlive() || p.isSpectator() || c.running() && !IronManArmor.wearingFullSuit(p, SUIT)) {
			show(p, NanoClip.idle(has(p))); // cut short: whatever is worn stays worn
			return;
		}
		float t = c.time(p.level().getGameTime());
		if (c.running() && t >= SHIFT) {
			if (c.up()) {
				say(p, "online", ChatFormatting.AQUA);
			} else if (!stow(p)) {
				show(p, NanoClip.idle(has(p)));
				return;
			}
			show(p, c.finished(has(p)));
		} else if (c.done() && (t >= SHIFT_END || c.up() != IronManArmor.wearingFullSuit(p, SUIT))) {
			show(p, NanoClip.idle(has(p)));
		}
	}

	// ------------------------------------------------------------------ death

	/** As for worn armour: keepInventory keeps it on, else the pieces drop here (a Curse of Vanishing takes its piece). Public for the gametests. */
	public static void onDeath(ServerPlayer p) {
		if (!has(p) || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
			return;
		}
		for (ItemStack s : empty(p)) {
			if (!EnchantmentHelper.has(s, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
				p.drop(s, true, false);
			}
		}
	}

}
