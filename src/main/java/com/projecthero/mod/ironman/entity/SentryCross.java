package com.projecthero.mod.ironman.entity;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.StarboundRoute;
import com.projecthero.mod.server.HeroBorders;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the armour first flies to the most availible nether portal and then it flies from that nether portal all the way to you"):
 * the Mk XIII on its way through dimensions to its owner, leg by leg ({@link StarboundRoute}). To a portal it finds its way like any trip; it
 * waits in it until the land on the other side is there, and only then goes through. Through the sky it climbs out of sight and comes down out
 * of the other one. In its owner's dimension the ordinary call takes over. Whatever breaks the trip off, it comes down and stands
 * ({@code IronManSentryEntity.settleDown}). Making a portal or breaking a block is never part of it.
 */
final class SentryCross {
	/** How long it hangs in the portal, and how long the other side may take to load. */
	private static final int IN_PORTAL = 24, LOAD = 400;
	private static final int CLIMB = 100;
	private static final int TRIES = 3;

	private enum Stage { GO, THROUGH, LOOK }

	private final IronManSentryEntity suit;
	private final ResourceKey<Level> goal;
	private final Deque<StarboundRoute.Leg> legs;
	private final Set<BlockPos> bad = new HashSet<>();
	private StarboundRoute look;
	private Stage stage = Stage.GO;
	private int ticks, stuck;
	private double climbed, speed;
	private Vec3 landing;

	SentryCross(IronManSentryEntity suit, ResourceKey<Level> goal, Collection<StarboundRoute.Leg> legs) {
		this.suit = suit;
		this.goal = goal;
		this.legs = new ArrayDeque<>(legs);
	}

	private void to(Stage s) {
		stage = s;
		ticks = 0;
	}

	void tick(ServerLevel level) {
		ServerPlayer p = StarboundCall.owner(level.getServer(), suit.ownerId());
		if (p == null || !p.isAlive() || p.isSpectator()) {
			suit.breakOff(null);
			return;
		}
		if (p.level() == level) { // the last leg is behind it, or they came to meet it
			suit.comeDown(p);
			return;
		}
		if (p.level().dimension() != goal) {
			suit.breakOff("moved");
			return;
		}
		if (IronManArmor.wearingAnyIronMan(p) && suit.after() == null) {
			suit.breakOff(null);
			return;
		}
		StarboundCall.crossing(level.getServer(), p.getUUID());
		EraThreeCall.escort(suit);
		ticks++;
		if (stage == Stage.LOOK) {
			look(level, p);
			return;
		}
		StarboundRoute.Leg leg = legs.peek();
		if (leg == null) {
			suit.breakOff("moved");
		} else if (leg.portal()) {
			portal(level, leg);
		} else {
			sky(level, leg, p);
		}
	}

	// ------------------------------------------------------------------ portals

