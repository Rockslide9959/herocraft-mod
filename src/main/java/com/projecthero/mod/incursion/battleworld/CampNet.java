package com.projecthero.mod.incursion.battleworld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** v0.18.11: the camp's three tables (war, supplies, market) and what is pressed on them. */
public final class CampNet {
	public static final int WAR = 0, SUPPLIES = 1, MARKET = 2;
	private static final String[] PAGES = { "war", "supplies", "market" };
	/** What each upgrade costs at its first and second step. */
	public static final int[][] PRICES = { { 20, 40 }, { 16, 32 }, { 30, 60 } };

	/** How the camp stands, for its screen. {@code open}: show it (else only freshen what is open). */
	public record Camp(int page, boolean open, int faction, int supplies, int nextWar, int wars, int won, int weakened, int heroes, int vote, int flags, int marks, List<Integer> votes, List<Integer> sources, List<Integer> upgrades, List<Integer> sold)
			implements CustomPacketPayload {
		/** {@link #flags}. */
		public static final int ON = 1, COMING = 2, FED = 4, POWERLESS = 8;
		public static final Type<Camp> TYPE = new Type<>(ProjectHeroMod.id("battleworld_camp"));
		private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256));
		public static final StreamCodec<RegistryFriendlyByteBuf, Camp> CODEC = StreamCodec.of((b, c) -> {
			for (int i : new int[] { c.page, c.open ? 1 : 0, c.faction, c.supplies, c.nextWar, c.wars, c.won, c.weakened + 1, c.heroes, c.vote + 1, c.flags, c.marks }) {
				b.writeVarInt(i);
			}
			INTS.encode(b, c.votes);
			INTS.encode(b, c.sources);
			INTS.encode(b, c.upgrades);
			INTS.encode(b, c.sold);
		}, b -> new Camp(b.readVarInt(), b.readVarInt() == 1, b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), INTS.decode(b),
				INTS.decode(b), INTS.decode(b), INTS.decode(b)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Pressed: {@link #VOTE} a land, {@link #FRONT}, {@link #FOOD}, {@link #UPGRADE} which, {@link #BUY} number, {@link #CLOSED}. */
	public record Press(int what, int arg) implements CustomPacketPayload {
		public static final int VOTE = 0, FRONT = 1, FOOD = 2, UPGRADE = 3, BUY = 4, CLOSED = 5;
		public static final Type<Press> TYPE = new Type<>(ProjectHeroMod.id("battleworld_press"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Press::what, ByteBufCodecs.VAR_INT, Press::arg, Press::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Who has the screen open, and on which page. */
	private static final Map<UUID, Integer> OPEN = new HashMap<>();

	private CampNet() {
	}

	static void clear() {
		OPEN.clear();
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Camp.TYPE, Camp.CODEC);
		PayloadTypeRegistry.playC2S().register(Press.TYPE, Press.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Press.TYPE, (m, ctx) -> press(ctx.player(), m.what, m.arg));
		CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(Commands.literal("battleworld").then(Commands.literal("front").executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			War.front(p, BattleworldState.get(p.server));
			return 1;
		})).then(Commands.literal("vote").then(Commands.argument("land", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Lands.NAMES, b)).executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			BattleworldState st = BattleworldState.get(p.server);
			if (st.closed) {
				War.vote(p, st, List.of(Lands.NAMES).indexOf(StringArgumentType.getString(c, "land")));
			}
			return 1;
		}))).then(operator("crash", (p, st, c) -> !st.closed && Battleworld.crash(p.server))).then(operator("begin", (p, st, c) -> {
			if (!st.closed) {
				Battleworld.begin(p.server);
				return true;
			}
			return false;
		})).then(operator("finish", (p, st, c) -> {
			boolean was = st.closed;
			Battleworld.finish(p.server);
			return was;
		})).then(operator("sources", (p, st, c) -> st.closed && Sources.all(p, st)))
				.then(Commands.literal("war").requires(s -> s.hasPermission(2)).then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(War.KINDS, b))
						.then(Commands.argument("against", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Lands.NAMES, b)).executes(c -> {
							ServerPlayer p = c.getSource().getPlayerOrException();
							BattleworldState st = BattleworldState.get(p.server);
							int k = List.of(War.KINDS).indexOf(StringArgumentType.getString(c, "kind")), t = List.of(Lands.NAMES).indexOf(StringArgumentType.getString(c, "against"));
							if (!st.closed || k < 0 || t < 0 || t == st.faction || GodThrone.running()) {
								c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Not possible now."));
								return 0;
							}
							War.begin(ClosedWorld.level(p.server), st, k, t);
							return 1;
						}))))));
	}

	private interface Deed {
		boolean run(ServerPlayer p, BattleworldState st, com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c);
	}

	/** One of the operators' words, for testing and for getting a server out of trouble. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> operator(String word, Deed deed) {
		return Commands.literal(word).requires(s -> s.hasPermission(2)).executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			if (deed.run(p, BattleworldState.get(p.server), c)) {
				c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Battleworld: " + word), true);
				return 1;
			}
			c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Not possible now."));
			return 0;
		});
	}

	/** At the table {@code part}. */
	static void open(ServerPlayer p, BattleworldState st, String part) {
		int page = List.of(PAGES).indexOf(part);
		OPEN.put(p.getUUID(), page);
		send(p, st, page, true);
	}

	static void tick(ServerLevel level, BattleworldState st) {
		if (level.getGameTime() % 20 == 0 && !OPEN.isEmpty()) {
			OPEN.keySet().removeIf(u -> level.getPlayerByUUID(u) == null);
			OPEN.forEach((u, page) -> send((ServerPlayer) level.getPlayerByUUID(u), st, page, false));
		}
	}

	private static void send(ServerPlayer p, BattleworldState st, int page, boolean open) {
		if (!ServerPlayNetworking.canSend(p, Camp.TYPE)) {
			return;
		}
		Integer[] votes = { 0, 0, 0, 0 }, sold = new Integer[Market.GOODS.size()];
		st.votes.values().forEach(v -> votes[v]++);
		for (int i = 0; i < sold.length; i++) {
			sold[i] = st.sold.getOrDefault(i, 0);
		}
		int flags = (War.running() ? Camp.ON : 0) | (War.coming(p) ? Camp.COMING : 0) | (st.fed.contains(p.getUUID()) ? Camp.FED : 0) | (RuneItem.powerless(p) ? Camp.POWERLESS : 0);
		ServerPlayNetworking.send(p, new Camp(page, open, st.faction, st.supplies, Math.max(0, st.nextWar), st.wars, st.won, st.weakened, st.heroes, st.votes.getOrDefault(p.getUUID(), -1), flags, Market.marks(p), List.of(votes),
				List.of(st.sources[0], st.sources[1], st.sources[2], st.sources[3]), List.of(st.upgrades[0], st.upgrades[1], st.upgrades[2]), List.of(sold)));
	}

	private static void press(ServerPlayer p, int what, int arg) {
		BattleworldState st = BattleworldState.get(p.server);
		Integer page = OPEN.get(p.getUUID());
		if (what == Press.CLOSED) {
			OPEN.remove(p.getUUID());
			return;
		}
		if (page == null || !st.closed || p.level().dimension() != ClosedWorld.BATTLEWORLD || Lands.CAMPS[st.faction].away(p.getX() - Lands.originX(st.epoch), p.getZ()) > 60) {
			return;
		}
		switch (what) {
			case Press.VOTE -> War.vote(p, st, arg);
			case Press.FRONT -> War.front(p, st);
			case Press.FOOD -> food(p, st);
			case Press.UPGRADE -> upgrade(p, st, arg);
			case Press.BUY -> {
				String no = Market.buy(p, st, arg);
				if (no != null) {
					WarSoldiers.say(p, "market." + no, ChatFormatting.RED);
					p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 1);
				} else {
					p.playNotifySound(SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.7f, 1);
				}
			}
			default -> {
				return;
			}
		}
		if (OPEN.containsKey(p.getUUID())) {
			send(p, st, page, false);
		}
	}

	/** Once a day, as much as the supplies allow. */
	private static void food(ServerPlayer p, BattleworldState st) {
		if (st.supplies <= 0) {
			WarSoldiers.say(p, "hungry", ChatFormatting.RED);
			return;
		}
		if (!st.fed.add(p.getUUID())) {
			WarSoldiers.say(p, "fed", ChatFormatting.GRAY);
			return;
		}
		st.setDirty();
		ItemStack[] what = { new ItemStack(Items.BREAD, 6), new ItemStack(Items.COOKED_BEEF, 8), new ItemStack(Items.GOLDEN_CARROT, 8) };
		for (int i = 0; i < st.supplies; i++) {
			if (!p.getInventory().add(what[i])) {
				p.drop(what[i], false);
			}
		}
		p.playNotifySound(SoundEvents.BARREL_OPEN, SoundSource.PLAYERS, 1, 1);
	}

	private static void upgrade(ServerPlayer p, BattleworldState st, int which) {
		if (which < 0 || which > 2 || st.upgrades[which] >= PRICES[which].length) {
			return;
		}
		if (!Market.take(p, PRICES[which][st.upgrades[which]])) {
			WarSoldiers.say(p, "market.poor", ChatFormatting.RED);
			return;
		}
		st.upgrades[which]++;
		st.setDirty();
		Battleworld.tell(p.server, Component.translatable("message.projecthero.battleworld.upgraded", p.getDisplayName(), Component.translatable("gui.projecthero.camp.upgrade." + which)).withStyle(ChatFormatting.GREEN));
		p.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7f, 1);
	}
}
