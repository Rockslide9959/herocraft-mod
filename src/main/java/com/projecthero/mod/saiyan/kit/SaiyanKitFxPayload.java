package com.projecthero.mod.saiyan.kit;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client (v0.17.3 Saiyan revamp): one move-kit effect for everyone near it, drawn by {@code client.saiyan.kit}.
 * {@code kind} is one of the constants below; {@code entity} the Saiyan (or -1); {@code a}/{@code b} two positions or a
 * position and a velocity; {@code f} a size, charge or radius; {@code rgb} the Ki colour; {@code extra} a pose id, shot id or
 * duration.
 */
public record SaiyanKitFxPayload(int kind, int entity, Vec3 a, Vec3 b, float f, int rgb, int extra) implements CustomPacketPayload {
	/** A body pose ({@code extra} = {@link SaiyanKit} ANIM_*). */
	public static final int ANIM = 1;
	/** A punch / kick landing: a flash and spokes at {@code a}, size {@code f}. */
	public static final int IMPACT = 2;
	/** A Ki sphere at {@code a} flies at velocity {@code b}; {@code extra} = its id (sent again when it turns), {@code f} = its size. */
	public static final int SHOT = 3;
	/** Sphere {@code extra} bursts at {@code a}. */
	public static final int SHOT_END = 4;
	/** The Kamehameha starts charging ({@code f} ticks to full, {@code a.x} = its half-width then, {@code b.x} = its outer colour). */
	public static final int BEAM_CHARGE = 5;
	/** ...fires at charge {@code f} for {@code extra} ticks: {@code a.x} = half-width, {@code a.y} = range, {@code b.x} = outer colour (v0.18.5). */
	public static final int BEAM_FIRE = 6;
	public static final int BEAM_END = 7;
	/** An afterimage left at {@code a} (yaw {@code f}), and a streak to {@code b}. */
	public static final int GHOST = 8;
	/** A Ki trail behind the Saiyan for {@code extra} ticks. */
	public static final int TRAIL = 9;
	/** The Kiai Burst: a dome and a ground ring of radius {@code f} round {@code a}; {@code extra} 1 = the Silver Dragon Flash. */
	public static final int DOME = 10;
	/** A slam's crater: a ground ring, dust and rock chips of radius {@code f} at {@code a} (no block is changed). */
	public static final int CRATER = 11;
	/** The Solar Flare's flash at {@code a}, reaching {@code f}. */
	public static final int FLASH = 12;
	/** A form begins: a ground shockwave of radius {@code f} from {@code a}, and the pose ({@code extra} 1 = Ultra Instinct's). */
	public static final int SHOCKWAVE = 14;
	/** Super Saiyan 2's lightning, from {@code a} to {@code b}. */
	public static final int LIGHTNING = 15;
	/** Super Saiyan 4's claw marks at {@code a}, seen along {@code b}; {@code extra} 0 / 1 = which hand, 2 = both. */
	public static final int CLAW = 16;
	/** Super Saiyan 3's golden dragon, from {@code a} to {@code b}, half-width {@code f}, over {@code extra} ticks. */
	public static final int DRAGON = 17;
	/** The flight boost kicks in at {@code a}, going along {@code b}. */
	public static final int BOOST = 19;
	/** v0.18.3 Ki Explosion: from the eyes {@code a} along flat {@code b}, {@code f} long, {@code extra}/10 wide: the whole box flashes. */
	public static final int KI_EXPLOSION = 20;
	/** v0.18.5 Power Pole Strike: the staff from the Saiyan ({@code entity}, standing at {@code a}) along flat {@code b}, {@code f} long, over {@code extra} ticks. */
	public static final int POLE = 21;
	/** v0.18.5 the Blitz: a silver streak and afterimages from {@code a} to {@code b} (yaw {@code f}); the hits burst {@code extra} ticks later. */
	public static final int BLITZ = 22;
	/** v0.18.5 the Silver Kamehameha turns: its direction is now {@code a}. */
	public static final int BEAM_AIM = 23;

	public static final CustomPacketPayload.Type<SaiyanKitFxPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "saiyan_kit_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SaiyanKitFxPayload> CODEC = StreamCodec.of(SaiyanKitFxPayload::write,
			SaiyanKitFxPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, SaiyanKitFxPayload p) {
		buf.writeByte(p.kind);
		buf.writeVarInt(p.entity + 1);
		vec(buf, p.a);
		vec(buf, p.b);
		buf.writeFloat(p.f);
		buf.writeInt(p.rgb);
		buf.writeVarInt(p.extra);
	}

	private static SaiyanKitFxPayload read(RegistryFriendlyByteBuf buf) {
		return new SaiyanKitFxPayload(buf.readByte(), buf.readVarInt() - 1, vec(buf), vec(buf), buf.readFloat(), buf.readInt(), buf.readVarInt());
	}

	private static void vec(RegistryFriendlyByteBuf buf, Vec3 v) {
		buf.writeDouble(v.x);
		buf.writeDouble(v.y);
		buf.writeDouble(v.z);
	}

	private static Vec3 vec(RegistryFriendlyByteBuf buf) {
		return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
