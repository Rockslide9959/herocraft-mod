package com.projecthero.mod.city.cars;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The kinds of cars in the City, and how each of them drives. */
public enum CarKind {
	SEDAN(4, 0.62, 0.016, 3.6f, 2.2),
	SPORTS(2, 0.95, 0.03, 4.2f, 2.2),
	PICKUP(2, 0.6, 0.015, 3.3f, 2.35),
	VAN(2, 0.52, 0.012, 3.0f, 2.35),
	TAXI(4, 0.66, 0.018, 3.7f, 2.2),
	POLICE(4, 0.82, 0.024, 4.0f, 2.2),
	AMBULANCE(2, 0.7, 0.018, 3.2f, 2.35),
	FIRE_ENGINE(2, 0.6, 0.012, 2.4f, 3.2);

	/** Body colours; taxis, police cars, ambulances and fire engines have their own. */
	public static final int[] PAINTS = {0xE8ECEF, 0x2B2E33, 0xB3222A, 0x1F4E9E, 0x2F7D46, 0xD98A1E, 0x8C939B, 0x6A3C8C, 0x1F9AA3, 0xC9B27C};

	private final int seats;
	/** Blocks a tick, and faster per tick. */
	final double top;
	final double pull;
	/** Degrees a tick at full lock. */
	final float turn;
	/** From the middle to the bumpers. */
	public final double half;

	CarKind(int seats, double top, double pull, float turn, double half) {
		this.seats = seats;
		this.top = top;
		this.pull = pull;
		this.turn = turn;
		this.half = half;
	}

	public boolean siren() {
		return ordinal() >= POLICE.ordinal();
	}

	/** A cab in front, a big box behind. */
	public boolean van() {
		return this == VAN || this == AMBULANCE || this == FIRE_ENGINE;
	}

	public int seats() {
		return seats;
	}

	public static CarKind of(int i) {
		return values()[Mth.clamp(i, 0, values().length - 1)];
	}

	/** What stands at a kerb: nothing with a siren. {@code roll} from 0 to 99. */
	public static CarKind street(int roll) {
		return roll < 36 ? SEDAN : roll < 50 ? SPORTS : roll < 68 ? PICKUP : roll < 84 ? VAN : TAXI;
	}

	/** The seat's place: right, up and forward of the car's middle (a rider's feet). The driver sits on the left. */
	public Vec3 seat(int i) {
		double front = this == SPORTS ? -0.28 : this == PICKUP ? 0.12 : this == FIRE_ENGINE ? 1.75 : van() ? 0.62 : 0.08;
		return new Vec3(i % 2 == 0 ? -0.45 : 0.45, this == SPORTS ? -0.35 : van() ? 0 : -0.24, i < 2 ? front : front - 1.0);
	}
}
