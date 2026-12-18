package com.projecthero.mod.gametest;

import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurAbilityManager;
import com.projecthero.mod.arthur.ArthurConfig;
import com.projecthero.mod.arthur.ArthurDamage;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.arthur.ArthurMoves;
import com.projecthero.mod.arthur.ArthurSeals;
import com.projecthero.mod.arthur.data.ArthurAttachments;
import com.projecthero.mod.arthur.data.ArthurState;
import com.projecthero.mod.hero.guide.HeroPackGuide;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Arthur Pendragon: the grant and Excalibur (always exactly one, his alone), the Sword in the Stone, the resistances, the 13
 * Seals (open in a big fight one by one, close one by one after it, Excalibur needs 7), the damage scaling (step sizes), Strike Air
 * spending the wind, the counter, Instinct, Gigantic Beast Hunt, and the Guidebook chapter. Mock players are not ticked by the server,
 * so the tests call the power's pieces directly; mob hits are ratios (the world may be on Hard); mock players are discarded at the end.
 */
public class ArthurGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** v0.18.7: the full kit (Excalibur stage), as the older tests expect; {@link #caliburn} is the fresh grant. */
	private static ServerPlayer arthur(GameTestHelper helper, double x, double z) {
		ServerPlayer p = caliburn(helper, x, z);
		Arthur.setStage(p, ArthurState.EXCALIBUR);
		return p;
	}

	private static ServerPlayer caliburn(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(Arthur.grant(p), "the grant works");
		return p;
	}

