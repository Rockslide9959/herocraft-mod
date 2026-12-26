package com.projecthero.mod.client.gui;

import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hammer.ThorWeapon;
import com.projecthero.mod.hammer.ThorWeaponSelection;
import com.projecthero.mod.network.ThorSuitPayload;
import com.projecthero.mod.network.ThorWeaponTogglePayload;
import com.projecthero.mod.thorarmor.ThorSuit;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.15.3: Thor's N weapon screen -- one row per callable weapon (Mjolnir, Stormbreaker): its icon, its name, whether
 * one is bound to you, and an Active / Inactive toggle. Only ACTIVE weapons answer R. Purely a request form: each toggle
 * sends a {@link ThorWeaponTogglePayload}, the server re-validates it ({@code ThorWeaponSelection.handleToggle}) and the
 * synced {@link ModAttachments#THOR_WEAPONS_INACTIVE} attachment is what the rows show, so the screen never disagrees
 * with the server. Every line of prose is word-wrapped to the panel. Drawn like the Bifrost menu: gold on night blue.
 *
 * <p>v0.18.3 (user: "for the N menu in thor have him able to pick from 3 suits"): two tabs, Weapons (the rows above, unchanged) and
 * Suit -- three cards, Classic / Infinity War / Thor (2012), each a flat front and back preview of <em>you</em> in that suit (your own
 * skin under it, the 3D cape's cloth on the back). Clicking a card sends a {@link ThorSuitPayload}; the
 * synced {@link ModAttachments#THOR_SUIT} is what the cards show as worn. Cosmetic only.
 */
public final class ThorWeaponScreen extends Screen {
	private static final int PANEL_W = 236;
	private static final int ROW_H = 30;
	private static final int TEXT_W = PANEL_W - 24;
	/** Where the tab content starts, below the title, its rule and the tab buttons. */
	private static final int CONTENT_Y = 48;

	private static final int CARD_W = 70;
	private static final int CARD_GAP = 5;
	/** Preview scale: one skin texel = this many GUI pixels. */
	private static final int PX = 2;

	private static final int PANEL_TOP = 0xF2141A2E;
	private static final int PANEL_BOTTOM = 0xF20A0D18;
	private static final int GOLD = 0xFFE8C766;
	private static final int GOLD_DIM = 0xFF8C7536;
	private static final int TEXT = 0xFFE8ECF8;
	private static final int MUTED = 0xFF8D94AD;
	private static final int ACTIVE = 0xFF7FD8FF;
	private static final int WARN = 0xFFE0A060;
	private static final int ROW_ON = 0x60283A60;
	private static final int ROW_OFF = 0x40181C2C;

	/** The tab the screen last showed (UI state only, kept for the session so N reopens where you left it). */
	private static boolean suitTab;

	private final Button[] toggles = new Button[ThorWeapon.values().length];
	/** v0.17.7 Thor x Super Soldier: per weapon, the Call back button shown (instead of the toggle) while it is lent to a squadmate. */
	private final Button[] callBacks = new Button[ThorWeapon.values().length];
	private List<FormattedCharSequence> intro = List.of();
	private List<FormattedCharSequence> warning = List.of();
	private List<FormattedCharSequence> suitIntro = List.of();
	private int panelH;
	private int cardH;

	public ThorWeaponScreen() {
		super(Component.translatable("screen.projecthero.thor_weapons.title"));
	}

	private static Player player() {
		return Minecraft.getInstance().player;
	}

	private static boolean active(ThorWeapon weapon) {
		Player p = player();
		return p == null || ThorWeaponSelection.isActive(p, weapon);
	}

	private static boolean bound(ThorWeapon weapon) {
		Player p = player();
		return p != null && p.getAttachedOrElse(weapon == ThorWeapon.STORMBREAKER
				? ModAttachments.BOUND_STORMBREAKER_ID : ModAttachments.BOUND_HAMMER_ID, null) != null;
	}

	/** v0.17.7 Thor x Super Soldier: the squadmate {@code weapon} is lent to (the synced view of the loans), or null. */
	private static String lentTo(ThorWeapon weapon) {
		Player p = player();
		return p == null ? null : com.projecthero.mod.worthy.WorthyState.of(p).lentTo(weapon.ordinal());
	}

	private static ThorSuit worn() {
		Player p = player();
		return p == null ? ThorSuit.CLASSIC : ThorSuit.of(p);
	}

	private int left() {
		return (this.width - PANEL_W) / 2;
	}

	private int top() {
		return Math.max(4, (this.height - panelH) / 2);
	}

	/** First row's top edge, below the title, the tabs and the wrapped intro. */
	private int rowsTop() {
		return top() + CONTENT_Y + intro.size() * 10 + 4;
	}

	/** The suit cards' top edge. */
	private int cardsTop() {
		return top() + CONTENT_Y + suitIntro.size() * 10 + 4;
	}

	private int cardLeft(int i) {
		int all = ThorSuit.values().length * CARD_W + (ThorSuit.values().length - 1) * CARD_GAP;
		return left() + (PANEL_W - all) / 2 + i * (CARD_W + CARD_GAP);
	}

	@Override
	protected void init() {
		intro = this.font.split(Component.translatable("screen.projecthero.thor_weapons.intro"), TEXT_W);
		warning = this.font.split(Component.translatable("screen.projecthero.thor_weapons.none_active"), TEXT_W);
		suitIntro = this.font.split(Component.translatable("screen.projecthero.thor_weapons.suit_intro"), TEXT_W);
		int nameLines = 1;
		for (ThorSuit suit : ThorSuit.values()) {
			nameLines = Math.max(nameLines, this.font.split(suit.displayName(), CARD_W - 6).size());
		}
		// the preview (head 8 + body 12 + legs 12 texels), the name, and "Wearing" under it
		cardH = 6 + 32 * PX + 4 + nameLines * 10 + 12;
		int weaponsH = CONTENT_Y + intro.size() * 10 + 4 + ThorWeapon.values().length * ROW_H + 4 + warning.size() * 10 + 30;
		int suitH = CONTENT_Y + suitIntro.size() * 10 + 4 + cardH + 30;
		// one height for both tabs, so switching does not make the panel jump
		panelH = Math.max(weaponsH, suitH);

		int l = left();
		int t = top();
		int tabW = (PANEL_W - 24 - 4) / 2;
		Button weaponsTab = addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.thor_weapons.tab_weapons"),
				b -> switchTab(false)).bounds(l + 12, t + 27, tabW, 16).build());
		Button suitTabButton = addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.thor_weapons.tab_suit"),
				b -> switchTab(true)).bounds(l + 12 + tabW + 4, t + 27, tabW, 16).build());
		// the open tab's button is the pressed-in (disabled) one
		weaponsTab.active = suitTab;
		suitTabButton.active = !suitTab;

		if (!suitTab) {
			int y0 = rowsTop();
			for (ThorWeapon weapon : ThorWeapon.values()) {
				int y = y0 + weapon.ordinal() * ROW_H;
				toggles[weapon.ordinal()] = addRenderableWidget(Button.builder(label(weapon), b -> toggle(weapon))
						.bounds(l + PANEL_W - 82, y + 5, 70, 18).build());
				callBacks[weapon.ordinal()] = addRenderableWidget(Button.builder(
						Component.translatable("screen.projecthero.thor_weapons.call_back").withStyle(ChatFormatting.GOLD),
						b -> com.projecthero.mod.client.worthy.WorthyClient.callBack(weapon))
						.bounds(l + PANEL_W - 82, y + 5, 70, 18).build());
			}
		} else {
			for (int i = 0; i < toggles.length; i++) {
				toggles[i] = null;
				callBacks[i] = null;
			}
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(l + PANEL_W - 62, t + panelH - 24, 52, 18).build());
		refresh();
	}

	private void switchTab(boolean suit) {
		suitTab = suit;
		rebuildWidgets();
	}

	private static Component label(ThorWeapon weapon) {
		return active(weapon)
				? Component.translatable("screen.projecthero.thor_weapons.active").withStyle(ChatFormatting.AQUA)
				: Component.translatable("screen.projecthero.thor_weapons.inactive").withStyle(ChatFormatting.GRAY);
	}

	private void refresh() {
		for (ThorWeapon weapon : ThorWeapon.values()) {
			Button button = toggles[weapon.ordinal()];
			Button back = callBacks[weapon.ordinal()];
			String lent = lentTo(weapon);
			if (back != null) {
				back.visible = lent != null;
				if (lent != null) {
					back.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.thor_weapons.tip_call_back",
							Component.translatable(weapon.item().getDescriptionId()), lent)));
				}
			}
			if (button != null) {
				button.visible = lent == null;
				button.setMessage(label(weapon));
				button.setTooltip(Tooltip.create(Component.translatable(active(weapon)
						? "screen.projecthero.thor_weapons.tip_off" : "screen.projecthero.thor_weapons.tip_on",
						Component.translatable(weapon.item().getDescriptionId()))));
			}
		}
	}

	private static void toggle(ThorWeapon weapon) {
		ClientPlayNetworking.send(new ThorWeaponTogglePayload(weapon.ordinal(), !active(weapon)));
	}

	@Override
	public void tick() {
		super.tick();
		// the server's answer arrives as the synced attachment; also closes if the player stops being Thor
		Player p = player();
		if (p == null || !ThorWeaponSelection.ownsSelector(p)) {
			onClose();
			return;
		}
		refresh();
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (suitTab && button == 0) {
			int hit = cardAt(mouseX, mouseY);
			if (hit >= 0) {
				if (ThorSuit.values()[hit] != worn()) {
					ClientPlayNetworking.send(new ThorSuitPayload(hit));
				}
				Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
						net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	private int cardAt(double mouseX, double mouseY) {
		int y = cardsTop();
		for (int i = 0; i < ThorSuit.values().length; i++) {
			int x = cardLeft(i);
			if (mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + cardH) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int l = left();
		int t = top();
		int r = l + PANEL_W;
		int b = t + panelH;
		g.fill(l - 1, t - 1, r + 1, b + 1, GOLD_DIM);
		g.fillGradient(l, t, r, b, PANEL_TOP, PANEL_BOTTOM);
		g.fill(l + 2, t + 2, r - 2, t + 3, 0x40FFFFFF);
		g.fill(l + 12, t + 22, r - 12, t + 23, GOLD_DIM);
		if (suitTab) {
			ThorSuit wornSuit = worn();
			int hover = cardAt(mouseX, mouseY);
			int y = cardsTop();
			for (ThorSuit suit : ThorSuit.values()) {
				int x = cardLeft(suit.ordinal());
				boolean on = suit == wornSuit;
				g.fill(x - 1, y - 1, x + CARD_W + 1, y + cardH + 1, on ? GOLD : hover == suit.ordinal() ? GOLD_DIM : 0xFF2A3048);
				// opaque first, so the gold outline does not show through the translucent tint
				g.fill(x, y, x + CARD_W, y + cardH, 0xFF10141F);
				g.fill(x, y, x + CARD_W, y + cardH, on ? ROW_ON : hover == suit.ordinal() ? 0x50303A58 : ROW_OFF);
			}
			return;
		}
		int y0 = rowsTop();
		for (ThorWeapon weapon : ThorWeapon.values()) {
			int y = y0 + weapon.ordinal() * ROW_H;
			boolean on = active(weapon);
			g.fill(l + 8, y, r - 8, y + ROW_H - 2, on ? ROW_ON : ROW_OFF);
			g.fill(l + 8, y, l + 10, y + ROW_H - 2, on ? ACTIVE : GOLD_DIM);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int l = left();
		int t = top();
		g.drawCenteredString(this.font, this.title, l + PANEL_W / 2, t + 9, GOLD);
		if (suitTab) {
			renderSuits(g, mouseX, mouseY);
		} else {
			renderWeapons(g);
		}
		g.drawString(this.font, Component.translatable("screen.projecthero.thor_weapons.footer"), l + 12,
				t + panelH - 19, MUTED, false);
	}

	private void renderWeapons(GuiGraphics g) {
		int l = left();
		int y = top() + CONTENT_Y;
		for (FormattedCharSequence line : intro) {
			g.drawString(this.font, line, l + 12, y, MUTED, false);
			y += 10;
		}
		int y0 = rowsTop();
		for (ThorWeapon weapon : ThorWeapon.values()) {
			int ry = y0 + weapon.ordinal() * ROW_H;
			boolean on = active(weapon);
			g.renderItem(new ItemStack(weapon.item()), l + 14, ry + 6);
			if (!on) {
				// dim the icon of a switched-off weapon
				g.fill(l + 14, ry + 6, l + 30, ry + 22, 0x90101420);
			}
			g.drawString(this.font, Component.translatable(weapon.item().getDescriptionId()), l + 36, ry + 5,
					on ? TEXT : MUTED, false);
			String lent = lentTo(weapon);
			if (lent != null) {
				// v0.17.7 Thor x Super Soldier: who has it (trimmed to the space left of the button)
				String line = Component.translatable("screen.projecthero.thor_weapons.lent_to", lent).getString();
				g.drawString(this.font, this.font.plainSubstrByWidth(line, PANEL_W - 36 - 90), l + 36, ry + 16, ACTIVE, false);
			} else {
				g.drawString(this.font, Component.translatable(bound(weapon)
								? "screen.projecthero.thor_weapons.bound" : "screen.projecthero.thor_weapons.unbound"),
						l + 36, ry + 16, bound(weapon) ? GOLD_DIM : 0xFF6A6F80, false);
			}
		}
		boolean none = true;
		for (ThorWeapon weapon : ThorWeapon.values()) {
			none &= !active(weapon);
		}
		if (none) {
			int wy = y0 + ThorWeapon.values().length * ROW_H + 4;
			for (FormattedCharSequence line : warning) {
				g.drawString(this.font, line, l + 12, wy, WARN, false);
				wy += 10;
			}
		}
	}

	// ---------------- the Suit tab ----------------

	private void renderSuits(GuiGraphics g, int mouseX, int mouseY) {
		int l = left();
		int y = top() + CONTENT_Y;
		for (FormattedCharSequence line : suitIntro) {
			g.drawString(this.font, line, l + 12, y, MUTED, false);
			y += 10;
		}
		ThorSuit wornSuit = worn();
		int cy = cardsTop();
		for (ThorSuit suit : ThorSuit.values()) {
			int cx = cardLeft(suit.ordinal());
			boolean on = suit == wornSuit;
			// front on the left, back (with the cape) on the right: 16 texels wide each at PX, 2 px apart
			int figW = 16 * PX;
			int fx = cx + (CARD_W - (2 * figW + 2)) / 2;
			drawFigure(g, suit, fx, cy + 6, false);
			drawFigure(g, suit, fx + figW + 2, cy + 6, true);
			int ny = cy + 6 + 32 * PX + 4;
			for (FormattedCharSequence line : this.font.split(suit.displayName(), CARD_W - 6)) {
				g.drawCenteredString(this.font, line, cx + CARD_W / 2, ny, on ? GOLD : TEXT);
				ny += 10;
			}
			if (on) {
				g.drawCenteredString(this.font, Component.translatable("screen.projecthero.thor_weapons.suit_worn"), cx + CARD_W / 2,
						cy + cardH - 11, ACTIVE);
			}
		}
		int hover = cardAt(mouseX, mouseY);
		if (hover >= 0) {
			ThorSuit suit = ThorSuit.values()[hover];
			Component tip = Component.translatable("screen.projecthero.thor_weapons.suit." + suit.id() + ".desc");
			// wrapped to a fixed width (TooltipWrap rule): never a sprawling one-line tooltip
			setTooltipForNextRenderPass(this.font.split(tip, 170));
		}
	}

	/** Box origins (u, v) on a 64x64 skin and sizes (w, h, d) -- head, body, right/left arm, right/left leg. */
	private record Box(int u, int v, int w, int h, int d) {
	}

	private static final Box HEAD = new Box(0, 0, 8, 8, 8);
	private static final Box HAT = new Box(32, 0, 8, 8, 8);
	private static final Box BODY = new Box(16, 16, 8, 12, 4);
	private static final Box JACKET = new Box(16, 32, 8, 12, 4);
	private static final Box R_LEG = new Box(0, 16, 4, 12, 4);
	private static final Box R_PANTS = new Box(0, 32, 4, 12, 4);
	private static final Box L_LEG = new Box(16, 48, 4, 12, 4);
	private static final Box L_PANTS = new Box(0, 48, 4, 12, 4);

	private static Box rArm(int w) {
		return new Box(40, 16, w, 12, 4);
	}

	private static Box rSleeve(int w) {
		return new Box(40, 32, w, 12, 4);
	}

	private static Box lArm(int w) {
		return new Box(32, 48, w, 12, 4);
	}

	private static Box lSleeve(int w) {
		return new Box(48, 48, w, 12, 4);
	}

	/**
	 * One flat view of the local player wearing {@code suit}: their own skin (slim or wide arms), the suit over it (its 4-texel arms
	 * squeezed onto slim arms, as the armour renderer does), the cape over the back view.
	 */
	private void drawFigure(GuiGraphics g, ThorSuit suit, int x, int y, boolean back) {
		Player p = player();
		if (!(p instanceof AbstractClientPlayer cp)) {
			return;
		}
		PlayerSkin skin = cp.getSkin();
		ResourceLocation own = skin.texture();
		int armW = skin.model() == PlayerSkin.Model.SLIM ? 3 : 4;
		ResourceLocation suitTex = ProjectHeroMod.id("textures/armor/" + suit.setId() + ".png");
		RenderSystem.enableBlend();
		// the figure is 16 texels wide: arm (4) + body (8) + arm (4); a slim arm sits against the body, as on the model
		int bodyX = x + 4 * PX;
		int armOff = 4 - armW;
		// the viewer's left: the right arm from the front, the left arm from the back
		int leftArmX = x + armOff * PX;
		int rightArmX = bodyX + 8 * PX;
		String face = back ? "back" : "front";
		// own skin, then its second layer, then the suit, then the suit's second layer
		for (int pass = 0; pass < 4; pass++) {
			boolean suitPass = pass >= 2;
			boolean over = pass % 2 == 1;
			ResourceLocation tex = suitPass ? suitTex : own;
			// v0.18.11: Classic's helmet over the head as when worn (the other two have none), your own hat layer only where it shows then
			if (!over || suitPass || (suit != ThorSuit.CLASSIC && cp.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT))) {
				blitFace(g, tex, over ? HAT : HEAD, face, bodyX, y, 8, 8);
			}
			int by = y + 8 * PX;
			blitFace(g, tex, over ? JACKET : BODY, face, bodyX, by, 8, 12);
			Box ra = over ? rSleeve(suitPass ? 4 : armW) : rArm(suitPass ? 4 : armW);
			Box la = over ? lSleeve(suitPass ? 4 : armW) : lArm(suitPass ? 4 : armW);
			blitFace(g, tex, back ? la : ra, face, leftArmX, by, armW, 12);
			blitFace(g, tex, back ? ra : la, face, rightArmX, by, armW, 12);
			int ly = by + 12 * PX;
			Box rl = over ? R_PANTS : R_LEG;
			Box ll = over ? L_PANTS : L_LEG;
			blitFace(g, tex, back ? ll : rl, face, bodyX, ly, 4, 12);
			blitFace(g, tex, back ? rl : ll, face, bodyX + 4 * PX, ly, 4, 12);
		}
		if (back) {
			// the 3D cape's outside (u 0..31 of the 64x48 cloth) hanging from the shoulders to the calves, a texel wider each side
			g.blit(ProjectHeroMod.id(suit.capeTexture()), bodyX - PX, y + 8 * PX, 10 * PX, 21 * PX, 0f, 0f, 32, 48, 64, 48);
		}
		RenderSystem.disableBlend();
	}

	/** Draws one face of a skin box at {@code PX} GUI pixels per texel, {@code dw} x {@code dh} texels on screen. */
	private static void blitFace(GuiGraphics g, ResourceLocation tex, Box box, String face, int x, int y, int dw, int dh) {
		int u;
		int v = box.v() + box.d();
		switch (face) {
			case "back" -> u = box.u() + 2 * box.d() + box.w();
			default -> u = box.u() + box.d();
		}
		g.blit(tex, x, y, dw * PX, dh * PX, u, v, box.w(), box.h(), 64, 64);
	}

	/** N again closes it, like the inventory key closes the inventory. */
	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (com.projecthero.mod.client.ModKeyBindings.MAX_STEEL_TRANSFORM.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
