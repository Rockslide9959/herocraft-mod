package com.projecthero.mod.ironman.extremis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCatch;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySendHome;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManMark8Call;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "with extremis player should be able to call every armour to their location, every single one, it should be able to also send
 * every single armour back to its suit platform"): the ways of travelling that only the virus knows, one for each kind of suit.
 *
 * <ul>
 *   <li><b>Mk I to V</b>: apart where they stand and over in pieces ({@link MicroRepeaterCall}).</li>
 *   <li><b>Hulkbuster I</b>: Veronica's own pods, without the Uplink: one takes it up, the next builds it round him.</li>
 *   <li><b>Hulkbuster V2</b> and <b>Mk XVII to XX</b>: {@link SuitCarrierEntity}.</li>
 * </ul>
 */
public final class EveryMark {
	private static final int LOAD_TICKS = 200, POD_TICKS = 600;
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	private enum Job { CALL, HOME, FROM_ORBIT }

	/** Something that waits for land to load. {@code entity}: the standing suit, or the orbit slot. */
	private record Wait(Job job, UUID entity, String suitId, BlockPos pos, BlockPos dock, long since) {
	}

	/** The Hulkbuster I on its way up; then it is built round its owner. */
	private record Pod(UUID slot, long since) {
	}

	/** Ids, places and numbers only; cleared in {@code ServerStateReset}. */
	private static final Map<UUID, List<Wait>> WAITS = new HashMap<>();
	private static final Map<UUID, Pod> PODS = new HashMap<>();
	/** Worn nanotech suits flowing into their unit, to go home from there. */
	private static final Map<UUID, BlockPos> FOLDS = new HashMap<>();

	private EveryMark() {
	}

	public static void clearSessionState() {
		WAITS.clear();
		PODS.clear();
		FOLDS.clear();
	}

	/** Platforms that somebody's suit is about to set off for. */
	public static List<BlockPos> docks() {
		List<BlockPos> out = new ArrayList<>(FOLDS.values());
		WAITS.values().forEach(l -> l.stream().filter(w -> w.dock() != null).forEach(w -> out.add(w.dock())));
		return out;
	}

	/** Is the suit that is folding into {@code p}'s chest unit on its way home from there? */
	public static boolean homeward(ServerPlayer p) {
		return FOLDS.containsKey(p.getUUID());
	}

	static void forget(ServerPlayer p) {
		WAITS.remove(p.getUUID());
		PODS.remove(p.getUUID());
		FOLDS.remove(p.getUUID());
	}

	/** May the virus in {@code p} call {@code suitId} and send it home? Every suit there is. */
	public static boolean byVirus(Player p, String suitId) {
		return suitId != null && IronManSuits.byId(suitId) != null && Extremis.active(p);
	}

	/** The kinds that travel in no other way than those of this class. */
	public static boolean ownWay(String suitId) {
		return IronManEraOne.isEraOne(suitId) || carried(suitId) || HulkbusterCrate.SUIT_ID.equals(suitId);
	}

	/** Those a {@link SuitCarrierEntity} brings. */
	private static boolean carried(String suitId) {
		return EraFour.nano(suitId) || EraThree.HULKBUSTER.equals(suitId);
	}

	/** Is one of those on its way to {@code p}? */
	public static boolean coming(ServerPlayer p) {
		if (PODS.containsKey(p.getUUID()) || WAITS.getOrDefault(p.getUUID(), List.of()).stream().anyMatch(w -> w.job() == Job.CALL)) {
			return true;
		}
		return SuitSpots.get(p.server).of(p.getUUID()).stream().anyMatch(s -> s.carried() && s.dock().isEmpty() && s.at().dimension() == p.level().dimension());
	}

	private static boolean say(ServerPlayer p, ChatFormatting colour, String key, String suitId) {
		p.displayClientMessage(Component.translatable(key, EraThreeCall.name(suitId)).withStyle(colour), true);
		return false;
	}

