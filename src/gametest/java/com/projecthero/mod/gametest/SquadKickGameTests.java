package com.projecthero.mod.gametest;

import java.util.UUID;

import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.squad.Squads;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user): "add a kick player button in the squad menu, the button should work even if the player isn't on the
 * world". The squad screen's Kick button and {@code /squad kick} both end in {@link Squads#kick}, by UUID. These check the
 * rules it enforces: the leader kicks an online member (out at once, protection gone), an offline member who is not in the
 * world at all (out, with a notice saved for their next login), nobody else may kick, the leader cannot kick themselves,
 * a stale target is refused, and the result is in the saved data.
 */
public class SquadKickGameTests implements FabricGameTest {
	private static ServerPlayer at(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 v = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(v.x, v.y, v.z, 0f, 0f);
		return p;
	}

	private static Squad squad(MinecraftServer server, ServerPlayer leader) {
		return SquadManager.get(server).create("kick" + leader.getUUID().toString().substring(0, 8), leader.getUUID());
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_kick")
	public void theLeaderKicksAnOnlineMember(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		SquadManager manager = SquadManager.get(server);
		ServerPlayer leader = at(helper, 2.5, 2.5);
		ServerPlayer mate = at(helper, 4.5, 2.5);
		Squad squad = squad(server, leader);
		manager.addMember(squad, mate.getUUID());
		try {
			helper.assertTrue(Squads.areAllies(leader, mate), "squadmates before the kick");
			helper.assertTrue(Squads.kick(leader, mate.getUUID()) == null, "the leader may kick a member");
			helper.assertTrue(manager.squadOf(mate.getUUID()) == null, "the kicked member is in no squad");
			helper.assertFalse(Squads.areAllies(leader, mate), "no longer allies");
			helper.assertFalse(Squads.shields(leader, mate), "squad protection is gone at once");
			helper.assertTrue(manager.squadOf(leader.getUUID()) == squad && squad.size() == 1,
					"the squad lives on with the leader alone after the last other member goes");
			helper.assertTrue(manager.pendingKickNotice(mate.getUUID()) == null,
					"an online player is told on the spot, so no login notice is saved");
		} finally {
			manager.disband(squad);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_kick")
	public void theLeaderKicksAnOfflineMemberByUuid(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		SquadManager manager = SquadManager.get(server);
		ServerPlayer leader = at(helper, 2.5, 2.5);
		ServerPlayer online = at(helper, 4.5, 2.5);
		UUID away = UUID.randomUUID(); // never joined this world: no entity, no player-list entry
		Squad squad = squad(server, leader);
		manager.addMember(squad, online.getUUID());
		manager.addMember(squad, away);
		try {
			helper.assertTrue(server.getPlayerList().getPlayer(away) == null, "the target is not in the world");
			helper.assertTrue(Squads.kick(leader, away) == null, "an offline member can be kicked by UUID");
			helper.assertFalse(squad.has(away), "they are off the roster");
			helper.assertTrue(squad.has(online.getUUID()) && squad.size() == 2, "nobody else is touched");
			helper.assertTrue(squad.name().equals(manager.pendingKickNotice(away)),
					"a notice naming the squad waits for their next login");
			helper.assertTrue(squad.name().equals(manager.takeKickNotice(away)) && manager.pendingKickNotice(away) == null,
					"the notice is given once and then forgotten");

			manager.noteKick(away, squad.name());
			manager.addMember(squad, away);
			helper.assertTrue(manager.pendingKickNotice(away) == null, "re-invited before logging in: the old notice is dropped");
		} finally {
			manager.disband(squad);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_kick")
	public void onlyTheLeaderMayKickAndNeverThemselves(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		SquadManager manager = SquadManager.get(server);
		ServerPlayer leader = at(helper, 2.5, 2.5);
		ServerPlayer mate = at(helper, 4.5, 2.5);
		UUID away = UUID.randomUUID();
		Squad squad = squad(server, leader);
		manager.addMember(squad, mate.getUUID());
		manager.addMember(squad, away);
		try {
			helper.assertTrue(Squads.kick(mate, away) != null, "a plain member cannot kick");
			helper.assertTrue(Squads.kick(mate, leader.getUUID()) != null, "a plain member cannot kick the leader");
			helper.assertTrue(squad.size() == 3, "nobody was removed by the refused kicks");
			helper.assertTrue(Squads.kick(leader, leader.getUUID()) != null, "the leader cannot kick themselves");
			helper.assertTrue(squad.leader().equals(leader.getUUID()) && squad.has(leader.getUUID()), "the leader stays the leader");
			helper.assertTrue(Squads.kick(leader, UUID.randomUUID()) != null, "a stale target (not in the squad) is refused");
			helper.assertTrue(Squads.kick(leader, away) == null, "the real kick goes through");
			helper.assertTrue(Squads.kick(leader, away) != null, "kicking them twice (a stale screen) is refused");
		} finally {
			manager.disband(squad);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_kick")
	public void aKickIsSaved(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		SquadManager manager = SquadManager.get(server);
		ServerPlayer leader = at(helper, 2.5, 2.5);
		UUID away = UUID.randomUUID();
		Squad squad = squad(server, leader);
		manager.addMember(squad, away);
		try {
			manager.setDirty(false);
			helper.assertTrue(Squads.kick(leader, away) == null, "kicked");
			helper.assertTrue(manager.isDirty(), "the kick marks the squad save dirty");
			CompoundTag tag = manager.save(new CompoundTag(), server.registryAccess());
			var squads = tag.getList("Squads", Tag.TAG_COMPOUND);
			boolean found = false;
			for (int i = 0; i < squads.size(); i++) {
				CompoundTag s = squads.getCompound(i);
				if (s.getString("id").equals(squad.id().toString())) {
					found = true;
					helper.assertFalse(s.toString().contains(away.toString()), "the saved roster no longer holds them");
				}
			}
			helper.assertTrue(found, "the squad itself is saved");
			helper.assertTrue(squad.name().equals(tag.getCompound("KickNotices").getString(away.toString())),
					"the login notice is saved too, so it survives a restart");
		} finally {
			manager.takeKickNotice(away);
			manager.disband(squad);
		}
		helper.succeed();
	}
}
