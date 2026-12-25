package com.projecthero.mod.greenlantern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.11, explicit user request: everything a Lantern picks on the suit screen's Customize tab, as separate choices that combine
 * freely -- the suit (body), the mask, whether it is on, how high it sits, the suit's green and the mask's green. All plain
 * numbers so a save from any version loads; {@link #sane} is what the server stores.
 *
 * @param suit       {@link GreenLanternSuitStyle} ordinal
 * @param mask       {@link GreenLanternMask} ordinal, remembered while the mask is off
 * @param maskOn     wear the mask
 * @param maskHeight skin pixels the mask is moved up (+1) or down (-1)
 * @param shade      {@link GreenLanternShade} ordinal of the suit
 * @param maskShade  {@link GreenLanternShade} ordinal of the mask, or {@link #SAME_AS_SUIT}
 */
public record GreenLanternLook(int suit, int mask, boolean maskOn, int maskHeight, int shade, int maskShade) {
	public static final int SAME_AS_SUIT = -1;
	public static final int MAX_MASK_SHIFT = 1;

	public static final Codec<GreenLanternLook> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("suit", 0).forGetter(GreenLanternLook::suit),
			Codec.INT.optionalFieldOf("mask", 0).forGetter(GreenLanternLook::mask),
			Codec.BOOL.optionalFieldOf("mask_on", false).forGetter(GreenLanternLook::maskOn),
			Codec.INT.optionalFieldOf("mask_height", 0).forGetter(GreenLanternLook::maskHeight),
			Codec.INT.optionalFieldOf("shade", 0).forGetter(GreenLanternLook::shade),
			Codec.INT.optionalFieldOf("mask_shade", SAME_AS_SUIT).forGetter(GreenLanternLook::maskShade)
	).apply(i, GreenLanternLook::new));

	public static final StreamCodec<FriendlyByteBuf, GreenLanternLook> STREAM_CODEC = StreamCodec.of((buf, l) -> {
		buf.writeVarInt(l.suit);
		buf.writeVarInt(l.mask);
		buf.writeBoolean(l.maskOn);
		buf.writeVarInt(l.maskHeight);
		buf.writeVarInt(l.shade);
		buf.writeVarInt(l.maskShade);
	}, buf -> new GreenLanternLook(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

	/** A suit just as it was drawn: the mask it came with (if any), its own greens. */
	public static GreenLanternLook own(int suit) {
		GreenLanternSuitStyle style = GreenLanternSuitStyle.byOrdinal(suit);
		GreenLanternMask m = GreenLanternMask.of(style);
		return new GreenLanternLook(style.ordinal(), m == null ? 0 : m.ordinal(), m != null, 0, 0, SAME_AS_SUIT);
	}

	/** This look with every out-of-range number (a tampered packet or save) brought back to a real choice. */
	public GreenLanternLook sane() {
		int ms = maskShade < 0 || maskShade >= GreenLanternShade.values().length ? SAME_AS_SUIT : maskShade;
		return new GreenLanternLook(GreenLanternSuitStyle.byOrdinal(suit).ordinal(), GreenLanternMask.byOrdinal(mask).ordinal(), maskOn,
				Math.max(-MAX_MASK_SHIFT, Math.min(MAX_MASK_SHIFT, maskHeight)), GreenLanternShade.byOrdinal(shade).ordinal(), ms);
	}

	public GreenLanternSuitStyle suitStyle() {
		return GreenLanternSuitStyle.byOrdinal(suit);
	}

	public GreenLanternMask maskStyle() {
		return GreenLanternMask.byOrdinal(mask);
	}

	public GreenLanternShade suitShade() {
		return GreenLanternShade.byOrdinal(shade);
	}

	/** The green the mask is drawn in. */
	public GreenLanternShade maskGreen() {
		return maskShade < 0 ? suitShade() : GreenLanternShade.byOrdinal(maskShade);
	}

	/** Drawn exactly like the suit's own texture file? */
	public boolean isOwn() {
		return drawKey() == own(suit).drawKey();
	}

	/** One number for everything that changes how this look is drawn (a mask that is off adds nothing). */
	public int drawKey() {
		int k = suit | shade << 8;
		return maskOn ? k | 1 << 16 | mask << 17 | (maskHeight + 1) << 21 | maskGreen().ordinal() << 24 : k;
	}

	public GreenLanternLook withSuit(int v) {
		return new GreenLanternLook(v, mask, maskOn, maskHeight, shade, maskShade);
	}

	/** Another mask starts at its own height; the same one keeps the height set for it. */
	public GreenLanternLook withMask(int v, boolean on) {
		return new GreenLanternLook(suit, v, on, v == mask ? maskHeight : 0, shade, maskShade);
	}

	public GreenLanternLook withMaskHeight(int v) {
		return new GreenLanternLook(suit, mask, maskOn, v, shade, maskShade);
	}

	public GreenLanternLook withShade(int v) {
		return new GreenLanternLook(suit, mask, maskOn, maskHeight, v, maskShade);
	}

	public GreenLanternLook withMaskShade(int v) {
		return new GreenLanternLook(suit, mask, maskOn, maskHeight, shade, v);
	}
}
