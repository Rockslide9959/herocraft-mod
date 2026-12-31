package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): standing suits get a knocked down player back on their feet. A suit in Stay or Defense helps its owner; every suit at a
 * House Party helps its owner and their squadmates. The knockdown itself, its clock and its bars are {@code SquadKnockdown}'s: a kneeling suit
 * counts there as one more squadmate holding on. The way there and the kneeling are {@link SentryDuty.Job#REVIVE}. One suit for each who is down.
 */
public final class SentryRevive {
	/** How far off a suit may stand, and one at a party. */
	public static final double RANGE = 32, PARTY_RANGE = 64;
	/** What it takes of the suit's charge, paid when they are up. */
	public static final float COST = 0.25f;
	/** The same suit again after this long; and after it found no way to somebody. */
	public static final int COOLDOWN = 5 * 60 * 20, NO_WAY = 15 * 20;
	/** Down on its knee for this long before it counts. */
	static final int KNEEL_TICKS = 8;
	/** From its chest to their body, and at most where there is no room any nearer. */
	private static final double REACH = 2.2, FAR_REACH = 6.0;
	private static final int SEARCH = 10;

	/** Who is down -> the suit that is coming to them or kneeling by them. */
	private static final Map<UUID, UUID> HELPERS = new HashMap<>();

	private SentryRevive() {
	}

	/** {@code ServerStateReset}, through the knockdown's own. */
	public static void clearSessionState() {
		HELPERS.clear();
	}

	/** Would a suit come if {@code p} were knocked down now? */
	public static boolean wouldHelp(ServerPlayer p) {
		return find(p) != null;
	}

	/** Every tick {@code p} is down: the suit that sees to them, sent off here if there is none yet; null = none can. */
	public static IronManSentryEntity helper(ServerPlayer p) {
		UUID id = HELPERS.get(p.getUUID());
		if (id != null) {
			if (p.serverLevel().getEntity(id) instanceof IronManSentryEntity s && helps(s, p)) {
				return s;
			}
			HELPERS.remove(p.getUUID());
		} else if (p.level().getGameTime() % SEARCH != 0) {
			return null;
		}
		IronManSentryEntity s = find(p);
		if (s == null) {
			return null;
		}
		HELPERS.put(p.getUUID(), s.getUUID());
		s.dropForRevive();
		s.giveDuty(SentryDuty.revive(p, s), 0f);
		return s;
	}

	/** {@code p} is up, or gone. */
	public static void over(ServerPlayer p) {
		HELPERS.remove(p.getUUID());
	}

	private static boolean helps(IronManSentryEntity s, ServerPlayer p) {
		return !s.isRemoved() && s.powered() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.duty() != null && s.duty().revives(p.getUUID());
	}

	/** Is {@code s} the one that sees to {@code p}? After a reload it says so itself. */
	static boolean mine(IronManSentryEntity s, ServerPlayer p) {
		return s.getUUID().equals(HELPERS.computeIfAbsent(p.getUUID(), k -> s.getUUID()));
	}

	/** Its palm is on their chest. */
	public static boolean holds(IronManSentryEntity s) {
		return s != null && s.duty() != null && s.duty().kneels();
	}

	/** {@code s} has them up again: it pays, and rests from this for a while. */
	public static void paid(IronManSentryEntity s, ServerPlayer p) {
		s.charge(-IronManEnergy.capacity(s.suitId()) * COST);
		s.reviveAgainAt(p.level().getGameTime() + COOLDOWN);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.revive.up", EraThreeCall.name(s.suitId())).withStyle(ChatFormatting.AQUA), true);
	}

	// ------------------------------------------------------------------ which one

	private static IronManSentryEntity find(ServerPlayer p) {
		IronManSentryEntity best = null;
		double near = Double.MAX_VALUE;
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), x -> x.distanceToSqr(p) <= PARTY_RANGE * PARTY_RANGE)) {
			double d = s.distanceToSqr(p);
			if (d < near && able(s, p) && spot(p.serverLevel(), s, p) != null) {
				near = d;
				best = s;
			}
		}
		return best;
	}

	/** Free, charged, and somebody it would do this for? */
	public static boolean able(IronManSentryEntity s, ServerPlayer p) {
		if (s.isRemoved() || s.pieceCount() < 4 || s.hulkbuster() || !s.powered() || s.wrecked() || s.isOpen() || s.crated() || s.load() != null || !s.canDropForRevive()
				|| Math.min(s.energy(), s.reactorCharge()) < IronManEnergy.capacity(s.suitId()) * COST || p.level().getGameTime() < s.reviveAgainAt()) {
			return false;
		}
		SentryDuty d = s.duty();
		if (d != null && (d.job() == SentryDuty.Job.CARRY || d.job() == SentryDuty.Job.FETCH || d.job() == SentryDuty.Job.REVIVE)) {
			return false;
		}
		ServerPlayer owner = StarboundCall.owner(p.server, s.ownerId()); // (asked at the killing blow itself, the one who goes down has no health left)
		if (owner == null || owner != p && !owner.isAlive() || owner.isSpectator() || owner.level() != s.level() || !TonyStark.hasPower(owner) || PowersOff.off(owner)) {
			return false;
		}
		boolean party = d != null && d.job() == SentryDuty.Job.PARTY && HouseParty.runs(owner.getUUID(), d.partyId());
		boolean his = owner.getUUID().equals(p.getUUID());
		return s.distanceTo(p) <= (party ? PARTY_RANGE : RANGE) && (his || party && SquadManager.get(p.server).sameSquad(owner.getUUID(), p.getUUID()));
	}

	// ------------------------------------------------------------------ where it kneels

	/** From the chest of a suit standing at {@code at} to the nearest of {@code p}'s body. */
	private static double reach(Vec3 at, ServerPlayer p) {
		return Math.sqrt(p.getBoundingBox().distanceToSqr(at.add(0, 0.9, 0)));
	}

	/** May it stay kneeling at {@code at}, chosen when they were {@code spotReach} away? */
	static boolean reaches(Vec3 at, ServerPlayer p, double spotReach) {
		return reach(at, p) <= Math.max(REACH, spotReach) + 0.4;
	}

	static double reachFrom(Vec3 at, ServerPlayer p) {
		return reach(at, p);
	}

	/** The best place beside {@code p} that {@code s} fits in: on the ground, in sight and near; in a gap too low for it, just outside. Null = none. */
	static Vec3 spot(ServerLevel level, IronManSentryEntity s, ServerPlayer p) {
		Vec3 best = null;
		double least = Double.MAX_VALUE;
		Vec3 body = p.position().add(0, 0.3, 0);
		for (double ring = 1.0; ring <= FAR_REACH; ring += ring < 3 ? 0.5 : 1.0) {
			if (best != null && ring > 2.5) {
				break;
			}
			for (int i = 0; i < 12; i++) {
				Vec3 off = Vec3.directionFromRotation(0f, i * 30f).scale(ring);
				for (double y = -2; y <= 2; y += 0.5) {
					Vec3 at = new Vec3(p.getX() + off.x, Math.floor(p.getY() * 2 + 0.01) / 2 + y, p.getZ() + off.z);
					BlockPos in = BlockPos.containing(at);
					AABB box = s.getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(0.01);
					if (!level.isLoaded(in) || !level.noCollision(s, box) || level.getFluidState(in).is(FluidTags.LAVA) || level.getBlockState(in).is(net.minecraft.tags.BlockTags.FIRE)) {
						continue;
					}
					double worth = ring + Math.abs(y) * 0.6 + s.position().distanceTo(at) * 0.02 + (stands(level, s, at) ? 0 : 1.5);
					if (worth < least && level.clip(new ClipContext(at.add(0, 0.9, 0), body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s)).getType() != HitResult.Type.MISS) {
						worth += 4;
					}
					if (worth < least && reach(at, p) <= FAR_REACH) {
						least = worth;
						best = at;
					}
				}
			}
		}
		return best;
	}

	/** Is there ground right under {@code at}? Otherwise it hovers there. */
	static boolean stands(ServerLevel level, IronManSentryEntity s, Vec3 at) {
		return !level.noCollision(s, s.getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(0.01).move(0, -0.1, 0));
	}

	static void hum(IronManSentryEntity s, int tick) {
		if (tick % 20 == 1) {
			s.level().playSound(null, s.getX(), s.getY(), s.getZ(), net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5f, 1.7f);
		}
	}
}