	private static boolean busy(ServerPlayer p, String suitId) {
		return say(p, ChatFormatting.RED, "message.projecthero.ironman.suit_duty.busy", suitId);
	}

	// ------------------------------------------------------------------ Mk I to V, standing

	/** Four pieces put together standing, as after an eject; no room anywhere near: to their owner. */
	public static void stand(ServerPlayer p, List<ItemStack> pieces, Vec3 at, float yaw) {
		ServerLevel level = p.serverLevel();
		for (double down : new double[] { 0.9, 0.3, 1.5, 0 }) {
			Vec3 feet = at.subtract(0, down, 0);
			if (level.isPositionEntityTicking(BlockPos.containing(feet)) && IronManSentryEntity.roomAt(level, feet)) {
				standAt(level, p.getUUID(), pieces, feet, yaw);
				return;
			}
		}
		pieces.forEach(s -> IronManSuitUpManager.giveBack(p, s));
	}

	private static void standAt(ServerLevel level, UUID owner, List<ItemStack> pieces, Vec3 feet, float yaw) {
		NonNullList<ItemStack> slots = NonNullList.withSize(4, ItemStack.EMPTY);
		for (ItemStack s : pieces) {
			if (s.getItem() instanceof IronManArmorItem a) {
				slots.set(com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType()), s);
			}
		}
		StandingSuitEntity.spawn(level, feet, yaw, owner, slots);
	}

	private static StandingSuitEntity standing(ServerPlayer p, String suitId) {
		StandingSuitEntity best = null;
		for (StandingSuitEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(StandingSuitEntity.class), s -> s.free(p) && suitId.equals(s.suitId()))) {
			best = best == null || s.distanceToSqr(p) < best.distanceToSqr(p) ? s : best;
		}
		return best;
	}

	/** One whose land isn't loaded, or null. */
	private static SuitSpots.Spot farAway(ServerPlayer p, String suitId) {
		for (SuitSpots.Spot s : SuitSpots.get(p.server).of(p.getUUID())) {
			if (!s.carried() && s.suitId().equals(suitId) && s.at().dimension() == p.level().dimension() && p.serverLevel().getEntity(s.entity()) == null) {
				return s;
			}
		}
		return null;
	}

	/** The called Mk I to V that stands somewhere: null = none does; else whether it comes (a line has said why not). */
	public static Boolean callStanding(ServerPlayer p, String suitId) {
		if (!IronManEraOne.isEraOne(suitId) || !Extremis.active(p)) {
			return null;
		}
		StandingSuitEntity s = standing(p, suitId);
		if (s != null) {
			return MicroRepeaterCall.callStanding(p, s);
		}
		SuitSpots.Spot far = farAway(p, suitId);
		if (far == null) {
			return null;
		}
		await(p, new Wait(Job.CALL, far.entity(), suitId, far.at().pos(), null, p.level().getGameTime()));
		say(p, ChatFormatting.AQUA, "message.projecthero.ironman.suit_duty.coming", suitId);
		return true;
	}

	private static void await(ServerPlayer p, Wait w) {
		SentryLend.ticket(p.serverLevel(), w.pos());
		if (w.dock() != null) {
			SentryLend.ticket(p.serverLevel(), w.dock());
		}
		WAITS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(w);
	}

	// ------------------------------------------------------------------ setting off to him

	/** {@code s} stands ready (or has just come out of a chest) and costs {@code cost} of its charge: over to {@code p}, its own way. */
	public static boolean setOff(ServerPlayer p, IronManSentryEntity s, float cost) {
		String id = s.suitId();
		if (IronManEraOne.isEraOne(id)) {
			return MicroRepeaterCall.callSentry(p, s);
		}
		float left = Math.max(0f, s.reactorCharge() - IronManEnergy.capacity(id) * cost);
		if (HulkbusterCrate.SUIT_ID.equals(id)) {
			HulkbusterOrbit orbit = HulkbusterOrbit.get(p.server);
			HulkbusterOrbit.Slot slot = orbit.slot(HulkbusterOrbit.linkOf(s.stack(1)));
			if (slot == null || slot.inOrbit || !slot.suit.equals(id)) {
				slot = orbit.open(p.getUUID(), id);
				s.linkTo(slot.id);
			}
			if (HulkbusterPodEntity.callRecall(p, s) == null) {
				return busy(p, id);
			}
			s.setEnergy(left);
			PODS.put(p.getUUID(), new Pod(slot.id, p.level().getGameTime()));
			return true;
		}
		if (EraThree.HULKBUSTER.equals(id) && SentryCatch.falling(p) && HulkbusterCall.catches(s.distanceTo(p))) {
			EraThreeCall.bring(p, s); // (no time for the show: it is round him before the ground is)
			return true;
		}
		float integrity = s.integrity(), yaw = s.getYRot();
		Vec3 feet = s.position();
		List<ItemStack> pieces = s.packIntoCrate();
		pieces.forEach(st -> IronManEnergy.stampStack(st, left, integrity));
		SuitCarrierEntity.send(p.serverLevel(), p.getUUID(), pieces, feet, yaw, null, false);
		return true;
	}

	/** Straight off its platform: null = not one of those, or it has to be lifted off first. */
	public static Boolean offRack(ServerPlayer p, ServerLevel level, BlockPos pos, IronManSuitPlatformBlockEntity be, String suitId, float cost) {
		if (!carried(suitId) || EraThree.HULKBUSTER.equals(suitId) && SentryCatch.falling(p)) {
			return null;
		}
		if (be.locked() || be.intaking() || be.owner().isPresent() && !be.owner().get().equals(p.getUUID())) {
			return busy(p, suitId);
		}
		float integrity = be.suitIntegrity(), left = Math.max(0f, be.suitEnergy() - IronManEnergy.capacity(suitId) * cost);
		if (be.owner().isEmpty()) {
			be.bindTo(p.getUUID());
		}
		List<ItemStack> pieces = new ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			ItemStack st = be.takePieceStack(suitId, t);
			IronManPlatformReturn.tagHome(st, level, pos);
			IronManEnergy.stampStack(st, left, integrity);
			pieces.add(st);
		}
		var state = level.getBlockState(pos);
		float yaw = state.hasProperty(IronManSuitPlatformBlock.FACING) ? state.getValue(IronManSuitPlatformBlock.FACING).toYRot() : p.getYRot();
		SuitCarrierEntity.send(level, p.getUUID(), pieces, stage(level, pos, suitId), yaw, null, false);
		return true;
	}

	/** One of the Hulkbusters down from orbit, without its Uplink. */
	public static boolean fromOrbit(ServerPlayer p, String suitId) {
		HulkbusterOrbit.Slot slot = slot(p, suitId);
		if (slot == null || IronManSuitUpManager.inTransition(p)) {
			return false;
		}
		if (com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(p.server)) {
			return say(p, ChatFormatting.RED, "message.projecthero.ironman.hb_crate.unreachable", suitId);
		}
		return EraThree.HULKBUSTER.equals(suitId) ? HulkbusterUplink.callDown(p, slot) : HulkbusterCrate.buildInAir(p, slot);
	}

	private static HulkbusterOrbit.Slot slot(ServerPlayer p, String suitId) {
		return HulkbusterOrbit.get(p.server).all().stream().filter(s -> s.inOrbit && p.getUUID().equals(s.owner) && s.suit.equals(suitId)).findFirst().orElse(null);
	}

	// ------------------------------------------------------------------ home

	private static BlockPos dock(ServerPlayer p, String suitId) {
		BlockPos dock = IronManSentryEntity.dock(p.serverLevel(), p, suitId);
		if (dock == null) {
			SentrySendHome.tell(p, "no_platform", suitId);
		}
		return dock; // (never one from docks(): SentrySendHome leaves those out)
	}

	/** The whole suit he wears, home to a platform. */
	public static boolean sendWorn(ServerPlayer p, String suitId) {
		if (Extremis.SUIT.equals(suitId)) {
			ExtremisCall.back(p);
			return true;
		}
		BlockPos dock = dock(p, suitId);
		if (dock == null) {
			return false;
		}
		if (HulkbusterCrate.SUIT_ID.equals(suitId)) {
			return IronManMark8Call.sendHome(p, IronManSuits.byId(suitId), dock);
		}
		if (EraThree.HULKBUSTER.equals(suitId)) {
			HulkbusterAssembly.startDownHome(p, dock);
			return true;
		}
		if (EraFour.nano(suitId)) {
			if (!EraFourUnit.fold(p)) {
				return false;
			}
			FOLDS.put(p.getUUID(), dock);
			return true;
		}
		if (MicroRepeaterCall.travels(suitId)) {
			ExtremisCall.sendHome(p, suitId, dock);
		} else {
			IronManSentryEntity.sendOff(p, null, false);
		}
		return true;
	}

	/** The big pieces have all lifted off {@code p}: they cross over and join up on the platform at {@code dock}. */
	public static void heavyHome(ServerPlayer p, BlockPos dock) {
		SuitCarrierEntity.send(p.serverLevel(), p.getUUID(), HulkbusterUplink.offHim(p), p.position(), p.yBodyRot, dock, true);
	}

	/** The nanotech suit folded away on his chest. */
	public static boolean sendUnit(ServerPlayer p, String suitId) {
		BlockPos dock = dock(p, suitId);
		return dock != null && unitHome(p, dock);
	}

	private static boolean unitHome(ServerPlayer p, BlockPos dock) {
		List<ItemStack> pieces = EraFourUnit.has(p) ? EraFourUnit.take(p) : NanoUnit.has(p) ? NanoUnit.take(p) : List.of();
		if (pieces.isEmpty()) {
			return false;
		}
		SuitCarrierEntity.send(p.serverLevel(), p.getUUID(), pieces, p.position(), p.yBodyRot, dock, true);
		return true;
	}

	/** One that waits in orbit. */
	public static boolean sendFromOrbit(ServerPlayer p, String suitId) {
		HulkbusterOrbit.Slot slot = slot(p, suitId);
		BlockPos dock = slot == null ? null : dock(p, suitId);
		if (dock == null) {
			return false;
		}
		if (EraThree.HULKBUSTER.equals(suitId)) {
			SuitCarrierEntity.send(p.serverLevel(), p.getUUID(), HulkbusterOrbit.get(p.server).takeDown(slot), p.position(), p.getYRot(), dock, true);
		} else {
			await(p, new Wait(Job.FROM_ORBIT, slot.id, suitId, dock, dock, p.level().getGameTime()));
		}
		return true;
	}

	/** One that stands somewhere: a Mk I to V in pieces, the Hulkbuster V2 in its big ones. Null = not one of those: it flies as it always did. */
	public static Boolean sendStanding(ServerPlayer p, String suitId) {
		if (IronManEraOne.isEraOne(suitId)) {
			StandingSuitEntity s = standing(p, suitId);
			SuitSpots.Spot far = s == null ? farAway(p, suitId) : null;
			if (s == null && far == null) {
				return null;
			}
			BlockPos dock = dock(p, suitId);
			if (dock == null) {
				return false;
			}
			await(p, new Wait(Job.HOME, s == null ? far.entity() : s.getUUID(), suitId, s == null ? far.at().pos() : s.blockPosition(), dock, p.level().getGameTime()));
			return true;
		}
		if (!EraThree.HULKBUSTER.equals(suitId)) {
			return null;
		}
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved()
				&& suitId.equals(s.suitId()) && s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && s.fall() == null && s.integrity() > 0f && s.pieceCount() == 4)) {
			BlockPos dock = dock(p, suitId);
			if (dock == null) {
				return false;
			}
			Vec3 feet = s.position();
			float yaw = s.getYRot();
			SuitCarrierEntity.send(p.serverLevel(), p.getUUID(), s.packIntoCrate(), feet, yaw, dock, false);
			return true;
		}
		return null;
	}

	/** The Hulkbuster I loose in his pack: it stands together near him and flies home. */
	public static boolean sendFromPack(ServerPlayer p, String suitId) {
		Vec3 spot = HulkbusterCall.openSpot(p, p.serverLevel());
		BlockPos dock = dock(p, suitId);
		if (dock == null) {
			return false;
		}
		if (spot == null) {
			HulkbusterAssembly.noRoom(p);
			return false;
		}
		ItemStack[] found = new ItemStack[4];
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem a && suitId.equals(a.suitId())) {
				found[com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType())] = s;
			}
		}
		List<ItemStack> pieces = new ArrayList<>();
		for (ItemStack s : found) {
			if (s == null) {
				return false;
			}
		}
		for (ItemStack s : found) {
			pieces.add(s.split(1));
		}
		p.getInventory().setChanged();
		flyHome(p, suitId, pieces, spot, dock);
		return true;
	}

	private static void flyHome(ServerPlayer p, String suitId, List<ItemStack> pieces, Vec3 at, BlockPos dock) {
		IronManSentryEntity s = IronManSentryEntity.standInCrate(p.serverLevel(), p.getUUID(), suitId, pieces, at, p.getYRot(),
				IronManEnergy.stackIntegrity(pieces.get(0), suitId));
		s.setCrated(false);
		s.setEnergy(s.reactorCharge());
		s.flyHome(dock);
	}

	/** Where {@code suitId} stands before the platform at {@code dock} while it comes together or apart; no room there: on top of it. */
	static Vec3 stage(ServerLevel level, BlockPos dock, String suitId) {
		Vec3 top = Vec3.atBottomCenterOf(dock.above());
		if (!EraThree.HULKBUSTER.equals(suitId)) {
			Vec3 at = before(level, dock);
			return at == null ? top : at;
		}
		var state = level.getBlockState(dock);
		Direction f = state.hasProperty(IronManSuitPlatformBlock.FACING) ? state.getValue(IronManSuitPlatformBlock.FACING) : Direction.NORTH;
		Vec3 at = new Vec3(dock.getX() + 0.5 + f.getStepX() * 1.8, dock.getY() + 0.02, dock.getZ() + 0.5 + f.getStepZ() * 1.8);
		return HulkbusterAssembly.fitsAt(level, at) ? at : top;
	}

	/** In front of the platform at {@code dock}, where a suit is put together before it steps on; null = no room. */
	static Vec3 before(ServerLevel level, BlockPos dock) {
		var state = level.getBlockState(dock);
		Direction facing = state.hasProperty(IronManSuitPlatformBlock.FACING) ? state.getValue(IronManSuitPlatformBlock.FACING) : Direction.NORTH;
		for (double d : new double[] { 1.1, 1.6, 0 }) {
			Vec3 at = new Vec3(dock.getX() + 0.5 + facing.getStepX() * d, dock.getY() + (d > 0 ? 0.02 : 0.3), dock.getZ() + 0.5 + facing.getStepZ() * d);
			if (IronManSentryEntity.roomAt(level, at)) {
				return at;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ every tick

	/** From {@link Extremis}, for every player; public for the gametests. */
	public static void tick(ServerPlayer p) {
		UUID me = p.getUUID();
		if (WAITS.containsKey(me)) {
			List<Wait> all = WAITS.get(me);
			for (Wait w : List.copyOf(all)) {
				if (over(p, w)) {
					all.remove(w);
				}
			}
			if (all.isEmpty()) {
				WAITS.remove(me);
			}
		}
		Pod pod = PODS.get(me);
		if (pod != null) {
			HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(p.server).slot(pod.slot());
			boolean late = p.level().getGameTime() - pod.since() > POD_TICKS;
			if (slot == null || !p.isAlive() || late) {
				PODS.remove(me);
			} else if (slot.inOrbit && !IronManSuitUpManager.inTransition(p)) {
				PODS.remove(me);
				if (Extremis.active(p)) {
					HulkbusterCrate.buildInAir(p, slot); // (it can't: it waits up there, the menu says so)
				}
			}
		}
		BlockPos dock = FOLDS.get(me);
		if (dock != null && !EraFourUnit.running(p)) {
			FOLDS.remove(me);
			if (EraFourUnit.has(p)) {
				unitHome(p, dock);
			}
		}
		if ((p.tickCount + p.getId()) % 20 == 0 && TonyStark.hasPower(p)) {
			settle(p);
			wake(p);
		}
	}

	/** True once it is done, or given up. */
	private static boolean over(ServerPlayer p, Wait w) {
		ServerLevel level = p.serverLevel();
		long waited = level.getGameTime() - w.since();
		if (!p.isAlive() || !Extremis.active(p)) {
			return true;
		}
		if (w.job() == Job.FROM_ORBIT) {
			HulkbusterOrbit orbit = HulkbusterOrbit.get(p.server);
			HulkbusterOrbit.Slot slot = orbit.slot(w.entity());
			if (slot == null || !slot.inOrbit) {
				return true;
			}
			if (IronManSentryEntity.landReady(level, Vec3.atCenterOf(w.dock()))) {
				Vec3 up = Vec3.atBottomCenterOf(w.dock().above());
				for (int i = 0; i < 24 && IronManSentryEntity.roomAt(level, up.add(0, 4, 0)); i++) {
					up = up.add(0, 1, 0); // out of the sky, or from under the roof
				}
				flyHome(p, w.suitId(), orbit.takeDown(slot), up, w.dock());
				return true;
			}
		} else if (level.getEntity(w.entity()) instanceof StandingSuitEntity s && level.isPositionEntityTicking(s.blockPosition())) {
			if (!s.free(p)) {
				busy(p, w.suitId());
				return true;
			}
			if (w.job() == Job.CALL) {
				MicroRepeaterCall.callStanding(p, s);
				return true;
			}
			if (IronManSentryEntity.landReady(level, Vec3.atCenterOf(w.dock()))) {
				Vec3 home = before(level, w.dock());
				var state = level.getBlockState(w.dock());
				float yaw = state.hasProperty(IronManSuitPlatformBlock.FACING) ? state.getValue(IronManSuitPlatformBlock.FACING).toYRot() : s.getYRot();
				if (home == null || !IronManSentryEntity.homeInParts(p, s, home, yaw, w.dock())) {
					say(p, ChatFormatting.RED, "message.projecthero.micro_repeaters.sealed_in", w.suitId());
				}
				return true;
			}
		}
		if (waited > LOAD_TICKS) {
			SentrySendHome.tell(p, "lost", w.suitId());
			return true;
		}
		if (waited % 40 == 39) {
			SentryLend.ticket(level, w.pos());
		}
		return false;
	}

	/** A Mk I to V has no Sentry Mode: one whose platform was taken stands there as after an eject. */
	private static void settle(ServerPlayer p) {
		for (IronManSentryEntity s : p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved() && s.tickCount > 20
				&& IronManEraOne.isEraOne(s.suitId()) && s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && !s.crated() && s.pieceCount() == 4 && s.onGround())) {
			Vec3 feet = s.position();
			float yaw = s.getYRot();
			standAt(p.serverLevel(), p.getUUID(), s.packIntoCrate(), feet, yaw);
		}
	}

	/** Carriers that lie in land nobody loads (the server stopped meanwhile) go on; notes of what is gone are dropped. */
	private static void wake(ServerPlayer p) {
		SuitSpots spots = SuitSpots.get(p.server);
		for (SuitSpots.Spot s : spots.of(p.getUUID())) {
			ServerLevel level = p.server.getLevel(s.at().dimension());
			if (level == null || level.getEntity(s.entity()) != null) {
				continue;
			}
			BlockPos pos = s.at().pos();
			if (level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(new ChunkPos(pos).toLong())) {
				spots.remove(s.entity());
			} else if (s.carried()) {
				SentryLend.ticket(level, pos);
			}
		}
	}
}
