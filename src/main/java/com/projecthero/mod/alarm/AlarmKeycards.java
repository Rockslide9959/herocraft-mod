package com.projecthero.mod.alarm;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.alarm.block.BlastDoorBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * The <b>Keycard</b> (v0.17.7; v0.18.7: a plain key-and-door, no alarm). One per guarded place, carried by its Captain
 * and dropped on death. The card remembers the place it came from -- {@code Place} (a {@link GuardedPlaces} id) and
 * {@code Box} (the structure's bounding box, or {@link #LOOSE_REACH} round the Captain's post for places built without a
 * structure start) -- and using it on a locked Blast Door inside that box unlocks and opens the whole door. Another
 * place's card is refused. A card with no data (creative) opens any door. v0.17.7 cards ({@code ZoneId} + {@code X} /
 * {@code Z}) still open doors within {@link #LEGACY_REACH} of their place's centre.
 */
public final class AlarmKeycards {
	public static Item KEYCARD;

	/** Half-size of a card's box when the Captain was not standing in a registered structure. */
	public static final int LOOSE_REACH = 64;
	/** v0.17.7 cards (zone ids): doors within this many blocks (horizontal) of the card's X / Z. */
	public static final int LEGACY_REACH = 64;
	/** Slack round a card's box. */
	static final int BOX_PAD = 4;

	private AlarmKeycards() {
	}

	public static void initialize() {
		KEYCARD = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("keycard")),
				new KeycardItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	}

	public static boolean isKeycard(ItemStack stack) {
		return stack.is(KEYCARD);
	}

	/** A place a block or mob stands in: its {@link GuardedPlaces} id (may be "") and box. */
	public record PlaceBox(String place, BoundingBox box) {
	}

	/** The registered guarded structure containing {@code pos} (smallest box wins), or null. */
	public static PlaceBox placeAt(ServerLevel level, BlockPos pos) {
		var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		PlaceBox best = null;
		long bestVol = Long.MAX_VALUE;
		for (Map.Entry<ResourceLocation, String> e : GuardedPlaces.structures().entrySet()) {
			Structure s = reg.get(e.getKey());
			if (s == null) {
				continue;
			}
			StructureStart st = level.structureManager().getStructureAt(pos, s);
			if (st == null || !st.isValid()) {
				continue;
			}
			BoundingBox b = st.getBoundingBox();
			long vol = (long) b.getXSpan() * b.getYSpan() * b.getZSpan();
			if (vol < bestVol) {
				bestVol = vol;
				best = new PlaceBox(e.getValue(), b);
			}
		}
		return best;
	}

	/** A keycard for the place {@code place} with the box {@code box}. */
	public static ItemStack create(String place, BoundingBox box) {
		ItemStack s = new ItemStack(KEYCARD);
		CompoundTag t = new CompoundTag();
		t.putString("Place", place == null ? "" : place);
		t.putIntArray("Box", new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() });
		BlockPos c = box.getCenter();
		t.putInt("X", c.getX());
		t.putInt("Z", c.getZ());
		CustomData.set(DataComponents.CUSTOM_DATA, s, t);
		return s;
	}

	/** A keycard for wherever {@code pos} is (its structure, else {@link #LOOSE_REACH} round it). */
	public static ItemStack createFor(ServerLevel level, BlockPos pos) {
		PlaceBox pb = placeAt(level, pos);
		if (pb != null) {
			return create(pb.place(), pb.box());
		}
		return create("", new BoundingBox(pos.getX() - LOOSE_REACH, pos.getY() - 48, pos.getZ() - LOOSE_REACH,
				pos.getX() + LOOSE_REACH, pos.getY() + 48, pos.getZ() + LOOSE_REACH));
	}

	/** True if {@code card} opens a door at {@code pos}. */
	public static boolean opens(ItemStack card, BlockPos pos) {
		CustomData d = card.get(DataComponents.CUSTOM_DATA);
		if (d == null) {
			return true; // blank master card
		}
		CompoundTag t = d.copyTag();
		if (t.contains("Box")) {
			int[] b = t.getIntArray("Box");
			if (b.length == 6) {
				return pos.getX() >= b[0] - BOX_PAD && pos.getY() >= b[1] - BOX_PAD && pos.getZ() >= b[2] - BOX_PAD
						&& pos.getX() <= b[3] + BOX_PAD && pos.getY() <= b[4] + BOX_PAD && pos.getZ() <= b[5] + BOX_PAD;
			}
		}
		if (t.contains("X") && t.contains("Z")) {
			double dx = pos.getX() - t.getInt("X");
			double dz = pos.getZ() - t.getInt("Z");
			return dx * dx + dz * dz <= (double) LEGACY_REACH * LEGACY_REACH;
		}
		return true;
	}

	/** Right-click a Blast Door with a keycard. */
	public static void useOnDoor(ServerLevel level, BlockPos pos, ItemStack card, ServerPlayer player) {
		if (!opens(card, pos)) {
			player.displayClientMessage(Component.translatable("item.projecthero.keycard.wrong").withStyle(ChatFormatting.RED), true);
			level.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 0.8f);
			return;
		}
		if (BlastDoorBlock.openAll(level, pos)) {
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, 1.6f);
			player.displayClientMessage(Component.translatable("item.projecthero.keycard.opened").withStyle(ChatFormatting.GREEN), true);
		}
	}

	/** Right-click a locked Blast Door with no keycard: say whose card it wants. */
	public static void explainDoor(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
		PlaceBox pb = placeAt(level, pos);
		GuardedPlaces.Place p = pb == null ? null : GuardedPlaces.get(pb.place());
		Component place = p == null ? Component.translatable("projecthero.alarm.place") : p.name();
		player.displayClientMessage(Component.translatable("block.projecthero.blast_door.locked", place).withStyle(ChatFormatting.GRAY), true);
	}

	/** The Captain died: drop this place's keycard once. */
	public static void captainDied(ServerLevel level, Mob captain) {
		if (captain.getTags().contains(AlarmGuards.KEYCARD_DROPPED)) {
			return;
		}
		captain.addTag(AlarmGuards.KEYCARD_DROPPED);
		BlockPos at = captain.hasRestriction() ? captain.getRestrictCenter() : captain.blockPosition();
		PlaceBox pb = placeAt(level, captain.blockPosition());
		if (pb == null && !at.equals(captain.blockPosition())) {
			pb = placeAt(level, at);
		}
		ItemStack card = pb != null ? create(pb.place(), pb.box()) : createFor(level, at);
		captain.spawnAtLocation(card, 0.5f);
		level.playSound(null, captain.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.HOSTILE, 1f, 1.2f);
	}

	/** Tooltip lines (the item class calls this). */
	static void tooltip(ItemStack stack, List<Component> lines, TooltipFlag flag) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		if (d == null || !(d.copyTag().contains("Box") || d.copyTag().contains("ZoneId"))) {
			lines.add(Component.translatable("item.projecthero.keycard.blank").withStyle(ChatFormatting.GRAY));
			return;
		}
		CompoundTag t = d.copyTag();
		GuardedPlaces.Place p = GuardedPlaces.get(t.getString("Place"));
		Component place = p == null ? Component.translatable("projecthero.alarm.place") : p.name();
		lines.add(Component.translatable("item.projecthero.keycard.place", place).withStyle(s -> s.withColor(p == null ? 0xAAAAAA : p.colour())));
		lines.add(Component.translatable("item.projecthero.keycard.near", t.getInt("X"), t.getInt("Z")).withStyle(ChatFormatting.DARK_GRAY));
		lines.add(Component.translatable("item.projecthero.keycard.use").withStyle(ChatFormatting.GRAY));
	}

	/** The keycard item. */
	public static final class KeycardItem extends Item {
		public KeycardItem(Properties props) {
			super(props);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			tooltip(stack, lines, flag);
		}
	}
}
