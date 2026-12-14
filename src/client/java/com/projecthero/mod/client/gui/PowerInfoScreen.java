package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hero.visual.BarText;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.Ability;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * "Your Power" — opened with the dedicated info key (default I). Shows exactly the HeroPack Guide
 * entry for the player's currently active experimental power: what the power is, and a description of
 * each of its six abilities and passive traits. Read-only; a single scrollable column.
 *
 * <p>All content comes from {@link com.projecthero.mod.hero.guide.HeroPackGuide#powerChapter} so it is
 * identical to the book. If the player has no power (or holds Mjolnir, where Thor owns the slots) it
 * says so instead.
 */
public final class PowerInfoScreen extends Screen {
	private static final int LINE_H = GlassPage.LINE_H;

	/** v0.17.3: the shared see-through page (panel, clipped text, a scroll bar that drags and follows the wheel). */
	private final GlassPage page = new GlassPage();
	private final List<FormattedCharSequence> body = page.lines();
	private Component heading = Component.empty();
	private int left;
	private int right;
	private int top;
	private int bottom;

	/** v0.17.6: this page is the Secondary tab (the Symbiote stacked on a Primary), not the Primary's page. */
	private final boolean secondaryTab;

	public PowerInfoScreen() {
		this(false);
	}

	public PowerInfoScreen(boolean secondaryTab) {
		this(secondaryTab, 0);
	}

	/** v0.18.7: a Saiyan's page has two tabs: 0 Moves (the always-on kit), 1 Forms (every form and its own moves). */
	private final int saiyanTab;
	/** v0.18.7: this page is the Saiyan's (set while the lines are built), so it shows the Moves / Forms tabs. */
	private boolean saiyanPage;
	/** v0.18.7: the tabs are Luffy's (Moves / Gears). */
	private boolean luffyPage;

	public PowerInfoScreen(boolean secondaryTab, int saiyanTab) {
		super(Component.translatable("screen.projecthero.power_info"));
		this.secondaryTab = secondaryTab;
		this.saiyanTab = saiyanTab;
	}

	/** Harness / tests: which Saiyan tab this is (0 Moves, 1 Forms). */
	public int saiyanTab() {
		return saiyanTab;
	}

	/**
	 * v0.18.7 (user: "In the I menu have 2 different tabs, 1 for the moves and passives and abilities and stuff and 1 for the forms and
	 * the forms moves and stuff"): the Moves / Forms tab buttons, the same style as the v0.17.6 Primary / Secondary ones. They sit where
	 * the title was; with the Primary / Secondary tabs already there, they go either side of Done instead.
	 */
	private void addSaiyanTabs() {
		boolean top = !twoPowers(Minecraft.getInstance().player);
		int w = top ? 90 : 70;
		int x = this.width / 2;
		int y = top ? 10 : this.height - 28;
		int lx = top ? x - w - 2 : x - 60 - 4 - w, rx = top ? x + 2 : x + 64;
		Button moves = Button.builder(Component.translatable(luffyPage ? "screen.projecthero.power_info.tab.luffy_moves" : "screen.projecthero.power_info.tab.saiyan_moves"),
				b -> Minecraft.getInstance().setScreen(new PowerInfoScreen(false, 0))).bounds(lx, y, w, 20).build();
		Button forms = Button.builder(Component.translatable(luffyPage ? "screen.projecthero.power_info.tab.luffy_forms" : "screen.projecthero.power_info.tab.saiyan_forms"),
				b -> Minecraft.getInstance().setScreen(new PowerInfoScreen(false, 1))).bounds(rx, y, w, 20).build();
		moves.active = saiyanTab != 0;
		forms.active = saiyanTab != 1;
		addRenderableWidget(moves);
		addRenderableWidget(forms);
	}

	/**
	 * v0.17.6 (user: "have 2 tabs at the top of the menu, primary and secondary ... these tabs only show up if the player has 2 powers"):
	 * a Normal Symbiote host stacked on a Primary power gets Primary / Secondary tabs on the I menu. I opens on the Primary.
	 */
	public static boolean twoPowers(net.minecraft.world.entity.player.Player p) {
		return p != null && com.projecthero.mod.symbiote.Symbiote.stacked(p);
	}

	/**
	 * v0.17.6: the two tab buttons, centred where the "Your Power" title sits (the screen skips the title while they show). The open
	 * tab is greyed out; the other switches screens: Primary is the Primary power's own page ({@link #primaryScreen}, so the Omnitrix
	 * keeps its screen), Secondary the Symbiote's page with its Suit Colours button.
	 */
	static void addTabs(Screen screen, java.util.function.Consumer<Button> add, boolean secondaryOpen) {
		int w = 90;
		int x = screen.width / 2;
		Button primary = Button.builder(Component.translatable("screen.projecthero.power_info.tab.primary"),
				b -> Minecraft.getInstance().setScreen(primaryScreen())).bounds(x - w - 2, 10, w, 20).build();
		Button secondary = Button.builder(Component.translatable("screen.projecthero.power_info.tab.secondary"),
				b -> Minecraft.getInstance().setScreen(new PowerInfoScreen(true))).bounds(x + 2, 10, w, 20).build();
		primary.active = secondaryOpen;
		secondary.active = !secondaryOpen;
		add.accept(primary);
		add.accept(secondary);
	}

	/**
	 * v0.17.2 (user: "make it look more like minecraft ... only apply this new menu style to the aliens and omnitrixes for now"):
	 * the I key's screen -- the Omnitrix wearer (human or alien) gets the vanilla-styled {@link OmnitrixInfoScreen}; everyone else
	 * this one. Same precedence as {@link #buildBody}: Vigilante Training and a Quirk come before the Omnitrix.
	 */
	public static Screen create() {
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		// v0.17.6: while the Falcon gear owns the keys over a Primary, I shows the Falcon's page (the Omnitrix's screen used to take
		// over). The Symbiote stacked on a Primary instead gets Primary / Secondary tabs, opening on the Primary (#twoPowers).
		if (p != null && secondaryOwnsKeys(p)) {
			return new PowerInfoScreen();
		}
		return primaryScreen();
	}

	/** The Primary power's own I screen: the Omnitrix's vanilla-styled one, else this page. */
	static Screen primaryScreen() {
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		if (p != null && trainingState() == null && OmnitrixInfoScreen.applies(p)) {
			com.projecthero.mod.quirk.Quirk quirk = com.projecthero.mod.quirk.Quirks.quirk(p);
			if (quirk == null || quirk.standalone) {
				return new OmnitrixInfoScreen();
			}
		}
		return new PowerInfoScreen();
	}

	@Override
	protected void init() {
		this.left = Math.max(20, this.width / 2 - 180);
		this.right = Math.min(this.width - 20, this.width / 2 + 180);
		this.top = 40;
		this.bottom = this.height - 40;

		if (trainingState() != null) {
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
					.bounds(this.width / 2 - 122, this.height - 28, 120, 20).build());
			addRenderableWidget(Button.builder(
					Component.translatable("screen.projecthero.power_info.abandon_training")
							.withStyle(ChatFormatting.RED), b -> {
						net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
								new com.projecthero.mod.network.PunisherActionPayload(
										com.projecthero.mod.network.PunisherActionPayload.Action.ABANDON_TRAINING));
						onClose();
					}).bounds(this.width / 2 + 2, this.height - 28, 120, 20).build());
		} else if (Minecraft.getInstance().player != null
				&& com.projecthero.mod.symbiote.Symbiote.isNormalHost(Minecraft.getInstance().player)
				&& (secondaryTab || !twoPowers(Minecraft.getInstance().player))) {
			// v0.17.5: a Symbiote host recolours the suit from here (no new key: the power's own info page); v0.17.6: on the
			// Secondary tab when the Symbiote is stacked on a Primary
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
					.bounds(this.width / 2 - 122, this.height - 28, 120, 20).build());
			addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.symbiote_colours.open"),
					b -> Minecraft.getInstance().setScreen(new SymbioteColourScreen(this)))
					.bounds(this.width / 2 + 2, this.height - 28, 120, 20).build());
		} else if (Minecraft.getInstance().player != null && com.projecthero.mod.arthur.Arthur.hasPower(Minecraft.getInstance().player)
				&& !secondaryTab) {
			// v0.18.7 (user: "add an option to hide the arthur pendragon skin"): Arthur's own page has the skin switch (no new key)
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
					.bounds(this.width / 2 - 122, this.height - 28, 120, 20).build());
			boolean[] hidden = { com.projecthero.mod.arthur.Arthur.skinHidden(Minecraft.getInstance().player) };
			Button skin = Button.builder(arthurSkinLabel(hidden[0]), b -> {
				hidden[0] = !hidden[0];
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.projecthero.mod.arthur.network.ArthurActionPayload(
						hidden[0] ? com.projecthero.mod.arthur.network.ArthurActionPayload.Action.SKIN_HIDE
								: com.projecthero.mod.arthur.network.ArthurActionPayload.Action.SKIN_SHOW));
				b.setMessage(arthurSkinLabel(hidden[0]));
			}).bounds(this.width / 2 + 2, this.height - 28, 120, 20).build();
			skin.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.projecthero.arthur_skin.tooltip")));
			addRenderableWidget(skin);
		} else {
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
					.bounds(this.width / 2 - 60, this.height - 28, 120, 20).build());
		}

		if (twoPowers(Minecraft.getInstance().player)) {
			addTabs(this, this::addRenderableWidget, secondaryTab);
		}

		page.layout(this.width, this.height);
		page.hideHud();
		page.scroll().set(0);
		buildBody();
		if (saiyanPage) {
			addSaiyanTabs();
		}
	}

	/** v0.18.7: "Arthur Skin: Shown / Hidden" on Arthur's page. */
	private static Component arthurSkinLabel(boolean hidden) {
		return Component.translatable("screen.projecthero.arthur_skin", Component.translatable(hidden ? "screen.projecthero.arthur_skin.hidden"
				: "screen.projecthero.arthur_skin.shown"));
	}

	/** Rebuilds the lines; the scroll position is kept (re-clamped to the new length). */
	private void buildBody() {
		buildLines();
		page.done();
	}

	private void buildLines() {
		body.clear();
		liveQuirk = false;
		saiyanPage = false;
		luffyPage = false;

		int wrapW = this.right - this.left;

		// v0.17.6: the Secondary tab is the Symbiote's page
		if (secondaryTab) {
			com.projecthero.mod.hero.guide.HeroPackGuide.Chapter c = com.projecthero.mod.hero.guide.HeroPackGuide.symbioteNormalHostChapter();
			this.heading = Component.empty().append(c.title()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			for (Component line : c.lines()) {
				wrap(line, wrapW);
			}
			return;
		}

		// v0.17.6: the Falcon gear owning the keys over a Primary comes before the Primary's page (Quirk, Omnitrix, ...)
		if (Minecraft.getInstance().player != null && secondaryOwnsKeys(Minecraft.getInstance().player)) {
			com.projecthero.mod.hero.guide.HeroPackGuide.Chapter c = heroTierChapter();
			if (c != null) {
				this.heading = Component.empty().append(c.title()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
				for (Component line : c.lines()) {
					wrap(line, wrapW);
				}
				return;
			}
		}

		// Hero-Tier powers (Thor, Iron Man, Spider-Man, Max Steel) come first: a player holding one of
		// these cannot also have an experimental power, and the info key should show their guide entry.
		// Mid Vigilante Training (not yet the Punisher): show live objective progress instead.
		com.projecthero.mod.punisher.data.PunisherState training = trainingState();
		if (training != null) {
			this.heading = Component.translatable("screen.projecthero.power_info.training")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			wrap(Component.translatable("screen.projecthero.power_info.training.body").withStyle(ChatFormatting.GRAY), wrapW);
			body.add(FormattedCharSequence.EMPTY);
			objective(wrapW, "screen.projecthero.power_info.obj.kills",
					training.killCount, com.projecthero.mod.punisher.PunisherConfig.TRAIN_KILLS);
			objective(wrapW, "screen.projecthero.power_info.obj.ranged",
					training.rangedKillCount, com.projecthero.mod.punisher.PunisherConfig.TRAIN_RANGED_KILLS);
			objective(wrapW, "screen.projecthero.power_info.obj.headshots",
					training.headshotCount, com.projecthero.mod.punisher.PunisherConfig.TRAIN_HEADSHOTS);
			checkbox(wrapW, "screen.projecthero.power_info.obj.craft", training.craftedFirearm);
			checkbox(wrapW, "screen.projecthero.power_info.obj.captain", training.defeatedCaptain);
			body.add(FormattedCharSequence.EMPTY);
			wrap(Component.translatable("screen.projecthero.power_info.training.hint").withStyle(ChatFormatting.DARK_GRAY), wrapW);
			return;
		}

		// v0.16.7: a Quirk holder -- the Quirk, its meter and its 12 moves (R / G / X / Z / V / C and the Shift versions)
		com.projecthero.mod.quirk.Quirk quirk = Minecraft.getInstance().player == null ? null
				: com.projecthero.mod.quirk.Quirks.quirk(Minecraft.getInstance().player);
		if (quirk != null && !quirk.standalone) { // v0.16.7: One For All shows its own (All Might) chapter below
			quirkBody(quirk, wrapW);
			return;
		}

		// v0.17.1 (user: "pressing I while transformed should also show information about the aliens and their abilities"):
		// the Omnitrix has its own live page -- the current alien's, or the watch and the whole roster as a human
		if (Minecraft.getInstance().player != null && com.projecthero.mod.omnitrix.Omnitrix.hasPower(Minecraft.getInstance().player)) {
			omnitrixBody(wrapW);
			return;
		}

		com.projecthero.mod.hero.guide.HeroPackGuide.Chapter heroChapter = heroTierChapter();
		if (heroChapter != null && heroChapter == com.projecthero.mod.hero.guide.HeroPackGuide.luffyChapter()) {
			// v0.18.7: Luffy's page has the same two tabs: Moves (the body, stamina, Haki, Base) and Gears (every Gear, progress, moves)
			saiyanPage = true;
			luffyPage = true;
			heroChapter = saiyanTab == 1 ? com.projecthero.mod.hero.guide.HeroPackGuide.luffyGearsTab(Minecraft.getInstance().player)
					: com.projecthero.mod.hero.guide.HeroPackGuide.luffyMovesTab();
		}
		if (heroChapter != null && heroChapter == com.projecthero.mod.hero.guide.HeroPackGuide.saiyanChapter()) {
			// v0.18.7: the Saiyan's page is split into a Moves tab and a Forms tab (the Guidebook keeps the whole chapter)
			saiyanPage = true;
			heroChapter = saiyanTab == 1 ? com.projecthero.mod.hero.guide.HeroPackGuide.saiyanFormsTab(Minecraft.getInstance().player)
					: com.projecthero.mod.hero.guide.HeroPackGuide.saiyanMovesTab();
		} else if (heroChapter != null && heroChapter == com.projecthero.mod.hero.guide.HeroPackGuide.astaChapter()) {
			// v0.18.7: Asta's page uses the same Moves / Forms tabs
			saiyanPage = true;
			heroChapter = saiyanTab == 1 ? com.projecthero.mod.hero.guide.AstaGuide.formsTab(Minecraft.getInstance().player)
					: com.projecthero.mod.hero.guide.AstaGuide.movesTab(Minecraft.getInstance().player);
		}
		if (heroChapter != null) {
			this.heading = net.minecraft.network.chat.Component.empty().append(heroChapter.title())
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			// v0.17.1: a Green Lantern sees their Lantern Rank, its XP bar and their Construct Menu keys first
			if (Minecraft.getInstance().player != null
					&& com.projecthero.mod.greenlantern.GreenLantern.hasPower(Minecraft.getInstance().player)) {
				greenLanternRank(wrapW);
			}
			// v0.17.1 (user): a Speed Force Speedster sees the drain after the Speed Force (and the portal's cooldown) first
			if (Minecraft.getInstance().player != null
					&& com.projecthero.mod.speedforce.SpeedForceSpeedster.hasPower(Minecraft.getInstance().player)) {
				speedForceStatus(wrapW);
			}
			// v0.17.7 (user): Tony Stark with no suit on (I in a suit opens the suit's own page) -- how to get and wear a suit, and every
			// suit with its era and how you get it, before the Iron Man chapter
			if (heroChapter == com.projecthero.mod.hero.guide.HeroPackGuide.ironManChapter()) {
				for (Component line : com.projecthero.mod.ironman.ui.IronManSuitPage.unsuited()) {
					wrap(line, wrapW);
				}
				body.add(FormattedCharSequence.EMPTY);
			}
			for (Component line : heroChapter.lines()) {
				wrap(line, wrapW);
			}
			return;
		}

		Power power = activePower();

		if (power == null) {
			this.heading = Component.translatable("screen.projecthero.power_info.none")
					.withStyle(ChatFormatting.GRAY);
			wrap(Component.translatable("screen.projecthero.power_info.none.body").withStyle(ChatFormatting.GRAY), wrapW);
			return;
		}

		this.heading = Component.translatable(power.nameKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

		// A quick "which key does what" line-up first, with the player's live (possibly rebound) keys.
		wrap(Component.translatable("screen.projecthero.power_info.controls").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), wrapW);
		if (power.abilities().isEmpty()) {
			// v0.14.5: a passive-only power (Super Regeneration) has no keys at all
			wrap(Component.translatable("projecthero.guide.power.no_abilities", Component.translatable(power.nameKey()))
					.withStyle(ChatFormatting.GRAY), wrapW);
		}
		for (AbilitySlot slot : AbilitySlot.values()) {
			Ability a = power.ability(slot);
			if (a == null) {
				continue;
			}
			wrap(Component.empty()
					.append(Component.literal(" [").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.keybind(slot.keyBindingTranslationKey()).withStyle(ChatFormatting.GOLD))
					.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.translatable(a.nameKey()).withStyle(ChatFormatting.WHITE)), wrapW);
		}
		body.add(FormattedCharSequence.EMPTY);

		// Full description of the power, its abilities and passives — exactly the HeroPack Guide entry.
		for (Component line : com.projecthero.mod.hero.guide.HeroPackGuide.powerChapter(power, -1).lines()) {
			wrap(line, wrapW);
		}
	}

	/**
	 * v0.17.1: the Speed Force Speedster's status -- the drain after leaving the Speed Force (a text bar and the time left, what
	 * it does) and when the Speed Force portal opens again.
	 */
	private void speedForceStatus(int wrapW) {
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		int drained = com.projecthero.mod.speedforce.SpeedForceSpeedster.drained(p);
		if (drained > 0) {
			int total = com.projecthero.mod.speedforce.SpeedForceConfig.DRAINED_TICKS;
			int secs = (drained + 19) / 20;
			wrap(Component.translatable("screen.projecthero.power_info.speed_force.drained").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), wrapW);
			wrap(BarText.of(100, drained / (float) total, 0xFF5555).append(" ")
					.append(Component.literal(String.format(java.util.Locale.ROOT, "%d:%02d", secs / 60, secs % 60)).withStyle(ChatFormatting.WHITE)), wrapW);
			wrap(Component.translatable("screen.projecthero.power_info.speed_force.drained.body").withStyle(ChatFormatting.GRAY), wrapW);
		}
		int portal = com.projecthero.mod.speedforce.SpeedForceSpeedster.cooldownRemaining(p, com.projecthero.mod.speedforce.SpeedForceAbilities.PORTAL);
		wrap((portal > 0
				? Component.translatable("screen.projecthero.power_info.speed_force.portal_wait", (portal + 19) / 20)
				: Component.translatable("screen.projecthero.power_info.speed_force.portal_ready")).withStyle(ChatFormatting.GOLD), wrapW);
		body.add(FormattedCharSequence.EMPTY);
	}

	/**
	 * v0.17.1 (user): the Omnitrix page, built by {@link com.projecthero.mod.omnitrix.OmnitrixInfo} (the Guidebook chapter's
	 * builder) with the player's live keys and state. Transformed: only that alien's own page -- the time left, its role and
	 * description, its body, passives, weaknesses and every move per key with cooldowns. Human: only the watch's state, keys,
	 * rules and the containment warning. Rebuilt every
	 * half second while open (the timers count down; the scroll position is kept).
	 */
	private void omnitrixBody(int wrapW) {
		this.liveQuirk = true;
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		com.projecthero.mod.omnitrix.data.OmnitrixState s = com.projecthero.mod.omnitrix.Omnitrix.state(p);
		java.util.function.Function<AbilitySlot, Component> keys = slot -> Component.keybind(slot.keyBindingTranslationKey());
		com.projecthero.mod.omnitrix.alien.Aliens.Alien alien = s.transformed() ? com.projecthero.mod.omnitrix.alien.Aliens.byId(s.active) : null;
		List<Component> lines = new ArrayList<>();
		if (alien != null) {
			this.heading = Component.translatable("screen.projecthero.power_info.omnitrix.heading_alien",
					com.projecthero.mod.omnitrix.OmnitrixInfo.alienName(alien)).withStyle(ChatFormatting.BOLD);
			com.projecthero.mod.omnitrix.OmnitrixInfo.status(lines, p);
			lines.add(Component.empty());
			com.projecthero.mod.omnitrix.OmnitrixInfo.alienPage(lines, alien, keys, p);
		} else {
			this.heading = Component.translatable("projecthero.guide.omnitrix").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
			lines.add(Component.translatable("projecthero.guide.omnitrix.tier").withStyle(ChatFormatting.GREEN));
			lines.add(Component.empty());
			com.projecthero.mod.omnitrix.OmnitrixInfo.status(lines, p);
			lines.add(Component.empty());
			com.projecthero.mod.omnitrix.OmnitrixInfo.controls(lines, keys);
			lines.add(Component.empty());
			com.projecthero.mod.omnitrix.OmnitrixInfo.rules(lines, keys);
			lines.add(Component.empty());
			com.projecthero.mod.omnitrix.OmnitrixInfo.containment(lines);
		}
		for (Component line : lines) {
			wrap(line, wrapW);
		}
	}

	/** v0.17.1: the Lantern Rank block -- rank, an XP bar, what the next rank brings, the live multipliers and the keys. */
	private void greenLanternRank(int wrapW) {
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		com.projecthero.mod.greenlantern.data.GreenLanternState s =
				p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.GREEN_LANTERN_STATE, null);
		if (s == null) {
			return;
		}
		int rank = com.projecthero.mod.greenlantern.GreenLanternRanks.rankFor(s.willpowerXp);
		boolean max = rank >= com.projecthero.mod.greenlantern.GreenLanternRanks.MAX_RANK;
		wrap(Component.translatable("screen.projecthero.power_info.gl.rank", rank,
				Component.translatable(com.projecthero.mod.greenlantern.GreenLanternRanks.nameKey(rank)))
				.withStyle(max ? ChatFormatting.GOLD : ChatFormatting.GREEN, ChatFormatting.BOLD), wrapW);
		long lo = com.projecthero.mod.greenlantern.GreenLanternConfig.RANK_XP[rank - 1];
		long hi = max ? lo : com.projecthero.mod.greenlantern.GreenLanternConfig.RANK_XP[rank];
		float frac = max ? 1f : Math.min(1f, (s.willpowerXp - lo) / (float) Math.max(1L, hi - lo));
		Component bar = BarText.of(100, frac, max ? 0xFFAA00 : 0x55FF55);
		wrap(Component.literal(" ").append(bar), wrapW);
		wrap(max ? Component.translatable("screen.projecthero.power_info.gl.xp_max", s.willpowerXp).withStyle(ChatFormatting.GRAY)
				: Component.translatable("screen.projecthero.power_info.gl.xp", s.willpowerXp, hi,
						Component.translatable(com.projecthero.mod.greenlantern.GreenLanternRanks.nameKey(rank + 1)))
						.withStyle(ChatFormatting.GRAY), wrapW);
		wrap(Component.translatable("screen.projecthero.power_info.gl.mults",
				Math.round(com.projecthero.mod.greenlantern.GreenLanternRanks.damageMult(rank) * 100),
				Math.round(com.projecthero.mod.greenlantern.GreenLanternRanks.maxChargeMult(rank) * 100),
				Math.round(com.projecthero.mod.greenlantern.GreenLanternRanks.costMult(rank) * 100)).withStyle(ChatFormatting.AQUA), wrapW);
		if (!max) {
			wrap(Component.translatable("screen.projecthero.power_info.gl.next." + (rank + 1)).withStyle(ChatFormatting.DARK_GREEN), wrapW);
		}
		wrap(Component.translatable("screen.projecthero.power_info.gl.how").withStyle(ChatFormatting.DARK_GRAY), wrapW);
		body.add(FormattedCharSequence.EMPTY);
		wrap(Component.translatable("screen.projecthero.power_info.gl.keys").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), wrapW);
		for (String key : com.projecthero.mod.greenlantern.bind.GreenLanternBinding.KEYS) {
			com.projecthero.mod.greenlantern.bind.GreenLanternBinding.Entry e =
					com.projecthero.mod.greenlantern.bind.GreenLanternBinding.resolve(s, key);
			wrap(Component.empty()
					.append(Component.literal(" [").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.literal(com.projecthero.mod.greenlantern.bind.GreenLanternBinding.label(key)).withStyle(ChatFormatting.GOLD))
					.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
					.append(e == null ? Component.translatable("screen.projecthero.power_info.gl.empty").withStyle(ChatFormatting.DARK_GRAY)
							: Component.translatable(e.nameKey()).withStyle(ChatFormatting.WHITE)), wrapW);
		}
		wrap(Component.translatable("screen.projecthero.power_info.gl.menu_hint").withStyle(ChatFormatting.DARK_GRAY), wrapW);
		body.add(FormattedCharSequence.EMPTY);
	}

	/**
	 * v0.16.7: the Quirk page. v0.17.1 (user: "update the menus for the quirks ... more information ... include the quirk
	 * combos"): the same sections as the Guidebook chapter ({@link com.projecthero.mod.quirk.QuirkInfo}, built from the live
	 * kit, meter spec, Plus Ultra and combo data), plus the player's own state: alerts (Erased / overloaded / pushing past
	 * 100), the meter's value, band and what it does, Arm Strain, the Plus Ultra gauge and whether the full suit is on. Keys
	 * are the player's live bindings. Rebuilt every half second while open (the scroll position is kept).
	 */
	private void quirkBody(com.projecthero.mod.quirk.Quirk quirk, int wrapW) {
		this.liveQuirk = true;
		this.heading = Component.empty().append(com.projecthero.mod.quirk.Quirks.quirkName(quirk))
				.append(Component.literal(" - ")).append(com.projecthero.mod.quirk.Quirks.heroName(quirk))
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		java.util.function.Function<AbilitySlot, Component> keys = s -> Component.keybind(s.keyBindingTranslationKey());
		List<Component> lines = new ArrayList<>();
		com.projecthero.mod.quirk.QuirkInfo.header(lines, quirk);
		com.projecthero.mod.quirk.QuirkInfo.alerts(lines, quirk, p);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.meter(lines, quirk, p);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.plusUltra(lines, quirk, p, keys);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.controls(lines, quirk, keys,
				Component.keybind(com.projecthero.mod.client.ModKeyBindings.MAX_STEEL_TRANSFORM.getName()));
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.combos(lines, quirk, keys);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.passives(lines, quirk);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.survival(lines, quirk);
		lines.add(Component.empty());
		com.projecthero.mod.quirk.QuirkInfo.suitPerk(lines, quirk, p);
		lines.add(Component.empty());
		lines.add(Component.translatable("screen.projecthero.power_info.quirk.guide_hint").withStyle(ChatFormatting.DARK_GRAY));
		for (Component line : lines) {
			wrap(line, wrapW);
		}
	}

	/** Set while the page is a Quirk's: {@link #tick} rebuilds it every 10 ticks for the live values. */
	private boolean liveQuirk;
	private int liveTicks;

	@Override
	public void tick() {
		super.tick();
		if (liveQuirk && ++liveTicks % 10 == 0) {
			buildBody(); // v0.17.3: the page keeps (and re-clamps) its scroll position itself
		}
	}

	/**
	 * The guide chapter for whichever Hero-Tier power the local player holds, or {@code null} if they
	 * hold none. All four attachments are synced target-only, so this is reliable client-side.
	 */
	/** v0.17.6: the Falcon gear has the keys right now (the Symbiote stacked on a Primary uses the tabs instead). */
	static boolean secondaryOwnsKeys(net.minecraft.world.entity.player.Player p) {
		return com.projecthero.mod.falcon.Falcon.ownsKeys(p);
	}

	private static com.projecthero.mod.hero.guide.HeroPackGuide.Chapter heroTierChapter() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return null;
		}
		// v0.17.5: the Falcon gear is a Secondary power that owns the keys while worn -- its page comes first
		if (com.projecthero.mod.falcon.Falcon.ownsKeys(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.falconChapter();
		}
		// v0.9.19: a player who is BOTH bonded with a Symbiote AND currently Spider-Man is specifically
		// Black Suit Spider-Man -- show that bonded variant (Spider-Man's real keybinds plus the three
		// Symbiote extras), not the generic Normal-host Symbiote menu, and not the plain Spider-Man menu
		// either (its keybind list would be right, but it would say nothing about the suit that's on).
		// This is checked BEFORE the plain single-power cases below, either of which would otherwise win.
		// v0.17.6: a Symbiote stacked on a Primary has its own Secondary tab, so the Primary tab shows the Primary's page
		boolean symbiote = com.projecthero.mod.symbiote.Symbiote.hasSymbiote(mc.player) && !twoPowers(mc.player);
		boolean spiderMan = com.projecthero.mod.spider.SpiderMan.hasPower(mc.player);
		if (symbiote && spiderMan) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.symbioteSpiderManChapter();
		}
		if (symbiote && com.projecthero.mod.punisher.Punisher.hasPower(mc.player)) {
			// v0.15.15: Agent Venom -- the Punisher's page covers his kit and his three Symbiote extras
			return com.projecthero.mod.hero.guide.HeroPackGuide.punisherChapter();
		}
		if (symbiote) {
			// A plain Normal Host: their own six-ability kit only -- no web abilities, no sneak "alt"
			// extras (that material belongs to Black Suit Spider-Man, handled just above).
			return com.projecthero.mod.hero.guide.HeroPackGuide.symbioteNormalHostChapter();
		}
		if (spiderMan) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.spiderManChapter();
		}
		if (com.projecthero.mod.ironman.TonyStark.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.ironManChapter();
		}
		if (com.projecthero.mod.maxsteel.MaxSteel.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.maxSteelChapter();
		}
		if (com.projecthero.mod.punisher.Punisher.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.punisherChapter();
		}
		if (com.projecthero.mod.titanshifter.TitanShifter.isShifter(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.titanShifterChapter();
		}
		if (com.projecthero.mod.allmight.AllMight.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.allMightChapter();
		}
		if (com.projecthero.mod.moonknight.MoonKnight.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.moonKnightChapter();
		}
		if (com.projecthero.mod.hulk.Hulk.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.hulkChapter();
		}
		if (com.projecthero.mod.supersoldier.SuperSoldier.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.superSoldierChapter();
		}
		if (com.projecthero.mod.kryptonian.Kryptonian.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.kryptonianChapter();
		}
		if (com.projecthero.mod.nova.Nova.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.novaChapter();
		}
		if (com.projecthero.mod.ghostrider.GhostRider.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.ghostRiderChapter();
		}
		if (com.projecthero.mod.stand.Stands.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.standChapter(com.projecthero.mod.stand.Stands.type(mc.player)); // v0.18.2: your own Stand only
		}
		if (com.projecthero.mod.silversurfer.SilverSurfer.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.silverSurferChapter(); // v0.17.1
		}
		if (com.projecthero.mod.speedforce.SpeedForceSpeedster.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.speedForceChapter(); // v0.17.1
		}
		if (com.projecthero.mod.omnitrix.Omnitrix.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.omnitrixChapter(); // v0.17.1
		}
		if (com.projecthero.mod.cyborg.Cyborg.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.cyborgChapter();
		}
		if (com.projecthero.mod.undead.Undead.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.undeadChapter(); // v0.17.3
		}
		if (com.projecthero.mod.saiyan.Saiyan.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.saiyanChapter(); // v0.17.3
		}
		if (com.projecthero.mod.starfire.Starfire.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.starfireChapter(); // v0.17.3
		}
		if (com.projecthero.mod.raven.Raven.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.ravenChapter(); // v0.17.3
		}
		if (com.projecthero.mod.spin.Spin.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.spinChapter(); // v0.17.3
		}
		if (com.projecthero.mod.beastboy.BeastBoy.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.beastBoyChapter(); // v0.17.3
		}

		if (com.projecthero.mod.shazam.Shazam.canSpeak(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.shazamChapter(); // v0.17.3 (the family too)
		}

		if (com.projecthero.mod.doctorfate.DoctorFate.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.doctorFateChapter(); // v0.17.3
		}
		if (com.projecthero.mod.sentry.Sentry.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.sentryChapter(); // v0.17.5
		}
		if (com.projecthero.mod.asta.Asta.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.astaChapter(); // v0.18.7
		}
		if (com.projecthero.mod.arthur.Arthur.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.arthurChapter(); // v0.18.2
		}
		if (com.projecthero.mod.luffy.Luffy.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.luffyChapter(); // v0.18.7
		}
		if (com.projecthero.mod.vision.Vision.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.visionChapter(); // v0.17.3
		}
		if (com.projecthero.mod.gambit.Gambit.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.gambitChapter(); // v0.18.2
		}
		if (com.projecthero.mod.rogue.Rogue.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.rogueChapter(); // v0.18.2: Rogue
		}
		if (com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.adamWarlockChapter(); // v0.18.2
		}
		if (com.projecthero.mod.blackpanther.BlackPanther.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.blackPantherChapter(); // v0.17.3
		}
		if (com.projecthero.mod.bluebeetle.BlueBeetle.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.blueBeetleChapter();
		}
		if (com.projecthero.mod.falcon.Falcon.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.falconChapter(); // v0.17.1
		}
		// v0.18.7: Dino Charge is its own power now
		if (com.projecthero.mod.dinocharge.Rangers.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.dinoChargeChapterPage();
		}
		// v0.16.6: Ladybug / Cat Noir / Rena Rouge
		com.projecthero.mod.miraculous.Kwami kwami = com.projecthero.mod.miraculous.Miraculous.kwami(mc.player);
		if (kwami != null) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.miraculousChapter(kwami);
		}
		if (com.projecthero.mod.wolverine.Wolverine.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.wolverineChapter();
		}
		if (com.projecthero.mod.greenlantern.GreenLantern.hasPower(mc.player)) {
			return com.projecthero.mod.hero.guide.HeroPackGuide.greenLanternChapter();
		}
		boolean thor = com.projecthero.mod.worthiness.Worthiness.isWorthy(mc.player)
				|| mc.player.getMainHandItem().is(com.projecthero.mod.item.ModItems.MJOLNIR)
				|| mc.player.getOffhandItem().is(com.projecthero.mod.item.ModItems.MJOLNIR);
		return thor ? com.projecthero.mod.hero.guide.HeroPackGuide.thorChapter() : null;
	}

	private static Power activePower() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return null;
		}
		ExperimentalState state = mc.player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (state == null || state.activePower.isEmpty()) {
			return null;
		}
		return Powers.byKey(state.activePower);
	}

	/** The local player's Punisher state if they are mid Vigilante Training and not yet the Punisher. */
	private static com.projecthero.mod.punisher.data.PunisherState trainingState() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return null;
		}
		com.projecthero.mod.punisher.data.PunisherState s =
				mc.player.getAttachedOrElse(ModAttachments.PUNISHER_STATE, null);
		return s != null && s.trainingActive && !s.hasPower ? s : null;
	}

	private void objective(int wrapW, String key, int have, int need) {
		boolean done = have >= need;
		wrap(Component.literal(done ? " [x] " : " [ ] ").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY)
				.append(Component.translatable(key, Math.min(have, need), need)
						.withStyle(done ? ChatFormatting.GREEN : ChatFormatting.WHITE)), wrapW);
	}

	private void checkbox(int wrapW, String key, boolean done) {
		wrap(Component.literal(done ? " [x] " : " [ ] ").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY)
				.append(Component.translatable(key).withStyle(done ? ChatFormatting.GREEN : ChatFormatting.WHITE)), wrapW);
	}

	private void wrap(Component line, int width) {
		// v0.17.1: a line that starts indented keeps its continuation lines under the same indent (a hanging indent), so a
		// wrapped move description or roster line never runs back out to the left edge
		String text = line.getString();
		int lead = 0;
		while (lead < text.length() && lead < 8 && text.charAt(lead) == ' ') {
			lead++;
		}
		String indent = " ".repeat(lead);
		int indentW = this.font.width(indent);
		var split = this.font.split(line, Math.max(40, width - indentW));
		if (split.isEmpty()) {
			body.add(FormattedCharSequence.EMPTY);
			return;
		}
		for (int i = 0; i < split.size(); i++) {
			body.add(i == 0 || lead == 0 ? split.get(i)
					: FormattedCharSequence.composite(FormattedCharSequence.forward(indent, net.minecraft.network.chat.Style.EMPTY), split.get(i)));
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		return page.mouseClicked(mx, my, button) || super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		return page.mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		boolean was = page.mouseReleased(button);
		return super.mouseReleased(mx, my, button) || was;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		return page.mouseScrolled(dy) || super.mouseScrolled(mx, my, dx, dy);
	}

	/** v0.17.1: arrow keys / Page Up / Page Down / Home / End scroll the page too. */
	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		return page.keyPressed(key) || super.keyPressed(key, scan, mods);
	}

	/** Harness / tests: scroll to the first line containing {@code text} (case-insensitive); false if none. */
	public boolean scrollTo(String text) {
		return page.scrollTo(text);
	}

	/** Harness / tests: the page (its scroll and bar). */
	public GlassPage page() {
		return page;
	}

	/** Harness / tests: 0..1 of the way down. */
	public void scrollFraction(float f) {
		page.scroll().setFraction(f);
	}

	/** Harness / tests: the scroll offset in pixels and its maximum. */
	public int[] scrollState() {
		return new int[] { page.scroll().offset(), page.scroll().max() };
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		if (!twoPowers(Minecraft.getInstance().player) && !saiyanPage) { // v0.17.6: the Primary / Secondary tabs sit where the title was (v0.18.7: and the Saiyan's)
			g.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
		}
		page.render(g, this.font, this.heading, mouseX, mouseY);
	}

	@Override
	public void removed() {
		page.restoreHud();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
