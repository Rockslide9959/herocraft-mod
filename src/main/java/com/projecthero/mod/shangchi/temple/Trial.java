package com.projecthero.mod.shangchi.temple;

import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: something a player is in with their powers off: a fight with a {@link KungFuFoe}, or one of the martial artist's lessons. */
public interface Trial {
	/** The one who holds it is no more (unloaded, removed). */
	boolean over();

	/**
	 * Where it is held. Never named like one of the game's own methods ({@code level()}, {@code position()}): in the shipped jar those are renamed and
	 * this is not, so an entity would no longer have it and the game would crash ({@code gradle/InterfaceCheck.java} fails the build for that).
	 */
	Level trialLevel();

	Vec3 trialPosition();

	/** {@code p} (null: logged out) is out of it, powers back. {@code key}: what is said to that, or null. */
	void leave(UUID id, ServerPlayer p, String key);

	/** They would have died: whole again instead, with everything they had. */
	void fall(ServerPlayer p);

	/** Right now it is only something to watch: nothing may hurt them. */
	default boolean scene() {
		return false;
	}
}
