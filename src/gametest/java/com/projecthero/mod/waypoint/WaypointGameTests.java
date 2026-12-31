package com.projecthero.mod.waypoint;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.waypoint.WaypointMod.Edit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;

/** v0.18.11: the player's own waypoints, and the ones the game shows. */
public class WaypointGameTests implements FabricGameTest {
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setInvulnerable(true);
		p.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getCenter());
		return p;
	}

	private static boolean add(ServerPlayer p, String name) {
		return WaypointMod.edit(p, new Edit(Edit.ADD, 0, name, new BlockPos(100, 70, -50), 2));
	}

	/** Ten and no more; names are cleaned, changed ones keep their place in the list, and they survive saving. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tenWaypointsOfYourOwn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.DROP, 0, "  \u00a7cHome with a name that is far too long for it ", BlockPos.ZERO, 3)), "can't drop one");
		Waypoint home = WaypointMod.of(p).list().stream().filter(w -> w.kind() == Waypoint.Kind.OWN).findFirst().orElseThrow();
		helper.assertTrue(home.pos().equals(p.blockPosition()) && home.name().startsWith("cHome") && home.name().length() <= Waypoint.NAME_MAX && home.colour() == 3, "dropped " + home);
		for (int i = 1; i < Waypoints.MOST; i++) {
			helper.assertTrue(add(p, ""), "no room for number " + (i + 1));
		}
		helper.assertFalse(add(p, "one too many"), "more than " + Waypoints.MOST);
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.CHANGE, home.id(), "Base", new BlockPos(1, 2, 3), 5)), "can't change it");
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.HIDE, home.id(), "", BlockPos.ZERO, 0)), "can't hide it");
		Waypoint now = WaypointMod.of(p).byId(home.id());
		helper.assertTrue(now.name().equals("Base") && now.pos().equals(new BlockPos(1, 2, 3)) && now.colour() == 5 && now.hidden(), "changed to " + now);
		var saved = Waypoints.CODEC.encodeStart(NbtOps.INSTANCE, WaypointMod.of(p)).getOrThrow();
		helper.assertTrue(Waypoints.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(WaypointMod.of(p)), "saving loses something");
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.DELETE, home.id(), "", BlockPos.ZERO, 0)) && WaypointMod.of(p).own() == Waypoints.MOST - 1, "can't delete it");
		p.discard();
		helper.succeed();
	}

	/** The spawn waypoint follows the bed and can't be deleted; it isn't one of the ten. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void spawnWaypointFollowsTheBed(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		WaypointMod.secondForTest(p);
		Waypoint w = WaypointMod.of(p).first(Waypoint.Kind.SPAWN);
		helper.assertTrue(w != null && w.pos().equals(p.server.overworld().getSharedSpawnPos()) && WaypointMod.of(p).own() == 0, "at first " + w);
		BlockPos bed = new BlockPos(321, 65, 123);
		p.setRespawnPosition(helper.getLevel().dimension(), bed, 0, true, false);
		WaypointMod.secondForTest(p);
		helper.assertTrue(WaypointMod.of(p).first(Waypoint.Kind.SPAWN).pos().equals(bed), "it stayed behind");
		helper.assertFalse(WaypointMod.edit(p, new Edit(Edit.DELETE, WaypointMod.of(p).first(Waypoint.Kind.SPAWN).id(), "", BlockPos.ZERO, 0)), "deleted");
		p.discard();
		helper.succeed();
	}

	/** The newest death only; it goes when the player is back within five blocks. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void deathWaypointGoesWhenYouAreBack(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		WaypointMod.died(p);
		p.moveTo(p.getX() + 40, p.getY(), p.getZ());
		WaypointMod.secondForTest(p);
		helper.assertTrue(WaypointMod.of(p).first(Waypoint.Kind.DEATH) != null, "gone at once");
		WaypointMod.died(p);
		helper.assertTrue(WaypointMod.of(p).list().stream().filter(w -> w.kind() == Waypoint.Kind.DEATH).count() == 1, "one for every death");
		p.moveTo(p.getX() + 6, p.getY(), p.getZ());
		WaypointMod.secondForTest(p);
		helper.assertTrue(WaypointMod.of(p).first(Waypoint.Kind.DEATH) != null, "gone from six blocks away");
		p.moveTo(p.getX() - 3, p.getY(), p.getZ());
		WaypointMod.secondForTest(p);
		helper.assertTrue(WaypointMod.of(p).first(Waypoint.Kind.DEATH) == null, "still there");
		p.discard();
		helper.succeed();
	}

	/** Shown to those it is for until it is done, and a secret one never gives the spot away. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void softMarksUntilDone(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = player(helper);
		ServerPlayer other = player(helper);
		Villager v = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(2, 2, 2));
		String source = "test:" + UUID.randomUUID();
		SoftMarks.show(List.of(p), level, source, List.of(SoftMark.on(SoftMark.Icon.INJURED, v, Component.literal("v")).glow(30)), Component.literal("do it"), SoftMarks.UNTIL_DONE);
		helper.assertTrue(SoftMarks.shownTo(p).stream().anyMatch(g -> g.source().equals(source) && g.marks().get(0).entity() == v.getId()), "not shown");
		helper.assertTrue(SoftMarks.shownTo(other).stream().noneMatch(g -> g.source().equals(source)), "shown to somebody else");
		SoftMarks.done(source);
		helper.assertTrue(SoftMarks.shownTo(p).stream().noneMatch(g -> g.source().equals(source)), "shown for ever");
		for (int i = 0; i < 50; i++) {
			BlockPos spot = new BlockPos(i * 37, 64, i * -91);
			SoftMark m = SoftMark.secret(SoftMark.Icon.BASE, spot, 60, Component.empty());
			double off = Math.hypot(m.at().x - spot.getX(), m.at().z - spot.getZ());
			helper.assertTrue(off > 5 && off < 58 && m.at().y == 0 && m.entity() < 0, "the circle's middle is " + off + " from the spot");
			helper.assertTrue(m.equals(SoftMark.secret(SoftMark.Icon.BASE, spot, 60, Component.empty())), "the circle moves about");
		}
		p.discard();
		other.discard();
		helper.succeed();
	}

	/** Every crime says what to do. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyCrimeIsExplained(GameTestHelper helper) {
		for (CrimeType t : CrimeType.values()) {
			helper.assertTrue(Language.getInstance().has("event.projecthero.crime." + t.id() + ".how"), t + " isn't explained");
		}
		helper.succeed();
	}
}
