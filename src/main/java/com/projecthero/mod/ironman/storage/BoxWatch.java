package com.projecthero.mod.ironman.storage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.TonyStark;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * v0.18.11 (user): how it is known where somebody's suits are, without ever searching the world. When a player opens a container its Iron Man
 * pieces are counted, and again when they close it: what came is theirs, what went is nobody's any more. Pieces that nobody is known to have
 * put there (they lay there before this version) are noted for the first with Tony Stark's power who opens it.
 */
public final class BoxWatch {
	private record Click(GlobalPos at, int tick) {
	}

	private record Open(int menu, GlobalPos at, SuitBox.Pieces before) {
	}

	private static final Map<UUID, Click> CLICKS = new HashMap<>();
	private static final Map<UUID, Open> OPEN = new HashMap<>();

	private BoxWatch() {
	}

	public static void initialize() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer p) {
				clicked(p, hit.getBlockPos());
			}
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(BoxWatch::tick));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.player;
			if (server.isSameThread()) {
				left(p);
			} else {
				server.execute(() -> left(p));
			}
		});
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		CLICKS.clear();
		OPEN.clear();
	}

	private static void left(ServerPlayer p) {
		close(p);
		CLICKS.remove(p.getUUID());
	}

	/** Public for the gametests. */
	public static void clicked(ServerPlayer p, BlockPos pos) {
		CLICKS.put(p.getUUID(), new Click(GlobalPos.of(p.level().dimension(), pos.immutable()), p.server.getTickCount()));
	}

	/** Once a tick: has the open window changed? Public for the gametests (their mock players are not on the server's list). */
	public static void tick(ServerPlayer p) {
		Open was = OPEN.get(p.getUUID());
		int menu = p.containerMenu == p.inventoryMenu ? -1 : System.identityHashCode(p.containerMenu);
		if (was != null && was.menu() == menu || was == null && menu == -1) {
			return;
		}
		close(p);
		if (menu != -1) {
			GlobalPos at = where(p);
			OPEN.put(p.getUUID(), new Open(menu, at, at == null ? SuitBox.NOTHING : open(p, at)));
		}
	}

	/** Which block the open window belongs to, or null. */
	private static GlobalPos where(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		BlockPos pos = null;
		for (Slot s : p.containerMenu.slots) {
			if (s.container instanceof BlockEntity be && be.getLevel() == level) {
				pos = be.getBlockPos();
				break;
			}
		}
		Click c = CLICKS.get(p.getUUID());
		if (pos == null && c != null && p.server.getTickCount() - c.tick() <= 2 && c.at().dimension() == level.dimension()) {
			pos = c.at().pos(); // (a double chest, or another mod's window)
		}
		return pos == null || !level.isLoaded(pos) || !SuitBox.is(level, pos) ? null : GlobalPos.of(level.dimension(), SuitBox.main(level, pos));
	}

	private static SuitBox.Pieces open(ServerPlayer p, GlobalPos at) {
		SuitBox.Pieces now = SuitBox.look(p.serverLevel(), at.pos());
		StoredSuits notes = StoredSuits.get(p.server);
		forget(notes, at, now);
		if (TonyStark.hasPower(p)) {
			for (String suit : now.counts().keySet()) {
				int known = 0;
				for (StoredSuits.Note n : notes.at(at)) {
					known |= n.suitId().equals(suit) ? n.mask() : 0;
				}
				int fresh = now.mask(suit) & ~known;
				if (fresh != 0) {
					notes.add(p.getUUID(), at, suit, fresh, now.charge(suit), now.integrity(suit), p.level().getGameTime());
				}
			}
		}
		return now;
	}

	private static void close(ServerPlayer p) {
		Open was = OPEN.remove(p.getUUID());
		ServerLevel level = was == null || was.at() == null ? null : p.server.getLevel(was.at().dimension());
		if (level == null || !level.isLoaded(was.at().pos())) {
			return;
		}
		SuitBox.Pieces now = SuitBox.look(level, was.at().pos());
		StoredSuits notes = StoredSuits.get(p.server);
		forget(notes, was.at(), now);
		for (String suit : now.counts().keySet()) {
			int came = 0;
			for (int i = 0; i < 4; i++) {
				came |= now.count(suit, i) > was.before().count(suit, i) ? 1 << i : 0;
			}
			if (came != 0) {
				notes.add(p.getUUID(), was.at(), suit, came, now.charge(suit), now.integrity(suit), level.getGameTime());
			}
		}
	}

	/** Notes about pieces that aren't in there. */
	static void forget(StoredSuits notes, GlobalPos at, SuitBox.Pieces now) {
		Set<String> suits = new HashSet<>();
		notes.at(at).forEach(n -> suits.add(n.suitId()));
		for (String suit : suits) {
			notes.only(at, suit, now.mask(suit));
		}
	}
}
