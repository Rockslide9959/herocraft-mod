package com.projecthero.mod.saiyan.potara;

/** v0.18.2 Potara fusion numbers (the user's picks: 60 s, health added, about +30% power, 10-minute cooldown).
 * v0.18.5 (user: "make potara fusion last 5 minutes please"): 300 s. Plain constants, no saved config file, so nothing to migrate; the
 * cooldown is its own number (10 minutes from the split) and stays as it was. */
public final class PotaraConfig {
	private PotaraConfig() {
	}

	public static final int SECONDS = 300;
	public static final int TICKS = SECONDS * 20;
	/** Added to the controller's form Power % while fused. */
	public static final float POWER_BONUS = 0.30f;
	/** Both wearers this close (blocks), same dimension. */
	public static final double RANGE = 4.0;
	public static final int COOLDOWN_MINUTES = 10;
	public static final long COOLDOWN_TICKS = COOLDOWN_MINUTES * 60L * 20L;
	/** What each half is left on when the fused body is beaten (health, not hearts). */
	public static final float BEATEN_HEALTH = 4f;
}
