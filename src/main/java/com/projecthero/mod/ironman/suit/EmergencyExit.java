package com.projecthero.mod.ironman.suit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "build them all please in order", the wrecked suit in the film): a worn suit that runs out of integrity throws its
 * wearer out instead of staying on as dead weight (it used to give Slowness IV and Weakness II). The front bursts open, they are
 * flung backwards and up, safe from the fall, and the suit is left as what it can be left as: a Sentry Mode suit on its knees
 * ({@link IronManSentryEntity#wreck}), an older one by its own eject (attache case, Suit Crate, standing suit), or, with no room, over
 * lava or over nothing, in the wearer's pack. Never destroyed, and no extra life: the hit that broke it still landed.
 *
 * <p>A broken suit that got onto somebody some other way comes off into the pack with a word about repairs. The Hulkbuster keeps its own
 * wreck. Static state: {@code ServerStateReset}.
 */
public final class EmergencyExit {
	/** A broken suit put on some other way stays on this long (a Gantry floor repairs it in that time). */
	public static final int SHED_TICKS = 30;
	/** How far down there must be something solid for the suit to drop to. */
	private static final int DROP_CHECK = 48;

	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** Broke while worn just now: the exit is due. */
	private static final Map<UUID, String> DUE = new ConcurrentHashMap<>();
	/** Wearing a broken suit since (game time). */
	private static final Map<UUID, Long> BROKEN = new ConcurrentHashMap<>();

	private EmergencyExit() {
	}

	public static void clearSessionState() {
		DUE.clear();
		BROKEN.clear();
	}

	public static void forget(UUID player) {
		DUE.remove(player);
		BROKEN.remove(player);
	}

	/** The hit that took the last of {@code suit}'s integrity just landed. The exit follows on the next suit tick (nothing changes slots inside a hit). */
	public static void broke(ServerPlayer player, IronManSuit suit) {
		if (!suit.hulkbuster()) {
			DUE.put(player.getUUID(), suit.id());
		}
	}

	/** Every suit tick: {@code broken} = the worn suit is at 0 integrity. */
	public static void tick(ServerPlayer player, IronManSuit suit, boolean broken) {
		if (!broken || IronManEnergy.integrity(player, suit.id()) > 0f) {
			forget(player.getUUID());
			return;
		}
		boolean sealed = com.projecthero.mod.ironman.HulkbusterHealth.has(suit.id());
		if (sealed) {
			com.projecthero.mod.ironman.HulkbusterShield.keepSafe(player); // v0.18.11: the hit that broke a Hulkbuster stops there
		}
		if (!player.isAlive() || com.projecthero.mod.squad.SquadKnockdown.isKnocked(player) || IronManSuitUpManager.inTransition(player) || EraOneAttache.foldAnimating(player)
				|| EraOneAttache.unfolding(player) || EraOneEject.domeBusy(player) || IronManSentryEntity.steppingIn(player)) {
			return; // whatever is moving the suit right now finishes first
		}
		if (suit.id().equals(DUE.get(player.getUUID()))) {
			forget(player.getUUID());
			exit(player, suit);
			if (sealed) {
				com.projecthero.mod.ironman.HulkbusterShield.keepSafe(player);
			}
			return;
		}
		if (EraOneEject.holding(player)) {
			return; // they are taking it off themselves
		}
		long now = player.level().getGameTime();
		if (now - BROKEN.computeIfAbsent(player.getUUID(), k -> now) >= SHED_TICKS) {
			forget(player.getUUID());
			shed(player, suit);
			say(player, "put_away");
		}
	}

	/** Out, now. Returns where the suit went: 0 the pack, 1 left as a wreck, 2 its own eject. */
	public static int exit(ServerPlayer player, IronManSuit suit) {
		ServerLevel level = player.serverLevel();
		if (player.isPassenger()) {
			player.stopRiding();
		}
		IronManSuitTicker.onDisabled(player, suit);
		float yaw = player.getYRot();
		var at = player.position();
		int how = 0;
		if (safe(player)) {
			if (EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suit.id())) {
				how = IronManSentryEntity.wreck(player) != null ? 1 : 0;
			} else if (suit.eraOne() || EraOneAttache.folds(suit.id())) {
				int mask = com.projecthero.mod.ironman.gantry.StarkGantry.wornMask(player, suit.id());
				EraOneEject.ejectSuit(player);
				if (EraOneAttache.folds(suit.id())) {
					SuitShed.play(player, suit.id(), mask); // into its case, but not in the blink of an eye
				}
				how = 2;
			}
		}
		if (IronManArmor.wearingAnyIronMan(player)) { // an odd piece, or nowhere to leave it
			shed(player, suit);
		}
		EraOneEject.launch(player, yaw);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1.2, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.1, at.z, 5, 0.3, 0.4, 0.3, 0.05);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.1, at.z, 30, 0.4, 0.5, 0.4, 0.3);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
		IronManSounds.play(player, IronManSounds.RELEASE, 1.0f, 0.6f);
		say(player, how == 1 ? "wreck" : how == 2 ? "ejected" : "pack");
		return how;
	}

	/** Room for the suit where they are, and ground under it that isn't lava or nothing at all. */
	private static boolean safe(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		if (player.isInLava() || !level.noCollision(player, player.getDimensions(net.minecraft.world.entity.Pose.STANDING)
				.makeBoundingBox(player.position().add(0, 0.05, 0)).deflate(0.05))) {
			return false;
		}
		BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
		for (int i = 0; i <= DROP_CHECK && pos.getY() >= level.getMinBuildHeight(); i++) {
			if (level.getFluidState(pos).is(FluidTags.LAVA)) {
				return false;
			}
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return true;
			}
			pos.move(0, -1, 0);
		}
		return false;
	}

	/** Every worn piece of {@code suit} into the pack (or at their feet if it is full), carrying its 0 integrity. */
	private static void shed(ServerPlayer player, IronManSuit suit) {
		float energy = IronManEnergy.energy(player, suit.id());
		IronManSuitTicker.onDisabled(player, suit);
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = player.getItemBySlot(slot);
			if (worn.getItem() instanceof IronManArmorItem a && a.suitId().equals(suit.id())) {
				ItemStack copy = worn.copy();
				IronManEnergy.stampStack(copy, energy, 0f);
				player.setItemSlot(slot, ItemStack.EMPTY);
				IronManSuitUpManager.giveBack(player, copy);
			}
		}
		if (!IronManArmor.wearingAnyIronMan(player)) {
			TonyStark.setActiveSuit(player, "");
		}
		player.inventoryMenu.broadcastChanges();
	}

	/** A carried suit about to go on by itself: true (with a word about repairs) if it is broken. */
	public static boolean refuses(ServerPlayer player, String suitId) {
		for (ArmorItem.Type type : new ArmorItem.Type[] { ArmorItem.Type.CHESTPLATE, ArmorItem.Type.HELMET, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
			int i = IronManSuitUpManager.findInInventory(player, suitId, type);
			if (i >= 0) {
				return refuses(player, suitId, player.getInventory().getItem(i));
			}
		}
		return false;
	}

	public static boolean refuses(ServerPlayer player, String suitId, ItemStack piece) {
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit == null || suit.hulkbuster() || EraFour.nano(suitId) || piece.isEmpty() || IronManEnergy.stackIntegrity(piece, suitId) > 0f) {
			return false;
		}
		say(player, "refused");
		return true;
	}

	public static void say(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.broken." + key).withStyle(ChatFormatting.RED), true);
	}
}
