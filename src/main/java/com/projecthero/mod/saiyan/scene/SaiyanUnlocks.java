package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5: the one place each cutscene's gate lives, so the rules still being decided are changed here and nowhere else.
 */
public final class SaiyanUnlocks {
	/** The Blue awakening needs at least this share of the boss's damage dealt in God form. */
	public static final float BLUE_GOD_SHARE = 0.25f;

	private SaiyanUnlocks() {
	}

	/**
	 * May {@code p} start the Super Saiyan God ritual at a Ritual Beacon (helpers apart)?
	 *
	 * <p>TODO(v0.18.5 Saiyan revamp): the real rule is "Super Saiyan 3 unlocked" ({@code SaiyanForms.has(p, SaiyanForms.SSJ3)}). Super
	 * Saiyan 3's own unlock isn't decided yet, so for now reaching Super Saiyan is enough. Change only this line.
	 */
	public static boolean canStartGodRitual(Player p) {
		return Saiyan.hasPower(p) && SaiyanForms.has(p, SaiyanForms.SSJ);
	}

	/** {@code p} has Super Saiyan God already. */
	public static boolean isGod(Player p) {
		return SaiyanForms.has(p, SaiyanForms.SSG);
	}

	/** A boss whose fall can awaken Blue: Galactus, Doomsday or Darkseid. */
	public static boolean isBlueBoss(Entity boss) {
		return boss instanceof com.projecthero.mod.galactus.entity.GalactusEntity || boss instanceof com.projecthero.mod.doomsday.entity.DoomsdayEntity
				|| boss instanceof com.projecthero.mod.darkseid.entity.DarkseidEntity;
	}

	/**
	 * Does {@code boss}'s fall awaken Super Saiyan Blue in {@code p}? {@code godShare} is the share (0..1) of all the damage the boss took
	 * that {@code p} dealt while in God form ({@link BlueAwakening} keeps the ledger).
	 *
	 * <p>For now: a Saiyan with God and without Blue, in God form when the boss falls, who dealt at least 25% of its damage in God form.
	 * TODO(v0.18.5 Saiyan revamp): the real rule also needs 60 minutes in God form, counted only while fighting (a clock in
	 * {@code SaiyanState.progress}); until that time is done the boss's fall does nothing. Add it here.
	 */
	public static boolean shouldAwakenBlue(Player p, Entity boss, float godShare) {
		return isBlueBoss(boss) && Saiyan.hasPower(p) && p.isAlive() && isGod(p) && !SaiyanForms.has(p, SaiyanForms.SSB) && Saiyan.form(p) == SaiyanForm.SSG
				&& godShare >= BLUE_GOD_SHARE;
	}
}
