package com.projecthero.mod.backpack;

import java.util.List;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;

/**
 * v0.17.5 (user: "can you add backpacks to the mod please"): registration, the back slot and the bedroll. Five tiers
 * ({@link BackpackTier}), the menu, the upgrade recipe type, the Open Backpack key's payload.
 *
 * <p>v0.18.3 (user: "they shouldn't automatically go onto your back..."): a backpack is only worn after you press <b>Equip on
 * back</b> in its screen. The worn backpack lives in {@link #BACK} (the real stack, contents and all: saved, never synced),
 * {@link #WORN} is the contents-free copy every client draws. B opens only the worn one; its screen has <b>Take off</b>. Every
 * backpack has a bed slot ({@link #BED}); with a bed in it, <b>Lay out bedroll</b> sleeps you where you stand like Aizawa's
 * Sleeping Bag (the night is skipped, the spawn point never moves). Existing worlds: on a player's first join after the update the
 * backpack that used to be drawn on their back (the best one carried, not in a hand) is moved onto their back ({@link #MIGRATED}).
 * No static state, so nothing to clear in {@code ServerStateReset}. See {@code docs/BACKPACKS_REFERENCE.md}.
 */
public final class BackpackMod {
	public static final Item LEATHER = item(BackpackTier.LEATHER, new Item.Properties().stacksTo(1));
	public static final Item IRON = item(BackpackTier.IRON, new Item.Properties().stacksTo(1));
	public static final Item GOLD = item(BackpackTier.GOLD, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item DIAMOND = item(BackpackTier.DIAMOND, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item NETHERITE = item(BackpackTier.NETHERITE, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

	public static final MenuType<BackpackMenu> MENU = Registry.register(BuiltInRegistries.MENU, ProjectHeroMod.id("backpack"),
			new ExtendedScreenHandlerType<>(BackpackMenu::new, BackpackMenu.OpenData.CODEC));

	public static final RecipeSerializer<BackpackUpgradeRecipe> UPGRADE_SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
			ProjectHeroMod.id("backpack_upgrade"), new BackpackUpgradeRecipe.Serializer());

	/** v0.18.3: the bed in a backpack's bed slot (absent = none). Travels with the backpack (upgrades and dye keep it). */
	public static final DataComponentType<ItemStack> BED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectHeroMod.id("backpack_bed"),
			DataComponentType.<ItemStack>builder().persistent(ItemStack.CODEC).networkSynchronized(ItemStack.STREAM_CODEC).build());

	/**
	 * v0.18.3: the backpack on this player's back, the real stack with its contents (absent = none). Saved, kept with
	 * keepInventory (otherwise dropped on death with the rest), never synced: clients see {@link #WORN}.
	 */
	public static final AttachmentType<ItemStack> BACK = AttachmentRegistry.create(ProjectHeroMod.id("backpack_back"),
			builder -> builder.persistent(ItemStack.OPTIONAL_CODEC).copyOnDeath());

	/** v0.18.3: this player's carried backpack has been moved onto the new back slot once (existing worlds). Saved. */
	public static final AttachmentType<Boolean> MIGRATED = AttachmentRegistry.create(ProjectHeroMod.id("backpack_back_migrated"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	/**
	 * The backpack drawn on this player's back (absent = none): a contents-free copy of {@link #BACK}, so trackers see the tier
	 * and the dye without being sent what is inside. Synced to everyone, not saved.
	 */
	public static final AttachmentType<ItemStack> WORN = AttachmentRegistry.create(ProjectHeroMod.id("backpack_worn"),
			builder -> builder.syncWith(ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.3: asleep on a bedroll; the value is the bed's {@link DyeColor} id (the bedroll's colour). Synced to everyone, not saved. */
	public static final AttachmentType<Integer> BEDROLL = AttachmentRegistry.create(ProjectHeroMod.id("backpack_bedroll"),
			builder -> builder.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	private static final int WORN_PERIOD = 5;

	private BackpackMod() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playC2S().register(OpenBackpackPayload.TYPE, OpenBackpackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OpenBackpackPayload.TYPE, (payload, context) -> openKey(context.player()));
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(entries -> {
			for (Item i : all()) {
				entries.accept(i);
			}
		});
		for (Item i : all()) {
			CauldronInteraction.WATER.map().put(i, CauldronInteraction.DYED_ITEM); // wash the dye off, like leather armour
		}
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % WORN_PERIOD != 0) {
				return;
			}
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				updateWorn(p);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> migrate(handler.getPlayer()));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
		// the bedroll: vanilla wakes anyone whose "bed" is not a bed block; both sides check, so the synced flag is what both see
		EntitySleepEvents.ALLOW_BED.register((entity, sleepingPos, state, vanillaResult) -> !vanillaResult && onBedroll(entity) ? InteractionResult.SUCCESS
				: InteractionResult.PASS);
		EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, sleepingPos, dir) -> dir == null && onBedroll(entity)
				? Direction.fromYRot(entity.getYRot()).getOpposite()
				: dir);
		EntitySleepEvents.STOP_SLEEPING.register((entity, sleepingPos) -> {
			if (!entity.level().isClientSide() && entity.hasAttached(BEDROLL)) {
				entity.removeAttached(BEDROLL);
			}
		});
	}

