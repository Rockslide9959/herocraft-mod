package com.projecthero.mod.ironman.gear;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/**
 * v0.15.1: <b>Stark Gear</b> -- the gear slot Tony Stark wears beside the suit, opened with Sneak + N ({@link StarkGearMenu}).
 *
 * <p>v0.17.7 (user: "for now only have the micro repeater implant please but make the stark gear screen better"): the Stark Glasses
 * and the Colantotte Bracelets are gone. The one item the slot takes is the <b>Subdermal Micro-Repeaters</b> implant
 * ({@link MicroRepeatersItem}), and it is the only remote suit-call gear:
 * <ul>
 *   <li>with it worn, EVERY suit can be called (Mark 1 to 9): Mk VI and later come in as the twelve-part fly-in
 *       ({@code MicroRepeaterCall}), the rest by the ordinary whole-suit delivery; without it no suit is called (silently, as since
 *       v0.15.7). Putting on a suit you carry, the platform / Gantry suit-ups and standing suits never needed gear and still don't;</li>
 *   <li>it arms Protocol Phoenix (which still only brings a Mark {@value #PHOENIX_MIN_MARK} or later suit).</li>
 * </ul>
 * Old glasses / bracelet stacks load as {@link RetiredGearItem} and turn into Micro-Repeaters -- in the slot, in an inventory, or
 * the moment they are picked up out of a container.
 *
 * <p>The slot is the {@link ModAttachments#STARK_GEAR} attachment (persistent, synced to everyone). Death without keepInventory
 * drops what is worn where you died, like the rest of the inventory.
 */
public final class StarkGear {
	public static final MenuType<StarkGearMenu> MENU = Registry.register(BuiltInRegistries.MENU,
			ProjectHeroMod.id("stark_gear"), new MenuType<>(StarkGearMenu::new, FeatureFlags.VANILLA_SET));

	private StarkGear() {
	}

