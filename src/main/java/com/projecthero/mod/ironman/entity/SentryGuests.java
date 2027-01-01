package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.12 (user: "i want squad mates to be able to get into armours that are in sentry mode without needing the player to do it for them"): a
 * squad mate right-clicks a standing suit with an empty hand and steps in, as its owner does. From then on it is a lent suit like any other
 * ({@link SentryLend}), with two differences, both because nobody sent it: its owner may be anywhere, another dimension too, as long as they
 * are online; and it goes back to where it stood when it is left.
 */
public final class SentryGuests {
	private SentryGuests() {
	}

	/** Its owner, wherever they are; null = not online. */
	static ServerPlayer owner(IronManSentryEntity s) {
		return s.getServer() == null ? null : StarboundCall.owner(s.getServer(), s.ownerId());
	}

	/** A right-click by somebody who doesn't own it. True when they are getting in; else a line has said why not. */
	public static boolean click(ServerPlayer friend, IronManSentryEntity s) {
		if (s.ownerId() == null || !SquadManager.get(friend.server).sameSquad(s.ownerId(), friend.getUUID())) {
			friend.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.not_yours").withStyle(ChatFormatting.RED), true);
			return false;
		}
		String why = cant(friend, s);
		if (why != null) {
			SentryLend.say(friend, ChatFormatting.RED, "in_" + why, SentryLend.name(s));
			return false;
		}
		s.letIn(friend);
		return true;
	}

	/** Why a squad mate of its owner can't get in now (the end of {@code message.projecthero.ironman.lend.in_*}); null = they can. */
	public static String cant(ServerPlayer friend, IronManSentryEntity s) {
		ServerPlayer owner = owner(s);
		if (s.hulkbuster()) {
			return "big";
		}
		if (!SentrySend.kind(s.suitId())) {
			return "old";
		}
		if (owner == null) {
			return "owner_off"; // (a standing suit does nothing for anybody while its owner is away)
		}
		if (!SuitOrders.of(owner).squadMayUse(s.suitId()) || !Squads.areAllies(owner, friend)) {
			return "kept";
		}
		if (!friend.getMainHandItem().isEmpty()) {
			return "hand";
		}
		if (IronManArmor.wearingAnyIronMan(friend)) {
			return "suit";
		}
		if (SentryLend.sentTo(friend) != null || IronManSentryEntity.steppingIn(friend)) {
			return "one";
		}
		if (!SentryLend.fits(friend) || friend.distanceTo(s) > IronManSentryEntity.STEP_REACH) {
			return "cant";
		}
		if (s.broken() || s.wrecked() || s.fallen()) {
			return "broken";
		}
		SentryDuty duty = s.duty();
		if (duty != null && duty.job() == SentryDuty.Job.REVIVE) {
			return "reviving";
		}
		if (s.fighting() || s.striking()) {
			return "fighting";
		}
		if (duty != null && (duty.job() != SentryDuty.Job.PLACE || duty.under()) || s.command() != null) {
			return "job";
		}
		if (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.powered() && !s.canWake() || s.asleep()) {
			return "empty";
		}
		if (s.flying()) {
			return "flying";
		}
		return s.phase() != IronManSentryEntity.PHASE_IDLE || s.busy() || s.crated() || s.sealing() || s.pieceCount() != 4 ? "busy" : null;
	}

	/** Every tick of stepping in: is it still on? Nothing has changed hands before the suit has shut. */
	static boolean still(ServerPlayer friend, IronManSentryEntity s) {
		return friend != null && friend.level() == s.level() && SentryLend.fits(friend) && !s.broken() && SentryLend.sentTo(friend) == null
				&& Squads.areAllies(owner(s), friend);
	}

	/** It has shut round them. */
	static void tellBoth(ServerPlayer friend, IronManSentryEntity s) {
		ServerPlayer owner = owner(s);
		if (owner != null) {
			SentryLend.say(friend, ChatFormatting.AQUA, "in_done", owner.getDisplayName(), SentryLend.name(s), Component.keybind("key.sneak"));
			SentryLend.say(owner, ChatFormatting.GOLD, "in_owner", friend.getDisplayName(), SentryLend.name(s));
		}
	}
}
