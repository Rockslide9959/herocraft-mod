package com.projecthero.mod.flight;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.omnitrix.alien.AlienKit;
import com.projecthero.mod.omnitrix.alien.ghostfreak.GhostfreakKit;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "Ghostfreaks Phasing in the mod is perfect, the other characters who can fly and phase should have Phasing that
 * functions the same"): the one phasing-movement rule. It is Ghostfreak's own, moved here from his kit and the old per-hero mixins:
 * <ul>
 *   <li><b>sideways</b> every move ignores blocks;</li>
 *   <li><b>up</b> (Space, flying up, a jump) ignores them too;</li>
 *   <li><b>down</b> ignores them while Shift is held; without it every floor holds, also inside rock;</li>
 *   <li>when it ends inside a block he is put in the nearest open space ({@link #settle}).</li>
 * </ul>
 * Who: Ghostfreak, Vision (Intangibility), the Silver Surfer (Molecular Phase), Big Chill (Phase), and anyone whose wall-phase runs
 * together with a flight of another power ({@link #borrowed}: Density's Phase, Super Speed, the Speed Force). A phaser with no flight
 * keeps its own rule.
 *
 * <p>Two things only the others need ({@link #active}; Ghostfreak is left exactly as he was): their keys are pressed WITH Shift, so the
 * Shift that started the phase does not sink them until it has been let go once; and they never sink below the world.
 *
 * <p>Asked on both sides (the owner's client moves itself, the server replays the move), so everything here reads synced state only.
 * Mixins: {@code PhaseFlightCollideMixin}, {@code PhaseFlightMoveCheckMixin}, {@code PhaseFlightPoseMixin} and on the client
 * {@code PhaseFlightShoveMixin}, {@code PhaseFlightSightMixin}, {@code VisionPhaseCullMixin}.
 */
public final class PhaseFlight {
	/** Per side (0 server, 1 the owner's client): who was phasing at the last look, and whose starting Shift is still down. */
	private static final Set<UUID>[] ON = sides();
	private static final Set<UUID>[] STARTING_SHIFT = sides();

	private PhaseFlight() {
	}

	@SuppressWarnings("unchecked")
	private static Set<UUID>[] sides() {
		return new Set[] { ConcurrentHashMap.newKeySet(), ConcurrentHashMap.newKeySet() };
	}

	/** Server stopped: forget everyone. */
	public static void clearSessionState() {
		for (int side = 0; side < 2; side++) {
			ON[side].clear();
			STARTING_SHIFT[side].clear();
		}
	}

	// ---------------------------------------------------------------- who

	/** Moves by this rule right now, Ghostfreak included. */
	public static boolean phased(Player p) {
		return GhostfreakKit.phasedGhost(p) || active(p);
	}

	/** Moves by this rule right now and is not Ghostfreak. */
	public static boolean active(Player p) {
		if (com.projecthero.mod.dampener.PowersOff.off(p)) { // v0.18.11: powers off
			return false;
		}
		if (com.projecthero.mod.vision.Vision.wallPhasing(p) || com.projecthero.mod.silversurfer.SilverSurfer.phasing(p)) {
			return true;
		}
		AlienKit kit = AlienKit.activeKit(p);
		if (kit != null && kit.phasing(p) && !GhostfreakKit.phasedGhost(p)) {
			return true;
		}
		return borrowed(p);
	}

	/** A wall-phase that cannot fly by itself, used in the middle of another power's (or a suit's) flight. */
	private static boolean borrowed(Player p) {
		return (com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.phasing(p)
				|| com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.phasing(p)
				|| com.projecthero.mod.speedforce.SpeedForceSpeedster.phasing(p)) && flying(p);
	}

	/** One of the mod's real flights is carrying {@code p} (not the vanilla flying flag Density's Phase borrows, nor creative). */
	public static boolean flying(Player p) {
		return FlightSpeeds.own(p) != null || p.getAbilities().flying && !p.isPassenger() && !p.isSpectator()
				&& (p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) || p.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false));
	}

	// ---------------------------------------------------------------- the movement

	/** Ghostfreak's rule: a vertical move ignores blocks going up, and going down while he means to sink. */
	public static boolean passesVertically(double dy, boolean sinking) {
		return dy > 0.0 || sinking;
	}

	/**
	 * What {@code Entity.collide} answers for {@code p}, or null to leave it to vanilla. {@code collide} is that method itself, for the
	 * vertical part a floor still holds.
	 */
	@Nullable
	public static Vec3 move(Player p, Vec3 movement, UnaryOperator<Vec3> collide) {
		boolean passes;
		boolean ghost = GhostfreakKit.phasedGhost(p);
		if (ghost) {
			passes = AlienKit.activeKit(p).phasesVertically(p, movement.y);
		} else if (track(p)) {
			passes = passesVertically(movement.y, sinking(p));
		} else {
			return null;
		}
		if (movement.y != 0.0 && passes) {
			return ghost ? movement : aboveTheVoid(p, movement);
		}
		if (movement.x != 0.0 || movement.z != 0.0) {
			return new Vec3(movement.x, collide.apply(new Vec3(0.0, movement.y, 0.0)).y, movement.z);
		}
		return null;
	}

	/** A move that would end below the world stops at its bottom (everyone but Ghostfreak). */
	public static Vec3 aboveTheVoid(Player p, Vec3 movement) {
		double lowest = Math.min(0.0, p.level().getMinBuildHeight() - p.getY());
		return movement.y >= lowest ? movement : new Vec3(movement.x, lowest, movement.z);
	}

	/** Shift is held to sink -- not the Shift that was part of starting the phase. */
	private static boolean sinking(Player p) {
		return p.isShiftKeyDown() && !STARTING_SHIFT[side(p)].contains(p.getUUID());
	}

	/** Notes phases starting and ending and the starting Shift being let go; every tick and every move. Returns {@link #active}. */
	public static boolean track(Player p) {
		int side = side(p);
		UUID id = p.getUUID();
		if (!active(p)) {
			if (ON[side].remove(id)) {
				STARTING_SHIFT[side].remove(id);
			}
			return false;
		}
		if (ON[side].add(id)) {
			if (p.isShiftKeyDown()) {
				STARTING_SHIFT[side].add(id);
			}
		} else if (!p.isShiftKeyDown()) {
			STARTING_SHIFT[side].remove(id);
		}
		return true;
	}

	private static int side(Player p) {
		return p.level().isClientSide ? 1 : 0;
	}

	// ---------------------------------------------------------------- the way out

	/** Solid again inside a block: out to the nearest open space, never below the world. True if he had to be moved. */
	public static boolean settle(ServerPlayer p) {
		return settle(p, p.serverLevel().getMinBuildHeight());
	}

	/**
	 * v0.17.2 Ghostfreak's way out: the nearest spot he fits (the closest first, up preferred over down), else straight up, else onto the
	 * surface. Spots under {@code lowest} don't count. Returns whether he had to be moved.
	 */
	public static boolean settle(ServerPlayer p, double lowest) {
		ServerLevel level = p.serverLevel();
		AABB box = p.getBoundingBox();
		if (level.noCollision(p, box)) {
			return false;
		}
		double bx = Math.floor(p.getX()) + 0.5;
		double by = Math.floor(p.getY() + 1.0e-3);
		double bz = Math.floor(p.getZ()) + 0.5;
		Vec3 best = null;
		double bestD = Double.MAX_VALUE;
		for (int dy = -4; dy <= 4; dy++) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					Vec3 at = new Vec3(bx + dx, by + dy, bz + dz);
					double d = at.distanceToSqr(p.position());
					if (at.y < p.getY() - 1.0e-3) {
						d = d * 1.5 + 1.0; // up (out of a floor he sank into) before down
					}
					if (at.y >= lowest && d < bestD && level.noCollision(p, box.move(at.subtract(p.position())))) {
						best = at;
						bestD = d;
					}
				}
			}
		}
		if (best != null) {
			moveTo(p, best);
			return true;
		}
		for (int up = 5; up <= 384 && by + up < level.getMaxBuildHeight(); up++) {
			Vec3 at = new Vec3(p.getX(), by + up, p.getZ());
			if (level.noCollision(p, box.move(at.subtract(p.position())))) {
				moveTo(p, at);
				return true;
			}
		}
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(p.getX(), p.getY(), p.getZ()));
		moveTo(p, new Vec3(top.getX() + 0.5, top.getY(), top.getZ() + 0.5));
		return true;
	}

	private static void moveTo(ServerPlayer p, Vec3 at) {
		p.teleportTo(at.x, at.y, at.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}
}
