// The humanoid fighters' clips: one list for the server (length, hit ticks), the client model and the previews.
// Tracks: part -> [tick, x, y, z] in radians, absolute for limbs (they replace the walk while the clip runs), added for bones (weapon...). lean: forward bend, twist: the
// upper body turned (+ = right shoulder forward), drop: the whole body lowered (pixels). Weapon x: 0 = square to the arm; negative = laid back toward the shoulder, positive = along the arm.
'use strict';
const C = {};
// held this way when nothing else is going on, per fighter
const HOLD = {
	mars_recruit: { arm_r: [-0.5, 0, 0.1], arm_l: [-0.75, 0.45, 0], weapon: [-0.75, 0, 0] }, mars_guard: { arm_r: [-0.6, -0.1, 0.12], weapon: [-0.75, 0, 0] },
	prisoner_brute: { arm_r: [0.1, 0, 0.25], arm_l: [0.1, 0, -0.25], weapon: [1.2, 0, 0], lean: [0.2, 0, 0] }, prisoner_archer: { arm_l: [-0.5, 0.1, -0.1], weapon_l: [0, 0, 0] }, prisoner_healer: { arm_r: [-0.7, -0.5, 0.2], arm_l: [-0.7, 0.5, -0.2] },
	prisoner_blade: { arm_r: [-0.55, 0, 0.35], arm_l: [-0.55, 0, -0.35], lean: [0.35, 0, 0] }, dust_wraith: { arm_r: [-0.9, 0.1, 0.35], arm_l: [-0.9, -0.1, -0.35], lean: [0.3, 0, 0] }, cinderguard: { arm_r: [-0.7, -0.3, 0], arm_l: [-0.9, 0.75, 0], weapon: [-0.35, 0, -0.5] },
	phobos: { arm_r: [-0.5, 0, 0.2], arm_l: [-0.5, 0, -0.2], weapon: [-0.3, 0, 0], weapon_l: [-0.3, 0, 0] }, deimos: { arm_r: [-0.65, -0.15, 0.1], arm_l: [-0.3, 0.2, -0.1], weapon: [-0.6, 0, 0] },
};
// spear straight out (9)
C.thrust = { n: 20, hits: [9], arm_r: [[0, -0.5, 0, 0.1], [5, 0.5, 0, 0.35], [9, -1.5, -0.1, 0], [12, -1.5, -0.1, 0], [20, -0.5, 0, 0.1]], weapon: [[0, -0.75, 0, 0], [5, -0.1, 0, 0], [9, 1.5, 0, 0], [12, 1.5, 0, 0], [20, -0.75, 0, 0]], twist: [[0, 0, 0, 0], [5, 0, -0.5, 0], [9, 0, 0.5, 0], [12, 0, 0.45, 0], [20, 0, 0, 0]], lean: [[0, 0, 0, 0], [5, -0.1, 0, 0], [9, 0.3, 0, 0], [20, 0, 0, 0]] };
C.block = { n: 10, loop: 1, hits: [], arm_l: [[0, -1.35, 0.95, 0]], arm_r: [[0, 0.1, 0, 0.3]], weapon: [[0, 0.4, 0, 0]], lean: [[0, 0.2, 0, 0]], drop: [[0, 1, 0, 0]] };
C.bash = { n: 18, hits: [8], arm_l: [[0, -1.2, 0.9, 0], [5, -0.7, 1.2, 0], [8, -1.6, 0.5, 0], [11, -1.6, 0.5, 0], [18, -0.75, 0.45, 0]], twist: [[0, 0, 0, 0], [5, 0, 0.5, 0], [8, 0, -0.6, 0], [18, 0, 0, 0]], lean: [[0, 0, 0, 0], [8, 0.35, 0, 0], [18, 0, 0, 0]] };
// the javelin throw (12)
C.hurl = { n: 24, hits: [12], arm_r: [[0, -0.5, 0, 0.1], [8, -2.5, 0.3, 0.3], [12, -1.3, -0.2, 0], [16, -0.6, -0.3, 0], [24, -0.5, 0, 0.1]], weapon: [[0, -0.75, 0, 0], [8, -0.6, 0, 0], [24, -0.6, 0, 0]], arm_l: [[0, -0.7, 0.4, 0], [8, -1.5, 0.1, 0], [12, 0.2, 0, -0.2], [24, -0.7, 0.4, 0]], twist: [[0, 0, 0, 0], [8, 0, -0.6, 0], [12, 0, 0.5, 0], [24, 0, 0, 0]], lean: [[0, 0, 0, 0], [8, -0.2, 0, 0], [13, 0.4, 0, 0], [24, 0, 0, 0]] };
// a big level cut with a pole weapon (11)
C.sweep = { n: 28, hits: [11], arm_r: [[0, -0.6, 0, 0.1], [7, -1.4, 0.7, 0.2], [11, -1.4, -0.4, 0], [14, -1.4, -0.9, 0], [28, -0.6, 0, 0.1]], arm_l: [[0, -0.6, 0.3, 0], [7, -1.3, 1.2, 0], [11, -1.3, 0.5, 0], [14, -1.2, 0, 0], [28, -0.6, 0.3, 0]], weapon: [[0, -0.75, 0, 0], [7, 1.2, 0, 0], [14, 1.2, 0, 0], [28, -0.75, 0, 0]], twist: [[0, 0, 0, 0], [7, 0, -0.9, 0], [11, 0, 0.35, 0], [14, 0, 0.8, 0], [28, 0, 0, 0]], lean: [[0, 0, 0, 0], [11, 0.25, 0, 0], [28, 0, 0, 0]] };
// over the head and down (14)
C.slam = { n: 32, hits: [14], arm_r: [[0, -0.6, 0, 0.1], [9, -2.9, 0.15, 0], [11, -2.95, 0.15, 0], [14, -0.75, -0.2, 0], [20, -0.75, -0.2, 0], [32, -0.6, 0, 0.1]], arm_l: [[0, -0.6, 0.3, 0], [9, -2.8, -0.25, 0], [11, -2.85, -0.25, 0], [14, -0.75, 0.5, 0], [20, -0.75, 0.5, 0], [32, -0.6, 0.3, 0]], weapon: [[0, -0.5, 0, 0], [9, -0.5, 0, 0], [14, 0.6, 0, 0], [20, 0.6, 0, 0], [32, -0.5, 0, 0]], lean: [[0, 0, 0, 0], [9, -0.35, 0, 0], [14, 0.7, 0, 0], [20, 0.65, 0, 0], [32, 0, 0, 0]], drop: [[0, 0, 0, 0], [11, 0, 0, 0], [14, 2, 0, 0], [20, 2, 0, 0], [32, 0, 0, 0]] };
// the ball and chain, all the way round (14, 24)
C.flail = { n: 36, hits: [14, 24], arm_r: [[0, 0.1, 0, 0.3], [8, -1.5, 0.9, 1.2], [14, -1.5, -0.3, 0], [18, -1.4, 0.9, 1], [24, -1.5, -0.6, 0], [36, 0.1, 0, 0.3]], weapon: [[0, 1.2, 0, 0], [8, 1.3, 0, 0], [26, 1.3, 0, 0], [36, 1.2, 0, 0]], arm_l: [[0, 0.1, 0, -0.3], [10, -0.6, 0.6, -0.5], [26, -0.6, 0.6, -0.5], [36, 0.1, 0, -0.3]], twist: [[0, 0, 0, 0], [8, 0, -0.8, 0], [14, 0, 0.6, 0], [18, 0, -0.5, 0], [24, 0, 0.9, 0], [36, 0, 0, 0]], lean: [[0, 0.2, 0, 0], [14, 0.4, 0, 0], [24, 0.45, 0, 0], [36, 0.2, 0, 0]] };
// beats the chest: look at me
C.taunt = { n: 34, hits: [8], arm_r: [[0, 0.1, 0, 0.3], [5, -1.2, -0.9, 0], [8, -0.9, -1.1, 0], [12, -1.3, -0.7, 0], [16, -0.9, -1.1, 0], [22, -0.2, 0, 1.3], [30, -0.2, 0, 1.3], [34, 0.1, 0, 0.3]], arm_l: [[0, 0.1, 0, -0.3], [5, -1, 1, 0], [8, -1.3, 0.7, 0], [12, -0.9, 1.1, 0], [16, -1.3, 0.7, 0], [22, -0.2, 0, -1.3], [30, -0.2, 0, -1.3], [34, 0.1, 0, -0.3]], head: [[0, 0, 0, 0], [20, 0.1, 0, 0], [23, -0.6, 0, 0], [30, -0.6, 0, 0], [34, 0, 0, 0]], lean: [[0, 0.2, 0, 0], [22, -0.2, 0, 0], [30, -0.2, 0, 0], [34, 0.2, 0, 0]] };
// draws, and lets go (20)
C.shoot = { n: 28, hits: [20], arm_l: [[0, -0.5, 0.1, -0.1], [6, -1.5, 0.25, 0], [23, -1.5, 0.25, 0], [28, -0.5, 0.1, -0.1]], weapon_l: [[0, 0, 0, 0], [6, 0, 0, 0]], arm_r: [[0, 0, 0, 0.1], [6, -1.5, -0.55, 0], [18, -1.45, 0.35, 0.1], [20, -1.45, 0.35, 0.1], [22, -1.3, 0.8, 0.4], [28, 0, 0, 0.1]], twist: [[0, 0, 0, 0], [6, 0, -0.35, 0], [22, 0, -0.45, 0], [28, 0, 0, 0]] };
// hands out, light between them
C.mend = { n: 20, loop: 1, hits: [], arm_r: [[0, -1.5, -0.2, 0.1], [10, -1.65, -0.35, 0.1], [20, -1.5, -0.2, 0.1]], arm_l: [[0, -1.65, 0.35, -0.1], [10, -1.5, 0.2, -0.1], [20, -1.65, 0.35, -0.1]], head: [[0, 0.1, 0, 0]] };
// throws everyone off (10)
C.burst = { n: 24, hits: [10], arm_r: [[0, -0.7, -0.5, 0.2], [6, -1, -1.1, 0], [10, -0.6, 0.6, 1.5], [16, -0.6, 0.6, 1.5], [24, -0.7, -0.5, 0.2]], arm_l: [[0, -0.7, 0.5, -0.2], [6, -1, 1.1, 0], [10, -0.6, -0.6, -1.5], [16, -0.6, -0.6, -1.5], [24, -0.7, 0.5, -0.2]], head: [[0, 0, 0, 0], [6, 0.5, 0, 0], [10, -0.4, 0, 0], [24, 0, 0, 0]], lean: [[0, 0, 0, 0], [6, 0.35, 0, 0], [10, -0.2, 0, 0], [24, 0, 0, 0]] };
// two quick cuts and a cross (5, 10, 17)
C.combo = { n: 26, hits: [5, 10, 17], arm_r: [[0, -0.6, 0, 0.3], [3, -1.9, 0.6, 0.4], [5, -1.2, -0.6, 0], [10, -0.8, -0.8, 0], [14, -2.3, 0.5, 0.5], [17, -1, -0.8, 0], [26, -0.6, 0, 0.3]], arm_l: [[0, -0.6, 0, -0.3], [6, -1.9, -0.6, -0.4], [10, -1.2, 0.6, 0], [14, -2.3, -0.5, -0.5], [17, -1, 0.8, 0], [26, -0.6, 0, -0.3]], twist: [[0, 0, 0, 0], [3, 0, -0.5, 0], [5, 0, 0.5, 0], [10, 0, -0.5, 0], [17, 0, 0, 0], [26, 0, 0, 0]], lean: [[0, 0.2, 0, 0], [14, 0, 0, 0], [17, 0.6, 0, 0], [26, 0.2, 0, 0]] };
// down low behind a cloak of dust, gone at 10
C.vanish = { n: 14, hits: [10], arm_r: [[0, -0.6, 0, 0.3], [8, -1.7, -0.9, 0], [14, -1.7, -0.9, 0]], arm_l: [[0, -0.6, 0, -0.3], [8, -1.7, 0.9, 0], [14, -1.7, 0.9, 0]], lean: [[0, 0.3, 0, 0], [8, 0.8, 0, 0], [14, 0.8, 0, 0]], drop: [[0, 0, 0, 0], [8, 4, 0, 0], [14, 4, 0, 0]] };
// both claws (8)
C.rake = { n: 20, hits: [8], arm_r: [[0, -0.9, 0, 0.3], [5, -2.6, 0.3, 0.5], [8, -1.1, -0.5, 0], [11, -0.6, -0.5, 0], [20, -0.9, 0, 0.3]], arm_l: [[0, -0.9, 0, -0.3], [5, -2.6, -0.3, -0.5], [8, -1.1, 0.5, 0], [11, -0.6, 0.5, 0], [20, -0.9, 0, -0.3]], lean: [[0, 0.3, 0, 0], [5, -0.1, 0, 0], [8, 0.6, 0, 0], [20, 0.3, 0, 0]] };
// arms back, the whole thing in the air
C.dive = { n: 10, loop: 1, hits: [], arm_r: [[0, -2.7, 0.2, 0.3]], arm_l: [[0, -2.7, -0.2, -0.3]], lean: [[0, 1.1, 0, 0]], head: [[0, -0.5, 0, 0]] };
// the catch-pole: pulled back, shoved (13)
C.shove = { n: 30, hits: [13], arm_r: [[0, -0.7, -0.3, 0], [8, -0.2, 0.2, 0.4], [10, -0.2, 0.2, 0.4], [13, -1.5, -0.2, 0], [18, -1.5, -0.2, 0], [30, -0.7, -0.3, 0]], arm_l: [[0, -0.9, 0.7, 0], [8, -0.8, 0.9, 0], [13, -1.5, 0.45, 0], [18, -1.5, 0.45, 0], [30, -0.9, 0.7, 0]], weapon: [[0, -0.35, 0, -0.5], [8, 0.2, 0, 0], [13, 1.5, 0, 0], [18, 1.5, 0, 0], [30, -0.35, 0, -0.5]], twist: [[0, 0, 0, 0], [8, 0, -0.5, 0], [13, 0, 0.4, 0], [30, 0, 0, 0]], lean: [[0, 0, 0, 0], [8, -0.2, 0, 0], [13, 0.45, 0, 0], [18, 0.4, 0, 0], [30, 0, 0, 0]] };
// right, left, both (7, 14, 24)
C.axes = { n: 36, hits: [7, 14, 24], arm_r: [[0, -0.5, 0, 0.2], [4, -2.7, 0.2, 0.2], [7, -0.9, -0.4, 0], [14, -0.4, 0, 0.3], [20, -2.9, 0, 0.3], [24, -0.9, -0.3, 0], [29, -0.8, -0.3, 0], [36, -0.5, 0, 0.2]], arm_l: [[0, -0.5, 0, -0.2], [7, -0.4, 0, -0.3], [11, -2.7, -0.2, -0.2], [14, -0.9, 0.4, 0], [20, -2.9, 0, -0.3], [24, -0.9, 0.3, 0], [29, -0.8, 0.3, 0], [36, -0.5, 0, -0.2]], twist: [[0, 0, 0, 0], [4, 0, -0.4, 0], [7, 0, 0.5, 0], [14, 0, -0.5, 0], [20, 0, 0, 0], [36, 0, 0, 0]], lean: [[0, 0, 0, 0], [7, 0.3, 0, 0], [20, -0.35, 0, 0], [24, 0.65, 0, 0], [29, 0.6, 0, 0], [36, 0, 0, 0]] };
// a whole turn with the glaive out (hits 8..20 as it passes: one a turn) : the game turns the body
C.spin = { n: 30, hits: [8, 14, 20], arm_r: [[0, -0.6, 0, 0.1], [6, -1.5, 0.9, 0], [23, -1.5, 0.9, 0], [30, -0.6, 0, 0.1]], weapon: [[0, -0.6, 0, 0], [6, 1.3, 0, 0], [23, 1.3, 0, 0], [30, -0.6, 0, 0]], arm_l: [[0, -0.3, 0, -0.1], [6, -0.4, 0, -1.3], [23, -0.4, 0, -1.3], [30, -0.3, 0, -0.1]], lean: [[0, 0, 0, 0], [6, 0.25, 0, 0], [23, 0.25, 0, 0], [30, 0, 0, 0]] };
// weapon up, knees bent, off the ground at 10
C.spring = { n: 14, hits: [10], arm_r: [[0, -0.6, 0, 0.1], [9, -2.8, 0, 0.2], [14, -2.9, 0, 0.2]], arm_l: [[0, -0.4, 0, -0.1], [9, 0.8, 0, -0.5], [14, 0.8, 0, -0.5]], lean: [[0, 0, 0, 0], [8, 0.5, 0, 0], [12, -0.2, 0, 0], [14, -0.2, 0, 0]], drop: [[0, 0, 0, 0], [8, 4, 0, 0], [11, 0, 0, 0]], weapon: [[0, -0.5, 0, 0], [9, -0.4, 0, 0], [14, -0.4, 0, 0]] };
// a Twin cut down but not finished: on one knee, leaning on the weapon
C.kneel = { n: 30, loop: 1, hits: [], arm_r: [[0, -1, 0.2, 0], [15, -1.05, 0.2, 0], [30, -1, 0.2, 0]], arm_l: [[0, -0.2, 0, -0.1]], weapon: [[0, 1.0, 0, 0]], weapon_l: [[0, 1.2, 0, 0]], leg_r: [[0, 0.9, 0, 0]], leg_l: [[0, -1.35, 0, 0]], head: [[0, 0.7, 0, 0], [15, 0.78, 0, 0], [30, 0.7, 0, 0]], lean: [[0, 0.45, 0, 0], [15, 0.5, 0, 0], [30, 0.45, 0, 0]], drop: [[0, 6, 0, 0]] };
// on its feet with a roar
C.cheer = { n: 30, hits: [10], arm_r: [[0, -0.5, 0, 0.2], [8, -2.9, 0, 0.4], [22, -2.9, 0, 0.4], [30, -0.5, 0, 0.2]], arm_l: [[0, -0.5, 0, -0.2], [8, -2.5, 0, -0.7], [22, -2.5, 0, -0.7], [30, -0.5, 0, -0.2]], head: [[0, 0, 0, 0], [8, -0.5, 0, 0], [22, -0.5, 0, 0], [30, 0, 0, 0]], lean: [[0, 0, 0, 0], [8, -0.2, 0, 0], [22, -0.2, 0, 0], [30, 0, 0, 0]], weapon: [[0, -0.5, 0, 0], [8, 0, 0, 0], [22, 0, 0, 0], [30, -0.5, 0, 0]] };
// the captors' net (12)
C.net = { n: 22, hits: [12], arm_l: [[0, -0.3, 0, -0.1], [8, -2.6, -0.4, -0.5], [12, -1.4, 0.2, 0], [16, -0.8, 0.5, 0], [22, -0.3, 0, -0.1]], twist: [[0, 0, 0, 0], [8, 0, 0.5, 0], [12, 0, -0.5, 0], [22, 0, 0, 0]] };
// the reins
C.drive = { n: 10, loop: 1, hits: [], arm_l: [[0, -1.2, 0.35, 0], [5, -1.3, 0.35, 0], [10, -1.2, 0.35, 0]], arm_r: [[0, -2, 0.3, 0.3]], weapon: [[0, -0.2, 0, 0]] };

