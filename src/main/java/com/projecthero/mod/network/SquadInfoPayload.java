package com.projecthero.mod.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server &rarr; client: the viewer's own squad roster, refreshed a few times a second while they are in
 * one. This is what the squad screen (P) draws -- teammate positions, health and hero identity all come
 * from here rather than from the client guessing, since a squadmate in another dimension or an unloaded
 * chunk is not a client-side entity at all.
 *
 * <p>An empty {@link #squadName()} means "you are not in a squad"; see {@link #none()}. v0.14.16:
 * {@link #friendlyFire()} is the squad's friendly-fire switch, shown to everyone and toggled by the leader.
 */
public record SquadInfoPayload(String squadName, List<Member> members, boolean friendlyFire) implements CustomPacketPayload {
	/** A roster with friendly fire off (the default). */
	public SquadInfoPayload(String squadName, List<Member> members) {
		this(squadName, members, false);
	}

	/**
	 * @param identityKey translation key for the hero identity currently holding their ability slots
	 *                    (see {@code HeroIdentity}), or {@code ""} for none
	 * @param knockedTicks v0.17.5: ticks left on their knockdown countdown, 0 when they are not knocked down
	 * @param hero v0.18.11: the hero they are dressed as ({@code HeroNames}), or null. {@link #name()} stays the account name
	 */
	public record Member(UUID id, String name, boolean online, float health, float maxHealth, float absorption,
			int x, int y, int z, String dimension, String identityKey, boolean leader, int knockedTicks,
			@Nullable Component hero) {
		public Member(UUID id, String name, boolean online, float health, float maxHealth, float absorption,
				int x, int y, int z, String dimension, String identityKey, boolean leader) {
			this(id, name, online, health, maxHealth, absorption, x, y, z, dimension, identityKey, leader, 0, null);
		}

		/** What the squad screen calls them: the hero they are dressed as, or their own name. */
		public Component shownName() {
			return hero != null ? hero : Component.literal(name);
		}

		/** The same with the account name behind a hero name, for picking the right person: "Iron Man (Alex)". */
		public Component fullName() {
			return hero != null ? Component.translatable("screen.projecthero.squad.hero_name", hero, name) : Component.literal(name);
		}

		public boolean knocked() {
			return knockedTicks > 0;
		}
	}

	public static final CustomPacketPayload.Type<SquadInfoPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "squad_info"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SquadInfoPayload> CODEC =
			StreamCodec.ofMember(SquadInfoPayload::write, SquadInfoPayload::read);

	public static SquadInfoPayload none() {
		return new SquadInfoPayload("", List.of());
	}

	private static void write(SquadInfoPayload payload, RegistryFriendlyByteBuf buf) {
		buf.writeUtf(payload.squadName);
		buf.writeVarInt(payload.members.size());
		for (Member m : payload.members) {
			buf.writeUUID(m.id());
			buf.writeUtf(m.name());
			buf.writeBoolean(m.online());
			buf.writeFloat(m.health());
			buf.writeFloat(m.maxHealth());
			buf.writeFloat(m.absorption());
			buf.writeVarInt(m.x());
			buf.writeVarInt(m.y());
			buf.writeVarInt(m.z());
			buf.writeUtf(m.dimension());
			buf.writeUtf(m.identityKey());
			buf.writeBoolean(m.leader());
			buf.writeVarInt(m.knockedTicks()); // v0.17.5
			ComponentSerialization.OPTIONAL_STREAM_CODEC.encode(buf, Optional.ofNullable(m.hero())); // v0.18.11
		}
		buf.writeBoolean(payload.friendlyFire); // v0.14.16
	}

	private static SquadInfoPayload read(RegistryFriendlyByteBuf buf) {
		String name = buf.readUtf();
		int n = buf.readVarInt();
		List<Member> out = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			out.add(new Member(buf.readUUID(), buf.readUtf(), buf.readBoolean(), buf.readFloat(), buf.readFloat(),
					buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(),
					ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(buf).orElse(null)));
		}
		return new SquadInfoPayload(name, out, buf.readBoolean());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
