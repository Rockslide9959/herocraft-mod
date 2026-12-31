package com.projecthero.mod.sentry.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client (v0.17.5 Sentry): one effect to draw, sent to everyone near it. {@code x/y/z} is where; {@code size} a radius or
 * length; {@code ticks} how long it lasts; {@code tx/ty/tz} a second point (a tendril's end); {@code owner} the entity it belongs to
 * (-1 none).
 */
public record SentryFxPayload(int kind, double x, double y, double z, float size, int ticks, double tx, double ty, double tz, int owner)
		implements CustomPacketPayload {
	/** A golden shockwave ring on the ground. */
	public static final int RING = 0;
	/** A Million Suns going off: the white-gold flash sphere. */
	public static final int SUNS = 1;
	/** A Million Suns charging: the gathering light (ticks = charge time). */
	public static final int SUNS_CHARGE = 2;
	/** Void Rift: the black hole. */
	public static final int RIFT = 3;
	/** Nightfall: the dome of darkness. */
	public static final int NIGHTFALL = 4;
	/** A black tendril from x/y/z to tx/ty/tz (Shadow Lash, Grasp, the takeover's grabs). */
	public static final int TENDRIL = 5;
	/** Erase: the black streak and the shadow burning in. */
	public static final int ERASE = 6;
	/** The sonic boom of the dash. */
	public static final int BOOM = 7;
	/** The golden flash when the Void is thrown out. */
	public static final int THROWN_OUT = 8;
	/** Sentinel Shield: the golden dome (ticks = how long). */
	public static final int SHIELD = 9;
	/** Sun Dive's golden crater. */
	public static final int CRATER = 10;
	/** A helper reaching the Void: a gold thread from them to it. */
	public static final int REACH = 11;
	// moveset 2 (2026-11-18)
	/** Light and Shadow / a Golden Fury kill: the creature comes apart into golden motes (size = its height, tx = its width). */
	public static final int DISINTEGRATE = 12;
	/** Shadow Pool: a pool of shadow spreading on the ground (size = full radius, ticks = how long). */
	public static final int POOL = 13;
	/** Swallow: a black void sphere round the creature {@code owner} (size = radius). */
	public static final int SPHERE = 14;
	/** Nightmare: a wave of horror rolling out (size = radius). */
	public static final int NIGHTMARE = 15;
	/** Shadow Eclipse: a black sun with a gold corona over {@code owner} and the dark under it (size = radius). */
	public static final int ECLIPSE = 16;
	/** A shadow figure (Shadow Clones, Nightmare's manifestations) at x/y/z facing tx/ty/tz (size = height). */
	public static final int SHADE = 17;
	/** Golden Guardian: a pillar of light on someone it helps (size = height). */
	public static final int PILLAR = 18;
	/** Skyward Hurl / the Haymaker: a golden comet trail behind the creature {@code owner}. */
	public static final int COMET = 19;
	/** Round 3: Solar Flare -- a burst of sunlight (rays, rings, a flash nearby) round {@code owner}. */
	public static final int FLARE = 20;
	/** Round 3: Golden Sense -- a golden pulse running out to {@code size} round {@code owner}. */
	public static final int SENSE = 21;
	/** Round 3: the Flight Boost starting -- a sonic-boom ring across {@code owner}'s flight path ({@code to}: the direction point). */
	public static final int BOOST = 22;
	/** Round 3, the Void: Umbral Shroud (a dark swirl round {@code owner} for {@code ticks}) and Shadow Meld (an ink burst). */
	public static final int SHROUD = 23;
	public static final int MELD = 24;
	/** v0.18.11: Light Step -- a streak of light from x/y/z to tx/ty/tz ({@code owner} went). */
	public static final int LIGHT_STEP = 25;
	/** v0.18.11: Reform -- {@code owner} bursts into light here and gathers again (tx = the way his body faced, degrees). */
	public static final int REFORM = 26;
	/** v0.18.11, the takeover: one spot of the tendril field (the ground there darkens for {@code ticks}, then tendrils burst up; size = radius). */
	public static final int FIELD = 27;
	/** v0.18.11: a big hit staggered the Void {@code owner}: gold cracks through the black. */
	public static final int STAGGER = 28;
	// moveset 3 (v0.18.11)
	/** A blow lands: a small burst of light (size = its reach). */
	public static final int IMPACT = 29;
	/** Sun Breaker charging in {@code owner}'s fist (while his state says so) and its shockwave, from x/y/z toward tx/ty/tz (size = length). */
	public static final int CHARGE = 30;
	public static final int SHOCK = 31;
	/** Sky Drag: a glowing scar on the ground from x/y/z to tx/ty/tz (size = its width). */
	public static final int SCRAPE = 32;
	/** Comet: the light {@code owner} pushes ahead of him and leaves behind him. */
	public static final int RAM = 33;
	/** Photon Blast number {@code size}, on its way from x/y/z to tx/ty/tz; and where it burst (tx = its number, size = radius). */
	public static final int BLAST = 34;
	public static final int BLAST_HIT = 35;
	/** Light Lances: {@code size} of them forming behind {@code owner}; and one (number {@code size}) flying at {@code owner}, else to tx/ty/tz. */
	public static final int LANCES = 36;
	public static final int LANCE_FLY = 37;
	/** Solar Storm: the area on the ground, and one beam down from tx/ty/tz to x/y/z. */
	public static final int STORM_AREA = 38;
	public static final int SUNBEAM = 39;
	/** Golden Cyclone round {@code owner} (while he spins; size = radius). */
	public static final int CYCLONE = 40;
	/** Light and Shadow: the two doubles from {@code owner} at x/y/z to the marked spot tx/ty/tz (size = its radius); and where they met. */
	public static final int TWIN = 41;
	public static final int TWIN_HIT = 42;

	public static final CustomPacketPayload.Type<SentryFxPayload> TYPE = new CustomPacketPayload.Type<>(ProjectHeroMod.id("sentry_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SentryFxPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.kind);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		buf.writeFloat(p.size);
		buf.writeVarInt(p.ticks);
		buf.writeDouble(p.tx);
		buf.writeDouble(p.ty);
		buf.writeDouble(p.tz);
		buf.writeVarInt(p.owner + 1);
	}, buf -> new SentryFxPayload(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readVarInt(),
			buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt() - 1));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
