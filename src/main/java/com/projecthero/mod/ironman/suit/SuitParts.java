package com.projecthero.mod.ironman.suit;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: each part of the suit works as soon as it is on): what a suit that arrives in parts can do with only some of them on. One table,
 * move -> the parts it needs, for a call that is still running and for a suit of which only some pieces are worn. Boots are the jets, gauntlets
 * the repulsors, the chest the unibeam and whatever hangs on the reactor, the helmet the HUD and the targeting.
 */
public final class SuitParts {
	public enum Need {
		HAND, HANDS, CHEST, HELMET, BOOTS, WHOLE;

		/** {@code message.projecthero.ironman.need_part.*} */
		public String messageKey() {
			return "message.projecthero.ironman.need_part." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	private static final Map<String, Need> TABLE = new HashMap<>();
	private static final Map<String, Need> WEAPONS = new HashMap<>();
	/** What a move that isn't in the table needs, by its key (R G X Z V C, then the same with Shift). */
	private static final Need[] BY_KEY = { Need.HAND, Need.HAND, Need.BOOTS, Need.HAND, Need.CHEST, Need.CHEST },
			BY_SHIFT_KEY = { Need.HANDS, Need.HANDS, Need.CHEST, Need.CHEST, Need.CHEST, Need.WHOLE };

	static {
		TABLE.put(EraFourExtremis.BLADE_ID, Need.HAND);
		TABLE.put(EraFourExtremis.SONIC_ID, Need.HANDS);
		TABLE.put(EraFourExtremis.BURST_ID, Need.BOOTS);
		TABLE.put(EraFourExtremis.PUNCH_ID, Need.HAND);
		TABLE.put(EraFourExtremis.BOMBS_ID, Need.CHEST); // (out of the shoulders)
		TABLE.put(EraFourExtremis.C_ID, Need.CHEST);
		TABLE.put(EraFourExtremis.OVERLOAD_ID, Need.CHEST);
		TABLE.put(EraFourExtremis.NOVA_ID, Need.WHOLE);
		WEAPONS.put(ArmourySpec.W_SHIELD, Need.HAND);
		WEAPONS.put(ArmourySpec.W_LASERS, Need.HAND);
		WEAPONS.put(ArmourySpec.W_BLADES, Need.HAND);
		WEAPONS.put(ArmourySpec.W_X_LASERS, Need.HAND);
		WEAPONS.put(ArmourySpec.W_X_GRIPS, Need.HAND);
		WEAPONS.put(ArmourySpec.W_X_CLOAK, Need.WHOLE);
		WEAPONS.put(ArmourySpec.W_X_STORM, Need.WHOLE);
		WEAPONS.put(ArmourySpec.W_X_SPLIT, Need.WHOLE);
		WEAPONS.put(ArmourySpec.W_X_THOUGHT, Need.HELMET);
		WEAPONS.put(ArmourySpec.W_X_MIND, Need.HELMET);
	}

	private SuitParts() {
	}

	/** Is this one of the suits that arrive in parts? */
	public static boolean covers(String suitId) {
		return MicroRepeaterCall.callable(suitId);
	}

	/** The suit whose parts are on: the worn one, or the one arriving once its first part is on. */
	public static String suitId(Player p) {
		String worn = IronManArmor.wornSuitId(p);
		if (worn != null) {
			return worn;
		}
		MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
		return st != null && !IronManArmor.wearingAnyIronMan(p) && anyOn(st) ? st.suitId() : null;
	}

	private static boolean anyOn(MicroRepeaterCall.State st) {
		for (int v : st.landed()) {
			if (v >= 0) {
				return true;
			}
		}
		return false;
	}

	/** Is {@code part} of {@code suitId} on and shut? */
	public static boolean on(Player p, String suitId, Part part) {
		if (IronManArmor.isPieceWorn(p, part.slot, suitId)) {
			return true;
		}
		MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
		return st != null && st.suitId().equals(suitId) && st.built(part, p.level().getGameTime() - st.start());
	}

	public static boolean has(Player p, String suitId, Need need) {
		return switch (need) {
			case HAND -> on(p, suitId, Part.RIGHT_GAUNTLET) || on(p, suitId, Part.LEFT_GAUNTLET);
			case HANDS -> on(p, suitId, Part.RIGHT_GAUNTLET) && on(p, suitId, Part.LEFT_GAUNTLET);
			case CHEST -> on(p, suitId, Part.CHEST);
			case HELMET -> on(p, suitId, Part.HELMET);
			case BOOTS -> on(p, suitId, Part.RIGHT_BOOT) && on(p, suitId, Part.LEFT_BOOT);
			case WHOLE -> IronManArmor.wearingFullSuit(p, suitId);
		};
	}

	/** What {@code moveId} needs on {@code p}, wearing {@code suitId} (V: the weapon it has picked). */
	public static Need need(Player p, String suitId, String moveId) {
		Need n = TABLE.get(moveId);
		if (n != null) {
			return n;
		}
		ArmourySpec.Spec spec = ArmourySpec.of(suitId);
		if (spec != null && moveId.equals(spec.weaponId())) {
			return WEAPONS.getOrDefault(IronManArmoury.selectedWeapon(p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, null), suitId), Need.CHEST);
		}
		for (int slot = 1; slot <= 6; slot++) {
			for (int shift = 0; shift < 2; shift++) {
				IronManComicKit.Move m = IronManComicKit.move(suitId, slot, shift == 1);
				if (m != null && m.id().equals(moveId)) {
					return (shift == 1 ? BY_SHIFT_KEY : BY_KEY)[slot - 1];
				}
			}
		}
		return Need.CHEST;
	}

	/** Can {@code p} use {@code moveId} with the parts that are on? */
	public static boolean can(Player p, String suitId, String moveId) {
		return has(p, suitId, need(p, suitId, moveId));
	}

	/** The suit whose boot jets carry {@code p}, or null: its boots are worn, or a call has brought a boot and a gauntlet. */
	public static String jets(Player p) {
		String worn = IronManArmor.wornSuitId(p);
		if (worn != null && IronManArmor.isPieceWorn(p, EquipmentSlot.FEET, worn)) {
			return worn;
		}
		return MicroRepeaterCall.flightOnline(p) && TonyStark.hasPower(p) ? MicroRepeaterCall.state(p).suitId() : null;
	}

	/** The same, as the suit itself; null when there is none. */
	public static IronManSuit jetSuit(Player p) {
		String id = jets(p);
		return id == null ? null : IronManSuits.byId(id);
	}
}
