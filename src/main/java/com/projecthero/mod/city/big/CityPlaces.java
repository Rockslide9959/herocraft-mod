package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.projecthero.mod.city.CityBlocks;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

/**
 * City v2 part 3: where people can live, work and go in a big City, read from the plan alone (no chunk needs to be
 * loaded). Worked out once on a worker thread, like {@link StreetNet}; {@link #of} answers null until it is done.
 */
public final class CityPlaces {
	/** Somewhere to stand, {@code lot} being the building's place in {@link CityPlan#lots()}. */
	public record Spot(int lot, BlockPos pos) {
	}

	public record Home(int lot, BlockPos bed, BlockPos stand) {
	}

	public record Job(int lot, BlockPos site, BlockPos stand, VillagerProfession profession) {
	}

	/** What people go out for. */
	public enum Outing {
		LUNCH, SHOP, PARK, SCHOOL, STATION,
		/** Up and down the avenues in the middle of the City. Its spots belong to no building: {@code lot} is a stretch of pavement, -2 and below. */
		AVENUE,
		/** Down in the metro, when the sirens go (part 7). */
		SHELTER
	}

	public final StreetNet net;
	/** Beds in houses and flats, building by building. */
	public final List<Home> homes = new ArrayList<>();
	/** Workplaces in the order they are filled: police, builders, hospital and so on first, then a bit of everything. */
	public final List<Job> jobs = new ArrayList<>();
	/** The same by the workplace's own block. */
	final Map<BlockPos, Job> bySite = new HashMap<>();
	public final Map<Outing, List<Spot>> outings = new EnumMap<>(Outing.class);
	/** The middle of the market and of downtown: where people like to go in their free time. */
	public final List<BlockPos> busy = new ArrayList<>();
	/** The City's bell (where a villager's brain wants to meet the others), or null. */
	public final BlockPos bell;

	/** The way out of a building from a spot in it. {@code door}: which of {@link StreetNet#doors}. */
	record Exit(int door, List<BlockPos> way) {
	}

	private final Map<BlockPos, Exit> exits = new HashMap<>();
	private final Map<Model, Indoors> indoors = new java.util.IdentityHashMap<>();

	/** The points from a home, workplace or shop to its front door, or nothing if that isn't known. */
	public List<BlockPos> wayOut(BlockPos spot) {
		Exit e = exits.get(spot);
		return e == null ? List.of() : e.way;
	}

	/** How somebody gets from this home, workplace or shop to the street, or null if that isn't known. */
	Exit exit(BlockPos spot) {
		return exits.get(spot);
	}

	private static final Map<Block, VillagerProfession> TRADES = new HashMap<>();

	public static CityPlaces of(CityPlan plan) {
		CompletableFuture<CityPlaces> f = plan.places;
		if (f == null) {
			synchronized (plan) {
				f = plan.places;
				if (f == null) {
					plan.places = f = CompletableFuture.supplyAsync(() -> now(plan), Util.backgroundExecutor());
				}
			}
		}
		return f.getNow(null);
	}

	/** Worked out here and now (tests). */
	public static CityPlaces now(CityPlan plan) {
		return new CityPlaces(plan);
	}

	private CityPlaces(CityPlan plan) {
		this.net = StreetNet.now(plan);
		for (Outing o : Outing.values()) {
			outings.put(o, new ArrayList<>());
		}
		List<Job> found = new ArrayList<>();
		BlockPos ring = null;
		for (int i = 0; i < plan.lots.size(); i++) {
			Lot l = plan.lots.get(i);
			Model m = Models.of(l);
			Indoors in = indoors.computeIfAbsent(m, Indoors::new);
			boolean living = livesHere(l.type());
			for (int y = Math.max(m.lowest(), -4); y <= m.highest(); y++) {
				for (int z = 0; z < m.d; z++) {
					for (int x = 0; x < m.w; x++) {
						BlockState s = m.at(x, y, z, 0);
						if (s == null || s.isAir()) {
							continue;
						}
						if (s.getBlock() instanceof BedBlock) {
							if (living && s.getValue(BedBlock.PART) == BedPart.HEAD) {
								BlockPos stand = beside(plan, l, m, in, x, y, z);
								if (stand != null) {
									homes.add(new Home(i, world(plan, l, x, y, z), stand));
								}
							}
							continue;
						}
						if (s.getBlock() instanceof BellBlock && ring == null) {
							ring = world(plan, l, x, y, z);
						}
						VillagerProfession p = trade(s);
						BlockPos stand = p == null ? null : beside(plan, l, m, in, x, y, z);
						if (stand == null && p != null && (p == CityBlocks.CITY_COP || p == CityBlocks.REPAIR_WORKER)) {
							stand = beside(plan, l, m, null, x, y, z); // the City needs these, whatever the way in
						}
						if (stand != null) {
							found.add(new Job(i, world(plan, l, x, y, z), stand, p));
						}
					}
				}
			}
			outing(plan, i, l, m, in);
		}
		this.bell = ring;
		for (int d = 0; d < plan.type.length; d++) {
			if (plan.type[d] == District.MARKET || plan.type[d] == District.DOWNTOWN) {
				int[] q = plan.crossing(d);
				busy.add(new BlockPos(plan.cx + q[0], plan.level[d], plan.cz + q[1]));
				promenade(plan, q);
			}
		}
		busy.sort(java.util.Comparator.comparingDouble(b -> Math.hypot(b.getX() - plan.cx, b.getZ() - plan.cz))); // the middle of the City first
		fillOrder(plan, found);
		cityTrades(plan);
		indoors.clear();
	}

