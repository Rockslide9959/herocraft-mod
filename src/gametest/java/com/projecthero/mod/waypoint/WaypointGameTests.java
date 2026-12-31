package com.projecthero.mod.waypoint;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.waypoint.WaypointMod.Edit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;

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

	private static GlobalPos bed(GameTestHelper helper, ServerPlayer p, BlockPos at) {
		helper.setBlock(at, Blocks.RED_BED);
		GlobalPos g = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(at));
		p.setRespawnPosition(g.dimension(), g.pos(), 0, false, false);
		return g;
	}

	private static Waypoint spawn(ServerPlayer p) {
		return WaypointMod.of(p).first(Waypoint.Kind.SPAWN);
	}

	/** Never by itself, never the world spawn; only the answer to a question makes one. It isn't one of the ten. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void spawnWaypointOnlyWhenAsked(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		WaypointMod.secondForTest(p);
		helper.assertTrue(spawn(p) == null && !WaypointMod.edit(p, new Edit(Edit.SPAWN, 0, "", BlockPos.ZERO, 0)), "one without a set spawn point");
		helper.assertFalse(SpawnWaypoint.answer(p, true), "an answer nobody asked for");
		GlobalPos bed = bed(helper, p, new BlockPos(2, 2, 2));
		WaypointMod.secondForTest(p);
		helper.assertTrue(spawn(p) == null, "it came by itself");
		helper.assertFalse(SpawnWaypoint.ask(p, GlobalPos.of(bed.dimension(), bed.pos().above())), "asked about a bed that isn't the spawn point");
		helper.assertTrue(SpawnWaypoint.ask(p, bed) && SpawnWaypoint.answer(p, true), "not asked");
		helper.assertTrue(spawn(p) != null && spawn(p).pos().equals(bed.pos()) && WaypointMod.of(p).own() == 0, "made " + spawn(p));
		helper.assertFalse(SpawnWaypoint.ask(p, bed), "asked again");
		helper.assertFalse(SpawnWaypoint.answer(p, true), "answered twice");
		p.discard();
		helper.succeed();
	}

	/** Another bed: asks to move it. The bed gone: the waypoint too. Not now and Delete: that bed doesn't ask again, the page still can. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void spawnWaypointMovesAndGoes(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		GlobalPos one = bed(helper, p, new BlockPos(2, 2, 2));
		helper.assertTrue(SpawnWaypoint.ask(p, one) && SpawnWaypoint.answer(p, true), "not asked");
		int id = spawn(p).id();
		GlobalPos two = bed(helper, p, new BlockPos(5, 2, 2));
		WaypointMod.secondForTest(p);
		helper.assertTrue(spawn(p).pos().equals(one.pos()), "it moved by itself");
		helper.assertTrue(SpawnWaypoint.ask(p, two) && SpawnWaypoint.answer(p, true), "not asked to move it");
		helper.assertTrue(spawn(p).id() == id && spawn(p).pos().equals(two.pos()), "not moved: " + spawn(p));
		helper.setBlock(new BlockPos(5, 2, 2), Blocks.AIR);
		WaypointMod.secondForTest(p);
		helper.assertTrue(spawn(p) == null, "still there without the bed");
		GlobalPos three = bed(helper, p, new BlockPos(2, 2, 5));
		helper.assertTrue(SpawnWaypoint.ask(p, three) && SpawnWaypoint.answer(p, false) && spawn(p) == null, "Not now made one");
		helper.assertFalse(SpawnWaypoint.ask(p, three), "asked again after Not now");
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.SPAWN, 0, "", BlockPos.ZERO, 0)) && spawn(p).pos().equals(three.pos()), "the page can't add it");
		helper.assertTrue(WaypointMod.edit(p, new Edit(Edit.DELETE, spawn(p).id(), "", BlockPos.ZERO, 0)) && spawn(p) == null, "can't delete it");
		helper.assertFalse(SpawnWaypoint.ask(p, three), "asked again after Delete");
		p.setRespawnPosition(helper.getLevel().dimension(), null, 0, false, false);
		WaypointMod.secondForTest(p);
		helper.assertTrue(spawn(p) == null, "one at the world spawn");
		p.discard();
		helper.succeed();
	}

	/** A respawn anchor is a spawn point too; the automatic waypoint of older saves goes, unless it was named. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anchorsAndOlderSaves(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.setBlock(new BlockPos(2, 2, 2), Blocks.RESPAWN_ANCHOR);
		GlobalPos anchor = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(2, 2, 2)));
		p.setRespawnPosition(anchor.dimension(), anchor.pos(), 0, false, false);
		helper.assertTrue(SpawnWaypoint.ask(p, anchor) && SpawnWaypoint.answer(p, true) && spawn(p) != null, "no waypoint at an anchor");
		p.removeAttached(SpawnWaypoint.ASKED);
		SpawnWaypoint.joined(p);
		helper.assertTrue(spawn(p) == null, "the automatic one is still there");
		WaypointMod.edit(p, new Edit(Edit.SPAWN, 0, "", BlockPos.ZERO, 0));
		SpawnWaypoint.joined(p);
		helper.assertTrue(spawn(p) != null, "taken away twice");
		WaypointMod.edit(p, new Edit(Edit.CHANGE, spawn(p).id(), "My bed", BlockPos.ZERO, 1));
		p.setRespawnPosition(anchor.dimension(), null, 0, false, false);
		p.removeAttached(SpawnWaypoint.ASKED);
		SpawnWaypoint.joined(p);
		helper.assertTrue(spawn(p) == null && WaypointMod.of(p).list().stream().anyMatch(w -> w.kind() == Waypoint.Kind.OWN && w.name().equals("My bed")), "the named one is lost");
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
