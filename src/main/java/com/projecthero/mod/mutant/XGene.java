package com.projecthero.mod.mutant;

import java.util.List;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 the X-Gene: how you become a Mutant. The <b>Awakened</b> one (the Dormant one after ten minutes in a Furnace) always wakes
 * a power from the {@link Mutants} pool. The <b>Dormant</b> one works half the time; otherwise it only makes you sick for a minute,
 * never past your last heart. Either is used up when drunk, unless there is nothing for it to give.
 */
public final class XGene {
	public static final float DORMANT_CHANCE = 0.5f;
	public static final int SICK_TICKS = 20 * 60;
	private static final int STING_INTERVAL = 40;
	/** The sickness stops at the last heart. */
	public static final float SICK_FLOOR = 2f;

	public static Item DORMANT;
	public static Item AWAKENED;

	/** Ticks of sickness left. Saved through a relog, gone on death. */
	public static final AttachmentType<Integer> SICK = AttachmentRegistry.create(ProjectHeroMod.id("x_gene_sickness"),
			builder -> builder.persistent(Codec.INT));

	private static final List<Holder<MobEffect>> SICKNESS = List.of(MobEffects.CONFUSION, MobEffects.WEAKNESS, MobEffects.MOVEMENT_SLOWDOWN,
			MobEffects.HUNGER);

	public enum Outcome {
		AWAKENING, SICK,
		/** Nothing happens and the item is kept: busy, already sick, or every other Mutant is taken. */
		REFUSED
	}

	private XGene() {
	}

	static void initialize() {
		DORMANT = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("dormant_x_gene"),
				new XGeneItem(new Item.Properties().rarity(Rarity.UNCOMMON), false));
		AWAKENED = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("awakened_x_gene"),
				new XGeneItem(new Item.Properties().rarity(Rarity.EPIC), true));
		XGeneRecipe.SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, ProjectHeroMod.id("x_gene"),
				new SimpleCraftingRecipeSerializer<>(XGeneRecipe::new));
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(DORMANT);
		output.accept(AWAKENED);
	}

	/** Why the player can't drink one right now (a message key), or null. */
	private static String refusal(ServerPlayer player) {
		if (MutantAwakening.active(player)) {
			return "message.projecthero.x_gene.busy";
		}
		if (player.hasAttached(SICK)) {
			return "message.projecthero.x_gene.too_sick";
		}
		return Mutants.candidates(player).isEmpty() ? "message.projecthero.x_gene.nothing" : null;
	}

	/** Drinks one. {@code roll} is uniform in [0, 1). */
	public static Outcome drink(ServerPlayer player, boolean awakened, float roll) {
		if (refusal(player) != null) {
			return Outcome.REFUSED;
		}
		if (awakened || roll < DORMANT_CHANCE) {
			MutantAwakening.start(player, Mutants.roll(player, player.getRandom()));
			return Outcome.AWAKENING;
		}
		player.setAttached(SICK, SICK_TICKS);
		player.displayClientMessage(Component.translatable("message.projecthero.x_gene.sick").withStyle(ChatFormatting.DARK_GREEN), true);
		tickSick(player);
		return Outcome.SICK;
	}

	/** One tick of the sickness. Milk doesn't cure it. */
	public static void tickSick(ServerPlayer player) {
		Integer left = player.getAttachedOrElse(SICK, null);
		if (left == null || !player.isAlive()) {
			return;
		}
		if (left <= 0) {
			player.removeAttached(SICK);
			return;
		}
		player.setAttached(SICK, left - 1);
		for (Holder<MobEffect> e : SICKNESS) {
			MobEffectInstance now = player.getEffect(e);
			if (now == null || !now.isInfiniteDuration() && now.getDuration() < left) {
				player.addEffect(new MobEffectInstance(e, left, e == MobEffects.MOVEMENT_SLOWDOWN ? 1 : 0, false, false, true));
			}
		}
		if (left % STING_INTERVAL != 0) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		level.sendParticles(ParticleTypes.SNEEZE, player.getX(), player.getEyeY() - 0.15, player.getZ(), 6, 0.12, 0.05, 0.12, 0.02);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, 0.6f);
		// straight off the health, so nothing can scale it up into a killing blow
		if (!player.getAbilities().invulnerable && player.getHealth() > SICK_FLOOR) {
			player.setHealth(Math.max(SICK_FLOOR, player.getHealth() - 1f));
			player.hurtMarked = true;
			level.broadcastDamageEvent(player, level.damageSources().magic());
		}
	}

	private static final class XGeneItem extends Item {
		private final boolean awakened;

		XGeneItem(Properties properties, boolean awakened) {
			super(properties.stacksTo(16));
			this.awakened = awakened;
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer sp) {
				String no = refusal(sp);
				if (no != null) {
					sp.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.GRAY), true);
					return InteractionResultHolder.fail(player.getItemInHand(hand));
				}
			}
			return ItemUtils.startUsingInstantly(level, player, hand);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (!(entity instanceof ServerPlayer player) || drink(player, awakened, level.getRandom().nextFloat()) == Outcome.REFUSED) {
				return stack;
			}
			return ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE), false);
		}

		@Override
		public int getUseDuration(ItemStack stack, LivingEntity entity) {
			return 32;
		}

		@Override
		public UseAnim getUseAnimation(ItemStack stack) {
			return UseAnim.DRINK;
		}

		@Override
		public boolean isFoil(ItemStack stack) {
			return awakened;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable(getDescriptionId() + ".desc1").withStyle(awakened ? ChatFormatting.GOLD : ChatFormatting.GREEN));
			tooltip.add(Component.translatable(getDescriptionId() + ".desc2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		}
	}
}
