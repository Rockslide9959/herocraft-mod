#!/bin/bash
# bash sheet.sh <work> <out dir> <mark>    18 moments of the clip on (rows 1, 2) and off (row 3)
W="$1"; m=$3; D=(3.5 2.5 2.0 1.5 1.0); d=${D[$((m-16))]}; t=$(node -e "const d=$d,a=[];for(let i=0;i<12;i++)a.push((d*i/11+(i==11?.5:0)).toFixed(3));for(let i=0;i<6;i++)a.push('-'+(d*(5-i)/5+(i==5?1e-4:0)).toFixed(3));console.log(a.join(' '))")
java -XX:ActiveProcessorCount=8 -Djava.awt.headless=true -Dthreads=6 -Dcrop=430 -cp "$W/out" EraPreview still src/main/resources/assets/projecthero/textures/armor "$W/wearer.png" $m "$2/mark_${m}_sheet.png" $t
