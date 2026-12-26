#!/bin/bash
# bash scratchpad/doom_armour/all.sh <out dir>: every concept picture and the three sheets
S="$1"; cd "$(dirname "$0")/../.."
for k in tech sorcery god arms up_ look suitup; do node scratchpad/doom_armour/concept.js "$S" $k & done; wait
sh() { powershell -NoProfile -ExecutionPolicy Bypass -File scratchpad/doom_armour/sheet.ps1 -Dir "$S" -Out "$S/$1" -Title "$2" -Cols $3 -Items "$4"; }
sh 1_the_armour.png "Doom's armour: Tech, Sorcery, God Emperor" 4 "tech_1front|Tech: front;tech_2side|side;tech_3back|back;tech_4pose|Gauntlet Beam;sorcery_1front|Sorcery: front;sorcery_2side|side;sorcery_3back|back;sorcery_4pose|casting;god_1front|God Emperor: front;god_2side|side;god_3back|back;god_4pose|Doom wills it" &
sh 2_hood_arms_looks.png "Hood, wide and slim arms, unlocked looks" 4 "arms_wide_1front|Wide arms;arms_wide_2threequarter|Wide arms;arms_slim_1front|Slim arms;arms_slim_2threequarter|Slim arms;up_1hood|The hood;up_2hoodback|The hood from behind;look_2099|Doom 2099 (Tech look);look_supreme|Sorcerer Supreme (Sorcery look)" &
sh 3_suit_up.png "The suit-up (4 seconds)" 3 "suitup_1|1. The mask rises from the hand;suitup_2|2. Green fire, boots and robe;suitup_3|3. Iron plates lock on;suitup_4|4. The cape cracks open;suitup_5|5. The mask slams on;suitup_6|6. Doom" & wait
