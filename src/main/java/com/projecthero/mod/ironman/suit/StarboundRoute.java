package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.server.HeroBorders;
import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * v0.18.11 (user: "the armour first flies to the most availible nether portal and then it flies from that nether portal all the way to you ...
 * works in space aswell"): the way of the Mk XIII from one dimension to another. In and out of the Nether it is a portal that stands there
 * already, with the one it leads to; everywhere else it is up out of one sky and down from the other, as players travel to space. Between the
 * Nether and anything but the Overworld it takes both. Looked for a bit every tick ({@link PortalScan}).
 */
public final class StarboundRoute {
	/** How far from the suit a portal may be. */
	public static final int REACH = 1024;

	/** One step: through the portal at {@code gate} (coming out at {@code exit}), or, with no gate, through the sky. */
	public record Leg(ResourceKey<Level> to, BlockPos gate, BlockPos exit) {
		public boolean portal() {
			return gate != null;
		}
	}

	public enum State { SEARCHING, FOUND, NONE }

	/** The places it can reach. The closed ones (temples, trials, minds, raids) belong to their events. */
	private static final Set<ResourceKey<Level>> OPEN = Set.of(Level.OVERWORLD, Level.NETHER, Level.END, SpaceDimensions.SPACE, SpaceDimensions.MOON,
			SpaceDimensions.MARS, SpaceDimensions.ICY_MOON, SpaceDimensions.VILTRUM);

	private final MinecraftServer server;
	private final ResourceKey<Level> from, to;
	private final Set<BlockPos> bad = new HashSet<>();
	private PortalScan gates, exits;
	private BlockPos gate;
	private State state = State.SEARCHING;
	private final List<Leg> legs = new ArrayList<>();

	/** {@code but}: portals that turned out to be no use. */
	public StarboundRoute(MinecraftServer server, ResourceKey<Level> from, BlockPos at, ResourceKey<Level> to, BlockPos owner, Collection<BlockPos> but) {
		this.server = server;
		this.from = from;
		this.to = to;
		bad.addAll(but);
		if (from != Level.NETHER && to != Level.NETHER) {
			legs.add(new Leg(to, null, null));
			state = State.FOUND;
			return;
		}
		ServerLevel side = server.getLevel(from == Level.NETHER ? Level.NETHER : Level.OVERWORLD);
		BlockPos near = at;
		if (from != Level.NETHER && from != Level.OVERWORLD) { // it comes down over the portal nearest to where its owner is under the Nether
			double s = DimensionType.getTeleportationScale(server.getLevel(Level.NETHER).dimensionType(), side.dimensionType());
			near = HeroBorders.clampInside(side, BlockPos.containing(owner.getX() * s, 64, owner.getZ() * s), 16);
		}
		gates = new PortalScan(side, near, REACH);
	}

	public static boolean open(ResourceKey<Level> dim) {
		return OPEN.contains(dim);
	}

	/** Every dimension it passes on the way, the last one included. */
	public static List<ResourceKey<Level>> through(ResourceKey<Level> from, ResourceKey<Level> to) {
		boolean nether = from == Level.NETHER || to == Level.NETHER;
		return nether && from != Level.OVERWORLD && to != Level.OVERWORLD ? List.of(Level.OVERWORLD, to) : List.of(to);
	}

	public static int crossings(ResourceKey<Level> from, ResourceKey<Level> to) {
		return through(from, to).size();
	}

	/** Is there a portal on the way? */
	public static boolean portal(ResourceKey<Level> from, ResourceKey<Level> to) {
		return from == Level.NETHER || to == Level.NETHER;
	}

	public State tick() {
		if (state != State.SEARCHING) {
			return state;
		}
		if (exits != null) {
			boolean all = exits.tick();
			BlockPos out = exits.nearest(Set.of());
			if (!all && (out == null || !sure(exits, out))) {
				return state;
			}
			if (out == null) {
				bad.add(gate); // it leads nowhere yet (going through would make a portal): the next one
			} else {
				done(gates.foot(gate), exits.foot(out));
				return state;
			}
			exits = null;
			gate = null;
		}
		boolean all = gates.tick();
		BlockPos next = gates.nearest(bad);
		if (next != null && (all || sure(gates, next))) {
			gate = next;
			boolean down = gatesIn() == Level.OVERWORLD;
			ServerLevel a = server.getLevel(gatesIn()), b = server.getLevel(down ? Level.NETHER : Level.OVERWORLD);
			double s = DimensionType.getTeleportationScale(a.dimensionType(), b.dimensionType());
			BlockPos at = b.getWorldBorder().clampToBounds(gate.getX() * s, gate.getY(), gate.getZ() * s);
			exits = new PortalScan(b, at, down ? 16 : 128); // (as far as the game itself looks)
		} else if (all) {
			state = State.NONE;
		}
		return state;
	}

	private ResourceKey<Level> gatesIn() {
		return from == Level.NETHER ? Level.NETHER : Level.OVERWORLD;
	}

	/** Nothing nearer can still turn up. */
	private static boolean sure(PortalScan scan, BlockPos p) {
		return scan.sure() * scan.sure() >= p.distSqr(scan.centre());
	}

	private void done(BlockPos in, BlockPos out) {
		if (from != Level.NETHER && from != Level.OVERWORLD) {
			legs.add(new Leg(Level.OVERWORLD, null, null));
		}
		legs.add(new Leg(from == Level.NETHER ? Level.OVERWORLD : Level.NETHER, in, out));
		if (from == Level.NETHER && to != Level.OVERWORLD) {
			legs.add(new Leg(to, null, null));
		}
		state = State.FOUND;
	}

	public List<Leg> legs() {
		return legs;
	}
}
