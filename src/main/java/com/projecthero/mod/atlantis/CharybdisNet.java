package com.projecthero.mod.atlantis;

import java.util.List;

import org.joml.Vector3f;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * v0.18.7 Charybdis rework: her body's path for somebody who only now sees her (the Voidmaw's {@code BeltWorm.Path}), so a player who
 * swims in mid-fight sees the whole 72-block body where it really is, not a straight line.
 */
public final class CharybdisNet {
	private CharybdisNet() {
	}

	public record Path(int id, List<Vector3f> points) implements CustomPacketPayload {
		public static final Type<Path> TYPE = new Type<>(ProjectHeroMod.id("charybdis_path"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Path> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Path::id,
				ByteBufCodecs.VECTOR3F.apply(ByteBufCodecs.list()).cast(), Path::points, Path::new);

		@Override
		public Type<Path> type() {
			return TYPE;
		}
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(Path.TYPE, Path.CODEC);
	}
}