const TR = k => !['n', 'loop', 'hits'].includes(k);
const sample = (keys, t) => { if (t <= keys[0][0]) return keys[0].slice(1); for (let i = 1; i < keys.length; i++) if (t < keys[i][0]) { const a = keys[i - 1], b = keys[i]; let u = (t - a[0]) / (b[0] - a[0]); u = u * u * (3 - 2 * u); return [1, 2, 3].map(k => a[k] + (b[k] - a[k]) * u); } return keys[keys.length - 1].slice(1); };
function write(file) {
	const f = v => +v.toFixed(3) + 'F', arr = (k, rows) => `"${k}", new float[] { ${rows.flat().map(f).join(', ')} }`;
	fs = require('fs'); fs.writeFileSync(file, `package com.projecthero.mod.space.mars.fighters;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v0.18.2 Mars: the humanoid gladiators' moves, as data both sides read: the server takes lengths and hit ticks, the client model the keys.
 * Generated by {@code scratchpad/mars_fighters/people_clips.js}: change them there. Keys are tick, x, y, z (radians).
 */
public final class FighterClips {
	/** @param tracks part name to keys (4 numbers each); limbs are absolute, other bones added to their rest */
	public record Clip(int id, String name, int length, boolean loop, int[] hits, Map<String, float[]> tracks) {
		public boolean hits(int tick) {
			for (int h : this.hits) {
				if (h == tick) {
					return true;
				}
			}
			return false;
		}
	}

	private static final Map<String, Clip> BY_NAME = new HashMap<>();
	private static final Clip[] BY_ID = new Clip[${Object.keys(C).length + 1}];
	/** How each fighter holds its weapon when nothing else is going on: fighter to part to x, y, z. */
	private static final Map<String, Map<String, float[]>> HOLDS = new HashMap<>();

	private FighterClips() {
	}

	public static Clip get(String name) {
		Clip c = BY_NAME.get(name);
		if (c == null) {
			throw new IllegalArgumentException("No fighter clip " + name);
		}
		return c;
	}

	/** Null for 0 (nothing playing) or an unknown id. */
	public static Clip byId(int id) {
		return id > 0 && id < BY_ID.length ? BY_ID[id] : null;
	}

	public static Map<String, float[]> hold(String fighter) {
		return HOLDS.getOrDefault(fighter, Map.of());
	}

	private static void clip(int id, String name, int length, boolean loop, int[] hits, Object... tracks) {
		Clip c = new Clip(id, name, length, loop, hits, map(tracks));
		BY_NAME.put(name, c);
		BY_ID[id] = c;
	}

	private static Map<String, float[]> map(Object... pairs) {
		Map<String, float[]> m = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2) {
			m.put((String) pairs[i], (float[]) pairs[i + 1]);
		}
		return m;
	}

	static {
${Object.entries(C).map(([k, c], i) => `\t\tclip(${i + 1}, "${k}", ${c.n}, ${!!c.loop}, new int[] { ${c.hits.join(', ')} },\n\t\t\t\t${Object.keys(c).filter(TR).map(q => arr(q, c[q])).join(',\n\t\t\t\t')});`).join('\n').replace(/\{  \}/g, '{}')}
${Object.entries(HOLD).map(([k, h]) => `\t\tHOLDS.put("${k}", map(${Object.entries(h).map(([p, v]) => arr(p, [v])).join(', ')}));`).join('\n')}
	}
}
`);
}
let fs;
module.exports = { C, HOLD, TR, sample, write };
