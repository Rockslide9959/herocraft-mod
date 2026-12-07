package com.projecthero.mod.spin.quest;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** v0.18.2: the Steel Ball Run's items -- the Entry Ticket, Gyro's practice ball and the prize (the Zeppeli Steel Balls). */
public final class QuestItems {
	public static Item ENTRY_TICKET;
	public static Item PRACTICE_BALL;
	/** Whose a practice ball is, or who won a pair of Zeppeli Steel Balls. */
	public static DataComponentType<BoundTo> BOUND_TO;

	public record BoundTo(UUID id, String name) {
		public static final Codec<BoundTo> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(BoundTo::id),
				Codec.STRING.fieldOf("name").forGetter(BoundTo::name)).apply(i, BoundTo::new));
	}

	private QuestItems() {
	}

	public static void register() {
		BOUND_TO = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectHeroMod.id("spin_bound_to"),
				DataComponentType.<BoundTo>builder().persistent(BoundTo.CODEC).networkSynchronized(StreamCodec.composite(UUIDUtil.STREAM_CODEC,
						BoundTo::id, ByteBufCodecs.STRING_UTF8, BoundTo::name, BoundTo::new)).build());
		ENTRY_TICKET = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("steel_ball_run_ticket"),
				new Ticket(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
		PRACTICE_BALL = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("practice_steel_ball"),
				new PracticeBall(new Item.Properties().stacksTo(1)));
	}

	static ItemStack bound(Item item, Player p) {
		ItemStack s = new ItemStack(item);
		s.set(BOUND_TO, new BoundTo(p.getUUID(), p.getGameProfile().getName()));
		return s;
	}

	/** Bound to somebody else? (Unbound: the old loot finds, open to anyone.) */
	public static boolean someoneElses(ItemStack s, Player p) {
		BoundTo b = s.get(BOUND_TO);
		return b != null && !b.id.equals(p.getUUID());
	}

	/** The practice ball he was lent is in his inventory (cursor included). */
	static boolean hasPracticeBall(Player p) {
		return p.getInventory().contains(s -> s.is(PRACTICE_BALL) && !someoneElses(s, p)) || p.containerMenu.getCarried().is(PRACTICE_BALL);
	}

	static void takePracticeBalls(Player p) {
		p.getInventory().clearOrCountMatchingItems(s -> s.is(PRACTICE_BALL), -1, p.inventoryMenu.getCraftSlots());
		if (p.containerMenu.getCarried().is(PRACTICE_BALL)) {
			p.containerMenu.setCarried(ItemStack.EMPTY);
		}
	}

	/** Right-click: the quest screen. Just owning one starts the first quest. */
	public static final class Ticket extends Item {
		Ticket(Properties props) {
			super(props);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer sp) {
				SpinQuest.begin(sp);
				SpinQuest.sendInfo(sp, true);
			}
			return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
		}

		@Override
		public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
			if (holder instanceof ServerPlayer sp && sp.tickCount % 10 == 0) {
				SpinQuest.begin(sp);
			}
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.projecthero.steel_ball_run_ticket.hint").withStyle(ChatFormatting.GRAY));
		}
	}

	/** Zeppeli Steel Balls: the race's prize names its winner, the only one who can learn from it. */
	public static final class SteelBalls extends Item {
		public SteelBalls(Properties props) {
			super(props);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.projecthero.zeppeli_steel_balls.hint").withStyle(ChatFormatting.GRAY));
			BoundTo b = stack.get(BOUND_TO);
			if (b != null) {
				lines.add(Component.translatable("item.projecthero.zeppeli_steel_balls.won", b.name).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	/**
	 * Gyro's practice ball: hold right-click, let go as the Golden Rectangle lines up. The real power's timing (and half the time on a
	 * horse), nobody is hurt. It is gone from any hands but its owner's, and from his once quest 5 is over.
	 */
	public static final class PracticeBall extends Item {
		PracticeBall(Properties props) {
			super(props);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (someoneElses(stack, player)) {
				return InteractionResultHolder.fail(stack);
			}
			player.startUsingItem(hand);
			return InteractionResultHolder.consume(stack);
		}

		@Override
		public int getUseDuration(ItemStack stack, LivingEntity user) {
			return 72000;
		}

		@Override
		public UseAnim getUseAnimation(ItemStack stack) {
			return UseAnim.NONE;
		}

		@Override
		public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
			int held = getUseDuration(stack, user) - left;
			if (user instanceof ServerPlayer sp && held > Spin.chargeTicksFor(sp) + SpinConfig.CHARGE_OVERHOLD) {
				sp.stopUsingItem();
				SpinQuest.practice(sp, held);
			}
		}

		@Override
		public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
			if (user instanceof ServerPlayer sp) {
				SpinQuest.practice(sp, getUseDuration(stack, user) - left);
			}
		}

		@Override
		public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
			if (holder instanceof ServerPlayer sp && sp.tickCount % 10 == 0
					&& (someoneElses(stack, sp) || SpinQuest.stage(sp) != QuestConfig.RECTANGLE)) {
				stack.setCount(0);
			}
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.projecthero.practice_steel_ball.hint").withStyle(ChatFormatting.GRAY));
		}
	}
}
