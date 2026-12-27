package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.lang3.mutable.MutableFloat;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * v0.18.11 (user): a squad mate in a sent suit takes hits exactly as its owner would: through its armour, toughness and enchantments, with what
 * that Mark can shrug off, and what still lands comes off the suit's integrity too. Their own armour underneath counts only where it is better.
 * The armour is attribute modifiers that are never saved; one place ({@link #tick}) takes them off again, however the suit was left.
 */
public final class LentArmour {
	private static final ResourceLocation ID = ProjectHeroMod.id("lent_suit_armour");
	private static final Map<UUID, ServerPlayer> WEARING = new HashMap<>();

	private LentArmour() {
	}

	/** {@code ServerStateReset}. */
	static void clearSessionState() {
		WEARING.clear();
	}

	/** Every tick in the shut suit. */
	static void wear(ServerPlayer p, IronManSentryEntity suit) {
		float armour = 0f, tough = 0f, firm = 0f;
		for (int i = 0; i < 4; i++) {
			if (suit.stack(i).getItem() instanceof ArmorItem a) {
				armour += a.getDefense();
				tough += a.getToughness();
				firm += a.getMaterial().value().knockbackResistance();
			}
		}
		WEARING.put(p.getUUID(), p);
		raise(p, Attributes.ARMOR, armour);
		raise(p, Attributes.ARMOR_TOUGHNESS, tough);
		raise(p, Attributes.KNOCKBACK_RESISTANCE, firm);
	}

	private static void raise(ServerPlayer p, Holder<Attribute> what, double to) {
		AttributeInstance a = p.getAttribute(what);
		if (a == null) {
			return;
		}
		AttributeModifier had = a.getModifier(ID);
		double own = 0;
		for (AttributeModifier m : a.getModifiers()) { // (flat ones: what armour gives)
			if (m != had && m.operation() == AttributeModifier.Operation.ADD_VALUE) {
				own += m.amount();
			}
		}
		double more = Math.max(0, to - a.getBaseValue() - own);
		if (had == null ? more > 0 : Math.abs(had.amount() - more) > 1.0e-4) {
			a.addOrUpdateTransientModifier(new AttributeModifier(ID, more, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	private static void off(ServerPlayer p) {
		for (Holder<Attribute> what : java.util.List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) {
			AttributeInstance a = p.getAttribute(what);
			if (a != null) {
				a.removeModifier(ID);
			}
		}
	}

	static void tick() {
		for (Iterator<ServerPlayer> it = WEARING.values().iterator(); it.hasNext(); ) {
			ServerPlayer p = it.next();
			IronManSentryEntity s = p.isRemoved() || !p.isAlive() ? null : SentryLend.sentTo(p);
			if (s == null || s.lendStage() != IronManSentryEntity.LEND_WORN) {
				off(p);
				it.remove();
			}
		}
	}

	/** How much of a hit gets past what this Mark does by itself (its armour is worked out afterwards, like anybody's); 0 = nothing. */
	static float passes(ServerPlayer p, IronManSentryEntity s, DamageSource source, float amount) {
		IronManSuit suit = s.suit();
		if (suit == null || s.integrity() <= 0f) {
			return amount;
		}
		if (com.projecthero.mod.firearm.Gunfire.active()) {
			return 0f;
		}
		boolean eight = EraTwoMk8Moves.SUIT.equals(suit.id()), radiation = eight && EraTwoMk8Moves.radiation(source, p);
		if (eight && EraTwoMk8Moves.lifeSupport(source)) {
			p.setTicksFrozen(0);
			return 0f;
		}
		if (suit.hazardImmune() && IronManDamage.isHazard(source) && !radiation || suit.fireImmune() && source.is(DamageTypeTags.IS_FIRE)) {
			p.clearFire();
			return 0f;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return amount;
		}
		float f = radiation ? EraTwoMk8Moves.RADIATION_FACTOR : 1f;
		if (EraOneMk7Moves.SUIT.equals(suit.id()) && s.reactorCharge() > 0f && EraOneMk7Moves.energyDamage(source, p)) {
			f *= EraOneMk7Moves.ENERGY_ABSORB_FACTOR;
		}
		f *= EraThreeSentinel.incomingFactor(p, suit, source);
		return amount * f;
	}

	/** After the armour, where Resistance and Protection count: the suit's own of both. */
	static float after(ServerPlayer p, IronManSentryEntity s, DamageSource source, float landed) {
		if (s.integrity() <= 0f || source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
			return landed;
		}
		IronManSuit suit = s.suit();
		float f = enchanted(p, s, source);
		if (suit != null && s.reactorCharge() > 0f && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
			MobEffectInstance has = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
			int own = has == null ? 0 : Math.min(4, has.getAmplifier() + 1), its = suit.resistanceAmplifier() + 1;
			if (its > own) {
				f *= (5f - its) / (5f - own);
			}
		}
		return landed * f;
	}

	/** Protection on the suit's pieces, over whatever their own armour has (vanilla counts that itself). */
	private static float enchanted(ServerPlayer p, IronManSentryEntity s, DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			return 1f;
		}
		float suit = 0f, own = 0f;
		for (int i = 0; i < 4; i++) {
			suit += protection(p, s.stack(i), source);
		}
		if (suit <= 0f) {
			return 1f;
		}
		for (ItemStack a : p.getArmorSlots()) {
			own += protection(p, a, source);
		}
		return suit <= own ? 1f : CombatRules.getDamageAfterMagicAbsorb(1f, suit) / CombatRules.getDamageAfterMagicAbsorb(1f, own);
	}

	private static float protection(ServerPlayer p, ItemStack stack, DamageSource source) {
		MutableFloat out = new MutableFloat();
		ItemEnchantments all = stack.getEnchantments();
		all.entrySet().forEach(e -> e.getKey().value().modifyDamageProtection((ServerLevel) p.level(), e.getIntValue(), stack, p, source, out));
		return out.floatValue();
	}
}
