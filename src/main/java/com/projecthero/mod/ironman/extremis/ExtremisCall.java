package com.projecthero.mod.ironman.extremis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.storage.StoredSuits;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.SuitErrands;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "H is the suit on your body, N is all your other suits"): N with the virus in him. Tapped, the {@link Undersheath}; held, or
 * pressed with a suit on, the Armour menu ({@code SuitMenuOrders}). With the inner suit out a tap of H brings the Mk XVI from wherever it is
 * ({@link #tapH}), and Send home in the menu takes it back where it came from. Its flight is the one every called suit has
 * ({@code EraThreeCall}), three times as fast ({@code IronManSentryEntity.pace}).
 */
public final class ExtremisCall {
	private static final String SUIT = Extremis.SUIT;
	/** N held this long is a hold. */
	public static final int HOLD_TICKS = 9;
	/** Of its usual speed. */
	public static final float PACE = 3f;
	/** Armour Split: how long it fights beside him. */
	public static final int SPLIT_TICKS = 300, SPLIT_COOLDOWN_TICKS = 45 * 20;
	public static final float SPLIT_ENERGY = 40f;
	private static final int FORGET_TICKS = 2400;

	/** Where it stood ({@code spot}), or that he had it on him, when he last called it. */
	private record From(boolean carried, boolean box, GlobalPos spot, float yaw, int mode, long at) {
		static final Codec<From> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.BOOL.fieldOf("carried").forGetter(From::carried), Codec.BOOL.optionalFieldOf("box", false).forGetter(From::box),
				GlobalPos.CODEC.fieldOf("spot").forGetter(From::spot), Codec.FLOAT.fieldOf("yaw").forGetter(From::yaw), Codec.INT.fieldOf("mode").forGetter(From::mode),
				Codec.LONG.fieldOf("at").forGetter(From::at)).apply(i, From::new));
	}

	private static final AttachmentType<From> FROM = AttachmentRegistry.create(ProjectHeroMod.id("extremis_from"), b -> b.persistent(From.CODEC));

	private record Split(UUID sentry, long until) {
	}

	/** Ids and numbers only; cleared in {@code ServerStateReset}. */
	private static final Map<UUID, Long> DOWN = new HashMap<>();
	private static final Map<UUID, Split> SPLITS = new HashMap<>();
	/** The armour is to go back as soon as the land there is loaded: where, how it stood, and since when. */
	private record Leaving(String suit, BlockPos to, boolean rack, From from, long since) {
	}

	private static final Map<UUID, Leaving> LEAVING = new HashMap<>();
	/** Land that isn't there after this long: it goes whole, the old way. */
	private static final int LAND_TICKS = 200;
	/** Suits on their way back into a container, and which. */
	private static final Map<UUID, GlobalPos> BOXED = new HashMap<>();

	private ExtremisCall() {
	}

	static void initialize() {
	}

	public static void clearSessionState() {
		DOWN.clear();
		SPLITS.clear();
		BOXED.clear();
		LEAVING.clear();
	}

	static void forget(ServerPlayer p) {
		DOWN.remove(p.getUUID());
		LEAVING.remove(p.getUUID());
		SPLITS.remove(p.getUUID()); // (it stays where it is, on guard beside where he was)
	}

	// ------------------------------------------------------------------ the key

	/** N, both edges, from {@code AbilityRouter}. */
	public static void key(ServerPlayer p, boolean pressed) {
		if (pressed) {
			if (IronManArmor.wearingAnyIronMan(p)) {
				hold(p); // (the inner suit is under it: there is no tap to wait for)
				return;
			}
			DOWN.put(p.getUUID(), p.level().getGameTime());
		} else if (DOWN.remove(p.getUUID()) != null) {
			tap(p);
		}
	}

	static void tick(ServerPlayer p) {
		intoBoxes(p);
		leave(p);
		long now = p.level().getGameTime();
		Long down = DOWN.get(p.getUUID());
		if (down != null && now - down >= HOLD_TICKS) {
			DOWN.remove(p.getUUID());
			hold(p);
		}
		Split s = SPLITS.get(p.getUUID());
		if (s != null && (now >= s.until() || !Extremis.active(p))) {
			together(p);
		}
		From f = p.getAttached(FROM);
		if (f != null && now % 20 == 0 && now - f.at() > FORGET_TICKS && !SUIT.equals(IronManArmor.wornSuitId(p))) {
			p.removeAttached(FROM);
		}
	}

	/** The inner suit out or in. */
	public static void tap(ServerPlayer p) {
		if (!Extremis.active(p)) {
			Extremis.say(p, "cut");
		} else if (!IronManArmor.wearingAnyIronMan(p)) {
			Undersheath.set(p, !Undersheath.out(p));
			com.projecthero.mod.ironman.ability.IronManHKey.refresh(p); // H may be the Mk XVI's from now on
		}
	}

	/** The Armour menu, also with the link cut. */
	public static void hold(ServerPlayer p) {
		com.projecthero.mod.ironman.suit.SuitMenuOrders.open(p);
	}

	// ------------------------------------------------------------------ H

	/** H tapped with no suit on, before anything else gets it: the split armour comes back early, or with the inner suit out the Mk XVI comes. */
	public static boolean tapH(ServerPlayer p) {
		if (isSplit(p)) {
			together(p);
			return true;
		}
		return comes(p) && summon(p);
	}

	/** Is a tap of H the armour's? (Also while it is on its way: a second tap must not fall through to something else.) */
	public static boolean ownsH(ServerPlayer p) {
		return isSplit(p) || Extremis.active(p) && Undersheath.out(p) && !IronManArmor.wearingAnyIronMan(p) && (onItsWay(p) || here(p));
	}

	/** Would a tap of H bring the Mk XVI now? */
	public static boolean comes(ServerPlayer p) {
		return ownsH(p) && !isSplit(p) && !onItsWay(p);
	}

	private static boolean onItsWay(ServerPlayer p) {
		return EraThreeCall.coming(p) || SuitErrands.waiting(p, SUIT) || EveryMark.coming(p);
	}

	/** Is it in this dimension, whole, and with the charge to come? */
	private static boolean here(ServerPlayer p) {
		if (carried(p)) {
			return true;
		}
		for (IronManSentryEntity s : sentries(p)) {
			if (s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && s.integrity() > 0f && reaches(p, s.blockPosition(), s.reactorCharge() / CAPACITY)) {
				return true;
			}
		}
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			if (e.suitId().equals(SUIT) && e.dimension() == p.level().dimension() && e.dock().isEmpty() && p.serverLevel().getEntity(e.sentry()) == null
					&& (e.charge() < 0 || reaches(p, e.pos(), e.charge() / 100f))) {
				return true;
			}
		}
		for (var e : com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(p.serverLevel()).platformsFor(p.getUUID(), p.level().dimension())) {
			if (e.pieceMask() == 15 && e.suitId().equals(SUIT) && e.ownedBy(p.getUUID()) && e.suitIntegrity() > 0f && reaches(p, e.blockPos(), e.suitEnergy() / CAPACITY)) {
				return true;
			}
		}
		return StorageCall.here(p).stream().anyMatch(n -> n.whole() && SUIT.equals(n.suitId()) && n.integrity() > 0f && reaches(p, n.at().pos(), n.charge()));
	}

	private static final float CAPACITY = Math.max(1f, com.projecthero.mod.ironman.IronManEnergy.capacity(SUIT));

	private static boolean reaches(ServerPlayer p, BlockPos from, float charge) {
		return charge >= com.projecthero.mod.ironman.suit.EraThree.callCost(Math.sqrt(from.distSqr(p.blockPosition())));
	}

	/** The Mk XVI to him, over the inner suit. False: he wears one, or one is on its way. */
	public static boolean summon(ServerPlayer p) {
		if (!Extremis.active(p) || IronManArmor.wearingAnyIronMan(p) || onItsWay(p)) {
			return false;
		}
		Undersheath.set(p, true);
		call(p);
		return true;
	}

	private static void call(ServerPlayer p) {
		if (carried(p)) {
			remember(p, true, null, 0);
			IronManSuitUpManager.beginSuitUp(p, SUIT); // straight on, not built by hand
			return;
		}
		IronManSentryEntity stands = null;
		for (IronManSentryEntity s : sentries(p)) {
			if (s.phase() == IronManSentryEntity.PHASE_IDLE && (stands == null || s.distanceToSqr(p) < stands.distanceToSqr(p))) {
				stands = s;
			}
		}
		if (stands != null) {
			BOXED.remove(stands.getUUID());
			remember(p, false, GlobalPos.of(p.level().dimension(), stands.blockPosition()), stands);
		} else {
			p.removeAttached(FROM); // (off a platform it remembers its own way home)
			for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
				if (e.suitId().equals(SUIT) && e.dimension() == p.level().dimension() && e.dock().isEmpty()) {
					p.setAttached(FROM, new From(false, false, GlobalPos.of(e.dimension(), e.pos()), 0f, IronManSentryEntity.REGULAR, p.level().getGameTime()));
				}
			}
		}
		StoredSuits.Note chest = stands != null ? null : StorageCall.here(p).stream().filter(n -> n.whole() && SUIT.equals(n.suitId())).findFirst().orElse(null);
		SuitErrands.send(p, SUIT, null);
		if (chest != null && StorageCall.leaving(p, SUIT)) {
			p.setAttached(FROM, new From(false, true, chest.at(), 0f, IronManSentryEntity.REGULAR, p.level().getGameTime()));
		}
	}

	private static void remember(ServerPlayer p, boolean carried, GlobalPos at, IronManSentryEntity s) {
		p.setAttached(FROM, new From(carried, false, at, s.getYRot(), s.mode(), p.level().getGameTime()));
	}

	private static void remember(ServerPlayer p, boolean carried, GlobalPos at, int mode) {
		p.setAttached(FROM, new From(carried, false, at == null ? GlobalPos.of(p.level().dimension(), p.blockPosition()) : at, 0f, mode, p.level().getGameTime()));
	}

	private static List<? extends IronManSentryEntity> sentries(ServerPlayer p) {
		return p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				s -> s.isOwner(p) && !s.isRemoved() && s.pieceCount() > 0 && SUIT.equals(s.suitId()));
	}

	private static boolean carried(ServerPlayer p) {
		int mask = 0;
		for (ItemStack st : p.getInventory().items) {
			if (st.getItem() instanceof IronManArmorItem a && SUIT.equals(a.suitId())) {
				mask |= 1 << a.getType().ordinal();
			}
		}
		return Integer.bitCount(mask) == 4;
	}

	/** Off him to a free Suit Platform of his; with none, back where it came from, else his pack. The inner suit stays. */
	public static void back(ServerPlayer p) {
		if (IronManSuitUpManager.inTransition(p) || LEAVING.containsKey(p.getUUID())) {
			return;
		}
		if (!IronManSentryEntity.canLeave(p)) {
			Extremis.say(p, "land");
			return;
		}
		Undersheath.set(p, true);
		From f = p.getAttached(FROM);
		BlockPos dock = IronManSentryEntity.dock(p.serverLevel(), p, SUIT);
		if (dock != null && IronManArmor.wearingFullSuit(p, SUIT)
				&& com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(p.serverLevel()).at(p.serverLevel(), dock).filter(e -> e.ownedBy(p.getUUID())).isPresent()) {
			p.removeAttached(FROM);
			sendHome(p, SUIT, dock);
			return;
		}
		if (f != null && f.carried() || !IronManArmor.wearingFullSuit(p, SUIT)) {
			p.removeAttached(FROM);
			IronManSuitUpManager.beginSuitDown(p, SUIT);
			return;
		}
		boolean here = f != null && f.spot().dimension() == p.level().dimension();
		BlockPos to = here ? f.spot().pos() : dock;
		if (to == null) {
			p.removeAttached(FROM);
			IronManSuitUpManager.beginSuitDown(p, SUIT);
		} else {
			LEAVING.put(p.getUUID(), new Leaving(SUIT, to, !here, f, p.level().getGameTime()));
			com.projecthero.mod.ironman.entity.SentryLend.ticket(p.serverLevel(), to);
			leave(p);
		}
	}

	/** The whole suit he wears to the platform at {@code dock}, piece by piece, as soon as the land there is loaded. */
	static void sendHome(ServerPlayer p, String suitId, BlockPos dock) {
		LEAVING.put(p.getUUID(), new Leaving(suitId, dock, true, null, p.level().getGameTime()));
		com.projecthero.mod.ironman.entity.SentryLend.ticket(p.serverLevel(), dock);
		leave(p);
	}

	/** v0.18.11 (user): it comes off him piece by piece, and the pieces fly back and put it together where it came from. */
	private static void leave(ServerPlayer p) {
		Leaving l = LEAVING.get(p.getUUID());
		if (l == null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		if (!p.isAlive() || !IronManArmor.wearingFullSuit(p, l.suit()) || !IronManSentryEntity.canLeave(p) || ExtremisPlates.running(p)) {
			LEAVING.remove(p.getUUID()); // he flew off, or took something off: it stays on
			return;
		}
		boolean ready = IronManSentryEntity.landReady(level, Vec3.atCenterOf(l.to()));
		if (!ready && level.getGameTime() - l.since() < LAND_TICKS) {
			return;
		}
		LEAVING.remove(p.getUUID());
		Vec3 home = ready ? home(level, l) : null;
		if (home != null) {
			From f = l.from();
			boolean box = f != null && f.box();
			com.projecthero.mod.ironman.IronManSuitTicker.shutDownAllSystems(p, com.projecthero.mod.ironman.TonyStark.state(p), com.projecthero.mod.ironman.suit.IronManSuits.byId(l.suit()));
			IronManSentryEntity s = IronManSentryEntity.homeInParts(p, home, f == null || box ? p.getYRot() : f.yaw(), f == null ? IronManSentryEntity.REGULAR : f.mode(), l.rack() ? l.to() : null);
			if (s != null) {
				p.removeAttached(FROM);
				if (box) {
					BOXED.put(s.getUUID(), f.spot());
				}
				return;
			}
		}
		if (SUIT.equals(l.suit())) {
			ExtremisPlates.home(p, Vec3.atCenterOf(l.to()).subtract(p.position()));
		} else if (com.projecthero.mod.ironman.entity.SentrySend.kind(l.suit())) {
			IronManSentryEntity.sendOff(p, null, false); // shut in: whole, as it always went
		} else {
			p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.micro_repeaters.sealed_in", EraThreeCall.name(l.suit()))
					.withStyle(net.minecraft.ChatFormatting.RED), true); // it stays on
		}
	}

	/** Where it is put together: its old place, beside its chest, or in front of its platform; null = there is no room. */
	private static Vec3 home(ServerLevel level, Leaving l) {
		if (l.rack()) {
			return EveryMark.before(level, l.to());
		}
		if (l.from() != null && l.from().box()) {
			BlockPos beside = beside(level, l.to());
			return beside == null ? null : Vec3.atBottomCenterOf(beside);
		}
		for (double up : new double[] { 0, 0.5, 1 }) {
			Vec3 at = Vec3.atBottomCenterOf(l.to()).add(0, up, 0);
			if (IronManSentryEntity.roomAt(level, at)) {
				return at;
			}
		}
		return null;
	}

	/** All 77 pieces are off him: at {@code at} it is one suit again and goes where it came from. */
	static void depart(ServerPlayer p, Vec3 at) {
		From f = p.getAttached(FROM);
		p.removeAttached(FROM);
		boolean whole = IronManArmor.wearingFullSuit(p, SUIT);
		BlockPos beside = whole && f != null && f.box() && f.spot().dimension() == p.level().dimension() ? beside(p.serverLevel(), f.spot().pos()) : null;
		if (beside != null) {
			IronManSentryEntity s = IronManSentryEntity.sendApart(p, at, SentryDuty.back(beside, 0f, IronManSentryEntity.REGULAR));
			BOXED.put(s.getUUID(), f.spot());
		} else if (whole && f != null && !f.carried() && !f.box() && f.spot().dimension() == p.level().dimension()) {
			IronManSentryEntity.sendApart(p, at, SentryDuty.back(f.spot().pos(), f.yaw(), f.mode()));
		} else if (whole && (f == null || !f.carried()) && IronManSentryEntity.dock(p.serverLevel(), p, SUIT) != null) {
			IronManSentryEntity.sendApart(p, at, null);
		} else {
			ExtremisPlates.stow(p);
		}
	}

	/** Room to stand beside a container, else on it; null = none. (Its land not loaded: beside it, it will find out.) */
	private static BlockPos beside(ServerLevel level, BlockPos box) {
		if (!level.isLoaded(box)) {
			return box.above();
		}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (IronManSentryEntity.roomAt(level, Vec3.atBottomCenterOf(box.relative(d))) && !level.getBlockState(box.relative(d).below()).getCollisionShape(level, box.relative(d).below()).isEmpty()) {
				return box.relative(d);
			}
		}
		return IronManSentryEntity.roomAt(level, Vec3.atBottomCenterOf(box.above())) ? box.above() : null;
	}

	/** Those that are back beside their chest go into it. (After a restart one simply stands beside it.) */
	private static void intoBoxes(ServerPlayer p) {
		if (BOXED.isEmpty()) {
			return;
		}
		for (Map.Entry<UUID, GlobalPos> e : List.copyOf(BOXED.entrySet())) {
			if (!(p.serverLevel().getEntity(e.getKey()) instanceof IronManSentryEntity s) || !s.isOwner(p) || s.duty() != null || s.phase() != IronManSentryEntity.PHASE_IDLE) {
				continue; // (still stepping off him, or on its way)
			}
			BlockPos box = e.getValue().pos();
			if (e.getValue().dimension() == s.level().dimension() && s.blockPosition().distSqr(box) <= 9) {
				BOXED.remove(e.getKey());
				for (ItemStack st : s.packIntoCrate()) {
					StorageCall.giveBack(p.serverLevel(), box, p.getUUID(), st);
				}
			}
		}
	}

	// ------------------------------------------------------------------ Armour Split

	/** The outer armour steps off and fights beside him. */
	public static boolean split(ServerPlayer p) {
		if (!IronManArmor.wearingFullSuit(p, SUIT) || IronManSuitUpManager.inTransition(p)) {
			return false;
		}
		if (!IronManSentryEntity.canLeave(p)) {
			Extremis.say(p, "land");
			return false;
		}
		Undersheath.set(p, true);
		IronManSentryEntity s = IronManSentryEntity.sendOff(p, null, true);
		SPLITS.put(p.getUUID(), new Split(s.getUUID(), p.level().getGameTime() + SPLIT_TICKS));
		return true;
	}

	public static boolean isSplit(ServerPlayer p) {
		return SPLITS.containsKey(p.getUUID());
	}

	/** Its time is up (or the link is cut): it comes back onto him. */
	private static void together(ServerPlayer p) {
		Split s = SPLITS.remove(p.getUUID());
		if (s == null || !(p.serverLevel().getEntity(s.sentry()) instanceof IronManSentryEntity e) || e.isRemoved() || e.integrity() <= 0f || e.wrecked()) {
			Extremis.say(p, "split_lost");
		} else if (Extremis.active(p) && !IronManArmor.wearingAnyIronMan(p)) {
			if (!com.projecthero.mod.ironman.suit.MicroRepeaterCall.plates(p, e)) {
				e.callTo(p, 0f);
			}
		} // (cut: it stays beside him as a suit in Sentry Mode)
	}
}
