package com.projecthero.mod.antman.entity;

/**
 * v0.18.11: the four ants from the films. {@code scale} sizes the shared GeckoLib model (1.0 = one block long).
 */
public enum AntKind {
	/** Big and black with wings: Antony, the flying mount. Only from the suit. */
	CARPENTER("carpenter_ant", 0.95f, 0.5f, 20.0, 3.0, 0.28, 0xFF1A1A1E, 0xFF3A3A42),
	/** Long, rust-brown, a big stinger: the Bullet Ant Sting. */
	BULLET("bullet_ant", 0.62f, 0.32f, 10.0, 4.0, 0.32, 0xFF6B2E14, 0xFF2A140A),
	/** Small, dark grey-brown, long legs, jittery: the distraction. */
	CRAZY("crazy_ant", 0.42f, 0.22f, 6.0, 1.0, 0.38, 0xFF4A4038, 0xFF26201C),
	/** Small, red-orange with a darker abdomen: the swarm, and most wild ants. */
	FIRE("fire_ant", 0.42f, 0.22f, 6.0, 2.0, 0.30, 0xFFB5381C, 0xFF5A1A0E);

	public final String id;
	public final float scale;
	public final float height;
	public final double health;
	public final double damage;
	public final double speed;
	/** Spawn-egg colours. */
	public final int eggA;
	public final int eggB;

	AntKind(String id, float scale, float height, double health, double damage, double speed, int eggA, int eggB) {
		this.id = id;
		this.scale = scale;
		this.height = height;
		this.health = health;
		this.damage = damage;
		this.speed = speed;
		this.eggA = eggA;
		this.eggB = eggB;
	}
}
