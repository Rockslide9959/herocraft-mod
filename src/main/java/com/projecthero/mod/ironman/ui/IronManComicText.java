package com.projecthero.mod.ironman.ui;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;

/**
 * v0.16.1 comic rework: the shared player-facing text for a suit's comic stats and its tap / Shift moves -- one source
 * for the I-key spec sheet, the Fabricator "View more" panel, the Call Armour compare panel and the Stark Gear screen.
 * Pure data (no rendering); every caller word-wraps what it gets (TooltipWrap rule).
 */
public final class IronManComicText {
	private IronManComicText() {
	}

	/** A label / value row. */
	public record Row(Component label, String value) {
	}

	private static String fmt(double v) {
		return v == Math.floor(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	public static String roman(int n) {
		return n == 1 ? "I" : n == 2 ? "II" : n == 3 ? "III" : n == 4 ? "IV" : n <= 0 ? "-" : String.valueOf(n);
	}

	/** v0.17.7: "total / t toughness-total  (helmet/chest/legs/boots)", e.g. "20 / t8  (3/8/6/3)". */
	public static String armour(IronManSuit suit) {
		int[] d = new int[4];
		float tough = 0f;
		ArmorItem.Type[] types = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
		for (int i = 0; i < 4; i++) {
			IronManArmorItem a = suit.armor(types[i]);
			if (a != null) {
				d[i] = a.getDefense();
				tough = a.getToughness();
			}
		}
		int[] total = armourTotals(suit);
		// v0.17.7: the totals first ("20 / t8"), then the per-piece split
		return total[0] + " / t" + total[1] + "  (" + d[0] + "/" + d[1] + "/" + d[2] + "/" + d[3] + ")";
	}

	/** v0.17.7: {total armour, total toughness} of the full suit (the four pieces' material values added up, rounded). */
	public static int[] armourTotals(IronManSuit suit) {
		int armour = 0;
		float tough = 0f;
		for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
				ArmorItem.Type.BOOTS }) {
			IronManArmorItem a = suit.armor(t);
			if (a != null) {
				armour += a.getDefense();
				tough += a.getToughness();
			}
		}
		return new int[] { armour, Math.round(tough) };
	}

