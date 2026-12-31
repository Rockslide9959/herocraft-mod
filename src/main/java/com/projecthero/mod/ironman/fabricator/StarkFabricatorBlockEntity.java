package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The Stark Workbench's state (it is still the Stark Fabricator underneath): the material tray, the shelf of parts it made,
 * the blueprint, the output slots and one fabrication job (spec sections 8-11).
 *
 * <p>v0.18.11 (user: "you just need to put in the cost materials"): the machine makes every in-between part itself. A job has
 * a target (an armour piece, or all four of a suit one after another; or one part laid out by hand) and is worked off in
 * steps: whenever a step ends, {@link #nextStep} looks at what the machine holds <em>now</em> ({@link FabricationPlan}) and
 * starts the next part whose materials are there, or the piece itself once all its parts are. Nothing is planned ahead or
 * remembered, so taking things out, adding some, or a reload in the middle can never confuse it; it just carries on from
 * what is there, or waits and says for what.
 *
 * <p><b>Where the items are.</b> Every item is in exactly one place: a slot, or {@link #taken} -- what the running step has
 * taken out of the slots. When the step ends, {@code taken} is dropped for its product in the same tick; Cancel, breaking
 * the block and a job that can't go on put {@code taken} back ({@link #giveBack}). It is saved with the block entity.
 *
 * <p>Who runs it: only a player with the Tony Stark power within {@value #OPERATOR_RADIUS} blocks can start a job (that is
 * what stops hoppers or other automation from driving it). Once started it goes on with nobody near (user, v0.18.11), as
 * long as the area is loaded; it never keeps an area loaded and never catches up on the time it was not. The credit for the
 * finished pieces is the {@link #starter}'s, wherever they are ({@link WorkbenchCredits}).
 *
 * <p>The client draws the holograms ({@code StarkWorkbenchRenderer}) and the screen's progress from a small synced
 * {@link View} (never the inventory). The block entity lives on the main half of the two-block desk (or the one block of an
 * old {@link WorkbenchPart#SINGLE} fabricator, which claims its side half here once that block is air).
 */
public class StarkFabricatorBlockEntity extends BlockEntity implements Container, ExtendedScreenHandlerFactory<BlockPos> {
	/**
	 * Slots 0..8 the first nine tray slots, 9 the output, 10 the blueprint -- as every older save has them -- then (v0.18.11)
	 * the rest of the tray, three more outputs (a whole suit is four pieces) and the shelf of made parts.
	 */
	public static final int SIZE = 47;
	public static final int OUTPUT_SLOT = 9;
	public static final int BLUEPRINT_SLOT = 10;
	/** Where materials go (21), what the machine made and has left over (21), and the finished pieces (4). */
	public static final int[] TRAY = slots(0, 9, 11, 23);
	public static final int[] OUTPUTS = slots(OUTPUT_SLOT, OUTPUT_SLOT + 1, 23, 26);
	public static final int[] SHELF = slots(26, SIZE, 0, 0);
	public static final double OPERATOR_RADIUS = 6.0;

	/** The tray slots {@code c} really has (a bare container of the old 11 slots has the first nine). */
	public static int[] tray(Container c) {
		return c.getContainerSize() >= SIZE ? TRAY : java.util.stream.IntStream.range(0, Math.min(9, c.getContainerSize())).toArray();
	}

	private static int[] slots(int a0, int a1, int b0, int b1) {
		return java.util.stream.IntStream.concat(java.util.stream.IntStream.range(a0, a1), java.util.stream.IntStream.range(b0, b1)).toArray();
	}

	private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	/** The running step: ticks done / how long it takes (0 = no step running: idle, or waiting for something). */
	private int progress;
	private int maxProgress;
	/** The running job's target recipe (the piece being built now, or a part made by hand); empty = idle. */
	private String activeRecipeId = "";
	/** The suit and the piece (1..4) being built; piece 0 = the job is a single part. */
	private String activeSuit = "";
	private int activePiece;
	/** Go on with the next piece when this one is done? */
	private boolean wholeSuit;
	/** What the running step makes, and whether that is the target itself (else a part for it). */
	private ItemStack product = ItemStack.EMPTY;
	private boolean building;
	/** What the running step has taken out of the slots. */
	private final List<ItemStack> taken = new ArrayList<>();
	/** Steps of the current piece finished / still to do (the running one included). */
	private int stepsDone;
	private int stepsLeft;
	/** Ticks of finished steps in the whole job, and the estimate for all of it. */
	private int jobDone;
	private int jobTotal;
	/** Ticks of finished steps of the piece being built: what is gone of its {@link SuitBuildTimes}. */
	private int pieceDone;
	/** The parts made for the current piece so far, in order (they float round the hologram). */
	private final List<Item> made = new ArrayList<>();
	/** Why the job stands still: "" = it doesn't, "material", "output" or "shelf". */
	private String waiting = "";
	private Item waitItem;
	private int waitCount;
	private int waitMore;
	private int waitCheck;
	/** Who pressed Fabricate: credited with the finished pieces, near or away, online or not. */
	private UUID starter;
	/** v0.18.11 (user): whose living Endo-Sym lies finished in an output slot. It crawls out by itself as soon as they are near. */
	private UUID hatchFor;
	private static final double HATCH_RANGE = 12;
	/** Finished pieces (item ids) nobody could be credited with: whoever with the power takes one out gets it. */
	private final List<String> unclaimed = new ArrayList<>();
	/** "changes 18": what the operator picked (0 = none, 1 = helmet, 2 = chest, 3 = legs, 4 = boots, 5 = the whole suit). */
	private int selectedPiece;
	/** Did the job make progress this tick? */
	private boolean advancing;

	// ---- v0.16.7 (user): the hologram job, synced to every client in range (not the inventory)
	/** Bit i set = raw material i of the selected piece is there in full (while a job runs: step i is done). */
	private int slotMask;
	private int slotCount;
	/** v0.17.2: bumped on every finished job, with what it made -- the client plays the finish flourish when it changes. */
	private int completions;
	private String doneItem = "";
	/** Client only: the game time the last job sync arrived (the renderer runs the progress bar on from it). */
	private long syncedAt;
	private int syncCountdown;
	private int syncChecks;
	private int claimCountdown;
	private boolean holoDirty = true;

	public final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> progress;
				case 1 -> maxProgress;
				case 2 -> selectedPiece;
				case 3 -> Math.min(Short.MAX_VALUE, jobDone);
				case 4 -> Math.min(Short.MAX_VALUE, jobTotal);
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			switch (index) {
				case 0 -> progress = value;
				case 1 -> maxProgress = value;
				case 2 -> selectedPiece = value;
				case 3 -> jobDone = value;
				case 4 -> jobTotal = value;
				default -> { }
			}
		}

		@Override
		public int getCount() {
			return 5;
		}
	};

	public StarkFabricatorBlockEntity(BlockPos pos, BlockState state) {
		super(IronManBlocks.STARK_FABRICATOR_BE, pos, state);
	}

	/**
	 * How long the WORKING state outlasts the last progress tick, so the block state (and the chunk mesh) does not
	 * flicker when a job pauses for a tick.
	 */
	public static final int WORKING_LINGER_TICKS = 10;
	/** Ticks since progress was last made; starts "long ago" so a freshly loaded idle machine stays idle. */
	private int idleTicks = WORKING_LINGER_TICKS;

	/** Mirror "fabricating right now" into the block state (with a short linger, see {@link #WORKING_LINGER_TICKS}). */
	private void syncWorkingState(Level level, BlockPos pos, BlockState state) {
		idleTicks = advancing ? 0 : Math.min(WORKING_LINGER_TICKS, idleTicks + 1);
		boolean working = idleTicks < WORKING_LINGER_TICKS;
		if (state.hasProperty(StarkFabricatorBlock.WORKING) && state.getValue(StarkFabricatorBlock.WORKING) != working) {
			level.setBlock(pos, state.setValue(StarkFabricatorBlock.WORKING, working), Block.UPDATE_ALL);
			holoDirty = true;
		}
	}

	// ---------------- selected suit piece ("changes 18") ----------------

	public int selectedPiece() {
		return selectedPiece;
	}

	/** Pick the piece to fabricate. Changing it while a job runs cancels the job ({@link #cancel}). */
	public void setSelectedPiece(int piece) {
		int clamped = Math.max(0, Math.min(StarkWorkbench.WHOLE_SUIT, piece));
		if (clamped == selectedPiece) {
			return;
		}
		selectedPiece = clamped;
		if (running()) {
			cancel();
		}
		holoDirty = true;
		setChanged();
	}

	// ---------------- v0.17.2 (user): the Fabricate button ----------------

	/** Is a job on (started with Fabricate, not finished or cancelled)? It may be waiting for a material. */
	public boolean running() {
		return level != null && level.isClientSide() ? clientView.running() : !activeRecipeId.isEmpty();
	}

	/** The recipe of the piece (or part) the job is working towards, or null when idle. */
	public FabricationRecipe activeRecipe() {
		return running() && level != null ? PartBook.of(level).byId(activeRecipeId) : null;
	}

	/**
	 * Fabricate: start the job the tray + blueprint + selected piece make right now (a part laid out by hand, else the
	 * selected piece). Refused (with the reason, for the action bar) unless {@code player} has the Tony Stark power and stands
	 * within {@value #OPERATOR_RADIUS} blocks, nothing is running, the materials are there and the output has room. Returns
	 * null when it started.
	 */
	public Component tryStart(ServerPlayer player) {
		return tryStart(player, false);
	}

	/** As {@link #tryStart(ServerPlayer)}; {@code pieceOnly} = the selected armour, never a part that happens to fit the tray. */
	public Component tryStart(ServerPlayer player, boolean pieceOnly) {
		if (!TonyStark.hasPower(player)) {
			return Component.translatable("message.projecthero.stark_fabricator.no_understanding");
		}
		if (!new AABB(worldPosition).inflate(OPERATOR_RADIUS).contains(player.position())) {
			return Component.translatable("screen.projecthero.stark_workbench.why.too_far");
		}
		if (running()) {
			return Component.translatable("screen.projecthero.stark_workbench.why.running");
		}
		PartBook book = PartBook.of(level);
		StarkWorkbench.Decision what = StarkWorkbench.decide(book, this, StarkWorkbench.techLevel(TonyStark.state(player)), selectedPiece, pieceOnly);
		if (what.why() != null) {
			return Component.translatable("screen.projecthero.stark_workbench.why." + what.why());
		}
		if (what.target().result().is(com.projecthero.mod.ironman.item.IronManItems.ENDO_SYM_SUIT) && com.projecthero.mod.ironman.endosym.EndoSymItem.hasOne(player)) {
			return Component.translatable("screen.projecthero.stark_workbench.why.have_one");
		}
		clearJob();
		activeRecipeId = what.target().id();
		if (!what.part()) {
			activeSuit = jobSuit();
			wholeSuit = selectedPiece == StarkWorkbench.WHOLE_SUIT || FabricatorRecipes.oneJob(activeSuit);
			activePiece = wholeSuit ? 1 : selectedPiece;
		}
		starter = player.getUUID();
		nextStep(book);
		level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7f, 1.5f);
		return null;
	}

	/** Stop the job: the parts already made stay on the shelf, the materials of the one in progress go back. */
	public void cancel() {
		if (!running()) {
			return;
		}
		giveBack();
		clearJob();
		if (level != null && !level.isClientSide()) {
			level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6f, 1.4f);
		}
	}

	/** Put back what the running step had taken: parts to the shelf, materials to the tray, anything without room on the floor. */
	public void giveBack() {
		if (taken.isEmpty() || level == null) {
			return;
		}
		PartBook book = PartBook.of(level);
		List<ItemStack> back = new ArrayList<>(taken);
		taken.clear();
		for (ItemStack stack : back) {
			boolean part = activePiece > 0 && book.isPart(stack.getItem()); // (a part laid out by hand goes back where it was laid)
			insert(stack, part ? SHELF : TRAY);
			insert(stack, part ? TRAY : SHELF);
			if (!stack.isEmpty()) {
				Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, stack);
			}
		}
		product = ItemStack.EMPTY;
		setChanged();
	}

	private void clearJob() {
		activeRecipeId = "";
		activeSuit = "";
		activePiece = 0;
		wholeSuit = false;
		clearStep();
		stepsDone = 0;
		stepsLeft = 0;
		jobDone = 0;
		jobTotal = 0;
		pieceDone = 0;
		made.clear();
		starter = null;
		setChanged();
	}

	private void clearStep() {
		taken.clear();
		product = ItemStack.EMPTY;
		building = false;
		progress = 0;
		maxProgress = 0;
		advancing = false;
		waiting = "";
		waitItem = null;
		waitCount = 0;
		waitMore = 0;
		sendNow();
	}

	private void sendNow() {
		holoDirty = true;
		syncCountdown = 0;
	}

	// ---------------- v0.18.11: what is in the machine ----------------

	/** How many of {@code item} lie in the tray and on the shelf. */
	public int stock(Item item) {
		return count(items, item, TRAY) + count(items, item, SHELF);
	}

	private static int count(List<ItemStack> items, Item item, int[] slots) {
		int n = 0;
		for (int slot : slots) {
			if (items.get(slot).is(item)) {
				n += items.get(slot).getCount();
			}
		}
		return n;
	}

	/** How many of {@code item} the running step is about to put on the shelf. */
	public int pending(Item item) {
		View v = view();
		return v.running() && !v.building() && v.product() == item ? v.count() : 0;
	}

	/** Put as much of {@code stack} as fits into {@code slots} (matching stacks first); {@code stack} keeps the rest. */
	public void insert(ItemStack stack, int[] slots) {
		for (int pass = 0; pass < 2; pass++) {
			for (int slot : slots) {
				if (stack.isEmpty()) {
					return;
				}
				ItemStack there = items.get(slot);
				if (pass == 0 && ItemStack.isSameItemSameComponents(there, stack)) {
					int n = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
					if (n > 0) {
						there.grow(n);
						stack.shrink(n);
						setChanged();
					}
				} else if (pass == 1 && there.isEmpty()) {
					items.set(slot, stack.split(stack.getMaxStackSize()));
					setChanged();
				}
			}
		}
	}

	private int room(ItemStack stack, int[] slots) {
		int n = 0;
		for (int slot : slots) {
			ItemStack there = items.get(slot);
			if (there.isEmpty()) {
				n += stack.getMaxStackSize();
			} else if (ItemStack.isSameItemSameComponents(there, stack)) {
				n += there.getMaxStackSize() - there.getCount();
			}
		}
		return n;
	}

	/** Take {@code count} of {@code item} out of the slots for the running step: the tray first, plain ones before special ones. */
	private void take(Item item, int count) {
		for (int[] slots : new int[][] { TRAY, SHELF }) {
			for (int pass = 0; pass < 2; pass++) {
				for (int slot : slots) {
					ItemStack there = items.get(slot);
					if (count > 0 && there.is(item) && (pass == 1 || there.getComponentsPatch().isEmpty())) {
						ItemStack part = there.split(Math.min(count, there.getCount()));
						count -= part.getCount();
						taken.add(part);
					}
				}
			}
		}
	}

	// ---------------- v0.18.11: the steps of a job ----------------

	/** What the job still has to build, the piece in hand first ({@code building} it already = without that one). */
	public List<FabricationRecipe> remaining(PartBook book) {
		View v = view();
		List<FabricationRecipe> out = new ArrayList<>(4);
		if (!v.running()) {
			return out;
		}
		if (v.piece() == 0) {
			FabricationRecipe r = book.byId(v.target());
			if (r != null && !v.building()) {
				out.add(r);
			}
			return out;
		}
		for (int p = v.piece() + (v.building() ? 1 : 0); p <= (v.whole() ? 4 : v.piece()); p++) {
			FabricationRecipe r = book.piece(v.suit(), p);
			if (r != null) {
				out.add(r);
			}
		}
		return out;
	}

	/** Start whatever can be done next with what the machine holds, or wait and say what for. */
	private void nextStep(PartBook book) {
		clearStep();
		FabricationRecipe target = book.byId(activeRecipeId);
		if (target == null) {
			clearJob();
			return;
		}
		FabricationPlan plan = FabricationPlan.of(book, List.of(target), this::stock);
		stepsLeft = plan.steps().size();
		boolean full = false;
		if (plan.steps().isEmpty()) {
			if (plan.missing(this::stock).isEmpty()) {
				if (StarkWorkbench.canOutput(this, target)) {
					begin(book, target, 1, true, stepTicks(target.timeTicks(), 0));
				} else {
					waitFor("output", null, 0, 0);
				}
				return;
			}
		} else {
			int all = target.timeTicks() + plan.steps().stream().mapToInt(FabricationPlan.Step::ticks).sum();
			for (FabricationPlan.Step step : plan.steps()) {
				ItemStack one = step.recipe().result();
				int runs = Math.min(step.runs(), Math.max(1, one.getMaxStackSize() / one.getCount()));
				if (step.recipe().inputs().stream().anyMatch(in -> stock(in.item()) < in.count() * runs)) {
					continue; // something it needs isn't there (yet): do another part meanwhile
				}
				if (room(one, SHELF) + room(one, TRAY) < one.getCount() * runs) {
					full = true;
					continue;
				}
				int usual = FabricationPlan.partTicks(step.recipe(), runs);
				int again = runs < step.runs() ? FabricationPlan.partTicks(step.recipe(), step.runs() - runs) : 0; // (more than a stack: in two goes)
				begin(book, step.recipe(), runs, false, stepTicks(usual, all - step.ticks() + again));
				return;
			}
		}
		Map<Item, Integer> missing = plan.missing(this::stock);
		if (full || missing.isEmpty()) {
			waitFor("shelf", null, 0, 0);
			return;
		}
		Map.Entry<Item, Integer> first = missing.entrySet().iterator().next();
		waitFor("material", first.getKey(), first.getValue(), missing.size() - 1);
	}

	/**
	 * How long the next step takes: its usual time for a part on its own, and for a suit piece its share of what is left of that
	 * piece's time ({@link SuitBuildTimes}); {@code rest} = the usual time of all the steps after it.
	 */
	private int stepTicks(int usual, int rest) {
		return timed() ? SuitBuildTimes.next(pieceLeft(), usual, rest) : usual;
	}

	private boolean timed() {
		return SuitBuildTimes.pieceTicks(activeSuit, activePiece) > 0;
	}

	private int pieceLeft() {
		return Math.max(1, SuitBuildTimes.pieceTicks(activeSuit, activePiece) - pieceDone);
	}

	/** A suit job's {@link #jobTotal}: what is done, the rest of this piece (the running step included) and the pieces after it. */
	private int suitJobTotal() {
		int total = jobDone + (building ? maxProgress : Math.max(maxProgress, pieceLeft()));
		for (int p = activePiece + 1; wholeSuit && p <= 4; p++) {
			total += SuitBuildTimes.pieceTicks(activeSuit, p);
		}
		return total;
	}

	private void begin(PartBook book, FabricationRecipe recipe, int runs, boolean build, int ticks) {
		for (FabricationRecipe.Input in : recipe.inputs()) {
			take(in.item(), in.count() * runs);
		}
		product = recipe.result().copyWithCount(recipe.result().getCount() * runs);
		building = build;
		maxProgress = Math.max(1, ticks);
		waitCheck = 0;
		ToIntFunction<Item> after = item -> stock(item) + pending(item);
		jobTotal = timed() ? suitJobTotal() : jobDone + maxProgress + FabricationPlan.ticks(book, remaining(book), after);
		setChanged();
	}

	private void waitFor(String why, Item item, int count, int more) {
		waiting = why;
		waitItem = item;
		waitCount = count;
		waitMore = more;
		waitCheck = 5;
		jobTotal = timed() ? suitJobTotal() : Math.max(jobTotal, jobDone + 1);
	}

	// ---------------- v0.16.7 (user): the job the hologram shows ----------------

	/** The suit whose blueprint sits in the blueprint slot (the suit being worked on), or null when idle. */
	public String jobSuit() {
		return items.get(BLUEPRINT_SLOT).getItem() instanceof com.projecthero.mod.ironman.item.BlueprintItem bp ? bp.suitId() : null;
	}

	/**
	 * What everybody in range is told about the job. {@code suit} / {@code piece} / {@code whole} / {@code target}: what it is
	 * working towards; {@code product} x {@code count}: what the running step makes (null while waiting); {@code building}:
	 * that is the target itself; {@code step} of {@code steps}: which part of the current piece; {@code waiting}: why it stands
	 * still ("material" / "output" / "shelf", "" = it doesn't) and for what; {@code made}: the parts made for this piece.
	 */
	public record View(boolean running, String suit, int piece, boolean whole, String target, Item product, int count, boolean building,
			boolean advancing, int step, int steps, String waiting, Item waitItem, int waitCount, int waitMore, List<Item> made) {
		static final View IDLE = new View(false, "", 0, false, "", null, 0, false, false, 0, 0, "", null, 0, 0, List.of());
	}

	private View clientView = View.IDLE;
	private String clientJobSuit;
	private Item clientDoneItem;

	/** The job as it is now (on a client: as last synced). */
	public View view() {
		if (level != null && level.isClientSide()) {
			return clientView;
		}
		if (activeRecipeId.isEmpty()) {
			return View.IDLE;
		}
		return new View(true, activeSuit, activePiece, wholeSuit, activeRecipeId, product.isEmpty() ? null : product.getItem(), product.getCount(),
				building, advancing, Math.min(stepsDone + 1, stepsDone + stepsLeft), stepsDone + stepsLeft, waiting, waitItem, waitCount, waitMore,
				List.copyOf(made));
	}

	/** Client: the synced job suit (the client block entity does not know the inventory unless a menu is open). */
	public String holoSuit() {
		return level != null && level.isClientSide() ? clientJobSuit : jobSuit();
	}

	/** What the running step makes, a part or the piece itself (synced to clients), or null when idle or waiting. */
	public Item jobItem() {
		return view().product();
	}

	/** Is the job advancing right now (synced), not waiting for something? */
	public boolean advancing() {
		return level != null && level.isClientSide() ? clientView.advancing() : advancing;
	}

	/** Finished jobs so far (synced); {@link #doneItem} is what the last one made. */
	public int completions() {
		return completions;
	}

	public Item doneItem() {
		if (level != null && level.isClientSide()) {
			return clientDoneItem;
		}
		return doneItem.isEmpty() ? null : itemById(doneItem);
	}

	public int progress() {
		return progress;
	}

	public int maxProgress() {
		return maxProgress;
	}

	public int slotMask() {
		return slotMask;
	}

	public int slotCount() {
		return slotCount;
	}

	public long syncedAt() {
		return syncedAt;
	}

	private void updateSlotMask() {
		int mask = 0;
		int count = 0;
		if (running()) {
			count = Math.min(8, stepsDone + stepsLeft);
			for (int i = 0; i < count; i++) {
				if ((i + 1) * (stepsDone + stepsLeft) <= stepsDone * count) {
					mask |= 1 << i;
				}
			}
		} else if (jobSuit() != null && selectedPiece > 0) {
			PartBook book = PartBook.of(level);
			for (Map.Entry<Item, Integer> e : FabricationPlan.of(book, book.choice(jobSuit(), selectedPiece), this::stock).raw().entrySet()) {
				if (count < 8 && stock(e.getKey()) >= e.getValue()) {
					mask |= 1 << count;
				}
				count = Math.min(8, count + 1);
			}
		}
		if (mask != slotMask || count != slotCount) {
			slotMask = mask;
			slotCount = count;
			holoDirty = true;
		}
	}

	/** Send the job to clients when it changed (checked twice a second), and every 2 s while working to keep the bar true. */
	private void syncHologram(Level level, BlockPos pos, BlockState state) {
		if (--syncCountdown > 0) {
			return;
		}
		syncCountdown = 10; // (a step that starts or ends asks for the very next tick, see sendNow)
		updateSlotMask();
		syncChecks++;
		if (holoDirty || (advancing && syncChecks % 4 == 0)) {
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			holoDirty = false;
		}
	}

	// ---------------- tick ----------------

	public static void serverTick(Level level, BlockPos pos, BlockState state, StarkFabricatorBlockEntity be) {
		state = be.claimSideHalf(level, pos, state);
		be.tickFabrication(level, pos);
		be.tickHatch(level, pos);
		be.syncWorkingState(level, pos, state);
		be.syncHologram(level, pos, level.getBlockState(pos));
	}

	/**
	 * v0.16.7 (user): an old one-block Fabricator (loaded as {@link WorkbenchPart#SINGLE}) grows its side half as soon as
	 * the block to its right is plain air -- never replacing anything, checked once a second. Until then it works as a
	 * complete one-block desk.
	 */
	private BlockState claimSideHalf(Level level, BlockPos pos, BlockState state) {
		if (!state.hasProperty(StarkFabricatorBlock.PART) || state.getValue(StarkFabricatorBlock.PART) != WorkbenchPart.SINGLE
				|| --claimCountdown > 0) {
			return state;
		}
		claimCountdown = 20;
		Direction sideDir = StarkFabricatorBlock.sideDirection(state.getValue(StarkFabricatorBlock.FACING));
		BlockPos side = pos.relative(sideDir);
		if (!level.isLoaded(side) || !level.getBlockState(side).isAir() || !level.getWorldBorder().isWithinBounds(side)) {
			return state;
		}
		BlockState main = state.setValue(StarkFabricatorBlock.PART, WorkbenchPart.MAIN);
		level.setBlock(pos, main, Block.UPDATE_ALL);
		level.setBlock(side, main.setValue(StarkFabricatorBlock.PART, WorkbenchPart.SIDE), Block.UPDATE_ALL);
		holoDirty = true;
		return level.getBlockState(pos);
	}

	/** Safe in its slot until its maker is near, alive and without another; then out it comes (to be taken by hand it is there all the time). */
	private void tickHatch(Level level, BlockPos pos) {
		if (hatchFor == null || level.getGameTime() % 10 != 0) {
			return;
		}
		int slot = -1;
		for (int o : OUTPUTS) {
			slot = getItem(o).is(com.projecthero.mod.ironman.item.IronManItems.ENDO_SYM_SUIT) ? o : slot;
		}
		if (slot < 0) {
			hatchFor = null;
			setChanged();
			return;
		}
		if (!(level.getPlayerByUUID(hatchFor) instanceof ServerPlayer p) || p.distanceToSqr(pos.getCenter()) > HATCH_RANGE * HATCH_RANGE
				|| !com.projecthero.mod.ironman.endosym.EndoSymItem.hatch(p, pos)) {
			return;
		}
		getItem(slot).shrink(1);
		hatchFor = null;
		sendNow();
		setChanged();
		if (p.containerMenu instanceof StarkFabricatorMenu) {
			p.closeContainer(); // they should see it
		}
	}

	private void tickFabrication(Level level, BlockPos pos) {
		boolean wasAdvancing = advancing;
		advancing = false;
		if (!running()) {
			if (wasAdvancing) {
				holoDirty = true;
			}
			return;
		}
		if (activePiece > 0 && !activeSuit.equals(jobSuit())) {
			cancel(); // its blueprint was taken out: stop, giving back what the step had taken
			return;
		}
		if (maxProgress <= 0) { // waiting: look again now and then
			if (--waitCheck > 0) {
				return;
			}
			String before = waiting + waitItem + waitCount + "/" + waitMore;
			int quiet = syncCountdown;
			boolean dirty = holoDirty;
			nextStep(PartBook.of(level));
			if (maxProgress <= 0) {
				if (before.equals(waiting + waitItem + waitCount + "/" + waitMore)) {
					syncCountdown = quiet; // nothing new to tell
					holoDirty = dirty;
				}
				return;
			}
		}
		advancing = true;
		if (!wasAdvancing) {
			holoDirty = true;
		}
		progress = Math.min(maxProgress, progress + 1);
		if (progress >= maxProgress) {
			finishStep(level, pos);
		}
		setChanged();
	}

	private void finishStep(Level level, BlockPos pos) {
		int[] where = building ? OUTPUTS : SHELF;
		int room = room(product, where) + (building ? 0 : room(product, TRAY));
		if (room < product.getCount()) { // somebody filled it up meanwhile: hold the finished thing until there is room
			String why = building ? "output" : "shelf";
			if (!why.equals(waiting)) {
				waiting = why;
				sendNow();
			}
			advancing = false;
			return;
		}
		ItemStack out = product;
		boolean target = building;
		jobDone += maxProgress;
		pieceDone += maxProgress;
		clearStep(); // what it took is used up ...
		ItemStack done = out.copy(); // ... and here is what became of it, in the same tick
		insert(done, where);
		insert(done, target ? OUTPUTS : TRAY);
		PartBook book = PartBook.of(level);
		if (!target) {
			made.remove(out.getItem());
			made.add(out.getItem());
			stepsDone++;
			nextStep(book);
			advancing = maxProgress > 0;
			return;
		}
		// "changes 21": record every armour piece the Fabricator turns out. When the fourth piece of a
		// mark lands, TonyStark.recordSuitPiece promotes the mark into builtSuits -- which is what
		// unlocks the next mark's blueprint in the Blank Blueprint picker (linear progression).
		if (out.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem armour) {
			credit(armour);
		}
		if (activeRecipeId.equals(FabricatorRecipes.LIVING_ID)) { // one job, all four pieces, and the empty vial back
			for (int p = 1; p <= 4; p++) {
				credit((com.projecthero.mod.ironman.item.IronManArmorItem) com.projecthero.mod.ironman.item.IronManItems.armor(activeSuit, StarkWorkbench.pieceType(p)));
			}
			ItemStack vial = new ItemStack(com.projecthero.mod.symbiote.item.SymbioteHostItems.SYMBIOTE_VIAL);
			insert(vial, TRAY);
			if (!vial.isEmpty()) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, vial);
			}
		}
		if (out.is(com.projecthero.mod.ironman.item.IronManItems.ENDO_SYM_SUIT)) {
			hatchFor = starter;
		}
		completions++;
		doneItem = BuiltInRegistries.ITEM.getKey(out.getItem()).toString();
		if (wholeSuit && activePiece < 4 && !FabricatorRecipes.oneJob(activeSuit)) {
			activePiece++;
			pieceDone = 0;
			activeRecipeId = book.piece(activeSuit, activePiece).id();
			stepsDone = 0;
			made.clear();
			nextStep(book);
		} else {
			tellStarter(out);
			clearJob();
		}
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 1.2f);
		level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.45f, 1.6f);
	}

	/** The piece counts as built by whoever pressed Fabricate; without a name (an old save) by the nearest Tony Stark, else by who takes it out. */
	private void credit(com.projecthero.mod.ironman.item.IronManArmorItem armour) {
		if (starter != null) {
			WorkbenchCredits.give(level.getServer(), starter, armour.suitId(), armour.getType());
			return;
		}
		ServerPlayer nearest = null;
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(OPERATOR_RADIUS), TonyStark::hasPower)) {
			if (nearest == null || player.distanceToSqr(worldPosition.getCenter()) < nearest.distanceToSqr(worldPosition.getCenter())) {
				nearest = player;
			}
		}
		if (nearest != null) {
			TonyStark.recordSuitPiece(nearest, armour.suitId(), armour.getType());
		} else {
			unclaimed.add(id(armour));
		}
	}

	/** {@code player} takes {@code stack} out of an output slot: a piece without a builder is theirs. */
	void takenOut(Player player, ItemStack stack) {
		if (player instanceof ServerPlayer sp && TonyStark.hasPower(sp) && stack.is(com.projecthero.mod.ironman.item.IronManItems.ENDO_SYM_SUIT)) {
			if (unclaimed.removeIf(s -> s.contains(com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT))) {
				for (int p = 1; p <= 4; p++) {
					TonyStark.recordSuitPiece(sp, com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT, StarkWorkbench.pieceType(p));
				}
				setChanged();
			}
			if (stack == sp.containerMenu.getCarried() && com.projecthero.mod.ironman.endosym.EndoSymItem.release(sp)) {
				stack.shrink(1); // it doesn't wait to be put down (in the inventory it goes by itself)
			}
			return;
		}
		if (player instanceof ServerPlayer sp && TonyStark.hasPower(sp) && stack.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem armour
				&& unclaimed.remove(id(armour))) {
			TonyStark.recordSuitPiece(sp, armour.suitId(), armour.getType());
			setChanged();
		}
	}

	/** The job is over: a chat line for whoever started it if they are online but not here to see it. */
	private void tellStarter(ItemStack last) {
		ServerPlayer player = starter == null ? null : level.getServer().getPlayerList().getPlayer(starter);
		if (player == null || player.level() == level && new AABB(worldPosition).inflate(OPERATOR_RADIUS).contains(player.position())) {
			return;
		}
		var suit = wholeSuit ? com.projecthero.mod.ironman.suit.IronManSuits.byId(activeSuit) : null;
		player.displayClientMessage(Component.translatable("message.projecthero.stark_workbench.ready_away",
				suit == null ? last.getHoverName() : Component.translatable(suit.nameKey())).withStyle(net.minecraft.ChatFormatting.AQUA), false);
	}

	private static Item itemById(String id) {
		ResourceLocation rl = ResourceLocation.tryParse(id);
		return rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
	}

	// ---------------- Container ----------------

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = ContainerHelper.removeItem(items, slot, amount);
		if (slot == BLUEPRINT_SLOT) {
			holoDirty = true;
		}
		setChanged();
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		if (slot == BLUEPRINT_SLOT) {
			holoDirty = true;
		}
		return ContainerHelper.takeItem(items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		if (stack.getCount() > stack.getMaxStackSize()) {
			stack.setCount(stack.getMaxStackSize());
		}
		if (slot == BLUEPRINT_SLOT) {
			holoDirty = true;
		}
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player) && TonyStark.hasPower(player);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		if (slot == OUTPUT_SLOT || slot >= TRAY[TRAY.length - 1] + 1) {
			return false; // the outputs and the shelf are filled by the machine only
		}
		if (slot == BLUEPRINT_SLOT) {
			return stack.getItem() instanceof com.projecthero.mod.ironman.item.BlueprintItem;
		}
		return !(stack.getItem() instanceof com.projecthero.mod.ironman.item.BlueprintItem);
	}

	/** v0.18.11: a hopper under the desk gets the finished pieces, not the materials, the shelf or the blueprint. */
	@Override
	public boolean canTakeItem(Container target, int slot, ItemStack stack) {
		return slot == OUTPUT_SLOT || slot >= OUTPUTS[1] && slot <= OUTPUTS[OUTPUTS.length - 1];
	}

	@Override
	public void clearContent() {
		items.clear();
		taken.clear();
		unclaimed.clear();
		clearJob();
	}

	// ---------------- menu ----------------

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.projecthero.stark_fabricator");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
		return new StarkFabricatorMenu(syncId, inv, this, data);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	// ---------------- nbt + client sync ----------------

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains("Items")) { // the client job sync carries no inventory -- keep the menu's copy
			items.clear();
			ContainerHelper.loadAllItems(tag, items, registries);
			loadJob(tag, registries);
		}
		// v0.17.2: an old save's "Energy" is simply ignored (the Workbench has no charge any more)
		if (tag.contains("Holo")) {
			progress = tag.getInt("Progress");
			maxProgress = tag.getInt("MaxProgress");
			jobDone = tag.getInt("JobDone");
			jobTotal = tag.getInt("JobTotal");
		}
		completions = tag.getInt("Completions");
		doneItem = tag.getString("DoneItem");
		selectedPiece = tag.getInt("SelectedPiece");
		if (tag.contains("Holo")) {
			CompoundTag h = tag.getCompound("Holo");
			clientJobSuit = h.getString("Suit").isEmpty() ? null : h.getString("Suit");
			clientView = readView(h);
			clientDoneItem = doneItem.isEmpty() ? null : itemById(doneItem);
			slotMask = h.getInt("Mask");
			slotCount = h.getInt("Slots");
			if (level != null) {
				syncedAt = level.getGameTime();
			}
		}
	}

	/**
	 * The job of a full save. A job from before v0.18.11 has no "Job" tag: it took its components only at the end, so they
	 * are all still in the tray and the job simply isn't on any more.
	 */
	private void loadJob(CompoundTag tag, HolderLookup.Provider registries) {
		clearJob();
		hatchFor = tag.hasUUID("HatchFor") ? tag.getUUID("HatchFor") : null;
		unclaimed.clear();
		tag.getList("Unclaimed", Tag.TAG_STRING).forEach(t -> unclaimed.add(t.getAsString()));
		if (!tag.contains("Job")) {
			return;
		}
		CompoundTag j = tag.getCompound("Job");
		activeRecipeId = j.getString("Target");
		activeSuit = j.getString("Suit");
		activePiece = j.getInt("Piece");
		wholeSuit = j.getBoolean("Whole");
		building = j.getBoolean("Building");
		product = ItemStack.parseOptional(registries, j.getCompound("Product"));
		for (Tag t : j.getList("Taken", Tag.TAG_COMPOUND)) {
			ItemStack.parse(registries, t).ifPresent(taken::add);
		}
		stepsDone = j.getInt("StepsDone");
		stepsLeft = j.getInt("StepsLeft");
		jobDone = j.getInt("Done");
		jobTotal = j.getInt("Total");
		progress = product.isEmpty() ? 0 : tag.getInt("Progress"); // (nothing in hand = it was waiting, and looks again)
		maxProgress = product.isEmpty() ? 0 : tag.getInt("MaxProgress");
		pieceDone = j.getInt("PieceDone"); // (a job from before the suit times has none: its running step ends as it was, the rest gets the new time)
		if (timed()) {
			jobTotal = suitJobTotal();
		}
		for (Tag t : j.getList("Made", Tag.TAG_STRING)) {
			Item item = itemById(t.getAsString());
			if (item != null) {
				made.add(item);
			}
		}
		starter = tag.hasUUID("Starter") ? tag.getUUID("Starter") : null;
	}

	private static String id(Item item) {
		return item == null ? "" : BuiltInRegistries.ITEM.getKey(item).toString();
	}

	private static ListTag ids(List<Item> list) {
		ListTag out = new ListTag();
		list.forEach(i -> out.add(StringTag.valueOf(id(i))));
		return out;
	}

	private static CompoundTag writeView(View v) {
		CompoundTag h = new CompoundTag();
		h.putBoolean("Run", v.running());
		if (v.running()) {
			h.putString("JobSuit", v.suit());
			h.putInt("Piece", v.piece());
			h.putBoolean("Whole", v.whole());
			h.putString("Target", v.target());
			h.putString("Job", id(v.product()));
			h.putInt("Count", v.count());
			h.putBoolean("Building", v.building());
			h.putBoolean("Adv", v.advancing());
			h.putInt("Step", v.step());
			h.putInt("Steps", v.steps());
			h.putString("Wait", v.waiting());
			h.putString("WaitItem", id(v.waitItem()));
			h.putInt("WaitCount", v.waitCount());
			h.putInt("WaitMore", v.waitMore());
			h.put("Made", ids(v.made()));
		}
		return h;
	}

	private static View readView(CompoundTag h) {
		if (!h.getBoolean("Run")) {
			return View.IDLE;
		}
		List<Item> made = new ArrayList<>();
		for (Tag t : h.getList("Made", Tag.TAG_STRING)) {
			Item item = itemById(t.getAsString());
			if (item != null) {
				made.add(item);
			}
		}
		return new View(true, h.getString("JobSuit"), h.getInt("Piece"), h.getBoolean("Whole"), h.getString("Target"),
				itemOrNull(h.getString("Job")), h.getInt("Count"), h.getBoolean("Building"), h.getBoolean("Adv"), h.getInt("Step"), h.getInt("Steps"),
				h.getString("Wait"), itemOrNull(h.getString("WaitItem")), h.getInt("WaitCount"), h.getInt("WaitMore"), List.copyOf(made));
	}

	private static Item itemOrNull(String id) {
		return id.isEmpty() ? null : itemById(id);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
		tag.putInt("Progress", progress);
		tag.putInt("MaxProgress", maxProgress);
		if (hatchFor != null) {
			tag.putUUID("HatchFor", hatchFor);
		}
		if (!unclaimed.isEmpty()) {
			ListTag list = new ListTag();
			unclaimed.forEach(s -> list.add(StringTag.valueOf(s)));
			tag.put("Unclaimed", list);
		}
		if (!activeRecipeId.isEmpty()) {
			CompoundTag j = new CompoundTag();
			j.putString("Target", activeRecipeId);
			j.putString("Suit", activeSuit);
			j.putInt("Piece", activePiece);
			j.putBoolean("Whole", wholeSuit);
			j.putBoolean("Building", building);
			j.put("Product", product.saveOptional(registries));
			ListTag held = new ListTag();
			taken.forEach(s -> held.add(s.save(registries)));
			j.put("Taken", held);
			j.putInt("StepsDone", stepsDone);
			j.putInt("StepsLeft", stepsLeft);
			j.putInt("Done", jobDone);
			j.putInt("Total", jobTotal);
			j.putInt("PieceDone", pieceDone);
			j.put("Made", ids(made));
			tag.put("Job", j);
			if (starter != null) {
				tag.putUUID("Starter", starter);
			}
		}
		tag.putInt("Completions", completions);
		tag.putString("DoneItem", doneItem);
		tag.putInt("SelectedPiece", selectedPiece);
	}

	/** The job only (suit, piece, item, progress, filled recipe slots, the finish counter) -- never the inventory. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("Progress", progress);
		tag.putInt("MaxProgress", maxProgress);
		tag.putInt("SelectedPiece", selectedPiece);
		tag.putInt("Completions", completions);
		tag.putString("DoneItem", doneItem);
		tag.putInt("JobDone", jobDone);
		tag.putInt("JobTotal", jobTotal);
		CompoundTag h = writeView(view());
		String suit = jobSuit();
		h.putString("Suit", suit == null ? "" : suit);
		h.putInt("Mask", slotMask);
		h.putInt("Slots", slotCount);
		tag.put("Holo", h);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
