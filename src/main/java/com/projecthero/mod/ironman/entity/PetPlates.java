package com.projecthero.mod.ironman.entity;

import java.util.List;

import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;

import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 a suit rebuilding itself as dog armour: which part goes over when, and where on the standing suit it comes from. Shared, so the
 * plates the client draws and the clamps the server sounds are the same clock. Boots first, helmet and faceplate last.
 */
public final class PetPlates {
	/** {@code name} as in the client's plate table, {@code limb}: 0..3 front right, front left, hind right, hind left; shoulders 0 / 1; else 0. */
	public record Part(String name, int limb, int start, double right, double up, double forward) {
		public int lands() {
			return start + FLIGHT;
		}
	}

	/** A part's way over. */
	public static final int FLIGHT = 11;
	private static final int STEP = 3;

	public static final List<Part> PARTS = List.of(
			part("BOOT", 0, 0, 0.32, 0.72, 0.0), part("BOOT", 1, 1, -0.32, 0.72, 0.0), part("BOOT", 2, 2, 0.12, 0.1, 0.0), part("BOOT", 3, 3, -0.12, 0.1, 0.0),
			part("GUARD", 0, 4, 0.34, 1.1, 0.0), part("GUARD", 1, 5, -0.34, 1.1, 0.0), part("GUARD", 2, 6, 0.12, 0.5, 0.0), part("GUARD", 3, 7, -0.12, 0.5, 0.0),
			part("TAIL", 0, 8, 0.0, 0.8, -0.12), part("BACK_3", 0, 9, 0.0, 0.85, -0.12), part("BACK_2", 0, 10, 0.0, 1.0, -0.12),
			part("FLANK_R", 0, 11, 0.2, 0.95, 0.0), part("FLANK_L", 0, 12, -0.2, 0.95, 0.0), part("CHEST", 0, 13, 0.0, 1.2, 0.15),
			part("BACK_1", 0, 14, 0.0, 1.25, -0.12), part("SHOULDER_R", 0, 15, 0.36, 1.35, 0.0), part("SHOULDER_L", 0, 16, -0.36, 1.35, 0.0),
			part("EMITTER", 0, 17, 0.3, 1.4, 0.0), part("EMITTER", 1, 18, -0.3, 1.4, 0.0), part("COLLAR", 0, 19, 0.0, 1.4, 0.0),
			part("HELMET", 0, 21, 0.0, 1.65, 0.0), part("FACE", 0, 24, 0.0, 1.65, 0.24));
	/** Everything is on. */
	public static final int ON_TICKS = 24 * STEP + FLIGHT + 1;
	/** Coming off goes twice as fast. */
	public static final int OFF_TICKS = ON_TICKS / 2 + 1;

	/** The shoulder emitters lie folded on the back: up this many ticks after a target is seen, down again after this many without one. */
	public static final int UNFOLD = 8, FOLD_AFTER = 40;

	private PetPlates() {
	}

	private static Part part(String name, int limb, int slot, double right, double up, double forward) {
		return new Part(name, limb, slot * STEP, right, up, forward);
	}

	/** v0.18.11: which of a flying suit's twelve parts ({@code LentParts}) a dog's plate folds out of. */
	public static MicroRepeaterSchedule.Part from(Part p) {
		boolean right = p.limb() % 2 == 0;
		return switch (p.name()) {
			case "BOOT" -> p.limb() < 2 ? right ? MicroRepeaterSchedule.Part.RIGHT_GAUNTLET : MicroRepeaterSchedule.Part.LEFT_GAUNTLET
					: right ? MicroRepeaterSchedule.Part.RIGHT_BOOT : MicroRepeaterSchedule.Part.LEFT_BOOT;
			case "GUARD" -> p.limb() < 2 ? right ? MicroRepeaterSchedule.Part.RIGHT_SHOULDER : MicroRepeaterSchedule.Part.LEFT_SHOULDER
					: right ? MicroRepeaterSchedule.Part.RIGHT_HIP : MicroRepeaterSchedule.Part.LEFT_HIP;
			case "EMITTER" -> right ? MicroRepeaterSchedule.Part.RIGHT_SHOULDER : MicroRepeaterSchedule.Part.LEFT_SHOULDER;
			case "SHOULDER_R" -> MicroRepeaterSchedule.Part.RIGHT_SHOULDER;
			case "SHOULDER_L" -> MicroRepeaterSchedule.Part.LEFT_SHOULDER;
			case "CHEST", "FLANK_R", "FLANK_L" -> MicroRepeaterSchedule.Part.CHEST;
			case "HELMET", "COLLAR" -> MicroRepeaterSchedule.Part.HELMET;
			case "FACE" -> MicroRepeaterSchedule.Part.FACEPLATE;
			default -> MicroRepeaterSchedule.Part.BACK;
		};
	}

	/** Where such a part goes on a standing dog facing {@code yaw} (from its feet). */
	public static Vec3 spot(MicroRepeaterSchedule.Part p, float yaw, float scale) {
		double[] at = switch (p) { // right, up, forward
			case RIGHT_GAUNTLET -> new double[] { 0.12, 0.12, 0.25 };
			case LEFT_GAUNTLET -> new double[] { -0.12, 0.12, 0.25 };
			case RIGHT_BOOT -> new double[] { 0.12, 0.12, -0.42 };
			case LEFT_BOOT -> new double[] { -0.12, 0.12, -0.42 };
			case RIGHT_SHOULDER -> new double[] { 0.24, 0.65, 0.2 };
			case LEFT_SHOULDER -> new double[] { -0.24, 0.65, 0.2 };
			case RIGHT_HIP -> new double[] { 0.16, 0.4, -0.4 };
			case LEFT_HIP -> new double[] { -0.16, 0.4, -0.4 };
			case CHEST -> new double[] { 0, 0.5, 0.4 };
			case BACK -> new double[] { 0, 0.85, -0.1 };
			case HELMET -> new double[] { 0, 0.88, 0.45 };
			case FACEPLATE -> new double[] { 0, 0.7, 0.72 };
		};
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw), right = new Vec3(-fwd.z, 0, fwd.x);
		return right.scale(at[0]).add(0, at[1], 0).add(fwd.scale(at[2])).scale(scale);
	}

	/** 0 = still on the suit, 1 = on the dog; {@code age} ticks into putting it on (or, {@code off}, taking it off, last part first). */
	public static float on(Part p, float age, boolean off) {
		float t = off ? ON_TICKS - age * 2f : age;
		return Math.max(0f, Math.min(1f, (t - p.start()) / FLIGHT));
	}
}
