package com.projecthero.mod.asta;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.entity.ArchivistBoss;
import com.projecthero.mod.asta.entity.AstaSpellProjectile;
import com.projecthero.mod.asta.entity.CursedGrimoire;
import com.projecthero.mod.asta.entity.FallenMage;
import com.projecthero.mod.asta.entity.GrimoireDevil;
import com.projecthero.mod.asta.worldgen.GrimoireAltarBlock;
import com.projecthero.mod.asta.worldgen.GrimoireAshBlock;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * v0.18.7 Asta's registry: the four anti-magic swords (his alone, drawn from the grimoire; unbreakable), the Dusty Five-Leaf Grimoire,
 * the tower's altar and ash, and the tower's mobs and bosses.
 */
public final class AstaItems {
	public static Item DEMON_SLAYER, DEMON_DWELLER, DEMON_DESTROYER, DEMON_SLAYER_KATANA;
	public static Item FIVE_LEAF_GRIMOIRE;
	public static Block GRIMOIRE_ALTAR;
	public static Item GRIMOIRE_ALTAR_ITEM;
	public static Block GRIMOIRE_ASH;
	public static EntityType<FallenMage> FALLEN_MAGE;
	public static EntityType<CursedGrimoire> CURSED_GRIMOIRE;
	public static EntityType<ArchivistBoss> ARCHIVIST;
	public static EntityType<GrimoireDevil> GRIMOIRE_DEVIL;
	public static EntityType<AstaSpellProjectile> SPELL;
	/** v0.18.7 rework: the drawn anti-magic slashes (a picture only). */
	public static EntityType<com.projecthero.mod.asta.entity.AstaSlash> SLASH;

	private AstaItems() {
	}

	public static void initialize() {
		if (DEMON_SLAYER != null) {
			return;
		}
		DEMON_SLAYER = sword("demon_slayer", 15.0, -3.2);
		DEMON_DWELLER = sword("demon_dweller", 9.0, -2.2);
		DEMON_DESTROYER = sword("demon_destroyer", 11.0, -2.6);
		DEMON_SLAYER_KATANA = sword("demon_slayer_katana", 12.0, -2.0);
		FIVE_LEAF_GRIMOIRE = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("five_leaf_grimoire"),
				new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
		GRIMOIRE_ALTAR = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("grimoire_altar"),
				new GrimoireAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f)
						.sound(SoundType.POLISHED_DEEPSLATE).noOcclusion().lightLevel(s -> s.getValue(GrimoireAltarBlock.HAS_GRIMOIRE) ? 7 : 2)));
		GRIMOIRE_ALTAR_ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("grimoire_altar"),
				new BlockItem(GRIMOIRE_ALTAR, new Item.Properties()));
		GRIMOIRE_ASH = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("grimoire_ash"),
				new GrimoireAshBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().instabreak().noLootTable().replaceable()
						.pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
		FALLEN_MAGE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("fallen_mage"),
				EntityType.Builder.of(FallenMage::new, MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(8).fireImmune().build("fallen_mage"));
		FabricDefaultAttributeRegistry.register(FALLEN_MAGE, FallenMage.createAttributes());
		CURSED_GRIMOIRE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("cursed_grimoire"),
				EntityType.Builder.of(CursedGrimoire::new, MobCategory.MONSTER).sized(0.7f, 0.6f).clientTrackingRange(8).fireImmune().build("cursed_grimoire"));
		FabricDefaultAttributeRegistry.register(CURSED_GRIMOIRE, CursedGrimoire.createAttributes());
		ARCHIVIST = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("archivist"),
				EntityType.Builder.of(ArchivistBoss::new, MobCategory.MONSTER).sized(0.7f, 2.1f).clientTrackingRange(10).fireImmune().build("archivist"));
		FabricDefaultAttributeRegistry.register(ARCHIVIST, ArchivistBoss.createAttributes());
		GRIMOIRE_DEVIL = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("grimoire_devil"),
				EntityType.Builder.of(GrimoireDevil::new, MobCategory.MONSTER).sized(1.1f, 3.2f).clientTrackingRange(12).fireImmune().build("grimoire_devil"));
		FabricDefaultAttributeRegistry.register(GRIMOIRE_DEVIL, GrimoireDevil.createAttributes());
		SPELL = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("tower_spell"),
				EntityType.Builder.<AstaSpellProjectile>of(AstaSpellProjectile::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(6)
						.updateInterval(2).build("tower_spell"));
		SLASH = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("asta_slash"),
				EntityType.Builder.<com.projecthero.mod.asta.entity.AstaSlash>of(com.projecthero.mod.asta.entity.AstaSlash::new, MobCategory.MISC)
						.sized(0.5f, 0.5f).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("asta_slash"));
	}

	private static Item sword(String id, double damage, double speed) {
		ItemAttributeModifiers mods = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - 1.0, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.build();
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), new AstaSwordItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
				.fireResistant().attributes(mods).component(DataComponents.UNBREAKABLE, new Unbreakable(false)), id));
	}

	public static Item sword(AstaSword w) {
		return switch (w) {
			case SLAYER -> DEMON_SLAYER;
			case DWELLER -> DEMON_DWELLER;
			case DESTROYER -> DEMON_DESTROYER;
			case KATANA -> DEMON_SLAYER_KATANA;
		};
	}

	public static boolean isSword(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof AstaSwordItem;
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(FIVE_LEAF_GRIMOIRE);
		output.accept(GRIMOIRE_ALTAR_ITEM);
		output.accept(DEMON_SLAYER);
		output.accept(DEMON_DWELLER);
		output.accept(DEMON_DESTROYER);
		output.accept(DEMON_SLAYER_KATANA);
	}

	/** One of the anti-magic swords. Its tooltip says what it does in his hands. */
	public static class AstaSwordItem extends Item {
		private final String id;

		public AstaSwordItem(Properties properties, String id) {
			super(properties);
			this.id = id;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero." + id + ".desc").withStyle(ChatFormatting.GRAY));
			tooltip.add(Component.translatable("item.projecthero.asta_sword.anti_magic").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/**
	 * The Dusty Five-Leaf Grimoire. Found on the altar at the top of the Lost Grimoire Tower; a powerless player using one (from the altar or
	 * in hand) wakes the Grimoire's Devil. Anyone with a power is turned away.
	 */
	public static class GrimoireItem extends Item {
		public GrimoireItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (level.isClientSide()) {
				return InteractionResultHolder.success(stack);
			}
			ServerPlayer sp = (ServerPlayer) player;
			if (!AstaGrimoire.offer(sp, null)) {
				return InteractionResultHolder.fail(stack);
			}
			if (!sp.getAbilities().instabuild) {
				stack.shrink(1);
			}
			return InteractionResultHolder.consume(stack);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.five_leaf_grimoire.desc").withStyle(ChatFormatting.GRAY));
			tooltip.add(Component.translatable("item.projecthero.five_leaf_grimoire.powerless").withStyle(ChatFormatting.DARK_RED));
		}
	}
}
