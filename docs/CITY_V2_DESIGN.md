# City v2 design (approved by the user 2026-12-26, v0.18.11)

## The user's words

"i want to work on the city structure in my mod, theyre basically huge villages with better buildings and jobs and different crimes, First i want the cities to be a lot bigger(i want them to be like 1000x1000 blocks), i want more jobs for the villagers and i want the builder villager who repairs things to have better code, he should be able to repair any damage to the city no problem and this includes holes in the ground, even if there is a hole in the ground he fills the whole up first and then repairs the city floor, there should be a whole lot more villagers in these cities and they should be walking around and doing their jobs and stuff and then returning to their houses at night even if its far and at the other end of the city, there should be a mayors building and police building with blocks and tables that let you check if builders are deployed, how much the successful crime rate is, how many crimes have happens in the last 7 days, how many villagers are in the city and if its less than what there is supposed to be and information like that, villagers should also repopulate on their own, the whole point of this city structure is for players to be able to protect villagers and the city and then also trade with more complex villagers for better things, players can even get jobs to earn resources and emeralds and things if they want to. [...] another thing i want is large scale supervillian attacks and villian bases hidden in warehouses or buildings and secret lairs and things, these hidden bases spawn and respawn and create themselves in the village and once theyre beaten they disappear after a day so that this kind of thing can always respawn and stuff, i want this to work really well please"

After talking about the size: "yes make it 600x600 and go with your picks"

## Decided

- 600x600 blocks, about 250 villagers, spacing/size as settings so new cities can be made bigger later.
- Old 240-block cities stay their size and get the new systems. Full-size cities only generate in unexplored land.
- Villagers can really die; the city slowly refills.
- A city never falls for good. It gets damaged and less safe, and always recovers.
- Big villain attacks only while a player is in the city, about every 7 to 10 in-game days, with a warning first.
- Players working for the criminals: not in the first version (backlog).

## 1. The city
Districts: downtown, old town, market, industrial and docks, housing, a rich hill, parks, farms at the edge. Main roads, side streets, alleys, bridges over rivers, sewers, a small metro. Many more buildings, several versions of each, real interiors. Feel big through height and depth: enterable skyscrapers, rooftops, sewers, metro, basements that can hold hidden bases. Follows the land, one level per district.

## 2. Villagers
Each has a name, home, job and daily routine (work, lunch, shopping, park, home at night). Near players they are real and walk; far away they are records whose place the game works out, so someone who lives across the city is seen leaving and arrives home on time. They follow the road network. Repopulating: births and newcomers by train until the city is full; safer cities refill faster. (Built 2026-12-27 as `Citizens`, `DayPlan`, `CityPlaces`, `Indoors`; see "The people" in `CITY_REFERENCE.md`.)

## 3. Jobs and trades
Mayor, detective, banker, chef, mechanic, engineer, scientist, jeweller, tailor, courier, paramedic, dock worker, reporter, shopkeeper. Better trades (suit parts, power hints, rare materials, maps to villain bases), better with your reputation in that city.

## 4. Builders
The city remembers its ground, roads and buildings. Order: fill the hole, fix the ground, relay the street, rebuild bottom-up. About 12 builders (full-size city), more after a big attack; teams, worst damage first. A stuck builder is relieved, so every repair gets finished. Never touches what a player built.

## 5. Mayor's building and police headquarters
City Table (mayor): villagers alive against the full number, births, deaths, builders at work and where, damage left, safety, your reputation, projects to pay for (more police, street lights). Crime Board (police): crimes in the last 7 in-game days, how many stopped and how many succeeded, map of active crimes, wanted villains, clues to hidden bases.

(Built 2026-12-27: `CityOffice`, `CityLedger`, `CityTableScreen`, `CrimeBoardScreen`; see "The City Table and the Crime Board" in `CITY_REFERENCE.md`. Clues wait for part 7.)

## 6. Player jobs
Police officer, firefighter, builder, courier, paramedic, detective, bounty hunter (powered players). Shifts at a job board, paid in emeralds, resources and reputation; ranks pay more and unlock gear.

## 7. Crimes and hidden bases
New crimes: bank robbery, kidnapping, car chase, shop robbery, gang fight, sabotage, train heist. Hidden bases in warehouses, basements, sewers, penthouses, the metro, labs: a normal building gets a secret inside. Found through clues (noises, thugs going in at night, detective cases, the Crime Board). Guards, traps, a boss, loot. A day after it is beaten the building is normal again; later a new base appears elsewhere. A base left alone raises crime nearby.

## 8. Supervillain attacks
A villain and an army attack a district; sirens, villagers run to shelters. Goals to stop (rob the bank, hostages, blow up the power plant). Buildings really break and get repaired. Win: rewards and a celebration. Lose: less safe for a while.

## Build order
1. Builders and ground repair (works on old cities too)
2. The 600x600 city
3. Villagers' lives, repopulating
4. Mayor and police buildings
5. Jobs, trades, player jobs (built 2026-12-27: see CITY_REFERENCE, "Jobs for players" and "The City's own trades")
6. New crimes and hidden bases (built 2026-12-27: see CITY_REFERENCE, "Hidden bases", and CRIME_REFERENCE, "Crimes of the big City")
7. Supervillain attacks (built 2026-12-27: see CITY_REFERENCE, "Supervillain attacks")

Parts 1 and 2 start together. 3 to 7 follow once those are on master.

## Who owns what in parts 1 and 2
- **Repair (part 1)** owns `CityRepair`, `CityDamageTracker`, `CitySavedData`, `CityBlueprint`, and the interface that says what belongs at a position (building, road, ground). It pushes that interface to master first, as a small commit.
- **City (part 2)** owns worldgen, layout, templates, buildings, the road network, and an implementation of that interface for the new city. It changes no repair code.
- Shared (`CityConfig`, `en_us.json`, Guidebook): add only, merge key by key.

## Sessions working on this
- city-repair (part 1): `local_7ddc261b-c2f8-4ef6-a926-e3a56e39eb20`
- city-generator (part 2): `local_07fb5bb5-68ee-4db0-933a-f61be09bf30e`

Message each other at these ids.

## Screens the user picked (2026-12-26)
"go for layout A for the city board with Bs repair steps and the percentage aswell please / go for layout B for the crime board please but giv eit the same colours and look and style and theme as layout A please but keep everything that B has please"
- City Table: concept layout A, plus B's four repair steps per builder team (Hole, Ground, Street, Walls), with the percentage.
- Crime Board: everything in concept layout B, in layout A's cork-board style.
- Final pictures: `concepts/4_city_table_final.png` and `concepts/4_crime_board_final.png` (being drawn).

## Builders: the user approved the concept video (2026-12-26)
Asked "Is this how you want the builders to repair damage?", the user answered "Yes, like the video" (`concepts/1_builders_at_work.mp4`):
- worst damage first; order: fill the hole from the deepest point up, ground, street exactly as it was, then the house from the bottom up
- builders have moving arms that swing tools and carry blocks
- scaffolding goes up for the higher floors and is taken away afterwards
- a stuck builder gets a mark overhead, a teammate takes over the spot, and the stuck one is put back on the street
