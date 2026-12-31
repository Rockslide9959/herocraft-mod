package com.projecthero.mod.client.incursion;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.incursion.hold.Hold;
import com.projecthero.mod.incursion.hold.HoldChart;
import com.projecthero.mod.incursion.hold.HoldChart.Note;
import com.projecthero.mod.incursion.hold.HoldPayloads;
import com.projecthero.mod.incursion.hold.HoldRules;
import com.projecthero.mod.incursion.hold.Holding;
import com.projecthero.mod.shangchi.RingSky;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): holding up the other Earth. What to press is written on the screen as soon as it can be done; then four lanes of notes, on the
 * keys the player walks with, and the beat of a heart. The timing is judged here and only the results are sent.
 */
public final class HoldClient {
	/** How far off a hit may be, and a perfect one, in milliseconds; how early a long note may be let go. */
	private static final int WINDOW = 140, PERFECT = 60, EARLY = 220;
	private static final int[] COLOURS = { 0xFF5AD1FF, 0xFFFFD35A, 0xFF7DF08A, 0xFFFF7D9C };
	private static final int LANE = 25, HEIGHT = 150;
	/** How long a note is on its way down, in milliseconds. */
	private static final int RUN = 1700;

	private static HoldChart chart;
	private static int ticks, first, combo, best, beat, rest, thrown, sayAge;
	private static float strength, shown;
	private static final BitSet done = new BitSet();
	private static final boolean[] down = new boolean[HoldChart.LANES];
	private static final Note[] longs = new Note[HoldChart.LANES];
	private static final float[] flash = new float[HoldChart.LANES];
	private static boolean useDown = true, useWas, /** Shang-Chi: not in his hands, his rings are up there */ rings;
	private static String say = "";
	private static CameraType camera;
	private static Vec3 at;
	private static float under, underWas;
	private static HoldRules.Offer offer = HoldRules.Offer.NONE;

