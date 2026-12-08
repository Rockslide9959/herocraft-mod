package com.projecthero.mod.space.mars.api;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars: the arena a match runs in (one per team, in the Trials' own dimension). The fighting floor is a flat disc round
 * {@link #centre()} with radius {@link #floorRadius()}; the gates stand on its edge. Two teams can fight at the same time in two
 * arenas, so never use world-wide searches: use {@link #fighters()} and {@link #enemies()}.
 */
public interface TrialArena {
	ServerLevel level();

	RandomSource random();

	/** The middle of the floor, at foot height (the air block you stand in). */
	BlockPos centre();

	/** Radius of the open fighting floor (about 80). */
	int floorRadius();

	/** The open air over the floor, in blocks (about 120). */
	int airHeight();

	// ---- the team ----

	/** Team members alive in the arena, knocked-down ones included. */
	List<ServerPlayer> fighters();

	/** Team members on their feet (alive, not knocked down): the ones worth attacking. */
	List<ServerPlayer> standing();

	/** How many players started this match (at least 1). */
	int teamSize();

	/** How often this team has lost this match. */
	int losses();

	/** The harder version champions enter by choice. */
	boolean champion();

	// ---- scaling ----

	/** 1 down to 0.5 (10% per loss), and 1.6 in the champions' version. Already applied to anything you {@link #spawn}. */
	double ease();

	/** For one big enemy: {@link #ease} times 1 + 0.75 per extra player. Already applied by {@link #spawnBoss}. */
	double bossHealth();

	/** For damage you deal by hand (abilities, hazards): multiply by this. Melee attributes of spawned mobs already have it. */
	double damage();

	/** For packs: how many to send out of {@code base} for one player (half as many again per extra player, at most 4 times). */
	int count(int base);

	// ---- enemies ----

	/** Adds a mob to the fight: placed, scaled by {@link #ease}, persistent, removed when the match ends. Returns it. */
	<T extends Entity> T spawn(T entity, Vec3 pos, float yaw);

	/** As {@link #spawn}, with its health scaled by {@link #bossHealth} too. */
	<T extends Entity> T spawnBoss(T entity, Vec3 pos, float yaw);

	/** Tracks an entity that is already in the world (split slimes, summons, thrown pillars) so it counts and gets cleaned up. */
	void track(Entity entity, boolean enemy);

	/** Living enemies. */
	List<Entity> enemies();

	/** 0..1: health left over all enemies sent so far in this match. */
	float enemyHealth();

	// ---- the gates ----

	/** Number of gates round the floor (8: 0 is south, opposite the ruler's box, then clockwise). 0 is the team's own gate. */
	int gates();

	/** Just inside gate {@code i}, on the floor. Wide enough for a chariot; gate 4 (under the ruler's box) is 20 wide and 24 high. */
	Vec3 gate(int i);

	/** The way an enemy coming out of gate {@code i} faces. */
	float gateYaw(int i);

	/** Raises gate {@code i}'s bars for {@code ticks}, with the sound. Spawn 10 blocks behind {@link #gate} to walk out of the dark. */
	void openGate(int i, int ticks);

	// ---- the show ----

	TrialHazards hazards();

	/** Points for the Crowd bar (0..100 over the whole run). Damage, dodges and kills already give some; use it for tricks. */
	void cheer(int points);

	/** The crowd goes quiet for {@code ticks} (Kharak's last phase: a big number). */
	void hush(int ticks);

	/** The crowd jumps up and roars, with no points. */
	void roar();

	/** A title on the team's screens. */
	void announce(Component title, Component subtitle);

	/** The match's clock, as given to {@link TrialMatch#tick}. */
	int time();
}
