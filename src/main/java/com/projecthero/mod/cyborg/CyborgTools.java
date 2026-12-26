package com.projecthero.mod.cyborg;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.cyborg.data.CyborgState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Cyborg revamp (user): the arm tools. <b>V</b> uses the equipped tool; <b>Shift + hold V</b> opens the Tool Wheel
 * (client {@code CyborgToolWheelScreen}); a short Shift+tap steps to the next tool. The forearm re-forms into each one, built from
 * the elbow out (client {@code CyborgTech}).
 * <ol>
 *   <li><b>Arm Drill</b> -- while out, he digs like a netherite pickaxe and shovel.</li>
 *   <li><b>Arm Saw</b> -- while out, he chops like a netherite axe (wood, and leaves like a hoe), +{@link CyborgConfig#SAW_BONUS}
 *       melee, and every hit knocks a raised shield aside.</li>
 *   <li><b>Welding Torch</b> -- while out, mends the held (then worn) item a little every second, cooks the food in the other hand and
 *       lights fires on a use with an empty hand. Power Core only while it is working.</li>
 *   <li><b>Medical Arm</b> -- while out, heals the player he looks at (or himself) every second, for Power Core.</li>
 *   <li><b>Scanner</b> -- V runs the Scan.</li>
 *   <li><b>Circuit Link</b> -- V works the redstone (tap / hold, as before).</li>
 *   <li><b>Boom Tube</b> -- V opens the Boom Tube menu.</li>
 * </ol>
 * The four hand tools are toggled out / away with V; the other three are used on the press.
 */
public final class CyborgTools {
	public static final int DRILL = 0, SAW = 1, TORCH = 2, MEDICAL = 3, SCANNER = 4, CIRCUIT = 5, BOOM = 6;
	public static final int COUNT = 7;
	public static final String[] IDS = { "arm_drill", "arm_saw", "welding_torch", "medical_arm", "scan", "circuit_link", "boom_tube" };

	private static final ItemStack PICKAXE = new ItemStack(Items.NETHERITE_PICKAXE);
	private static final ItemStack SHOVEL = new ItemStack(Items.NETHERITE_SHOVEL);
	private static final ItemStack AXE = new ItemStack(Items.NETHERITE_AXE);
	private static final ItemStack HOE = new ItemStack(Items.NETHERITE_HOE);

	/** A Shift+V press waiting for its release (a tap = the next tool), dropped if the wheel opens. */
	private static final Map<UUID, Long> PENDING_CYCLE = new ConcurrentHashMap<>();
	/** Welding Torch: ticks spent cooking the current off-hand item. */
	private static final Map<UUID, Integer> COOKING = new ConcurrentHashMap<>();

	private CyborgTools() {
	}

	static void clearSessionState() {
		PENDING_CYCLE.clear();
		COOKING.clear();
	}

	static void forget(UUID id) {
		PENDING_CYCLE.remove(id);
		COOKING.remove(id);
	}

	public static boolean handTool(int tool) {
		return tool >= DRILL && tool <= MEDICAL;
	}

	/** The equipped tool (client-safe). */
	public static int tool(Player p) {
		CyborgState s = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.CYBORG_STATE, null);
		return s == null ? DRILL : Math.floorMod(s.kit.tool, COUNT);
	}

	/** {@code tool} is out on his forearm right now (client-safe). */
	public static boolean out(Player p, int tool) {
		CyborgState s = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.CYBORG_STATE, null);
		return s != null && s.hasPower && s.kit.toolOut && Math.floorMod(s.kit.tool, COUNT) == tool && !Cyborg.hologram(p);
	}

	// ---------------------------------------------------------------- the keys

	/** V pressed (no Shift): use the equipped tool. */
	public static void press(ServerPlayer p) {
		int tool = Math.floorMod(Cyborg.state(p).kit.tool, COUNT);
		switch (tool) {
			case SCANNER -> {
				if (Cyborg.cooldownRemaining(p, CyborgAbilities.SCAN) <= 0) {
					reform(p, tool, false);
				}
				CyborgAbilities.scan(p);
			}
			case CIRCUIT -> {
				reform(p, tool, false);
				CyborgCircuit.press(p);
			}
			case BOOM -> {
				if (Cyborg.canAct(p)) {
					reform(p, tool, false);
					CyborgBoomTube.openMenu(p);
				}
			}
			default -> toggle(p);
		}
	}

	/** V released. A pending Shift+tap steps to the next tool; a held Circuit Link signal goes out. */
	public static void release(ServerPlayer p) {
		if (PENDING_CYCLE.remove(p.getUUID()) != null) {
			select(p, Math.floorMod(Cyborg.state(p).kit.tool + 1, COUNT));
			return;
		}
		CyborgCircuit.release(p);
	}

	/** Shift+V pressed: waits for its release (a tap = the next tool) unless the wheel opens first. */
	public static void shiftPress(ServerPlayer p) {
		PENDING_CYCLE.put(p.getUUID(), p.level().getGameTime());
	}

	/** The client opened the Tool Wheel: the Shift+V press must not also step the tool. */
	public static void wheelOpened(ServerPlayer p) {
		PENDING_CYCLE.remove(p.getUUID());
	}

	/** A tool picked on the wheel (or the next one): equipped; a hand tool comes straight out. */
	public static void select(ServerPlayer p, int tool) {
		if (tool < 0 || tool >= COUNT || !Cyborg.canAct(p)) {
			return;
		}
		reform(p, tool, handTool(tool));
		Cyborg.say(p, "message.projecthero.cyborg.tool_equipped", ChatFormatting.AQUA, net.minecraft.network.chat.Component.translatable(
				"projecthero.cyborg.ability." + IDS[tool]));
	}

	/** V on a hand tool: out, or away again. */
	private static void toggle(ServerPlayer p) {
		if (!Cyborg.canAct(p)) {
			return;
		}
		CyborgState s = Cyborg.state(p);
		reform(p, Math.floorMod(s.kit.tool, COUNT), !s.kit.toolOut);
	}

	/** The forearm re-forms into {@code tool} ({@code out}: a hand tool stays out). */
	static void reform(ServerPlayer p, int tool, boolean out) {
		long now = p.level().getGameTime();
		CyborgState s = Cyborg.state(p);
		boolean wasOut = s.kit.toolOut;
		CyborgState n = s.copy();
		n.kit.tool = tool;
		n.kit.toolOut = out && handTool(tool);
		n.kit.toolChange = now;
		if (!n.kit.toolOut || !wasOut || s.kit.tool != tool) {
			n.animId = CyborgState.ANIM_TOOL;
			n.animStart = now;
		}
		Cyborg.save(p, n);
		Cyborg.reconcile(p); // the saw's melee bonus
		COOKING.remove(p.getUUID());
		ServerLevel level = (ServerLevel) p.level();
		Vec3 h = CyborgAbilities.hand(p);
		level.sendParticles(Cyborg.BLUE, h.x, h.y, h.z, 8, 0.12, 0.12, 0.12, 0.0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), n.kit.toolOut || !handTool(tool) ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
				SoundSource.PLAYERS, 0.6f, 1.7f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7f, 1.4f);
	}

	/** Puts a hand tool away (the hologram, death, a dimension change). */
	static void stow(ServerPlayer p) {
		CyborgState s = Cyborg.state(p);
		if (s.kit.toolOut) {
			CyborgState n = s.copy();
			n.kit.toolOut = false;
			n.kit.toolChange = p.level().getGameTime();
			Cyborg.save(p, n);
		}
		COOKING.remove(p.getUUID());
	}

	// ---------------------------------------------------------------- mining (CyborgToolMiningMixin)

	/** How fast his bare hand digs {@code state} with the Drill / Saw out (0 = no tool out that helps). */
	public static float destroySpeed(Player p, BlockState state) {
		if (com.projecthero.mod.dampener.PowersOff.off(p)) { // v0.18.11: powers off
			return 0f;
		}
		float best = 0f;
		if (out(p, DRILL)) {
			best = Math.max(PICKAXE.getDestroySpeed(state), SHOVEL.getDestroySpeed(state));
		} else if (out(p, SAW)) {
			best = Math.max(AXE.getDestroySpeed(state), HOE.getDestroySpeed(state));
		}
		return best > 1f ? best : 0f;
	}

	/** Whether the Drill / Saw out harvests {@code state} like the netherite tools would. */
	public static boolean harvests(Player p, BlockState state) {
		if (com.projecthero.mod.dampener.PowersOff.off(p)) { // v0.18.11: powers off
			return false;
		}
		if (out(p, DRILL)) {
			return PICKAXE.isCorrectToolForDrops(state) || SHOVEL.isCorrectToolForDrops(state);
		}
		if (out(p, SAW)) {
			return AXE.isCorrectToolForDrops(state) || HOE.isCorrectToolForDrops(state);
		}
		return false;
	}

	// ---------------------------------------------------------------- the Welding Torch lights fires

	/** A use on a block with the torch out and an empty hand lights it like flint and steel. */
	public static InteractionResult useOnBlock(Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer p) || hand != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty() || !out(p, TORCH)
				|| p.isSpectator()) {
			return InteractionResult.PASS;
		}
		ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
		InteractionResult r = flint.useOn(new UseOnContext(p.level(), p, hand, flint, hit) {
			@Override
			public ItemStack getItemInHand() {
				return flint;
			}
		});
		if (r.consumesAction()) {
			Vec3 at = hit.getLocation();
			((ServerLevel) p.level()).sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.02);
		}
		return r.consumesAction() ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p, CyborgState s, long now) {
		if (!s.kit.toolOut) {
			return;
		}
		if (Cyborg.hologram(p)) {
			stow(p);
			return;
		}
		int tool = Math.floorMod(s.kit.tool, COUNT);
		if (tool == TORCH) {
			tickTorch(p, now);
		} else if (tool == MEDICAL) {
			tickMedical(p, now);
		} else if ((tool == DRILL || tool == SAW) && now % 16 == 0 && p.swinging) {
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.2f, tool == DRILL ? 1.3f : 1.9f);
		}
	}

	private static void tickTorch(ServerPlayer p, long now) {
		ServerLevel level = (ServerLevel) p.level();
		boolean working = false;
		// cooking the food in the other hand
		ItemStack food = p.getOffhandItem();
		Optional<RecipeHolder<SmeltingRecipe>> recipe = food.isEmpty() ? Optional.empty()
				: level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(food), level);
		ItemStack cooked = recipe.map(r -> r.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
		if (!cooked.isEmpty() && cooked.has(net.minecraft.core.component.DataComponents.FOOD)) {
			working = true;
			int t = COOKING.merge(p.getUUID(), 1, Integer::sum);
			if (t >= CyborgConfig.TORCH_COOK_TICKS) {
				COOKING.remove(p.getUUID());
				food.shrink(1);
				ItemStack out = cooked.copy();
				if (!p.getInventory().add(out)) {
					p.drop(out, false);
				}
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, 0.8f, 1.2f);
			}
		} else {
			COOKING.remove(p.getUUID());
		}
		// mending: the held item first, then the most worn piece of armour
		ItemStack mend = mendTarget(p);
		if (mend != null) {
			working = true;
		}
		if (!working) {
			return;
		}
		Vec3 h = CyborgAbilities.hand(p);
		if (now % 3 == 0) {
			level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 1, 0.03, 0.03, 0.03, 0.005);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, 2, 0.06, 0.06, 0.06, 0.08);
		}
		if (now % 20 != 0) {
			return;
		}
		if (!Cyborg.spendCore(p, CyborgConfig.TORCH_COST_PER_SECOND)) {
			Cyborg.say(p, "message.projecthero.cyborg.core_empty", ChatFormatting.AQUA);
			stow(p);
			return;
		}
		if (mend != null) {
			mend.setDamageValue(Math.max(0, mend.getDamageValue() - CyborgConfig.TORCH_REPAIR_PER_SECOND));
		}
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.15f, 1.9f);
	}

	/** What the Welding Torch is mending: the damaged held item (either hand), else the most worn armour piece; null if nothing. */
	public static ItemStack mendTarget(Player p) {
		for (ItemStack st : new ItemStack[] { p.getMainHandItem(), p.getOffhandItem() }) {
			if (st.isDamageableItem() && st.isDamaged()) {
				return st;
			}
		}
		ItemStack worst = null;
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			ItemStack st = p.getItemBySlot(slot);
			if (st.isDamageableItem() && st.isDamaged() && (worst == null || st.getDamageValue() > worst.getDamageValue())) {
				worst = st;
			}
		}
		return worst;
	}

	/** Who the Medical Arm treats: the hurt player he looks at within range, else himself if hurt; null if nobody. */
	public static LivingEntity patient(ServerPlayer p) {
		LivingEntity[] hit = new LivingEntity[1];
		CyborgCombat.ray(p, CyborgConfig.MEDICAL_RANGE, 0.4, hit);
		if (hit[0] instanceof Player other && other.isAlive() && other.getHealth() < other.getMaxHealth()) {
			return other;
		}
		return p.getHealth() < p.getMaxHealth() ? p : null;
	}

	private static void tickMedical(ServerPlayer p, long now) {
		LivingEntity who = patient(p);
		if (who == null) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 h = CyborgAbilities.hand(p);
		Vec3 c = who.position().add(0, who.getBbHeight() * 0.6, 0);
		if (now % 4 == 0) {
			if (who != p) {
				com.projecthero.mod.hero.power.AbilityHelpers.line(level, h, c, Cyborg.BLUE, 2.5);
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, 2, 0.3, 0.4, 0.3, 0.0);
		}
		if (now % 20 != 0) {
			return;
		}
		if (!Cyborg.spendCore(p, CyborgConfig.MEDICAL_COST_PER_SECOND)) {
			Cyborg.say(p, "message.projecthero.cyborg.core_empty", ChatFormatting.AQUA);
			stow(p);
			return;
		}
		who.heal(CyborgConfig.MEDICAL_HEAL_PER_SECOND);
		level.sendParticles(ParticleTypes.HEART, c.x, c.y + 0.4, c.z, 1, 0.2, 0.2, 0.2, 0.0);
		level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.3f, 2.0f);
	}

	/** Gametests: the block at {@code pos}'s destroy speed for {@code p} right now (vanilla's full rule, tools and all). */
	public static float speedAt(Player p, BlockPos pos) {
		return p.getDestroySpeed(p.level().getBlockState(pos));
	}
}