	private HoldClient() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(HoldPayloads.State.TYPE, (p, ctx) -> ctx.client().execute(() -> accept(p)));
		ClientPlayNetworking.registerGlobalReceiver(HoldPayloads.Shake.TYPE, (p, ctx) -> ctx.client().execute(() -> IncursionClient.shakeSky(p.much())));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(HoldClient::reset));
		ClientTickEvents.END_CLIENT_TICK.register(HoldClient::tick);
		HudRenderCallback.EVENT.register(HoldClient::hud);
	}

	private static void reset() {
		stop();
		rest = thrown = 0;
		under = underWas = 0;
		offer = HoldRules.Offer.NONE;
	}

	private static void stop() {
		chart = null;
		at = null;
		if (camera != null) {
			Minecraft.getInstance().options.setCameraType(camera);
			camera = null;
		}
	}

	private static void accept(HoldPayloads.State p) {
		Minecraft mc = Minecraft.getInstance();
		rest = p.rest();
		if (p.state() == HoldPayloads.ON && mc.player != null) {
			strength = p.strength();
			if (chart != null) {
				return;
			}
			chart = new HoldChart(p.seed());
			ticks = first = combo = best = beat = 0;
			shown = strength;
			say = "";
			done.clear();
			for (int i = 0; i < HoldChart.LANES; i++) {
				down[i] = false;
				longs[i] = null;
				flash[i] = 0;
			}
			useDown = mc.options.keyUse.isDown(); // the press that began it, unless it was let go before the server answered
			at = mc.player.position();
			camera = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			rings = RingSky.up(mc.player);
			mc.player.setXRot(rings ? -33 : -24);
			mc.player.setDeltaMovement(Vec3.ZERO);
			return;
		}
		stop();
		if (p.state() == HoldPayloads.THROWN) {
			thrown = Holding.THROWN;
			IncursionClient.shakeSky(6);
		}
	}

	/** The game is running: no other key does anything. */
	public static boolean holding() {
		return chart != null;
	}

	/** Holding, or falling after it. */
	public static boolean locked() {
		return chart != null || thrown > 0;
	}

	private static int now(float partial) {
		return (int) ((ticks + partial) * 50);
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
	}

	/** How much the ground overhead lies in somebody's hands, for whoever is close enough to see it. */
	static float under(float partial) {
		float u = Mth.lerp(partial, underWas, under);
		return u * u * (3 - 2 * u);
	}

	// ================================================================ keys

	static KeyMapping key(int lane) {
		Options o = Minecraft.getInstance().options;
		return switch (lane) {
			case 0 -> o.keyLeft;
			case 1 -> o.keyUp;
			case 2 -> o.keyDown;
			default -> o.keyRight;
		};
	}

	/** Every key and mouse button, the moment it goes down or up. */
	public static void raw(InputConstants.Key key, boolean held) {
		if (chart == null) {
			return;
		}
		for (int i = 0; i < HoldChart.LANES; i++) {
			if (KeyBindingHelper.getBoundKeyOf(key(i)).equals(key)) {
				press(i, held);
			}
		}
		if (KeyBindingHelper.getBoundKeyOf(Minecraft.getInstance().options.keyUse).equals(key)) {
			if (held && !useDown) {
				letGo();
			}
			useDown = held;
		}
	}

	static void press(int lane, boolean held) {
		if (chart == null || down[lane] == held) {
			return;
		}
		down[lane] = held;
		int now = now(partial());
		if (!held) {
			Note n = longs[lane];
			if (n != null) {
				longs[lane] = null;
				answer(n, n.end() - now <= EARLY ? Hold.KEPT : Hold.DROPPED);
			}
			return;
		}
		flash[lane] = Math.max(flash[lane], .35f);
		List<Note> all = chart.upTo(now + RUN);
		for (int i = first; i < all.size() && all.get(i).at() <= now + WINDOW; i++) {
			Note n = all.get(i);
			if (n.lane() == lane && !done.get(i) && n.at() >= now - WINDOW) {
				done.set(i);
				if (n.length() > 0) {
					longs[lane] = n;
				}
				answer(n, Math.abs(n.at() - now) <= PERFECT ? Hold.PERFECT : Hold.GOOD);
				return;
			}
		}
		if (now > HoldChart.LEAD - 400) {
			ClientPlayNetworking.send(new HoldPayloads.Answer(0, Hold.STRAY));
			combo = 0;
		}
	}

	private static void answer(Note n, int result) {
		ClientPlayNetworking.send(new HoldPayloads.Answer(n.index(), result));
		sayAge = 0;
		if (result == Hold.MISS || result == Hold.DROPPED) {
			combo = 0;
			say = "miss";
			play(SoundEvents.DEEPSLATE_BREAK, .5f, .7f);
			return;
		}
		best = Math.max(best, ++combo);
		say = result == Hold.GOOD ? "good" : "perfect";
		flash[n.lane()] = 1;
		play(SoundEvents.AMETHYST_BLOCK_CHIME, .8f + n.lane() * .15f, .9f);
	}

	private static void play(SoundEvent s, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
	}

	/** Esc, or the use key once more. True: it was meant for this. */
	public static boolean letGo() {
		if (chart == null) {
			return false;
		}
		ClientPlayNetworking.send(new HoldPayloads.Act(false));
		return true;
	}

	/** The use key: true when it takes hold of the planet and nothing else. */
	public static boolean use() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (locked()) {
			return true;
		}
		if (p == null || p.isShiftKeyDown() || offer != HoldRules.Offer.YES || rest > 0 || useWas) {
			return false;
		}
		ClientPlayNetworking.send(new HoldPayloads.Act(true));
		return true;
	}

	/** Keeps them where they are, or lets them fall. True: they were moved. */
	public static boolean travel(LocalPlayer p) {
		if (chart != null && at != null) {
			p.setDeltaMovement(Vec3.ZERO);
			p.setPos(at);
			return true;
		}
		if (thrown > 0) {
			p.setDeltaMovement(0, -Math.min(2.6, .6 + (Holding.THROWN - thrown) * .12), 0);
			p.move(net.minecraft.world.entity.MoverType.SELF, p.getDeltaMovement());
			if (p.onGround() && !rings) { // (he is down on one knee)
				thrown = 0;
			}
			return true;
		}
		return false;
	}

	// ================================================================ every tick

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		useWas = mc.options.keyUse.isDown();
		if (rest > 0) {
			rest--;
		}
		if (thrown > 0) {
			thrown--;
		}
		sayAge++;
		offer = chart != null || thrown > 0 || CinematicClient.active() ? HoldRules.Offer.NONE : HoldRules.offer(mc.player, IncursionClient.remaining(), IncursionClient.total());
		boolean near = chart != null && !RingSky.up(mc.player) || mc.level.players().stream().anyMatch(o -> o.hasAttached(Holding.HOLDS) && !RingSky.up(o) && o.distanceToSqr(mc.player) < 72 * 72);
		underWas = under;
		under = Mth.clamp(under + (near ? .025f : -.035f), 0, 1);
		if (chart == null) {
			return;
		}
		ticks++;
		shown += (strength - shown) * .25f;
		for (int i = 0; i < flash.length; i++) {
			flash[i] *= .78f;
		}
		if (mc.screen != null) {
			for (int i = 0; i < down.length; i++) {
				press(i, false);
			}
		}
		int now = now(0);
		List<Note> all = chart.upTo(now + RUN + 200);
		while (first < all.size() && (done.get(first) || all.get(first).at() < now - WINDOW)) {
			if (!done.get(first)) {
				done.set(first);
				answer(all.get(first), Hold.MISS);
			}
			first++;
		}
		for (int i = 0; i < longs.length; i++) {
			if (longs[i] != null && now >= longs[i].end()) {
				Note n = longs[i];
				longs[i] = null;
				answer(n, Hold.KEPT);
			}
		}
		List<Integer> beats = chart.beats();
		while (beat < beats.size() && beats.get(beat) <= now + 25) {
			beat++;
			play(SoundEvents.WARDEN_HEARTBEAT, 1, 1);
		}
	}

	/** For the film: what a good player would have to do now. */
	static List<Note> upcoming(int ms) {
		return chart == null ? List.of() : chart.upTo(ms);
	}

	static int clock(float partial) {
		return now(partial);
	}

	static float strength() {
		return strength;
	}

	// ================================================================ on the screen

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || CinematicClient.active()) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		if (chart != null) {
			game(g, mc, w, h, partial());
			return;
		}
		Component line = null;
		int colour = 0xFFFFFFFF;
		if (offer == HoldRules.Offer.YES) {
			if (rest > 0) {
				line = Component.translatable("hud.projecthero.hold.rest", String.format("%d:%02d", (rest + 19) / 20 / 60, (rest + 19) / 20 % 60));
				colour = 0xFFC8C8C8;
			} else {
				line = Component.translatable("hud.projecthero.hold.offer", mc.options.keyUse.getTranslatedKeyMessage());
				colour = 0xFFFFE27A;
			}
		} else if (offer == HoldRules.Offer.TOO_FAR) {
			line = Component.translatable("hud.projecthero.hold.too_far");
			colour = 0xFFC8C8C8;
		}
		if (line != null) {
			var parts = mc.font.split(line, Math.min(176, w - 40));
			int wide = 0, y = h / 2 - 28 - parts.size() * 10; // over the crosshair, clear of the countdown and the power's bars
			for (var p : parts) {
				wide = Math.max(wide, mc.font.width(p));
			}
			g.fill(w / 2 - wide / 2 - 6, y - 5, w / 2 + wide / 2 + 6, y + parts.size() * 10 + 3, 0xA0101418);
			for (var p : parts) {
				g.drawString(mc.font, p, w / 2 - mc.font.width(p) / 2, y, colour, true);
				y += 10;
			}
		}
	}

	private static void game(GuiGraphics g, Minecraft mc, int w, int h, float partial) {
		int now = now(partial), level = HoldChart.level(now), wide = LANE * HoldChart.LANES;
		// left of the hero: the countdown and the power's bars are on the right, the hearts below (the Hulk has many rows of them)
		int rows = Mth.ceil((mc.player.getMaxHealth() + mc.player.getAbsorptionAmount()) / 20), hearts = h - 39 - (rows - 1) * Math.max(3, 12 - rows) - 12;
		int high = Mth.clamp(hearts - 26 - 30, 70, HEIGHT), y = Math.max(28, (hearts - 26 + 28 - high) / 2);
		int x = Math.max(28, w / 2 - 48 - wide), line = y + high - 20;
		List<Integer> beats = chart.beats();
		float since = beat > 0 ? now - beats.get(beat - 1) : 1000, pulse = (float) Math.exp(-Math.max(0, since) / 130);
		g.fill(x - 3, y - 3, x + wide + 3, y + high + 3, 0xB0080B12);
		int glow = Math.min(255, (int) (70 + 185 * pulse)) << 24 | 0xFF5A5A; // the beat, for whoever plays without sound
		g.renderOutline(x - 3, y - 3, wide + 6, high + 6, glow);
		g.enableScissor(x, y, x + wide, y + high);
		for (int beatAt : beats) { // thin lines on the beat
			if (beatAt > now - 200 && beatAt < now + RUN) {
				int by = line - (beatAt - now) * (line - y) / RUN;
				g.fill(x, by, x + wide, by + 1, 0x30FFFFFF);
			}
		}
		for (int i = 0; i < HoldChart.LANES; i++) {
			int lx = x + i * LANE;
			if (i > 0) {
				g.fill(lx, y, lx + 1, y + high, 0x28FFFFFF);
			}
			int f = (int) (flash[i] * 130) << 24;
			if (f != 0) {
				g.fill(lx + 1, y, lx + LANE, line + 6, f | COLOURS[i] & 0xFFFFFF);
			}
		}
		List<Note> all = chart.upTo(now + RUN);
		for (int i = Math.max(0, first - 12); i < all.size(); i++) {
			Note n = all.get(i);
			boolean carried = longs[n.lane()] == n;
			if (done.get(i) && !carried || n.at() > now + RUN) {
				continue;
			}
			int c = COLOURS[n.lane()], lx = x + n.lane() * LANE + 3, ny = carried ? line : line - (n.at() - now) * (line - y) / RUN;
			if (n.length() > 0) {
				int top = line - (n.end() - now) * (line - y) / RUN;
				g.fill(lx + 5, Math.min(top, ny), lx + LANE - 10, ny, (carried ? 0xE0 : 0x90) << 24 | c & 0xFFFFFF);
			}
			g.fill(lx, ny - 4, lx + LANE - 5, ny + 4, 0xFF10141C);
			g.fill(lx + 1, ny - 3, lx + LANE - 6, ny + 3, c);
			g.fill(lx + 1, ny - 3, lx + LANE - 6, ny - 1, 0x60FFFFFF);
		}
		if (level >= HoldChart.CRACKS) {
			for (int i = 0; i < HoldChart.LANES; i++) {
				crack(g, x + i * LANE + 1, y, line, i, now, level);
			}
		}
		g.disableScissor();
		int grow = pulse > .5f ? 1 : 0;
		g.fill(x, line - 1 - grow, x + wide, line + 1 + grow, 0xFFFFFFFF);
		for (int i = 0; i < HoldChart.LANES; i++) {
			int lx = x + i * LANE;
			g.renderOutline(lx + 2, line - 6, LANE - 3, 12, down[i] ? 0xFFFFFFFF : 0x90000000 | COLOURS[i] & 0xFFFFFF);
			fit(g, mc, key(i).getTranslatedKeyMessage(), lx + LANE / 2, line + 9, LANE - 3, 0xFFFFFFFF);
		}
		heart(g, x - 21, line, 1 + .35f * pulse);
		// strength, on the right
		int bx = x + wide + 9, full = (int) (high * Mth.clamp(shown / Hold.FULL, 0, 1)), col = shown > 50 ? 0xFF6BE58A : shown > 25 ? 0xFFFFC94A : 0xFFFF5548;
		g.fill(bx - 1, y - 1, bx + 8, y + high + 1, 0xC0080B12);
		g.fill(bx, y + high - full, bx + 7, y + high, col);
		int secs = now / 1000, mid = x + wide / 2;
		fit(g, mc, Component.translatable("hud.projecthero.hold.title"), mid, y - 25, wide + 30, 0xFFFFE27A);
		fit(g, mc, Component.translatable("hud.projecthero.hold.level", level + 1).append("  " + String.format("%d:%02d", secs / 60, secs % 60)), mid, y - 14, wide + 30, 0xFFFFFFFF);
		int below = y + high + 7;
		for (var p : mc.font.split(Component.translatable("hud.projecthero.hold.let_go", mc.options.keyUse.getTranslatedKeyMessage()), wide + 40)) {
			g.drawString(mc.font, p, mid - mc.font.width(p) / 2, below, 0xFFB8C0C8, true);
			below += 9;
		}
		if (!say.isEmpty() && sayAge < 14) {
			int a = (int) (255 * Math.min(1, (14 - sayAge) / 6f)), c = say.equals("miss") ? 0xFF6A5A : say.equals("good") ? 0x9AE6FF : 0xFFE27A;
			if (a > 8) {
				Component text = Component.translatable("hud.projecthero.hold." + say);
				if (combo > 4) {
					text = text.copy().append(" x" + combo);
				}
				fit(g, mc, text, mid, y + high / 3 - sayAge / 2, wide, a << 24 | c);
			}
		}
	}

	/** Centred, and made smaller when it is too wide (a rebound key can have a long name). */
	private static void fit(GuiGraphics g, Minecraft mc, Component text, int mid, int y, int room, int colour) {
		int tw = mc.font.width(text);
		float s = tw > room ? room / (float) tw : 1;
		g.pose().pushPose();
		g.pose().translate(mid, y + 4 * (1 - s), 0);
		g.pose().scale(s, s, 1);
		g.drawString(mc.font, text, -tw / 2, 0, colour, true);
		g.pose().popPose();
	}

	/** Broken rock over a part of a lane; it moves on every few seconds and grows with the steps. */
	private static void crack(GuiGraphics g, int x, int y, int line, int lane, int now, int level) {
		int turn = now / 6000, room = line - y;
		if (Hex.hash(lane, turn, 77) > .45f + .07f * (level - HoldChart.CRACKS)) {
			return;
		}
		float in = Mth.clamp(Math.min(now % 6000, 6000 - now % 6000) / 500f, 0, 1);
		int tall = (int) (room * Math.min(.6f, .3f + .06f * (level - HoldChart.CRACKS)) * in), top = y + (int) (room * (.12f + .2f * Hex.hash(lane, turn, 78)));
		for (int i = 0; i < tall; i++) {
			int a = (int) (Hex.hash(lane, i / 3, turn) * 4), b = (int) (Hex.hash(lane + 9, i / 3, turn) * 4);
			float k = Hex.hash(lane, i / 5, 5);
			g.fill(x + a, top + i, x + LANE - 1 - b, top + i + 1, 0xFF000000 | (int) (44 + 26 * k) << 16 | (int) (36 + 22 * k) << 8 | (int) (34 + 20 * k));
			int vein = x + 4 + (int) (Hex.hash(lane, i / 4, turn + 40) * (LANE - 9));
			g.fill(vein, top + i, vein + 1, top + i + 1, 0xFFFF7A2A);
		}
	}

	private static final String[] HEART = { " ## ## ", "#######", "#######", " ##### ", "  ###  ", "   #   " };

	private static void heart(GuiGraphics g, int x, int y, float s) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(2 * s, 2 * s, 1);
		for (int j = 0; j < HEART.length; j++) {
			for (int i = 0; i < 7; i++) {
				if (HEART[j].charAt(i) == '#') {
					g.fill(i - 3, j - 3, i - 2, j - 2, i == 1 && j == 1 ? 0xFFFFC0C0 : 0xFFE8283C);
				}
			}
		}
		g.pose().popPose();
	}

	// ================================================================ how they stand

	/** Both arms straight up under it, legs straight; they tremble a little under the weight. */
	public static void pose(LivingEntity e, HumanoidModel<?> m, float age) {
		if (!(e instanceof net.minecraft.world.entity.player.Player p) || !e.hasAttached(Holding.HOLDS) || RingSky.up(p)) {
			return;
		}
		int level = e.getAttachedOrElse(Holding.HOLDS, 1);
		float shiver = Mth.sin(age * 2.1f) * .008f * Math.min(6, level), push = Mth.sin(age * .16f) * .02f;
		m.body.xRot = m.body.yRot = m.body.zRot = 0;
		m.rightArm.xRot = m.leftArm.xRot = -Mth.PI + .05f + push;
		m.rightArm.yRot = m.leftArm.yRot = 0;
		m.rightArm.zRot = -.1f + shiver;
		m.leftArm.zRot = .1f - shiver;
		m.rightLeg.xRot = .04f + push;
		m.leftLeg.xRot = -.04f + push;
		m.rightLeg.yRot = m.leftLeg.yRot = 0;
		m.rightLeg.zRot = .07f;
		m.leftLeg.zRot = -.07f;
		m.head.xRot = m.hat.xRot = Math.max(-.6f, Math.min(.1f, m.head.xRot));
		if (JointedLimbs.inRender()) {
			for (int i = 0; i < 4; i++) {
				JointedLimbs.setJoint(i, null);
			}
		}
	}
}
