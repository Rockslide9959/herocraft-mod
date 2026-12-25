package com.projecthero.mod.ironman.gantry;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.4: the state of one Stark Gantry Floor tile. Only the <b>centre</b> tile of a running gantry uses it: it owns the
 * sequence (server-timed off {@link GantryTimeline}, synced to every watching client for the renderer) and the
 * <b>floor buffer</b> -- the suit pieces that are "inside the floor" between the Suit Platform and the wearer.
 *
 * <p>No-loss / no-dupe rule, same as every other suit transfer in the mod: a piece is always in exactly one place.
 * Putting a suit on moves the whole suit platform -> buffer in one tick when it starts, then each piece buffer -> armour
 * slot in one tick when its arm reaches the body. Taking it off moves each piece armour slot -> buffer in one tick, and
 * the buffer -> a Suit Platform when it ends. However a sequence stops (sneak, death, logout, walking off, a tile or
 * the source platform broken, the chunk unloading), whatever is still in the buffer goes back to a Suit Platform
 * ({@link #flushBuffer}), else to the wearer's inventory, else drops here. The buffer is saved with the chunk; the
 * sequence itself is not, so a reloaded centre just flushes its buffer and closes its hatches.
 *
 * <p>v0.15.9: a suit can also come out of (and go back into) the wearer's pack ({@link #toPack}), and "Swap Suit" runs
 * a taking-off and a putting-on back to back ({@link #continueSwap}) -- the same no-loss / no-dupe rules throughout.
 */
public class StarkGantryFloorBlockEntity extends BlockEntity {
	public static final int MODE_NONE = 0;
	public static final int MODE_EQUIP = 1;
	public static final int MODE_UNEQUIP = 2;
	/** v0.18.11: the suit comes off while its wearer walks along the strip in front of the gantry ({@link WalkOff}). */
	public static final int MODE_WALK = 3;
	/** Boots, legs, chest, helmet (rack slots: 0 HEAD, 1 CHEST, 2 LEGS, 3 FEET -- the Suit Platform's layout). */
	static final int[] ORDER = { 3, 2, 1, 0 };

	/**
	 * v0.15.5, CLIENT side only: the running sequence each player entity id is standing in (filled from the synced
	 * update tag), so the armour renderer can draw a suit part-built and the pose can read the plan. Cleared on leaving
	 * a world ({@link #clearClient}).
	 */
	private static final java.util.Map<Integer, StarkGantryFloorBlockEntity> CLIENT_RUNNING = new java.util.concurrent.ConcurrentHashMap<>();

	/** CLIENT: the running gantry sequence the entity {@code entityId} stands in, or null. */
	public static StarkGantryFloorBlockEntity clientSequenceOf(Level level, int entityId) {
		StarkGantryFloorBlockEntity be = CLIENT_RUNNING.get(entityId);
		if (be == null) {
			return null;
		}
		if (be.isRemoved() || be.getLevel() != level || !be.running() || be.playerEntity != entityId) {
			CLIENT_RUNNING.remove(entityId, be);
			return null;
		}
		return be.mode == MODE_WALK ? null : be; // walking the suit off is a different sequence: clientWalkOf
	}

	/** CLIENT: the gantry taking entity {@code entityId}'s suit off as they walk along its strip, or null. */
	public static StarkGantryFloorBlockEntity clientWalkOf(Level level, int entityId) {
		StarkGantryFloorBlockEntity be = CLIENT_RUNNING.get(entityId);
		return be != null && be.mode == MODE_WALK && !be.isRemoved() && be.getLevel() == level && be.playerEntity == entityId ? be : null;
	}

	/** CLIENT: every walk-off running (entity id -> centre tile). */
	public static void clientWalks(java.util.function.BiConsumer<Integer, StarkGantryFloorBlockEntity> each) {
		CLIENT_RUNNING.forEach((id, be) -> {
			if (be.mode == MODE_WALK) {
				each.accept(id, be);
			}
		});
	}

	/**
	 * v0.15.15, CLIENT: is {@code player} standing in a gantry sequence with the faceplate off the helmet right now (lifted
	 * away while the suit comes off, or not yet fitted while it goes on)? Then the helmet HUD and the mob highlight are
	 * dark ({@link GantryTimeline#faceplateOn}). Always false server-side and outside a sequence.
	 */
	public static boolean visorDark(net.minecraft.world.entity.player.Player player) {
		if (player == null || player.level() == null || !player.level().isClientSide()) {
			return false;
		}
		if (com.projecthero.mod.ironman.suit.AttacheFilm.visorOff(player)) {
			return true; // v0.18.11: the Stark Attache's faceplate likewise
		}
		StarkGantryFloorBlockEntity walk = clientWalkOf(player.level(), player.getId());
		if (walk != null) {
			return walk.walk().age(WalkOff.HELM, walk.walkTime(0f)) >= 1f;
		}
		StarkGantryFloorBlockEntity be = clientSequenceOf(player.level(), player.getId());
		return be != null && !GantryTimeline.faceplateOn(be.plan(), be.frameAt(0f));
	}

	public static void clearClient() {
		CLIENT_RUNNING.clear();
	}

	private final NonNullList<ItemStack> buffer = NonNullList.withSize(4, ItemStack.EMPTY);
	/** The Suit Platform the suit came from (putting on) / goes to (taking off). Saved with the buffer. */
	private BlockPos platformPos;
	/** Whose suit the buffer holds -- pieces only ever go back to that player's (or an unowned) Suit Platform. Saved. */
	private UUID owner;
	/**
	 * v0.15.9: what the buffer holds belongs in the owner's pack first (a suit put on out of the pack, or a swapped-off
	 * suit with no platform in range to go to) rather than on a Suit Platform. Saved with the buffer.
	 */
	private boolean toPack;
	/**
	 * v0.16.7 (user) Era I: the buffer came out of a Suit Crate -- if the sequence is interrupted, what is left goes back
	 * into a new crate (handed to the owner, else dropped here), never loose. Saved with the buffer.
	 */
	private boolean toCrate;
	/**
	 * v0.15.9, "Swap Suit": while taking the worn suit off, the suit to put on next -- racked at {@link #swapPlatform}, or
	 * carried in the pack when that is null. Part of the running sequence, so (like it) never saved: a reload mid-swap
	 * just flushes the floor.
	 */
	private String swapSuit;
	private BlockPos swapPlatform;
	/** CLIENT: is this taking-off the first half of a swap? */
	private boolean swapSync;
	private boolean swapInSync;
	/**
	 * v0.15.9: set for the one {@link #begin} that continues a swap -- the putting-on starts {@link GantryTimeline#LEAD}
	 * frames in, with the floor already open, the lift up and the arms out, exactly where the taking-off left them.
	 */
	private boolean continuing;

	private int mode = MODE_NONE;
	private long start;
	private UUID playerId;
	private int playerEntity = -1;
	private float yaw;
	private String suit = "";
	private int[] slots = new int[0];
	private int doneMask;
	/** The walk-off: when each stage began and when he left the boots (ticks since {@link #start}; -1 = not yet). */
	private final int[] walkAt = new int[WalkOff.STAGES];
	private int walkOut = -1;
	/** Server: his integrity and hurt clock a tick ago (a hit ends the walk). */
	private float walkIntegrity;

	public StarkGantryFloorBlockEntity(BlockPos pos, BlockState state) {
		super(IronManBlocks.GANTRY_FLOOR_BE, pos, state);
	}

	// ---------------- reading (both sides) ----------------

	public int mode() { return mode; }
	public boolean running() { return mode != MODE_NONE; }
	public long start() { return start; }
	public int playerEntity() { return playerEntity; }
	public float yaw() { return yaw; }
	public int[] slots() { return slots; }
	public String suit() { return suit; }
	/** v0.15.5: the stage plan of the running sequence (which parts go on / come off, and when). */
	public GantryTimeline.Plan plan() { return GantryTimeline.plan(slots, suit, mode != MODE_UNEQUIP); } // v0.17.7: + the Hydro's dome stage

	/** Ticks into the running sequence ({@link GantryTimeline}'s clock; v0.18.11: on and off each have their own timetable). */
	public float frameAt(float partialTick) {
		return level == null ? 0f : Mth.clamp(level.getGameTime() + partialTick - start, 0f, plan().total());
	}

	/** The walk-off as it stands (both sides). */
	public WalkOff.State walk() {
		int mask = 0;
		for (int slot : slots) {
			mask |= 1 << slot;
		}
		return new WalkOff.State(walkAt, walkOut, mask, (mask & 1) != 0 && GantryTimeline.plan(slots, suit, false).dome());
	}

	/** Ticks since the walk-off began. */
	public float walkTime(float partialTick) {
		return level == null ? 0f : Math.max(0f, level.getGameTime() + partialTick - start);
	}

	/** How far along the strip {@code at} is, in tiles from the centre. */
	public double along(Vec3 at) {
		Vec3 o = standAt();
		Direction f = facing();
		return (at.x - o.x) * f.getStepX() + (at.z - o.z) * f.getStepZ();
	}

	/** How far to the right of the strip's middle line {@code at} is (looking along it). */
	public double beside(Vec3 at) {
		Vec3 o = standAt();
		Direction r = facing().getClockWise();
		return (at.x - o.x) * r.getStepX() + (at.z - o.z) * r.getStepZ();
	}

	/** Taking a suit off to put another on straight after: he stays up on the lift (both sides). */
	public boolean swapping() {
		return mode == MODE_UNEQUIP && (level != null && level.isClientSide() ? swapSync : swapSuit != null);
	}

	/** Where the wearer stands at tick {@code t}: on the lift, or stepping forward out of the empty boots. */
	public Vec3 standAt(float t) {
		GantryTimeline.Plan plan = plan();
		double step = swapping() ? 0.0 : GantryTimeline.step(t, plan);
		Direction f = facing();
		return standAt().add(f.getStepX() * step, GantryTimeline.lift(t, plan), f.getStepZ() * step);
	}
	public BlockPos platformPos() { return platformPos; }
	public ItemStack buffered(int rackSlot) { return buffer.get(rackSlot); }
	public boolean bufferEmpty() { return buffer.stream().allMatch(ItemStack::isEmpty); }
	public UUID playerId() { return playerId; }
	/** v0.15.9: the suit a running swap puts on once the worn one is off (server side), else null. */
	public String swapSuit() { return swapSuit; }

	/** The way the wearer faces (snapped to the four directions) -- the arms stand on their left and right. */
	public Direction facing() {
		return Direction.fromYRot(yaw);
	}

	/** The point the wearer stands on: the middle of this tile's top. */
	public Vec3 standAt() {
		return Vec3.atBottomCenterOf(worldPosition.above());
	}

	/** Ticks since the sequence started. */
	public int age() {
		return level == null ? 0 : (int) (level.getGameTime() - start);
	}

	/** v0.18.11: the world positions of the eight tiles round the lift, in {@link GantryTimeline#RING}'s order. */
	public BlockPos[] hatches() {
		Direction f = facing(), r = f.getClockWise();
		BlockPos[] out = new BlockPos[GantryTimeline.RING.length];
		for (int i = 0; i < out.length; i++) {
			int[] at = GantryTimeline.RING[i];
			out[i] = worldPosition.relative(r, at[0]).relative(f, -at[1]);
		}
		return out;
	}

	/** CLIENT: the armour stand wearing the pieces that are in the pit (the renderer's own; kept here so it goes with the tile). */
	public Object pitStand;
	/** CLIENT: the last tick a wisp of mist rose out of the pit. */
	public long pitMist;

	/** CLIENT: is this putting-on the second half of a swap (it began at the end of its lead-in)? */
	public boolean swappedIn() {
		return swapInSync;
	}

	// ---------------- server tick ----------------

	public static void serverTick(Level level, BlockPos pos, BlockState state, StarkGantryFloorBlockEntity be) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		if (be.mode != MODE_NONE) {
			be.tickSequence(sl);
			return;
		}
		if (!be.bufferEmpty()) {
			// a centre reloaded mid-sequence (or anything else that left pieces in the floor): send them home (v0.15.9: their
			// owner, if they are standing right here, so a suit bound for the pack can reach it)
			be.flushBuffer(be.owner == null ? null : sl.getServer().getPlayerList().getPlayer(be.owner));
		}
		if (state.getValue(StarkGantryFloorBlock.OPEN) && (level.getGameTime() + pos.asLong()) % 10 == 0
				&& !be.openedByRunningNeighbour(sl)) {
			// an open hatch nobody is using (its sequence's chunk unloaded / a crash): shut it
			sl.setBlock(pos, state.setValue(StarkGantryFloorBlock.OPEN, false), Block.UPDATE_ALL);
		}
	}

	private boolean openedByRunningNeighbour(ServerLevel sl) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			for (int i = 1; i <= WalkOff.LAST; i++) {
				if (sl.getBlockEntity(worldPosition.relative(d, i)) instanceof StarkGantryFloorBlockEntity n && n.running()
						&& (i == 1 || n.mode == MODE_WALK)) {
					return true;
				}
			}
		}
		for (int dx = -1; dx <= 1; dx += 2) { // the corners of a gantry's pit
			for (int dz = -1; dz <= 1; dz += 2) {
				if (sl.getBlockEntity(worldPosition.offset(dx, 0, dz)) instanceof StarkGantryFloorBlockEntity n && n.running() && n.mode != MODE_WALK) {
					return true;
				}
			}
		}
		return false;
	}

	// ---------------- starting ----------------

	/** Start putting the suit racked on {@code platform} onto {@code player}. Checks are done by {@link StarkGantry}. */
	void beginEquip(ServerPlayer player, IronManSuitPlatformBlockEntity platform) {
		String suitId = platform.storedSuitId();
		// the whole suit goes off the rack and into the floor in one tick
		startEquip(player, suitId, platform.takeAllPieces(), platform.getBlockPos(), false);
	}

	/** v0.15.9: start putting on the suit {@code suitId} carried in the player's pack. Checks are done by {@link StarkGantry}. */
	void beginEquipFromPack(ServerPlayer player, String suitId) {
		startEquip(player, suitId, StarkGantry.takeFromPack(player, suitId), null, true);
	}

	/** v0.16.7 (user): start putting on the suit out of a Suit Crate ({@code pieces} by rack slot; the crate is spent). */
	void beginEquipFromCrate(ServerPlayer player, String suitId, ItemStack[] pieces) {
		startEquip(player, suitId, pieces, null, true);
		toCrate = true;
		changed();
	}

	/**
	 * The suit's pieces ({@code taken}, by rack slot) go into the floor and the putting-on sequence starts. The wearer
	 * adopts the armour's carried charge and integrity (the chestplate's, else any piece's -- the rack has kept it
	 * repaired, as the platform deploy did).
	 */
	private void startEquip(ServerPlayer player, String suitId, ItemStack[] taken, BlockPos from, boolean fromPack) {
		ItemStack ref = taken[1].getItem() instanceof IronManArmorItem ? taken[1] : null; // chestplate first
		for (ItemStack s : taken) {
			if (ref == null && s.getItem() instanceof IronManArmorItem) {
				ref = s;
			}
		}
		if (ref != null) {
			IronManEnergy.loadFromStack(player, suitId, ref);
		}
		IronManEnergy.setIntegrity(player, suitId,
				ref == null ? IronManEnergy.maxIntegrity(suitId) : IronManEnergy.stackIntegrity(ref, suitId));
		java.util.List<Integer> order = new java.util.ArrayList<>();
		for (int idx : ORDER) {
			buffer.set(idx, taken[idx]);
			if (taken[idx].getItem() instanceof IronManArmorItem p && p.suitId().equals(suitId)) {
				order.add(idx);
			}
		}
		platformPos = from;
		toPack = fromPack;
		toCrate = false;
		begin(player, MODE_EQUIP, suitId, order);
	}

	/**
	 * v0.15.9, "Swap Suit": take {@code suitId} off (to be racked on {@code home}, or into the pack when null), then put
	 * {@code next} on -- racked on {@code nextPlatform}, or carried in the pack when that is null.
	 */
	void beginSwap(ServerPlayer player, String suitId, IronManSuitPlatformBlockEntity home, String next, BlockPos nextPlatform) {
		beginUnequip(player, suitId, home);
		swapSuit = next;
		swapPlatform = nextPlatform;
		changed();
		player.displayClientMessage(Component.translatable("message.projecthero.gantry.swapping").withStyle(ChatFormatting.AQUA), true);
	}

	/** Start taking {@code player}'s worn suit off, to be racked on {@code target} (v0.15.9: null = into the pack). */
	void beginUnequip(ServerPlayer player, String suitId, IronManSuitPlatformBlockEntity target) {
		begin(player, MODE_UNEQUIP, suitId, prepareRemoval(player, suitId, target));
	}

	/** v0.18.11: start taking it off along the strip in front of him ({@link WalkOff}), to be racked on {@code target}. */
	void beginWalk(ServerPlayer player, String suitId, IronManSuitPlatformBlockEntity target) {
		List<Integer> order = prepareRemoval(player, suitId, target);
		mode = MODE_WALK;
		start = level.getGameTime();
		playerId = player.getUUID();
		owner = playerId;
		playerEntity = player.getId();
		suit = suitId;
		slots = order.stream().mapToInt(Integer::intValue).toArray();
		doneMask = 0;
		swapSuit = null;
		swapPlatform = null;
		yaw = Direction.fromYRot(player.getYRot()).toYRot();
		java.util.Arrays.fill(walkAt, -1);
		walkOut = -1;
		walkIntegrity = IronManEnergy.integrity(player, suitId);
		player.stopRiding();
		Vec3 at = standAt();
		player.teleportTo((ServerLevel) level, at.x, at.y, at.z, yaw, player.getXRot());
		holdWalker(player);
		WalkOff.pace(player, false);
		IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.ARM_SERVO, 0.9f, 0.7f);
		player.displayClientMessage(Component.translatable("message.projecthero.gantry.walk_off").withStyle(ChatFormatting.AQUA), true);
		changed();
	}

	/** The worn pieces of {@code suitId} by put-on order, with the floor told where they go and his flight and faceplate shut. */
	private List<Integer> prepareRemoval(ServerPlayer player, String suitId, IronManSuitPlatformBlockEntity target) {
		java.util.List<Integer> order = new java.util.ArrayList<>();
		for (int idx : ORDER) { // put-on order, played backwards: the helmet comes off first
			if (player.getItemBySlot(equipSlotOf(idx)).getItem() instanceof IronManArmorItem p && p.suitId().equals(suitId)) {
				order.add(idx);
			}
		}
		platformPos = target == null ? null : target.getBlockPos();
		toPack = target == null;
		toCrate = false;
		if (com.projecthero.mod.ironman.IronManFlight.isFlying(player)) {
			com.projecthero.mod.ironman.IronManFlight.setFlying(player, false);
		}
		if (IronManFaceplate.isOpen(player) && order.contains(0)) {
			// v0.15.5: the faceplate is the first part the arms take off -- it shuts first so they can lift it away
			player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
			IronManSuitFx.faceplateMoved(player);
		}
		return order;
	}

	private void begin(ServerPlayer player, int newMode, String suitId, List<Integer> order) {
		ServerLevel sl = (ServerLevel) level;
		int skip = continuing ? GantryTimeline.LEAD : 0;
		swapInSync = continuing;
		continuing = false;
		mode = newMode;
		start = sl.getGameTime() - skip;
		playerId = player.getUUID();
		owner = playerId;
		playerEntity = player.getId();
		suit = suitId;
		slots = order.stream().mapToInt(Integer::intValue).toArray();
		doneMask = 0;
		swapSuit = null;
		swapPlatform = null;
		yaw = Direction.fromYRot(player.getYRot()).toYRot();
		GantryTimeline.Plan plan = plan();

		// onto the middle of the lift, facing along the floor's grid
		player.stopRiding();
		Vec3 at = standAt();
		// v0.18.11: he watches from his own eyes, so the look goes down a little, over his arms and chest (a swap's second half:
		// still up on the lift, the look left as it is -- nothing moves at the hand-off)
		player.teleportTo(sl, at.x, at.y + (skip > 0 ? GantryTimeline.lift(skip, plan) : 0f), at.z, yaw, skip > 0 ? player.getXRot() : 16f);
		player.setDeltaMovement(Vec3.ZERO);
		player.fallDistance = 0f;
		lockFacing(player, true);
		IronManSuitPlatformBlockEntity.setFrozen(player, true);

		// hold the player's suit-up state for the whole sequence so no other suit-up / suit-down can start over it
		// (while transitionUp is set the suit is "assembling": abilities and flight stay locked and nothing hurts them)
		var s = TonyStark.state(player);
		s.transitionSuit = suitId;
		s.transitionUp = newMode == MODE_EQUIP;
		s.transitionTotal = plan.total() - skip + 2;
		s.transitionTicks = s.transitionTotal;
		s.transitionMask = 0;
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
		IronManSuitFx.startPose(player, newMode == MODE_EQUIP ? IronManSuitFx.POSE_PLATFORM : IronManSuitFx.POSE_PLATFORM_OFF,
				plan.total() - skip, IronManSuitFx.STYLE_PLATES, 0);
		IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.ARM_SERVO, 0.9f, 0.7f);
		if (newMode == MODE_EQUIP) {
			IronManSounds.play(player, IronManSounds.HUD_ON, 0.6f, 0.9f);
		}
		player.displayClientMessage(Component.translatable(newMode == MODE_EQUIP ? "message.projecthero.gantry.equipping"
				: "message.projecthero.gantry.unequipping").withStyle(ChatFormatting.AQUA), true);
		if (skip == 0) {
			tile(sl, worldPosition, IronManSuitUpSounds.FLOOR_OPEN, 0.7f, 0.7f);
		}
		setOpen(sl, true);
		changed();
	}

	// ---------------- running ----------------

	private void tickSequence(ServerLevel sl) {
		ServerPlayer player = playerId == null ? null : sl.getServer().getPlayerList().getPlayer(playerId);
		if (mode == MODE_WALK) {
			tickWalk(sl, player);
			return;
		}
		if (player == null || player.level() != sl || !player.isAlive() || player.isSpectator() || !TonyStark.hasPower(player)
				|| strayed(player)) {
			abort(player);
			return;
		}
		int t = age();
		if (t % 10 == 0 && !StarkGantry.complete(sl, worldPosition)) {
			player.displayClientMessage(Component.translatable("message.projecthero.gantry.broken").withStyle(ChatFormatting.RED), true);
			abort(player);
			return;
		}
		if (t >= GantryTimeline.CANCEL_GRACE && player.isShiftKeyDown()) {
			player.displayClientMessage(Component.translatable(mode == MODE_EQUIP ? "message.projecthero.gantry.equip_cancelled"
					: "message.projecthero.gantry.unequip_cancelled").withStyle(ChatFormatting.GRAY), true);
			abort(player);
			return;
		}
		hold(sl, player, t);
		tickSounds(sl, t);
		if (mode == MODE_EQUIP) {
			tickEquip(sl, player, t);
		} else {
			tickUnequip(sl, player, t);
		}
		// v0.15.9: a swap hands over to the putting-on as soon as the taking-off's work is done -- before its outro would
		// lower the lift, fold the arms and shut the floor (the putting-on then skips its lead-in to match)
		boolean swapping = mode == MODE_UNEQUIP && swapSuit != null;
		if (!swapping && t == plan().total() - GantryTimeline.HATCH_FROM) {
			for (BlockPos h : hatches()) {
				setTile(sl, h, false); // the panels are shut: the tiles close under them (the lift's own when it is down, at the end)
			}
		}
		if (!swapping && mode == MODE_UNEQUIP && t == plan().out() + GantryTimeline.OUT_SHUT) {
			setTile(sl, hatches()[GantryTimeline.FRONT_PANEL], false); // he is about to step onto it
		}
		if (t >= plan().total() - (swapping ? GantryTimeline.LEAD : 0)) {
			if (swapping) {
				continueSwap(sl, player);
			} else {
				end(player);
			}
		}
	}

	// ---------------- v0.18.11: walking it off ----------------

	/** His suit-up state is held (never counting down) so nothing else can start over the walk. */
	private void holdWalker(ServerPlayer player) {
		var s = TonyStark.state(player);
		s.transitionSuit = suit;
		s.transitionUp = false;
		s.transitionTotal = 40;
		s.transitionTicks = 40;
		s.transitionMask = 0;
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
	}

	/**
	 * One tick of the walk-off. A stage begins as he reaches its tile (and the one before has had its moment); standing still, or
	 * walking back a tile or two, just waits. A real stack goes armour slot -> floor in exactly one tick, when its last plate is
	 * under the floor.
	 */
	private void tickWalk(ServerLevel sl, ServerPlayer player) {
		if (player == null || player.level() != sl || !player.isAlive() || player.isSpectator() || !TonyStark.hasPower(player)) {
			abort(player);
			return;
		}
		int t = age();
		WalkOff.State w = walk();
		if (t % 10 == 0 && !StarkGantry.complete(sl, worldPosition)) {
			stopWalk(player, "message.projecthero.gantry.broken", ChatFormatting.RED);
			return;
		}
		float integrity = IronManEnergy.integrity(player, suit);
		boolean hit = player.hurtTime > 0 && player.hurtTime >= player.hurtDuration - 1 || integrity < walkIntegrity - 0.01f;
		walkIntegrity = integrity;
		if (hit && t > 1) {
			stopWalk(player, "message.projecthero.gantry.walk_hit", ChatFormatting.GOLD);
			return;
		}
		if (t >= GantryTimeline.CANCEL_GRACE && player.isShiftKeyDown()) {
			stopWalk(player, "message.projecthero.gantry.unequip_cancelled", ChatFormatting.GRAY);
			return;
		}
		double p = along(player.position()), side = beside(player.position()), dy = player.getY() - standAt().y;
		boolean loose = w.at()[WalkOff.BOOTS] >= 0 && t - w.at()[WalkOff.BOOTS] >= WalkOff.BOOTS_LOOSE;
		if (loose && walkOut < 0 && Math.hypot(p - WalkOff.LAST, side) > 0.5) {
			walkOut = t; // out of the boots, whichever way he went
			tile(sl, strip(WalkOff.LAST), IronManSuitUpSounds.ARM_SERVO, 0.6f, 0.8f);
			changed();
		}
		int next = w.next();
		boolean left = next < WalkOff.STAGES && (Math.abs(side) > 0.95 || p > next + 1.7 || Math.abs(dy) > 1.2)
				|| p < Math.max(0, w.latest() + 1) - 2.2 && walkOut < 0;
		if (left) {
			stopWalk(player, "message.projecthero.gantry.walk_left", ChatFormatting.GOLD);
			return;
		}
		holdWalker(player);
		player.setSprinting(false);
		if (walkOut >= 0 || next == WalkOff.STAGES && !w.has(WalkOff.BOOTS)) {
			WalkOff.release(player);
		} else {
			WalkOff.pace(player, w.at()[WalkOff.BOOTS] >= 0 && !loose);
		}
		if (next < WalkOff.STAGES && p >= WalkOff.due(next) && (w.latest() < 0 || t - w.at()[w.latest()] >= WalkOff.GAP)) {
			walkAt[next] = t;
			setTile(sl, strip(next == WalkOff.BOOTS ? WalkOff.LAST : next), true);
			tile(sl, strip(next), IronManSuitUpSounds.FLOOR_OPEN, 0.6f, 1.2f);
			changed();
		}
		for (int s = 0; s < WalkOff.STAGES; s++) {
			if (walkAt[s] >= 0) {
				walkStage(sl, player, s, t - walkAt[s]);
			}
		}
		if (walkOut >= 0 && t - walkOut == WalkOff.BOOTS_END - 1) {
			setTile(sl, strip(WalkOff.LAST), false);
		}
		takeOff(player, t, false);
		if (walk().over(t)) {
			end(player);
		}
	}

	/** Does the strip of this walk-off run over the 5x5 round {@code centre}? */
	boolean walksOver(BlockPos centre) {
		for (int i = 0; i <= WalkOff.LAST; i++) {
			BlockPos p = strip(i);
			if (Math.abs(p.getX() - centre.getX()) <= StarkGantry.HALF && Math.abs(p.getZ() - centre.getZ()) <= StarkGantry.HALF) {
				return true;
			}
		}
		return false;
	}

	/** The strip's tile {@code i} (0 = the centre). */
	private BlockPos strip(int i) {
		return worldPosition.relative(facing(), i);
	}

	private void takeOff(ServerPlayer player, int t, boolean cut) {
		WalkOff.State w = walk();
		for (int slot : slots) {
			if (w.off(slot, t, cut)) {
				remove(player, slot);
			}
		}
	}

	private void walkStage(ServerLevel sl, ServerPlayer player, int s, int a) {
		if (s != WalkOff.BOOTS && a == WalkOff.END - 1) {
			setTile(sl, strip(s), false);
		}
		if (s == WalkOff.BOOTS) {
			if (a == 1) {
				grip(player);
			} else if (a == 4 || a == 6) {
				IronManSuitUpSounds.playOn(player, 0.15, a == 4 ? 0.2 : -0.2, IronManSuitUpSounds.UNLOCK, 0.7f, 1.0f);
			}
			return;
		}
		switch (a) {
			case 1 -> {
				IronManSuitUpSounds.play(player, IronManSuitUpSounds.ARM_SERVO, 0.6f, 1.2f + 0.05f * s);
				if (s == WalkOff.HELM) {
					IronManSuitUpSounds.playOn(player, 1.6, 0, IronManSuitUpSounds.FACEPLATE_OPEN, 0.8f, 1.0f);
					if (walk().dome()) {
						domeSounds(player, false);
					}
				}
			}
			case WalkOff.GRIP - 1 -> grip(player);
			case WalkOff.GRIP + 1 -> bolt(player, 1.1, 1.2f - 0.08f * s);
			case WalkOff.FREE -> {
				IronManSuitUpSounds.play(player, IronManSuitUpSounds.UNLOCK, 0.8f, 1.1f - 0.07f * s);
				IronManSuitUpSounds.play(player, IronManSuitUpSounds.SLIDE, 0.5f, 1.0f);
				if (s == WalkOff.BACK) {
					IronManSounds.play(player, SoundEvents.BEACON_DEACTIVATE, 0.4f, 1.8f);
				}
			}
			case WalkOff.DOWN + 2 -> tile(sl, strip(s), IronManSuitUpSounds.LOCK_HEAVY, 0.5f, 0.9f);
			default -> {
			}
		}
	}

	/** The walk ends early: what the arms already have goes home with the rest, what is still on him stays on. */
	private void stopWalk(ServerPlayer player, String message, ChatFormatting colour) {
		player.displayClientMessage(Component.translatable(message).withStyle(colour), true);
		abort(player);
	}

	/**
	 * v0.15.9, "Swap Suit": the old suit is off and in the floor. It goes home (its platform, else the pack) and -- if
	 * the picked suit is still where it was -- the putting-on sequence starts straight away with the player still on
	 * the lift, so it plays as one continuous sequence. If the pick is gone (another player took it, it is folding into
	 * its suitcase, it left the pack...) the sequence simply ends with the player unsuited and a message.
	 */
	private void continueSwap(ServerLevel sl, ServerPlayer player) {
		String next = swapSuit;
		BlockPos nextAt = swapPlatform;
		swapSuit = null;
		swapPlatform = null;
		IronManSuitPlatformBlockEntity platform = null;
		ItemStack[] packed = null;
		boolean ok = !IronManArmor.wearingAnyIronMan(player) && StarkGantry.complete(sl, worldPosition);
		if (ok && nextAt != null) {
			platform = StarkGantry.usablePlatform(sl, worldPosition, player, nextAt, next);
			ok = platform != null;
		} else if (ok) {
			ok = StarkGantry.packMask(player, next) != 0;
			if (ok) {
				// out of the pack BEFORE the old suit goes in, so a full pack still has room for it
				packed = StarkGantry.takeFromPack(player, next);
			}
		}
		// the old suit goes home now, exactly as at the end of Remove Suit
		flushBuffer(player);
		if (!IronManArmor.wearingAnyIronMan(player)) {
			TonyStark.setActiveSuit(player, "");
		}
		if (!ok) {
			changed();
			player.displayClientMessage(Component.translatable("message.projecthero.gantry.swap_gone").withStyle(ChatFormatting.GOLD), true);
			// the taking-off simply plays on through its own outro (swapSuit is cleared now): the lift lowers, the arms fold,
			// the floor closes and the sequence ends as an ordinary Remove Suit would -- no snap
			return;
		}
		IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.6f, 1.0f);
		continuing = true;
		if (platform != null) {
			beginEquip(player, platform);
		} else {
			startEquip(player, next, packed, null, true);
		}
	}

	/** Off the lift: teleported away, knocked far off, ... (the lift itself keeps them within a few centimetres). */
	private boolean strayed(ServerPlayer player) {
		Vec3 at = standAt();
		double dx = player.getX() - at.x;
		double dz = player.getZ() - at.z;
		double dy = player.getY() - at.y;
		return dx * dx + dz * dz > 2.25 || dy < -1.0 || dy > 2.5;
	}

	/** Keep the wearer still, on the lift and facing along the gantry. */
	private void hold(ServerLevel sl, ServerPlayer player, int t) {
		IronManSuitPlatformBlockEntity.setFrozen(player, true); // re-asserted every tick (cheap)
		lockFacing(player, false);
		player.fallDistance = 0f;
		Vec3 at = standAt(t);
		double dx = player.getX() - at.x;
		double dz = player.getZ() - at.z;
		if (dx * dx + dz * dz > 0.36) {
			// drifted (lag, a push): put them back where they belong right now
			player.teleportTo(sl, at.x, at.y, at.z, yaw, player.getXRot());
			player.setDeltaMovement(Vec3.ZERO);
		}
	}

	/** Pistons, hatches and servos: the floor opening and closing. */
	private void tickSounds(ServerLevel sl, int t) {
		int total = plan().total();
		boolean swapping = mode == MODE_UNEQUIP && swapSuit != null, steps = mode == MODE_UNEQUIP;
		BlockPos[] ring = hatches();
		for (int i = 0; i < ring.length; i++) {
			int off = Math.round(GantryTimeline.PANEL_GAP * i);
			if (t == GantryTimeline.HATCH_FROM + off) { // a panel unlocks and lifts, then slides
				tile(sl, ring[i], IronManSuitUpSounds.UNLOCK, 0.4f, 0.8f + 0.03f * i);
				if (i % 3 == 0) { // three slides cover the eight panels: they run into each other
					tile(sl, ring[i], IronManSuitUpSounds.FLOOR_OPEN, 0.6f, 0.8f + 0.04f * i);
				}
			}
			// each one drops flush with a clunk
			if (!swapping && t == (steps && i == GantryTimeline.FRONT_PANEL ? plan().out() + GantryTimeline.OUT_SHUT : total - GantryTimeline.HATCH_FROM - off)) {
				tile(sl, ring[i], IronManSuitUpSounds.FLOOR_SHUT, 0.6f, 0.8f + 0.03f * i);
			}
		}
		if (t == GantryTimeline.RISE_FROM || t == total - GantryTimeline.RISE_TO) {
			tile(sl, worldPosition, IronManSuitUpSounds.ARM_SERVO, 0.9f, 0.75f);
		}
		if (t == GantryTimeline.UNFOLD_FROM) { // the arms come up out of the floor
			tile(sl, ring[1], IronManSuitUpSounds.ARM_SERVO, 0.6f, 0.9f);
			tile(sl, ring[5], IronManSuitUpSounds.ARM_SERVO, 0.6f, 1.0f);
		}
		if (t == total - 1) {
			tile(sl, worldPosition, IronManSuitUpSounds.LOCK_HEAVY, 0.7f, 0.8f);
		}
	}

	/**
	 * One server tick of putting the suit on. Each piece's real stack goes floor -> armour slot in exactly one tick, as its first
	 * plate shows ({@link GantryTimeline.Plan#equipTick}); the client carries, closes and locks its plates from there.
	 */
	private void tickEquip(ServerLevel sl, ServerPlayer player, int t) {
		GantryTimeline.Plan plan = plan();
		for (int idx : ORDER) {
			int at = plan.equipTick(idx);
			if (at >= 0 && t >= at) {
				fit(player, idx);
			}
		}
		int a = t - plan.low();
		if (plan.has(GantryTimeline.FEET)) {
			if (a == 0) {
				IronManSuitUpSounds.playOn(player, 0.2, 0, IronManSuitUpSounds.ARM_SERVO, 0.5f, 1.3f);
			}
			if (a == GantryTimeline.BOOT_GRIP) {
				grip(player);
			}
			if (a == GantryTimeline.BOOT_R || a == GantryTimeline.BOOT_L) {
				boolean right = a == GantryTimeline.BOOT_R;
				IronManSuitUpSounds.playOn(player, 0.15, right ? 0.2 : -0.2, IronManSuitUpSounds.LOCK, 0.8f, right ? 0.9f : 0.96f);
			}
		}
		if (plan.has(GantryTimeline.LEGS)) {
			if (a == GantryTimeline.LEG_GRIP) {
				grip(player);
			} else if (a == GantryTimeline.LEG_FIT) {
				lock(player, 0.5, 1.05f);
			} else if (a == GantryTimeline.LEG_FIT + 1) {
				bolt(player, 0.5, 1.15f);
			} else if (a == GantryTimeline.LEG_BOLT) {
				IronManSuitUpSounds.playOn(player, 0.5, 0, IronManSuitUpSounds.BOLT, 0.7f, 1.0f);
			}
		}
		a = t - plan.chest();
		if (plan.has(GantryTimeline.CHEST)) {
			switch (a) {
				case GantryTimeline.BACK_GRIP, GantryTimeline.RING_GRIP, GantryTimeline.FRONT_GRIP -> grip(player);
				case GantryTimeline.BACK_FIT -> {
					IronManSuitUpSounds.playOn(player, 1.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.8f, 0.9f);
					bolt(player, 1.1, 0.95f);
				}
				case GantryTimeline.REACTOR -> IronManSuitUpSounds.reactor(player, 0.8f, 1.0f);
				case GantryTimeline.RING_HAND + 1 -> IronManSuitUpSounds.playOn(player, 0.9, 0.5, IronManSuitUpSounds.ARM_SERVO, 0.7f, 1.15f);
				case GantryTimeline.FRONT_UP -> IronManSuitUpSounds.playOn(player, 0.6, 0, IronManSuitUpSounds.ARM_SERVO, 0.7f, 0.9f);
				case GantryTimeline.FRONT_FIT -> {
					IronManSuitUpSounds.playOn(player, 1.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 1.0f, 1.0f);
					IronManSuitUpSounds.playOn(player, 1.1, 0, IronManSuitUpSounds.SLIDE, 0.6f, 1.0f);
				}
				case GantryTimeline.CHEST_BOLT -> bolt(player, 1.1, 1.05f);
				default -> {
				}
			}
			// each band of plates the rings leave behind them clicks shut
			if (a > GantryTimeline.RING_HAND && a <= GantryTimeline.RING_SHOULDER && (a - GantryTimeline.RING_HAND) % 4 == 2) {
				IronManSuitUpSounds.playOn(player, 1.1, (a - GantryTimeline.RING_HAND) % 8 == 2 ? 0.5 : -0.5, IronManSuitUpSounds.LOCK, 0.6f,
						1.0f + 0.01f * (a - GantryTimeline.RING_HAND));
			}
		}
		a = t - plan.head();
		if (plan.has(GantryTimeline.HEAD)) {
			switch (a) {
				case GantryTimeline.FACE_GRIP, GantryTimeline.HELM_GRIP -> grip(player);
				case GantryTimeline.HELM_FIT -> {
					lock(player, 1.6, 1.1f);
					bolt(player, 1.6, 1.2f);
				}
				case GantryTimeline.FACE_SWING -> IronManSuitUpSounds.playOn(player, 1.6, 0, IronManSuitUpSounds.ARM_SERVO, 0.4f, 1.3f);
				case GantryTimeline.FACE_SHUT -> IronManSuitUpSounds.faceplateShut(player, 1.0f);
				default -> {
				}
			}
			if (plan.dome() && t == plan.domeAt() + GantryTimeline.DOME_FIT) {
				domeSounds(player, true);
			}
		}
	}

	/** A tool head's jaws closing on a part. */
	private static void grip(ServerPlayer player) {
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.BOLT, 0.5f, 0.9f);
	}

	/** Plates landing home. */
	private static void lock(ServerPlayer player, double up, float pitch) {
		IronManSuitUpSounds.playOn(player, up, 0, IronManSuitUpSounds.LOCK, 0.9f, pitch);
	}

	/** A tool head driving its bolts in or out. */
	private static void bolt(ServerPlayer player, double up, float pitch) {
		IronManSuitUpSounds.playOn(player, up, 0, IronManSuitUpSounds.RATCHET, 0.6f, pitch);
	}

	/** Part of the floor. */
	private static void tile(ServerLevel sl, BlockPos at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		IronManSuitUpSounds.playAt(sl, at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, sound, SoundSource.BLOCKS, volume, pitch);
	}

	/**
	 * v0.17.7: the Hydro's glass dome seating over the helmet ({@code on}) -- a glass clink, an amethyst ring and the seal's
	 * pressure hiss -- or unsealing and lifting off (the hiss first, a lighter clink).
	 */
	private static void domeSounds(ServerPlayer player, boolean on) {
		IronManSounds.play(player, SoundEvents.GLASS_PLACE, 0.7f, on ? 1.5f : 1.7f);
		IronManSounds.play(player, SoundEvents.AMETHYST_BLOCK_CHIME, on ? 0.9f : 0.6f, on ? 1.3f : 1.5f);
		IronManSounds.play(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, on ? 1.7f : 1.9f);
	}

	/** The real stack of rack slot {@code idx}: out of the floor and onto the body, in one tick. */
	private void fit(ServerPlayer player, int idx) {
		int bit = 1 << idx;
		if ((doneMask & bit) != 0) {
			return;
		}
		doneMask |= bit;
		ItemStack stack = buffer.get(idx);
		if (!(stack.getItem() instanceof IronManArmorItem p) || !p.suitId().equals(suit)) {
			return;
		}
		buffer.set(idx, ItemStack.EMPTY);
		if (!IronManSuitUpManager.receivePart(player, stack, false)) {
			buffer.set(idx, stack); // that slot already holds this suit's piece: it stays in the floor
		} else if (idx == 0 && IronManFaceplate.isOpen(player)) {
			// the helmet goes on shut -- its faceplate is a separate part the arms bring last (hidden until then)
			player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		changed();
	}

	/**
	 * One server tick of taking the suit off (its own staging, {@link GantryTimeline}). Each piece's real stack goes armour slot ->
	 * floor in exactly one tick, once its last plate is under the floor ({@link GantryTimeline.Plan#removeTick}).
	 */
	private void tickUnequip(ServerLevel sl, ServerPlayer player, int t) {
		GantryTimeline.Plan plan = plan();
		for (int idx = 0; idx < 4; idx++) {
			int at = plan.removeTick(idx, swapSuit != null);
			if (at >= 0 && t >= at) {
				remove(player, idx);
			}
		}
		if (plan.has(GantryTimeline.HEAD)) {
			int a = t - plan.head();
			if (plan.dome() && t == plan.domeAt() + GantryTimeline.OFF_DOME_GRIP) {
				domeSounds(player, false);
			}
			if (a == 0) {
				IronManSuitUpSounds.playOn(player, 1.6, 0, IronManSuitUpSounds.FACEPLATE_OPEN, 0.8f, 1.0f);
			} else if (a == GantryTimeline.OFF_HELM_GRIP) {
				bolt(player, 1.6, 1.2f);
			} else if (a == GantryTimeline.OFF_HELM_HATCH) {
				IronManSuitUpSounds.play(player, IronManSuitUpSounds.LOCK, 0.5f, 0.9f);
			}
		}
		if (plan.has(GantryTimeline.CHEST)) {
			int a = t - plan.chest();
			switch (a) {
				case 1 -> IronManSuitUpSounds.playOn(player, 0.6, 0, IronManSuitUpSounds.ARM_SERVO, 0.7f, 0.9f);
				case GantryTimeline.OFF_RING_GRIP -> grip(player);
				case GantryTimeline.OFF_BOLT -> bolt(player, 1.1, 1.0f);
				case GantryTimeline.OFF_FRONT -> {
					IronManSuitUpSounds.playOn(player, 1.1, 0, IronManSuitUpSounds.UNLOCK, 0.9f, 0.9f);
					IronManSuitUpSounds.playOn(player, 1.1, 0, IronManSuitUpSounds.SLIDE, 0.7f, 1.0f);
				}
				case GantryTimeline.OFF_FRONT_OUT -> IronManSuitUpSounds.playOn(player, 0.6, 0, IronManSuitUpSounds.ARM_SERVO, 0.6f, 0.9f);
				case GantryTimeline.OFF_FRONT_SUNK -> IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.5f, 0.9f);
				case GantryTimeline.OFF_REACTOR -> IronManSounds.play(player, SoundEvents.BEACON_DEACTIVATE, 0.4f, 1.8f);
				case GantryTimeline.OFF_BACK_GRIP -> bolt(player, 1.1, 0.9f);
				case GantryTimeline.OFF_BACK_PAD -> IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.6f, 0.8f);
				default -> {
				}
			}
			if (a > GantryTimeline.OFF_RING_SHOULDER && a <= GantryTimeline.OFF_RING_OFF && (a - GantryTimeline.OFF_RING_SHOULDER) % 3 == 1) {
				IronManSuitUpSounds.playOn(player, 1.1, (a - GantryTimeline.OFF_RING_SHOULDER) % 6 == 1 ? 0.5 : -0.5, IronManSuitUpSounds.UNLOCK, 0.6f,
						1.2f - 0.02f * (a - GantryTimeline.OFF_RING_SHOULDER));
			}
		}
		int a = t - plan.low();
		if (plan.has(GantryTimeline.LEGS)) {
			if (a == GantryTimeline.OFF_LEG_GRIP) {
				bolt(player, 0.5, 1.1f);
			} else if (a == GantryTimeline.OFF_LEG_HATCH) {
				IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.LOCK, 0.5f, 0.85f);
			}
		}
		if (plan.has(GantryTimeline.FEET)) {
			if (a == GantryTimeline.OFF_BOOTS || a == GantryTimeline.OFF_BOOTS + 2) {
				IronManSuitUpSounds.playOn(player, 0.15, a == GantryTimeline.OFF_BOOTS ? 0.2 : -0.2, IronManSuitUpSounds.UNLOCK, 0.7f, 1.0f);
			}
			if (swapSuit == null && t == plan.out() + GantryTimeline.OUT_SINK) {
				tile(sl, worldPosition, IronManSuitUpSounds.ARM_SERVO, 0.5f, 0.8f);
			}
		}
	}

	/** The real stack of rack slot {@code idx}: off the body and into the clamp, its charge stamped on, in one tick. */
	private void remove(ServerPlayer player, int idx) {
		int bit = 1 << idx;
		if ((doneMask & bit) != 0) {
			return;
		}
		doneMask |= bit;
		EquipmentSlot slot = equipSlotOf(idx);
		ItemStack worn = player.getItemBySlot(slot);
		if (worn.getItem() instanceof IronManArmorItem p && p.suitId().equals(suit) && buffer.get(idx).isEmpty()) {
			ItemStack copy = worn.copy();
			IronManEnergy.stampStack(copy, IronManEnergy.energy(player, suit), IronManEnergy.integrity(player, suit));
			player.setItemSlot(slot, ItemStack.EMPTY);
			buffer.set(idx, copy);
			IronManSuitUpSounds.play(player, IronManSuitUpSounds.UNLOCK, 0.4f, 1.1f);
			if (idx == 0) {
				player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
			}
			changed();
		}
	}

	// ---------------- ending ----------------

	private void end(ServerPlayer player) {
		boolean walk = mode == MODE_WALK;
		if (walk && player != null) {
			if (player.isAlive() && player.level() == level) {
				takeOff(player, age(), true); // a part already in the arms is not put back on him
			}
			WalkOff.release(player);
		}
		if (walk && level instanceof ServerLevel sl) {
			for (int i = 0; i <= WalkOff.LAST; i++) {
				setTile(sl, strip(i), false);
			}
		}
		if (player != null) {
			IronManSuitPlatformBlockEntity.setFrozen(player, false);
			if (mode == MODE_EQUIP && doneMask != 0) {
				StarkGantry.rememberOrigin(player, platformPos);
			}
			if (mode == MODE_UNEQUIP || walk) {
				if (walk) { // (the ordinary one ends on the floor closing, tickSounds)
					IronManSuitUpSounds.playOn(player, 0.1, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.6f, 1.0f);
				}
				if (!IronManArmor.wearingAnyIronMan(player)) {
					TonyStark.setActiveSuit(player, "");
				}
			}
			releasePlayerHold(player);
		}
		mode = MODE_NONE;
		slots = new int[0];
		playerEntity = -1;
		swapSuit = null; // an interrupted swap stops where it is: whatever is still in the floor goes home
		swapPlatform = null;
		flushBuffer(player);
		toCrate = false; // v0.16.7
		playerId = null;
		if (level instanceof ServerLevel sl) {
			setOpen(sl, false);
		}
		changed();
	}

	/** Interrupted (walked off / logged out / died / power lost / floor broken / sneak): stop where it is. */
	public void abort(ServerPlayer player) {
		if (mode == MODE_NONE) {
			return;
		}
		if (player == null && playerId != null && level instanceof ServerLevel sl) {
			player = sl.getServer().getPlayerList().getPlayer(playerId);
		}
		if (player != null) {
			IronManSuitFx.endPose(player);
			IronManSuitUpSounds.cut(player);
		}
		end(player);
	}

	/** Hand the player's suit-up state back (only if it is still the hold this sequence placed). */
	private void releasePlayerHold(ServerPlayer player) {
		var s = TonyStark.state(player);
		if (suit.equals(s.transitionSuit) && s.transitionMask == 0 && s.transitionTicks > 1) {
			s.transitionTicks = 1; // IronManSuitUpManager.tick finishes it next tick (faceplate beat / suit online)
		}
	}

	/**
	 * Everything still in the floor goes home: the platform it came from / was meant for, else any Suit Platform within
	 * range that can take it, else the wearer's inventory (if they are still here), else it drops on the gantry.
	 */
	void flushBuffer(ServerPlayer player) {
		if (!(level instanceof ServerLevel sl) || bufferEmpty()) {
			return;
		}
		if (toCrate) {
			// v0.16.7 (user) Era I: a suit that came out of a Suit Crate goes back into one -- never loose pieces
			toCrate = false;
			NonNullList<ItemStack> slots = NonNullList.withSize(4, ItemStack.EMPTY);
			for (int idx = 0; idx < buffer.size(); idx++) {
				slots.set(idx, buffer.get(idx));
				buffer.set(idx, ItemStack.EMPTY);
			}
			ItemStack crate = com.projecthero.mod.ironman.item.SuitCrateItem.of(slots);
			boolean here = player != null && player.isAlive() && !player.hasDisconnected() && player.level() == sl
					&& player.position().distanceTo(standAt()) < 8.0;
			if (here) {
				IronManSuitUpManager.giveBack(player, crate);
			} else {
				Vec3 at = standAt();
				net.minecraft.world.Containers.dropItemStack(sl, at.x, at.y + 0.5, at.z, crate);
			}
			changed();
			return;
		}
		for (int idx = 0; idx < buffer.size(); idx++) {
			ItemStack stack = buffer.get(idx);
			if (stack.isEmpty()) {
				continue;
			}
			buffer.set(idx, ItemStack.EMPTY);
			boolean here = player != null && player.isAlive() && !player.hasDisconnected() && player.level() == sl
					&& player.position().distanceTo(standAt()) < 8.0;
			if (toPack && here) {
				// v0.15.9: a suit from the pack (or swapped off with no platform to go to) goes back into the pack
				IronManSuitUpManager.giveBack(player, stack);
				continue;
			}
			if (StarkGantry.rackPiece(sl, worldPosition, platformPos, owner, stack)) {
				continue;
			}
			if (here) {
				IronManSuitUpManager.giveBack(player, stack);
			} else {
				Vec3 at = standAt();
				net.minecraft.world.Containers.dropItemStack(sl, at.x, at.y + 0.5, at.z, stack);
			}
		}
		changed();
	}

	/** Drop whatever the floor still holds (the centre tile itself was broken). */
	void dropBuffer(ServerLevel sl) {
		for (int idx = 0; idx < buffer.size(); idx++) {
			if (!buffer.get(idx).isEmpty()) {
				net.minecraft.world.Containers.dropItemStack(sl, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
						worldPosition.getZ() + 0.5, buffer.get(idx));
				buffer.set(idx, ItemStack.EMPTY);
			}
		}
	}

	/** Open (or shut) this tile and the eight round it. Shutting also shuts any stray open tile round the centre. */
	private void setOpen(ServerLevel sl, boolean open) {
		if (open) {
			setTile(sl, worldPosition, true);
			for (BlockPos h : hatches()) {
				setTile(sl, h, true);
			}
			return;
		}
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				setTile(sl, worldPosition.offset(dx, 0, dz), false);
			}
		}
	}

	private static void setTile(ServerLevel sl, BlockPos pos, boolean open) {
		BlockState st = sl.getBlockState(pos);
		if (st.getBlock() instanceof StarkGantryFloorBlock && st.getValue(StarkGantryFloorBlock.OPEN) != open) {
			sl.setBlock(pos, st.setValue(StarkGantryFloorBlock.OPEN, open), Block.UPDATE_CLIENTS);
		}
	}

	/** Hold the wearer's body and head at {@link #yaw}; {@code tellClient} also pushes it to their client once. */
	private void lockFacing(ServerPlayer player, boolean tellClient) {
		player.setYRot(yaw);
		player.yRotO = yaw;
		player.setYHeadRot(yaw);
		player.setYBodyRot(yaw);
		player.yBodyRotO = yaw;
		if (tellClient && player.connection != null) {
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, player.getXRot());
		}
	}

	/**
	 * The chunk is unloading with a sequence running: let the wearer go (their suit-up hold expires on its own). The
	 * buffer is left exactly as it was saved -- the reloaded centre flushes it -- so nothing can be duplicated.
	 */
	@Override
	public void setRemoved() {
		if (level != null && level.isClientSide()) {
			CLIENT_RUNNING.values().removeIf(be -> be == this);
		}
		if (mode != MODE_NONE && level instanceof ServerLevel sl && playerId != null) {
			ServerPlayer player = sl.getServer().getPlayerList().getPlayer(playerId);
			if (player != null) {
				IronManSuitPlatformBlockEntity.setFrozen(player, false);
				WalkOff.release(player);
				IronManSuitFx.endPose(player);
				releasePlayerHold(player);
			}
		}
		super.setRemoved();
	}

	static EquipmentSlot equipSlotOf(int rackSlot) {
		return switch (rackSlot) {
			case 0 -> EquipmentSlot.HEAD;
			case 1 -> EquipmentSlot.CHEST;
			case 2 -> EquipmentSlot.LEGS;
			default -> EquipmentSlot.FEET;
		};
	}

	private void changed() {
		setChanged();
		if (level instanceof ServerLevel sl) {
			sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	// ---------------- save / sync ----------------

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		buffer.clear();
		ContainerHelper.loadAllItems(tag, buffer, registries);
		platformPos = tag.contains("Platform") ? NbtUtils.readBlockPos(tag, "Platform").orElse(null) : null;
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		toPack = tag.getBoolean("ToPack");
		toCrate = tag.getBoolean("ToCrate"); // v0.16.7
		if (level != null && level.isClientSide()) {
			// the running sequence, for the renderer only (never read from disk -- see the class notes)
			mode = tag.getInt("SeqMode");
			start = tag.getLong("SeqStart");
			playerEntity = tag.contains("SeqPlayer") ? tag.getInt("SeqPlayer") : -1;
			yaw = tag.getFloat("SeqYaw");
			slots = tag.getIntArray("SeqSlots");
			suit = tag.getString("SeqSuit");
			swapSync = tag.getBoolean("SeqSwap");
			swapInSync = tag.getBoolean("SeqSwapIn");
			int[] at = tag.getIntArray("SeqWalk");
			for (int i = 0; i < walkAt.length; i++) {
				walkAt[i] = i < at.length ? at[i] : -1;
			}
			walkOut = tag.contains("SeqWalkOut") ? tag.getInt("SeqWalkOut") : -1;
			CLIENT_RUNNING.values().removeIf(be -> be == this);
			if (mode != MODE_NONE && playerEntity >= 0) {
				CLIENT_RUNNING.put(playerEntity, this);
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, buffer, registries);
		if (platformPos != null) {
			tag.put("Platform", NbtUtils.writeBlockPos(platformPos));
		}
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
		if (toPack) {
			tag.putBoolean("ToPack", true);
		}
		if (toCrate) {
			tag.putBoolean("ToCrate", true); // v0.16.7
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveAdditional(tag, registries);
		tag.putInt("SeqMode", mode);
		tag.putLong("SeqStart", start);
		tag.putInt("SeqPlayer", playerEntity);
		tag.putFloat("SeqYaw", yaw);
		tag.putIntArray("SeqSlots", slots);
		tag.putString("SeqSuit", suit);
		tag.putBoolean("SeqSwap", swapSuit != null);
		tag.putBoolean("SeqSwapIn", swapInSync);
		if (mode == MODE_WALK) {
			tag.putIntArray("SeqWalk", walkAt.clone());
			tag.putInt("SeqWalkOut", walkOut);
		}
		return tag;
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}
}
