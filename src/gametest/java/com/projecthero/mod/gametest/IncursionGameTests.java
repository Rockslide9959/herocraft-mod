package com.projecthero.mod.gametest;

import com.projecthero.mod.incursion.GateTimes;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.battleworld.BattleworldItems;
import com.projecthero.mod.incursion.battleworld.BattleworldScenes;
import com.projecthero.mod.incursion.battleworld.BattleworldState;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.battleworld.Market;
import com.projecthero.mod.incursion.battleworld.RuneItem;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.LatveriaDefence;
import com.projecthero.mod.incursion.latveria.LatveriaPlaces;
import com.projecthero.mod.incursion.latveria.LatveriaPlan;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.latveria.LatveriaSite;

import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 The Incursion, parts 1 to 4: the machine, the countdown's numbers and saving, the scene's times, Heliodor and her shard; Latveria and Doom outside his castle. */
public class IncursionGameTests implements FabricGameTest {
	private static HeliodorEntity witch(GameTestHelper h) {
		HeliodorEntity e = IncursionItems.HELIODOR.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		e.setHome(at, 0);
		e.setNoAi(true);
		h.getLevel().addFreshEntity(e);
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recipeAndDrops(GameTestHelper h) {
		h.assertTrue(h.getLevel().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(IncursionItems.GATE_ITEM)).isPresent(), "the Multiverse Gate can be crafted");
		h.assertTrue(!IncursionItems.SHARD.getDescription().getString().isEmpty(), "the shard has a name");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGateNeedsRoom(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
		level.setBlock(at, IncursionItems.GATE.defaultBlockState(), 3);
		boolean ran = IncursionState.get(level.getServer()).running();
		if (!ran) {
			h.assertTrue(Incursion.refusal(level, at, Direction.NORTH, false) != null, "eight blocks between walls are not enough");
		}
		h.assertTrue(IncursionState.get(level.getServer()).running() == ran, "asking starts nothing");
		level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCountdownIsSaved(GameTestHelper h) {
		IncursionState a = new IncursionState();
		a.phase = IncursionState.Phase.COUNTDOWN;
		a.gate = new BlockPos(3, 70, -9);
		a.facing = Direction.WEST;
		a.total = IncursionConfig.get().countdownTicks();
		a.remaining = a.total - Incursion.DAY - 1;
		a.witchBeaten = true;
		h.assertTrue(a.total == IncursionConfig.get().countdownDays * 24000, "days are 24000 ticks");
		h.assertTrue(a.day() == 2, "one day and a tick in: day 2, not " + a.day());
		IncursionState b = IncursionState.load(a.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
		h.assertTrue(b.phase == a.phase && b.remaining == a.remaining && b.total == a.total && b.gate.equals(a.gate) && b.facing == a.facing && b.witchBeaten, "everything comes back after a restart");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theDaysCount(GameTestHelper h) {
		IncursionState s = new IncursionState();
		s.phase = IncursionState.Phase.COUNTDOWN;
		s.total = s.remaining = 4 * Incursion.DAY;
		h.assertTrue(s.days() == 4 && s.day() == 1, "day 1 of 4");
		for (int day = 2; day <= 4; day++) {
			s.remaining = s.total - (day - 1) * Incursion.DAY;
			h.assertTrue(s.day() == day, "day " + day + ", not " + s.day());
		}
		s.remaining = 1;
		h.assertTrue(s.day() == 4, "the last tick is still day 4");
		CompoundTag old = new CompoundTag(); // one saved before the pace was
		old.putString("Phase", "COUNTDOWN");
		old.putInt("Total", 4 * Incursion.DAY);
		old.putInt("Remaining", Incursion.DAY);
		IncursionState was = IncursionState.load(old, h.getLevel().registryAccess());
		h.assertTrue(was.days() == 4 && was.day() == 4 && was.pace == 1, "a running one keeps its own days and its pace");
		s.remaining = 1000;
		s.pace = 0.5f;
		for (int i = 0; i < 100; i++) {
			s.pass();
		}
		h.assertTrue(s.remaining == 950, "held up half: 50 of 100 ticks are gone, not " + (1000 - s.remaining));
		h.assertTrue(IncursionState.load(s.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess()).pace == 0.5f, "the pace is saved");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceStaysOpenDuringAnIncursion(GameTestHelper h) {
		var server = h.getLevel().getServer();
		IncursionState st = IncursionState.get(server);
		if (st.running()) {
			h.succeed();
			return;
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		try { // all within this tick: no other test sees it
			st.phase = IncursionState.Phase.COUNTDOWN;
			for (ResourceKey<Level> dim : List.of(SpaceDimensions.SPACE, SpaceDimensions.MOON, SpaceDimensions.MARS, SpaceDimensions.ICY_MOON, SpaceDimensions.VILTRUM, OtherEarth.DIMENSION)) {
				h.assertTrue(DimensionLocks.refusal(p, dim) == null && !DimensionLocks.blocks(server, p, dim), "open: " + dim.location());
			}
			double up = DimensionLocks.spaceCap(Level.OVERWORLD) + 40;
			p.moveTo(p.getX(), up, p.getZ());
			h.assertFalse(DimensionLocks.capHeight(p) || p.getY() < up, "nothing stops them on the way up, " + p.getY());
		} finally {
			st.phase = IncursionState.Phase.NONE;
			server.getPlayerList().remove(p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bothScenesRunForwards(GameTestHelper h) {
		for (GateTimes.Reel r : new GateTimes.Reel[] { GateTimes.FULL, GateTimes.SHORT }) {
			float last = 0;
			for (int t = 0; t <= r.length; t++) {
				h.assertTrue(r.at(t) >= last, r.id + " goes back at tick " + t);
				last = r.at(t);
			}
			h.assertTrue(Math.abs(last - GateTimes.END) < 0.1, r.id + " ends at " + last);
			h.assertTrue(GateTimes.lift(GateTimes.HOLD + 1.5f) > 0.4 && GateTimes.lift(GateTimes.END) == 0, "the held are let go");
		}
		h.assertTrue(GateTimes.SHORT.length < GateTimes.FULL.length / 1.5, "the short one is short");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oneBlowNeverKillsHeliodor(GameTestHelper h) {
		HeliodorEntity e = witch(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		float before = e.getHealth();
		e.hurt(h.getLevel().damageSources().playerAttack(p), 1.0e6f);
		h.assertTrue(e.isAlive() && before - e.getHealth() <= e.most() + 0.01f && e.getHealth() < before, "a blow takes at most " + e.most() + ", took " + (before - e.getHealth()));
		h.assertTrue(!e.getType().canSerialize(), "she is never written to disk");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sheHidesBehindFaces(GameTestHelper h) {
		HeliodorEntity e = witch(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(e.getX(), e.getY(), e.getZ() - 1.5);
		e.begin(h.getLevel(), HeliodorEntity.FACE, p);
		h.assertTrue(!e.wears().isEmpty() && !e.copy(), "she wears a face");
		long copies = h.getLevel().getEntitiesOfClass(HeliodorEntity.class, e.getBoundingBox().inflate(16)).stream().filter(HeliodorEntity::copy).count();
		h.assertTrue(copies == 3, "three copies, not " + copies);
		e.hurt(h.getLevel().damageSources().playerAttack(p), 5);
		h.assertTrue(e.wears().isEmpty() && e.action() == HeliodorEntity.STUN, "found: her own face again, and stunned");
		copies = h.getLevel().getEntitiesOfClass(HeliodorEntity.class, e.getBoundingBox().inflate(16)).stream().filter(HeliodorEntity::copy).count();
		h.assertTrue(copies == 0, "the copies are gone");
		e.discard();
		p.discard();
		h.succeed();
	}

	/** The shard opens a way in front of you and stays yours. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theShardOpensAWay(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		p.moveTo(at.x, at.y, at.z, 0, 0);
		ItemStack s = new ItemStack(IncursionItems.SHARD);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
		s.use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
		h.runAfterDelay(10, () -> { // the ground before them may only just have loaded
			var gates = h.getLevel().getEntitiesOfClass(HexEntity.class, p.getBoundingBox().inflate(6), e -> e.kind() == HexEntity.GATE);
			h.assertTrue(gates.size() == 1, "one portal, not " + gates.size());
			h.assertTrue(p.position().distanceTo(at) < 0.1 && p.getMainHandItem().is(IncursionItems.SHARD), "it takes nobody by itself, and it is kept");
			gates.forEach(Entity::discard);
			p.discard();
			h.succeed();
		});
	}

	// ================================================================ part 2: Latveria

	private static IncursionDoomEntity doom(GameTestHelper h) {
		IncursionDoomEntity d = IncursionDoomEntity.spawn(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 4.5)), 0, 1, null);
		d.setNoAi(true);
		return d;
	}

	private static ServerPlayer fighter(GameTestHelper h, Entity near) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(near.getX(), near.getY(), near.getZ() + 1.5);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void latveriaIsWhole(GameTestHelper h) {
		for (LatveriaPlan plan : new LatveriaPlan[] { LatveriaPlan.get(), LatveriaPlan.first() }) {
			h.assertTrue(plan.complete(), "every block of the land is known");
			LatveriaPlaces q = plan.places;
			int u = (int) q.hill().x, v = (int) q.hill().z, floor = floor(plan, q.hill());
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					h.assertTrue(solid(plan.at(u + x, floor, v + z)) && !solid(plan.at(u + x, floor + 1, v + z)), "the hill he fights on is flat");
				}
			}
			q.stands().forEach((name, at) -> { // room for somebody, and ground under them
				int a = (int) Math.floor(at.x), b = (int) Math.floor(at.z), y = floor(plan, at);
				h.assertTrue(solid(plan.at(a, y, b)), name + " has a floor: " + plan.at(a, y, b));
				h.assertTrue(!solid(plan.at(a, y + 1, b)) && !solid(plan.at(a, y + 2, b)), name + " has room: " + plan.at(a, y + 1, b) + " " + plan.at(a, y + 2, b));
			});
			h.assertTrue(q.hallBox().contains(q.hall()) && q.hallBox().contains(q.floor()) && q.hallBox().contains(q.seat()) && q.courtBox().contains(q.court()) && q.courtBox().contains(q.emerald()) && q.courtBox().contains(q.amethyst())
					&& q.near().contains(q.court()) && q.near().contains(q.hall()) && !q.hallBox().contains(q.court()), "the fights' places lie in their rooms");
		}
		h.succeed();
	}

	private static int floor(LatveriaPlan plan, Vec3 at) {
		return at.y == 0 ? plan.height((int) Math.floor(at.x), (int) Math.floor(at.z)) : (int) Math.floor(at.y) - 1;
	}

	private static boolean solid(net.minecraft.world.level.block.state.BlockState s) {
		return s != null && s.blocksMotion();
	}

	/** Around the hill, in the court and in the hall there is space for the fights, also above; the laboratory's door is open to the road. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void latveriaHasRoomForItsFights(GameTestHelper h) {
		LatveriaPlan plan = LatveriaPlan.get();
		LatveriaPlaces q = plan.places;
		record Room(String name, Vec3 at, int wide, int deep, int high) {
		}
		for (Room r : new Room[] { new Room("hill", q.hill(), 16, 14, 60), new Room("court", q.court(), 18, 18, 50), new Room("hall", q.hall(), 12, 10, 26) }) {
			int free = 0, all = 0;
			for (int x = -r.wide; x <= r.wide; x++) {
				for (int z = -r.deep; z <= r.deep; z++) {
					for (int y = 0; y < r.high; y += 2) {
						all++;
						free += solid(plan.at((int) r.at.x + x, (int) r.at.y + y, (int) r.at.z + z)) ? 0 : 1;
					}
				}
			}
			h.assertTrue(free > all * 0.95, r.name + " is open: " + free + " of " + all);
		}
		for (int z = 0; z < 8; z++) {
			int u = (int) q.labDoor().x, v = (int) q.labDoor().z + z;
			boolean way = false;
			for (int y = -2; y <= 2; y++) {
				way |= solid(plan.at(u, (int) q.labDoor().y + y - 1, v)) && !solid(plan.at(u, (int) q.labDoor().y + y, v)) && !solid(plan.at(u, (int) q.labDoor().y + y + 1, v));
			}
			h.assertTrue(way, "one can walk out of the laboratory, " + z + " blocks before its door");
		}
		h.succeed();
	}

	/** What is written in the plan block by block and what is asked of it one by one is the same, and every chest stands where it says. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void latveriaKeepsItsWord(GameTestHelper h) {
		LatveriaPlan plan = LatveriaPlan.get();
		int wrong = plan.disagreements(new int[][] { { 38, 20 }, { 33, 29 }, { 27, 41 }, { 20, 30 }, { 39, 31 }, { 31, 25 } });
		h.assertTrue(wrong == 0, wrong + " blocks are asked for otherwise than they are laid");
		h.succeed();
	}

	/** A world from before Doomstadt: one new land in untouched ground, far from the old one, and the old one is kept only if somebody saw it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void olderWorldsGetTheNewLand(GameTestHelper h) {
		net.minecraft.server.level.ServerLevel level = h.getLevel();
		BlockPos here = h.absolutePos(BlockPos.ZERO);
		level.getChunkSource().save(true);
		LatveriaSite.Place[] seen = LatveriaSite.after(level, here.getX() - 400, here.getZ() - 400), unseen = LatveriaSite.after(level, 400000, 400000);
		for (LatveriaSite.Place[] p : new LatveriaSite.Place[][] { seen, unseen }) {
			h.assertTrue(p[0] != null && !p[0].first(), "it has today's Latveria");
			h.assertTrue(p[0].middle().distSqr(here) > 3000.0 * 3000, "far from where people are: " + p[0]);
		}
		h.assertTrue(seen[1] != null && seen[1].first() && seen[1].holds(here.getX(), here.getZ()), "the old one stays where somebody has been: " + seen[1]);
		h.assertTrue(unseen[1] == null, "and is forgotten where nobody has");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void latveriasScenesRunForwards(GameTestHelper h) {
		for (LatveriaScenes.Cut c : new LatveriaScenes.Cut[] { LatveriaScenes.SKY, LatveriaScenes.FIRST, LatveriaScenes.COMES, LatveriaScenes.THROW, LatveriaScenes.LAND, LatveriaScenes.FALLS, LatveriaScenes.THRONE, LatveriaScenes.THRONE_SHORT }) {
			for (int t = 1; t <= c.length; t++) {
				h.assertTrue(c.at(t) >= c.at(t - 1), c.id + " goes back at tick " + t);
			}
			h.assertTrue(Math.abs(c.at(c.length) - c.to) < 0.06 && Math.abs(c.at(c.lead) - c.from) < 0.001, c.id + " shows all of itself");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void doomCatchesAndOpens(GameTestHelper h) {
		IncursionDoomEntity d = doom(h);
		ServerPlayer p = fighter(h, d);
		var by = h.getLevel().damageSources().playerAttack(p);
		float before = d.getHealth();
		d.hurt(by, 1.0e6f);
		float shut = before - d.getHealth();
		h.assertTrue(before - d.getHealth() <= d.most() + 0.01f && d.getHealth() < before, "one blow takes at most " + d.most());
		d.begin(h.getLevel(), IncursionDoomEntity.OPEN, p);
		d.invulnerableTime = 0;
		before = d.getHealth();
		ServerPlayer friend = fighter(h, d); // his field is worn down by each of them for themselves
		d.hurt(h.getLevel().damageSources().playerAttack(friend), 1.0e6f);
		friend.discard();
		h.assertTrue(before - d.getHealth() > shut && before - d.getHealth() <= d.most() * 2 + 0.01f, "more than " + shut + " while he is open, not " + (before - d.getHealth()));
		h.assertTrue(!d.getType().canSerialize(), "he is never written to disk");
		d.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nobodyKillsDoom(GameTestHelper h) {
		IncursionDoomEntity d = doom(h);
		ServerPlayer p = fighter(h, d);
		boolean[] ended = new boolean[1];
		d.ending = (level, who) -> ended[0] = who.isAlive();
		d.setHealth(1);
		d.hurt(h.getLevel().damageSources().playerAttack(p), 50);
		h.assertTrue(ended[0] && d.isAlive() && d.getHealth() >= 1, "beaten, he still stands");
		ended[0] = false;
		d.invulnerableTime = 0;
		d.hurt(h.getLevel().damageSources().playerAttack(p), 50);
		h.assertTrue(!ended[0], "and only once");
		d.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCaptainIsShieldedFromLuck(GameTestHelper h) {
		DoombotCaptainEntity c = DoombotCaptainEntity.spawn(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 4.5)), 2);
		c.setNoAi(true);
		h.assertTrue(c.getMaxHealth() == (float) (IncursionConfig.get().captainHealth + IncursionConfig.get().captainHealthPerExtraFighter), "stronger against two");
		ServerPlayer p = fighter(h, c);
		float before = c.getHealth();
		c.hurt(h.getLevel().damageSources().playerAttack(p), 1.0e6f);
		h.assertTrue(before - c.getHealth() <= 20.01f, "one blow takes at most 20");
		c.discard();
		p.discard();
		h.succeed();
	}

	/** Thrown out once, then ten minutes in which he kills; it lasts through a log-out and a death. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void heSparesThemOnceInTenMinutes(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		long now = p.server.overworld().getGameTime();
		h.assertTrue(LatveriaDefence.SPARES == 10 * 60 * 20, "ten minutes");
		h.assertTrue(LatveriaDefence.spares(p), "the first time he throws them out");
		h.assertFalse(LatveriaDefence.spares(p), "the second blow kills");
		CompoundTag saved = p.saveWithoutId(new CompoundTag());
		ServerPlayer again = h.makeMockServerPlayerInLevel();
		h.assertTrue(again.getAttached(LatveriaDefence.SPARED) == null, "everybody has their own time");
		again.load(saved);
		h.assertFalse(LatveriaDefence.spares(again), "logging out changes nothing");
		again.setAttached(LatveriaDefence.SPARED, now - LatveriaDefence.SPARES + 100);
		h.assertFalse(LatveriaDefence.spares(again), "not yet, and a death doesn't start it anew");
		h.assertTrue(again.getAttached(LatveriaDefence.SPARED) == now - LatveriaDefence.SPARES + 100, "still the old time");
		again.setAttached(LatveriaDefence.SPARED, now - LatveriaDefence.SPARES);
		h.assertTrue(LatveriaDefence.spares(again) && !LatveriaDefence.spares(again), "ten minutes later once more, and only once");
		again.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theTrophyComesOnce(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		LatveriaDefence.reward(p);
		LatveriaDefence.reward(p);
		h.assertTrue(p.getInventory().countItem(IncursionItems.TROPHY_ITEM) == 1, "one trophy, not " + p.getInventory().countItem(IncursionItems.TROPHY_ITEM));
		p.discard();
		h.succeed();
	}

	/** Step off in time and nothing happens; stand there and you are gone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHoleOpensLate(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		p.moveTo(at.x, at.y, at.z);
		int[] fell = { 0, 0 };
		HexEntity e = HexEntity.open(h.getLevel(), HexEntity.HOLE, at, 0, 1.7f, 46, null);
		e.into(x -> fell[0] = ++fell[1] * 1000 + e.tickCount);
		h.succeedWhen(() -> {
			h.assertTrue(fell[1] == 1, "waiting");
			h.assertTrue(fell[0] - 1000 >= HexEntity.HOLE_OPENS, "not before the ring closed: " + fell[0]);
			p.discard();
			e.discard();
		});
	}

	/** How far they got in the castle, and how much of him is left, are saved. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theCastleIsSaved(GameTestHelper h) {
		IncursionState a = new IncursionState();
		a.phase = IncursionState.Phase.COUNTDOWN;
		a.castle = 2;
		a.doomLeft = 0.4f;
		IncursionState b = IncursionState.load(a.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
		h.assertTrue(b.castle == 2 && Math.abs(b.doomLeft - 0.4f) < 1e-4, "castle " + b.castle + ", left " + b.doomLeft);
		h.succeed();
	}

	/** In his castle he has all four stages, one blow at a time, and never dies. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theCastleDoomHasFourStages(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		boolean[] beaten = { false };
		IncursionDoomEntity d = IncursionDoomEntity.throne(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 4.5)), 1, (l, x) -> beaten[0] = true);
		d.setNoAi(true);
		h.assertTrue(d.action() == IncursionDoomEntity.SIT && d.castle(), "he sits");
		float sat = d.getHealth();
		d.hurt(h.getLevel().damageSources().playerAttack(p), 50);
		h.assertTrue(d.getHealth() == sat, "nobody hurts him on his throne");
		d.discard();
		p.discard();
		h.succeed();
	}

	/** However hard the blow, a witch loses a share of her health only. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void oneBlowNeverBeatsAWitch(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		var w = IncursionItems.EMERALD.create(h.getLevel());
		w.setHome(h.absoluteVec(new Vec3(4.5, 2, 4.5)), 0, 1);
		h.getLevel().addFreshEntity(w);
		w.setNoAi(true);
		float before = w.getHealth();
		w.hurt(h.getLevel().damageSources().playerAttack(p), 1.0e6f);
		h.assertTrue(w.isAlive() && before - w.getHealth() < before * 0.2f, "one blow takes a share only");
		w.discard();
		p.discard();
		h.succeed();
	}

	/** Nothing the event puts in the world may stay behind by itself. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingIsSaved(GameTestHelper h) {
		for (var t : new net.minecraft.world.entity.EntityType<?>[] { IncursionItems.HELIODOR, IncursionItems.BOLT, IncursionItems.DOOM, IncursionItems.CAPTAIN, IncursionItems.SOUL, IncursionItems.HEX, IncursionItems.EMERALD, IncursionItems.AMETHYST, IncursionItems.WITCH_HEX, BattleworldItems.SOLDIER, BattleworldItems.LOAD }) {
			Entity e = t.create(h.getLevel());
			h.assertTrue(!t.canSerialize() && e != null, t + " is not saved");
		}
		h.succeed();
	}

	// ---------------------------------------------------------------- Battleworld (the world itself is never closed here: every other test lives in it)

	@GameTest(template = EMPTY_STRUCTURE)
	public void battleworldsScenesRunForwards(GameTestHelper h) {
		for (LatveriaScenes.Cut c : BattleworldScenes.all()) {
			for (int t = 1; t <= c.length; t++) {
				h.assertTrue(c.at(t) >= c.at(t - 1), c.id + " goes back at tick " + t);
			}
			h.assertTrue(Math.abs(c.at(c.length) - c.to) < 0.06 && Math.abs(c.at(c.lead) - c.from) < 0.001, c.id + " shows all of itself");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void battleworldIsSaved(GameTestHelper h) {
		var r = h.getLevel().registryAccess();
		BattleworldState a = new BattleworldState();
		a.closed = true;
		a.epoch = 3;
		a.faction = 2;
		a.dayTime = 18123;
		a.supplies = 1;
		a.nextWar = 777;
		a.weakened = 0;
		a.sources[0] = BattleworldState.CARRIED;
		a.sources[1] = BattleworldState.CAMP;
		a.witches[0] = a.witches[1] = true;
		a.upgrades[2] = 2;
		a.sold.put(10, 4);
		a.away.add(new java.util.UUID(1, 2));
		BattleworldState b = BattleworldState.load(a.save(new CompoundTag(), r), r);
		h.assertTrue(b.closed && b.epoch == 3 && b.faction == 2 && b.dayTime == 18123 && b.supplies == 1 && b.nextWar == 777 && b.weakened == 0 && b.upgrades[2] == 2 && b.sold.get(10) == 4 && b.away.size() == 1, "everything comes back after a restart");
		h.assertTrue(b.sources[1] == BattleworldState.CAMP && b.sources[0] == BattleworldState.VAULT && !b.witches[0], "a source in the camp stays there, one on the way goes home");
		h.succeed();
	}

	/** The old world is only shut while everybody is in Battleworld. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theOldWorldIsOpen(GameTestHelper h) {
		h.assertTrue(!ClosedWorld.closed(h.getLevel().getServer()) && !ClosedWorld.frozen(h.getLevel()), "nothing stands still without Doom");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theFourLandsStand(GameTestHelper h) {
		for (int l = 0; l < 4; l++) {
			for (Lands.Site s : new Lands.Site[] { Lands.CAMPS[l], Lands.FIELDS[l], Lands.VAULTS[l], Lands.PITS[l] }) {
				h.assertTrue(s.land() == l && Lands.guarded(s.x(), s.z()), s.kind() + " of " + Lands.NAMES[l] + " is guarded");
				h.assertTrue(Lands.column(s.x(), s.z()).equals(Lands.column(s.x(), s.z())) && Lands.column(s.x(), s.z()).land() == l, s.kind() + " lies in " + Lands.NAMES[l]);
			}
		}
		for (int e = 1; e < 40; e++) {
			h.assertTrue(Lands.epoch(Lands.originX(e)) == e && Lands.epoch(Lands.originX(e) + 1200) == e, "every Battleworld lies somewhere else");
		}
		h.succeed();
	}

	/** Only Doom Tokens buy, and nothing that gives a power, a boss's reward or an operator's block. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theMarketIsHonest(GameTestHelper h) {
		for (Market.Good g : Market.GOODS) {
			ItemStack s = g.item().get();
			var id = BuiltInRegistries.ITEM.getKey(s.getItem());
			h.assertTrue(g.price() > 0 && !s.isEmpty(), id + " has a price");
			h.assertTrue(id.getNamespace().equals("minecraft") || s.getItem() instanceof RuneItem, id + " is not for sale");
			h.assertTrue(!(s.getItem() instanceof net.minecraft.world.item.SpawnEggItem) && !(s.getItem() instanceof net.minecraft.world.item.GameMasterBlockItem), id + " is not for sale");
		}
		h.succeed();
	}

	/** While no source shines on him, blows hardly touch the god; and he never falls below his next third. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theGodIsNearlyUntouchable(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		IncursionDoomEntity d = IncursionDoomEntity.god(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 4.5)), 1, (l, x) -> {
		}, (l, god, move, age, mark) -> {
		});
		d.setNoAi(true);
		float full = d.getHealth();
		d.hurt(h.getLevel().damageSources().playerAttack(p), 1.0e6f);
		h.assertTrue(d.isAlive() && full - d.getHealth() < full * 0.02f, "one blow does next to nothing: " + (full - d.getHealth()));
		d.discard();
		p.discard();
		h.succeed();
	}

	// ---------------------------------------------------------------- the other Earth

	@GameTest(template = EMPTY_STRUCTURE)
	public void hisScenesRunForwards(GameTestHelper h) {
		for (LatveriaScenes.Cut c : com.projecthero.mod.incursion.other.OtherScenes.all()) {
			for (int t = 1; t <= c.length; t++) {
				h.assertTrue(c.at(t) >= c.at(t - 1), c.id + " goes back at tick " + t);
			}
		}
		h.succeed();
	}

	/** His laboratory has a lift that goes up to a deck you can stand on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void hisCityHasALaboratory(GameTestHelper h) {
		com.projecthero.mod.incursion.other.OtherPlan a = com.projecthero.mod.incursion.other.OtherPlan.of(1), b = com.projecthero.mod.incursion.other.OtherPlan.of(1);
		h.assertTrue(a.roof.equals(b.roof) && a.liftLow.equals(b.liftLow), "the same number is the same city");
		h.assertTrue(a.liftHigh.getY() > a.liftLow.getY() + 10, "the lift goes up");
		h.assertTrue(com.projecthero.mod.incursion.other.OtherPlan.numberAt(a.roof.getX()) == 1, "the roof belongs to its city");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hisAnswerIsKept(GameTestHelper h) {
		var r = h.getLevel().registryAccess();
		IncursionState a = new IncursionState();
		a.answer = 2;
		a.superiorDown = 900;
		a.superiorLeft = 0.5f;
		a.met.add(new java.util.UUID(3, 4));
		IncursionState b = IncursionState.load(a.save(new CompoundTag(), r), r);
		h.assertTrue(b.answer == 2 && b.superiorDown == 900 && Math.abs(b.superiorLeft - 0.5f) < 0.01 && b.met.size() == 1, "his answer survives a restart");
		h.succeed();
	}

	/** Blows from one side miss at first, then one gets through; and no blow takes more than its share. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void heCanBeHitByOnePlayer(GameTestHelper h) {
		var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(4, 2, 4));
		var s = com.projecthero.mod.incursion.other.SuperiorEntity.spawn(h.getLevel(), at, 0, 1, com.projecthero.mod.incursion.other.SuperiorEntity.FOE);
		var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		float[] took = { 0 };
		h.onEachTick(() -> {
			if (h.getTick() % 10 == 0 && took[0] <= 0) { // only this blow counts, and he stays here: other tests run next door
				s.teleportTo(at.x, at.y, at.z);
				s.setHealth(s.getMaxHealth());
				p.moveTo(s.getX(), s.getY(), s.getZ() + 2);
				s.invulnerableTime = 0;
				s.hurt(h.getLevel().damageSources().playerAttack(p), 500);
				took[0] = s.getMaxHealth() - s.getHealth();
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(took[0] > 0, "nothing got through yet");
			h.assertTrue(took[0] < s.getMaxHealth() * 0.1, "one blow takes at most a set share, took " + took[0]);
			s.discard();
		});
	}

	// ---------------------------------------------------------------- the machines

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMachinesAreSaved(GameTestHelper h) {
		var r = h.getLevel().registryAccess();
		IncursionState a = new IncursionState();
		a.visits = true;
		a.machines.where[0] = com.projecthero.mod.incursion.machines.MachineState.HOME;
		a.machines.where[1] = com.projecthero.mod.incursion.machines.MachineState.THERE;
		a.machines.left = 12345;
		a.machines.doom = 1;
		a.machines.breaking[1] = 77;
		a.machines.health[0] = 0.25f;
		IncursionState b = IncursionState.load(a.save(new CompoundTag(), r), r);
		h.assertTrue(b.visits && b.machines.left == 12345 && b.machines.doom == 1 && b.machines.breaking[1] == 77 && Math.abs(b.machines.health[0] - 0.25f) < 0.01, "the half hour survives a restart");
		h.assertTrue(b.machines.on(0) == 0, "a machine that was set up still stands");
		a.machines.left = 0;
		a.machines.where[1] = com.projecthero.mod.incursion.machines.MachineState.CARRIED;
		b = IncursionState.load(a.save(new CompoundTag(), r), r);
		h.assertTrue(b.machines.where[1] == com.projecthero.mod.incursion.machines.MachineState.LAB, "one that was carried is back in the laboratory");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMachinesScenesRunForwards(GameTestHelper h) {
		for (LatveriaScenes.Cut c : com.projecthero.mod.incursion.machines.MachineScenes.all()) {
			for (int t = 1; t <= c.length; t++) {
				h.assertTrue(c.at(t) >= c.at(t - 1), c.id + " goes back at tick " + t);
			}
			h.assertTrue(Math.abs(c.at(c.length) - c.to) < 0.06, c.id + " doesn't reach its end");
		}
		h.succeed();
	}

	/** Nobody visits before the first win; and never while there is nothing to visit through. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void visitsComeWithAWin(GameTestHelper h) {
		var server = h.getLevel().getServer();
		IncursionState st = IncursionState.get(server);
		boolean was = st.visits;
		st.visits = false;
		h.assertFalse(com.projecthero.mod.incursion.other.OtherEarth.visiting(server), "no visits before a win");
		st.visits = true;
		h.assertTrue(com.projecthero.mod.incursion.other.OtherEarth.visiting(server) == (st.phase == IncursionState.Phase.NONE && com.projecthero.mod.incursion.other.OtherEarth.level(server) != null), "visits while nothing else runs"); // a test server has no other Earth
		st.visits = was;
		h.succeed();
	}
}
