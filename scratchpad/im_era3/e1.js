const B='src/main/java/com/projecthero/mod/', I=B+'ironman/', E=I+'ability/era1/';
const E3='com.projecthero.mod.ironman.suit.EraThree';
module.exports=[
[B+'hero/ReleaseGate.java',`	public static final String ANT_MAN = "ant_man";
`,`	public static final String ANT_MAN = "ant_man";
	/**
	 * v0.18.11: the Iron Man Era III suits (the Sentry Age, {@code EraThree}), held back while they wear the Mk VI's body: no
	 * blueprint, no Workbench tab, no recipes, no Guidebook pages, not in the creative tab or JEI. A worn suit still works.
	 */
	public static final String SENTRY_AGE = "sentry_age";
`],
[B+'hero/ReleaseGate.java',`Set.of(DOCTOR_DOOM, VILTRUMITES, ANT_MAN);`,`Set.of(DOCTOR_DOOM, VILTRUMITES, ANT_MAN, SENTRY_AGE);`],
[B+'hero/ReleaseGate.java',`addToCreativeTab((stack, visibility) -> out.add(stack)); // v0.18.11
		}
`,`addToCreativeTab((stack, visibility) -> out.add(stack)); // v0.18.11
		}
		if (all || hidesFeature(SENTRY_AGE)) {
			com.projecthero.mod.ironman.item.IronManItems.eraThreeItems().forEach(item -> out.add(new ItemStack(item))); // v0.18.11
		}
`],
[I+'item/IronManItems.java',`	public static final Item HYDRAULIC_FRAME = simple("hydraulic_frame");
`,`	public static final Item HYDRAULIC_FRAME = simple("hydraulic_frame");
	// v0.18.11 Era III (the Sentry Age): the two parts every Era III suit is built round
	public static final Item ARC_REACTOR_MK3 = simple("arc_reactor_mk3");
	public static final Item AI_CORE = simple("ai_core");
`],
[I+'item/IronManItems.java',`	// "changes 17": Mark XLII / Mark L blueprints removed with those suits.

	/**`,`	// "changes 17": Mark XLII / Mark L blueprints removed with those suits.
	/** v0.18.11 Era III: suit id -> blueprint, one per {@link com.projecthero.mod.ironman.suit.EraThree#SUITS} entry. */
	private static final Map<String, Item> ERA_THREE_BLUEPRINTS = new LinkedHashMap<>();
	static {
		for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
			ERA_THREE_BLUEPRINTS.put(id, blueprint(id + "_blueprint", com.projecthero.mod.ironman.suit.EraThree.def(id).tech(), id));
		}
	}

	/**`],
[I+'item/IronManItems.java',`	public static final List<String> MARK_ORDER =
			List.of("mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8"); // v0.16.7 (user): + the Mk IX Inferno after the Mk VIII Space
`,`	public static final List<String> MARK_ORDER = java.util.stream.Stream.concat(
			java.util.stream.Stream.of("mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8"), // v0.16.7 (user): + the Mk IX Inferno after the Mk VIII Space
			com.projecthero.mod.ironman.suit.EraThree.SUITS.stream()).toList(); // v0.18.11: then Era III, after the Hulkbuster

	/** v0.18.11: {@link #MARK_ORDER} without the marks this install holds back (the pickers and lists use this one). */
	public static List<String> visibleMarks() {
		return MARK_ORDER.stream().filter(id -> !com.projecthero.mod.ironman.suit.EraThree.hidden(id)).toList();
	}

	/** v0.18.11: every Era III item -- the parts, the blueprints, the armour. */
	public static List<Item> eraThreeItems() {
		List<Item> out = new java.util.ArrayList<>(List.of(ARC_REACTOR_MK3, AI_CORE));
		out.addAll(ERA_THREE_BLUEPRINTS.values());
		for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
			out.addAll(ARMOR.getOrDefault(id, new EnumMap<>(ArmorItem.Type.class)).values());
		}
		return out;
	}
`],
[I+'item/IronManItems.java',`			default -> null;
		};
	}

	/** The mark whose full suit`,`			default -> ERA_THREE_BLUEPRINTS.get(suitId); // v0.18.11
		};
	}

	/** The mark whose full suit`],
[I+'item/IronManItems.java',`		// v0.17.7 (user): dispensers strap`,`		for (String suitId : com.projecthero.mod.ironman.suit.EraThree.SUITS) { // v0.18.11
			registerSuitArmor(suitId, IronManArmorMaterials.eraThree(suitId));
		}
		// v0.17.7 (user): dispensers strap`],
[I+'item/IronManItems.java',`		output.accept(MARK_8_BLUEPRINT); // v0.15.9
`,`		output.accept(MARK_8_BLUEPRINT); // v0.15.9
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) { // v0.18.11
			ERA_THREE_BLUEPRINTS.values().forEach(output::accept);
			output.accept(ARC_REACTOR_MK3);
			output.accept(AI_CORE);
		}
`],
[I+'item/IronManItems.java',`		for (IronManArmorItem piece : armorPiecesByMark()) {
			output.accept(piece);
		}`,`		for (IronManArmorItem piece : armorPiecesByMark()) {
			if (!com.projecthero.mod.ironman.suit.EraThree.hidden(piece.suitId())) { // v0.18.11
				output.accept(piece);
			}
		}`],
[I+'item/BlankBlueprintItem.java',`IronManItems.MARK_ORDER`,`IronManItems.visibleMarks()`],
[I+'item/IronManArmorMaterials.java',`	/** v0.16.1: defence per piece`,`	/** v0.18.11 Era III: one material per suit, numbers from {@code EraThree}; the vanilla layer is the look's. */
	private static final Map<String, Holder<ArmorMaterial>> ERA_THREE = new java.util.LinkedHashMap<>();
	static {
		for (String id : com.projecthero.mod.ironman.suit.EraThree.SUITS) {
			var d = com.projecthero.mod.ironman.suit.EraThree.def(id);
			ERA_THREE.put(id, register(id, hclb(d.armour()[0], d.armour()[1], d.armour()[2], d.armour()[3]), 15,
					SoundEvents.ARMOR_EQUIP_NETHERITE, d.toughness(), 0.175f, Items.NETHERITE_INGOT,
					List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(d.look())))));
		}
	}

	public static Holder<ArmorMaterial> eraThree(String suitId) {
		return ERA_THREE.get(suitId);
	}

	/** v0.16.1: defence per piece`],
[I+'item/IronManArmorItem.java',`	public String armorSetId() {
		return suitId;`,`	public String armorSetId() {
		return com.projecthero.mod.ironman.suit.EraThree.look(suitId); // v0.18.11: the Era III suits wear another suit's body for now`],
[B+'armor/SuperheroArmorVisuals.java',`		return BY_SET.getOrDefault(setId, DEFAULT);`,`		return BY_SET.getOrDefault(com.projecthero.mod.ironman.suit.EraThree.look(setId), DEFAULT); // v0.18.11: an Era III suit id = its look`],
[B+'armor/SuperheroArmorVisuals.java',`		return BY_SET.containsKey(setId);`,`		return BY_SET.containsKey(com.projecthero.mod.ironman.suit.EraThree.look(setId));`],
[B+'flight/FlightSpeeds.java',`	IRON_MAN_HULKBUSTER(15, 25, 35, 0x9FE8FF),
`,`	IRON_MAN_HULKBUSTER(15, 25, 35, 0x9FE8FF),
	IRON_MAN_MK11(17, 36, 52, 0x9FE8FF), // v0.18.11 Sentinel: the slowest of Era III
`],
[B+'flight/FlightSpeeds.java',`			case "mark_8" -> IRON_MAN_HULKBUSTER;
`,`			case "mark_8" -> IRON_MAN_HULKBUSTER;
			case "mark_11" -> IRON_MAN_MK11; // v0.18.11 Era III
`],
[I+'suit/IronManSuits.java',`	/** v0.16.1: R / G / X / Z / V = the comic kit's five keys`,`	// v0.18.11 Era III (the Sentry Age): built from their EraThree rows, on the Mk IX's frame (remote suit-up, reactor, targeting)
	static {
		for (String id : EraThree.SUITS) {
			EraThree.Def d = EraThree.def(id);
			register(comicKit(IronManSuit.Builder.of(id), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
					.tech(d.tech(), d.mark())
					.maxIntegrity(d.integrity())
					.resistance(d.resistance())
					.energy(d.energy(), 0f)
					.energyRegen(d.regen())
					.selfRepair(12.0f)
					.waterBreathing()
					.targeting()
					.coloredGlow()
					.flight(1.7f, 0.14f)
					.flightSpeeds(FlightSpeeds.ironMan(id))
					.repulsorTap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(id).repulsor(), 0f, 10)
					.unibeam(30.0f)
					.missiles(0, 0f, 0f)
					.strength(d.melee())
					.fullBodyShield()
					.altitudeCeiling(320.0)
					.targetScanRange(80.0)
					.suitUp(SuitUpType.MECHANICAL_REMOTE)
					.summon(SummonType.FLYING_SET)
					.blueprint(IronManItems.blueprintFor(id))
					.build());
		}
	}

	/** v0.16.1: R / G / X / Z / V = the comic kit's five keys`],
[E+'ArmourySpec.java',`				120f, 8f, 10f, 15f));
	}

	private ArmourySpec() {`,`				120f, 8f, 10f, 15f));
		// v0.18.11 Era III (docs/IRONMAN_ERA3_PLAN.md) -- MARK 11 SENTINEL: the biggest Energy Shield, 180
		put(new Spec("mark_11", "im11",
				18f, 10, 12f,
				12f, s(8), 30f,
				20f, s(3), 24f,
				22f, s(6), 18f,
				UnibeamKind.VENTED, 18f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_LASERS, W_ROCKETS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT),
				180f, 8f, 10f, 16f));
	}

	private ArmourySpec() {`],
[E+'IronManEraOne.java',`		return isEraOne(suitId) || isEraTwo(suitId);`,`		return isEraOne(suitId) || isEraTwo(suitId) || ${E3}.is(suitId); // v0.18.11: + Era III`],
[E+'IronManEraOne.java',`			IronManArmoury.init(); //`,`			EraThreeSentinel.init(); // v0.18.11: the Mk XI Sentinel
			IronManArmoury.init(); //`],
[E+'IronManEraOne.java',`		IronManArmoury.initialize(); //`,`		EraThreeSentinel.initialize(); // v0.18.11: the Mk XI Sentinel (charge, leap, taunt, the Aegis Dome)
		${'com.projecthero.mod.ironman.suit.EraThreeCall'}.initialize(); // v0.18.11: C calls an Era III sentry with no Stark Gear
		IronManArmoury.initialize(); //`],
[E+'SentryShiftC.java',`Set.of(EraTwoMk8Moves.SUIT, "mark_9", EraTwoHulkbusterMoves.SUIT); // v0.17.7: + the Hulkbuster (its old hold-C sentry)`,`plusEraThree(EraTwoMk8Moves.SUIT, "mark_9", EraTwoHulkbusterMoves.SUIT); // v0.17.7: + the Hulkbuster (its old hold-C sentry); v0.18.11: + every Era III suit

	/** {@code ids} and every Era III suit. */
	static Set<String> plusEraThree(String... ids) {
		Set<String> out = new java.util.LinkedHashSet<>(java.util.List.of(ids));
		out.addAll(${E3}.SUITS);
		return java.util.Collections.unmodifiableSet(out);
	}
`],
[E+'EraOneMk7Moves.java',`MODE_SENTRY_SUITS = Set.of(SUIT, EraTwoMk6Moves.SUIT,`,`MODE_SENTRY_SUITS = SentryShiftC.plusEraThree(SUIT, EraTwoMk6Moves.SUIT,`],
[I+'suit/MicroRepeaterCall.java',`Set.of("mark_2", "mark_6", "mark_vii", "mark_9");`,`java.util.stream.Stream.concat(java.util.stream.Stream.of("mark_2", "mark_6", "mark_vii", "mark_9"),
			EraThree.SUITS.stream()).collect(java.util.stream.Collectors.toUnmodifiableSet()); // v0.18.11: + Era III`],
[I+'suit/IronManManualSuitUp.java',`"mark_vii", "mark_9" -> KIND_WORKSHOP;`,`"mark_vii", "mark_9", "mark_11", "mark_12", "mark_13", "mark_14", "mark_15" -> KIND_WORKSHOP; // v0.18.11: + Era III //`],
[I+'suit/IronManSuitRemoval.java',`"mark_vii", "mark_9" -> KIND_WORKSHOP;`,`"mark_vii", "mark_9", "mark_11", "mark_12", "mark_13", "mark_14", "mark_15" -> KIND_WORKSHOP; // v0.18.11: + Era III //`],
[I+'fabricator/StarkWorkbench.java',`LIVE_ERAS = 2;`,`LIVE_ERAS = 3; // v0.18.11: + Era III (the Sentry Age), see liveEras()

	/** The era tabs that open on this install (Era III is held back from public ones, {@code ReleaseGate.SENTRY_AGE}). */
	public static int liveEras() {
		return com.projecthero.mod.ironman.suit.EraThree.hidden() ? LIVE_ERAS - 1 : LIVE_ERAS;
	}
`],
[I+'fabricator/StarkWorkbench.java',`		for (String id : IronManItems.MARK_ORDER) {
			boolean inEra = era == 1 ? IronManEraOne.isEraOne(id) : era == 2 && IronManEraOne.isEraTwo(id);`,`		for (String id : IronManItems.visibleMarks()) {
			boolean inEra = switch (era) {
				case 1 -> IronManEraOne.isEraOne(id);
				case 2 -> IronManEraOne.isEraTwo(id);
				case 3 -> com.projecthero.mod.ironman.suit.EraThree.is(id); // v0.18.11
				default -> false;
			};`],
[I+'fabricator/StarkFabricatorMenu.java',`if (suitIndex >= 0 && suitIndex < order.size()) {`,`if (suitIndex >= 0 && suitIndex < order.size() && !${E3}.hidden(order.get(suitIndex))) {`],
[I+'fabricator/FabricatorRecipes.java',`				in(IronManItems.SERVO_MOTOR, 2), in(Items.PISTON, 2), in(Items.IRON_BLOCK, 1)));
`,`				in(IronManItems.SERVO_MOTOR, 2), in(Items.PISTON, 2), in(Items.IRON_BLOCK, 1)));
		// v0.18.11 Era III: the reactor in every Era III chest and the mind in every Era III helmet
		if (!${E3}.hidden()) {
			add(of("arc_reactor_mk3", stack(IronManItems.ARC_REACTOR_MK3), 160, 0,
					in(IronManItems.ADVANCED_ARC_REACTOR, 1), in(Items.NETHERITE_INGOT, 1), in(IronManItems.TITANIUM_GOLD_PLATE, 2),
					in(IronManItems.STARK_CIRCUIT, 1)));
			add(of("ai_core", stack(IronManItems.AI_CORE), 120, 0,
					in(IronManItems.SUIT_COMPUTER, 1), in(IronManItems.TARGETING_MODULE, 1), in(Items.ECHO_SHARD, 1), in(Items.AMETHYST_SHARD, 2)));
		}
`],
[I+'fabricator/FabricatorRecipes.java',`// v0.16.7: tier 7 -- extra`,`// v0.16.7: tier 7 -- extra`],
[I+'fabricator/FabricatorRecipes.java',`	/**
	 * v0.16.1: the Mark 1 V2 upgrade.`,`	/**
	 * v0.18.11 Era III: the usual set, but the helmet's Suit Computer is an AI Core and the chest's reactor an Arc Reactor Mk3 (both
	 * are built from the part they replace).
	 */
	private static void eraThreeSet(String suitId, int costTier, Item signature) {
		int from = ALL.size();
		armorSet(suitId, 4, costTier, signature);
		for (int i = from; i < ALL.size(); i++) {
			FabricationRecipe r = ALL.get(i);
			List<FabricationRecipe.Input> inputs = new ArrayList<>();
			for (FabricationRecipe.Input input : r.inputs()) {
				inputs.add(input.item() == IronManItems.SUIT_COMPUTER ? in(IronManItems.AI_CORE, input.count())
						: input.item() == IronManItems.ADVANCED_ARC_REACTOR ? in(IronManItems.ARC_REACTOR_MK3, input.count()) : input);
			}
			ALL.set(i, new FabricationRecipe(r.id(), List.copyOf(inputs), r.time(), r.result(), r.requiredTechLevel(), r.requiredBlueprint()));
		}
	}

	/**
	 * v0.16.1: the Mark 1 V2 upgrade.`],
[I+'fabricator/FabricatorRecipes.java',`"mark_9", "mark_8"); // v0.16.7: the Era I order`,`"mark_9", "mark_8", "mark_11"); // v0.18.11: + Era III // v0.16.7: the Era I order`],
[I+'entity/IronManEntityTypes.java',`	/** v0.17.7: an ejected Hulkbuster part`,`	/** v0.18.11: the Mk XI Sentinel's Aegis Dome (never saved). */
	public static final EntityType<AegisDomeEntity> AEGIS_DOME = register("iron_man_aegis_dome",
			EntityType.Builder.<AegisDomeEntity>of(AegisDomeEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(2)
					.noSave()
					.build("iron_man_aegis_dome"));

	/** v0.17.7: an ejected Hulkbuster part`],
];