	/** Client -> server: Sneak + N as Tony Stark -- open the Stark Gear screen. Re-validated here. */
	public record OpenPayload() implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<OpenPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("stark_gear_open"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenPayload> CODEC = StreamCodec.unit(new OpenPayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * v0.17.7 (user): server -> client, the Stark Gear screen's live status the client cannot work out on its own -- how many Suit
	 * Platforms are bound to you and how many suits you could call right now. Sent on opening and whenever the slot changes.
	 */
	public record StatusPayload(int platforms, int callable) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<StatusPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("stark_gear_status"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StatusPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, StatusPayload::platforms, ByteBufCodecs.VAR_INT, StatusPayload::callable, StatusPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void initialize() {
		PayloadTypeRegistry.playC2S().register(OpenPayload.TYPE, OpenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(StatusPayload.TYPE, StatusPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OpenPayload.TYPE, (payload, context) -> openMenu(context.player()));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
	}

	// ---------------------------------------------------------------- state

	/** What is in the Stark Gear slot (empty = nothing). Never mutate the returned stack. */
	public static ItemStack gear(Player player) {
		return player.getAttachedOrElse(ModAttachments.STARK_GEAR, ItemStack.EMPTY);
	}

	/** v0.17.7 (user): true while the Subdermal Micro-Repeaters are in the Stark Gear slot. Works on both sides. */
	public static boolean hasRepeaters(Player player) {
		return gear(player).getItem() instanceof MicroRepeatersItem;
	}

	/** v0.18.11 (user): is the House Party Protocol in the Stark Gear slot? Works on both sides. */
	public static boolean hasParty(Player player) {
		return gear(player).getItem() instanceof HousePartyItem;
	}

	/** Can {@code stack} go in the Stark Gear slot? (The Micro-Repeaters or, v0.18.11, the House Party Protocol: one of them.) */
	public static boolean isGear(ItemStack stack) {
		return stack.getItem() instanceof MicroRepeatersItem || stack.getItem() instanceof HousePartyItem;
	}

	/** Replace the slot's contents (a copy is stored; empty clears it). Server-side -- syncs to every client. */
	public static void setGear(Player player, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			player.removeAttached(ModAttachments.STARK_GEAR);
		} else {
			player.setAttached(ModAttachments.STARK_GEAR, stack.copyWithCount(1));
		}
		if (player instanceof ServerPlayer sp && sp.containerMenu instanceof StarkGearMenu) {
			sendStatus(sp);
		}
	}

	/**
	 * Put {@code stack} (one item of it) on. Returns what came out of the slot (empty if it was empty), or {@code stack} itself
	 * untouched if it isn't Stark Gear. The caller shrinks {@code stack} by one on success.
	 */
	public static ItemStack equip(ServerPlayer player, ItemStack stack) {
		if (!isGear(stack)) {
			return stack;
		}
		ItemStack old = gear(player).copy();
		setGear(player, stack);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
		return old;
	}

	/** Take the gear off; returns it (empty if nothing was worn). The caller must put the result somewhere. */
	public static ItemStack unequip(ServerPlayer player) {
		ItemStack old = gear(player).copy();
		setGear(player, ItemStack.EMPTY);
		return old;
	}

	// ---------------------------------------------------------------- suit calling

	/** May this player call suits at all right now? (The Micro-Repeaters are worn.) */
	public static boolean canCall(Player player) {
		return hasRepeaters(player);
	}

	/**
	 * v0.17.7 (user: "the micro repeater should only be able to call mark 6, 7, 8 and 9"): may this player call {@code suitId}? With
	 * the Micro-Repeaters worn: the Mk VI ({@code mark_2}), Mk VII ({@code mark_6}), Mk VIII ({@code mark_vii}) and Mk IX
	 * ({@code mark_9}) only. Works on both sides.
	 */
	public static boolean canCall(Player player, String suitId) {
		return hasRepeaters(player) && (com.projecthero.mod.ironman.suit.MicroRepeaterCall.callable(suitId)
				|| plainCallForTests(player) && suitId != null && IronManSuits.byId(suitId) != null);
	}

	/**
	 * GameTests only: a pair tagged {@value #TEST_PLAIN_CALL} calls every suit (any mark) by the older deliveries (couriers, the Mark 7
	 * pod, the unloaded platform's travel wait) instead of the twelve-part flight, so the tests of those paths keep working.
	 */
	public static final String TEST_PLAIN_CALL = "projecthero_test_plain_call";

	/** Is the worn pair tagged {@value #TEST_PLAIN_CALL}? */
	public static boolean plainCallForTests(Player player) {
		net.minecraft.world.item.component.CustomData data = gear(player).get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getBoolean(TEST_PLAIN_CALL);
	}

	/** A refused call with no gear on says nothing (v0.15.7: no nagging). */
	public static void refuseCall(ServerPlayer player) {
	}

	/** A refused call of {@code suitId} with the Micro-Repeaters on: a suit they cannot call (Mk I to Mk V, the Hulkbuster) says so. */
	public static void refuseCall(ServerPlayer player, String suitId) {
		if (hasRepeaters(player) && suitId != null && IronManSuits.byId(suitId) != null) {
			player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.mk6_only")
					.withStyle(net.minecraft.ChatFormatting.RED), true);
		}
	}

	// ---------------------------------------------------------------- tick (migration)

	/** Per tick (from {@code IronManSuitTicker}, for every player): an old retired item in the slot becomes the Micro-Repeaters. */
	public static void tick(ServerPlayer player) {
		if (gear(player).getItem() instanceof RetiredGearItem) {
			setGear(player, RetiredGearItem.refund());
			RetiredGearItem.tellRefunded(player);
		}
	}

	// ---------------------------------------------------------------- screen

	/** Open the Stark Gear screen (Tony Stark, or anyone still wearing gear so they can always take it off). */
	public static void openMenu(ServerPlayer player) {
		if (!TonyStark.hasPower(player) && gear(player).isEmpty()) {
			return;
		}
		player.openMenu(new SimpleMenuProvider((id, inv, p) -> new StarkGearMenu(id, inv),
				Component.translatable("screen.projecthero.stark_gear.title")));
		sendStatus(player);
	}

	/** The live status line numbers (bound platforms, callable suits) for the open screen. */
	public static void sendStatus(ServerPlayer player) {
		int platforms = com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(player.serverLevel()).countOwnedBy(player.getUUID());
		int callable = hasRepeaters(player) ? com.projecthero.mod.ironman.suit.IronManSuitCall.repeaterOptions(player).size() : 0;
		ServerPlayNetworking.send(player, new StatusPayload(platforms, callable));
	}

	// ---------------------------------------------------------------- death

	/** Without keepInventory the worn gear drops where the player died, like the rest of the inventory. */
	public static void onDeath(ServerPlayer player) {
		ItemStack worn = gear(player);
		if (worn.isEmpty() || player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
			return; // keepInventory: the attachment is copied onto the respawned player (copyOnDeath)
		}
		ItemStack drop = worn.copy();
		player.removeAttached(ModAttachments.STARK_GEAR);
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), drop);
		item.setDefaultPickUpDelay();
		player.level().addFreshEntity(item);
	}
}
