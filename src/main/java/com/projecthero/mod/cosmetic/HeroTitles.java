package com.projecthero.mod.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.8 (user): the titles a player can wear in front of their name, picked on the comma menu's Title page. One line per title in
 * {@link #ALL} (see {@link #ARES_CHAMPION}); the picker lists every title, greyed out with how to earn it until it is unlocked.
 *
 * <p>The worn title is ONE saved setting, {@link #SELECTED} (empty = None), synced to every client so name tags show it. The
 * {@code /champion} command toggles the same setting. Saves from before v0.18.8 only had {@link GladiatorGear#TITLE} (unlocked +
 * showing); until a player picks something, that is read as the selection.
 */
public final class HeroTitles {
	/**
	 * A title. {@code formatKey} is the name with the title ({@code "[Champion] %s"}), {@code labelKey} its name on the picker,
	 * {@code earnKey} how to unlock it.
	 */
	public record HeroTitle(String id, String formatKey, String labelKey, String earnKey, ChatFormatting colour,
			Predicate<Player> unlocked) {
		public Component label() {
			return Component.translatable(labelKey);
		}
	}

	private static final List<HeroTitle> TITLES = new ArrayList<>();
	public static final List<HeroTitle> ALL = Collections.unmodifiableList(TITLES);

	/** Win the Trials of Mars (the Trials of Ares). */
	public static final HeroTitle ARES_CHAMPION = register(new HeroTitle("ares_champion", "projecthero.ares_champion",
			"projecthero.title.ares_champion", "projecthero.title.ares_champion.earn", ChatFormatting.GOLD,
			p -> p.getAttached(GladiatorGear.TITLE) != null));

	/** The worn title's id; "" = None. Kept through death, saved with the player, seen by everyone. */
	public static final AttachmentType<String> SELECTED = AttachmentRegistry.create(ProjectHeroMod.id("hero_title"),
			b -> b.persistent(Codec.STRING).copyOnDeath().syncWith(ByteBufCodecs.STRING_UTF8.cast(), AttachmentSyncPredicate.all()));

	private HeroTitles() {
	}

	private static HeroTitle register(HeroTitle title) {
		TITLES.add(title);
		return title;
	}

	public static Optional<HeroTitle> byId(String id) {
		for (HeroTitle t : TITLES) {
			if (t.id().equals(id)) {
				return Optional.of(t);
			}
		}
		return Optional.empty();
	}

	/** The worn title, if it is still unlocked. */
	public static Optional<HeroTitle> selected(Player p) {
		String id;
		if (p.hasAttached(SELECTED)) {
			id = p.getAttached(SELECTED);
		} else {
			// before v0.18.8: the Champion's title showed unless /champion had hidden it
			id = Boolean.TRUE.equals(p.getAttached(GladiatorGear.TITLE)) ? ARES_CHAMPION.id() : "";
		}
		return byId(id).filter(t -> t.unlocked().test(p));
	}

	public static boolean wearing(Player p, HeroTitle title) {
		return selected(p).filter(t -> t == title).isPresent();
	}

	/** Server: wear {@code id} ("" = None). Refused (false) for an unknown or locked title. */
	public static boolean select(ServerPlayer p, String id) {
		if (!id.isEmpty()) {
			Optional<HeroTitle> t = byId(id);
			if (t.isEmpty() || !t.get().unlocked().test(p)) {
				return false;
			}
		}
		p.setAttached(SELECTED, id);
		// the old flag stays in step so anything still reading it agrees
		if (p.getAttached(GladiatorGear.TITLE) != null) {
			p.setAttached(GladiatorGear.TITLE, id.equals(ARES_CHAMPION.id()));
		}
		p.server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, p));
		return true;
	}

	/** The name with the worn title in front, or empty without one. */
	public static Optional<Component> titled(Player p, Component name) {
		return selected(p).map(t -> Component.translatable(t.formatKey(), Component.empty().withStyle(ChatFormatting.WHITE).append(name))
				.withStyle(t.colour()));
	}
}
