package com.projecthero.mod.doctordoom;

import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.OwnableEntity;

/**
 * v0.18.11: something a player in Doom's armour called up (a Doombot of his Legion, a time clone, a Mystic Imp). It fights with the
 * boss's own bodies and shots, but by the players' rules: {@link DoomCombat} asks {@link #wielder} who it hits for. It is an
 * {@link OwnableEntity}, so every power's targeting already treats it as his (and his squad's) summon.
 */
public interface DoomAlly extends OwnableEntity {
	/** The player it fights for, or null while he is not in this world. */
	default ServerPlayer wielder() {
		UUID id = getOwnerUUID();
		return id != null && level().getPlayerByUUID(id) instanceof ServerPlayer p ? p : null;
	}
}
