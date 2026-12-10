package com.projecthero.mod.stand.data;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.3 Tusk Act 4's Infinite Rotation leaves this on whoever survives it (user: "gives the target a spin charged effect until they die,
 * every 5 seconds target takes 30 damage until they die or player shoots them with a golden rectangle which is the only way to end it").
 * {@code ModAttachments.SPIN_CHARGE}: saved (it outlasts logging out and a server restart), synced to everyone (the golden spiral), never
 * copied on death (dying ends it).
 *
 * @param caster who cast it: the only one whose Golden Rectangle shot ends it
 * @param due    game time of its next 30 damage
 */
public record SpinCharge(UUID caster, long due) {
	public static final Codec<SpinCharge> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("caster").forGetter(SpinCharge::caster),
			Codec.LONG.fieldOf("due").forGetter(SpinCharge::due)).apply(i, SpinCharge::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpinCharge> STREAM_CODEC = StreamCodec.of((b, c) -> {
		b.writeUUID(c.caster);
		b.writeVarLong(Math.max(0L, c.due));
	}, b -> new SpinCharge(b.readUUID(), b.readVarLong()));

	public SpinCharge due(long at) {
		return new SpinCharge(caster, at);
	}
}