	/** The comic stat rows: armour, integrity, absorb, flight, melee, repair, specials. */
	public static List<Row> stats(IronManSuit suit) {
		List<Row> out = new ArrayList<>();
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.name"), Component.translatable(suit.displayKey()).getString()));
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.armour"), armour(suit)));
		out.add(new Row(Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(suit.id()) ? "screen.projecthero.ironman_comic.nanites" : "screen.projecthero.ironman_comic.integrity"), fmt(suit.maxIntegrity())));
		// v0.17.7 (user, one armour system): no suit absorbs a share any more -- it loses the damage you take; the Hulkbuster's
		// shield takes every hit itself
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.absorb"),
				Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(suit.id()) ? "screen.projecthero.ironman_comic.nanite_cost" : suit.mirrorsDamage() ? "screen.projecthero.ironman_comic.mirror"
						: "screen.projecthero.ironman_comic.shield").getString()));
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.resistance"), suit.mirrorsDamage() && suit.resistanceAmplifier() >= 0
				? Component.translatable("screen.projecthero.ironman_comic.resistance_value", roman(suit.resistanceAmplifier() + 1),
						com.projecthero.mod.ironman.suit.SuitDefence.percent(suit.resistanceAmplifier() + 1)).getString()
				: Component.translatable("screen.projecthero.ironman_comic.resistance_none").getString()));
		if (suit.hasReactor()) {
			// v0.16.7 (user) Era I / Era II: the reactor is back -- capacity and regen
			out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.energy"), Component.translatable(
					"screen.projecthero.ironman_comic.energy_value", fmt(suit.energyCapacity()), com.projecthero.mod.ironman.IronManEnergy.WORN_CHARGE_SECONDS / 60, com.projecthero.mod.ironman.IronManEnergy.PLATFORM_CHARGE_SECONDS / 60).getString()));
		}
		String flight;
		if (suit.eraOne() && !suit.manualFlight()) {
			flight = Component.translatable("screen.projecthero.ironman_comic.flight." + suit.id()).getString(); // v0.16.7
		} else if (suit.eraOne()) {
			flight = Component.translatable("screen.projecthero.ironman_comic.flight_era1", fmt(suit.flightNormalBps()),
					fmt(suit.flightSprintBps()), fmt(com.projecthero.mod.flight.FlightSpeeds.ironMan(suit.id()).boost)).getString();
		} else if (!suit.manualFlight()) {
			flight = Component.translatable("screen.projecthero.ironman_comic.flight_hops").getString();
		} else if (suit.sprintFlight() && suit.flightSprintBps() > suit.flightNormalBps()) {
			flight = Component.translatable("screen.projecthero.ironman_comic.flight_value", fmt(suit.flightNormalBps()),
					fmt(suit.flightSprintBps()), fmt(com.projecthero.mod.flight.FlightSpeeds.ironMan(suit.id()).boost)).getString();
		} else {
			flight = Component.translatable("screen.projecthero.ironman_comic.flight_hover", fmt(suit.flightNormalBps())).getString();
		}
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.flight"), flight));
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.melee"), // v0.17.7 (user): MeleeBonus N
				Component.translatable("screen.projecthero.ironman_comic.melee_value", fmt(suit.strengthBonus()), fmt(suit.strengthBonus())).getString()));
		String repair = suit.eraOne() ? Component.translatable("screen.projecthero.ironman_comic.repair_gantry").getString() // v0.16.7
				: suit.selfRepairPerSecond() > 0f
				? Component.translatable("screen.projecthero.ironman_comic.repair_self", fmt(suit.selfRepairPerSecond())).getString()
				: Component.translatable(suit.hulkbuster() ? "screen.projecthero.ironman_comic.repair_pod"
						: "screen.projecthero.ironman_comic.repair_platform").getString();
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.repair"), repair));
		out.add(new Row(Component.translatable("screen.projecthero.ironman_comic.special"),
				Component.translatable("screen.projecthero.ironman_comic.special." + suit.id()).getString()));
		return out;
	}

	/** One line per key: "[R] Iron Punch 15 (1s) / Shift: Ground Pound 12 (8s)". {@code keys} = the bound key labels. */
	public static List<Component> moves(IronManSuit suit, String[] keys) {
		List<Component> out = new ArrayList<>();
		IronManComicKit.Kit kit = IronManComicKit.kit(suit.id());
		if (kit == null) {
			return out;
		}
		for (int slot = 1; slot <= 5; slot++) {
			IronManComicKit.Key k = kit.key(slot);
			String key = keys != null && keys.length >= slot ? keys[slot - 1] : String.valueOf(slot);
			out.add(Component.translatable("screen.projecthero.ironman_comic.move_line", key, move(k.tap()), move(k.shift())));
		}
		// v0.16.7 (user) Era I: C is a kit key too
		IronManComicKit.Key c = kit.key(6);
		if (c != null && c.tap() != null) {
			String key = keys != null && keys.length >= 6 ? keys[5] : "6";
			out.add(Component.translatable("screen.projecthero.ironman_comic.move_line_c", key, move(c.tap())));
			IronManComicKit.Move sneakC = com.projecthero.mod.ironman.ability.IronManSneakC.move(suit.id()); // v0.18.11 (user)
			if (sneakC != null) {
				out.add(Component.translatable("screen.projecthero.ironman_comic.move_line_sneak_c", key, move(sneakC)));
			}
		}
		out.add(Component.translatable("screen.projecthero.ironman_comic.move_line_c", Component.keybind("key.projecthero.power_select"),
				Component.translatable(com.projecthero.mod.ironman.ability.IronManHKey.moveKey(suit.id())))); // v0.18.11 (user): H
		return out;
	}

	/** "Iron Punch 15 (1s)". */
	public static Component move(IronManComicKit.Move m) {
		String dmg = m.damage() > 0f ? " " + fmt(m.damage()) : "";
		String cd = m.cooldownTicks() > 0 ? " (" + fmt(m.cooldownTicks() / 20.0) + "s)" : "";
		return Component.translatable(m.nameKey()).append(dmg + cd);
	}
}
