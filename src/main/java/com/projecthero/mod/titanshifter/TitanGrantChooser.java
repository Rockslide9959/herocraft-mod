package com.projecthero.mod.titanshifter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.hero.GrantChoices;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7: Titan Shifting's grant choice -- the operator's {@code /projecthero power grant titan_shifter} opens the same four
 * Titan cards as the Titan Serum's picker (no serum used). The player holds the Attack Titan until they pick.
 */
public final class TitanGrantChooser implements GrantChoices.Chooser {
	/** Menu order, as in the Titan Serum's picker. */
	private static final TitanType[] ORDER = { TitanType.GENERIC_TITAN, TitanType.ARMORED_TITAN, TitanType.FEMALE_TITAN,
			TitanType.BEAST_TITAN };

	/** The short command names: {@code /projecthero power grant titan_shifter <player> female}. */
	public static String commandName(TitanType t) {
		return switch (t) {
			case GENERIC_TITAN -> "attack";
			case ARMORED_TITAN -> "armored";
			case FEMALE_TITAN -> "female";
			case BEAST_TITAN -> "beast";
		};
	}

	@Override
	public Component title(ServerPlayer player) {
		return Component.translatable("screen.projecthero.titan_picker.title");
	}

	@Override
	public List<GrantChoices.Option> options(ServerPlayer player) {
		List<GrantChoices.Option> out = new ArrayList<>();
		for (TitanType t : ORDER) {
			out.add(new GrantChoices.Option(commandName(t), Component.translatable(t.nameKey()),
					Component.translatable("screen.projecthero.titan_picker.size", Math.round(t.dimensionHeight()), TitanCharges.max(t)),
					Component.translatable(t.descKey())));
		}
		return out;
	}

	@Override
	public String current(ServerPlayer player) {
		return null; // the Attack Titan is only a stand-in until they pick, so no card is marked as theirs
	}

	@Override
	public Map<String, String> aliases() {
		return Map.of("armoured", "armored", "generic_titan", "attack", "armored_titan", "armored", "female_titan", "female",
				"beast_titan", "beast");
	}

	@Override
	public boolean holds(ServerPlayer player) {
		return TitanShifter.isShifter(player);
	}

	@Override
	public boolean apply(ServerPlayer player, String optionId) {
		for (TitanType t : ORDER) {
			if (commandName(t).equals(optionId)) {
				return TitanShifter.applyGrantChoice(player, t);
			}
		}
		return false;
	}
}