	private static boolean holds(ServerPlayer p, net.minecraft.world.item.Item item) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (p.getInventory().getItem(i).is(item)) {
				return true;
			}
		}
		return false;
	}

	/** v0.18.7: the stone gives Caliburn and its limited kit; the 5th Seal breaks it into fragments. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void stoneGivesCaliburnAndTheFifthSealBreaksIt(GameTestHelper helper) {
		ServerPlayer p = caliburn(helper, 2, 2);
		helper.assertTrue(Arthur.stage(p) == ArthurState.CALIBURN, "the grant is the Caliburn stage");
		helper.assertTrue(holds(p, ArthurItems.CALIBURN) && !holds(p, ArthurItems.EXCALIBUR), "Caliburn, not Excalibur");
		helper.assertTrue(Arthur.excaliburCount(p) == 1, "exactly one sword");
		for (String locked : ArthurConfig.CALIBURN_LOCKED) {
			helper.assertFalse(ArthurAbilityManager.allowed(p, locked), locked + " is locked with Caliburn");
		}
		helper.assertTrue(ArthurAbilityManager.allowed(p, ArthurAbilityManager.LANCE), "Rhongomyniad works with Caliburn");
		// Caliburn's hits are 75% of Excalibur's (step size, no other bonus)
		helper.assertTrue(close(Arthur.bonus(p, null, 10f), 10f * ArthurConfig.CALIBURN_MULT), "Caliburn hits softer");
		// a big fight: seals I..IV keep it, V breaks it
		edit(p, s -> s.fightUntil = p.level().getGameTime() + 1000);
		for (int i = 1; i < ArthurConfig.CALIBURN_BREAK_SEALS; i++) {
			ArthurSeals.openSeal(p);
			helper.assertTrue(Arthur.stage(p) == ArthurState.CALIBURN, "still Caliburn at " + i + " seals");
		}
		ArthurSeals.openSeal(p);
		helper.assertTrue(Arthur.stage(p) == ArthurState.BROKEN, "the 5th Seal breaks Caliburn");
		helper.assertTrue(Arthur.excaliburCount(p) == 0, "no sword left");
		helper.assertTrue(holds(p, ArthurItems.CALIBURN_FRAGMENTS), "the fragments");
		helper.assertFalse(ArthurAbilityManager.allowed(p, ArthurAbilityManager.LANCE), "every move is locked while broken");
		Arthur.auditExcalibur(p);
		helper.assertTrue(Arthur.excaliburCount(p) == 0, "the audit gives no sword back while broken");
		// the stage saves and syncs
		helper.assertTrue(ArthurState.fromTag(Arthur.state(p).toTag()).swordStage == ArthurState.BROKEN, "the stage is saved");
		// lost fragments come back
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (ArthurItems.isFragments(p.getInventory().getItem(i))) {
				p.getInventory().setItem(i, ItemStack.EMPTY);
			}
		}
		Arthur.auditExcalibur(p);
		helper.assertTrue(holds(p, ArthurItems.CALIBURN_FRAGMENTS), "lost fragments come back");
		p.discard();
		helper.succeed();
	}

	/** v0.18.7: fragments in a 5x5 lake call the Lady of the Lake (Excalibur after the scene); a puddle does nothing. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fragmentsInALakeGiveExcalibur(GameTestHelper helper) {
		ServerPlayer p = caliburn(helper, 1, 1);
		Arthur.setStage(p, ArthurState.BROKEN);
		helper.assertTrue(holds(p, ArthurItems.CALIBURN_FRAGMENTS), "broken: the fragments");
		// a 1x2 puddle is not a lake, a 6x6 pool is
		helper.setBlock(new BlockPos(1, 1, 6), Blocks.WATER);
		helper.setBlock(new BlockPos(2, 1, 6), Blocks.WATER);
		helper.assertTrue(Arthur.lakeSurface(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 6))) == null, "a puddle is not a lake");
		for (int x = 1; x <= 6; x++) {
			for (int z = 1; z <= 6; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.WATER);
			}
		}
		BlockPos centre = helper.absolutePos(new BlockPos(3, 0, 3));
		helper.assertTrue(Arthur.lakeSurface(helper.getLevel(), centre) != null, "a 6x6 pool is a lake");
		net.minecraft.world.entity.item.ItemEntity thrown = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), centre.getX() + 0.5,
				centre.getY() + 0.5, centre.getZ() + 0.5, new ItemStack(ArthurItems.CALIBURN_FRAGMENTS));
		Arthur.ladyOfTheLake(p, thrown, centre);
		helper.assertTrue(Arthur.stage(p) == ArthurState.EXCALIBUR, "the Lady's gift: the Excalibur stage");
		helper.assertFalse(holds(p, ArthurItems.CALIBURN_FRAGMENTS), "the fragments are gone");
		helper.assertTrue(Arthur.excaliburCount(p) == 0, "the sword isn't handed over before the scene");
		helper.assertFalse(helper.getLevel().getEntitiesOfClass(ArthurItems.LadyHandEntity.class, new net.minecraft.world.phys.AABB(centre).inflate(4)).isEmpty(),
				"the hand rises");
		edit(p, s -> s.swordDueAt = p.level().getGameTime()); // mock players aren't ticked: the scene's end, then the tick hands it over
		Arthur.tick(p);
		helper.assertTrue(holds(p, ArthurItems.EXCALIBUR) && !holds(p, ArthurItems.CALIBURN), "Excalibur is his");
		helper.assertTrue(ArthurAbilityManager.allowed(p, ArthurAbilityManager.DRAGON), "the full kit");
		p.discard();
		helper.succeed();
	}

	/** v0.18.7: Avalon at the first Full Release; it turns one killing blow aside, then waits out its cooldown. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void avalonSavesOnceThenWaits(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		edit(p, s -> s.fightUntil = p.level().getGameTime() + 1000);
		for (int i = 0; i < ArthurConfig.SEALS; i++) {
			ArthurSeals.openSeal(p);
		}
		helper.assertTrue(Arthur.avalon(p), "the first Full Release gives Avalon");
		helper.assertTrue(Arthur.avalonReady(p), "ready");
		// a killing blow
		p.setHealth(2f);
		p.hurt(p.damageSources().generic(), 500f);
		helper.assertTrue(p.isAlive() && p.getHealth() > 0f, "Avalon turned the killing blow aside");
		helper.assertTrue(Arthur.untouchable(p), "untouchable");
		helper.assertFalse(Arthur.avalonReady(p), "now on its cooldown");
		helper.assertTrue(Arthur.state(p).avalonReadyAt - p.level().getGameTime() == ArthurConfig.AVALON_COOLDOWN, "10 minutes");
		float hp = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 5f);
		helper.assertTrue(close(p.getHealth(), hp), "no hit lands while untouchable");
		// the untouchable window ends: the next killing blow is a death
		edit(p, s -> s.untouchableUntil = 0L);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 500f);
		helper.assertTrue(p.isDeadOrDying(), "a second killing blow inside the cooldown kills");
		p.discard();
		helper.succeed();
	}

	private static void edit(ServerPlayer p, java.util.function.Consumer<ArthurState> change) {
		ArthurState n = Arthur.state(p).copy();
		change.accept(n);
		p.setAttached(ArthurAttachments.STATE, n);
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z, double maxHealth) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
		zb.setHealth((float) maxHealth);
		return zb;
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, at.position().add(0, at.getBbHeight() * 0.55, 0));
	}

	private static boolean near(float ratio) {
		return ratio > 0.8f && ratio < 1.2f;
	}

	private static boolean close(float a, float b) {
		return Math.abs(a - b) < 1.0e-3f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void grantGivesExcaliburAndHealth(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(Arthur.hasPower(p), "he is Arthur");
		helper.assertTrue(Math.abs(p.getMaxHealth() - 40f) < 0.01f, "40 health, got " + p.getMaxHealth());
		helper.assertTrue(Arthur.excaliburCount(p) == 1, "Excalibur is in his inventory");
		helper.assertTrue(Arthur.invisibleAir(p), "Invisible Air starts on");
		helper.assertFalse(Arthur.grant(p), "a second grant is refused");
		Arthur.revoke(p);
		helper.assertFalse(Arthur.hasPower(p), "revoked");
		helper.assertTrue(Arthur.excaliburCount(p) == 0, "revoking takes Excalibur back");
		p.discard();
		helper.succeed();
	}

	/** v0.18.7: the N uniform is on by default; the choice saves, survives revoke / re-grant and goes over the sync codec intact. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void uniformChoiceSavesAndSyncs(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(Arthur.uniformOn(p), "the uniform is on by default");
		helper.assertTrue(Arthur.setUniform(p, false), "switching it off changes the state");
		helper.assertFalse(Arthur.setUniform(p, false), "switching it off twice changes nothing");
		helper.assertFalse(Arthur.uniformOn(p), "off");
		helper.assertTrue(Arthur.inForm(p) && Arthur.excaliburCount(p) == 1 && Arthur.invisibleAir(p), "the form, Excalibur and the wind are untouched");
		// saved: the NBT round trip keeps it
		helper.assertTrue(ArthurState.fromTag(Arthur.state(p).toTag()).uniformOff, "saved in the tag");
		// synced: the attachment's network codec keeps it
		var codec = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(ArthurState.CODEC);
		net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
				helper.getLevel().registryAccess());
		codec.encode(buf, Arthur.state(p));
		ArthurState synced = codec.decode(buf);
		buf.release();
		helper.assertTrue(synced.uniformOff && synced.hasPower && synced.form, "the sync codec carries it");
		// a preference: revoking and re-granting keeps it
		Arthur.revoke(p);
		helper.assertFalse(Arthur.uniformOn(p), "kept through revoke");
		helper.assertTrue(Arthur.grant(p), "re-grant");
		helper.assertFalse(Arthur.uniformOn(p), "kept through re-grant");
		helper.assertTrue(Arthur.setUniform(p, true) && Arthur.uniformOn(p), "on again");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void excaliburAlwaysExactlyOne(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		p.getInventory().clearContent();
		Arthur.auditExcalibur(p);
		helper.assertTrue(Arthur.excaliburCount(p) == 1, "a lost Excalibur comes back");
		p.getInventory().add(new ItemStack(ArthurItems.EXCALIBUR));
		helper.assertTrue(Arthur.excaliburCount(p) == 2, "a second one got in");
		Arthur.auditExcalibur(p);
		helper.assertTrue(Arthur.excaliburCount(p) == 1, "never more than one");
		ServerPlayer other = mock(helper, 4, 4);
		other.getInventory().add(new ItemStack(ArthurItems.EXCALIBUR));
		Arthur.auditExcalibur(other);
		helper.assertTrue(Arthur.excaliburCount(other) == 0, "anyone else loses it");
		p.discard();
		other.discard();
		helper.succeed();
	}

	/** v0.18.7 (user): the Trial of the Stone -- three presses in the gold, each step rises the sword, and the third draws Caliburn. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void stoneTrialThreeHitsDrawCaliburn(GameTestHelper helper) {
		BlockPos rel = new BlockPos(3, 2, 3);
		helper.setBlock(rel.below(), Blocks.STONE);
		helper.setBlock(rel, ArthurItems.SWORD_IN_STONE.defaultBlockState());
		BlockPos abs = helper.absolutePos(rel);
		ServerPlayer p = mock(helper, 2, 2);
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.start(p, abs), "an empty hand grips the hilt");
		ServerPlayer q = mock(helper, 4, 4);
		helper.assertFalse(com.projecthero.mod.arthur.StoneTrial.start(q, abs), "the stone is busy while he tries");
		float lastWidth = 2f;
		for (int i = 0; i < com.projecthero.mod.arthur.StoneTrial.STEPS; i++) {
			var a = com.projecthero.mod.arthur.StoneTrial.attempt(p);
			helper.assertTrue(a != null && a.step == i, "step " + i);
			helper.assertTrue(a.width < lastWidth, "the gold narrows each step");
			lastWidth = a.width;
			helper.assertFalse(Arthur.hasPower(p), "no power before the last hit");
			com.projecthero.mod.arthur.StoneTrial.press(p, com.projecthero.mod.arthur.StoneTrial.aim(p, true));
			if (i < com.projecthero.mod.arthur.StoneTrial.STEPS - 1) {
				helper.assertTrue(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.RISE) == i + 1, "the sword rises a step");
			}
		}
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.attempt(p) == null, "the trial is over");
		helper.assertTrue(Arthur.hasPower(p), "three in a row make him Arthur");
		helper.assertTrue(Arthur.stage(p) == ArthurState.CALIBURN && holds(p, ArthurItems.CALIBURN), "the stone gives Caliburn");
		helper.assertTrue(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.PULLED), "the stone is left empty");
		p.discard();
		q.discard();
		helper.succeed();
	}

	/** v0.18.7: a miss -- the sword sinks back, nothing is granted, and he waits 10 s before he can grip it again. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void stoneTrialMissWaitsAndGrantsNothing(GameTestHelper helper) {
		BlockPos rel = new BlockPos(3, 2, 3);
		helper.setBlock(rel.below(), Blocks.STONE);
		helper.setBlock(rel, ArthurItems.SWORD_IN_STONE.defaultBlockState());
		BlockPos abs = helper.absolutePos(rel);
		ServerPlayer p = mock(helper, 2, 2);
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.start(p, abs), "he grips the hilt");
		com.projecthero.mod.arthur.StoneTrial.press(p, com.projecthero.mod.arthur.StoneTrial.aim(p, true));
		helper.assertTrue(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.RISE) == 1, "one step up");
		com.projecthero.mod.arthur.StoneTrial.press(p, com.projecthero.mod.arthur.StoneTrial.aim(p, false));
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.attempt(p) == null, "a miss ends the trial");
		helper.assertFalse(Arthur.hasPower(p), "a miss grants nothing");
		helper.assertTrue(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.RISE) == 0, "the sword sinks back");
		helper.assertFalse(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.PULLED), "the sword stays in the stone");
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.onCooldown(p), "he has to wait");
		helper.assertFalse(com.projecthero.mod.arthur.StoneTrial.start(p, abs), "no new try while waiting");
		ServerPlayer q = mock(helper, 4, 4);
		helper.assertTrue(com.projecthero.mod.arthur.StoneTrial.start(q, abs), "someone else may try straight away");
		helper.assertFalse(com.projecthero.mod.arthur.StoneTrial.onCooldown(q), "his wait is his own");
		p.discard();
		q.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void swordInTheStoneGrantsOnce(GameTestHelper helper) {
		BlockPos rel = new BlockPos(3, 2, 3);
		helper.setBlock(rel.below(), Blocks.STONE);
		helper.setBlock(rel, ArthurItems.SWORD_IN_STONE.defaultBlockState());
		BlockPos abs = helper.absolutePos(rel);
		ServerPlayer p = mock(helper, 2, 2);
		helper.assertTrue(ArthurItems.pull(p, abs), "the sword comes out");
		helper.assertTrue(Arthur.hasPower(p), "pulling makes him Arthur");
		helper.assertTrue(helper.getBlockState(rel).getValue(ArthurItems.SwordInStoneBlock.PULLED), "the stone is left empty");
		ServerPlayer q = mock(helper, 5, 5);
		helper.assertFalse(ArthurItems.pull(q, abs), "an empty stone gives nothing");
		helper.assertFalse(Arthur.hasPower(q), "the second player is not Arthur");
		p.discard();
		q.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void resistancesStepSizes(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		float plain = ArthurDamage.reduced(p.damageSources().generic(), 10f);
		float magic = ArthurDamage.reduced(p.damageSources().magic(), 10f);
		helper.assertTrue(close(plain, 10f * (1f - ArthurConfig.DAMAGE_RESIST)), "15% off a plain hit out of the form, got " + plain);
		float form = ArthurDamage.reduced(p.damageSources().generic(), 20f, true);
		helper.assertTrue(close(form, 4f), "v0.18.7: in the form a 20 hit is shrugged down to 4, got " + form);
		helper.assertTrue(close(magic, plain * (1f - ArthurConfig.MAGIC_RESIST)), "Magic Resistance halves magic on top, got " + magic);
		helper.assertTrue(ArthurDamage.magical(p.damageSources().magic()), "magic counts");
		helper.assertFalse(ArthurDamage.magical(p.damageSources().generic()), "a plain hit doesn't");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "arthur_seals_big_fight")
	public void sealsOpenInABigFight(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		helper.assertFalse(ArthurSeals.detect(p), "no big fight in an empty room");
		Zombie boss = zombie(helper, 5.5, 5.5, 300);
		helper.assertTrue(Arthur.isBoss(boss), "300 health is a boss");
		helper.assertTrue(ArthurSeals.detect(p), "a boss nearby is a big fight");
		helper.onEachTick(() -> ArthurSeals.tick(p));
		helper.runAtTickTime(15, () -> {
			helper.assertTrue(Arthur.inBigFight(p), "the fight started");
			helper.assertTrue(Arthur.seals(p) == 1, "Seal I opens as the fight begins, got " + Arthur.seals(p));
			int before = Arthur.seals(p);
			ArthurSeals.addResolve(p, ArthurConfig.SEAL_RESOLVE);
			helper.assertTrue(Arthur.seals(p) == before + 1, "40 Resolve opens exactly one more seal");
			ArthurSeals.addResolve(p, ArthurConfig.SEAL_RESOLVE * 0.5f);
			helper.assertTrue(Arthur.seals(p) == before + 1, "half a seal's Resolve opens nothing");
			ArthurSeals.addResolve(p, ArthurConfig.SEAL_RESOLVE * 100f);
			helper.assertTrue(Arthur.seals(p) == ArthurConfig.SEALS, "never more than 13");
			boss.discard();
			p.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sealsCloseOneByOneAfterTheFight(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		long now = p.level().getGameTime();
		edit(p, s -> {
			s.seals = 3;
			s.fightUntil = 0L;
			s.sealChangeAt = now - 100;
		});
		ArthurSeals.tick(p);
		helper.assertTrue(Arthur.seals(p) == 2, "one seal closes, got " + Arthur.seals(p));
		ArthurSeals.tick(p);
		helper.assertTrue(Arthur.seals(p) == 2, "not two in the same second");
		ArthurState s = Arthur.state(p);
		helper.assertTrue(s.resolve == 0f, "Resolve is lost outside a fight");
		ArthurSeals.addResolve(p, 1000f);
		helper.assertTrue(Arthur.seals(p) == 2, "Resolve can't open seals outside a fight");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void excaliburNeedsSevenSeals(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		Arthur.setSeals(p, ArthurConfig.EXCALIBUR_SEALS - 1);
		helper.assertFalse(ArthurAbilityManager.allowed(p, ArthurAbilityManager.EXCALIBUR), "6 seals: greyed");
		helper.assertFalse(ArthurMoves.use(p, ArthurAbilityManager.EXCALIBUR), "6 seals: refused");
		helper.assertFalse(Arthur.excaliburCharging(p), "nothing charging");
		helper.assertTrue(Arthur.cooldownRemaining(p, ArthurAbilityManager.EXCALIBUR) == 0, "a refusal costs no cooldown");
		Arthur.setSeals(p, ArthurConfig.EXCALIBUR_SEALS);
		helper.assertTrue(ArthurMoves.use(p, ArthurAbilityManager.EXCALIBUR), "7 seals: released");
		helper.assertTrue(Arthur.excaliburCharging(p), "the sword is raised");
		helper.assertTrue(Arthur.mana(p) <= ArthurConfig.MANA_MAX - ArthurConfig.EXCALIBUR_COST + 0.01f, "it cost 60 mana");
		helper.assertFalse(ArthurMoves.use(p, ArthurAbilityManager.SLASH), "nothing else while it charges");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void beamsScaleWithSeals(GameTestHelper helper) {
		float step = ArthurMoves.excaliburDamage(8) - ArthurMoves.excaliburDamage(7);
		helper.assertTrue(close(step, ArthurConfig.EXCALIBUR_DAMAGE_PER_SEAL), "each seal adds 1.5 to Excalibur, got " + step);
		helper.assertTrue(ArthurMoves.excaliburDamage(13) > ArthurMoves.excaliburDamage(12) + ArthurConfig.EXCALIBUR_DAMAGE_PER_SEAL,
				"the Full Release jumps");
		helper.assertTrue(ArthurMoves.excaliburRange(13) > ArthurMoves.excaliburRange(12), "the Full Release reaches further");
		float lstep = ArthurMoves.lanceDamage(5) - ArthurMoves.lanceDamage(4);
		helper.assertTrue(close(lstep, ArthurConfig.LANCE_DAMAGE_PER_SEAL), "each seal adds 0.8 to Rhongomyniad, got " + lstep);
		float dstep = ArthurMoves.dragonDamage(1) - ArthurMoves.dragonDamage(0);
		helper.assertTrue(close(dstep, ArthurConfig.DRAGON_DAMAGE_PER_SEAL), "each seal adds 3 to the Red Dragon, got " + dstep);
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(ArthurMoves.lanceRange(p) == ArthurConfig.LANCE_RANGE_SEALED, "Rhongomyniad is short outside a big fight");
		Arthur.setSeals(p, 1);
		helper.assertTrue(ArthurMoves.lanceRange(p) == ArthurConfig.LANCE_RANGE, "and long in one");
		helper.assertTrue(Math.abs(ArthurMoves.thrustStep() - ArthurConfig.THRUST_DISTANCE / ArthurConfig.THRUST_TICKS) < 1.0e-6,
				"the thrust steps 8/6 blocks a tick");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void giganticBeastHuntAndBonuses(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		Zombie big = zombie(helper, 5.5, 5.5, 300);
		Zombie small = zombie(helper, 6.5, 2.5, 20);
		helper.assertTrue(close(Arthur.bonus(p, big, 10f), 10f * ArthurConfig.GIANT_BONUS), "+35% to a big target");
		helper.assertTrue(close(Arthur.bonus(p, small, 10f), 10f), "nothing extra on a small one");
		edit(p, s -> s.burstUntil = p.level().getGameTime() + 100);
		helper.assertTrue(close(Arthur.bonus(p, small, 10f), 10f * ArthurConfig.BURST_MULT), "Mana Burst adds 30%");
		big.discard();
		small.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void slashHitsInFrontWithAirBonus(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		Zombie z = zombie(helper, 1.5, 4.0, 60);
		look(p, z);
		float before = z.getHealth();
		int hits = ArthurMoves.slashHit(p, 1);
		helper.assertTrue(hits == 1, "the slash hits the zombie in front");
		float expected = ArthurConfig.SLASH_DAMAGE_1 + ArthurConfig.AIR_DAMAGE;
		helper.assertTrue(near((before - z.getHealth()) / expected), "8 + 2 with Invisible Air, took " + (before - z.getHealth()));
		z.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void strikeAirSpendsTheWind(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(Arthur.invisibleAir(p), "the wind is up");
		ArthurMoves.strikeAirBlast(p);
		helper.assertFalse(Arthur.invisibleAir(p), "Strike Air released it");
		helper.assertTrue(Arthur.airReleased(p), "and it can't come back yet");
		helper.assertFalse(Arthur.toggleAir(p), "V is refused while the wind is spent");
		helper.assertFalse(ArthurAbilityManager.allowed(p, ArthurAbilityManager.AIR), "the HUD greys it");
		edit(p, s -> s.airReleasedUntil = 0L);
		helper.assertTrue(Arthur.toggleAir(p), "it comes back afterwards");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void counterCancelsAHitAndRipostes(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		Zombie z = zombie(helper, 1.5, 3.0, 60);
		helper.assertTrue(ArthurMoves.use(p, ArthurAbilityManager.COUNTER), "the stance");
		helper.assertTrue(Arthur.countering(p), "in the stance");
		float mine = p.getHealth();
		float theirs = z.getHealth();
		p.hurt(p.damageSources().mobAttack(z), 6f);
		helper.assertTrue(p.getHealth() == mine, "the hit is cancelled");
		helper.assertTrue(z.getHealth() < theirs, "the attacker took the riposte");
		helper.assertFalse(Arthur.countering(p), "one hit per stance");
		z.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void instinctSidestepsOnceThenCoolsDown(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(ArthurDamage.instinctDodge(p), "the first projectile is sidestepped");
		helper.assertFalse(ArthurDamage.instinctDodge(p), "not the next one");
		helper.assertTrue(ArthurDamage.onCourse(new Vec3(0, 0, 0), new Vec3(0, 0, 1), new Vec3(0.5, 0, 6), 1.0), "on course");
		helper.assertFalse(ArthurDamage.onCourse(new Vec3(0, 0, 0), new Vec3(0, 0, 1), new Vec3(3, 0, 6), 1.0), "wide of him");
		helper.assertFalse(ArthurDamage.onCourse(new Vec3(0, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 0, 6), 1.0), "going away");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void guidebookHasHisChapter(GameTestHelper helper) {
		var ch = HeroPackGuide.arthurChapter();
		helper.assertTrue(ch != null && !ch.lines().isEmpty(), "Arthur's chapter has content");
		helper.assertTrue(HeroPackGuide.ARTHUR_CONTROLS.length == 14, "14 moves listed (v0.18.5: left / right click, Wind Blade, Giant-Slayer)");
		helper.assertTrue(ArthurSeals.KNIGHTS.length == ArthurConfig.SEALS, "a knight per seal");
		for (String[] row : HeroPackGuide.ARTHUR_CONTROLS) {
			helper.assertFalse(row[0].contains("H") || row[0].contains("N"), "no H/N moves: " + row[0]);
		}
		helper.succeed();
	}

	/** v0.18.5: drawing the sword transforms him; H is refused mid-change; out of the form the moves do nothing; back in, they work. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void formToggleGatesTheMoves(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(Arthur.inForm(p), "the grant transforms him");
		helper.assertTrue(Arthur.formChange(p, 0f) < 1f, "the transform is playing");
		helper.assertFalse(Arthur.toggleForm(p), "H is refused while the change plays");
		long settled = p.level().getGameTime() - ArthurConfig.FORM_TICKS - 1;
		edit(p, s -> s.formChangeAt = settled);
		helper.assertTrue(Arthur.formChange(p, 0f) >= 1f, "the change has finished");
		helper.assertTrue(Arthur.toggleForm(p), "H changes him back");
		helper.assertFalse(Arthur.inForm(p), "out of the form");
		Arthur.setMana(p, ArthurConfig.MANA_MAX);
		ArthurAbilityManager.handle(p, com.projecthero.mod.hero.AbilitySlot.SLOT_4, true);
		helper.assertTrue(close(Arthur.mana(p), ArthurConfig.MANA_MAX) && !Arthur.lanceCharging(p), "no moves out of the form");
		edit(p, s -> {
			s.form = true;
			s.formChangeAt = settled;
		});
		ArthurAbilityManager.handle(p, com.projecthero.mod.hero.AbilitySlot.SLOT_4, true);
		helper.assertTrue(Arthur.lanceCharging(p), "in the form Rhongomyniad charges");
		p.discard();
		helper.succeed();
	}
	/** v0.18.5: the left-click combo runs 1-2-3-4 then starts over; the 4th hit is the 15-damage thrust. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void comboRunsFourHitsThenRestarts(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		Zombie z = zombie(helper, 1.5, 4.0, 80);
		look(p, z);
		for (int step = 1; step <= 4; step++) {
			edit(p, s -> s.abilityReadyAt.clear());
			helper.assertTrue(ArthurMoves.use(p, ArthurAbilityManager.SLASH), "hit " + step);
			int expected = step == 4 ? 0 : step;
			helper.assertTrue(Arthur.state(p).comboStep == expected, "combo step after hit " + step + ": " + Arthur.state(p).comboStep);
		}
		helper.assertTrue(Arthur.cooldownRemaining(p, ArthurAbilityManager.SLASH) == ArthurConfig.SLASH_FINISHER_COOLDOWN, "the finisher's recovery");
		Zombie z2 = zombie(helper, 1.5, 4.5, 80);
		look(p, z2);
		float before = z2.getHealth();
		ArthurMoves.slashHit(p, 4);
		float took = before - z2.getHealth();
		helper.assertTrue(near(took / (ArthurConfig.SLASH_DAMAGE_4 + ArthurConfig.AIR_DAMAGE)), "the thrust: 15 + 2, took " + took);
		z.discard();
		z2.discard();
		p.discard();
		helper.succeed();
	}

	/** v0.18.5 Shift+R: two Wind Blade charges, then none until one comes back. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void windBladeUsesCharges(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertTrue(Arthur.windCharges(p) == ArthurConfig.WIND_BLADE_CHARGES, "starts full");
		helper.assertTrue(ArthurMoves.use(p, ArthurAbilityManager.WIND_BLADE), "first");
		edit(p, s -> s.abilityReadyAt.clear());
		helper.assertTrue(ArthurMoves.use(p, ArthurAbilityManager.WIND_BLADE), "second");
		edit(p, s -> s.abilityReadyAt.clear());
		helper.assertTrue(Arthur.windCharges(p) == 0, "both spent");
		helper.assertFalse(ArthurAbilityManager.allowed(p, ArthurAbilityManager.WIND_BLADE), "the HUD greys it");
		helper.assertFalse(ArthurMoves.use(p, ArthurAbilityManager.WIND_BLADE), "no third");
		helper.assertTrue(Arthur.state(p).windChargeAt > 0L, "one is coming back");
		edit(p, s -> s.seals = ArthurConfig.SEALS_GALE);
		helper.assertTrue(Arthur.windChargesMax(p) == ArthurConfig.WIND_BLADE_CHARGES_GALE, "Gale: 3 charges");
		p.discard();
		helper.succeed();
	}

	/** v0.18.5 Shift+G: the cleave does about double to a giant and strips its Resistance and Absorption. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void giantSlayerStripsAndHitsGiantsHarder(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 1.5, 1.5);
		Zombie small = zombie(helper, 1.5, 3.5, 80);
		look(p, small);
		float before = small.getHealth();
		helper.assertTrue(ArthurMoves.giantCleave(p) >= 1, "the cleave hits");
		float smallTook = before - small.getHealth();
		small.discard();
		Zombie big = zombie(helper, 1.5, 3.5, 200);
		big.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 1));
		big.setAbsorptionAmount(10f);
		look(p, big);
		before = big.getHealth();
		ArthurMoves.giantCleave(p);
		float bigTook = before - big.getHealth();
		helper.assertFalse(big.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Resistance stripped");
		helper.assertTrue(big.getAbsorptionAmount() == 0f, "Absorption stripped");
		helper.assertTrue(smallTook > 0f && bigTook / smallTook > 1.6f, "about double to a giant: " + smallTook + " vs " + bigTook);
		big.discard();
		p.discard();
		helper.succeed();
	}

	/** v0.18.5 right click: the held guard breaks at 30 and can't rise for 3 s; seal milestones fall at 3 / 5 / 7 / 10 / 13. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void guardBreaksAndMilestonesStep(GameTestHelper helper) {
		ServerPlayer p = arthur(helper, 2, 2);
		helper.assertFalse(ArthurMoves.guardHit(p, 20f), "20 holds");
		helper.assertTrue(ArthurMoves.guardHit(p, 12f), "32 breaks it");
		helper.assertTrue(Arthur.guardBroken(p), "broken");
		helper.assertTrue(ArthurMoves.milestoneAt(2) == 0 && ArthurMoves.milestoneAt(3) == 3 && ArthurMoves.milestoneAt(6) == 5
				&& ArthurMoves.milestoneAt(9) == 7 && ArthurMoves.milestoneAt(12) == 10 && ArthurMoves.milestoneAt(13) == 13, "milestones");
		p.discard();
		helper.succeed();
	}
}
