package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForms;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5: the one place each cutscene's gate lives, so the rules still being decided are changed here and nowhere else.
 */
public final class SaiyanUnlocks {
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

	/** Ticks {@code p} has spent in God form toward Blue. */
	public static long godTicks(Player p) {
		var s = p.getAttached(com.projecthero.mod.attachment.ModAttachments.SAIYAN_STATE);
		return s == null ? 0L : s.progress.getOrDefault(SaiyanForms.T_SSG, 0L);
	}

	/**
	 * Does {@code foe}'s hit, just taken, awaken Super Saiyan Blue in {@code p}? A Saiyan with God and without Blue, in God form, with
	 * {@link SaiyanConfig#SSB_TICKS} (30 min) in God behind them, left alive at or under {@link SaiyanConfig#SSB_HEALTH} (half) of their
	 * health by a stronger foe ({@link Saiyan#isStronger}: a boss, or half again their max health). Not while a cutscene already has them.
	 */
	public static boolean shouldAwakenBlue(Player p, LivingEntity foe) {
		return Saiyan.hasPower(p) && p.isAlive() && isGod(p) && !SaiyanForms.has(p, SaiyanForms.SSB) && Saiyan.form(p) == SaiyanForm.SSG
				&& godTicks(p) >= SaiyanConfig.SSB_TICKS && p.getHealth() <= p.getMaxHealth() * SaiyanConfig.SSB_HEALTH && Saiyan.isStronger(p, foe)
				&& !(p instanceof net.minecraft.server.level.ServerPlayer sp && com.projecthero.mod.cinematic.Cinematics.playing(sp));
	}
}
