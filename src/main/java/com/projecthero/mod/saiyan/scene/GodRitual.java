package com.projecthero.mod.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.*;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanSounds;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Super Saiyan God ritual. Right-clicking a Ritual Beacon ({@link #tryStart}) needs {@link #HELPERS} helpers within
 * {@link #RANGE} blocks of it -- other players and tamed pets, any mix, the Saiyan doing it not counted -- and the gate in
 * {@link SaiyanUnlocks#canStartGodRitual}. A failed try uses nothing up and shows the ring and who counted ({@link RitualRingPayload}).
 * Then the 45 s cutscene ({@link SaiyanScenes#GOD}) plays: Super Saiyan at shot 5, God at shot 8, God unlocked for good at the end.
 * Helpers may walk away once it has started; logging out or dying mid-way unlocks nothing and costs nothing (the form goes back), so it
 * can simply be done again. The beacon stays.
 */
public final class GodRitual {
	public static final int HELPERS = 5;
	public static final double RANGE = 20.0;
	public static final int RING_TICKS = 100;

	public enum Result {
		STARTED, NOT_SAIYAN, NOT_READY, ALREADY_GOD, TOO_FEW, BUSY
	}

	private GodRitual() {
	}

	/** Players and tamed pets (anyone's) within {@link #RANGE} of the beacon's centre, {@code saiyan} not counted. */
	public static List<LivingEntity> helpers(ServerLevel level, BlockPos beacon, Player saiyan) {
		Vec3 c = Vec3.atCenterOf(beacon);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(RANGE), e -> e != saiyan && e.isAlive())) {
			if (e.distanceToSqr(c) > RANGE * RANGE) {
				continue;
			}
			boolean helper = e instanceof Player o ? !o.isSpectator() : e instanceof TamableAnimal pet ? pet.isTame() : e instanceof AbstractHorse h && h.isTamed();
			if (helper) {
				out.add(e);
			}
		}
		return out;
	}

	/** A right-click on the Ritual Beacon at {@code beacon}. Says why when it can't start. */
	public static Result tryStart(ServerPlayer p, BlockPos beacon) {
		if (Cinematics.playing(p)) {
			return Result.BUSY;
		}
		if (!Saiyan.hasPower(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ritual_beacon.not_saiyan").withStyle(ChatFormatting.GRAY), true);
			return Result.NOT_SAIYAN;
		}
		if (SaiyanUnlocks.isGod(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ritual_beacon.already_god").withStyle(ChatFormatting.GOLD), true);
			return Result.ALREADY_GOD;
		}
		if (!SaiyanUnlocks.canStartGodRitual(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ritual_beacon.not_ready").withStyle(ChatFormatting.GRAY), true);
			return Result.NOT_READY;
		}
		List<LivingEntity> helpers = helpers(p.serverLevel(), beacon, p);
		if (helpers.size() < HELPERS) {
			p.displayClientMessage(Component.translatable("message.projecthero.ritual_beacon.too_few", HELPERS, helpers.size(), HELPERS)
					.withStyle(ChatFormatting.GOLD), true);
			if (ServerPlayNetworking.canSend(p, RitualRingPayload.TYPE)) {
				ServerPlayNetworking.send(p, new RitualRingPayload(beacon, RING_TICKS, helpers.stream().mapToInt(LivingEntity::getId).toArray()));
			}
			return Result.TOO_FEW;
		}
		return play(p, Vec3.atBottomCenterOf(beacon).add(0, 1.0, 0), helpers, null) ? Result.STARTED : Result.BUSY;
	}

	/**
	 * Plays the ritual for {@code p}: {@code focus} is where the gold beam goes up (the beacon's top), {@code helpers} send their light
	 * (may be empty: the test command). {@code refund} goes back into their inventory if it is cut short.
	 */
	public static boolean play(ServerPlayer p, Vec3 focus, List<LivingEntity> helpers, ItemStack refund) {
		Vec3 anchor = p.position();
		int[] ids = helpers.stream().limit(32).mapToInt(LivingEntity::getId).toArray();
		SaiyanForm was = Saiyan.form(p);
		return Cinematics.play(p, GOD, anchor, p.getYRot(), focus, 0f, ids, new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer sp, int t) {
				cue(sp, t, was);
			}

			@Override
			public void finish(ServerPlayer sp) {
				SaiyanForms.unlock(sp, SaiyanForms.SSG, SaiyanForm.SSG); // the chat lines confirm it
				SaiyanForms.set(sp, SaiyanForm.SSG);
				Saiyan.setKi(sp, Saiyan.kiMax(sp));
				sound(sp, SaiyanSounds.LAND, 0.7f, 1f);
			}

			@Override
			public void abort(ServerPlayer sp, Cinematics.Reason why) {
				if (sp == null) {
					return;
				}
				// nothing is lost: the form goes back to what it was, a Core comes back
				if (!SaiyanUnlocks.isGod(sp) && Saiyan.form(sp) != was && !Saiyan.form(sp).ape()) {
					SaiyanForms.set(sp, was);
				}
				if (refund != null && !refund.isEmpty() && !sp.getInventory().add(refund.copy())) {
					sp.drop(refund.copy(), false);
				}
			}
		});
	}

	/** The server's beats: sounds for everyone near, and the forms changing. */
	static void cue(ServerPlayer p, int t, SaiyanForm was) {
		if (t % 20 == 0) {
			Saiyan.setKi(p, Math.max(Saiyan.ki(p), Saiyan.kiMax(p) * 0.9f)); // the ritual feeds him: no form runs dry mid-scene
		}
		// v0.18.5: the whole soundtrack is the client's (SceneScore plays god_score.ogg in step with the scene)
		switch (t) {
			case G_SSJ -> {
				SaiyanForm ssj = SaiyanForms.has(p, SaiyanForms.FULL) ? SaiyanForm.SSJ_FULL : SaiyanForm.SSJ;
				if (Saiyan.form(p) != ssj) {
					SaiyanForms.set(p, ssj);
				}
				SaiyanForms.burst(p, ssj, false); // the score has the hit
			}
			case G_CHANGE -> SaiyanForms.set(p, SaiyanForm.SSG); // the tail eases to crimson
			case G_GOD -> SaiyanKit.shockwave(p, 6f, SaiyanForm.SSG.auraColor & 0xFFFFFF);
			default -> {
			}
		}
	}

	static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
	}

	static void sound(ServerPlayer p, Holder<SoundEvent> e, float vol, float pitch) {
		sound(p, e.value(), vol, pitch);
	}

	/** The beacon block's item, for the Guidebook and the tests. */
	public static ItemStack beaconStack() {
		return new ItemStack(SaiyanItems.RITUAL_BEACON_ITEM);
	}
}
