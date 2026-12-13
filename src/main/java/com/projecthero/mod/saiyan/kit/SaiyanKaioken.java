package com.projecthero.mod.saiyan.kit;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.5 Kaioken rework (user: "build the kaioken rework please"). Kaioken is one form, entered at x2; its step is the form itself
 * ({@link SaiyanForm#KAIOKEN_STEPS}: x2, x3, x4, x10, x20). <b>Z tapped</b> raises it a step and fires the Kaioken Attack (the 10-block red
 * streak, {@link SaiyanKitSignature#kaiokenAttack}) at the new step's Power, 1 s cooldown; at x20 it only fires. A locked step says
 * what it still needs. v0.18.7 (user-approved): Z held is the Kaioken Burst now, so stepping down moved to the form wheel (hold H: every
 * lower step is on it, {@code SaiyanForms.wheel}); Shift+H still powers down. The Kaioken Kamehameha is hold G. Step changes are free.
 */
public final class SaiyanKaioken {
	/** When Z went down, until it is let go or held long enough to step down. Player ids only: no worlds or entities. */
	private static final Map<UUID, Long> PRESSED = new ConcurrentHashMap<>();

	private SaiyanKaioken() {
	}

	public static void clearSessionState() {
		PRESSED.clear();
	}

	public static void forget(UUID id) {
		PRESSED.remove(id);
	}

	/** Z down or up in Kaioken. */
	static void press(ServerPlayer p, boolean down) {
		UUID id = p.getUUID();
		if (Saiyan.form(p).line != SaiyanForm.Line.KAIOKEN || !p.isAlive() || p.isSpectator()) {
			PRESSED.remove(id);
			return;
		}
		if (down) {
			PRESSED.put(id, p.level().getGameTime());
			return;
		}
		if (PRESSED.remove(id) != null) {
			raise(p); // v0.18.7: any press and release raises (the key manager sends only taps here; a hold is the Kaioken Burst)
		}
	}

	/** Every tick. v0.18.7: holding Z no longer steps down (that is the Kaioken Burst); a stale press is dropped outside Kaioken. */
	static void tick(ServerPlayer p) {
		if (PRESSED.containsKey(p.getUUID()) && Saiyan.form(p).line != SaiyanForm.Line.KAIOKEN) {
			PRESSED.remove(p.getUUID());
		}
	}

	/** The step above {@code f} (null at x20 or outside Kaioken). */
	public static SaiyanForm above(SaiyanForm f) {
		int l = f.kaiokenLevel();
		return l <= 0 || l >= SaiyanForm.KAIOKEN_STEPS.length ? null : SaiyanForm.KAIOKEN_STEPS[l];
	}

	/** The step below {@code f} (null at x2 or outside Kaioken). */
	public static SaiyanForm below(SaiyanForm f) {
		int l = f.kaiokenLevel();
		return l <= 1 ? null : SaiyanForm.KAIOKEN_STEPS[l - 2];
	}

	/** Z tapped: up a step (if it is open) and the Kaioken Attack. False when nothing happened. */
	public static boolean raise(ServerPlayer p) {
		SaiyanForm f = Saiyan.form(p);
		if (f.line != SaiyanForm.Line.KAIOKEN || SaiyanKit.busy(p)) {
			return false;
		}
		int cd = SaiyanKit.cooldownRemaining(p, SaiyanKitSignature.KAIOKEN_RAISE);
		if (cd > 0) {
			SaiyanKit.say(p, "message.projecthero.saiyan.kit.cooldown", Component.translatable("projecthero.saiyan.ability." + SaiyanKitSignature.KAIOKEN_RAISE),
					String.format(Locale.ROOT, "%.1f", cd / 20.0f));
			return false;
		}
		SaiyanForm up = above(f);
		if (up != null && !SaiyanForms.unlocked(p, up)) {
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.kaioken.locked", Component.translatable(up.nameKey()),
					SaiyanForms.requirement(p, up)).withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		if (up != null) {
			SaiyanForms.set(p, up);
			p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SaiyanSounds.TRANSFORM_BURST, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f,
					1.05f + 0.06f * up.kaiokenLevel());
			p.serverLevel().sendParticles(Saiyan.dust(up.auraColor, 2.0f), p.getX(), p.getY() + 1.0, p.getZ(), 16 + 6 * up.kaiokenLevel(), 0.6, 1.0, 0.6, 0.0);
			p.displayClientMessage(Component.translatable(up.nameKey()).withStyle(s -> s.withColor(up.auraColor & 0xFFFFFF).withBold(true)), true);
		}
		SaiyanKitSignature.kaiokenAttack(p, SaiyanKitSignature.KAIOKEN_RAISE);
		return true;
	}

	/** Down a step, no attack (v0.18.7: no key does this any more; the form wheel picks a lower step through SaiyanForms.enter). */
	public static boolean lower(ServerPlayer p) {
		SaiyanForm down = below(Saiyan.form(p));
		if (down == null) {
			return false;
		}
		SaiyanForms.set(p, down);
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SaiyanSounds.POWER_DOWN, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.2f);
		p.displayClientMessage(Component.translatable(down.nameKey()).withStyle(s -> s.withColor(down.auraColor & 0xFFFFFF)), true);
		return true;
	}
}
