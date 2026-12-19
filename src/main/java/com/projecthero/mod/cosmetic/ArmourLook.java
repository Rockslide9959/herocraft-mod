package com.projecthero.mod.cosmetic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.8 (user): how a player's worn armour LOOKS -- the comma menu's Armour page. Cosmetic only: armour points, toughness,
 * enchantments and durability never read this.
 *
 * <p>{@code master} and the four piece values are visibility percentages (100 = drawn as normal, 0 = invisible).
 * {@code offMask} holds the Off toggles: bit 0 helmet, 1 chestplate, 2 leggings, 3 boots, 4 the master Off. A piece is drawn at
 * {@code master% x piece%}, or not at all when its own Off or the master Off is set.
 */
public record ArmourLook(int master, int head, int chest, int legs, int feet, int offMask) {
	public static final ArmourLook DEFAULT = new ArmourLook(100, 100, 100, 100, 100, 0);
	public static final int MASTER_BIT = 4;

	public static final Codec<ArmourLook> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("master", 100).forGetter(ArmourLook::master),
			Codec.INT.optionalFieldOf("head", 100).forGetter(ArmourLook::head),
			Codec.INT.optionalFieldOf("chest", 100).forGetter(ArmourLook::chest),
			Codec.INT.optionalFieldOf("legs", 100).forGetter(ArmourLook::legs),
			Codec.INT.optionalFieldOf("feet", 100).forGetter(ArmourLook::feet),
			Codec.INT.optionalFieldOf("off", 0).forGetter(ArmourLook::offMask)).apply(i, ArmourLook::new));

	public static final StreamCodec<FriendlyByteBuf, ArmourLook> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ArmourLook::master,
			ByteBufCodecs.VAR_INT, ArmourLook::head,
			ByteBufCodecs.VAR_INT, ArmourLook::chest,
			ByteBufCodecs.VAR_INT, ArmourLook::legs,
			ByteBufCodecs.VAR_INT, ArmourLook::feet,
			ByteBufCodecs.VAR_INT, ArmourLook::offMask,
			ArmourLook::new);

	public ArmourLook {
		master = Mth.clamp(master, 0, 100);
		head = Mth.clamp(head, 0, 100);
		chest = Mth.clamp(chest, 0, 100);
		legs = Mth.clamp(legs, 0, 100);
		feet = Mth.clamp(feet, 0, 100);
		offMask &= 0x1F;
	}

	/** 0 helmet, 1 chestplate, 2 leggings, 3 boots; -1 for any other slot. */
	public static int index(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> 0;
			case CHEST -> 1;
			case LEGS -> 2;
			case FEET -> 3;
			default -> -1;
		};
	}

	public int piece(int index) {
		return switch (index) {
			case 0 -> head;
			case 1 -> chest;
			case 2 -> legs;
			default -> feet;
		};
	}

	public boolean off(int bit) {
		return (offMask & (1 << bit)) != 0;
	}

	public boolean masterOff() {
		return off(MASTER_BIT);
	}

	public ArmourLook withMaster(int value) {
		return new ArmourLook(value, head, chest, legs, feet, offMask);
	}

	public ArmourLook withPiece(int index, int value) {
		return new ArmourLook(master, index == 0 ? value : head, index == 1 ? value : chest, index == 2 ? value : legs,
				index == 3 ? value : feet, offMask);
	}

	public ArmourLook withOff(int bit, boolean on) {
		return new ArmourLook(master, head, chest, legs, feet, on ? offMask | (1 << bit) : offMask & ~(1 << bit));
	}

	/** 0..1: how opaque the piece in {@code slot} is drawn (1 = vanilla, 0 = hidden). Slots other than the four armour slots: 1. */
	public float alpha(EquipmentSlot slot) {
		int i = index(slot);
		if (i < 0) {
			return 1f;
		}
		if (masterOff() || off(i)) {
			return 0f;
		}
		return master / 100f * (piece(i) / 100f);
	}

	public boolean isDefault() {
		return equals(DEFAULT);
	}
}
