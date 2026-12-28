package com.projecthero.mod.ironman.nanite;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraFourCommon;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;

/**
 * v0.18.11 Era IV: the chest unit every nanotech suit lives in. Hold H: the suit flows back into it; tap H with no suit on: it grows out
 * again, at the suit's own speed ({@link EraFour.Def#suitUp}). The rules are the Mk XII unit's ({@code nano.NanoUnit}): the four real stacks
 * are always in exactly one place. Growing, all four are worn from the first tick; folding, they stay worn until the last moment and
 * change over in one tick, so a log-out, a death or a portal half-way finds the whole suit on the player. One suit in one unit: with a
 * Mk XII folded away there is no room.
 *
 * <p>Folded away an empty suit regrows as fast as a worn one out of a fight.
 */
public final class EraFourUnit {
	/** Folding back takes this share of the suit-up. */
	private static final float FOLD_SHARE = 0.6f;
	/** In a fight or falling it goes this many times as fast. */
	private static final float RUSH = 2.0f;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** What every viewer is told: the suit in the unit ("" = none), and what is running: +1 growing, -1 flowing back, 0 nothing. */
	public record Clip(String suit, int dir, long start, int ticks) {
		public static final Clip IDLE = new Clip("", 0, 0L, 0);
		public static final StreamCodec<RegistryFriendlyByteBuf, Clip> STREAM_CODEC = StreamCodec.of((buf, c) -> {
			buf.writeUtf(c.suit);
			buf.writeByte(c.dir);
			if (c.dir != 0) {
				buf.writeVarLong(c.start);
				buf.writeVarInt(c.ticks);
			}
		}, buf -> {
			String suit = buf.readUtf();
			int dir = buf.readByte();
			return dir == 0 ? new Clip(suit, 0, 0L, 0) : new Clip(suit, dir, buf.readVarLong(), buf.readVarInt());
		});

		/** How much of the suit is on the body, 0..1 ({@code now} = game time + partial tick). */
		public float grown(double now) {
			float t = dir == 0 || ticks <= 0 ? 1f : (float) Math.max(0.0, Math.min(1.0, (now - start) / ticks));
			return dir < 0 ? 1f - t : t;
		}

		public boolean running() {
			return dir != 0;
		}
	}

