package com.projecthero.mod.luffy;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * v0.18.7 Luffy: the Gum-Gum Fruit -- purple with swirls. In shipwreck treasure and buried-treasure chests (about 1 in 33 each) and
 * dropped by the big bosses ({@code BigBossKills}: 1 in 5 for each player credited with the win), so a world can hold several. Eating
 * it plays the scene and makes you Luffy (your Primary power); a second Devil Fruit kills you. Never from a random serum.
 */
public final class LuffyItems {
	public static Item GUM_GUM_FRUIT;
	/** A credited big-boss win drops a fruit at the player's feet this often. */
	public static final float BOSS_DROP_CHANCE = 0.2f;

	private LuffyItems() {
	}

	public static void initialize() {
		GUM_GUM_FRUIT = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("gum_gum_fruit"),
				new GumGumFruitItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (!source.isBuiltin()) {
				return;
			}
			if (key.equals(BuiltInLootTables.SHIPWRECK_TREASURE) || key.equals(BuiltInLootTables.BURIED_TREASURE)) {
				builder.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
						.add(LootItem.lootTableItem(GUM_GUM_FRUIT).setWeight(1))
						.add(EmptyLootItem.emptyItem().setWeight(32)));
			}
		});
		com.projecthero.mod.event.boss.BigBossKills.RECORDED.register((player, bossId) -> {
			if (player.getRandom().nextFloat() < BOSS_DROP_CHANCE) {
				dropFor(player);
			}
		});
	}

	/** A fruit at the player's feet (a boss's drop). */
	public static void dropFor(ServerPlayer player) {
		ItemEntity e = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), new ItemStack(GUM_GUM_FRUIT));
		e.setDefaultPickUpDelay();
		player.level().addFreshEntity(e);
		player.displayClientMessage(Component.translatable("message.projecthero.luffy.fruit_drop").withStyle(ChatFormatting.LIGHT_PURPLE), false);
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(GUM_GUM_FRUIT);
	}

	/** The fruit. Eaten like food (no hunger needed), then the scene. */
	public static final class GumGumFruitItem extends Item {
		public GumGumFruitItem(Properties props) {
			super(props);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			player.startUsingItem(hand);
			return InteractionResultHolder.consume(player.getItemInHand(hand));
		}

		@Override
		public UseAnim getUseAnimation(ItemStack stack) {
			return UseAnim.EAT;
		}

		@Override
		public int getUseDuration(ItemStack stack, LivingEntity entity) {
			return 32;
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (!(entity instanceof ServerPlayer p)) {
				return stack;
			}
			if (!p.isCreative()) {
				stack.shrink(1);
			}
			eat(p);
			return stack;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.projecthero.gum_gum_fruit.tooltip").withStyle(ChatFormatting.LIGHT_PURPLE));
			lines.add(Component.translatable("item.projecthero.gum_gum_fruit.tooltip2").withStyle(ChatFormatting.DARK_RED));
		}
	}

	/** What eating one does: the power (with the scene), or death for a second Devil Fruit. Public for the tests. */
	public static void eat(ServerPlayer p) {
		var s = Luffy.state(p);
		if (s.ateFruit || s.hasPower) {
			p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 1.0f, 0.6f);
			p.displayClientMessage(Component.translatable("message.projecthero.luffy.second_fruit").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
			p.kill(); // two Devil Fruits tear the body apart: a totem does not save you from this
			return;
		}
		if (!LuffyScenes.eat(p)) {
			Luffy.grant(p);
		}
	}
}
