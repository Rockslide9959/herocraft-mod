package com.projecthero.mod.saiyan.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: H (forms), N (the Saiyan Look menu: hair and tail) and the flight. The moves go through the ability slots.
 */
public record SaiyanActionPayload(Action action, int arg) implements CustomPacketPayload {
	public enum Action {
		/** H tapped: the next form in the line. */
		NEXT_FORM,
		/** The form wheel: {@code arg} = the form's ordinal. */
		PICK_FORM,
		/** Shift+H: back to Base, or resist the full moon. */
		POWER_DOWN,
		/** Double-tap jump. */
		TOGGLE_FLIGHT,
		/** v0.18.2's N (v0.18.3's N opens the Saiyan Look menu, which sends {@link #SET_LOOK}). */
		TOGGLE_HAIR,
		/** v0.18.3: the Saiyan Look menu -- {@code arg} bit 0 = the Saiyan hair off, bit 1 = the tail wrapped round the waist. */
		SET_LOOK,
		/** v0.18.7: a pull in the ape's Chain Break -- {@code arg} 0 = A (left arm), 1 = D (right arm). */
		APE_PULL,
		/** v0.18.5: the Power Ball minigame's result -- {@code arg} 1 = won (the change), 0 = lost. */
		POWER_BALL,
		/** v0.18.7: the path picker's answer -- {@code arg} 0 = Kakarot's path, 1 = the Prince's path (SaiyanPath). */
		SET_PATH
	}

	public static final CustomPacketPayload.Type<SaiyanActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "saiyan_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SaiyanActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
			SaiyanActionPayload::action,
			ByteBufCodecs.VAR_INT,
			SaiyanActionPayload::arg,
			SaiyanActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
