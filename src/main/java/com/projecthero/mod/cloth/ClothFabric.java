package com.projecthero.mod.cloth;

/**
 * v0.18.11: how one cape's cloth is cut and how it behaves (see {@code docs/CAPE_PHYSICS_REFERENCE.md}). Lengths are model blocks
 * (16 model pixels), speeds blocks a second. Every hero's settings sit together in the client's {@code render/CapeFabrics}.
 *
 * @param length    collar to hem
 * @param width     across the shoulders
 * @param flare     how much wider the hem is than the collar (0.2 = 20 %); the spare cloth falls into folds
 * @param gravity   its pull (heavier looking cloth: more)
 * @param drag      how hard wind square on to the cloth pushes it (what lifts it when he runs)
 * @param skin      how hard wind along the cloth drags it (what streams it straight out behind)
 * @param lift      how far off the back it floats at speed (0.07 = about 15 degrees)
 * @param flutter   ripples running down it, growing with speed
 * @param breeze    the idle breeze and breathing
 * @param bend      stiffness against folding (per second; thick cloth: more)
 * @param viscosity how quickly small wrinkles die down (per second)
 * @param damping   how quickly all motion dies down (per second)
 * @param inertia   how much of the wearer's stops, starts and jumps it feels (1 = all)
 */
public record ClothFabric(float length, float width, float flare, float gravity, float drag, float skin, float lift, float flutter,
		float breeze, float bend, float viscosity, float damping, float inertia) {

	/** A medium wool cape: the middle of the range, which every other cloth is described from. */
	public static final ClothFabric MEDIUM = new ClothFabric(1.25f, 0.86f, 0.24f, 15f, 0.30f, 0.055f, 0.09f, 2.4f, 1.0f, 14f, 9f, 0.9f, 0.85f);

	public ClothFabric cut(float length, float width, float flare) {
		return new ClothFabric(length, width, flare, gravity, drag, skin, lift, flutter, breeze, bend, viscosity, damping, inertia);
	}

	/** {@code gravity} and how it answers the wind: {@code drag}, {@code skin}, {@code lift}. */
	public ClothFabric weight(float gravity, float drag, float skin, float lift) {
		return new ClothFabric(length, width, flare, gravity, drag, skin, lift, flutter, breeze, bend, viscosity, damping, inertia);
	}

	/** How lively it is: {@code flutter} at speed, {@code breeze} standing. */
	public ClothFabric life(float flutter, float breeze) {
		return new ClothFabric(length, width, flare, gravity, drag, skin, lift, flutter, breeze, bend, viscosity, damping, inertia);
	}

	/** The hand of the cloth: {@code bend}, {@code viscosity}, {@code damping}, {@code inertia}. */
	public ClothFabric hand(float bend, float viscosity, float damping, float inertia) {
		return new ClothFabric(length, width, flare, gravity, drag, skin, lift, flutter, breeze, bend, viscosity, damping, inertia);
	}
}
