package com.projecthero.mod.ironman.ability.era1;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.StarkAttacheItem;
import com.projecthero.mod.ironman.item.SuitcaseContents;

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
 * the Mk III back on over {@link #UNFOLD_TICKS}: the case is held out, the latches pop, the plates climb out over you; sneaking
 * or switching item cancels. At the end the case is used up in the same tick the pieces go on, so the suit only ever exists
 * once -- in the case or on you.
 *
 * <p>Only the suits in {@link #ATTACHE_FOLD} fold this way (the Mk I / Mk II keep the standing eject, the rest their Suit Crate).
 * The unfold map is static per-world state, cleared in {@code ServerStateReset} and per player on logout.
 */
public final class EraOneAttache {
	/** One line to add a suit. */
	public static final Set<String> ATTACHE_FOLD = Set.of(EraOneMk3Moves.SUIT);
	/** The unfold back onto the body (3 s). */
	public static final int UNFOLD_TICKS = 60;
	/** The case's custom data: owner UUID + suit id. */
	public static final String TAG = "projecthero_attache";

	private record Unfold(InteractionHand hand, long start) {
	}

	private static final Map<UUID, Unfold> UNFOLDING = new ConcurrentHashMap<>();
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(0.8f, 0.08f, 0.06f), 1.2f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.2f);
	private static boolean initialized;

	private EraOneAttache() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneAttache::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> UNFOLDING.remove(handler.getPlayer().getUUID()));
	}

	public static void clearSessionState() {
		UNFOLDING.clear();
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
	 * dropped at the feet). Returns the dropped item entity, or null (in the inventory / nothing worn).
	 */
	public static ItemEntity fold(ServerPlayer player) {
		String suitId = IronManArmor.wornSuitId(player);
		NonNullList<ItemStack> slots = EraOneEject.packSuit(player);
		if (slots == null || suitId == null) {
			return null;
		}
		ItemStack c = makeCase(slots, player.getUUID(), suitId);
		ServerLevel level = player.serverLevel();
		Vec3 at = player.position();
		level.sendParticles(RED, at.x, at.y + 1.0, at.z, 30, 0.35, 0.6, 0.35, 0.0);
		level.sendParticles(GOLD, at.x, at.y + 1.0, at.z, 20, 0.35, 0.6, 0.35, 0.0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0, at.z, 16, 0.3, 0.6, 0.3, 0.1);
		IronManAbilityFx.play(player, IronManAbilityFx.MK3_ATTACHE, IronManAbilityFx.MK3_FOLD_TICKS);
		IronManSounds.play(player, IronManSounds.CASE_UNFOLD, 1.0f, 1.3f);
		IronManSounds.play(player, IronManSounds.CLAMP, 0.9f, 1.2f);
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
		if (SuitcaseContents.isEmpty(c) || suitId(c) == null) {
			tell(player, "message.projecthero.ironman.e1mk3.case_empty", ChatFormatting.GOLD);
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(player)) {
			tell(player, "message.projecthero.gantry.already_suited", ChatFormatting.GOLD);
			return false;
		}
		if (UNFOLDING.containsKey(player.getUUID())) {
			return false;
		}
		UNFOLDING.put(player.getUUID(), new Unfold(hand, player.level().getGameTime()));
		IronManSounds.play(player, IronManSounds.CASE_UNFOLD, 1.0f, 1.0f);
		IronManSounds.play(player, SoundEvents.IRON_TRAPDOOR_OPEN, 0.8f, 1.4f);
		return true;
	}

	/** Is this player unfolding a case right now? */
	public static boolean unfolding(ServerPlayer player) {
		return UNFOLDING.containsKey(player.getUUID());
	}

	private static void tick(MinecraftServer server) {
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
			ItemStack c = p.getItemInHand(u.hand());
			if (!p.isAlive() || p.isShiftKeyDown() || !(c.getItem() instanceof StarkAttacheItem) || SuitcaseContents.isEmpty(c)
					|| IronManArmor.wearingAnyIronMan(p)) {
				it.remove();
				if (p.isAlive()) {
					tell(p, "message.projecthero.ironman.e1mk3.unfold_cancelled", ChatFormatting.GRAY);
				}
				continue;
			}
			long t = p.level().getGameTime() - u.start();
			stepFx(p, t);
			if (t >= UNFOLD_TICKS) {
				it.remove();
				finish(p, u.hand());
			}
		}
	}

	private static void stepFx(ServerPlayer p, long t) {
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_ATTACHE);
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		// the plates climb up the body from the boots to the helmet as the unfold runs
		double h = p.getBbHeight() * Math.min(1.0, t / (double) UNFOLD_TICKS);
		if (t % 2 == 0) {
			level.sendParticles(t % 4 == 0 ? RED : GOLD, at.x, at.y + h, at.z, 6, 0.3, 0.05, 0.3, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + h, at.z, 2, 0.3, 0.05, 0.3, 0.05);
		}
		if (t % 12 == 6) {
			IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 0.9f + t / 120f);
			IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7f, 1.0f + t / 120f);
		}
		if (t == 4) {
			IronManSounds.play(p, IronManSounds.SERVO, 0.8f, 1.2f);
		}
		if (t % 10 == 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.unfolding", Math.round(100f * t / UNFOLD_TICKS))
					.withStyle(ChatFormatting.GOLD), true);
		}
	}

	private static final EquipmentSlot[] EQUIP = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** The case is used up and the suit goes on -- in the same tick, so the pieces are never in two places. */
	private static void finish(ServerPlayer p, InteractionHand hand) {
		ItemStack c = p.getItemInHand(hand);
		String suitId = suitId(c);
		NonNullList<ItemStack> pieces = SuitcaseContents.read(c);
		ItemStack ref = reference(c).copy();
		p.setItemInHand(hand, ItemStack.EMPTY);
		if (suitId != null && !ref.isEmpty()) {
			IronManEnergy.loadFromStack(p, suitId, ref);
			TonyStark.setActiveSuit(p, suitId);
		}
		for (int i = 0; i < 4; i++) {
			ItemStack s = pieces.get(i);
			if (s.isEmpty()) {
				continue;
			}
			ItemStack old = p.getItemBySlot(EQUIP[i]);
			if (!old.isEmpty() && !p.getInventory().add(old.copy())) {
				p.drop(old.copy(), false);
			}
			p.setItemSlot(EQUIP[i], s.copy());
		}
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.2, at.z, 16, 0.3, 0.5, 0.3, 0.1);
		level.sendParticles(GOLD, at.x, at.y + 1.2, at.z, 12, 0.3, 0.5, 0.3, 0.0);
		IronManSounds.play(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0f, 1.0f);
		IronManSounds.play(p, IronManSounds.FACEPLATE_SEAL, 0.9f, 1.0f);
		IronManSounds.play(p, IronManSounds.POWER_UP, 0.8f, 1.1f);
		tell(p, "message.projecthero.ironman.e1mk3.unfolded", ChatFormatting.AQUA);
	}

	/** Gametests: finish a running unfold now. */
	public static void finishForTests(ServerPlayer p) {
		Unfold u = UNFOLDING.remove(p.getUUID());
		if (u != null) {
			finish(p, u.hand());
		}
	}

	private static void tell(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable(key).withStyle(colour), true);
	}
}
