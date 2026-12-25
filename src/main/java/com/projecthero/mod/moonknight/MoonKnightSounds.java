package com.projecthero.mod.moonknight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** v0.18.11: what the suit-up sounds like, beat by beat on its own clock ({@link MoonKnightTransform#scene}), so it keeps time at any speed. */
final class MoonKnightSounds {
	private record Beat(float at, SoundEvent sound, float volume, float pitch) {
	}

	private static final Beat[] MARC = {
			new Beat(0f, SoundEvents.BEACON_AMBIENT, 0.9f, 0.55f), new Beat(0f, SoundEvents.WOOL_BREAK, 0.8f, 0.6f),
			new Beat(3f, SoundEvents.PHANTOM_FLAP, 0.45f, 1.5f), new Beat(6f, SoundEvents.WOOL_PLACE, 0.8f, 1.1f),
			new Beat(9f, SoundEvents.PHANTOM_FLAP, 0.4f, 1.75f), new Beat(11f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.8f),
			new Beat(14f, SoundEvents.WOOL_PLACE, 0.8f, 1.3f), new Beat(17f, SoundEvents.PHANTOM_FLAP, 0.4f, 1.9f),
			new Beat(20f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.95f), new Beat(24f, SoundEvents.WOOL_PLACE, 0.7f, 1.5f),
			new Beat(27f, SoundEvents.LEASH_KNOT_PLACE, 1f, 1.1f),
			new Beat(29f, SoundEvents.BEACON_POWER_SELECT, 0.3f, 0.6f), new Beat(33f, SoundEvents.DEEPSLATE_PLACE, 0.7f, 1.1f),
			new Beat(37f, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 1f), new Beat(41f, SoundEvents.DEEPSLATE_PLACE, 0.7f, 0.8f),
			new Beat(44f, SoundEvents.ENDER_DRAGON_FLAP, 0.35f, 1.35f), new Beat(49f, SoundEvents.PHANTOM_FLAP, 0.6f, 0.8f),
			new Beat(53f, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f), new Beat(54f, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.4f) };
	private static final Beat[] STEVEN = {
			new Beat(0f, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.7f), new Beat(2f, SoundEvents.WOOL_PLACE, 0.4f, 1.5f),
			new Beat(8f, SoundEvents.WOOL_PLACE, 0.4f, 1.65f), new Beat(14f, SoundEvents.WOOL_PLACE, 0.4f, 1.8f),
			new Beat(20f, SoundEvents.WOOL_PLACE, 0.4f, 1.95f), new Beat(29f, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.8f, 1.1f),
			new Beat(36f, SoundEvents.TRIPWIRE_CLICK_ON, 0.35f, 1.6f), new Beat(39f, SoundEvents.TRIPWIRE_CLICK_ON, 0.35f, 1.7f),
			new Beat(42f, SoundEvents.TRIPWIRE_CLICK_ON, 0.35f, 1.8f), new Beat(47f, SoundEvents.LEASH_KNOT_PLACE, 0.6f, 1.5f),
			new Beat(53f, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.2f) };
	private static final Beat[] JAKE = {
			new Beat(0f, SoundEvents.WOOL_BREAK, 1f, 0.5f), new Beat(2f, SoundEvents.PHANTOM_FLAP, 0.6f, 1.1f),
			new Beat(5f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.6f), new Beat(9f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.7f),
			new Beat(13f, SoundEvents.PHANTOM_FLAP, 0.6f, 1.2f), new Beat(17f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.65f),
			new Beat(22f, SoundEvents.LEASH_KNOT_PLACE, 1f, 0.8f), new Beat(29f, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.6f),
			new Beat(36f, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.75f), new Beat(44f, SoundEvents.ENDER_DRAGON_FLAP, 0.45f, 1.1f),
			new Beat(52f, SoundEvents.WOOL_PLACE, 1f, 0.6f), new Beat(54f, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.7f) };

	private MoonKnightSounds() {
	}

	/** Everything between {@code from} (left out) and {@code to}, in either direction. */
	static void play(ServerPlayer player, float from, float to) {
		if (from == to) {
			return;
		}
		Beat[] beats = switch (MoonKnight.alter(player)) {
			case STEVEN -> STEVEN;
			case JAKE -> JAKE;
			default -> MARC;
		};
		boolean back = to < from;
		for (Beat b : beats) {
			if (back ? b.at < from && b.at >= to : b.at > from && b.at <= to) {
				player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), b.sound, SoundSource.PLAYERS, b.volume * (back ? 0.7f : 1f), b.pitch * (back ? 0.88f : 1f));
			}
		}
	}
}