	private static boolean livesHere(String t) {
		return switch (t) {
			case "house", "rowhouse", "oldhouse", "villa", "midrise", "skyscraper", "shop", "farmhouse", "old/apartment_tower", "old/brownstone_walkup" -> true;
			default -> false;
		};
	}

	/** The profession a block is the workplace of, or null. */
	static VillagerProfession trade(BlockState s) {
		synchronized (TRADES) {
			if (TRADES.containsKey(s.getBlock())) {
				return TRADES.get(s.getBlock());
			}
			VillagerProfession found = null;
			var poi = PoiTypes.forState(s).orElse(null);
			if (poi != null) {
				for (VillagerProfession p : BuiltInRegistries.VILLAGER_PROFESSION) {
					if (p != VillagerProfession.NONE && p != VillagerProfession.NITWIT && p.heldJobSite().test(poi)) {
						found = p;
						break;
					}
				}
			}
			TRADES.put(s.getBlock(), found);
			return found;
		}
	}

	static BlockPos world(CityPlan plan, Lot l, int x, int y, int z) {
		return new BlockPos(plan.cx + l.toU(x, z), l.level() + y, plan.cz + l.toV(x, z));
	}

	// ---------------------------------------------------------------- room to stand

	private static boolean free(Model m, int x, int y, int z) {
		if (x < 0 || z < 0 || x >= m.w || z >= m.d) {
			return false;
		}
		BlockState s = m.at(x, y, z, 0);
		return s == null ? y > 0 : s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y) < 0.1;
	}

	static boolean canStand(Model m, int x, int y, int z) {
		if (!free(m, x, y, z) || !free(m, x, y + 1, z)) {
			return false;
		}
		BlockState under = m.at(x, y - 1, z, 0);
		return under == null ? y == 1 : under.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
	}

	/** Where somebody using the block at this cell stands: next to it, on the same floor. */
	private BlockPos beside(CityPlan plan, Lot l, Model m, Indoors in, int x, int y, int z) {
		for (int dy = 0; dy >= -1; dy--) {
			for (int r = 1; r <= 2; r++) {
				for (int dz = -r; dz <= r; dz++) {
					for (int dx = -r; dx <= r; dx++) {
						if (Math.abs(dx) + Math.abs(dz) == r && canStand(m, x + dx, y + dy, z + dz)
								&& (in == null || in.reached(x + dx, y + dy, z + dz))) {
							return in == null ? world(plan, l, x + dx, y + dy, z + dz) : spot(plan, l, in, x + dx, y + dy, z + dz);
						}
					}
				}
			}
		}
		return null;
	}

	/** A spot somebody goes to, and the way out from it. */
	private BlockPos spot(CityPlan plan, Lot l, Indoors in, int x, int y, int z) {
		BlockPos at = world(plan, l, x, y, z);
		exits.computeIfAbsent(at, k -> new Exit(in.doorOf(x, y, z), in.out(x, y, z).stream().map(c -> world(plan, l, c[0], c[1], c[2])).toList()));
		return at;
	}

	/** Up to {@code most} spots on the ground floor (or lawn) of a lot, spread over it. */
	private List<BlockPos> standing(CityPlan plan, Lot l, Model m, Indoors in, int most) {
		List<int[]> all = new ArrayList<>();
		for (int z = 1; z < m.d - 1; z++) {
			for (int x = 1; x < m.w - 1; x++) {
				if (canStand(m, x, 1, z) && canStand(m, x + 1, 1, z) && canStand(m, x, 1, z + 1) && in.reached(x, 1, z)) {
					all.add(new int[] {x, z});
				}
			}
		}
		List<BlockPos> out = new ArrayList<>();
		int n = Math.min(most, all.size());
		for (int k = 0; k < n; k++) {
			int[] c = all.get((int) ((k + 0.5) * all.size() / n));
			out.add(spot(plan, l, in, c[0], 1, c[1]));
		}
		return out;
	}

	private void outing(CityPlan plan, int lot, Lot l, Model m, Indoors in) {
		String t = l.type();
		Outing o = null;
		Outing also = null;
		int most = 6;
		switch (t) {
			case "diner" -> o = Outing.LUNCH;
			case "stalls", "old/market_square" -> {
				o = Outing.SHOP;
				also = Outing.LUNCH;
				most = 24;
			}
			case "supermarket" -> {
				o = Outing.SHOP;
				most = 10;
			}
			case "shop" -> {
				o = Outing.SHOP;
				most = 2;
			}
			case "plaza" -> {
				o = Outing.PARK;
				also = Outing.LUNCH;
				most = 8;
			}
			case "park_pond", "park_sports", "park_gardens", "park_stage" -> {
				o = Outing.PARK;
				most = 30;
			}
			case "playground", "garden", "library", "museum", "gym" -> o = Outing.PARK;
			case "school" -> {
				o = Outing.SCHOOL;
				most = 16;
			}
			case "metro_station" -> shelter(plan, lot, l, m, in);
			case "old/train_station" -> {
				o = Outing.STATION;
				most = 8;
			}
			default -> {
			}
		}
		if (o == null) {
			return;
		}
		for (BlockPos p : standing(plan, l, m, in, most)) {
			outings.get(o).add(new Spot(lot, p));
			if (also != null) {
				outings.get(also).add(new Spot(lot, p));
			}
		}
	}

	/** The stairs down into a metro station, the street first. */
	record Stairs(int lot, List<BlockPos> steps) {
	}

	private final List<Stairs> stairs = new ArrayList<>();

	/** Down in the corridor of a metro station, by way of its stairs. */
	private void shelter(CityPlan plan, int lot, Lot l, Model m, Indoors in) {
		Underground.WayDown w = Underground.wayDown(plan, l);
		if (w == null) {
			return;
		}
		BlockPos top = w.steps().get(0);
		int door = 0;
		double least = Double.MAX_VALUE;
		for (int z = 0; z < m.d; z++) {
			for (int x = 0; x < m.w; x++) {
				double far = world(plan, l, x, 1, z).distSqr(top);
				if (far < least && in.reached(x, 1, z)) {
					least = far;
					door = in.doorOf(x, 1, z);
				}
			}
		}
		stairs.add(new Stairs(lot, w.steps()));
		exits.put(top, new Exit(door, List.of()));
		for (BlockPos p : w.spots()) {
			exits.put(p, new Exit(door, w.steps().reversed()));
			outings.get(Outing.SHELTER).add(new Spot(lot, p));
		}
	}

	/** All landings of all stations (for tests). */
	public List<BlockPos> allSteps() {
		return stairs.stream().flatMap(s -> s.steps().stream()).toList();
	}

	/** The stairs somebody at {@code at} is on or below, or null. */
	Stairs stairsAbove(BlockPos at) {
		for (Stairs s : stairs) {
			BlockPos top = s.steps().get(0);
			BlockPos end = s.steps().get(s.steps().size() - 1);
			if (at.getY() < top.getY() - 1 && at.getY() > end.getY() - 3 && Math.hypot(at.getX() - end.getX(), at.getZ() - end.getZ()) < 60) {
				return s;
			}
		}
		return null;
	}

	/** How far from a busy crossing people stroll, in stretches this long. */
	private static final int STRETCH = 36;

	/** Both pavements of the four avenues that meet at a crossing. */
	private void promenade(CityPlan plan, int[] q) {
		List<Spot> all = outings.get(Outing.AVENUE);
		int stretch = all.isEmpty() ? -2 : all.get(all.size() - 1).lot() - 1;
		for (int arm = 0; arm < 4; arm++) {
			int du = new int[] {1, 0, -1, 0}[arm];
			int dv = new int[] {0, 1, 0, -1}[arm];
			for (int far = 0; far < 2; far++) {
				for (int side = -1; side <= 1; side += 2) {
					for (int k = 0; k < STRETCH; k += 3) {
						int on = 9 + far * STRETCH + k;
						int off = side * (6 + k / 3 % 2);
						int u = q[0] + du * on - dv * off;
						int v = q[1] + dv * on + du * off;
						if (plan.surfaceAt(u, v) == CityPlan.PAVEMENT && !plan.water(u, v)) {
							all.add(new Spot(stretch, new BlockPos(plan.cx + u, (int) Math.floor(plan.groundAt(u, v) + 0.26) + 1, plan.cz + v)));
						}
					}
					stretch--;
				}
			}
		}
	}

	// ---------------------------------------------------------------- who is needed first

	private static boolean serves(Job j, CityPlan plan) {
		String t = plan.lots.get(j.lot).type();
		return j.profession == CityBlocks.CITY_COP || j.profession == CityBlocks.REPAIR_WORKER
				|| t.contains("hospital") && j.profession == VillagerProfession.CLERIC
				|| t.contains("fire_station") && j.profession == VillagerProfession.LEATHERWORKER
				|| t.contains("bulletin") && j.profession == VillagerProfession.LIBRARIAN;
	}

	/** 0 in the middle of the City to 3 at its edge: that much rather do people live and work in the middle, where the streets should be full. */
	static double quiet(CityPlan plan, BlockPos p) {
		return 3.0 * Math.max(Math.abs(p.getX() - plan.cx), Math.abs(p.getZ() - plan.cz)) / plan.half;
	}

	/** Part 5: the mayor, bankers, chefs... instead of the vanilla trade, by the building. The order stays, but for the mayor, who comes first. */
	private void cityTrades(CityPlan plan) {
		Map<String, Integer> nth = new HashMap<>();
		Job mayor = null;
		for (int i = 0; i < jobs.size(); i++) {
			Job j = jobs.get(i);
			String t = plan.lots.get(j.lot).type();
			int n = nth.merge(j.lot + " " + j.profession, 1, Integer::sum) - 1;
			boolean first = mayor == null && t.equals("city_hall") && j.profession != CityBlocks.CITY_COP && j.profession != CityBlocks.REPAIR_WORKER;
			Job now = new Job(j.lot, j.site, j.stand, first ? com.projecthero.mod.city.jobs.CityProfessions.MAYOR : com.projecthero.mod.city.jobs.CityProfessions.at(t, j.profession, n));
			jobs.set(i, now);
			bySite.put(now.site, now);
			mayor = first ? now : mayor;
		}
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.JEWELLER, 3, "shop", "supermarket", "midrise", "skyscraper");
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.PARAMEDIC, 4, "midrise", "skyscraper", "oldhouse", "shop");
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.COURIER, 4, "shop", "midrise", "skyscraper");
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.TAILOR, 3, "shop", "oldhouse", "midrise");
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.BANKER, 3, "skyscraper", "midrise");
		atLeast(plan, com.projecthero.mod.city.jobs.CityProfessions.REPORTER, 3, "skyscraper", "midrise");
		if (mayor != null) {
			jobs.remove(mayor);
			jobs.add(0, mayor);
		}
	}

	/** Some trades have few buildings of their own: then shops and offices with one librarian, mapmaker, fisherman or farmer too many have them. */
	private void atLeast(CityPlan plan, VillagerProfession wanted, int most, String... where) {
		List<Job> early = jobs.subList(0, Math.min(jobs.size(), 260)); // (those filled in a City of the usual size)
		int have = (int) early.stream().filter(j -> j.profession == wanted).count();
		for (String type : where) {
			for (int i = 0; i < early.size() && have < most; i++) {
				Job j = early.get(i);
				boolean common = j.profession == VillagerProfession.CARTOGRAPHER || j.profession == VillagerProfession.LIBRARIAN || j.profession == VillagerProfession.FISHERMAN || j.profession == VillagerProfession.FARMER;
				if (common && plan.lots.get(j.lot).type().equals(type)) {
					Job now = new Job(j.lot, j.site, j.stand, wanted);
					early.set(i, now);
					bySite.put(now.site, now);
					have++;
				}
			}
		}
	}

	private void fillOrder(CityPlan plan, List<Job> found) {
		List<Job> rest = new ArrayList<>();
		Map<Integer, Integer> newsroom = new HashMap<>();
		for (Job j : found) {
			boolean first = serves(j, plan) && (j.profession != VillagerProfession.LIBRARIAN || newsroom.merge(j.lot, 1, Integer::sum) <= 2);
			(first ? jobs : rest).add(j);
		}
		// then always the trade there is least of so far, in the building with the fewest people working in it
		Map<VillagerProfession, List<Job>> by = new java.util.LinkedHashMap<>();
		rest.forEach(j -> by.computeIfAbsent(j.profession, k -> new ArrayList<>()).add(j));
		Map<Integer, Integer> staff = new HashMap<>();
		int wanted = Math.min(rest.size(), 600);
		List<List<Job>> trades = new ArrayList<>(by.values());
		for (int k = 0; k < wanted;) {
			for (List<Job> t : trades) {
				Job best = null;
				for (Job j : t) {
					if (best == null || staff.getOrDefault(j.lot, 0) + quiet(plan, j.stand) < staff.getOrDefault(best.lot, 0) + quiet(plan, best.stand)) {
						best = j;
					}
				}
				if (best != null) {
					t.remove(best);
					staff.merge(best.lot, 1, Integer::sum);
					jobs.add(best);
					k++;
				}
			}
		}
	}
}
