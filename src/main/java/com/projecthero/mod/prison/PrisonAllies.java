package com.projecthero.mod.prison;

import com.projecthero.mod.prison.boss.PrisonBoss;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.minecraft.world.entity.Entity;

/** v0.18.7 Supervillain Prison: who belongs to the prison (inmates, rogue guards, the escaped villains). */
public final class PrisonAllies {
	private PrisonAllies() {
	}

	/** An inmate, a rogue guard or one of the prison's bosses: they never hurt each other and the floors never shock them. */
	public static boolean isPrisoner(Entity e) {
		return e instanceof PrisonMob || e instanceof PrisonBoss;
	}
}