	private EraFourUnit() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
	}

	// ------------------------------------------------------------------ state

	public static Clip clip(Player p) {
		return p.getAttachedOrElse(ModAttachments.ERA_FOUR_CLIP, Clip.IDLE);
	}

	public static List<ItemStack> pieces(ServerPlayer p) {
		return p.getAttachedOrElse(ModAttachments.ERA_FOUR_UNIT, List.of());
	}

	public static boolean has(ServerPlayer p) {
		return !pieces(p).isEmpty();
	}

	/** The suit folded into the unit, or null. */
	public static String suitIn(ServerPlayer p) {
		List<ItemStack> in = pieces(p);
		return !in.isEmpty() && in.get(0).getItem() instanceof IronManArmorItem a ? a.suitId() : null;
	}

	public static boolean running(Player p) {
		return clip(p).running();
	}

	private static List<ItemStack> empty(ServerPlayer p) {
		List<ItemStack> out = new ArrayList<>();
		pieces(p).forEach(s -> out.add(s.copy()));
		p.removeAttached(ModAttachments.ERA_FOUR_UNIT);
		return out;
	}

	private static void show(ServerPlayer p, Clip c) {
		if (!c.equals(clip(p))) {
			p.setAttached(ModAttachments.ERA_FOUR_CLIP, c);
		}
	}

	private static Clip idle(ServerPlayer p) {
		String in = suitIn(p);
		return in == null ? Clip.IDLE : new Clip(in, 0, 0L, 0);
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.nanotech." + key).withStyle(colour), true);
	}

	// ------------------------------------------------------------------ into the unit

	/** H held in a nanotech suit. False when it can't (with a line saying why). */
	public static boolean fold(ServerPlayer p) {
		String suit = Nanites.worn(p);
		if (suit == null || !p.isAlive() || p.isSpectator() || !TonyStark.hasPower(p) || IronManSuitUpManager.inTransition(p)
				|| com.projecthero.mod.ultron.contagion.SuitHijack.blocksAbilities(p, true)) {
			return false;
		}
		if (!IronManArmor.wearingFullSuit(p, suit)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.need_full").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (has(p) || NanoUnit.has(p)) {
			say(p, "full", ChatFormatting.RED);
			return false;
		}
		if (IronManFlight.isFlying(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.land_first").withStyle(ChatFormatting.RED), true);
			return false;
		}
		EraFourCommon.collapse(p);
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(suit));
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		show(p, new Clip("", -1, p.level().getGameTime(), ticks(p, suit, FOLD_SHARE)));
		IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.8f, 1.3f);
		return true;
	}

	/** How long the suit takes, right now. */
	public static int ticks(ServerPlayer p, String suit, float share) {
		return Math.max(4, Math.round(EraFour.def(suit).suitUp() * 20f * share / (NanoUnit.fighting(p) ? RUSH : 1f)));
	}

	/** It has all flowed back: the four worn pieces change over, all in this tick. */
	private static boolean stow(ServerPlayer p) {
		String suit = Nanites.worn(p);
		if (suit == null || !IronManArmor.wearingFullSuit(p, suit) || has(p) || NanoUnit.has(p)) {
			return false;
		}
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(suit));
		float energy = IronManEnergy.energy(p, suit), nanites = IronManEnergy.integrity(p, suit);
		List<ItemStack> in = new ArrayList<>();
		for (EquipmentSlot slot : SLOTS) {
			ItemStack s = p.getItemBySlot(slot).copy();
			IronManEnergy.stampStack(s, energy, nanites);
			in.add(s);
		}
		for (EquipmentSlot slot : SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		p.setAttached(ModAttachments.ERA_FOUR_UNIT, List.copyOf(in));
		TonyStark.setActiveSuit(p, "");
		p.containerMenu.broadcastChanges();
		say(p, "folded_era4", ChatFormatting.AQUA);
		return true;
	}

	// ------------------------------------------------------------------ out of it

	/** Could a tap of H grow the suit back now? */
	public static boolean ready(ServerPlayer p) {
		return has(p) && p.isAlive() && !p.isSpectator() && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p)
				&& !IronManSuitUpManager.inTransition(p) && !EraThreeCall.coming(p) && !EraThreeCall.onItsWay(p) && !MicroRepeaterCall.locating(p);
	}

	/** H tapped: out of the unit and onto the player. Other armour goes to the inventory. */
	public static boolean unfold(ServerPlayer p) {
		String suit = suitIn(p);
		if (suit == null || !ready(p)) {
			return false;
		}
		int ticks = ticks(p, suit, 1f);
		List<ItemStack> out = empty(p);
		IronManEnergy.loadFromStack(p, suit, out.get(0));
		for (ItemStack s : out) {
			if (!IronManSuitUpManager.wearClosed(p, s)) {
				IronManSuitUpManager.giveBack(p, s);
			}
		}
		p.containerMenu.broadcastChanges();
		show(p, new Clip("", 1, p.level().getGameTime(), ticks));
		IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.8f, 1.6f);
		return true;
	}

	// ------------------------------------------------------------------ every tick

	/** From {@code IronManSuitTicker}, for every player. */
	public static void tick(ServerPlayer p) {
		if (has(p) && p.isAlive() && !TonyStark.hasPower(p)) {
			empty(p).forEach(s -> IronManSuitUpManager.giveBack(p, s));
			say(p, "power_lost", ChatFormatting.GRAY);
		}
		Clip c = clip(p);
		if (!c.running()) {
			if (p.tickCount % 20 == 0) {
				regrow(p);
			}
			show(p, idle(p));
			return;
		}
		String suit = Nanites.worn(p);
		if (!p.isAlive() || p.isSpectator() || suit == null || !IronManArmor.wearingFullSuit(p, suit)) {
			show(p, idle(p)); // cut short: whatever is worn stays worn
			return;
		}
		if (p.level().getGameTime() < c.start() + c.ticks()) {
			return;
		}
		if (c.dir() > 0) {
			say(p, "online", ChatFormatting.AQUA);
			IronManSounds.play(p, IronManSounds.HUD_ON, 0.8f, 1.1f);
		} else {
			stow(p);
		}
		show(p, idle(p));
	}

	/** One second in the unit. The stacks are swapped as a whole (an attachment's list is never changed in place). */
	private static void regrow(ServerPlayer p) {
		String suit = suitIn(p);
		if (suit == null) {
			return;
		}
		List<ItemStack> in = pieces(p);
		float max = IronManEnergy.maxIntegrity(suit), cur = IronManEnergy.stackIntegrity(in.get(0), suit);
		if (cur >= max) {
			return;
		}
		float next = Math.min(max, cur + max / Nanites.REGROW_SECONDS);
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack s : in) {
			ItemStack copy = s.copy();
			copy.set(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY, next);
			copy.set(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY_MAX, max);
			out.add(copy);
		}
		p.setAttached(ModAttachments.ERA_FOUR_UNIT, List.copyOf(out));
	}

	// ------------------------------------------------------------------ death

	/** As for worn armour: keepInventory keeps it in, else the pieces drop here (a Curse of Vanishing takes its piece). Public for the gametests. */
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
