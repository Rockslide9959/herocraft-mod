package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.hit;
import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanFlight;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.beacon.KiBeacons;
import com.projecthero.mod.saiyan.beacon.KiTransmission;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.network.KiMenuPayload;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Instant Transmission, Ki Beacons, the Destructo Disc, flight speeds, the boost and the hair switch. */
public class SaiyanTravelGameTests implements FabricGameTest {
	/** A beacon at {@code at} (relative) that {@code p} placed. */
	private static GlobalPos place(GameTestHelper helper, ServerPlayer p, BlockPos at) {
		helper.setBlock(at, SaiyanItems.KI_BEACON);
		BlockPos pos = helper.absolutePos(at);
		SaiyanItems.KI_BEACON.setPlacedBy(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), p, new ItemStack(SaiyanItems.KI_BEACON_ITEM));
		return GlobalPos.of(helper.getLevel().dimension(), pos);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void teleportsToWhereYouLook(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		for (int x = 1; x < 7; x++) {
			for (int y = 2; y < 6; y++) {
				helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
			}
		}
		Vec3 from = p.position();
		SaiyanKit.press(p, SaiyanKit.BLINK, true);
		helper.runAfterDelay(SaiyanKitConfig.BLINK_WINDUP + 2, () -> {
			helper.assertTrue(p.getZ() - from.z > 2.5 && p.getBoundingBox().maxZ <= helper.absoluteVec(new Vec3(0, 0, 6)).z + 1.0e-3, "up to the wall: " + p.position().subtract(from));
			helper.assertTrue(p.level().noCollision(p), "not inside a block");
			near(helper, Saiyan.ki(p), 100, 0.01, "no Ki");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.BLINK) > 100, "8 s cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void neverThroughTheFloor(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.BEDROCK);
			}
		}
		double y = p.getY();
		p.moveTo(p.getX(), y, p.getZ(), 0f, 80f);
		SaiyanKit.press(p, SaiyanKit.BLINK, true);
		helper.runAfterDelay(SaiyanKitConfig.BLINK_WINDUP + 4, () -> {
			helper.assertTrue(p.getY() > y - 0.1 && p.level().noCollision(p), "still above the bedrock: " + (p.getY() - y));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void tapTeleportsAndHoldDoesNot(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
		helper.assertTrue(SaiyanKit.running(p) == null, "nothing until X is let go");
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_3, false);
		helper.assertTrue(SaiyanKit.BLINK.equals(SaiyanKit.running(p)), "a tap teleports");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void beaconsAreNamedSavedAndOwned(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper), other = SaiyanTestKit.player(helper);
		KiBeacons all = KiBeacons.get(helper.getLevel().getServer());
		GlobalPos at = place(helper, p, new BlockPos(3, 2, 4));
		helper.assertTrue(all.at(at) != null && all.at(at).owner().equals(p.getUUID()) && all.at(at).name().equals("Beacon 1"), "placed and numbered");
		helper.assertTrue(KiTransmission.name(p, at.pos(), "  \u00a7cHome base of the strongest Saiyan  "), "the owner renames it");
		String name = all.at(at).name();
		helper.assertTrue(name.startsWith("cHome base") && name.length() <= KiBeacons.MAX_NAME, "cleaned and cut: " + name);
		helper.assertTrue(!KiTransmission.name(p, at.pos(), "   ") && all.at(at).name().equals(name), "an empty name changes nothing");
		helper.assertTrue(!KiTransmission.name(other, at.pos(), "Mine") && !KiBeacons.mayUse(all.at(at), other) && !KiBeacons.mayChange(all.at(at), other), "a stranger can't");
		KiBeacons loaded = KiBeacons.load(all.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
		helper.assertTrue(all.at(at).equals(loaded.at(at)), "saved and read back");
		helper.assertTrue(KiTransmission.menu(p).entries().stream().anyMatch(e -> e.name().equals(name)) && KiTransmission.menu(other).entries().stream().noneMatch(e -> e.name().equals(name)),
				"only on its owner's menu");
		helper.setBlock(new BlockPos(3, 2, 4), Blocks.AIR);
		helper.assertTrue(all.at(at) == null, "gone with its block");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void sixteenBeaconsEach(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		KiBeacons all = KiBeacons.get(helper.getLevel().getServer());
		for (int i = 0; i < KiBeacons.MAX_EACH; i++) {
			place(helper, p, new BlockPos(1 + i % 6, 2, 2 + i / 6));
		}
		helper.assertTrue(all.count(p.getUUID()) == 16, "16 placed");
		BlockPos last = helper.absolutePos(new BlockPos(5, 2, 6));
		var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atBottomCenterOf(last), net.minecraft.core.Direction.UP, last.below(), false);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SaiyanItems.KI_BEACON_ITEM));
		p.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
		helper.assertTrue(all.count(p.getUUID()) == 16 && p.getMainHandItem().getCount() == 1, "no seventeenth");
		for (int i = 0; i < KiBeacons.MAX_EACH; i++) {
			helper.setBlock(new BlockPos(1 + i % 6, 2, 2 + i / 6), Blocks.AIR);
		}
		helper.assertTrue(all.count(p.getUUID()) == 0, "all gone");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void travelsToABeaconAfterTheChannel(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		GlobalPos at = place(helper, p, new BlockPos(4, 2, 6));
		p.setOnGround(true);
		helper.assertTrue(KiTransmission.pick(p, KiTransmission.id(at), false) && SaiyanKit.TRANSMIT.equals(SaiyanKit.running(p)), "the channel starts");
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.TRANSMIT) == 0, "no cooldown yet");
		helper.succeedWhen(() -> {
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.TRANSMIT) > 500, "not there yet");
			double far = p.position().distanceTo(Vec3.atBottomCenterOf(at.pos()));
			helper.assertTrue(far < 4.5 && p.level().noCollision(p), "beside the beacon: " + far);
			KiBeacons.get(p.server).remove(at);
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void beingHurtBreaksTheChannel(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 3);
		GlobalPos at = place(helper, p, new BlockPos(5, 2, 6));
		p.setOnGround(true);
		helper.assertTrue(KiTransmission.pick(p, KiTransmission.id(at), false), "the channel starts");
		hit(p, z, 4f);
		helper.assertTrue(SaiyanKit.running(p) == null && SaiyanKit.cooldownRemaining(p, SaiyanKit.TRANSMIT) == 0, "broken, and free");
		helper.assertTrue(!KiTransmission.pick(p, "b/minecraft:overworld/12345", false), "an unknown id goes nowhere");
		KiBeacons.get(p.server).remove(at);
		helper.succeed();
	}

	/**
	 * v0.18.3 bug repro ("it bugs out and makes me unable to tp at all sometimes"): an event remembers everyone who was ever near it, and the
	 * menu used to refuse anyone remembered by any active event in the dimension, however far away it was.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anOldEventFarAwayDoesNotBlockTravel(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		net.minecraft.server.level.ServerLevel level = helper.getLevel();
		com.projecthero.mod.event.EventInstance far = new com.projecthero.mod.event.EventInstance(java.util.UUID.randomUUID()) {
			{
				setState(com.projecthero.mod.event.EventState.RUNNING);
			}

			@Override
			public String typeId() {
				return "saiyan_test_far_event";
			}

			@Override
			public net.minecraft.network.chat.Component displayName() {
				return net.minecraft.network.chat.Component.literal("far event");
			}

			@Override
			protected void onTick(net.minecraft.server.level.ServerLevel l) {
			}
		};
		BlockPos centre = p.blockPosition().offset(3000, 0, 3000);
		far.placeAt(level, centre);
		far.participants().refresh(level, centre, 1.0e7, true); // they passed by it once
		com.projecthero.mod.event.EventSavedData.get(level).add(far);
		try {
			helper.assertTrue(com.projecthero.mod.event.EventManager.forPlayer(p) == far, "the event remembers them");
			GlobalPos at = place(helper, p, new BlockPos(4, 2, 6));
			p.setOnGround(true);
			KiMenuPayload menu = KiTransmission.menu(p);
			KiBeacons.get(p.server).remove(at);
			helper.assertTrue(menu.blocked().isEmpty(), "the menu is open: " + menu.blocked());
			helper.assertTrue(menu.entries().stream().allMatch(e -> e.blocked().isEmpty()), "and no entry is greyed out");
		} finally {
			com.projecthero.mod.event.EventSavedData.get(level).remove(far.id());
		}
		helper.succeed();
	}

	/** v0.18.3: picked mid-jump (or knocked into the air) it hovers and starts, where it used to say "stand still". */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void pickingInTheAirHovers(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		GlobalPos at = place(helper, p, new BlockPos(4, 2, 6));
		p.setOnGround(false);
		helper.assertTrue(!p.getAbilities().flying, "not flying yet");
		boolean started = KiTransmission.pick(p, KiTransmission.id(at), false);
		helper.assertTrue(started && SaiyanKit.TRANSMIT.equals(SaiyanKit.running(p)), "the channel starts in the air");
		helper.assertTrue(Saiyan.isFlying(p), "hovering");
		SaiyanKit.cancel(p);
		SaiyanFlight.stop(p);
		KiBeacons.get(p.server).remove(at);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void jostledByMobsKeepsTheChannelButAStepBreaksIt(GameTestHelper helper) {
		// v0.18.3: surrounded, mobs shove a little each tick (a whole block over the channel); that isn't moving. A real step is.
		ServerPlayer p = saiyan(helper);
		p.setOnGround(true);
		GlobalPos at = place(helper, p, new BlockPos(4, 2, 6));
		helper.assertTrue(KiTransmission.pick(p, KiTransmission.id(at), false), "the channel starts");
		for (int i = 1; i <= 20; i++) {
			p.setPos(p.getX() + 0.05, p.getY(), p.getZ());
			KiTransmission.tick(p, i);
		}
		helper.assertTrue(SaiyanKit.TRANSMIT.equals(SaiyanKit.running(p)), "a block of shoving, 0.05 a tick, keeps it going");
		p.setPos(p.getX() + 0.7, p.getY(), p.getZ());
		KiTransmission.tick(p, 21);
		helper.assertTrue(!SaiyanKit.TRANSMIT.equals(SaiyanKit.running(p)), "a step of 0.7 breaks it");
		KiBeacons.get(p.server).remove(at);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void squadmatesWithinTwoBlocksComeAlong(GameTestHelper helper) {
		// v0.18.3 (user): squadmates within 2 blocks teleport with the Saiyan; one at 3 blocks and a stranger at 1 stay
		ServerPlayer p = saiyan(helper);
		Vec3 o = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(o.x, o.y, o.z, 0f, 0f);
		ServerPlayer near = helper.makeMockServerPlayerInLevel(), far = helper.makeMockServerPlayerInLevel(), stranger = helper.makeMockServerPlayerInLevel();
		near.moveTo(o.x + 1.5, o.y, o.z, 0f, 0f);
		far.moveTo(o.x + 3.0, o.y, o.z, 0f, 0f);
		stranger.moveTo(o.x, o.y, o.z + 1.0, 0f, 0f);
		com.projecthero.mod.squad.SquadManager squads = com.projecthero.mod.squad.SquadManager.get(helper.getLevel().getServer());
		com.projecthero.mod.squad.Squad squad = squads.create("it" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, near.getUUID());
		squads.addMember(squad, far.getUUID());
		try {
			var along = SaiyanKit.passengers(p);
			helper.assertTrue(along.contains(near), "the squadmate 1.5 blocks away comes");
			helper.assertTrue(!along.contains(far), "the squadmate 3 blocks away doesn't");
			helper.assertTrue(!along.contains(stranger), "a player outside the squad doesn't");
			Vec3 dest = helper.absoluteVec(new Vec3(4.5, 2.0, 5.5));
			Vec3 strangerWas = stranger.position(), farWas = far.position();
			SaiyanKit.transmit(p, helper.getLevel(), dest, 0f, 0f);
			helper.assertTrue(p.position().distanceTo(dest) < 0.01, "the Saiyan arrives");
			double d = near.position().distanceTo(dest);
			helper.assertTrue(d > 0.5 && d < 3.0, "the squadmate lands beside them, not inside them: " + d);
			helper.assertTrue(!near.getBoundingBox().intersects(p.getBoundingBox()), "no stacking");
			helper.assertTrue(stranger.position().distanceTo(strangerWas) < 0.01 && far.position().distanceTo(farWas) < 0.01, "the others stay");
		} finally {
			squads.disband(squad);
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void onlyPrivateRealmsAreClosed(GameTestHelper helper) {
		// v0.18.3 (user: "dont limit it"): only the rooms that throw strangers out to spawn can't be arrived in
		helper.assertTrue(KiTransmission.privateRealm(com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS), "the Trials of Mars");
		helper.assertTrue(KiTransmission.privateRealm(com.projecthero.mod.hulk.HulkMind.DIMENSION), "the Hulk's mind");
		helper.assertTrue(!KiTransmission.privateRealm(ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("any_boss_arena"))), "boss arenas are open now");
		helper.assertTrue(!KiTransmission.privateRealm(SpaceDimensions.MOON) && !KiTransmission.privateRealm(SpaceDimensions.MARS) && !KiTransmission.privateRealm(Level.OVERWORLD)
				&& !KiTransmission.privateRealm(Level.NETHER) && !KiTransmission.privateRealm(Level.END), "the planets and vanilla are open");
		KiMenuPayload menu = KiTransmission.menu(saiyan(helper));
		helper.assertTrue(menu.cooldown() == 0, "ready");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hairSwitchIsRemembered(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!Saiyan.hairOff(p), "on at first");
		Saiyan.toggleHair(p);
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(Saiyan.hairOff(p), "death keeps it");
		helper.succeed();
	}

	/** v0.18.3: the Saiyan Look menu (N) -- hair and tail wrap are saved together, survive death, and a wrapped tail is still a tail. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void lookMenuIsRememberedAndSynced(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!Saiyan.hairOff(p) && !Saiyan.tailWrapped(p), "hair on and tail loose at first");
		Saiyan.setLook(p, false, true);
		helper.assertTrue(!Saiyan.hairOff(p) && Saiyan.tailWrapped(p), "only the tail wrapped");
		helper.assertTrue(Saiyan.hasTail(p), "a wrapped tail is still a tail");
		Saiyan.setLook(p, true, true);
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(Saiyan.hairOff(p) && Saiyan.tailWrapped(p), "death keeps both");
		// the menu's packet: both choices in one arg, through the real codec
		var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
		com.projecthero.mod.saiyan.network.SaiyanActionPayload.CODEC.encode(buf,
				new com.projecthero.mod.saiyan.network.SaiyanActionPayload(com.projecthero.mod.saiyan.network.SaiyanActionPayload.Action.SET_LOOK, 2));
		var back = com.projecthero.mod.saiyan.network.SaiyanActionPayload.CODEC.decode(buf);
		helper.assertTrue(back.action() == com.projecthero.mod.saiyan.network.SaiyanActionPayload.Action.SET_LOOK && back.arg() == 2, "the packet survives the codec");
		// the saved state round-trips through the attachment codec (what is saved and what every client gets)
		var json = com.projecthero.mod.saiyan.data.SaiyanState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, Saiyan.state(p)).getOrThrow();
		var loaded = com.projecthero.mod.saiyan.data.SaiyanState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		helper.assertTrue(loaded.has(com.projecthero.mod.saiyan.data.SaiyanState.HAIR_OFF) && loaded.has(com.projecthero.mod.saiyan.data.SaiyanState.TAIL_WRAP),
				"both saved");
		Saiyan.setLook(p, false, false);
		helper.assertTrue(!Saiyan.hairOff(p) && !Saiyan.tailWrapped(p), "and back");
		helper.succeed();
	}

	/** v0.18.5 (user): the SSJ4 fur / sash / wristbands switch on their own, are saved, and reach every client. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ssj4LookSavesAndSyncs(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(Saiyan.lookBits(p) == 0, "everything on at first: " + Saiyan.lookBits(p));
		int bits = Saiyan.LOOK_FUR_OFF | Saiyan.LOOK_BANDS_OFF;
		Saiyan.setLook(p, bits);
		helper.assertTrue(Saiyan.lookBits(p) == bits, "fur and wristbands off, sash on: " + Saiyan.lookBits(p));
		Saiyan.setLook(p, true, false);
		helper.assertTrue(Saiyan.lookBits(p) == (bits | Saiyan.LOOK_HAIR_OFF), "the old two-choice call keeps the new ones");
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(Saiyan.lookBits(p) == (bits | Saiyan.LOOK_HAIR_OFF), "death keeps them");
		var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
		com.projecthero.mod.saiyan.network.SaiyanActionPayload.CODEC.encode(buf,
				new com.projecthero.mod.saiyan.network.SaiyanActionPayload(com.projecthero.mod.saiyan.network.SaiyanActionPayload.Action.SET_LOOK, 63));
		helper.assertTrue(com.projecthero.mod.saiyan.network.SaiyanActionPayload.CODEC.decode(buf).arg() == 63, "every bit survives the packet");
		var json = com.projecthero.mod.saiyan.data.SaiyanState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, Saiyan.state(p)).getOrThrow();
		var loaded = com.projecthero.mod.saiyan.data.SaiyanState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		other.setAttached(com.projecthero.mod.attachment.ModAttachments.SAIYAN_STATE, loaded);
		helper.assertTrue(Saiyan.lookBits(other) == (bits | Saiyan.LOOK_HAIR_OFF), "the saved and synced state carries them: " + Saiyan.lookBits(other));
		// v0.18.7: the aura switch, on its own, kept and carried like the rest
		Saiyan.setLook(p, Saiyan.LOOK_AURA_OFF);
		helper.assertTrue(Saiyan.look(p, Saiyan.LOOK_AURA_OFF) && Saiyan.lookBits(p) == Saiyan.LOOK_AURA_OFF, "aura off alone: " + Saiyan.lookBits(p));
		Saiyan.onPlayerRespawn(p);
		helper.assertTrue(Saiyan.look(p, Saiyan.LOOK_AURA_OFF), "death keeps the aura off");
		var json2 = com.projecthero.mod.saiyan.data.SaiyanState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, Saiyan.state(p)).getOrThrow();
		other.setAttached(com.projecthero.mod.attachment.ModAttachments.SAIYAN_STATE,
				com.projecthero.mod.saiyan.data.SaiyanState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json2).getOrThrow());
		helper.assertTrue(Saiyan.look(other, Saiyan.LOOK_AURA_OFF), "the saved and synced state carries the aura switch");
		Saiyan.setLook(p, 0);
		helper.assertTrue(Saiyan.lookBits(p) == 0, "and all back on");
		helper.succeed();
	}
}
