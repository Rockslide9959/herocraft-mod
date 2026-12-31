package com.projecthero.mod.ironman.gantry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.network.StarkGantryMenuPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * v0.15.4, explicit user request: the <b>Stark Gantry</b> -- the 5x5 piston floor that replaced the Suit Platform's
 * robotic-arm deploy / retrieve.
 * <ul>
 *   <li><b>Formation</b>: any complete 5x5 of {@link StarkGantryFloorBlock} tiles on one level. The gantry a player is
 *       on is the complete 5x5 containing the tile under their feet whose centre is nearest them ({@link #findCentre}).</li>
 *   <li><b>H on the floor</b> (Tony Stark, not mid suit-up): unsuited, a menu lists every suit racked on a Suit Platform
 *       within {@value #RANGE} blocks of the floor ({@link #suitsInRange}); suited, it offers "Remove armour", which
 *       racks the suit on the platform it came from, else the nearest one in range with room ({@link #removeTarget}).
 *       v0.15.9: suited, the menu first asks "Remove Suit" or "Swap Suit" ({@link #beginSwap}); suits carried in the pack
 *       are listed beside the racked ones ({@link #packSuits}).</li>
 *   <li><b>The sequence</b> is run by the centre tile ({@link StarkGantryFloorBlockEntity}) off {@link GantryTimeline}.</li>
 * </ul>
 * Everything here re-validates on the server; the client only ever asks.
 */
public final class StarkGantry {
	/** Suit Platforms within this many blocks of the floor's edge are listed. */
	public static final int RANGE = 20;
	/** The floor is 5 x 5: the centre and two tiles either way. */
	public static final int HALF = 2;

	/** The Suit Platform each player's current suit last came from (preferred when it is taken off again). */
	private static final Map<UUID, GlobalPos> ORIGIN = new ConcurrentHashMap<>();

	private StarkGantry() {
	}

	public static void clearSessionState() {
		ORIGIN.clear();
	}

	static void rememberOrigin(ServerPlayer player, BlockPos platform) {
		if (platform != null) {
			ORIGIN.put(player.getUUID(), GlobalPos.of(player.level().dimension(), platform));
		} else {
			ORIGIN.remove(player.getUUID()); // v0.15.9: a suit put on out of the pack has no platform of its own
		}
	}

	// ---------------- formation ----------------

	public static boolean isFloor(BlockGetter level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof StarkGantryFloorBlock;
	}

	/** Is the 5x5 centred on {@code centre} all gantry floor? */
	public static boolean complete(BlockGetter level, BlockPos centre) {
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				if (!isFloor(level, centre.offset(dx, 0, dz))) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * The centre of the complete 5x5 containing {@code tile}, or null. With more than one candidate (a floor bigger than
	 * 5x5) the one whose centre is nearest {@code tile} wins, ties broken by x then z, so the answer is stable.
	 */
	public static BlockPos findCentre(BlockGetter level, BlockPos tile) {
		if (!isFloor(level, tile)) {
			return null;
		}
		BlockPos best = null;
		int bestD = Integer.MAX_VALUE;
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				int d = dx * dx + dz * dz;
				if (d >= bestD) {
					continue;
				}
				BlockPos c = tile.offset(dx, 0, dz);
				if (complete(level, c)) {
					best = c;
					bestD = d;
				}
			}
		}
		return best;
	}

	/** The gantry floor tile a player stands on (feet just above it, or raised on the lift), or null. */
	public static BlockPos tileUnder(Player player) {
		for (double drop : new double[] { 0.2, 0.75 }) {
			BlockPos p = BlockPos.containing(player.getX(), player.getY() - drop, player.getZ());
			if (isFloor(player.level(), p)) {
				return p;
			}
		}
		return null;
	}

	/** The centre of the complete gantry the player is standing on, or null. */
	public static BlockPos centreUnder(Player player) {
		BlockPos tile = tileUnder(player);
		return tile == null ? null : findCentre(player.level(), tile);
	}

	/** A running sequence on this gantry -- or on any gantry (or walk-off strip) sharing a tile with it -- or null. */
	public static StarkGantryFloorBlockEntity runningOn(Level level, BlockPos centre) {
		for (int dx = -HALF - WalkOff.LAST; dx <= HALF + WalkOff.LAST; dx++) {
			for (int dz = -HALF - WalkOff.LAST; dz <= HALF + WalkOff.LAST; dz++) {
				if (Math.min(Math.abs(dx), Math.abs(dz)) <= HALF && level.getBlockEntity(centre.offset(dx, 0, dz)) instanceof StarkGantryFloorBlockEntity be
						&& be.mode() == StarkGantryFloorBlockEntity.MODE_WALK && be.walksOver(centre)) {
					return be;
				}
			}
		}
		for (int dx = -2 * HALF; dx <= 2 * HALF; dx++) {
			for (int dz = -2 * HALF; dz <= 2 * HALF; dz++) {
				if (level.getBlockEntity(centre.offset(dx, 0, dz)) instanceof StarkGantryFloorBlockEntity be && be.running()) {
					return be;
				}
			}
		}
		return null;
	}

	// ---------------- the Suit Platforms in range ----------------

	/** v0.18.11: is a gantry working on {@code player} right now? */
	public static boolean running(Player player) {
		return sequenceOf(player) != null;
	}

	/** H during the sequence: the rest of the suit goes on (or comes off) at once. False when no gantry is at work on {@code player}. */
	public static boolean skip(net.minecraft.server.level.ServerPlayer player) {
		StarkGantryFloorBlockEntity be = sequenceOf(player);
		return be != null && be.skip(player);
	}

	private static StarkGantryFloorBlockEntity sequenceOf(Player player) {
		BlockPos centre = centreUnder(player);
		StarkGantryFloorBlockEntity be = centre == null ? null : runningOn(player.level(), centre);
		return be != null && player.getUUID().equals(be.playerId()) ? be : null;
	}

	/** Distance from a Suit Platform to the nearest point of the 5x5 floor centred on {@code centre}. */
	public static double distanceToFloor(BlockPos centre, BlockPos platform) {
		double dx = Math.max(0, Math.abs(platform.getX() - centre.getX()) - HALF);
		double dz = Math.max(0, Math.abs(platform.getZ() - centre.getZ()) - HALF);
		double dy = platform.getY() - centre.getY();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	public static boolean inRange(BlockPos centre, BlockPos platform) {
		return distanceToFloor(centre, platform) <= RANGE;
	}

	/** Every loaded Suit Platform within range this player may use (theirs or unowned), nearest first. */
	public static List<IronManSuitPlatformBlockEntity> platformsInRange(ServerLevel level, BlockPos centre, UUID player) {
		List<IronManSuitPlatformBlockEntity> out = new ArrayList<>();
		int reach = RANGE + HALF;
		int cx0 = (centre.getX() - reach) >> 4;
		int cx1 = (centre.getX() + reach) >> 4;
		int cz0 = (centre.getZ() - reach) >> 4;
		int cz1 = (centre.getZ() + reach) >> 4;
		for (int cx = cx0; cx <= cx1; cx++) {
			for (int cz = cz0; cz <= cz1; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity e : chunk.getBlockEntities().values()) {
					if (e instanceof IronManSuitPlatformBlockEntity p && !p.isRemoved() && inRange(centre, p.getBlockPos())
							&& (player == null || p.owner().isEmpty() || p.owner().get().equals(player))) {
						out.add(p);
					}
				}
			}
		}
		out.sort(Comparator.comparingDouble(p -> distanceToFloor(centre, p.getBlockPos())));
		return out;
	}

	/** One menu entry per racked suit in range. */
	public static List<StarkGantryMenuPayload.Entry> suitsInRange(ServerLevel level, BlockPos centre, UUID player) {
		List<StarkGantryMenuPayload.Entry> out = new ArrayList<>();
		for (IronManSuitPlatformBlockEntity p : platformsInRange(level, centre, player)) {
			String suitId = p.storedSuitId();
			IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
			if (suit == null) {
				continue;
			}
			float e = p.suitEnergy() / Math.max(1f, suit.energyCapacity());
			float i = p.suitIntegrity() / Math.max(1f, IronManEnergy.maxIntegrity(suitId));
			out.add(new StarkGantryMenuPayload.Entry(p.getBlockPos(), suitId, p.pieceMask(), Mth.clamp(e, 0f, 1f),
					Mth.clamp(i, 0f, 1f), (int) Math.round(distanceToFloor(centre, p.getBlockPos()))));
		}
		// v0.15.5, user request: newest armour on top -- highest Mark first (nearest first between racks of one Mark)
		out.sort(Comparator.comparingInt((StarkGantryMenuPayload.Entry e) -> -markOf(e.suitId()))
				.thenComparingInt(StarkGantryMenuPayload.Entry::distance));
		return out;
	}

	// ---------------- v0.15.9: suits carried in the pack ----------------

	/**
	 * The Iron Man armour pieces in the player's pack (main inventory + hotbar), by suit: for each suit id, the inventory
	 * index of one piece per rack slot (-1 = none). A Mark 5 Suitcase is not a pack suit -- it unfolds on a Suit Platform
	 * (or suits you up from your hand) as before.
	 */
	public static Map<String, int[]> packSuits(ServerPlayer player) {
		Map<String, int[]> out = new java.util.LinkedHashMap<>();
		var items = player.getInventory().items;
		for (int i = 0; i < items.size(); i++) {
			if (items.get(i).getItem() instanceof IronManArmorItem a && IronManSuits.byId(a.suitId()) != null) {
				int slot = IronManSuitPlatformBlockEntity.slotOf(a.getType());
				if (slot < 0) {
					continue;
				}
				int[] at = out.computeIfAbsent(a.suitId(), k -> new int[] { -1, -1, -1, -1 });
				if (at[slot] < 0) {
					at[slot] = i;
				}
			}
		}
		return out;
	}

	/** Rack-slot mask of {@code suitId}'s pieces in the player's pack (0 = none). */
	public static int packMask(ServerPlayer player, String suitId) {
		int[] at = packSuits(player).get(suitId);
		int mask = 0;
		for (int i = 0; at != null && i < 4; i++) {
			mask |= at[i] >= 0 ? 1 << i : 0;
		}
		return mask;
	}

	/** Take one of each of {@code suitId}'s pieces out of the pack (the real stacks, by rack slot; EMPTY where none). */
	static ItemStack[] takeFromPack(ServerPlayer player, String suitId) {
		ItemStack[] out = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
		int[] at = packSuits(player).get(suitId);
		if (at == null) {
			return out;
		}
		var items = player.getInventory().items;
		for (int slot = 0; slot < 4; slot++) {
			if (at[slot] >= 0) {
				out[slot] = items.get(at[slot]).split(1);
			}
		}
		player.getInventory().setChanged();
		return out;
	}

	private static List<StarkGantryMenuPayload.Entry> packEntries(ServerPlayer player) {
		List<StarkGantryMenuPayload.Entry> out = new ArrayList<>();
		var items = player.getInventory().items;
		for (Map.Entry<String, int[]> e : packSuits(player).entrySet()) {
			String suitId = e.getKey();
			IronManSuit suit = IronManSuits.byId(suitId);
			int[] at = e.getValue();
			int mask = 0;
			ItemStack ref = null;
			for (int slot : new int[] { 1, 0, 2, 3 }) { // the chestplate's charge first, as on a rack
				if (at[slot] >= 0) {
					mask |= 1 << slot;
					if (ref == null) {
						ref = items.get(at[slot]);
					}
				}
			}
			float en = ref == null ? 0f : IronManEnergy.stackEnergy(ref, suitId) / Math.max(1f, suit.energyCapacity());
			float in = ref == null ? 1f : IronManEnergy.stackIntegrity(ref, suitId) / Math.max(1f, IronManEnergy.maxIntegrity(suitId));
			out.add(new StarkGantryMenuPayload.Entry(BlockPos.ZERO, suitId, mask, Mth.clamp(en, 0f, 1f), Mth.clamp(in, 0f, 1f), 0, true));
		}
		return out;
	}

	/**
	 * v0.15.9: every suit the gantry can put on this player -- racked in range and carried in the pack -- except
	 * {@code exclude} (the suit being worn, for a swap). Highest Mark first, then nearest (the pack counts as 0 m).
	 */
	public static List<StarkGantryMenuPayload.Entry> suitsFor(ServerLevel level, BlockPos centre, ServerPlayer player, String exclude) {
		List<StarkGantryMenuPayload.Entry> out = new ArrayList<>(suitsInRange(level, centre, player.getUUID()));
		out.addAll(packEntries(player));
		if (exclude != null) {
			out.removeIf(e -> e.suitId().equals(exclude));
		}
		out.removeIf(e -> !fits(e.suitId())); // v0.16.7 (user): never the Hulkbuster
		out.sort(Comparator.comparingInt((StarkGantryMenuPayload.Entry e) -> -markOf(e.suitId()))
				.thenComparingInt(StarkGantryMenuPayload.Entry::distance));
		return out;
	}

	/**
	 * The platform in range at {@code pos} this player may use, holding a suit (exactly {@code suitId} when that is not
	 * null) that is free to take right now -- or null.
	 */
	static IronManSuitPlatformBlockEntity usablePlatform(ServerLevel level, BlockPos centre, ServerPlayer player, BlockPos pos,
			String suitId) {
		if (pos == null) {
			return null;
		}
		for (IronManSuitPlatformBlockEntity p : platformsInRange(level, centre, player.getUUID())) {
			String stored = p.storedSuitId();
			if (p.getBlockPos().equals(pos) && stored != null && IronManSuits.byId(stored) != null
					&& (suitId == null || suitId.equals(stored))) {
				return p;
			}
		}
		return null;
	}

	private static int markOf(String suitId) {
		IronManSuit s = IronManSuits.byId(suitId);
		return s == null ? 0 : s.progressionIndex(); // v0.16.7: the progression order (the Mk VI Suitcase after the Mk V)
	}

	/** Rack-slot mask (bit i = rack slot i) of the pieces of {@code suitId} the player is wearing. */
	public static int wornMask(Player player, String suitId) {
		int mask = 0;
		for (int idx = 0; idx < 4; idx++) {
			if (player.getItemBySlot(StarkGantryFloorBlockEntity.equipSlotOf(idx)).getItem() instanceof IronManArmorItem a
					&& a.suitId().equals(suitId)) {
				mask |= 1 << idx;
			}
		}
		return mask;
	}

	/** Where a suit taken off on this gantry is racked: the platform it came from if it can, else the nearest with room. */
	public static IronManSuitPlatformBlockEntity removeTarget(ServerLevel level, BlockPos centre, ServerPlayer player, String suitId) {
		int mask = wornMask(player, suitId);
		GlobalPos origin = ORIGIN.get(player.getUUID());
		List<IronManSuitPlatformBlockEntity> all = platformsInRange(level, centre, player.getUUID());
		if (origin != null && origin.dimension() == level.dimension()) {
			for (IronManSuitPlatformBlockEntity p : all) {
				if (p.getBlockPos().equals(origin.pos()) && p.canAccept(suitId, mask)) {
					return p;
				}
			}
		}
		// a rack already holding part of this suit, then an empty one -- each nearest first
		for (IronManSuitPlatformBlockEntity p : all) {
			if (suitId.equals(p.storedSuitId()) && p.canAccept(suitId, mask)) {
				return p;
			}
		}
		for (IronManSuitPlatformBlockEntity p : all) {
			if (p.canAccept(suitId, mask)) {
				return p;
			}
		}
		return null;
	}

	/**
	 * Put one piece back on a rack: {@code preferred} first, then any platform in range that takes it and belongs to
	 * {@code owner} (or nobody) -- never someone else's rack.
	 */
	static boolean rackPiece(ServerLevel level, BlockPos centre, BlockPos preferred, UUID owner, ItemStack stack) {
		if (!(stack.getItem() instanceof IronManArmorItem piece)) {
			return false;
		}
		int bit = 1 << IronManSuitPlatformBlockEntity.slotOf(piece.getType());
		if (preferred != null && level.isLoaded(preferred)
				&& level.getBlockEntity(preferred) instanceof IronManSuitPlatformBlockEntity p
				&& p.canAccept(piece.suitId(), bit) && p.store(stack)) {
			return true;
		}
		for (IronManSuitPlatformBlockEntity p : platformsInRange(level, centre, owner)) {
			if (p.canAccept(piece.suitId(), bit) && p.store(stack)) {
				return true;
			}
		}
		return false;
	}

	// ---------------- H on the floor ----------------

	/**
	 * v0.16.7 (user) Hulkbuster fixes: "you cant suitup with it in the gantry". The Hulkbuster I (mark_8) is a 3-block body,
	 * not a fitted suit: it never goes on or comes off on a Stark Gantry. Its ways in and out are its Sentry Mode climb, its
	 * drop crate (the Uplink) and the Suit Platform's Uplink tab.
	 */
	public static final String HULKBUSTER = "mark_8";

	/** v0.16.7 (user): can the gantry's arms fit / remove {@code suitId}? (Everything but the Hulkbusters.) */
	public static boolean fits(String suitId) {
		return suitId != null && !tooBig(suitId);
	}

	/** The Hulkbuster I, and since v0.18.11 the Hulkbuster V2 (3.75 blocks): no arm reaches round them. */
	private static boolean tooBig(String suitId) {
		return HULKBUSTER.equals(suitId) || com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(suitId);
	}

	private static String tooBigWhy(String suitId) {
		return com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(suitId) ? "message.projecthero.gantry.hulkbuster_2"
				: "message.projecthero.gantry.hulkbuster";
	}

	/** Why the player can't use the gantry right now (an action-bar message key), or null if they can. */
	private static String blocker(ServerPlayer player, BlockPos centre) {
		if (!TonyStark.hasPower(player)) {
			return "message.projecthero.gantry.not_stark";
		}
		if (tooBig(IronManArmor.wornSuitId(player))) {
			return HULKBUSTER.equals(IronManArmor.wornSuitId(player)) ? "message.projecthero.gantry.hulkbuster_worn" // v0.16.7 (user)
					: "message.projecthero.gantry.hulkbuster_2_worn";
		}
		if (centre == null) {
			return tileUnder(player) == null ? "message.projecthero.gantry.not_on_floor" : "message.projecthero.gantry.incomplete";
		}
		if (IronManSuitUpManager.inTransition(player) || player.isPassenger() || !player.isAlive()) {
			return "message.projecthero.gantry.busy_player";
		}
		if (runningOn(player.level(), centre) != null) {
			return "message.projecthero.gantry.busy";
		}
		return null;
	}

	private static void tell(ServerPlayer player, String key, ChatFormatting colour) {
		player.displayClientMessage(Component.translatable(key).withStyle(colour), true);
	}

	/** H pressed on the floor: send the menu (or say why not). */
	public static void openMenu(ServerPlayer player) {
		BlockPos centre = centreUnder(player);
		String why = blocker(player, centre);
		if (why != null) {
			tell(player, why, ChatFormatting.GOLD);
			return;
		}
		ServerLevel level = player.serverLevel();
		ServerPlayNetworking.send(player, menuFor(level, centre, player));
	}

	/** The menu as the server sees it now (public for the gametests). */
	public static StarkGantryMenuPayload menuFor(ServerLevel level, BlockPos centre, ServerPlayer player) {
		String worn = IronManArmor.wornSuitId(player);
		if (worn != null) {
			IronManSuitPlatformBlockEntity target = removeTarget(level, centre, player, worn);
			// v0.15.9: suited, the menu also carries every other suit the worn one could be swapped for
			return new StarkGantryMenuPayload(centre, worn, target != null,
					target == null ? -1 : (int) Math.round(distanceToFloor(centre, target.getBlockPos())),
					suitsFor(level, centre, player, worn));
		}
		return new StarkGantryMenuPayload(centre, "", false, -1, suitsFor(level, centre, player, null));
	}

	/** The player picked a suit racked at {@code platformPos}. Re-validated; true if the sequence started. */
	public static boolean beginEquip(ServerPlayer player, BlockPos platformPos) {
		return beginEquip(player, platformPos, "");
	}

	/**
	 * The player picked a suit: racked at {@code platformPos}, or (v0.15.9) carried in the pack when {@code packSuit} is a
	 * suit id. Re-validated; true if the sequence started.
	 */
	public static boolean beginEquip(ServerPlayer player, BlockPos platformPos, String packSuit) {
		BlockPos centre = centreUnder(player);
		String why = blocker(player, centre);
		if (why == null && IronManArmor.wearingAnyIronMan(player)) {
			why = "message.projecthero.gantry.already_suited";
		}
		ServerLevel level = player.serverLevel();
		boolean fromPack = packSuit != null && !packSuit.isEmpty();
		IronManSuitPlatformBlockEntity platform = null;
		if (why == null) {
			if (fromPack) {
				if (IronManSuits.byId(packSuit) == null || packMask(player, packSuit) == 0) {
					why = "message.projecthero.gantry.pack_gone";
				}
			} else {
				platform = usablePlatform(level, centre, player, platformPos, null);
				if (platform == null) {
					why = "message.projecthero.gantry.suit_gone";
				}
			}
		}
		if (why == null && !fits(fromPack ? packSuit : platform.storedSuitId())) {
			why = tooBigWhy(fromPack ? packSuit : platform.storedSuitId()); // v0.16.7 (user): no gantry suit-up into the Hulkbuster
		}
		if (why != null || !(level.getBlockEntity(centre) instanceof StarkGantryFloorBlockEntity be)) {
			tell(player, why == null ? "message.projecthero.gantry.incomplete" : why, ChatFormatting.GOLD);
			return false;
		}
		if (fromPack) {
			be.beginEquipFromPack(player, packSuit);
			return true;
		}
		if (platform.getLevel() instanceof ServerLevel && platform.owner().isEmpty()) {
			platform.bindTo(player.getUUID());
		}
		be.beginEquip(player, platform);
		return true;
	}

	/**
	 * v0.15.9, explicit user request: "Swap Suit". The worn suit comes off exactly as Remove Suit takes it off and goes
	 * home -- the platform it came from (else the nearest one in range with room), else into the pack (dropped at the
	 * player's feet if the pack is full) -- then, in the same sequence, the picked suit ({@code platformPos}, or
	 * {@code packSuit} carried) is put on as an ordinary gantry suit-up. The pick is re-checked when the old suit is off:
	 * gone by then (taken, being folded into its case, out of the pack) = the sequence just ends, unsuited, and says so.
	 * Re-validated here; true if the sequence started.
	 */
	public static boolean beginSwap(ServerPlayer player, BlockPos platformPos, String packSuit) {
		BlockPos centre = centreUnder(player);
		String why = blocker(player, centre);
		String worn = IronManArmor.wornSuitId(player);
		if (why == null && worn == null) {
			why = "message.projecthero.gantry.not_suited";
		}
		ServerLevel level = player.serverLevel();
		boolean fromPack = packSuit != null && !packSuit.isEmpty();
		String next = null;
		IronManSuitPlatformBlockEntity platform = null;
		if (why == null) {
			if (fromPack) {
				if (IronManSuits.byId(packSuit) != null && packMask(player, packSuit) != 0) {
					next = packSuit;
				}
			} else {
				platform = usablePlatform(level, centre, player, platformPos, null);
				next = platform == null ? null : platform.storedSuitId();
			}
			if (next == null) {
				why = fromPack ? "message.projecthero.gantry.pack_gone" : "message.projecthero.gantry.suit_gone";
			} else if (next.equals(worn)) {
				why = "message.projecthero.gantry.swap_same";
			} else if (!fits(next)) {
				why = tooBigWhy(next); // v0.16.7 (user)
			}
		}
		if (why != null || !(level.getBlockEntity(centre) instanceof StarkGantryFloorBlockEntity be)) {
			tell(player, why == null ? "message.projecthero.gantry.incomplete" : why, ChatFormatting.GOLD);
			return false;
		}
		if (platform != null && platform.owner().isEmpty()) {
			platform.bindTo(player.getUUID());
		}
		IronManSuitPlatformBlockEntity home = removeTarget(level, centre, player, worn);
		be.beginSwap(player, worn, home, next, fromPack ? null : platform.getBlockPos());
		return true;
	}

	/**
	 * v0.16.7 (user) Era I: the player used a Suit Crate (in {@code hand}) standing on the floor -- the arms put the crated
	 * suit on, as an ordinary gantry suit-up. The crate is used up the moment its pieces go into the floor; an
	 * interrupted sequence packs whatever is left back into a new crate. Re-validated; true if the sequence started.
	 */
	public static boolean beginEquipFromCrate(ServerPlayer player, net.minecraft.world.InteractionHand hand) {
		BlockPos centre = centreUnder(player);
		String why = blocker(player, centre);
		if (why == null && IronManArmor.wearingAnyIronMan(player)) {
			why = "message.projecthero.gantry.already_suited";
		}
		ItemStack crate = player.getItemInHand(hand);
		String suitId = crate.getItem() instanceof com.projecthero.mod.ironman.item.SuitCrateItem
				? com.projecthero.mod.ironman.item.SuitCrateItem.suitId(crate) : null;
		if (why == null && (suitId == null || IronManSuits.byId(suitId) == null)) {
			why = "message.projecthero.ironman.era1.crate_empty";
		}
		if (why == null && !fits(suitId)) {
			why = tooBigWhy(suitId); // v0.16.7 (user)
		}
		ServerLevel level = player.serverLevel();
		if (why != null || !(level.getBlockEntity(centre) instanceof StarkGantryFloorBlockEntity be)) {
			tell(player, why == null ? "message.projecthero.gantry.incomplete" : why, ChatFormatting.GOLD);
			return false;
		}
		ItemStack[] pieces = com.projecthero.mod.ironman.item.SuitCrateItem.pieces(crate);
		crate.shrink(1);
		be.beginEquipFromCrate(player, suitId, pieces);
		return true;
	}

	/** Would "Remove armour" be walked off along a strip from here ({@link WalkOff}), rather than done on the spot? Both sides. */
	public static boolean walksOff(Player player, BlockPos centre) {
		Direction dir = Direction.fromYRot(player.getYRot());
		if (!WalkOff.strip(player.level(), centre, dir)) {
			return false;
		}
		for (int i = HALF + 1; i <= WalkOff.LAST; i++) {
			for (int dx = -HALF; dx <= HALF; dx++) {
				for (int dz = -HALF; dz <= HALF; dz++) {
					if (player.level().getBlockEntity(centre.relative(dir, i).offset(dx, 0, dz)) instanceof StarkGantryFloorBlockEntity be && be.running()) {
						return false; // the strip crosses another gantry that is at work
					}
				}
			}
		}
		return true;
	}

	/**
	 * The player chose "Remove armour": along the strip he is facing if there is one, else on the spot. Re-validated; true if the
	 * sequence started.
	 */
	public static boolean beginUnequip(ServerPlayer player) {
		BlockPos centre = centreUnder(player);
		String why = blocker(player, centre);
		String worn = IronManArmor.wornSuitId(player);
		if (why == null && worn == null) {
			why = "message.projecthero.gantry.not_suited";
		}
		ServerLevel level = player.serverLevel();
		IronManSuitPlatformBlockEntity target = why == null ? removeTarget(level, centre, player, worn) : null;
		if (why == null && target == null) {
			why = "message.projecthero.gantry.no_room";
		}
		if (why != null || !(level.getBlockEntity(centre) instanceof StarkGantryFloorBlockEntity be)) {
			tell(player, why == null ? "message.projecthero.gantry.incomplete" : why, ChatFormatting.GOLD);
			return false;
		}
		if (walksOff(player, centre)) {
			be.beginWalk(player, worn, target);
		} else {
			be.beginUnequip(player, worn, target);
		}
		return true;
	}

	// ---------------- breaking ----------------

	/** A floor tile is being broken: stop any sequence it belongs to; a broken centre drops what its floor still held. */
	static void floorRemoved(ServerLevel level, BlockPos pos) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			for (int i = HALF + 1; i <= WalkOff.LAST; i++) {
				if (level.getBlockEntity(pos.relative(d, i)) instanceof StarkGantryFloorBlockEntity be
						&& be.mode() == StarkGantryFloorBlockEntity.MODE_WALK && be.facing() == d.getOpposite()) {
					stopFor(level, be);
				}
			}
		}
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				if (level.getBlockEntity(pos.offset(dx, 0, dz)) instanceof StarkGantryFloorBlockEntity be && be.running()) {
					stopFor(level, be);
				}
			}
		}
		if (level.getBlockEntity(pos) instanceof StarkGantryFloorBlockEntity be) {
			be.flushBuffer(null);
			be.dropBuffer(level);
		}
	}

	private static void stopFor(ServerLevel level, StarkGantryFloorBlockEntity be) {
		ServerPlayer p = be.playerId() == null ? null : level.getServer().getPlayerList().getPlayer(be.playerId());
		if (p != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.gantry.broken").withStyle(ChatFormatting.RED), true);
		}
		be.abort(p);
	}
}