	/** Every backpack, lowest tier first. */
	public static List<Item> all() {
		return List.of(LEATHER, IRON, GOLD, DIAMOND, NETHERITE);
	}

	public static Item forTier(BackpackTier tier) {
		return switch (tier) {
			case LEATHER -> LEATHER;
			case IRON -> IRON;
			case GOLD -> GOLD;
			case DIAMOND -> DIAMOND;
			case NETHERITE -> NETHERITE;
		};
	}

	// ------------------------------------------------------------------ the back slot

	/** The backpack on {@code p}'s back (the stored stack itself), or {@link ItemStack#EMPTY}. Server side. */
	public static ItemStack back(Player p) {
		ItemStack s = p.getAttached(BACK);
		return s == null ? ItemStack.EMPTY : s;
	}

	public static boolean wearing(Player p) {
		return BackpackItem.isBackpack(back(p));
	}

	/**
	 * Before v0.18.3: the inventory slot of the backpack that was drawn on the back -- highest tier, then the earliest slot
	 * (hotbar, main rows, then the offhand), the main hand and the offhand skipped. Now only used to move it onto the back once.
	 * With {@code includeHands} true the hands count too. -1 = none.
	 */
	public static int bestSlot(Player p, boolean includeHands) {
		Inventory inv = p.getInventory();
		int best = -1;
		int bestTier = -1;
		for (int i = 0; i <= Inventory.SLOT_OFFHAND; i++) {
			if (i >= inv.items.size() && i != Inventory.SLOT_OFFHAND) {
				continue; // armour slots
			}
			if (!includeHands && (i == inv.selected || i == Inventory.SLOT_OFFHAND)) {
				continue;
			}
			ItemStack s = inv.getItem(i);
			BackpackTier t = BackpackItem.tierOf(s);
			if (t != null && t.ordinal() > bestTier) {
				best = i;
				bestTier = t.ordinal();
			}
		}
		return best;
	}

