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
 * v0.17.7 (user) Mk III <b>Attache Fold</b>: on the Mk III Classic, Shift+C (held, see below) does not eject --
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
 *   <li><b>Fold</b> (round 2: like the Era II folds) -- hold Shift+C for the fold hold ({@code PortableDeploy.FOLD_HOLD_TICKS},
 *       {@link EraOneEject#holdTicks}); letting go before that does nothing. Once it completes, {@link #beginFold} starts a
 *       {@link #FOLD_TICKS} animation that plays by itself (the keys no longer matter): the unfold's frames backwards -- the
 *       faceplate lifts, the helmet folds down into the neck, the hands and feet fold in, the arms and legs collapse toward the
 *       body, the torso shrinks into the arc reactor, the case's halves swing out of the torso sides and close in front of the
 *       chest, and the right hand takes it down to the side. The pieces stay worn (their texels vanishing) until the last tick,
 *       when {@link #fold} moves them all into the case at once; the clock runs {@link #FOLD_END_HOLD} longer so no viewer sees
 *       the suit flash back before the empty slots sync. Held still, abilities and armour slots locked; death, logout or a
 *       dimension change stops it with the suit still on ({@link #abortFold}).</li>
 *   <li><b>Unfold</b>, out from the chest -- the case is raised to the chest, pressed flat on it and split, its halves swing
 *       round the torso and sink in while the chest plate spreads from the arc reactor; the shoulders, arms and hands, hips,
 *       legs and feet follow, then the neck and helmet, and the faceplate snaps down last. Each piece leaves the case for its
 *       slot at its form frame ({@link PortableForm#pieceOnAt}: chest 13, legs + boots 22, helmet 38), so a piece is always in
 *       exactly one place -- the case or the body; a cancel takes the worn ones back off into the case (or, if the case has
 *       gone, a fresh case), so nothing is ever lost or duplicated. The player is held still and the suit's abilities are
 *       locked while it runs.</li>
 * </ul>
 *
 * <p>Only the suits in {@link #ATTACHE_FOLD} fold this way (the Mk I / Mk II keep the standing eject, the rest their Suit Crate).
 * The unfold / fold maps are static per-world state, cleared in {@code ServerStateReset} and per player on logout.
 */
public final class EraOneAttache {
	/**
	 * One line to add a suit. v0.17.7 (user): + the Mk V -- its Shift+hold C picker's "Suitcase" runs this same fold
	 * ({@link EraOneMk5Cloak}; the Mk V never starts the Shift+C hold itself).
	 */
	public static final Set<String> ATTACHE_FOLD = Set.of(EraOneMk3Moves.SUIT, EraOneMk5Moves.SUIT,
			EraTwoMk6Moves.SUIT); // v0.17.7 Mk VI round (user): the Mk VI's picker "Suitcase" (its old briefcase fold is gone)
	/** The unfold back onto the body (3 s) -- the unfold form's whole clock. */
	public static final int UNFOLD_TICKS = 60;
	/** v0.17.7 (user) round 2: the fold animation (3 s) that plays by itself once the Shift+C fold hold is done. */
	public static final int FOLD_TICKS = 60;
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
	/** Players whose fold is playing (the Shift+C hold has completed): the game tick it started. */
	private static final Map<UUID, Long> FOLDING = new ConcurrentHashMap<>();
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(0.8f, 0.08f, 0.06f), 1.0f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.0f);
	/** v0.17.7 (user: "match the colours in the animation"): the Mk V's dust -- its gunmetal steel and red glow. */
	private static final DustParticleOptions MK5_STEEL = new DustParticleOptions(new org.joml.Vector3f(0.36f, 0.45f, 0.55f), 1.0f);
	private static final DustParticleOptions MK5_GLOW = new DustParticleOptions(new org.joml.Vector3f(0.84f, 0.12f, 0.07f), 1.0f);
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
		// (a running fold has not moved anything yet: stopping it leaves the suit worn, saved / dropped like any armour)
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			cancel(handler.getPlayer(), false);
			abortFold(handler.getPlayer());
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				cancel(p, false);
				abortFold(p);
			}
			return true;
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			cancel(player, true);
			abortFold(player);
		});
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

	// ------------------------------------------------------------------ fold from the inventory (middle-click)

	/** Inventory indices that count as "in your inventory" for the middle-click fold: the 36 main slots and the offhand (40). */
	private static boolean carriedIndex(int index) {
		return index >= 0 && index < 36 || index == 40;
	}

	/**
	 * The {@code Inventory} index of a carried (not worn) piece of {@code suitId} of each type, helmet .. boots; -1 where there is none.
	 * {@code prefer} wins for its own type (the clicked piece is the one folded).
	 */
	private static int[] carriedPieces(net.minecraft.world.entity.player.Player player, String suitId, int prefer) {
		int[] at = { -1, -1, -1, -1 };
		net.minecraft.world.entity.player.Inventory inv = player.getInventory();
		net.minecraft.world.item.ArmorItem.Type[] types = { net.minecraft.world.item.ArmorItem.Type.HELMET,
				net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
				net.minecraft.world.item.ArmorItem.Type.BOOTS };
		for (int i = 0; i <= 40; i++) {
			if (!carriedIndex(i)) {
				continue;
			}
			ItemStack s = inv.getItem(i);
			if (s.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && a.suitId().equals(suitId)) {
				for (int t = 0; t < 4; t++) {
					if (a.getType() == types[t] && (at[t] < 0 || i == prefer)) {
						at[t] = i;
					}
				}
			}
		}
		return at;
	}

	/**
	 * v0.17.7 (user: "for the iron man armours that can transform into a suitcase, if the suit is in your inventory make it so that if the
	 * player presses middle mouse button on any part of the armour while the full armour is in your inventory then it transforms into the
	 * suitcase"): may the carried piece at {@code index} fold its suit into the case (an attache suit, all four pieces carried)? Either
	 * side -- the client asks before sending, the server checks again.
	 */
	public static boolean canFoldFromInventory(net.minecraft.world.entity.player.Player player, int index) {
		if (player == null || !carriedIndex(index)) {
			return false;
		}
		ItemStack s = player.getInventory().getItem(index);
		if (!(s.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a) || !folds(a.suitId())) {
			return false;
		}
		for (int i : carriedPieces(player, a.suitId(), index)) {
			if (i < 0) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Fold the four carried pieces into the suit's attache case: the pieces (with their stamped integrity / energy) go into the case, which
	 * takes the clicked slot. Returns the case, or EMPTY when it could not fold.
	 */
	public static ItemStack foldFromInventory(ServerPlayer player, int index) {
		if (!canFoldFromInventory(player, index) || !com.projecthero.mod.ironman.TonyStark.hasPower(player)
				|| com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(player)) {
			return ItemStack.EMPTY;
		}
		String suitId = ((com.projecthero.mod.ironman.item.IronManArmorItem) player.getInventory().getItem(index).getItem()).suitId();
		int[] at = carriedPieces(player, suitId, index);
		NonNullList<ItemStack> slots = NonNullList.withSize(4, ItemStack.EMPTY);
		for (int t = 0; t < 4; t++) {
			slots.set(t, player.getInventory().getItem(at[t]).split(1));
		}
		ItemStack c = makeCase(slots, player.getUUID(), suitId);
		if (player.getInventory().getItem(index).isEmpty()) {
			player.getInventory().setItem(index, c);
		} else if (!player.getInventory().add(c)) {
			player.drop(c, false);
		}
		player.containerMenu.broadcastChanges();
		ServerLevel level = player.serverLevel();
		Vec3 at0 = player.position();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at0.x, at0.y + 0.9, at0.z, 10, 0.25, 0.3, 0.25, 0.08);
		IronManSounds.play(player, IronManSounds.CASE_UNFOLD, 0.9f, 1.35f);
		IronManSounds.play(player, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.8f, 1.5f);
		IronManSounds.play(player, IronManSounds.SUIT_STORED, 0.9f, 1.0f);
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.folded").withStyle(ChatFormatting.GOLD), true);
		return c;
	}

	// ------------------------------------------------------------------ fold (Shift+C)

	/**
	 * v0.17.7 (user) round 2 ("make it work similar to the other suit folds where player shifts and holds C for like 1 or 2
	 * seconds and then the animation happens"): the Shift+C fold hold is done ({@link EraOneEject#tick}) -- start the
	 * {@link #FOLD_TICKS} fold animation, which now plays by itself (letting go of C or Shift changes nothing). The wearer is
	 * held still and the suit's abilities and armour slots are locked while it runs; at its end {@link #fold} packs the
	 * pieces. Death, logout or a dimension change stops it with the suit still worn. False if it can't start.
	 */
	public static boolean beginFold(ServerPlayer player) {
		if (!folds(IronManArmor.wornSuitId(player)) || FOLDING.containsKey(player.getUUID()) || unfolding(player)
				|| IronManSuitUpManager.inTransition(player) || !player.isAlive()) {
			return false;
		}
		long now = player.level().getGameTime();
		FOLDING.put(player.getUUID(), now);
		startClock(player, PortableForms.MK3_ATTACHE_FOLD, false, now, FOLD_TICKS + FOLD_END_HOLD);
		IronManSuitPlatformBlockEntity.setFrozen(player, true);
		return true;
	}

	/** Stop a running fold animation without folding (the suit stays on). Safe to call when nothing runs. */
	public static void abortFold(ServerPlayer player) {
		if (FOLDING.remove(player.getUUID()) == null) {
			return;
		}
		endClock(player, PortableForms.MK3_ATTACHE_FOLD, false);
		IronManSuitPlatformBlockEntity.setFrozen(player, false);
	}

	/**
	 * Fold the worn suit into its case, now: the pieces leave the body (stamped), the case goes into the main hand if it is
	 * empty, else the inventory, else it is dropped at the feet. Returns the dropped item entity, or null (in the hand /
	 * inventory / nothing worn). The fold animation calls this at its end; the gametests call it directly.
	 */
	public static ItemEntity fold(ServerPlayer player) {
		String suitId = IronManArmor.wornSuitId(player);
		Long animated = FOLDING.remove(player.getUUID());
		if (animated != null) {
			IronManSuitPlatformBlockEntity.setFrozen(player, false);
		}
		NonNullList<ItemStack> slots = EraOneEject.packSuit(player);
		if (slots == null || suitId == null) {
			if (animated != null) {
				endClock(player, PortableForms.MK3_ATTACHE_FOLD, false);
			}
			return null;
		}
		ItemStack c = makeCase(slots, player.getUUID(), suitId);
		if (animated != null) {
			// keep the fold's clock running past the end (FOLD_END_HOLD): the plates stay gone and the case shows in the hand
			// until the emptied slots and the held case have synced
			startClock(player, PortableForms.MK3_ATTACHE_FOLD, false, animated, FOLD_TICKS + FOLD_END_HOLD);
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

	/** Is the fold animation running for this player (the Shift+C hold completed, the case not packed yet)? */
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

	/**
	 * One tick of the fold animation ({@code age} 0 .. FOLD_TICKS; the frames count down from 60): sounds and sparks timed to
	 * the plates -- faceplate up, the helmet folds into the neck, the hands / feet fold in, the limbs collapse toward the body,
	 * the torso into the arc reactor, the case's halves close in front of the chest and the latches snap.
	 */
	private static void foldFx(ServerPlayer p, long age) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		if (age == 1) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.7f, 1.3f);
		} else if (age == 5) {
			IronManSounds.play(p, IronManSounds.FACEPLATE_OPEN, 0.9f, 1.1f); // the faceplate lifts
		} else if (age == 11 || age == 16) {
			IronManSounds.play(p, IronManSounds.RELEASE, 0.7f, 1.2f); // the helmet folds down into the neck
			IronManSounds.play(p, SoundEvents.PISTON_CONTRACT, 0.5f, 1.6f);
		} else if (age == 26 || age == 30) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 1.45f); // the gauntlets open
		} else if (age >= 22 && age <= 38 && age % 4 == 0) {
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 1.2f + age / 120f); // arms / legs fold in
			IronManSounds.play(p, IronManSounds.CLAMP, 0.5f, 0.95f);
		} else if (age >= 37 && age <= 46 && age % 3 == 1) {
			IronManSounds.play(p, SoundEvents.PISTON_CONTRACT, 0.6f, 1.15f); // the torso shrinks into the chest
		} else if (age == 44 || age == 47) {
			IronManSounds.play(p, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.6f, 1.0f + (age - 44) * 0.1f); // the halves close
		} else if (age == 49) {
			IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.7f, 1.5f); // the latches snap
		}
		if (age >= 6 && age <= 46 && age % 3 == 0) {
			// sparks drifting in toward the chest
			double h = 1.25 + 0.55 * (1.0 - age / 46.0) * ((age / 3) % 2 == 0 ? 1.0 : -1.4);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + h, at.z, 2, 0.25 * (1.0 - age / 60.0), 0.1, 0.25, 0.04);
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
		// v0.17.7 (user) round 2: a started fold plays by itself (no key needs to stay down)
		for (Iterator<Map.Entry<UUID, Long>> it = FOLDING.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Long> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			if (!p.isAlive() || !folds(IronManArmor.wornSuitId(p))) {
				abortFold(p); // the suit came off some other way: nothing to fold
				continue;
			}
			long age = p.level().getGameTime() - e.getValue();
			IronManSuitPlatformBlockEntity.setFrozen(p, true);
			foldFx(p, age);
			if (age >= FOLD_TICKS) {
				fold(p); // removes the entry (ConcurrentHashMap: safe while iterating)
			}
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
		// v0.17.7 (user) round 2: out from the chest -- the case is pressed to the chest and split, the torso spreads from the
		// arc reactor, then the arms and legs run out, the gauntlets and boots lock, the helmet rises and the faceplate seals
		PortableForm.Beats b = form.beats();
		if (t == b.dropTo()) {
			IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 1.0f, 1.0f); // pressed to the chest: the latches spring
		} else if (t == 12 || t == 14) {
			IronManSounds.play(p, SoundEvents.IRON_TRAPDOOR_OPEN, 0.8f, 1.3f + (t - 12) * 0.1f); // it splits open
			IronManSounds.play(p, SoundEvents.PISTON_EXTEND, 0.5f, 1.5f);
		} else if (t == 17 || t == 21) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.9f, 0.85f); // the chest and back lock round the torso
		} else if (t == 23 || t == 27) {
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7f, 1.2f); // the arms and legs run out
			IronManSounds.play(p, IronManSounds.CLAMP, 0.6f, 1.0f);
		} else if (t == 31 || t == 34) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.9f, 1.4f); // the gauntlets close round the hands
		} else if (t == 36 || t == 38) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.8f, 1.1f); // the boots lock
		} else if (t == 42 || t == 46) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.8f, 1.15f); // the helmet comes up from the neck
		} else if (t == b.sealAt()) {
			IronManSounds.play(p, IronManSounds.FACEPLATE_SEAL, 1.0f, 1.0f);
		}
		if (t > b.dropTo() && t < 50 && t % 6 == 0) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.3f, 1.1f + p.getRandom().nextFloat() * 0.3f);
		}
		if (t > 12 && t < 54 && t % 2 == 0) {
			// sparks spreading out from the chest
			ServerLevel level = p.serverLevel();
			Vec3 at = p.position();
			double spread = Math.min(1.0, (t - 12) / 30.0);
			boolean mk5 = StarkAttacheItem.isMk5Suit(u.suitId);
			level.sendParticles(t % 4 == 0 ? (mk5 ? MK5_GLOW : RED) : (mk5 ? MK5_STEEL : GOLD), at.x, at.y + 1.25, at.z, 2, 0.12 + 0.2 * spread, 0.1 + 0.6 * spread,
					0.12 + 0.2 * spread, 0.0);
		}
		// v0.17.7 round 4 (user: "remove the unfolding percentage"): no "Unfolding... x%" on the action bar any more -- the
		// animation shows the progress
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
		// v0.17.7 (user): the Mk V folds into the same case -- its own "online" line
		tell(p, EraOneMk5Moves.SUIT.equals(u.suitId) ? "message.projecthero.ironman.e1mk5.unfolded" : "message.projecthero.ironman.e1mk3.unfolded",
				ChatFormatting.AQUA);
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
