package com.projecthero.mod.waypoint;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): a soft waypoint, something the game shows a player the way to: a small icon with a name and how far it is, or an
 * arrow at the edge of the screen. Shown through {@link SoftMarks}.
 *
 * @param entity the entity it stays on, or -1. {@code at} is where that was, for players too far away to see it
 * @param beyond only shown from further away than this many blocks
 * @param radius above 0: nobody is told the spot, only that it is somewhere in a circle this wide, on a radar in the corner.
 *               {@code at} is then the circle's middle, never the spot itself
 * @param glow   the entity has an outline in this mark's colour within this many blocks (through walls, for this player only), and the
 *               icon only shows beyond that
 */
public record SoftMark(Icon icon, int rgb, Component label, int entity, Vec3 at, float beyond, float radius, float glow) {
	/** In the order of {@code textures/gui/waypoint_icons.png}. */
	public enum Icon {
		OWN(0x7FD8FF), SPAWN(0x6BE08A), DEATH(0xFF6A5A), PLACE(0xFFD84A), BOMB(0xFF6A5A), CAPTIVE(0x6BE08A), VILLAIN(0xFF4A4A), CROOK(0xFF8A5A), INJURED(0xFFD83A), FIRE(0xFF9A3C),
		CAR(0xFF8A5A), BASE(0xC08AFF), PARCEL(0xD8A66A), CLUE(0x7FD8FF), DEFEND(0x6BE08A), TRAIN(0x6A8CFF);

		public final int rgb;

		Icon(int rgb) {
			this.rgb = rgb;
		}

		static Icon byId(int i) {
			return i < 0 || i >= values().length ? PLACE : values()[i];
		}
	}

	public static SoftMark at(Icon icon, Vec3 at, Component label) {
		return new SoftMark(icon, icon.rgb, label, -1, at, 0, 0, 0);
	}

	/** A place to stand: the icon hangs at about eye height. */
	public static SoftMark at(Icon icon, BlockPos at, Component label) {
		return at(icon, Vec3.atBottomCenterOf(at).add(0, 1.4, 0), label);
	}

	/** On somebody or something, wherever it goes. */
	public static SoftMark on(Icon icon, Entity e, Component label) {
		// (sent again only when it has gone two blocks: whoever sees it follows it by themselves)
		Vec3 p = e.position();
		Vec3 about = new Vec3(Mth.floor(p.x / 2) * 2 + 1, Mth.floor(p.y / 2) * 2 + 1 + e.getBbHeight() * 0.5, Mth.floor(p.z / 2) * 2 + 1);
		return new SoftMark(icon, icon.rgb, label, e.getId(), about, 0, 0, 0);
	}

	/** Somewhere within {@code radius} blocks of here. The circle's middle is always the same for the same spot, and never the spot. */
	public static SoftMark secret(Icon icon, BlockPos spot, float radius, Component label) {
		long h = net.minecraft.util.Mth.getSeed(spot);
		double a = (h & 1023) / 1024.0 * Math.PI * 2;
		double far = radius * (0.25 + 0.5 * (h >> 10 & 1023) / 1024.0);
		Vec3 middle = new Vec3(Math.round(spot.getX() + Math.cos(a) * far), spot.getY(), Math.round(spot.getZ() + Math.sin(a) * far));
		return new SoftMark(icon, icon.rgb, label, -1, new Vec3(middle.x, 0, middle.z), 0, radius, 0);
	}

	public SoftMark colour(int to) {
		return new SoftMark(icon, to & 0xFFFFFF, label, entity, at, beyond, radius, glow);
	}

	public SoftMark beyond(float blocks) {
		return new SoftMark(icon, rgb, label, entity, at, blocks, radius, glow);
	}

	public SoftMark glow(float blocks) {
		return new SoftMark(icon, rgb, label, entity, at, beyond, radius, blocks);
	}

	static void write(RegistryFriendlyByteBuf b, SoftMark m) {
		b.writeVarInt(m.icon.ordinal());
		b.writeInt(m.rgb);
		ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, m.label);
		b.writeVarInt(m.entity + 1);
		b.writeVec3(m.at);
		b.writeFloat(m.beyond);
		b.writeFloat(m.radius);
		b.writeFloat(m.glow);
	}

	static SoftMark read(RegistryFriendlyByteBuf b) {
		return new SoftMark(Icon.byId(b.readVarInt()), b.readInt(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b), b.readVarInt() - 1, b.readVec3(), b.readFloat(), b.readFloat(), b.readFloat());
	}

	public static final net.minecraft.resources.ResourceLocation ICONS = ProjectHeroMod.id("textures/gui/waypoint_icons.png");
}
