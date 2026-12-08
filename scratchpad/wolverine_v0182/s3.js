const ed = require('./ed.js'); const fs = require('fs'); const M = 'src/main/java/com/projecthero/mod/', W = M + 'wolverine/';
ed(W + 'Wolverine.java', [
['		WolverineFocus.forget(player);\n		WolverineTrack.stop(player);\n		if', '		WolverineAbilities.unlock(player.getUUID());\n		WolverineFocus.forget(player);\n		WolverineTrack.stop(player);\n		if'],
['		WolverineScheduler.clear(player.getUUID());\n		WolverineState s = state(player).copy();\n', '		WolverineScheduler.clear(player.getUUID());\n		WolverineFocus.forget(player);\n		WolverineTrack.stop(player);\n		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.release(player);\n		WolverineState s = state(player).copy();\n'],
['		clearTransient(player);\n		if (state(player).rageMeter', '		clearTransient(player);\n		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.release(player);\n		if (state(player).revamp.chamber().active()) {\n			revamp(player, r -> r.run(WolverineState.ChamberRun.NONE)); // dead is dead, however it happened\n		}\n		if (state(player).rageMeter'],
['	public static void toggleClaws(ServerPlayer player) {\n		WolverineState s = state(player);\n		if (!s.hasPower) {', '	public static void toggleClaws(ServerPlayer player) {\n		WolverineState s = state(player);\n		if (!s.hasPower || inChamber(player)) {'],
['{@link #bondAdamantium}', '{@link WolverineRuns#bond}'],
]);
ed(W + 'WolverineSense.java', [['		if (!Wolverine.hasPower(player)) {', '		if (!Wolverine.hasPower(player) || Wolverine.inChamber(player)) {']]);
fs.unlinkSync(W + 'item/AdamantiumSerumItem.java');
fs.writeFileSync(W + 'item/BoneClawSerumItem.java', `package com.projecthero.mod.wolverine.item;

import java.util.List;

import com.projecthero.mod.wolverine.Wolverine;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** v0.18.2: the way to become Wolverine. Anyone can use it; it grants the power with bone claws ({@link Wolverine#grant}). */
public class BoneClawSerumItem extends Item {
	public BoneClawSerumItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.success(held);
		}
		if (Wolverine.hasPower(sp)) {
			sp.displayClientMessage(Component.translatable("message.projecthero.bone_claw_serum.already").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(held);
		}
		if (!Wolverine.grant(sp, false)) {
			return InteractionResultHolder.fail(held); // unique powers: refused with its own message, the serum is kept
		}
		held.consume(1, sp);
		return InteractionResultHolder.success(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.bone_claw_serum.desc1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.bone_claw_serum.desc2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
`);
fs.writeFileSync(W + 'item/LiquidAdamantiumItem.java', `package com.projecthero.mod.wolverine.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.2: Liquid Adamantium, used up by one successful run of the Adamantium Chamber. It was the Adamantium Serum and keeps that id. */
public class LiquidAdamantiumItem extends Item {
	public LiquidAdamantiumItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.adamantium_serum.desc1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.adamantium_serum.desc2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
`);
ed(W + 'item/WolverineItems.java', [
['	public static Item ADAMANTIUM_SERUM;\n', '	public static Item BONE_CLAW_SERUM;\n	/** Liquid Adamantium ({@link LiquidAdamantiumItem}). */\n	public static Item ADAMANTIUM_SERUM;\n'],
['		ADAMANTIUM_SERUM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("adamantium_serum"),\n				new AdamantiumSerumItem(new Item.Properties().rarity(Rarity.EPIC)));\n', `		BONE_CLAW_SERUM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("bone_claw_serum"),
				new BoneClawSerumItem(new Item.Properties().rarity(Rarity.RARE)));
		ADAMANTIUM_SERUM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("adamantium_serum"),
				new LiquidAdamantiumItem(new Item.Properties().rarity(Rarity.EPIC)));
		com.projecthero.mod.wolverine.chamber.AdamantiumChamber.initialize();
`],
['		output.accept(ADAMANTIUM_SERUM);\n', '		output.accept(BONE_CLAW_SERUM);\n		output.accept(ADAMANTIUM_SERUM);\n		output.accept(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ITEM);\n'],
]);
ed(M + 'network/WolverineActionPayload.java', [['		BLOCK_STOP\n', `		BLOCK_STOP,
		/** v0.18.2: N held down -- start Focus. */
		FOCUS_START,
		/** N let go. */
		FOCUS_STOP,
		/** v0.18.2: Shift+N. */
		SCENT_TRACK
`]]);
ed(M + 'network/ModNetworking.java', [
['		PayloadTypeRegistry.playC2S().register(WolverineActionPayload.TYPE, WolverineActionPayload.CODEC);\n', '		PayloadTypeRegistry.playC2S().register(WolverineActionPayload.TYPE, WolverineActionPayload.CODEC);\n		PayloadTypeRegistry.playS2C().register(WolverineTrackPayload.TYPE, WolverineTrackPayload.CODEC);\n'],
['				com.projecthero.mod.wolverine.Wolverine.toggleClaws(context.player());\n', `				com.projecthero.mod.wolverine.Wolverine.toggleClaws(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.FOCUS_START) {
				com.projecthero.mod.wolverine.WolverineFocus.start(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.FOCUS_STOP) {
				com.projecthero.mod.wolverine.WolverineFocus.stop(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.SCENT_TRACK) {
				com.projecthero.mod.wolverine.WolverineTrack.start(context.player());
`]]);
ed(M + 'hero/PowerGrants.java', [[/			case "wolverine" -> \{[\s\S]*?(?=			case "titan_shifter")/, `			case "wolverine" -> {
				// v0.18.2: the admin command (allowWipe) gives adamantium claws; a random serum gives the bone tier, so the Chamber is still to come
				boolean ok = com.projecthero.mod.wolverine.Wolverine.grant(target, allowWipe);
				return new Result(ok, Component.literal(ok ? "Made " + name + " Wolverine (" + (allowWipe ? "adamantium" : "bone") + " claws)"
						: name + " is already Wolverine"));
			}
`]]);
ed(M + 'command/WolverineCommand.java', [
[' * Admin / testing commands for Wolverine: {@code /wolverine power grant|revoke [player] | claws deploy|retract\n * | status}. Op 2. Survival route: own Super Regeneration, craft an Adamantium Serum, use it.', ' * Admin / testing commands for Wolverine: {@code /wolverine power grant [player] [bone|adamantium] | power revoke [player] |\n * tier bone|adamantium [player] | claws deploy|retract | status}. Op 2. A plain grant gives adamantium. Survival route: a Bone Claw Serum,\n * then the Adamantium Chamber.'],
['								.executes(c -> grant(c, self(c)))\n								.then(Commands.argument("player", EntityArgument.player())\n										.executes(c -> grant(c, EntityArgument.getPlayer(c, "player")))))', `								.executes(c -> grant(c, self(c), true))
								.then(Commands.literal("bone").executes(c -> grant(c, self(c), false)))
								.then(Commands.literal("adamantium").executes(c -> grant(c, self(c), true)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true))
										.then(Commands.literal("bone").executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), false)))
										.then(Commands.literal("adamantium").executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true)))))`],
['				.then(Commands.literal("claws")\n', `				.then(Commands.literal("tier")
						.then(tier("bone", false))
						.then(tier("adamantium", true)))
				.then(Commands.literal("claws")
`],
[/	\/\*\* Grant = give Super[\s\S]*?(?=	private static int revoke)/, `	private static LiteralArgumentBuilder<CommandSourceStack> tier(String name, boolean adamantium) {
		return Commands.literal(name).executes(c -> setTier(c, self(c), adamantium))
				.then(Commands.argument("player", EntityArgument.player()).executes(c -> setTier(c, EntityArgument.getPlayer(c, "player"), adamantium)));
	}

	private static int setTier(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean adamantium) {
		String name = target.getGameProfile().getName();
		if (!Wolverine.setTier(target, adamantium)) {
			c.getSource().sendFailure(Component.literal(name + (Wolverine.hasPower(target) ? " already has those claws" : " is not Wolverine")));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Gave " + name + (adamantium ? " adamantium claws" : " bone claws")), true);
		return 1;
	}

	public static int grant(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean adamantium) {
		String name = target.getGameProfile().getName();
		if (!Wolverine.grant(target, adamantium)) {
			c.getSource().sendFailure(Component.literal(name + (Wolverine.hasPower(target) ? " is already Wolverine" : " could not become Wolverine")));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Made " + name + " Wolverine with " + (adamantium ? "adamantium" : "bone") + " claws"), true);
		return 1;
	}

`],
['" claws=" + s.clawsOut', '" tier=" + (s.adamantium() ? "adamantium" : "bone") + " claws=" + s.clawsOut'],
['" surgeReady="', '" nextSurge=" + (int) com.projecthero.mod.wolverine.WolverinePassives.surgeCost(s) + " surgeReady="'],
[/import com\.projecthero\.mod\.hero\.(ExperimentalPowers|Power|Powers);\n/g, ''],
]);
ed(M + 'ProjectHeroMod.java', [['			if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {\n				// Max Steel: dying while unsuited', '			// v0.18.2: nothing talks its way out of the Adamantium Chamber (the Symbiote included)\n			if (source.is(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ADAMANTIUM_POISONING)) {\n				return true;\n			}\n			if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {\n				// Max Steel: dying while unsuited']]);
ed('src/main/resources/projecthero.mixins.json', [['		"BifrostFlightKickMixin",\n', '		"BifrostFlightKickMixin",\n		"WolverineArmourPierceMixin",\n']]);
const D = 'src/main/resources/data/'; const w = (f, o) => { fs.mkdirSync(require('path').dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
for (const t of ['bypasses_armor', 'bypasses_effects', 'bypasses_enchantments', 'bypasses_invulnerability', 'bypasses_resistance', 'bypasses_shield', 'no_knockback'])
	ed(D + 'minecraft/tags/damage_type/' + t + '.json', [['"projecthero:bled_out"', '"projecthero:bled_out",\n    "projecthero:adamantium_poisoning"']]);
w(D + 'projecthero/damage_type/adamantium_poisoning.json', { message_id: 'projecthero.adamantium_poisoning', scaling: 'never', exhaustion: 0 });
const item = (i) => ({ item: 'minecraft:' + i });
w(D + 'projecthero/recipe/bone_claw_serum.json', { type: 'minecraft:crafting_shaped', category: 'misc', pattern: ['BTB', 'TAT', 'BTB'], key: { B: item('bone_block'), T: item('ghast_tear'), A: item('golden_apple') }, result: { id: 'projecthero:bone_claw_serum', count: 1 } });
w(D + 'projecthero/recipe/adamantium_chamber.json', { type: 'minecraft:crafting_shaped', category: 'misc', pattern: ['IGI', 'RCR', 'IFI'], key: { I: item('iron_block'), G: item('glass'), R: item('lightning_rod'), C: item('cauldron'), F: item('blast_furnace') }, result: { id: 'projecthero:adamantium_chamber', count: 1 } });
