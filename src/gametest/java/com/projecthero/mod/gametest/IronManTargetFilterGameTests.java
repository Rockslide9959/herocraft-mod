package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManHighlight;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.IronManTargetFilter;
import com.projecthero.mod.ironman.IronManTargetFilter.Group;
import com.projecthero.mod.ironman.IronManTargetFilter.Kind;
import com.projecthero.mod.ironman.IronManTargetFilter.Preset;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.gear.StarkGearLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** v0.18.12: whom a worn suit outlines and locks on to ({@link IronManTargetFilter}), and that none of it works without a helmet. */
public class IronManTargetFilterGameTests implements FabricGameTest {
	/** The control in the Armour menu and on the Stark Gear screen, down to a 320 x 240 screen. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theMenuButtonFits(GameTestHelper h) throws java.io.IOException {
		com.google.gson.JsonObject words;
		try (java.io.InputStream in = getClass().getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
			words = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		}
		int title = IronManUiLayout.approxWidth(words.get("screen.projecthero.suit_call.title").getAsString(), true);
		for (int w : new int[] { 320, 360, 427, 480, 640, 960 }) {
			IronManUiLayout.Rect t = IronManUiLayout.targeting(w), home = IronManUiLayout.allHome(w);
			int x = IronManUiLayout.suitCallTitleX(w);
			h.assertTrue(t.bottom() <= 19 && t.right() < x - title / 2 && x + title / 2 < home.x(), "the title stands free between both corners at " + w);
			for (Preset p : Preset.values()) {
				h.assertTrue(IronManUiLayout.approxWidth(words.get(p.key()).getAsString()) <= t.w() - IronManUiLayout.TARGETING_MORE_W - 5, p + " fits at " + w);
			}
		}
		IronManUiLayout.Rect block = StarkGearLayout.TARGETING, all = StarkGearLayout.TARGETING_ALL;
		h.assertTrue(block.y() > StarkGearLayout.PANEL_Y + StarkGearLayout.PANEL_H && block.right() < StarkGearLayout.INV_X - 1 && all.y() >= block.bottom()
				&& all.bottom() < StarkGearLayout.H, "left of the inventory, under the panels");
		for (Preset p : Preset.values()) {
			h.assertTrue(IronManUiLayout.wrapLines(words.get(p.key()).getAsString(), block.w() - 6, IronManUiLayout::approxWidth) <= 2, p + " fits on two lines");
		}
		h.assertTrue(IronManUiLayout.approxWidth(words.get("screen.projecthero.targeting.all").getAsString()) <= all.w() - 6, "All choices fits its button");
		h.succeed();
	}

	private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 0f, 0f);
		m.setNoAi(true);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static void choose(ServerPlayer p, Preset preset) {
		IronManTargetFilter.set(p, IronManTargetFilter.pack(preset, 0));
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		Vec3 to = at.getBoundingBox().getCenter().subtract(p.getEyePosition());
		p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		p.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
	}

	private static LivingEntity lock(ServerPlayer p, LivingEntity at) {
		look(p, at);
		for (int i = 0; i < 2; i++) { // it looks every other tick
			p.tickCount++;
			IronManSuitTicker.tick(p);
		}
		return IronManTargeting.locked(p);
	}

	private static void outlined(GameTestHelper h, ServerPlayer p, String when, List<? extends LivingEntity> yes, List<? extends LivingEntity> no) {
		for (LivingEntity e : yes) {
			h.assertTrue(IronManHighlight.outlines(p, e), when + ": outlines " + e.getType());
		}
		for (LivingEntity e : no) {
			h.assertFalse(IronManHighlight.outlines(p, e), when + ": leaves out " + e.getType());
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPresetOutlinesItsOwnGroups(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, "mark_6");
		ServerPlayer mate = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
		mate.teleportTo(p.getX() + 1, p.getY(), p.getZ());
		other.teleportTo(p.getX() + 1, p.getY(), p.getZ() + 1);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("tf" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		Mob zombie = mob(h, EntityType.ZOMBIE, p, 0, 3), enderman = mob(h, EntityType.ENDERMAN, p, 1, 3), cow = mob(h, EntityType.COW, p, 2, 3),
				villager = mob(h, EntityType.VILLAGER, p, 3, 3), golem = mob(h, EntityType.IRON_GOLEM, p, 3, 2);
		Wolf wolf = mob(h, EntityType.WOLF, p, 2, 2), own = mob(h, EntityType.WOLF, p, 1, 2);
		own.tame(p);
		IronManSuitTicker.tick(p);
		h.assertTrue(IronManTargetFilter.preset(IronManTargetFilter.packed(p)) == Preset.HOSTILE, "it starts on Hostile");
		outlined(h, p, "Hostile", List.of(zombie), List.of(enderman, cow, villager, golem, wolf, own, mate, other));
		choose(p, Preset.HOSTILE_PLAYERS);
		outlined(h, p, "Hostile and players", List.of(zombie, other), List.of(enderman, cow, villager, golem, wolf, own, mate));
		choose(p, Preset.EVERYTHING);
		outlined(h, p, "Everything", List.of(zombie, enderman, cow, villager, golem, wolf, other), List.of(own, mate));
		choose(p, Preset.OFF);
		outlined(h, p, "Off", List.of(), List.of(zombie, enderman, cow, villager, golem, wolf, own, mate, other));
		IronManTargetFilter.set(p, IronManTargetFilter.pack(Preset.CUSTOM, Group.ANIMALS.bit | Group.VILLAGERS.bit));
		outlined(h, p, "Custom", List.of(cow, villager, golem), List.of(zombie, enderman, wolf, own, mate, other));
		for (ServerPlayer one : List.of(p, mate, other)) {
			EraThreeTestKit.leave(h, one);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void angerAndAFightMakeATarget(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, "mark_6");
		Wolf wolf = mob(h, EntityType.WOLF, p, 0, 3);
		Mob cow = mob(h, EntityType.COW, p, 2, 3);
		IronManSuitTicker.tick(p);
		h.assertTrue(IronManTargetFilter.kind(p, wolf) == Kind.NEUTRAL && !IronManHighlight.outlines(p, wolf), "a calm wolf is left alone");
		wolf.setPersistentAngerTarget(p.getUUID());
		wolf.setRemainingPersistentAngerTime(400);
		h.assertTrue(IronManTargetFilter.kind(p, wolf) == Kind.HOSTILE && IronManHighlight.outlines(p, wolf), "an angry one is hostile");
		h.assertFalse(IronManHighlight.outlines(p, cow), "a cow is not");
		p.setLastHurtMob(cow);
		h.assertTrue(IronManTargetFilter.kind(p, cow) == Kind.FIGHT && IronManHighlight.outlines(p, cow), "until you hit it");
		choose(p, Preset.OFF);
		h.assertFalse(IronManHighlight.outlines(p, cow) || IronManHighlight.outlines(p, wolf), "Off is off");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theLockFollowsTheFilter(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, "mark_6");
		Mob zombie = mob(h, EntityType.ZOMBIE, p, 0, 4), cow = mob(h, EntityType.COW, p, 3, 4);
		h.assertTrue(lock(p, zombie) == zombie, "a zombie is locked");
		h.assertTrue(lock(p, cow) == null, "aimed at a cow: no lock at all, the shot goes where it is aimed");
		choose(p, Preset.EVERYTHING);
		h.assertTrue(lock(p, cow) == cow, "with Everything the cow is locked too");
		choose(p, Preset.OFF);
		h.assertTrue(lock(p, zombie) == null, "Off locks nothing");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	/** Folded away, lifted, taken off or destroyed: no outline and no lock; back with the helmet. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingWithoutAHelmet(GameTestHelper h) {
		for (String suit : new String[] { "mark_iii", "mark_8", "mark_12" }) {
			ServerPlayer p = EraThreeTestKit.suited(h, suit);
			Mob zombie = mob(h, EntityType.ZOMBIE, p, 0, 4);
			h.assertTrue(lock(p, zombie) == zombie && IronManHighlight.outlines(p, zombie), suit + ": locked and outlined with the helmet on");
			if (HulkbusterParts.wearing(p)) {
				EraThreeTestKit.breakParts(p, HulkbusterParts.HEAD);
				h.assertTrue(lock(p, zombie) == null && !IronManHighlight.outlines(p, zombie), suit + ": nothing with its head destroyed");
			} else {
				p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, true);
				h.assertFalse(IronManFaceplate.displayUp(p), suit + ": open");
				h.assertTrue(lock(p, zombie) == null && !IronManHighlight.outlines(p, zombie), suit + ": nothing while it is open");
				p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
				h.assertTrue(lock(p, zombie) == zombie && IronManHighlight.outlines(p, zombie), suit + ": back when it shuts");
				p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
				h.assertTrue(lock(p, zombie) == null && !IronManHighlight.outlines(p, zombie), suit + ": nothing without it");
			}
			zombie.discard();
			EraThreeTestKit.leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void presetsStepAndSwitchesMakeCustom(GameTestHelper h) {
		int now = IronManTargetFilter.DEFAULT;
		Preset[] order = { Preset.HOSTILE_PLAYERS, Preset.EVERYTHING, Preset.OFF, Preset.HOSTILE };
		for (Preset next : order) {
			now = IronManTargetFilter.flick(now, 1);
			h.assertTrue(IronManTargetFilter.preset(now) == next, "then " + next + " (Custom only once it has a tick)");
		}
		now = IronManTargetFilter.toggle(now, Group.ANIMALS);
		h.assertTrue(IronManTargetFilter.preset(now) == Preset.CUSTOM && IronManTargetFilter.mask(now) == (Group.HOSTILE.bit | Group.ANIMALS.bit),
				"a switch keeps what was on and makes it Custom");
		now = IronManTargetFilter.choose(now, Preset.EVERYTHING);
		h.assertTrue(IronManTargetFilter.preset(IronManTargetFilter.flick(now, 1)) == Preset.CUSTOM, "own ticks are kept and can be flicked to");
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		IronManTargetFilter.set(p, Integer.MAX_VALUE);
		h.assertTrue(IronManTargetFilter.packed(p) >= 0 && IronManTargetFilter.packed(p) < 256, "nonsense from a client is cut to size");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}
}