	private static boolean isPortal(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).is(Blocks.NETHER_PORTAL);
	}

	private void portal(ServerLevel level, StarboundRoute.Leg leg) {
		Vec3 spot = Vec3.atBottomCenterOf(leg.gate());
		if (stage == Stage.GO) {
			if (ticks % 40 == 1) {
				SentryLend.ticket(level, leg.gate());
			}
			boolean there = level.isPositionEntityTicking(leg.gate());
			if (there && !isPortal(level, leg.gate())) {
				noUse(leg); // put out since it was last seen
				return;
			}
			if (suit.travel(null, spot)) {
				if (there) {
					suit.setPos(spot.x, spot.y, spot.z);
					to(Stage.THROUGH);
					level.playSound(null, leg.gate(), SoundEvents.PORTAL_TRIGGER, suit.getSoundSource(), 0.5f, 1.6f);
				}
			} else if (suit.tripShutIn() || suit.tripWaited() > 200) {
				noUse(leg);
			}
			return;
		}
		suit.hang();
		if (!isPortal(level, leg.gate())) {
			noUse(leg);
			return;
		}
		if (ticks % 2 == 0) {
			level.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 1.0, spot.z, 14, 0.4, 0.7, 0.4, 0.4);
		}
		ServerLevel other = level.getServer().getLevel(leg.to());
		if (other == null) {
			noUse(leg);
			return;
		}
		if (ticks % 40 == 1) {
			SentryLend.ticket(other, leg.exit());
		}
		if (other.isPositionEntityTicking(leg.exit())) {
			if (!isPortal(other, leg.exit())) {
				noUse(leg);
			} else if (ticks >= IN_PORTAL) {
				legs.poll();
				Vec3 out = Vec3.atBottomCenterOf(leg.exit());
				other.playSound(null, leg.exit(), SoundEvents.PORTAL_TRAVEL, suit.getSoundSource(), 0.25f, 1.6f);
				other.sendParticles(ParticleTypes.REVERSE_PORTAL, out.x, out.y + 1.0, out.z, 40, 0.4, 0.8, 0.4, 0.1);
				move(other, out);
			}
		} else if (ticks > LOAD) {
			noUse(leg);
		}
	}

	/** That portal is no use: the next best one from here, three times over. */
	private void noUse(StarboundRoute.Leg leg) {
		bad.add(leg.gate());
		if (bad.size() >= TRIES) {
			suit.breakOff("no_way");
			return;
		}
		look = null;
		to(Stage.LOOK);
	}

	private void look(ServerLevel level, ServerPlayer p) {
		suit.hang();
		if (look == null) {
			look = new StarboundRoute(level.getServer(), level.dimension(), suit.blockPosition(), goal, p.blockPosition(), bad);
		}
		switch (look.tick()) {
			case FOUND -> {
				legs.clear();
				legs.addAll(look.legs());
				look = null;
				to(Stage.GO);
			}
			case NONE -> suit.breakOff("no_way");
			default -> {
			}
		}
	}

	// ------------------------------------------------------------------ the sky

	private void sky(ServerLevel level, StarboundRoute.Leg leg, ServerPlayer p) {
		ServerLevel other = level.getServer().getLevel(leg.to());
		if (other == null) {
			suit.breakOff("no_way");
			return;
		}
		StarboundRoute.Leg after = legs.stream().skip(1).findFirst().orElse(null);
		BlockPos centre = after != null && after.portal() ? after.gate() : p.blockPosition();
		if (climbed > CLIMB) { // out of sight: as soon as the other side is there
			suit.hang();
			if (ticks % 10 == 0 && (landing == null || !fits(other, landing))) {
				landing = arrival(level, other, centre);
				SentryLend.ticket(other, BlockPos.containing(landing));
			}
			if (landing != null && other.isPositionEntityTicking(BlockPos.containing(landing)) && fits(other, landing)) {
				legs.poll();
				move(other, landing);
			} else if (ticks > LOAD) {
				suit.breakOff("no_way");
			} else if (ticks % 40 == 0 && landing != null) {
				SentryLend.ticket(other, BlockPos.containing(landing));
			}
			return;
		}
		Vec3 out = away(level, leg);
		if (climbed == 0 && out.y > 0.99) { // from under a roof: first out from under it
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, suit.getBlockX(), suit.getBlockZ());
			if (suit.getY() < top) {
				if (landing == null || ticks % 200 == 0) {
					landing = openAbove(level);
				}
				if (suit.travel(null, landing) || suit.tripShutIn() || suit.tripWaited() > 200) {
					if (suit.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, suit.getBlockX(), suit.getBlockZ())) {
						suit.breakOff("sealed");
					}
				}
				return;
			}
		}
		speed = Math.min(2.4, speed + 0.06);
		Vec3 v = out.scale(speed);
		if (!level.noCollision(suit, suit.getBoundingBox().expandTowards(v))) {
			speed = 0;
			if (++stuck > 200) {
				suit.breakOff("sealed");
			} else { // something overhead: a little to the side
				suit.carry(suit.position().add(Mth.cos(ticks * 0.1f) * 0.3, 0, Mth.sin(ticks * 0.1f) * 0.3));
			}
			return;
		}
		suit.carry(suit.position().add(v));
		climbed += speed;
		if (climbed > CLIMB) {
			landing = null;
			ticks = 9;
		}
	}

	/** Just over the ground or the roof above it. */
	private Vec3 openAbove(ServerLevel level) {
		return new Vec3(suit.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, suit.getBlockX(), suit.getBlockZ()) + 6, suit.getZ());
	}

	/** Up, but in space towards the body it goes to. */
	private Vec3 away(ServerLevel level, StarboundRoute.Leg leg) {
		return SpaceDimensions.isSpace(level.dimension()) ? towards(suit.position(), leg.to(), level.getGameTime()) : new Vec3(0, 1, 0);
	}

	/** In space: the way from {@code at} to the body whose surface {@code dim} is; the Earth is below. */
	private static Vec3 towards(Vec3 at, ResourceKey<Level> dim, long now) {
		SpaceBodies.Body b = SpaceBodies.forSurface(dim);
		return b == null ? new Vec3(0, -1, 0) : b.centre(now).subtract(at).normalize();
	}

	/** Where it comes out of {@code to}'s sky, some way off {@code centre}. */
	private Vec3 arrival(ServerLevel from, ServerLevel to, BlockPos centre) {
		var rnd = suit.getRandom();
		Vec3 c = Vec3.atCenterOf(centre);
		if (SpaceDimensions.isSpace(to.dimension())) {
			Vec3 d = towards(c, from.dimension(), to.getGameTime()).scale(80).add(rnd.nextInt(41) - 20, rnd.nextInt(41) - 20, rnd.nextInt(41) - 20);
			Vec3 at = c.add(d);
			return at.y > 6 ? at : new Vec3(at.x + 60, 6 + rnd.nextInt(8), at.z);
		}
		double a = rnd.nextDouble() * Math.PI * 2, r = 50 + rnd.nextInt(25);
		BlockPos over = HeroBorders.clampInside(to, BlockPos.containing(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 8);
		return new Vec3(over.getX() + 0.5, Math.max(c.y, to.getSeaLevel()) + 100, over.getZ() + 0.5);
	}

	private boolean fits(ServerLevel to, Vec3 at) {
		return to.noCollision(suit.getDimensions(suit.getPose()).makeBoundingBox(at).inflate(0.5))
				&& (!SpaceDimensions.isSpace(to.dimension()) || SpaceBodies.landingAt(at, to.getGameTime()) == null);
	}

	/** Through: the suit there takes this trip over. Never both, never neither ({@code Entity.changeDimension}). */
	private void move(ServerLevel to, Vec3 at) {
		if (suit.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, suit.getYRot(), 0f, DimensionTransition.DO_NOTHING)) instanceof IronManSentryEntity next) {
			SentryCross on = new SentryCross(next, goal, legs);
			next.crossed(on);
			next.afterwards(suit.after());
			IronManSounds.play(next, IronManSounds.THRUSTER, 1.0f, 1.0f);
		} else if (!suit.isRemoved()) {
			suit.breakOff("no_way");
		}
	}

	// ------------------------------------------------------------------ broken off

	/** A place to stand near {@code suit}: solid, dry, room for it; the nearest below or beside it. Null = none within reach. */
	static Vec3 standing(ServerLevel level, IronManSentryEntity suit) {
		BlockPos mid = suit.blockPosition();
		int roof = level.dimensionType().hasCeiling() ? mid.getY() + 3 : Integer.MAX_VALUE;
		Vec3 best = null;
		double near = Double.MAX_VALUE;
		for (int r = 0; r <= 48 && (best == null || r * r < near); r += 3) {
			int n = Math.max(1, r * 2);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				int x = mid.getX() + (int) Math.round(Math.cos(a) * r), z = mid.getZ() + (int) Math.round(Math.sin(a) * r);
				if (!level.hasChunk(x >> 4, z >> 4)) {
					continue;
				}
				int top = Math.min(roof, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
				BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, Math.min(top, level.getMaxBuildHeight()), z);
				for (int k = 0; k < 64 && at.getY() > level.getMinBuildHeight(); k++, at.move(0, -1, 0)) {
					if (level.getBlockState(at.below()).isAir()) {
						continue;
					}
					Vec3 feet = Vec3.atBottomCenterOf(at);
					if (level.getFluidState(at.below()).isEmpty() && level.getFluidState(at).isEmpty() && !level.getBlockState(at.below()).is(Blocks.MAGMA_BLOCK)
							&& level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)
							&& level.noCollision(suit, suit.getDimensions(suit.getPose()).makeBoundingBox(feet).deflate(0.01))) {
						double d = feet.distanceToSqr(suit.getX(), feet.y, suit.getZ()) + Math.abs(feet.y - suit.getY()) * 0.2;
						if (d < near) {
							near = d;
							best = feet;
						}
						break;
					}
					if (!level.dimensionType().hasCeiling()) {
						break; // (only the top of the land under open sky)
					}
				}
			}
		}
		return best;
	}
}
