package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraTwoSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk6FlareBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk7MagneticCrush;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk8AsteroidThrow;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk9LavaGeyser;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 the Sneak + tap C moves of the Mk VI to IX: what each does and to whom, its damage, cooldown and energy, that squad mates
 * are left alone, that a log-out ends it, and that the names fit. The moves are stepped by hand ({@code tickForTests}).
 */
public class IronManEraTwoSneakCGameTests implements FabricGameTest {
	private static final String MK6 = EraTwoMk6Moves.SUIT, MK7 = Mk7MagneticCrush.SUIT, MK8 = EraTwoMk8Moves.SUIT, MK9 = EraTwoMk9Moves.SUIT;
	private static final String[] SUITS = { MK6, MK7, MK8, MK9 };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	/** Under 300 health it isn't a boss for these moves. */
	private static final float MOB = 200f, BOSS = 400f;
	/** Longer than any of the moves. */
	private static final int ALL = 80;
	private static JsonObject lang;

	// ------------------------------------------------------------------ helpers

	private static ServerPlayer player(GameTestHelper h, double x, double z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		BlockPos at = h.absolutePos(new BlockPos(0, 2, 0));
		p.teleportTo(at.getX() + x, at.getY(), at.getZ() + z);
		p.setYRot(0f); // facing +Z
		p.setXRot(0f);
		p.setYHeadRot(0f);
		p.setDeltaMovement(Vec3.ZERO);
		return p;
	}

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = player(h, 3.5, 1.5);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManSuits.byId(suit).energyCapacity());
		return p;
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz, float hp) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		m.setHealth(hp);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(LivingEntity e) {
		return e.getMaxHealth() - e.getHealth();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.05f;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = IronManEraTwoSneakCGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
				lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("cannot read en_us.json", e);
			}
		}
		if (!lang.has(key)) {
			throw new IllegalStateException("missing lang key " + key);
		}
		return lang.get(key).getAsString();
	}

	/** One press: it runs, starts its cooldown, takes its energy, and a second press does nothing until it is ready again. */
	private static void press(GameTestHelper h, ServerPlayer p, String suit, String id, float energy) {
		IronManComicKit.Move m = IronManSneakC.move(suit);
		h.assertTrue(m != null && id.equals(m.id()), suit + "'s Sneak+C is " + id);
		float before = IronManEnergy.energy(p, suit);
		h.assertTrue(IronManSneakC.tapForTests(p) && EraTwoSneakC.running(p), id + " goes off");
		h.assertTrue(near(IronManEnergy.energy(p, suit), before - energy), id + " costs " + energy + " energy, was " + (before - IronManEnergy.energy(p, suit)));
		h.assertFalse(TonyStark.abilityReady(p, suit, m.cooldownKey()), id + " is on cooldown");
		float after = IronManEnergy.energy(p, suit);
		h.assertFalse(IronManSneakC.tapForTests(p), id + " can't be used again on cooldown");
		h.assertTrue(near(IronManEnergy.energy(p, suit), after), "a refused press is free");
	}

	private static void refusedForFree(GameTestHelper h, ServerPlayer p, String suit, String why) {
		float before = IronManEnergy.energy(p, suit);
		IronManSneakC.tapForTests(p);
		h.assertFalse(EraTwoSneakC.running(p), why + ": nothing starts");
		h.assertTrue(near(IronManEnergy.energy(p, suit), before), why + ": nothing is paid");
		h.assertTrue(TonyStark.abilityReady(p, suit, IronManSneakC.move(suit).cooldownKey()), why + ": no cooldown");
	}

	// ------------------------------------------------------------------ the numbers

	/** Above the suit's own G and Shift+G, and the suits in order: Mk VIII, VI, IX, VII. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void eachSitsAboveItsSuitsGMoves(GameTestHelper h) {
		for (String suit : SUITS) {
			IronManComicKit.Move m = IronManSneakC.move(suit);
			h.assertTrue(m != null, suit + " has a Sneak+C move");
			h.assertTrue(m.damage() > IronManComicKit.kit(suit).key(2).tap().damage() && m.damage() > IronManComicKit.kit(suit).key(2).shift().damage(),
					m.id() + " hits harder than G and Shift+G");
			h.assertTrue(m.cooldownTicks() > 0, m.id() + " has a cooldown");
		}
		h.assertTrue(Mk8AsteroidThrow.DAMAGE < Mk6FlareBurst.DAMAGE && Mk6FlareBurst.DAMAGE < Mk9LavaGeyser.DAMAGE
				&& Mk9LavaGeyser.DAMAGE < Mk7MagneticCrush.DAMAGE, "Mk VIII < VI < IX < VII");
		h.succeed();
	}

	// ------------------------------------------------------------------ Mk VI

	@GameTest(template = EMPTY_STRUCTURE)
	public void flareBurstBurnsWhoIsClose(GameTestHelper h) {
		ServerPlayer p = tony(h, MK6);
		LivingEntity ahead = husk(h, p, 0, 3, MOB), behind = husk(h, p, 1, -1, MOB);
		press(h, p, MK6, Mk6FlareBurst.ID, Mk6FlareBurst.ENERGY);
		EraTwoSneakC.tickForTests(p, Mk6FlareBurst.POP_TICK - 1);
		h.assertTrue(lost(ahead) == 0, "nothing before the pop");
		EraTwoSneakC.tickForTests(p, 1);
		h.assertTrue(near(lost(ahead), Mk6FlareBurst.DAMAGE) && near(lost(behind), Mk6FlareBurst.DAMAGE), "both take it, got " + lost(ahead) + " / " + lost(behind));
		h.assertTrue(ahead.getRemainingFireTicks() > 0, "and burn");
		EraTwoSneakC.tickForTests(p, ALL);
		h.assertFalse(EraTwoSneakC.running(p), "it ends");
		h.assertTrue(near(lost(ahead), Mk6FlareBurst.DAMAGE), "one hit each");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void flareBurstThrowsShotsOff(GameTestHelper h) {
		ServerPlayer p = tony(h, MK6);
		LivingEntity shooter = husk(h, p, 0, 6, MOB);
		press(h, p, MK6, Mk6FlareBurst.ID, Mk6FlareBurst.ENERGY);
		EraTwoSneakC.tickForTests(p, Mk6FlareBurst.POP_TICK);
		Arrow theirs = new Arrow(EntityType.ARROW, h.getLevel()), mine = new Arrow(EntityType.ARROW, h.getLevel());
		theirs.setOwner(shooter);
		mine.setOwner(p);
		Vec3 at = p.position().add(0, 1, 5);
		for (Arrow a : new Arrow[] { theirs, mine }) {
			a.setPos(at.x, at.y, at.z);
			a.setDeltaMovement(0, 0, -1.5);
			h.getLevel().addFreshEntity(a);
		}
		ShulkerBullet bullet = new ShulkerBullet(h.getLevel(), shooter, p, Direction.Axis.Y);
		bullet.setPos(at.x + 0.5, at.y + 0.5, at.z);
		h.getLevel().addFreshEntity(bullet);
		EraTwoSneakC.tickForTests(p, 1);
		Vec3 v = theirs.getDeltaMovement().normalize(), to = p.position().add(0, 1, 0).subtract(theirs.position());
		h.assertTrue(to.cross(v).length() > 1.5, "their arrow now passes wide of the wearer");
		h.assertTrue(near((float) mine.getDeltaMovement().z, -1.5f), "the wearer's own arrow flies on");
		EraTwoSneakC.tickForTests(p, 30);
		h.assertTrue(bullet.isRemoved(), "the homing bullet goes for a flare and blows up there");
		h.assertTrue(p.getHealth() == p.getMaxHealth(), "nothing reached the wearer");
		theirs.discard();
		mine.discard();
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Mk VII

	@GameTest(template = EMPTY_STRUCTURE)
	public void magneticCrushClumpsAndSmashes(GameTestHelper h) {
		ServerPlayer p = tony(h, MK7);
		LivingEntity left = husk(h, p, -1.6, 3.5, MOB), right = husk(h, p, 1.6, 3.5, MOB), behind = husk(h, p, 0, -1, MOB);
		press(h, p, MK7, Mk7MagneticCrush.ID, Mk7MagneticCrush.ENERGY);
		EraTwoSneakC.tickForTests(p, 1);
		h.assertTrue(left.getDeltaMovement().x > 0 && right.getDeltaMovement().x < 0, "the two in front are pulled together");
		h.assertTrue(lost(left) == 0, "the pull itself doesn't hurt");
		EraTwoSneakC.tickForTests(p, ALL);
		h.assertTrue(near(lost(left), Mk7MagneticCrush.DAMAGE) && near(lost(right), Mk7MagneticCrush.DAMAGE), "crushed: " + lost(left) + " / " + lost(right));
		h.assertTrue(lost(behind) == 0, "whoever is behind is left alone");
		h.assertFalse(EraTwoSneakC.running(p), "it ends");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void magneticCrushOnlySlowsABoss(GameTestHelper h) {
		ServerPlayer p = tony(h, MK7);
		refusedForFree(h, p, MK7, "nobody in front");
		LivingEntity boss = husk(h, p, 1.5, 3, BOSS);
		press(h, p, MK7, Mk7MagneticCrush.ID, Mk7MagneticCrush.ENERGY);
		EraTwoSneakC.tickForTests(p, 2);
		h.assertTrue(boss.getDeltaMovement().horizontalDistance() < 0.01, "a boss isn't dragged");
		h.assertTrue(boss.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "it is slowed");
		EraTwoSneakC.tickForTests(p, ALL);
		h.assertTrue(near(lost(boss), Mk7MagneticCrush.DAMAGE), "and hurt: " + lost(boss));
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Mk VIII

	/** Its own batch: it switches mobGriefing off for the moment of the press. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "iron_man_sneak_c_griefing")
	public void asteroidThrowHitsAndLeavesNoHole(GameTestHelper h) {
		ServerPlayer p = tony(h, MK8);
		LivingEntity struck = husk(h, p, 0, 4.5, MOB), beside = husk(h, p, 2.2, 4.5, MOB);
		GameRules.BooleanValue griefing = h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
		boolean was = griefing.get();
		griefing.set(false, h.getLevel().getServer());
		try {
			press(h, p, MK8, Mk8AsteroidThrow.ID, Mk8AsteroidThrow.ENERGY);
		} finally {
			griefing.set(was, h.getLevel().getServer());
		}
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
			}
		}
		EraTwoSneakC.tickForTests(p, Mk8AsteroidThrow.HURL_TICK - 1);
		h.assertTrue(lost(struck) == 0, "nothing until it is thrown");
		EraTwoSneakC.tickForTests(p, ALL);
		h.assertTrue(near(lost(struck), Mk8AsteroidThrow.DAMAGE), "the one it hits: " + lost(struck));
		h.assertTrue(near(lost(beside), Mk8AsteroidThrow.SPLASH_DAMAGE), "the one beside: " + lost(beside));
		h.assertTrue(struck.getDeltaMovement().z > 0.5, "thrown back");
		h.assertFalse(EraTwoSneakC.running(p), "it ends");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Mk IX

	@GameTest(template = EMPTY_STRUCTURE)
	public void lavaGeyserLaunchesBurnsAndLeavesNoLava(GameTestHelper h) {
		ServerPlayer p = tony(h, MK9);
		EraTwoMk9Moves.resetForTests(p);
		LivingEntity target = husk(h, p, 0, 4, MOB), apart = husk(h, p, -3, 0, MOB);
		press(h, p, MK9, Mk9LavaGeyser.ID, Mk9LavaGeyser.ENERGY);
		h.assertTrue(near(EraTwoMk9Moves.heat(p), Mk9LavaGeyser.HEAT), "it adds Heat: " + EraTwoMk9Moves.heat(p));
		EraTwoSneakC.tickForTests(p, Mk9LavaGeyser.ERUPT_TICK - 1);
		h.assertTrue(lost(target) == 0, "the crack only warns");
		EraTwoSneakC.tickForTests(p, 1);
		h.assertTrue(near(lost(target), Mk9LavaGeyser.DAMAGE), "it erupts: " + lost(target));
		h.assertTrue(target.getRemainingFireTicks() > 0 && target.getDeltaMovement().y > 0.8, "burning and launched");
		h.assertTrue(lost(apart) == 0, "off the crack is safe");
		h.assertFalse(EraTwoSneakC.running(p), "it ends");
		for (BlockPos b : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 6, 7))) {
			h.assertFalse(h.getBlockState(b).is(Blocks.LAVA), "no lava is left behind");
		}
		EraTwoMk9Moves.resetForTests(p);
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ squad mates, log-out

	/** A squad mate right beside the target is not hurt, set alight or moved by any of them; the target is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void squadMatesAreSafe(GameTestHelper h) {
		ServerPlayer mate = player(h, 4.6, 4.5);
		for (String suit : SUITS) {
			ServerPlayer p = tony(h, suit);
			SquadManager squads = SquadManager.get(h.getLevel().getServer());
			Squad squad = squads.create("sc" + p.getUUID().toString().substring(0, 8), p.getUUID());
			squads.addMember(squad, mate.getUUID());
			LivingEntity target = husk(h, p, 0, 3, MOB);
			try {
				h.assertFalse(HeroTargets.canHarm(p, mate), "the squad rule covers them");
				float health = mate.getHealth();
				mate.setDeltaMovement(Vec3.ZERO);
				IronManSneakC.tapForTests(p);
				EraTwoSneakC.tickForTests(p, ALL);
				h.assertTrue(lost(target) > 0, suit + " hurts the target");
				h.assertTrue(mate.getHealth() == health && mate.getRemainingFireTicks() <= 0, suit + " doesn't hurt a squad mate");
				h.assertTrue(mate.getDeltaMovement().horizontalDistance() < 0.01, suit + " doesn't move a squad mate");
			} finally {
				squads.disband(squad);
				target.discard();
				leave(h, p);
			}
		}
		leave(h, mate);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void loggingOutOrUndressingEndsIt(GameTestHelper h) {
		ServerPlayer out = tony(h, MK9);
		LivingEntity target = husk(h, out, 0, 3, MOB);
		IronManSneakC.tapForTests(out);
		h.assertTrue(EraTwoSneakC.running(out), "started");
		leave(h, out);
		ServerPlayer bare = tony(h, MK6);
		IronManSneakC.tapForTests(bare);
		bare.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		EraTwoSneakC.tickForTests(bare, 1);
		h.assertFalse(EraTwoSneakC.running(bare), "taking the suit off ends it");
		leave(h, bare);
		h.runAfterDelay(Mk9LavaGeyser.ERUPT_TICK + 5, () -> {
			h.assertFalse(EraTwoSneakC.running(out), "logging out ends it");
			h.assertTrue(lost(target) == 0, "nothing erupts for someone who left");
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ text

	@GameTest(template = EMPTY_STRUCTURE)
	public void theNamesAndMessagesFit(GameTestHelper h) {
		int widest = 0;
		for (String suit : SUITS) {
			for (IronManComicKit.Key key : IronManComicKit.kit(suit).keys()) {
				for (IronManComicKit.Move m : new IronManComicKit.Move[] { key.tap(), key.shift() }) {
					if (m != null) {
						widest = Math.max(widest, IronManUiLayout.approxWidth(t(m.nameKey())));
					}
				}
			}
		}
		for (String suit : SUITS) {
			IronManComicKit.Move m = IronManSneakC.move(suit);
			h.assertTrue(IronManUiLayout.approxWidth(t(m.nameKey())) <= widest, m.id() + " is no wider than the kit's own names");
			t(m.descKey());
		}
		for (String k : new String[] { "nothing_to_pull", "no_ground", "no_ground_there" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t("message.projecthero.ironman.sneak_c." + k)) <= IronManUiLayout.MIN_W - 40, k + " fits the action bar at 320");
		}
		h.succeed();
	}
}
