package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.fabricmc.fabric.impl.attachment.AttachmentTargetImpl;
import net.fabricmc.fabric.impl.attachment.sync.AttachmentChange;
import net.fabricmc.fabric.impl.attachment.sync.SupportedAttachmentsClientConnection;
import net.fabricmc.fabric.impl.attachment.sync.s2c.AttachmentSyncPayloadS2C;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * v0.18.2: the "Failed to encode packet ... fabric:attachment_sync_v1" disconnect. Fabric refilled the list of a packet it
 * had already sent. Each packet must keep its own list, and together they must hold every change exactly once.
 */
public class AttachmentSyncGameTests implements FabricGameTest {
	/** Keeps every attachment sync packet "in flight", with what its list held at the moment it was sent. */
	private static final class CapturingConnection extends Connection {
		private final List<AttachmentSyncPayloadS2C> sent = new ArrayList<>();
		private final List<List<AttachmentChange>> atSend = new ArrayList<>();

		private CapturingConnection() {
			super(PacketFlow.SERVERBOUND);
		}

		@Override
		public void send(Packet<?> packet, @Nullable PacketSendListener listener, boolean flush) {
			if (packet instanceof ClientboundCustomPayloadPacket custom
					&& custom.payload() instanceof AttachmentSyncPayloadS2C payload) {
				this.sent.add(payload);
				this.atSend.add(new ArrayList<>(payload.attachments()));
			}
		}
	}

	private static ServerPlayer player(GameTestHelper helper, CapturingConnection connection) {
		var server = helper.getLevel().getServer();
		GameProfile profile = new GameProfile(UUID.randomUUID(), "sync-test");
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, ClientInformation.createDefault());
		new ServerGamePacketListenerImpl(server, connection, player, CommonListenerCookie.createInitial(profile, false));
		((SupportedAttachmentsClientConnection) (Object) connection)
				.fabric_setSupportedAttachments(AttachmentRegistryImpl.getSyncableAttachments());
		return player;
	}

	private static void sendAndCheck(GameTestHelper helper, CapturingConnection connection, ServerPlayer player,
			List<AttachmentChange> changes) {
		connection.sent.clear();
		connection.atSend.clear();
		AttachmentChange.partitionAndSendPackets(new ArrayList<>(changes), player);

		helper.assertTrue(connection.sent.size() >= 2,
				changes.size() + " changes should need at least two packets, got " + connection.sent.size());
		Set<AttachmentChange> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (int i = 0; i < connection.sent.size(); i++) {
			List<AttachmentChange> now = connection.sent.get(i).attachments();
			helper.assertTrue(now.equals(connection.atSend.get(i)), "packet " + i + " changed after it was sent: "
					+ connection.atSend.get(i).size() + " changes then, " + now.size() + " now");
			for (AttachmentChange change : now) {
				helper.assertTrue(seen.add(change), "a change was sent twice: " + change.type().identifier());
			}
		}
		helper.assertTrue(seen.size() == changes.size(), "sent " + seen.size() + " of " + changes.size() + " changes");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void syncPacketsKeepTheirOwnList(GameTestHelper helper) {
		CapturingConnection connection = new CapturingConnection();
		ServerPlayer player = player(helper, connection);
		List<AttachmentChange> changes = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			changes.add(AttachmentChange.create(((AttachmentTargetImpl) player).fabric_getSyncTargetInfo(),
					ModAttachments.ALL_MIGHT_STATE, ModAttachments.ALL_MIGHT_STATE.initializer().get(), helper.getLevel().registryAccess()));
		}
		sendAndCheck(helper, connection, player, changes);
		helper.succeed();
	}

	/** The real case: a player who has touched every power, coming into view. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void playerWithEveryPowerStateSyncsWhole(GameTestHelper helper) {
		CapturingConnection connection = new CapturingConnection();
		ServerPlayer player = player(helper, connection);
		for (ResourceLocation id : AttachmentRegistryImpl.getSyncableAttachments()) {
			AttachmentType<?> type = AttachmentRegistryImpl.get(id);
			if (id.getNamespace().equals(ProjectHeroMod.MOD_ID) && type != null && type.initializer() != null) {
				player.getAttachedOrCreate(type);
			}
		}
		List<AttachmentChange> changes = new ArrayList<>();
		((AttachmentTargetImpl) player).fabric_computeInitialSyncChanges(player, changes::add);
		sendAndCheck(helper, connection, player, changes);
		helper.succeed();
	}
}
