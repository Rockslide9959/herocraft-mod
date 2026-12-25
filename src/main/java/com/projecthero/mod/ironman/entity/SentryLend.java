package com.projecthero.mod.ironman.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.squad.Squads;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: sneak + right-click a squad mate, or your own tamed wolf, with an empty hand while one of your suits stands in Sentry Mode
 * near by, and it goes to them. A squad mate is in it until it is called back, broken, or they step out; they can fly it at its cruise
 * speed ({@link LentFlight}) and nothing else. On a dog ({@link SentryPet}) it becomes its armour, and shoots. The four stacks never leave
 * the sentry entity ({@link IronManSentryEntity#PHASE_LEND}), whatever happens to anybody; what the wearer has on stays on underneath.
 */
public final class SentryLend {
	/** How far from the friend a suit can stand and still be sent. */
	public static final double RANGE = 48.0;
	/** The friend holds sneak this long, on the ground, to be let out. */
	public static final int LEAVE_TICKS = 20;
	/** It gives up on somebody it cannot get to (flying, falling, walled in) after this long. */
	public static final int REACH_TICKS = 300;
	/** Farther from home than this it doesn't fly back bit by bit. */
	static final double HOP = 96.0;
	/** A wearer farther from the suit than this has teleported. */
	private static final double PARTED = 8.0;

	/** Friend / dog -> the suit on its way to / round them. Entities: cleared in {@code ServerStateReset}. */
	static final Map<UUID, IronManSentryEntity> LENT = new ConcurrentHashMap<>();
	/** Whoever lost a suit in mid-air and is floating down. */
	static final Set<UUID> DRIFTING = ConcurrentHashMap.newKeySet();

	private SentryLend() {
	}

	public static void initialize() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			// one click arrives twice, first with the point it hit: only the second counts, or the suit would be called straight back
			if (hit != null || world.isClientSide || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer owner)
					|| !owner.isShiftKeyDown() || !owner.getMainHandItem().isEmpty()) {
				return InteractionResult.PASS;
			}
			boolean ours = entity instanceof ServerPlayer friend ? use(owner, friend)
					: entity instanceof TamableAnimal pet && SentryPet.kind(pet) && useOnPet(owner, pet);
			return ours ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			LentParts.tickAll();
			for (IronManSentryEntity s : LENT.values()) {
				keepUp(s);
				s.petLook();
			}
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				watch(p);
			}
		});
	}

	/** A dog's body round to what it shoots, a step a tick: on the server and on every screen (each works a mob's body out for itself). */
	public static void turnBody(LivingEntity pet, float yaw) {
		if (net.minecraft.util.Mth.degreesDifferenceAbs(pet.yBodyRot, yaw) > SentryPet.NECK) {
			pet.setYRot(net.minecraft.util.Mth.approachDegrees(pet.yBodyRot, yaw, 20f));
			pet.setYBodyRot(pet.getYRot());
		}
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LENT.clear();
		DRIFTING.clear();
		LentParts.clearSessionState();
	}

	/** Its wearer teleported: the suit goes after them, and its chunk stays loaded until it can. */
	private static void keepUp(IronManSentryEntity s) {
		if (s.isRemoved() || s.lendStage() != IronManSentryEntity.LEND_WORN || s.lentTo() == null || !(s.level() instanceof ServerLevel level)) {
			return;
		}
		Entity who = level.getEntity(s.lentTo());
		if (who == null || who.isRemoved() || who.distanceToSqr(s) < PARTED * PARTED) {
			return;
		}
		if (level.isPositionEntityTicking(who.blockPosition())) {
			s.jumpTo(who);
		} else {
			ticket(level, s.blockPosition());
		}
	}

	/** Public for the gametests. In a lent suit that isn't there any more (a crash, a log-out, a portal): nothing of it may stay on them. */
	public static void watch(ServerPlayer p) {
		if (LentFlight.suitId(p) != null && wornBy(p) == null) {
			LentFlight.release(p);
		}
		if (!DRIFTING.isEmpty() && DRIFTING.contains(p.getUUID()) && (p.onGround() || p.isInWater() || !p.isAlive())) {
			DRIFTING.remove(p.getUUID());
			MobEffectInstance e = p.getEffect(MobEffects.SLOW_FALLING);
			if (e != null && !e.isVisible()) {
				p.removeEffect(MobEffects.SLOW_FALLING);
			}
		}
	}

	static void ticket(ServerLevel level, BlockPos pos) {
		ChunkPos cp = new ChunkPos(pos);
		level.getChunkSource().addRegionTicket(MicroRepeaterCall.SENTRY_TICKET, cp, 2, cp);
	}

	/** Can the suit be at {@code at} right now? Asks for its chunk until it can. */
	static boolean ready(ServerLevel level, Vec3 at) {
		BlockPos pos = BlockPos.containing(at);
		if (level.isPositionEntityTicking(pos)) {
			return true;
		}
		if (level.getGameTime() % 40 == 0) {
			ticket(level, pos);
		}
		return false;
	}

	/** Any suit sent to {@code friend}: flying over, closing, worn or opening. */
	public static IronManSentryEntity sentTo(LivingEntity friend) {
		IronManSentryEntity s = LENT.get(friend.getUUID());
		return s != null && !s.isRemoved() && s.level() == friend.level() && s.lending() ? s : null;
	}

	/** The suit that is shut round {@code friend} right now and takes their hits, or null. */
	public static IronManSentryEntity wornBy(Player friend) {
		IronManSentryEntity s = sentTo(friend);
		return s != null && s.stepKind() == IronManSentryEntity.STEP_LENT ? s : null;
	}

	/** The suit sent to this animal, or null. */
	public static IronManSentryEntity onPet(LivingEntity pet) {
		return LENT.isEmpty() || !SentryPet.kind(pet) ? null : sentTo(pet);
	}

	/** v0.18.11: a suit its owner's C can fetch from whoever has it. */
	public static boolean fetchable(IronManSentryEntity s) {
		return s.phase() == IronManSentryEntity.PHASE_LEND;
	}

	/** The suit of theirs that somebody has (or that is on its way to them), the one sent last if there are several; null with none out. */
	public static IronManSentryEntity out(ServerPlayer owner) {
		IronManSentryEntity last = null;
		for (IronManSentryEntity s : LENT.values()) {
			if (!s.isRemoved() && s.isOwner(owner) && s.lending() && s.level() == owner.level() && (last == null || s.lentSince() > last.lentSince())) {
				last = s;
			}
		}
		return last;
	}

	/**
	 * v0.18.11 (user: "pressing H when the friend has the armour calls the suit onto you"): H with no suit on. True when one of theirs
	 * was out, whether it comes or a line says why it can't.
	 */
	public static boolean takeBack(ServerPlayer owner) {
		IronManSentryEntity s = out(owner);
		if (s == null) {
			return false;
		}
		fetch(owner, s);
		return true;
	}

	/** v0.18.11 (user: "pressing shift+H returns it to sentry mode off the friend"): off them, back to where it stood, its orders as they were. */
	public static boolean sendHome(ServerPlayer owner) {
		IronManSentryEntity s = out(owner);
		if (s == null) {
			return false;
		}
		say(owner, ChatFormatting.AQUA, "going_home", name(s));
		s.callBack();
		return true;
	}

	/** One already flying home, when nothing else would come. */
	public static boolean fetch(ServerPlayer owner) {
		for (IronManSentryEntity s : owner.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.isOwner(owner) && fetchable(e))) {
			fetch(owner, s);
			return true;
		}
		return false;
	}

	/** Off whoever has it and to its owner; without the charge for that, or shut in, it stays where it is and a line says so. */
	public static void fetch(ServerPlayer owner, IronManSentryEntity s) {
		if (!s.recalling() && com.projecthero.mod.ironman.suit.EraThreeCall.refuses(owner, s)) {
			return;
		}
		say(owner, ChatFormatting.GOLD, "fetched", name(s));
		if (!s.recalling()) {
			s.recall();
		}
	}

	/** {@code MicroRepeaterCall}: the parts of its owner's own call come off {@code wearer}. */
	public static void comesOff(LivingEntity wearer, ServerPlayer owner, String suitId, com.projecthero.mod.ironman.suit.flight.SuitFlight f) {
		f.off(wearer);
		LentParts.giving(wearer, owner, suitId, f);
	}

	/** Sneak + right-click on a mate (public for the gametests). True when it was ours to answer. */
	public static boolean use(ServerPlayer owner, ServerPlayer friend) {
		if (!TonyStark.hasPower(owner) || !Squads.areAllies(owner, friend)) {
			return false;
		}
		IronManSentryEntity already = sentTo(friend);
		if (already != null) {
			if (already.isOwner(owner)) {
				already.callBack(); // the same again: come back
				return true;
			}
			return false;
		}
		IronManSentryEntity best = nearest(owner, friend);
		if (best == null) {
			return false; // no suit of theirs near by: not our click
		}
		if (!fits(friend)) {
			say(owner, ChatFormatting.RED, "cant_wear", friend.getDisplayName());
			return true;
		}
		best.lendTo(friend);
		say(owner, ChatFormatting.GOLD, "sent", name(best), friend.getDisplayName());
		say(friend, ChatFormatting.GOLD, "coming", owner.getDisplayName(), name(best));
		return true;
	}

	/** Sneak + right-click on a pet (public for the gametests). True when it was ours to answer: then it doesn't sit down or get up. */
	public static boolean useOnPet(ServerPlayer owner, TamableAnimal pet) {
		if (!TonyStark.hasPower(owner) || !pet.isTame() || !owner.getUUID().equals(pet.getOwnerUUID())) {
			return false;
		}
		IronManSentryEntity already = sentTo(pet);
		if (already != null) {
			if (!already.isOwner(owner)) {
				return false;
			}
			already.callBack();
			return true;
		}
		IronManSentryEntity best = nearest(owner, pet);
		if (best == null) {
			return false;
		}
		if (!SentryPet.fits(pet)) {
			say(owner, ChatFormatting.RED, "pet_small", pet.getDisplayName());
			return true;
		}
		best.lendToPet(pet);
		say(owner, ChatFormatting.GOLD, "sent", name(best), pet.getDisplayName());
		return true;
	}

	private static IronManSentryEntity nearest(ServerPlayer owner, Entity to) {
		List<? extends IronManSentryEntity> near = owner.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.isOwner(owner) && e.distanceTo(to) <= RANGE && e.canLend());
		return near.stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(to))).orElse(null);
	}

	/** Can a suit close round {@code p} at all: their own size, on foot, not in another Iron Man suit? */
	public static boolean fits(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping() && !IronManArmor.wearingAnyIronMan(p)
				&& !IronManSuitUpManager.inTransition(p) && p.getScale() > 0.8f && p.getScale() < 1.2f
				&& p.getDimensions(net.minecraft.world.entity.Pose.STANDING).height() < 2.1f;
	}

	static Component name(IronManSentryEntity s) {
		return s.suit() == null ? s.getDisplayName() : Component.translatable(s.suit().nameKey());
	}

	static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.lend." + key, args).withStyle(colour), true);
	}
}
