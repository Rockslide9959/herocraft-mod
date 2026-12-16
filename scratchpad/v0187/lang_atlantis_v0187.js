// v0.18.7 Sunken Atlantean City: adds its en_us.json keys one by one (keeps every other key and the file's line endings).
// Usage (repo root): node scratchpad/v0187/lang_atlantis_v0187.js
const fs = require('fs');
const path = require('path');
const P = path.resolve(__dirname, '..', '..', 'src/main/resources/assets/projecthero/lang/en_us.json');
const K = {
  "structure.projecthero.sunken_city": "Sunken Atlantean City",
  "entity.projecthero.atlantean_soldier": "Atlantean Soldier",
  "entity.projecthero.charybdis": "Charybdis, the Maelstrom",
  "block.projecthero.atlantean_floodgate": "Atlantean Floodgate",
  "block.projecthero.atlantean_floodgate.hint": "A barred gate of gold and prismarine that sinks away when its lock is solved: the Tide Valves (the palace gate) or Charybdis's death (the vault gate). Some look like plain dark prismarine.",
  "block.projecthero.atlantean_floodgate.tides": "Sealed by the tides. Set the three Tide Valves the way the fallen towers' carvings point.",
  "block.projecthero.atlantean_floodgate.vault": "Sealed until Charybdis falls.",
  "block.projecthero.tide_valve": "Tide Valve",
  "block.projecthero.tide_valve.hint": "One of the three valves in the Hall of Tides. Right-click to turn its arrow a quarter. When all three point the way their carvings say, the palace gate opens.",
  "block.projecthero.tide_valve.turned": "Valve %s now points %s.",
  "block.projecthero.tide_carving": "Tide Carving",
  "block.projecthero.tide_carving.hint": "A glowing arrow carved inside a collapsed tower. Its dots say which Tide Valve it speaks of, the arrow which way to set it.",
  "block.projecthero.tide_carving.read": "The carving says: set valve %s to point %s.",
  "projecthero.atlantis.arrow.0": "up",
  "projecthero.atlantis.arrow.1": "right",
  "projecthero.atlantis.arrow.2": "down",
  "projecthero.atlantis.arrow.3": "left",
  "projecthero.atlantis.tides_turned": "The tides turn. The palace floodgate sinks into the floor.",
  "block.projecthero.flood_sluice": "Flood Sluice",
  "block.projecthero.flood_sluice.hint": "Floods an air chamber when someone treads on its hidden trigger tiles: the doors slam shut and the water rises. After a few seconds it drains and the doors open again.",
  "block.projecthero.flood_trigger": "Flood Trigger Tile",
  "block.projecthero.flood_trigger.hint": "A floor tile with a faint wave cut into it. Step on it and the chamber floods. Sneak over it to stay safe.",
  "projecthero.atlantis.flood.sprung": "The doors slam shut and the sea pours in!",
  "block.projecthero.sentry_eye": "Sentry Eye",
  "block.projecthero.sentry_eye.hint": "A guardian eye set in the city's walls. It locks on to anyone within 14 blocks, turns red, then fires a beam. Break it (a pickaxe) or stay out of its sight.",
  "block.projecthero.breath_coral": "Breath Coral",
  "block.projecthero.breath_coral.hint": "Glowing blue coral. Right-click to fill your lungs: full air and 45 seconds of Water Breathing.",
  "block.projecthero.breath_coral.used": "You breathe from the coral. The sea lets you be for a while.",
  "block.projecthero.conch_switch": "Sounding Conch",
  "block.projecthero.conch_switch.hint": "A great shell hidden in a coral bed. Right-click to sound it: something nearby opens.",
  "block.projecthero.conch_switch.opened": "The conch's note rolls through the hall. Stone grinds open somewhere close.",
  "block.projecthero.conch_switch.echo": "The conch's note echoes, and nothing answers.",
  "block.projecthero.atlantean_vault_seal": "Sealed Atlantean Vault",
  "block.projecthero.atlantean_vault_seal.hint": "Opens into a Tier 4 Dungeon Vault when Charybdis falls.",
  "block.projecthero.atlantean_vault_seal.locked": "Bound by the Maelstrom. Defeat Charybdis to open it.",
  "item.projecthero.crown_of_the_deep": "Crown of the Deep",
  "item.projecthero.crown_of_the_deep.desc": "Worn: Conduit Power in water or rain.",
  "item.projecthero.crown_of_the_deep.desc2": "Dolphin's Grace while you swim.",
  "item.projecthero.crown_of_the_deep.hint": "The drowned kings' crown, torn from Charybdis (it always drops it). Worn on the head: Conduit Power whenever you're in water or rain (breathe, see and dig fast underwater), and Dolphin's Grace while you swim.",
  "projecthero.atlantis.charybdis.awake": "The water churns. Charybdis rises from the throne pit!",
  "projecthero.atlantis.charybdis.vortex": "Charybdis drinks the sea! Swim away from the maelstrom!",
  "projecthero.atlantis.charybdis.roar": "Charybdis roars, its lights burning red!",
  "projecthero.atlantis.charybdis.enraged_bar": "Charybdis, Enraged",
  "projecthero.atlantis.cleared.title": "City Cleared",
  "projecthero.atlantis.cleared.sub": "The Maelstrom sinks into the dark",
  "projecthero.atlantis.cleared.chat": "Charybdis is dead. The drowned palace's vault gate grinds open.",
  "projecthero.atlantis.cleared.vaults": "%s Dungeon Vaults opened.",
  "projecthero.atlantis.book.tides.p1": "To the next Tidekeeper:\n\nThe palace is sealed by the tides. Three valves stand in this hall. Each must point as the old towers say.",
  "projecthero.atlantis.book.tides.p2": "The three towers that fell still hold their carvings, low on the wall inside. The dots tell which valve, the arrow which way.\n\nBeware the domes: one of them floods.",
  "projecthero.atlantis.book.tides.p3": "The beast sleeps in the throne pit. It drinks the sea and spits it out again. Do not be near its mouth when it does.\n\nThe king's own gold lies beneath the western hall. The conch knows the way.",
  "projecthero.guide.structures.sunken_city": "Sunken Atlantean City: a drowned city on the deep ocean floor, a Tier 4 dungeon. See Villain Hideouts.",
  "projecthero.guide.loot.sunken_city": "Sunken Atlantean City",
  "projecthero.guide.loot.sunken_city.body": "A Tier 4 dungeon on the deep ocean floor: flooded streets, air domes, the Tide Valve puzzle, flooding chambers, sentry eyes and Charybdis, the Maelstrom. Three Dungeon Vaults lie behind the palace, a secret treasury under the West Hall, and Charybdis always drops the Crown of the Deep.",
  "projecthero.guide.hideouts.sunken_city": "The Sunken Atlantean City (Tier 4)",
  "projecthero.guide.hideouts.sunken_city.body": "A rare drowned city about 90 blocks across on the floor of deep oceans: a ring wall with a gatehouse, flooded streets with glass air domes, collapsed towers, a raised terrace with coral-grown halls and a domed palace in the middle. A Dungeon Locator can point to it. Bring a way to breathe. Allow 15-20 minutes.",
  "projecthero.guide.hideouts.sunken_city.air": "Air and breath",
  "projecthero.guide.hideouts.sunken_city.air.body": "Four glass domes in the streets hold air (one is a trap), and so do the palace bells. Breath Coral (glowing blue) gives full air and 45 seconds of Water Breathing. Doors work as airlocks: water doesn't pass an open door.",
  "projecthero.guide.hideouts.sunken_city.puzzle": "The Tide Valves",
  "projecthero.guide.hideouts.sunken_city.puzzle.body": "The palace gate is a floodgate sealed by three Tide Valves in the Hall of Tides. Each fallen tower holds a Tide Carving: its dots say which valve, its arrow which way. Turn each valve (right-click) to match, and the gate sinks away. The lectern there explains it.",
  "projecthero.guide.hideouts.sunken_city.traps": "Traps",
  "projecthero.guide.hideouts.sunken_city.traps.body": "Flooding chambers: the gatehouse lock and one dome have trigger tiles (a faint wave cut in them). Step on one and the doors shut while the room fills; it drains after about five seconds. Sneak over them. Sentry Eyes in the walls lock on within 14 blocks and fire a beam after two seconds: break them or keep out of sight.",
  "projecthero.guide.hideouts.sunken_city.foes": "Guards",
  "projecthero.guide.hideouts.sunken_city.foes.body": "Atlantean Soldiers patrol the streets with tridents: they swim fast and throw. The Tide Captain guards the Hall of Tides. Guardians circle above the city, and more answer Charybdis's call.",
  "projecthero.guide.hideouts.sunken_city.charybdis": "Charybdis, the Maelstrom",
  "projecthero.guide.hideouts.sunken_city.charybdis.body": "A sea beast in the palace's throne pit (1000 health). It switches to whoever hurts it most. Bite: a lunge at close range. Tidal Slam: rises and crashes down, a shockwave 8 blocks wide. Maelstrom: drags everyone within 14 blocks towards its mouth and drowns those at the core, so swim outwards. Call of the Deep: summons Guardians. At half health it roars and enrages: faster vortexes, red lights, soldiers join the call. No hit takes more than 15% of its health.",
  "projecthero.guide.hideouts.sunken_city.clearing": "Clearing it",
  "projecthero.guide.hideouts.sunken_city.clearing.body": "Charybdis's death clears the city for good and opens the vault gate behind the throne: three Tier 4 Dungeon Vaults, everyone gets their own roll, with the deep-sea bonus (underwater dungeon vaults roll extra). The Sounding Conch in the coral-grown West Hall opens a secret treasury under its floor (a chest and a Tier 3 vault).",
  "projecthero.guide.hideouts.sunken_city.crown": "The Crown of the Deep (always from Charybdis): worn, Conduit Power in water or rain and Dolphin's Grace while you swim.",
  "projecthero.jei.atlantis": "From the Sunken Atlantean City (Tier 4 dungeon, deep oceans)."
};
let s = fs.readFileSync(P, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
const have = JSON.parse(s);
const add = Object.entries(K).filter(([k]) => !(k in have));
const end = s.lastIndexOf('}');
let body = s.slice(0, end).replace(/\s*$/, '');
body += add.map(([k, v]) => ',' + nl + '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join('');
s = body + nl + '}' + nl;
JSON.parse(s);
fs.writeFileSync(P, s);
console.log(`added ${add.length} keys (${Object.keys(K).length - add.length} already there)`);
