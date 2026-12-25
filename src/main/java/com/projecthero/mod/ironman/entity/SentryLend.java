package com.projecthero.mod.ironman.entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.squad.Squads;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * v0.18.11 (user: "build them all please in order", suiting up a friend from the film): sneak + right-click a squad mate with an empty
 * hand while one of your suits stands in Sentry Mode near by. It flies over, closes round them and takes the hits for up to
 * {@link #WORN_TICKS}, then opens, lets them out and flies back. Protection only. The four stacks never leave the sentry entity
 * ({@link IronManSentryEntity#PHASE_LEND}); the friend's own armour stays on underneath.
 */
public final class SentryLend {
	/** On them this long at most... */
	public static final int WORN_TICKS = 600;
	/** ...and this long before the same suit can be sent again. */
	public static final int COOLDOWN_TICKS = 1200;
	/** How far from the friend a suit can stand and still be sent. */
	public static final double RANGE = 48.0;
	/** The friend holds sneak this long to be let out early. */
	public static final int LEAVE_TICKS = 20;
	/** It gives up on somebody it cannot get to (flying, falling, walled in) after this long. */
	public static final int REACH_TICKS = 300;

	/** Friend -> the suit on its way to / round them. Entities: cleared in {@code ServerStateReset}. */
	static final Map<UUID, IronManSentryEntity> LENT = new ConcurrentHashMap<>();

	private SentryLend() {
	}

	public static void initialize() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			// one click arrives twice, first with the point it hit: only the second counts, or the suit would be called straight back
			if (hit != null || world.isClientSide || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer owner)
					|| !(entity instanceof ServerPlayer friend) || !owner.isShiftKeyDown() || !owner.getMainHandItem().isEmpty()) {
				return InteractionResult.PASS;
			}
			return use(owner, friend) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LENT.clear();
	}

	/** Any suit sent to {@code friend}: flying over, closing, worn or opening. */
	public static IronManSentryEntity sentTo(Player friend) {
		IronManSentryEntity s = LENT.get(friend.getUUID());
		return s != null && !s.isRemoved() && s.level() == friend.level() && s.lending() ? s : null;
	}

	/** The suit that is shut round {@code friend} right now and takes their hits, or null. */
	public static IronManSentryEntity wornBy(Player friend) {
		IronManSentryEntity s = sentTo(friend);
		return s != null && s.stepKind() == IronManSentryEntity.STEP_LENT ? s : null;
	}

	/** Sneak + right-click on a mate (public for the gametests). True when it was ours to answer. */
	public static boolean use(ServerPlayer owner, ServerPlayer friend) {
		if (!TonyStark.hasPower(owner) || !Squads.areAllies(owner, friend)) {
			return false;
		}
		IronManSentryEntity already = sentTo(friend);
		if (already != null) {
			if (already.isOwner(owner)) {
				already.endLend(); // the same again: come back
				return true;
			}
			return false;
		}
		IronManSentryEntity best = null;
		long wait = Long.MAX_VALUE;
		for (IronManSentryEntity s : owner.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.isOwner(owner) && e.distanceTo(friend) <= RANGE && e.canLend())) {
			if (s.lendCooldown() > 0) {
				wait = Math.min(wait, s.lendCooldown());
			} else if (best == null || s.distanceToSqr(friend) < best.distanceToSqr(friend)) {
				best = s;
			}
		}
		if (best == null) {
			if (wait == Long.MAX_VALUE) {
				return false; // no suit of theirs near by: not our click
			}
			say(owner, ChatFormatting.RED, "cooldown", (wait + 19) / 20);
			return true;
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
