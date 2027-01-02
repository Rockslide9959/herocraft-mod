package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.symbiote.Symbiote;
import com.projecthero.mod.symbiote.SymbioteState;
import com.projecthero.mod.symbiote.SymbioteSuitUps;
import com.projecthero.mod.symbiote.SymbioteTransform;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;

/**
 * v0.18.12: three suit-ups, a random one each time ({@link SymbioteSuitUps}). In all of them the suit covers a normal-sized host, who only
 * bulks up once the jaw has torn open, and taking it off deflates first. The clock is set directly (no waiting), so the tests do not
 * depend on how fast the server ticks.
 */
public class SymbioteSuitUpGameTests implements FabricGameTest {
	private static ServerPlayer host(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		Symbiote.grant(player);
		return player;
	}

	/** Puts the running transform clock at {@code ticks} and runs one Symbiote tick. */
	private static void at(ServerPlayer p, int ticks) {
		Symbiote.state(p).transformStartTick = p.level().getGameTime() - ticks;
		Symbiote.tick(p);
	}

	private static void press(ServerPlayer p) {
		Symbiote.state(p).toggleReadyAt = 0L;
		Symbiote.toggle(p);
	}

	private static double scale(ServerPlayer p) {
		return p.getAttributeValue(Attributes.SCALE);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void randomButNeverThreeInARow(GameTestHelper helper) {
		RandomSource random = RandomSource.create(1812L);
		SymbioteSuitUps.Look look = SymbioteSuitUps.Look.NONE;
		int[] count = new int[SymbioteSuitUps.COUNT];
		int twice = 0, a = -1, b = -1;
		for (int i = 0; i < 9000; i++) {
			look = SymbioteSuitUps.pick(look, random, false);
			int s = look.style();
			helper.assertTrue(!(s == a && s == b), "the same suit-up three times in a row at pick " + i);
			twice += s == a ? 1 : 0;
			b = a;
			a = s;
			count[s]++;
		}
		for (int i = 0; i < count.length; i++) {
			helper.assertTrue(count[i] > 2700 && count[i] < 3300, "equal chances: suit-up " + i + " came " + count[i] + " of 9000 times");
		}
		helper.assertTrue(twice > 1500, "twice in a row does happen: " + twice);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hostKeepsItsSizeUntilTheJawOpens(GameTestHelper helper) {
		ServerPlayer p = host(helper);
		for (int style = 0; style < SymbioteSuitUps.COUNT; style++) {
			press(p);
			SymbioteState s = Symbiote.state(p);
			// whatever was picked: play this one
			p.setAttached(ModAttachments.SYMBIOTE_SUIT_UP, new SymbioteSuitUps.Look(style, 1, 0f, false));
			s.transformDurationTicks = SymbioteSuitUps.ticks(style);
			String at = " (suit-up " + style + ")";
			helper.assertTrue(s.active && s.transformDir == SymbioteState.DIR_UP, "the suit counts as on from the first tick" + at);
			int jaw = Math.round(SymbioteSuitUps.jawAt(style) * 20);
			for (int t : new int[] { 5, 30, 60, jaw }) {
				at(p, t);
				helper.assertTrue(Math.abs(scale(p) - 1.0) < 1e-3, "normal size at tick " + t + at + ", scale " + scale(p));
			}
			at(p, jaw + 6);
			helper.assertTrue(scale(p) > 1.05 && scale(p) < 1.5, "bulking up after the jaw" + at + ", scale " + scale(p));
			at(p, 10_000);
			helper.assertTrue(Symbiote.state(p).transformDir == SymbioteState.DIR_IDLE && Symbiote.state(p).active, "the suit settles on" + at);
			Symbiote.tick(p);
			helper.assertTrue(Math.abs(scale(p) - 1.5) < 0.01, "full size with the suit on" + at + ", scale " + scale(p));
			press(p);
			s = Symbiote.state(p);
			helper.assertTrue(s.transformDir == SymbioteState.DIR_DOWN && s.transformDurationTicks == Symbiote.RETRACT_TICKS
					&& Symbiote.RETRACT_TICKS == 36, "every suit-down takes 36 ticks" + at);
			helper.assertTrue(SymbioteSuitUps.look(p).style() == style, "the suit-down is the suit-up that was played" + at);
			at(p, 4);
			helper.assertTrue(scale(p) < 1.5 && scale(p) > 1.0, "deflating as it starts to come off" + at + ", scale " + scale(p));
			for (int t : new int[] { 9, 18, 32 }) {
				at(p, t);
				helper.assertTrue(Math.abs(scale(p) - 1.0) < 1e-3, "normal size at tick " + t + " of the retract" + at + ", scale " + scale(p));
			}
			at(p, 10_000);
			helper.assertTrue(!Symbiote.state(p).active && !SymbioteTransform.isAnimating(Symbiote.state(p)), "the suit is off" + at);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void keysAnswerAfterThreeSeconds(GameTestHelper helper) {
		ServerPlayer p = host(helper);
		press(p);
		at(p, SymbioteSuitUps.READY_TICKS - 1);
		press(p);
		helper.assertTrue(Symbiote.state(p).transformDir == SymbioteState.DIR_UP, "H does nothing in the first 3 seconds");
		at(p, SymbioteSuitUps.READY_TICKS);
		SymbioteSuitUps.Look look = SymbioteSuitUps.look(p);
		press(p);
		SymbioteState s = Symbiote.state(p);
		helper.assertTrue(s.transformDir == SymbioteState.DIR_DOWN, "H takes the suit off again after 3 seconds, as before");
		// cut short: it runs back from where it had got to, without a jump
		float was = SymbioteSuitUps.READY_TICKS / 20f, now = SymbioteSuitUps.filmTime(s, SymbioteSuitUps.look(p), s.transformStartTick);
		helper.assertTrue(Math.abs(now - was) < 0.06f, "the suit-down starts where the suit-up was: " + was + " s, got " + now);
		helper.assertTrue(SymbioteSuitUps.look(p).style() == look.style(), "and is the same one");
		float last = now;
		for (int t = 1; t <= Symbiote.RETRACT_TICKS; t++) {
			float f = SymbioteSuitUps.filmTime(s, SymbioteSuitUps.look(p), s.transformStartTick + t);
			helper.assertTrue(f <= last && last - f < 0.25f, "it runs back smoothly at tick " + t + ": " + last + " to " + f);
			last = f;
		}
		helper.assertTrue(last < 1e-3f, "all the way to bare: " + last);
		helper.succeed();
	}
}
