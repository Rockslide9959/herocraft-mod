package com.projecthero.mod.city.metro;

import net.minecraft.util.Mth;

/**
 * Where a train is at a tick of its round trip: there and back along all the stops, waiting at each. The server and the clients
 * work it out the same way, so a train runs smoothly without its position being sent.
 */
public final class MetroSchedule {
	/** Ticks a train waits at a platform, and how long after arriving its doors begin to open / before leaving are shut. */
	public static final int WAIT = 180;
	public static final int OPENING = 12;
	public static final int SHUT = 14;
	private static final int SLIDE = 12;
	/** Blocks per tick at full speed, and per tick faster while it pulls away. */
	private static final double FAST = 1.0;
	private static final double PULL = 0.02;

	/**
	 * @param stop the stop it stands at, or left last
	 * @param next the stop it goes to next (or is going to)
	 * @param tick ticks since it arrived, or left
	 * @param left ticks until it leaves, or arrives
	 * @param along where its middle is along the line
	 * @param speed signed, blocks per tick
	 */
	public record At(boolean docked, int stop, int next, double tick, double left, double along, double speed) {
		/** 0 shut to 1 open. */
		public float doors() {
			return !docked ? 0 : (float) Mth.clamp(Math.min((tick - OPENING) / SLIDE, (left - SHUT) / SLIDE), 0, 1);
		}
	}

	private final int[] stops;
	private final int[] order;
	private final double[] begins;
	private final int cycle;

	public MetroSchedule(int[] stops) {
		this.stops = stops;
		int n = stops.length;
		order = new int[Math.max(1, 2 * n - 2)];
		for (int i = 0; i < order.length; i++) {
			order[i] = i < n ? i : 2 * n - 2 - i;
		}
		begins = new double[order.length + 1];
		for (int i = 0; i < order.length; i++) {
			begins[i + 1] = begins[i] + WAIT + (order.length == 1 ? 0 : ride(length(i)));
		}
		cycle = (int) begins[order.length];
	}

	private double length(int leg) {
		return Math.abs(stops[order[(leg + 1) % order.length]] - stops[order[leg]]);
	}

	/** Whole ticks to ride this far. */
	static int ride(double d) {
		double v = top(d);
		return (int) Math.ceil(d / v + v / PULL);
	}

	private static double top(double d) {
		return Math.min(FAST, Math.sqrt(d * PULL));
	}

	/** Ticks for the whole round. */
	public int cycle() {
		return cycle;
	}

	/** Which stop comes how manieth on the round. */
	public int[] order() {
		return order.clone();
	}

	public At at(double time) {
		double t = Mth.positiveModulo(time, cycle);
		int leg = 0;
		while (leg < order.length - 1 && t >= begins[leg + 1]) {
			leg++;
		}
		t -= begins[leg];
		int from = order[leg];
		int to = order[(leg + 1) % order.length];
		if (t < WAIT) {
			return new At(true, from, to, t, WAIT - t, stops[from], 0);
		}
		t -= WAIT;
		double d = length(leg);
		int whole = ride(d);
		double v = top(d);
		double ramp = v / PULL;
		double exact = d / v + ramp;
		double q = t * exact / whole; // (stretched a little, so that it takes whole ticks)
		double gone;
		double speed;
		if (q < ramp) {
			gone = PULL * q * q / 2;
			speed = PULL * q;
		} else if (q < exact - ramp) {
			gone = v * ramp / 2 + v * (q - ramp);
			speed = v;
		} else {
			double r = Math.max(0, exact - q);
			gone = d - PULL * r * r / 2;
			speed = PULL * r;
		}
		int way = stops[to] > stops[from] ? 1 : -1;
		return new At(false, from, to, t, whole - t, stops[from] + way * gone, way * speed);
	}

	/** Ticks until a train that is at {@code time} next arrives at a stop; 0 while it stands there with time to board. */
	public int until(double time, int stop) {
		double t = Mth.positiveModulo(time, cycle);
		double best = Double.MAX_VALUE;
		for (int i = 0; i < order.length; i++) {
			if (order[i] == stop) {
				if (t >= begins[i] && t < begins[i] + WAIT - SHUT) {
					return 0;
				}
				best = Math.min(best, Mth.positiveModulo(begins[i] - t, cycle));
			}
		}
		return (int) Math.ceil(best);
	}

	/** Where the train goes after it was at {@code stop} the next time. */
	public int after(double time, int stop) {
		return at(time + until(time, stop) + 1).next();
	}

	/** The last stop in the direction it leaves {@code stop} in. */
	public int end(int stop, int next) {
		return next > stop ? stops.length - 1 : 0;
	}
}
