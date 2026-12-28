package com.projecthero.mod.incursion.latveria;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the one table of named places in Latveria. Everything that happens there asks it: the fights, the scenes, the laboratory, the
 * guard. There are two: the first Latveria's, written out here, and today's, which comes with the land from {@code latveria2.bin} (made by
 * {@code scratchpad/incursion/latveria2/places.js}). Coordinates are the land's (from its north-west corner, y the world's, where one's feet
 * are); a y of 0 means: on the ground there.
 *
 * <p>The scenes' numbers are those of the approved previews. {@code hallFrame}, {@code hillFrame} and {@code labFrame} say what to add to them.
 */
public record LatveriaPlaces(Vec3 road, Vec3 hill, Vec3 strike, Vec3 court, Vec3 emerald, Vec3 amethyst, Vec3 outside, Vec3 seat, Vec3 hall, Vec3 floor, Vec3 balcony, Vec3 town, Vec3 labDoor,
		Vec3 hallFrame, Vec3 hillFrame, Vec3 labFrame, AABB near, AABB courtBox, AABB hallBox, double gateV, double sitV, double reach, double roofLow, double roofHigh, List<Load> load) {
	/** A spot whose surroundings, {@code radius} chunks round, a scene needs. */
	public record Load(int u, int v, int radius) {
	}

	/** His seat in the third picture's numbers. */
	private static final Vec3 SEAT = new Vec3(120.5, 72.4, 89.14);

	/** The first Latveria: the castle's own coordinates, moved to the land's. */
	static LatveriaPlaces first() {
		Vec3 o = new Vec3(-LatveriaPlan.X0, LatveriaPlan.UP, -LatveriaPlan.Z0);
		return new LatveriaPlaces(ground(118.5, 474.5), ground(124.5, 251.5), ground(124.5, 244.2), o.add(120.5, 70, 166), o.add(113, 70, 146), o.add(127, 70, 146), o.add(120.5, 70, 150), o.add(SEAT), o.add(120.5, 70, 106.6),
				o.add(120.5, 70, 99.5), o.add(120.5, 70, 166), ground(124.5, 330.5), o.add(120.5, 24, 207.5), o, o, o.add(88, 10, 122), new AABB(60, 50, 56, 180, 320, 285).move(o), new AABB(80, 64, 100, 160, 320, 182).move(o),
				new AABB(104, 66, 82, 137, 110, 134.5).move(o), 182 + o.z, 126 + o.z, 52, 100 + o.y, 130 + o.y, List.of(new Load(404, 456, 11)));
	}

	private static Vec3 ground(double x, double z) {
		return new Vec3(x - LatveriaPlan.X0, 0, z - LatveriaPlan.Z0);
	}

	/** From the file: names and three numbers each. */
	static LatveriaPlaces read(Map<String, Vec3> of) {
		Map<String, Vec3> m = new HashMap<>(of);
		java.util.function.Function<String, Vec3> p = k -> {
			Vec3 v = m.get(k);
			if (v == null) {
				throw new IllegalStateException("Latveria's file has no place " + k);
			}
			return v;
		};
		java.util.function.Function<String, Load> l = k -> new Load((int) p.apply(k).x, (int) p.apply(k).z, (int) p.apply(k).y);
		return new LatveriaPlaces(p.apply("road"), p.apply("hill"), p.apply("strike"), p.apply("court"), p.apply("emerald"), p.apply("amethyst"), p.apply("outside"), p.apply("hallframe").add(SEAT), p.apply("hall"), p.apply("floor"),
				p.apply("balcony"), p.apply("town"), p.apply("labdoor"), p.apply("hallframe"), p.apply("hillframe"), p.apply("labframe"), new AABB(p.apply("near0"), p.apply("near1")), new AABB(p.apply("court0"), p.apply("court1")),
				new AABB(p.apply("hall0"), p.apply("hall1")), p.apply("court1").z, p.apply("sit").z, p.apply("reach").x, p.apply("roof").y, p.apply("roof").z, List.of(l.apply("load0"), l.apply("load1"), l.apply("load2")));
	}

	/** Every place somebody has to be able to stand at (tests). */
	public Map<String, Vec3> stands() {
		return Map.ofEntries(Map.entry("road", road), Map.entry("hill", hill), Map.entry("strike", strike), Map.entry("court", court), Map.entry("emerald", emerald), Map.entry("amethyst", amethyst), Map.entry("outside", outside),
				Map.entry("hall", hall), Map.entry("floor", floor), Map.entry("balcony", balcony), Map.entry("town", town), Map.entry("labdoor", labDoor));
	}
}
