package com.projecthero.mod.incursion;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.battleworld.Battleworld;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.rocket.Rockets;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user): during an Incursion nobody goes to space, "you only go to the other planet". Whoever is out there already may stay, move
 * between the planets and come back; then they are locked out as well until it is over, however it ends.
 *
 * <p>The one check is {@link #shut}. {@link DimensionLocks} asks it, and with that every way there is closed: {@code changeDimension} (all
 * powers, gates and teleport commands end there), rockets before they start, the Starbound suit, and the height cap where the sky ends.
 */
public final class ClosedSpace {
	/** Out there? Saved, so a log-out, a death or a side trip (a toad's stomach, the Trials) doesn't turn a traveller into somebody new. */
	public static final AttachmentType<Boolean> OUT = AttachmentRegistry.create(ProjectHeroMod.id("in_space"), b -> b.persistent(Codec.BOOL).copyOnDeath());

	private ClosedSpace() {
	}

	/** An Incursion runs: its opening, the days, or the guard of the two machines. Not while Battleworld stands: that has its own rules. */
	public static boolean closed(MinecraftServer server) {
		return IncursionState.get(server).running() && !ClosedWorld.closed(server) && !Battleworld.crashing();
	}

	/** Places that are plainly not in space. All others (an event's own dimension) say nothing about where somebody belongs. */
	private static boolean home(ResourceKey<Level> dim) {
		return dim == Level.OVERWORLD || dim == Level.NETHER || dim == Level.END || dim == OtherEarth.DIMENSION;
	}

	/** Is {@code p} one of those who are out there? */
	public static boolean out(ServerPlayer p) {
		return out(p.level().dimension(), p.getAttached(OUT));
	}

	/** The same for somebody in {@code dim} with this {@link #OUT}. */
	public static boolean out(ResourceKey<Level> dim, Boolean mark) {
		return SpaceDimensions.isSpaceRelated(dim) || !home(dim) && !Boolean.FALSE.equals(mark);
	}

	/** May {@code p} (null: nobody in particular) not go to {@code to} because of the Incursion? */
	public static boolean shut(MinecraftServer server, ServerPlayer p, ResourceKey<Level> to) {
		return SpaceDimensions.isSpaceRelated(to) && closed(server) && (p == null || !out(p));
	}

	public static Component message() {
		return Component.translatable("message.projecthero.incursion.no_space");
	}

	/**
	 * Every tick: remembers who is out there, and brings back whoever got there without a journey (a bed on the Moon, after a death on Earth).
	 * True: they were moved.
	 */
	public static boolean watch(ServerPlayer p) {
		if (!p.isAlive()) {
			return false;
		}
		ResourceKey<Level> dim = p.level().dimension();
		boolean space = SpaceDimensions.isSpaceRelated(dim);
		if (!space && !home(dim) && !Rockets.inFlight(p)) {
			return false;
		}
		boolean now = space || Rockets.inFlight(p);
		Boolean was = p.getAttached(OUT);
		if (space && Boolean.FALSE.equals(was) && !Rockets.inFlight(p) && !DimensionLocks.bypasses(p) && closed(p.server)) {
			DimensionLocks.sendHome(p);
			p.sendSystemMessage(message().copy().withStyle(ChatFormatting.RED));
			return true;
		}
		if (was == null || was != now) {
			p.setAttached(OUT, now);
		}
		return false;
	}
}
