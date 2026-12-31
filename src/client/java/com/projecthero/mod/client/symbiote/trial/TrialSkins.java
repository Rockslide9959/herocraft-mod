package com.projecthero.mod.client.symbiote.trial;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;

/** A player's skin from the tab list, which every client has for everyone online, also in another dimension. */
final class TrialSkins {
	private TrialSkins() {
	}

	static PlayerSkin of(Optional<UUID> owner, UUID otherwise) {
		var conn = Minecraft.getInstance().getConnection();
		if (owner.isPresent() && conn != null) {
			PlayerInfo info = conn.getPlayerInfo(owner.get());
			if (info != null) {
				return info.getSkin();
			}
		}
		return DefaultPlayerSkin.get(owner.orElse(otherwise));
	}
}
