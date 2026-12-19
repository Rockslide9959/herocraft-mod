package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.mars.api.TrialRewards;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * v0.18.2 Mars: what a champion of the Trials wins: the Crimsonite gladiator armour, one of Kharak's four weapons and the title.
 *
 * <ul>
 *   <li>Armour as strong as Star Alloy. A full set is a sealed space suit, builds {@link #GLORY} (every melee hit +3% melee damage, up to
 *       10 times; gone after 5 s without one) and has a Second Wind (below a quarter health: 6 hearts back, every 90 s).</li>
 *   <li>{@link ArenaWeapon}: the Cleaver, the Spear, the Maul, the Shield.</li>
 *   <li>The title in front of the name; {@code /champion} hides or shows it.</li>
 * </ul>
 */
public final class GladiatorGear {
	public static final int MAX_GLORY = 10, GLORY_TICKS = 100, WIND_COOLDOWN = 1800;
	public static final float WIND_HEAL = 12;

	public static final Holder<ArmorMaterial> MATERIAL = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("crimsonite")),
			new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8), 16, SoundEvents.ARMOR_EQUIP_NETHERITE,
					() -> Ingredient.of(SpaceItems.CRIMSONITE_INGOT), List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("star_alloy"))), 2.5f, 0.05f));

	public static final Holder<MobEffect> GLORY = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectHeroMod.id("glory"), new MobEffect(MobEffectCategory.BENEFICIAL, 0xE0452C) {
	}.addAttributeModifier(Attributes.ATTACK_DAMAGE, ProjectHeroMod.id("glory_damage"), 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

	/** The game time the Second Wind is ready again. */
	private static final AttachmentType<Long> WIND = AttachmentRegistry.create(ProjectHeroMod.id("second_wind"), b -> b.persistent(Codec.LONG));
	/** Has the Champion's title (unlocked), and whether it shows -- v0.18.8: kept in step with {@link com.projecthero.mod.cosmetic.HeroTitles#SELECTED}, which is the real setting. */
	public static final AttachmentType<Boolean> TITLE = AttachmentRegistry.create(ProjectHeroMod.id("ares_champion"),
			b -> b.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.all()));
	/** On a spear that has been thrown. */
	public static final DataComponentType<Boolean> AWAY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectHeroMod.id("spear_away"),
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	public static Item HELMET, CHESTPLATE, LEGGINGS, BOOTS, CLEAVER, SPEAR, MAUL, SHIELD;

	private GladiatorGear() {
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	private static Item armor(String name, ArmorItem.Type type) {
		return item(name, new ArmorItem(MATERIAL, type, new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(type.getDurability(SpaceGear.STAR_ALLOY_DURABILITY))) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
				lines.add(Component.translatable("item.projecthero.crimsonite_armor.desc").withStyle(ChatFormatting.GRAY));
			}
		});
	}

	static void initialize() {
		HELMET = armor("crimsonite_helmet", ArmorItem.Type.HELMET);
		CHESTPLATE = armor("crimsonite_chestplate", ArmorItem.Type.CHESTPLATE);
		LEGGINGS = armor("crimsonite_leggings", ArmorItem.Type.LEGGINGS);
		BOOTS = armor("crimsonite_boots", ArmorItem.Type.BOOTS);
		CLEAVER = item("kharak_cleaver", new ArenaWeapon.Cleaver());
		SPEAR = item("kharak_spear", new ArenaWeapon.Spear());
		MAUL = item("kharak_maul", new ArenaWeapon.Maul());
		SHIELD = item("kharak_shield", new ArenaShield());
		SpaceLifeSupport.register(GladiatorGear::fullSet);

		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (taken > 0 && e instanceof ServerPlayer p) {
				wind(p);
			}
			if (taken > 0 && melee(source) && source.getEntity() instanceof ServerPlayer p && p != e && fullSet(p)) {
				glory(p);
			}
		});
		TrialRewards.register(GladiatorGear::prize);
		TrialRewards.offer(() -> new ItemStack(SpaceItems.CRIMSONITE_INGOT, 2), 12, 3);
		TrialRewards.offer(() -> new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), 60, 8);
		CommandRegistrationCallback.EVENT.register((d, access, environment) -> d.register(Commands.literal("champion").executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			if (p.getAttached(TITLE) == null) {
				c.getSource().sendFailure(Component.translatable("projecthero.ares_champion.none"));
				return 0;
			}
			// v0.18.8: the same saved setting as the comma menu's Title page
			boolean now = com.projecthero.mod.cosmetic.HeroTitles.wearing(p, com.projecthero.mod.cosmetic.HeroTitles.ARES_CHAMPION);
			com.projecthero.mod.cosmetic.HeroTitles.select(p, now ? "" : com.projecthero.mod.cosmetic.HeroTitles.ARES_CHAMPION.id());
			c.getSource().sendSuccess(() -> Component.translatable("projecthero.ares_champion." + (now ? "off" : "on")), false);
			return 1;
		})));
	}

	public static boolean fullSet(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).is(HELMET) && p.getItemBySlot(EquipmentSlot.CHEST).is(CHESTPLATE) && p.getItemBySlot(EquipmentSlot.LEGS).is(LEGGINGS)
				&& p.getItemBySlot(EquipmentSlot.FEET).is(BOOTS);
	}

	/** A blow by hand, not a power's or a shot. */
	private static boolean melee(DamageSource s) {
		return s.isDirect() && s.getMsgId().equals("player");
	}

	static void glory(ServerPlayer p) {
		MobEffectInstance now = p.getEffect(GLORY);
		int n = now == null ? 0 : Math.min(MAX_GLORY - 1, now.getAmplifier() + 1);
		p.addEffect(new MobEffectInstance(GLORY, GLORY_TICKS, n, false, false, true));
		if (n == MAX_GLORY - 1 && now != null && now.getAmplifier() < n) {
			p.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.5f, 1.5f);
		}
	}

	/** Server: after a hit. */
	static void wind(ServerPlayer p) {
		long time = p.server.overworld().getGameTime();
		if (!p.isAlive() || p.getHealth() > p.getMaxHealth() / 4 || p.getAttachedOrElse(WIND, 0L) > time || !fullSet(p)) {
			return;
		}
		p.setAttached(WIND, time + WIND_COOLDOWN);
		p.heal(WIND_HEAL);
		p.displayClientMessage(Component.translatable("projecthero.second_wind").withStyle(ChatFormatting.GOLD), true);
		p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.2, p.getZ(), 8, 0.4, 0.5, 0.4, 0);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 4, 1.4f);
	}

	// ---------------------------------------------------------------- the prize

	private static List<ItemStack> prize(ServerPlayer p, boolean first, boolean hard) {
		List<ItemStack> out = new ArrayList<>();
		if (first) {
			for (Item i : List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS)) {
				out.add(new ItemStack(i));
			}
		}
		List<Item> all = new ArrayList<>(List.of(CLEAVER, SPEAR, MAUL, SHIELD)), missing = new ArrayList<>(all);
		missing.removeIf(i -> p.getInventory().contains(s -> s.is(i)) || p.getEnderChestInventory().hasAnyMatching(s -> s.is(i)));
		List<Item> from = missing.isEmpty() ? all : missing;
		out.add(new ItemStack(from.get(p.getRandom().nextInt(from.size()))));
		if (hard) {
			out.add(new ItemStack(SpaceItems.CRIMSONITE_INGOT, 8));
		}
		if (p.getAttached(TITLE) == null) { // the first win unlocks the title and puts it on
			p.setAttached(TITLE, true);
			com.projecthero.mod.cosmetic.HeroTitles.select(p, com.projecthero.mod.cosmetic.HeroTitles.ARES_CHAMPION.id());
		}
		return out;
	}

	/** The name with the worn title in front (v0.18.8: any title of {@link com.projecthero.mod.cosmetic.HeroTitles}), or empty without one. */
	public static Optional<Component> titled(Player p, Component name) {
		return com.projecthero.mod.cosmetic.HeroTitles.titled(p, name);
	}

	/** For the weapons' moves: the holder's full melee damage (Glory and Strength count). */
	static float power(Player p, double share) {
		return (float) Mth.clamp(p.getAttributeValue(Attributes.ATTACK_DAMAGE) * share, 1, 60);
	}

	static void shove(LivingEntity e, double x, double y, double z) {
		double k = 1 - Mth.clamp(e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
		e.setDeltaMovement(e.getDeltaMovement().add(x * k, y * k, z * k));
		e.hurtMarked = true;
	}
}
