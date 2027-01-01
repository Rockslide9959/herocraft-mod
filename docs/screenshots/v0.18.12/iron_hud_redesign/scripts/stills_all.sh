# all final pictures of round 2; run from scripts/ with MC_TEX, PH_ROOT, FF and O (a scratch folder) set
for m in layouts sizes others figures; do node keep_stills.js $m $O; done
cp $O/three.png ../new_1_today_and_two_arrangements.png; cp $O/figures.png ../new_2_three_figures.png; cp $O/others.png ../new_3_other_suits.png; cp $O/one.png ../new_4_corners.png
for e in 1 2; do $FF -y -v error -i $O/busy${e}_1920x1080_gui2.png -i $O/busy${e}_1920x1080_gui3.png -i $O/busy${e}_1920x1080_gui4.png -filter_complex vstack=3 $O/b$e.png; done; cp $O/b1.png ../new_6_busy_gui_2_3_4.png; cp $O/b2.png ../new_8_busy_arrangement_2.png
$FF -y -v error -i $O/busy1_640x480_gui2.png -i $O/busy1_854x480_gui2.png -filter_complex hstack ../new_7_busy_small_windows.png
