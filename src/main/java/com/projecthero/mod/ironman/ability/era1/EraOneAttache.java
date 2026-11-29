package com.projecthero.mod.ironman.ability.era1;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.StarkAttacheItem;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.PortableForm;
import com.projecthero.mod.ironman.suit.PortableForms;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk III <b>Attache Fold</b>: on the Mk III Classic, Shift+C (held 3 s, the Era I eject hold) does not eject --
 * the suit folds itself into a Stark attache case ITEM ({@link StarkAttacheItem}) that goes into the inventory (dropped if it is
 * full). The case holds the four real armour stacks ({@link SuitcaseContents}: the {@code minecraft:container} component), each
 * stamped with the suit's integrity and energy, plus its owner. Right-clicking the case (owner only, no Iron Man armour on) puts
 * the Mk III back on over {@link #UNFOLD_TICKS}; sneaking, switching item, dying, logging out or changing dimension cancels it
 * and puts every piece back into the case.
 *
 * <h2>The animations (v0.17.7 user: "add an animation for the armour folding into the suitcase ... and folding back onto the
 * player's body, ... similar to ... iron man 2 for the mark5 suitcase suitup")</h2>
 * Both borrow the Era II portable framework's synced clock, per-texel build, body pose and prop pass through two VISUAL-ONLY
 * forms ({@link PortableForms#MK3_ATTACHE_FOLD} / {@link PortableForms#MK3_ATTACHE_UNFOLD}, {@link IronManSuitFx#STYLE_PORTABLE}):
 * <ul>
 *   <li><b>Fold</b> -- runs WITH the 3 s Shift+C hold ({@link #tick} sees {@link EraOneEject#holding} and starts the clock where
 *       the hold started; letting go early ends it and the suit is whole again). The faceplate lifts, the helmet peels back down
 *       the back of the head, the gauntlets open and the arm plates slide up into the shoulders, the leg plates slide up from
 *       the soles, the torso goes last; every plate flies into a stack in front of the chest, which compresses into the case
 *       and drops into the right hand. The pieces stay worn (their texels vanishing) until the hold's last tick, when
 *       {@link #fold} moves them all into the case at once; the clock runs {@link #FOLD_END_HOLD} longer so no viewer sees the
 *       suit flash back before the empty slots sync.</li>
 *   <li><b>Unfold</b>, Iron Man 2 Mark V style -- the case is lowered to the floor at your feet, splits into two foot plates
 *       with its handle halves rising as grips, the plates climb the legs, the chest and back wrap round, the arms run down and
 *       close the gauntlets round the hands, the helmet comes up the back of the head and the faceplate snaps down. Each piece
 *       leaves the case for its slot at its form frame ({@link PortableForm#pieceOnAt}: boots 14, legs 18, chest 30, helmet
 *       48), so a piece is always in exactly one place -- the case or the body; a cancel takes the worn ones back off into the
 *       case (or, if the case has gone, a fresh case), so nothing is ever lost or duplicated. The player is held still and
 *       the suit's abilities are locked while it runs.</li>
 * </ul>
 *
 * <p>Only the suits in {@link #ATTACHE_FOLD} fold this way (the Mk I / Mk II keep the standing eject, the rest their Suit Crate).
 * The unfold / fold maps are static per-world state, cleared in {@code ServerStateReset} and per player on logout.
 */
public final class EraOneAttache {
	/** One line to add a suit. */
	public static final Set<String> ATTACHE_FOLD = Set.of(EraOneMk3Moves.SUIT);
	/** The unfold back onto the body (3 s) -- the unfold form's whole clock. */
	public static final int UNFOLD_TICKS = 60;
	/** A finished fold's clock runs this much longer (the empty slots and the case in the hand sync meanwhile). */
	public static final int FOLD_END_HOLD = 10;
	/** The case's custom data: owner UUID + suit id. */
	public static final String TAG = "projecthero_attache";

	/** A running unfold: the hand (and, for the main hand, the hotbar slot) holding the case; pieces still to come / worn. */
	private static final class Unfold {
		final InteractionHand hand;
		final int slot;
		final long start;
		final String suitId;
		int pending;
		int worn;

		Unfold(InteractionHand hand, int slot, long start, String suitId, int pending) {
			this.hand = hand;
			this.slot = slot;
			this.start = start;
			this.suitId = suitId;
			this.pending = pending;
		}
	}

	private static final Map<UUID, Unfold> UNFOLDING = new ConcurrentHashMap<>();
	/** Players whose Shift+C hold is animating the fold: the game tick the hold started. */
	private static final Map<UUID, Long> FOLDING = new ConcurrentHashMap<>();
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(0.8f, 0.08f, 0.06f), 1.0f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.0f);
	private static final EquipmentSlot[] EQUIP = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static boolean initialized;

	private EraOneAttache() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneAttache::tick);
		// a cancel puts the pieces back into the case BEFORE anything is dropped or saved
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			cancel(handler.getPlayer(), false);
			FOLDING.remove(handler.getPlayer().getUUID());
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				cancel(p, false);
				FOLDING.remove(p.getUUID());
			}
			return true;
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> cancel(player, true));
	}

	public static void clearSessionState() {
		UNFOLDING.clear();
		FOLDING.clear();
	}

	/** Does this suit fold into an attache case on Shift+C (instead of the eject)? */
	public static boolean folds(String suitId) {
		return suitId != null && ATTACHE_FOLD.contains(suitId);
	}

	// ------------------------------------------------------------------ the case's data

	public static UUID owner(ItemStack stack) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		if (d == null) {
			return null;
		}
		var tag = d.copyTag().getCompound(TAG);
		return tag.hasUUID("owner") ? tag.getUUID("owner") : null;
	}

	public static String suitId(ItemStack stack) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		if (d == null) {
			return null;
		}
		String s = d.copyTag().getCompound(TAG).getString("suit");
		return s.isEmpty() ? null : s;
	}

	/** The first stored piece (its stamped integrity / energy are the suit's), or EMPTY. */
	public static ItemStack reference(ItemStack stack) {
		NonNullList<ItemStack> slots = SuitcaseContents.read(stack);
		ItemStack chest = slots.get(1);
		if (!chest.isEmpty()) {
			return chest;
		}
		for (ItemStack s : slots) {
			if (!s.isEmpty()) {
				return s;
			}
		}
		return ItemStack.EMPTY;
	}

	/** A case holding {@code slots} (0 helmet .. 3 boots) for {@code owner}. */
	public static ItemStack makeCase(NonNullList<ItemStack> slots, UUID owner, String suitId) {
		ItemStack c = new ItemStack(IronManItems.STARK_ATTACHE);
		SuitcaseContents.write(c, slots);
		CustomData.update(DataComponents.CUSTOM_DATA, c, tag -> {
			var t = new net.minecraft.nbt.CompoundTag();
			if (owner != null) {
				t.putUUID("owner", owner);
			}
			t.putString("suit", suitId);
			tag.put(TAG, t);
		});
		return c;
	}

	// ------------------------------------------------------------------ fold (Shift+C)

	/**
	 * Fold the worn suit into its case, now: the pieces leave the body (stamped), the case goes into the inventory (else it is
	 * dropped at the feet). Returns the dropped item entity, or null (in the inventory / nothing worn). The Shift+C hold calls
	 * this at its end ({@link EraOneEject#ejectSuit}); the fold animation has played over the hold by then.
	 */
	public static ItemEntity fold(ServerPlayer player) {
		String suitId = IronManArmor.wornSuitId(player);
		Long animated = FOLDING.remove(player.getUUID());
		NonNullList<ItemStack> slots = EraOneEject.packSuit(player);
		if (slots == null || suitId == null) {
			return null;
		}
		ItemStack c = makeCase(slots, player.getUUID(), suitId);
		if (animated != null) {
			// keep the fold's clock running past the end (FOLD_END_HOLD): the plates stay gone and the case shows in the hand
			// until the emptied slots and the held case have synced
			startClock(player, PortableForms.MK3_ATTACHE_FOLD, false, animated, EraOneEject.HOLD_TICKS + FOLD_END_HOLD);
		}
		ServerLevel level = player.serverLevel();
		Vec3 at = player.position();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.9, at.z, 10, 0.25, 0.3, 0.25, 0.08);
		IronManSounds.play(player, IronManSounds.CASE_UNFOLD, 0.9f, 1.35f);
		IronManSounds.play(player, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.8f, 1.5f);
		IronManSounds.play(player, IronManSounds.SUIT_STORED, 0.9f, 1.0f);
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.folded").withStyle(ChatFormatting.GOLD), true);
		if (player.getMainHandItem().isEmpty()) {
			player.setItemInHand(InteractionHand.MAIN_HAND, c);
			return null;
		}
		if (player.getInventory().add(c)) {
			return null;
		}
		return player.drop(c, false);
	}

	/** Is the Shift+C fold animation running for this player (the hold is on)? */
	public static boolean foldAnimating(ServerPlayer player) {
		return FOLDING.containsKey(player.getUUID());
	}

	/** Every viewer animates the fold / unfold off this synced clock (no piece clocks -- the pose clock carries the form). */
	private static void startClock(ServerPlayer player, PortableForm form, boolean up, long start, int ticks) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		player.setAttached(ModAttachments.IRON_MAN_SUIT_FX, IronManSuitFx.EMPTY.withFaceplate(fx.faceplateAt())
				.withPose(PortableForms.poseKind(form, up), start, ticks, IronManSuitFx.STYLE_PORTABLE));
	}

	/** Ends the clock if it is still one of ours (another sequence may have taken it over since). */
	private static void endClock(ServerPlayer player, PortableForm form, boolean up) {
		if (IronManSuitFx.of(player).poseKind() == PortableForms.poseKind(form, up)) {
			IronManSuitFx.endPose(player);
		}
	}

	/** One tick of the fold hold's animation: sounds and sparks timed to the plates ({@code age} 0 .. HOLD_TICKS). */
	private static void foldFx(ServerPlayer p, long age) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		if (age == 1) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.7f, 1.3f);
		} else if (age == 4) {
			IronManSounds.play(p, IronManSounds.FACEPLATE_OPEN, 0.9f, 1.1f); // the faceplate lifts
		} else if (age == 8 || age == 13) {
			IronManSounds.play(p, IronManSounds.RELEASE, 0.7f, 1.2f); // the helmet peels back
			IronManSounds.play(p, SoundEvents.PISTON_CONTRACT, 0.5f, 1.6f);
		} else if (age == 15 || age == 18) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 1.45f); // the gauntlets open
		} else if (age >= 20 && age <= 38 && age % 4 == 0) {
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 1.2f + age / 120f); // arm / leg plates slide in
			IronManSounds.play(p, IronManSounds.CLAMP, 0.5f, 0.95f);
		} else if (age >= 40 && age <= 46 && age % 3 == 1) {
			IronManSounds.play(p, SoundEvents.PISTON_CONTRACT, 0.6f, 1.15f); // the torso folds
		} else if (age >= 47 && age <= 53 && age % 2 == 1) {
			IronManSounds.play(p, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.55f, 0.9f + (age - 47) * 0.08f); // the stack compresses
		} else if (age == 55) {
			IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.7f, 1.5f); // the latches snap
		}
		if (age >= 6 && age <= 46 && age % 3 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2 + 1.5 * (1.0 - age / 46.0), at.z, 2, 0.25, 0.1, 0.25, 0.04);
		}
	}

	// ------------------------------------------------------------------ unfold (right-click the case)

	/** Right-click with the case in {@code hand}: start the 3 s unfold. False (with a message) when it can't. */
	public static boolean beginUnfold(ServerPlayer player, InteractionHand hand) {
		ItemStack c = player.getItemInHand(hand);
		if (!(c.getItem() instanceof StarkAttacheItem)) {
			return false;
		}
		if (!TonyStark.hasPower(player)) {
			tell(player, "message.projecthero.ironman.armor_rejects", ChatFormatting.RED);
			return false;
		}
		UUID owner = owner(c);
		if (owner != null && !owner.equals(player.getUUID())) {
			tell(player, "message.projecthero.ironman.e1mk3.not_owner", ChatFormatting.RED);
			return false;
		}
		String suitId = suitId(c);
		if (SuitcaseContents.isEmpty(c) || suitId == null) {
			tell(player, "message.projecthero.ironman.e1mk3.case_empty", ChatFormatting.GOLD);
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(player)) {
			tell(player, "message.projecthero.gantry.already_suited", ChatFormatting.GOLD);
			return false;
		}
		if (UNFOLDING.containsKey(player.getUUID()) || IronManSuitUpManager.inTransition(player)) {
			return false;
		}
		NonNullList<ItemStack> slots = SuitcaseContents.read(c);
		int mask = 0;
		for (int bit = 0; bit < 4; bit++) {
			if (!slots.get(bit).isEmpty()) {
				mask |= 1 << bit;
			}
		}
		// the case's charge / integrity go live now (the pieces join over the next 3 s)
		IronManEnergy.loadFromStack(player, suitId, reference(c).copy());
		TonyStark.setActiveSuit(player, suitId);
		long now = player.level().getGameTime();
		int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
		UNFOLDING.put(player.getUUID(), new Unfold(hand, slot, now, suitId, mask));
		startClock(player, PortableForms.MK3_ATTACHE_UNFOLD, true, now, UNFOLD_TICKS);
		IronManSuitPlatformBlockEntity.setFrozen(player, true);
		IronManSounds.play(player, IronManSounds.SERVO, 0.7f, 1.25f);
		return true;
	}

	/** Is this player unfolding a case right now? */
	public static boolean unfolding(ServerPlayer player) {
		return UNFOLDING.containsKey(player.getUUID());
	}

	/** The worn-piece mask of a running unfold (bit 0 helmet .. 3 boots), or -1 (gametests). */
	public static int unfoldWornMask(ServerPlayer player) {
		Unfold u = UNFOLDING.get(player.getUUID());
		return u == null ? -1 : u.worn;
	}

	private static void tick(MinecraftServer server) {
		// the fold animation rides the Shift+C hold
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			UUID id = p.getUUID();
			boolean holding = EraOneEject.holding(p) && folds(IronManArmor.wornSuitId(p));
			Long start = FOLDING.get(id);
			if (holding && start == null) {
				long t = p.level().getGameTime();
				start = t - Math.round(EraOneEject.progress(p) * EraOneEject.HOLD_TICKS);
				FOLDING.put(id, start);
				startClock(p, PortableForms.MK3_ATTACHE_FOLD, false, start, EraOneEject.HOLD_TICKS + FOLD_END_HOLD);
			} else if (!holding && start != null) {
				FOLDING.remove(id); // let go early: the suit is whole again
				endClock(p, PortableForms.MK3_ATTACHE_FOLD, false);
				continue;
			}
			if (holding) {
				foldFx(p, p.level().getGameTime() - start);
			}
		}
		if (!FOLDING.isEmpty()) {
			FOLDING.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		}
		if (UNFOLDING.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Unfold>> it = UNFOLDING.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Unfold> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			Unfold u = e.getValue();
			if (!stillHolding(p, u) || !p.isAlive() || p.isShiftKeyDown() || foreignArmour(p, u)) {
				cancel(p, true);
				continue;
			}
			long t = p.level().getGameTime() - u.start;
			IronManSuitPlatformBlockEntity.setFrozen(p, true);
			step(p, u, (int) t);
			if (t >= UNFOLD_TICKS) {
				it.remove();
				finish(p, u);
			}
		}
	}

	/** Is the case still in the hand it was opened in (the same hotbar slot)? */
	private static boolean stillHolding(ServerPlayer p, Unfold u) {
		if (u.hand == InteractionHand.MAIN_HAND && p.getInventory().selected != u.slot) {
			return false;
		}
		return p.getItemInHand(u.hand).getItem() instanceof StarkAttacheItem;
	}

	/** Has something other than this unfold's pieces turned up in a slot it already filled? */
	private static boolean foreignArmour(ServerPlayer p, Unfold u) {
		for (int bit = 0; bit < 4; bit++) {
			if ((u.worn & (1 << bit)) != 0 && !IronManArmor.isPieceWorn(p, EQUIP[bit], u.suitId)) {
				return true;
			}
		}
		return false;
	}

	/** One tick of the unfold at frame {@code t}: pieces out of the case onto the body, sounds in time with the plates. */
	private static void step(ServerPlayer p, Unfold u, int t) {
		PortableForm form = PortableForms.MK3_ATTACHE_UNFOLD;
		for (int bit = 3; bit >= 0; bit--) {
			if ((u.pending & (1 << bit)) != 0 && t >= form.pieceOnAt(bit)) {
				putOn(p, u, bit);
			}
		}
		PortableForm.Beats b = form.beats();
		if (t == b.dropTo()) {
			IronManSounds.play(p, SoundEvents.NETHERITE_BLOCK_PLACE, 0.8f, 1.2f); // the case lands at the feet
			IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 1.0f, 1.0f);
		} else if (t == 12 || t == 15) {
			IronManSounds.play(p, SoundEvents.IRON_TRAPDOOR_OPEN, 0.8f, 1.3f + (t - 12) * 0.1f); // it splits into the foot plates
			IronManSounds.play(p, SoundEvents.PISTON_EXTEND, 0.5f, 1.5f); // the grips telescope up
		} else if (t == 20 || t == 25 || t == 29) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.8f, 0.9f + t / 100f); // the legs lock
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 1.1f);
		} else if (t == 31 || t == 35) {
			IronManSounds.play(p, SoundEvents.PISTON_EXTEND, 0.6f, 1.05f); // the chest and back wrap round
			IronManSounds.play(p, IronManSounds.CLAMP, 0.9f, 0.85f);
		} else if (t == 39 || t == 42) {
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7f, 1.3f); // the arms run down
		} else if (t == 46 || t == 48) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.9f, 1.4f); // the gauntlets close round the hands
		} else if (t == 51) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.8f, 1.15f); // the helmet comes over
		} else if (t == b.sealAt()) {
			IronManSounds.play(p, IronManSounds.FACEPLATE_SEAL, 1.0f, 1.0f);
		}
		if (t > b.dropTo() && t < 50 && t % 6 == 0) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.3f, 1.1f + p.getRandom().nextFloat() * 0.3f);
		}
		if (t > 14 && t < 56 && t % 2 == 0) {
			ServerLevel level = p.serverLevel();
			Vec3 at = p.position();
			double h = 0.1 + 1.8 * Math.min(1.0, (t - 14) / 42.0);
			level.sendParticles(t % 4 == 0 ? RED : GOLD, at.x, at.y + h, at.z, 2, 0.28, 0.05, 0.28, 0.0);
		}
		if (t % 10 == 0 && t < UNFOLD_TICKS) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.unfolding",
					Math.round(100f * t / UNFOLD_TICKS)).withStyle(ChatFormatting.GOLD), true);
		}
	}

	/** Move piece {@code bit} out of the case into its slot (whatever was there goes to the inventory / the feet). */
	private static void putOn(ServerPlayer p, Unfold u, int bit) {
		u.pending &= ~(1 << bit);
		ItemStack c = p.getItemInHand(u.hand);
		ItemStack piece = c.getItem() instanceof StarkAttacheItem
				? SuitcaseContents.take(c, IronManSuitUpManager.typeOf(EQUIP[bit])) : ItemStack.EMPTY;
		if (piece.isEmpty()) {
			return;
		}
		ItemStack old = p.getItemBySlot(EQUIP[bit]);
		if (!old.isEmpty() && !p.getInventory().add(old.copy())) {
			p.drop(old.copy(), false);
		}
		p.setItemSlot(EQUIP[bit], piece);
		u.worn |= 1 << bit;
		if (bit == 0) {
			p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false); // it builds on closed and seals at sealAt
		}
	}

	/** The end: the last pieces go on and the emptied case is used up -- in the same tick. */
	private static void finish(ServerPlayer p, Unfold u) {
		for (int bit = 3; bit >= 0; bit--) {
			if ((u.pending & (1 << bit)) != 0) {
				putOn(p, u, bit);
			}
		}
		ItemStack c = p.getItemInHand(u.hand);
		if (c.getItem() instanceof StarkAttacheItem && SuitcaseContents.isEmpty(c)) {
			p.setItemInHand(u.hand, ItemStack.EMPTY);
		}
		IronManSuitPlatformBlockEntity.setFrozen(p, false);
		endClock(p, PortableForms.MK3_ATTACHE_UNFOLD, true);
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.2, at.z, 12, 0.3, 0.5, 0.3, 0.1);
		IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.9f, 1.0f);
		IronManSounds.play(p, IronManSounds.POWER_UP, 0.8f, 1.1f);
		tell(p, "message.projecthero.ironman.e1mk3.unfolded", ChatFormatting.AQUA);
	}

	/**
	 * Stop a running unfold and put every piece it already put on back into the case it came from (if that case is gone --
	 * dropped, given away -- into a fresh case, handed over like a fold's). Safe to call when nothing runs.
	 */
	public static void cancel(ServerPlayer p, boolean say) {
		Unfold u = UNFOLDING.remove(p.getUUID());
		if (u == null) {
			return;
		}
		float energy = IronManEnergy.energy(p, u.suitId);
		float integrity = IronManEnergy.integrity(p, u.suitId);
		NonNullList<ItemStack> back = NonNullList.withSize(SuitcaseContents.SLOTS, ItemStack.EMPTY);
		int mask = 0;
		for (int bit = 0; bit < 4; bit++) {
			ItemStack worn = p.getItemBySlot(EQUIP[bit]);
			if ((u.worn & (1 << bit)) != 0 && worn.getItem() instanceof IronManArmorItem a && a.suitId().equals(u.suitId)) {
				ItemStack copy = worn.copy();
				IronManEnergy.stampStack(copy, energy, integrity);
				p.setItemSlot(EQUIP[bit], ItemStack.EMPTY);
				back.set(bit, copy);
				mask |= 1 << bit;
			}
		}
		if (mask != 0) {
			ItemStack c = findCase(p, u, mask);
			if (c != null) {
				NonNullList<ItemStack> slots = SuitcaseContents.read(c);
				for (int bit = 0; bit < 4; bit++) {
					if (!back.get(bit).isEmpty()) {
						slots.set(bit, back.get(bit));
					}
				}
				SuitcaseContents.write(c, slots);
			} else {
				ItemStack fresh = makeCase(back, p.getUUID(), u.suitId);
				if (!p.getInventory().add(fresh)) {
					p.drop(fresh, false);
				}
			}
		}
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		if (!IronManArmor.wearingAnyIronMan(p)) {
			TonyStark.setActiveSuit(p, "");
		}
		IronManSuitPlatformBlockEntity.setFrozen(p, false);
		endClock(p, PortableForms.MK3_ATTACHE_UNFOLD, true);
		if (say && p.isAlive()) {
			IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.7f, 1.4f);
			tell(p, "message.projecthero.ironman.e1mk3.unfold_cancelled", ChatFormatting.GRAY);
		}
	}

	/** The case to put a cancelled unfold's pieces back into: the one it came from, else one of the player's with room. */
	private static ItemStack findCase(ServerPlayer p, Unfold u, int mask) {
		ItemStack orig = u.hand == InteractionHand.OFF_HAND ? p.getOffhandItem()
				: u.slot >= 0 && u.slot < p.getInventory().items.size() ? p.getInventory().items.get(u.slot) : ItemStack.EMPTY;
		if (fits(p, orig, mask)) {
			return orig;
		}
		for (ItemStack s : p.getInventory().items) {
			if (fits(p, s, mask)) {
				return s;
			}
		}
		return fits(p, p.getOffhandItem(), mask) ? p.getOffhandItem() : null;
	}

	private static boolean fits(ServerPlayer p, ItemStack c, int mask) {
		if (!(c.getItem() instanceof StarkAttacheItem) || c.getCount() != 1) {
			return false;
		}
		UUID owner = owner(c);
		if (owner != null && !owner.equals(p.getUUID())) {
			return false;
		}
		NonNullList<ItemStack> slots = SuitcaseContents.read(c);
		for (int bit = 0; bit < 4; bit++) {
			if ((mask & (1 << bit)) != 0 && !slots.get(bit).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Gametests: finish a running unfold now. */
	public static void finishForTests(ServerPlayer p) {
		Unfold u = UNFOLDING.remove(p.getUUID());
		if (u != null) {
			finish(p, u);
		}
	}

	private static void tell(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable(key).withStyle(colour), true);
	}
}
