package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk1IronCharge;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk2GoldenSpin;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk3ShockBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk4DepthCharge;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk5ShockTrap;
import com.projecthero.mod.ironman.entity.DepthChargeEntity;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.ShockTrapEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk I to Mk V Sneak+C attacks: each does its damage, starts its cooldown, takes its energy, leaves squad mates
 * alone and stops with its owner. Every test is its own batch, so an area move never reaches a neighbour's dummies.
 */
public class IronManSneakCEraOneGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;

	// ------------------------------------------------------------------ helpers

	/** A mock player at block (x, 1, z), in {@code suit} when given, facing +X. */
	private static ServerPlayer player(GameTestHelper h, String suit, int x, int z) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(-90f);
		p.setYHeadRot(-90f);
		p.setXRot(0f);
		p.setOnGround(true);
		if (suit != null) {
			TonyStark.grant(p);
			for (int i = 0; i < 4; i++) {
				p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
			}
			TonyStark.setActiveSuit(p, suit);
			IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
			IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		}
		return p;
	}

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		return player(h, suit, 1, 3);
	}

	/** Stone under everything: the test area has no floor at the height the mobs stand, and a trap or barrel drops to what is there. */
	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	private static Spider dummy(GameTestHelper h, int x, int y, int z) {
		Spider s = h.spawn(EntityType.SPIDER, new BlockPos(x, y, z));
		s.setNoAi(true);
		s.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		s.setHealth(HP);
		s.setPersistenceRequired();
		return s;
	}

	/** Like {@link #dummy}, but knockback really moves it (it stands still by itself): what a move does to a live mob. */
	private static Spider loose(GameTestHelper h, int x, int y, int z) {
		Spider s = dummy(h, x, y, z);
		s.setNoAi(false);
		s.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		s.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0);
		s.goalSelector.removeAllGoals(g -> true);
		return s;
	}

	private static void took(GameTestHelper h, Spider s, float want, String what) {
		float got = HP - s.getHealth();
		h.assertTrue(Math.abs(got - want) < 0.05f, what + ": expected " + want + ", got " + got);
	}

	/** Taps Sneak+C and checks it went off, paid its energy and went on cooldown, so a second tap is refused. */
	private static void tap(GameTestHelper h, ServerPlayer p, String suit, String id, float energy, int cooldown) {
		IronManComicKit.Move m = IronManSneakC.move(suit);
		h.assertTrue(m != null && m.id().equals(id), suit + ": Sneak+C is " + id);
		float before = IronManEnergy.energy(p, suit);
		h.assertTrue(IronManSneakC.tapForTests(p), id + " goes off");
		float paid = before - IronManEnergy.energy(p, suit);
		h.assertTrue(Math.abs(paid - energy) < 0.05f, id + " costs " + energy + ", took " + paid);
		long left = (long) TonyStark.abilityCooldownRemaining(p, suit, m.cooldownKey());
		h.assertTrue(left > cooldown - 5 && left <= cooldown, id + " cooldown " + cooldown + ", got " + left);
		h.assertFalse(IronManSneakC.tapForTests(p), id + " refuses a second press while it recharges");
		h.assertTrue(before - IronManEnergy.energy(p, suit) - energy < 0.05f, id + ": a refused press costs nothing");
	}

	private static void leave(GameTestHelper h, ServerPlayer... players) {
		for (ServerPlayer p : players) {
			if (!p.isRemoved()) {
				h.getLevel().getServer().getPlayerList().remove(p);
			}
		}
	}

	private static Squad squad(GameTestHelper h, ServerPlayer leader, ServerPlayer mate) {
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("sc" + leader.getUUID().toString().substring(0, 8), leader.getUUID());
		squads.addMember(squad, mate.getUUID());
		return squad;
	}

	private static List<DepthChargeEntity> charges(GameTestHelper h, ServerPlayer p) {
		return List.copyOf(h.getLevel().getEntities(IronManEntityTypes.DEPTH_CHARGE, e -> e.isAlive() && p.getUUID().equals(e.ownerId())));
	}

	// ------------------------------------------------------------------ text

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_text")
	public void everyMoveHasItsText(GameTestHelper h) {
		for (String suit : new String[] { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v" }) {
			IronManComicKit.Move m = IronManSneakC.move(suit);
			h.assertTrue(m != null, suit + " has a Sneak+C move");
			h.assertTrue(m.cooldownTicks() > 0 && m.damage() > 0, m.id() + " has a cooldown and damage");
			h.assertTrue(Language.getInstance().has(m.nameKey()), m.id() + " has a name");
			h.assertTrue(Language.getInstance().has("projecthero.guide.iron_man.comic." + m.id()), m.id() + " has a description");
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ damage, cooldown, energy

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_charge", timeoutTicks = 100)
	public void ironChargeHitsEverythingOnItsLineOnce(GameTestHelper h) {
		ServerPlayer p = tony(h, Mk1IronCharge.SUIT);
		Spider ahead = dummy(h, 4, 1, 3);
		Spider behind = dummy(h, 1, 1, 6);
		tap(h, p, Mk1IronCharge.SUIT, Mk1IronCharge.ID, Mk1IronCharge.ENERGY, Mk1IronCharge.COOLDOWN_TICKS);
		h.runAfterDelay(40, () -> {
			took(h, ahead, Mk1IronCharge.DAMAGE, "in the way, once");
			took(h, behind, 0f, "off the line");
			h.assertFalse(EraOneSneakC.running(p), "the charge ends by itself");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_spin", timeoutTicks = 100)
	public void goldenSpinHitsOncePerTurn(GameTestHelper h) {
		ServerPlayer p = player(h, Mk2GoldenSpin.SUIT, 3, 3);
		// loose ones: each turn's ordinary knockback must not carry them out of the next (it did, in the first real client)
		Spider front = loose(h, 5, 1, 3);
		Spider back = loose(h, 1, 1, 3);
		tap(h, p, Mk2GoldenSpin.SUIT, Mk2GoldenSpin.ID, Mk2GoldenSpin.ENERGY, Mk2GoldenSpin.COOLDOWN_TICKS);
		h.runAfterDelay(Mk2GoldenSpin.SPIN_TICKS + 6, () -> {
			took(h, front, Mk2GoldenSpin.DAMAGE * Mk2GoldenSpin.HITS, "in front, every turn");
			took(h, back, Mk2GoldenSpin.DAMAGE * Mk2GoldenSpin.HITS, "behind, every turn");
			h.assertFalse(EraOneSneakC.running(p), "the spin ends by itself");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_shock", timeoutTicks = 100)
	public void shockBurstJumpsAndWeakens(GameTestHelper h) {
		ServerPlayer p = tony(h, Mk3ShockBurst.SUIT);
		// three in the first strike's reach would each take an arc, so the fourth (furthest) can only be reached by a jump
		Spider a = dummy(h, 3, 1, 1);
		Spider b = dummy(h, 3, 1, 3);
		Spider c = dummy(h, 3, 1, 5);
		Spider far = dummy(h, 6, 1, 3);
		tap(h, p, Mk3ShockBurst.SUIT, Mk3ShockBurst.ID, Mk3ShockBurst.ENERGY, Mk3ShockBurst.COOLDOWN_TICKS);
		h.runAfterDelay(30, () -> {
			for (Spider s : List.of(a, b, c)) {
				took(h, s, Mk3ShockBurst.damageAt(0), "a first strike");
			}
			took(h, far, Mk3ShockBurst.damageAt(1), "reached by a jump, once");
			h.assertFalse(EraOneSneakC.running(p), "the burst ends by itself");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_depth_land", timeoutTicks = 120)
	public void depthChargeRollsIntoAnEnemy(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, Mk4DepthCharge.SUIT);
		Spider s = dummy(h, 5, 1, 3);
		tap(h, p, Mk4DepthCharge.SUIT, Mk4DepthCharge.ID, Mk4DepthCharge.ENERGY, Mk4DepthCharge.COOLDOWN_TICKS);
		h.runAfterDelay(Mk4DepthCharge.HEAVE_TICKS + 3, () -> h.assertTrue(charges(h, p).size() == 1, "one barrel out"));
		h.runAfterDelay(Mk4DepthCharge.HEAVE_TICKS + Mk4DepthCharge.FUSE_TICKS + 5, () -> {
			took(h, s, Mk4DepthCharge.DAMAGE, "the land blast");
			h.assertTrue(charges(h, p).isEmpty(), "gone");
			h.assertTrue(p.getHealth() == p.getMaxHealth(), "never hurts its owner");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_depth_water", timeoutTicks = 60)
	public void depthChargeIsStrongerUnderWater(GameTestHelper h) {
		for (int x = 2; x <= 5; x++) {
			for (int y = 1; y <= 3; y++) {
				for (int z = 2; z <= 4; z++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
				}
			}
		}
		ServerPlayer p = tony(h, Mk4DepthCharge.SUIT);
		Spider s = dummy(h, 5, 1, 3);
		DepthChargeEntity e = DepthChargeEntity.drop(p, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))), Vec3.ZERO);
		h.assertTrue(e.explode(h.getLevel(), p) == 1, "one enemy caught");
		took(h, s, Mk4DepthCharge.WATER_DAMAGE, "the water blast");
		h.assertTrue(Mk4DepthCharge.damageAt(Mk4DepthCharge.WATER_RADIUS, true) == Mk4DepthCharge.WATER_DAMAGE / 2f, "half at the edge");
		h.assertBlockPresent(Blocks.WATER, new BlockPos(3, 1, 3));
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_depth_grief", timeoutTicks = 60)
	public void depthChargeRespectsMobGriefing(GameTestHelper h) {
		ServerPlayer p = tony(h, Mk4DepthCharge.SUIT);
		BlockPos dirt = new BlockPos(4, 1, 3);
		h.setBlock(dirt, Blocks.DIRT);
		Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3)));
		GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
		boolean was = rule.get();
		try {
			rule.set(false, h.getLevel().getServer());
			DepthChargeEntity.drop(p, at, Vec3.ZERO).explode(h.getLevel(), p);
			h.assertBlockPresent(Blocks.DIRT, dirt);
			rule.set(true, h.getLevel().getServer());
			DepthChargeEntity.drop(p, at, Vec3.ZERO).explode(h.getLevel(), p);
			h.assertBlockNotPresent(Blocks.DIRT, dirt);
		} finally {
			rule.set(was, h.getLevel().getServer());
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_trap", timeoutTicks = 120)
	public void shockTrapWaitsArmsAndGoesOff(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, Mk5ShockTrap.SUIT);
		tap(h, p, Mk5ShockTrap.SUIT, Mk5ShockTrap.ID, Mk5ShockTrap.ENERGY, Mk5ShockTrap.COOLDOWN_TICKS);
		h.assertTrue(ShockTrapEntity.owned(p).size() == 1, "one trap down");
		h.runAfterDelay(Mk5ShockTrap.ARM_TICKS + 10, () -> {
			h.assertTrue(ShockTrapEntity.owned(p).size() == 1 && ShockTrapEntity.owned(p).get(0).armed(), "armed, and nobody has set it off");
			Spider s = dummy(h, 3, 1, 3);
			h.runAfterDelay(5, () -> {
				took(h, s, Mk5ShockTrap.DAMAGE, "the shock (never doubled by Ambush)");
				h.assertTrue(ShockTrapEntity.owned(p).isEmpty(), "spent");
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_trap_cap")
	public void shockTrapCapAndWhoSeesIt(GameTestHelper h) {
		ServerPlayer p = tony(h, Mk5ShockTrap.SUIT);
		ServerPlayer mate = player(h, null, 1, 6);
		ServerPlayer stranger = player(h, null, 6, 6);
		Squad squad = squad(h, p, mate);
		try {
			ShockTrapEntity first = ShockTrapEntity.place(p, p.position());
			for (int i = 0; i < Mk5ShockTrap.MAX; i++) {
				ShockTrapEntity.place(p, p.position().add(i + 1, 0, 0));
			}
			List<ShockTrapEntity> out = ShockTrapEntity.owned(p);
			h.assertTrue(out.size() == Mk5ShockTrap.MAX, "at most " + Mk5ShockTrap.MAX + " out, got " + out.size());
			h.assertTrue(out.stream().allMatch(t -> t.broadcastToPlayer(p) && t.broadcastToPlayer(mate)), "its owner and their squad are sent it");
			h.assertTrue(out.stream().noneMatch(t -> t.broadcastToPlayer(stranger)), "nobody else is");
			h.assertTrue(first.isRemoved() || out.contains(first), "the count holds whichever was oldest");
		} finally {
			SquadManager.get(h.getLevel().getServer()).disband(squad);
			ShockTrapEntity.owned(p).forEach(ShockTrapEntity::discard);
			leave(h, p, mate, stranger);
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ squad mates, log-out

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_mate_charge", timeoutTicks = 100)
	public void ironChargeSparesSquadMates(GameTestHelper h) {
		sparesMate(h, Mk1IronCharge.SUIT, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_mate_spin", timeoutTicks = 100)
	public void goldenSpinSparesSquadMates(GameTestHelper h) {
		sparesMate(h, Mk2GoldenSpin.SUIT, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_mate_shock", timeoutTicks = 100)
	public void shockBurstSparesSquadMates(GameTestHelper h) {
		sparesMate(h, Mk3ShockBurst.SUIT, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_mate_depth", timeoutTicks = 120)
	public void depthChargeSparesSquadMates(GameTestHelper h) {
		sparesMate(h, Mk4DepthCharge.SUIT, 65);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_mate_trap", timeoutTicks = 100)
	public void shockTrapSparesSquadMates(GameTestHelper h) {
		sparesMate(h, Mk5ShockTrap.SUIT, 45);
	}

	/** A squad mate stands in the middle of it, an enemy right beside them: only the enemy is hurt. */
	private static void sparesMate(GameTestHelper h, String suit, int ticks) {
		floor(h);
		ServerPlayer p = tony(h, suit);
		ServerPlayer mate = player(h, null, 3, 3);
		Squad squad = squad(h, p, mate);
		Spider s = dummy(h, 4, 1, 3);
		h.assertTrue(IronManSneakC.tapForTests(p), "goes off");
		h.runAfterDelay(ticks, () -> {
			SquadManager.get(h.getLevel().getServer()).disband(squad);
			h.assertTrue(s.getHealth() < HP, "the enemy beside them was hit");
			h.assertTrue(mate.getHealth() == mate.getMaxHealth(), "the squad mate was not, at " + mate.getHealth());
			leave(h, p, mate);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sneakc_e1_logout", timeoutTicks = 100)
	public void loggingOutClearsEverything(GameTestHelper h) {
		ServerPlayer spinner = tony(h, Mk2GoldenSpin.SUIT);
		ServerPlayer bomber = player(h, Mk4DepthCharge.SUIT, 1, 5);
		ServerPlayer trapper = player(h, Mk5ShockTrap.SUIT, 1, 1);
		h.assertTrue(IronManSneakC.tapForTests(spinner) && EraOneSneakC.running(spinner), "spinning");
		DepthChargeEntity bomb = DepthChargeEntity.drop(bomber, bomber.position().add(1, 0, 0), Vec3.ZERO);
		h.assertTrue(IronManSneakC.tapForTests(trapper), "trap set");
		ShockTrapEntity trap = ShockTrapEntity.owned(trapper).get(0);
		leave(h, spinner, bomber, trapper);
		h.runAfterDelay(3, () -> {
			h.assertFalse(EraOneSneakC.running(spinner), "the spin is forgotten");
			h.assertTrue(bomb.isRemoved(), "the barrel is gone");
			h.assertTrue(trap.isRemoved(), "the trap is gone");
			h.succeed();
		});
	}
}
