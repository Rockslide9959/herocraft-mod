# Ant-Man: design at a glance (v0.18.11, held back for testing)

Full design: `docs/ANT_MAN_DESIGN.md`. Building now; I'll go with these picks and change any you don't like.

## How you get it
1. **Anthills** spawn in plains, forests, meadows, savannas and taigas. Each keeps about 4 wild ants around it.
2. **Feed an ant** (right-click with food). It carries the food home, and a few seconds later a mushroom sprouts on grass or dirt near the hill.
   - Sweet food (sugar, berries, cookies, honey, melon) usually gives the **Red Shrink Mushroom**.
   - Hearty food (bread, meat, carrots, potatoes, wheat) usually gives the **Blue Grow Mushroom**.
3. **Pym Particles**: 3 mushrooms + glass bottle + redstone (red) or lapis (blue) make 2 vials.
4. **Pym Workbench**: crafting table + 4 iron + one of each vial + 2 glass panes.
5. **Suits**, made at the workbench:
   - **Hank Pym's suit** (the 60s/80s one) comes first.
   - **Scott Lang's suit** (2015) is an upgrade of Hank's: diamonds, gold and more vials.
6. Wear the suit (chest slot) and you have the power on top of any Primary or none. Take it off and the power is gone.
   The suit has a **Red tank and a Blue tank**, which vials in your inventory refill on their own.

## Keys
- **H** shrinks or unshrinks you. **Shift+H** makes you Giant-Man (Hank 3x, Scott 5x). **N** folds the helmet away or back.
- While the suit is on, the power selector waits until you take the suit off, same as the Falcon gear.
- **Tiny**: real tiny hitbox and camera, no fall damage, 40% of mob hits miss, and your punches keep full force.
- **Giant**: big and slow, with a lot more health. Footsteps shake the ground, and it burns Blue.

| Key | Normal size | Tiny | Giant-Man |
|---|---|---|---|
| R | Shrink Strike (zip in tiny, hit, pop back) | Bullet Punch | Giant Swat (wide arc) |
| G | Ant Swarm (fire ants) | same | Stomp shockwave |
| Shift+G | Bullet Ant Sting | same | |
| Z | Crazy-Ant Distraction | same | |
| X | Pym Leap (shrink mid-jump) | Zip dash | Giant Stride |
| Shift+X | Call Antony (ride a carpenter ant) | same | |
| C | Grow Uppercut | Pop-Up | |
| V | Ant Command (your ants attack your target) | same | |
| Shift+Z | Pym Barrage (later) | | Thunder Clap (later) |

## The shrink look (from the two movie clips)
Silver-blue see-through copies of you trail along the path while you shrink, grow or dash tiny. They fade in about a third of a
second. You also get a quick squeeze over 6 ticks, a puff of dust, a whoosh, and red sparks for shrinking or blue for growing.

## Ants
Fire ant (the swarm and most wild ants), crazy ant (the distraction), bullet ant (the sting), and carpenter ant (Antony, the mount).
All of them get proper six-legged models with walk, idle and carry animations. Wings come later.

## Later (phase 2)
Antony's full flight, Pym Disc, Pym Barrage, Thunder Clap, Grab & Throw, Tank Toss, the Quantum Realm, Yellowjacket, Wasp.