	/** Existing worlds, once per player: the backpack that used to be drawn on their back stays there (public for tests). */
	public static boolean migrate(ServerPlayer p) {
		if (Boolean.TRUE.equals(p.getAttached(MIGRATED))) {
			return false;
		}
		p.setAttached(MIGRATED, true);
		if (wearing(p)) {
			return false;
		}
		int slot = bestSlot(p, false);
		if (slot < 0) {
			return false;
		}
		ItemStack s = p.getInventory().getItem(slot);
		p.getInventory().setItem(slot, ItemStack.EMPTY);
		p.setAttached(BACK, s);
		updateWorn(p);
		p.sendSystemMessage(Component.translatable("message.projecthero.backpack.migrated", Component.keybind("key.projecthero.open_backpack")
				.withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Open Backpack key: only the backpack on your back. */
	public static void openKey(ServerPlayer p) {
		if (p.isSpectator()) {
			return;
		}
		if (!wearing(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.backpack.none").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		BackpackItem.openBack(p);
	}

	/**
	 * Equip on back: the backpack in inventory slot {@code invSlot} goes onto the back, contents and all. A backpack already on
	 * the back swaps into that slot. Returns false (and changes nothing) if there is no backpack there.
	 */
	public static boolean equip(ServerPlayer p, int invSlot) {
		ItemStack s = p.getInventory().getItem(invSlot);
		if (!BackpackItem.isBackpack(s) || p.isSpectator()) {
			return false;
		}
		ItemStack old = back(p);
		p.getInventory().setItem(invSlot, BackpackItem.isBackpack(old) ? old : ItemStack.EMPTY);
		p.setAttached(BACK, s);
		updateWorn(p);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.9f, 0.9f);
		return true;
	}

	/**
	 * Take off: the worn backpack goes into the inventory, or is dropped at your feet if it is full. Returns the inventory slot it
	 * went to, -1 if it was dropped, -2 if nothing was worn.
	 */
	public static int takeOff(ServerPlayer p) {
		ItemStack s = back(p);
		if (!BackpackItem.isBackpack(s)) {
			return -2;
		}
		p.removeAttached(BACK);
		updateWorn(p);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.9f, 1.2f);
		Inventory inv = p.getInventory();
		// into the empty hand if there is one, else the first free slot
		int slot = inv.getItem(inv.selected).isEmpty() ? inv.selected : inv.getFreeSlot();
		if (slot < 0) {
			p.drop(s, false, false);
			p.displayClientMessage(Component.translatable("message.projecthero.backpack.dropped").withStyle(ChatFormatting.GRAY), true);
			return -1;
		}
		inv.setItem(slot, s);
		return slot;
	}

	/** On death (after vanilla dropped the inventory): the worn backpack drops with it, unless keepInventory keeps it. */
	static void onDeath(ServerPlayer p) {
		ItemStack s = p.getAttached(BACK);
		if (s == null) {
			return;
		}
		if (s.isEmpty()) {
			p.removeAttached(BACK);
			return;
		}
		if (p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || p.isSpectator()) {
			return; // copied over on respawn
		}
		p.removeAttached(BACK);
		p.removeAttached(WORN);
		p.drop(s, true, false);
	}

	/** Re-syncs the backpack drawn on this player's back when it changed (public for tests). */
	public static void updateWorn(ServerPlayer p) {
		ItemStack on = p.isSpectator() ? ItemStack.EMPTY : back(p);
		ItemStack have = p.getAttached(WORN);
		if (!BackpackItem.isBackpack(on)) {
			if (have != null) {
				p.removeAttached(WORN);
			}
			return;
		}
		ItemStack want = on.copyWithCount(1);
		want.remove(DataComponents.CONTAINER);
		want.remove(BED);
		if (have == null || !ItemStack.isSameItemSameComponents(have, want)) {
			p.setAttached(WORN, want);
		}
	}

	// ------------------------------------------------------------------ the bed slot and the bedroll

	public static boolean isBed(ItemStack s) {
		return !s.isEmpty() && s.is(ItemTags.BEDS);
	}

	/** The bed in this backpack's bed slot, or {@link ItemStack#EMPTY}. */
	public static ItemStack bed(ItemStack backpack) {
		ItemStack b = backpack.get(BED);
		return b == null ? ItemStack.EMPTY : b;
	}

	public static void setBed(ItemStack backpack, ItemStack bed) {
		if (bed.isEmpty()) {
			backpack.remove(BED);
		} else if (!ItemStack.matches(bed(backpack), bed)) {
			backpack.set(BED, bed.copy());
		}
	}

	/** The bed's colour (a modded bed without one counts as red, vanilla's default). */
	public static DyeColor bedColor(ItemStack bed) {
		return bed.getItem() instanceof BlockItem bi && bi.getBlock() instanceof BedBlock bb ? bb.getColor() : DyeColor.RED;
	}

	/** Client-safe: asleep on a backpack bedroll. */
	public static boolean onBedroll(LivingEntity e) {
		return e.isSleeping() && e.hasAttached(BEDROLL);
	}

	/**
	 * Lay out bedroll: sleeps {@code p} where they stand, with Aizawa's Sleeping Bag's rules and messages (night or a thunderstorm,
	 * solid ground, no monsters close by, beds must work in this dimension; the spawn point never moves). Returns null on success,
	 * else the refusal's lang key.
	 */
	public static String layOutBedroll(ServerPlayer p, ItemStack bed) {
		if (!isBed(bed)) {
			return "message.projecthero.backpack.no_bed";
		}
		int color = bedColor(bed).getId();
		return com.projecthero.mod.quirk.erasure.ErasureSleepingBag.trySleep(p, () -> p.setAttached(BEDROLL, color));
	}

	private static Item item(BackpackTier tier, Item.Properties props) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(tier.id() + "_backpack"), new BackpackItem(tier, props));
	}
}
