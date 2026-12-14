package com.projecthero.mod.saiyan;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.hero.GrantChoices;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7 Vegeta path: the Saiyan's grant choice on the shared grant chooser -- Kakarot's path (Goku, the kit as it was) or the
 * Prince's path (Vegeta). Asked after Vegeta's trial ({@link SaiyanPath#offer}) and by {@code /projecthero power grant saiyan}
 * ({@code /projecthero power grant saiyan <player> goku|vegeta} names it). The player is on Kakarot's path until they pick.
 */
public final class SaiyanGrantChooser implements GrantChoices.Chooser {
	public static final String GOKU = "goku", VEGETA = "vegeta";

	@Override
	public Component title(ServerPlayer player) {
		return Component.translatable("screen.projecthero.saiyan.path.title");
	}

	@Override
	public List<GrantChoices.Option> options(ServerPlayer player) {
		return List.of(option(GOKU), option(VEGETA));
	}

	private static GrantChoices.Option option(String id) {
		String k = "screen.projecthero.saiyan.path." + id;
		return new GrantChoices.Option(id, Component.translatable(k), Component.translatable(k + ".who"), Component.translatable(k + ".desc"));
	}

	@Override
	public String current(ServerPlayer player) {
		return player != null && SaiyanPath.vegeta(player) ? VEGETA : null; // Kakarot's is only the default until they pick
	}

	@Override
	public Map<String, String> aliases() {
		return Map.of("kakarot", GOKU, "prince", VEGETA);
	}

	@Override
	public boolean holds(ServerPlayer player) {
		return Saiyan.hasPower(player);
	}

	@Override
	public boolean apply(ServerPlayer player, String optionId) {
		SaiyanPath.chosen(player, VEGETA.equals(optionId));
		return true;
	}
}
