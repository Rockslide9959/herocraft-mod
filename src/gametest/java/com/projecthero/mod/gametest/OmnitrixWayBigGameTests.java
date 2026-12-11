package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.alien.AlienHitBody;
import com.projecthero.mod.omnitrix.alien.AlienKit;
import com.projecthero.mod.omnitrix.alien.Aliens;
import com.projecthero.mod.omnitrix.alien.waybig.WayBigKit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.2 Way Big (user: "add waybig too please ... Make him 100 blocks tall please. Does not get slowed down by water or lava and can
 * walk safely through both ... create an item that lets the user unlock this alien"): unlocked only by the item, his giant body (eyes
 * 90 blocks up, a small hitbox, fluids ignored, the To'kustar immunities, the head fin), Size Shift, and his moves reaching the ground
 * from the sky.
 */
public class OmnitrixWayBigGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
				// the test's barrier ceiling would stop his look from 90 blocks up: open the sky over the floor
				for (int y = 2; y <= 24; y++) {
					BlockPos at = helper.absolutePos(new BlockPos(x, y, z));
					if (helper.getLevel().getBlockState(at).is(Blocks.BARRIER)) {
						helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}
	}

	private static ServerPlayer wayBig(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2, 1.5);
		helper.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		Aliens.discover(p, WayBigKit.ID, true); // the To'kustar Shard (its own test below)
		helper.assertTrue(Omnitrix.select(p, WayBigKit.ID), "Way Big is on the prototype's dial once unlocked");
		helper.assertTrue(Omnitrix.transform(p), "transformed into Way Big");
		p.refreshDimensions();
		helper.onEachTick(() -> {
			p.tickCount++;
			Omnitrix.tick(p);
		});
		return p;
	}

	/** Puts {@code p} at x y z facing -z (back at Way Big, who faces +z). A living thing looks where its HEAD points, so set that too. */
	private static void facingBack(ServerPlayer p, double x, double y, double z) {
		p.moveTo(x, y, z, 180f, 0f);
		p.setYRot(180f);
		p.yRotO = 180f;
		p.setYHeadRot(180f); // a living thing looks where its head points
		p.yHeadRotO = 180f;
		p.setXRot(0f);
		p.xRotO = 0f;
	}

	private static void tap(ServerPlayer p, AbilitySlot slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot.number(), true);
		AbilityRouter.handleInput(p, slot.number(), false);
		p.setShiftKeyDown(false);
	}

	private static Zombie zombie(GameTestHelper helper, double x, double y, double z) {
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
		Zombie m = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 180f, 0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
		m.setHealth(400);
		helper.getLevel().addFreshEntity(m);
		return m;
	}

	/**
	 * v0.17.2 (user: "save the data to the player and not the omnitrix so if the player takes off the omnitrix and puts it back on
	 * they still have all these aliens unlocked please"): the unlocks and the mistransform count outlive the watch.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void unlockedAliensStayWithThePlayerWhenTheWatchComesOff(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2, 1.5);
		helper.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		Aliens.discover(p, WayBigKit.ID, true);
		Aliens.discover(p, Aliens.CANNONBOLT.id(), true);
		Omnitrix.setMistransforms(p, 7);
		Omnitrix.revoke(p);
		helper.assertFalse(Omnitrix.hasPower(p), "the watch is off");
		helper.assertTrue(Omnitrix.mistransforms(p) == 0, "no watch, no count shown");
		helper.assertTrue(Omnitrix.grant(p, true), "the Recalibrated Omnitrix goes on");
		Omnitrix.revoke(p);
		helper.assertTrue(Omnitrix.grant(p), "the prototype goes back on");
		helper.assertTrue(Aliens.found(p, WayBigKit.ID) && Aliens.found(p, Aliens.CANNONBOLT.id()), "both unlocks kept");
		helper.assertTrue(Aliens.playable(p).contains(Aliens.WAY_BIG) && Aliens.playable(p).contains(Aliens.CANNONBOLT), "still on the dial");
		helper.assertTrue(Omnitrix.mistransforms(p) == 7, "the mistransform count kept: " + Omnitrix.mistransforms(p));
		helper.succeed();
	}

	/**
	 * v0.17.7 (player report: "when I take off the Omnitrix, I lose all the DNA I've collected as well as Master Control"):
	 * Master Control, the transformations the watch learnt his DNA from and the code digits he found all outlive the watch.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void masterControlAndLearntDnaStayWhenTheWatchComesOff(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2, 1.5);
		helper.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		Omnitrix.setPrototypeTransforms(p, 19);
		com.projecthero.mod.omnitrix.OmnitrixCodes.learnDigit(p, 2);
		Omnitrix.setMasterControl(p, true);
		helper.assertTrue(Omnitrix.masterControl(p), "Master Control is on");
		Omnitrix.revoke(p);
		helper.assertFalse(Omnitrix.hasPower(p), "the watch is off");
		helper.assertTrue(Omnitrix.grant(p), "and back on");
		helper.assertTrue(Omnitrix.masterControl(p), "Master Control is still on");
		helper.assertTrue(Omnitrix.masterKnown(p), "and still known (Guidebook page)");
		helper.assertTrue(Omnitrix.prototypeTransforms(p) == 19, "the learnt DNA (19 transformations) kept: " + Omnitrix.prototypeTransforms(p));
		helper.assertTrue(com.projecthero.mod.omnitrix.OmnitrixCodes.knownDigit(p, 2) >= 0, "the code digit he found kept");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wayBigIsUnlockedOnlyByHisItemNeverByAMistransform(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2, 1.5);
		helper.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		helper.assertTrue(Aliens.hidden(WayBigKit.ID) && Aliens.itemOnly(WayBigKit.ID), "Way Big is hidden and item-only");
		helper.assertFalse(Aliens.playable(p).contains(Aliens.WAY_BIG), "not on the dial before he is unlocked");
		helper.assertFalse(Omnitrix.select(p, WayBigKit.ID), "and cannot be dialled");
		helper.assertTrue(Aliens.nextHidden(p) != Aliens.WAY_BIG, "a mistransform never finds him");
		Omnitrix.setMistransforms(p, 1000);
		for (Aliens.Alien a : Aliens.all()) {
			if (Aliens.hidden(a.id()) && !Aliens.itemOnly(a.id())) {
				Aliens.discover(p, a.id(), true);
			}
		}
		helper.assertTrue(Aliens.nextHidden(p) == null, "with the mistransform aliens found, nothing is left for a glitch to find");
		Aliens.discover(p, WayBigKit.ID, true);
		helper.assertTrue(Aliens.playable(p).contains(Aliens.WAY_BIG) && Omnitrix.select(p, WayBigKit.ID), "unlocked: on the dial");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wayBigIsAHundredBlockGiantOnASmallHitbox(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		helper.assertTrue(Math.abs(p.getEyeHeight() - WayBigKit.COLOSSAL_EYE) < 0.5f, "his eyes are 90 blocks up: " + p.getEyeHeight());
		helper.assertTrue(Math.abs(p.getBbHeight() - WayBigKit.COLOSSAL_BOX_H) < 0.1f, "the hitbox is his feet and shins: " + p.getBbHeight());
		helper.assertTrue(p.getBoundingBoxForCulling().getYsize() > 99, "drawn 100 blocks tall (culling): " + p.getBoundingBoxForCulling().getYsize());
		helper.assertFalse(p.isAffectedByFluids() || p.isPushedByFluid(), "water and lava never slow or push him");
		helper.assertTrue(p.maxUpStep() >= 40, "steps over hills: " + p.maxUpStep());
		// V: Size Shift to 15 blocks and back
		tap(p, AbilitySlot.SLOT_5, false);
		p.refreshDimensions();
		helper.assertTrue(Math.abs(p.getEyeHeight() - WayBigKit.COMPACT_EYE) < 0.5f, "Compact: eyes 13.5 up: " + p.getEyeHeight());
		helper.assertTrue(Aliens.kit(WayBigKit.ID).keyActive(p, AbilitySlot.SLOT_5), "V lights while Compact");
		Aliens.kit(WayBigKit.ID).cooldown(p, WayBigKit.SHIFT, 0);
		tap(p, AbilitySlot.SLOT_5, false);
		p.refreshDimensions();
		helper.assertTrue(Math.abs(p.getEyeHeight() - WayBigKit.COLOSSAL_EYE) < 0.5f, "back to 100 blocks");
		Omnitrix.revert(p, Omnitrix.Reason.REVOKE);
		p.refreshDimensions();
		helper.assertTrue(p.getEyeHeight() < 2f && p.isAffectedByFluids(), "turning back gives him his own body");
		helper.succeed();
	}

	/**
	 * v0.18.5 (user: "make Way Big's hitbox as big as his player model, right now it's small and in between his legs"): he still MOVES with
	 * the small feet box, but his whole body (a player's hitbox at his size, 33 x 33 x 100) is what gets hit: area searches find him up at
	 * his chest, a shot at his chest lands, a sword's reach is measured to his body, and a zombie beside his leg can hit him. A shot from
	 * inside the body (between his feet) passes through to what it was aimed at, and his head fin can be shot. Compact shrinks it to 5 x 15,
 * and turning back ends it.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void wayBigIsHitWhereHisBodyIsDrawn(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		helper.assertTrue(Math.abs(p.getBbHeight() - WayBigKit.COLOSSAL_BOX_H) < 0.1f, "he moves with the small box: " + p.getBbHeight());
		AABB body = AlienHitBody.world(p);
		helper.assertTrue(body.getYsize() > 99 && body.getXsize() > 32 && body.getXsize() < 34, "the body is a player's hitbox at 100 blocks: " + body);
		AABB chest = AABB.ofSize(p.position().add(0, 50, 12), 1, 1, 1);
		helper.assertTrue(p.getBoundingBox().intersects(chest), "his box meets a box at his chest");
		helper.assertTrue(helper.getLevel().getEntities((Entity) null, chest, e -> e == p).contains(p), "an area search at his chest finds him");
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(LivingEntity.class, chest, e -> e == p).contains(p), "a typed search too");
		Zombie shooter = zombie(helper, 3.5, 2, 6.5);
		Vec3 from = p.position().add(0, 50, 40), to = p.position().add(0, 50, -40);
		EntityHitResult shot = ProjectileUtil.getEntityHitResult(helper.getLevel(), shooter, from, to, new AABB(from, to).inflate(1), e -> e == p);
		helper.assertTrue(shot != null && shot.getEntity() == p, "a shot at his chest finds him");
		// (that overload reports his position, not the strike: the strike is where his box clips the path)
		helper.assertTrue(p.getBoundingBox().inflate(0.3).clip(from, to).map(v -> v.z > p.getZ() + 15).orElse(false), "and lands on his chest");
		helper.assertTrue(p.getBoundingBox().distanceToSqr(p.position().add(0, 50, 18)) < 9, "a sword 2 blocks from his chest is in reach (server check)");
		helper.assertTrue(shooter.isWithinMeleeAttackRange(p), "a zombie beside his leg, 5 blocks from his feet, can hit him");
		// the head fin rises 30 blocks over his head: a shot at it lands (and counts as the fin), a shot beside it does not
		Vec3 finFrom = p.position().add(40, 115, 0), finTo = p.position().add(-40, 115, 0);
		EntityHitResult fin = ProjectileUtil.getEntityHitResult(helper.getLevel(), shooter, finFrom, finTo, new AABB(finFrom, finTo).inflate(1), e -> e == p);
		helper.assertTrue(fin != null && fin.getEntity() == p && p.getBoundingBox().inflate(0.3).clip(finFrom, finTo).map(v -> v.y > p.getY() + 100).orElse(false),
				"a shot at the head fin lands on it");
		Vec3 besideFrom = finFrom.add(0, 0, 20), besideTo = finTo.add(0, 0, 20);
		helper.assertTrue(ProjectileUtil.getEntityHitResult(helper.getLevel(), shooter, besideFrom, besideTo, new AABB(besideFrom, besideTo).inflate(1),
				e -> e == p) == null, "a shot 20 blocks beside the fin misses");
		helper.assertFalse(p.isPushable(), "the mobs standing inside his body don't shove him about");
		// the fin tips with his head: looking 60 degrees down, its middle swings about 34 blocks out in front, 96 up
		Vec3 tipped = p.position().add(0, 96, 33.6);
		helper.assertTrue(p.getBoundingBox().distanceToSqr(tipped) > 50, "looking ahead, nothing of him is out there");
		p.setXRot(60f);
		helper.assertTrue(p.getBoundingBox().distanceToSqr(tipped) < 2, "looking down, the fin is: " + p.getBoundingBox().distanceToSqr(tipped));
		p.setXRot(0f);
		// from between his feet: through him to what it was aimed at
		Vec3 in = p.position().add(4, 1, 0), out = p.position().add(4, 1, 3);
		helper.assertTrue(ProjectileUtil.getEntityHitResult(helper.getLevel(), shooter, in, out, new AABB(in, out).inflate(1), e -> e == p) == null,
				"a shot from inside his body passes through it");
		// Compact: 5 x 15
		tap(p, AbilitySlot.SLOT_5, false);
		p.refreshDimensions();
		body = AlienHitBody.world(p);
		helper.assertTrue(body.getYsize() > 14.9 && body.getYsize() < 15.1 && body.getXsize() < 5.1, "Compact: the body is 5 x 15: " + body);
		helper.assertFalse(p.getBoundingBox().intersects(chest), "Compact: nothing up at the giant's chest");
		// turning back: his own box at once, even before his dimensions refresh
		Omnitrix.revert(p, Omnitrix.Reason.REVOKE);
		helper.assertFalse(p.getBoundingBox().intersects(AABB.ofSize(p.position().add(0, 7, 2), 1, 1, 1)), "turned back: no giant body");
		p.refreshDimensions();
		helper.assertFalse(p.getBoundingBox() instanceof AlienHitBody.Box, "turned back: a plain box again");
		helper.assertTrue(p.getBbHeight() < 2f && !shooter.isWithinMeleeAttackRange(p), "turned back: the zombie 5 blocks away is out of reach");
		helper.assertTrue(p.isPushable(), "turned back: pushable again");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theTokustarBodyShrugsOffLavaFireDrowningAndFallsButNotTheFin(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		var src = helper.getLevel().damageSources();
		float hp = p.getHealth();
		for (DamageSource s : new DamageSource[] { src.lava(), src.inFire(), src.onFire(), src.drown(), src.fall(), src.inWall() }) {
			p.invulnerableTime = 0;
			p.hurt(s, 20f);
		}
		helper.assertTrue(p.getHealth() == hp, "lava, fire, drowning, falls and walls never hurt him: " + p.getHealth());
		AlienKit kit = Aliens.kit(WayBigKit.ID);
		var magic = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
				.getHolderOrThrow(DamageTypes.MAGIC);
		float low = kit.incomingDamage(p, new DamageSource(magic, p.position().add(0, 3, 0)), 10f);
		float high = kit.incomingDamage(p, new DamageSource(magic, p.position().add(0, 110, 0)), 10f);
		helper.assertTrue(low == 10f && high == 20f, "the head fin: a blow at the fin doubles (" + low + ", " + high + ")");
		helper.succeed();
	}

	/**
	 * v0.18.5 (user: hitting Way Big's fin, the big fin on top of his head, deals 2x damage): only a hit that LANDS on the fin doubles. A
	 * player aiming at the fin from up there: 2x; aiming at his chest: 1x. A shot striking the fin: 2x; striking his chest, or shot by an
	 * archer up high but landing on his shins: 1x. A zombie at his feet: 1x; a mob up at the fin: 2x. Compact, the fin is 15-20 blocks up.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyAHitThatLandsOnTheHeadFinDoesDoubleDamage(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		AlienKit kit = Aliens.kit(WayBigKit.ID);
		var src = helper.getLevel().damageSources();
		// a player punching: up at the fin, facing it (he faces +z, the fin reaches 10 blocks forward of his centre)
		ServerPlayer puncher = mock(helper, 3.5, 2, 1.5);
		facingBack(puncher, p.getX(), p.getY() + 115, p.getZ() + 12);
		helper.assertTrue(kit.incomingDamage(p, src.playerAttack(puncher), 10f) == 20f, "a punch on the fin: 2x");
		facingBack(puncher, p.getX(), p.getY() + 50, p.getZ() + 18);
		helper.assertTrue(kit.incomingDamage(p, src.playerAttack(puncher), 10f) == 10f, "a punch on his chest: 1x");
		// shots: where they strike
		Zombie archer = zombie(helper, 3.5, 2, 6.5);
		Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
		arrow.moveTo(p.getX(), p.getY() + 115, p.getZ() + 12);
		arrow.setDeltaMovement(0, 0, -3);
		helper.assertTrue(kit.incomingDamage(p, src.arrow(arrow, archer), 10f) == 20f, "a shot striking the fin: 2x");
		arrow.moveTo(p.getX(), p.getY() + 50, p.getZ() + 18);
		helper.assertTrue(kit.incomingDamage(p, src.arrow(arrow, archer), 10f) == 10f, "a shot striking his chest: 1x");
		archer.moveTo(archer.getX(), p.getY() + 115, archer.getZ());
		arrow.moveTo(p.getX(), p.getY() + 3, p.getZ() + 3);
		arrow.setDeltaMovement(0, -0.1, -2);
		helper.assertTrue(kit.incomingDamage(p, src.arrow(arrow, archer), 10f) == 10f, "shot from up high but landing on his shins: 1x");
		arrow.moveTo(p.getX() + 22, p.getY() + 115, p.getZ());
		arrow.setDeltaMovement(0, 0, -3);
		helper.assertTrue(kit.incomingDamage(p, src.arrow(arrow, archer), 10f) == 10f, "a shot passing 22 blocks beside the fin: no fin hit");
		// mobs: a zombie at his feet, and one up at the fin
		Zombie low = zombie(helper, 3.5, 2, 4.5);
		helper.assertTrue(kit.incomingDamage(p, src.mobAttack(low), 10f) == 10f, "a zombie at his feet: 1x");
		low.moveTo(p.getX(), p.getY() + 110, p.getZ() + 2);
		helper.assertTrue(kit.incomingDamage(p, src.mobAttack(low), 10f) == 20f, "a mob up at the fin: 2x");
		// Compact: the fin is 15-20 blocks up
		tap(p, AbilitySlot.SLOT_5, false);
		facingBack(puncher, p.getX(), p.getY() + 17, p.getZ() + 3);
		helper.assertTrue(kit.incomingDamage(p, src.playerAttack(puncher), 10f) == 20f, "Compact: a punch on the fin 17 blocks up: 2x");
		facingBack(puncher, p.getX(), p.getY() + 8, p.getZ() + 4);
		helper.assertTrue(kit.incomingDamage(p, src.playerAttack(puncher), 10f) == 10f, "Compact: a punch on his chest: 1x");
		helper.succeed();
	}

	/** v0.17.2 (user: "make his moves stronger since hes huge and really powerful please"): every move past every other alien's ultimate scale. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveHitsFarPastTheNormalScale(GameTestHelper helper) {
		helper.assertTrue(WayBigKit.FIST_DAMAGE == 100f && WayBigKit.CHOP_DAMAGE == 90f && WayBigKit.STOMP_DAMAGE == 85f && WayBigKit.STRIDE_DAMAGE == 70f
				&& WayBigKit.CLAP_DAMAGE == 65f, "the blows");
		helper.assertTrue(WayBigKit.RAY_DAMAGE == 20f && WayBigKit.RAY_BLAST == 100f, "the Cosmic Ray");
		helper.assertTrue(WayBigKit.CYCLONE_DAMAGE == 15f && WayBigKit.CYCLONE_FLING == 100f, "the cyclone");
		ServerPlayer p = wayBig(helper);
		Zombie z = zombie(helper, 3.5, 2, 6.5);
		z.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, z.position());
		float before = z.getHealth();
		helper.runAfterDelay(30, () -> tap(p, AbilitySlot.SLOT_1, false));
		helper.runAfterDelay(30 + WayBigKit.FIST_DELAY + 2, () -> {
			helper.assertTrue(before - z.getHealth() >= 80f, "the Titan Fist really lands for about 100: " + (before - z.getHealth()));
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theTitanFistAndTheQuakeStompReachTheGroundFromTheSky(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		Zombie far = zombie(helper, 3.5, 2, 6.5);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, far.position());
		float before = far.getHealth();
		helper.runAfterDelay(30, () -> tap(p, AbilitySlot.SLOT_1, false)); // after the transform's flash
		helper.runAfterDelay(30 + WayBigKit.FIST_DELAY + 3, () -> {
			helper.assertTrue(far.getHealth() < before, "the Titan Fist lands from 90 blocks up: " + far.getHealth() + " look " + WayBigKit.lookPoint(p, 200) + " zombie " + far.position() + " eye " + p.getEyePosition());
			float b2 = far.getHealth();
			tap(p, AbilitySlot.SLOT_4, false);
			helper.assertTrue(far.getHealth() == b2, "the foot is still in the air");
			helper.assertTrue(Aliens.kit(WayBigKit.ID).cooldownLeft(p, WayBigKit.STOMP) > 0, "Z cools down");
			helper.runAfterDelay(WayBigKit.STOMP_DELAY + 2, () -> {
				helper.assertTrue(far.getHealth() < b2, "the Quake Stomp's ring reaches it when the foot lands: " + far.getHealth());
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCosmicRayBurnsWhatHeLooksAt(GameTestHelper helper) {
		ServerPlayer p = wayBig(helper);
		Zombie z = zombie(helper, 3.5, 2, 6.5);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, z.position().add(0, 1, 0));
		float before = z.getHealth();
		helper.runAfterDelay(30, () -> {
			tap(p, AbilitySlot.SLOT_2, false);
			helper.assertTrue(Aliens.kit(WayBigKit.ID).keyActive(p, AbilitySlot.SLOT_2), "G lights while the ray fires");
		});
		helper.runAfterDelay(30 + WayBigKit.RAY_TAP_TICKS + 4, () -> {
			helper.assertTrue(z.getHealth() < before - WayBigKit.RAY_DAMAGE, "the beam burns it: " + z.getHealth() + " look " + WayBigKit.lookPoint(p, 200) + " from " + WayBigKit.rayOrigin(p));
			helper.assertFalse(Aliens.kit(WayBigKit.ID).keyActive(p, AbilitySlot.SLOT_2), "the burst ends");
			helper.assertTrue(Aliens.kit(WayBigKit.ID).cooldownLeft(p, WayBigKit.RAY) > 0, "then G cools down");
			helper.succeed();
		});
	}
}
